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
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 自动记账调试日志
 *
 * 记录收到的每一条通知原文，便于用户把真实通知格式反馈回来调规则。
 * 文件：`filesDir/autorecord/raw.log`，超过 [MAX_LINES] 行时只保留最近 [MAX_LINES] 行。
 */
@Singleton
class AutoRecordDebugLog @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    private val mutex = Mutex()

    private val logFile: File
        get() = File(File(context.filesDir, DIR_NAME), FILE_NAME)

    /** 追加一条原始通知记录 */
    suspend fun append(packageName: String, title: String?, text: String?) {
        writeLine(
            "%s|%s|%s|%s".format(
                TIME_FORMATTER.format(Date()),
                packageName,
                title.orEmpty().replace("\n", " "),
                text.orEmpty().replace("\n", " "),
            ),
        )
    }

    /** 追加一条处理失败记录 */
    suspend fun appendFailure(packageName: String, error: String) {
        writeLine(
            "%s|%s|[failure] %s".format(
                TIME_FORMATTER.format(Date()),
                packageName,
                error.replace("\n", " "),
            ),
        )
    }

    /** 追加一条未生成待确认的原因记录 */
    suspend fun appendSkipped(packageName: String, reason: String) {
        writeLine(
            "%s|%s|[skip] %s".format(
                TIME_FORMATTER.format(Date()),
                packageName,
                reason.replace("\n", " "),
            ),
        )
    }

    /** 追加一条服务生命周期事件（不受「记录原始通知」开关影响，便于排查服务是否被系统绑定） */
    suspend fun appendEvent(event: String) {
        writeLine(
            "%s|[service] %s".format(
                TIME_FORMATTER.format(Date()),
                event.replace("\n", " "),
            ),
        )
    }

    /** 读取全部日志内容，不存在时返回空串 */
    suspend fun read(): String = mutex.withLock {
        runCatching {
            val file = logFile
            if (file.exists()) file.readText() else ""
        }.getOrDefault("")
    }

    /** 读取最近 [count] 行 */
    suspend fun readLastLines(count: Int = 50): String {
        val lines = read().lines().filter { it.isNotBlank() }
        return lines.takeLast(count).joinToString(separator = "\n")
    }

    /** 清空日志 */
    suspend fun clear() {
        mutex.withLock {
            runCatching { logFile.delete() }
        }
    }

    private suspend fun writeLine(line: String) {
        mutex.withLock {
            runCatching {
                val file = logFile
                file.parentFile?.mkdirs()
                file.appendText(line + "\n")
                trimIfNeeded(file)
            }
        }
    }

    private fun trimIfNeeded(file: File) {
        val lines = file.readLines()
        if (lines.size <= MAX_LINES) {
            return
        }
        file.writeText(lines.takeLast(MAX_LINES).joinToString(separator = "\n") + "\n")
    }

    private companion object {

        const val DIR_NAME = "autorecord"
        const val FILE_NAME = "raw.log"
        const val MAX_LINES = 500
        val TIME_FORMATTER: SimpleDateFormat = SimpleDateFormat(
            "MM-dd HH:mm:ss",
            Locale.getDefault(),
        )
    }
}