package com.timpson.sounditout.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.ui.theme.systemSize

// Port of StickerBoard (SessionView.swift) — Home and World show it too, so it's core.

/** The sticker board: every sticker kept, scattered a little so it reads as a
 *  board a child has stuck things on rather than a grid. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StickerBoard(stickers: List<String>, modifier: Modifier = Modifier, size: Float = 34f) {
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp, androidx.compose.ui.Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        stickers.forEachIndexed { i, s ->
            Text(s, style = systemSize(size), modifier = Modifier.rotate(((i * 37) % 30 - 15).toFloat()))
        }
    }
}
