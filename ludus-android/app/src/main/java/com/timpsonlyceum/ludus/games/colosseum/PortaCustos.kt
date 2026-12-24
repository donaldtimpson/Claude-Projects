package com.timpsonlyceum.ludus.games.colosseum

import com.timpsonlyceum.ludus.core.PLAIN_DISABLED_ALPHA
import com.timpsonlyceum.ludus.core.LudusDice
import com.timpsonlyceum.ludus.core.dicePick
import com.timpsonlyceum.ludus.core.diceShuffled
import com.timpsonlyceum.ludus.core.fadeLayer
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
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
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
import com.timpsonlyceum.ludus.core.answerMark
import com.timpsonlyceum.ludus.core.answerStroke
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.easeIn
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.fixedSize
import com.timpsonlyceum.ludus.core.linear
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.luShade
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.positionBy
import com.timpsonlyceum.ludus.core.shadow
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tap
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.FeelDust
import com.timpsonlyceum.ludus.kit.HUDSpace
import com.timpsonlyceum.ludus.kit.LocalLudusColumnBleed
import com.timpsonlyceum.ludus.kit.shellFrame
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

// MARK: - Porta Custos  (Brain Benders · gatekeeper) — PortaCustosView.swift
//
// Gladiators march one at a time toward the arena gate. A picture rule on the plaque says who
// may enter: tap OPEN to raise the portcullis for a gladiator who follows it; tap SHUT (or just
// wait) to keep it down, and rule-breakers bonk off the bars. Every answer shows the rule ticked
// or crossed against that gladiator, so a miss always says why.
//
// Rule kinds fade in by `tier` (colour → colour/animal → AND/NOT → OR, weapons → numbers →
// "this but not that" → EITHER…OR). SECRET rules (a wall of ✓ / ✗ clue gladiators) fade in from
// d 5.5. No clock until d 2.5; then waiting means SHUT and the march quickens 9 s → 4.5 s.

// MARK: Gladiators and rules

private enum class PCColour {
    red, blue, green, yellow;

    val hex: Int get() = listOf(CVDSafe.red, CVDSafe.blue, CVDSafe.green, CVDSafe.yellow)[ordinal]
    val pattern: SwatchPattern get() = listOf(SwatchPattern.stripes, SwatchPattern.dots, SwatchPattern.chevrons, SwatchPattern.plain)[ordinal]
    val word: String get() = listOf("red", "blue", "green", "yellow")[ordinal]
}

private enum class PCPet {
    lion, wolf, eagle, bear;

    val emoji: String get() = listOf("🦁", "🐺", "🦅", "🐻")[ordinal]
}

private enum class PCWeapon {
    sword, trident, bow, axe;

    val emoji: String get() = listOf("🗡️", "🔱", "🏹", "🪓")[ordinal]
}

private var pcNextID = 0L

private data class PCGladiator(
    val colour: PCColour,
    val pet: PCPet?,
    val weapon: PCWeapon,
    val number: Int?,
    /** Looks only (never part of a rule): helmet, crest colour, skin, build and stride. */
    val look: Int = LudusDice.int((0) until (100_000)),
    val id: Long = ++pcNextID,
) {
    val helmet: Int get() = look % 4
    val crestHex: Int get() = listOf(0xe8503a, 0x3a6fd8, 0xf4ead2, 0x2a2a2a, 0x8a4fc9)[(look / 4) % 5]
    val skinHex: Int get() = listOf(0xf1c79a, 0xdcaa7c, 0xb88050, 0x8e5c38)[(look / 20) % 4]
    val limbHex: Int get() = listOf(0xe0a878, 0xcc9466, 0xa46e42, 0x7c4c2c)[(look / 20) % 4]
    /** 0.86 … 1.1: a slight lad or a big bruiser. */
    val build: Float get() = 0.86f + ((look / 80) % 7) * 0.04f
    /** Steps per stride: big men plod, small ones trot. */
    val cadence: Float get() = 1.3f - (build - 0.86f) * 1.6f
}

private sealed class PCAtom {
    data class colour(val c: PCColour) : PCAtom()
    data class pet(val p: PCPet) : PCAtom()
    data class weapon(val w: PCWeapon) : PCAtom()
    data object even : PCAtom()
    data object odd : PCAtom()
    data class over(val n: Int) : PCAtom()
    data class under(val n: Int) : PCAtom()

    /** 0 colour · 1 animal · 2 weapon · 3 number — two-part rules use two different kinds. */
    val kind: Int get() = when (this) { is colour -> 0; is pet -> 1; is weapon -> 2; else -> 3 }

    fun holds(g: PCGladiator): Boolean = when (this) {
        is colour -> g.colour == c
        is pet -> g.pet == p
        is weapon -> g.weapon == w
        even -> g.number?.let { it % 2 == 0 } ?: false
        odd -> g.number?.let { it % 2 == 1 } ?: false
        is over -> g.number?.let { it > n } ?: false
        is under -> g.number?.let { it < n } ?: false
    }
}

private data class PCTerm(val atom: PCAtom, val not: Boolean = false) {
    fun holds(g: PCGladiator): Boolean = atom.holds(g) != not
}

/** How two terms join: AND, OR (inclusive), XOR ("either … or", NOT both). */
private enum class PCJoin { and, or, xor }

private data class PCRule(val terms: List<PCTerm>, val join: PCJoin = PCJoin.and) {
    fun admits(g: PCGladiator): Boolean = when (join) {
        PCJoin.and -> terms.all { it.holds(g) }
        PCJoin.or -> terms.any { it.holds(g) }
        PCJoin.xor -> terms.count { it.holds(g) } == 1
    }

    /** The rule in words, for TalkBack ("a red shield AND NOT a lion"). */
    val spoken: String
        get() {
            fun atom(a: PCAtom): String = when (a) {
                is PCAtom.colour -> "a ${a.c.word} shield"
                is PCAtom.pet -> "a ${listOf("lion", "wolf", "eagle", "bear")[a.p.ordinal]} friend"
                is PCAtom.weapon -> "a ${listOf("sword", "trident", "bow", "axe")[a.w.ordinal]}"
                PCAtom.even -> "an even number"
                PCAtom.odd -> "an odd number"
                is PCAtom.over -> "a number more than ${a.n}"
                is PCAtom.under -> "a number less than ${a.n}"
            }
            val parts = terms.map { (if (it.not) "NOT " else "") + atom(it.atom) }
            return when (join) {
                PCJoin.and -> parts.joinToString(" AND ")
                PCJoin.or -> parts.joinToString(" OR ")
                PCJoin.xor -> "EITHER " + parts.joinToString(" OR ")
            }
        }
}

/** Which feature values gladiators may have at a level (fewer = less to look at). */
private data class PCPool(val colours: List<PCColour>, val pets: List<PCPet>, val weapons: List<PCWeapon>, val numbers: Boolean) {
    fun random(): PCGladiator = PCGladiator(colours.dicePick()!!, pets.dicePick(), weapons.dicePick()!!, if (numbers) LudusDice.int((1) until (10)) else null)

    /** Every distinct gladiator this pool can make. */
    val everyone: List<PCGladiator>
        get() {
            val out = ArrayList<PCGladiator>()
            val ps: List<PCPet?> = if (pets.isEmpty()) listOf(null) else pets
            val ns: List<Int?> = if (numbers) (1..9).toList() else listOf(null)
            for (c in colours) for (p in ps) for (w in weapons) for (n in ns) out.add(PCGladiator(c, p, w, n))
            return out
        }

    companion object {
        val all = PCPool(PCColour.entries, PCPet.entries, PCWeapon.entries, true)
    }
}

private val pcNumberAtoms: List<PCAtom> = listOf(PCAtom.even, PCAtom.odd, PCAtom.over(5), PCAtom.under(4))

private fun pcNontrivial(r: PCRule, pool: PCPool): Boolean {
    val e = pool.everyone
    return e.any { r.admits(it) } && e.any { !r.admits(it) }
}

