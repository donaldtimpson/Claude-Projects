package com.timpsonlyceum.ludus.games.temple

import com.timpsonlyceum.ludus.core.botPick
import com.timpsonlyceum.ludus.core.dicePick
import com.timpsonlyceum.ludus.core.LudusDice
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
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
import com.timpsonlyceum.ludus.core.Symbol
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.easeInOut
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.pressDip
import com.timpsonlyceum.ludus.core.rememberGameTime
import com.timpsonlyceum.ludus.core.rounded
import com.timpsonlyceum.ludus.core.shadow
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.HUDSpace
import com.timpsonlyceum.ludus.kit.LibrarySpeakerButton
import androidx.compose.ui.platform.testTag
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

// MARK: - Leo's Fountain  (Number Crunchers · fill)  — TempleFountainView.swift
//
// In a sunny courtyard a bronze lion-head spout (Leo) fills glass jugs. The order card says how
// full: ½, ¾, 2⁄3, 0.7, 40 % … DRAG up anywhere and Leo pours — the water follows your finger;
// drag down and it drains out of the jug's little tap. Nudge it until you think it's right, then
// tap SERVE. Close enough to the order: Leo grins and the jug sparkles. Off: a gold ribbon drops
// onto the jug at the right level and the water slides to it ("this is ¾"), so every miss shows
// the answer. There is no clock: the skill is knowing where ¾ (or 0.35, or 5⁄8) lives on the jug.
//
// Strand: fractions as "how full" → thirds/fifths → decimals → percentages → equivalents →
// comparing two jugs → fraction / decimal arithmetic. Tuned off `d`:
//   • content kind via `tier` (halves & quarters with a ribbon at the target → marks only →
//     thirds/fifths/sixths → tenths as decimals → percentages → equivalent names → two jugs:
//     match Leo's little jug in other parts / fill to the bigger of two → sums & differences);
//   • each kind arrives WITH marks on the jug; they fade out ~2 levels after that kind came in (and
//     later lie in a DIFFERENT denominator, so it's estimation) — so a new kind never also loses
//     its marks at once;
//   • an older kind drawn as review at the top uses harder numbers of that kind (5⁄8 not 2⁄4,
//     0.35 not 0.5, 65 % not 50 %), so review never drops back to starting numbers;
//   • the "close enough" band narrows (±7 % of the jug → ±4 %).

// MARK: Content

/** A piece of the order card: a fraction, a word/number, or "?⁄d" (`blank(d)`). */
private sealed class FPart {
    data class Frac(val n: Int, val d: Int) : FPart() { override fun toString() = "frac($n, $d)" }
    data class Txt(val s: String) : FPart() { override fun toString() = "txt(\"$s\")" }
    data class Blank(val d: Int) : FPart() { override fun toString() = "blank($d)" }
}

private data class FOrder(
    val target: Double,
    val parts: List<FPart>,
    val say: String,
    val header: String = "FILL IT TO",
    val ribbon: Boolean = false,          // the target level is drawn on the jug (the very start)
    val marks: Int = 0,                   // parts the jug's side is marked in (0 = no marks)
    val picture: Boolean = false,         // a little jug icon on the card shows the level
    val result: FPart? = null,            // the worked answer ("= 2⁄3"), shown on the ribbon after a miss
    val ref: FRef? = null,                // Leo's own little jug, to match
)

/** Leo's little jug: filled to `level`, marked in `marks` parts, its label under it. */
private data class FRef(val level: Double, val marks: Int, val label: FPart)

private fun fGcd(a: Int, b: Int): Int = if (b == 0) a else fGcd(b, a % b)
private fun fLcm(a: Int, b: Int): Int = a / fGcd(a, b) * b

/** n⁄d in lowest terms, as a card part. */
private fun fReduced(n: Int, d: Int): FPart {
    val g = fGcd(n, d)
    return FPart.Frac(n / g, d / g)
}

private fun fSay(n: Int, d: Int): String {
    val names = mapOf(2 to "half", 3 to "third", 4 to "quarter", 5 to "fifth", 6 to "sixth", 7 to "seventh", 8 to "eighth", 9 to "ninth", 10 to "tenth",
        12 to "twelfth", 15 to "fifteenth", 16 to "sixteenth", 20 to "twentieth", 25 to "twenty-fifth")
    val nums = listOf("zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven",
        "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen", "twenty")
    val base = names[d] ?: "${d}th"
    if (n == 1) return "one $base"
    return (if (n < nums.size) nums[n] else "$n") + " " + (if (base == "half") "halves" else base + "s")
}

private fun fDec(x: Double): String {
    var s = String.format(Locale.US, "%.2f", x)
    while (s.endsWith("0")) s = s.dropLast(1)
    if (s.endsWith(".")) s = s.dropLast(1)
    return s
}

/** A decimal the way it's read aloud: 0.75 → "zero point seven five" (not "point seventy-five"). */
private fun fSayDec(x: Double): String {
    val digits = listOf("zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine")
    val parts = fDec(x).split(".").filter { it.isNotEmpty() }
    val whole = parts.firstOrNull()?.toIntOrNull()?.let { if (it < 10) digits[it] else "$it" } ?: "zero"
    if (parts.size <= 1) return whole
    return whole + " point " + parts[1].mapNotNull { it.digitToIntOrNull() }.joinToString(" ") { digits[it] }
}

/** The value a single card part names (a fraction, "0.35", "40%"). */
private fun fValue(p: FPart): Double? = when (p) {
    is FPart.Frac -> p.n.toDouble() / p.d
    is FPart.Txt -> if (p.s.endsWith("%")) p.s.dropLast(1).toDoubleOrNull()?.let { it / 100 } else p.s.toDoubleOrNull()
    is FPart.Blank -> null
}

private fun fSayPart(p: FPart): String = when (p) {
    is FPart.Frac -> fSay(p.n, p.d)
    is FPart.Txt -> if (p.s.endsWith("%")) "${p.s.dropLast(1)} percent" else fSayDec(p.s.toDoubleOrNull() ?: 0.0)
    is FPart.Blank -> "how many " + (fSay(2, p.d).split(" ").lastOrNull() ?: "parts")
}

private fun <T> pick(vararg xs: T): T = xs[LudusDice.below(xs.size)]   // the orders: through LudusDice (LUDUS_SEED)

// MARK: Model

private class FountainModel : ArcadeModel(GameID.fountain.rawValue) {
    enum class Stage { ready, judging, done }

