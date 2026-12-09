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

package cn.wj.android.cashbook.core.data.repository.impl

import cn.wj.android.cashbook.core.common.annotation.CashbookDispatchers
import cn.wj.android.cashbook.core.common.annotation.Dispatcher
import cn.wj.android.cashbook.core.data.repository.AutoRecordPendingRepository
import cn.wj.android.cashbook.core.data.repository.asModel
import cn.wj.android.cashbook.core.data.repository.asTable
import cn.wj.android.cashbook.core.database.dao.AutoRecordPendingDao
import cn.wj.android.cashbook.core.model.model.AutoRecordPendingModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.coroutines.CoroutineContext

/**
 * 自动记账待确认数据仓库实现
 */
class AutoRecordPendingRepositoryImpl @Inject constructor(
    private val autoRecordPendingDao: AutoRecordPendingDao,
    @Dispatcher(CashbookDispatchers.IO) private val coroutineContext: CoroutineContext,
) : AutoRecordPendingRepository {

    override suspend fun insert(model: AutoRecordPendingModel): Long =
        withContext(coroutineContext) {
            autoRecordPendingDao.insert(model.asTable())
        }

    override fun observePending(booksId: Long): Flow<List<AutoRecordPendingModel>> {
        return autoRecordPendingDao.queryPendingFlow(booksId).map { list ->
            list.map { it.asModel() }
        }
    }

    override suspend fun queryPendingList(booksId: Long): List<AutoRecordPendingModel> =
        withContext(coroutineContext) {
            autoRecordPendingDao.queryPendingList(booksId).map { it.asModel() }
        }

    override suspend fun queryById(id: Long): AutoRecordPendingModel? =
        withContext(coroutineContext) {
            autoRecordPendingDao.queryById(id)?.asModel()
        }

    override suspend fun countSimilar(
        booksId: Long,
        amount: Long,
        direction: Int,
        recordTime: Long,
        windowMs: Long,
    ): Int = withContext(coroutineContext) {
        autoRecordPendingDao.countSimilar(
            booksId = booksId,
            amount = amount,
            direction = direction,
            recordTime = recordTime,
            windowMs = windowMs,
        )
    }

    override suspend fun updateAssetId(id: Long, assetId: Long): Unit =
        withContext(coroutineContext) {
            autoRecordPendingDao.updateAssetId(id = id, assetId = assetId)
        }

    override suspend fun updateTypeId(id: Long, typeId: Long): Unit =
        withContext(coroutineContext) {
            autoRecordPendingDao.updateTypeId(id = id, typeId = typeId)
        }

    override suspend fun deleteById(id: Long): Unit =
        withContext(coroutineContext) {
            autoRecordPendingDao.deleteById(id = id)
        }

    override suspend fun deleteByIds(ids: List<Long>): Unit = withContext(coroutineContext) {
        if (ids.isNotEmpty()) {
            autoRecordPendingDao.deleteByIds(ids = ids)
        }
    }
}
