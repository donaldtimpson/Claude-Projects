package com.timpsonlyceum.ludus.games.temple

import com.timpsonlyceum.ludus.core.botPick
import com.timpsonlyceum.ludus.core.LudusDice
import com.timpsonlyceum.ludus.core.dicePick
import com.timpsonlyceum.ludus.core.diceShuffled
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.core.GameSpec
import com.timpsonlyceum.ludus.core.Haptics
import com.timpsonlyceum.ludus.core.Heavy
import com.timpsonlyceum.ludus.core.LibraryVoice
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.core.PtCanvas
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.SfxKind
import com.timpsonlyceum.ludus.core.Symbol
import com.timpsonlyceum.ludus.core.answerMark
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.drawSymbolIn
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.measureTextPt
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.pressDip
import com.timpsonlyceum.ludus.core.rememberGameTime
import com.timpsonlyceum.ludus.core.rounded
import com.timpsonlyceum.ludus.core.shadow
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.symbolBox
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.HUDSpace
import com.timpsonlyceum.ludus.kit.LocalLudusHUDOnTop
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin
import kotlin.random.Random

// MARK: - Libra  (Number Crunchers · the balance — first algebra)  — TempleLibraView.swift
//
// In the temple treasury hangs a great bronze balance (libra — Latin for "scales"). It is LIVE: the
// beam swings on a spring to follow whatever is on the pans, so lifting a single weight tips it.
//
//   • Gradus I: apples on both pans — drag apples from the basket until the beam is level
//     (pictures, counting-size, no symbols). Too many tips it the other way: that's the miss.
//   • A mystery sack ("?", later "x") sits on a pan with apples, then bronze weights. The child
//     solves for it by doing the SAME move to both pans: drag 3 off the left, and the beam tips —
//     drag 3 off the right and it springs level again. A move that isn't the same on both sides
//     leaves the beam tipped: that IS the feedback (a miss), and the right moves are then played.
//   • Several identical sacks (3x = 12, 2x + 1 = 9): split BOTH pans into equal groups, keep one.
//   • Sacks on both pans (3x + 2 = x + 10) — always negative-free.
//   • Balloons that LIFT (x − 4 = 9): pop one (that pan gets 4 heavier) and add 4 to the other.
// When the sack stands alone, the other pan shows its weight and the child names it.
//
// The equation forms on the slate beside the scale as the child works ("x + 3 = 7", then
// "x = 4  −3 both"). Near the top the child writes the starting equation first (picks it from three).
// Every miss rewinds to the last level state and plays a correct move sequence to the answer.
// No clock anywhere: this is a thinking game.
//
// Weights are base ten: bronze 1-cubes and tall 10-bars; tap a 10 to break it into ten ones.
// Difficulty: content kind via `tier`, numbers within every kind off `d`. LUDUS_SELFCHECK brute-checks
// the generator: every equation balances, has one positive whole solution, and the move planner
// reaches it with legal moves.
//
// The live scene (beam, chains, pans, pieces, needle, tray, falling pieces, the handful) is ONE
// canvas redrawn by the play clock, as SwiftUI redraws it per GameClock tick.

// MARK: Content

private sealed class LbK {
    data object sack : LbK()
    data object one : LbK()
    data object ten : LbK()
    data object apple : LbK()
    data class balloon(val n: Int) : LbK()
}

private data class LbItem(val id: Int, val k: LbK)

/** A pan as algebra: `s` sacks plus a constant `c` (weights; negative = a balloon's lift). */
private data class LbPan(val s: Int, val c: Int) {
    operator fun plus(b: LbPan) = LbPan(s + b.s, c + b.c)
    operator fun minus(b: LbPan) = LbPan(s - b.s, c - b.c)
    fun w(x: Int): Int = s * x + c
    override fun toString() = "LbPan(s: $s, c: $c)"
    companion object { val zero = LbPan(0, 0) }
}

private fun panState(items: List<LbItem>): LbPan {
    var s = 0
    var c = 0
    for (it in items) when (val k = it.k) {
        LbK.sack -> s += 1
        LbK.one, LbK.apple -> c += 1
        LbK.ten -> c += 10
        is LbK.balloon -> c -= k.n
    }
    return LbPan(s, c)
}

/** What a pan in state `p` looks like, piece by piece (sacks, then tens and ones, or one balloon). */
private fun canonicalKinds(p: LbPan, apples: Boolean): List<LbK> {
    val k = ArrayList<LbK>()
    repeat(max(0, p.s)) { k.add(LbK.sack) }
    if (apples) repeat(max(0, p.c)) { k.add(LbK.apple) }
    else if (p.c >= 0) { repeat(p.c / 10) { k.add(LbK.ten) }; repeat(p.c % 10) { k.add(LbK.one) } }
    else k.add(LbK.balloon(-p.c))
    return k
}

private data class LRound(
    var kind: Int = 0,
    var x: Int = 1,
    var L: LbPan = LbPan.zero,
    var R: LbPan = LbPan.zero,
    var apples: Boolean = false,   // units are apples (the picture rounds)
    var free: Boolean = false,     // Gradus I: just make it balance (no sack, no rule)
    var tray: Boolean = false,     // a basket / weight rack to ADD from
    var split: Boolean = false,    // the "split into groups" move is offered
    var write: Boolean = false,    // the child picks the starting equation first
    var letter: String = "x",
)

private fun termString(p: LbPan, letter: String): String {
    var t = ""
    if (p.s > 0) t = if (p.s == 1) letter else "${p.s}$letter"
    if (p.c > 0) t += if (t.isEmpty()) "${p.c}" else " + ${p.c}"
    else if (p.c < 0) t += if (t.isEmpty()) "−${-p.c}" else " − ${-p.c}"
    return if (t.isEmpty()) "0" else t
}

private fun eqString(L: LbPan, R: LbPan, letter: String): String = "${termString(L, letter)} = ${termString(R, letter)}"

/** The slate's note for a move, in words a child can't misread: "take 3 off both pans". */
private fun moveTag(d: LbPan, letter: String): String {
    val parts = ArrayList<String>()
    if (d.s != 0) parts.add(if (abs(d.s) == 1) letter else "${abs(d.s)}$letter")
    if (d.c != 0) parts.add("${abs(d.c)}")
    val what = parts.joinToString(" and ")
    return if (d.s < 0 || d.c < 0) "take $what off both pans" else "add $what to both pans"
}

/** The short signed change under a pan while a move is half made ("− 3", "+ 4", "− x"). */
private fun chipTag(d: LbPan, letter: String): String {
    val parts = ArrayList<String>()
    if (d.s != 0) parts.add("${if (d.s > 0) "+" else "−"} ${if (abs(d.s) == 1) letter else "${abs(d.s)}$letter"}")
    if (d.c != 0) parts.add("${if (d.c > 0) "+" else "−"} ${abs(d.c)}")
    return parts.joinToString("  ")
}

// MARK: The move planner (bot, the after-a-miss demo, and the self-check)

private sealed class LStep {
    data class pop(val side: Int, val n: Int) : LStep()
    data class take(val s: Int, val c: Int) : LStep()
    data class split(val k: Int) : LStep()
}

/** The next move of a clean solution from a level state, or null when the sack already stands alone. */
private fun libraPlan(L: LbPan, R: LbPan): LStep? {
    if (L.c < 0) return LStep.pop(0, -L.c)
    if (R.c < 0) return LStep.pop(1, -R.c)
    val m = min(L.s, R.s)
    if (m > 0) return LStep.take(m, 0)
    val S = if (L.s > 0) L else R
    val O = if (L.s > 0) R else L
    if (S.s == 0) return null
    if (S.c > 0) return LStep.take(0, min(S.c, O.c))
    if (S.s > 1) return LStep.split(S.s)
    return null
}

/** A move applied to both pans, or null when it can't be done. */
private fun libraApply(st: LStep, L: LbPan, R: LbPan): Pair<LbPan, LbPan>? = when (st) {
    is LStep.pop -> if ((if (st.side == 0) L else R).c != -st.n || st.n <= 0) null else (L + LbPan(0, st.n)) to (R + LbPan(0, st.n))
    is LStep.take -> {
        val s = st.s
        val c = st.c
        if (!(s >= 0 && c >= 0 && s + c > 0 && L.s >= s && R.s >= s && L.c >= c && R.c >= c)) null
        else (L - LbPan(s, c)) to (R - LbPan(s, c))
    }
    is LStep.split -> {
        val k = st.k
        if (!(k >= 2 && L.s % k == 0 && R.s % k == 0 && L.c % k == 0 && R.c % k == 0)) null
        else LbPan(L.s / k, L.c / k) to LbPan(R.s / k, R.c / k)
    }
}

private fun libraSolved(L: LbPan, R: LbPan): Boolean =
    (L == LbPan(1, 0) && R.s == 0 && R.c > 0) || (R == LbPan(1, 0) && L.s == 0 && L.c > 0)

// MARK: Pan layout (shared by drawing, hit-testing and the self-check)

private object LB {
    const val panW = 150f
    const val rowMax = 138f
    const val hang = 150f
    const val maxHeap = 120f
    fun size(k: LbK): Size = when (k) {
        LbK.sack -> Size(40f, 46f)
        LbK.ten -> Size(15f, 50f)
        LbK.one -> Size(17f, 17f)
        LbK.apple -> Size(25f, 25f)
        is LbK.balloon -> Size(50f, 60f)
    }
    fun order(k: LbK): Int = when (k) { LbK.sack -> 0; LbK.ten -> 1; LbK.one -> 2; LbK.apple -> 3; is LbK.balloon -> 4 }
}

private data class LbPlaced(val it: LbItem, val rect: Rect)

/** Items heaped on a pan whose rim centre is `a`: rows from the bottom up, each row centred. */
private fun panLayout(items: List<LbItem>, a: Offset, rowMax: Float = LB.rowMax, scale: Float = 1f): List<LbPlaced> {
    val list = items.withIndex()
        .filter { it.value.k !is LbK.balloon }
        .sortedWith(compareBy({ LB.order(it.value.k) }, { it.index }))
        .map { it.value }
    val rows = arrayListOf(ArrayList<LbItem>())
    var used = 0f
    for (it in list) {
        val w = LB.size(it.k).width * scale
        if (rows.last().isNotEmpty() && used + w > rowMax) { rows.add(ArrayList()); used = 0f }
        rows.last().add(it); used += w + 2 * scale
    }
    val out = ArrayList<LbPlaced>()
    var bottom = a.y - 1
    for (row in rows) {
        if (row.isEmpty()) continue
        val rw = row.fold(0f) { acc, x -> acc + LB.size(x.k).width * scale + 2 * scale } - 2 * scale
        val rh = row.maxOfOrNull { LB.size(it.k).height * scale } ?: 0f
        var x = a.x - rw / 2
        for (it in row) {
            val s = LB.size(it.k)
            out.add(LbPlaced(it, Rect(x, bottom - s.height * scale, x + s.width * scale, bottom)))
            x += s.width * scale + 2 * scale
        }
        bottom -= rh + 1
    }
    return out
}

private fun balloonCenter(side: Int, a: Offset): Offset = Offset(a.x + (if (side == 0) -42 else 42), a.y - 118)

private fun heapHeight(p: LbPan, apples: Boolean): Float {
    val items = canonicalKinds(p, apples).mapIndexed { i, k -> LbItem(i, k) }
    val rects = panLayout(items, Offset.Zero).map { it.rect }
    return -(rects.minOfOrNull { it.top } ?: 0f)
}

// MARK: The round maker

