package com.timpsonlyceum.ludus.games.colosseum

import com.timpsonlyceum.ludus.core.LudusDice
import com.timpsonlyceum.ludus.core.dicePick
import com.timpsonlyceum.ludus.core.diceShuffled
import com.timpsonlyceum.ludus.core.fadeLayer
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.timpsonlyceum.ludus.core.AnswerVerdict
import com.timpsonlyceum.ludus.core.CVDSafe
import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.core.GameSpec
import com.timpsonlyceum.ludus.core.Heavy
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.core.PtCanvas
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.SfxKind
import com.timpsonlyceum.ludus.core.SwatchPattern
import com.timpsonlyceum.ludus.core.Symbol
import com.timpsonlyceum.ludus.core.answerMark
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.linear
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.luShade
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.rounded
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.core.shadow
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.HUDSpace
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

// MARK: - Mosaic Mender  (Brain Benders · patterns) — ColosseumMosaicView.swift
//
// Mus the mouse dashes across the Emperor's mosaic floor and pinches a tile! Work out the pattern
// and drag the right tile from the basket up into the gap (or just tap it). The right one clicks
// in with a sparkle; a wrong one pops back out and the right tile glides in, so the answer shows.
//
// Difficulty is continuous (`d`). Pattern KINDS fade in by `tier` and older kinds stay as review:
//   d 1 A B A B · 2.2 units of three · 3.4 growing dots / turning tiles · 4.4 Roman numerals ·
//   5.4 two rules at once · 6.2 3 × 3 grids · 7 skip-counting numerals, Latin squares ·
//   7.8 mirror mosaics of lopsided tiles · 8.8 four-way mirrors and the hardest numerals;
//   from d 8.4 some rounds have TWO gaps. Every puzzle is checked as it's made (`mCheck`).

// MARK: Tiles

private data class MTile(
    val shape: Int,          // 0 circle, 1 square, 2 triangle, 3 diamond, 4 half, 5 star, 6 dots, 7 flag, 8 numeral
    val colour: Int,         // index into mColours
    val rot: Int = 0,        // quarter turns clockwise (triangle, half, flag)
    val flip: Boolean = false, // flag only: drawn mirror-image (before the turn)
    val pips: Int = 0,       // dots (shape 6) or the number on a numeral (shape 8)
)

private val mColours = listOf(CVDSafe.red, CVDSafe.blue, CVDSafe.yellow, CVDSafe.green, 0x2f2a33)
private val mPatterns = listOf(SwatchPattern.stripes, SwatchPattern.dots, SwatchPattern.plain, SwatchPattern.chevrons, SwatchPattern.plain)
private val mColourWords = listOf("red", "blue", "yellow", "green", "black")
private val mPlainShapes = listOf(0, 1, 3, 5)        // never turned (a star stays upright)
private val mTurnShapes = listOf(2, 4, 7)            // lopsided: turning — and mirroring — shows

private fun mRandom(shapes: List<Int> = mPlainShapes): MTile = MTile(shapes.dicePick()!!, LudusDice.int((0) until (mColours.size)))

/** A lopsided tile in a random pose (a triangle only on its side, so a mirror moves it). */
private fun mLopsided(colour: Int? = null): MTile {
    val s = mTurnShapes.dicePick()!!
    var t = MTile(s, colour ?: LudusDice.int((0) until (mColours.size)))
    t = t.copy(rot = if (s == 2) listOf(1, 3).dicePick()!! else LudusDice.int((0) until (4)))
    if (s == 7) t = t.copy(flip = LudusDice.coin())
    return t
}

/** The tile reflected left↔right. */
private fun mH(t: MTile): MTile = when (t.shape) {
    2 -> t.copy(rot = (4 - t.rot) % 4)
    4 -> t.copy(rot = (7 - t.rot) % 4)
    7 -> t.copy(rot = (4 - t.rot) % 4, flip = !t.flip)
    else -> t
}

/** The tile reflected top↔bottom (= a half-turn after a left↔right mirror). */
private fun mV(t: MTile): MTile = when (t.shape) {
    2 -> t.copy(rot = (6 - t.rot) % 4)
    4 -> t.copy(rot = (5 - t.rot) % 4)
    7 -> t.copy(rot = (6 - t.rot) % 4, flip = !t.flip)
    else -> t
}

