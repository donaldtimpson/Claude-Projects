package com.timpson.sounditout.screens

import com.timpson.sounditout.ui.noLoneLastWord
import com.timpson.sounditout.ui.safeArea
import androidx.compose.runtime.remember

import androidx.compose.runtime.getValue

import androidx.compose.foundation.layout.offset

import androidx.compose.ui.semantics.Role

import androidx.compose.foundation.interaction.MutableInteractionSource

import androidx.compose.foundation.selection.toggleable

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timpson.sounditout.ui.BackChevron
import com.timpson.sounditout.ui.EdgeFrost
import com.timpson.sounditout.ui.frostSource
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.verticalScroll
import com.timpson.sounditout.ui.plainButton
import com.timpson.sounditout.ui.theme.Theme
import com.timpson.sounditout.ui.theme.andika
import com.timpson.sounditout.ui.theme.softShadow

// Small shared pieces for My World, the profile screens and the grown-ups' area:
// SwiftUI's inline navigation title, adaptive grids, grayscale, dashed strokes,
// the segmented Picker and the tinted Toggle.

/** The inline navigation bar title (`.navigationBarTitleDisplayMode(.inline)`): system 17 semibold. */
internal val navTitleStyle = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold)

/**
 * A pushed screen with an inline title: the ground fills the window, a 44pt bar
 * holds the back chevron and the centred title, and the content sits below.
 * `leading`/`trailing` replace the chevron / add a right-hand item (a sheet's
 * Cancel and Done).
 */
@Composable
internal fun TitledPage(
    title: String,
    ground: @Composable () -> Unit,
    titleColor: Color,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    /** Shown inside a sheet (which already sits below the status bar): the bar starts at the sheet's top. */
    sheet: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val layer = androidx.compose.ui.graphics.rememberGraphicsLayer()
    val scrolled = remember { androidx.compose.runtime.mutableStateOf(false) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    // In a sheet, iOS's toolbar row sits 16 pt below the sheet's top edge.
    val top = if (sheet) 16.dp else with(density) { WindowInsets.safeArea.getTop(density).toDp() }
    // The bar's items centre 22pt below the safe area (a 44pt row); the content
    // starts 54pt down — but it scrolls UNDER the bar, which frosts what passes
    // beneath it, as iOS 26's navigation bar does.
    val bar = remember(top) { BarState(top + 54.dp, scrolled) }
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().frostSource(layer)) {
            ground()
            androidx.compose.runtime.CompositionLocalProvider(LocalBar provides bar) {
                Column(
                    Modifier.fillMaxSize().windowInsetsPadding(
                        WindowInsets.safeArea.only(
                            androidx.compose.foundation.layout.WindowInsetsSides.Horizontal +
                                androidx.compose.foundation.layout.WindowInsetsSides.Bottom
                        )
                    ),
                ) { content() }
            }
        }
        // iOS 26's edge effect reaches a little below the bar itself, so a line of
        // text just under the bar is frosted rather than left sharp.
        EdgeFrost(layer, bar.inset + 14.dp, on = scrolled.value, hard = true)
        Box(
            Modifier.fillMaxWidth()
                .then(
                    if (sheet) Modifier.padding(top = top).windowInsetsPadding(WindowInsets.safeArea.only(androidx.compose.foundation.layout.WindowInsetsSides.Horizontal))
                    else Modifier.windowInsetsPadding(WindowInsets.safeArea)
                )
                .height(54.dp)
        ) {
            Box(Modifier.fillMaxWidth().height(44.dp)) {
                Text(
                    title, style = navTitleStyle, color = titleColor, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = 90.dp),
                )
                // The back button is iOS 26's 44pt glass disc, 16pt in.
                Box(Modifier.align(Alignment.CenterStart).padding(start = 16.dp)) {
                    if (leading != null) leading() else BackChevron(diameter = 44.dp, glyph = 24.dp)
                }
                if (trailing != null) Box(Modifier.align(Alignment.CenterEnd).padding(end = 16.dp)) { trailing() }
            }
        }
    }
}

/** What a [TitledPage]'s content needs to scroll under the bar: how far down the
 *  content starts, and where to say it has scrolled (which turns the frost on). */
internal class BarState(val inset: Dp, val scrolled: androidx.compose.runtime.MutableState<Boolean>)

internal val LocalBar = androidx.compose.runtime.staticCompositionLocalOf<BarState?> { null }

/** `verticalScroll` for a [TitledPage]'s content: starts below the bar, scrolls under it. */
@Composable
internal fun Modifier.barScroll(state: androidx.compose.foundation.ScrollState = androidx.compose.foundation.rememberScrollState()): Modifier {
    val bar = LocalBar.current ?: return verticalScroll(state)
    androidx.compose.runtime.LaunchedEffect(state, bar) {
        androidx.compose.runtime.snapshotFlow { state.value > 0 }.collect { bar.scrolled.value = it }
    }
    return verticalScroll(state).padding(top = bar.inset)
}

/** A lazy list or grid inside a [TitledPage]: the top content padding it needs. */
@Composable
internal fun barTopPadding(): Dp = LocalBar.current?.inset ?: 0.dp

/** A lazy list or grid inside a [TitledPage] says whether it has scrolled. */
@Composable
internal fun ReportBarScroll(scrolled: () -> Boolean) {
    val bar = LocalBar.current ?: return
    androidx.compose.runtime.LaunchedEffect(bar) {
        androidx.compose.runtime.snapshotFlow { scrolled() }.collect { bar.scrolled.value = it }
    }
}

/** A toolbar text button (a sheet's Cancel / Done). iOS 26 draws each in its own
 *  42pt glass capsule, the label regular 17pt in the bar tint: HomeView's go green.
 *  (A soft ink, #5E6B73, was measured from a `-screen` debug launch, whose stack is
 *  tinted with the theme accent instead; reached from Home, as a child does, it is green.) */
