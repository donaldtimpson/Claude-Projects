package com.timpson.sounditout.screens

import androidx.compose.runtime.Composable

// PLACEHOLDER — not ported yet.
// Port of SoundGameView (Views/SoundGameView.swift). Replace this file with the real implementation in
// screens/SoundGameScreen.kt (same package, same signature) and delete this one.
// Sound Hunt (BLEND) / First Sound (FIRST).
@Composable
fun SoundGameScreen(mode: SoundGameMode, only: List<String>? = null) {
    PlaceholderScreen(
        function = "SoundGameScreen",
        swift = "SoundGameView",
        file = "Views/SoundGameView.swift",
        args = "mode: SoundGameMode, only: List<String>? = null" + "  [" + listOf<Any?>(mode, only).joinToString() + "]",
    )
}
