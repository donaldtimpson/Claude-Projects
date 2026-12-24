package com.timpson.sounditout.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.core.Buzz
import com.timpson.sounditout.core.Listener
import com.timpson.sounditout.core.Main
import com.timpson.sounditout.core.Progress
import com.timpson.sounditout.core.ReadingContent
import com.timpson.sounditout.core.Sound
import com.timpson.sounditout.core.Voice
import com.timpson.sounditout.ui.theme.InkText
import com.timpson.sounditout.ui.theme.PhonicsSentence
import com.timpson.sounditout.ui.theme.Skin
import com.timpson.sounditout.ui.theme.Theme
import com.timpson.sounditout.ui.theme.andika
import com.timpson.sounditout.ui.theme.phonicsParts
import com.timpson.sounditout.ui.theme.phonicsString
import com.timpson.sounditout.ui.theme.softShadow
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Port of SayCard.swift: SayCard, ListenToSay, ListeningPill, ReadItCelebration,
// markRead, celebrateMark.

/**
 * The shared face for any card whose job is "read this out loud".
 *
 * When voice is on it listens the whole time the card is up. The ring around the
 * word breathes with the microphone so the child can see they are being heard —
 * and, crucially, nothing on this card can ever report a failure.
 *
 * `sounds` + `active`: the word drawn grapheme by grapheme with `active` underlined
 * — the sounding-out highlight.
 */
@Composable
fun SayCard(
    text: String,
    modifier: Modifier = Modifier,
    size: Float = 118f,
    sentence: Boolean = false,
    accent: Color = Theme.go,
    caption: String? = null,
    sounds: List<Sound>? = null,
    active: Int? = null,
    onSaid: (() -> Unit)? = null,
) {
    val k = LocalDeckScale.current
    val sight = remember { ReadingContent.shared.sightSet }
    /** A sentence is matched on its last word — that's the one being sounded out. */
    val target = text.split(" ").filter { it.isNotEmpty() }.let { if (it.size > 1) it.last() else text }
    // What SwiftUI's VStack takes from the word's proposed height before
    // minimumScaleFactor sees it: the 22pt gaps, a one-line caption and the two
    // Spacers' 8pt minimum. Compose's Column hands the word nearly the whole height,
    // so FitText is told to keep this much back.
    val reserve = (16 + 44 + if (caption != null) 22 + 24 else 0).dp

    Column(
        modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        Spacer(Modifier.weight(1f))
        ListenToSay(target, accent = accent, pop = 1.18f, onMatch = { onSaid?.invoke() }) {
            Box(Modifier.padding(horizontal = 10.dp)) {
                if (sentence) {
                    PhonicsSentence(text, size * k, sight, textAlign = TextAlign.Center)
                } else {
                    // A word is always one line — a longer word (grape, jumping)
                    // shrinks to fit rather than breaking across two lines.
                    if (sounds != null) {
                        val (t, lines) = phonicsParts(sounds, active)
                        FitText(t, andika(size * k, bold = true), lines, reserveHeight = reserve)
                    } else {
                        FitText(phonicsString(text), andika(size * k, bold = true), reserveHeight = reserve)
                    }
                }
            }
        }
        if (caption != null) {
            Text(caption, style = andika(15), color = Skin.live.cardInkSoft, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.weight(1f))
    }
}

/**
 * One line of text that shrinks to fit its width, down to half size
 * (`.lineLimit(1).minimumScaleFactor(0.5)`).
 */
@Composable
fun FitText(
    text: AnnotatedString,
    style: TextStyle,
    underlines: List<com.timpson.sounditout.ui.theme.Underline> = emptyList(),
    modifier: Modifier = Modifier,
    minScale: Float = 0.5f,
    reserveHeight: androidx.compose.ui.unit.Dp = 0.dp,
) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val maxW = constraints.maxWidth
        val natural = remember(text, style) {
            measurer.measure(text, style, maxLines = 1, softWrap = false).size
        }
        // SwiftUI's minimumScaleFactor shrinks to the proposed HEIGHT as well as the
        // width (Word Blending's word sits in a 250pt-high SayCard and comes out smaller).
        val wScale = if (natural.width > maxW && natural.width > 0) maxW.toFloat() / natural.width else 1f
        val maxH = if (constraints.hasBoundedHeight) constraints.maxHeight - with(LocalDensity.current) { reserveHeight.roundToPx() } else Int.MAX_VALUE
        val hScale = if (natural.height > maxH && natural.height > 0) maxH.toFloat() / natural.height else 1f
        val scale = maxOf(minScale, minOf(wScale, hScale))
        InkText(text, style.copy(fontSize = style.fontSize * scale), underlines = underlines, maxLines = 1)
    }
}

