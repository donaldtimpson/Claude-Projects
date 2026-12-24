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
import androidx.compose.ui.composed
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.runtime.setValue
import com.timpson.sounditout.ui.theme.mixed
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
///
/// On a light page the glass is the page itself, lifted a little (about 30% white),
/// with the pattern behind it blurred away and a dark hairline rim: measured side by
/// side on the classroom decks. Android cannot blur what is behind a view, so the
/// disc is painted opaque in the colour of the ground at its own height (the world's
/// sky gradient, tinted like the deck's ground), then lifted the same way.
fun Modifier.glassCircle(): Modifier = composed {
    val view = androidx.compose.ui.platform.LocalView.current
    var mid by androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0.1f) }
    val world = Skin.live.world
    val accent = com.timpson.sounditout.ui.theme.GroundTint.accent
    val dark = Skin.live.isDark
    this
        .onGloballyPositioned { c ->
            val h = view.height.takeIf { it > 0 } ?: return@onGloballyPositioned
            mid = ((c.positionInWindow().y + c.size.height / 2f) / h).coerceIn(0f, 1f)
        }
        .drawBehind {
            val sky = world.sky.map { com.timpson.sounditout.ui.theme.hex(it) }
            val f = mid * (sky.size - 1)
            val i = f.toInt().coerceAtMost(sky.size - 2).coerceAtLeast(0)
            var ground = if (sky.size == 1) sky[0] else androidx.compose.ui.graphics.lerp(sky[i], sky[i + 1], (f - i).coerceIn(0f, 1f))
            if (accent != null) ground = ground.mixed(accent, 0.14)
            // On a dark world the iOS glass is see-through: over the night sky it reads as
            // a pale lilac, and where it overlaps a card the card's colour shows through.
            // A faintly lilac white at about 55% over whatever is beneath gives the same colours
            // (measured side by side on the Space deck), so there it is translucent.
            if (dark) drawCircle(Color(0xFFF4EEFF).copy(alpha = 0.55f))
            else drawCircle(androidx.compose.ui.graphics.lerp(ground, Color.White, 0.3f))
            // The rim: a dark hairline, lit along its inner edge.
            drawCircle(
                Color.Black.copy(alpha = if (dark) 0.12f else 0.2f),
                radius = size.minDimension / 2 - 0.3.dp.toPx(),
                style = Stroke(0.6.dp.toPx()),
            )
            drawCircle(
                Color.White.copy(alpha = 0.55f),
                radius = size.minDimension / 2 - 1.dp.toPx(),
                style = Stroke(0.6.dp.toPx()),
            )
        }
        .clip(CircleShape)
}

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

/** NavInk on iOS: the status-bar ink follows the world (light icons on the night skies).
 *  And, as an iPhone does, a phone on its side hides the status bar: the screen is
 *  short that way, and the cards and pages get the height back (a swipe from the
 *  top edge still shows it). Tablets keep it, as an iPad does. */
@Composable
fun SystemBarsInk() {
    val view = LocalView.current
    val dark = Skin.live.isDark
    val config = androidx.compose.ui.platform.LocalConfiguration.current
    val phoneOnSide = config.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE &&
        config.smallestScreenWidthDp < 600
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val c = WindowCompat.getInsetsController(window, view)
            c.isAppearanceLightStatusBars = !dark
            c.isAppearanceLightNavigationBars = !dark
            c.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (phoneOnSide) c.hide(androidx.core.view.WindowInsetsCompat.Type.statusBars())
            else c.show(androidx.core.view.WindowInsetsCompat.Type.statusBars())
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
 *  it, so the ground shows through the glyph (it is not drawn white). */
@Composable
fun SpeakerCircleFill(diameter: androidx.compose.ui.unit.Dp, tint: Color, modifier: Modifier = Modifier) =
    SpeakerCircleGlyph(diameter, tint, modifier)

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