private fun mRoman(n0: Int): String {
    if (n0 <= 0) return "–"
    val table = listOf(100 to "C", 90 to "XC", 50 to "L", 40 to "XL", 10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I")
    var n = n0
    val out = StringBuilder()
    for ((v, s) in table) while (n >= v) { out.append(s); n -= v }
    return out.toString()
}

/** How a puzzle's tiles are tied together — what the fit check tests. */
private enum class MRule { row, grid, latin, mirror, quad }

private data class MPuzzle(
    val rows: Int, val cols: Int,
    val tiles: List<MTile>,
    val gaps: List<Int>,                 // one, or two (filled in this order)
    val rule: MRule = MRule.row,
    val hint: Boolean = false,           // numerals also show small digits
) {
    val mirror: Boolean get() = rule == MRule.mirror || rule == MRule.quad
    fun answer(k: Int): MTile = tiles[gaps[k]]
}

// MARK: The fit check

private fun mPeriodic(v: List<Int>): Boolean {
    val n = v.size
    for (q in 1..max(1, n / 2)) if ((q until n).all { v[it] == v[it - q] }) return true
    return false
}

private fun mNumberRow(v: List<Int>): Boolean {
    val n = v.size
    if (n < 3) return true
    val d = (1 until n).map { v[it] - v[it - 1] }
    if (d.toSet().size == 1) return true
    if ((2 until n).all { d[it - 1] - d[it - 2] == d[1] - d[0] }) return true
    if ((2 until n).all { v[it] == v[it - 1] + v[it - 2] }) return true
    for (k in 2..3) {
        if ((1 until n).all { v[it] == v[it - 1] * k }) return true
        if ((1 until n).all { v[it - 1] == v[it] * k }) return true
    }
    return mPeriodic(v)
}

private fun mTurnRow(o: List<Int>): Boolean {
    if (o.map { it / 4 }.toSet().size == 1) {
        val r = o.map { it % 4 }
        val s = (r[1] - r[0] + 4) % 4
        if ((1 until r.size).all { (r[it] - r[it - 1] + 4) % 4 == s }) return true
    }
    return mPeriodic(o)
}

private fun mGridFits(v: List<Int>, rows: Int, cols: Int, additive: Boolean, mod: Int? = null): Boolean {
    fun at(r: Int, c: Int) = v[r * cols + c]
    val rowConst = (0 until rows).all { r -> (0 until cols).all { at(r, it) == at(r, 0) } }
    val colConst = (0 until cols).all { c -> (0 until rows).all { at(it, c) == at(0, c) } }
    if (rowConst || colConst) return true
    if (!additive) return false
    if (mod != null) {
        val m = mod
        if (v.map { it / 4 }.toSet().size != 1) return false
        val dx = (at(0, 1) - at(0, 0) + m) % m
        val dy = (at(1, 0) - at(0, 0) + m) % m
        return (0 until rows).all { r -> (0 until cols).all { c -> ((at(r, c) - at(0, 0) - c * dx - r * dy) % m + m) % m == 0 } }
    }
    val dx = at(0, 1) - at(0, 0)
    val dy = at(1, 0) - at(0, 0)
    return (0 until rows).all { r -> (0 until cols).all { c -> at(r, c) == at(0, 0) + c * dx + r * dy } }
}

private fun mFeatureFits(p: MPuzzle, f: (MTile) -> Int, domain: IntRange, kind: Int): List<List<Int>> {
    val v = p.tiles.map(f).toMutableList()
    val out = ArrayList<List<Int>>()
    fun test(): Boolean {
        if (p.rule == MRule.row) {
            return when (kind) { 2 -> mTurnRow(v); 3 -> mNumberRow(v); else -> mPeriodic(v) }
        }
        return mGridFits(v, p.rows, p.cols, kind >= 2, if (kind == 2) 4 else null)
    }
    if (p.gaps.size == 1) {
        for (a in domain) { v[p.gaps[0]] = a; if (test()) out.add(listOf(a)) }
    } else {
        for (a in domain) for (b in domain) {
            v[p.gaps[0]] = a; v[p.gaps[1]] = b
            if (test()) out.add(listOf(a, b))
        }
    }
    return out
}

/** Every tile a gap could hold in a mirror / Latin check. */
private val mUniverse: List<MTile> = run {
    val u = ArrayList<MTile>()
    for (c in mColours.indices) {
        for (s in mPlainShapes) u.add(MTile(s, c))
        for (r in 0 until 4) {
            u.add(MTile(2, c, r)); u.add(MTile(4, c, r)); u.add(MTile(7, c, r)); u.add(MTile(7, c, r, flip = true))
        }
    }
    u
}

private fun mWholeFits(p: MPuzzle, t: List<MTile>): Boolean {
    val R = p.rows
    val C = p.cols
    return when (p.rule) {
        MRule.latin -> {
            val set0 = t.subList(0, C).toSet()
            if (set0.size != C) return false
            for (r in 0 until R) if (t.subList(r * C, (r + 1) * C).toSet() != set0) return false
            for (c in 0 until C) if ((0 until R).map { t[it * C + c] }.toSet().size != R) return false
            true
        }
        MRule.mirror, MRule.quad -> {
            for (r in 0 until R) for (c in 0 until C / 2) if (t[r * C + C - 1 - c] != mH(t[r * C + c])) return false
            if (p.rule == MRule.quad) {
                for (r in 0 until R / 2) for (c in 0 until C) if (t[(R - 1 - r) * C + c] != mV(t[r * C + c])) return false
            }
            true
        }
        else -> false
    }
}

/** True when every gap has exactly one tile that fits — the intended one. */
private fun mCheck(p: MPuzzle): Boolean {
    val want = p.gaps.map { p.tiles[it] }
    when (p.rule) {
        MRule.latin, MRule.mirror, MRule.quad -> {
            val t = p.tiles.toMutableList()
            var fits = 0
            if (p.gaps.size == 1) {
                for (a in mUniverse) { t[p.gaps[0]] = a; if (mWholeFits(p, t)) { fits += 1; if (a != want[0]) return false } }
            } else {
                for (a in mUniverse) for (b in mUniverse) {
                    t[p.gaps[0]] = a; t[p.gaps[1]] = b
                    if (mWholeFits(p, t)) { fits += 1; if (a != want[0] || b != want[1]) return false }
                }
            }
            return fits == 1
        }
        MRule.row, MRule.grid -> {
            val top = p.tiles.withIndex()
                .filter { !p.gaps.contains(it.index) && (it.value.shape == 6 || it.value.shape == 8) }
                .maxOfOrNull { it.value.pips }
            val checks: List<Triple<(MTile) -> Int, IntRange, Int>> = listOf(
                Triple({ t: MTile -> t.shape }, 0..8, 0),
                Triple({ t: MTile -> t.colour }, 0..(mColours.size - 1), 0),
                Triple({ t: MTile -> t.rot + (if (t.flip) 4 else 0) }, 0..7, 2),
                Triple({ t: MTile -> t.pips }, 0..(top?.let { it * 3 + 10 } ?: 0), 3),
            )
            for ((f, dom, kind) in checks) {
                val fits = mFeatureFits(p, f, dom, kind)
                if (!(fits.size == 1 && fits[0] == want.map(f))) return false
            }
            return true
        }
    }
}

// MARK: Pattern makers

private fun mDistinct(n: Int, shapes: Boolean): List<MTile> {
    val cs = mColours.indices.diceShuffled()
    val ss = mPlainShapes.diceShuffled()
    val one = ss[0]
    return (0 until n).map { i -> MTile(if (shapes) ss[i % ss.size] else one, cs[i % cs.size]) }
}

private fun rIn(a: Int, b: Int) = LudusDice.int((a) until (b + 1))

private fun mNumbers(band: Int): List<Int> = when (band) {
    0 -> { val s = rIn(1, 4); (0 until 6).map { s + it } }
    1 -> when (LudusDice.int((0) until (5))) {
        0 -> { val k = listOf(2, 5, 10).dicePick()!!; (0 until 6).map { k * (it + 1) } }
        1 -> { val s = listOf(10, 12, 15).dicePick()!!; (0 until 6).map { s - it } }
        2 -> { val s = listOf(1, 3).dicePick()!!; (0 until 5).map { s shl it } }
        3 -> { val s = listOf(48, 80, 64).dicePick()!!; (0 until 5).map { s shr it } }
        else -> { val k = 3; val s = rIn(1, 3); (0 until 6).map { s + k * it } }
    }
    else -> when (LudusDice.int((0) until (5))) {
        0 -> (1..6).map { it * it }
        1 -> (1..6).map { it * (it + 1) / 2 }
        2 -> listOf(1, 2, 3, 5, 8, 13)
        3 -> listOf(1, 3, 9, 27, 81)
        else -> { val s = rIn(1, 3); listOf(0, 1, 3, 6, 10, 15).map { s + it } }
    }
}

private fun mMake(m: ArcadeModel): MPuzzle {
    repeat(60) {
        var p = mMakeOne(m)
        // Two gaps at the top (grids, Latin squares and mirrors), from 8.4 up to half by 10.
        if (p.gaps.size == 1 && p.rows > 1 && m.chance(0.5, from = 8.4, to = 10.0)) {
            val first = p.gaps[0]
            val others = p.tiles.indices.filter { it != first }.diceShuffled()
            for (g in others.take(8)) {
                val q = p.copy(gaps = listOf(first, g).sorted())
                if (mCheck(q)) { p = q; break }
            }
        }
        if (mCheck(p)) return p
    }
    // A plain A B A B never fails the check.
    val u = mDistinct(2, true)
    return MPuzzle(1, 6, (0 until 6).map { u[it % 2] }, listOf(5))
}

private fun mMakeOne(m: ArcadeModel): MPuzzle {
    fun gapIn(n: Int, minIdx: Int): Int = if (m.chance(1.0, from = 2.0, to = 5.0)) LudusDice.int((minIdx) until (n)) else n - 1
    val hint = !m.chance(1.0, from = 5.6, to = 7.0)
    fun numerals(vals: List<Int>, minIdx: Int): MPuzzle? {
        if (!vals.all { mRoman(it).length <= 6 }) return null
        val c = LudusDice.int((0) until (mColours.size))
        val tiles = vals.map { MTile(8, c, pips = it) }
        return MPuzzle(1, tiles.size, tiles, listOf(gapIn(tiles.size, minIdx)), hint = hint)
    }
    when (m.tier(listOf(1.0, 2.2, 3.4, 4.4, 5.4, 6.2, 7.0, 7.8, 8.8))) {
        0 -> {   // A B A B A B
            val u = mDistinct(2, m.d < 1.6)
            val n = 6
            return MPuzzle(1, n, (0 until n).map { u[it % 2] }, listOf(gapIn(n, 2)))
        }
        1 -> {   // units of three
            val t = mDistinct(3, LudusDice.coin())
            val units = listOf(listOf(t[0], t[1], t[2]), listOf(t[0], t[0], t[1]), listOf(t[0], t[1], t[1]))
            val u = units.dicePick()!!
            val n = m.rampInt(6, 8, from = 2.2, to = 5.0)
            return MPuzzle(1, n, (0 until n).map { u[it % 3] }, listOf(gapIn(n, 3)))
        }
        2 -> {   // growing dots, or a turning tile
            val c = LudusDice.int((0) until (mColours.size))
            if (LudusDice.coin()) {
                val down = m.chance(0.5, from = 3.4, to = 6.0)
                val n = 5
                val start = if (down) 6 else rIn(1, 2)
                val tiles = (0 until n).map { MTile(6, c, pips = if (down) start - it else start + it) }
                return MPuzzle(1, n, tiles, listOf(gapIn(n, 2)))
            } else {
                var base = mLopsided(c)
                if (base.shape == 2) base = base.copy(rot = 0)
                val step = if (m.chance(0.5, from = 4.0, to = 7.0)) 3 else 1          // clockwise, or anticlockwise
                val n = 6
                val tiles = (0 until n).map { i -> base.copy(rot = (base.rot + step * i) % 4) }
                return MPuzzle(1, n, tiles, listOf(gapIn(n, 2)))
            }
        }
        3 -> {   // Roman numerals counting up
            return numerals(mNumbers(0).take(m.rampInt(5, 6, from = 4.4, to = 6.0)), 2)
                ?: MPuzzle(1, 5, (1..5).map { MTile(8, 1, pips = it) }, listOf(4), hint = hint)
        }
        4 -> {   // two rules at once
            val n = 8
            if (LudusDice.coin()) {
                val ss = mPlainShapes.diceShuffled().take(2)
                val cs = mColours.indices.diceShuffled().take(3)
                val tiles = (0 until n).map { MTile(ss[it % 2], cs[it % 3]) }
                return MPuzzle(1, n, tiles, listOf(LudusDice.int((6) until (n))))
            } else {
                val cs = mColours.indices.diceShuffled().take(2)
                var base = mLopsided()
                if (base.shape == 2) base = base.copy(rot = 0)
                val tiles = (0 until n).map { i -> base.copy(colour = cs[i % 2], rot = (base.rot + i) % 4) }
                return MPuzzle(1, n, tiles, listOf(LudusDice.int((4) until (n))))
            }
        }
        5 -> {   // 3 × 3: one rule across, one rule down
            val rows = 3
            val cols = 3
            val cs = mColours.indices.diceShuffled().take(3)
            val tiles: List<MTile>
            when (LudusDice.int((0) until (3))) {
                0 -> {
                    val ss = mPlainShapes.diceShuffled().take(rows)
                    tiles = (0 until 9).map { MTile(ss[it / cols], cs[it % cols]) }
                }
                1 -> {
                    var base = mLopsided()
                    if (base.shape == 2) base = base.copy(rot = 0)
                    val step = if (LudusDice.coin()) 1 else 3
                    tiles = (0 until 9).map { i -> base.copy(colour = cs[i / cols], rot = (base.rot + step * (i % cols)) % 4) }
                }
                else -> {
                    val a = rIn(1, 3)
                    val dx = rIn(1, 2)
                    val dy = listOf(2, 3, 4, 5).filter { it != dx }.dicePick()!!
                    val c = LudusDice.int((0) until (mColours.size))
                    val t2 = (0 until 9).map { MTile(8, c, pips = a + (it % cols) * dx + (it / cols) * dy) }
                    return MPuzzle(rows, cols, t2, listOf(LudusDice.int((0) until (9))), MRule.grid, hint)
                }
            }
            return MPuzzle(rows, cols, tiles, listOf(LudusDice.int((0) until (9))), MRule.grid)
        }
        6 -> {   // numerals that skip, double, halve or count down — or a Latin square
            if (LudusDice.coin()) numerals(mNumbers(1), 2)?.let { return it }
            val n = m.rampInt(3, 4, from = 7.5, to = 9.5)
            val base = mDistinct(n, true)
            val dir = if (LudusDice.coin()) 1 else n - 1
            val tiles = (0 until n * n).map { i -> base[(i % n + (i / n) * dir) % n] }
            return MPuzzle(n, n, tiles, listOf(LudusDice.int((n) until (n * n))), MRule.latin)
        }
        7 -> {   // mirror of lopsided tiles: the right half reflects the left
            val rows = m.rampInt(3, 4, from = 8.0, to = 10.0)
            val tiles = MutableList(rows * 4) { MTile(0, 0) }
            for (r in 0 until rows) for (c in 0 until 2) {
                val t = if (LudusDice.unit() < 0.75) mLopsided() else mRandom()
                tiles[r * 4 + c] = t
                tiles[r * 4 + 3 - c] = mH(t)
            }
            val cands = tiles.indices.filter { tiles[it] != mH(tiles[it]) }
            val flags = cands.filter { tiles[it].shape == 7 }
            return MPuzzle(rows, 4, tiles, listOf((if (flags.isEmpty()) cands else flags).dicePick() ?: 0), MRule.mirror)
        }
        else -> {  // four-way mirror, or the hardest numerals
            if (LudusDice.coin()) numerals(mNumbers(2), 1)?.let { return it }
            val tiles = MutableList(16) { MTile(0, 0) }
            for (r in 0 until 2) for (c in 0 until 2) {
                val t = if (LudusDice.unit() < 0.8) mLopsided() else mRandom(listOf(0, 1, 3))   // no stars
                tiles[r * 4 + c] = t
                tiles[r * 4 + 3 - c] = mH(t)
                tiles[(3 - r) * 4 + c] = mV(t)
                tiles[(3 - r) * 4 + 3 - c] = mH(mV(t))
            }
            val cands = (0 until 16).filter { tiles[it] != mH(tiles[it]) || tiles[it] != mV(tiles[it]) }
            val flags = cands.filter { tiles[it].shape == 7 }
            return MPuzzle(4, 4, tiles, listOf((if (flags.isEmpty()) cands else flags).dicePick() ?: 0), MRule.quad)
        }
    }
}

/** Wrong tiles for the basket: the most tempting near-misses first, then one feature off. */
private fun mDecoys(p: MPuzzle, k: Int, close: Boolean): List<MTile> {
    val answers = p.gaps.map { p.tiles[it] }.toSet()
    val a = p.answer(0)
    val out = ArrayList<MTile>()
    fun add(t: MTile) { if (!answers.contains(t) && !out.contains(t) && out.size < k) out.add(t) }
    if (close) {
        when (p.rule) {
            MRule.mirror, MRule.quad -> for (g in p.gaps) { add(mH(p.tiles[g])); add(mV(p.tiles[g])) }
            else -> if (a.shape == 8 || a.shape == 6) {
                val i = p.gaps[0]
                if (p.rule == MRule.row && i >= 2) {
                    val t = a.copy(pips = p.tiles[i - 1].pips * 2 - p.tiles[i - 2].pips)
                    if (t.pips > 0) add(t)
                }
                for (dv in listOf(1, -1, 2, -2)) {
                    val t = a.copy(pips = a.pips + dv)
                    if (t.pips > 0 && (a.shape == 8 || t.pips <= 6)) add(t)
                }
            }
        }
        for (t in p.tiles.diceShuffled()) if (p.rule != MRule.mirror && p.rule != MRule.quad) add(t)
    }
    var tries = 0
    while (out.size < k && tries < 300) {
        tries += 1
        var t = p.answer(LudusDice.int((0) until (p.gaps.size)))
        val flips = if (close) 1 else 2
        var kinds = mutableListOf(0, 1)
        if (mTurnShapes.contains(t.shape)) kinds.add(2)
        if (t.shape == 6 || t.shape == 8) kinds = mutableListOf(3, 3, 0)
        for (kind in kinds.diceShuffled().take(flips)) {
            t = when (kind) {
                0 -> t.copy(colour = (t.colour + LudusDice.int((1) until (mColours.size))) % mColours.size)
                1 -> if (mTurnShapes.contains(t.shape)) t.copy(rot = (t.rot + rIn(1, 3)) % 4)
                else t.copy(shape = mPlainShapes.filter { it != t.shape }.dicePick()!!)
                2 -> if (t.shape == 7) t.copy(flip = !t.flip) else t.copy(rot = (t.rot + rIn(1, 3)) % 4)
                else -> t.copy(pips = if (t.shape == 6) max(1, min(6, t.pips + listOf(-2, -1, 1, 2).dicePick()!!))
                else max(1, t.pips + listOf(-3, -2, -1, 1, 2, 3).dicePick()!!))
            }
        }
        add(t)
    }
    return out
}

// MARK: - Model

private class MosaicModel : ArcadeModel(GameID.mosaicMender.rawValue) {
    var puzzle by mutableStateOf(MPuzzle(1, 6, List(6) { MTile(0, 0) }, listOf(5)))
    var basket by mutableStateOf(listOf<MTile>())
    var holeOpen by mutableStateOf(false)          // the mouse has taken the tile
    var mouseX by mutableStateOf(-0.2f)            // 0…1 across the mosaic
    var placed by mutableStateOf(mapOf<Int, MTile>())   // what sits in each gap now (by tile index)
    var current by mutableIntStateOf(0)            // which gap is being filled
    var bounced by mutableStateOf<MTile?>(null)    // a wrong tile popping back out
    var glowRight by mutableStateOf(false)
    var sparkle by mutableStateOf(false)
    var busy by mutableStateOf(true)
    var roundID by mutableIntStateOf(0)

    private var gen = 0

    init {
        if (LudusDebug.has("LUDUS_SELFCHECK")) mSelfCheck(this)
    }

    /** About 75 s a level for a child: 12, then 8 from IV. */
    override fun perLevel(level: Int): Int = if (level <= 3) 12 else 8
    override fun onBegin() = newRound()

    private fun later(s: Double, f: () -> Unit) {
        val g = gen
        Main.after(s) { if (gen == g && phase == Phase.playing) f() }
    }

    val gapIndex: Int? get() = if (current < puzzle.gaps.size) puzzle.gaps[current] else null
    val answer: MTile? get() = gapIndex?.let { puzzle.tiles[it] }

    fun newRound() {
        gen += 1
        val p = mMake(this)
        val answers = p.gaps.map { p.tiles[it] }.toSet().size
        // Six tiles fit a phone — five when they carry numerals, so XLVIII stays readable.
        val room = if (p.tiles.any { it.shape == 8 }) 5 else 6
        val k = min(room - answers, max(if (p.rows > 1) 2 else 1, rampInt(1, 4, to = 7.0)) + (p.gaps.size - 1))
        val decoys = mDecoys(p, k, chance(1.0, from = 2.0, to = 6.0))
        puzzle = p
        basket = (decoys + p.gaps.map { p.tiles[it] }.toSet().toList()).diceShuffled()
        holeOpen = true; placed = emptyMap(); current = 0; bounced = null; glowRight = false; sparkle = false
        mouseX = -0.25f
        busy = false
        roundID += 1
        // Mus the mouse scampers off with his loot (the tile's in his sack — no peeking!).
        later(0.2) {
            Sfx.play(SfxKind.whoosh, 0.5f)
            mouseX = 1.25f
        }
    }

    fun place(tile: MTile) {
        val gi = gapIndex ?: return
        val ans = answer ?: return
        if (phase != Phase.playing || busy) return
        busy = true
        val right = tile == ans
        val more = current + 1 < puzzle.gaps.size
        placed = placed + (gi to tile)
        Sfx.play(SfxKind.thud, 0.6f)
        if (right) {
            hit()
            if (more) {
                later(0.45) { current += 1; busy = false }
            } else {
                later(0.2) { sparkle = true; Sfx.play(SfxKind.sparkle) }
                later(1.3) { newRound() }
            }
        } else {
            val last = miss(delay = 2.2)
            later(0.6) { placed = placed - gi; bounced = tile; glowRight = true }
            later(1.3) { placed = placed + (gi to ans); Sfx.play(SfxKind.sparkle) }
            if (!last) {
                if (more) {
                    later(2.4) { current += 1; glowRight = false; bounced = null; busy = false }
                } else {
                    later(2.6) { newRound() }
                }
            }
        }
    }

    override fun botAct(correct: Boolean) {
        val ans = answer ?: return
        if (busy) return
        if (correct) place(ans) else place(basket.firstOrNull { it != ans } ?: ans)
    }
}

/** LUDUS_SELFCHECK=1: the mirror maths matches the drawn shapes; at every level, hundreds of rounds
 *  re-checked (one fitting tile per gap, answers in the basket, no decoy an answer, short numerals). */
private fun mSelfCheck(m: MosaicModel) {
    val outline = mapOf(
        2 to listOf(0.0 to -1.0, 1.0 to 1.0, -1.0 to 1.0),
        4 to listOf(-1.0 to -1.0, 1.0 to 1.0, -1.0 to 1.0),
        7 to listOf(-0.7 to -0.9, -0.45 to -0.9, -0.45 to 0.9, -0.7 to 0.9, 0.8 to -0.45, -0.45 to 0.0),
    )
    fun pose(t: MTile): Set<List<Int>> = outline[t.shape]!!.map { p ->
        var x = p.first
        var y = p.second
        if (t.flip) x = -x
        repeat(t.rot) { val nx = -y; val ny = x; x = nx; y = ny }
        listOf((x * 100).rounded().toInt(), (y * 100).rounded().toInt())
    }.toSet()
    var mirrorBad = 0
    for (s in mTurnShapes) for (r in 0 until 4) for (f in if (s == 7) listOf(false, true) else listOf(false)) {
        val t = MTile(s, 0, r, f)
        val rx = pose(t).map { listOf(-it[0], it[1]) }.toSet()
        val ry = pose(t).map { listOf(it[0], -it[1]) }.toSet()
        if (pose(mH(t)) != rx) mirrorBad += 1
        if (pose(mV(t)) != ry) mirrorBad += 1
        if (mH(mH(t)) != t || mV(mV(t)) != t) mirrorBad += 1
    }
    var flagChiral = true
    for (r in 0 until 4) {
        val t = MTile(7, 0, r)
        for (r2 in 0 until 4) if (pose(MTile(7, 0, r2)) == pose(mH(t))) flagChiral = false
    }
    val lines = mutableListOf("MOSAIC SELFCHECK", "mirror maths bad=$mirrorBad flagChiral=$flagChiral")
    for (lv in 1..10) {
        m.startLevel = lv; m.level = lv
        var maxMs = 0.0
        var bad = 0; var twoGap = 0; var notInBasket = 0; var decoyIsAnswer = 0; var longNumeral = 0
        val kinds = HashMap<String, Int>()
        repeat(if (lv >= 8) 60 else 120) {
            val t0 = Main.now()
            val p = mMake(m)
            maxMs = max(maxMs, (Main.now() - t0) * 1000)
            if (!mCheck(p)) bad += 1
            if (p.gaps.size == 2) twoGap += 1
            val k = p.rule.name + (if (p.tiles[0].shape == 8) "#" else "")
            kinds[k] = (kinds[k] ?: 0) + 1
            val decoys = mDecoys(p, 4, LudusDice.coin())
            val answers = p.gaps.map { p.tiles[it] }
            if (decoys.any { answers.contains(it) }) decoyIsAnswer += 1
            val basket = decoys + answers
            if (answers.any { !basket.contains(it) }) notInBasket += 1
            if (p.tiles.any { it.shape == 8 && mRoman(it.pips).length > 6 }) longNumeral += 1
        }
        lines.add("L$lv: maxMs=${maxMs.toInt()} bad=$bad twoGap=$twoGap decoyIsAnswer=$decoyIsAnswer notInBasket=$notInBasket longNumeral=$longNumeral kinds=" +
            kinds.entries.sortedBy { it.key }.joinToString(",") { "${it.key}:${it.value}" })
    }
    m.startLevel = 1; m.level = 1
    for (l in lines) LudusDebug.log(l)
}

// MARK: - Tile pictures

private fun mShapePath(shape: Int, r: Rect): Path = Path().apply {
    when (shape) {
        0 -> addOval(r)
        1 -> addRect(r)
        2 -> { moveTo(r.center.x, r.top); lineTo(r.right, r.bottom); lineTo(r.left, r.bottom); close() }
        3 -> { moveTo(r.center.x, r.top); lineTo(r.right, r.center.y); lineTo(r.center.x, r.bottom); lineTo(r.left, r.center.y); close() }
        4 -> { moveTo(r.left, r.top); lineTo(r.right, r.bottom); lineTo(r.left, r.bottom); close() }
        5 -> {
            val c = Offset(r.center.x, r.center.y + r.height * 0.04f)
            for (i in 0 until 10) {
                val a = i * PI / 5 - PI / 2
                val rad = if (i % 2 == 0) r.width / 2 else r.width * 0.21f
                val pt = Offset(c.x + cos(a).toFloat() * rad, c.y + sin(a).toFloat() * rad)
                if (i == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
            }
            close()
        }
        7 -> {
            fun pt(x: Float, y: Float) = Offset(r.center.x + x * r.width / 2, r.center.y + y * r.height / 2)
            pt(-0.7f, -0.9f).let { moveTo(it.x, it.y) }; pt(-0.45f, -0.9f).let { lineTo(it.x, it.y) }
            pt(-0.45f, 0.9f).let { lineTo(it.x, it.y) }; pt(-0.7f, 0.9f).let { lineTo(it.x, it.y) }; close()
            pt(-0.45f, -0.9f).let { moveTo(it.x, it.y) }; pt(0.8f, -0.45f).let { lineTo(it.x, it.y) }
            pt(-0.45f, 0f).let { lineTo(it.x, it.y) }; close()
        }
    }
}

/** A tile in words, for TalkBack ("red triangle, turned 1 quarter"). */
private fun mSpoken(t: MTile): String {
    val c = mColourWords[t.colour]
    return when (t.shape) {
        6 -> "${t.pips} $c dot${if (t.pips == 1) "" else "s"}"
        8 -> "numeral ${mRoman(t.pips)}, ${t.pips}"
        else -> {
            val name = listOf("circle", "square", "triangle", "diamond", "half square", "star", "", "flag")[t.shape]
            val turn = if (t.shape in listOf(2, 4, 7)) ", turned ${t.rot} quarter${if (t.rot == 1) "" else "s"}" + (if (t.flip) ", mirrored" else "") else ""
            "$c $name$turn"
        }
    }
}

/** The tile's picture (not the numeral, which is text) in an s × s points box. */
private fun DrawScope.drawMTile(tile: MTile, s: Float) {
    drawRoundRect(colorHex(0xf3e6c8), Offset.Zero, Size(s, s), CornerRadius(s * 0.1f))
    drawRoundRect(colorHex(0xd8c49a), Offset(0.5f, 0.5f), Size(s - 1, s - 1), CornerRadius(s * 0.1f), style = Stroke(1f))
    val hex = mColours[tile.colour]
    val col = colorHex(hex)
    val pat = mPatterns[tile.colour]
    val u = max(4f, s * 0.12f)
    fun fillShape(pad: Float, path: (Rect) -> Path) {
        val r = Rect(pad, pad, s - pad, s - pad)
        val p = path(r)
        drawPath(p, Brush.verticalGradient(listOf(luShade(hex, 30), col), r.top, r.bottom))
        colPattern(p, r, pat, pat.ink, u)
    }
    val mid = Offset(s / 2, s / 2)
    when (tile.shape) {
        0 -> fillShape(s * 0.16f) { mShapePath(0, it) }
        1 -> fillShape(s * 0.2f) { Path().apply { addRoundRect(RoundRect(it, CornerRadius(s * 0.06f))) } }
        2 -> rotate(tile.rot * 90f, mid) { fillShape(s * 0.16f) { mShapePath(2, it) } }
        3 -> fillShape(s * 0.12f) { mShapePath(3, it) }
        4 -> rotate(tile.rot * 90f, mid) { fillShape(s * 0.08f) { mShapePath(4, it) } }
        5 -> fillShape(s * 0.1f) { mShapePath(5, it) }
        6 -> {
            val pad = s * 0.12f
            val inner = s - 2 * pad
            val spots = listOf(
                listOf(), listOf(0.5f to 0.5f), listOf(0.25f to 0.25f, 0.75f to 0.75f), listOf(0.22f to 0.22f, 0.5f to 0.5f, 0.78f to 0.78f),
                listOf(0.25f to 0.25f, 0.75f to 0.25f, 0.25f to 0.75f, 0.75f to 0.75f),
                listOf(0.22f to 0.22f, 0.78f to 0.22f, 0.5f to 0.5f, 0.22f to 0.78f, 0.78f to 0.78f),
                listOf(0.27f to 0.2f, 0.73f to 0.2f, 0.27f to 0.5f, 0.73f to 0.5f, 0.27f to 0.8f, 0.73f to 0.8f),
            )
            for ((x, y) in spots[max(0, min(6, tile.pips))]) drawCircle(col, inner * 0.12f, Offset(pad + inner * x, pad + inner * y))
        }
        7 -> rotate(tile.rot * 90f, mid) {
            scale(if (tile.flip) -1f else 1f, 1f, mid) { fillShape(s * 0.12f) { mShapePath(7, it) } }
        }
        else -> {}
    }
}

@Composable
private fun MTileView(tile: MTile, s: Float, hint: Boolean = false, modifier: Modifier = Modifier, inkShadow: Pair<Color, Float>? = null) {
    Box(modifier.size(s.dp), contentAlignment = Alignment.Center) {
        PtCanvas(Modifier.size(s.dp)) { drawMTile(tile, s) }
        if (tile.shape == 8) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // In the basket, iOS's `.shadow` on the tile view falls from each piece on its own —
                // the numeral casts one too, which reads heavier than the bare glyph.
                val d = androidx.compose.ui.platform.LocalDensity.current.density
                val st = luSerif(s * 0.42f, FontWeight.Black).let { b -> inkShadow?.let { b.shadow(it.first, it.second, y = 2f, density = d) } ?: b }
                LuText(mRoman(tile.pips), st, colorHex(mColours[tile.colour]),
                    maxLines = 1, minimumScaleFactor = 0.35f, modifier = Modifier.padding(horizontal = (s * 0.06f).dp))
                if (hint) LuText("${tile.pips}", luFont(s * 0.18f, Heavy), colorHex(0x8a7350), maxLines = 1)
            }
        }
    }
}

