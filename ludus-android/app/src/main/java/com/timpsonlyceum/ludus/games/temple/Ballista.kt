package com.timpsonlyceum.ludus.games.temple

import com.timpsonlyceum.ludus.core.LudusDice
import com.timpsonlyceum.ludus.core.dicePick
import com.timpsonlyceum.ludus.core.diceShuffled
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.AnswerVerdict
import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.core.GameSpec
import com.timpsonlyceum.ludus.core.Haptics
import com.timpsonlyceum.ludus.core.Heavy
import com.timpsonlyceum.ludus.core.LibraryVoice
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.LudusMotion
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.core.PtCanvas
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.SfxKind
import com.timpsonlyceum.ludus.core.answerMark
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.measureTextPt
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.positionBy
import com.timpsonlyceum.ludus.core.layerPosition
import com.timpsonlyceum.ludus.core.rounded
import com.timpsonlyceum.ludus.core.roundedUp
import com.timpsonlyceum.ludus.core.shadow
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.timingCurve
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.HUDSpace
import com.timpsonlyceum.ludus.kit.LibrarySpeakerButton
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

// MARK: - Ballista  (Number Crunchers · aim)  — the reference port (TempleBallistaView.swift)
//
// The legion's practice range: clay pots hide in the grass along a long wooden number line marked by
// little milestones. The centurion calls a number — drag to aim the ballista along the line, let go
// to fire. The stone arcs over and lands; the pot for that number pops up — SMASH if the stone was
// close enough, otherwise it stands there with its number flag and a bracket showing how far off the
// shot was (so every miss shows where the number really lives).
//
// Strand: number sense → place value → negatives → fractions → decimals → estimation. Everything is
// tuned off the continuous difficulty `d` (GameKit).

// MARK: Content

private data class BQ(
    val lo: Double, val hi: Double,
    val minor: Double,                 // tick spacing
    val labels: List<Double>,          // milestones with numbers on them
    val target: Double,
    val call: String,                  // what the centurion shouts
    val sub: String? = null,           // a small line under the call ("halfway between …")
    val say: String,
    val snap: Double? = null,          // aim snaps to this step (the whole-number tiers)
    val tol: Double,                   // hit window (± value units)
    val dots: Int = 0,                 // counting dots under the call (the very start)
    val frac: BFrac? = null,           // the call is a fraction (drawn stacked)
    val onLabelOK: Boolean = false,    // the fully labelled 0–10 start may ask a labelled number
    val rivals: List<Int> = emptyList(), // fractions: the denominators in play
) {
    val span: Double get() = hi - lo
}

/** A fraction or mixed number for the call: whole + n⁄d. */
private data class BFrac(val whole: Int = 0, val n: Int, val d: Int) {
    val value: Double get() = whole + n.toDouble() / d
    val text: String get() = if (whole > 0) "$whole $n/$d" else "$n/$d"
    val say: String
        get() {
            val names = mapOf(2 to "half", 3 to "third", 4 to "quarter", 5 to "fifth", 6 to "sixth", 8 to "eighth", 10 to "tenth")
            val nums = listOf("zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve")
            val base = names[d] ?: "${d}th"
            val part = if (n == 1) (if (d == 2) "one half" else "one $base")
            else (if (n < nums.size) nums[n] else "$n") + " " + (if (d == 2) "halves" else base + "s")
            return if (whole > 0) nums[whole] + " and " + part else part
        }
}

private fun bGcd(a: Int, b: Int): Int = if (b == 0) a else bGcd(b, a % b)

/** A number the way a child writes it: true minus sign, thousands comma, ≤ 2 decimals. */
private fun bFmt(v: Double): String {
    val neg = v < 0
    val a = abs(v)
    var s: String
    if (abs(a - a.rounded()) < 1e-9) {
        val n = a.rounded().toInt()
        s = if (n >= 10_000) String.format(Locale.US, "%d,%03d", n / 1000, n % 1000) else "$n"
    } else {
        s = String.format(Locale.US, "%.2f", a)
        while (s.endsWith("0")) s = s.dropLast(1)
    }
    return (if (neg) "−" else "") + s
}

private fun bSay(v: Double): String =
    if (v < 0) "negative " + bFmt(-v).replace(",", "") else bFmt(v).replace(",", "")

private fun bStride(lo: Double, hi: Double, step: Double): List<Double> {
    val out = ArrayList<Double>()
    var v = lo
    while (v <= hi + step * 0.001) { out.add((v / step).rounded() * step); v += step }
    return out
}

private fun r(a: Int, b: Int): Int = LudusDice.int((a) until (b + 1))

// MARK: Model

private class BallistaModel : ArcadeModel(GameID.ballista.rawValue) {
    enum class Stage { aiming, flying, landed }

    var q by mutableStateOf(BQ(0.0, 10.0, 1.0, bStride(0.0, 10.0, 1.0), 5.0, "5", say = "5", snap = 1.0, tol = 0.4))
    var stage by mutableStateOf(Stage.aiming)
    var aim by mutableStateOf<Double?>(null)
    var shot by mutableStateOf<Double?>(null)
    var shotID by mutableIntStateOf(0)
    var wasHit by mutableStateOf(false)
    var bullseye by mutableStateOf(false)
    var roundID by mutableIntStateOf(0)
    /** The tick whose pot the stone smashed (a miss). */
    var broken by mutableStateOf<Double?>(null)

    private var gen = 0

    /** About 75 s a level for a child: ~5 s an answer at I → 7.5 s by VI: 10 a level. */
    override fun perLevel(level: Int): Int = 10

    override fun onBegin() = next()

    private fun later(t: Double, f: (BallistaModel) -> Unit) {
        val g = gen
        Main.after(t) { if (gen == g && phase == Phase.playing) f(this) }
    }

    private fun next() {
        gen += 1
        var nq = makeQ()
        var guardN = 0
        while ((abs(nq.target - q.target) < 1e-9 || onLabel(nq)) && guardN < 30) { nq = makeQ(); guardN += 1 }
        q = nq
        stage = Stage.aiming; aim = null; shot = null; wasHit = false; bullseye = false; broken = null
        roundID += 1
        if (d < 3.6) LibraryVoice.say(q.say, rate = 0.45f)
    }

    fun sayCall() = LibraryVoice.say(q.say, rate = 0.45f)

    /** Clamp (and snap) a raw value on the current line. */
    fun settle(v: Double): Double {
        var x = min(q.hi, max(q.lo, v))
        q.snap?.let { s -> x = (x / s).rounded() * s }
        return x
    }

    fun fire(raw: Double) {
        if (phase != Phase.playing || stage != Stage.aiming) return
        val v = settle(raw)
        aim = v; shot = v; shotID += 1
        stage = Stage.flying
        Sfx.play(SfxKind.whoosh)
        Haptics.tap(0.6)
        later(0.72) { it.land() }
    }

