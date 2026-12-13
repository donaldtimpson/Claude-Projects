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
//       when full) · LUDUS_VILLA_W×_H=<pt> (cover, default 358 × 270 as the album page) · LUDUS_VILLA_POKE=<id> (lifted)
//       · LUDUS_VILLA_STILL=1 (a grid cover: parts at rest) · LUDUS_REDUCE_MOTION=1
//   --es LUDUS_VILLA thumbs   every card picture of every room
//   --es LUDUS_VILLA cards    the 58 drawings the album's cards show (`t:` art), in cards.json order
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
            "cards" -> CardThumbs()
            "covers" -> Covers()
            else -> villaWings.firstOrNull { it.id == what }?.let { OneRoom(it) }
        }
    }
}

@Composable
private fun OneRoom(wing: VillaWing) {
    val fill = LudusDebug.double("LUDUS_VILLA_FILL") ?: 1.0
    val gild = LudusDebug.env("LUDUS_VILLA_GILD")?.let { it == "1" } ?: (fill >= 1.0)
    val coverH = (LudusDebug.double("LUDUS_VILLA_H") ?: 270.0).toFloat()
    val coverW = (LudusDebug.double("LUDUS_VILLA_W") ?: 358.0).toFloat()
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

/** The drawings used as card pictures, in cards.json order (6 a row, on a card-blue ground). */
private val cardArt = listOf(
    "cnt_mosaic", "cnt_abacus", "cnt_pebbles", "cnt_chest", "cnt_scale", "cnt_groma", "cnt_archimedes", "har_map",
    "har_lighthouse", "har_ship", "har_dolphin", "har_anchor", "har_nets", "lib_homer", "lib_virgil", "lib_shelf",
    "lib_tablet", "lib_desk", "lib_lamp", "lib_couch", "pal_maze", "pal_board", "pal_tali", "pal_horse", "pal_discus",
    "pal_dummy", "pal_weights", "pal_sand", "wrk_anvil", "wrk_glass", "wrk_screw", "wrk_steam", "wrk_clock", "wrk_wheel",
    "coin_wolf", "coin_janus", "coin_caesar", "coin_augustus", "coin_nero", "coin_trajan", "coin_hadrian",
    "coin_constantine", "tab_masks", "kit_oven", "kit_honey", "kit_amphorae", "kit_quern", "kit_hearth", "kit_table",
    "kit_garum", "ode_drum", "ode_lyre", "ode_pipes", "ode_organ", "ode_cornu", "ode_masks", "ode_cymbals", "ode_aulos",
)

@Composable
private fun CardThumbs() {
    Column(Modifier.fillMaxSize().padding(horizontal = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        cardArt.chunked(6).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { id ->
                    Box(Modifier.size(62.dp).background(hex(0x3d6a95)), contentAlignment = Alignment.Center) {
                        wingThumb(id, Modifier.size((62f * 0.81f).dp))   // as large as on a card at the reveal
                    }
                }
            }
        }
    }
}
