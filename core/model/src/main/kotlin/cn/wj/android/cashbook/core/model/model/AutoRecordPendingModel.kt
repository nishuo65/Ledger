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

package cn.wj.android.cashbook.core.model.model

import cn.wj.android.cashbook.core.model.enums.AutoRecordSourceEnum

/**
 * 自动记账待确认数据模型
 *
 * @param id 主键，0 表示未入库
 * @param booksId 所属账本 id
 * @param source 来源
 * @param packageName 通知来源包名
 * @param rawTitle 通知标题（原始）
 * @param rawText 通知内容（原始）
 * @param merchant 商户
 * @param amount 金额（单位：分）
 * @param direction 方向 1-支出 2-收入
 * @param recordTime 交易时间
 * @param assetId 匹配资产 id，-1 未匹配
 * @param typeId 匹配分类 id，-1 未匹配
 * @param createTime 入列时间
 */
data class AutoRecordPendingModel(
    val id: Long = 0L,
    val booksId: Long,
    val source: AutoRecordSourceEnum,
    val packageName: String,
    val rawTitle: String,
    val rawText: String,
    val merchant: String,
    val amount: Long,
    val direction: Int,
    val recordTime: Long,
    val assetId: Long = -1L,
    val typeId: Long = -1L,
    val createTime: Long = 0L,
) {

    companion object {

        /** 支出方向 */
        const val DIRECTION_EXPENDITURE = 1

        /** 收入方向 */
        const val DIRECTION_INCOME = 2
    }
}
