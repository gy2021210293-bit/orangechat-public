/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.aisay

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

private const val TIMEOUT_MS = 10_000

/**
 * 最小依赖的同步 HTTP POST，只用于 MCP 调用。
 * 项目内 OkHttp 实例由 Koin 管理，MCP poller 跑在 BroadcastReceiver 的 goAsync 协程里，
 * 直接用 HttpURLConnection 避免在 AlarmReceiver 生命周期内引入额外 DI 依赖。
 */
suspend fun httpPost(url: String, bodyJson: String): String = withContext(Dispatchers.IO) {
    val conn = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = TIMEOUT_MS
        readTimeout = TIMEOUT_MS
        setRequestProperty("Content-Type", "application/json")
        setRequestProperty("Accept", "application/json")
        doOutput = true
    }
    try {
        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(bodyJson) }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader(Charsets.UTF_8)?.readText() ?: ""
        if (code !in 200..299) error("MCP HTTP $code: ${text.take(300)}")
        text
    } finally {
        conn.disconnect()
    }
}