    private fun land() {
        val s = shot ?: return
        val err = abs(s - q.target)
        // The pot nearest the landing spot shatters (if the stone came down on one).
        val pots = potTicks(q)
        val gap = if (pots.size > 1) pots[1] - pots[0] else q.span
        pots.minByOrNull { abs(it - s) }?.let { near -> if (abs(near - s) <= gap * 0.3) broken = near }
        stage = Stage.landed
        if (err <= q.tol + 1e-9) {
            wasHit = true
            bullseye = err <= q.tol * 0.34 + 1e-9 && q.snap == null
            Sfx.play(SfxKind.thud, 0.6f)
            Sfx.play(SfxKind.pop)
            hit(if (bullseye) 2 else 1)
            if (bullseye) Sfx.play(SfxKind.coin)
            later(1.25) { it.next() }
        } else {
            wasHit = false
            Sfx.play(SfxKind.thud)
            miss(delay = 2.4)
            later(0.35) { m -> LibraryVoice.say("${m.q.say} is here", rate = 0.48f) }
            later(2.5) { m -> if (!m.dying) m.next() }
        }
    }

    override fun botAct(correct: Boolean) {
        if (stage != Stage.aiming) return
        if (correct) { fire(q.target + LudusDice.botDouble(-0.5, 0.5) * q.tol); return }
        var v = q.target + (if (LudusDice.botCoin()) 1 else -1) * q.tol * LudusDice.botDouble(2.5, 5.0)
        if (v < q.lo || v > q.hi) v = q.target + (q.target - v)
        fire(v)
    }

    // MARK: Question maker (all of it off `d`)

    fun makeQ(): BQ {
        val share = ramp(0.05, 0.018, from = 3.0, to = 9.5)       // hit window as a share of the line
        val starts = listOf(1.0, 2.2, 3.2, 4.4, 5.4, 6.2, 7.0, 7.8)
        val k = tier(starts, keep = 0.15)
        /** Thins the milestone labels as `d` climbs past `start`: every one → the middle set → the ends. */
        fun thin(start: Double, all: List<Double>, mid: List<Double>, ends: List<Double>): List<Double> {
            val t = ramp(0.0, 1.0, from = start, to = start + 2.4)
            return if (t < 0.34) all else if (t < 0.7) mid else ends
        }
        fun pick(cands: List<Double>, avoid: List<Double>): Double {
            val free = cands.filter { c -> avoid.none { abs(it - c) < 1e-9 } }
            return (if (free.isEmpty()) cands else free).dicePick()!!
        }
        when (k) {
            0 -> {   // 0–10, whole numbers, snapping
                val labels = thin(1.9, bStride(0.0, 10.0, 1.0), listOf(0.0, 5.0, 10.0), listOf(0.0, 10.0))
                val t = if (labels.size > 3) r(1, 9).toDouble() else pick(bStride(1.0, 9.0, 1.0), labels)
                return BQ(0.0, 10.0, 1.0, labels, t, bFmt(t), say = bSay(t), snap = 1.0, tol = 0.4,
                    dots = if (d < 1.75) t.toInt() else 0, onLabelOK = labels.size > 3)
            }
            1 -> {   // 0–20
                val labels = thin(2.2, bStride(0.0, 20.0, 2.0), listOf(0.0, 10.0, 20.0), listOf(0.0, 20.0))
                val t = pick(bStride(1.0, 19.0, 1.0), labels)
                return BQ(0.0, 20.0, 1.0, labels, t, bFmt(t), say = bSay(t), snap = 1.0, tol = 0.4)
            }
            2 -> {   // 0–100: tens first, then any number
                val labels = thin(3.2, bStride(0.0, 100.0, 10.0), listOf(0.0, 50.0, 100.0), listOf(0.0, 100.0))
                val tens = !chance(1.0, from = 3.2, to = 4.6)
                // "Tens first": while every ten is printed, the round numbers asked are the fives
                // between them (15, 35 …); once the labels thin, the tens themselves come in.
                val t = if (tens) pick(bStride(5.0, 95.0, 5.0), labels) else pick(bStride(3.0, 97.0, 1.0), labels)
                return BQ(0.0, 100.0, 10.0, labels, t, bFmt(t), say = bSay(t), tol = min(4.0, max(2.5, 100 * share)))
            }
            3 -> {   // −10…10
                val labels = thin(4.4, bStride(-10.0, 10.0, 2.0), listOf(-10.0, -5.0, 0.0, 5.0, 10.0), listOf(-10.0, 0.0, 10.0))
                var t = pick(bStride(-9.0, 9.0, 1.0), labels)
                if (t >= 0 && LudusDice.unit() < 0.7) t = -max(1.0, t)      // mostly negatives
                if (labels.contains(t)) t = pick(bStride(-9.0, -1.0, 1.0), labels)
                return BQ(-10.0, 10.0, 1.0, labels, t, bFmt(t), say = bSay(t), snap = 1.0, tol = 0.4)
            }
            4 -> {   // 0–1000
                val labels = thin(5.4, bStride(0.0, 1000.0, 100.0), listOf(0.0, 500.0, 1000.0), listOf(0.0, 1000.0))
                val coarse = !chance(1.0, from = 5.4, to = 6.8)
                // Fine targets are any ten — but never one printed on a milestone.
                val t = pick(if (coarse) bStride(50.0, 950.0, 50.0) else bStride(10.0, 990.0, 10.0), labels)
                return BQ(0.0, 1000.0, 100.0, labels, t, bFmt(t), say = bSay(t), tol = 1000 * share)
            }
            5 -> return fractionQ(starts[5], share)
            6 -> {   // decimals: tenths on 0–1, or x.y on 0–10
                if (LudusDice.coin()) {
                    val labels = thin(7.0, bStride(0.0, 1.0, 0.1), listOf(0.0, 0.5, 1.0), listOf(0.0, 1.0))
                    // While every tenth is printed, ask the halfway hundredths (0.35); tenths come in
                    // as the labels thin. The window stays under half a 0.05 step.
                    val t = pick(bStride(0.05, 0.95, 0.05), labels)
                    return BQ(0.0, 1.0, 0.1, labels, t, bFmt(t), say = bSay(t), tol = min(0.024, max(0.02, share)))
                }
                val labels = thin(7.0, bStride(0.0, 10.0, 1.0), listOf(0.0, 5.0, 10.0), listOf(0.0, 10.0))
                val t = r(1, 9) + r(1, 9) / 10.0
                return BQ(0.0, 10.0, 1.0, labels, (t * 10).rounded() / 10, bFmt(t), say = bSay(t), tol = max(0.2, 10 * share))
            }
            else -> return challenge(r(0, 4), share)
        }
    }

