package me.rerere.rikkahub.data.stackchan

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.SystemClock
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.coroutineScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.*
import me.rerere.rikkahub.data.datastore.SettingsStore
import me.rerere.rikkahub.data.datastore.StackChanSetting
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

private const val REFRESH_TIMEOUT_MS = 900L

internal class StackChanActivity(context: Context, private val store: SettingsStore) {
    private val networkManager = context.getSystemService(ConnectivityManager::class.java)
    private val client = OkHttpClient.Builder()
        .callTimeout(REFRESH_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        .followRedirects(false)
        .build()
    private data class Target(val config: StackChanSetting, val network: android.net.Network, val generation: Long)
    private class Refresh(val target: Target, val call: Call) {
        val result = CompletableDeferred<Boolean>()
    }

    // A wake may still be waiting after the foreground polling coroutine stops.
    private val refreshScope = ProcessLifecycleOwner.get().lifecycle.coroutineScope
    private val refreshLock = Any()
    private var inFlight: Refresh? = null

    private data class Sample(
        val target: Target,
        val receivedAt: Long,
        val data: JsonObject,
    )

    @Volatile private var sample: Sample? = null

    private val networkGeneration = MutableStateFlow(0L)

    init {
        me.rerere.rikkahub.utils.NetworkChangeMonitor.register(client)
        me.rerere.rikkahub.utils.NetworkChangeMonitor.addNetworkChangeListener {
            networkGeneration.update { it + 1 }
        }
        val lifecycle = ProcessLifecycleOwner.get().lifecycle
        lifecycle.coroutineScope.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                store.settingsFlow.map { settings ->
                    settings.stackChanSetting.connectionOnly().takeIf {
                        settings.stackChanSetting.activityEnabled && settings.systemToolsSetting.dynamicContextEnabled &&
                            settings.assistants.any { assistant -> assistant.stackChanCompanionEnabled }
                    }
                }.distinctUntilChanged().combine(networkGeneration) { config, _ -> config }
                    .collectLatest { config ->
                    if (config == null) return@collectLatest
                    var interval = 15_000L
                    while (true) {
                        interval = if (refreshUntilComplete(config)) 15_000L else (interval * 2).coerceAtMost(120_000)
                        delay(interval)
                    }
                }
            }
        }
    }

    private fun localNetwork() = networkManager?.activeNetwork?.takeIf { network ->
        networkManager.getNetworkCapabilities(network)?.let {
            it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                it.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        } == true
    }

    suspend fun refresh(config: StackChanSetting): Boolean =
        withTimeoutOrNull(REFRESH_TIMEOUT_MS) { refreshUntilComplete(config) } ?: false

    private suspend fun refreshUntilComplete(config: StackChanSetting): Boolean {
        val generation = networkGeneration.value
        val network = localNetwork() ?: return false
        if (config.deviceIp.isBlank() || config.deviceToken.isBlank()) return false
        val target = Target(config.connectionOnly(), network, generation)
        val refresh = synchronized(refreshLock) {
            if (!isCurrentTarget(target)) return false
            val active = inFlight
            if (active?.target == target) {
                active
            } else {
                val call = runCatching {
                    val request = Request.Builder()
                        .url(StackChanClient.normalizeUrl(config.deviceIp).removeSuffix("/expression") + "/activity/context")
                        .header("X-Device-Token", config.deviceToken.trim())
                        .build()
                    client.newCall(request)
                }.getOrElse { return false }
                active?.call?.cancel()
                val pending = Refresh(target, call)
                inFlight = pending
                refreshScope.launch(Dispatchers.IO) { load(pending) }
                pending
            }
        }
        return refresh.result.await()
    }

    private fun load(refresh: Refresh) {
        val data = runCatching {
            refresh.call.execute().use { response ->
                if (response.isSuccessful) Json.parseToJsonElement(response.body.string()).jsonObject else null
            }
        }.getOrNull()
        val target = refresh.target
        synchronized(refreshLock) {
            val current = inFlight === refresh
            val valid = current && isCurrentTarget(target)
            if (current) inFlight = null
            if (valid) {
                sample = data?.let { Sample(target, SystemClock.elapsedRealtime(), it) }
            }
            refresh.result.complete(valid && data != null)
        }
    }

    private fun isCurrentTarget(target: Target): Boolean =
        target.config == store.settingsFlow.value.stackChanSetting.connectionOnly() &&
            target.generation == networkGeneration.value && target.network == localNetwork()

    fun previewIssue(config: StackChanSetting): String = when {
        localNetwork() == null -> "当前网络无法访问局域网设备，请检查 Wi-Fi 或以太网。"
        sample?.target?.config != config.connectionOnly() ||
            config.connectionOnly() != store.settingsFlow.value.stackChanSetting.connectionOnly() -> "未取得桌面观察，请检查设备地址、通信密钥和固件版本。"
        context(config) == null -> "设备暂时没有可递送的新鲜行为或近期片段。"
        else -> "桌面观察超出了动态上下文长度上限。"
    }

    fun context(config: StackChanSetting): String? {
        val current = sample ?: return null
        val elapsed = SystemClock.elapsedRealtime() - current.receivedAt
        if (current.target.config != config.connectionOnly() ||
            !isCurrentTarget(current.target) || elapsed !in 0..45_000) return null
        return formatActivity(current.data, elapsed)
    }
}

