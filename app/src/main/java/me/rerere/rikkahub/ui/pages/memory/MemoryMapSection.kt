/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.ui.pages.memory

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.Calendar03
import me.rerere.hugeicons.stroke.CheckmarkCircle02
import me.rerere.hugeicons.stroke.GitFork
import me.rerere.hugeicons.stroke.Link01
import me.rerere.rikkahub.data.memory.v1.MemoryConstants
import me.rerere.rikkahub.data.memory.v1.db.MemoryCardEntity
import me.rerere.rikkahub.ui.components.ui.FROSTED_LIGHT_CARD_ALPHA
import me.rerere.rikkahub.ui.components.ui.FrostedGlassCard
import me.rerere.rikkahub.ui.components.ui.FrostedGlassPill
import me.rerere.rikkahub.ui.components.ui.FrostedSelectChip
import me.rerere.rikkahub.ui.components.ui.FrostedTextField
import me.rerere.rikkahub.ui.theme.ChatFrostedBottomSheet
import me.rerere.rikkahub.ui.theme.LocalDarkMode
import me.rerere.rikkahub.ui.theme.chatUiTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
private fun mapInnerGlassColor(isDark: Boolean, lightAlpha: Float = 0.44f, darkAlpha: Float = 0.06f): Color =
    if (isDark) Color.White.copy(alpha = darkAlpha) else Color.White.copy(alpha = lightAlpha)

