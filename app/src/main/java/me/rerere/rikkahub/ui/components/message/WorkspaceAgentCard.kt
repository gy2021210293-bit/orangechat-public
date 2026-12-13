package me.rerere.rikkahub.ui.components.message

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import me.rerere.ai.ui.ToolApprovalState
import me.rerere.ai.ui.UIMessagePart
import me.rerere.common.http.jsonObjectOrNull
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.ArrowDown01
import me.rerere.hugeicons.stroke.ArrowUp01
import me.rerere.hugeicons.stroke.ComputerTerminal01
import me.rerere.hugeicons.stroke.File02
import me.rerere.hugeicons.stroke.FileAdd
import me.rerere.hugeicons.stroke.FileEdit
import me.rerere.hugeicons.stroke.FileView
import me.rerere.hugeicons.stroke.Folder01
import me.rerere.hugeicons.stroke.Search01
import me.rerere.hugeicons.stroke.Tools
import me.rerere.rikkahub.data.ai.tools.WorkspaceAgent
import me.rerere.rikkahub.data.ai.tools.WorkspaceAgentStatus
import me.rerere.rikkahub.data.ai.tools.WorkspaceAgentTask
import me.rerere.rikkahub.ui.components.richtext.DiffAddedColor
import me.rerere.rikkahub.ui.components.richtext.DiffRemovedColor
import me.rerere.rikkahub.ui.components.richtext.DiffView
import me.rerere.rikkahub.ui.components.richtext.HighlightCodeBlock
import me.rerere.rikkahub.ui.components.richtext.MarkdownBlock
import me.rerere.rikkahub.ui.components.richtext.parseDiffStats
import me.rerere.rikkahub.ui.components.ui.ChainOfThoughtScope
import me.rerere.rikkahub.ui.components.ui.DotLoading
import me.rerere.rikkahub.ui.modifier.shimmer
import me.rerere.rikkahub.utils.JsonInstant
import me.rerere.rikkahub.utils.JsonInstantPretty
import me.rerere.rikkahub.utils.jsonPrimitiveOrNull
import org.koin.compose.koinInject
import me.rerere.rikkahub.ui.theme.ChatFrostedBottomSheet
import me.rerere.rikkahub.ui.theme.ChatFrostedCardSurface
import me.rerere.rikkahub.ui.theme.ChatToolCardSurface

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun ChainOfThoughtScope.WorkspaceDelegateToolStep(
    tool: UIMessagePart.Tool,
    loading: Boolean,
    onToolApproval: ((toolCallId: String, approved: Boolean, reason: String) -> Unit)? = null,
) {
    val agent: WorkspaceAgent = koinInject()
    val scope = rememberCoroutineScope()
    val explicitTaskId = remember(tool.output) { agent.taskId(tool) }
    val mappedTaskId by remember(agent, tool.toolCallId) {
        agent.observeTaskId(tool.toolCallId)
    }.collectAsState(initial = null)
    val effectiveTaskId = explicitTaskId ?: if (!tool.isExecuted) mappedTaskId else null
    val task by remember(agent, effectiveTaskId) {
        if (effectiveTaskId != null) agent.observe(effectiveTaskId) else flowOf(null)
    }.collectAsState(initial = null)
    var loaded by remember(tool.toolCallId) { mutableStateOf(false) }
    LaunchedEffect(effectiveTaskId, tool.isExecuted) {
        if (effectiveTaskId != null) {
            agent.load(effectiveTaskId)
            loaded = true
        } else if (tool.isExecuted) {
            loaded = true
        }
    }

    val arguments = remember(tool.input) { tool.inputAsJson() }
    val outputJson = remember(tool.output, tool.isExecuted) {
        if (!tool.isExecuted) null
        else runCatching {
            JsonInstant.parseToJsonElement(
                tool.output.filterIsInstance<UIMessagePart.Text>().joinToString("\n") { it.text }
            ).jsonObjectOrNull
        }.getOrNull()
    }

    val isOuterPending = tool.approvalState is ToolApprovalState.Pending
    val isDenied = tool.approvalState is ToolApprovalState.Denied
    val isRunning = when {
        isOuterPending -> false
        task != null -> task?.status == WorkspaceAgentStatus.RUNNING
        !tool.isExecuted && !isDenied && loading -> true
        else -> false
    }
    val isAwaitingInnerApproval = task?.status == WorkspaceAgentStatus.AWAITING_APPROVAL
    val isAwaitingApproval = isOuterPending || isAwaitingInnerApproval
    val isActive = isRunning || isAwaitingApproval

    val goalText = remember(task?.goal, arguments) {
        task?.goal?.takeIf { it.isNotBlank() }
            ?: arguments.jsonObjectOrNull?.get("task")?.jsonPrimitiveOrNull?.contentOrNull.orEmpty()
    }

    val outputStatus = outputJson?.get("status")?.jsonPrimitiveOrNull?.contentOrNull
    val isErrorStatus = when {
        isDenied -> true
        task != null -> task?.status in setOf(
            WorkspaceAgentStatus.FAILED,
            WorkspaceAgentStatus.CANCELLED,
            WorkspaceAgentStatus.INTERRUPTED,
        )
        else -> outputStatus in setOf("failed", "cancelled", "interrupted") || outputJson?.containsKey("error") == true
    }

    val statusText = when {
        isOuterPending -> "待批准"
        isDenied -> "已拒绝"
        task != null -> {
            val currentTask = task!!
            when (currentTask.status) {
                WorkspaceAgentStatus.RUNNING ->
                    if (currentTask.steps.isNotEmpty()) "${currentTask.steps.size} 步" else "进行中"
                WorkspaceAgentStatus.AWAITING_APPROVAL -> "待审批"
                WorkspaceAgentStatus.FINISHED -> {
                    val count = currentTask.steps.size
                    if (count > 0) "已完成 · $count 步" else "已完成"
                }
                WorkspaceAgentStatus.FAILED -> "失败"
                WorkspaceAgentStatus.CANCELLED -> "已取消"
                WorkspaceAgentStatus.INTERRUPTED -> "已中断"
            }
        }
        !tool.isExecuted && loading -> "准备中"
        tool.isExecuted -> when (outputStatus) {
            "finished" -> {
                val count = outputJson["steps_count"]?.jsonPrimitiveOrNull?.contentOrNull?.toIntOrNull()
                if (count != null && count > 0) "已完成 · $count 步" else "已完成"
            }
            "failed" -> "失败"
            "cancelled" -> "已取消"
            "interrupted" -> "已中断"
            else -> if (outputJson?.containsKey("error") == true) "失败" else if (loaded) "已记录" else "读取中"
        }
        else -> "未完成"
    }

    val resultText = remember(task?.result, outputJson, tool.approvalState) {
        when {
            isDenied -> {
                val reason = (tool.approvalState as ToolApprovalState.Denied).reason
                if (reason.isNotBlank()) "操作已被拒绝：$reason" else "操作已被拒绝。"
            }
            !task?.result.isNullOrBlank() -> task?.result.orEmpty()
            else -> outputJson?.get("result")?.jsonPrimitiveOrNull?.contentOrNull
                ?: outputJson?.get("error")?.jsonPrimitiveOrNull?.contentOrNull
                ?: ""
        }
    }

    val changedFiles = remember(task?.steps) {
        task?.changedFiles(JsonInstant).orEmpty()
    }

    val stateKey = tool.toolCallId.ifBlank { effectiveTaskId ?: "" }
    var expanded by remember(stateKey) { mutableStateOf(false) }
    var showSheet by remember(stateKey) { mutableStateOf(false) }
    val hasExpandableBody = isActive || task != null || resultText.isNotBlank() || isDenied

    ControlledChainOfThoughtStep(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        contentVisible = if (hasExpandableBody) (expanded || isActive) else false,
        icon = {
            if (isRunning) {
                DotLoading(size = 10.dp)
            } else {
                Icon(
                    imageVector = HugeIcons.Tools,
                    contentDescription = null,
                    modifier = Modifier.size(12.dp),
                    tint = MaterialTheme.colorScheme.secondary,
                )
            }
        },
        label = {
            Text(
                text = tool.toolName,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.shimmer(isLoading = isRunning),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        extra = {
            if (isAwaitingApproval) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(50),
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            } else {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        isErrorStatus -> MaterialTheme.colorScheme.error
                        isRunning -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.85f)
                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    },
                )
            }
        },
        content = if (hasExpandableBody) {
            {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val currentTask = task
                    val approvalId = currentTask?.approvalId
                    val approval = currentTask?.approval

                    if (isOuterPending && onToolApproval != null) {
                        ChatToolCardSurface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "是否允许委派工作区子 Agent 执行此任务？",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (goalText.isNotBlank()) {
                                    Text(
                                        text = goalText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 4,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    TextButton(
                                        onClick = { onToolApproval(tool.toolCallId, false, "") },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    ) {
                                        Text("拒绝", style = MaterialTheme.typography.labelMedium)
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    FilledTonalButton(
                                        onClick = { onToolApproval(tool.toolCallId, true, "") },
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                                    ) {
                                        Text("批准执行", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    } else if (isAwaitingInnerApproval && currentTask != null && approvalId != null && approval != null) {
                        WorkspaceInlineApprovalCard(
                            approval = approval,
                            onDeny = { scope.launch { agent.decide(currentTask.id, approvalId, false) } },
                            onApprove = { scope.launch { agent.decide(currentTask.id, approvalId, true) } },
                            onInspect = { showSheet = true },
                        )
                    } else if (isActive) {
                        ChatToolCardSurface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = currentTask?.currentAction ?: "正在执行工作区任务…",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).shimmer(isLoading = true),
                                    )
                                    if (currentTask != null) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                            TextButton(
                                                onClick = { showSheet = true },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                            ) {
                                                Text("详情", style = MaterialTheme.typography.labelSmall)
                                            }
                                            TextButton(
                                                onClick = { scope.launch { agent.cancel(currentTask.id) } },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                            ) {
                                                Text(
                                                    "停止",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.error,
                                                )
                                            }
                                        }
                                    }
                                }
                                currentTask?.steps?.takeLast(2)?.forEach { step ->
                                    Text(
                                        text = "· ${stepHeadline(step)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    if (!isActive && expanded) {
                        if (currentTask != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                val metaParts = buildList {
                                    add(currentTask.workspaceName)
                                    currentTask.cwd?.takeIf { it.isNotBlank() }?.let { add(it) }
                                    formatTaskDuration(currentTask)?.let { add(it) }
                                }
                                Text(
                                    text = metaParts.joinToString(" · "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = { showSheet = true },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = "步骤详情 (${currentTask.steps.size})",
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }
                        }

                        if (changedFiles.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                changedFiles.forEach { path ->
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(
                                                imageVector = HugeIcons.File02,
                                                contentDescription = null,
                                                modifier = Modifier.size(12.dp),
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            )
                                            Text(
                                                text = path.substringAfterLast('/'),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.widthIn(max = 160.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (resultText.isNotBlank()) {
                            ChatToolCardSurface(
                                shape = MaterialTheme.shapes.small,
                                useCrystalGlass = !isErrorStatus,
                                color = if (isErrorStatus) {
                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                SelectionContainer {
                                    MarkdownBlock(
                                        content = resultText,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = if (isErrorStatus) {
                                                MaterialTheme.colorScheme.error
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            lineHeight = 18.sp,
                                        ),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            null
        },
    )

    val current = task
    if (showSheet && current != null) {
        WorkspaceAgentDetailSheet(
            task = current,
            statusText = statusText,
            isErrorStatus = isErrorStatus,
            onDismiss = { showSheet = false },
            onCancel = { scope.launch { agent.cancel(current.id) } },
            onDecide = { approvalId, approve ->
                scope.launch { agent.decide(current.id, approvalId, approve) }
            },
        )
    }
}

@Composable
private fun WorkspaceInlineApprovalCard(
    approval: UIMessagePart.Tool,
    onDeny: () -> Unit,
    onApprove: () -> Unit,
    onInspect: (() -> Unit)? = null,
) {
    ChatFrostedCardSurface(
        useFullCrystalSurface = true,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stepHeadline(approval),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (onInspect != null) {
                    TextButton(
                        onClick = onInspect,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    ) {
                        Text("上下文", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            WorkspaceStepInputPreview(step = approval)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onDeny,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text("拒绝", style = MaterialTheme.typography.labelMedium)
                }
                Spacer(modifier = Modifier.width(6.dp))
                FilledTonalButton(
                    onClick = onApprove,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                ) {
                    Text("批准执行", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WorkspaceAgentDetailSheet(
    task: WorkspaceAgentTask,
    statusText: String,
    isErrorStatus: Boolean,
    onDismiss: () -> Unit,
    onCancel: () -> Unit,
    onDecide: (approvalId: String, approve: Boolean) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ChatFrostedBottomSheet(
        useFullCrystalSurface = true,
        sheetState = sheetState,
        onDismissRequest = onDismiss,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.82f)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = task.displayTitle.ifBlank { "工作区子任务" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = when {
                                isErrorStatus -> MaterialTheme.colorScheme.errorContainer
                                task.status == WorkspaceAgentStatus.AWAITING_APPROVAL -> MaterialTheme.colorScheme.primaryContainer
                                else -> MaterialTheme.colorScheme.secondaryContainer
                            },
                        ) {
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    isErrorStatus -> MaterialTheme.colorScheme.onErrorContainer
                                    task.status == WorkspaceAgentStatus.AWAITING_APPROVAL -> MaterialTheme.colorScheme.onPrimaryContainer
                                    else -> MaterialTheme.colorScheme.onSecondaryContainer
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                    val meta = buildList {
                        add(task.workspaceName)
                        add(task.cwd ?: "/workspace")
                        formatTaskDuration(task)?.let { add("耗时 $it") }
                    }
                    Text(
                        text = meta.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (task.isActive) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = task.currentAction ?: "执行中…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onCancel) {
                                Text("取消任务", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            item {
                ChatToolCardSurface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "任务目标",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        SelectionContainer {
                            Text(
                                text = task.goal,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            val approvalId = task.approvalId
            val approval = task.approval
            if (approvalId != null && approval != null) {
                item {
                    WorkspaceInlineApprovalCard(
                        approval = approval,
                        onDeny = { onDecide(approvalId, false) },
                        onApprove = { onDecide(approvalId, true) },
                        onInspect = null,
                    )
                }
            }

            if (task.result.isNotBlank()) {
                item {
                    ChatToolCardSurface(
                        shape = MaterialTheme.shapes.medium,
                        useCrystalGlass = !isErrorStatus,
                        color = if (isErrorStatus) {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = if (isErrorStatus) "执行异常" else "执行结果",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isErrorStatus) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            SelectionContainer {
                                MarkdownBlock(
                                    content = task.result,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = if (isErrorStatus) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        lineHeight = 18.sp,
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            if (task.steps.isNotEmpty()) {
                item {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Text(
                        text = "执行步骤 (${task.steps.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                itemsIndexed(
                    items = task.steps,
                    key = { index, step -> "${index}_${step.toolCallId}" },
                ) { _, step ->
                    WorkspaceAgentStepRow(step = step)
                }
            }
        }
    }
}

@Composable
private fun WorkspaceAgentStepRow(step: UIMessagePart.Tool) {
    var expanded by remember(step.toolCallId) { mutableStateOf(false) }
    val arguments = remember(step.input) { step.inputAsJson() }
    val outputJson = remember(step.output) {
        runCatching {
            JsonInstant.parseToJsonElement(
                step.output.filterIsInstance<UIMessagePart.Text>().joinToString("\n") { it.text }
            ).jsonObjectOrNull
        }.getOrNull()
    }
    val diff = remember(step.output) { workspaceEditDiffOf(step) }
    val diffStats = remember(diff) { diff?.let { parseDiffStats(it) } }
    val hasError = outputJson?.containsKey("error") == true

    ChatFrostedCardSurface(
        useFullCrystalSurface = true,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = stepIcon(step.toolName),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = if (hasError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                )
                Text(
                    text = stepHeadline(step),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                when {
                    hasError -> Text(
                        text = "出错",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    diffStats != null -> Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("+${diffStats.additions}", style = MaterialTheme.typography.labelSmall, color = DiffAddedColor)
                        Text("-${diffStats.deletions}", style = MaterialTheme.typography.labelSmall, color = DiffRemovedColor)
                    }
                    step.toolName == "workspace_shell" && outputJson != null -> {
                        if (outputJson["task_id"]?.jsonPrimitiveOrNull?.contentOrNull != null) {
                            Text("后台", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        } else {
                            WorkspaceShellExitStatus(outputJson, MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Icon(
                    imageVector = if (expanded) HugeIcons.ArrowUp01 else HugeIcons.ArrowDown01,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (expanded) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    when (step.toolName) {
                        "workspace_edit_file" -> {
                            if (diff != null) {
                                DiffView(diff = diff, modifier = Modifier.fillMaxWidth(), showFileHeader = false)
                            } else {
                                WorkspaceStepInputPreview(step = step)
                            }
                        }
                        "workspace_write_file" -> {
                            val path = arguments.jsonObjectOrNull?.get("path")?.jsonPrimitiveOrNull?.contentOrNull
                            val text = arguments.jsonObjectOrNull?.get("text")?.jsonPrimitiveOrNull?.contentOrNull
                            if (text != null) {
                                HighlightCodeBlock(
                                    code = text,
                                    language = languageOf(path),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            } else {
                                WorkspaceStepInputPreview(step = step)
                            }
                        }
                        "workspace_read_file" -> {
                            val path = arguments.jsonObjectOrNull?.get("path")?.jsonPrimitiveOrNull?.contentOrNull
                            val text = outputJson?.get("text")?.jsonPrimitiveOrNull?.contentOrNull
                            if (text != null) {
                                HighlightCodeBlock(
                                    code = text,
                                    language = languageOf(path),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            } else {
                                WorkspaceStepOutputPreview(step = step, outputJson = outputJson)
                            }
                        }
                        "workspace_shell" -> {
                            WorkspaceStepInputPreview(step = step)
                            val taskId = outputJson?.get("task_id")?.jsonPrimitiveOrNull?.contentOrNull
                            val wsId = outputJson?.get("workspace_id")?.jsonPrimitiveOrNull?.contentOrNull
                            if (taskId != null && wsId != null) {
                                WorkspaceBackgroundDetails(wsId, taskId)
                            } else {
                                val stdout = outputJson?.get("stdout")?.jsonPrimitiveOrNull?.contentOrNull.orEmpty()
                                val stderr = outputJson?.get("stderr")?.jsonPrimitiveOrNull?.contentOrNull.orEmpty()
                                if (stdout.isNotEmpty()) {
                                    Text("stdout", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    HighlightCodeBlock(code = stdout, language = "plaintext", modifier = Modifier.fillMaxWidth())
                                }
                                if (stderr.isNotEmpty()) {
                                    Text("stderr", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                                    HighlightCodeBlock(code = stderr, language = "plaintext", modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }
                        else -> {
                            WorkspaceStepInputPreview(step = step)
                            WorkspaceStepOutputPreview(step = step, outputJson = outputJson)
                        }
                    }

                    val errorText = outputJson?.get("error")?.jsonPrimitiveOrNull?.contentOrNull
                    if (!errorText.isNullOrBlank()) {
                        Text(
                            text = errorText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkspaceStepInputPreview(step: UIMessagePart.Tool) {
    val args = remember(step.input) { step.inputAsJson().jsonObjectOrNull }
    when (step.toolName) {
        "workspace_shell" -> {
            val command = args?.get("command")?.jsonPrimitiveOrNull?.contentOrNull.orEmpty()
            val cwd = args?.get("cwd")?.jsonPrimitiveOrNull?.contentOrNull
            val code = if (cwd.isNullOrBlank()) command else "# cwd: $cwd\n$command"
            HighlightCodeBlock(
                code = code.ifBlank { step.input },
                language = "bash",
                modifier = Modifier.fillMaxWidth(),
            )
        }
        "workspace_write_file" -> {
            val path = args?.get("path")?.jsonPrimitiveOrNull?.contentOrNull
            val text = args?.get("text")?.jsonPrimitiveOrNull?.contentOrNull
            if (text != null) {
                val preview = text.lineSequence().take(12).joinToString("\n")
                HighlightCodeBlock(
                    code = preview,
                    language = languageOf(path),
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                HighlightCodeBlock(code = prettyJson(step.input), language = "json", modifier = Modifier.fillMaxWidth())
            }
        }
        else -> {
            HighlightCodeBlock(
                code = prettyJson(step.input),
                language = "json",
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun WorkspaceStepOutputPreview(step: UIMessagePart.Tool, outputJson: JsonObject?) {
    val raw = step.output.filterIsInstance<UIMessagePart.Text>().joinToString("\n") { it.text }
    if (raw.isBlank()) return
    val formatted = if (outputJson != null) JsonInstantPretty.encodeToString(outputJson) else raw
    HighlightCodeBlock(
        code = formatted,
        language = if (outputJson != null) "json" else "plaintext",
        modifier = Modifier.fillMaxWidth(),
    )
}

private fun stepIcon(toolName: String) = when (toolName) {
    "workspace_read_file" -> HugeIcons.FileView
    "workspace_list_files" -> HugeIcons.Folder01
    "workspace_search_files" -> HugeIcons.Search01
    "workspace_write_file" -> HugeIcons.FileAdd
    "workspace_edit_file" -> HugeIcons.FileEdit
    "workspace_shell" -> HugeIcons.ComputerTerminal01
    else -> HugeIcons.Tools
}

private fun stepHeadline(step: UIMessagePart.Tool): String {
    val args = runCatching { JsonInstant.parseToJsonElement(step.input.ifBlank { "{}" }).jsonObject }.getOrNull()
    return when (step.toolName) {
        "workspace_read_file" -> {
            val path = args?.get("path")?.jsonPrimitiveOrNull?.contentOrNull
            if (path != null) "读取 $path" else "读取文件"
        }
        "workspace_list_files" -> {
            val path = args?.get("path")?.jsonPrimitiveOrNull?.contentOrNull ?: "/workspace"
            "列出 $path"
        }
        "workspace_search_files" -> {
            val q = args?.get("query")?.jsonPrimitiveOrNull?.contentOrNull
            if (!q.isNullOrBlank()) "搜索: ${q.take(32)}" else "搜索工作区"
        }
        "workspace_write_file" -> {
            val path = args?.get("path")?.jsonPrimitiveOrNull?.contentOrNull
            if (path != null) "写入 $path" else "写入文件"
        }
        "workspace_edit_file" -> {
            val path = args?.get("path")?.jsonPrimitiveOrNull?.contentOrNull
            if (path != null) "编辑 $path" else "编辑文件"
        }
        "workspace_shell" -> {
            val cmd = args?.get("command")?.jsonPrimitiveOrNull?.contentOrNull?.replace('\n', ' ')?.trim()
            if (!cmd.isNullOrBlank()) {
                val preview = if (cmd.length > 42) cmd.take(42) + "…" else cmd
                "运行: $preview"
            } else "运行命令"
        }
        "workspace_background_output" -> "查看后台任务日志"
        "workspace_stop_background" -> "停止后台任务"
        else -> step.toolName
    }
}

private fun prettyJson(raw: String): String {
    if (raw.isBlank()) return "{}"
    return runCatching {
        val parsed = JsonInstant.parseToJsonElement(raw)
        JsonInstantPretty.encodeToString(parsed)
    }.getOrElse { raw }
}

private fun formatTaskDuration(task: WorkspaceAgentTask): String? {
    val end = task.finishedAt ?: return null
    if (task.startedAt <= 0L || end < task.startedAt) return null
    val millis = end - task.startedAt
    return when {
        millis < 1000L -> "${millis}ms"
        millis < 60_000L -> String.format(Locale.US, "%.1fs", millis / 1000.0)
        else -> {
            val totalSec = millis / 1000
            "${totalSec / 60}m${totalSec % 60}s"
        }
    }
}