/** Mus the mouse, drawn: grey body, big pink ears, a long tail — carrying the stolen tile. */
private fun DrawScope.drawMMouse(s: Float) {
    val tail = Path().apply {
        moveTo(s * 0.15f, s * 0.62f)
        cubicTo(0f, s * 0.8f, -s * 0.1f, s * 0.3f, -s * 0.2f, s * 0.4f)
    }
    drawPath(tail, colorHex(0xd99aa0), style = Stroke(s * 0.04f, cap = StrokeCap.Round))
    colOval(Offset(s * 0.42f, s * 0.6f), s * 0.62f, s * 0.42f, colorHex(0x9a929e))
    drawCircle(colorHex(0x9a929e), s * 0.17f, Offset(s * 0.76f, s * 0.48f))
    drawCircle(colorHex(0xb0a8b4), s * 0.11f, Offset(s * 0.68f, s * 0.26f))
    drawCircle(colorHex(0xf3a8b0), s * 0.065f, Offset(s * 0.68f, s * 0.26f))
    drawCircle(colorHex(0x2a1a20), s * 0.03f, Offset(s * 0.82f, s * 0.44f))
    drawCircle(colorHex(0xf08a9a), s * 0.035f, Offset(s * 0.94f, s * 0.52f))
    colCapsule(Offset(s * 0.3f, s * 0.82f), s * 0.08f, s * 0.14f, colorHex(0x7a727e))
    colCapsule(Offset(s * 0.55f, s * 0.82f), s * 0.08f, s * 0.14f, colorHex(0x7a727e))
}

