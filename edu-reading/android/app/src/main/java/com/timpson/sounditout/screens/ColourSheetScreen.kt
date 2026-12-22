package com.timpson.sounditout.screens

import com.timpson.sounditout.ui.safeArea
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.core.ReadingContent
import com.timpson.sounditout.ui.AnyShapeProxy
import com.timpson.sounditout.ui.Swatch
import com.timpson.sounditout.ui.hexString
import com.timpson.sounditout.ui.theme.Skin
import com.timpson.sounditout.ui.theme.Theme
import com.timpson.sounditout.ui.theme.andika

// Port of ColourSheet (Views/IdeaDecks.swift, DEBUG). Every colour at once. Looking
// at one card at a time is how "peach" and "brown" both survived three passes.
@Composable
fun ColourSheetScreen() {
    val c = ReadingContent.shared
    LazyVerticalGrid(
        columns = GridCells.Adaptive(88.dp),
        modifier = Modifier.fillMaxSize().background(Skin.live.card).windowInsetsPadding(WindowInsets.safeArea),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(c.colors, key = { it.word }) { s ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Swatch(AnyShapeProxy("circle"), hexString(s.hex), 70.dp)
                Text(s.word, style = andika(12), color = Theme.inkSoft)
            }
        }
    }
}
