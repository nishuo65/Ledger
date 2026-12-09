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

package cn.wj.android.cashbook.feature.settings.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.net.Uri
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.wj.android.cashbook.core.common.ext.toMoneyString
import cn.wj.android.cashbook.core.design.component.CbAlertDialog
import cn.wj.android.cashbook.core.design.component.CbCard
import cn.wj.android.cashbook.core.design.component.CbHorizontalDivider
import cn.wj.android.cashbook.core.design.component.CbListItem
import cn.wj.android.cashbook.core.design.component.CbScaffold
import cn.wj.android.cashbook.core.design.component.CbTextButton
import cn.wj.android.cashbook.core.design.component.CbTopAppBar
import cn.wj.android.cashbook.core.design.theme.rememberHapticOnClick
import cn.wj.android.cashbook.core.model.enums.AutoRecordSourceEnum
import cn.wj.android.cashbook.core.model.model.AutoRecordPendingModel
import cn.wj.android.cashbook.core.ui.R
import cn.wj.android.cashbook.feature.settings.viewmodel.AutoRecordUiState
import cn.wj.android.cashbook.feature.settings.viewmodel.AutoRecordViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * 自动记账设置界面
 *
 * @param onRequestPopBackStack 导航到上一级
 */
@Composable
internal fun AutoRecordRoute(
    modifier: Modifier = Modifier,
    onRequestPopBackStack: () -> Unit,
    viewModel: AutoRecordViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val confirmFailedText = stringResource(id = R.string.auto_record_pending_confirm_failed)
    val copiedText = stringResource(id = R.string.auto_record_log_copied)
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { }
    AutoRecordScreen(
        modifier = modifier,
        uiState = uiState,
        onBackClick = onRequestPopBackStack,
        onEnabledChange = { enabled ->
            viewModel.updateEnabled(enabled)
            if (enabled) {
                context.requestNotificationPermissionIfNeeded(notificationPermissionLauncher)
            }
        },
        onDebugLogChange = viewModel::updateDebugLogEnabled,
        onWechatDiagnosticChange = viewModel::updateWechatDiagnostic,
        onClearLogClick = viewModel::clearLog,
        onRefreshLogClick = viewModel::refreshLog,
        onConfirmClick = { id ->
            scope.launch {
                val success = viewModel.confirm(id)
                if (!success) {
                    Toast.makeText(context, confirmFailedText, Toast.LENGTH_SHORT).show()
                }
            }
        },
        onConfirmAllClick = {
            scope.launch {
                val successCount = viewModel.confirmAll()
                if (successCount == 0) {
                    Toast.makeText(context, confirmFailedText, Toast.LENGTH_SHORT).show()
                }
            }
        },
        onRejectClick = { id ->
            scope.launch { viewModel.reject(id) }
        },
        onCopyLogClick = {
            scope.launch {
                val log = viewModel.readFullLog()
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                clipboard?.setPrimaryClip(ClipData.newPlainText("cashbook_auto_record_log", log))
                Toast.makeText(context, copiedText, Toast.LENGTH_SHORT).show()
            }
        },
        onAssetSelect = { id, assetId ->
            scope.launch { viewModel.updateAssetId(id, assetId) }
        },
        onTypeSelect = { id, typeId ->
            scope.launch { viewModel.updateTypeId(id, typeId) }
        },
    )
}