    /** The mixed challenges; a case that can't be made passes to the next (Swift `fallthrough`). */
    private fun challenge(c: Int, share: Double): BQ {
        when (c) {
            0 -> {   // a product on 0–100
                val a = r(3, 9)
                val b = r(3, 9)
                val t = (a * b).toDouble()
                return BQ(0.0, 100.0, 10.0, listOf(0.0, 50.0, 100.0), t, "$a × $b", sub = "work it out, then aim",
                    say = "$a times $b", tol = max(2.0, 100 * share))
            }
            1 -> {   // a sum or difference on 0–1000
                val a = r(12, 60) * 10
                val b = r(5, 35) * 10
                val plus = a + b <= 990 && LudusDice.coin()
                val t = (if (plus) a + b else a - b).toDouble()
                if (t <= 0 || t == 500.0) return challenge(2, share)
                return BQ(0.0, 1000.0, 100.0, listOf(0.0, 500.0, 1000.0), t,
                    "$a ${if (plus) "+" else "−"} $b", sub = "work it out, then aim",
                    say = "$a ${if (plus) "plus" else "minus"} $b", tol = 1000 * share)
            }
            2 -> {   // signed sums on −20…20
                val a = r(-12, 12)
                val b = r(-12, 12)
                val t = (a + b).toDouble()
                if (b == 0 || abs(t) > 19 || a == 0 || t == 0.0) return challenge(3, share)
                val bs = if (b < 0) "− ${-b}" else "+ $b"
                return BQ(-20.0, 20.0, 5.0, listOf(-20.0, 0.0, 20.0), t, "${bFmt(a.toDouble())} $bs", sub = "work it out, then aim",
                    say = "${bSay(a.toDouble())} ${if (b < 0) "minus" else "plus"} ${abs(b)}", snap = 1.0, tol = 0.4)
            }
            3 -> {   // halfway between two marked numbers
                val a = r(10, 40) * 10
                val gap = r(6, 25) * 20
                val b = a + gap
                if (b > 880) return challenge(4, share)
                val t = (a + b) / 2.0
                return BQ(0.0, 1000.0, 100.0, listOf(0.0, a.toDouble(), b.toDouble(), 1000.0), t, "Halfway",
                    sub = "between $a and $b", say = "halfway between $a and $b", tol = 1000 * share)
            }
            else -> {   // 0–10 000
                var t = (r(1, 19) * 500 + (if (LudusDice.coin()) 0 else r(1, 4) * 100)).toDouble()
                if (t == 5000.0) t = 5500.0
                val tt = min(9900.0, t)
                return BQ(0.0, 10_000.0, 1000.0, listOf(0.0, 5000.0, 10_000.0), tt, bFmt(tt), say = bSay(tt), tol = 10_000 * share)
            }
        }
    }

    /** Fractions on the line: 0–1 ticked in the fraction's own parts, later other parts, equivalent
     *  names, and 0–2 / 0–3 with improper and mixed numbers. */
    private fun fractionQ(s: Double, share: Double): BQ {
        val late = chance(1.0, from = s + 1.2, to = s + 2.6)
        var whole = 0
        var hi = 1.0
        if (late && LudusDice.coin()) {                       // a longer line: 0–2 or 0–3
            hi = if (LudusDice.coin()) 2.0 else 3.0
            whole = LudusDice.int(0 until hi.toInt())
        }
        val dens = if (d < s + 0.8 || hi > 1) listOf(2, 3, 4) else listOf(2, 3, 4, 5, 6, 8)
        var dd = dens.dicePick()!!
        var n = r(1, dd - 1)
        // On 0–1, skip a fraction with a rival closer than 0.03: it can't be fairly told apart.
        for (i in 0 until 40) {
            dd = dens.dicePick()!!
            n = r(1, dd - 1)
            if (bGcd(n, dd) == 1 && rivalGap(whole + n.toDouble() / dd, dens, hi) >= 0.03) break
        }
        while (bGcd(n, dd) != 1) n = r(1, dd - 1)
        var f = BFrac(whole, n, dd)
        // Ticks: the fraction's own parts early; later sometimes a different split (estimate).
        var tickDen = dd
        if (late && LudusDice.unit() < 0.5) {
            val other = listOf(2, 3, 4, 5, 10).filter { it != dd && dd % it != 0 && it % dd != 0 }
            tickDen = other.dicePick() ?: dd
        }
        // Equivalent names: 6⁄8 on a line in quarters.
        if (late && whole == 0 && tickDen == dd && dd <= 4 && LudusDice.coin()) {
            val m = if (dd == 2) listOf(2, 3, 4).dicePick()!! else 2
            f = BFrac(0, n * m, dd * m)
        }
        // Past 1, a mixed number or (half the time) the improper fraction.
        if (f.whole > 0 && LudusDice.coin()) f = BFrac(0, f.whole * f.d + f.n, f.d)
        // The window: under half the gap to the nearest OTHER fraction in play.
        val gap = rivalGap(f.value, dens, hi)
        val tol = min(max(0.02, min(hi * share, 0.4 / f.d)), gap * 0.45)
        return BQ(0.0, hi, 1.0 / tickDen, bStride(0.0, hi, 1.0), f.value, f.text, say = f.say, tol = tol, frac = f, rivals = dens)
    }

    companion object {
        /** The called number is printed on a milestone (a free bullseye) — not allowed past the start. */
        fun onLabel(q: BQ): Boolean = !q.onLabelOK && q.labels.any { abs(it - q.target) < q.span * 1e-6 }

        /** The stakes that carry a clay pot: every tick, or every k-th when ticks are dense. */
        fun potTicks(q: BQ): List<Double> {
            val n = (q.span / q.minor).rounded().toInt()
            val every = max(1, (n / 20.0).roundedUp().toInt())
            return (0..n step every).map { q.lo + it * q.minor }
        }

        /** The distance from `v` to the nearest different fraction k⁄e (e in `dens`) on 0…hi. */
        fun rivalGap(v: Double, dens: List<Int>, hi: Double): Double {
            var gap = Double.POSITIVE_INFINITY
            for (e in dens) for (k in 0..(e * hi.toInt())) {
                val w = k.toDouble() / e
                if (abs(w - v) > 1e-9) gap = min(gap, abs(w - v))
            }
            return gap
        }

        /** LUDUS_SELFCHECK: every question at every difficulty is on its line, fractions mean what
         *  they say, windows are positive and narrower than the gap between neighbouring fractions. */
        fun selfCheck() {
            val m = BallistaModel()
            val problems = ArrayList<String>()
            var count = 0
            var rerolled = 0
            for (step in 0 until 54) {
                val lv = 1 + step / 6
                m.startLevel = lv; m.level = lv; m.progress = step % 6 * m.perLevel(lv) / 6
                var stepRerolls = 0
                repeat(120) {
                    var q = m.makeQ(); count += 1
                    var n = 0
                    while (onLabel(q) && n < 30) { q = m.makeQ(); n += 1 }
                    if (n > 0) { rerolled += 1; stepRerolls += 1 }
                    if (onLabel(q)) problems.add("stuck on a milestone ${q.call}")
                    if (q.target < q.lo - 1e-9 || q.target > q.hi + 1e-9) problems.add("off line ${q.call}")
                    if (q.tol <= 0) problems.add("tol ${q.call}")
                    q.frac?.let { f ->
                        if (abs(f.value - q.target) > 1e-9 || f.n <= 0 || f.d < 2) problems.add("frac ${f.text}")
                        if (q.rivals.isEmpty()) problems.add("no rivals ${f.text}")
                        for (e in q.rivals) for (k in 0..(e * q.hi.toInt())) {
                            val w = k.toDouble() / e
                            if (abs(w - q.target) > 1e-9 && abs(w - q.target) <= q.tol) problems.add("$k/$e inside the window of ${f.text}")
                        }
                        if (q.tol < 0.008 * q.span) problems.add("window too tight for ${f.text}")
                    }
                    if (q.sub == null && q.frac == null) {
                        val v = q.call.replace("−", "-").replace(",", "").toDoubleOrNull() ?: Double.NaN
                        if (!(abs(v - q.target) <= 1e-9)) problems.add("call ${q.call} ≠ ${q.target}")
                    }
                    if (q.call.isEmpty() || q.say.isEmpty()) problems.add("empty call")
                }
                if (stepRerolls > 12) problems.add(String.format(Locale.US, "d=%.2f rerolls %d/120", m.d, stepRerolls))
            }
            LudusDebug.log("BALLISTA SELFCHECK questions=$count rerolled=$rerolled problems=${problems.size} ${problems.toSet().take(6)}")
        }
    }
}

