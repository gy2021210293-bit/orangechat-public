/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.stackchan

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * M5Stack CoreS3 桌面机器人（Stack-chan）HTTP 通信客户端.
 */
object StackChanClient {

    private val json = Json { ignoreUnknownKeys = true }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .writeTimeout(5, TimeUnit.SECONDS)
        .build()

    /**
     * 规范化设备 IP/主机地址为完整的 expression URL.
     */
    fun normalizeUrl(rawIp: String): String {
        require(rawIp.isNotBlank()) { "设备 IP 不能为空" }
        var host = rawIp.trim()
            .removePrefix("http://")
            .removePrefix("https://")
            .trimEnd('/')

        // 移除用户可能多余附加的 /expression
        if (host.endsWith("/expression")) {
            host = host.removeSuffix("/expression").trimEnd('/')
        }

        // 处理未加方括号的纯 IPv6 地址（包含冒号但不是 host:port 格式）
        if (host.contains(':') && !host.startsWith('[') && host.count { it == ':' } > 1) {
            host = "[$host]"
        }

        return "http://$host/expression"
    }

    /**
     * 向 CoreS3 机器人发送表情控制指令.
     *
     * @param ip 设备局域网 IP（支持填写纯 IP 如 "192.168.1.3" 或带 http 前缀）
     * @param token 设备通信密钥 (X-Device-Token)
     * @param emotion 表情名称：normal, happy, sad, angry, surprised
     * @param durationMs 持续毫秒数 (500~10000)
     * @param timeoutMs 超时时间，默认 3000ms
     */
    suspend fun sendExpression(
        ip: String,
        token: String,
        emotion: String,
        durationMs: Int = 3000,
        timeoutMs: Int = 3000,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val urlString = normalizeUrl(ip)

            val body = buildJsonObject {
                put("emotion", emotion)
                put("duration_ms", durationMs)
            }.toString()

            val requestBuilder = Request.Builder()
                .url(urlString)
                .post(body.toRequestBody("application/json".toMediaType()))
                .header("Content-Type", "application/json")

            if (token.isNotBlank()) {
                requestBuilder.header("X-Device-Token", token.trim())
            }

            val client = if (timeoutMs != 5000) {
                httpClient.newBuilder()
                    .connectTimeout(timeoutMs.toLong(), TimeUnit.MILLISECONDS)
                    .readTimeout(timeoutMs.toLong(), TimeUnit.MILLISECONDS)
                    .build()
            } else {
                httpClient
            }

            val response = client.newCall(requestBuilder.build()).execute()
            response.use { resp ->
                val responseBody = resp.body.string()

                if (!resp.isSuccessful) {
                    error("HTTP ${resp.code}: ${responseBody.ifBlank { resp.message }}")
                }

                // 严格校验业务层响应 {"ok": true}
                val parsedJson = runCatching { json.parseToJsonElement(responseBody).jsonObject }.getOrNull()
                val isOk = parsedJson?.get("ok")?.jsonPrimitive?.booleanOrNull == true
                if (!isOk) {
                    val errorMsg = parsedJson?.get("error")?.jsonPrimitive?.contentOrNull
                        ?: parsedJson?.get("message")?.jsonPrimitive?.contentOrNull
                        ?: responseBody
                    error("设备返回失败: $errorMsg")
                }

                responseBody
            }
        }
    }
}
