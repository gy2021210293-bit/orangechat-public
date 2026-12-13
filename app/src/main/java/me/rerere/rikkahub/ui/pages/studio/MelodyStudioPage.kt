/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.ui.pages.studio

import android.annotation.SuppressLint
import android.content.Context
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import com.dokar.sonner.ToastType
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.Add01
import me.rerere.hugeicons.stroke.ArrowDown01
import me.rerere.hugeicons.stroke.ArrowUp01
import me.rerere.hugeicons.stroke.Delete02
import me.rerere.hugeicons.stroke.Download04
import me.rerere.hugeicons.stroke.MinusSign
import me.rerere.hugeicons.stroke.Next
import me.rerere.hugeicons.stroke.Pause
import me.rerere.hugeicons.stroke.Play
import me.rerere.hugeicons.stroke.Previous
import me.rerere.hugeicons.stroke.Repeat
import me.rerere.hugeicons.stroke.Tick01
import me.rerere.rikkahub.data.studio.MELODY_RESOURCES
import me.rerere.rikkahub.data.studio.StudioStore
import me.rerere.rikkahub.plugin.webview.MusicPlayerService
import me.rerere.rikkahub.ui.components.ui.FrostedAmbientBackdrop
import me.rerere.rikkahub.ui.components.ui.FrostedButtonTone
import me.rerere.rikkahub.ui.components.ui.FrostedCircleIconButton
import me.rerere.rikkahub.ui.components.ui.FrostedGlassButton
import me.rerere.rikkahub.ui.components.ui.FrostedGlassCard
import me.rerere.rikkahub.ui.components.ui.FrostedGlassPill
import me.rerere.rikkahub.ui.components.ui.FrostedModalSheet
import me.rerere.rikkahub.ui.components.ui.FrostedOverlayDialog
import me.rerere.rikkahub.ui.components.ui.FrostedPageScaffold
import me.rerere.rikkahub.ui.components.ui.FrostedTextField
import me.rerere.rikkahub.ui.components.ui.FrostedTopBar
import me.rerere.rikkahub.ui.components.ui.rememberRetainedState
import me.rerere.rikkahub.ui.context.LocalNavController
import me.rerere.rikkahub.ui.context.LocalToaster
import me.rerere.rikkahub.ui.theme.LocalDarkMode
import me.rerere.rikkahub.ui.theme.chatUiTokens
import org.json.JSONArray
import org.json.JSONObject
import org.koin.compose.koinInject
import java.io.ByteArrayInputStream
import java.util.Locale
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

private data class MelodyTune(
    val id: String,
    val title: String,
    val instrument: String,
    val bpm: Int,
    val description: String,
    val abcCode: String,
    val isPreset: Boolean = false,
)

private data class MelodyInstrument(
    val id: String,
    val name: String,
    val detail: String,
)

private data class MelodyPlaybackSnapshot(
    val activeId: String = "",
    val state: String = "stopped",
    val positionMs: Int = 0,
    val durationMs: Int = 0,
    val repeat: Boolean = false,
)

private val MELODY_INSTRUMENTS = listOf(
    MelodyInstrument("guzheng", "古筝", "清丽流转 · 泡桐共鸣"),
    MelodyInstrument("pipa", "琵琶", "清脆明亮 · 颗粒弹挑"),
    MelodyInstrument("dizi", "竹笛", "膜鸣清朗 · 欢快明丽"),
    MelodyInstrument("dongxiao", "箫笛", "柔和管乐 · 温润如歌"),
    MelodyInstrument("piano", "古典钢琴", "三角钢琴实录"),
    MelodyInstrument("bianzhong", "编钟/云磬", "宏远古雅 · 青铜余韵"),
    MelodyInstrument("music_box", "八音盒", "纯净梦幻 · 童话安神"),
)

private val PRESET_MELODY_TUNES = listOf(
    MelodyTune(
        id = "preset_jasmine",
        title = "茉莉花",
        instrument = "guzheng",
        bpm = 76,
        description = "江南民歌经典，五声音阶宛转悠扬，古筝泡桐共鸣清丽流转。",
        abcCode = "X:1\nT:茉莉花\nM:2/4\nL:1/8\nQ:1/4=76\nK:G\nE E G A | B d B A | G G A B | A G E2 |\nE E G A | B d B A | G G A B | A G E2 |\nB B B A | G E D2 | E E G A | B d B A |\nG2 A2 | G4 |]",
        isPreset = true,
    ),
    MelodyTune(
        id = "preset_white_snow",
        title = "阳春白雪",
        instrument = "pipa",
        bpm = 104,
        description = "琵琶文武兼备经典名曲，旋律清脆明亮，颗粒弹挑跳跃生动。",
        abcCode = "X:6\nT:阳春白雪\nM:2/4\nL:1/16\nQ:1/4=104\nK:D\na2fe d2B2 | A2BA F4 | d2ef a2fe | d2B2 A4 |\na2a2 f2a2 | e2e2 d4 | d2ef a2fe | d2d2 d4 |]",
        isPreset = true,
    ),
    MelodyTune(
        id = "preset_spring_dawn",
        title = "姑苏春晓",
        instrument = "dizi",
        bpm = 92,
        description = "竹笛膜鸣清朗灵动，晨晓微风吹拂太湖，啼鸟弄晴，水波微澜。",
        abcCode = "X:2\nT:姑苏春晓\nM:2/4\nL:1/16\nQ:1/4=92\nK:D\nd2ef d2B2 | A2BA F4 | d2ef a2fe | d2ef e4 |\na2fe d2BA | B2dB A4 | F2ED E2FA | d2d2 d4 |]",
        isPreset = true,
    ),
    MelodyTune(
        id = "preset_autumn_moon",
        title = "平沙落雁",
        instrument = "dongxiao",
        bpm = 54,
        description = "柔和箫笛音色，幽咽低回，如泣如诉。",
        abcCode = "X:7\nT:平沙落雁\nM:4/4\nL:1/4\nQ:1/4=54\nK:D\nD2 F A | B2 A2 | F2 E D | E4 |\nA2 B d | B2 A2 | F A B A | D4 |]",
        isPreset = true,
    ),
    MelodyTune(
        id = "preset_green_sleeves",
        title = "绿袖子",
        instrument = "dongxiao",
        bpm = 72,
        description = "柔和箫笛音色，温润如歌，柔和舒展。",
        abcCode = "X:5\nT:绿袖子\nM:3/4\nL:1/8\nQ:1/4=72\nK:Em\nE2 | G3 A B2 | c3 B A2 | F3 D E2 | F4 D2 |\nG3 A B2 | c3 B A2 | B3 ^c ^d2 | e4 e2 |\ng3 f e2 | d3 B G2 | F3 D E2 | F4 D2 |\nG3 A B2 | c3 B A2 | B3 ^c ^d2 | e4 |]",
        isPreset = true,
    ),
    MelodyTune(
        id = "preset_elise",
        title = "致爱丽丝",
        instrument = "piano",
        bpm = 78,
        description = "贝多芬浪漫钢琴小品，三角钢琴实录采样，保留击槌、琴弦与音板的自然共鸣。",
        abcCode = "X:8\nT:致爱丽丝\nM:3/8\nL:1/16\nQ:1/8=126\nK:Am\ne ^d | e ^d e B =d c | A4 z c | E A B4 | z E ^G B | c4 z e |\ne ^d e B =d c | A4 z c | E A B4 | z E c B | A4 |]",
        isPreset = true,
    ),
    MelodyTune(
        id = "preset_maple_bridge",
        title = "枫桥夜泊",
        instrument = "bianzhong",
        bpm = 60,
        description = "月落乌啼霜满天，姑苏城外寒山寺，夜半钟声到客船。",
        abcCode = "X:3\nT:枫桥夜泊\nM:3/4\nL:1/4\nQ:1/4=60\nK:C\nC2 E | G2 A | c2 d | c3 |\nA2 G | E2 D | C2 D | E3 |\nG2 A | c2 e | d2 c | A3 |\nG2 E | D2 C | D2 E | C3 |]",
        isPreset = true,
    ),
    MelodyTune(
        id = "preset_little_star",
        title = "晚安星辰",
        instrument = "music_box",
        bpm = 68,
        description = "纯净梦幻的八音盒旋律，伴你安稳入眠。",
        abcCode = "X:4\nT:晚安星辰\nM:4/4\nL:1/4\nQ:1/4=68\nK:C\nC C G G | A A G2 | F F E E | D D C2 |\nG G F F | E E D2 | G G F F | E E D2 |\nC C G G | A A G2 | F F E E | D D C2 |]",
        isPreset = true,
    ),
)