@Composable
internal fun BarButton(label: String, bold: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier
            .height(42.dp)
            .softShadow(Color.Black.copy(alpha = 0.08f), 10.dp, 3.dp, cornerRadius = 100.dp)
            .background(Color.White.copy(alpha = 0.7f), RoundedCornerShape(50))
            .plainButton(label, onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = TextStyle(fontSize = 17.sp, fontWeight = if (bold) FontWeight.Medium else FontWeight.Normal),
            color = barTint,
        )
    }
}

// HomeView sets .tint(Theme.go) on the NavigationStack, so bar buttons, cursors and
// alert buttons everywhere under it take the go green rather than system blue.
internal val barTint = Theme.go

/**
 * SwiftUI `GridItem(.adaptive(minimum:), spacing:)`: as many columns of at least
 * `min` as fit, sharing the width; `rowSpacing` is the LazyVGrid's own spacing.
 */
@Composable
internal fun <T> AdaptiveCells(
    items: List<T>, min: Dp, spacing: Dp, rowSpacing: Dp,
    cell: @Composable (T) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val n = maxOf(1, ((maxWidth + spacing) / (min + spacing)).toInt())
        val w = (maxWidth - spacing * (n - 1)) / n
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(rowSpacing)) {
            items.chunked(n).forEach { row ->
                // LazyVGrid centres each cell in its row.
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing), verticalAlignment = Alignment.CenterVertically) {
                    row.forEach { Box(Modifier.width(w), contentAlignment = Alignment.Center) { cell(it) } }
                }
            }
        }
    }
}

/** SwiftUI `.grayscale(1)` when `on`: draws the content through a zero-saturation filter. */
internal fun Modifier.desaturated(on: Boolean): Modifier = if (!on) this else drawWithContent {
    val paint = Paint().apply { colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) }
    drawIntoCanvas { c ->
        c.saveLayer(androidx.compose.ui.geometry.Rect(Offset.Zero, size), paint)
        drawContent()
        c.restore()
    }
}

/** A rounded-rect stroke, dashed when `dash` is given (`StrokeStyle(lineWidth:dash:)`). */
internal fun Modifier.roundStroke(color: Color, width: Dp, radius: Dp, dash: List<Float>? = null): Modifier =
    drawBehind {
        val w = width.toPx()
        val effect = dash?.let { d -> PathEffect.dashPathEffect(d.map { it * density }.toFloatArray()) }
        drawRoundRect(
            color = color,
            topLeft = Offset(w / 2, w / 2),
            size = androidx.compose.ui.geometry.Size(size.width - w, size.height - w),
            cornerRadius = CornerRadius(radius.toPx() - w / 2),
            style = Stroke(width = w, pathEffect = effect),
        )
    }

/** The iOS 26 segmented Picker: a grey capsule track, the chosen segment a white
 *  capsule inset 2pt, no dividers, the chosen label medium and the rest regular. */
@Composable
internal fun <T> Segmented(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    val track = Color(0xFF767680).copy(alpha = 0.12f)
    Row(
        Modifier.fillMaxWidth().height(32.dp)
            .background(track, RoundedCornerShape(50))
            .padding(2.dp),
    ) {
        options.forEach { o ->
            val on = o == selected
            Box(
                Modifier.weight(1f).fillMaxSize()
                    .then(
                        if (on) Modifier
                            .softShadow(Color.Black.copy(alpha = 0.06f), 3.dp, 1.dp, 100.dp)
                            .background(Color.White, RoundedCornerShape(50))
                        else Modifier
                    )
                    .plainButton(label(o)) { if (!on) onSelect(o) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label(o),
                    style = TextStyle(fontSize = 14.sp, fontWeight = if (on) FontWeight.Medium else FontWeight.Normal),
                    color = Color.Black, maxLines = 1,
                )
            }
        }
    }
}

/** `Toggle(isOn:) { label }.tint(Theme.go)`: the label on the left, the switch on the
 *  right. The switch is iOS 26's: a 63 x 28pt capsule with a 37 x 24pt capsule thumb. */
@Composable
internal fun TintedToggle(checked: Boolean, onChange: (Boolean) -> Unit, label: @Composable ColumnScope.() -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp), content = label)
        // iOS keeps a wider gap before the switch: the label wraps where iOS's does.
        Spacer(Modifier.width(24.dp))
        val t by androidx.compose.animation.core.animateFloatAsState(
            if (checked) 1f else 0f, swiftSpring(0.3f, 0.8f), label = "toggle",
        )
        val off = Color(0xFF787880).copy(alpha = 0.2f)
        Box(
            Modifier
                .size(63.dp, 28.dp)
                .background(androidx.compose.ui.graphics.lerp(off, Theme.go, t), RoundedCornerShape(50))
                .toggleable(
                    value = checked,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Switch,
                    onValueChange = onChange,
                )
                .padding(2.dp),
        ) {
            Box(
                Modifier
                    .offset(x = (22 * t).dp)
                    .size(37.dp, 24.dp)
                    .softShadow(Color.Black.copy(alpha = 0.12f), 2.dp, 1.dp, 100.dp)
                    .background(Color.White, RoundedCornerShape(50)),
            )
        }
    }
}

/** Toggle label pair used across the grown-ups' settings. */
@Composable
internal fun ToggleLabel(title: String, blurb: String, more: String? = null) {
    Text(title, style = andika(16), color = Theme.ink)
    Text(blurb.noLoneLastWord(), style = andika(12), color = Theme.inkSoft)
    if (more != null) Text(more.noLoneLastWord(), style = andika(12), color = Theme.inkSoft)
}
