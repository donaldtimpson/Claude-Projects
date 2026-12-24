@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.timpson.sounditout.screens

import com.timpson.sounditout.ui.safeArea
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.BuildConfig
import com.timpson.sounditout.core.Buzz
import com.timpson.sounditout.core.DrawingStore
import com.timpson.sounditout.core.LocalSession
import com.timpson.sounditout.core.Main
import com.timpson.sounditout.core.Pt
import com.timpson.sounditout.core.ReadingContent
import com.timpson.sounditout.core.Voice
import com.timpson.sounditout.draw.ColourTools
import com.timpson.sounditout.draw.ColourTray
import com.timpson.sounditout.draw.Crayon
import com.timpson.sounditout.draw.DrawArt
import com.timpson.sounditout.ui.ReadItCelebration
import com.timpson.sounditout.draw.DrawClock
import com.timpson.sounditout.draw.DrawFx
import com.timpson.sounditout.draw.DrawLibrary
import com.timpson.sounditout.draw.DrawPart
import com.timpson.sounditout.draw.DrawPicture
import com.timpson.sounditout.draw.GuidedDrawModel
import com.timpson.sounditout.draw.GuidedDrawModel.Phase
import com.timpson.sounditout.draw.Strokes
import com.timpson.sounditout.draw.dragEvents
import com.timpson.sounditout.draw.example
import com.timpson.sounditout.draw.glyph
import com.timpson.sounditout.ui.BackChevron
import com.timpson.sounditout.ui.LocalNav
import com.timpson.sounditout.ui.LocalProgress
import com.timpson.sounditout.ui.noBackSwipe
import com.timpson.sounditout.ui.plainButton
import com.timpson.sounditout.ui.theme.AppGround
import com.timpson.sounditout.ui.theme.Phonics
import com.timpson.sounditout.ui.theme.Skin
import com.timpson.sounditout.ui.theme.Theme
import com.timpson.sounditout.ui.theme.cardSurfaceStyle
import com.timpson.sounditout.ui.theme.hex
import com.timpson.sounditout.ui.theme.softShadow
import com.timpson.sounditout.ui.theme.systemSize
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// Port of DrawStudio.swift's GuidedDrawView: a picture built part by part, then
// coloured, stickered, and brought to life. The rules (every tolerance and timing)
// live in draw/GuidedDrawModel.kt; this draws the model and feeds it touches.

/** Voice and Buzz, for the studio. */
internal object StudioFx : DrawFx {
    override fun say(text: String) = Voice.say(text)
    override fun chime() = Voice.chime()
    override fun celebrate() = Voice.celebrate()
    override fun pick() = Buzz.pick()
    override fun yes() = Buzz.yes()
}

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Says a picture's word: sounded out when it is one of the reading words. */
internal fun sayPictureWord(name: String) {
    val c = ReadingContent.shared
    val w = c.words.firstOrNull { it.word == name }
    if (w != null) Voice.soundOut(c.sounds(w), w.word, onStep = { })
    else Voice.say(name)
}

/**
 * @param picture the picture to start with. "Next" swaps pictures in place rather than
 *   pushing another screen, so Back always goes straight home.
 * @param next non-null when ▶ should move on to the following picture (the hub) — not in a Play session.
 */
