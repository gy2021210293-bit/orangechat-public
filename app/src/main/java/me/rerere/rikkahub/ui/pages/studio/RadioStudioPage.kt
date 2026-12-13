/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.ui.pages.studio

import android.content.Context
import android.media.MediaMetadataRetriever
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.dokar.sonner.ToastType
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.Add01
import me.rerere.hugeicons.stroke.AlarmClock
import me.rerere.hugeicons.stroke.ArrowDown01
import me.rerere.hugeicons.stroke.Delete02
import me.rerere.hugeicons.stroke.MinusSign
import me.rerere.hugeicons.stroke.Moon02
import me.rerere.hugeicons.stroke.MusicNote03
import me.rerere.hugeicons.stroke.Pause
import me.rerere.hugeicons.stroke.Play
import me.rerere.hugeicons.stroke.Pulse01
import me.rerere.hugeicons.stroke.Radio01
import me.rerere.hugeicons.stroke.Repeat
import me.rerere.hugeicons.stroke.Search01
import me.rerere.hugeicons.stroke.Star
import me.rerere.hugeicons.stroke.Tick01
import me.rerere.hugeicons.stroke.VolumeHigh
import me.rerere.rikkahub.data.datastore.DisplaySetting
import me.rerere.rikkahub.data.datastore.Settings
import me.rerere.rikkahub.data.music.NeteaseMusicClient
import me.rerere.rikkahub.data.studio.RadioEpisodeImageMeta
import me.rerere.rikkahub.data.studio.RadioTranscriptItem
import me.rerere.rikkahub.data.studio.StudioStore
import me.rerere.rikkahub.data.studio.buildRadioTranscriptItems
import me.rerere.rikkahub.data.studio.buildScriptExcerpt
import me.rerere.rikkahub.data.studio.buildTimedScriptLines
import me.rerere.rikkahub.data.studio.findActiveScriptLineIndex
import me.rerere.rikkahub.data.studio.searchStudioSongs
import me.rerere.rikkahub.plugin.webview.MusicPlayerService
import me.rerere.rikkahub.ui.components.ui.FrostedButtonTone
import me.rerere.rikkahub.ui.components.ui.FrostedCircleIconButton
import me.rerere.rikkahub.ui.components.ui.FrostedGlassButton
import me.rerere.rikkahub.ui.components.ui.FrostedGlassPill
import me.rerere.rikkahub.ui.components.ui.FrostedModalSheet
import me.rerere.rikkahub.ui.components.ui.FrostedOverlayDialog
import me.rerere.rikkahub.ui.components.ui.FrostedPageScaffold
import me.rerere.rikkahub.ui.components.ui.FrostedSelectChip
import me.rerere.rikkahub.ui.components.ui.FrostedTextField
import me.rerere.rikkahub.ui.components.ui.FrostedTopBar
import me.rerere.rikkahub.ui.components.ui.ImagePreviewDialog
import me.rerere.rikkahub.ui.components.ui.LocalFrostedHazeState
import me.rerere.rikkahub.ui.components.ui.rememberRetainedState
import me.rerere.rikkahub.ui.components.ui.shouldEnableFrostedBlur
import me.rerere.rikkahub.ui.context.LocalDisplaySettings
import me.rerere.rikkahub.ui.context.LocalNavController
import me.rerere.rikkahub.ui.context.LocalSettings
import me.rerere.rikkahub.ui.context.LocalToaster
import me.rerere.rikkahub.ui.theme.LocalChatUiTokens
import me.rerere.rikkahub.ui.theme.LocalDarkMode
import me.rerere.rikkahub.ui.theme.chatUiTokens
import me.rerere.rikkahub.ui.theme.deriveChatUiTokens
import org.json.JSONArray
import org.json.JSONObject
import org.koin.compose.koinInject
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

private const val RADIO_OWNER_PREFIX = "radio:"
private const val RADIO_PREFS_NAME = "radio_studio_prefs"
private const val KEY_PLAYBACK_SPEED = "radio_playback_speed"
private const val KEY_BACKGROUND_VOLUME = "radio_background_volume"

private const val FM_MIN_FREQ = 85.0f
private const val FM_MAX_FREQ = 107.0f
private const val FM_FREQ_SPAN = FM_MAX_FREQ - FM_MIN_FREQ
private const val RADIO_SEGMENT_SILENCE_MS = 1000

private fun frequencyToDialFraction(freqMHz: Float): Float =
    ((freqMHz - FM_MIN_FREQ) / FM_FREQ_SPAN).coerceIn(0f, 1f)

private enum class RadioProgram(
    val id: String,
    val label: String,
    val shortLabel: String,
    val frequencyValue: Float,
    val frequency: String,
    val tagline: String,
    val icon: ImageVector,
) {
    SLEEP(
        id = "sleep",
        label = "晚安电台",
        shortLabel = "晚安",
        frequencyValue = 88.6f,
        frequency = "88.6",
        tagline = "今晚，挑一段声音慢慢放松",
        icon = HugeIcons.Moon02,
    ),
    TRUTH(
        id = "truth",
        label = "较真电台",
        shortLabel = "较真",
        frequencyValue = 96.4f,
        frequency = "96.4",
        tagline = "理性深聊，听点较真而透彻的",
        icon = HugeIcons.Search01,
    ),
    CHECK(
        id = "check",
        label = "上电自检",
        shortLabel = "自检",
        frequencyValue = 104.2f,
        frequency = "104.2",
        tagline = "上电自检，状态就绪，随时开聊",
        icon = HugeIcons.Pulse01,
    );

    val dialPosition: Float
        get() = frequencyToDialFraction(frequencyValue)
}

private fun normalizeRadioProgram(raw: String?): RadioProgram {
    val s = raw.orEmpty().trim().lowercase(Locale.ROOT)
    return when {
        s.isEmpty() -> RadioProgram.TRUTH
        s == "sleep" || s == "晚安" || s == "哄睡" -> RadioProgram.SLEEP
        s == "check" || s == "self_check" || s == "power_check" || s == "power_on_check" ||
            s.contains("自检") || s.contains("上电") -> RadioProgram.CHECK
        else -> RadioProgram.TRUTH
    }
}

private enum class BackgroundSourceType(val id: String, val label: String) {
    AI("ai", "AI 推荐"),
    NONE("none", "关闭背景音"),
    NETEASE("netease", "网易云搜索"),
    MELODY("melody", "乐坊作品"),
}

private data class RadioSongOption(
    val id: String,
    val name: String,
    val artists: String,
)

private data class RadioMelodyOption(
    val id: String,
    val title: String,
    val instrument: String,
)

private data class RadioBackgroundState(
    val aiType: String = "none",
    val aiSongId: Long = 0L,
    val aiSongName: String = "",
    val aiArtist: String = "",
    val aiMelodyTitle: String = "",
    val aiMelodyAbc: String = "",
    val aiMelodyInstrument: String = "",
    val aiMelodyBpm: Int = 88,
    val selectedType: BackgroundSourceType = BackgroundSourceType.AI,
    val selectedSong: RadioSongOption? = null,
    val selectedMelodyId: String? = null,
) {
    val aiRecommendationLabel: String
        get() = when (aiType) {
            "netease" -> buildString {
                append(aiSongName.ifBlank { "网易云歌曲" })
                if (aiArtist.isNotBlank()) {
                    append(" · ")
                    append(aiArtist)
                }
            }
            "melody" -> aiMelodyTitle.ifBlank { "乐坊作曲" }
            else -> "不配乐"
        }

    val effectiveType: String
        get() = if (selectedType == BackgroundSourceType.AI) aiType else selectedType.id

    val isEnabled: Boolean
        get() = effectiveType == "netease" || effectiveType == "melody"
}

private data class RadioEpisodeItem(
    val groupId: String,
    val title: String,
    val program: RadioProgram,
    val createdAt: String,
    val durationMs: Int,
    val script: String,
    val rating: Int,
    val comment: String,
    val background: RadioBackgroundState,
    val images: List<RadioEpisodeImageMeta> = emptyList(),
)

private data class RadioPlaybackSnapshot(
    val activeId: String = "",
    val state: String = "stopped",
    val positionMs: Int = 0,
    val durationMs: Int = 0,
    val repeat: Boolean = false,
    val timerSeconds: Int = 0,
    val timerRemainingMs: Long = 0L,
    val speed: Float = 1.0f,
)

private data class TimerPreset(val label: String, val seconds: Int)

private val RADIO_TIMER_PRESETS = listOf(
    TimerPreset("5 分钟", 5 * 60),
    TimerPreset("10 分钟", 10 * 60),
    TimerPreset("15 分钟", 15 * 60),
    TimerPreset("20 分钟", 20 * 60),
    TimerPreset("30 分钟", 30 * 60),
    TimerPreset("60 分钟", 60 * 60),
)

private val RADIO_SPEED_PRESETS = listOf(0.5f, 0.8f, 1.0f, 1.2f, 1.5f, 2.0f)

private fun parseEpisodesJson(array: JSONArray): List<RadioEpisodeItem> {
    val list = ArrayList<RadioEpisodeItem>(array.length())
    for (i in 0 until array.length()) {
        val obj = array.optJSONObject(i) ?: continue
        val bg = obj.optJSONObject("background") ?: JSONObject()
        val selectedTypeRaw = bg.optString("selectedType", "ai")
        val selectedType = BackgroundSourceType.entries.firstOrNull { it.id == selectedTypeRaw }
            ?: BackgroundSourceType.AI
        val selectedSongObj = bg.optJSONObject("selectedSong")
        val selectedSong = selectedSongObj?.let {
            val sid = it.optString("id")
            if (sid.isNotBlank()) {
                RadioSongOption(
                    id = sid,
                    name = it.optString("name"),
                    artists = it.optString("artists"),
                )
            } else null
        }
        val imagesJson = obj.optJSONArray("images")
        val parsedImages = if (imagesJson != null) {
            buildList {
                for (j in 0 until imagesJson.length()) {
                    val imgObj = imagesJson.optJSONObject(j) ?: continue
                    val path = imgObj.optString("filePath").trim()
                    if (path.isEmpty()) continue
                    add(
                        RadioEpisodeImageMeta(
                            fileName = imgObj.optString("fileName"),
                            filePath = path,
                            caption = imgObj.optString("caption"),
                            sourceKind = imgObj.optString("sourceKind"),
                            charOffset = imgObj.optInt("charOffset", 0),
                        )
                    )
                }
            }
        } else emptyList()
        list.add(
            RadioEpisodeItem(
                groupId = obj.optString("group_id"),
                title = obj.optString("title").ifBlank { "未命名节目" },
                program = normalizeRadioProgram(obj.optString("program")),
                createdAt = obj.optString("created_at"),
                durationMs = obj.optInt("duration_ms", 0),
                script = obj.optString("script"),
                rating = obj.optInt("rating", 0),
                comment = obj.optString("comment"),
                background = RadioBackgroundState(
                    aiType = bg.optString("type", "none"),
                    aiSongId = bg.optLong("songId", 0L),
                    aiSongName = bg.optString("songName"),
                    aiArtist = bg.optString("artist"),
                    aiMelodyTitle = bg.optString("melodyTitle"),
                    aiMelodyAbc = bg.optString("melodyAbc"),
                    aiMelodyInstrument = bg.optString("melodyInstrument"),
                    aiMelodyBpm = bg.optInt("melodyBpm", 88),
                    selectedType = selectedType,
                    selectedSong = selectedSong,
                    selectedMelodyId = bg.optString("selectedMelodyId").takeIf { it.isNotBlank() },
                ),
                images = parsedImages,
            ),
        )
    }
    return list
}

private fun parseMelodyOptions(array: JSONArray): List<RadioMelodyOption> {
    val list = ArrayList<RadioMelodyOption>(array.length())
    for (i in 0 until array.length()) {
        val obj = array.optJSONObject(i) ?: continue
        val id = obj.optString("id")
        val title = obj.optString("title")
        if (id.isNotBlank() && title.isNotBlank()) {
            list.add(RadioMelodyOption(id = id, title = title, instrument = obj.optString("instrument")))
        }
    }
    return list
}

private fun parseSongOptions(array: JSONArray): List<RadioSongOption> {
    val list = ArrayList<RadioSongOption>(array.length())
    for (i in 0 until array.length()) {
        val obj = array.optJSONObject(i) ?: continue
        val id = obj.optString("id")
        val name = obj.optString("name")
        if (id.isNotBlank() && name.isNotBlank()) {
            list.add(RadioSongOption(id = id, name = name, artists = obj.optString("artists")))
        }
    }
    return list
}

private fun readRadioPlaybackSnapshot(): RadioPlaybackSnapshot {
    val client = MusicPlayerService.getCurrentClient()
    val activeId = client.takeIf { it.startsWith(RADIO_OWNER_PREFIX) }
        ?.removePrefix(RADIO_OWNER_PREFIX)
        .orEmpty()
    val (timerSeconds, timerRemaining) = MusicPlayerService.getSleepTimer()
    return RadioPlaybackSnapshot(
        activeId = activeId,
        state = if (activeId.isEmpty()) "stopped" else MusicPlayerService.getState(),
        positionMs = if (activeId.isEmpty()) 0 else MusicPlayerService.getCurrentPosition(),
        durationMs = if (activeId.isEmpty()) 0 else MusicPlayerService.getDuration(),
        repeat = activeId.isNotEmpty() && MusicPlayerService.isRepeating(),
        timerSeconds = timerSeconds,
        timerRemainingMs = if (activeId.isEmpty()) 0L else timerRemaining,
        speed = MusicPlayerService.getPlaybackSpeed(),
    )
}

private fun formatRadioTime(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val m = safe / 60
    val s = safe % 60
    return String.format(Locale.ROOT, "%02d:%02d", m, s)
}

private fun formatEpisodeDate(raw: String): String {
    if (raw.isBlank()) return ""
    return runCatching {
        val zoned = Instant.parse(raw).atZone(ZoneId.systemDefault())
        DateTimeFormatter.ofPattern("MM/dd HH:mm", Locale.getDefault()).format(zoned)
    }.getOrElse { raw.take(16).replace('T', ' ') }
}

private fun clampRadioSpeed(speed: Float): Float =
    ((speed * 10f).roundToInt() / 10f).coerceIn(0.5f, 2.0f)

private fun formatRadioSpeed(speed: Float): String =
    String.format(Locale.ROOT, "%.1fx", clampRadioSpeed(speed))

private fun readSegmentDurationsMs(paths: List<String>): List<Int> {
    if (paths.isEmpty()) return emptyList()
    val retriever = MediaMetadataRetriever()
    return try {
        paths.map { path ->
            runCatching {
                retriever.setDataSource(path)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toIntOrNull()
                    ?.coerceAtLeast(0)
                    ?: 0
            }.getOrDefault(0)
        }
    } finally {
        runCatching { retriever.release() }
    }
}

private fun dialFractionToFrequency(fraction: Float): Float {
    val freq = FM_MIN_FREQ + fraction.coerceIn(0f, 1f) * FM_FREQ_SPAN
    return (freq * 10f).roundToInt() / 10f
}

private fun nearestRadioProgram(fraction: Float): RadioProgram =
    RadioProgram.entries.minBy { kotlin.math.abs(it.dialPosition - fraction) }