// MARK: - View

@Composable
fun TempleBallistaView(onClose: () -> Unit) {
    val model = remember { BallistaModel() }
    ArcadeShell(
        model,
        GameID.ballista.spec ?: GameSpec("Ballista", "aim", "", GameID.ballista),
        accent = Lu.tangerine,
        onClose = { LibraryVoice.stop(); onClose() },
        backdrop = { BallistaRange() },
    ) {
        BallistaPlay(model)
    }
    DisposableEffect(Unit) { onDispose { LibraryVoice.stop() } }
    LaunchedEffect(Unit) { if (LudusDebug.has("LUDUS_SELFCHECK")) BallistaModel.selfCheck() }
}

/** The practice range: dawn sky, a sun, rolling hills with cypresses, a grassy field (drawn once). */
@Composable
private fun BallistaRange() {
    val measurer = rememberTextMeasurer()
    PtCanvas(Modifier.fillMaxSize()) { sz ->
        val w = sz.width
        val h = sz.height
        drawRect(Brush.verticalGradient(listOf(colorHex(0x3d6fa8), colorHex(0x8fb9d9), colorHex(0xf3d9a4)), 0f, h * 0.5f))
        val sun = Offset(w * 0.78f, h * 0.27f)
        drawCircle(Brush.radialGradient(0f to colorHex(0xfff4c4), 10f / 90f to colorHex(0xfff4c4), 1f to colorHex(0xf8c95a).opacity(0f),
            center = sun, radius = 90f), 90f, sun)
        drawCircle(colorHex(0xfff1b8), 27f, sun)
        drawPath(hills(w, h, 0.3, 0.035, 0.40), colorHex(0x8aa37a))
        drawPath(hills(w, h, 2.1, 0.03, 0.44), colorHex(0x6f9460))
        val xs = listOf(0.08f, 0.15f, 0.62f, 0.88f, 0.94f)
        val hs = listOf(44f, 32f, 38f, 50f, 34f)
        for (i in 0 until 5) {
            val cx = w * xs[i]
            val cy = h * 0.44f - hs[i] / 2 + 6
            drawRoundRect(colorHex(0x2f5a33), Offset(cx - 6, cy - hs[i] / 2), Size(12f, hs[i]), CornerRadius(6f))
        }
        drawRect(Brush.verticalGradient(listOf(colorHex(0x6aa04f), colorHex(0x4f8a3c), colorHex(0x3d6f30)), h * 0.46f, h),
            Offset(0f, h * 0.46f), Size(w, h * 0.54f))
        // A worn path from the ballista out to the line.
        val p = Path().apply {
            moveTo(w * 0.42f, h); lineTo(w * 0.47f, h * 0.6f); lineTo(w * 0.53f, h * 0.6f); lineTo(w * 0.58f, h); close()
        }
        drawPath(p, colorHex(0xb79a63).opacity(0.35f))
        // Grass tufts
        val tuft = luFont(12f, FontWeight.Bold).copy(color = colorHex(0x2f5f2a).opacity(0.6f))
        for (i in 0 until 14) {
            val x = w * ((i * 37) % 100) / 100f
            val y = h * (0.62f + ((i * 53) % 34) / 100f)
            drawTextPt(measurer, "ʌʌ", tuft, Offset(x, y))
        }
    }
}

private fun hills(w: Float, h: Float, phase: Double, amp: Double, base: Double): Path = Path().apply {
    moveTo(0f, h)
    for (i in 0..40) {
        val x = i / 40.0
        val y = base + amp * sin(x * 5.2 + phase) + amp * 0.5 * sin(x * 11 + phase * 2)
        lineTo((w * x).toFloat(), (h * y).toFloat())
    }
    lineTo(w, h)
    close()
}

@Composable
private fun BallistaPlay(model: BallistaModel) {
    val flight = remember { Animatable(0f) }
    val cheer = remember { Animatable(0f) }
    var dragging by remember { mutableStateOf(false) }
    val q = model.q

    LaunchedEffect(model.shotID) {
        if (model.shotID == 0) return@LaunchedEffect
        flight.snapTo(0f)
        flight.animateTo(1f, timingCurve(0.3f, 0.1f, 0.7f, 1f, 0.7))
    }
    LaunchedEffect(model.roundID) { flight.snapTo(0f) }
    LaunchedEffect(model.stage) {
        if (model.stage == BallistaModel.Stage.landed && model.wasHit) {
            launch { cheer.animateTo(1f, swiftSpring(0.3, 0.5)) }
            delay(900)
            cheer.animateTo(0f, swiftSpring())
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().padding(top = 4.dp)) {
        val w = maxWidth.value
        val h = maxHeight.value
        val x0 = 30f
        val x1 = w - 30f
        val lineY = h * 0.6f
        val engine = Offset(w / 2, h - 74f)
        fun xOf(v: Double): Float = x0 + ((v - q.lo) / q.span).toFloat() * (x1 - x0)
        fun vOf(x: Float): Double = q.lo + ((x - x0) / (x1 - x0)).toDouble() * q.span
        val density = LocalDensity.current.density

        // The whole field aims: drag sets the aim, letting go fires.
        Box(
            Modifier
                .fillMaxSize()
                .semantics {
                    contentDescription = "Number line from ${bFmt(q.lo)} to ${bFmt(q.hi)}. " +
                        (model.aim?.let { "Aiming at ${bFmt(it)}" } ?: "Not aimed")
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startY = down.position.y / density
                        fun move(xPx: Float) {
                            val m = model
                            if (m.stage != BallistaModel.Stage.aiming || m.phase != ArcadeModel.Phase.playing || startY <= 190f) return
                            val cq = m.q
                            val xx = xPx / density
                            val nv = m.settle(cq.lo + ((xx - 30f) / (size.width / density - 60f)).toDouble() * cq.span)
                            if ((m.aim?.let { abs(it - nv) > 1e-9 } ?: true) && cq.snap != null) Sfx.play(SfxKind.tick, 0.5f)
                            if (!dragging) { dragging = true; Haptics.light() }
                            m.aim = nv
                        }
                        move(down.position.x)
                        while (true) {
                            val e = awaitPointerEvent()
                            val c = e.changes.firstOrNull { it.id == down.id } ?: break
                            move(c.position.x)   // (the lift carries the last position too)
                            if (!c.pressed) break
                        }
                        if (dragging) {
                            dragging = false
                            model.aim?.let { model.fire(it) }
                        }
                    }
                },
        )

        NumberLine(q, x0, x1, lineY)

        AnimatedContent(targetState = model.roundID, transitionSpec = { fadeIn(easeOut(0.35)) togetherWith fadeOut(easeOut(0.35)) },
            label = "pots") { _ ->
            PotRow(q, x0, x1, lineY,
                broken = if (model.stage == BallistaModel.Stage.landed) model.broken else null,
                burst = if (model.stage == BallistaModel.Stage.landed && model.wasHit) q.target else null)
        }

        FieldDressing(w, h, lineY)

        // Aim guide
        if (model.stage == BallistaModel.Stage.aiming) model.aim?.let { a ->
            val ax = xOf(a)
            PtCanvas(Modifier.fillMaxSize()) {
                val p = Path().apply {
                    moveTo(engine.x, engine.y - 30)
                    quadraticTo((engine.x + ax) / 2, lineY - 150, ax, lineY)
                }
                drawPath(p, Color.White.opacity(0.75f), style = Stroke(3f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2f, 9f))))
                drawCircle(colorHex(Lu.coral), 15f, Offset(ax, lineY), style = Stroke(4f))
                drawRect(colorHex(Lu.coral), Offset(ax - 1, lineY - 23), Size(2f, 46f))
            }
        }

        Reveal(model, q, lineY, ::xOf)

        // Stone in flight / resting
        val shot = model.shot
        if (shot != null && model.stage != BallistaModel.Stage.aiming) {
            val to = Offset(xOf(shot), lineY - 4)
            val from = Offset(engine.x, engine.y - 30)
            Canvas(Modifier.layerPosition {
                val t = flight.value
                Offset(from.x + (to.x - from.x) * t, from.y + (to.y - from.y) * t - 190f * 4 * t * (1 - t))
            }.size(22.dp).graphicsLayer {
                val s = 1 - 0.35f * flight.value
                scaleX = s; scaleY = s
                alpha = if (model.stage == BallistaModel.Stage.landed && model.wasHit) 0f else 1f
            }) { drawStone(size.minDimension / 2, 14.dp.toPx()) }
            if (model.stage == BallistaModel.Stage.landed) Dust(model.wasHit, Modifier.position(to))
        }

        BallistaEngine(engineAngle(model, engine, lineY, ::xOf), model.stage == BallistaModel.Stage.aiming, Modifier.position(engine))

        Legionary({ cheer.value }, model.stage == BallistaModel.Stage.landed && !model.wasHit, Modifier.position(w - 58, h - 70))

        // The call sign sits just under the HUD row (not under the pills).
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            HUDSpace(58f)
            Box(Modifier.width((w - 28).dp)) { CallSign(model) }
        }
    }
}