/** A visible rule for a content kind, with its gladiator pool. */
private fun pcVisible(level: Int, old: PCRule?): Pair<PCPool, PCRule> {
    fun <T> pick(a: List<T>, n: Int) = a.diceShuffled().take(n)
    fun t(a: PCAtom, not: Boolean = false) = PCTerm(a, not)
    fun two(atoms: List<PCAtom>): Pair<PCAtom, PCAtom> {
        val a = atoms.dicePick()!!
        val b = atoms.filter { it.kind != a.kind }.dicePick()!!
        return a to b
    }
    val feats: List<PCAtom> = PCColour.entries.map { PCAtom.colour(it) } + PCPet.entries.map { PCAtom.pet(it) } + PCWeapon.entries.map { PCAtom.weapon(it) }
    var last: Pair<PCPool, PCRule>? = null
    repeat(200) {
        val pool: PCPool
        val rule: PCRule
        when (level) {
            1 -> {
                pool = PCPool(pick(PCColour.entries, 2), emptyList(), listOf(PCWeapon.sword), false)
                rule = PCRule(listOf(t(PCAtom.colour(pool.colours.dicePick()!!))))
            }
            2 -> {
                pool = PCPool(pick(PCColour.entries, 3), pick(PCPet.entries, 3), listOf(PCWeapon.sword), false)
                val a: PCAtom = if (LudusDice.coin()) PCAtom.colour(pool.colours.dicePick()!!) else PCAtom.pet(pool.pets.dicePick()!!)
                rule = PCRule(listOf(t(a)))
            }
            3 -> {
                pool = PCPool(pick(PCColour.entries, 3), pick(PCPet.entries, 3), pick(PCWeapon.entries, 2), false)
                val cs = pool.colours.map { PCAtom.colour(it) }
                val ps = pool.pets.map { PCAtom.pet(it) }
                rule = if (LudusDice.coin()) PCRule(listOf(t(cs.dicePick()!!), t(ps.dicePick()!!)))
                else PCRule(listOf(t((cs + ps).dicePick()!!, true)))
            }
            4 -> {
                pool = PCPool(PCColour.entries, PCPet.entries, pick(PCWeapon.entries, 3), false)
                val cs = pool.colours.map { PCAtom.colour(it) }
                val ps = pool.pets.map { PCAtom.pet(it) }
                val ws = pool.weapons.map { PCAtom.weapon(it) }
                rule = when (LudusDice.int((0) until (3))) {
                    0 -> PCRule(listOf(t(cs.dicePick()!!), t(ps.dicePick()!!)), PCJoin.or)
                    1 -> PCRule(listOf(t((cs + ps).dicePick()!!), t(ws.dicePick()!!)))
                    else -> PCRule(listOf(t((cs + ps + ws).dicePick()!!, true)))
                }
            }
            5 -> {
                pool = PCPool.all
                val n = pcNumberAtoms.dicePick()!!
                rule = when (LudusDice.int((0) until (3))) {
                    0 -> PCRule(listOf(t(n)))
                    1 -> PCRule(listOf(t(n), t(PCAtom.colour(PCColour.entries.dicePick()!!))))
                    else -> PCRule(listOf(t(n), t(PCAtom.pet(PCPet.entries.dicePick()!!))), PCJoin.or)
                }
            }
            6 -> {
                pool = PCPool.all
                val (a, b) = two(feats)
                rule = when (LudusDice.int((0) until (3))) {
                    0 -> PCRule(listOf(t(a), t(b, true)))
                    1 -> PCRule(listOf(t(a), t(b)), PCJoin.or)
                    else -> PCRule(listOf(t(pcNumberAtoms.dicePick()!!), t(a)))
                }
            }
            else -> {
                // EITHER … OR (exclusive): one or the other, NOT both — the gladiator with both is out.
                pool = PCPool.all
                val (a, b) = two(feats + listOf(PCAtom.even, PCAtom.odd))
                rule = PCRule(listOf(t(a), t(b)), PCJoin.xor)
            }
        }
        last = pool to rule
        if (rule != old && pcNontrivial(rule, pool)) return pool to rule
    }
    return last!!
}

// MARK: Secret rules (VI+)

private val pcEveryone: List<PCGladiator> by lazy { PCPool.all.everyone }

private data class PCClue(val g: PCGladiator, val admitted: Boolean, val example: Boolean)

private val pcSingles: List<PCAtom> = PCColour.entries.map { PCAtom.colour(it) } + PCPet.entries.map { PCAtom.pet(it) } +
    PCWeapon.entries.map { PCAtom.weapon(it) } + listOf(PCAtom.even, PCAtom.odd)

/** Secret rules a level may pick: one feature (VI), its NOT (VII), colour + animal (VIII), EITHER…OR (IX+). */
private fun pcSecrets(level: Int): List<List<PCRule>> {
    val ones = pcSingles.map { PCRule(listOf(PCTerm(it))) }
    val nots = pcSingles.map { PCRule(listOf(PCTerm(it, true))) }
    val ands = ArrayList<PCRule>()
    val xors = ArrayList<PCRule>()
    for (c in PCColour.entries) for (p in PCPet.entries) {
        ands.add(PCRule(listOf(PCTerm(PCAtom.colour(c)), PCTerm(PCAtom.pet(p)))))
        xors.add(PCRule(listOf(PCTerm(PCAtom.colour(c)), PCTerm(PCAtom.pet(p))), PCJoin.xor))
    }
    if (level >= 9) return listOf(ones, nots, ands, xors, xors)
    if (level == 8) return listOf(ones, nots, ands, ands)
    if (level == 7) return listOf(ones, nots)
    return listOf(ones)
}

/** Features a player might suspect: every secret feature, plus the number rules the plaques teach. */
private val pcSuspects: List<PCAtom> = pcSingles + listOf(PCAtom.over(5), PCAtom.under(4))

/** A suspect rule with its verdict on every gladiator in `pcEveryone`, worked out once. */
private class PCHyp(val rule: PCRule, val admits: BooleanArray)

/** Every rule a player might suspect (every shape the plaques teach), de-duplicated by meaning. */
private fun pcHypotheses(xor: Boolean): List<PCHyp> {
    fun t(a: PCAtom, not: Boolean = false) = PCTerm(a, not)
    val hs = ArrayList<PCRule>()
    hs.addAll(pcSuspects.map { PCRule(listOf(t(it))) })
    hs.addAll(pcSuspects.map { PCRule(listOf(t(it, true))) })
    pcSuspects.forEachIndexed { i, a ->
        for (b in pcSuspects.subList(i + 1, pcSuspects.size)) {
            hs.add(PCRule(listOf(t(a), t(b))))
            hs.add(PCRule(listOf(t(a), t(b)), PCJoin.or))
            hs.add(PCRule(listOf(t(a), t(b, true))))
            hs.add(PCRule(listOf(t(b), t(a, true))))
            if (xor) hs.add(PCRule(listOf(t(a), t(b)), PCJoin.xor))
        }
    }
    val seen = HashSet<List<Boolean>>()
    val uniq = ArrayList<PCHyp>()
    for (r in hs) {
        val v = pcEveryone.map { r.admits(it) }
        if (!(v.contains(true) && v.contains(false))) continue
        if (seen.add(v)) uniq.add(PCHyp(r, v.toBooleanArray()))
    }
    return uniq
}

private val pcHypoPlain by lazy { pcHypotheses(false) }
private val pcHypoXor by lazy { pcHypotheses(true) }
private fun pcHypo(xor: Boolean): List<PCHyp> = if (xor) pcHypoXor else pcHypoPlain

/** Clue gladiators chosen until exactly ONE suspect rule still fits them all. 2–5 clues a row. */
private fun pcExamples(truth: PCRule, cands: List<PCHyp>): List<PCClue>? {
    var alive = cands
    val clues = ArrayList<PCClue>()
    fun count(ok: Boolean) = clues.count { it.admitted == ok }
    while (alive.size > 1 || count(true) < 2 || count(false) < 2) {
        if (clues.size >= 10) return null
        val needRow: Boolean? = if (alive.size > 1) null else (count(true) < 2)
        var bestI = -1
        var bestOk = false
        var bestRest: List<PCHyp> = emptyList()
        var bestScore = Int.MAX_VALUE
        repeat(120) {
            val i = LudusDice.int((0) until (pcEveryone.size))
            val g = pcEveryone[i]
            val ok = truth.admits(g)
            if (count(ok) >= 5 || (needRow != null && ok != needRow)) return@repeat
            if (clues.any { it.g.colour == g.colour && it.g.pet == g.pet && it.g.weapon == g.weapon }) return@repeat
            val rest = alive.filter { it.admits[i] == ok }
            val score = rest.size * 10 + count(ok)
            if (bestI < 0 || score < bestScore) { bestI = i; bestOk = ok; bestRest = rest; bestScore = score }
        }
        if (bestI < 0 || !(needRow != null || bestRest.size < alive.size)) return null
        val e = pcEveryone[bestI]                          // a fresh copy (its own id)
        clues.add(PCClue(PCGladiator(e.colour, e.pet, e.weapon, e.number), bestOk, true))
        alive = bestRest
    }
    return clues.diceShuffled()
}

