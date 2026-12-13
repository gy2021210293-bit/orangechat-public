package me.rerere.rikkahub.ui.theme

import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import kotlinx.coroutines.launch
import me.rerere.rikkahub.ui.components.ui.FROSTED_LIGHT_MODAL_ALPHA
import me.rerere.rikkahub.ui.components.ui.FrostedGlassCard
import me.rerere.rikkahub.ui.components.ui.crystalGlassInnerLight
import me.rerere.rikkahub.ui.components.ui.crystalGlassOuterRim
import me.rerere.rikkahub.ui.components.ui.crystalGlassSheen
import java.util.function.Consumer

internal val LocalChatCrystalGlass = compositionLocalOf { false }

@Composable
internal fun chatCrystalGlassLight(
    withSheen: Boolean = false,
    delicate: Boolean = false,
): Modifier {
    if (!LocalChatCrystalGlass.current) return Modifier
    val colors = MaterialTheme.colorScheme
    val sheen = if (withSheen) Modifier.crystalGlassSheen(scale = if (delicate) 0.06f else 0.12f) else Modifier
    return sheen.crystalGlassInnerLight(
        accent = colors.primary,
        shadowTint = lerp(colors.onSurface, colors.primary, 0.22f),
        delicate = delicate,
    )
}

@Composable
internal fun ChatToolCardSurface(
    shape: Shape,
    color: Color,
    modifier: Modifier = Modifier,
    border: BorderStroke? = null,
    useCrystalGlass: Boolean = true,
    content: @Composable () -> Unit,
) {
    if (useCrystalGlass && LocalChatCrystalGlass.current) {
        FrostedGlassCard(modifier = modifier, shape = shape, useLiveBlur = false) { content() }
    } else {
        Surface(modifier = modifier, shape = shape, color = color, border = border, content = content)
    }
}

@Composable
fun ChatFrostedCardSurface(
    shape: Shape,
    color: Color,
    modifier: Modifier = Modifier,
    useFullCrystalSurface: Boolean = false,
    content: @Composable () -> Unit,
) {
    if (useFullCrystalSurface && LocalChatCrystalGlass.current) {
        FrostedGlassCard(modifier = modifier, shape = shape, useLiveBlur = false) { content() }
        return
    }
    val tokens = MaterialTheme.chatUiTokens
    Surface(
        modifier = modifier.wallpaperFrostedSurface(
            shape = shape,
            tintColor = color.copy(alpha = color.alpha.coerceAtMost(0.48f)),
            borderBrush = tokens.glassBorderBrush,
            shadowColor = tokens.glassShadowColor,
            borderWidth = 0.75.dp,
            shadowElevation = 2.dp,
        ),
        shape = shape,
        color = Color.Transparent,
        contentColor = contentColorFor(color),
        content = content,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatFrostedBottomSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState,
    sheetGesturesEnabled: Boolean = true,
    dragHandle: @Composable (() -> Unit)? = { BottomSheetDefaults.DragHandle() },
    useFullCrystalSurface: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val blurEnabled = rememberChatWindowBlurEnabled()
    val colors = MaterialTheme.colorScheme
    val crystal = LocalChatCrystalGlass.current
    val fullCrystal = crystal && useFullCrystalSurface
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        sheetGesturesEnabled = sheetGesturesEnabled,
        shape = if (fullCrystal) RectangleShape else BottomSheetDefaults.ExpandedShape,
        dragHandle = if (fullCrystal) null else dragHandle,
        contentWindowInsets = {
            if (fullCrystal) WindowInsets(0, 0, 0, 0) else BottomSheetDefaults.modalWindowInsets
        },
        containerColor = when {
            fullCrystal -> Color.Transparent
            crystal -> colors.surfaceContainerLow.copy(alpha = if (blurEnabled) FROSTED_LIGHT_MODAL_ALPHA else 1f)
            blurEnabled -> colors.surfaceContainerLow.copy(alpha = 0.68f)
            else -> BottomSheetDefaults.ContainerColor
        },
        contentColor = colors.onSurface,
        scrimColor = colors.scrim.copy(alpha = if (blurEnabled) 0.14f else 0.32f),
    ) {
        if (blurEnabled) EnableChatWindowBlur()
        val columnScope = this
        CompositionLocalProvider(LocalWallpaperBlurBackdrop provides null) {
            if (fullCrystal) {
                FrostedGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = BottomSheetDefaults.ExpandedShape,
                    surfaceAlpha = if (blurEnabled) FROSTED_LIGHT_MODAL_ALPHA else 0.96f,
                    useLiveBlur = false,
                ) {
                    Column(Modifier.fillMaxWidth().windowInsetsPadding(BottomSheetDefaults.modalWindowInsets)) {
                        if (dragHandle != null) {
                            val dismissSheet: () -> Unit = {
                                scope.launch {
                                    sheetState.hide()
                                    if (!sheetState.isVisible) onDismissRequest()
                                }
                            }
                            Box(
                                Modifier.align(Alignment.CenterHorizontally)
                                    .clickable {
                                        when (sheetState.currentValue) {
                                            SheetValue.Expanded -> dismissSheet()
                                            SheetValue.PartiallyExpanded -> scope.launch { sheetState.expand() }
                                            SheetValue.Hidden -> scope.launch { sheetState.show() }
                                        }
                                    }.semantics {
                                        if (sheetGesturesEnabled) {
                                            dismiss {
                                                dismissSheet()
                                                true
                                            }
                                            if (sheetState.currentValue == SheetValue.PartiallyExpanded) {
                                                expand {
                                                    scope.launch { sheetState.expand() }
                                                    true
                                                }
                                            } else if (sheetState.hasPartiallyExpandedState) {
                                                collapse {
                                                    scope.launch { sheetState.partialExpand() }
                                                    true
                                                }
                                            }
                                        }
                                    },
                            ) { dragHandle() }
                        }
                        content()
                    }
                }
            } else if (crystal) {
                Column(Modifier.fillMaxWidth().then(chatCrystalGlassLight()), content = content)
            } else {
                content(columnScope)
            }
        }
    }
}

