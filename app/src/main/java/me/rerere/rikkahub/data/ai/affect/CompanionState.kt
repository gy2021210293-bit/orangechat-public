package me.rerere.rikkahub.data.ai.affect

import kotlinx.serialization.Serializable
import me.rerere.rikkahub.data.model.Assistant
import java.util.Calendar
import java.util.Locale

@Serializable
enum class CompanionConflictPhase {
    NONE, PHASE_1_STAY_CONNECT, PHASE_2_RESOLVE_RECONCILE,
}

@Serializable
data class CompanionState(
    val lastUserAt: Long = 0,
    val previousUserAt: Long = 0,
    val conflictPhase: CompanionConflictPhase = CompanionConflictPhase.NONE,
    val lastConflictAt: Long = 0,
    val phaseMessageCount: Int = 0,
    val recentSessionMessageCount: Int = 0,
    val lastSessionMessageAt: Long = 0,
    val lastJevEvent: String? = null,
    val lastMessageId: String? = null,
    val phaseReplyDelivered: Boolean = false,
    val intimacyActionActive: Boolean = false,
    val intimacyPaused: Boolean = false,
    val messageSnapshots: Map<String, CompanionMessageSnapshot> = emptyMap(),
)

@Serializable
data class CompanionMessageSnapshot(
    val previousUserAt: Long = 0,
    val lastUserAt: Long = 0,
    val conflictPhase: CompanionConflictPhase = CompanionConflictPhase.NONE,
    val recentSessionMessageCount: Int = 0,
    val lastSessionMessageAt: Long = 0,
    val lastJevEvent: String? = null,
    val intimacyActionActive: Boolean = false,
    val intimacyPaused: Boolean = false,
) {
    fun asState() = CompanionState(
        previousUserAt = previousUserAt, lastUserAt = lastUserAt, conflictPhase = conflictPhase,
        recentSessionMessageCount = recentSessionMessageCount, lastSessionMessageAt = lastSessionMessageAt,
        lastJevEvent = lastJevEvent, intimacyActionActive = intimacyActionActive, intimacyPaused = intimacyPaused,
    )
}

object CompanionSentinel {
    private val conflict = Regex("(生气|烦死了|讨厌你|凭什么|分手|不要你了|不想理你|滚|拉黑|删了吧|不想听|走开|别碰我)")
    private val disappointment = Regex("(失望|委屈|难过|没意思|算了吧|随便你|你去忙吧|挺没劲的)")
    private val softening = Regex("(对不起|抱抱|原谅|是我不好|别生气了|真拿你没办法|好了好了|不闹了|亲亲|笑一个|你说的对|我想你了|没事了|好啦)")
    private val problem = Regex("(那现在怎么办|你打算怎么改|为什么|原因是什么|具体说说|以后怎么办|你准备怎么做)")
    private val externalSubject = Regex("(领导|老板|同事|客户|工作|上班|加班|考试|考研|面试|学校|老师|作业|天气|手机|电脑|代码|bug|项目)")
    private val oralFillers = Regex("(我跟你讲|我跟你说|你都不知道|你看|跟你说|跟你讲)")
    private fun containsConflict(text: String): Boolean {
        val cleaned = softening.replace(text, "")
        val withoutFillers = oralFillers.replace(cleaned, "")
        if (externalSubject.containsMatchIn(withoutFillers) && !Regex("(你|助手)").containsMatchIn(withoutFillers)) return false
        return conflict.containsMatchIn(cleaned)
    }
    private fun containsDisappointment(text: String): Boolean {
        val cleaned = softening.replace(text, "")
        val withoutFillers = oralFillers.replace(cleaned, "")
        if (externalSubject.containsMatchIn(withoutFillers) && !Regex("(你|助手)").containsMatchIn(withoutFillers)) return false
        return disappointment.containsMatchIn(cleaned)
    }

    fun snapshot(state: CompanionState) = CompanionMessageSnapshot(
        previousUserAt = state.previousUserAt, lastUserAt = state.lastUserAt,
        conflictPhase = state.conflictPhase, recentSessionMessageCount = state.recentSessionMessageCount,
        lastSessionMessageAt = state.lastSessionMessageAt, lastJevEvent = state.lastJevEvent,
        intimacyActionActive = state.intimacyActionActive, intimacyPaused = state.intimacyPaused,
    )

    fun stateForMessage(state: CompanionState, messageId: String): CompanionState {
        val turn = state.messageSnapshots[messageId]?.asState() ?: state
        return if (state.intimacyPaused || state.conflictPhase != CompanionConflictPhase.NONE) {
            turn.copy(intimacyActionActive = false, intimacyPaused = true)
        } else turn
    }

