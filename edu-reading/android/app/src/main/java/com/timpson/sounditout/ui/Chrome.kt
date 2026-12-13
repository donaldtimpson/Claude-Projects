package com.timpson.sounditout.ui

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material3.Icon
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.timpson.sounditout.ui.theme.Skin
import com.timpson.sounditout.ui.theme.Theme
import com.timpson.sounditout.ui.theme.softShadow

// Port of Chrome.swift, plus BackChevron / GlassCircle from CardStack.swift (every
// screen needs them, so they live with the core).

/**
 * A child swipes a card sideways to change it, and the system reads a swipe from
 * the edge as "go back". The two gestures overlap, so a slightly-too-far swipe
 * throws them out of the deck. On iOS the edge gesture is switched off; on Android
 * the equivalent is excluding the area from system gestures (Android caps this at
 * 200dp of height per edge, so apply it to the card / drag area itself). The back
 * chevron (and the system back BUTTON) stay as the way out.
 *
 * Use on any element where a horizontal drag means something to the child.
 */
fun Modifier.noBackSwipe(): Modifier = this.systemGestureExclusion()

/** The disc behind the adult controls. iOS 26 draws it as Liquid Glass
 *  (`.glassEffect(.regular)`), which picks light or dark from what is behind it:
 *  measured on the simulator, every world gets a bright frosted disc (about 60% white
 *  over the ground, even the snow and reef nights). Space was once measured smoky, but
 *  re-measured side by side (iOS 27 Simulator, a deck and Rhyme Time) it is the same
 *  bright frosted disc, about 55% white over the night sky. A wide soft shadow. */
fun Modifier.glassCircle(): Modifier = this
    .softShadow(Color.Black.copy(alpha = 0.10f), 10.dp, 3.dp, cornerRadius = 100.dp)
    .drawBehind {
        drawCircle(Color.White.copy(alpha = if (Skin.live.isDark) 0.58f else 0.8f))
        drawCircle(
            Color.White.copy(alpha = 0.6f),
            radius = size.minDimension / 2 - 0.25.dp.toPx(),
            style = Stroke(0.5.dp.toPx()),
        )
    }
    .clip(CircleShape)

/** The way out of a deck. Translucent on purpose: the card fills most of the
 *  screen, so a solid disc would punch a hole in the picture.
 *  Usual placement: `Modifier.align(TopStart).padding(start = 10.dp, top = 6.dp)`
 *  inside the safe area. Default action: LocalNav.current.back(). */
@Composable
fun BackChevron(
    modifier: Modifier = Modifier,
    action: (() -> Unit)? = null,
    // The navigation bar's own back button (iOS 26) is a 44pt disc with a larger chevron.
    diameter: androidx.compose.ui.unit.Dp = 42.dp,
    glyph: androidx.compose.ui.unit.Dp = 20.dp,
) {
    val nav = LocalNav.current
    Box(
        modifier
            .size(diameter)      // a full touch target
            .glassCircle()
            // Never takes input focus: when the gate's answer field goes away (or
            // after a hardware key), focus landed here and Material's focus overlay
            // greyed out the white disc. System Back and TalkBack still reach it.
            .focusProperties { canFocus = false }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true),
            ) { (action ?: { nav.back() })() }
            .semantics { contentDescription = "Back" },
        contentAlignment = Alignment.Center,
    ) {
        // SF chevron.left, 18pt semibold: 9 x 15pt overall with a 2.7pt round-capped
        // stroke, sitting 1.3pt left of centre. Drawn, because Material's
        // ArrowBackIos is a thinner, filled shape. `glyph` 20 is that size.
        val ink = Skin.live.cardInk
        androidx.compose.foundation.Canvas(Modifier.size(glyph)) {
            val k = size.width / 20.dp.toPx()
            val u = 1.dp.toPx() * k
            val cx = size.width / 2 - 1.3f * u
            val cy = size.height / 2
            val p = androidx.compose.ui.graphics.Path().apply {
                moveTo(cx + 3.15f * u, cy - 6.3f * u)
                lineTo(cx - 3.15f * u, cy)
                lineTo(cx + 3.15f * u, cy + 6.3f * u)
            }
            drawPath(
                p, ink,
                style = Stroke(
                    width = 2.7f * u,
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    join = androidx.compose.ui.graphics.StrokeJoin.Round,
                ),
            )
        }
    }
}

