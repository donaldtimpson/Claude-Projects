package com.timpson.sounditout.screens

import androidx.compose.runtime.Composable

// PLACEHOLDER — not ported yet.
// Port of SpellView (Views/SpellView.swift). Replace this file with the real implementation in
// screens/SpellScreen.kt (same package, same signature) and delete this one.
// Build a Word.
@Composable
fun SpellScreen(level: String? = null) {
    PlaceholderScreen(
        function = "SpellScreen",
        swift = "SpellView",
        file = "Views/SpellView.swift",
        args = "level: String? = null" + "  [" + listOf<Any?>(level).joinToString() + "]",
    )
}