/**
 * Listen-and-celebrate, factored out of SayCard so ANY card can adopt it: the
 * pulsing mic ring, the "you read it!" burst and sound, the success haptic, and the
 * safe start/stop of the recogniser.
 *
 * It stays true to Listener's one rule — it can only ever say yes. A match
 * celebrates and, after a beat for the moment to land, calls onMatch. A non-match
 * does nothing at all. Silent and inert when voice is off or unauthorised.
 *
 * `pop`: how much the content pops on a match. `inFront`: draw the indicator and the
 * celebration OVER the content (an opaque picture card would hide a ring behind it),
 * as a compact listening pill at the top.
 */
@Composable
fun ListenToSay(
    word: String,
    modifier: Modifier = Modifier,
    accent: Color = Theme.go,
    pop: Float = 1.06f,
    inFront: Boolean = false,
    onMatch: () -> Unit,
    content: @Composable () -> Unit,
) {
    val settings = LocalSettings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listener = remember { Listener(context) }
    var celebrate by remember { mutableStateOf(false) }
    val match by rememberUpdatedState(onMatch)
    val hold = remember { arrayOfNulls<Job>(1) }
    val listen = settings.listenForVoice

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(word, listen) {
        // start()
        hold[0]?.cancel(); hold[0] = null
        listener.stop()
        celebrate = false
        fun begin() {
            if (!(listen && Listener.isAuthorized(context) && word.isNotEmpty())) return
            listener.listen(word) {
                Main.async {
                    // The whole reward at once: a felt yes (haptic), a heard yes (the
                    // fanfare), a seen yes (the burst + pop).
                    Buzz.yes()
                    Voice.celebrate()
                    celebrate = true
                    // Hold the moment before the caller moves on — progressing
                    // instantly is what made success feel like nothing happened.
                    hold[0] = scope.launch { delay(900); match() }
                }
            }
        }
        begin()
        // Android only: the recogniser is restarted after every pause, so left alone
        // it would keep reopening the mic in the background. Stop it when the app
        // leaves the screen and pick up again on return. (On iOS the system cuts the
        // mic off for a backgrounded app.) A match already made is left to land.
        val watch = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_STOP -> if (listener.state != Listener.State.MATCHED) listener.stop()
                Lifecycle.Event.ON_START -> if (listener.state == Listener.State.OFF) begin()
                else -> {}
            }
        }
        lifecycle.addObserver(watch)
        onDispose {
            lifecycle.removeObserver(watch)
            hold[0]?.cancel(); hold[0] = null
            listener.stop()
        }
    }

    // `celebrate = false` happens with no animation on iOS (a new word, or voice
    // turned back on), so the pop snaps back; only the yes springs.
    val scaleAnim = remember { Animatable(1f) }
    LaunchedEffect(celebrate) {
        if (celebrate) scaleAnim.animateTo(pop, swiftUISpring(0.34, 0.45)) else scaleAnim.snapTo(1f)
    }

    if (inFront) {
        Box(modifier) {
            Box(Modifier.graphicsLayer { scaleX = scaleAnim.value; scaleY = scaleAnim.value }) { content() }
            if (listen) {
                ListeningPill(
                    listener.level, listener.state != Listener.State.OFF, accent,
                    Modifier.align(Alignment.TopCenter).padding(top = 16.dp),
                )
            }
            if (celebrate) {
                Box(Modifier.matchParentSize(), contentAlignment = Alignment.Center) { ReadItCelebration(accent) }
            }
        }
    } else {
        // A bare word reads best with the ring breathing around it, behind.
        Box(modifier, contentAlignment = Alignment.Center) {
            if (listen) {
                val ringScale by animateFloatAsState(
                    1f + listener.level.toFloat() * 0.32f, tween(120, easing = SwiftEaseOut), label = "ring",
                )
                // Fixed footprint, grown by scale not by size: a transform doesn't
                // reflow, so a loud mic pulses the ring without pushing the card.
                Box(
                    Modifier
                        .requiredSize(250.dp)
                        .graphicsLayer { scaleX = ringScale; scaleY = ringScale }
                        .border(
                            3.dp,
                            accent.copy(alpha = if (listener.state == Listener.State.OFF) 0.12f else 0.34f),
                            CircleShape,
                        )
                )
            }
            if (celebrate) ReadItCelebration(accent)
            Box(Modifier.graphicsLayer { scaleX = scaleAnim.value; scaleY = scaleAnim.value }) { content() }
        }
    }
}

