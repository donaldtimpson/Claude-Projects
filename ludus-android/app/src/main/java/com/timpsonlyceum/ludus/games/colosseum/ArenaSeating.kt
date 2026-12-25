package com.timpsonlyceum.ludus.games.colosseum

import com.timpsonlyceum.ludus.core.botPick
import com.timpsonlyceum.ludus.core.LudusDice
import com.timpsonlyceum.ludus.core.dicePick
import com.timpsonlyceum.ludus.core.diceShuffled
import com.timpsonlyceum.ludus.core.fadeLayer
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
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
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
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
import com.timpsonlyceum.ludus.core.Symbol
import com.timpsonlyceum.ludus.core.answerStroke
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.easeInOut
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luGlass
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.luShade
import com.timpsonlyceum.ludus.core.measureTextPt
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.rememberGameTime
import com.timpsonlyceum.ludus.core.shadow
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tap
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.HUDSpace
import com.timpsonlyceum.ludus.kit.feelBump
import com.timpsonlyceum.ludus.kit.shellFrame
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

// MARK: - Arena Seating  (Brain Benders · logic grid) — ArenaSeatingView.swift
//
// The fans are pouring in and every seat must be filled: no fan twice in a row or a column (a Latin
// square). Tap a seat, then a fan (or tap a fan, then seats; or drag a fan onto a seat). Every
// placement is checked at once: a wrong fan is flagged with the reason and the right one is seated
// in its place. The 💡 hint teaches the METHOD for the easiest seat (first press: where to look and
// why; second press: the answer); it also comes by itself after a quiet spell. A finished block
// becomes a packed arena: the fans do the wave and the stands behind fill up as the grid does.
//
// Difficulty (`d`): I 2 × 2 then 3 × 3 with one empty seat; II–IV 3 × 3, more seats; V 4 × 4 boxed;
// VI–VII 6 × 6 boxed and SIGHTLINES; IX CAGES (killer sudoku). Every puzzle is logic-solvable.

private data class ASFanKind(val emoji: String, val name: String, val hex: Int)

private val asFans = listOf(
    ASFanKind("🦁", "lion", 0xe8973a), ASFanKind("🦅", "eagle", 0x4fa6cf), ASFanKind("🐺", "wolf", 0x7a8494),
    ASFanKind("🐘", "elephant", 0x5fae68), ASFanKind("🐴", "horse", 0xc0503a), ASFanKind("🤴", "emperor", 0x9a3c8c),
)
private val asNumberHex = listOf(0xe0684f, 0xe8973a, 0xd9ad2c, 0x5fae68, 0x4fa6cf, 0xa96fd6)

private data class ASHint(
    val cell: Int, val value: Int,
    val area: List<Int>,
    val clue: Int? = null,
    val cage: Int? = null,
    val strong: Boolean,
    val point: Boolean,              // pulse the very seat (otherwise only the area glows)
    val text: String, val say: String,
)

private data class ASLook(val emoji: String? = null, val number: Int? = null, val hex: Int, val tall: Float? = null)

private enum class ASTone { plain, good, bad, hint, rule }

private data class ASWave(val cells: List<Int>, val start: Double)

private val asWorker = Executors.newSingleThreadExecutor()

// MARK: - Model

private class SeatModel : ArcadeModel(GameID.torches.rawValue) {
    var p by mutableStateOf<ASPuzzle?>(null)
    var vals by mutableStateOf(listOf<Int>())
    var shown by mutableStateOf(setOf<Int>())
    var selected by mutableStateOf<Int?>(null)
    var armed by mutableStateOf<Int?>(null)
    var wrongCell by mutableStateOf<Int?>(null)
    var wrongValue by mutableIntStateOf(0)
    /** Bumps on every wrong placement: the seat's shake runs 0 → 1 over 0.5 s. */
    var shakeSeq by mutableIntStateOf(0)
    var conflict by mutableStateOf<Int?>(null)
    var hint by mutableStateOf<ASHint?>(null)
    var text by mutableStateOf("")
    var tone by mutableStateOf(ASTone.plain)
    var cheerStart by mutableStateOf<Double?>(null)
    var newRule by mutableStateOf(false)
    var faces by mutableStateOf(listOf<Int>())
    var puzzleID by mutableIntStateOf(0)
    /** Each seat's hop count (a right fan sits down with a bounce). */
    var seatHops by mutableStateOf(mapOf<Int, Int>())
    /** A row / column that just filled: a little wave runs along it. */
    var lineWave by mutableStateOf<ASWave?>(null)
    /** The board's frame in the shell's space (the view reports it), for the burst point. */
    var boardFrame: Rect = Rect.Zero

    /** Its own confetti is only for a full house: each right seat gets the shell's burst, from the seat. */
    override val shellBurst: Boolean get() = true

    var sayLine = ""
        private set
    private val seenKinds = HashSet<ASKind>()
    private var busy = true
    private var gen = 0
    private var hintGen = 0
    private var fetchGen = 0
    private var ready: ASPuzzle? = null
    private var waiting = false
    private var resuming = false

    init {
        // Hundreds of proved puzzles: off the main thread, so the splash isn't held.
        if (LudusDebug.has("LUDUS_SELFCHECK")) Thread { LudusDice.quietly { asSelfCheck() } }.start()
    }

    /** One right seat = one answer: 6 seats at I, one more a level, 10 from V on. */
    override fun perLevel(level: Int): Int = min(10, 5 + level)

    override fun resume() {
        resuming = true
        super.resume()
        resuming = false
    }

    override fun onBegin() {
        gen += 1
        // Back from the pause card mid-puzzle: keep the part-filled board (a 6 × 6 is a lot to lose).
        val cur = p
        if (resuming && cur != null && vals.size == cur.n * cur.n && cheerStart == null && !waiting) {
            wrongCell?.let { i ->                      // paused mid-miss: finish showing the answer
                vals = vals.toMutableList().also { it[i] = cur.sol[i] }; shown = shown + i; wrongCell = null
            }
            conflict = null; hint = null
            if (vals.contains(-1)) {
                busy = false
                armIdle()
                return
            }
        }
        if (score == 0) seenKinds.clear()
        p = null; vals = emptyList(); hint = null; cheerStart = null; text = ""; busy = true
        ready = null
        fetch()
        waiting = true
    }

    /** A puzzle that arrived while play was frozen is dealt the moment play resumes. */
    fun phaseChanged(ph: Phase) {
        if (ph == Phase.playing && waiting && ready != null) show()
    }

    private fun later(s: Double, f: () -> Unit) {
        val g = gen
        Main.after(s) { if (gen == g && phase == Phase.playing) f() }
    }

    // MARK: Recipe

    private fun recipe(): ASRecipe {
        var kind = ASKind.entries.getOrElse(tier(listOf(1.0, 4.5, 6.2, 7.2, 8.6))) { ASKind.latin }
        // LUDUS_AS_KIND=n: always that kind (0 latin, 1 box4, 2 box6, 3 sight, 4 killer), for captures.
        com.timpsonlyceum.ludus.core.LudusDebug.int("LUDUS_AS_KIND")?.let { k -> ASKind.entries.getOrNull(k)?.let { kind = it } }
        return when (kind) {
            ASKind.latin -> {
                if (d < 1.5 || (d < 2.3 && LudusDice.unit() < 0.3)) {
                    return ASRecipe(ASKind.latin, 2, empties = if (d < 2) 1 else 2, tech = ASTech.fullHouse)
                }
                val tech = if (d < 2.3) ASTech.fullHouse else (if (d < 3.3) ASTech.fullHouse or ASTech.naked else ASTech.singles)
                ASRecipe(ASKind.latin, 3, empties = rampInt(1, 6, from = 2.0, to = 4.5), tech = tech)
            }
            ASKind.box4 -> ASRecipe(ASKind.box4, 4, 2, 2, empties = rampInt(6, 11, from = 4.5, to = 6.5), tech = ASTech.singles)
            ASKind.box6 -> ASRecipe(ASKind.box6, 6, 3, 2, empties = rampInt(14, 26, from = 6.2, to = 9.5),
                tech = if (d > 8) ASTech.singles or ASTech.pairs else ASTech.singles)
            ASKind.sight -> {
                val n = if (d < 8 || LudusDice.unit() < 0.25) 4 else 5
                ASRecipe(ASKind.sight, n, empties = n * n,
                    tech = ASTech.singles or (if (d > 8.8) ASTech.sight or ASTech.pairs else ASTech.sight),
                    clueDrop = ramp(0.0, 0.55, from = 7.2, to = 10.0))
            }
            ASKind.killer -> {
                val tech = ASTech.singles or ASTech.cage or ASTech.pairs
                if (d < 9.6 || LudusDice.unit() < 0.3) {
                    return ASRecipe(ASKind.killer, 4, 2, 2, empties = 16, tech = tech, cageMax = if (d < 9.2) 2 else 3)
                }
                if (LudusDice.coin()) return ASRecipe(ASKind.killer, 5, empties = 25, tech = tech, cageMax = 3)
                ASRecipe(ASKind.killer, 6, 3, 2, empties = 36, tech = tech, cageMax = 4)
            }
        }
    }