private fun normalizeMelodyInst(raw: String): String = when (raw.trim().lowercase(Locale.ROOT)) {
    "flute", "xiao", "dongxiao", "recorder" -> "dongxiao"
    "guzheng", "pipa", "dizi", "piano", "bianzhong", "music_box" -> raw.trim().lowercase(Locale.ROOT)
    else -> "guzheng"
}

private fun instrumentLabel(instId: String): String =
    MELODY_INSTRUMENTS.firstOrNull { it.id == normalizeMelodyInst(instId) }?.name ?: "民乐"

private fun formatMeterLabel(abcCode: String): String {
    val raw = Regex("(?mi)^M:\\s*([^\\n\\r]+)").find(abcCode)?.groupValues?.get(1)?.trim().orEmpty()
    val meter = when {
        raw.isBlank() || raw.equals("C", ignoreCase = true) -> "4/4"
        raw.equals("C|", ignoreCase = true) -> "2/2"
        else -> raw
    }
    return if (meter.endsWith("拍")) meter else "$meter 拍"
}

private fun formatKeyLabel(abcCode: String): String {
    val raw = Regex("(?mi)^K:\\s*([^\\n\\r]+)").find(abcCode)?.groupValues?.get(1)?.trim().orEmpty()
    if (raw.isBlank()) return "C 调"
    if (raw.endsWith("调")) return raw
    val minorMatch = Regex("^([A-G][#b]?)\\s*(?:m|min|minor)$", RegexOption.IGNORE_CASE).matchEntire(raw)
    if (minorMatch != null) {
        return "${minorMatch.groupValues[1].uppercase(Locale.ROOT)} 小调"
    }
    val majorMatch = Regex("^([A-G][#b]?)\\s*(?:maj|major)?$", RegexOption.IGNORE_CASE).matchEntire(raw)
    if (majorMatch != null) {
        return "${majorMatch.groupValues[1].uppercase(Locale.ROOT)} 调"
    }
    return "$raw 调"
}

private const val PREF_STUDIO_HIDDEN_PRESETS = "studio_hidden_presets"

private fun loadHiddenPresetIds(context: Context): Set<String> {
    val prefs = context.getSharedPreferences("orangechat_studio", Context.MODE_PRIVATE)
    return prefs.getStringSet(PREF_STUDIO_HIDDEN_PRESETS, emptySet())?.toSet().orEmpty()
}

private fun saveHiddenPresetIds(context: Context, ids: Set<String>) {
    val prefs = context.getSharedPreferences("orangechat_studio", Context.MODE_PRIVATE)
    prefs.edit().putStringSet(PREF_STUDIO_HIDDEN_PRESETS, ids).apply()
}

private fun parseTunes(array: JSONArray, hiddenPresets: Set<String>): List<MelodyTune> {
    val seen = mutableSetOf<String>()
    val result = mutableListOf<MelodyTune>()
    for (i in 0 until array.length()) {
        val obj = array.optJSONObject(i) ?: continue
        val id = obj.optString("id")
        if (id.isBlank() || !seen.add(id)) continue
        result.add(
            MelodyTune(
                id = id,
                title = obj.optString("title").ifBlank { "未命名乐谱" },
                instrument = normalizeMelodyInst(obj.optString("instrument")),
                bpm = obj.optInt("bpm", 80).coerceIn(30, 300),
                description = obj.optString("description"),
                abcCode = obj.optString("abc_code"),
                isPreset = false,
            ),
        )
    }
    PRESET_MELODY_TUNES.forEach { preset ->
        if (preset.id !in hiddenPresets && seen.add(preset.id)) {
            result.add(preset)
        }
    }
    return result
}

private fun formatMelodyDuration(ms: Int): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    return String.format(Locale.ROOT, "%02d:%02d", totalSeconds / 60, totalSeconds % 60)
}

