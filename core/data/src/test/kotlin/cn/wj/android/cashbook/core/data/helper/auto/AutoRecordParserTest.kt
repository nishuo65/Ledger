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
}
