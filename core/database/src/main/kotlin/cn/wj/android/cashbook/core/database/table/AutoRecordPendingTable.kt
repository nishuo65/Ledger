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

package cn.wj.android.cashbook.core.database.table

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 自动记账待确认数据表
 *
 * @param id 主键自增长
 * @param booksId 所属账本 id
 * @param source 来源 1-微信 2-支付宝 3-银行 4-其他
 * @param packageName 通知来源包名
 * @param rawTitle 通知标题（原始）
 * @param rawText 通知内容（原始）
 * @param merchant 商户名称
 * @param amount 金额（单位：分）
 * @param direction 方向 1-支出 2-收入
 * @param recordTime 交易时间
 * @param assetId 匹配资产 id，-1 表示未匹配
 * @param typeId 匹配分类 id，-1 表示未匹配
 * @param createTime 入列时间
 */
@Entity(
    tableName = "db_auto_pending",
    indices = [Index(value = ["books_id", "record_time"])],
)
data class AutoRecordPendingTable(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "books_id") val booksId: Long,
    @ColumnInfo(name = "source") val source: Int,
    @ColumnInfo(name = "package_name") val packageName: String,
    @ColumnInfo(name = "raw_title") val rawTitle: String,
    @ColumnInfo(name = "raw_text") val rawText: String,
    @ColumnInfo(name = "merchant") val merchant: String,
    @ColumnInfo(name = "amount") val amount: Long,
    @ColumnInfo(name = "direction") val direction: Int,
    @ColumnInfo(name = "record_time") val recordTime: Long,
    @ColumnInfo(name = "asset_id") val assetId: Long,
    @ColumnInfo(name = "type_id") val typeId: Long,
    @ColumnInfo(name = "create_time") val createTime: Long,
)
