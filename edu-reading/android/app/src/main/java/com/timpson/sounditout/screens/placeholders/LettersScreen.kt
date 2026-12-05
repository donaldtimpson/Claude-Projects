package com.timpson.sounditout.screens

import androidx.compose.runtime.Composable

// PLACEHOLDER — not ported yet.
// Port of LettersView (Views/LettersView.swift). Replace this file with the real implementation in
// screens/LettersScreen.kt (same package, same signature) and delete this one.
// Needs CardStack.swift (CardStack, Dots, DeckScreen, AdaptiveCard…) ported first.
@Composable
fun LettersScreen(start: Int = 0, only: List<String>? = null) {
    PlaceholderScreen(
        function = "LettersScreen",
        swift = "LettersView",
        file = "Views/LettersView.swift",
        args = "start: Int = 0, only: List<String>? = null" + "  [" + listOf<Any?>(start, only).joinToString() + "]",
    )
}
