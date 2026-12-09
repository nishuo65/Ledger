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

package cn.wj.android.cashbook.core.data.repository

import cn.wj.android.cashbook.core.database.table.AutoRecordPendingTable
import cn.wj.android.cashbook.core.model.enums.AutoRecordSourceEnum
import cn.wj.android.cashbook.core.model.model.AutoRecordPendingModel
import kotlinx.coroutines.flow.Flow

/**
 * 自动记账待确认数据仓库
 */
interface AutoRecordPendingRepository {

    /** 写入一条待确认数据，返回自增 id */
    suspend fun insert(model: AutoRecordPendingModel): Long

    /** 观察指定账本的待确认列表 */
    fun observePending(booksId: Long): Flow<List<AutoRecordPendingModel>>

    /** 获取指定账本的待确认列表（挂起版） */
    suspend fun queryPendingList(booksId: Long): List<AutoRecordPendingModel>

    /** 根据 id 查询待确认数据 */
    suspend fun queryById(id: Long): AutoRecordPendingModel?

    /** 统计时间窗口内金额与方向相同的条数，用于去重 */
    suspend fun countSimilar(
        booksId: Long,
        amount: Long,
        direction: Int,
        recordTime: Long,
        windowMs: Long = SIMILAR_WINDOW_MS,
    ): Int

    /** 更新匹配资产 id */
    suspend fun updateAssetId(id: Long, assetId: Long)

    /** 更新匹配分类 id */
    suspend fun updateTypeId(id: Long, typeId: Long)

    /** 按 id 删除 */
    suspend fun deleteById(id: Long)

    /** 按 id 列表批量删除 */
    suspend fun deleteByIds(ids: List<Long>)

    companion object {

        /** 去重时间窗口：3 分钟 */
        const val SIMILAR_WINDOW_MS = 180_000L
    }
}

internal fun AutoRecordPendingTable.asModel(): AutoRecordPendingModel {
    return AutoRecordPendingModel(
        id = this.id,
        booksId = this.booksId,
        source = AutoRecordSourceEnum.codeOf(this.source),
        packageName = this.packageName,
        rawTitle = this.rawTitle,
        rawText = this.rawText,
        merchant = this.merchant,
        amount = this.amount,
        direction = this.direction,
        recordTime = this.recordTime,
        assetId = this.assetId,
        typeId = this.typeId,
        createTime = this.createTime,
    )
}

internal fun AutoRecordPendingModel.asTable(): AutoRecordPendingTable {
    return AutoRecordPendingTable(
        id = if (this.id <= 0L) 0L else this.id,
        booksId = this.booksId,
        source = this.source.code,
        packageName = this.packageName,
        rawTitle = this.rawTitle,
        rawText = this.rawText,
        merchant = this.merchant,
        amount = this.amount,
        direction = this.direction,
        recordTime = this.recordTime,
        assetId = this.assetId,
        typeId = this.typeId,
        createTime = this.createTime,
    )
}