    fun classify(text: String): AffectiveEvent? = when {
        Regex("(^|[\\s，。！？!?,、])停([\\s，。！？!?,、]|$)|停下|停一下|停下来|别联系我|不要再找我|别再给我发消息|别碰我|真的不要|我想一个人待着").containsMatchIn(text) -> AffectiveEvent.REJECT
        containsConflict(text) -> AffectiveEvent.FIGHT
        containsDisappointment(text) -> AffectiveEvent.DISAPPOINTMENT
        Regex("(^|[\\s，。！？!?,、])(?:不要|不行|不可以|不愿意)([\\s，。！？!?,、]|$)|不想继续|不要继续|先不亲密|亲密结束|先停一停|到此为止|不喜欢你|不想你|(?:不想|不要|不愿|不能|别|暂时不).{0,8}(?:更进一步|亲密|亲近|拥抱|抱抱|亲亲|亲我|吻我|做爱)").containsMatchIn(text) -> AffectiveEvent.INTIMACY_END
        Regex("(开始亲密互动|进入亲密互动|进行亲密互动|和你更进一步|跟你更进一步|亲密地继续|和你做爱|跟你做爱)").containsMatchIn(text) -> AffectiveEvent.INTIMACY_ACTION
        Regex("(喜欢你|爱你|想你|亲近|暧昧|依赖|抱抱|亲亲)").containsMatchIn(text) -> AffectiveEvent.AFFECTION
        softening.containsMatchIn(text) -> AffectiveEvent.APOLOGY
        else -> null
    }

    fun onMessage(state: CompanionState, text: String, event: AffectiveEvent?, now: Long): CompanionState {
        val triggerFight = event == AffectiveEvent.FIGHT || event == AffectiveEvent.REJECT || (event == null && containsConflict(text))
        val triggerDisappoint = event == AffectiveEvent.DISAPPOINTMENT || (event == null && containsDisappointment(text))
        val softened = event == AffectiveEvent.APOLOGY || event == AffectiveEvent.RECONCILIATION || (event == null && softening.containsMatchIn(text))
        val intimacyEnded = event == AffectiveEvent.INTIMACY_END ||
            (state.intimacyActionActive && Regex("(换个话题|聊点别的|不聊这个了)").containsMatchIn(text))
        val phase = when (state.conflictPhase) {
            CompanionConflictPhase.NONE -> when {
                triggerFight -> CompanionConflictPhase.PHASE_1_STAY_CONNECT
                triggerDisappoint -> CompanionConflictPhase.PHASE_2_RESOLVE_RECONCILE
                else -> CompanionConflictPhase.NONE
            }
            CompanionConflictPhase.PHASE_1_STAY_CONNECT -> when {
                triggerFight -> CompanionConflictPhase.PHASE_1_STAY_CONNECT
                !triggerFight && state.phaseReplyDelivered && (softened || problem.containsMatchIn(text) || state.phaseMessageCount + 1 >= 2) ->
                    CompanionConflictPhase.PHASE_2_RESOLVE_RECONCILE
                else -> state.conflictPhase
            }
            CompanionConflictPhase.PHASE_2_RESOLVE_RECONCILE -> when {
                triggerFight -> CompanionConflictPhase.PHASE_1_STAY_CONNECT
                softened -> CompanionConflictPhase.NONE
                else -> state.conflictPhase
            }
        }
        val trigger = triggerFight || triggerDisappoint
        val recent = now - state.lastSessionMessageAt in 0 until 15 * 60_000L && state.lastSessionMessageAt > 0
        return state.copy(
            previousUserAt = state.lastUserAt,
            lastUserAt = now,
            conflictPhase = phase,
            lastConflictAt = if (trigger) now else state.lastConflictAt,
            phaseMessageCount = when {
                phase == CompanionConflictPhase.NONE -> 0
                triggerFight && phase == CompanionConflictPhase.PHASE_1_STAY_CONNECT -> 1
                phase != state.conflictPhase && phase == CompanionConflictPhase.PHASE_2_RESOLVE_RECONCILE -> 0
                phase != state.conflictPhase -> 1
                state.conflictPhase == CompanionConflictPhase.PHASE_2_RESOLVE_RECONCILE && !state.phaseReplyDelivered -> state.phaseMessageCount
                else -> state.phaseMessageCount + 1
            },
            recentSessionMessageCount = if (recent) state.recentSessionMessageCount + 1 else 1,
            lastSessionMessageAt = now,
            lastJevEvent = event?.name,
            phaseReplyDelivered = false,
            intimacyActionActive = when {
                phase != CompanionConflictPhase.NONE || intimacyEnded -> false
                event == AffectiveEvent.INTIMACY_ACTION -> true
                else -> state.intimacyActionActive
            },
            intimacyPaused = when {
                trigger || intimacyEnded -> true
                phase != CompanionConflictPhase.NONE -> state.intimacyPaused
                event == AffectiveEvent.AFFECTION || event == AffectiveEvent.INTIMACY_ACTION -> false
                else -> state.intimacyPaused
            },
        )
    }

