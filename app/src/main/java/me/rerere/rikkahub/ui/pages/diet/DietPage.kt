/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.ui.pages.diet

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.FileProvider
import coil3.compose.AsyncImage
import com.dokar.sonner.ToastType
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.Add01
import me.rerere.hugeicons.stroke.AiMagic
import me.rerere.hugeicons.stroke.Calendar03
import me.rerere.hugeicons.stroke.Camera01
import me.rerere.hugeicons.stroke.Cancel01
import me.rerere.hugeicons.stroke.Delete02
import me.rerere.hugeicons.stroke.Image02
import me.rerere.hugeicons.stroke.Search01
import me.rerere.hugeicons.stroke.Settings03
import me.rerere.hugeicons.stroke.Shuffle
import me.rerere.hugeicons.stroke.SpoonAndFork
import me.rerere.hugeicons.stroke.Star
import me.rerere.hugeicons.stroke.Tick01
import me.rerere.rikkahub.data.datastore.SettingsStore
import me.rerere.rikkahub.data.diet.DietAiRecordWorker
import me.rerere.rikkahub.data.diet.DietRepository
import me.rerere.rikkahub.data.memory.v1.MemoryImageService
import me.rerere.rikkahub.service.ChatService
import me.rerere.rikkahub.ui.components.ui.FrostedAmbientBackdrop
import me.rerere.rikkahub.ui.components.ui.FrostedButtonTone
import me.rerere.rikkahub.ui.components.ui.FrostedCircleIconButton
import me.rerere.rikkahub.ui.components.ui.FrostedDatePickerDialog
import me.rerere.rikkahub.ui.components.ui.FrostedFloatingDock
import me.rerere.rikkahub.ui.components.ui.FrostedGlassButton
import me.rerere.rikkahub.ui.components.ui.FrostedGlassCard
import me.rerere.rikkahub.ui.components.ui.FrostedGlassPill
import me.rerere.rikkahub.ui.components.ui.FrostedModalSheet
import me.rerere.rikkahub.ui.components.ui.FrostedOverlayDialog
import me.rerere.rikkahub.ui.components.ui.FrostedPageScaffold
import me.rerere.rikkahub.ui.components.ui.FrostedSelectChip
import me.rerere.rikkahub.ui.components.ui.FrostedTextField
import me.rerere.rikkahub.ui.components.ui.FrostedTopBar
import me.rerere.rikkahub.ui.components.ui.rememberRetainedState
import me.rerere.rikkahub.ui.components.ui.shouldEnableFrostedBlur
import me.rerere.rikkahub.ui.context.LocalToaster
import me.rerere.rikkahub.ui.theme.LocalDarkMode
import me.rerere.rikkahub.ui.theme.chatUiTokens
import me.rerere.rikkahub.utils.ImageUtils
import org.koin.compose.koinInject
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.roundToInt
import kotlin.uuid.Uuid

private enum class DietMealType(val id: String, val label: String, val tint: Color) {
    BREAKFAST("breakfast", "早餐", Color(0xFFD99A4E)),
    LUNCH("lunch", "午餐", Color(0xFF5B8C6E)),
    DINNER("dinner", "晚餐", Color(0xFF7D6B9E)),
    SNACK("snack", "加餐", Color(0xFFD07A74)),
}

private fun parseMealType(raw: String): DietMealType =
    DietMealType.entries.firstOrNull { it.id == raw } ?: DietMealType.LUNCH

private data class DietFoodSubItem(
    val name: String = "",
    val amount: String = "",
)

private data class DietMealRecord(
    val id: String,
    val date: String,
    val mealType: DietMealType,
    val foodName: String,
    val foodItems: List<DietFoodSubItem>,
    val calories: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val fiber: Double,
    val rating: Int,
    val restaurant: String,
    val note: String,
    val imageIds: List<String>,
    val createdAt: String,
)

private data class DietTotals(
    val calories: Double = 0.0,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val fat: Double = 0.0,
    val fiber: Double = 0.0,
)

private data class DietTargets(
    val calories: Double? = null,
    val protein: Double? = null,
    val carbs: Double? = null,
    val fat: Double? = null,
    val fiber: Double? = null,
    val status: String = "no_profile",
)

private data class DietDaySnapshot(
    val date: String = "",
    val records: List<DietMealRecord> = emptyList(),
    val totals: DietTotals = DietTotals(),
    val targets: DietTargets = DietTargets(),
    val progress: Double? = null,
)

private data class DietAiRequestItem(
    val id: String,
    val description: String,
    val imageIds: List<String>,
    val status: String,
    val error: String,
)

private data class DietRefPhoto(
    val id: String,
    val label: String,
)

private data class DietFinderEntry(
    val date: String,
    val record: DietMealRecord,
)

private data class DietPhotoViewerState(
    val imageIds: List<String>,
    val initialIndex: Int = 0,
    val title: String = "",
)

private val COLOR_PROTEIN = Color(0xFFE07A5F)
private val COLOR_CARBS = Color(0xFFDCA048)
private val COLOR_FAT = Color(0xFF5B8C6E)
private val COLOR_FIBER = Color(0xFF54909A)

private fun JsonObject.str(key: String): String = this[key]?.jsonPrimitive?.contentOrNull.orEmpty()
private fun JsonObject.dbl(key: String): Double = this[key]?.jsonPrimitive?.doubleOrNull ?: 0.0
private fun JsonObject.dblOrNull(key: String): Double? = this[key]?.jsonPrimitive?.doubleOrNull

private fun parseMealRecord(obj: JsonObject, fallbackDate: String = ""): DietMealRecord {
    val items = (obj["food_items"] as? JsonArray).orEmpty().mapNotNull { el ->
        val sub = el as? JsonObject ?: return@mapNotNull null
        val name = sub.str("name").trim()
        val amount = sub.str("amount").trim()
        if (name.isBlank() && amount.isBlank()) null else DietFoodSubItem(name, amount)
    }
    val images = (obj["image_ids"] as? JsonArray).orEmpty()
        .mapNotNull { it.jsonPrimitive.contentOrNull }
        .filter { it.isNotBlank() }
        .distinct()
    return DietMealRecord(
        id = obj.str("id"),
        date = obj.str("date").ifBlank { fallbackDate },
        mealType = parseMealType(obj.str("meal_type")),
        foodName = obj.str("food_name").ifBlank { "餐食" },
        foodItems = items,
        calories = obj.dbl("calories"),
        protein = obj.dbl("protein"),
        carbs = obj.dbl("carbs"),
        fat = obj.dbl("fat"),
        fiber = obj.dbl("fiber"),
        rating = (obj["rating"]?.jsonPrimitive?.intOrNull ?: 0).coerceIn(0, 5),
        restaurant = obj.str("restaurant"),
        note = obj.str("note"),
        imageIds = images,
        createdAt = obj.str("created_at"),
    )
}

private fun parseSnapshot(obj: JsonObject): DietDaySnapshot {
    val date = obj.str("date")
    val records = (obj["records"] as? JsonArray).orEmpty()
        .mapNotNull { (it as? JsonObject)?.let { row -> parseMealRecord(row, date) } }
    val totalsObj = obj["totals"] as? JsonObject
    val targetsObj = obj["targets"] as? JsonObject
    return DietDaySnapshot(
        date = date,
        records = records,
        totals = DietTotals(
            calories = totalsObj?.dbl("calories") ?: 0.0,
            protein = totalsObj?.dbl("protein") ?: 0.0,
            carbs = totalsObj?.dbl("carbs") ?: 0.0,
            fat = totalsObj?.dbl("fat") ?: 0.0,
            fiber = totalsObj?.dbl("fiber") ?: 0.0,
        ),
        targets = DietTargets(
            calories = targetsObj?.dblOrNull("calories"),
            protein = targetsObj?.dblOrNull("protein"),
            carbs = targetsObj?.dblOrNull("carbs"),
            fat = targetsObj?.dblOrNull("fat"),
            fiber = targetsObj?.dblOrNull("fiber"),
            status = targetsObj?.str("status").orEmpty().ifBlank { "no_profile" },
        ),
        progress = obj.dblOrNull("progress"),
    )
}

private fun parseAiRequests(array: JsonArray): List<DietAiRequestItem> =
    array.mapNotNull { el ->
        val obj = el as? JsonObject ?: return@mapNotNull null
        DietAiRequestItem(
            id = obj.str("id"),
            description = obj.str("description"),
            imageIds = (obj["image_ids"] as? JsonArray).orEmpty().mapNotNull { it.jsonPrimitive.contentOrNull },
            status = obj.str("status"),
            error = obj.str("error"),
        )
    }.filter { it.status != "done" }

