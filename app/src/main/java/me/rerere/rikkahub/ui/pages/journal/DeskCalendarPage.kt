/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.ui.pages.journal

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.withTransaction
import coil3.compose.AsyncImage
import coil3.compose.rememberAsyncImagePainter
import com.dokar.sonner.ToastType
import com.jvziyaoyao.scale.image.pager.ImagePager
import com.jvziyaoyao.scale.zoomable.pager.rememberZoomablePagerState
import com.nlf.calendar.Solar
import me.rerere.rikkahub.data.ai.tools.calendarDayBadges
import me.rerere.rikkahub.data.ai.tools.matchesCalendarAnniversary
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import me.rerere.ai.provider.ProviderManager
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.ArrowLeft01
import me.rerere.hugeicons.stroke.ArrowRight01
import me.rerere.hugeicons.stroke.BookOpen02
import me.rerere.hugeicons.stroke.Calendar03
import me.rerere.hugeicons.stroke.CalendarAdd01
import me.rerere.hugeicons.stroke.CalendarLove01
import me.rerere.hugeicons.stroke.Cancel01
import me.rerere.hugeicons.stroke.Delete01
import me.rerere.hugeicons.stroke.Download01
import me.rerere.hugeicons.stroke.Image02
import me.rerere.hugeicons.stroke.Message01
import me.rerere.hugeicons.stroke.Note01
import me.rerere.hugeicons.stroke.Notification01
import me.rerere.hugeicons.stroke.PencilEdit01
import me.rerere.hugeicons.stroke.Pulse01
import me.rerere.hugeicons.stroke.Sparkles
import me.rerere.hugeicons.stroke.SpoonAndFork
import me.rerere.hugeicons.stroke.StickyNote02
import me.rerere.hugeicons.stroke.SunCloud02
import me.rerere.rikkahub.data.datastore.SettingsStore
import me.rerere.rikkahub.data.datastore.getAssistantById
import me.rerere.rikkahub.data.db.AppDatabase
import me.rerere.rikkahub.data.db.dao.MessageNodeDAO
import me.rerere.rikkahub.data.db.dao.getMessageCountPerDay
import me.rerere.rikkahub.data.diet.DietRepository
import me.rerere.rikkahub.data.files.FilesManager
import me.rerere.rikkahub.data.journal.CalendarChatCandidate
import me.rerere.rikkahub.data.journal.CalendarDayMaterialSummary
import me.rerere.rikkahub.data.journal.CalendarDayQuote
import me.rerere.rikkahub.data.journal.DeskCalendarDiaryGenerator
import me.rerere.rikkahub.data.journal.DeskCalendarDiaryGenerator.toJsonObject
import me.rerere.rikkahub.data.journal.JournalExternalSources
import me.rerere.rikkahub.data.memory.v1.MemoryImageService
import me.rerere.rikkahub.data.repository.ConversationRepository
import me.rerere.rikkahub.service.ChatService
import me.rerere.rikkahub.ui.context.LocalToaster
import me.rerere.rikkahub.ui.components.ui.FrostedAmbientBackdrop
import me.rerere.rikkahub.ui.components.ui.FrostedButtonTone
import me.rerere.rikkahub.ui.components.ui.FrostedCheckRow
import me.rerere.rikkahub.ui.components.ui.FrostedCircleIconButton
import me.rerere.rikkahub.ui.components.ui.FrostedFloatingDock
import me.rerere.rikkahub.ui.components.ui.FrostedGlassButton
import me.rerere.rikkahub.ui.components.ui.FrostedGlassCard
import me.rerere.rikkahub.ui.components.ui.FrostedGlassPill
import me.rerere.rikkahub.ui.components.ui.FrostedModalSheet
import me.rerere.rikkahub.ui.components.ui.FrostedOverlayDialog
import me.rerere.rikkahub.ui.components.ui.FrostedPageScaffold
import me.rerere.rikkahub.ui.components.ui.FrostedTextField
import me.rerere.rikkahub.ui.components.ui.FrostedTopBar
import me.rerere.rikkahub.ui.components.ui.rememberRetainedState
import me.rerere.rikkahub.ui.components.ui.shouldEnableFrostedBlur
import me.rerere.rikkahub.ui.components.ui.warmGoldFromTertiary
import me.rerere.rikkahub.ui.theme.LocalDarkMode
import me.rerere.rikkahub.ui.theme.chatUiTokens
import org.koin.compose.koinInject
import java.time.LocalDate
import java.time.MonthDay
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.uuid.Uuid

private val firstDay = LocalDate.of(1900, 1, 1)
private val lastDay = LocalDate.of(2099, 12, 31)
private fun LocalDate.page() = (toEpochDay() - firstDay.toEpochDay()).toInt()
private fun Int.date() = firstDay.plusDays(toLong())
private fun JsonObject?.str(key: String) = (this?.get(key) as? JsonPrimitive)?.contentOrNull
private fun JsonObject?.number(key: String) = str(key)?.toLongOrNull() ?: 0L

private data class DayCalendarMeta(
    val lunarLabel: String,
    val badges: List<String>,
)

private data class DayPhotoItem(
    val imageId: String,
    val uri: String,
    val isManualJournal: Boolean,
)

private data class DayActivitySummary(
    val photos: List<DayPhotoItem>,
    val photoCount: Int,
    val messageCount: Int,
)

private data class PhotoPreviewState(
    val dayId: String,
    val photos: List<DayPhotoItem>,
    val initialIndex: Int,
)

private data class CalendarAnniversaryEntry(
    val date: LocalDate,
    val name: String,
    val yearly: Boolean,
)

private data class DeckSlotRenderState(
    val dayIndex: Int,
    val zIndex: Float,
    val translationX: Float,
    val translationY: Float,
    val rotationZ: Float,
    val scale: Float,
    val cardAlpha: Float,
    val contentAlpha: Float,
    val isInteractive: Boolean,
    val ringHighlightShift: Float,
)

