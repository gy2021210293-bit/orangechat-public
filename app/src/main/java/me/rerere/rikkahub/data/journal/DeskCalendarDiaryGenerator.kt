/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.journal

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import me.rerere.ai.core.MessageRole
import me.rerere.ai.core.ReasoningLevel
import me.rerere.ai.provider.ProviderManager
import me.rerere.ai.provider.TextGenerationParams
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart
import me.rerere.rikkahub.data.datastore.SettingsStore
import me.rerere.rikkahub.data.datastore.findModelById
import me.rerere.rikkahub.data.datastore.findProvider
import me.rerere.rikkahub.data.datastore.getAssistantById
import me.rerere.rikkahub.data.datastore.getCurrentChatModel
import me.rerere.rikkahub.data.diet.DietRepository
import me.rerere.rikkahub.data.memory.v1.MemoryImageService
import me.rerere.rikkahub.data.repository.ConversationRepository
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.uuid.Uuid

data class CalendarChatCandidate(
    val index: Int,
    val who: String,
    val time: String,
    val text: String,
    val conversationId: String,
    val messageId: String,
)

data class CalendarDayQuote(
    val who: String,
    val time: String,
    val text: String,
    val conversationId: String = "",
    val messageId: String = "",
)

data class CalendarDayMaterialSummary(
    val chatCount: Int,
    val photoCount: Int,
    val hasFood: Boolean,
    val hasHealth: Boolean,
    val hasWeather: Boolean,
    val candidates: List<CalendarChatCandidate>,
)

data class GeneratedDiaryResult(
    val title: String,
    val body: String,
    val quote: CalendarDayQuote?,
)

object DeskCalendarDiaryGenerator {
    private val lenientJson = Json { ignoreUnknownKeys = true; isLenient = true }

    fun extractDayQuote(savedDay: JsonObject?): CalendarDayQuote? {
        val chatList = (savedDay?.get("chat") as? JsonArray).orEmpty()
        val first = chatList.firstOrNull { item ->
            val obj = item as? JsonObject ?: return@firstOrNull false
            !obj.string("p").isNullOrBlank()
        } as? JsonObject ?: return null
        return CalendarDayQuote(
            who = first.string("w").orEmpty().ifBlank { "her" },
            time = first.string("t").orEmpty(),
            text = first.string("p").orEmpty().trim(),
            conversationId = first.string("conversation_id").orEmpty(),
            messageId = first.string("message_id").orEmpty(),
        )
    }

    fun CalendarDayQuote.toJsonObject(): JsonObject = buildJsonObject {
        put("w", who.ifBlank { "her" })
        put("t", time)
        put("p", text.trim())
        if (conversationId.isNotBlank()) put("conversation_id", conversationId)
        if (messageId.isNotBlank()) put("message_id", messageId)
        put("via", if (messageId.isNotBlank()) "聊天" else "手记")
    }

    suspend fun loadDayChatCandidates(
        conversationId: String,
        dayId: String,
        conversationRepository: ConversationRepository,
    ): List<CalendarChatCandidate> = withContext(Dispatchers.IO) {
        val conversation = runCatching {
            conversationRepository.getConversationById(Uuid.parse(conversationId))
        }.getOrNull() ?: return@withContext emptyList()

        conversation.currentMessages
            .asSequence()
            .filter { it.role == MessageRole.USER || it.role == MessageRole.ASSISTANT }
            .filter { it.createdAt.date.toString() == dayId }
            .mapNotNull { message ->
                val text = message.parts
                    .filterIsInstance<UIMessagePart.Text>()
                    .filter { it.metadata?.containsKey("orangechat_event") != true }
                    .joinToString("\n") { it.text }
                    .trim()
                if (text.isBlank()) return@mapNotNull null
                Triple(
                    if (message.role == MessageRole.USER) "her" else "me",
                    message.createdAt.time.toString().take(5),
                    message.id.toString() to text,
                )
            }
            .mapIndexed { idx, (who, time, pair) ->
                CalendarChatCandidate(
                    index = idx,
                    who = who,
                    time = time,
                    text = pair.second,
                    conversationId = conversationId,
                    messageId = pair.first,
                )
            }
            .toList()
    }

