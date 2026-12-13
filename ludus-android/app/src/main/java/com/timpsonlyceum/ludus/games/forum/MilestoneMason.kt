package com.timpsonlyceum.ludus.games.forum

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.AnswerVerdict
import com.timpsonlyceum.ludus.core.GameID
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
import com.timpsonlyceum.ludus.core.answerMark
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.easeIn
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.layerPosition
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.rememberGameTime
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.tap
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.HUDSpace
import com.timpsonlyceum.ludus.kit.LibrarySpeakerButton
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

// MARK: - Milestone Mason (MilestoneMasonView.swift · Forum · History · Roman numerals)
//
// The Romans lined their roads with stone milestones. You are the mason, and the road brings four
// kinds of job: CARVE a number in stone letters, READ a finished stone, FIX the apprentice's one
// wrong letter, ADD two stones (top). A right stone gets its letters painted red; a wrong one shows
// the right numeral and how it adds up. IIII / VIIII (as Romans often carved them) are accepted.

// MARK: Numerals

private val mmSymbols: List<Pair<Char, Int>> = listOf('I' to 1, 'V' to 5, 'X' to 10, 'L' to 50, 'C' to 100, 'D' to 500, 'M' to 1000)
private val mmTable: List<Pair<Int, String>> = listOf(1000 to "M", 900 to "CM", 500 to "D", 400 to "CD", 100 to "C", 90 to "XC",
    50 to "L", 40 to "XL", 10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I")

/** The standard (modern) way to write n (1…3999). */
fun romanStandard(n: Int): String {
    var v = n
    val s = StringBuilder()
    for ((value, sym) in mmTable) while (v >= value) { s.append(sym); v -= value }
    return s.toString()
}

/** Every spelling of n a Roman mason really used: the standard one, plus the additive IIII / VIIII
 *  (and XXXX, LXXXX, CCCC, DCCCC) in any place. */
private fun romanAccepted(n: Int): Set<String> {
    val places = listOf(Triple(100, 'C', 'D'), Triple(10, 'X', 'L'), Triple(1, 'I', 'V'))
    var outs = listOf("M".repeat(n / 1000))
    for ((p, one, five) in places) {
        val digit = (n / p) % 10
        val opts = arrayListOf(romanStandard(digit * p))
        if (digit == 4) opts.add(one.toString().repeat(4))
        if (digit == 9) opts.add(five.toString() + one.toString().repeat(4))
        outs = outs.flatMap { o -> opts.map { o + it } }
    }
    return outs.toSet()
}

/** What a carving is worth, read the Roman way (a smaller letter before a bigger one subtracts). */
private fun romanValue(s: List<Char>): Int {
    val vals = s.mapNotNull { c -> mmSymbols.firstOrNull { it.first == c }?.second }
    var total = 0
    for ((i, v) in vals.withIndex()) {
        if (i + 1 < vals.size && v < vals[i + 1]) total -= v else total += v
    }
    return total
}

/** The value if every letter is simply added (the classic misreading of XLVII as 67). */
private fun romanAddAll(s: String): Int = s.mapNotNull { c -> mmSymbols.firstOrNull { it.first == c }?.second }.sum()

/** The standard numeral split into its parts with their values: XIV → [("X",10), ("IV",4)]. */
private fun romanParts(n: Int): List<Pair<String, Int>> {
    var v = n
    val out = ArrayList<Pair<String, Int>>()
    for ((value, sym) in mmTable) while (v >= value) { out.add(sym to value); v -= value }
    val merged = ArrayList<Pair<String, Int>>()
    for (p in out) {
        val last = merged.lastOrNull()
        if (last != null && last.first.first() == p.first.first() && p.first.length == 1 && last.first.all { it == p.first.first() }) {
            merged[merged.size - 1] = (last.first + p.first) to (last.second + p.second)
        } else merged.add(p)
    }
    return merged
}

/** Letters spelled out for the voice: "X I V". */
private fun mmSay(s: String): String = s.map { it.toString() }.joinToString(" ")

// MARK: Orders

/** A year worth carving (all AD). */
private val mmYears: List<Triple<Int, String, String>> = listOf(
    Triple(79, "🌋", "Vesuvius buries Pompeii"),
    Triple(80, "🏟️", "The Colosseum opens"),
    Triple(117, "🦅", "The Roman Empire at its biggest"),
    Triple(122, "🧱", "Hadrian's Wall is begun"),
    Triple(476, "🏛️", "The last emperor of the West loses his throne"),
    Triple(1066, "⚔️", "The Battle of Hastings"),
    Triple(1215, "📜", "Magna Carta is sealed"),
    Triple(1492, "⛵️", "Columbus crosses the Atlantic"),
    Triple(1620, "🚢", "The Mayflower sails"),
    Triple(1776, "🦅", "The Declaration of Independence"),
    Triple(1903, "✈️", "The first airplane flight"),
    Triple(1912, "🧊", "The Titanic sinks"),
    Triple(1969, "🌕", "People walk on the Moon"),
    Triple(2000, "🎆", "The whole world parties for the year 2000"),
)

private enum class MMKind { carve, read, fix, sum }

private data class MMOrder(
    val kind: MMKind = MMKind.carve,
    val n: Int,
    val year: Pair<String, String>? = null,   // (emoji, what happened) for a year stone
    val dots: Boolean = false,                // show the counting picture
    val live: Boolean = false,                // show the "= n" read-out while carving
    var limit: Double = 0.0,                  // seconds before the traveller arrives (0 = no rush)
    val choices: List<Int> = emptyList(),     // read: the numbers to tap
    val faulty: List<Char> = emptyList(),     // fix: the apprentice's carving
    val wrongAt: Int = 0,                     // fix: the bad letter
    val sum: Pair<Int, Int>? = null,          // add: the two stones
) {
    val answer: String get() = romanStandard(n)
}

/** Generators kept free of the model so the self-check can brute-force them. */
private object MMGen {
    /** The apprentice's stone: the standard numeral with ONE letter swapped so that it's a real
     *  numeral worth something else. Null if no such swap exists. */
    fun fix(n: Int, letters: List<Char>): Pair<List<Char>, Int>? {
        val ans = romanStandard(n).toList()
        val options = ArrayList<Pair<List<Char>, Int>>()
        for (p in ans.indices) {
            for (c in letters) {
                if (c == ans[p]) continue
                val f = ans.toMutableList(); f[p] = c
                val v = romanValue(f)
                if (v != n && v > 0 && romanAccepted(v).contains(String(f.toCharArray()))) options.add(f to p)
            }
        }
        return options.randomOrNull()
    }

    /** Number choices for a reading round: the classic misreadings first, then near misses. */
    fun readChoices(n: Int, count: Int, far: Boolean, year: Boolean): List<Int> {
        val s = romanStandard(n)
        val cands = ArrayList<Int>()
        val add = romanAddAll(s)
        if (add != n) cands.add(add)
        val steps = if (year) listOf(10, -10, 100, -100, 50, -50, 1, -1)
        else if (far) listOf(5, -5, 10, -10, 4, -4, 3, -3)
        else listOf(1, -1, 5, -5, 10, -10, 2, -2, 50, -50)
        cands += steps.shuffled().map { n + it }
        val picks = ArrayList<Int>()
        for (c in cands) {
            if (c > 0 && c <= 3999 && c != n && !picks.contains(c) && (!far || abs(c - n) >= 3)) {
                picks.add(c)
                if (picks.size == count - 1) break
            }
        }
        return (picks + listOf(n)).shuffled()
    }

    fun selfCheck() {
        val problems = ArrayList<String>()
        for (n in 1..3999) {
            if (romanValue(romanStandard(n).toList()) != n) problems.add("std $n")
            for (a in romanAccepted(n)) if (romanValue(a.toList()) != n && romanAddAll(a) != n) problems.add("acc $n $a")
            if (!romanAccepted(n).contains(romanStandard(n))) problems.add("acc-std $n")
        }
        if (!romanAccepted(44).contains("XLIIII") || !romanAccepted(4).contains("IIII") || !romanAccepted(9).contains("VIIII")
            || romanAccepted(8).contains("IIX") || romanAccepted(10).contains("VV")) problems.add("accepted forms")
        val allLetters = mmSymbols.map { it.first }
        var fixes = 0
        for (n in 2..2100) {
            for (k in listOf(3, 5, 7)) {
                val letters = allLetters.take(k)
                if (!romanStandard(n).all { letters.contains(it) }) continue
                val (f, p) = fix(n, letters) ?: continue
                fixes += 1
                var repairs = 0
                for (q in f.indices) for (c in letters) {
                    if (c == f[q]) continue
                    val g = f.toMutableList(); g[q] = c
                    if (romanAccepted(n).contains(String(g.toCharArray()))) {
                        repairs += 1
                        if (q != p) problems.add("fix2 $n ${String(f.toCharArray())}")
                    }
                }
                if (repairs != 1) problems.add("fix $n ${String(f.toCharArray())} repairs=$repairs")
                if (!romanAccepted(romanValue(f)).contains(String(f.toCharArray()))) problems.add("fix not a numeral $n ${String(f.toCharArray())}")
            }
        }
        for (n in 1..2100) {
            for (c in 2..4) {
                val ch = readChoices(n, c, far = n < 21, year = n > 400)
                if (ch.toSet().size != ch.size || ch.count { it == n } != 1 || ch.size < 2) problems.add("read $n $ch")
            }
        }
        LudusDebug.log("MM-SELFCHECK fixes=$fixes problems=${problems.size} ${problems.take(6)}")
    }
}

// MARK: Model

private class MasonModel : ArcadeModel(GameID.milestone.rawValue) {
    enum class Stage { carving, right, wrong, hint }

    var order by mutableStateOf(MMOrder(n = 2, dots = true, live = true))
    var carved by mutableStateOf<List<Char>>(emptyList())
    var stage by mutableStateOf(Stage.carving)
    var roundNo by mutableIntStateOf(0)
    var strikes by mutableIntStateOf(0)                 // bumps on every chisel strike (mason swings)
    var deadline by mutableStateOf<Double?>(null)       // Main.now() seconds
    var picked by mutableStateOf<Int?>(null)            // read: the number tapped; fix: the letter chosen
    var oldWay by mutableStateOf(false)                 // the stone was carved the Roman way (IIII)

    init {
        if (LudusDebug.has("LUDUS_SELFCHECK")) MMGen.selfCheck()
    }

    override fun onBegin() = next()

    val value: Int get() = romanValue(carved)
    /** Counting help for little ones: ✋ and 🙌 labels on V and X. */
    val hands: Boolean get() = d < 3.4

    fun next() {
        val o = makeOrder()
        o.limit *= timeScale        // Relaxed timing: the traveller walks 1.5× slower
        order = o
        carved = if (o.kind == MMKind.fix) o.faulty else if (o.kind == MMKind.read) o.answer.toList() else emptyList()
        stage = Stage.carving
        picked = null; oldWay = false
        roundNo += 1
        deadline = null
        // The traveller waits at the far end of the road until the order has been said.
        val round = roundNo
        forumAfter(this, 0.3, { it.roundNo }) { m ->
            m.sayOrder {
                if (m.roundNo == round && m.phase == Phase.playing) m.startClock()
            }
        }
    }

    private fun startClock() {
        if (!(order.limit > 0 && (stage == Stage.carving || stage == Stage.hint) && deadline == null)) return
        deadline = Main.now() + order.limit
        forumAfter(this, order.limit, { it.roundNo }) { m ->
            if (m.stage == Stage.carving || m.stage == Stage.hint) m.timeUp()
        }
    }

    fun sayOrder(done: (() -> Unit)? = null) {
        val o = order
        when (o.kind) {
            MMKind.carve -> {
                val y = o.year
                if (y != null) LibraryVoice.say("Carve the year ${o.n}. ${y.second}.", then = done)
                else LibraryVoice.say(if (o.n == 1) "Carve one mile!" else "Carve ${o.n} miles!", then = done)
            }
            MMKind.read -> LibraryVoice.say(if (o.year != null) "What year does this stone say?" else "How many miles does this stone say?", then = done)
            MMKind.fix -> LibraryVoice.say("This stone should say ${o.n}. One letter is wrong. Tap it, then tap the right letter!", then = done)
            MMKind.sum -> LibraryVoice.say("Add the two stones. Carve the total!", then = done)
        }
    }

    private fun makeOrder(): MMOrder {
        val r = tier(listOf(1.0, 2.2, 3.4, 5.0, 6.8))
        val letters = mmSymbols.take(if (d < 5) 3 else if (d < 6.8) 5 else 7).map { it.first }
        var n: Int
        var year: Pair<String, String>? = null
        when (r) {
            0 -> n = listOf(2, 3, 5, 6, 7, 8, 10, 11, 12, 15, 16, 20).random()
            1 -> n = listOf(4, 9, 14, 19, 4, 9).random()
            2 -> n = (10..rampInt(29, 39, from = 3.4, to = 5.0)).random()
            3 -> n = (40..rampInt(60, 100, from = 5.0, to = 6.5)).random()
            else -> {
                if (chance(0.5, from = 7.5, to = 10.0)) {
                    n = (1000..2025).random()
                    year = "🏛️" to "A cornerstone for a new building"
                } else if (Random.nextDouble() < 0.12) {
                    n = java.time.LocalDate.now().year
                    year = "🎂" to "This year — now!"
                } else {
                    val y = mmYears.random()
                    n = y.first; year = y.second to y.third
                }
            }
        }
        if (n == order.n && year == null) n = if (n == 2) 3 else n - 1      // never the same number twice running
        val rush = ramp(35.0, 12.0, from = 4.5, to = 10.0)
        val dots = n <= 20 && !chance(1.0, from = 2.4, to = 3.6)
        val live = !chance(1.0, from = 3.6, to = 6.0)

        // Add (top): two stones, carve the total.
        if (chance(0.35, from = 7.4, to = 9.0)) {
            val total = (12..rampInt(60, 150, from = 7.4, to = 10.0)).random()
            val a = (4..(total - 4)).random()
            val limit = if (d >= 8.4) rush + 6 + romanStandard(total).length * 0.8 else 0.0
            return MMOrder(kind = MMKind.sum, n = total, limit = limit, sum = a to (total - a))
        }
        // Fix the apprentice's stone.
        if (romanStandard(n).length >= 2 && chance(0.3, from = 3.6, to = 5.0)) {
            val fp = MMGen.fix(n, letters)
            if (fp != null) {
                val limit = if (d >= 5.5) rush else 0.0
                return MMOrder(kind = MMKind.fix, n = n, year = year, live = live, limit = limit, faulty = fp.first, wrongAt = fp.second)
            }
        }
        // Read a finished stone.
        if (Random.nextDouble() < 0.3) {
            val limit = if (d >= 4.5 && (year == null || d >= 7.6)) rush * 0.7 else 0.0
            return MMOrder(kind = MMKind.read, n = n, year = year, dots = false, limit = limit,
                choices = MMGen.readChoices(n, rampInt(2, 4, to = 3.5), far = d < 2.2 && n < 21, year = year != null))
        }
        val limit = if (d >= 4.5 && (year == null || d >= 7.6)) rush + romanStandard(n).length * 0.8 else 0.0
        return MMOrder(kind = MMKind.carve, n = n, year = year, dots = dots, live = live, limit = limit)
    }

    /** Letters on the bench: everything this difficulty uses (never just the ones this answer needs). */
    val benchLetters: List<Pair<Char, Int>>
        get() {
            val rank = if (d < 5) 3 else if (d < 6.8) 5 else 7
            val need = (order.answer + String(order.faulty.toCharArray())).mapNotNull { c ->
                mmSymbols.indexOfFirst { it.first == c }.takeIf { it >= 0 }
            }.maxOrNull() ?: 0
            return mmSymbols.take(max(rank, need + 1))
        }

    // Input — taps and the bot both come through here.
    val accepting: Boolean get() = phase == Phase.playing && (stage == Stage.carving || stage == Stage.hint)

    fun carve(c: Char) {
        if (!accepting) return
        if (order.kind == MMKind.fix) {
            val p = picked ?: return
            carved = carved.toMutableList().also { it[p] = c }
            strikes += 1
            Sfx.play(SfxKind.thud, 0.7f)
            if (c == order.answer[p]) win() else fail("Out of hearts!")
            return
        }
        if (order.kind == MMKind.read || carved.size >= 16) return
        stage = Stage.carving
        carved = carved + c
        strikes += 1
        Sfx.play(SfxKind.thud, 0.7f)
        Haptics.tap(0.55)
    }

    fun undo() {
        if (!(accepting && (order.kind == MMKind.carve || order.kind == MMKind.sum) && carved.isNotEmpty())) return
        stage = Stage.carving
        carved = carved.dropLast(1)
        Sfx.play(SfxKind.whoosh, 0.5f)
        Haptics.light()
    }

    fun done() {
        if (!(accepting && (order.kind == MMKind.carve || order.kind == MMKind.sum) && carved.isNotEmpty())) return
        val s = String(carved.toCharArray())
        if (s == order.answer) {
            win()
        } else if (romanAccepted(order.n).contains(s)) {
            // IIII for 4: how Romans often really carved it — right, with today's form shown.
            oldWay = true
            win()
        } else if (value == order.n) {
            // Right amount, but not the way we carve it (VV for 10, IIX for 8): no heart, just a nudge.
            stage = Stage.hint
            LibraryVoice.say("That makes ${order.n}, but we carve it ${mmSay(order.answer)}.")
            Sfx.play(SfxKind.tick)
            Haptics.light()
        } else {
            fail("Out of hearts!")
        }
    }

    /** Reading: tap a number. */
    fun pick(v: Int) {
        if (!(accepting && order.kind == MMKind.read)) return
        picked = v
        if (v == order.n) win() else fail("Out of hearts!")
    }

    /** Fixing: tap a letter on the stone. */
    fun tapLetter(i: Int) {
        if (!(accepting && order.kind == MMKind.fix && picked == null)) return
        if (i == order.wrongAt) {
            picked = i
            Sfx.play(SfxKind.pop, 0.6f)
            Haptics.light()
        } else {
            picked = i
            fail("Out of hearts!")
        }
    }

    private fun win() {
        stage = Stage.right
        deadline = null
        if (order.kind != MMKind.read) carved = if (oldWay) carved else order.answer.toList()
        hit(1 + order.answer.length / 3 + (if (order.kind == MMKind.sum) 1 else 0))
        Sfx.play(SfxKind.coin)
        if (oldWay) {
            LibraryVoice.say("Gratias! Romans often carved it that way. Today we write ${mmSay(order.answer)}.")
        } else {
            LibraryVoice.say(if (order.kind == MMKind.read) "Yes! ${order.n}. Gratias!" else "Gratias!")
        }
        forumAfter(this, if (oldWay) 3.2 else 1.9, { it.roundNo }) { it.next() }
    }

    private fun timeUp() = fail("The traveler walked on!")

    private fun fail(reason: String) {
        stage = Stage.wrong
        deadline = null
        val last = miss(reason = reason, delay = 3.2)
        LibraryVoice.say("${order.n} is ${mmSay(order.answer)}")
        if (!last) forumAfter(this, 3.4, { it.roundNo }) { it.next() }
    }

    /** One decision per stone (not per tap): a wrong stone makes exactly ONE slip. */
    private var botFor = -1
    private var botGood = true
    private var botSlipAt = 0
    private var botSlipTap = false

    override fun botAct(correct: Boolean) {
        if (!accepting) return
        val ans = order.answer.toList()
        val letters = benchLetters.map { it.first }
        if (botFor != roundNo) {
            botFor = roundNo; botGood = correct
            botSlipAt = (0..ans.size).random()
            botSlipTap = Random.nextBoolean()
        }
        when (order.kind) {
            MMKind.read -> pick(if (botGood) order.n else order.choices.filter { it != order.n }.random())
            MMKind.fix -> {
                val p = picked
                if (p != null) {
                    carve(if (botGood) ans[p] else (letters.filter { it != ans[p] && it != order.faulty[p] }.randomOrNull() ?: 'I'))
                } else {
                    val others = order.faulty.indices.filter { it != order.wrongAt }
                    tapLetter(if (botGood || !botSlipTap || others.isEmpty()) order.wrongAt else others.random())
                }
            }
            MMKind.carve, MMKind.sum -> {
                val onTrack = ans.take(carved.size) == carved
                if (onTrack && carved.size < ans.size && (botGood || carved.size < botSlipAt)) {
                    carve(ans[carved.size])
                } else if (onTrack && botGood) {
                    done()
                } else if (onTrack) {
                    val n = order.n
                    val ok = romanAccepted(n)
                    val slips = letters.filter { c ->
                        val s = carved + c
                        (carved.size >= ans.size || c != ans[carved.size]) && romanValue(s) != n && !ok.contains(String(s.toCharArray()))
                    }
                    carve(slips.randomOrNull() ?: 'I')
                } else {
                    if (botGood) undo() else done()
                }
            }
        }
    }
}

// MARK: View

@Composable
fun MilestoneMasonView(onClose: () -> Unit) {
    val model = remember { MasonModel() }
    ArcadeShell(model, GameID.milestone.spec!!, accent = Lu.coral,
        onClose = { LibraryVoice.stop(); onClose() },
        backdrop = { MMRoadScene() }) {
        MMPlay(model)
    }
    DisposableEffect(Unit) { onDispose { LibraryVoice.stop() } }
}

@Composable
private fun MMPlay(model: MasonModel) {
    Column(Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        HUDSpace(58f)
        key(model.roundNo) { MMOrderBubble(model) }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            MMYard(model, maxWidth.value, maxHeight.value)
        }
        key(model.roundNo) {
            if (model.order.kind == MMKind.read) MMChoices(model) else MMBench(model)
        }
    }
}