private fun engineAngle(model: BallistaModel, engine: Offset, lineY: Float, xOf: (Double) -> Float): Double {
    val a = model.aim ?: return 0.0
    val dx = xOf(a) - engine.x
    val dy = engine.y - lineY
    return atan2(dx.toDouble(), dy.toDouble()) * 180 / PI
}

/** The stone (a grey radial ball), radius in px; [gr] the gradient's end radius. */
private fun DrawScope.drawStone(r: Float, gr: Float, c: Offset = center) {
    drawCircle(Brush.radialGradient(listOf(colorHex(0xd9d4c7), colorHex(0x7d766a)),
        center = Offset(c.x - r + 2 * r * 0.35f, c.y - r + 2 * r * 0.3f), radius = gr), r, c)
}

// MARK: Call sign

@Composable
private fun CallSign(model: BallistaModel) {
    AnimatedContent(
        targetState = model.roundID,
        transitionSpec = {
            LudusMotion.enter(fadeIn(swiftSpring(0.35, 0.7)) + scaleIn(swiftSpring(0.35, 0.7), 0.9f)) togetherWith
                LudusMotion.exit(fadeOut(swiftSpring(0.35, 0.7)) + scaleOut(swiftSpring(0.35, 0.7), 0.9f)) using androidx.compose.animation.SizeTransform(clip = false)
        },
        label = "call",
    ) { _ ->
        val q = model.q
        Row(
            Modifier.woodSign().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                Modifier.weight(1f).semantics { contentDescription = "${if (q.sub == null) "Hit" else "Aim for"} ${q.say}" },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                LuText(if (q.sub == null) "HIT" else "AIM FOR", luFont(13f, Heavy).tracking(2f), colorHex(0x5b3a1c))
                val f = q.frac
                if (f != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (f.whole > 0) LuText("${f.whole}", luSerif(46f, FontWeight.Black), colorHex(0x2b1708))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            LuText("${f.n}", luSerif(28f, FontWeight.Black), colorHex(0x2b1708))
                            Box(Modifier.width((if (f.n > 9 || f.d > 9) 36 else 26).dp).height(3.5.dp)
                                .drawBehind { drawRoundRect(colorHex(0x2b1708), cornerRadius = CornerRadius(size.height / 2)) })
                            LuText("${f.d}", luSerif(28f, FontWeight.Black), colorHex(0x2b1708))
                        }
                    }
                } else {
                    LuText(q.call, luSerif(if (q.call.length > 7) 34f else 46f, FontWeight.Black), colorHex(0x2b1708),
                        maxLines = 1, minimumScaleFactor = 0.7f)
                }
                q.sub?.let { LuText(it, luFont(16f, Heavy), colorHex(0x5b3a1c), maxLines = 1, minimumScaleFactor = 0.7f) }
                if (q.dots > 0) CountDots(q.dots)
            }
            LibrarySpeakerButton(size = 46f) { model.sayCall() }
        }
    }
}

/** A wooden plank sign, hung by two ropes (hard drop shadow). Put it before the padding. */
private fun Modifier.woodSign(): Modifier = drawBehind {
    val k = density
    val r = CornerRadius(12 * k)
    drawRoundRect(Color.Black.opacity(0.3f), Offset(0f, 4 * k), size, r)
    drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xe2b77a), colorHex(0xc48f52))), cornerRadius = r)
    // Three grain lines, centred, 14 apart.
    val midY = size.height / 2
    for (i in -1..1) drawRect(colorHex(0x9a6a36).opacity(0.25f), Offset(10 * k, midY + i * 15.5f * k - 0.75f * k), Size(size.width - 20 * k, 1.5f * k))
    drawRoundRect(colorHex(0x6e4520), Offset(1.5f * k, 1.5f * k), Size(size.width - 3 * k, size.height - 3 * k), CornerRadius(10.5f * k), style = Stroke(3 * k))
    drawCircle(colorHex(0x5a3a1c), 3.5f * k, Offset(13.5f * k, 11.5f * k))
    drawCircle(colorHex(0x5a3a1c), 3.5f * k, Offset(size.width - 13.5f * k, 11.5f * k))
}

/** Up to 10 counting dots in rows of five. */
@Composable
private fun CountDots(n: Int) {
    Column(Modifier.padding(top = 2.dp), verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        for (row in 0 until (n + 4) / 5) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(min(5, n - row * 5)) {
                    Box(Modifier.size(13.dp).drawBehind {
                        drawCircle(colorHex(Lu.coral))
                        drawCircle(colorHex(0x6e2a1c), radius = size.minDimension / 2 - 0.75.dp.toPx(), style = Stroke(1.5.dp.toPx()))
                    })
                }
            }
        }
    }
}

// MARK: Number line

