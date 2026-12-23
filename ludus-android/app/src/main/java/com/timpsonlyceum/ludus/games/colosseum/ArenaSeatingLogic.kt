package com.timpsonlyceum.ludus.games.colosseum

import com.timpsonlyceum.ludus.core.LudusDice
import com.timpsonlyceum.ludus.core.dicePick
import com.timpsonlyceum.ludus.core.diceShuffled
import kotlin.random.Random

// MARK: - Arena Seating · puzzle engine (pure, no UI) — ArenaSeatingLogic.swift
//
// A puzzle is an n × n block of seats; every fan kind sits once in each row and each column (a Latin
// square), and once in each box when the puzzle has boxes (sudoku). Two clue kinds come later:
//   • sightlines — a number outside a row/column says how many fans can be seen from there, tall
//     fans hiding the shorter ones behind them (the "skyscrapers" puzzle; fans are numbered 1…n);
//   • cages — a dashed fence whose fans add up to its number, no repeats inside (killer sudoku).
//
// Every puzzle is made by digging seats out of a full solution and keeping a seat empty only if
// `ASSolver` can still finish the whole puzzle by LOGIC ALONE with the techniques allowed for that
// difficulty. The solver only ever makes sound deductions, so a puzzle it finishes has exactly one
// solution. The same solver gives the hints (the easiest next seat and WHY) and the autoplayer's moves.

internal enum class ASKind { latin, box4, box6, sight, killer }

internal object ASTech {
    const val fullHouse = 1   // a row/column/box with one empty seat
    const val naked = 2       // a seat where only one fan fits
    const val hidden = 4      // a fan that fits only one seat of a row/column/box
    const val pairs = 8       // naked pairs + pointing / claiming
    const val sight = 16      // sightline line reasoning
    const val cage = 32       // cage sum combinations
    const val singles = fullHouse or naked or hidden
}

/** side: 0 top (looking down a column), 1 right (looking left along a row), 2 bottom, 3 left. */
internal data class ASClue(val side: Int, val index: Int, val count: Int)
internal data class ASCage(val cells: List<Int>, val sum: Int)

internal data class ASRecipe(
    val kind: ASKind,
    val n: Int,
    val bw: Int = 0, val bh: Int = 0,       // box width × height (0 = no boxes)
    val empties: Int,                       // seats to dig out (the most the logic allows, up to this)
    val tech: Int,
    val clueDrop: Double = 0.0,             // sightlines: chance to try hiding each clue
    val cageMax: Int = 3,                   // killer: biggest cage
)

internal class ASPuzzle(
    val kind: ASKind,
    val n: Int, val bw: Int, val bh: Int,
    val sol: List<Int>,                     // value 0…n-1 per seat
    val clues: List<ASClue>,
    val cages: List<ASCage>,
    val tech: Int,
) {
    var given: MutableList<Boolean> = MutableList(n * n) { true }
    val units: List<List<Int>>              // rows, then columns, then boxes
    val peers: List<List<Int>>
    val cageOf: List<Int>                   // cage index per seat, -1 = none

    val numbers: Boolean get() = kind == ASKind.sight || kind == ASKind.killer
    val boxed: Boolean get() = bw > 0
    val empties: Int get() = given.count { !it }

    init {
        val us = ArrayList<List<Int>>()
        for (r in 0 until n) us.add((0 until n).map { r * n + it })
        for (c in 0 until n) us.add((0 until n).map { it * n + c })
        if (bw > 0) {
            var br = 0
            while (br < n) {
                var bc = 0
                while (bc < n) {
                    val u = ArrayList<Int>()
                    for (r in br until br + bh) for (c in bc until bc + bw) u.add(r * n + c)
                    us.add(u)
                    bc += bw
                }
                br += bh
            }
        }
        units = us
        val ps = List(n * n) { ArrayList<Int>() }
        for (u in us) for (a in u) for (b in u) if (b != a && !ps[a].contains(b)) ps[a].add(b)
        for (cg in cages) for (a in cg.cells) for (b in cg.cells) if (b != a && !ps[a].contains(b)) ps[a].add(b)
        peers = ps
        val co = MutableList(n * n) { -1 }
        cages.forEachIndexed { i, cg -> for (c in cg.cells) co[c] = i }
        cageOf = co
    }

    /** The same puzzle with other clues (sightline clue dropping). */
    fun withClues(cl: List<ASClue>): ASPuzzle = ASPuzzle(kind, n, 0, 0, sol, cl, emptyList(), tech).also { it.given = given.toMutableList() }

    /** The seats of a clue's line, nearest the clue first. */
    fun line(k: ASClue): List<Int> = when (k.side) {
        0 -> (0 until n).map { it * n + k.index }
        2 -> (0 until n).reversed().map { it * n + k.index }
        3 -> (0 until n).map { k.index * n + it }
        else -> (0 until n).reversed().map { k.index * n + it }
    }

    /** What a unit is called in a hint. */
    fun unitName(u: Int): String = if (u < n) "row" else (if (u < 2 * n) "column" else "box")

    fun boxIndex(cell: Int): Int {
        if (bw <= 0) return -1
        val r = cell / n
        val c = cell % n
        return (r / bh) * (n / bw) + c / bw
    }
}

