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

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 自动记账开关与调试日志开关
 *
 * 按项目约定不修改 `core:datastore-proto`，此处使用 SharedPreferences。
 */
@Singleton
class AutoRecordPrefs @Inject constructor(
    @ApplicationContext context: Context,
) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    /** 自动记账总开关，默认关闭 */
    var enabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, false)
        set(value) {
            prefs.edit { putBoolean(KEY_ENABLED, value) }
        }

    /** 调试日志开关，默认关闭 */
    var debugLogEnabled: Boolean
        get() = prefs.getBoolean(KEY_DEBUG_LOG, false)
        set(value) {
            prefs.edit { putBoolean(KEY_DEBUG_LOG, value) }
        }

    /**
     * 微信通知诊断开关，默认关闭
     *
     * 打开后把微信推送的所有通知原文写入调试日志（不受「自动记账」总开关影响），
     * 仅用于判断微信在本机是否真的会投递支付通知，排查完应关闭。
     */
    var wechatDiagnostic: Boolean
        get() = prefs.getBoolean(KEY_WECHAT_DIAGNOSTIC, false)
        set(value) {
            prefs.edit { putBoolean(KEY_WECHAT_DIAGNOSTIC, value) }
        }

    /**
     * 监听服务是否已与系统连接
     *
     * 由 [cn.wj.android.cashbook.autorecord.PaymentNotificationListenerService] 在连接/断开时写入，
     * 用于区分「已授权但服务没跑起来」与「正常工作」两种状态。
     */
    var listenerConnected: Boolean
        get() = prefs.getBoolean(KEY_LISTENER_CONNECTED, false)
        set(value) {
            prefs.edit { putBoolean(KEY_LISTENER_CONNECTED, value) }
        }

    private companion object {

        const val PREF_NAME = "auto_record_prefs"
        const val KEY_ENABLED = "enabled"
        const val KEY_DEBUG_LOG = "debug_log"
        const val KEY_LISTENER_CONNECTED = "listener_connected"
        const val KEY_WECHAT_DIAGNOSTIC = "wechat_diagnostic"
    }
}