@Suppress("UNUSED_PARAMETER")
@Composable
fun MelodyStudioPage(
    conversationId: String,
    onBack: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val navController = LocalNavController.current
    val toaster = LocalToaster.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val store = koinInject<StudioStore>()
    val playbackMutex = remember { Mutex() }

    var hiddenPresets by remember { mutableStateOf(loadHiddenPresetIds(context)) }
    var tunes by remember { mutableStateOf<List<MelodyTune>>(emptyList()) }
    var currentTune by remember { mutableStateOf<MelodyTune?>(null) }
    var currentInst by rememberSaveable { mutableStateOf("guzheng") }
    var currentBpm by rememberSaveable { mutableIntStateOf(76) }
    var isLooping by rememberSaveable { mutableStateOf(true) }
    var isSynthesizing by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }
    var playback by remember { mutableStateOf(MelodyPlaybackSnapshot()) }
    var isCardFlipped by rememberSaveable { mutableStateOf(false) }
    var showLibrarySheet by rememberSaveable { mutableStateOf(false) }
    var showSoundSheet by rememberSaveable { mutableStateOf(false) }

    var showCustomSheet by rememberSaveable { mutableStateOf(false) }
    var customTitleDraft by rememberSaveable { mutableStateOf("") }
    var customDescDraft by rememberSaveable { mutableStateOf("") }
    var customAbcDraft by rememberSaveable { mutableStateOf("") }
    var isSavingCustom by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<MelodyTune?>(null) }

    val pendingExportUri = remember { arrayOfNulls<CompletableDeferred<android.net.Uri?>>(1) }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("audio/wav"),
    ) { uri ->
        pendingExportUri[0]?.complete(uri)
        pendingExportUri[0] = null
    }

    fun selectTune(tune: MelodyTune, resetFlip: Boolean = true) {
        currentTune = tune
        currentInst = normalizeMelodyInst(tune.instrument)
        currentBpm = tune.bpm.coerceIn(40, 200)
        if (resetFlip) isCardFlipped = false
    }

    suspend fun loadLibrary() {
        try {
            val saved = withContext(Dispatchers.IO) { store.tunes() }
            val merged = parseTunes(saved, hiddenPresets)
            tunes = merged
            val cur = currentTune
            if (cur == null || merged.none { it.id == cur.id }) {
                val activeId = MusicPlayerService.getCurrentClient()
                    .takeIf { it.startsWith("melody:") }
                    ?.substringAfter(':')
                    .orEmpty()
                val picked = merged.firstOrNull { it.id == activeId } ?: merged.firstOrNull()
                if (picked != null) selectTune(picked)
            } else {
                val updated = merged.firstOrNull { it.id == cur.id }
                if (updated != null && updated != cur) {
                    currentTune = updated
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            toaster.show(e.message ?: "读取曲库失败", type = ToastType.Error)
        }
    }

    fun readPlaybackSnapshot(): MelodyPlaybackSnapshot {
        val client = MusicPlayerService.getCurrentClient()
        val activeId = client.takeIf { it.startsWith("melody:") }?.substringAfter(':').orEmpty()
        return MelodyPlaybackSnapshot(
            activeId = activeId,
            state = if (activeId.isEmpty()) "stopped" else MusicPlayerService.getState(),
            positionMs = if (activeId.isEmpty()) 0 else MusicPlayerService.getCurrentPosition(),
            durationMs = if (activeId.isEmpty()) 0 else MusicPlayerService.getDuration(),
            repeat = activeId.isNotEmpty() && MusicPlayerService.isRepeating(),
        )
    }

    LaunchedEffect(Unit) {
        loadLibrary()
        while (isActive) {
            delay(3_000)
            loadLibrary()
        }
    }

    LaunchedEffect(Unit) {
        while (isActive) {
            val snap = readPlaybackSnapshot()
            playback = snap
            val cur = currentTune
            if (cur != null && snap.activeId == cur.id && snap.state != "stopped") {
                isLooping = snap.repeat
            }
            delay(400)
        }
    }

    suspend fun playTune(tune: MelodyTune, inst: String, bpm: Int, repeat: Boolean) {
        if (isSynthesizing) return
        isSynthesizing = true
        try {
            playbackMutex.withLock {
                val request = MusicPlayerService.reservePlaybackRequest()
                val wavFile = store.prepareMelodyPlaybackFile(tune.abcCode, inst, bpm)
                if (!MusicPlayerService.isLatestPlaybackRequest(request)) return@withLock
                MusicPlayerService.playPlaylist(
                    context = context,
                    paths = listOf(wavFile.absolutePath),
                    title = tune.title,
                    repeat = repeat,
                    artist = "灵动乐坊",
                    client = "melody:${tune.id}",
                    volume = 1.0f,
                    background = null,
                    request = request,
                    speed = 1.0f,
                )
            }
            playback = readPlaybackSnapshot()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            toaster.show(e.message ?: "无法播放乐曲", type = ToastType.Error)
        } finally {
            isSynthesizing = false
        }
    }

    fun togglePlayback() {
        val tune = currentTune ?: return
        if (isSynthesizing) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        scope.launch {
            val snap = readPlaybackSnapshot()
            val owner = "melody:${tune.id}"
            when {
                snap.activeId == tune.id && snap.state == "paused" -> MusicPlayerService.resume(context, owner)
                snap.activeId == tune.id && snap.state != "stopped" -> MusicPlayerService.pause(context, owner)
                else -> playTune(tune, currentInst, currentBpm, isLooping)
            }
            playback = readPlaybackSnapshot()
        }
    }

    fun stepTune(delta: Int) {
        if (tunes.size <= 1 || isSynthesizing) return
        val curIndex = tunes.indexOfFirst { it.id == currentTune?.id }.coerceAtLeast(0)
        val nextIndex = (curIndex + delta + tunes.size) % tunes.size
        val target = tunes[nextIndex]
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        selectTune(target, resetFlip = true)
        scope.launch {
            playTune(
                tune = target,
                inst = normalizeMelodyInst(target.instrument),
                bpm = target.bpm.coerceIn(40, 200),
                repeat = isLooping,
            )
        }
    }

    fun exportTune(tune: MelodyTune) {
        if (isExporting) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        scope.launch {
            isExporting = true
            try {
                val safeName = tune.title.replace(Regex("[^\\p{L}\\p{N}_ -]"), "_").take(60).ifBlank { "乐坊曲目" }
                val bytes = store.renderMelodyWavBytes(tune.abcCode, currentInst, currentBpm)
                val deferred = CompletableDeferred<android.net.Uri?>()
                pendingExportUri[0] = deferred
                exportLauncher.launch("$safeName.wav")
                val uri = deferred.await()
                if (uri == null) {
                    toaster.show("已取消保存", type = ToastType.Info)
                } else {
                    withContext(Dispatchers.IO) {
                        checkNotNull(context.contentResolver.openOutputStream(uri)).use { it.write(bytes) }
                    }
                    toaster.show("音频已保存", type = ToastType.Success)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toaster.show(e.message ?: "导出失败", type = ToastType.Error)
            } finally {
                pendingExportUri[0] = null
                isExporting = false
            }
        }
    }

    fun openCustomCreator() {
        customTitleDraft = ""
        customDescDraft = ""
        customAbcDraft = "X:1\nT:新乐谱\nM:4/4\nL:1/4\nQ:1/4=80\nK:C\nC D E F | G A B c |]"
        showCustomSheet = true
    }

    val activeTune = currentTune
    val activeIndex = tunes.indexOfFirst { it.id == activeTune?.id }.coerceAtLeast(0)
    val isSelectedActive = activeTune != null && playback.activeId == activeTune.id
    val isPlaying = isSelectedActive && (playback.state == "playing" || playback.state == "buffering")
    val hasActiveOverlay = showLibrarySheet || showSoundSheet || showCustomSheet || deleteCandidate != null

    BackHandler(enabled = isCardFlipped && !hasActiveOverlay) {
        isCardFlipped = false
    }

    FrostedPageScaffold(
        topBarReservedHeight = 64.dp,
        bottomBarReservedHeight = 0.dp,
        backdrop = { FrostedAmbientBackdrop() },
        topBar = {
            FrostedTopBar(
                onBack = { if (onBack != null) onBack() else navController.popBackStack() },
                title = {
                    Text(
                        text = "灵动乐坊",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                },
                actions = {
                    FrostedGlassPill(
                        useLiveBlur = true,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showLibrarySheet = true
                        },
                        modifier = Modifier.height(36.dp),
                        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 0.dp),
                    ) {
                        Text(
                            text = if (tunes.isNotEmpty()) "曲库 ${tunes.size}" else "曲库",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Medium,
                        )
                    }
                },
            )
        },
        overlay = { overlayHazeState ->
            MelodyLibrarySheet(
                visible = showLibrarySheet,
                overlayHazeState = overlayHazeState,
                tunes = tunes,
                currentTuneId = activeTune?.id,
                playingTuneId = playback.activeId.takeIf { playback.state in setOf("playing", "buffering") },
                onCreateCustom = {
                    showLibrarySheet = false
                    openCustomCreator()
                },
                onSelectAndPlay = { tune ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val isSameActive = playback.activeId == tune.id && playback.state != "stopped"
                    if (activeTune?.id != tune.id) {
                        selectTune(tune, resetFlip = true)
                    }
                    showLibrarySheet = false
                    if (isSameActive) {
                        togglePlayback()
                    } else {
                        scope.launch {
                            playTune(
                                tune = tune,
                                inst = normalizeMelodyInst(tune.instrument),
                                bpm = tune.bpm.coerceIn(40, 200),
                                repeat = isLooping,
                            )
                        }
                    }
                },
                onDeleteTune = { tune -> deleteCandidate = tune },
                onDismiss = { showLibrarySheet = false },
            )

            MelodySoundSheet(
                visible = showSoundSheet,
                overlayHazeState = overlayHazeState,
                selectedInst = currentInst,
                bpm = currentBpm,
                defaultBpm = activeTune?.bpm ?: 80,
                isSynthesizing = isSynthesizing,
                onSelectInst = { instId ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    currentInst = instId
                },
                onBpmChange = { currentBpm = it.coerceIn(40, 200) },
                onApplyAndPlay = {
                    val tune = activeTune ?: return@MelodySoundSheet
                    showSoundSheet = false
                    scope.launch { playTune(tune, currentInst, currentBpm, isLooping) }
                },
                onDismiss = { showSoundSheet = false },
            )

            MelodyCustomScoreSheet(
                visible = showCustomSheet,
                overlayHazeState = overlayHazeState,
                title = customTitleDraft,
                description = customDescDraft,
                abc = customAbcDraft,
                saving = isSavingCustom,
                onTitleChange = { customTitleDraft = it },
                onDescriptionChange = { customDescDraft = it },
                onAbcChange = { customAbcDraft = it },
                onSave = {
                    val abc = customAbcDraft.trim()
                    if (abc.isEmpty()) {
                        toaster.show("记谱代码不能为空", type = ToastType.Warning)
                        return@MelodyCustomScoreSheet
                    }
                    val title = customTitleDraft.trim().ifBlank { "自创乐谱" }
                    val desc = customDescDraft.trim().ifBlank { "用户自创记谱" }
                    scope.launch {
                        isSavingCustom = true
                        try {
                            val savedJson = withContext(Dispatchers.IO) {
                                store.saveTune(
                                    JSONObject()
                                        .put("title", title)
                                        .put("instrument", currentInst)
                                        .put("bpm", currentBpm)
                                        .put("description", desc)
                                        .put("abc_code", abc),
                                )
                            }
                            loadLibrary()
                            selectTune(
                                MelodyTune(
                                    id = savedJson.getString("id"),
                                    title = savedJson.getString("title"),
                                    instrument = normalizeMelodyInst(savedJson.optString("instrument")),
                                    bpm = savedJson.optInt("bpm", currentBpm),
                                    description = savedJson.optString("description"),
                                    abcCode = savedJson.getString("abc_code"),
                                    isPreset = false,
                                ),
                                resetFlip = true,
                            )
                            showCustomSheet = false
                            toaster.show("已保存乐谱《$title》", type = ToastType.Success)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            toaster.show(e.message ?: "保存失败", type = ToastType.Error)
                        } finally {
                            isSavingCustom = false
                        }
                    }
                },
                onDismiss = { if (!isSavingCustom) showCustomSheet = false },
            )

            val retainedDelete = rememberRetainedState(deleteCandidate)
            FrostedOverlayDialog(
                visible = deleteCandidate != null,
                overlayHazeState = overlayHazeState,
                onDismissRequest = { deleteCandidate = null },
            ) {
                Text(
                    text = "删除这首乐谱？",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (retainedDelete?.isPreset == true) {
                        "将从曲库中隐藏内置乐谱《${retainedDelete.title}》。"
                    } else {
                        "将永久删除自创乐谱《${retainedDelete?.title.orEmpty()}》。"
                    },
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
                        onClick = { deleteCandidate = null },
                        modifier = Modifier.weight(1f),
                    )
                    FrostedGlassButton(
                        text = "确认删除",
                        tone = FrostedButtonTone.Destructive,
                        onClick = {
                            val target = retainedDelete ?: return@FrostedGlassButton
                            deleteCandidate = null
                            if (tunes.size <= 1) {
                                toaster.show("至少保留一首乐谱", type = ToastType.Warning)
                                return@FrostedGlassButton
                            }
                            scope.launch {
                                try {
                                    if (playback.activeId == target.id) {
                                        MusicPlayerService.stop(context, "melody:${target.id}")
                                    }
                                    if (target.isPreset) {
                                        val updated = hiddenPresets + target.id
                                        hiddenPresets = updated
                                        saveHiddenPresetIds(context, updated)
                                    } else {
                                        withContext(Dispatchers.IO) { store.deleteTune(target.id) }
                                    }
                                    loadLibrary()
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    toaster.show("已删除乐谱", type = ToastType.Success)
                                } catch (e: Exception) {
                                    toaster.show(e.message ?: "删除失败", type = ToastType.Error)
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(horizontal = 16.dp)
                .padding(top = 6.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. 首屏主舞台：双面可翻转磨砂玻璃乐谱卡（正面真五线谱 + 四栏乐理，背面纯粹创作手记）
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                if (activeTune != null) {
                    MelodyFlipScoreCard(
                        tune = activeTune,
                        tuneIndex = activeIndex,
                        currentInst = currentInst,
                        currentBpm = currentBpm,
                        isPlaying = isPlaying,
                        isSynthesizing = isSynthesizing,
                        isExporting = isExporting,
                        isFlipped = isCardFlipped,
                        onToggleFlip = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            isCardFlipped = !isCardFlipped
                        },
                        onExport = { exportTune(activeTune) },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    FrostedGlassCard(
                        modifier = Modifier.fillMaxSize(),
                        shape = RoundedCornerShape(28.dp),
                        contentPadding = PaddingValues(24.dp),
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(28.dp),
                                strokeWidth = 2.4.dp,
                                color = MaterialTheme.chatUiTokens.accentHighlight,
                            )
                        }
                    }
                }
            }

            // 2. 底部播控区（进度条 + 单行五键：循环 · 上一首 · 播放/暂停 · 下一首 · 调音）
            val isCustomTuning = activeTune != null &&
                (currentInst != normalizeMelodyInst(activeTune.instrument) || currentBpm != activeTune.bpm.coerceIn(40, 200))
            MelodyPlayerControlBar(
                tune = activeTune,
                playback = playback,
                isSelectedActive = isSelectedActive,
                isPlaying = isPlaying,
                isSynthesizing = isSynthesizing,
                isLooping = isLooping,
                isCustomTuning = isCustomTuning,
                canStep = tunes.size > 1,
                onToggleLoop = {
                    isLooping = !isLooping
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (isSelectedActive) {
                        MusicPlayerService.setPlaylistRepeat(context, isLooping, "melody:${activeTune.id}")
                    }
                },
                onPrevious = { stepTune(-1) },
                onTogglePlay = { togglePlayback() },
                onNext = { stepTune(1) },
                onSeekTo = { posMs ->
                    if (isSelectedActive && playback.durationMs > 0) {
                        MusicPlayerService.seekTo(context, posMs, "melody:${activeTune.id}")
                        playback = playback.copy(positionMs = posMs)
                    }
                },
                onOpenSoundSheet = { showSoundSheet = true },
            )
        }
    }
}

/**
 * 双面可翻转磨砂玻璃乐谱卡：
 * - 正面：全宽曲名 + 唯一真实矢量五线谱视窗 + 横向四栏乐理铭牌（乐器/拍号/调式/速度）
 * - 背面：纯粹的完整创作手记正文 + 导出音频（与正面零重复）
 */
@Composable
private fun MelodyFlipScoreCard(
    tune: MelodyTune,
    tuneIndex: Int,
    currentInst: String,
    currentBpm: Int,
    isPlaying: Boolean,
    isSynthesizing: Boolean,
    isExporting: Boolean,
    isFlipped: Boolean,
    onToggleFlip: () -> Unit,
    onExport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens
    val density = LocalDensity.current
    val flipAngle by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.84f, stiffness = 320f),
        label = "melodyCardFlip",
    )
    val showFront = flipAngle <= 90f

    val meterText = remember(tune.abcCode) { formatMeterLabel(tune.abcCode) }
    val keyText = remember(tune.abcCode) { formatKeyLabel(tune.abcCode) }
    val statusText = when {
        isSynthesizing -> "合成中…"
        isPlaying -> "正在演奏"
        else -> "静候起音"
    }

    Box(
        modifier = modifier.graphicsLayer {
            rotationY = flipAngle
            cameraDistance = 14f * density.density
        },
    ) {
        // 正面（保持 WebView 存活但翻到背面时隐藏，避免二次加载闪烁）
        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(if (showFront) 1f else 0f)
                .graphicsLayer { alpha = if (showFront) 1f else 0f },
        ) {
            FrostedGlassCard(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(28.dp),
                containerColor = if (isDark) Color(0xFF171A24) else Color.White,
                surfaceAlpha = if (isDark) 0.22f else null,
                sheenAlphaScale = if (isDark) 0.55f else null,
                shadowElevation = 10.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                val frontInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = frontInteraction,
                            indication = null,
                            enabled = showFront,
                            onClick = onToggleFlip,
                        ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                    ) {
                        // 1. 状态与全宽多行曲名
                        Text(
                            text = "第 ${tuneIndex + 1} 曲 · $statusText",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = tune.title,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = FontFamily.Serif,
                                fontSize = 21.sp,
                                lineHeight = 29.sp,
                                letterSpacing = (-0.2).sp,
                            ),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        // 2. 唯一矢量五线谱视窗（支持垂直滚动全曲，演奏时柔光轻扫）
                        BoxWithConstraints(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(vertical = 14.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    if (isDark) Color.White.copy(alpha = 0.055f) else Color.White.copy(alpha = 0.42f),
                                )
                                .border(0.7.dp, tokens.hairlineDivider, RoundedCornerShape(18.dp)),
                        ) {
                            val boxWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                            if (isPlaying && showFront) {
                                val sweepTransition = rememberInfiniteTransition(label = "scoreSweep")
                                val sweepProgress by sweepTransition.animateFloat(
                                    initialValue = -0.45f,
                                    targetValue = 1.45f,
                                    animationSpec = infiniteRepeatable(
                                        animation = tween(durationMillis = 4800, easing = LinearEasing),
                                        repeatMode = RepeatMode.Restart,
                                    ),
                                    label = "scoreSweepProgress",
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            translationX = sweepProgress * boxWidthPx
                                        }
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(
                                                    Color.Transparent,
                                                    tokens.accentHighlight.copy(alpha = if (isDark) 0.14f else 0.10f),
                                                    Color.Transparent,
                                                ),
                                            ),
                                        ),
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                contentAlignment = Alignment.TopCenter,
                            ) {
                                AbcScoreWebView(
                                    abcCode = tune.abcCode,
                                    isVisible = showFront,
                                    onTap = onToggleFlip,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }

                        // 3. 唯一横向四栏铭牌（乐器 · 拍号 · 调式 · 速度）
                        HorizontalDivider(thickness = 0.6.dp, color = tokens.hairlineDivider)
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MelodySpecCell(
                                label = "乐器",
                                value = instrumentLabel(currentInst),
                                valueColor = tokens.accentHighlight,
                                modifier = Modifier.weight(1f),
                            )
                            MelodySpecDivider(tokens.hairlineDivider)
                            MelodySpecCell(
                                label = "拍号",
                                value = meterText,
                                modifier = Modifier.weight(1f),
                            )
                            MelodySpecDivider(tokens.hairlineDivider)
                            MelodySpecCell(
                                label = "调式",
                                value = keyText,
                                modifier = Modifier.weight(1f),
                            )
                            MelodySpecDivider(tokens.hairlineDivider)
                            MelodySpecCell(
                                label = "速度",
                                value = "$currentBpm 拍/分",
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    // 右下角微妙玻璃折角（无文字无按钮的轻拟物翻面暗示）
                    Canvas(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(24.dp),
                    ) {
                        val foldPath = Path().apply {
                            moveTo(size.width, 0f)
                            lineTo(size.width, size.height)
                            lineTo(0f, size.height)
                            close()
                        }
                        drawPath(
                            path = foldPath,
                            color = if (isDark) {
                                Color.White.copy(alpha = 0.06f)
                            } else {
                                tokens.accentHighlight.copy(alpha = 0.06f)
                            },
                        )
                        drawLine(
                            color = tokens.hairlineDivider,
                            start = Offset(size.width, 0f),
                            end = Offset(0f, size.height),
                            strokeWidth = 0.9.dp.toPx(),
                        )
                    }
                }
            }
        }

        // 背面（纯粹的创作手记 + 导出音频，零重复参数与五线谱）
        if (!showFront) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(2f)
                    .graphicsLayer { rotationY = 180f },
            ) {
                FrostedGlassCard(
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(28.dp),
                    containerColor = if (isDark) Color(0xFF171A24) else Color.White,
                    surfaceAlpha = if (isDark) 0.24f else null,
                    sheenAlphaScale = if (isDark) 0.55f else null,
                    shadowElevation = 10.dp,
                    contentPadding = PaddingValues(0.dp),
                ) {
                    val backInteraction = remember { MutableInteractionSource() }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                interactionSource = backInteraction,
                                indication = null,
                                onClick = onToggleFlip,
                            )
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                    ) {
                        Text(
                            text = "创作手记",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.accentHighlight,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = tune.title,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = FontFamily.Serif,
                                fontSize = 19.sp,
                                lineHeight = 27.sp,
                            ),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(14.dp))
                        HorizontalDivider(thickness = 0.6.dp, color = tokens.hairlineDivider)

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = 16.dp),
                        ) {
                            Text(
                                text = tune.description.ifBlank { "这首乐曲暂未留下创作手记。" },
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = FontFamily.Serif,
                                    fontSize = 15.sp,
                                    lineHeight = 29.sp,
                                ),
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                            )
                        }

                        HorizontalDivider(thickness = 0.6.dp, color = tokens.hairlineDivider)
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FrostedGlassPill(
                                emphasized = true,
                                enabled = !isExporting,
                                onClick = onExport,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                            ) {
                                Icon(
                                    imageVector = HugeIcons.Download04,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = if (isExporting) "导出中…" else "导出音频",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MelodySpecCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
            maxLines = 1,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.5.sp,
                fontFeatureSettings = "tnum",
            ),
            fontWeight = FontWeight.SemiBold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MelodySpecDivider(color: Color) {
    Box(
        modifier = Modifier
            .width(0.6.dp)
            .height(26.dp)
            .background(color),
    )
}

@Composable
private fun MelodyPlayerControlBar(
    tune: MelodyTune?,
    playback: MelodyPlaybackSnapshot,
    isSelectedActive: Boolean,
    isPlaying: Boolean,
    isSynthesizing: Boolean,
    isLooping: Boolean,
    isCustomTuning: Boolean,
    canStep: Boolean,
    onToggleLoop: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Int) -> Unit,
    onOpenSoundSheet: () -> Unit,
) {
    val positionMs = if (isSelectedActive) playback.positionMs else 0
    val durationMs = if (isSelectedActive) playback.durationMs else 0
    var draggingFraction by remember(tune?.id) { mutableStateOf<Float?>(null) }
    val displayFraction = draggingFraction ?: if (durationMs > 0) {
        (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
    } else 0f
    val displayPosMs = if (draggingFraction != null && durationMs > 0) {
        ((draggingFraction ?: 0f) * durationMs).roundToInt()
    } else {
        positionMs
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            MelodyProgressBar(
                progress = displayFraction,
                enabled = isSelectedActive && durationMs > 0,
                onScrub = { draggingFraction = it },
                onScrubFinished = { frac ->
                    draggingFraction = null
                    if (durationMs > 0) onSeekTo((frac * durationMs).roundToInt())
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
                    text = formatMelodyDuration(displayPosMs),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = formatMelodyDuration(durationMs),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            FrostedCircleIconButton(
                icon = HugeIcons.Repeat,
                contentDescription = if (isLooping) "单曲循环" else "单次演奏",
                tone = if (isLooping) FrostedButtonTone.Accent else FrostedButtonTone.Neutral,
                useLiveBlur = false,
                size = 42.dp,
                iconSize = 18.dp,
                onClick = onToggleLoop,
            )

            FrostedCircleIconButton(
                icon = HugeIcons.Previous,
                contentDescription = "上一首",
                enabled = canStep && !isSynthesizing,
                useLiveBlur = false,
                size = 44.dp,
                iconSize = 19.dp,
                onClick = onPrevious,
            )

            MelodyPlayButton(
                isPlaying = isPlaying,
                isSynthesizing = isSynthesizing,
                enabled = tune != null,
                onClick = onTogglePlay,
            )

            FrostedCircleIconButton(
                icon = HugeIcons.Next,
                contentDescription = "下一首",
                enabled = canStep && !isSynthesizing,
                useLiveBlur = false,
                size = 44.dp,
                iconSize = 19.dp,
                onClick = onNext,
            )

            FrostedGlassPill(
                emphasized = isCustomTuning,
                enabled = tune != null,
                useLiveBlur = false,
                onClick = onOpenSoundSheet,
                modifier = Modifier.height(42.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
            ) {
                Text(
                    text = "调音",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isCustomTuning) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun MelodyPlayButton(
    isPlaying: Boolean,
    isSynthesizing: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val tokens = MaterialTheme.chatUiTokens
    val isDark = LocalDarkMode.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !isSynthesizing) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 520f),
        label = "melodyPlayScale",
    )
    val glowPulse = rememberInfiniteTransition(label = "melodyGlow")
    val glowPhase by glowPulse.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "melodyGlowPhase",
    )
    val fillBrush = remember(tokens.accentHighlight, isDark) {
        if (isDark) {
            Brush.linearGradient(
                colors = listOf(
                    lerp(tokens.accentHighlight, Color.White, 0.24f),
                    lerp(tokens.accentHighlight, Color(0xFFFAD0E4), 0.28f),
                ),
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
        modifier = Modifier.size(58.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (isDark && isPlaying) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        val s = 1.12f + glowPhase * 0.14f
                        scaleX = s
                        scaleY = s
                        alpha = 0.22f + glowPhase * 0.16f
                    }
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(tokens.accentHighlight, Color.Transparent),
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
            shadowElevation = if (isDark) 8.dp else 6.dp,
            border = BorderStroke(0.9.dp, Color.White.copy(alpha = if (isDark) 0.42f else 0.65f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(fillBrush)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        enabled = enabled && !isSynthesizing,
                        onClick = onClick,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (isSynthesizing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.2.dp,
                        color = iconTint,
                    )
                } else {
                    AnimatedContent(
                        targetState = isPlaying,
                        transitionSpec = {
                            (fadeIn(tween(140)) + scaleIn(initialScale = 0.85f)) togetherWith
                                (fadeOut(tween(100)) + scaleOut(targetScale = 0.85f))
                        },
                        label = "melodyPlayPauseIcon",
                    ) { playing ->
                        Icon(
                            imageVector = if (playing) HugeIcons.Pause else HugeIcons.Play,
                            contentDescription = if (playing) "暂停" else "播放",
                            tint = iconTint,
                            modifier = Modifier.size(23.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MelodyProgressBar(
    progress: Float,
    enabled: Boolean,
    onScrub: (Float) -> Unit,
    onScrubFinished: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens
    var isDragging by remember { mutableStateOf(false) }
    val latestOnScrub by rememberUpdatedState(onScrub)
    val latestOnFinished by rememberUpdatedState(onScrubFinished)
    val thumbScale by animateFloatAsState(
        targetValue = if (isDragging) 1.45f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 480f),
        label = "melodyThumbScale",
    )

    val trackInactive = if (isDark) Color.White.copy(alpha = 0.13f) else Color.Black.copy(alpha = 0.09f)
    val activeColors = remember(isDark, tokens.accentHighlight) {
        if (isDark) {
            listOf(tokens.accentHighlight, Color(0xFFF2B8DA), Color(0xFFFFE2A1))
        } else {
            listOf(tokens.accentHighlight, lerp(tokens.accentHighlight, Color(0xFFD899B8), 0.35f))
        }
    }

    Box(
        modifier = modifier
            .height(24.dp)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val width = size.width.toFloat().coerceAtLeast(1f)
                    var lastFrac = (down.position.x / width).coerceIn(0f, 1f)
                    isDragging = true
                    latestOnScrub(lastFrac)
                    horizontalDrag(down.id) { change ->
                        change.consume()
                        lastFrac = (change.position.x / width).coerceIn(0f, 1f)
                        latestOnScrub(lastFrac)
                    }
                    isDragging = false
                    latestOnFinished(lastFrac)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val midY = size.height / 2f
            val trackH = 4.5.dp.toPx()
            val corner = CornerRadius(trackH / 2f, trackH / 2f)
            val clamped = progress.coerceIn(0f, 1f)
            val activeW = size.width * clamped

            drawRoundRect(
                color = if (enabled) trackInactive else trackInactive.copy(alpha = 0.55f),
                topLeft = Offset(0f, midY - trackH / 2f),
                size = Size(size.width, trackH),
                cornerRadius = corner,
            )

            if (activeW > 0.5f) {
                val activeBrush = Brush.horizontalGradient(
                    colors = if (enabled) activeColors else listOf(
                        tokens.accentHighlight.copy(alpha = 0.35f),
                        tokens.accentHighlight.copy(alpha = 0.35f),
                    ),
                    startX = 0f,
                    endX = size.width,
                )
                drawRoundRect(
                    brush = activeBrush,
                    topLeft = Offset(0f, midY - trackH / 2f),
                    size = Size(activeW, trackH),
                    cornerRadius = corner,
                )
            }

            if (enabled) {
                val thumbX = activeW.coerceIn(5.dp.toPx(), (size.width - 5.dp.toPx()).coerceAtLeast(5.dp.toPx()))
                val baseRadius = 5.dp.toPx() * thumbScale
                drawCircle(
                    color = tokens.accentHighlight.copy(alpha = if (isDragging) 0.32f else 0.18f),
                    radius = baseRadius * 1.9f,
                    center = Offset(thumbX, midY),
                )
                drawCircle(
                    color = if (isDark) Color(0xFFFFF8E8) else Color.White,
                    radius = baseRadius,
                    center = Offset(thumbX, midY),
                )
                drawCircle(
                    color = tokens.accentHighlight,
                    radius = baseRadius * 0.45f,
                    center = Offset(thumbX, midY),
                )
            }
        }
    }
}

@Composable
private fun MelodyLibrarySheet(
    visible: Boolean,
    overlayHazeState: HazeState,
    tunes: List<MelodyTune>,
    currentTuneId: String?,
    playingTuneId: String?,
    onCreateCustom: () -> Unit,
    onSelectAndPlay: (MelodyTune) -> Unit,
    onDeleteTune: (MelodyTune) -> Unit,
    onDismiss: () -> Unit,
) {
    val tokens = MaterialTheme.chatUiTokens

    FrostedModalSheet(
        visible = visible,
        overlayHazeState = overlayHazeState,
        title = "曲目典藏",
        showCloseButton = false,
        headerTrailing = {
            FrostedGlassPill(
                emphasized = true,
                onClick = onCreateCustom,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Icon(
                    imageVector = HugeIcons.Add01,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = "自创记谱",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        },
        onDismissRequest = onDismiss,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp),
            contentPadding = PaddingValues(vertical = 4.dp),
        ) {
            itemsIndexed(tunes, key = { _, tune -> tune.id }) { index, tune ->
                val isSelected = tune.id == currentTuneId
                val isPlaying = tune.id == playingTuneId
                MelodySwipeDeleteRow(
                    onDelete = { onDeleteTune(tune) },
                ) { isRevealed, closeMenu ->
                    MelodyTuneRow(
                        tune = tune,
                        isSelected = isSelected,
                        isPlaying = isPlaying,
                        onClick = {
                            if (isRevealed) closeMenu() else onSelectAndPlay(tune)
                        },
                    )
                }
                if (index < tunes.lastIndex) {
                    HorizontalDivider(thickness = 0.6.dp, color = tokens.hairlineDivider)
                }
            }
        }
    }
}

@Composable
private fun MelodySwipeDeleteRow(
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
                        contentDescription = "删除乐谱",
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

@Composable
private fun MelodyTuneRow(
    tune: MelodyTune,
    isSelected: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
) {
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens
    val rowBg by animateColorAsState(
        targetValue = if (isSelected) {
            tokens.accentHighlight.copy(alpha = if (isDark) 0.14f else 0.10f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(180),
        label = "melodyRowBg",
    )
    val meter = remember(tune.abcCode) { formatMeterLabel(tune.abcCode) }
    val key = remember(tune.abcCode) { formatKeyLabel(tune.abcCode) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(rowBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = tune.title,
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Serif),
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (isSelected) tokens.accentHighlight else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${instrumentLabel(tune.instrument)} · $meter · $key · ${tune.bpm} 拍/分" +
                    if (!tune.isPreset) " · 自创" else "",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isPlaying) {
            MelodyWaveBars(
                color = tokens.accentHighlight,
                modifier = Modifier.height(14.dp),
            )
        }
    }
}

@Composable
private fun MelodyWaveBars(
    color: Color,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "melodyWave")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "melodyWavePhase",
    )
    Canvas(modifier = modifier.width(16.dp)) {
        val barWidth = 2.6.dp.toPx()
        val gap = (size.width - barWidth * 3f) / 2f
        floatArrayOf(0f, 0.33f, 0.66f).forEachIndexed { idx, shift ->
            val v = ((sin((phase + shift) * 2.0 * PI) + 1.0) * 0.5).toFloat()
            val barHeight = size.height * (0.28f + v * 0.72f)
            drawRoundRect(
                color = color,
                topLeft = Offset(idx * (barWidth + gap), size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MelodySoundSheet(
    visible: Boolean,
    overlayHazeState: HazeState,
    selectedInst: String,
    bpm: Int,
    defaultBpm: Int,
    isSynthesizing: Boolean,
    onSelectInst: (String) -> Unit,
    onBpmChange: (Int) -> Unit,
    onApplyAndPlay: () -> Unit,
    onDismiss: () -> Unit,
) {
    val tokens = MaterialTheme.chatUiTokens
    val isDark = LocalDarkMode.current
    val uriHandler = LocalUriHandler.current
    var licensesExpanded by rememberSaveable { mutableStateOf(false) }

    FrostedModalSheet(
        visible = visible,
        overlayHazeState = overlayHazeState,
        title = "音色与节拍",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 540.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MELODY_INSTRUMENTS.chunked(2).forEach { rowInstruments ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowInstruments.forEach { inst ->
                            val active = selectedInst == inst.id
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        when {
                                            active -> tokens.accentHighlight.copy(alpha = if (isDark) 0.22f else 0.14f)
                                            isDark -> Color.White.copy(alpha = 0.05f)
                                            else -> Color.White.copy(alpha = 0.42f)
                                        },
                                    )
                                    .border(
                                        0.7.dp,
                                        if (active) tokens.accentHighlight.copy(alpha = 0.45f) else tokens.hairlineDivider,
                                        RoundedCornerShape(14.dp),
                                    )
                                    .clickable { onSelectInst(inst.id) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = inst.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (active) tokens.accentHighlight else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (active) {
                                        Spacer(Modifier.width(4.dp))
                                        Icon(
                                            imageVector = HugeIcons.Tick01,
                                            contentDescription = "已选",
                                            tint = tokens.accentHighlight,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = inst.detail,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (rowInstruments.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 0.6.dp, color = tokens.hairlineDivider)

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "节拍速度",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "$bpm 拍/分",
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.accentHighlight,
                        )
                        if (bpm != defaultBpm) {
                            FrostedGlassPill(
                                onClick = { onBpmChange(defaultBpm) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Text("恢复默认", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FrostedCircleIconButton(
                        icon = HugeIcons.MinusSign,
                        contentDescription = "减慢",
                        useLiveBlur = false,
                        enabled = bpm > 40,
                        size = 34.dp,
                        iconSize = 15.dp,
                        onClick = { onBpmChange(bpm - 4) },
                    )
                    Slider(
                        value = bpm.toFloat(),
                        onValueChange = { onBpmChange(it.roundToInt()) },
                        valueRange = 40f..200f,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = tokens.accentHighlight,
                            activeTrackColor = tokens.accentHighlight,
                            inactiveTrackColor = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f),
                        ),
                    )
                    FrostedCircleIconButton(
                        icon = HugeIcons.Add01,
                        contentDescription = "加快",
                        useLiveBlur = false,
                        enabled = bpm < 200,
                        size = 34.dp,
                        iconSize = 15.dp,
                        onClick = { onBpmChange(bpm + 4) },
                    )
                }
            }

            FrostedGlassButton(
                text = if (isSynthesizing) "正在合成…" else "按当前设置演奏",
                enabled = !isSynthesizing,
                tone = FrostedButtonTone.Accent,
                onClick = onApplyAndPlay,
                modifier = Modifier.fillMaxWidth(),
            )

            // 音色开源许可（随音色设置收纳，不占用首屏）
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { licensesExpanded = !licensesExpanded }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "音色来源与许可",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Icon(
                        imageVector = if (licensesExpanded) HugeIcons.ArrowUp01 else HugeIcons.ArrowDown01,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp),
                    )
                }
                AnimatedVisibility(visible = licensesExpanded) {
                    Column(
                        modifier = Modifier.padding(top = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "古典钢琴：Salamander Grand Piano v3（Alexander Holm，知识共享署名 3.0 协议）。\n" +
                                "琵琶：PipaSet（Yuancheng Wang 等，知识共享署名 4.0 协议）。\n" +
                                "录音经单音截取、单声道转换、重采样与淡出处理，演奏时移调与混音。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 18.sp,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            MelodyLinkPill("钢琴来源") {
                                runCatching { uriHandler.openUri("https://github.com/sfzinstruments/SalamanderGrandPiano") }
                            }
                            MelodyLinkPill("琵琶来源") {
                                runCatching { uriHandler.openUri("https://zenodo.org/records/6760047") }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun MelodyCustomScoreSheet(
    visible: Boolean,
    overlayHazeState: HazeState,
    title: String,
    description: String,
    abc: String,
    saving: Boolean,
    onTitleChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onAbcChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    FrostedModalSheet(
        visible = visible,
        overlayHazeState = overlayHazeState,
        title = "新建自定义乐谱",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            FrostedTextField(
                value = title,
                onValueChange = onTitleChange,
                label = "曲名",
                placeholder = "乐曲名称",
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            FrostedTextField(
                value = description,
                onValueChange = onDescriptionChange,
                label = "创作手记（选填）",
                placeholder = "记录这首曲子的意境、心绪或创作灵感",
                singleLine = false,
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )
            FrostedTextField(
                value = abc,
                onValueChange = onAbcChange,
                label = "记谱代码",
                placeholder = "X:1\nT:曲名\nM:4/4\nL:1/4\nK:C\nC D E F|...",
                singleLine = false,
                minLines = 6,
                maxLines = 11,
                modifier = Modifier.fillMaxWidth(),
            )
            FrostedGlassButton(
                text = if (saving) "保存中…" else "保存并载入乐谱",
                enabled = !saving,
                tone = FrostedButtonTone.Accent,
                onClick = onSave,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun MelodyLinkPill(label: String, onClick: () -> Unit) {
    FrostedGlassPill(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

private const val SCORE_SHEET_HOST = "sheet.studio.local"

private class ScoreSheetBridge(private val onHeightChanged: (Int) -> Unit) {
    @JavascriptInterface
    fun onHeight(heightDp: Int) {
        onHeightChanged(heightDp.coerceIn(96, 1200))
    }
}

/**
 * 轻量级透明五线谱画布：渲染矢量五线谱，配色与系统主题保持一致。
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun AbcScoreWebView(
    abcCode: String,
    isVisible: Boolean,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val inkColor = MaterialTheme.colorScheme.onSurface
    val inkHex = remember(inkColor) {
        String.format("#%06X", 0xFFFFFF and inkColor.toArgb())
    }
    var sheetHeightDp by remember { mutableIntStateOf(160) }
    var pageReady by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    fun pushRender(view: WebView) {
        val quotedAbc = JSONObject.quote(abcCode)
        val quotedColor = JSONObject.quote(inkHex)
        view.evaluateJavascript(
            "window.__renderScore && window.__renderScore($quotedAbc, $quotedColor);",
            null,
        )
    }

    LaunchedEffect(abcCode, inkHex, pageReady) {
        val view = webViewRef ?: return@LaunchedEffect
        if (pageReady) pushRender(view)
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                removeJavascriptInterface("SheetBridge")
                stopLoading()
                destroy()
            }
            webViewRef = null
        }
    }

    val tapInteraction = remember { MutableInteractionSource() }
    Box(modifier = modifier.fillMaxWidth()) {
        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .height(sheetHeightDp.dp),
            factory = { context ->
                WebView(context).apply {
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    isVerticalScrollBarEnabled = false
                    isHorizontalScrollBarEnabled = false
                    isClickable = false
                    isFocusable = false
                    settings.javaScriptEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    addJavascriptInterface(
                        ScoreSheetBridge { h -> post { sheetHeightDp = h } },
                        "SheetBridge",
                    )
                    val html = """
                        <!doctype html>
                        <html>
                        <head>
                        <meta charset="UTF-8">
                        <meta name="viewport" content="width=device-width, initial-scale=1, user-scalable=no">
                        <style>
                          html, body { margin: 0; padding: 0; background: transparent; overflow-x: hidden; }
                          #sheet { width: 100%; padding: 4px 2px; box-sizing: border-box; }
                          #sheet svg { width: 100% !important; height: auto !important; display: block; }
                        </style>
                        <script src="abcjs-basic-min.js"></script>
                        <script>
                          window.__renderScore = function(abc, ink) {
                            var el = document.getElementById('sheet');
                            if (!el) return;
                            el.innerHTML = '';
                            el.style.color = ink;
                            try {
                              ABCJS.renderAbc('sheet', abc, {
                                responsive: 'resize',
                                scale: 0.92,
                                paddingtop: 4,
                                paddingbottom: 4,
                                paddingleft: 6,
                                paddingright: 6,
                                foregroundColor: ink,
                                staffwidth: Math.max(260, (window.innerWidth || 340) - 24)
                              });
                              var svg = el.querySelector('svg');
                              if (svg) {
                                svg.querySelectorAll('path, text, rect, line, polygon').forEach(function(n) {
                                  var fill = n.getAttribute('fill');
                                  if (fill && fill !== 'none') n.setAttribute('fill', ink);
                                  var stroke = n.getAttribute('stroke');
                                  if (stroke && stroke !== 'none') n.setAttribute('stroke', ink);
                                });
                              }
                            } catch (e) {
                              el.textContent = '乐谱渲染异常: ' + e.message;
                            }
                            setTimeout(function() {
                              var h = Math.ceil(el.scrollHeight || 140);
                              if (window.SheetBridge) window.SheetBridge.onHeight(h);
                            }, 40);
                          };
                        </script>
                        </head>
                        <body><div id="sheet"></div></body>
                        </html>
                    """.trimIndent().encodeToByteArray()
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true

                        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse {
                            val uri = request.url
                            if (uri.scheme == "https" && uri.host == SCORE_SHEET_HOST) {
                                when (uri.path) {
                                    "/index.html" -> return WebResourceResponse(
                                        "text/html", "UTF-8", ByteArrayInputStream(html),
                                    )

                                    "/abcjs-basic-min.js" -> return WebResourceResponse(
                                        "application/javascript",
                                        "UTF-8",
                                        context.assets.open("$MELODY_RESOURCES/abcjs-basic-min.js"),
                                    )
                                }
                            }
                            return WebResourceResponse(
                                "text/plain",
                                "UTF-8",
                                404,
                                "Not Found",
                                emptyMap(),
                                ByteArrayInputStream(byteArrayOf()),
                            )
                        }

                        override fun onPageFinished(view: WebView, url: String) {
                            pageReady = true
                        }
                    }
                    webViewRef = this
                    loadUrl("https://$SCORE_SHEET_HOST/index.html")
                }
            },
            update = { view ->
                view.visibility = if (isVisible) View.VISIBLE else View.INVISIBLE
            },
        )
        // 拦截单击用于卡片翻面，同时保持外层垂直滚动顺滑
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable(
                    interactionSource = tapInteraction,
                    indication = null,
                    enabled = isVisible,
                    onClick = onTap,
                ),
        )
    }
}
