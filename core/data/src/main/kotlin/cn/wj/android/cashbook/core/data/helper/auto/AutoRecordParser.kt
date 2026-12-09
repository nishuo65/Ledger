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

package cn.wj.android.cashbook.core.data.helper.auto

import cn.wj.android.cashbook.core.model.enums.AutoRecordSourceEnum
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 解析结果
 *
 * @param source 来源
 * @param amount 金额（单位：分）
 * @param direction 方向 1-支出 2-收入
 * @param merchant 商户
 * @param remark 备注（已带前缀，如 [退款]）
 */
data class AutoRecordParseResult(
    val source: AutoRecordSourceEnum,
    val amount: Long,
    val direction: Int,
    val merchant: String,
    val remark: String,
)

/**
 * 支付通知解析器
 *
 * 纯逻辑、无 Android 依赖，便于单元测试。
 */
object AutoRecordParser {

    /** 支出方向 */
    private const val DIRECTION_EXPENDITURE = 1

    /** 收入方向 */
    private const val DIRECTION_INCOME = 2

    /** 退款标记 */
    private const val REFUND_KEYWORD = "退款"

    /** 命中即忽略的通知关键词 */
    private val IGNORE_KEYWORDS = listOf("验证码", "账单提醒", "还款提醒", "额度", "理财")

    /** 收入方向关键词 */
    private val INCOME_KEYWORDS = listOf("收款", "入账", "转入", "退款", "到账", "收入")

    /** 支出方向关键词 */
    private val EXPENDITURE_KEYWORDS = listOf("支付", "付款", "消费", "扣款", "转出", "支出")

    /** 判断方向前需要剔除的品牌词，避免把「微信支付」当成支出动词 */
    private val BRAND_KEYWORDS = listOf(
        "微信支付凭证",
        "微信支付",
        "支付宝",
        "云闪付",
        "网上银行",
    )

    /** 带货币符号的金额：¥25.00、￥1,234.50 */
    private val SYMBOL_AMOUNT = Regex("[¥￥]\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)")

    /** 人民币 25.00 */
    private val RMB_AMOUNT = Regex("人民币\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)")

    /** 25.00 元 */
    private val YUAN_AMOUNT = Regex("([0-9][0-9,]*(?:\\.[0-9]{1,2})?)\\s*元")

    /** 商户提取规则，按顺序尝试 */
    private val MERCHANT_REGEXES = listOf(
        Regex("向(?<m>[^，。；\\s]{1,20}?)支付"),
        Regex("在(?<m>[^，。；\\s]{1,20}?)(?:消费|付款)"),
        Regex("商户[:：]\\s*(?<m>[^，。；\\s]{1,20})"),
        Regex("收款方[:：]\\s*(?<m>[^，。；\\s]{1,20})"),
    )

    /**
     * 解析通知
     *
     * @param packageName 通知来源包名
     * @param title 通知标题
     * @param text 通知内容
     * @param postTime 通知时间
     * @return 解析结果，不匹配或无需记录时返回 null
     */
    fun parse(
        packageName: String,
        title: String,
        text: String,
        postTime: Long,
    ): AutoRecordParseResult? {
        val content = "$title $text"
        // 排除无关通知
        if (IGNORE_KEYWORDS.any { content.contains(it) }) {
            return null
        }
        // 匹配规则
        val rule = AutoRecordRules.find(packageName, title, text) ?: return null
        // 金额
        val amount = extractAmount(content) ?: return null
        if (amount <= 0L) {
            return null
        }
        // 方向：先剔除品牌词，避免「微信支付」误判为支出
        var normalized = content
        BRAND_KEYWORDS.forEach { normalized = normalized.replace(it, "") }
        val isIncome = INCOME_KEYWORDS.any { normalized.contains(it) }
        val isExpenditure = EXPENDITURE_KEYWORDS.any { normalized.contains(it) }
        val direction = if (isIncome && !isExpenditure) DIRECTION_INCOME else DIRECTION_EXPENDITURE
        // 商户
        val merchant = extractMerchant(content) ?: defaultMerchant(rule.source)
        // 备注
        val remark = if (content.contains(REFUND_KEYWORD)) "[$REFUND_KEYWORD]" else ""
        return AutoRecordParseResult(
            source = rule.source,
            amount = amount,
            direction = direction,
            merchant = merchant,
            remark = remark,
        )
    }

    /** 提取金额并转换为分，找不到返回 null */
    internal fun extractAmount(content: String): Long? {
        val raw = sequenceOf(SYMBOL_AMOUNT, RMB_AMOUNT, YUAN_AMOUNT)
            .mapNotNull { it.find(content)?.groupValues?.get(1) }
            .firstOrNull()
            ?: return null
        val value = raw.replace(",", "")
        return try {
            BigDecimal(value)
                .multiply(BigDecimal(100))
                .setScale(0, RoundingMode.HALF_UP)
                .toLong()
        } catch (e: NumberFormatException) {
            null
        }
    }

    /** 提取商户名 */
    internal fun extractMerchant(content: String): String? {
        return MERCHANT_REGEXES
            .mapNotNull { it.find(content)?.groupValues?.get(1)?.trim() }
            .firstOrNull { it.isNotBlank() }
    }

    /** 来源默认商户名 */
    private fun defaultMerchant(source: AutoRecordSourceEnum): String {
        return when (source) {
            AutoRecordSourceEnum.WECHAT -> "微信支付"
            AutoRecordSourceEnum.ALIPAY -> "支付宝"
            AutoRecordSourceEnum.BANK -> "银行"
            AutoRecordSourceEnum.OTHER -> "未知"
        }
    }
}