/** A round of the given kind at difficulty `d` (numbers grow with `d` inside every kind). */
private fun libraRound(d: Double, kind: Int): LRound {
    fun rp(a: Double, b: Double, f: Double, t: Double): Double {
        val u = max(0.0, min(1.0, (d - f) / max(0.001, t - f)))
        return a + (b - a) * u
    }
    fun ri(a: Int, b: Int, f: Double, t: Double): Int = rp(a.toDouble(), b.toDouble(), f, t).rounded().toInt()
    fun r(a: Int, b: Int): Int = (min(a, b)..max(a, b)).dicePick()!!

    for (attempt in 0 until 80) {
        val o = LRound()
        o.kind = kind
        o.split = kind >= 3
        when (kind) {
            0 -> {     // make it balance: n apples against m (m < n), add the difference
                o.apples = true; o.free = true; o.tray = true; o.letter = ""
                val n = r(2, ri(5, 10, 1.0, 2.6))
                val m = if (d < 1.4) 0 else r(0, n - 1)
                o.L = LbPan(0, n); o.R = LbPan(0, m); o.x = 0
            }
            1 -> {     // ? + a = b in apples
                o.apples = true; o.letter = "?"
                val x = r(1, ri(3, 6, 2.0, 3.4))
                val a = r(1, ri(2, 4, 2.0, 3.4))
                o.x = x; o.L = LbPan(1, a); o.R = LbPan(0, x + a)
            }
            2 -> {     // x + a = b in bronze
                val x = r(2, ri(6, 19, 3.0, 9.5))
                val a = r(1, ri(4, 15, 3.0, 9.5))
                o.x = x; o.L = LbPan(1, a); o.R = LbPan(0, x + a)
            }
            3 -> {     // kx = b, kx + a = b
                val s = r(2, ri(3, 5, 4.4, 8.0))
                val x = r(2, ri(5, 9, 4.4, 9.0))
                val a = if (LudusDice.unit() < rp(0.3, 0.7, 4.4, 6.5)) r(1, ri(4, 12, 4.4, 9.0)) else 0
                o.x = x; o.L = LbPan(s, a); o.R = LbPan(0, s * x + a)
            }
            4 -> {     // sacks on both pans: kx + a = mx + b, negative-free
                val sR = r(1, 2)
                val sL = sR + r(1, ri(1, 3, 6.0, 9.0))
                val x = r(2, ri(5, 10, 6.0, 9.5))
                val aL = r(0, ri(4, 10, 6.0, 9.5))
                o.x = x; o.L = LbPan(sL, aL); o.R = LbPan(sR, (sL - sR) * x + aL)
            }
            else -> {  // balloons that lift
                o.tray = true
                when (if (d < 9.2) r(0, 1) else r(0, 2)) {
                    0 -> {     // x − n = b
                        val x = r(5, ri(12, 20, 8.6, 11.0))
                        val n = r(2, min(9, x - 2))
                        o.x = x; o.L = LbPan(1, -n); o.R = LbPan(0, x - n)
                    }
                    1 -> {     // kx − n = b
                        val k = r(2, 3)
                        val x = r(2, ri(6, 10, 8.6, 11.0))
                        val n = r(1, min(9, k * x - 2))
                        o.x = x; o.L = LbPan(k, -n); o.R = LbPan(0, k * x - n)
                    }
                    else -> {  // kx − n = x + b
                        val k = r(2, 3)
                        val x = r(3, 10)
                        val n = r(1, 9)
                        val b = (k - 1) * x - n
                        if (b < 1) continue
                        o.x = x; o.L = LbPan(k, -n); o.R = LbPan(1, b)
                    }
                }
            }
        }
        if (LudusDice.coin()) { val t = o.L; o.L = o.R; o.R = t }
        // Every pan must sit inside its chains.
        if (heapHeight(o.L, o.apples) > LB.maxHeap || heapHeight(o.R, o.apples) > LB.maxHeap) continue
        return o
    }
    return LRound(kind = 2, x = 3, L = LbPan(1, 2), R = LbPan(0, 5))
}

/** Three equations to choose from: the scale's, and two misreadings it does NOT satisfy. */
private fun libraEqChoices(o: LRound): Pair<List<String>, Int> {
    val L = o.L
    val R = o.R
    val right = eqString(L, R, o.letter)
    val hasBalloon = L.c < 0 || R.c < 0
    val first = ArrayList<Pair<LbPan, LbPan>>()
    val rest = ArrayList<Pair<LbPan, LbPan>>()
    if (L.c < 0) first.add(LbPan(L.s, -L.c) to R)        // a balloon read as a weight
    if (R.c < 0) first.add(L to LbPan(R.s, -R.c))
    rest.add(LbPan(L.s + 1, L.c) to R)                     // a sack miscounted
    rest.add(L to LbPan(R.s + 1, R.c))
    if (L.s > 1) rest.add(LbPan(L.s - 1, L.c) to R)
    if (R.s > 1) rest.add(L to LbPan(R.s - 1, R.c))
    rest.add(LbPan(L.s, R.c) to LbPan(R.s, L.c))           // the weights read off the wrong pans
    for (dc in listOf(1, -1, 10, -10, 2)) {                // a weight misread
        rest.add(L to LbPan(R.s, R.c + dc))
        rest.add(LbPan(L.s, L.c + dc) to R)
    }
    val picks = ArrayList<String>()
    for ((a, b) in first.diceShuffled() + rest.diceShuffled()) {
        if (a.s == b.s || a == LbPan.zero || b == LbPan.zero) continue   // solvable, both sides written
        if (!hasBalloon && (a.c < 0 || b.c < 0)) continue
        if (a.w(o.x) == b.w(o.x)) continue          // x would still fit: not a real misreading
        val s = eqString(a, b, o.letter)
        if (s == right || picks.contains(s)) continue
        picks.add(s)
        if (picks.size == 2) break
    }
    val all = (picks + right).diceShuffled()
    return all to all.indexOf(right).coerceAtLeast(0)
}

/** The answer and two near misses (±1, ±2, and a ten off for bigger numbers). */
private fun libraNumChoices(x: Int): List<Int> {
    val c = arrayListOf(x + 1, x - 1, x + 2, x - 2)
    if (x >= 8) c.addAll(listOf(x + 10, x - 10))
    val pool = c.filter { it >= 1 && it != x }.toSet().sorted().diceShuffled()
    return (pool.take(2) + x).diceShuffled()
}

/** LUDUS_SELFCHECK: brute-checks every kind across the difficulty range. */
private fun libraSelfCheck() {
    val problems = ArrayList<String>()
    var n = 0
    for (kind in 0..5) {
        for (di in 0..22) {
            val d = 1 + di * 0.5
            repeat(80) {
                val o = libraRound(d, kind)
                n += 1
                val tag = "k$kind d$d ${eqString(o.L, o.R, "x")}"
                if (heapHeight(o.L, o.apples) > LB.maxHeap || heapHeight(o.R, o.apples) > LB.maxHeap) problems.add("$tag: heap too tall")
                if (kind == 0) {
                    if (o.L.s + o.R.s != 0 || o.L.c == o.R.c || min(o.L.c, o.R.c) < 0 || max(o.L.c, o.R.c) > 10) problems.add("$tag: bad apples")
                    return@repeat
                }
                if (o.x < 1) problems.add("$tag: x = ${o.x}")
                if (o.L.w(o.x) != o.R.w(o.x)) problems.add("$tag: unbalanced")
                if (o.L.w(o.x) < 1 || o.R.w(o.x) < 1) problems.add("$tag: a pan weighs nothing")
                if (kind < 5 && (o.L.c < 0 || o.R.c < 0)) problems.add("$tag: negative before balloons")
                if (kind == 5 && o.L.c >= 0 && o.R.c >= 0) problems.add("$tag: balloon round without a balloon")
                if (kind == 1 && (o.L.w(o.x) > 10 || o.R.w(o.x) > 10)) problems.add("$tag: too many apples")
                // Exactly one whole-number answer.
                for (y in 0..200) if (y != o.x && o.L.w(y) == o.R.w(y)) problems.add("$tag: $y also fits")
                // The planner reaches "sack alone = x" by legal, level-keeping moves.
                var Lp = o.L
                var Rp = o.R
                var steps = 0
                while (true) {
                    val st = libraPlan(Lp, Rp) ?: break
                    val nx = libraApply(st, Lp, Rp)
                    if (nx == null) { problems.add("$tag: illegal step $st"); break }
                    Lp = nx.first; Rp = nx.second; steps += 1
                    if (Lp.w(o.x) != Rp.w(o.x)) problems.add("$tag: step tipped the beam")
                    if (Lp.w(o.x) < 1) problems.add("$tag: a pan emptied")
                    if (kind < 5 && (Lp.c < 0 || Rp.c < 0)) problems.add("$tag: went negative")
                    if (st is LStep.split && !o.split) problems.add("$tag: split needed but not offered")
                    if (heapHeight(Lp, o.apples) > LB.maxHeap + 20 || heapHeight(Rp, o.apples) > LB.maxHeap + 20) problems.add("$tag: mid-solve heap too tall")
                    if (steps > 8) { problems.add("$tag: no end"); break }
                }
                if (!libraSolved(Lp, Rp) || (if (Lp.s == 1) Rp.c else Lp.c) != o.x) problems.add("$tag: planner ended at ${eqString(Lp, Rp, "x")}")
                // Choices.
                val (eqs, ri) = libraEqChoices(o)
                if (eqs.size != 3 || eqs.toSet().size != 3 || eqs[ri] != eqString(o.L, o.R, o.letter)) problems.add("$tag: eq choices $eqs")
                val nums = libraNumChoices(o.x)
                if (nums.size != 3 || nums.toSet().size != 3 || !nums.contains(o.x) || nums.any { it < 1 }) problems.add("$tag: num choices $nums")
            }
        }
    }
    val uniq = problems.toSet().sorted()
    LudusDebug.log("LIBRA SELFCHECK: $n rounds — ${if (uniq.isEmpty()) "OK" else "${uniq.size} problems: " + uniq.take(10).joinToString(" | ")}")
}

// MARK: Model

private data class LbLine(val id: Int, val eq: String, val tag: String)
private data class LbDebris(val id: Int, val k: LbK, val p: Offset, val t0: Double, val vx: Float)
private data class LbSplit(val k: Int, val ok: Boolean, val t0: Double)
private data class LbVerdict(val text: String, val good: Boolean)

/** Where the pans hang right now (written by the scene every frame; read for hit-tests and debris). */
private class LibraGeo {
    var anchor: Array<Offset> = arrayOf(Offset(80f, 360f), Offset(300f, 360f))
}

private class LibraModel : ArcadeModel(GameID.libra.rawValue) {
    enum class Stage { write, solve, naming, done, demo }  // (Swift `.name`: `name` is taken on a Kotlin enum)

    var r by mutableStateOf(LRound())
    var L by mutableStateOf<List<LbItem>>(emptyList())
    var R by mutableStateOf<List<LbItem>>(emptyList())
    var held by mutableStateOf<List<LbItem>>(emptyList())
    var heldFrom by mutableIntStateOf(-1)          // 0 left pan, 1 right pan, 2 the tray
    var leader by mutableStateOf<Int?>(null)       // the pan touched first in the move being made
    var stage by mutableStateOf(Stage.solve)
    var lines by mutableStateOf<List<LbLine>>(emptyList())
    var split by mutableStateOf<LbSplit?>(null)
    var eqChoices by mutableStateOf<List<String>>(emptyList())
    var eqRight by mutableIntStateOf(0)
    var numChoices by mutableStateOf<List<Int>>(emptyList())
    var picked by mutableStateOf<Int?>(null)
    var verdict by mutableStateOf<LbVerdict?>(null)
    var debris by mutableStateOf<List<LbDebris>>(emptyList())
    var revealed by mutableStateOf(false)
    var kick by mutableDoubleStateOf(0.0)          // a sack was poked (time)
    var roundID by mutableIntStateOf(0)
    var base: Pair<LbPan, LbPan> = LbPan.zero to LbPan.zero
    val geo = LibraGeo()
    private var gen = 0
    private var uid = 0

