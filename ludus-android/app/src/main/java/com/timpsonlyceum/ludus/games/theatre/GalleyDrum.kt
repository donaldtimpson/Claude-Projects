package com.timpsonlyceum.ludus.games.theatre

import com.timpsonlyceum.ludus.core.LudusDice
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.core.Haptics
import com.timpsonlyceum.ludus.core.Heavy
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.LudusMotion
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.core.PtCanvas
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.SfxKind
import com.timpsonlyceum.ludus.core.ToneEvent
import com.timpsonlyceum.ludus.core.ToneSynth
import com.timpsonlyceum.ludus.core.ToneVoice
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.drawSymbolIn
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.easeInOut
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.measureTextPt
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.rememberGameTime
import com.timpsonlyceum.ludus.core.rounded
import com.timpsonlyceum.ludus.core.shadow
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.HUDSpace
import com.timpsonlyceum.ludus.kit.feelAnchor
import com.timpsonlyceum.ludus.kit.libHash
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

// MARK: - Galley Drum (Theatre · Music) — steady beat & rhythm (GalleyDrumView.swift)
//
// A Roman galley rows across the sunset sea, and YOU are the drummer who keeps the rowers in time.
// Captain Brutus counts you in on his woodblock — "1, 2, 3, 4!" — and you beat the big drum:
//   • KEEP THE BEAT: tap on every click, with the drum skin glowing on the beat at first;
//   • ECHO: the captain drums a rhythm, then you drum it straight back (call and response), with
//     the rhythm shown as cards in the classroom syllables (ta = 1 beat, ti-ti = 2 halves, sh = rest).
// The voyage: every Gradus is one leg between two Roman harbours, raced against a rival galley.
//
// Timing is judged against the audio clock: ToneSynth.playTimed returns when the first click
// actually reaches the speaker (output latency included), and taps are stamped on the same
// `Main.now()` clock at touch-down (the pointer event's own uptime).
//
// Continuous ladder (all off `d`):
//   tempo 76 → 112 bpm by 8.5, then on to 132 by 10.5 (tika-tika rounds hold at 116); window ±0.27 s → ±0.09 s
//   1    keep a steady beat, 4 taps, the drum glows on every beat; 1.5 the glow fades out by 2.5
//   2.6  echo: ta and sh;  3.2 keep-the-beat runs 8 beats;  3.8 + ti-ti;  5 + ta-a, two-bar echoes from 5.5
//   6    the cards start to hide;  7.5 + tika-tika;  8.5 + ti-ta-ti

private data class GDCell(val label: String, val onsets: List<Double>, val beats: Int) {
    companion object {
        val ta = GDCell("ta", listOf(0.0), 1)
        val sh = GDCell("sh", emptyList(), 1)
        val titi = GDCell("ti-ti", listOf(0.0, 0.5), 1)
        val taa = GDCell("ta-a", listOf(0.0), 2)
        val tika = GDCell("tika-tika", listOf(0.0, 0.25, 0.5, 0.75), 1)
        val synco = GDCell("ti-ta-ti", listOf(0.0, 0.5, 1.5), 2)
    }
}

private data class GDRound(
    val echo: Boolean,
    val cells: List<GDCell>,
    val bpm: Double,
    val guide: Boolean,          // the drum glows on each beat of your turn
    val showCards: Boolean,
) {
    val beatsLong: Int get() = cells.sumOf { it.beats }
    /** Onsets (in beats from the start of the phrase). */
    val onsets: List<Double>
        get() {
            var b = 0.0
            val out = ArrayList<Double>()
            for (c in cells) { out += c.onsets.map { b + it }; b += c.beats }
            return out
        }
}

private enum class GDStage { idle, countIn, captain, yours, judged }

/** Roman harbours, one leg per Gradus. */
private val gdPorts = listOf("Ostia", "Neapolis", "Syracusae", "Carthago", "Alexandria", "Rhodos", "Athenae",
    "Brundisium", "Massilia", "Gades", "Tarraco", "Roma")

private class GalleyModel : ArcadeModel(GameID.galleyDrum.rawValue) {
    var round by mutableStateOf(GDRound(false, List(4) { GDCell.ta }, 80.0, true, true))
    var stage by mutableStateOf(GDStage.idle)
    var t0 by mutableDoubleStateOf(0.0)                  // clock time of the first count-in click
    var hitOnsets by mutableStateOf(setOf<Int>())        // your onsets matched so far
    var missedOnsets by mutableStateOf(setOf<Int>())
    var extras = 0
    var strokes by mutableIntStateOf(0)                  // each good tap pulls the oars
    var surge by mutableIntStateOf(0)                    // each good bar
    var skin by mutableIntStateOf(0)                     // each tap thumps the skin
    var lesson by mutableStateOf<String?>(null)
    var demo by mutableStateOf(false)                    // the captain is replaying the right rhythm
    var demoT0 by mutableDoubleStateOf(0.0)
    var distance by mutableDoubleStateOf(0.0)
    var offsets by mutableStateOf(mapOf<Int, Double>())  // onset → tap error (s), negative = early
    var youPos by mutableDoubleStateOf(0.0)              // this leg, 0 … 1
    var rivalPos by mutableDoubleStateOf(0.0)
    var leg by mutableIntStateOf(1)                      // which leg (= Gradus) is being sailed
    var docked by mutableStateOf<String?>(null)          // "⚓ First into Neapolis!" when a leg ends
    var timingWord: String? = null                       // "a bit late" after a good but dragging bar
    var shipAnchor: Offset? = null                       // the galley's waterline (shell coordinates)
    private var legDone = false
    private var expected: List<Double> = emptyList()     // clock times of your onsets
    private var window = 0.2
    val timingTolerance: Double get() = window
    private var token = 0
    private var botPlanned = -1
    private var lastRun = -1

    // A call or pulled headphones stop the click track mid-bar: judging against it would be unfair,
    // so the run pauses (resume deals a fresh bar).
    private val offDisrupted = ToneSynth.shared.onDisrupted {
        if (phase == Phase.playing && stage != GDStage.idle && stage != GDStage.judged) pause()
    }

    fun dispose() = offDisrupted()

    /** About 75 s a level for a child: 8 a level; the race runs the whole level. */
    override fun perLevel(level: Int): Int = 8

    override fun onBegin() {
        ToneSynth.shared.prepare(gdTapSound)      // the drum answers the very first tap at once
        // (Swift overrides `begin` to flag a fresh run; here a new `runID` says the same.)
        val freshRun = runID != lastRun
        lastRun = runID
        if (freshRun || leg != level) {
            // A new run (or a new leg): both galleys at the quay.
            distance = 0.0; youPos = 0.0; rivalPos = 0.0; leg = level; docked = null; legDone = false
        } else if (!legDone) {
            // Resuming after a pause: the race stands where it was.
            youPos = progress.toDouble() / perLevel(level)
        }
        next(0.8)
    }

