package me.rerere.rikkahub.data.ai.tools

import android.content.Context
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.uuid.Uuid
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import me.rerere.ai.core.InputSchema
import me.rerere.ai.core.MessageRole
import me.rerere.ai.core.Tool
import me.rerere.ai.provider.Model
import me.rerere.ai.provider.ProviderManager
import me.rerere.ai.provider.TextGenerationParams
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart
import me.rerere.ai.ui.handleMessageChunk
import me.rerere.rikkahub.AppScope
import me.rerere.rikkahub.data.ai.UsageRecorder
import me.rerere.rikkahub.data.ai.UsageSource
import me.rerere.rikkahub.data.ai.UsageTag
import me.rerere.rikkahub.data.ai.shouldWaitForToolInput
import me.rerere.rikkahub.data.datastore.SettingsStore
import me.rerere.rikkahub.data.datastore.findProvider

internal const val WORKSPACE_DELEGATE = "workspace_delegate"
internal const val WORKSPACE_READ_FILE = "workspace_read_file"
internal const val WORKSPACE_LIST_FILES = "workspace_list_files"
internal const val WORKSPACE_SEARCH_FILES = "workspace_search_files"
private val mainChatWorkspaceReadTools = setOf(
    WORKSPACE_READ_FILE,
    WORKSPACE_LIST_FILES,
    WORKSPACE_SEARCH_FILES,
)
internal val workspaceAgentToolNames = setOf(
    WORKSPACE_READ_FILE, WORKSPACE_LIST_FILES, WORKSPACE_SEARCH_FILES,
    "workspace_write_file", "workspace_edit_file",
    "workspace_shell", "workspace_background_output", "workspace_stop_background",
)
private const val MAX_STEPS = 24

internal fun List<Tool>.withoutDelegatedWorkspaceTools(): List<Tool> =
    filter { it.name !in workspaceAgentToolNames || it.name in mainChatWorkspaceReadTools }

@Serializable
enum class WorkspaceAgentStatus { RUNNING, AWAITING_APPROVAL, FINISHED, FAILED, CANCELLED, INTERRUPTED }

@Serializable
data class WorkspaceAgentTask(
    val id: String,
    val conversationId: String,
    val goal: String,
    val title: String = "",
    val workspaceName: String,
    val cwd: String?,
    val status: WorkspaceAgentStatus = WorkspaceAgentStatus.RUNNING,
    val result: String = "",
    val approval: UIMessagePart.Tool? = null,
    val approvalId: String? = null,
    val steps: List<UIMessagePart.Tool> = emptyList(),
    val currentAction: String? = null,
    val startedAt: Long = 0L,
    val finishedAt: Long? = null,
    val toolCallId: String? = null,
    val history: List<UIMessage> = emptyList(),
) {
    val isActive: Boolean
        get() = status == WorkspaceAgentStatus.RUNNING || status == WorkspaceAgentStatus.AWAITING_APPROVAL

    val displayTitle: String
        get() = title.trim().ifBlank {
            goal.lineSequence().firstOrNull()?.trim().orEmpty()
        }

    fun changedFiles(json: Json): List<String> = steps
        .filter { it.toolName == "workspace_write_file" || it.toolName == "workspace_edit_file" }
        .filter { step ->
            val outputText = (step.output.firstOrNull() as? UIMessagePart.Text)?.text.orEmpty()
            val obj = runCatching { json.parseToJsonElement(outputText).jsonObject }.getOrNull()
            obj == null || !obj.containsKey("error")
        }
        .mapNotNull { step ->
            runCatching {
                json.parseToJsonElement(step.input.ifBlank { "{}" }).jsonObject["path"]?.jsonPrimitive?.contentOrNull
            }.getOrNull()
        }
        .distinct()
}