    /** About 75 s a level for a child: ~10 s a puzzle at I → 35 s by VI: 4, then 3 from IV, 2 from VI (40–90 s). */
    override fun perLevel(level: Int): Int = if (level <= 3) 4 else (if (level <= 5) 3 else 2)

    override fun onBegin() = next()

    private fun later(t: Double, f: (LibraModel) -> Unit) {
        val g = gen
        Main.after(t) { if (gen == g && phase == Phase.playing) f(this) }
    }

    val now: Double get() = Main.now()
    private fun newItem(k: LbK): LbItem { uid += 1; return LbItem(uid, k) }

    fun items(side: Int): List<LbItem> = if (side == 0) L else R
    private fun setItems(side: Int, v: List<LbItem>) { if (side == 0) L = v else R = v }

    /** The pan rebuilt in its tidy form, keeping the pieces that are still there. */
    private fun canon(p: LbPan, old: List<LbItem>): List<LbItem> {
        val pool = old.toMutableList()
        return canonicalKinds(p, r.apples).map { k ->
            val i = pool.indexOfFirst { it.k == k }
            if (i >= 0) pool.removeAt(i) else newItem(k)
        }
    }

    // MARK: Rounds

    private fun pickKind(): Int {
        // LUDUS_LIBRA_KIND=n pins the content kind (0 apples … 5 balloons) for screenshots and UI tests.
        LudusDebug.int("LUDUS_LIBRA_KIND")?.let { if (it in 0..5) return it }
        val w = tierWeights(listOf(1.0, 2.0, 3.0, 4.4, 6.0, 8.6), keep = 0.3).toMutableList()
        if (d > 3.5) w[0] = 0.0            // apples-only rounds stay at the start
        if (d > 5.5) w[1] = 0.0
        val total = w.sum()
        if (total <= 0) return 2
        var x = LudusDice.double(0.0, total)
        for ((i, v) in w.withIndex()) { if (x < v) return i; x -= v }
        return 2
    }

    private fun next() {
        gen += 1
        val kind = pickKind()
        val o = libraRound(d, kind)
        // The child writes the starting equation near the top (balloons get a little longer first).
        o.write = kind >= 2 && (kind < 5 || d >= 9.6) && LudusDice.unit() < ramp(0.0, 0.85, from = 7.0, to = 8.0)
        r = o
        base = o.L to o.R
        L = canon(o.L, emptyList()); R = canon(o.R, emptyList())
        held = emptyList(); heldFrom = -1; leader = null; split = null; verdict = null; picked = null
        revealed = false; debris = emptyList(); eqChoices = emptyList(); numChoices = emptyList()
        lines = emptyList()
        if (o.write) {
            val (c, ri) = libraEqChoices(o)
            eqChoices = c; eqRight = ri
            stage = Stage.write
        } else {
            stage = Stage.solve
            if (kind > 0) lines = listOf(line(eqString(o.L, o.R, o.letter), ""))
        }
        roundID += 1
        if (kind == 0 && d < 3) LibraryVoice.say("Make it balance! Add apples.", rate = 0.45f)
        else if (kind == 1 && d < 3.4) LibraryVoice.say("Take the same apples off both pans, until the sack is alone.", rate = 0.45f)
    }

    private var lineID = 0
    private fun line(eq: String, tag: String): LbLine { lineID += 1; return LbLine(lineID, eq, tag) }

    // MARK: The beam

    /** Degrees, + = right pan down. Follows the true difference (the sack's real weight). */
    val targetAngle: Double
        get() {
            val lw = panState(L).w(r.x)
            val rw = panState(R).w(r.x)
            val diff = rw - lw
            if (diff == 0) return 0.0
            val big = max(max(lw, rw), 1).toDouble()
            val mag = min(13.0, 3.5 + 9.5 * abs(diff) / max(5.0, big * 0.6))
            return if (diff > 0) mag else -mag
        }

    // MARK: Hands on the pans

    val canTouch: Boolean get() = phase == Phase.playing && stage == Stage.solve && split == null

    val pendingDelta: Pair<LbPan, LbPan> get() = (panState(L) - base.first) to (panState(R) - base.second)

    fun pickUp(id: Int, side: Int) {
        if (!canTouch || !(heldFrom == -1 || heldFrom == side)) return
        val arr = items(side).toMutableList()
        val i = arr.indexOfFirst { it.id == id }
        if (i < 0) return
        if (arr[i].k is LbK.balloon) return
        held = held + arr.removeAt(i)
        setItems(side, arr)
        heldFrom = side
        Sfx.play(SfxKind.tick, 0.6f); Haptics.light()
    }

    fun pickTray(k: LbK) {
        if (!canTouch || !r.tray || held.isNotEmpty()) return
        held = listOf(newItem(k)); heldFrom = 2
        Sfx.play(SfxKind.tick, 0.6f); Haptics.light()
    }

    /** Let go: onto a pan (added / put back) or anywhere else (it drops to the floor). */
    fun drop(onto: Int?, at: Offset) {
        if (held.isEmpty()) return
        val from = heldFrom
        val h = held
        held = emptyList(); heldFrom = -1
        if (from == 2) {
            val s = onto ?: return        // back into the basket
            setItems(s, items(s) + h)
            Sfx.play(SfxKind.thud, 0.35f); Haptics.tap(0.4)
            touched(s)
            return
        }
        if (onto != null && onto != from && r.free) {
            // Level I: moving apples from pan to pan is a fair way to balance.
            setItems(onto, items(onto) + h)
            Sfx.play(SfxKind.thud, 0.35f); Haptics.tap(0.4)
            evaluate()
            return
        }
        if (onto != null) {
            // Back where it came from (a weight can't hop pans).
            setItems(from, items(from) + h)
            Sfx.play(SfxKind.tick, 0.5f)
            if (onto != from) Haptics.light()
            return
        }
        spawnDebris(h.map { it.k }, at)
        touched(from)
    }

    fun tap(id: Int, side: Int) {
        if (!canTouch || held.isNotEmpty()) return
        val arr = items(side).toMutableList()
        val i = arr.indexOfFirst { it.id == id }
        if (i < 0) return
        when (arr[i].k) {
            LbK.ten -> {          // break it into ten ones
                arr.removeAt(i)
                repeat(10) { arr.add(newItem(LbK.one)) }
                setItems(side, arr)
                Sfx.play(SfxKind.coin, 0.6f); Haptics.tap(0.6)
            }
            is LbK.balloon -> {   // pop: the pan is that much heavier
                val b = arr.removeAt(i)
                setItems(side, arr)
                debris = debris + LbDebris(b.id, b.k, balloonCenter(side, geo.anchor[side]), now, 0f)
                Sfx.play(SfxKind.pop); Haptics.tap(0.8)
                touched(side)
            }
            else -> {
                kick = now
                Sfx.play(SfxKind.tick, 0.4f)
            }
        }
    }

    /** Pieces still in hand from a touch that never finished go back where they came from. */
    fun returnHeld() {
        if (held.isEmpty()) return
        if (heldFrom == 0 || heldFrom == 1) setItems(heldFrom, items(heldFrom) + held)
        held = emptyList(); heldFrom = -1
    }

    /** Puts the half-made move back (no penalty). */
    fun undoPending() {
        if (!canTouch || leader == null) return
        L = canon(base.first, L); R = canon(base.second, R)
        leader = null
        Sfx.play(SfxKind.whoosh, 0.5f)
    }

    private fun spawnDebris(ks: List<LbK>, p: Offset) {
        val t = now
        val add = ks.mapIndexed { i, k ->
            uid += 1
            val off = (i % 5) * 9f - 18
            LbDebris(uid, k, Offset(p.x + off, p.y - (i / 5) * 10f), t, Random.nextDouble(-40.0, 40.0).toFloat())
        }
        debris = debris + add
        later(0.32) { Sfx.play(SfxKind.thud, 0.3f) }
        later(1.2) { m -> m.debris = m.debris.filter { m.now - it.t0 <= 1.1 } }
    }

    private fun touched(side: Int) {
        if (leader == null && !r.free) leader = side
        evaluate()
    }

    /** After every change on a pan: a finished move, a move under way, or one that can't be the same. */
    fun evaluate() {
        if (!(stage == Stage.solve || stage == Stage.demo)) return
        if (r.free) { evaluateFree(); return }
        val (dL, dR) = pendingDelta
        if (dL == LbPan.zero && dR == LbPan.zero) { leader = null; return }
        if (dL == dR) { commit(moveTag(dL, r.letter)); return }
        if (stage != Stage.solve) return
        // Both pans must change the same way (not off one and onto the other), and one pan's change
        // must cover the other's: that pan leads and the other still has to catch up.
        fun within(f: Int, l: Int): Boolean = f == 0 || (f.sign == l.sign && abs(f) <= abs(l))
        val ld: Int = if (within(dR.s, dL.s) && within(dR.c, dL.c)) 0
        else if (within(dL.s, dR.s) && within(dL.c, dR.c)) 1
        else { fail("Not the same!"); return }
        leader = ld
        val lead = if (ld == 0) dL else dR
        val fol = if (ld == 0) dR else dL
        // Can the other pan still be made to match?
        val need = lead - fol
        val fItems = items(1 - ld)
        val fs = panState(fItems)
        val weightOn = fItems.sumOf { when (it.k) { LbK.one, LbK.apple -> 1; LbK.ten -> 10; else -> 0 }.toInt() }
        var ok = true
        if (need.s > 0) ok = false
        if (need.s < 0 && fs.s < -need.s) ok = false
        if (need.c < 0 && weightOn < -need.c) ok = false
        if (need.c > 0 && !r.tray && fs.c != -need.c) ok = false
        if (!ok) fail("The other pan can't match that!")
    }

    private fun evaluateFree() {
        val lw = panState(L).c
        val rw = panState(R).c
        val start = (base.second.c - base.first.c).sign
        if (lw == rw && lw > 0) {
            stage = Stage.done
            verdict = LbVerdict("Balanced!", true)
            Sfx.play(SfxKind.coin)
            hit(1)
            later(1.5) { it.next() }
        } else if ((rw - lw).sign == -start && lw != rw) {
            fail("Now it tips the other way!")
        }
    }

    private fun commit(tag: String) {
        base = panState(L) to panState(R)
        L = canon(base.first, L); R = canon(base.second, R)
        leader = null
        // The finished line is written the way it's read: "x = 4", sack first.
        val done = libraSolved(base.first, base.second)
        val eq = if (done && base.second.s == 1) eqString(base.second, base.first, r.letter) else eqString(base.first, base.second, r.letter)
        lines = lines + line(eq, tag)
        Sfx.play(SfxKind.sparkle, 0.35f); Haptics.tap(0.5)
        if (stage == Stage.solve && libraSolved(base.first, base.second)) toName()
    }