/** How many fans are seen looking along `vals` (nearest first): each one taller than all before it. */
internal fun asVisible(vals: List<Int>): Int {
    var top = -1
    var seen = 0
    for (v in vals) if (v > top) { top = v; seen += 1 }
    return seen
}

// MARK: Solver

internal sealed class ASWhy {
    data class fullHouse(val unit: Int) : ASWhy()
    data object naked : ASWhy()
    data class hidden(val unit: Int) : ASWhy()
    data class pair(val unit: Int) : ASWhy()
    /** A fan confined, inside unit `from`, to the seats it shares with unit `to`. */
    data class pointing(val from: Int, val to: Int, val value: Int) : ASWhy()
    data class sight(val clue: Int) : ASWhy()
    data class cage(val cage: Int) : ASWhy()
}

internal data class ASStep(val cell: Int, val value: Int, val why: ASWhy, val via: Int? = null)

private fun Int.bits(): Int = Integer.bitCount(this)
private fun Int.tz(): Int = Integer.numberOfTrailingZeros(this)

internal class ASSolver(val p: ASPuzzle, tech: Int? = null, values: List<Int>? = null) {
    val tech: Int = tech ?: p.tech
    val full: Int = (1 shl p.n) - 1
    val v: IntArray = (values ?: p.sol.indices.map { if (p.given[it]) p.sol[it] else -1 }).toIntArray()
    val cand: IntArray = IntArray(p.n * p.n) { full }
    val elimBy: Array<ASWhy?> = arrayOfNulls(p.n * p.n)
    val elimVal: Array<Array<ASWhy?>> = Array(p.n * p.n) { arrayOfNulls<ASWhy>(p.n) }
    var broken = false
        private set

    init {
        for (i in v.indices) if (v[i] >= 0) cand[i] = 1 shl v[i]
        for (i in v.indices) if (v[i] >= 0) for (q in p.peers[i]) if (v[q] < 0) cand[q] = cand[q] and (1 shl v[i]).inv()
    }

    val done: Boolean get() = !v.contains(-1)

    fun place(cell: Int, value: Int) {
        v[cell] = value
        cand[cell] = 1 shl value
        for (q in p.peers[cell]) if (v[q] < 0) cand[q] = cand[q] and (1 shl value).inv()
    }

    /** The easiest next seat that logic fixes, and why; null when the techniques are stuck. */
    fun next(): ASStep? {
        while (!broken) {
            singles()?.let { return it }
            if (!advance()) return null
        }
        return null
    }

    /** Solves as far as logic goes; true if every seat got filled. */
    fun solveAll(): Boolean {
        while (true) { val s = next() ?: break; place(s.cell, s.value) }
        return done && !broken
    }

    private fun singles(): ASStep? {
        for (i in v.indices) if (v[i] < 0 && cand[i] == 0) { broken = true; return null }
        if (tech and ASTech.fullHouse != 0) {
            p.units.forEachIndexed { ui, u ->
                var empty = -1
                var count = 0
                var used = 0
                for (c in u) { if (v[c] < 0) { empty = c; count += 1 } else used = used or (1 shl v[c]) }
                if (count == 1) {
                    val m = full and used.inv()
                    if (m.bits() == 1 && cand[empty] and m != 0) return ASStep(empty, m.tz(), ASWhy.fullHouse(ui))
                }
            }
        }
        if (tech and ASTech.naked != 0) {
            for (i in v.indices) if (v[i] < 0 && cand[i].bits() == 1) return ASStep(i, cand[i].tz(), elimBy[i] ?: ASWhy.naked)
        }
        if (tech and ASTech.hidden != 0) {
            p.units.forEachIndexed { ui, u ->
                var placed = 0
                for (c in u) if (v[c] >= 0) placed = placed or (1 shl v[c])
                for (x in 0 until p.n) {
                    if (placed and (1 shl x) != 0) continue
                    var spot = -1
                    var count = 0
                    for (c in u) if (v[c] < 0 && cand[c] and (1 shl x) != 0) { spot = c; count += 1 }
                    if (count == 1) {
                        // If an advanced step ruled the fan out of another seat here, that step is the why.
                        var via: ASWhy? = null
                        for (c in u) if (v[c] < 0 && c != spot) { val w = elimVal[c][x]; if (w != null) { via = w; break } }
                        if (via != null) return ASStep(spot, x, via, ui)
                        return ASStep(spot, x, ASWhy.hidden(ui))
                    }
                }
            }
        }
        return null
    }

