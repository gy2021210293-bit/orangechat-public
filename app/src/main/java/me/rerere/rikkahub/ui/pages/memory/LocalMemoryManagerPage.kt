/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.ui.pages.memory

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.Add01
import me.rerere.hugeicons.stroke.AiMagic
import me.rerere.hugeicons.stroke.ArrowRight01
import me.rerere.hugeicons.stroke.BookOpen01
import me.rerere.hugeicons.stroke.Brain02
import me.rerere.hugeicons.stroke.Cancel01
import me.rerere.hugeicons.stroke.CheckmarkCircle02
import me.rerere.hugeicons.stroke.Clock02
import me.rerere.hugeicons.stroke.Files02
import me.rerere.hugeicons.stroke.GitFork
import me.rerere.hugeicons.stroke.MoreVertical
import me.rerere.hugeicons.stroke.Note01
import me.rerere.hugeicons.stroke.Package01
import me.rerere.hugeicons.stroke.PencilEdit01
import me.rerere.hugeicons.stroke.Refresh03
import me.rerere.hugeicons.stroke.Search01
import me.rerere.hugeicons.stroke.Sparkles
import me.rerere.rikkahub.data.memory.v1.MemoryConstants
import me.rerere.rikkahub.data.memory.v1.MemoryDateUtils
import me.rerere.rikkahub.data.memory.v1.MemoryImageRecallAttachment
import me.rerere.rikkahub.data.memory.v1.MemoryImageService
import me.rerere.rikkahub.data.memory.v1.MemoryMetabolismInspector
import me.rerere.rikkahub.data.memory.v1.ProfileSourceReferencesJson
import me.rerere.rikkahub.data.memory.v1.db.MemoryCardEntity
import me.rerere.rikkahub.data.memory.v1.db.MemoryConsolidationRunEntity
import me.rerere.rikkahub.data.memory.v1.db.MemoryDailyNoteEntity
import me.rerere.rikkahub.data.memory.v1.db.MemoryEProposalEntity
import me.rerere.rikkahub.data.memory.v1.db.MemoryExperienceCoordinateEntity
import me.rerere.rikkahub.data.memory.v1.db.MemoryFactAuditEntity
import me.rerere.rikkahub.data.memory.v1.db.MemoryMaintenanceTaskEntity
import me.rerere.rikkahub.data.memory.v1.db.MemoryProposalEntity
import me.rerere.rikkahub.data.memory.v1.db.MemoryRelationEntity
import me.rerere.rikkahub.data.memory.v1.db.MemoryTimelineEntity
import me.rerere.rikkahub.data.memory.v1.db.MemoryUserProfileEntity
import me.rerere.rikkahub.data.memory.v1.isEmptyTimelineSuggestion
import me.rerere.rikkahub.data.memory.v1.isOversizedTimelineSuggestion
import me.rerere.rikkahub.data.memory.v1.isOrphanExperienceSuggestion
import me.rerere.rikkahub.ui.components.ui.FROSTED_LIGHT_CARD_ALPHA
import me.rerere.rikkahub.ui.components.ui.FrostedCrystalBackdrop
import me.rerere.rikkahub.ui.components.ui.FrostedButtonTone
import me.rerere.rikkahub.ui.components.ui.FrostedCircleIconButton
import me.rerere.rikkahub.ui.components.ui.FrostedCollapsibleTopBar
import me.rerere.rikkahub.ui.components.ui.FrostedDatePickerDialog
import me.rerere.rikkahub.ui.components.ui.FrostedGlassCard
import me.rerere.rikkahub.ui.components.ui.FrostedGlassPill
import me.rerere.rikkahub.ui.components.ui.FrostedLargeHeader
import me.rerere.rikkahub.ui.components.ui.FrostedPageScaffold
import me.rerere.rikkahub.ui.components.ui.FrostedSelectChip
import me.rerere.rikkahub.ui.components.ui.FrostedTextField
import me.rerere.rikkahub.ui.components.ui.rememberRetainedState
import me.rerere.rikkahub.ui.context.LocalNavController
import me.rerere.rikkahub.ui.theme.LocalDarkMode
import me.rerere.rikkahub.ui.theme.chatUiTokens
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import org.koin.core.parameter.parametersOf
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun LocalMemoryManagerPage(
    ownerType: String,
    ownerId: String,
) {
    val vm: LocalMemoryManagerVM = koinViewModel(
        parameters = { parametersOf(ownerType, ownerId) },
    )
    val navController = LocalNavController.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val cards by vm.cards.collectAsStateWithLifecycle()
    val userProfile by vm.userProfile.collectAsStateWithLifecycle()
    val profileDraftSaveFailure by vm.profileDraftSaveFailure.collectAsStateWithLifecycle()
    val alwaysInjectSelfCards by vm.alwaysInjectSelfCards.collectAsStateWithLifecycle()
    val imageService = koinInject<MemoryImageService>()
    var imagesByMemory by remember { mutableStateOf<Map<String, List<MemoryImageRecallAttachment>>>(emptyMap()) }
    LaunchedEffect(cards, ownerType, ownerId) {
        imagesByMemory = if (ownerType == MemoryConstants.OWNER_TYPE_ASSISTANT && cards.isNotEmpty()) {
            imageService.imagesForMemories(ownerId, cards.map { it.id }, limit = 20).groupBy { it.memoryId }
        } else emptyMap()
    }

    val searchQuery by vm.searchQuery.collectAsStateWithLifecycle()
    val selectedStatus by vm.selectedStatus.collectAsStateWithLifecycle()
    val selfOnly by vm.selfOnly.collectAsStateWithLifecycle()
    val activeCardForHistory by vm.activeCardForHistory.collectAsStateWithLifecycle()
    val revisions by vm.revisions.collectAsStateWithLifecycle()

    val dailyNotes by vm.dailyNotes.collectAsStateWithLifecycle()
    val failedConsolidationRuns by vm.failedConsolidationRuns.collectAsStateWithLifecycle()
    val consolidationState by vm.consolidationState.collectAsStateWithLifecycle()

    val pendingProposals by vm.pendingProposals.collectAsStateWithLifecycle()
    val pendingFactAudits by vm.pendingFactAudits.collectAsStateWithLifecycle()
    val maintenanceTargets by vm.maintenanceTargets.collectAsStateWithLifecycle()
    val pendingMaintenanceTasks by vm.pendingMaintenanceTasks.collectAsStateWithLifecycle()
    val (experienceReminders, otherMaintenanceTasks) = remember(pendingMaintenanceTasks) {
        pendingMaintenanceTasks.partition { it.taskType == MemoryMetabolismInspector.TASK_EXPERIENCE_PROPOSAL_STALE }
    }
    val pendingRelations by vm.pendingRelations.collectAsStateWithLifecycle()
    val pendingRelationCards by vm.pendingRelationCards.collectAsStateWithLifecycle()
    val pendingProposalCards by vm.pendingProposalCards.collectAsStateWithLifecycle()
    val pendingFactAuditCards by vm.pendingFactAuditCards.collectAsStateWithLifecycle()
    val pendingEProposals by vm.pendingEProposals.collectAsStateWithLifecycle()
    val pendingEProposalCards by vm.pendingEProposalCards.collectAsStateWithLifecycle()
    val cardExperiences by vm.cardExperiences.collectAsStateWithLifecycle()
    val mapUiState by vm.mapUiState.collectAsStateWithLifecycle()

    val isAssistant = ownerType == MemoryConstants.OWNER_TYPE_ASSISTANT
    val hasProfilePending = isAssistant && (userProfile?.pendingContent != null || profileDraftSaveFailure != null)
    val pendingTotalCount = pendingProposals.size + pendingEProposals.size + pendingFactAudits.size +
        otherMaintenanceTasks.size + pendingRelations.size + (if (hasProfilePending) 1 else 0)

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val pagerState = rememberPagerState(initialPage = selectedTab, pageCount = { 4 })
    LaunchedEffect(pagerState.currentPage) {
        selectedTab = pagerState.currentPage
        if (pagerState.currentPage == 2) {
            vm.loadMemoryMapData()
        }
    }

    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var cardToEdit by remember { mutableStateOf<MemoryCardEntity?>(null) }
    var editingUserProfile by remember { mutableStateOf(false) }
    var cardRelations by remember { mutableStateOf<List<MemoryRelationEntity>>(emptyList()) }
    var cardRelationMap by remember { mutableStateOf<Map<String, MemoryCardEntity>>(emptyMap()) }
    var cardTimeline by remember { mutableStateOf<MemoryTimelineEntity?>(null) }
    var availableTimelines by remember { mutableStateOf<List<MemoryTimelineEntity>>(emptyList()) }

    LaunchedEffect(cardToEdit?.id) {
        val c = cardToEdit
        if (c != null) {
            val rels = vm.getCardRelations(c.id)
            cardRelations = rels
            val otherIds = rels.flatMap { listOf(it.sourceCardId, it.targetCardId) }.filter { it != c.id }.distinct()
            cardRelationMap = if (otherIds.isEmpty()) emptyMap() else vm.getCardsByIds(otherIds).associateBy { it.id }
            cardTimeline = vm.getCardTimeline(c.id)
            availableTimelines = vm.getActiveTimelines()
        } else {
            cardRelations = emptyList()
            cardRelationMap = emptyMap()
            cardTimeline = null
        }
    }

    var showCreateSheet by remember { mutableStateOf(false) }
    var timelineToFill by remember { mutableStateOf<MemoryMaintenanceTaskEntity?>(null) }
    var timelineToSave by remember { mutableStateOf<MemoryMaintenanceTaskEntity?>(null) }
    var splittingTimelineTaskIds by remember { mutableStateOf(emptySet<String>()) }
    var cardToDelete by remember { mutableStateOf<MemoryCardEntity?>(null) }
    var noteToDelete by remember { mutableStateOf<MemoryDailyNoteEntity?>(null) }
    var dateToConsolidate by remember { mutableStateOf<String?>(null) }
    var showConsolidateDatePicker by remember { mutableStateOf(false) }
    var previewImage by remember { mutableStateOf<MemoryImageRecallAttachment?>(null) }
    var residentOverviewExpanded by rememberSaveable { mutableStateOf(false) }
    var consolidationFailuresExpanded by rememberSaveable { mutableStateOf(false) }

    val showMaintenanceResult: (String?) -> Unit = { message ->
        message?.let { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
    }

    val latestMemoryDate = remember { LocalDate.parse(MemoryDateUtils.getTodayMemoryDate()) }
    val density = LocalDensity.current
    val collapseRangePx = with(density) { 64.dp.toPx() }
    val cardsListState = rememberLazyListState()
    val notesListState = rememberLazyListState()
    val pendingListState = rememberLazyListState()
    var mapActiveListState by remember { mutableStateOf<LazyListState?>(null) }

    val scrollProgressProvider: () -> Float = {
        val activeState = when {
            !isAssistant -> cardsListState
            selectedTab == 0 -> cardsListState
            selectedTab == 1 -> notesListState
            selectedTab == 2 -> mapActiveListState
            else -> pendingListState
        }
        if (activeState == null) {
            0f
        } else {
            val raw = if (activeState.firstVisibleItemIndex > 0) {
                collapseRangePx
            } else {
                activeState.firstVisibleItemScrollOffset.toFloat()
            }
            (raw / collapseRangePx).coerceIn(0f, 1f)
        }
    }

    val largeHeader: @Composable () -> Unit = {
        FrostedLargeHeader(
            title = if (isAssistant) "长期记忆" else "全局共享记忆",
            scrollProgressProvider = scrollProgressProvider,
        )
    }

    FrostedPageScaffold(
        topBarReservedHeight = 0.dp,
        bottomBarReservedHeight = if (isAssistant) 74.dp else 0.dp,
        backdrop = { FrostedCrystalBackdrop() },
        bottomBar = {
            if (isAssistant) {
                MemoryBottomTabBar(
                    selectedTab = selectedTab,
                    cardsCount = cards.size,
                    dailyNotesCount = dailyNotes.size,
                    pendingTotalCount = pendingTotalCount,
                    onSelect = { target ->
                        selectedTab = target
                        scope.launch { pagerState.animateScrollToPage(target) }
                    },
                )
            }
        },
        topBar = {
            FrostedCollapsibleTopBar(
                title = if (isAssistant) "长期记忆" else "全局共享记忆",
                scrollProgressProvider = scrollProgressProvider,
                onBack = { navController.popBackStack() },
                buttonSize = 36.dp,
            ) {
                if (!isAssistant || selectedTab == 0) {
                    FrostedCircleIconButton(
                        icon = HugeIcons.Search01,
                        contentDescription = "搜索记忆",
                        useLiveBlur = true,
                        size = 36.dp,
                        tone = if (searchExpanded || searchQuery.isNotBlank()) FrostedButtonTone.Accent else FrostedButtonTone.Neutral,
                        onClick = {
                            if (searchExpanded && searchQuery.isNotBlank()) {
                                vm.searchQuery.value = ""
                            }
                            val willExpand = !searchExpanded
                            searchExpanded = willExpand
                            if (willExpand) {
                                scope.launch { cardsListState.animateScrollToItem(0) }
                            }
                        },
                    )
                    FrostedCircleIconButton(
                        icon = HugeIcons.Add01,
                        contentDescription = "新建记忆",
                        useLiveBlur = true,
                        size = 36.dp,
                        tone = FrostedButtonTone.Accent,
                        onClick = { showCreateSheet = true },
                    )
                } else if (selectedTab == 1) {
                    if (consolidationState.isRunning) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .size(20.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        var menuExpanded by remember { mutableStateOf(false) }
                        Box {
                            FrostedCircleIconButton(
                                icon = HugeIcons.AiMagic,
                                contentDescription = "整理记忆",
                                useLiveBlur = true,
                                size = 36.dp,
                                onClick = { menuExpanded = true },
                            )
                            MemoryFrostedDropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                            ) {
                                MemoryFrostedMenuItem(
                                    text = "整理昨日日记",
                                    onClick = {
                                        menuExpanded = false
                                        vm.consolidateDate(MemoryDateUtils.getYesterdayMemoryDate(), force = true)
                                    },
                                )
                                MemoryFrostedMenuItem(
                                    text = "整理今日对话",
                                    onClick = {
                                        menuExpanded = false
                                        vm.consolidateDate(MemoryDateUtils.getTodayMemoryDate(), force = true)
                                    },
                                )
                                MemoryFrostedMenuItem(
                                    text = "补整理其他日期…",
                                    onClick = {
                                        menuExpanded = false
                                        showConsolidateDatePicker = true
                                    },
                                )
                            }
                        }
                    }
                }
            }
        },
        overlay = {
            // 新建 / 另存为记忆底部抽屉
            val activeTimelineDraft = rememberRetainedState(timelineToSave)
            val createVisible = showCreateSheet || timelineToSave != null
            val isSelfSelected = timelineToSave == null && selfOnly
            var savingTimeline by remember(timelineToSave?.id) { mutableStateOf(false) }
            EditMemorySheet(
                visible = createVisible,
                title = when {
                    timelineToSave != null -> "另存为记忆卡"
                    isSelfSelected -> "新建自我认知"
                    else -> "新建长期记忆"
                },
                initialContent = activeTimelineDraft?.takeIf { timelineToSave != null }
                    ?.let { maintenanceTargets[it.id].orEmpty().trim() }.orEmpty(),
                initialCategory = when {
                    timelineToSave != null -> MemoryConstants.CATEGORY_OTHER
                    isSelfSelected -> MemoryConstants.CATEGORY_SELF
                    else -> MemoryConstants.CATEGORY_PREFERENCE
                },
                initialFactKey = "",
                initialStatus = MemoryConstants.STATUS_ACTIVE,
                initialAlwaysInject = isSelfSelected,
                onDismiss = {
                    if (!savingTimeline) {
                        showCreateSheet = false
                        timelineToSave = null
                    }
                },
                onConfirm = { content, category, factKey, alwaysInject ->
                    val draft = timelineToSave
                    if (draft == null) {
                        vm.createCard(content, category, factKey.ifBlank { null }, alwaysInject = alwaysInject)
                        showCreateSheet = false
                    } else if (!savingTimeline) {
                        savingTimeline = true
                        vm.saveEmptyTimelineAsMemory(
                            draft, content, category, factKey.ifBlank { null }, alwaysInject,
                        ) { error ->
                            savingTimeline = false
                            if (error == null) timelineToSave = null
                            showMaintenanceResult(error)
                        }
                    }
                },
            )

            // 编辑已有记忆底部抽屉
            val retainedEditCard = rememberRetainedState(cardToEdit)
            EditMemorySheet(
                visible = cardToEdit != null,
                title = "编辑长期记忆",
                subtitle = retainedEditCard?.let { "v${it.revision} · ${memoryStatusLabel(it.status)}" },
                initialContent = retainedEditCard?.content.orEmpty(),
                initialCategory = retainedEditCard?.category ?: MemoryConstants.CATEGORY_OTHER,
                initialFactKey = retainedEditCard?.factKey.orEmpty(),
                initialStatus = retainedEditCard?.status ?: MemoryConstants.STATUS_ACTIVE,
                initialAlwaysInject = retainedEditCard?.alwaysInject == true,
                experience = retainedEditCard?.let { cardExperiences[it.id] },
                relations = cardRelations,
                relationCards = cardRelationMap,
                currentCardId = retainedEditCard?.id,
                cardTimeline = cardTimeline,
                availableTimelines = availableTimelines,
                onAssignTimeline = retainedEditCard?.let { c ->
                    { tlId ->
                        vm.assignCardToTimeline(tlId, c.id)
                        cardTimeline = availableTimelines.find { it.id == tlId }
                    }
                },
                onCreateTimeline = retainedEditCard?.let { c ->
                    { title ->
                        vm.createTimeline(title) { newTl ->
                            vm.assignCardToTimeline(newTl.id, c.id)
                            cardTimeline = newTl
                            availableTimelines = availableTimelines + newTl
                        }
                    }
                },
                onRemoveTimeline = retainedEditCard?.let { c ->
                    {
                        cardTimeline?.let { vm.removeCardFromTimeline(it.id, c.id) }
                        cardTimeline = null
                    }
                },
                onDismiss = { cardToEdit = null },
                onConfirm = { content, category, factKey, alwaysInject ->
                    cardToEdit?.let { c ->
                        vm.updateCard(
                            id = c.id,
                            expectedRevision = c.revision,
                            content = content,
                            category = category,
                            factKey = factKey.ifBlank { null },
                            alwaysInject = alwaysInject,
                        )
                        cardToEdit = null
                        if (selectedTab == 2) {
                            vm.loadMemoryMapData()
                        }
                    }
                },
            )

            // 修订历史抽屉
            val retainedHistoryCard = rememberRetainedState(activeCardForHistory)
            RevisionHistorySheet(
                visible = activeCardForHistory != null,
                card = retainedHistoryCard,
                revisions = revisions,
                onDismiss = { vm.dismissHistory() },
            )

            // 编辑用户画像抽屉
            EditUserProfileSheet(
                visible = editingUserProfile,
                initialDraft = userProfile?.content.orEmpty(),
                onDismiss = { editingUserProfile = false },
                onSave = { draft ->
                    vm.saveUserProfile(draft, userProfile?.revision ?: 0)
                    editingUserProfile = false
                },
            )

            // 关联图片大图预览
            val retainedImage = rememberRetainedState(previewImage)
            MemoryImagePreviewOverlay(
                visible = previewImage != null,
                image = retainedImage,
                onDismiss = { previewImage = null },
            )

            // 补整理日期选择弹窗（替换原生 DatePickerDialog）
            FrostedDatePickerDialog(
                visible = showConsolidateDatePicker,
                initialDate = latestMemoryDate.minusDays(2),
                maxDate = latestMemoryDate,
                onDismiss = { showConsolidateDatePicker = false },
                onConfirm = { picked ->
                    showConsolidateDatePicker = false
                    dateToConsolidate = picked.toString()
                },
            )

            // 补整理确认弹窗
            val retainedDate = rememberRetainedState(dateToConsolidate)
            MemoryConfirmOverlay(
                visible = dateToConsolidate != null,
                title = "补整理 ${retainedDate.orEmpty()}",
                message = "将重新分析该记忆日（当天 04:00 至次日 03:59）的对话，并可能更新长期记忆。继续吗？",
                confirmText = "开始整理",
                onDismiss = { dateToConsolidate = null },
                onConfirm = {
                    dateToConsolidate?.let { vm.consolidateDate(it, force = true) }
                    dateToConsolidate = null
                },
            )

            // 永久删除记忆确认弹窗
            MemoryConfirmOverlay(
                visible = cardToDelete != null,
                title = "永久删除记忆",
                message = "此操作将从本地数据库中彻底抹除该记忆卡片及其全部修订历史，不可撤销。确定要删除吗？",
                confirmText = "彻底删除",
                destructive = true,
                onDismiss = { cardToDelete = null },
                onConfirm = {
                    cardToDelete?.let { vm.deletePermanently(it.id) }
                    cardToDelete = null
                },
            )

            // 删除每日日记确认弹窗
            val retainedNote = rememberRetainedState(noteToDelete)
            MemoryConfirmOverlay(
                visible = noteToDelete != null,
                title = "删除每日日记",
                message = "确定要删除 ${retainedNote?.memoryDate.orEmpty()} 的记忆日记吗？\n（相关长期记忆卡片不会被删除，如需重新生成可随时点击整理）",
                confirmText = "删除",
                destructive = true,
                onDismiss = { noteToDelete = null },
                onConfirm = {
                    noteToDelete?.let { vm.deleteDailyNote(it.memoryDate) }
                    noteToDelete = null
                },
            )
        },
    ) { contentPadding ->
        val topContentPadding = contentPadding.calculateTopPadding() + 58.dp
        val bottomContentPadding = contentPadding.calculateBottomPadding() + 24.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
                .imePadding(),
        ) {
            if (isAssistant) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    beyondViewportPageCount = 1,
                ) { page ->
                    when (page) {
                        0 -> MemoryCardsTabContent(
                            listState = cardsListState,
                            topContentPadding = topContentPadding,
                            bottomContentPadding = bottomContentPadding,
                            headerContent = largeHeader,
                            cards = cards,
                            isAssistant = true,
                            searchExpanded = searchExpanded,
                            searchQuery = searchQuery,
                            onSearchQueryChange = { vm.searchQuery.value = it },
                            selectedStatus = selectedStatus,
                            selfOnly = selfOnly,
                            onSelectStatus = { status ->
                                vm.selectedStatus.value = status.takeUnless { it == selectedStatus }
                                if (status == null) vm.selfOnly.value = false
                            },
                            onToggleSelf = { vm.selfOnly.value = !selfOnly },
                            userProfile = userProfile,
                            profileDraftSaveFailure = profileDraftSaveFailure,
                            alwaysInjectSelfCards = alwaysInjectSelfCards,
                            residentOverviewExpanded = residentOverviewExpanded,
                            onToggleResidentOverview = { residentOverviewExpanded = !residentOverviewExpanded },
                            onEditUserProfile = { editingUserProfile = true },
                            onJumpToPending = {
                                selectedTab = 3
                                scope.launch { pagerState.animateScrollToPage(3) }
                            },
                            onShowAllSelfCards = { vm.selfOnly.value = true },
                            cardExperiences = cardExperiences,
                            imagesByMemory = imagesByMemory,
                            onImageClick = { previewImage = it },
                            onCreateCard = { showCreateSheet = true },
                            onEditCard = { cardToEdit = it },
                            onArchiveCard = { vm.archiveCard(it.id, it.revision) },
                            onRestoreCard = { vm.restoreCard(it.id, it.revision) },
                            onHistoryCard = { vm.showHistory(it) },
                            onDeleteCard = { cardToDelete = it },
                            onToggleAlwaysInject = { vm.setSelfAlwaysInject(it.id, !it.alwaysInject) },
                            onApproveReview = { vm.approveReviewCard(it.id) },
                        )
                        1 -> DailyNotesTabContent(
                            listState = notesListState,
                            topContentPadding = topContentPadding,
                            bottomContentPadding = bottomContentPadding,
                            headerContent = largeHeader,
                            dailyNotes = dailyNotes,
                            failedConsolidationRuns = failedConsolidationRuns,
                            consolidationMessage = consolidationState.message,
                            onClearConsolidationMessage = { vm.clearConsolidationMessage() },
                            failuresExpanded = consolidationFailuresExpanded,
                            onToggleFailuresExpanded = { consolidationFailuresExpanded = !consolidationFailuresExpanded },
                            onConsolidateYesterday = { vm.consolidateDate(MemoryDateUtils.getYesterdayMemoryDate(), force = true) },
                            onConsolidateToday = { vm.consolidateDate(MemoryDateUtils.getTodayMemoryDate(), force = true) },
                            onReConsolidate = { vm.consolidateDate(it.memoryDate, force = true) },
                            onDeleteNote = { noteToDelete = it },
                        )
                        2 -> MemoryMapSection(
                            mapUiState = mapUiState,
                            onSelectCenterCard = { vm.selectCenterCard(it) },
                            onCardClick = { cardToEdit = it },
                            topContentPadding = topContentPadding,
                            bottomContentPadding = bottomContentPadding,
                            headerContent = largeHeader,
                            onActiveListStateChange = { mapActiveListState = it },
                            modifier = Modifier.fillMaxSize(),
                        )
                        else -> PendingManagementSection(
                            listState = pendingListState,
                            topContentPadding = topContentPadding,
                            bottomContentPadding = bottomContentPadding,
                            headerContent = largeHeader,
                            userProfile = userProfile,
                            profileDraftSaveFailure = profileDraftSaveFailure,
                            onReviewUserProfile = { rev, approve -> vm.reviewUserProfile(rev, approve) },
                            onRetrySaveProfileDraft = { vm.retrySaveUserProfileDraft(it) },
                            onDismissProfileDraftFailure = { vm.dismissProfileDraftSaveFailure(it) },
                            pendingProposals = pendingProposals,
                            pendingProposalCards = pendingProposalCards,
                            pendingEProposals = pendingEProposals,
                            pendingEProposalCards = pendingEProposalCards,
                            pendingFactAudits = pendingFactAudits,
                            pendingFactAuditCards = pendingFactAuditCards,
                            pendingMaintenanceTasks = otherMaintenanceTasks,
                            experienceReminders = experienceReminders,
                            maintenanceTargets = maintenanceTargets,
                            pendingRelations = pendingRelations,
                            pendingRelationCards = pendingRelationCards,
                            onApproveProposal = { vm.approveProposal(it) },
                            onRejectProposal = { vm.rejectProposal(it) },
                            onAcceptEProposal = { vm.acceptEProposal(it) },
                            onRejectEProposal = { vm.rejectEProposal(it) },
                            onResolveFactAudit = { id, res -> vm.resolveFactAudit(id, res) },
                            onResolveTask = { id, st -> vm.resolveMaintenanceTask(id, st) },
                            onAddTimelineMemory = { timelineToFill = it },
                            onSaveTimelineAsMemory = { timelineToSave = it },
                            splittingTimelineTaskIds = splittingTimelineTaskIds,
                            onSplitTimeline = { task ->
                                if (task.id !in splittingTimelineTaskIds) {
                                    splittingTimelineTaskIds = splittingTimelineTaskIds + task.id
                                    vm.splitOversizedTimeline(task) { message ->
                                        splittingTimelineTaskIds = splittingTimelineTaskIds - task.id
                                        showMaintenanceResult(message)
                                    }
                                }
                            },
                            onArchiveOrphanExperiences = { vm.archiveOrphanExperiences(it, showMaintenanceResult) },
                            onApproveRelation = { vm.approveRelation(it) },
                            onRejectRelation = { vm.rejectRelation(it) },
                        )
                    }
                }
            } else {
                MemoryCardsTabContent(
                    listState = cardsListState,
                    topContentPadding = topContentPadding,
                    bottomContentPadding = bottomContentPadding,
                    headerContent = largeHeader,
                    cards = cards,
                    isAssistant = false,
                    searchExpanded = searchExpanded,
                    searchQuery = searchQuery,
                    onSearchQueryChange = { vm.searchQuery.value = it },
                    selectedStatus = selectedStatus,
                    selfOnly = false,
                    onSelectStatus = { status ->
                        vm.selectedStatus.value = status.takeUnless { it == selectedStatus }
                    },
                    onToggleSelf = {},
                    userProfile = null,
                    profileDraftSaveFailure = null,
                    alwaysInjectSelfCards = emptyList(),
                    residentOverviewExpanded = false,
                    onToggleResidentOverview = {},
                    onEditUserProfile = {},
                    onJumpToPending = {},
                    onShowAllSelfCards = {},
                    cardExperiences = cardExperiences,
                    imagesByMemory = imagesByMemory,
                    onImageClick = { previewImage = it },
                    onCreateCard = { showCreateSheet = true },
                    onEditCard = { cardToEdit = it },
                    onArchiveCard = { vm.archiveCard(it.id, it.revision) },
                    onRestoreCard = { vm.restoreCard(it.id, it.revision) },
                    onHistoryCard = { vm.showHistory(it) },
                    onDeleteCard = { cardToDelete = it },
                    onToggleAlwaysInject = {},
                    onApproveReview = { vm.approveReviewCard(it.id) },
                )
            }
        }
    }

    timelineToFill?.let { task ->
        val activeCards by remember(vm) { vm.observeActiveMemoryCards() }
            .collectAsStateWithLifecycle(initialValue = null)
        MemoryCardPicker(
            cards = activeCards,
            selectedCardId = null,
            title = "选择要添加到时间线的记忆",
            onDismiss = { timelineToFill = null },
            onSelect = { cardId ->
                vm.addExistingMemoryToEmptyTimeline(task, cardId, showMaintenanceResult)
                timelineToFill = null
            },
        )
    }
}

