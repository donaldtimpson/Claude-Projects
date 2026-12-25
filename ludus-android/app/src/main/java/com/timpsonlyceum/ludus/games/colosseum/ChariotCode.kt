package com.timpsonlyceum.ludus.games.colosseum

import com.timpsonlyceum.ludus.core.botShuffled
import com.timpsonlyceum.ludus.core.diceShuffled
import com.timpsonlyceum.ludus.core.dicePick
import com.timpsonlyceum.ludus.core.LudusDice
import com.timpsonlyceum.ludus.core.PLAIN_DISABLED_ALPHA
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.timpsonlyceum.ludus.core.AnswerVerdict
import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.core.GameSpec
import com.timpsonlyceum.ludus.core.Haptics
import com.timpsonlyceum.ludus.core.Heavy
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.LudusStore
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.core.PtCanvas
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.SfxKind
import com.timpsonlyceum.ludus.core.Symbol
import com.timpsonlyceum.ludus.core.answerMark
import com.timpsonlyceum.ludus.core.answerStroke
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.easeInOut
import com.timpsonlyceum.ludus.core.fixedSize
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luShade
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.positionBy
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.measureTextPt
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tap
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.HUDSpace
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

// MARK: - Chariot Code  (Brain Benders · coding) — ColosseumChariotView.swift
//
// Program the chariot BEFORE it runs: tap arrows to lay down a route on the scroll, then GO. The
// horse trots the plan one square at a time — into a hay bale and it's "Neigh-ver mind!", onto the
// 🏁 with every 🍎 eaten and the crowd cheers.
//
// Debugging is the lesson: a failed run rolls home, keeps the plan with the bad step in red and the
// route drawn on the sand, and gives ONE FREE FIX. Only a second failed run — or "Show me" — costs
// the heart and drives a working program.
//
// Difficulty (`d`): the arena grows 3 × 3 → 6 × 7; obstacles thicken; apples from d≈3; the route
// preview fades out (2.5 → 5); REPEAT steps from d≈3.5 (with a coach mark); from d≈8 a PROCEDURE P.

// MARK: Grid + solver

private enum class CCDir {
    up, right, down, left;

    val dr: Int get() = listOf(-1, 0, 1, 0)[ordinal]
    val dc: Int get() = listOf(0, 1, 0, -1)[ordinal]
    val arrow: String get() = listOf("arrow.up", "arrow.right", "arrow.down", "arrow.left")[ordinal]
}

private data class CCPos(val r: Int, val c: Int)

private enum class CCThing {
    empty, hay, jar, lion, apple;

    val blocks: Boolean get() = this == hay || this == jar || this == lion
}

private var ccNextID = 0L

private data class CCCmd(
    val dir: CCDir,
    val times: Int = 1,
    val proc: Boolean = false,             // a call of the procedure P (`dir` unused)
    val id: Long = ++ccNextID,
) {
    /** Same instruction (ignoring identity). */
    fun same(o: CCCmd): Boolean = proc == o.proc && times == o.times && (proc || dir == o.dir)

    companion object {
        fun p(times: Int = 1) = CCCmd(CCDir.up, times, true)
    }
}

private data class CCPuzzle(
    val rows: Int, val cols: Int,
    val cells: List<List<CCThing>>,
    val start: CCPos, val goal: CCPos,
    val apples: List<CCPos>,
    val loops: Boolean,
    val slots: Int,
    val preview: Boolean,
    val answer: List<CCCmd>,          // the shown / bot solution (fits `slots`)
    val moves: Int,                   // the shortest route length
    val procSlots: Int = 0,           // > 0: this board has a P scroll with that many slots
    val answerProc: List<CCCmd> = emptyList(),
) {
    fun inside(p: CCPos) = p.r >= 0 && p.r < rows && p.c >= 0 && p.c < cols
    fun free(p: CCPos) = inside(p) && !cells[p.r][p.c].blocks
}

/** Fewest commands (or fewest moves) from start to goal, eating every apple, as a 0-1 BFS. */
private fun ccSolve(p: CCPuzzle, maxRun: Int, fewestMoves: Boolean): List<CCCmd>? {
    data class S(val pos: CCPos, val mask: Int, val dir: Int, val run: Int)
    val all = (1 shl p.apples.size) - 1
    fun eat(pos: CCPos, m: Int): Int {
        val i = p.apples.indexOf(pos)
        return if (i >= 0) m or (1 shl i) else m
    }
    val s0 = S(p.start, eat(p.start, 0), -1, 0)
    val dist = HashMap<S, Int>().apply { put(s0, 0) }
    val prev = HashMap<S, S>()
    val dq = arrayListOf(s0)
    var head = 0
    val front = ArrayList<S>()
    fun pop(): S? {
        if (front.isNotEmpty()) return front.removeAt(front.size - 1)
        if (head < dq.size) { head += 1; return dq[head - 1] }
        return null
    }
    var end: S? = null
    while (true) {
        val s = pop() ?: break
        val ds = dist[s]!!
        if (s.pos == p.goal && s.mask == all) { end = s; break }
        for (d in CCDir.entries) {
            val np = CCPos(s.pos.r + d.dr, s.pos.c + d.dc)
            if (!p.free(np)) continue
            val same = d.ordinal == s.dir && s.run < maxRun
            val cost = if (fewestMoves) 1 else (if (same) 0 else 1)
            val ns = S(np, eat(np, s.mask), d.ordinal, if (same) s.run + 1 else 1)
            val nd = ds + cost
            val old = dist[ns]
            if (old == null || nd < old) {
                dist[ns] = nd; prev[ns] = s
                if (cost == 0) front.add(ns) else dq.add(ns)
            }
        }
    }
    var cur = end ?: return null
    val dirs = ArrayList<CCDir>()
    while (true) {
        val pr = prev[cur] ?: break
        dirs.add(CCDir.entries[cur.dir]); cur = pr
    }
    dirs.reverse()
    val out = ArrayList<CCCmd>()
    for (d in dirs) {
        val last = out.lastOrNull()
        if (last != null && last.dir == d && last.times < maxRun) out[out.size - 1] = last.copy(times = last.times + 1)
        else out.add(CCCmd(d))
    }
    return out
}

/** What a program does: the squares visited, whether it crashed (and where), apples eaten. */
private data class CCTrace(
    val path: List<CCPos>,
    val crash: CCPos?,
    val stepOfCmd: List<Int>,
    val stepOfProc: List<Int?>,
    val won: Boolean,
)

private data class CCStep(val dir: CCDir, val ci: Int, val pi: Int?)

private fun ccSteps(prog: List<CCCmd>, proc: List<CCCmd>): List<CCStep> {
    val out = ArrayList<CCStep>()
    prog.forEachIndexed { ci, c ->
        repeat(c.times) {
            if (c.proc) {
                proc.forEachIndexed { pi, q -> if (!q.proc) repeat(q.times) { out.add(CCStep(q.dir, ci, pi)) } }
            } else out.add(CCStep(c.dir, ci, null))
        }
    }
    return out
}

private fun ccRun(p: CCPuzzle, prog: List<CCCmd>, proc: List<CCCmd> = emptyList()): CCTrace {
    var pos = p.start
    val path = arrayListOf(pos)
    val eaten = HashSet<CCPos>()
    if (p.apples.contains(pos)) eaten.add(pos)
    val owner = ArrayList<Int>()
    val powner = ArrayList<Int?>()
    for ((d, ci, pi) in ccSteps(prog, proc)) {
        val np = CCPos(pos.r + d.dr, pos.c + d.dc)
        if (!p.free(np)) return CCTrace(path, np, owner + ci, powner + pi, false)
        pos = np; path.add(pos); owner.add(ci); powner.add(pi)
        if (p.apples.contains(pos)) eaten.add(pos)
        if (pos == p.goal && eaten.size == p.apples.size) return CCTrace(path, null, owner, powner, true)
    }
    return CCTrace(path, null, owner, powner, false)
}

