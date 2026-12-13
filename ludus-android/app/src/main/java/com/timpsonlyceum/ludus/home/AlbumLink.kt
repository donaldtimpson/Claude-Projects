package com.timpsonlyceum.ludus.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.AlbumRuns
import com.timpsonlyceum.ludus.core.LibraryVoice
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.LudusStore
import com.timpsonlyceum.ludus.core.Symbol
import com.timpsonlyceum.ludus.core.AmbientBob
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.luCinzel
import com.timpsonlyceum.ludus.core.ms
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tracking
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

// MARK: - What the home bar needs from the Album (Album/AlbumGlyphs.swift, AlbumView.swift)
//
// The Album port owns the album's save; the home bar only asks it three things (is something ready —
// the gold dot; is the "Your villa became an album" welcome due; draw that welcome card). Those go
// through `HomeAlbum`, whose defaults keep the map working on its own: `installAlbum()` sets
//   HomeAlbum.homeBadge   = { Album.homeBadge }
//   HomeAlbum.welcomeDue  = { Album.load().welcome == true }
//   HomeAlbum.clearWelcome = { val s = Album.load(); s.welcome = null; Album.store(s) }
//   HomeAlbum.welcomeCard = { onOpen, onClose -> AlbumWelcomeCard(onOpen, onClose) }
// The bar's own pictures (the card fan, the laurel wreath) and the one-time hint are drawn here: they
// only ever appear on the home bar.

object HomeAlbum {
    /** `Album.homeBadge`: something in the album is ready (a grey card to answer, a tarnished card,
     *  or a stall card the child can afford) — the gold dot on the bar's album corner. */
    var homeBadge: () -> Boolean = { false }
    /** `Album.load().welcome == true`: show "Your villa became an album" once on the map. */
    var welcomeDue: () -> Boolean = { false }
    /** Clears the welcome (`s.welcome = nil`). */
    var clearWelcome: () -> Unit = {}
    /** `AlbumWelcomeCard(onOpen:onClose:)` (full screen, its own dimmer). */
    var welcomeCard: (@Composable (onOpen: () -> Unit, onClose: () -> Unit) -> Unit)? = null

    const val hintKey = "ludus_album_hint_seen"
    /** After the child's first game, until they've opened the album once: point at it. */
    val hintDue: Boolean
        get() {
            // LUDUS_ALBUM_HINT=1: show the hint now (screenshots)
            if (LudusDebug.has("LUDUS_ALBUM_HINT") && !LudusStore.defaults.bool(hintKey)) return true
            return AlbumRuns.runs >= 1 && !LudusStore.defaults.bool(hintKey)
        }
    fun hintSeen() = LudusStore.defaults.set(hintKey, true)
}

/** A little fan of two cards (silver behind, gold in front) — the album's sign on the home bar. */
@Composable
fun AlbumGlyph(size: Float, modifier: Modifier = Modifier, ready: Boolean = false) {
    Box(modifier.size((size * 1.15f).dp, size.dp)) {
        // the silver card behind, the gold card in front with a red field and a star
        Box(Modifier.matchParentSize().drawBehind {
            val k = density
            val cw = size * 0.62f * k; val ch = size * 0.86f * k
            val c = Offset(this.size.width / 2, this.size.height / 2)
            val r = CornerRadius(size * 0.1f * k)
            rotate(-14f, Offset(c.x - size * 0.14f * k, c.y)) {
                val o = Offset(c.x - size * 0.14f * k - cw / 2, c.y - ch / 2)
                drawRoundRect(Brush.linearGradient(listOf(colorHex(0xf4f5f7), colorHex(0x8a9099)), o, Offset(o.x + cw, o.y + ch)), o, Size(cw, ch), r)
            }
            rotate(10f, Offset(c.x + size * 0.12f * k, c.y)) {
                val o = Offset(c.x + size * 0.12f * k - cw / 2, c.y - ch / 2)
                // .shadow(color: .black.opacity(0.35), radius: 1, y: 1)
                drawRoundRect(Color.Black.opacity(0.22f), Offset(o.x, o.y + k), Size(cw, ch), r)
                drawRoundRect(Brush.linearGradient(listOf(colorHex(0xfff0b0), colorHex(0xe6b43c), colorHex(0x9a6814)), o, Offset(o.x + cw, o.y + ch)), o, Size(cw, ch), r)
                val p = size * 0.08f * k
                drawRoundRect(colorHex(0x8f2a1e), Offset(o.x + p, o.y + p), Size(cw - 2 * p, ch - 2 * p), CornerRadius(size * 0.06f * k))
            }
        })
        // the star, on the gold card (rotated with it)
        Box(Modifier.matchParentSize().graphicsLayer {
            rotationZ = 10f
            translationX = size * 0.12f * density
        }, contentAlignment = Alignment.Center) {
            Symbol("star.fill", size * 0.24f, colorHex(0xffe07a), weight = FontWeight.Black)
        }
        if (ready) {
            Box(Modifier
                .align(Alignment.TopEnd)
                .graphicsLayer { translationX = size * 0.12f * density; translationY = -size * 0.12f * density }
                .size((size * 0.34f).dp)
                .drawBehind {
                    drawCircle(colorHex(0xffd24a))
                    val w = 1.5f * density
                    drawCircle(colorHex(0x5a1208), radius = this.size.minDimension / 2 - w / 2, style = Stroke(w))
                })
        }
    }
}

