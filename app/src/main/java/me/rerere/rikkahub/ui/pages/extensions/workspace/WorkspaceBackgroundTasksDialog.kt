package me.rerere.rikkahub.ui.pages.extensions.workspace

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import me.rerere.rikkahub.data.repository.WorkspaceRepository
import me.rerere.rikkahub.ui.components.message.WorkspaceBackgroundDetails
import org.koin.compose.koinInject

@Composable
internal fun WorkspaceBackgroundTasksDialog(workspaceId: String, onDismiss: () -> Unit) {
    val repository: WorkspaceRepository = koinInject()
    val tasks by produceState<List<Pair<String, Int?>>?>(null, workspaceId) {
        while (true) {
            value = repository.backgroundTasks(workspaceId)
            delay(1000)
        }
    }
    var selectedTask by remember(workspaceId) { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("后台任务") },
        text = {
            Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
                val task = selectedTask
                if (task == null) {
                    val entries = tasks
                    when {
                        entries == null -> Text("正在读取任务…")
                        entries.isEmpty() -> Text("暂无后台任务")
                        else -> entries.forEach { (id, exitCode) ->
                            TextButton(onClick = { selectedTask = id }) {
                                Text("${id.take(8)} · " + if (exitCode == null) "运行中" else "已结束（$exitCode）")
                            }
                        }
                    }
                } else {
                    TextButton(onClick = { selectedTask = null }) { Text("返回任务列表") }
                    WorkspaceBackgroundDetails(workspaceId, task)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
    )
}
