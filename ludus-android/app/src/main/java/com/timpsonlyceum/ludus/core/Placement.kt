package com.timpsonlyceum.ludus.core

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt

// MARK: - SwiftUI placement in Compose
//
//   .position(x: 40, y: 80)       → Modifier.position(40f, 80f)        (points; the view's CENTRE
//                                    goes there, in its parent Box's top-left space — use it inside
//                                    a Box, as SwiftUI uses it inside a ZStack(alignment: .topLeading)
//                                    or GeometryReader)
//   .position(p) animated / per frame → Modifier.positionBy { Offset(x, y) }   (read state in the
//                                    lambda: only re-placement, no recomposition)
//   .offset(x:, y:)               → Modifier.offset(x.dp, y.dp)   (or offset { IntOffset } for state)
//   .frame(width: 10, height: 10) around overflowing effects → Modifier.position(...) then draw around
//                                    the centre: a positioned node may draw outside its bounds.

/** Centres this view at ([x], [y]) points in its parent (SwiftUI `.position`). */
fun Modifier.position(x: Float, y: Float): Modifier = layout { m, c ->
    val p = m.measure(c.copy(minWidth = 0, minHeight = 0))
    layout(c.maxWidth.coerceAtMost(p.width).coerceAtLeast(0), c.maxHeight.coerceAtMost(p.height).coerceAtLeast(0)) {
        p.place((x * density - p.width / 2f).roundToInt(), (y * density - p.height / 2f).roundToInt())
    }
}

fun Modifier.position(at: Offset): Modifier = position(at.x, at.y)

/** Centres this view at a point read at placement time (points) — for animated positions. */
fun Modifier.positionBy(at: () -> Offset): Modifier = layout { m, c ->
    val p = m.measure(c.copy(minWidth = 0, minHeight = 0))
    layout(c.maxWidth.coerceAtMost(p.width).coerceAtLeast(0), c.maxHeight.coerceAtMost(p.height).coerceAtLeast(0)) {
        val o = at()
        p.place((o.x * density - p.width / 2f).roundToInt(), (o.y * density - p.height / 2f).roundToInt())
    }
}

/**
 * Centres this view at a MOVING point (points), read in the graphics layer: no relayout and no
 * redraw of anything else, just the layer's translation — the cheapest way to fly a sprite (a
 * stone, a coin, a marker) per frame. Prefer it to [positionBy] for anything that animates.
 */
fun Modifier.layerPosition(at: () -> Offset): Modifier = this
    .position(0f, 0f)
    .graphicsLayer {
        val o = at()
        translationX = o.x * density
        translationY = o.y * density
    }

/** Lays the child out at its own size, ignoring the parent's max (SwiftUI `.fixedSize()`). */
fun Modifier.fixedSize(): Modifier = layout { m, c ->
    val p = m.measure(Constraints())
    layout(p.width.coerceAtMost(c.maxWidth), p.height.coerceAtMost(c.maxHeight)) {
        p.place((minOf(p.width, c.maxWidth) - p.width) / 2, (minOf(p.height, c.maxHeight) - p.height) / 2)
    }
}


/**
 * SwiftUI `.opacity` / `.scaleEffect` on a view whose drawing hangs outside its frame (a badge, a
 * shadow, a key's base): a `graphicsLayer` with [room] to spare on every side. A Compose layer whose
 * alpha is below 1 is drawn offscreen and CLIPPED to its bounds; SwiftUI never clips. The layer is
 * grown by [room] and the content put back where it was — the parent still lays out the original
 * size. (Plain `graphicsLayer { alpha = … }` is fine for anything that stays inside its frame.)
 */
fun Modifier.fadeLayer(room: androidx.compose.ui.unit.Dp, block: androidx.compose.ui.graphics.GraphicsLayerScope.() -> Unit): Modifier =
    this
        .layout { m, c ->
            val r = room.roundToPx()
            val p = m.measure(c.offset(2 * r, 2 * r))
            layout(maxOf(0, p.width - 2 * r), maxOf(0, p.height - 2 * r)) { p.place(-r, -r) }
        }
        .graphicsLayer(block)
        .padding(room)