@Composable
fun RadioStudioPage(
    conversationId: String,
    onBack: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val navController = LocalNavController.current
    val toaster = LocalToaster.current
    val store = koinInject<StudioStore>()
    val music = koinInject<NeteaseMusicClient>()
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val prefs = remember(context) { context.getSharedPreferences(RADIO_PREFS_NAME, Context.MODE_PRIVATE) }

    val playbackMutex = remember { Mutex() }
    val bgSelectionMutex = remember { Mutex() }
    var bgRequestRevision by remember { mutableIntStateOf(0) }

    var selectedProgram by rememberSaveable { mutableStateOf(RadioProgram.SLEEP) }
    var episodes by remember { mutableStateOf<List<RadioEpisodeItem>>(emptyList()) }
    var currentEpisodeId by rememberSaveable { mutableStateOf<String?>(null) }
    var currentSegmentDurationsMs by remember { mutableStateOf<List<Int>>(emptyList()) }
    var playback by remember { mutableStateOf(readRadioPlaybackSnapshot()) }
    var hasEnded by remember { mutableStateOf(false) }
    var isPlayBusy by remember { mutableStateOf(false) }
    var loopMode by rememberSaveable { mutableStateOf(playback.repeat) }
    var playbackSpeed by rememberSaveable {
        mutableFloatStateOf(clampRadioSpeed(prefs.getFloat(KEY_PLAYBACK_SPEED, 1.0f)))
    }
    var backgroundVolume by rememberSaveable {
        mutableFloatStateOf(prefs.getFloat(KEY_BACKGROUND_VOLUME, 0.25f).coerceIn(0f, 1f))
    }

    var showPlayerSheet by rememberSaveable { mutableStateOf(false) }
    var showSpeedSheet by rememberSaveable { mutableStateOf(false) }
    var showTimerSheet by rememberSaveable { mutableStateOf(false) }
    var showBackgroundSheet by rememberSaveable { mutableStateOf(false) }
    var reviewEpisode by remember { mutableStateOf<RadioEpisodeItem?>(null) }
    var deleteCandidate by remember { mutableStateOf<RadioEpisodeItem?>(null) }

    var melodyOptions by remember { mutableStateOf<List<RadioMelodyOption>>(emptyList()) }
    var loadingMelodies by remember { mutableStateOf(false) }
    var songQuery by rememberSaveable { mutableStateOf("") }
    var songResults by remember { mutableStateOf<List<RadioSongOption>>(emptyList()) }
    var searchingSongs by remember { mutableStateOf(false) }
    var hasSearchedSongs by remember { mutableStateOf(false) }

    val currentEpisode = remember(episodes, currentEpisodeId) {
        episodes.firstOrNull { it.groupId == currentEpisodeId }
    }

    fun showToast(message: String, type: ToastType = ToastType.Normal) {
        toaster.show(message = message, type = type)
    }

    suspend fun reloadEpisodes(initial: Boolean = false) {
        val loaded = withContext(Dispatchers.IO) {
            parseEpisodesJson(store.episodes())
        }
        episodes = loaded
        if (currentEpisodeId != null && loaded.none { it.groupId == currentEpisodeId }) {
            currentEpisodeId = null
            bgRequestRevision++
        }
        if (currentEpisodeId == null && loaded.isNotEmpty()) {
            val activeSnap = readRadioPlaybackSnapshot()
            val pick = if (initial) {
                loaded.firstOrNull { it.groupId == activeSnap.activeId } ?: loaded.first()
            } else {
                loaded.firstOrNull { it.program == selectedProgram }
            }
            if (pick != null) {
                if (initial) selectedProgram = pick.program
                currentEpisodeId = pick.groupId
                loopMode = activeSnap.activeId == pick.groupId && activeSnap.repeat
            }
        }
    }

    suspend fun prepareBackground(episode: RadioEpisodeItem): MusicPlayerService.RadioBackground {
        val bg = episode.background
        val volume = backgroundVolume.coerceIn(0f, 1f)
        return try {
            when (bg.effectiveType) {
                "netease" -> {
                    val songId = if (bg.selectedType == BackgroundSourceType.AI) {
                        bg.aiSongId
                    } else {
                        bg.selectedSong?.id?.toLongOrNull() ?: 0L
                    }
                    MusicPlayerService.RadioBackground(songId = songId, file = null, volume = volume)
                }
                "melody" -> {
                    val file = if (bg.selectedType == BackgroundSourceType.AI) {
                        store.prepareMelodyPlaybackFile(
                            abcCode = bg.aiMelodyAbc,
                            instrument = bg.aiMelodyInstrument,
                            bpm = bg.aiMelodyBpm,
                        )
                    } else {
                        val melodyId = requireNotNull(bg.selectedMelodyId) { "请先选择乐坊作品" }
                        val uri = store.melodyAudioUri(melodyId)
                        File(requireNotNull(uri.toUri().path))
                    }
                    MusicPlayerService.RadioBackground(songId = 0L, file = file.absolutePath, volume = volume)
                }
                else -> MusicPlayerService.RadioBackground(songId = 0L, file = null, volume = volume)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            showToast("背景音暂不可用，继续播放节目：${error.message.orEmpty()}", ToastType.Warning)
            MusicPlayerService.RadioBackground(songId = 0L, file = null, volume = volume)
        }
    }

    suspend fun startOrToggleEpisode(episode: RadioEpisodeItem, forceStart: Boolean = false) {
        if (isPlayBusy) return
        isPlayBusy = true
        hasEnded = false
        try {
            playbackMutex.withLock {
                val id = episode.groupId
                val owner = "$RADIO_OWNER_PREFIX$id"
                val snap = readRadioPlaybackSnapshot()
                when {
                    !forceStart && snap.activeId == id && snap.state == "paused" -> {
                        MusicPlayerService.resume(context, owner)
                    }
                    !forceStart && snap.activeId == id && snap.state != "stopped" -> {
                        MusicPlayerService.pause(context, owner)
                    }
                    else -> {
                        val request = MusicPlayerService.reservePlaybackRequest()
                        val paths = withContext(Dispatchers.IO) { store.segments(id) }
                        val background = prepareBackground(episode)
                        if (!MusicPlayerService.isLatestPlaybackRequest(request)) return@withLock
                        MusicPlayerService.playPlaylist(
                            context = context,
                            paths = paths,
                            title = episode.title,
                            repeat = loopMode,
                            artist = "AI 电台",
                            client = owner,
                            volume = 1f,
                            background = background,
                            request = request,
                            speed = playbackSpeed,
                        )
                    }
                }
            }
            playback = readRadioPlaybackSnapshot()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            showToast(error.message ?: "播放失败", ToastType.Error)
        } finally {
            isPlayBusy = false
        }
    }

    suspend fun saveBackgroundSelection(
        episode: RadioEpisodeItem,
        type: BackgroundSourceType,
        song: RadioSongOption? = null,
        melodyId: String? = null,
    ) {
        val revision = ++bgRequestRevision
        try {
            bgSelectionMutex.withLock {
                val payload = JSONObject().put("selectedType", type.id)
                if (type == BackgroundSourceType.NETEASE && song != null) {
                    payload.put(
                        "selectedSong",
                        JSONObject()
                            .put("id", song.id)
                            .put("name", song.name)
                            .put("artists", song.artists),
                    )
                }
                if (type == BackgroundSourceType.MELODY && !melodyId.isNullOrBlank()) {
                    payload.put("selectedMelodyId", melodyId)
                }
                withContext(Dispatchers.IO) {
                    store.selectBackground(episode.groupId, payload)
                }
            }
            if (revision != bgRequestRevision) return
            reloadEpisodes(initial = false)
            val updated = episodes.firstOrNull { it.groupId == episode.groupId } ?: return
            val activeSnap = readRadioPlaybackSnapshot()
            if (revision == bgRequestRevision &&
                activeSnap.activeId == updated.groupId &&
                activeSnap.state != "stopped"
            ) {
                val bg = prepareBackground(updated)
                if (revision == bgRequestRevision) {
                    MusicPlayerService.setRadioBackground(
                        context = context,
                        background = bg,
                        expectedClient = "$RADIO_OWNER_PREFIX${updated.groupId}",
                    )
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            showToast(error.message ?: "切换配乐失败", ToastType.Error)
        }
    }

    // 首次加载与周期刷新节目单
    LaunchedEffect(Unit) {
        reloadEpisodes(initial = true)
        while (isActive) {
            delay(3000)
            runCatching { reloadEpisodes(initial = false) }
        }
    }

    // 轻量本地播放状态轮询（直接读取 Service 内存状态，无跨进程/WebView 序列化）
    LaunchedEffect(Unit) {
        while (isActive) {
            val prev = playback
            val next = readRadioPlaybackSnapshot()
            val wasActive = prev.activeId.isNotEmpty() && prev.state in setOf("playing", "buffering")
            if (wasActive && next.state == "stopped") {
                hasEnded = episodes.any { it.groupId == currentEpisodeId }
            } else if (next.activeId.isNotEmpty() && next.state in setOf("playing", "buffering", "paused")) {
                hasEnded = false
            }
            if (next.activeId == currentEpisodeId && next.state != "stopped") {
                loopMode = next.repeat
            }
            playback = next
            delay(if (showPlayerSheet && next.state == "playing") 250 else 400)
        }
    }

    // 读取当前节目每段 TTS 音频的真实时长，用于全屏跟读精准对齐
    LaunchedEffect(currentEpisodeId) {
        val id = currentEpisodeId
        currentSegmentDurationsMs = if (id.isNullOrBlank()) {
            emptyList()
        } else {
            withContext(Dispatchers.IO) {
                runCatching { readSegmentDurationsMs(store.segments(id)) }.getOrDefault(emptyList())
            }
        }
    }

    // 打开配乐弹窗时拉取乐坊曲目
    LaunchedEffect(showBackgroundSheet) {
        if (showBackgroundSheet) {
            loadingMelodies = true
            runCatching {
                withContext(Dispatchers.IO) { parseMelodyOptions(store.tunes()) }
            }.onSuccess {
                melodyOptions = it
            }.onFailure {
                showToast(it.message ?: "读取乐坊作品失败", ToastType.Error)
            }
            loadingMelodies = false
        }
    }

    RadioStudioContent(
        selectedProgram = selectedProgram,
        episodes = episodes,
        currentEpisode = currentEpisode,
        currentSegmentDurationsMs = currentSegmentDurationsMs,
        playback = playback,
        hasEnded = hasEnded,
        isPlayBusy = isPlayBusy,
        loopMode = loopMode,
        playbackSpeed = playbackSpeed,
        backgroundVolume = backgroundVolume,
        showPlayerSheet = showPlayerSheet,
        showSpeedSheet = showSpeedSheet,
        showTimerSheet = showTimerSheet,
        showBackgroundSheet = showBackgroundSheet,
        reviewEpisode = reviewEpisode,
        deleteCandidate = deleteCandidate,
        melodyOptions = melodyOptions,
        loadingMelodies = loadingMelodies,
        songQuery = songQuery,
        songResults = songResults,
        searchingSongs = searchingSongs,
        hasSearchedSongs = hasSearchedSongs,
        onBack = {
            if (onBack != null) onBack() else navController.popBackStack()
        },
        onSelectProgram = { program ->
            if (selectedProgram != program) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                selectedProgram = program
                hasEnded = false
            }
        },
        onOpenPlayerSheet = {
            if (currentEpisode != null) {
                showPlayerSheet = true
            }
        },
        onDismissPlayerSheet = { showPlayerSheet = false },
        onTogglePlay = {
            val ep = currentEpisode ?: return@RadioStudioContent
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            scope.launch { startOrToggleEpisode(ep, forceStart = false) }
        },
        onSeekTo = { positionMs ->
            val ep = currentEpisode ?: return@RadioStudioContent
            if (playback.activeId == ep.groupId && playback.state != "stopped") {
                MusicPlayerService.seekTo(context, positionMs, "$RADIO_OWNER_PREFIX${ep.groupId}")
                playback = playback.copy(positionMs = positionMs)
            } else {
                scope.launch {
                    startOrToggleEpisode(ep, forceStart = true)
                    delay(180)
                    MusicPlayerService.seekTo(context, positionMs, "$RADIO_OWNER_PREFIX${ep.groupId}")
                    playback = playback.copy(positionMs = positionMs)
                }
            }
        },
        onToggleLoop = {
            val nextLoop = !loopMode
            loopMode = nextLoop
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            val ep = currentEpisode
            if (ep != null) {
                MusicPlayerService.setPlaylistRepeat(context, nextLoop, "$RADIO_OWNER_PREFIX${ep.groupId}")
            }
        },
        onOpenSpeedSheet = { showSpeedSheet = true },
        onDismissSpeedSheet = { showSpeedSheet = false },
        onChangeSpeed = { newSpeed ->
            val clamped = clampRadioSpeed(newSpeed)
            playbackSpeed = clamped
            prefs.edit().putFloat(KEY_PLAYBACK_SPEED, clamped).apply()
            val ep = currentEpisode
            if (ep != null) {
                MusicPlayerService.setPlaybackSpeed(context, clamped, "$RADIO_OWNER_PREFIX${ep.groupId}")
            }
        },
        onOpenTimerSheet = { showTimerSheet = true },
        onDismissTimerSheet = { showTimerSheet = false },
        onSelectTimer = { seconds ->
            val ep = currentEpisode
            if (ep == null || playback.activeId != ep.groupId || playback.state == "stopped") {
                showToast("请先播放节目", ToastType.Warning)
                return@RadioStudioContent
            }
            val nextSeconds = if (playback.timerRemainingMs > 0L && playback.timerSeconds == seconds) 0 else seconds
            MusicPlayerService.setSleepTimer(context, nextSeconds, "$RADIO_OWNER_PREFIX${ep.groupId}")
            playback = readRadioPlaybackSnapshot()
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            showToast(if (nextSeconds == 0) "已关闭定时" else "将在 ${nextSeconds / 60} 分钟后停止播放")
        },
        onOpenBackgroundSheet = { showBackgroundSheet = true },
        onDismissBackgroundSheet = { showBackgroundSheet = false },
        onSelectBackgroundSource = { source ->
            val ep = currentEpisode ?: return@RadioStudioContent
            if (source == BackgroundSourceType.AI || source == BackgroundSourceType.NONE) {
                scope.launch { saveBackgroundSelection(ep, source) }
            }
        },
        onSongQueryChange = { songQuery = it },
        onSearchSongs = {
            val trimmed = songQuery.trim()
            if (trimmed.isEmpty()) {
                showToast("请输入歌名或歌手")
                return@RadioStudioContent
            }
            scope.launch {
                searchingSongs = true
                hasSearchedSongs = true
                runCatching {
                    withContext(Dispatchers.IO) { parseSongOptions(searchStudioSongs(music, trimmed)) }
                }.onSuccess {
                    songResults = it
                }.onFailure {
                    showToast(it.message ?: "搜索失败", ToastType.Error)
                }
                searchingSongs = false
            }
        },
        onPickNeteaseSong = { song ->
            val ep = currentEpisode ?: return@RadioStudioContent
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            scope.launch {
                saveBackgroundSelection(ep, BackgroundSourceType.NETEASE, song = song)
                showToast("已切换背景音：${song.name}")
            }
        },
        onPickMelody = { melody ->
            val ep = currentEpisode ?: return@RadioStudioContent
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            scope.launch {
                saveBackgroundSelection(ep, BackgroundSourceType.MELODY, melodyId = melody.id)
                showToast("已切换背景音：${melody.title}")
            }
        },
        onChangeBackgroundVolume = { vol ->
            val clamped = vol.coerceIn(0f, 1f)
            backgroundVolume = clamped
            prefs.edit().putFloat(KEY_BACKGROUND_VOLUME, clamped).apply()
            val ep = currentEpisode
            if (ep != null) {
                MusicPlayerService.setBackgroundVolume(context, clamped, "$RADIO_OWNER_PREFIX${ep.groupId}")
            }
        },
        onSelectEpisode = { ep ->
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            val isSameActivePlaying = currentEpisodeId == ep.groupId &&
                playback.activeId == ep.groupId &&
                playback.state in setOf("playing", "buffering")
            if (isSameActivePlaying) {
                showPlayerSheet = true
            } else {
                if (currentEpisodeId != ep.groupId) {
                    bgRequestRevision++
                    currentEpisodeId = ep.groupId
                    loopMode = playback.activeId == ep.groupId && playback.repeat
                }
                scope.launch { startOrToggleEpisode(ep, forceStart = playback.activeId != ep.groupId) }
            }
        },
        onToggleEpisodePlay = { ep ->
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            if (currentEpisodeId != ep.groupId) {
                bgRequestRevision++
                currentEpisodeId = ep.groupId
                loopMode = playback.activeId == ep.groupId && playback.repeat
                scope.launch { startOrToggleEpisode(ep, forceStart = true) }
            } else {
                scope.launch { startOrToggleEpisode(ep, forceStart = false) }
            }
        },
        onOpenReview = { ep -> reviewEpisode = ep },
        onDismissReview = { reviewEpisode = null },
        onSaveReview = { ep, rating, comment ->
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        store.saveRadioReview(ep.groupId, rating, comment)
                    }
                    reloadEpisodes(initial = false)
                }.onSuccess {
                    reviewEpisode = null
                    haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                    showToast("已保存评价")
                }.onFailure {
                    showToast(it.message ?: "保存失败", ToastType.Error)
                }
            }
        },
        onRequestDeleteEpisode = { ep -> deleteCandidate = ep },
        onDismissDeleteDialog = { deleteCandidate = null },
        onConfirmDeleteEpisode = { ep ->
            scope.launch {
                runCatching {
                    playbackMutex.withLock {
                        MusicPlayerService.stop(context, "$RADIO_OWNER_PREFIX${ep.groupId}")
                        withContext(Dispatchers.IO) { store.deleteEpisode(ep.groupId) }
                    }
                    if (currentEpisodeId == ep.groupId) {
                        currentEpisodeId = null
                        showPlayerSheet = false
                        hasEnded = false
                    }
                    deleteCandidate = null
                    playback = readRadioPlaybackSnapshot()
                    reloadEpisodes(initial = false)
                }.onSuccess {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    showToast("已删除节目")
                }.onFailure {
                    showToast(it.message ?: "删除失败", ToastType.Error)
                }
            }
        },
    )
}

