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
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * [AutoRecordParser] 通知解析测试
 */
class AutoRecordParserTest {

    private val wechat = "com.tencent.mm"
    private val alipay = "com.eg.android.AlipayGphone"
    private val cmbc = "cn.com.cmbc.newmbank"

    @Test
    fun wechat_expenditure_with_symbol_amount() {
        val result = AutoRecordParser.parse(wechat, "微信支付", "付款金额 ¥25.00", 1L)
        assertThat(result).isNotNull()
        assertThat(result!!.source).isEqualTo(AutoRecordSourceEnum.WECHAT)
        assertThat(result.amount).isEqualTo(2500L)
        assertThat(result.direction).isEqualTo(1)
        assertThat(result.merchant).isEqualTo("微信支付")
    }

    @Test
    fun wechat_expenditure_with_receipt_title() {
        val result = AutoRecordParser.parse(wechat, "微信支付凭证", "已支付 ¥12.50，支付方式：零钱", 1L)
        assertThat(result).isNotNull()
        assertThat(result!!.amount).isEqualTo(1250L)
        assertThat(result.direction).isEqualTo(1)
    }

    @Test
    fun alipay_expenditure_with_yuan_amount() {
        val result = AutoRecordParser.parse(alipay, "支付宝", "你已成功付款25.00元", 1L)
        assertThat(result).isNotNull()
        assertThat(result!!.source).isEqualTo(AutoRecordSourceEnum.ALIPAY)
        assertThat(result.amount).isEqualTo(2500L)
        assertThat(result.direction).isEqualTo(1)
    }

    @Test
    fun bank_expenditure_with_rmb_amount_and_merchant() {
        val text = "您尾号1420的储蓄卡于12月08日19:02向星巴克支付人民币25.00元"
        val result = AutoRecordParser.parse(cmbc, "中国民生银行", text, 1L)
        assertThat(result).isNotNull()
        assertThat(result!!.source).isEqualTo(AutoRecordSourceEnum.BANK)
        assertThat(result.amount).isEqualTo(2500L)
        assertThat(result.direction).isEqualTo(1)
        assertThat(result.merchant).isEqualTo("星巴克")
    }

    @Test
    fun wechat_income_when_receiving() {
        val result = AutoRecordParser.parse(wechat, "微信支付", "微信支付收款到账 ￥100.00", 1L)
        assertThat(result).isNotNull()
        assertThat(result!!.amount).isEqualTo(10000L)
        assertThat(result.direction).isEqualTo(2)
    }

    @Test
    fun refund_is_income_and_remark_prefixed() {
        val result = AutoRecordParser.parse(wechat, "微信支付", "退款到账 ¥25.00", 1L)
        assertThat(result).isNotNull()
        assertThat(result!!.direction).isEqualTo(2)
        assertThat(result.remark).isEqualTo("[退款]")
    }

    @Test
    fun verification_code_is_ignored() {
        val result = AutoRecordParser.parse(cmbc, "招商银行", "【招商银行】验证码123456", 1L)
        assertThat(result).isNull()
    }

    @Test
    fun thousand_separator_amount() {
        val result = AutoRecordParser.parse(wechat, "微信支付", "付款金额 ￥1,234.50", 1L)
        assertThat(result).isNotNull()
        assertThat(result!!.amount).isEqualTo(123450L)
    }

    // 以下 4 条为真机抓到的真实通知原文，用于防止规则收紧后回退

    @Test
    fun real_alipay_trade_reminder() {
        val result = AutoRecordParser.parse(
            alipay,
            "交易提醒",
            "你有一笔0.01元的支出，点此查看详情。",
            1L,
        )
        assertThat(result).isNotNull()
        assertThat(result!!.source).isEqualTo(AutoRecordSourceEnum.ALIPAY)
        assertThat(result.amount).isEqualTo(1L)
        assertThat(result.direction).isEqualTo(1)
    }

    @Test
    fun real_cmb_bank_notification() {
        val result = AutoRecordParser.parse(
            "cmb.pb",
            "招商银行",
            "您账户3313于12月09日02:19在支付宝快捷支付0.01元",
            1L,
        )
        assertThat(result).isNotNull()
        assertThat(result!!.source).isEqualTo(AutoRecordSourceEnum.BANK)
        assertThat(result.amount).isEqualTo(1L)
        assertThat(result.direction).isEqualTo(1)
    }

    @Test
    fun real_alipay_income_notification() {
        val result = AutoRecordParser.parse(
            alipay,
            "交易提醒",
            "你有一笔0.01元的收入，点此查看详情。",
            1L,
        )
        assertThat(result).isNotNull()
        assertThat(result!!.direction).isEqualTo(2)
    }

    @Test
    fun wechat_plain_chat_message_is_ignored() {
        val result = AutoRecordParser.parse(wechat, "张三", "我付款了 100元", 1L)
        assertThat(result).isNull()
    }

    @Test
    fun wechat_service_notification_rule_matched() {
        val rule = AutoRecordRules.find(wechat, "服务通知", "微信支付凭证 ¥25.00")
        assertThat(rule).isNotNull()
        assertThat(rule!!.source).isEqualTo(AutoRecordSourceEnum.WECHAT)
    }

    @Test
    fun wechat_chat_message_is_not_matched() {
        assertThat(AutoRecordRules.find(wechat, "张三", "晚上一起吃饭")).isNull()
    }

    @Test
    fun wechat_service_notification_parsed_as_expenditure() {
        val result = AutoRecordParser.parse(wechat, "服务通知", "微信支付 你已支付25.00元", 1L)
        assertThat(result).isNotNull()
        assertThat(result!!.amount).isEqualTo(2500L)
        assertThat(result.direction).isEqualTo(1)
    }


    @Test
    fun huawei_wallet_rule_matched() {
        val rule = AutoRecordRules.find("com.huawei.wallet", "华为钱包", "您已支付25.00元")
        assertThat(rule).isNotNull()
        assertThat(rule!!.source).isEqualTo(AutoRecordSourceEnum.BANK)
    }

    @Test
    fun oppo_wallet_rule_matched() {
        val rule = AutoRecordRules.find("com.coloros.wallet", "钱包", "支付成功 25.00 元")
        assertThat(rule).isNotNull()
        assertThat(rule!!.source).isEqualTo(AutoRecordSourceEnum.BANK)
    }

    @Test
    fun jd_finance_parsed_as_expenditure() {
        val result = AutoRecordParser.parse("com.jd.jrapp", "京东金融", "您已支付25.00元", 1L)
        assertThat(result).isNotNull()
        assertThat(result!!.amount).isEqualTo(2500L)
        assertThat(result.direction).isEqualTo(1)
    }

}
