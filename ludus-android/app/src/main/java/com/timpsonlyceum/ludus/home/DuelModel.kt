package com.timpsonlyceum.ludus.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.timpsonlyceum.ludus.core.Haptics
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.LudusProfile
import com.timpsonlyceum.ludus.core.LudusProfiles
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.SfxKind
import kotlin.math.abs

// MARK: - Duel in the Arena — the rules (DuelModel.swift)
//
// Two children at opposite ends of a flat tablet race to answer arithmetic. Each round both get a
// question at THEIR OWN difficulty (a 6-year-old on "+ − to 10" can duel a 10-year-old on "× all
// tables"); the first to answer their own question right takes the point. A wrong tap locks that
// player out for a moment (no button mashing) and stays crossed out for the round. First to
// `target` points (shields on the spina) wins the duel.
//
// Social only: a duel pays no denarii and earns no laurels, so it can't be farmed. The prize is the
// victory screen.
//
// DEBUG hooks: LUDUS_DUEL_SEED=n (deterministic questions — the same ones as iOS: the generator, and
// Swift's ranged-random, Bool.random and shuffle algorithms, are ported bit for bit), LUDUS_DUEL_TO=n
// (points to win), LUDUS_DUEL_DEMO=play|won (skip setup straight to a mid-duel or a finished one),
// LUDUS_DUEL_GAP, LUDUS_DUEL_LOCK (seconds).

enum class DuelSide(val rawValue: String) {
    top("top"), bottom("bottom");
    val other: DuelSide get() = if (this == top) bottom else top
}

/** The four challenges, shown by what's in them (a picture and the sums) — never by rank names.
 *  `rank` is only a stable id (UI tests). */
enum class DuelLevel(val rawValue: Int) {
    tiro(0), legionary(1), centurion(2), consul(3);

    val rank: String get() = listOf("Tiro", "Legionary", "Centurion", "Consul")[rawValue]
    val label: String get() = listOf("+ − to 10", "+ − to 20", "× 2, 5, 10", "× all tables")[rawValue]
    val icon: String get() = listOf("🍎", "🍇", "✋", "🔥")[rawValue]
    /** A short example of what the challenge asks. */
    val sample: String get() = listOf("3 + 4", "12 − 5", "5 × 6", "7 × 8")[rawValue]
    /** Little ones get three answers to choose from; everyone else four. */
    val choices: Int get() = if (this == tiro) 3 else 4

    fun question(rng: DuelRNG): DuelQuestion {
        fun r(lo: Int, hi: Int) = rng.int(lo, hi)
        val a: Int; val b: Int; val op: String; val ans: Int
        when (this) {
            tiro -> if (rng.bool()) { a = r(1, 9); b = r(1, 10 - a); op = "+"; ans = a + b }
                    else { a = r(2, 10); b = r(1, a); op = "−"; ans = a - b }
            legionary -> if (rng.bool()) { a = r(3, 17); b = r(maxOf(2, 11 - a), 20 - a); op = "+"; ans = a + b }
                    else { a = r(11, 20); b = r(2, a - 1); op = "−"; ans = a - b }
            centurion -> {
                val tables = listOf(2, 5, 10)
                val t = tables[rng.below(tables.size)]
                val n = r(1, 10)
                if (rng.bool()) { a = t; b = n } else { a = n; b = t }
                op = "×"; ans = a * b
            }
            consul -> { a = r(2, 12); b = r(2, 12); op = "×"; ans = a * b }
        }
        // Near misses a child might really make: off by one or two, a table step off, a ten off,
        // the wrong operation.
        val near: MutableList<Int>
        if (op == "×") {
            near = mutableListOf(a * (b + 1), a * (b - 1), (a + 1) * b, (a - 1) * b, ans + 1, ans - 1, a + b, ans + 10, ans - 10)
        } else {
            near = mutableListOf(ans + 1, ans - 1, ans + 2, ans - 2, if (op == "+") abs(a - b) else a + b)
            if (this == legionary) near += listOf(ans + 10, ans - 10)
        }
        val opts = mutableListOf(ans)
        for (v in rng.shuffled(near)) if (v >= 0 && v !in opts && opts.size < choices) opts.add(v)
        var k = 3
        while (opts.size < choices) { if (ans + k !in opts) opts.add(ans + k); k += 1 }
        return DuelQuestion("$a $op $b", ans, rng.shuffled(opts))
    }
}

data class DuelQuestion(val prompt: String, val answer: Int, val options: List<Int>)

/**
 * SplitMix64: a seedable generator, so a DEBUG run replays the same questions — with Swift's own
 * algorithms on top (Lemire's `next(upperBound:)`, `Bool.random`, the forward Fisher–Yates shuffle),
 * so a seed gives the very questions iOS gives.
 */
class DuelRNG(seed: ULong) {
    private var state: ULong = seed

    fun next(): ULong {
        state += 0x9e3779b97f4a7c15uL
        var z = state
        z = (z xor (z shr 30)) * 0xbf58476d1ce4e5b9uL
        z = (z xor (z shr 27)) * 0x94d049bb133111ebuL
        return z xor (z shr 31)
    }

