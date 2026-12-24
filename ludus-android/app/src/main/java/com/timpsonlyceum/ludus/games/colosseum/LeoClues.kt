package com.timpsonlyceum.ludus.games.colosseum

import com.timpsonlyceum.ludus.core.ludusSafeInsets
import com.timpsonlyceum.ludus.core.botPick
import com.timpsonlyceum.ludus.core.diceShuffled
import com.timpsonlyceum.ludus.core.dicePick
import com.timpsonlyceum.ludus.core.LudusDice
import com.timpsonlyceum.ludus.core.fadeLayer
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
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
import com.timpsonlyceum.ludus.core.CVDSafe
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
import com.timpsonlyceum.ludus.core.SwatchPattern
import com.timpsonlyceum.ludus.core.answerMark
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.easeIn
import com.timpsonlyceum.ludus.core.easeInOut
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.fixedSize
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.rounded
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tap
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.HUDSpace
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

// MARK: - Leo's Clues  (Brain Benders · deduction) — ColosseumHelmetsView.swift
//
// Leo the lion cub is hiding under one of a row of gladiator helmets. Each helmet has a coloured
// crest and a badge (🦅 🗡️ ⭐ 🌙 🔱). Clue tablets each rule some helmets out; the child works out
// the one helmet that must be Leo's and lifts it. Right — he bursts out with a "rawr!". Wrong —
// that helmet hides something silly, Leo's helmet lifts, and the tablet(s) that ruled the
// chosen helmet out glow and stamp their ✗ on it, so a miss always says WHY.
//
// The reasoning tool: tapping a tablet reads it aloud and (while that kind of clue is new) crosses
// out the helmets it rules out, tagged with the tablet's numeral. Once a kind is familiar the
// tablet only reads itself and the child crosses helmets out with the ✗ pebbles. Hearing is free.
//
// Difficulty is continuous (`d`); clue KINDS fade in by `tier` and stay on as review:
//   picture  (d 1)    "NOT 🔴", "🔵", "NOT 🦅" — 2 helmets → 3, one or two tablets, spoken aloud
//   position (d 2.5)  "next to 🦅", "left of 🗡️", "on an end" — 3 → 4 helmets, 2–3 tablets
//   logic    (d 4.5)  AND / OR (inclusive) / NOT — 4 → 5 helmets, 2–3 tablets
//   grid     (d 6.5)  two hiders: Leo AND Mus the mouse; clues about each and between them
//   lie      (d 8.5)  one tablet LIES: a helmet two tablets rule out can't be Leo's
// Every puzzle is brute-force checked (LCGen.problems). No clock anywhere.
//
// Now and then (from d 2.2) a BONUS round brings back the old shuffle: watch Leo's helmet as the
// helmets swap, then tap it. A bonus miss costs no heart.

// MARK: - Content

internal enum class LCColour {
    red, blue, green, yellow;

    val hex: Int get() = listOf(CVDSafe.red, CVDSafe.blue, CVDSafe.green, CVDSafe.yellow)[ordinal]
    val shade: Int get() = listOf(0x8a1f10, 0x173d85, 0x2f8a68, 0xc0a010)[ordinal]
    val word: String get() = listOf("red", "blue", "green", "yellow")[ordinal]
    val pattern: SwatchPattern get() = listOf(SwatchPattern.stripes, SwatchPattern.dots, SwatchPattern.chevrons, SwatchPattern.plain)[ordinal]
    val patternInk: Color get() = pattern.ink
}

internal enum class LCEmblem {
    eagle, sword, star, moon, trident;

    val emoji: String get() = listOf("🦅", "🗡️", "⭐", "🌙", "🔱")[ordinal]
    val word: String get() = listOf("eagle", "sword", "star", "moon", "trident")[ordinal]
}

internal data class LCLayout(val colours: List<LCColour>, val emblems: List<LCEmblem?>) {
    val n: Int get() = colours.size
    fun pos(e: LCEmblem): Int? = emblems.indexOf(e).takeIf { it >= 0 }
}

internal enum class LCWho { leo, mus }

/** One hiding arrangement: which helmet Leo is under (and Mus, in two-hider puzzles). */
internal data class LCWorld(val leo: Int, val mus: Int? = null)

internal data class LCCell(val who: LCWho, val h: Int)

internal sealed class LCAtom {
    data class colour(val c: LCColour) : LCAtom()
    data class emblem(val e: LCEmblem) : LCAtom()
    data class next(val e: LCEmblem) : LCAtom()
    data class left(val e: LCEmblem) : LCAtom()
    data class right(val e: LCEmblem) : LCAtom()
    data object end : LCAtom()
    data object nextMus : LCAtom()
    data object leftOfMus : LCAtom()
    data object rightOfMus : LCAtom()

    val isPosition: Boolean
        get() = this is next || this is left || this is right || this == end || isRelation
    val isRelation: Boolean get() = this == nextMus || this == leftOfMus || this == rightOfMus

    /** Does the helmet at `i` have this property? `j` = the other hider's helmet (two-hider puzzles). */
    fun holds(i: Int, j: Int?, L: LCLayout): Boolean = when (this) {
        is colour -> L.colours[i] == c
        is emblem -> L.emblems[i] == e
        is next -> L.pos(e)?.let { abs(i - it) == 1 } ?: false
        is left -> L.pos(e)?.let { i < it } ?: false
        is right -> L.pos(e)?.let { i > it } ?: false
        end -> i == 0 || i == L.n - 1
        nextMus -> j?.let { abs(i - it) == 1 } ?: false
        leftOfMus -> j?.let { i < it } ?: false
        rightOfMus -> j?.let { i > it } ?: false
    }
}

internal data class LCTerm(val atom: LCAtom, val not: Boolean = false)

/** One clue tablet: one term, or two joined by AND / OR (inclusive), about Leo's or Mus's helmet. */
internal data class LCClue(val who: LCWho = LCWho.leo, val terms: List<LCTerm>, val isOr: Boolean = false) {
    fun holds(w: LCWorld, L: LCLayout): Boolean {
        val i = if (who == LCWho.leo) w.leo else (w.mus ?: w.leo)
        val j: Int? = if (who == LCWho.leo) w.mus else w.leo
        var any = false
        var all = true
        for (t in terms) {
            val v = t.atom.holds(i, j, L) != t.not
            any = any || v; all = all && v
        }
        return if (isOr) any else all
    }

    val compound: Boolean get() = terms.size > 1
    val position: Boolean get() = terms.any { it.atom.isPosition }
    val relation: Boolean get() = terms.any { it.atom.isRelation }

    /** The tablet read aloud — a full sentence ("Leo's helmet is not red."). */
    val spoken: String
        get() {
            val subject = if (who == LCWho.leo) "Leo's helmet" else "Mus's helmet"
            val p = terms.map { phrase(it) }
            if (p.size == 1) return "$subject ${p[0]}."
            return if (isOr) "$subject ${p[0]}, or ${p[1]}. Or both!" else "$subject ${p[0]}, and ${p[1]}."
        }

    /** While position words are new: what "left of" / "next to" exactly mean. */
    val hint: String?
        get() {
            val t = terms.firstOrNull { it.atom.isPosition } ?: return null
            val a = t.atom
            return when {
                a is LCAtom.left -> "Anywhere to the left of the ${a.e.emoji} helmet"
                a is LCAtom.right -> "Anywhere to the right of the ${a.e.emoji} helmet"
                a is LCAtom.next && !t.not -> "Right beside the ${a.e.emoji} helmet, either side"
                a is LCAtom.next && t.not -> "Not beside it — the ${a.e.emoji} helmet itself is fine"
                a == LCAtom.end && !t.not -> "The first helmet or the last one"
                a == LCAtom.end && t.not -> "Not the first helmet, not the last one"
                a == LCAtom.nextMus && !t.not -> "Right beside Mus's helmet"
                a == LCAtom.nextMus && t.not -> "Not beside Mus's helmet"
                a == LCAtom.leftOfMus -> "Anywhere to the left of Mus's helmet"
                a == LCAtom.rightOfMus -> "Anywhere to the right of Mus's helmet"
                else -> null
            }
        }

    /** The hint as speech (badges said as words). */
    val spokenHint: String?
        get() {
            var h = hint ?: return null
            for (e in LCEmblem.entries) h = h.replace(e.emoji, e.word)
            return h.replace(" — ", ". ") + "."
        }

    companion object {
        private fun phrase(t: LCTerm): String {
            val no = t.not
            return when (val a = t.atom) {
                is LCAtom.colour -> if (no) "is not ${a.c.word}" else "is ${a.c.word}"
                is LCAtom.emblem -> if (no) "does not have the ${a.e.word}" else "has the ${a.e.word}"
                is LCAtom.next -> if (no) "is not next to the ${a.e.word}" else "is next to the ${a.e.word}"
                is LCAtom.left -> if (no) "is not left of the ${a.e.word}" else "is to the left of the ${a.e.word}"
                is LCAtom.right -> if (no) "is not right of the ${a.e.word}" else "is to the right of the ${a.e.word}"
                LCAtom.end -> if (no) "is not on an end" else "is on an end"
                LCAtom.nextMus -> if (no) "is not next to Mus's" else "is next to Mus's"
                LCAtom.leftOfMus -> "is to the left of Mus's"
                LCAtom.rightOfMus -> "is to the right of Mus's"
            }
        }
    }
}

internal enum class LCKind { picture, position, logic, grid, lie }

internal data class LCPuzzle(
    val kind: LCKind,
    val layout: LCLayout,
    val clues: List<LCClue>,
    val answer: LCWorld,
    val liar: Int?,                // index of the lying tablet (lie puzzles)
) {
    val two: Boolean get() = answer.mus != null
}

internal val lcRoman = listOf("I", "II", "III", "IV", "V")
/** Tablet numerals as spoken ("Tablet two"), so speech matches the "II" on the tablet. */
internal val lcSpokenNumber = listOf("one", "two", "three", "four", "five")

