package com.timpsonlyceum.ludus.core

import android.provider.Settings
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

// MARK: - Access: one place for the arcade's accessibility switches (LudusAccess.swift)
//
//   • `LudusMotion.reduced` — Android's "Remove animations" (animator scale 0) or DEBUG
//     `LUDUS_REDUCE_MOTION=1`. Every shake, burst, confetti and zoom asks it.
//   • `.answerMark(verdict)` — right and wrong are never colour alone: a ✓ / ✗ badge rides on
//     whatever turned mint or coral; `answerStroke` dashes a wrong outline.
//   • `LudusPace` — "Relaxed timing" (per player): `model.timeScale` / `paced(_:)` (1.5×).
//   • `CVDSafe` + `SwatchPattern` for colour puzzles.

object LudusMotion {
    /** Reduce Motion is on: no shakes, no flying particles, no zooms. */
    val reduced: Boolean
        get() {
            if (LudusDebug.has("LUDUS_REDUCE_MOTION")) return true
            return runCatching {
                Settings.Global.getFloat(Ludus.context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
            }.getOrDefault(false)
        }

    /** `a`, or a short plain fade under Reduce Motion (for springs, bounces and zooms). */
    fun <T> anim(a: androidx.compose.animation.core.FiniteAnimationSpec<T>): androidx.compose.animation.core.FiniteAnimationSpec<T> =
        if (reduced) easeInOut(0.2) else a

    /** A side-to-side offset `x` (a shake), or nothing under Reduce Motion. */
    fun shake(x: Float): Float = if (reduced) 0f else x

    /** `.motionSafeTransition(t)`: `t`, or a plain fade under Reduce Motion. */
    fun enter(t: EnterTransition): EnterTransition = if (reduced) fadeIn() else t
    fun exit(t: ExitTransition): ExitTransition = if (reduced) fadeOut() else t
}

/** Under Reduce Motion a shake becomes a dim: the alpha for shake progress `t` (0 and 1 = untouched). */
fun reducedShakeFade(t: Float): Float {
    val k = if (t > 0 && t < 1) sin(t * PI).toFloat() else 0f
    return 1 - 0.45f * k
}

// MARK: Right / wrong marks

enum class AnswerVerdict {
    right, wrong;

    val symbol: String get() = if (this == right) "checkmark" else "xmark"
    /** Deeper than `Lu.mint` / `Lu.coral`, so the white glyph reads on it and on light tiles. */
    val fill: Int get() = if (this == right) 0x2f8a45 else 0xc23f2a
    val spoken: String get() = if (this == right) "Right" else "Wrong"

    companion object {
        /** .right for the right answer, .wrong for a wrong pick, null otherwise. */
        fun of(right: Boolean, wrong: Boolean): AnswerVerdict? = if (right) AnswerVerdict.right else if (wrong) AnswerVerdict.wrong else null
    }
}

private fun DrawScope.drawAnswerMark(verdict: AnswerVerdict, d: Float) {
    // Soft shadow, white rim, the verdict's disc, a heavy white glyph.
    drawCircle(Color.Black.opacity(0.18f), d / 2, Offset(d / 2, d / 2 + d * 0.05f))
    drawCircle(Color.White, d / 2, Offset(d / 2, d / 2))
    drawCircle(colorHex(verdict.fill), d / 2 - d * 0.09f, Offset(d / 2, d / 2))
    val g = d * 0.5f
    translate((d - g * 1.12f) / 2, (d - g * 1.08f) / 2) {
        val sz = Size(g * 1.12f, g * 1.08f)
        drawContextSymbol(verdict.symbol, sz)
    }
}

private fun DrawScope.drawContextSymbol(name: String, sz: Size) {
    val w = sz.width
    val h = sz.height
    val sw = minOf(w, h) * 0.17f
    if (name == "checkmark") {
        val p = Path().apply { moveTo(w * 0.2f, h * 0.54f); lineTo(w * 0.42f, h * 0.76f); lineTo(w * 0.82f, h * 0.24f) }
        drawPath(p, Color.White, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    } else {
        val a = minOf(w, h) * 0.26f
        drawLine(Color.White, Offset(w / 2 - a, h / 2 - a), Offset(w / 2 + a, h / 2 + a), sw, StrokeCap.Round)
        drawLine(Color.White, Offset(w / 2 + a, h / 2 - a), Offset(w / 2 - a, h / 2 + a), sw, StrokeCap.Round)
    }
}

/** A ✓ / ✗ badge: a white-rimmed disc with a heavy glyph. Shape, not colour, tells them apart. */
@Composable
fun AnswerMark(verdict: AnswerVerdict, size: Dp = 24.dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) { drawAnswerMark(verdict, this.size.minDimension) }
}

/**
 * Pins a ✓ / ✗ badge on this view's corner while `verdict` is set (null = nothing), fading in.
 * `.answerMark(.right, size: 26, alignment: .leading, inset: 30)` →
 * `Modifier.answerMark(AnswerVerdict.right, 26.dp, Alignment.CenterStart, 30.dp)`.
 * Drawn over the content (outside its bounds where the inset puts it), never laid out.
 */
fun Modifier.answerMark(
    verdict: AnswerVerdict?,
    size: Dp = 24.dp,
    alignment: Alignment = Alignment.TopEnd,
    inset: Dp = 6.dp,
): Modifier = composed {
    // The last verdict (kept while it fades out), as state: a change redraws the mark.
    val shown = remember { androidx.compose.runtime.mutableStateOf(verdict) }
    if (verdict != null && shown.value != verdict) shown.value = verdict
    val a by animateFloatAsState(if (verdict != null) 1f else 0f, easeInOut(0.2), label = "answerMark")
    drawWithContent {
        drawContent()
        // Read the animation BEFORE any early return: the draw must subscribe to it, or a verdict
        // that arrives after the first draw never shows.
        val av = a
        val v = shown.value ?: return@drawWithContent
        if (av <= 0f) return@drawWithContent
        val d = size.toPx()
        val b = alignment as? BiasAlignment
        val hb = b?.horizontalBias ?: 1f
        val vb = b?.verticalBias ?: -1f
        val dx = when { hb < 0 -> -inset.toPx(); hb > 0 -> inset.toPx(); else -> 0f }
        val dy = when { vb < 0 -> -inset.toPx(); vb > 0 -> inset.toPx(); else -> 0f }
        val x = (this.size.width - d) * (hb + 1) / 2 + dx
        val y = (this.size.height - d) * (vb + 1) / 2 + dy
        translate(x, y) {
            drawContext.canvas.saveLayer(androidx.compose.ui.geometry.Rect(0f, 0f, d, d),
                androidx.compose.ui.graphics.Paint().apply { alpha = av })
            drawAnswerMark(v, d)
            drawContext.canvas.restore()
        }
    }
}

/** Shorthand: ✓ when `right`, ✗ when `wrong`. */
fun Modifier.answerMark(right: Boolean, wrong: Boolean, size: Dp = 24.dp, alignment: Alignment = Alignment.TopEnd, inset: Dp = 6.dp): Modifier =
    answerMark(AnswerVerdict.of(right, wrong), size, alignment, inset)

/** A wrong pick's outline is dashed, a right one's solid (`answerStroke`). `width` in px. */
fun answerStroke(verdict: AnswerVerdict?, width: Float): Stroke =
    if (verdict == AnswerVerdict.wrong)
        Stroke(width, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(width * 2.2f, width * 1.6f)))
    else Stroke(width)