    /** Makes the next puzzle off the main thread; a watchdog re-asks if it doesn't come back. */
    private fun fetch(attempt: Int = 0) {
        fetchGen += 1
        val f = fetchGen
        val r = if (attempt >= 2) ASRecipe(ASKind.latin, 3, empties = rampInt(1, 6, from = 2.0, to = 4.5), tech = ASTech.singles) else recipe()
        asWorker.execute {
            val made = asMake(r)
            Main.async {
                if (fetchGen != f) return@async
                ready = made
                if (waiting) show()
            }
        }
        watch(f, attempt, r, 5.0)
    }

    private fun watch(f: Int, attempt: Int, r: ASRecipe, after: Double) {
        Main.after(after) {
            if (fetchGen != f || ready != null) return@after
            if (!waiting) { watch(f, attempt, r, 2.0); return@after }
            LudusDebug.log("[Arena] puzzle draw slow (attempt ${attempt + 1}, ${r.kind} ${r.n}×${r.n}) — trying again")
            fetch(attempt + 1)
        }
    }

    private fun newPuzzle() {
        waiting = true
        if (ready != null) show()
    }

    private fun show() {
        val next = ready ?: return
        if (phase != Phase.playing && phase != Phase.paused) return
        waiting = false
        ready = null
        gen += 1
        val fresh = !seenKinds.contains(next.kind)
        seenKinds.add(next.kind)
        faces = asFans.indices.diceShuffled().take(next.n)
        p = next
        vals = next.sol.indices.map { if (next.given[it]) next.sol[it] else -1 }
        shown = emptySet(); armed = null; wrongCell = null; conflict = null; hint = null; cheerStart = null
        selected = if (next.empties == 1) vals.indexOf(-1) else null
        puzzleID += 1
        newRule = fresh && !(next.kind == ASKind.latin && seenKinds.size == 1 && score > 0)
        busy = false
        val (t, s) = prompt(next, fresh)
        setLine(t, if (fresh) ASTone.rule else ASTone.plain)
        sayLine = s
        if ((fresh || d < 3) && phase == Phase.playing) LibraryVoice.say(s)
        if (fresh) later(4.5) { newRule = false }
        armIdle()
    }

    private fun prompt(p: ASPuzzle, fresh: Boolean): Pair<String, String> {
        val noun = if (p.numbers) "number" else "fan"
        return when (p.kind) {
            ASKind.latin -> {
                if (p.empties == 1) {
                    "Which fan is missing? Each row and column has one of every fan." to "Which fan is missing? Each row and column has one of every fan."
                } else "Seat the fans! No fan twice in a row or a column." to "Seat the fans! No fan twice in a row or a column."
            }
            ASKind.box4, ASKind.box6 -> {
                val t = if (fresh) "New: boxes! Each thick box needs one of every fan too." else "No repeats in a row, a column or a box."
                t to t
            }
            ASKind.sight -> {
                val t = if (fresh) "New: sightlines! Fans are numbered by height. A number outside says how many fans you can see from there — tall fans hide short ones."
                else "Each clue counts the fans you can see. Tall fans hide short ones."
                t to t.replace("—", ",")
            }
            ASKind.killer -> {
                val t = if (fresh) "New: cages! The ${noun}s in a dashed cage add up to its number, with no repeats inside."
                else "Cages add up to their number. No repeats in a row, column${if (p.boxed) ", box" else ""} or cage."
                t to t
            }
        }
    }

    private fun setLine(t: String, tone: ASTone) { text = t; this.tone = tone }

    fun repeatLine() {
        if (phase != Phase.playing) return
        LibraryVoice.say(hint?.say ?: sayLine)
    }

    // MARK: Looks

    fun look(v: Int): ASLook {
        val p = p ?: return ASLook(hex = 0x888888)
        if (p.numbers) {
            return ASLook(number = v + 1, hex = asNumberHex[v % asNumberHex.size],
                tall = if (p.kind == ASKind.sight) v.toFloat() / max(1, p.n - 1) else null)
        }
        val f = asFans[if (v in faces.indices) faces[v] else v % asFans.size]
        return ASLook(emoji = f.emoji, hex = f.hex)
    }

    private fun label(v: Int): String { val p = p ?: return ""; return if (p.numbers) "${v + 1}" else asFans[faces[v]].emoji }
    private fun name(v: Int): String { val p = p ?: return ""; return if (p.numbers) "${v + 1}" else asFans[faces[v]].name }

    fun left(v: Int): Int { val p = p ?: return 0; return p.n - vals.count { it == v } }

    // MARK: Play

    fun tapSeat(i: Int) {
        if (phase != Phase.playing || busy || p == null || i !in vals.indices) return
        if (vals[i] >= 0) {
            Sfx.play(SfxKind.tick, 0.4f)
            selected = null
            return
        }
        armed?.let { place(i, it); return }
        Sfx.play(SfxKind.tick, 0.6f)
        Haptics.tap(0.3)
        selected = if (selected == i) null else i
    }

    fun tapToken(v: Int) {
        if (phase != Phase.playing || busy || p == null || left(v) <= 0) return
        selected?.let { place(it, v); return }
        Sfx.play(SfxKind.pop, 0.5f)
        Haptics.tap(0.3)
        armed = if (armed == v) null else v
    }

    fun drop(v: Int, i: Int) {
        if (phase != Phase.playing || busy || p == null || i !in vals.indices || vals[i] >= 0 || left(v) <= 0) return
        place(i, v)
    }

    private fun place(i: Int, v: Int) {
        val p = p ?: return
        if (vals[i] >= 0) return
        hintGen += 1
        hint = null
        if (v == p.sol[i]) {
            vals = vals.toMutableList().also { it[i] = v }
            selected = null
            if (left(v) == 0) armed = null
            Haptics.tap(0.5)
            seatHops = seatHops + (i to (seatHops[i] ?: 0) + 1)
            if (boardFrame.width > 0) {
                val r = ASGeom(p.n, p.kind == ASKind.sight, boardFrame.size).rect(i)
                burst(Offset(boardFrame.left + r.center.x, boardFrame.top + r.center.y))
            }
            hit()
            // The fan pops into the seat; the crowd's "oooh" swells as the stands fill.
            Sfx.play(SfxKind.pop, 0.7f)
            val filled = vals.count { it >= 0 }.toDouble() / max(1, vals.size)
            if (vals.contains(-1)) Sfx.play(SfxKind.ooh, (0.12 + 0.7 * filled * filled).toFloat())
            if (!vals.contains(-1)) solved() else { cheerLine(i); armIdle() }
            return
        }
        // A wrong fan: flag it with the reason, then seat the right one.
        busy = true
        val (why, whySay, clash) = reason(i, v)
        val rightT = "The ${label(p.sol[i])} sits here."
        val rightS = "The ${name(p.sol[i])} sits here."
        wrongCell = i; wrongValue = v
        conflict = clash
        shakeSeq += 1
        setLine("$why $rightT", ASTone.bad)
        if (d < 3.5) LibraryVoice.say("$whySay $rightS")
        val dyingNow = miss(reason = "Out of hearts!", delay = 1.8)
        later(0.85) {
            vals = vals.toMutableList().also { it[i] = p.sol[i] }
            shown = shown + i
            wrongCell = null
            selected = null
            if (left(p.sol[i]) == 0 && armed == p.sol[i]) armed = null
            later(0.6) { conflict = null }
            if (dyingNow) return@later
            busy = false
            if (!vals.contains(-1)) solved() else armIdle()
        }
    }

    /** Why `v` can't sit in seat `i`: (text, spoken, the clashing seat). */
    private fun reason(i: Int, v: Int): Triple<String, String, Int?> {
        val p = p ?: return Triple("", "", null)
        p.units.forEachIndexed { ui, u ->
            if (!u.contains(i)) return@forEachIndexed
            val q = u.firstOrNull { it != i && vals[it] == v }
            if (q != null) {
                val un = p.unitName(ui)
                return Triple("There's already a ${label(v)} in this $un!", "There's already a ${name(v)} in this $un!", q)
            }
        }
        val ci = p.cageOf[i]
        if (ci >= 0) {
            val cg = p.cages[ci]
            val q = cg.cells.firstOrNull { it != i && vals[it] == v }
            if (q != null) return Triple("There's already a ${v + 1} in this cage!", "There's already a ${v + 1} in this cage!", q)
            if (!cageCanMake(cg, v, i)) {
                return Triple("No way to make the cage's ${cg.sum} with a ${v + 1} here.", "No way to make the cage's ${cg.sum} with a ${v + 1} here.", null)
            }
        }
        brokenClue(v, i)?.let { k ->
            return Triple("With the ${k.count} clue, a ${v + 1} can't sit here.", "With the ${k.count} clue, a ${v + 1} can't sit here.", null)
        }
        return Triple("Not here — that ${if (p.numbers) "number" else "fan"} belongs elsewhere.", "Not here.", null)
    }