    fun doSplit(k: Int) {
        if (!((canTouch && leader == null && held.isEmpty() && r.split) || stage == Stage.demo)) return
        if (split != null) return
        val res = libraApply(LStep.split(k), base.first, base.second)
        split = LbSplit(k, res != null, now)
        Sfx.play(SfxKind.whoosh, 0.7f)
        if (res != null) {
            val (nl, nr) = res
            later(1.25) { m ->
                m.split = null
                m.L = m.canon(nl, m.L); m.R = m.canon(nr, m.R)
                m.commit("split both into $k groups")
            }
        } else {
            later(0.9) { m -> m.fail("Can't share that into $k equal groups") }
        }
    }

    private fun toName() {
        stage = Stage.naming
        numChoices = libraNumChoices(r.x)
        picked = null
        if (d < 3.6) LibraryVoice.say(if (r.apples) "How many apples are in the sack?" else "What does the sack weigh?", rate = 0.45f)
    }

    fun name(v: Int) {
        if (phase != Phase.playing || stage != Stage.naming) return
        picked = v
        if (v == r.x) {
            stage = Stage.done
            revealed = true
            verdict = LbVerdict("${r.letter} = ${r.x}", true)
            Sfx.play(SfxKind.coin)
            hit(1 + r.kind / 2)
            later(1.7) { it.next() }
        } else {
            stage = Stage.demo
            revealed = true
            verdict = LbVerdict("${r.letter} = ${r.x}", false)
            miss(delay = 2.4)
            later(2.4) { m -> if (!m.dying) m.next() }
        }
    }

    fun write(i: Int) {
        if (phase != Phase.playing || stage != Stage.write) return
        picked = i
        if (i == eqRight) {
            Sfx.play(SfxKind.sparkle, 0.5f)
            stage = Stage.solve
            lines = listOf(line(eqChoices[i], ""))
        } else {
            stage = Stage.demo
            miss(delay = 2.4 + demoLength() * 2.0 + 2.0)
            later(1.6) { m ->
                m.lines = listOf(m.line(m.eqChoices[m.eqRight], ""))
                m.verdict = LbVerdict("Watch", false)
                m.later(0.8) { it.demoStep() }
            }
        }
    }

    // MARK: A miss: rewind to level, then show the moves

    fun fail(why: String) {
        if (stage != Stage.solve) return
        stage = Stage.demo
        verdict = LbVerdict(why, false)
        val steps = demoLength()
        miss(delay = 2.0 + steps * 2.0 + 2.2)
        later(1.3) { m ->
            // Everything goes back on, and the beam swings level.
            m.held = emptyList(); m.heldFrom = -1; m.split = null
            m.L = m.canon(m.base.first, m.L); m.R = m.canon(m.base.second, m.R)
            m.leader = null
            m.verdict = LbVerdict("Watch", false)
            m.later(0.7) { mm -> if (mm.r.free) mm.demoFree() else mm.demoStep() }
        }
    }

    private fun demoLength(): Int {
        var l = base.first
        var rr = base.second
        var n = 0
        while (n < 8) {
            val st = libraPlan(l, rr) ?: break
            val nx = libraApply(st, l, rr) ?: break
            l = nx.first; rr = nx.second; n += 1
        }
        return n
    }

    private fun demoFree() {
        // Fill the light pan up to the heavy one.
        val heavy = max(base.first.c, base.second.c)
        val light = if (base.first.c < base.second.c) 0 else 1
        setItems(light, canon(LbPan(0, heavy), items(light)))
        Sfx.play(SfxKind.thud, 0.4f)
        verdict = LbVerdict("$heavy and $heavy", true)
        later(1.8) { m -> if (!m.dying) m.next() }
    }

    /** One planned move, both halves, then the next (until the sack is alone and named). */
    private fun demoStep() {
        val st = libraPlan(base.first, base.second)
        if (st == null) {
            revealed = true
            verdict = LbVerdict("${r.letter} = ${r.x}", true)
            Sfx.play(SfxKind.sparkle)
            later(2.0) { m -> if (!m.dying) m.next() }
            return
        }
        when (st) {
            is LStep.pop -> {
                popBalloon(st.side)
                later(0.8) { m -> m.addWeight(1 - st.side, st.n); m.evaluate(); m.later(0.9) { it.demoStep() } }
            }
            is LStep.take -> {
                takeOff(0, st.s, st.c)
                later(0.8) { m -> m.takeOff(1, st.s, st.c); m.evaluate(); m.later(0.9) { it.demoStep() } }
            }
            is LStep.split -> {
                doSplit(st.k)
                later(2.0) { it.demoStep() }
            }
        }
    }

    private fun takeOff(side: Int, s: Int, c: Int) {
        val cur = panState(items(side))
        val a = geo.anchor[side]
        spawnDebris(canonicalKinds(LbPan(s, c), r.apples), Offset(a.x, a.y - 30))
        setItems(side, canon(cur - LbPan(s, c), items(side)))
        Sfx.play(SfxKind.tick, 0.6f)
    }

    private fun addWeight(side: Int, n: Int) {
        setItems(side, canon(panState(items(side)) + LbPan(0, n), items(side)))
        Sfx.play(SfxKind.thud, 0.4f)
    }

    private fun popBalloon(side: Int) {
        val arr = items(side).toMutableList()
        val i = arr.indexOfFirst { it.k is LbK.balloon }
        if (i < 0) return
        val b = arr.removeAt(i)
        setItems(side, arr)
        debris = debris + LbDebris(b.id, b.k, balloonCenter(side, geo.anchor[side]), now, 0f)
        Sfx.play(SfxKind.pop)
    }

    // MARK: Autoplayer

    /** One decision per puzzle (not per step): a wrong puzzle slips at ONE step — writing the
     *  equation, a move on the pans, or naming the sack — chosen at random; every other step is right. */
    private var botFor = -1
    private var botSlip: Stage? = null
    override fun botAct(correct: Boolean) {
        if (botFor != roundID) {
            botFor = roundID
            val steps: List<Stage> = if (r.free) listOf(Stage.solve) else listOf(Stage.solve, Stage.naming) + (if (r.write) listOf(Stage.write) else emptyList())
            botSlip = if (correct) null else steps.botPick()!!
        }
        val ok = botSlip != stage
        when (stage) {
            Stage.write -> write(if (ok) eqRight else (eqChoices.indices.filter { it != eqRight }.botPick() ?: eqRight))
            Stage.naming -> name(if (ok) r.x else (numChoices.filter { it != r.x }.botPick() ?: (r.x + 1)))
            Stage.solve -> {
                if (!canTouch) return
                if (leader != null) { undoPending(); return }
                if (r.free) {
                    val lw = panState(L).c
                    val rw = panState(R).c
                    val light = if (lw < rw) 0 else 1
                    if (ok) {
                        // One apple at a time, like a child, onto the lighter pan.
                        pickTray(LbK.apple); drop(light, geo.anchor[light])
                    } else {
                        // Too many in one handful.
                        held = (0..abs(rw - lw)).map { newItem(LbK.apple) }; heldFrom = 2
                        drop(light, geo.anchor[light])
                    }
                    return
                }
                if (ok) {
                    val st = libraPlan(base.first, base.second) ?: return
                    when (st) {
                        is LStep.pop -> {
                            items(st.side).firstOrNull { it.k is LbK.balloon }?.let { tap(it.id, st.side) }
                            addWeight(1 - st.side, st.n); evaluate()
                        }
                        is LStep.take -> { takeOff(0, st.s, st.c); takeOff(1, st.s, st.c); leader = 0; evaluate() }
                        is LStep.split -> doSplit(st.k)
                    }
                } else {
                    // A one-sided move: weight off one pan, a different amount off the other.
                    val ones0 = panState(L).c
                    val ones1 = panState(R).c
                    if (ones0 >= 2 && ones1 >= 1) {
                        takeOff(0, 0, 2); leader = 0; takeOff(1, 0, 1); evaluate()
                    } else if (base.first.s > 0) {
                        takeOff(0, 1, 0); leader = 0
                        if (ones1 >= 1) takeOff(1, 0, 1)
                        evaluate()
                    } else {
                        takeOff(1, 1, 0); leader = 1
                        if (ones0 >= 1) takeOff(0, 0, 1)
                        evaluate()
                    }
                    if (stage == Stage.solve) fail("Not the same!")
                }
            }
            else -> {}
        }
    }

    companion object {
        private var checked = false
        fun selfCheckOnce() {
            if (checked) return
            checked = true
            Thread { LudusDice.quietly { libraSelfCheck() } }.start()
        }
    }
}

// MARK: - View

@Composable
fun TempleLibraView(onClose: () -> Unit) {
    val model = remember { LibraModel() }
    LaunchedEffect(Unit) { if (LudusDebug.has("LUDUS_SELFCHECK")) LibraModel.selfCheckOnce() }
    ArcadeShell(
        model,
        GameID.libra.spec ?: GameSpec("Libra", "balance", "", GameID.libra),
        accent = Lu.gold,
        onClose = { LibraryVoice.stop(); onClose() },
        backdrop = { Treasury() },
    ) {
        LibraPlay(model)
    }
    DisposableEffect(Unit) { onDispose { LibraryVoice.stop() } }
}

/** The treasury: warm ochre walls, a painted frieze, two marble columns, hanging lamps, a mosaic floor. */
@Composable
private fun Treasury() {
    val measurer = rememberTextMeasurer()
    // Where the play area starts: the lamps hang from it, like the prompt card in front of them.
    val dens = androidx.compose.ui.platform.LocalDensity.current
    val arcTop = com.timpsonlyceum.ludus.core.ludusSafeInsets.getTop(dens) / dens.density
    PtCanvas(Modifier.fillMaxSize()) { sz ->
        val w = sz.width
        val h = sz.height
        drawRect(Brush.verticalGradient(listOf(colorHex(0x5a2219), colorHex(0x9a4430), colorHex(0xbe6a43)), 0f, h))
        // Lamp glow behind the balance.
        val gc = Offset(w * 0.5f, h * 0.36f)
        val gr = w * 0.75f
        drawRect(Brush.radialGradient(0f to colorHex(0xffd88a).opacity(0.38f), 10f / gr to colorHex(0xffd88a).opacity(0.38f),
            1f to colorHex(0xffd88a).opacity(0f), center = gc, radius = gr))
        // Frieze band: a gilt key pattern.
        drawRect(colorHex(0x3c1a14), Offset(0f, h * 0.115f), Size(w, 20f))
        val box = symbolBox("square.split.diagonal.fill", 9f)
        val rowW = 18 * box.width + 17 * 9f
        for (i in 0 until 18) {
            translate(w / 2 - rowW / 2 + i * (box.width + 9), h * 0.115f + 5 + (10 - box.height) / 2) {
                drawSymbolIn("square.split.diagonal.fill", colorHex(0xd9a441).opacity(0.65f), FontWeight.Normal, box)
            }
        }
        // Wall panels (Pompeian red boxes).
        for (fx in listOf(0.18f, 0.82f)) {
            val pw = w * 0.26f
            val ph = h * 0.3f
            drawRoundRect(colorHex(0xe8b46a).opacity(0.28f), Offset(w * fx - pw / 2, h * 0.55f - ph / 2), Size(pw, ph), CornerRadius(2f), style = Stroke(2f))
        }
        for (fx in listOf(0.035f, 0.965f)) drawColumn(Offset(w * fx, h * 0.5f), 30f, h * 0.66f)
        // Hanging lamps.
        for (fx in listOf(0.2f, 0.8f)) {
            val cord = h * 0.07f
            val lamp = measureTextPt(measurer, "🪔", sysFont(22f))
            val top = arcTop + 82f - (cord + lamp.height) / 2
            drawRect(colorHex(0x2a140c), Offset(w * fx - 0.75f, top), Size(1.5f, cord))
            val lc = Offset(w * fx, top + cord + lamp.height / 2)
            drawCircle(Brush.radialGradient(0f to colorHex(0xffcf6a).opacity(0.5f), 1f to colorHex(0xffcf6a).opacity(0f), center = lc, radius = 16f), 16f, lc)
            drawTextPt(measurer, "🪔", sysFont(22f), lc)
        }
        // Mosaic floor
        val top = h * 0.82f
        drawRect(colorHex(0xd8c39a), Offset(0f, top), Size(w, h - top))
        val s = 18f
        var row = 0
        var y = top
        while (y < h) {
            var x = if (row % 2 == 0) 0f else -s / 2
            while (x < w) {
                val i = (x / s).toInt() + row
                val hex = if (i % 5 == 0) 0x8c3b24 else (if (i % 3 == 0) 0xbfa070 else 0xe6d4ad)
                drawRoundRect(colorHex(hex), Offset(x + 1, y + 1), Size(s - 2, s - 2), CornerRadius(2f))
                x += s
            }
            y += s; row += 1
        }
        drawRect(colorHex(0x5a2618), Offset(0f, top - 6), Size(w, 6f))
    }
}

