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

package cn.wj.android.cashbook.autorecord

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import cn.wj.android.cashbook.R
import cn.wj.android.cashbook.core.data.helper.auto.AutoRecordDebugLog
import cn.wj.android.cashbook.core.data.helper.auto.AutoRecordPrefs
import cn.wj.android.cashbook.core.data.helper.auto.AutoRecordRules
import cn.wj.android.cashbook.core.data.repository.AutoRecordPendingRepository
import cn.wj.android.cashbook.core.data.repository.BooksRepository
import cn.wj.android.cashbook.domain.usecase.HandleAutoRecordNotificationUseCase
import cn.wj.android.cashbook.ui.MainActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first

/**
 * 支付通知监听服务
 *
 * 收到通知后交给 [HandleAutoRecordNotificationUseCase] 处理，命中支付通知时写入待确认列表并提醒用户。
 * 所有异常均吞掉，不允许因通知解析失败影响系统通知流。
 */
@AndroidEntryPoint
class PaymentNotificationListenerService : NotificationListenerService() {

    @Inject
    lateinit var handleAutoRecordNotificationUseCase: HandleAutoRecordNotificationUseCase

    @Inject
    lateinit var autoRecordPendingRepository: AutoRecordPendingRepository

    @Inject
    lateinit var booksRepository: BooksRepository

    @Inject
    lateinit var autoRecordPrefs: AutoRecordPrefs

    @Inject
    lateinit var autoRecordDebugLog: AutoRecordDebugLog

    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** 生命周期打点用的 IO 作用域 */
    private val eventScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** 已提示过「不在规则表」的包名，避免每条通知都写一行 */
    private val reportedUnknownPackages: MutableSet<String> =
        java.util.concurrent.ConcurrentHashMap.newKeySet()

    /**
     * 串行化处理锁
     *
     * 支付高峰时支付宝、银行可能在同一秒内连发 2~4 条通知，而「查重 → 写入」不是原子操作：
     * 并发处理会让每条通知都查到「没有重复」从而全部写入（线上实测一笔 0.01 元生成 4 条记录）。
     * 用互斥锁把这段临界区串起来，保证后到的通知一定能看到先到的写入结果。
     */
    private val handleMutex = Mutex()

    /** 最近处理过的通知 key 及其时间戳，用于拦截同一条通知被系统重复投递 */
    private val recentNotificationKeys = java.util.concurrent.ConcurrentHashMap<String, Long>()