@Composable
private fun RadioStudioContent(
    selectedProgram: RadioProgram,
    episodes: List<RadioEpisodeItem>,
    currentEpisode: RadioEpisodeItem?,
    currentSegmentDurationsMs: List<Int>,
    playback: RadioPlaybackSnapshot,
    hasEnded: Boolean,
    isPlayBusy: Boolean,
    loopMode: Boolean,
    playbackSpeed: Float,
    backgroundVolume: Float,
    showPlayerSheet: Boolean,
    showSpeedSheet: Boolean,
    showTimerSheet: Boolean,
    showBackgroundSheet: Boolean,
    reviewEpisode: RadioEpisodeItem?,
    deleteCandidate: RadioEpisodeItem?,
    melodyOptions: List<RadioMelodyOption>,
    loadingMelodies: Boolean,
    songQuery: String,
    songResults: List<RadioSongOption>,
    searchingSongs: Boolean,
    hasSearchedSongs: Boolean,
    onBack: () -> Unit,
    onSelectProgram: (RadioProgram) -> Unit,
    onOpenPlayerSheet: () -> Unit,
    onDismissPlayerSheet: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeekTo: (Int) -> Unit,
    onToggleLoop: () -> Unit,
    onOpenSpeedSheet: () -> Unit,
    onDismissSpeedSheet: () -> Unit,
    onChangeSpeed: (Float) -> Unit,
    onOpenTimerSheet: () -> Unit,
    onDismissTimerSheet: () -> Unit,
    onSelectTimer: (Int) -> Unit,
    onOpenBackgroundSheet: () -> Unit,
    onDismissBackgroundSheet: () -> Unit,
    onSelectBackgroundSource: (BackgroundSourceType) -> Unit,
    onSongQueryChange: (String) -> Unit,
    onSearchSongs: () -> Unit,
    onPickNeteaseSong: (RadioSongOption) -> Unit,
    onPickMelody: (RadioMelodyOption) -> Unit,
    onChangeBackgroundVolume: (Float) -> Unit,
    onSelectEpisode: (RadioEpisodeItem) -> Unit,
    onToggleEpisodePlay: (RadioEpisodeItem) -> Unit,
    onOpenReview: (RadioEpisodeItem) -> Unit,
    onDismissReview: () -> Unit,
    onSaveReview: (RadioEpisodeItem, Int, String) -> Unit,
    onRequestDeleteEpisode: (RadioEpisodeItem) -> Unit,
    onDismissDeleteDialog: () -> Unit,
    onConfirmDeleteEpisode: (RadioEpisodeItem) -> Unit,
) {
    val systemDark = LocalDarkMode.current
    val baseScheme = MaterialTheme.colorScheme
    val forceNightDark = selectedProgram == RadioProgram.SLEEP
    val effectiveDark = forceNightDark || systemDark
    val nightColorScheme = remember {
        darkColorScheme(
            primary = Color(0xFFCBB6FF),
            secondary = Color(0xFFF3B8D8),
            tertiary = Color(0xFFFFD89B),
            background = Color(0xFF0E1022),
            surface = Color(0xFF0E1022),
            surfaceContainerLow = Color(0xFF171A32),
            surfaceContainerLowest = Color(0xFF0B0D1D),
            onBackground = Color(0xFFF5F0FF),
            onSurface = Color(0xFFF5F0FF),
            onSurfaceVariant = Color(0xFFB5AECE),
            outlineVariant = Color(0xFF4B456A),
        )
    }
    val targetScheme = if (forceNightDark) nightColorScheme else baseScheme
    val colorSpec = tween<Color>(durationMillis = 340, easing = FastOutSlowInEasing)
    val animPrimary by animateColorAsState(targetScheme.primary, colorSpec, label = "radioPrimary")
    val animSecondary by animateColorAsState(targetScheme.secondary, colorSpec, label = "radioSecondary")
    val animTertiary by animateColorAsState(targetScheme.tertiary, colorSpec, label = "radioTertiary")
    val animBackground by animateColorAsState(targetScheme.background, colorSpec, label = "radioBg")
    val animSurface by animateColorAsState(targetScheme.surface, colorSpec, label = "radioSurface")
    val animSurfaceLow by animateColorAsState(targetScheme.surfaceContainerLow, colorSpec, label = "radioSurfaceLow")
    val animSurfaceLowest by animateColorAsState(targetScheme.surfaceContainerLowest, colorSpec, label = "radioSurfaceLowest")
    val animOnBackground by animateColorAsState(targetScheme.onBackground, colorSpec, label = "radioOnBg")
    val animOnSurface by animateColorAsState(targetScheme.onSurface, colorSpec, label = "radioOnSurface")
    val animOnSurfaceVariant by animateColorAsState(targetScheme.onSurfaceVariant, colorSpec, label = "radioOnSurfaceVar")
    val animOutlineVariant by animateColorAsState(targetScheme.outlineVariant, colorSpec, label = "radioOutlineVar")

    val animatedScheme = remember(
        targetScheme,
        animPrimary,
        animSecondary,
        animTertiary,
        animBackground,
        animSurface,
        animSurfaceLow,
        animSurfaceLowest,
        animOnBackground,
        animOnSurface,
        animOnSurfaceVariant,
        animOutlineVariant,
    ) {
        targetScheme.copy(
            primary = animPrimary,
            secondary = animSecondary,
            tertiary = animTertiary,
            background = animBackground,
            surface = animSurface,
            surfaceContainerLow = animSurfaceLow,
            surfaceContainerLowest = animSurfaceLowest,
            onBackground = animOnBackground,
            onSurface = animOnSurface,
            onSurfaceVariant = animOnSurfaceVariant,
            outlineVariant = animOutlineVariant,
        )
    }
    val animatedTokens = remember(animatedScheme, effectiveDark) {
        deriveChatUiTokens(animatedScheme, effectiveDark)
    }

    CompositionLocalProvider(
        LocalDarkMode provides effectiveDark,
        LocalChatUiTokens provides animatedTokens,
    ) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = MaterialTheme.typography,
            shapes = MaterialTheme.shapes,
        ) {
            val isDark = LocalDarkMode.current
            val isCurrentActive = currentEpisode != null && playback.activeId == currentEpisode.groupId
            val isPlaying = isCurrentActive && playback.state in setOf("playing", "buffering")
            val isBuffering = isCurrentActive && playback.state == "buffering"
            val isPaused = isCurrentActive && playback.state == "paused"
            val timerRemainingSec = if (isCurrentActive) {
                ((playback.timerRemainingMs + 999L) / 1000L).toInt().coerceAtLeast(0)
            } else 0

            val visibleEpisodes = remember(episodes, selectedProgram) {
                episodes.filter { it.program == selectedProgram }
            }

    FrostedPageScaffold(
        topBarReservedHeight = 64.dp,
        bottomBarReservedHeight = if (currentEpisode != null) 96.dp else 0.dp,
        backdrop = {
            RadioAmbientBackdrop(
                program = selectedProgram,
                isPlaying = isPlaying,
                isDark = isDark,
            )
        },
        topBar = {
            FrostedTopBar(
                onBack = onBack,
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val liveColor = if (isPlaying) {
                            if (isDark) Color(0xFFFFD98A) else MaterialTheme.chatUiTokens.accentHighlight
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                        }
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(liveColor),
                        )
                        Text(
                            text = if (isPlaying) "ON AIR" else "AI 电台",
                            style = MaterialTheme.typography.labelLarge.copy(
                                letterSpacing = if (isPlaying) 1.4.sp else 0.2.sp,
                            ),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                        )
                    }
                },
                actions = {
                    if (timerRemainingSec > 0) {
                        FrostedGlassPill(
                            emphasized = true,
                            useLiveBlur = true,
                            onClick = onOpenTimerSheet,
                            modifier = Modifier.height(36.dp),
                            contentPadding = PaddingValues(horizontal = 11.dp, vertical = 0.dp),
                        ) {
                            Icon(
                                imageVector = HugeIcons.AlarmClock,
                                contentDescription = "睡眠定时",
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = formatRadioTime(timerRemainingSec),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFeatureSettings = "tnum",
                                ),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    } else {
                        FrostedCircleIconButton(
                            icon = HugeIcons.AlarmClock,
                            contentDescription = "睡眠定时",
                            onClick = onOpenTimerSheet,
                            size = 38.dp,
                            iconSize = 18.dp,
                        )
                    }
                },
            )
        },
        bottomBar = {
            val retainedMiniEp = rememberRetainedState(currentEpisode)
            AnimatedVisibility(
                visible = currentEpisode != null && !showPlayerSheet,
                enter = slideInVertically(
                    initialOffsetY = { it / 2 },
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 380f),
                ) + fadeIn(tween(180)),
                exit = slideOutVertically(
                    targetOffsetY = { it / 2 },
                    animationSpec = tween(160),
                ) + fadeOut(tween(140)),
            ) {
                if (retainedMiniEp != null) {
                    RadioMiniPlayerBar(
                        episode = retainedMiniEp,
                        playback = playback,
                        isCurrentActive = isCurrentActive,
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                        isPlayBusy = isPlayBusy,
                        onTogglePlay = onTogglePlay,
                        onExpand = onOpenPlayerSheet,
                    )
                }
            }
        },
        overlay = { overlayHazeState ->
            val retainedPlayerEp = rememberRetainedState(currentEpisode)
            RadioNowPlayingOverlay(
                visible = showPlayerSheet && retainedPlayerEp != null,
                overlayHazeState = overlayHazeState,
                episode = retainedPlayerEp,
                segmentDurationsMs = if (retainedPlayerEp?.groupId == currentEpisode?.groupId) {
                    currentSegmentDurationsMs
                } else emptyList(),
                playback = playback,
                isCurrentActive = isCurrentActive,
                isPlaying = isPlaying,
                isBuffering = isBuffering,
                isPaused = isPaused,
                hasEnded = hasEnded,
                isPlayBusy = isPlayBusy,
                loopMode = loopMode,
                playbackSpeed = playbackSpeed,
                timerRemainingSec = timerRemainingSec,
                onDismiss = onDismissPlayerSheet,
                onTogglePlay = onTogglePlay,
                onSeekTo = onSeekTo,
                onToggleLoop = onToggleLoop,
                onOpenSpeedSheet = onOpenSpeedSheet,
                onOpenTimerSheet = onOpenTimerSheet,
                onOpenBackgroundSheet = onOpenBackgroundSheet,
                onOpenReview = { retainedPlayerEp?.let(onOpenReview) },
            )

            RadioSpeedSheet(
                visible = showSpeedSheet,
                overlayHazeState = overlayHazeState,
                speed = playbackSpeed,
                onChangeSpeed = onChangeSpeed,
                onDismiss = onDismissSpeedSheet,
            )

            RadioTimerSheet(
                visible = showTimerSheet,
                overlayHazeState = overlayHazeState,
                activeSeconds = if (timerRemainingSec > 0) playback.timerSeconds else 0,
                remainingSeconds = timerRemainingSec,
                onSelectTimer = onSelectTimer,
                onDismiss = onDismissTimerSheet,
            )

            val retainedEpisodeForBg = rememberRetainedState(currentEpisode)
            RadioBackgroundSheet(
                visible = showBackgroundSheet && retainedEpisodeForBg != null,
                overlayHazeState = overlayHazeState,
                episode = retainedEpisodeForBg,
                volume = backgroundVolume,
                melodyOptions = melodyOptions,
                loadingMelodies = loadingMelodies,
                songQuery = songQuery,
                songResults = songResults,
                searchingSongs = searchingSongs,
                hasSearchedSongs = hasSearchedSongs,
                onSelectSource = onSelectBackgroundSource,
                onSongQueryChange = onSongQueryChange,
                onSearchSongs = onSearchSongs,
                onPickSong = onPickNeteaseSong,
                onPickMelody = onPickMelody,
                onVolumeChange = onChangeBackgroundVolume,
                onDismiss = onDismissBackgroundSheet,
            )

            val retainedReviewEp = rememberRetainedState(reviewEpisode)
            RadioReviewSheet(
                visible = reviewEpisode != null,
                overlayHazeState = overlayHazeState,
                episode = retainedReviewEp,
                onSave = { rating, comment ->
                    retainedReviewEp?.let { onSaveReview(it, rating, comment) }
                },
                onDismiss = onDismissReview,
            )

            val retainedDeleteEp = rememberRetainedState(deleteCandidate)
            FrostedOverlayDialog(
                visible = deleteCandidate != null,
                overlayHazeState = overlayHazeState,
                onDismissRequest = onDismissDeleteDialog,
            ) {
                Text(
                    text = "删除这期节目？",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "将同时删除《${retainedDeleteEp?.title.orEmpty()}》的本机音频、主持稿与评价记录。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FrostedGlassButton(
                        text = "取消",
                        tone = FrostedButtonTone.Neutral,
                        onClick = onDismissDeleteDialog,
                        modifier = Modifier.weight(1f),
                    )
                    FrostedGlassButton(
                        text = "确认删除",
                        tone = FrostedButtonTone.Destructive,
                        onClick = { retainedDeleteEp?.let(onConfirmDeleteEpisode) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
    ) { contentPadding ->
        val tokens = MaterialTheme.chatUiTokens
        val playingEpisodeId = playback.activeId.takeIf { playback.state in setOf("playing", "buffering") }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = contentPadding.calculateTopPadding()),
        ) {
            // 1. 置顶不动：无框开放式拟物 FM 调频天幕
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 4.dp),
            ) {
                OpenFmTunerHeader(
                    selectedProgram = selectedProgram,
                    isPlaying = isPlaying,
                    onSelectProgram = onSelectProgram,
                )
            }

            // 柔和渐隐分隔线
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp)
                    .padding(top = 12.dp, bottom = 2.dp)
                    .height(0.7.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                tokens.hairlineDivider.copy(alpha = if (isDark) 0.9f else 0.75f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )

            // 2. 独立滚动：播客/博客杂志单集流（顶部柔和渐隐滑入调频盘下方）
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        val fadeTop = 14.dp.toPx()
                        if (size.height > fadeTop) {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    (fadeTop / size.height).coerceIn(0.01f, 0.15f) to Color.Black,
                                    1f to Color.Black,
                                ),
                                blendMode = BlendMode.DstIn,
                            )
                        }
                    },
                contentPadding = PaddingValues(
                    top = 10.dp,
                    bottom = contentPadding.calculateBottomPadding() + 20.dp,
                    start = 22.dp,
                    end = 22.dp,
                ),
            ) {
                if (visibleEpisodes.isEmpty()) {
                    item(key = "empty_episodes") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp, horizontal = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = HugeIcons.Radio01,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.size(28.dp),
                            )
                            Text(
                                text = "「${selectedProgram.label}」还没有节目",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                            )
                            Text(
                                text = "在聊天里让 AI 为你录制一期吧",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                } else {
                    item(key = "feed_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${selectedProgram.label} · ${visibleEpisodes.size} 期",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFeatureSettings = "tnum",
                                    letterSpacing = 0.3.sp,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                            )
                        }
                    }

                    itemsIndexed(
                        items = visibleEpisodes,
                        key = { _, ep -> ep.groupId },
                    ) { index, ep ->
                        val isSelected = ep.groupId == currentEpisode?.groupId
                        val isEpPlaying = ep.groupId == playingEpisodeId
                        RadioSwipeDeleteRow(
                            onDelete = { onRequestDeleteEpisode(ep) },
                        ) { isRevealed, closeMenu ->
                            RadioPodcastEpisodeRow(
                                episode = ep,
                                isSelected = isSelected,
                                isPlaying = isEpPlaying,
                                onClick = {
                                    if (isRevealed) closeMenu() else onSelectEpisode(ep)
                                },
                                onTogglePlay = {
                                    if (isRevealed) closeMenu() else onToggleEpisodePlay(ep)
                                },
                            )
                        }
                        if (index < visibleEpisodes.lastIndex) {
                            HorizontalDivider(
                                thickness = 0.55.dp,
                                color = tokens.hairlineDivider.copy(alpha = if (isDark) 0.65f else 0.55f),
                            )
                        }
                    }
                }
            }
        }
    }
        }
    }
}