    private fun advance(): Boolean {
        if (tech and ASTech.sight != 0 && sightlines()) return true
        if (tech and ASTech.cage != 0 && cageSums()) return true
        if (tech and ASTech.pairs != 0 && pairsAndPointing()) return true
        return false
    }

    private fun narrow(cell: Int, m: Int, why: ASWhy): Boolean {
        if (!(v[cell] < 0 && cand[cell] and m.inv() != 0)) return false
        var gone = cand[cell] and m.inv()
        while (gone != 0) { elimVal[cell][gone.tz()] = why; gone = gone and (gone - 1) }
        cand[cell] = cand[cell] and m
        elimBy[cell] = why
        return true
    }

    private fun sightlines(): Boolean {
        val n = p.n
        var changed = false
        for (lineNo in 0 until 2 * n) {
            val isRow = lineNo < n
            val idx = lineNo % n
            val near = p.clues.indexOfFirst { it.side == (if (isRow) 3 else 0) && it.index == idx }.takeIf { it >= 0 }
            val far = p.clues.indexOfFirst { it.side == (if (isRow) 1 else 2) && it.index == idx }.takeIf { it >= 0 }
            if (near == null && far == null) continue
            val cells = if (isRow) (0 until n).map { idx * n + it } else (0 until n).map { it * n + idx }
            if (cells.all { v[it] >= 0 }) continue
            val nearCount = near?.let { p.clues[it].count }
            val farCount = far?.let { p.clues[it].count }
            val sNear = IntArray(n)
            val sFar = IntArray(n)
            val support = IntArray(n)
            val cur = IntArray(n)
            fun dfs(k: Int, used: Int) {
                if (k == n) {
                    val list = cur.toList()
                    val okNear = nearCount?.let { asVisible(list) == it } ?: true
                    val okFar = farCount?.let { asVisible(list.reversed()) == it } ?: true
                    for (j in 0 until n) {
                        if (okNear) sNear[j] = sNear[j] or (1 shl cur[j])
                        if (okFar) sFar[j] = sFar[j] or (1 shl cur[j])
                        if (okNear && okFar) support[j] = support[j] or (1 shl cur[j])
                    }
                    return
                }
                var m = cand[cells[k]] and used.inv()
                while (m != 0) {
                    val x = m.tz()
                    m = m and (m - 1)
                    cur[k] = x
                    dfs(k + 1, used or (1 shl x))
                }
            }
            dfs(0, 0)
            for (j in 0 until n) {
                val c = cells[j]
                if (!(v[c] < 0 && cand[c] and support[j].inv() != 0)) continue
                val soloNear = near != null && cand[c] and sNear[j] == cand[c] and support[j]
                val soloFar = far != null && cand[c] and sFar[j] == cand[c] and support[j]
                val ki: Int = if (soloNear) near!! else if (soloFar) far!!
                else if (near != null && far != null) {
                    if ((cand[c] and sNear[j].inv()).bits() >= (cand[c] and sFar[j].inv()).bits()) near else far
                } else near ?: far!!
                if (narrow(c, support[j], ASWhy.sight(ki))) changed = true
            }
            if (changed) return true
        }
        return changed
    }