/** "I", "I and II", "I, II and III" (or the spoken numbers). */
internal fun lcList(names: List<String>): String =
    if (names.size <= 1) (names.firstOrNull() ?: "") else names.dropLast(1).joinToString(", ") + " and " + names.last()

// MARK: - Generator + checker

internal object LCGen {
    fun worlds(n: Int, two: Boolean): List<LCWorld> =
        if (two) (0 until n).flatMap { l -> (0 until n).filter { it != l }.map { LCWorld(l, it) } }
        else (0 until n).map { LCWorld(it, null) }

    data class Params(val n: Int, val ks: List<Int>, val colours: Int, val emblems: Boolean)

    /** Size of a puzzle of `kind` at difficulty `d` (smooth within each kind). */
    fun params(kind: LCKind, d: Double): Params {
        fun lerp(a: Double, b: Double, from: Double, to: Double): Int =
            (a + (b - a) * max(0.0, min(1.0, (d - from) / (to - from)))).rounded().toInt()
        return when (kind) {
            LCKind.picture -> {
                // Gradus I is two helmets, one tablet (two choices); the third helmet comes in Gradus II.
                val n = if (d < 2) 2 else lerp(2.0, 3.0, 2.0, 2.3)
                Params(n, if (n == 2) listOf(1) else listOf(1, 2), if (d < 2) 2 else 3, d >= 1.5)
            }
            LCKind.position -> {
                val n = lerp(3.0, 4.0, 2.5, 4.5)
                Params(n, if (n == 3) listOf(2) else listOf(2, 3), 3, true)
            }
            LCKind.logic -> {
                val n = lerp(4.0, 5.0, 4.5, 6.5)
                Params(n, listOf(2, 3), if (n == 5) 4 else 3, true)
            }
            LCKind.grid -> {
                val n = lerp(4.0, 5.0, 7.5, 9.5)
                Params(n, if (n == 4) listOf(3, 4) else listOf(4), 3, true)
            }
            LCKind.lie -> {
                val n = lerp(4.0, 5.0, 8.5, 10.0)
                Params(n, listOf(3, 4), 3, true)
            }
        }
    }

    fun layout(p: Params): LCLayout {
        val pal = LCColour.entries.diceShuffled().take(max(2, p.colours))
        var cs: List<LCColour>
        do { cs = (0 until p.n).map { pal.dicePick()!! } } while (cs.toSet().size < 2)
        val es: List<LCEmblem?> = if (p.emblems) LCEmblem.entries.diceShuffled().take(p.n) else List(p.n) { null }
        return LCLayout(cs, es)
    }

    /** Every tablet a puzzle of `kind` may use on this row of helmets. */
    fun pool(kind: LCKind, L: LCLayout): List<LCClue> {
        val cols = L.colours.toSet().sortedBy { it.ordinal }
        val embs = L.emblems.filterNotNull()
        var picture: List<LCTerm> = cols.map { LCTerm(LCAtom.colour(it), true) } + embs.map { LCTerm(LCAtom.emblem(it), true) }
        // "🔵" alone on two helmets is just matching; it needs a third helmet to be a clue.
        if (kind != LCKind.picture || L.n >= 3) picture = picture + cols.map { LCTerm(LCAtom.colour(it)) }
        var position: List<LCTerm> = embs.flatMap { e ->
            listOf(LCTerm(LCAtom.next(e)), LCTerm(LCAtom.next(e), true), LCTerm(LCAtom.left(e)), LCTerm(LCAtom.right(e)))
        }
        if (L.n >= 3) position = position + listOf(LCTerm(LCAtom.end), LCTerm(LCAtom.end, true))
        fun singles(ts: List<LCTerm>, who: LCWho = LCWho.leo) = ts.map { LCClue(who, listOf(it)) }

        return when (kind) {
            LCKind.picture -> singles(picture)
            LCKind.position -> singles(picture + position)
            LCKind.logic, LCKind.lie -> {
                val out = ArrayList(singles(picture + position))
                // Two-part tablets: a colour, a badge or "next to a badge", joined by AND or OR.
                data class A(val group: Int, val atom: LCAtom, val emb: LCEmblem?)
                val atoms = cols.map { A(0, LCAtom.colour(it), null) } + embs.map { A(1, LCAtom.emblem(it), it) } +
                    embs.map { A(2, LCAtom.next(it), it) }
                for (a in atoms) for (b in atoms) {
                    if (!(a.group < b.group && (a.emb == null || a.emb != b.emb))) continue
                    for (na in listOf(false, true)) for (nb in listOf(false, true)) {
                        if (na && nb) continue
                        val ta = LCTerm(a.atom, na)
                        val tb = LCTerm(b.atom, nb)
                        out.add(LCClue(terms = listOf(ta, tb), isOr = true))
                        // AND with a plain badge just names the helmet — not a clue.
                        val namesIt = (a.group == 1 && !na) || (b.group == 1 && !nb)
                        if (!namesIt) out.add(LCClue(terms = listOf(ta, tb)))
                    }
                }
                out
            }
            LCKind.grid -> {
                val ts = picture + position
                singles(ts, LCWho.leo) + singles(ts, LCWho.mus) +
                    listOf(LCTerm(LCAtom.nextMus), LCTerm(LCAtom.nextMus, true), LCTerm(LCAtom.leftOfMus), LCTerm(LCAtom.rightOfMus))
                        .map { LCClue(LCWho.leo, listOf(it)) }
            }
        }
    }

    fun meetsKind(p: LCPuzzle): Boolean = when (p.kind) {
        LCKind.picture, LCKind.lie -> true
        LCKind.position -> p.clues.any { it.position }
        LCKind.logic -> p.clues.any { it.compound }
        LCKind.grid -> p.clues.any { it.relation } && p.clues.any { it.who == LCWho.mus }
    }

    /** A fresh puzzle, or null if none turned up (the caller drops to an easier kind). */
    fun make(kind: LCKind, pr: Params): LCPuzzle? {
        val two = kind == LCKind.grid
        val W = worlds(pr.n, two)
        val full = (1 shl W.size) - 1
        repeat(60) {
            val L = layout(pr)
            val ai = LudusDice.below(W.size)
            val seen = HashSet<Int>()
            val truths = ArrayList<Pair<LCClue, Int>>()
            val lies = ArrayList<Pair<LCClue, Int>>()
            for (c in pool(kind, L).diceShuffled()) {
                var m = 0
                W.forEachIndexed { i, w -> if (c.holds(w, L)) m = m or (1 shl i) }
                if (m == 0 || m == full || !seen.add(m)) continue
                if (m and (1 shl ai) != 0) truths.add(c to m) else lies.add(c to m)
            }
            for (attempt in 0 until 120) {
                val k = pr.ks.dicePick()!!
                val pick: MutableList<Pair<LCClue, Int>>
                var liar: Int? = null
                if (kind == LCKind.lie) {
                    if (truths.size < k - 1 || lies.isEmpty()) break
                    val f = lies.dicePick()!!
                    pick = truths.diceShuffled().take(k - 1).toMutableList()
                    val at = LudusDice.below(pick.size + 1)
                    pick.add(at, f); liar = at
                } else {
                    if (truths.size < k) break
                    pick = truths.diceShuffled().take(k).toMutableList()
                }
                val p = LCPuzzle(kind, L, pick.map { it.first }, W[ai], liar)
                if (!meetsKind(p) || !quickOK(pick.map { it.second }, W, ai, liar != null, pr.n)) continue
                if (problems(p).isEmpty()) return p
            }
        }
        return null
    }

    /** Mask pre-filter (the real check is `problems`). */
    private fun quickOK(ms: List<Int>, W: List<LCWorld>, ai: Int, lie: Boolean, n: Int): Boolean {
        fun leoSpots(m: Int): Int {
            val s = HashSet<Int>()
            W.forEachIndexed { i, w -> if (m and (1 shl i) != 0) s.add(w.leo) }
            return s.size
        }
        val full = (1 shl W.size) - 1
        if (lie) {
            fun candidates(ms: List<Int>): List<Int> =
                (0 until n).filter { h -> ms.count { it and (1 shl h) == 0 } <= 1 }
            val fc = (0 until n).map { h -> ms.count { it and (1 shl h) == 0 } }
            if (!(fc.count { it == 1 } == 1 && fc[ai] == 1 && !fc.contains(0))) return false
            for (c in ms.indices) {
                val rest = ms.toMutableList(); rest.removeAt(c)
                if (candidates(rest).size <= 1) return false
            }
            return true
        }
        if (ms.fold(full) { a, b -> a and b } != 1 shl ai) return false
        for (c in ms.indices) {
            val rest = ms.toMutableList(); rest.removeAt(c)
            if (leoSpots(rest.fold(full) { a, b -> a and b }) <= 1) return false
        }
        return true
    }

    /** The cells (hider, helmet) that tablet `c` alone rules out, given the cells still open. */
    fun closes(c: LCClue, open: Map<LCCell, Boolean>, L: LCLayout, two: Boolean): List<LCCell> {
        val W = worlds(L.n, two)
        fun isOpen(x: LCCell) = open[x] ?: true
        val out = ArrayList<LCCell>()
        for (who in if (two) listOf(LCWho.leo, LCWho.mus) else listOf(LCWho.leo)) {
            for (h in 0 until L.n) {
                if (!isOpen(LCCell(who, h))) continue
                val ok = W.any { w ->
                    (if (who == LCWho.leo) w.leo else w.mus) == h &&
                        isOpen(LCCell(LCWho.leo, w.leo)) &&
                        (w.mus?.let { isOpen(LCCell(LCWho.mus, it)) } ?: true) &&
                        c.holds(w, L)
                }
                if (!ok) out.add(LCCell(who, h))
            }
        }
        return out
    }