private fun pcHidden(level: Int, xor: Boolean, old: PCRule?): Pair<PCRule, List<PCClue>>? {
    val pools = pcSecrets(level)
    repeat(60) {
        val truth = pools.dicePick()!!.dicePick()!!
        if (truth == old) return@repeat
        pcExamples(truth, pcHypo(xor || level >= 9))?.let { return truth to it }
    }
    return null
}

/** A gladiator for the rule: about half follow it; under EITHER…OR half those turned away have BOTH. */
private fun pcWalker(rule: PCRule, pool: PCPool): PCGladiator {
    val want = LudusDice.coin()
    val both = rule.join == PCJoin.xor && !want && LudusDice.coin()
    repeat(400) {
        val g = pool.random()
        if (rule.admits(g) == want && (!both || rule.terms.all { it.holds(g) })) return g
    }
    repeat(400) { val g = pool.random(); if (rule.admits(g) == want) return g }
    return pool.random()
}

// MARK: - Model

private enum class PCMood { walk, happy, sneaky, dizzy, sad }

private data class PCOutcome(val walker: PCGladiator, val right: Boolean, val shouldEnter: Boolean, val reveal: Boolean, val timedOut: Boolean = false)

private enum class PCCurve { snap, easeOut, linear, easeIn, spring }

/** One move of the marcher along the lane (x: 0 = left, 1 = at the gate, > 1 = through it). */
private data class PCMove(val seq: Int, val to: Float, val curve: PCCurve, val dur: Double)

private class PortaModel : ArcadeModel(GameID.portaCustos.rawValue) {
    var rule by mutableStateOf(PCRule(listOf(PCTerm(PCAtom.colour(PCColour.red)))))
    var pool by mutableStateOf(PCPool.all)
    var hidden by mutableStateOf(false)
    var clues by mutableStateOf(listOf<PCClue>())
    var walker by mutableStateOf<PCGladiator?>(null)
    var move by mutableStateOf(PCMove(0, 0f, PCCurve.snap, 0.0))
    var mood by mutableStateOf(PCMood.walk)
    var gateOpen by mutableStateOf(false)
    var decision by mutableStateOf<Boolean?>(null)
    var outcome by mutableStateOf<PCOutcome?>(null)
    var leaving by mutableStateOf(false)
    var crowd by mutableStateOf("🙂")
    var ruleVersion by mutableIntStateOf(0)
    var studying by mutableStateOf(false)        // a new rule is up; the next gladiator waits for it
    var asking by mutableStateOf(false)          // he's at the bars (no clock) waiting for your call
    var bonks by mutableIntStateOf(0)
    /** The arena's frame in the shell's space (the view reports it), for the burst point. */
    var arenaFrame: Rect = Rect.Zero

    private var gen = 0
    private var walkStart = Main.now()
    private var marchedAt = Double.NEGATIVE_INFINITY
    private var walkDur = 7.0
    private var waits = false
    private var sinceRule = 0
    private var ruleStale = true

    private fun moveX(to: Float, curve: PCCurve, dur: Double = 0.0) { move = PCMove(move.seq + 1, to, curve, dur) }

    /** About 75 s a level for a child: 12 at I, then 14. */
    override fun perLevel(level: Int): Int = if (level == 1) 12 else 14

    init {
        if (LudusDebug.has("LUDUS_SELFCHECK")) Thread { LudusDice.quietly { pcSelfCheck() } }.start()
    }

    override fun onBegin() {
        ruleStale = true
        nextWalker()
    }

    override fun onLevelUp() { ruleStale = true }

    private fun later(s: Double, f: () -> Unit) {
        val g = gen
        Main.after(s) { if (gen == g && phase == Phase.playing) f() }
    }

    private fun makeRule() {
        val old = rule
        ruleStale = false
        sinceRule = 0
        // Secret walls take over from VI; from 8.5 the EITHER…OR plaques win some of the stage back.
        var secret = LudusDice.unit() < ramp(0.0, 0.8, from = 5.5, to = 7.0) - ramp(0.0, 0.3, from = 8.5, to = 9.5)
        var kind = 1 + tier(listOf(1.0, 2.0, 3.0, 4.0, 5.0, 6.5, 8.5))
        // LUDUS_PC_KIND=n: always a visible rule of content kind n (1…7), to check how it reads.
        LudusDebug.int("LUDUS_PC_KIND")?.let { kind = it; secret = false }
        val h = if (secret) pcHidden(6 + tier(listOf(5.5, 7.0, 8.0, 9.5)), d >= 8.5, old) else null
        if (h != null) {
            rule = h.first; pool = PCPool.all; clues = h.second; hidden = true
        } else {
            val (p, r) = pcVisible(kind, old)
            pool = p; rule = r
            clues = emptyList(); hidden = false
        }
        ruleVersion += 1
    }

    private fun nextWalker() {
        gen += 1
        val span = if (d < 2) 6 else (if (hidden) 4 else 3)
        val fresh = ruleStale || sinceRule >= span
        if (fresh) makeRule()
        walker = null; moveX(0f, PCCurve.snap); mood = PCMood.walk; leaving = false; decision = null; asking = false
        outcome = null; gateOpen = false; crowd = "🙂"
        // A NEW rule gets the stage to itself first (the plaque glows, nobody marches).
        val study = if (!fresh) 0.05 else (if (hidden) ramp(4.0, 3.0, from = 5.5, to = 10.0) else (if (rule.join == PCJoin.xor) 3.0 else 1.5))
        studying = fresh
        later(study) { march() }
    }

    /** The gladiator sets off. Early on (d < 2.5) he walks up to the bars and WAITS for your call. */
    private fun march() {
        studying = false
        val w = pcWalker(rule, pool)
        walker = w; moveX(0f, PCCurve.snap)
        marchedAt = Main.now()
        waits = d < 2.5
        walkDur = if (waits) 3.5 else (if (hidden) ramp(8.0, 5.5, from = 5.5, to = 11.0) else ramp(9.0, 4.5, from = 2.5, to = 11.0))
        // EITHER…OR is the newest idea: its gladiators march slower while it beds in.
        if (!waits && !hidden && rule.join == PCJoin.xor) walkDur += ramp(2.5, 1.0, from = 8.5, to = 10.5)
        // Relaxed timing (Tabularium): the timed march takes 1.5× as long.
        if (!waits) walkDur = paced(walkDur)
        later(0.05) {
            walkStart = Main.now()
            moveX(if (waits) 0.9f else 1f, if (waits) PCCurve.easeOut else PCCurve.linear, walkDur)
            later(walkDur) {
                if (decision != null) return@later
                if (waits) asking = true else decide(false, timedOut = true)
            }
        }
    }

    /** The player's call — or, `timedOut`, nobody called and he walked into the bars. */
    fun decide(open: Boolean, timedOut: Boolean = false) {
        val w = walker ?: return
        if (phase != Phase.playing || decision != null) return
        decision = open
        asking = false
        val p = min(1.0, max(0.0, (Main.now() - walkStart) / walkDur))
        val should = rule.admits(w)
        val right = open == should
        if (open) {
            Sfx.play(SfxKind.creak)
            gateOpen = true
            val dd = 0.4 + (1.45 - p) * 0.6
            moveX(1.45f, PCCurve.easeIn, dd)
            mood = if (right) PCMood.happy else PCMood.sneaky
            later(dd * 0.7) { resolve(w, true, should, false) }
        } else {
            val dd = 0.1 + (1 - p) * 0.5
            moveX(1f, PCCurve.easeIn, dd)
            later(dd) {
                Sfx.play(SfxKind.clang, 0.8f)
                bonks += 1
                mood = if (right) PCMood.dizzy else PCMood.sad
                moveX(0.8f, PCCurve.spring)
                resolve(w, false, should, timedOut)
            }
        }
    }