    var order by mutableStateOf(FOrder(0.5, listOf(FPart.Frac(1, 2)), "one half", ribbon = true, marks = 2, picture = true))
    var stage by mutableStateOf(Stage.ready)
    var water by mutableDoubleStateOf(0.0)           // the level (0…1)
    /** The water slides to the answer (a miss): the view animates `water` instead of following it. */
    var sliding by mutableStateOf(false)
    var good by mutableStateOf(false)
    var perfect by mutableStateOf(false)
    var showAnswer by mutableStateOf(false)
    var verdict by mutableStateOf("")
    var roundID by mutableIntStateOf(0)
    /** When the level last rose / fell (drives Leo's stream and the tap's drips). Main.now() seconds. */
    var lastRise = -1e9
    var lastFall = -1e9
    private var lastPourSound = -1e9

    /** The "close enough" band, as a share of the jug. */
    val tol: Double get() = ramp(0.07, 0.04, to = 9.0)

    private var gen = 0

    /** About 75 s a level for a child: ~6 s a jug at I → 9.5 s by VI: 10, then 8 from IV (60–75 s). */
    override fun perLevel(level: Int): Int = if (level <= 3) 10 else 8

    override fun onBegin() = next()

    private fun later(t: Double, f: (FountainModel) -> Unit) {
        val g = gen
        Main.after(t) { if (gen == g && phase == Phase.playing) f(this) }
    }

    private fun next() {
        gen += 1
        var o = makeOrder()
        var n = 0
        while (abs(o.target - order.target) < 0.001 && n < 6) { o = makeOrder(); n += 1 }
        order = o
        sliding = false
        water = 0.0; good = false; perfect = false; showAnswer = false; verdict = ""
        stage = Stage.ready
        roundID += 1
        if (d < 4) sayOrder()
    }

    fun sayOrder() {
        val line = if (order.header == "FILL IT TO") "Fill it to " + order.say else order.say
        LibraryVoice.say(line, rate = 0.45f)
    }

    /** The finger moved the level (drag up = Leo pours, drag down = the tap drains). */
    fun setLevel(v: Double) {
        if (phase != Phase.playing || stage != Stage.ready) return
        val nv = min(1.0, max(0.0, v))
        if (nv > water + 0.0005) {
            lastRise = Main.now()
            if (lastRise - lastPourSound > 0.45) { lastPourSound = lastRise; Sfx.play(SfxKind.whoosh, 0.22f) }
        } else if (nv < water - 0.0005) lastFall = Main.now()
        water = nv
    }

    val canServe: Boolean get() = stage == Stage.ready && water > 0.004 && phase == Phase.playing

    fun serve() {
        if (!canServe) return
        stage = Stage.judging
        Haptics.tap(0.6)
        later(0.3) { it.judge() }
    }

    private fun judge() {
        val err = abs(water - order.target)
        if (err <= tol + 1e-9) {
            good = true
            perfect = err <= tol * 0.35
            verdict = if (perfect) "PERFECT!" else "LOVELY!"
            stage = Stage.done
            Sfx.play(SfxKind.sparkle)
            hit(if (perfect) 2 else 1)
            later(1.3) { it.next() }
        } else {
            good = false
            verdict = if (water > order.target) "Too full!" else "Not enough!"
            stage = Stage.done
            miss(reason = "Out of hearts!", delay = 2.6)
            later(0.4) { m ->
                m.showAnswer = true
                m.sliding = true
                m.water = m.order.target
                LibraryVoice.say(m.answerLine, rate = 0.48f)
            }
            later(2.8) { m -> if (!m.dying) m.next() }
        }
    }

    /** What a miss says aloud: the ANSWER, never the question read back — the card's own amount
     *  for a single amount ("This is six eighths"), else the worked result ("This is four tenths",
     *  the bigger one's name), else the level as a decimal. */
    val answerLine: String
        get() {
            val o = order
            if (o.parts.size == 1) return "This is " + fSayPart(o.parts[0])
            o.result?.let { r -> return (if (o.header == "FILL TO THE BIGGER") "The bigger is " else "This is ") + fSayPart(r) }
            return "This is " + fSayDec(o.target)
        }

    override fun botAct(correct: Boolean) {
        if (stage != Stage.ready) return
        // A slip misses by 1.8–3 tolerances, up or down at random — but only a way the jug has room
        // for (clamped near the brim or the bottom, it would land back inside the tolerance).
        val off = tol * LudusDice.botDouble(1.8, 3.0)
        val ways = listOf(1.0, -1.0).filter { order.target + it * off <= 0.99 && order.target + it * off >= 0.01 }
        val aim = if (correct) order.target + LudusDice.botDouble(-0.3, 0.3) * tol
        else order.target + (ways.botPick() ?: (if (order.target < 0.5) 1.0 else -1.0)) * off
        setLevel(min(0.99, max(0.01, aim)))
        serve()
    }

    // MARK: Orders