/** The long wooden number line with stakes and stone milestones carrying the labels. */
@Composable
private fun NumberLine(q: BQ, x0: Float, x1: Float, y: Float) {
    val measurer = rememberTextMeasurer()
    PtCanvas(Modifier.fillMaxSize()) {
        fun x(v: Double) = x0 + ((v - q.lo) / q.span).toFloat() * (x1 - x0)
        // Shadow + beam
        drawRoundRect(Color.Black.opacity(0.2f), Offset(x0 - 12, y + 3), Size(x1 - x0 + 24, 14f), CornerRadius(7f))
        drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xc99359), colorHex(0x8a5a2b)), y - 7, y + 7),
            Offset(x0 - 12, y - 7), Size(x1 - x0 + 24, 14f), CornerRadius(7f))
        drawRoundRect(colorHex(0x5a3818), Offset(x0 - 12, y - 7), Size(x1 - x0 + 24, 14f), CornerRadius(7f), style = Stroke(2f))
        // Ticks (stakes)
        val n = (q.span / q.minor).rounded().toInt()
        val showHalf = n <= 10 && q.minor >= 1 && q.span > 20
        for (i in 0..n) {
            val v = q.lo + i * q.minor
            val isLabel = q.labels.any { abs(it - v) < q.minor * 0.01 }
            val tx = x(v)
            val tall = if (isLabel) 22f else 14f
            drawRoundRect(colorHex(0x4a2c12), Offset(tx - 2, y - tall), Size(4f, tall), CornerRadius(1.5f))
            if (showHalf && i < n) {
                val hx = x(v + q.minor / 2)
                drawRect(colorHex(0x4a2c12).opacity(0.5f), Offset(hx - 1, y - 8), Size(2f, 8f))
            }
        }
        // Milestones with labels
        val style = luFont(if (q.labels.size > 9) 13f else 16f, Heavy).copy(color = colorHex(0x2d2a26))
        for (v in q.labels) {
            val tx = x(v)
            val tw = max(24f, measureTextPt(measurer, bFmt(v), style).width + 10)
            drawRoundRect(colorHex(0xe9e3d3), Offset(tx - tw / 2, y + 10), Size(tw, 24f), CornerRadius(8f))
            drawRoundRect(colorHex(0x8d8576), Offset(tx - tw / 2, y + 10), Size(tw, 24f), CornerRadius(8f), style = Stroke(1.5f))
            drawTextPt(measurer, bFmt(v), style, Offset(tx, y + 22))
        }
    }
}

// MARK: Pots

/** The clay pots on the line's stakes. The stone smashes the one it comes down on (`broken`); a hit
 *  bursts the gold pot at the number (`burst`, drawn by the reveal), and the stake pot there goes. */
@Composable
private fun PotRow(q: BQ, x0: Float, x1: Float, y: Float, broken: Double?, burst: Double?) {
    val ticks = remember(q) { BallistaModel.potTicks(q) }
    val gap = (x1 - x0) / max(1, ticks.size - 1)
    val size = max(14f, min(30f, gap * 0.78f))
    fun gone(v: Double): Boolean =
        (broken != null && abs(broken - v) < q.span * 1e-6) || (burst != null && abs(burst - v) < q.span * 1e-6)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // SwiftUI scales each `.position`ed pot about the BOTTOM-CENTRE of the whole row's frame
        // (`.scaleEffect(…, anchor: .bottom)` after `.position`): the pots spring up out of the field.
        val bx = maxWidth.value / 2
        val by = maxHeight.value
        ticks.forEachIndexed { i, v ->
            val x = x0 + ((v - q.lo) / q.span).toFloat() * (x1 - x0)
            val cy = y - 22 - size * 0.5f
            val shown = remember { Animatable(0f) }
            LaunchedEffect(Unit) {
                delay((i * 15).toLong())
                shown.animateTo(1f, swiftSpring(0.35, 0.6))
            }
            Canvas(Modifier.layerPosition {
                val s = 0.2f + 0.8f * shown.value
                Offset(bx + s * (x - bx), by + s * (cy - by))
            }.size(size.dp, (size * 1.1f).dp).graphicsLayer {
                val s = 0.2f + 0.8f * shown.value
                scaleX = s; scaleY = s
                alpha = if (gone(v)) 0f else 1f
            }) { drawClayPot(size * density, i % 3) }
            if (gone(v) && broken != null && abs(broken - v) < q.span * 1e-6) {
                Shards(Modifier.position(x, y - 22 - size * 0.5f))
            }
        }
    }
}

/** A plain clay pot (amphora-ish): a round belly, a neck, a rim, a highlight. Drawn in a
 *  size × 1.1·size box (px), as the SwiftUI ZStack. */
private fun DrawScope.drawClayPot(s: Float, tint: Int) {
    val body = listOf(0xc8683a, 0xb85a32, 0xd27a48)
    val cx = size.width / 2
    val cy = size.height / 2
    fun rect(w: Float, h: Float, dy: Float, dx: Float = 0f) = Offset(cx + dx - w / 2, cy + dy - h / 2) to Size(w, h)
    rect(s * 0.5f, s * 0.16f, -s * 0.46f).let { (o, z) -> drawRoundRect(colorHex(0x8a3f1f), o, z, CornerRadius(s * 0.08f)) }
    rect(s * 0.36f, s * 0.3f, -s * 0.32f).let { (o, z) -> drawRoundRect(colorHex(body[tint % 3]), o, z, CornerRadius(s * 0.06f)) }
    rect(s, s * 0.82f, s * 0.06f).let { (o, z) ->
        drawOval(Brush.horizontalGradient(listOf(colorHex(body[tint % 3]), colorHex(0x8a3f1f)), o.x, o.x + z.width), o, z)
    }
    rect(s * 0.7f, max(1.5f * density, s * 0.08f), s * 0.02f).let { (o, z) ->
        drawRoundRect(colorHex(0xf3d3a0).opacity(0.55f), o, z, CornerRadius(z.height / 2))
    }
    rect(s * 0.18f, s * 0.3f, -s * 0.02f, -s * 0.24f).let { (o, z) -> drawOval(Color.White.opacity(0.35f), o, z) }
}

/** The field between the line and the engine: furrows, wildflowers, stones, a basket, a target. */
@Composable
private fun FieldDressing(w: Float, h: Float, lineY: Float) {
    val measurer = rememberTextMeasurer()
    PtCanvas(Modifier.fillMaxSize()) {
        val top = lineY + 52
        val bottom = h - 150
        for (i in 0 until 4) {
            val yy = top + (bottom - top) * i / 3f
            val fw = w * (0.55f + i * 0.12f)
            drawRoundRect(colorHex(0x3f7530).opacity(0.35f), Offset(w / 2 - fw / 2, yy - 1.5f), Size(fw, 3f), CornerRadius(1.5f))
        }
        val fx = listOf(0.06f, 0.2f, 0.31f, 0.7f, 0.82f, 0.93f, 0.12f, 0.88f, 0.26f, 0.74f, 0.4f, 0.62f)
        val fy = listOf(0.1f, 0.5f, 0.2f, 0.15f, 0.55f, 0.3f, 0.85f, 0.9f, 0.95f, 0.75f, 0.05f, 0.08f)
        for (i in 0 until 12) {
            val x = w * fx[i]
            val yy = top + (bottom - top + 40) * fy[i]
            drawTextPt(measurer, listOf("🌼", "🌸", "🌾")[i % 3], sysFont(if (i % 3 == 2) 22f else 15f), Offset(x, yy))
        }
        // A pile of practice stones by the engine.
        val pile = Offset(w * 0.14f, h - 62)
        val pts = listOf(0 to 0, 18 to 0, 36 to 0, 9 to -14, 27 to -14, 18 to -28)
        for ((dx, dy) in pts) {
            // The ZStack centres the pile's bounding box on `pile`.
            val c = Offset(pile.x + dx, pile.y + dy)   // offsets from the first stone (the ZStack is one stone big)
            drawCircle(Brush.radialGradient(listOf(colorHex(0xd9d4c7), colorHex(0x7d766a)),
                center = Offset(c.x - 9.5f + 19 * 0.35f, c.y - 9.5f + 19 * 0.3f), radius = 11f), 9.5f, c)
        }
        // A basket of spare pots.
        val bk = Offset(w * 0.2f, bottom - 10)
        fun pot(sz: Float, tint: Int, dx: Float, dy: Float) {
            translate(bk.x + dx - sz / 2, bk.y + dy - sz * 0.55f) {
                val dc = drawContext
                val old = dc.size
                dc.size = Size(sz, sz * 1.1f)
                drawClayPot(sz, tint)
                dc.size = old
            }
        }
        // (SwiftUI offsets never move a ZStack: every piece is centred on the basket, then offset.)
        pot(24f, 1, -14f, -16f)
        pot(24f, 2, 12f, -18f)
        pot(22f, 0, -1f, -26f)
        drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xc99a5a), colorHex(0x8a5a2b)), bk.y - 15, bk.y + 15),
            Offset(bk.x - 32, bk.y - 15), Size(64f, 30f), CornerRadius(8f))
        for (i in 0 until 3) drawRect(colorHex(0x6b4220).opacity(0.5f), Offset(bk.x - 30, bk.y + (i - 1) * 8 - 1), Size(60f, 2f))
        // A straw target on a post.
        val tg = Offset(w * 0.84f, bottom - 30)

        val face = tg   // the ZStack is the 46-pt face; the post hangs below it
        drawRect(colorHex(0x6b4220), Offset(face.x - 3, face.y + 22 - 25), Size(6f, 50f))
        drawCircle(colorHex(0xe9d29a), 23f, face)
        drawCircle(colorHex(0xb8322a), 16f, face, style = Stroke(5f))
        drawCircle(colorHex(0xb8322a), 5.5f, face)
    }
}

