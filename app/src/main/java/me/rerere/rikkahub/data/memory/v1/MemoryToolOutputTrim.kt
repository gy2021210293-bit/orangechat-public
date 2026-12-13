/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.memory.v1

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import me.rerere.ai.ui.UIMessagePart

/**
 * 夜间整理专用的工具返回压缩。
 *
 * 这里生成的是“整理输入副本”：只用于分批与两阶段模型请求，不影响本地聊天记录、
 * 事件来源与证据核验（它们继续使用 [memoryMessageText] 生成的原始清洗内容）。
 *
 * 处理原则（保守、可预测，不猜测插件语义）：
 * - 短结果原样保留；
 * - 超长结果先去除可明确识别的大块 Base64/二进制数据与连续重复载荷，
 *   仍超限再按 JSON 感知或通用首尾截取，并写明这是不完整的工具返回；
 * - 成功/失败/错误/不确定状态、审批状态、“尚无返回”标记一律照录，不推断成败；
 * - 工具返回中的非文本附件只保留类型与可读描述，不代表整理模型看到了内容。
 */
internal const val TOOL_RESULT_MAX_CHARS = 5_000
internal const val TOOL_RESULT_HEAD_CHARS = 3_000
internal const val TOOL_RESULT_TAIL_CHARS = 1_500
private const val MIN_OMITTED_CHARS = 500

private const val REPEATED_LINE_FOLD_THRESHOLD = 10
private const val MAX_STATUS_ERROR_EXCERPTS = 8
private const val MAX_EXCERPT_DEPTH = 4

private val bulkyPayloadRegex = Regex("[A-Za-z0-9+/=_-]{512,}")
private val statusErrorKeys = setOf(
    "iserror", "error", "errormessage", "error_message", "errmsg", "error_code", "errcode",
    "status", "status_code", "code", "retcode",
    "success", "ok", "result_uncertain", "failed", "msg",
)

@OptIn(ExperimentalSerializationApi::class)
private val lenientJson = Json {
    isLenient = true
    allowTrailingComma = true
    ignoreUnknownKeys = true
}

/**
 * 为整理输入副本渲染消息文本：普通正文原样保留，工具调用/返回按整理规则压缩。
 * 兼容当前 [UIMessagePart.Tool] 与旧记录中的 [UIMessagePart.ToolCall]、[UIMessagePart.ToolResult]。
 */
internal fun consolidationMessageText(parts: List<UIMessagePart>): String =
    parts.mapNotNull(::consolidationMessagePartText).joinToString("\n")

private fun consolidationMessagePartText(part: UIMessagePart): String? = when (part) {
    is UIMessagePart.Text -> part.text
    is UIMessagePart.Reasoning -> null
    is UIMessagePart.Tool -> renderConsolidatedTool(part)
    is UIMessagePart.ToolCall -> "工具 ${part.toolName} 参数：${part.arguments}"
    is UIMessagePart.ToolResult ->
        "工具 ${part.toolName} 参数：${part.arguments} 返回：${consolidateToolResultText(part.content.toString())}"
    else -> null
}

private fun renderConsolidatedTool(part: UIMessagePart.Tool): String = buildString {
    appendLine("工具 ${part.toolName} 参数：${part.input}")
    appendLine("审批状态：${part.approvalState}")
    if (part.output.isNotEmpty()) {
        val rendered = part.output.mapNotNull(::toolOutputPartText).joinToString("\n")
        append("工具返回：${consolidateToolResultText(rendered)}")
    } else {
        append("（尚无返回内容）")
    }
}

private fun toolOutputPartText(part: UIMessagePart): String? = when (part) {
    is UIMessagePart.Text -> part.text
    is UIMessagePart.Reasoning -> null
    is UIMessagePart.Tool -> renderConsolidatedTool(part)
    is UIMessagePart.ToolCall -> "工具 ${part.toolName} 参数：${part.arguments}"
    is UIMessagePart.ToolResult ->
        "工具 ${part.toolName} 参数：${part.arguments} 返回：${consolidateToolResultText(part.content.toString())}"
    is UIMessagePart.Image -> "[工具返回包含图片附件，整理模型未查看图片内容]${describeMediaUrl(part.url)}"
    is UIMessagePart.Video -> "[工具返回包含视频附件，整理模型未查看视频内容]${describeMediaUrl(part.url)}"
    is UIMessagePart.Audio -> "[工具返回包含音频附件，整理模型未收听音频内容]${describeMediaUrl(part.url)}"
    is UIMessagePart.VoiceMessage -> buildString {
        append("[工具返回包含语音消息附件，整理模型未收听原文]")
        if (part.transcript.isNotBlank()) append("转写文本：${part.transcript}")
    }
    is UIMessagePart.Document ->
        "[工具返回包含文档附件，整理模型未读取文档原文]文件名：${part.fileName}（${part.mime}）"
    else -> "[工具返回包含类型为 ${part::class.simpleName} 的非文本附件，内容未展示给整理模型]"
}

private fun describeMediaUrl(url: String): String = when {
    url.isBlank() -> "（无地址）"
    url.startsWith("data:") -> "内联数据（mime: ${url.removePrefix("data:").substringBefore(';').take(40)}）已省略"
    url.length <= 300 -> "地址：$url"
    else -> "地址过长已省略（共 ${url.length} 字符）"
}

/**
 * 压缩单条工具返回文本：
 * 1. 未超过 [TOOL_RESULT_MAX_CHARS] 时原样返回；
 * 2. 先去除大块 Base64/二进制数据并折叠连续重复行；
 * 3. 仍超限时首尾截取，可解析为 JSON 时额外照录可识别的状态/错误字段。
 */
