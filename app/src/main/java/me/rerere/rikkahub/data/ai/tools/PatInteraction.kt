/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.ai.tools

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart
import me.rerere.rikkahub.utils.JsonInstant

const val PAT_USER_TOOL_NAME = "pat_user"

private const val PAT_EVENT_METADATA_KEY = "orangechat_event"
private const val PAT_EVENT_METADATA_VALUE = "pat"
private const val PAT_DISPLAY_TEXT_KEY = "display_text"
private const val DEFAULT_PAT_ACTION = "拍了拍"
private const val MAX_PAT_ACTION_LENGTH = 40
private val PAT_ACTION_SPACING = Regex("""[\s\p{Z}\p{Cc}]+""")

private fun normalizePatText(value: String): String =
    value.trim().replace(Regex("[\\r\\n]+"), " ")

private fun normalizePatAction(action: String): String =
    normalizePatText(action).ifEmpty { DEFAULT_PAT_ACTION }

fun formatUserPatAssistantDisplayText(
    assistantPatAction: String = DEFAULT_PAT_ACTION,
): String = "你${normalizePatAction(assistantPatAction)}"

fun formatUserPatAssistantDisplayText(
    assistantName: String,
    assistantPatSuffix: String,
    assistantPatAction: String = DEFAULT_PAT_ACTION,
): String = formatUserPatAssistantDisplayText(assistantPatAction)

fun formatAiPatUserDisplayText(
    assistantName: String,
    userPatAction: String = DEFAULT_PAT_ACTION,
): String {
    val name = assistantName.trim().ifEmpty { "AI" }
    return "${name}${normalizePatAction(userPatAction)}"
}

fun formatAiPatUserDisplayText(
    assistantName: String,
    userPatSuffix: String,
    userPatAction: String = DEFAULT_PAT_ACTION,
): String = formatAiPatUserDisplayText(assistantName, userPatAction)

fun createUserPatAssistantPart(
    assistantPatAction: String = DEFAULT_PAT_ACTION,
): UIMessagePart.Text {
    val action = normalizePatAction(assistantPatAction)
    val displayText = formatUserPatAssistantDisplayText(action)
    val modelText = "[头像互动事件] 用户${action}。请把它当作聊天中的真实互动，自然决定如何回应。"
    return UIMessagePart.Text(
        text = modelText,
        metadata = buildJsonObject {
            put(PAT_EVENT_METADATA_KEY, PAT_EVENT_METADATA_VALUE)
            put(PAT_DISPLAY_TEXT_KEY, displayText)
        },
    )
}

fun createUserPatAssistantPart(
    assistantName: String,
    assistantPatAction: String = DEFAULT_PAT_ACTION,
    assistantPatSuffix: String = "",
): UIMessagePart.Text = createUserPatAssistantPart(assistantPatAction)

fun UIMessagePart.Text.patDisplayTextOrNull(): String? {
    val metadata = metadata ?: return null
    if (metadata[PAT_EVENT_METADATA_KEY]?.jsonPrimitive?.contentOrNull != PAT_EVENT_METADATA_VALUE) {
        return null
    }
    return metadata[PAT_DISPLAY_TEXT_KEY]?.jsonPrimitive?.contentOrNull
}

internal fun UIMessage.toPatDisplayText(): String =
    parts.filterIsInstance<UIMessagePart.Text>().joinToString("\n") { it.patDisplayTextOrNull() ?: it.text }

internal fun normalizeAiPatAction(action: String): String {
    val cleaned = action.replace('[', ' ').replace(']', ' ').replace(PAT_ACTION_SPACING, " ").trim()
    val end = cleaned.offsetByCodePoints(0, minOf(cleaned.codePointCount(0, cleaned.length), MAX_PAT_ACTION_LENGTH))
    return cleaned.take(end).trimEnd()
}

internal fun createAiPatUserPart(assistantName: String, action: String): UIMessagePart.Text =
    UIMessagePart.Text(
        text = "[pat:${action.ifEmpty { DEFAULT_PAT_ACTION }}]",
        metadata = buildJsonObject {
            put(PAT_EVENT_METADATA_KEY, PAT_EVENT_METADATA_VALUE)
            put(PAT_DISPLAY_TEXT_KEY, formatAiPatUserDisplayText(assistantName, action))
        },
    )

fun UIMessagePart.Tool.patDisplayTextOrNull(): String? {
    if (toolName != PAT_USER_TOOL_NAME || !isExecuted) return null
    return output
        .filterIsInstance<UIMessagePart.Text>()
        .firstNotNullOfOrNull { outputPart ->
            runCatching {
                JsonInstant.parseToJsonElement(outputPart.text)
                    .let { it as? JsonObject }
                    ?.get(PAT_DISPLAY_TEXT_KEY)
                    ?.jsonPrimitive
                    ?.contentOrNull
            }.getOrNull()
        }
}