    private fun cageCanMake(cg: ASCage, v: Int, i: Int): Boolean {
        val p = p ?: return true
        val trial = vals.toIntArray()
        trial[i] = v
        val open = cg.cells.filter { trial[it] < 0 }
        fun fits(c: Int, w: Int) = p.peers[c].none { trial[it] == w }
        fun go(k: Int): Boolean {
            if (k == open.size) return cg.cells.sumOf { trial[it] + 1 } == cg.sum
            for (w in 0 until p.n) {
                if (!fits(open[k], w)) continue
                trial[open[k]] = w
                if (go(k + 1)) return true
                trial[open[k]] = -1
            }
            return false
        }
        return go(0)
    }

    private fun brokenClue(v: Int, i: Int): ASClue? {
        val p = p ?: return null
        if (p.kind != ASKind.sight) return null
        for (k in p.clues) {
            val line = p.line(k)
            if (!line.contains(i)) continue
            val trial = vals.toIntArray()
            trial[i] = v
            val both = p.clues.filter { p.line(it).sorted() == line.sorted() }
            fun ok() = both.all { b -> asVisible(p.line(b).map { trial[it] }) == b.count }
            fun go(j: Int): Boolean {
                if (j == line.size) return ok()
                val c = line[j]
                if (trial[c] >= 0) return go(j + 1)
                for (w in 0 until p.n) {
                    if (p.peers[c].any { trial[it] == w }) continue
                    trial[c] = w
                    if (go(j + 1)) return true
                    trial[c] = -1
                }
                return false
            }
            if (!go(0)) return k
        }
        return null
    }

    /** A little cheer when a row or column fills. */
    private fun cheerLine(i: Int) {
        val p = p ?: return
        val r = i / p.n
        val c = i % p.n
        val rowDone = (0 until p.n).all { vals[r * p.n + it] >= 0 }
        val colDone = (0 until p.n).all { vals[it * p.n + c] >= 0 }
        if (rowDone || colDone) {
            val cells = ArrayList<Int>()
            if (rowDone) cells.addAll((0 until p.n).map { r * p.n + it })
            if (colDone) cells.addAll((0 until p.n).map { it * p.n + c }.filter { !cells.contains(it) })
            // Ripple out from the seat just filled.
            cells.sortBy { abs(it / p.n - r) + abs(it % p.n - c) }
            val start = Main.now()
            lineWave = ASWave(cells, start)
            later(1.2) { if (lineWave?.start == start) lineWave = null }
            setLine(if (rowDone && colDone) "Row and column full! 👏" else (if (rowDone) "Row full! 👏" else "Column full! 👏"), ASTone.good)
        } else if (tone != ASTone.rule) {
            setLine(if (p.numbers) "Keep going — use the clues!" else "Keep going — no repeats!", ASTone.plain)
        }
    }

    private fun solved() {
        busy = true
        hintGen += 1
        selected = null; armed = null
        p?.let { score += 4 * it.n }                          // the crowd's bonus for a full house
        cheerStart = Main.now()
        setLine("FULL HOUSE! The crowd roars!", ASTone.good)
        Sfx.play(SfxKind.sparkle)
        Sfx.play(SfxKind.cheer)
        Haptics.success()
        fetch()
        later(2.9) {
            cheerStart = null
            newPuzzle()
        }
    }

    // MARK: Hints

    private fun armIdle() {
        hintGen += 1
        val h = hintGen
        later(ramp(7.0, 26.0, to = 8.0)) {
            if (h != hintGen || busy || hint != null) return@later
            showHint(false, d < 4)
        }
    }

    /** The 💡 button: first press shows where to look and why, a second press gives the answer. */
    fun hintButton() {
        if (phase != Phase.playing || busy || p == null) return
        showHint(hint != null, true)
    }

    private fun showHint(strong: Boolean, spoken: Boolean) {
        val h = makeHint(strong) ?: return
        hintGen += 1
        hint = h
        if (h.point) { selected = h.cell; armed = null }
        setLine(h.text, ASTone.hint)
        Sfx.play(SfxKind.sparkle, 0.5f)
        if (spoken) LibraryVoice.say(h.say)
    }

    private fun makeHint(strong: Boolean): ASHint? {
        val p = p ?: return null
        val s = ASSolver(p, p.tech or ASTech.singles, vals)
        val st = s.next()
        if (st == null) {
            val i = vals.indexOf(-1)
            if (i < 0) return null
            return ASHint(i, p.sol[i], listOf(i), strong = true, point = true,
                text = "The ${label(p.sol[i])} sits here.", say = "The ${name(p.sol[i])} sits here.")
        }
        val n = p.n
        val i = st.cell
        val v = st.value
        val noun = if (p.numbers) "number" else "fan"
        val pl = if (p.numbers) "numbers" else "fans"
        fun both(f: (String) -> String) = f(label(v)) to f(name(v))
        var area: List<Int> = emptyList()
        val t: Pair<String, String>
        var clue: Int? = null
        var cage: Int? = null
        var point = true
        val u = st.via
        if (u != null) {
            // A hidden single unlocked by a clue, a cage, a pair or a pointing fan.
            val un = p.unitName(u)
            var extra: List<Int> = emptyList()
            val tool = when (val w = st.why) {
                is ASWhy.sight -> { clue = w.clue; extra = p.line(p.clues[w.clue]); "the ${p.clues[w.clue].count} clue" }
                is ASWhy.cage -> { cage = w.cage; extra = p.cages[w.cage].cells; "the ${p.cages[w.cage].sum} cage" }
                is ASWhy.pair -> { extra = p.units[w.unit]; "a pair in this ${p.unitName(w.unit)}" }
                is ASWhy.pointing -> { extra = p.units[w.from] + p.units[w.to]; "the ${p.unitName(w.from)} where it's stuck in one ${p.unitName(w.to)}" }
                else -> "the other clues"
            }
            val areaAll = (p.units[u].toSet() + extra).toList()
            val tt = if (strong) both { "${tool.take(1).uppercase() + tool.drop(1)} rules the $it out of the other seats in this $un, so it can only sit here." }
            else both { "Where can the $it go in this $un? Use $tool to rule seats out." }
            return ASHint(i, v, areaAll, clue, cage, strong, strong, tt.first, tt.second)
        }
        when (val w = st.why) {
            is ASWhy.fullHouse -> {
                val un = p.unitName(w.unit)
                area = p.units[w.unit]
                t = if (strong) both { "This $un is missing only the $it!" }
                else ("This $un has just one empty seat. Which $noun is missing?" to "This $un has just one empty seat. Which $noun is missing?")
            }
            ASWhy.naked -> {
                val a = ArrayList<Int>()
                for (uu in p.units) if (uu.contains(i)) a.addAll(uu)
                if (p.cageOf[i] >= 0) a.addAll(p.cages[p.cageOf[i]].cells)
                area = a
                val parts = listOf("row", "column") + (if (p.boxed) listOf("box") else emptyList()) + (if (p.cageOf[i] >= 0) listOf("cage") else emptyList())
                val look = parts.dropLast(1).joinToString(", ") + " and " + parts.last()
                t = if (strong) both { "Only the $it fits here — every other $noun is already in its $look." }
                else ("Check this seat's $look: only one $noun is left for it." to "Check this seat's $look. Only one $noun is left for it.")
            }
            is ASWhy.hidden -> {
                val un = p.unitName(w.unit)
                area = p.units[w.unit]
                point = strong
                t = if (strong) both { "The $it can only sit here in this $un." }
                else both { "Where can the $it sit in this $un? Only one seat works." }
            }
            is ASWhy.pair -> {
                val un = p.unitName(w.unit)
                area = p.units[w.unit]
                t = if (strong) both { "Two seats in this $un share the same two $pl, so the others can't have them. That leaves the $it here." }
                else ("Look for two seats in this $un that can only hold the same two $pl — no other seat can have those." to
                    "Look for two seats in this $un that can only hold the same two $pl. No other seat can have those.")
            }
            is ASWhy.pointing -> {
                val a = p.unitName(w.from)
                val b = p.unitName(w.to)
                area = (p.units[w.from].toSet() + p.units[w.to]).toList()
                point = strong
                val lw = label(w.value)
                val sw = name(w.value)
                t = if (strong) {
                    "In this $a, the $lw can only go in seats of one $b, so the rest of that $b can't have it. That leaves the ${label(v)} here." to
                        "In this $a, the $sw can only go in seats of one $b, so the rest of that $b can't have it. That leaves the ${name(v)} here."
                } else {
                    "Where can the $lw go in this $a? Only in one $b — so the rest of that $b can't have it." to
                        "Where can the $sw go in this $a? Only in one $b. So the rest of that $b can't have it."
                }
            }
            is ASWhy.sight -> {
                val k = p.clues[w.clue]
                val line = p.line(k)
                area = line
                clue = w.clue
                val pos = line.indexOf(i).let { if (it < 0) 0 else it }
                t = if (k.count == 1 && pos == 0 && v == n - 1) {
                    "A 1 means you see just one fan, so the tallest, $n, sits right by the clue." to
                        "A 1 means you see just one fan, so the tallest, $n, sits right by the clue."
                } else if (k.count == n) {
                    "A $n means you see every fan, so they go 1, 2, 3… from the clue." to "A $n means you see every fan, so they go 1, 2, 3, from the clue."
                } else if (v == n - 1 && k.count > 1) {
                    if (strong) both { "The $it is the tallest: it hides everyone behind it. With the ${k.count} clue it can only sit here." }
                    else ("Where can the tallest fan, $n, sit? It hides everyone behind it — count with the ${k.count} clue." to
                        "Where can the tallest fan, $n, sit? It hides everyone behind it. Count with the ${k.count} clue.")
                } else {
                    if (strong) both { "Only the $it fits here with the ${k.count} clue." }
                    else ("Look along from the ${k.count} clue: tall fans hide short ones. Which number fits here?" to
                        "Look along from the ${k.count} clue. Tall fans hide short ones. Which number fits here?")
                }
            }
            is ASWhy.cage -> {
                val cg = p.cages[w.cage]
                area = cg.cells
                cage = w.cage
                val others = cg.cells.filter { it != i }
                t = if (others.all { vals[it] >= 0 }) {
                    val have = others.sumOf { vals[it] + 1 }
                    if (strong) both { "${cg.sum} − $have = $it." }
                    else ("This cage adds up to ${cg.sum}. The others make $have — what's left?" to "This cage adds up to ${cg.sum}. The others make $have. What's left?")
                } else {
                    if (strong) both { "Only the $it fits here to make ${cg.sum} with no repeats." }
                    else ("This cage adds up to ${cg.sum} with no repeats. Which numbers can make ${cg.sum}?" to
                        "This cage adds up to ${cg.sum} with no repeats. Which numbers can make ${cg.sum}?")
                }
            }
        }
        return ASHint(i, v, area, clue, cage, strong, point, t.first, t.second)
    }

