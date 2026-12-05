package com.timpson.sounditout.screens

import androidx.compose.runtime.Composable

// PLACEHOLDER — not ported yet.
// Port of LetterSoundView (Views/LetterSoundView.swift). Replace this file with the real implementation in
// screens/LetterSoundScreen.kt (same package, same signature) and delete this one.
// 
@Composable
fun LetterSoundScreen(only: List<String>? = null, known: List<String> = emptyList()) {
    PlaceholderScreen(
        function = "LetterSoundScreen",
        swift = "LetterSoundView",
        file = "Views/LetterSoundView.swift",
        args = "only: List<String>? = null, known: List<String> = emptyList()" + "  [" + listOf<Any?>(only, known).joinToString() + "]",
    )
}
