package com.timpson.sounditout.draw

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.timpson.sounditout.core.SavedDrawing
import com.timpson.sounditout.screens.DISABLED_ALPHA
import com.timpson.sounditout.ui.plainButton
import com.timpson.sounditout.ui.theme.Skin
import com.timpson.sounditout.ui.theme.Theme
import com.timpson.sounditout.ui.theme.hex
import com.timpson.sounditout.ui.theme.mixed
import com.timpson.sounditout.ui.theme.softShadow
import com.timpson.sounditout.ui.theme.systemSize

/**
 * SwiftUI `DragGesture(minimumDistance: 0)` for one finger: `onMove` fires on the
 * touch-down and on every movement (with the distance from where it began, in px),
 * `onEnd` when that finger lifts. Each touch is its own gesture.
 *
 * What iOS gives for free, done by hand here:
 *  • No touch slop: the down itself is a move, so a dot tap or a tiny stroke counts.
 *  • One finger: only the pointer that went down first is followed; a second finger
 *    (or a resting hand) never joins or bends the stroke.
 *  • Every sample: Android batches several touch samples into one frame; the
 *    in-between (historical) ones are fed through too, so a quick stroke isn't
 *    jagged and doesn't outrun the short reach the tracing allows per move.
 *  • A touch the system takes back (ACTION_CANCEL: a system gesture, a palm) ends with
 *    `onCancel`, not `onEnd`, so it never lands as a tap or a scribble — as a
 *    cancelled touch never reaches DragGesture.onEnded on iOS.
 */
internal suspend fun PointerInputScope.dragEvents(
    onMove: (Offset, Float) -> Unit,
    onEnd: (Offset, Float) -> Unit,
    onCancel: (Offset, Float) -> Unit = onEnd,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val drag = OneFingerDrag(down.position, onMove, onEnd, onCancel)
        while (!drag.over) {
            val ev = awaitPointerEvent()
            val c = ev.changes.firstOrNull { it.id == down.id }
            if (c == null) { drag.lost(); break }
            // ACTION_CANCEL reaches pointerInput as a synthetic lift that arrives already
            // consumed (SuspendingPointerInputModifierNode.onCancel); a real lift doesn't.
            val cancelled = !c.pressed && c.isConsumed
            @OptIn(ExperimentalComposeUiApi::class)
            val history = c.historical.map { it.position }
            drag.event(history, c.position, c.pressed, cancelled)
            c.consume()
        }
    }
}

/** The bookkeeping of one [dragEvents] touch, free of Compose so it can be tested. */
internal class OneFingerDrag(
    private val start: Offset,
    private val onMove: (Offset, Float) -> Unit,
    private val onEnd: (Offset, Float) -> Unit,
    private val onCancel: (Offset, Float) -> Unit,
) {
    var over = false; private set
    private var last = start

    init { onMove(start, 0f) }

    private fun move(p: Offset) {
        if (p == last) return
        last = p
        onMove(p, (p - start).getDistance())
    }

    /** One pointer event for the followed finger: its batched samples, then where it is now. */
    fun event(historical: List<Offset>, position: Offset, pressed: Boolean, cancelled: Boolean = false) {
        if (over) return
        if (cancelled) { over = true; onCancel(last, (last - start).getDistance()); return }
        for (h in historical) move(h)
        if (pressed) { move(position); return }
        over = true
        onEnd(position, (position - start).getDistance())
    }

    /** The finger vanished from the stream without an up: treat it as taken back. */
    fun lost() {
        if (over) return
        over = true
        onCancel(last, (last - start).getDistance())
    }
}