@Composable
private fun MMLabel(s: String) = LuText(s, luFont(12f, Heavy).tracking(1.4f), colorHex(0x8a6a3a))

/** The traveller's request: the number (as a counting picture early on), a stone to read, a stone
 *  to fix, two stones to add, or a year and its event. */
@Composable
private fun MMOrderBubble(model: MasonModel) {
    val o = model.order
    var sumRowW by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    Box(Modifier.fillMaxWidth().heightIn(min = 84.dp), contentAlignment = Alignment.Center) {
        ForumBubble(Modifier.fillMaxWidth(), fill = 0xfdf6e3, tailX = 0.82f) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                when (o.kind) {
                    MMKind.read -> Column(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        MMLabel(if (o.year != null) "WHAT YEAR?" else "HOW FAR TO ROME?")
                        LuText(if (o.year != null) "Read the stone!" else "Read the stone — how many miles?",
                            luSerif(22f, FontWeight.Black), colorHex(Lu.inkDark), maxLines = 2, minimumScaleFactor = 0.7f)
                    }
                    MMKind.fix -> Column(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        MMLabel("FIX THE CARVING")
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            LuText("Should say", luFont(16f, Heavy), colorHex(0x5a4a3a), Modifier.alignByBaseline(), maxLines = 1)
                            LuText(if (o.year != null) "AD ${o.n}" else "${o.n}", luSerif(34f, FontWeight.Black), colorHex(Lu.inkDark), Modifier.alignByBaseline(), maxLines = 1)
                        }
                        LuText(if (model.picked == null) "Tap the wrong letter" else "Now tap the right letter",
                            luFont(13f, FontWeight.Bold), colorHex(0x8a2a1a))
                    }
                    MMKind.sum -> Column(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        MMLabel("ADD THE TWO STONES")
                        // (A one-line text keeps its baseline; the sum shrinks to fit, down to 0.7, as iOS.)
                        val measurer = androidx.compose.ui.text.rememberTextMeasurer()
                        Row(Modifier.onSizeChangedPt { sumRowW = it }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            o.sum?.let { s ->
                                val txt = "${romanStandard(s.first)} + ${romanStandard(s.second)}"
                                val full = com.timpsonlyceum.ludus.core.measureTextPt(measurer, txt, luSerif(30f, FontWeight.Black)).width
                                val milesW = com.timpsonlyceum.ludus.core.measureTextPt(measurer, "miles", luFont(16f, Heavy)).width
                                val k = if (sumRowW > 0f) (max(0.7f, min(1f, (sumRowW - milesW - 6) / full))) else 1f
                                LuText(txt, luSerif(30f * k, FontWeight.Black), colorHex(Lu.inkDark), Modifier.alignByBaseline(), maxLines = 1)
                            }
                            LuText("miles", luFont(16f, Heavy), colorHex(0x5a4a3a), Modifier.alignByBaseline(), maxLines = 1)
                        }
                        LuText("Carve the total", luFont(13f, FontWeight.Bold), colorHex(0x6a5a48))
                    }
                    MMKind.carve -> {
                        val y = o.year
                        if (y != null) {
                            LuText(y.first, sysFont(40f))
                            Column(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                MMLabel("CARVE THE YEAR")
                                LuText("AD ${o.n}", luSerif(30f, FontWeight.Black), colorHex(Lu.inkDark))
                                LuText(y.second, luFont(14f, FontWeight.Bold), colorHex(0x5a4a3a), maxLines = 2, minimumScaleFactor = 0.7f)
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                MMLabel("HOW FAR TO ROME?")
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    LuText("${o.n}", luSerif(40f, FontWeight.Black), colorHex(Lu.inkDark), Modifier.alignByBaseline(), maxLines = 1)
                                    LuText(if (o.n == 1) "mile" else "miles", luFont(18f, Heavy), colorHex(0x5a4a3a), Modifier.alignByBaseline(), maxLines = 1)
                                }
                            }
                            if (o.dots) MMCount(o.n, min(o.n, model.value))
                        }
                    }
                }
              }
                LibrarySpeakerButton(size = 44f) { model.sayOrder() }
            }
        }
    }
}