    suspend fun loadDayMaterialSummary(
        context: Context,
        conversationId: String,
        assistantId: String,
        dayId: String,
        healthDbPath: String,
        conversationRepository: ConversationRepository,
        imageService: MemoryImageService,
        dietRepository: DietRepository,
    ): CalendarDayMaterialSummary = withContext(Dispatchers.IO) {
        val candidates = loadDayChatCandidates(conversationId, dayId, conversationRepository)
        val photoSources = (imageService.sourcesForDate(dayId, assistantId) as? JsonObject)
            ?.get("photos") as? JsonArray
        val photoCount = photoSources.orEmpty().count { item ->
            val imageId = (item as? JsonObject)?.string("id") ?: return@count false
            imageService.imageFileUri(imageId) != null
        }
        val external = JournalExternalSources.read(context, dayId, healthDbPath, dietRepository)
        val foodItems = ((external["food"] as? JsonObject)?.get("items") as? JsonArray).orEmpty()
        val healthItems = (external["health"] as? JsonArray).orEmpty()
        val weather = imageService.getDocument("wx", dayId) as? JsonObject
        CalendarDayMaterialSummary(
            chatCount = candidates.size,
            photoCount = photoCount,
            hasFood = foodItems.isNotEmpty(),
            hasHealth = healthItems.isNotEmpty(),
            hasWeather = weather != null,
            candidates = candidates,
        )
    }

    suspend fun generateAndSave(
        context: Context,
        conversationId: String,
        dayId: String,
        userSupplement: String,
        lockedQuote: CalendarDayQuote?,
        settingsStore: SettingsStore,
        providerManager: ProviderManager,
        conversationRepository: ConversationRepository,
        imageService: MemoryImageService,
        dietRepository: DietRepository,
        onStatusChange: (String) -> Unit = {},
    ): GeneratedDiaryResult = withContext(Dispatchers.IO) {
        onStatusChange("正在整理这一天的聊天与记录…")
        val settings = settingsStore.settingsFlow.value
        val conversation = conversationRepository.getConversationById(Uuid.parse(conversationId))
            ?: error("找不到当前会话")
        val assistant = settings.getAssistantById(conversation.assistantId)
        val assistantId = conversation.assistantId.toString()
        val userName = settings.displaySetting.userNickname.ifBlank { "我" }
        val assistantName = assistant?.name?.ifBlank { "AI" } ?: "AI"

        val model = assistant?.chatModelId?.let { settings.findModelById(it) }
            ?: settings.getCurrentChatModel()
            ?: settings.findModelById(settings.chatModelId)
            ?: error("未配置可用的聊天模型，请先在设置中选择模型")
        val provider = model.findProvider(settings.providers)
            ?: error("找不到模型对应的服务商配置")
        val providerImpl = providerManager.getProviderByType(provider)

        val candidates = loadDayChatCandidates(conversationId, dayId, conversationRepository)

        val initialPhotoRoot = imageService.sourcesForDate(dayId, assistantId) as? JsonObject
        val pendingIds = (initialPhotoRoot?.get("photos") as? JsonArray).orEmpty().mapNotNull { item ->
            val obj = item as? JsonObject ?: return@mapNotNull null
            val status = obj.string("status")
            if (status == "PENDING" || status == "FAILED") obj.string("id") else null
        }
        if (pendingIds.isNotEmpty()) {
            onStatusChange("正在理解当天的照片内容…")
            runCatching { imageService.processPendingImagesNow(pendingIds) }
        }
        val photoRoot = imageService.sourcesForDate(dayId, assistantId) as? JsonObject
        val photoDescriptions = (photoRoot?.get("photos") as? JsonArray).orEmpty().mapNotNull { item ->
            val obj = item as? JsonObject ?: return@mapNotNull null
            val desc = obj.string("description").orEmpty().trim()
            val ocr = obj.string("text").orEmpty().trim()
            when {
                desc.isNotBlank() && ocr.isNotBlank() -> "$desc（图中文字：$ocr）"
                desc.isNotBlank() -> desc
                ocr.isNotBlank() -> "图中文字：$ocr"
                else -> null
            }
        }

        val external = JournalExternalSources.read(
            context = context,
            date = dayId,
            healthDbPath = settings.systemToolsSetting.gadgetbridgeDbPath,
            dietRepository = dietRepository,
        )
        val foodDishes = ((external["food"] as? JsonObject)?.get("items") as? JsonArray).orEmpty().mapNotNull {
            ((it as? JsonArray)?.firstOrNull() as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank)
        }
        val healthItems = (external["health"] as? JsonArray).orEmpty().mapNotNull { item ->
            val obj = item as? JsonObject ?: return@mapNotNull null
            val n = obj.string("n").orEmpty()
            val s = obj.string("s").orEmpty()
            if (n.isNotBlank() && s.isNotBlank()) "$n $s" else null
        }
        val weather = imageService.getDocument("wx", dayId) as? JsonObject
        val existingDay = imageService.getDocument("day", dayId) as? JsonObject
        val existingBody = (existingDay?.get("text") as? JsonObject)?.string("p1").orEmpty().trim()
        val trimmedSupplement = userSupplement.trim()

        val hasAnyMaterial = candidates.isNotEmpty() ||
            photoDescriptions.isNotEmpty() ||
            foodDishes.isNotEmpty() ||
            healthItems.isNotEmpty() ||
            trimmedSupplement.isNotBlank() ||
            existingBody.isNotBlank()

        if (!hasAnyMaterial) {
            error("这一天还没有聊天、图片或补充内容，可以先补充几句再让 AI 写。")
        }

        val prompt = buildPrompt(
            dayId = dayId,
            userName = userName,
            assistantName = assistantName,
            systemPrompt = assistant?.systemPrompt.orEmpty(),
            userSupplement = trimmedSupplement,
            candidates = candidates,
            photoDescriptions = photoDescriptions,
            foodDishes = foodDishes,
            healthItems = healthItems,
            weather = weather,
            existingBody = existingBody,
            lockedQuote = lockedQuote,
        )

        onStatusChange("AI 正在静默撰写这一天的日记…")
        val response = providerImpl.generateText(
            providerSetting = provider,
            messages = listOf(
                UIMessage(
                    role = MessageRole.USER,
                    parts = listOf(UIMessagePart.Text(prompt)),
                )
            ),
            params = TextGenerationParams(
                model = model,
                reasoningLevel = ReasoningLevel.OFF,
                maxTokens = 1536,
            ),
        )

        val rawText = response.choices.firstOrNull()?.message?.toText()?.trim().orEmpty()
        if (rawText.isBlank()) error("模型返回了空内容，请稍后重试")

        val parsed = parseGeneratedDiaryJson(
            rawText = rawText,
            candidates = candidates,
            lockedQuote = lockedQuote,
            fallbackTitle = existingDay?.string("title")?.takeIf { it.isNotBlank() && it != "未命名的一页" } ?: "这一天的记录",
        )

        val savedQuote = lockedQuote ?: parsed.quote ?: extractDayQuote(existingDay)
        val existingText = existingDay?.get("text") as? JsonObject
        val updatedDoc = buildJsonObject {
            existingDay?.forEach { (key, value) ->
                if (key !in setOf("title", "text", "chat", "day", "status", "by", "ts")) {
                    put(key, value)
                }
            }
            if (existingDay?.get("wx") == null && weather != null) {
                put("wx", weather)
            }
            put("day", dayId)
            put("title", parsed.title)
            put("status", "done")
            put("by", "assistant")
            put("ts", System.currentTimeMillis())
            put("text", buildJsonObject {
                existingText?.forEach { (key, value) ->
                    if (key != "p1") put(key, value)
                }
                put("p1", parsed.body)
            })
            put("chat", buildJsonArray {
                savedQuote?.let { add(it.toJsonObject()) }
            })
        }
        imageService.setDocument("day", dayId, updatedDoc)

        parsed.copy(quote = savedQuote)
    }

