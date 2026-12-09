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

/**
 * 自动记账识别规则
 *
 * @param source 来源
 * @param packagePrefixes 通知来源包名前缀（真实包名可能带后缀，故用前缀匹配）
 * @param titleKeywords 标题关键词，为空表示不限制
 * @param textKeywords 内容关键词，为空表示不限制
 */
data class AutoRecordRule(
    val source: AutoRecordSourceEnum,
    val packagePrefixes: List<String>,
    val titleKeywords: List<String> = emptyList(),
    val textKeywords: List<String> = emptyList(),
) {

    /** 判断该规则是否命中通知 */
    fun matches(packageName: String, title: String, text: String): Boolean {
        if (packagePrefixes.none { packageName.startsWith(it) }) {
            return false
        }
        if (titleKeywords.isEmpty() && textKeywords.isEmpty()) {
            return true
        }
        return titleKeywords.any { title.contains(it) } ||
            textKeywords.any { text.contains(it) }
    }
}

/**
 * 内置自动记账规则表
 *
 * > 新增银行 App 时只在此处补包名前缀，不要在解析器里写分支。
 */
object AutoRecordRules {

    /** 规则列表，按顺序匹配 */
    val RULES: List<AutoRecordRule> = listOf(
        // 微信：普通聊天消息标题是联系人名，故只认标题命中支付关键词的通知（凭证折叠后标题为「服务通知」）
        AutoRecordRule(
            source = AutoRecordSourceEnum.WECHAT,
            packagePrefixes = listOf("com.tencent.mm"),
            titleKeywords = listOf(
                "服务通知",
                "微信支付",
                "微信支付凭证",
                "微信收款",
                "转账",
                "支付成功",
                "收款到账",
            ),
        ),
        // 支付宝：标题五花八门（交易提醒/支付宝/付款成功…），只按包名放行，交给解析器判定金额与方向
        AutoRecordRule(
            source = AutoRecordSourceEnum.ALIPAY,
            packagePrefixes = listOf("com.eg.android.AlipayGphone"),
        ),
        // 银行：各行动账通知文案差异极大，同样只按包名放行
        AutoRecordRule(
            source = AutoRecordSourceEnum.BANK,
            packagePrefixes = listOf(
                // 招商银行
                "com.cmbchina.ccd.pluto.cmbActivity",
                "cmb.pb",
                // 工商银行
                "com.icbc",
                // 建设银行
                "com.chinamworld.main",
                "com.ccb.longjiLife",
                // 民生银行
                "cn.com.cmbc.newmbank",
                // 农业银行
                "com.android.bankabc",
                // 交通银行
                "com.bankcomm",
                // 广发银行
                "com.cgbchina",
                // 浦发银行
                "com.spdb.mobilebank.per",
                // 中信银行
                "com.ecitic.bank.mobile",
                // 平安银行
                "com.pingan.paces.ccms",
                // 中国银行
                "com.chinamworld.bocmbci",
                // 云闪付
                "com.unionpay",
                // 华为钱包（含荣耀）
                "com.huawei.wallet",
                // OPPO 钱包
                "com.coloros.wallet",
                "com.oppo.wallet",
                // vivo 钱包
                "com.vivo.wallet",
                // 三星支付
                "com.samsung.android.spay",
                // 京东金融
                "com.jd.jrapp",
                // 邮政储蓄银行
                "com.yitong.mbank.psbc",
                // 光大银行
                "com.cebbank.mobile.cemb",
                // 华夏银行
                "com.hxb.mobile.client",
                // 小米钱包 / 小米支付（NFC 与小米钱包扫码走这里）
                "com.miui.wallet",
                "com.mipay.wallet",
                "com.xiaomi.wallet",
                "com.miui.pay",
            ),
        ),
    )

    /** 查找命中通知的规则，未命中返回 null */
    fun find(packageName: String, title: String, text: String): AutoRecordRule? {
        return RULES.firstOrNull { it.matches(packageName, title, text) }
    }
}
