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

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import cn.wj.android.cashbook.core.model.enums.AssetClassificationEnum
import cn.wj.android.cashbook.core.model.enums.AutoRecordSourceEnum
import cn.wj.android.cashbook.core.model.enums.ClassificationTypeEnum
import cn.wj.android.cashbook.core.model.enums.RecordTypeCategoryEnum
import cn.wj.android.cashbook.core.model.enums.TypeLevelEnum
import cn.wj.android.cashbook.core.model.model.AssetModel
import cn.wj.android.cashbook.core.model.model.AutoRecordPendingModel
import cn.wj.android.cashbook.core.model.model.RecordTypeModel
import cn.wj.android.cashbook.core.testing.util.captureMultiTheme
import cn.wj.android.cashbook.feature.settings.viewmodel.AutoRecordUiState
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "480dpi")
@LooperMode(LooperMode.Mode.PAUSED)
class AutoRecordScreenScreenshotTests {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val wechatAsset = AssetModel(
        id = 1L,
        booksId = 1L,
        name = "微信",
        iconResId = 0,
        totalAmount = 0L,
        billingDate = "",
        repaymentDate = "",
        type = ClassificationTypeEnum.CAPITAL_ACCOUNT,
        classification = AssetClassificationEnum.WECHAT,
        openBank = "",
        cardNo = "",
        remark = "",
        sort = 0,
        modifyTime = 0L,
        balance = 123456L,
    )

    private val foodType = RecordTypeModel(
        id = 2L,
        parentId = 1L,
        name = "餐饮",
        iconName = "vector_food",
        typeLevel = TypeLevelEnum.SECOND,
        typeCategory = RecordTypeCategoryEnum.EXPENDITURE,
        protected = false,
        sort = 0,
        needRelated = false,
    )

    private val pendingMatched = AutoRecordPendingModel(
        id = 10L,
        booksId = 1L,
        source = AutoRecordSourceEnum.WECHAT,
        packageName = "com.tencent.mm",
        rawTitle = "微信支付",
        rawText = "微信支付凭证 ￥25.00",
        merchant = "楼下便利店",
        amount = 2500L,
        direction = AutoRecordPendingModel.DIRECTION_EXPENDITURE,
        recordTime = 1770000000000L,
        assetId = 1L,
        typeId = 2L,
    )

    private val pendingUnmatched = AutoRecordPendingModel(
        id = 11L,
        booksId = 1L,
        source = AutoRecordSourceEnum.BANK,
        packageName = "cmb.pb",
        rawTitle = "招商银行",
        rawText = "您账户3313于12月09日02:19在支付宝快捷支付0.01元",
        merchant = "支付宝快捷支付",
        amount = 1L,
        direction = AutoRecordPendingModel.DIRECTION_EXPENDITURE,
        recordTime = 1770000600000L,
        assetId = -1L,
        typeId = -1L,
    )

    private val baseState = AutoRecordUiState(
        enabled = true,
        debugLogEnabled = false,
        lastLog = "12-09 02:20:14|com.eg.android.AlipayGphone|交易提醒|你有一笔0.01元的支出",
        pendingCount = 0,
        pendingList = emptyList(),
        assets = listOf(wechatAsset),
        types = listOf(foodType),
    )

    @Test
    fun autoRecordScreen_empty_multipleThemes() {
        composeTestRule.captureMultiTheme(
            name = "AutoRecordScreen",
            overrideFileName = "AutoRecordScreen_empty",
        ) {
            AutoRecordScreen(
                uiState = baseState,
                onBackClick = {},
                onEnabledChange = {},
                onDebugLogChange = {},
                onWechatDiagnosticChange = {},
                onClearLogClick = {},
                onRefreshLogClick = {},
            )
        }
    }

    @Test
    fun autoRecordScreen_withPending_multipleThemes() {
        composeTestRule.captureMultiTheme(
            name = "AutoRecordScreen",
            overrideFileName = "AutoRecordScreen_pending",
        ) {
            AutoRecordScreen(
                uiState = baseState.copy(
                    pendingCount = 2,
                    pendingList = listOf(pendingMatched, pendingUnmatched),
                ),
                onBackClick = {},
                onEnabledChange = {},
                onDebugLogChange = {},
                onWechatDiagnosticChange = {},
                onClearLogClick = {},
                onRefreshLogClick = {},
                onConfirmClick = {},
                onConfirmAllClick = {},
                onRejectClick = {},
                onAssetSelect = { _, _ -> },
                onTypeSelect = { _, _ -> },
            )
        }
    }
}