    // MARK: Autoplayer

    override fun botAct(correct: Boolean) {
        val p = p ?: return
        if (busy || !vals.contains(-1)) return
        armed = null; selected = null
        if (correct) {
            val st = ASSolver(p, p.tech or ASTech.singles, vals).next()
            val i = st?.cell ?: vals.indexOf(-1)
            tapSeat(i)
            tapToken(st?.value ?: p.sol[i])
        } else {
            val i = vals.indices.filter { vals[it] < 0 }.botPick()!!
            val wrong = (0 until p.n).filter { it != p.sol[i] && left(it) > 0 }.botPick() ?: ((p.sol[i] + 1) % p.n)
            tapSeat(i)
            place(i, wrong)
        }
    }
}

/** LUDUS_SELFCHECK=1: for every puzzle kind, make puzzles and prove each is logic-solvable, unique,
 *  with clues / cage sums matching the solution; and time the generator. */
private fun asSelfCheck() {
    val S = ASTech.singles
    val recipes = listOf(
        "latin 2x2 I" to ASRecipe(ASKind.latin, 2, empties = 1, tech = ASTech.fullHouse),
        "latin 3x3 fullhouse" to ASRecipe(ASKind.latin, 3, empties = 3, tech = ASTech.fullHouse),
        "latin 3x3 naked" to ASRecipe(ASKind.latin, 3, empties = 5, tech = ASTech.fullHouse or ASTech.naked),
        "latin 3x3 singles" to ASRecipe(ASKind.latin, 3, empties = 6, tech = S),
        "box 4x4" to ASRecipe(ASKind.box4, 4, 2, 2, empties = 11, tech = S),
        "box 6x6" to ASRecipe(ASKind.box6, 6, 3, 2, empties = 20, tech = S),
        "box 6x6 pairs" to ASRecipe(ASKind.box6, 6, 3, 2, empties = 26, tech = S or ASTech.pairs),
        "sight 4x4" to ASRecipe(ASKind.sight, 4, empties = 16, tech = S or ASTech.sight),
        "sight 5x5 drop" to ASRecipe(ASKind.sight, 5, empties = 25, tech = S or ASTech.sight or ASTech.pairs, clueDrop = 0.55),
        "killer 4x4" to ASRecipe(ASKind.killer, 4, 2, 2, empties = 16, tech = S or ASTech.cage or ASTech.pairs, cageMax = 2),
        "killer 5x5" to ASRecipe(ASKind.killer, 5, empties = 25, tech = S or ASTech.cage or ASTech.pairs, cageMax = 3),
        "killer 6x6" to ASRecipe(ASKind.killer, 6, 3, 2, empties = 36, tech = S or ASTech.cage or ASTech.pairs, cageMax = 4),
    )
    val lines = ArrayList<String>()
    var allOK = true
    for ((name, r) in recipes) {
        val count = if (r.n >= 6 && r.kind == ASKind.killer) 6 else 25
        var bad = 0
        val emp = ArrayList<Int>()
        var worst = 0.0
        repeat(count) {
            val t0 = Main.now()
            val p = asMake(r)
            worst = max(worst, Main.now() - t0)
            emp.add(p.empties)
            var ok = asSolves(p) && asCountSolutions(p) == 1
            for (k in p.clues) if (asVisible(p.line(k).map { p.sol[it] }) != k.count) ok = false
            for (cg in p.cages) {
                if (cg.cells.sumOf { p.sol[it] + 1 } != cg.sum) ok = false
                if (cg.cells.map { p.sol[it] }.toSet().size != cg.cells.size) ok = false
            }
            for (u in p.units) if (u.map { p.sol[it] }.toSet().size != p.n) ok = false
            if (!ok) bad += 1
        }
        if (bad > 0) allOK = false
        lines.add("$name: $count made, bad=$bad, empties ${emp.min()}…${emp.max()}, slowest ${(worst * 1000).toInt()} ms")
    }
    LudusDebug.log("ARENA SEATING SELFCHECK ${if (allOK) "PASS" else "FAIL"}")
    for (l in lines) LudusDebug.log(l)
}

// MARK: - Pictures

private fun asTogaPath(x: Float, y: Float, w: Float, h: Float): Path = Path().apply {
    val k = w * 0.34f
    moveTo(x, y + h); lineTo(x, y + k)
    quadraticTo(x, y, x + k, y)
    lineTo(x + w - k, y)
    quadraticTo(x + w, y, x + w, y + k)
    lineTo(x + w, y + h); close()
}

/** A toga `w × h` whose top-left is (x, y). */
private fun DrawScope.drawASToga(look: ASLook, x: Float, y: Float, w: Float, h: Float) {
    val p = asTogaPath(x, y, w, h)
    drawPath(p, Brush.verticalGradient(listOf(luShade(look.hex, 25), colorHex(look.hex)), y, y + h))
    val drape = Path().apply { moveTo(x + w * 0.18f, y); quadraticTo(x + w * 0.3f, y + h * 0.7f, x + w * 0.92f, y + h * 0.85f) }
    drawPath(drape, Color.White.opacity(0.35f), style = Stroke(max(1.5f, w * 0.06f)))
    drawPath(p, luShade(look.hex, -60), style = Stroke(1.2f))
}

/** A fan in a `size` box (top-left at the origin): a picture head on a toga, or a person as tall as their number. */
private fun DrawScope.drawASFan(look: ASLook, size: Float, measurer: androidx.compose.ui.text.TextMeasurer) {
    if (look.emoji != null) {
        val tw = size * 0.72f
        val th = size * 0.32f
        drawASToga(look, size / 2 - tw / 2, size - th, tw, th)
        // The emoji's text box sits on the frame's bottom, raised 0.2·size.
        val st = sysFont(size * 0.56f).shadow(Color.Black.opacity(0.3f), 1.5f, 0f, 1f)
        val m = measureTextPt(measurer, look.emoji, st)
        drawTextPt(measurer, look.emoji, st, Offset(size / 2, size - m.height / 2 - size * 0.2f))
    } else {
        val h = size * (look.tall?.let { 0.6f + 0.38f * it } ?: 0.9f)
        val head = size * 0.27f
        val tw = size * 0.7f
        val th = h - head * 0.8f
        drawASToga(look, size / 2 - tw / 2, size - th, tw, th)
        val st = luFont(min(size * 0.36f, th * 0.72f)).shadow(Color.Black.opacity(0.55f), 1.5f, 0f, 1f).copy(color = Color.White)
        drawTextPt(measurer, "${look.number ?: 0}", st, Offset(size / 2, size - th / 2 + size * 0.02f))
        // Head: its frame's bottom on the frame's bottom, raised (th − head·0.25).
        val hc = Offset(size / 2, size - head / 2 - (th - head * 0.25f))
        drawCircle(colorHex(0xf0c596), head / 2, hc)
        val circle = Path().apply { addOval(Rect(hc.x - head / 2, hc.y - head / 2, hc.x + head / 2, hc.y + head / 2)) }
        clipPath(circle) {
            drawArc(colorHex(0x5a3a22), 180f, 180f, true, Offset(hc.x - head / 2, hc.y - head / 2 - head * 0.12f), Size(head, head))
        }
        val gap = head * 0.22f
        val e = head * 0.12f
        drawCircle(colorHex(0x2a1a10), e / 2, Offset(hc.x - gap / 2 - e / 2, hc.y + head * 0.08f))
        drawCircle(colorHex(0x2a1a10), e / 2, Offset(hc.x + gap / 2 + e / 2, hc.y + head * 0.08f))
    }
}

@Composable
private fun ASFan(look: ASLook, size: Float, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    PtCanvas(modifier.size(size.dp)) { drawASFan(look, size, measurer) }
}

