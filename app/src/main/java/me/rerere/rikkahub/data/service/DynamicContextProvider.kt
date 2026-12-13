/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.service

import android.Manifest
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.database.Cursor
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.PowerManager
import android.provider.CalendarContract
import android.location.Geocoder
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import me.rerere.rikkahub.data.datastore.getCurrentAssistant
import me.rerere.rikkahub.data.datastore.Settings
import me.rerere.rikkahub.data.datastore.SystemToolsSetting
import me.rerere.rikkahub.data.gadgetbridge.GadgetbridgeReader
import me.rerere.rikkahub.workflow.trigger.AppForegroundDispatcher
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

data class DynamicContextChange(
    val value: String,
    val changedAtMs: Long,
)

data class DynamicContextMonitorState(
    val foregroundPackage: String? = null,
    val previousForegroundPackage: String? = null,
    val foregroundChangedAtMs: Long? = null,
    val screen: DynamicContextChange? = null,
    val charging: DynamicContextChange? = null,
)

/**
 * Keeps only the last meaningful change for each dynamic-context category.
 * Nothing is persisted or uploaded; stopping the monitor clears the process-local state.
 */
class DynamicContextMonitor(
    private val context: Context,
) {
    private val started = AtomicBoolean(false)
    @Volatile
    private var state = DynamicContextMonitorState()

    private val foregroundListener: (String?) -> Unit = { packageName ->
        if (!packageName.isNullOrBlank() && packageName != state.foregroundPackage) {
            val now = System.currentTimeMillis()
            state = state.copy(
                previousForegroundPackage = state.foregroundPackage,
                foregroundPackage = packageName,
                foregroundChangedAtMs = now,
            )
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val now = System.currentTimeMillis()
            when (intent.action) {
                Intent.ACTION_SCREEN_ON -> state = state.copy(screen = DynamicContextChange("屏幕已亮起", now))
                Intent.ACTION_SCREEN_OFF -> state = state.copy(screen = DynamicContextChange("屏幕已关闭", now))
                Intent.ACTION_USER_PRESENT -> state = state.copy(screen = DynamicContextChange("设备已解锁", now))
                Intent.ACTION_BATTERY_CHANGED -> {
                    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
                    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                        status == BatteryManager.BATTERY_STATUS_FULL
                    val value = if (charging) "设备开始充电" else "设备停止充电"
                    if (state.charging?.value != value) {
                        state = state.copy(charging = DynamicContextChange(value, now))
                    }
                }
            }
        }
    }

    fun setEnabled(enabled: Boolean) {
        if (enabled) start() else stop()
    }

    fun snapshot(): DynamicContextMonitorState = state

    private fun start() {
        if (!started.compareAndSet(false, true)) return
        AppForegroundDispatcher.addListener(foregroundListener)
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    private fun stop() {
        if (!started.compareAndSet(true, false)) return
        AppForegroundDispatcher.removeListener(foregroundListener)
        runCatching { context.unregisterReceiver(receiver) }
        state = DynamicContextMonitorState()
    }
}

data class DynamicCalendarEntry(
    val title: String,
    val startMs: Long,
    val endMs: Long,
    val allDay: Boolean,
    val eventId: Long = 0,
    val calendarId: Long = 0,
    val originalStart: Long = startMs,
) {
    val seriesKey get() = "$calendarId:$eventId"
    val instanceKey get() = "$seriesKey:$originalStart"
}

data class DynamicNotificationEntry(
    val appName: String,
    val title: String,
    val timestampMs: Long,
)

internal data class DynamicMediaEntry(
    val appName: String,
    val title: String,
    val artist: String,
    val album: String,
)

internal fun formatDynamicMedia(entry: DynamicMediaEntry): String = buildString {
    append("\n- 正在播放：[")
    append(DynamicContextFormatter.escape(entry.appName))
    append("]")
    entry.title.takeIf { it.isNotBlank() }?.let {
        append(" ")
        append(DynamicContextFormatter.escape(it))
    }
    entry.artist.takeIf { it.isNotBlank() }?.let {
        append(" · ")
        append(DynamicContextFormatter.escape(it))
    }
    entry.album.takeIf { it.isNotBlank() }?.let {
        append("（专辑：")
        append(DynamicContextFormatter.escape(it))
        append("）")
    }
}

internal fun formatDynamicHealth(
    heartRate: Int?,
    heartRateTimestampMs: Long?,
    stepsToday: Int?,
): String? {
    val details = buildList {
        heartRate?.takeIf { it > 0 }?.let {
            val measuredAt = heartRateTimestampMs?.let(DynamicContextFormatter::time)
            add("最新心率：$it 次/分${measuredAt?.let { time -> "（$time）" }.orEmpty()}")
        }
        stepsToday?.takeIf { it >= 0 }?.let { add("今日步数：$it 步") }
    }
    return details.takeIf { it.isNotEmpty() }?.joinToString(separator = "；", prefix = "- 手环健康：")
}

internal fun hasDynamicLocationPermission(
    fineLocationGranted: Boolean,
    coarseLocationGranted: Boolean,
): Boolean = fineLocationGranted || coarseLocationGranted

internal fun dynamicEnvironmentMetadata(dynamicContext: String): JsonObject = buildJsonObject {
    put("dynamic_environment", true)
    Regex("""<dynamic_context generated_at="([^"]+)">""")
        .find(dynamicContext)
        ?.groupValues
        ?.getOrNull(1)
        ?.let { put("generated_at", it) }
}

/**
 * Builds the single dynamic-context block shared by normal chat and proactive generation.
 */
class DynamicContextProvider(
    private val context: Context,
    private val monitor: DynamicContextMonitor,
    private val settingsStore: me.rerere.rikkahub.data.datastore.SettingsStore,
) {
    private data class BuildResult(val text: String, val calendarIssue: String? = null, val locationIssue: String? = null)

    private data class LocationSection(val text: String? = null, val issue: String? = null)

    private val stackChanActivity by lazy {
        me.rerere.rikkahub.data.stackchan.StackChanActivity(context, settingsStore)
    }

    fun startStackChanActivity() {
        stackChanActivity
    }

    suspend fun build(settings: Settings, wake: Boolean = false, companion: Boolean = false): String {
        if (companion && wake && settings.systemToolsSetting.dynamicContextEnabled && settings.stackChanSetting.activityEnabled) {
            stackChanActivity.refresh(settings.stackChanSetting)
        }
        return buildResult(settings, companion).text
    }

    suspend fun buildPreview(
        settings: Settings,
        assistant: me.rerere.rikkahub.data.model.Assistant = settings.getCurrentAssistant(),
    ): String {
        val savedSettings = settingsStore.settingsFlowRaw.first()
        val savedAssistant = savedSettings.assistants.firstOrNull { it.id == assistant.id }
            ?: savedSettings.getCurrentAssistant()
        val companion = savedAssistant.stackChanCompanionEnabled
        val config = savedSettings.stackChanSetting
        val enabled = settings.systemToolsSetting.dynamicContextEnabled
        if (enabled && companion && config.activityEnabled) stackChanActivity.refresh(config)
        val previewSettings = savedSettings.copy(systemToolsSetting = settings.systemToolsSetting)
        val (text, calendarIssue, locationIssue) = buildResult(previewSettings, companion)
        val diagnostics = listOfNotNull(
            when {
                !enabled -> "动态环境上下文已关闭。"
                !config.activityEnabled -> "桌面观察总开关已关闭。"
                !companion -> "助手「${savedAssistant.name.ifBlank { "未命名助手" }}」未开启桌面观察。"
                config.deviceIp.isBlank() || config.deviceToken.isBlank() -> "请填写 CoreS3 地址与通信密钥。"
                "[Stack-chan 桌面观察]" !in text -> stackChanActivity.previewIssue(config)
                else -> null
            },
            calendarIssue,
            locationIssue,
        )
        val preview = text.ifBlank { "当前没有可注入的动态环境信息。" }
        return if (diagnostics.isEmpty()) preview else
            "$preview\n\n预览诊断（不会发送给模型）\n${diagnostics.joinToString("\n")}"
    }

    private suspend fun buildResult(settings: Settings, companion: Boolean): BuildResult {
        val options = settings.systemToolsSetting
        monitor.setEnabled(options.dynamicContextEnabled)
        if (!options.dynamicContextEnabled) return BuildResult("")

        return withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val prioritySections = mutableListOf<String>()
            val secondarySections = mutableListOf<String>()
            val calendarIssue = when {
                !options.dynamicContextCalendar -> "系统日历注入已关闭。"
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) !=
                    PackageManager.PERMISSION_GRANTED -> "未授权读取系统日历。"
                else -> {
                    val entries = queryCalendar(now, now + 30 * 60_000L)
                    if (entries == null) {
                        "系统日历读取失败，请稍后重试。"
                    } else {
                        prioritySections.add(formatCompanionCalendar(entries, now, settings.stackChanSetting))
                        null
                    }
                }
            }
            if (companion && settings.stackChanSetting.activityEnabled) {
                stackChanActivity.context(settings.stackChanSetting)?.let(prioritySections::add)
            }

            val state = monitor.snapshot()
            if (options.dynamicContextDevice) {
                buildPhoneUsageSection(state, options.dynamicContextApps)?.let(prioritySections::add)
            } else if (options.dynamicContextApps) {
                buildAppSection(state, now)?.let(prioritySections::add)
            }
            if (options.dynamicContextAudio) buildAudioSection()?.let(prioritySections::add)
            if (options.dynamicContextHealth) buildHealthSection(options)?.let(prioritySections::add)
            if (options.dynamicContextNetwork) buildNetworkSection()?.let(prioritySections::add)
            val location = if (options.dynamicContextLocation) buildLocationSection(options) else LocationSection()
            location.text?.let(secondarySections::add)
            if (options.dynamicContextNotifications) buildNotificationSection()?.let(secondarySections::add)

            val formatted = DynamicContextFormatter.format(
                generatedAtMs = now,
                sections = prioritySections + secondarySections,
            )
            val locationIssue = location.issue ?: if (location.text != null && !formatted.contains(location.text)) {
                "位置已取得，但超出了动态上下文长度上限。"
            } else null
            BuildResult(formatted, calendarIssue, locationIssue)
        }
    }

    private fun buildPhoneUsageSection(state: DynamicContextMonitorState, includeApp: Boolean): String? {
        val power = context.getSystemService(PowerManager::class.java) ?: return null
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        if (!power.isInteractive) return "[手机状态] 屏幕关闭。"
        if (keyguard?.isDeviceLocked == true) return "[手机状态] 屏幕亮起，手机锁定。"
        if (keyguard == null) return "[手机状态] 屏幕亮起。"
        val foreground = if (includeApp) state.foregroundPackage ?: getForegroundPackageFallback() else null
        return if (foreground == null) "[手机状态] 屏幕亮起，手机已解锁。"
        else "[手机状态] 屏幕亮起，手机已解锁，最近使用的应用为 ${DynamicContextFormatter.escape(appName(foreground))}。"
    }

    private fun buildAppSection(state: DynamicContextMonitorState, now: Long): String? {
        val packageName = state.foregroundPackage ?: getForegroundPackageFallback() ?: return null
        val currentName = appName(packageName)
        return buildString {
            append("- 前台应用：${DynamicContextFormatter.escape(currentName)}")
            state.foregroundChangedAtMs?.let {
                append("，已停留约${DynamicContextFormatter.duration(now - it)}")
            }
            val previous = state.previousForegroundPackage
            if (!previous.isNullOrBlank() && previous != packageName) {
                append("\n- 最近应用变化：从${DynamicContextFormatter.escape(appName(previous))}切换到")
                append(DynamicContextFormatter.escape(currentName))
                state.foregroundChangedAtMs?.let { append("（${DynamicContextFormatter.time(it)}）") }
            }
        }
    }

    private fun buildAudioSection(): String? {
        val audio = context.getSystemService(AudioManager::class.java) ?: return null
        val devices = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val output = when {
            devices.any { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || it.type == AudioDeviceInfo.TYPE_BLE_HEADSET } ->
                "蓝牙音频设备已连接"
            devices.any { it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET } ->
                "有线耳机已连接"
            else -> "未检测到耳机"
        }
        return buildString {
            append("- 音频状态：$output；${if (audio.isMusicActive) "媒体正在播放" else "当前无媒体播放"}")
            currentPlayingMedia()?.let { append(formatDynamicMedia(it)) }
        }
    }

    private fun currentPlayingMedia(): DynamicMediaEntry? {
        val manager = context.getSystemService(MediaSessionManager::class.java) ?: return null
        val listener = ComponentName(context, RikkaNotificationListenerService::class.java)
        val controller = runCatching { manager.getActiveSessions(listener) }
            .getOrNull()
            ?.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: return null
        val metadata = controller.metadata
        fun metadataText(key: String): String = metadata?.getString(key).orEmpty().trim().take(MAX_MEDIA_TEXT_CHARS)
        val title = metadataText(MediaMetadata.METADATA_KEY_TITLE)
            .ifBlank { metadataText(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) }
        return DynamicMediaEntry(
            appName = appName(controller.packageName).take(MAX_MEDIA_TEXT_CHARS),
            title = title,
            artist = metadataText(MediaMetadata.METADATA_KEY_ARTIST)
                .ifBlank { metadataText(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) },
            album = metadataText(MediaMetadata.METADATA_KEY_ALBUM),
        )
    }

    private fun buildHealthSection(options: SystemToolsSetting): String? {
        val path = options.gadgetbridgeDbPath
        if (!GadgetbridgeReader.dbFileExists(path)) return null
        val todaySteps = GadgetbridgeReader.readDailySummaries(1, path)
            .firstOrNull { it.date == LocalDate.now() }
            ?.steps
        val latestHeartRate = GadgetbridgeReader.readLatestActivitySample(path)
        return formatDynamicHealth(
            heartRate = latestHeartRate?.heartRate,
            heartRateTimestampMs = latestHeartRate?.timestamp,
            stepsToday = todaySteps,
        )
    }

    private fun buildNetworkSection(): String? {
        val current = currentNetworkLabel(context) ?: return null
        return "- 网络状态：$current"
    }

    private suspend fun buildLocationSection(options: SystemToolsSetting): LocationSection {
        val fineLocationGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val coarseLocationGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasDynamicLocationPermission(fineLocationGranted, coarseLocationGranted)) {
            return LocationSection(issue = "缺少定位权限。")
        }
        val fetched = DeviceLocationFetcher.fetch(context)
            ?: return LocationSection(issue = "系统未返回位置，请确认设备定位开关和定位服务可用。")
        if (fetched.ageMs > LOCATION_MAX_AGE_MS) {
            return LocationSection(issue = "手机本次未取得新的定位。系统缓存的定位已超过 30 分钟，本轮省略位置。")
        }
        val systemComponents = runCatching {
            @Suppress("DEPRECATION")
            val address = Geocoder(context, Locale.getDefault())
                .getFromLocation(fetched.location.latitude, fetched.location.longitude, 1)
                ?.firstOrNull()
            listOf(address?.locality.orEmpty(), address?.subLocality.orEmpty(), address?.thoroughfare.orEmpty())
        }.getOrNull()
        val components = systemComponents?.takeIf { parts -> parts.any { it.isNotBlank() } }
            ?: if (options.amapApiKey.isNotBlank()) {
                AmapService(options.amapApiKey)
                    .getAddressFromGps(fetched.location.latitude, fetched.location.longitude)
                    .takeIf { it.success }
                    ?.let { listOf(it.city.orEmpty(), it.district.orEmpty(), it.street.orEmpty()) }
            } else null
        val coarse = components.orEmpty()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString("")
        if (coarse.isBlank()) {
            val service = if (options.amapApiKey.isNotBlank()) "系统和高德" else "系统"
            return LocationSection(issue = "已取得坐标，但${service}地址解析未返回城市、区或街道。")
        }
        return LocationSection(
            text = "- 当前位置：${DynamicContextFormatter.escape(coarse)}（定位于${DynamicContextFormatter.time(System.currentTimeMillis() - fetched.ageMs)}）"
        )
    }

    internal fun queryCalendar(startMs: Long, endMs: Long): List<DynamicCalendarEntry>? {
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().apply {
            appendPath(startMs.toString())
            appendPath(endMs.toString())
        }.build()
        var cursor: Cursor? = null
        return try {
            cursor = context.contentResolver.query(
                uri,
                arrayOf(
                    CalendarContract.Instances.TITLE,
                    CalendarContract.Instances.BEGIN,
                    CalendarContract.Instances.END,
                    CalendarContract.Instances.ALL_DAY,
                    CalendarContract.Instances.EVENT_ID,
                    CalendarContract.Events.CALENDAR_ID,
                    CalendarContract.Events.ORIGINAL_ID,
                    CalendarContract.Events.ORIGINAL_INSTANCE_TIME,
                ),
                "${CalendarContract.Calendars.VISIBLE} = ?",
                arrayOf("1"),
                "${CalendarContract.Instances.BEGIN} ASC",
            ) ?: return null
            buildList {
                while (cursor.moveToNext()) {
                    val title = cursor.getString(0)?.trim().orEmpty()
                    if (title.isNotBlank()) {
                        add(DynamicCalendarEntry(
                            title, cursor.getLong(1), cursor.getLong(2), cursor.getInt(3) == 1,
                            if (cursor.isNull(6)) cursor.getLong(4) else cursor.getLong(6),
                            cursor.getLong(5),
                            if (cursor.isNull(7)) cursor.getLong(1) else cursor.getLong(7),
                        ))
                    }
                }
            }
        } catch (error: Exception) {
            android.util.Log.w("DynamicContextProvider", "Calendar query failed", error)
            null
        } finally {
            cursor?.close()
        }
    }

    private fun buildNotificationSection(): String? {
        val entries = RikkaNotificationListenerService.notifications.value
            .asSequence()
            .filterNot(::isSensitiveNotification)
            .map { DynamicNotificationEntry(it.appName, it.title, it.timestamp) }
            .filter { it.title.isNotBlank() }
            .sortedByDescending { it.timestampMs }
            .toList()
        if (entries.isEmpty()) return null
        return buildString {
            appendLine("- 当前活动通知：")
            entries.take(MAX_NOTIFICATION_ENTRIES).forEach {
                appendLine(
                    "  - ${DynamicContextFormatter.time(it.timestampMs)} " +
                        "[${DynamicContextFormatter.escape(it.appName)}] ${DynamicContextFormatter.escape(it.title)}"
                )
            }
            val remaining = entries.size - MAX_NOTIFICATION_ENTRIES
            if (remaining > 0) append("  - 另有${remaining}条未展开")
        }.trimEnd()
    }

    private fun isSensitiveNotification(notification: NotificationData): Boolean {
        return DynamicContextPrivacy.shouldExclude(
            appName = notification.appName,
            packageName = notification.packageName,
            title = notification.title,
            content = notification.content,
        )
    }

    private fun getForegroundPackageFallback(): String? =
        runCatching { AppUsageService(context).getForegroundApp().getOrNull() }.getOrNull()

    private fun appName(packageName: String): String = runCatching {
        val info = context.packageManager.getApplicationInfo(packageName, 0)
        context.packageManager.getApplicationLabel(info).toString()
    }.getOrDefault(packageName)

    companion object {
        private const val LOCATION_MAX_AGE_MS = 30 * 60_000L
        private const val MAX_NOTIFICATION_ENTRIES = 5
        private const val MAX_MEDIA_TEXT_CHARS = 200
    }
}

