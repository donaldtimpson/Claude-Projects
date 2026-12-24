package com.timpsonlyceum.ludus.games.vesuvius

import com.timpsonlyceum.ludus.core.ludusSafeInsets
import com.timpsonlyceum.ludus.core.botPick
import com.timpsonlyceum.ludus.core.diceShuffled
import com.timpsonlyceum.ludus.core.dicePick
import com.timpsonlyceum.ludus.core.LudusDice
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.AnswerMark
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
import com.timpsonlyceum.ludus.core.PtCanvas
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.SfxKind
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.easeIn
import com.timpsonlyceum.ludus.core.easeInOut
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.fixedSize
import com.timpsonlyceum.ludus.core.linear
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.luShade
import com.timpsonlyceum.ludus.core.mono
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.rounded
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.tap
import com.timpsonlyceum.ludus.kit.ArcadeLayout
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.LibrarySpeakerButton
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

// MARK: - Archimedes' Seesaw (VesuviusSeesawView.swift — Vesuvius · Science: forces & levers)
//
// A long oak beam balances on a stone pivot in a sunny garden below Vesuvius. Bronze weights sit on
// one side; drag the weight from the bench onto a peg so the beam BALANCES. Let go and the prop
// drops: balanced, it settles level (sparkles); wrong, it slams down on the heavy side — then the
// right weight slides onto the right peg and the beam rises level. weight × distance on one side =
// weight × distance on the other. Everything is tuned off `d` exactly as iOS (see the Swift header).

// MARK: Rounds

private data class SSWeight(val id: Int, val w: Int, val peg: Int = 0)   // peg: −n…−1 left, 1…n right (0 = bench)

private data class SSRound(
    val pegs: Int = 3,
    val fixed: List<SSWeight> = emptyList(),
    val bench: List<SSWeight> = emptyList(),
    val answerID: Int = 0,
    val answerPeg: Int = 1,
    /** Two-weight rounds: both bench weights go on; `answer2` is one placement that balances. */
    val needs: Int = 1,
    val answer2: Map<Int, Int> = emptyMap(),   // bench id → peg
) {
    val torque: Int get() = fixed.sumOf { it.w * it.peg }
}

private fun ri(a: Int, b: Int): Int = LudusDice.int(a..b)

/** A two-weight round: 1–2 fixed weights, two bench weights that must BOTH go on. */
private fun ssPairRound(n: Int, maxW: Int, base: Int): SSRound {
    for (tries in 0 until 600) {
        val fixed = ArrayList<SSWeight>()
        var id = base
        val count = ri(1, 2)
        val used = HashSet<Int>()
        for (k in 0 until count) {
            val p = (if (LudusDice.coin()) 1 else -1) * ri(1, n)
            if (used.contains(p)) continue
            used.add(p)
            fixed.add(SSWeight(id, ri(1, maxW), p)); id += 1
        }
        val t = fixed.sumOf { it.w * it.peg }
        if (t == 0) continue
        val wa = ri(1, maxW)
        val wb = ri(1, maxW)
        val pa = (if (LudusDice.coin()) 1 else -1) * ri(1, n)
        if (used.contains(pa)) continue
        val rest = -(t + wa * pa)
        if (rest == 0 || rest % wb != 0) continue
        val pb = rest / wb
        if (abs(pb) > n || pb == pa || used.contains(pb)) continue
        val a = SSWeight(id, wa)
        val b = SSWeight(id + 1, wb)
        return SSRound(n, fixed, listOf(a, b).diceShuffled(), answerID = a.id, answerPeg = pa, needs = 2, answer2 = mapOf(a.id to pa, b.id to pb))
    }
    return SSRound(n, listOf(SSWeight(base, 2, -2)), listOf(SSWeight(base + 1, 1), SSWeight(base + 2, 1)),
        answerID = base + 1, answerPeg = 1, needs = 2, answer2 = mapOf(base + 1 to 1, base + 2 to 3))
}