/** NavInk on iOS: the status-bar ink follows the world (light icons on the night skies). */
@Composable
fun SystemBarsInk() {
    val view = LocalView.current
    val dark = Skin.live.isDark
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val c = WindowCompat.getInsetsController(window, view)
            c.isAppearanceLightStatusBars = !dark
            c.isAppearanceLightNavigationBars = !dark
        }
    }
}

/**
 * SwiftUI `.buttonStyle(.plain)`: no decoration, the label just dims while pressed.
 * Every tappable card / tile in the app uses this rather than a Material ripple.
 */
@Composable
fun Modifier.plainButton(label: String? = null, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    return this
        .graphicsLayer { alpha = if (pressed) 0.75f else 1f }
        .clickable(interactionSource = source, indication = null, onClick = onClick)
        .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier)
}

/** SF `speaker.wave.2.circle.fill`: a filled disc with the speaker KNOCKED OUT of
 *  it, so the ground shows through the glyph (it is not drawn white). The glyph is
 *  0.57 x 0.45 of the disc, as measured on iOS. */
@Composable
fun SpeakerCircleFill(diameter: androidx.compose.ui.unit.Dp, tint: Color, modifier: Modifier = Modifier) {
    val painter = androidx.compose.ui.graphics.vector.rememberVectorPainter(Icons.AutoMirrored.Rounded.VolumeUp)
    androidx.compose.foundation.Canvas(modifier.size(diameter)) {
        drawIntoCanvas { c ->
            c.saveLayer(androidx.compose.ui.geometry.Rect(androidx.compose.ui.geometry.Offset.Zero, size), androidx.compose.ui.graphics.Paint())
            drawCircle(tint)
            val g = size.minDimension * 0.625f
            c.saveLayer(
                androidx.compose.ui.geometry.Rect(androidx.compose.ui.geometry.Offset.Zero, size),
                androidx.compose.ui.graphics.Paint().apply { blendMode = androidx.compose.ui.graphics.BlendMode.DstOut },
            )
            translate((size.width - g) / 2, (size.height - g) / 2) {
                with(painter) { draw(androidx.compose.ui.geometry.Size(g, g), colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(Color.Black)) }
            }
            c.restore()
            c.restore()
        }
    }
}

/** SF `speaker.wave.3.fill` at 40pt, measured off the iOS Find It prompt: a rounded
 *  box and a cone, then three arcs. Material's VolumeUp has two waves. Drawn in a
 *  60 x 50 box; `scale` 1 is the 40pt glyph. */
@Composable
fun SpeakerWave3(tint: Color, modifier: Modifier = Modifier, scale: Float = 1f) {
    androidx.compose.foundation.Canvas(modifier) {
        val u = 1.dp.toPx() * scale
        val cx = size.width / 2
        val cy = size.height / 2
        fun o(x: Float, y: Float) = androidx.compose.ui.geometry.Offset(cx + x * u, cy + y * u)
        drawRoundRect(
            tint, topLeft = o(-26.5f, -7.5f),
            size = androidx.compose.ui.geometry.Size(11f * u, 15f * u),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.5f * u),
        )
        val cone = androidx.compose.ui.graphics.Path().apply {
            moveTo(o(-16.5f, -7.5f).x, o(-16.5f, -7.5f).y)
            lineTo(o(-5.2f, -16.6f).x, o(-5.2f, -16.6f).y)
            lineTo(o(-3.4f, -15.4f).x, o(-3.4f, -15.4f).y)
            lineTo(o(-3.4f, 15.4f).x, o(-3.4f, 15.4f).y)
            lineTo(o(-5.2f, 16.6f).x, o(-5.2f, 16.6f).y)
            lineTo(o(-16.5f, 7.5f).x, o(-16.5f, 7.5f).y)
            close()
        }
        drawPath(cone, tint)
        drawPath(cone, tint, style = Stroke(1.2f * u, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        val arcCx = -3.7f
        for ((r, sweep) in listOf(9.9f to 59f, 19.2f to 43f, 28.5f to 38f)) {
            drawArc(
                tint, startAngle = -sweep, sweepAngle = 2 * sweep, useCenter = false,
                topLeft = o(arcCx - r, -r),
                size = androidx.compose.ui.geometry.Size(2 * r * u, 2 * r * u),
                style = Stroke(3f * u, cap = androidx.compose.ui.graphics.StrokeCap.Round),
            )
        }
    }
}