@Composable
fun GuidedDrawScreen(picture: DrawPicture, next: DrawPicture? = null) {
    val progress = LocalProgress.current
    val nav = LocalNav.current
    val session = LocalSession.current
    val context = LocalContext.current
    val m = remember(picture.name) { GuidedDrawModel(picture, chain = next != null, fx = StudioFx) }
    val drawState = remember {
        if (BuildConfig.DEBUG) context.findActivity()?.intent?.getStringExtra("drawstate") else null
    }

    LaunchedEffect(m) {
        DrawingStore.shared.load(progress.profileID)
        m.onKeep = { d -> DrawingStore.shared.keep(d); progress.drewPicture(m.picture.name) }
        m.sayWordFn = { sayPictureWord(m.picture.name) }
        m.begin(drawState)
    }
    DisposableEffect(m) { onDispose { m.dispose() } }
    val pour = m.colourState.pour
    LaunchedEffect(pour) { if (pour != null) m.poured() }

    // iOS switches the edge swipe off for the whole screen. Android honours at most
    // 200dp of exclusion per edge (the bottom-most), so it goes on the canvas, where
    // a stroke starting near the edge must stay a stroke.
    Box(Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }) {
        AppGround()
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeArea)) {
            val compact = maxHeight < 500.dp && maxWidth > maxHeight
            val landSide = minOf(maxHeight - 16.dp, maxWidth - 112.dp - 16.dp - 260.dp)
            // SwiftUI's two spacers share what is left equally (the top one at least 78).
            // In a Play session the session's skip button and dots sit along the bottom
            // edge; without room for them, skip covered the ✓ (Finished).
            val bottomPad = if (session == null) 12.dp else 56.dp
            val portSide = minOf(maxWidth - 32.dp, maxHeight - bottomPad - 42.dp - 150.dp - 78.dp - 4.dp)
            if (compact) {
                // A phone in landscape: canvas and tools side by side.
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 56.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CanvasCard(m, Modifier.size(landSide))
                    Column(Modifier.widthIn(max = 380.dp).fillMaxHeight()) {
                        Spacer(Modifier.height(70.dp))
                        Spacer(Modifier.weight(1f))
                        Tray(m, session != null, next, nav::back)
                        Spacer(Modifier.weight(1f))
                    }
                }
            } else {
                Column(
                    Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, bottom = bottomPad),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Square: the drawing (and its scene) fills the card — no empty bands.
                    Spacer(Modifier.weight(1f))
                    CanvasCard(m, Modifier.size(portSide))
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.fillMaxWidth().heightIn(min = 120.dp), contentAlignment = Alignment.Center) {
                        Tray(m, session != null, next, nav::back)
                    }
                }
            }
            BackChevron(Modifier.align(Alignment.TopStart).padding(start = 10.dp, top = 6.dp))
            Goal(m, Modifier.align(Alignment.TopEnd).padding(end = 12.dp, top = 4.dp))
        }
    }
}

@Composable
private fun Goal(m: GuidedDrawModel, modifier: Modifier) {
    val ex = remember(m.picture.name) { DrawLibrary.example(m.picture) }
    DrawArt(
        ex,
        modifier
            .graphicsLayer { alpha = if (m.phase == Phase.ALIVE) 0f else 1f }
            .softShadow(Color.Black.copy(alpha = 0.1f), 4.dp, 2.dp, 16.dp)
            .background(Skin.live.card, RoundedCornerShape(16.dp))
            .padding(6.dp)
            .size(56.dp),
    )
}

