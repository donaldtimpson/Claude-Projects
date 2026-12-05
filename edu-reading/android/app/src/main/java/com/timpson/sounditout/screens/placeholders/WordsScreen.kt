package com.timpson.sounditout.screens

import androidx.compose.runtime.Composable

// PLACEHOLDER — not ported yet.
// Port of WordsView (Views/WordsView.swift). Replace this file with the real implementation in
// screens/WordsScreen.kt (same package, same signature) and delete this one.
// 
@Composable
fun WordsScreen(level: String? = null, allowed: List<String>? = null) {
    PlaceholderScreen(
        function = "WordsScreen",
        swift = "WordsView",
        file = "Views/WordsView.swift",
        args = "level: String? = null, allowed: List<String>? = null" + "  [" + listOf<Any?>(level, allowed).joinToString() + "]",
    )
}