/** A quiet "I'm listening" badge — a mic and three little bars that rise with the
 *  input level. Sits at the top of a picture card, where a ring drawn across the art
 *  looked wrong. */
@Composable
fun ListeningPill(level: Double, active: Boolean, accent: Color, modifier: Modifier = Modifier) {
    val mult = floatArrayOf(0.7f, 1.0f, 0.55f)
    Row(
        modifier
            .softShadow(Color.Black.copy(alpha = 0.15f), 3.dp, 1.dp, cornerRadius = 100.dp)
            .background(accent.copy(alpha = if (active) 0.9f else 0.5f), CircleShape)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(3.5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Mic, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
        for (i in 0 until 3) {
            val h by animateFloatAsState(
                5f + level.toFloat() * 15f * mult[i], tween(120, easing = SwiftEaseOut), label = "bar",
            )
            Box(Modifier.width(3.dp).height(h.dp).background(Color.White, CircleShape))
        }
    }
}

/**
 * The "you read it!" moment, shown only on a match. A warm glow blooms behind the
 * word, a ring rides outward like a dropped-pebble ripple, and confetti — dots and
 * little stars in the phonics palette — flings out in every direction. It says yes
 * without words. 200dp across at rest; the burst draws well beyond that.
 */
@Composable
fun ReadItCelebration(accent: Color, modifier: Modifier = Modifier) {
    val frozen = CelebrationDebug.frozenG
    val go = remember { Animatable(frozen ?: 0f) }
    LaunchedEffect(Unit) { if (frozen == null) go.animateTo(1f, tween(900, easing = SwiftEaseOut)) }
    val palette = listOf(Theme.vowel, Theme.go, Theme.heart, accent)
    val density = LocalDensity.current
    Canvas(modifier.size(200.dp)) {
        val g = go.value
        val c = center
        fun dp(v: Float) = with(density) { v.dp.toPx() }

        // The glow: a 200pt disc blurred by 45, as a soft radial wash.
        val glowR = (dp(100f) + dp(45f)) * (0.6f + 0.9f * g)
        val glowA = 0.55f * (1f - g)
        drawCircle(
            Brush.radialGradient(
                0f to Theme.heart.copy(alpha = glowA),
                0.45f to Theme.heart.copy(alpha = glowA * 0.8f),
                1f to Theme.heart.copy(alpha = 0f),
                center = c, radius = glowR,
            ),
            glowR, c,
        )

        // The ripple: a 150pt ring, scaled 0.5 → 2.3 (its stroke scales with it).
        val ringScale = 0.5f + 1.8f * g
        drawCircle(
            Theme.heart.copy(alpha = 0.85f * (1f - g)),
            radius = dp(75f) * ringScale,
            center = c,
            style = Stroke(width = dp(4f) * ringScale),
        )

        for (i in 0 until 16) {
            val angle = (i / 16.0 * 360 + (if (i % 2 == 0) 0 else 11)) * PI / 180
            val dist = dp(if (i % 3 == 0) 138f else if (i % 3 == 1) 104f else 122f)
            val sz = if (i % 4 == 0) 15f else 10f
            val color = palette[i % palette.size].copy(alpha = 1f - g)
            // .offset then .rotationEffect then .scaleEffect, all about the burst's
            // centre: so the flight path itself turns and shrinks — a spiral.
            val s = 1f - 0.6f * g
            val turn = angle + (i * 40.0 * g) * PI / 180
            val p = c + Offset((cos(turn) * dist * g * s).toFloat(), (sin(turn) * dist * g * s).toFloat())
            if (i % 3 == 0) {
                val half = dp(sz + 3f) / 2f * s
                rotate(i * 40f * g, pivot = p) {
                    drawPath(starPath(Rect(p, half)), color)
                }
            } else {
                drawCircle(color, dp(sz) / 2f * s, p)
            }
        }
    }
}

/** DEBUG `--es bursttime <g>` (iOS `-bursttime g`): the burst holds still at that point
 *  of its run (0–1, after easing), so both apps can be photographed at the same moment. */
object CelebrationDebug {
    @Volatile var frozenG: Float? = null
}

/** The grown-up's "they read it" — a press-and-hold on a reading card when the
 *  microphone is off. Same reward as a voice match, minus the confetti: a felt yes
 *  and a heard yes. A plain tap only ever HEARS the word, which is help, not reading. */
fun markRead(word: String, progress: Progress) {
    progress.readWord(word)
    celebrateMark()
}

fun celebrateMark() {
    Buzz.yes()
    Voice.celebrate()
}
