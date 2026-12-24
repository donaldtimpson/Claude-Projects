package com.timpson.sounditout.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.ui.plainButton
import com.timpson.sounditout.ui.theme.Skin
import com.timpson.sounditout.ui.theme.softShadow

// The two shapes Sound Hunt, First Sound, Letter Sounds and Rhyme Time share: a
// round "hear it again" button, and a picture tile that goes green, red or grey.

/** The ear / waveform prompt: tap it to hear the prompt again. It swells and its
 *  ring brightens while a sound is playing. */
@Composable
internal fun HearAgainButton(
    glyph: com.timpson.sounditout.ui.Glyph, accent: Color, lit: Boolean, diameter: Dp, pointSize: Float,
    label: String, onTap: () -> Unit,
) {
    val spring = swiftSpring<Float>(0.25f, 0.6f)
    val scale by animateFloatAsState(if (lit) 1.08f else 1f, spring, label = "lit")
    val ringA by animateFloatAsState(if (lit) 0.9f else 0.15f, spring, label = "ringA")
    val ringW by animateFloatAsState(if (lit) 6f else 2f, spring, label = "ringW")
    Box(
        Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .plainButton(label, onTap)
            .size(diameter)
            .softShadow(Color.Black.copy(alpha = 0.08f), 6.dp, 3.dp, cornerRadius = diameter)
            .background(Skin.live.card, CircleShape)
            .border(ringW.dp, accent.copy(alpha = ringA), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        com.timpson.sounditout.ui.GlyphIcon(glyph, accent, pointSize)
    }
}

/** One emoji picture to choose. `lit` is Rhyme Time's "being named right now". */
@Composable
internal fun EmojiChoice(
    image: String, label: String, size: Float,
    isRight: Boolean, isWrong: Boolean, out: Boolean, armed: Boolean,
    enabled: Boolean, onTap: () -> Unit,
    modifier: Modifier = Modifier,
    lit: Boolean = false, accent: Color = Color.Unspecified, shadow: Boolean = false,
) {
    val spring = swiftSpring<Float>(0.3f, 0.7f)
    val scale by animateFloatAsState(if (isRight || lit) 1.06f else 1f, swiftSpring(0.3f, 0.6f), label = "scale")
    val alpha by animateFloatAsState(
        // …times SwiftUI's own dimming of the `.disabled` button.
        // The right answer keeps full strength, as on iOS.
        (if (out && !isWrong) 0.35f else (if (armed || lit || isRight) 1f else 0.6f)) * (if (enabled || isRight) 1f else DISABLED_ALPHA),
        spring, label = "alpha",
    )
    val shake = wrongShake(isWrong)
    val shape = RoundedCornerShape(22.dp)
    val fill = when {
        isRight -> RightGreen.copy(alpha = 0.22f)
        isWrong -> WrongRed.copy(alpha = 0.20f)
        lit -> accent.copy(alpha = 0.18f)
        else -> Skin.live.card
    }
    val stroke = when {
        isRight -> RightGreen
        isWrong -> WrongRed
        lit -> accent
        else -> Skin.live.cardInk.copy(alpha = 0.12f)
    }
    Box(
        modifier
            .graphicsLayer { translationX = shake * density; scaleX = scale; scaleY = scale; this.alpha = alpha }
            .grayscale(if (out && !isWrong) 0.9f else 0f)
            .then(if (shadow) Modifier.softShadow(Color.Black.copy(alpha = 0.06f), 4.dp, 2.dp, cornerRadius = 22.dp) else Modifier)
            .plainButton(label) { if (enabled) onTap() }
            .fillMaxWidth()
            .clip(shape)
            .background(fill)
            .border(if (isRight || isWrong || lit) 4.dp else 1.dp, stroke, shape)
            .padding(vertical = (size * 0.3f).dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(image, style = emoji(size))
    }
}
