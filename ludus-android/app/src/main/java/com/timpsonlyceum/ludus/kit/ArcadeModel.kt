package com.timpsonlyceum.ludus.kit

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import com.timpsonlyceum.ludus.core.GameGoal
import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.core.Haptics
import com.timpsonlyceum.ludus.core.LibraryVoice
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.LudusEconomy
import com.timpsonlyceum.ludus.core.LudusPace
import com.timpsonlyceum.ludus.core.LudusPlays
import com.timpsonlyceum.ludus.core.LudusProgress
import com.timpsonlyceum.ludus.core.LudusStore
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.core.Medal
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.roundInt
import com.timpsonlyceum.ludus.core.SfxKind
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

// MARK: - GameKit — the shared arcade run + the advancement system (GameKit.swift)
//
// Every Ludus game is endless, but each has LEVELS ("Gradus I, II, III …") and a reachable goal so
// a child can WIN it: a run climbs one level per `perLevel` correct answers; reaching the game's
// `won` level earns the BRONZE laurel; `silver` and `gold` levels earn the higher laurels; reached
// laurel levels become start options. Hearts: 3, one back every `heartEvery` right answers or on a
// level-up. Level I is practice (a miss costs no heart). A miss shows the right answer.
//
// A game = an `ArcadeModel` subclass (calls `hit()` / `miss()` / `finish(_:)`, reads `level` /
// `d`) + its play composable inside `ArcadeShell`. Pausing (✕, or the app leaving the foreground)
// sets `phase = paused`, so every `phase == playing` guard stops; resuming deals a fresh board via
// `onBegin()`. A laurel won mid-run sets `phase = celebrating` (the same guards hold).
//
// Swift → Kotlin: every `@Published var x` is Compose state here (`var x by mutableStateOf(…)`), so
// only composables that READ it recompose. A subclass publishes its own state the same way:
//   @Published var stage: Stage = .aiming   →   var stage by mutableStateOf(Stage.aiming)
// Never write state per frame (see GameClock.kt).

/** What a finished run achieved (drives the game-over card). */
data class ArcadeResult(
    val reason: String,
    val score: Int, val best: Int, val den: Int,
    val level: Int, val startLevel: Int,
    val newBest: Boolean,
    val medalBefore: Medal, val medalAfter: Medal,
    /** The highest level ever reached in this game before this run, and after it. */
    val bestBefore: Int = 0, val bestAfter: Int = 0,
    /** The run ended because the hearts ran out (rather than the child leaving). */
    val outOfHearts: Boolean = false,
    /** The best laurel already celebrated mid-run (its own moment, `LaurelMoment`). */
    val medalCelebrated: Medal = Medal.none,
    /** The longest run of right answers in a row this run (the card shows it from ×3). */
    val bestStreak: Int = 0,
) {
    val newMedal: Boolean get() = medalAfter > medalBefore
    /** A laurel won this run that the game-over card still has to announce. */
    val freshMedal: Boolean get() = medalAfter > maxOf(medalBefore, medalCelebrated)
    val newBestLevel: Boolean get() = bestAfter > bestBefore && bestBefore > 0
}

/** What the game pays out, in denarii (`ArcadeModel.payout(_:)`). */
enum class PayoutEvent { rightAnswer, levelUp }

/**
 * The run state + rules every game shares. Subclass it, publish your own state alongside, and
 * override `onBegin()` to reset your board. Call `hit()` on a correct answer and `miss()` on a wrong
 * one; read `d` to pick the difficulty of the NEXT question. Main thread only.
 */
open class ArcadeModel(val key: String, goal: GameGoal? = null) {
    enum class Phase { intro, playing, paused, celebrating, over }