    /** The high and low words of a full 64 × 64 multiply (`multipliedFullWidth`). */
    private fun mulFull(a: ULong, b: ULong): Pair<ULong, ULong> {
        val mask = 0xffffffffuL
        val a0 = a and mask; val a1 = a shr 32
        val b0 = b and mask; val b1 = b shr 32
        val p00 = a0 * b0; val p01 = a0 * b1; val p10 = a1 * b0; val p11 = a1 * b1
        val mid = (p00 shr 32) + (p01 and mask) + (p10 and mask)
        val hi = p11 + (p01 shr 32) + (p10 shr 32) + (mid shr 32)
        val lo = (mid shl 32) or (p00 and mask)
        return hi to lo
    }

    /** Swift `next(upperBound:)` (Lemire's nearly divisionless method). */
    fun next(upperBound: ULong): ULong {
        var random = next()
        var m = mulFull(random, upperBound)
        if (m.second < upperBound) {
            val t = (0uL - upperBound) % upperBound
            while (m.second < t) {
                random = next()
                m = mulFull(random, upperBound)
            }
        }
        return m.first
    }

    /** `Int.random(in: lo...hi, using:)` */
    fun int(lo: Int, hi: Int): Int = lo + next((hi - lo).toULong() + 1uL).toInt()
    /** `Int.random(in: 0..<n, using:)` */
    fun below(n: Int): Int = next(n.toULong()).toInt()
    /** `Bool.random(using:)` */
    fun bool(): Boolean = ((next() shr 17) and 1uL) == 0uL
    /** `shuffled(using:)` */
    fun <T> shuffled(list: List<T>): List<T> {
        val a = list.toMutableList()
        if (a.size <= 1) return a
        var amount = a.size
        var i = 0
        while (amount > 1) {
            val j = below(amount)
            amount -= 1
            val tmp = a[i]; a[i] = a[i + j]; a[i + j] = tmp
            i += 1
        }
        return a
    }
}

data class DuelPlayer(
    val name: String,
    val emblem: String,
    val wax: Int,
    val profileID: String? = null,
    val level: DuelLevel,
    val ready: Boolean = false,
    val score: Int = 0,
    val q: DuelQuestion? = null,
    /** Option indices tapped wrong this round (crossed out until the next question). */
    val wrong: Set<Int> = emptySet(),
    val locked: Boolean = false,
    /** Bumped on every lockout, so the view restarts its countdown ring. */
    val lockID: Int = 0,
    val lastPrompt: String = "",
)

sealed class DuelPhase {
    data object setup : DuelPhase()
    data class countdown(val n: Int) : DuelPhase()          // 3, 2, 1, then 0 = "GO!"
    data object playing : DuelPhase()
    data class roundOver(val side: DuelSide) : DuelPhase()  // who took the point
    data class won(val side: DuelSide) : DuelPhase()
}

class DuelModel {
    var top by mutableStateOf(DuelPlayer("Player 2", "🦅", 0x2f6fb0, level = DuelLevel.legionary))
    var bottom by mutableStateOf(DuelPlayer("Player 1", "🦁", 0xb3262d, level = DuelLevel.legionary))
    var phase by mutableStateOf<DuelPhase>(DuelPhase.setup)
        private set
    var round by mutableIntStateOf(0)
        private set
    var paused by mutableStateOf(false)
    private var target = 7
    /** The pause between rounds, answer showing (seconds). DEBUG: LUDUS_DUEL_GAP. */
    private var roundGap = 1.6
    /** Invalidates scheduled steps (lock expiry, next round) after a rematch. */
    private var epoch = 0
    private var rng = DuelRNG(kotlin.random.Random.nextLong().toULong().let { if (it == 0uL) 1uL else it })

    companion object {
        /** How long a wrong tap locks a player out. DEBUG: LUDUS_DUEL_LOCK. */
        val lockSeconds: Double get() = LudusDebug.double("LUDUS_DUEL_LOCK")?.takeIf { it > 0 } ?: 1.5
    }

    init {
        val all = LudusProfiles.all
        val current = LudusProfiles.current ?: all.firstOrNull()
        // Player 1 sits at the bottom (the tablet's "home" end). With two or more players saved, each
        // end starts as a different child; otherwise the guest seats get a lion and an eagle.
        if (current != null) {
            bottom = DuelPlayer(current.name, LudusProfiles.emblems[current.emblem % LudusProfiles.emblems.size],
                LudusProfiles.waxes[current.wax % LudusProfiles.waxes.size], current.id, DuelLevel.legionary)
        }
        all.firstOrNull { it.id != current?.id }?.let { you ->
            top = DuelPlayer(you.name, LudusProfiles.emblems[you.emblem % LudusProfiles.emblems.size],
                LudusProfiles.waxes[you.wax % LudusProfiles.waxes.size], you.id, DuelLevel.legionary)
        }
        if (top.wax == bottom.wax) top = top.copy(wax = if (bottom.wax == 0x2f6fb0) 0xb3262d else 0x2f6fb0)
        LudusDebug.env("LUDUS_DUEL_SEED")?.trim()?.toULongOrNull()?.let { rng = DuelRNG(it) }
        LudusDebug.int("LUDUS_DUEL_TO")?.takeIf { it > 0 }?.let { target = it }
        LudusDebug.double("LUDUS_DUEL_GAP")?.takeIf { it > 0 }?.let { roundGap = it }
        when (LudusDebug.env("LUDUS_DUEL_DEMO")) {
            "play" -> {
                top = top.copy(level = DuelLevel.consul, score = 3); bottom = bottom.copy(level = DuelLevel.tiro, score = 4)
                deal(); phase = DuelPhase.playing
            }
            "won" -> {
                top = top.copy(level = DuelLevel.consul, score = 4); bottom = bottom.copy(level = DuelLevel.tiro, score = target)
                phase = DuelPhase.won(DuelSide.bottom)
            }
        }
    }