/** Builds a round with exactly one (bench weight, free peg) that balances the beam. */
private fun ssRound(n: Int, maxW: Int, kind: Int, benchCount: Int, base: Int): SSRound {
    for (tries in 0 until 400) {
        val wa = ri(1, maxW)
        val pa = ri(1, n)
        val need = wa * pa                     // torque the answer adds on the right
        val fixed = ArrayList<SSWeight>()
        var id = base
        fun put(w: Int, p: Int) { fixed.add(SSWeight(id, w, p)); id += 1 }
        // Ways to write t as w × p with w ≤ maxW, p ≤ n.
        fun splits(t: Int): List<Pair<Int, Int>> = (1..maxW).mapNotNull { w -> if (t % w == 0 && t / w >= 1 && t / w <= n) w to t / w else null }
        when (kind) {
            0 -> {
                // One weight on the left. Prefer a different shape from the answer when there is one.
                val s = splits(need)
                val other = s.filter { it.first != wa }
                val pick = (if (other.isEmpty() || (LudusDice.coin() && maxW <= 2)) s else other).dicePick() ?: continue
                put(pick.first, -pick.second)
            }
            1 -> {
                // Two weights on the left, on different pegs.
                if (need < 2) continue
                val t1 = LudusDice.int(1 until need)
                val a = splits(t1).dicePick() ?: continue
                val b = splits(need - t1).filter { it.second != a.second }.dicePick() ?: continue
                put(a.first, -a.second); put(b.first, -b.second)
            }
            else -> {
                // Weights on both sides: one on the right (not on the answer peg), the rest on the left.
                val rw = ri(1, maxW)
                val rp = (1..n).filter { it != pa }.dicePick() ?: continue
                val left = need + rw * rp
                val s = splits(left)
                val one = s.dicePick()
                if (one != null) put(one.first, -one.second)
                else {
                    val t1 = LudusDice.int(1 until left)
                    val a = splits(t1).dicePick() ?: continue
                    val b = splits(left - t1).filter { it.second != a.second }.dicePick() ?: continue
                    put(a.first, -a.second); put(b.first, -b.second)
                }
                put(rw, rp)
            }
        }
        // Mirror half the "both sides" rounds so the answer sits on the LEFT.
        val flip = kind == 2 && LudusDice.coin()
        val fx = if (flip) fixed.map { it.copy(peg = -it.peg) } else fixed.toList()
        val answerPeg = if (flip) -pa else pa
        val torque = fx.sumOf { it.w * it.peg }
        // The bench: the answer + weights that can't balance on ANY free peg.
        val occupied = fx.map { it.peg }.toSet()
        fun works(w: Int): List<Int> = (-n..n).filter { it != 0 && !occupied.contains(it) && torque + w * it == 0 }
        if (works(wa) != listOf(answerPeg)) continue
        val bench = arrayListOf(SSWeight(id, wa))
        val answerID = id; id += 1
        for (w in (1..max(maxW, 5)).diceShuffled()) if (bench.size < benchCount && w != wa && works(w).isEmpty()) {
            bench.add(SSWeight(id, w)); id += 1
        }
        return SSRound(n, fx, bench.diceShuffled(), answerID, answerPeg)
    }
    // Fallback (never expected): the mirror round.
    return SSRound(n, listOf(SSWeight(base, 1, -2)), listOf(SSWeight(base + 1, 1)), base + 1, 2)
}

private fun ssSelfCheck(): String? {
    for (n in 3..6) {
        for (maxW in 1..5) {
            for (kind in 0..2) for (bc in 1..4) for (i in 0 until 60) {
                val r = ssRound(n, maxW, kind, bc, i * 10)
                val occupied = r.fixed.map { it.peg }.toSet()
                if (occupied.size != r.fixed.size) return "stacked pegs"
                var ways = 0
                for (b in r.bench) for (p in -n..n) if (p != 0 && !occupied.contains(p) && r.torque + b.w * p == 0) {
                    ways += 1
                    if (b.id != r.answerID || p != r.answerPeg) return "second answer ${b.w}@$p"
                }
                if (ways != 1) return "n$n w$maxW k$kind: $ways answers"
                if (r.torque == 0) return "already balanced"
                if (r.fixed.any { abs(it.peg) > n || it.w > max(maxW, 5) }) return "out of range"
            }
            // Two-weight rounds: the stored placement really balances, on free distinct pegs.
            for (i in 0 until 200) {
                val r = ssPairRound(n, 2 + i % 4, i * 10)
                val occupied = r.fixed.map { it.peg }.toSet()
                if (occupied.size != r.fixed.size) return "pair: stacked pegs"
                if (r.bench.size != 2 || r.answer2.size != 2) return "pair: bench"
                val pegs = r.answer2.values.toList()
                if (pegs.toSet().size != 2 || pegs.any { it == 0 || abs(it) > n || occupied.contains(it) }) return "pair: bad pegs"
                val t = r.torque + r.bench.sumOf { it.w * (r.answer2[it.id] ?: 0) }
                if (t != 0) return "pair: stored answer doesn't balance"
                if (r.torque == 0) return "pair: already balanced"
            }
        }
    }
    return null
}

// MARK: Model

private class SeesawModel : ArcadeModel(GameID.seesaw.rawValue) {
    enum class Stage { waiting, balanced, slam, fix }

    var round by mutableStateOf(SSRound())
    var placed by mutableStateOf<List<SSWeight>>(emptyList())   // the bench weights the child put on the beam
    var stage by mutableStateOf(Stage.waiting)
    var hover by mutableStateOf<Pair<Int, Int>?>(null)           // (id, peg): a weight held over a peg
    var selected by mutableStateOf<Int?>(null)                   // tap-to-select on the bench
    var roundID by mutableIntStateOf(0)
    var cheers by mutableIntStateOf(0)
    var thuds by mutableIntStateOf(0)
    /** Owl's line (a hoot on a balance, a gasp on a bump) — bumps `owlBeat` so she hops. */
    var owlSays by mutableStateOf<String?>(null)
    var owlBeat by mutableIntStateOf(0)
    private val clock = VesRunClock()

    /** About 75 s a level for a child: ~6 s a balance at I → 11–15 s by VI (two weights): 10, then 7 from IV. */
    override fun perLevel(level: Int): Int = if (level <= 3) 10 else 7

    /** How strongly the beam leans while a weight hovers (full until d≈3 → 0 by d≈5). */
    val hint: Double get() = ramp(1.0, 0.0, from = 3.0, to = 5.0)
    val showNumbers: Double get() = ramp(0.0, 1.0, from = 1.8, to = 2.6)
    /** The per-side "weight × peg" tally: arrives with the numbers, gone by d≈6.2. */
    val tallyAlpha: Double get() = showNumbers * ramp(1.0, 0.0, from = 4.8, to = 6.2)

    override fun onBegin() {
        clock.reset()
        newRound()
    }

