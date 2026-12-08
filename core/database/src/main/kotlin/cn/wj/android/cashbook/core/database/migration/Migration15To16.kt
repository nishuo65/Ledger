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
 * 数据库升级 15 -> 16
 * - 新增 db_auto_pending 表（自动记账待确认列表）
 */
object Migration15To16 : Migration(15, 16) {

    @Language("SQL")
    private const val SQL_CREATE_AUTO_PENDING =
        "CREATE TABLE IF NOT EXISTS db_auto_pending (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "books_id INTEGER NOT NULL, " +
            "source INTEGER NOT NULL, " +
            "package_name TEXT NOT NULL, " +
            "raw_title TEXT NOT NULL, " +
            "raw_text TEXT NOT NULL, " +
            "merchant TEXT NOT NULL, " +
            "amount INTEGER NOT NULL, " +
            "direction INTEGER NOT NULL, " +
            "record_time INTEGER NOT NULL, " +
            "asset_id INTEGER NOT NULL, " +
            "type_id INTEGER NOT NULL, " +
            "create_time INTEGER NOT NULL" +
            ")"

    @Language("SQL")
    private const val SQL_INDEX_AUTO_PENDING =
        "CREATE INDEX IF NOT EXISTS `index_db_auto_pending_books_id_record_time` " +
            "ON `db_auto_pending`(`books_id`, `record_time`)"

    override fun migrate(db: SupportSQLiteDatabase) {
        logger().i("migrate(db)")
        db.execSQL(SQL_CREATE_AUTO_PENDING)
        db.execSQL(SQL_INDEX_AUTO_PENDING)
    }
}