object DynamicContextPrivacy {
    private val otpPattern = Regex(
        """(?i)(验证码|校验码|动态码|verification\s*code|otp|(?:^|\D)\d{4,8}(?:\D|$))"""
    )
    private val financePattern = Regex(
        """(?i)(银行|支付|证券|基金|金融|钱包|bank|banking|finance|securities|wallet|alipay|weixin\.pay)"""
    )

    fun shouldExclude(appName: String, packageName: String, title: String, content: String): Boolean {
        if (otpPattern.containsMatchIn(title) || otpPattern.containsMatchIn(content)) return true
        return financePattern.containsMatchIn(appName) ||
            financePattern.containsMatchIn(packageName) ||
            financePattern.containsMatchIn(title)
    }
}

object DynamicContextFormatter {
    private const val MAX_CONTEXT_CHARS = 1500
    private val timeFormatter = ThreadLocal.withInitial {
        SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
    }

    fun format(generatedAtMs: Long, sections: List<String>): String {
        if (sections.isEmpty()) return ""
        val header = "<dynamic_context generated_at=\"${Instant.ofEpochMilli(generatedAtMs)}\">\n"
        val footer = "\n</dynamic_context>"
        val bodyLimit = (MAX_CONTEXT_CHARS - header.length - footer.length).coerceAtLeast(0)
        val body = buildString {
            for (section in sections) {
                val separator = if (isEmpty()) "" else "\n"
                if (length + separator.length + section.length > bodyLimit) continue
                append(separator)
                append(section)
            }
        }
        return if (body.isBlank()) "" else header + body + footer
    }

