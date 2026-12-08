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

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.wj.android.cashbook.core.design.component.CbHorizontalDivider
import cn.wj.android.cashbook.core.design.component.CbListItem
import cn.wj.android.cashbook.core.design.component.CbScaffold
import cn.wj.android.cashbook.core.design.component.CbTopAppBar
import cn.wj.android.cashbook.core.design.theme.rememberHapticOnClick
import cn.wj.android.cashbook.core.ui.R
import cn.wj.android.cashbook.feature.settings.viewmodel.AutoRecordUiState
import cn.wj.android.cashbook.feature.settings.viewmodel.AutoRecordViewModel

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
    AutoRecordScreen(
        modifier = modifier,
        uiState = uiState,
        onBackClick = onRequestPopBackStack,
        onEnabledChange = viewModel::updateEnabled,
        onDebugLogChange = viewModel::updateDebugLogEnabled,
        onClearLogClick = viewModel::clearLog,
        onRefreshLogClick = viewModel::refreshLog,
    )
}

/**
 * 自动记账设置界面内容
 *
 * @param uiState 界面状态
 * @param onBackClick 返回点击回调
 * @param onEnabledChange 自动记账开关回调
 * @param onDebugLogChange 调试日志开关回调
 * @param onClearLogClick 清空日志回调
 * @param onRefreshLogClick 刷新日志回调
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AutoRecordScreen(
    modifier: Modifier = Modifier,
    uiState: AutoRecordUiState,
    onBackClick: () -> Unit,
    onEnabledChange: (Boolean) -> Unit,
    onDebugLogChange: (Boolean) -> Unit,
    onClearLogClick: () -> Unit,
    onRefreshLogClick: () -> Unit,
) {
    val context = LocalContext.current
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
                            context.startActivity(
                                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
                            )
                        },
                    ),
                    headlineContent = { Text(text = stringResource(id = R.string.auto_record_permission_title)) },
                    supportingContent = { Text(text = stringResource(id = R.string.auto_record_permission_hint)) },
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
                )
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
                    modifier = Modifier.clickable(onClick = rememberHapticOnClick { onClearLogClick() }),
                    headlineContent = { Text(text = stringResource(id = R.string.auto_record_log_clear)) },
                )
            }
            item {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(id = R.string.auto_record_pending_coming_soon),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    )
                }
            }
        }
    }
}