    fun makeOrder(): FOrder {
        fun r(a: Int, b: Int): Int = LudusDice.int(a..b)
        val starts = listOf(1.0, 2.0, 3.0, 4.2, 5.2, 6.2, 7.0, 7.8)
        val k = tier(starts, keep = 0.15)
        // The jug's side marks fade out ~2 levels after this kind arrived (never with it).
        val marksGone = chance(1.0, from = starts[k] + 2, to = starts[k] + 4)
        // Review at the top: an old kind comes back with that kind's HARDER numbers. Those harder
        // numbers are new content in their own right, so THEY keep their marks until ~1.2 levels
        // after they start arriving.
        val hardFrom = starts[k] + 2.5
        val hard = chance(1.0, from = hardFrom, to = starts[k] + 4)
        val hardMarksGone = chance(1.0, from = hardFrom + 1.2, to = hardFrom + 3)
        when (k) {
            0 -> {   // halves and quarters, with a ribbon at the level
                if (hard) return eighths(hardMarksGone)
                val (n, dd) = pick(1 to 2, 1 to 4, 3 to 4, 1 to 2)
                return FOrder(n.toDouble() / dd, listOf(FPart.Frac(n, dd)), fSay(n, dd),
                    ribbon = d < 1.8, marks = if (marksGone) 0 else dd, picture = d < 2.6)
            }
            1 -> {   // halves & quarters (and 2⁄4), marks only
                if (hard) return eighths(hardMarksGone)
                val (n, dd) = pick(1 to 2, 1 to 4, 3 to 4, 2 to 4)
                return FOrder(n.toDouble() / dd, listOf(FPart.Frac(n, dd)), fSay(n, dd),
                    marks = if (marksGone) 0 else 4, picture = d < 2.6)
            }
            2 -> {   // thirds & fifths, then sixths & eighths; at the top ninths, tenths, twelfths
                // sixths & eighths from 3.8, so they've had 1.2 levels with marks before marks fade (5)
                val dens = if (hard) listOf(6, 8, 9, 10, 12) else (if (d < 3.8) listOf(3, 5) else listOf(3, 5, 6, 8))
                val gone = if (hard) hardMarksGone else marksGone
                val dd = dens.dicePick()!!
                var n = r(1, dd - 1)
                while (fGcd(n, dd) != 1 || (hard && n == 1)) n = r(1, dd - 1)
                return FOrder(n.toDouble() / dd, listOf(FPart.Frac(n, dd)), fSay(n, dd),
                    marks = if (gone) (if (chance(1.0, from = 5.0, to = 7.0)) listOf(4, 10).filter { it != dd }.dicePick()!! else 0) else dd)
            }
            3 -> {   // decimals: tenths, then hundredths in fives
                val hundredths = hard || chance(0.5, from = 5.5, to = 7.0)
                val t = if (hundredths) (r(1, 9) * 10 + 5).toDouble() / 100 else r(1, 9).toDouble() / 10
                // hundredths arrive from 5.5: their marks (in twentieths) stay until 6.7
                val gone = if (hundredths) chance(1.0, from = 6.7, to = 8.5) else marksGone
                return FOrder(t, listOf(FPart.Txt(fDec(t))), fSayDec(t), marks = if (gone) 0 else (if (hundredths) 20 else 10))
            }
            4 -> {   // percentages: tens and quarters, then any five
                val p = if (hard) listOf(15, 35, 45, 55, 65, 85, 95, 5).dicePick()!! else listOf(10, 20, 25, 30, 40, 50, 60, 70, 75, 80, 90).dicePick()!!
                return FOrder(p.toDouble() / 100, listOf(FPart.Txt("$p%")), "$p percent",
                    marks = if (if (hard) hardMarksGone else marksGone) 0 else (if (p % 10 == 0) 10 else (if (p % 25 == 0) 4 else 20)))
            }
            5 -> {   // equivalent names: 6⁄8 on a jug marked in quarters
                val base = pick(1 to 2, 1 to 3, 2 to 3, 1 to 4, 3 to 4, 2 to 5, 3 to 5, 4 to 5)
                val m = if (hard) r(3, 5) else r(2, 3)
                val n = base.first * m
                val dd = base.second * m
                return FOrder(base.first.toDouble() / base.second, listOf(FPart.Frac(n, dd)), fSay(n, dd),
                    marks = if (if (hard) hardMarksGone else marksGone) 0 else base.second, result = FPart.Frac(base.first, base.second))
            }
            6 -> {   // two jugs: match Leo's little jug, or fill to the bigger of two amounts
                return if (LudusDice.coin()) matchJug(hard, hardMarksGone) else bigger(hard, if (hard) hardMarksGone else marksGone)
            }
            else -> {  // arithmetic
                when (r(0, 3)) {
                    0 -> {   // a/b + c/d
                        val pairs = listOf((1 to 2) to (1 to 4), (1 to 3) to (1 to 3), (1 to 4) to (1 to 4), (1 to 3) to (1 to 6), (1 to 2) to (1 to 3),
                            (1 to 4) to (1 to 2), (2 to 5) to (1 to 5), (1 to 6) to (1 to 2), (1 to 8) to (1 to 2), (1 to 4) to (1 to 3),
                            (3 to 8) to (1 to 4), (1 to 5) to (1 to 2))
                        val (a, b) = pairs.dicePick()!!
                        val t = a.first.toDouble() / a.second + b.first.toDouble() / b.second
                        val lcm = fLcm(a.second, b.second)
                        return FOrder(t, listOf(FPart.Frac(a.first, a.second), FPart.Txt("+"), FPart.Frac(b.first, b.second)),
                            fSay(a.first, a.second) + " plus " + fSay(b.first, b.second), marks = if (marksGone) 0 else lcm,
                            result = fReduced(a.first * (lcm / a.second) + b.first * (lcm / b.second), lcm))
                    }
                    1 -> {   // 1 − a/b
                        val (n, dd) = pick(1 to 3, 1 to 4, 3 to 4, 2 to 5, 1 to 6, 3 to 8, 5 to 8, 3 to 10)
                        return FOrder(1 - n.toDouble() / dd, listOf(FPart.Txt("1 −"), FPart.Frac(n, dd)),
                            "one minus " + fSay(n, dd), marks = if (marksGone) 0 else dd, result = fReduced(dd - n, dd))
                    }
                    2 -> {   // a fraction of a fraction
                        val (a, b) = pick((1 to 2) to (1 to 2), (1 to 2) to (3 to 4), (2 to 3) to (3 to 4), (1 to 3) to (3 to 4), (1 to 2) to (4 to 5),
                            (3 to 4) to (2 to 3), (1 to 2) to (2 to 3))
                        val t = (a.first * b.first).toDouble() / (a.second * b.second)
                        return FOrder(t, listOf(FPart.Frac(a.first, a.second), FPart.Txt("of"), FPart.Frac(b.first, b.second)),
                            fSay(a.first, a.second) + " of " + fSay(b.first, b.second),
                            marks = if (marksGone || a.second * b.second > 12) 0 else a.second * b.second,
                            result = fReduced(a.first * b.first, a.second * b.second))
                    }
                    else -> {  // decimals sum
                        val a = r(1, 4).toDouble() / 10
                        val b = r(1, 9).toDouble() * 0.05
                        val t = ((a + b) * 100).rounded() / 100
                        return FOrder(t, listOf(FPart.Txt(fDec(a)), FPart.Txt("+"), FPart.Txt(fDec(b))),
                            fSayDec(a) + " plus " + fSayDec(b), marks = if (marksGone) 0 else 20, result = FPart.Txt(fDec(t)))
                    }
                }
            }
        }
    }

    private fun eighths(marksGone: Boolean): FOrder {
        val n = listOf(1, 3, 5, 7).dicePick()!!
        return FOrder(n.toDouble() / 8, listOf(FPart.Frac(n, 8)), fSay(n, 8), marks = if (marksGone) 0 else 8)
    }

