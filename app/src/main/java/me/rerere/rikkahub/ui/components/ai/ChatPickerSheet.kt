package me.rerere.rikkahub.ui.components.ai

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import me.rerere.rikkahub.ui.theme.ChatFrostedBottomSheet
import me.rerere.rikkahub.ui.theme.LocalChatCrystalGlass

private val LocalInPagePickerSheet = compositionLocalOf { false }

internal val isInPageChatPicker: Boolean
    @Composable get() = LocalInPagePickerSheet.current

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChatPickerSheet(
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ChatFrostedBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        useFullCrystalSurface = true,
    ) {
        CompositionLocalProvider(LocalInPagePickerSheet provides LocalChatCrystalGlass.current) {
            content {
                scope.launch {
                    sheetState.hide()
                    onDismissRequest()
                }
            }
        }
    }
}