    /** The rival's stroke per round: he needs ~1.5 rounds for each good bar the leg asks of you. */
    private val rivalStep: Double get() = 0.65 / perLevel(level)

    val beat: Double get() = 60 / round.bpm
    /** Where your turn starts (in beats from t0): after the 4-click count-in, and after the captain's phrase when echoing. */
    val yourStart: Double get() = 4 + (if (round.echo) round.beatsLong.toDouble() else 0.0)

    /** Relaxed timing: the climb above the starting 76 bpm is stretched by `timeScale`. */
    private fun relaxed(bpm: Double): Double = 76 + max(0.0, bpm - 76) / timeScale

    fun makeRound(): GDRound {
        var bpm = ramp(76.0, 112.0, to = 8.5) + ramp(0.0, 20.0, from = 8.5, to = 10.5)
        // The plain steady-beat bars stay as review, fading to a rare one (~4%) by Gradus VII.
        val kind = tier(listOf(1.0, 2.6), fadeIn = 1.2, keep = ramp(0.25, 0.04, from = 5.0, to = 7.0))
        if (kind == 0) {
            val n = if (d >= 3.2) 8 else 4
            return GDRound(false, List(n) { GDCell.ta }, relaxed(bpm),
                guide = LudusDice.unit() < ramp(1.0, 0.0, from = 1.5, to = 2.5), showCards = true)
        }
        // Echo: fill 4 (or 8) beats with cells whose kinds fade in with d.
        val bars = if (chance(0.6, from = 5.5, to = 8.0)) 2 else 1
        val pool = listOf(
            GDCell.ta to 3.0, GDCell.sh to 1.2,
            GDCell.titi to ramp(0.0, 2.5, from = 3.8, to = 5.0),
            GDCell.taa to ramp(0.0, 1.0, from = 5.0, to = 6.0),
            GDCell.tika to ramp(0.0, 1.4, from = 7.5, to = 8.5),
            GDCell.synco to ramp(0.0, 1.2, from = 8.5, to = 9.5),
        )
        fun draw(maxBeats: Int): GDCell {
            val ok = pool.filter { it.first.beats <= maxBeats && it.second > 0 }
            var r = LudusDice.unit() * ok.sumOf { it.second }
            for ((c, w) in ok) { if (r < w) return c; r -= w }
            return GDCell.ta
        }
        var cells = listOf<GDCell>()
        for (attempt in 0 until 12) {
            val cs = ArrayList<GDCell>()
            var left = 4 * bars
            while (left > 0) { val c = draw(left); cs.add(c); left -= c.beats }
            cells = cs
            val onsets = cs.sumOf { it.onsets.size }
            val allTa = cs.all { it == GDCell.ta }
            // Start on a sound while young; at least 2 sounds; not just "ta ta ta ta" once rests exist.
            if ((d < 6 && cs.first() == GDCell.sh) || onsets < 2 || (allTa && d > 3) || cs.count { it == GDCell.sh } > bars + 0) continue
            break
        }
        if (GDCell.tika in cells) bpm = min(bpm, 116.0)
        bpm = relaxed(bpm)
        return GDRound(true, cells, bpm, guide = false, showCards = LudusDice.unit() >= ramp(0.0, 0.8, from = 6.0, to = 9.0))
    }

    fun next(after: Double) {
        token += 1
        val tok = token
        stage = GDStage.idle
        Main.after(after) { if (phase == Phase.playing && token == tok) start() }
    }

    private fun start() {
        round = makeRound()
        hitOnsets = emptySet(); missedOnsets = emptySet(); extras = 0; lesson = null; demo = false; offsets = emptyMap(); timingWord = null
        if (legDone) {          // a new leg: both ships back at the quay of the port just reached
            legDone = false; youPos = 0.0; rivalPos = 0.0; leg = level; docked = null
        }
        val b = beat
        val ev = ArrayList<ToneEvent>()
        for (i in 0 until 4) ev.add(ToneEvent(at = i * b, midi = if (i == 0) 88 else 81, vel = 0.9f, dur = 0.08, voice = ToneVoice.block))
        if (round.echo) {
            for (o in round.onsets) ev.add(ToneEvent(at = (4 + o) * b, midi = 43, vel = 0.9f, dur = 0.5, voice = ToneVoice.tom))
            for (i in 0 until round.beatsLong) ev.add(ToneEvent(at = (4 + i) * b, midi = if (i % 4 == 0) 88 else 81, vel = 0.35f, dur = 0.08, voice = ToneVoice.block))
        }
        // The click carries on under your turn (softer), so there's always a pulse to lock to.
        val ys = yourStart.toInt()
        for (i in 0 until round.beatsLong) ev.add(ToneEvent(at = (ys + i) * b, midi = if (i % 4 == 0) 88 else 81, vel = 0.45f, dur = 0.08, voice = ToneVoice.block))
        // Window: from ±0.27 s to ±0.09 s, and never so wide that two onsets share it.
        val ons = round.onsets
        val gaps = ons.drop(1).zip(ons).map { (a, c) -> (a - c) * b }
        window = min(ramp(0.27, 0.09, to = 9.0) * timeScale, (gaps.minOrNull() ?: 1.0) * 0.45)
        // A short "Ready…" before the first click, so the count-in never takes anyone by surprise.
        t0 = ToneSynth.shared.playTimed(ev, lead = 0.7)
        expected = ons.map { t0 + (yourStart + it) * b }
        stage = GDStage.countIn
        val now = Main.now()
        val tok = token
        fun at(t: Double, f: () -> Unit) {
            Main.after(max(0.0, t - now)) { if (phase == Phase.playing && token == tok) f() }
        }
        if (round.echo) at(t0 + 4 * b - 0.05) { stage = GDStage.captain }
        // LUDUS_PACE: each count-in click on the audio clock, so a capture can freeze both platforms
        // on the same moment of the count-in (LUDUS_FREEZE=[Galley] count n).
        if (com.timpsonlyceum.ludus.core.LudusDebug.isDebug && com.timpsonlyceum.ludus.core.LudusDebug.has("LUDUS_PACE")) {
            for (i in 0 until 4) at(t0 + i * b) { com.timpsonlyceum.ludus.core.LudusDebug.log("[Galley] count ${i + 1}") }
        }
        at(t0 + yourStart * b - window - 0.02) { stage = GDStage.yours }
        at((expected.lastOrNull() ?: t0) + window + 0.15) { judge() }
    }