@Composable
private fun CanvasCard(m: GuidedDrawModel, modifier: Modifier) {
    var hop by remember { mutableStateOf(false) }
    val hopK by animateFloatAsState(
        if (hop) 1f else 0f,
        if (hop) spring(dampingRatio = 0.35f, stiffness = 815f) else spring(dampingRatio = 0.45f, stiffness = 322f),
        label = "hop",
    )
    Box(modifier.cardSurfaceStyle().padding(10.dp)) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val wPx = constraints.maxWidth.toFloat()
            val hPx = constraints.maxHeight.toFloat()
            val side = min(wPx, hPx)
            val ox = (wPx - side) / 2
            val oy = (hPx - side) / 2
            val geo by rememberUpdatedState(Triple(side, ox, oy))
            val picture = m.picture
            val phase = m.phase
            Box(
                Modifier.fillMaxSize()
                    .noBackSwipe()
                    .testTag("drawCanvas")
                    .semantics { stateDescription = m.stateLabel }
                    .pointerInput(m) {
                        dragEvents(
                            onMove = { pos, travel ->
                                val (s, x0, y0) = geo
                                val u = Pt((pos.x - x0) / s, (pos.y - y0) / s)
                                m.touchMove(u, s / density.density)
                                ColourTools.move(
                                    m.phase == Phase.COLOUR && !m.needsLift && m.colourReady,
                                    m.colourState, u, travel / density.density,
                                    { m.drawing }, { m.drawing = it },
                                )
                            },
                            onEnd = { pos, travel ->
                                val (s, x0, y0) = geo
                                val u = Pt((pos.x - x0) / s, (pos.y - y0) / s)
                                ColourTools.end(
                                    m.phase == Phase.COLOUR && !m.needsLift && m.colourReady,
                                    m.colourState, u, m.picture, { m.drawing }, { m.drawing = it }, StudioFx,
                                )
                                m.touchEnd()
                                if (m.phase == Phase.ALIVE && travel / density.density < 10f) {
                                    Buzz.pick()
                                    hop = true
                                    Main.after(0.22) { hop = false }
                                    m.sayWordFn()
                                }
                            },
                            onCancel = { _, _ ->
                                ColourTools.cancel(m.colourState)
                                m.touchEnd()
                            },
                        )
                    },
            ) {
                DrawArt(
                    m.drawing,
                    Modifier.fillMaxSize().graphicsLayer {
                        val k = 1f + 0.07f * hopK
                        scaleX = k; scaleY = k
                        translationY = -side * 0.05f * hopK
                    },
                    alive = phase == Phase.ALIVE,
                    scenery = phase == Phase.ALIVE,
                    guides = if (phase == Phase.TRACE) m.order.drop(m.step) else emptyList(),
                    current = if (phase == Phase.TRACE) m.currentPart else null,
                    liveInk = if (phase == Phase.TRACE) m.segs + listOf(m.ink) else listOf(m.colourState.scribble),
                    liveColour = if (phase == Phase.TRACE) m.traceInk else m.colourState.colour,
                    liveFaint = m.faint,
                    pour = m.colourState.pour,
                )
                m.hintAt?.let { h ->
                    TapHint(Modifier.offset { IntOffset((ox + h.x * side).roundToInt(), (oy + h.y * side).roundToInt()) })
                }
                val cp = m.currentPart
                if (phase == Phase.TRACE && !m.choosing && cp != null && picture.parts[cp].kind != DrawPart.Kind.FREE) {
                    Marker(m, cp, side, ox, oy)
                }
                DemoHand(m, side, ox, oy)
                if (phase == Phase.ALIVE) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { ReadItCelebration(Theme.go) }
            }
        }
    }
}

/** Green dot where the finger goes next, with an arrow the way the line runs. */
@Composable
private fun Marker(m: GuidedDrawModel, part: Int, side: Float, ox: Float, oy: Float) {
    val s = m.strokes[part].firstOrNull() ?: return
    if (s.points.isEmpty()) return
    val nudge = m.nudge
    val scale by animateFloatAsState(if (nudge) 1.3f else if (m.touching) 0.8f else 1f,
        spring(dampingRatio = 0.5f, stiffness = 632f), label = "marker")
    val glow by animateFloatAsState(if (nudge) 12f else 4f, spring(dampingRatio = 0.5f, stiffness = 632f), label = "glow")
    val pts = m.points(part)
    val pp = m.progressPt
    Canvas(Modifier.fillMaxSize()) {
        val at = pts[min(pp, pts.size - 1)]
        val p = Offset(ox + at.x * side, oy + at.y * side)
        val d = max(34.dp.toPx(), side * 0.09f)
        withTransform({ scale(scale, scale, p) }) {
            // SwiftUI's .shadow(Theme.go 50%, radius 4 / 12 nudged): a blurred copy of
            // the ringed dot, glowing out past the white ring. (A radial gradient
            // stopped at the dot's own edge and was hidden under it.)
            val g = glow.dp.toPx()
            drawIntoCanvas { c ->
                val glowPaint = android.graphics.Paint().apply {
                    isAntiAlias = true
                    color = Theme.go.copy(alpha = 0.5f).toArgb()
                    maskFilter = android.graphics.BlurMaskFilter(g, android.graphics.BlurMaskFilter.Blur.NORMAL)
                }
                c.nativeCanvas.drawCircle(p.x, p.y, d / 2 + 1.5.dp.toPx(), glowPaint)
            }
            drawCircle(Theme.go, d / 2, p)
            drawCircle(Color.White, d / 2, p, style = Stroke(3.dp.toPx()))
        }
        if (!s.isDot && pp < pts.size - 4) {
            val ahead = pts[min(pp + 5, pts.size - 1)]
            val angle = atan2((ahead.y - at.y).toDouble(), (ahead.x - at.x).toDouble())
            val c = Offset(p.x + (cos(angle) * d * 0.95).toFloat(), p.y + (sin(angle) * d * 0.95).toFloat())
            drawPath(arrowHead(c, d * 0.45f, angle), Theme.go)
        }
    }
}

