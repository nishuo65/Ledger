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

package cn.wj.android.cashbook.domain.usecase

import cn.wj.android.cashbook.core.data.repository.AutoRecordPendingRepository
import cn.wj.android.cashbook.core.model.enums.AssetClassificationEnum
import cn.wj.android.cashbook.core.model.enums.ClassificationTypeEnum
import cn.wj.android.cashbook.core.model.enums.RecordTypeCategoryEnum
import cn.wj.android.cashbook.core.model.enums.TypeLevelEnum
import cn.wj.android.cashbook.core.model.model.AutoRecordPendingModel
import cn.wj.android.cashbook.core.testing.data.createAssetModel
import cn.wj.android.cashbook.core.testing.data.createRecordModel
import cn.wj.android.cashbook.core.testing.data.createRecordTypeModel
import cn.wj.android.cashbook.core.testing.repository.FakeAssetRepository
import cn.wj.android.cashbook.core.testing.repository.FakeBooksRepository
import cn.wj.android.cashbook.core.testing.repository.FakeRecordRepository
import cn.wj.android.cashbook.core.testing.repository.FakeTypeRepository
import cn.wj.android.cashbook.core.testing.util.TestDispatcherRule
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs

/**
 * 通知处理用例测试
 *
 * 覆盖去重两条路径：同金额待确认已存在、同金额已确认入账。
 */
class HandleAutoRecordNotificationUseCaseTest {

    @get:Rule
    val dispatcherRule = TestDispatcherRule()

    private lateinit var pendingRepository: FakeAutoRecordPendingRepository
    private lateinit var recordRepository: FakeRecordRepository
    private lateinit var assetRepository: FakeAssetRepository
    private lateinit var typeRepository: FakeTypeRepository
    private lateinit var useCase: HandleAutoRecordNotificationUseCase

    /** 支付宝「交易提醒」原文（真实抓包内容） */
    private val alipayTitle = "交易提醒"
    private val alipayText = "你有一笔0.01元的支出，点击查看详情。"
    private val alipayPackage = "com.eg.android.AlipayGphone"

    @Before
    fun setup() {
        pendingRepository = FakeAutoRecordPendingRepository()
        recordRepository = FakeRecordRepository()
        assetRepository = FakeAssetRepository()
        typeRepository = FakeTypeRepository()

        assetRepository.addAsset(
            createAssetModel(
                id = 10L,
                name = "支付宝余额",
                type = ClassificationTypeEnum.CAPITAL_ACCOUNT,
                classification = AssetClassificationEnum.ALIPAY,
            ),
        )
        typeRepository.addType(
            createRecordTypeModel(
                id = 20L,
                name = "餐饮",
                typeLevel = TypeLevelEnum.SECOND,
                typeCategory = RecordTypeCategoryEnum.EXPENDITURE,
                sort = 0,
            ),
        )

        useCase = HandleAutoRecordNotificationUseCase(
            autoRecordPendingRepository = pendingRepository,
            booksRepository = FakeBooksRepository(),
            assetRepository = assetRepository,
            typeRepository = typeRepository,
            recordRepository = recordRepository,
            coroutineContext = dispatcherRule.testDispatcher,
        )
    }

    @Test
    fun when_no_duplicate_then_pending_inserted() = runTest {
        val result = useCase(alipayPackage, alipayTitle, alipayText, POST_TIME)

        assertThat(result).isNotNull()
        assertThat(result!!.amount).isEqualTo(1L)
        assertThat(result.assetId).isEqualTo(10L)
        assertThat(result.typeId).isEqualTo(20L)
        assertThat(pendingRepository.all).hasSize(1)
    }

    @Test
    fun when_similar_pending_exists_then_returns_null() = runTest {
        useCase(alipayPackage, alipayTitle, alipayText, POST_TIME)
        // 银行几分钟后推送同一笔，金额相同、时间在窗口内
        val second = useCase(
            "cmb.pb",
            "招商银行",
            "您账户3313于12月09日在支付宝快捷支付0.01元",
            POST_TIME + 60_000L,
        )

        assertThat(second).isNull()
        assertThat(pendingRepository.all).hasSize(1)
    }

    @Test
    fun when_record_already_confirmed_then_returns_null() = runTest {
        // 用户已确认入账，第二条通知（银行）随后才到
        recordRepository.addRecord(
            createRecordModel(
                id = 1L,
                booksId = 1L,
                amount = 1L,
                finalAmount = 1L,
                remark = "支付宝",
                recordTime = POST_TIME,
            ),
        )

        val result = useCase(
            "cmb.pb",
            "招商银行",
            "您账户3313于12月09日在支付宝快捷支付0.01元",
            POST_TIME + 60_000L,
        )

        assertThat(result).isNull()
        assertThat(pendingRepository.all).isEmpty()
    }

    @Test
    fun when_record_outside_window_then_pending_inserted() = runTest {
        recordRepository.addRecord(
            createRecordModel(
                id = 1L,
                booksId = 1L,
                amount = 1L,
                finalAmount = 1L,
                recordTime = POST_TIME - 10 * 60_000L,
            ),
        )

        val result = useCase(alipayPackage, alipayTitle, alipayText, POST_TIME)

        assertThat(result).isNotNull()
        assertThat(pendingRepository.all).hasSize(1)
    }

    @Test
    fun when_package_not_in_rules_then_returns_null() = runTest {
        val result = useCase(
            "com.tencent.mobileqq",
            "张三",
            "在吗",
            POST_TIME,
        )

        assertThat(result).isNull()
        assertThat(pendingRepository.all).isEmpty()
    }

    private class FakeAutoRecordPendingRepository : AutoRecordPendingRepository {

        val all = mutableListOf<AutoRecordPendingModel>()

        private val flow = MutableStateFlow<List<AutoRecordPendingModel>>(emptyList())
        private var nextId = 1L

        override suspend fun insert(model: AutoRecordPendingModel): Long {
            val id = nextId++
            all.add(model.copy(id = id))
            flow.value = all.toList()
            return id
        }

        override fun observePending(booksId: Long): Flow<List<AutoRecordPendingModel>> = flow

        override suspend fun queryPendingList(booksId: Long): List<AutoRecordPendingModel> {
            return all.filter { it.booksId == booksId }
        }

        override suspend fun queryById(id: Long): AutoRecordPendingModel? {
            return all.firstOrNull { it.id == id }
        }

        /** 复刻真实 DAO 语义：同账本 + 同金额 + 同方向 + 时间窗口内 */
        override suspend fun countSimilar(
            booksId: Long,
            amount: Long,
            direction: Int,
            recordTime: Long,
            windowMs: Long,
        ): Int {
            return all.count {
                it.booksId == booksId &&
                    it.amount == amount &&
                    it.direction == direction &&
                    abs(it.recordTime - recordTime) <= windowMs
            }
        }

        override suspend fun updateAssetId(id: Long, assetId: Long) {
            val index = all.indexOfFirst { it.id == id }
            if (index >= 0) all[index] = all[index].copy(assetId = assetId)
        }

        override suspend fun updateTypeId(id: Long, typeId: Long) {
            val index = all.indexOfFirst { it.id == id }
            if (index >= 0) all[index] = all[index].copy(typeId = typeId)
        }

        override suspend fun deleteById(id: Long) {
            all.removeAll { it.id == id }
            flow.value = all.toList()
        }

        override suspend fun deleteByIds(ids: List<Long>) {
            all.removeAll { it.id in ids }
            flow.value = all.toList()
        }
    }

    private companion object {

        /** 2026-12-09 13:37:44 UTC+8 */
        const val POST_TIME = 1796794664000L
    }
}