    /** A tap on the drum (touch-down time on the `Main.now()` clock). */
    fun tap(t: Double) {
        if (phase != Phase.playing) return
        ToneSynth.shared.play(gdTapSound)
        skin += 1
        Haptics.tap(0.7)
        if (LudusDebug.has("LUDUS_GD_LOG")) LudusDebug.log("GD tap stage=$stage err=" + expected.map { String.format(java.util.Locale.US, "%.3f", t - it) }.minByOrNull { abs(it.toDouble()) } + " win=" + String.format(java.util.Locale.US, "%.3f", window) + " late=" + String.format(java.util.Locale.US, "%.3f", Main.now() - t))
        if (stage != GDStage.yours) return
        // Match the nearest not-yet-hit onset inside the window.
        var best: Int? = null
        for ((i, e) in expected.withIndex()) {
            if (i in hitOnsets || abs(t - e) > window) continue
            if (best == null || abs(t - e) < abs(t - expected[best])) best = i
        }
        if (best != null) {
            hitOnsets = hitOnsets + best
            offsets = offsets + (best to (t - expected[best]))
            strokes += 1
        } else {
            extras += 1
        }
    }

    private fun judge() {
        if (stage != GDStage.yours && stage != GDStage.countIn && stage != GDStage.captain) return
        stage = GDStage.judged
        val missed = expected.indices.toSet() - hitOnsets
        // Very young drummers: a stray extra tap is forgiven at first.
        val extraOK = if (d < 2.2) 1 else 0
        rivalPos = min(1.0, rivalPos + rivalStep)
        if (missed.isEmpty() && extras <= extraOK) {
            surge += 1          // the galley lunges ahead with a spray wake (GDShip)
            distance += 1
            Sfx.play(SfxKind.whoosh, 0.6f)
            Sfx.play(SfxKind.splash, 0.35f)
            shipAnchor?.let { burst(it) }
            // How was the timing, on average? (Only worth a word when it clearly drags or rushes.)
            val mean = offsets.values.sum() / max(1, offsets.size)
            if (abs(mean) > window * 0.4) timingWord = if (mean > 0) "a bit late!" else "a bit early!"
            val per = perLevel(level).toDouble()
            val climbed = hit()
            praise(surge)
            if (climbed) {
                youPos = 1.0; legDone = true
                val port = gdPorts[leg % gdPorts.size]
                docked = if (rivalPos >= 1) "⚓ $port — the rival got there first!" else "⚓ First into $port!"
            } else {
                youPos = progress / per
                if (rivalPos >= 1 && docked == null) docked = "🚩 The rival has docked — keep rowing!"
            }
            next(if (climbed) 1.6 else 0.9)
            return
        }
        if (rivalPos >= 1 && docked == null) docked = "🚩 The rival has docked — keep rowing!"
        missedOnsets = missed
        lesson = if (missed.isNotEmpty()) {
            if (round.echo) "Listen again: " + round.cells.joinToString(" · ") { it.label }
            else (if (missed.size == expected.size) "Tap the drum on every click!" else "Keep going on every beat — ${missed.size} missed")
        } else "Too many taps — only drum on the sounds"
        val lastHeart = miss(delay = 2.5)
        // The captain plays it again (cards lighting up) so the right rhythm is heard.
        val b = beat
        val ev = ArrayList<ToneEvent>()
        for (o in round.onsets) ev.add(ToneEvent(at = o * b, midi = 43, vel = 0.9f, dur = 0.5, voice = ToneVoice.tom))
        for (i in 0 until round.beatsLong) ev.add(ToneEvent(at = i * b, midi = 81, vel = 0.3f, dur = 0.08, voice = ToneVoice.block))
        val tok = token
        Main.after(0.6) {
            if (phase != Phase.playing || token != tok) return@after
            demoT0 = ToneSynth.shared.playTimed(ev, lead = 0.1)
            demo = true
            if (lastHeart) return@after
            next(0.1 + round.beatsLong * b + 1.0)
        }
    }

    // MARK: Bot — drums the phrase on the audio clock (right, or with one beat skipped)

    override fun botAct(correct: Boolean) {
        if (phase != Phase.playing || (stage != GDStage.countIn && stage != GDStage.captain) || botPlanned == token) return
        botPlanned = token
        val times = expected.toMutableList()
        if (!correct && times.isNotEmpty()) times.removeAt(LudusDice.botBelow(times.size))
        val now = Main.now()
        for (t in times) {
            val whenT = t + Random.nextDouble(-0.025, 0.025)
            // (Stamped with the time it aimed for, as a real finger's touch-down is: a loaded main
            // thread may run this callback late, but a touch's own timestamp isn't.)
            Main.after(max(0.0, whenT - now)) { tap(min(Main.now(), whenT)) }
        }
    }
}

// MARK: View

@Composable
fun GalleyDrumView(onClose: () -> Unit) {
    val model = remember { GalleyModel() }
    DisposableEffect(Unit) { onDispose { model.dispose() } }
    ArcadeShell(model, GameID.galleyDrum.spec!!, accent = Lu.tangerine, onClose = onClose, backdrop = { GDSea() }) {
        // A short stage: the ship, map and drum give up some height so the drum stays on screen.
        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
            // (A phone goes by its whole screen, so the safe area's size — the Dynamic Island, Android's
            // shorter bars — never flips a 874-pt phone between the two layouts.)
            val scr = com.timpsonlyceum.ludus.kit.LudusStage.screen
            val short = if (scr.width < 600) scr.height < 900 else maxHeight.value < 800
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                HUDSpace(58f)
                GDShip(model, Modifier.fillMaxWidth().height((if (short) 172 else 230).dp)
                    // The burst sprays at the waterline, so the praise reads gold on the dark hull.
                    .feelAnchor { model.shipAnchor = Offset(it.x, it.y + (if (short) 72 else 96)) })
                GDCards(model, Modifier.fillMaxWidth().height(100.dp))
                Box(Modifier.fillMaxWidth().height(44.dp), contentAlignment = Alignment.Center) {
                    val l = model.lesson
                    if (l != null) {
                        LuText(l, luFont(16f, Heavy), colorHex(0xffe6a0), maxLines = 2, minimumScaleFactor = 0.7f, align = TextAlign.Center,
                            modifier = Modifier
                                .drawBehind { drawRoundRect(Color.Black.opacity(0.5f), cornerRadius = CornerRadius(size.height / 2)) }
                                .padding(horizontal = 12.dp, vertical = 5.dp))
                    } else SoundHint()
                }
                Spacer(Modifier.weight(1f))
                GDVoyage(model, Modifier.fillMaxWidth().height((if (short) 104 else 128).dp))
                Spacer(Modifier.weight(1f))
                GDDrum(model, Modifier.padding(bottom = 4.dp).fillMaxWidth().height((if (short) 176 else 236).dp))
            }
        }
    }
    TheatreSound(model.phase == ArcadeModel.Phase.playing)
}