/** A number as a picture you can count: 🙌 for each ten, ✋ for each five, a pebble for each one.
 *  Each lights gold as the carving reaches it. */
@Composable
private fun MMCount(n: Int, lit: Int, compact: Boolean = false) {
    val tens = n / 10
    val fives = (n % 10) / 5
    val ones = n % 5
    val chunks: List<Pair<String?, Int>> = List(tens) { "🙌" to 10 } + List(fives) { "✋" to 5 } + List(ones) { null to 1 }
    var running = 0
    val ends = chunks.map { running += it.second; running }
    val big = if (compact) 22f else (if (chunks.size <= 4) 30f else 24f)
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        chunks.forEachIndexed { i, c ->
            val on = lit >= ends[i]
            val k by animateFloatAsState(if (on) 1.1f else 1f, swiftSpring(0.25, 0.5), label = "count")
            val e = c.first
            val mod = Modifier.graphicsLayer { scaleX = k; scaleY = k }
            if (e != null) {
                Box(mod.drawBehind { drawCircle(colorHex(if (on) Lu.gold else 0xe8dcc0), size.minDimension / 2) }.padding(2.dp),
                    contentAlignment = Alignment.Center) {
                    LuText(e, sysFont(big))
                }
            } else {
                Box(mod.size((big * 0.62f).dp).drawBehind {
                    drawCircle(colorHex(if (on) Lu.gold else 0xb9ad98))
                    drawCircle(colorHex(0x6a5a48), style = Stroke(1.5.dp.toPx()))
                })
            }
        }
    }
}