    /** Leo's little jug holds a/b (it's labelled); yours is marked in OTHER parts — fill yours just
     *  as full: 2⁄3 = ?⁄6. At the top the label may be a decimal or a percent, and your jug unmarked. */
    private fun matchJug(hard: Boolean, marksGone: Boolean): FOrder {
        val base = pick(1 to 2, 1 to 3, 2 to 3, 1 to 4, 3 to 4, 2 to 5, 3 to 5, 4 to 5, 1 to 5)
        val m = if (base.second == 2) listOf(3, 4, 5).dicePick()!! else (if (base.second == 5) 2 else listOf(2, 3).dicePick()!!)
        val big = base.second * m
        val t = base.first.toDouble() / base.second
        var label: FPart = FPart.Frac(base.first, base.second)
        if (hard && (base.second == 2 || base.second == 4 || base.second == 5) && LudusDice.coin()) {
            val pct = (t * 100).rounded().toInt()
            label = if (LudusDice.coin()) FPart.Txt("$pct%") else FPart.Txt(fDec(t))
        }
        return FOrder(t, listOf(label, FPart.Txt("="), FPart.Blank(big)),
            "Make your jug as full as Leo's: " + fSayPart(label) + " is how many " + (fSay(2, big).split(" ").lastOrNull() ?: "") + "?",
            header = "MATCH LEO'S LITTLE JUG", marks = if (hard && marksGone) 0 else big,
            result = FPart.Frac(base.first * m, big), ref = FRef(t, base.second, label))
    }

    /** Fill to the bigger of two amounts (fractions; at the top a fraction against a decimal or %). */
    private fun bigger(hard: Boolean, marksGone: Boolean): FOrder {
        val fr = listOf(1 to 2, 1 to 3, 2 to 3, 1 to 4, 3 to 4, 2 to 5, 3 to 5, 4 to 5, 3 to 8, 5 to 8, 5 to 6, 1 to 6, 7 to 10, 3 to 10)
        repeat(60) {
            val a = fr.dicePick()!!
            val bPart: FPart
            if (hard && LudusDice.coin()) {
                val v = listOf(0.3, 0.45, 0.55, 0.6, 0.7, 0.8, 0.35, 0.65).dicePick()!!
                bPart = if (LudusDice.coin()) FPart.Txt(fDec(v)) else FPart.Txt("${(v * 100).rounded().toInt()}%")
            } else {
                val b = fr.dicePick()!!
                bPart = FPart.Frac(b.first, b.second)
            }
            val aPart = FPart.Frac(a.first, a.second)
            val av = fValue(aPart) ?: return@repeat
            val bv = fValue(bPart) ?: return@repeat
            // Far enough apart to tell by the level, close enough to need thought.
            if (!(abs(av - bv) > tol * 1.6 && abs(av - bv) < 0.3)) return@repeat
            val parts = if (LudusDice.coin()) listOf(aPart, FPart.Txt("or"), bPart) else listOf(bPart, FPart.Txt("or"), aPart)
            val win = if (av > bv) aPart else bPart
            val dens = listOf(aPart, bPart).mapNotNull { (it as? FPart.Frac)?.d }
            val l = dens.fold(1) { acc, x -> fLcm(acc, x) }
            return FOrder(max(av, bv), parts,
                "The bigger: " + fSayPart(parts[0]) + " or " + fSayPart(parts[2]),
                header = "FILL TO THE BIGGER", marks = if (marksGone || l > 12 || dens.size < 2) 0 else l, result = win)
        }
        return eighths(marksGone)
    }

    companion object {
        /** LUDUS_SELFCHECK: every order at every difficulty names a level that really is its target
         *  (fractions, decimals, percents, sums, "of", matches and "the bigger" all re-evaluated from
         *  the card), sits inside the jug, and its worked answer equals the target. */
        fun selfCheck() {
            val m = FountainModel()
            val problems = ArrayList<String>()
            var count = 0
            val kinds = LinkedHashMap<String, Int>()
            for (step in 0 until 54) {                       // d = 1, 1⅙, 1⅓ … 9⅚: fractional difficulties too
                val lv = 1 + step / 6
                m.startLevel = lv; m.level = lv; m.progress = step % 6 * m.perLevel(lv) / 6
                repeat(100) {
                    val o = m.makeOrder(); count += 1
                    kinds[o.header] = (kinds[o.header] ?: 0) + 1
                    var v: Double? = null
                    val p = o.parts
                    val op = (p.getOrNull(1) as? FPart.Txt)?.s
                    if (p.size == 1) v = fValue(p[0])
                    else if (p.size == 3 && op != null) {
                        when (op) {
                            "+" -> { val a = fValue(p[0]); val b = fValue(p[2]); if (a != null && b != null) v = a + b }
                            "of" -> { val a = fValue(p[0]); val b = fValue(p[2]); if (a != null && b != null) v = a * b }
                            "or" -> { val a = fValue(p[0]); val b = fValue(p[2]); if (a != null && b != null) { v = max(a, b); if (abs(a - b) <= m.tol) problems.add("too close $p") } }
                            "=" -> {
                                v = fValue(p[0])
                                o.ref?.let { r -> if (abs(r.level - (v ?: -1.0)) > 1e-9) problems.add("ref $p") }
                                val bl = p[2] as? FPart.Blank
                                val rr = o.result as? FPart.Frac
                                if (bl != null && rr != null && (rr.d != bl.d || abs(rr.n.toDouble() / rr.d - o.target) > 1e-9)) problems.add("blank $p")
                            }
                        }
                    } else if (p.size == 2 && p[0] == FPart.Txt("1 −")) { fValue(p[1])?.let { b -> v = 1 - b } }
                    val vv = v
                    if (vv == null) { problems.add("unchecked $p"); return@repeat }
                    if (abs(vv - o.target) > 1e-6) problems.add("$p = $vv ≠ ${o.target}")
                    if (o.target <= 0.02 || o.target > 1) problems.add("out of jug ${o.target}")
                    o.result?.let { r -> fValue(r)?.let { rv -> if (abs(rv - o.target) > 1e-6) problems.add("result $r ≠ ${o.target}") } }
                    if (o.marks == 1 || o.marks > 20) problems.add("marks ${o.marks}")
                    if (o.say.isEmpty()) problems.add("say")
                    // every fraction is spoken with a real name ("twenty-fifths", not "25ths")
                    for (part in o.parts + listOfNotNull(o.result)) {
                        if (part is FPart.Frac && fSay(part.n, part.d).any { it.isDigit() }) problems.add("unnamed ${part.n}/${part.d}")
                    }
                    // the miss line speaks the answer, not the question
                    m.order = o
                    val line = m.answerLine
                    if (line.contains("Make") || line.contains(" or ") || line.contains(" plus ") || line.contains(" of ") || line.contains("minus")) {
                        problems.add("miss line reads the question: $line")
                    }
                }
            }
            val ks = kinds.entries.joinToString(", ", "[", "]") { "\"${it.key}\": ${it.value}" }
            LudusDebug.log("FOUNTAIN SELFCHECK orders=$count kinds=$ks problems=${problems.size} ${problems.toSet().take(6)}")
        }
    }
}

