/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.ui.components.message

import androidx.compose.ui.util.fastForEachIndexed
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import me.rerere.ai.ui.ToolApprovalState
import me.rerere.ai.ui.UIMessagePart
import me.rerere.rikkahub.data.ai.tools.patDisplayTextOrNull
import me.rerere.rikkahub.data.studio.generatedMelodyOrNull
import me.rerere.rikkahub.utils.JsonInstant

val UIMessagePart.Reasoning.isSimulatedThought: Boolean
    get() = metadata?.get("kind")?.toString()?.trim('"') == "thought"

internal fun UIMessagePart.Tool.ttsTextOrNull(): String? {
    if (toolName != "text_to_speech") return null
    if (approvalState is ToolApprovalState.Pending || approvalState is ToolApprovalState.Denied) return null
    return runCatching {
        JsonInstant.parseToJsonElement(input).jsonObject["text"]?.jsonPrimitive?.contentOrNull?.trim()
    }.getOrNull()?.takeIf { it.isNotEmpty() }
}

/**
 * 思考步骤类型，用于分组 Reasoning 和 Tool
 */
sealed interface ThinkingStep {
    data class ReasoningStep(
        val reasoning: UIMessagePart.Reasoning,
    ) : ThinkingStep

    data class ToolStep(
        val tool: UIMessagePart.Tool,
    ) : ThinkingStep
}

/**
 * 消息部分块类型，用于保持渲染顺序
 */
sealed interface MessagePartBlock {
    data class ThinkingBlock(val steps: List<ThinkingStep>) : MessagePartBlock
    data class ThoughtBlock(val thought: UIMessagePart.Reasoning, val index: Int) : MessagePartBlock
    data class ContentBlock(val part: UIMessagePart, val index: Int) : MessagePartBlock
}

/**
 * 将 parts 分组成 ThinkingBlock 和 ContentBlock
 * 连续的 Reasoning 和 Tool 会被分组到一个 ThinkingBlock 中
 */
fun List<UIMessagePart>.groupMessageParts(): List<MessagePartBlock> {
    val result = mutableListOf<MessagePartBlock>()
    var currentThinkingSteps = mutableListOf<ThinkingStep>()

    fun flushThinkingSteps() {
        if (currentThinkingSteps.isNotEmpty()) {
            result.add(MessagePartBlock.ThinkingBlock(currentThinkingSteps.toList()))
            currentThinkingSteps = mutableListOf()
        }
    }

    this.fastForEachIndexed { index, part ->
        when (part) {
            is UIMessagePart.Reasoning -> {
                if (part.isSimulatedThought) {
                    flushThinkingSteps()
                    result.add(MessagePartBlock.ThoughtBlock(part, index))
                } else {
                    currentThinkingSteps.add(ThinkingStep.ReasoningStep(part))
                }
            }

            is UIMessagePart.Tool -> {
                if (part.patDisplayTextOrNull() != null ||
                    part.ttsTextOrNull() != null ||
                    part.generatedMelodyOrNull() != null ||
                    part.radioRecordingOrNull() != null
                ) {
                    flushThinkingSteps()
                    result.add(MessagePartBlock.ContentBlock(part, index))
                } else {
                    currentThinkingSteps.add(ThinkingStep.ToolStep(part))
                }
            }

            // 只承载 thoughtSignature 等元数据的空文本不显示，也不打断思考块
            is UIMessagePart.Text if part.text.isEmpty() -> Unit

            else -> {
                flushThinkingSteps()
                result.add(MessagePartBlock.ContentBlock(part, index))
            }
        }
    }
    flushThinkingSteps()
    return result
}