private data class StarSeed(
    val xFraction: Float,
    val yFraction: Float,
    val radiusDp: Float,
    val phaseOffset: Float,
    val driftX: Float,
    val driftY: Float,
    val tintIndex: Int,
)

private data class DustStarSeed(
    val xFraction: Float,
    val yFraction: Float,
    val radiusDp: Float,
    val phaseOffset: Float,
)

private val NIGHT_DUST_SEEDS = listOf(
    DustStarSeed(0.06f, 0.08f, 1.3f, 0.10f),
    DustStarSeed(0.18f, 0.19f, 1.1f, 0.42f),
    DustStarSeed(0.31f, 0.10f, 1.5f, 0.77f),
    DustStarSeed(0.54f, 0.09f, 1.2f, 0.25f),
    DustStarSeed(0.66f, 0.16f, 1.4f, 0.61f),
    DustStarSeed(0.94f, 0.19f, 1.2f, 0.88f),
    DustStarSeed(0.05f, 0.31f, 1.1f, 0.33f),
    DustStarSeed(0.41f, 0.29f, 1.5f, 0.92f),
    DustStarSeed(0.59f, 0.35f, 1.2f, 0.17f),
    DustStarSeed(0.79f, 0.32f, 1.3f, 0.54f),
    DustStarSeed(0.21f, 0.48f, 1.4f, 0.68f),
    DustStarSeed(0.48f, 0.44f, 1.1f, 0.06f),
    DustStarSeed(0.93f, 0.51f, 1.5f, 0.49f),
    DustStarSeed(0.12f, 0.58f, 1.2f, 0.81f),
    DustStarSeed(0.36f, 0.62f, 1.3f, 0.29f),
    DustStarSeed(0.74f, 0.60f, 1.1f, 0.72f),
    DustStarSeed(0.85f, 0.72f, 1.4f, 0.14f),
    DustStarSeed(0.17f, 0.76f, 1.2f, 0.58f),
    DustStarSeed(0.44f, 0.79f, 1.5f, 0.95f),
    DustStarSeed(0.63f, 0.83f, 1.2f, 0.37f),
    DustStarSeed(0.29f, 0.91f, 1.3f, 0.64f),
    DustStarSeed(0.71f, 0.92f, 1.1f, 0.21f),
)

private val NIGHT_STAR_SEEDS = listOf(
    StarSeed(0.09f, 0.13f, 6.2f, 0.00f, 5f, -9f, 0),
    StarSeed(0.25f, 0.23f, 7.2f, 0.22f, 4f, -10f, 1),
    StarSeed(0.47f, 0.14f, 4.4f, 0.48f, 3f, -6f, 2),
    StarSeed(0.89f, 0.11f, 4.8f, 0.15f, -4f, -7f, 1),
    StarSeed(0.14f, 0.42f, 4.6f, 0.72f, 4f, -7f, 2),
    StarSeed(0.87f, 0.39f, 6.6f, 0.55f, -6f, -9f, 0),
    StarSeed(0.67f, 0.54f, 5.4f, 0.85f, 4f, -7f, 0),
    StarSeed(0.08f, 0.69f, 6.0f, 0.42f, 5f, -8f, 3),
    StarSeed(0.22f, 0.83f, 5.2f, 0.12f, 4f, -7f, 0),
    StarSeed(0.81f, 0.79f, 6.4f, 0.28f, -5f, -8f, 1),
)

/**
 * 随栏目柔和切换的电台环境光影底布：
 * - 严格尊重全局浅色/深色模式
 * - 晚安电台叠加流畅的 Canvas 闪烁星空与呼吸渐层弯月（全部在 Draw 阶段完成，零重组）
 */
@Composable
private fun RadioAmbientBackdrop(
    program: RadioProgram,
    isPlaying: Boolean,
    isDark: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val nightAlpha by animateFloatAsState(
        targetValue = if (program == RadioProgram.SLEEP) 1f else 0f,
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "nightSkyAlpha",
    )
    val primaryGlow by animateColorAsState(
        targetValue = when (program) {
            RadioProgram.SLEEP -> if (isDark) Color(0xFF4C3C82) else Color(0xFFCBB8EE)
            RadioProgram.TRUTH -> if (isDark) Color(0xFF6B4C3B) else Color(0xFFF2D2B6)
            RadioProgram.CHECK -> if (isDark) Color(0xFF28595B) else Color(0xFFB5DFD8)
        },
        animationSpec = tween(420),
        label = "radioPrimaryGlow",
    )
    val secondaryGlow by animateColorAsState(
        targetValue = when (program) {
            RadioProgram.SLEEP -> if (isDark) Color(0xFF2B3568) else Color(0xFFF6D9E8)
            RadioProgram.TRUTH -> if (isDark) Color(0xFF3E345C) else Color(0xFFE7DAF2)
            RadioProgram.CHECK -> if (isDark) Color(0xFF2A4260) else Color(0xFFD5E6F6)
        },
        animationSpec = tween(420),
        label = "radioSecondaryGlow",
    )

    val infinite = rememberInfiniteTransition(label = "nightSkyMotion")
    val skyPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isPlaying) 7600 else 10400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "skyPhase",
    )

    val baseColor = colors.background
    val midSurface = colors.surfaceContainerLow

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // 1. 柔和主题底色与频道光晕
            if (baseColor.alpha > 0f) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(baseColor, midSurface, baseColor),
                    ),
                )
            }
            val topAlpha = if (isDark) 0.42f else 0.34f
            val bottomAlpha = if (isDark) 0.32f else 0.28f
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(primaryGlow.copy(alpha = topAlpha), Color.Transparent),
                    center = Offset(size.width * 0.84f, size.height * 0.12f),
                    radius = size.maxDimension * 0.65f,
                ),
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(secondaryGlow.copy(alpha = bottomAlpha), Color.Transparent),
                    center = Offset(size.width * 0.14f, size.height * 0.78f),
                    radius = size.maxDimension * 0.68f,
                ),
            )

            // 2. 晚安电台：远景星尘微点 + 近景动态闪烁四角星 + 呼吸弯月
            if (nightAlpha > 0.01f) {
                NIGHT_DUST_SEEDS.forEach { dust ->
                    val dWave = ((sin((skyPhase + dust.phaseOffset) * 2.0 * PI) + 1.0) * 0.5).toFloat()
                    val dAlpha = (0.16f + dWave * 0.46f) * nightAlpha
                    drawCircle(
                        color = Color(0xFFEDE6FF).copy(alpha = dAlpha),
                        radius = dust.radiusDp.dp.toPx(),
                        center = Offset(size.width * dust.xFraction, size.height * dust.yFraction),
                    )
                }

                val starColors = listOf(Color(0xFFFFE6A8), Color(0xFFD6C4FF), Color(0xFFFFFFFF), Color(0xFFFAC6E0))
                val baseStarOpacity = 0.96f

                NIGHT_STAR_SEEDS.forEach { seed ->
                    val angle = (skyPhase + seed.phaseOffset) * 2.0 * PI
                    val wave = ((sin(angle) + 1.0) * 0.5).toFloat()
                    val alpha = (0.28f + wave * 0.72f) * baseStarOpacity * nightAlpha
                    val cx = size.width * seed.xFraction + seed.driftX.dp.toPx() * (wave - 0.5f)
                    val cy = size.height * seed.yFraction + seed.driftY.dp.toPx() * wave
                    val r = seed.radiusDp.dp.toPx() * (0.85f + wave * 0.45f)
                    val color = starColors[seed.tintIndex % starColors.size]

                    // 柔和星晕，让星光穿透磨砂玻璃更有氛围感
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(color.copy(alpha = alpha * 0.42f), Color.Transparent),
                            center = Offset(cx, cy),
                            radius = r * 2.6f,
                        ),
                        radius = r * 2.6f,
                        center = Offset(cx, cy),
                    )
                    rotate(degrees = wave * 24f - 12f, pivot = Offset(cx, cy)) {
                        drawFourPointStar(
                            center = Offset(cx, cy),
                            radius = r,
                            color = color.copy(alpha = alpha),
                        )
                    }
                }

                // 背景右上角柔光呼吸弯月（不占排版空间，透过清透玻璃自然显现）
                val moonWave = ((sin(skyPhase * 2.0 * PI) + 1.0) * 0.5).toFloat()
                val moonCenter = Offset(
                    x = size.width * 0.82f,
                    y = size.height * 0.14f - (if (isPlaying) 6.dp.toPx() else 3.dp.toPx()) * moonWave,
                )
                val moonRadius = 30.dp.toPx()
                val haloRadius = moonRadius * (2.5f + moonWave * (if (isPlaying) 0.55f else 0.25f))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFFDF8A).copy(alpha = (if (isPlaying) 0.36f else 0.26f) * nightAlpha),
                            Color(0xFFCDB9FF).copy(alpha = 0.12f * nightAlpha),
                            Color.Transparent,
                        ),
                        center = moonCenter,
                        radius = haloRadius,
                    ),
                    radius = haloRadius,
                    center = moonCenter,
                )
                drawCrescentMoon(
                    center = moonCenter,
                    radius = moonRadius,
                    alpha = 0.95f * nightAlpha,
                    isDark = true,
                )
            }
        }
    }
}

private fun DrawScope.drawFourPointStar(
    center: Offset,
    radius: Float,
    color: Color,
) {
    val inner = radius * 0.22f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x + inner, center.y - inner, center.x + radius, center.y)
        quadraticTo(center.x + inner, center.y + inner, center.x, center.y + radius)
        quadraticTo(center.x - inner, center.y + inner, center.x - radius, center.y)
        quadraticTo(center.x - inner, center.y - inner, center.x, center.y - radius)
        close()
    }
    drawPath(path = path, color = color)
}

private fun DrawScope.drawCrescentMoon(
    center: Offset,
    radius: Float,
    alpha: Float,
    isDark: Boolean,
) {
    val moonPath = Path().apply {
        // 用两段弧构造新月轮廓，纯矢量、不依赖离屏混合
        val topX = center.x + radius * 0.22f
        val topY = center.y - radius * 0.92f
        val bottomX = center.x + radius * 0.78f
        val bottomY = center.y + radius * 0.54f
        moveTo(topX, topY)
        cubicTo(
            center.x - radius * 1.15f,
            center.y - radius * 0.78f,
            center.x - radius * 1.05f,
            center.y + radius * 1.08f,
            bottomX,
            bottomY,
        )
        cubicTo(
            center.x - radius * 0.12f,
            center.y + radius * 0.62f,
            center.x - radius * 0.34f,
            center.y - radius * 0.36f,
            topX,
            topY,
        )
        close()
    }
    val moonBrush = Brush.linearGradient(
        colors = if (isDark) {
            listOf(
                Color(0xFFFFF7D1).copy(alpha = alpha),
                Color(0xFFFFD66B).copy(alpha = alpha),
                Color(0xFFF09A43).copy(alpha = alpha),
            )
        } else {
            listOf(
                Color(0xFFF6D27B).copy(alpha = alpha),
                Color(0xFFE0A44B).copy(alpha = alpha),
                Color(0xFFC47F35).copy(alpha = alpha),
            )
        },
        start = Offset(center.x - radius, center.y - radius),
        end = Offset(center.x + radius, center.y + radius),
    )
    drawPath(path = moonPath, brush = moonBrush)
}

/**
 * 顶部置顶的无框拟物开放式 FM 调频天幕：
 * - 真实 FM 85.0–107.0 MHz 精确刻度（每 0.5 MHz 一格，88/92/96/100/104 按精确坐标对齐）
 * - 每个电台频点（88.6 / 96.4 / 104.2）仅绘制一根专属基准刻度与微光圆点，绝不出现重复竖线
 * - 仿博朗/经典台式收音机的双层凹槽滑轨 + 立体调频滑块 + 带投影玻璃指针 + 锁定指示灯（无笨重外框）
 * - 支持手指 1:1 拖拽调频（越界橡皮筋阻尼 + 过刻度触感震动 + 速度投影弹簧吸附）与直接点击切台
 */