    private fun newRound() {
        roundID += 1
        val n = rampInt(3, 6, to = 7.0)
        val maxW = rampInt(1, 5, from = 1.3, to = 6.5)
        val kind = if (maxW == 1) 0 else tier(listOf(1.0, 3.5, 6.0, 7.0))
        val bench = rampInt(1, 4, from = 2.4, to = 8.0)
        round = if (kind == 3) ssPairRound(n, maxW, roundID * 100) else ssRound(n, maxW, kind, bench, roundID * 100)
        placed = emptyList(); hover = null; stage = Stage.waiting; owlSays = null
        selected = if (round.bench.size == 1) round.bench[0].id else null
        LibraryVoice.say(ask)
    }

    /** The round's question (shown and said). */
    val ask: String
        get() {
            if (round.needs == 2) return if (placed.isEmpty()) "Use BOTH weights — make it balance!" else "Now the other one!"
            if (d < 2.5) return "Make it balance!"
            return if (round.bench.size > 1) "Which weight, which peg?" else "Which peg balances it?"
        }

    /** Net turning effect (positive = right side down). */
    val torque: Int get() = round.torque + placed.sumOf { it.w * it.peg }

    /** The beam angle (degrees) the scene should show right now. */
    val angle: Double
        get() {
            fun tilt(t: Int): Double = max(-14.0, min(14.0, t * 2.2 + (if (t == 0) 0.0 else (if (t > 0) 5.0 else -5.0))))
            return when (stage) {
                Stage.waiting -> {
                    val h = hover ?: return 0.0
                    val w = round.bench.firstOrNull { it.id == h.first } ?: return 0.0
                    tilt(torque + w.w * h.second) * hint * 0.6
                }
                Stage.balanced -> 0.0
                Stage.slam -> tilt(torque)
                Stage.fix -> 0.0
            }
        }

    fun isFree(peg: Int): Boolean =
        peg != 0 && abs(peg) <= round.pegs && round.fixed.none { it.peg == peg } && placed.none { it.peg == peg }

    /** Turning terms on one side (−1 left, +1 right): fixed weights, the ones placed, and — while the
     *  lean hint is on — the weight hovering over a peg. */
    fun tally(side: Int): List<Pair<Int, Int>> {
        val all = (round.fixed.map { it.w to it.peg } + placed.map { it.w to it.peg }).toMutableList()
        val h = hover
        if (stage == Stage.waiting && hint > 0.05 && h != null) {
            round.bench.firstOrNull { it.id == h.first }?.let { all.add(it.w to h.second) }
        }
        return all.filter { it.second * side > 0 }.map { it.first to abs(it.second) }.sortedByDescending { it.second }
    }

    /** Take a placed weight back to the bench (two-weight rounds, before the second goes on). */
    fun unplace(id: Int) {
        if (phase != Phase.playing || stage != Stage.waiting || round.needs != 2) return
        Sfx.play(SfxKind.tick)
        placed = placed.filter { it.id != id }
    }

    /** Put bench weight `id` on `peg` (a drag's drop, a tap on a peg, and the bot all land here). */
    fun place(id: Int, peg: Int) {
        if (phase != Phase.playing || stage != Stage.waiting || !isFree(peg) || placed.any { it.id == id }) return
        val w0 = round.bench.firstOrNull { it.id == id } ?: return
        hover = null
        val w = w0.copy(peg = peg)
        Sfx.play(SfxKind.thud)
        placed = placed + w
        if (placed.size < round.needs) {
            // The prop holds the beam until both are on.
            selected = round.bench.firstOrNull { b -> placed.none { it.id == b.id } }?.id
            LibraryVoice.say(ask)
            return
        }
        if (torque == 0) {
            stage = Stage.balanced
            cheers += 1
            owlSays = listOf("Hoo-ray!", "Hoo hoo! Balanced!", "Wise work!")[roundID % 3]; owlBeat += 1
            Sfx.play(SfxKind.sparkle)
            hit()
            clock.after(1.6) { next() }
        } else {
            clock.after(0.25) {
                stage = Stage.slam
                thuds += 1
                owlSays = "Hoo! It tipped!"; owlBeat += 1
                Sfx.play(SfxKind.thud)
                Haptics.tap(1.0)
            }
            val last = miss(delay = 3.0)
            clock.after(1.4) {
                // The right weight slides onto the right peg and the beam rises level.
                val fix: List<SSWeight> = if (round.needs == 2) {
                    round.bench.map { it.copy(peg = round.answer2[it.id] ?: 1) }
                } else {
                    val right = round.bench.firstOrNull { it.id == round.answerID } ?: return@after
                    listOf(right.copy(peg = round.answerPeg))
                }
                Sfx.play(SfxKind.whoosh)
                owlSays = "Like this!"
                placed = fix
                stage = Stage.fix
            }
            if (!last) clock.after(3.2) { next() }
        }
    }

    private fun next() {
        if (phase != Phase.playing) return
        newRound()
    }

    override fun botAct(correct: Boolean) {
        if (stage != Stage.waiting) return
        if (round.needs == 2) {
            if (!correct && placed.isEmpty() && round.bench.size == 2) {
                // A wrong plan: both weights on the side that is already down.
                val side = if (round.torque > 0) 1 else -1
                val pegs = (1..round.pegs).map { it * side }.filter { isFree(it) }
                if (pegs.size >= 2) { place(round.bench[0].id, pegs[0]); place(round.bench[1].id, pegs[1]); return }
            }
            // Clear anything placed off-plan, then follow the stored balancing placement.
            for (p in placed.toList()) if (round.answer2[p.id] != p.peg) unplace(p.id)
            val b = round.bench.firstOrNull { b -> placed.none { it.id == b.id } }
            val p = b?.let { round.answer2[it.id] }
            if (b != null && p != null) place(b.id, p)
            return
        }
        if (correct) { place(round.answerID, round.answerPeg); return }
        // A wrong move: about half the time the answer weight on a wrong free peg, else a wrong weight
        // (on any free peg) — never a placement that happens to balance.
        val free = (-round.pegs..round.pegs).filter { isFree(it) }
        val moves = round.bench.flatMap { b -> free.map { b to it } }.filter { round.torque + it.first.w * it.second != 0 }
        val rightWeight = moves.filter { it.first.id == round.answerID }
        val wrongWeight = moves.filter { it.first.id != round.answerID }
        val pool = if (wrongWeight.isEmpty() || (rightWeight.isNotEmpty() && LudusDice.botCoin())) rightWeight else wrongWeight
        pool.botPick()?.let { (b, p) -> place(b.id, p) }
    }
}