/** SF "arrowtriangle.right.fill" at a font size, turned to `angle` (radians). */
internal fun arrowHead(c: Offset, fontSize: Float, angle: Double): Path {
    val h = fontSize * 0.78f        // the glyph's height
    val w = fontSize * 0.72f        // and its length along the arrow
    fun pt(x: Float, y: Float): Offset {
        val ca = cos(angle).toFloat(); val sa = sin(angle).toFloat()
        return Offset(c.x + x * ca - y * sa, c.y + x * sa + y * ca)
    }
    val a = pt(w / 2, 0f); val b = pt(-w / 2, -h / 2); val d = pt(-w / 2, h / 2)
    return Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(d.x, d.y); close() }
}

@Composable
private fun DemoHand(m: GuidedDrawModel, side: Float, ox: Float, oy: Float) {
    val start = m.demoStart ?: return
    val part = m.currentPart ?: return
    val pts = m.strokes[part].firstOrNull()?.points ?: return
    if (pts.isEmpty()) return
    val now by produceState(DrawClock.now(), start) {
        while (true) { withFrameNanos { }; value = DrawClock.now() }
    }
    val d = min(max((now - start) / m.demoDuration, 0.0), 1.0)
    Canvas(Modifier.fillMaxSize()) {
        val q = pts[min((d * (pts.size - 1)).toInt(), pts.size - 1)]
        glyph("👆", side * 0.11f, Offset(ox + q.x * side + side * 0.02f, oy + q.y * side + side * 0.05f))
    }
}

/** A small hand that taps, over a shape waiting to be coloured. */
@Composable
private fun TapHint(modifier: Modifier) {
    val t = rememberInfiniteTransition(label = "tap")
    val down by t.animateFloat(0f, 1f, infiniteRepeatable(tween(450, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "down")
    val density = LocalDensity.current
    Box(modifier.size(0.dp)) {
        Text(
            "👆", style = systemSize(54f),
            modifier = Modifier
                .layoutCentered()
                .graphicsLayer {
                    val k = 1f - 0.15f * down
                    scaleX = k; scaleY = k
                    translationY = with(density) { (-6f + 10f * down).dp.toPx() }
                },
        )
    }
}

/** Centre a child on its (zero-size) parent's origin — SwiftUI `.position`. */
private fun Modifier.layoutCentered() = this.then(
    Modifier.layout { measurable, constraints ->
        val p = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0, maxWidth = 10_000, maxHeight = 10_000))
        layout(0, 0) { p.place(-p.width / 2, -p.height / 2) }
    }
)

private enum class TrayKind { CHOOSE, TRACE, COLOUR, ALIVE }

