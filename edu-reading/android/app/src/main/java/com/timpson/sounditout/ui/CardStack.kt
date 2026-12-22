package com.timpson.sounditout.ui

import com.timpson.sounditout.ui.safeArea
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timpson.sounditout.BuildConfig
import com.timpson.sounditout.core.LocalSession
import com.timpson.sounditout.core.Progress
import com.timpson.sounditout.core.SessionStep
import com.timpson.sounditout.core.Settings
import com.timpson.sounditout.core.Voice
import com.timpson.sounditout.core.Buzz
import com.timpson.sounditout.ui.theme.DeckGround
import com.timpson.sounditout.ui.theme.Skin
import com.timpson.sounditout.ui.theme.Theme
import com.timpson.sounditout.ui.theme.andika
import com.timpson.sounditout.ui.theme.cardSurfaceStyle
import com.timpson.sounditout.ui.theme.mixed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// Port of CardStack.swift: CardStack, Dots, Sparkle, DeckScreen, CardIds, CardTag,
// AdaptiveCard (in AdaptiveCard.kt), OrderToggle, DeckScale. BackChevron and
// GlassCircle live in Chrome.kt; Flip is a graphicsLayer rotationY here.

/** SwiftUI `.spring(response:dampingFraction:)` as a Compose spring (mass 1). */
fun <T> swiftUISpring(response: Double, damping: Double = 0.825): SpringSpec<T> {
    val w = 2 * PI / response
    return spring(dampingRatio = damping.toFloat(), stiffness = (w * w).toFloat())
}

/** SwiftUI's named timing curves. */
val SwiftEaseIn = CubicBezierEasing(0.42f, 0f, 1f, 1f)
val SwiftEaseOut = CubicBezierEasing(0f, 0f, 0.58f, 1f)
val SwiftEaseInOut = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

/** How much bigger than a phone card this card is: 1 on a phone, up to 1.6 on a tablet. */
object DeckScale {
    fun of(widthDp: Float, heightDp: Float): Float =
        minOf(maxOf(minOf((widthDp - 52f) / 380f, (heightDp - 48f) / 640f), 1f), 1.6f)
}

/** `@Environment(\.deckScale)`: set by CardStack for the card's content. Decks size
 *  their type from this (DeckScaled on iOS is just reading it). */
val LocalDeckScale = compositionLocalOf { 1f }

/** DEBUG launch extras for screenshots: `--ez autoflip true`, `--ez slowflip true`
 *  (the iOS `-autoflip` / `-slowflip` arguments). */
internal fun Context.debugFlag(name: String): Boolean {
    if (!BuildConfig.DEBUG) return false
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c.intent?.getBooleanExtra(name, false) == true
        c = c.baseContext
    }
    return false
}

private class StackCtl(val scope: CoroutineScope) {
    // The latest parameters, refreshed every composition, so gesture and timer code
    // that outlives a composition never reads a stale deck.
    var count = 0
    lateinit var index: MutableState<Int>
    var onTap: () -> Unit = {}
    var onAdvance: (() -> Unit)? = null
    var onHold: (() -> Unit)? = null
    var speaks = true
    var deckName: String? = null
    var session: SessionStep? = null
    lateinit var settings: Settings
    lateinit var progress: Progress
    var widthDp = 0f
    var slow = false

    var dragX by mutableFloatStateOf(0f)
    var dragY by mutableFloatStateOf(0f)
    val pop = Animatable(1f)
    val flyX = Animatable(0f)        // the outgoing card, on its way out
    val flyTilt = Animatable(0f)
    val flyAlpha = Animatable(1f)
    val turnIn = Animatable(0f)      // the incoming card, edge-on to flat

    var spoke = false                // has this card been tapped once yet
    /** Taps land during the word and are simply thrown away, so a fast tapper
     *  spends half of them replaying the card instead of moving on — which reads
     *  as the card refusing to advance. Ignored until the word has finished. */
    var armed = true
    var busy = false
    var hinted = false
    var turnJob: Job? = null
    var dragJob: Job? = null