// MARK: Views

@Composable
fun SeesawView(onClose: () -> Unit) {
    val model = remember { SeesawModel() }
    ArcadeShell(
        model,
        GameID.seesaw.spec ?: GameSpec("Archimedes' Seesaw", "", "", GameID.seesaw),
        accent = Lu.tangerine,
        onClose = onClose,
        backdrop = { SeesawGarden(paused = model.phase != ArcadeModel.Phase.playing) },
    ) {
        SeesawPlay(model)
    }
    LaunchedEffect(Unit) { if (LudusDebug.has("LUDUS_SELFCHECK")) LudusDebug.log("SELFCHECK seesaw: ${LudusDice.quietly { ssSelfCheck() } ?: "OK"}") }
}

private fun stackH(w: Int, bw: Float): Float = w * bw * 0.5f + 7

@Composable
private fun SeesawPlay(model: SeesawModel) {
    var drag by remember { mutableStateOf<Pair<Int, Offset>?>(null) }
    val benchCoords = remember { HashMap<Int, LayoutCoordinates>() }
    val playCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { playCoords[0] = it }) {
        val w = maxWidth.value
        val h = maxHeight.value
        val beamW = min(w - 24, 560f)
        val n = model.round.pegs
        val gap = beamW / 2 / (n + 0.55f)
        // The beam sits at a fixed height on the SCREEN (the garden behind it is laid out full-screen,
        // the play area inside the safe area), so its tallies always clear the terrace's mosaic band.
        val dens = androidx.compose.ui.platform.LocalDensity.current
        val ins = ludusSafeInsets
        val top = ins.getTop(dens) / dens.density
        val fullH = h + top + ins.getBottom(dens) / dens.density
        val pivot = Offset(w / 2, if (w < 600) fullH * 0.58f - top else h * 0.6f)
        val blockW = min(54f, gap * 0.9f)

        /** The signed peg nearest to a point (null if far from the beam). */
        fun pegAt(p: Offset): Int? {
            if (!(p.y > pivot.y - 230 && p.y < pivot.y + 60)) return null
            val x = (p.x - pivot.x) / gap
            val k = x.rounded().toInt()
            if (k == 0 || abs(k) > model.round.pegs) return null
            return k
        }
        fun setDrag(v: Pair<Int, Offset>?) {
            drag = v
            // `.onChange(of: drag?.at)`: the hover (lean hint) follows the weight in the hand.
            if (v == null) { model.hover = null; return }
            val p = pegAt(v.second)
            if (p != null && model.isFree(p)) {
                if (model.hover?.second != p || model.hover?.first != v.first) { model.hover = v.first to p; Sfx.play(SfxKind.tick, 0.4f) }
            } else if (model.hover != null) model.hover = null
        }

        // The drag below is installed once: it must use this round's peg spacing (gap), not round 1's.
        val pegAtNow = androidx.compose.runtime.rememberUpdatedState<(Offset) -> Int?> { pegAt(it) }
        val setDragNow = androidx.compose.runtime.rememberUpdatedState<(Pair<Int, Offset>?) -> Unit> { setDrag(it) }
        Box(
            Modifier.fillMaxSize().pointerInput(Unit) {
                // Bench weights: drag one onto a peg, or tap to select it (then tap a peg).
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val k = density
                    val root = playCoords[0] ?: return@awaitEachGesture
                    val p0 = down.position / k
                    val id = benchCoords.entries.firstOrNull { (_, c) ->
                        c.isAttached && root.localBoundingBoxOf(c).let { r -> Rect(r.left / k, r.top / k, r.right / k, r.bottom / k) }.contains(p0)
                    }?.key ?: return@awaitEachGesture
                    fun used() = model.placed.any { it.id == id }
                    var last = p0
                    while (true) {
                        val e = awaitPointerEvent()
                        val c = e.changes.firstOrNull { it.id == down.id } ?: break
                        last = c.position / k
                        if (!c.pressed) break
                        if (model.stage == SeesawModel.Stage.waiting && !used() && hypot(last.x - p0.x, last.y - p0.y) > 6) setDragNow.value(id to last)
                    }
                    setDragNow.value(null)
                    if (model.stage != SeesawModel.Stage.waiting || used()) return@awaitEachGesture
                    if (hypot(last.x - p0.x, last.y - p0.y) < 8) { model.selected = id; Sfx.play(SfxKind.tick); return@awaitEachGesture }
                    val p = pegAtNow.value(last)
                    if (p != null && model.isFree(p)) model.place(id, p)
                }
            },
        ) {
            // Prompt
            Prompt(model, w, Modifier.position(w / 2, 92f))

            // Pivot (stone wedge) — drawn under the beam.
            PtCanvas(Modifier.position(pivot.x, pivot.y + 50).size(92.dp, 96.dp)) { sz ->
                val p = Path().apply {
                    moveTo(sz.width / 2 - 8, 0f); lineTo(sz.width / 2 + 8, 0f); lineTo(sz.width, sz.height); lineTo(0f, sz.height); close()
                }
                drawPath(p, Brush.verticalGradient(listOf(colorHex(0xb9b2a4), colorHex(0x7d766a)), 0f, sz.height))
                drawPath(p, colorHex(0x5c564c), style = Stroke(2f))
            }

            // The beam + everything on it, rotating about the pivot.
            Beam(model, beamW, gap, blockW, Modifier.position(pivot.x, pivot.y - 230 + 130).size(beamW.dp, 260.dp))

            VesBurst(model.cheers, listOf("✨", "⭐️", "⚖️", "💛"), Modifier.position(pivot.x, pivot.y - 40), radius = 140f, size = 30f)

            // The running tally under each end of the beam: weight × peg, added up.
            val ta = model.tallyAlpha
            if (ta > 0.01) for (side in listOf(-1, 1)) {
                TallyPill(model.tally(side), model.stage == SeesawModel.Stage.balanced || model.stage == SeesawModel.Stage.fix,
                    // (Lower while the beam is tipped: its low end would run through the pill.)
                    Modifier.position(pivot.x + side * beamW * 0.29f, pivot.y + (if (abs(model.angle) > 3) 72 else 40)).graphicsLayer { alpha = ta.toFloat() })
            }

            // Minerva's owl stands on the terrace and watches the beam (and the weight you carry).
            val look = drag?.let { max(-1f, min(1f, (it.second.x - (w - 52)) / 160)) } ?: 0f
            SeesawOwl(model, look, Modifier.position(w - 52, pivot.y + 84))

            // Bench of weights
            Bench(model, w, h - 110, min(56f, max(44f, blockW * 1.1f)), drag?.first, benchCoords)
            // The weight in the hand (it hangs just above the finger so it isn't hidden).
            drag?.let { (id, at) ->
                model.round.bench.firstOrNull { it.id == id }?.let { wt ->
                    WeightStack(wt.w, blockW, Lu.tangerine, glow = true, modifier = Modifier.position(at.x, at.y - stackH(wt.w, blockW) / 2 - 24))
                }
            }
        }
    }
}