/** A fluted marble column centred at `c`, `w` × `h` (with a soft shadow to the right). */
private fun DrawScope.drawColumn(c: Offset, w: Float, h: Float) {
    val l = c.x - w / 2
    val t = c.y - h / 2
    drawIntoCanvas { canvas ->
        val p = Paint()
        val fp = p.asFrameworkPaint()
        fp.isAntiAlias = true
        fp.color = Color.Black.copy(alpha = 0.004f).toArgb()
        fp.setShadowLayer(6f * drawContext.density.density, 3f * drawContext.density.density, 0f, Color.Black.opacity(0.25f).toArgb())
        canvas.drawRect(l + 2, t, l + w - 2, t + h, p)
    }
    drawRoundRect(colorHex(0xefe6d2), Offset(l, t), Size(w, 14f), CornerRadius(3f))
    drawRoundRect(colorHex(0xefe6d2), Offset(l, t + h - 14), Size(w, 14f), CornerRadius(3f))
    val fw = (w - 8 - 4 * 3) / 5
    for (i in 0 until 5) {
        val x = l + 4 + i * (fw + 3)
        drawRect(Brush.horizontalGradient(listOf(colorHex(0xf4ecda), colorHex(0xcfc4ab)), x, x + fw), Offset(x, t + 14), Size(fw, h - 28))
    }
}

/** The beam's spring: the angle chases its target with a little overshoot and wobble. */
private class LbPhys {
    var th = 0.0
    var om = 0.0
    var last = 0.0
    fun step(target: Double, now: Double): Double {
        val dt = if (last == 0.0) 0.0 else min(1.0 / 20, max(0.0, now - last))
        last = now
        val h = dt / 3
        repeat(3) {
            val acc = -55 * (th - target) - 4.2 * om
            om += acc * h
            th += om * h
        }
        return th
    }
}

/** The play area's fixed geometry. */
private class LbGeo(w: Float, h: Float, top: Float) {
    val w = w
    val h = h
    val pivot: Offset
    val arm: Float
    val baseY: Float
    val slateY: Float
    val trayY: Float
    init {
        val py = max(top + 118, h * 0.27f)
        pivot = Offset(w / 2, py)
        arm = min(w * 0.29f, 150f)
        baseY = py + LB.hang + 70
        slateY = py + LB.hang + 70 + 84
        trayY = h - 150
    }
}

/** Touch state of the scene (read in the draw; not observed). */
private class LbTouch {
    var finger: Offset? = null
    var tapTarget: Pair<Int, Int>? = null
    var touchStart: Offset? = null
}

@Composable
private fun LibraPlay(model: LibraModel) {
    val hudOnTop = LocalLudusHUDOnTop.current
    val phys = remember { LbPhys() }
    val touch = remember { LbTouch() }
    val t = rememberGameTime(model.phase)
    val measurer = rememberTextMeasurer(cacheSize = 64)
    val density = LocalDensity.current.density
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val G = LbGeo(maxWidth.value, maxHeight.value, (if (hudOnTop) 58f else 12f) + 56)
        val geoState = androidx.compose.runtime.rememberUpdatedState(G)

        // MARK: The live scene (beam, pans, everything you can touch)
        PtCanvas(
            Modifier
                .fillMaxSize()
                .semantics { contentDescription = "Balance scale" }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val start = down.position / density
                        fun changed(loc: Offset) {
                            val m = model
                            if (!m.canTouch) return
                            val g = geoState.value
                            if (touch.touchStart != start) {
                                // A new touch: put back anything a cut-off drag left held.
                                touch.touchStart = start
                                touch.tapTarget = null
                                m.returnHeld()
                                val hit = hitItem(m, start)
                                if (hit != null) {
                                    val (it, side) = hit
                                    when (it.k) {
                                        LbK.ten, LbK.sack, is LbK.balloon -> touch.tapTarget = it.id to side
                                        else -> m.pickUp(it.id, side)
                                    }
                                } else hitTray(m, start, g)?.let { m.pickTray(it) }
                            }
                            touch.finger = loc
                            val tr = loc - start
                            touch.tapTarget?.let { tt ->
                                if (hypot(tr.x, tr.y) > 14) {
                                    m.items(tt.second).firstOrNull { it.id == tt.first }?.let { if (it.k !is LbK.balloon) m.pickUp(tt.first, tt.second) }
                                    touch.tapTarget = null
                                }
                            }
                            // Rake: sweeping ACROSS a pan gathers more of the same piece (only a sideways sweep).
                            val hf = m.heldFrom
                            val first = m.held.firstOrNull()
                            if ((hf == 0 || hf == 1) && first != null && abs(tr.x) > abs(tr.y) && zoneSide(m, loc) == hf &&
                                loc.y < m.geo.anchor[hf].y - 2) {
                                panLayout(m.items(hf), m.geo.anchor[hf]).firstOrNull { it.rect.contains(loc) && it.it.k == first.k }?.let { pl ->
                                    m.pickUp(pl.it.id, hf)
                                }
                            }
                        }
                        changed(start)
                        var end = start
                        while (true) {
                            val e = awaitPointerEvent()
                            val c = e.changes.firstOrNull { it.id == down.id } ?: break
                            end = c.position / density
                            if (!c.pressed) break
                            changed(end)
                        }
                        // ended
                        val tt = touch.tapTarget
                        if (tt != null) model.tap(tt.first, tt.second)
                        else if (model.held.isNotEmpty()) model.drop(zoneSide(model, end), end)
                        touch.touchStart = null; touch.finger = null; touch.tapTarget = null
                    }
                },
        ) {
            val now = t.value
            val th = phys.step(model.targetAngle, now)
            val rad = th * PI / 180
            val dx = G.arm * cos(rad).toFloat()
            val dy = G.arm * sin(rad).toFloat()
            val ends = arrayOf(Offset(G.pivot.x - dx, G.pivot.y - dy), Offset(G.pivot.x + dx, G.pivot.y + dy))
            val anchors = arrayOf(Offset(ends[0].x, ends[0].y + LB.hang), Offset(ends[1].x, ends[1].y + LB.hang))
            model.geo.anchor = anchors
            drawScene(model, G, phys, th, ends, anchors, now, measurer, touch.finger)
        }

        // Accessibility / test handles on a loose piece of each pan (at the level beam).
        for (side in 0..1) PieceMarker(model, side)

        Controls(model, G)
    }
}

private fun hitItem(model: LibraModel, p: Offset): Pair<LbItem, Int>? {
    for (side in 0..1) {
        val a = model.geo.anchor[side]
        model.items(side).firstOrNull { it.k is LbK.balloon }?.let { b ->
            val c = balloonCenter(side, a)
            if (hypot(p.x - c.x, p.y - c.y) < 32) return b to side
        }
        for (pl in panLayout(model.items(side), a).reversed()) if (pl.rect.inflate(5f).contains(p)) return pl.it to side
    }
    // Small fingers: a touch on the bowl or just beside the heap takes the nearest piece.
    var best: Triple<LbItem, Int, Float>? = null
    for (side in 0..1) {
        for (pl in panLayout(model.items(side), model.geo.anchor[side])) {
            // Vertical distance counts half: a press on the bowl just under a piece takes it.
            val dd = hypot(p.x - pl.rect.center.x, (p.y - pl.rect.center.y) * 0.5f)
            if (dd < 30 && dd < (best?.third ?: Float.POSITIVE_INFINITY)) best = Triple(pl.it, side, dd)
        }
    }
    return best?.let { it.first to it.second }
}

private fun zoneSide(model: LibraModel, p: Offset): Int? {
    for (side in 0..1) {
        val a = model.geo.anchor[side]
        if (Rect(a.x - 90, a.y - 165, a.x + 90, a.y + 40).contains(p)) return side
    }
    return null
}

private fun hitTray(model: LibraModel, p: Offset, G: LbGeo): LbK? {
    if (!model.r.tray || !Rect(G.w / 2 - 115, G.trayY - 45, G.w / 2 + 115, G.trayY + 45).contains(p)) return null
    if (model.r.apples) return LbK.apple
    return if (p.x < G.w / 2) LbK.one else LbK.ten
}

// MARK: Drawing the scene (points)

