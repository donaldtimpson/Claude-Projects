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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timpson.sounditout.draw.DrawArt
import com.timpson.sounditout.draw.DrawLibrary
import com.timpson.sounditout.draw.example

// DEBUG (`screen drawsheet`, SoundItOutApp.swift): every DrawLibrary example at once.
@Composable
fun DrawSheetScreen() {
    val all = remember { DrawLibrary.all.map { it.name to DrawLibrary.example(it) } }
    LazyVerticalGrid(
        GridCells.Fixed(4),
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeArea),
        contentPadding = PaddingValues(4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(all, key = { it.first }) { (name, ex) ->
            Column(Modifier.background(Color.White), horizontalAlignment = Alignment.CenterHorizontally) {
                DrawArt(ex)
                Text(name, fontSize = 9.sp)
            }
        }
    }
}