@Composable
private fun Prompt(model: SeesawModel, w: Float, modifier: Modifier) {
    val text = when (model.stage) {
        SeesawModel.Stage.waiting -> model.ask
        SeesawModel.Stage.balanced -> listOf("Balanced! ⚖️", "Perfect balance!", "Aequilibrium!")[model.roundID % 3]
        SeesawModel.Stage.slam -> "Bump! It tipped over"
        SeesawModel.Stage.fix -> explain(model)
    }
    Row(
        modifier
            .drawBehind {
                val cr = CornerRadius(size.height / 2)
                drawRoundRect(colorHex(0xf7ecd0).opacity(0.92f), cornerRadius = cr)
                drawRoundRect(colorHex(0xb08a4a), cornerRadius = cr, style = Stroke(2.dp.toPx()))
            }
            .padding(horizontal = 18.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (model.stage == SeesawModel.Stage.waiting) LibrarySpeakerButton(size = 34f) { LibraryVoice.say(model.ask) }
        LuText(text, luSerif(22f, FontWeight.Black), colorHex(0x3b2410),
            maxLines = 2, minimumScaleFactor = 0.7f, align = TextAlign.Center)
    }
}

/** After a miss: why the right peg balances (weight × distance on each side). */
private fun explain(model: SeesawModel): String {
    val r = model.round
    if (r.needs == 2) {
        val each = model.tally(1).sumOf { it.first * it.second }
        return "Like this: weight × peg = $each on each side"
    }
    val a = r.bench.firstOrNull { it.id == r.answerID }?.w ?: 1
    if (r.fixed.size == 1 && r.fixed[0].w == a) return "Same weight, same distance!"
    val s = if (r.answerPeg > 0) 1 else -1
    val each = r.fixed.filter { it.peg * s > 0 }.fold(a * abs(r.answerPeg)) { acc, x -> acc + x.w * abs(x.peg) }
    return "$a on peg ${abs(r.answerPeg)}: weight × distance = $each on each side"
}

@Composable
private fun Beam(model: SeesawModel, width: Float, gap: Float, blockW: Float, modifier: Modifier) {
    val beamY = 230f
    // Leans follow a spring while waiting; a slam, a balance and a fix land at once.
    val ang = remember { Animatable(0f) }
    val target = model.angle.toFloat()
    LaunchedEffect(target, model.stage) {
        if (model.stage == SeesawModel.Stage.waiting) ang.animateTo(target, swiftSpring(0.5, 0.55)) else ang.snapTo(target)
    }
    // VesShake(amount: 3, shakes: 4) over 0.35 s on every bump.
    val beats = rememberVesBeats(model.thuds, 0.35)
    val lastPlaced = remember { HashMap<Int, List<SSWeight>>() }
    Box(
        modifier
            .vesShake(3f, 4f) { beats.value }
            .graphicsLayer {
                rotationZ = ang.value
                transformOrigin = TransformOrigin(0.5f, 230f / 260f)
            },
    ) {
        // Oak plank + the bronze pin.
        PtCanvas(Modifier.fillMaxSize()) {
            val tl = Offset(0f, beamY - 9)
            drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xc58b4e), colorHex(0x8a5528)), tl.y, tl.y + 18), tl, Size(width, 18f), CornerRadius(7f))
            drawRoundRect(colorHex(0x5a3416), tl, Size(width, 18f), CornerRadius(7f), style = Stroke(2f))
            val total = 8 * 26f + 7 * 40f
            for (i in 0 until 8) drawRoundRect(colorHex(0x7a4820).opacity(0.35f), Offset(width / 2 - total / 2 + i * 66f, beamY - 1), Size(26f, 2f), CornerRadius(1f))
            drawCircle(colorHex(Lu.gold), 8f, Offset(width / 2, beamY))
            drawCircle(colorHex(0x7a5a16), 7f, Offset(width / 2, beamY), style = Stroke(2f))
        }
        AnimatedContent(
            targetState = model.roundID to model.round,
            contentKey = { it.first },
            transitionSpec = { fadeIn(easeInOut(0.4)) togetherWith fadeOut(easeInOut(0.4)) },
            label = "beam",
        ) { (rid, r) ->
            Box(Modifier.fillMaxSize()) {
                val n = r.pegs
                val g = width / 2 / (n + 0.55f)
                // Pegs
                for (p in (-n..n).filter { it != 0 }) {
                    val x = width / 2 + p * g
                    val live = rid == model.roundID
                    val hovering = live && model.hover?.second == p
                    val showFix = live && model.stage == SeesawModel.Stage.fix && (if (r.needs == 2) r.answer2.values.contains(p) else p == r.answerPeg)
                    Box(
                        Modifier.position(x, beamY - 12).size(14.dp, 18.dp)
                            .tap("Peg ${abs(p)} on the ${if (p < 0) "left" else "right"}") { model.selected?.let { s -> model.place(s, p) } }
                            .testTag("seesaw.peg.$p"),
                        contentAlignment = Alignment.Center,
                    ) {
                        PtCanvas(Modifier.size((if (hovering) 12 else 8).dp, 14.dp)) { sz ->
                            drawRoundRect(colorHex(if (hovering || showFix) Lu.gold else 0x4a2c12), Offset.Zero, sz, CornerRadius(sz.width / 2))
                        }
                        LuText("${abs(p)}", luFont(13f, Heavy), colorHex(0xfff4dc),
                            Modifier.fixedSize().graphicsLayer { translationY = 22 * density; alpha = model.showNumbers.toFloat() })
                        if (showFix) AnswerMark(AnswerVerdict.right, 20.dp, Modifier.fixedSize().graphicsLayer { translationY = -22 * density })
                    }
                }
                // Weights on the beam
                for (wt in r.fixed) {
                    WeightStack(wt.w, blockW, 0x8d6f53, modifier = Modifier.position(width / 2 + wt.peg * g, beamY - 9 - stackH(wt.w, blockW) / 2))
                }
                val pl = if (rid == model.roundID) model.placed.also { lastPlaced[rid] = it } else lastPlaced[rid] ?: emptyList()
                for (wt in pl) key(wt.id) { PlacedWeight(model, wt, width / 2 + wt.peg * g, beamY - 9 - stackH(wt.w, blockW) / 2, blockW) }
            }
        }
    }
}

