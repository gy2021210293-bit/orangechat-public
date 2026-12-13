package me.rerere.rikkahub.data.ai.desire

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import me.rerere.ai.core.MessageRole
import me.rerere.ai.ui.UIMessage
import me.rerere.rikkahub.data.ai.tools.ToolNaming
import java.net.URI

/** Local heuristics: count distinct wake runs, using dedicated tool semantics but never tool results. */
internal object AutonomousWakeRepetition {
    private data class Round(
        val body: String,
        val ending: String,
        val targets: Set<String>,
        val activities: Set<String>,
    )

    private val aliases = mapOf(
        "电台／节目稿" to listOf("电台", "播稿", "节目稿", "播音稿"),
        "考试" to listOf("考试", "考前", "备考", "准考证"),
    )
    private val sentences = Regex("[。！？!?；;\\n]+")
    private val clauses = Regex("[，,。！？!?；;：:\\n]+")
    private val deferredClause = Regex("(?:不再|不要|别再|暂不|不(?:碰|做|看|读|处理|继续|进行|开展|研究|修改|准备|搞|弄|写|讨论|考虑|去))|(?:放一边|放到一边|搁置|暂缓)")
    private val hiddenThought = Regex("<monologue>.*?</monologue>", RegexOption.DOT_MATCHES_ALL)
    private val targetKeys = setOf("item_id", "file_path", "path", "record_id")
    private val activityWords = mapOf(
        "阅读书籍" to listOf("看书", "读书", "读小说", "看小说", "阅读书籍", "阅读小说"),
        "浏览开源项目" to listOf("开源项目", "开源仓库", "github项目", "github 项目", "github仓库", "github 仓库"),
        "阅读论文" to listOf("看论文", "读论文", "阅读论文"),
        "鱼相关活动" to listOf("钓鱼", "喂鱼", "养鱼", "鱼塘", "鱼缸", "fishing", "fish"),
        "花园活动" to listOf("花园", "种植", "浇水", "garden", "watering"),
    )

