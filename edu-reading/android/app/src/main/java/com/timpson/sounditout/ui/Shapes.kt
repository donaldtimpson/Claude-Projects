package com.timpson.sounditout.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.ui.theme.Skin
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

// The drawing helpers from IdeaDecks.swift: Triangle, Star, polygon, AnyShapeProxy
// and Swatch. Colours, shapes and numbers are DRAWN, not sourced — every card
// correct by construction.
//
// SwiftUI angles run clockwise on screen (y points down), exactly like Compose's
// arcTo, so `addArc(…, clockwise: false)` from a to b is a positive sweep of b − a.

/** A five-point star (Star on iOS): inner radius 0.42 of the outer. */
fun starPath(r: Rect, points: Int = 5): Path {
    val c = r.center
    val outer = min(r.width, r.height) / 2
    val inner = outer * 0.42f
    val p = Path()
    for (i in 0 until points * 2) {
        val radius = if (i % 2 == 0) outer else inner
        val a = -PI / 2 + i * PI / points
        val pt = Offset(c.x + (cos(a) * radius).toFloat(), c.y + (sin(a) * radius).toFloat())
        if (i == 0) p.moveTo(pt.x, pt.y) else p.lineTo(pt.x, pt.y)
    }
    p.close()
    return p
}

fun trianglePath(r: Rect): Path = Path().apply {
    moveTo(r.center.x, r.top)
    lineTo(r.right, r.bottom)
    lineTo(r.left, r.bottom)
    close()
}

/** A regular polygon with a flat bottom, which is how a child is shown them. */
private fun polygon(sides: Int, r: Rect): Path {
    val c = r.center
    val rad = min(r.width, r.height) / 2
    val p = Path()
    for (i in 0 until sides) {
        val a = -PI / 2 + i * 2 * PI / sides + (if (sides % 2 == 0) PI / sides else 0.0)
        val x = c.x + (cos(a) * rad).toFloat()
        val y = c.y + (sin(a) * rad).toFloat()
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    return p
}

/** Chooses a shape by name, so content names a shape and the drawing follows. */
fun shapePath(named: String, size: Size): Path {
    val r = Rect(Offset.Zero, size)
    val s = min(r.width, r.height)
    return when (named) {
        "square" -> Path().apply { addRoundRect(RoundRect(r, CornerRadius(s * 0.07f))) }
        "rectangle" -> Path().apply {
            addRoundRect(RoundRect(Rect(r.left, r.center.y - s * 0.32f, r.right, r.center.y + s * 0.32f), CornerRadius(s * 0.06f)))
        }
        "triangle" -> trianglePath(r)
        "star" -> starPath(r)
        "heart" -> heart(r)
        "oval" -> Path().apply { addOval(Rect(r.left, r.center.y - s * 0.35f, r.right, r.center.y + s * 0.35f)) }
        "diamond" -> diamond(r)
        "pentagon" -> polygon(5, r)
        "hexagon" -> polygon(6, r)
        "octagon" -> polygon(8, r)
        "crescent" -> crescent(r)
        "semicircle" -> semicircle(r)
        "trapezoid" -> trapezoid(r)
        "parallelogram" -> parallelogram(r)
        else -> Path().apply { addOval(Rect(r.center, s / 2)) }
    }
}

/** Point at the top, not a square on its corner — and narrower than it is tall,
 *  which is what distinguishes a diamond from a tilted square. */
private fun diamond(r: Rect): Path {
    val inset = r.width * 0.12f
    return Path().apply {
        moveTo(r.center.x, r.top)
        lineTo(r.right - inset, r.center.y)
        lineTo(r.center.x, r.bottom)
        lineTo(r.left + inset, r.center.y)
        close()
    }
}

private fun heart(r: Rect): Path {
    val w = r.width
    val h = r.height
    return Path().apply {
        moveTo(r.left + w / 2, r.top + h * 0.95f)
        cubicTo(r.left + w * 0.1f, r.top + h * 0.74f, r.left, r.top + h * 0.52f, r.left, r.top + h * 0.3f)
        arcTo(Rect(Offset(r.left + w * 0.25f, r.top + h * 0.3f), w * 0.25f), 180f, 180f, false)
        arcTo(Rect(Offset(r.left + w * 0.75f, r.top + h * 0.3f), w * 0.25f), 180f, 180f, false)
        cubicTo(r.right, r.top + h * 0.52f, r.left + w * 0.9f, r.top + h * 0.74f, r.left + w / 2, r.top + h * 0.95f)
        close()
    }
}

/** Two arcs meeting at the same two points: half a circle, then a shallower curve
 *  back. One closed contour with no holes. */
private fun crescent(r: Rect): Path {
    val rad = min(r.width, r.height) / 2
    val cx = r.center.x - rad * 0.10f
    val cy = r.center.y
    return Path().apply {
        moveTo(cx, cy - rad)
        arcTo(Rect(Offset(cx, cy), rad), -90f, 180f, false)
        quadraticTo(cx + rad * 0.62f, cy, cx, cy - rad)
        close()
    }
}

/** The isosceles trapezoid a child is shown: level top and bottom, sloping ends. */
private fun trapezoid(r: Rect): Path {
    val inset = r.width * 0.22f
    val top = r.top + r.height * 0.16f
    val bottom = r.bottom - r.height * 0.16f
    return Path().apply {
        moveTo(r.left + inset, top)
        lineTo(r.right - inset, top)
        lineTo(r.right, bottom)
        lineTo(r.left, bottom)
        close()
    }
}

/** A pushed-over rectangle — both pairs of sides parallel. */
private fun parallelogram(r: Rect): Path {
    val lean = r.width * 0.24f
    val top = r.top + r.height * 0.18f
    val bottom = r.bottom - r.height * 0.18f
    return Path().apply {
        moveTo(r.left + lean, top)
        lineTo(r.right, top)
        lineTo(r.right - lean, bottom)
        lineTo(r.left, bottom)
        close()
    }
}

private fun semicircle(r: Rect): Path = Path().apply {
    val rad = min(r.width, r.height) * 0.48f
    val c = Offset(r.center.x, r.center.y + r.height * 0.22f)
    moveTo(c.x - rad, c.y)
    arcTo(Rect(c, rad), 180f, 180f, false)
    close()
}

/** AnyShapeProxy: a named shape as a Compose Shape, for background/border/clip. */
class AnyShapeProxy(val named: String) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(shapePath(named, size))
}

/** Fills and strokes the SAME path, so a white or cream swatch still has an edge.
 *  Drawing a shadow instead was the earlier mistake: a shadow is not a boundary. */
@Composable
fun Swatch(shape: AnyShapeProxy, tint: Color, side: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(side)
            .background(tint, shape)
            .border(1.2.dp, Skin.live.cardInk.copy(alpha = 0.28f), shape)
    )
}

/** Color(hexString:) — "D93A32" to a colour. */
fun hexString(s: String): Color = Color(0xFF000000L or (s.toLongOrNull(16) ?: 0L))
