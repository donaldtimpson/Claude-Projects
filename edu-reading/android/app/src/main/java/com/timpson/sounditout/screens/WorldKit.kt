package com.timpson.sounditout.screens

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
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        ground()
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Box(Modifier.fillMaxWidth().height(54.dp)) {
                Text(
                    title, style = navTitleStyle, color = titleColor, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = 90.dp),
                )
                Box(Modifier.align(Alignment.CenterStart).padding(start = 10.dp)) {
                    if (leading != null) leading() else BackChevron()
                }
                if (trailing != null) Box(Modifier.align(Alignment.CenterEnd).padding(end = 16.dp)) { trailing() }
            }
            content()
        }
    }
}

/** A toolbar text button (a sheet's Cancel / Done), in the system tint. */
@Composable
internal fun BarButton(label: String, bold: Boolean = false, onClick: () -> Unit) {
    Text(
        label,
        style = TextStyle(fontSize = 17.sp, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal),
        color = barTint,
        modifier = Modifier.plainButton(label, onClick).padding(vertical = 8.dp),
    )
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
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing)) {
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

/** The iOS segmented Picker: a grey track, the chosen segment a raised white pill. */
@Composable
internal fun <T> Segmented(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    val track = Color(0xFF767680).copy(alpha = 0.12f)
    Row(
        Modifier.fillMaxWidth().height(32.dp)
            .background(track, RoundedCornerShape(9.dp))
            .padding(2.dp),
    ) {
        options.forEachIndexed { i, o ->
            val on = o == selected
            val prevOn = i > 0 && options[i - 1] == selected
            if (i > 0) {
                // The hairline divider between two unselected segments.
                Box(
                    Modifier.width(1.dp).fillMaxHeight().padding(vertical = 7.dp)
                        .then(if (!on && !prevOn) Modifier.background(Color(0xFF8E8E93).copy(alpha = 0.3f)) else Modifier)
                )
            }
            Box(
                Modifier.weight(1f).fillMaxSize()
                    .then(
                        if (on) Modifier
                            .softShadow(Color.Black.copy(alpha = 0.12f), 4.dp, 3.dp, 7.dp)
                            .background(Color.White, RoundedCornerShape(7.dp))
                            .border(0.5.dp, Color.Black.copy(alpha = 0.04f), RoundedCornerShape(7.dp))
                        else Modifier
                    )
                    .plainButton(label(o)) { if (!on) onSelect(o) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label(o),
                    style = TextStyle(fontSize = 13.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium),
                    color = Color.Black, maxLines = 1,
                )
            }
        }
    }
}

/** `Toggle(isOn:) { label }.tint(Theme.go)`: the label on the left, the switch on the right. */
@Composable
internal fun TintedToggle(checked: Boolean, onChange: (Boolean) -> Unit, label: @Composable ColumnScope.() -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp), content = label)
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked, onCheckedChange = onChange,
            // A thumb content keeps the thumb full-size when off, as the iOS switch.
            thumbContent = { Spacer(Modifier.size(1.dp)) },
            colors = SwitchDefaults.colors(
                checkedTrackColor = Theme.go, checkedThumbColor = Color.White, checkedBorderColor = Theme.go,
                uncheckedTrackColor = Color(0xFF787880).copy(alpha = 0.2f), uncheckedThumbColor = Color.White,
                uncheckedBorderColor = Color.Transparent,
            ),
        )
    }
}

/** Toggle label pair used across the grown-ups' settings. */
@Composable
internal fun ToggleLabel(title: String, blurb: String) {
    Text(title, style = andika(16), color = Theme.ink)
    Text(blurb, style = andika(12), color = Theme.inkSoft)
}