/** The work yard: the mason, the milestone, and the traveller on the road. */
@Composable
private fun MMYard(model: MasonModel, w: Float, h: Float) {
    val swing = remember { Animatable(-30f) }
    var shakes by remember { mutableIntStateOf(0) }
    LaunchedEffect(model.strikes) {
        if (model.strikes == 0) return@LaunchedEffect
        swing.animateTo(35f, easeIn(0.08))
        delay(20)
        swing.animateTo(-30f, swiftSpring(0.25, 0.5))
    }
    LaunchedEffect(model.stage) {
        if (model.stage == MasonModel.Stage.wrong || model.stage == MasonModel.Stage.hint) shakes += 1
    }
    val stoneH = min(h * 0.94f, 330f)
    val stoneW = min(stoneH * 0.6f, w * 0.5f)
    Box(Modifier.fillMaxSize()) {
        MMTraveller(model, w, h)
        MMStone(model, stoneW, stoneH, Modifier.position(w * 0.5f, h - stoneH / 2).forumShake(shakes, 8f))
        // The mason with his mallet, left of the stone.
        val masonMood = when (model.stage) {
            MasonModel.Stage.right -> ForumMood.cheer
            MasonModel.Stage.wrong -> ForumMood.oops
            MasonModel.Stage.hint -> ForumMood.think
            MasonModel.Stage.carving -> if (model.order.kind == MMKind.fix || model.order.kind == MMKind.read) ForumMood.think else ForumMood.idle
        }
        Box(Modifier.position(w * 0.5f - stoneW / 2 - 34, h - 72).size(112.dp, 140.dp)) {
            ForumPerson(mood = masonMood, hat = ForumHat.cap, tunic = 0x6f8f4e, skin = 0xe6b48a, size = 140f, beard = true, lookX = 1f)
            // The mallet's 30×44 frame sits at the top-trailing corner, offset (16, 54); it turns
            // about its bottom-leading corner.
            PtCanvas(Modifier.padding(start = (112 - 30 + 16).dp, top = 54.dp).size(30.dp, 44.dp).graphicsLayer {
                rotationZ = swing.value
                transformOrigin = TransformOrigin(0f, 1f)
            }) {
                drawRoundRect(colorHex(0x7a4a26), Offset(2f, 10f), Size(6f, 34f), CornerRadius(3f))
                drawRoundRect(colorHex(0x9a6a3a), Offset(-8f, -2f), Size(26f, 16f), CornerRadius(4f))
            }
        }
    }
}