/** Shortest main program (≤ `maxMain` commands) that wins with the given P body. */
private fun ccSolveMain(p: CCPuzzle, proc: List<CCCmd>, maxMain: Int): List<CCCmd>? {
    data class S(val pos: CCPos, val mask: Int)
    val all = (1 shl p.apples.size) - 1
    val cmds = ArrayList<CCCmd>()
    for (d in CCDir.entries) for (t in 1..3) cmds.add(CCCmd(d, t))
    if (proc.isNotEmpty()) for (t in 1..3) cmds.add(CCCmd.p(t))
    val moves = cmds.map { c -> ccSteps(listOf(c), proc).map { it.dir } }
    var frontier = ArrayList<Pair<S, List<CCCmd>>>()
    val m0 = p.apples.indexOf(p.start).let { if (it >= 0) 1 shl it else 0 }
    frontier.add(S(p.start, m0) to emptyList())
    val seen = hashSetOf(S(p.start, m0))
    repeat(maxMain) {
        val next = ArrayList<Pair<S, List<CCCmd>>>()
        for ((s, prog) in frontier) {
            moves.forEachIndexed { k, mv ->
                var pos = s.pos
                var mask = s.mask
                var ok = true
                var won = false
                for (d in mv) {
                    val np = CCPos(pos.r + d.dr, pos.c + d.dc)
                    if (!p.free(np)) { ok = false; break }
                    pos = np
                    val i = p.apples.indexOf(pos)
                    if (i >= 0) mask = mask or (1 shl i)
                    if (pos == p.goal && mask == all) { won = true; break }
                }
                if (ok) {
                    if (won) return prog + cmds[k]
                    val ns = S(pos, mask)
                    if (seen.add(ns)) next.add(ns to prog + cmds[k])
                }
            }
        }
        frontier = next
    }
    return null
}

// MARK: - Model

private class ChariotModel : ArcadeModel(GameID.chariotCode.rawValue) {
    var puzzle by mutableStateOf(CCPuzzle(3, 3, List(3) { List(3) { CCThing.empty } }, CCPos(1, 0), CCPos(1, 2), emptyList(),
        false, 4, true, listOf(CCCmd(CCDir.right), CCCmd(CCDir.right)), 2))
    var program by mutableStateOf(listOf<CCCmd>())
    var procProgram by mutableStateOf(listOf<CCCmd>())
    var editingProc by mutableStateOf(false)      // the arrow keys write into P
    var pos by mutableStateOf(CCPos(0, 0))
    var eaten by mutableStateOf(setOf<CCPos>())
    var facingLeft by mutableStateOf(false)
    var running by mutableStateOf(false)
    var activeCmd by mutableStateOf<Int?>(null)
    var activeProc by mutableStateOf<Int?>(null)
    var crashAt by mutableStateOf<CCPos?>(null)
    var showing by mutableStateOf(false)        // playing the right answer after a miss
    var cheer by mutableStateOf(false)
    var hintDir by mutableStateOf<CCDir?>(null)
    var puzzleID by mutableIntStateOf(0)
    var bubble by mutableStateOf<String?>(null)
    var triedOnce by mutableStateOf(false)      // the free fix has been used up on this puzzle
    var failTrace by mutableStateOf<CCTrace?>(null)
    var wrongCmd by mutableStateOf<Int?>(null)
    var wrongProc by mutableStateOf<Int?>(null)
    var repeatUses by mutableIntStateOf(LudusStore.defaults.integer("ludus_cc_repeat_uses"))
    /** How the chariot glides to `pos` now (seconds; 0 = jump). Read by the view with `pos`. */
    var moveDur = 0.0

    private var gen = 0

    init {
        if (LudusDebug.has("LUDUS_SELFCHECK") && !checking) {
            checking = true
            LudusDice.quietly { ccSelfCheck() }
        }
    }

    /** About 75 s a level for a child: 4, then 3 from IV, 2 from VI. */
    override fun perLevel(level: Int): Int = if (level <= 3) 4 else (if (level <= 5) 3 else 2)
    override fun onBegin() = newPuzzle()

    private fun later(s: Double, f: () -> Unit) {
        val g = gen
        Main.after(s) { if (gen == g && phase == Phase.playing) f() }
    }

    // MARK: Puzzle generation

    fun make(): CCPuzzle {
        val forceProc = LudusDebug.has("LUDUS_CC_PROC")
        if (forceProc || chance(0.6, from = 8.0, to = 9.5)) makeProc()?.let { return it }
        val cols = rampInt(3, 6, to = 8.0)
        val rows = rampInt(3, 7, to = 9.0)
        val want = rampInt(2, 13, to = 9.0)
        val density = ramp(0.0, 0.28, from = 1.5, to = 7.5)
        val appleN = floor(ramp(0.0, 2.6, from = 2.6, to = 9.0) + LudusDice.unit() * 0.8).toInt()
        val loopsOn = d >= 3.5 && (chance(1.0, from = 3.5, to = 5.0) || want > 8)
        val spare = rampInt(3, 0, from = 1.0, to = 8.0)
        val preview = !chance(1.0, from = 2.5, to = 5.0)
        var best: Pair<CCPuzzle, Int>? = null
        for (attempt in 0 until 400) {
            val cells = MutableList(rows) { MutableList(cols) { CCThing.empty } }
            val all = (0 until rows).flatMap { r -> (0 until cols).map { CCPos(r, it) } }.diceShuffled()
            val start = all[0]
            val goal = all[1]
            if (abs(start.r - goal.r) + abs(start.c - goal.c) < min(want, 2)) continue
            val kinds = listOf(CCThing.hay, CCThing.hay, CCThing.jar, CCThing.lion)
            val nObs = (rows * cols * density).toInt()
            for (p in all.drop(2).take(nObs)) cells[p.r][p.c] = kinds.dicePick()!!
            val apples = all.drop(2 + nObs).take(appleN)
            for (a in apples) cells[a.r][a.c] = CCThing.apple
            var pz = CCPuzzle(rows, cols, cells, start, goal, apples, loopsOn, 0, preview, emptyList(), 0)
            val short = ccSolve(pz, 1, true) ?: continue
            val moves = short.size
            if (!loopsOn && moves > 8) continue
            val answer = if (loopsOn) (ccSolve(pz, 3, false) ?: short) else short
            pz = pz.copy(moves = moves, answer = answer, slots = min(8, answer.size + spare))
            if (answer.size > 8) continue
            val off = abs(moves - want)
            if (off <= (if (attempt < 250) 1 else 3)) return pz
            if (best == null || off < best.second) best = pz to off
        }
        return best?.first ?: puzzle
    }