    /** Which tablets rule out Leo under helmet `h`. */
    fun blame(p: LCPuzzle, h: Int): List<Int> {
        val W = worlds(p.layout.n, p.two).filter { it.leo == h }
        if (!p.two) return p.clues.indices.filter { !p.clues[it].holds(W[0], p.layout) }
        val idx = p.clues.indices.toList()
        for (size in 1..max(1, idx.size)) {
            val found = ArrayList<List<Int>>()
            fun rec(start: Int, cur: List<Int>) {
                if (cur.size == size) {
                    if (W.none { w -> cur.all { p.clues[it].holds(w, p.layout) } }) found.add(cur)
                    return
                }
                if (start >= idx.size) return
                for (i in start until idx.size) rec(i + 1, cur + idx[i])
            }
            rec(0, emptyList())
            if (size == 1 && found.isNotEmpty()) return found.flatten()
            found.firstOrNull()?.let { return it }
        }
        return emptyList()
    }

    /** Brute-force audit of a puzzle; empty = sound. */
    fun problems(p: LCPuzzle): List<String> {
        val out = ArrayList<String>()
        val L = p.layout
        val n = L.n
        if (L.emblems.size != n || n < 2) return listOf("bad layout")
        val embs = L.emblems.filterNotNull()
        if (embs.toSet().size != embs.size) out.add("badges repeat")
        if (L.colours.toSet().size < 2) out.add("one colour only")
        for (c in p.clues) for (t in c.terms) {
            val e = when (val a = t.atom) {
                is LCAtom.emblem -> a.e; is LCAtom.next -> a.e; is LCAtom.left -> a.e; is LCAtom.right -> a.e
                else -> null
            }
            if (e != null && L.pos(e) == null) out.add("tablet names a missing badge")
            if (t.atom.isRelation && (!p.two || c.who != LCWho.leo)) out.add("relation without Mus")
        }
        val W = worlds(n, p.two)
        p.clues.forEachIndexed { i, c ->
            val m = W.count { c.holds(it, L) }
            if (m == 0 || m == W.size) out.add("tablet $i rules nothing (or everything) out")
        }
        val liar = p.liar
        if (liar != null) {
            if (p.two) out.add("lie with two hiders")
            val fc = (0 until n).map { h -> p.clues.count { !it.holds(LCWorld(h), L) } }
            val ones = (0 until n).filter { fc[it] == 1 }
            if (ones != listOf(p.answer.leo)) out.add("lie: ${ones.size} helmets fit")
            if (fc.contains(0)) out.add("lie: a helmet makes every tablet true")
            if (p.clues[liar].holds(p.answer, L)) out.add("lie: the liar is true")
            for (c in p.clues.indices) {
                val rest = p.clues.toMutableList(); rest.removeAt(c)
                val cand = (0 until n).filter { h -> rest.count { !it.holds(LCWorld(h), L) } <= 1 }
                if (cand.size <= 1) out.add("lie: tablet $c not needed")
            }
            return out
        }
        val sols = W.filter { w -> p.clues.all { it.holds(w, L) } }
        if (sols != listOf(p.answer)) out.add("${sols.size} answers")
        for (c in p.clues.indices) {
            val rest = p.clues.toMutableList(); rest.removeAt(c)
            val spots = W.filter { w -> rest.all { it.holds(w, L) } }.map { it.leo }.toSet()
            if (spots.size <= 1) out.add("tablet $c not needed")
        }
        // Solvable one tablet at a time (the cross-out tool alone can finish it).
        val open = HashMap<LCCell, Boolean>()
        var changed = true
        while (changed) {
            changed = false
            for (c in p.clues) for (x in closes(c, open, L, p.two)) { open[x] = false; changed = true }
        }
        val leoOpen = (0 until n).filter { open[LCCell(LCWho.leo, it)] ?: true }
        if (leoOpen != listOf(p.answer.leo)) out.add("needs guessing (${leoOpen.size} left)")
        return out
    }

    /** A puzzle of `kind` at `d`, dropping to easier kinds if none turns up (never fails). */
    fun makeChain(kind0: LCKind, d: Double): LCPuzzle {
        var kind = kind0
        while (true) {
            make(kind, params(kind, d))?.let { return it }
            if (kind == LCKind.picture) break
            kind = LCKind.entries[kind.ordinal - 1]
        }
        return fallback()
    }

    /** The always-there easy puzzle: two helmets, "NOT 🔴". */
    fun fallback(): LCPuzzle {
        val L = LCLayout(listOf(LCColour.red, LCColour.blue), listOf(null, null))
        return LCPuzzle(LCKind.picture, L, listOf(LCClue(terms = listOf(LCTerm(LCAtom.colour(LCColour.red), true)))), LCWorld(1), null)
    }
}

/** Swift's `"\(d)"` for a Double (1.0, 1.5, 11.0). */
private fun swiftD(d: Double): String = if (d == d.toLong().toDouble()) "${d.toLong()}.0" else d.toString()

/** LUDUS_SELFCHECK: thousands of puzzles across every kind and size, each re-audited. */
private fun lcSelfCheck() {
    val problems = ArrayList<String>()
    var made = 0
    var failed = 0
    val worst = HashMap<LCKind, Double>()
    val start = Main.now()
    for (kind in LCKind.entries) {
        var d = 1.0
        while (d <= 11.0 + 1e-9) {
            val pr = LCGen.params(kind, d)
            repeat(40) {
                val t0 = Main.now()
                val made1 = LCGen.make(kind, pr)
                worst[kind] = max(worst[kind] ?: 0.0, (Main.now() - t0) * 1000)
                if (made1 == null) { failed += 1; return@repeat }
                val p = made1
                made += 1
                val ps = LCGen.problems(p)
                if (ps.isNotEmpty()) problems.add("$kind d${swiftD(d)}: ${ps.joinToString(",")}")
                if (p.layout.n != pr.n) problems.add("$kind size")
                for (h in 0 until p.layout.n) {
                    if (h != p.answer.leo && LCGen.blame(p, h).isEmpty()) problems.add("$kind d${swiftD(d)}: no blame for $h")
                }
            }
            d += 0.5
        }
    }
    for (d in listOf(1.0, 1.5, 1.99)) if (LCGen.params(LCKind.picture, d).n != 2) problems.add("Gradus I not 2 helmets at $d")
    val s1 = LCClue(terms = listOf(LCTerm(LCAtom.colour(LCColour.red), true))).spoken
    if (s1 != "Leo's helmet is not red.") problems.add("speech: $s1")
    val s2 = LCClue(terms = listOf(LCTerm(LCAtom.colour(LCColour.red)), LCTerm(LCAtom.emblem(LCEmblem.eagle))), isOr = true).spoken
    if (s2 != "Leo's helmet is red, or has the eagle. Or both!") problems.add("speech: $s2")
    val L = LCLayout(listOf(LCColour.red, LCColour.blue, LCColour.red), listOf(LCEmblem.eagle, LCEmblem.sword, LCEmblem.star))
    val hp = LCPuzzle(LCKind.picture, L, listOf(LCClue(terms = listOf(LCTerm(LCAtom.colour(LCColour.red), true)))), LCWorld(1), null)
    if (LCGen.problems(hp).isNotEmpty()) problems.add("hand puzzle: ${LCGen.problems(hp)}")
    if (!LCAtom.next(LCEmblem.star).holds(1, null, L) || LCAtom.next(LCEmblem.star).holds(0, null, L)) problems.add("next")
    if (!LCAtom.left(LCEmblem.sword).holds(0, null, L) || LCAtom.left(LCEmblem.sword).holds(2, null, L)) problems.add("left")
    val ms = ((Main.now() - start) * 1000).toInt()
    LudusDebug.log("LEO SELFCHECK: ${if (problems.isEmpty()) "OK" else problems.take(12).joinToString(" | ")} — $made puzzles audited, " +
        "$failed generator misses, $ms ms; worst make() ms: " +
        LCKind.entries.joinToString(" ") { "$it=${String.format(Locale.US, "%.1f", worst[it] ?: 0.0)}" })
}

// MARK: - Model

private val hlJunk = listOf("🧦", "🍌", "🐸", "🥄", "🧀", "🦆", "🪶", "🍕", "🥾", "🐌", "🧽", "🥕")

private data class HLHelmet(val id: Int, val slot: Int, val junk: String)

private enum class HLStage { show, cover, shuffle, guess, reveal }

/** The puzzle maker runs off the main thread (a two-hider puzzle can take a while on a slow phone). */
private val lcWorker = Executors.newSingleThreadExecutor()

private class LeoCluesModel : ArcadeModel(GameID.whereLeo.rawValue) {
    var puzzle by mutableStateOf(LCGen.fallback())
    var helmets by mutableStateOf(listOf<HLHelmet>())
    var stage by mutableStateOf(HLStage.guess)
    var bonus by mutableStateOf(false)
    var leoID by mutableIntStateOf(0)
    var musID by mutableStateOf<Int?>(null)
    var lifted by mutableStateOf(setOf<Int>())
    var dropped by mutableStateOf(setOf<Int>())
    var hop by mutableStateOf(mapOf<Int, Float>())
    var picked by mutableStateOf<Int?>(null)
    var right by mutableStateOf(false)
    var roundID by mutableIntStateOf(0)
    var swapDur by mutableStateOf(0.9)
    /** ✗ marks the tablets made (cell → numerals of the tablets that crossed it). */
    var marks by mutableStateOf(mapOf<LCCell, List<Int>>())
    /** ✗ marks the child made with the pebbles (scratch work, never judged). */
    var chalk by mutableStateOf(setOf<LCCell>())
    var applied by mutableStateOf(setOf<Int>())
    var pulse by mutableStateOf<Int?>(null)
    var blamed by mutableStateOf(listOf<Int>())
    var helps by mutableStateOf(listOf<Boolean>())
    /** Show + speak what position words mean (until a level past their cross-out help ends). */
    var showHints by mutableStateOf(false)

    private var gen = 0
    private var sinceBonus = 0

    /** About 75 s a level for a child: 4, then 3 from IV, 2 from VI. */
    override fun perLevel(level: Int): Int = if (level <= 3) 4 else (if (level <= 5) 3 else 2)
    override fun onBegin() { sinceBonus = 0; newRound() }

