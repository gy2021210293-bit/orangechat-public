package me.rerere.rikkahub.ui.pages.studio

import androidx.compose.runtime.Composable

@Composable
fun StudioPage(radio: Boolean, conversationId: String) {
    if (radio) {
        RadioStudioPage(conversationId = conversationId)
    } else {
        MelodyStudioPage(conversationId = conversationId)
    }
}
