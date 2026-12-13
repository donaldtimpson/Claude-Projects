package com.timpsonlyceum.ludus.kit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.LudusMotion
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.reducedShakeFade
import com.timpsonlyceum.ludus.core.swiftSpring
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

// MARK: - The shell's coordinate space, feel anchors and one-shot effects
// (GameFeelKit.swift + FeelAnchor.swift)
//
// `ArcadeShellSpace`: the shell's play box (inside the safe area), in POINTS (dp) from its top-left.
//   `.feelAnchor { model.anchor = $0 }`   → Modifier.feelAnchor { model.anchor = it }   (centre, dp)
//   `.shellFrame { rect in … }`            → Modifier.shellFrame { rect -> … }          (frame, dp)
// Both report on first layout and whenever the layout moves the view (never per frame).
//
// One-shots: `FeelRipple`, `FeelDust` (insert, remove ~1 s later — key them on the trigger),
// `Modifier.feelHop(trigger)`, `Modifier.feelShake(trigger)`, and `feelBump(t)` for a counter-driven nudge.

/** The shell's coordinate space: its root's layout coordinates (set by `ArcadeShell`). */
class ShellSpace {
    var coords: LayoutCoordinates? = null
}

/** The current shell's space (null outside a game). */
val LocalShellSpace = staticCompositionLocalOf<ShellSpace?> { null }

/** Calls `set` with this view's frame in the shell's coordinate space (dp), now and whenever it moves. */
fun Modifier.shellFrame(set: (Rect) -> Unit): Modifier = composed {
    val space = LocalShellSpace.current
    val d = LocalDensity.current.density
    onGloballyPositioned { c ->
        val root = space?.coords ?: return@onGloballyPositioned
        if (!root.isAttached || !c.isAttached) return@onGloballyPositioned
        val r = root.localBoundingBoxOf(c, clipBounds = false)
        set(Rect(r.left / d, r.top / d, r.right / d, r.bottom / d))
    }
}

/** Reports this view's centre in shell coordinates (dp) on appear and whenever its layout moves it. */
fun Modifier.feelAnchor(report: (Offset) -> Unit): Modifier = shellFrame { report(it.center) }

/** A one-shot hop: `trigger` bumps → the content springs up `height` points and settles back. */
fun Modifier.feelHop(trigger: Int, height: Float = 12f, delaySeconds: Double = 0.0): Modifier = composed {
    val y = remember { Animatable(0f) }
    val first = remember { intArrayOf(trigger) }
    LaunchedEffect(trigger) {
        if (first[0] == trigger) return@LaunchedEffect
        first[0] = trigger
        if (LudusMotion.reduced) return@LaunchedEffect
        delay((delaySeconds * 1000).toLong())
        y.animateTo(1f, easeOut(0.14))
        y.animateTo(0f, swiftSpring(0.3, 0.45))
    }
    graphicsLayer { translationY = -height * y.value * density }
}

/** A one-shot head-shake ("bleh"): `trigger` bumps → a quick wobble that dies away (a dim under
 *  Reduce Motion). */
fun Modifier.feelShake(trigger: Int, amount: Float = 8f, degrees: Float = 0f): Modifier = composed {
    val t = remember { Animatable(1f) }
    val first = remember { intArrayOf(trigger) }
    LaunchedEffect(trigger) {
        if (first[0] == trigger) return@LaunchedEffect
        first[0] = trigger
        t.snapTo(0f)
        t.animateTo(1f, tween(550, easing = LinearEasing))
    }
    graphicsLayer {
        val v = t.value
        if (LudusMotion.reduced) {
            alpha = reducedShakeFade(v)
        } else if (v > 0 && v < 1) {
            val s = sin(v * PI.toFloat() * 6) * (1 - v)
            rotationZ = degrees * s
            translationX = amount * s * density
        }
    }
}

/** A one-shot nudge: each time `t` animates up by 1 (feed it a counter) the view moves out by
 *  (`dx`, `dy`) points, grows by `grow` and settles back (a half sine). Read `t` in the lambda. */
fun Modifier.feelBump(dx: Float = 0f, dy: Float = 0f, grow: Float = 0f, t: () -> Float): Modifier = graphicsLayer {
    val v = t()
    val k = if (LudusMotion.reduced) 0f else sin(PI.toFloat() * (v - floor(v)))
    val s = 1 + grow * k
    scaleX = s; scaleY = s
    transformOrigin = TransformOrigin.Center
    translationX = dx * k * density
    translationY = dy * k * density
}

/** Rings spreading out on water from a point (its centre = this node's top-left; position it). */
@Composable
fun FeelRipple(modifier: Modifier = Modifier, color: Color = Color.White, size: Float = 120f, rings: Int = 3) {
    val anims = remember { List(rings) { Animatable(0f) } }
    LaunchedEffect(Unit) {
        val h = ArcadeFX.hold
        anims.forEachIndexed { i, a -> launch { a.animateTo(1f, easeOut(0.9 * h, delay = i * 0.16 * h)) } }
    }
    Spacer(modifier.size(1.dp).graphicsLayer().drawBehind {
        val k = density
        for (i in 0 until rings) {
            val g = anims[i].value
            val sc = 0.12f + 0.88f * g
            val w = size * k * sc
            val h = size * 0.55f * k * sc
            drawOval(color.opacity(0.95f * (1 - g)), Offset(-w / 2, -h / 2), Size(w, h), style = Stroke((3 - i * 0.6f) * k))
        }
    })
}

/** A puff of dust (or smoke, or steam) from a point: soft blobs rolling out low and up, fading. */
@Composable
fun FeelDust(modifier: Modifier = Modifier, color: Color = colorHex(0xd9bd8a), count: Int = 8, spread: Float = 60f,
             rise: Float = 26f, blob: Float = 26f, seed: Int = 0) {
    val go = remember { Animatable(0f) }
    LaunchedEffect(Unit) { go.animateTo(1f, easeOut(0.75 * ArcadeFX.hold)) }
    Spacer(modifier.size(1.dp).graphicsLayer().drawBehind {
        val k = density
        val g = go.value
        for (i in 0 until count) {
            val a = i.toDouble() / count * PI + PI + libHash(i, seed) * 0.4
            val r = spread * (0.6f + 0.6f * libHash(i + 5, seed))
            val s = blob * (0.7f + 0.6f * libHash(i + 9, seed)) * (0.4f + 1.1f * g)
            val x = cos(a).toFloat() * r * g
            val y = sin(a).toFloat() * r * 0.45f * g - rise * (0.5f + libHash(i + 3, seed)) * g
            drawCircle(color.opacity(0.85f * (1 - g)), s / 2 * k, Offset(x * k, y * k))
        }
    })
}

/** When the screen was last touched (for the shell's idle nudge and its bursts). Fed by the shell's
 *  touch watcher (it never consumes a touch). Times are `Main.now()`; the point is in shell dp. */
object TouchClock {
    var last = -1e9
        private set
    var lastPoint = Offset.Zero
        private set
    var lastPointAt = -1e9
        private set

    fun touched() { last = Main.now() }
    fun touched(at: Offset) { last = Main.now(); lastPoint = at; lastPointAt = last }
}

