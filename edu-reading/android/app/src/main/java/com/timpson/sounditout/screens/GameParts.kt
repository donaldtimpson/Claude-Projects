package com.timpson.sounditout.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.ui.ReadItCelebration
import com.timpson.sounditout.ui.theme.andika
import com.timpson.sounditout.ui.theme.hex
import com.timpson.sounditout.ui.theme.phonicsString
import com.timpson.sounditout.ui.theme.InkText
import kotlin.math.PI
import kotlin.math.pow

// Small pieces the games, books and Play session share (SoundGame, LetterSound,
// Quiz, Match, Rhyme, Spell, Books, Session). Kept here rather than in ui/ because
// only these screens use them.

/** True while a Play-session activity is sliding out. A game reading it stops its
 *  prompt chains at once, so nothing it had queued talks over the next "up next". */
internal val LocalExiting = staticCompositionLocalOf { false }

/** Stops a game's pending speech as soon as its session step starts leaving. */
@Composable
internal fun StopWhenExiting(stop: () -> Unit) {
    val exiting = LocalExiting.current
    SideEffect { if (exiting) stop() }
}

/** The right / wrong washes every game uses. */
internal val RightGreen = hex(0x3E9B4F)
internal val WrongRed = hex(0xD62828)

/** `@Environment(\.verticalSizeClass) == .compact`: a phone in landscape, where
 *  everything must fit in ~400pt of height. */
@Composable
internal fun isCompactHeight(): Boolean = LocalConfiguration.current.screenHeightDp < 480

/** SwiftUI `.spring(response:dampingFraction:)`. */
internal fun <T> swiftSpring(response: Float, damping: Float): SpringSpec<T> =
    spring(dampingRatio = damping, stiffness = (2 * PI / response).pow(2).toFloat())

/** `.font(.system(size:))` for emoji: a fixed point size that does NOT follow the
 *  font-scale setting (SwiftUI's fixed system sizes don't follow Dynamic Type), so a
 *  picture never outgrows its tile. */
/** How far SwiftUI dims a `.disabled` plain button (measured on iOS 26: ~0.54). */
internal const val DISABLED_ALPHA = 0.54f

@Composable
internal fun emoji(size: Float): TextStyle =
    com.timpson.sounditout.ui.theme.systemSize(with(LocalDensity.current) { size.dp.toSp().value })

@Composable
internal fun emoji(size: Dp): TextStyle = emoji(size.value)

/** SwiftUI `.grayscale(amount)`. */
internal fun Modifier.grayscale(amount: Float): Modifier =
    if (amount <= 0f) this else this.drawWithCache {
        val paint = Paint().apply {
            colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1f - amount) })
        }
        onDrawWithContent {
            drawIntoCanvas { c ->
                c.saveLayer(Rect(Offset.Zero, size), paint)
                drawContent()
                c.restore()
            }
        }
    }

/**
 * The wrong-tap wobble: `withAnimation(.default.repeatCount(3, autoreverses: true).speed(6)) { flash = w }`
 * on `.offset(x: isWrong ? -7 : 0)` — 0 → -7 → 0 → -7, quick, then eased home when
 * the flash clears.
 */
@Composable
internal fun wrongShake(active: Boolean): Float {
    val a = remember { Animatable(0f) }
    LaunchedEffect(active) {
        if (active) {
            for (i in 0 until 3) a.animateTo(if (i % 2 == 0) -7f else 0f, tween(58, easing = FastOutSlowInEasing))
        } else {
            a.animateTo(0f, tween(250, easing = LinearOutSlowInEasing))
        }
    }
    return a.value
}

/** ReadItCelebration (ui/SayCard.kt), centred over the whole area it's laid on —
 *  the SwiftUI `.overlay { ReadItCelebration(...) }`. Never blocks touches. */
@Composable
internal fun GameCelebration(accent: Color, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { ReadItCelebration(accent) }
}

/** `phonics(word, size:).minimumScaleFactor(minScale).lineLimit(1)`: one line, shrunk
 *  (never below `minScale`) until it fits the width it's given. */
@Composable
internal fun FitPhonics(word: String, size: Float, modifier: Modifier = Modifier, minScale: Float = 0.5f) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val full = andika(size, bold = true)
        val width = measurer.measure(phonicsString(word), full).size.width.toFloat()
        val avail = constraints.maxWidth.toFloat()
        val scale = if (width > avail && avail > 0) maxOf(minScale, avail / width) else 1f
        InkText(phonicsString(word), andika(size * scale, bold = true), maxLines = 1)
    }
}

/** Swift `String.count`: user-perceived characters, so a two-emoji picture is 2. */
internal fun graphemeCount(s: String): Int {
    val it = android.icu.text.BreakIterator.getCharacterInstance()
    it.setText(s)
    var n = 0
    while (it.next() != android.icu.text.BreakIterator.DONE) n++
    return n
}
