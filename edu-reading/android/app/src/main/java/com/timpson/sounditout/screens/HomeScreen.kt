package com.timpson.sounditout.screens

import com.timpson.sounditout.ui.safeArea
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.core.DrawingStore
import com.timpson.sounditout.core.LearningPath
import com.timpson.sounditout.core.Voice
import com.timpson.sounditout.draw.DrawArt
import com.timpson.sounditout.draw.DrawLibrary
import com.timpson.sounditout.draw.example
import com.timpson.sounditout.nav.Route
import com.timpson.sounditout.ui.LocalNav
import com.timpson.sounditout.ui.LocalProfiles
import com.timpson.sounditout.ui.LocalProgress
import com.timpson.sounditout.ui.StickerBoard
import com.timpson.sounditout.ui.EdgeFrost
import com.timpson.sounditout.ui.frostSource
import com.timpson.sounditout.ui.plainButton
import com.timpson.sounditout.ui.theme.AppGround
import com.timpson.sounditout.ui.theme.Skin
import com.timpson.sounditout.ui.theme.andika
import com.timpson.sounditout.ui.theme.hex
import com.timpson.sounditout.ui.theme.kerning
import com.timpson.sounditout.ui.theme.mixed
import com.timpson.sounditout.ui.theme.softShadow
import com.timpson.sounditout.ui.theme.systemSize

// Port of Views/HomeView.swift.

@Composable
fun HomeScreen() {
    val progress = LocalProgress.current
    val nav = LocalNav.current
    val scroll = rememberScrollState()
    val layer = androidx.compose.ui.graphics.rememberGraphicsLayer()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val statusTop = with(density) { WindowInsets.safeArea.getTop(density).toDp() }

    Box(Modifier.fillMaxSize()) {
      Box(Modifier.fillMaxSize().frostSource(layer)) {
        AppGround()
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth > 640.dp
            // The iPad the layout was set on is 1210 pt tall; the Pixel Tablet is 1180 dp,
            // and the whole page ran just past the screen, leaving For grown-ups under
            // the gesture handle. On a tablet that short the gaps tighten a little so
            // the page fits on one screen as it does on iOS.
            val tight = wide && maxHeight < 1200.dp
            val gap = if (tight) 15.dp else 22.dp
            // A phone on its side: the page scrolls ABOVE the gesture bar, as iOS keeps
            // it clear of the home indicator, rather than under it — otherwise the bar
            // crosses the tile labels of the first screen (Sound Hunt). Portrait and
            // tablets keep the edge-to-edge scroll.
            val phoneLandscape = maxWidth > maxHeight && maxHeight < 600.dp
            Column(
                Modifier
                    .fillMaxSize()
                    .then(if (phoneLandscape) Modifier.windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)) else Modifier)
                    .verticalScroll(scroll)
                    .windowInsetsPadding(WindowInsets.safeArea),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    Modifier.widthIn(max = 980.dp).fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, top = if (tight) 10.dp else 18.dp, bottom = if (tight) 4.dp else 18.dp),
                    verticalArrangement = Arrangement.spacedBy(gap),
                ) {
                    Header()

                    // ONE thing to press, and beside it the thing children ask for.
                    // The path decides what's inside Play; a child who can't read
                    // the rest of this screen can still start here.
                    if (wide) {
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            PlayCard(Modifier.weight(1f).plainButton("Play") { nav.go(Route.Session) })
                            DrawCard(Modifier.weight(1f).plainButton("Draw") { nav.go(Route.DrawHub) }, slim = false)
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            PlayCard(Modifier.plainButton("Play") { nav.go(Route.Session) })
                            DrawCard(Modifier.plainButton("Draw") { nav.go(Route.DrawHub) }, slim = true)
                        }
                    }

                    if (progress.stickers.isNotEmpty()) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .plainButton { nav.go(Route.World) }
                                .background(Skin.live.card.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
                                .padding(12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            StickerBoard(progress.stickers.takeLast(if (wide) 24 else 14), Modifier.fillMaxWidth(), size = 28f)
                        }
                    }

                    // Everything else, to explore freely — big pictures rather than a
                    // list of names, so a pre-reader still has somewhere to aim.
                    Section("LISTEN AND PLAY", tight = tight, tiles = buildList {
                        add(Tile("🖼️", 0xD9646E, "Look and Say", Route.PictureDecksHub))
                        add(Tile("🔎", 0x3E8FA8, "Find It", Route.Quiz))
                        if (Voice.hasAnyLetterAudio) {
                            add(Tile("👂", 0x2E7D6E, "Sound Hunt", Route.SoundGame("blend")))
                            add(Tile("🔉", 0xC8433A, "First Sound", Route.SoundGame("first")))
                            add(Tile("🅰️", 0xE0A038, "Letter Sounds", Route.LetterSound))
                        }
                        add(Tile("🎵", 0x7A5EA8, "Rhyme Time", Route.Rhyme))
                        add(Tile("🃏", 0x5C7FC4, "Match Up", Route.Match))
                    })
                    Section("READ", tight = tight, tiles = listOf(
                        Tile("🔤", 0xE0A038, "Letters", Route.Letters()),
                        Tile("🤝", 0x2E7D6E, "Blending", Route.Blending),
                        Tile("🐱", 0x3E9077, "Word Families", Route.WordBlending),
                        Tile("📝", 0x3B7EA1, "Words", Route.Words),
                        Tile("❤️", 0xC8433A, "By Heart", Route.HeartWords),
                        Tile("💬", 0x7A5EA8, "Sentences", Route.Sentences),
                        Tile("📚", 0x2E9E4F, "Little Books", Route.Books),
                    ))
                    Section("WRITE", tight = tight, tiles = listOf(
                        Tile("✏️", 0x7A5EA8, "Trace", Route.Trace),
                        Tile("🧩", 0xC98A3E, "Build a Word", Route.Spell),
                    ))
                    Section("MORE", tight = tight, tiles = listOf(
                        Tile("🎨", 0x4E8FBF, "Colors", Route.Colors),
                        Tile("🔷", 0x6FA368, "Shapes", Route.Shapes),
                        Tile("🔢", 0xC98A3E, "Numbers", Route.Numbers()),
                    ))

                    Row(
                        Modifier.fillMaxWidth().defaultMinSize(minHeight = 44.dp)
                            .plainButton("For grown-ups") { nav.go(Route.ParentGate) },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Lock, null, tint = Skin.live.onSkySoft, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("For grown-ups", style = andika(14), color = Skin.live.onSkySoft)
                    }
                }
            }
        }
      }
        // iOS 26 softens what scrolls up under the status bar (the scroll edge effect).
        EdgeFrost(layer, statusTop + 14.dp, on = scroll.value > 0, hard = false)
    }
}