/** The traveller: walks up the road while there's a rush, otherwise waits by the stone. */
@Composable
private fun MMTraveller(model: MasonModel, w: Float, h: Float) {
    val mood = if (model.stage == MasonModel.Stage.right) ForumMood.cheer else if (model.stage == MasonModel.Stage.wrong) ForumMood.oops else ForumMood.talk
    val near = Offset(w * 0.5f + min(h * 0.94f, 330f) * 0.3f + 40, h - 72)
    val far = Offset(w * 0.86f, h * 0.08f)
    val time = rememberGameTime(model.phase, moving = model.deadline != null, fps = 20.0)
    val hop by animateFloatAsState(if (model.stage == MasonModel.Stage.right && !LudusMotion.reduced) -10f else 0f,
        swiftSpring(0.3, 0.4), label = "hop")
    fun t(): Float {
        if (model.order.limit <= 0) return 1f
        val dl = model.deadline
            ?: return if (model.stage == MasonModel.Stage.carving || model.stage == MasonModel.Stage.hint) 0f else 1f
        return (1 - max(0.0, dl - time.value.coerceAtLeast(Main.now() - 0.1)) / model.order.limit).toFloat().coerceIn(0f, 1f)
    }
    ForumPerson(
        Modifier
            .layerPosition {
                val tt = t()
                Offset(far.x + (near.x - far.x) * tt, far.y + (near.y - far.y) * tt + hop)
            }
            .graphicsLayer {
                val tt = t()
                val step = if (model.deadline != null) sin(time.value * 9).toFloat() else 0f
                val s = 0.45f + 0.55f * tt
                scaleX = s; scaleY = s
                rotationZ = step * 4
                translationY = abs(step) * -3 * density
                alpha = if (model.phase == ArcadeModel.Phase.playing) 1f else 0f
            },
        mood = mood,
        hat = if (model.order.year == null) ForumHat.hood else ForumHat.laurel,
        tunic = if (model.order.year == null) 0x4f7fb0 else 0xf2ead8,
        skin = 0xd9a27a, size = 140f, lookX = -1f,
    )
}

/** The milestone: a stone column on a plinth with ROMA … M·P around the carving (or ANNO …
 *  DOMINI on a year stone). Letters are cut dark, then painted red when the stone is right. */