/**
 * 自动记账设置界面内容
 *
 * @param uiState 界面状态
 * @param onBackClick 返回点击回调
 * @param onEnabledChange 自动记账开关回调
 * @param onDebugLogChange 调试日志开关回调
 * @param onWechatDiagnosticChange 微信通知诊断开关回调
 * @param onClearLogClick 清空日志回调
 * @param onRefreshLogClick 刷新日志回调
 * @param onConfirmClick 确认单条入账回调
 * @param onConfirmAllClick 全部确认回调
 * @param onRejectClick 忽略单条回调
 * @param onAssetSelect 选择账户回调
 * @param onTypeSelect 选择分类回调
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AutoRecordScreen(
    modifier: Modifier = Modifier,
    uiState: AutoRecordUiState,
    onBackClick: () -> Unit,
    onEnabledChange: (Boolean) -> Unit,
    onDebugLogChange: (Boolean) -> Unit,
    onWechatDiagnosticChange: (Boolean) -> Unit,
    onClearLogClick: () -> Unit,
    onRefreshLogClick: () -> Unit,
    onConfirmClick: (Long) -> Unit = {},
    onConfirmAllClick: () -> Unit = {},
    onRejectClick: (Long) -> Unit = {},
    onAssetSelect: (Long, Long) -> Unit = { _, _ -> },
    onTypeSelect: (Long, Long) -> Unit = { _, _ -> },
    onCopyLogClick: () -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var listenerEnabled by remember { mutableStateOf(context.isListenerEnabled()) }
    var notificationsEnabled by remember { mutableStateOf(context.isNotificationsEnabled()) }
    var listenerConnected by remember { mutableStateOf(context.isListenerConnected()) }
    var batteryUnrestricted by remember { mutableStateOf(context.isIgnoringBatteryOptimizations()) }
    var selectingAssetOf by remember { mutableStateOf<AutoRecordPendingModel?>(null) }
    var selectingTypeOf by remember { mutableStateOf<AutoRecordPendingModel?>(null) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                listenerEnabled = context.isListenerEnabled()
                notificationsEnabled = context.isNotificationsEnabled()
                listenerConnected = context.isListenerConnected()
                batteryUnrestricted = context.isIgnoringBatteryOptimizations()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    CbScaffold(
        modifier = modifier,
        topBar = {
            CbTopAppBar(
                onBackClick = onBackClick,
                title = { Text(text = stringResource(id = R.string.auto_record_title)) },
            )
        },
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
        ) {
            item {
                CbListItem(
                    modifier = Modifier.padding(top = 16.dp),
                    headlineContent = { Text(text = stringResource(id = R.string.auto_record_switch_title)) },
                    supportingContent = { Text(text = stringResource(id = R.string.auto_record_switch_hint)) },
                    trailingContent = {
                        Switch(
                            checked = uiState.enabled,
                            onCheckedChange = onEnabledChange,
                        )
                    },
                )
            }
            item {
                CbListItem(
                    modifier = Modifier.clickable(
                        onClick = rememberHapticOnClick {
                            // 部分机型（HyperOS）打开「单个应用详情页」会直接退回桌面，改走通知使用权列表页
                            val started = runCatching {
                                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                            }.isSuccess
                            if (!started) {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                            .setData(Uri.fromParts("package", context.packageName, null)),
                                    )
                                }
                            }
                        },
                    ),
                    headlineContent = { Text(text = stringResource(id = R.string.auto_record_permission_title)) },
                    supportingContent = {
                        Text(
                            text = stringResource(
                                id = if (listenerEnabled) {
                                    R.string.auto_record_permission_granted
                                } else {
                                    R.string.auto_record_permission_hint
                                },
                            ),
                        )
                    },
                )
            }
            item {
                CbListItem(
                    modifier = Modifier.clickable(
                        onClick = rememberHapticOnClick {
                            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            val started = runCatching { context.startActivity(intent) }.isSuccess
                            if (!started) {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                            .setData(Uri.fromParts("package", context.packageName, null)),
                                    )
                                }
                            }
                        },
                    ),
                    headlineContent = { Text(text = stringResource(id = R.string.auto_record_notification_title)) },
                    supportingContent = {
                        Text(
                            text = stringResource(
                                id = if (notificationsEnabled) {
                                    R.string.auto_record_notification_granted
                                } else {
                                    R.string.auto_record_notification_hint
                                },
                            ),
                        )
                    },
                )
            }
            item {
                CbListItem(
                    modifier = Modifier.clickable(
                        onClick = rememberHapticOnClick {
                            val rebindOk = runCatching {
                                NotificationListenerService.requestRebind(
                                    ComponentName(context.packageName, LISTENER_SERVICE_CLASS),
                                )
                            }.isSuccess
                            Toast.makeText(
                                context,
                                context.getString(
                                    if (rebindOk) {
                                        R.string.auto_record_rebind_done
                                    } else {
                                        R.string.auto_record_rebind_failed
                                    },
                                ),
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                    ),
                    headlineContent = { Text(text = stringResource(id = R.string.auto_record_rebind_title)) },
                    supportingContent = {
                        Text(
                            text = stringResource(
                                id = if (listenerConnected) {
                                    R.string.auto_record_service_connected
                                } else {
                                    R.string.auto_record_service_disconnected
                                },
                            ),
                        )
                    },
                )
            }
            item {
                CbListItem(
                    headlineContent = { Text(text = stringResource(id = R.string.auto_record_guide_title)) },
                    supportingContent = { Text(text = stringResource(id = R.string.auto_record_battery_hint)) },
                )
            }
            item {
                CbListItem(
                    modifier = Modifier.clickable(
                        onClick = rememberHapticOnClick {
                            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                                .setData(Uri.fromParts("package", context.packageName, null))
                            val started = runCatching { context.startActivity(intent) }.isSuccess
                            if (!started) {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                                }
                            }
                        },
                    ),
                    headlineContent = { Text(text = stringResource(id = R.string.auto_record_battery_title)) },
                    supportingContent = {
                        Text(
                            text = stringResource(
                                id = if (batteryUnrestricted) {
                                    R.string.auto_record_battery_granted
                                } else {
                                    R.string.auto_record_battery_hint
                                },
                            ),
                        )
                    },
                )
            }
            item {
                CbListItem(
                    modifier = Modifier.clickable(
                        onClick = rememberHapticOnClick { context.openAutoStartSettings() },
                    ),
                    headlineContent = { Text(text = stringResource(id = R.string.auto_record_autostart_title)) },
                    supportingContent = { Text(text = stringResource(id = R.string.auto_record_autostart_hint)) },
                )
            }
            item {
                CbListItem(
                    modifier = Modifier.clickable(
                        onClick = rememberHapticOnClick {
                            Toast.makeText(context, R.string.auto_record_lock_toast, Toast.LENGTH_LONG).show()
                        },
                    ),
                    headlineContent = { Text(text = stringResource(id = R.string.auto_record_lock_title)) },
                    supportingContent = { Text(text = stringResource(id = R.string.auto_record_lock_hint)) },
                )
            }
            item {
                CbListItem(
                    headlineContent = { Text(text = stringResource(id = R.string.auto_record_debug_title)) },
                    supportingContent = { Text(text = stringResource(id = R.string.auto_record_debug_hint)) },
                    trailingContent = {
                        Switch(
                            checked = uiState.debugLogEnabled,
                            onCheckedChange = onDebugLogChange,
                        )
                    },
                )
            }
            item {
                CbListItem(
                    headlineContent = { Text(text = stringResource(id = R.string.auto_record_wechat_diag_title)) },
                    supportingContent = { Text(text = stringResource(id = R.string.auto_record_wechat_diag_hint)) },
                    trailingContent = {
                        Switch(
                            checked = uiState.wechatDiagnostic,
                            onCheckedChange = onWechatDiagnosticChange,
                        )
                    },
                )
            }
            item {
                CbHorizontalDivider(modifier = Modifier.padding(horizontal = 8.dp))
            }
            item {
                CbListItem(
                    headlineContent = { Text(text = stringResource(id = R.string.auto_record_pending_title)) },
                    supportingContent = {
                        Text(
                            text = stringResource(
                                id = R.string.auto_record_pending_count,
                                uiState.pendingCount,
                            ),
                        )
                    },
                    trailingContent = if (uiState.pendingList.isNotEmpty()) {
                        {
                            CbTextButton(onClick = onConfirmAllClick) {
                                Text(text = stringResource(id = R.string.auto_record_pending_confirm_all))
                            }
                        }
                    } else {
                        null
                    },
                )
            }
            if (uiState.pendingList.isEmpty()) {
                item {
                    Text(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        text = stringResource(id = R.string.auto_record_pending_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    )
                }
            } else {
                items(
                    count = uiState.pendingList.size,
                    key = { index -> uiState.pendingList[index].id },
                ) { index ->
                    val pending = uiState.pendingList[index]
                    PendingItem(
                        pending = pending,
                        assetName = uiState.assetNameOf(pending.assetId),
                        typeName = uiState.typeNameOf(pending.typeId),
                        onAssetClick = { selectingAssetOf = pending },
                        onTypeClick = { selectingTypeOf = pending },
                        onConfirmClick = { onConfirmClick(pending.id) },
                        onRejectClick = { onRejectClick(pending.id) },
                    )
                }
            }
            item {
                CbHorizontalDivider(modifier = Modifier.padding(horizontal = 8.dp))
            }
            item {
                CbListItem(
                    modifier = Modifier.clickable(onClick = rememberHapticOnClick { onRefreshLogClick() }),
                    headlineContent = { Text(text = stringResource(id = R.string.auto_record_log_title)) },
                    supportingContent = {
                        Text(
                            text = uiState.lastLog.ifBlank {
                                stringResource(id = R.string.auto_record_log_empty)
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    },
                )
            }
            item {
                CbListItem(
                    modifier = Modifier.clickable(onClick = rememberHapticOnClick { onCopyLogClick() }),
                    headlineContent = { Text(text = stringResource(id = R.string.auto_record_log_copy)) },
                )
            }
            item {
                CbListItem(
                    modifier = Modifier.clickable(onClick = rememberHapticOnClick { onClearLogClick() }),
                    headlineContent = { Text(text = stringResource(id = R.string.auto_record_log_clear)) },
                )
            }
        }
    }
    selectingAssetOf?.let { pending ->
        SelectDialog(
            title = stringResource(id = R.string.auto_record_pending_select_asset),
            options = uiState.assets.map { it.id to it.name },
            onDismiss = { selectingAssetOf = null },
            onSelect = { assetId ->
                selectingAssetOf = null
                onAssetSelect(pending.id, assetId)
            },
        )
    }
    selectingTypeOf?.let { pending ->
        SelectDialog(
            title = stringResource(id = R.string.auto_record_pending_select_type),
            options = uiState.typesOf(pending.direction).map { it.id to it.name },
            onDismiss = { selectingTypeOf = null },
            onSelect = { typeId ->
                selectingTypeOf = null
                onTypeSelect(pending.id, typeId)
            },
        )
    }
}

/**
 * 待确认条目
 *
 * @param pending 待确认数据
 * @param assetName 匹配到的账户名称
 * @param typeName 匹配到的分类名称
 * @param onAssetClick 点击选择账户回调
 * @param onTypeClick 点击选择分类回调
 * @param onConfirmClick 点击确认回调
 * @param onRejectClick 点击忽略回调
 */
