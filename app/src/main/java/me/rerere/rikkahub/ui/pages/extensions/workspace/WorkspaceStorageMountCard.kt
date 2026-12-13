package me.rerere.rikkahub.ui.pages.extensions.workspace

import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import me.rerere.rikkahub.data.model.hasWorkspaceStorageAccess
import me.rerere.rikkahub.data.model.sharedStorageRoot
import me.rerere.rikkahub.utils.writeClipboardText
import java.io.File

@Composable
internal fun WorkspaceStorageMountCard(
    paths: List<String>,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
) {
    val context = LocalContext.current
    var showAdd by rememberSaveable { mutableStateOf(false) }
    var path by rememberSaveable { mutableStateOf("") }
    var pickerError by rememberSaveable { mutableStateOf(false) }
    val directoryPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            val directory = sharedDirectoryPath(uri)
            pickerError = directory == null
            if (directory != null) path = directory
        }
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("共享存储目录", style = MaterialTheme.typography.titleMedium)
            Text("挂载后在终端使用同一路径。AI 调用此工作区的工具需要审批，写入会修改手机上的原文件。")
            paths.forEach { mounted ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(mounted, Modifier.weight(1f))
                    TextButton(onClick = { context.writeClipboardText(mounted) }) { Text("复制") }
                    TextButton(onClick = { onRemove(mounted) }) { Text("卸载") }
                }
            }
            TextButton(onClick = {
                if (hasWorkspaceStorageAccess()) {
                    path = "${sharedStorageRoot()}/"
                    pickerError = false
                    showAdd = true
                } else {
                    context.startActivity(
                        Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
                            .setData(Uri.parse("package:${context.packageName}")),
                    )
                }
            }) { Text("添加目录") }
        }
    }

    if (showAdd) {
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("挂载共享目录") },
            text = {
                Column {
                    OutlinedTextField(
                        value = path,
                        onValueChange = {
                            path = it
                            pickerError = false
                        },
                        label = { Text("目录路径") },
                        singleLine = true,
                    )
                    TextButton(onClick = { directoryPicker.launch(null) }) { Text("浏览目录") }
                    if (pickerError) {
                        Text("该位置没有可挂载的本地路径，请选择手机存储或手动输入路径。")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showAdd = false
                    onAdd(path)
                }, enabled = path.isNotBlank()) { Text("挂载") }
            },
            dismissButton = {
                TextButton(onClick = { showAdd = false }) { Text("取消") }
            },
        )
    }
}

private fun sharedDirectoryPath(uri: Uri): String? {
    if (uri.authority != "com.android.externalstorage.documents") return null
    val parts = runCatching { DocumentsContract.getTreeDocumentId(uri).split(':', limit = 2) }
        .getOrNull() ?: return null
    val volume = parts.first()
    val root = when {
        volume.equals("primary", ignoreCase = true) -> sharedStorageRoot()
        volume.equals("home", ignoreCase = true) -> "${sharedStorageRoot()}/Documents"
        volume.matches(Regex("[A-Za-z0-9-]+")) -> "/storage/$volume"
        else -> return null
    }
    return File(root, parts.getOrElse(1) { "" }).absolutePath
}