@Composable
private fun MMStone(model: MasonModel, width: Float, height: Float, modifier: Modifier) {
    val o = model.order
    val showAnswer = model.stage == MasonModel.Stage.wrong
    val text = if (showAnswer) o.answer else String(model.carved.toCharArray())
    val painted = model.stage == MasonModel.Stage.right || showAnswer
    val fontSize = min(width * 0.36f, (width * 0.9f) / max(3, text.length) * 1.55f)
    Box(modifier.size((width * 1.2f).dp, height.dp), contentAlignment = Alignment.Center) {
        PtCanvas(Modifier.fillMaxSize()) { sz ->
            val cx = sz.width / 2
            val cy = sz.height / 2
            // Plinth.
            val py = cy + height * 0.45f
            drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xb7ae9c), colorHex(0x8e8574)), py - height * 0.05f, py + height * 0.05f),
                Offset(cx - width * 0.59f, py - height * 0.05f), Size(width * 1.18f, height * 0.1f), CornerRadius(6f))
            // Column, shaded round.
            val colY = cy - height * 0.04f
            drawRoundRect(Brush.horizontalGradient(listOf(colorHex(0xa59d8c), colorHex(0xe9e2d2), colorHex(0xd6cdb9), colorHex(0x948b7a)),
                cx - width / 2, cx + width / 2),
                Offset(cx - width / 2, colY - height * 0.45f), Size(width, height * 0.9f), CornerRadius(width * 0.16f))
            // Weathering speckles.
            for (i in 0 until 14) {
                val d = (3 + (i * 7) % 5).toFloat()
                drawCircle(colorHex(0x7d7566).opacity(0.25f), d / 2,
                    Offset(cx + width * (((i * 37) % 80) / 100f - 0.4f), cy + height * (((i * 53) % 84) / 100f - 0.46f)))
            }
        }
        Column(Modifier.graphicsLayer { translationY = -height * 0.03f * density },
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy((height * 0.02f).dp)) {
            LuText(if (o.year == null) "ROMA" else "ANNO", luSerif(width * 0.17f, FontWeight.Black).tracking(3f), colorHex(0x6a6153))
            Box(Modifier.size((width * 0.7f).dp, 2.dp).drawBehind { drawRect(colorHex(0x8a8170)) })
            Box(Modifier.height((height * 0.3f).dp), contentAlignment = Alignment.Center) {
                if (text.isEmpty()) LuText("?", luSerif(width * 0.3f, FontWeight.Black), colorHex(0x8a8170).opacity(0.5f))
                key(model.roundNo) {
                    MMCarving(
                        text, painted, if (o.kind == MMKind.fix) fontSize * 0.82f else fontSize,
                        tappable = o.kind == MMKind.fix && model.stage == MasonModel.Stage.carving && model.picked == null,
                        marked = if (o.kind == MMKind.fix && model.stage != MasonModel.Stage.right) (if (showAnswer) o.wrongAt else model.picked) else null,
                        markGood = showAnswer,
                        cutIn = o.kind == MMKind.carve || o.kind == MMKind.sum,
                        modifier = Modifier.width((width * 0.94f).dp),
                    ) { model.tapLetter(it) }
                }
            }
            Box(Modifier.size((width * 0.7f).dp, 2.dp).drawBehind { drawRect(colorHex(0x8a8170)) })
            LuText(if (o.year == null) "M · P" else "DOMINI", luSerif(width * 0.13f, FontWeight.Black).tracking(2f), colorHex(0x6a6153))
            Box(Modifier.widthIn(max = (width * 0.92f).dp).height((height * 0.13f).dp), contentAlignment = Alignment.Center) {
                MMReadout(model, width)
            }
        }
    }
}

