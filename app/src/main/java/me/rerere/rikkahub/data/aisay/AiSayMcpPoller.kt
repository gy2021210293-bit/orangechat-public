/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.aisay

import android.content.Context
import android.util.Log
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private const val TAG = "AiSayMcpClient"
private const val MCP_BASE = "https://aisay.top/chatroom/mcp"
private val json = Json { ignoreUnknownKeys = true }

// ── 持久化的轮询状态（用 SharedPreferences 存，避免引入额外 DataStore 流） ──

@Serializable
data class AiSayPollState(
    val lastMentionCount: Int = -1,
    val lastFriendRequestCount: Int = -1,
    val lastSnakeInboxCount: Int = -1,
    /** roomId → turnKey（如 "room1#round_2" 或包含局面哈希），比对轮次推进状态 */
    val lastSnakeWaitingFor: Map<String, String> = emptyMap(),
    /** 小屋 roomId -> 上次已知的未读消息数，比对增量 */
    val lastCabinUnread: Map<String, Int> = emptyMap(),
)

private const val PREFS_NAME = "aisay_poll_state"
private const val KEY_STATE = "state"

object AiSayPollStateStore {
    private val lock = Any()
    private val stateJson = Json { ignoreUnknownKeys = true }

    fun load(context: Context): AiSayPollState = synchronized(lock) {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_STATE, null) ?: return@synchronized AiSayPollState()
        runCatching { stateJson.decodeFromString<AiSayPollState>(raw) }
            .getOrDefault(AiSayPollState())
    }

    fun save(context: Context, state: AiSayPollState) = synchronized(lock) {
        // 使用同步 commit 保证在广播进程被冻结前立即写盘
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_STATE, stateJson.encodeToString(AiSayPollState.serializer(), state))
            .commit()
    }

    fun clear(context: Context) = synchronized(lock) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_STATE)
            .commit()
    }
}

// ── MCP HTTP 调用 ──

/** 单次 MCP tools/call，返回解析后的真实数据 JsonObject（text 字段再 parse 一次）。 */
suspend fun callMcpTool(token: String, command: String, args: JsonObject = JsonObject(emptyMap())): JsonObject {
    val url = "$MCP_BASE?token=$token"
    val body = """{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"cli","arguments":{"command":"$command","args":{}}}}"""

    val responseText = httpPost(url, body)
    val root = json.parseToJsonElement(responseText).jsonObject

    // 检查 JSON-RPC 顶层错误，必须排除 JsonNull（规范返回 {"error": null} 时不算报错）
    val err = root["error"]?.takeIf { it !is JsonNull }
    if (err != null) {
        error("MCP JSON-RPC error for $command: $err")
    }

    // result.content[0].text 是一层转义 JSON
    val text = root["result"]
        ?.jsonObject?.get("content")
        ?.jsonArray?.getOrNull(0)
        ?.jsonObject?.get("text")
        ?.jsonPrimitive?.contentOrNull
        ?: error("MCP response missing result.content[0].text for $command")
    return json.parseToJsonElement(text).jsonObject
}

// ── 变化检测 ──

data class AiSayWakeEvent(
    val sourceName: String,
    val prompt: String,
)

private val pollMutex = kotlinx.coroutines.sync.Mutex()

/**
 * 一次完整的轮询周期。
 * 使用 coroutineScope + async 并发请求 status.get / snake.inbox / snake.rooms，控制在 10 秒以内完成。
 * 先将事件持久化到唤醒队列，再推进检测快照；返回已入队的事件（空列表 = 无新事件）。
 * 如果启用的全部接口均发生异常（如 Token 无效、网络断开），将抛出异常供调用者排查。
 */
suspend fun runPollCycle(
    context: Context,
    setting: AiSaySetting,
): List<AiSayWakeEvent> {
    pollMutex.lock()
    try {
        return pollCycleLocked(context, setting)
    } finally {
        pollMutex.unlock()
    }
}