    private fun buildPrompt(
        dayId: String,
        userName: String,
        assistantName: String,
        systemPrompt: String,
        userSupplement: String,
        candidates: List<CalendarChatCandidate>,
        photoDescriptions: List<String>,
        foodDishes: List<String>,
        healthItems: List<String>,
        weather: JsonObject?,
        existingBody: String,
        lockedQuote: CalendarDayQuote?,
    ): String {
        val targetDate = runCatching { LocalDate.parse(dayId) }.getOrNull()
        val today = LocalDate.now()
        val relativeHint = if (targetDate != null) {
            val diff = ChronoUnit.DAYS.between(targetDate, today)
            when {
                diff == 0L -> "（今天）"
                diff == 1L -> "（昨天，补写）"
                diff > 1L -> "（${diff}天前，补写）"
                else -> ""
            }
        } else ""

        val promptCandidates = candidates.takeLast(80)
        return buildString {
            appendLine("请帮 $userName 整理并撰写 $dayId$relativeHint 的台历日记。")
            appendLine("你需要根据真实素材写一篇自然、有温度、不浮夸的中文日记。")
            appendLine()
            appendLine("写作要求：")
            appendLine("1. 严格基于下方提供的真实素材与用户补充来写，不要编造未发生的事件或细节。")
            appendLine("2. 篇幅约 180-400 字，分段自然，像真正在台历纸面上留下的这一天记录。")
            appendLine("3. title 必须是 6-18 字的概括标题，体现当天特点，不能只写日期。")
            if (lockedQuote != null) {
                appendLine("4. 用户已选好当日摘录，quote_index 直接返回 null。")
            } else if (promptCandidates.isNotEmpty()) {
                appendLine("4. 从下方带编号的当天聊天记录里，挑选最打动人或最能代表这一天的一句原话，把它的数字编号填进 quote_index；若没有合适的则填 null。不要改写原话。")
            } else {
                appendLine("4. 当天没有聊天记录，quote_index 返回 null。")
            }
            appendLine("5. 只输出一个合法 JSON 对象，不要附加解释或多余文字，格式如下：")
            appendLine("""{"title":"标题","body":"日记正文","quote_index":0}""")
            appendLine()

            val compactPersona = systemPrompt.trim().take(800)
            if (compactPersona.isNotBlank()) {
                appendLine("你的角色语气参考（$assistantName）：")
                appendLine(compactPersona)
                appendLine()
            }

            if (userSupplement.isNotBlank()) {
                appendLine("【用户写前补充（重点纳入）】")
                appendLine(userSupplement)
                appendLine()
            }

            if (existingBody.isNotBlank()) {
                appendLine("【这一天已有的日记草稿（可在此基础上润色或结合新补充重写）】")
                appendLine(existingBody)
                appendLine()
            }

            weather?.let { wx ->
                val cond = wx.string("cond").orEmpty()
                val city = wx.string("city") ?: wx.string("at").orEmpty()
                val hi = wx.string("hi").orEmpty()
                val lo = wx.string("lo").orEmpty()
                val line = listOfNotNull(
                    city.takeIf(String::isNotBlank),
                    cond.takeIf(String::isNotBlank),
                    if (lo.isNotBlank() && hi.isNotBlank()) "$lo~$hi°C" else null,
                ).joinToString(" · ")
                if (line.isNotBlank()) {
                    appendLine("【天气】$line")
                    appendLine()
                }
            }

            if (foodDishes.isNotEmpty()) {
                appendLine("【饮食记录】${foodDishes.joinToString("、")}")
                appendLine()
            }

            if (healthItems.isNotEmpty()) {
                appendLine("【健康数据】${healthItems.joinToString(" · ")}")
                appendLine()
            }

            if (photoDescriptions.isNotEmpty()) {
                appendLine("【当天照片观察（仅供参考，不要把猜测当确定事实）】")
                photoDescriptions.take(10).forEachIndexed { idx, desc ->
                    appendLine("${idx + 1}. $desc")
                }
                appendLine()
            }

            if (promptCandidates.isNotEmpty()) {
                appendLine("【当天聊天记录（编号供 quote_index 引用）】")
                var budget = 7500
                promptCandidates.forEach { item ->
                    val speaker = if (item.who == "her") userName else assistantName
                    val clipped = item.text.replace('\n', ' ').take(240)
                    val line = "[${item.index}] (${item.time}) $speaker: $clipped"
                    if (budget - line.length > 0) {
                        appendLine(line)
                        budget -= line.length
                    }
                }
            }
        }
    }