// MARK: Reveal — the pot at the true spot

@Composable
private fun Reveal(model: BallistaModel, q: BQ, lineY: Float, xOf: (Double) -> Float) {
    val landed = model.stage == BallistaModel.Stage.landed
    val tx = xOf(q.target)
    val density = LocalDensity.current.density
    Box(Modifier.fillMaxSize()) {
        if (landed && model.wasHit) {
            GoldBurst(Modifier.position(tx, lineY - 34))
            val label = "✓ " + if (model.bullseye) "BULLSEYE!" else if (model.roundID % 2 == 0) "SMASH!" else "CRACK!"
            val pop = remember { Animatable(0f) }
            LaunchedEffect(Unit) { pop.animateTo(1f, swiftSpring(0.4, 0.6)) }
            LuText(label, luFont(30f).shadow(Color.Black.opacity(0.5f), 0f, 2f, 2f, density), colorHex(Lu.gold), maxLines = 1,
                modifier = Modifier.position(min(max(tx, 90f), xOf(q.hi) - 60), lineY - 92).graphicsLayer {
                    val s = 0.3f + 0.7f * pop.value
                    scaleX = s; scaleY = s; alpha = pop.value.coerceIn(0f, 1f)
                })
        }
        AnimatedVisibility(landed && !model.wasHit, enter = slideInVertically(swiftSpring(0.4, 0.6)) { it } + fadeIn(swiftSpring(0.4, 0.6)),
            exit = fadeOut(easeOut(0.2))) {
            Box(Modifier.fillMaxSize()) {
                model.shot?.let { s ->
                    val sx = xOf(s)
                    Canvas(Modifier.fillMaxSize()) {
                        val k = density
                        val p = Path().apply {
                            moveTo(sx * k, (lineY + 34) * k); lineTo(sx * k, (lineY + 42) * k)
                            lineTo(tx * k, (lineY + 42) * k); lineTo(tx * k, (lineY + 34) * k)
                        }
                        drawPath(p, colorHex(Lu.coral), style = Stroke(3 * k, cap = StrokeCap.Round))
                    }
                }
                PotOnPost(
                    if (q.sub == null) q.call else bFmt(q.target),
                    Modifier.position(tx, lineY - 44).graphicsLayer { scaleX = 0.9f; scaleY = 0.9f }
                        // Where it really was: beside the pot, clear of its number tag.
                        .answerMark(AnswerVerdict.right, 26.dp, if (tx < 80) Alignment.CenterEnd else Alignment.CenterStart, 30.dp),
                )
            }
        }
    }
}

/** The pot that was hiding there, on its post, with a flag showing its number. */
@Composable
private fun PotOnPost(label: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy((-4).dp)) {
        LuText(label, luFont(20f, Heavy), colorHex(Lu.inkDark), maxLines = 1,
            modifier = Modifier.padding(bottom = 6.dp).drawBehind {
                drawRoundRect(colorHex(Lu.gold), cornerRadius = CornerRadius(8.dp.toPx()))
                drawRoundRect(colorHex(0x7a5a12), Offset(1.dp.toPx(), 1.dp.toPx()), Size(size.width - 2.dp.toPx(), size.height - 2.dp.toPx()),
                    CornerRadius(7.dp.toPx()), style = Stroke(2.dp.toPx()))
            }.padding(horizontal = 9.dp, vertical = 3.dp))
        PtCanvas(Modifier.size(30.dp)) {
            drawOval(Brush.horizontalGradient(listOf(colorHex(0xd77a48), colorHex(0x9c4a26)), 0f, 30f), Offset.Zero, Size(30f, 30f))
            drawRoundRect(colorHex(0xb85f35), Offset(15f - 7, 15f - 17 - 5), Size(14f, 10f), CornerRadius(3f))
            drawRoundRect(colorHex(0xf3d3a0).opacity(0.6f), Offset(15f - 12, 15f - 2 - 1.5f), Size(24f, 3f), CornerRadius(1.5f))
        }
        Box(Modifier.width(5.dp).height(22.dp).drawBehind { drawRect(colorHex(0x5a3818)) })
    }
}

/** A gold pot bursting: gold shards, coins and a flash. */
@Composable
private fun GoldBurst(modifier: Modifier) {
    val go = remember { Animatable(0f) }
    val still = remember { LudusMotion.reduced }
    LaunchedEffect(Unit) { go.animateTo(1f, easeOut(0.9)) }
    val measurer = rememberTextMeasurer()
    PtCanvas(modifier.size(1.dp)) {
        val g = go.value
        val fs = 0.3f + 1.1f * g
        drawCircle(Brush.radialGradient(0f to colorHex(0xfff3b0), 2f / 60f to colorHex(0xfff3b0), 1f to colorHex(Lu.gold).opacity(0f),
            center = Offset.Zero, radius = 60f * fs), 60f * fs, Offset.Zero, alpha = 1 - g)
        if (!still) {
            for (i in 0 until 10) {
                val a = i / 10.0 * 2 * PI - PI / 2
                val c = Offset(cos(a).toFloat() * 80 * g, sin(a).toFloat() * 56 * g + 26 * g)
                rotate(i * 80f * g, c) { drawShard(c, colorHex(if (i % 2 == 0) Lu.gold else 0xc0643a).opacity(1 - g)) }
            }
            for (i in 0 until 5) {
                drawTextPt(measurer, "🪙", sysFont(20f), Offset((i - 2) * 26f * g, (-70 - (i % 2) * 18f) * g), alpha = 1 - g)
            }
        }
    }
}