    private fun later(s: Double, f: () -> Unit) {
        val g = gen
        Main.after(s) { if (gen == g && phase == Phase.playing) f() }
    }

    val count: Int get() = helmets.size
    val anyHelp: Boolean get() = helps.contains(true)

    fun cellOut(c: LCCell): Boolean {
        val m = marks[c]?.size ?: 0
        return if (puzzle.liar != null) m >= 2 else m >= 1
    }

    // MARK: Rounds

    fun newRound() {
        gen += 1
        sinceBonus += 1
        val forceBonus = LudusDebug.has("LUDUS_LEO_BONUS")   // screenshot the bonus round
        if (forceBonus || (d >= 2.2 && sinceBonus >= 5 && LudusDice.unit() < 0.3)) {
            sinceBonus = 0
            newBonus()
            return
        }
        val kind = LCKind.entries.getOrElse(tier(listOf(1.0, 2.5, 4.5, 6.5, 8.5))) { LCKind.picture }
        val d0 = d
        val g = gen
        if (stage == HLStage.guess) stage = HLStage.cover     // nothing can be lifted until the new row lands
        lcWorker.execute {
            val p = LCGen.makeChain(kind, d0)
            Main.async { if (gen == g && phase == Phase.playing) start(p) }
        }
    }

    private fun start(p: LCPuzzle) {
        val junk = hlJunk.diceShuffled()
        bonus = false
        puzzle = p
        helmets = (0 until p.layout.n).map { HLHelmet(it, it, junk[it]) }
        leoID = p.answer.leo; musID = p.answer.mus
        lifted = emptySet(); dropped = emptySet(); hop = emptyMap(); picked = null; right = false
        marks = emptyMap(); chalk = emptySet(); applied = emptySet(); pulse = null; blamed = emptyList()
        helps = p.clues.map { helpOn(it, p.kind) }
        showHints = d < 6.5
        stage = HLStage.guess
        roundID += 1
        // The helmets thump down onto the stage, one after another.
        for (i in helmets.indices) {
            later(0.1 + i * 0.09) {
                dropped = dropped + i
                Sfx.play(SfxKind.thud, 0.5f)
            }
        }
        // Pre-readers hear every tablet; later on a tap reads one.
        val id = roundID
        val heard: () -> Unit = { if (roundID == id) spokenFor = id }
        if (p.two) {
            later(0.5) { LibraryVoice.say("Leo and Mus are hiding under different helmets!", then = heard) }
        } else if (d < 3.5) {
            val lines = p.clues.mapIndexed { i, c -> (if (p.clues.size > 1) "Tablet ${lcSpokenNumber[i]}. " else "") + say(c) }
            later(0.5) { LibraryVoice.say("Where's Leo? " + lines.joinToString(" "), then = heard) }
        } else if (p.kind == LCKind.lie && d < 9.5) {
            later(0.5) { LibraryVoice.say("One tablet is a lie!", then = heard) }
        } else {
            later(0.5, heard)
        }
    }

    /** A tablet read aloud, with what its position words mean while they're new. */
    private fun say(c: LCClue): String {
        val h = c.spokenHint
        if (!showHints || h == null) return c.spoken
        return c.spoken + " " + h
    }

    /** While a kind of clue is new, its tablet crosses helmets out for the child. */
    private fun helpOn(c: LCClue, kind: LCKind): Boolean {
        val until = when (kind) {
            LCKind.lie -> 10.5
            LCKind.grid -> 9.5
            else -> if (c.compound) 7.5 else (if (c.position) 5.5 else 3.5)
        }
        return d < until
    }

    // MARK: Play

    /** Tapping a tablet always reads it; while its help is on it also crosses out what it rules out. */
    fun tapClue(t: Int) {
        if (phase != Phase.playing || stage != HLStage.guess || bonus || t !in puzzle.clues.indices) return
        LibraryVoice.say(say(puzzle.clues[t]))
        pulse = t
        later(0.7) { if (pulse == t) pulse = null }
        if (!(t in helps.indices && helps[t])) { Sfx.play(SfxKind.tick); return }
        applied = applied + t
        val newCells = ArrayList<LCCell>()
        if (puzzle.liar != null) {
            // Lie puzzles: every helmet this tablet calls wrong gets a tally; two tallies = out.
            for (h in 0 until puzzle.layout.n) {
                if (puzzle.clues[t].holds(LCWorld(h), puzzle.layout)) continue
                val c = LCCell(LCWho.leo, h)
                if (!(marks[c] ?: emptyList()).contains(t)) newCells.add(c)
            }
        } else {
            val open = HashMap<LCCell, Boolean>()
            for ((c, m) in marks) if (m.isNotEmpty()) open[c] = false
            newCells.addAll(LCGen.closes(puzzle.clues[t], open, puzzle.layout, puzzle.two))
        }
        val nm = marks.toMutableMap()
        for (c in newCells) nm[c] = (nm[c] ?: emptyList()) + t
        marks = nm
        if (newCells.isEmpty()) Sfx.play(SfxKind.tick) else { Sfx.play(SfxKind.whoosh, 0.3f); Haptics.light() }
    }

    /** A pebble: the child's own ✗ (scratch work). */
    fun toggleChalk(c: LCCell) {
        if (phase != Phase.playing || stage != HLStage.guess || bonus) return
        Sfx.play(SfxKind.tick)
        chalk = if (chalk.contains(c)) chalk - c else chalk + c
    }

    fun lift(id: Int) {
        if (phase != Phase.playing || stage != HLStage.guess) return
        if (bonus) { liftBonus(id); return }
        stage = HLStage.reveal
        picked = id
        right = id == leoID
        lifted = setOf(id)
        if (right) {
            Sfx.play(SfxKind.pop)
            hit()
            musID?.let { m -> later(0.45) { lifted = lifted + m } }
            later(if (puzzle.liar != null) 2.4 else 1.7) { newRound() }
        } else {
            Sfx.play(SfxKind.tick)
            val b = LCGen.blame(puzzle, id)
            blamed = b
            val c = LCCell(LCWho.leo, id)
            val m = (marks[c] ?: emptyList()).toMutableList()
            for (i in b) if (!m.contains(i)) m.add(i)
            marks = marks + (c to m.sorted())
            val last = miss(delay = 3.0)
            later(0.8) {
                var l = lifted + leoID
                musID?.let { l = l + it }
                lifted = l
                Sfx.play(SfxKind.sparkle)
            }
            // Every miss is spoken too (pre-readers can't read the line on screen).
            val spokenList = lcList(b.map { lcSpokenNumber[it] })
            if (puzzle.liar != null) {
                LibraryVoice.say("Tablets $spokenList ${if (b.size == 2) "both" else "all"} say no. Only one tablet can lie.")
            } else if (b.size == 1) {
                LibraryVoice.say("Tablet $spokenList says: ${puzzle.clues[b[0]].spoken}")
            } else if (b.isNotEmpty()) {
                LibraryVoice.say("Tablets $spokenList rule that helmet out together.")
            }
            if (!last) later(3.4) { newRound() }
        }
    }

    val revealLine: String
        get() {
            if (stage != HLStage.reveal || bonus) return ""
            if (right) {
                puzzle.liar?.let { return "Found him! Tablet ${lcRoman[it]} was the lie." }
                return if (musID != null) "Found Leo — and Mus!" else "You found Leo! 🎉"
            }
            val names = blamed.map { lcRoman[it] }
            val list = lcList(names)
            if (puzzle.liar != null) return "Tablets $list ${if (names.size == 2) "both" else "all"} say no — only one can lie."
            val who = if (picked == musID) "That's Mus! " else ""
            return if (names.size == 1) "${who}Tablet $list rules that one out." else "${who}Tablets $list rule that one out."
        }

    // MARK: Bonus shuffle (the old game, now and then)

    private fun newBonus() {
        val n = rampInt(3, 4, from = 2.2, to = 6.0)
        val junk = hlJunk.diceShuffled()
        bonus = true
        puzzle = LCGen.fallback()
        helps = emptyList()
        helmets = (0 until n).map { HLHelmet(it, it, junk[it]) }
        leoID = LudusDice.below(n); musID = null
        lifted = helmets.map { it.id }.toSet(); dropped = helmets.map { it.id }.toSet()
        hop = emptyMap(); picked = null; right = false
        marks = emptyMap(); chalk = emptySet(); applied = emptySet(); pulse = null; blamed = emptyList()
        stage = HLStage.show
        roundID += 1
        swapDur = ramp(0.85, 0.45, from = 2.0, to = 9.0)
        later(1.8) {
            lifted = emptySet()
            stage = HLStage.cover
            Sfx.play(SfxKind.thud)
            Haptics.tap(0.6)
            later(0.7) { shuffle() }
        }
    }

    private fun plan(): List<Pair<Int, Int>> {
        val n = count
        return (0 until rampInt(3, 7, from = 2.0, to = 9.0)).map {
            if (n == 2 || LudusDice.coin()) {
                val a = LudusDice.below(n - 1); a to a + 1
            } else {
                val s = (0 until n).diceShuffled(); s[0] to s[1]
            }
        }
    }

    private fun shuffle() {
        stage = HLStage.shuffle
        val steps = plan()
        val gap = 0.06
        steps.forEachIndexed { i, step -> later(i * (swapDur + gap)) { doSwap(step) } }
        later(steps.size * (swapDur + gap) + 0.15) {
            stage = HLStage.guess
            Haptics.light()
        }
    }

    private fun doSwap(step: Pair<Int, Int>) {
        val (a, b) = step
        val ia = helmets.indexOfFirst { it.slot == a }
        val ib = helmets.indexOfFirst { it.slot == b }
        if (ia < 0 || ib < 0) return
        val hs = helmets.toMutableList()
        hs[ia] = hs[ia].copy(slot = b); hs[ib] = hs[ib].copy(slot = a)
        helmets = hs
        val lift = (18 + 10 * abs(a - b)).toFloat()
        hop = mapOf(hs[ia].id to -lift, hs[ib].id to lift * 0.55f)
        later(swapDur / 2) { hop = emptyMap() }
        Sfx.play(SfxKind.whoosh, 0.35f)
    }