/** A weight the child put on the beam: pops in, slides to the right peg on a fix, tap to take back. */
@Composable
private fun PlacedWeight(model: SeesawModel, wt: SSWeight, x: Float, y: Float, blockW: Float) {
    val ax = remember { Animatable(x) }
    val pop = remember { Animatable(0f) }
    LaunchedEffect(x) { if (ax.value != x) ax.animateTo(x, swiftSpring(0.8, 0.6)) }
    LaunchedEffect(Unit) { pop.animateTo(1f, LudusMotion.anim(swiftSpring(0.3, 0.7))) }
    val glow = model.stage == SeesawModel.Stage.fix || model.stage == SeesawModel.Stage.balanced
    WeightStack(wt.w, blockW, Lu.tangerine, glow,
        Modifier.position(0f, y)
            .graphicsLayer {
                translationX = ax.value * density
                val s = if (LudusMotion.reduced) 1f else pop.value
                scaleX = s; scaleY = s
                alpha = pop.value.coerceIn(0f, 1f)
            }
            .tap("${wt.w} weight on peg ${abs(wt.peg)} ${if (wt.peg < 0) "left" else "right"}") { model.unplace(wt.id) })
}

@Composable
private fun Bench(model: SeesawModel, width: Float, y: Float, blockW: Float, dragging: Int?, coords: HashMap<Int, LayoutCoordinates>) {
    val items = model.round.bench
    // Stone bench
    PtCanvas(Modifier.position(width / 2, y + 48).size((width - 28).dp, 40.dp)) { sz ->
        drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xe6dccb), colorHex(0xb9ad97)), 0f, sz.height), Offset.Zero, sz, CornerRadius(14f))
        drawRoundRect(colorHex(0x8a7e69), Offset.Zero, sz, CornerRadius(14f), style = Stroke(2f))
    }
    Row(Modifier.position(width / 2, y), horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
        for (wt in items) {
            val used = model.placed.any { it.id == wt.id }
            Box(
                Modifier
                    .widthIn(min = 64.dp).heightIn(min = 92.dp)
                    .onGloballyPositioned { coords[wt.id] = it }
                    .graphicsLayer { alpha = if (used || dragging == wt.id) 0f else 1f }
                    .semantics { contentDescription = "${wt.w} weight" }
                    .testTag("seesaw.bench.${wt.id}"),
                contentAlignment = Alignment.BottomCenter,
            ) {
                WeightStack(wt.w, blockW, Lu.tangerine, glow = model.selected == wt.id && items.size > 1)
            }
        }
    }
}

