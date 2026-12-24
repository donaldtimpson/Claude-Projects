package com.timpsonlyceum.ludus.core

import com.timpsonlyceum.ludus.core.ludusSafeInsets
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.layout

// MARK: - Reusable views (LudusTheme.swift)
//
//   Button(action:) { … }.buttonStyle(.plain)         → Modifier.tap(label) { … }  (no ripple, as iOS)
//   … .buttonStyle(PressDip())                         → Modifier.pressDip(label) { … }  (sinks to 0.92 while held)
//   .accessibilityIdentifier("over.again")             → Modifier.testTag("over.again")  (shows as the
//                                                        resource-id in `uiautomator dump`: tap it by id)
//   Color.black.opacity(0.35).ignoresSafeArea()        → Modifier.bleedFill(Color.Black.opacity(0.35f))

/** A plain tap target with no ripple (SwiftUI `.buttonStyle(.plain)`), announced as a button. */
fun Modifier.tap(label: String? = null, enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    this
        .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier)
        .clickable(src, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
}

/** SwiftUI's disabled `.buttonStyle(.plain)` Button draws its whole label at 50 % opacity (measured on
 *  iOS 27: red over black → 128,0,0; the emoji fades with it), on top of any `.opacity` the code adds.
 *  Custom ButtonStyles don't (measured too), so this goes only where iOS has a plain Button. */
const val PLAIN_DISABLED_ALPHA = 0.5f

/** The fade of a disabled plain Button: put it before the label's background in the chain. */
fun Modifier.plainDisabled(enabled: Boolean): Modifier =
    if (enabled) this else this.graphicsLayer { alpha = PLAIN_DISABLED_ALPHA }

/** A button that dips to [scale] while pressed (the shell's `PressDip` style). */
fun Modifier.pressDip(label: String? = null, enabled: Boolean = true, scale: Float = 0.92f, onClick: () -> Unit): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val k by animateFloatAsState(if (pressed) scale else 1f, swiftSpring(0.2, 0.6), label = "dip")
    this
        .graphicsLayer { scaleX = k; scaleY = k }
        .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier)
        .clickable(src, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
}

/** Fills this view's bounds AND the safe-area insets around it (`.ignoresSafeArea()` on a colour). */
fun Modifier.bleedFill(color: Color): Modifier = composed {
    val d = LocalDensity.current
    val ins = ludusSafeInsets
    drawBehind {
        val l = ins.getLeft(d, layoutDirection).toFloat()
        val t = ins.getTop(d).toFloat()
        val r = ins.getRight(d, layoutDirection).toFloat()
        val b = ins.getBottom(d).toFloat()
        drawRect(color, Offset(-l, -t), Size(size.width + l + r, size.height + t + b))
    }
}

/** Lays this view out over the safe-area insets too (`.ignoresSafeArea()` on a view inside the
 *  safe area): it grows by the insets on every side and shifts so it covers the whole screen. */
fun Modifier.fullBleed(): Modifier = composed {
    val d = LocalDensity.current
    val ins = ludusSafeInsets
    layout { m, c ->
        val l = ins.getLeft(d, layoutDirection)
        val t = ins.getTop(d)
        val r = ins.getRight(d, layoutDirection)
        val b = ins.getBottom(d)
        val w = if (c.hasBoundedWidth) c.maxWidth + l + r else c.maxWidth
        val h = if (c.hasBoundedHeight) c.maxHeight + t + b else c.maxHeight
        val p = m.measure(androidx.compose.ui.unit.Constraints.fixed(w, h))
        layout(c.maxWidth, c.maxHeight) { p.place(-l, -t) }
    }
}

/** `.ignoresSafeArea(edges: .bottom)`: laid out taller by the bottom inset, so it runs on under the
 *  gesture bar (a play area whose pieces rise from the screen's bottom edge). */
fun Modifier.bottomBleed(): Modifier = composed {
    val d = LocalDensity.current
    val ins = ludusSafeInsets
    layout { m, c ->
        val b = ins.getBottom(d)
        val h = if (c.hasBoundedHeight) c.maxHeight + b else c.maxHeight
        val p = m.measure(androidx.compose.ui.unit.Constraints.fixed(c.maxWidth, h))
        layout(c.maxWidth, c.maxHeight) { p.place(0, 0) }
    }
}

