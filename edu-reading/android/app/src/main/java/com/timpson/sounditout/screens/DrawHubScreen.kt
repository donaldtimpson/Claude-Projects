package com.timpson.sounditout.screens

import com.timpson.sounditout.ui.safeArea
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.core.DrawingStore
import com.timpson.sounditout.core.Voice
import com.timpson.sounditout.draw.DrawArt
import com.timpson.sounditout.draw.DrawLibrary
import com.timpson.sounditout.draw.example
import com.timpson.sounditout.nav.Route
import com.timpson.sounditout.ui.BackChevron
import com.timpson.sounditout.ui.LocalNav
import com.timpson.sounditout.ui.LocalProgress
import com.timpson.sounditout.ui.plainButton
import com.timpson.sounditout.ui.theme.AppGround
import com.timpson.sounditout.ui.theme.Phonics
import com.timpson.sounditout.ui.theme.Skin
import com.timpson.sounditout.ui.theme.andika
import com.timpson.sounditout.ui.theme.hex
import com.timpson.sounditout.ui.theme.softShadow
import com.timpson.sounditout.ui.theme.systemSize

// Port of DrawStudio.swift's DrawHub: a blank page, the fridge, and every picture.
@Composable
fun DrawHubScreen() {
    val progress = LocalProgress.current
    val nav = LocalNav.current
    val store = DrawingStore.shared
    var greeted by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        store.load(progress.profileID)
        if (!greeted) { greeted = true; Voice.say("What shall we draw?") }
    }
    val examples = remember { DrawLibrary.all.map { it to DrawLibrary.example(it) } }

    Box(Modifier.fillMaxSize()) {
        AppGround()
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeArea)) {
            val cols = if (maxWidth > 900.dp) 6 else if (maxWidth > 600.dp) 4 else 3
            LazyVerticalGrid(
                GridCells.Fixed(cols),
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 64.dp, bottom = 30.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(Modifier.padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        HubTile("Blank page", Modifier.plainButton { nav.go(Route.FreeDraw) }) {
                            Text("📄", style = systemSize(46f))
                        }
                        HubTile("My drawings", Modifier.plainButton { nav.go(Route.Gallery) }) {
                            val d = store.drawings.firstOrNull()
                            if (d != null) DrawArt(d, Modifier.padding(6.dp), scenery = true)
                            else Text("🖼️", style = systemSize(46f))
                        }
                    }
                }
                items(examples, key = { it.first.name }) { (p, ex) ->
                    Box(
                        Modifier
                            .softShadow(Color.Black.copy(alpha = 0.05f), 5.dp, 3.dp, 20.dp)
                            .background(Skin.live.card, RoundedCornerShape(20.dp))
                            .plainButton("Draw ${DrawLibrary.withArticle(p.name)}") {
                                nav.go(Route.GuidedDraw(p.name, chain = true))
                            },
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            DrawArt(ex, Modifier.fillMaxWidth().padding(8.dp))
                            Phonics(p.name, 15f)
                        }
                        if (p.name in progress.drawings) {
                            Text("⭐️", style = systemSize(20f), modifier = Modifier.align(Alignment.TopEnd).padding(8.dp))
                        }
                    }
                }
            }
            BackChevron(Modifier.align(Alignment.TopStart).padding(start = 10.dp, top = 6.dp))
        }
    }
}

@Composable
private fun RowScope.HubTile(caption: String, modifier: Modifier, art: @Composable () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier.weight(1f).heightIn(min = 130.dp)
            .background(hex(0xE0724E).copy(alpha = 0.12f), shape)
            .border(1.5.dp, hex(0xE0724E).copy(alpha = 0.4f), shape),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    ) {
        Box(Modifier.height(86.dp), contentAlignment = Alignment.Center) { art() }
        Text(caption, style = andika(16, bold = true), color = Skin.live.cardInk)
    }
}
