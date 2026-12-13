package com.timpsonlyceum.ludus.games.vesuvius

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.AmbientArt
import com.timpsonlyceum.ludus.core.AmbientLayer
import com.timpsonlyceum.ludus.core.AmbientSprite
import com.timpsonlyceum.ludus.core.AmbientTrack
import com.timpsonlyceum.ludus.core.Heavy
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusMotion
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.core.PtCanvas
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luShade
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.sysFont
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

// MARK: - Vesuvius kit (VesuviusKit.swift) — shared by the Science world's games
//
// A delayed step for a run, a one-shot emoji puff, a side-to-side shake, a speech bubble, and the
// scenery the Vesuvius games compose their places from (the mountain, a mosaic band, a column).
// The drag-to-a-zone pieces (VesDragToken, vesZoneHit) live with Zookeeper, their only user.

/** A delayed step for a run: dropped if the run it belongs to has ended or restarted. */
class VesRunClock {
    private var token = 0
    fun reset() { token += 1 }
    fun after(s: Double, f: () -> Unit) {
        val t = token
        Main.after(s) { if (token == t) f() }
    }
}

/**
 * Side-to-side shake (`VesShake`): pass the animated `beats` (bump it up by 1 to play one shake).
 * Reduce Motion: no shake.
 */
fun Modifier.vesShake(amount: Float = 8f, shakes: Float = 3f, beats: () -> Float): Modifier = graphicsLayer {
    if (!LudusMotion.reduced) translationX = amount * sin(beats() * PI.toFloat() * 2 * shakes) * density
}

/** Animates a shake counter: `beats` follows `trigger` (each bump = one shake) over `seconds`. */
@Composable
fun rememberVesBeats(trigger: Int, seconds: Double = 0.45): Animatable<Float, *> {
    val a = remember { Animatable(trigger.toFloat()) }
    LaunchedEffect(trigger) {
        if (a.value != trigger.toFloat()) a.animateTo(trigger.toFloat(), com.timpsonlyceum.ludus.core.linear(seconds))
    }
    return a
}

/**
 * A one-shot puff of emoji flying outward each time `trigger` changes (`VesBurst`). It draws around
 * its own centre: give it `Modifier.position(...)`, or a full-size box to burst from the middle.
 */
@Composable
fun VesBurst(trigger: Int, emojis: List<String>, modifier: Modifier = Modifier, radius: Float = 95f, size: Float = 26f) {
    data class Bit(val glyph: String, val angle: Double)
    var bits by remember { mutableStateOf<List<Bit>>(emptyList()) }
    val out = remember { Animatable(0f) }
    val still = remember { LudusMotion.reduced }
    val first = remember { intArrayOf(trigger) }
    LaunchedEffect(trigger) {
        if (trigger == first[0]) return@LaunchedEffect      // `.onChange`: not on first appearance
        first[0] = Int.MIN_VALUE
        val n = 7
        bits = (0 until n).map { i ->
            Bit(emojis.randomOrNull() ?: "✨", i.toDouble() / n * 2 * PI + Random.nextDouble(-0.3, 0.3))
        }
        out.snapTo(0f)
        out.animateTo(1f, easeOut(0.75))
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        for (b in bits) {
            LuText(b.glyph, sysFont(size), modifier = Modifier.graphicsLayer {
                val o = out.value
                // Reduce Motion: the puff appears in a small ring and only fades (nothing flies).
                val r = if (still) radius * 0.45f else radius * o
                val sc = if (still) 1f else 0.3f + (1.15f - 0.3f) * o
                translationX = cos(b.angle).toFloat() * r * density
                translationY = sin(b.angle).toFloat() * r * density
                scaleX = sc; scaleY = sc
                alpha = 1f - o
            })
        }
    }
}