/** The house background (Tyrian purple field). */
@Composable
fun LudusBackground(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().drawBehind {
        drawRect(Brush.verticalGradient(listOf(colorHex(Lu.ground), colorHex(Lu.ground2))))
        val k = density
        drawRect(Brush.radialGradient(listOf(colorHex(Lu.grape).opacity(0.22f), Color.Transparent),
            center = Offset(size.width * 0.85f, size.height * -0.05f), radius = 460f * k))
        drawRect(Brush.radialGradient(listOf(colorHex(Lu.sky).opacity(0.15f), Color.Transparent),
            center = Offset(size.width * 0.05f, size.height * 1.05f), radius = 460f * k))
    })
}

/** The gold 3-D button ("KEEP PLAYING"). */
@Composable
fun LudusButton(
    title: String,
    modifier: Modifier = Modifier,
    fill: List<Int> = listOf(Lu.gold, Lu.tangerine),
    shadow: Int = 0xb96b1e,
    fullWidth: Boolean = false,
    onClick: () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val sink by animateFloatAsState(if (pressed) 5f else 0f, if (pressed) easeOut(0.06) else easeOut(0.12), label = "ledge")
    val radius = 16.dp
    val ledge = 5.dp
    Box(
        modifier
            .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier)
            .dropShadow(RoundedCornerShape(radius), Color.Black.opacity(0.28f), 10.dp, y = 7.dp)
            // The darker 3-D base ledge, under the face.
            .drawBehind {
                val r = radius.toPx()
                drawRoundRect(colorHex(shadow), Offset(0f, ledge.toPx()), Size(size.width, size.height - ledge.toPx()), CornerRadius(r))
            }
            .clickable(src, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = title },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier)
                .graphicsLayer { translationY = sink * density }
                .drawBehind {
                    val r = radius.toPx()
                    drawRoundRect(Brush.verticalGradient(fill.map { colorHex(it) }), cornerRadius = CornerRadius(r))
                    drawRoundRect(Brush.verticalGradient(listOf(Color.White.opacity(0.55f), Color.Transparent)),
                        cornerRadius = CornerRadius(r), style = Stroke(1.dp.toPx()))
                }
                .padding(vertical = 15.dp, horizontal = 40.dp),
            contentAlignment = Alignment.Center,
        ) {
            LuText(title.uppercase(), luSerif(20f, FontWeight.Black).tracking(1.5f), colorHex(0x3a2708), maxLines = 1, align = TextAlign.Center)
        }
    }
}

/** Close (✕) button shared by every full-screen game — 44 pt, a full fingertip. */
@Composable
fun LudusCloseButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.size(44.dp).luGlass(12.dp).tap("Close", onClick = onClick).testTag("close"),
        contentAlignment = Alignment.Center,
    ) {
        Symbol("xmark", 18f, colorHex(Lu.inkDim), weight = Heavy)
    }
}

/** Lives display — 3 hearts filling/emptying, in a HUD-height pill. */
@Composable
fun HeartsRow(hearts: Int, modifier: Modifier = Modifier, maxHearts: Int = 3) {
    Row(
        modifier.height(46.dp).luGlass(14.dp).padding(horizontal = 10.dp).semantics { contentDescription = "$hearts hearts" },
        horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in 0 until maxHearts) {
            val on = i < hearts
            val k by animateFloatAsState(if (on) 1f else 0.85f, swiftSpring(0.3, 0.5), label = "heart")
            Symbol(if (on) "heart.fill" else "heart", 18f, if (on) colorHex(Lu.coral) else Color.White.opacity(0.4f),
                Modifier.graphicsLayer { scaleX = k; scaleY = k }, weight = FontWeight.Bold)
        }
    }
}

/** The stat pills used in game HUDs (SCORE / DENARII / etc.). */
@Composable
fun StatPill(label: String, value: String, modifier: Modifier = Modifier, valueHex: Int = Lu.ink) {
    Column(modifier.luGlass(14.dp).padding(horizontal = 12.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp)) {
        LuText(label, luFont(9f, Heavy).tracking(1.4f), colorHex(Lu.inkDim))
        LuText(value, luFont(20f).mono(), colorHex(valueHex))
    }
}

/** Flanks its content with gold laurel branches — the house frame for a title or rank. */
@Composable
fun LaurelFrame(modifier: Modifier = Modifier, color: Int = Lu.gold, size: Float = 24f, spacing: Dp = 8.dp, content: @Composable () -> Unit) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(spacing), verticalAlignment = Alignment.CenterVertically) {
        Symbol("laurel.leading", size, colorHex(color), weight = FontWeight.SemiBold)
        content()
        Symbol("laurel.trailing", size, colorHex(color), weight = FontWeight.SemiBold)
    }
}