@Composable
fun ChatFrostedAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable (() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    frosted: Boolean = true,
) {
    val blurEnabled = frosted && rememberChatWindowBlurEnabled()
    val crystal = frosted && LocalChatCrystalGlass.current
    val shape = AlertDialogDefaults.shape
    val containerColor = when {
        crystal -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = if (blurEnabled) 0.78f else 1f)
        blurEnabled -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)
        else -> AlertDialogDefaults.containerColor
    }
    AlertDialog(
        onDismissRequest = onDismissRequest,
        modifier = if (crystal) {
            Modifier.crystalGlassOuterRim(shape)
                .clip(shape)
                .background(containerColor)
                .then(chatCrystalGlassLight())
        } else Modifier,
        confirmButton = {
            if (blurEnabled) EnableChatWindowBlur()
            confirmButton()
        },
        dismissButton = dismissButton,
        icon = icon,
        title = title,
        text = text,
        shape = shape,
        containerColor = if (crystal) Color.Transparent else containerColor,
    )
}

@Composable
internal fun rememberChatWindowBlurEnabled(): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(WindowManager::class.java) }
    var enabled by remember(manager) { mutableStateOf(manager.isCrossWindowBlurEnabled) }
    DisposableEffect(manager) {
        val listener = Consumer<Boolean> { enabled = it }
        manager.addCrossWindowBlurEnabledListener(listener)
        onDispose { manager.removeCrossWindowBlurEnabledListener(listener) }
    }
    return enabled
}

@Composable
internal fun EnableChatWindowBlur() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val view = LocalView.current
    val radius = with(LocalDensity.current) { 18.dp.roundToPx() }
    DisposableEffect(view, radius) {
        var parent = view.parent
        while (parent != null && parent !is DialogWindowProvider) parent = parent.parent
        val window = (parent as? DialogWindowProvider)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        if (window != null) {
            window.attributes = window.attributes.apply { blurBehindRadius = radius }
        }
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND) }
    }
}
