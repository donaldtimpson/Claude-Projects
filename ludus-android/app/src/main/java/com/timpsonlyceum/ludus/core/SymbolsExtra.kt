package com.timpsonlyceum.ludus.core

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import kotlin.math.atan2
import kotlin.math.hypot

// The SF Symbols the app used to borrow from Material icons, redrawn by hand from SF Symbols rendered
// on the Mac (heavy, 100 pt, in their layout boxes — see [extraBoxes]). Coordinates are fractions of
// the symbol's layout box, read off those renders. Holes are knocked out with DstOut (these names
// are in [extraCutout], so `Symbol` gives them an offscreen layer).

/** Layout boxes (width × height per point of size), measured from the SF renders. */
internal val extraBoxes: Map<String, Pair<Float, Float>> = mapOf(
    "speaker.wave.1.fill" to (1.32f to 1.09f),
    "speaker.slash.fill" to (1.16f to 1.33f),
    "lock.fill" to (1.01f to 1.20f),
    "plus" to (1.11f to 1.03f),
    "pencil" to (1.15f to 1.11f),
    "ear" to (1.02f to 1.27f),
    "checkmark.seal.fill" to (1.32f to 1.35f),
    "checkmark.circle.fill" to (1.22f to 1.22f),
    "xmark.circle.fill" to (1.22f to 1.22f),
    "plus.circle.fill" to (1.22f to 1.22f),
    "lightbulb.fill" to (0.96f to 1.41f),
    "hourglass" to (0.87f to 1.12f),
    "eye.fill" to (1.55f to 1.03f),
    "shield" to (1.12f to 1.19f),
    "shield.fill" to (1.11f to 1.17f),
    "shield.lefthalf.filled" to (1.12f to 1.19f),
    "shield.righthalf.filled" to (1.12f to 1.19f),
    "delete.left.fill" to (1.32f to 1.13f),
    "arrow.uturn.backward" to (1.23f to 1.16f),
    "arrow.left.arrow.right" to (1.24f to 1.40f),
    "arrow.up.and.down" to (0.91f to 1.18f),
    "text.bubble.fill" to (1.41f to 1.26f),
    "person.fill.badge.plus" to (1.30f to 1.32f),
    "bus.fill" to (1.49f to 1.44f),
    "books.vertical.fill" to (1.61f to 1.28f),
    "puzzlepiece.fill" to (1.77f to 1.17f),
    "sailboat.fill" to (1.40f to 1.59f),
    "hammer.fill" to (1.52f to 1.44f),
    "trash.fill" to (1.17f to 1.32f),
    "trash" to (1.17f to 1.32f),
)

internal val extraNames: Set<String> = extraBoxes.keys + setOf("building.columns.fill", "speaker.wave.2.fill")

/** The extra names that cut holes in themselves. */
internal val extraCutout = setOf(
    "speaker.slash.fill", "checkmark.seal.fill", "checkmark.circle.fill", "xmark.circle.fill", "plus.circle.fill",
    "eye.fill", "shield", "shield.lefthalf.filled", "shield.righthalf.filled", "delete.left.fill", "text.bubble.fill",
    "person.fill.badge.plus", "bus.fill", "books.vertical.fill", "puzzlepiece.fill", "trash.fill", "sailboat.fill",
)

