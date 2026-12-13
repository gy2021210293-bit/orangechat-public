package me.rerere.rikkahub.data.ai.desire

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import me.rerere.rikkahub.data.ai.desire.db.AutonomousItemEntity

object AutonomousItemDeliveryChecker {

    private val json = Json { ignoreUnknownKeys = true }

    // 时间与周期正则：从待办描述中剔除纯时间、时长与周期修饰
    private val TIME_PATTERN = Regex(
        "\\d+点(半|\\d+分)?|\\d+:\\d+|(\\d+|半|一|两)个?小时|\\d+分钟?|\\d+秒钟?|半小时|" +
            "今天|明天|后天|大后天|今晚|明晚|昨晚|今晨|明晨|当晚|" +
            "周[一二三四五六日天]|星期[一二三四五六日天]|工作日|周末|平时|" +
            "每天|每日|每周|每星期|每月|每年|" +
            "上午|下午|晚上|早上|早晨|清晨|晨间|中午|午间|傍晚|凌晨|半夜|深夜"
    )

    // 通用停用词与泛化前缀套话：提取核心业务目标时作为噪声剔除（注意：绝不包含“打卡”等实体动词）
    private val STOPWORDS = setOf(
        // 提醒与祈使套话
        "提醒", "通知", "告诉", "告知", "说一声", "记得", "叫我", "叫醒", "叮嘱", "催促",
        "帮我", "帮忙", "需要", "主人", "一下", "问一下",
        "事项", "待办", "任务", "用户", "准时", "及时", "定时", "按时",
        // 常见泛化操作动词前缀
        "查询", "搜索", "查找", "浏览", "查看", "看下", "看一下", "看看",
        "排查", "抓取", "爬取", "整理", "计算", "生成", "更新", "清理",
        // 常见无实义连接/介词/副词
        "多", "去", "把", "并", "在", "给", "到"
    )

    // 已知常见第三方平台与其英文/拼音标识（仅用于识别平台+业务主题复合事项）
    private val KNOWN_PLATFORMS = mapOf(
        "小红书" to listOf("xiaohongshu"),
        "高德" to listOf("amap"),
        "地图" to listOf("amap", "map"),
        "b站" to listOf("bilibili"),
        "哔哩哔哩" to listOf("bilibili"),
        "知乎" to listOf("zhihu"),
        "微博" to listOf("weibo"),
        "淘宝" to listOf("taobao"),
        "京东" to listOf("jd"),
    )

    // 工具名称关键词到中文别名的映射（用于丰富 toolContext 方便检索）
    private val TOOL_NAME_ALIASES = mapOf(
        "xiaohongshu" to "小红书",
        "amap" to "高德 地图",
        "weather" to "天气",
        "search" to "搜索",
        "tavily" to "搜索",
        "exa" to "搜索",
        "bilibili" to "B站 哔哩哔哩",
        "calendar" to "日历",
        "alarm" to "闹钟",
        "camera" to "相机",
        "gallery" to "相册",
        "music" to "音乐",
        "health" to "健康 手环",
        "gadgetbridge" to "健康 手环",
    )

    data class ExtractedKeywords(
        val fullCore: String,
        val platform: String? = null,
        val platformIdentifiers: List<String> = emptyList(),
        val topic: String? = null,
    )

    /**
     * 判断事项在本轮中是否真实完成：
     * 废弃僵化的“提醒类 vs 工具类”二元分类。
     * 无论 AI 是在用户消息（deliveredMessage）中完成汇报沟通，
     * 还是在成功完成的工具调用（toolLog）中落地了业务操作，
     * 只要核心业务目标在交付物中得到实质证实，即判定完成。
     */
    fun isItemDelivered(
        item: AutonomousItemEntity,
        deliveredMessage: String,
        deliveredItemIds: Set<String> = emptySet(),
        toolLog: String = "",
    ): Boolean {
        // 1. 若本轮显式按事项 ID 关联投递，直接通过
        if (item.id in deliveredItemIds) {
            return true
        }

        val keywords = extractKeywords(item.content) ?: return false

        // 2. 检查实际投递给用户的聊天消息（deliveredMessage）
        if (deliveredMessage.isNotBlank()) {
            val cleanMessage = sanitize(deliveredMessage)
            if (cleanMessage.isNotBlank()) {
                // A. 完整核心词命中（例如“吃药”、“北京天气”、“背50个单词”）
                if (matchesText(keywords.fullCore, cleanMessage)) {
                    return true
                }
                // B. 若为“平台+具体主题”（如“小红书秋季穿搭”），聊天消息如果详尽落实了具体主题（主题长>=3，如“秋季穿搭”），亦判定完成
                if (keywords.topic != null && keywords.topic.length >= 3 && matchesText(keywords.topic, cleanMessage)) {
                    return true
                }
            }
        }

        // 3. 检查本轮成功执行的工具调用日志（toolLog）
        if (toolLog.isNotBlank()) {
            val completedCalls = parseCompletedToolCalls(toolLog)
            for (call in completedCalls) {
                val toolContext = buildToolContext(call)
                // A. 完整核心词直接在工具上下文中匹配（例如“秋季穿搭”或“北京天气”）
                if (matchesText(keywords.fullCore, toolContext)) {
                    return true
                }
                // B. 平台协同匹配：工具本身归属于该平台（通过工具名标识或别名），且工具输入/结果匹配业务主题
                if (keywords.topic != null) {
                    val platformMatchesTool = (keywords.platform != null && toolContext.contains(keywords.platform)) ||
                        keywords.platformIdentifiers.any { call.name.contains(it, ignoreCase = true) }
                    if (platformMatchesTool && matchesText(keywords.topic, toolContext)) {
                        return true
                    }
                }
            }
        }

        return false
    }