    /** A procedure board: a staircase / zigzag made of one motif repeated 3–4 times. */
    private fun makeProc(): CCPuzzle? {
        val rows = 7
        val cols = 6
        val U = CCDir.up; val R = CCDir.right; val D = CCDir.down; val L = CCDir.left
        val motifs = listOf(
            listOf(R, U), listOf(R, D), listOf(L, U), listOf(L, D),
            listOf(U, R), listOf(D, R), listOf(U, L), listOf(D, L),
            listOf(R, R, U), listOf(R, R, D), listOf(L, L, U), listOf(L, L, D),
            listOf(U, U, R), listOf(D, D, R), listOf(U, U, L), listOf(D, D, L),
            listOf(R, U, U), listOf(R, D, D), listOf(L, U, U), listOf(L, D, D),
            listOf(R, D, R, U), listOf(D, R, U, R),
        )
        repeat(300) {
            val motif = motifs.dicePick()!!
            val reps = LudusDice.int(3..4)
            val route = List(reps) { motif }.flatten()
            if (route.size < 7 || route.size > 13) return@repeat
            val start = CCPos(LudusDice.below(rows), LudusDice.below(cols))
            val path = arrayListOf(start)
            var ok = true
            for (d in route) {
                val n = CCPos(path.last().r + d.dr, path.last().c + d.dc)
                if (n.r < 0 || n.r >= rows || n.c < 0 || n.c >= cols || path.contains(n)) { ok = false; break }
                path.add(n)
            }
            if (!ok) return@repeat
            val cells = MutableList(rows) { MutableList(cols) { CCThing.empty } }
            val onPath = path.toSet()
            val kinds = listOf(CCThing.hay, CCThing.hay, CCThing.jar, CCThing.lion)
            for (r in 0 until rows) for (c in 0 until cols) {
                if (!onPath.contains(CCPos(r, c)) && LudusDice.unit() < 0.42) cells[r][c] = kinds.dicePick()!!
            }
            val corners = ArrayList<CCPos>()
            for (i in 1 until route.size) if (route[i] != route[i - 1]) corners.add(path[i])
            val apples = corners.dropLast(1).diceShuffled().take(LudusDice.int(2..3))
            for (a in apples) cells[a.r][a.c] = CCThing.apple
            var pz = CCPuzzle(rows, cols, cells, start, path.last(), apples, true, 0, false, emptyList(), 0)
            val short = ccSolve(pz, 1, true) ?: return@repeat
            pz = pz.copy(moves = short.size)
            val noP = ccSolve(pz, 3, false)?.size ?: 99
            val body = ArrayList<CCCmd>()
            for (d in motif) {
                val l = body.lastOrNull()
                if (l != null && l.dir == d && l.times < 3) body[body.size - 1] = l.copy(times = l.times + 1) else body.add(CCCmd(d))
            }
            if (body.size > 3) return@repeat
            val main = ccSolveMain(pz, body, 3) ?: return@repeat
            val slots = main.size + 1
            if (!(noP > slots && main.any { it.proc })) return@repeat
            return pz.copy(slots = slots, procSlots = 3, answer = main, answerProc = body)
        }
        return null
    }

    fun newPuzzle() {
        gen += 1
        val pz = make()
        moveDur = 0.0
        puzzle = pz
        program = emptyList(); procProgram = emptyList(); editingProc = pz.procSlots > 0
        pos = pz.start
        eaten = if (pz.apples.contains(pz.start)) setOf(pz.start) else emptySet()
        facingLeft = pz.goal.c < pz.start.c
        running = false; activeCmd = null; activeProc = null; crashAt = null; showing = false; cheer = false
        hintDir = null; bubble = null
        triedOnce = false; failTrace = null; wrongCmd = null; wrongProc = null
        puzzleID += 1
        // LUDUS_CC_COACH=1: start with the answer laid out one square per step (as far as it fits).
        if (LudusDebug.has("LUDUS_CC_COACH") && pz.procSlots == 0) {
            val flat = pz.answer.flatMap { c -> List(c.times) { CCCmd(c.dir) } }
            program = flat.take(pz.slots).map { CCCmd(it.dir) }
        }
        armHint()
    }

    /** Young players (d < 4) who stall get the next right arrow glowing. */
    private fun armHint() {
        if (d >= 4 || puzzle.procSlots != 0) return
        val n = program.size
        later(ramp(4.0, 12.0, to = 4.0)) {
            if (running || program.size != n) return@later
            val flat = puzzle.answer.flatMap { c -> List(c.times) { c.dir } }
            val mine = program.flatMap { c -> List(c.times) { c.dir } }
            if (mine.size < flat.size && flat.take(mine.size) == mine) hintDir = flat[mine.size]
        }
    }

    // MARK: Editing the program

    val full: Boolean get() = program.size >= puzzle.slots
    val procFull: Boolean get() = procProgram.size >= puzzle.procSlots
    val canAdd: Boolean get() = if (editingProc) (!procFull || puzzle.loops) else (!full || puzzle.loops)

    private fun edited() {
        failTrace = null; wrongCmd = null; wrongProc = null
        hintDir = null
        if (bubble != null) bubble = null
    }

    fun add(dir: CCDir) {
        if (phase != Phase.playing || running || showing) return
        if (editingProc) {
            val last = procProgram.lastOrNull()
            if (last != null && !last.proc && last.dir == dir && last.times < 3 && procFull) {
                procProgram = procProgram.dropLast(1) + last.copy(times = last.times + 1)
            } else {
                if (procFull) { Haptics.light(); Sfx.play(SfxKind.tick); return }
                procProgram = procProgram + CCCmd(dir)
            }
        } else {
            val last = program.lastOrNull()
            if (puzzle.loops && last != null && !last.proc && last.dir == dir && last.times < 3 && full) {
                program = program.dropLast(1) + last.copy(times = last.times + 1)
            } else {
                if (full) { Haptics.light(); Sfx.play(SfxKind.tick); return }
                program = program + CCCmd(dir)
            }
        }
        edited()
        Haptics.tap(0.35)
        Sfx.play(SfxKind.tick)
        armHint()
    }

    /** The P key: a call of the procedure in the main plan. */
    fun addProc() {
        if (phase != Phase.playing || running || showing || puzzle.procSlots <= 0) return
        if (editingProc) editingProc = false
        val last = program.lastOrNull()
        if (last != null && last.proc && last.times < 3 && full) {
            program = program.dropLast(1) + last.copy(times = last.times + 1)
        } else {
            if (full) { Haptics.light(); Sfx.play(SfxKind.tick); return }
            program = program + CCCmd.p()
        }
        edited()
        Haptics.tap(0.35)
        Sfx.play(SfxKind.tick)
    }

    fun edit(proc: Boolean) {
        if (running || showing || puzzle.procSlots <= 0 || editingProc == proc) return
        editingProc = proc
        Haptics.tap(0.25)
    }

    /** Tap a step: cycles ×1 → ×2 → ×3 when repeats are on; otherwise removes it. */
    fun tapStep(i: Int, inProc: Boolean = false) {
        if (phase != Phase.playing || running || showing) return
        if (puzzle.procSlots > 0) editingProc = inProc
        if (inProc) { if (i >= procProgram.size) return } else { if (i >= program.size) return }
        if (puzzle.loops) {
            if (inProc) procProgram = procProgram.toMutableList().also { it[i] = it[i].copy(times = it[i].times % 3 + 1) }
            else program = program.toMutableList().also { it[i] = it[i].copy(times = it[i].times % 3 + 1) }
            if (repeatUses < 2) {
                repeatUses += 1
                LudusStore.defaults.set("ludus_cc_repeat_uses", repeatUses)
            }
            Sfx.play(SfxKind.pop, 0.6f)
        } else {
            remove(i, inProc)
            return
        }
        edited()
        Haptics.tap(0.3)
    }

    /** The ✕ on a step: delete it, wherever it sits. */
    fun remove(i: Int, inProc: Boolean = false) {
        if (phase != Phase.playing || running || showing) return
        if (inProc) { if (i < procProgram.size) procProgram = procProgram.toMutableList().also { it.removeAt(i) } }
        else if (i < program.size) program = program.toMutableList().also { it.removeAt(i) }
        edited()
        Sfx.play(SfxKind.whoosh, 0.4f)
        Haptics.tap(0.3)
        armHint()
    }

    fun undo() {
        if (phase != Phase.playing || running || showing) return
        if (editingProc) {
            if (procProgram.isEmpty()) return
            procProgram = procProgram.dropLast(1)
        } else {
            if (program.isEmpty()) return
            program = program.dropLast(1)
        }
        edited()
        Sfx.play(SfxKind.whoosh, 0.4f)
        Haptics.tap(0.3)
        armHint()
    }

    /** The step a coach hand points at to teach ×2 / ×3 (only where repeating is RIGHT). */
    val coachStep: Int?
        get() {
            if (!puzzle.loops || puzzle.procSlots != 0 || repeatUses >= 2 || running || showing || editingProc || program.any { it.proc }) return null
            val need = puzzle.answer.flatMap { c -> List(c.times) { c.dir } }
            fun moves(cmds: List<CCCmd>) = cmds.flatMap { c -> List(c.times) { c.dir } }
            for (i in 0 until max(0, program.size - 1)) {
                if (!(program[i].same(program[i + 1]) && program[i].times == 1)) continue
                val upTo = moves(program.subList(0, i + 2))
                if (upTo.size <= need.size && need.take(upTo.size) == upTo) return i
            }
            val last = program.lastOrNull()
            if (full && last != null && last.times < 3) {
                val mine = moves(program)
                if (mine.size < need.size && need.take(mine.size) == mine && need[mine.size] == last.dir) return program.size - 1
            }
            return null
        }

