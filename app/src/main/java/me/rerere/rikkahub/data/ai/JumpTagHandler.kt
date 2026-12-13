package me.rerere.rikkahub.data.ai

import me.rerere.ai.core.MessageRole
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart

object JumpTagHandler {
    private const val TAG = "JumpTagHandler"

    // 匹配末尾独立一行的 [JUMP]（大小写不敏感）
    // 约束：必须是独立一行（前面是换行符或字符串开头，整行除了 [JUMP] 只有水平空白，直到文本末尾只有空白）
    private val TRAILING_JUMP_LINE_REGEX = Regex("""(?i)(?:\r?\n|^)[ \t]*\[JUMP][ \t]*$""")

    /**
     * 检测文本是否包含末尾独立一行的 [JUMP]
     */
    fun hasTrailingJump(text: String): Boolean {
        return TRAILING_JUMP_LINE_REGEX.containsMatchIn(text.trimEnd())
    }

    /**
     * 剥离文本末尾独立一行的 [JUMP]，保留前面正文内容
     * @return Pair<清理后的文本, 是否包含末尾独立一行的 [JUMP]>
     */
    fun stripTrailingJump(text: String): Pair<String, Boolean> {
        val trimmed = text.trimEnd()
        val match = TRAILING_JUMP_LINE_REGEX.find(trimmed) ?: return text to false
        val cleaned = trimmed.removeRange(match.range).trimEnd()
        return cleaned to true
    }

    /**
     * 对消息列表进行标记检测与清理：
     * 检查最后一条 ASSISTANT 消息中的 Text part，若末尾包含独立一行的 [JUMP]，
     * 则将其剥离并返回清理后的消息列表以及 hasJumpFlag = true。
     */
    fun processMessages(messages: List<UIMessage>): Pair<List<UIMessage>, Boolean> {
        val lastAssistantIndex = messages.indexOfLast { it.role == MessageRole.ASSISTANT }
        if (lastAssistantIndex < 0) return messages to false

        val targetMessage = messages[lastAssistantIndex]
        val (cleanedMessage, hasJump) = processMessage(targetMessage)
        if (!hasJump) return messages to false

        val updatedMessages = messages.toMutableList()
        updatedMessages[lastAssistantIndex] = cleanedMessage
        return updatedMessages to true
    }

    /**
     * 对单条消息进行末尾独立一行 [JUMP] 标记剥离
     * @return Pair<清理后的消息, 是否包含并移除了末尾 [JUMP]>
     */
    fun processMessage(message: UIMessage): Pair<UIMessage, Boolean> {
        val lastTextIndex = message.parts.indexOfLast { it is UIMessagePart.Text }
        if (lastTextIndex < 0) return message to false

        val textPart = message.parts[lastTextIndex] as UIMessagePart.Text
        val (cleanedText, hasJump) = stripTrailingJump(textPart.text)
        if (!hasJump) return message to false

        val updatedParts = message.parts.toMutableList()
        updatedParts[lastTextIndex] = UIMessagePart.Text(cleanedText)
        return message.copy(parts = updatedParts) to true
    }
}
