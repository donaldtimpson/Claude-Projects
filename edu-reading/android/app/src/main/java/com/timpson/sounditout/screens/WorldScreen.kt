package com.timpson.sounditout.screens

import com.timpson.sounditout.ui.noLoneLastWord
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.core.Awards
import com.timpson.sounditout.core.DrawingStore
import com.timpson.sounditout.core.ReadingContent
import com.timpson.sounditout.core.Voice
import com.timpson.sounditout.core.World
import com.timpson.sounditout.draw.DrawArt
import com.timpson.sounditout.nav.Route
import com.timpson.sounditout.ui.LocalNav
import com.timpson.sounditout.ui.LocalProfiles
import com.timpson.sounditout.ui.LocalProgress
import com.timpson.sounditout.ui.StickerBoard
import com.timpson.sounditout.ui.plainButton
import com.timpson.sounditout.ui.theme.Phonics
import com.timpson.sounditout.ui.theme.Skin
import com.timpson.sounditout.ui.theme.WorldGround
import com.timpson.sounditout.ui.theme.andika
import com.timpson.sounditout.ui.theme.hex
import com.timpson.sounditout.ui.theme.kerning
import com.timpson.sounditout.ui.theme.softShadow
import com.timpson.sounditout.ui.theme.systemSize

// Port of WorldView (Views/WorldView.swift).
// One screen, three sections: what you have read, what you have won, and where you
// can go. The old version had a places tab that only changed the sky on that one
// screen — decoration wearing a progress bar's clothes. Worlds now apply to the
// whole app, so choosing one is actually moving somewhere.
@Composable
fun WorldScreen() {
    val progress = LocalProgress.current
    val profiles = LocalProfiles.current
    val nav = LocalNav.current
    val c = ReadingContent.shared
    val drawStore = DrawingStore.shared
    LaunchedEffect(progress.profileID) { drawStore.load(progress.profileID) }

    TitledPage(
        title = profiles.current?.let { "${it.face} ${it.name}" } ?: "My World",
        ground = { WorldGround() },
        titleColor = Skin.live.onSky,
    ) {
        Column(
            Modifier.fillMaxSize().barScroll().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(26.dp),
        ) {
            WorldSection("WHERE I CAN GO", "${progress.worlds.size} of ${World.all.size}") {
                // Choosing a world changes the WHOLE app, which is the point. A
                // wrapping grid so the set can grow past what one row holds.
                AdaptiveCells(World.all, min = 92.dp, spacing = 12.dp, rowSpacing = 10.dp) { w ->
                    val open = progress.opened(w)
                    val here = Skin.live.world.id == w.id
                    val shape = RoundedCornerShape(12.dp)
                    Column(
                        Modifier.fillMaxWidth()
                            .plainButton(w.name) {
                                if (!open) return@plainButton
                                Skin.live.set(w, animated = true)
                                // This world is now this child's — it comes back with
                                // their card next time they play.
                                profiles.setWorld(w.id)
                            }
                            .clip(shape)
                            .background(if (here) Skin.live.card else Color.Transparent)
                            .roundStroke(if (here) Skin.live.accent else Color.Transparent, 2.dp, 12.dp)
                            .padding(vertical = 9.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            w.face, style = systemSize(42f),
                            modifier = Modifier.desaturated(!open).alpha(if (open) 1f else 0.3f),
                        )
                        Text(w.name, style = andika(13, bold = true), color = Skin.live.onSkySoft)
                    }
                }
                WorldHint(nextWorldHint(progress))
            }

            // The fridge: their own pictures, the most "mine" thing in the app.
            WorldSection("MY DRAWINGS", "${drawStore.drawings.size}") {
                if (drawStore.drawings.isEmpty()) {
                    Box(Modifier.plainButton { nav.go(Route.DrawHub) }) {
                        WorldHint("Draw a picture and it goes on your fridge. 🖍️")
                    }
                } else {
                    Row(
                        Modifier.fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .plainButton { nav.go(Route.Gallery) }
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        drawStore.drawings.take(8).forEachIndexed { i, d ->
                            Box(
                                Modifier.size(104.dp)
                                    .rotate(((i * 37) % 9 - 4).toFloat())
                                    .softShadow(Color.Black.copy(alpha = 0.12f), 4.dp, 2.dp, 4.dp)
                                    .background(Color.White, RoundedCornerShape(4.dp))
                                    .padding(6.dp),
                            ) {
                                DrawArt(d, Modifier.fillMaxSize(), scenery = true)
                            }
                        }
                    }
                }
            }

            // One sticker per finished Play session — the board is the record
            // a child who can't read numbers can still see growing.
            WorldSection("MY STICKERS", "${progress.stickers.size}") {
                if (progress.stickers.isEmpty()) {
                    WorldHint("Finish a Play and pick a sticker for your board.")
                } else {
                    Box(
                        Modifier.fillMaxWidth()
                            .background(Skin.live.card, RoundedCornerShape(16.dp))
                            .padding(12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        StickerBoard(progress.stickers, Modifier.fillMaxWidth(), size = 38f)
                    }
                }
            }

            // Badges earned, in colour — and only the next three to aim for, not a
            // wall of grey squares a child can do nothing about. The badge that opens
            // the next place (named under the places) is always one of the three.
            WorldSection("MY BADGES", "${progress.awards.size}") {
                val earned = Awards.all.filter { progress.has(it.id) }
                val next = nextBadges(progress)
                AdaptiveCells(earned + next, min = 96.dp, spacing = 10.dp, rowSpacing = 10.dp) { a ->
                    val got = progress.has(a.id)
                    val shape = RoundedCornerShape(14.dp)
                    Column(
                        Modifier.fillMaxWidth()
                            .clip(shape)
                            .background(Skin.live.card.copy(alpha = if (got) 1f else 0.55f))
                            .roundStroke(
                                if (got) hex(a.tint).copy(alpha = 0.6f) else Skin.live.cardInkSoft.copy(alpha = 0.25f),
                                2.dp, 14.dp, dash = if (got) null else listOf(5f, 4f),
                            )
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            a.face, style = systemSize(34f),
                            modifier = Modifier.desaturated(!got).alpha(if (got) 1f else 0.35f),
                        )
                        Text(
                            a.name, style = andika(12, bold = true), textAlign = TextAlign.Center,
                            color = if (got) Skin.live.cardInk else Skin.live.cardInkSoft,
                        )
                        if (!got) {
                            Text(
                                a.blurb.noLoneLastWord(), style = andika(10), color = Skin.live.cardInkSoft,
                                textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            WorldSection("WHAT I'VE READ", "${progress.readWords.size}") {
                if (progress.readWords.isEmpty()) {
                    WorldHint("Read a word out loud and it comes to live here.")
                } else {
                    // Every word read, in content order: picture words first, then the
                    // decodable words, then anything else (a word met only inside a sentence).
                    val order = c.pictureWords.map { it.word } + c.words.map { it.word }
                    val rank = HashMap<String, Int>()
                    order.forEachIndexed { i, w -> rank.putIfAbsent(w.lowercase(), i) }
                    val read = progress.readWords.sortedWith(
                        compareBy<String>({ rank[it] ?: Int.MAX_VALUE }, { it })
                    )
                    WordGrid(read)
                }
            }

            // Vocabulary, kept apart from reading: words found by ear. Real
            // progress for a two-year-old, but not decoding, so not "read".
            if (progress.knownWords.isNotEmpty()) {
                WorldSection("WORDS I KNOW", "${progress.knownWords.size}") {
                    WordGrid(c.pictureWords.map { it.word }.filter { it.lowercase() in progress.knownWords })
                }
            }
        }
    }
}

/** The badge that opens the next locked place, if any place is still locked. */
private fun nextWorldAward(progress: com.timpson.sounditout.core.Progress) =
    Awards.all.firstOrNull { a ->
        val w = a.unlocksWorld ?: return@firstOrNull false
        if (progress.has(a.id)) return@firstOrNull false
        w !in progress.worlds
    }

private fun nextWorldHint(progress: com.timpson.sounditout.core.Progress): String {
    val next = nextWorldAward(progress)
    return if (next != null) "${next.name} opens a new place." else "Every place is open."
}

/** The next three badges to win, in their usual order, always including the one
 *  the places hint names — so the badge it points to can be seen. */
private fun nextBadges(progress: com.timpson.sounditout.core.Progress): List<com.timpson.sounditout.core.Award> {
    val unearned = Awards.all.filter { !progress.has(it.id) }
    val opener = nextWorldAward(progress)
    return if (opener != null && opener !in unearned.take(3)) unearned.take(2) + opener else unearned.take(3)
}

private fun faceFor(word: String): String {
    val c = ReadingContent.shared
    return c.pictureWords.firstOrNull { it.word.lowercase() == word }?.images?.firstOrNull()
        ?: c.words.firstOrNull { it.word == word }?.image ?: "🔤"
}

@Composable
private fun WordGrid(words: List<String>) {
    AdaptiveCells(words, min = 74.dp, spacing = 10.dp, rowSpacing = 10.dp) { w ->
        Column(
            Modifier.fillMaxWidth()
                .plainButton(w) { Voice.say(w) }
                .clip(RoundedCornerShape(12.dp))
                .background(Skin.live.card)
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(faceFor(w), style = systemSize(30f))
            Phonics(w, 13f)
        }
    }
}

@Composable
private fun WorldSection(title: String, tally: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = andika(12, bold = true).kerning(1.3f), color = Skin.live.onSkySoft)
            Spacer(Modifier.weight(1f))
            Text(tally, style = andika(12, bold = true), color = Skin.live.accent)
        }
        content()
    }
}

@Composable
private fun WorldHint(t: String) {
    Text(t.noLoneLastWord(), style = andika(13), color = Skin.live.onSkySoft)
}
