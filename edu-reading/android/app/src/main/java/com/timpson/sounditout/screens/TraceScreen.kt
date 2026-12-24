@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.timpson.sounditout.screens

import com.timpson.sounditout.ui.safeArea
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.core.LocalSession
import com.timpson.sounditout.core.Main
import com.timpson.sounditout.core.Pt
import com.timpson.sounditout.core.ReadingContent
import com.timpson.sounditout.core.Voice
import com.timpson.sounditout.ui.ReadItCelebration
import com.timpson.sounditout.draw.StrokeTracerModel
import com.timpson.sounditout.draw.Strokes
import com.timpson.sounditout.draw.TraceMapper
import com.timpson.sounditout.draw.dragEvents
import com.timpson.sounditout.draw.glyph
import com.timpson.sounditout.ui.BackChevron
import com.timpson.sounditout.ui.LocalProgress
import com.timpson.sounditout.ui.glassCircle
import com.timpson.sounditout.ui.noBackSwipe
import com.timpson.sounditout.ui.plainButton
import com.timpson.sounditout.ui.theme.AppGround
import com.timpson.sounditout.ui.theme.Skin
import com.timpson.sounditout.ui.theme.Theme
import com.timpson.sounditout.ui.theme.andika
import com.timpson.sounditout.ui.theme.cardSurfaceStyle
import com.timpson.sounditout.ui.theme.hex
import kotlinx.coroutines.delay
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// Port of Views/TraceView.swift (TraceView + StrokeTracer).
//
// Writing, taught as FORMATION. Each letter is drawn stroke by stroke, in order,
// from a green start dot in the direction of its arrow — because a correctly formed
// letter is the whole point of handwriting practice, and the old coverage check let
// a backwards or scribbled letter pass. A pen-tip demo shows each new letter first.
//
// Drawing pictures has its own studio (GuidedDrawScreen); this is letters and digits.

private enum class TraceMode(val badge: String) {
    LOWER("a"), UPPER("A"), DIGIT("1");
    val next: TraceMode get() = when (this) { LOWER -> UPPER; UPPER -> DIGIT; DIGIT -> LOWER }
}

/** @param only in a Play session: just these letters. */
@Composable
fun TraceScreen(only: List<String>? = null) {
    val progress = LocalProgress.current
    val session = LocalSession.current
    val c = ReadingContent.shared
    val accent = hex(0x7A5EA8)
    var index by remember { mutableIntStateOf(0) }
    var mode by remember { mutableStateOf(TraceMode.LOWER) }   // lowercase first: it's most of what's read
    var advanceToken by remember { mutableIntStateOf(0) }
    // Off once the step starts sliding out or the screen is gone: the letter still
    // queued after a finish must not sound over the session's "up next".
    val alive = remember { booleanArrayOf(true) }
    fun later(s: Double, block: () -> Unit) = Main.after(s) { if (alive[0]) block() }

    fun keys(): List<String> = only ?: when (mode) {
        TraceMode.LOWER -> c.letters.map { it.lower }.sorted()
        TraceMode.UPPER -> c.letters.map { it.upper }.sorted()
        TraceMode.DIGIT -> (0..9).map { it.toString() }
    }
    val keys = keys()
    val itemKey = keys[index % max(keys.size, 1)]

    /** A letter says its SOUND as it appears; a number says its name. */
    fun announce() {
        val ks = keys()
        val k = ks[index % max(ks.size, 1)]
        if (mode == TraceMode.DIGIT) { Voice.say(k); return }
        c.letters.firstOrNull { it.lower == k.lowercase() }?.let { Voice.phoneme(c.phoneme(it)) }
    }
    fun step(d: Int) {
        advanceToken += 1
        val n = keys().size
        index = (index + d + n) % n
        announce()
    }
    val finished = rememberUpdatedState {
        StudioFx.yes()
        StudioFx.celebrate()
        progress.wroteLetter(itemKey)
        session?.scored()
        // The letter again — unless that was the session's last: "up next" follows.
        if (session?.finished != true) later(0.6) { announce() }
        val token = advanceToken
        later(2.8) { if (token == advanceToken) step(1) }
    }

    LaunchedEffect(Unit) { announce() }
    StopWhenExiting { alive[0] = false }
    DisposableEffect(Unit) { onDispose { alive[0] = false } }

    // The edge-swipe exclusion goes on the tracing card: Android honours only 200dp per edge.
    Box(Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }) {
        AppGround()
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeArea)) {
            // Clear of the back chevron and the a/A/1 toggle, which sit at the top.
            Column(
                // In a Play session, clear of its skip button and dots along the bottom
                // (they covered the → arrow).
                Modifier.fillMaxSize().padding(start = 18.dp, end = 18.dp, bottom = if (session == null) 18.dp else 54.dp, top = 56.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                key(itemKey) {
                    StrokeTracer(
                        itemKey, Strokes.strokes(itemKey) ?: emptyList(), accent,
                        onStroke = { StudioFx.pick() }, onDone = { finished.value() },
                        modifier = Modifier.fillMaxWidth().weight(1f).cardSurfaceStyle(),
                    )
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    GlassButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back one") { step(-1) }
                    Spacer(Modifier.weight(1f))
                    Text(
                        "${index % max(keys.size, 1) + 1} / ${keys.size}",
                        style = andika(14, bold = true).copy(fontFeatureSettings = "tnum"),
                        color = Skin.live.onSkySoft,
                    )
                    Spacer(Modifier.weight(1f))
                    GlassButton(Icons.AutoMirrored.Rounded.ArrowForward, "Next") { step(1) }
                }
            }
            BackChevron(Modifier.align(Alignment.TopStart).padding(start = 10.dp, top = 6.dp))
            if (only == null) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(end = 10.dp, top = 6.dp).size(42.dp).glassCircle()
                        .plainButton("Small letters, capitals or numbers") { mode = mode.next; index = 0; announce() },
                    contentAlignment = Alignment.Center,
                ) { Text(mode.badge, style = andika(19, bold = true), color = Skin.live.cardInk) }
            }
        }
    }
}