    fun buildReminder(messages: List<UIMessage>): String {
        val groups = messages.filter { it.role == MessageRole.ASSISTANT }
            .mapNotNull { message ->
                val id = message.metadata?.get("autonomous_wake_id")?.jsonPrimitive?.contentOrNull
                id?.takeIf { it.isNotBlank() }?.let { it to message }
            }.groupBy({ it.first }, { it.second }).values.toList().takeLast(4)
        if (groups.size < 3) return ""
        val rounds = groups.map { group ->
            val text = hiddenThought.replace(group.joinToString("\n") { it.toText() }, "").take(8_000)
            val parts = text.split(sentences).map(String::trim).filter(String::isNotBlank)
            val ending = parts.lastOrNull()?.takeIf { parts.size > 1 && it.length <= 24 }.orEmpty()
            val body = if (ending.isNotEmpty()) parts.dropLast(1).joinToString("。") else text
            val tools = group.flatMap { it.getTools() }.filter { it.isExecuted }
                .filterNot { it.toolName in setOf("schedule_next_wake", "update_next_thought") }
            // Only descriptive inputs and explicit targets, not returned pages or internal thoughts.
            val inputs = tools.mapNotNull { runCatching { it.inputAsJson() as? JsonObject }.getOrNull() }
            val descriptions = inputs.flatMap { input ->
                input.filterKeys { it in setOf("query", "content", "title", "text", "prompt", "action") }
                    .values.filterIsInstance<JsonPrimitive>().filter { it.isString }.map { it.content }
            }.joinToString("\n").take(4_000)
            val targets = inputs.flatMap { input ->
                input.filterKeys { it in targetKeys }.mapNotNull { (key, value) ->
                    (value as? JsonPrimitive)?.takeIf { it.isString }?.content
                        ?.takeIf { it.length in 4..256 }?.let { "$key:$it" }
                }
            }.toSet()
            val activeBody = body.split(clauses).filterNot { deferredClause.containsMatchIn(it) }.joinToString("。")
            val activityText = "$activeBody\n$descriptions".lowercase()
            val activities = activityWords.filterValues { words -> words.any { it in activityText } }.keys.toMutableSet()
            tools.forEach { tool ->
                val input = runCatching { tool.inputAsJson() as? JsonObject }.getOrNull()
                val toolName = ToolNaming.toDisplayName(tool.toolName).lowercase()
                if (listOf("fish", "fishing").any { it in toolName }) activities += "鱼相关活动"
                if ("garden" in toolName) activities += "花园活动"
                when (ToolNaming.toDisplayName(tool.toolName)) {
                    "get_chapter_content" -> activities += "阅读书籍"
                    "discover_open_source", "inspect_open_source" -> {
                        val type = (input?.get("type") as? JsonPrimitive)?.contentOrNull ?: "project"
                        when (type) {
                            "project" -> activities += "浏览开源项目"
                            "paper" -> activities += "阅读论文"
                        }
                    }
                    else -> {
                        // Generic browsers count only when their explicit URL points at a repository.
                        val url = (input?.get("url") as? JsonPrimitive)?.contentOrNull
                        if (url != null && isRepositoryUrl(url)) activities += "浏览开源项目"
                    }
                }
            }
            Round("$activeBody\n$descriptions", ending, targets, activities)
        }
        val findings = mutableListOf<String>()
        for (activity in activityWords.keys) {
            val count = rounds.count { activity in it.activities }
            if (count >= 3) findings += "本地规则检测到最近${rounds.size}轮中${count}轮重复进行「$activity」。本轮必须改选其他活动；更换书籍、章节、仓库、论文或操作步骤不算换方向。"
        }
        for ((label, words) in aliases) {
            val count = rounds.count { round -> words.any { round.body.contains(it) } }
            if (count >= 3) findings += "本地规则检测到最近${rounds.size}轮中${count}轮涉及同一主题「$label」。本轮必须换一个不同主题，不再继续该主题的准备、修改、提醒或预告；更换工具、步骤或措辞不算换方向。"
        }
        if (rounds.flatMap { it.targets }.toSet().any { target -> rounds.count { target in it.targets } >= 3 }) {
            findings += "本地规则检测到最近${rounds.size}轮中至少三轮操作同一事项或文件目标。本轮必须换方向，不再反复处理该目标。"
        }
        if (hasSimilarTriple(rounds.map { it.body })) {
            findings += "本地规则检测到最近${rounds.size}轮中至少三轮活动文本高度相似。本轮必须换一个不同主题，不要换一种说法重复原来的活动。"
        }
        val endings = rounds.map { normalize(it.ending) }
        if (endings.filter { it.length >= 3 }.groupingBy { it }.eachCount().any { it.value >= 3 }) {
            findings += "本地规则检测到最近${rounds.size}轮中至少三轮使用相同结尾。本轮停止重复该结尾，也不要改写成同义预告或叮嘱。"
        }
        return findings.joinToString("\n")
    }

    private fun normalize(text: String) = text.lowercase().filter { it.isLetterOrDigit() }

    private fun isRepositoryUrl(url: String): Boolean = runCatching {
        val uri = URI(url)
        val host = uri.host?.lowercase()
        val path = uri.path.orEmpty().split('/').filter(String::isNotBlank)
        host in setOf("github.com", "www.github.com", "raw.githubusercontent.com") &&
            path.size >= 2 && path.first().lowercase() !in setOf(
                "search", "settings", "topics", "collections", "marketplace", "orgs", "users", "login",
            )
    }.getOrDefault(false)

    private fun similar(a: String, b: String): Boolean {
        val left = normalize(a).windowed(2).toSet()
        val right = normalize(b).windowed(2).toSet()
        val common = (left intersect right).size
        return common >= 6 && 2.0 * common / (left.size + right.size) >= 0.65
    }

    private fun hasSimilarTriple(texts: List<String>): Boolean {
        for (i in texts.indices) for (j in i + 1 until texts.size) {
            if (!similar(texts[i], texts[j])) continue
            for (k in j + 1 until texts.size) {
                if (similar(texts[i], texts[k]) && similar(texts[j], texts[k])) return true
            }
        }
        return false
    }
}