/** Where the seats sit inside the board area. */
private class ASGeom(n0: Int, sight: Boolean, size: Size) {
    val n = max(1, n0)
    val s: Float
    val m: Float
    val origin: Offset

    init {
        val k = n.toFloat()
        if (sight) {
            s = max(10f, min(120f, min((size.width - 10) / (k + 1.3f), (size.height - 10) / (k + 1.3f))))
            m = s * 0.65f
        } else {
            s = max(10f, min(150f, min((size.width - 28) / k, (size.height - 28) / k)))
            m = 0f
        }
        origin = Offset((size.width - s * k) / 2, (size.height - s * k) / 2)
    }

    fun rect(i: Int) = Rect(origin.x + (i % n) * s, origin.y + (i / n) * s, origin.x + (i % n) * s + s, origin.y + (i / n) * s + s)

    fun cell(pt: Offset): Int? {
        val c = floor((pt.x - origin.x) / s).toInt()
        val r = floor((pt.y - origin.y) / s).toInt()
        if (r < 0 || r >= n || c < 0 || c >= n) return null
        return r * n + c
    }

    fun cluePoint(k: ASClue): Offset {
        val span = s * n
        val along = k.index * s + s / 2
        return when (k.side) {
            0 -> Offset(origin.x + along, origin.y - m / 2 - 4)
            2 -> Offset(origin.x + along, origin.y + span + m / 2 + 4)
            3 -> Offset(origin.x - m / 2 - 4, origin.y + along)
            else -> Offset(origin.x + span + m / 2 + 4, origin.y + along)
        }
    }
}

// MARK: - View

@Composable
fun ArenaSeatingView(onClose: () -> Unit) {
    val model = remember { SeatModel() }
    LaunchedEffect(Unit) { snapshotFlow { model.phase }.collect { model.phaseChanged(it) } }
    val fillShare = model.vals.size.let { n -> if (n == 0) 0.0 else model.vals.count { it >= 0 }.toDouble() / n }
    ArcadeShell(
        model,
        GameID.torches.spec ?: GameSpec("Arena Seating", "", "", GameID.torches),
        accent = Lu.grape,
        onClose = onClose,
        backdrop = {
            val fill by animateFloatAsState(fillShare.toFloat(), easeOut(0.5), label = "fill")
            ASBackdrop({ fill }, model.cheerStart)
        },
    ) {
        ASPlay(model)
    }
}

@Composable
private fun ASPlay(model: SeatModel) {
    val density = LocalDensity.current.density
    var dragValue by remember { mutableStateOf<Int?>(null) }
    var dragAt by remember { mutableStateOf(Offset.Zero) }
    var playOrigin by remember { mutableStateOf(Offset.Zero) }      // the play column in root px
    var boardFrame by remember { mutableStateOf(Rect.Zero) }        // the board in play-column points
    fun dropCell(): Int? {
        val p = model.p ?: return null
        if (dragValue == null) return null
        val g = ASGeom(p.n, p.kind == ASKind.sight, boardFrame.size)
        val i = g.cell(Offset(dragAt.x - boardFrame.left, dragAt.y - boardFrame.top - 30)) ?: return null
        return if (i in model.vals.indices && model.vals[i] < 0) i else null
    }
    Box(Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, bottom = 10.dp)
        .onGloballyPositioned { playOrigin = it.positionInRoot() }) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            HUDSpace(64f)
            ASRuleStrip(model)
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()
                .onGloballyPositioned { c ->
                    val o = (c.positionInRoot() - playOrigin) / density
                    boardFrame = Rect(o, Size(c.size.width / density, c.size.height / density))
                }
                .shellFrame { model.boardFrame = it }) {
                ASBoard(model, Size(maxWidth.value, maxHeight.value), if (dragValue != null) dropCell() else null)
            }
            ASMessage(model)
            ASTray(model, onDrag = { v, at -> dragValue = v; dragAt = (at - playOrigin) / density },
                onDrop = { v -> dropCell()?.let { model.drop(v, it) }; dragValue = null })
        }
        val dv = dragValue
        if (dv != null && model.p != null) {
            ASFan(model.look(dv), 64f, Modifier.position(dragAt.x, dragAt.y - 30)
                .graphicsLayer { scaleX = 1.15f; scaleY = 1.15f }
                .dropShadow(RoundedCornerShape(12.dp), Color.Black.opacity(0.4f), 6.dp, y = 4.dp))
        }
    }
}

// MARK: Rules + buttons