    private fun liftBonus(id: Int) {
        stage = HLStage.reveal
        picked = id
        right = id == leoID
        lifted = setOf(id)
        if (right) {
            Sfx.play(SfxKind.pop)
            hit()
            later(1.4) { newRound() }
        } else {
            // A bonus round is a treat: a miss shows Leo but costs nothing.
            Sfx.play(SfxKind.tick)
            later(0.7) {
                lifted = lifted + leoID
                Sfx.play(SfxKind.sparkle)
            }
            later(2.2) { newRound() }
        }
    }

    /** One decision per hider: right or wrong, the bot first taps every tablet that still helps
     *  (one a tick), then lifts — Leo, or on a wrong round a helmet the tablets have NOT crossed out. */
    override fun botAct(correct: Boolean) {
        if (stage != HLStage.guess) return
        val good = botRoll(roundID, correct)
        if (!bonus) {
            val t = helps.indices.firstOrNull { helps[it] && !applied.contains(it) }
            if (t != null) { tapClue(t); return }
        }
        if (good) { lift(leoID); return }
        val open = helmets.filter { it.id != leoID && (bonus || !cellOut(LCCell(LCWho.leo, it.id))) }
        lift(open.botPick()?.id ?: leoID)
    }

    /** The tablets (and any spoken help) have been said: a child could choose now. */
    private var spokenFor = -1
    override val botReady: Boolean get() = stage != HLStage.guess || bonus || spokenFor == roundID
}

// MARK: - Leo

/** Leo the lion cub, drawn from shapes (s × s points): mane, round face, big eyes, body and tail. */
private fun DrawScope.drawLeoCub(s: Float, happy: Boolean, armDeg: Float) {
    val tail = Path().apply {
        moveTo(s * 0.62f, s * 0.9f)
        cubicTo(s * 0.9f, s * 0.95f, s * 0.98f, s * 0.75f, s * 0.95f, s * 0.55f)
    }
    drawPath(tail, colorHex(0xd99a3c), style = Stroke(s * 0.05f, cap = StrokeCap.Round))
    drawCircle(colorHex(0x9c5a1e), s * 0.055f, Offset(s * 0.95f, s * 0.53f))
    colOval(Offset(s * 0.5f, s * 0.82f), s * 0.46f, s * 0.36f, colorHex(0xe9b04f))
    colOval(Offset(s * 0.5f, s * 0.84f), s * 0.24f, s * 0.22f, colorHex(0xf6d9a0))
    colOval(Offset(s * 0.37f, s * 0.97f), s * 0.16f, s * 0.1f, colorHex(0xe9b04f))
    colOval(Offset(s * 0.63f, s * 0.97f), s * 0.16f, s * 0.1f, colorHex(0xe9b04f))
    // Waving arm (turned about its bottom).
    rotate(armDeg, Offset(s * 0.3f, s * 0.68f + s * 0.13f)) {
        colCapsule(Offset(s * 0.3f, s * 0.68f), s * 0.1f, s * 0.26f, colorHex(0xe9b04f))
    }
    for (i in 0 until 12) {
        val a = i / 12.0 * 2 * PI
        drawCircle(colorHex(if (i % 2 == 0) 0xb8641f else 0xc97a2a), s * 0.12f,
            Offset(s * 0.5f + cos(a).toFloat() * s * 0.24f, s * 0.38f + sin(a).toFloat() * s * 0.24f))
    }
    drawCircle(colorHex(0xe9b04f), s * 0.07f, Offset(s * 0.33f, s * 0.2f))
    drawCircle(colorHex(0xe9b04f), s * 0.07f, Offset(s * 0.67f, s * 0.2f))
    drawCircle(colorHex(0xf3a0a0), s * 0.03f, Offset(s * 0.33f, s * 0.2f))
    drawCircle(colorHex(0xf3a0a0), s * 0.03f, Offset(s * 0.67f, s * 0.2f))
    drawCircle(colorHex(0xf0c060), s * 0.22f, Offset(s * 0.5f, s * 0.4f))
    for (x in listOf(0.41f, 0.59f)) {
        colOval(Offset(s * x, s * 0.36f), s * 0.07f, s * 0.09f, colorHex(0x2a1a10))
        drawCircle(Color.White, s * 0.0125f, Offset(s * x + s * 0.01f, s * 0.36f - s * 0.018f))
    }
    drawCircle(colorHex(0xf08a6a).opacity(0.5f), s * 0.035f, Offset(s * 0.35f, s * 0.45f))
    drawCircle(colorHex(0xf08a6a).opacity(0.5f), s * 0.035f, Offset(s * 0.65f, s * 0.45f))
    colOval(Offset(s * 0.5f, s * 0.47f), s * 0.2f, s * 0.13f, colorHex(0xfbe6bc))
    colOval(Offset(s * 0.5f, s * 0.43f), s * 0.08f, s * 0.05f, colorHex(0x6a3a22))
    if (happy) colOval(Offset(s * 0.5f, s * 0.5f), s * 0.08f, s * 0.06f, colorHex(0x8a2a2a))
    else colCapsule(Offset(s * 0.5f, s * 0.5f), s * 0.06f, s * 0.015f, colorHex(0x6a3a22))
}

@Composable
private fun HLLeoCub(s: Float, wave: Boolean, modifier: Modifier = Modifier) {
    val w = colBreath(wave, 0.4)
    PtCanvas(modifier.size(s.dp)) { drawLeoCub(s, true, if (wave) 120f + 30f * w.value else 120f) }
}

/** Mus the mouse (Leo's hide-and-seek partner from Mosaic Mender): grey, big pink ears, long tail. */
private fun DrawScope.drawMouse(s: Float) {
    val tail = Path().apply {
        moveTo(s * 0.2f, s * 0.78f)
        cubicTo(s * 0.0f, s * 0.9f, -s * 0.04f, s * 0.6f, s * 0.02f, s * 0.5f)
    }
    drawPath(tail, colorHex(0xd99aa0), style = Stroke(s * 0.04f, cap = StrokeCap.Round))
    colOval(Offset(s * 0.46f, s * 0.74f), s * 0.56f, s * 0.44f, colorHex(0x9a929e))
    colOval(Offset(s * 0.5f, s * 0.78f), s * 0.26f, s * 0.24f, colorHex(0xc8c0cc))
    drawCircle(colorHex(0xb0a8b4), s * 0.12f, Offset(s * 0.3f, s * 0.24f))
    drawCircle(colorHex(0xb0a8b4), s * 0.12f, Offset(s * 0.7f, s * 0.24f))
    drawCircle(colorHex(0xf3a8b0), s * 0.07f, Offset(s * 0.3f, s * 0.24f))
    drawCircle(colorHex(0xf3a8b0), s * 0.07f, Offset(s * 0.7f, s * 0.24f))
    colOval(Offset(s * 0.5f, s * 0.42f), s * 0.4f, s * 0.36f, colorHex(0x9a929e))
    for (x in listOf(0.42f, 0.58f)) {
        drawCircle(colorHex(0x2a1a20), s * 0.035f, Offset(s * x, s * 0.4f))
        drawCircle(Color.White, s * 0.011f, Offset(s * x + s * 0.012f, s * 0.4f - s * 0.014f))
    }
    drawCircle(colorHex(0xf08a9a), s * 0.035f, Offset(s * 0.5f, s * 0.5f))
    for (side in listOf(-1f, 1f)) colCapsule(Offset(s * (0.5f + side * 0.13f), s * 0.52f), s * 0.16f, s * 0.012f, colorHex(0x5a525e), side * 8)
}

// MARK: - Helmet

private fun hlCrestPath(r: Rect) = Path().apply {
    moveTo(r.left, r.bottom)
    quadraticTo(r.center.x, r.top - r.height * 0.6f, r.right, r.bottom)
    close()
}

private fun hlDomePath(r: Rect) = Path().apply {
    moveTo(r.left, r.bottom)
    cubicTo(r.left, r.top + r.height * 0.3f, r.left + r.width * 0.2f, r.top, r.center.x, r.top)
    cubicTo(r.right - r.width * 0.2f, r.top, r.right, r.top + r.height * 0.3f, r.right, r.bottom)
    close()
}

private fun rectAt(cx: Float, cy: Float, w: Float, h: Float) = Rect(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2)