/** A puff of dust (miss) or a ring of gold sparks (hit). */
@Composable
private fun Dust(hit: Boolean, modifier: Modifier) {
    if (LudusMotion.reduced) return   // Reduce Motion: nothing flies (the pot simply goes)
    val go = remember { Animatable(0f) }
    LaunchedEffect(Unit) { go.animateTo(1f, easeOut(0.6)) }
    PtCanvas(modifier.size(1.dp)) {
        val g = go.value
        for (i in 0 until 8) {
            val a = i / 8.0 * 2 * PI
            drawCircle(if (hit) colorHex(Lu.gold) else colorHex(0xcdb48a), if (hit) 4f else 7f,
                Offset(cos(a).toFloat() * 34 * g, sin(a).toFloat() * 16 * g - 8 * g), alpha = 0.9f * (1 - g))
        }
    }
}

/** A clay pot bursting into shards. */
@Composable
private fun Shards(modifier: Modifier) {
    if (LudusMotion.reduced) return   // Reduce Motion: no flying shards (the pot simply goes)
    val go = remember { Animatable(0f) }
    LaunchedEffect(Unit) { go.animateTo(1f, easeOut(0.8)) }
    PtCanvas(modifier.size(1.dp)) {
        val g = go.value
        for (i in 0 until 9) {
            val a = i / 9.0 * 2 * PI - PI / 2
            val c = Offset(cos(a).toFloat() * 70 * g, sin(a).toFloat() * 50 * g + 30 * g)
            rotate(i * 90f * g, c) { drawShard(c, colorHex(if (i % 2 == 0) 0xc0643a else 0xa44f2c).opacity(1 - g)) }
        }
    }
}

/** A 16 × 13 shard centred at `c` (points). */
private fun DrawScope.drawShard(c: Offset, color: Color) {
    val r = Rect(c.x - 8, c.y - 6.5f, c.x + 8, c.y + 6.5f)
    val p = Path().apply {
        moveTo(r.left, r.bottom); lineTo(r.left + 8f * 0.8f, r.top)
        lineTo(r.right, r.center.y); close()
    }
    drawPath(p, color)
}

// MARK: The engine and its crew

/** The siege engine: a wheeled base and a bow-armed slider that swings toward the aim. */
@Composable
private fun BallistaEngine(angle: Double, loaded: Boolean, modifier: Modifier) {
    val a by animateFloatAsState((angle * 0.85).toFloat(), swiftSpring(0.15, 0.86), label = "engine")
    PtCanvas(modifier.size(130.dp, 120.dp)) {
        val cx = 65f
        val cy = 60f
        // Base
        val base = Path().apply {
            val l = cx - 55; val t = cy + 26 - 17; val r = cx + 55; val b = cy + 26 + 17
            moveTo(l + 110 * 0.15f, t); lineTo(r - 110 * 0.15f, t); lineTo(r, b); lineTo(l, b); close()
        }
        drawPath(base, Brush.verticalGradient(listOf(colorHex(0x9a6634), colorHex(0x6b4220)), cy + 9, cy + 43))
        for (side in listOf(-1f, 1f)) drawWheel(Offset(cx + side * 47, cy + 44))
        // Swivel part, turned about (0.5, 0.75) of the frame.
        rotate(a, Offset(cx, 60f - 41f + 0.75f * 82f)) {   // (0.5, 0.75) of the 100 × 82 swivel
            drawRoundRect(colorHex(0x8a5a2b), Offset(cx - 9, cy - 18 - 41), Size(18f, 82f), CornerRadius(5f))
            val bowL = cx - 50
            val bowT = cy - 40 - 15
            val bow = Path().apply { moveTo(bowL, bowT); quadraticTo(bowL + 50, bowT + 30 + 10, bowL + 100, bowT) }
            drawPath(bow, colorHex(0x5a3818), style = Stroke(8f, cap = StrokeCap.Round))
            val string = Path().apply { moveTo(bowL, bowT); lineTo(bowL + 50, bowT + if (loaded) 26 else 2); lineTo(bowL + 100, bowT) }
            drawPath(string, colorHex(0xf1e6cc), style = Stroke(2f))
            if (loaded) drawStone(10f, 12f, Offset(cx, cy - 18))
        }
    }
}

private fun DrawScope.drawWheel(c: Offset) {
    drawCircle(colorHex(0x4a2c12), 15f, c)
    drawCircle(colorHex(0xb07d48), 11f, c, style = Stroke(3f))
    drawRect(colorHex(0xb07d48), Offset(c.x - 1.5f, c.y - 11), Size(3f, 22f))
    drawRect(colorHex(0xb07d48), Offset(c.x - 11, c.y - 1.5f), Size(22f, 3f))
}

/** A little legionary who works the ballista — cheers on a hit, droops on a miss. */
@Composable
private fun Legionary(cheer: () -> Float, sad: Boolean, modifier: Modifier) {
    PtCanvas(modifier.size(70.dp, 110.dp)) {
        val ch = cheer()
        val cx = 35f
        val cy = 55f - 8 * ch
        val skin = colorHex(0xf0c49a)
        // Arms (rotated about their top).
        for (side in listOf(-1f, 1f)) {
            val top = Offset(cx + side * 15, cy + 2 - 17)
            rotate(-side * (20f + 130f * ch), top) {
                drawRoundRect(skin, Offset(top.x - 5, top.y), Size(10f, 34f), CornerRadius(5f))
            }
        }
        // Tunic + belt
        val tunic = Path().apply {
            val l = cx - 18; val t = cy + 18 - 21; val r = cx + 18; val b = cy + 18 + 21
            moveTo(l + 36 * 0.15f, t); lineTo(r - 36 * 0.15f, t); lineTo(r, b); lineTo(l, b); close()
        }
        drawPath(tunic, colorHex(0xb8322a))
        drawRect(colorHex(0x6b4220), Offset(cx - 15, cy + 14 - 2.5f), Size(30f, 5f))
        // Head + helmet + crest
        drawCircle(skin, 15f, Offset(cx, cy - 14))
        val helmet = Path().apply {
            addArc(Rect(cx - 17, cy - 24 + 9 - 17, cx + 17, cy - 24 + 9 + 17), 180f, 180f); close()
        }
        drawPath(helmet, Brush.verticalGradient(listOf(colorHex(0xd9d9d9), colorHex(0x8c8c8c)), cy - 33, cy - 15))
        drawRoundRect(colorHex(0xd33b2c), Offset(cx - 13, cy - 35 - 4.5f), Size(26f, 9f), CornerRadius(4.5f))
        // Face
        drawCircle(Color.Black, 2f, Offset(cx - 6, cy - 12))
        drawCircle(Color.Black, 2f, Offset(cx + 6, cy - 12))
        val up = !sad
        val m = Rect(cx - 6, cy - 4 - 2.5f, cx + 6, cy - 4 + 2.5f)
        val smile = Path().apply {
            moveTo(m.left, if (up) m.top else m.bottom)
            quadraticTo(m.center.x, if (up) m.bottom + 3 else m.top - 3, m.right, if (up) m.top else m.bottom)
        }
        drawPath(smile, colorHex(0x5a2a12), style = Stroke(2f, cap = StrokeCap.Round))
        // Legs
        for (side in listOf(-1f, 1f)) {
            drawRoundRect(skin, Offset(cx + side * 8 - 4, cy + 44 - 8), Size(8f, 16f), CornerRadius(4f))
        }
    }
}