internal fun consolidateToolResultText(raw: String): String {
    if (raw.length <= TOOL_RESULT_MAX_CHARS) return raw
    val binaryStripped = stripBulkyBinaryPayloads(raw)
    val stripped = foldRepeatedTechnicalLines(binaryStripped)
    if (stripped.length <= TOOL_RESULT_MAX_CHARS) return stripped
    return truncateToolResultWithNotice(stripped, rawSource = binaryStripped, fallbackRaw = raw)
}

private fun truncateToolResultWithNotice(
    text: String,
    rawSource: String = text,
    fallbackRaw: String = text,
): String {
    val omitted = text.length - TOOL_RESULT_HEAD_CHARS - TOOL_RESULT_TAIL_CHARS
    if (omitted < MIN_OMITTED_CHARS) return text
    val head = safeSubstring(text, 0, TOOL_RESULT_HEAD_CHARS)
    val tail = safeSubstring(text, text.length - TOOL_RESULT_TAIL_CHARS, text.length)
    val body = buildString {
        append(head)
        appendLine()
        appendLine("……（此处省略约 $omitted 字符）……")
        append(tail)
    }
    val root = runCatching { lenientJson.parseToJsonElement(rawSource) }.getOrNull()
        ?: runCatching { lenientJson.parseToJsonElement(fallbackRaw) }.getOrNull()
        ?: runCatching { lenientJson.parseToJsonElement(text) }.getOrNull()
    val statusExcerpts = root?.let { extractStatusErrorExcerpts(it, head, tail) }.orEmpty()
    if (statusExcerpts.isEmpty()) return body
    return buildString {
        append(body)
        appendLine()
        appendLine("[以下为原文中可识别的状态/错误信息摘录（原文照录）]：")
        statusExcerpts.forEach { appendLine("- $it") }
    }
}

private fun stripBulkyBinaryPayloads(text: String): String =
    bulkyPayloadRegex.replace(text) { match ->
        "[已省略大块二进制/Base64数据，约 ${match.value.length} 字符]"
    }

private fun foldRepeatedTechnicalLines(text: String): String {
    val lines = text.split('\n')
    if (lines.size < REPEATED_LINE_FOLD_THRESHOLD) return text
    val out = mutableListOf<String>()
    var i = 0
    while (i < lines.size) {
        if (lines[i].isBlank()) {
            var j = i
            while (j < lines.size && lines[j].isBlank()) j++
            out += ""
            i = j
            continue
        }
        var j = i
        while (j < lines.size && lines[j] == lines[i]) j++
        val run = j - i
        if (run >= REPEATED_LINE_FOLD_THRESHOLD) {
            out += lines[i]
            out += "……（以上内容连续重复 $run 次，已折叠省略）……"
        } else {
            out += lines.subList(i, j)
        }
        i = j
    }
    return out.joinToString("\n")
}

/**
 * 从 JSON 工具返回中照录可明确识别的状态/错误字段（逐字摘录，不做推断），
 * 保证首尾截取不会丢掉散落在原文中部的成败信息。
 * 避开已在 head 或 tail 中呈现的内容，避免重复与配额挤占。
 */
private fun extractStatusErrorExcerpts(root: JsonElement, head: String, tail: String): List<String> {
    val excerpts = mutableListOf<String>()
    fun walk(element: JsonElement, depth: Int) {
        if (excerpts.size >= MAX_STATUS_ERROR_EXCERPTS || depth > MAX_EXCERPT_DEPTH) return
        when (element) {
            is JsonObject -> for ((key, value) in element) {
                if (key.lowercase() in statusErrorKeys) {
                    if (!isStatusAlreadyVisible(key, value, head, tail)) {
                        excerpts.add("$key: ${safeSubstring(value.toString(), 0, 500)}")
                        if (excerpts.size >= MAX_STATUS_ERROR_EXCERPTS) return
                    }
                }
                walk(value, depth + 1)
                if (excerpts.size >= MAX_STATUS_ERROR_EXCERPTS) return
            }
            is JsonArray -> for (item in element) {
                walk(item, depth + 1)
                if (excerpts.size >= MAX_STATUS_ERROR_EXCERPTS) return
            }
            else -> Unit
        }
    }
    walk(root, 0)
    return excerpts
}

private fun isStatusAlreadyVisible(key: String, value: JsonElement, head: String, tail: String): Boolean {
    val valContent = when (value) {
        is JsonPrimitive -> value.content
        else -> value.toString()
    }.trim()
    if (valContent.isEmpty()) return false
    fun visibleIn(text: String): Boolean {
        var idx = 0
        while (idx < text.length) {
            val keyIdx = text.indexOf(key, idx, ignoreCase = true)
            if (keyIdx < 0) break
            val limit = (keyIdx + key.length + 60).coerceAtMost(text.length)
            val window = text.substring(keyIdx + key.length, limit)
            if (window.contains(':')) {
                val afterColon = window.substringAfter(':').trimStart().trimStart('"', '\'')
                val compareLen = valContent.length.coerceAtMost(30)
                if (afterColon.regionMatches(0, valContent, 0, compareLen, ignoreCase = true)) {
                    return true
                }
            }
            idx = keyIdx + key.length
        }
        return false
    }
    return visibleIn(head) || visibleIn(tail)
}

/** 按 Unicode 字符边界截取，不切坏代理对。 */
private fun safeSubstring(text: String, startRaw: Int, endRaw: Int): String {
    var s = startRaw.coerceIn(0, text.length)
    var e = endRaw.coerceIn(s, text.length)
    if (s > 0 && s < text.length && text[s].isLowSurrogate() && text[s - 1].isHighSurrogate()) s++
    if (e in (s + 1) until text.length && text[e - 1].isHighSurrogate() && text[e].isLowSurrogate()) e--
    return if (e <= s) "" else text.substring(s, e)
}