/** Under the carving: what it's worth (early levels), a gentle hint, or how the answer adds up. */
@Composable
private fun MMReadout(model: MasonModel, width: Float) {
    val o = model.order
    when (model.stage) {
        MasonModel.Stage.wrong -> {
            val parts = romanParts(o.n)
            val st = luFont(width * 0.085f, Heavy)
            val c = colorHex(0x8a2a1a)
            // (SwiftUI lets the two lines overflow the read-out's frame rather than shrink them.)
            Column(Modifier.wrapContentHeight(unbounded = true).padding(horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (parts.size > 1) {
                    LuText(parts.joinToString(" + ") { it.first }, st, c, maxLines = 1, minimumScaleFactor = 0.6f)
                    LuText(parts.joinToString("+") { "${it.second}" } + " = ${o.n}", st, c, maxLines = 1, minimumScaleFactor = 0.6f)
                } else {
                    LuText("${parts.firstOrNull()?.first ?: ""} = ${o.n}", st, c, maxLines = 1, minimumScaleFactor = 0.6f)
                }
            }
        }
        MasonModel.Stage.hint ->
            LuText("That makes ${o.n} — but we carve it ${o.answer}", luFont(width * 0.085f, Heavy), colorHex(0x8a2a1a),
                Modifier.padding(horizontal = 8.dp), maxLines = 2, minimumScaleFactor = 0.7f, align = TextAlign.Center)
        MasonModel.Stage.right ->
            if (model.oldWay) {
                LuText("✓ Romans often wrote ${String(model.carved.toCharArray())} — today: ${o.answer}", luFont(width * 0.08f, Heavy),
                    colorHex(0x3f7a3a), Modifier.padding(horizontal = 8.dp), maxLines = 2, minimumScaleFactor = 0.7f, align = TextAlign.Center)
            } else {
                LuText("✓ ${o.n}", luFont(width * 0.14f, Heavy), colorHex(0x3f7a3a))
            }
        MasonModel.Stage.carving -> when (o.kind) {
            MMKind.carve, MMKind.sum -> if (o.live && model.carved.isNotEmpty()) {
                LuText("= ${model.value}", luFont(width * 0.14f, Heavy), colorHex(if (model.value == o.n) 0x3f7a3a else 0x5a5246))
            }
            MMKind.fix -> if (o.live) LuText("says ${romanValue(o.faulty)}?", luFont(width * 0.11f, Heavy), colorHex(0x8a2a1a))
            MMKind.read -> {}
        }
    }
}

/** The cut letters: each pops in with a puff of chips; dark when cut, red when painted. On a fix
 *  stone they're tappable, and the chosen (or, after a miss, the really wrong) one is ringed. */
@Composable
private fun MMCarving(
    text: String, painted: Boolean, fontSize: Float, tappable: Boolean, marked: Int?, markGood: Boolean, cutIn: Boolean,
    modifier: Modifier, onTap: (Int) -> Unit,
) {
    Row(modifier, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        text.forEachIndexed { i, c ->
            key(i) {
                val isMarked = marked == i
                Box(
                    Modifier
                        .answerMark(if (isMarked && markGood) AnswerVerdict.right else null, 20.dp)
                        .drawBehind {
                            if (!(tappable || isMarked)) return@drawBehind
                            val k = density
                            val lw = (if (isMarked) 3.5f else 1.2f) * k
                            drawRoundRect(colorHex(if (isMarked) (if (markGood) 0x3f7a3a else Lu.coral) else 0x8a8170),
                                cornerRadius = CornerRadius(6 * k),
                                style = Stroke(lw, pathEffect = if (isMarked) null else PathEffect.dashPathEffect(floatArrayOf(4 * k, 3 * k))))
                        }
                        .semantics { contentDescription = "Letter $c" }
                        .then(if (tappable) Modifier.tap { onTap(i) } else Modifier)
                        .padding(horizontal = if (tappable) 1.dp else 0.dp),
                ) {
                    MMLetter(c, painted, fontSize, cutIn)
                }
            }
        }
    }
}

@Composable
private fun MMLetter(c: Char, painted: Boolean, size: Float, cutIn: Boolean) {
    val cut = remember { Animatable(if (cutIn) 0f else 1f) }
    LaunchedEffect(Unit) { if (cutIn) cut.animateTo(1f, swiftSpring(0.25, 0.55)) }
    val ink by animateColorAsState(colorHex(if (painted) 0xb3261e else 0x4a443a), easeOut(0.4), label = "paint")
    val reduced = LudusMotion.reduced
    Box(Modifier.graphicsLayer {
        val k = cut.value
        val s = 1.6f + (1f - 1.6f) * k
        scaleX = s; scaleY = s
        alpha = (0.2f + 0.8f * k).coerceIn(0f, 1f)
    }, contentAlignment = Alignment.Center) {
        LuText(c.toString(), luSerif(size, FontWeight.Black), Color.White.opacity(0.55f), Modifier.graphicsLayer {
            translationX = 1 * density; translationY = 1.5f * density
        })
        LuText(c.toString(), luSerif(size, FontWeight.Black), ink)
        // Chips flying off the chisel.
        if (cutIn && !reduced) {
            PtCanvas(Modifier.size(4.dp)) {
                val k = cut.value
                if (k >= 1f) return@PtCanvas
                for (j in 0 until 5) {
                    val a = j / 5.0 * 2 * PI + 0.4
                    drawCircle(colorHex(0xd8d0bf).opacity((1 - k).coerceIn(0f, 1f)), 2f,
                        Offset(2f + cos(a).toFloat() * size * 0.6f * k, 2f + sin(a).toFloat() * size * 0.6f * k))
                }
            }
        }
    }
}

/** Reading rounds: the numbers to choose from (with a counting picture for little ones). */
@Composable
private fun MMChoices(model: MasonModel) {
    val o = model.order
    val pics = model.hands && o.choices.all { it <= 20 }
    fun verdict(v: Int): AnswerVerdict? = when {
        (model.stage == MasonModel.Stage.right || model.stage == MasonModel.Stage.wrong) && v == model.order.n -> AnswerVerdict.right
        model.stage == MasonModel.Stage.wrong && v == model.picked -> AnswerVerdict.wrong
        else -> null
    }
    fun fill(v: Int): Int = when {
        (model.stage == MasonModel.Stage.right || model.stage == MasonModel.Stage.wrong) && v == o.n -> 0xa8d8a0
        model.stage == MasonModel.Stage.wrong && v == model.picked -> 0xf0a090
        else -> 0xefe8d8
    }
    Row(Modifier.fillMaxWidth().mmWoodPanel().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (v in o.choices) {
            Box(
                Modifier
                    .weight(1f)
                    .mmPress(if (o.year != null) "A D $v" else "$v", enabled = model.stage == MasonModel.Stage.carving) { model.pick(v) }
                    .testTag("mm.choice.$v")
                    .answerMark(verdict(v), 24.dp)
                    .heightIn(min = (if (pics) 96 else 70).dp)
                    .mmStoneTile()
                    .drawBehind { drawRoundRect(colorHex(fill(v)), cornerRadius = CornerRadius(14 * density)) }
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LuText(if (o.year != null) "AD $v" else "$v", luSerif(if (o.year != null) 22f else 32f, FontWeight.Black),
                        colorHex(0x3a342a), maxLines = 1, minimumScaleFactor = 0.7f)
                    if (pics) MMCount(v, 0, compact = true)
                }
            }
        }
    }
}

/** The mason's bench: stone letters to carve, undo, and the DONE strike. On a fix stone only the
 *  letters (to put in the chosen gap). */
@Composable
private fun MMBench(model: MasonModel) {
    val syms = model.benchLetters
    val busy = model.stage == MasonModel.Stage.right || model.stage == MasonModel.Stage.wrong
    val fix = model.order.kind == MMKind.fix
    val waiting = fix && model.picked == null
    val enabled = !(busy || waiting)
    Column(Modifier.fillMaxWidth().mmWoodPanel().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().graphicsLayer { alpha = if (waiting) 0.45f else 1f }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (s in syms) {
                Box(
                    Modifier.weight(1f)
                        .mmPress("Letter ${s.first}, ${s.second}", enabled) { model.carve(s.first) }
                        .testTag("mm.letter.${s.first}")
                        .heightIn(min = 64.dp)
                        .mmStoneTile(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        LuText(s.first.toString(), luSerif(if (syms.size > 5) 28f else 34f, FontWeight.Black), colorHex(0x3a342a))
                        if (model.hands && s.second == 5) {
                            LuText("✋ 5", luFont(13f, Heavy), colorHex(0x6a6153))
                        } else if (model.hands && s.second == 10) {
                            LuText("🙌 10", luFont(13f, Heavy), colorHex(0x6a6153))
                        } else if (model.order.live || model.d < 5) {
                            LuText("${s.second}", luFont(13f, Heavy), colorHex(0x6a6153))
                        }
                    }
                }
            }
        }
        if (fix) {
            Box(Modifier.fillMaxWidth().heightIn(min = 54.dp), contentAlignment = Alignment.Center) {
                LuText(if (waiting) "Tap the wrong letter on the stone" else "Which letter should it be?", luFont(16f, Heavy), colorHex(Lu.ink))
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .graphicsLayer { alpha = if (model.carved.isEmpty()) 0.45f else 1f }
                        .mmPress("Undo", enabled) { model.undo() }
                        .testTag("mm.undo")
                        .size(76.dp, 54.dp)
                        .drawBehind {
                            val k = density
                            drawRoundRect(colorHex(0x6a5240), cornerRadius = CornerRadius(16 * k))
                            drawRoundRect(colorHex(0x3a2a1a), Offset(k, k), Size(size.width - 2 * k, size.height - 2 * k), CornerRadius(15 * k), style = Stroke(2 * k))
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Symbol("delete.left.fill", 22f, colorHex(Lu.ink), weight = FontWeight.Bold)
                }
                Box(
                    Modifier
                        .weight(1f)
                        .graphicsLayer { alpha = if (model.carved.isEmpty()) 0.5f else 1f }
                        .mmPress("Done!", enabled) { model.done() }
                        .testTag("mm.done")
                        .heightIn(min = 54.dp)
                        .drawBehind {
                            val k = density
                            drawRoundRect(Brush.verticalGradient(listOf(colorHex(Lu.gold), colorHex(Lu.tangerine))), cornerRadius = CornerRadius(16 * k))
                            drawRoundRect(colorHex(0xb96b1e), Offset(k, k), Size(size.width - 2 * k, size.height - 2 * k), CornerRadius(15 * k), style = Stroke(2 * k))
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        LuText("🔨", sysFont(24f))
                        LuText("Done!", luSerif(22f, FontWeight.Black), colorHex(0x3a2708))
                    }
                }
            }
        }
    }
}

