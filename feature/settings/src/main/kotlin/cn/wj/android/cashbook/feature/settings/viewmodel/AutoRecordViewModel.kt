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
import cn.wj.android.cashbook.core.data.repository.AssetRepository
import cn.wj.android.cashbook.core.data.repository.AutoRecordPendingRepository
import cn.wj.android.cashbook.core.data.repository.BooksRepository
import cn.wj.android.cashbook.core.data.repository.TypeRepository
import cn.wj.android.cashbook.core.model.enums.RecordTypeCategoryEnum
import cn.wj.android.cashbook.core.model.enums.TypeLevelEnum
import cn.wj.android.cashbook.core.model.model.AssetModel
import cn.wj.android.cashbook.core.model.model.AutoRecordPendingModel
import cn.wj.android.cashbook.core.model.model.RecordTypeModel
import cn.wj.android.cashbook.domain.usecase.ConfirmAutoRecordUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 自动记账设置界面 ViewModel
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AutoRecordViewModel @Inject constructor(
    private val autoRecordPrefs: AutoRecordPrefs,
    private val autoRecordDebugLog: AutoRecordDebugLog,
    private val autoRecordPendingRepository: AutoRecordPendingRepository,
    private val assetRepository: AssetRepository,
    private val typeRepository: TypeRepository,
    private val confirmAutoRecordUseCase: ConfirmAutoRecordUseCase,
    booksRepository: BooksRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AutoRecordUiState())
    val uiState: StateFlow<AutoRecordUiState> = _uiState.asStateFlow()

    /** 当前账本 id，用于刷新列表 */
    private var currentBooksId: Long = 0L

    init {
        _uiState.value = _uiState.value.copy(
            enabled = autoRecordPrefs.enabled,
            debugLogEnabled = autoRecordPrefs.debugLogEnabled,
            wechatDiagnostic = autoRecordPrefs.wechatDiagnostic,
        )
        viewModelScope.launch {
            booksRepository.currentBook
                .flatMapLatest { book ->
                    currentBooksId = book.id
                    autoRecordPendingRepository.observePending(book.id)
                }
                .collectLatest { list ->
                    _uiState.value = _uiState.value.copy(
                        pendingList = list,
                        pendingCount = list.size,
                    )
                }
        }
        viewModelScope.launch {
            booksRepository.currentBook.collectLatest { book ->
                val assets = runCatching {
                    assetRepository.getVisibleAssetsByBookId(book.id)
                }.getOrDefault(emptyList())
                _uiState.value = _uiState.value.copy(assets = assets)
            }
        }
        viewModelScope.launch {
            typeRepository.allTypeListData
                .map { list ->
                    list.filter { it.typeLevel == TypeLevelEnum.SECOND }.sortedBy { it.sort }
                }
                .collectLatest { types ->
                    _uiState.value = _uiState.value.copy(types = types)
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

    /** 切换微信通知诊断开关 */
    fun updateWechatDiagnostic(enabled: Boolean) {
        autoRecordPrefs.wechatDiagnostic = enabled
        _uiState.value = _uiState.value.copy(wechatDiagnostic = enabled)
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

    /**
     * 确认单条待确认数据入账
     *
     * @return 是否全部成功
     */
    suspend fun confirm(id: Long): Boolean {
        return try {
            confirmAutoRecordUseCase(listOf(id)).failureCount == 0
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            false
        }
    }

    /**
     * 确认全部可入账的待确认数据
     *
     * @return 成功条数
     */
    suspend fun confirmAll(): Int {
        val ids = _uiState.value.pendingList.map { it.id }
        if (ids.isEmpty()) {
            return 0
        }
        return try {
            confirmAutoRecordUseCase(ids).successCount
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            0
        }
    }

    /**
     * 忽略（删除）一条待确认数据
     *
     * @return 是否成功
     */
    suspend fun reject(id: Long): Boolean {
        return try {
            autoRecordPendingRepository.deleteById(id)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            false
        }
    }

    /** 设置待确认数据的资产 */
    suspend fun updateAssetId(id: Long, assetId: Long) {
        runCatching { autoRecordPendingRepository.updateAssetId(id, assetId) }
    }

    /** 设置待确认数据的分类 */
    suspend fun updateTypeId(id: Long, typeId: Long) {
        runCatching { autoRecordPendingRepository.updateTypeId(id, typeId) }
    }
}

/**
 * 自动记账界面状态
 *
 * @param enabled 自动记账开关
 * @param debugLogEnabled 调试日志开关
 * @param lastLog 最近日志预览
 * @param pendingCount 当前账本待确认条数
 * @param pendingList 当前账本待确认列表
 * @param assets 当前账本可用资产
 * @param types 二级分类列表
 */
data class AutoRecordUiState(
    val enabled: Boolean = false,
    val debugLogEnabled: Boolean = false,

    /** 微信通知诊断开关 */
    val wechatDiagnostic: Boolean = false,
    val lastLog: String = "",
    val pendingCount: Int = 0,
    val pendingList: List<AutoRecordPendingModel> = emptyList(),
    val assets: List<AssetModel> = emptyList(),
    val types: List<RecordTypeModel> = emptyList(),
) {

    /** 按方向过滤出可选分类 */
    fun typesOf(direction: Int): List<RecordTypeModel> {
        val category = if (direction == AutoRecordPendingModel.DIRECTION_INCOME) {
            RecordTypeCategoryEnum.INCOME
        } else {
            RecordTypeCategoryEnum.EXPENDITURE
        }
        return types.filter { it.typeCategory == category }
    }

    /** 根据 id 找资产名称 */
    fun assetNameOf(assetId: Long): String? {
        return assets.firstOrNull { it.id == assetId }?.name
    }

    /** 根据 id 找分类名称 */
    fun typeNameOf(typeId: Long): String? {
        return types.firstOrNull { it.id == typeId }?.name
    }
}
