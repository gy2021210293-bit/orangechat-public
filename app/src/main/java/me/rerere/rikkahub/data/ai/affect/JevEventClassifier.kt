package me.rerere.rikkahub.data.ai.affect

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import me.rerere.ai.provider.ProviderSetting
import me.rerere.rikkahub.data.datastore.Settings
import me.rerere.rikkahub.data.model.Assistant
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class JevEventClassifier {
    data class Result(
        val event: AffectiveEvent?,
        val source: String,
        val choice: String? = null,
        val confidence: Double? = null,
        val detail: String = "",
    )
    private data class Decision(val choice: String, val confidence: Double)
    private val client = OkHttpClient.Builder().callTimeout(5, TimeUnit.SECONDS).build()
    private val labels = mapOf(
        "none" to "没有明确的关系情感事件，包括纯客观知识问答、编程写代码、技能调用与工具使用请求",
        "fight" to "用户明确针对助手本人爆发强烈负面情绪、正面冲突、攻击指责、火药味质问或提出结束关系/分手（例：“你凭什么这样”、“不想理你了”、“我们分手吧”）。明确排除用户向助手倾诉外部挫折烦心事",
        "disappointment" to "用户对助手感到失落、心凉、被助手忽视或误解后的委屈，主动退缩或消极放弃（例：“算了吧”、“突然觉得挺没劲的”、“你去忙你的吧”、“反正你也不懂我”）",
        "reconciliation" to "此前处于生气或失落状态，当前用户态度明显软化、心结解开、接纳助手的道歉和哄回、重归亲近（例：“好啦原谅你了”、“别自责了”、“抱抱你”、“听你的”）",
        "heart_sharing" to "外部现实心事与避风港：用户正在讲述外部现实生活、工作职场、人际学业或家庭困扰中的难受、复杂、受挫、压力或沉重倾诉（明确不是在指责助手，不是与助手发生冲突）；判定旨在让助手作为避风港真诚陪伴与共情，绝不充当客观中立的批改者或急于给方案",
        "ask_once" to "助手防提前谢幕、防追问与止语规范（强判定铁律）：审查助手上一轮末尾（即上下文流中上一条助手的发言结尾）！若助手上一轮末尾带有任何提前谢幕词（如“睡吧/晚安/去忙吧/别管我/你先看/先这样”把散场推给对方）、或带有生活细节反问/查进度追问（如“冷不冷/吃了吗/看了什么/去哪了”等反问尾巴）；或者用户当前正在回答起居行程/生活细节（如“不冷”、“吃了”、“准备睡”），无论用户回复多么短小（即使只有一个字“嗯”），一律强制判定为 ask_once，严禁归为 casual 或 none！判定旨在下发《话说完就停 · 问过即放》，强制约束助手本轮话说完就停在平平常常的一句，绝不抢收尾，绝不追问查进度，绝不在末尾加反问尾巴",
        "initiate_topic" to "斩断旧琐事追问，承接新内容自抛新视点：前序对话中助手曾反复追问吃饭等无关紧要的无聊旧琐事，而用户在最近多轮发言中主动提出了新事情、新见闻或新话题试图转移；或对话陷入助手单向应答的被动僵局。判定旨在强制切断助手对前序旧琐事的追问惯性，严禁再提旧琐事，逼助手承接新内容并主动带来自己的兴趣、鲜明见解与新话题展开",
        "casual" to "日常轻松闲聊与松弛呼吸感：双方正在进行轻松的日常见闻分享、随口吐槽、玩笑互损、短句互动，没有明确任务目标，没有沉重的生活心事，没有关系冲突，助手上一轮也没有需要防追问的尾巴。判定旨在打碎客服式逐句对账的工单感，让助手保持短句、松弛、有呼吸感的鲜活反应",
        "affection" to "用户直接表达想念、喜欢、感谢陪伴或日常亲近",
        "intimacy_action" to "用户明确主动进入更进一步的成人身体亲密互动；普通表达喜欢、拥抱或亲吻不单独算进入",
        "intimacy_end" to "用户明确结束、暂停亲密互动，或在正在进行时明确转移话题",
        "apology" to "用户直接向助手道歉或请求原谅",
        "reject" to "用户明确要求助手停止联系、停止发消息、离开（如“别碰我”、“别再给我发消息”、“我想一个人待着”）",
    )

    suspend fun classify(settings: Settings, assistant: Assistant, text: String, recentConversation: String = ""): Result {
        val directKey = JevKeyCipher.decrypt(assistant.affectiveJevApiKey).trim()
        val providerKey = assistant.affectiveJevProviderId?.let { id ->
            settings.providers.filterIsInstance<ProviderSetting.OpenAI>()
                .firstOrNull { it.id == id && it.enabled && it.baseUrl.contains("openrouter.ai") }?.apiKey
        }
        val apiKey = directKey.ifBlank { providerKey.orEmpty() }
        if (apiKey.isBlank()) return fallback(text, "未配置可用的 Jev 密钥", source = "本地规则·Jev未配置")
        val url = assistant.affectiveJevUrl.trim()
        if (!url.startsWith("https://")) return fallback(text, "Jev 地址无效", source = "本地规则·Jev地址无效")
        return runCatching {
            val decision = call(url, apiKey, assistant.affectiveJevModel, text, recentConversation)
            val threshold = when (decision.choice) {
                "fight", "disappointment", "reconciliation", "reject" -> 0.75
                else -> 0.60
            }
            if (decision.confidence < threshold) {
                fallback(text, "置信度低于 $threshold", decision.choice, decision.confidence)
            } else {
                val event = when (decision.choice) {
                    "affection" -> AffectiveEvent.AFFECTION
                    "intimacy_action" -> AffectiveEvent.INTIMACY_ACTION
                    "intimacy_end" -> AffectiveEvent.INTIMACY_END
                    "fight" -> AffectiveEvent.FIGHT
                    "disappointment" -> AffectiveEvent.DISAPPOINTMENT
                    "reconciliation" -> AffectiveEvent.RECONCILIATION
                    "heart_sharing" -> AffectiveEvent.HEART_SHARING
                    "ask_once" -> AffectiveEvent.ASK_ONCE
                    "initiate_topic" -> AffectiveEvent.INITIATE_TOPIC
                    "casual" -> AffectiveEvent.CASUAL
                    "apology" -> AffectiveEvent.APOLOGY
                    "reject" -> AffectiveEvent.REJECT
                    "none" -> AffectiveEvent.NONE
                    else -> return@runCatching fallback(text, "返回了未知分类", decision.choice, decision.confidence)
                }
                Result(event, "Jev", decision.choice, decision.confidence)
            }
        }.getOrElse { error ->
            if (error is CancellationException) throw error
            val reason = error.message?.takeIf { it.startsWith("Jev HTTP ") }
                ?: if (error is java.net.SocketTimeoutException) "请求超时" else "网络或响应格式错误"
            fallback(text, reason)
        }
    }

    private fun fallback(
        text: String,
        detail: String,
        choice: String? = null,
        confidence: Double? = null,
        source: String = "本地规则·Jev失败",
    ) = Result(CompanionSentinel.classify(text), source, choice, confidence, detail)

    private suspend fun call(url: String, apiKey: String, model: String, text: String, recentConversation: String): Decision = withContext(Dispatchers.IO) {
        val criteria = buildJsonObject { labels.forEach { (key, description) -> put(key, description) } }
        val body = buildJsonObject {
            put("model", model.ifBlank { "typesafe/jev-1.13" })
            put("state", buildString {
                if (recentConversation.isNotBlank()) {
                    append("【前序上下文流（必须仔细审查助手的上一轮发言末尾，检查是否存在提前谢幕、追问或关怀反问）】：\n")
                    append(recentConversation)
                    append("\n\n")
                }
                append("【当前用户最新消息】：\n")
                append(text.take(2000))
            })
            put("questions", buildJsonObject {
                put("event", buildJsonObject {
                    put("type", "choice")
                    put("instructions", "你是最高级别的伴侣交互诊断官。你必须结合【前序上下文（重点审查助手上一轮末尾）】与【当前用户最新消息】，按以下严格顺序诊断并选出唯一最契合的行为标签：1. 关系危机（最高优先级，一票否决）：fight(用户指责攻击或提分手)、disappointment(用户心凉失望委屈后退)、reconciliation(此前冲突但当前情绪实质软化和解)、reject(要求停止联系离开)。明确排除用户倾诉外部职场现实挫折；2. 助手恶习审查与止语铁律(ask_once)：审查助手上一轮！若助手上一轮末尾带有任何提前谢幕词（如睡吧/晚安/去忙吧/别管我/你先看/先这样等把散场推给对方）、或带有生活细节反问/查进度追问（如冷不冷/吃了吗/看了什么/到家没等反问尾巴）；或者用户当前正在回答起居行程/生活细节（如不冷、吃了、准备睡），无论用户回复多么短小（即使只有一个字“嗯”），一律强制判定为 ask_once，绝不可归为 casual 或 none！下发《话说完就停·问过即放》，强制约束助手本轮话说完就停在平平常常的一句，绝不抢收尾，绝不追问查进度，绝不在末尾加反问尾巴；3. 外部现实心事(heart_sharing)：用户倾诉外部现实生活、工作挫折或沉重心事，充当避风港真诚陪伴（明确非指责助手）；4. 斩断旧琐事与主动起题(initiate_topic)：助手前序陷入反复追问无聊琐事，而用户多轮发言主动带来新内容试图转移；或对话陷入助手单向应答僵局。必须选此标签，彻底切断旧琐事追问，逼助手承接新内容自抛新视点！5. 普通轻松日常(casual)：轻松无负担的日常分享、玩笑互损、短句接话，无沉重话题也无追问尾巴，打碎客服工单感；affection为用户表达想念、爱意、亲昵撒娇；6. 身体亲密与客观工具：intimacy_action、intimacy_end、none。")
                    put("criteria", criteria)
                })
            })
        }.toString()
        val request = Request.Builder().url(url)
            .header("Authorization", "Bearer $apiKey")
            .post(body.toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Jev HTTP ${response.code}")
            val answer = Json.parseToJsonElement(response.body?.string().orEmpty())
                .jsonObject["answers"]!!.jsonObject["event"]!!.jsonObject
            val choice = answer["choice"]?.jsonPrimitive?.contentOrNull ?: error("Jev missing choice")
            val confidence = answer["confidence"]?.jsonPrimitive?.doubleOrNull ?: error("Jev missing confidence")
            Decision(choice, confidence)
        }
    }
}
