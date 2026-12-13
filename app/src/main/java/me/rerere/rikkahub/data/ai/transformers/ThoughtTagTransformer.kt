/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.ai.transformers

import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import me.rerere.ai.core.MessageRole
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart
import kotlin.time.Clock

private val THOUGHT_REGEX = Regex("<(?:monologue|thought)>([\\s\\S]*?)(?:</(?:monologue|thought)>|$)", RegexOption.DOT_MATCHES_ALL)
private val CLOSING_TAG_REGEX = Regex("</(?:monologue|thought)>")
private val LEADING_LINE_BREAK_REGEX = Regex("^\\r?\\n")

const val THOUGHT_METADATA_KIND = "thought"

/**
 * 拦截并解析内心独白与心声标签 <monologue>...</monologue>（兼容旧版 <thought>...</thought>）。
 *
 * 将内心的独白/念头提取为带有 metadata {"kind": "thought"} 的 Reasoning 部分，
 * 并在消息正文中剔除标签与内容，避免泄露原始标签给用户界面。
 */
object ThoughtTagTransformer : OutputMessageTransformer {
    override suspend fun visualTransform(
        ctx: TransformerContext,
        messages: List<UIMessage>,
    ): List<UIMessage> {
        return messages.map { message ->
            if (message.role == MessageRole.ASSISTANT && message.hasPart<UIMessagePart.Text>()) {
                message.copy(
                    parts = message.parts.flatMap { part ->
                        if (part is UIMessagePart.Text && THOUGHT_REGEX.containsMatchIn(part.text)) {
                            val matches = THOUGHT_REGEX.findAll(part.text).toList()
                            val stripped = part.text.replace(THOUGHT_REGEX, "").replaceFirst(LEADING_LINE_BREAK_REGEX, "")
                            val createdInstant = message.createdAt.toInstant(timeZone = TimeZone.currentSystemDefault())
                            val now = Clock.System.now()

                            buildList {
                                matches.forEach { match ->
                                    val thought = match.groupValues.getOrNull(1)?.trim().orEmpty()
                                    val hasClosingTag = CLOSING_TAG_REGEX.containsMatchIn(match.value)
                                    add(
                                        UIMessagePart.Reasoning(
                                            reasoning = thought,
                                            createdAt = createdInstant,
                                            finishedAt = if (hasClosingTag) now else null,
                                            metadata = buildJsonObject { put("kind", JsonPrimitive(THOUGHT_METADATA_KIND)) },
                                        )
                                    )
                                }
                                if (stripped.isNotEmpty()) {
                                    add(part.copy(text = stripped))
                                }
                            }
                        } else {
                            listOf(part)
                        }
                    }
                )
            } else {
                message
            }
        }
    }

    override suspend fun onGenerationFinish(
        ctx: TransformerContext,
        messages: List<UIMessage>,
    ): List<UIMessage> {
        val now = Clock.System.now()
        return messages.map { message ->
            if (message.role == MessageRole.ASSISTANT) {
                val hasTextWithThought = message.hasPart<UIMessagePart.Text>() &&
                    message.parts.any { it is UIMessagePart.Text && THOUGHT_REGEX.containsMatchIn(it.text) }

                if (hasTextWithThought) {
                    message.copy(
                        parts = message.parts.flatMap { part ->
                            if (part is UIMessagePart.Text && THOUGHT_REGEX.containsMatchIn(part.text)) {
                                val matches = THOUGHT_REGEX.findAll(part.text).toList()
                                val stripped = part.text.replace(THOUGHT_REGEX, "").replaceFirst(LEADING_LINE_BREAK_REGEX, "")
                                val createdInstant = message.createdAt.toInstant(timeZone = TimeZone.currentSystemDefault())

                                buildList {
                                    matches.forEach { match ->
                                        val thought = match.groupValues.getOrNull(1)?.trim().orEmpty()
                                        add(
                                            UIMessagePart.Reasoning(
                                                reasoning = thought,
                                                createdAt = createdInstant,
                                                finishedAt = now,
                                                metadata = buildJsonObject { put("kind", JsonPrimitive(THOUGHT_METADATA_KIND)) },
                                            )
                                        )
                                    }
                                    if (stripped.isNotEmpty()) {
                                        add(part.copy(text = stripped))
                                    }
                                }
                            } else {
                                listOf(part)
                            }
                        }
                    )
                } else {
                    // 如果已由 visualTransform 提早拆解，确保其 finishedAt 标记完成
                    message.copy(
                        parts = message.parts.map { part ->
                            if (part is UIMessagePart.Reasoning &&
                                part.metadata?.get("kind")?.toString()?.trim('"') == THOUGHT_METADATA_KIND &&
                                part.finishedAt == null
                            ) {
                                part.copy(finishedAt = now)
                            } else {
                                part
                            }
                        }
                    )
                }
            } else {
                message
            }
        }
    }
}