    /** The outgoing card's throw, and how long to wait before dealing the next. */
    val outMs get() = if (slow) 3000 else 160
    val turnMs get() = if (slow) 2500 else 340

    fun popOnce(upFor: Long) {
        scope.launch {
            pop.animateTo(1.03f, swiftUISpring(0.2, 0.45))
        }
        scope.launch {
            delay(upFor)
            pop.animateTo(1f, swiftUISpring(0.3, 0.6))
        }
    }

    // First tap speaks the card, second tap turns it. Every tap does something, so
    // the app never reads as broken — and a child never has to discover the swipe
    // to keep going.
    fun tapped() {
        turnJob?.cancel()
        if (!armed) return
        if (!speaks) {
            onTap()
            step(1)
            return
        }
        if (spoke && !settings.autoTurn) {
            step(1)
            return
        }
        onTap()
        spoke = true
        armed = false
        // Re-armed when the word finishes, or after a beat if nothing was spoken.
        Voice.whenIdle { armed = true }
        popOnce(160)
        if (settings.autoTurn) {
            // For a younger child: the card turns itself once the word has finished.
            // Tapping again just replays it and resets the wait, so hammering the
            // card is rewarded rather than punished.
            turnJob = scope.launch { delay(1600); step(1) }
        }
    }

    fun held() {
        val h = onHold ?: return
        h()
        popOnce(200)
    }

    fun step(d: Int) {
        val n = count
        if (n <= 0 || busy) return
        // Turning past the last card finishes the deck: in a Play session that ends
        // the activity; otherwise it earns the deck and wraps round.
        if (d == 1 && index.value == n - 1) {
            session?.let { it.finish(); return }
            deckName?.let { progress.finishedDeck(it) }
        }
        busy = true
        // Two phases: the old card is thrown out in the direction of travel, then the
        // new one is placed edge-on and turned face up.
        scope.launch {
            val out = tween<Float>(outMs, easing = SwiftEaseIn)
            val a = launch { flyX.animateTo(-d * 460f, out) }
            val b = launch { flyTilt.animateTo(-d * 14f, out) }
            val c = launch { flyAlpha.animateTo(0f, out) }
            a.join(); b.join(); c.join()

            index.value = (index.value + d + n) % n
            flyX.snapTo(0f); flyTilt.snapTo(0f); flyAlpha.snapTo(1f)
            turnIn.snapTo(d * 90f)
            onAdvance?.invoke()
            launch { turnIn.animateTo(0f, tween(turnMs, easing = SwiftEaseOut)) }
            delay(if (slow) 2600 else 360)
            busy = false
        }
    }

    /** One small slide-and-return when a deck opens: a wordless demonstration that
     *  the card moves sideways. Shown once, never repeated. */
    fun hintOnce() {
        if (hinted || count <= 1) return
        hinted = true
        dragJob = scope.launch {
            delay(700)
            animate(0f, -46f, animationSpec = tween(420, easing = SwiftEaseInOut)) { v, _ -> dragX = v }
            animate(dragX, 0f, animationSpec = swiftUISpring(0.5, 0.62)) { v, _ -> dragX = v }
        }
    }

    fun springBack() {
        val fromX = dragX
        val fromY = dragY
        dragJob = scope.launch {
            animate(1f, 0f, animationSpec = swiftUISpring(0.34, 0.78)) { f, _ ->
                dragX = fromX * f; dragY = fromY * f
            }
        }
    }
}

/**
 * One card, filling the screen. Tap it, or swipe it away. No Next button, no Back
 * button, no chips — a child taps whatever is on screen expecting something to
 * happen, so anything that isn't the card is a trap.
 *
 * - `onHold`: a press-and-hold on the card, the grown-up's "they read it" when the
 *   microphone is off. Holding still for most of a second is an adult's gesture.
 * - `advance`: bump it and the current card is thrown and the next dealt, exactly
 *   as a swipe would.
 * - `speaks`: false on decks with nothing to play, so a single tap moves on.
 * - `deckName`: named so finishing the deck can be credited ("A Whole Deck").
 */