    private fun resolve(w: PCGladiator, entered: Boolean, should: Boolean, timedOut: Boolean) {
        val right = entered == should
        val idle = timedOut && right
        outcome = PCOutcome(w, right, should, hidden && !right, idle)
        crowd = if (idle) "😴" else (if (right) "🙌" else "😱")
        if (entered) Sfx.play(SfxKind.whoosh, 0.7f)
        // The crowd: a cheer for a right call, a sympathetic "awww" for a wrong one.
        if (!idle) Sfx.play(if (right) SfxKind.cheer else SfxKind.groan, 0.7f)
        if (hidden) {
            addClue(w, should)
            if (!right) ruleStale = true       // the secret is out — a fresh one next
        }
        sinceRule += 1
        if (idle) combo = 0                    // no point, no heart — and the streak is over
        else if (right) {
            if (arenaFrame.width > 0) {
                val aw = arenaFrame.width
                val ah = arenaFrame.height
                burst(Offset(arenaFrame.left + aw - min(112f, aw * 0.29f) / 2 - 8, arenaFrame.top + ah * 0.86f - ah * 0.39f))
            }
            hit(if (hidden) 2 else 1)
            praise(gen)
        } else miss(delay = 2.3)
        val wait = if (right) 1.05 else 2.5            // a miss lingers so the reason sinks in
        later(wait - 0.3) { leaving = true }
        later(wait) { if (!dying) nextWalker() }
    }

    /** A judged gladiator joins the clue wall (rows hold 5; the oldest non-example makes room). */
    private fun addClue(w: PCGladiator, ok: Boolean) {
        val cs = clues.toMutableList()
        if (cs.count { it.admitted == ok } >= 5) {
            val i = cs.indexOfFirst { it.admitted == ok && !it.example }
            if (i < 0) return
            cs.removeAt(i)
        }
        cs.add(PCClue(w, ok, false))
        clues = cs
    }

    override fun botAct(correct: Boolean) {
        // (The walker is set a beat before his walk clock restarts: wait for the new walk.)
        val w = walker ?: return
        if (decision != null || walkStart < marchedAt || Main.now() - walkStart <= 0.8) return
        val should = rule.admits(w)
        decide(if (correct) should else !should)
    }
}

/** LUDUS_SELFCHECK=1: every generated rule is non-trivial, gladiators split ~50/50, and every
 *  secret rule is pinned down by its clues alone. */
private fun pcSelfCheck() {
    val lines = ArrayList<String>()
    for (level in 1..10) {
        var trivial = 0; var follow = 0; var total = 0
        val exCounts = ArrayList<Int>()
        var ambiguous = 0; var failed = 0; var xorAmbiguous = 0; var bothOut = 0; var xorWrong = 0
        val cands = if (level >= 6) pcHypo(level >= 9) else emptyList()
        for (k in 0 until 300) {
            val (pool, rule) = pcVisible(level, null)
            if (!pcNontrivial(rule, pool)) trivial += 1
            repeat(4) {
                total += 1
                val g = pcWalker(rule, pool)
                if (rule.admits(g)) follow += 1
                if (rule.join == PCJoin.xor) {
                    val a = rule.terms[0].holds(g)
                    val b = rule.terms[1].holds(g)
                    if (rule.admits(g) != (a != b)) xorWrong += 1
                    if (a && b) bothOut += 1
                }
            }
            if (level >= 6 && k < 120) {
                val xorTime = k % 2 == 1 || level >= 9
                val h = pcHidden(level, xorTime, null)
                if (h == null) { failed += 1; continue }
                val (truth, ex) = h
                exCounts.add(ex.size)
                val fits = (if (xorTime) pcHypoXor else cands).map { it.rule }.filter { c -> ex.all { c.admits(it.g) == it.admitted } }
                if (fits.size != 1 || pcEveryone.map { fits[0].admits(it) } != pcEveryone.map { truth.admits(it) }) ambiguous += 1
                if (ex.count { it.admitted } > 5 || ex.count { !it.admitted } > 5) ambiguous += 1
                if (xorTime) {
                    val xfits = pcHypoXor.map { it.rule }.filter { c -> ex.all { c.admits(it.g) == it.admitted } }
                    if (xfits.size != 1) xorAmbiguous += 1
                }
            }
        }
        var s = "L$level: visible trivial=$trivial follow=$follow/$total"
        if (level >= 7) s += " xorWrong=$xorWrong bothOut=$bothOut"
        if (level >= 6) {
            val avg = exCounts.sum().toDouble() / max(1, exCounts.size)
            s += " secret ambiguous=$ambiguous failed=$failed clues avg=${String.format(Locale.US, "%.1f", avg)} max=${exCounts.maxOrNull() ?: 0} alsoFitsXor(d≥8.5)=$xorAmbiguous hyps=${cands.size}"
            if (ambiguous + failed + xorAmbiguous > 0) s += "  ❌ FAIL"
        }
        lines.add(s)
    }
    LudusDebug.log("PORTA SELFCHECK")
    for (l in lines) LudusDebug.log(l)
}

// MARK: - Pictures

/** The SF `shield` contour in a w × h glyph box at (x, y). */
private fun pcShieldPath(x: Float, y: Float, w: Float, h: Float): Path = Path().apply {
    fun p(u: Float, v: Float) = Offset(x + u * w, y + v * h)
    p(0.5f, 0.0f).let { moveTo(it.x, it.y) }
    p(0.86f, 0.115f).let { lineTo(it.x, it.y) }
    val c1 = p(0.985f, 0.15f); val e1 = p(0.985f, 0.27f)
    quadraticTo(c1.x, c1.y, e1.x, e1.y)
    p(0.985f, 0.52f).let { lineTo(it.x, it.y) }
    val c2 = p(0.97f, 0.83f); val e2 = p(0.5f, 1f)
    quadraticTo(c2.x, c2.y, e2.x, e2.y)
    val c3 = p(0.03f, 0.83f); val e3 = p(0.015f, 0.52f)
    quadraticTo(c3.x, c3.y, e3.x, e3.y)
    p(0.015f, 0.27f).let { lineTo(it.x, it.y) }
    val c4 = p(0.015f, 0.15f); val e4 = p(0.14f, 0.115f)
    quadraticTo(c4.x, c4.y, e4.x, e4.y)
    close()
}

/** A shield (`size` tall, 0.86·size wide frame) centred at [c]; its label is drawn by the caller. */
private fun DrawScope.drawPCShield(c: Offset, hex: Int, size: Float, pattern: SwatchPattern, labelled: Boolean) {
    val gh = size * 0.98f
    val gw = gh * 0.78f
    val x = c.x - gw / 2
    val y = c.y - gh / 2
    val p = pcShieldPath(x, y, gw, gh)
    drawPath(p, Brush.verticalGradient(listOf(luShade(hex, 50), colorHex(hex), luShade(hex, -45)), y, y + gh))
    if (pattern != SwatchPattern.plain) {
        val fw = size * 0.86f
        colPattern(p, Rect(c.x - fw / 2, c.y - size / 2, c.x + fw / 2, c.y + size / 2), pattern,
            pattern.ink.opacity(if (labelled) 0.7f else 1f), max(5f, size * 0.17f))
    }
    clipPath(p) { drawPath(p, Color.White.opacity(0.6f), style = Stroke(gw * 0.17f)) }
}

@Composable
private fun PCShield(hex: Int, label: String?, size: Float, pattern: SwatchPattern = SwatchPattern.plain, modifier: Modifier = Modifier) {
    val density = LocalDensity.current.density
    Box(modifier.size((size * 0.86f).dp, size.dp), contentAlignment = Alignment.Center) {
        PtCanvas(Modifier.size((size * 0.86f).dp, size.dp)) { drawPCShield(Offset(size * 0.43f, size / 2), hex, size, pattern, label != null) }
        if (label != null) {
            val f = if (label.length > 3) 0.24f else if (label.length > 2) 0.3f else 0.42f
            LuText(label, luFont(size * f).shadow(Color.Black.opacity(0.7f), 1.5f, density = density), Color.White, maxLines = 1,
                minimumScaleFactor = 0.7f, modifier = Modifier.padding(horizontal = (size * 0.12f).dp).offset(y = (-size * 0.04f).dp))
        }
    }
}