    internal fun parseGeneratedDiaryJson(
        rawText: String,
        candidates: List<CalendarChatCandidate>,
        lockedQuote: CalendarDayQuote? = null,
        fallbackTitle: String = "这一天的记录",
    ): GeneratedDiaryResult {
        val cleaned = rawText
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        val jsonCandidate = extractJsonObjectSlice(cleaned)
        val parsedObj = jsonCandidate?.let { slice ->
            runCatching { lenientJson.parseToJsonElement(slice) as? JsonObject }.getOrNull()
        }

        if (parsedObj != null) {
            val rawTitle = parsedObj.string("title").orEmpty().trim()
            val title = rawTitle
                .takeIf { it.isNotBlank() && !isDateOnlyTitle(it) }
                ?: fallbackTitle
            val body = parsedObj.string("body").orEmpty().trim()
            val quoteIndex = (parsedObj["quote_index"] as? JsonPrimitive)?.intOrNull
            val picked = lockedQuote ?: quoteIndex?.let { idx ->
                candidates.firstOrNull { it.index == idx }?.let { c ->
                    CalendarDayQuote(
                        who = c.who,
                        time = c.time,
                        text = c.text,
                        conversationId = c.conversationId,
                        messageId = c.messageId,
                    )
                }
            }
            if (body.isNotBlank()) {
                return GeneratedDiaryResult(title = title, body = body, quote = picked)
            }
        }

        return GeneratedDiaryResult(
            title = fallbackTitle,
            body = cleaned.ifBlank { "今天留下一段安静的空白。" },
            quote = lockedQuote,
        )
    }

    private fun extractJsonObjectSlice(text: String): String? {
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return text.substring(start, end + 1)
    }

    private fun isDateOnlyTitle(title: String): Boolean =
        title.matches(Regex("(?:\\d{4}[-/.年])?\\d{1,2}[-/.月]\\d{1,2}日?"))

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull
}
