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
import cn.wj.android.cashbook.core.data.helper.auto.AutoRecordParseResult
import cn.wj.android.cashbook.core.data.helper.auto.AutoRecordParser
import cn.wj.android.cashbook.core.data.repository.AssetRepository
import cn.wj.android.cashbook.core.data.repository.AutoRecordPendingRepository
import cn.wj.android.cashbook.core.data.repository.BooksRepository
import cn.wj.android.cashbook.core.data.repository.RecordRepository
import cn.wj.android.cashbook.core.data.repository.TypeRepository
import cn.wj.android.cashbook.core.model.enums.AssetClassificationEnum
import cn.wj.android.cashbook.core.model.enums.RecordTypeCategoryEnum
import cn.wj.android.cashbook.core.model.enums.TypeLevelEnum
import cn.wj.android.cashbook.core.model.model.AssetModel
import cn.wj.android.cashbook.core.model.model.AutoRecordPendingModel
import cn.wj.android.cashbook.core.model.model.RecordTypeModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.CoroutineContext

/**
 * 处理一条通知：解析、去重、匹配资产与分类后写入待确认列表
 *
 * @return 新写入的待确认数据，[AutoRecordParser] 无法识别或判定为重复时返回 null
 */
@Singleton
class HandleAutoRecordNotificationUseCase @Inject constructor(
    private val autoRecordPendingRepository: AutoRecordPendingRepository,
    private val booksRepository: BooksRepository,
    private val assetRepository: AssetRepository,
    private val typeRepository: TypeRepository,
    private val recordRepository: RecordRepository,
    @Dispatcher(CashbookDispatchers.IO) private val coroutineContext: CoroutineContext,
) {

    /** 串行化锁：保证「查重 → 写入」是原子操作，见 [invoke] 注释 */
    private val mutex = Mutex()

    suspend operator fun invoke(
        packageName: String,
        title: String?,
        text: String?,
        postTime: Long,
    ): AutoRecordPendingModel? {
        // 串行化处理：查重与写入必须原子。支付高峰时同一秒可能来 4 条通知，
        // 并发处理会让每条都查到「无重复」从而全部入库（线上实测一笔 0.01 元生成 4 条）。
        return mutex.withLock {
            handleInternal(packageName, title, text, postTime)
        }
    }

    private suspend fun handleInternal(
        packageName: String,
        title: String?,
        text: String?,
        postTime: Long,
    ): AutoRecordPendingModel? = withContext(coroutineContext) {
        // 1. 解析通知内容
        val result = AutoRecordParser.parse(
            packageName = packageName,
            title = title.orEmpty(),
            text = text.orEmpty(),
            postTime = postTime,
        ) ?: return@withContext null

        val booksId = booksRepository.currentBook.first().id

        // 2. 同金额同方向 3 分钟内去重（微信与银行可能各推一条）
        val duplicated = autoRecordPendingRepository.countSimilar(
            booksId = booksId,
            amount = result.amount,
            direction = result.direction,
            recordTime = postTime,
        )
        if (duplicated > 0) {
            return@withContext null
        }

        // 2.1 已入账去重：同一笔交易的第二条通知可能在用户确认之后才到
        // （支付宝先通知、银行几分钟后才推），此时待确认列表已空，
        // 需要回到正式记录里查同金额记录，避免同一笔钱记两次。
        val windowMs = AutoRecordPendingRepository.SIMILAR_WINDOW_MS
        val alreadyRecorded = recordRepository.queryByTimeAndAmount(
            booksId = booksId,
            startTime = postTime - windowMs,
            endTime = postTime + windowMs,
            amount = result.amount,
        )
        if (alreadyRecorded.isNotEmpty()) {
            return@withContext null
        }

        // 3. 匹配资产与分类
        val assetId = matchAsset(packageName = packageName, booksId = booksId, text = result.remark)
        val typeId = matchType(result)

        val model = AutoRecordPendingModel(
            booksId = booksId,
            source = result.source,
            packageName = packageName,
            rawTitle = title.orEmpty(),
            rawText = text.orEmpty(),
            merchant = result.merchant,
            amount = result.amount,
            direction = result.direction,
            recordTime = postTime,
            assetId = assetId,
            typeId = typeId,
            createTime = System.currentTimeMillis(),
        )
        val id = autoRecordPendingRepository.insert(model)
        model.copy(id = id)
    }

    /**
     * 匹配资产：
     * - 微信：分类为微信的资产
     * - 支付宝：分类为支付宝的资产
     * - 银行：通知中含「尾号 1234」时按卡号后四位匹配，否则不匹配
     */
    private suspend fun matchAsset(packageName: String, booksId: Long, text: String): Long {
        val assets = assetRepository.getVisibleAssetsByBookId(booksId)
        if (assets.isEmpty()) {
            return NO_MATCH_ID
        }
        val classification = when {
            packageName.startsWith("com.tencent.mm") -> AssetClassificationEnum.WECHAT
            packageName.startsWith("com.eg.android.AlipayGphone") -> AssetClassificationEnum.ALIPAY
            else -> null
        }
        if (classification != null) {
            assets.firstOrNull { it.classification == classification }?.let { return it.id }
        }
        // 银行：按卡号后四位匹配
        val tailNumber = TAIL_NUMBER_REGEX.find(text)?.groupValues?.getOrNull(1)
        if (!tailNumber.isNullOrBlank()) {
            assets.firstOrNull { it.cardNo.endsWith(tailNumber) }?.let { return it.id }
        }
        return NO_MATCH_ID
    }

    /**
     * 匹配分类：按关键词命中二级类型名称；未命中时退回排序第一的支出/收入类型
     */
    private suspend fun matchType(result: AutoRecordParseResult): Long {
        val category = if (result.direction == AutoRecordPendingModel.DIRECTION_INCOME) {
            RecordTypeCategoryEnum.INCOME
        } else {
            RecordTypeCategoryEnum.EXPENDITURE
        }
        val typeList = allSecondLevelTypes(category)
        if (typeList.isEmpty()) {
            return typeRepository.getNoNullDefaultRecordType().id
        }
        val content = result.merchant + result.remark
        val hitKeyword = CATEGORY_KEYWORDS.keys.firstOrNull { content.contains(it) }
        if (hitKeyword != null) {
            val aliases = CATEGORY_KEYWORDS.getValue(hitKeyword)
            typeList.firstOrNull { type -> aliases.any { type.name.contains(it) } }?.let {
                return it.id
            }
        }
        return typeList.first().id
    }

    private suspend fun allSecondLevelTypes(category: RecordTypeCategoryEnum): List<RecordTypeModel> {
        return typeRepository.allTypeListData.first()
            .filter { it.typeLevel == TypeLevelEnum.SECOND && it.typeCategory == category }
            .sortedBy { it.sort }
    }

    companion object {

        /** 未匹配到资产或分类时的占位 id */
        const val NO_MATCH_ID = -1L

        /** 通知内容中的卡号后四位 */
        private val TAIL_NUMBER_REGEX = Regex("尾号\\s*(\\d{4})")

        /** 分类关键词表：通知关键词 -> 可能命中的二级分类名别名 */
        private val CATEGORY_KEYWORDS = mapOf(
            "餐饮" to listOf("餐饮", "吃饭", "餐"),
            "交通" to listOf("交通", "出行"),
            "购物" to listOf("购物", "日用"),
            "超市" to listOf("超市", "日用", "购物"),
            "娱乐" to listOf("娱乐", "电影"),
            "医疗" to listOf("医疗", "药"),
            "话费" to listOf("话费", "通信"),
            "房租" to listOf("房租", "住房"),
            "教育" to listOf("教育", "学习"),
        )
    }
}