/** The sunset sea: a warm sky, a low sun, and rolling bands of waves. */
@Composable
private fun GDSea() {
    PtCanvas(Modifier.fillMaxSize()) { s ->
        val w = s.width
        val h = s.height
        drawRect(Brush.verticalGradient(listOf(colorHex(0x2a2a6a), colorHex(0xc06070), colorHex(0xf4a860)), 0f, h * 0.42f), Offset.Zero, s)
        val sun = Offset(w * 0.72f, h * 0.33f)
        drawCircle(thtRadial(listOf(colorHex(0xfff0b0), colorHex(0xffb050).opacity(0f)), sun, 20f, 90f), 90f, sun)
        drawRect(Brush.verticalGradient(listOf(colorHex(0x2a5a8a), colorHex(0x123050), colorHex(0x0a1a30)), h * 0.4f, h),
            Offset(0f, h * 0.4f), Size(w, h * 0.6f))
    }
}

/** GDHull, in its own frame (w × h; the stern post rises above it). */
private fun hullPath(w: Float, h: Float): Path = Path().apply {
    moveTo(w * 0.02f, -h * 0.6f)
    quadraticTo(-w * 0.04f, 0f, w * 0.12f, 0f)
    lineTo(w - w * 0.02f, 0f)
    quadraticTo(w, h * 0.98f, w - w * 0.12f, h)
    lineTo(w * 0.16f, h)
    quadraticTo(w * 0.02f, h, w * 0.02f, -h * 0.6f)
    close()
}

private fun sailPath(w: Float, h: Float): Path = Path().apply {
    moveTo(0f, 0f)
    lineTo(w, 0f)
    quadraticTo(w + w * 0.1f, h / 2, w - w * 0.06f, h)
    lineTo(w * 0.06f, h)
    quadraticTo(w * 0.16f, h / 2, 0f, 0f)
    close()
}

/**
 * The galley: a hull with a curled stern, a striped sail, rowers' heads along the rail, oars that
 * sweep on every good beat, and Captain Brutus on the stern deck counting you in.
 */
@Composable
private fun GDShip(model: GalleyModel, modifier: Modifier) {
    val time = rememberGameTime(model.phase)
    var oar by remember { mutableStateOf(false) }
    val oarK by animateFloatAsState(if (oar) 1f else 0f, easeOut(0.12), label = "oar")
    val lunge = remember { Animatable(0f) }
    var spray by remember { mutableIntStateOf(0) }
    val first = remember { intArrayOf(model.strokes, model.surge) }
    LaunchedEffect(model.strokes) {
        if (first[0] == model.strokes) return@LaunchedEffect
        first[0] = model.strokes
        oar = !oar
    }
    LaunchedEffect(model.surge) {
        if (first[1] == model.surge) return@LaunchedEffect
        first[1] = model.surge
        if (LudusMotion.reduced) return@LaunchedEffect   // Reduce Motion: no lunge, no spray
        spray += 1
        launch { lunge.animateTo(1f, easeOut(0.2)) }
        delay(220)
        lunge.animateTo(0f, swiftSpring(0.9, 0.75))
    }
    // The rowers' "hup!" on every click of the count-in and your turn (read off the audio clock).
    fun hup(): Double {
        if (model.stage != GDStage.countIn && model.stage != GDStage.yours && model.stage != GDStage.captain) return 0.0
        val p = (Main.now() - model.t0) / model.beat
        if (p < 0) return 0.0
        return max(0.0, 1 - (p - floor(p)) * 4)
    }
    BoxWithConstraints(modifier) {
        val w = maxWidth.value
        val h = maxHeight.value
        // Waves scrolling past (faster as the ship goes farther)
        PtCanvas(Modifier.fillMaxSize()) { s ->
            val t = time.value
            val speed = 30 + min(60.0, model.distance * 3)
            for (row in 0 until 3) {
                val y = s.height * (0.72f + row * 0.1f)
                val shift = ((t * speed * (1 + row * 0.4)) % 60).toFloat()
                val p = Path()
                var x = -60f - shift
                p.moveTo(x, y)
                while (x < s.width + 60) {
                    p.quadraticTo(x + 15, y - 7, x + 30, y)
                    p.quadraticTo(x + 45, y + 5, x + 60, y)
                    x += 60
                }
                drawPath(p, Color.White.opacity(0.25f - row * 0.05f), style = Stroke(2f))
            }
        }
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val l = lunge.value
                rotationZ = -3f * l
                transformOrigin = TransformOrigin(0.5f, 1f)
                translationX = w * 0.07f * l * density
                translationY = (sin(time.value * 1.6) * 3).toFloat() * density
            },
        ) {
            // The still parts of the ship: hull, eye, mast, sail.
            PtCanvas(Modifier.fillMaxSize()) { _ ->
                val hw = w * 0.86f
                val hh = h * 0.26f
                translate(w * 0.5f - hw / 2, h * 0.66f - hh / 2) {
                    drawPath(hullPath(hw, hh), Brush.verticalGradient(listOf(colorHex(0x8a4a22), colorHex(0x4a220e)), 0f, hh))
                }
                // Eye on the bow (Roman ships wore one)
                drawCircle(Color.White, 6f, Offset(w * 0.86f, h * 0.63f))
                drawCircle(Color.Black, 3f, Offset(w * 0.86f, h * 0.63f))
                // Mast + sail
                drawRect(colorHex(0x5a3216), Offset(w * 0.48f - 3, h * 0.3f - h * 0.275f), Size(6f, h * 0.55f))
                val sw = w * 0.36f
                val sh = h * 0.36f
                translate(w * 0.48f - sw / 2, h * 0.27f - sh / 2) {
                    val sail = sailPath(sw, sh)
                    drawPath(sail, Brush.verticalGradient(listOf(colorHex(0xf3e3c0), colorHex(0xd8c098)), 0f, sh))
                    clipPath(sail) {
                        val total = 3 * 9f + 2 * 14f
                        for (i in 0 until 3) drawRect(colorHex(0xb83a2a), Offset(sw / 2 - total / 2 + i * 23f, 0f), Size(9f, sh))
                    }
                    drawPath(sail, colorHex(0x8a5a2a), style = Stroke(1.5f))
                }
            }
            // Rowers' heads and their oars (they sweep with every good tap; heads bob on each click).
            PtCanvas(Modifier.fillMaxSize()) { _ ->
                val hp = hup().toFloat()
                val k = oarK
                val sp = w * 0.045f
                val total = 7 * 14f + 6 * sp
                val dx = -3f + 6f * k
                for (i in 0 until 7) {
                    val cx = w * 0.47f - total / 2 + 7 + i * (14 + sp) + dx
                    val cy = h * 0.53f - 4 * hp
                    drawCircle(colorHex(0xe0a070), 7f, Offset(cx, cy))
                    drawRoundRect(colorHex(0x3a2010), Offset(cx - 7, cy - 7), Size(14f, 6f), CornerRadius(3f))
                }
                val osp = w * 0.045f + 10
                val ototal = 7 * 4f + 6 * osp
                val ang = 26f + (-32f - 26f) * k
                val oh = h * 0.34f
                for (i in 0 until 7) {
                    val cx = w * 0.47f - ototal / 2 + 2 + i * (4 + osp)
                    val top = h * 0.78f - oh / 2
                    rotate(ang, Offset(cx, top)) {
                        drawRoundRect(colorHex(0xc89a5a), Offset(cx - 2, top), Size(4f, oh), CornerRadius(2f))
                    }
                }
            }
            // "Hup!"
            LuText("Hup!", luFont(19f).shadow(Color.Black.opacity(0.7f), 0f, 0f, 2f, androidx.compose.ui.platform.LocalDensity.current.density),
                colorHex(0xfff3c4),
                modifier = Modifier.position(w * 0.68f, h * 0.45f).graphicsLayer {
                    time.value
                    val hp = hup().toFloat()
                    val sc = 0.8f + 0.35f * hp
                    scaleX = sc; scaleY = sc
                    alpha = min(1f, hp * 1.6f)
                    translationY = -8 * hp * density
                })
            // Captain Brutus on the stern
            GDCaptain(model.stage == GDStage.countIn || model.stage == GDStage.captain || model.demo,
                Modifier.position(w * 0.13f, h * 0.42f).size(54.dp, 66.dp))
            GDBubble(model, time, Modifier.position(w * 0.25f, h * 0.12f))
            // a good bar: spray off the bow, a wake churned up behind the stern
            if (spray > 0) key(spray) { GDSpray(spray, w, h) }
        }
    }
}

