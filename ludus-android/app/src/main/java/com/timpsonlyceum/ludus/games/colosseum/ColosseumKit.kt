package com.timpsonlyceum.ludus.games.colosseum

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.PtCanvas
import com.timpsonlyceum.ludus.core.colorHex
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.composed
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.offset
import androidx.compose.ui.graphics.drawscope.translate
import com.timpsonlyceum.ludus.core.SwatchPattern
import com.timpsonlyceum.ludus.core.easeInOut
import com.timpsonlyceum.ludus.core.opacity
import kotlinx.coroutines.delay
import kotlin.math.max
import kotlin.math.min

// MARK: - The Colosseum's shared drawing helpers (private to this world)
//
// SwiftUI pieces the five Colosseum games lean on that the shared kit draws only in pixels or not
// at all: the house swatch pattern in POINTS clipped to a shape's frame (`.fill(_, pattern:)`), a
// shape's soft drop shadow (`.shadow` on a shape inside a Canvas), capsules turned about their
// centre, and a `repeatForever(autoreverses:)` breath that only ticks while it's wanted.

/**
 * `shape.fill(style, pattern:, ink:, unit:)` — the swatch pattern laid from the frame's top-left
 * (as `SwatchPatternView` in the shape's frame), clipped to [path]. Points scope (`PtCanvas`).
 */