@Composable
private fun OpenFmTunerHeader(
    selectedProgram: RadioProgram,
    isPlaying: Boolean,
    onSelectProgram: (RadioProgram) -> Unit,
) {
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val dialAnim = remember { Animatable(selectedProgram.dialPosition) }
    var isDragging by remember { mutableStateOf(false) }
    var dialWidthPx by remember { mutableIntStateOf(0) }

    LaunchedEffect(selectedProgram, isDragging) {
        if (!isDragging) {
            dialAnim.animateTo(
                targetValue = selectedProgram.dialPosition,
                animationSpec = spring(dampingRatio = 0.76f, stiffness = 320f),
            )
        }
    }

    val liveFraction = dialAnim.value.coerceIn(0f, 1f)
    val liveFrequency = dialFractionToFrequency(liveFraction)
    val previewProgram = if (isDragging) nearestRadioProgram(liveFraction) else selectedProgram
    val isSignalLocked = kotlin.math.abs(liveFraction - previewProgram.dialPosition) < 0.022f
    val needleColor = if (isDark) Color(0xFFFF884D) else Color(0xFFD94E24)
    val warmLampColor = if (isDark) Color(0xFFFFD685) else Color(0xFFE07A3A)
    val accentText = if (isDark) Color(0xFFFFD98A) else tokens.accentHighlight

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        // 顶部大字号频点 + 信号锁定灯 & 频道名
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = String.format(Locale.ROOT, "%.1f", liveFrequency),
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 38.sp,
                        lineHeight = 40.sp,
                        letterSpacing = (-1.4).sp,
                        fontFeatureSettings = "tnum",
                    ),
                    fontWeight = FontWeight.Light,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "FM · MHz",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 1.1.sp,
                    ),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(bottom = 6.dp),
            ) {
                // 经典收音机 TUNED 信号锁定微光指示灯
                val ledAlpha by animateFloatAsState(
                    targetValue = if (isSignalLocked) 1f else 0.22f,
                    animationSpec = tween(160),
                    label = "fmTunedLed",
                )
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .graphicsLayer { alpha = ledAlpha }
                        .clip(CircleShape)
                        .background(needleColor),
                )
                AnimatedContent(
                    targetState = previewProgram.label,
                    transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
                    label = "openTunerStationName",
                ) { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = accentText,
                    )
                }
            }
        }

        AnimatedContent(
            targetState = previewProgram.tagline,
            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) },
            label = "openTunerTagline",
        ) { tagline ->
            Text(
                text = tagline,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.74f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.height(10.dp))

        // 按真实 FM 频率坐标（88 / 92 / 96 / 100 / 104）精确排布的刻度数字
        val scaleFreqs = remember { listOf(88, 92, 96, 100, 104) }
        val padXDp = 6.dp
        val padXPx = with(density) { padXDp.toPx() }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp),
        ) {
            if (dialWidthPx > 0) {
                val usableW = (dialWidthPx - padXPx * 2f).coerceAtLeast(1f)
                val halfLabelPx = with(density) { 14.dp.toPx() }
                scaleFreqs.forEach { freq ->
                    val frac = frequencyToDialFraction(freq.toFloat())
                    val centerPx = padXPx + usableW * frac
                    Text(
                        text = "$freq",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontFeatureSettings = "tnum",
                            letterSpacing = 0.3.sp,
                        ),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.52f),
                        modifier = Modifier
                            .width(28.dp)
                            .offset { IntOffset((centerPx - halfLabelPx).roundToInt(), 0) },
                    )
                }
            }
        }

        // 无框拟物 FM 调频刻度尺（44 格 0.5 MHz 均匀底层刻度 + 3 枚精确单线电台标 + 立体滑块指针）
        val latestOnSelect by rememberUpdatedState(onSelectProgram)
        val minorTickColor = if (isDark) Color(0xFFE6DEFF).copy(alpha = 0.20f) else Color(0xFF3A312B).copy(alpha = 0.18f)
        val midTickColor = if (isDark) Color(0xFFE6DEFF).copy(alpha = 0.38f) else Color(0xFF3A312B).copy(alpha = 0.34f)
        val majorTickColor = if (isDark) Color(0xFFE6DEFF).copy(alpha = 0.62f) else Color(0xFF3A312B).copy(alpha = 0.54f)
        val grooveDark = if (isDark) Color.Black.copy(alpha = 0.52f) else Color(0xFF2B221C).copy(alpha = 0.22f)
        val grooveLight = if (isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.80f)
        val carriageTop = if (isDark) Color(0xFF47495E) else Color(0xFFFAF6F1)
        val carriageBottom = if (isDark) Color(0xFF232536) else Color(0xFFDCD3C8)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .onSizeChanged { dialWidthPx = it.width }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        val velocityTracker = VelocityTracker()
                        var lastDetent = (dialAnim.value * 44f).roundToInt()
                        var dragged = false

                        val touchFraction = (down.position.x / width).coerceIn(0.05f, 0.95f)
                        val dragStart = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ ->
                            dragged = true
                            isDragging = true
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val frac = (change.position.x / width).coerceIn(0.04f, 0.96f)
                            scope.launch {
                                dialAnim.stop()
                                dialAnim.snapTo(frac)
                            }
                        }

                        if (dragStart != null) {
                            horizontalDrag(dragStart.id) { change ->
                                change.consume()
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                val raw = change.position.x / width
                                val bounded = when {
                                    raw < 0.04f -> 0.04f + (raw - 0.04f) * 0.22f
                                    raw > 0.96f -> 0.96f + (raw - 0.96f) * 0.22f
                                    else -> raw
                                }.coerceIn(0.01f, 0.99f)
                                val detent = (bounded * 44f).roundToInt()
                                if (detent != lastDetent) {
                                    lastDetent = detent
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                scope.launch { dialAnim.snapTo(bounded) }
                            }
                            val vx = velocityTracker.calculateVelocity().x
                            val projected = (dialAnim.value + (vx / width) * 0.14f).coerceIn(0.04f, 0.96f)
                            val target = nearestRadioProgram(projected)
                            isDragging = false
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            latestOnSelect(target)
                            scope.launch {
                                dialAnim.animateTo(
                                    targetValue = target.dialPosition,
                                    animationSpec = spring(dampingRatio = 0.76f, stiffness = 340f),
                                )
                            }
                        } else if (!dragged) {
                            val target = nearestRadioProgram(touchFraction)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            latestOnSelect(target)
                            scope.launch {
                                dialAnim.animateTo(
                                    targetValue = target.dialPosition,
                                    animationSpec = spring(dampingRatio = 0.76f, stiffness = 340f),
                                )
                            }
                        }
                    }
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val padX = padXDp.toPx()
                val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                val railY = 8.dp.toPx()
                val baseY = size.height - 6.dp.toPx()
                val tickAreaH = (baseY - railY - 6.dp.toPx()).coerceAtLeast(10f)
                val needleX = padX + usableW * dialAnim.value.coerceIn(0.01f, 0.99f)

                // 1. 游标背后暖钨丝刻度灯柔晕（模拟复古台式收音机局部照亮刻度）
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            warmLampColor.copy(alpha = if (isDark) 0.24f else 0.15f),
                            Color.Transparent,
                        ),
                        center = Offset(needleX, size.height * 0.56f),
                        radius = 54.dp.toPx(),
                    ),
                    radius = 54.dp.toPx(),
                    center = Offset(needleX, size.height * 0.56f),
                )

                // 2. 顶部双层凹槽金属导轨（上阴影 + 下高光，两端渐隐，无外框）
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, grooveDark, grooveDark, Color.Transparent),
                    ),
                    start = Offset(0f, railY),
                    end = Offset(size.width, railY),
                    strokeWidth = 1.4.dp.toPx(),
                )
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, grooveLight, grooveLight, Color.Transparent),
                    ),
                    start = Offset(0f, railY + 1.2.dp.toPx()),
                    end = Offset(size.width, railY + 1.2.dp.toPx()),
                    strokeWidth = 0.9.dp.toPx(),
                )

                // 底部极细基准线（两端渐隐）
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, grooveDark.copy(alpha = grooveDark.alpha * 0.7f), grooveDark.copy(alpha = grooveDark.alpha * 0.7f), Color.Transparent),
                    ),
                    start = Offset(0f, baseY),
                    end = Offset(size.width, baseY),
                    strokeWidth = 0.85.dp.toPx(),
                )

                // 3. 均匀 0.5 MHz 底层刻度（85.0 .. 107.0 MHz，共 44 格，不混入模糊电台判断）
                val steps = 44
                for (i in 0..steps) {
                    val freq = FM_MIN_FREQ + i * 0.5f
                    val frac = i.toFloat() / steps
                    val x = padX + usableW * frac
                    val edgeFade = (minOf(frac, 1f - frac) / 0.10f).coerceIn(0.18f, 1f)
                    val isWhole4 = kotlin.math.abs(freq % 4f) < 0.01f // 88, 92, 96, 100, 104
                    val isWhole2 = kotlin.math.abs(freq % 2f) < 0.01f // 86, 90, 94, 98, 102, 106
                    val h = when {
                        isWhole4 -> tickAreaH * 0.78f
                        isWhole2 -> tickAreaH * 0.52f
                        else -> tickAreaH * 0.28f
                    }
                    val color = when {
                        isWhole4 -> majorTickColor.copy(alpha = majorTickColor.alpha * edgeFade)
                        isWhole2 -> midTickColor.copy(alpha = midTickColor.alpha * edgeFade)
                        else -> minorTickColor.copy(alpha = minorTickColor.alpha * edgeFade)
                    }
                    drawLine(
                        color = color,
                        start = Offset(x, baseY - h),
                        end = Offset(x, baseY),
                        strokeWidth = if (isWhole4) 1.25.dp.toPx() else if (isWhole2) 1.0.dp.toPx() else 0.75.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }

                // 4. 三个电台频点专属单线基准标（每个电台严格只画 1 根！）
                RadioProgram.entries.forEach { prog ->
                    val sx = padX + usableW * prog.dialPosition
                    val isCurrent = prog == previewProgram
                    val markAlpha = if (isCurrent) 0.92f else 0.52f
                    drawLine(
                        color = warmLampColor.copy(alpha = markAlpha),
                        start = Offset(sx, baseY - tickAreaH * 0.92f),
                        end = Offset(sx, baseY),
                        strokeWidth = 1.7.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                    drawCircle(
                        color = warmLampColor.copy(alpha = markAlpha),
                        radius = if (isCurrent) 2.2.dp.toPx() else 1.5.dp.toPx(),
                        center = Offset(sx, baseY + 3.2.dp.toPx()),
                    )
                }

                // 5. 物理立体指针：阴影 + 顶部导轨滑块 + 玻璃感朱红/琥珀细针
                val shadowOffset = 2.dp.toPx()
                drawLine(
                    color = Color.Black.copy(alpha = if (isDark) 0.45f else 0.18f),
                    start = Offset(needleX + shadowOffset, railY + 2.dp.toPx()),
                    end = Offset(needleX + shadowOffset, baseY + 1.dp.toPx()),
                    strokeWidth = 2.4.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                if (isDark || isPlaying) {
                    drawLine(
                        color = needleColor.copy(alpha = if (isDark) 0.30f else 0.16f),
                        start = Offset(needleX, railY + 2.dp.toPx()),
                        end = Offset(needleX, baseY + 1.dp.toPx()),
                        strokeWidth = 6.5.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
                drawLine(
                    color = needleColor,
                    start = Offset(needleX, railY + 1.dp.toPx()),
                    end = Offset(needleX, baseY + 1.dp.toPx()),
                    strokeWidth = 2.2.dp.toPx(),
                    cap = StrokeCap.Round,
                )

                // 骑在凹槽滑轨上的立体金属调频滑块
                val carW = if (isDragging) 13.dp.toPx() else 11.dp.toPx()
                val carH = if (isDragging) 9.5.dp.toPx() else 8.dp.toPx()
                val carLeft = needleX - carW / 2f
                val carTop = railY - carH / 2f + 0.5.dp.toPx()
                val carRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx(), 3.dp.toPx())
                drawRoundRect(
                    color = Color.Black.copy(alpha = if (isDark) 0.48f else 0.20f),
                    topLeft = Offset(carLeft + 0.8.dp.toPx(), carTop + 1.6.dp.toPx()),
                    size = Size(carW, carH),
                    cornerRadius = carRadius,
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(carriageTop, carriageBottom),
                        startY = carTop,
                        endY = carTop + carH,
                    ),
                    topLeft = Offset(carLeft, carTop),
                    size = Size(carW, carH),
                    cornerRadius = carRadius,
                )
                // 滑块中央的红色定位刻线
                drawLine(
                    color = needleColor,
                    start = Offset(needleX, carTop + 1.6.dp.toPx()),
                    end = Offset(needleX, carTop + carH - 1.6.dp.toPx()),
                    strokeWidth = 1.6.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }

        // 刻度下方无框自然文字地标
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            RadioProgram.entries.forEach { prog ->
                val active = prog == previewProgram
                val tint by animateColorAsState(
                    targetValue = if (active) {
                        accentText
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.52f)
                    },
                    animationSpec = tween(180),
                    label = "openStationLandmark",
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                if (prog != selectedProgram) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectProgram(prog)
                                }
                            },
                        )
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = prog.frequency,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontFeatureSettings = "tnum",
                        ),
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        color = tint,
                    )
                    Text(
                        text = prog.shortLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        color = tint,
                    )
                }
            }
        }
    }
}

/**
 * 稿件播放页微光声轨进度条：
 * 摒弃繁复刻度，采用纤细磨砂底轨 + 暖金流光已播轨 + 拖拽微膨胀与暖钨丝柔晕，贴合纯粹读稿氛围
 */