@Composable
private fun PCAtomGlyph(atom: PCAtom, size: Float) {
    when (atom) {
        is PCAtom.colour -> Row(horizontalArrangement = Arrangement.spacedBy((size * 0.08f).dp), verticalAlignment = Alignment.CenterVertically) {
            PCShield(atom.c.hex, null, size, atom.c.pattern)
            LuText(atom.c.word, luFont(max(14f, size * 0.3f), FontWeight.Black), colorHex(0x3a2410), maxLines = 1, modifier = Modifier.fixedSize())
        }
        is PCAtom.pet -> LuText(atom.p.emoji, sysFont(size * 0.82f), maxLines = 1)
        is PCAtom.weapon -> LuText(atom.w.emoji, sysFont(size * 0.82f), maxLines = 1)
        PCAtom.even -> PCShield(0x9a7b4f, "EVEN", size)
        PCAtom.odd -> PCShield(0x9a7b4f, "ODD", size)
        is PCAtom.over -> PCShield(0x9a7b4f, "> ${atom.n}", size)
        is PCAtom.under -> PCShield(0x9a7b4f, "< ${atom.n}", size)
    }
}

/** One rule term on an ivory tile; `mark` adds a ✓ / ✗ badge (does this gladiator meet it?). */
@Composable
private fun PCChip(term: PCTerm, size: Float, mark: Boolean?) {
    val wide = term.atom is PCAtom.colour
    Box(Modifier.size((if (wide) size * 1.6f else size).dp, size.dp)) {
        Box(Modifier.fillMaxSize().drawBehind { drawRoundRect(colorHex(Lu.ink), cornerRadius = CornerRadius(size * 0.22f * density)) },
            contentAlignment = Alignment.Center) {
            PCAtomGlyph(term.atom, size * 0.68f)
            if (term.not) {
                // The red "no" ring + slash: red and see-through, so what it forbids still reads.
                val ns = size * 0.84f
                PtCanvas(Modifier.size(ns.dp).graphicsLayer { alpha = 0.8f }) {
                    val c = Offset(ns / 2, ns / 2)
                    drawCircle(colorHex(0xd2322a), ns / 2, c, style = Stroke(ns * 0.09f))
                    colCapsule(c, ns * 0.08f, ns * 0.9f, colorHex(0xd2322a), -45f)
                }
            }
        }
        if (term.not) {
            LuText("NOT", luFont(max(11f, size * 0.15f), Heavy).tracking(1f), Color.White, maxLines = 1,
                modifier = Modifier.align(Alignment.BottomCenter).offset(y = (size * 0.1f).dp).fixedSize()
                    .drawBehind { drawRoundRect(colorHex(0xb02a22), cornerRadius = CornerRadius(size.toFloat() * 99)) }
                    .padding(horizontal = (size * 0.07f).dp, vertical = 1.dp))
        }
        if (mark != null) {
            val ms = size * 0.36f
            Box(Modifier.align(Alignment.TopEnd).offset((size * 0.14f).dp, (-size * 0.14f).dp)) {
                if (mark) ColCheckBadge(ms) else ColXBadge(ms, Lu.coral)
            }
        }
    }
}

@Composable
private fun PCRuleRow(rule: PCRule, size: Float, marks: PCGladiator? = null, joinHex: Int = Lu.gold) {
    val jc = colorHex(joinHex)
    Row(horizontalArrangement = Arrangement.spacedBy((size * 0.16f).dp), verticalAlignment = Alignment.CenterVertically) {
        if (rule.join == PCJoin.xor) LuText("EITHER", luFont(size * 0.2f, Heavy), jc, maxLines = 1, modifier = Modifier.fixedSize())
        rule.terms.forEachIndexed { i, term ->
            if (i > 0) {
                Column(Modifier.fixedSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy((-2).dp)) {
                    if (rule.join != PCJoin.and) LuText("OR", luFont(size * 0.3f, Heavy), jc, maxLines = 1)
                    else {
                        LuText("+", luFont(size * 0.55f), jc, maxLines = 1)
                        LuText("AND", luFont(size * 0.17f, Heavy), jc, maxLines = 1)
                    }
                }
            }
            PCChip(term, size, marks?.let { term.holds(it) })
        }
    }
}

/** The gladiator's face (s × s box centred at [c]): eyes, brows and mouth change with his mood. */
private fun DrawScope.drawPCFace(c: Offset, s: Float, mood: PCMood) {
    val ink = colorHex(0x2a1a10)
    fun arc(cx: Float, cy: Float, w: Float, h: Float) = Path().apply {
        moveTo(cx - w / 2, cy - h / 2); quadraticTo(cx, cy - h / 2 + 2 * h, cx + w / 2, cy - h / 2); close()
    }
    for (k in listOf(-1f, 1f)) {
        val e = Offset(c.x + k * s * 0.18f, c.y + s * 0.04f)
        when (mood) {
            PCMood.dizzy -> { colCapsule(e, s * 0.06f, s * 0.2f, ink, 45f); colCapsule(e, s * 0.06f, s * 0.2f, ink, -45f) }
            PCMood.happy -> rotate(180f, e) { drawPath(arc(e.x, e.y, s * 0.16f, s * 0.07f), ink, style = Stroke(s * 0.06f, cap = StrokeCap.Round)) }
            else -> drawCircle(ink, s * 0.065f, e)
        }
        if (mood == PCMood.walk || mood == PCMood.sneaky) {
            val raised = mood == PCMood.sneaky && k > 0
            colCapsule(Offset(c.x + k * s * 0.18f, c.y - s * (if (raised) 0.14f else 0.09f)), s * 0.2f, s * 0.05f, ink, if (raised) -20f else k * 18)
        }
    }
    val mouth = colorHex(0x8a2a1a)
    when (mood) {
        PCMood.happy -> drawPath(arc(c.x, c.y + s * 0.24f, s * 0.36f, s * 0.14f), mouth)
        PCMood.sad -> {
            val m = Offset(c.x, c.y + s * 0.28f)
            rotate(180f, m) { drawPath(arc(m.x, m.y, s * 0.28f, s * 0.08f), mouth, style = Stroke(s * 0.06f, cap = StrokeCap.Round)) }
            colOval(Offset(c.x + s * 0.24f, c.y + s * 0.18f), s * 0.08f, s * 0.12f, colorHex(0x6ab8f0))
        }
        PCMood.sneaky -> colCapsule(Offset(c.x + s * 0.04f, c.y + s * 0.26f), s * 0.26f, s * 0.05f, mouth, -12f)
        PCMood.dizzy -> drawOval(mouth, Offset(c.x - s * 0.08f, c.y + s * 0.26f - s * 0.06f), Size(s * 0.16f, s * 0.12f), style = Stroke(s * 0.05f))
        PCMood.walk -> colCapsule(Offset(c.x, c.y + s * 0.26f), s * 0.24f, s * 0.05f, mouth)
    }
}

/** A gladiator, drawn: sandalled legs, a tunic, a face that reacts under a crested bronze helmet,
 *  his shield (colour + number) held in front, his weapon raised, and his animal friend at his heels. */