private fun DrawScope.drawScene(model: LibraModel, G: LbGeo, phys: LbPhys, th: Double, ends: Array<Offset>, anchors: Array<Offset>,
                                t: Double, measurer: TextMeasurer, finger: Offset?) {
    val r = model.r
    // stand
    val ph = G.baseY - G.pivot.y
    drawRoundRect(Brush.horizontalGradient(listOf(colorHex(0xe0a64e), colorHex(0x8a5a22), colorHex(0x5e3a14)), G.pivot.x - 9, G.pivot.x + 9),
        Offset(G.pivot.x - 9, G.pivot.y), Size(18f, ph), CornerRadius(6f))
    for (f in listOf(0.3f, 0.62f)) drawRoundRect(colorHex(0xf2c66c), Offset(G.pivot.x - 13, G.pivot.y + ph * f - 3.5f), Size(26f, 7f), CornerRadius(3.5f))
    val trap = Path().apply {
        val l = G.pivot.x - 65; val tp = G.baseY - 13; val rr = G.pivot.x + 65; val b = G.baseY + 13
        moveTo(l + 130 * 0.2f, tp); lineTo(rr - 130 * 0.2f, tp); lineTo(rr, b); lineTo(l, b); close()
    }
    drawPath(trap, Brush.verticalGradient(listOf(colorHex(0xb07a34), colorHex(0x6a4216)), G.baseY - 13, G.baseY + 13))
    drawRoundRect(colorHex(0x4a2c10), Offset(G.pivot.x - 80, G.baseY + 16 - 4.5f), Size(160f, 9f), CornerRadius(3f))
    // chains
    for (i in 0..1) {
        val p = Path()
        for (dx in listOf(-LB.panW / 2 + 6, 0f, LB.panW / 2 - 6)) { p.moveTo(ends[i].x, ends[i].y); p.lineTo(anchors[i].x + dx, anchors[i].y) }
        val dash = PathEffect.dashPathEffect(floatArrayOf(4f, 2.5f))
        drawPath(p, colorHex(0x3a2410), style = Stroke(3f, cap = StrokeCap.Round, pathEffect = dash))
        drawPath(p, colorHex(0xd9a95a).opacity(0.7f), style = Stroke(1.2f, cap = StrokeCap.Round, pathEffect = dash))
    }
    // bowls + the half-made move's chips
    for (side in 0..1) {
        drawBowl(Offset(anchors[side].x, anchors[side].y + 10))
        drawDeltaChip(model, side, Offset(anchors[side].x, anchors[side].y + 36), measurer)
    }
    // beam
    rotate(th.toFloat(), G.pivot) {
        val bw = G.arm * 2 + 26
        val tl = Offset(G.pivot.x - bw / 2, G.pivot.y - 7.5f)
        drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xffe39a), colorHex(0xd69a3c), colorHex(0x8a5a1e)), tl.y, tl.y + 15),
            tl, Size(bw, 15f), CornerRadius(7.5f))
        drawRoundRect(colorHex(0x5e3a12), tl, Size(bw, 15f), CornerRadius(7.5f), style = Stroke(2f))
    }
    for (i in 0..1) {
        val e = ends[i]
        drawCircle(Brush.radialGradient(0f to colorHex(0xfff0b8), 1f / 14f to colorHex(0xfff0b8), 1f to colorHex(0xb07a2a),
            center = Offset(e.x - 8, e.y - 8), radius = 14f), 8f, e)
        drawCircle(colorHex(0x5e3a12), 8f, e, style = Stroke(1.5f))
    }
    drawCircle(Brush.radialGradient(0f to colorHex(0xfff0b8), 2f / 22f to colorHex(0xfff0b8), 1f to colorHex(0xc8902e),
        center = Offset(G.pivot.x - 13, G.pivot.y - 13), radius = 22f), 13f, G.pivot)
    drawCircle(colorHex(0x5e3a12), 13f, G.pivot, style = Stroke(2f))
    // pieces on the pans
    for (side in 0..1) drawPanItems(model, side, anchors[side], t, phys, measurer)
    // the needle (examen)
    val level = abs(th) < 0.6 && abs(phys.om) < 4 && model.targetAngle == 0.0
    drawArc(colorHex(0x3a2410).opacity(0.55f), -120f, 60f, false, Offset(G.pivot.x - 35, G.pivot.y - 35), Size(70f, 70f),
        style = Stroke(5f, cap = StrokeCap.Round))
    drawRoundRect(colorHex(if (level) Lu.mint else 0xfff0b8), Offset(G.pivot.x - 2, G.pivot.y - 35 - 6), Size(4f, 12f), CornerRadius(2f))
    rotate(th.toFloat(), G.pivot) {
        val nt = Offset(G.pivot.x - 3, G.pivot.y - 17 - 17)
        if (level) glowRoundRect(nt, Size(6f, 34f), 3f, colorHex(Lu.mint), 6f)
        drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xfff0b8), colorHex(0xb07a2a)), nt.y, nt.y + 34), nt, Size(6f, 34f), CornerRadius(3f))
    }
    // the tray (basket of apples / rack of weights to ADD)
    if (r.tray && (model.stage == LibraModel.Stage.solve || model.stage == LibraModel.Stage.demo)) drawTray(r.apples, Offset(G.w / 2, G.trayY), measurer)
    // things in flight
    for (d in model.debris) {
        val e = max(0.0, t - d.t0).toFloat()
        val k = d.k
        if (k is LbK.balloon) {
            val a = max(0f, 1 - e * 3.5f)
            if (a > 0) scale(1 + e * 1.6f, d.p) { drawBalloon(k.n, d.p, measurer, a) }
        } else {
            val fall = min(0.5f * 1500 * e * e, max(0f, G.baseY + 30 - d.p.y))
            val c = Offset(d.p.x + d.vx * e, d.p.y + fall)
            val a = max(0f, 1 - max(0f, e - 0.45f) / 0.45f)
            if (a > 0) rotate(d.vx * e * 2, c) {
                drawGlyph(model, LbItem(d.id, k), Rect(c - Offset(LB.size(k).width / 2, LB.size(k).height / 2), LB.size(k)), t, phys, measurer, a)
            }
        }
    }
    // the handful under the finger
    val held = model.held
    if (finger != null && held.isNotEmpty()) {
        val p = panState(held)
        val c = Offset(finger.x, finger.y - 34)
        scale(1.12f, c) {
            for ((i, it) in held.withIndex()) {
                val o = Offset((i % 5) * 9f - (min(held.size, 5) - 1) * 4.5f, -(i / 5) * 9f)
                val sz = LB.size(it.k)
                val rc = Rect(c + o - Offset(sz.width / 2, sz.height / 2), sz)
                drawGlyph(model, it, rc.translate(0f, 6f), 0.0, phys, measurer, 0.25f, shadow = true)
                drawGlyph(model, it, rc, 0.0, phys, measurer, 1f)
            }
            if (held.size > 1 || p.s > 0) {
                val txt = termString(p, if (r.letter == "") "x" else r.letter)
                val st = luFont(16f).copy(color = Color.White)
                val m = measureTextPt(measurer, txt, st)
                val bw = m.width + 14
                val bh = m.height + 4
                drawRoundRect(Color.Black.opacity(0.6f), Offset(c.x - bw / 2, c.y - 40 - bh / 2), Size(bw, bh), CornerRadius(bh / 2))
                drawTextPt(measurer, txt, st, Offset(c.x, c.y - 40))
            }
        }
    }
}

/** A soft coloured glow behind a rounded rect (SwiftUI `.shadow(color:radius:)`), in points. */
private fun DrawScope.glowRoundRect(o: Offset, s: Size, r: Float, color: Color, blur: Float) {
    drawIntoCanvas { canvas ->
        val p = Paint()
        val fp = p.asFrameworkPaint()
        fp.isAntiAlias = true
        fp.color = color.copy(alpha = 0.004f).toArgb()
        fp.setShadowLayer(blur * drawContext.density.density, 0f, 0f, color.toArgb())
        canvas.drawRoundRect(o.x, o.y, o.x + s.width, o.y + s.height, r, r, p)
    }
}

private fun DrawScope.glowPath(path: Path, color: Color, blur: Float) {
    drawIntoCanvas { canvas ->
        val p = Paint()
        val fp = p.asFrameworkPaint()
        fp.isAntiAlias = true
        fp.color = color.copy(alpha = 0.004f).toArgb()
        fp.setShadowLayer(blur * drawContext.density.density, 0f, 0f, color.toArgb())
        canvas.drawPath(path, p)
    }
}

/** The pan: a gilt half-bowl with a bright rim (150 × 24, centred at `c`). */
private fun DrawScope.drawBowl(c: Offset) {
    val l = c.x - 75
    val tp = c.y - 12
    val bowl = Path().apply { moveTo(l, tp); lineTo(l + 150, tp); quadraticTo(l + 75, tp + 48, l, tp); close() }
    translate(0f, 3f) { drawPath(bowl, Color.Black.opacity(0.3f)) }
    drawRoundRect(Color.Black.opacity(0.3f), Offset(l, tp + 3), Size(150f, 6f), CornerRadius(3f))
    drawPath(bowl, Brush.verticalGradient(listOf(colorHex(0xf0c066), colorHex(0x8a5f1e)), tp, tp + 24))
    drawRoundRect(colorHex(0xf7d98c), Offset(l, tp), Size(150f, 6f), CornerRadius(3f))
}

/** Under each pan, while a move is half made: what has changed on it so far. */
private fun DrawScope.drawDeltaChip(model: LibraModel, side: Int, c: Offset, measurer: TextMeasurer) {
    if (model.leader == null || model.stage != LibraModel.Stage.solve || model.r.free) return
    val (dL, dR) = model.pendingDelta
    val dd = if (side == 0) dL else dR
    val same = dL == dR
    val txt = if (dd == LbPan.zero) "?" else chipTag(dd, model.r.letter)
    val st = luFont(17f).copy(color = colorHex(if (dd == LbPan.zero) Lu.ink else (if (same) Lu.mint else 0xffd27a)))
    val m = measureTextPt(measurer, txt, st)
    val bw = m.width + 20
    val bh = m.height + 6
    drawRoundRect(Color.Black.opacity(0.5f), Offset(c.x - bw / 2, c.y - bh / 2), Size(bw, bh), CornerRadius(bh / 2))
    drawTextPt(measurer, txt, st, c)
}

private fun DrawScope.drawPanItems(model: LibraModel, side: Int, a: Offset, t: Double, phys: LbPhys, measurer: TextMeasurer) {
    val arr = model.items(side)
    val sp = model.split
    if (sp != null && sp.ok) {
        drawSplitGroups(model, side, a, sp, t, phys, measurer)
    } else {
        for (pl in panLayout(arr, a)) drawGlyph(model, pl.it, pl.rect, t, phys, measurer, 1f)
        if (sp != null && !sp.ok) {
            // Dividers that can't make equal groups.
            for (i in 1 until sp.k) {
                drawRect(colorHex(0xff6a5a), Offset(a.x - LB.panW / 2 + LB.panW * i / sp.k - 1.25f, a.y - 34 - 35), Size(2.5f, 70f))
            }
        }
    }
    for (b in arr) {
        val k = b.k
        if (k !is LbK.balloon) continue
        val c0 = balloonCenter(side, a)
        val c = Offset(c0.x + sin(t * 1.1 + side).toFloat() * 3, c0.y + sin(t * 1.7 + side).toFloat() * 3)
        val tie = Offset(a.x + (if (side == 0) -54 else 54), a.y - 2)
        val string = Path().apply { moveTo(c.x, c.y + 30); quadraticTo((c.x + tie.x) / 2 + 8, (c.y + tie.y) / 2, tie.x, tie.y) }
        drawPath(string, Color.White.opacity(0.85f), style = Stroke(1.5f))
        drawBalloon(k.n, c, measurer, 1f)
    }
}

private fun DrawScope.drawSplitGroups(model: LibraModel, side: Int, a: Offset, sp: LbSplit, t: Double, phys: LbPhys, measurer: TextMeasurer) {
    val p = panState(model.items(side))
    val per = LbPan(p.s / sp.k, p.c / sp.k)
    val kinds = canonicalKinds(per, model.r.apples)
    val colW = LB.panW / sp.k
    val sc = min(1f, max(0.5f, colW / 52))
    val e = (t - sp.t0).toFloat()
    for (g in 0 until sp.k) {
        val cx = a.x - LB.panW / 2 + colW * (g + 0.5f)
        val items = kinds.withIndex().filter { it.value !is LbK.balloon }.map { LbItem(g * 1000 + it.index, it.value) }
        val fade = if (g == 0) 1f else max(0f, min(1f, 1 - (e - 0.55f) / 0.5f))
        for (pl in panLayout(items, Offset(cx, a.y), colW - 4, sc)) {
            val drop = if (g == 0) 0f else max(0f, e - 0.55f) * 60
            val c = Offset(pl.rect.center.x, pl.rect.center.y + drop)
            val full = LB.size(pl.it.k)
            if (fade > 0) scale(sc, c) {
                drawGlyph(model, pl.it, Rect(c - Offset(full.width / 2, full.height / 2), full), t, phys, measurer, fade)
            }
        }
        if (g > 0) {
            val la = max(0f, 1 - e)
            if (la > 0) drawRect(colorHex(Lu.mint).opacity(la), Offset(a.x - LB.panW / 2 + colW * g - 1, a.y - 30 - 30), Size(2f, 60f))
        }
    }
    if (per.c < 0) drawBalloon(-per.c, balloonCenter(side, a), measurer, 1f)
}

