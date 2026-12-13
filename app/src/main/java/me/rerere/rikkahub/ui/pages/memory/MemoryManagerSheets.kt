/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.ui.pages.memory

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.ArrowDown01
import me.rerere.hugeicons.stroke.ArrowUp01
import me.rerere.hugeicons.stroke.Cancel01
import me.rerere.rikkahub.data.memory.v1.MemoryConstants
import me.rerere.rikkahub.data.memory.v1.MemoryImageRecallAttachment
import me.rerere.rikkahub.data.memory.v1.db.MemoryCardEntity
import me.rerere.rikkahub.data.memory.v1.db.MemoryExperienceCoordinateEntity
import me.rerere.rikkahub.data.memory.v1.db.MemoryRelationEntity
import me.rerere.rikkahub.data.memory.v1.db.MemoryRevisionEntity
import me.rerere.rikkahub.data.memory.v1.db.MemoryTimelineEntity
import me.rerere.rikkahub.ui.components.ui.FrostedButtonTone
import me.rerere.rikkahub.ui.components.ui.FrostedCircleIconButton
import me.rerere.rikkahub.ui.components.ui.FrostedGlassButton
import me.rerere.rikkahub.ui.components.ui.FrostedGlassPill
import me.rerere.rikkahub.ui.components.ui.FrostedModalSheet
import me.rerere.rikkahub.ui.components.ui.FrostedOverlayDialog
import me.rerere.rikkahub.ui.components.ui.FrostedSelectChip
import me.rerere.rikkahub.ui.components.ui.FrostedSwitch
import me.rerere.rikkahub.ui.components.ui.FrostedTextField
import me.rerere.rikkahub.ui.components.ui.LocalFrostedHazeState
import me.rerere.rikkahub.ui.components.ui.crystalGlassHazeStyle
import me.rerere.rikkahub.ui.components.ui.crystalGlassInnerLight
import me.rerere.rikkahub.ui.components.ui.crystalGlassOuterRim
import me.rerere.rikkahub.ui.components.ui.crystalGlassSheen
import me.rerere.rikkahub.ui.components.ui.shouldEnableFrostedBlur
import me.rerere.rikkahub.ui.theme.LocalDarkMode
import me.rerere.rikkahub.ui.theme.chatUiTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun memoryInnerGlass(isDark: Boolean, lightAlpha: Float = 0.44f, darkAlpha: Float = 0.06f): Color =
    if (isDark) Color.White.copy(alpha = darkAlpha) else Color.White.copy(alpha = lightAlpha)

@Composable
internal fun memoryGlassBorder(isDark: Boolean): Color =
    if (isDark) Color.White.copy(alpha = 0.14f) else Color(0xFF3C3046).copy(alpha = 0.08f)

internal data class MemoryCapsuleTabItem(
    val icon: ImageVector,
    val label: String,
    val count: Int? = null,
    val selected: Boolean,
    val onClick: () -> Unit,
)