    /**
     * 提取事项的核心业务关键词及可选的平台/主题拆分
     */
    fun extractKeywords(itemContent: String): ExtractedKeywords? {
        val cleanContent = sanitize(itemContent)
        var coreText = cleanContent.replace(TIME_PATTERN, "")
        STOPWORDS.forEach { coreText = coreText.replace(it, "") }
        coreText = coreText.trim()

        val textToMatch = if (coreText.length >= 2) coreText else cleanContent
        if (textToMatch.length < 2) return null

        // 检查是否包含明确的第三方平台名（如小红书、高德），并分离出具体的业务主题
        var detectedPlatform: String? = null
        var platformIds: List<String> = emptyList()
        var detectedTopic: String? = null

        for ((platformName, ids) in KNOWN_PLATFORMS) {
            if (textToMatch.contains(platformName)) {
                detectedPlatform = platformName
                platformIds = ids
                val rem = textToMatch.replace(platformName, "").trim()
                if (rem.length >= 2) {
                    detectedTopic = rem
                }
                break
            }
        }

        return ExtractedKeywords(
            fullCore = textToMatch,
            platform = detectedPlatform,
            platformIdentifiers = platformIds,
            topic = detectedTopic,
        )
    }

    /**
     * 核心文本比对算法：
     * 1. 全词直接子串包含
     * 2. 针对短中文（2~6字），支持动宾倒装与助词插入（如“吃药”->“把药吃了/吃掉”）的滑动窗口集命中
     * 3. 针对长词（>=4字），支持长度至少为 4 的 n-gram 子词连续匹配
     */
    fun matchesText(keyword: String, target: String): Boolean {
        if (keyword.length < 2 || target.isBlank()) return false

        // 1. 全文子串直接包含
        if (target.contains(keyword)) {
            return true
        }

        // 2. 针对 2~6 字短语，字符集在局部窗口（长度 + 6）内集中出现
        if (keyword.length in 2..6) {
            val chars = keyword.toSet()
            if (chars.all { target.contains(it) }) {
                val maxWindow = keyword.length + 6
                val matchFound = target.indices.any { i ->
                    val end = minOf(i + maxWindow, target.length)
                    val window = target.substring(i, end)
                    chars.all { window.contains(it) }
                }
                if (matchFound) return true
            }
        }

        // 3. 针对 4 字以上的长词，允许长度至少为 4 的长子串连续匹配（例如“秋季穿搭”）
        if (keyword.length >= 4) {
            val longNgrams = keyword.windowed(size = 4, step = 1)
            if (longNgrams.isNotEmpty() && longNgrams.any { target.contains(it) }) {
                return true
            }
        }

        return false
    }

    private data class CompletedToolCall(
        val name: String,
        val input: String,
        val result: String,
    )

    private fun parseCompletedToolCalls(toolLog: String): List<CompletedToolCall> {
        return runCatching {
            json.parseToJsonElement(toolLog).jsonArray.mapNotNull { element ->
                val obj = element.jsonObject
                val status = obj["status"]?.jsonPrimitive?.contentOrNull
                if (status == "completed") {
                    val name = obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val input = obj["input"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val result = obj["result"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    CompletedToolCall(name, input, result)
                } else null
            }
        }.getOrDefault(emptyList())
    }

    private fun buildToolContext(call: CompletedToolCall): String {
        val aliasText = TOOL_NAME_ALIASES.entries
            .filter { (k, _) -> call.name.contains(k, ignoreCase = true) }
            .joinToString(" ") { it.value }

        return sanitize("${call.name} $aliasText ${call.input} ${call.result}")
    }

    /**
     * 兼容旧接口签名
     */
    fun isDeliveredInRun(
        itemContent: String,
        aiOutput: String,
        toolLog: String = "",
        contactMessagePersisted: Boolean = true,
    ): Boolean {
        val dummyItem = AutonomousItemEntity(
            id = "",
            assistantId = "",
            content = itemContent,
            createdAt = 0L,
            updatedAt = 0L,
        )
        val deliveredMessage = if (contactMessagePersisted) aiOutput else ""
        return isItemDelivered(
            item = dummyItem,
            deliveredMessage = deliveredMessage,
            toolLog = toolLog,
        )
    }

    fun checkReminderDelivered(itemContent: String, deliveredMessage: String): Boolean {
        val keywords = extractKeywords(itemContent) ?: return false
        val cleanMessage = sanitize(deliveredMessage)
        return matchesText(keywords.fullCore, cleanMessage) ||
            (keywords.topic != null && keywords.topic.length >= 3 && matchesText(keywords.topic, cleanMessage))
    }

    fun checkActionExecuted(itemContent: String, toolLog: String): Boolean {
        val keywords = extractKeywords(itemContent) ?: return false
        val completedCalls = parseCompletedToolCalls(toolLog)
        return completedCalls.any { call ->
            val toolContext = buildToolContext(call)
            matchesText(keywords.fullCore, toolContext) ||
                (keywords.topic != null && matchesText(keywords.topic, toolContext))
        }
    }

    private fun sanitize(text: String): String =
        text.replace(Regex("[\\s，。！？、“”《》\"'\\.,!?:：;；()（）\\[\\]\\-_`~]"), "").lowercase()
}