    fun escape(value: String): String = value
        .replace(Regex("""[\u0000-\u001F\u007F]"""), " ")
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .trim()

    fun time(timestampMs: Long): String = timeFormatter.get()!!.format(Date(timestampMs))

    fun calendarTime(timestampMs: Long, referenceMs: Long): String {
        val zone = java.time.ZoneId.systemDefault()
        val time = Instant.ofEpochMilli(timestampMs).atZone(zone)
        val reference = Instant.ofEpochMilli(referenceMs).atZone(zone)
        val pattern = if (time.toLocalDate() == reference.toLocalDate()) "HH:mm" else "MM-dd HH:mm"
        return time.format(java.time.format.DateTimeFormatter.ofPattern(pattern))
    }

    fun duration(durationMs: Long): String {
        val minutes = (durationMs.coerceAtLeast(0L) / 60_000L)
        return when {
            minutes >= 60 -> "${minutes / 60}小时${minutes % 60}分钟"
            minutes > 0 -> "${minutes}分钟"
            else -> "不足1分钟"
        }
    }
}

private fun currentNetworkLabel(context: Context): String? {
    val manager = context.getSystemService(ConnectivityManager::class.java) ?: return null
    val network = manager.activeNetwork ?: return "无网络连接"
    val caps = manager.getNetworkCapabilities(network) ?: return "网络类型未知"
    return when {
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "移动网络"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "以太网"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
        else -> "其他网络"
    }
}