@Composable
private fun RadioProgressBar(
    progress: Float,
    enabled: Boolean,
    onScrub: (Float) -> Unit,
    onScrubFinished: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens
    val haptic = LocalHapticFeedback.current
    var isDragging by remember { mutableStateOf(false) }
    val latestOnScrub by rememberUpdatedState(onScrub)
    val latestOnFinished by rememberUpdatedState(onScrubFinished)
    val dragLift by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 460f),
        label = "progressDragLift",
    )

    val warmLampColor = if (isDark) Color(0xFFFFD685) else Color(0xFFE07A3A)
    val activeAccent = if (isDark) Color(0xFFFFD98A) else tokens.accentHighlight
    val needleDot = if (isDark) Color(0xFFFFF4D6) else Color.White
    val trackInactive = if (isDark) Color.White.copy(alpha = 0.14f) else Color(0xFF3A312B).copy(alpha = 0.10f)
    val activeBrushColors = remember(isDark, activeAccent, warmLampColor) {
        if (isDark) {
            listOf(Color(0xFFCBB6FF).copy(alpha = 0.72f), activeAccent, warmLampColor)
        } else {
            listOf(activeAccent.copy(alpha = 0.72f), activeAccent, warmLampColor)
        }
    }

    Box(
        modifier = modifier
            .height(28.dp)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val width = size.width.toFloat().coerceAtLeast(1f)
                    val padPx = 4.dp.toPx()
                    val usableW = (width - padPx * 2f).coerceAtLeast(1f)
                    var lastFrac = ((down.position.x - padPx) / usableW).coerceIn(0f, 1f)
                    isDragging = true
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    latestOnScrub(lastFrac)
                    horizontalDrag(down.id) { change ->
                        change.consume()
                        lastFrac = ((change.position.x - padPx) / usableW).coerceIn(0f, 1f)
                        latestOnScrub(lastFrac)
                    }
                    isDragging = false
                    latestOnFinished(lastFrac)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val padX = 4.dp.toPx()
            val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
            val clamped = progress.coerceIn(0f, 1f)
            val midY = size.height / 2f
            val trackH = (2.6.dp + 1.6.dp * dragLift).toPx()
            val thumbX = padX + usableW * clamped

            // 1. 游标背后的暖钨丝微光晕（拖拽时柔和舒展）
            if (enabled) {
                val glowRadius = (18.dp + 10.dp * dragLift).toPx()
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            warmLampColor.copy(alpha = (if (isDark) 0.24f else 0.14f) + dragLift * 0.14f),
                            Color.Transparent,
                        ),
                        center = Offset(thumbX, midY),
                        radius = glowRadius,
                    ),
                    radius = glowRadius,
                    center = Offset(thumbX, midY),
                )
            }

            // 2. 纤细底轨
            drawLine(
                color = if (enabled) trackInactive else trackInactive.copy(alpha = 0.5f),
                start = Offset(padX, midY),
                end = Offset(padX + usableW, midY),
                strokeWidth = trackH,
                cap = StrokeCap.Round,
            )

            // 3. 暖金流光已播轨
            if (thumbX - padX > 0.5f) {
                val activeBrush = Brush.horizontalGradient(
                    colors = if (enabled) activeBrushColors else listOf(
                        activeAccent.copy(alpha = 0.30f),
                        activeAccent.copy(alpha = 0.30f),
                    ),
                    startX = padX,
                    endX = padX + usableW,
                )
                if (enabled && isDark) {
                    drawLine(
                        brush = activeBrush,
                        start = Offset(padX, midY),
                        end = Offset(thumbX, midY),
                        strokeWidth = trackH + 3.2.dp.toPx(),
                        cap = StrokeCap.Round,
                        alpha = 0.22f + dragLift * 0.10f,
                    )
                }
                drawLine(
                    brush = activeBrush,
                    start = Offset(padX, midY),
                    end = Offset(thumbX, midY),
                    strokeWidth = trackH,
                    cap = StrokeCap.Round,
                )
            }

            // 4. 极简微光圆珠游标（静止精巧，拖拽轻盈放大）
            if (enabled) {
                val outerR = (4.2.dp + 2.2.dp * dragLift).toPx()
                drawCircle(
                    color = Color.Black.copy(alpha = if (isDark) 0.38f else 0.16f),
                    radius = outerR,
                    center = Offset(thumbX, midY + 1.dp.toPx()),
                )
                drawCircle(
                    color = needleDot,
                    radius = outerR,
                    center = Offset(thumbX, midY),
                )
                drawCircle(
                    color = warmLampColor,
                    radius = outerR * 0.44f,
                    center = Offset(thumbX, midY),
                )
            }
        }
    }
}