/** A stack of bronze blocks (one per unit of weight), with its number on the top block. */
@Composable
private fun WeightStack(w: Int, blockW: Float, tint: Int = Lu.tangerine, glow: Boolean = false, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val bh = blockW * 0.5f
    val sh = stackH(w, blockW)
    val shape = RoundedCornerShape(4.dp)
    Box(modifier.size(blockW.dp, sh.dp)) {
        // .shadow: a gold glow, or a soft drop shadow — behind the blocks only.
        Box(Modifier.position(blockW / 2, 7 + w * bh / 2).size(blockW.dp, (w * bh).dp)
            .dropShadow(shape, if (glow) colorHex(Lu.gold).opacity(0.9f) else Color.Black.opacity(0.25f), (if (glow) 10 else 2).dp, 0.dp, (if (glow) 0 else 2).dp))
        PtCanvas(Modifier.fillMaxSize()) {
            // little lifting ring
            drawCircle(colorHex(0x5a3a1a), 5f, Offset(blockW / 2, 5f), style = Stroke(2.5f))
            for (i in 0 until w) {
                val tl = Offset(0f, 7 + i * bh)
                drawRoundRect(Brush.verticalGradient(listOf(luShade(tint, 40), colorHex(tint), luShade(tint, -50)), tl.y, tl.y + bh), tl, Size(blockW, bh), CornerRadius(4f))
                drawRoundRect(luShade(tint, -90), tl, Size(blockW, bh), CornerRadius(4f), style = Stroke(1.5f))
                if (i == 0) drawTextPt(measurer, "$w", luFont(min(15f, bh * 0.85f)).copy(color = colorHex(0x2a1606)), Offset(blockW / 2, tl.y + bh / 2))
            }
        }
    }
}

/** One side's turning total: "2×3 + 1×4 = 10" (weight × peg, added up); "0" on an empty side. */
@Composable
private fun TallyPill(terms: List<Pair<Int, Int>>, lit: Boolean, modifier: Modifier) {
    val total = terms.sumOf { it.first * it.second }
    val text = if (terms.isEmpty()) "0" else terms.joinToString(" + ") { "${it.first}×${it.second}" } + " = $total"
    Box(
        modifier
            .widthIn(max = 160.dp)
            .drawBehind {
                val cr = CornerRadius(size.height / 2)
                drawRoundRect(colorHex(if (lit) 0xd6f5c8 else 0xf7ecd0).opacity(0.94f), cornerRadius = cr)
                drawRoundRect(colorHex(if (lit) Lu.mint else 0xb08a4a), cornerRadius = cr, style = Stroke(2.dp.toPx()))
            }
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        // Balanced: a ✓ too, not only the green.
        LuText(if (lit) "$text ✓" else text, luFont(15f).mono(), colorHex(0x3b2410), maxLines = 1, minimumScaleFactor = 0.75f)
    }
}

/** A little drawn owl: watches (tilting her head with the beam), cheers (wings up), or gasps. */
@Composable
private fun SeesawOwl(model: SeesawModel, look: Float, modifier: Modifier) {
    val mood = when (model.stage) {
        SeesawModel.Stage.balanced -> 1
        SeesawModel.Stage.slam, SeesawModel.Stage.fix -> 2
        else -> 0
    }   // 0 watch · 1 cheer · 2 shock
    val wing by animateFloatAsState(if (mood == 1) 60f else 10f, swiftSpring(0.3, 0.5), label = "wing")
    val eyeL by animateFloatAsState(look, easeOut(0.15), label = "look")
    val lean = model.angle.toFloat()
    val hop = remember { Animatable(0f) }
    val firstBeat = remember { intArrayOf(model.owlBeat) }
    val moodNow by androidx.compose.runtime.rememberUpdatedState(mood)
    LaunchedEffect(model.owlBeat) {
        if (model.owlBeat == firstBeat[0] || LudusMotion.reduced) return@LaunchedEffect   // Reduce Motion: no hop
        firstBeat[0] = Int.MIN_VALUE
        val jumps = if (moodNow == 1) 2 else 1
        val height = if (moodNow == 1) 14f else 6f
        for (i in 0 until jumps) {
            launch {
                delay((i * 320).toLong())
                hop.animateTo(height, easeOut(0.14))
                delay(10)
                hop.animateTo(0f, easeIn(0.14))
            }
        }
    }
    val brown = colorHex(0x8a5a34)
    val light = colorHex(0xe9cfa4)
    val dark = colorHex(0x2a1a10)
    Box(modifier.size(64.dp, 70.dp)) {
        PtCanvas(Modifier.fillMaxSize().graphicsLayer { translationY = -hop.value * density }) {
            fun oval(c: Color, cx: Float, cy: Float, ow: Float, oh: Float) = drawOval(c, Offset(cx - ow / 2, cy - oh / 2), Size(ow, oh))
            fun tri(c: Color, cx: Float, cy: Float, tw: Float, th: Float, down: Boolean = false) {
                val p = Path().apply {
                    if (!down) { moveTo(cx, cy - th / 2); lineTo(cx + tw / 2, cy + th / 2); lineTo(cx - tw / 2, cy + th / 2) }
                    else { moveTo(cx, cy + th / 2); lineTo(cx - tw / 2, cy - th / 2); lineTo(cx + tw / 2, cy - th / 2) }
                    close()
                }
                drawPath(p, c)
            }
            // wings
            rotate(wing, Offset(12f, 23f)) { oval(colorHex(0x6e4424), 12f, 40f, 20f, 34f) }
            rotate(-wing, Offset(52f, 23f)) { oval(colorHex(0x6e4424), 52f, 40f, 20f, 34f) }
            // body
            oval(brown, 32f, 42f, 46f, 52f)
            oval(light, 32f, 48f, 28f, 32f)
            // head
            rotate(lean * 1.5f, Offset(32f, 18f)) {
                oval(brown, 32f, 18f, 48f, 36f)
                tri(brown, 32f - 16, 0f, 12f, 12f)
                tri(brown, 32f + 16, 0f, 12f, 12f)
                for (x in listOf(-11f, 11f)) {
                    val c = Offset(32 + x, 17f)
                    drawCircle(Color.White, (if (mood == 2) 19f else 16f) / 2, c)
                    if (mood == 1) drawRoundRect(dark, Offset(c.x - 5, c.y + 1 - 1.5f), Size(10f, 3f), CornerRadius(1.5f))
                    else drawCircle(dark, (if (mood == 2) 6f else 8f) / 2, Offset(c.x + eyeL * 3.5f, c.y))
                }
                tri(colorHex(0xf0a030), 32f, 28f, 8f, 7f, down = true)
            }
            // feet
            drawRoundRect(colorHex(0xf0a030), Offset(32 - 4 - 8f, 65.5f), Size(8f, 5f), CornerRadius(2.5f))
            drawRoundRect(colorHex(0xf0a030), Offset(32 + 4f, 65.5f), Size(8f, 5f), CornerRadius(2.5f))
            // ruffled feathers on a bump
            if (mood == 2) for (i in 0 until 3) {
                val c = Offset(32f + (i - 1) * 10, 35f - 40)
                rotate((i - 1) * 30f, c) { drawRoundRect(colorHex(0x6e4424), Offset(c.x - 1.5f, c.y - 4.5f), Size(3f, 9f), CornerRadius(1.5f)) }
            }
        }
        // Her line, under her (a bubble scaled 0.78 from its top-right corner).
        val says = model.owlSays
        val lastSays = remember { arrayOf("") }
        if (says != null) lastSays[0] = says
        AnimatedVisibility(says != null, Modifier.align(Alignment.BottomEnd).wrapContentSize(Alignment.BottomEnd, unbounded = true),
            enter = LudusMotion.enter(fadeIn(swiftSpring(0.3, 0.6)) + scaleIn(swiftSpring(0.3, 0.6), 0.4f, TransformOrigin(1f, 1f))),
            exit = LudusMotion.exit(fadeOut(swiftSpring(0.3, 0.6)) + scaleOut(swiftSpring(0.3, 0.6), 0.4f, TransformOrigin(1f, 1f)))) {
            VesBubble(lastSays[0], Modifier.graphicsLayer {
                scaleX = 0.78f; scaleY = 0.78f
                transformOrigin = TransformOrigin(1f, 0f)
                translationX = -2 * density
                translationY = 48 * density
            }, hex = 0xfff6e0)
        }
    }
}

