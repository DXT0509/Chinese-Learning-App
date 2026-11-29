package com.example.chineselearningapp.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Shared learning companion using LocalMascot. */
@Composable
fun MascotChatBar(message: String, modifier: Modifier = Modifier) {
    MascotBubble(message = message, modifier = modifier)
}