@Composable
fun CardStack(
    count: Int,
    index: MutableState<Int>,
    accent: Color,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    onAdvance: (() -> Unit)? = null,
    onHold: (() -> Unit)? = null,
    advance: Int = 0,
    speaks: Boolean = true,
    deckName: String? = null,
    content: @Composable (Int) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val ctl = remember { StackCtl(scope) }
    val context = LocalContext.current
    ctl.count = count
    ctl.index = index
    ctl.onTap = onTap
    ctl.onAdvance = onAdvance
    ctl.onHold = onHold
    ctl.speaks = speaks
    ctl.deckName = deckName
    ctl.session = LocalSession.current
    ctl.settings = LocalSettings.current
    ctl.progress = LocalProgress.current
    ctl.slow = remember { context.debugFlag("slowflip") }

    // No ground here: the enclosing DeckScreen lays down one full-screen ground.
    // There used to be two fanned card-backs behind the top card; the living
    // backdrop now supplies the depth, and the dots row says how much more.
    BoxWithConstraints(modifier.fillMaxSize()) {
        ctl.widthDp = maxWidth.value
        val k = DeckScale.of(maxWidth.value, maxHeight.value)
        if (count > 0) {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 26.dp, vertical = 24.dp)
                    .noBackSwipe()
                    .pointerInput(ctl) { cardGestures(ctl) },
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationX = (ctl.dragX + ctl.flyX.value).dp.toPx()
                            translationY = (ctl.dragY * 0.2f).dp.toPx()
                            rotationZ = ctl.dragX / 30f + ctl.flyTilt.value
                            alpha = ctl.flyAlpha.value
                            scaleX = ctl.pop.value
                            scaleY = ctl.pop.value
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                        }
                        .graphicsLayer {
                            rotationY = ctl.turnIn.value
                            cameraDistance = 16f * density
                        }
                        .cardSurfaceStyle(),
                ) {
                    // Bigger cards (tablets) get bigger text: decks size their type
                    // from this, so it stays crisp rather than being zoomed.
                    CompositionLocalProvider(LocalDeckScale provides k) {
                        content(((index.value % count) + count) % count)
                    }
                }
            }
        }
    }

    LaunchedEffect(count > 1) { ctl.hintOnce() }
    LaunchedEffect(index.value) {
        ctl.spoke = false; ctl.armed = true; ctl.turnJob?.cancel()
    }
    val firstAdvance = remember { advance }
    LaunchedEffect(advance) { if (advance != firstAdvance) ctl.step(1) }
    // Screenshot only: advance on a timer so a turn can be caught mid-move.
    if (remember { context.debugFlag("autoflip") }) {
        LaunchedEffect(Unit) {
            while (true) { delay(if (ctl.slow) 9000 else 3200); ctl.step(1) }
        }
    }
    DisposableEffect(Unit) { onDispose { ctl.turnJob?.cancel() } }
}

/** Tap, drag (14dp to start, a fifth of the width to throw), and a 0.8 s hold — one
 *  loop, so a hold's release is never also read as a tap. */
private suspend fun androidx.compose.ui.input.pointer.PointerInputScope.cardGestures(ctl: StackCtl) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val start = down.position
        val slop = 14.dp.toPx()
        val holdSlop = 10.dp.toPx()   // LongPressGesture's maximumDistance
        var dragging = false
        var holdFired = false
        var holdJob: Job? = if (ctl.onHold != null) ctl.scope.launch {
            delay(800)
            if (!dragging) { holdFired = true; ctl.held() }
        } else null
        while (true) {
            val ev = awaitPointerEvent()
            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
            if (!ch.pressed) break
            val delta = ch.position - start
            if (!dragging && delta.getDistance() > holdSlop) { holdJob?.cancel(); holdJob = null }
            // A touch that turns into a drag takes the card over from the opening
            // hint or a spring-back (iOS: the drag simply overwrites `drag`); a plain
            // tap leaves them to finish. A drag after a hold still swipes, as the
            // LongPressGesture runs alongside the DragGesture on iOS.
            if (!dragging && delta.getDistance() > slop) { dragging = true; ctl.dragJob?.cancel() }
            if (dragging) {
                ctl.dragX = delta.x.toDp().value
                ctl.dragY = delta.y.toDp().value
                ch.consume()
            }
        }
        holdJob?.cancel()
        if (dragging) {
            val far = abs(ctl.dragX) > ctl.widthDp * 0.2f
            val dir = if (ctl.dragX < 0) 1 else -1
            if (far) {
                ctl.dragX = 0f; ctl.dragY = 0f
                ctl.step(dir)
            } else {
                ctl.springBack()
            }
        } else if (!holdFired) {
            ctl.tapped()
        }
    }
}

