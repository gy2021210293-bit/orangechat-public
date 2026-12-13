package me.rerere.rikkahub.ui.pages.extensions.workspace

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import me.rerere.workspace.WorkspaceFileEntry
import me.rerere.workspace.WorkspaceStorageArea

private val textExtensions = setOf(
    "txt", "md", "markdown", "json", "json5", "xml", "yaml", "yml", "toml", "ini", "conf", "cfg",
    "properties", "env", "csv", "tsv", "log", "html", "htm", "css", "scss", "sass", "less",
    "js", "mjs", "cjs", "ts", "tsx", "jsx", "kt", "kts", "java", "py", "rb", "go", "rs", "c", "h",
    "cpp", "hpp", "cc", "cs", "swift", "sh", "bash", "zsh", "gradle", "sql", "gitignore",
    "dockerfile", "lua", "php", "pl", "r", "dart", "vue", "svelte", "gql", "graphql", "proto",
    "diff", "patch", "srt", "vtt",
)

internal fun String.isWorkspaceText(): Boolean =
    substringAfterLast('.', this).lowercase() in textExtensions

@Composable
internal fun WorkspaceTextEditorDialog(
    entry: WorkspaceFileEntry,
    area: WorkspaceStorageArea,
    vm: WorkspaceDetailVM,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val result by produceState<Result<String>?>(null, area, entry.path) {
        value = try {
            Result.success(vm.loadText(area, entry.path))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    val original = result?.getOrNull()
    var draft by remember(original) { mutableStateOf(original.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val editable = area == WorkspaceStorageArea.FILES

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(entry.name) },
        text = {
            when {
                result == null -> Text("正在加载…")
                original == null -> Text(result?.exceptionOrNull()?.message ?: "无法读取文件")
                else -> OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    readOnly = !editable || saving,
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 8,
                    maxLines = 14,
                    isError = error != null,
                    supportingText = error?.let { message -> { Text(message) } },
                )
            }
        },
        confirmButton = {
            if (editable && original != null) {
                TextButton(
                    enabled = !saving && draft != original,
                    onClick = {
                        saving = true
                        scope.launch {
                            try {
                                vm.saveText(entry.path, original, draft)
                                onDismiss()
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                error = e.message ?: "无法保存文件"
                            } finally {
                                saving = false
                            }
                        }
                    },
                ) { Text("保存") }
            }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text("关闭") } },
    )
}