/** Who is playing (tap your face to change) and the way into My World. */
@Composable
private fun Header() {
    val profiles = LocalProfiles.current
    val progress = LocalProgress.current
    val nav = LocalNav.current
    Row(
        Modifier.padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.plainButton { nav.go(Route.ProfilePicker) },
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(58.dp)
                    .background(Skin.live.card, CircleShape)
                    .border(2.dp, Skin.live.accent.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(profiles.current?.face ?: "🌱", style = systemSize(38f))
            }
            Text(profiles.current?.name ?: "", style = andika(22, bold = true), color = Skin.live.onSky)
        }
        Spacer(Modifier.weight(1f))
        Row(
            Modifier
                .plainButton { nav.go(Route.World) }
                .height(46.dp)
                .background(Skin.live.card, RoundedCornerShape(50))
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("🏆", style = systemSize(22f))
            Text("${progress.awards.size}", style = andika(17, bold = true), color = Skin.live.cardInk)
        }
    }
}

private data class Tile(val emoji: String, val tint: Long, val name: String, val route: Any)

@Composable
private fun Section(title: String, tiles: List<Tile>, tight: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(if (tight) 8.dp else 10.dp)) {
        Text(title, style = andika(12, bold = true).kerning(1.4f), color = Skin.live.onSkySoft)
        AdaptiveGrid(tiles, min = 150.dp, max = 220.dp, spacing = 12.dp) { GridTile(it) }
    }
}

/** SwiftUI `GridItem(.adaptive(minimum:maximum:))`: as many columns of at least `min`
 *  as fit, each no wider than `max` — two on a phone, more as the screen allows,
 *  never giant empty tiles. */
@Composable
private fun <T> AdaptiveGrid(items: List<T>, min: Dp, max: Dp, spacing: Dp, cell: @Composable (T) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val n = maxOf(1, ((maxWidth + spacing) / (min + spacing)).toInt())
        val w = minOf(max, (maxWidth - spacing * (n - 1)) / n)
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing)) {
            items.chunked(n).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing, Alignment.CenterHorizontally)) {
                    row.forEach { Box(Modifier.width(w)) { cell(it) } }
                    repeat(n - row.size) { Spacer(Modifier.width(w)) }
                }
            }
        }
    }
}

/** An explore tile: a big picture and a short name, in the deck's colour. */
@Composable
private fun GridTile(t: Tile) {
    val nav = LocalNav.current
    val colour = hex(t.tint)
    val fill = Skin.current.tileFill
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .plainButton(t.name) { nav.go(t.route) }
            .softShadow(Color.Black.copy(alpha = 0.05f), 5.dp, 3.dp, 20.dp)
            .background(fill.mixed(colour, 0.10), shape)
            .border(1.5.dp, colour.mixed(fill, 0.55), shape)
            .defaultMinSize(minHeight = 104.dp)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    ) {
        // The music note is drawn in black ink: on a night place's dark tile it sits
        // on a soft light disc so it can still be seen.
        val disc = t.emoji == "🎵" && Skin.live.darkCard
        Text(
            t.emoji, style = systemSize(44f),
            modifier = if (disc) Modifier.drawBehind { drawCircle(Color.White.copy(alpha = 0.7f), radius = 28.dp.toPx()) } else Modifier,
        )
        // .lineLimit(1).minimumScaleFactor(0.7): shrink a long name to fit, down to 70%.
        var scale by remember(t.name) { mutableFloatStateOf(1f) }
        Text(
            t.name, style = andika(15f * scale, bold = true), color = Skin.live.cardInk,
            maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp),
            onTextLayout = { if (it.hasVisualOverflow && scale > 0.7f) scale = maxOf(0.7f, scale - 0.05f) },
        )
    }
}