/**
 * A quiet page indicator. Kids don't read "7 / 22", but a row of dots shows there
 * is more, and shows it shrinking. For the bigger decks it is also a scrubber: a
 * grown-up can press the row and drag to fly through the deck, and release at the
 * card they want. It reads as a plain row of dots at rest.
 */
@Composable
fun Dots(count: Int, index: MutableState<Int>, accent: Color, modifier: Modifier = Modifier) {
    var scrubbing by remember { mutableStateOf(false) }
    /** The live position, folded into 0 until count however far `index` has wandered. */
    val pos = if (count > 0) ((index.value % count) + count) % count else 0
    val shown = minOf(count, 14)
    val labelAlpha by animateFloatAsState(
        if (scrubbing) 1f else 0f, tween(if (scrubbing) 120 else 200, easing = SwiftEaseOut), label = "scrub",
    )
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Where you are, shown only while scrubbing so it never clutters the card.
        Text(
            "${pos + 1} / $count",
            style = andika(12, bold = true).copy(fontFeatureSettings = "tnum"),
            color = Color.White,
            modifier = Modifier
                .graphicsLayer { alpha = labelAlpha }
                .background(accent, CircleShape)
                .padding(horizontal = 9.dp, vertical = 3.dp),
        )
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(26.dp)
                .pointerInput(count) {
                    // A cushion at each end, so start and finish are reachable a
                    // thumb's width in from the screen edge.
                    val inset = 32.dp.toPx()
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        fun at(x: Float) {
                            if (count <= 1) return
                            val usable = maxOf(size.width - inset * 2, 1f)
                            val f = ((x - inset) / usable).coerceIn(0f, 1f)
                            val target = (f * (count - 1)).roundToInt()
                            scrubbing = true
                            val cur = ((index.value % count) + count) % count
                            if (target != cur) { index.value = target; Buzz.pick() }
                        }
                        at(down.position.x)
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) break
                            ch.consume()
                            at(ch.position.x)
                        }
                        scrubbing = false
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                for (i in 0 until shown) {
                    val active = if (count <= 14) i == pos else i == pos * shown / maxOf(count, 1)
                    val d by animateDpAsState(if (active) 8.dp else 6.dp, swiftUISpring(0.3), label = "dot")
                    val fill by animateColorAsState(
                        if (active) accent else accent.mixed(Theme.ground, 0.62), swiftUISpring(0.3), label = "dotFill",
                    )
                    Box(
                        Modifier
                            .size(d)
                            .background(fill, CircleShape)
                    )
                }
            }
        }
    }
}

/** The celebration. Deliberately small: a pop and a rising glow, no confetti storm,
 *  no sound effects layered over the word itself. */
@Composable
fun Sparkle(accent: Color, modifier: Modifier = Modifier) {
    val go = remember { Animatable(0f) }
    LaunchedEffect(Unit) { go.animateTo(1f, tween(750, easing = SwiftEaseOut)) }
    Canvas(modifier.size(9.dp)) {
        val g = go.value
        val r = 4.5.dp.toPx() * (1f - 0.7f * g)
        for (i in 0 until 7) {
            val a = (i / 7.0 * 2 * PI) - PI / 2
            val dist = 76.dp.toPx() * g
            drawCircle(
                accent.copy(alpha = 1f - g), r,
                center + Offset((cos(a) * dist).toFloat(), (sin(a) * dist).toFloat()),
            )
        }
    }
}