    private fun cageSums(): Boolean {
        var changed = false
        p.cages.forEachIndexed { ci, cg ->
            val cells = cg.cells
            if (cells.all { v[it] >= 0 }) return@forEachIndexed
            val support = IntArray(cells.size)
            val cur = IntArray(cells.size)
            fun dfs(k: Int, used: Int, sum: Int) {
                if (sum > cg.sum) return
                if (k == cells.size) {
                    if (sum == cg.sum) for (j in cells.indices) support[j] = support[j] or (1 shl cur[j])
                    return
                }
                var m = cand[cells[k]] and used.inv()
                while (m != 0) {
                    val x = m.tz()
                    m = m and (m - 1)
                    cur[k] = x
                    dfs(k + 1, used or (1 shl x), sum + x + 1)
                }
            }
            dfs(0, 0, 0)
            for (j in cells.indices) if (narrow(cells[j], support[j], ASWhy.cage(ci))) changed = true
            if (changed) return true
        }
        return changed
    }

    private fun pairsAndPointing(): Boolean {
        p.units.forEachIndexed { ui, u ->
            val open = u.filter { v[it] < 0 }
            for (a in open.indices) {
                if (cand[open[a]].bits() != 2) continue
                for (b in (a + 1) until maxOf(a + 1, open.size)) {
                    if (cand[open[b]] != cand[open[a]]) continue
                    var hit = false
                    for (c in open) if (c != open[a] && c != open[b]) {
                        if (narrow(c, cand[open[a]].inv() and full, ASWhy.pair(ui))) hit = true
                    }
                    if (hit) return true
                }
            }
        }
        if (!p.boxed) return false
        val n = p.n
        p.units.forEachIndexed { bi, box ->
            if (bi < 2 * n) return@forEachIndexed
            for (x in 0 until n) {
                val spots = box.filter { v[it] < 0 && cand[it] and (1 shl x) != 0 }
                if (spots.size < 2) continue
                val rowsSet = spots.map { it / n }.toSet()
                for (lineUnit in listOf(rowsSet, spots.map { it % n }.toSet())) {
                    if (lineUnit.size != 1) continue
                    val isRow = lineUnit == rowsSet
                    val li = lineUnit.first()
                    val lineCells = if (isRow) (0 until n).map { li * n + it } else (0 until n).map { it * n + li }
                    var hit = false
                    for (c in lineCells) if (!box.contains(c)) {
                        if (narrow(c, full and (1 shl x).inv(), ASWhy.pointing(bi, if (isRow) li else n + li, x))) hit = true
                    }
                    if (hit) return true
                }
            }
        }
        for (li in 0 until 2 * n) {
            val line = p.units[li]
            for (x in 0 until n) {
                val spots = line.filter { v[it] < 0 && cand[it] and (1 shl x) != 0 }
                if (spots.size < 2) continue
                val boxes = spots.map { p.boxIndex(it) }.toSet()
                if (boxes.size != 1) continue
                val b = boxes.first()
                var hit = false
                for (c in p.units[2 * n + b]) if (!line.contains(c)) {
                    if (narrow(c, full and (1 shl x).inv(), ASWhy.pointing(li, 2 * n + b, x))) hit = true
                }
                if (hit) return true
            }
        }
        return false
    }
}

// MARK: Generator

/** A random full solution: a Latin square (or sudoku when boxed). */
internal fun asRandomSolution(n: Int, bw: Int, bh: Int): List<Int> {
    if (bw > 0) {
        val rows = (0 until n / bh).diceShuffled().flatMap { b -> (0 until bh).diceShuffled().map { b * bh + it } }
        val cols = (0 until n / bw).diceShuffled().flatMap { s -> (0 until bw).diceShuffled().map { s * bw + it } }
        val label = (0 until n).diceShuffled()
        val g = MutableList(n * n) { 0 }
        for (r in 0 until n) for (c in 0 until n) {
            val rr = rows[r]
            val cc = cols[c]
            g[r * n + c] = label[(bw * (rr % bh) + rr / bh + cc) % n]
        }
        return g
    }
    val g = IntArray(n * n) { -1 }
    fun ok(i: Int, x: Int): Boolean {
        val r = i / n
        val c = i % n
        for (k in 0 until n) if (g[r * n + k] == x || g[k * n + c] == x) return false
        return true
    }
    fun fill(i: Int): Boolean {
        if (i == n * n) return true
        for (x in (0 until n).diceShuffled()) {
            if (!ok(i, x)) continue
            g[i] = x
            if (fill(i + 1)) return true
            g[i] = -1
        }
        return false
    }
    fill(0)
    return g.toList()
}