/** Draws one of [extraNames] filling this DrawScope; false if the name isn't one of them. */
internal fun DrawScope.drawSFExtra(name: String, c: Color, weight: FontWeight): Boolean {
    val w = size.width
    val h = size.height
    // stroke symbols thin with the weight (SF's renders here are heavy)
    val wk = when {
        weight.weight >= 900 -> 1.1f
        weight.weight >= 800 -> 1f
        weight.weight >= 700 -> 0.87f
        weight.weight >= 600 -> 0.75f
        weight.weight >= 500 -> 0.68f
        else -> 0.6f
    }
    fun p(u: Float, v: Float) = Offset(u * w, v * h)
    fun line(a: Offset, b: Offset, t: Float, col: Color = c, cut: Boolean = false) =
        drawLine(if (cut) Color.Black else col, a, b, t, StrokeCap.Round, blendMode = if (cut) BlendMode.DstOut else BlendMode.SrcOver)
    fun poly(pts: List<Offset>, closed: Boolean = true) = Path().apply {
        moveTo(pts[0].x, pts[0].y); for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y); if (closed) close()
    }
    fun soft(path: Path, r: Float, col: Color = c, cut: Boolean = false) {
        val bm = if (cut) BlendMode.DstOut else BlendMode.SrcOver
        val cc = if (cut) Color.Black else col
        drawPath(path, cc, blendMode = bm)
        drawPath(path, cc, style = Stroke(r, join = StrokeJoin.Round), blendMode = bm)
    }
    fun rr(u0: Float, v0: Float, u1: Float, v1: Float, r: Float, cut: Boolean = false) =
        drawRoundRect(if (cut) Color.Black else c, Offset(u0 * w, v0 * h), Size((u1 - u0) * w, (v1 - v0) * h), CornerRadius(r),
            blendMode = if (cut) BlendMode.DstOut else BlendMode.SrcOver)
    fun disc(u: Float, v: Float, r: Float, cut: Boolean = false) =
        drawCircle(if (cut) Color.Black else c, r, p(u, v), blendMode = if (cut) BlendMode.DstOut else BlendMode.SrcOver)
    fun pill(u0: Float, v0: Float, u1: Float, v1: Float, cut: Boolean = false) = rr(u0, v0, u1, v1, minOf((u1 - u0) * w, (v1 - v0) * h) / 2, cut)

    /** SF's speaker (body + cone), in units of `k` px from (ox, oy) — the wave symbols' 1.09-tall box. */
    fun speaker(k: Float, ox: Float, oy: Float) {
        fun q(x: Float, y: Float) = Offset((ox + x) * k, (oy + y) * k)
        drawRoundRect(c, q(0.17f, 0.30f), Size(0.30f * k, 0.47f * k), CornerRadius(0.08f * k))
        soft(poly(listOf(q(0.40f, 0.31f), q(0.71f, 0.07f), q(0.76f, 0.11f), q(0.76f, 0.98f), q(0.71f, 1.02f), q(0.40f, 0.78f))), 0.06f * k)
    }
    fun wave(k: Float, cx: Float, cy: Float, r: Float, deg: Float) =
        drawArc(c, -deg, 2 * deg, false, Offset((cx - r) * k, (cy - r) * k), Size(2 * r * k, 2 * r * k),
            style = Stroke(0.12f * k * minOf(1f, wk + 0.1f), cap = StrokeCap.Round))

    when (name) {
        "building.columns.fill" -> {
            soft(poly(listOf(p(0.5f, 0.06f), p(0.92f, 0.255f), p(0.08f, 0.255f))), 0.05f * h)
            for (cx in floatArrayOf(0.235f, 0.41f, 0.59f, 0.765f)) {
                pill(cx - 0.065f, 0.36f, cx + 0.065f, 0.42f)
                rr(cx - 0.03f, 0.40f, cx + 0.03f, 0.78f, 0f)
                pill(cx - 0.065f, 0.745f, cx + 0.065f, 0.80f)
            }
            pill(0.08f, 0.85f, 0.92f, 0.93f)
        }
        "speaker.wave.2.fill", "speaker.wave.1.fill" -> {
            val k = h / 1.09f
            speaker(k, 0f, 0f)
            wave(k, 0.76f, 0.545f, 0.29f, 48f)
            if (name == "speaker.wave.2.fill") wave(k, 0.76f, 0.545f, 0.56f, 50f)
        }
        "speaker.slash.fill" -> {
            val k = h / 1.33f * 1.02f
            speaker(k, -0.03f, 0.15f)
            line(p(0.10f, 0.09f), p(0.88f, 0.90f), 0.15f * h, cut = true)
            line(p(0.10f, 0.09f), p(0.88f, 0.90f), 0.065f * h)
        }
        "lock.fill" -> {
            val t = 0.13f * w
            val rc = 0.195f * w
            val cy = 0.06f * h + t / 2 + rc
            drawArc(c, 180f, 180f, false, Offset(w / 2 - rc, cy - rc), Size(2 * rc, 2 * rc), style = Stroke(t))
            drawLine(c, Offset(w / 2 - rc, cy), Offset(w / 2 - rc, 0.45f * h), t)
            drawLine(c, Offset(w / 2 + rc, cy), Offset(w / 2 + rc, 0.45f * h), t)
            rr(0.12f, 0.39f, 0.88f, 0.92f, 0.1f * w)
        }
        "plus" -> {
            val t = 0.15f * h * wk
            val cx = 0.5f * w
            val cy = 0.48f * h
            val a = 0.42f * h - t / 2
            line(Offset(cx - a, cy), Offset(cx + a, cy), t)
            line(Offset(cx, cy - a), Offset(cx, cy + a), t)
        }
        "pencil" -> {
            val a = p(0.07f, 0.92f)
            val b = p(0.93f, 0.11f)
            val len = hypot(b.x - a.x, b.y - a.y)
            val ang = Math.toDegrees(atan2((b.y - a.y).toDouble(), (b.x - a.x).toDouble())).toFloat()
            val t = 0.115f * h * (0.6f + 0.4f * wk)
            rotate(ang, a) {
                fun r(x: Float, y: Float) = Offset(a.x + x, a.y + y)
                soft(poly(listOf(r(0f, 0f), r(0.13f * len, -t / 2), r(0.80f * len, -t / 2), r(0.80f * len, t / 2), r(0.13f * len, t / 2))), t * 0.18f)
                drawRoundRect(c, r(0.85f * len, -t / 2), Size(0.15f * len, t), CornerRadius(t * 0.3f))
            }
        }
        "ear" -> {
            val t = 0.09f * w * (0.6f + 0.4f * wk)
            val st = Stroke(t, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawPath(Path().apply {
                moveTo(p(0.30f, 0.86f).x, p(0.30f, 0.86f).y)
                cubicTo(p(0.15f, 0.85f).x, p(0.15f, 0.85f).y, p(0.13f, 0.66f).x, p(0.13f, 0.66f).y, p(0.13f, 0.44f).x, p(0.13f, 0.44f).y)
                cubicTo(p(0.13f, 0.19f).x, p(0.13f, 0.19f).y, p(0.31f, 0.07f).x, p(0.31f, 0.07f).y, p(0.52f, 0.07f).x, p(0.52f, 0.07f).y)
                cubicTo(p(0.75f, 0.07f).x, p(0.75f, 0.07f).y, p(0.87f, 0.22f).x, p(0.87f, 0.22f).y, p(0.87f, 0.40f).x, p(0.87f, 0.40f).y)
                cubicTo(p(0.87f, 0.56f).x, p(0.87f, 0.56f).y, p(0.71f, 0.63f).x, p(0.71f, 0.63f).y, p(0.65f, 0.74f).x, p(0.65f, 0.74f).y)
                cubicTo(p(0.59f, 0.85f).x, p(0.59f, 0.85f).y, p(0.52f, 0.90f).x, p(0.52f, 0.90f).y, p(0.40f, 0.90f).x, p(0.40f, 0.90f).y)
                lineTo(p(0.30f, 0.86f).x, p(0.30f, 0.86f).y)
            }, c, style = st)
            drawPath(Path().apply {
                moveTo(p(0.33f, 0.58f).x, p(0.33f, 0.58f).y)
                lineTo(p(0.33f, 0.39f).x, p(0.33f, 0.39f).y)
                cubicTo(p(0.33f, 0.25f).x, p(0.33f, 0.25f).y, p(0.43f, 0.19f).x, p(0.43f, 0.19f).y, p(0.53f, 0.19f).x, p(0.53f, 0.19f).y)
                cubicTo(p(0.64f, 0.19f).x, p(0.64f, 0.19f).y, p(0.71f, 0.27f).x, p(0.71f, 0.27f).y, p(0.71f, 0.37f).x, p(0.71f, 0.37f).y)
            }, c, style = Stroke(t * 0.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(Path().apply {
                moveTo(p(0.44f, 0.46f).x, p(0.44f, 0.46f).y)
                cubicTo(p(0.47f, 0.39f).x, p(0.47f, 0.39f).y, p(0.60f, 0.42f).x, p(0.60f, 0.42f).y, p(0.55f, 0.52f).x, p(0.55f, 0.52f).y)
                lineTo(p(0.48f, 0.61f).x, p(0.48f, 0.61f).y)
            }, c, style = Stroke(t * 0.7f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        "hourglass" -> {
            val glass = Path().apply {
                moveTo(p(0.12f, 0.06f).x, p(0.12f, 0.06f).y); lineTo(p(0.88f, 0.06f).x, p(0.88f, 0.06f).y)
                cubicTo(p(0.90f, 0.22f).x, p(0.90f, 0.22f).y, p(0.78f, 0.32f).x, p(0.78f, 0.32f).y, p(0.60f, 0.46f).x, p(0.60f, 0.46f).y)
                lineTo(p(0.60f, 0.54f).x, p(0.60f, 0.54f).y)
                cubicTo(p(0.78f, 0.68f).x, p(0.78f, 0.68f).y, p(0.90f, 0.78f).x, p(0.90f, 0.78f).y, p(0.88f, 0.94f).x, p(0.88f, 0.94f).y)
                lineTo(p(0.12f, 0.94f).x, p(0.12f, 0.94f).y)
                cubicTo(p(0.10f, 0.78f).x, p(0.10f, 0.78f).y, p(0.22f, 0.68f).x, p(0.22f, 0.68f).y, p(0.40f, 0.54f).x, p(0.40f, 0.54f).y)
                lineTo(p(0.40f, 0.46f).x, p(0.40f, 0.46f).y)
                cubicTo(p(0.22f, 0.32f).x, p(0.22f, 0.32f).y, p(0.10f, 0.22f).x, p(0.10f, 0.22f).y, p(0.12f, 0.06f).x, p(0.12f, 0.06f).y)
                close()
            }
            drawPath(glass, c, style = Stroke(0.12f * w * (0.6f + 0.4f * wk), join = StrokeJoin.Round))
            clipRect(bottom = 0.28f * h) { drawPath(glass, c) }
        }
        "checkmark.seal.fill" -> {
            val s = minOf(w, h)
            soft(starPath(w / 2, h / 2, s * 0.44f, s * 0.38f, 8), s * 0.08f)
            line(p(0.37f, 0.55f), p(0.46f, 0.66f), 0.095f * h, cut = true)
            line(p(0.46f, 0.66f), p(0.64f, 0.40f), 0.095f * h, cut = true)
        }
        "checkmark.circle.fill", "xmark.circle.fill", "plus.circle.fill" -> {
            disc(0.5f, 0.5f, 0.43f * minOf(w, h))
            val t = 0.095f * h
            when (name) {
                "checkmark.circle.fill" -> { line(p(0.33f, 0.53f), p(0.43f, 0.64f), t, cut = true); line(p(0.43f, 0.64f), p(0.63f, 0.37f), t, cut = true) }
                "xmark.circle.fill" -> { line(p(0.38f, 0.38f), p(0.62f, 0.62f), t, cut = true); line(p(0.62f, 0.38f), p(0.38f, 0.62f), t, cut = true) }
                else -> { line(p(0.5f, 0.31f), p(0.5f, 0.69f), t, cut = true); line(p(0.31f, 0.5f), p(0.69f, 0.5f), t, cut = true) }
            }
        }
        "lightbulb.fill" -> {
            drawPath(Path().apply {
                moveTo(p(0.29f, 0.72f).x, p(0.29f, 0.72f).y)
                cubicTo(p(0.29f, 0.58f).x, p(0.29f, 0.58f).y, p(0.08f, 0.46f).x, p(0.08f, 0.46f).y, p(0.08f, 0.29f).x, p(0.08f, 0.29f).y)
                cubicTo(p(0.08f, 0.13f).x, p(0.08f, 0.13f).y, p(0.27f, 0.04f).x, p(0.27f, 0.04f).y, p(0.5f, 0.04f).x, p(0.5f, 0.04f).y)
                cubicTo(p(0.73f, 0.04f).x, p(0.73f, 0.04f).y, p(0.92f, 0.13f).x, p(0.92f, 0.13f).y, p(0.92f, 0.29f).x, p(0.92f, 0.29f).y)
                cubicTo(p(0.92f, 0.46f).x, p(0.92f, 0.46f).y, p(0.71f, 0.58f).x, p(0.71f, 0.58f).y, p(0.71f, 0.72f).x, p(0.71f, 0.72f).y)
                close()
            }, c)
            pill(0.28f, 0.775f, 0.72f, 0.815f)
            drawArc(c, 0f, 180f, true, p(0.33f, 0.81f), Size(0.34f * w, 0.12f * h))
        }
        "eye.fill" -> {
            drawPath(Path().apply {
                moveTo(p(0.05f, 0.5f).x, p(0.05f, 0.5f).y)
                cubicTo(p(0.27f, -0.14f).x, p(0.27f, -0.14f).y, p(0.73f, -0.14f).x, p(0.73f, -0.14f).y, p(0.95f, 0.5f).x, p(0.95f, 0.5f).y)
                cubicTo(p(0.73f, 1.14f).x, p(0.73f, 1.14f).y, p(0.27f, 1.14f).x, p(0.27f, 1.14f).y, p(0.05f, 0.5f).x, p(0.05f, 0.5f).y)
                close()
            }, c)
            disc(0.5f, 0.5f, 0.26f * h, cut = true)
            disc(0.5f, 0.5f, 0.11f * h)
        }
        "shield", "shield.fill", "shield.lefthalf.filled", "shield.righthalf.filled" -> {
            fun shieldPath(i: Float) = Path().apply {
                fun q(u: Float, v: Float) = Offset((0.5f + (u - 0.5f) * (1 - i)) * w, (0.52f + (v - 0.52f) * (1 - i)) * h)
                moveTo(q(0.5f, 0.06f).x, q(0.5f, 0.06f).y)
                lineTo(q(0.84f, 0.175f).x, q(0.84f, 0.175f).y)
                quadraticTo(q(0.92f, 0.20f).x, q(0.92f, 0.20f).y, q(0.92f, 0.29f).x, q(0.92f, 0.29f).y)
                lineTo(q(0.92f, 0.60f).x, q(0.92f, 0.60f).y)
                cubicTo(q(0.92f, 0.78f).x, q(0.92f, 0.78f).y, q(0.74f, 0.86f).x, q(0.74f, 0.86f).y, q(0.5f, 0.965f).x, q(0.5f, 0.965f).y)
                cubicTo(q(0.26f, 0.86f).x, q(0.26f, 0.86f).y, q(0.08f, 0.78f).x, q(0.08f, 0.78f).y, q(0.08f, 0.60f).x, q(0.08f, 0.60f).y)
                lineTo(q(0.08f, 0.29f).x, q(0.08f, 0.29f).y)
                quadraticTo(q(0.08f, 0.20f).x, q(0.08f, 0.20f).y, q(0.16f, 0.175f).x, q(0.16f, 0.175f).y)
                close()
            }
            drawPath(shieldPath(0f), c)
            if (name != "shield.fill") {
                val inner = shieldPath(0.2f * (0.6f + 0.4f * wk))
                when (name) {
                    "shield" -> drawPath(inner, Color.Black, blendMode = BlendMode.DstOut)
                    "shield.lefthalf.filled" -> clipRect(left = w / 2) { drawPath(inner, Color.Black, blendMode = BlendMode.DstOut) }
                    else -> clipRect(right = w / 2) { drawPath(inner, Color.Black, blendMode = BlendMode.DstOut) }
                }
            }
        }
        "delete.left.fill" -> {
            soft(poly(listOf(p(0.05f, 0.5f), p(0.31f, 0.08f), p(0.88f, 0.08f), p(0.88f, 0.92f), p(0.31f, 0.92f))), 0.1f * h)
            val t = 0.095f * h
            line(p(0.47f, 0.38f), p(0.66f, 0.62f), t, cut = true)
            line(p(0.66f, 0.38f), p(0.47f, 0.62f), t, cut = true)
        }
        "arrow.uturn.backward" -> {
            val t = 0.12f * h * (0.6f + 0.4f * wk)
            val st = Stroke(t, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawPath(poly(listOf(p(0.31f, 0.08f), p(0.11f, 0.29f), p(0.31f, 0.50f)), closed = false), c, style = st)
            val r = 0.265f * h
            val cy = 0.29f * h + r
            val cx = 0.63f * w
            drawPath(Path().apply {
                moveTo(0.12f * w, 0.29f * h); lineTo(cx, 0.29f * h)
                arcTo(Rect(cx - r, cy - r, cx + r, cy + r), -90f, 180f, false)
                lineTo(0.42f * w, cy + r)
            }, c, style = st)
        }
        "arrow.left.arrow.right" -> {
            val t = 0.085f * h * (0.6f + 0.4f * wk)
            val st = Stroke(t, cap = StrokeCap.Round, join = StrokeJoin.Round)
            line(p(0.12f, 0.28f), p(0.89f, 0.28f), t)
            drawPath(poly(listOf(p(0.31f, 0.11f), p(0.12f, 0.28f), p(0.31f, 0.45f)), closed = false), c, style = st)
            line(p(0.11f, 0.72f), p(0.88f, 0.72f), t)
            drawPath(poly(listOf(p(0.69f, 0.55f), p(0.88f, 0.72f), p(0.69f, 0.89f)), closed = false), c, style = st)
        }
        "arrow.up.and.down" -> {
            val t = 0.13f * w * (0.6f + 0.4f * wk)
            val st = Stroke(t, cap = StrokeCap.Round, join = StrokeJoin.Round)
            line(p(0.5f, 0.08f), p(0.5f, 0.92f), t)
            drawPath(poly(listOf(p(0.17f, 0.28f), p(0.5f, 0.07f), p(0.83f, 0.28f)), closed = false), c, style = st)
            drawPath(poly(listOf(p(0.17f, 0.72f), p(0.5f, 0.93f), p(0.83f, 0.72f)), closed = false), c, style = st)
        }
        "text.bubble.fill" -> {
            rr(0.06f, 0.06f, 0.94f, 0.76f, 0.2f * h)
            soft(poly(listOf(p(0.24f, 0.66f), p(0.25f, 0.92f), p(0.50f, 0.72f))), 0.04f * h)
            val t = 0.065f * h
            line(p(0.31f, 0.30f), p(0.72f, 0.30f), t, cut = true)
            line(p(0.31f, 0.47f), p(0.55f, 0.47f), t, cut = true)
        }
        "person.fill.badge.plus" -> {
            disc(0.32f, 0.21f, 0.155f * h)
            clipRect(bottom = 0.73f * h) { drawOval(c, p(0.02f, 0.46f), Size(0.60f * w, 0.54f * h)) }
            disc(0.73f, 0.68f, 0.26f * h, cut = true)
            disc(0.73f, 0.68f, 0.205f * h)
            val t = 0.075f * h
            line(p(0.73f, 0.585f), p(0.73f, 0.775f), t, cut = true)
            line(Offset(0.73f * w - 0.095f * h, 0.68f * h), Offset(0.73f * w + 0.095f * h, 0.68f * h), t, cut = true)
        }
        "bus.fill" -> {
            rr(0.12f, 0.04f, 0.88f, 0.87f, 0.12f * w)
            rr(0.04f, 0.17f, 0.12f, 0.38f, 0.03f * w)
            rr(0.88f, 0.17f, 0.96f, 0.38f, 0.03f * w)
            rr(0.15f, 0.80f, 0.28f, 0.96f, 0.04f * w)
            rr(0.72f, 0.80f, 0.85f, 0.96f, 0.04f * w)
            rr(0.20f, 0.12f, 0.80f, 0.52f, 0.06f * w, cut = true)
            disc(0.25f, 0.675f, 0.045f * w, cut = true)
            disc(0.75f, 0.675f, 0.045f * w, cut = true)
            pill(0.38f, 0.655f, 0.62f, 0.705f, cut = true)
        }
        "books.vertical.fill" -> {
            rr(0.05f, 0.14f, 0.20f, 0.87f, 0.04f * w)
            rr(0.24f, 0.29f, 0.43f, 0.87f, 0.04f * w)
            pill(0.29f, 0.37f, 0.38f, 0.42f, cut = true)
            pill(0.29f, 0.71f, 0.38f, 0.76f, cut = true)
            rr(0.47f, 0.05f, 0.62f, 0.87f, 0.04f * w)
            rotate(-4f, p(0.73f, 0.5f)) { rr(0.66f, 0.13f, 0.80f, 0.88f, 0.04f * w) }
        }
        "puzzlepiece.fill" -> {
            rr(0.28f, 0.07f, 0.72f, 0.93f, 0.04f * w)
            disc(0.16f, 0.5f, 0.12f * h); rr(0.18f, 0.44f, 0.29f, 0.56f, 0f)
            disc(0.84f, 0.5f, 0.12f * h); rr(0.71f, 0.44f, 0.82f, 0.56f, 0f)
            disc(0.5f, 0.10f, 0.13f * h, cut = true)
            disc(0.5f, 0.90f, 0.13f * h, cut = true)
        }
        "sailboat.fill" -> {
            soft(poly(listOf(p(0.15f, 0.69f), p(0.46f, 0.22f), p(0.46f, 0.69f))), 0.03f * h)
            drawPath(Path().apply {
                moveTo(p(0.52f, 0.05f).x, p(0.52f, 0.05f).y)
                cubicTo(p(0.80f, 0.12f).x, p(0.80f, 0.12f).y, p(0.92f, 0.40f).x, p(0.92f, 0.40f).y, p(0.86f, 0.60f).x, p(0.86f, 0.60f).y)
                lineTo(p(0.52f, 0.69f).x, p(0.52f, 0.69f).y)
                close()
            }, c)
            drawPath(Path().apply {
                moveTo(p(0.55f, 0.15f).x, p(0.55f, 0.15f).y)
                cubicTo(p(0.62f, 0.30f).x, p(0.62f, 0.30f).y, p(0.60f, 0.50f).x, p(0.60f, 0.50f).y, p(0.53f, 0.60f).x, p(0.53f, 0.60f).y)
                close()
            }, Color.Black, blendMode = BlendMode.DstOut)
            line(p(0.16f, 0.765f), p(0.83f, 0.745f), 0.055f * h)
            drawPath(Path().apply {
                moveTo(0.09f * w, 0.88f * h)
                for (i in 0 until 4) {
                    val x0 = (0.09f + i * 0.2f) * w
                    cubicTo(x0 + 0.05f * w, 0.84f * h, x0 + 0.1f * w, 0.84f * h, x0 + 0.1f * w, 0.86f * h)
                    cubicTo(x0 + 0.1f * w, 0.88f * h, x0 + 0.15f * w, 0.90f * h, x0 + 0.2f * w, 0.86f * h)
                }
            }, c, style = Stroke(0.05f * h, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        "hammer.fill" -> {
            line(p(0.14f, 0.85f), p(0.57f, 0.40f), 0.13f * h)
            rotate(40f, p(0.62f, 0.30f)) {
                rr(0.42f, 0.23f, 0.84f, 0.37f, 0.03f * w)
                rr(0.80f, 0.21f, 0.88f, 0.39f, 0.02f * w)
            }
            drawArc(c, 200f, 70f, false, p(0.27f, 0.10f), Size(0.42f * w, 0.42f * h), style = Stroke(0.07f * h, cap = StrokeCap.Round))
        }
        "trash" -> {
            val t = 0.075f * h * (0.6f + 0.4f * wk)
            drawPath(poly(listOf(p(0.33f, 0.20f), p(0.36f, 0.06f), p(0.64f, 0.06f), p(0.67f, 0.20f)), closed = false), c,
                style = Stroke(t, cap = StrokeCap.Round, join = StrokeJoin.Round))
            line(p(0.07f, 0.215f), p(0.93f, 0.215f), t)
            drawPath(poly(listOf(p(0.17f, 0.25f), p(0.21f, 0.90f), p(0.79f, 0.90f), p(0.83f, 0.25f)), closed = false), c,
                style = Stroke(t, cap = StrokeCap.Round, join = StrokeJoin.Round))
            line(p(0.38f, 0.40f), p(0.39f, 0.77f), t * 0.8f)
            line(p(0.62f, 0.40f), p(0.61f, 0.77f), t * 0.8f)
        }
        "trash.fill" -> {
            pill(0.30f, 0.04f, 0.70f, 0.20f)
            rr(0.38f, 0.10f, 0.62f, 0.20f, 0.02f * w, cut = true)
            line(p(0.07f, 0.215f), p(0.93f, 0.215f), 0.075f * h)
            soft(poly(listOf(p(0.15f, 0.28f), p(0.85f, 0.28f), p(0.81f, 0.93f), p(0.19f, 0.93f))), 0.06f * h)
            val t = 0.05f * h
            line(p(0.34f, 0.40f), p(0.36f, 0.83f), t, cut = true)
            line(p(0.5f, 0.40f), p(0.5f, 0.83f), t, cut = true)
            line(p(0.66f, 0.40f), p(0.64f, 0.83f), t, cut = true)
        }
        else -> return false
    }
    return true
}
