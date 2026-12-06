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
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.timpson.sounditout.core.SavedDrawing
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
 */
internal suspend fun PointerInputScope.dragEvents(
    onMove: (Offset, Float) -> Unit,
    onEnd: (Offset, Float) -> Unit,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val start = down.position
        onMove(start, 0f)
        while (true) {
            val ev = awaitPointerEvent()
            val c = ev.changes.firstOrNull { it.id == down.id } ?: break
            val travel = (c.position - start).getDistance()
            if (!c.pressed) { onEnd(c.position, travel); break }
            if (c.positionChanged()) onMove(c.position, travel)
            c.consume()
        }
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
            Row(
                Modifier.weight(1f).horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp),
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
            val canUndo = state.history.isNotEmpty()
            Box(
                Modifier.size(52.dp)
                    .graphicsLayer { alpha = if (canUndo) 1f else 0.35f }
                    .background(Skin.live.card, CircleShape)
                    .then(if (canUndo) Modifier.plainButton("Undo") { ColourTools.undo(state, set) } else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, tint = Skin.live.cardInk, modifier = Modifier.size(24.dp))
            }
            Box(
                Modifier.size(64.dp)
                    .softShadow(Theme.go.copy(alpha = 0.4f), 6.dp, 3.dp, cornerRadius = 32.dp)
                    .background(Theme.go, CircleShape)
                    .plainButton("Finished", done),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(32.dp))
            }
        }
    }
}