    /** The route the current plan traces (for the preview line). */
    val planTrace: CCTrace get() = ccRun(puzzle, program, procProgram)

    // MARK: Running

    fun go() {
        if (phase != Phase.playing || running || showing || program.isEmpty()) return
        run(program, procProgram, false)
    }

    /** "Show me": give up on this puzzle — a miss, and the right program drives. */
    fun giveUp() {
        if (phase != Phase.playing || running || showing) return
        gen += 1
        val last = miss(delay = 3.5 + 0.3 * puzzle.moves)
        showAnswer(last)
    }

    private fun run(prog: List<CCCmd>, proc: List<CCCmd>, isAnswer: Boolean) {
        running = true
        hintDir = null
        edited()
        val trace = ccRun(puzzle, prog, proc)
        val step = if (isAnswer) 0.3 else ramp(0.42, 0.3, to = 6.0)
        Sfx.play(SfxKind.whoosh, 0.7f)
        for (k in 1 until max(1, trace.path.size)) {
            val p = trace.path[k]
            val prevP = trace.path[k - 1]
            val ci = trace.stepOfCmd[k - 1]
            val pi = trace.stepOfProc[k - 1]
            later(step * k) {
                activeCmd = ci; activeProc = pi
                if (p.c != prevP.c) facingLeft = p.c < prevP.c
                moveDur = step * 0.9
                pos = p
                if (puzzle.apples.contains(p) && !eaten.contains(p)) {
                    eaten = eaten + p
                    Sfx.play(SfxKind.chomp)
                    Haptics.tap(0.5)
                } else {
                    Sfx.play(SfxKind.tick, 0.5f)
                }
            }
        }
        val endT = step * trace.path.size + 0.15
        later(endT) {
            val c = trace.crash
            if (c != null) {
                activeCmd = trace.stepOfCmd.lastOrNull(); activeProc = trace.stepOfProc.lastOrNull()
                crashAt = c
                Sfx.play(SfxKind.thud)
                bubble = "Neigh-ver mind!"
            }
            if (isAnswer) {
                cheer = true
                bubble = "That's one way!"
                later(1.3) { if (!dying) newPuzzle() }
                return@later
            }
            if (trace.won) {
                cheer = true
                bubble = listOf("Hay-hay!", "Whinny-ner!", "Neigh-ce!", "Gallop-tastic!").dicePick()!!
                Sfx.play(SfxKind.coin)
                // First time, as tidy as the solver's plan: 2. Fixed on the free try: 1.
                val tidy = program.size <= puzzle.answer.size && !triedOnce
                hit(if (tidy) 2 else 1)
                later(1.4) { newPuzzle() }
            } else {
                if (trace.crash == null) {
                    bubble = if (eaten.size < puzzle.apples.size && trace.path.last() == puzzle.goal) "I'm still hungry!" else "Where's the flag?"
                }
                if (!triedOnce) {
                    // The free fix: roll home, keep the plan, mark where it went wrong.
                    triedOnce = true
                    Haptics.light()
                    later(1.4) { rollHome(trace) }
                } else {
                    val last = miss(delay = 3.5 + 0.3 * puzzle.moves)
                    later(1.3) { showAnswer(last) }
                }
            }
        }
    }

    /** After the first failed run: back to the start with the plan kept, the bad step in red. */
    private fun rollHome(trace: CCTrace) {
        moveDur = 0.4
        pos = puzzle.start
        eaten = if (puzzle.apples.contains(puzzle.start)) setOf(puzzle.start) else emptySet()
        crashAt = null; activeCmd = null; activeProc = null
        facingLeft = puzzle.goal.c < puzzle.start.c
        running = false
        failTrace = trace
        if (trace.crash != null) {
            wrongCmd = trace.stepOfCmd.lastOrNull()
            wrongProc = trace.stepOfProc.lastOrNull()
        } else {
            wrongCmd = null; wrongProc = null
        }
        bubble = if (trace.crash != null) "Fix the red step!" else "Fix it — try again!"
    }

    /** After a miss: roll home, put the right program on the scroll, and drive it. */
    private fun showAnswer(final: Boolean) {
        moveDur = 0.4
        pos = puzzle.start
        eaten = if (puzzle.apples.contains(puzzle.start)) setOf(puzzle.start) else emptySet()
        crashAt = null; activeCmd = null; activeProc = null; bubble = null
        failTrace = null; wrongCmd = null; wrongProc = null
        program = puzzle.answer
        procProgram = puzzle.answerProc
        editingProc = false
        showing = true
        running = true
        facingLeft = puzzle.goal.c < puzzle.start.c
        later(0.7) { run(puzzle.answer, puzzle.answerProc, true) }
    }

    override fun botAct(correct: Boolean) {
        if (running || showing) return
        if (correct) {
            program = puzzle.answer
            procProgram = puzzle.answerProc
        } else {
            // A plausible slip that really fails: one arrow turned, a P call one short, or a stray arrow up front.
            val ans = puzzle.answer
            val tries = ArrayList<List<CCCmd>>()
            for (i in ans.indices.botShuffled()) {   // the bot sequence: a seeded miss shows the same slip
                val w = ans.toMutableList()
                if (w[i].proc) {
                    if (w[i].times > 1) w[i] = w[i].copy(times = w[i].times - 1) else w.removeAt(i)
                } else {
                    w[i] = w[i].copy(dir = CCDir.entries[(w[i].dir.ordinal + 1 + LudusDice.botBelow(3)) % 4])
                }
                tries.add(w)
            }
            for (d in CCDir.entries.botShuffled()) tries.add(listOf(CCCmd(d)) + ans)
            val wrong = tries.firstOrNull { it.isNotEmpty() && !ccRun(puzzle, it, puzzle.answerProc).won } ?: listOf(CCCmd(CCDir.up))
            program = wrong.take(puzzle.slots)
            procProgram = puzzle.answerProc
        }
        go()
    }

    companion object {
        var checking = false
    }
}

/** LUDUS_SELFCHECK=1: every board's answer really wins and fits its scroll; procedure boards
 *  use P and have NO plan without P that fits the main scroll. */
private fun ccSelfCheck() {
    val m = ChariotModel()
    val lines = ArrayList<String>()
    for (lv in listOf(1, 3, 5, 7, 8, 9, 10)) {
        m.startLevel = lv; m.level = lv
        var bad = 0; var procN = 0; var procBad = 0; var n = 0; var maxMoves = 0
        repeat(if (lv >= 8) 40 else 80) {
            val pz = m.make()
            n += 1
            val t = ccRun(pz, pz.answer, pz.answerProc)
            if (!t.won || pz.answer.size > pz.slots) bad += 1
            maxMoves = max(maxMoves, pz.moves)
            if (pz.procSlots > 0) {
                procN += 1
                val noP = ccSolve(pz, 3, false)?.size ?: 99
                if (noP <= pz.slots || !pz.answer.any { it.proc } || pz.answerProc.size > pz.procSlots) procBad += 1
            }
        }
        lines.add("L$lv: boards=$n bad=$bad maxMoves=$maxMoves proc=$procN procBad=$procBad")
    }
    LudusDebug.log("CHARIOT SELFCHECK")
    for (l in lines) LudusDebug.log(l)
}

// MARK: - Pictures