// MARK: Relaxed timing

/** "Relaxed timing" (Tabularium, per player): every timed game runs at `factor` of its pace. */
object LudusPace {
    const val key = "ludus_relaxed_timing"
    const val stretch = 1.5
    var relaxed: Boolean
        get() = LudusDebug.has("LUDUS_RELAXED") || LudusStore.defaults.bool(key)
        set(v) = LudusStore.defaults.set(key, v)
    val factor: Double get() = if (relaxed) stretch else 1.0
}

// MARK: Colour-blind-safe swatches

/** Okabe–Ito-style hues with real lightness steps (≥ ΔE 38 apart under deutan and protan). */
object CVDSafe {
    const val red = 0xc8361e
    const val blue = 0x2a64c4
    const val green = 0x5cc8a0
    const val yellow = 0xf6dc3a
}

/** The house mapping: red = diagonal stripes, blue = dots, green = chevrons, yellow = plain. */
enum class SwatchPattern {
    plain, stripes, dots, chevrons;

    /** The pattern's ink on its own colour (red's stripes are DARK). */
    val ink: Color
        get() = when (this) {
            stripes -> Color.Black.opacity(0.34f)
            chevrons -> colorHex(0x14402e).opacity(0.5f)
            else -> Color.White.opacity(0.6f)
        }
}

/** Draws `pattern` across the DrawScope in `ink`; `unit` is the repeat in px. Clip first if needed. */
fun DrawScope.drawSwatchPattern(pattern: SwatchPattern, ink: Color = Color.White.opacity(0.55f), unit: Float = 8.dp.toPx()) {
    val u = maxOf(3.dp.toPx(), unit)
    val w = size.width
    val h = size.height
    when (pattern) {
        SwatchPattern.plain -> {}
        SwatchPattern.stripes -> {
            val p = Path()
            var x = -h
            while (x < w + h) {
                p.moveTo(x, h); p.lineTo(x + h, 0f)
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
                    drawCircle(ink, u * 0.24f, Offset(x, y))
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
                p.moveTo(x, y + u * 0.5f)
                while (x < w + u) {
                    x += u * 0.5f
                    p.lineTo(x, if (up) y else y + u * 0.5f)
                    up = !up
                }
                y += u
            }
            drawPath(p, ink, style = Stroke(u * 0.22f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** `SwatchPatternView` as a composable (fill its frame). `unit` in dp. */
@Composable
fun SwatchPatternView(pattern: SwatchPattern, modifier: Modifier = Modifier, ink: Color = Color.White.opacity(0.55f), unit: Dp = 8.dp) {
    Canvas(modifier) { drawSwatchPattern(pattern, ink, unit.toPx()) }
}

