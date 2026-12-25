package com.timpsonlyceum.ludus.kit

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import com.timpsonlyceum.ludus.core.drawTextPt
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.LibraryVoice
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LudusMotion
import com.timpsonlyceum.ludus.core.Symbol
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.luShade
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// MARK: - Small pieces several worlds share (Games/LibraryVoice.swift + Games/LibraryKit.swift):
// the 🔊 repeat button, a one-shot glyph burst, the parchment card, *marked* text. (`libHash` is in
// ShellFeel.kt.)

/** The round 🔊 button that repeats a cue (the next `LibraryVoice.say` counts as a repeat). */
@Composable
fun LibrarySpeakerButton(modifier: Modifier = Modifier, size: Float = 44f, onClick: () -> Unit) {
    Box(
        modifier
            .size(size.dp)
            .drawBehind {
                drawCircle(colorHex(Lu.gold))
                drawCircle(colorHex(Lu.goldLine), radius = this.size.minDimension / 2 - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
            }
            .tap("Say it again") { LibraryVoice.repeatNext = true; onClick(); LibraryVoice.repeatNext = false }
            .testTag("speaker"),
        contentAlignment = Alignment.Center,
    ) {
        Symbol("speaker.wave.2.fill", size * 0.42f, colorHex(Lu.inkDark), weight = FontWeight.Bold)
    }
}

/** A side-to-side shake re-triggered by bumping `shakes` (`LibraryShake`): the x offset in points
 *  for an animated `shakes` value (0 under Reduce Motion). */
fun libraryShake(shakes: Float, amount: Float = 9f): Float =
    if (LudusMotion.reduced) 0f else amount * sin(shakes * PI.toFloat() * 4)

/** A one-shot burst of glyphs flying out from a point (its centre = this node's position). */
@Composable
fun LibraryBurst(modifier: Modifier = Modifier, glyphs: List<String> = listOf("✨", "⭐️", "✨", "🌟", "✨", "⭐️"), radius: Float = 60f) {
    val go = remember { Animatable(0f) }
    val still = remember { LudusMotion.reduced }
    LaunchedEffect(Unit) { go.animateTo(1f, easeOut(0.75)) }
    val measurer = rememberTextMeasurer()
    Spacer(modifier.size(1.dp).graphicsLayer().drawWithCache {
        val style = sysFont(22f)
        onDrawBehind {
            val k = density
            val g = go.value
            if (g >= 1f) return@onDrawBehind     // faded out (as iOS's opacity 0)
            // (drawTextPt fades colour emoji properly; `drawText(alpha =)` leaves them fully opaque.)
            scale(k, k, Offset.Zero) {
                glyphs.forEachIndexed { i, t ->
                    val a = i.toDouble() / glyphs.size * 2 * PI - PI / 2
                    val r = if (still) radius * 0.45f else radius * g
                    val x = cos(a).toFloat() * r
                    val y = if (still || g > 0f) sin(a).toFloat() * r * 0.85f - 16f else 0f
                    val s = if (still) 1f else 0.4f + 0.7f * g
                    withTransform({ translate(x, y); scale(s, s, Offset.Zero) }) {
                        drawTextPt(measurer, t, style, Offset.Zero, alpha = 1 - g)
                    }
                }
            }
        }
    })
}

/** A warm parchment card (the Library's "panel"): cream paper, a darker edge, a soft shadow. Put it
 *  before the card's padding. */
fun Modifier.parchment(radius: Float = 18f, tint: Int = 0xf3e2b8): Modifier = this
    .dropShadow(androidx.compose.foundation.shape.RoundedCornerShape(radius.dp), Color.Black.opacity(0.35f), 8.dp, y = 4.dp)
    .drawBehind {
        val r = CornerRadius(radius.dp.toPx())
        drawRoundRect(Brush.verticalGradient(listOf(colorHex(tint), luShade(tint, -26))), cornerRadius = r)
        drawRoundRect(colorHex(0x8a5a2b).opacity(0.55f), cornerRadius = r, style = Stroke(2.dp.toPx()))
    }

/** Text with *starred* parts in a mark colour, underlined (`libMarked`); `quoted` sets them as
 *  “word” instead (upright, as iOS draws it in SF Rounded). Use with `BasicText` / `LuText`'s AnnotatedString overload. */
fun libMarked(s: String, base: Int, mark: Int, quoted: Boolean = false): AnnotatedString = buildAnnotatedString {
    // Kerning off for the whole text: Android measures a line's width (Compose's max intrinsic) run by
    // run, split where the colour changes, but breaks it as one shaped run. Source Serif 4 (opsz 8,
    // bold and heavier) kerns "c|u" apart, so the measured width came out short and a one-line word
    // lost its last letter to a hidden second line ("*c*up" drew "cu"). Unkerned, both agree.
    pushStyle(SpanStyle(fontFeatureSettings = "kern 0"))
    s.split("*").forEachIndexed { i, part ->
        if (part.isEmpty()) return@forEachIndexed
        if (i % 2 == 1) {
            // (Swift asks for .italic(), but SF Rounded — the only font it's used with — has no italic: upright.)
            if (quoted) withStyle(SpanStyle(color = colorHex(mark))) { append("“$part”") }
            else withStyle(SpanStyle(color = colorHex(mark), textDecoration = TextDecoration.Underline)) { append(part) }
        } else withStyle(SpanStyle(color = colorHex(base))) { append(part) }
    }
    pop()
}