/** The wooden bench / choices panel (rounded 20, gradient, dark rim, soft drop shadow). */
private fun Modifier.mmWoodPanel(): Modifier = this
    .dropShadow(RoundedCornerShape(20.dp), Color.Black.opacity(0.35f), 8.dp, 0.dp, 4.dp)
    .drawBehind {
        val k = density
        drawRoundRect(Brush.verticalGradient(listOf(colorHex(0x8a5a34), colorHex(0x6a4224))), cornerRadius = CornerRadius(20 * k))
        drawRoundRect(colorHex(0x4a2c16), Offset(1.5f * k, 1.5f * k), Size(size.width - 3 * k, size.height - 3 * k), CornerRadius(18.5f * k), style = Stroke(3 * k))
    }

/** `MMStoneTile`: a pale stone key with a hard shadow 3 below. */
private fun Modifier.mmStoneTile(): Modifier = drawBehind {
    val k = density
    val r = CornerRadius(12 * k)
    drawRoundRect(Color.Black.opacity(0.3f), Offset(0f, 3 * k), size, r)
    drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xefe8d8), colorHex(0xc9bfa9))), cornerRadius = r)
    drawRoundRect(colorHex(0x8a8170), Offset(k, k), Size(size.width - 2 * k, size.height - 2 * k), CornerRadius(11 * k), style = Stroke(2 * k))
}

/** `MMPress`: sinks to 0.92 and 2 pt down while held. */
private fun Modifier.mmPress(label: String?, enabled: Boolean = true, onClick: () -> Unit): Modifier = forumPress(label, enabled, onClick)

// MARK: Backdrop

/** The Via Appia at morning: sky, hills with cypresses, Rome on the horizon, a paved road. */
@Composable
private fun MMRoadScene() {
    PtCanvas(Modifier.fillMaxSize()) { sz ->
        val w = sz.width
        val h = sz.height
        val horizon = h * 0.36f
        drawRect(Brush.verticalGradient(listOf(colorHex(0x6fb2e6), colorHex(0xbfe0f2), colorHex(0xf6dfb0)), 0f, h * 0.4f), Offset.Zero, sz)
        val sun = Offset(w * 0.18f, h * 0.13f)
        val sr = w * 0.11f
        drawCircle(Brush.radialGradient(0f to colorHex(0xffe08a).opacity(0.9f), sr / (sr + 30) to colorHex(0xffe08a).opacity(0.55f),
            1f to colorHex(0xffe08a).opacity(0f), center = sun, radius = sr + 30), sr + 30, sun)
        drawCircle(colorHex(0xfff3c4), sr, sun)
        // Far hills.
        drawOval(colorHex(0x9cbf7a), Offset(w * 0.2f - w * 0.55f, horizon + h * 0.02f - h * 0.08f), Size(w * 1.1f, h * 0.16f))
        drawOval(colorHex(0x8db46c), Offset(w * 0.95f - w * 0.5f, horizon + h * 0.02f - h * 0.065f), Size(w * 1.0f, h * 0.13f))
        // Rome on the horizon: a dome, a temple, walls.
        val rc = Offset(w * 0.5f, horizon - h * 0.005f)
        drawRect(colorHex(0xd9c9a8), Offset(rc.x - w * 0.15f, rc.y - h * 0.0125f), Size(w * 0.3f, h * 0.025f))
        drawPath(forumDome(Rect(Offset(rc.x - w * 0.06f, rc.y - h * 0.025f), w * 0.04f).let {
            Rect(it.left, it.center.y - h * 0.015f, it.right, it.center.y + h * 0.015f)
        }), colorHex(0xe8dcc0))
        drawPath(forumTriangle(Rect(rc.x + w * 0.06f - w * 0.045f, rc.y - h * 0.035f - h * 0.009f, rc.x + w * 0.06f + w * 0.045f, rc.y - h * 0.035f + h * 0.009f)),
            colorHex(0xe8dcc0))
        for (i in 0 until 4) {
            val x = rc.x + w * (0.03f + 0.02f * i)
            drawRect(colorHex(0xefe5cc), Offset(x - w * 0.004f, rc.y - h * 0.015f - h * 0.011f), Size(w * 0.008f, h * 0.022f))
        }
        // Fields.
        drawRect(Brush.verticalGradient(listOf(colorHex(0x86b25e), colorHex(0x5f8f3e)), horizon, h), Offset(0f, horizon), Size(w, h - horizon))
        // The road, paved in big stones, narrowing to Rome.
        val road = Path().apply {
            moveTo(w / 2 - w * 0.015f, horizon)
            lineTo(w / 2 + w * 0.015f, horizon)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(road, Brush.verticalGradient(listOf(colorHex(0xb8ae98), colorHex(0x8f8572)), horizon, h))
        val joints = Path().apply {
            for (k in 1 until 14) {
                val t = (k / 14f).pow(2)
                val y = horizon + (h - horizon) * t
                val half = w * (0.015f + 0.485f * t)
                moveTo(w / 2 - half, y)
                lineTo(w / 2 + half, y)
            }
        }
        drawPath(joints, colorHex(0x6f6656).opacity(0.5f), style = Stroke(1.5f))
        // Cypresses along the road.
        for (i in 0 until 6) {
            val t = i / 6f
            val side = if (i % 2 == 0) -1f else 1f
            val y = horizon + (h - horizon) * (0.04f + t * t * 0.5f)
            val s = 0.25f + t * 1.4f
            val cx = w * 0.5f + side * (w * 0.06f + w * 0.5f * t)
            val cy = y - 30 * s
            drawOval(colorHex(0x2f5a2a), Offset(cx - 9 * s, cy - 35 * s), Size(18 * s, 70 * s))
        }
    }
}

/** Fills the width and reports it in points (the space a row may fill). */
private fun Modifier.onSizeChangedPt(set: (Float) -> Unit): Modifier = composed {
    val d = androidx.compose.ui.platform.LocalDensity.current.density
    this.fillMaxWidth().onSizeChanged { set(it.width / d) }
}