@Composable
private fun Tray(m: GuidedDrawModel, inSession: Boolean, nextParam: DrawPicture?, dismiss: () -> Unit) {
    val session = LocalSession.current
    val kind = when (m.phase) {
        Phase.TRACE -> if (m.choosing) TrayKind.CHOOSE else TrayKind.TRACE
        Phase.COLOUR -> TrayKind.COLOUR
        Phase.ALIVE -> TrayKind.ALIVE
    }
    AnimatedContent(kind, transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(150)) }, label = "tray") { k ->
        when (k) {
            TrayKind.CHOOSE -> {
                val p = m.currentPart
                val opts = p?.let { m.picture.parts[it].options }
                if (p != null && opts != null) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally)) {
                        opts.forEachIndexed { i, o ->
                            Box(
                                Modifier
                                    .softShadow(Color.Black.copy(alpha = 0.08f), 5.dp, 3.dp, 22.dp)
                                    .background(Skin.live.card, RoundedCornerShape(22.dp))
                                    .border(2.dp, Theme.go.copy(alpha = 0.5f), RoundedCornerShape(22.dp))
                                    .plainButton("Choice ${i + 1}") { m.choose(i) }
                                    .padding(10.dp)
                                    .size(84.dp),
                            ) { OptionPreview(o, m.picture.parts[p].ink ?: Crayon.ink) }
                        }
                    }
                }
            }
            TrayKind.TRACE -> Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(64.dp)
                        .softShadow(Color.Black.copy(alpha = 0.08f), 4.dp, 2.dp, 32.dp)
                        .background(Skin.live.card, CircleShape)
                        .plainButton("Show me how") { m.runDemo() },
                    contentAlignment = Alignment.Center,
                ) { Text("👆", style = systemSize(30f)) }
                // How many parts to go: one dot each, filled as they're drawn.
                Row(
                    Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    for (i in m.order.indices) {
                        Box(
                            Modifier.size(if (i == m.step) 14.dp else 10.dp)
                                .background(if (i < m.step) Theme.go else Skin.live.onSky.copy(alpha = 0.65f * 0.3f), CircleShape),
                        )
                    }
                }
            }
            TrayKind.COLOUR -> ColourTray(
                m.colourState, { m.drawing }, { m.drawing = it }, m.picture.stickers, StudioFx, m::finish,
            )
            TrayKind.ALIVE -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Phonics(m.picture.name, 46f, Modifier.plainButton { m.sayWordFn() }.padding(horizontal = 18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (!inSession) {
                        RoundButton(Icons.Rounded.Replay, Skin.live.cardInk, filled = false, label = "Draw it again") { m.again() }
                    }
                    val n = m.next
                    RoundButton(if (!inSession && n == null) Icons.Rounded.Check else Icons.Rounded.PlayArrow, Theme.go, filled = true, label = "Next") {
                        when {
                            session != null -> session.scored()
                            n != null -> m.goNext(n)
                            else -> dismiss()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoundButton(icon: ImageVector, tint: Color, filled: Boolean, label: String, action: () -> Unit) {
    val d = if (filled) 78.dp else 60.dp
    Box(
        Modifier.size(d)
            .softShadow(Color.Black.copy(alpha = 0.12f), 6.dp, 3.dp, d / 2)
            .background(if (filled) tint else Skin.live.card, CircleShape)
            .plainButton(label, action),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = if (filled) Color.White else tint,
            // Material's PlayArrow sits small in its box (14 of 24); at 52 dp its
            // triangle matches SF play.fill at 30 pt heavy, as iOS draws it here.
            modifier = Modifier.size(if (filled && icon == Icons.Rounded.PlayArrow) 52.dp else if (filled) 40.dp else 28.dp))
    }
}

/** One choose-your-own option, drawn by itself and zoomed to fill its button. */
@Composable
private fun OptionPreview(path: String, ink: Long) {
    val pts = remember(path) { Strokes.parse(path).flatMap { it.points } }
    Canvas(Modifier.fillMaxSize()) {
        val first = pts.firstOrNull() ?: return@Canvas
        val minX = pts.minOf { it.x }; val minY = pts.minOf { it.y }
        val w = max(pts.maxOf { it.x } - minX, 0.05f); val h = max(pts.maxOf { it.y } - minY, 0.05f)
        val k = min(size.width / w, size.height / h) * 0.75f
        val ox = size.width / 2 - (minX + w / 2) * k
        val oy = size.height / 2 - (minY + h / 2) * k
        // Curves through the midpoints, not straight lines between the samples: a
        // small option (the sun's "oh") is drawn many times bigger here, and its
        // samples showed as a polygon. Corners stay sharp: the samples are close.
        val p = Path()
        val xs = pts.map { ox + it.x * k }; val ys = pts.map { oy + it.y * k }
        val last = pts.last()
        if (pts.size > 3 && hypot(last.x - first.x, last.y - first.y) < 0.001f) {
            // Closed: smooth all the way round, so the join doesn't show.
            val n = pts.size - 1
            p.moveTo((xs[0] + xs[1]) / 2, (ys[0] + ys[1]) / 2)
            for (i in 1..n) {
                val c = i % n; val d = (i + 1) % n
                p.quadraticTo(xs[c], ys[c], (xs[c] + xs[d]) / 2, (ys[c] + ys[d]) / 2)
            }
        } else {
            p.moveTo(xs[0], ys[0])
            for (i in 1 until pts.size - 1) p.quadraticTo(xs[i], ys[i], (xs[i] + xs[i + 1]) / 2, (ys[i] + ys[i + 1]) / 2)
            if (pts.size > 1) p.lineTo(xs.last(), ys.last())
        }
        drawPath(p, hex(ink), style = Stroke(7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
