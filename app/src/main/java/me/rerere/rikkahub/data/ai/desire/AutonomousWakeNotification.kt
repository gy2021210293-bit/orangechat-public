package me.rerere.rikkahub.data.ai.desire

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import me.rerere.ai.core.MessageRole
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart

/** 正文标明历史事件，避免后续对话将旧通知当成本轮触发指令。 */
internal fun autonomousWakeNotification(): UIMessage = UIMessage(
    role = MessageRole.SYSTEM,
    parts = listOf(UIMessagePart.Text("[历史触发事件] 自主唤醒。")),
    metadata = buildJsonObject { put("autonomous_wake_notification", true) },
)
