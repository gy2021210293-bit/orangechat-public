package me.rerere.rikkahub.data.ai

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonPrimitive
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart
import me.rerere.ai.ui.ToolApprovalState

private const val OMIT_TOOL_CONTEXT = "omit_tool_context"

private data class ToolPartRef(val messageIndex: Int, val partIndex: Int)
private data class ToolContextGroup(val refs: List<ToolPartRef>, val complete: Boolean)
private data class LegacyToolPairing(
    val resultsByCall: Map<ToolPartRef, ToolPartRef>,
    val ambiguousCalls: Set<ToolPartRef>,
)

private fun UIMessagePart.isContextOmitted() = metadata?.get(OMIT_TOOL_CONTEXT)?.jsonPrimitive?.booleanOrNull == true

/** Pair legacy results one-to-one in message order; ambiguous reused IDs stay protected. */
@Suppress("DEPRECATION")
private fun List<UIMessage>.legacyToolPairing(): LegacyToolPairing {
    val pendingCalls = mutableMapOf<String, MutableList<ToolPartRef>>()
    val ambiguousIds = mutableSetOf<String>()
    val resultsByCall = mutableMapOf<ToolPartRef, ToolPartRef>()
    val ambiguousCalls = mutableSetOf<ToolPartRef>()

    forEachIndexed { messageIndex, message ->
        message.parts.forEachIndexed partLoop@{ partIndex, part ->
            val ref = ToolPartRef(messageIndex, partIndex)
            when (part) {
                is UIMessagePart.ToolCall -> {
                    val id = part.toolCallId
                    if (id.isBlank()) return@partLoop
                    val calls = pendingCalls.getOrPut(id) { mutableListOf() }
                    calls += ref
                    if (calls.size > 1 || id in ambiguousIds) {
                        ambiguousIds += id
                        ambiguousCalls += calls
                    }
                }

                is UIMessagePart.ToolResult -> {
                    val id = part.toolCallId
                    val calls = pendingCalls[id]
                    if (id.isBlank() || calls.isNullOrEmpty()) return@partLoop
                    if (id in ambiguousIds || calls.size > 1) {
                        ambiguousIds += id
                        ambiguousCalls += calls
                        calls.removeAt(0)
                        if (calls.isEmpty()) {
                            pendingCalls.remove(id)
                            ambiguousIds.remove(id)
                        }
                    } else {
                        resultsByCall[calls.removeAt(0)] = ref
                        pendingCalls.remove(id)
                    }
                }

                else -> Unit
            }
        }
    }

    return LegacyToolPairing(resultsByCall, ambiguousCalls)
}

/** Contiguous calls form one batch; legacy results are attached to one matching call. */
@Suppress("DEPRECATION")
private fun List<UIMessage>.toolContextGroups(): List<ToolContextGroup> {
    val legacyPairing = legacyToolPairing()
    val groups = mutableListOf<ToolContextGroup>()
    forEachIndexed { messageIndex, message ->
        var batch = mutableListOf<ToolPartRef>()
        fun flush() {
            if (batch.isEmpty()) return
            var complete = true
            val refs = batch.toMutableList()
            batch.forEach { ref ->
                when (val part = this[ref.messageIndex].parts[ref.partIndex]) {
                    is UIMessagePart.Tool -> if (!part.isExecuted || part.isPending) complete = false
                    is UIMessagePart.ToolCall -> {
                        val matching = legacyPairing.resultsByCall[ref]
                        if (part.toolCallId.isBlank() || matching == null || ref in legacyPairing.ambiguousCalls ||
                            part.approvalState is ToolApprovalState.Pending) complete = false
                        else refs += matching
                    }
                    else -> Unit
                }
            }
            groups += ToolContextGroup(refs, complete)
            batch = mutableListOf()
        }
        message.parts.forEachIndexed { partIndex, part ->
            if (part is UIMessagePart.Tool || part is UIMessagePart.ToolCall) {
                batch += ToolPartRef(messageIndex, partIndex)
            } else flush()
        }
        flush()
    }
    return groups.filter { group ->
        group.complete && group.refs.none { this[it.messageIndex].parts[it.partIndex].isContextOmitted() }
    }
}

internal fun List<UIMessage>.availableToolContextGroupCount(): Int = toolContextGroups().size

/** Mark only the currently selected old batches; future batches never inherit this choice. */
@Suppress("DEPRECATION")
internal fun List<UIMessage>.markToolContextOmitted(keepRecentGroups: Int): List<UIMessage> {
    require(keepRecentGroups >= 0)
    val groups = toolContextGroups()
    val refs = groups.take((groups.size - keepRecentGroups).coerceAtLeast(0)).flatMap { it.refs }.toSet()
    if (refs.isEmpty()) return this
    return mapIndexed { messageIndex, message ->
        message.copy(parts = message.parts.mapIndexed partMap@{ partIndex, part ->
            if (ToolPartRef(messageIndex, partIndex) !in refs) return@partMap part
            val metadata = JsonObject(part.metadata.orEmpty() + (OMIT_TOOL_CONTEXT to JsonPrimitive(true)))
            when (part) {
                is UIMessagePart.Tool -> part.copy(metadata = metadata)
                is UIMessagePart.ToolCall -> part.copy(metadata = metadata)
                is UIMessagePart.ToolResult -> part.copy(metadata = metadata)
                else -> part
            }
        })
    }
}

/** Request-only copy: keep body, attachments and reasoning, drop marked calls AND their results. */
@Suppress("DEPRECATION")
internal fun List<UIMessage>.withOmittedToolInteractions(): List<UIMessage> = mapNotNull { message ->
    val parts = message.parts.filterNot { part ->
        (part is UIMessagePart.Tool || part is UIMessagePart.ToolCall || part is UIMessagePart.ToolResult) &&
            part.isContextOmitted()
    }
    if (parts.size == message.parts.size) message else if (parts.isEmpty()) null else message.copy(parts = parts)
}
