/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.memory.v1

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

data class ManualConsolidationState(
    val isRunning: Boolean = false,
    val message: String? = null,
)

class ManualMemoryConsolidation(
    private val consolidate: suspend (ownerType: String, ownerId: String, date: String, force: Boolean) ->
        ConsolidationServiceResult,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    private val states = ConcurrentHashMap<String, MutableStateFlow<ManualConsolidationState>>()

    private fun stateFor(ownerId: String) = states.computeIfAbsent(ownerId) {
        MutableStateFlow(ManualConsolidationState())
    }

    fun observe(ownerId: String): StateFlow<ManualConsolidationState> = stateFor(ownerId).asStateFlow()

    fun clearMessage(ownerId: String) {
        stateFor(ownerId).update { it.copy(message = null) }
    }

    fun start(ownerId: String, date: String, force: Boolean) {
        val state = stateFor(ownerId)
        val running = ManualConsolidationState(
            isRunning = true,
            message = "正在整理 $date 对话与长期事实，离开页面后会继续整理。",
        )
        if (state.getAndUpdate { if (it.isRunning) it else running }.isRunning) return

        scope.launch {
            val result = try {
                consolidate(MemoryConstants.OWNER_TYPE_ASSISTANT, ownerId, date, force)
            } catch (e: CancellationException) {
                state.value = ManualConsolidationState(message = "$date 整理已取消")
                throw e
            } catch (e: Exception) {
                ConsolidationServiceResult.Failed(e.javaClass.simpleName, e.message ?: "未知异常")
            }
            val message = when (result) {
                is ConsolidationServiceResult.Success -> if (result.skippedByFingerprint) {
                    "$date 无新对话，已保持最新"
                } else {
                    "$date 整理成功：新增日记，应用 ${result.appliedPatches} 条记忆变更"
                }
                is ConsolidationServiceResult.Skipped -> "跳过整理: ${result.reason}"
                is ConsolidationServiceResult.Failed -> "整理失败: ${result.message}"
            }
            state.value = ManualConsolidationState(message = message)
        }
    }
}
