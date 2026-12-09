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

package cn.wj.android.cashbook.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import cn.wj.android.cashbook.core.database.table.AutoRecordPendingTable
import kotlinx.coroutines.flow.Flow

/**
 * 自动记账待确认数据操作接口
 */
@Dao
interface AutoRecordPendingDao {

    /** 插入一条待确认数据，返回自增 id */
    @Insert
    suspend fun insert(table: AutoRecordPendingTable): Long

    /** 根据 id 查询单条待确认数据 */
    @Query("SELECT * FROM db_auto_pending WHERE id = :id")
    suspend fun queryById(id: Long): AutoRecordPendingTable?

    /** 查询指定账本的待确认列表（按交易时间倒序） */
    @Query("SELECT * FROM db_auto_pending WHERE books_id = :booksId ORDER BY record_time DESC")
    fun queryPendingFlow(booksId: Long): Flow<List<AutoRecordPendingTable>>

    /** 查询指定账本待确认列表（挂起版，供服务侧一次读取） */
    @Query("SELECT * FROM db_auto_pending WHERE books_id = :booksId")
    suspend fun queryPendingList(booksId: Long): List<AutoRecordPendingTable>

    /** 统计时间窗口内金额与方向相同的条目数量，用于去重 */
    @Query(
        "SELECT COUNT(*) FROM db_auto_pending WHERE books_id = :booksId AND amount = :amount " +
            "AND direction = :direction AND ABS(record_time - :recordTime) <= :windowMs",
    )
    suspend fun countSimilar(
        booksId: Long,
        amount: Long,
        direction: Int,
        recordTime: Long,
        windowMs: Long,
    ): Int

    /** 更新匹配资产 id */
    @Query("UPDATE db_auto_pending SET asset_id = :assetId WHERE id = :id")
    suspend fun updateAssetId(id: Long, assetId: Long)

    /** 更新匹配分类 id */
    @Query("UPDATE db_auto_pending SET type_id = :typeId WHERE id = :id")
    suspend fun updateTypeId(id: Long, typeId: Long)

    /** 按 id 删除 */
    @Query("DELETE FROM db_auto_pending WHERE id = :id")
    suspend fun deleteById(id: Long)

    /** 按 id 列表批量删除 */
    @Query("DELETE FROM db_auto_pending WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)
}