internal fun selectCompanionCalendar(
    entries: List<DynamicCalendarEntry>,
    now: Long,
): Pair<List<DynamicCalendarEntry>, DynamicCalendarEntry?> {
    val timed = entries.filterNot { it.allDay }
    val current = timed.filter { now >= it.startMs && now < it.endMs }
    val next = timed.filter { it.startMs > now && it.startMs - now <= 30 * 60_000 }
        .minByOrNull { it.startMs }
    return current to next
}

internal fun formatCompanionCalendar(
    entries: List<DynamicCalendarEntry>,
    now: Long,
    config: me.rerere.rikkahub.data.datastore.StackChanSetting,
): String {
    val (current, next) = selectCompanionCalendar(entries, now)

    fun describe(event: DynamicCalendarEntry): String {
        val title = DynamicContextFormatter.escape(event.title).take(120)
        val start = DynamicContextFormatter.calendarTime(event.startMs, now)
        val end = DynamicContextFormatter.calendarTime(event.endMs, now)
        return "「$title」$start–$end"
    }

    fun rhythm(event: DynamicCalendarEntry) =
        config.eventRhythms[event.instanceKey] ?: config.eventRhythms[event.seriesKey] ?:
        config.replyRules.filter { it.matches(event.title) }.map { it.rhythm }.distinct().singleOrNull()

    return buildString {
        append("[她的日程]")
        if (current.isNotEmpty()) {
            append("\n当前安排：")
            append(current.take(4).joinToString("；", transform = ::describe))
            current.map(::rhythm).distinct().singleOrNull()?.let { append("，${it.display}") }
        } else {
            append("\n当前没有日程安排，休息时间，可以聊天。")
        }
        if (next != null) {
            append("\n下一项：")
            append(describe(next))
            rhythm(next)?.let { append("，${it.display}") }
        }
    }
}
