/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.ai

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import me.rerere.ai.provider.Model
import me.rerere.ai.provider.ModelType
import me.rerere.ai.provider.ProviderSetting
import me.rerere.rikkahub.data.datastore.Settings
import me.rerere.rikkahub.data.datastore.findModelById
import me.rerere.rikkahub.data.datastore.findProvider
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeSource
import kotlin.uuid.Uuid

internal data class ChatModelSelection(
    val model: Model,
    val configuredModelId: Uuid,
    val isLimited: Boolean,
)

internal class LimitedChatModelSelector(
    private val nowMillis: () -> Long = TimeSource.Monotonic.markNow().let { start ->
        { start.elapsedNow().inWholeMilliseconds }
    },
    private val listModelIds: suspend (ProviderSetting) -> Set<String>,
) {
    private data class Snapshot(
        val completedAt: Long,
        val modelIds: Set<String>,
    )

    private class ProviderCache {
        val mutex = Mutex()
        var snapshot: Snapshot? = null
    }

    private val cache = ConcurrentHashMap<ProviderSetting, ProviderCache>()

    suspend fun select(settings: Settings, configuredModelId: Uuid): ChatModelSelection? {
        val config = settings.limitedChatModels
        if (config.enabled) {
            val candidates = config.candidateIds.distinct().mapNotNull { id ->
                val model = settings.findModelById(id) ?: return@mapNotNull null
                if (id == configuredModelId || model.type != ModelType.CHAT || model.modelId.isBlank()) {
                    return@mapNotNull null
                }
                if (model.findProvider(settings.providers, checkOverwrite = false)?.enabled != true) {
                    return@mapNotNull null
                }
                val provider = model.findProvider(settings.providers)?.takeIf { it.enabled } ?: return@mapNotNull null
                model to provider.copyProvider(models = emptyList())
            }
            val available = coroutineScope {
                val checks = candidates.map { it.second }.distinct().associateWith { provider ->
                    async { getAvailableModelIds(provider) }
                }
                candidates.firstOrNull { (model, provider) ->
                    model.modelId in checks.getValue(provider).await()
                }?.first
            }
            if (available != null) return ChatModelSelection(available, configuredModelId, isLimited = true)
        }
        return settings.findModelById(configuredModelId)?.let {
            ChatModelSelection(it, configuredModelId, isLimited = false)
        }
    }

    private suspend fun getAvailableModelIds(provider: ProviderSetting): Set<String> {
        val entry = cache.computeIfAbsent(provider) { ProviderCache() }
        return withTimeoutOrNull(2_100L) {
            entry.mutex.withLock {
                val snapshot = entry.snapshot
                if (snapshot != null &&
                    nowMillis() - snapshot.completedAt < 15.minutes.inWholeMilliseconds
                ) {
                    return@withLock snapshot.modelIds
                }
                val modelIds = try {
                    withTimeoutOrNull(2_000L) { listModelIds(provider) }.orEmpty()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    emptySet()
                }
                entry.snapshot = Snapshot(nowMillis(), modelIds)
                modelIds
            }
        }.orEmpty()
    }
}
