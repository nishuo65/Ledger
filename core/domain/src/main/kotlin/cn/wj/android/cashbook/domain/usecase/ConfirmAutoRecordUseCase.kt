/*
 * Copyright 2021 The Cashbook Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package cn.wj.android.cashbook.domain.usecase

import cn.wj.android.cashbook.core.common.annotation.CashbookDispatchers
import cn.wj.android.cashbook.core.common.annotation.Dispatcher
import cn.wj.android.cashbook.core.data.repository.AutoRecordPendingRepository
import cn.wj.android.cashbook.core.data.repository.RecordRepository
import cn.wj.android.cashbook.core.model.model.AutoRecordPendingModel
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.coroutines.CoroutineContext

/**
 * 确认待确认数据：逐条写入正式记录，成功后删除待确认条目
 *
 * 单条失败不影响其余条目，最终返回成功/失败数量。
 */
class ConfirmAutoRecordUseCase @Inject constructor(
    private val autoRecordPendingRepository: AutoRecordPendingRepository,
    private val recordRepository: RecordRepository,
    private val saveRecordUseCase: SaveRecordUseCase,
    @Dispatcher(CashbookDispatchers.IO) private val coroutineContext: CoroutineContext,
) {

    suspend operator fun invoke(ids: List<Long>): ConfirmAutoRecordResult = withContext(coroutineContext) {
        var successCount = 0
        var failureCount = 0
        for (id in ids) {
            val pending = autoRecordPendingRepository.queryById(id)
            if (pending == null) {
                failureCount++
                continue
            }
            val saved = runCatching { confirmSingle(pending) }.isSuccess
            if (saved) {
                autoRecordPendingRepository.deleteById(id)
                successCount++
            } else {
                failureCount++
            }
        }
        ConfirmAutoRecordResult(successCount = successCount, failureCount = failureCount)
    }

    private suspend fun confirmSingle(pending: AutoRecordPendingModel) {
        require(pending.assetId > 0L) { "请先为该笔交易选择资产" }
        require(pending.typeId > 0L) { "请先为该笔交易选择分类" }
        val typeId = pending.typeId
        val defaultRecord = recordRepository.getDefaultRecord(typeId)
        val record = defaultRecord.copy(
            booksId = pending.booksId,
            typeId = typeId,
            assetId = pending.assetId,
            amount = pending.amount,
            finalAmount = pending.amount,
            remark = pending.merchant.ifBlank { pending.rawTitle },
            recordTime = pending.recordTime,
        )
        saveRecordUseCase(
            recordModel = record,
            tagIdList = emptyList(),
            relatedRecordIdList = emptyList(),
            relatedImageList = emptyList(),
        )
    }
}

/**
 * 确认结果
 *
 * @param successCount 成功条数
 * @param failureCount 失败条数
 */
data class ConfirmAutoRecordResult(
    val successCount: Int,
    val failureCount: Int,
)