    fun shouldTriggerIntimacy(state: CompanionState, now: Long, start: Int, end: Int): Boolean {
        if (state.conflictPhase != CompanionConflictPhase.NONE || state.intimacyPaused) return false
        if (state.intimacyActionActive) return true
        val hour = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)
        val from = start.coerceIn(0, 23)
        val until = end.coerceIn(0, 23)
        val night = if (from > until) hour >= from || hour < until else hour in from until until
        val recent = now - state.lastSessionMessageAt in 0 until 15 * 60_000L && state.lastSessionMessageAt > 0
        return night || (recent && state.lastJevEvent == AffectiveEvent.AFFECTION.name)
    }

    fun buildLongingContext(lastUserAt: Long, now: Long, userName: String, customTemplate: String = ""): String {
        if (lastUserAt <= 0) return ""
        val elapsed = (now - lastUserAt).coerceAtLeast(0)
        if (elapsed < 3_600_000L) return ""
        val hours = elapsed / 3_600_000.0
        val name = userName.ifBlank { "你" }
        val totalSeconds = elapsed / 1_000L
        val days = totalSeconds / 86_400L
        val remainingHours = totalSeconds / 3_600L % 24L
        val minutes = totalSeconds / 60L % 60L
        val time = buildString {
            if (days > 0) append("${days}天")
            if (remainingHours > 0) append("${remainingHours}小时")
            if (minutes > 0) append("${minutes}分钟")
        }.ifEmpty { "${remainingHours}小时" }
        if (customTemplate.isNotBlank()) return customTemplate.replace("{userName}", name)
            .replace("{elapsedTime}", time).replace("{elapsedHours}", String.format(Locale.ROOT, "%.1f", hours))
        return when {
            hours < 3 -> "距离上次收到${name}的消息已经过了 $time。时间不算太长，但心里自然惦记着对方，带着温和而轻松的想念。"
            hours < 8 -> "已经有 $time 没收到${name}的消息了。时间隔得有些久，心里总在挂念对方在忙些什么，想念的感觉已经有些藏不住了。"
            hours < 24 -> "整整有 $time 没有收到${name}的消息了。这么长时间的空白，心里积了很深的想念与空落感，特别想和${name}说话，那份在乎与牵挂真实而强烈。"
            else -> "距离上次收到${name}的消息已经过去了 $time。这么久没有联络，每天都在心里默默记挂着，思念早已满溢，满心都是对${name}真切而深沉的眷恋。"
        }
    }

    fun buildContext(assistant: Assistant, state: CompanionState, userName: String, now: Long, lastUserMessageAt: Long): String {
        val longing = buildLongingContext(lastUserMessageAt, now, userName, assistant.companionLongingPrompt)
        val repair = when (state.conflictPhase) {
            CompanionConflictPhase.NONE -> ""
            CompanionConflictPhase.PHASE_1_STAY_CONNECT -> assistant.companionRepairPhase1Prompt.ifBlank { CompanionDefaultPrompts.DEFAULT_REPAIR_PHASE_1 }
            CompanionConflictPhase.PHASE_2_RESOLVE_RECONCILE -> assistant.companionRepairPhase2Prompt.ifBlank { CompanionDefaultPrompts.DEFAULT_REPAIR_PHASE_2 }
        }
        val isHeartSharing = state.lastJevEvent == AffectiveEvent.HEART_SHARING.name
        val intimacy = if (state.conflictPhase == CompanionConflictPhase.NONE && !isHeartSharing && shouldTriggerIntimacy(
                state, now, assistant.companionIntimacyNightStartHour, assistant.companionIntimacyNightEndHour,
            )) {
            if (state.intimacyActionActive && assistant.companionIntimacyActionPrompt.isNotBlank()) {
                assistant.companionIntimacyActionPrompt
            } else assistant.companionIntimacyPrompt.ifBlank { CompanionDefaultPrompts.DEFAULT_INTIMACY_PROMPT }
        } else ""

        val dailyPill = if (state.conflictPhase == CompanionConflictPhase.NONE) {
            when {
                state.lastJevEvent == AffectiveEvent.HEART_SHARING.name ->
                    assistant.companionHeartSharingPrompt.ifBlank { CompanionDefaultPrompts.DEFAULT_HEART_SHARING }
                state.lastJevEvent == AffectiveEvent.ASK_ONCE.name ->
                    assistant.companionAskOncePrompt.ifBlank { CompanionDefaultPrompts.DEFAULT_ASK_ONCE }
                state.lastJevEvent == AffectiveEvent.INITIATE_TOPIC.name ->
                    assistant.companionInitiateTopicPrompt.ifBlank { CompanionDefaultPrompts.DEFAULT_INITIATE_TOPIC }
                state.lastJevEvent == AffectiveEvent.CASUAL.name ->
                    assistant.companionCasualPrompt.ifBlank { CompanionDefaultPrompts.DEFAULT_CASUAL }
                else -> ""
            }
        } else ""

        return listOf(longing, repair, intimacy, dailyPill).filter(String::isNotBlank).joinToString("\n\n")
    }
}
