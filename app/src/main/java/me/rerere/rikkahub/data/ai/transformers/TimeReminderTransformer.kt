/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.ai.transformers

import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import me.rerere.ai.core.MessageRole
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.time.toJavaInstant

private const val TIME_MARKER_INTERVAL_SECONDS = 2 * 3600L // 2 小时

/**
 * 时间提醒注入转换器
 *
 * 在时间线出现明显跳跃时，为模型请求补充模糊的消息时段
 */
object TimeReminderTransformer : InputMessageTransformer {
    override suspend fun transform(
        ctx: TransformerContext,
        messages: List<UIMessage>,
    ): List<UIMessage> {
        if (!ctx.assistant.enableTimeReminder) return messages
        return applyTimeReminder(messages)
    }
}

internal fun applyTimeReminder(
    messages: List<UIMessage>,
    previousMessage: UIMessage? = null,
): List<UIMessage> {
    val result = mutableListOf<UIMessage>()
    val tz = TimeZone.currentSystemDefault()
    var lastTimeMarker: Instant? = previousMessage
        ?.takeIf { it.role != MessageRole.SYSTEM }
        ?.createdAt
        ?.toInstant(tz)
    var lastTimeMarkerDate: LocalDate? = previousMessage
        ?.takeIf { it.role != MessageRole.SYSTEM }
        ?.createdAt
        ?.date
    for (current in messages) {
        if (current.role == MessageRole.USER) {
            val messageInstant = current.createdAt.toInstant(tz)
            val date = current.createdAt.date
            val elapsedSinceMarker = lastTimeMarker?.let { (messageInstant - it).inWholeSeconds }
            val shouldAddMarker = lastTimeMarker == null || date != lastTimeMarkerDate ||
                (elapsedSinceMarker != null && elapsedSinceMarker >= TIME_MARKER_INTERVAL_SECONDS)
            if (shouldAddMarker) {
                lastTimeMarker = messageInstant
                lastTimeMarkerDate = date
            }
            result.add(if (!shouldAddMarker) current else current.copy(
                parts = listOf(UIMessagePart.Text(buildChatTimeMarker(messageInstant))) + current.parts,
            ))
            continue
        }
        result.add(current)
    }

    return result
}

private fun buildChatTimeMarker(instant: Instant): String {
    val localDateTime = instant.toJavaInstant().atZone(ZoneId.systemDefault()).toLocalDateTime()
    val roundedHour = localDateTime.hour +
        if (localDateTime.minute >= 30 && localDateTime.hour < 23) 1 else 0
    val date = localDateTime.toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE)
    return "【聊天时间：$date ${String.format(Locale.ROOT, "%02d", roundedHour)}：00左右】"
}
