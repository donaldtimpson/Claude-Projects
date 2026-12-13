package com.timpsonlyceum.ludus.villa

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import kotlin.math.min

// MARK: - Drawing kit for the Counting Room and the Music Room (WingCountingArt.swift)
//
// Every piece in these two wings is drawn in a UNIT square (0…1 both ways, feet at y = 1) and scaled
// into the bottom-centred square of whatever frame it gets — the room's `WingSpot` box or a card.
// Strokes are turned into outlines in unit space (`coLine`), so line weights scale with the drawing.
//
// Android note: Skia's stroker approximates curves to a fixed tolerance (≈ ¼ unit), far too coarse
// for a 0…1 drawing, so the builder works in unit space × `CO_K` and the final transform divides it
// back out (the same picture, stroked at full precision).

internal const val CO_K = 1000f

internal fun coPt(x: Float, y: Float): Offset = Offset(x, y)

/** A path built in unit space (`COPath { p in … }`); every call takes unit coordinates. */
internal class COB {
    val p = Path()

    private fun k(q: Offset) = Offset(q.x * CO_K, q.y * CO_K)
    private fun k(r: Rect) = Rect(r.left * CO_K, r.top * CO_K, r.right * CO_K, r.bottom * CO_K)

    fun move(to: Offset) = p.moveTo(to.x * CO_K, to.y * CO_K)
    fun line(to: Offset) = p.lineTo(to.x * CO_K, to.y * CO_K)
    /** `addQuadCurve(to:control:)` — TO first, as Swift. */
    fun quad(to: Offset, control: Offset) = p.quadTo(k(to), k(control))
    /** `addCurve(to:control1:control2:)`. */
    fun curve(to: Offset, c1: Offset, c2: Offset) = p.curveTo(k(to), k(c1), k(c2))
    fun close() = p.close()
    fun addLines(pts: List<Offset>) = p.addLines(pts.map { k(it) })
    fun addEllipse(r: Rect) = p.addOval(k(r))
    fun addRect(r: Rect) = p.addRect(k(r))
    fun addRoundedRect(r: Rect, corner: Float) {
        val c = corner * CO_K
        p.addRoundRect(RoundRect(k(r), c, c))
    }
    /** Appends a unit-space path. */
    fun addPath(unit: Path) = p.addPath(unit.transformed(Matrix().apply { scale(CO_K, CO_K) }))

    /** `addPath(q.strokedPath(StrokeStyle(lineWidth: lw, …)))` of the unit path built in [build]. */
    fun stroked(lw: Float, cap: StrokeCap = StrokeCap.Butt, join: StrokeJoin = StrokeJoin.Miter, build: COB.() -> Unit) {
        val q = COB()
        q.build()
        p.addPath(strokedPath(q.p, lw * CO_K, cap, join))
    }

    /** A polyline of width `lw`, added as a filled outline. */
    fun coLine(pts: List<Offset>, lw: Float, cap: StrokeCap = StrokeCap.Round) =
        stroked(lw, cap, StrokeJoin.Round) { addLines(pts) }
    /** A quadratic curve of width `lw` (a → b, control c). */
    fun coQuad(a: Offset, c: Offset, b: Offset, lw: Float, cap: StrokeCap = StrokeCap.Round) =
        stroked(lw, cap) { move(a); quad(b, c) }
    /** A cubic curve of width `lw`. */
    fun coCurve(a: Offset, c1: Offset, c2: Offset, b: Offset, lw: Float) =
        stroked(lw, StrokeCap.Round) { move(a); curve(b, c1, c2) }
    fun coOval(x: Float, y: Float, w: Float, h: Float) = addEllipse(xywh(x, y, w, h))
    /** An oval by its centre and radii. */
    fun coDot(cx: Float, cy: Float, rx: Float, ry: Float = rx) = addEllipse(xywh(cx - rx, cy - ry, rx * 2, ry * 2))
    fun coBox(x: Float, y: Float, w: Float, h: Float, r: Float = 0f) {
        val rect = xywh(x, y, w, h)
        if (r > 0f) addRoundedRect(rect, r) else addRect(rect)
    }
    fun coPoly(pts: List<Offset>) { addLines(pts); close() }
    /** The outline of an oval (a ring of width `lw`). */
    fun coRing(cx: Float, cy: Float, rx: Float, ry: Float, lw: Float) =
        stroked(lw) { addEllipse(xywh(cx - rx, cy - ry, rx * 2, ry * 2)) }
}