@Composable
private fun MemoryBottomTabBar(
    selectedTab: Int,
    cardsCount: Int,
    dailyNotesCount: Int,
    pendingTotalCount: Int,
    onSelect: (Int) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        MemoryCrystalCapsuleBar(
            items = listOf(
                MemoryCapsuleTabItem(
                    icon = HugeIcons.Note01,
                    label = "卡片",
                    count = cardsCount.takeIf { it > 0 },
                    selected = selectedTab == 0,
                    onClick = { if (selectedTab != 0) onSelect(0) },
                ),
                MemoryCapsuleTabItem(
                    icon = HugeIcons.BookOpen01,
                    label = "日记",
                    count = dailyNotesCount.takeIf { it > 0 },
                    selected = selectedTab == 1,
                    onClick = { if (selectedTab != 1) onSelect(1) },
                ),
                MemoryCapsuleTabItem(
                    icon = HugeIcons.GitFork,
                    label = "地图",
                    count = null,
                    selected = selectedTab == 2,
                    onClick = { if (selectedTab != 2) onSelect(2) },
                ),
                MemoryCapsuleTabItem(
                    icon = HugeIcons.Sparkles,
                    label = "待处理",
                    count = pendingTotalCount.takeIf { it > 0 },
                    selected = selectedTab == 3,
                    onClick = { if (selectedTab != 3) onSelect(3) },
                ),
            ),
            useLiveBlur = true,
            itemHeight = 40.dp,
        )
    }
}