/** Crayons, stickers, undo and done — everything big enough for a small finger. */
@Composable
internal fun ColourTray(
    state: ColourState,
    get: () -> SavedDrawing,
    set: (SavedDrawing) -> Unit,
    stickers: List<DrawSticker>,
    fx: DrawFx,
    done: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(60.dp)) {
            val d = min(52.dp, (maxWidth - 12.dp) / Crayon.colours.size - 8.dp)
            Row(
                Modifier.fillMaxWidth().padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (c in Crayon.colours) {
                    val on = state.colour == c
                    val scale by animateFloatAsState(if (on) 1.12f else 1f, spring(0.6f, Spring.StiffnessMediumLow), label = "crayon")
                    Box(
                        Modifier.size(d)
                            .graphicsLayer { scaleX = scale; scaleY = scale }
                            .softShadow(Color.Black.copy(alpha = 0.12f), 3.dp, 2.dp, cornerRadius = d)
                            .plainButton { state.colour = c; fx.pick() },
                    ) {
                        Canvas(Modifier.size(d)) {
                            val r = size.minDimension / 2
                            drawCircle(hex(c), r)
                            if (on) {
                                drawCircle(Color.White, r, style = Stroke(4.dp.toPx()))
                                drawCircle(hex(c).mixed(Color.Black, 0.3), r + 3.dp.toPx(), style = Stroke(2.dp.toPx()))
                            } else {
                                drawCircle(hex(c).mixed(Color.Black, 0.3), r, style = Stroke(1.dp.toPx()))
                            }
                        }
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            // Whole stickers only (50 + 8 spacing, plus 4 + 4 padding = 58 each), as on
            // iOS: a sliver of the next one at the edge read as a rendering slip.
            BoxWithConstraints(Modifier.weight(1f)) {
                val n = maxOf(1, (maxWidth / 58.dp).toInt())
                Row(
                    Modifier.width(58.dp * n).horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (s in ColourTools.allStickers(stickers)) {
                        Box(
                            Modifier.size(50.dp)
                                .background(Skin.live.card, RoundedCornerShape(14.dp))
                                .plainButton(s.emoji) { ColourTools.add(s, state, get, set, fx) },
                            contentAlignment = Alignment.Center,
                        ) { Text(s.emoji, style = systemSize(30f)) }
                    }
                }
            }
            val canUndo = state.history.isNotEmpty()
            Box(
                Modifier.size(52.dp)
                    // iOS: .opacity(0.35) and .disabled, whose own dimming comes on top.
                    .graphicsLayer { alpha = if (canUndo) 1f else 0.35f * DISABLED_ALPHA }
                    .background(Skin.live.card, CircleShape)
                    .then(if (canUndo) Modifier.plainButton("Undo") { ColourTools.undo(state, set) } else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                UndoGlyph(Skin.live.cardInk)
            }
            Box(
                Modifier.size(64.dp)
                    .softShadow(Theme.go.copy(alpha = 0.4f), 6.dp, 3.dp, cornerRadius = 32.dp)
                    .background(Theme.go, CircleShape)
                    .plainButton("Finished", done),
                contentAlignment = Alignment.Center,
            ) {
                FinishedCheck(Color.White)
            }
        }
    }
}

/** SF `arrow.uturn.backward` at 20pt bold, measured off the iOS tray: an open
 *  arrowhead pointing left, a line out to the right, a half-turn down and a short
 *  line back. Material's Undo is a different shape (a curl with a filled head). */
@Composable
private fun UndoGlyph(ink: Color) {
    androidx.compose.foundation.Canvas(Modifier.size(52.dp)) {
        val u = 1.dp.toPx()
        // The glyph's box is 18.4 x 17.7pt; centred, a hair high as on iOS.
        val x0 = size.width / 2 - 9.2f * u
        val y0 = size.height / 2 - 9.4f * u
        fun pt(x: Float, y: Float) = androidx.compose.ui.geometry.Offset(x0 + x * u, y0 + y * u)
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(pt(6.3f, 0f).x, pt(6.3f, 0f).y)
            lineTo(pt(0f, 6.3f).x, pt(0f, 6.3f).y)
            lineTo(pt(6.3f, 12.6f).x, pt(6.3f, 12.6f).y)
            moveTo(pt(0f, 6.3f).x, pt(0f, 6.3f).y)
            lineTo(pt(12.7f, 6.3f).x, pt(12.7f, 6.3f).y)
            arcTo(
                androidx.compose.ui.geometry.Rect(pt(7.0f, 6.3f), pt(18.4f, 17.7f)),
                -90f, 180f, false,
            )
            lineTo(pt(7.7f, 17.7f).x, pt(7.7f, 17.7f).y)
        }
        drawPath(
            path, ink,
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = 2.9f * u,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                join = androidx.compose.ui.graphics.StrokeJoin.Round,
            ),
        )
    }
}

/** SF `checkmark` at 26pt heavy, measured off the iOS tray: Material's Check is a
 *  much lighter stroke. */
@Composable
private fun FinishedCheck(ink: Color) {
    androidx.compose.foundation.Canvas(Modifier.size(64.dp)) {
        val u = 1.dp.toPx()
        val cx = size.width / 2
        val cy = size.height / 2
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(cx - 10.3f * u, cy + 2.0f * u)
            lineTo(cx - 1.6f * u, cy + 10.0f * u)
            lineTo(cx + 11.0f * u, cy - 7.3f * u)
        }
        drawPath(
            path, ink,
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = 4.2f * u,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                join = androidx.compose.ui.graphics.StrokeJoin.Round,
            ),
        )
    }
}
