package me.rerere.rikkahub.data.ai.transformers

import kotlinx.serialization.json.JsonObject
import me.rerere.ai.core.MessageRole
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart
import me.rerere.rikkahub.data.ai.tools.LocalToolOption
import me.rerere.rikkahub.data.ai.tools.createAiPatUserPart
import me.rerere.rikkahub.data.ai.tools.normalizeAiPatAction
import me.rerere.rikkahub.data.ai.tools.patDisplayTextOrNull
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.parser.MarkdownParser

private const val MAX_PATS_PER_MESSAGE = 3
private val patTag = Regex("""\[[\t\p{Zs}]*pat[\t\p{Zs}]*(?:[:：]([^\[\]]*))?]""", RegexOption.IGNORE_CASE)
private val openPatTag = Regex(
    """\[[\t\p{Zs}]*(?:p(?:a(?:t[\t\p{Zs}]*(?:[:：][^\[\]]*)?)?)?)?\z""",
    RegexOption.IGNORE_CASE,
)
private val afterPatSpacing = Regex("""\A[ \t]*(?:\r?\n)?""")
private val beforePatSpacing = Regex("""(?:\r?\n)?[ \t]*\z""")
private val protectedTypes = setOf(
    MarkdownElementTypes.CODE_BLOCK,
    MarkdownElementTypes.CODE_FENCE,
    MarkdownElementTypes.CODE_SPAN,
    MarkdownElementTypes.BLOCK_QUOTE,
    MarkdownElementTypes.INLINE_LINK,
)

object PatTagTransformer : OutputMessageTransformer {
    override suspend fun visualTransform(ctx: TransformerContext, messages: List<UIMessage>): List<UIMessage> =
        transformReply(ctx, messages)

    override suspend fun onGenerationFinish(ctx: TransformerContext, messages: List<UIMessage>): List<UIMessage> =
        transformReply(ctx, messages)

    private fun transformReply(ctx: TransformerContext, messages: List<UIMessage>): List<UIMessage> {
        if (LocalToolOption.PatUser !in ctx.assistant.localTools) return messages
        val reply = messages.lastOrNull() ?: return messages
        if (reply.role != MessageRole.ASSISTANT) return messages
        val actions = reply.parts.filterIsInstance<UIMessagePart.Text>()
            .filter { it.patDisplayTextOrNull() != null }.mapTo(mutableSetOf()) { it.text }
        val lastText = reply.parts.indexOfLast { it is UIMessagePart.Text }
        val parts = reply.parts.flatMapIndexed { index, part ->
            if (part is UIMessagePart.Text && part.patDisplayTextOrNull() == null) {
                splitPatTags(part, ctx.assistant.name, ctx.settings.displaySetting.userPatAction, actions, index == lastText)
            } else {
                listOf(part)
            }
        }
        return if (parts == reply.parts) messages else messages.dropLast(1) + reply.copy(parts = parts)
    }
}

private fun splitPatTags(
    part: UIMessagePart.Text,
    assistantName: String,
    defaultAction: String,
    actions: MutableSet<String>,
    handleOpenTail: Boolean,
): List<UIMessagePart.Text> {
    val text = part.text
    val tags = patTag.findAll(text).toList()
    val openTail = if (handleOpenTail) openPatTag.find(text) else null
    if (tags.isEmpty() && openTail == null) return listOf(part)

    val tree = MarkdownParser(GFMFlavourDescriptor()).buildMarkdownTreeFromString(text)
    val protectedRanges = buildList { collectProtectedRanges(tree, this) }
    fun isOutsideMarkdown(tag: MatchResult): Boolean {
        val start = tag.range.first
        var escape = start
        while (escape > 0 && text[escape - 1] == '\\') escape--
        return (start - escape) % 2 == 0 && protectedRanges.none {
            start <= it.last && tag.range.last >= it.first
        }
    }

    val activeTags = tags.filter(::isOutsideMarkdown)
    val tailStart = openTail?.takeIf(::isOutsideMarkdown)?.range?.first ?: text.length
    if (activeTags.isEmpty() && tailStart == text.length) return listOf(part)

    val parts = buildList {
        val prose = StringBuilder()
        var cursor = 0
        var startsAfterPat = false
        fun emitProse(beforePat: Boolean) {
            var body = prose.toString()
            if (startsAfterPat) body = body.replaceFirst(afterPatSpacing, "")
            if (beforePat) body = body.replaceFirst(beforePatSpacing, "")
            if (body.isNotBlank()) add(UIMessagePart.Text(body))
            prose.clear()
        }
        for (tag in activeTags) {
            prose.append(text, cursor, tag.range.first)
            cursor = tag.range.last + 1
            val action = normalizeAiPatAction(tag.groupValues[1]).ifBlank { normalizeAiPatAction(defaultAction) }
            val event = createAiPatUserPart(assistantName, action)
            if (actions.size < MAX_PATS_PER_MESSAGE && actions.add(event.text)) {
                emitProse(beforePat = true)
                add(event)
                startsAfterPat = true
            } else {
                var next = cursor
                while (next < text.length && (text[next] == ' ' || text[next] == '\t')) next++
                val indent = prose.length - prose.indexOfLast { it != ' ' && it != '\t' } - 1
                val startsLine = indent == prose.length || prose[prose.length - indent - 1] == '\n'
                val lineBreak = when {
                    text.startsWith("\r\n", next) -> 2
                    text.startsWith("\n", next) -> 1
                    else -> 0
                }
                if (startsLine && lineBreak > 0) {
                    prose.setLength(prose.length - indent)
                    cursor = next + lineBreak
                } else if (indent > 0) {
                    cursor = next
                }
            }
        }
        prose.append(text, cursor, tailStart)
        emitProse(beforePat = tailStart < text.length || cursor == text.length)
    }
    val metadata = part.metadata ?: return parts
    if (parts.isEmpty()) return listOf(part.copy(text = ""))
    // Provider signatures on the source part must be copied once, even if the part starts with a pat.
    val first = parts.first()
    return listOf(first.copy(metadata = JsonObject(metadata + first.metadata.orEmpty()))) + parts.drop(1)
}

private fun collectProtectedRanges(node: ASTNode, ranges: MutableList<IntRange>) {
    if (node.type in protectedTypes) {
        ranges.add(node.startOffset until node.endOffset)
        return
    }
    // A trailing code span can remain open while the model is streaming.
    val unmatchedBacktick = node.children.firstOrNull { it.type == MarkdownTokenTypes.BACKTICK }
    if (unmatchedBacktick != null) {
        ranges.add(unmatchedBacktick.startOffset until node.endOffset)
    }
    node.children.forEach { collectProtectedRanges(it, ranges) }
}