/** A piece drawn into its frame `rc` (points). */
private fun DrawScope.drawGlyph(model: LibraModel, it: LbItem, rc: Rect, t: Double, phys: LbPhys, measurer: TextMeasurer, alpha: Float,
                                shadow: Boolean = false) {
    val tint: Color? = if (shadow) Color.Black else null
    when (val k = it.k) {
        LbK.sack -> {
            val swing = sin(t * 10 + it.id) * min(8.0, abs(phys.om) * 0.35)
            val poke = max(0.0, 1 - (t - model.kick) / 0.6)
            val deg = swing + sin(t * 26) * 7 * poke + sin(t * 1.3 + it.id) * 1.2
            val c = rc.center
            rotate(deg.toFloat(), Offset(c.x, c.y + 22)) {
                drawSack(if (model.revealed) "${model.r.x}" else model.r.letter, c, 44f, model.revealed, measurer, alpha, tint)
            }
        }
        LbK.ten -> drawTen(rc, measurer, alpha, tint)
        LbK.one -> drawOne(rc, measurer, alpha, tint)
        LbK.apple -> if (tint == null) drawTextPt(measurer, "🍎", sysFont(22f), rc.center, alpha = alpha)
        else drawCircle(tint, 10f, rc.center, alpha = alpha)
        is LbK.balloon -> drawBalloon(k.n, rc.center, measurer, alpha)
    }
}

/** A tied burlap sack with a tag, `size` square, centred at `c`. */
private fun DrawScope.drawSack(label: String, c: Offset, size: Float, glow: Boolean, measurer: TextMeasurer, alpha: Float, tint: Color?) {
    val r = Rect(c.x - size / 2, c.y - size / 2, c.x + size / 2, c.y + size / 2)
    val p = Path().apply {
        moveTo(r.center.x - r.width * 0.16f, r.top + r.height * 0.26f)
        lineTo(r.center.x - r.width * 0.26f, r.top)
        lineTo(r.center.x + r.width * 0.26f, r.top)
        lineTo(r.center.x + r.width * 0.16f, r.top + r.height * 0.26f)
        quadraticTo(r.right + r.width * 0.08f, r.center.y + r.height * 0.1f, r.center.x + r.width * 0.36f, r.bottom)
        lineTo(r.center.x - r.width * 0.36f, r.bottom)
        quadraticTo(r.left - r.width * 0.08f, r.center.y + r.height * 0.1f, r.center.x - r.width * 0.16f, r.top + r.height * 0.26f)
        close()
    }
    if (tint != null) { drawPath(p, tint, alpha = alpha); return }
    if (glow) glowPath(p, colorHex(Lu.mint), 8f)
    drawPath(p, Brush.verticalGradient(listOf(colorHex(0xe8c890), colorHex(0xa98450)), r.top, r.bottom), alpha = alpha)
    drawPath(p, colorHex(0x5e4320), alpha = alpha, style = Stroke(1.5f))
    drawRoundRect(colorHex(0x7a5228), Offset(c.x - size * 0.21f, c.y - size * 0.24f - size * 0.04f), Size(size * 0.42f, size * 0.08f),
        CornerRadius(size * 0.04f), alpha = alpha)
    val base: TextStyle = if (label == "x") luSerif(size * 0.46f, FontWeight.Black).copy(fontStyle = FontStyle.Italic)
    else luFont(size * (if (label.length > 2) 0.3f else 0.4f))
    var st = base.copy(color = colorHex(0x2b1606))
    // lineLimit(1).minimumScaleFactor(0.7) in a size × 0.8 frame
    val m = measureTextPt(measurer, label, st)
    if (m.width > size * 0.8f) st = st.copy(fontSize = st.fontSize * max(0.7f, size * 0.8f / m.width))
    drawTextPt(measurer, label, st, Offset(c.x, c.y + size * 0.12f), alpha = alpha)
}

/** A tall gilt 10-bar (ten cubes' worth), its number stamped up the side. */
private fun DrawScope.drawTen(rc: Rect, measurer: TextMeasurer, alpha: Float, tint: Color?) {
    val w = rc.width
    val h = rc.height
    val cr = CornerRadius(w * 0.25f)
    if (tint != null) { drawRoundRect(tint, rc.topLeft, rc.size, cr, alpha = alpha); return }
    drawRoundRect(Brush.horizontalGradient(listOf(colorHex(0xffe39a), colorHex(0xc58b2e), colorHex(0x8a5a1e)), rc.left, rc.right),
        rc.topLeft, rc.size, cr, alpha = alpha)
    drawRoundRect(colorHex(0x4a2c10), rc.topLeft, rc.size, cr, alpha = alpha, style = Stroke(1.2f))
    val inner = h - 2 * h * 0.06f
    for (i in 0 until 4) {
        val y = rc.top + h * 0.06f + inner * (i + 0.5f) / 4
        drawRect(colorHex(0x6a4216).opacity(0.35f), Offset(rc.left, y - 0.5f), Size(w, 1f), alpha = alpha)
    }
    rotate(-90f, rc.center) { drawTextPt(measurer, "10", luFont(w * 0.62f).copy(color = colorHex(0x2b1606)), rc.center, alpha = alpha) }
}

/** A small bronze 1-cube. */
private fun DrawScope.drawOne(rc: Rect, measurer: TextMeasurer, alpha: Float, tint: Color?) {
    val s = min(rc.width, rc.height)
    val o = Offset(rc.center.x - s / 2, rc.center.y - s / 2)
    val cr = CornerRadius(s * 0.2f)
    if (tint != null) { drawRoundRect(tint, o, Size(s, s), cr, alpha = alpha); return }
    drawRoundRect(Brush.linearGradient(listOf(colorHex(0xe8a865), colorHex(0x8a5426)), o, o + Offset(s, s)), o, Size(s, s), cr, alpha = alpha)
    drawRoundRect(colorHex(0x4a2c10), o, Size(s, s), cr, alpha = alpha, style = Stroke(1.2f))
    drawTextPt(measurer, "1", luFont(s * 0.6f).copy(color = colorHex(0x2b1606)), rc.center, alpha = alpha)
}

/** A red balloon that lifts `n`, its 50 × 60 frame centred at `c`. */
private fun DrawScope.drawBalloon(n: Int, c: Offset, measurer: TextMeasurer, alpha: Float) {
    val ec = Offset(c.x, c.y - 3)
    val tl = Offset(ec.x - 24, ec.y - 27)
    drawOval(Brush.radialGradient(0f to colorHex(0xffa898), 2f / 32f to colorHex(0xffa898), 1f to colorHex(0xd8352a),
        center = Offset(tl.x + 48 * 0.35f, tl.y + 54 * 0.3f), radius = 32f), tl, Size(48f, 54f), alpha = alpha)
    val tri = Path().apply { moveTo(c.x, c.y + 27 - 3.5f); lineTo(c.x + 4.5f, c.y + 27 + 3.5f); lineTo(c.x - 4.5f, c.y + 27 + 3.5f); close() }
    drawPath(tri, colorHex(0xb82a20), alpha = alpha)
    val s1 = luFont(13f, Heavy).copy(color = Color.White)
    val s2 = luFont(22f).copy(color = Color.White)
    val m1 = measureTextPt(measurer, "lifts", s1)
    val m2 = measureTextPt(measurer, "$n", s2)
    val th = m1.height + m2.height - 3
    val top = c.y - 3 - th / 2
    drawTextPt(measurer, "lifts", s1, Offset(c.x, top + m1.height / 2), alpha = alpha)
    drawTextPt(measurer, "$n", s2, Offset(c.x, top + m1.height - 3 + m2.height / 2), alpha = alpha)
}

/** The basket of apples / the rack of weights to ADD from (220 × 78 at `c`). */
private fun DrawScope.drawTray(apples: Boolean, c: Offset, measurer: TextMeasurer) {
    val o = Offset(c.x - 110, c.y - 39)
    drawRoundRect(Brush.verticalGradient(listOf(colorHex(0x8a5a2b), colorHex(0x5e3a18)), o.y, o.y + 78), o, Size(220f, 78f), CornerRadius(14f))
    drawRoundRect(colorHex(0x3a220c), o, Size(220f, 78f), CornerRadius(14f), style = Stroke(2f))
    if (apples) {
        val basket = measureTextPt(measurer, "🧺", sysFont(44f))
        val a2 = measureTextPt(measurer, "🍎🍎", sysFont(18f))
        val a3 = measureTextPt(measurer, "🍎🍎🍎", sysFont(18f))
        val dragSt = luFont(13f, Heavy).copy(color = colorHex(0xf3e2c0).opacity(0.8f))
        val drag = measureTextPt(measurer, "drag", dragSt)
        val colW = max(a2.width, a3.width)
        val total = basket.width + 10 + colW + 10 + drag.width
        var x = c.x - total / 2
        drawTextPt(measurer, "🧺", sysFont(44f), Offset(x + basket.width / 2, c.y)); x += basket.width + 10
        val sh = a2.height + a3.height - 4
        drawTextPt(measurer, "🍎🍎", sysFont(18f), Offset(x + colW / 2, c.y - sh / 2 + a2.height / 2))
        drawTextPt(measurer, "🍎🍎🍎", sysFont(18f), Offset(x + colW / 2, c.y - sh / 2 + a2.height - 4 + a3.height / 2)); x += colW + 10
        drawTextPt(measurer, "drag", dragSt, Offset(x + drag.width / 2, c.y))
    } else {
        // HStack(spacing: 30) { 1 (30 × 30), 10 (20 × 58) }
        val total = 30f + 30 + 20
        val l = c.x - total / 2
        drawOne(Rect(l, c.y - 15, l + 30, c.y + 15), measurer, 1f, null)
        drawTen(Rect(l + 60, c.y - 29, l + 80, c.y + 29), measurer, 1f, null)
        drawTextPt(measurer, "add", luFont(13f, Heavy).copy(color = colorHex(0xf3e2c0).opacity(0.75f)), Offset(c.x + 82, c.y + 22))
    }
}

// MARK: Words and buttons (above the scene)

/** A test/accessibility handle on a loose piece (a 1 or an apple) of a pan, or its lone 10. */
@Composable
private fun PieceMarker(model: LibraModel, side: Int) {
    val a = model.geo.anchor[side]
    val placed = panLayout(model.items(side), a)
    val pl = placed.lastOrNull { it.it.k == LbK.one || it.it.k == LbK.apple }
    val (p, label, id) = if (pl != null) Triple(pl, if (pl.it.k == LbK.apple) "An apple" else "A 1 weight", "libra.pan$side.piece")
    else placed.firstOrNull { it.it.k == LbK.ten }?.let { Triple(it, "A 10 weight", "libra.pan$side.ten") } ?: return
    Box(Modifier.position(p.rect.center.x, p.rect.center.y).size(p.rect.width.dp, p.rect.height.dp)
        .semantics { contentDescription = label }.testTag(id))
}