/** Random cages of 2…`maxSize` neighbouring seats with no repeated fan. */
internal fun asMakeCages(sol: List<Int>, n: Int, maxSize: Int): List<ASCage> {
    val owner = IntArray(n * n) { -1 }
    val cages = ArrayList<ASCage>()
    for (start in (0 until n * n).diceShuffled()) {
        if (owner[start] >= 0) continue
        val cells = arrayListOf(start)
        owner[start] = cages.size
        val want = LudusDice.int((2) until (maxSize + 1))
        while (cells.size < want) {
            val options = ArrayList<Int>()
            for (c in cells) {
                val r = c / n
                val col = c % n
                for ((dr, dc) in listOf(0 to 1, 1 to 0, 0 to -1, -1 to 0)) {
                    val rr = r + dr
                    val cc = col + dc
                    if (rr < 0 || rr >= n || cc < 0 || cc >= n) continue
                    val q = rr * n + cc
                    if (owner[q] < 0 && cells.none { sol[it] == sol[q] } && !options.contains(q)) options.add(q)
                }
            }
            val q = options.dicePick() ?: break
            cells.add(q); owner[q] = cages.size
        }
        if (cells.size == 1) { owner[start] = -2; continue }
        cages.add(ASCage(cells.sorted(), cells.sumOf { sol[it] + 1 }))
    }
    return cages
}

internal fun asSolves(p: ASPuzzle): Boolean {
    val s = ASSolver(p)
    return s.solveAll() && s.v.toList() == p.sol
}

/** Builds a puzzle for `r`: a solution, its clues, then seats dug out while logic still solves it. */
internal fun asMake(r: ASRecipe): ASPuzzle {
    val sol = asRandomSolution(r.n, r.bw, r.bh)
    val clues = ArrayList<ASClue>()
    var cages: List<ASCage> = emptyList()
    if (r.kind == ASKind.sight) {
        val base = ASPuzzle(r.kind, r.n, 0, 0, sol, emptyList(), emptyList(), r.tech)
        for (side in 0 until 4) for (i in 0 until r.n) {
            clues.add(ASClue(side, i, asVisible(base.line(ASClue(side, i, 0)).map { sol[it] })))
        }
    }
    if (r.kind == ASKind.killer) cages = asMakeCages(sol, r.n, r.cageMax)
    var p = ASPuzzle(r.kind, r.n, r.bw, r.bh, sol, clues, cages, r.tech)
    var dug = 0
    for (c in (0 until r.n * r.n).diceShuffled()) {
        if (dug >= r.empties) break
        p.given[c] = false
        if (asSolves(p)) dug += 1 else p.given[c] = true
    }
    if (r.kind == ASKind.sight && r.clueDrop > 0) {
        for (k in p.clues.diceShuffled()) {
            if (LudusDice.unit() >= r.clueDrop) continue
            val q = p.withClues(p.clues.filter { it != k })
            if (asSolves(q)) p = q
        }
    }
    return p
}

// MARK: Brute force (self-check only)

/** Counts solutions (stopping at `limit`) by plain backtracking over every rule — no logic. */
internal fun asCountSolutions(p: ASPuzzle, limit: Int = 2): Int {
    val n = p.n
    val g = IntArray(n * n) { if (p.given[it]) p.sol[it] else -1 }
    var count = 0
    fun lineOK(k: ASClue): Boolean {
        val vals = p.line(k).map { g[it] }
        if (vals.contains(-1)) return true
        return asVisible(vals) == k.count
    }
    fun cageOK(cg: ASCage): Boolean {
        var sum = 0
        var open = false
        for (c in cg.cells) { if (g[c] < 0) open = true else sum += g[c] + 1 }
        val openCount = cg.cells.count { g[it] < 0 }
        return if (open) sum + openCount <= cg.sum else sum == cg.sum
    }
    fun ok(i: Int): Boolean {
        val x = g[i]
        for (q in p.peers[i]) if (g[q] == x) return false
        val ci = p.cageOf[i]
        if (ci >= 0) {
            for (q in p.cages[ci].cells) if (q != i && g[q] == x) return false
            if (!cageOK(p.cages[ci])) return false
        }
        for (k in p.clues) if (p.line(k).contains(i) && !lineOK(k)) return false
        return true
    }
    fun go(i: Int) {
        if (count >= limit) return
        if (i == n * n) { count += 1; return }
        if (g[i] >= 0) { go(i + 1); return }
        for (x in 0 until n) {
            g[i] = x
            if (ok(i)) go(i + 1)
            g[i] = -1
            if (count >= limit) return
        }
    }
    for (i in g.indices) if (g[i] >= 0 && !ok(i)) return 0
    go(0)
    return count
}