@Composable
private fun GlassButton(icon: ImageVector, label: String, action: () -> Unit) {
    Box(Modifier.size(42.dp).glassCircle().plainButton(label, action), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = Skin.live.cardInk, modifier = Modifier.size(20.dp))
    }
}

/** The tracing surface: guide, start dot and arrow, a pen-tip demo, and the judging. */
@Composable
private fun StrokeTracer(
    key: String, strokes: List<Strokes.Stroke>, accent: Color,
    onStroke: () -> Unit, onDone: () -> Unit, modifier: Modifier,
) {
    val m = remember(key) { StrokeTracerModel(strokes) }
    m.onStroke = onStroke
    m.onDone = onDone
    LaunchedEffect(m) { m.runDemo() }
    DisposableEffect(m) { onDispose { m.dispose() } }
    // The demo's 60 Hz timer.
    val demoOn = m.demo != null
    // Paced by the clock, not by frames: on a busy phone a frame can take longer than
    // 1/60 s, and counting frames then stretched the demo until it never paused.
    LaunchedEffect(demoOn) {
        val tick = 1_000_000_000L / 60
        var last = System.nanoTime()
        while (m.demo != null) {
            delay(1000L / 60)
            val n = ((System.nanoTime() - last) / tick).coerceIn(1, 30)
            repeat(n.toInt()) { if (m.demo != null) m.tickDemo() }
            last += n * tick
        }
    }

    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val dp = density.density
        val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
        val map = remember(w, h, key) { TraceMapper(strokes, true, w, h, dp) }
        val mapNow by rememberUpdatedState(map)
        val cardInkSoft = Skin.live.cardInkSoft
        val nudgeScale by animateFloatAsState(if (m.nudge) 1.25f else 1f, spring(0.5f, 632f), label = "nudge")
        val glow by animateFloatAsState(if (m.nudge) 10f else 3f, spring(0.5f, 632f), label = "glow")
        Box(
            Modifier.fillMaxSize().noBackSwipe().testTag("traceCanvas")
                .semantics { stateDescription = if (m.done) "done" else "stroke ${m.strokeIndex}" }
                .pointerInput(m) {
                    dragEvents(onMove = { p, _ -> m.touchMove(Pt(p.x, p.y), mapNow) }, onEnd = { _, _ -> m.touchEnd() })
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                fun v(p: Pt) = map.view(p).let { Offset(it.x, it.y) }
                fun path(pts: List<Pt>): Path {
                    val p = Path()
                    pts.firstOrNull()?.let { p.moveTo(v(it).x, v(it).y) }
                    for (q in pts.drop(1)) p.lineTo(v(q).x, v(q).y)
                    return p
                }
                // Three-line paper: top line, dashed midline, baseline — the lines a child
                // writes on at school, so lowercase sits at the right height.
                val line = cardInkSoft.copy(alpha = cardInkSoft.alpha * 0.35f)
                for (y in listOf(0f, 1f)) {
                    val vy = v(Pt(0f, y)).y
                    drawLine(line, Offset(16 * dp, vy), Offset(size.width - 16 * dp, vy), 1.5f * dp)
                }
                val my = v(Pt(0f, 0.5f)).y
                drawLine(line, Offset(16 * dp, my), Offset(size.width - 16 * dp, my), 1.2f * dp,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6 * dp, 6 * dp)))
                // The whole shape, faint and wide — where the ink should go.
                for (s in strokes) drawPath(path(s.points), cardInkSoft.copy(alpha = cardInkSoft.alpha * 0.14f),
                    style = Stroke(map.band * 1.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                // Finished strokes, and the traced part of the current one, in ink.
                for (i in 0 until min(m.strokeIndex, strokes.size)) {
                    val s = strokes[i]
                    if (s.isDot) s.points.firstOrNull()?.let { drawCircle(accent, map.ink * 0.65f, v(it)) }
                    else drawPath(path(s.points), accent, style = Stroke(map.ink, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                if (!m.done && m.strokeIndex < strokes.size) {
                    val s = strokes[m.strokeIndex]
                    if (!s.isDot) {
                        drawPath(path(s.points), accent.copy(alpha = 0.55f), style = Stroke(2.5f * dp, cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(2 * dp, 9 * dp))))
                        drawPath(path(s.points.take(m.progress + 1)), accent,
                            style = Stroke(map.ink, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                    // The green dot where the finger goes next, with an arrow the way the stroke runs.
                    val at = s.points[min(m.progress, s.points.size - 1)]
                    val p = v(at)
                    val d = map.band * 1.25f
                    val r = d / 2 * nudgeScale
                    val g = glow * dp
                    // SwiftUI's .shadow(Theme.go 45%, radius 3 / 10 nudged): a blurred copy
                    // glowing past the dot (a gradient ending at its edge hid under it).
                    drawIntoCanvas { c ->
                        c.nativeCanvas.drawCircle(p.x, p.y, r, android.graphics.Paint().apply {
                            isAntiAlias = true
                            color = Theme.go.copy(alpha = 0.45f).toArgb()
                            if (g > 0f) maskFilter = android.graphics.BlurMaskFilter(g, android.graphics.BlurMaskFilter.Blur.NORMAL)
                        })
                    }
                    drawCircle(Theme.go, r, p)
                    if (!s.isDot && m.progress < s.points.size - 4) {
                        val ahead = v(s.points[min(m.progress + 5, s.points.size - 1)])
                        val angle = atan2((ahead.y - p.y).toDouble(), (ahead.x - p.x).toDouble())
                        val c = Offset(p.x + (cos(angle) * d * 0.95).toFloat(), p.y + (sin(angle) * d * 0.95).toFloat())
                        drawPath(arrowHead(c, d * 0.5f, angle), Theme.go)
                    }
                }
                // The finger always leaves a mark — faint where it wanders, so a child
                // never touches the card and sees nothing happen.
                if (m.live.size > 1) {
                    val p = Path()
                    p.moveTo(m.live[0].x, m.live[0].y)
                    for (q in m.live.drop(1)) p.lineTo(q.x, q.y)
                    drawPath(p, accent.copy(alpha = 0.22f), style = Stroke(map.ink * 0.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                m.demo?.let { (ds, dt) ->
                    if (ds < strokes.size) {
                        val pts = strokes[ds].points
                        val q = v(pts[min((dt * (pts.size - 1)).toInt(), pts.size - 1)])
                        glyph("👆", max(34 * dp, map.band * 1.5f), Offset(q.x + map.band * 0.2f, q.y + map.band * 0.55f))
                    }
                }
            }
            // The stroke number on the start dot.
            if (!m.done && m.strokeIndex < strokes.size && m.progress == 0) {
                val s = strokes[m.strokeIndex]
                val p = map.view(s.points[0])
                val d = map.band * 1.25f
                Text(
                    "${m.strokeIndex + 1}",
                    style = andika(d * 0.55f / dp, bold = true), color = Color.White,
                    modifier = Modifier
                        .offset { IntOffset(p.x.roundToInt(), p.y.roundToInt()) }
                        .centeredOnOrigin()
                        .graphicsLayer { scaleX = nudgeScale; scaleY = nudgeScale },
                )
            }
            if (m.done) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { ReadItCelebration(accent) }
            // Show me again: replays the pen-tip demo.
            Box(
                Modifier.align(Alignment.BottomEnd).padding(10.dp).size(40.dp)
                    .graphicsLayer { alpha = if (m.done) 0f else 1f }
                    .plainButton("Show me again") { m.runDemo() },
                contentAlignment = Alignment.Center,
            ) { com.timpson.sounditout.ui.GlyphIcon(com.timpson.sounditout.ui.Glyphs.handPoint, accent, 17f) }
        }
    }
}

/** Centre a child on its offset point — SwiftUI `.position`. */
private fun Modifier.centeredOnOrigin() = layout { measurable, constraints ->
    val p = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
    layout(0, 0) { p.place(-p.width / 2, -p.height / 2) }
}