@Composable
private fun PendingItem(
    modifier: Modifier = Modifier,
    pending: AutoRecordPendingModel,
    assetName: String?,
    typeName: String?,
    onAssetClick: () -> Unit,
    onTypeClick: () -> Unit,
    onConfirmClick: () -> Unit,
    onRejectClick: () -> Unit,
) {
    val unsetText = stringResource(id = R.string.auto_record_pending_unset)
    val isIncome = pending.direction == AutoRecordPendingModel.DIRECTION_INCOME
    val amountText = (if (isIncome) "+" else "-") + pending.amount.toMoneyString()
    val amountColor = if (isIncome) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.error
    }
    val sourceText = stringResource(id = pending.source.labelRes())
    val timeText = remember(pending.recordTime) { TIME_FORMAT.format(Date(pending.recordTime)) }
    CbCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    modifier = Modifier.weight(1f),
                    text = pending.merchant.ifBlank { pending.rawTitle },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = amountText,
                    style = MaterialTheme.typography.titleMedium,
                    color = amountColor,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(id = R.string.auto_record_pending_time, timeText, sourceText),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                CbTextButton(
                    modifier = Modifier.weight(1f),
                    onClick = onAssetClick,
                ) {
                    Text(
                        text = stringResource(
                            id = R.string.auto_record_pending_asset,
                            assetName ?: unsetText,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                CbTextButton(
                    modifier = Modifier.weight(1f),
                    onClick = onTypeClick,
                ) {
                    Text(
                        text = stringResource(
                            id = R.string.auto_record_pending_type,
                            typeName ?: unsetText,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                CbTextButton(onClick = onRejectClick) {
                    Text(text = stringResource(id = R.string.auto_record_pending_ignore))
                }
                CbTextButton(onClick = onConfirmClick) {
                    Text(text = stringResource(id = R.string.auto_record_pending_confirm))
                }
            }
        }
    }
}

/**
 * 单选对话框
 *
 * @param title 标题
 * @param options 选项列表，元素为 id 到名称
 * @param onDismiss 关闭回调
 * @param onSelect 选中回调
 */
@Composable
private fun SelectDialog(
    title: String,
    options: List<Pair<Long, String>>,
    onDismiss: () -> Unit,
    onSelect: (Long) -> Unit,
) {
    CbAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title) },
        confirmButton = {
            CbTextButton(onClick = onDismiss) {
                Text(text = stringResource(id = android.R.string.cancel))
            }
        },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                items(count = options.size, key = { index -> options[index].first }) { index ->
                    val option = options[index]
                    CbListItem(
                        modifier = Modifier.clickable { onSelect(option.first) },
                        headlineContent = { Text(text = option.second) },
                    )
                }
            }
        },
    )
}