/** The big button. The child sees a play triangle and today's picture; the small
 *  line underneath is for the grown-up — what today is working on. */
@Composable
private fun PlayCard(modifier: Modifier) {
    val progress = LocalProgress.current
    val step = LearningPath.current(progress)
    // A fixed warm colour, not the theme accent: the plain Classroom theme's
    // accent is grey, and this must be the brightest thing on the screen.
    val accent = hex(0xE0724E)
    HeroCard(modifier, accent, darken = 0.18, minHeight = 140.dp, pad = 20.dp) {
        Box(
            Modifier.size(92.dp)
                .softShadow(Color.Black.copy(alpha = 0.15f), 6.dp, 3.dp, 46.dp)
                .background(Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            // Material's play arrow is already drawn right of centre — the offset the
            // SF Symbol needs (x: 4) is built in.
            Icon(Icons.Rounded.PlayArrow, null, tint = accent, modifier = Modifier.size(64.dp).offset(x = 1.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(step.emoji, style = systemSize(44f))
            Text(
                step.title, style = andika(14, bold = true), color = Color.White.copy(alpha = 0.92f),
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The way into the Draw studio: the child's latest picture if there is one
 *  (their own work, moving), otherwise a blank page waiting for their first one —
 *  never a ready-made picture a grown-up could mistake for the child's.
 *  On a phone the cards stack: Draw is the smaller one, so Play stays the
 *  biggest, brightest thing on the screen. */
@Composable
private fun DrawCard(modifier: Modifier, slim: Boolean) {
    val progress = LocalProgress.current
    val store = DrawingStore.shared
    LaunchedEffect(progress.profileID) { store.load(progress.profileID) }
    val accent = hex(0x4E8FBF)
    HeroCard(modifier, accent, darken = 0.2, minHeight = if (slim) 94.dp else 140.dp, pad = if (slim) 12.dp else 18.dp) {
        val side = if (slim) 70.dp else 104.dp
        Box(
            Modifier.size(side)
                .softShadow(Color.Black.copy(alpha = 0.15f), 6.dp, 3.dp, 20.dp)
                .background(Color.White, RoundedCornerShape(20.dp))
                .padding(if (slim) 5.dp else 8.dp),
        ) {
            val d = store.drawings.firstOrNull()
            if (d != null) DrawArt(d, Modifier.fillMaxSize(), alive = true, scenery = true)
            else BlankPage(Modifier.fillMaxSize())
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("🖍️", style = systemSize(if (slim) 32f else 44f))
            Text("Draw", style = andika(14, bold = true), color = Color.White.copy(alpha = 0.92f))
        }
    }
}

/** A new child's Draw card: an empty page, a dashed edge and a plus — the same
 *  plain strokes as iOS. */
@Composable
private fun BlankPage(modifier: Modifier) {
    androidx.compose.foundation.Canvas(modifier) {
        val ink = hex(0xB8C2CC)
        val s = kotlin.math.min(size.width, size.height)
        val inset = s * 0.06f
        val left = (size.width - s) / 2 + inset
        val top = (size.height - s) / 2 + inset
        val side = s - 2 * inset
        drawRoundRect(
            ink,
            topLeft = androidx.compose.ui.geometry.Offset(left, top),
            size = androidx.compose.ui.geometry.Size(side, side),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(s * 0.12f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = s * 0.04f, cap = androidx.compose.ui.graphics.StrokeCap.Round,
                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(s * 0.09f, s * 0.07f)),
            ),
        )
        val c = center
        val arm = s * 0.17f
        val w = s * 0.07f
        val cap = androidx.compose.ui.graphics.StrokeCap.Round
        drawLine(ink, androidx.compose.ui.geometry.Offset(c.x - arm, c.y), androidx.compose.ui.geometry.Offset(c.x + arm, c.y), w, cap)
        drawLine(ink, androidx.compose.ui.geometry.Offset(c.x, c.y - arm), androidx.compose.ui.geometry.Offset(c.x, c.y + arm), w, cap)
    }
}

/** The shared shape of Play and Draw: a gradient slab with a coloured glow under it. */
@Composable
private fun HeroCard(
    modifier: Modifier, accent: Color, darken: Double, minHeight: Dp, pad: Dp,
    content: @Composable RowScope.() -> Unit,
) {
    val shape = RoundedCornerShape(28.dp)
    Row(
        modifier
            .fillMaxWidth()
            .softShadow(accent.copy(alpha = 0.35f), 12.dp, 6.dp, 28.dp)
            .background(
                Brush.linearGradient(listOf(accent, accent.mixed(Color.Black, darken))),
                shape,
            )
            .defaultMinSize(minHeight = minHeight)
            .padding(pad),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        content()
        Spacer(Modifier.weight(1f))
    }
}