// MARK: - View

@Composable
fun TempleFountainView(onClose: () -> Unit) {
    val model = remember { FountainModel() }
    ArcadeShell(
        model,
        GameID.fountain.spec ?: GameSpec("Leo's Fountain", "fill", "", GameID.fountain),
        accent = Lu.sky,
        onClose = { LibraryVoice.stop(); onClose() },
        backdrop = { Courtyard() },
    ) {
        FountainPlay(model)
    }
    DisposableEffect(Unit) { onDispose { LibraryVoice.stop() } }
    LaunchedEffect(Unit) { if (LudusDebug.has("LUDUS_SELFCHECK")) FountainModel.selfCheck() }
}

/** A sunny courtyard: blue sky, a stone wall with ivy, a terracotta roof edge, the fountain basin. */
@Composable
private fun Courtyard() {
    val measurer = rememberTextMeasurer()
    PtCanvas(Modifier.fillMaxSize()) { sz ->
        val w = sz.width
        val h = sz.height
        drawRect(Brush.verticalGradient(listOf(colorHex(0x5aa3d8), colorHex(0xb5dcf0)), 0f, h))
        // Roof tiles, all the way across however wide the screen is.
        val ty = h * 0.15f
        for (i in 0 until (w / 30).toInt() + 2) {
            drawCircle(Brush.verticalGradient(listOf(colorHex(0xd2704a), colorHex(0x9a4426)), ty, ty + 30), 15f, Offset(i * 30f + 15, ty + 15))
        }
        // Stone wall
        val top = h * 0.18f
        drawRect(colorHex(0xd9c9a6), Offset(0f, top), Size(w, h - top))
        var y = top
        var row = 0
        val bh = 34f
        while (y < h) {
            var x = if (row % 2 == 0) -20f else -50f
            while (x < w) {
                val shade = 0.06f * ((x.toInt() / 60 + row) % 3)
                drawRoundRect(colorHex(0xe8dbbb).opacity(1 - shade), Offset(x + 2, y + 2), Size(60f - 4, bh - 4), CornerRadius(4f))
                x += 60
            }
            y += bh; row += 1
        }
        // Ivy down the sides
        for (i in 0 until 9) {
            val a = Offset(if (i % 2 == 0) 14f else 30f, h * 0.2f + i * 28)
            rotate(i * 40f, a) { drawTextPt(measurer, "🌿", sysFont(26f), a) }
            val b = Offset(w - (if (i % 2 == 0) 16f else 32f), h * 0.22f + i * 26)
            rotate(-i * 35f, b) { drawTextPt(measurer, "🌿", sysFont(24f), b) }
        }
        // Basin
        val bw = w * 0.9f
        val bhh = h * 0.16f
        drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xcfc6b3), colorHex(0x9b927f)), h * 0.86f - bhh / 2, h * 0.86f + bhh / 2),
            Offset(w / 2 - bw / 2, h * 0.86f - bhh / 2), Size(bw, bhh), CornerRadius(18f))
        drawRoundRect(Brush.verticalGradient(listOf(colorHex(0x4d9cc9), colorHex(0x2f6f99)), h * 0.795f - 11, h * 0.795f + 11),
            Offset(w / 2 - w * 0.4f, h * 0.795f - 11), Size(w * 0.8f, 22f), CornerRadius(10f))
        drawRoundRect(colorHex(0xe9e2d1), Offset(w / 2 - w * 0.47f, h * 0.78f - 8), Size(w * 0.94f, 16f), CornerRadius(8f))
    }
}

@Composable
private fun FountainPlay(model: FountainModel) {
    val density = LocalDensity.current.density
    val t = rememberGameTime(model.phase)
    // The level the jug shows: follows the finger at once, slides to the answer after a miss.
    val shown by animateFloatAsState(model.water.toFloat(), if (model.sliding) easeInOut(0.9) else snap(), label = "water")
    val pouring by remember { derivedStateOf { t.value - model.lastRise < 0.18 } }
    val draining by remember { derivedStateOf { t.value - model.lastFall < 0.25 } }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth.value
        val h = maxHeight.value
        val two = model.order.ref != null
        val jugW = min(150f, w * 0.38f)
        val jugH = min(250f, h * 0.3f)
        val jugBottom = h * 0.76f
        val jugCX = if (two) w * 0.64f else w / 2
        val jugRect = Rect(jugCX - jugW / 2, jugBottom - jugH, jugCX + jugW / 2, jugBottom)
        val mouth = Offset(jugCX, jugRect.top - 64)
        // Leo's little jug: shorter and narrower, so matching it takes the fraction, not the eye.
        val refRect = Rect(w * 0.2f - jugW * 0.33f, jugBottom - jugH * 0.62f, w * 0.2f + jugW * 0.33f, jugBottom)
        val jugHNow = rememberUpdatedState(jugRect.height)

        // Drag anywhere: up pours, down drains. The level follows the finger 1:1 with the jug.
        Box(
            Modifier
                .fillMaxSize()
                .semantics {
                    contentDescription = "Water jug"
                    stateDescription = "${(model.water * 100).rounded().toInt()} percent full"
                    setProgress { v -> model.setLevel(v.toDouble()); true }
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var from: Double? = null
                        fun move(dy: Float) {
                            if (model.stage != FountainModel.Stage.ready) return
                            if (from == null) { from = model.water; Haptics.light() }
                            model.setLevel((from ?: 0.0) - (dy / density / jugHNow.value).toDouble())
                        }
                        move(0f)
                        while (true) {
                            val e = awaitPointerEvent()
                            val c = e.changes.firstOrNull { it.id == down.id } ?: break
                            move(c.position.y - down.position.y)
                            if (!c.pressed) break
                        }
                    }
                },
        )

        // The order card sits just under the HUD row (not under the pills).
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            HUDSpace(58f)
            Box(Modifier.width((w - 28).dp)) { OrderCard(model) }
        }

        // The moving water: Leo's stream, his little jug, your jug (redrawn by the clock only).
        val order = model.order
        PtCanvas(Modifier.fillMaxSize()) {
            val now = t.value
            val lv = shown.toDouble()
            if (now - model.lastRise < 0.18) {
                val sh = max(0f, jugRect.bottom - jugRect.height * min(1.0, lv).toFloat() - mouth.y - 10)
                translate(mouth.x - 8, mouth.y + 10) { drawStream(now, 16f, sh) }
            }
            order.ref?.let { r ->
                translate(refRect.left, refRect.top) {
                    drawJug(refRect.width, refRect.height, r.level, now + 1.3, r.level, r.marks, showRibbon = false, glow = false, draining = false)
                }
            }
            translate(jugRect.left, jugRect.top) {
                drawJug(jugRect.width, jugRect.height, lv, now, order.target, order.marks,
                    showRibbon = order.ribbon || model.showAnswer, glow = model.good, draining = now - model.lastFall < 0.25)
            }
        }
        order.ref?.let { r -> RefTag(r.label, Modifier.position(refRect.center.x, refRect.bottom + 24)) }
        // The worked answer on the ribbon (after a miss), beside the jug.
        if (model.showAnswer) {
            val inner = jugRect.height - 8
            val ry = jugRect.top + inner - inner * order.target.toFloat()
            AnswerTag(order, Modifier.position(jugRect.right + 34, ry))
        }
        LionSpout(pouring, mood(model), Modifier.position(mouth.x, mouth.y - 23))

        Box(Modifier.position(jugRect.center.x, jugRect.top + 34)) { Verdict(model) }

        ServeBar(model, Modifier.position(w / 2, h - 52))
    }
}