@Composable
private fun RadioPlayButton(
    isPlaying: Boolean,
    isBuffering: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    buttonSize: Dp = 52.dp,
    iconSize: Dp = 22.dp,
) {
    val tokens = MaterialTheme.chatUiTokens
    val isDark = LocalDarkMode.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 520f),
        label = "playBtnScale",
    )
    val glowPulse = rememberInfiniteTransition(label = "playGlowPulse")
    val glowPhase by glowPulse.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "playGlowPhase",
    )
    val fillBrush = remember(tokens.accentHighlight, isDark) {
        if (isDark) {
            Brush.linearGradient(
                colors = listOf(Color(0xFFFFE5A8), Color(0xFFF3C6A5)),
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    lerp(tokens.accentHighlight, Color.White, 0.08f),
                    tokens.accentHighlight,
                ),
            )
        }
    }
    val iconTint = if (isDark) Color(0xFF1A1530) else Color.White

    Box(
        modifier = Modifier.size(buttonSize),
        contentAlignment = Alignment.Center,
    ) {
        if (isDark && isPlaying) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        val s = 1.14f + glowPhase * 0.14f
                        scaleX = s
                        scaleY = s
                        alpha = 0.22f + glowPhase * 0.14f
                    }
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0xFFFFE2A1), Color.Transparent),
                        ),
                    ),
            )
        }

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
            shape = CircleShape,
            color = Color.Transparent,
            shadowElevation = if (isDark) 6.dp else 4.dp,
            border = BorderStroke(0.8.dp, Color.White.copy(alpha = if (isDark) 0.42f else 0.62f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(fillBrush)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        enabled = enabled,
                        onClick = onClick,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (isBuffering) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(iconSize * 0.88f),
                        strokeWidth = 2.dp,
                        color = iconTint,
                    )
                } else {
                    AnimatedContent(
                        targetState = isPlaying,
                        transitionSpec = {
                            (fadeIn(tween(140)) + scaleIn(initialScale = 0.85f)) togetherWith
                                (fadeOut(tween(100)) + scaleOut(targetScale = 0.85f))
                        },
                        label = "playPauseIcon",
                    ) { playing ->
                        Icon(
                            imageVector = if (playing) HugeIcons.Pause else HugeIcons.Play,
                            contentDescription = if (playing) "暂停" else "播放",
                            tint = iconTint,
                            modifier = Modifier.size(iconSize),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniAudioWaveBars(
    color: Color,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "waveBars")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavePhase",
    )
    Canvas(modifier = modifier.width(16.dp)) {
        val barWidth = 2.6.dp.toPx()
        val gap = (size.width - barWidth * 3f) / 2f
        val offsets = floatArrayOf(0f, 0.33f, 0.66f)
        offsets.forEachIndexed { idx, shift ->
            val v = ((sin((phase + shift) * 2.0 * PI) + 1.0) * 0.5).toFloat()
            val barHeight = size.height * (0.28f + v * 0.72f)
            val left = idx * (barWidth + gap)
            drawRoundRect(
                color = color,
                topLeft = Offset(left, size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

/**
 * 播客/博客杂志感单集行：无外层玻璃框、无多余按钮框，直接露出 2 行主持稿引子
 */
@Composable
private fun RadioPodcastEpisodeRow(
    episode: RadioEpisodeItem,
    isSelected: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onTogglePlay: () -> Unit,
) {
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens
    val activeAccent = if (isDark) Color(0xFFFFD98A) else tokens.accentHighlight

    val meta = remember(episode.createdAt, episode.durationMs, episode.rating) {
        buildList {
            val date = formatEpisodeDate(episode.createdAt)
            if (date.isNotBlank()) add(date)
            if (episode.durationMs > 0) add(formatRadioTime(episode.durationMs / 1000))
            if (episode.rating > 0) add("★ ${episode.rating}")
        }.joinToString(" · ")
    }
    val excerpt = remember(episode.script) { buildScriptExcerpt(episode.script) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 15.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (meta.isNotBlank()) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum",
                        letterSpacing = 0.2.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = episode.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 15.5.sp,
                    lineHeight = 22.sp,
                    letterSpacing = (-0.2).sp,
                ),
                fontWeight = FontWeight.SemiBold,
                color = if (isSelected) activeAccent else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (excerpt.isNotBlank()) {
                Text(
                    text = excerpt,
                    style = MaterialTheme.typography.bodySmall.copy(
                        lineHeight = 19.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.80f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // 右侧极简无框声波/播放触控点
        Box(
            modifier = Modifier
                .padding(top = 18.dp)
                .size(34.dp)
                .clip(CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onTogglePlay,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (isPlaying) {
                MiniAudioWaveBars(
                    color = activeAccent,
                    modifier = Modifier.height(15.dp),
                )
            } else {
                Icon(
                    imageVector = HugeIcons.Play,
                    contentDescription = "播放",
                    tint = if (isSelected) {
                        activeAccent
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.48f)
                    },
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/**
 * 底部复古收音机微光浮岛迷你播控条：
 * - 与顶部 FM 刻度盘错开纹理，以色彩和光影呼应：暖钨丝柔晕 + 信号呼吸灯与频点徽标 + 极简流光进度丝线
 * - 保持极简纯净，不堆砌额外按钮；轻点或轻扫上拉即展开全屏同步跟读页
 */
@Composable
private fun RadioMiniPlayerBar(
    episode: RadioEpisodeItem,
    playback: RadioPlaybackSnapshot,
    isCurrentActive: Boolean,
    isPlaying: Boolean,
    isBuffering: Boolean,
    isPlayBusy: Boolean,
    onTogglePlay: () -> Unit,
    onExpand: () -> Unit,
) {
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens
    val hazeState = LocalFrostedHazeState.current
    val blurEnabled = shouldEnableFrostedBlur() && hazeState != null
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val totalMs = ((if (isCurrentActive && playback.durationMs > 0) playback.durationMs else episode.durationMs))
        .coerceAtLeast(0)
    val livePosMs = if (isCurrentActive) playback.positionMs.coerceIn(0, totalMs.coerceAtLeast(1)) else 0
    val progress = if (totalMs > 0) (livePosMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) else 0f

    val accent = if (isDark) Color(0xFFFFD98A) else tokens.accentHighlight
    val needleColor = if (isDark) Color(0xFFFF884D) else Color(0xFFD94E24)
    val warmLampColor = if (isDark) Color(0xFFFFD685) else Color(0xFFE07A3A)

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 500f),
        label = "miniPlayerScale",
    )
    val dragOffsetY = remember { Animatable(0f) }
    val latestOnExpand by rememberUpdatedState(onExpand)

    val pulseTransition = rememberInfiniteTransition(label = "miniRadioPulse")
    val lampPulse by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "miniLampPulse",
    )

    val containerBg = if (isDark) Color(0xFF171A32).copy(alpha = if (blurEnabled) 0.60f else 0.92f)
    else Color(0xFFFFFCF8).copy(alpha = if (blurEnabled) 0.66f else 0.94f)
    val borderBrush = remember(isDark) {
        if (isDark) {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFFFE5B4).copy(alpha = 0.24f),
                    Color.White.copy(alpha = 0.08f),
                ),
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.88f),
                    Color(0xFF3C3046).copy(alpha = 0.10f),
                ),
            )
        }
    }
    val cardShape = RoundedCornerShape(24.dp)

    val blurMod = if (blurEnabled) {
        Modifier.hazeEffect(
            state = hazeState,
            style = HazeStyle(
                backgroundColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                tint = HazeTint(containerBg),
                blurRadius = 24.dp,
                fallbackTint = HazeTint(containerBg.copy(alpha = 0.94f)),
            ),
        )
    } else {
        Modifier.background(containerBg)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationY = dragOffsetY.value
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var dragY = 0f
                        var expanded = false
                        verticalDrag(down.id) { change ->
                            val dy = change.positionChange().y
                            dragY += dy
                            if (dragY < 0f) {
                                change.consume()
                                val damped = (dragY * 0.28f).coerceAtLeast(-22f)
                                scope.launch {
                                    dragOffsetY.stop()
                                    dragOffsetY.snapTo(damped)
                                }
                                if (!expanded && dragY < -36f) {
                                    expanded = true
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestOnExpand()
                                }
                            }
                        }
                        if (dragOffsetY.value != 0f) {
                            scope.launch {
                                dragOffsetY.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f),
                                )
                            }
                        }
                    }
                },
            shape = cardShape,
            color = Color.Transparent,
            shadowElevation = if (isDark) 12.dp else 8.dp,
            border = BorderStroke(width = 0.8.dp, brush = borderBrush),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .then(blurMod)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onExpand,
                    ),
            ) {
                // 内部暖钨丝环境微光（播放时温柔呼吸，像床头收音机刻度灯透出的光晕）
                Canvas(modifier = Modifier.matchParentSize()) {
                    val lampAlpha = if (isPlaying) {
                        (if (isDark) 0.18f else 0.10f) + lampPulse * (if (isDark) 0.08f else 0.04f)
                    } else {
                        if (isDark) 0.07f else 0.04f
                    }
                    val glowCenterX = if (progress > 0.02f) {
                        (16.dp.toPx() + (size.width - 32.dp.toPx()) * progress)
                    } else {
                        36.dp.toPx()
                    }
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                warmLampColor.copy(alpha = lampAlpha),
                                Color.Transparent,
                            ),
                            center = Offset(glowCenterX, size.height * 0.88f),
                            radius = size.width * 0.36f,
                        ),
                        radius = size.width * 0.36f,
                        center = Offset(glowCenterX, size.height * 0.88f),
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 7.dp),
                ) {
                    // 顶部极细玻璃上拉微把手（替代生硬箭头，优雅暗示上滑展开读稿）
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(24.dp)
                            .height(2.5.dp)
                            .clip(CircleShape)
                            .background(
                                if (isDark) Color.White.copy(alpha = 0.22f)
                                else Color(0xFF3C3046).copy(alpha = 0.16f),
                            ),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 16.dp, top = 5.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RadioPlayButton(
                            isPlaying = isPlaying,
                            isBuffering = isBuffering,
                            enabled = !isPlayBusy,
                            onClick = onTogglePlay,
                            buttonSize = 40.dp,
                            iconSize = 17.dp,
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = episode.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                // 呼应顶部 TUNED 的信号微光圆点
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .graphicsLayer {
                                            alpha = if (isPlaying) 0.65f + lampPulse * 0.35f else 0.40f
                                        }
                                        .clip(CircleShape)
                                        .background(if (isPlaying) needleColor else MaterialTheme.colorScheme.onSurfaceVariant),
                                )
                                Text(
                                    text = "${episode.program.frequency} FM",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFeatureSettings = "tnum",
                                        letterSpacing = 0.3.sp,
                                    ),
                                    fontWeight = FontWeight.SemiBold,
                                    color = accent.copy(alpha = if (isPlaying) 0.94f else 0.72f),
                                    maxLines = 1,
                                )
                                Text(
                                    text = "·",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.48f),
                                )
                                Text(
                                    text = "${formatRadioTime(livePosMs / 1000)} / ${formatRadioTime(totalMs / 1000)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.76f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    // 底部内嵌极简流光进度丝线（不与顶部 FM 刻度重复，克制留白）
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .height(6.dp),
                    ) {
                        val clamped = progress.coerceIn(0f, 1f)
                        val midY = size.height / 2f
                        val trackColor = if (isDark) {
                            Color.White.copy(alpha = 0.11f)
                        } else {
                            Color(0xFF3A312B).copy(alpha = 0.08f)
                        }
                        drawLine(
                            color = trackColor,
                            start = Offset(0f, midY),
                            end = Offset(size.width, midY),
                            strokeWidth = 1.8.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                        if (clamped > 0.002f) {
                            val endX = size.width * clamped
                            val lineBrush = Brush.horizontalGradient(
                                colors = listOf(accent.copy(alpha = 0.55f), warmLampColor),
                                startX = 0f,
                                endX = endX.coerceAtLeast(1f),
                            )
                            if (isDark) {
                                drawLine(
                                    brush = lineBrush,
                                    start = Offset(0f, midY),
                                    end = Offset(endX, midY),
                                    strokeWidth = 4.2.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    alpha = 0.25f,
                                )
                            }
                            drawLine(
                                brush = lineBrush,
                                start = Offset(0f, midY),
                                end = Offset(endX, midY),
                                strokeWidth = 2.0.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                            // 末端星点微光
                            drawCircle(
                                color = warmLampColor.copy(alpha = if (isDark) 0.42f else 0.26f),
                                radius = 4.2.dp.toPx(),
                                center = Offset(endX, midY),
                            )
                            drawCircle(
                                color = if (isDark) Color(0xFFFFF6DE) else warmLampColor,
                                radius = 1.9.dp.toPx(),
                                center = Offset(endX, midY),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 全屏沉浸播放 & 实时同步跟读页（播到哪里高亮并自动滚动到哪里，点句可跳转，底部完全无框播控）
 */
@Composable
private fun RadioNowPlayingOverlay(
    visible: Boolean,
    overlayHazeState: dev.chrisbanes.haze.HazeState,
    episode: RadioEpisodeItem?,
    segmentDurationsMs: List<Int>,
    playback: RadioPlaybackSnapshot,
    isCurrentActive: Boolean,
    isPlaying: Boolean,
    isBuffering: Boolean,
    isPaused: Boolean,
    hasEnded: Boolean,
    isPlayBusy: Boolean,
    loopMode: Boolean,
    playbackSpeed: Float,
    timerRemainingSec: Int,
    onDismiss: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeekTo: (Int) -> Unit,
    onToggleLoop: () -> Unit,
    onOpenSpeedSheet: () -> Unit,
    onOpenTimerSheet: () -> Unit,
    onOpenBackgroundSheet: () -> Unit,
    onOpenReview: () -> Unit,
) {
    BackHandler(enabled = visible) { onDismiss() }

    AnimatedVisibility(
        visible = visible && episode != null,
        enter = slideInVertically(
            initialOffsetY = { it / 4 },
            animationSpec = spring(dampingRatio = 0.88f, stiffness = 360f),
        ) + fadeIn(tween(220)),
        exit = slideOutVertically(
            targetOffsetY = { it / 4 },
            animationSpec = tween(190, easing = FastOutSlowInEasing),
        ) + fadeOut(tween(160)),
    ) {
        val ep = episode ?: return@AnimatedVisibility
        val isDark = LocalDarkMode.current
        val tokens = MaterialTheme.chatUiTokens
        val haptic = LocalHapticFeedback.current
        val scope = rememberCoroutineScope()
        val blurEnabled = shouldEnableFrostedBlur()
        val activeAccent = if (isDark) Color(0xFFFFD98A) else tokens.accentHighlight

        val totalMs = ((if (isCurrentActive && playback.durationMs > 0) playback.durationMs else ep.durationMs))
            .coerceAtLeast(0)
        val livePosMs = if (isCurrentActive) playback.positionMs.coerceIn(0, totalMs.coerceAtLeast(1)) else 0
        var draggingFraction by remember(ep.groupId) { mutableStateOf<Float?>(null) }
        val displayPosMs = if (draggingFraction != null && totalMs > 0) {
            ((draggingFraction ?: 0f) * totalMs).roundToInt()
        } else {
            livePosMs
        }
        val displayFraction = draggingFraction ?: if (totalMs > 0) {
            (livePosMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
        } else 0f

        val timedLines = remember(ep.groupId, ep.script, totalMs, segmentDurationsMs) {
            buildTimedScriptLines(ep.script, totalMs, segmentDurationsMs)
        }
        val transcriptItems = remember(timedLines, ep.images) {
            buildRadioTranscriptItems(timedLines, ep.images)
        }
        val activeLineIndex = remember(timedLines, displayPosMs, isCurrentActive) {
            if (!isCurrentActive && draggingFraction == null) 0
            else findActiveScriptLineIndex(timedLines, displayPosMs)
        }
        val activeListItemIndex = remember(transcriptItems, activeLineIndex) {
            if (activeLineIndex < 0) -1
            else transcriptItems.indexOfFirst {
                it is RadioTranscriptItem.Line && it.line.index == activeLineIndex
            }
        }
        var previewImageIndex by remember(ep.groupId) { mutableStateOf<Int?>(null) }

        val listState = rememberLazyListState()
        var viewportHeightPx by remember { mutableIntStateOf(0) }
        var lastManualScrollMs by remember(ep.groupId) { mutableLongStateOf(0L) }
        var userDetached by remember(ep.groupId) { mutableStateOf(false) }

        // 仅由用户真实手指拖动触发手动避让（3.5 秒），避免程序自动 animateScrollToItem 误触发
        LaunchedEffect(listState) {
            listState.interactionSource.interactions.collect { interaction ->
                if (interaction is DragInteraction.Start) {
                    lastManualScrollMs = System.currentTimeMillis()
                    userDetached = true
                }
            }
        }

        LaunchedEffect(activeListItemIndex, isPlaying, draggingFraction) {
            if (activeListItemIndex < 0 || transcriptItems.isEmpty()) return@LaunchedEffect
            val now = System.currentTimeMillis()
            val manualRecently = (now - lastManualScrollMs) < 3500L
            if (!manualRecently || draggingFraction != null) {
                userDetached = false
                val targetIndex = activeListItemIndex + 1 // +1 为顶部标题 header
                val centerOffset = -(viewportHeightPx * 0.28f).roundToInt()
                listState.animateScrollToItem(index = targetIndex, scrollOffset = centerOffset)
            }
        }

        val sheetTint = if (isDark) Color(0xFF0E1022).copy(alpha = if (blurEnabled) 0.84f else 0.97f)
        else MaterialTheme.colorScheme.background.copy(alpha = if (blurEnabled) 0.86f else 0.98f)

        val backdropMod = if (blurEnabled) {
            Modifier.hazeEffect(
                state = overlayHazeState,
                style = HazeStyle(
                    backgroundColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    tint = HazeTint(sheetTint),
                    blurRadius = 26.dp,
                    fallbackTint = HazeTint(sheetTint.copy(alpha = 0.97f)),
                ),
            )
        } else {
            Modifier.background(sheetTint)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(backdropMod)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // 顶部极简栏：下拉收起 + 频点 + 睡眠定时
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismiss,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = HugeIcons.ArrowDown01,
                        contentDescription = "收起播放页",
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
                        modifier = Modifier.size(22.dp),
                    )
                }

                Text(
                    text = "FM ${ep.program.frequency} · ${ep.program.label}",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFeatureSettings = "tnum",
                        letterSpacing = 0.6.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                )

                Box(
                    modifier = Modifier
                        .height(40.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onOpenTimerSheet,
                        )
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (timerRemainingSec > 0) {
                        Text(
                            text = formatRadioTime(timerRemainingSec),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            color = activeAccent,
                        )
                    } else {
                        Icon(
                            imageVector = HugeIcons.AlarmClock,
                            contentDescription = "睡眠定时",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }

            // 中部：播客/博客同步跟读区（顶部/底部柔和渐隐遮罩）
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onSizeChanged { viewportHeightPx = it.height },
            ) {
                if (transcriptItems.isEmpty()) {
                    // 无稿件时的安静电台状态
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 28.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = ep.title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = when {
                                isPlaying -> "正在陪你收听"
                                isPaused -> "暂停一下，主持人等你回来"
                                hasEnded -> "本期结束，感谢收听"
                                else -> ep.program.tagline
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                            .drawWithContent {
                                drawContent()
                                val fadeTop = 28.dp.toPx()
                                val fadeBottom = 42.dp.toPx()
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        0f to Color.Transparent,
                                        (fadeTop / size.height).coerceIn(0.01f, 0.25f) to Color.Black,
                                        (1f - fadeBottom / size.height).coerceIn(0.75f, 0.99f) to Color.Black,
                                        1f to Color.Transparent,
                                    ),
                                    blendMode = BlendMode.DstIn,
                                )
                            },
                        contentPadding = PaddingValues(
                            start = 26.dp,
                            end = 26.dp,
                            top = 18.dp,
                            bottom = 84.dp,
                        ),
                    ) {
                        // 文章头：时间/时长/配乐 + 大标题
                        item(key = "transcript_header") {
                            val headerMeta = remember(ep.createdAt, totalMs, ep.background, ep.images.size) {
                                buildList {
                                    val date = formatEpisodeDate(ep.createdAt)
                                    if (date.isNotBlank()) add(date)
                                    if (totalMs > 0) add(formatRadioTime(totalMs / 1000))
                                    if (ep.background.isEnabled) add(ep.background.aiRecommendationLabel)
                                    if (ep.images.isNotEmpty()) add("含 ${ep.images.size} 张配图")
                                }.joinToString(" · ")
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 22.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (headerMeta.isNotBlank()) {
                                    Text(
                                        text = headerMeta,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f),
                                    )
                                }
                                Text(
                                    text = ep.title,
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontSize = 22.sp,
                                        lineHeight = 30.sp,
                                        letterSpacing = (-0.3).sp,
                                    ),
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Spacer(Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .width(34.dp)
                                        .height(2.dp)
                                        .clip(CircleShape)
                                        .background(activeAccent.copy(alpha = 0.72f)),
                                )
                            }
                        }

                        itemsIndexed(
                            items = transcriptItems,
                            key = { _, item ->
                                when (item) {
                                    is RadioTranscriptItem.Line -> "${ep.groupId}:line:${item.line.index}"
                                    is RadioTranscriptItem.Image -> "${ep.groupId}:img:${item.index}"
                                }
                            },
                        ) { _, item ->
                            when (item) {
                                is RadioTranscriptItem.Line -> {
                                    val line = item.line
                                    val idx = line.index
                                    val isActive = idx == activeLineIndex
                                    val isPast = idx < activeLineIndex
                                    val targetAlpha = when {
                                        isActive -> 1f
                                        isPast -> 0.40f
                                        else -> 0.64f
                                    }
                                    val lineAlpha by animateFloatAsState(
                                        targetValue = targetAlpha,
                                        animationSpec = tween(260, easing = FastOutSlowInEasing),
                                        label = "lineAlpha",
                                    )
                                    val lineScale by animateFloatAsState(
                                        targetValue = if (isActive) 1.015f else 1f,
                                        animationSpec = spring(dampingRatio = 0.86f, stiffness = 360f),
                                        label = "lineScale",
                                    )
                                    val lineColor by animateColorAsState(
                                        targetValue = if (isActive) {
                                            if (isDark) Color(0xFFFFF8EA) else MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        animationSpec = tween(240),
                                        label = "lineColor",
                                    )

                                    Text(
                                        text = line.text,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontSize = 16.5.sp,
                                            lineHeight = 28.sp,
                                            letterSpacing = 0.1.sp,
                                        ),
                                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                                        color = lineColor,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(
                                                top = if (line.isParagraphStart && idx > 0) 16.dp else 6.dp,
                                                bottom = 6.dp,
                                            )
                                            .graphicsLayer {
                                                alpha = lineAlpha
                                                scaleX = lineScale
                                                scaleY = lineScale
                                                transformOrigin = TransformOrigin(0f, 0.5f)
                                            }
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    userDetached = false
                                                    lastManualScrollMs = 0L
                                                    onSeekTo(line.startMs)
                                                },
                                            ),
                                    )
                                }

                                is RadioTranscriptItem.Image -> {
                                    val isImgActive = item.anchorLineIndex == activeLineIndex
                                    val isImgPast = item.anchorLineIndex < activeLineIndex
                                    val targetImgAlpha = when {
                                        isImgActive -> 1f
                                        isImgPast -> 0.55f
                                        else -> 0.70f
                                    }
                                    val imgAlpha by animateFloatAsState(
                                        targetValue = targetImgAlpha,
                                        animationSpec = tween(280, easing = FastOutSlowInEasing),
                                        label = "imgAlpha",
                                    )
                                    val imgScale by animateFloatAsState(
                                        targetValue = if (isImgActive) 1.015f else 1f,
                                        animationSpec = spring(dampingRatio = 0.86f, stiffness = 340f),
                                        label = "imgScale",
                                    )
                                    val context = LocalContext.current
                                    val imageModel = remember(item.image.filePath) {
                                        ImageRequest.Builder(context)
                                            .data(File(item.image.filePath))
                                            .crossfade(true)
                                            .build()
                                    }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 10.dp)
                                            .graphicsLayer {
                                                alpha = imgAlpha
                                                scaleX = imgScale
                                                scaleY = imgScale
                                            },
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        AsyncImage(
                                            model = imageModel,
                                            contentDescription = item.image.caption.ifBlank { null },
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(max = 260.dp)
                                                .clip(RoundedCornerShape(16.dp))
                                                .clickable { previewImageIndex = item.index },
                                        )
                                        if (item.image.caption.isNotBlank()) {
                                            Text(
                                                text = item.image.caption,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                                textAlign = TextAlign.Center,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    previewImageIndex?.let { initialIdx ->
                        if (ep.images.isNotEmpty()) {
                            ImagePreviewDialog(
                                images = ep.images.map { it.filePath },
                                initialPage = initialIdx,
                                onDismissRequest = { previewImageIndex = null },
                            )
                        }
                    }

                    // 用户手动翻阅稿件时，轻柔浮现一键回到当前句
                    androidx.compose.animation.AnimatedVisibility(
                        visible = userDetached && isPlaying && activeListItemIndex >= 0,
                        enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.94f),
                        exit = fadeOut(tween(140)),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp),
                    ) {
                        FrostedGlassPill(
                            emphasized = false,
                            useLiveBlur = false,
                            onClick = {
                                userDetached = false
                                lastManualScrollMs = 0L
                                scope.launch {
                                    val centerOffset = -(viewportHeightPx * 0.28f).roundToInt()
                                    listState.animateScrollToItem(
                                        index = activeListItemIndex + 1,
                                        scrollOffset = centerOffset,
                                    )
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = "回到当前句",
                                style = MaterialTheme.typography.labelMedium,
                                color = activeAccent,
                            )
                        }
                    }
                }
            }

            // 底部极简无框播控区
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    RadioProgressBar(
                        progress = displayFraction,
                        enabled = totalMs > 0,
                        onScrub = { draggingFraction = it },
                        onScrubFinished = { finalFraction ->
                            draggingFraction = null
                            userDetached = false
                            lastManualScrollMs = 0L
                            onSeekTo((finalFraction * totalMs).roundToInt())
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = formatRadioTime(displayPosMs / 1000),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        )
                        Text(
                            text = formatRadioTime(totalMs / 1000),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        )
                    }
                }

                // 无框纯图标工具行 + 中央主播放键
                val isSpeedModified = kotlin.math.abs(playbackSpeed - 1.0f) >= 0.05f
                val bgActive = ep.background.isEnabled
                val hasReview = ep.rating > 0 || ep.comment.isNotBlank()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onOpenSpeedSheet,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = formatRadioSpeed(playbackSpeed),
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            fontWeight = if (isSpeedModified) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSpeedModified) activeAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onToggleLoop,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = HugeIcons.Repeat,
                            contentDescription = if (loopMode) "循环开" else "循环",
                            tint = if (loopMode) activeAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    RadioPlayButton(
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                        enabled = !isPlayBusy,
                        onClick = onTogglePlay,
                        buttonSize = 56.dp,
                        iconSize = 23.dp,
                    )

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onOpenBackgroundSheet,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = HugeIcons.MusicNote03,
                            contentDescription = "背景音乐",
                            tint = if (bgActive) activeAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onOpenReview,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = HugeIcons.Star,
                            contentDescription = "评价节目",
                            tint = if (hasReview) activeAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RadioSwipeDeleteRow(
    onDelete: () -> Unit,
    content: @Composable (isRevealed: Boolean, closeMenu: () -> Unit) -> Unit,
) {
    val density = LocalDensity.current
    val maxRevealPx = with(density) { 52.dp.toPx() }
    val offsetX = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val latestMaxPx by rememberUpdatedState(maxRevealPx)
    val errorColor = MaterialTheme.colorScheme.error
    val isDark = LocalDarkMode.current

    val closeMenu: () -> Unit = {
        scope.launch {
            offsetX.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f),
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clipToBounds(),
    ) {
        val revealedPx = (-offsetX.value).coerceAtLeast(0f)
        if (revealedPx > 0.5f) {
            val revealedWidthDp = with(density) { revealedPx.toDp() }
            val actionAlpha = (revealedPx / (maxRevealPx * 0.65f)).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(revealedWidthDp)
                    .matchParentSize()
                    .clipToBounds()
                    .alpha(actionAlpha),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Box(
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(errorColor.copy(alpha = if (isDark) 0.24f else 0.14f))
                        .clickable {
                            closeMenu()
                            onDelete()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = HugeIcons.Delete02,
                        contentDescription = "删除节目",
                        tint = if (isDark) lerp(errorColor, Color.White, 0.25f) else errorColor,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .pointerInput(latestMaxPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val velocityTracker = VelocityTracker()
                        val start = awaitHorizontalTouchSlopOrCancellation(down.id) { change, overSlop ->
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val initialTarget = (offsetX.value + overSlop).coerceIn(-latestMaxPx * 1.15f, 14f)
                            scope.launch {
                                offsetX.stop()
                                offsetX.snapTo(initialTarget)
                            }
                        }
                        if (start != null) {
                            val finished = horizontalDrag(start.id) { change ->
                                val dx = change.positionChange().x
                                change.consume()
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                val raw = offsetX.value + dx
                                val bounded = when {
                                    raw > 0f -> raw * 0.22f
                                    raw < -latestMaxPx -> -latestMaxPx + (raw + latestMaxPx) * 0.22f
                                    else -> raw
                                }
                                scope.launch { offsetX.snapTo(bounded) }
                            }
                            val vx = velocityTracker.calculateVelocity().x
                            val shouldReveal = finished && (offsetX.value < -latestMaxPx * 0.45f || vx < -480f)
                            val target = if (shouldReveal) -latestMaxPx else 0f
                            scope.launch {
                                offsetX.animateTo(
                                    targetValue = target,
                                    initialVelocity = vx,
                                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f),
                                )
                            }
                        }
                    }
                },
        ) {
            content(offsetX.value < -latestMaxPx * 0.2f, closeMenu)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RadioSpeedSheet(
    visible: Boolean,
    overlayHazeState: dev.chrisbanes.haze.HazeState,
    speed: Float,
    onChangeSpeed: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val tokens = MaterialTheme.chatUiTokens
    val isDark = LocalDarkMode.current

    FrostedModalSheet(
        visible = visible,
        overlayHazeState = overlayHazeState,
        title = "播放倍速",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = formatRadioSpeed(speed),
                style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = tokens.accentHighlight,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FrostedCircleIconButton(
                    icon = HugeIcons.MinusSign,
                    contentDescription = "减速 0.1x",
                    useLiveBlur = false,
                    enabled = speed > 0.51f,
                    size = 38.dp,
                    iconSize = 16.dp,
                    onClick = { onChangeSpeed(speed - 0.1f) },
                )
                Slider(
                    value = speed,
                    onValueChange = { onChangeSpeed(it) },
                    valueRange = 0.5f..2.0f,
                    steps = 14,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = tokens.accentHighlight,
                        activeTrackColor = tokens.accentHighlight,
                        inactiveTrackColor = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f),
                    ),
                )
                FrostedCircleIconButton(
                    icon = HugeIcons.Add01,
                    contentDescription = "加速 0.1x",
                    useLiveBlur = false,
                    enabled = speed < 1.99f,
                    size = 38.dp,
                    iconSize = 16.dp,
                    onClick = { onChangeSpeed(speed + 0.1f) },
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RADIO_SPEED_PRESETS.forEach { preset ->
                    val active = kotlin.math.abs(speed - preset) < 0.05f
                    FrostedSelectChip(
                        label = if (preset == 1.0f) "1.0x 原速" else formatRadioSpeed(preset),
                        selected = active,
                        onClick = { onChangeSpeed(preset) },
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RadioTimerSheet(
    visible: Boolean,
    overlayHazeState: dev.chrisbanes.haze.HazeState,
    activeSeconds: Int,
    remainingSeconds: Int,
    onSelectTimer: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    FrostedModalSheet(
        visible = visible,
        overlayHazeState = overlayHazeState,
        title = "睡眠定时",
        subtitle = if (remainingSeconds > 0) "剩余 ${formatRadioTime(remainingSeconds)} 后自动停止" else "到点后自动暂停播放",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RADIO_TIMER_PRESETS.forEach { preset ->
                    FrostedSelectChip(
                        label = preset.label,
                        selected = remainingSeconds > 0 && activeSeconds == preset.seconds,
                        onClick = { onSelectTimer(preset.seconds) },
                    )
                }
            }

            if (remainingSeconds > 0) {
                FrostedGlassButton(
                    text = "关闭定时",
                    tone = FrostedButtonTone.Neutral,
                    onClick = { onSelectTimer(activeSeconds) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RadioBackgroundSheet(
    visible: Boolean,
    overlayHazeState: dev.chrisbanes.haze.HazeState,
    episode: RadioEpisodeItem?,
    volume: Float,
    melodyOptions: List<RadioMelodyOption>,
    loadingMelodies: Boolean,
    songQuery: String,
    songResults: List<RadioSongOption>,
    searchingSongs: Boolean,
    hasSearchedSongs: Boolean,
    onSelectSource: (BackgroundSourceType) -> Unit,
    onSongQueryChange: (String) -> Unit,
    onSearchSongs: () -> Unit,
    onPickSong: (RadioSongOption) -> Unit,
    onPickMelody: (RadioMelodyOption) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val tokens = MaterialTheme.chatUiTokens
    val isDark = LocalDarkMode.current
    val bg = episode?.background ?: RadioBackgroundState()
    var activeTab by remember(episode?.groupId, visible) { mutableStateOf(bg.selectedType) }

    FrostedModalSheet(
        visible = visible,
        overlayHazeState = overlayHazeState,
        title = "本期背景音乐",
        subtitle = "AI 推荐：${bg.aiRecommendationLabel}",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 来源切换
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BackgroundSourceType.entries.forEach { source ->
                    FrostedSelectChip(
                        label = source.label,
                        selected = activeTab == source,
                        onClick = {
                            activeTab = source
                            onSelectSource(source)
                        },
                    )
                }
            }

            // 网易云搜索面板
            if (activeTab == BackgroundSourceType.NETEASE) {
                if (bg.selectedType == BackgroundSourceType.NETEASE && bg.selectedSong != null) {
                    Text(
                        text = "当前已选：${bg.selectedSong.name}${if (bg.selectedSong.artists.isNotBlank()) " · ${bg.selectedSong.artists}" else ""}",
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.accentHighlight,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FrostedTextField(
                        value = songQuery,
                        onValueChange = onSongQueryChange,
                        placeholder = "搜索网易云歌名或歌手",
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    FrostedGlassPill(
                        emphasized = true,
                        enabled = !searchingSongs,
                        onClick = onSearchSongs,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Text(
                            text = if (searchingSongs) "搜索中" else "搜索",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
                if (songResults.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        songResults.forEach { song ->
                            val picked = bg.selectedType == BackgroundSourceType.NETEASE && bg.selectedSong?.id == song.id
                            BackgroundOptionRow(
                                title = song.name,
                                subtitle = song.artists,
                                selected = picked,
                                onClick = { onPickSong(song) },
                            )
                        }
                    }
                } else if (hasSearchedSongs && !searchingSongs) {
                    Text(
                        text = "未找到相关歌曲",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // 乐坊作品列表
            if (activeTab == BackgroundSourceType.MELODY) {
                when {
                    loadingMelodies -> Text(
                        text = "正在读取乐坊作品…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    melodyOptions.isEmpty() -> Text(
                        text = "乐坊还没有已保存的作品。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    else -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        melodyOptions.forEach { melody ->
                            val picked = bg.selectedType == BackgroundSourceType.MELODY && bg.selectedMelodyId == melody.id
                            BackgroundOptionRow(
                                title = melody.title,
                                subtitle = melody.instrument,
                                selected = picked,
                                onClick = { onPickMelody(melody) },
                            )
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 0.6.dp, color = tokens.hairlineDivider)

            // 背景音音量
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = HugeIcons.VolumeHigh,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "背景音音量",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = "${(volume * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = tokens.accentHighlight,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Slider(
                    value = volume,
                    onValueChange = onVolumeChange,
                    valueRange = 0f..1f,
                    modifier = Modifier.fillMaxWidth(),
                    colors = SliderDefaults.colors(
                        thumbColor = tokens.accentHighlight,
                        activeTrackColor = tokens.accentHighlight,
                        inactiveTrackColor = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f),
                    ),
                )
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun BackgroundOptionRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                when {
                    selected -> tokens.accentHighlight.copy(alpha = if (isDark) 0.22f else 0.14f)
                    isDark -> Color.White.copy(alpha = 0.05f)
                    else -> Color.White.copy(alpha = 0.42f)
                },
            )
            .border(
                0.7.dp,
                if (selected) tokens.accentHighlight.copy(alpha = 0.45f) else tokens.hairlineDivider,
                RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (selected) {
            Icon(
                imageVector = HugeIcons.Tick01,
                contentDescription = "已选",
                tint = tokens.accentHighlight,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun RadioReviewSheet(
    visible: Boolean,
    overlayHazeState: dev.chrisbanes.haze.HazeState,
    episode: RadioEpisodeItem?,
    onSave: (Int, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val tokens = MaterialTheme.chatUiTokens
    val haptic = LocalHapticFeedback.current
    var rating by remember(episode?.groupId, visible) { mutableIntStateOf(episode?.rating ?: 0) }
    var comment by remember(episode?.groupId, visible) { mutableStateOf(episode?.comment.orEmpty()) }

    FrostedModalSheet(
        visible = visible,
        overlayHazeState = overlayHazeState,
        title = "节目评价",
        subtitle = episode?.title,
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (star in 1..5) {
                        val filled = star <= rating
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (filled) tokens.accentHighlight.copy(alpha = 0.18f)
                                    else Color.Transparent,
                                )
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    rating = star
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = HugeIcons.Star,
                                contentDescription = "$star 星",
                                tint = if (filled) tokens.accentHighlight
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
                if (rating > 0) {
                    FrostedGlassPill(
                        onClick = { rating = 0 },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "清除评分",
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }

            FrostedTextField(
                value = comment,
                onValueChange = { if (it.length <= 500) comment = it },
                placeholder = "喜欢什么？下次可以怎么改？",
                label = "短评（可选，${comment.length}/500）",
                singleLine = false,
                minLines = 3,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth(),
            )

            FrostedGlassButton(
                text = "保存评价",
                tone = FrostedButtonTone.Accent,
                onClick = { onSave(rating, comment) },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(4.dp))
        }
    }
}

private val PREVIEW_EPISODES = listOf(
    RadioEpisodeItem(
        groupId = "ep-1",
        title = "雨夜壁炉与慢下来的十分钟",
        program = RadioProgram.SLEEP,
        createdAt = "2026-12-03T14:20:00Z",
        durationMs = 432_000,
        script = "欢迎回到晚安电台。今晚窗外下着细雨，你可以把手机扣在床头，跟着呼吸慢慢放松下来……",
        rating = 5,
        comment = "雨声和语速刚刚好",
        background = RadioBackgroundState(aiType = "melody", aiMelodyTitle = "晚安星辰"),
    ),
    RadioEpisodeItem(
        groupId = "ep-2",
        title = "冬日热牛奶和旧书店的灯",
        program = RadioProgram.SLEEP,
        createdAt = "2026-12-02T15:05:00Z",
        durationMs = 368_000,
        script = "今夜我们聊聊巷口那家深夜仍亮着暖黄灯光的旧书店……",
        rating = 0,
        comment = "",
        background = RadioBackgroundState(aiType = "none"),
    ),
)

@Preview(name = "AI电台 - 晚安深色", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun RadioStudioNightPreview() {
    RadioStudioPreviewTheme(darkTheme = true) {
        RadioStudioPreviewHost(showPlayerSheet = false)
    }
}

@Preview(name = "AI电台 - 同步读稿展开态", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun RadioStudioPlayerSheetPreview() {
    RadioStudioPreviewTheme(darkTheme = true) {
        RadioStudioPreviewHost(showPlayerSheet = true)
    }
}

@Preview(name = "AI电台 - 较真浅色", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun RadioStudioLightPreview() {
    RadioStudioPreviewTheme(darkTheme = false) {
        RadioStudioPreviewHost(selectedProgram = RadioProgram.TRUTH, showPlayerSheet = false)
    }
}

@Composable
private fun RadioStudioPreviewTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = Color(0xFFCBB6FF),
            secondary = Color(0xFFF3B8D8),
            tertiary = Color(0xFFFFD89B),
            background = Color(0xFF11121F),
            surface = Color(0xFF161827),
            surfaceContainerLow = Color(0xFF1B1D2E),
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF7B63A6),
            secondary = Color(0xFFC98BA8),
            tertiary = Color(0xFFC49257),
            background = Color(0xFFF9F5F0),
            surface = Color(0xFFFFFBF7),
            surfaceContainerLow = Color(0xFFF3ECE4),
        )
    }
    CompositionLocalProvider(
        LocalDarkMode provides darkTheme,
        LocalSettings provides Settings(),
        LocalDisplaySettings provides DisplaySetting(),
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content,
        )
    }
}

@Composable
private fun RadioStudioPreviewHost(
    selectedProgram: RadioProgram = RadioProgram.SLEEP,
    showPlayerSheet: Boolean = false,
) {
    RadioStudioContent(
        selectedProgram = selectedProgram,
        episodes = PREVIEW_EPISODES,
        currentEpisode = PREVIEW_EPISODES.first(),
        currentSegmentDurationsMs = emptyList(),
        playback = RadioPlaybackSnapshot(
            activeId = "ep-1",
            state = "playing",
            positionMs = 142_000,
            durationMs = 432_000,
            repeat = true,
            timerSeconds = 900,
            timerRemainingMs = 745_000L,
            speed = 1.0f,
        ),
        hasEnded = false,
        isPlayBusy = false,
        loopMode = true,
        playbackSpeed = 1.0f,
        backgroundVolume = 0.25f,
        showPlayerSheet = showPlayerSheet,
        showSpeedSheet = false,
        showTimerSheet = false,
        showBackgroundSheet = false,
        reviewEpisode = null,
        deleteCandidate = null,
        melodyOptions = emptyList(),
        loadingMelodies = false,
        songQuery = "",
        songResults = emptyList(),
        searchingSongs = false,
        hasSearchedSongs = false,
        onBack = {},
        onSelectProgram = {},
        onOpenPlayerSheet = {},
        onDismissPlayerSheet = {},
        onTogglePlay = {},
        onSeekTo = {},
        onToggleLoop = {},
        onOpenSpeedSheet = {},
        onDismissSpeedSheet = {},
        onChangeSpeed = {},
        onOpenTimerSheet = {},
        onDismissTimerSheet = {},
        onSelectTimer = {},
        onOpenBackgroundSheet = {},
        onDismissBackgroundSheet = {},
        onSelectBackgroundSource = {},
        onSongQueryChange = {},
        onSearchSongs = {},
        onPickNeteaseSong = {},
        onPickMelody = {},
        onChangeBackgroundVolume = {},
        onSelectEpisode = {},
        onToggleEpisodePlay = {},
        onOpenReview = {},
        onDismissReview = {},
        onSaveReview = { _, _, _ -> },
        onRequestDeleteEpisode = {},
        onDismissDeleteDialog = {},
        onConfirmDeleteEpisode = {},
    )
}