// MARK: - Scene

/** A villa floor of small tesserae around the Emperor's mosaic. */
@Composable
private fun MBackdrop() {
    PtCanvas(Modifier.fillMaxSize()) { sz ->
        drawRect(colorHex(0x6a4630), Offset.Zero, sz)
        val t = 13f
        val tones = listOf(0xb07850, 0xa36d47, 0xbd865a, 0x9a6440, 0xc49166)
        var y = 0f
        var row = 0
        while (y < sz.height) {
            var x = if (row % 2 == 0) 0f else -t / 2
            var col = 0
            while (x < sz.width) {
                val h = tones[(row * 7 + col * 13 + (row * col) % 5) % tones.size]
                drawRoundRect(colorHex(h), Offset(x + 1, y + 1), Size(t - 2, t - 2), CornerRadius(2f))
                x += t; col += 1
            }
            y += t; row += 1
        }
        val er = sz.height * 0.75f
        drawRect(Brush.radialGradient(0f to Color.Transparent, (sz.width * 0.3f) / er to Color.Transparent, 1f to Color.Black.opacity(0.45f),
            center = Offset(sz.width / 2, sz.height * 0.45f), radius = er), Offset.Zero, sz)
    }
}

// MARK: - View

@Composable
fun MosaicMenderView(onClose: () -> Unit) {
    val model = remember { MosaicModel() }
    ArcadeShell(
        model,
        GameID.mosaicMender.spec ?: GameSpec("Mosaic Mender", "", "", GameID.mosaicMender),
        accent = Lu.tangerine,
        onClose = onClose,
        backdrop = { MBackdrop() },
    ) {
        Column(Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            HUDSpace(58f)
            MEmperorLine(model)
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                MMosaic(model, maxWidth.value, maxHeight.value)
            }
            MBasket(model)
        }
    }
}