/** A gold laurel wreath — the laurel count's sign on the home bar. */
@Composable
fun LaurelGlyph(size: Float, modifier: Modifier = Modifier) {
    val gold = Brush.verticalGradient(listOf(colorHex(0xfff0b0), colorHex(0xe6b43c), colorHex(0x9a6814)))
    Row(modifier.height(size.dp), horizontalArrangement = Arrangement.spacedBy((-size * 0.28f).dp), verticalAlignment = Alignment.CenterVertically) {
        for (n in listOf("laurel.leading", "laurel.trailing")) {
            Box {
                // .shadow(color: .black.opacity(0.4), radius: 0, y: 1)
                Symbol(n, size * 0.78f, Color.Black.opacity(0.4f), Modifier.graphicsLayer { translationY = density }, weight = FontWeight.Bold)
                GradientSymbol(n, size * 0.78f, gold)
            }
        }
    }
}

/** A symbol filled with a gradient (`.foregroundStyle(LinearGradient)`). */
@Composable
internal fun GradientSymbol(name: String, size: Float, brush: Brush, modifier: Modifier = Modifier, weight: FontWeight = FontWeight.Bold) {
    Box(modifier
        .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
        .drawWithContentSrcIn(brush)) {
        Symbol(name, size, Color.White, weight = weight)
    }
}

private fun Modifier.drawWithContentSrcIn(brush: Brush): Modifier = drawWithContent {
    drawContent()
    drawRect(brush, blendMode = androidx.compose.ui.graphics.BlendMode.SrcIn)
}

/**
 * A one-time hand at the home bar's album corner: "Your coins go here!" (spoken once). It points
 * down at the album from above, its label beside it; or — `beside` (the sideways tablet's panel) —
 * a smaller hand points in from the left and the label sits just over the coins.
 */
@Composable
private fun AlbumHint(beside: Boolean = false) {
    LaunchedEffect(Unit) {
        delay(ms(1.0))
        LibraryVoice.say("You earned coins! Tap your album to buy picture cards.", rate = 0.45f)
    }
    AmbientBob {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (!beside) AlbumHintLabel()
            Box(Modifier.height(48.dp), contentAlignment = Alignment.Center) {
                LuText(if (beside) "👉" else "👇", sysFont(40f).shadowed())
            }
        }
    }
}

private fun androidx.compose.ui.text.TextStyle.shadowed() =
    copy(shadow = androidx.compose.ui.graphics.Shadow(Color.Black.opacity(0.4f), Offset(0f, 2f), 3f))

/** The hint's "YOUR ALBUM" tag. */
@Composable
private fun AlbumHintLabel(modifier: Modifier = Modifier) {
    Box(modifier
        .drawBehind {
            val r = CornerRadius(size.height / 2)
            drawRoundRect(colorHex(0x6a1a16), cornerRadius = r)       // Fr.frame
            val w = density
            drawRoundRect(colorHex(0xd9a944), Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(size.height / 2 - w / 2), style = Stroke(w))
        }
        .padding(horizontal = 10.dp, vertical = 4.dp)) {
        LuText("YOUR ALBUM", luCinzel(12f, bold = true).tracking(1.2f), colorHex(0xfff3d6), maxLines = 1)
    }
}

/**
 * The album hint, anchored to this view (the album glyph): its hand's tip just above it, or just
 * to its left when `beside` (`.albumHint(_:beside:)`).
 */
@Composable
internal fun AlbumHintOverlay(show: Boolean, beside: Boolean, content: @Composable () -> Unit) {
    if (!show) { content(); return }
    Box {
        content()
        if (beside) {
            // the hand, 0.7× about its trailing edge, its right edge 1 pt left of the glyph
            Box(Modifier
                .align(Alignment.CenterStart)
                .layout { m, c ->
                    val p = m.measure(androidx.compose.ui.unit.Constraints())
                    layout(0, 0) { p.place(-p.width - density.roundToInt(), -p.height / 2) }
                }
                .graphicsLayer { scaleX = 0.7f; scaleY = 0.7f; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0.5f) }) {
                AlbumHint(beside = true)
            }
            Box(Modifier
                .align(Alignment.TopStart)
                .layout { m, c ->
                    val p = m.measure(androidx.compose.ui.unit.Constraints())
                    layout(0, 0) { p.place(0, -p.height - (3 * density).roundToInt()) }
                }
                .graphicsLayer { scaleX = 0.8f; scaleY = 0.8f; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 1f) }) {
                AlbumHintLabel()
            }
        } else {
            // the hand over the glyph, its label running off to the right
            Box(Modifier
                .align(Alignment.TopStart)
                .layout { m, c ->
                    val p = m.measure(androidx.compose.ui.unit.Constraints())
                    layout(0, 0) { p.place((-4 * density).roundToInt(), -p.height - (2 * density).roundToInt()) }
                }) {
                AlbumHint()
            }
        }
    }
}