/** The captain's speech: the count-in numbers, "Listen!" during his phrase, "Your turn!". */
@Composable
private fun GDBubble(model: GalleyModel, time: androidx.compose.runtime.State<Double>, modifier: Modifier) {
    val text by remember(model) {
        derivedStateOf {
            val now = time.value
            val beatNow = (now - model.t0) / model.beat
            when (model.stage) {
                GDStage.countIn -> if (beatNow < 0) "Ready…" else "${min(4, beatNow.toInt() + 1)}!"
                GDStage.captain -> "Listen!"
                GDStage.yours -> if (model.round.echo) "Your turn!" else "Drum!"
                GDStage.judged -> if (model.demo) "Like this!" else (if (model.lesson == null) (model.timingWord?.let { "Bene — $it" } ?: "Bene! 👍") else null)
                GDStage.idle -> null
            }
        }
    }
    val t = text ?: return
    Box(modifier) {
        LuText(t, luFont(20f), colorHex(Lu.inkDark),
            modifier = Modifier
                .drawBehind {
                    drawRoundRect(Color.White, cornerRadius = CornerRadius(14.dp.toPx()))
                    // the tail: a small triangle pointing down under the bubble's left end
                    val k = density
                    val x0 = 12f * k
                    val y0 = size.height - 12f * k + 10f * k
                    val p = Path().apply {
                        moveTo(x0, y0); lineTo(x0 + 14f * k, y0); lineTo(x0 + 7f * k, y0 + 12f * k); close()
                    }
                    drawPath(p, Color.White)
                }
                .padding(horizontal = 12.dp, vertical = 6.dp))
    }
}

/** A good bar's spray: white water thrown up off the bow and churned back off the stern. One-shot. */
@Composable
private fun GDSpray(seed: Int, w: Float, h: Float) {
    val go = remember { Animatable(0f) }
    LaunchedEffect(Unit) { go.animateTo(1f, easeOut(0.85)) }
    PtCanvas(Modifier.fillMaxSize()) { _ ->
        val g = go.value
        for (i in 0 until 18) {
            val bow = i % 3 == 0
            val ox = if (bow) w * 0.9f else w * 0.12f
            val oy = h * (if (bow) 0.7f else 0.74f)
            val dx = if (bow) 20 + 40 * libHash(i, seed) else -(30 + 90 * libHash(i, seed))
            val dy = -(16 + 46 * libHash(i + 5, seed))
            val r = 4 + 7 * libHash(i + 9, seed)
            drawCircle(Color.White.opacity(0.85f * (1 - g)), r / 2, Offset(ox + g * dx, oy + g * dy))
        }
        // the wake: a foamy streak stretching back from the stern
        val ww = w * 0.05f + (w * 0.45f - w * 0.05f) * g
        val cx = w * 0.12f - g * w * 0.2f
        drawRoundRect(Brush.horizontalGradient(listOf(Color.White.opacity(0f), Color.White.opacity(0.7f)), cx - ww / 2, cx + ww / 2),
            Offset(cx - ww / 2, h * 0.77f - 3.5f), Size(ww, 7f), CornerRadius(3.5f), alpha = 0.9f * (1 - g))
    }
}

/** Captain Brutus: a round face under a bronze helmet with a red crest; his mouth opens to call. */
@Composable
private fun GDCaptain(calling: Boolean, modifier: Modifier) {
    PtCanvas(modifier) { s ->
        val w = s.width
        val h = s.height
        // Body (red tunic)
        drawRoundRect(colorHex(0xb8302a), Offset(w * 0.18f, h * 0.58f), Size(w * 0.64f, h * 0.42f), CornerRadius(10f))
        // Face
        ellipse(w * 0.17f, h * 0.22f, w * 0.66f, h * 0.44f, colorHex(0xf0c090))
        // Helmet + crest
        val r = w * 0.36f
        val helm = Path().apply {
            arcTo(Rect(Offset(w * 0.5f, h * 0.36f), r), 180f, 180f, false)
            close()
        }
        drawPath(helm, Brush.linearGradient(listOf(colorHex(0xf0c060), colorHex(0xa07020)), Offset(0f, 0f), Offset(w, h * 0.4f)))
        val cr = w * 0.3f
        val crest = Path().apply { arcTo(Rect(Offset(w * 0.5f, h * 0.2f), cr), 200f, 140f, false) }
        drawPath(crest, colorHex(0xd83a2a), style = Stroke(w * 0.14f, cap = StrokeCap.Round))
        // Eyes, beard, mouth
        ellipse(w * 0.34f, h * 0.4f, w * 0.08f, h * 0.07f, Color.Black)
        ellipse(w * 0.58f, h * 0.4f, w * 0.08f, h * 0.07f, Color.Black)
        ellipse(w * 0.24f, h * 0.5f, w * 0.52f, h * 0.2f, colorHex(0x6a3a1a))
        val mh = if (calling) h * 0.1f else h * 0.03f
        ellipse(w * 0.42f, h * 0.54f, w * 0.16f, mh, colorHex(0x3a0a0a))
    }
}