private fun mood(model: FountainModel): Int = when (model.stage) {
    FountainModel.Stage.done -> if (model.good) 1 else 2
    else -> 0
}

@Composable
private fun RefTag(p: FPart, modifier: Modifier) {
    Row(
        modifier
            .drawBehind {
                val k = density
                drawRoundRect(colorHex(0xf8f3e6), cornerRadius = CornerRadius(8 * k))
                drawRoundRect(colorHex(0x2f6f99), cornerRadius = CornerRadius(8 * k), style = Stroke(2 * k))
            }
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        LuText("🦁", sysFont(16f))
        PartView(p, 18f)
    }
}

@Composable
private fun PartView(part: FPart, size: Float) {
    when (part) {
        is FPart.Frac -> FracView(part.n, part.d, size)
        is FPart.Blank -> FracView(null, part.d, size)
        is FPart.Txt -> {
            val op = part.s in listOf("+", "=", "or", "of", "1 −")
            LuText(part.s, if (op) luFont(size * 0.8f, Heavy) else luSerif(size * 1.15f, FontWeight.Black), colorHex(0x14283a), maxLines = 1)
        }
    }
}

/** A stacked fraction: numerator (or a "?" box) over a bar over denominator. */
@Composable
private fun FracView(n: Int?, d: Int, size: Float = 34f, color: Color = colorHex(0x14283a)) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        if (n != null) LuText("$n", luSerif(size, FontWeight.Black), color, maxLines = 1)
        else {
            Box(
                Modifier.size((size * 0.9f).dp, (size * 1.05f).dp).drawBehind {
                    val k = density
                    drawRoundRect(color, cornerRadius = CornerRadius(5 * k),
                        style = Stroke(2 * k, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4 * k, 3 * k))))
                },
                contentAlignment = Alignment.Center,
            ) { LuText("?", luSerif(size * 0.85f, FontWeight.Black), color, maxLines = 1) }
        }
        Box(Modifier.width((size * (if ((n ?: 0) > 9 || d > 9) 1.25f else 0.8f)).dp).height(max(3f, size * 0.09f).dp)
            .drawBehind { drawRoundRect(color, cornerRadius = CornerRadius(size.coerceAtLeast(1f))) })
        LuText("$d", luSerif(size, FontWeight.Black), color, maxLines = 1)
    }
}

/** A tiny jug pictogram filled to a level (the picture hint). */
@Composable
private fun MiniJug(fill: Double) {
    Box(Modifier.size(30.dp, 46.dp).drawBehind {
        val k = density
        val cr = CornerRadius(5 * k)
        val clip = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, cr)) }
        clipPath(clip) {
            drawRect(Color.White.opacity(0.6f))
            val fh = size.height * fill.toFloat()
            drawRect(colorHex(0x3b8fd0), Offset(0f, size.height - fh), Size(size.width, fh))
        }
        drawRoundRect(colorHex(0x2c4a63), cornerRadius = cr, style = Stroke(2 * k))
    })
}

@Composable
private fun OrderCard(model: FountainModel) {
    AnimatedContent(
        targetState = model.roundID,
        transitionSpec = {
            LudusMotion.enter(fadeIn(swiftSpring(0.35, 0.7)) + scaleIn(swiftSpring(0.35, 0.7), 0.9f)) togetherWith
                LudusMotion.exit(fadeOut(swiftSpring(0.35, 0.7)) + scaleOut(swiftSpring(0.35, 0.7), 0.9f)) using androidx.compose.animation.SizeTransform(clip = false)
        },
        label = "order",
    ) { _ ->
        val o = model.order
        Row(
            Modifier
                .drawBehind {
                    val k = density
                    val cr = CornerRadius(16 * k)
                    drawRoundRect(Color.Black.opacity(0.25f), Offset(0f, 4 * k), size, cr)
                    drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xf8f3e6), colorHex(0xe3d7b8))), cornerRadius = cr)
                    drawRoundRect(colorHex(0x2f6f99), cornerRadius = cr, style = Stroke(3 * k))
                }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                Modifier.weight(1f).semantics(mergeDescendants = false) { contentDescription = o.say },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                LuText(o.header, luFont(13f, Heavy).tracking(2f), colorHex(0x2c4a63), maxLines = 1)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    for (part in o.parts) PartView(part, 34f)
                    if (o.picture) MiniJug(o.target)
                }
            }
            LibrarySpeakerButton(size = 46f) { model.sayOrder() }
        }
    }
}

@Composable
private fun Verdict(model: FountainModel) {
    val density = LocalDensity.current.density
    val last = remember { arrayOf("", "") }
    val on = model.stage == FountainModel.Stage.done
    if (on) { last[0] = model.verdict; last[1] = if (model.good) "1" else "0" }
    // (Set outside any animation on iOS: it appears and goes at once.)
    AnimatedVisibility(on, enter = androidx.compose.animation.EnterTransition.None, exit = androidx.compose.animation.ExitTransition.None) {
        val good = last[1] == "1"
        LuText((if (good) "✓ " else "✗ ") + last[0], luFont(28f).shadow(Color.Black.opacity(0.5f), 0f, 2f, 2f, density),
            if (good) colorHex(Lu.gold) else Color.White, maxLines = 1,
            modifier = Modifier
                .drawBehind { drawRoundRect(Color.Black.opacity(if (good) 0f else 0.35f), cornerRadius = CornerRadius(size.height / 2)) }
                .padding(horizontal = 14.dp, vertical = 4.dp))
    }
}