@Composable
private fun mapContourColor(isDark: Boolean): Color =
    if (isDark) Color.White.copy(alpha = 0.14f) else Color(0xFF3C3046).copy(alpha = 0.08f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemoryMapSection(
    mapUiState: MemoryMapUiState,
    onSelectCenterCard: (String?) -> Unit,
    onCardClick: (MemoryCardEntity) -> Unit,
    modifier: Modifier = Modifier,
    topContentPadding: Dp = 2.dp,
    bottomContentPadding: Dp = 24.dp,
    headerContent: (@Composable () -> Unit)? = null,
    onActiveListStateChange: (LazyListState?) -> Unit = {},
) {
    var subMode by rememberSaveable { mutableIntStateOf(0) }
    var multipleVersionsOnly by rememberSaveable { mutableStateOf(true) }
    val allChains = mapUiState.factEvolutionChains
    val multipleVersionChains = remember(allChains) { allChains.filter { it.versionCount > 1 } }
    val visibleChains = if (multipleVersionsOnly) multipleVersionChains else allChains

    val timelineListState = rememberLazyListState()
    val relationListState = rememberLazyListState()
    val evolutionListState = rememberLazyListState()

    val activeListState = when {
        mapUiState.isLoading -> null
        subMode == 0 && mapUiState.timelines.isNotEmpty() -> timelineListState
        subMode == 1 && mapUiState.selectedCenterCard != null -> relationListState
        subMode == 2 && visibleChains.isNotEmpty() -> evolutionListState
        else -> null
    }
    LaunchedEffect(activeListState) {
        onActiveListStateChange(activeListState)
    }

    val capsuleBar: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            MemoryCrystalCapsuleBar(
                items = listOf(
                    MemoryCapsuleTabItem(
                        icon = HugeIcons.Calendar03,
                        label = "时间线",
                        count = mapUiState.timelines.size.takeIf { it > 0 },
                        selected = subMode == 0,
                        onClick = { subMode = 0 },
                    ),
                    MemoryCapsuleTabItem(
                        icon = HugeIcons.Link01,
                        label = "一跳关系",
                        count = null,
                        selected = subMode == 1,
                        onClick = { subMode = 1 },
                    ),
                    MemoryCapsuleTabItem(
                        icon = HugeIcons.GitFork,
                        label = "事实演化",
                        count = visibleChains.size.takeIf { it > 0 },
                        selected = subMode == 2,
                        onClick = { subMode = 2 },
                    ),
                ),
                useLiveBlur = false,
                itemHeight = 36.dp,
            )
        }
    }

    val evolutionFilterChips: (@Composable () -> Unit)? = if (subMode == 2) {
        {
            Row(
                modifier = Modifier.padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FrostedSelectChip(
                    label = "多版本(${multipleVersionChains.size})",
                    selected = multipleVersionsOnly,
                    onClick = { multipleVersionsOnly = true },
                )
                FrostedSelectChip(
                    label = "全部(${allChains.size})",
                    selected = !multipleVersionsOnly,
                    onClick = { multipleVersionsOnly = false },
                )
            }
        }
    } else null

    if (activeListState == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(top = topContentPadding, bottom = bottomContentPadding),
        ) {
            headerContent?.invoke()
            capsuleBar()
            evolutionFilterChips?.invoke()
            when {
                mapUiState.isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
                subMode == 0 -> MapEmptyMessage("暂无进行中的时间线", Modifier.weight(1f))
                subMode == 1 -> RelationMapEmptyView(
                    allCards = mapUiState.allCards,
                    onSelectCenterCard = onSelectCenterCard,
                    modifier = Modifier.weight(1f),
                )
                else -> MapEmptyMessage(
                    text = if (multipleVersionsOnly) "暂无多版本事实" else "暂无事实演化记录",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    } else {
        when (subMode) {
            0 -> TimelineMapContent(
                timelines = mapUiState.timelines,
                listState = timelineListState,
                topContentPadding = topContentPadding,
                bottomContentPadding = bottomContentPadding,
                topHeaderItems = {
                    mapTopHeaderItems(headerContent = headerContent, capsuleBar = capsuleBar)
                },
                onCardClick = onCardClick,
                modifier = modifier.fillMaxSize(),
            )
            1 -> RelationMapContent(
                allCards = mapUiState.allCards,
                selectedCenterCard = mapUiState.selectedCenterCard!!,
                oneHopRelations = mapUiState.oneHopRelations,
                listState = relationListState,
                topContentPadding = topContentPadding,
                bottomContentPadding = bottomContentPadding,
                topHeaderItems = {
                    mapTopHeaderItems(headerContent = headerContent, capsuleBar = capsuleBar)
                },
                onSelectCenterCard = onSelectCenterCard,
                onCardClick = onCardClick,
                modifier = modifier.fillMaxSize(),
            )
            else -> FactEvolutionMapContent(
                chains = visibleChains,
                listState = evolutionListState,
                topContentPadding = topContentPadding,
                bottomContentPadding = bottomContentPadding,
                topHeaderItems = {
                    mapTopHeaderItems(
                        headerContent = headerContent,
                        capsuleBar = capsuleBar,
                        extraTopItem = evolutionFilterChips,
                    )
                },
                onCardClick = onCardClick,
                modifier = modifier.fillMaxSize(),
            )
        }
    }
}

private fun LazyListScope.mapTopHeaderItems(
    headerContent: (@Composable () -> Unit)?,
    capsuleBar: @Composable () -> Unit,
    extraTopItem: (@Composable () -> Unit)? = null,
) {
    if (headerContent != null) {
        item(key = "map-large-header") { headerContent() }
    }
    item(key = "map-submode-bar") { capsuleBar() }
    if (extraTopItem != null) {
        item(key = "map-extra-filter") { extraTopItem() }
    }
}

@Composable
private fun TimelineMapContent(
    timelines: List<MemoryTimelineWithCards>,
    listState: LazyListState,
    topContentPadding: Dp,
    bottomContentPadding: Dp,
    topHeaderItems: LazyListScope.() -> Unit,
    onCardClick: (MemoryCardEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = topContentPadding, bottom = bottomContentPadding),
    ) {
        topHeaderItems()
        items(timelines, key = { it.timeline.id }) { item ->
            var expanded by rememberSaveable { mutableStateOf(false) }
            val visibleCards = if (expanded) item.cards else item.cards.takeLast(1)
            val isDark = LocalDarkMode.current

            MapCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = item.timeline.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = mapInnerGlassColor(isDark, lightAlpha = 0.56f, darkAlpha = 0.10f),
                        border = BorderStroke(0.6.dp, mapContourColor(isDark)),
                    ) {
                        Text(
                            text = "${item.cards.size} 张卡片",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                        )
                    }
                }
                if (item.timeline.summary.isNotBlank()) {
                    Text(
                        text = item.timeline.summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 20.sp,
                    )
                }
                if (visibleCards.isEmpty()) {
                    Text(
                        text = "暂无关联卡片",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Column {
                        visibleCards.forEachIndexed { index, card ->
                            MapRail(first = index == 0, last = index == visibleCards.lastIndex) {
                                MapNodeBox(
                                    onClick = { onCardClick(card) },
                                ) {
                                    MapCardPreview(
                                        card = card,
                                        metadata = "${dateFormat.format(Date(card.validFrom ?: card.createdAt))} · " +
                                            memoryCategoryLabel(card.category),
                                    )
                                }
                            }
                        }
                    }
                    if (item.cards.size > 1) {
                        TextButton(
                            onClick = { expanded = !expanded },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(if (expanded) "收起卡片" else "查看全部 ${item.cards.size} 张卡片")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MemoryCardPicker(
    cards: List<MemoryCardEntity>?,
    selectedCardId: String?,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
    title: String = "选择中心卡片",
) {
    var searchText by rememberSaveable { mutableStateOf("") }
    val query = searchText.trim()
    val matches = remember(cards, query) {
        if (query.isEmpty()) cards.orEmpty() else cards.orEmpty().filter { card ->
            card.content.contains(query, ignoreCase = true) ||
                card.factKey?.contains(query, ignoreCase = true) == true ||
                card.category.contains(query, ignoreCase = true) ||
                memoryCategoryLabel(card.category).contains(query, ignoreCase = true)
        }
    }
    val listState = rememberLazyListState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens

    LaunchedEffect(query) {
        listState.scrollToItem(0)
    }

    ChatFrostedBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.82f),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 18.dp),
            )
            FrostedTextField(
                value = searchText,
                onValueChange = { searchText = it },
                placeholder = "搜索正文、事实键或分类",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
            if (cards == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (matches.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "没有匹配的卡片",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(matches, key = { it.id }) { card ->
                        val selected = card.id == selectedCardId
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .selectable(
                                    selected = selected,
                                    role = Role.RadioButton,
                                    onClick = { onSelect(card.id) },
                                ),
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) {
                                tokens.accentHighlight.copy(alpha = if (isDark) 0.22f else 0.14f)
                            } else {
                                mapInnerGlassColor(isDark, lightAlpha = 0.56f, darkAlpha = 0.08f)
                            },
                            border = BorderStroke(
                                width = if (selected) 1.dp else 0.6.dp,
                                color = if (selected) {
                                    tokens.accentHighlight.copy(alpha = 0.50f)
                                } else {
                                    mapContourColor(isDark)
                                },
                            ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = memoryCategoryLabel(card.category),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) tokens.accentHighlight else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = card.content,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                        lineHeight = 20.sp,
                                    )
                                }
                                if (selected) {
                                    Icon(
                                        imageVector = HugeIcons.CheckmarkCircle02,
                                        contentDescription = null,
                                        tint = tokens.accentHighlight,
                                        modifier = Modifier.size(20.dp),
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
private fun RelationMapEmptyView(
    allCards: List<MemoryCardEntity>,
    onSelectCenterCard: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCenterPicker by rememberSaveable { mutableStateOf(false) }
    if (showCenterPicker) {
        MemoryCardPicker(
            cards = allCards,
            selectedCardId = null,
            onDismiss = { showCenterPicker = false },
            onSelect = { cardId ->
                onSelectCenterCard(cardId)
                showCenterPicker = false
            },
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        MapCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 18.dp, horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = if (allCards.isEmpty()) "暂无记忆卡片" else "请选择一张卡片查看关联",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (allCards.isNotEmpty()) {
                    FrostedGlassPill(
                        emphasized = true,
                        onClick = { showCenterPicker = true },
                    ) {
                        Text("选择中心卡片", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun RelationMapContent(
    allCards: List<MemoryCardEntity>,
    selectedCenterCard: MemoryCardEntity,
    oneHopRelations: List<MemoryOneHopRelation>,
    listState: LazyListState,
    topContentPadding: Dp,
    bottomContentPadding: Dp,
    topHeaderItems: LazyListScope.() -> Unit,
    onSelectCenterCard: (String?) -> Unit,
    onCardClick: (MemoryCardEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCenterPicker by rememberSaveable { mutableStateOf(false) }
    if (showCenterPicker) {
        MemoryCardPicker(
            cards = allCards,
            selectedCardId = selectedCenterCard.id,
            onDismiss = { showCenterPicker = false },
            onSelect = { cardId ->
                onSelectCenterCard(cardId)
                showCenterPicker = false
            },
        )
    }

    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens
    LaunchedEffect(selectedCenterCard.id) {
        listState.scrollToItem(0)
    }
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = topContentPadding, bottom = bottomContentPadding),
    ) {
        topHeaderItems()
        item(key = "center") {
            MapCard(highlighted = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = tokens.accentHighlight.copy(alpha = if (isDark) 0.28f else 0.16f),
                    ) {
                        Text(
                            text = "中心卡片",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.accentHighlight,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                        )
                    }
                    Box(modifier = Modifier.weight(1f))
                    TextButton(
                        onClick = { showCenterPicker = true },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    ) { Text("更换") }
                }
                MapNodeBox(
                    onClick = { onCardClick(selectedCenterCard) },
                    containerColor = mapInnerGlassColor(isDark, lightAlpha = 0.60f, darkAlpha = 0.08f),
                ) {
                    MapCardPreview(
                        card = selectedCenterCard,
                        metadata = memoryCategoryLabel(selectedCenterCard.category),
                    )
                }
            }
        }
        item(key = "relations") {
            ProvideTextStyle(MaterialTheme.typography.titleSmallEmphasized) {
                Text(
                    text = if (oneHopRelations.isEmpty()) "这张卡片暂无关联" else "一跳关联 (${oneHopRelations.size})",
                    color = tokens.accentHighlight,
                    modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 2.dp),
                )
            }
        }
        itemsIndexed(oneHopRelations, key = { _, item -> item.relation.id }) { index, item ->
            val endpoint = if (item.isOutgoing) item.targetCard else item.sourceCard
            val direction = if (item.isOutgoing) "指向" else "来自"
            val type = relationTypeLabel(item.relation.relationType)
            val needsReview = item.relation.status == MemoryConstants.RELATION_STATUS_REVIEW

            MapRail(first = index == 0, last = index == oneHopRelations.lastIndex) {
                FrostedGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    useLiveBlur = false,
                    shadowElevation = if (isDark) 4.dp else 0.dp,
                    surfaceAlpha = if (isDark) null else FROSTED_LIGHT_CARD_ALPHA,
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClickLabel = "查看记忆卡片") { onCardClick(endpoint) }
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (needsReview) {
                                    tokens.accentHighlight.copy(alpha = if (isDark) 0.24f else 0.14f)
                                } else {
                                    mapInnerGlassColor(isDark, lightAlpha = 0.56f, darkAlpha = 0.09f)
                                },
                                border = BorderStroke(0.6.dp, mapContourColor(isDark)),
                            ) {
                                Text(
                                    text = if (needsReview) "$direction · $type · 待审核" else "$direction · $type",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (needsReview) tokens.accentHighlight else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                )
                            }
                            TextButton(
                                onClick = { onSelectCenterCard(endpoint.id) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Text("设为中心", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        MapCardPreview(
                            card = endpoint,
                            metadata = memoryCategoryLabel(endpoint.category),
                        )
                    }
                }
            }
        }
    }
}

internal fun relationTypeLabel(type: String): String = when (type.trim().lowercase()) {
    "same_event" -> "同一事件"
    "same_topic" -> "同一主题"
    "same_person" -> "同一人物"
    "temporal_sequence" -> "时间先后"
    "derived_from" -> "派生关系"
    "supports" -> "支持"
    "contradicts" -> "矛盾"
    "supersedes" -> "替代"
    "cause_effect" -> "因果关系"
    else -> type
}

private val MemoryFactEvolutionChain.versionCount: Int
    get() = historyCards.size + currentCards.size + pendingCards.size

@Composable
private fun FactEvolutionMapContent(
    chains: List<MemoryFactEvolutionChain>,
    listState: LazyListState,
    topContentPadding: Dp,
    bottomContentPadding: Dp,
    topHeaderItems: LazyListScope.() -> Unit,
    onCardClick: (MemoryCardEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = topContentPadding, bottom = bottomContentPadding),
    ) {
        topHeaderItems()
        items(chains, key = { it.factKey }) { chain ->
            var expanded by rememberSaveable { mutableStateOf(false) }
            val versions = remember(chain) {
                (chain.currentCards + chain.historyCards + chain.pendingCards)
                    .sortedWith(
                        compareByDescending<MemoryCardEntity> { it.validFrom ?: it.createdAt }
                            .thenByDescending { it.revision },
                    )
            }
            val preview = versions.firstOrNull { it.status == MemoryConstants.STATUS_ACTIVE }
                ?: versions.firstOrNull()
            val visibleVersions = if (expanded) versions else listOfNotNull(preview)

            MapCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = chain.factKey,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = mapInnerGlassColor(isDark, lightAlpha = 0.56f, darkAlpha = 0.09f),
                        border = BorderStroke(0.6.dp, mapContourColor(isDark)),
                    ) {
                        Text(
                            text = "${chain.versionCount} 个版本",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                        )
                    }
                }
                if (visibleVersions.isEmpty()) {
                    Text(
                        text = "暂无可展示的版本",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Column {
                        visibleVersions.forEachIndexed { index, card ->
                            val status = when (card.status) {
                                MemoryConstants.STATUS_ACTIVE -> "当前有效"
                                MemoryConstants.STATUS_REVIEW, "PENDING" -> "待审核"
                                MemoryConstants.STATUS_SUPERSEDED -> "已替代"
                                MemoryConstants.STATUS_ARCHIVED -> "已归档"
                                "EXPIRED" -> "已过期"
                                else -> card.status
                            }
                            val date = dateFormat.format(Date(card.validFrom ?: card.createdAt))
                            val isActive = card.status == MemoryConstants.STATUS_ACTIVE
                            MapRail(
                                first = index == 0,
                                last = index == visibleVersions.lastIndex,
                                highlighted = isActive,
                            ) {
                                MapNodeBox(
                                    onClick = { onCardClick(card) },
                                    containerColor = if (isActive) {
                                        tokens.accentHighlight.copy(alpha = if (isDark) 0.16f else 0.10f)
                                    } else {
                                        mapInnerGlassColor(isDark, lightAlpha = 0.44f, darkAlpha = 0.06f)
                                    },
                                ) {
                                    MapCardPreview(
                                        card = card,
                                        metadata = "$status · v${card.revision} · $date",
                                        highlightMeta = isActive,
                                    )
                                }
                            }
                        }
                    }
                    if (chain.versionCount > 1) {
                        TextButton(
                            onClick = { expanded = !expanded },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(if (expanded) "收起版本" else "查看全部 ${chain.versionCount} 个版本")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MapCard(highlighted: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens
    FrostedGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        useLiveBlur = false,
        shadowElevation = if (isDark) 6.dp else 0.dp,
        containerColor = if (highlighted) {
            if (isDark) Color(0xFF212430) else Color.White
        } else null,
        surfaceAlpha = when {
            !isDark -> FROSTED_LIGHT_CARD_ALPHA
            highlighted -> 0.56f
            else -> 0.44f
        },
        contentPadding = PaddingValues(0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (highlighted) {
                        Modifier.background(tokens.accentHighlight.copy(alpha = if (isDark) 0.10f else 0.06f))
                    } else Modifier,
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

@Composable
private fun MapNodeBox(
    onClick: () -> Unit,
    containerColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val isDark = LocalDarkMode.current
    val resolvedColor = containerColor ?: mapInnerGlassColor(isDark)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClickLabel = "查看记忆卡片", onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = resolvedColor,
        border = BorderStroke(0.6.dp, mapContourColor(isDark)),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            content = content,
        )
    }
}

@Composable
private fun MapCardPreview(
    card: MemoryCardEntity,
    metadata: String,
    highlightMeta: Boolean = false,
) {
    val tokens = MaterialTheme.chatUiTokens
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = metadata,
            color = if (highlightMeta) tokens.accentHighlight else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (highlightMeta) FontWeight.SemiBold else FontWeight.Medium,
        )
        Text(
            text = card.content,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 20.sp,
        )
    }
}

@Composable
private fun MapRail(
    first: Boolean,
    last: Boolean,
    highlighted: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val tokens = MaterialTheme.chatUiTokens
    val lineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    val nodeColor = if (highlighted) tokens.accentHighlight else MaterialTheme.colorScheme.outline
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                val inset = 7.dp.toPx()
                val x = if (layoutDirection == LayoutDirection.Ltr) inset else size.width - inset
                val y = 20.dp.toPx()
                drawLine(
                    color = lineColor,
                    start = Offset(x, if (first) y else 0f),
                    end = Offset(x, if (last) y else size.height),
                    strokeWidth = 1.5.dp.toPx(),
                )
                drawCircle(color = nodeColor, radius = 3.5.dp.toPx(), center = Offset(x, y))
            }
            .padding(start = 22.dp, top = 4.dp, bottom = 4.dp),
        content = content,
    )
}

@Composable
private fun MapEmptyMessage(text: String, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        MapCard {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp, horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = text,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