private enum class MMood { neutral, pleased, cross }

/** Emperor Pompous watches over his floor and has opinions. */
@Composable
private fun MEmperorLine(model: MosaicModel) {
    val mood = if (model.sparkle) MMood.pleased else if (model.glowRight) MMood.cross else MMood.neutral
    val line = when (mood) {
        MMood.pleased -> listOf("Splendid!", "Magnificent!", "Bravo, little tiler!", "Perfect fit!")[model.roundID % 4]
        MMood.cross -> "Bah! THIS one fits!"
        MMood.neutral -> {
            val p = model.puzzle
            if (!model.holeOpen) "Ah, my beautiful floor…"
            else if (p.gaps.size > 1) (if (model.current == 0) "Mus took TWO tiles! The glowing one first." else "One more! Which fits?")
            else if (p.rule == MRule.quad) "Mirrored both ways! Which fits?"
            else if (p.rule == MRule.mirror) "A mirror! Reflect it — which fits?"
            else "Mus took a tile! Which fits?"
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        MEmperor(118f, mood)
        Box(Modifier.weight(1f).heightIn(min = 64.dp)
            .drawBehind {
                val k = density
                val p = mBubble(Rect(Offset.Zero, size), k)
                colShadow(p, Color.Black.opacity(0.35f), 4 * k, 0f, 2 * k)
                drawPath(p, colorHex(0xfbf3e0))
            }
            .padding(horizontal = 14.dp, vertical = 10.dp), contentAlignment = Alignment.CenterStart) {
            LuText(line, luSerif(21f, FontWeight.Black), colorHex(Lu.inkDark), maxLines = 2, minimumScaleFactor = 0.7f)
        }
    }
}

/** A speech bubble with its tail on the left (px rect, density k). */
private fun mBubble(r: Rect, k: Float): Path = Path().apply {
    addRoundRect(RoundRect(r, CornerRadius(16 * k)))
    moveTo(r.left + 2 * k, r.center.y - 8 * k)
    lineTo(r.left - 12 * k, r.center.y + 4 * k)
    lineTo(r.left + 2 * k, r.center.y + 8 * k)
    close()
}

/** MSmile in a w × h frame at (x, y) top-left: a quad from the top corners dipping to 2h. */
private fun mSmile(x: Float, y: Float, w: Float, h: Float): Path = Path().apply {
    moveTo(x, y); quadraticTo(x + w / 2, y + 2 * h, x + w, y)
}

/** Emperor Pompous: a round face under a laurel wreath, a toga with a purple stripe. */
@Composable
private fun MEmperor(s: Float, mood: MMood) {
    val brow by animateFloatAsState(if (mood == MMood.cross) 20f else -8f, swiftSpring(0.3, 0.6), label = "brow")
    val mouthW by animateFloatAsState(if (mood == MMood.pleased) 0.2f else 0.12f, swiftSpring(0.3, 0.6), label = "mouthW")
    val mouthRot by animateFloatAsState(if (mood == MMood.cross) 180f else 0f, swiftSpring(0.3, 0.6), label = "mouthRot")
    Box(Modifier.size(s.dp)) {
        PtCanvas(Modifier.size(s.dp)) {
            drawRoundRect(colorHex(0xf4efe4), Offset(s * 0.5f - s * 0.39f, s * 0.9f - s * 0.2f), Size(s * 0.78f, s * 0.4f), CornerRadius(s * 0.2f))
            colCapsule(Offset(s * 0.42f, s * 0.86f), s * 0.1f, s * 0.5f, colorHex(0x7a2a6a), -35f)
            colOval(Offset(s * 0.5f, s * 0.46f), s * 0.56f, s * 0.6f, colorHex(0xf1c79a))
            drawCircle(colorHex(0xf1c79a), s * 0.06f, Offset(s * 0.22f, s * 0.5f))
            drawCircle(colorHex(0xf1c79a), s * 0.06f, Offset(s * 0.78f, s * 0.5f))
            colCapsule(Offset(s * 0.5f, s * 0.22f), s * 0.5f, s * 0.14f, colorHex(0x6a4a2a))
        }
        // The wreath: two SF laurels, overlapped, turned upside down.
        val lw = s * 0.3f * 0.72f
        Row(Modifier.position(s * 0.5f, s * 0.2f).graphicsLayer { rotationZ = 180f },
            horizontalArrangement = Arrangement.spacedBy((-s * 0.06f).dp)) {
            Symbol("laurel.leading", s * 0.3f, colorHex(0x4e8a3a), weight = FontWeight.Bold)
            Symbol("laurel.trailing", s * 0.3f, colorHex(0x4e8a3a), weight = FontWeight.Bold)
        }
        @Suppress("UNUSED_VARIABLE") val unused = lw
        PtCanvas(Modifier.size(s.dp)) {
            colCapsule(Offset(s * 0.39f, s * 0.37f), s * 0.12f, s * 0.03f, colorHex(0x5a3a20), brow)
            colCapsule(Offset(s * 0.61f, s * 0.37f), s * 0.12f, s * 0.03f, colorHex(0x5a3a20), -brow)
            for (x in listOf(0.4f, 0.6f)) {
                if (mood == MMood.pleased) {
                    val c = Offset(s * x, s * 0.44f)
                    rotate(180f, c) {
                        drawPath(mSmile(c.x - s * 0.04f, c.y - s * 0.02f, s * 0.08f, s * 0.04f), colorHex(0x2a1a10),
                            style = Stroke(s * 0.025f, cap = StrokeCap.Round))
                    }
                } else drawCircle(colorHex(0x2a1a10), s * 0.03f, Offset(s * x, s * 0.44f))
            }
            colCapsule(Offset(s * 0.5f, s * 0.52f), s * 0.07f, s * 0.14f, colorHex(0xe0a87a))
            drawCircle(colorHex(0xf08a6a).opacity(0.45f), s * 0.04f, Offset(s * 0.33f, s * 0.56f))
            drawCircle(colorHex(0xf08a6a).opacity(0.45f), s * 0.04f, Offset(s * 0.67f, s * 0.56f))
            val mc = Offset(s * 0.5f, s * 0.64f)
            val mw = s * mouthW
            rotate(mouthRot, mc) {
                drawPath(mSmile(mc.x - mw / 2, mc.y - s * 0.03f, mw, s * 0.06f), colorHex(0x7a2a1a), style = Stroke(s * 0.03f, cap = StrokeCap.Round))
            }
        }
    }
}

@Composable
private fun MMosaic(model: MosaicModel, aw: Float, ah: Float) {
    val p = model.puzzle
    val gap = 4f
    val frameW = 14f
    val s = min(96f, min((aw - frameW * 2 - gap * (p.cols - 1)) / p.cols, (ah - frameW * 2 - 40 - gap * (p.rows - 1)) / p.rows))
    val w = s * p.cols + gap * (p.cols - 1)
    val h = s * p.rows + gap * (p.rows - 1)
    key(model.roundID) {
        Box(Modifier.size((w + 2 * frameW).dp, (h + 2 * frameW).dp)
            .drawBehind {
                val k = density
                val outer = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(10 * k))) }
                colShadow(outer, Color.Black.opacity(0.5f), 10 * k, 0f, 6 * k)
                drawPath(outer, colorHex(0x2a1f24))
                drawRoundRect(colorHex(0xe0b860), Offset(4 * k, 4 * k), Size(size.width - 8 * k, size.height - 8 * k), CornerRadius(7 * k),
                    style = Stroke(3 * k, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8 * k, 4 * k, 2 * k, 4 * k))))
            }
            .padding(frameW.dp)) {
            Box(Modifier.size(w.dp, h.dp)) {
                for (i in p.tiles.indices) {
                    val x = (i % p.cols) * (s + gap) + s / 2
                    val y = (i / p.cols) * (s + gap) + s / 2
                    val sp = remember { Animatable(1f) }
                    LaunchedEffect(model.sparkle) {
                        delay((i * 20).toLong())
                        sp.animateTo(if (model.sparkle) 1.06f else 1f, swiftSpring(0.3, 0.4))
                    }
                    val isGap = p.gaps.contains(i) && model.holeOpen
                    val label = if (isGap) (model.placed[i]?.let { "Gap, filled with " + mSpoken(it) } ?: "Missing tile") else mSpoken(p.tiles[i])
                    Box(Modifier.position(x, y).graphicsLayer { scaleX = sp.value; scaleY = sp.value }.semantics { contentDescription = label }) {
                        if (isGap) MGap(model, p, i, s) else MTileView(p.tiles[i], s, p.hint)
                    }
                }
                if (p.mirror) Box(Modifier.position(w / 2, h / 2).requiredSize(2.dp, (h + 10).dp).drawBehind { drawRect(colorHex(Lu.gold).opacity(0.85f)) })
                if (p.rule == MRule.quad) Box(Modifier.position(w / 2, h / 2).requiredSize((w + 10).dp, 2.dp).drawBehind { drawRect(colorHex(Lu.gold).opacity(0.85f)) })
                val lg = p.gaps.lastOrNull()
                if (lg != null) {
                    AnimatedVisibility(model.sparkle, Modifier.position((lg % p.cols) * (s + gap) + s / 2, (lg / p.cols).toFloat() * (s + gap)),
                        enter = scaleIn(easeOut(0.5)) + fadeIn(easeOut(0.5)), exit = fadeOut()) {
                        LuText("✨", sysFont(s * 0.8f), maxLines = 1)
                    }
                }
                // Mus the mouse, running along the bottom edge with the tile. (Its opacity follows the
                // run's END value, as on iOS — so he only shows while a run's target is on the floor.)
                val ms = min(70f, s * 0.9f)
                val mx by animateFloatAsState(model.mouseX, if (model.mouseX > 1f) linear(1.3) else linear(0.0), label = "mus")
                val visible = model.mouseX > -0.2f && model.mouseX < 1.2f
                if (visible) {
                    Box(Modifier.position(-20 + (w + 40) * mx, h + frameW + 6).size(ms.dp)) {
                        PtCanvas(Modifier.size(ms.dp)) { drawMMouse(ms) }
                        PtCanvas(Modifier.align(Alignment.TopCenter).offset((-4).dp, 4.dp).size(22.dp)) {
                            drawCircle(colorHex(0xa0703a), 11f, Offset(11f, 11f))
                            drawRoundRect(colorHex(0x6a4a22), Offset(5f, 11f - 10 - 2), Size(12f, 4f), CornerRadius(2f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MGap(model: MosaicModel, p: MPuzzle, i: Int, s: Float) {
    // With two gaps, the one being filled glows; the other waits, dimmer.
    val now = model.gapIndex == i && p.gaps.size > 1
    val a = if (model.gapIndex == i || p.gaps.size == 1) 0.95f else 0.4f
    Box(Modifier.size(s.dp).drawBehind {
        val k = density
        val r = CornerRadius(s * 0.1f * k)
        drawRoundRect(colorHex(0x2a1a12), cornerRadius = r)
        val lw = (if (now) 4f else 2.5f) * k
        val outline = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), r)) }
        if (now) colShadow(outline, colorHex(Lu.gold).opacity(0.9f), 6 * k, stroke = lw)
        drawPath(outline, colorHex(Lu.gold).opacity(a),
            style = Stroke(lw, pathEffect = if (now) null else PathEffect.dashPathEffect(floatArrayOf(6 * k, 4 * k))))
    }, contentAlignment = Alignment.Center) {
        val t = model.placed[i]
        if (t == null) LuText("?", luFont(s * 0.45f), colorHex(Lu.gold).opacity(if (model.gapIndex == i) 0.85f else 0.4f), maxLines = 1)
        AnimatedVisibility(t != null, enter = scaleIn(swiftSpring(0.3, 0.6), 1.5f) + fadeIn(swiftSpring(0.3, 0.6)),
            exit = scaleOut(swiftSpring(0.3, 0.5), 1.5f) + fadeOut(swiftSpring(0.3, 0.5))) {
            val last = remember { mutableStateOf(t) }
            if (t != null) last.value = t
            last.value?.let { MTileView(it, s, p.hint) }
        }
    }
}

@Composable
private fun MBasket(model: MosaicModel) {
    val density = LocalDensity.current.density
    var drag by remember { mutableStateOf<Pair<Int, Offset>?>(null) }
    val scope = rememberCoroutineScope()
    val back = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var backIdx by remember { mutableStateOf(-1) }
    val n = model.basket.size
    val ts = if (n > 5) 50f else if (n > 4) 60f else 70f
    Box(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth()
                .drawBehind {
                    val k = density
                    val r = CornerRadius(22 * k)
                    val rr = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), r)) }
                    drawPath(rr, Brush.verticalGradient(listOf(colorHex(0xc99a5a), colorHex(0x8a5e30))))
                    // Six slats, 7 apart, centred.
                    val total = 6 * 2f + 5 * 7f
                    val y0 = size.height / 2 - total * k / 2
                    clipPath(rr) {
                        for (j in 0 until 6) drawRect(Color.Black.opacity(0.1f), Offset(0f, y0 + j * 9 * k), Size(size.width, 2 * k))
                    }
                    drawRoundRect(colorHex(0x5e3a1e), Offset(1.5f * k, 1.5f * k), Size(size.width - 3 * k, size.height - 3 * k),
                        CornerRadius(20.5f * k), style = Stroke(3 * k))
                }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy((if (n > 4) 7 else 12).dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            model.basket.forEachIndexed { idx, t ->
                val dragging = drag?.first == idx
                val isAnswer = model.answer == t
                val inGap = model.gapIndex?.let { model.placed[it] } == t
                val glow = model.glowRight && isAnswer
                val rot by animateFloatAsState(if (model.bounced == t) 10f else 0f, swiftSpring(0.3, 0.5), label = "bounce")
                val sc by animateFloatAsState(if (dragging) 1.15f else 1f, swiftSpring(0.3, 0.7), label = "lift")
                val fade by animateFloatAsState(if (inGap) 0.25f else 1f, swiftSpring(0.3, 0.6), label = "inGap")
                Box(
                    Modifier
                        .zIndex(if (dragging) 2f else 1f)
                        .testTag("mosaic.tile.$idx")
                        .semantics { contentDescription = mSpoken(t) }
                        .pointerInput(idx, t) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                drag = idx to Offset.Zero
                                var last = Offset.Zero
                                while (true) {
                                    val e = awaitPointerEvent()
                                    val c = e.changes.firstOrNull { it.id == down.id } ?: break
                                    last = (c.position - down.position) / density
                                    drag = idx to last
                                    if (!c.pressed) break
                                }
                                val moved = hypot(last.x, last.y)
                                // A tap, or a toss up toward the mosaic, places it.
                                if (moved < 12 || last.y < -50) model.place(t)
                                backIdx = idx
                                drag = null
                                scope.launch { back.snapTo(last); back.animateTo(Offset.Zero, swiftSpring(0.3, 0.7)) }
                            }
                        }
                        .graphicsLayer { rotationZ = rot }
                        .answerMark(if (glow) AnswerVerdict.right else if (model.bounced == t) AnswerVerdict.wrong else null, 24.dp, inset = 6.dp)
                        .fadeLayer(16.dp) {
                            val o = if (dragging) drag!!.second else if (backIdx == idx) back.value else Offset.Zero
                            translationX = o.x * density; translationY = o.y * density
                            scaleX = sc; scaleY = sc; alpha = fade
                        }
                        .dropShadow(RoundedCornerShape((ts * 0.1f).dp), if (glow) colorHex(Lu.gold) else Color.Black.opacity(0.35f),
                            (if (glow) 12 else 3).dp, y = 2.dp)
                ) {
                    MTileView(t, ts, model.puzzle.hint,
                        inkShadow = if (glow) colorHex(Lu.gold) to 12f else Color.Black.opacity(0.35f) to 3f)
                }
            }
        }
        LuText("BASKET", luFont(12f, Heavy).tracking(2f), colorHex(0xfff4dc), maxLines = 1,
            modifier = Modifier.align(Alignment.TopCenter).offset(y = (-9).dp)
                .drawBehind { drawRoundRect(colorHex(0x5e3a1e), cornerRadius = CornerRadius(size.height / 2)) }
                .padding(horizontal = 8.dp, vertical = 2.dp))
    }
}