/**
 * The rhythm as cards: each cell is as wide as its beats, with a drum dot on every sound and its
 * syllable underneath. The cell sounding now is lit (captain's phrase, your turn, the replay).
 */
@Composable
private fun GDCards(model: GalleyModel, modifier: Modifier) {
    val time = rememberGameTime(paused = model.phase != ArcadeModel.Phase.playing || model.stage == GDStage.idle)
    val r = model.round
    val total = r.beatsLong.toDouble()
    var k = 0
    val onsetIdx = r.cells.map { c -> val s = (k until k + c.onsets.size).toList(); k += c.onsets.size; s }
    // Which beat (within the phrase) is sounding now, if any — re-read each tick, so only the lit
    // card changes.
    val pos by remember(model) {
        derivedStateOf {
            val now = time.value
            val b = model.beat
            if (model.demo) (now - model.demoT0) / b
            else when (model.stage) {
                GDStage.captain -> (now - model.t0) / b - 4
                GDStage.yours -> (now - model.t0) / b - model.yourStart
                else -> null
            }
        }
    }
    val litIndex by remember(model) {
        derivedStateOf {
            val p = pos ?: return@derivedStateOf -1
            val rr = model.round
            var st = 0.0
            for ((i, c) in rr.cells.withIndex()) { if (p >= st && p < st + c.beats) return@derivedStateOf i; st += c.beats }
            -1
        }
    }
    BoxWithConstraints(modifier) {
        val gw = maxWidth.value
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for ((i, c) in r.cells.withIndex()) {
                val lit = litIndex == i
                val hidden = !r.showCards && !model.demo && model.stage != GDStage.judged
                val cw = max(10f, ((gw - 6 * (r.cells.size - 1)) * (c.beats / total)).toFloat())
                GDCard(model, c, lit, hidden, onsetIdx[i], Modifier.width(cw.dp).fillMaxHeight())
            }
        }
    }
}

private fun gdDot(c: GDCell): Float = if (c.onsets.size >= 4) 10f else (if (c.onsets.size >= 2) 15f else 22f)