/** `COPath { … }.path(in: r)`: the unit drawing scaled into the bottom-centred square of `r`. */
internal fun coPath(r: Rect, make: COB.() -> Unit): Path {
    val b = COB()
    b.make()
    val s = min(r.width, r.height)
    val m = Matrix()
    m.translate(r.center.x - s / 2, r.bottom - s)
    m.scale(s / CO_K, s / CO_K)
    return b.p.transformed(m)
}

/** `COPath { … }.fill(color)` in the frame `r`. */
internal fun WD.co(r: Rect, c: Color, make: COB.() -> Unit) = fill(coPath(r, make), c)

/** `COPath { … }.fill(gradient)` — the gradient spans the shape's frame `r`. */
internal fun WD.co(r: Rect, ink: Ink, make: COB.() -> Unit) = fill(coPath(r, make), ink, r)

/** A unit-space rect of the drawing in frame `r`, in points (for a moving part's `art`). */
internal fun coRect(r: Rect, x0: Float, y0: Float, x1: Float, y1: Float): Rect {
    val s = min(r.width, r.height)
    val ox = r.center.x - s / 2
    val oy = r.bottom - s
    return Rect(ox + x0 * s, oy + y0 * s, ox + x1 * s, oy + y1 * s)
}

/** The shared materials: bronze, iron, woods, ivory and cane, in the garden's fresco key. */
internal object COC {
    val bronze = hex(0xb7843f)
    val bronzeLt = hex(0xe3b866)
    val bronzeDk = hex(0x7a5024)
    val iron = hex(0x4a423c)
    val ironLt = hex(0x7d7268)
    val wood = hex(0x8d5a31)
    val woodLt = hex(0xb47c48)
    val woodDk = hex(0x5b371d)
    val ivory = hex(0xf1e5c6)
    val cane = hex(0xdcb86c)
    val caneDk = hex(0xa7823f)
    val red = hex(0xb8322a)
    val blue = hex(0x3f6f8f)
    val shadow = Color.Black.copy(alpha = 0.17f)
    fun bronzeFill(a: Offset = UP.topLeading, b: Offset = UP.bottomTrailing): LinearInk =
        LinearInk(listOf(bronzeLt, bronze, bronzeDk), a, b)
    val marbleFill: LinearInk get() = LinearInk(listOf(Fr.marble, Fr.marbleShade), UP.leading, UP.trailing)
}

/**
 * `COThumb(box:) { drawing }` in a `w × h` tile: the drawing (given its square frame side `s`, drawn
 * at the origin) scaled so its unit-space bounds `box` fill the tile, centred.
 */
internal fun WD.coThumb(box: Rect, w: Float, h: Float, drawing: WD.(Float) -> Unit) {
    val s = min(w * 0.96f / box.width, h * 0.96f / box.height)
    val cx = w / 2 + (0.5f - box.center.x) * s
    val cy = h / 2 + (0.5f - box.center.y) * s
    moved(cx - s / 2, cy - s / 2) { drawing(s) }
}

/** A soft four-point sparkle (for glints on bronze). */
internal fun coGlintPath(r: Rect): Path {
    val p = Path()
    val c = r.center
    val a = r.width / 2
    val b = r.width * 0.09f
    p.moveTo(c.x, c.y - a)
    p.quadTo(Offset(c.x + a, c.y), Offset(c.x + b, c.y - b))
    p.quadTo(Offset(c.x, c.y + a), Offset(c.x + b, c.y + b))
    p.quadTo(Offset(c.x - a, c.y), Offset(c.x - b, c.y + b))
    p.quadTo(Offset(c.x, c.y - a), Offset(c.x - b, c.y - b))
    return p
}