internal fun DrawScope.colPattern(path: Path, frame: Rect, pattern: SwatchPattern, ink: Color, unit: Float) {
    if (pattern == SwatchPattern.plain) return
    val u = max(3f, unit)
    val w = frame.width
    val h = frame.height
    val ox = frame.left
    val oy = frame.top
    clipPath(path) {
        when (pattern) {
            SwatchPattern.plain -> {}
            SwatchPattern.stripes -> {
                val p = Path()
                var x = -h
                while (x < w + h) {
                    p.moveTo(ox + x, oy + h); p.lineTo(ox + x + h, oy)
                    x += u
                }
                drawPath(p, ink, style = Stroke(u * 0.38f))
            }
            SwatchPattern.dots -> {
                var row = 0
                var y = u * 0.5f
                while (y < h + u) {
                    var x = if (row % 2 == 0) u * 0.5f else u
                    while (x < w + u) {
                        drawCircle(ink, u * 0.24f, Offset(ox + x, oy + y))
                        x += u
                    }
                    y += u * 0.87f; row += 1
                }
            }
            SwatchPattern.chevrons -> {
                val p = Path()
                var y = u * 0.3f
                while (y < h + u) {
                    var x = -u
                    var up = true
                    p.moveTo(ox + x, oy + y + u * 0.5f)
                    while (x < w + u) {
                        x += u * 0.5f
                        p.lineTo(ox + x, oy + if (up) y else y + u * 0.5f)
                        up = !up
                    }
                    y += u
                }
                drawPath(p, ink, style = Stroke(u * 0.22f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

/**
 * A shape's SwiftUI `.shadow(color:radius:x:y:)`: only the blurred shadow of [path] (draw the shape
 * itself after). Works in a points scope; the blur follows the scope's scale as SwiftUI's does.
 */
internal fun DrawScope.colShadow(path: Path, color: Color, radius: Float, dx: Float = 0f, dy: Float = 0f, stroke: Float? = null) {
    if (color.alpha <= 0f) return
    drawIntoCanvas { c ->
        val paint = android.graphics.Paint().apply {
            isAntiAlias = true
            if (stroke != null) { style = android.graphics.Paint.Style.STROKE; strokeWidth = stroke; strokeCap = android.graphics.Paint.Cap.ROUND }
            this.color = android.graphics.Color.TRANSPARENT
            if (radius > 0f) setShadowLayer(radius, dx, dy, color.copy(alpha = min(color.alpha, 0.996f)).toArgb())
            this.color = color.copy(alpha = 0.004f).toArgb()
        }
        if (radius <= 0f) {
            paint.color = color.toArgb()
            c.nativeCanvas.save(); c.nativeCanvas.translate(dx, dy)
            c.nativeCanvas.drawPath(path.asAndroidPath(), paint)
            c.nativeCanvas.restore()
        } else {
            c.nativeCanvas.drawPath(path.asAndroidPath(), paint)
        }
    }
}

/** A capsule `w × h` centred at [c], turned [deg] degrees about its centre (points). */
internal fun DrawScope.colCapsule(c: Offset, w: Float, h: Float, color: Color, deg: Float = 0f) {
    rotate(deg, c) {
        drawRoundRect(color, Offset(c.x - w / 2, c.y - h / 2), Size(w, h), CornerRadius(min(w, h) / 2))
    }
}

/** The capsule's outline as a path (for its shadow). */
internal fun colCapsulePath(c: Offset, w: Float, h: Float): Path = Path().apply {
    addRoundRect(androidx.compose.ui.geometry.RoundRect(Rect(c.x - w / 2, c.y - h / 2, c.x + w / 2, c.y + h / 2), CornerRadius(min(w, h) / 2)))
}

/** An ellipse `w × h` centred at [c]. */
internal fun DrawScope.colOval(c: Offset, w: Float, h: Float, color: Color, alpha: Float = 1f) {
    drawOval(color, Offset(c.x - w / 2, c.y - h / 2), Size(w, h), alpha = alpha)
}

/**
 * SwiftUI `withAnimation(.easeInOut(duration: d).repeatForever(autoreverses: true)) { x = true }`:
 * 0 → 1 → 0 … while [active]; parked at 0 otherwise (so nothing ticks while it isn't wanted).
 */
@Composable
internal fun colBreath(active: Boolean, half: Double): State<Float> {
    val a = remember { Animatable(0f) }
    // Frozen (not parked) while the game isn't playing: a paused game draws nothing new.
    val playing = com.timpsonlyceum.ludus.kit.ArcadeModel.live?.phase?.let { it == com.timpsonlyceum.ludus.kit.ArcadeModel.Phase.playing } ?: true
    LaunchedEffect(active, playing) {
        if (!active) { a.snapTo(0f); return@LaunchedEffect }
        if (!playing) return@LaunchedEffect
        while (true) {
            a.animateTo(1f, easeInOut(half))
            a.animateTo(0f, easeInOut(half))
        }
    }
    return a.asState()
}

/** A one-shot wait in a coroutine, in seconds. */
internal suspend fun colWait(seconds: Double) = delay((seconds * 1000).toLong())

/** Swift `Double(i) * …` helpers stay readable with this. */
internal val Int.f: Float get() = toFloat()

@Suppress("unused")
internal fun Color.o(a: Float): Color = opacity(a)

/** An SF-style heavy arrow (`arrow.up` … in `.black` weight), centred in a `size` box. */
@Composable
internal fun ColArrowGlyph(quarterTurns: Int, size: Float, color: Color, modifier: Modifier = Modifier) {
    PtCanvas(modifier.size(size.dp)) {
        val c = Offset(size / 2, size / 2)
        rotate(quarterTurns * 90f, c) {
            val sw = size * 0.17f
            val top = size * 0.12f
            val bot = size * 0.9f
            drawLine(color, Offset(c.x, top + sw * 0.3f), Offset(c.x, bot), sw, StrokeCap.Round)
            val head = Path().apply {
                moveTo(c.x - size * 0.34f, top + size * 0.34f); lineTo(c.x, top); lineTo(c.x + size * 0.34f, top + size * 0.34f)
            }
            drawPath(head, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** SF `xmark.circle.fill` in palette (white ✕ on a coloured disc), `size` = the font size. */
@Composable
internal fun ColXBadge(size: Float, disc: Int, modifier: Modifier = Modifier) {
    PtCanvas(modifier.size(size.dp)) {
        val c = Offset(size / 2, size / 2)
        drawCircle(colorHex(disc), size * 0.48f, c)
        val a = size * 0.17f
        drawLine(Color.White, Offset(c.x - a, c.y - a), Offset(c.x + a, c.y + a), size * 0.11f, StrokeCap.Round)
        drawLine(Color.White, Offset(c.x + a, c.y - a), Offset(c.x - a, c.y + a), size * 0.11f, StrokeCap.Round)
    }
}


/** Swift's "✗" in SF Rounded falls back to a symmetric heavy cross; Android's fallback font draws a
 *  hand-written ballot X. Shown text uses "✕" (the same picture as iOS); spoken text is untouched. */
internal fun colX(s: String): String = s.replace("✗", "✕")

/** A plain system glyph at its point size (`.font(.system(size:weight:))` on a non-emoji symbol). */
internal fun colSymFont(size: Float, weight: androidx.compose.ui.text.font.FontWeight = androidx.compose.ui.text.font.FontWeight.Normal) =
    androidx.compose.ui.text.TextStyle(fontSize = androidx.compose.ui.unit.TextUnit(size, androidx.compose.ui.unit.TextUnitType.Sp), fontWeight = weight)

/**
 * `.answerMark(_:)` for a badge that comes and goes during play. (The kit's `Modifier.answerMark`
 * draws a verdict that is there on first composition, but not one that appears later — reported.)
 * Same picture (the kit's `AnswerMark`), same placement rules, a 0.2 s ease-in-out fade.
 */
internal fun Modifier.colAnswerMark(
    verdict: com.timpsonlyceum.ludus.core.AnswerVerdict?,
    size: androidx.compose.ui.unit.Dp = 24.dp,
    alignment: androidx.compose.ui.Alignment = androidx.compose.ui.Alignment.TopEnd,
    inset: androidx.compose.ui.unit.Dp = 6.dp,
): Modifier = composed {
    val last = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(verdict) }
    if (verdict != null && last.value != verdict) last.value = verdict
    val a = androidx.compose.runtime.remember { Animatable(if (verdict != null) 1f else 0f) }
    LaunchedEffect(verdict != null) { a.animateTo(if (verdict != null) 1f else 0f, com.timpsonlyceum.ludus.core.easeInOut(0.2)) }
    val b = alignment as? androidx.compose.ui.BiasAlignment
    val hb = b?.horizontalBias ?: 1f
    val vb = b?.verticalBias ?: -1f
    this.drawWithContent {
        drawContent()
        val v = last.value
        val av = a.value
        if (v != null && av > 0f) {
            val d = size.toPx()
            val dx = when { hb < 0 -> -inset.toPx(); hb > 0 -> inset.toPx(); else -> 0f }
            val dy = when { vb < 0 -> -inset.toPx(); vb > 0 -> inset.toPx(); else -> 0f }
            val x = (this.size.width - d) * (hb + 1) / 2 + dx
            val y = (this.size.height - d) * (vb + 1) / 2 + dy
            translate(x, y) {
                drawContext.canvas.saveLayer(Rect(0f, 0f, d, d), androidx.compose.ui.graphics.Paint().apply { alpha = av })
                colDrawAnswerMark(v, d)
                drawContext.canvas.restore()
            }
        }
    }
}

/** The kit's ✓ / ✗ badge picture (`AnswerMark`), drawn in a d × d px box. */
internal fun DrawScope.colDrawAnswerMark(verdict: com.timpsonlyceum.ludus.core.AnswerVerdict, d: Float) {
    drawCircle(Color.Black.opacity(0.18f), d / 2, Offset(d / 2, d / 2 + d * 0.05f))
    drawCircle(Color.White, d / 2, Offset(d / 2, d / 2))
    drawCircle(colorHex(verdict.fill), d / 2 - d * 0.09f, Offset(d / 2, d / 2))
    val g = d * 0.5f
    val w = g * 1.12f
    val h = g * 1.08f
    translate((d - w) / 2, (d - h) / 2) {
        val sw = min(w, h) * 0.17f
        if (verdict == com.timpsonlyceum.ludus.core.AnswerVerdict.right) {
            val p = Path().apply { moveTo(w * 0.2f, h * 0.54f); lineTo(w * 0.42f, h * 0.76f); lineTo(w * 0.82f, h * 0.24f) }
            drawPath(p, Color.White, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        } else {
            val a = min(w, h) * 0.26f
            drawLine(Color.White, Offset(w / 2 - a, h / 2 - a), Offset(w / 2 + a, h / 2 + a), sw, StrokeCap.Round)
            drawLine(Color.White, Offset(w / 2 + a, h / 2 - a), Offset(w / 2 - a, h / 2 + a), sw, StrokeCap.Round)
        }
    }
}

/**
 * A graphics layer with [room] to spare on every side. A Compose layer whose alpha is below 1 is
 * drawn offscreen and CLIPPED to its bounds; SwiftUI's `.opacity` never clips, so badges, shadows
 * and key bases that hang outside a faded view would be cut off. The layer is grown by [room] and
 * the content put back where it was — the parent still lays out the original size.
 */
internal fun Modifier.colLayer(room: androidx.compose.ui.unit.Dp, block: androidx.compose.ui.graphics.GraphicsLayerScope.() -> Unit): Modifier =
    this
        .layout { m, c ->
            val r = room.roundToPx()
            val p = m.measure(c.offset(2 * r, 2 * r))
            layout(maxOf(0, p.width - 2 * r), maxOf(0, p.height - 2 * r)) { p.place(-r, -r) }
        }
        .graphicsLayer(block)
        .padding(room)