@Composable
private fun GDCard(model: GalleyModel, c: GDCell, lit: Boolean, hidden: Boolean, onsetIdx: List<Int>, modifier: Modifier) {
    val small = model.round.cells.size > 6
    val sc = if (lit) 1.06f else 1f
    Column(
        modifier
            .graphicsLayer { scaleX = sc; scaleY = sc }
            .drawBehind {
                val rr = CornerRadius(10.dp.toPx())
                drawRoundRect(colorHex(if (lit) 0xffe08a else 0xf3e6c8), cornerRadius = rr)
                val lw = (if (lit) 3f else 1.5f) * density
                drawRoundRect(colorHex(if (lit) Lu.tangerine else 0x8a6a48), Offset(lw / 2, lw / 2), Size(size.width - lw, size.height - lw),
                    CornerRadius(10.dp.toPx() - lw / 2), style = Stroke(lw))
            }
            .padding(vertical = 6.dp, horizontal = 2.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (hidden) {
            LuText("?", luFont(30f), colorHex(0x6a4a28))
        } else {
            val measurer = rememberTextMeasurer()
            val dot = gdDot(c)
            PtCanvas(Modifier.fillMaxWidth().weight(1f)) { s ->
                val gw = s.width
                val gh = s.height
                if (c == GDCell.taa) {        // a long sound: the dot rings on across both beats
                    val cw = gw * 0.62f
                    drawRoundRect(colorHex(0x5a3216).opacity(0.6f), Offset(gw * 0.31f + dot - cw / 2, gh / 2 - 3), Size(cw, 6f), CornerRadius(3f))
                }
                if (c.onsets.isEmpty()) drawTextPt(measurer, "🤫", sysFont(if (small) 20f else 26f), Offset(gw / 2, gh / 2))
                for ((j, o) in c.onsets.withIndex()) {
                    val idx = onsetIdx[j]
                    val missed = idx in model.missedOnsets
                    val got = idx in model.hitOnsets
                    val x = gw * ((o + 0.5 / max(1, c.onsets.size) * (if (c.beats == 1) 1 else 0)) / c.beats).toFloat() + (if (c.beats > 1) dot else 0f)
                    val off = model.offsets[idx]
                    val good = off?.let { abs(it) <= model.timingTolerance * 0.4 } ?: true
                    val col = colorHex(if (missed) Lu.coral else (if (got) (if (good) Lu.mint else 0xe0a030) else 0x5a3216))
                    drawCircle(col, dot / 2, Offset(x, gh / 2))
                    // Not by colour alone: a missed beat wears ✗, a beat drummed ✓.
                    if (missed || got) {
                        val g = max(7f, dot * 0.6f)
                        translate(x - g / 2, gh / 2 - g / 2) {
                            drawSymbolIn(if (missed) "xmark" else "checkmark", Color.White, FontWeight.Black, Size(g, g))
                        }
                    }
                    if (off != null) {
                        val tw = min(28f, max(14f, gw / max(1, c.onsets.size) - 4))
                        gdTick(off / model.timingTolerance, tw, Offset(x, max(5f, gh / 2 - dot / 2 - 7)))
                    }
                }
            }
        }
        LuText(if (hidden) " " else c.label, luFont(if (small) 14f else 19f), colorHex(0x4a2a10), maxLines = 2, minimumScaleFactor = 0.7f,
            align = TextAlign.Center)
    }
}

/** One tap's timing: a little bar with a centre notch and a marker where the tap landed (left =
 *  early, right = late), green when it was right on the beat. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.gdTick(offset: Double, width: Float, at: Offset) {
    val o = max(-1.0, min(1.0, offset)).toFloat()
    val good = abs(o) <= 0.4f
    drawRoundRect(colorHex(0x5a3216).opacity(0.25f), Offset(at.x - width / 2, at.y - 2), Size(width, 4f), CornerRadius(2f))
    drawRect(colorHex(0x5a3216).opacity(0.6f), Offset(at.x - 0.75f, at.y - 4), Size(1.5f, 8f))
    val mx = at.x + o * width / 2
    drawCircle(colorHex(if (good) Lu.mint else 0xe0a030), 3.5f, Offset(mx, at.y))
    drawCircle(colorHex(0x4a2a10), 3.5f, Offset(mx, at.y), style = Stroke(1f))
}

/** The big drum: tap anywhere on it. The skin glows on each beat of your turn while `guide` is on,
 *  and thumps (squashes) on every tap. */
@Composable
private fun GDDrum(model: GalleyModel, modifier: Modifier) {
    val time = rememberGameTime(paused = model.phase != ArcadeModel.Phase.playing || model.stage == GDStage.idle, rhythm = true)
    val squash = remember { Animatable(0f) }
    var ripple by remember { mutableIntStateOf(0) }
    val first = remember { intArrayOf(model.skin) }
    LaunchedEffect(model.skin) {
        if (first[0] == model.skin) return@LaunchedEffect
        first[0] = model.skin
        ripple += 1
        squash.animateTo(1f, easeOut(0.05))
        delay(20)
        squash.animateTo(0f, swiftSpring(0.2, 0.4))
    }
    fun glow(): Float {
        if (!model.round.guide || (model.stage != GDStage.yours && model.stage != GDStage.countIn)) return 0f
        val p = (time.value - model.t0) / model.beat
        if (p < -0.1) return 0f
        val f = p - p.rounded()
        return max(0.0, 1 - abs(f) * 5).toFloat()
    }
    BoxWithConstraints(
        modifier
            .semantics { contentDescription = "Drum. Tap in time with the beat" }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // The touch-down's own time, on the Main.now() clock.
                    val ago = (SystemClock.uptimeMillis() - down.uptimeMillis) / 1000.0
                    model.tap(Main.now() - max(0.0, ago))
                    while (true) {
                        val e = awaitPointerEvent()
                        val c = e.changes.firstOrNull { it.id == down.id } ?: break
                        if (!c.pressed) break
                    }
                }
            },
    ) {
        val W = maxWidth.value
        val h = maxHeight.value
        val w = min(W * 0.9f, 340f)
        PtCanvas(Modifier.fillMaxSize()) { _ ->
            // Body
            drawRoundRect(Brush.horizontalGradient(listOf(colorHex(0xa8321e), colorHex(0x6a1a10), colorHex(0xa8321e)), W / 2 - w / 2, W / 2 + w / 2),
                Offset(W / 2 - w / 2, h * 0.62f - h * 0.275f), Size(w, h * 0.55f), CornerRadius(20f))
            // Lacing
            val lw = w * 0.94f
            val lh = h * 0.4f
            translate(W / 2 - lw / 2, h * 0.62f - lh / 2) { clipRect(0f, 0f, lw, lh) {
                val n = 10
                val p = Path()
                for (i in 0..n) {
                    val x = lw * i / n
                    p.moveTo(x, 4f); p.lineTo(x + lw / n / 2, lh - 4)
                    p.moveTo(x + lw / n / 2, lh - 4); p.lineTo(x + lw / n, 4f)
                }
                drawPath(p, colorHex(0xf0dcb0), style = Stroke(2.2f))
            } }
            // Bottom hoop (only its lower rim shows below the body)
            clipRect(0f, h * 0.87f, W, h * 0.97f) {
                drawOval(colorHex(0xd8a850), Offset(W / 2 - w / 2, h * 0.9f - h * 0.08f), Size(w, h * 0.16f), style = Stroke(6f))
            }
        }
        // Skin (squashes on a tap; glows on the beat while guided)
        PtCanvas(Modifier.fillMaxSize()) { _ ->
            val q = squash.value
            val g = glow()
            val sw = w * (1 + 0.03f * q)
            val sh = h * 0.36f * (1 - 0.2f * q)
            val cy = h * 0.34f + 5 * q
            val tl = Offset(W / 2 - sw / 2, cy - sh / 2)
            if (g > 0) {
                // the gold glow around the skin (SwiftUI's shadow, radius 20)
                scale(1f, sh / sw, Offset(W / 2, cy)) {
                    drawCircle(thtRadial(listOf(colorHex(Lu.gold).opacity(g), colorHex(Lu.gold).opacity(g * 0.5f), colorHex(Lu.gold).opacity(0f)),
                        Offset(W / 2, cy), sw / 2 - 6, sw / 2 + 20), sw / 2 + 20, Offset(W / 2, cy))
                }
            }
            drawOval(thtRadial(listOf(colorHex(0xfff2d0), colorHex(0xe0c08a)), Offset(W / 2, cy), 4f, w * 0.5f), tl, Size(sw, sh))
            if (g > 0) drawOval(colorHex(Lu.gold).opacity(g * 0.75f), tl, Size(sw, sh))
            drawOval(colorHex(0xd8a850), tl, Size(sw, sh), style = Stroke(7f))
        }
        // each tap rings out across the skin
        if (ripple > 0) key(ripple) { GDRipple(Modifier.position(W / 2, h * 0.34f).size((w * 0.9f).dp, (h * 0.3f).dp)) }
        LuText("TAP", luFont(22f), colorHex(0x8a5a2a).opacity(if (model.stage == GDStage.yours) 0.9f else 0.35f),
            modifier = Modifier.position(W / 2, h * 0.34f))
    }
}

/** A ring spreading out over the drum skin from a tap. One-shot. */
@Composable
private fun GDRipple(modifier: Modifier) {
    val go = remember { Animatable(0f) }
    LaunchedEffect(Unit) { go.animateTo(1f, easeOut(0.4)) }
    PtCanvas(modifier) { s ->
        val g = go.value
        val k = 0.2f + 0.8f * g
        scale(k, k, Offset(s.width / 2, s.height / 2)) {
            drawOval(colorHex(0x8a5a2a).opacity(0.7f * 0.9f * (1 - g)), Offset(1.5f, 1.5f), Size(s.width - 3, s.height - 3), style = Stroke(3f))
        }
    }
}

/**
 * The chart strip in the open sea: today's leg from one port to the next, with the course dotted
 * across, buoys at each stroke of the leg, your galley (red sail) and the rival (blue), and the
 * harbour's lighthouse at the far end.
 */
