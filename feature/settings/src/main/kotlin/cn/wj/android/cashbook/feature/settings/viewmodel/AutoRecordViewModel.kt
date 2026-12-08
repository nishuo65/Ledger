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

package cn.wj.android.cashbook.feature.settings.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.wj.android.cashbook.core.data.helper.auto.AutoRecordDebugLog
import cn.wj.android.cashbook.core.data.helper.auto.AutoRecordPrefs
import cn.wj.android.cashbook.core.data.repository.AutoRecordPendingRepository
import cn.wj.android.cashbook.core.data.repository.BooksRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * 自动记账设置界面 ViewModel
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AutoRecordViewModel @Inject constructor(
    private val autoRecordPrefs: AutoRecordPrefs,
    private val autoRecordDebugLog: AutoRecordDebugLog,
    private val autoRecordPendingRepository: AutoRecordPendingRepository,
    booksRepository: BooksRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AutoRecordUiState())
    val uiState: StateFlow<AutoRecordUiState> = _uiState.asStateFlow()

    init {
        _uiState.value = _uiState.value.copy(
            enabled = autoRecordPrefs.enabled,
            debugLogEnabled = autoRecordPrefs.debugLogEnabled,
        )
        viewModelScope.launch {
            booksRepository.currentBook
                .flatMapLatest { book ->
                    autoRecordPendingRepository.observePending(book.id).map { list -> list.size }
                }
                .collect { count ->
                    _uiState.value = _uiState.value.copy(pendingCount = count)
                }
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(lastLog = autoRecordDebugLog.readLastLines(20))
        }
    }

    /** 切换自动记账开关 */
    fun updateEnabled(enabled: Boolean) {
        autoRecordPrefs.enabled = enabled
        _uiState.value = _uiState.value.copy(enabled = enabled)
    }

    /** 切换调试日志开关 */
    fun updateDebugLogEnabled(enabled: Boolean) {
        autoRecordPrefs.debugLogEnabled = enabled
        _uiState.value = _uiState.value.copy(debugLogEnabled = enabled)
    }

    /** 刷新日志预览 */
    fun refreshLog() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(lastLog = autoRecordDebugLog.readLastLines(20))
        }
    }

    /** 清空调试日志 */
    fun clearLog() {
        viewModelScope.launch {
            autoRecordDebugLog.clear()
            _uiState.value = _uiState.value.copy(lastLog = "")
        }
    }

    /** 读取完整日志用于复制 */
    suspend fun readFullLog(): String = autoRecordDebugLog.read()
}

/**
 * 自动记账界面状态
 *
 * @param enabled 自动记账开关
 * @param debugLogEnabled 调试日志开关
 * @param lastLog 最近日志预览
 * @param pendingCount 当前账本待确认条数
 */
data class AutoRecordUiState(
    val enabled: Boolean = false,
    val debugLogEnabled: Boolean = false,
    val lastLog: String = "",
    val pendingCount: Int = 0,
)