package me.rerere.rikkahub.data.model

import android.os.Build
import android.os.Environment
import me.rerere.workspace.WorkspaceBindMount
import java.io.File

@Suppress("DEPRECATION")
fun sharedStorageRoot(): String = Environment.getExternalStorageDirectory().absolutePath

fun hasWorkspaceStorageAccess(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()

fun normalizeWorkspaceStoragePath(input: String, sharedRoot: String): String {
    val path = input.trim()
    require(path.startsWith('/') && path.none { it == ':' || it == '!' || it.isISOControl() }) {
        "请输入可挂载的绝对目录路径"
    }
    val aliased = listOf("/sdcard", "/mnt/sdcard", "/storage/self/primary")
        .firstOrNull { path == it || path.startsWith("$it/") }
        ?.let { sharedRoot + path.removePrefix(it) } ?: path
    val normalized = File(aliased).toPath().normalize().joinToString("/", prefix = "/")
    require(normalized.startsWith("/storage/") && normalized != "/storage/emulated") {
        "只能挂载 Android 共享存储目录"
    }
    return normalized
}

fun workspaceStorageMounts(paths: List<String>): List<WorkspaceBindMount> {
    if (paths.isEmpty()) return emptyList()
    check(hasWorkspaceStorageAccess()) { "请授予橘瓣所有文件访问权限后使用共享目录" }
    return paths.sortedBy { it.length }.map { path ->
        val source = File(path)
        check(normalizeWorkspaceStoragePath(path, sharedStorageRoot()) == path &&
            source.canonicalPath == path && source.isDirectory && source.canRead()) {
            "挂载目录不可访问：$path"
        }
        WorkspaceBindMount(source, path)
    }
}