@Composable
private fun Controls(model: LibraModel, G: LbGeo) {
    val density = LocalDensity.current.density
    val r = model.r
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            HUDSpace(58f)
            Box(Modifier.width((G.w - 32).dp)) { Plaque(model) }
        }

        val v = model.verdict
        val lastV = remember { arrayOf<LbVerdict?>(null) }
        if (v != null) lastV[0] = v
        AnimatedVisibility(v != null, modifier = Modifier.position(G.w / 2, G.pivot.y + 96),
            enter = fadeIn(swiftSpring(0.35, 0.75)) + scaleIn(swiftSpring(0.35, 0.75), 0.5f),
            exit = fadeOut(swiftSpring(0.35, 0.75)) + scaleOut(swiftSpring(0.35, 0.75), 0.5f)) {
            AnimatedContent(targetState = v ?: lastV[0] ?: LbVerdict("", false),
                transitionSpec = { (fadeIn(swiftSpring(0.35, 0.75)) + scaleIn(swiftSpring(0.35, 0.75), 0.5f)) togetherWith
                    (fadeOut(swiftSpring(0.35, 0.75)) + scaleOut(swiftSpring(0.35, 0.75), 0.5f)) using androidx.compose.animation.SizeTransform(clip = false) },
                contentKey = { it.text }, label = "verdict") { vv ->
                LuText(vv.text, luFont(if (vv.text.length > 14) 19f else 26f), colorHex(if (vv.good) Lu.gold else 0xffd0c0), maxLines = 1,
                    modifier = Modifier
                        .drawBehind {
                            val cr = CornerRadius(size.height / 2)
                            drawRoundRect(Color.Black.opacity(0.5f), Offset(0f, 2 * density), size, cr)
                            drawRoundRect(Color.Black.opacity(0.55f), cornerRadius = cr)
                        }
                        .padding(horizontal = 14.dp, vertical = 5.dp))
            }
        }

        AnimatedVisibility(!r.free && model.lines.isNotEmpty(), modifier = Modifier.position(G.w / 2, G.slateY),
            enter = fadeIn(easeOut(0.25)), exit = fadeOut(easeOut(0.25))) {
            Box(Modifier.width(min(G.w - 40, 360f).dp)) { Slate(model) }
        }

        AnimatedVisibility(model.leader != null && model.stage == LibraModel.Stage.solve, modifier = Modifier.position(G.w / 2, G.baseY + 2),
            enter = fadeIn(easeOut(0.25)), exit = fadeOut(easeOut(0.25))) {
            Row(
                Modifier
                    .pressDip("Put it back", scale = 0.9f) { model.undoPending() }
                    .testTag("libra.putback")
                    .height(40.dp)
                    .drawBehind { drawRoundRect(colorHex(0xf3e2c0), cornerRadius = CornerRadius(size.height / 2)) }
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Symbol("arrow.uturn.backward", 15f, colorHex(Lu.inkDark), weight = Heavy)
                LuText("Put it back", luFont(15f, Heavy), colorHex(Lu.inkDark), maxLines = 1)
            }
        }

        Bottom(model, G)
    }
}

@Composable
private fun Plaque(model: LibraModel) {
    val p = prompt(model)
    LuText(p, luSerif(if (p.length > 30) 19f else 22f, FontWeight.Black), colorHex(0x3a2410), maxLines = 2, minimumScaleFactor = 0.7f,
        align = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("libra.prompt")
            .drawBehind {
                val k = density
                val cr = CornerRadius(10 * k)
                drawRoundRect(Color.Black.opacity(0.35f), Offset(0f, 4 * k), size, cr)
                drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xf6edd8), colorHex(0xdccba5))), cornerRadius = cr)
                drawRoundRect(colorHex(0x9c7b33), cornerRadius = cr, style = Stroke(3 * k))
            }
            .heightIn(min = 48.dp)
            .padding(vertical = 8.dp, horizontal = 14.dp)
            .wrapContentSize(Alignment.Center))
}

private fun prompt(model: LibraModel): String {
    val r = model.r
    val x = r.letter
    return when (model.stage) {
        LibraModel.Stage.write -> "Which equation does the scale show?"
        LibraModel.Stage.naming -> if (r.apples) "The sack is alone! How many apples is it?" else "The sack is alone! What is $x?"
        LibraModel.Stage.done -> if (r.free) "Just right!" else "Solved!"
        LibraModel.Stage.demo -> if (r.free) "Watch: the same on each pan balances" else "Watch: the same move on both pans"
        LibraModel.Stage.solve -> {
            if (r.free) return "Make it balance — add apples!"
            if (model.split != null) return "Splitting both pans…"
            val ld = model.leader
            if (ld != null) {
                val (dL, dR) = model.pendingDelta
                val need = (if (ld == 0) dL else dR) - (if (ld == 0) dR else dL)
                val other = model.items(1 - ld)
                val ones = other.count { it.k == LbK.one }
                val tens = other.count { it.k == LbK.ten }
                if (need.c < 0 && ones < (-need.c) % 10 && tens > 0) return "Tap a 10 to break it into ones"
                return "Now do the same to the other pan!"
            }
            val (l, rr) = model.base
            if (l.c < 0 || rr.c < 0) {
                return if (model.d < 10) "🎈 lifts! Pop it — then add the same to the other pan" else "Do the same to both pans — get $x alone"
            }
            if (r.split && model.d < 6 && ((l.s > 1 && l.c == 0 && rr.s == 0) || (rr.s > 1 && rr.c == 0 && l.s == 0))) {
                return "Split both pans into equal groups"
            }
            if (r.apples) return "Take the same apples off BOTH pans"
            if (model.d < 4.5) "Take the same off BOTH pans — get $x alone" else "Do the same to both pans — get $x alone"
        }
    }
}

/** The last two lines with the move that joins them written between, as on a board. */
@Composable
private fun Slate(model: LibraModel) {
    val shown = model.lines.takeLast(2)
    Column(
        Modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = model.lines.joinToString("; ") { if (it.tag.isEmpty()) it.eq else "${it.tag}, ${it.eq}" }
            }
            .testTag("libra.slate")
            .drawBehind {
                val k = density
                val cr = CornerRadius(10 * k)
                drawRoundRect(Color.Black.opacity(0.18f), Offset(0f, 3 * k), size, cr)
                drawRoundRect(colorHex(0x24302a), cornerRadius = cr)
                drawRoundRect(colorHex(0x8a5a2b), cornerRadius = cr, style = Stroke(5 * k))
            }
            .padding(vertical = 8.dp, horizontal = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        shown.forEachIndexed { i, ln ->
            val last = i == shown.size - 1
            if (i > 0 && ln.tag.isNotEmpty()) {
                LuText("↓  " + ln.tag, luFont(17f, Heavy), colorHex(Lu.gold), maxLines = 1, minimumScaleFactor = 0.95f)
            }
            LuText(ln.eq, luSerif(if (last) 26f else 20f, FontWeight.Black), colorHex(0xf4efe2).opacity(if (last) 1f else 0.7f),
                maxLines = 1, minimumScaleFactor = 0.8f)
        }
    }
}

private enum class LbPanel { write, naming, split, none }

private fun panel(model: LibraModel): LbPanel {
    val st = model.stage
    if (model.eqChoices.isNotEmpty() && model.lines.isEmpty() && (st == LibraModel.Stage.write || st == LibraModel.Stage.demo)) return LbPanel.write
    if (model.numChoices.isNotEmpty() && !model.r.free && (st == LibraModel.Stage.naming || st == LibraModel.Stage.done ||
            (st == LibraModel.Stage.demo && model.picked != null))) return LbPanel.naming
    if (st == LibraModel.Stage.solve && model.r.split) return LbPanel.split
    return LbPanel.none
}

/** A gilt answer tile's background (hard shadow, fill, rim), drawn behind. */
private fun Modifier.lbTile(fill: Color, rim: Int, radius: Float, rimW: Float = 2.5f): Modifier = drawBehind {
    val k = density
    val cr = CornerRadius(radius * k)
    drawRoundRect(Color.Black.opacity(0.35f), Offset(0f, 4 * k), size, cr)
    drawRoundRect(fill, cornerRadius = cr)
    drawRoundRect(colorHex(rim), cornerRadius = cr, style = Stroke(rimW * k))
}

@Composable
private fun Bottom(model: LibraModel, G: LbGeo) {
    AnimatedContent(targetState = panel(model), transitionSpec = { fadeIn(easeOut(0.25)) togetherWith fadeOut(easeOut(0.25)) },
        modifier = Modifier.fillMaxSize(), label = "panel") { pn -> BottomPanel(model, G, pn) }
}

@Composable
private fun BottomPanel(model: LibraModel, G: LbGeo, pn: LbPanel) {
    val r = model.r
    Box(Modifier.fillMaxSize()) {
    when (pn) {
        LbPanel.write -> {
            Column(Modifier.position(G.w / 2, G.h - 112).width(min(G.w - 48, 360f).dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                model.eqChoices.forEachIndexed { i, eq ->
                    val shown = model.picked != null
                    val hex = if (shown && i == model.eqRight) Lu.mint else (if (model.picked == i) Lu.coral else 0xf6edd8)
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .pressDip(eq, scale = 0.9f) { model.write(i) }
                            .testTag("libra.eq.$i")
                            .lbTile(colorHex(hex), 0x9c7b33, 12f)
                            .answerMark(right = shown && i == model.eqRight, wrong = model.picked == i && i != model.eqRight),
                        contentAlignment = Alignment.Center,
                    ) {
                        LuText(eq, luSerif(26f, FontWeight.Black), colorHex(0x2b1606), maxLines = 1, minimumScaleFactor = 0.7f)
                    }
                }
            }
        }
        LbPanel.naming -> {
            Row(Modifier.position(G.w / 2, G.h - 70), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                LuText("${r.letter} =", luSerif(30f, FontWeight.Black), colorHex(0xf6edd8), maxLines = 1)
                for (v in model.numChoices) {
                    val hex = if (model.stage != LibraModel.Stage.naming && v == r.x) Lu.mint else (if (model.picked == v) Lu.coral else 0xf6edd8)
                    Box(
                        Modifier
                            .size(76.dp, 64.dp)
                            .pressDip("${r.letter} equals $v", enabled = model.stage == LibraModel.Stage.naming, scale = 0.9f) { model.name(v) }
                            .testTag("libra.num.$v")
                            .lbTile(colorHex(hex), 0x9c7b33, 14f)
                            .answerMark(right = model.stage != LibraModel.Stage.naming && v == r.x, wrong = model.picked == v && v != r.x),
                        contentAlignment = Alignment.Center,
                    ) { LuText("$v", luFont(30f), colorHex(0x2b1606), maxLines = 1) }
                }
            }
        }
        LbPanel.split -> {
            val off = model.leader != null || model.split != null
            Row(
                Modifier
                    .position(G.w / 2, G.h - 58)
                    .drawBehind {
                        val k = density
                        val cr = CornerRadius(16 * k)
                        drawRoundRect(colorHex(0x3c1a14).opacity(0.8f), cornerRadius = cr)
                        drawRoundRect(colorHex(0x9c7b33), cornerRadius = cr, style = Stroke(2 * k))
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy((-2).dp)) {
                    LuText("SPLIT BOTH", luFont(13f, Heavy), colorHex(0xf3e2c0), maxLines = 1)
                    LuText("into groups", luFont(13f, FontWeight.Bold), colorHex(0xf3e2c0), maxLines = 1)
                }
                for (k in 2..5) {
                    Box(
                        Modifier
                            .size(54.dp, 50.dp)
                            .alpha(if (off) 0.5f else 1f)
                            .pressDip("Split both pans into $k groups", enabled = !off, scale = 0.9f) { model.doSplit(k) }
                            .testTag("libra.split.$k")
                            .drawBehind {
                                val kk = density
                                val cr = CornerRadius(12 * kk)
                                drawRoundRect(Color.Black.opacity(0.35f), Offset(0f, 4 * kk), size, cr)
                                drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xffe08a), colorHex(Lu.gold))), cornerRadius = cr)
                                drawRoundRect(colorHex(0x7a5a12), cornerRadius = cr, style = Stroke(2.5f * kk))
                            },
                        contentAlignment = Alignment.Center,
                    ) { LuText("$k", luFont(26f), colorHex(0x2b1606), maxLines = 1) }
                }
            }
        }
        LbPanel.none -> Spacer(Modifier.size(0.dp))
    }
}
}