/** A rounded speech bubble with a little tail (bottom-left). */
@Composable
fun VesBubble(text: String, modifier: Modifier = Modifier, hex: Int = Lu.ink) {
    Box(
        modifier
            .drawBehind {
                val k = density
                val w = size.width
                val h = size.height
                fun shape(dy: Float, c: Color) {
                    drawRoundRect(c, Offset(0f, dy), Size(w, h), CornerRadius(16 * k))
                    val tail = Path().apply {
                        moveTo(18 * k, h - 2 * k + dy); lineTo(34 * k, h - 2 * k + dy); lineTo(26 * k, h + 10 * k + dy); close()
                    }
                    drawPath(tail, c)
                }
                shape(3 * k, Color.Black.opacity(0.25f))      // .shadow(radius: 0, y: 3)
                shape(0f, colorHex(hex))
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        LuText(text, luFont(19f, Heavy), colorHex(Lu.inkDark), maxLines = 3, minimumScaleFactor = 0.75f, align = TextAlign.Center)
    }
}

private val vesPuff = AmbientArt(Size(96f, 96f)) { sz -> drawOval(Color.White, Offset.Zero, sz) }

/** Vesuvius on the horizon: a two-humped cone (Somma + the main cone), optional smoke plume. */
@Composable
fun VesMountain(modifier: Modifier = Modifier, smoke: Boolean = true, tint: Int = 0x7a6a78, paused: Boolean = false) {
    Box(modifier) {
        if (smoke) {
            // Puffs rising from the crater (sprites: no per-frame work).
            AmbientLayer(fps = 20.0, paused = paused) { size ->
                (0 until 5).map { i ->
                    fun k(t: Double): Double = (t * 0.08 + i / 5.0) % 1.0
                    val w = size.width.toDouble()
                    val h = size.height.toDouble()
                    AmbientSprite(vesPuff, Offset.Zero, tracks = listOf(
                        AmbientTrack("position.x", 12.5) { t -> w * 0.56 + k(t) * w * 0.18 },
                        AmbientTrack("position.y", 12.5) { t -> h * 0.08 - k(t) * h * 0.7 },
                        AmbientTrack("transform.scale", 12.5) { t -> (26 + k(t) * 70) / 96 },
                        AmbientTrack("opacity", 12.5) { t -> 0.55 * (1 - k(t)) },
                        AmbientTrack("transform.translation.x", 2 * PI) { t -> sin(t + i) * 4 },
                    ))
                }
            }
        }
        PtCanvas(Modifier.matchParentSize()) { sz ->
            val w = sz.width
            val h = sz.height
            val p = Path().apply {
                moveTo(0f, h)
                cubicTo(w * 0.14f, h * 0.8f, w * 0.22f, h * 0.34f, w * 0.3f, h * 0.28f)
                lineTo(w * 0.38f, h * 0.34f)
                lineTo(w * 0.5f, h * 0.06f)
                lineTo(w * 0.62f, h * 0.08f)
                cubicTo(w * 0.76f, h * 0.4f, w * 0.86f, h * 0.86f, w, h)
                close()
            }
            drawPath(p, Brush.verticalGradient(listOf(colorHex(tint), luShade(tint, -30)), h * 0.06f, h))
        }
    }
}

/** A Roman mosaic strip (alternating tesserae on a cream ground). */
@Composable
fun VesMosaicBand(modifier: Modifier = Modifier, a: Int = 0x2f5d8a, b: Int = 0xb5523b) {
    PtCanvas(modifier) { sz ->
        clipRect(0f, 0f, sz.width, sz.height) {
            drawRect(colorHex(0xf3e7cc), Offset.Zero, sz)
            val n = (sz.width / 18).toInt() + 1
            for (i in 0 until n) {
                drawRoundRect(colorHex(if (i % 2 == 0) a else b), Offset(i * 18f, 0f), Size(16f, sz.height), CornerRadius(2f))
            }
        }
    }
}

/** A fluted marble column with capital and base. */
@Composable
fun VesColumn(modifier: Modifier = Modifier) {
    PtCanvas(modifier) { sz ->
        val w = sz.width
        val h = sz.height
        drawRoundRect(colorHex(0xf2ead9), Offset.Zero, Size(w, 12f), CornerRadius(3f))
        val sh = h - 26f
        drawRect(Brush.horizontalGradient(listOf(colorHex(0xd8cdb6), colorHex(0xfaf4e6), colorHex(0xcfc3aa)), 4f, w - 4f),
            Offset(4f, 12f), Size(w - 8f, sh))
        // Three flutes, 1.5 wide, 5 apart, centred.
        val total = 3 * 1.5f + 2 * 5f
        var x = w / 2 - total / 2
        for (i in 0 until 3) {
            drawRect(colorHex(0xbdb096).opacity(0.6f), Offset(x, 12f), Size(1.5f, sh))
            x += 6.5f
        }
        drawRoundRect(colorHex(0xe6dcc7), Offset(0f, h - 14f), Size(w, 14f), CornerRadius(3f))
    }
}