@Composable
private fun GDVoyage(model: GalleyModel, modifier: Modifier) {
    val from = gdPorts[(model.leg - 1) % gdPorts.size]
    val to = gdPorts[model.leg % gdPorts.size]
    val per = model.perLevel(model.level)
    val rival by animateFloatAsState(model.rivalPos.toFloat(), easeInOut(0.9), label = "rival")
    val you by animateFloatAsState(model.youPos.toFloat(), swiftSpring(0.7, 0.75), label = "you")
    BoxWithConstraints(modifier) {
        val w = maxWidth.value
        val h = maxHeight.value
        val x0 = w * 0.1f
        val x1 = w * 0.84f
        fun lane(p: Float) = x0 + (x1 - x0) * p
        PtCanvas(Modifier.fillMaxSize()) { s ->
            // The chart
            drawRoundRect(Brush.verticalGradient(listOf(colorHex(0x24527e).opacity(0.9f), colorHex(0x163a5e).opacity(0.9f)), 0f, s.height), Offset.Zero, s, CornerRadius(14f))
            drawRoundRect(colorHex(0xd8b878).opacity(0.7f), Offset(1f, 1f), Size(s.width - 2, s.height - 2), CornerRadius(13f), style = Stroke(2f))
            // Wave marks
            for (i in 0 until 14) {
                val x = ((i * 53) % max(1, s.width.toInt())).toFloat()
                val y = 18f + ((i * 37) % max(1, (s.height - 30).toInt()))
                val p = Path().apply { moveTo(x, y); quadraticTo(x + 7, y - 5, x + 14, y) }
                drawPath(p, Color.White.opacity(0.18f), style = Stroke(1.5f))
            }
            // Islands
            for ((ix, iy, r) in listOf(Triple(0.34f, 0.2f, 10f), Triple(0.62f, 0.17f, 7f), Triple(0.08f, 0.86f, 9f))) {
                val rx = ix * s.width - r
                val ry = iy * s.height - r * 0.6f
                ellipse(rx, ry, r * 2, r * 1.2f, colorHex(0xc9a86a))
                ellipse(rx + r * 0.35f, ry + r * 0.25f - 2, r * 2 - r * 0.7f, r * 1.2f - r * 0.5f, colorHex(0x5f8a4a))
            }
            // The course
            for (ln in listOf(0.42f, 0.66f)) {
                drawLine(colorHex(0xf3e3c0).opacity(0.45f), Offset(x0, s.height * ln), Offset(x1, s.height * ln), 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 6f)))
            }
            // Buoys: one per good bar the leg needs
            for (i in 1 until per) {
                val p = i.toFloat() / per
                drawCircle(colorHex(if (p <= model.youPos) Lu.gold else 0xd8d0c0), 3.5f, Offset(lane(p), h * 0.42f))
            }
            // The lighthouse
            translate(w * 0.92f - 13, h * 0.5f - 23) { gdLighthouse(Size(26f, 46f)) }
        }
        // Ports
        LuText(from, luFont(14f, Heavy), colorHex(0xf3e3c0).opacity(0.9f), maxLines = 1,
            modifier = Modifier.alignLeft(8f, h * 0.13f))
        LuText("⚓ $to", luFont(15f), colorHex(Lu.gold), maxLines = 1, modifier = Modifier.alignRight(w - 8f, h * 0.13f))
        // The rival (blue sail) and you (red stripes)
        GDMiniShip(0x3a7ac8, 0xdbe8f5, Modifier.position(lane(rival), h * 0.66f - 8).size(40.dp, 30.dp))
        GDMiniShip(0xf3e3c0, 0xb83a2a, Modifier.position(lane(you), h * 0.42f - 10).size(46.dp, 34.dp))
        // Leg title / docking news
        LuText(model.docked ?: "Leg ${model.leg}: race to $to!", luFont(13f, Heavy), colorHex(Lu.ink), maxLines = 1, minimumScaleFactor = 0.7f,
            modifier = Modifier.position(w * 0.47f, h * 0.88f)
                .drawBehind { drawRoundRect(Color.Black.opacity(0.35f), cornerRadius = CornerRadius(size.height / 2)) }
                .padding(horizontal = 10.dp, vertical = 3.dp))
    }
}

/** Places a view with its leading edge at x and its centre at y (points). */
private fun Modifier.alignLeft(x: Float, y: Float): Modifier = this.layout { m, c ->
    val p = m.measure(c.copy(minWidth = 0, minHeight = 0))
    layout(c.maxWidth, c.maxHeight) { p.place((x * density).toInt(), (y * density - p.height / 2f).toInt()) }
}

/** Places a view with its trailing edge at x and its centre at y (points). */
private fun Modifier.alignRight(x: Float, y: Float): Modifier = this.layout { m, c ->
    val p = m.measure(c.copy(minWidth = 0, minHeight = 0))
    layout(c.maxWidth, c.maxHeight) { p.place((x * density - p.width).toInt(), (y * density - p.height / 2f).toInt()) }
}


/** A small galley seen side-on, for the chart. */
@Composable
private fun GDMiniShip(sail: Int, stripe: Int, modifier: Modifier) {
    PtCanvas(modifier) { s ->
        val w = s.width
        val h = s.height
        val hull = Path().apply {
            moveTo(0f, h * 0.62f); lineTo(w, h * 0.62f)
            quadraticTo(w * 0.95f, h * 0.9f, w * 0.8f, h * 0.92f)
            lineTo(w * 0.15f, h * 0.92f)
            quadraticTo(w * 0.02f, h * 0.9f, 0f, h * 0.62f)
        }
        drawPath(hull, colorHex(0x6a3a1a))
        drawRect(colorHex(0x3a2010), Offset(w * 0.47f, h * 0.05f), Size(2f, h * 0.6f))
        val sr = Rect(Offset(w * 0.27f, h * 0.08f), Size(w * 0.44f, h * 0.44f))
        drawRoundRect(colorHex(sail), sr.topLeft, sr.size, CornerRadius(3f))
        drawRect(colorHex(stripe), Offset(sr.center.x - 2, sr.top), Size(4f, sr.height))
        for (i in 0 until 4) {
            val x = w * (0.2f + i * 0.17f)
            drawLine(colorHex(0xc89a5a), Offset(x, h * 0.8f), Offset(x - 4, h), 1.2f)
        }
    }
}

/** The harbour's lighthouse (a Pharos in miniature): stone tiers and a fire on top. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.gdLighthouse(s: Size) {
    val w = s.width
    val h = s.height
    ellipse(w * 0.2f, 0f, w * 0.6f, h * 0.22f, thtRadial(listOf(colorHex(0xfff0a0), colorHex(0xffa040).opacity(0f)), Offset(w / 2, h * 0.11f), 1f, w * 0.4f))
    drawRect(colorHex(0xe8dcc0), Offset(w * 0.38f, h * 0.16f), Size(w * 0.24f, h * 0.2f))
    drawRect(colorHex(0xd8c8a0), Offset(w * 0.3f, h * 0.36f), Size(w * 0.4f, h * 0.26f))
    drawRect(colorHex(0xc8b488), Offset(w * 0.2f, h * 0.62f), Size(w * 0.6f, h * 0.38f))
}

/** The child's drum stroke (rendered ahead: ToneSynth.prepare). */
private val gdTapSound = listOf(ToneEvent(midi = 45, vel = 0.95f, dur = 0.5, voice = ToneVoice.tom))