private fun dietImageFile(context: Context, id: String): File =
    File(context.filesDir, "upload/memory_image_$id.jpg")

private fun formatMealTime(raw: String): String {
    if (raw.isBlank()) return ""
    return runCatching {
        val zoned = Instant.parse(raw).atZone(ZoneId.systemDefault())
        DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()).format(zoned)
    }.getOrElse {
        if (raw.length >= 16) raw.substring(11, 16) else ""
    }
}

private fun formatCompactNum(v: Double): String {
    val rounded = (v * 10.0).roundToInt() / 10.0
    return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else String.format(Locale.ROOT, "%.1f", rounded)
}

private fun formatDateLabel(date: LocalDate, today: LocalDate): String =
    if (date.year == today.year) "${date.monthValue}月${date.dayOfMonth}日" else "${date.year}/${date.monthValue}/${date.dayOfMonth}"

private suspend fun compressAndSaveUri(
    context: Context,
    images: MemoryImageService,
    uri: Uri,
): String? = withContext(Dispatchers.IO) {
    val bitmap = ImageUtils.loadOptimizedBitmap(context, uri, maxSize = 2048)
    val bytes = if (bitmap != null) {
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, baos)
        bitmap.recycle()
        baos.toByteArray()
    } else {
        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
    } ?: return@withContext null
    val saved = images.saveDietImage(bytes)
    (saved as? JsonObject)?.get("id")?.jsonPrimitive?.contentOrNull
}

