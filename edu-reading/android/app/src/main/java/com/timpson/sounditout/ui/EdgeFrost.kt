package com.timpson.sounditout.ui

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * iOS 26's scroll edge effect. When a page has scrolled, whatever passes under the
 * navigation bar (or, on Home, under the status bar) is frosted — blurred and
 * lightened — so the bar's items never sit on sharp content. Android has no system
 * equivalent, so the page records itself into [layer] ([frostSource]) and the bar
 * draws a blurred copy of that recording ([EdgeFrost]).
 */
fun Modifier.frostSource(layer: GraphicsLayer): Modifier = drawWithContent {
    layer.record { this@drawWithContent.drawContent() }
    drawLayer(layer)
}

/**
 * The frosted strip, `height` tall from the top of the page. `hard`: the navigation
 * bar's edge, a straight line under the bar; otherwise Home's soft edge, fading out
 * downwards. `on` fades it in and out (iOS shows it only once content is under it).
 */
@Composable
fun EdgeFrost(layer: GraphicsLayer, height: Dp, on: Boolean, hard: Boolean, modifier: Modifier = Modifier) {
    val a by animateFloatAsState(if (on) 1f else 0f, tween(180), label = "frost")
    if (a == 0f) return
    val fade = Brush.verticalGradient(0f to Color.Black, 0.55f to Color.Black, 1f to Color.Transparent)
    Box(
        modifier.fillMaxWidth().height(height)
            .graphicsLayer { alpha = a; compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                if (!hard) drawRect(fade, blendMode = BlendMode.DstIn)
            },
    ) {
        Box(
            Modifier.fillMaxWidth().height(height)
                .graphicsLayer {
                    clip = true
                    if (Build.VERSION.SDK_INT >= 31) renderEffect = BlurEffect(18.dp.toPx(), 18.dp.toPx(), TileMode.Clamp)
                }
                .drawBehind { drawLayer(layer) },
        )
        // The frost's milkiness (iOS lifts what is under the bar toward white).
        Box(Modifier.fillMaxWidth().height(height).background(Color.White.copy(alpha = if (hard) 0.22f else 0.14f)))
    }
}