/** A bronze gladiator helmet (galea): coloured crest, dome with a badge, eye grille, brim. */
@Composable
private fun HLHelmetView(s: Float, crest: LCColour = LCColour.red, emblem: LCEmblem? = null, glow: Boolean = false, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    PtCanvas(modifier.size(s.dp)) {
        val crestR = rectAt(s * 0.5f, s * 0.14f, s * 0.74f, s * 0.32f)
        val domeR = rectAt(s * 0.5f, s * 0.6f, s * 0.86f, s * 0.74f)
        val brimR = rectAt(s * 0.5f, s * 0.95f, s, s * 0.1f)
        val crestP = hlCrestPath(crestR)
        val domeP = hlDomePath(domeR)
        val brimP = colCapsulePath(brimR.center, brimR.width, brimR.height)
        if (glow) for (p in listOf(crestP, domeP, brimP)) colShadow(p, colorHex(Lu.gold), 12f)
        // Crest: colour + its pattern, so the crests part without seeing hue.
        drawPath(crestP, Brush.verticalGradient(listOf(colorHex(crest.hex), colorHex(crest.shade)), crestR.top, crestR.bottom))
        colPattern(crestP, crestR, crest.pattern, crest.patternInk, max(4f, s * 0.1f))
        if (crest.pattern == SwatchPattern.plain) {
            for (i in 0 until 6) colCapsule(Offset(s * (0.24f + 0.1f * i), s * 0.17f), s * 0.02f, s * 0.14f, colorHex(crest.shade).opacity(0.6f))
        }
        drawPath(domeP, Brush.linearGradient(listOf(colorHex(0xf2d38a), colorHex(0xc9973e), colorHex(0x8a5e22)), domeR.topLeft, domeR.bottomRight))
        if (emblem != null) {
            val c = Offset(s * 0.5f, s * 0.39f)
            drawCircle(colorHex(0xfaf0d2), s * 0.15f, c)
            drawCircle(colorHex(0x8a5e22), s * 0.15f, c, style = Stroke(max(1.5f, s * 0.025f)))
            drawTextPt(measurer, emblem.emoji, sysFont(s * 0.19f), Offset(s * 0.5f, s * 0.395f))
        }
        val gr = rectAt(s * 0.5f, s * 0.68f, s * 0.42f, s * 0.22f)
        drawRoundRect(colorHex(0x3a2a1a), gr.topLeft, gr.size, CornerRadius(s * 0.06f))
        for (i in 0 until 4) {
            val r = rectAt(s * (0.38f + 0.08f * i), s * 0.68f, s * 0.025f, s * 0.22f)
            drawRect(colorHex(0xc9973e), r.topLeft, r.size)
        }
        rectAt(s * 0.5f, s * 0.68f, s * 0.42f, s * 0.025f).let { drawRect(colorHex(0xc9973e), it.topLeft, it.size) }
        drawPath(brimP, Brush.verticalGradient(listOf(colorHex(0xe0b860), colorHex(0x8a5e22)), brimR.top, brimR.bottom))
        rotate(25f, Offset(s * 0.23f, s * 0.55f)) { colOval(Offset(s * 0.23f, s * 0.55f), s * 0.09f, s * 0.2f, Color.White.opacity(0.3f)) }
        for (i in 0 until 5) drawCircle(colorHex(0xfbe3a0), s * 0.02f, Offset(s * (0.2f + 0.15f * i), s * 0.86f))
    }
}

/** A big ✗ — red when a tablet made it, chalk-white when the child did. */
@Composable
private fun HLCross(size: Float, chalk: Boolean = false, modifier: Modifier = Modifier) {
    val c = colorHex(if (chalk) 0xf6ecd4 else 0xd2322a)
    PtCanvas(modifier.size(size.dp).graphicsLayer { alpha = if (chalk) 0.85f else 0.9f }) {
        val m = Offset(size / 2, size / 2)
        for (deg in listOf(45f, -45f)) rotate(deg, m) { colShadow(colCapsulePath(m, size * 0.13f, size), Color.Black.opacity(0.5f), 2f, 0f, 1f) }
        for (deg in listOf(45f, -45f)) colCapsule(m, size * 0.13f, size, c, deg)
    }
}

// MARK: - Clue tablets

/** The picture-and-word line of a tablet: "NOT 🔴", "next to 🦅", "🔴 OR 🦅", "🐭 is left of ⭐"… */
@Composable
private fun LCClueLine(clue: LCClue, two: Boolean, size: Float) {
    val ink = colorHex(Lu.inkDark)
    @Composable fun word(s: String) = LuText(s, luFont(size * 0.7f, Heavy), ink, maxLines = 1)
    @Composable fun emoji(s: String) = LuText(s, sysFont(size), maxLines = 1)
    Row(Modifier.fixedSize(), horizontalArrangement = Arrangement.spacedBy((size * 0.22f).dp), verticalAlignment = Alignment.CenterVertically) {
        if (two) {
            LuText(if (clue.who == LCWho.leo) "🦁" else "🐭", sysFont(size * 1.05f), maxLines = 1)
            LuText("is", luFont(size * 0.72f, Heavy), ink.opacity(0.7f), maxLines = 1)
        }
        clue.terms.forEachIndexed { i, t ->
            if (i > 0) LuText(if (clue.isOr) "OR" else "AND", luFont(size * 0.66f, FontWeight.Black), colorHex(0x9a6a10), maxLines = 1)
            Row(horizontalArrangement = Arrangement.spacedBy((size * 0.16f).dp), verticalAlignment = Alignment.CenterVertically) {
                if (t.not) {
                    LuText("NOT", luFont(size * 0.56f, FontWeight.Black).tracking(0.5f), Color.White, maxLines = 1,
                        modifier = Modifier.drawBehind { drawRoundRect(colorHex(0xb02a22), cornerRadius = CornerRadius(size.toFloat() * 99)) }
                            .padding(horizontal = (size * 0.18f).dp, vertical = (size * 0.06f).dp))
                }
                when (val a = t.atom) {
                    is LCAtom.colour -> Row(horizontalArrangement = Arrangement.spacedBy((size * 0.1f).dp), verticalAlignment = Alignment.CenterVertically) {
                        HLHelmetView(size * 1.35f, crest = a.c)
                        word(a.c.word)
                    }
                    is LCAtom.emblem -> emoji(a.e.emoji)
                    is LCAtom.next -> Row(horizontalArrangement = Arrangement.spacedBy((size * 0.14f).dp), verticalAlignment = Alignment.CenterVertically) { word("next to"); emoji(a.e.emoji) }
                    is LCAtom.left -> Row(horizontalArrangement = Arrangement.spacedBy((size * 0.14f).dp), verticalAlignment = Alignment.CenterVertically) { word("left of"); emoji(a.e.emoji) }
                    is LCAtom.right -> Row(horizontalArrangement = Arrangement.spacedBy((size * 0.14f).dp), verticalAlignment = Alignment.CenterVertically) { word("right of"); emoji(a.e.emoji) }
                    LCAtom.end -> word("on an end")
                    LCAtom.nextMus -> Row(horizontalArrangement = Arrangement.spacedBy((size * 0.14f).dp), verticalAlignment = Alignment.CenterVertically) { word("next to"); emoji("🐭") }
                    LCAtom.leftOfMus -> Row(horizontalArrangement = Arrangement.spacedBy((size * 0.14f).dp), verticalAlignment = Alignment.CenterVertically) { word("left of"); emoji("🐭") }
                    LCAtom.rightOfMus -> Row(horizontalArrangement = Arrangement.spacedBy((size * 0.14f).dp), verticalAlignment = Alignment.CenterVertically) { word("right of"); emoji("🐭") }
                }
            }
        }
    }
}

/** A white ✓ on a mint disc (SF `checkmark.circle.fill` in palette white + mint). */
@Composable
internal fun ColCheckBadge(size: Float, modifier: Modifier = Modifier, disc: Int = Lu.mint) {
    PtCanvas(modifier.size(size.dp)) {
        drawCircle(colorHex(disc), size * 0.48f, Offset(size / 2, size / 2))
        val p = Path().apply {
            moveTo(size * 0.29f, size * 0.52f); lineTo(size * 0.44f, size * 0.67f); lineTo(size * 0.72f, size * 0.35f)
        }
        drawPath(p, Color.White, style = Stroke(size * 0.11f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    }
}

/** A marble clue tablet with its numeral. Tapped → reads aloud (and, while helping, crosses out). */
@Composable
private fun LCTablet(
    index: Int, clue: LCClue, two: Boolean, size: Float, width: Float,
    used: Boolean, lit: Boolean, blamed: Boolean, invite: Boolean, lie: Boolean, hint: String?,
    modifier: Modifier = Modifier,
) {
    val breathe = colBreath(invite, 0.8)
    val litA by animateFloatAsState(if (lit || blamed) 1f else 0f, if (lit || blamed) easeOut(0.15) else easeIn(0.3), label = "lit")
    val sc by animateFloatAsState(if (lit) 1.04f else 1f, if (lit) easeOut(0.15) else easeIn(0.3), label = "litScale")
    val glowColor = colorHex(if (blamed) Lu.coral else Lu.gold)
    Box(modifier.graphicsLayer { scaleX = sc; scaleY = sc }) {
        Row(
            Modifier
                .width(width.dp)
                .dropShadow(RoundedCornerShape(12.dp), Color.Black.opacity(0.35f), 5.dp, y = 3.dp)
                .drawBehind {
                    val k = density
                    val r = CornerRadius(12 * k)
                    drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xf4ecda), colorHex(0xd9ccb0))), cornerRadius = r)
                    drawRoundRect(colorHex(0x8a6a3a).opacity(0.6f), cornerRadius = r, style = Stroke(2 * k))
                }
                .drawWithContent {
                    drawContent()
                    val a = max(litA, if (invite) 0.85f * breathe.value else 0f)
                    if (a > 0f) {
                        val k = density
                        val p = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(Rect(Offset.Zero, this@drawWithContent.size), CornerRadius(12 * k))) }
                        drawContext.canvas.saveLayer(Rect(-40f * k, -40f * k, this.size.width + 40 * k, this.size.height + 40 * k),
                            androidx.compose.ui.graphics.Paint().apply { alpha = a })
                        colShadow(p, glowColor, 8 * k, stroke = 4 * k)
                        drawPath(p, glowColor, style = Stroke(4 * k))
                        drawContext.canvas.restore()
                    }
                }
                .padding(horizontal = 10.dp, vertical = (size * 0.3f).dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size((size * 1.35f).dp).drawBehind {
                drawCircle(colorHex(Lu.gold))
                drawCircle(colorHex(0x9a6a10), style = Stroke(1.5f * density))
            }, contentAlignment = Alignment.Center) {
                LuText(lcRoman[index], luSerif(size * 0.62f, FontWeight.Black), colorHex(Lu.inkDark), maxLines = 1)
            }
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                LCClueLine(clue, two, size)
                if (hint != null) {
                    LuText(hint, luFont(max(11f, size * 0.5f), FontWeight.SemiBold), colorHex(Lu.inkDark).opacity(0.7f),
                        maxLines = 1, minimumScaleFactor = 0.7f)
                }
            }
            Spacer(Modifier.weight(1f))
            Box(Modifier.width((size * 0.9f).dp), contentAlignment = Alignment.Center) {
                Symbol("speaker.wave.2.fill", size * 0.5f, colorHex(Lu.inkDark).opacity(0.35f), weight = FontWeight.Bold)
            }
        }
        AnimatedVisibility(used, Modifier.align(Alignment.TopEnd).offset(6.dp, (-6).dp),
            enter = scaleIn(swiftSpring(0.35, 0.6)), exit = scaleOut(swiftSpring(0.35, 0.6))) {
            ColCheckBadge(20f)
        }
        AnimatedVisibility(lie, Modifier.align(Alignment.CenterEnd).padding(end = 6.dp),
            enter = scaleIn(swiftSpring(0.35, 0.6), 2f) + fadeIn(swiftSpring(0.35, 0.6)), exit = fadeOut()) {
            LuText("LIE!", luSerif(size * 0.95f, FontWeight.Black).tracking(2f), colorHex(0xd2322a), maxLines = 1,
                modifier = Modifier.graphicsLayer { rotationZ = -10f }
                    .drawWithContent {
                        drawContent()
                        val k = density
                        drawRoundRect(colorHex(0xd2322a), Offset(1.5f * k, 1.5f * k), Size(this.size.width - 3 * k, this.size.height - 3 * k),
                            CornerRadius(6 * k), style = Stroke(3 * k))
                    }
                    .padding(horizontal = 10.dp, vertical = 2.dp))
        }
    }
}