@Composable
private fun ASRuleStrip(model: SeatModel) {
    val glow by animateFloatAsState(if (model.newRule) 1f else 0f, easeInOut(0.35), label = "newRule")
    // iOS: HStack(spacing: 8) — the spacers count as children, so every gap is at least 8 pt.
    Row(Modifier.fillMaxWidth().height(44.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        ASRoundButton("speaker.wave.2.fill", Lu.ink, "Say it again", "as.say") { model.repeatLine() }
        Spacer(Modifier.weight(1f))
        Row(
            Modifier.drawWithContent {
                drawContent()
                if (glow > 0f) {
                    val k = density
                    val r = Rect(-4 * k, -4 * k, size.width + 4 * k, size.height + 4 * k)
                    val p = Path().apply { addRoundRect(RoundRect(r, CornerRadius(12 * k))) }
                    drawContext.canvas.saveLayer(Rect(r.left - 20 * k, r.top - 20 * k, r.right + 20 * k, r.bottom + 20 * k),
                        androidx.compose.ui.graphics.Paint().apply { alpha = glow })
                    colShadow(p, colorHex(Lu.gold), 6 * k, stroke = 3 * k)
                    drawPath(p, colorHex(Lu.gold), style = Stroke(3 * k))
                    drawContext.canvas.restore()
                }
            },
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            // Three rule chips at once are set a size down, so each stays on one line.
            val three = model.p?.boxed == true && (model.p?.kind == ASKind.sight || model.p?.kind == ASKind.killer)
            ASChip("↔︎↕︎", "no repeats", three)
            if (model.p?.boxed == true) ASChip("▦", "boxes", three)
            if (model.p?.kind == ASKind.sight) ASChip("👁", "sightlines", three)
            if (model.p?.kind == ASKind.killer) ASChip("∑", "cages", three)
        }
        Spacer(Modifier.weight(1f))
        ASRoundButton("lightbulb.fill", Lu.gold, "Hint", "as.hint") { model.hintButton() }
    }
}

@Composable
private fun ASChip(icon: String, text: String, small: Boolean = false) {
    val isz = if (small) 12f else 14f
    Row(Modifier.luGlass(10.dp).padding(horizontal = if (small) 6.dp else 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(if (small) 3.dp else 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon.startsWith("↔")) ASNoRepeatsIcon(isz, colorHex(Lu.gold))
        else LuText(icon, if (icon == "👁") sysFont(isz, FontWeight.Bold) else colSymFont(isz, FontWeight.Bold), colorHex(Lu.gold), maxLines = 1)
        LuText(text, luFont(if (small) 12f else 13f, Heavy), colorHex(Lu.ink), maxLines = 1)
    }
}

/** "↔︎↕︎" drawn as iOS's bold system font shows it: Android's fallback font draws the arrows
 *  small and low. A wide ↔ (open heads), a gap, then a narrower ↕, at a [size]-pt font's scale. */
@Composable
private fun ASNoRepeatsIcon(size: Float, color: Color) {
    val k = size / 14f
    androidx.compose.foundation.Canvas(Modifier.size((20f * k).dp, (12f * k).dp)) {   // 1.4 pt of the glyph's side bearing after the ↕
        val u = this.size.height / 12f
        val cy = this.size.height / 2
        val st = Stroke(1.7f * u, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
        val h = Path().apply {
            moveTo(0.8f * u, cy); lineTo(10.4f * u, cy)
            moveTo(3.8f * u, cy - 3.1f * u); lineTo(0.8f * u, cy); lineTo(3.8f * u, cy + 3.1f * u)
            moveTo(7.4f * u, cy - 3.1f * u); lineTo(10.4f * u, cy); lineTo(7.4f * u, cy + 3.1f * u)
        }
        drawPath(h, color, style = st)
        val x = 15.9f * u
        val v = Path().apply {
            moveTo(x, cy - 4.4f * u); lineTo(x, cy + 4.4f * u)
            moveTo(x - 2.3f * u, cy - 2.0f * u); lineTo(x, cy - 4.4f * u); lineTo(x + 2.3f * u, cy - 2.0f * u)
            moveTo(x - 2.3f * u, cy + 2.0f * u); lineTo(x, cy + 4.4f * u); lineTo(x + 2.3f * u, cy + 2.0f * u)
        }
        drawPath(v, color, style = Stroke(1.5f * u, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    }
}

@Composable
private fun ASRoundButton(symbol: String, tint: Int, label: String, tag: String, action: () -> Unit) {
    Box(Modifier.size(44.dp).luGlass(22.dp).testTag(tag).tap(label, onClick = action), contentAlignment = Alignment.Center) {
        Symbol(symbol, 18f, colorHex(tint), weight = FontWeight.Bold)
    }
}

// MARK: Message

@Composable
private fun ASMessage(model: SeatModel) {
    val hex = when (model.tone) {
        ASTone.good -> Lu.mint
        ASTone.bad -> 0xff9a86
        ASTone.hint -> 0x8fd8ff
        ASTone.rule -> Lu.gold
        ASTone.plain -> Lu.ink
    }
    Box(Modifier.fillMaxWidth().height(60.dp)) {
        Box(Modifier.fillMaxSize()
            .drawBehind {
                val k = density
                drawRoundRect(colorHex(0x2a1a10).opacity(0.8f), cornerRadius = CornerRadius(16 * k))
                drawRoundRect(Color.White.opacity(0.2f), Offset(0.5f * k, 0.5f * k), Size(size.width - k, size.height - k), CornerRadius(15.5f * k), style = Stroke(k))
            }
            .padding(horizontal = 14.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
            // Nunito's line height is taller than SF Rounded's: three lines of 14 pt overflow the 48 pt
            // inside by a hair and would shrink to 70 %. iOS keeps them full size (as here, unbounded).
            LuText(model.text, luFont(if (model.text.length > 70) 14f else 16f, Heavy), colorHex(hex),
                Modifier.wrapContentHeight(unbounded = true), maxLines = 3,
                minimumScaleFactor = 0.7f, align = TextAlign.Center)
        }
        val density = LocalDensity.current.density
        AnimatedVisibility(model.cheerStart != null, Modifier.align(Alignment.TopCenter).offset(y = (-54).dp).zIndex(2f),
            enter = scaleIn(swiftSpring(0.35, 0.55), 0.3f) + fadeIn(swiftSpring(0.35, 0.55)),
            exit = scaleOut(swiftSpring(0.35, 0.55), 0.3f) + fadeOut(swiftSpring(0.35, 0.55))) {
            LuText("🎉 FULL HOUSE! 🎉", luFont(30f).shadow(Color.Black.opacity(0.6f), 4f, density = density), colorHex(Lu.gold), maxLines = 1)
        }
    }
}

// MARK: Tray — the fans waiting at the gate

@Composable
private fun ASTray(model: SeatModel, onDrag: (Int, Offset) -> Unit, onDrop: (Int) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().height(92.dp), contentAlignment = Alignment.Center) {
        val n = model.p?.n ?: 0
        val size = if (n == 0) 0f else min(74f, (maxWidth.value - 6 * (n - 1) - 16) / n)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            for (v in 0 until n) ASToken(model, v, size, onDrag, onDrop)
        }
    }
}

@Composable
private fun ASToken(model: SeatModel, v: Int, size: Float, onDrag: (Int, Offset) -> Unit, onDrop: (Int) -> Unit) {
    val left = model.left(v)
    val armed = model.armed == v
    val lift by animateFloatAsState(if (armed) 1f else 0f, swiftSpring(0.25, 0.6), label = "armed")
    var origin by remember { mutableStateOf(Offset.Zero) }
    Box(
        Modifier
            .size(size.dp)
            .onGloballyPositioned { origin = it.positionInRoot() }
            .testTag("as.token.$v")
            .semantics { contentDescription = "Fan ${v + 1}, $left left" }
            .pointerInput(v) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var dragging = false
                    while (true) {
                        val e = awaitPointerEvent()
                        val c = e.changes.firstOrNull { it.id == down.id } ?: break
                        val moved = (c.position - down.position).getDistance() / density
                        if (!dragging && moved >= 8 && model.left(v) > 0 && model.phase == ArcadeModel.Phase.playing) {
                            dragging = true
                            Haptics.tap(0.3)
                        }
                        if (dragging) onDrag(v, origin + c.position)
                        if (!c.pressed) break
                    }
                    if (dragging) onDrop(v) else model.tapToken(v)
                }
            }
            .fadeLayer(12.dp) {
                alpha = if (left > 0) 1f else 0.35f
                val s = 1f + 0.1f * lift
                scaleX = s; scaleY = s
                translationY = -6f * lift * density
            }
            .dropShadow(RoundedCornerShape(14.dp), if (armed) colorHex(Lu.gold).opacity(0.7f) else Color.Black.opacity(0.3f), (if (armed) 8 else 3).dp, y = 2.dp)
            .drawBehind {
                val k = density
                drawRoundRect(Brush.verticalGradient(listOf(colorHex(if (armed) 0x8a6a2a else 0x5a3e2a), colorHex(if (armed) 0x5a4218 else 0x3a281c))),
                    cornerRadius = CornerRadius(14 * k))
                val lw = (if (armed) 3.5f else 1.5f) * k
                drawRoundRect(colorHex(if (armed) Lu.gold else 0xb89060), Offset(lw / 2, lw / 2), Size(size.toFloat() * k - lw, size.toFloat() * k - lw),
                    CornerRadius(14 * k - lw / 2), style = Stroke(lw))
            },
        contentAlignment = Alignment.Center,
    ) {
        ASFan(model.look(v), size * 0.92f)
        Box(Modifier.align(Alignment.TopEnd).offset(6.dp, (-6).dp).sizeIn(minWidth = 22.dp, minHeight = 22.dp)
            .drawBehind { drawCircle(colorHex(if (left > 0) Lu.gold else 0x8a8070)) },
            contentAlignment = Alignment.Center) {
            LuText("$left", luFont(13f, Heavy), colorHex(Lu.inkDark), maxLines = 1)
        }
    }
}

// MARK: The board

@Composable
private fun ASBoard(model: SeatModel, size: Size, dropTarget: Int?) {
    val p = model.p
    if (p != null && model.vals.size == p.n * p.n) {
        val g = ASGeom(p.n, p.kind == ASKind.sight, size)
        key(model.puzzleID) {
            val appear = remember { Animatable(0f) }
            LaunchedEffect(Unit) { appear.animateTo(1f, swiftSpring(0.45, 0.8)) }
            val active = model.cheerStart != null || model.lineWave != null
            val clock = rememberGameTime(paused = !active)
            Box(Modifier.size(size.width.dp, size.height.dp)
                .graphicsLayer { val s = 0.9f + 0.1f * appear.value; scaleX = s; scaleY = s; alpha = appear.value.coerceIn(0f, 1f) }) {
                ASBoardBody(model, p, g, dropTarget) { clock.value }
            }
        }
    } else {
        Column(Modifier.size(size.width.dp, size.height.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)) {
            ASSpinner()
            LuText("The fans are coming…", luSerif(17f), colorHex(0xf6ecd4), maxLines = 1)
        }
    }
}

/** A small spinner (`ProgressView`), tinted. */
@Composable
private fun ASSpinner() {
    val t = rememberGameTime(paused = false)
    PtCanvas(Modifier.size(22.dp)) {
        val tick = floor(t.value * 12).toInt()
        for (i in 0 until 8) {
            val a = (i * 45f)
            val alpha = 0.25f + 0.75f * (((i - tick) % 8 + 8) % 8) / 7f
            rotate(a, Offset(11f, 11f)) { drawLine(colorHex(0xf6dc9c).opacity(alpha), Offset(11f, 2.5f), Offset(11f, 6.5f), 2.5f, StrokeCap.Round) }
        }
    }
}

@Composable
private fun ASBoardBody(model: SeatModel, p: ASPuzzle, g: ASGeom, dropTarget: Int?, now: () -> Double) {
    val span = g.s * p.n
    val lane: Set<Int> = run {
        val sel = model.selected
        if (sel == null || sel !in p.cageOf.indices) emptySet()
        else {
            val out = HashSet<Int>()
            for (u in p.units) if (u.contains(sel)) out.addAll(u)
            if (p.cageOf[sel] >= 0) out.addAll(p.cages[p.cageOf[sel]].cells)
            out.remove(sel)
            out
        }
    }
    val hint = model.hint
    val areaSet = hint?.area?.toSet() ?: emptySet()
    val measurer = rememberTextMeasurer()
    Box(Modifier.fillMaxSize()) {
        // The marble rim and the stone of the stands.
        Box(Modifier.position(g.origin.x + span / 2, g.origin.y + span / 2).size((span + 18).dp)
            .dropShadow(RoundedCornerShape(16.dp), Color.Black.opacity(0.45f), 10.dp, y = 6.dp)
            .drawBehind {
                val k = density
                drawRoundRect(Brush.verticalGradient(listOf(colorHex(0x6a4a30), colorHex(0x4a3222))), cornerRadius = CornerRadius(16 * k))
                // SwiftUI strokes straddle the shape's edge: the rim reaches 2 pt outside the stone (and
                // covers the clue tablets' chevrons, cream on cream, as on iOS).
                drawRoundRect(colorHex(0xf0e2c0), Offset.Zero, size, CornerRadius(16 * k), style = Stroke(4 * k))
                drawRoundRect(colorHex(0xb8862e), Offset(5f * k, 5f * k), Size(size.width - 10f * k, size.height - 10f * k), CornerRadius(12 * k), style = Stroke(1.5f * k))
            })
        for (i in 0 until p.n * p.n) {
            val r = g.rect(i)
            val live = model.vals.size == p.n * p.n
            val v = if (live && model.wrongCell == i) model.wrongValue else (if (live && i in model.vals.indices) model.vals[i] else -1)
            val hopAnim by animateFloatAsState((model.seatHops[i] ?: 0).toFloat(), easeOut(0.38), label = "hop$i")
            val shake = remember { Animatable(1f) }
            val wrongHere = model.wrongCell == i
            LaunchedEffect(model.shakeSeq) {
                if (model.wrongCell == i && model.shakeSeq > 0) { shake.snapTo(0f); shake.animateTo(1f, tween(500, easing = LinearEasing)) }
            }
            val label = "Seat row ${i / p.n + 1}, column ${i % p.n + 1}"
            val value = if (v >= 0) (model.look(v).emoji ?: model.look(v).number?.toString() ?: "a fan") + (if (wrongHere) ", wrong" else "") else "empty"
            Box(
                Modifier
                    .position(r.center.x, r.center.y)
                    .graphicsLayer {
                        val t = if (wrongHere) shake.value else 1f
                        if (!LudusMotion.reduced && t < 1f) translationX = sin(t * PI.toFloat() * 6) * 7 * (1 - t) * density
                    }
                    .feelBump(dy = -g.s * 0.12f, grow = 0.16f) { hopAnim }
                    .testTag("as.seat.$i")
                    .semantics { contentDescription = label; stateDescription = value }
                    .tap { model.tapSeat(i) },
            ) {
                ASSeat(
                    s = g.s - 3,
                    look = if (v >= 0) model.look(v) else null,
                    selected = model.selected == i || dropTarget == i,
                    lane = lane.contains(i), area = areaSet.contains(i),
                    point = hint?.point == true && hint.cell == i,
                    shown = model.shown.contains(i), wrong = wrongHere, clash = model.conflict == i,
                    hop = { asHop(i, p.n, g.s, model.cheerStart, now()) + asLineHop(model.lineWave, i, g.s, now()) },
                    cushion = p.cages.isEmpty(),
                )
            }
        }
        if (p.boxed) {
            PtCanvas(Modifier.fillMaxSize()) {
                val path = Path()
                var c = p.bw
                while (c < p.n) {
                    val x = g.origin.x + c * g.s
                    path.moveTo(x, g.origin.y - 2); path.lineTo(x, g.origin.y + span + 2)
                    c += p.bw
                }
                var r = p.bh
                while (r < p.n) {
                    val y = g.origin.y + r * g.s
                    path.moveTo(g.origin.x - 2, y); path.lineTo(g.origin.x + span + 2, y)
                    r += p.bh
                }
                drawPath(path, colorHex(0x2a1608), style = Stroke(5f, cap = StrokeCap.Round))
                drawPath(path, colorHex(0xd9a84a), style = Stroke(2f, cap = StrokeCap.Round))
            }
        }
        if (p.cages.isNotEmpty()) {
            val lit = hint?.cage
            PtCanvas(Modifier.fillMaxSize()) {
                val inset = max(3.5f, g.s * 0.07f)
                p.cages.forEachIndexed { ci, cg ->
                    val members = cg.cells.toSet()
                    val path = Path()
                    for (c in cg.cells) {
                        val rr = g.rect(c).deflate(1.5f)
                        val row = c / p.n
                        val col = c % p.n
                        val up = row > 0 && members.contains(c - p.n)
                        val down = row < p.n - 1 && members.contains(c + p.n)
                        val lf = col > 0 && members.contains(c - 1)
                        val rt = col < p.n - 1 && members.contains(c + 1)
                        val x0 = if (lf) rr.left - 1.5f else rr.left + inset
                        val x1 = if (rt) rr.right + 1.5f else rr.right - inset
                        val y0 = if (up) rr.top - 1.5f else rr.top + inset
                        val y1 = if (down) rr.bottom + 1.5f else rr.bottom - inset
                        if (!up) { path.moveTo(x0, y0); path.lineTo(x1, y0) }
                        if (!down) { path.moveTo(x0, y1); path.lineTo(x1, y1) }
                        if (!lf) { path.moveTo(x0, y0); path.lineTo(x0, y1) }
                        if (!rt) { path.moveTo(x1, y0); path.lineTo(x1, y1) }
                    }
                    val on = lit == ci
                    val ink = colorHex(if (on) 0x1a5a8a else 0x3a2210)
                    drawPath(path, ink, style = Stroke(if (on) 3f else 2f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f))))
                    // The sum, in the cage's top-left seat.
                    val first = g.rect(cg.cells[0])
                    val st = luFont(max(10f, g.s * 0.22f)).copy(color = colorHex(0xfff6e0))
                    val ts = measureTextPt(measurer, "${cg.sum}", st)
                    val box = Rect(first.left + inset - 1, first.top + inset - 1, first.left + inset - 1 + ts.width + 6, first.top + inset - 1 + ts.height + 1)
                    drawRoundRect(ink, box.topLeft, box.size, CornerRadius(4f))
                    drawTextPt(measurer, "${cg.sum}", st, box.center)
                }
            }
        }
        p.clues.forEachIndexed { ki, k ->
            ASClueTag(k.count, k.side, g.m, hint?.clue == ki, Modifier.position(g.cluePoint(k)))
        }
        // (Reduce Motion: no falling confetti — the cheering stands say it.)
        val cs = model.cheerStart
        if (cs != null && !LudusMotion.reduced) ASConfetti(cs, now)
    }
}

