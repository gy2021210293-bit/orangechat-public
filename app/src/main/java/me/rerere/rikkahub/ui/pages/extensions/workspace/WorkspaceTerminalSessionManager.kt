package me.rerere.rikkahub.ui.pages.extensions.workspace

import android.content.Context
import com.termux.terminal.TerminalSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.rerere.rikkahub.AppScope
import me.rerere.rikkahub.data.model.workspaceStorageMounts

internal class WorkspaceTerminalSessionManager(
    context: Context,
    private val scope: AppScope,
) {
    private val context = context.applicationContext
    private val active = MutableStateFlow<Map<String, WorkspaceTerminalTabs>>(emptyMap())
    val workspaces = active.asStateFlow()
    private val starting = mutableMapOf<String, Job>()
    private var nextId = 0L

    fun start(root: String, mounts: List<String>, compatibilityMode: Boolean, addTab: Boolean = false) {
        if (starting[root]?.isActive == true) return
        if (!addTab && current(root).tabs.isNotEmpty()) return
        update(root) { it.copy(loading = true, error = null) }
        starting[root] = scope.launch {
            try {
                val bindings = withContext(Dispatchers.IO) {
                    check(workspaceRootfsReady(context, root)) { "请先安装工作区系统" }
                    prepareWorkspaceTerminalSession(context, root)
                    workspaceStorageMounts(mounts)
                }
                val id = ++nextId
                val client = WorkspaceTerminalSessionClient(context) {
                    if (active.value[root]?.tabs?.any { it.id == id } == true) {
                        update(root) { state ->
                            state.copy(tabs = state.tabs.map { if (it.id == id) it.copy(finished = true) else it })
                        }
                    }
                }
                val session = createWorkspaceTerminalSession(context, root, client, bindings, compatibilityMode)
                update(root) { state ->
                    val title = "终端 ${state.nextNumber}"
                    state.copy(
                        tabs = state.tabs + WorkspaceTerminalTab(id, title, session, client),
                        selected = id,
                        nextNumber = state.nextNumber + 1,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                update(root) { it.copy(error = e.message ?: "终端启动失败") }
            } finally {
                update(root) { it.copy(loading = false) }
                starting.remove(root)
            }
        }
    }

    fun select(root: String, id: Long) {
        update(root) { state -> if (state.tabs.any { it.id == id }) state.copy(selected = id) else state }
    }

    fun close(root: String, id: Long) {
        val state = current(root)
        val tab = state.tabs.firstOrNull { it.id == id } ?: return
        val remaining = state.tabs.filterNot { it.id == id }
        update(root) {
            it.copy(tabs = remaining, selected = if (it.selected == id) remaining.lastOrNull()?.id else it.selected)
        }
        tab.client.terminalView = null
        tab.session.finishIfRunning()
    }

    suspend fun closeWorkspace(root: String) = withContext(Dispatchers.Main.immediate) {
        starting[root]?.cancelAndJoin()
        val tabs = current(root).tabs
        active.value = active.value - root
        tabs.forEach {
            it.client.terminalView = null
            it.session.finishIfRunning()
        }
    }

    private fun current(root: String) = active.value[root] ?: WorkspaceTerminalTabs()

    private fun update(root: String, block: (WorkspaceTerminalTabs) -> WorkspaceTerminalTabs) {
        active.value = active.value + (root to block(current(root)))
    }
}

internal data class WorkspaceTerminalTabs(
    val tabs: List<WorkspaceTerminalTab> = emptyList(),
    val selected: Long? = null,
    val loading: Boolean = false,
    val error: String? = null,
    val nextNumber: Int = 1,
)

internal data class WorkspaceTerminalTab(
    val id: Long,
    val title: String,
    val session: TerminalSession,
    val client: WorkspaceTerminalSessionClient,
    val finished: Boolean = false,
)
