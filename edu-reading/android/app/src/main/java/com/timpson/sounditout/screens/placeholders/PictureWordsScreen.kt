package com.timpson.sounditout.screens

import androidx.compose.runtime.Composable

// PLACEHOLDER — not ported yet.
// Port of PictureWordsView (+ MixMemory) (Views/PictureWordsView.swift). Replace this file with the real implementation in
// screens/PictureWordsScreen.kt (same package, same signature) and delete this one.
// 
@Composable
fun PictureWordsScreen(deck: String? = null, mix: Boolean = false, mixSize: Int = 20) {
    PlaceholderScreen(
        function = "PictureWordsScreen",
        swift = "PictureWordsView (+ MixMemory)",
        file = "Views/PictureWordsView.swift",
        args = "deck: String? = null, mix: Boolean = false, mixSize: Int = 20" + "  [" + listOf<Any?>(deck, mix, mixSize).joinToString() + "]",
    )
}