// MARK: - Scene

/** Backstage at the Colosseum: a striped awning, warm lamplight, and a wooden stage. */
@Composable
private fun HLBackdrop() {
    // The awning hangs from the top of the play area (under the HUD), not from the screen's edge,
    // so the question below it clears its scallops on any phone.
    val dens = androidx.compose.ui.platform.LocalDensity.current
    val top = ludusSafeInsets.getTop(dens) / dens.density
    PtCanvas(Modifier.fillMaxSize()) { sz ->
        val w = sz.width
        val h = sz.height
        drawRect(Brush.verticalGradient(listOf(colorHex(0x3a1a2a), colorHex(0x5a2a2a), colorHex(0x2a1418)), 0f, h))
        val c = Offset(w * 0.5f, h * 0.62f)
        drawRect(Brush.radialGradient(0f to colorHex(0xffc070).opacity(0.35f), 10f / (w * 0.9f) to colorHex(0xffc070).opacity(0.35f),
            1f to Color.Transparent, center = c, radius = w * 0.9f))
        // Stone arches at the back: four, w·0.06 apart, centred at y = h·0.42.
        val aw = w * 0.18f
        val ah = h * 0.26f
        val total = 4 * aw + 3 * w * 0.06f
        for (i in 0 until 4) {
            val x0 = w / 2 - total / 2 + i * (aw + w * 0.06f)
            val y0 = h * 0.42f - ah / 2
            val p = Path().apply {
                moveTo(x0, y0 + ah)
                lineTo(x0, y0 + aw / 2)
                arcTo(Rect(x0, y0, x0 + aw, y0 + aw), 180f, 180f, false)
                lineTo(x0 + aw, y0 + ah)
                close()
            }
            drawPath(p, colorHex(0x1a0c12).opacity(0.55f))
        }
        // Awning: red/cream scallops (with their soft shadow).
        val sw = w / 9
        val shH = top + 43f
        val scallops = (0 until 9).map { i ->
            val x0 = i * sw
            Path().apply {
                moveTo(x0, 0f); lineTo(x0 + sw, 0f); lineTo(x0 + sw, shH * 0.7f)
                quadraticTo(x0 + sw / 2, shH * 1.25f, x0, shH * 0.7f); close()
            }
        }
        for (p in scallops) colShadow(p, Color.Black.opacity(0.35f), 6f, 0f, 4f)
        scallops.forEachIndexed { i, p -> drawPath(p, colorHex(if (i % 2 == 0) 0xc0392b else 0xf3e3c3)) }
        // Stage floor
        val floorH = h * 0.36f
        drawRect(colorHex(0x6a3e22), Offset(0f, h - floorH - 10), Size(w, 10f))
        drawRect(Brush.verticalGradient(listOf(colorHex(0xa8703e), colorHex(0x7a4a26)), h - floorH, h), Offset(0f, h - floorH), Size(w, floorH))
        // Seven 2-pt seams, w/7 apart, centred as an HStack.
        val seamsW = 7 * 2f + 6 * (w / 7)
        for (i in 0 until 7) drawRect(Color.Black.opacity(0.12f), Offset(w / 2 - seamsW / 2 + i * (2 + w / 7), h - floorH), Size(2f, floorH))
    }
}

// MARK: - View

@Composable
fun WhereLeoView(onClose: () -> Unit) {
    val model = remember { LeoCluesModel() }
    ArcadeShell(
        model,
        GameID.whereLeo.spec ?: GameSpec("Leo's Clues", "", "", GameID.whereLeo),
        accent = Lu.tangerine,
        onClose = onClose,
        backdrop = { HLBackdrop() },
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) { LCStage(model, maxWidth.value, maxHeight.value) }
    }
    LaunchedEffect(Unit) { if (LudusDebug.has("LUDUS_SELFCHECK")) Thread { LudusDice.quietly { lcSelfCheck() } }.start() }
    DisposableEffect(Unit) { onDispose { } }
}

@Composable
private fun LCStage(model: LeoCluesModel, w: Float, h: Float) {
    key(model.roundID) {
        val n = max(1, model.count)
        val slotW = (w - 8) / n
        val hs = min(if (model.count <= 3) 150f else 118f, slotW * 0.9f)
        val floorY = min(h * 0.72f, h - if (model.puzzle.two) 150f else 118f)
        fun slotX(slot: Int) = 4 + slotW * (slot + 0.5f)
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HUDSpace(58f)
                LCHeader(model)
                if (!model.bonus) LCTablets(model, w)
            }
            model.helmets.forEach { hh -> key(hh.id) { LCHelmetSlot(model, hh, hs, h, floorY, slotX(hh.slot)) } }
            if (!model.bonus && model.stage == HLStage.guess) {
                val rows = if (model.puzzle.two) listOf(LCWho.leo, LCWho.mus) else listOf(LCWho.leo)
                val chip = min(38f, slotW * 0.5f)
                for (who in rows) {
                    val y = floorY + 12 + chip / 2 + who.ordinal * (chip + 8)
                    for (hIdx in 0 until model.count) LCPebble(model, LCCell(who, hIdx), chip, Modifier.position(slotX(hIdx), y))
                }
            }
            LCFooter(model, w, h, floorY, ::slotX)
        }
    }
}

@Composable
private fun LCHeader(model: LeoCluesModel) {
    val text = if (model.bonus) {
        when (model.stage) {
            HLStage.show -> "Bonus! Say hi to Leo 👋"
            HLStage.cover, HLStage.shuffle -> "Keep your eyes on Leo… 👀"
            HLStage.guess -> "Where's Leo? Tap his helmet!"
            HLStage.reveal -> if (model.right) "You found him! 🎉" else "Leo was here!"
        }
    } else if (model.stage == HLStage.reveal) model.revealLine
    else if (model.puzzle.liar != null) "One tablet LIES! Where's Leo?"
    else if (model.puzzle.two) "🦁 Leo and 🐭 Mus: different helmets!"
    else "Leo's helmet is…"
    Box(Modifier.padding(horizontal = 14.dp)
        .dropShadow(RoundedCornerShape(50), Color.Black.opacity(0.5f), 4.dp)
        .drawBehind { drawRoundRect(Color.Black.opacity(0.4f), cornerRadius = CornerRadius(size.height / 2)) }
        .padding(horizontal = 16.dp, vertical = 8.dp)) {
        LuText(text, luSerif(if (model.stage == HLStage.reveal) 19f else 22f, FontWeight.Black), colorHex(Lu.ink),
            maxLines = 2, minimumScaleFactor = 0.7f, align = TextAlign.Center)
    }
}

@Composable
private fun LCTablets(model: LeoCluesModel, w: Float) {
    val clues = model.puzzle.clues
    // A lone tablet for the youngest is big; a stack of four stays compact.
    val sz = if (clues.size == 1) (if (model.count <= 2) 34f else 28f) else (if (clues.size >= 4) 21f else 23f)
    val tw = min(w - 28, 380f)
    Column(verticalArrangement = Arrangement.spacedBy((if (clues.size >= 4) 7 else 9).dp), horizontalAlignment = Alignment.CenterHorizontally) {
        clues.forEachIndexed { i, c ->
            LCTablet(i, c, model.puzzle.two, sz, tw,
                used = model.applied.contains(i),
                lit = model.pulse == i,
                blamed = model.stage == HLStage.reveal && !model.right && model.blamed.contains(i),
                invite = model.stage == HLStage.guess && model.d < 2.5 && i in model.helps.indices && model.helps[i] && !model.applied.contains(i),
                lie = model.stage == HLStage.reveal && model.puzzle.liar == i,
                hint = if (model.showHints) c.hint else null,
                modifier = Modifier.testTag("leo.tablet.$i").semantics { contentDescription = "Tablet ${i + 1}: ${c.spoken}" }
                    .tap("Tablet ${i + 1}") { model.tapClue(i) })
        }
    }
}

