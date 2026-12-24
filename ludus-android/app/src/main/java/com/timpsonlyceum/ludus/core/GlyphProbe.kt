package com.timpsonlyceum.ludus.core

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** DEBUG (LUDUS_GLYPHPROBE): the symbol glyphs the games set in text, big, beside iOS's same probe. */
@Composable
fun GlyphProbe() {
    val rows = listOf(
        "rounded 26" to luFont(26f),
        "rounded 14" to luFont(14f),
        "sys 26 bold" to sysFont(26f, FontWeight.Bold),
    )
    Column(Modifier.fillMaxSize().background(Color(0xFF202040)).padding(top = 120.dp, start = 16.dp)) {
        for ((label, st) in rows) {
            LuText(label, luFont(12f), Color.White)
            LuText("→ ← ↑ ↓ ✗ ✕ ✓ ×", st, Color.White)
            LuText("♭ ♯ ♪ ♫ ♪♫ E♭ F♯ B♭", st, Color.White)
        }
    }
}