@Composable
private fun PCFigure(g: PCGladiator, mood: PCMood, size: Float, modifier: Modifier = Modifier) {
    val s = size
    val measurer = rememberTextMeasurer()
    Box(modifier.size(s.dp)) {
        PtCanvas(Modifier.size(s.dp)) {
            for (x in listOf(0.43f, 0.57f)) {
                colCapsule(Offset(s * x, s * 0.84f), s * 0.08f, s * 0.26f, colorHex(g.limbHex))
                colCapsule(Offset(s * (x + 0.02f), s * 0.97f), s * 0.12f, s * 0.05f, colorHex(0x7a4a26))
            }
            val tr = Rect(s * 0.5f - s * 0.18f, s * 0.6f - s * 0.18f, s * 0.5f + s * 0.18f, s * 0.6f + s * 0.18f)
            val tunic = Path().apply {
                moveTo(tr.left + tr.width * 0.18f, tr.top); lineTo(tr.right - tr.width * 0.18f, tr.top)
                lineTo(tr.right, tr.bottom); lineTo(tr.left, tr.bottom); close()
            }
            drawPath(tunic, Brush.verticalGradient(listOf(colorHex(0xb8a68a), colorHex(0x8a7458)), tr.top, tr.bottom))
            colCapsule(Offset(s * 0.5f, s * 0.62f), s * 0.34f, s * 0.04f, colorHex(0x6a4a26))
            colCapsule(Offset(s * 0.68f, s * 0.44f), s * 0.07f, s * 0.22f, colorHex(g.limbHex), -30f)
            drawTextPt(measurer, g.weapon.emoji, sysFont(s * 0.28f), Offset(s * 0.78f, s * 0.3f))
            drawCircle(colorHex(g.skinHex), s * 0.12f, Offset(s * 0.5f, s * 0.3f))
            drawPCFace(Offset(s * 0.5f, s * 0.31f), s * 0.24f, mood)
            val hr = s * 0.135f
            val hc = Offset(s * 0.5f, s * 0.28f)
            drawArc(Brush.verticalGradient(listOf(colorHex(0xf2d38a), colorHex(0xb07e30)), hc.y - hr, hc.y + hr), 180f, 180f, true,
                Offset(hc.x - hr, hc.y - hr), Size(hr * 2, hr * 2))
            colCapsule(hc, if (g.helmet == 2) s * 0.4f else s * 0.3f, s * 0.035f, colorHex(0xc9973e))
            // The helmet's top, one of four: a crest, a tall plume, a broad-brimmed knob, a fan of feathers.
            fun crest(top: Float, bottom: Float) = Brush.verticalGradient(listOf(colorHex(g.crestHex), luShade(g.crestHex, -45)), top, bottom)
            when (g.helmet) {
                1 -> rotate(-8f, Offset(s * 0.52f, s * 0.06f)) {
                    val r = Rect(s * 0.52f - s * 0.035f, s * 0.06f - s * 0.12f, s * 0.52f + s * 0.035f, s * 0.06f + s * 0.12f)
                    drawRoundRect(crest(r.top, r.bottom), r.topLeft, r.size, CornerRadius(s * 0.035f))
                }
                2 -> {
                    drawCircle(colorHex(0xc9973e), s * 0.035f, Offset(s * 0.5f, s * 0.15f))
                    val r = Rect(s * 0.5f - s * 0.025f, s * 0.1f - s * 0.045f, s * 0.5f + s * 0.025f, s * 0.1f + s * 0.045f)
                    drawRoundRect(crest(r.top, r.bottom), r.topLeft, r.size, CornerRadius(s * 0.025f))
                }
                3 -> for (a in listOf(-22f, 0f, 22f)) {
                    val r = Rect(s * 0.5f - s * 0.025f, s * 0.085f - s * 0.085f, s * 0.5f + s * 0.025f, s * 0.085f + s * 0.085f)
                    rotate(a, Offset(s * 0.5f, r.bottom)) { drawRoundRect(crest(r.top, r.bottom), r.topLeft, r.size, CornerRadius(s * 0.025f)) }
                }
                else -> {
                    val r = Rect(s * 0.5f - s * 0.13f, s * 0.13f - s * 0.05f, s * 0.5f + s * 0.13f, s * 0.13f + s * 0.05f)
                    val p = Path().apply { moveTo(r.left, r.bottom); quadraticTo(r.center.x, r.top - r.height, r.right, r.bottom); close() }
                    drawPath(p, crest(r.top, r.bottom))
                }
            }
        }
        PCShield(g.colour.hex, g.number?.toString(), s * 0.46f, g.colour.pattern, Modifier.position(s * 0.4f, s * 0.62f))
        g.pet?.let { LuText(it.emoji, sysFont(s * 0.3f), maxLines = 1, modifier = Modifier.position(s * 0.13f, s * 0.86f)) }
    }
}

/** The arena outside the gate: sky, the packed stands, a sandstone wall and the sand. */
@Composable
private fun PCBackdrop() {
    PtCanvas(Modifier.fillMaxSize()) { sz ->
        val w = sz.width
        val h = sz.height
        val skyH = h * 0.07f
        drawRect(Brush.verticalGradient(listOf(colorHex(0x5fa8e0), colorHex(0xa8d4f0)), 0f, skyH), Offset.Zero, Size(w, skyH))
        val standH = h * 0.2f
        val tiers = 4
        val th = standH / tiers
        val colours = listOf(0xe0684f, 0x4fa6cf, 0xf5c542, 0x63b96b, 0xa96fd6, 0xf6ecd4)
        for (t in 0 until tiers) {
            val y = skyH + t * th
            drawRect(colorHex(if (t % 2 == 0) 0xb88a5c else 0xa77a4f), Offset(0f, y), Size(w, th))
            var x = (t % 2) * 7f + 3
            var i = t * 5
            while (x < w) {
                drawOval(colorHex(0xf1c79a), Offset(x, y + th * 0.12f), Size(9f, 9f))
                drawRoundRect(colorHex(colours[(i * 7 + t) % colours.size]), Offset(x - 1, y + th * 0.12f + 8), Size(11f, th * 0.5f), CornerRadius(3f))
                x += 14; i += 1
            }
        }
        val railY = skyH + standH
        drawRect(colorHex(0x7a5232), Offset(0f, railY), Size(w, 6f))
        val wallTop = railY + 6
        val sandH = h * 0.24f
        val wallH = h - wallTop - sandH
        drawRect(Brush.verticalGradient(listOf(colorHex(0xd2ac74), colorHex(0xb08550)), wallTop, wallTop + wallH), Offset(0f, wallTop), Size(w, wallH))
        val bh = 34f
        val bw = 70f
        var y = 0f
        var row = 0
        while (y < wallH) {
            drawLine(Color.Black.opacity(0.1f), Offset(0f, wallTop + y), Offset(w, wallTop + y), 2f)
            var x = if (row % 2 == 0) 0f else bw / 2
            while (x < w) {
                drawLine(Color.Black.opacity(0.08f), Offset(x, wallTop + y), Offset(x, wallTop + min(wallH, y + bh)), 2f)
                x += bw
            }
            y += bh; row += 1
        }
        drawRect(Brush.verticalGradient(listOf(colorHex(0xe6c98f), colorHex(0xd2ad6e)), h - sandH, h), Offset(0f, h - sandH), Size(w, sandH))
    }
}

/** A clue card for the secret-rule wall: the animal and the weapon across the top, the shield below. */
@Composable
private fun PCMini(g: PCGladiator, width: Float, height: Float, ok: Boolean) {
    Column(
        Modifier.size(width.dp, height.dp)
            .drawBehind {
                val k = density
                drawRoundRect(colorHex(Lu.ink).opacity(0.92f), cornerRadius = CornerRadius(10 * k))
                drawRoundRect(colorHex(if (ok) Lu.mint else Lu.coral), cornerRadius = CornerRadius(10 * k), style = Stroke(2.5f * k))
            }
            .padding(vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            LuText(g.pet?.emoji ?: "", sysFont(width * 0.4f), maxLines = 1)
            Spacer(Modifier.weight(1f))
            LuText(g.weapon.emoji, sysFont(width * 0.36f), maxLines = 1)
        }
        PCShield(g.colour.hex, g.number?.toString(), height * 0.56f, g.colour.pattern)
    }
}

/** The arch: straight sides and a round top (w × h at x, y). */
private fun pcArch(x: Float, y: Float, w: Float, h: Float): Path = Path().apply {
    val rad = w / 2
    moveTo(x, y + h); lineTo(x, y + rad)
    arcTo(Rect(x, y, x + w, y + w), 180f, 180f, false)
    lineTo(x + w, y + h); close()
}

/** The arena gate: a dark arch, the portcullis (raised when open) and a sandstone rim. */
@Composable
private fun PCGate(open: Boolean, w: Float, h: Float, modifier: Modifier) {
    val lift by animateFloatAsState(if (open) 1f else 0f, if (open) easeOut(0.3) else easeOut(0.25), label = "gate")
    PtCanvas(modifier.size(w.dp, h.dp)) {
        val arch = pcArch(0f, 0f, w, h)
        drawPath(arch, Brush.verticalGradient(listOf(colorHex(0x0d0718), colorHex(0x2a1a10)), 0f, h))
        clipPath(arch) {
            val dy = -h * 0.86f * lift
            val bars = Path().apply {
                val cols = 5
                val rows = 6
                for (i in 0 until cols) {
                    val x = w * (i + 0.5f) / cols
                    moveTo(x, dy); lineTo(x, dy + h)
                }
                for (j in 1 until rows) {
                    val y = dy + h * j / rows
                    moveTo(0f, y); lineTo(w, y)
                }
            }
            drawPath(bars, colorHex(0x4a4656), style = Stroke(w * 0.07f, cap = StrokeCap.Round))
            drawPath(bars, colorHex(0x8d8899), style = Stroke(w * 0.02f))
        }
        drawPath(arch, Brush.verticalGradient(listOf(colorHex(0xe2c48e), colorHex(0x9c7442)), 0f, h), style = Stroke(w * 0.13f))
    }
}