@OptIn(ExperimentalMaterial3Api::class)
@Suppress("UNUSED_PARAMETER")
@Composable
fun DeskCalendarPage(
    conversationId: String,
    initialDate: String?,
    onBack: () -> Unit,
    onOpenJournal: (String, Boolean) -> Unit = { _, _ -> },
    onOpenDiet: (String) -> Unit = {},
    onOpenHealth: () -> Unit = {},
) {
    val today = remember { LocalDate.now() }
    val todayPage = remember(today) { today.page() }
    val maxPage = remember { lastDay.page() }
    val startingDay = remember(initialDate, today) {
        initialDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: today
    }

    var currentDayIndex by rememberSaveable { mutableIntStateOf(startingDay.coerceIn(firstDay, lastDay).page()) }
    var lastFlipDirection by remember { mutableIntStateOf(1) }
    var overrideTargetPage by remember { mutableStateOf<Int?>(null) }
    var isCommitting by remember { mutableStateOf(false) }
    var pendingCommitTarget by remember { mutableStateOf<Int?>(null) }
    var commitJob by remember { mutableStateOf<Job?>(null) }
    val deckProgress = remember { Animatable(0f) }

    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val toaster = LocalToaster.current
    val messageDao = koinInject<MessageNodeDAO>()
    val journal = koinInject<MemoryImageService>()
    val database = koinInject<AppDatabase>()
    val settingsStore = koinInject<SettingsStore>()
    val providerManager = koinInject<ProviderManager>()
    val conversationRepository = koinInject<ConversationRepository>()
    val dietRepository = koinInject<DietRepository>()
    val chatService = koinInject<ChatService>()
    val filesManager = koinInject<FilesManager>()
    val settings by settingsStore.settingsFlow.collectAsState()

    val conversation = remember(conversationId) {
        chatService.getConversationFlow(Uuid.parse(conversationId)).value
    }
    val assistantId = conversation.assistantId.toString()
    val userName = settings.displaySetting.userNickname.ifBlank { "我" }
    val assistantName = settings.getAssistantById(conversation.assistantId)?.name?.ifBlank { "AI" } ?: "AI"

    var pickingDate by rememberSaveable { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    var draftDayId by rememberSaveable { mutableStateOf<String?>(null) }
    var draftTitle by rememberSaveable { mutableStateOf("") }
    var draftContent by rememberSaveable { mutableStateOf("") }
    var draftQuote by remember { mutableStateOf<CalendarDayQuote?>(null) }
    var aiSheetDayId by rememberSaveable { mutableStateOf<String?>(null) }
    var aiSupplement by rememberSaveable { mutableStateOf("") }
    var aiLockedQuote by remember { mutableStateOf<CalendarDayQuote?>(null) }
    var aiGeneratingDayId by remember { mutableStateOf<String?>(null) }
    var aiGeneratingStatus by remember { mutableStateOf("") }
    var quotePickerDayId by remember { mutableStateOf<String?>(null) }
    var quotePickerCurrent by remember { mutableStateOf<CalendarDayQuote?>(null) }
    var quotePickerOnResult by remember { mutableStateOf<((CalendarDayQuote?) -> Unit)?>(null) }
    var photoAddTargetDayId by remember { mutableStateOf<String?>(null) }
    var photoPreview by remember { mutableStateOf<PhotoPreviewState?>(null) }
    var anniversaryDayId by rememberSaveable { mutableStateOf<String?>(null) }
    var anniversaryName by rememberSaveable { mutableStateOf("") }
    var anniversaryYearly by rememberSaveable { mutableStateOf(true) }
    var working by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var activeAnnotations by remember { mutableStateOf<Pair<String, List<JsonObject>>?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents(),
    ) { uris ->
        val targetDay = photoAddTargetDayId ?: return@rememberLauncherForActivityResult
        photoAddTargetDayId = null
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            working = true
            try {
                var addedCount = 0
                withContext(Dispatchers.IO) {
                    uris.forEach { uri ->
                        val bytes = runCatching {
                            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        }.getOrNull() ?: return@forEach
                        if (bytes.isNotEmpty()) {
                            journal.saveJournalImage(bytes, targetDay)
                            addedCount++
                        }
                    }
                }
                if (addedCount > 0) {
                    revision++
                    toaster.show("已添加 $addedCount 张图片", type = ToastType.Success)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "添加图片失败"
            } finally {
                working = false
            }
        }
    }

    val currentDay = currentDayIndex.date()
    val currentDayId = currentDay.toString()

    val markedDays by produceState<Pair<Set<String>, Set<String>>>(emptySet<String>() to emptySet(), pickingDate, revision) {
        if (!pickingDate) return@produceState
        val writtenDays = (journal.listDocuments("day") as? JsonArray).orEmpty().mapNotNull { row ->
            val entry = row as? JsonObject
            val data = entry?.get("data") as? JsonObject
            val body = (data?.get("text") as? JsonObject).str("p1")
            val photos = data?.get("photos") as? JsonArray
            val title = data.str("title")
            entry.str("id").takeIf {
                !body.isNullOrBlank() || photos.orEmpty().isNotEmpty() ||
                    (data.str("status") == "done" && !title.isNullOrBlank() && title != "未命名的一页")
            }
        }.toSet()
        val laidOutDays = (journal.listDocuments("page") as? JsonArray).orEmpty().mapNotNull { row ->
            val entry = row as? JsonObject
            val page = entry?.get("data") as? JsonObject
            val title = page.str("title")?.trim()
            val hasStickers = (page?.get("stk") as? JsonArray).orEmpty().filterIsInstance<JsonObject>().any {
                it.str("me1").let { flag -> flag.isNullOrEmpty() || flag == "false" || flag == "0" } &&
                    (it.str("c") != "kao" || !it.str("m").isNullOrBlank())
            }
            entry.str("id").takeIf {
                !page.str("body").isNullOrBlank() || hasStickers ||
                    (!title.isNullOrEmpty() && title != "未命名的一页")
            }
        }.toSet()
        val annotated = (journal.listDocuments("notes", preserveDate = true) as? JsonArray).orEmpty()
            .mapNotNull { row ->
                val note = (row as? JsonObject)?.get("data") as? JsonObject
                note.str("day").takeIf { !note.str("text").isNullOrBlank() }
            }.toSet()
        value = (writtenDays + laidOutDays) to annotated
    }

    val monthAnniversaries by produceState<List<CalendarAnniversaryEntry>>(
        emptyList(),
        pickingDate,
        revision,
    ) {
        if (!pickingDate) return@produceState
        value = (journal.listDocuments("calendar_anniversary") as? JsonArray).orEmpty()
            .mapNotNull { row ->
                val data = (row as? JsonObject)?.get("data") as? JsonObject ?: return@mapNotNull null
                val name = data.str("name")?.trim()?.takeIf(String::isNotEmpty) ?: return@mapNotNull null
                val parsed = data.str("date")?.let { raw -> runCatching { LocalDate.parse(raw) }.getOrNull() }
                    ?: return@mapNotNull null
                CalendarAnniversaryEntry(
                    date = parsed,
                    name = name,
                    yearly = data.str("yearly") == "true",
                )
            }
    }

    val openCurrentDraft: (String, String, String, CalendarDayQuote?) -> Unit = { dayId, initialTitle, initialBody, initialQuote ->
        draftDayId = dayId
        draftTitle = initialTitle.takeUnless { it == "未命名的一页" }.orEmpty()
        draftContent = initialBody
        draftQuote = initialQuote
    }

    val saveDayQuoteDirectly: (String, CalendarDayQuote?) -> Unit = { targetDayId, quote ->
        scope.launch {
            working = true
            try {
                database.withTransaction {
                    val latest = journal.getDocument("day", targetDayId) as? JsonObject
                    journal.setDocument("day", targetDayId, buildJsonObject {
                        latest?.forEach { (key, value) ->
                            if (key != "chat") put(key, value)
                        }
                        put("day", targetDayId)
                        if (latest == null) {
                            put("title", "未命名的一页")
                            put("status", "done")
                            put("by", "her")
                        }
                        put("ts", System.currentTimeMillis())
                        put("chat", buildJsonArray {
                            quote?.let { add(it.toJsonObject()) }
                        })
                    })
                }
                revision++
                toaster.show(
                    if (quote != null) "已保存当日引用" else "已清除当日引用",
                    type = ToastType.Success,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "保存引用失败"
            } finally {
                working = false
            }
        }
    }

    fun interruptPendingCommitIfNeeded(): Int {
        val pending = pendingCommitTarget
        if (isCommitting && pending != null) {
            commitJob?.cancel()
            commitJob = null
            currentDayIndex = pending
            pendingCommitTarget = null
            overrideTargetPage = null
            isCommitting = false
            scope.launch { deckProgress.snapTo(0f) }
            return pending
        }
        return currentDayIndex
    }

    fun shuffleToPage(targetPage: Int) {
        val baseIndex = interruptPendingCommitIfNeeded()
        val clamped = targetPage.coerceIn(0, maxPage)
        if (clamped == baseIndex) return
        commitJob = scope.launch {
            isCommitting = true
            pendingCommitTarget = clamped
            try {
                val direction = if (clamped > baseIndex) 1 else -1
                lastFlipDirection = direction
                overrideTargetPage = clamped
                deckProgress.snapTo(0f)
                deckProgress.animateTo(
                    targetValue = direction.toFloat(),
                    animationSpec = spring(
                        dampingRatio = 0.88f,
                        stiffness = 340f,
                    ),
                )
                currentDayIndex = clamped
                pendingCommitTarget = null
                overrideTargetPage = null
                deckProgress.snapTo(0f)
                haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
            } finally {
                if (pendingCommitTarget == clamped) {
                    pendingCommitTarget = null
                    overrideTargetPage = null
                    isCommitting = false
                }
            }
        }
    }

    val isDark = LocalDarkMode.current

    BackHandler(enabled = pickingDate) {
        pickingDate = false
    }

    FrostedPageScaffold(
        topBarReservedHeight = 66.dp,
        bottomBarReservedHeight = 88.dp,
        backdrop = { DeskCalendarBackdrop(isDark) },
        overlay = { overlayHazeState ->
            MonthHeatmapSheet(
                visible = pickingDate,
                overlayHazeState = overlayHazeState,
                initialMonth = currentDay.withDayOfMonth(1),
                selectedDay = currentDay,
                today = today,
                anniversaries = monthAnniversaries,
                markedDays = markedDays,
                onSelectDate = { date ->
                    pickingDate = false
                    shuffleToPage(date.page())
                },
                onDismiss = { pickingDate = false },
            )

            val retainedDraftDayId = rememberRetainedState(draftDayId)
            WriteDiarySheet(
                visible = draftDayId != null,
                overlayHazeState = overlayHazeState,
                dayId = retainedDraftDayId.orEmpty(),
                title = draftTitle,
                content = draftContent,
                quote = draftQuote,
                userName = userName,
                assistantName = assistantName,
                working = working,
                onTitleChange = { draftTitle = it },
                onContentChange = { draftContent = it },
                onPickQuote = {
                    val target = draftDayId ?: return@WriteDiarySheet
                    quotePickerDayId = target
                    quotePickerCurrent = draftQuote
                    quotePickerOnResult = { picked -> draftQuote = picked }
                },
                onClearQuote = { draftQuote = null },
                onDismiss = { if (!working) draftDayId = null },
                onSave = {
                    val targetDayId = draftDayId ?: return@WriteDiarySheet
                    scope.launch {
                        working = true
                        try {
                            database.withTransaction {
                                val latest = journal.getDocument("day", targetDayId) as? JsonObject
                                val existingText = latest?.get("text") as? JsonObject
                                val resolvedTitle = draftTitle.trim().ifBlank {
                                    latest.str("title") ?: "未命名的一页"
                                }
                                if (draftContent.isNotBlank() || draftQuote != null || latest != null) {
                                    journal.setDocument("day", targetDayId, buildJsonObject {
                                        latest?.forEach { (key, value) ->
                                            if (key !in setOf("day", "title", "status", "by", "ts", "text", "chat")) {
                                                put(key, value)
                                            }
                                        }
                                        put("day", targetDayId)
                                        put("title", resolvedTitle)
                                        put("status", "done")
                                        put("by", latest.str("by") ?: "her")
                                        put("ts", System.currentTimeMillis())
                                        put("text", buildJsonObject {
                                            existingText?.forEach { (key, value) ->
                                                if (key != "p1") put(key, value)
                                            }
                                            put("p1", draftContent)
                                        })
                                        put("chat", buildJsonArray {
                                            draftQuote?.let { add(it.toJsonObject()) }
                                        })
                                    })
                                }
                            }
                            draftDayId = null
                            revision++
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            error = e.message ?: "保存失败"
                        } finally {
                            working = false
                        }
                    }
                },
            )

            val retainedAiDayId = rememberRetainedState(aiSheetDayId)
            AiWriteDiarySheet(
                visible = aiSheetDayId != null,
                overlayHazeState = overlayHazeState,
                dayId = retainedAiDayId.orEmpty(),
                today = today,
                conversationId = conversationId,
                assistantId = assistantId,
                healthDbPath = settings.systemToolsSetting.gadgetbridgeDbPath,
                userName = userName,
                assistantName = assistantName,
                supplement = aiSupplement,
                lockedQuote = aiLockedQuote,
                generating = aiGeneratingDayId != null,
                onSupplementChange = { aiSupplement = it },
                onPickQuote = {
                    val target = aiSheetDayId ?: return@AiWriteDiarySheet
                    quotePickerDayId = target
                    quotePickerCurrent = aiLockedQuote
                    quotePickerOnResult = { picked -> aiLockedQuote = picked }
                },
                onClearQuote = { aiLockedQuote = null },
                onDismiss = { aiSheetDayId = null },
                onGenerate = {
                    val targetDayId = aiSheetDayId ?: return@AiWriteDiarySheet
                    val supplementCopy = aiSupplement
                    val lockedQuoteCopy = aiLockedQuote
                    aiSheetDayId = null
                    aiSupplement = ""
                    aiLockedQuote = null
                    scope.launch {
                        aiGeneratingDayId = targetDayId
                        aiGeneratingStatus = "正在准备素材…"
                        try {
                            DeskCalendarDiaryGenerator.generateAndSave(
                                context = context,
                                conversationId = conversationId,
                                dayId = targetDayId,
                                userSupplement = supplementCopy,
                                lockedQuote = lockedQuoteCopy,
                                settingsStore = settingsStore,
                                providerManager = providerManager,
                                conversationRepository = conversationRepository,
                                imageService = journal,
                                dietRepository = dietRepository,
                                onStatusChange = { status -> aiGeneratingStatus = status },
                            )
                            revision++
                            toaster.show("已为 $targetDayId 生成日记", type = ToastType.Success)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            error = e.message ?: "AI 生成日记失败"
                        } finally {
                            aiGeneratingDayId = null
                            aiGeneratingStatus = ""
                        }
                    }
                },
            )

            val retainedQuoteDayId = rememberRetainedState(quotePickerDayId)
            QuotePickerSheet(
                visible = quotePickerDayId != null,
                overlayHazeState = overlayHazeState,
                dayId = retainedQuoteDayId.orEmpty(),
                conversationId = conversationId,
                userName = userName,
                assistantName = assistantName,
                currentQuote = quotePickerCurrent,
                onSelectQuote = { picked ->
                    quotePickerOnResult?.invoke(picked)
                    quotePickerDayId = null
                    quotePickerOnResult = null
                },
                onDismiss = {
                    quotePickerDayId = null
                    quotePickerOnResult = null
                },
            )

            photoPreview?.let { previewState ->
                CalendarPhotoPreviewDialog(
                    state = previewState,
                    filesManager = filesManager,
                    onDeleteManualPhoto = { photo ->
                        scope.launch {
                            runCatching {
                                withContext(Dispatchers.IO) {
                                    journal.removeJournalImage(photo.imageId, previewState.dayId)
                                }
                            }.onSuccess {
                                val remaining = previewState.photos.filterNot { it.imageId == photo.imageId }
                                photoPreview = if (remaining.isEmpty()) {
                                    null
                                } else {
                                    previewState.copy(
                                        photos = remaining,
                                        initialIndex = previewState.initialIndex.coerceAtMost(remaining.lastIndex),
                                    )
                                }
                                revision++
                                toaster.show("已移除图片", type = ToastType.Success)
                            }.onFailure {
                                error = it.message ?: "移除图片失败"
                            }
                        }
                    },
                    onDismiss = { photoPreview = null },
                )
            }

            val retainedAnniversaryDayId = rememberRetainedState(anniversaryDayId)
            AddAnniversarySheet(
                visible = anniversaryDayId != null,
                overlayHazeState = overlayHazeState,
                dayId = retainedAnniversaryDayId.orEmpty(),
                name = anniversaryName,
                yearly = anniversaryYearly,
                onNameChange = { anniversaryName = it },
                onYearlyChange = { anniversaryYearly = it },
                onDismiss = { anniversaryDayId = null },
                onSave = {
                    val targetDayId = anniversaryDayId ?: return@AddAnniversarySheet
                    val trimmed = anniversaryName.trim()
                    if (trimmed.isNotEmpty()) {
                        anniversaryDayId = null
                        scope.launch {
                            val key = Uuid.random().toString()
                            journal.setDocument("calendar_anniversary", key, buildJsonObject {
                                put("id", key)
                                put("name", trimmed)
                                put("date", targetDayId)
                                put("yearly", anniversaryYearly)
                            })
                            revision++
                        }
                    }
                },
            )

            val retainedAnnotations = rememberRetainedState(activeAnnotations)
            AnnotationsSheet(
                visible = activeAnnotations != null,
                overlayHazeState = overlayHazeState,
                dayId = retainedAnnotations?.first.orEmpty(),
                annotations = retainedAnnotations?.second.orEmpty(),
                onDismiss = { activeAnnotations = null },
            )

            val retainedError = rememberRetainedState(error)
            FrostedOverlayDialog(
                visible = error != null,
                overlayHazeState = overlayHazeState,
                onDismissRequest = { error = null },
            ) {
                Text(
                    text = "操作未完成",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = retainedError.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(18.dp))
                FrostedGlassButton(
                    text = "知道了",
                    tone = FrostedButtonTone.Accent,
                    onClick = { error = null },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        topBar = {
            FrostedTopBar(
                onBack = onBack,
                title = {
                    FrostedGlassPill(
                        useLiveBlur = true,
                        onClick = { pickingDate = true },
                        modifier = Modifier.height(36.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    ) {
                        Icon(
                            imageVector = HugeIcons.Calendar03,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "${currentDay.year} 年 ${currentDay.monthValue} 月",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "▾",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    AnimatedVisibility(
                        visible = currentDayIndex != todayPage,
                        enter = fadeIn() + scaleIn(initialScale = 0.88f),
                        exit = fadeOut() + scaleOut(targetScale = 0.88f),
                    ) {
                        FrostedGlassPill(
                            useLiveBlur = true,
                            onClick = { shuffleToPage(todayPage) },
                            modifier = Modifier.height(36.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        ) {
                            Text(
                                text = "今天",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            val savedDoc by remember(journal, currentDayId) { journal.observeDocument("day", currentDayId) }
                .collectAsStateWithLifecycle(null)
            val pageDoc by remember(journal, currentDayId) { journal.observeDocument("page", currentDayId) }
                .collectAsStateWithLifecycle(null)
            val savedObj = savedDoc as? JsonObject
            val pageObj = pageDoc as? JsonObject
            val currentBody = remember(savedObj, pageObj) {
                resolveJournalBody(savedObj, pageObj)
            }
            val currentTitle = remember(savedObj, pageObj) {
                pageObj.str("title")?.takeIf(String::isNotBlank) ?: savedObj.str("title").orEmpty()
            }
            val currentQuote = remember(savedObj) {
                DeskCalendarDiaryGenerator.extractDayQuote(savedObj)
            }
            val isGenerating = aiGeneratingDayId != null

            FrostedFloatingDock {
                FrostedGlassPill(
                    emphasized = true,
                    enabled = !working,
                    onClick = { openCurrentDraft(currentDayId, currentTitle, currentBody, currentQuote) },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Icon(
                        imageVector = HugeIcons.PencilEdit01,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = if (currentBody.isBlank()) "写日记" else "编辑日记",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                FrostedGlassPill(
                    enabled = !working && !isGenerating,
                    onClick = {
                        aiSheetDayId = currentDayId
                        aiLockedQuote = null
                    },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Icon(
                        imageVector = HugeIcons.Sparkles,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.chatUiTokens.accentHighlight,
                    )
                    Text(
                        text = if (isGenerating) "生成中…" else "AI 写日记",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                FrostedCircleIconButton(
                    icon = HugeIcons.CalendarAdd01,
                    contentDescription = "添加纪念日",
                    useLiveBlur = false,
                    size = 38.dp,
                    iconSize = 18.dp,
                    onClick = {
                        anniversaryDayId = currentDayId
                        anniversaryName = ""
                        anniversaryYearly = true
                    },
                )
            }
        },
    ) { contentPadding ->
        DeskCalendarCardDeck(
            currentDayIndex = currentDayIndex,
            maxDayIndex = maxPage,
            lastFlipDirection = lastFlipDirection,
            overrideTargetPage = overrideTargetPage,
            deckProgress = deckProgress,
            contentPadding = contentPadding,
            conversationId = conversationId,
            revision = revision,
            onInterruptCommit = { interruptPendingCommitIfNeeded() },
            onCommitDelta = { delta, initialVelocity ->
                val baseIndex = currentDayIndex
                val target = (baseIndex + delta).coerceIn(0, maxPage)
                if (target == baseIndex) return@DeskCalendarCardDeck
                commitJob?.cancel()
                commitJob = scope.launch {
                    isCommitting = true
                    pendingCommitTarget = target
                    try {
                        lastFlipDirection = delta
                        deckProgress.animateTo(
                            targetValue = delta.toFloat(),
                            initialVelocity = initialVelocity,
                            animationSpec = spring(
                                dampingRatio = 0.86f,
                                stiffness = 360f,
                            ),
                        )
                        currentDayIndex = target
                        pendingCommitTarget = null
                        deckProgress.snapTo(0f)
                        haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                    } finally {
                        if (pendingCommitTarget == target) {
                            pendingCommitTarget = null
                            isCommitting = false
                        }
                    }
                }
            },
            onCancelDrag = { initialVelocity ->
                scope.launch {
                    deckProgress.animateTo(
                        targetValue = 0f,
                        initialVelocity = initialVelocity,
                        animationSpec = spring(
                            dampingRatio = 0.82f,
                            stiffness = 460f,
                        ),
                    )
                }
            },
            onRefresh = { revision++ },
            aiGeneratingDayId = aiGeneratingDayId,
            aiGeneratingStatus = aiGeneratingStatus,
            userName = userName,
            assistantName = assistantName,
            onEditDiary = { dayId, title, body, quote -> openCurrentDraft(dayId, title, body, quote) },
            onAddPhoto = { dayId ->
                if (!working) {
                    photoAddTargetDayId = dayId
                    photoPickerLauncher.launch("image/*")
                }
            },
            onPreviewPhotos = { dayId, photos, index ->
                photoPreview = PhotoPreviewState(dayId, photos, index)
            },
            onPickQuote = { dayId, existingQuote ->
                quotePickerDayId = dayId
                quotePickerCurrent = existingQuote
                quotePickerOnResult = { picked -> saveDayQuoteDirectly(dayId, picked) }
            },
            onOpenDiet = onOpenDiet,
            onOpenHealth = onOpenHealth,
            onOpenAnnotations = { dayId, list -> activeAnnotations = dayId to list },
        )
    }
}

/**
 * 台历专属桌面雾面光影底布：
 * 浅色模式下保留桌面质感暖底，同步新版高明度主题暖金与收小半径暮烟紫，凸显实体纸张与叠页层次；
 * 暗色模式沿用标准主题底布。
 */
@Composable
private fun DeskCalendarBackdrop(isDark: Boolean) {
    if (isDark) {
        FrostedAmbientBackdrop()
        return
    }
    val colors = MaterialTheme.colorScheme
    val surfaceMid = colors.surfaceContainer.copy(alpha = 1f)
    val surfaceWarm = colors.surfaceContainerHigh.copy(alpha = 1f)
    val baseTop = androidx.compose.ui.graphics.lerp(surfaceMid, surfaceWarm, 0.32f)
    val baseBottom = androidx.compose.ui.graphics.lerp(surfaceMid, surfaceWarm, 0.40f)
    val topRightWarmGold = remember(colors.tertiary, colors.tertiaryContainer) {
        warmGoldFromTertiary(colors.tertiary, colors.tertiaryContainer)
    }
    val midWarmGold = remember(topRightWarmGold, colors.tertiaryContainer) {
        androidx.compose.ui.graphics.lerp(topRightWarmGold, colors.tertiaryContainer.copy(alpha = 1f), 0.35f)
    }
    val bottomLeftPrimaryGlow = androidx.compose.ui.graphics.lerp(
        colors.primary,
        colors.primaryContainer.copy(alpha = 1f),
        0.16f,
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawWithCache {
                val baseWash = Brush.verticalGradient(
                    colors = listOf(baseTop, surfaceMid, baseBottom),
                )
                val topRightGlow = Brush.radialGradient(
                    0.00f to topRightWarmGold.copy(alpha = 0.34f),
                    0.50f to topRightWarmGold.copy(alpha = 0.15f),
                    1.00f to Color.Transparent,
                    center = Offset(size.width * 0.86f, size.height * 0.14f),
                    radius = size.maxDimension * 0.62f,
                )
                val warmBridgeVeil = Brush.radialGradient(
                    0.00f to midWarmGold.copy(alpha = 0.20f),
                    0.55f to midWarmGold.copy(alpha = 0.07f),
                    1.00f to Color.Transparent,
                    center = Offset(size.width * 0.56f, size.height * 0.44f),
                    radius = size.maxDimension * 0.52f,
                )
                val bottomLeftGlow = Brush.radialGradient(
                    0.00f to bottomLeftPrimaryGlow.copy(alpha = 0.20f),
                    0.48f to bottomLeftPrimaryGlow.copy(alpha = 0.08f),
                    1.00f to Color.Transparent,
                    center = Offset(size.width * 0.08f, size.height * 0.85f),
                    radius = size.maxDimension * 0.46f,
                )
                onDrawBehind {
                    drawRect(baseWash)
                    drawRect(topRightGlow)
                    drawRect(warmBridgeVeil)
                    drawRect(bottomLeftGlow)
                }
            },
    )
}

/**
 * 叠卡抽塞手势引擎：
 * - 左滑（手指往左拖）：把当前页跟手往左抽出并收进叠卡背面，露出后一天
 * - 右滑（手指往右拖）：把前一天从左侧拉出并盖回到叠卡最顶层
 */
@Composable
private fun DeskCalendarCardDeck(
    currentDayIndex: Int,
    maxDayIndex: Int,
    lastFlipDirection: Int,
    overrideTargetPage: Int?,
    deckProgress: Animatable<Float, *>,
    contentPadding: PaddingValues,
    conversationId: String,
    revision: Int,
    aiGeneratingDayId: String?,
    aiGeneratingStatus: String,
    userName: String,
    assistantName: String,
    onInterruptCommit: () -> Int,
    onCommitDelta: (Int, Float) -> Unit,
    onCancelDrag: (Float) -> Unit,
    onRefresh: () -> Unit,
    onEditDiary: (String, String, String, CalendarDayQuote?) -> Unit,
    onAddPhoto: (String) -> Unit,
    onPreviewPhotos: (String, List<DayPhotoItem>, Int) -> Unit,
    onPickQuote: (String, CalendarDayQuote?) -> Unit,
    onOpenDiet: (String) -> Unit,
    onOpenHealth: () -> Unit,
    onOpenAnnotations: (String, List<JsonObject>) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var deckWidthPx by remember { mutableFloatStateOf(0f) }

    val latestCurrent by rememberUpdatedState(currentDayIndex)
    val latestMax by rememberUpdatedState(maxDayIndex)
    val latestInterruptCommit by rememberUpdatedState(onInterruptCommit)

    val progress = deckProgress.value
    val sideReachPx = (deckWidthPx * 0.72f).coerceAtLeast(240f)

    // 计算当前参与叠放展示的卡片槽位（始终预温前后各 1 天以保证滑动零闪烁）
    val prevIndex = (if (overrideTargetPage != null && overrideTargetPage < currentDayIndex) {
        overrideTargetPage
    } else {
        currentDayIndex - 1
    }).takeIf { it >= 0 }

    val nextIndex = (if (overrideTargetPage != null && overrideTargetPage > currentDayIndex) {
        overrideTargetPage
    } else {
        currentDayIndex + 1
    }).takeIf { it <= maxDayIndex }

    val renderStates = buildList {
        if (progress >= 0f) {
            val p = progress.coerceIn(0f, 1f)
            // 预温前一天（静置背面）
            if (prevIndex != null && prevIndex != nextIndex) {
                add(
                    DeckSlotRenderState(
                        dayIndex = prevIndex,
                        zIndex = 0.2f,
                        translationX = 0f,
                        translationY = 0f,
                        rotationZ = 0f,
                        scale = 0.93f,
                        cardAlpha = 0f,
                        contentAlpha = 0f,
                        isInteractive = false,
                        ringHighlightShift = 0f,
                    ),
                )
            }
            // 后一天（位于当前卡正下方，随当前卡左移抽走稳稳浮上顶层）
            if (nextIndex != null) {
                val reveal = ((p - 0.10f) / 0.42f).coerceIn(0f, 1f)
                add(
                    DeckSlotRenderState(
                        dayIndex = nextIndex,
                        zIndex = if (p <= 0.55f) 1.5f else 3.0f,
                        translationX = 0f,
                        translationY = lerp(6f, 0f, p),
                        rotationZ = 0f,
                        scale = lerp(0.945f, 1f, p),
                        cardAlpha = if (p == 0f) 0f else lerp(0.86f, 1f, p),
                        contentAlpha = reveal,
                        isInteractive = false,
                        ringHighlightShift = 0f,
                    ),
                )
            }
            // 当前页：前半程(0..0.55) 1:1 跟手往左抽出；后半程(0.55..1) 切至叠底并顺滑收回背面
            val pullPhase = (p / 0.55f).coerceIn(0f, 1f)
            val tuckPhase = ((p - 0.55f) / 0.45f).coerceIn(0f, 1f)
            val slideRatio = if (p <= 0.55f) pullPhase else (1f - tuckPhase)
            val hideContent = if (p <= 0.42f) 1f else lerp(1f, 0f, ((p - 0.42f) / 0.28f).coerceIn(0f, 1f))
            add(
                DeckSlotRenderState(
                    dayIndex = currentDayIndex,
                    zIndex = if (p <= 0.55f) 3.0f else 0.8f,
                    translationX = -slideRatio * sideReachPx,
                    translationY = 0f,
                    rotationZ = -slideRatio * 4.8f,
                    scale = if (p <= 0.55f) 1f else lerp(1f, 0.93f, tuckPhase),
                    cardAlpha = if (p <= 0.55f) 1f else lerp(1f, 0.72f, tuckPhase),
                    contentAlpha = hideContent,
                    isInteractive = p == 0f,
                    ringHighlightShift = -slideRatio,
                ),
            )
        } else {
            val q = (-progress).coerceIn(0f, 1f)
            // 预温后一天（静置背面）
            if (nextIndex != null && nextIndex != prevIndex) {
                add(
                    DeckSlotRenderState(
                        dayIndex = nextIndex,
                        zIndex = 0.2f,
                        translationX = 0f,
                        translationY = 0f,
                        rotationZ = 0f,
                        scale = 0.93f,
                        cardAlpha = 0f,
                        contentAlpha = 0f,
                        isInteractive = false,
                        ringHighlightShift = 0f,
                    ),
                )
            }
            // 两段式抽卡还位：前半程(0..0.45)前一天从叠卡背后向左侧滑出；后半程(0.45..1)升至顶层并向右拉进屏幕盖住当前卡
            val pullOutPhase = (q / 0.45f).coerceIn(0f, 1f)
            val coverPhase = ((q - 0.45f) / 0.55f).coerceIn(0f, 1f)
            val slideOutRatio = if (q <= 0.45f) pullOutPhase else (1f - coverPhase)

            // 当前页（前半程保持在前一天之上，后半程被前一天覆盖并顺滑退后一层）
            val dimCurrent = if (q <= 0.45f) 1f else lerp(1f, 0f, ((q - 0.45f) / 0.35f).coerceIn(0f, 1f))
            add(
                DeckSlotRenderState(
                    dayIndex = currentDayIndex,
                    zIndex = 1.8f,
                    translationX = 0f,
                    translationY = lerp(0f, 6f, q),
                    rotationZ = 0f,
                    scale = lerp(1f, 0.945f, q),
                    cardAlpha = if (q <= 0.45f) 1f else lerp(1f, 0.78f, coverPhase),
                    contentAlpha = dimCurrent,
                    isInteractive = false,
                    ringHighlightShift = 0f,
                ),
            )
            // 前一天
            if (prevIndex != null) {
                val revealPrev = ((q - 0.28f) / 0.34f).coerceIn(0f, 1f)
                add(
                    DeckSlotRenderState(
                        dayIndex = prevIndex,
                        zIndex = if (q <= 0.45f) 0.8f else 3.0f,
                        translationX = -slideOutRatio * sideReachPx,
                        translationY = 0f,
                        rotationZ = -slideOutRatio * 4.8f,
                        scale = if (q <= 0.45f) lerp(0.93f, 1f, pullOutPhase) else 1f,
                        cardAlpha = when {
                            q == 0f -> 0f
                            q <= 0.45f -> lerp(0.72f, 1f, pullOutPhase)
                            else -> 1f
                        },
                        contentAlpha = revealPrev,
                        isInteractive = false,
                        ringHighlightShift = -slideOutRatio,
                    ),
                )
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { deckWidthPx = it.width.toFloat() }
            .padding(
                top = contentPadding.calculateTopPadding() + 10.dp,
                bottom = contentPadding.calculateBottomPadding() + 14.dp,
            )
            .padding(horizontal = 18.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val velocityTracker = VelocityTracker()
                    var totalDragX = 0f
                    val dragStart = awaitHorizontalTouchSlopOrCancellation(down.id) { change, overSlop ->
                        change.consume()
                        totalDragX = overSlop
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                    }
                    if (dragStart != null) {
                        val activeIndex = latestInterruptCommit()
                        scope.launch { deckProgress.stop() }
                        val dragSpan = (deckWidthPx * 0.78f).coerceAtLeast(280f)
                        val canGoNext = activeIndex < latestMax
                        val canGoPrev = activeIndex > 0
                        var currentDragFraction = 0f

                        fun updateDrag(dx: Float) {
                            totalDragX += dx
                            // 左拖（dx < 0）-> raw > 0（后一天）；右拖（dx > 0）-> raw < 0（前一天）
                            val raw = -totalDragX / dragSpan
                            val clamped = when {
                                raw > 0f && !canGoNext -> (raw * 0.24f).coerceAtMost(0.22f)
                                raw < 0f && !canGoPrev -> (raw * 0.24f).coerceAtLeast(-0.22f)
                                else -> raw.coerceIn(-1f, 1f)
                            }
                            currentDragFraction = clamped
                            scope.launch { deckProgress.snapTo(clamped) }
                        }

                        updateDrag(0f)
                        val finished = horizontalDrag(dragStart.id) { change ->
                            val dx = change.positionChange().x
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            updateDrag(dx)
                        }
                        val vx = velocityTracker.calculateVelocity().x
                        val progressVelocity = (-vx / dragSpan).coerceIn(-6f, 6f)
                        val p = currentDragFraction
                        when {
                            finished && p > 0f && canGoNext && (p > 0.26f || vx < -720f) ->
                                onCommitDelta(1, progressVelocity)
                            finished && p < 0f && canGoPrev && (p < -0.26f || vx > 720f) ->
                                onCommitDelta(-1, progressVelocity)
                            else -> onCancelDrag(progressVelocity)
                        }
                    }
                }
            },
    ) {
        // 固定在桌面底部的叠页底座，给所有抽插卡片提供稳定的实体厚度
        DeskCalendarStackedDeck(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(0f)
                .padding(top = 24.dp),
        )

        renderStates.forEach { state ->
            key(state.dayIndex) {
                val cardDate = state.dayIndex.date()
                val cardId = cardDate.toString()
                CalendarPaper(
                    day = cardDate,
                    today = LocalDate.now(),
                    slotState = state,
                    flipDirection = lastFlipDirection,
                    conversationId = conversationId,
                    revision = revision,
                    isAiGenerating = aiGeneratingDayId == cardId,
                    aiGeneratingStatus = if (aiGeneratingDayId == cardId) aiGeneratingStatus else "",
                    userName = userName,
                    assistantName = assistantName,
                    onRefresh = onRefresh,
                    onEditDiary = { title, body, quote -> onEditDiary(cardId, title, body, quote) },
                    onAddPhoto = { onAddPhoto(cardId) },
                    onPreviewPhotos = { photos, index -> onPreviewPhotos(cardId, photos, index) },
                    onPickQuote = { quote -> onPickQuote(cardId, quote) },
                    onOpenDiet = onOpenDiet,
                    onOpenHealth = onOpenHealth,
                    onOpenAnnotations = { list -> onOpenAnnotations(cardId, list) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CalendarPaper(
    day: LocalDate,
    today: LocalDate,
    slotState: DeckSlotRenderState,
    flipDirection: Int,
    conversationId: String,
    revision: Int,
    isAiGenerating: Boolean,
    aiGeneratingStatus: String,
    userName: String,
    assistantName: String,
    onRefresh: () -> Unit,
    onEditDiary: (String, String, CalendarDayQuote?) -> Unit,
    onAddPhoto: () -> Unit,
    onPreviewPhotos: (List<DayPhotoItem>, Int) -> Unit,
    onPickQuote: (CalendarDayQuote?) -> Unit,
    onOpenDiet: (String) -> Unit,
    onOpenHealth: () -> Unit,
    onOpenAnnotations: (List<JsonObject>) -> Unit,
) {
    val context = LocalContext.current
    val store = koinInject<MemoryImageService>()
    val diet = koinInject<DietRepository>()
    val messageDao = koinInject<MessageNodeDAO>()
    val settingsStore = koinInject<SettingsStore>()
    val chat = koinInject<ChatService>()
    val settings by settingsStore.settingsFlow.collectAsState()
    val scope = rememberCoroutineScope()
    val tokens = MaterialTheme.chatUiTokens
    val isDark = LocalDarkMode.current
    val id = day.toString()

    val savedDocument by remember(store, id) { store.observeDocument("day", id) }.collectAsStateWithLifecycle(null)
    val pageDocument by remember(store, id) { store.observeDocument("page", id) }.collectAsStateWithLifecycle(null)
    val weatherDocument by remember(store, id) { store.observeDocument("wx", id) }.collectAsStateWithLifecycle(null)
    val noteDocument by remember(store, id) { store.observeDocument("calendar_note", id) }
        .collectAsStateWithLifecycle(null)

    val savedDay = savedDocument as? JsonObject
    val page = pageDocument as? JsonObject
    val weather = weatherDocument as? JsonObject ?: savedDay?.get("wx") as? JsonObject
    val note = noteDocument as? JsonObject

    val external by produceState<JsonObject?>(null, id, settings.systemToolsSetting.gadgetbridgeDbPath) {
        value = JournalExternalSources.read(context, id, settings.systemToolsSetting.gadgetbridgeDbPath, diet)
    }

    val activitySummary by produceState(DayActivitySummary(emptyList(), 0, 0), id, revision) {
        val assistant = chat.getConversationFlow(Uuid.parse(conversationId)).value.assistantId.toString()
        val photos = (store.sourcesForDate(id, assistant) as? JsonObject)?.get("photos") as? JsonArray
        val items = photos.orEmpty().mapNotNull { item ->
            val obj = item as? JsonObject ?: return@mapNotNull null
            val imageId = obj.str("id") ?: return@mapNotNull null
            val uri = store.imageFileUri(imageId) ?: return@mapNotNull null
            val sources = (obj["sources"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
            val isManual = obj.str("source") == "journal" || sources.any { it.str("kind") == "journal" }
            DayPhotoItem(imageId = imageId, uri = uri, isManualJournal = isManual)
        }
        val messages = messageDao.getMessageCountPerDay(id).firstOrNull { it.day == id }?.count ?: 0
        value = DayActivitySummary(
            photos = items,
            photoCount = items.size,
            messageCount = messages,
        )
    }

    val annotations by produceState<List<JsonObject>>(emptyList(), id, revision) {
        value = (store.listDocuments("notes", preserveDate = true) as? JsonArray).orEmpty()
            .mapNotNull { (it as? JsonObject)?.get("data") as? JsonObject }
            .filter { it.str("day") == id }
            .filter { !it.str("text").isNullOrBlank() }
    }

    val anniversary by produceState<List<JsonObject>>(emptyList(), id, revision) {
        value = (store.listDocuments("calendar_anniversary") as? JsonArray).orEmpty()
            .mapNotNull { (it as? JsonObject)?.get("data") as? JsonObject }
            .filter { it.matchesCalendarAnniversary(day) }
    }

    var notificationsEnabled by remember {
        mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled())
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    val calendarMeta = remember(day) {
        val solar = Solar.fromYmd(day.year, day.monthValue, day.dayOfMonth)
        val lunar = solar.lunar
        val badges = calendarDayBadges(solar)
        DayCalendarMeta(
            lunarLabel = "农历 ${lunar.monthInChinese}月${lunar.dayInChinese}",
            badges = badges,
        )
    }

    val body = remember(savedDay, page) { resolveJournalBody(savedDay, page) }
    val dayQuote = remember(savedDay) { DeskCalendarDiaryGenerator.extractDayQuote(savedDay) }
    val weekdayText = remember(day) {
        day.format(DateTimeFormatter.ofPattern("EEEE", Locale.SIMPLIFIED_CHINESE))
    }
    val monthAbbr = remember(day) {
        day.format(DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH)).uppercase(Locale.ENGLISH)
    }

    // 卡片落下至顶层时，沿翻页方向给拍立得与留言便签一次轻盈惯性微摆
    val paperImpulse = remember { Animatable(0f) }
    LaunchedEffect(slotState.isInteractive) {
        if (slotState.isInteractive && slotState.ringHighlightShift == 0f) {
            val dir = if (flipDirection >= 0) 1f else -1f
            paperImpulse.snapTo(dir * 1.1f)
            paperImpulse.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.56f,
                    stiffness = 240f,
                ),
            )
        }
    }

    val paperTopBg = if (isDark) Color(0xFF27242A) else Color(0xFFFFFEFA)
    val paperBottomBg = if (isDark) Color(0xFF201D23) else Color(0xFFFAF6EE)
    val paperBorderColor = if (isDark) {
        Color.White.copy(alpha = 0.11f)
    } else {
        Color(0xFFD6CEC2).copy(alpha = 0.72f)
    }
    val paperRuleColor = if (isDark) {
        Color.White.copy(alpha = 0.08f)
    } else {
        Color(0xFF8C7E6E).copy(alpha = 0.14f)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(slotState.zIndex)
            .graphicsLayer {
                transformOrigin = TransformOrigin.Center
                translationX = slotState.translationX
                translationY = slotState.translationY
                rotationZ = slotState.rotationZ
                scaleX = slotState.scale
                scaleY = slotState.scale
                alpha = slotState.cardAlpha
            },
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 12.dp, bottom = 10.dp)
                .shadow(
                    elevation = 16.dp,
                    shape = RoundedCornerShape(22.dp),
                    clip = false,
                    ambientColor = tokens.glassShadowColor,
                    spotColor = tokens.glassShadowColor,
                ),
            shape = RoundedCornerShape(22.dp),
            color = Color.Transparent,
            border = BorderStroke(0.85.dp, paperBorderColor),
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(colors = listOf(paperTopBg, paperBottomBg)))
                    .clipToBounds(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = slotState.contentAlpha }
                        .verticalScroll(rememberScrollState(), enabled = slotState.isInteractive)
                        .padding(top = 30.dp, bottom = 20.dp),
                ) {
                Column(modifier = Modifier.padding(horizontal = 22.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${day.year} · $monthAbbr · $weekdayText",
                            style = MaterialTheme.typography.labelMedium,
                            letterSpacing = 1.2.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (day == today) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        tokens.accentHighlight.copy(alpha = if (isDark) 0.22f else 0.11f),
                                    )
                                    .padding(horizontal = 10.dp, vertical = 3.5.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "TODAY",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.8.sp,
                                    color = if (isDark) {
                                        androidx.compose.ui.graphics.lerp(tokens.accentHighlight, Color.White, 0.24f)
                                    } else {
                                        tokens.accentHighlight
                                    },
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    val temperatures = listOfNotNull(weather.str("lo"), weather.str("hi")).joinToString("–")
                    val conditions = weather.str("description").orEmpty()
                    val weatherLabel = listOf(
                        conditions,
                        temperatures.takeIf(String::isNotBlank)?.plus("℃").orEmpty(),
                    ).filter(String::isNotBlank).joinToString(" ")

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        Text(
                            text = day.dayOfMonth.toString(),
                            style = TextStyle(
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Light,
                                fontSize = 84.sp,
                                lineHeight = 84.sp,
                                letterSpacing = (-3).sp,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        tokens.accentHighlight,
                                        tokens.accentHighlight.copy(alpha = 0.72f),
                                    ),
                                ),
                            ),
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Text(
                                text = calendarMeta.lunarLabel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                            )

                            if (weatherLabel.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        imageVector = HugeIcons.SunCloud02,
                                        contentDescription = null,
                                        tint = tokens.accentHighlight,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Text(
                                        text = weatherLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            if (calendarMeta.badges.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    calendarMeta.badges.forEach { badge ->
                                        FrostedGlassPill(
                                            containerColor = MaterialTheme.colorScheme.primary.copy(
                                                alpha = if (isDark) 0.24f else 0.12f,
                                            ),
                                            contentColor = tokens.accentHighlight,
                                            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 3.dp),
                                        ) {
                                            Text(
                                                text = badge,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Medium,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (anniversary.isNotEmpty()) {
                        Spacer(Modifier.height(14.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            anniversary.forEach { item ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(
                                        alpha = if (isDark) 0.24f else 0.34f,
                                    ),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = HugeIcons.CalendarLove01,
                                            contentDescription = null,
                                            tint = tokens.accentHighlight,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Text(
                                            text = item.str("name").orEmpty(),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (item.str("yearly") == "true") {
                                            Text(
                                                text = "每年",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .clickable(enabled = slotState.isInteractive) {
                                                    scope.launch {
                                                        item.str("id")?.let { store.deleteDocument("calendar_anniversary", it) }
                                                        onRefresh()
                                                    }
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = HugeIcons.Cancel01,
                                                contentDescription = "移除纪念日",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(13.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                DeskCalendarTearDivider(
                    lineColor = paperRuleColor,
                    accentDotColor = tokens.accentHighlight.copy(alpha = if (isDark) 0.40f else 0.34f),
                )
                Spacer(Modifier.height(8.dp))

                Column(modifier = Modifier.padding(horizontal = 22.dp)) {
                    val food = external?.get("food") as? JsonObject
                    val dishes = (food?.get("items") as? JsonArray).orEmpty().mapNotNull {
                        ((it as? JsonArray)?.firstOrNull() as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank)
                    }
                    val health = (external?.get("health") as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
                    val summaryRows = buildList<Triple<ImageVector, String, () -> Unit>> {
                        if (dishes.isNotEmpty()) {
                            add(Triple(HugeIcons.SpoonAndFork, dishes.joinToString("、")) { onOpenDiet(id) })
                        }
                        if (health.isNotEmpty()) {
                            add(
                                Triple(
                                    HugeIcons.Pulse01,
                                    health.joinToString(" · ") { "${it.str("n")} ${it.str("s")}" },
                                ) { onOpenHealth() },
                            )
                        }
                    }
                    if (summaryRows.isNotEmpty()) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            summaryRows.forEachIndexed { index, (rowIcon, rowText, rowClick) ->
                                if (index > 0) {
                                    HorizontalDivider(
                                        thickness = 0.6.dp,
                                        color = paperRuleColor,
                                    )
                                }
                                LedgerMetaRow(
                                    icon = rowIcon,
                                    text = rowText,
                                    enabled = slotState.isInteractive,
                                    onClick = rowClick,
                                )
                            }
                            HorizontalDivider(
                                thickness = 0.6.dp,
                                color = paperRuleColor,
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                    }

                    // 照片墙：仅在有照片时展示，点击图片放大预览
                    if (activitySummary.photos.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(vertical = 4.dp),
                            userScrollEnabled = slotState.isInteractive,
                        ) {
                            itemsIndexed(activitySummary.photos) { index, photo ->
                                val baseTilt = when (index % 3) {
                                    0 -> -2.8f
                                    1 -> 2.4f
                                    else -> -1.4f
                                }
                                val swaySign = if (index % 2 == 0) 1.0f else -0.8f
                                MiniPolaroidFrame(
                                    uri = photo.uri,
                                    rotationProvider = { baseTilt + paperImpulse.value * swaySign },
                                    onClick = {
                                        if (slotState.isInteractive) {
                                            onPreviewPhotos(activitySummary.photos, index)
                                        }
                                    },
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (activitySummary.photoCount > 0) {
                            SubtleStatTag(
                                icon = HugeIcons.Image02,
                                text = "${activitySummary.photoCount} 张图片",
                            )
                        }
                        if (activitySummary.messageCount > 0) {
                            SubtleStatTag(
                                icon = HugeIcons.Message01,
                                text = "${activitySummary.messageCount} 条聊天",
                            )
                        }
                        Text(
                            text = "+ 加图",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = slotState.isInteractive, onClick = onAddPhoto)
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                        )
                        if (dayQuote == null && activitySummary.messageCount > 0) {
                            Text(
                                text = "+ 引用一句",
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.accentHighlight,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(enabled = slotState.isInteractive) { onPickQuote(null) }
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))

                    // 当日摘录（引用当天的某句话）
                    dayQuote?.let { quote ->
                        DayQuoteCard(
                            quote = quote,
                            userName = userName,
                            assistantName = assistantName,
                            enabled = slotState.isInteractive,
                            onClick = { onPickQuote(quote) },
                        )
                        Spacer(Modifier.height(14.dp))
                    }

                    // AI 后台静默生成状态提示
                    if (isAiGenerating) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = tokens.accentHighlight.copy(alpha = if (isDark) 0.14f else 0.09f),
                            border = BorderStroke(0.75.dp, tokens.accentHighlight.copy(alpha = 0.28f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(15.dp),
                                    strokeWidth = 2.dp,
                                    color = tokens.accentHighlight,
                                )
                                Text(
                                    text = aiGeneratingStatus.ifBlank { "AI 正在静默撰写这一天的日记…" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                    }

                    // 日记正文区（点击整块直接打开原生编辑日记抽屉，带轻按回弹）
                    val title = page.str("title")?.takeIf(String::isNotBlank) ?: savedDay.str("title")
                    val journalInteraction = remember { MutableInteractionSource() }
                    val journalPressScale = rememberPressScale(
                        interactionSource = journalInteraction,
                        enabled = slotState.isInteractive,
                        targetScale = 0.985f,
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                scaleX = journalPressScale
                                scaleY = journalPressScale
                            }
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(
                                interactionSource = journalInteraction,
                                indication = null,
                                enabled = slotState.isInteractive,
                            ) { onEditDiary(title.orEmpty(), body, dayQuote) }
                            .padding(vertical = 4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = HugeIcons.BookOpen02,
                                contentDescription = null,
                                tint = tokens.accentHighlight,
                                modifier = Modifier.size(17.dp),
                            )
                            Text(
                                text = title?.takeUnless { it == "未命名的一页" } ?: "当日日记",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = HugeIcons.ArrowRight01,
                                contentDescription = "编辑当日日记",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.52f),
                                modifier = Modifier.size(14.dp),
                            )
                        }

                        Spacer(Modifier.height(12.dp))

                        if (body.isNotBlank()) {
                            Text(
                                text = body,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = 15.5.sp,
                                    lineHeight = 26.sp,
                                ),
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.90f),
                            )
                        } else {
                            // 直接印刷于日历纸面的日记横线格
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "这一天还留白着，点此写下记录，或用下方「AI 写日记」帮你整理这一天。",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    lineHeight = 24.sp,
                                    modifier = Modifier.padding(bottom = 8.dp),
                                )
                                repeat(3) {
                                    HorizontalDivider(
                                        thickness = 0.65.dp,
                                        color = paperRuleColor,
                                    )
                                    Spacer(Modifier.height(26.dp))
                                }
                            }
                        }
                    }

                    note.str("text")?.let { message ->
                        Spacer(Modifier.height(18.dp))
                        CompanionVellumNote(
                            message = message,
                            author = note.str("author").orEmpty(),
                            swayProvider = { paperImpulse.value * 0.95f },
                        )
                    }

                    val showNotifyPrompt = Build.VERSION.SDK_INT >= 33 && !notificationsEnabled && day == LocalDate.now()
                    if (annotations.isNotEmpty() || showNotifyPrompt) {
                        Spacer(Modifier.height(16.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (annotations.isNotEmpty()) {
                                FrostedGlassPill(
                                    enabled = slotState.isInteractive,
                                    onClick = { onOpenAnnotations(annotations) },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                                ) {
                                    Icon(
                                        imageVector = HugeIcons.Note01,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                        tint = tokens.accentHighlight,
                                    )
                                    Text(
                                        text = "批注 · ${annotations.size} 条",
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                            }
                            if (showNotifyPrompt) {
                                FrostedGlassPill(
                                    enabled = slotState.isInteractive,
                                    onClick = { notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                                ) {
                                    Icon(
                                        imageVector = HugeIcons.Notification01,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                        tint = tokens.accentHighlight,
                                    )
                                    Text(
                                        text = "开启留言通知",
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                            }
                        }
                    }
                }
                }

                // 顶部线圈下方柔和渐隐遮罩：避免长日记向上滚动时正文硬穿金属线圈与沉头孔
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    paperTopBg,
                                    paperTopBg.copy(alpha = 0.82f),
                                    Color.Transparent,
                                ),
                            ),
                        ),
                )
            }
        }

        // 顶部金属双线圈随每张卡一起抽动，保证沉头孔位与线圈严丝合缝
        DeskCalendarBindingRings(
            highlightShiftFactor = slotState.ringHighlightShift,
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .align(Alignment.TopCenter),
        )
    }
}

/**
 * 实体台历金属双线圈 + 长圆沉头打孔：4 组双环均匀排布于卡片顶部。
 */
@Composable
private fun DeskCalendarBindingRings(
    highlightShiftFactor: Float,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalDarkMode.current
    Canvas(modifier = modifier) {
        val ringCount = 4
        val horizontalInset = size.width * 0.16f
        val span = size.width - horizontalInset * 2f
        val slotCenterY = 25.dp.toPx()
        val slotWidth = 15.dp.toPx()
        val slotHeight = 7.5.dp.toPx()
        val slotCorner = androidx.compose.ui.geometry.CornerRadius(slotHeight / 2f, slotHeight / 2f)
        val wireOffset = 3.2.dp.toPx()
        val wireWidth = 3.1.dp.toPx()
        val ringTopY = 2.5.dp.toPx()
        val reflectionShift = highlightShiftFactor.coerceIn(-1f, 1f) * 0.9.dp.toPx()

        val holeFill = if (isDark) Color(0xFF0D0C0F) else Color(0xFF423A32).copy(alpha = 0.42f)
        val holeRim = if (isDark) Color.White.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.68f)
        val metalColors = if (isDark) {
            listOf(Color(0xFF3E3D44), Color(0xFFD7D7E0), Color(0xFF72737D), Color(0xFF3A3940))
        } else {
            listOf(Color(0xFF8A857E), Color(0xFFFFFFFF), Color(0xFFB5B0A8), Color(0xFF7A746D))
        }
        val wireShadow = Color.Black.copy(alpha = if (isDark) 0.46f else 0.22f)

        for (i in 0 until ringCount) {
            val centerX = horizontalInset + span * (i.toFloat() / (ringCount - 1))
            val leftX = centerX - wireOffset
            val rightX = centerX + wireOffset

            // 长圆沉头孔位（先画底座暗槽，再画底部反光缘）
            val slotLeft = centerX - slotWidth / 2f
            val slotTop = slotCenterY - slotHeight / 2f
            drawRoundRect(
                color = holeFill,
                topLeft = Offset(slotLeft, slotTop),
                size = Size(slotWidth, slotHeight),
                cornerRadius = slotCorner,
            )
            drawRoundRect(
                color = holeRim,
                topLeft = Offset(slotLeft, slotTop + 0.7.dp.toPx()),
                size = Size(slotWidth, slotHeight),
                cornerRadius = slotCorner,
                style = Stroke(width = 0.75.dp.toPx()),
            )

            listOf(leftX, rightX).forEach { wx ->
                val frontWire = Path().apply {
                    moveTo(wx, ringTopY)
                    quadraticTo(wx - 1.5.dp.toPx(), (ringTopY + slotCenterY) * 0.52f, wx, slotCenterY)
                }
                val shadowWire = Path().apply {
                    moveTo(wx + 1.3.dp.toPx(), ringTopY + 1.2.dp.toPx())
                    quadraticTo(
                        wx - 0.2.dp.toPx(),
                        (ringTopY + slotCenterY) * 0.52f + 1.2.dp.toPx(),
                        wx + 1.3.dp.toPx(),
                        slotCenterY + 1.2.dp.toPx(),
                    )
                }
                drawPath(
                    path = shadowWire,
                    color = wireShadow,
                    style = Stroke(width = wireWidth, cap = StrokeCap.Round),
                )
                drawPath(
                    path = frontWire,
                    brush = Brush.horizontalGradient(
                        colors = metalColors,
                        startX = wx - wireWidth * 0.85f + reflectionShift,
                        endX = wx + wireWidth * 0.85f + reflectionShift,
                    ),
                    style = Stroke(width = wireWidth, cap = StrokeCap.Round),
                )
                drawLine(
                    color = Color.White.copy(alpha = if (isDark) 0.45f else 0.82f),
                    start = Offset(wx - wireWidth * 0.26f + reflectionShift * 0.6f, ringTopY + 1.4.dp.toPx()),
                    end = Offset(wx - wireWidth * 0.22f + reflectionShift * 0.6f, slotCenterY - 1.4.dp.toPx()),
                    strokeWidth = 0.75.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

/**
 * 固定在桌面的底层实体叠页底座。
 */
@Composable
private fun DeskCalendarStackedDeck(
    modifier: Modifier = Modifier,
) {
    val isDark = LocalDarkMode.current
    val layer2Bg = if (isDark) Color(0xFF19171C) else Color(0xFFECE6DC)
    val layer1Bg = if (isDark) Color(0xFF1F1C22) else Color(0xFFF5F0E7)
    val layer2Border = if (isDark) Color.White.copy(alpha = 0.06f) else Color(0xFFBFB5A8).copy(alpha = 0.58f)
    val layer1Border = if (isDark) Color.White.copy(alpha = 0.09f) else Color(0xFFC8BFB2).copy(alpha = 0.72f)

    Box(modifier = modifier) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(20.dp),
            color = layer2Bg,
            border = BorderStroke(0.75.dp, layer2Border),
        ) {}

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 8.dp, end = 8.dp, bottom = 5.dp),
            shape = RoundedCornerShape(21.dp),
            color = layer1Bg,
            border = BorderStroke(0.8.dp, layer1Border),
        ) {}
    }
}

@Composable
private fun DeskCalendarTearDivider(
    lineColor: Color,
    accentDotColor: Color,
) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(14.dp),
    ) {
        val midY = size.height / 2f
        val inset = 22.dp.toPx()
        val lineStart = inset
        val lineEnd = size.width - inset
        val centerX = size.width / 2f
        val centerGap = 10.dp.toPx()
        if (lineEnd > lineStart + centerGap * 2f) {
            val leftPath = Path().apply {
                moveTo(lineStart, midY)
                lineTo(centerX - centerGap, midY)
            }
            val rightPath = Path().apply {
                moveTo(centerX + centerGap, midY)
                lineTo(lineEnd, midY)
            }
            val dashStroke = Stroke(
                width = 0.85.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 6f), 0f),
            )
            drawPath(path = leftPath, color = lineColor, style = dashStroke)
            drawPath(path = rightPath, color = lineColor, style = dashStroke)
            drawCircle(
                color = accentDotColor,
                radius = 2.dp.toPx(),
                center = Offset(centerX, midY),
            )
        }
    }
}

@Composable
private fun rememberPressScale(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    targetScale: Float = 0.97f,
): Float {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) targetScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = 500f,
        ),
        label = "pressScale",
    )
    return scale
}

@Composable
private fun LedgerMetaRow(
    icon: ImageVector,
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val tokens = MaterialTheme.chatUiTokens
    val interactionSource = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interactionSource, enabled = enabled, targetScale = 0.985f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tokens.accentHighlight,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f),
            lineHeight = 19.sp,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = HugeIcons.ArrowRight01,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.52f),
            modifier = Modifier.size(13.dp),
        )
    }
}

@Composable
private fun MiniPolaroidFrame(
    uri: String,
    rotationProvider: () -> Float,
    onClick: () -> Unit,
) {
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens
    val frameBg = if (isDark) Color(0xFF282C38).copy(alpha = 0.85f) else Color.White.copy(alpha = 0.92f)
    val interactionSource = remember { MutableInteractionSource() }
    val pressScale = rememberPressScale(interactionSource, targetScale = 0.95f)
    Surface(
        modifier = Modifier
            .graphicsLayer {
                rotationZ = rotationProvider()
                scaleX = pressScale
                scaleY = pressScale
            }
            .shadow(
                elevation = 5.dp,
                shape = RoundedCornerShape(10.dp),
                clip = false,
                ambientColor = tokens.glassShadowColor,
                spotColor = tokens.glassShadowColor,
            )
            .clip(RoundedCornerShape(10.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        shape = RoundedCornerShape(10.dp),
        color = frameBg,
        border = BorderStroke(0.75.dp, tokens.glassBorderBrush),
    ) {
        AsyncImage(
            model = uri,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .padding(start = 4.dp, top = 4.dp, end = 4.dp, bottom = 10.dp)
                .size(54.dp)
                .clip(RoundedCornerShape(6.dp)),
        )
    }
}

@Composable
private fun SubtleStatTag(
    icon: ImageVector,
    text: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CompanionVellumNote(
    message: String,
    author: String,
    swayProvider: () -> Float = { 0f },
) {
    val isDark = LocalDarkMode.current
    val paperTop = if (isDark) Color(0xFF3E3522).copy(alpha = 0.72f) else Color(0xFFFFF7DC).copy(alpha = 0.92f)
    val paperBottom = if (isDark) Color(0xFF322A1B).copy(alpha = 0.78f) else Color(0xFFF6E6B4).copy(alpha = 0.90f)
    val paperBorder = if (isDark) Color(0xFFD5B76E).copy(alpha = 0.22f) else Color(0xFFD9BF73).copy(alpha = 0.45f)
    val ruledLineColor = if (isDark) Color(0xFFE8D39E).copy(alpha = 0.09f) else Color(0xFF9C7E3B).copy(alpha = 0.11f)
    val foldUnderShadow = Color.Black.copy(alpha = if (isDark) 0.34f else 0.14f)
    val foldBackColor = if (isDark) Color(0xFF52462D) else Color(0xFFFDF4D7)
    val shadowColor = if (isDark) Color.Black.copy(alpha = 0.45f) else Color(0xFF7A6330).copy(alpha = 0.20f)
    val tapeFill = if (isDark) Color(0xFFEAE4D6).copy(alpha = 0.18f) else Color.White.copy(alpha = 0.62f)
    val tapeStroke = if (isDark) Color.White.copy(alpha = 0.14f) else Color(0xFFD5CBB4).copy(alpha = 0.55f)
    val inkColor = if (isDark) Color(0xFFF5EAD0) else Color(0xFF473722)
    val mutedInkColor = inkColor.copy(alpha = 0.62f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 7.dp)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 0f)
                    rotationZ = -1.1f + swayProvider()
                }
                .shadow(
                    elevation = 7.dp,
                    shape = RoundedCornerShape(topStart = 4.dp, topEnd = 6.dp, bottomStart = 6.dp, bottomEnd = 18.dp),
                    clip = false,
                    ambientColor = shadowColor,
                    spotColor = shadowColor,
                )
                .drawBehind {
                    val foldSize = 18.dp.toPx()
                    val r = 5.dp.toPx()
                    val w = size.width
                    val h = size.height

                    val paperPath = Path().apply {
                        moveTo(r, 0f)
                        lineTo(w - r, 0f)
                        quadraticTo(w, 0f, w, r)
                        lineTo(w, h - foldSize)
                        lineTo(w - foldSize, h)
                        lineTo(r, h)
                        quadraticTo(0f, h, 0f, h - r)
                        lineTo(0f, r)
                        quadraticTo(0f, 0f, r, 0f)
                        close()
                    }
                    drawPath(
                        path = paperPath,
                        brush = Brush.verticalGradient(listOf(paperTop, paperBottom)),
                    )
                    drawPath(
                        path = paperPath,
                        color = paperBorder,
                        style = Stroke(width = 0.8.dp.toPx()),
                    )

                    val lineSpacing = 24.dp.toPx()
                    var y = 38.dp.toPx()
                    while (y < h - 14.dp.toPx()) {
                        drawLine(
                            color = ruledLineColor,
                            start = Offset(16.dp.toPx(), y),
                            end = Offset(w - 16.dp.toPx(), y),
                            strokeWidth = 0.7.dp.toPx(),
                        )
                        y += lineSpacing
                    }

                    val shadowPath = Path().apply {
                        moveTo(w - foldSize, h)
                        lineTo(w - foldSize + 3.dp.toPx(), h - foldSize + 3.dp.toPx())
                        lineTo(w, h - foldSize)
                        close()
                    }
                    drawPath(path = shadowPath, color = foldUnderShadow)

                    val foldPath = Path().apply {
                        moveTo(w - foldSize, h)
                        lineTo(w - foldSize, h - foldSize)
                        lineTo(w, h - foldSize)
                        close()
                    }
                    drawPath(path = foldPath, color = foldBackColor)
                    drawPath(path = foldPath, color = paperBorder, style = Stroke(width = 0.65.dp.toPx()))
                },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 20.dp, top = 16.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = HugeIcons.StickyNote02,
                        contentDescription = null,
                        tint = mutedInkColor,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = "留 言 便 签",
                        style = MaterialTheme.typography.labelSmall,
                        letterSpacing = 0.8.sp,
                        color = mutedInkColor,
                    )
                }
                Text(
                    text = message,
                    fontFamily = FontFamily.Serif,
                    lineHeight = 24.sp,
                    style = MaterialTheme.typography.bodyMedium,
                    color = inkColor,
                )
                if (author.isNotBlank()) {
                    Text(
                        text = "—— $author",
                        modifier = Modifier.align(Alignment.End),
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Serif,
                        color = mutedInkColor,
                    )
                }
            }
        }

        Canvas(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .graphicsLayer { rotationZ = -2.4f }
                .size(width = 56.dp, height = 16.dp),
        ) {
            val w = size.width
            val h = size.height
            val teeth = 4
            val step = h / teeth
            val toothDepth = 3.dp.toPx()
            val tapePath = Path().apply {
                moveTo(toothDepth, 0f)
                lineTo(w - toothDepth, 0f)
                for (i in 0 until teeth) {
                    val yMid = (i + 0.5f) * step
                    val yEnd = (i + 1f) * step
                    lineTo(w, yMid)
                    lineTo(w - toothDepth, yEnd)
                }
                lineTo(toothDepth, h)
                for (i in teeth downTo 1) {
                    val yMid = (i - 0.5f) * step
                    val yStart = (i - 1f) * step
                    lineTo(0f, yMid)
                    lineTo(toothDepth, yStart)
                }
                close()
            }
            drawPath(path = tapePath, color = tapeFill)
            drawPath(path = tapePath, color = tapeStroke, style = Stroke(width = 0.65.dp.toPx()))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
private enum class CalendarSubLabelKind {
    FESTIVAL,
    JIE_QI,
    LUNAR_MONTH,
    LUNAR_DAY,
}

private data class MonthCellMeta(
    val date: LocalDate,
    val subLabel: String,
    val subLabelKind: CalendarSubLabelKind,
    val lunarFullLabel: String,
    val festivals: List<String>,
    val jieQi: String?,
    val isWeekend: Boolean,
    val anniversaryNames: List<String>,
    val hasJournal: Boolean,
    val hasAnnotation: Boolean,
)

@Composable
private fun MonthHeatmapSheet(
    visible: Boolean,
    overlayHazeState: HazeState,
    initialMonth: LocalDate,
    selectedDay: LocalDate,
    today: LocalDate,
    anniversaries: List<CalendarAnniversaryEntry>,
    markedDays: Pair<Set<String>, Set<String>>,
    onSelectDate: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens
    val colors = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val blurEnabled = shouldEnableFrostedBlur()

    var displayedMonth by remember { mutableStateOf(initialMonth) }
    var inspectedCell by remember { mutableStateOf<MonthCellMeta?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(visible, initialMonth) {
        if (visible) {
            displayedMonth = initialMonth
            inspectedCell = null
        }
    }

    BackHandler(enabled = visible && inspectedCell != null) {
        inspectedCell = null
    }

    fun switchMonth(target: LocalDate) {
        if (target == displayedMonth) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        inspectedCell = null
        displayedMonth = target
    }

    val scrimColor = if (isDark) {
        Color.Black.copy(alpha = if (blurEnabled) 0.24f else 0.36f)
    } else {
        colors.scrim.copy(alpha = if (blurEnabled) 0.14f else 0.22f)
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(180)),
        modifier = Modifier
            .fillMaxSize()
            .zIndex(20f),
    ) {
        val backdropModifier = if (blurEnabled) {
            Modifier.hazeEffect(
                state = overlayHazeState,
                style = HazeStyle(
                    backgroundColor = Color.Transparent,
                    tint = HazeTint(scrimColor),
                    blurRadius = 8.dp,
                    fallbackTint = HazeTint(scrimColor),
                ),
            )
        } else {
            Modifier.background(scrimColor)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(backdropModifier)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                )
                .padding(horizontal = 16.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier.animateEnterExit(
                    enter = fadeIn(tween(240)) +
                        scaleIn(
                            initialScale = 0.94f,
                            animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f),
                        ) +
                        slideInVertically(
                            initialOffsetY = { -it / 16 },
                            animationSpec = tween(240, easing = FastOutSlowInEasing),
                        ),
                    exit = fadeOut(tween(170)) +
                        scaleOut(targetScale = 0.96f, animationSpec = tween(170)),
                ),
            ) {
                FrostedGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                    shape = RoundedCornerShape(30.dp),
                    hazeStateOverride = overlayHazeState,
                    useLiveBlur = true,
                    surfaceAlpha = if (isDark) 0.42f else 0.54f,
                    shadowElevation = 20.dp,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
                ) {
                    // 1) 顶部年月标题与月份切换按钮（保持简洁无重复，按钮固定在右侧）
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AnimatedContent(
                                targetState = displayedMonth,
                                transitionSpec = {
                                    val dir = if (targetState.isAfter(initialState)) 1 else -1
                                    (slideInVertically(tween(240)) { dir * it / 2 } + fadeIn(tween(220)))
                                        .togetherWith(
                                            slideOutVertically(tween(180)) { -dir * it / 2 } + fadeOut(tween(160)),
                                        )
                                        .using(SizeTransform(clip = false))
                                },
                                label = "monthHeaderRoll",
                            ) { m ->
                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        text = "${m.year} 年 ${m.monthValue} 月",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.onSurface,
                                    )
                                    Text(
                                        text = m.format(
                                            DateTimeFormatter.ofPattern("MMMM", Locale.ENGLISH),
                                        ).uppercase(Locale.ENGLISH),
                                        style = MaterialTheme.typography.labelSmall,
                                        letterSpacing = 1.1.sp,
                                        color = colors.onSurfaceVariant.copy(alpha = 0.72f),
                                    )
                                }
                            }

                            AnimatedVisibility(
                                visible = displayedMonth != today.withDayOfMonth(1),
                                enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.88f),
                                exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.88f),
                            ) {
                                FrostedGlassPill(
                                    emphasized = true,
                                    onClick = { switchMonth(today.withDayOfMonth(1)) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        text = "本月",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FrostedCircleIconButton(
                                icon = HugeIcons.ArrowLeft01,
                                contentDescription = "上个月",
                                useLiveBlur = false,
                                size = 34.dp,
                                iconSize = 16.dp,
                                onClick = { switchMonth(displayedMonth.minusMonths(1)) },
                            )
                            FrostedCircleIconButton(
                                icon = HugeIcons.ArrowRight01,
                                contentDescription = "下个月",
                                useLiveBlur = false,
                                size = 34.dp,
                                iconSize = 16.dp,
                                onClick = { switchMonth(displayedMonth.plusMonths(1)) },
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // 2) 星期行与柔细玻璃分割线
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth()) {
                            listOf("日", "一", "二", "三", "四", "五", "六").forEachIndexed { idx, weekday ->
                                val isWeekend = idx == 0 || idx == 6
                                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = weekday,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = if (isWeekend) {
                                            tokens.accentHighlight.copy(alpha = 0.82f)
                                        } else {
                                            colors.onSurfaceVariant.copy(alpha = 0.78f)
                                        },
                                    )
                                }
                            }
                        }
                        HorizontalDivider(thickness = 0.7.dp, color = tokens.hairlineDivider)
                    }

                    Spacer(Modifier.height(8.dp))

                    // 3) 支持左右轻扫切换月份的无边框通透网格 + 丝滑纵深滑动动画
                    val latestMonth by rememberUpdatedState(displayedMonth)
                    val dragOffsetX = remember { Animatable(0f) }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clipToBounds()
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    var totalDrag = 0f
                                    val start = awaitHorizontalTouchSlopOrCancellation(down.id) { change, overSlop ->
                                        change.consume()
                                        totalDrag = overSlop
                                        scope.launch {
                                            dragOffsetX.stop()
                                            dragOffsetX.snapTo((overSlop * 0.35f).coerceIn(-48f, 48f))
                                        }
                                    }
                                    if (start != null) {
                                        val finished = horizontalDrag(start.id) { change ->
                                            totalDrag += change.positionChange().x
                                            change.consume()
                                            val nextX = (totalDrag * 0.35f).coerceIn(-64f, 64f)
                                            scope.launch { dragOffsetX.snapTo(nextX) }
                                        }
                                        val switched = finished && (totalDrag < -72f || totalDrag > 72f)
                                        if (switched) {
                                            scope.launch { dragOffsetX.snapTo(0f) }
                                            when {
                                                totalDrag < -72f -> switchMonth(latestMonth.plusMonths(1))
                                                totalDrag > 72f -> switchMonth(latestMonth.minusMonths(1))
                                            }
                                        } else {
                                            scope.launch {
                                                dragOffsetX.animateTo(
                                                    targetValue = 0f,
                                                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f),
                                                )
                                            }
                                        }
                                    }
                                }
                            },
                    ) {
                        AnimatedContent(
                            targetState = displayedMonth,
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer { translationX = dragOffsetX.value },
                            transitionSpec = {
                                val dir = if (targetState.isAfter(initialState)) 1 else -1
                                (
                                    slideInHorizontally(
                                        animationSpec = tween(290, easing = FastOutSlowInEasing),
                                        initialOffsetX = { w -> dir * (w * 0.26f).toInt() },
                                    ) + fadeIn(tween(240)) + scaleIn(
                                        initialScale = 0.965f,
                                        animationSpec = tween(290, easing = FastOutSlowInEasing),
                                    )
                                )
                                    .togetherWith(
                                        slideOutHorizontally(
                                            animationSpec = tween(250, easing = FastOutSlowInEasing),
                                            targetOffsetX = { w -> -dir * (w * 0.22f).toInt() },
                                        ) + fadeOut(tween(180)) + scaleOut(
                                            targetScale = 0.965f,
                                            animationSpec = tween(250, easing = FastOutSlowInEasing),
                                        ),
                                    )
                                    .using(SizeTransform(clip = false))
                            },
                            label = "frostedMonthGrid",
                        ) { targetMonth ->
                            FrostedMonthCalendarGrid(
                                month = targetMonth,
                                selectedDay = selectedDay,
                                today = today,
                                anniversaries = anniversaries,
                                markedDays = markedDays,
                                onSelectDate = onSelectDate,
                                onInspectCell = { cell ->
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    inspectedCell = if (inspectedCell?.date == cell.date) null else cell
                                },
                            )
                        }

                        // 长按日期时在网格上方原地浮出轻量详情卡（查看完整纪念日/节日名，点击即收起）
                        androidx.compose.animation.AnimatedVisibility(
                            visible = inspectedCell != null,
                            enter = fadeIn(tween(170)) + scaleIn(initialScale = 0.94f, animationSpec = tween(170)),
                            exit = fadeOut(tween(130)) + scaleOut(targetScale = 0.96f, animationSpec = tween(130)),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                        ) {
                            inspectedCell?.let { detail ->
                                val items = buildList {
                                    add(detail.lunarFullLabel)
                                    detail.jieQi?.let(::add)
                                    addAll(detail.festivals)
                                    addAll(detail.anniversaryNames)
                                }.distinct()
                                FrostedGlassCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { inspectedCell = null },
                                    shape = RoundedCornerShape(16.dp),
                                    hazeStateOverride = overlayHazeState,
                                    useLiveBlur = false,
                                    surfaceAlpha = if (isDark) 0.84f else 0.92f,
                                    shadowElevation = 10.dp,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                ) {
                                    Text(
                                        text = "${detail.date.monthValue} 月 ${detail.date.dayOfMonth} 日",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = tokens.accentHighlight,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = items.joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurface,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // 4) 克制统一的主题色图例
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CalendarLegendBadge(
                            color = tokens.accentHighlight,
                            label = "节日 / 纪念日",
                            style = CalendarLegendStyle.CHIP,
                            textColor = colors.onSurfaceVariant.copy(alpha = 0.74f),
                        )
                        CalendarLegendBadge(
                            color = colors.tertiary,
                            label = "节气 / 批注",
                            style = CalendarLegendStyle.DOT,
                            textColor = colors.onSurfaceVariant.copy(alpha = 0.74f),
                        )
                        CalendarLegendBadge(
                            color = tokens.accentHighlight.copy(alpha = 0.82f),
                            label = "日记",
                            style = CalendarLegendStyle.BAR,
                            textColor = colors.onSurfaceVariant.copy(alpha = 0.74f),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FrostedMonthCalendarGrid(
    month: LocalDate,
    selectedDay: LocalDate,
    today: LocalDate,
    anniversaries: List<CalendarAnniversaryEntry>,
    markedDays: Pair<Set<String>, Set<String>>,
    onSelectDate: (LocalDate) -> Unit,
    onInspectCell: (MonthCellMeta) -> Unit,
) {
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens
    val colors = MaterialTheme.colorScheme

    val cells = remember(month, anniversaries, markedDays) {
        val daysCount = month.lengthOfMonth()
        (1..daysCount).map { dayNum ->
            val date = month.withDayOfMonth(dayNum)
            val id = date.toString()
            val solar = Solar.fromYmd(date.year, date.monthValue, date.dayOfMonth)
            val lunar = solar.lunar
            val festivals = (solar.festivals + lunar.festivals).filter(String::isNotBlank).distinct()
            val jieQi = lunar.jieQi.takeIf(String::isNotBlank)
            val (subLabel, subKind) = when {
                festivals.isNotEmpty() -> festivals.first() to CalendarSubLabelKind.FESTIVAL
                jieQi != null -> jieQi to CalendarSubLabelKind.JIE_QI
                lunar.day == 1 -> "${lunar.monthInChinese}月" to CalendarSubLabelKind.LUNAR_MONTH
                else -> lunar.dayInChinese to CalendarSubLabelKind.LUNAR_DAY
            }
            val matchedAnniversaries = anniversaries.filter { entry ->
                entry.date == date || (entry.yearly && MonthDay.from(entry.date) == MonthDay.from(date))
            }.map { it.name }
            val dayOfWeek = date.dayOfWeek.value
            MonthCellMeta(
                date = date,
                subLabel = subLabel,
                subLabelKind = subKind,
                lunarFullLabel = "农历${lunar.monthInChinese}月${lunar.dayInChinese}",
                festivals = festivals,
                jieQi = jieQi,
                isWeekend = dayOfWeek == 6 || dayOfWeek == 7,
                anniversaryNames = matchedAnniversaries,
                hasJournal = id in markedDays.first,
                hasAnnotation = id in markedDays.second,
            )
        }
    }

    val offset = month.dayOfWeek.value % 7
    val cellShape = RoundedCornerShape(14.dp)
    val selectedTileColor = colors.primaryContainer.copy(alpha = if (isDark) 0.44f else 0.56f)
    val selectedRingColor = tokens.accentHighlight.copy(alpha = if (isDark) 0.52f else 0.42f)
    val anniversaryBg = tokens.accentHighlight.copy(alpha = if (isDark) 0.24f else 0.13f)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(6) { row ->
            val rowStart = row * 7 - offset + 1
            if (rowStart <= cells.size) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    repeat(7) { col ->
                        val idx = row * 7 + col - offset
                        if (idx in cells.indices) {
                            val cell = cells[idx]
                            val isToday = cell.date == today
                            val isSelected = cell.date == selectedDay
                            val firstAnniversary = cell.anniversaryNames.firstOrNull()
                            val cellInteraction = remember { MutableInteractionSource() }
                            val cellScale = rememberPressScale(cellInteraction, targetScale = 0.93f)

                            val subColor = when (cell.subLabelKind) {
                                CalendarSubLabelKind.FESTIVAL -> tokens.accentHighlight
                                CalendarSubLabelKind.JIE_QI -> colors.tertiary
                                CalendarSubLabelKind.LUNAR_MONTH -> colors.onSurface.copy(alpha = 0.78f)
                                CalendarSubLabelKind.LUNAR_DAY -> colors.onSurfaceVariant.copy(alpha = 0.62f)
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .graphicsLayer {
                                        scaleX = cellScale
                                        scaleY = cellScale
                                    }
                                    .clip(cellShape)
                                    .background(if (isSelected && !isToday) selectedTileColor else Color.Transparent)
                                    .then(
                                        if (isSelected && !isToday) {
                                            Modifier.border(0.9.dp, selectedRingColor, cellShape)
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .combinedClickable(
                                        interactionSource = cellInteraction,
                                        indication = null,
                                        onClick = { onSelectDate(cell.date) },
                                        onLongClick = { onInspectCell(cell) },
                                    )
                                    .padding(horizontal = 1.dp, vertical = 3.dp),
                            ) {
                                // 若当天同时有纪念日和手账/批注，右上角保留微弱状态点
                                if (firstAnniversary != null && (cell.hasJournal || cell.hasAnnotation)) {
                                    Row(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(top = 2.dp, end = 3.dp),
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        if (cell.hasJournal) {
                                            Box(
                                                Modifier
                                                    .size(3.5.dp)
                                                    .clip(CircleShape)
                                                    .background(tokens.accentHighlight.copy(alpha = 0.78f)),
                                            )
                                        }
                                        if (cell.hasAnnotation) {
                                            Box(
                                                Modifier
                                                    .size(3.5.dp)
                                                    .clip(CircleShape)
                                                    .background(colors.tertiary.copy(alpha = 0.80f)),
                                            )
                                        }
                                    }
                                }

                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                                ) {
                                    // 1) 公历数字（今日使用主题强调色实心圆）
                                    Box(
                                        modifier = Modifier
                                            .size(23.dp)
                                            .then(
                                                if (isToday) {
                                                    Modifier
                                                        .clip(CircleShape)
                                                        .background(tokens.accentHighlight)
                                                } else {
                                                    Modifier
                                                },
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = cell.date.dayOfMonth.toString(),
                                            fontSize = 13.5.sp,
                                            fontWeight = if (isToday || isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = when {
                                                isToday -> colors.onPrimary
                                                isSelected -> colors.onPrimaryContainer
                                                cell.subLabelKind == CalendarSubLabelKind.FESTIVAL -> tokens.accentHighlight
                                                cell.isWeekend -> colors.onSurfaceVariant.copy(alpha = 0.82f)
                                                else -> colors.onSurface.copy(alpha = 0.92f)
                                            },
                                        )
                                    }

                                    // 2) 节日 / 节气 / 农历小字
                                    Text(
                                        text = cell.subLabel,
                                        fontSize = 9.5.sp,
                                        lineHeight = 10.sp,
                                        fontWeight = if (
                                            cell.subLabelKind == CalendarSubLabelKind.FESTIVAL ||
                                            cell.subLabelKind == CalendarSubLabelKind.JIE_QI
                                        ) {
                                            FontWeight.SemiBold
                                        } else {
                                            FontWeight.Normal
                                        },
                                        color = subColor,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center,
                                    )

                                    // 3) 纪念日无边框微胶囊 / 手账与批注点
                                    if (firstAnniversary != null) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(13.dp)
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(anniversaryBg)
                                                .padding(horizontal = 2.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = firstAnniversary,
                                                fontSize = 8.5.sp,
                                                lineHeight = 9.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = tokens.accentHighlight,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier.height(13.dp),
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            if (cell.hasJournal) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(7.dp)
                                                        .height(3.dp)
                                                        .clip(CircleShape)
                                                        .background(tokens.accentHighlight.copy(alpha = 0.78f)),
                                                )
                                            }
                                            if (cell.hasAnnotation) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(3.5.dp)
                                                        .clip(CircleShape)
                                                        .background(colors.tertiary.copy(alpha = 0.80f)),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

private enum class CalendarLegendStyle {
    CHIP,
    BAR,
    DOT,
}

@Composable
private fun CalendarLegendBadge(
    color: Color,
    label: String,
    style: CalendarLegendStyle,
    textColor: Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        when (style) {
            CalendarLegendStyle.CHIP -> Box(
                modifier = Modifier
                    .width(10.dp)
                    .height(6.dp)
                    .clip(RoundedCornerShape(2.5.dp))
                    .background(color.copy(alpha = 0.24f))
                    .border(0.7.dp, color.copy(alpha = 0.70f), RoundedCornerShape(2.5.dp)),
            )
            CalendarLegendStyle.BAR -> Box(
                modifier = Modifier
                    .width(8.dp)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(color),
            )
            CalendarLegendStyle.DOT -> Box(
                modifier = Modifier
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
        Text(
            text = label,
            fontSize = 10.sp,
            color = textColor,
        )
    }
}

@Composable
private fun WriteDiarySheet(
    visible: Boolean,
    overlayHazeState: HazeState,
    dayId: String,
    title: String,
    content: String,
    quote: CalendarDayQuote?,
    userName: String,
    assistantName: String,
    working: Boolean,
    onTitleChange: (String) -> Unit,
    onContentChange: (String) -> Unit,
    onPickQuote: () -> Unit,
    onClearQuote: () -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    val tokens = MaterialTheme.chatUiTokens
    FrostedModalSheet(
        visible = visible,
        overlayHazeState = overlayHazeState,
        title = "编辑日记",
        subtitle = dayId,
        showCloseButton = !working,
        onDismissRequest = onDismiss,
    ) {
        FrostedTextField(
            value = title,
            onValueChange = onTitleChange,
            label = "标题（可选）",
            placeholder = "给这一天起个简短标题…",
            enabled = !working,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        FrostedTextField(
            value = content,
            onValueChange = onContentChange,
            label = "正文",
            placeholder = "记录这一天的片段与心情…",
            enabled = !working,
            singleLine = false,
            minLines = 5,
            maxLines = 10,
            showClearButton = false,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (quote != null) {
                    val speaker = if (quote.who == "her") userName else assistantName
                    "引用（$speaker）：${quote.text.replace('\n', ' ')}"
                } else {
                    "当日引用：未设置"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            if (quote != null) {
                Text(
                    text = "清除",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = !working, onClick = onClearQuote)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
            Text(
                text = if (quote != null) "更换" else "选择一句",
                style = MaterialTheme.typography.labelMedium,
                color = tokens.accentHighlight,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = !working, onClick = onPickQuote)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FrostedGlassButton(
                text = "取消",
                tone = FrostedButtonTone.Neutral,
                enabled = !working,
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 11.dp),
            )
            FrostedGlassButton(
                text = if (working) "保存中…" else "保存",
                tone = FrostedButtonTone.Accent,
                enabled = !working,
                onClick = onSave,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 11.dp),
            )
        }
    }
}

@Composable
private fun AddAnniversarySheet(
    visible: Boolean,
    overlayHazeState: HazeState,
    dayId: String,
    name: String,
    yearly: Boolean,
    onNameChange: (String) -> Unit,
    onYearlyChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    FrostedModalSheet(
        visible = visible,
        overlayHazeState = overlayHazeState,
        title = "添加纪念日",
        subtitle = dayId,
        onDismissRequest = onDismiss,
    ) {
        FrostedTextField(
            value = name,
            onValueChange = onNameChange,
            label = "名称",
            placeholder = "例如：在一起纪念日、生日",
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        FrostedCheckRow(
            checked = yearly,
            onCheckedChange = onYearlyChange,
            label = "每年重复",
            subtitle = "每年这一天自动显示纪念日标记",
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FrostedGlassButton(
                text = "取消",
                tone = FrostedButtonTone.Neutral,
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 11.dp),
            )
            FrostedGlassButton(
                text = "保存",
                tone = FrostedButtonTone.Accent,
                enabled = name.isNotBlank(),
                onClick = onSave,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 11.dp),
            )
        }
    }
}

@Composable
private fun AnnotationsSheet(
    visible: Boolean,
    overlayHazeState: HazeState,
    dayId: String,
    annotations: List<JsonObject>,
    onDismiss: () -> Unit,
) {
    val tokens = MaterialTheme.chatUiTokens
    val isDark = LocalDarkMode.current
    val noteCardBg = if (isDark) Color.White.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.56f)

    FrostedModalSheet(
        visible = visible,
        overlayHazeState = overlayHazeState,
        title = "当天批注",
        subtitle = "$dayId · ${annotations.size} 条",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            annotations.forEach { item ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = noteCardBg,
                    border = BorderStroke(0.8.dp, tokens.glassBorderBrush),
                ) {
                    Text(
                        text = item.str("text").orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        lineHeight = 22.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    )
                }
            }
        }
    }
}

private fun resolveJournalBody(savedDay: JsonObject?, page: JsonObject?): String {
    val text = savedDay?.get("text") as? JsonObject
    val manual = page.str("body")?.takeIf { page.number("bodyTs") >= savedDay.number("ts") }
    return manual ?: text.str("p1") ?: (page?.get("stk") as? JsonArray).orEmpty()
        .filterIsInstance<JsonObject>()
        .filter { it.str("c") == "text" }
        .mapNotNull { it.str("m") }
        .joinToString("\n\n")
}

@Composable
private fun DayQuoteCard(
    quote: CalendarDayQuote,
    userName: String,
    assistantName: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens
    val bg = if (isDark) Color.White.copy(alpha = 0.05f) else Color(0xFF9C7E55).copy(alpha = 0.07f)
    val accent = tokens.accentHighlight.copy(alpha = if (isDark) 0.72f else 0.78f)
    val speaker = if (quote.who == "her") userName else assistantName
    val meta = listOfNotNull(
        speaker.takeIf(String::isNotBlank),
        quote.time.takeIf(String::isNotBlank),
    ).joinToString(" · ")

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick)
            .drawBehind {
                drawRect(
                    color = accent,
                    topLeft = Offset.Zero,
                    size = Size(3.dp.toPx(), size.height),
                )
            }
            .padding(start = 14.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                text = "“${quote.text}”",
                style = MaterialTheme.typography.bodyMedium.copy(
                    lineHeight = 22.sp,
                ),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
            if (meta.isNotBlank()) {
                Text(
                    text = "—— $meta",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.End),
                )
            }
        }
    }
}

@Composable
private fun AiWriteDiarySheet(
    visible: Boolean,
    overlayHazeState: HazeState,
    dayId: String,
    today: LocalDate,
    conversationId: String,
    assistantId: String,
    healthDbPath: String,
    userName: String,
    assistantName: String,
    supplement: String,
    lockedQuote: CalendarDayQuote?,
    generating: Boolean,
    onSupplementChange: (String) -> Unit,
    onPickQuote: () -> Unit,
    onClearQuote: () -> Unit,
    onDismiss: () -> Unit,
    onGenerate: () -> Unit,
) {
    val context = LocalContext.current
    val tokens = MaterialTheme.chatUiTokens
    val conversationRepository = koinInject<ConversationRepository>()
    val imageService = koinInject<MemoryImageService>()
    val dietRepository = koinInject<DietRepository>()

    val summary by produceState<CalendarDayMaterialSummary?>(null, visible, dayId) {
        if (!visible || dayId.isBlank()) return@produceState
        value = DeskCalendarDiaryGenerator.loadDayMaterialSummary(
            context = context,
            conversationId = conversationId,
            assistantId = assistantId,
            dayId = dayId,
            healthDbPath = healthDbPath,
            conversationRepository = conversationRepository,
            imageService = imageService,
            dietRepository = dietRepository,
        )
    }

    val existingDay by produceState<JsonObject?>(null, visible, dayId) {
        if (!visible || dayId.isBlank()) return@produceState
        value = imageService.getDocument("day", dayId) as? JsonObject
    }
    val hasExistingDiary = remember(existingDay) {
        !(existingDay?.get("text") as? JsonObject).str("p1").isNullOrBlank()
    }

    val targetDate = remember(dayId) { runCatching { LocalDate.parse(dayId) }.getOrNull() }
    val daySubtitle = remember(dayId, targetDate, today) {
        if (targetDate == null) dayId
        else when (val diff = java.time.temporal.ChronoUnit.DAYS.between(targetDate, today)) {
            0L -> "$dayId · 今天"
            1L -> "$dayId · 补写昨天"
            in 2L..365L -> "$dayId · 补写 ${diff} 天前"
            else -> dayId
        }
    }

    FrostedModalSheet(
        visible = visible,
        overlayHazeState = overlayHazeState,
        title = "AI 写日记",
        subtitle = daySubtitle,
        onDismissRequest = onDismiss,
    ) {
        // 当天可读取的素材摘要
        val materialLine = remember(summary) {
            val s = summary ?: return@remember "正在检查这一天的素材…"
            buildList {
                if (s.chatCount > 0) add("${s.chatCount} 条聊天")
                if (s.photoCount > 0) add("${s.photoCount} 张图片")
                if (s.hasFood) add("饮食")
                if (s.hasHealth) add("健康")
                if (s.hasWeather) add("天气")
            }.takeIf { it.isNotEmpty() }?.joinToString(" · ")?.let { "将静默参考：$it" }
                ?: "这一天暂无聊天或图片记录，可在下方补充内容让 AI 撰写"
        }
        Text(
            text = materialLine,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        FrostedTextField(
            value = supplement,
            onValueChange = onSupplementChange,
            label = "写前补充（可选）",
            placeholder = "补充聊天里没提到的事、此刻心情，或希望 AI 重点记录的细节…",
            singleLine = false,
            minLines = 3,
            maxLines = 6,
            showClearButton = false,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (lockedQuote != null) {
                    val speaker = if (lockedQuote.who == "her") userName else assistantName
                    "指定引用（$speaker）：${lockedQuote.text.replace('\n', ' ')}"
                } else {
                    "当日引用：默认由 AI 从当天聊天挑选"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            if (lockedQuote != null) {
                Text(
                    text = "恢复自动",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onClearQuote)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
            Text(
                text = if (lockedQuote != null) "更换" else "手动挑选",
                style = MaterialTheme.typography.labelMedium,
                color = tokens.accentHighlight,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onPickQuote)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            )
        }

        if (hasExistingDiary) {
            Text(
                text = "这一天已有日记，重新生成会结合你的补充改写正文。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FrostedGlassButton(
                text = "取消",
                tone = FrostedButtonTone.Neutral,
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 11.dp),
            )
            FrostedGlassButton(
                text = if (generating) "生成中…" else "后台静默生成",
                tone = FrostedButtonTone.Accent,
                enabled = !generating,
                onClick = onGenerate,
                modifier = Modifier.weight(1.3f),
                contentPadding = PaddingValues(vertical = 11.dp),
            )
        }
    }
}

@Composable
private fun QuotePickerSheet(
    visible: Boolean,
    overlayHazeState: HazeState,
    dayId: String,
    conversationId: String,
    userName: String,
    assistantName: String,
    currentQuote: CalendarDayQuote?,
    onSelectQuote: (CalendarDayQuote?) -> Unit,
    onDismiss: () -> Unit,
) {
    val tokens = MaterialTheme.chatUiTokens
    val isDark = LocalDarkMode.current
    val conversationRepository = koinInject<ConversationRepository>()
    var customText by remember(visible, dayId) { mutableStateOf("") }

    val candidates by produceState<List<CalendarChatCandidate>>(emptyList(), visible, dayId) {
        if (!visible || dayId.isBlank()) return@produceState
        value = DeskCalendarDiaryGenerator.loadDayChatCandidates(conversationId, dayId, conversationRepository)
    }

    val itemBg = if (isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.62f)
    val selectedBg = tokens.accentHighlight.copy(alpha = if (isDark) 0.22f else 0.14f)

    FrostedModalSheet(
        visible = visible,
        overlayHazeState = overlayHazeState,
        title = "引用当天的一句话",
        subtitle = dayId,
        headerTrailing = {
            if (currentQuote != null) {
                FrostedGlassPill(
                    onClick = { onSelectQuote(null) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text("清除引用", style = MaterialTheme.typography.labelMedium)
                }
            }
        },
        onDismissRequest = onDismiss,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FrostedTextField(
                value = customText,
                onValueChange = { customText = it },
                placeholder = "或者手动输入一句想留下的话…",
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            FrostedGlassPill(
                emphasized = customText.isNotBlank(),
                enabled = customText.isNotBlank(),
                onClick = {
                    val trimmed = customText.trim()
                    if (trimmed.isNotEmpty()) {
                        onSelectQuote(
                            CalendarDayQuote(
                                who = "her",
                                time = "",
                                text = trimmed,
                            ),
                        )
                    }
                },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text("使用", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            }
        }

        if (candidates.isEmpty()) {
            Text(
                text = "这一天还没有聊天记录，你可以在上方直接输入一句想引用的话。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        } else {
            Text(
                text = "当天聊天原话（共 ${candidates.size} 条，点击即可引用）",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                candidates.asReversed().forEach { item ->
                    val isSelected = currentQuote?.messageId?.isNotBlank() == true &&
                        currentQuote.messageId == item.messageId
                    val speaker = if (item.who == "her") userName else assistantName
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                onSelectQuote(
                                    CalendarDayQuote(
                                        who = item.who,
                                        time = item.time,
                                        text = item.text,
                                        conversationId = item.conversationId,
                                        messageId = item.messageId,
                                    ),
                                )
                            },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) selectedBg else itemBg,
                        border = BorderStroke(
                            width = if (isSelected) 1.dp else 0.75.dp,
                            color = if (isSelected) tokens.accentHighlight else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "$speaker · ${item.time}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = item.text,
                                style = MaterialTheme.typography.bodyMedium,
                                lineHeight = 20.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarPhotoPreviewDialog(
    state: PhotoPreviewState,
    filesManager: FilesManager,
    onDeleteManualPhoto: (DayPhotoItem) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val toaster = LocalToaster.current
    val scope = rememberCoroutineScope()
    val pagerState = rememberZoomablePagerState(
        initialPage = state.initialIndex.coerceIn(0, (state.photos.size - 1).coerceAtLeast(0)),
    ) { state.photos.size }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.92f)),
        ) {
            ImagePager(
                modifier = Modifier.fillMaxSize(),
                pagerState = pagerState,
                imageLoader = { index ->
                    val source = state.photos[index].uri
                    val painter = rememberAsyncImagePainter(
                        if (source.startsWith("/")) java.io.File(source) else source,
                    )
                    Pair(painter, painter.intrinsicSize)
                },
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .zIndex(1f)
                    .padding(horizontal = 16.dp, vertical = 44.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.45f),
                ) {
                    Text(
                        text = "${pagerState.currentPage + 1} / ${state.photos.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f)),
                ) {
                    Icon(HugeIcons.Cancel01, contentDescription = "关闭预览", tint = Color.White)
                }
            }

            val currentPhoto = state.photos.getOrNull(pagerState.currentPage)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .zIndex(1f)
                    .padding(bottom = 36.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = {
                        val photo = currentPhoto ?: return@IconButton
                        scope.launch {
                            runCatching {
                                toaster.show("正在保存")
                                filesManager.saveMessageImage(context, photo.uri)
                                toaster.show("已保存图片", type = ToastType.Success)
                            }.onFailure {
                                toaster.show(it.message ?: "保存失败", type = ToastType.Error)
                            }
                        }
                    },
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.48f)),
                ) {
                    Icon(HugeIcons.Download01, contentDescription = "保存图片", tint = Color.White)
                }

                if (currentPhoto?.isManualJournal == true) {
                    IconButton(
                        onClick = { onDeleteManualPhoto(currentPhoto) },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.48f)),
                    ) {
                        Icon(HugeIcons.Delete01, contentDescription = "移除图片", tint = Color(0xFFFF8A80))
                    }
                }
            }
        }
    }
}