    override fun onCreate() {
        super.onCreate()
        autoRecordPrefs.listenerConnected = false
        eventScope.launch { autoRecordDebugLog.appendEvent("onCreate") }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        autoRecordPrefs.listenerConnected = true
        eventScope.launch { autoRecordDebugLog.appendEvent("onListenerConnected 已连接") }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        autoRecordPrefs.listenerConnected = false
        eventScope.launch {
            autoRecordDebugLog.appendEvent("onListenerDisconnected 已断开")
            // 系统主动断开后尝试自动重绑：延迟 1 秒给系统完成状态切换，
            // 请求可能被系统忽略（尤其省电策略生效时），失败也有日志可查
            delay(REBIND_DELAY_MS)
            val rebindOk = runCatching {
                NotificationListenerService.requestRebind(
                    ComponentName(this@PaymentNotificationListenerService, PaymentNotificationListenerService::class.java),
                )
            }.isSuccess
            autoRecordDebugLog.appendEvent("自动重绑 requestRebind ok=$rebindOk")
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        val notification = sbn?.notification ?: return
        val packageName = sbn.packageName ?: return
        val extras = notification.extras ?: return
        val title = extras.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString()
        val text = extras.getCharSequence(android.app.Notification.EXTRA_TEXT)?.toString()
        val bigText = extras.getCharSequence(android.app.Notification.EXTRA_BIG_TEXT)?.toString()
        // 支付宝/银行常把金额、商户放在 EXTRA_BIG_TEXT（展开后才可见），只取 EXTRA_TEXT 会丢金额
        val content = listOfNotNull(text, bigText)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(separator = " ")
            .ifEmpty { null }
        // 微信诊断：只落盘、不参与任何判定，且不受「自动记账」总开关影响。
        // 用于判断微信在本机是否真的投递了支付通知（没有这一行说明微信根本没发通知）
        if (packageName.startsWith("com.tencent.mm") && autoRecordPrefs.wechatDiagnostic) {
            scope.launch {
                autoRecordDebugLog.append(
                    packageName = packageName,
                    title = "【微信诊断】title=${title.orEmpty()}",
                    text = "text=${text.orEmpty()} | big=${bigText.orEmpty()} | key=${sbn.key} " +
                        "| silent=${extras.getBoolean("android.isSilent")} | group=${sbn.groupKey}",
                )
            }
        }
        if (!autoRecordPrefs.enabled) {
            return
        }
        if (content.isNullOrBlank() && title.isNullOrBlank()) {
            return
        }
        val postTime = sbn.postTime
        // 同一条通知被系统重复投递时直接丢弃（银行/小米推送常见同一 key 连发两次）
        if (isDuplicateDelivery(sbn.key)) {
            scope.launch {
                if (autoRecordPrefs.debugLogEnabled) {
                    autoRecordDebugLog.appendSkipped(
                        packageName = packageName,
                        reason = "同一条通知重复投递，已忽略",
                    )
                }
            }
            return
        }
        val rule = AutoRecordRules.find(
            packageName = packageName,
            title = title.orEmpty(),
            text = content.orEmpty(),
        )
        scope.launch {
            handleMutex.withLock {
                runCatching {
                    if (rule == null) {
                        // 非规则包（聊天、系统通知等）不落盘原文，仅对每个包提示一次，避免隐私内容写入日志
                        if (autoRecordPrefs.debugLogEnabled && reportedUnknownPackages.add(packageName)) {
                            autoRecordDebugLog.appendSkipped(
                                packageName = packageName,
                                reason = "包名不在规则表（同包名只提示一次）",
                            )
                        }
                        return@launch
                    }
                    if (autoRecordPrefs.debugLogEnabled) {
                        autoRecordDebugLog.append(
                            packageName = packageName,
                            title = title,
                            text = content,
                        )
                    }
                    val pending = handleAutoRecordNotificationUseCase(
                        packageName = packageName,
                        title = title,
                        text = content,
                        postTime = postTime,
                    ) ?: run {
                        if (autoRecordPrefs.debugLogEnabled) {
                            autoRecordDebugLog.appendSkipped(
                                packageName = packageName,
                                reason = "未识别出金额或判定为重复",
                            )
                        }
                        return@launch
                    }
                    notifyPending(pending.booksId)
                }.onFailure { throwable ->
                    Log.e(TAG, "handle auto record notification failed, pkg=$packageName", throwable)
                    runCatching {
                        autoRecordDebugLog.appendFailure(packageName, throwable.message.orEmpty())
                    }
                }
            }
        }
    }

    /**
     * 判断该通知是否为重复投递
     *
     * 同一 [key] 在 [DUPLICATE_WINDOW_MS] 内再次出现视为重复；过期条目顺手清理，避免无限增长。
     */
    private fun isDuplicateDelivery(key: String?): Boolean {
        if (key.isNullOrBlank()) {
            return false
        }
        val now = android.os.SystemClock.elapsedRealtime()
        val previous = recentNotificationKeys.put(key, now)
        if (recentNotificationKeys.size > MAX_TRACKED_KEYS) {
            recentNotificationKeys.entries.removeAll { now - it.value > DUPLICATE_WINDOW_MS }
        }
        return previous != null && now - previous <= DUPLICATE_WINDOW_MS
    }

    override fun onDestroy() {
        autoRecordPrefs.listenerConnected = false
        scope.cancel()
        super.onDestroy()
    }

    private suspend fun notifyPending(booksId: Long) {
        val count = runCatching {
            autoRecordPendingRepository.queryPendingList(booksId).size
        }.getOrDefault(0)
        if (count <= 0) {
            return
        }
        val context: Context = this
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.auto_record_notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.auto_record_notification_channel_description)
            }
            manager.createNotificationChannel(channel)
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(
                context.getString(R.string.auto_record_notification_title, count),
            )
            .setContentText(context.getString(R.string.auto_record_notification_content))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching {
            manager.notify(NOTIFICATION_ID, notification)
        }
    }

    companion object {

        /** 待确认提醒通知渠道 */
        const val CHANNEL_ID = "auto_record"

        /** 待确认提醒通知 id */
        const val NOTIFICATION_ID = 20020

        /** 同一条通知判重的时间窗口 */
        private const val DUPLICATE_WINDOW_MS = 60_000L

        /** 通知 key 记录上限，超过后清理过期项 */
        private const val MAX_TRACKED_KEYS = 200

        private const val TAG = "AutoRecord"

        /** 断开后等待多久再尝试自动重绑 */
        private const val REBIND_DELAY_MS = 1_000L
    }
}