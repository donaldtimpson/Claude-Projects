package com.timpson.sounditout.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.ui.theme.Skin

/**
 * One card face for every screen shape: the picture fills everything above a fixed
 * band, and the word sits in the band. One layout, so it cannot render the wrong way
 * round, and a tall card simply yields a taller picture.
 *
 * The picture BLEEDS to the card's edges. A flashcard is a picture with a word under it.
 *
 * `aspect`: the picture's width over height, when known. The card takes the full
 * width and the picture's HEIGHT hugs it — a wide photo sits centred in the picture
 * area, and the space around it is a soft, blurred wash of the same picture.
 */
@Composable
fun AdaptiveCard(
    modifier: Modifier = Modifier,
    aspect: Float? = null,
    /** How far the wash is blurred. A drawing (an emoji, drawn crisper here than by
     *  SwiftUI's scaled bitmap) needs a softer one to read as iOS's near-plain wash. */
    washBlur: androidx.compose.ui.unit.Dp = 30.dp,
    washAlpha: Float = 0.45f,
    art: @Composable () -> Unit,
    caption: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier) {
        val w = maxWidth
        val h = maxHeight
        val band = (h * 0.21f).coerceIn(66.dp, 118.dp)
        val maxArt = h - band
        val artHeight = if (aspect != null && aspect > 0f) minOf(w / aspect, maxArt) else maxArt
        Column {
            Box(Modifier.size(w, maxArt).clipToBounds(), contentAlignment = Alignment.Center) {
                // The blurred wash needs RenderEffect (API 31+). Below that a
                // magnified, unblurred copy would look like a mistake, so it's left out
                // and the mat shows the card colour instead.
                if (artHeight < maxArt - 24.dp && Build.VERSION.SDK_INT >= 31) {
                    val s = maxOf(maxArt / maxOf(artHeight, 1.dp), 1f) * 1.15f
                    // The blur layer spans the whole picture area: a RenderEffect only
                    // blurs what lies inside its own layer, so the magnified copy is
                    // drawn into a layer that size.
                    Box(
                        Modifier
                            .size(w, maxArt)
                            .graphicsLayer { alpha = washAlpha }
                            .blur(washBlur, BlurredEdgeTreatment.Rectangle)
                            .clearAndSetSemantics {},
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.requiredSize(w, artHeight).graphicsLayer { scaleX = s; scaleY = s }) { art() }
                    }
                }
                Box(Modifier.size(w, artHeight).clipToBounds(), contentAlignment = Alignment.Center) { art() }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Skin.live.cardEdge))
            Box(
                Modifier.size(w, band).background(Skin.live.band),
                contentAlignment = Alignment.Center,
            ) { caption() }
        }
    }
}