    val targetPoints: Int get() = target

    operator fun get(side: DuelSide): DuelPlayer = if (side == DuelSide.top) top else bottom
    operator fun set(side: DuelSide, p: DuelPlayer) { if (side == DuelSide.top) top = p else bottom = p }

    // MARK: Setup

    fun choose(side: DuelSide, level: DuelLevel) {
        if (phase != DuelPhase.setup || this[side].ready) return
        this[side] = this[side].copy(level = level)
        Sfx.play(SfxKind.tick, 0.6f); Haptics.light()
    }

    /** Seat a saved player at this end (never the same child at both ends). */
    fun choose(side: DuelSide, profile: LudusProfile) {
        if (phase != DuelPhase.setup || this[side].ready || this[side.other].profileID == profile.id) return
        this[side] = this[side].copy(profileID = profile.id, name = profile.name,
            emblem = LudusProfiles.emblems[profile.emblem % LudusProfiles.emblems.size],
            wax = LudusProfiles.waxes[profile.wax % LudusProfiles.waxes.size])
        Sfx.play(SfxKind.tick, 0.6f); Haptics.light()
    }

    fun toggleReady(side: DuelSide) {
        if (phase != DuelPhase.setup) return
        this[side] = this[side].copy(ready = !this[side].ready)
        Sfx.play(if (this[side].ready) SfxKind.pop else SfxKind.tick); Haptics.tap(0.5)
        if (top.ready && bottom.ready) countdown(3)
    }

    private fun countdown(n: Int) {
        phase = DuelPhase.countdown(n)
        Sfx.play(if (n == 0) SfxKind.whoosh else SfxKind.tick)
        val e = epoch
        Main.after(if (n == 0) 0.5 else 0.7) {
            if (epoch != e || phase !is DuelPhase.countdown) return@after
            // DEBUG LUDUS_COUNT_HOLD=n: the 3-2-1 stops on n, for a screenshot (as in the games).
            LudusDebug.int("LUDUS_COUNT_HOLD")?.let { h -> if (n <= h) return@after }
            if (n > 0) countdown(n - 1) else { deal(); phase = DuelPhase.playing }
        }
    }

    // MARK: Play

    private fun deal() {
        round += 1
        for (s in DuelSide.entries) {
            var q = this[s].level.question(rng)
            var tries = 0
            while (q.prompt == this[s].lastPrompt && tries < 6) { q = this[s].level.question(rng); tries += 1 }
            this[s] = this[s].copy(q = q, lastPrompt = q.prompt, wrong = emptySet(), locked = false)
        }
    }

    /** A press on one of `side`'s answers. Both ends can press at once; whichever right answer
     *  reaches here first takes the round. `round` is the round the pressed stone was dealt in: a
     *  press on a stone from a round that has already moved on is ignored. */
    fun tap(side: DuelSide, option: Int, round: Int? = null) {
        if (round != null && round != this.round) return
        val me = this[side]
        val q = me.q ?: return
        if (phase != DuelPhase.playing || paused || me.locked || option !in q.options.indices || option in me.wrong) return
        if (q.options[option] == q.answer) {
            this[side] = me.copy(score = me.score + 1)
            phase = DuelPhase.roundOver(side)
            Sfx.play(SfxKind.correct(this[side].score)); Haptics.success()
            val e = epoch
            Main.after(roundGap) {
                if (epoch != e) return@after
                if (this[side].score >= target) {
                    phase = DuelPhase.won(side)
                    Sfx.play(SfxKind.win)
                } else {
                    deal(); phase = DuelPhase.playing
                }
            }
        } else {
            val id = me.lockID + 1
            this[side] = me.copy(wrong = me.wrong + option, locked = true, lockID = id)
            Sfx.play(SfxKind.wrong, 0.7f); Haptics.error()
            val e = epoch
            Main.after(lockSeconds) {
                if (epoch != e || this[side].lockID != id) return@after
                this[side] = this[side].copy(locked = false)
            }
        }
    }

    /** Back to the challenge picker (so the one who lost can pick an easier challenge), scores cleared. */
    fun rematch() {
        epoch += 1
        for (s in DuelSide.entries) {
            this[s] = this[s].copy(score = 0, ready = false, q = null, wrong = emptySet(), locked = false)
        }
        paused = false
        phase = DuelPhase.setup
        Sfx.play(SfxKind.tick)
    }
}