    var phase by mutableStateOf(Phase.intro)
    var score by mutableIntStateOf(0)
    var den by mutableIntStateOf(0)
    var hearts by mutableIntStateOf(3)
    var combo by mutableIntStateOf(0)
    var level by mutableIntStateOf(1)
    var startLevel by mutableIntStateOf(1)
    var progress by mutableIntStateOf(0)            // correct answers into the current level
    var levelUps by mutableIntStateOf(0)            // bumps on every level-up
    var heartBack by mutableStateOf(false)          // the last level-up restored a heart
    var result by mutableStateOf<ArcadeResult?>(null)
    var lastMiss by mutableIntStateOf(0)            // bumps on every miss (games may flash/shake)
    /** Bumps on every payout; `lastPay` is how many denarii it was (the HUD flies that many coins). */
    var pays by mutableIntStateOf(0)
        private set
    var lastPay by mutableIntStateOf(0)
        private set
    /** The laurel being celebrated while `phase == celebrating`. */
    var celebration by mutableStateOf<Medal?>(null)
        private set

    // MARK: Feel (the shell reacts to these — see ShellFeel.kt)

    /** Bumps on every right answer (the shell bursts the world's sparks). */
    var hits by mutableIntStateOf(0)
        private set
    /** The longest streak (`combo`) this run. */
    var bestStreak by mutableIntStateOf(0)
        private set
    /** Bumps at each streak milestone (×5, ×10, ×15 …): sting, big burst, praise, bonus coin. */
    var streakMarks by mutableIntStateOf(0)
        private set
    /** Bumps on every `praise(_:)` with a line to show (`praiseText`). */
    var praiseSeq by mutableIntStateOf(0)
        private set
    var praiseText = ""
        private set
    /** Where the game says the last right answer happened (shell coordinates, dp), and when. */
    var burstPoint: Pair<Offset, Double>? = null
        private set

    /** The shell bursts sparks on every right answer. False for games with their own burst kit
     *  (`ArcadeFeel.selfBursting`); a game may override it. */
    open val shellBurst: Boolean get() = GameID.of(key)?.let { it !in ArcadeFeel.selfBursting } ?: true

    /** Tells the shell WHERE the right answer just happened, in the shell's coordinate space (dp,
     *  see `Modifier.feelAnchor` / `shellFrame`). Call it right before or after `hit()`. */
    fun burst(at: Offset) { burstPoint = at to Main.now() }

    /** A rotating praise line for this round (the same round always gets the same line). The shell
     *  floats it up from the last burst point; at level I it may be spoken. */
    fun praise(roundID: Int, speak: Boolean = false, show: Boolean = true): String {
        val s = ArcadePraise.line(roundID)
        if (show) { praiseText = s; praiseSeq += 1 }
        if (speak && level == 1 && !LibraryVoice.speaking) ShellVoice.say(s)
        return s
    }

    private fun streakMark() {
        streakMarks += 1
        // A small bonus on top of the answer's own pay, capped at `streakCapPerLevel` coins a level.
        val bonus = min(if (combo % 10 == 0) 2 else 1, max(0, streakCapPerLevel - streakPaid))
        streakPaid += bonus
        Main.after(0.3) {
            if (phase != Phase.playing && phase != Phase.celebrating) return@after
            Sfx.play(SfxKind.streak, 0.85f)
            award(bonus)
        }
    }

    private var streakPaid = 0

    /** Credits a bonus outside the pay rates (streak milestones); the HUD flies the coins as usual. */
    private fun award(n: Int) {
        if (n <= 0) return
        den += n; lastPay = n; pays += 1
    }

    val goal: GameGoal = goal ?: GameID.of(key)?.spec?.goal ?: GameGoal.standard
    val maxHearts = 3

    /** Correct answers needed to climb a level (default 6). Each game sets it so a level takes a
     *  child about 75 s, shorter at Level I. */
    open fun perLevel(level: Int): Int = 6

    /** Turning the tablet mid-run keeps play going; a game whose live objects were placed in
     *  absolute points of the OLD play area returns true, and the shell pauses it on a change of shape. */
    open val pausesOnRelayout: Boolean get() = false

    /** The shell's idle nudge may fire right now (false during long watch/listen stretches). */
    open val idleNudgeOK: Boolean get() = true

