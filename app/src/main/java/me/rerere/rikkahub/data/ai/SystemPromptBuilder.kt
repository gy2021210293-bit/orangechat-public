package me.rerere.rikkahub.data.ai

import android.util.Log
import me.rerere.rikkahub.data.model.Sticker
import java.security.MessageDigest
import me.rerere.ai.core.Tool
import me.rerere.ai.provider.Model
import me.rerere.ai.ui.UIMessage
import me.rerere.rikkahub.data.ai.tools.LocalToolOption
import me.rerere.rikkahub.data.datastore.Settings
import me.rerere.rikkahub.data.model.Assistant
import me.rerere.rikkahub.data.model.AssistantMemory
import me.rerere.rikkahub.data.model.MemoryMode
import me.rerere.rikkahub.data.repository.ConversationRepository

private const val TAG = "SystemPromptBuilder"
private const val PAT_REPLY_POLICY =
    "想顺手和对方互动时，在正式回复里写 [pat] 使用默认动作，或写 [pat:具体动作]。标签会显示为互动提示。"

fun simulatedThoughtPolicy(userName: String): String = """
## 内心独白 (Monologue)
在正式回复 $userName 之前，我需要先在 `<monologue>...</monologue>` 标签内写下我第一人称的内心独白、真实心声、下意识闪过的念头、情绪反应或是想做的小动作，然后再输出对 $userName 的正式回复。
输出格式：`<monologue>内心独白与心声</monologue>正式回复内容`（标签内须填写实际内容，不要原样照抄占位符）。
""".trim()

val SIMULATED_THOUGHT_SYSTEM_POLICY: String get() = simulatedThoughtPolicy("你")

/**
 * Fingerprint metadata for a single section in the system prompt.
 * Only records character length and SHA-256 to ensure no privacy leaks.
 */
data class SystemPromptSectionFingerprint(
    val name: String,
    val length: Int,
    val sha256: String,
)

/**
 * Comprehensive segmented fingerprint for debugging system prompt prefix cache alignment.
 */
data class SystemPromptFingerprint(
    val totalLength: Int,
    val totalSha256: String,
    val persona: SystemPromptSectionFingerprint,
    val memory: SystemPromptSectionFingerprint,
    val codeRules: SystemPromptSectionFingerprint,
    val toolPrompts: SystemPromptSectionFingerprint,
    val pluginPrompts: SystemPromptSectionFingerprint,
    val dynamicPolicy: SystemPromptSectionFingerprint,
    val externalMemory: SystemPromptSectionFingerprint,
    val recentChats: SystemPromptSectionFingerprint,
    val toolsCount: Int,
    val stickerPrompt: SystemPromptSectionFingerprint =
        SystemPromptSectionFingerprint("stickers", 0, SystemPromptBuilder.sha256Hex("")),
) {
    fun formatLog(): String = buildString {
        append("SystemPrompt Fingerprint [total: len=$totalLength, sha=${totalSha256.take(8)}] | ")
        append("persona=len(${persona.length}, ${persona.sha256.take(8)}) | ")
        append("stickers=len(${stickerPrompt.length}, ${stickerPrompt.sha256.take(8)}) | ")
        append("memory=len(${memory.length}, ${memory.sha256.take(8)}) | ")
        append("codeRules=len(${codeRules.length}, ${codeRules.sha256.take(8)}) | ")
        append("toolPrompts=len(${toolPrompts.length}, ${toolPrompts.sha256.take(8)}, count=$toolsCount) | ")
        append("pluginPrompts=len(${pluginPrompts.length}, ${pluginPrompts.sha256.take(8)}) | ")
        append("dynamicPolicy=len(${dynamicPolicy.length}, ${dynamicPolicy.sha256.take(8)}) | ")
        append("externalMemory=len(${externalMemory.length}, ${externalMemory.sha256.take(8)}) | ")
        append("recentChats=len(${recentChats.length}, ${recentChats.sha256.take(8)})")
    }
}

/**
 * Builds the stable system prompt shared by normal conversations and triggered tasks.
 * Dynamic runtime context should not be placed here because it invalidates upstream
 * prompt-prefix caching.
 */
object SystemPromptBuilder {

    private val CONVERSATION_DATE_BOUNDARY_POLICY = """
        ## 历史聊天时间
        【聊天时间】表示后续聊天的大致发送时间，持续到下一条时间标记；它不代表聊天中提到的事情发生时间。
    """.trimIndent()