/** The garden: a warm sky, Vesuvius smoking on the horizon, a colonnade and a mosaic terrace. */
@Composable
private fun SeesawGarden(paused: Boolean) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth.value
        val h = maxHeight.value
        PtCanvas(Modifier.fillMaxSize()) { sz ->
            drawRect(Brush.verticalGradient(listOf(colorHex(0x7cc3ea), colorHex(0xcfe9f2), colorHex(0xf6e3bf))), Offset.Zero, sz)
            // The sun and its glow (.shadow radius 30).
            val sun = Offset(w * 0.82f, h * 0.12f)
            drawCircle(Brush.radialGradient(0f to colorHex(0xffe680).opacity(0.9f), (35f / 75f) to colorHex(0xffe680).opacity(0.7f),
                1f to colorHex(0xffe680).opacity(0f), center = sun, radius = 75f), 75f, sun)
            drawCircle(colorHex(0xfff2b0), 35f, sun)
        }
        VesMountain(Modifier.position(w * 0.36f, h * 0.36f).size((w * 0.9f).dp, (h * 0.24f).dp), smoke = true, paused = paused)
        PtCanvas(Modifier.fillMaxSize()) { sz ->
            // distant cypress trees
            for (i in 0 until 5) {
                val ch = 54f + (i % 2) * 14
                val cx = w * (0.58f + i * 0.09f)
                val cy = h * 0.44f - (i % 2) * 7
                drawRoundRect(colorHex(0x3e6b3a), Offset(cx - 7, cy - ch / 2), Size(14f, ch), CornerRadius(7f))
            }
            // garden lawn + terrace
            drawRect(Brush.verticalGradient(listOf(colorHex(0x8fbf6a), colorHex(0x6a9a4c)), h * 0.47f, h * 0.65f), Offset(0f, h * 0.47f), Size(w, h * 0.18f))
            drawRect(colorHex(0xe9dcc2), Offset(0f, h * 0.65f), Size(w, h * 0.38f))
            // terrace flagstones in perspective
            val top = h * 0.66f
            val p = Path()
            for (i in 0..10) { val x = w * i / 10; p.moveTo(x, top); p.lineTo(w / 2 + (x - w / 2) * 1.8f, h) }
            var y = top
            var step = 16f
            while (y < h) { p.moveTo(0f, y); p.lineTo(w, y); y += step; step *= 1.35f }
            drawPath(p, colorHex(0xc9b896), style = Stroke(1.5f))
        }
        VesMosaicBand(Modifier.position(w / 2, h * 0.66f).size(w.dp, 14.dp))
        // colonnade at the sides
        val off = if (w > h) min(w * 0.45f, ArcadeLayout.columnWidth / 2 + 40) else w * 0.45f
        for (s in listOf(-1f, 1f)) VesColumn(Modifier.position(w / 2 + s * off, h * 0.42f).size(34.dp, (h * 0.5f).dp))
    }
}