/** 通知监听服务是否已获得授权 */
/** 监听服务是否已与系统连接（由服务自身写入配置） */
/**
 * 是否已豁免电池优化
 *
 * HyperOS/MIUI 的省电策略会在休眠后杀掉监听服务，落到「无限制」才能长期存活。
 */
private fun Context.isIgnoringBatteryOptimizations(): Boolean = runCatching {
    val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
    powerManager?.isIgnoringBatteryOptimizations(packageName) == true
}.getOrDefault(false)

/**
 * 跳转各厂商的「自启动管理」页
 *
 * 没有统一 API，只能按厂商安全中心组件名尝试，全部失败则回落到应用详情页。
 */
private fun Context.openAutoStartSettings() {
    val candidates = listOf(
        // 小米 / Redmi
        ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
        // 华为 / 荣耀
        ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
        // OPPO / 一加 / realme
        ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
        ComponentName("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"),
        // vivo
        ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
        // 三星
        ComponentName("com.samsung.android.lool", "com.samsung.android.sm.ui.battery.BatteryActivity"),
    )
    val opened = candidates.any { component ->
        runCatching {
            startActivity(Intent().setComponent(component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
    }
    if (!opened) {
        runCatching {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(Uri.fromParts("package", packageName, null)),
            )
        }
    }
}

private fun Context.isListenerConnected(): Boolean {
    return getSharedPreferences("auto_record_prefs", Context.MODE_PRIVATE)
        .getBoolean("listener_connected", false)
}

private fun Context.isListenerEnabled(): Boolean {
    return NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)
}

/**
 * 开启自动记账时申请通知权限
 *
 * Android 13 起缺少 POST_NOTIFICATIONS 时无法弹出待确认提醒。
 */
private fun Context.requestNotificationPermissionIfNeeded(
    launcher: androidx.activity.result.ActivityResultLauncher<String>,
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return
    }
    val granted = ContextCompat.checkSelfPermission(
        this,
        Manifest.permission.POST_NOTIFICATIONS,
    ) == PackageManager.PERMISSION_GRANTED
    if (granted) {
        return
    }
    launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
}

/** 应用通知权限是否已开启 */
private fun Context.isNotificationsEnabled(): Boolean {
    return NotificationManagerCompat.from(this).areNotificationsEnabled()
}

/** 来源展示文案 */
private fun AutoRecordSourceEnum.labelRes(): Int {
    return when (this) {
        AutoRecordSourceEnum.WECHAT -> R.string.auto_record_pending_source_wechat
        AutoRecordSourceEnum.ALIPAY -> R.string.auto_record_pending_source_alipay
        AutoRecordSourceEnum.BANK -> R.string.auto_record_pending_source_bank
        AutoRecordSourceEnum.OTHER -> R.string.auto_record_pending_source_other
    }
}

/** 记录时间展示格式 */
private val TIME_FORMAT = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())

/** 通知监听服务完整类名，跳转系统授权详情页用。 */
private const val LISTENER_SERVICE_CLASS =
    "cn.wj.android.cashbook.autorecord.PaymentNotificationListenerService"