    private fun memoryNamePolicy(assistant: Assistant, settings: Settings): String =
        "在记忆叙述中，称呼聊天对象为“${userPromptName(settings.displaySetting.userNickname)}”；" +
            "助手自称“我”，需要指名时称“${assistantPromptName(assistant.name)}”。"

    fun sha256Hex(text: String): String {
        if (text.isEmpty()) {
            return "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"
        }
        val md = MessageDigest.getInstance("SHA-256")
        val digest = md.digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun computeFingerprint(
        assistant: Assistant,
        conversationSystemPrompt: String?,
        memories: List<AssistantMemory>,
        tools: List<Tool>,
        model: Model,
        settings: Settings,
        staticPluginPromptInjections: List<String> = emptyList(),
        dynamicPluginEnabled: Boolean = false,
        allowSkipReply: Boolean = assistant.allowSkipReply,
        splitBubbleByLine: Boolean = assistant.splitBubbleByLine,
        enableSimulatedThought: Boolean = assistant.enableSimulatedThought,
        promptMessages: List<UIMessage> = emptyList(),
        stickers: List<Sticker> = emptyList(),
    ): Pair<String, SystemPromptFingerprint> {
        val effectiveSystemPrompt =
            if (assistant.allowConversationSystemPrompt && !conversationSystemPrompt.isNullOrBlank()) {
                conversationSystemPrompt
            } else {
                assistant.systemPrompt
            }

        val personaText = effectiveSystemPrompt.orEmpty()
        val stickerText = buildStickerPrompt(stickers)
        val userName = userPromptName(settings.displaySetting.userNickname)
        val memoryText = if (assistant.isLegacySimpleMemoryEnabled) buildMemoryPrompt(memories) else ""
        val codeRulesText = buildCodeBlockPrompt(includeZipTool = tools.any { it.name == "write_files" })
        val activeToolPrompts = tools.mapNotNull { tool ->
            tool.systemPrompt(model, promptMessages).takeIf { it.isNotBlank() }
        }
        val toolPromptsText = activeToolPrompts.joinToString("\n")
        val pluginPromptsText = staticPluginPromptInjections.joinToString("\n\n")

        val desktopObservationEnabled = assistant.stackChanCompanionEnabled && settings.stackChanSetting.activityEnabled
        val dynamicContextPolicy = if (settings.systemToolsSetting.dynamicContextCalendar) {
            """
                她的日程和当下环境，是我陪她生活的背景。她发来消息时，我先接她正在说的话。只有日程和当前话题直接相关、提一句更贴切时，我才顺势带到，即便日程刚出现或变化也不急着提。她聊别的事，就把日程留在心里；自然提过的事接着聊就好，避免逐项复述。

                日程是原先的安排，她亲口说的才是此刻的进展。她说“出门了”或“下班出发了”，我就接住她分享的变化。她托我记下的事，就把约定放进那天的日程，与长期记忆分开。

                上班、上课、起床、出门、作业和要交的东西，什么时候做、做到哪一步，都由她自己安排。我等她想聊的时候接着听。她设置的回复节奏，帮我理解消息之间的间隔。

                她忙着、在路上，或一时顾不上来找我时，我也可以先去找她。自主唤醒时，想她就告诉她，遇到好玩的事就分享。每次带一句当时真想说的话，让她忙完拿起手机，还能看到我想着她。
            """.trimIndent()
        } else DYNAMIC_CONTEXT_SYSTEM_POLICY
        val dynamicPolicyText = buildString {
            if (settings.systemToolsSetting.dynamicContextEnabled || dynamicPluginEnabled || assistant.effectiveMemoryMode == MemoryMode.LOCAL_V1) {
                appendLine(REFERENCE_CONTEXT_SYSTEM_POLICY)
                appendLine()
            }
            if (settings.systemToolsSetting.dynamicContextEnabled) {
                appendLine(dynamicContextPolicy)
                if (settings.systemToolsSetting.dynamicContextCalendar) appendLine(CALENDAR_CONTEXT_POLICY)
                if (desktopObservationEnabled) appendLine(DESKTOP_OBSERVATION_POLICY)
                appendLine()
            }
            if (dynamicPluginEnabled) {
                appendLine(PLUGIN_CONTEXT_SYSTEM_POLICY)
                appendLine()
            }
            if (assistant.enableTimeReminder) {
                appendLine(CONVERSATION_DATE_BOUNDARY_POLICY)
                appendLine()
            }
            if (assistant.effectiveMemoryMode == MemoryMode.LOCAL_V1) {
                appendLine(MEMORY_PERSPECTIVE_SYSTEM_POLICY)
                appendLine()
                appendLine(STABLE_SELF_SYSTEM_POLICY)
                appendLine()
                appendLine(USER_PROFILE_SYSTEM_POLICY)
                appendLine()
                appendLine(memoryNamePolicy(assistant, settings))
                appendLine()
            }
            if (assistant.effectiveMemoryMode == MemoryMode.LOCAL_V1 && assistant.autoRecallMemory) {
                appendLine(MEMORY_CONTEXT_SYSTEM_POLICY)
                appendLine()
            }
            if (allowSkipReply) {
                appendLine("## Skip Reply")
                appendLine("If you determine that no reply is needed (e.g., the user's message doesn't require a response, or you have nothing meaningful to add), you may reply with exactly `[SKIP]` (without any other text). This message will be hidden from the user. Use this sparingly and only when truly appropriate.")
                appendLine()
            }
            appendLine("## 屏幕跳转能力")
            appendLine("想提醒${userName}查看这条回复时，例如${userName}切换应用后需要查看结果，或你有值得及时告知的内容，可以在末尾单独一行输出 [JUMP]。")
            appendLine("它会将聊天界面移到屏幕最前面，标记不会展示给${userName}。")
            if (LocalToolOption.PatUser in assistant.localTools) {
                appendLine(PAT_REPLY_POLICY)
            }
            if (splitBubbleByLine) {
                appendLine()
                appendLine("## Message Bubbles")
                appendLine("代码块和 Markdown 表格之外，每个换行都会开始一个新聊天气泡。只在需要新气泡时换行，不要输出空行。")
            }
            if (enableSimulatedThought) {
                appendLine()
                appendLine(simulatedThoughtPolicy(userPromptName(settings.displaySetting.userNickname)))
            }
        }.trim()

        val fullPrompt = buildString {
            if (personaText.isNotBlank()) {
                append(personaText)
            }

            if (stickerText.isNotBlank()) {
                if (isNotEmpty()) append("\n\n")
                append(stickerText)
                appendLine()
            }

            if (memoryText.isNotBlank()) {
                appendLine()
                append(memoryText)
            }

            appendLine()
            append(codeRulesText)

            activeToolPrompts.forEach { tp ->
                appendLine()
                append(tp)
            }

            staticPluginPromptInjections.forEach { injection ->
                appendLine()
                appendLine()
                append(injection)
            }

            if (settings.systemToolsSetting.dynamicContextEnabled || dynamicPluginEnabled || assistant.effectiveMemoryMode == MemoryMode.LOCAL_V1) {
                appendLine()
                appendLine()
                append(REFERENCE_CONTEXT_SYSTEM_POLICY)
            }

            if (settings.systemToolsSetting.dynamicContextEnabled) {
                appendLine()
                appendLine()
                append(dynamicContextPolicy)
                if (settings.systemToolsSetting.dynamicContextCalendar) {
                    appendLine()
                    append(CALENDAR_CONTEXT_POLICY)
                }
                if (desktopObservationEnabled) {
                    appendLine()
                    append(DESKTOP_OBSERVATION_POLICY)
                }
            }

            if (dynamicPluginEnabled) {
                appendLine()
                appendLine()
                append(PLUGIN_CONTEXT_SYSTEM_POLICY)
            }

            if (assistant.enableTimeReminder) {
                appendLine()
                appendLine()
                append(CONVERSATION_DATE_BOUNDARY_POLICY)
            }

            if (assistant.effectiveMemoryMode == MemoryMode.LOCAL_V1) {
                appendLine()
                appendLine()
                append(MEMORY_PERSPECTIVE_SYSTEM_POLICY)
                appendLine()
                appendLine()
                append(STABLE_SELF_SYSTEM_POLICY)
                appendLine()
                append(USER_PROFILE_SYSTEM_POLICY)
                appendLine()
                appendLine()
                append(memoryNamePolicy(assistant, settings))
            }

            if (assistant.effectiveMemoryMode == MemoryMode.LOCAL_V1 && assistant.autoRecallMemory) {
                appendLine()
                appendLine()
                append(MEMORY_CONTEXT_SYSTEM_POLICY)
            }

            if (allowSkipReply) {
                appendLine()
                appendLine()
                appendLine("## Skip Reply")
                appendLine("If you determine that no reply is needed (e.g., the user's message doesn't require a response, or you have nothing meaningful to add), you may reply with exactly `[SKIP]` (without any other text). This message will be hidden from the user. Use this sparingly and only when truly appropriate.")
            }

            appendLine()
            appendLine()
            appendLine("## 屏幕跳转能力")
            appendLine("想提醒${userName}查看这条回复时，例如${userName}切换应用后需要查看结果，或你有值得及时告知的内容，可以在末尾单独一行输出 [JUMP]。")
            appendLine("它会将聊天界面移到屏幕最前面，标记不会展示给${userName}。")

            if (LocalToolOption.PatUser in assistant.localTools) {
                appendLine()
                appendLine(PAT_REPLY_POLICY)
            }

            if (splitBubbleByLine) {
                appendLine()
                appendLine()
                appendLine("## Message Bubbles")
                appendLine("代码块和 Markdown 表格之外，每个换行都会开始一个新聊天气泡。只在需要新气泡时换行，不要输出空行。")
            }

            if (enableSimulatedThought) {
                appendLine()
                appendLine()
                appendLine(simulatedThoughtPolicy(userPromptName(settings.displaySetting.userNickname)))
            }
        }

        val fingerprint = SystemPromptFingerprint(
            totalLength = fullPrompt.length,
            totalSha256 = sha256Hex(fullPrompt),
            persona = SystemPromptSectionFingerprint("persona", personaText.length, sha256Hex(personaText)),
            memory = SystemPromptSectionFingerprint("memory", memoryText.length, sha256Hex(memoryText)),
            codeRules = SystemPromptSectionFingerprint("code_rules", codeRulesText.length, sha256Hex(codeRulesText)),
            toolPrompts = SystemPromptSectionFingerprint("tool_prompts", toolPromptsText.length, sha256Hex(toolPromptsText)),
            pluginPrompts = SystemPromptSectionFingerprint("plugin_prompts", pluginPromptsText.length, sha256Hex(pluginPromptsText)),
            dynamicPolicy = SystemPromptSectionFingerprint("dynamic_policy", dynamicPolicyText.length, sha256Hex(dynamicPolicyText)),
            externalMemory = SystemPromptSectionFingerprint("external_memory", 0, sha256Hex("")),
            recentChats = SystemPromptSectionFingerprint("recent_chats", 0, sha256Hex("")),
            toolsCount = tools.size,
            stickerPrompt = SystemPromptSectionFingerprint("stickers", stickerText.length, sha256Hex(stickerText)),
        )

        return Pair(fullPrompt, fingerprint)
    }

    fun buildStickerPrompt(stickers: List<Sticker>): String {
        val available = stickers.filter { it.name.isNotBlank() && it.url.isNotBlank() }
        if (available.isEmpty()) return ""
        return buildString {
            appendLine("## 表情包库")
            appendLine("聊天情绪自然契合时，可直接发送以下表情包（原样输出对应的 Markdown 图片）：")
            append(available.joinToString("\n") { "- ${it.toStickerMarkdown()}" })
        }
    }

    fun build(
        assistant: Assistant,
        conversationSystemPrompt: String?,
        memories: List<AssistantMemory>,
        tools: List<Tool>,
        model: Model,
        settings: Settings,
        conversationRepository: ConversationRepository? = null,
        staticPluginPromptInjections: List<String> = emptyList(),
        dynamicPluginEnabled: Boolean = false,
        allowSkipReply: Boolean = assistant.allowSkipReply,
        splitBubbleByLine: Boolean = assistant.splitBubbleByLine,
        enableSimulatedThought: Boolean = assistant.enableSimulatedThought,
        promptMessages: List<UIMessage> = emptyList(),
        stickers: List<Sticker> = emptyList(),
    ): String {
        val (prompt, fingerprint) = computeFingerprint(
            assistant = assistant,
            conversationSystemPrompt = conversationSystemPrompt,
            memories = memories,
            tools = tools,
            model = model,
            settings = settings,
            staticPluginPromptInjections = staticPluginPromptInjections,
            dynamicPluginEnabled = dynamicPluginEnabled,
            allowSkipReply = allowSkipReply,
            splitBubbleByLine = splitBubbleByLine,
            enableSimulatedThought = enableSimulatedThought,
            promptMessages = promptMessages,
            stickers = stickers,
        )
        try {
            Log.d(TAG, fingerprint.formatLog())
        } catch (_: Throwable) {
            // Android Log in unit tests might not be mocked
        }
        return prompt
    }
}


private const val CALENDAR_CONTEXT_POLICY =
    "「她的日程」记录原先安排，实际情况以她告诉我的为准。她设置的回复节奏用来理解消息间隔，到了原定的自主唤醒时间，照常给她留话。"

private const val DESKTOP_OBSERVATION_POLICY =
    "看屏、打字是当时观察到的动作。我把它留作背景，先接住她正在说的话。"