/** "↕ drag to fill" until there's water, then the SERVE button. */
@Composable
private fun ServeBar(model: FountainModel, modifier: Modifier) {
    val can = model.canServe
    // `.opacity(0.45)` on top of SwiftUI's own disabled-button dim (0.5, label and emoji alike — the
    // emoji keeps its colour): measured on the iOS screen, the disabled SERVE sits at ~0.22.
    val dim by animateFloatAsState(if (can) 1f else 0.45f * 0.5f, easeOut(0.2), label = "serve")
    Row(
        modifier.graphicsLayer { alpha = if (model.stage == FountainModel.Stage.ready) 1f else 0f },
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.height(52.dp)
                .drawBehind { drawRoundRect(colorHex(0xf3ead6).opacity(0.92f), cornerRadius = CornerRadius(size.height / 2)) }
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            UpDownArrow(colorHex(0x2b2216))
            LuText(if (model.water > 0.004) "nudge" else "drag up to fill", luFont(16f, Heavy), colorHex(0x2b2216), maxLines = 1)
        }
        Row(
            Modifier
                .graphicsLayer { alpha = dim }
                .pressDip("Serve", enabled = can, scale = 0.94f) { model.serve() }
                .testTag("fountain.serve")
                .height(58.dp)
                .drawBehind {
                    val k = density
                    val cr = CornerRadius(size.height / 2)
                    drawRoundRect(Color.Black.opacity(0.3f), Offset(0f, 4 * k), size, cr)
                    drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xffe08a), colorHex(Lu.gold))), cornerRadius = cr)
                    drawRoundRect(colorHex(0x9c7b33), cornerRadius = cr, style = Stroke(3 * k))
                }
                .padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                LuText("🏺", sysFont(22f))
                LuText("SERVE", luFont(24f), colorHex(Lu.inkDark), maxLines = 1)
            }
        }
    }
}

/** SF Symbol `arrow.up.and.down` (18 pt, heavy): one upright shaft with a head at each end. */
@Composable
private fun UpDownArrow(color: Color) {
    PtCanvas(Modifier.size(14.dp, 22.dp)) {
        val st = Stroke(2.8f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
        drawLine(color, Offset(7f, 2.5f), Offset(7f, 19.5f), 2.8f, StrokeCap.Round)
        drawPath(Path().apply { moveTo(2f, 7.5f); lineTo(7f, 2.5f); lineTo(12f, 7.5f) }, color, style = st)
        drawPath(Path().apply { moveTo(2f, 14.5f); lineTo(7f, 19.5f); lineTo(12f, 14.5f) }, color, style = st)
    }
}

/** The falling stream of water, gently wobbling (points; a `w` × `h` box at the origin). */
private fun DrawScope.drawStream(t: Double, w: Float, h: Float) {
    if (h <= 0f) return
    val p = Path().apply {
        moveTo(w * 0.25f, 0f)
        for (i in 0..12) lineTo(w * 0.2f + sin(t * 18 + i).toFloat() * 1.5f, h * i / 12f)
        for (i in 12 downTo 0) lineTo(w * 0.8f + sin(t * 16 + i * 1.3).toFloat() * 1.5f, h * i / 12f)
        close()
    }
    drawPath(p, Brush.horizontalGradient(listOf(colorHex(0xbfe6ff), colorHex(0x4ea6e0)), 0f, w))
}

/** A soft glow around a rounded rect (SwiftUI `.shadow(color:radius:)` on the jug), in points. */
private fun DrawScope.glowRoundRect(size: Size, r: Float, color: Color, blur: Float) {
    drawIntoCanvas { canvas ->
        val paint = Paint()
        val fp = paint.asFrameworkPaint()
        fp.isAntiAlias = true
        val k = drawContext.density.density
        fp.color = color.copy(alpha = 0.004f).toArgb()
        fp.setShadowLayer(blur * k, 0f, 0f, color.toArgb())
        // Only AROUND the jug (as SwiftUI's .shadow behind the glass): the shadow layer is opaque gold,
        // so keep it out of the jug's own shape or it floods the empty glass.
        canvas.save()
        canvas.clipPath(Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(r))) }, ClipOp.Difference)
        canvas.drawRoundRect(0f, 0f, size.width, size.height, r, r, paint)
        canvas.restore()
    }
}

/** The glass jug: water with a wavy top, side marks, the gold ribbon (answer), the tap — drawn in a
 *  `w` × `h` box at the origin (points). The answer's tag is a view beside it ([AnswerTag]). */