@Composable
fun DietPage(conversationId: String, initialDate: String? = null, onBack: () -> Unit) {
    val context = LocalContext.current
    val toaster = LocalToaster.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val repository = koinInject<DietRepository>()
    val images = koinInject<MemoryImageService>()
    val settingsStore = koinInject<SettingsStore>()
    val chatService = koinInject<ChatService>()
    val appSettings by settingsStore.settingsFlow.collectAsState()
    val healthDbPath = appSettings.systemToolsSetting.gadgetbridgeDbPath
    val assistantId = remember(conversationId) {
        chatService.getConversationFlow(Uuid.parse(conversationId)).value.assistantId.toString()
    }

    val today = remember { LocalDate.now() }
    var selectedDate by rememberSaveable {
        mutableStateOf(
            initialDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: today,
        )
    }
    var snapshot by remember { mutableStateOf(DietDaySnapshot(date = selectedDate.toString())) }
    var aiRequests by remember { mutableStateOf<List<DietAiRequestItem>>(emptyList()) }
    var refPhotos by remember { mutableStateOf<List<DietRefPhoto>>(emptyList()) }

    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showFinderSheet by rememberSaveable { mutableStateOf(false) }
    var showProfileSheet by rememberSaveable { mutableStateOf(false) }
    var showAiSheet by rememberSaveable { mutableStateOf(false) }
    var editingRecord by remember { mutableStateOf<DietMealRecord?>(null) }
    var showManualSheet by rememberSaveable { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<DietMealRecord?>(null) }
    var photoViewer by remember { mutableStateOf<DietPhotoViewerState?>(null) }

    // 拍照 & 相册回调分发
    val pendingCameraFile = remember { AtomicReference<File?>(null) }
    val pendingImageTarget = remember { AtomicReference<((List<String>) -> Unit)?>(null) }
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        val callback = pendingImageTarget.getAndSet(null) ?: return@rememberLauncherForActivityResult
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val ids = mutableListOf<String>()
            uris.take(6).forEach { uri ->
                runCatching { compressAndSaveUri(context, images, uri) }
                    .getOrNull()?.let(ids::add)
            }
            if (ids.isNotEmpty()) callback(ids)
        }
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val file = pendingCameraFile.getAndSet(null)
        val callback = pendingImageTarget.getAndSet(null)
        if (success && file != null && file.exists() && file.length() > 0 && callback != null) {
            scope.launch {
                try {
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    val id = compressAndSaveUri(context, images, uri)
                    if (id != null) callback(listOf(id))
                } finally {
                    file.delete()
                }
            }
        } else {
            file?.delete()
        }
    }

    fun launchCameraFor(onAdded: (List<String>) -> Unit) {
        try {
            val tempFile = context.cacheDir.resolve("diet_camera_${Uuid.random()}.jpg")
            pendingCameraFile.set(tempFile)
            pendingImageTarget.set(onAdded)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", tempFile)
            cameraLauncher.launch(uri)
        } catch (e: Exception) {
            pendingCameraFile.getAndSet(null)?.delete()
            pendingImageTarget.set(null)
            toaster.show(e.message ?: "无法打开相机", type = ToastType.Error)
        }
    }

    fun launchGalleryFor(onAdded: (List<String>) -> Unit) {
        pendingImageTarget.set(onAdded)
        galleryLauncher.launch("image/*")
    }

    suspend fun refreshDay(day: LocalDate = selectedDate) {
        val dateStr = day.toString()
        runCatching {
            val snapObj = withContext(Dispatchers.IO) { repository.snapshot(dateStr, healthDbPath) }
            val reqArr = withContext(Dispatchers.IO) { repository.aiRequests(dateStr) }
            reqArr.forEach { el ->
                val req = el as? JsonObject ?: return@forEach
                if (req.str("status") == "queued") {
                    val id = req.str("id")
                    if (id.isNotBlank()) DietAiRecordWorker.enqueue(context, id, replace = false)
                }
            }
            if (selectedDate == day) {
                snapshot = parseSnapshot(snapObj)
                aiRequests = parseAiRequests(reqArr)
            }
        }.onFailure {
            if (it !is CancellationException) {
                toaster.show(it.message ?: "读取食记失败", type = ToastType.Error)
            }
        }
    }

    suspend fun loadDayRefPhotos(day: LocalDate) {
        runCatching {
            val res = withContext(Dispatchers.IO) { images.sourcesForDate(day.toString(), assistantId) }
            val photos = (res as? JsonObject)?.get("photos") as? JsonArray
            refPhotos = photos.orEmpty().mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val id = obj.str("id")
                if (id.isBlank()) null else DietRefPhoto(id = id, label = obj.str("source"))
            }
        }
    }

    LaunchedEffect(selectedDate, healthDbPath) {
        refreshDay(selectedDate)
    }

    // 有后台 AI 识别任务时轻量轮询刷新
    LaunchedEffect(selectedDate, aiRequests.any { it.status in setOf("queued", "running") }) {
        if (aiRequests.any { it.status in setOf("queued", "running") }) {
            while (isActive) {
                delay(2200)
                refreshDay(selectedDate)
            }
        }
    }

    LaunchedEffect(showAiSheet, showManualSheet, selectedDate) {
        if (showAiSheet || showManualSheet) {
            loadDayRefPhotos(selectedDate)
        }
    }

    BackHandler(enabled = photoViewer == null) { onBack() }

    FrostedPageScaffold(
        topBarReservedHeight = 68.dp,
        bottomBarReservedHeight = 92.dp,
        backdrop = { FrostedAmbientBackdrop() },
        topBar = {
            FrostedTopBar(
                onBack = onBack,
                centerTitleInGap = true,
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AnimatedVisibility(
                            visible = selectedDate != today,
                            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.88f),
                            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.88f),
                        ) {
                            FrostedGlassPill(
                                emphasized = true,
                                useLiveBlur = true,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedDate = today
                                },
                                modifier = Modifier.height(36.dp),
                                contentPadding = PaddingValues(horizontal = 11.dp, vertical = 0.dp),
                            ) {
                                Text(
                                    text = "回今天",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                        FrostedGlassPill(
                            useLiveBlur = true,
                            onClick = { showDatePicker = true },
                            modifier = Modifier.height(36.dp),
                            contentPadding = PaddingValues(horizontal = 13.dp, vertical = 0.dp),
                        ) {
                            Icon(
                                imageVector = HugeIcons.Calendar03,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = formatDateLabel(selectedDate, today),
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                },
                actions = {
                    FrostedCircleIconButton(
                        icon = HugeIcons.Search01,
                        contentDescription = "找餐与随机推荐",
                        onClick = { showFinderSheet = true },
                        size = 38.dp,
                        iconSize = 17.dp,
                    )
                    FrostedCircleIconButton(
                        icon = HugeIcons.Settings03,
                        contentDescription = "个人资料与目标",
                        onClick = { showProfileSheet = true },
                        size = 38.dp,
                        iconSize = 17.dp,
                    )
                },
            )
        },
        bottomBar = {
            FrostedFloatingDock {
                FrostedGlassPill(
                    emphasized = true,
                    onClick = { showAiSheet = true },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Icon(
                        imageVector = HugeIcons.AiMagic,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "AI 记一餐",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                FrostedGlassPill(
                    onClick = {
                        editingRecord = null
                        showManualSheet = true
                    },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Icon(
                        imageVector = HugeIcons.Add01,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "手动记一餐",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        },
        overlay = { overlayHazeState ->
            FrostedDatePickerDialog(
                visible = showDatePicker,
                initialDate = selectedDate,
                maxDate = today,
                onDismiss = { showDatePicker = false },
                onConfirm = { picked ->
                    selectedDate = picked
                    showDatePicker = false
                },
            )

            DietFinderSheet(
                visible = showFinderSheet,
                overlayHazeState = overlayHazeState,
                repository = repository,
                onJumpToDate = { dayStr ->
                    runCatching { LocalDate.parse(dayStr) }.getOrNull()?.let {
                        selectedDate = it
                        showFinderSheet = false
                    }
                },
                onDismiss = { showFinderSheet = false },
            )

            DietProfileSheet(
                visible = showProfileSheet,
                overlayHazeState = overlayHazeState,
                date = selectedDate,
                repository = repository,
                onSaved = {
                    showProfileSheet = false
                    toaster.show("已更新营养目标", type = ToastType.Success)
                    scope.launch { refreshDay(selectedDate) }
                },
                onDismiss = { showProfileSheet = false },
            )

            DietAiRecordSheet(
                visible = showAiSheet,
                overlayHazeState = overlayHazeState,
                refPhotos = refPhotos,
                onTakePhoto = { onAdded -> launchCameraFor(onAdded) },
                onPickGallery = { onAdded -> launchGalleryFor(onAdded) },
                onDiscardTempImage = { id ->
                    scope.launch(Dispatchers.IO) { images.discardUnreferencedDietImage(id) }
                },
                onSubmit = { desc, imgIds ->
                    scope.launch {
                        try {
                            val req = withContext(Dispatchers.IO) {
                                repository.createAiRequest(
                                    date = selectedDate.toString(),
                                    conversationId = conversationId,
                                    assistantId = assistantId,
                                    description = desc,
                                    imageIds = imgIds,
                                )
                            }
                            val reqId = req.str("id")
                            DietAiRecordWorker.enqueue(context, reqId)
                            showAiSheet = false
                            toaster.show("已交给 AI 识别并记录", type = ToastType.Success)
                            refreshDay(selectedDate)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            toaster.show(e.message ?: "提交失败", type = ToastType.Error)
                        }
                    }
                },
                onDismiss = { showAiSheet = false },
            )

            val retainedEditing = rememberRetainedState(editingRecord)
            DietManualEditSheet(
                visible = showManualSheet,
                overlayHazeState = overlayHazeState,
                initialRecord = if (showManualSheet) editingRecord else retainedEditing,
                refPhotos = refPhotos,
                onTakePhoto = { onAdded -> launchCameraFor(onAdded) },
                onPickGallery = { onAdded -> launchGalleryFor(onAdded) },
                onDiscardTempImage = { id ->
                    scope.launch(Dispatchers.IO) { images.discardUnreferencedDietImage(id) }
                },
                onSave = { payload ->
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                repository.save(selectedDate.toString(), payload)
                            }
                            showManualSheet = false
                            editingRecord = null
                            haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                            toaster.show("已保存餐食", type = ToastType.Success)
                            refreshDay(selectedDate)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            toaster.show(e.message ?: "保存失败", type = ToastType.Error)
                        }
                    }
                },
                onDismiss = {
                    showManualSheet = false
                    editingRecord = null
                },
            )

            val retainedDelete = rememberRetainedState(deleteCandidate)
            FrostedOverlayDialog(
                visible = deleteCandidate != null,
                overlayHazeState = overlayHazeState,
                onDismissRequest = { deleteCandidate = null },
            ) {
                Text(
                    text = "删除这条餐食记录？",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "将从 ${selectedDate.monthValue}月${selectedDate.dayOfMonth}日 的食记中移除《${retainedDelete?.foodName.orEmpty()}》。",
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
                            scope.launch {
                                runCatching {
                                    withContext(Dispatchers.IO) {
                                        repository.delete(target.id, selectedDate.toString())
                                    }
                                    refreshDay(selectedDate)
                                }.onSuccess {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    toaster.show("已删除餐食")
                                }.onFailure {
                                    toaster.show(it.message ?: "删除失败", type = ToastType.Error)
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // 全屏高清美食图片查看浮层
            DietPhotoViewerOverlay(
                state = photoViewer,
                overlayHazeState = overlayHazeState,
                onDismiss = { photoViewer = null },
            )
        },
    ) { contentPadding ->
        val pageDragX = remember { Animatable(0f) }
        var pageWidthPx by remember { mutableFloatStateOf(0f) }
        val latestSelectedDate by rememberUpdatedState(selectedDate)
        val latestToday by rememberUpdatedState(today)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .onSizeChanged { if (it.width > 0) pageWidthPx = it.width.toFloat() }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val velocityTracker = VelocityTracker()
                        var totalDx = 0f
                        val start = awaitHorizontalTouchSlopOrCancellation(down.id) { change, overSlop ->
                            change.consume()
                            totalDx = overSlop
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val canGoNext = latestSelectedDate.isBefore(latestToday)
                            val initial = if (overSlop < 0f && !canGoNext) overSlop * 0.22f else overSlop
                            scope.launch {
                                pageDragX.stop()
                                pageDragX.snapTo(initial)
                            }
                        }
                        if (start != null) {
                            val finished = horizontalDrag(start.id) { change ->
                                val dx = change.positionChange().x
                                change.consume()
                                totalDx += dx
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                val canGoNext = latestSelectedDate.isBefore(latestToday)
                                val limit = (pageWidthPx * 0.55f).coerceAtLeast(200f)
                                val next = when {
                                    totalDx < 0f && !canGoNext -> (totalDx * 0.22f).coerceAtLeast(-limit * 0.25f)
                                    else -> totalDx.coerceIn(-limit, limit)
                                }
                                scope.launch { pageDragX.snapTo(next) }
                            }
                            val vx = velocityTracker.calculateVelocity().x
                            val width = pageWidthPx.coerceAtLeast(360f)
                            val threshold = width * 0.20f
                            val canGoNext = latestSelectedDate.isBefore(latestToday)
                            val delta = when {
                                finished && (totalDx > threshold || vx > 650f) -> -1
                                finished && canGoNext && (totalDx < -threshold || vx < -650f) -> 1
                                else -> 0
                            }
                            if (delta != 0) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedDate = latestSelectedDate.plusDays(delta.toLong())
                                scope.launch {
                                    pageDragX.snapTo(delta * width * 0.20f)
                                    pageDragX.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(dampingRatio = 0.86f, stiffness = 380f),
                                    )
                                }
                            } else {
                                scope.launch {
                                    pageDragX.animateTo(
                                        targetValue = 0f,
                                        initialVelocity = vx,
                                        animationSpec = spring(dampingRatio = 0.84f, stiffness = 420f),
                                    )
                                }
                            }
                        }
                    }
                },
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = pageDragX.value
                    },
                contentPadding = PaddingValues(
                    top = contentPadding.calculateTopPadding() + 8.dp,
                    bottom = contentPadding.calculateBottomPadding() + 18.dp,
                    start = 16.dp,
                    end = 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // 视觉重心一：今日营养仪表盘
                item(key = "diet_dashboard") {
                    DietDashboardCard(
                        snapshot = snapshot,
                        isToday = selectedDate == today,
                        onSetupProfile = { showProfileSheet = true },
                    )
                }

                // AI 后台记餐任务状态条
                if (aiRequests.isNotEmpty()) {
                    item(key = "ai_requests") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            aiRequests.forEach { req ->
                                key(req.id) {
                                    val isFailed = req.status == "failed"
                                    DietSwipeDeleteWrapper(
                                        direction = DietSwipeDirection.RIGHT,
                                        enabled = isFailed,
                                        onDelete = {
                                            scope.launch {
                                                runCatching {
                                                    withContext(Dispatchers.IO) {
                                                        repository.deleteAiRequest(req.id)
                                                    }
                                                    refreshDay(selectedDate)
                                                }.onSuccess {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    toaster.show("已删除")
                                                }.onFailure {
                                                    toaster.show(it.message ?: "删除失败", type = ToastType.Error)
                                                }
                                            }
                                        },
                                    ) { isRevealed, closeMenu ->
                                        DietAiRequestBanner(
                                            request = req,
                                            onClick = if (isRevealed) closeMenu else null,
                                            onRetry = {
                                                if (isRevealed) {
                                                    closeMenu()
                                                } else {
                                                    scope.launch {
                                                        runCatching {
                                                            withContext(Dispatchers.IO) {
                                                                repository.updateAiRequest(req.id, "queued")
                                                            }
                                                            DietAiRecordWorker.enqueue(context, req.id)
                                                            refreshDay(selectedDate)
                                                        }.onFailure {
                                                            toaster.show(it.message ?: "重试失败", type = ToastType.Error)
                                                        }
                                                    }
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 餐食分区小标题
                item(key = "meals_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (selectedDate == today) "今日食记" else "${selectedDate.monthValue}月${selectedDate.dayOfMonth}日食记",
                            style = MaterialTheme.typography.titleMedium,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${snapshot.records.size} 餐",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // 视觉重心二：以餐食图片为主角的美食卡片流
                if (snapshot.records.isEmpty()) {
                    item(key = "meals_empty") {
                        DietEmptyMealsCard(
                            onAiRecord = { showAiSheet = true },
                        )
                    }
                } else {
                    items(snapshot.records, key = { it.id }) { meal ->
                        DietSwipeDeleteWrapper(
                            direction = DietSwipeDirection.LEFT,
                            onDelete = { deleteCandidate = meal },
                        ) { isRevealed, closeMenu ->
                            DietMealCard(
                                meal = meal,
                                onEdit = {
                                    if (isRevealed) {
                                        closeMenu()
                                    } else {
                                        editingRecord = meal
                                        showManualSheet = true
                                    }
                                },
                                onPreviewPhoto = { index ->
                                    if (isRevealed) {
                                        closeMenu()
                                    } else {
                                        photoViewer = DietPhotoViewerState(
                                            imageIds = meal.imageIds,
                                            initialIndex = index,
                                            title = meal.foodName,
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 视觉重心一：今日营养仪表盘
 * - 左：大号等宽热量主数 + 剩余/超标柔和提示
 * - 右：Canvas 弹簧渐层热量进度环
 * - 下：2x2 紧凑低饱和莫兰迪四大营养素进度条
 */
@Composable
private fun DietDashboardCard(
    snapshot: DietDaySnapshot,
    isToday: Boolean,
    onSetupProfile: () -> Unit,
) {
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens
    val consumed = snapshot.totals.calories.roundToInt()
    val target = snapshot.targets.calories?.roundToInt()
    val rawRatio = if (target != null && target > 0) (snapshot.totals.calories / target).toFloat() else 0f
    val animProgress by animateFloatAsState(
        targetValue = rawRatio.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.84f, stiffness = 260f),
        label = "dietRingProgress",
    )
    val isOver = target != null && consumed > target

    val statusHint = when {
        snapshot.targets.status == "no_profile" -> "点右上角设置身高体重，开启每日营养目标"
        isOver -> "已超出目标 ${consumed - (target ?: 0)} kcal"
        target != null -> "还可摄入 ${(target - consumed).coerceAtLeast(0)} kcal"
        else -> ""
    }

    FrostedGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        containerColor = if (isDark) Color(0xFF171A24) else Color.White,
        surfaceAlpha = if (isDark) 0.16f else null,
        sheenAlphaScale = if (isDark) 0.55f else null,
        shadowElevation = 8.dp,
        contentPadding = PaddingValues(18.dp),
    ) {
        Text(
            text = if (isToday) "今日摄入" else "当日摄入",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = String.format(Locale.getDefault(), "%,d", consumed),
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 34.sp,
                            fontFeatureSettings = "tnum",
                            letterSpacing = (-0.8).sp,
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (target != null) "/ ${String.format(Locale.getDefault(), "%,d", target)} kcal" else "kcal",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
                Text(
                    text = statusHint,
                    style = MaterialTheme.typography.labelMedium,
                    color = when {
                        snapshot.targets.status == "no_profile" -> tokens.accentHighlight
                        isOver -> COLOR_PROTEIN
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = if (snapshot.targets.status == "no_profile") {
                        Modifier.clickable(onClick = onSetupProfile)
                    } else Modifier,
                )
            }

            Spacer(Modifier.width(12.dp))

            // 弹簧热量进度环
            Box(
                modifier = Modifier.size(84.dp),
                contentAlignment = Alignment.Center,
            ) {
                val trackColor = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.07f)
                val ringStart = if (isOver) COLOR_PROTEIN else tokens.accentHighlight
                val ringEnd = if (isOver) Color(0xFFF2A477) else Color(0xFF5B8C6E)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeW = 7.5.dp.toPx()
                    val inset = strokeW / 2f + 2.dp.toPx()
                    val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                    val topLeft = Offset(inset, inset)
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round),
                    )
                    if (animProgress > 0.005f) {
                        drawArc(
                            brush = Brush.sweepGradient(listOf(ringStart, ringEnd, ringStart)),
                            startAngle = -90f,
                            sweepAngle = 360f * animProgress,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round),
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = snapshot.progress?.let { "${it.roundToInt()}%" } ?: "—",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 17.sp,
                            fontFeatureSettings = "tnum",
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = if (isOver) COLOR_PROTEIN else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "目标",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        HorizontalDivider(thickness = 0.6.dp, color = tokens.hairlineDivider)
        Spacer(Modifier.height(12.dp))

        // 2x2 紧凑四大营养素网格
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                NutrientMetricBar(
                    label = "蛋白质",
                    value = snapshot.totals.protein,
                    target = snapshot.targets.protein,
                    color = COLOR_PROTEIN,
                    modifier = Modifier.weight(1f),
                )
                NutrientMetricBar(
                    label = "碳水",
                    value = snapshot.totals.carbs,
                    target = snapshot.targets.carbs,
                    color = COLOR_CARBS,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                NutrientMetricBar(
                    label = "脂肪",
                    value = snapshot.totals.fat,
                    target = snapshot.targets.fat,
                    color = COLOR_FAT,
                    modifier = Modifier.weight(1f),
                )
                NutrientMetricBar(
                    label = "膳食纤维",
                    value = snapshot.totals.fiber,
                    target = snapshot.targets.fiber,
                    color = COLOR_FIBER,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun NutrientMetricBar(
    label: String,
    value: Double,
    target: Double?,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalDarkMode.current
    val ratio = if (target != null && target > 0.0) (value / target).toFloat().coerceIn(0f, 1f) else 0f
    val animRatio by animateFloatAsState(
        targetValue = ratio,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = 320f),
        label = "nutBar_$label",
    )
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(color),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = "${formatCompactNum(value)} / ${target?.let(::formatCompactNum) ?: "—"}g",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(CircleShape)
                .background(if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f)),
        ) {
            if (animRatio > 0.005f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animRatio)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(color),
                )
            }
        }
    }
}

/**
 * 视觉重心二：以餐食照片为主角的磨砂手账卡片
 * - 单图：16:10 宽幅高清相框 + 轻拟物相纸边 + 浮层餐次/热量徽章
 * - 多图：横向高清画廊（露边引导滑动）
 * - 无图：紧凑精致纯文字布局，不留空框
 */
@Composable
private fun DietMealCard(
    meal: DietMealRecord,
    onEdit: () -> Unit,
    onPreviewPhoto: (Int) -> Unit,
) {
    val context = LocalContext.current
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens
    val hasPhotos = meal.imageIds.isNotEmpty()
    val timeText = remember(meal.createdAt) { formatMealTime(meal.createdAt) }

    FrostedGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        containerColor = if (isDark) Color(0xFF171A24) else Color.White,
        surfaceAlpha = if (isDark) 0.15f else null,
        sheenAlphaScale = if (isDark) 0.45f else null,
        shadowElevation = 6.dp,
        contentPadding = PaddingValues(if (hasPhotos) 10.dp else 16.dp),
    ) {
        if (hasPhotos) {
            // 照片主角区：轻拟物相纸白边 + 高清画幅
            val photoFrameBorder = if (isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.92f)
            if (meal.imageIds.size == 1) {
                val imgId = meal.imageIds.first()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 10f)
                        .shadow(
                            elevation = 4.dp,
                            shape = RoundedCornerShape(17.dp),
                            ambientColor = Color.Black.copy(alpha = 0.18f),
                            spotColor = Color.Black.copy(alpha = 0.18f),
                        )
                        .clip(RoundedCornerShape(17.dp))
                        .border(1.2.dp, photoFrameBorder, RoundedCornerShape(17.dp))
                        .background(if (isDark) Color(0xFF222634) else Color(0xFFECE6DE))
                        .clickable { onPreviewPhoto(0) },
                ) {
                    AsyncImage(
                        model = remember(imgId) { dietImageFile(context, imgId) },
                        contentDescription = meal.foodName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    // 底部极淡暗角渐变，保证浮层徽章在亮色菜品图上也清晰
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Black.copy(alpha = 0.14f),
                                    0.35f to Color.Transparent,
                                    0.65f to Color.Transparent,
                                    1f to Color.Black.copy(alpha = 0.42f),
                                ),
                            ),
                    )
                    // 左上角：餐次 + 时间轻徽章
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.46f))
                            .border(0.6.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(meal.mealType.tint),
                        )
                        Text(
                            text = if (timeText.isNotBlank()) "${meal.mealType.label} · $timeText" else meal.mealType.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = Color.White,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    // 右下角：热量胶囊
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.54f))
                            .border(0.6.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                            .padding(horizontal = 11.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = "${meal.calories.roundToInt()}",
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "kcal",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.padding(bottom = 1.dp),
                        )
                    }
                }
            } else {
                // 多图画廊：主图宽幅 + 露边引导横滑
                Box(modifier = Modifier.fillMaxWidth()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(meal.imageIds) { idx, imgId ->
                            Box(
                                modifier = Modifier
                                    .width(236.dp)
                                    .height(158.dp)
                                    .shadow(
                                        elevation = 4.dp,
                                        shape = RoundedCornerShape(16.dp),
                                        ambientColor = Color.Black.copy(alpha = 0.16f),
                                        spotColor = Color.Black.copy(alpha = 0.16f),
                                    )
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(1.2.dp, photoFrameBorder, RoundedCornerShape(16.dp))
                                    .background(if (isDark) Color(0xFF222634) else Color(0xFFECE6DE))
                                    .clickable { onPreviewPhoto(idx) },
                            ) {
                                AsyncImage(
                                    model = remember(imgId) { dietImageFile(context, imgId) },
                                    contentDescription = meal.foodName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(8.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.48f))
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = "${idx + 1}/${meal.imageIds.size}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = Color.White,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 照片下方信息区（点击编辑）
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onEdit)
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = meal.foodName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (meal.imageIds.size > 1) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${meal.calories.roundToInt()} kcal",
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.accentHighlight,
                        )
                    } else if (meal.rating > 0) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "★ ${meal.rating}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = Color(0xFFD99A4E),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                if (meal.imageIds.size > 1 || meal.restaurant.isNotBlank()) {
                    val meta = buildList {
                        if (meal.imageIds.size > 1) {
                            add(if (timeText.isNotBlank()) "${meal.mealType.label} · $timeText" else meal.mealType.label)
                        }
                        if (meal.restaurant.isNotBlank()) add(meal.restaurant)
                        if (meal.imageIds.size > 1 && meal.rating > 0) add("★ ${meal.rating}")
                    }.joinToString(" · ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                DietCompactNutrientsRow(meal = meal)

                if (meal.note.isNotBlank()) {
                    Text(
                        text = meal.note.trim(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        } else {
            // 无照片紧凑布局
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onEdit),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(meal.mealType.tint.copy(alpha = if (isDark) 0.22f else 0.15f))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = meal.mealType.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isDark) lerp(meal.mealType.tint, Color.White, 0.28f) else meal.mealType.tint,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        if (timeText.isNotBlank()) {
                            Text(
                                text = timeText,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (meal.restaurant.isNotBlank()) {
                            Text(
                                text = "· ${meal.restaurant}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        } else if (meal.rating > 0) {
                            Text(
                                text = "★ ${meal.rating}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = Color(0xFFD99A4E),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "${meal.calories.roundToInt()}",
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "kcal",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 2.dp),
                        )
                    }
                }

                Text(
                    text = meal.foodName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                DietCompactNutrientsRow(meal = meal)

                if (meal.note.isNotBlank()) {
                    Text(
                        text = meal.note.trim(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun DietCompactNutrientsRow(meal: DietMealRecord) {
    val isDark = LocalDarkMode.current
    val pillBg = if (isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.52f)
    val items = listOf(
        Triple("蛋白", meal.protein, COLOR_PROTEIN),
        Triple("碳水", meal.carbs, COLOR_CARBS),
        Triple("脂肪", meal.fat, COLOR_FAT),
        Triple("纤维", meal.fiber, COLOR_FIBER),
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items.forEach { (label, value, color) ->
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(pillBg)
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(color),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "$label ${formatCompactNum(value)}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun DietEmptyMealsCard(onAiRecord: () -> Unit) {
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens
    FrostedGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        containerColor = if (isDark) Color(0xFF171A24) else Color.White,
        surfaceAlpha = if (isDark) 0.14f else null,
        shadowElevation = 0.dp,
        contentPadding = PaddingValues(vertical = 26.dp, horizontal = 20.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(tokens.accentHighlight.copy(alpha = if (isDark) 0.18f else 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = HugeIcons.SpoonAndFork,
                    contentDescription = null,
                    tint = tokens.accentHighlight,
                    modifier = Modifier.size(21.dp),
                )
            }
            Text(
                text = "这一天还没有餐食记录",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            FrostedGlassPill(
                emphasized = true,
                onClick = onAiRecord,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Icon(
                    imageVector = HugeIcons.Camera01,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                )
                Text("拍一餐让 AI 记", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

private enum class DietSwipeDirection {
    LEFT,
    RIGHT,
}

@Composable
private fun DietAiRequestBanner(
    request: DietAiRequestItem,
    onClick: (() -> Unit)? = null,
    onRetry: () -> Unit,
) {
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens
    val isFailed = request.status == "failed"

    FrostedGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(16.dp),
        containerColor = if (isDark) Color(0xFF171A24) else Color.White,
        surfaceAlpha = if (isDark) 0.18f else null,
        shadowElevation = 0.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!isFailed) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = tokens.accentHighlight,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        isFailed -> "AI 记录未能完成"
                        request.status == "running" -> "AI 正在分析照片与营养…"
                        else -> "已排队，等待 AI 识别…"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = if (isFailed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                )
                if (!isFailed && request.description.isNotBlank()) {
                    Text(
                        text = request.description,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (isFailed) {
                FrostedGlassPill(
                    emphasized = true,
                    onClick = onRetry,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text("重试", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun DietSwipeDeleteWrapper(
    direction: DietSwipeDirection = DietSwipeDirection.LEFT,
    enabled: Boolean = true,
    onDelete: () -> Unit,
    content: @Composable (isRevealed: Boolean, closeMenu: () -> Unit) -> Unit,
) {
    val density = LocalDensity.current
    val maxRevealPx = with(density) { 58.dp.toPx() }
    val offsetX = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val latestMaxPx by rememberUpdatedState(maxRevealPx)
    val latestEnabled by rememberUpdatedState(enabled)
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
        val revealedPx = when (direction) {
            DietSwipeDirection.LEFT -> (-offsetX.value).coerceAtLeast(0f)
            DietSwipeDirection.RIGHT -> offsetX.value.coerceAtLeast(0f)
        }
        if (revealedPx > 0.5f) {
            val revealedWidthDp = with(density) { revealedPx.toDp() }
            val actionAlpha = (revealedPx / (maxRevealPx * 0.65f)).coerceIn(0f, 1f)
            val isLeftDir = direction == DietSwipeDirection.LEFT
            Box(
                modifier = Modifier
                    .align(if (isLeftDir) Alignment.CenterEnd else Alignment.CenterStart)
                    .width(revealedWidthDp)
                    .matchParentSize()
                    .clipToBounds()
                    .alpha(actionAlpha),
                contentAlignment = if (isLeftDir) Alignment.CenterEnd else Alignment.CenterStart,
            ) {
                Box(
                    modifier = Modifier
                        .padding(start = if (isLeftDir) 0.dp else 6.dp, end = if (isLeftDir) 6.dp else 0.dp)
                        .size(40.dp)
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
                        contentDescription = "删除",
                        tint = if (isDark) lerp(errorColor, Color.White, 0.25f) else errorColor,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .pointerInput(direction, latestMaxPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (!latestEnabled && offsetX.value == 0f) return@awaitEachGesture
                        val velocityTracker = VelocityTracker()
                        var accepted = false
                        val start = awaitHorizontalTouchSlopOrCancellation(down.id) { change, overSlop ->
                            val isRevealedNow = when (direction) {
                                DietSwipeDirection.LEFT -> offsetX.value < -0.5f
                                DietSwipeDirection.RIGHT -> offsetX.value > 0.5f
                            }
                            val matchesDirection = when (direction) {
                                DietSwipeDirection.LEFT -> overSlop < 0f
                                DietSwipeDirection.RIGHT -> overSlop > 0f
                            }
                            if (!latestEnabled || (!isRevealedNow && !matchesDirection)) {
                                // 未展开删除按钮且滑动方向不匹配时，不消费事件，交由外层全局左右切天处理
                                return@awaitHorizontalTouchSlopOrCancellation
                            }
                            accepted = true
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val initialTarget = when (direction) {
                                DietSwipeDirection.LEFT -> (offsetX.value + overSlop).coerceIn(-latestMaxPx * 1.15f, 14f)
                                DietSwipeDirection.RIGHT -> (offsetX.value + overSlop).coerceIn(-14f, latestMaxPx * 1.15f)
                            }
                            scope.launch {
                                offsetX.stop()
                                offsetX.snapTo(initialTarget)
                            }
                        }
                        if (start != null && accepted) {
                            val finished = horizontalDrag(start.id) { change ->
                                val dx = change.positionChange().x
                                change.consume()
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                val raw = offsetX.value + dx
                                val bounded = when (direction) {
                                    DietSwipeDirection.LEFT -> when {
                                        raw > 0f -> raw * 0.22f
                                        raw < -latestMaxPx -> -latestMaxPx + (raw + latestMaxPx) * 0.22f
                                        else -> raw
                                    }
                                    DietSwipeDirection.RIGHT -> when {
                                        raw < 0f -> raw * 0.22f
                                        raw > latestMaxPx -> latestMaxPx + (raw - latestMaxPx) * 0.22f
                                        else -> raw
                                    }
                                }
                                scope.launch { offsetX.snapTo(bounded) }
                            }
                            val vx = velocityTracker.calculateVelocity().x
                            val shouldReveal = when (direction) {
                                DietSwipeDirection.LEFT -> finished && (offsetX.value < -latestMaxPx * 0.45f || vx < -480f)
                                DietSwipeDirection.RIGHT -> finished && (offsetX.value > latestMaxPx * 0.45f || vx > 480f)
                            }
                            val target = when {
                                !shouldReveal -> 0f
                                direction == DietSwipeDirection.LEFT -> -latestMaxPx
                                else -> latestMaxPx
                            }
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
            val isRevealed = when (direction) {
                DietSwipeDirection.LEFT -> offsetX.value < -latestMaxPx * 0.2f
                DietSwipeDirection.RIGHT -> offsetX.value > latestMaxPx * 0.2f
            }
            content(isRevealed, closeMenu)
        }
    }
}

/**
 * 全屏磨砂高清看图浮层：点击照片大图欣赏，多图支持点击缩略切换
 */
@Composable
private fun DietPhotoViewerOverlay(
    state: DietPhotoViewerState?,
    overlayHazeState: HazeState,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val retained = rememberRetainedState(state)
    var currentIndex by remember(state) { mutableIntStateOf(state?.initialIndex ?: 0) }
    val blurEnabled = shouldEnableFrostedBlur()

    BackHandler(enabled = state != null) { onDismiss() }

    AnimatedVisibility(
        visible = state != null,
        enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.96f, animationSpec = spring(dampingRatio = 0.86f, stiffness = 400f)),
        exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.96f),
        modifier = Modifier
            .fillMaxSize()
            .zIndex(40f),
    ) {
        val current = retained ?: return@AnimatedVisibility
        val safeIdx = currentIndex.coerceIn(0, (current.imageIds.size - 1).coerceAtLeast(0))
        val activeId = current.imageIds.getOrNull(safeIdx).orEmpty()

        val bgModifier = if (blurEnabled) {
            Modifier.hazeEffect(
                state = overlayHazeState,
                style = HazeStyle(
                    backgroundColor = Color.Transparent,
                    tint = HazeTint(Color.Black.copy(alpha = 0.68f)),
                    blurRadius = 16.dp,
                    fallbackTint = HazeTint(Color.Black.copy(alpha = 0.84f)),
                ),
            )
        } else {
            Modifier.background(Color.Black.copy(alpha = 0.86f))
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(bgModifier)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                )
                .padding(horizontal = 18.dp, vertical = 32.dp),
        ) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(top = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = current.title + if (current.imageIds.size > 1) " (${safeIdx + 1}/${current.imageIds.size})" else "",
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    color = Color.White,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = HugeIcons.Cancel01,
                        contentDescription = "关闭",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            if (activeId.isNotBlank()) {
                AsyncImage(
                    model = remember(activeId) { dietImageFile(context, activeId) },
                    contentDescription = current.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp)),
                )
            }

            if (current.imageIds.size > 1) {
                LazyRow(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(current.imageIds) { idx, id ->
                        val active = idx == safeIdx
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    width = if (active) 2.dp else 0.8.dp,
                                    color = if (active) Color.White else Color.White.copy(alpha = 0.3f),
                                    shape = RoundedCornerShape(10.dp),
                                )
                                .clickable { currentIndex = idx },
                        ) {
                            AsyncImage(
                                model = remember(id) { dietImageFile(context, id) },
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DietPhotoPickerStrip(
    selectedIds: List<String>,
    refPhotos: List<DietRefPhoto>,
    onTakePhoto: () -> Unit,
    onPickGallery: () -> Unit,
    onToggleRef: (String) -> Unit,
    onRemoveSelected: (String) -> Unit,
) {
    val context = LocalContext.current
    val tokens = MaterialTheme.chatUiTokens

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FrostedGlassPill(
                emphasized = true,
                onClick = onTakePhoto,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(HugeIcons.Camera01, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("拍照上传", style = MaterialTheme.typography.labelLarge)
                }
            }
            FrostedGlassPill(
                onClick = onPickGallery,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(HugeIcons.Image02, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("相册选择", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        if (selectedIds.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(selectedIds, key = { it }) { id ->
                    Box(modifier = Modifier.size(72.dp)) {
                        AsyncImage(
                            model = remember(id) { dietImageFile(context, id) },
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, tokens.hairlineDivider, RoundedCornerShape(12.dp)),
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.62f))
                                .clickable { onRemoveSelected(id) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = HugeIcons.Cancel01,
                                contentDescription = "移除图片",
                                tint = Color.White,
                                modifier = Modifier.size(11.dp),
                            )
                        }
                    }
                }
            }
        }

        if (refPhotos.isNotEmpty()) {
            Text(
                text = "引用今天聊天或手账中的图片",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(refPhotos, key = { it.id }) { ref ->
                    val chosen = ref.id in selectedIds
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(
                                width = if (chosen) 2.dp else 0.8.dp,
                                color = if (chosen) tokens.accentHighlight else tokens.hairlineDivider,
                                shape = RoundedCornerShape(12.dp),
                            )
                            .clickable { onToggleRef(ref.id) },
                    ) {
                        AsyncImage(
                            model = remember(ref.id) { dietImageFile(context, ref.id) },
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (chosen) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(tokens.accentHighlight),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = HugeIcons.Tick01,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(11.dp),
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
private fun DietAiRecordSheet(
    visible: Boolean,
    overlayHazeState: HazeState,
    refPhotos: List<DietRefPhoto>,
    onTakePhoto: ((List<String>) -> Unit) -> Unit,
    onPickGallery: ((List<String>) -> Unit) -> Unit,
    onDiscardTempImage: (String) -> Unit,
    onSubmit: (String, List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val toaster = LocalToaster.current
    var description by remember(visible) { mutableStateOf("") }
    var selectedIds by remember(visible) { mutableStateOf<List<String>>(emptyList()) }
    var uploadedIds by remember(visible) { mutableStateOf<Set<String>>(emptySet()) }

    fun addImages(newIds: List<String>) {
        val merged = (selectedIds + newIds).distinct().take(6)
        selectedIds = merged
        uploadedIds = uploadedIds + newIds
    }

    FrostedModalSheet(
        visible = visible,
        overlayHazeState = overlayHazeState,
        title = "让 AI 记一餐",
        onDismissRequest = {
            uploadedIds.forEach(onDiscardTempImage)
            onDismiss()
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 540.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            DietPhotoPickerStrip(
                selectedIds = selectedIds,
                refPhotos = refPhotos,
                onTakePhoto = { onTakePhoto(::addImages) },
                onPickGallery = { onPickGallery(::addImages) },
                onToggleRef = { id ->
                    selectedIds = if (id in selectedIds) selectedIds - id else (selectedIds + id).take(6)
                },
                onRemoveSelected = { id ->
                    selectedIds = selectedIds - id
                    if (id in uploadedIds) {
                        uploadedIds = uploadedIds - id
                        onDiscardTempImage(id)
                    }
                },
            )

            FrostedTextField(
                value = description,
                onValueChange = { description = it },
                label = "补充描述（可选）",
                placeholder = "例如：午餐，两人份中的一半，少油",
                singleLine = false,
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )

            FrostedGlassButton(
                text = "让 AI 分析并记录",
                tone = FrostedButtonTone.Accent,
                onClick = {
                    if (description.isBlank() && selectedIds.isEmpty()) {
                        toaster.show("请上传餐食照片或输入描述", type = ToastType.Warning)
                        return@FrostedGlassButton
                    }
                    uploadedIds = emptySet()
                    onSubmit(description.trim(), selectedIds)
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(4.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DietManualEditSheet(
    visible: Boolean,
    overlayHazeState: HazeState,
    initialRecord: DietMealRecord?,
    refPhotos: List<DietRefPhoto>,
    onTakePhoto: ((List<String>) -> Unit) -> Unit,
    onPickGallery: ((List<String>) -> Unit) -> Unit,
    onDiscardTempImage: (String) -> Unit,
    onSave: (JsonObject) -> Unit,
    onDismiss: () -> Unit,
) {
    val tokens = MaterialTheme.chatUiTokens
    val haptic = LocalHapticFeedback.current
    val toaster = LocalToaster.current

    var mealType by remember(visible, initialRecord?.id) { mutableStateOf(initialRecord?.mealType ?: DietMealType.LUNCH) }
    var foodName by remember(visible, initialRecord?.id) { mutableStateOf(initialRecord?.foodName.orEmpty()) }
    var subItems by remember(visible, initialRecord?.id) { mutableStateOf(initialRecord?.foodItems.orEmpty()) }
    var calories by remember(visible, initialRecord?.id) { mutableStateOf(initialRecord?.calories?.takeIf { it > 0 }?.let(::formatCompactNum).orEmpty()) }
    var protein by remember(visible, initialRecord?.id) { mutableStateOf(initialRecord?.protein?.takeIf { it > 0 }?.let(::formatCompactNum).orEmpty()) }
    var carbs by remember(visible, initialRecord?.id) { mutableStateOf(initialRecord?.carbs?.takeIf { it > 0 }?.let(::formatCompactNum).orEmpty()) }
    var fat by remember(visible, initialRecord?.id) { mutableStateOf(initialRecord?.fat?.takeIf { it > 0 }?.let(::formatCompactNum).orEmpty()) }
    var fiber by remember(visible, initialRecord?.id) { mutableStateOf(initialRecord?.fiber?.takeIf { it > 0 }?.let(::formatCompactNum).orEmpty()) }
    var rating by remember(visible, initialRecord?.id) { mutableIntStateOf(initialRecord?.rating ?: 0) }
    var restaurant by remember(visible, initialRecord?.id) { mutableStateOf(initialRecord?.restaurant.orEmpty()) }
    var note by remember(visible, initialRecord?.id) { mutableStateOf(initialRecord?.note.orEmpty()) }
    var selectedIds by remember(visible, initialRecord?.id) { mutableStateOf(initialRecord?.imageIds.orEmpty()) }
    var uploadedIds by remember(visible, initialRecord?.id) { mutableStateOf<Set<String>>(emptySet()) }

    fun addImages(newIds: List<String>) {
        selectedIds = (selectedIds + newIds).distinct().take(6)
        uploadedIds = uploadedIds + newIds
    }

    FrostedModalSheet(
        visible = visible,
        overlayHazeState = overlayHazeState,
        title = if (initialRecord == null) "手动记一餐" else "编辑餐食",
        onDismissRequest = {
            uploadedIds.forEach(onDiscardTempImage)
            onDismiss()
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                DietMealType.entries.forEach { type ->
                    FrostedSelectChip(
                        label = type.label,
                        selected = mealType == type,
                        onClick = { mealType = type },
                    )
                }
            }

            FrostedTextField(
                value = foodName,
                onValueChange = { foodName = it },
                label = "餐食名称",
                placeholder = "例如：鸡胸肉杂粮饭",
                modifier = Modifier.fillMaxWidth(),
            )

            // 营养素双列网格
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FrostedTextField(
                    value = calories,
                    onValueChange = { calories = it },
                    label = "热量 kcal",
                    placeholder = "0",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f),
                )
                FrostedTextField(
                    value = protein,
                    onValueChange = { protein = it },
                    label = "蛋白质 g",
                    placeholder = "0",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FrostedTextField(
                    value = carbs,
                    onValueChange = { carbs = it },
                    label = "碳水 g",
                    placeholder = "0",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f),
                )
                FrostedTextField(
                    value = fat,
                    onValueChange = { fat = it },
                    label = "脂肪 g",
                    placeholder = "0",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FrostedTextField(
                    value = fiber,
                    onValueChange = { fiber = it },
                    label = "膳食纤维 g",
                    placeholder = "0",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f),
                )
                FrostedTextField(
                    value = restaurant,
                    onValueChange = { restaurant = it },
                    label = "餐馆 / 地点",
                    placeholder = "可选",
                    modifier = Modifier.weight(1f),
                )
            }

            // 5 星点按评分
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "口感评分",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (s in 1..5) {
                        val filled = s <= rating
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (filled) Color(0xFFD99A4E).copy(alpha = 0.16f) else Color.Transparent)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    rating = if (rating == s) 0 else s
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = HugeIcons.Star,
                                contentDescription = "$s 星",
                                tint = if (filled) Color(0xFFD99A4E) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f),
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }
            }

            // 分项食物（可选）
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "餐食分项（可选）",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FrostedGlassPill(
                        onClick = { subItems = subItems + DietFoodSubItem() },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Icon(HugeIcons.Add01, contentDescription = null, modifier = Modifier.size(13.dp))
                        Text("添加食物", style = MaterialTheme.typography.labelSmall)
                    }
                }
                subItems.forEachIndexed { idx, item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FrostedTextField(
                            value = item.name,
                            onValueChange = { v ->
                                subItems = subItems.toMutableList().also { it[idx] = item.copy(name = v) }
                            },
                            placeholder = "食物名",
                            modifier = Modifier.weight(1.3f),
                        )
                        FrostedTextField(
                            value = item.amount,
                            onValueChange = { v ->
                                subItems = subItems.toMutableList().also { it[idx] = item.copy(amount = v) }
                            },
                            placeholder = "份量",
                            modifier = Modifier.weight(0.9f),
                        )
                        FrostedCircleIconButton(
                            icon = HugeIcons.Cancel01,
                            contentDescription = "删除分项",
                            useLiveBlur = false,
                            size = 30.dp,
                            iconSize = 13.dp,
                            onClick = {
                                subItems = subItems.toMutableList().also { it.removeAt(idx) }
                            },
                        )
                    }
                }
            }

            FrostedTextField(
                value = note,
                onValueChange = { note = it },
                label = "备注（可选）",
                placeholder = "味道、饱腹感或下次点单提醒",
                singleLine = false,
                minLines = 2,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )

            DietPhotoPickerStrip(
                selectedIds = selectedIds,
                refPhotos = refPhotos,
                onTakePhoto = { onTakePhoto(::addImages) },
                onPickGallery = { onPickGallery(::addImages) },
                onToggleRef = { id ->
                    selectedIds = if (id in selectedIds) selectedIds - id else (selectedIds + id).take(6)
                },
                onRemoveSelected = { id ->
                    selectedIds = selectedIds - id
                    if (id in uploadedIds) {
                        uploadedIds = uploadedIds - id
                        onDiscardTempImage(id)
                    }
                },
            )

            FrostedGlassButton(
                text = "保存餐食",
                tone = FrostedButtonTone.Accent,
                onClick = {
                    if (foodName.isBlank()) {
                        toaster.show("请填写餐食名称", type = ToastType.Warning)
                        return@FrostedGlassButton
                    }
                    val payload = buildJsonObject {
                        initialRecord?.id?.takeIf { it.isNotBlank() }?.let { put("id", it) }
                        put("meal_type", mealType.id)
                        put("food_name", foodName.trim())
                        put(
                            "food_items",
                            buildJsonArray {
                                subItems.filter { it.name.isNotBlank() || it.amount.isNotBlank() }.forEach { sub ->
                                    add(
                                        buildJsonObject {
                                            put("name", sub.name.trim())
                                            put("amount", sub.amount.trim())
                                        },
                                    )
                                }
                            },
                        )
                        put("calories", calories.toDoubleOrNull() ?: 0.0)
                        put("protein", protein.toDoubleOrNull() ?: 0.0)
                        put("carbs", carbs.toDoubleOrNull() ?: 0.0)
                        put("fat", fat.toDoubleOrNull() ?: 0.0)
                        put("fiber", fiber.toDoubleOrNull() ?: 0.0)
                        if (rating in 1..5) put("rating", rating) else put("rating", JsonNull)
                        put("restaurant", restaurant.trim())
                        put("note", note.trim())
                        put("image_ids", buildJsonArray { selectedIds.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } })
                    }
                    uploadedIds = emptySet()
                    onSave(payload)
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun DietFinderSheet(
    visible: Boolean,
    overlayHazeState: HazeState,
    repository: DietRepository,
    onJumpToDate: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens
    var mode by rememberSaveable { mutableIntStateOf(0) } // 0 = 随机推荐, 1 = 搜索历史
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<DietFinderEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }

    suspend fun loadRecommendations() {
        loading = true
        runCatching {
            val all = withContext(Dispatchers.IO) { repository.allRecords() }
            val highRated = all.filter { (_, rec) -> (rec["rating"]?.jsonPrimitive?.doubleOrNull ?: 0.0) >= 4.0 }
            val count = when {
                highRated.size >= 3 -> 3
                highRated.size == 2 -> 2
                else -> highRated.size
            }
            results = highRated.shuffled().take(count).map { (day, rec) ->
                DietFinderEntry(date = day, record = parseMealRecord(rec, day))
            }
        }
        loading = false
    }

    suspend fun runSearch() {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return
        loading = true
        runCatching {
            val all = withContext(Dispatchers.IO) { repository.allRecords() }
            results = all.filter { (_, rec) ->
                val foods = (rec["food_items"] as? JsonArray).orEmpty().joinToString(" ") { item ->
                    val f = item as? JsonObject
                    listOf("name", "amount").joinToString(" ") { f?.str(it).orEmpty() }
                }
                listOf("food_name", "restaurant", "note").joinToString(" ") { rec.str(it) }
                    .plus(" $foods").lowercase(Locale.ROOT).contains(q)
            }.sortedWith(
                compareByDescending<Pair<String, JsonObject>> { it.first }
                    .thenByDescending { it.second.str("created_at") },
            ).take(40).map { (day, rec) ->
                DietFinderEntry(date = day, record = parseMealRecord(rec, day))
            }
        }
        loading = false
    }

    LaunchedEffect(visible, mode) {
        if (visible && mode == 0) loadRecommendations()
    }

    FrostedModalSheet(
        visible = visible,
        overlayHazeState = overlayHazeState,
        title = "找餐与推荐",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FrostedSelectChip(
                        label = "随机推荐",
                        selected = mode == 0,
                        onClick = { mode = 0 },
                    )
                    FrostedSelectChip(
                        label = "搜索吃过的餐",
                        selected = mode == 1,
                        onClick = {
                            mode = 1
                            results = emptyList()
                        },
                    )
                }
                if (mode == 0) {
                    FrostedGlassPill(
                        emphasized = true,
                        onClick = { scope.launch { loadRecommendations() } },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Icon(HugeIcons.Shuffle, contentDescription = null, modifier = Modifier.size(13.dp))
                        Text(
                            text = "换一组",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            if (mode == 1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FrostedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = "搜索餐名、食物、餐馆或备注",
                        modifier = Modifier.weight(1f),
                    )
                    FrostedGlassPill(
                        emphasized = true,
                        onClick = { scope.launch { runSearch() } },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Text("搜索", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            when {
                loading -> Text(
                    text = "正在查找…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                results.isEmpty() && mode == 0 -> Text(
                    text = "还没有 4 星及以上的餐食",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                results.isEmpty() && query.isNotBlank() -> Text(
                    text = "没有找到匹配的餐食",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    results.forEach { entry ->
                        val meal = entry.record
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.46f))
                                .border(0.7.dp, tokens.hairlineDivider, RoundedCornerShape(14.dp))
                                .clickable { onJumpToDate(entry.date) }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (meal.imageIds.isNotEmpty()) {
                                AsyncImage(
                                    model = remember(meal.imageIds.first()) { dietImageFile(context, meal.imageIds.first()) },
                                    contentDescription = meal.foodName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = meal.foodName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = buildList {
                                        add(entry.date)
                                        add("${meal.calories.roundToInt()} kcal")
                                        if (meal.rating > 0) add("★ ${meal.rating}")
                                        if (meal.restaurant.isNotBlank()) add(meal.restaurant)
                                    }.joinToString(" · "),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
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
private fun DietProfileSheet(
    visible: Boolean,
    overlayHazeState: HazeState,
    date: LocalDate,
    repository: DietRepository,
    onSaved: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val toaster = LocalToaster.current
    var effectiveDate by remember(visible, date) { mutableStateOf(date.toString()) }
    var age by remember(visible) { mutableStateOf("") }
    var height by remember(visible) { mutableStateOf("") }
    var weight by remember(visible) { mutableStateOf("") }
    var fatRatio by remember(visible) { mutableStateOf("0.28") }

    LaunchedEffect(visible, date) {
        if (!visible) return@LaunchedEffect
        runCatching {
            val rows = withContext(Dispatchers.IO) { repository.profileHistory() }
                .filterIsInstance<JsonObject>()
            val current = rows.filter { it.str("effective_date") <= date.toString() }
                .maxByOrNull { it.str("effective_date") }
            if (current != null) {
                effectiveDate = current.str("effective_date").ifBlank { date.toString() }
                age = current.dblOrNull("age")?.let(::formatCompactNum).orEmpty()
                height = current.dblOrNull("height")?.let(::formatCompactNum).orEmpty()
                weight = current.dblOrNull("weight")?.let(::formatCompactNum).orEmpty()
                fatRatio = current.dblOrNull("fat_ratio")?.toString() ?: "0.28"
            }
        }
    }

    FrostedModalSheet(
        visible = visible,
        overlayHazeState = overlayHazeState,
        title = "个人资料与营养目标",
        onDismissRequest = onDismiss,
    ) {
        FrostedTextField(
            value = effectiveDate,
            onValueChange = { effectiveDate = it },
            label = "生效日期 (YYYY-MM-DD)",
            placeholder = date.toString(),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FrostedTextField(
                value = age,
                onValueChange = { age = it },
                label = "年龄",
                placeholder = "25",
                keyboardType = KeyboardType.Number,
                modifier = Modifier.weight(1f),
            )
            FrostedTextField(
                value = height,
                onValueChange = { height = it },
                label = "身高 cm",
                placeholder = "165",
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier.weight(1f),
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FrostedTextField(
                value = weight,
                onValueChange = { weight = it },
                label = "体重 kg",
                placeholder = "55",
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier.weight(1f),
            )
            FrostedTextField(
                value = fatRatio,
                onValueChange = { fatRatio = it },
                label = "脂肪供能比例",
                placeholder = "0.28",
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier.weight(1f),
            )
        }
        FrostedGlassButton(
            text = "保存资料",
            tone = FrostedButtonTone.Accent,
            onClick = {
                val a = age.toDoubleOrNull()
                val h = height.toDoubleOrNull()
                val w = weight.toDoubleOrNull()
                val f = fatRatio.toDoubleOrNull() ?: 0.28
                if (a == null || h == null || w == null || a <= 0 || h <= 0 || w <= 0) {
                    toaster.show("请填写有效的年龄、身高和体重", type = ToastType.Warning)
                    return@FrostedGlassButton
                }
                scope.launch {
                    runCatching {
                        val payload = buildJsonObject {
                            put("effective_date", effectiveDate.trim().ifBlank { date.toString() })
                            put("age", a)
                            put("height", h)
                            put("weight", w)
                            put("fat_ratio", f.coerceIn(0.15, 0.50))
                        }
                        withContext(Dispatchers.IO) { repository.saveProfile(payload) }
                    }.onSuccess {
                        onSaved()
                    }.onFailure {
                        toaster.show(it.message ?: "保存失败", type = ToastType.Error)
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(4.dp))
    }
}