/** A filled row / column: each fan along it hops in turn, out from the seat just taken. */
private fun asLineHop(w: ASWave?, i: Int, s: Float, now: Double): Float {
    if (w == null) return 0f
    val k = w.cells.indexOf(i)
    if (k < 0) return 0f
    val phase = (now - w.start) * 11 - k * 1.1
    if (!(phase > 0 && phase < PI)) return 0f
    return sin(phase).toFloat() * s * 0.22f
}

/** The Mexican wave sweeping the block, column by column. */
private fun asHop(i: Int, n: Int, s: Float, cheer: Double?, now: Double): Float {
    if (cheer == null) return 0f
    val t = now - cheer
    val c = (i % n).toDouble()
    val r = (i / n).toDouble()
    val phase = t * 7 - c * 0.75 - r * 0.25
    if (!(phase > 0 && phase < PI * 3)) return 0f
    return (max(0.0, sin(phase)) * s * 0.2).toFloat()
}

/** One stone seat of the stands, with its fan (or a dashed cushion when empty). */
@Composable
private fun ASSeat(
    s: Float, look: ASLook?, selected: Boolean, lane: Boolean, area: Boolean, point: Boolean,
    shown: Boolean, wrong: Boolean, clash: Boolean, hop: () -> Float, cushion: Boolean,
) {
    val r = s * 0.13f
    val measurer = rememberTextMeasurer()
    Box(
        Modifier.size(s.dp)
            .then(if (selected) Modifier.dropShadow(RoundedCornerShape(r.dp), colorHex(Lu.gold).opacity(0.8f), 6.dp) else Modifier)
            .drawBehind {
                val k = density
                val cr = CornerRadius(r * k)
                val rr = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), cr)) }
                drawPath(rr, Brush.verticalGradient(listOf(colorHex(0xe9cf98), colorHex(0xc9a066))))
                clipPath(rr) { drawRect(colorHex(0x9a7044), Offset(0f, size.height - s * 0.13f * k), Size(size.width, s * 0.13f * k)) }
                if (lane) drawPath(rr, colorHex(Lu.gold).opacity(0.22f))
                if (area) drawPath(rr, colorHex(0x8fd8ff).opacity(0.38f))
                if (look == null && cushion) {
                    val pad = s * 0.17f * k
                    drawRoundRect(colorHex(0x7a5530).opacity(0.45f), Offset(pad, pad), Size(size.width - 2 * pad, size.height - 2 * pad),
                        CornerRadius(r * 0.8f * k), style = Stroke(1.5f * k, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4 * k, 3 * k))))
                }
                if (shown) drawRoundRect(colorHex(0xfff0b0), Offset(2 * k, 2 * k), Size(size.width - 4 * k, size.height - 4 * k), CornerRadius(r * k),
                    style = Stroke(2 * k, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3 * k, 3 * k))))
            }
            .drawWithContent {
                drawContent()
                val k = density
                if (wrong) {
                    drawRoundRect(colorHex(Lu.coral).opacity(0.45f), cornerRadius = CornerRadius(r * k))
                    val a = s * 0.13f * k
                    val c = center
                    for (sign in listOf(1f, -1f)) {
                        drawLine(Color.Black.opacity(0.25f), Offset(c.x - a, c.y - a * sign + k), Offset(c.x + a, c.y + a * sign + k), s * 0.09f * k, StrokeCap.Round)
                    }
                    drawLine(Color.White, Offset(c.x - a, c.y - a), Offset(c.x + a, c.y + a), s * 0.09f * k, StrokeCap.Round)
                    drawLine(Color.White, Offset(c.x - a, c.y + a), Offset(c.x + a, c.y - a), s * 0.09f * k, StrokeCap.Round)
                }
                val lw = (if (selected) 3.5f else 1f) * k
                drawRoundRect(colorHex(if (selected) Lu.gold else 0x6e4c2a), Offset(lw / 2, lw / 2), Size(size.width - lw, size.height - lw),
                    CornerRadius(r * k), style = Stroke(lw))
                if (clash) drawRoundRect(colorHex(Lu.coral), Offset(2 * k, 2 * k), Size(size.width - 4 * k, size.height - 4 * k), CornerRadius(r * k),
                    style = answerStroke(AnswerVerdict.wrong, 4 * k))
            },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(look != null, enter = scaleIn(swiftSpring(0.3, 0.55), 1.4f) + fadeIn(swiftSpring(0.3, 0.55)),
            exit = scaleOut(swiftSpring(0.3, 0.55), 1.4f) + fadeOut(swiftSpring(0.3, 0.55))) {
            val last = remember { mutableStateOf(look) }
            if (look != null) last.value = look
            val lk = last.value
            if (lk != null) {
                PtCanvas(Modifier.size((s * 0.9f).dp).graphicsLayer { translationY = (-s * 0.03f - hop()) * density }) {
                    drawASFan(lk, s * 0.9f, measurer)
                }
            }
        }
        if (point) ASPulse(s, r)
    }
}

