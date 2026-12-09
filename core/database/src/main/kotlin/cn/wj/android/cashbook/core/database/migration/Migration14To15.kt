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

package cn.wj.android.cashbook.core.database.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import cn.wj.android.cashbook.core.common.ext.logger
import org.intellij.lang.annotations.Language

/**
 * 数据库升级 14 -> 15
 * - 删除 db_asset.invisible 列（不可见资产功能已移除，所有资产一律可见）
 *
 * > 重建表采用「建新表 -> 拷数据 -> 删旧表 -> 改名」四步紧邻写法
 */
object Migration14To15 : Migration(14, 15) {

    @Language("SQL")
    private const val SQL_CREATE_ASSET_NEW =
        "CREATE TABLE IF NOT EXISTS db_asset_new (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
            "books_id INTEGER NOT NULL, " +
            "name TEXT NOT NULL, " +
            "balance INTEGER NOT NULL, " +
            "total_amount INTEGER NOT NULL, " +
            "billing_date TEXT NOT NULL, " +
            "repayment_date TEXT NOT NULL, " +
            "type INTEGER NOT NULL, " +
            "classification INTEGER NOT NULL, " +
            "open_bank TEXT NOT NULL, " +
            "card_no TEXT NOT NULL, " +
            "remark TEXT NOT NULL, " +
            "sort INTEGER NOT NULL, " +
            "modify_time INTEGER NOT NULL" +
            ")"

    @Language("SQL")
    private const val SQL_COPY_ASSET =
        "INSERT INTO db_asset_new (id, books_id, name, balance, total_amount, billing_date, " +
            "repayment_date, type, classification, open_bank, card_no, remark, sort, modify_time) " +
            "SELECT id, books_id, name, balance, total_amount, billing_date, " +
            "repayment_date, type, classification, open_bank, card_no, remark, sort, modify_time " +
            "FROM db_asset"

    @Language("SQL")
    private const val SQL_DROP_ASSET = "DROP TABLE db_asset"

    @Language("SQL")
    private const val SQL_RENAME_ASSET = "ALTER TABLE db_asset_new RENAME TO db_asset"

    @Language("SQL")
    private const val SQL_INDEX_ASSET_BOOKS_ID =
        "CREATE INDEX IF NOT EXISTS `index_db_asset_books_id` ON `db_asset`(`books_id`)"

    override fun migrate(db: SupportSQLiteDatabase) {
        logger().i("migrate(db)")
        db.execSQL(SQL_CREATE_ASSET_NEW)
        db.execSQL(SQL_COPY_ASSET)
        db.execSQL(SQL_DROP_ASSET)
        db.execSQL(SQL_RENAME_ASSET)
        db.execSQL(SQL_INDEX_ASSET_BOOKS_ID)
    }
}