/** The arena: blue sky, a ring of stands with a dotted crowd, and raked sand below. */
@Composable
private fun CCBackdrop() {
    PtCanvas(Modifier.fillMaxSize()) { sz ->
        val w = sz.width
        val h = sz.height
        drawRect(Brush.verticalGradient(listOf(colorHex(0xe7c48a), colorHex(0xd6a964), colorHex(0xc9965a)), 0f, h), Offset.Zero, sz)
        var y = h * 0.2f
        var k = 0
        while (y < h) {
            val p = Path().apply { moveTo(0f, y); cubicTo(w * 0.3f, y - 8, w * 0.7f, y + 14, w, y + 6) }
            drawPath(p, Color.Black.opacity(if (k % 2 == 0) 0.05f else 0.03f), style = Stroke(2f))
            y += 26; k += 1
        }
        drawRect(Brush.verticalGradient(listOf(colorHex(0x5fa8e0), colorHex(0x9fd0f0)), 0f, h * 0.06f), Offset.Zero, Size(w, h * 0.06f))
        // The stands: three tiers with a dotted crowd.
        val top = h * 0.06f
        val sh = h * 0.13f
        val tiers = 3
        val th = sh / tiers
        val colours = listOf(0xe0684f, 0x4fa6cf, 0xf5c542, 0x63b96b, 0xa96fd6, 0xf6ecd4)
        for (t in 0 until tiers) {
            val ty = top + t * th
            drawRect(colorHex(if (t % 2 == 0) 0xb88a5c else 0xa77a4f), Offset(0f, ty), Size(w, th))
            var x = (t % 2) * 7f + 4
            var i = t * 3
            while (x < w) {
                val c = colours[(i * 7 + t) % colours.size]
                drawOval(colorHex(0xf1c79a), Offset(x, ty + th * 0.18f), Size(10f, 10f))
                drawRoundRect(colorHex(c), Offset(x - 1, ty + th * 0.18f + 9), Size(12f, th * 0.5f), CornerRadius(3f))
                x += 15; i += 1
            }
        }
        drawRect(colorHex(0x7a5232), Offset(0f, top + sh), Size(w, 6f))
    }
}

/** A hay bale (s = the square): a rounded golden block with straw lines and a twine band. */
private fun DrawScope.drawHay(c: Offset, s: Float) {
    val w = s * 0.78f
    val h = s * 0.6f
    val r = Rect(c.x - w / 2, c.y - h / 2, c.x + w / 2, c.y + h / 2)
    drawRoundRect(Color.Black.opacity(0.25f), Offset(r.left, r.top + s * 0.05f), r.size, CornerRadius(s * 0.16f))
    drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xf3d36b), colorHex(0xc99a2e)), r.top, r.bottom), r.topLeft, r.size, CornerRadius(s * 0.16f))
    val total = 4 * s * 0.03f + 3 * s * 0.08f
    for (i in 0 until 4) {
        val yy = c.y - total / 2 + i * (s * 0.11f)
        drawRoundRect(colorHex(0xa77a1e).opacity(0.5f), Offset(r.left + s * 0.1f, yy), Size(w - s * 0.2f, s * 0.03f), CornerRadius(s * 0.015f))
    }
    drawRect(colorHex(0x8a4b2a), Offset(c.x - s * 0.035f, r.top), Size(s * 0.07f, h))
}

/** The charioteer (s × s at its top-left): a round face in a bronze helmet with a red crest. */
private fun DrawScope.drawDriver(o: Offset, s: Float) {
    val m = Offset(o.x + s / 2, o.y + s / 2)
    drawCircle(colorHex(0xf1c79a), s * 0.4f, Offset(m.x, m.y + s * 0.1f))
    drawCircle(colorHex(0x2a1a10), s * 0.05f, Offset(m.x + s * 0.16f, m.y + s * 0.12f))
    colCapsule(Offset(m.x + s * 0.12f, m.y + s * 0.3f), s * 0.2f, s * 0.06f, colorHex(0x8a2a1a))
    val hr = s * 0.45f
    val hc = Offset(m.x, m.y + s * 0.02f)
    drawArc(colorHex(0xd9a84a), 180f, 180f, true, Offset(hc.x - hr, hc.y - hr), Size(hr * 2, hr * 2))
    colCapsule(Offset(m.x, m.y - s * 0.42f), s * 0.7f, s * 0.22f, colorHex(0xd0402a))
}

/** The cart (behind the horse) in its 0.36·s × 0.62·s frame. */
private fun DrawScope.drawCart(s: Float) {
    val fw = s * 0.36f
    val fh = s * 0.62f
    val cx = fw / 2
    // Driver: bottom on the frame's bottom, raised 0.3·s.
    val ds = s * 0.3f
    drawDriver(Offset(cx - ds / 2, fh - ds - s * 0.3f), ds)
    // Body
    val bw = s * 0.34f
    val bh = s * 0.3f
    val bx = cx - bw / 2
    val by = fh - bh - s * 0.08f
    val body = Path().apply {
        moveTo(bx, by)
        quadraticTo(bx + bw * 0.95f, by, bx + bw, by + bh * 0.75f)
        lineTo(bx + bw, by + bh); lineTo(bx, by + bh); close()
    }
    drawPath(body, Brush.verticalGradient(listOf(colorHex(0xe0684f), colorHex(0x9c3a26)), by, by + bh))
    // Wheel
    val ws = s * 0.3f
    val wc = Offset(cx - s * 0.02f, fh - ws / 2 + s * 0.02f)
    drawCircle(colorHex(0x4a2a14), ws / 2, wc, style = Stroke(ws * 0.14f))
    for (i in 0 until 4) colCapsule(wc, ws * 0.08f, ws * 0.86f, colorHex(0x6a3a1c), i * 45f)
    drawCircle(colorHex(Lu.gold), ws * 0.11f, wc)
}

/** The chariot: a horse pulling a little two-wheeled cart with a charioteer. */
@Composable
private fun CCChariot(s: Float, left: Boolean, bump: Boolean, modifier: Modifier = Modifier) {
    val tilt by animateFloatAsState(if (bump) -10f else 0f, swiftSpring(0.2, 0.3), label = "bump")
    Row(
        modifier.graphicsLayer { scaleX = if (left) -1f else 1f }.graphicsLayer { rotationZ = tilt * (if (left) -1f else 1f) },
        horizontalArrangement = Arrangement.spacedBy((-s * 0.12f).dp), verticalAlignment = Alignment.Bottom,
    ) {
        PtCanvas(Modifier.size((s * 0.36f).dp, (s * 0.62f).dp)) { drawCart(s) }
        // The emoji faces left; flip it to face the cart's way.
        LuText("🐎", sysFont(s * 0.6f), maxLines = 1, modifier = Modifier.graphicsLayer { scaleX = -1f })
    }
}

/** The finish post: a chequered flag on a pole, ringed by a laurel. */
@Composable
private fun CCFlag(s: Float, waving: Boolean, modifier: Modifier) {
    val w = colBreath(waving, 0.6)
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(Modifier.size((s * 0.84f).dp).drawBehind { drawCircle(colorHex(Lu.gold).opacity(0.28f)) })
        Symbol("laurel.leading", s * 0.42f, colorHex(0x4e8a3a), Modifier.offset((-s * 0.2f).dp, (s * 0.06f).dp), weight = FontWeight.Bold)
        Symbol("laurel.trailing", s * 0.42f, colorHex(0x4e8a3a), Modifier.offset((s * 0.2f).dp, (s * 0.06f).dp), weight = FontWeight.Bold)
        LuText("🏁", sysFont(s * 0.46f), maxLines = 1, modifier = Modifier.graphicsLayer { rotationZ = 4f - 12f * w.value })
    }
}

@Composable
private fun CCArrowGlyph(dir: CCDir, size: Float, color: Color, modifier: Modifier = Modifier) = ColArrowGlyph(dir.ordinal, size, color, modifier)

@Composable
private fun CCXBadge(size: Float, disc: Int, modifier: Modifier = Modifier) = ColXBadge(size, disc, modifier)

// MARK: - View