    /** LUDUS_START_LEVEL=n jumps a run straight to level n. */
    private val debugStart: Int? = LudusDebug.int("LUDUS_START_LEVEL")

    /** Relaxed timing: 1.5 when on, else 1. Read once per run in `begin`. */
    var timeScale: Double = LudusPace.factor
        private set

    /** A duration (seconds) stretched by relaxed timing. */
    fun paced(seconds: Double): Double = seconds * timeScale

    /** Levels a run may start from: I, plus every laurel level already reached. */
    val startChoices: List<Int>
        get() {
            val reached = LudusProgress.maxLevel(key)
            return listOf(1) + this.goal.levels.filter { it <= reached && it > 1 }
        }

    fun begin(level: Int? = null) {
        val lv = max(1, debugStart ?: level ?: startLevel)
        startLevel = lv
        score = 0; den = 0; hearts = maxHearts; combo = 0; ease = 0.0; bestStreak = 0; burstPoint = null
        sinceHeart = 0; streakPaid = 0
        this.level = lv; progress = 0; result = null; celebration = null
        runID += 1
        medalAtStart = LudusProgress.medal(key, this.goal)
        medalSoFar = medalAtStart
        bestAtStart = LudusProgress.maxLevel(key)
        live = this
        timeScale = LudusPace.factor
        LudusPlays.bump(key)
        phase = Phase.playing
        Haptics.prime()
        if (paceLog) LudusDebug.log("PACE begin %s t=%.3f lv=%d".format(key, Main.wallMillis() / 1000.0, lv))
        onBegin()
    }

    // MARK: Continuous difficulty
    //
    // Tune off `d`, not `level`: a smooth number that climbs a little with EVERY correct answer
    // (2.5 = halfway through Gradus II) and eases back a bit after a miss.
    //   speed = ramp(60.0, 140.0, to = 8.0)   maxN = rampInt(5, 100, to = 9.0)   kind = tier(listOf(1.0, 2.5, 4.0, 6.0))

    /** Relief after misses (0…1.2): each miss adds some, each hit takes a little back. */
    var ease by mutableDoubleStateOf(0.0)
        private set

    /** Position on the ladder without relief: `level` plus the fraction of it already climbed. */
    val skill: Double get() = level + progress.toDouble() / max(1, perLevel(level))

    /** THE difficulty to tune by. Starts at the start level, never drops below it. */
    val d: Double get() = max(startLevel.toDouble(), skill - ease)

    /** A value that moves linearly from `a` (at difficulty `from`) to `b` (at difficulty `to`), clamped. */
    fun ramp(a: Double, b: Double, from: Double = 1.0, to: Double): Double {
        val t = max(0.0, min(1.0, (d - from) / max(0.0001, to - from)))
        return a + (b - a) * t
    }

    fun rampInt(a: Int, b: Int, from: Double = 1.0, to: Double): Int =
        ramp(a.toDouble(), b.toDouble(), from, to).roundInt()

    /** Weights of content tiers that start at the given difficulties (fade in over `fadeIn`, keep
     *  `keep` as review once the next tier is in). */
    fun tierWeights(starts: List<Double>, fadeIn: Double = 1.5, keep: Double = 0.3): List<Double> {
        val inW = starts.map { s -> max(0.0, min(1.0, (d - s) / fadeIn + (if (s <= 1) 1.0 else 0.0))) }
        val k = min(keep, 0.6 / max(1, starts.size - 1))
        return inW.indices.map { i ->
            val next = if (i + 1 < inW.size) inW[i + 1] else 0.0
            inW[i] * (k + (1 - k) * (1 - next))
        }
    }

    /** Picks a content tier at random by `tierWeights` (always a valid index). */
    fun tier(starts: List<Double>, fadeIn: Double = 1.5, keep: Double = 0.3): Int {
        val w = tierWeights(starts, fadeIn, keep)
        val total = w.sum()
        if (total <= 0) return 0
        var r = com.timpsonlyceum.ludus.core.LudusDice.unit() * total
        for ((i, x) in w.withIndex()) {
            if (r < x) return i
            r -= x
        }
        return 0
    }

