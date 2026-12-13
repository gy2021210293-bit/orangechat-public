package me.rerere.rikkahub.data.ai

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import me.rerere.ai.core.Tool
import me.rerere.ai.provider.Model
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart
import me.rerere.ai.ui.isInvalidUnresumableToolMessage
import me.rerere.rikkahub.data.ai.transformers.MessageTransformer
import me.rerere.rikkahub.data.ai.transformers.InputMessageTransformer
import me.rerere.rikkahub.data.ai.transformers.PlaceholderTransformer
import me.rerere.rikkahub.data.ai.transformers.DocumentAsPromptTransformer
import me.rerere.rikkahub.data.ai.transformers.OcrTransformer
import me.rerere.rikkahub.data.ai.transformers.VoiceMessageTransformer
import me.rerere.rikkahub.data.ai.transformers.TemplateTransformer
import me.rerere.rikkahub.data.ai.transformers.PromptInjectionTransformer
import me.rerere.rikkahub.data.ai.transformers.TimeReminderTransformer
import me.rerere.rikkahub.data.ai.transformers.WorkspaceReminderTransformer
import me.rerere.rikkahub.data.ai.transformers.transforms
import me.rerere.rikkahub.data.datastore.Settings
import me.rerere.rikkahub.data.model.Assistant
import me.rerere.rikkahub.data.model.AssistantMemory
import me.rerere.rikkahub.data.model.Sticker
import me.rerere.rikkahub.data.repository.WorkspaceRepository

internal fun sharedInputTransformers(
    templateTransformer: TemplateTransformer,
    workspaceRepository: WorkspaceRepository,
): List<InputMessageTransformer> = listOf(
    TimeReminderTransformer,
    PromptInjectionTransformer,
    PlaceholderTransformer,
    DocumentAsPromptTransformer,
    OcrTransformer,
    VoiceMessageTransformer,
    templateTransformer,
    WorkspaceReminderTransformer(workspaceRepository, delegateWrites = true),
)

internal fun cleanSharedHistory(messages: List<UIMessage>): List<UIMessage> = messages.mapNotNull { message ->
    if (!message.isInvalidUnresumableToolMessage()) return@mapNotNull message
    val parts = message.parts.filterNot { it is UIMessagePart.Tool && !it.isExecuted }
    if (parts.isEmpty()) null else message.copy(parts = parts)
}

internal fun buildSharedSystemPrompt(
    assistant: Assistant,
    settings: Settings,
    model: Model,
    tools: List<Tool>,
    memories: List<AssistantMemory>,
    conversationSystemPrompt: String?,
    staticPlugins: List<String>,
    dynamicPluginEnabled: Boolean,
    history: List<UIMessage>,
    periodSummary: String,
    stableSelfContext: String = "",
    userProfileContext: String = "",
    stickers: List<Sticker> = emptyList(),
): String {
    val systemPrefix = SystemPromptBuilder.build(
        assistant = assistant,
        conversationSystemPrompt = conversationSystemPrompt,
        memories = memories,
        tools = tools,
        model = model,
        settings = settings,
        staticPluginPromptInjections = staticPlugins,
        dynamicPluginEnabled = dynamicPluginEnabled,
        promptMessages = history,
        stickers = stickers,
    )
    return listOf(systemPrefix, periodSummary, stableSelfContext, userProfileContext)
        .filter { it.isNotBlank() }
        .joinToString("\n\n")
}

/** Build both requests from the same history while honoring configured injection positions. */
internal suspend fun buildSharedRequestMessages(
    systemPrompt: String,
    history: List<UIMessage>,
    current: UIMessage,
    transformers: List<MessageTransformer>,
    context: Context,
    model: Model,
    assistant: Assistant,
    settings: Settings,
    processingStatus: MutableStateFlow<String?> = MutableStateFlow(null),
    workspaceCwd: String? = null,
): List<UIMessage> {
    val providerHistory = if (assistant.enableSimulatedThought) {
        history.withRecentSimulatedThoughtsInContext()
    } else history
    return (listOf(UIMessage.system(systemPrompt)) + providerHistory + current)
        .replaceGeneratedImagesWithDescriptions()
        .replaceUserStickersWithNames()
        .transforms(transformers, context, model, assistant, settings, processingStatus, workspaceCwd)
}