@Composable
fun ChariotCodeView(onClose: () -> Unit) {
    val model = remember { ChariotModel() }
    ArcadeShell(
        model,
        GameID.chariotCode.spec ?: GameSpec("Chariot Code", "", "", GameID.chariotCode),
        accent = Lu.coral,
        onClose = onClose,
        backdrop = { CCBackdrop() },
    ) {
        Column(Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            HUDSpace(60f)
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CCArena(model, maxWidth.value, maxHeight.value)
            }
            CCScroll(model)
            CCPad(model)
        }
    }
}

@Composable
private fun CCArena(model: ChariotModel, aw: Float, ah: Float) {
    val pz = model.puzzle
    val gap = 4f
    val cs = min(if (aw > 500) 128f else 118f, min((aw - gap * (pz.cols - 1)) / pz.cols, (ah - gap * (pz.rows - 1)) / pz.rows))
    val gw = cs * pz.cols + gap * (pz.cols - 1)
    val gh = cs * pz.rows + gap * (pz.rows - 1)
    fun centre(p: CCPos) = Offset(p.c * (cs + gap) + cs / 2, p.r * (cs + gap) + cs / 2)
    key(model.puzzleID) {
        val appear = remember { Animatable(0f) }
        LaunchedEffect(Unit) { appear.animateTo(1f, swiftSpring(0.45, 0.8)) }
        Box(
            Modifier
                .graphicsLayer { val s = 0.9f + 0.1f * appear.value; scaleX = s; scaleY = s; alpha = appear.value.coerceIn(0f, 1f) }
                .requiredSize((gw + 16).dp, (gh + 16).dp)
                .dropShadow(RoundedCornerShape(18.dp), Color.Black.opacity(0.25f), 8.dp, y = 4.dp)
                .drawBehind {
                    val k = density
                    drawRoundRect(colorHex(0x8a5a32), cornerRadius = CornerRadius(18 * k))
                    drawRoundRect(colorHex(0x5e3a1e), Offset(1.5f * k, 1.5f * k), Size(size.width - 3 * k, size.height - 3 * k),
                        CornerRadius(16.5f * k), style = Stroke(3 * k))
                }
                .padding(8.dp),
        ) {
            Box(Modifier.size(gw.dp, gh.dp)) {
                val measurer = androidx.compose.ui.text.rememberTextMeasurer()
                // Track squares, the route lines and the still things (drawn once per change).
                val trace = model.planTrace
                val showPlan = (pz.preview || model.showing) && model.program.isNotEmpty() && !model.running && model.failTrace == null
                val fail = if (!model.running) model.failTrace else null
                PtCanvas(Modifier.size(gw.dp, gh.dp)) {
                    for (r in 0 until pz.rows) for (c in 0 until pz.cols) {
                        val ctr = centre(CCPos(r, c))
                        val tl = Offset(ctr.x - cs / 2, ctr.y - cs / 2)
                        drawRoundRect(colorHex(if ((r + c) % 2 == 0) 0xf0d59c else 0xe6c78a), tl, Size(cs, cs), CornerRadius(cs * 0.14f))
                        drawRoundRect(colorHex(0xb98c52).opacity(0.6f), tl, Size(cs, cs), CornerRadius(cs * 0.14f), style = Stroke(1.5f))
                    }
                    fun route(t: CCTrace): Path = Path().apply {
                        val p0 = centre(t.path[0]); moveTo(p0.x, p0.y)
                        for (q in t.path.drop(1)) { val pq = centre(q); lineTo(pq.x, pq.y) }
                        t.crash?.let { cr ->
                            val a = centre(t.path.last()); val b = centre(cr)
                            lineTo((a.x + b.x) / 2, (a.y + b.y) / 2)
                        }
                    }
                    if (showPlan) drawPath(route(trace), colorHex(0x7a3e1c).opacity(0.55f), style = Stroke(cs * 0.1f, cap = StrokeCap.Round,
                        join = StrokeJoin.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(cs * 0.02f, cs * 0.2f))))
                    if (fail != null) {
                        drawPath(route(fail), colorHex(0xc0392b).opacity(0.7f), style = Stroke(cs * 0.09f, cap = StrokeCap.Round,
                            join = StrokeJoin.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(cs * 0.16f, cs * 0.12f))))
                        if (fail.crash == null) fail.path.lastOrNull()?.let { end -> drawCircle(colorHex(0xc0392b), cs * 0.4f, centre(end), style = Stroke(3f)) }
                    }
                    for (r in 0 until pz.rows) for (c in 0 until pz.cols) {
                        val ctr = centre(CCPos(r, c))
                        when (pz.cells[r][c]) {
                            CCThing.hay -> drawHay(ctr, cs)
                            CCThing.jar -> { drawTextPt(measurer, "🏺", sysFont(cs * 0.6f), ctr) }
                            CCThing.lion -> {
                                val sz = drawTextPt(measurer, "🦁", sysFont(cs * 0.56f), ctr)
                                // 💤 pinned to the lion's top-right corner, nudged out.
                                val zs = measureTextPtSafe(measurer, "💤", sysFont(cs * 0.26f))
                                drawTextPt(measurer, "💤", sysFont(cs * 0.26f),
                                    Offset(ctr.x + sz.width / 2 - zs.width / 2 + cs * 0.1f, ctr.y - sz.height / 2 + zs.height / 2 - cs * 0.12f))
                            }
                            else -> {}
                        }
                    }
                }
                if (fail?.crash != null) {
                    val a = centre(fail.path.last())
                    val b = centre(fail.crash)
                    CCXBadge(cs * 0.34f, 0xc0392b, Modifier.position((a.x + b.x) / 2, (a.y + b.y) / 2))
                }
                // Apples (they pop when eaten).
                for (ap in pz.apples) {
                    AnimatedVisibility(!model.eaten.contains(ap), Modifier.position(centre(ap)),
                        enter = scaleIn(swiftSpring(0.3, 0.5), 0.1f) + fadeIn(swiftSpring(0.3, 0.5)),
                        exit = scaleOut(swiftSpring(0.3, 0.5), 0.1f) + fadeOut(swiftSpring(0.3, 0.5))) {
                        LuText("🍎", sysFont(cs * 0.5f), maxLines = 1)
                    }
                }
                CCFlag(cs, model.phase == ArcadeModel.Phase.playing, Modifier.position(centre(pz.goal)))
                val crash = model.crashAt
                AnimatedVisibility(crash != null && pz.inside(crash), Modifier.position(centre(crash ?: CCPos(0, 0))),
                    enter = scaleIn(swiftSpring(0.3, 0.6), 0.2f) + fadeIn(swiftSpring(0.3, 0.6)),
                    exit = scaleOut(swiftSpring(0.3, 0.6), 0.2f) + fadeOut(swiftSpring(0.3, 0.6))) {
                    LuText("💥", sysFont(cs * 0.5f), maxLines = 1)
                }
                // On the big boards the chariot overhangs its square a little so it still reads.
                val target = centre(model.pos)
                val dur = model.moveDur
                val px by animateFloatAsState(target.x, if (dur <= 0) androidx.compose.animation.core.snap() else easeInOut(dur), label = "cx")
                val py by animateFloatAsState(target.y, if (dur <= 0) androidx.compose.animation.core.snap() else easeInOut(dur), label = "cy")
                CCChariot(max(cs, min(cs * 1.4f, 88f)), model.facingLeft, model.crashAt != null,
                    Modifier.zIndex(3f).positionLayer { Offset(px, py) })
                val b = model.bubble
                AnimatedVisibility(b != null,
                    Modifier.zIndex(4f).position(min(max(target.x, 70f), gw - 70), max(14f, target.y - cs * 0.62f)),
                    enter = scaleIn(swiftSpring(0.3, 0.6), 0.3f) + fadeIn(swiftSpring(0.3, 0.6)),
                    exit = scaleOut(swiftSpring(0.3, 0.6), 0.3f) + fadeOut(swiftSpring(0.3, 0.6))) {
                    val last = remember { mutableStateOf(b ?: "") }
                    if (b != null) last.value = b
                    LuText(last.value, luFont(15f, Heavy), colorHex(Lu.inkDark), maxLines = 1,
                        modifier = Modifier.fixedSize()
                            .dropShadow(RoundedCornerShape(50), Color.Black.opacity(0.2f), 3.dp, y = 2.dp)
                            .drawBehind { drawRoundRect(Color.White, cornerRadius = CornerRadius(size.height / 2)) }
                            .padding(horizontal = 10.dp, vertical = 6.dp))
                }
                AnimatedVisibility(model.cheer,
                    Modifier.zIndex(4f).position(min(gw - cs * 0.3f, centre(pz.goal).x + cs * 0.55f), centre(pz.goal).y + cs * 0.1f),
                    enter = scaleIn(swiftSpring(0.35, 0.5), 0.2f) + fadeIn(swiftSpring(0.35, 0.5)), exit = fadeOut()) {
                    LuText("🎉", sysFont(cs * 0.6f), maxLines = 1)
                }
            }
        }
    }
}