// MARK: - View

@Composable
fun PortaCustosView(onClose: () -> Unit) {
    val model = remember { PortaModel() }
    ArcadeShell(
        model,
        GameID.portaCustos.spec ?: GameSpec("Porta Custos", "", "", GameID.portaCustos),
        accent = Lu.grape,
        onClose = onClose,
        backdrop = { PCBackdrop() },
    ) {
        Column(Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            HUDSpace(56f)
            PCPlaque(model)
            PCArena(model, Modifier.weight(1f).heightIn(min = 200.dp).fillMaxWidth())
            Box(Modifier.fillMaxWidth().height(74.dp)) { PCStrip(model) }
            PCButtons(model)
        }
    }
}

@Composable
private fun PCPlaque(model: PortaModel) {
    val glow by animateFloatAsState(if (model.studying) 1f else 0f, easeOut(if (model.studying) 0.2 else 0.3), label = "study")
    Box(Modifier.fillMaxWidth().height((if (model.hidden) 200 else 176).dp)) {
        Column(
            Modifier.fillMaxSize()
                .dropShadow(RoundedCornerShape(14.dp), Color.Black.opacity(0.35f), 6.dp, y = 4.dp)
                .drawBehind {
                    val k = density
                    drawRoundRect(Brush.verticalGradient(listOf(colorHex(0x6a4a34), colorHex(0x4a3224))), cornerRadius = CornerRadius(14 * k))
                    drawRoundRect(colorHex(0xd9a84a), Offset(1.5f * k, 1.5f * k), Size(size.width - 3 * k, size.height - 3 * k), CornerRadius(12.5f * k), style = Stroke(3 * k))
                    drawRoundRect(colorHex(0xd9a84a).opacity(0.4f), Offset(5.5f * k, 5.5f * k), Size(size.width - 11 * k, size.height - 11 * k), CornerRadius(10 * k), style = Stroke(1 * k))
                }
                .drawWithContent {
                    drawContent()
                    if (glow > 0f) {
                        val k = density
                        val p = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(14 * k))) }
                        drawContext.canvas.saveLayer(Rect(-30 * k, -30 * k, size.width + 30 * k, size.height + 30 * k),
                            androidx.compose.ui.graphics.Paint().apply { alpha = glow })
                        colShadow(p, colorHex(Lu.gold), 8 * k, stroke = 5 * k)
                        drawPath(p, colorHex(Lu.gold), style = Stroke(5 * k))
                        drawContext.canvas.restore()
                    }
                }
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (model.hidden) {
                PCPlaqueTitle("🕵️", "Secret rule")
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                    val wd = maxWidth.value
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        PCClueRow(model, true, wd)
                        PCClueRow(model, false, wd)
                    }
                }
            } else {
                PCPlaqueTitle("🚪", "Only let in")
                key(model.ruleVersion) {
                    val appear = remember { Animatable(0f) }
                    LaunchedEffect(Unit) { appear.animateTo(1f, swiftSpring(0.4, 0.55)) }
                    Box(Modifier.graphicsLayer { val s = 0.4f + 0.6f * appear.value; scaleX = s; scaleY = s; alpha = appear.value.coerceIn(0f, 1f) }
                        .semantics { contentDescription = "Only let in gladiators with " + model.rule.spoken }) {
                        PCRuleRow(model.rule, if (model.rule.terms.size == 1) 104f else (if (model.rule.join == PCJoin.xor) 76f else 84f))
                    }
                }
                Spacer(Modifier.weight(1f))
                if (model.rule.join != PCJoin.and) {
                    LuText(if (model.rule.join == PCJoin.xor) "one or the other — NOT both" else "this one, that one, or both",
                        luFont(14f, Heavy), colorHex(0xfff4dc), maxLines = 1, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        AnimatedVisibility(model.studying, Modifier.align(Alignment.BottomCenter).offset(y = 9.dp),
            enter = scaleIn(easeOut(0.2)) + fadeIn(easeOut(0.2)), exit = scaleOut(easeOut(0.3)) + fadeOut(easeOut(0.3))) {
            LuText("NEW RULE", luFont(12f, Heavy).tracking(1.5f), colorHex(Lu.inkDark), maxLines = 1,
                modifier = Modifier.drawBehind { drawRoundRect(colorHex(Lu.gold), cornerRadius = CornerRadius(size.height / 2)) }
                    .padding(horizontal = 8.dp, vertical = 3.dp))
        }
    }
}

@Composable
private fun PCPlaqueTitle(icon: String, title: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        LuText(icon, sysFont(18f), maxLines = 1)
        LuText(title.uppercase(), luSerif(15f, Heavy).tracking(2f), colorHex(Lu.gold), maxLines = 1)
    }
}

/** A row of clue cards, as big as five across the plaque allow. */
@Composable
private fun PCClueRow(model: PortaModel, ok: Boolean, width: Float) {
    val w = min(76f, (width - 26 - 4 * 4) / 5)
    Row(Modifier.fillMaxWidth().height((w * 1.18f + 2).dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(26.dp), contentAlignment = Alignment.Center) {
            if (ok) ColCheckBadge(22f) else ColXBadge(22f, Lu.coral)
        }
        for (c in model.clues.filter { it.admitted == ok }) {
            key(c.g.id) {
                val appear = remember { Animatable(if (c.example) 1f else 0f) }
                LaunchedEffect(Unit) { appear.animateTo(1f, swiftSpring(0.35, 0.7)) }
                Box(Modifier.graphicsLayer { scaleX = appear.value; scaleY = appear.value; alpha = appear.value.coerceIn(0f, 1f) }) {
                    PCMini(c.g, w, w * 1.18f, ok)
                }
            }
        }
    }
}

/** The verdict strip — the rule ticked against the gladiator who just reached the gate. */
@Composable
private fun PCStrip(model: PortaModel) {
    val o0 = model.outcome
    val last = remember { mutableStateOf(o0) }
    if (o0 != null) last.value = o0
    AnimatedVisibility(o0 != null, Modifier.fillMaxSize(),
        enter = scaleIn(swiftSpring(0.3, 0.7), 0.8f) + fadeIn(swiftSpring(0.3, 0.7)),
        exit = scaleOut(easeOut(0.25), 0.8f) + fadeOut(easeOut(0.25))) {
        val o = last.value ?: return@AnimatedVisibility
        val tint = if (o.right) Lu.mint else Lu.coral
        Row(
            Modifier.fillMaxSize()
                .drawBehind {
                    val k = density
                    drawRoundRect(colorHex(tint).opacity(0.16f), cornerRadius = CornerRadius(16 * k))
                    drawRoundRect(colorHex(tint), Offset(k, k), Size(size.width - 2 * k, size.height - 2 * k), CornerRadius(15 * k),
                        style = answerStroke(if (o.right) AnswerVerdict.right else AnswerVerdict.wrong, 2 * k))
                }
                .semantics { contentDescription = (if (o.timedOut) "Too slow. " else (if (o.right) "Right. " else "Wrong. ")) + (if (o.shouldEnter) "He may come in." else "He must stay out.") }
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
        ) {
            if (o.timedOut) {
                LuText("⏰ Too slow — no point", luFont(18f, Heavy), colorHex(Lu.inkDark), maxLines = 1, minimumScaleFactor = 0.7f,
                    modifier = Modifier.weight(1f, fill = false))
            } else if (model.hidden && !o.reveal) {
                LuText("✓", luFont(34f), colorHex(Lu.mint), maxLines = 1)
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (o.reveal) LuText("THE RULE", luFont(12f, Heavy).tracking(1.5f), colorHex(0x5a3414), maxLines = 1)
                    PCRuleRow(model.rule, if (o.reveal) 42f else 48f, o.walker, 0x8a5a1a)
                }
                if (model.rule.join != PCJoin.xor) ColArrowGlyph(1, 20f, colorHex(0x5a3414).opacity(0.7f))
            }
            LuText(if (o.shouldEnter) "🚪 IN" else "⛔ OUT", luFont(22f), colorHex(Lu.inkDark), maxLines = 1, minimumScaleFactor = 0.7f,
                modifier = Modifier
                    .graphicsLayer { val s = if (o.right) 1f else 1.08f; scaleX = s; scaleY = s }
                    .answerMark(if (o.timedOut) null else (if (o.right) AnswerVerdict.right else AnswerVerdict.wrong), 24.dp, inset = 8.dp)
                    .drawBehind { drawRoundRect(colorHex(tint), cornerRadius = CornerRadius(size.height / 2)) }
                    .padding(horizontal = 12.dp, vertical = 8.dp))
        }
    }
}

