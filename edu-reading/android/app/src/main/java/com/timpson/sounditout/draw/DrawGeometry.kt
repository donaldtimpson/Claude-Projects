package com.timpson.sounditout.draw

import com.timpson.sounditout.core.Pt
import kotlin.math.hypot

// Plain geometry for the Draw studio, kept free of Compose so the forgiving tracing
// rules can be tested on the JVM.

internal fun dist(a: Pt, b: Pt): Float = hypot(a.x - b.x, a.y - b.y)

/** Distance along a line to each of its points. */
internal fun arcLengths(pts: List<Pt>): List<Float> {
    val out = ArrayList<Float>(pts.size.coerceAtLeast(1))
    out.add(0f)
    for (k in 1 until pts.size) out.add(out.last() + dist(pts[k - 1], pts[k]))
    return out
}

/** SwiftUI `Path.contains` on a closed polygon: the non-zero winding rule (eoFill false). */
internal fun polygonContains(poly: List<Pt>, p: Pt): Boolean {
    if (poly.size < 3) return false
    var wn = 0
    for (i in poly.indices) {
        val a = poly[i]
        val b = poly[(i + 1) % poly.size]
        val cross = (b.x - a.x) * (p.y - a.y) - (p.x - a.x) * (b.y - a.y)
        if (a.y <= p.y) {
            if (b.y > p.y && cross > 0) wn += 1
        } else {
            if (b.y <= p.y && cross < 0) wn -= 1
        }
    }
    return wn != 0
}

object DrawShapes {
    /** The closed shape under a point, topmost first (given shapes too — the cloud). */
    fun shapeAt(u: Pt, picture: DrawPicture, choices: Map<Int, Int> = emptyMap()): Int? {
        val strokes = picture.strokes(choices)
        for (i in picture.parts.indices.reversed()) {
            if (!picture.parts[i].closed) continue
            val pts = strokes[i].firstOrNull()?.points ?: emptyList()
            if (polygonContains(pts, u)) return i
        }
        return null
    }

    /** A point inside shape `i` that no later shape covers (the wall, not the door). */
    fun openPoint(i: Int, picture: DrawPicture, strokes: List<List<Strokes.Stroke>>): Pt? {
        val pts = strokes[i].firstOrNull()?.points ?: return null
        if (pts.isEmpty()) return null
        val above = picture.parts.indices.filter { it > i && picture.parts[it].closed }
            .map { strokes[it].firstOrNull()?.points ?: emptyList() }
        val x0 = pts.minOf { it.x }; val x1 = pts.maxOf { it.x }
        val y0 = pts.minOf { it.y }; val y1 = pts.maxOf { it.y }
        val c = Pt((x0 + x1) / 2, (y0 + y1) / 2)
        val candidates = ArrayList<Pt>()
        for (gx in 0..8) for (gy in 0..8) {
            candidates.add(Pt(x0 + (x1 - x0) * gx / 8f, y0 + (y1 - y0) * gy / 8f))
        }
        return candidates
            .filter { p -> polygonContains(pts, p) && above.none { polygonContains(it, p) } }
            .minByOrNull { dist(it, c) }
    }
}