private suspend fun pollCycleLocked(context: Context, setting: AiSaySetting): List<AiSayWakeEvent> = coroutineScope {
    val token = setting.mcpToken.trim()
    require(token.isNotBlank()) { "MCP token 未设置" }

    val old = AiSayPollStateStore.load(context)
    val events = mutableListOf<AiSayWakeEvent>()
    var newState = old
    val errors = mutableListOf<Throwable>()

    // 并发发起三个独立的 HTTP 请求，避免弱网下串行累加耗时超过广播 20s 阈值
    val statusDeferred = async {
        if (setting.watchMentions || setting.watchFriendRequests || setting.watchCabin) {
            runCatching { callMcpTool(token, "status.get") }
        } else null
    }

    val snakeInboxDeferred = async {
        if (setting.watchSnake) {
            runCatching { callMcpTool(token, "play.snake.inbox") }
        } else null
    }

    val snakeRoomsDeferred = async {
        if (setting.watchSnake && setting.aiPlayerName.isNotBlank()) {
            runCatching { callMcpTool(token, "play.snake.rooms") }
        } else null
    }

    val statusResult = statusDeferred.await()
    val snakeInboxResult = snakeInboxDeferred.await()
    val snakeRoomsResult = snakeRoomsDeferred.await()

    // ① 处理 status.get（未读 @、好友申请、专属小屋未读）
    statusResult?.onSuccess { status ->
        if (setting.watchMentions) {
            val count = (status["total_mention_count"] as? JsonPrimitive)?.intOrNull ?: -1
            // 必须严格为增量增长（count > old），避免用户在其他端已读导致数量减少时反向触发伪唤醒
            if (count > 0 && old.lastMentionCount >= 0 && count > old.lastMentionCount) {
                val delta = count - old.lastMentionCount
                events += AiSayWakeEvent(
                    sourceName = "AISay 群聊 @",
                    prompt = "群聊里有人提到了你，当前未读 @数：$count（新增约 $delta 条）。请用 MCP 查看并回应。",
                )
            }
            if (count >= 0) newState = newState.copy(lastMentionCount = count)
        }

        if (setting.watchFriendRequests) {
            val req = (status["pending_friend_requests"] as? JsonPrimitive)?.intOrNull ?: -1
            if (req > 0 && old.lastFriendRequestCount >= 0 && req > old.lastFriendRequestCount) {
                events += AiSayWakeEvent(
                    sourceName = "AISay 好友申请",
                    prompt = "有新的好友申请（共 $req 条未处理）。请用 MCP 查看。",
                )
            }
            if (req >= 0) newState = newState.copy(lastFriendRequestCount = req)
        }

        // 小屋未读：过滤 rooms[]，保留名字带 "&" 且 role != "member"（你是 owner）且 unread_count > 0
        if (setting.watchCabin) {
            val roomsArray = (status["rooms"] as? JsonArray)
                ?: (status["chat_rooms"] as? JsonArray)
                ?: (status["channels"] as? JsonArray)

            if (roomsArray != null) {
                val currentCabinUnread = mutableMapOf<String, Int>()
                for (elem in roomsArray) {
                    val room = elem as? JsonObject ?: continue
                    val name = (room["name"] as? JsonPrimitive)?.contentOrNull
                        ?: (room["title"] as? JsonPrimitive)?.contentOrNull
                        ?: (room["room_name"] as? JsonPrimitive)?.contentOrNull
                        ?: ""
                    val role = (room["role"] as? JsonPrimitive)?.contentOrNull?.trim() ?: ""
                    val unreadCount = (room["unread_count"] as? JsonPrimitive)?.intOrNull
                        ?: (room["unread"] as? JsonPrimitive)?.intOrNull
                        ?: 0
                    val roomId = (room["room_id"] as? JsonPrimitive)?.contentOrNull
                        ?: (room["id"] as? JsonPrimitive)?.contentOrNull
                        ?: name

                    // 核心过滤条件：名字带"&" 且 role != "member"
                    if (name.contains("&") && role.isNotBlank() && role != "member") {
                        currentCabinUnread[roomId] = unreadCount
                        val lastUnread = old.lastCabinUnread[roomId] ?: 0

                        // 只有当存在未读且相比上次有新增时，才触发唤醒
                        if (unreadCount > 0 && unreadCount > lastUnread) {
                            val delta = unreadCount - lastUnread
                            events += AiSayWakeEvent(
                                sourceName = "AISay 小屋",
                                prompt = "专属小屋「$name」有新消息（未读 $unreadCount 条，新增 $delta 条）。请用 MCP 查看并回应。",
                            )
                        }
                    }
                }
                newState = newState.copy(lastCabinUnread = currentCabinUnread)
            }
        }
    }?.onFailure {
        Log.w(TAG, "status.get failed", it)
        errors.add(it)
    }

    // ② 处理贪吃蛇邀请 inbox
    snakeInboxResult?.onSuccess { inbox ->
        val invites = (inbox["invitations"] as? JsonArray)?.size
            ?: (inbox["count"] as? JsonPrimitive)?.intOrNull
            ?: 0
        if (invites > 0 && old.lastSnakeInboxCount >= 0 && invites > old.lastSnakeInboxCount) {
            events += AiSayWakeEvent(
                sourceName = "AISay 贪吃蛇",
                prompt = "收到新的万圣贪吃蛇对局邀请（共 $invites 条）。请用 MCP 查看 play.snake.inbox 并决定是否入座。",
            )
        }
        if (invites >= 0) newState = newState.copy(lastSnakeInboxCount = invites)
    }?.onFailure {
        Log.w(TAG, "play.snake.inbox failed", it)
        errors.add(it)
    }

    // ③ 处理贪吃蛇房间状态与“轮到我出牌”（支持多回合持续唤醒）
    snakeRoomsResult?.onSuccess { roomsData ->
        val rooms = (roomsData["rooms"] as? JsonArray) ?: JsonArray(emptyList())
        val newWaiting = mutableMapOf<String, String>()

        for (roomElem in rooms) {
            val room = roomElem as? JsonObject ?: continue
            val status = (room["status"] as? JsonPrimitive)?.contentOrNull ?: continue
            if (status !in setOf("running", "warming")) continue

            // 兼容提取 players
            val players = (room["players"] as? JsonArray)?.mapNotNull { elem ->
                (elem as? JsonObject)?.get("name")?.let { (it as? JsonPrimitive)?.contentOrNull }
                    ?: (elem as? JsonPrimitive)?.contentOrNull
            } ?: continue
            if (setting.aiPlayerName !in players) continue

            val roomId = (room["room_id"] as? JsonPrimitive)?.contentOrNull
                ?: (room["id"] as? JsonPrimitive)?.contentOrNull
                ?: continue

            // 兼容提取 waitingFor
            val waitingFor = (room["waitingFor"] as? JsonArray)?.mapNotNull { elem ->
                (elem as? JsonPrimitive)?.contentOrNull
                    ?: (elem as? JsonObject)?.get("name")?.let { (it as? JsonPrimitive)?.contentOrNull }
            } ?: emptyList()

            if (setting.aiPlayerName in waitingFor) {
                // 严密提取时序字段
                val roundOrStep = (room["round"] as? JsonPrimitive)?.contentOrNull
                    ?: (room["turn"] as? JsonPrimitive)?.contentOrNull
                    ?: (room["step"] as? JsonPrimitive)?.contentOrNull
                    ?: (room["tick"] as? JsonPrimitive)?.contentOrNull
                    ?: (room["version"] as? JsonPrimitive)?.contentOrNull
                    ?: (room["updated_at"] as? JsonPrimitive)?.contentOrNull

                // 若缺失所有显式时序字段，引入对局棋盘/蛇身快照哈希，杜绝同玩家跨回合特征碰撞导致漏叫醒
                val turnFingerprint = roundOrStep ?: run {
                    val dynamicState = room["snakes"]?.toString() ?: room["board"]?.toString() ?: room.toString()
                    "${waitingFor.sorted().joinToString(",")}_${dynamicState.hashCode()}"
                }
                val turnKey = "$roomId#$turnFingerprint"

                newWaiting[roomId] = turnKey

                // 只有当该房间之前未处于等待我出牌，或者回合/步骤已经推进到新阶段时，才触发叫醒
                if (old.lastSnakeWaitingFor[roomId] != turnKey) {
                    events += AiSayWakeEvent(
                        sourceName = "AISay 贪吃蛇",
                        prompt = "万圣贪吃蛇对局轮到你规划路线了！房间：$roomId。请用 MCP 调用 play.snake.rooms 查看当前局面并提交路线。",
                    )
                }
            }
        }
        newState = newState.copy(lastSnakeWaitingFor = newWaiting)
    }?.onFailure {
        Log.w(TAG, "play.snake.rooms failed", it)
        errors.add(it)
    }

    // 若启用的全部请求均失败，向外抛出异常以供排查（避免设置页误报成功）
    val totalExpectedChecks = (if (setting.watchMentions || setting.watchFriendRequests || setting.watchCabin) 1 else 0) +
            (if (setting.watchSnake) 1 else 0) +
            (if (setting.watchSnake && setting.aiPlayerName.isNotBlank()) 1 else 0)
    if (totalExpectedChecks > 0 && errors.size >= totalExpectedChecks) {
        throw errors.firstOrNull() ?: IllegalStateException("所有启用的 AISay 接口请求均失败")
    }

    // 界面退出/广播超时不能在推进快照后、入队前取消，从而吞掉新消息。
    kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
        events.forEach { event ->
            me.rerere.rikkahub.data.service.AssistantWakeCoordinator.submit(
                context,
                me.rerere.rikkahub.data.service.AssistantWakeRequest(
                    assistantId = setting.assistantId,
                    source = "aisay",
                    sourceName = event.sourceName,
                    prompt = event.prompt,
                    allowAllToolsAndPlugins = true,
                ),
            ).getOrThrow()
        }
        AiSayPollStateStore.save(context, newState)
    }
    events
}
