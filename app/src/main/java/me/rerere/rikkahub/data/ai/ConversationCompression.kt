/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.ai

import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessageAnnotation
import me.rerere.rikkahub.utils.applyPlaceholders

/** 压缩提示词中上次摘要的占位符名 */
const val COMPRESS_PROMPT_PREVIOUS_SUMMARY_PLACEHOLDER = "previous_summary"

fun UIMessage.isCompressionSummary(): Boolean =
    annotations.any { it is UIMessageAnnotation.CompressionSummary }

/**
 * 从消息流中摘出压缩摘要消息, 返回 (摘要列表, 其余消息), 均保持原有顺序
 */
internal fun List<UIMessage>.extractCompressionSummaries(): Pair<List<UIMessage>, List<UIMessage>> =
    partition { it.isCompressionSummary() }

/**
 * 将上次压缩的摘要组装为注入块; 无摘要时返回空串。
 * 块内自带合并指令与长度上限, 使自定义模板缺占位符的兜底路径同样生效。
 */
internal fun buildPreviousSummaryBlock(summaries: List<UIMessage>, targetTokens: Int): String {
    val texts = summaries.map { it.toText().trim() }.filter { it.isNotBlank() }
    if (texts.isEmpty()) return ""
    return buildString {
        appendLine("上次压缩时生成的摘要如下：")
        appendLine("<previous_summary>")
        texts.forEachIndexed { index, text ->
            if (index > 0) appendLine()
            append(text)
        }
        appendLine()
        appendLine("</previous_summary>")
        append(
            "请以上面这份摘要为基础，与 <conversation> 中的新内容合并为一份新摘要；" +
                "允许删减旧摘要中已不再重要的内容，但其中仍然重要的事实、约定与未完话题不得丢失。" +
                "新摘要总长度不得超过 $targetTokens tokens。"
        )
    }
}

/**
 * 组装压缩 prompt。模板含 {previous_summary} 占位符时正常替换;
 * 自定义模板缺占位符且存在上次摘要时, 把摘要块追加到末尾兜底。
 */
internal fun buildCompressPrompt(
    template: String,
    content: String,
    targetTokens: Int,
    additionalPrompt: String,
    locale: String,
    previousSummaryBlock: String,
): String {
    val placeholders = arrayOf(
        "content" to content,
        "target_tokens" to targetTokens.toString(),
        "additional_context" to if (additionalPrompt.isNotBlank()) {
            "Additional instructions from user: $additionalPrompt"
        } else "",
        "locale" to locale,
    )
    val placeholder = "{$COMPRESS_PROMPT_PREVIOUS_SUMMARY_PLACEHOLDER}"
    return if (template.contains(placeholder)) {
        template.applyPlaceholders(
            *placeholders,
            COMPRESS_PROMPT_PREVIOUS_SUMMARY_PLACEHOLDER to previousSummaryBlock,
        )
    } else if (previousSummaryBlock.isNotBlank()) {
        template.applyPlaceholders(*placeholders) + "\n\n" + previousSummaryBlock
    } else {
        template.applyPlaceholders(*placeholders)
    }
}

/**
 * 递归二分, 把消息列表拆成不超过 maxPerChunk 的块; 保持消息顺序与覆盖完整
 */
internal fun splitMessagesForCompression(
    messages: List<UIMessage>,
    maxPerChunk: Int,
): List<List<UIMessage>> {
    if (messages.size <= maxPerChunk) return listOf(messages)
    val mid = messages.size / 2
    return splitMessagesForCompression(messages.subList(0, mid), maxPerChunk) +
        splitMessagesForCompression(messages.subList(mid, messages.size), maxPerChunk)
}
