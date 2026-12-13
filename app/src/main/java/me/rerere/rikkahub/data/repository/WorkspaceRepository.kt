/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.repository

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import me.rerere.rikkahub.data.datastore.SettingsStore
import me.rerere.rikkahub.data.db.dao.WorkspaceDAO
import me.rerere.rikkahub.data.db.entity.WorkspaceEntity
import me.rerere.rikkahub.data.model.normalizeWorkspaceStoragePath
import me.rerere.rikkahub.data.model.sharedStorageRoot
import me.rerere.rikkahub.data.model.workspaceStorageMounts
import java.io.File
import me.rerere.rikkahub.ui.pages.extensions.workspace.WorkspaceTerminalSessionManager
import me.rerere.workspace.RootfsInstallProgress
import me.rerere.workspace.RootfsInstaller
import me.rerere.workspace.WorkspaceCommandResult
import me.rerere.workspace.WorkspaceBackgroundCommand
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import me.rerere.workspace.WorkspaceFileEntry
import me.rerere.workspace.WorkspaceManager
import me.rerere.workspace.WorkspaceShellStatus
import me.rerere.workspace.WorkspaceStorageArea
import java.io.InputStream
import java.io.OutputStream
import kotlin.uuid.Uuid

class WorkspaceRepository internal constructor(
    private val dao: WorkspaceDAO,
    private val manager: WorkspaceManager,
    private val rootfsInstaller: RootfsInstaller,
    private val settingsStore: SettingsStore,
    private val terminalSessions: WorkspaceTerminalSessionManager,
) {
    private val taskLock = Mutex()
    private val tasks = mutableMapOf<String, MutableMap<String, WorkspaceBackgroundCommand>>()

    suspend fun startBackground(id: String, command: String, cwd: String, mountPaths: List<String>): String {
        val taskId = Uuid.random().toString()
        try {
            return withContext(Dispatchers.IO) {
                taskLock.withLock {
                    val workspace = dao.getById(id) ?: error("Workspace not found")
                    check(workspace.shellStatus == WorkspaceShellStatus.READY.name) { "Workspace rootfs is not ready" }
                    check(workspace.storageMountPaths().containsAll(mountPaths)) { "共享目录配置已更改，请重试" }
                    val jobs = tasks.getOrPut(id) { linkedMapOf() }
                    if (jobs.size >= 16) {
                        jobs.entries.firstOrNull { it.value.exitCode != null }?.let { jobs.remove(it.key)?.close() }
                    }
                    check(jobs.size < 16) { "This workspace has too many running tasks" }
                    jobs[taskId] = manager.startBackground(
                        workspace.root, command, cwd, workspaceStorageMounts(mountPaths), workspace.shellCompatibilityMode,
                    )
                    taskId
                }
            }
        } catch (e: CancellationException) {
            withContext(NonCancellable + Dispatchers.IO) {
                taskLock.withLock { tasks[id]?.remove(taskId)?.close() }
            }
            throw e
        }
    }

    suspend fun backgroundTasks(id: String): List<Pair<String, Int?>> = withContext(Dispatchers.IO) {
        taskLock.withLock {
            tasks[id].orEmpty().map { (taskId, task) -> taskId to task.exitCode }.asReversed()
        }
    }

    suspend fun backgroundOutput(id: String, task: String, offset: Long): Pair<ByteArray, Int?> =
        withContext(Dispatchers.IO) {
            taskLock.withLock {
                val job = tasks[id]?.get(task) ?: error("Background task is unavailable in this workspace")
                val exitCode = job.exitCode
                job.readOutput(offset, 16_384) to exitCode
            }
        }

    suspend fun stopBackground(id: String, task: String): Int? = withContext(Dispatchers.IO) {
        taskLock.withLock {
            val job = tasks[id]?.get(task) ?: error("Background task is unavailable in this workspace")
            job.stop()
            job.exitCode
        }
    }

    private suspend fun closeBackground(id: String) = withContext(Dispatchers.IO) {
        taskLock.withLock { tasks.remove(id)?.values?.forEach { it.close() } }
    }

    private suspend fun updateBackgroundConfiguration(id: String, update: suspend () -> Unit) {
        withContext(Dispatchers.IO) {
            taskLock.withLock {
                update()
                tasks.remove(id)?.values?.forEach { it.close() }
            }
        }
    }

    fun listFlow(): Flow<List<WorkspaceEntity>> = dao.listFlow()

    suspend fun checkIntegrity() = withContext(Dispatchers.IO) {
        val workspaces = dao.getAll()
        for (workspace in workspaces) {
            val dir = manager.workspaceDir(workspace.root)
            if (!dir.exists()) {
                Log.w(TAG, "Workspace directory missing, removing record: id=${workspace.id}, root=${workspace.root}")
                terminalSessions.closeWorkspace(workspace.root)
                dao.deleteById(workspace.id)
                cleanupAssistantReferences(workspace.id)
                continue
            }
            val statusName = workspace.shellStatus
            if ((statusName == WorkspaceShellStatus.READY.name || statusName == WorkspaceShellStatus.INSTALLING.name)
                && !manager.hasRootfs(workspace.root)
            ) {
                Log.w(TAG, "Rootfs missing, resetting shell status: id=${workspace.id}")
                updateShellState(workspace.id, WorkspaceShellStatus.DISABLED.name)
            }
        }
    }

    suspend fun getById(id: String): WorkspaceEntity? = dao.getById(id)

    suspend fun setShellCompatibilityMode(id: String, enabled: Boolean) {
        val workspace = dao.getById(id) ?: return
        terminalSessions.closeWorkspace(workspace.root)
        updateBackgroundConfiguration(id) { dao.setShellCompatibilityMode(id, enabled) }
    }

    suspend fun addStorageMount(id: String, input: String) = withContext(Dispatchers.IO) {
        val path = normalizeWorkspaceStoragePath(input, sharedStorageRoot())
        workspaceStorageMounts(listOf(path))
        val workspace = dao.getById(id) ?: error("Workspace not found: $id")
        terminalSessions.closeWorkspace(workspace.root)
        updateBackgroundConfiguration(id) { dao.addStorageMount(id, path) }
    }

    suspend fun removeStorageMount(id: String, path: String) {
        val workspace = dao.getById(id) ?: return
        terminalSessions.closeWorkspace(workspace.root)
        updateBackgroundConfiguration(id) { dao.removeStorageMount(id, path) }
    }

    suspend fun resolveRootfsFile(id: String, paths: List<String>, path: String): File =
        withContext(Dispatchers.IO) {
            val workspace = dao.getById(id) ?: error("Workspace not found: $id")
            check(workspace.storageMountPaths().containsAll(paths)) { "共享目录配置已更改，请重试" }
            manager.resolveRootfsFile(workspace.root, path, workspaceStorageMounts(paths))
        }

    suspend fun create(name: String): WorkspaceEntity {
        val id = Uuid.random().toString()
        val now = System.currentTimeMillis()
        val finalName = name.trim().ifBlank { "Workspace" }
        require(!isNameTaken(finalName, excludeId = null)) {
            "Workspace name already exists: $finalName"
        }
        val workspace = WorkspaceEntity(
            id = id,
            name = finalName,
            root = id,
            createdAt = now,
            updatedAt = now,
            lastAccessAt = null,
        )
        manager.ensureWorkspace(workspace.root)
        dao.upsert(workspace)
        return workspace
    }

    suspend fun rename(id: String, name: String): Boolean {
        val workspace = dao.getById(id) ?: return false
        val finalName = name.trim().ifBlank { workspace.name }
        require(!isNameTaken(finalName, excludeId = id)) {
            "Workspace name already exists: $finalName"
        }
        return dao.rename(id, finalName, System.currentTimeMillis()) > 0
    }

    /** 名字是否已被其他 workspace 占用（trim 后精确匹配，排除 [excludeId] 自身） */
    suspend fun isNameTaken(name: String, excludeId: String?): Boolean {
        val target = name.trim()
        return dao.getAll().any { it.id != excludeId && it.name.trim() == target }
    }

    suspend fun setToolApproval(id: String, toolName: String, needsApproval: Boolean): Boolean {
        return dao.setToolApproval(id, toolName, needsApproval, System.currentTimeMillis())
    }

    suspend fun installRootfs(
        id: String,
        url: String,
        onProgress: (RootfsInstallProgress) -> Unit = {},
    ): Boolean {
        val workspace = dao.getById(id) ?: return false
        updateShellState(workspace, WorkspaceShellStatus.INSTALLING.name)
        try {
            terminalSessions.closeWorkspace(workspace.root)
            // runInterruptible 让协程取消转成线程中断, 打断 install 内阻塞的下载/解压循环
            closeBackground(id)
            runInterruptible(Dispatchers.IO) {
                rootfsInstaller.install(workspace.root, url, onProgress)
            }
            updateShellState(workspace, WorkspaceShellStatus.READY.name)
            return true
        } catch (e: CancellationException) {
            withContext(NonCancellable) {
                restoreShellState(workspace)
            }
            throw e
        } catch (e: InterruptedException) {
            withContext(NonCancellable) {
                restoreShellState(workspace)
            }
            throw CancellationException("Rootfs install cancelled").also { it.initCause(e) }
        } catch (e: Throwable) {
            Log.e(TAG, "installRootfs failed: workspace=${workspace.id}, root=${workspace.root}, url=$url", e)
            updateShellState(workspace, WorkspaceShellStatus.BROKEN.name)
            throw e
        }
    }

    suspend fun listFiles(
        id: String,
        area: WorkspaceStorageArea,
        path: String,
    ): List<WorkspaceFileEntry> = withContext(Dispatchers.IO) {
        val workspace = dao.getById(id) ?: return@withContext emptyList()
        manager.ensureWorkspace(workspace.root)
        manager.listFiles(workspace.root, path, area)
    }

    suspend fun readText(
        id: String,
        path: String,
    ): String = withContext(Dispatchers.IO) {
        val workspace = dao.getById(id) ?: error("Workspace not found: $id")
        manager.ensureWorkspace(workspace.root)
        manager.readText(workspace.root, path)
    }

    suspend fun writeText(
        id: String,
        path: String,
        text: String,
        overwrite: Boolean,
    ): WorkspaceFileEntry = withContext(Dispatchers.IO) {
        val workspace = dao.getById(id) ?: error("Workspace not found: $id")
        manager.ensureWorkspace(workspace.root)
        manager.writeText(workspace.root, path, text, overwrite)
    }

    suspend fun importFile(
        id: String,
        area: WorkspaceStorageArea,
        destinationPath: String,
        fileName: String,
        inputStream: InputStream,
    ): WorkspaceFileEntry = withContext(Dispatchers.IO) {
        val workspace = dao.getById(id) ?: error("Workspace not found: $id")
        manager.ensureWorkspace(workspace.root)
        manager.importFile(workspace.root, destinationPath, area, fileName, inputStream)
    }

    suspend fun fileSize(
        id: String,
        area: WorkspaceStorageArea,
        path: String,
    ): Long = withContext(Dispatchers.IO) {
        val workspace = dao.getById(id) ?: error("Workspace not found: $id")
        manager.fileSize(workspace.root, path, area)
    }

    suspend fun exportFile(
        id: String,
        area: WorkspaceStorageArea,
        path: String,
        outputStream: OutputStream,
    ) = withContext(Dispatchers.IO) {
        val workspace = dao.getById(id) ?: error("Workspace not found: $id")
        manager.exportFile(workspace.root, path, area, outputStream)
    }

    suspend fun deleteFile(
        id: String,
        area: WorkspaceStorageArea,
        path: String,
        recursive: Boolean,
    ): Boolean {
        val deleted = withContext(Dispatchers.IO) {
            val workspace = dao.getById(id) ?: return@withContext false
            manager.deleteFile(workspace.root, path, recursive, area)
        }
        return deleted
    }

    suspend fun moveFile(
        id: String,
        source: String,
        target: String,
        overwrite: Boolean,
    ): WorkspaceFileEntry = withContext(Dispatchers.IO) {
        val workspace = dao.getById(id) ?: error("Workspace not found: $id")
        manager.ensureWorkspace(workspace.root)
        manager.moveFile(workspace.root, source, target, overwrite)
    }

    suspend fun executeCommand(
        id: String,
        command: String,
        cwd: String = "",
        timeoutMillis: Long = WorkspaceManager.DEFAULT_COMMAND_TIMEOUT_MS,
        stdin: ByteArray? = null,
        mountPaths: List<String> = emptyList(),
    ): WorkspaceCommandResult {
        val workspace = dao.getById(id) ?: error("Workspace not found: $id")
        // runInterruptible 让协程取消转化为线程中断，从而打断阻塞的 Process.waitFor 并杀掉进程
        return runInterruptible(Dispatchers.IO) {
            manager.ensureWorkspace(workspace.root)
            check(workspace.storageMountPaths().containsAll(mountPaths)) { "共享目录配置已更改，请重试" }
            manager.executeCommand(
                workspace.root, command, cwd, timeoutMillis, stdin,
                bindMounts = workspaceStorageMounts(mountPaths),
                shellCompatibilityMode = workspace.shellCompatibilityMode,
            )
        }
    }

    suspend fun delete(id: String): Boolean {
        val workspace = dao.getById(id) ?: return false
        updateBackgroundConfiguration(id) { dao.deleteById(id) }
        terminalSessions.closeWorkspace(workspace.root)
        withContext(Dispatchers.IO) {
            manager.deleteWorkspace(workspace.root)
        }
        cleanupAssistantReferences(id)
        return true
    }

    private suspend fun cleanupAssistantReferences(workspaceId: String) {
        settingsStore.update { settings ->
            settings.copy(
                assistants = settings.assistants.map { assistant ->
                    if (assistant.workspaceId?.toString() == workspaceId) {
                        assistant.copy(workspaceId = null)
                    } else {
                        assistant
                    }
                }
            )
        }
    }

    private suspend fun restoreShellState(workspace: WorkspaceEntity) {
        updateShellState(workspace.id, workspace.shellStatus)
    }

    private suspend fun updateShellState(
        workspace: WorkspaceEntity,
        shellStatus: String,
    ) = updateShellState(workspace.id, shellStatus)

    private suspend fun updateShellState(
        workspaceId: String,
        shellStatus: String,
    ) {
        dao.updateShellStatus(
            id = workspaceId,
            shellStatus = shellStatus,
            updatedAt = System.currentTimeMillis(),
        )
    }

    companion object {
        private const val TAG = "WorkspaceRepository"
    }
}