@Composable
private fun PCButtons(model: PortaModel) {
    val live = model.decision == null && model.walker != null && model.phase == ArcadeModel.Phase.playing
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        PCBigButton("🚪", "OPEN", Lu.mint, live, "Open the gate", "pc.open", Modifier.weight(1f)) { model.decide(true) }
        PCBigButton("✋", "SHUT", Lu.coral, live, "Keep the gate shut", "pc.shut", Modifier.weight(1f)) { model.decide(false) }
    }
}

@Composable
private fun PCBigButton(icon: String, title: String, hex: Int, enabled: Boolean, label: String, tag: String, modifier: Modifier, action: () -> Unit) {
    // .opacity(0.45) + .disabled. SwiftUI's opacity fades each drawn piece on its own (no compositing
    // group): the dark base shows through the dimmed face, so a disabled button reads deeper, not
    // paler. [la] goes on every piece, not on one layer.
    val la = if (enabled) 1f else 0.45f * PLAIN_DISABLED_ALPHA
    Row(
        modifier.heightIn(min = 84.dp)
            .drawBehind {
                val k = density
                val r = CornerRadius(20 * k)
                drawRoundRect(luShade(hex, -70), Offset(0f, 5 * k), size, r, alpha = la)
                drawRoundRect(Brush.verticalGradient(listOf(luShade(hex, 30), colorHex(hex))), cornerRadius = r, alpha = la)
                drawRoundRect(Color.White.opacity(0.35f), Offset(k, k), Size(size.width - 2 * k, size.height - 2 * k), CornerRadius(19 * k), style = Stroke(2 * k), alpha = la)
            }
            .testTag(tag).tap(label, enabled = enabled, onClick = action),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
    ) {
        LuText(icon, sysFont(34f), maxLines = 1, modifier = Modifier.graphicsLayer { alpha = la })
        LuText(title, luFont(26f), colorHex(Lu.inkDark).copy(alpha = la), maxLines = 1)
    }
}

/** The arena wall, the gate and the marching gladiator. */
@Composable
private fun PCArena(model: PortaModel, modifier: Modifier) {
    val bleed = LocalLudusColumnBleed.current
    val xa = remember { Animatable(0f) }
    LaunchedEffect(model.move) {
        val m = model.move
        when (m.curve) {
            PCCurve.snap -> xa.snapTo(m.to)
            PCCurve.easeOut -> xa.animateTo(m.to, easeOut(m.dur))
            PCCurve.linear -> xa.animateTo(m.to, linear(m.dur))
            PCCurve.easeIn -> xa.animateTo(m.to, easeIn(m.dur))
            PCCurve.spring -> xa.animateTo(m.to, swiftSpring(0.4, 0.42))
        }
    }
    BoxWithConstraints(modifier.shellFrame { model.arenaFrame = it }) {
        val w = maxWidth.value
        val h = maxHeight.value
        val gateW = min(112f, w * 0.29f)
        // The gate and the gladiator are sized for an arena at most 345 tall, so a taller phone
        // shows the same gate (more wall above it), not a bigger one.
        val hs = min(h, 345f)
        val gateH = hs * 0.78f
        val footY = h * 0.86f
        val gateX = w - gateW / 2 - 8
        val fig = min(150f, hs * 0.56f)
        val start = -fig * 0.35f
        val stop = gateX - gateW / 2 - fig * 0.36f
        // The sand: from the gladiator's feet down past the buttons to the screen's edge.
        val sandH = h * 0.28f + 420
        Box(Modifier.position(w / 2, h * 0.72f + sandH / 2).requiredSize((w + 60 + bleed * 2).dp, sandH.dp).drawBehind {
            drawRect(Brush.verticalGradient(listOf(colorHex(0xe6c98f), colorHex(0xc99e62))))
            drawRect(colorHex(0x9c7444), Offset.Zero, Size(size.width, 4 * density))
        })
        val g = model.walker
        if (g != null) {
            key(g.id) {
                val tilt by animateFloatAsState(if (model.mood == PCMood.dizzy || model.mood == PCMood.sad) -12f else 0f, swiftSpring(0.3, 0.5), label = "tilt")
                val fade by animateFloatAsState(if (model.leaving) 0f else 1f, easeIn(0.3), label = "leave")
                val density = LocalDensity.current.density
                Box(
                    Modifier
                        .positionBy {
                            val x = xa.value
                            Offset(start + (stop - start) * x, footY - fig / 2 - abs(sin(x * 15 * g.cadence)) * 7 / g.cadence)
                        }
                        .graphicsLayer {
                            val x = xa.value
                            val inside = max(0f, x - 1.02f)        // past the bars: shrink into the dark
                            val sc = 1 - inside * 0.9f
                            scaleX = sc; scaleY = sc; transformOrigin = TransformOrigin(0.5f, 1f)
                            rotationZ = sin(x * 30 * g.cadence) * 3
                            alpha = (1 - min(1f, inside / 0.35f)) * fade
                        }
                        .graphicsLayer { scaleX = g.build; scaleY = g.build; transformOrigin = TransformOrigin(0.5f, 1f) }
                        .graphicsLayer { rotationZ = tilt }
                        .size(fig.dp)
                        .drawBehind {
                            colOval(Offset(size.width / 2, size.height - fig * 0.05f * density + fig * 0.04f * density),
                                fig * 0.8f * density, fig * 0.1f * density, Color.Black.opacity(0.22f))
                        },
                ) {
                    PCFigure(g, model.mood, fig)
                }
            }
        }
        PCGate(model.gateOpen, gateW, gateH, Modifier.position(gateX, footY - gateH / 2 + 4))
        // Dust kicked up where he bounced off the bars.
        if (model.bonks > 0) key(model.bonks) {
            FeelDust(Modifier.position(gateX - gateW / 2 - 6, footY - 6), colorHex(0xd8bc86), 9, 70f, 30f, 30f, model.bonks)
        }
        AnimatedVisibility(model.mood == PCMood.dizzy || model.mood == PCMood.sad, Modifier.position(stop + fig * 0.1f, footY - fig * 1.08f),
            enter = scaleIn(swiftSpring(0.3, 0.5), 0.2f) + fadeIn(swiftSpring(0.3, 0.5)),
            exit = scaleOut(swiftSpring(0.3, 0.5), 0.2f) + fadeOut(swiftSpring(0.3, 0.5))) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                LuText("💫", sysFont(34f), maxLines = 1)
                LuText("BONK!", luFont(22f), colorHex(Lu.inkDark), maxLines = 1)
            }
        }
        AnimatedVisibility(model.asking, Modifier.position(max(80f, start + (stop - start) * 0.9f), footY - fig * 1.1f),
            enter = scaleIn(swiftSpring(0.3, 0.6), 0.3f) + fadeIn(swiftSpring(0.3, 0.6)),
            exit = scaleOut(swiftSpring(0.3, 0.6), 0.3f) + fadeOut(swiftSpring(0.3, 0.6))) {
            LuText("May I come in?", luFont(16f, Heavy), colorHex(Lu.inkDark), maxLines = 1,
                modifier = Modifier.fixedSize()
                    .dropShadow(RoundedCornerShape(50), Color.Black.opacity(0.25f), 3.dp, y = 2.dp)
                    .drawBehind { drawRoundRect(Color.White, cornerRadius = CornerRadius(size.height / 2)) }
                    .padding(horizontal = 10.dp, vertical = 6.dp))
        }
        AnimatedVisibility(model.mood == PCMood.happy, Modifier.position(gateX, footY - gateH - 6),
            enter = scaleIn(swiftSpring(0.3, 0.5), 0.2f) + fadeIn(swiftSpring(0.3, 0.5)),
            exit = scaleOut(swiftSpring(0.3, 0.5), 0.2f) + fadeOut(swiftSpring(0.3, 0.5))) {
            LuText("🎉", sysFont(40f), maxLines = 1)
        }
    }
}