@Composable
private fun ASPulse(s: Float, r: Float) {
    val on = colBreath(true, 0.6)
    PtCanvas(Modifier.size(s.dp).graphicsLayer {
        val k = 0.97f + 0.11f * on.value
        scaleX = k; scaleY = k; alpha = 0.5f + 0.5f * on.value
    }) {
        drawRoundRect(colorHex(0x8fd8ff), Offset(2f, 2f), Size(s - 4, s - 4), CornerRadius(r), style = Stroke(4f))
    }
}

/** A bronze sightline tablet with a chevron pointing into its row/column. */
@Composable
private fun ASClueTag(count: Int, side: Int, size: Float, lit: Boolean, modifier: Modifier) {
    Box(modifier.size(size.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(size.dp).graphicsLayer { rotationZ = listOf(0f, 90f, 180f, 270f)[side] }, contentAlignment = Alignment.Center) {
            Symbol("chevron.compact.down", size * 0.32f, colorHex(0xf6dc9c).opacity(0.85f), Modifier.offset(y = (size * 0.36f).dp), weight = Heavy)
        }
        val d = size * 0.62f
        Box(Modifier.size(d.dp)
            .then(if (lit) Modifier.dropShadow(RoundedCornerShape(50), colorHex(0x8fd8ff), 6.dp) else Modifier)
            .drawBehind {
                drawCircle(Brush.verticalGradient(listOf(colorHex(if (lit) 0xfff0b0 else 0xe2b464), colorHex(if (lit) 0xe8b040 else 0x9c6a2c))))
                drawCircle(colorHex(0x5a3a16), radius = this.size.minDimension / 2 - 0.75f * density, style = Stroke(1.5f * density))
            })
        LuText("$count", luFont(size * 0.38f), colorHex(0x3a220c), maxLines = 1)
    }
}

/** Petals and coins thrown from the stands for a full house. */
@Composable
private fun ASConfetti(start: Double, now: () -> Double) {
    val colours = listOf(0xe0684f, 0xf5c542, 0xffffff, 0x63b96b, 0xa96fd6, 0xff9ab0)
    PtCanvas(Modifier.fillMaxSize()) { sz ->
        val t = now() - start
        for (i in 0 until 70) {
            val seed = i * 12.9898
            val x0 = (sin(seed) * 43758.5453) % 1.0
            val delay = (i % 10) * 0.08
            val tt = t - delay
            if (tt <= 0) continue
            val x = (abs(x0) * sz.width + sin(tt * 3 + seed) * 14).toFloat()
            val y = (-20 + tt * (sz.height * 0.45 + (i % 7) * 18)).toFloat()
            if (y >= sz.height + 20) continue
            translate(x, y) {
                rotate(((tt * 5 + seed) * 180 / PI).toFloat(), Offset.Zero) {
                    drawOval(colorHex(colours[i % colours.size]), Offset(-5f, -3f), Size(10f, 6f))
                }
            }
        }
    }
}

/** The Colosseum by day: the striped velarium overhead, the packed upper stands (fuller as the
 *  grid fills, cheering on a full house), the marble podium, the lower tiers and the sand. */
@Composable
private fun ASBackdrop(fill: () -> Float, cheer: Double?) {
    val clock = rememberGameTime(paused = cheer == null)
    Box(Modifier.fillMaxSize()) {
        PtCanvas(Modifier.fillMaxSize()) { sz ->
            val w = sz.width
            val h = sz.height
            drawRect(Brush.verticalGradient(listOf(colorHex(0x4d2f1e), colorHex(0x3a2418)), 0f, h), Offset.Zero, sz)
            // The marble podium wall with its red band.
            var y = h * 0.23f
            drawRect(colorHex(0xefe4cc), Offset(0f, y), Size(w, h * 0.014f)); y += h * 0.014f
            drawRect(colorHex(0xa8322a), Offset(0f, y), Size(w, h * 0.01f)); y += h * 0.01f
            drawRect(colorHex(0xd8c8a4), Offset(0f, y), Size(w, h * 0.012f))
            // Lower tiers.
            val ly = h * 0.266f
            val lh = h * 0.5f
            val tiers = 9
            val th = lh / tiers
            for (tier in 0 until tiers) {
                val yy = ly + tier * th
                drawRect(colorHex(if (tier % 2 == 0) 0x8a6440 else 0x7a5636), Offset(0f, yy), Size(w, th))
                drawRect(colorHex(0xc49a66).opacity(0.5f), Offset(0f, yy), Size(w, 2f))
            }
            var sx = w * 0.12f
            while (sx < w) { drawRect(colorHex(0x5a3e26).opacity(0.7f), Offset(sx, ly), Size(10f, lh)); sx += w * 0.38f }
            // The sand, where the fans queue at the gate.
            val sy = h * 0.76f
            drawRect(Brush.verticalGradient(listOf(colorHex(0xe6c98f), colorHex(0xc99e62)), sy, sy + h * 0.24f), Offset(0f, sy), Size(w, h * 0.24f))
            drawRect(colorHex(0x8a6236), Offset(0f, sy), Size(w, 4f))
        }
        // The crowd (redrawn as the grid fills, and per frame while it cheers).
        PtCanvas(Modifier.fillMaxSize()) { sz ->
            val t = if (cheer != null) clock.value - cheer else null
            drawASCrowd(sz.width, sz.height * 0.2f, sz.height * 0.03f, fill().toDouble(), t)
        }
        PtCanvas(Modifier.fillMaxSize()) { sz ->
            val w = sz.width
            val vh = sz.height * 0.06f
            val stripes = 14
            val sw = w / stripes
            val paths = (0 until stripes).map { i ->
                val x = i * sw
                Path().apply {
                    moveTo(x, 0f); lineTo(x + sw, 0f); lineTo(x + sw, vh * 0.7f)
                    quadraticTo(x + sw / 2, vh * 1.05f, x, vh * 0.7f); close()
                }
            }
            for (pp in paths) colShadow(pp, Color.Black.opacity(0.35f), 4f, 0f, 3f)
            paths.forEachIndexed { i, pp -> drawPath(pp, colorHex(if (i % 2 == 0) 0xb8382c else 0xf2e6c8)) }
            drawLine(colorHex(0x6a4a2a).opacity(0.6f), Offset(0f, vh * 0.12f), Offset(w, vh * 0.12f), 1.5f)
        }
    }
}

/** Five tiers of spectators; a spectator shows once the grid is full enough for them. */
private fun DrawScope.drawASCrowd(w: Float, ch: Float, top: Float, fill: Double, t: Double?) {
    val tiers = 5
    val th = ch / tiers
    val colours = listOf(0xe0684f, 0x4fa6cf, 0xf5c542, 0x63b96b, 0xa96fd6, 0xf6ecd4, 0xc0503a)
    val skins = listOf(0xf1c79a, 0xd9a070, 0xa8704a, 0xf6d4b0)
    for (tier in 0 until tiers) {
        val y = top + tier * th
        drawRect(colorHex(if (tier % 2 == 0) 0xb88a5c else 0xa77a4f), Offset(0f, y), Size(w, th))
        drawRect(Color.Black.opacity(0.18f), Offset(0f, y + th - 3), Size(w, 3f))
        var x = (tier % 2) * 7f + 3
        var i = tier * 37
        while (x < w) {
            val r = abs(sin(i * 78.233) * 43758.5453) % 1.0
            if (r < 0.3 + 0.7 * fill) {
                var bob = 0f
                if (t != null) bob = (max(0.0, sin(t * 9 - x * 0.03 + tier)) * th * 0.28).toFloat()
                val hy = y + th * 0.12f - bob
                drawOval(colorHex(skins[i % skins.size]), Offset(x, hy), Size(9f, 9f))
                drawRoundRect(colorHex(colours[(i * 5 + i / 3 + tier) % colours.size]), Offset(x - 1, hy + 8), Size(11f, th * 0.5f), CornerRadius(3f))
                if (bob > th * 0.15f) {
                    // arms up
                    drawLine(colorHex(skins[i % skins.size]), Offset(x, hy + 10), Offset(x - 3, hy - 2), 2f)
                    drawLine(colorHex(skins[i % skins.size]), Offset(x + 9, hy + 10), Offset(x + 12, hy - 2), 2f)
                }
            }
            x += 14; i += 1
        }
    }
}