/** Centre at a point read in the layout phase (an animated position). */
private fun Modifier.positionLayer(at: () -> Offset): Modifier = positionBy(at)

private fun measureTextPtSafe(m: androidx.compose.ui.text.TextMeasurer, s: String, st: androidx.compose.ui.text.TextStyle): Size =
    measureTextPt(m, s, st)

// MARK: The program scroll

private fun ccScrollPath(r: Rect, k: Float): Path = Path().apply {
    addRoundRect(RoundRect(Rect(r.left + 6 * k, r.top, r.right - 6 * k, r.bottom), CornerRadius(8 * k)))
    addRoundRect(RoundRect(Rect(r.left, r.top + 2 * k, r.left + 12 * k, r.bottom - 2 * k), CornerRadius(6 * k)))
    addRoundRect(RoundRect(Rect(r.right - 12 * k, r.top + 2 * k, r.right, r.bottom - 2 * k), CornerRadius(6 * k)))
}

@Composable
private fun CCScroll(model: ChariotModel) {
    val pz = model.puzzle
    val proc = pz.procSlots > 0
    Box {
        Column(
            Modifier
                .drawBehind {
                    val k = density
                    val p = ccScrollPath(Rect(Offset.Zero, size), k)
                    drawPath(p, Brush.verticalGradient(listOf(colorHex(0xf7e7c0), colorHex(0xe8cf98))))
                    drawPath(p, colorHex(0xa77a44), style = Stroke(2 * k))
                }
                .padding(start = 10.dp, end = 10.dp, top = 13.dp, bottom = 9.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (proc) CCRow(model, "P", pz.procSlots, model.procProgram, true)
            CCRow(model, if (proc) "GO" else null, pz.slots, model.program, false)
            // Hidden (not removed) while running, so the scroll doesn't change height mid-drive.
            if (pz.loops || model.triedOnce) {
                val fix = model.triedOnce && !model.showing
                Row(Modifier.graphicsLayer { alpha = if (model.running) 0f else 1f },
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    LuText(if (fix) "One free fix — change the plan, then GO"
                    else if (proc) "P = a mini-plan. Fill P, then use it with the P key"
                    else "Tap a step for ×2, ×3 · ✕ deletes it",
                        luFont(13f, Heavy), colorHex(if (fix) 0x9c2a1a else 0x5a3414), maxLines = 1, minimumScaleFactor = 0.7f,
                        modifier = Modifier.weight(1f, fill = false))
                    if (fix) {
                        LuText("Show me", luFont(14f, Heavy), Color.White, maxLines = 1,
                            modifier = Modifier.testTag("cc.showme").tap("Show me") { model.giveUp() }
                                .drawBehind { drawRoundRect(colorHex(0x6a4a3a), cornerRadius = CornerRadius(size.height / 2)) }
                                .padding(horizontal = 9.dp, vertical = 4.dp))
                    }
                }
            }
        }
        if (model.showing) {
            LuText("ONE WAY THAT WORKS", luFont(11f, Heavy).tracking(1.2f), Color.White, maxLines = 1,
                modifier = Modifier.align(Alignment.TopEnd).offset((-10).dp, (-9).dp)
                    .drawBehind { drawRoundRect(colorHex(0x4e8a3a), cornerRadius = CornerRadius(size.height / 2)) }
                    .padding(horizontal = 8.dp, vertical = 3.dp))
        }
    }
}

/** One row of slots — the main plan, or P's body. */
@Composable
private fun CCRow(model: ChariotModel, label: String?, count: Int, steps: List<CCCmd>, inProc: Boolean) {
    val pz = model.puzzle
    val editing = pz.procSlots > 0 && model.editingProc == inProc && !model.running && !model.showing
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
            Modifier
                .drawBehind {
                    if (editing) {
                        val k = density
                        drawRoundRect(colorHex(Lu.gold), Offset(1.25f * k, 1.25f * k), Size(size.width - 2.5f * k, size.height - 2.5f * k),
                            CornerRadius(12 * k), style = Stroke(2.5f * k))
                    }
                }
                .tap { model.edit(inProc) }
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            if (label != null) {
                Box(Modifier.size(34.dp)
                    .drawBehind { drawRoundRect(colorHex(if (editing) Lu.gold else (if (inProc) 0x6a3a8a else 0x6a4a3a)), cornerRadius = CornerRadius(9 * density)) }
                    .tap(label) { model.edit(inProc) }, contentAlignment = Alignment.Center) {
                    LuText(label, luFont(if (label.length > 1) 13f else 18f, FontWeight.Black), colorHex(if (editing) Lu.inkDark else 0xfff4dc), maxLines = 1)
                }
            }
            for (i in 0 until count) CCSlot(model, i, steps, inProc)
        }
    }
}

@Composable
private fun CCSlot(model: ChariotModel, i: Int, steps: List<CCCmd>, inProc: Boolean) {
    val cmd = steps.getOrNull(i)
    val active = model.running && (if (inProc) model.activeProc == i else model.activeCmd == i)
    val wrong = !model.running && (if (inProc) model.wrongProc == i else model.wrongCmd == i)
    val side = if ((if (inProc) model.puzzle.slots else max(model.puzzle.slots, if (model.puzzle.procSlots > 0) 7 else 0)) > 6) 38f else 44f
    val coach = !inProc && model.coachStep == i
    val sc by animateFloatAsState(if (active) 1.12f else 1f, swiftSpring(0.2, 0.5), label = "active")
    val label = cmd?.let { c ->
        "Step ${i + 1}: " + (if (c.proc) "P, the mini-plan" else listOf("up", "right", "down", "left")[c.dir.ordinal]) +
            (if (c.times > 1) " times ${c.times}" else "") + (if (wrong) ", fix this step" else "")
    } ?: "Step ${i + 1}: empty"
    Box(Modifier.zIndex(if (coach) 2f else 0f)) {
        Box(
            Modifier
                .graphicsLayer { scaleX = sc; scaleY = sc; alpha = if (cmd == null) PLAIN_DISABLED_ALPHA else 1f }   // an empty slot: `.disabled(cmd == nil)`
                .answerMark(if (wrong) AnswerVerdict.wrong else null, 18.dp, Alignment.TopStart, 5.dp)
                .size(side.dp)
                .drawBehind {
                    val k = density
                    val r = CornerRadius(9 * k)
                    val fill = if (cmd == null) colorHex(0xd9bd84).opacity(0.5f)
                    else colorHex(if (model.showing) 0x4e8a3a else if (active) Lu.gold else if (wrong) 0xc0392b else if (cmd.proc) 0x6a3a8a else 0x8a4b2a)
                    drawRoundRect(fill, cornerRadius = r)
                    if (cmd == null) drawRoundRect(colorHex(0x8a6a3a).opacity(0.5f), Offset(0.75f * k, 0.75f * k), Size(size.width - 1.5f * k, size.height - 1.5f * k), r,
                        style = Stroke(1.5f * k, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4 * k, 3 * k))))
                    if (wrong) drawRoundRect(Color.White, Offset(1.25f * k, 1.25f * k), Size(size.width - 2.5f * k, size.height - 2.5f * k), r,
                        style = answerStroke(AnswerVerdict.wrong, 2.5f * k))
                }
                .testTag("cc.${if (inProc) "p" else "s"}.$i")
                .semantics { contentDescription = label }
                .tap(enabled = cmd != null) { model.tapStep(i, inProc) },
            contentAlignment = Alignment.Center,
        ) {
            if (cmd != null) {
                val ink = colorHex(if (active) Lu.inkDark else 0xfff4dc)
                if (cmd.proc) LuText("P", luFont(side * 0.5f, FontWeight.Black), ink, maxLines = 1)
                else CCArrowGlyph(cmd.dir, side * 0.48f, ink)
                if (cmd.times > 1) {
                    LuText("×${cmd.times}", luFont(13f, FontWeight.Black), colorHex(if (active) Lu.gold else Lu.inkDark), maxLines = 1,
                        modifier = Modifier.offset((side * 0.34f).dp, (-side * 0.38f).dp).fixedSize()
                            .drawBehind { drawRoundRect(colorHex(if (active) Lu.inkDark else Lu.gold), cornerRadius = CornerRadius(size.height / 2)) }
                            .padding(horizontal = 4.dp, vertical = 1.dp))
                }
            }
        }
        // With repeats on, a tap cycles ×1 → ×2 → ×3 — so every step also wears a ✕ to delete it.
        if (cmd != null && model.puzzle.loops && !model.running && !model.showing) {
            Box(Modifier.align(Alignment.BottomStart).offset((-9).dp, 9.dp).size(26.dp)
                .testTag("cc.x.${if (inProc) "p" else "s"}.$i")
                .tap("Delete step ${i + 1}") { model.remove(i, inProc) }, contentAlignment = Alignment.Center) {
                CCXBadge(17f, 0x5a3414)
            }
        }
        if (coach) CCCoach(Modifier.align(Alignment.TopCenter).offset(y = (-46).dp))
    }
}