    /** True with a probability that ramps from 0 at `from` to `p` at `to`. */
    fun chance(p: Double, from: Double, to: Double): Boolean = com.timpsonlyceum.ludus.core.LudusDice.unit() < ramp(0.0, p, from, to)

    /** Reset the game's own board for a fresh run (`level` is already set). */
    open fun onBegin() {}
    /** Called right after the level goes up. */
    open fun onLevelUp() {}

    /** DEBUG autoplayer hook: make ONE move — the right one if `correct`, else a wrong one — the way
     *  a child's tap/drag would (through the same code path as the gesture). */
    open fun botAct(correct: Boolean) {}

    /** DEBUG autoplayer: false while a child couldn't act yet (prompt being said, clock not armed). */
    open val botReady: Boolean get() = true

    private var botRound: Any? = null
    private var botRoundGood = true

    /** One right/wrong decision per round for the autoplayer: the first `correct` given for
     *  `round` is kept (later ticks of the same round get the same answer). */
    fun botRoll(round: Any, correct: Boolean): Boolean {
        if (botRound != round) { botRound = round; botRoundGood = correct }
        return botRoundGood
    }

    /** THE payout rates, in denarii (`LudusEconomy.pay` / `climbBonus`). Called before the new
     *  level is recorded, so `maxLevel` is still the best from before this answer. */
    open fun payout(event: PayoutEvent): Int {
        val best = LudusProgress.maxLevel(key)
        return when (event) {
            PayoutEvent.rightAnswer -> LudusEconomy.pay(progress, perLevel(level), level, best)
            PayoutEvent.levelUp -> LudusEconomy.climbBonus(level, best)
        }
    }

    private fun pay(n: Int) {
        if (n <= 0) return
        den += n; lastPay = n; pays += 1
    }

    /** A correct answer. Returns true if this answer climbed a level. */
    fun hit(points: Int = 1): Boolean {
        if (phase != Phase.playing) return false
        combo += 1
        hits += 1
        bestStreak = max(bestStreak, combo)
        if (isStreakMark(combo)) streakMark()
        ease = max(0.0, ease - 0.15)
        val pts = points * min(combo, 5)
        score += pts
        progress += 1
        sinceHeart = if (hearts < maxHearts) sinceHeart + 1 else 0
        if (paceLog) LudusDebug.log("PACE hit %s t=%.3f lv=%d prog=%d den=%d".format(key, Main.wallMillis() / 1000.0, level, progress, den))
        if (progress >= perLevel(level)) {
            val share = payout(PayoutEvent.rightAnswer)     // the level's last share, at the level it finishes
            progress = 0; level += 1; levelUps += 1
            pay(share + payout(PayoutEvent.levelUp))
            if (paceLog) LudusDebug.log("PACE up %s t=%.3f lv=%d den=%d".format(key, Main.wallMillis() / 1000.0, level, den))
            heartBack = hearts < maxHearts
            hearts = min(maxHearts, hearts + 1)
            sinceHeart = 0; streakPaid = 0
            LudusProgress.record(level, key)
            Haptics.success()
            onLevelUp()
            // A new laurel: stop the run for its own moment (the shell shows and says it).
            val m = LudusProgress.medal(level, goal)
            if (m > medalSoFar) {
                medalSoFar = m
                celebration = m
                phase = Phase.celebrating
                Sfx.play(SfxKind.win)
            } else {
                Sfx.play(SfxKind.levelUp)
            }
            return true
        }
        pay(payout(PayoutEvent.rightAnswer))
        if (hearts < maxHearts && sinceHeart >= heartEvery) {
            hearts += 1; sinceHeart = 0
        }
        Haptics.tap(0.5 + min(combo, 6) * 0.06)
        Sfx.play(SfxKind.correct(combo))
        return false
    }