@Composable
private fun LCHelmetSlot(model: LeoCluesModel, hh: HLHelmet, hs: Float, h: Float, floorY: Float, x: Float) {
    val up = model.lifted.contains(hh.id)
    val isLeo = hh.id == model.leoID
    val isMus = hh.id == model.musID
    val L = model.puzzle.layout
    val crest = if (model.bonus) LCColour.red else L.colours.getOrElse(hh.id) { LCColour.red }
    val emblem = if (model.bonus) null else L.emblems.getOrNull(hh.id)
    val cell = LCCell(LCWho.leo, hh.id)
    val tags = model.marks[cell] ?: emptyList()
    val lie = model.puzzle.liar != null
    val out = !model.puzzle.two && (model.cellOut(cell) || model.chalk.contains(cell))
    val dropped = model.dropped.contains(hh.id)
    val upT by animateFloatAsState(if (up) 1f else 0f, swiftSpring(0.3, 0.55), label = "lift")
    val dropT by animateFloatAsState(if (dropped) 1f else 0f, swiftSpring(0.32, 0.58), label = "drop")
    val ax by animateFloatAsState(x, easeInOut(model.swapDur), label = "slot")
    val hopTarget = model.hop[hh.id] ?: 0f
    val hopV by animateFloatAsState(hopTarget, if (hopTarget != 0f) easeOut(model.swapDur / 2) else easeIn(model.swapDur / 2), label = "hop")
    val outA by animateFloatAsState(if (out && !up) 0.72f else 1f, swiftSpring(0.3, 0.6), label = "out")
    val happyBig by animateFloatAsState(if (model.stage == HLStage.reveal && model.right) 1.15f else 1f, swiftSpring(0.3, 0.55), label = "leoBig")
    val verdict = if (model.stage != HLStage.reveal || !up) null
    else if (isLeo) AnswerVerdict.right else if (hh.id == model.picked && !isMus) AnswerVerdict.wrong else null
    val label = if (model.bonus) "Helmet ${hh.slot + 1}"
    else "Helmet ${hh.slot + 1}: ${crest.word} crest" + (emblem?.let { ", ${it.word} badge" } ?: "") + (if (out && !up) ", crossed out" else "")

    Box(
        Modifier
            .zIndex(if (hopTarget < 0) 2f else 1f)
            .position(ax, floorY - hs / 2 + hopV)
            .graphicsLayer { translationY = (1 - dropT) * (-h * 0.6f) * density }
            .size(hs.dp)
            .drawBehind {
                // The helmet's shadow on the boards.
                val k = density
                colOval(Offset(size.width / 2, size.height - hs * 0.07f * k + hs * 0.05f * k), hs * 0.9f * k, hs * 0.14f * k, Color.Black.opacity(0.3f))
            }
            .answerMark(verdict, max(24f, hs * 0.26f).dp, inset = 2.dp)
            .testTag("leo.helmet.${hh.slot}")
            .semantics { contentDescription = label }
            .tap(label) { model.lift(hh.id) },
        contentAlignment = Alignment.Center,
    ) {
        // What's underneath
        Box(Modifier.size(hs.dp).graphicsLayer { translationY = -hs * 0.02f * density; alpha = upT.coerceIn(0f, 1f) }, contentAlignment = Alignment.Center) {
            if (isLeo) {
                HLLeoCub(hs * 0.9f, wave = model.stage == HLStage.show || (model.stage == HLStage.reveal && model.right),
                    modifier = Modifier.graphicsLayer { scaleX = happyBig; scaleY = happyBig; transformOrigin = TransformOrigin(0.5f, 1f) })
            } else if (isMus) {
                PtCanvas(Modifier.offset(y = (hs * 0.08f).dp).size((hs * 0.72f).dp)) { drawMouse(hs * 0.72f) }
            } else {
                LuText(hh.junk, sysFont(hs * 0.5f), maxLines = 1)
            }
        }
        // The helmet (lifted: up and tipped about where it sat).
        Box(Modifier.size(hs.dp)
            .fadeLayer((hs * 0.3f).dp) { rotationZ = -8f * upT; alpha = outA }
            .graphicsLayer { translationY = -hs * 1.05f * upT * density }) {
            HLHelmetView(hs, crest, emblem, glow = model.stage == HLStage.reveal && isLeo && !model.right && up)
            AnimatedVisibility(out && !up, Modifier.align(Alignment.Center).offset(y = (hs * 0.08f).dp),
                enter = scaleIn(swiftSpring(0.3, 0.6), 1.6f) + fadeIn(swiftSpring(0.3, 0.6)),
                exit = scaleOut(swiftSpring(0.3, 0.6), 1.6f) + fadeOut(swiftSpring(0.3, 0.6))) {
                HLCross(hs * 0.78f, chalk = tags.size < (if (lie) 2 else 1))
            }
            AnimatedVisibility(!model.puzzle.two && tags.isNotEmpty() && !up,
                Modifier.align(Alignment.TopEnd).offset(4.dp, (hs * 0.12f).dp),
                enter = scaleIn(swiftSpring(0.3, 0.6)) + fadeIn(swiftSpring(0.3, 0.6)),
                exit = scaleOut(swiftSpring(0.3, 0.6)) + fadeOut(swiftSpring(0.3, 0.6))) {
                val last = remember { mutableStateOf(tags) }
                if (tags.isNotEmpty()) last.value = tags
                LCTagBadge(last.value, lie)
            }
        }
    }
}

/** The numerals of the tablets that crossed this helmet (one ✗ each in a lie puzzle). */
@Composable
private fun LCTagBadge(tags: List<Int>, lie: Boolean) {
    Row(
        Modifier.fixedSize()
            .drawBehind {
                val k = density
                drawRoundRect(colorHex(0xb02a22), cornerRadius = CornerRadius(size.height / 2))
                drawRoundRect(Color.White.opacity(0.7f), Offset(0.5f * k, 0.5f * k), Size(size.width - k, size.height - k),
                    CornerRadius(size.height / 2), style = Stroke(1 * k))
            }
            .padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (lie) LuText(colX("✗"), luFont(13f, FontWeight.Black), Color.White, maxLines = 1)
        LuText(tags.joinToString(if (lie) " ✕ " else " ") { lcRoman[it] }, luSerif(13f, FontWeight.Black), Color.White, maxLines = 1)
    }
}

@Composable
private fun LCPebble(model: LeoCluesModel, c: LCCell, size: Float, modifier: Modifier) {
    val auto = model.puzzle.two && model.cellOut(c)
    val mine = model.chalk.contains(c)
    Box(
        modifier.size(size.dp)
            .drawBehind {
                drawCircle(Color.Black.opacity(0.45f))
                drawCircle(colorHex(Lu.ink).opacity(0.5f), radius = this.size.minDimension / 2 - 0.75f * density, style = Stroke(1.5f * density))
            }
            .testTag("leo.pebble.${c.who.name}.${c.h}")
            .semantics {
                contentDescription = "${if (c.who == LCWho.leo) "Leo" else "Mus"} not under helmet ${c.h + 1}"
                stateDescription = if (auto || mine) "Crossed out" else "Open"
            }
            .tap { if (!auto) model.toggleChalk(c) },
        contentAlignment = Alignment.Center,
    ) {
        if (model.puzzle.two) {
            LuText(if (c.who == LCWho.leo) "🦁" else "🐭", sysFont(size * 0.55f), maxLines = 1,
                modifier = Modifier.graphicsLayer { alpha = if (auto || mine) 0.4f else 1f })
        } else if (!mine) {
            LuText(colX("✗"), luFont(size * 0.5f, FontWeight.Black), colorHex(Lu.ink).opacity(0.75f), maxLines = 1)
        }
        AnimatedVisibility(auto || mine, enter = fadeIn(swiftSpring(0.25, 0.6)), exit = fadeOut(swiftSpring(0.25, 0.6))) {
            HLCross(size * 0.72f, chalk = !auto)
        }
    }
}

@Composable
private fun LCFooter(model: LeoCluesModel, w: Float, h: Float, floorY: Float, slotX: (Int) -> Float) {
    val y = h - 22
    if (model.bonus) {
        val p = model.picked
        val hh = model.helmets.firstOrNull { it.id == p }
        LCBubble(model.stage == HLStage.reveal && hh != null && !model.right, "Not Leo — ${hh?.junk ?: ""}!", false, Modifier.position(w / 2, y))
    } else if (model.stage == HLStage.guess) {
        val text = when {
            model.puzzle.liar != null && model.anyHelp -> "Tap each tablet. Two ✗ on a helmet = not Leo."
            model.puzzle.two -> if (model.anyHelp) "Tap tablets (again as ✗s pile up), then lift Leo." else "✗ = can't be there · tap a helmet to lift it"
            model.anyHelp -> "Tap a tablet to cross out the helmets Leo isn't under."
            else -> "Tap ✗ to cross out · tap a helmet to lift it"
        }
        Box(Modifier.position(w / 2, y).widthIn(max = (w - 20).dp)
            .drawBehind { drawRoundRect(Color.Black.opacity(0.35f), cornerRadius = CornerRadius(size.height / 2)) }
            .padding(horizontal = 12.dp, vertical = 5.dp)) {
            LuText(colX(text), luFont(15f, Heavy), colorHex(Lu.ink).opacity(0.9f), maxLines = 1, minimumScaleFactor = 0.7f)
        }
    }
    if (!model.bonus) {
        LCBubble(model.stage == HLStage.reveal && model.right, "rawr! 🎉", true, Modifier.position(w / 2, floorY + 46))
        val p = model.picked
        val hh = model.helmets.firstOrNull { it.id == p }
        val showNot = model.stage == HLStage.reveal && !model.right && p != null && p != model.musID && hh != null
        val bx = if (hh != null) min(max(slotX(hh.slot), 90f), w - 90) else w / 2
        LCBubble(showNot, "Not Leo — ${hh?.junk ?: ""}!", false, Modifier.position(bx, floorY + 46))
    }
}

@Composable
private fun LCBubble(visible: Boolean, s: String, gold: Boolean, modifier: Modifier) {
    AnimatedVisibility(visible, modifier, enter = scaleIn(swiftSpring(0.35, 0.7)) + fadeIn(swiftSpring(0.35, 0.7)),
        exit = scaleOut(swiftSpring(0.35, 0.7)) + fadeOut(swiftSpring(0.35, 0.7))) {
        val last = remember { mutableStateOf(s) }
        if (visible) last.value = s
        LuText(last.value, luFont(20f, Heavy), colorHex(if (gold) Lu.gold else Lu.ink), maxLines = 1,
            modifier = Modifier.fixedSize().drawBehind { drawRoundRect(Color.Black.opacity(0.45f), cornerRadius = CornerRadius(size.height / 2)) }
                .padding(horizontal = 12.dp, vertical = 6.dp))
    }
}