/** The coach mark for repeats: a bouncing hand over a step, "Tap: ×2!". */
@Composable
private fun CCCoach(modifier: Modifier) {
    val bob = colBreath(true, 0.5)
    Column(modifier.fixedSize().graphicsLayer { translationY = (-2f + 6f * bob.value) * density },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy((-2).dp)) {
        LuText("Tap: ×2!", luFont(14f, Heavy), colorHex(Lu.inkDark), maxLines = 1,
            modifier = Modifier.fixedSize()
                .dropShadow(RoundedCornerShape(50), Color.Black.opacity(0.25f), 2.dp, y = 1.dp)
                .drawBehind { drawRoundRect(Color.White, cornerRadius = CornerRadius(size.height / 2)) }
                .padding(horizontal = 7.dp, vertical = 3.dp))
        LuText("👇", sysFont(22f), maxLines = 1)
    }
}

// MARK: Arrow pad + GO

/** A 3-D key: a face on a darker base 4 pt below. [a] is iOS's `.opacity` on the key, which SwiftUI
 *  applies to each piece on its own (no compositing group): the base shows through the faded face,
 *  so a dimmed key reads darker than one faded as a single layer. */
private fun Modifier.ccKey(face: Brush, base: Color, radius: Float, a: Float = 1f): Modifier = drawBehind {
    val k = density
    drawRoundRect(base, Offset(0f, 4 * k), size, CornerRadius(radius * k), alpha = a)
    drawRoundRect(face, cornerRadius = CornerRadius(radius * k), alpha = a)
}

/** The key's label, faded on its own over the faded key (see [ccKey]). */
private fun Modifier.leafAlpha(a: Float): Modifier = if (a >= 1f) this else graphicsLayer { alpha = a }

@Composable
private fun CCPad(model: ChariotModel) {
    val proc = model.puzzle.procSlots > 0
    val editable = !model.running && !model.showing
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy((if (proc) 6 else 8).dp), verticalAlignment = Alignment.CenterVertically) {
        for (d in listOf(CCDir.left, CCDir.up, CCDir.down, CCDir.right)) {
            CCArrowKey(d, model.hintDir == d, if (proc) 46f else 54f, editable && model.canAdd) { model.add(d) }
        }
        if (proc) {
            val en = editable && !(model.full && model.program.lastOrNull()?.proc != true)
            val pa = (if (editable) 1f else 0.5f) * (if (en) 1f else PLAIN_DISABLED_ALPHA)
            Box(Modifier.size(46.dp, 64.dp)
                .ccKey(Brush.verticalGradient(listOf(colorHex(0x8a5aaa), colorHex(0x6a3a8a))), colorHex(0x3a1a4a), 14f, pa)
                .testTag("cc.key.p").tap("Add P, the mini-plan", enabled = en) { model.addProc() }, contentAlignment = Alignment.Center) {
                LuText("P", luFont(26f, FontWeight.Black), colorHex(0xfff4dc), Modifier.leafAlpha(pa), maxLines = 1)
            }
        }
        val empty = if (model.editingProc) model.procProgram.isEmpty() else model.program.isEmpty()
        val ua = if (!editable || empty) 0.45f * PLAIN_DISABLED_ALPHA else 1f
        Box(Modifier.size((if (proc) 42 else 48).dp, 64.dp)
            .drawBehind { drawRoundRect(colorHex(0x6a4a3a), cornerRadius = CornerRadius(14 * density), alpha = ua) }
            .testTag("cc.undo").tap("Delete the last step", enabled = editable && !empty) { model.undo() }, contentAlignment = Alignment.Center) {
            Box(Modifier.leafAlpha(ua)) { Symbol("delete.left.fill", 22f, colorHex(0xfff4dc), weight = FontWeight.Bold) }
        }
        val goOK = editable && model.program.isNotEmpty()
        val ga = if (goOK) 1f else 0.5f * PLAIN_DISABLED_ALPHA
        Column(Modifier.weight(1f).heightIn(min = 64.dp)
            .ccKey(Brush.verticalGradient(listOf(colorHex(0x8fd987), colorHex(Lu.mint))), luShade(Lu.mint, -70), 16f, ga)
            .testTag("cc.go").tap("GO", enabled = goOK) { model.go() },
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            LuText("🏇", sysFont(26f), modifier = Modifier.leafAlpha(ga), maxLines = 1)
            LuText("GO", luFont(20f), colorHex(Lu.inkDark), Modifier.leafAlpha(ga), maxLines = 1)
        }
    }
}

@Composable
private fun CCArrowKey(dir: CCDir, glow: Boolean, width: Float, enabled: Boolean, action: () -> Unit) {
    val pulse = colBreath(glow, 0.5)
    val ka = if (enabled) 1f else 0.5f * PLAIN_DISABLED_ALPHA
    Box(
        Modifier.size(width.dp, 64.dp)
            .ccKey(Brush.verticalGradient(listOf(colorHex(0xb0643a), colorHex(0x8a4b2a))), colorHex(0x4a2a14), 14f, ka)
            .drawWithGlow(glow, ka) { pulse.value }
            .testTag("cc.key.${dir.name}")
            .tap("Add a step: " + listOf("up", "right", "down", "left")[dir.ordinal], enabled = enabled, onClick = action),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.leafAlpha(ka)) { CCArrowGlyph(dir, 26f, colorHex(0xfff4dc)) }
    }
}

/** The hint glow: a 4-pt gold ring that breathes out to 1.08×. */
private fun Modifier.drawWithGlow(on: Boolean, a: Float, t: () -> Float): Modifier = if (!on) this else drawBehind {
    val k = density
    val s = 1f + 0.08f * t()
    val w = size.width * s
    val h = size.height * s
    drawRoundRect(colorHex(Lu.gold), Offset((size.width - w) / 2, (size.height - h) / 2), Size(w, h), CornerRadius(14 * k * s), style = Stroke(4 * k), alpha = a)
}