    /** A wrong answer / an escape. Ends the run when the hearts run out (after `delay`, so the game
     *  can show the right answer first). Returns true if that was the last heart. */
    fun miss(reason: String = "Out of hearts!", delay: Double = 0.9): Boolean {
        if (phase != Phase.playing) return false
        combo = 0
        lastMiss += 1
        if (paceLog) LudusDebug.log("PACE miss %s t=%.3f lv=%d".format(key, Main.wallMillis() / 1000.0, level))
        ease = min(1.2, ease + 0.4)
        Sfx.play(SfxKind.wrong)
        // Level I is practice: a miss costs no heart (the game still shows the right answer).
        if (level == 1) { Haptics.light(); return false }
        hearts -= 1
        Haptics.error()
        if (hearts <= 0) {
            hearts = 0
            // Only THIS run: a run restarted within the delay must not be ended by the old one's timer.
            val run = runID
            Main.after(delay) { if (runID == run) finish(reason) }
            return true
        }
        return false
    }

    val dying: Boolean get() = hearts <= 0

    /** Bumped by every `begin`: delayed work of an old run checks it before touching this one. */
    var runID = 0
        private set

    private var sinceHeart = 0

    /** Stops the run where it stands (the pause card shows). Not once the last heart is gone. */
    fun pause() {
        if (phase != Phase.playing || dying) return
        phase = Phase.paused
    }

    /** After a laurel's moment: back into the run on a fresh board. */
    fun continueRun() {
        if (phase != Phase.celebrating) return
        celebration = null
        combo = 0
        phase = Phase.playing
        onBegin()
    }

    /** Back into the run on a fresh board at the same level; score, hearts and progress stay. */
    open fun resume() {
        if (phase != Phase.paused) return
        combo = 0
        phase = Phase.playing
        onBegin()
    }

    fun finish(reason: String) {
        if (phase != Phase.playing && phase != Phase.paused && phase != Phase.celebrating) return
        celebration = null
        val before = medalAtStart
        LudusProgress.record(level, key)
        val after = LudusProgress.medal(key, goal)
        LudusStore.award(den)
        val isBest = LudusStore.recordBest(key, score)
        result = ArcadeResult(reason, score, LudusStore.best(key), den, level, startLevel, isBest,
            before, after, bestAtStart, LudusProgress.maxLevel(key),
            outOfHearts = hearts <= 0, medalCelebrated = medalSoFar, bestStreak = bestStreak)
        LudusStore.defaults.set("ludus_streak_$key", bestStreak)
        phase = Phase.over
        if (paceLog) LudusDebug.log("PACE over %s t=%.3f lv=%d den=%d".format(key, Main.wallMillis() / 1000.0, level, den))
        if (live === this) live = null
        // (A laurel won mid-run already had its fanfare.)
        if (after > medalSoFar) { Haptics.success(); Sfx.play(SfxKind.win) }
    }

    private var medalAtStart = Medal.none
    private var medalSoFar = Medal.none
    private var bestAtStart = 0

    companion object {
        /** The run in progress, if any (so the app can close it). */
        var live: ArcadeModel? = null

        /** The best streak of this game's last run (the 3-2-1 says "beat ×N"). */
        // DEBUG LUDUS_STREAK=n: the last run's best streak reads as n (the "Beat ×n" dare), for captures.
        fun lastStreak(game: String): Int = LudusDebug.int("LUDUS_STREAK") ?: LudusStore.defaults.integer("ludus_streak_$game")

        /** A streak milestone: ×5, then every 5 more. */
        fun isStreakMark(n: Int): Boolean = n >= 5 && n % 5 == 0

        /** Streak-bonus coins a level can pay at most. */
        const val streakCapPerLevel = 2

        /** Right answers that win back a missing heart even mid-level. */
        const val heartEvery = 5

        /** LUDUS_PACE=1 */
        val paceLog: Boolean get() = LudusDebug.has("LUDUS_PACE")
    }
}
