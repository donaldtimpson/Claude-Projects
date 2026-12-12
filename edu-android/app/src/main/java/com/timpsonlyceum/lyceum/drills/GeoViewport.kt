package com.timpsonlyceum.lyceum.drills

import androidx.compose.ui.geometry.Rect
import kotlin.math.max
import kotlin.math.min

/**
 * Which slice of the atlas to draw for a given target — iOS `GeoMapDiagram`'s
 * viewport maths, ported line for line so a country frames the same on both.
 *
 * The whole world at once makes Romania a three-pixel speck, so the map zooms to
 * a window around the target instead. The window is sized from the *target's own*
 * span rather than a fraction of the atlas, so a far-flung inset — Alaska,
 * Hawaii — doesn't inflate the zoom for every other region.
 *
 * `focus` on a region is the bounding box of its largest landmass, deliberately
 * ignoring exclaves, which is why France doesn't frame itself around French
 * Guiana.
 */
object GeoViewport {

    /**
     * The identify drills' window: padded room for neighbours, so the answer is
     * readable but the shape still has to be recognised against its surroundings.
     */
    fun settled(map: GeoMapData, targetId: String, aspect: Float): Rect {
        val focus = map.region(targetId)?.focusRect ?: return map.viewBox
        return window(map.viewBox, focus, aspect, pad = 3.5f)
    }

    /** Per-atlas zoom knobs for tap-to-locate, in viewBox units. */
    private data class LocateZoom(val min: Float, val max: Float, val mult: Float)

    private fun locateZoom(kind: GeoMapKind) = when (kind) {
        // viewBox ~1012 wide
        GeoMapKind.WORLD -> LocateZoom(min = 380f, max = 700f, mult = 4.0f)
        // viewBox ~317 wide; the Lower 48 is ~148
        GeoMapKind.US_STATES -> LocateZoom(min = 60f, max = 240f, mult = 3.0f)
    }

    /**
     * The tap-to-locate window: a regional view that gives orienting neighbours
     * without handing over the answer. The target is placed deliberately
     * OFF-centre, at a spot derived from its own id, because a target always in
     * the middle can be found without knowing any geography.
     */
    fun locate(map: GeoMapData, targetId: String, kind: GeoMapKind, aspect: Float): Rect {
        val vb = map.viewBox
        val f = map.region(targetId)?.focusRect ?: return vb
        val z = locateZoom(kind)

        var w = (max(f.width, f.height * aspect) * z.mult).coerceIn(z.min, z.max)
        w = min(w, vb.width)
        var h = w / aspect
        if (h > vb.height) {
            h = vb.height
            w = min(h * aspect, vb.width)
        }

        val px = 0.30f + 0.40f * seededFrac(targetId, 1)
        val py = 0.30f + 0.40f * seededFrac(targetId, 2)
        val x = if (w >= vb.width) vb.left else min(max(f.center.x - px * w, vb.left), vb.right - w)
        val y = if (h >= vb.height) vb.top else min(max(f.center.y - py * h, vb.top), vb.bottom - h)
        return Rect(x, y, x + w, y + h)
    }

    /** A padded, aspect-correct window around a rect, clamped to the atlas. */
    fun window(vb: Rect, rect: Rect, aspect: Float, pad: Float): Rect {
        var w = max(rect.width, rect.height * aspect) * pad
        w = min(max(w, vb.width * 0.16f), vb.width)
        val h = min(w / aspect, vb.height)
        val w2 = min(w, h * aspect)   // keep the aspect if the height got capped
        val x = if (w2 >= vb.width) vb.left else min(max(rect.center.x - w2 / 2f, vb.left), vb.right - w2)
        val y = if (h >= vb.height) vb.top else min(max(rect.center.y - h / 2f, vb.top), vb.bottom - h)
        return Rect(x, y, x + w2, y + h)
    }

    /** Keep a viewport inside the atlas: shrink to fit if larger, then slide inside. */
    fun clamp(vb: Rect, r: Rect): Rect {
        val w = min(r.width, vb.width)
        val h = min(r.height, vb.height)
        val x = if (w >= vb.width) vb.left else min(max(r.left, vb.left), vb.right - w)
        val y = if (h >= vb.height) vb.top else min(max(r.top, vb.top), vb.bottom - h)
        return Rect(x, y, x + w, y + h)
    }

    /**
     * The zoomed-out window a fly between two targets passes through, or null when
     * the two are close enough to glide straight (iOS `flyBetween`). Built from the
     * union of the two viewports, so it is never smaller than either end: always
     * zoom out then in, never in then out.
     */
    fun bridge(vb: Rect, current: Rect, target: Rect, aspect: Float): Rect? {
        val union = Rect(
            min(current.left, target.left), min(current.top, target.top),
            max(current.right, target.right), max(current.bottom, target.bottom),
        )
        val b = window(vb, union, aspect, pad = 1.05f)
        return if (b.width <= max(current.width, target.width) * 1.15f) null else b
    }

    /**
     * A stable 0..1 from a string — iOS's exact 64-bit FNV-1a variant, so a
     * target sits at the same off-centre spot on both platforms.
     */
    private fun seededFrac(s: String, salt: Int): Float {
        val prime = 1099511628211UL
        var h: ULong = 1469598103934665603UL + salt.toULong() * prime
        for (b in s.toByteArray(Charsets.UTF_8)) {
            h = (h xor (b.toInt() and 0xFF).toULong()) * prime
        }
        return (h % 1000UL).toFloat() / 1000f
    }
}
