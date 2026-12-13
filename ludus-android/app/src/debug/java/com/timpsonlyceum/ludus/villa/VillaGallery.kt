package com.timpsonlyceum.ludus.villa

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.luFont
import kotlinx.coroutines.delay

// MARK: - DEBUG: the Villa gallery (not in release builds)
//
//   am start -n com.timpsonlyceum.ludus/.villa.VillaGalleryActivity --es LUDUS_VILLA <wing>
//       one room (as an album page's cover frame) with its card pictures below.
//       LUDUS_VILLA_FILL=0…1 (furnished share, default 1) · LUDUS_VILLA_GILD=0|1 (default: gilded
//       when full) · LUDUS_VILLA_H=<pt> (cover height, default 283) · LUDUS_VILLA_POKE=<id> (lifted)
//       · LUDUS_VILLA_STILL=1 (a grid cover: parts at rest) · LUDUS_REDUCE_MOTION=1
//   --es LUDUS_VILLA thumbs   every card picture of every room
//   --es LUDUS_VILLA covers   the eight covers as the album grid shows them (still)

class VillaGalleryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LudusDebug.load(intent)
        setContent { VillaGallery(LudusDebug.env("LUDUS_VILLA") ?: "library") }
    }
}

private val bg = hex(0x6b1d14)

@Composable
private fun VillaGallery(what: String) {
    Box(Modifier.fillMaxSize().background(bg).padding(top = 40.dp)) {
        when (what) {
            "thumbs" -> AllThumbs()
            "covers" -> Covers()
            else -> villaWings.firstOrNull { it.id == what }?.let { OneRoom(it) }
        }
    }
}

@Composable
private fun OneRoom(wing: VillaWing) {
    val fill = LudusDebug.double("LUDUS_VILLA_FILL") ?: 1.0
    val gild = LudusDebug.env("LUDUS_VILLA_GILD")?.let { it == "1" } ?: (fill >= 1.0)
    val coverH = (LudusDebug.double("LUDUS_VILLA_H") ?: 272.0).toFloat()
    val coverW = (LudusDebug.double("LUDUS_VILLA_W") ?: 359.0).toFloat()
    val still = LudusDebug.has("LUDUS_VILLA_STILL")
    var poke by remember { mutableStateOf<String?>(LudusDebug.env("LUDUS_VILLA_POKE")) }
    var log by remember { mutableStateOf("") }
    LaunchedEffect(poke) { if (poke != null) { delay(500); if (!LudusDebug.has("LUDUS_VILLA_POKE")) poke = null } }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(coverW.dp, coverH.dp).clip(RoundedCornerShape(4.dp))) {
            CompositionLocalProvider(LocalCoverStill provides still) {
                wingRoom(wing, WingState(wing.furnished(fill), poke = poke, onTap = { poke = it; log = "tapped $it"; LudusDebug.log("[Villa] tap $it") }), gilded = gild)
            }
        }
        LuText("${wing.name} · ${wing.furnished(fill).size}/${wing.furnishings.size} $log", luFont(13f), Fr.parchment)
        val items = wing.furnishings
        items.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { item -> ThumbTile(item.id) }
            }
        }
    }
}

@Composable
private fun ThumbTile(id: String, size: Float = 84f) {
    Box(Modifier.size(size.dp).clip(RoundedCornerShape(8.dp)).background(Fr.parchment), contentAlignment = Alignment.Center) {
        wingThumb(id, Modifier.size((size * 0.94f).dp))
    }
}

@Composable
private fun AllThumbs() {
    Column(Modifier.fillMaxSize().padding(horizontal = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        villaWings.forEach { wing ->
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                wing.furnishings.forEach { ThumbTile(it.id, 42f) }
            }
        }
    }
}

@Composable
private fun Covers() {
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        villaWings.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { wing ->
                    Box(Modifier.size(180.dp, 140.dp).clip(RoundedCornerShape(10.dp))) {
                        CompositionLocalProvider(LocalCoverStill provides true) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                                Box(Modifier.size(180.dp, (180f * 450 / 400).dp)) {
                                    wingRoom(wing, WingState(wing.furnished(1.0)), gilded = true)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
