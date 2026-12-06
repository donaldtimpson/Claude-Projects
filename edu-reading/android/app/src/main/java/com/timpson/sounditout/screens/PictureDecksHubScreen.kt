package com.timpson.sounditout.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.core.ReadingContent
import com.timpson.sounditout.core.Settings
import com.timpson.sounditout.nav.Route
import com.timpson.sounditout.ui.BackChevron
import com.timpson.sounditout.ui.LocalNav
import com.timpson.sounditout.ui.LocalSettings
import com.timpson.sounditout.ui.Pictures
import com.timpson.sounditout.ui.plainButton
import com.timpson.sounditout.ui.theme.AppGround
import com.timpson.sounditout.ui.theme.Skin
import com.timpson.sounditout.ui.theme.andika
import com.timpson.sounditout.ui.theme.hex
import com.timpson.sounditout.ui.theme.mixed
import com.timpson.sounditout.ui.theme.systemSize

// Port of Views/DeckStyle.swift: DeckStyle and PictureDecksHub.

/** One colour per deck, so a child knows where they are without reading the name —
 *  which is the only wayfinding available to someone who cannot yet read. */
object DeckStyle {
    private val colours: Map<String, Long> = mapOf(
        "Pets & Farm" to 0xC98A3E, "Wild Animals" to 0x9A7B4F,
        "Sea & Pond" to 0x3E8FA8, "Bugs & Little Ones" to 0x7FA05A,
        "Fruits & Veggies" to 0xD9646E, "Food & Drink" to 0xD98A4E,
        "At Home" to 0x8A7BB5, "Bath & Bedtime" to 0x6C8FC7,
        "In the Kitchen" to 0x5E9B8A, "Things That Go" to 0x4E7FBF,
        "Sky & Weather" to 0x5FA3D9, "Out in the Wild" to 0x6FA368,
        "Places We Go" to 0xB07BA8, "Toys & Play" to 0xE0724E,
        "Family & Helpers" to 0xC77CB0, "My Body" to 0xD9806E,
        "Feelings" to 0xE0A038, "Clothes" to 0x9B7BC7,
        "Doing Things" to 0x4FA08C,
    )

    fun accent(deck: String?): Color = hex(colours[deck ?: ""] ?: 0xD9646E)

    /** A single representative emoji per deck, for the hub. Chosen from what the
     *  deck actually contains rather than invented. */
    val icon: Map<String, String> = mapOf(
        "Pets & Farm" to "🐄", "Wild Animals" to "🦁", "Sea & Pond" to "🐟",
        "Bugs & Little Ones" to "🐝", "Fruits & Veggies" to "🍎", "Food & Drink" to "🍞",
        "At Home" to "🛋️", "Bath & Bedtime" to "🛁", "In the Kitchen" to "🥄",
        "Things That Go" to "🚒", "Sky & Weather" to "☀️", "Out in the Wild" to "🌳",
        "Places We Go" to "🏰", "Toys & Play" to "🧸", "Family & Helpers" to "👩‍👧",
        "My Body" to "👂", "Feelings" to "😀", "Clothes" to "👕", "Doing Things" to "🏃",
    )
}

/** The picture decks, as a grid. Small decks a child can finish, rather than two of
 *  several hundred cards that simply never end. */
@Composable
fun PictureDecksHubScreen() {
    val settings = LocalSettings.current
    val nav = LocalNav.current
    val c = ReadingContent.shared
    val style = settings.pictureStyle
    val counts = remember(style) { c.pictureCategories.associateWith { cardCount(c, it, style) } }

    Box(Modifier.fillMaxSize()) {
        AppGround()
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            // The iOS inline navigation bar: back on the left, the title centred.
            Box(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 6.dp)) {
                BackChevron(Modifier.align(Alignment.CenterStart))
                Text(
                    "Look and Say",
                    style = andika(17, bold = true), color = Skin.live.onSky,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(150.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Mix: a short session from every deck, freshest words first. One
                // endless deck of all ~300 words could never be finished; twenty
                // cards can, and it is never the same twenty twice.
                item(span = { GridItemSpan(maxLineSpan) }) {
                    val tint = Skin.live.accent
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp)
                            .plainButton("Mix") { nav.go(Route.PictureWords(mix = true)) }
                            .clip(RoundedCornerShape(18.dp))
                            .background(Skin.current.tileFill.mixed(tint, 0.12))
                            .border(1.5.dp, tint.mixed(Skin.live.card, 0.45), RoundedCornerShape(18.dp))
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("🎲", style = systemSize(40f))
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Mix", style = andika(19, bold = true), color = Skin.live.cardInk)
                            Text("A little of everything", style = andika(12), color = Skin.live.cardInkSoft)
                        }
                        Spacer(Modifier.weight(1f))
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            for (e in listOf("🐄", "🍎", "🚒", "😀")) Text(e, style = systemSize(24f))
                        }
                    }
                }
                items(c.pictureCategories) { deck ->
                    val tint = DeckStyle.accent(deck)
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .plainButton(deck) { nav.go(Route.PictureWords(deck = deck)) }
                            .clip(RoundedCornerShape(18.dp))
                            .background(Skin.current.tileFill.mixed(tint, 0.10))
                            .border(1.5.dp, tint.mixed(Skin.live.card, 0.45), RoundedCornerShape(18.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(DeckStyle.icon[deck] ?: "🔹", style = systemSize(40f))
                        Text(deck, style = andika(17, bold = true), color = Skin.live.cardInk)
                        Text("${counts[deck] ?: 0} cards", style = andika(12), color = Skin.live.cardInkSoft)
                    }
                }
            }
        }
    }
}

private fun cardCount(c: ReadingContent, deck: String, style: Settings.PictureStyle): Int =
    c.words(inDeck = deck).sumOf { p ->
        var n = 0
        if (style != Settings.PictureStyle.DRAWINGS) n += Pictures.photoCount(p.word)
        if (style != Settings.PictureStyle.PHOTOS) n += p.images.size
        n
    }