private val labels = mapOf(
    "SCREEN_VIEWING" to "看屏幕",
    "COMPUTER_INPUT" to "打字",
    "PHONE_USE" to "使用手机",
    "DRINKING" to "喝水",
    "EATING" to "吃东西",
    "CHATTING" to "和舍友聊天",
    "DESK_OBJECT_HANDLING" to "取放桌面物品",
    "AWAY" to "离开座位",
)

internal fun formatActivity(data: JsonObject, elapsed: Long): String? {
    val now = data.number("now_ms")?.takeIf { it >= 0 } ?: return null
    if (data.number("version") != 1L || elapsed !in 0..45_000) return null
    val latest = (data["latest"] as? JsonObject)?.let {
        val label = it.label() ?: return@let null
        val observed = it.number("observed_ms")?.takeIf { time -> time in 0..now } ?: return@let null
        val age = now - observed + elapsed
        if (age > 45_000) return@let null
        "最近一次观测：${age / 1000} 秒前，$label。"
    }
    val historyStart = data.number("history_start_ms") ?: 0L
    var previousEnd = 0L
    val segments = mutableListOf<String>()
    for (item in (data["segments"] as? JsonArray).orEmpty()) {
        val entry = item as? JsonObject
        val start = entry?.number("start_ms")
        val end = entry?.number("end_ms")
        if (start == null || end == null || start < previousEnd || end <= start || end > now) {
            segments.clear()
            break
        }
        previousEnd = end
        val label = entry.label() ?: continue
        val age = now - end + elapsed
        if (age >= 3_600_000) continue
        val duration = minOf(end - maxOf(start, historyStart), 3_600_000 - age) / 1000
        if (duration <= 0L) continue
        segments.add("${age / 1000} 秒前结束，$label，观测时长 $duration 秒。")
    }
    if (latest == null && segments.isEmpty()) return null
    return buildString {
        append("[Stack-chan 桌面观察]")
        latest?.let { appendLine(); append(it) }
        for (segment in segments.takeLast(4)) {
            appendLine()
            append("近期片段：")
            append(segment)
        }
    }
}

private fun JsonObject.number(key: String) = (get(key) as? JsonPrimitive)?.longOrNull
private fun JsonObject.label() = (get("label") as? JsonPrimitive)?.contentOrNull?.let(labels::get)


private fun StackChanSetting.connectionOnly() =
    StackChanSetting(deviceIp, deviceToken, connectionRevision = connectionRevision)