/**
 * A whole deck screen: a tinted ground, one card, and a row of dots. No buttons.
 * `ordered` is present only on decks where the order carries meaning — counting,
 * and the letters. Everywhere else a control that does nothing is worse than none.
 */
@Composable
fun DeckScreen(
    title: String,
    count: Int,
    index: MutableState<Int>,
    accent: Color,
    onTap: (Int) -> Unit,
    ordered: MutableState<Boolean>? = null,
    speaks: Boolean = true,
    advance: Int = 0,
    onAdvance: (() -> Unit)? = null,
    onHold: ((Int) -> Unit)? = null,
    content: @Composable (Int) -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        DeckGround(accent)
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeArea)) {
            CardStack(
                count = count, index = index, accent = accent,
                onTap = { if (count > 0) onTap(index.value % count) },
                modifier = Modifier.weight(1f),
                onAdvance = onAdvance,
                onHold = onHold?.let { h -> { if (count > 0) h(index.value % count) } },
                advance = advance, speaks = speaks, deckName = title,
            ) { i -> content(i) }
            Dots(count, index, accent, Modifier.padding(bottom = 10.dp))
        }
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeArea)) {
            BackChevron(Modifier.align(Alignment.TopStart).padding(start = 10.dp, top = 6.dp))
            if (ordered != null) {
                // Mirrors the back button rather than adding a segmented control: one
                // adult-sized tap target, and the icon says which mode you are in.
                OrderToggle(ordered, Modifier.align(Alignment.TopEnd).padding(end = 10.dp, top = 6.dp))
            }
        }
    }
}

/** Card numbers are plain integers, but each deck owns a range, so a bare number
 *  still says which deck it came from. */
object CardIds {
    const val photos = 1          // 1–999
    const val drawings = 1000     // 1000–1999
    const val words = 2000        // 2000–2999
    const val sentences = 3000    // 3000–3999
    const val letters = 4000      // 4000–4099
    const val heart = 4100        // 4100–4199
    const val blending = 5000     // 5000–5999
    const val colors = 6000       // 6000–6099
    const val shapes = 6100       // 6100–6199
    const val numbers = 6200      // 6200–6299
}

/** A small stable label so a specific card can be named out loud — "142". The
 *  number comes from the CONTENT order, never the shuffled order. Toggleable in the
 *  grown-ups' area. */
@Composable
fun CardTag(id: Int, modifier: Modifier = Modifier) {
    if (LocalSettings.current.showCardIds) {
        Text(
            "$id",
            style = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium, fontSize = 11.sp),
            color = Theme.inkSoft.copy(alpha = 0.55f),
            modifier = modifier
                .clip(CircleShape)
                .background(Theme.ground)
                .padding(horizontal = 7.dp, vertical = 3.dp),
        )
    }
}

/** In-order or shuffled. Deliberately the same shape and glass as the back button,
 *  so the two adult controls read as a pair sitting above the child's card. */
@Composable
fun OrderToggle(ordered: MutableState<Boolean>, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(42.dp)
            .glassCircle()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true),
            ) { ordered.value = !ordered.value }
            .semantics { contentDescription = if (ordered.value) "In order" else "Shuffled" },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (ordered.value) Icons.Rounded.FormatListNumbered else Icons.Rounded.Shuffle,
            contentDescription = null,
            tint = Skin.live.cardInk,
            modifier = Modifier.size(19.dp),
        )
    }
}

/** SwiftUI `.onChange(of: value) { … }`: runs after a change, never on first appearance. */
@Composable
fun <T> DeckOnChange(value: T, action: () -> Unit) {
    val last = remember { arrayOf<Any?>(value) }
    LaunchedEffect(value) {
        if (last[0] != value) { last[0] = value; action() }
    }
}