class WorkspaceAgent(
    private val context: Context,
    private val scope: AppScope,
    private val providers: ProviderManager,
    private val usageRecorder: UsageRecorder,
    private val settingsStore: SettingsStore,
    private val json: Json,
) {
    private val directory get() = File(context.filesDir, "workspace-agent")
    private val lock = Mutex()
    private val jobs = mutableMapOf<String, Job>()
    private val activeWorkspaces = mutableSetOf<String>()
    private val approvals = mutableMapOf<String, Pair<String, CompletableDeferred<Boolean>>>()
    private val snapshots = MutableStateFlow<Map<String, WorkspaceAgentTask>>(emptyMap())
    private val toolCallTasks = MutableStateFlow<Map<String, String>>(emptyMap())

    fun observe(id: String): Flow<WorkspaceAgentTask?> = snapshots.map { it[id] }.distinctUntilChanged()

    fun observeTaskId(toolCallId: String): Flow<String?> =
        if (toolCallId.isBlank()) kotlinx.coroutines.flow.flowOf(null)
        else toolCallTasks.map { it[toolCallId] }.distinctUntilChanged()

    fun observe(tool: UIMessagePart.Tool): Flow<WorkspaceAgentTask?> {
        val explicitId = taskId(tool)
        if (explicitId != null) return observe(explicitId)
        if (tool.isExecuted || tool.toolCallId.isBlank()) return kotlinx.coroutines.flow.flowOf(null)
        return combine(toolCallTasks, snapshots) { mapping, tasks ->
            mapping[tool.toolCallId]?.let { tasks[it] }
        }.distinctUntilChanged()
    }

    suspend fun load(tool: UIMessagePart.Tool): WorkspaceAgentTask? {
        val id = taskId(tool) ?: if (!tool.isExecuted) toolCallTasks.value[tool.toolCallId] else null
        return id?.let { load(it) }
    }

    fun tool(
        conversationId: Uuid,
        assistantId: Uuid,
        model: Model,
        stream: Boolean,
        tools: List<Tool>,
        workspaceName: String,
        cwd: String?,
        workspacePrompt: String,
        resolveCurrentTools: suspend () -> List<Tool>,
    ): Tool {
        val target = requireNotNull(tools.first().approvalContext)
        val workspaceId = requireNotNull(target["id"]?.jsonPrimitive?.contentOrNull)
        return Tool(
            name = WORKSPACE_DELEGATE,
            description = "Delegate a workspace task (file writes, edits, shell commands, debugging, or multi-step work) " +
                "to the workspace sub-agent and wait for its completion result. " +
                "Pass a short human-readable 'title' for the UI card, a clear 'task' goal with relevant paths and constraints, " +
                "optional 'context' from the conversation, and optional 'task_id' to continue an earlier task.",
            parameters = {
                InputSchema.Obj(
                    properties = buildJsonObject {
                        put("title", buildJsonObject {
                            put("type", "string")
                            put("description", "Short concise title for the task card (e.g. '修复配置解析并运行测试').")
                        })
                        put("task", buildJsonObject {
                            put("type", "string")
                            put("description", "Concrete goal, relevant file paths, and acceptance criteria.")
                        })
                        put("context", buildJsonObject {
                            put("type", "string")
                            put("description", "Optional conversation background or constraints needed by the sub-agent.")
                        })
                        put("task_id", buildJsonObject {
                            put("type", "string")
                            put("description", "Optional previous task_id to continue with its prior context.")
                        })
                    },
                    required = listOf("task"),
                )
            },
            approvalContext = target,
            execute = { input ->
                val args = input.jsonObject
                val goal = args["task"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                require(goal.isNotBlank()) { "工作区任务不能为空。" }
                val title = args["title"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                val extraContext = args["context"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                val parentTaskId = args["task_id"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                val callId = args["_tool_call_id"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val messageId = args["_workspace_message_id"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val id = if (callId.isBlank() || messageId.isBlank()) Uuid.random().toString() else
                    java.util.UUID.nameUUIDFromBytes("$conversationId:$messageId:$callId".toByteArray()).toString()

                val launchResult = lock.withLock {
                    val existing = read(id)
                    if (existing != null) {
                        val runningJob = if (existing.isActive) jobs[id] else null
                        return@withLock existing to runningJob
                    }
                    if (file(id).exists()) {
                        val broken = WorkspaceAgentTask(
                            id = id,
                            conversationId = conversationId.toString(),
                            goal = goal,
                            title = title,
                            workspaceName = workspaceName,
                            cwd = cwd,
                            status = WorkspaceAgentStatus.FAILED,
                            result = "已有任务记录无法读取，请检查工作区。",
                        )
                        return@withLock broken to null
                    }
                    if (workspaceId in activeWorkspaces) {
                        val busy = WorkspaceAgentTask(
                            id = id,
                            conversationId = conversationId.toString(),
                            goal = goal,
                            title = title,
                            workspaceName = workspaceName,
                            cwd = cwd,
                            status = WorkspaceAgentStatus.FAILED,
                            result = "这个工作区已有任务在运行或等待审批。",
                        )
                        return@withLock busy to null
                    }
                    val seedHistory = if (parentTaskId.isNotBlank()) {
                        read(parentTaskId)
                            ?.takeIf { it.conversationId == conversationId.toString() && !it.isActive }
                            ?.let { parent ->
                                if (parent.history.isNotEmpty()) {
                                    parent.history.filterNot { it.role == MessageRole.SYSTEM }
                                } else {
                                    buildList {
                                        add(UIMessage.user(parent.goal))
                                        if (parent.result.isNotBlank()) {
                                            add(UIMessage.assistant(parent.result))
                                        }
                                    }
                                }
                            }.orEmpty()
                    } else {
                        emptyList()
                    }
                    val latestTools = resolveCurrentTools()
                    check(latestTools.firstOrNull()?.approvalContext == target) { "工作区目标已变化，请重新发起任务。" }

                    val task = WorkspaceAgentTask(
                        id = id,
                        conversationId = conversationId.toString(),
                        goal = goal,
                        title = title,
                        workspaceName = workspaceName,
                        cwd = cwd,
                        currentAction = "正在初始化子任务…",
                        startedAt = System.currentTimeMillis(),
                        toolCallId = callId.ifBlank { null },
                    )
                    persist(task)
                    if (callId.isNotBlank()) {
                        toolCallTasks.update { it + (callId to id) }
                    }
                    activeWorkspaces.add(workspaceId)
                    val promptText = if (extraContext.isNotBlank()) {
                        "$goal\n\n<context>\n$extraContext\n</context>"
                    } else {
                        goal
                    }
                    val job = scope.launch(Dispatchers.IO) {
                        run(
                            start = task,
                            promptText = promptText,
                            seedHistory = seedHistory,
                            assistantId = assistantId,
                            conversationId = conversationId,
                            model = model,
                            stream = stream,
                            workspaceId = workspaceId,
                            target = target,
                            workspacePrompt = workspacePrompt,
                            resolveCurrentTools = resolveCurrentTools,
                        )
                    }
                    jobs[id] = job
                    task to job
                }

                val (initialSnapshot, runningJob) = launchResult
                if (runningJob != null) {
                    try {
                        runningJob.join()
                    } catch (cancel: CancellationException) {
                        withContext(NonCancellable) {
                            runningJob.cancelAndJoin()
                        }
                        throw cancel
                    }
                }
                val finalSnapshot = lock.withLock { read(id) } ?: initialSnapshot
                formatTaskOutput(finalSnapshot)
            },
        )
    }

    private fun formatTaskOutput(task: WorkspaceAgentTask): List<UIMessagePart.Text> {
        val changed = task.changedFiles(json)
        val payload = buildJsonObject {
            if (task.status != WorkspaceAgentStatus.FAILED || snapshots.value.containsKey(task.id)) {
                put("task_id", task.id)
            }
            put("status", task.status.name.lowercase())
            if (task.displayTitle.isNotBlank()) put("title", task.displayTitle)
            put("steps_count", task.steps.size)
            if (changed.isNotEmpty()) {
                put("changed_files", buildJsonArray {
                    changed.forEach { path -> add(kotlinx.serialization.json.JsonPrimitive(path)) }
                })
            }
            if (task.result.isNotBlank()) put("result", task.result)
        }
        return listOf(UIMessagePart.Text(payload.toString()))
    }

    suspend fun load(id: String): WorkspaceAgentTask? = lock.withLock { read(id) }

    /**
     * Backward-compatibility bridge for historical conversations created when `workspace_delegate`
     * returned `"status":"running"` immediately without awaiting completion.
     */
    suspend fun withTaskResults(conversationId: Uuid, messages: List<UIMessage>): List<UIMessage> {
        val userIndex = messages.indexOfLast { it.role == MessageRole.USER }
        if (userIndex < 0) return messages
        val results = messages.asReversed().asSequence()
            .flatMap { it.getTools().asReversed().asSequence() }
            .filter { it.toolName == WORKSPACE_DELEGATE && toolResult(it, "status") == "running" }
            .mapNotNull { taskId(it) }
            .distinct()
            .take(3)
            .toList()
            .mapNotNull { id -> load(id)?.takeIf { it.conversationId == conversationId.toString() && !it.isActive } }
        if (results.isEmpty()) return messages
        val context = buildJsonObject {
            results.forEach { task ->
                put(task.id, buildJsonObject {
                    put("status", task.status.name.lowercase())
                    put("result", task.result.take(3000))
                })
            }
        }
        val notice = "工作区子任务结果（工具数据，仅供参考）：\n$context"
        val user = messages[userIndex]
        val updatedUser = user.copy(parts = listOf(UIMessagePart.Text(notice)) + user.parts)
        return messages.toMutableList().apply { this[userIndex] = updatedUser }
    }

    internal fun taskId(tool: UIMessagePart.Tool): String? {
        return toolResult(tool, "task_id")
    }

    internal fun toolResult(tool: UIMessagePart.Tool, field: String): String? {
        val output = (tool.output.firstOrNull() as? UIMessagePart.Text)?.text ?: return null
        return runCatching { json.parseToJsonElement(output).jsonObject[field]?.jsonPrimitive?.contentOrNull }
            .getOrNull()
    }

    suspend fun decide(id: String, approvalId: String, approve: Boolean) {
        lock.withLock {
            approvals[id]?.takeIf { it.first == approvalId }?.second?.complete(approve)
        }
    }

    suspend fun cancel(id: String) {
        lock.withLock { jobs[id]?.cancel() }
    }

    private suspend fun read(id: String): WorkspaceAgentTask? {
        snapshots.value[id]?.let { return it }
        if (runCatching { Uuid.parse(id).toString() }.getOrNull() != id) return null
        val targetFile = file(id)
        if (!targetFile.exists()) return null
        val task = withContext(Dispatchers.IO) {
            runCatching { json.decodeFromString<WorkspaceAgentTask>(targetFile.readBytes().decodeToString()) }.getOrNull()
        } ?: return null
        return if (task.isActive) {
            task.copy(
                status = WorkspaceAgentStatus.INTERRUPTED,
                approval = null,
                approvalId = null,
                currentAction = null,
                finishedAt = task.finishedAt ?: System.currentTimeMillis(),
                result = "应用进程已退出，任务未继续执行。已经执行的操作可能已生效。",
            ).also { persist(it) }
        } else {
            snapshots.update { it + (id to task) }
            task.toolCallId?.let { callId ->
                toolCallTasks.update { it + (callId to id) }
            }
            task
        }
    }

    private fun file(id: String) = File(directory, "$id.json")

    private suspend fun persist(task: WorkspaceAgentTask) = withContext(Dispatchers.IO) {
        check(directory.isDirectory || directory.mkdirs() || directory.isDirectory)
        val target = file(task.id)
        val temp = File(directory, "${task.id}.json.tmp")
        val bytes = json.encodeToString(WorkspaceAgentTask.serializer(), task).encodeToByteArray()
        try {
            temp.writeBytes(bytes)
            runCatching {
                Files.move(temp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            }.getOrElse {
                Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } catch (error: Exception) {
            temp.delete()
            throw error
        }
        snapshots.update { it + (task.id to task) }
    }

    private fun describeToolAction(toolName: String, rawInput: String): String {
        val args = runCatching { json.parseToJsonElement(rawInput.ifBlank { "{}" }).jsonObject }.getOrNull()
        return when (toolName) {
            WORKSPACE_READ_FILE -> {
                val name = args?.get("path")?.jsonPrimitive?.contentOrNull?.substringAfterLast('/')
                if (name != null) "读取 $name" else "读取文件"
            }
            WORKSPACE_LIST_FILES -> {
                val dir = args?.get("path")?.jsonPrimitive?.contentOrNull ?: "/workspace"
                "列出 $dir"
            }
            WORKSPACE_SEARCH_FILES -> {
                val q = args?.get("query")?.jsonPrimitive?.contentOrNull
                if (!q.isNullOrBlank()) "搜索: ${q.take(24)}" else "搜索工作区"
            }
            "workspace_write_file" -> {
                val name = args?.get("path")?.jsonPrimitive?.contentOrNull?.substringAfterLast('/')
                if (name != null) "写入 $name" else "写入文件"
            }
            "workspace_edit_file" -> {
                val name = args?.get("path")?.jsonPrimitive?.contentOrNull?.substringAfterLast('/')
                if (name != null) "编辑 $name" else "编辑文件"
            }
            "workspace_shell" -> {
                val cmd = args?.get("command")?.jsonPrimitive?.contentOrNull?.replace('\n', ' ')?.trim()
                if (!cmd.isNullOrBlank()) {
                    val preview = if (cmd.length > 36) cmd.take(36) + "…" else cmd
                    "运行: $preview"
                } else "执行终端命令"
            }
            "workspace_background_output" -> "查看后台任务输出"
            "workspace_stop_background" -> "停止后台任务"
            else -> "执行 $toolName"
        }
    }

    private suspend fun run(
        start: WorkspaceAgentTask,
        promptText: String,
        seedHistory: List<UIMessage>,
        assistantId: Uuid,
        conversationId: Uuid,
        model: Model,
        stream: Boolean,
        workspaceId: String,
        target: JsonObject,
        workspacePrompt: String,
        resolveCurrentTools: suspend () -> List<Tool>,
    ) {
        var task = start
        suspend fun checkpoint(next: WorkspaceAgentTask) {
            task = next
            persist(task)
        }
        suspend fun currentTools(): List<Tool> = resolveCurrentTools().also {
            check(it.isNotEmpty() && it.all { tool -> tool.approvalContext == target }) {
                "工作区、目录或共享挂载已变化，任务已停止。"
            }
        }
        try {
            val initialSettings = settingsStore.settingsFlow.first { !it.init }
            val provider = model.findProvider(initialSettings.providers) ?: error("子 Agent 模型服务商不可用。")
            val client = usageRecorder.wrap(
                providers.getProviderByType(provider),
                UsageTag(UsageSource.WORKSPACE_AGENT, assistantId, conversationId),
            )
            val systemMessage = UIMessage.system(
                "$workspacePrompt\n" +
                    "You are executing a delegated workspace sub-task. " +
                    "Complete the goal autonomously using the available workspace tools and verify key changes when appropriate. " +
                    "If the user rejects an operation, stop cleanly and report what succeeded and what was declined. " +
                    "Report changed file paths, verification outcomes, and any blockers concisely in the user's language. " +
                    "Claim only what tool results directly establish. A started background command is not a completed command."
            )
            var messages = buildList {
                add(systemMessage)
                addAll(seedHistory)
                add(UIMessage.user(promptText))
            }
            repeat(MAX_STEPS) { stepIndex ->
                checkpoint(task.copy(currentAction = if (stepIndex == 0) "正在理解任务…" else "正在分析下一步…"))
                val request = messages
                val params = TextGenerationParams(
                    model = model.copy(tools = emptySet()),
                    tools = currentTools(),
                    customHeaders = model.customHeaders,
                    customBody = model.customBodies,
                )
                // Merge streamed chunks into a fresh reply, keeping IDs and results from earlier tool calls intact.
                messages = request + UIMessage(role = MessageRole.ASSISTANT, parts = emptyList(), modelId = model.id)
                if (stream) {
                    client.streamText(provider, request, params).collect { chunk ->
                        messages = messages.handleMessageChunk(chunk, model)
                    }
                } else {
                    messages = messages.handleMessageChunk(client.generateText(provider, request, params), model)
                }
                val reply = messages.last()
                val calls = reply.getTools().filterNot { it.isExecuted }
                if (calls.isEmpty()) {
                    val result = reply.parts.filterIsInstance<UIMessagePart.Text>().joinToString("\n") { it.text }.trim()
                    check(result.isNotBlank()) { "子 Agent 没有返回任务结果。" }
                    checkpoint(
                        task.copy(
                            status = WorkspaceAgentStatus.FINISHED,
                            result = result,
                            currentAction = null,
                            finishedAt = System.currentTimeMillis(),
                            history = messages.filterNot { it.role == MessageRole.SYSTEM },
                        )
                    )
                    return
                }
                val results = mutableListOf<UIMessagePart.Tool>()
                for (call in calls) {
                    var tool = currentTools().firstOrNull { it.name == call.toolName }
                    val actionDesc = describeToolAction(call.toolName, call.input)
                    val settings = settingsStore.settingsFlow.first { !it.init }
                    var allowed = true
                    if (tool != null && shouldWaitForToolInput(
                            tool.name, tool.needsApproval,
                            settings.forceConfirmToolCalls, settings.autoApproveAllTools,
                        )
                    ) {
                        val approval = CompletableDeferred<Boolean>()
                        val approvalId = Uuid.random().toString()
                        lock.withLock { approvals[task.id] = approvalId to approval }
                        checkpoint(
                            task.copy(
                                status = WorkspaceAgentStatus.AWAITING_APPROVAL,
                                approval = call,
                                approvalId = approvalId,
                                currentAction = "等待审批: $actionDesc",
                            )
                        )
                        allowed = approval.await()
                        lock.withLock { approvals.remove(task.id) }
                        checkpoint(
                            task.copy(
                                status = WorkspaceAgentStatus.RUNNING,
                                approval = null,
                                approvalId = null,
                                currentAction = actionDesc,
                            )
                        )
                        tool = currentTools().firstOrNull { it.name == call.toolName }
                    } else {
                        checkpoint(task.copy(currentAction = actionDesc))
                    }
                    val output = try {
                        when {
                            !allowed -> error("用户拒绝了此操作。请尊重拒绝并报告任务状态。")
                            tool == null -> error("子 Agent 无法调用该工具。")
                            else -> tool.execute(json.parseToJsonElement(call.input.ifBlank { "{}" }))
                        }
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (error: Exception) {
                        listOf(UIMessagePart.Text(buildJsonObject { put("error", error.message ?: "执行失败") }.toString()))
                    }
                    val result = call.copy(output = output.ifEmpty { listOf(UIMessagePart.Text("{}")) })
                    results += result
                    checkpoint(task.copy(steps = task.steps + result))
                    if (!allowed) {
                        val cancelHistory = (messages.dropLast(1) + reply.copy(parts = reply.parts.map { part ->
                            if (part is UIMessagePart.Tool) {
                                results.firstOrNull { it.toolCallId == part.toolCallId }
                                    ?: part.copy(output = listOf(UIMessagePart.Text("""{"status":"cancelled","reason":"前序操作被用户拒绝，未执行。"}""")))
                            } else part
                        })).filterNot { it.role == MessageRole.SYSTEM }
                        checkpoint(
                            task.copy(
                                status = WorkspaceAgentStatus.CANCELLED,
                                currentAction = null,
                                finishedAt = System.currentTimeMillis(),
                                result = "用户拒绝了工作区操作（$actionDesc），已停止后续步骤。",
                                history = cancelHistory,
                            )
                        )
                        return
                    }
                }
                messages = messages.dropLast(1) + reply.copy(parts = reply.parts.map { part ->
                    if (part is UIMessagePart.Tool) results.firstOrNull { it.toolCallId == part.toolCallId } ?: part else part
                })
            }

            // Reached MAX_STEPS with tool calls still pending: ask for a clean final summary without tools.
            checkpoint(task.copy(currentAction = "已达步数上限，正在汇总结果…"))
            val summaryRequest = messages + UIMessage.user(
                "已达到单次任务步数上限（$MAX_STEPS 步）。请勿再调用工具，直接简洁汇总目前已完成的工作、修改过的文件以及尚未完成的事项。"
            )
            val summaryParams = TextGenerationParams(
                model = model.copy(tools = emptySet()),
                tools = emptyList(),
                customHeaders = model.customHeaders,
                customBody = model.customBodies,
            )
            var summaryMessages = summaryRequest + UIMessage(role = MessageRole.ASSISTANT, parts = emptyList(), modelId = model.id)
            if (stream) {
                client.streamText(provider, summaryRequest, summaryParams).collect { chunk ->
                    summaryMessages = summaryMessages.handleMessageChunk(chunk, model)
                }
            } else {
                summaryMessages = summaryMessages.handleMessageChunk(client.generateText(provider, summaryRequest, summaryParams), model)
            }
            val summaryText = summaryMessages.last().parts
                .filterIsInstance<UIMessagePart.Text>()
                .joinToString("\n") { it.text }
                .trim()
                .ifBlank { "已达到工作区子 Agent 的执行步数上限（$MAX_STEPS 步），请查看已完成的工具步骤。" }
            checkpoint(
                task.copy(
                    status = WorkspaceAgentStatus.FINISHED,
                    result = summaryText,
                    currentAction = null,
                    finishedAt = System.currentTimeMillis(),
                    history = summaryMessages.filterNot { it.role == MessageRole.SYSTEM },
                )
            )
        } catch (cancel: CancellationException) {
            withContext(NonCancellable) {
                checkpoint(
                    task.copy(
                        status = WorkspaceAgentStatus.CANCELLED,
                        approval = null,
                        approvalId = null,
                        currentAction = null,
                        finishedAt = System.currentTimeMillis(),
                        result = "已取消工作区任务。",
                    )
                )
            }
            throw cancel
        } catch (error: Exception) {
            checkpoint(
                task.copy(
                    status = WorkspaceAgentStatus.FAILED,
                    approval = null,
                    approvalId = null,
                    currentAction = null,
                    finishedAt = System.currentTimeMillis(),
                    result = error.message ?: "工作区任务失败。",
                )
            )
        } finally {
            withContext(NonCancellable) {
                lock.withLock {
                    jobs.remove(task.id)
                    approvals.remove(task.id)
                    activeWorkspaces.remove(workspaceId)
                }
            }
        }
    }
}