@Composable
private fun MemoryGlassCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val isDark = LocalDarkMode.current
    FrostedGlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        useLiveBlur = false,
        shadowElevation = if (isDark) 6.dp else 0.dp,
        surfaceAlpha = if (isDark) 0.44f else FROSTED_LIGHT_CARD_ALPHA,
        contentPadding = contentPadding,
        content = content,
    )
}

@Composable
private fun MemoryCardsTabContent(
    listState: LazyListState,
    topContentPadding: Dp,
    bottomContentPadding: Dp,
    headerContent: @Composable () -> Unit,
    cards: List<MemoryCardEntity>,
    isAssistant: Boolean,
    searchExpanded: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedStatus: String?,
    selfOnly: Boolean,
    onSelectStatus: (String?) -> Unit,
    onToggleSelf: () -> Unit,
    userProfile: MemoryUserProfileEntity?,
    profileDraftSaveFailure: MemoryMaintenanceTaskEntity?,
    alwaysInjectSelfCards: List<MemoryCardEntity>,
    residentOverviewExpanded: Boolean,
    onToggleResidentOverview: () -> Unit,
    onEditUserProfile: () -> Unit,
    onJumpToPending: () -> Unit,
    onShowAllSelfCards: () -> Unit,
    cardExperiences: Map<String, MemoryExperienceCoordinateEntity>,
    imagesByMemory: Map<String, List<MemoryImageRecallAttachment>>,
    onImageClick: (MemoryImageRecallAttachment) -> Unit,
    onCreateCard: () -> Unit,
    onEditCard: (MemoryCardEntity) -> Unit,
    onArchiveCard: (MemoryCardEntity) -> Unit,
    onRestoreCard: (MemoryCardEntity) -> Unit,
    onHistoryCard: (MemoryCardEntity) -> Unit,
    onDeleteCard: (MemoryCardEntity) -> Unit,
    onToggleAlwaysInject: (MemoryCardEntity) -> Unit,
    onApproveReview: (MemoryCardEntity) -> Unit,
) {
    val showResidentOverview = isAssistant && selectedStatus == null && !selfOnly && searchQuery.isBlank()

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = topContentPadding, bottom = bottomContentPadding),
    ) {
        item(key = "memory-large-header") {
            headerContent()
        }

        item(key = "memory-search-bar") {
            AnimatedVisibility(
                visible = searchExpanded || searchQuery.isNotBlank(),
                enter = fadeIn(tween(180)) + expandVertically(
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 400f),
                    expandFrom = Alignment.Top,
                ),
                exit = fadeOut(tween(140)) + shrinkVertically(
                    animationSpec = tween(160),
                    shrinkTowards = Alignment.Top,
                ),
            ) {
                FrostedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = "搜索记忆卡片内容或事实键…",
                    singleLine = true,
                    showClearButton = true,
                    modifier = Modifier.padding(top = 2.dp, bottom = 2.dp),
                )
            }
        }

        item(key = "memory-status-filters") {
            StatusFilterRow(
                selectedStatus = selectedStatus,
                selfOnly = selfOnly,
                onSelectStatus = onSelectStatus,
                onToggleSelf = onToggleSelf,
                showSelfOption = isAssistant,
            )
        }

        if (showResidentOverview) {
            item(key = "resident-memory-overview") {
                ResidentMemoryOverviewCard(
                    userProfile = userProfile,
                    profileDraftSaveFailure = profileDraftSaveFailure,
                    alwaysInjectSelfCards = alwaysInjectSelfCards,
                    expanded = residentOverviewExpanded,
                    onToggleExpanded = onToggleResidentOverview,
                    onEditUserProfile = onEditUserProfile,
                    onJumpToPending = onJumpToPending,
                    onShowAllSelfCards = onShowAllSelfCards,
                    onEditCard = onEditCard,
                )
            }
        }

        if (cards.isEmpty()) {
            item(key = "memory-empty-state") {
                MemoryGlassCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 22.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = when {
                                searchQuery.isNotBlank() -> "没有找到匹配的记忆卡片"
                                selfOnly && selectedStatus != null -> "暂无符合筛选条件的自我认知卡片"
                                selfOnly -> "暂无自我认知卡片"
                                selectedStatus != null -> "暂无对应状态的记忆卡片"
                                else -> "还没有沉淀长期记忆"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (searchQuery.isBlank() && selectedStatus == null) {
                            FrostedGlassPill(
                                emphasized = true,
                                onClick = onCreateCard,
                            ) {
                                Icon(HugeIcons.Add01, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(
                                    text = if (selfOnly) "新建自我认知" else "新建记忆卡片",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }
                }
            }
        } else {
            items(cards, key = { it.id }) { card ->
                MemoryCardItem(
                    card = card,
                    experience = cardExperiences[card.id],
                    linkedImages = imagesByMemory[card.id].orEmpty(),
                    onImageClick = onImageClick,
                    onEdit = { onEditCard(card) },
                    onArchive = { onArchiveCard(card) },
                    onRestore = { onRestoreCard(card) },
                    onHistory = { onHistoryCard(card) },
                    onDeletePermanently = { onDeleteCard(card) },
                    onToggleAlwaysInject = if (card.category == MemoryConstants.CATEGORY_SELF && card.status == MemoryConstants.STATUS_ACTIVE) {
                        { onToggleAlwaysInject(card) }
                    } else null,
                    onApprove = if (card.status == MemoryConstants.STATUS_REVIEW) {
                        { onApproveReview(card) }
                    } else null,
                )
            }
        }
    }
}

@Composable
private fun ResidentMemoryOverviewCard(
    userProfile: MemoryUserProfileEntity?,
    profileDraftSaveFailure: MemoryMaintenanceTaskEntity?,
    alwaysInjectSelfCards: List<MemoryCardEntity>,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onEditUserProfile: () -> Unit,
    onJumpToPending: () -> Unit,
    onShowAllSelfCards: () -> Unit,
    onEditCard: (MemoryCardEntity) -> Unit,
) {
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens
    val hasPendingNotice = profileDraftSaveFailure != null || userProfile?.pendingContent != null

    MemoryGlassCard(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpanded),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "常驻记忆",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "画像 · ${alwaysInjectSelfCards.size} 条自我认知",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (hasPendingNotice) {
                        Text(
                            text = if (profileDraftSaveFailure != null) "画像草稿保存失败，点击前往处理" else "有画像修订待审核，点击前往处理",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (profileDraftSaveFailure != null) MaterialTheme.colorScheme.error else tokens.accentHighlight,
                            modifier = Modifier.clickable(onClick = onJumpToPending),
                        )
                    }
                }
                Text(
                    text = if (expanded) "收起" else "展开",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = tokens.accentHighlight,
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // 用户画像
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = memoryInnerGlass(isDark),
                        border = BorderStroke(0.6.dp, memoryGlassBorder(isDark)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "用户画像",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                TextButton(
                                    onClick = onEditUserProfile,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                ) {
                                    Icon(HugeIcons.PencilEdit01, contentDescription = null, modifier = Modifier.size(13.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("编辑", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Text(
                                text = userProfile?.content?.ifBlank { "暂无用户画像，夜间整理会逐步形成" }
                                    ?: "暂无用户画像，夜间整理会逐步形成",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (userProfile?.content.isNullOrBlank()) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                lineHeight = 19.sp,
                            )
                        }
                    }

                    // 助手的稳定自我认知
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = memoryInnerGlass(isDark),
                        border = BorderStroke(0.6.dp, memoryGlassBorder(isDark)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "稳定自我认知（${alwaysInjectSelfCards.size}）",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                TextButton(
                                    onClick = onShowAllSelfCards,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                ) {
                                    Text("查看全部", style = MaterialTheme.typography.labelSmall)
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Icon(HugeIcons.ArrowRight01, contentDescription = null, modifier = Modifier.size(12.dp))
                                }
                            }
                            if (alwaysInjectSelfCards.isEmpty()) {
                                Text(
                                    text = "暂无常驻的稳定自我认知",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                alwaysInjectSelfCards.forEach { card ->
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onEditCard(card) },
                                        shape = RoundedCornerShape(10.dp),
                                        color = memoryInnerGlass(isDark, lightAlpha = 0.56f, darkAlpha = 0.08f),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = card.content.trim(),
                                                modifier = Modifier.weight(1f),
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Icon(
                                                HugeIcons.PencilEdit01,
                                                contentDescription = "编辑",
                                                modifier = Modifier.size(14.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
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
    }
}

@Composable
private fun StatusFilterRow(
    selectedStatus: String?,
    selfOnly: Boolean,
    onSelectStatus: (String?) -> Unit,
    onToggleSelf: () -> Unit,
    showSelfOption: Boolean = true,
) {
    val filterItems = buildList {
        add(
            MemoryCapsuleTabItem(
                icon = HugeIcons.Files02,
                label = "全部",
                selected = selectedStatus == null && !selfOnly,
                onClick = { onSelectStatus(null) },
            ),
        )
        if (showSelfOption) {
            add(
                MemoryCapsuleTabItem(
                    icon = HugeIcons.Brain02,
                    label = "自我",
                    selected = selfOnly,
                    onClick = onToggleSelf,
                ),
            )
        }
        add(
            MemoryCapsuleTabItem(
                icon = HugeIcons.Clock02,
                label = "待确认",
                selected = selectedStatus == MemoryConstants.STATUS_REVIEW,
                onClick = { onSelectStatus(MemoryConstants.STATUS_REVIEW) },
            ),
        )
        add(
            MemoryCapsuleTabItem(
                icon = HugeIcons.CheckmarkCircle02,
                label = "活跃",
                selected = selectedStatus == MemoryConstants.STATUS_ACTIVE,
                onClick = { onSelectStatus(MemoryConstants.STATUS_ACTIVE) },
            ),
        )
        add(
            MemoryCapsuleTabItem(
                icon = HugeIcons.Refresh03,
                label = "已替代",
                selected = selectedStatus == MemoryConstants.STATUS_SUPERSEDED,
                onClick = { onSelectStatus(MemoryConstants.STATUS_SUPERSEDED) },
            ),
        )
        add(
            MemoryCapsuleTabItem(
                icon = HugeIcons.Package01,
                label = "已归档",
                selected = selectedStatus == MemoryConstants.STATUS_ARCHIVED,
                onClick = { onSelectStatus(MemoryConstants.STATUS_ARCHIVED) },
            ),
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.Center,
    ) {
        MemoryCrystalCapsuleBar(
            items = filterItems,
            useLiveBlur = false,
            itemHeight = 34.dp,
            compact = true,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MemoryCardItem(
    card: MemoryCardEntity,
    experience: MemoryExperienceCoordinateEntity? = null,
    linkedImages: List<MemoryImageRecallAttachment> = emptyList(),
    onImageClick: (MemoryImageRecallAttachment) -> Unit = {},
    onEdit: () -> Unit,
    onArchive: () -> Unit,
    onRestore: () -> Unit,
    onHistory: () -> Unit,
    onDeletePermanently: () -> Unit,
    onToggleAlwaysInject: (() -> Unit)? = null,
    onApprove: (() -> Unit)? = null,
) {
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens
    val formattedTime = remember(card.updatedAt) { formatCompactMemoryDate(card.updatedAt) }
    val actions = buildList {
        add("编辑" to onEdit)
        if (card.status == MemoryConstants.STATUS_REVIEW && onApprove != null) {
            add("通过审核" to onApprove)
        }
        if (
            card.category == MemoryConstants.CATEGORY_SELF &&
            card.status == MemoryConstants.STATUS_ACTIVE &&
            onToggleAlwaysInject != null
        ) {
            add((if (card.alwaysInject) "取消常驻" else "设为常驻") to onToggleAlwaysInject)
        }
        add("修订历史" to onHistory)
        if (card.status == MemoryConstants.STATUS_ARCHIVED) {
            add("恢复" to onRestore)
        } else {
            add("归档" to onArchive)
        }
        add("删除" to onDeletePermanently)
    }

    MemoryGlassCard(contentPadding = PaddingValues(0.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = "编辑记忆", onClick = onEdit)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 顶部极简元信息行：分类 + 非默认状态 + 简短时间 + 紧凑菜单
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    CategoryBadge(card.category)
                    if (card.status != MemoryConstants.STATUS_ACTIVE) {
                        val isReview = card.status == MemoryConstants.STATUS_REVIEW
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isReview) {
                                tokens.accentHighlight.copy(alpha = if (isDark) 0.24f else 0.14f)
                            } else {
                                memoryInnerGlass(isDark, lightAlpha = 0.56f, darkAlpha = 0.09f)
                            },
                            border = BorderStroke(0.6.dp, memoryGlassBorder(isDark)),
                        ) {
                            Text(
                                text = memoryStatusLabel(card.status),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isReview) tokens.accentHighlight else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (card.alwaysInject) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = if (isDark) 0.65f else 0.85f),
                        ) {
                            Text(
                                text = "常驻",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = formattedTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    MemoryItemMenu(description = "记忆卡片操作", actions = actions)
                }
            }

            // 记忆正文
            Text(
                text = card.content,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                lineHeight = 23.sp,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
            )

            // 关联图片（支持点击放大预览）
            if (linkedImages.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    linkedImages.forEach { image ->
                        Column(
                            modifier = Modifier
                                .width(76.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onImageClick(image) },
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            AsyncImage(
                                model = image.fileUri,
                                contentDescription = image.description,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                                contentScale = ContentScale.Crop,
                            )
                            Text(
                                text = "${if (image.sourceKind == "JOURNAL") "手账" else "聊天"} · ${image.sourceDate.takeLast(5)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // E 轴经验原文（直接展示原文，不编撰、不铺开工程浮点坐标）
            experience?.let { exp ->
                val hasMeaning = exp.meaning.isNotBlank()
                val hasTendency = exp.responseTendency.isNotBlank()
                if (hasMeaning || hasTendency) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = memoryInnerGlass(isDark, lightAlpha = 0.44f, darkAlpha = 0.06f),
                        border = BorderStroke(0.6.dp, memoryGlassBorder(isDark)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .fillMaxHeight()
                                    .background(tokens.accentHighlight.copy(alpha = 0.72f)),
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                if (hasMeaning) {
                                    Text(
                                        text = exp.meaning,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        lineHeight = 19.sp,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (hasTendency) {
                                    Text(
                                        text = exp.responseTendency,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tokens.accentHighlight,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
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

@Composable
private fun DailyNotesTabContent(
    listState: LazyListState,
    topContentPadding: Dp,
    bottomContentPadding: Dp,
    headerContent: @Composable () -> Unit,
    dailyNotes: List<MemoryDailyNoteEntity>,
    failedConsolidationRuns: List<MemoryConsolidationRunEntity>,
    consolidationMessage: String?,
    onClearConsolidationMessage: () -> Unit,
    failuresExpanded: Boolean,
    onToggleFailuresExpanded: () -> Unit,
    onConsolidateYesterday: () -> Unit,
    onConsolidateToday: () -> Unit,
    onReConsolidate: (MemoryDailyNoteEntity) -> Unit,
    onDeleteNote: (MemoryDailyNoteEntity) -> Unit,
) {
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens

    val consolidationBanner: @Composable (String) -> Unit = { msg ->
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            shape = RoundedCornerShape(14.dp),
            color = memoryInnerGlass(isDark, lightAlpha = 0.60f, darkAlpha = 0.09f),
            border = BorderStroke(0.6.dp, memoryGlassBorder(isDark)),
        ) {
            Row(
                modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                FrostedCircleIconButton(
                    icon = HugeIcons.Cancel01,
                    contentDescription = "关闭整理提示",
                    useLiveBlur = false,
                    size = 28.dp,
                    iconSize = 13.dp,
                    onClick = onClearConsolidationMessage,
                )
            }
        }
    }

    val notesByMonth = remember(dailyNotes) { dailyNotes.groupBy { it.memoryDate.take(7) } }
    if (dailyNotes.isEmpty() && failedConsolidationRuns.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = topContentPadding, bottom = bottomContentPadding),
        ) {
            headerContent()
            consolidationMessage?.let { consolidationBanner(it) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                MemoryGlassCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 22.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "暂无每日日记。系统每日凌晨 04:00 自动整理，也可以现在手动生成。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            FrostedGlassPill(
                                emphasized = true,
                                onClick = onConsolidateYesterday,
                            ) {
                                Text("整理昨日", style = MaterialTheme.typography.labelLarge)
                            }
                            FrostedGlassPill(
                                onClick = onConsolidateToday,
                            ) {
                                Text("整理今日", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }
    } else {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = topContentPadding, bottom = bottomContentPadding),
        ) {
            item(key = "notes-large-header") {
                headerContent()
            }
            consolidationMessage?.let { msg ->
                item(key = "consolidation-banner") {
                    consolidationBanner(msg)
                }
            }
                if (failedConsolidationRuns.isNotEmpty()) {
                    item(key = "consolidation-failures") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "整理失败 · ${failedConsolidationRuns.size} 条",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onToggleFailuresExpanded) {
                                Text(if (failuresExpanded) "收起" else "查看")
                            }
                        }
                    }
                    if (failuresExpanded) {
                        items(failedConsolidationRuns, key = { "failed-${it.id}" }) { run ->
                            ConsolidationFailureItem(run)
                        }
                    }
                }
                notesByMonth.forEach { (month, notes) ->
                    item(key = "journal-month-$month") {
                        val monthLabel = if (month.length == 7 && month[4] == '-') {
                            "${month.take(4)} 年 ${month.takeLast(2).trimStart('0')} 月"
                        } else month
                        ProvideTextStyle(MaterialTheme.typography.titleSmallEmphasized) {
                            Text(
                                text = monthLabel,
                                color = tokens.accentHighlight,
                                modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 2.dp),
                            )
                        }
                    }
                    items(notes, key = { it.id }) { note ->
                        MemoryDailyNoteItem(
                            note = note,
                            onDelete = { onDeleteNote(note) },
                            onReConsolidate = { onReConsolidate(note) },
                        )
                    }
                }
            }
        }
    }

@Composable
private fun MemoryItemMenu(
    description: String,
    actions: List<Pair<String, () -> Unit>>,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(999.dp))
                .clickable(onClickLabel = description, onClick = { expanded = true }),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = HugeIcons.MoreVertical,
                contentDescription = description,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        MemoryFrostedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            actions.forEach { (text, action) ->
                MemoryFrostedMenuItem(
                    text = text,
                    destructive = text == "删除" || text == "删除日记",
                    onClick = {
                        expanded = false
                        action()
                    },
                )
            }
        }
    }
}

private fun memoryStatusLabel(status: String): String = when (status) {
    MemoryConstants.STATUS_ACTIVE -> "活跃"
    MemoryConstants.STATUS_REVIEW -> "待确认"
    MemoryConstants.STATUS_SUPERSEDED -> "已替代"
    MemoryConstants.STATUS_ARCHIVED -> "已归档"
    else -> status
}

private fun formatCompactMemoryDate(timestampMs: Long): String {
    val nowCal = Calendar.getInstance()
    val targetCal = Calendar.getInstance().apply { timeInMillis = timestampMs }
    val pattern = if (nowCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR)) "MM-dd" else "yyyy-MM-dd"
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(timestampMs))
}

internal fun memoryCategoryLabel(category: String): String = when (category) {
    MemoryConstants.CATEGORY_PREFERENCE -> "偏好"
    MemoryConstants.CATEGORY_PROFILE -> "人设"
    MemoryConstants.CATEGORY_SELF -> "自我"
    MemoryConstants.CATEGORY_RELATIONSHIP -> "关系"
    MemoryConstants.CATEGORY_PLAN -> "规划"
    MemoryConstants.CATEGORY_EXPERIENCE -> "经历"
    MemoryConstants.CATEGORY_BOUNDARY -> "界限"
    else -> "其他"
}

@Composable
private fun CategoryBadge(category: String) {
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens
    val (bg, fg) = when (category) {
        MemoryConstants.CATEGORY_PREFERENCE, MemoryConstants.CATEGORY_EXPERIENCE ->
            tokens.accentHighlight.copy(alpha = if (isDark) 0.24f else 0.14f) to tokens.accentHighlight
        MemoryConstants.CATEGORY_PROFILE ->
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (isDark) 0.55f else 0.78f) to MaterialTheme.colorScheme.onSecondaryContainer
        MemoryConstants.CATEGORY_SELF, MemoryConstants.CATEGORY_RELATIONSHIP ->
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = if (isDark) 0.55f else 0.80f) to MaterialTheme.colorScheme.onTertiaryContainer
        MemoryConstants.CATEGORY_BOUNDARY ->
            MaterialTheme.colorScheme.errorContainer.copy(alpha = if (isDark) 0.50f else 0.70f) to MaterialTheme.colorScheme.onErrorContainer
        else ->
            memoryInnerGlass(isDark, lightAlpha = 0.56f, darkAlpha = 0.10f) to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        Text(
            text = memoryCategoryLabel(category),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = fg,
        )
    }
}

@Composable
private fun MemoryDailyNoteItem(
    note: MemoryDailyNoteEntity,
    onDelete: () -> Unit,
    onReConsolidate: () -> Unit,
) {
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens
    val dateLabel = remember(note.memoryDate) {
        runCatching {
            LocalDate.parse(note.memoryDate)
                .format(DateTimeFormatter.ofPattern("d 日 · EEEE", Locale.SIMPLIFIED_CHINESE))
        }.getOrDefault(note.memoryDate)
    }

    MemoryGlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = dateLabel,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.accentHighlight,
                )
                MemoryItemMenu(
                    description = "日记操作",
                    actions = listOf("重新整理" to onReConsolidate, "删除日记" to onDelete),
                )
            }

            if (!note.emotionalThread.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = tokens.accentHighlight.copy(alpha = if (isDark) 0.22f else 0.13f),
                ) {
                    Text(
                        text = note.emotionalThread.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = tokens.accentHighlight,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            Text(
                text = note.summary,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                lineHeight = 23.sp,
            )

            val unfinishedTopics = parseUnfinishedTopics(note.unfinishedTopics)
            if (unfinishedTopics.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = memoryInnerGlass(isDark),
                    border = BorderStroke(0.6.dp, memoryGlassBorder(isDark)),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "待跟进话题",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.accentHighlight,
                        )
                        unfinishedTopics.forEach { topic ->
                            Text(
                                text = "• $topic",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 19.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConsolidationFailureItem(run: MemoryConsolidationRunEntity) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.28f),
        border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.28f)),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "${run.memoryDate} · ${run.failureStage ?: run.errorCode ?: "整理"}${run.failureBatch?.let { " · 第${it}批" }.orEmpty()}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.error,
            )
            Text(run.errorMessage ?: run.errorCode ?: "整理失败，暂无详细原因", style = MaterialTheme.typography.bodySmall)
            if (run.errorCode == "STEP_RETRY_EXHAUSTED") {
                Text("该步骤已重试一次，系统已停止自动重试。", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

internal fun parseUnfinishedTopics(rawTopics: String): List<String> {
    val trimmed = rawTopics.trim()
    if (trimmed.isEmpty() || trimmed == "[]" || trimmed.equals("null", ignoreCase = true)) return emptyList()
    return runCatching { Json.decodeFromString<List<String>>(trimmed) }
        .map { list -> list.map { it.trim() }.filter { it.isNotEmpty() } }
        .getOrElse {
            if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
                val inner = trimmed.substring(1, trimmed.length - 1).trim()
                if (inner.isEmpty()) return emptyList()
                val items = inner.split(",").map { it.trim().trim('"', '\'', ' ') }.filter { it.isNotEmpty() }
                if (items.isNotEmpty()) items else listOf(trimmed)
            } else {
                listOf(trimmed)
            }
        }
}

private enum class PendingFilter(val label: String) {
    ALL("全部"),
    PROFILE("画像"),
    PROPOSALS("记忆变更"),
    EXPERIENCES("经验"),
    RELATIONS("关联"),
    AUDITS("冲突"),
    MAINTENANCE("建议"),
}

private enum class PendingExcerptTone {
    Neutral,
    Old,
    New,
}

@Composable
private fun PendingManagementSection(
    listState: LazyListState,
    topContentPadding: Dp,
    bottomContentPadding: Dp,
    headerContent: @Composable () -> Unit,
    userProfile: MemoryUserProfileEntity?,
    profileDraftSaveFailure: MemoryMaintenanceTaskEntity?,
    onReviewUserProfile: (Int, Boolean) -> Unit,
    onRetrySaveProfileDraft: (MemoryMaintenanceTaskEntity) -> Unit,
    onDismissProfileDraftFailure: (String) -> Unit,
    pendingProposals: List<MemoryProposalEntity>,
    pendingProposalCards: Map<String, MemoryCardEntity> = emptyMap(),
    pendingEProposals: List<MemoryEProposalEntity> = emptyList(),
    pendingEProposalCards: Map<String, MemoryCardEntity?> = emptyMap(),
    pendingFactAudits: List<MemoryFactAuditEntity>,
    pendingFactAuditCards: Map<String, MemoryCardEntity> = emptyMap(),
    pendingMaintenanceTasks: List<MemoryMaintenanceTaskEntity>,
    experienceReminders: List<MemoryMaintenanceTaskEntity>,
    maintenanceTargets: Map<String, String>,
    pendingRelations: List<MemoryRelationEntity> = emptyList(),
    pendingRelationCards: Map<String, MemoryCardEntity> = emptyMap(),
    onApproveProposal: (String) -> Unit,
    onRejectProposal: (String) -> Unit,
    onAcceptEProposal: (Long) -> Unit = {},
    onRejectEProposal: (Long) -> Unit = {},
    onResolveFactAudit: (String, String) -> Unit,
    onResolveTask: (String, String) -> Unit,
    onAddTimelineMemory: (MemoryMaintenanceTaskEntity) -> Unit,
    onSaveTimelineAsMemory: (MemoryMaintenanceTaskEntity) -> Unit,
    splittingTimelineTaskIds: Set<String>,
    onSplitTimeline: (MemoryMaintenanceTaskEntity) -> Unit,
    onArchiveOrphanExperiences: (MemoryMaintenanceTaskEntity) -> Unit,
    onApproveRelation: (String) -> Unit = {},
    onRejectRelation: (String) -> Unit = {},
) {
    val hasProfilePending = userProfile?.pendingContent != null || profileDraftSaveFailure != null
    val totalPending = (if (hasProfilePending) 1 else 0) +
        pendingProposals.size + pendingEProposals.size + pendingFactAudits.size +
        pendingMaintenanceTasks.size + pendingRelations.size

    if (totalPending == 0) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = topContentPadding, bottom = bottomContentPadding),
        ) {
            headerContent()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                MemoryGlassCard {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp, horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "暂无待处理事项，一切都很整洁",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        return
    }

    val activeCategories = buildList {
        if (hasProfilePending) add(PendingFilter.PROFILE)
        if (pendingProposals.isNotEmpty()) add(PendingFilter.PROPOSALS)
        if (pendingEProposals.isNotEmpty()) add(PendingFilter.EXPERIENCES)
        if (pendingRelations.isNotEmpty()) add(PendingFilter.RELATIONS)
        if (pendingFactAudits.isNotEmpty()) add(PendingFilter.AUDITS)
        if (pendingMaintenanceTasks.isNotEmpty()) add(PendingFilter.MAINTENANCE)
    }

    var selectedFilter by rememberSaveable { mutableStateOf(PendingFilter.ALL) }
    LaunchedEffect(activeCategories) {
        if (selectedFilter != PendingFilter.ALL && selectedFilter !in activeCategories) {
            selectedFilter = PendingFilter.ALL
        }
    }

    val remindersByProposal = remember(experienceReminders) {
        experienceReminders.associateBy { it.targetId }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = topContentPadding, bottom = bottomContentPadding),
    ) {
        item(key = "pending-large-header") {
            headerContent()
        }
        if (activeCategories.size > 1) {
            item(key = "pending-filter-chips") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                ) {
                    item(key = "pf-all") {
                        FrostedSelectChip(
                            label = "全部 $totalPending",
                            selected = selectedFilter == PendingFilter.ALL,
                            onClick = { selectedFilter = PendingFilter.ALL },
                        )
                    }
                    items(activeCategories, key = { it.name }) { filter ->
                        val count = when (filter) {
                            PendingFilter.PROFILE -> 1
                            PendingFilter.PROPOSALS -> pendingProposals.size
                            PendingFilter.EXPERIENCES -> pendingEProposals.size
                            PendingFilter.RELATIONS -> pendingRelations.size
                            PendingFilter.AUDITS -> pendingFactAudits.size
                            PendingFilter.MAINTENANCE -> pendingMaintenanceTasks.size
                            PendingFilter.ALL -> totalPending
                        }
                        FrostedSelectChip(
                            label = "${filter.label} $count",
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                        )
                    }
                }
            }
        }

        if (hasProfilePending && (selectedFilter == PendingFilter.ALL || selectedFilter == PendingFilter.PROFILE)) {
            item(key = "profile-heading") {
                PendingSectionHeading("用户画像", 1)
            }
            profileDraftSaveFailure?.let { failureTask ->
                item(key = "profile-draft-failure-${failureTask.id}") {
                    ProfileDraftFailureReviewItem(
                        failureTask = failureTask,
                        onRetry = { onRetrySaveProfileDraft(failureTask) },
                        onDismiss = { onDismissProfileDraftFailure(failureTask.id) },
                    )
                }
            }
            userProfile?.pendingContent?.let { pendingContent ->
                item(key = "profile-pending-revision") {
                    ProfileRevisionReviewItem(
                        userProfile = userProfile,
                        pendingContent = pendingContent,
                        onApprove = { onReviewUserProfile(userProfile.revision, true) },
                        onReject = { onReviewUserProfile(userProfile.revision, false) },
                    )
                }
            }
        }

        if (pendingProposals.isNotEmpty() && (selectedFilter == PendingFilter.ALL || selectedFilter == PendingFilter.PROPOSALS)) {
            item(key = "proposal-heading") {
                PendingSectionHeading("记忆变更", pendingProposals.size)
            }
            items(pendingProposals, key = { "proposal-${it.id}" }) { proposal ->
                ProposalReviewItem(
                    proposal = proposal,
                    targetCard = proposal.targetId?.let { pendingProposalCards[it] },
                    onApprove = { onApproveProposal(proposal.id) },
                    onReject = { onRejectProposal(proposal.id) },
                )
            }
        }

        if (pendingEProposals.isNotEmpty() && (selectedFilter == PendingFilter.ALL || selectedFilter == PendingFilter.EXPERIENCES)) {
            item(key = "experience-heading") {
                PendingSectionHeading("经验提议", pendingEProposals.size)
            }
            items(pendingEProposals, key = { "experience-${it.id}" }) { eProposal ->
                EProposalReviewItem(
                    proposal = eProposal,
                    resolvedTargetCard = pendingEProposalCards[eProposal.memoryCardId],
                    hasStaleReminder = eProposal.id.toString() in remindersByProposal,
                    onAccept = { onAcceptEProposal(eProposal.id) },
                    onReject = { onRejectEProposal(eProposal.id) },
                )
            }
        }

        if (pendingRelations.isNotEmpty() && (selectedFilter == PendingFilter.ALL || selectedFilter == PendingFilter.RELATIONS)) {
            item(key = "relation-heading") {
                PendingSectionHeading("卡片关联", pendingRelations.size)
            }
            items(pendingRelations, key = { "relation-${it.id}" }) { relation ->
                RelationReviewItem(
                    relation = relation,
                    sourceCard = pendingRelationCards[relation.sourceCardId],
                    targetCard = pendingRelationCards[relation.targetCardId],
                    onApprove = { onApproveRelation(relation.id) },
                    onReject = { onRejectRelation(relation.id) },
                )
            }
        }

        if (pendingFactAudits.isNotEmpty() && (selectedFilter == PendingFilter.ALL || selectedFilter == PendingFilter.AUDITS)) {
            item(key = "fact-audit-heading") {
                PendingSectionHeading("事实冲突", pendingFactAudits.size)
            }
            items(pendingFactAudits, key = { "fact-audit-${it.id}" }) { audit ->
                FactAuditReviewItem(
                    audit = audit,
                    existingCard = pendingFactAuditCards[audit.existingCardId],
                    candidateCard = audit.candidateCardId?.let { pendingFactAuditCards[it] },
                    onResolve = { resolution -> onResolveFactAudit(audit.id, resolution) },
                )
            }
        }

        if (pendingMaintenanceTasks.isNotEmpty() && (selectedFilter == PendingFilter.ALL || selectedFilter == PendingFilter.MAINTENANCE)) {
            item(key = "maintenance-heading") {
                PendingSectionHeading("整理建议", pendingMaintenanceTasks.size)
            }
            items(pendingMaintenanceTasks, key = { "maintenance-${it.id}" }) { task ->
                MaintenanceTaskReviewItem(
                    task = task,
                    targetDescription = maintenanceTargets[task.id],
                    onResolve = { status -> onResolveTask(task.id, status) },
                    onAddTimelineMemory = { onAddTimelineMemory(task) },
                    onSaveTimelineAsMemory = { onSaveTimelineAsMemory(task) },
                    splittingTimeline = task.id in splittingTimelineTaskIds,
                    onSplitTimeline = { onSplitTimeline(task) },
                    onArchiveOrphanExperiences = { onArchiveOrphanExperiences(task) },
                )
            }
        }
    }
}

@Composable
private fun PendingSectionHeading(title: String, count: Int) {
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens
    Row(
        modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ProvideTextStyle(MaterialTheme.typography.titleSmallEmphasized) {
            Text(title, color = tokens.accentHighlight)
        }
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = tokens.accentHighlight.copy(alpha = if (isDark) 0.22f else 0.14f),
        ) {
            Text(
                text = "$count 项",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = tokens.accentHighlight,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun PendingReviewCard(content: @Composable ColumnScope.() -> Unit) {
    MemoryGlassCard {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

@Composable
private fun PendingItemHeading(title: String, details: String, warning: Boolean = false) {
    val isDark = LocalDarkMode.current
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (warning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (warning) {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
            } else {
                memoryInnerGlass(isDark, lightAlpha = 0.56f, darkAlpha = 0.09f)
            },
            border = BorderStroke(0.6.dp, memoryGlassBorder(isDark)),
        ) {
            Text(
                text = details,
                style = MaterialTheme.typography.labelSmall,
                color = if (warning) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
private fun PendingExcerpt(
    label: String,
    body: String,
    tone: PendingExcerptTone = PendingExcerptTone.Neutral,
) {
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens
    val bgColor = when (tone) {
        PendingExcerptTone.New -> tokens.accentHighlight.copy(alpha = if (isDark) 0.15f else 0.09f)
        PendingExcerptTone.Old -> memoryInnerGlass(isDark, lightAlpha = 0.34f, darkAlpha = 0.04f)
        PendingExcerptTone.Neutral -> memoryInnerGlass(isDark, lightAlpha = 0.46f, darkAlpha = 0.06f)
    }
    val labelColor = when (tone) {
        PendingExcerptTone.New -> tokens.accentHighlight
        PendingExcerptTone.Old -> MaterialTheme.colorScheme.onSurfaceVariant
        PendingExcerptTone.Neutral -> tokens.accentHighlight
    }
    val bodyColor = if (tone == PendingExcerptTone.Old) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(
            width = 0.6.dp,
            color = if (tone == PendingExcerptTone.New) {
                tokens.accentHighlight.copy(alpha = 0.32f)
            } else {
                memoryGlassBorder(isDark)
            },
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            if (tone == PendingExcerptTone.New) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(tokens.accentHighlight.copy(alpha = 0.85f)),
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = labelColor,
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = bodyColor,
                    lineHeight = 20.sp,
                )
            }
        }
    }
}

@Composable
private fun ProfileRevisionReviewItem(
    userProfile: MemoryUserProfileEntity,
    pendingContent: String,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    val msgRefs = remember(userProfile.pendingSourceMessageIdsJson) {
        ProfileSourceReferencesJson.parse(userProfile.pendingSourceMessageIdsJson)
    }
    val cardRefs = remember(userProfile.pendingSourceCardIdsJson) {
        ProfileSourceReferencesJson.parse(userProfile.pendingSourceCardIdsJson)
    }
    val hasVerified = msgRefs.verified.isNotEmpty() || cardRefs.verified.isNotEmpty()
    val hasUnverified = msgRefs.unverified.isNotEmpty() || cardRefs.unverified.isNotEmpty()

    PendingReviewCard {
        PendingItemHeading(
            title = "用户画像修订待审核",
            details = "采纳后会常驻进入对话与自主唤醒",
        )
        if (userProfile.content.isNotBlank()) {
            PendingExcerpt("当前画像", userProfile.content, tone = PendingExcerptTone.Old)
        }
        PendingExcerpt("拟更新画像", pendingContent, tone = PendingExcerptTone.New)

        if (hasVerified) {
            val verifiedDesc = buildList {
                if (msgRefs.verified.isNotEmpty()) add("原话 ${msgRefs.verified.size} 条")
                if (cardRefs.verified.isNotEmpty()) add("卡片 ${cardRefs.verified.size} 张")
            }.joinToString(" · ")
            Text(
                text = "已核验依据：$verifiedDesc",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.chatUiTokens.accentHighlight,
            )
        }
        if (hasUnverified) {
            val unverifiedDesc = buildList {
                if (msgRefs.unverified.isNotEmpty()) add("原话 [${msgRefs.unverified.joinToString(", ")}]")
                if (cardRefs.unverified.isNotEmpty()) add("卡片 [${cardRefs.unverified.joinToString(", ")}]")
            }.joinToString("；")
            Text(
                text = "无法核验引用：$unverifiedDesc",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (!hasVerified && !hasUnverified) {
            Text(
                text = "本次未附来源依据（手动采纳将记为人工确认）",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FrostedGlassPill(onClick = onReject) {
                Text("驳回", style = MaterialTheme.typography.labelLarge)
            }
            FrostedGlassPill(emphasized = true, onClick = onApprove) {
                Text("采纳画像", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun ProfileDraftFailureReviewItem(
    failureTask: MemoryMaintenanceTaskEntity,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    PendingReviewCard {
        PendingItemHeading(
            title = "画像草稿保存失败",
            details = failureTask.reason.ifBlank { "保存冲突" },
            warning = true,
        )
        if (failureTask.suggestion.isNotBlank()) {
            PendingExcerpt("未入库草稿", failureTask.suggestion, tone = PendingExcerptTone.New)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FrostedGlassPill(onClick = onDismiss) {
                Text("忽略", style = MaterialTheme.typography.labelLarge)
            }
            FrostedGlassPill(emphasized = true, onClick = onRetry) {
                Text("重试保存", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun RelationReviewItem(
    relation: MemoryRelationEntity,
    sourceCard: MemoryCardEntity? = null,
    targetCard: MemoryCardEntity? = null,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    PendingReviewCard {
        PendingItemHeading(
            title = "确认两张卡片的关联",
            details = "${relationTypeLabel(relation.relationType)} · 强度 ${"%.2f".format(relation.strength)}",
        )
        PendingExcerpt(
            label = sourceCard?.let { "源卡片 · ${memoryCategoryLabel(it.category)}" } ?: "源卡片",
            body = sourceCard?.content ?: "卡片已移除或未找到 · ${relation.sourceCardId}",
        )
        PendingExcerpt(
            label = targetCard?.let { "目标卡片 · ${memoryCategoryLabel(it.category)}" } ?: "目标卡片",
            body = targetCard?.content ?: "卡片已移除或未找到 · ${relation.targetCardId}",
        )

        relation.reason?.takeIf { it.isNotBlank() }?.let { r ->
            Text(
                text = "关联原因：$r",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FrostedGlassPill(onClick = onReject) {
                Text("拒绝", style = MaterialTheme.typography.labelLarge)
            }
            FrostedGlassPill(emphasized = true, onClick = onApprove) {
                Text("确认关联", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun ProposalReviewItem(
    proposal: MemoryProposalEntity,
    targetCard: MemoryCardEntity? = null,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    val requiresTarget = proposal.action.uppercase() != MemoryConstants.OP_ADD
    val targetMissing = requiresTarget && (proposal.targetId.isNullOrBlank() || targetCard == null)
    val targetArchived = targetCard?.status == MemoryConstants.STATUS_ARCHIVED
    val targetVersionChanged = requiresTarget && targetCard != null &&
        proposal.expectedRevision != null && proposal.expectedRevision != targetCard.revision

    PendingReviewCard {
        val actionLabel = when (proposal.action.uppercase()) {
            MemoryConstants.OP_ADD -> "新增记忆"
            MemoryConstants.OP_UPDATE -> "更新记忆"
            MemoryConstants.OP_MERGE -> "合并记忆"
            MemoryConstants.OP_SUPERSEDE -> "替代旧记忆"
            MemoryConstants.OP_ARCHIVE -> "归档记忆"
            MemoryConstants.OP_RESTORE -> "恢复记忆"
            else -> proposal.action
        }
        PendingItemHeading(
            title = proposal.title.ifBlank { actionLabel },
            details = "$actionLabel · ${memoryCategoryLabel(proposal.type)} · ${proposal.memoryDate}",
        )

        if (!requiresTarget) {
            PendingExcerpt("拟新增内容", proposal.content, tone = PendingExcerptTone.New)
        } else if (targetCard != null) {
            if (targetVersionChanged) {
                Text(
                    text = "卡片在提议后已更新：提议基于 v${proposal.expectedRevision}，当前为 v${targetCard.revision}，请对照后决定。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            PendingExcerpt("当前卡片", targetCard.content, tone = PendingExcerptTone.Old)
            if (proposal.action.uppercase() != MemoryConstants.OP_ARCHIVE) {
                PendingExcerpt("拟修改内容", proposal.content, tone = PendingExcerptTone.New)
            }
        } else if (proposal.content.isNotBlank() && proposal.action.uppercase() != MemoryConstants.OP_ARCHIVE) {
            PendingExcerpt("拟修改内容", proposal.content, tone = PendingExcerptTone.New)
        }

        if (proposal.evidence.isNotBlank()) {
            PendingExcerpt("对话原话依据", proposal.evidence, tone = PendingExcerptTone.Neutral)
        }

        if (targetMissing) {
            Text(
                text = "目标记忆已不存在，确认不会执行；可保留此项或点击忽略移除。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        } else if (targetArchived) {
            Text(
                text = "目标记忆已归档，确认时会先恢复再执行。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FrostedGlassPill(onClick = onReject) {
                Text("忽略", style = MaterialTheme.typography.labelLarge)
            }
            FrostedGlassPill(
                emphasized = true,
                enabled = !targetMissing,
                onClick = onApprove,
            ) {
                Text(
                    text = when {
                        targetArchived -> "恢复并执行"
                        targetVersionChanged -> "按当前版本应用"
                        else -> "批准入库"
                    },
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FactAuditReviewItem(
    audit: MemoryFactAuditEntity,
    existingCard: MemoryCardEntity? = null,
    candidateCard: MemoryCardEntity? = null,
    onResolve: (String) -> Unit,
) {
    val existingMissing = existingCard == null
    val candidateMissingWithoutContent = candidateCard == null && audit.candidateContent.isBlank()
    val missingRequiredCard = existingMissing || candidateMissingWithoutContent
    val hasArchivedCard = existingCard?.status == MemoryConstants.STATUS_ARCHIVED ||
        candidateCard?.status == MemoryConstants.STATUS_ARCHIVED

    PendingReviewCard {
        PendingItemHeading(
            title = "确认冲突的事实版本",
            details = "${audit.factKey} · 建议 ${audit.modelSuggestion}",
            warning = true,
        )
        existingCard?.let { PendingExcerpt("当前事实", it.content, tone = PendingExcerptTone.Old) }
        PendingExcerpt(
            label = "候选事实",
            body = audit.candidateContent.ifBlank { candidateCard?.content.orEmpty() },
            tone = PendingExcerptTone.New,
        )

        audit.evidenceSnippet?.takeIf { it.isNotBlank() }?.let { snippet ->
            Text(
                text = "原话证据：$snippet",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Text(
            text = "原因：${audit.reason}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        when {
            existingMissing -> Text(
                text = "所需记忆已不存在：旧事实卡无法找到，不能执行替代或保留；可保留此项，或点击拒绝移除。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
            candidateMissingWithoutContent -> Text(
                text = "所需记忆已不存在：候选卡无法找到且没有候选文本，不能执行；可保留此项，或点击拒绝移除。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
            hasArchivedCard -> Text(
                text = "相关记忆已归档，确认时会先恢复再执行。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
            audit.candidateCardId != null && candidateCard == null -> Text(
                text = "候选卡已不存在，将根据保存的候选文本重新创建。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FrostedGlassPill(onClick = { onResolve("REJECT") }) {
                Text("拒绝新事实", style = MaterialTheme.typography.labelLarge)
            }
            FrostedGlassPill(enabled = !missingRequiredCard, onClick = { onResolve("KEEP_BOTH") }) {
                Text("两者都保留", style = MaterialTheme.typography.labelLarge)
            }
            if (audit.candidateCardId != null || audit.candidateContent.isNotBlank()) {
                FrostedGlassPill(
                    emphasized = true,
                    enabled = !missingRequiredCard,
                    onClick = { onResolve("SUPERSEDE") },
                ) {
                    Text(
                        text = if (hasArchivedCard) "恢复并替代" else "替代旧事实",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MaintenanceTaskReviewItem(
    task: MemoryMaintenanceTaskEntity,
    targetDescription: String?,
    onResolve: (String) -> Unit,
    onAddTimelineMemory: () -> Unit,
    onSaveTimelineAsMemory: () -> Unit,
    splittingTimeline: Boolean,
    onSplitTimeline: () -> Unit,
    onArchiveOrphanExperiences: () -> Unit,
) {
    val emptyTimeline = task.isEmptyTimelineSuggestion
    val oversizedTimeline = task.isOversizedTimelineSuggestion
    val orphanExperience = task.isOrphanExperienceSuggestion

    PendingReviewCard {
        PendingItemHeading(
            title = when {
                emptyTimeline -> "时间线尚未添加记忆"
                orphanExperience -> "孤儿经验坐标"
                else -> task.title.ifBlank { "确认整理建议" }
            },
            details = when {
                emptyTimeline -> "空时间线"
                oversizedTimeline -> "按时间分段，每条最多 ${MemoryMetabolismInspector.TIMELINE_MAX_MEMBERS} 张"
                orphanExperience -> "关联记忆已归档或移除"
                else -> "${task.taskType} · 级别 ${task.severity}"
            },
        )
        val targetLabel = when {
            emptyTimeline || oversizedTimeline -> "时间线"
            orphanExperience -> "经验内容"
            else -> "关联记忆"
        }
        PendingExcerpt(targetLabel, targetDescription ?: "正在读取…")

        Text(
            text = when {
                emptyTimeline -> "可添加已有记忆，或将标题和摘要另存为记忆卡。另存后会收起这条空时间线。"
                oversizedTimeline -> "拆分后，最新一段会沿用原时间线，原有记忆卡会保留。"
                orphanExperience -> "归档后会保留经验内容，并停止召回这条经验。"
                else -> task.suggestion
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )

        if (!emptyTimeline && !oversizedTimeline && !orphanExperience && task.reason.isNotBlank()) {
            Text(
                text = "巡检依据：${task.reason}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FrostedGlassPill(enabled = !splittingTimeline, onClick = { onResolve("DISMISSED") }) {
                Text("忽略", style = MaterialTheme.typography.labelLarge)
            }
            when {
                emptyTimeline -> {
                    FrostedGlassPill(onClick = onAddTimelineMemory) {
                        Text("添加已有记忆", style = MaterialTheme.typography.labelLarge)
                    }
                    FrostedGlassPill(
                        emphasized = true,
                        enabled = targetDescription != null,
                        onClick = onSaveTimelineAsMemory,
                    ) {
                        Text("另存为记忆卡", style = MaterialTheme.typography.labelLarge)
                    }
                }
                orphanExperience -> {
                    FrostedGlassPill(
                        emphasized = true,
                        enabled = targetDescription != null,
                        onClick = onArchiveOrphanExperiences,
                    ) {
                        Text("归档经验", style = MaterialTheme.typography.labelLarge)
                    }
                }
                oversizedTimeline -> {
                    FrostedGlassPill(
                        emphasized = true,
                        enabled = !splittingTimeline,
                        onClick = onSplitTimeline,
                    ) {
                        Text(
                            if (splittingTimeline) "拆分中…" else "一键拆分",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
                else -> {
                    FrostedGlassPill(
                        emphasized = true,
                        onClick = { onResolve("RESOLVED") },
                    ) {
                        Text("标记已处理", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun EProposalReviewItem(
    proposal: MemoryEProposalEntity,
    resolvedTargetCard: MemoryCardEntity?,
    hasStaleReminder: Boolean,
    onAccept: () -> Unit,
    onReject: () -> Unit,
) {
    PendingReviewCard {
        PendingItemHeading(
            title = "审核经验提议",
            details = buildString {
                if (hasStaleReminder) append("长期待审 · ")
                append("提议者 ${proposal.proposer} · 优先度 P${proposal.initialPriority}")
            },
            warning = hasStaleReminder,
        )

        val targetCard = resolvedTargetCard
        PendingExcerpt("关联记忆", targetCard?.content ?: "关联记忆不可用", tone = PendingExcerptTone.Old)
        if (targetCard != null && targetCard.id != proposal.memoryCardId) {
            Text(
                text = "关联记忆已更新，采纳后会附到上方显示的当前版本。",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.tertiary,
            )
        } else if (targetCard != null && targetCard.id == proposal.memoryCardId && targetCard.status != MemoryConstants.STATUS_ACTIVE) {
            Text(
                text = "目标卡已失效（已归档或被取代且无有效后继），仅可作废。",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.error,
            )
        }

        if (!proposal.meaning.isNullOrBlank() || !proposal.responseTendency.isNullOrBlank()) {
            val body = buildString {
                proposal.meaning?.takeIf { it.isNotBlank() }?.let { append(it) }
                proposal.responseTendency?.takeIf { it.isNotBlank() }?.let {
                    if (isNotEmpty()) append("\n")
                    append(it)
                }
            }
            PendingExcerpt("拟记录的经验", body, tone = PendingExcerptTone.New)
        }

        proposal.reason?.takeIf { it.isNotBlank() }?.let { reason ->
            Text(
                text = "理由：$reason",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FrostedGlassPill(onClick = onReject) {
                Text("拒绝", style = MaterialTheme.typography.labelLarge)
            }
            FrostedGlassPill(
                emphasized = true,
                enabled = targetCard?.status == MemoryConstants.STATUS_ACTIVE,
                onClick = onAccept,
            ) {
                Text("采纳提议", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