@Composable
internal fun MemoryCrystalCapsuleBar(
    items: List<MemoryCapsuleTabItem>,
    modifier: Modifier = Modifier,
    useLiveBlur: Boolean = true,
    itemHeight: Dp = 38.dp,
    compact: Boolean = false,
) {
    val tokens = MaterialTheme.chatUiTokens
    val colors = MaterialTheme.colorScheme
    val isDark = LocalDarkMode.current
    val haptic = LocalHapticFeedback.current
    val hazeState = LocalFrostedHazeState.current
    val blurEnabled = useLiveBlur && shouldEnableFrostedBlur() && hazeState != null
    val shape = CircleShape
    val shadowTint = lerp(colors.onSurface, colors.primary, 0.22f)

    val darkBorder = if (isDark) {
        val brush = remember(tokens.glassBorderColor) {
            Brush.linearGradient(
                0f to Color.White.copy(alpha = 0.34f),
                0.45f to Color.White.copy(alpha = 0.08f),
                1f to tokens.glassBorderColor.copy(alpha = 0.28f),
            )
        }
        BorderStroke(0.9.dp, brush)
    } else null

    val outerModifier = if (isDark) {
        Modifier.shadow(
            elevation = 10.dp,
            shape = shape,
            clip = false,
            ambientColor = tokens.glassShadowColor,
            spotColor = tokens.glassShadowColor,
        )
    } else {
        Modifier.crystalGlassOuterRim(shape, shadowTint)
    }

    val glassSurfaceColor = if (isDark) Color(0xFF1A1C24) else Color.White
    val blurModifier = if (blurEnabled) {
        Modifier.hazeEffect(
            state = hazeState,
            style = if (isDark) {
                HazeStyle(
                    backgroundColor = glassSurfaceColor,
                    tint = HazeTint(glassSurfaceColor.copy(alpha = 0.48f)),
                    blurRadius = 22.dp,
                    fallbackTint = HazeTint(glassSurfaceColor.copy(alpha = 0.72f)),
                )
            } else {
                crystalGlassHazeStyle(
                    surfaceColor = glassSurfaceColor,
                    surfaceAlpha = 0.48f,
                    fallbackAlpha = 0.72f,
                    blurRadius = 22.dp,
                    noiseFactor = 0f,
                )
            },
        )
    } else {
        Modifier.background(
            if (isDark) glassSurfaceColor.copy(alpha = 0.48f) else Color.White.copy(alpha = 0.56f),
        )
    }

    Surface(
        modifier = modifier.then(outerModifier),
        shape = shape,
        color = Color.Transparent,
        tonalElevation = 0.dp,
        border = darkBorder,
    ) {
        Row(
            modifier = Modifier
                .clip(shape)
                .then(blurModifier)
                .crystalGlassSheen(isDark = isDark, scale = if (isDark) 1f else 0.12f)
                .then(if (isDark) Modifier else Modifier.crystalGlassInnerLight(colors.primary, shadowTint))
                .padding(if (compact) 4.dp else 5.dp),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { item ->
                val activeFg = if (isDark) {
                    lerp(tokens.accentHighlight, Color.White, 0.24f)
                } else {
                    tokens.accentHighlight
                }
                val itemBg by animateColorAsState(
                    targetValue = if (item.selected) {
                        tokens.accentHighlight.copy(alpha = if (isDark) 0.22f else 0.13f)
                    } else {
                        Color.Transparent
                    },
                    animationSpec = tween(180),
                    label = "capsuleItemBg",
                )
                val contentColor by animateColorAsState(
                    targetValue = if (item.selected) activeFg else colors.onSurfaceVariant,
                    animationSpec = tween(180),
                    label = "capsuleItemFg",
                )
                val horizontalPadding by animateDpAsState(
                    targetValue = when {
                        compact && item.selected -> 10.dp
                        compact -> 8.dp
                        item.selected -> 13.dp
                        else -> 11.dp
                    },
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f),
                    label = "capsuleItemPad",
                )

                Row(
                    modifier = Modifier
                        .height(itemHeight)
                        .clip(CircleShape)
                        .background(itemBg)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            item.onClick()
                        }
                        .padding(horizontal = horizontalPadding),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        tint = contentColor,
                        modifier = Modifier.size(if (compact) 16.dp else 18.dp),
                    )
                    AnimatedVisibility(
                        visible = item.selected,
                        enter = fadeIn(tween(160)) + expandHorizontally(
                            animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f),
                            expandFrom = Alignment.Start,
                        ),
                        exit = fadeOut(tween(120)) + shrinkHorizontally(
                            animationSpec = tween(140),
                            shrinkTowards = Alignment.Start,
                        ),
                    ) {
                        val suffix = item.count?.takeIf { it > 0 }?.let { " $it" }.orEmpty()
                        Text(
                            text = "${item.label}$suffix",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = contentColor,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(start = if (compact) 4.dp else 6.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun MemoryFrostedDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val isDark = LocalDarkMode.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        shape = RoundedCornerShape(18.dp),
        containerColor = if (isDark) {
            Color(0xFF1D202B).copy(alpha = 0.90f)
        } else {
            Color.White.copy(alpha = 0.92f)
        },
        tonalElevation = 0.dp,
        shadowElevation = if (isDark) 10.dp else 8.dp,
        border = BorderStroke(
            0.75.dp,
            if (isDark) Color.White.copy(alpha = 0.16f) else Color(0xFF3C3046).copy(alpha = 0.10f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            content = content,
        )
    }
}

@Composable
internal fun MemoryFrostedMenuItem(
    text: String,
    onClick: () -> Unit,
    destructive: Boolean = false,
    enabled: Boolean = true,
) {
    val textColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.50f)
        destructive -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(min = 124.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (destructive) FontWeight.Medium else FontWeight.Normal,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EditMemorySheet(
    visible: Boolean,
    title: String,
    subtitle: String? = null,
    initialContent: String,
    initialCategory: String,
    initialFactKey: String,
    initialStatus: String = MemoryConstants.STATUS_ACTIVE,
    initialAlwaysInject: Boolean = false,
    experience: MemoryExperienceCoordinateEntity? = null,
    relations: List<MemoryRelationEntity> = emptyList(),
    relationCards: Map<String, MemoryCardEntity> = emptyMap(),
    currentCardId: String? = null,
    cardTimeline: MemoryTimelineEntity? = null,
    availableTimelines: List<MemoryTimelineEntity> = emptyList(),
    onAssignTimeline: ((String) -> Unit)? = null,
    onCreateTimeline: ((String) -> Unit)? = null,
    onRemoveTimeline: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onConfirm: (content: String, category: String, factKey: String, alwaysInject: Boolean) -> Unit,
) {
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens

    var content by remember(visible, currentCardId, initialContent) { mutableStateOf(initialContent) }
    var category by remember(visible, currentCardId, initialCategory) { mutableStateOf(initialCategory) }
    var factKey by remember(visible, currentCardId, initialFactKey) { mutableStateOf(initialFactKey) }
    var alwaysInject by remember(visible, currentCardId, initialAlwaysInject) { mutableStateOf(initialAlwaysInject) }
    var advancedExpanded by remember(visible, currentCardId) { mutableStateOf(false) }

    LaunchedEffect(category) {
        if (category != MemoryConstants.CATEGORY_SELF) {
            alwaysInject = false
        }
    }

    val categories = remember {
        listOf(
            MemoryConstants.CATEGORY_PREFERENCE to "偏好",
            MemoryConstants.CATEGORY_PROFILE to "人设",
            MemoryConstants.CATEGORY_SELF to "自我",
            MemoryConstants.CATEGORY_RELATIONSHIP to "关系",
            MemoryConstants.CATEGORY_PLAN to "规划",
            MemoryConstants.CATEGORY_EXPERIENCE to "经历",
            MemoryConstants.CATEGORY_BOUNDARY to "界限",
            MemoryConstants.CATEGORY_OTHER to "其他",
        )
    }

    val advancedSummary = buildList {
        if (factKey.isNotBlank()) add("事实键")
        if (cardTimeline != null) add("时间线")
        if (relations.isNotEmpty()) add("${relations.size} 条关联")
        if (experience != null) add("经验坐标")
    }.joinToString(" · ")

    FrostedModalSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        title = title,
        subtitle = subtitle,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            FrostedTextField(
                value = content,
                onValueChange = { content = it },
                label = "记忆内容",
                placeholder = "记录完整且可独立理解的一条长期事实…",
                singleLine = false,
                minLines = 3,
                maxLines = 7,
                showClearButton = false,
            )

            // 分类平铺胶囊（一键点选，免二次展开下拉框）
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "分类",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    categories.forEach { (catKey, catLabel) ->
                        FrostedSelectChip(
                            label = catLabel,
                            selected = category == catKey,
                            onClick = { category = catKey },
                        )
                    }
                }
            }

            // 自我分类常驻开关
            if (initialStatus == MemoryConstants.STATUS_ACTIVE && category == MemoryConstants.CATEGORY_SELF) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = memoryInnerGlass(isDark),
                    border = BorderStroke(0.6.dp, memoryGlassBorder(isDark)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "常驻自我认知",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "开启后，每次对话与自主唤醒都会自动参考这条自我认知",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        FrostedSwitch(
                            checked = alwaysInject,
                            onCheckedChange = { alwaysInject = it },
                        )
                    }
                }
            }

            // 高级属性与图谱折叠区（收纳 factKey / 经验坐标 / X 轴时间线 / Y 轴关联图谱）
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = memoryInnerGlass(isDark, lightAlpha = 0.36f, darkAlpha = 0.05f),
                border = BorderStroke(0.6.dp, memoryGlassBorder(isDark)),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { advancedExpanded = !advancedExpanded }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "高级属性与图谱关联",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (advancedSummary.isNotBlank()) {
                                Text(
                                    text = advancedSummary,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Icon(
                            imageVector = if (advancedExpanded) HugeIcons.ArrowUp01 else HugeIcons.ArrowDown01,
                            contentDescription = if (advancedExpanded) "收起高级属性" else "展开高级属性",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    AnimatedVisibility(visible = advancedExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            FrostedTextField(
                                value = factKey,
                                onValueChange = { factKey = it },
                                label = "事实键（可选）",
                                placeholder = "如 person.residence.current",
                                singleLine = true,
                            )

                            // E 轴完整坐标信息（只读核对）
                            experience?.let { exp ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    color = memoryInnerGlass(isDark, lightAlpha = 0.48f, darkAlpha = 0.06f),
                                    border = BorderStroke(0.6.dp, memoryGlassBorder(isDark)),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = "E 轴经验坐标 · 优先度 P${exp.eInitialPriority}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = tokens.accentHighlight,
                                        )
                                        Text(
                                            text = exp.meaning,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        if (exp.responseTendency.isNotBlank()) {
                                            Text(
                                                text = "回应倾向：${exp.responseTendency}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Text(
                                            text = "V=${String.format(Locale.US, "%.2f", exp.valence)}  " +
                                                "A=${String.format(Locale.US, "%.2f", exp.arousal)}  " +
                                                "T=${String.format(Locale.US, "%.2f", exp.tension)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = FontFamily.Monospace,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }

                            // X 轴：归属时间线（支持内联新建，告别弹窗套弹窗）
                            if (onAssignTimeline != null) {
                                var timelineDropdownExpanded by remember { mutableStateOf(false) }
                                var showInlineNewTimeline by remember { mutableStateOf(false) }
                                var newTimelineTitle by remember { mutableStateOf("") }

                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    color = memoryInnerGlass(isDark, lightAlpha = 0.48f, darkAlpha = 0.06f),
                                    border = BorderStroke(0.6.dp, memoryGlassBorder(isDark)),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = "归属时间线",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = tokens.accentHighlight,
                                        )

                                        if (cardTimeline != null) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(memoryInnerGlass(isDark, lightAlpha = 0.60f, darkAlpha = 0.08f))
                                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = cardTimeline.title,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Medium,
                                                    )
                                                    if (cardTimeline.summary.isNotBlank()) {
                                                        Text(
                                                            text = cardTimeline.summary,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                }
                                                FrostedCircleIconButton(
                                                    icon = HugeIcons.Cancel01,
                                                    contentDescription = "移出时间线",
                                                    useLiveBlur = false,
                                                    tone = FrostedButtonTone.Destructive,
                                                    size = 28.dp,
                                                    iconSize = 13.dp,
                                                    onClick = { onRemoveTimeline?.invoke() },
                                                )
                                            }
                                        } else {
                                            Text(
                                                text = "未归属任何时间线",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Box(modifier = Modifier.weight(1f)) {
                                                FrostedGlassPill(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    onClick = { timelineDropdownExpanded = true },
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                                ) {
                                                    Text(
                                                        text = "选择已有时间线",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                                MemoryFrostedDropdownMenu(
                                                    expanded = timelineDropdownExpanded,
                                                    onDismissRequest = { timelineDropdownExpanded = false },
                                                ) {
                                                    if (availableTimelines.isEmpty()) {
                                                        MemoryFrostedMenuItem(
                                                            text = "暂无可选时间线",
                                                            onClick = { timelineDropdownExpanded = false },
                                                            enabled = false,
                                                        )
                                                    } else {
                                                        availableTimelines.forEach { tl ->
                                                            MemoryFrostedMenuItem(
                                                                text = tl.title,
                                                                onClick = {
                                                                    onAssignTimeline(tl.id)
                                                                    timelineDropdownExpanded = false
                                                                },
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            if (onCreateTimeline != null) {
                                                FrostedGlassPill(
                                                    emphasized = showInlineNewTimeline,
                                                    onClick = { showInlineNewTimeline = !showInlineNewTimeline },
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                                ) {
                                                    Text(
                                                        text = if (showInlineNewTimeline) "取消" else "+ 新建",
                                                        style = MaterialTheme.typography.labelMedium,
                                                    )
                                                }
                                            }
                                        }

                                        AnimatedVisibility(visible = showInlineNewTimeline && onCreateTimeline != null) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                FrostedTextField(
                                                    value = newTimelineTitle,
                                                    onValueChange = { newTimelineTitle = it },
                                                    placeholder = "输入新时间线标题…",
                                                    modifier = Modifier.weight(1f),
                                                )
                                                FrostedGlassPill(
                                                    emphasized = true,
                                                    enabled = newTimelineTitle.isNotBlank(),
                                                    onClick = {
                                                        val trimmed = newTimelineTitle.trim()
                                                        if (trimmed.isNotEmpty()) {
                                                            onCreateTimeline?.invoke(trimmed)
                                                            newTimelineTitle = ""
                                                            showInlineNewTimeline = false
                                                        }
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                                ) {
                                                    Text("加入", style = MaterialTheme.typography.labelMedium)
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Y 轴：关联图谱
                            if (relations.isNotEmpty()) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    color = memoryInnerGlass(isDark, lightAlpha = 0.48f, darkAlpha = 0.06f),
                                    border = BorderStroke(0.6.dp, memoryGlassBorder(isDark)),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = "关联图谱（${relations.size} 条）",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = tokens.accentHighlight,
                                        )
                                        relations.forEach { rel ->
                                            val isOutgoing = currentCardId != null && rel.sourceCardId == currentCardId
                                            val otherId = if (isOutgoing) rel.targetCardId else rel.sourceCardId
                                            val otherCard = relationCards[otherId]
                                            val directionText = if (isOutgoing) "指向" else "来自"

                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(memoryInnerGlass(isDark, lightAlpha = 0.60f, darkAlpha = 0.08f))
                                                    .padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text(
                                                        text = "$directionText · ${relationTypeLabel(rel.relationType)}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = tokens.accentHighlight,
                                                    )
                                                    Text(
                                                        text = "强度 ${"%.2f".format(rel.strength)}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                Text(
                                                    text = otherCard?.content ?: "卡片 ID: $otherId",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                                rel.reason?.takeIf { it.isNotBlank() }?.let { r ->
                                                    Text(
                                                        text = r,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                enabled = content.isNotBlank(),
                onClick = {
                    if (content.isNotBlank()) {
                        onConfirm(
                            content.trim(),
                            category,
                            factKey.trim(),
                            alwaysInject && category == MemoryConstants.CATEGORY_SELF,
                        )
                    }
                },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 11.dp),
            )
        }
    }
}

@Composable
internal fun RevisionHistorySheet(
    visible: Boolean,
    card: MemoryCardEntity?,
    revisions: List<MemoryRevisionEntity>,
    onDismiss: () -> Unit,
) {
    val isDark = LocalDarkMode.current
    val tokens = MaterialTheme.chatUiTokens
    val timeFormat = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }

    FrostedModalSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        title = "修订历史",
        subtitle = card?.let { "当前版本 v${it.revision} · ID ${it.id.take(8)}" },
    ) {
        if (revisions.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("暂无修订历史", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(revisions.reversed(), key = { it.id }) { rev ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = memoryInnerGlass(isDark, lightAlpha = 0.48f, darkAlpha = 0.06f),
                        border = BorderStroke(0.6.dp, memoryGlassBorder(isDark)),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "v${rev.revision} · ${rev.operation}",
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${rev.actor} · ${timeFormat.format(Date(rev.createdAt))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.accentHighlight,
                                )
                            }
                            rev.reason?.takeIf { it.isNotBlank() }?.let { r ->
                                Text(
                                    text = r,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (rev.afterContent != null && rev.afterContent != rev.beforeContent) {
                                Text(
                                    text = rev.afterContent.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis,
                                    lineHeight = 19.sp,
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
internal fun EditUserProfileSheet(
    visible: Boolean,
    initialDraft: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var draft by remember(visible, initialDraft) { mutableStateOf(initialDraft) }
    FrostedModalSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        title = "编辑用户画像",
        subtitle = "精简概览会常驻进入对话与自主唤醒",
    ) {
        FrostedTextField(
            value = draft,
            onValueChange = { draft = it },
            placeholder = "描述用户偏好、生活作息与核心背景…",
            singleLine = false,
            minLines = 5,
            maxLines = 10,
            showClearButton = false,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                onClick = { onSave(draft) },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 11.dp),
            )
        }
    }
}

@Composable
internal fun MemoryImagePreviewOverlay(
    visible: Boolean,
    image: MemoryImageRecallAttachment?,
    onDismiss: () -> Unit,
) {
    FrostedOverlayDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        contentPadding = PaddingValues(16.dp),
    ) {
        image?.let { img ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${if (img.sourceKind == "JOURNAL") "手账" else "聊天"} · ${img.sourceDate}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                FrostedCircleIconButton(
                    icon = HugeIcons.Cancel01,
                    contentDescription = "关闭预览",
                    useLiveBlur = false,
                    size = 30.dp,
                    iconSize = 14.dp,
                    onClick = onDismiss,
                )
            }
            Spacer(Modifier.height(10.dp))
            AsyncImage(
                model = img.fileUri,
                contentDescription = img.description,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(16.dp)),
                contentScale = ContentScale.Fit,
            )
            if (img.description.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = img.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 19.sp,
                )
            }
        }
    }
}

@Composable
internal fun MemoryConfirmOverlay(
    visible: Boolean,
    title: String,
    message: String,
    confirmText: String,
    destructive: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    FrostedOverlayDialog(
        visible = visible,
        onDismissRequest = onDismiss,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            lineHeight = 21.sp,
        )
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FrostedGlassButton(
                text = "取消",
                tone = FrostedButtonTone.Neutral,
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 10.dp),
            )
            FrostedGlassButton(
                text = confirmText,
                tone = if (destructive) FrostedButtonTone.Destructive else FrostedButtonTone.Accent,
                onClick = onConfirm,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 10.dp),
            )
        }
    }
}