private fun DrawScope.drawJug(w: Float, h: Float, level: Double, t: Double, target: Double, marks: Int,
                              showRibbon: Boolean, glow: Boolean, draining: Boolean) {
    val inner = Rect(8f, 0f, w - 8, h - 8)
    val lv = min(1.0, max(0.0, level)).toFloat()
    val waterTop = inner.bottom - inner.height * lv
    if (glow) glowRoundRect(Size(w, h), 16f, colorHex(Lu.gold).opacity(0.9f), 16f)
    // glass back
    drawRoundRect(Color.White.opacity(0.22f), Offset.Zero, Size(w, h), CornerRadius(16f))
    // water
    if (lv > 0.001f) {
        val clip = Path().apply { addRoundRect(RoundRect(6f, 6f, w - 6, h - 6, CornerRadius(8f))) }
        clipPath(clip) {
            val p = Path().apply {
                moveTo(0f, h)
                for (i in 0..20) lineTo(w * i / 20f, waterTop + sin(t * 4 + i * 0.7).toFloat() * 2.5f)
                lineTo(w, h)
                close()
            }
            drawPath(p, Brush.verticalGradient(listOf(colorHex(0x7cc6f2), colorHex(0x2a78b8)), 0f, h))
        }
    }
    // marks
    if (marks > 1) {
        for (i in 1 until marks) {
            val y = inner.bottom - inner.height * i / marks
            drawRect(colorHex(0x14283a).opacity(0.7f), Offset(w - 14 - 9, y - 1.5f), Size(18f, 3f))
        }
    }
    // ribbon at the target
    if (showRibbon) {
        val y = inner.bottom - inner.height * target.toFloat()
        drawRect(Color.Black.opacity(0.3f), Offset(-10f, y - 3 + 2), Size(w + 20, 6f))
        drawRect(colorHex(Lu.gold), Offset(-10f, y - 3), Size(w + 20, 6f))
    }
    // glass front + rim
    drawRoundRect(Color.White.opacity(0.85f), Offset.Zero, Size(w, h), CornerRadius(16f), style = Stroke(5f))
    drawRoundRect(Color.White.opacity(0.45f), Offset(18f - 4, h * 0.42f - h * 0.3f), Size(8f, h * 0.6f), CornerRadius(4f))
    drawRoundRect(colorHex(0xe9e2d1), Offset(w / 2 - (w + 12) / 2, -6f), Size(w + 12, 12f), CornerRadius(6f))
    // The little bronze tap at the foot (drag down: it drips the water out).
    drawRoundRect(colorHex(0xb7832e), Offset(w + 4 - 8, h - 22 - 3.5f), Size(16f, 7f), CornerRadius(3.5f))
    drawCircle(colorHex(0x8f5f1f), 3.5f, Offset(w + 11, h - 19))
    if (draining) {
        for (i in 0 until 3) {
            val f = ((t * 2.2 + i / 3.0) % 1.0).toFloat()
            drawOval(colorHex(0x7cc6f2), Offset(w + 11 - 3.5f, h - 14 + f * 34 - 4.5f), Size(7f, 9f), alpha = 1 - f)
        }
    }
}

/** The worked answer on the ribbon after a miss ("= 2⁄3", "¾", "= 0.45"). */
@Composable
private fun AnswerTag(order: FOrder, modifier: Modifier) {
    val ink = colorHex(0x14283a)
    Box(
        modifier
            .drawBehind {
                val k = density
                drawRoundRect(Color.Black.opacity(0.3f), Offset(0f, 2 * k), size, CornerRadius(6 * k))
                drawRoundRect(colorHex(Lu.gold), cornerRadius = CornerRadius(6 * k))
            }
            .padding(horizontal = 6.dp, vertical = 3.dp),
    ) {
        val r = order.result
        val single = order.parts.singleOrNull()
        when {
            r is FPart.Frac -> Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                LuText("=", luFont(15f, Heavy), ink)
                FracView(r.n, r.d, 16f)
            }
            r is FPart.Txt -> LuText("= " + r.s, luFont(15f, Heavy), ink, maxLines = 1)
            r != null -> Spacer(Modifier.size(0.dp))
            single is FPart.Frac -> FracView(single.n, single.d, 16f)
            single is FPart.Txt -> LuText(single.s, luFont(17f, Heavy), ink, maxLines = 1)
            else -> LuText("= " + fDec(order.target), luFont(15f, Heavy), ink, maxLines = 1)
        }
    }
}

/** Leo, the bronze lion-head spout: a shaggy mane, a broad nose, a mouth that opens to pour.
 *  mood 0 idle, 1 happy, 2 oops. */
@Composable
private fun LionSpout(open: Boolean, mood: Int, modifier: Modifier) {
    val happy = mood == 1
    val oops = mood == 2
    val sc by animateFloatAsState(if (happy) 1.06f else 1f, swiftSpring(0.3, 0.5), label = "lion")
    val mw by animateFloatAsState(if (open) 26f else (if (happy) 24f else 16f), swiftSpring(0.2, 0.7), label = "mw")
    val mh by animateFloatAsState(if (open) 18f else (if (happy) 8f else 4f), swiftSpring(0.2, 0.7), label = "mh")
    val eyeH by animateFloatAsState(if (oops) 14f else 11f, swiftSpring(0.3, 0.5), label = "eye")
    val pupil by animateFloatAsState(if (open) 2f else 0f, swiftSpring(0.2, 0.7), label = "pupil")
    val measurer = rememberTextMeasurer()
    PtCanvas(modifier.size(128.dp).graphicsLayer { scaleX = sc; scaleY = sc }) {
        val c = Offset(64f, 64f)
        // Wall plaque
        drawCircle(colorHex(0xbfb197), 64f, c)
        drawCircle(colorHex(0x8f846c), 64f, c, style = Stroke(3f))
        // Mane
        for (i in 0 until 14) {
            rotate(i / 14f * 360f, c) {
                drawOval(colorHex(if (i % 2 == 0) 0xb07a2e else 0x8f5f1f), Offset(c.x - 15, c.y - 40 - 22), Size(30f, 44f))
            }
        }
        drawCircle(Brush.radialGradient(0f to colorHex(0xe7b65a), 4f / 46f to colorHex(0xe7b65a), 1f to colorHex(0xb7832e),
            center = Offset(c.x - 42 + 84 * 0.4f, c.y - 42 + 84 * 0.35f), radius = 46f), 42f, c)
        // Ears
        drawCircle(colorHex(0xc48f3c), 10f, Offset(c.x - 30, c.y - 32))
        drawCircle(colorHex(0xc48f3c), 10f, Offset(c.x + 30, c.y - 32))
        // Eyes
        for (side in listOf(-1f, 1f)) {
            val e = Offset(c.x + side * 15, c.y - 10)
            if (happy) {
                val p = Path().apply { moveTo(e.x - 6, e.y + 3); quadraticTo(e.x, e.y - 3 - 6, e.x + 6, e.y + 3) }
                drawPath(p, colorHex(0x3a2008), style = Stroke(3f, cap = StrokeCap.Round))
            } else {
                drawOval(Color.White, Offset(e.x - 6, e.y - eyeH / 2), Size(12f, eyeH))
                drawCircle(colorHex(0x2a1606), 3f, Offset(e.x, e.y + pupil))
            }
        }
        // Muzzle + nose
        drawOval(colorHex(0xf0cf8a), Offset(c.x - 23, c.y + 12 - 15), Size(46f, 30f))
        val nose = Path().apply {
            moveTo(c.x - 8, c.y + 3 - 5.5f); lineTo(c.x + 8, c.y + 3 - 5.5f); lineTo(c.x, c.y + 3 + 5.5f); close()
        }
        drawPath(nose, colorHex(0x5a3414))
        // Mouth
        drawOval(colorHex(0x4a1d10), Offset(c.x - mw / 2, c.y + 23 - mh / 2), Size(mw, mh))
        if (oops) drawTextPt(measurer, "💦", sysFont(20f), Offset(c.x + 40, c.y - 30))
    }
}
