package com.timpsonlyceum.ludus.core

import com.timpsonlyceum.ludus.core.ludusSafeInsets
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.ceil

// MARK: - Backdrop blur (iOS `.ultraThinMaterial`)
//
// SwiftUI's materials blur whatever is behind them, so a pause card, the HUD's glass buttons and the
// intro's step cards never show the scene's words or bunting crisply through. Compose has no backdrop
// blur: the screens that host glass record the layers behind it ([BackdropSource]), and a glass
// surface draws those recordings again, clipped to itself and blurred ([backdropBlur]). Before
// Android 12 (no RenderEffect) the surfaces fall back to their plain tint.

/** The recorded layers glass surfaces blur, in drawing order. */
class Backdrop {
    internal class Source(val layer: GraphicsLayer, val order: Int) {
        var origin by mutableStateOf(Offset.Zero)
    }
    internal val sources = mutableStateListOf<Source>()
}

/** The backdrop the glass in this subtree blurs (null inside a source: glass can't blur itself). */
val LocalBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/** True where glass really blurs (Android 12+). */
val backdropBlurs: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** Records [content] for [backdrop]'s glass (drawn exactly as before), at z-position [order]. */
@Composable
fun BackdropSource(backdrop: Backdrop?, order: Int, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    if (backdrop == null || !backdropBlurs) {
        Box(modifier, content = content)
        return
    }
    val layer = rememberGraphicsLayer()
    val src = remember(layer) { Backdrop.Source(layer, order) }
    DisposableEffect(src) {
        backdrop.sources.add(src)
        backdrop.sources.sortBy { it.order }
        onDispose { backdrop.sources.remove(src) }
    }
    Box(
        modifier
            .onGloballyPositioned { src.origin = it.positionInRoot() }
            .drawWithContent {
                layer.record { this@drawWithContent.drawContent() }
                drawLayer(layer)
            },
    ) {
        CompositionLocalProvider(LocalBackdrop provides null) { content() }
    }
}

/**
 * Behind this surface: the backdrop's layers, blurred by [radius] and clipped to a rounded rect of
 * [corner]. Put it before the surface's own tint (Compose draws modifiers' `drawBehind` in order).
 */
@Composable
fun Modifier.backdropBlur(corner: Dp, radius: Dp = 22.dp, bleed: Boolean = false): Modifier {
    val b = LocalBackdrop.current
    if (b == null || !backdropBlurs) return this
    val blur = rememberGraphicsLayer()
    val pos = remember { mutableStateOf(Offset.Zero) }
    val d = androidx.compose.ui.platform.LocalDensity.current
    val ins = ludusSafeInsets
    return this
        .onGloballyPositioned { pos.value = it.positionInRoot() }
        .drawBehind {
            if (size.width < 1f || size.height < 1f) return@drawBehind
            // `bleed`: past the safe area, as `bleedFill` (a full-screen veil's `.ignoresSafeArea()`).
            val l = if (bleed) ins.getLeft(d, layoutDirection).toFloat() else 0f
            val t = if (bleed) ins.getTop(d).toFloat() else 0f
            val w = size.width + l + (if (bleed) ins.getRight(d, layoutDirection).toFloat() else 0f)
            val h = size.height + t + (if (bleed) ins.getBottom(d).toFloat() else 0f)
            val px = radius.toPx()
            blur.renderEffect = BlurEffect(px, px, TileMode.Clamp)
            val p = pos.value - Offset(l, t)
            blur.record(IntSize(ceil(w).toInt(), ceil(h).toInt())) {
                for (s in b.sources) translate(s.origin.x - p.x, s.origin.y - p.y) { drawLayer(s.layer) }
            }
            val r = corner.toPx()
            val clip = Path().apply { addRoundRect(RoundRect(-l, -t, w - l, h - t, CornerRadius(r))) }
            clipPath(clip) { translate(-l, -t) { drawLayer(blur) } }
        }
}

/** Whether glass here really blurs (to pick the tint that goes over it). */
@Composable
fun backdropActive(): Boolean = LocalBackdrop.current != null && backdropBlurs
