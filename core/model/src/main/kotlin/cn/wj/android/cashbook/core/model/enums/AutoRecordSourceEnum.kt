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

package cn.wj.android.cashbook.core.model.enums

/**
 * 自动记账来源枚举
 *
 * @param code 持久化值
 */
enum class AutoRecordSourceEnum(val code: Int) {

    /** 微信 */
    WECHAT(1),

    /** 支付宝 */
    ALIPAY(2),

    /** 银行 */
    BANK(3),

    /** 其他 */
    OTHER(4),
    ;

    companion object {

        /** 通过持久化 code 查找枚举 */
        fun codeOf(code: Int): AutoRecordSourceEnum {
            return entries.firstOrNull { it.code == code } ?: OTHER
        }
    }
}
