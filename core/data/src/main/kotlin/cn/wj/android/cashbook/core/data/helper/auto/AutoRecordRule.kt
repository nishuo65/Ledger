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
        // 微信
        AutoRecordRule(
            source = AutoRecordSourceEnum.WECHAT,
            packagePrefixes = listOf("com.tencent.mm"),
            titleKeywords = listOf("微信支付", "微信支付凭证", "付款", "收款"),
        ),
        // 支付宝
        AutoRecordRule(
            source = AutoRecordSourceEnum.ALIPAY,
            packagePrefixes = listOf("com.eg.android.AlipayGphone"),
            titleKeywords = listOf("支付宝"),
            textKeywords = listOf("成功付款", "付款成功", "收款"),
        ),
        // 银行
        AutoRecordRule(
            source = AutoRecordSourceEnum.BANK,
            packagePrefixes = listOf(
                "com.cmbchina.ccd.pluto.cmbActivity",
                "com.icbc",
                "com.chinamworld.main",
                "cn.com.cmbc.newmbank",
                "com.android.bankabc",
                "com.bankcomm",
                "com.cgbchina",
                "com.spdb.mobilebank.per",
            ),
        ),
    )

    /** 查找命中通知的规则，未命中返回 null */
    fun find(packageName: String, title: String, text: String): AutoRecordRule? {
        return RULES.firstOrNull { it.matches(packageName, title, text) }
    }
}
