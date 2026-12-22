package com.timpson.sounditout.screens

import com.timpson.sounditout.ui.safeArea
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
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
import com.timpson.sounditout.ui.theme.Skin
import com.timpson.sounditout.ui.theme.Theme
import com.timpson.sounditout.ui.theme.andika
import com.timpson.sounditout.ui.theme.hex

// Port of ShapeSheet (Views/IdeaDecks.swift, DEBUG). Every shape at once, so the
// whole set can be checked in one look rather than paged through.
@Composable
fun ShapeSheetScreen() {
    val c = ReadingContent.shared
    LazyVerticalGrid(
        columns = GridCells.Adaptive(88.dp),
        modifier = Modifier.fillMaxSize().background(Skin.live.card).windowInsetsPadding(WindowInsets.safeArea),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(c.shapes, key = { it.word }) { sh ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.size(70.dp).background(hex(0x2F6FD0), AnyShapeProxy(sh.word)))
                Text(sh.word, style = andika(12), color = Theme.inkSoft)
            }
        }
    }
}
