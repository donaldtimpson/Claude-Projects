package com.timpson.sounditout.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.timpson.sounditout.ui.theme.Skin
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * WorldView.swift wraps `Skin.live.set` in `withAnimation(.easeInOut(duration: 0.45))`,
 * so every Skin-derived colour, sky and scene in the app crossfades when a child picks
 * a new place. Compose has no implicit animation of that kind, so the root does it in
 * one place: the screen is drawn through a graphics layer, and when the world changes
 * (`Skin.live.set(w, animated = true)`) a snapshot of the old screen is laid over the
 * new one and faded out over the same 0.45 s ease-in-out. Opaque old over new at
 * alpha a is exactly a·old + (1 − a)·new, the crossfade SwiftUI draws.
 *
 * Nothing is duplicated (one nav tree, one composition); the cost is one extra layer
 * per frame and one bitmap for 0.45 s per switch. Taps go straight through.
 */
@Composable
fun WorldCrossfade(content: @Composable () -> Unit) {
    val layer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    var old by remember { mutableStateOf<ImageBitmap?>(null) }
    val fade = remember { Animatable(0f) }
    var job by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(Unit) {
        Skin.live.animator = { change ->
            job?.cancel()
            job = scope.launch {
                // The screen as it is now, before the world changes under it.
                val snap = runCatching { layer.toImageBitmap() }.getOrNull()
                change()
                if (snap == null) return@launch
                old = snap
                try {
                    fade.snapTo(1f)
                    fade.animateTo(0f, tween(450, easing = SwiftEaseInOut))
                } finally {
                    old = null
                }
            }
        }
        onDispose { Skin.live.animator = null }
    }

    Box(
        Modifier.fillMaxSize().drawWithContent {
            layer.record { this@drawWithContent.drawContent() }
            drawLayer(layer)
            old?.let { o ->
                drawImage(
                    o, srcOffset = IntOffset.Zero, srcSize = IntSize(o.width, o.height),
                    dstSize = IntSize(size.width.toInt(), size.height.toInt()), alpha = fade.value,
                )
            }
        },
    ) { content() }
}
