import SwiftUI
import UIKit

// MARK: - GameKit — the shared arcade run + the advancement system
//
// Every Ludus game is endless, but each has LEVELS ("Gradus I, II, III …") and a reachable
// goal so a child can WIN it:
//   • a run climbs one level per `perLevel` correct answers, and each level is a little harder
//     (the game decides what "harder" means — bigger numbers, more choices, less time);
//   • level 1 is pitched at a 7-year-old (counting, pictures, no clock), the top at a 12-year-old;
//   • reaching the game's `won` level earns the BRONZE laurel — the game counts as won (its seal
//     ring segment gilds); `silver` and `gold` levels earn the higher laurels;
//   • once a laurel level is reached, later runs may START there (so a 12-year-old isn't stuck
//     re-counting dots every time).
// Hearts: 3, and every level-up — or every `heartEvery` right answers, whichever comes first — that finds one
// missing gives it back (kind to young players; levels are ~75 s, so a long one still refills). Level I is practice — a
// miss there costs no heart. A miss shows the right answer — games must never just say "wrong".
//
// A game = an `ArcadeModel` subclass (calls `hit()` / `miss()` / `finish(_:)`, reads `level`)
// + its play view wrapped in `ArcadeShell`, which owns the HUD, the intro card (how to play,
// goals, start level), the level-up banner, the pause card and the game-over card.
//
// A laurel earned mid-run is a moment of its own: `phase = .celebrating` freezes play exactly the
// way a pause does (every `phase == .playing` guard stops), the shell shows the wreath and says it,
// and "Keep going" carries on through `continueRun()` — a fresh board via `onBegin()`, as on resume.
// Plain level-ups don't stop play: the shell marks them in the HUD, with a brief "Level 4!" ribbon
// hanging under the laurel path (ShellFeel.swift — never a card over the play area).
//
// Pausing (✕ mid-run, or the app leaving the foreground) sets `phase = .paused`, so every
// `phase == .playing` guard in a game stops it: timelines freeze, loops exit, pending timeouts
// drop. Resuming deals a fresh board through `onBegin()` at the same level, keeping score,
// hearts and progress, so no game needs its own pause code. Leaving from the pause card ends
// the run through `finish`, so the denarii and laurels it earned are kept.

/// The laurel goals of a game, in levels.
struct GameGoal: Hashable {
    let won: Int, silver: Int, gold: Int
    static let standard = GameGoal(won: 3, silver: 5, gold: 8)
    var levels: [Int] { [won, silver, gold] }
}

enum Medal: Int, Comparable {
    case none, bronze, silver, gold
    static func < (a: Medal, b: Medal) -> Bool { a.rawValue < b.rawValue }
    var hex: UInt {
        switch self {
        case .none: return Lu.line
        case .bronze: return 0xd08a4e
        case .silver: return 0xdcdfe4
        case .gold: return Lu.gold
        }
    }
    var name: String {
        switch self {
        case .none: return ""
        case .bronze: return "Bronze laurel"
        case .silver: return "Silver laurel"
        case .gold: return "Gold laurel"
        }
    }
}

/// Persistent per-game advancement (UserDefaults; one key per game, next to `ludus_best_<game>`).
enum LudusProgress {
    static func levelKey(_ game: String) -> String { "ludus_lvl_\(game)" }
    static func maxLevel(_ game: String) -> Int { LudusStore.defaults.integer(forKey: levelKey(game)) }
    @discardableResult
    static func record(level: Int, for game: String) -> Bool {
        guard level > maxLevel(game) else { return false }
        LudusStore.defaults.set(level, forKey: levelKey(game)); return true
    }
    static func medal(level: Int, goal: GameGoal) -> Medal {
        if level >= goal.gold { return .gold }
        if level >= goal.silver { return .silver }
        if level >= goal.won { return .bronze }
        return .none
    }
    static func medal(_ game: String, goal: GameGoal) -> Medal { medal(level: maxLevel(game), goal: goal) }
    static func won(_ game: String, goal: GameGoal) -> Bool { maxLevel(game) >= goal.won }
}

/// What a finished run achieved (drives the game-over card).
struct ArcadeResult {
    let reason: String
    let score: Int, best: Int, den: Int
    let level: Int, startLevel: Int
    let newBest: Bool
    let medalBefore: Medal, medalAfter: Medal
    /// The highest level ever reached in this game before this run, and after it.
    var bestBefore: Int = 0, bestAfter: Int = 0
    /// The run ended because the hearts ran out (rather than the child leaving).
    var outOfHearts = false
    /// The best laurel already celebrated mid-run (its own moment, `LaurelMoment`).
    var medalCelebrated: Medal = .none
    /// The longest run of right answers in a row this run (the card shows it from ×3).
    var bestStreak = 0
    var newMedal: Bool { medalAfter > medalBefore }
    /// A laurel won this run that the game-over card still has to announce (one won mid-run had
    /// its moment already: the card then leads with the coins instead of saying it again).
    var freshMedal: Bool { medalAfter > max(medalBefore, medalCelebrated) }
    var newBestLevel: Bool { bestAfter > bestBefore && bestBefore > 0 }
}

/// What the game pays out, in denarii. ONE function so the rates live in one place
/// (`ArcadeModel.payout(_:)`).
enum PayoutEvent { case rightAnswer, levelUp }

/// A short "how to play" line: a big glyph and a few words (7-year-olds read slowly — keep it short).
struct HowTo: Hashable {
    let icon: String
    let text: String
}

/// The run state + rules every game shares. Subclass it, publish your own state alongside, and
/// override `onBegin()` to reset your board. Call `hit()` on a correct answer and `miss()` on a
/// wrong one; read `level` (1…) to pick the difficulty of the NEXT question.
@MainActor
class ArcadeModel: ObservableObject {
    enum Phase { case intro, playing, paused, celebrating, over }
    @Published var phase: Phase = .intro
    @Published var score = 0
    @Published var den = 0
    @Published var hearts = 3
    @Published var combo = 0
    @Published var level = 1
    @Published var startLevel = 1
    @Published var progress = 0            // correct answers into the current level
    @Published var levelUps = 0            // bumps on every level-up (drives the banner)
    @Published var heartBack = false       // the last level-up restored a heart
    @Published var result: ArcadeResult?
    @Published var lastMiss = 0            // bumps on every miss (games may flash/shake)
    /// Bumps on every payout; `lastPay` is how many denarii it was (the HUD flies that many coins).
    @Published private(set) var pays = 0
    @Published private(set) var lastPay = 0
    /// The laurel being celebrated while `phase == .celebrating`.
    @Published private(set) var celebration: Medal?

    // MARK: Feel (the shell reacts to these — see ShellFeel.swift)

    /// Bumps on every right answer (the shell bursts the world's sparks).
    @Published private(set) var hits = 0
    /// The longest streak (`combo`) this run.
    @Published private(set) var bestStreak = 0
    /// Bumps at each streak milestone (×5, ×10, ×15 …): sting, big burst, praise, bonus coin.
    @Published private(set) var streakMarks = 0
    /// Bumps on every `praise(_:)` with a line to show (`praiseText`).
    @Published private(set) var praiseSeq = 0
    private(set) var praiseText = ""
    /// Where the game says the last right answer happened (shell coordinates), and when.
    private(set) var burstPoint: (at: CGPoint, when: Date)?

    /// The shell bursts sparks on every right answer. False for games with their own burst kit
    /// (`ArcadeFeel.selfBursting`); a game may override it.
    var shellBurst: Bool { !(GameID(rawValue: key).map { ArcadeFeel.selfBursting.contains($0) } ?? false) }

    /// Tells the shell WHERE the right answer just happened, in the shell's coordinate space
    /// (`.named(ArcadeShellSpace.name)`), so its burst comes from there. Call it right before or
    /// after `hit()`. Without it the burst comes from where the child last touched, else the middle.
    func burst(at point: CGPoint) { burstPoint = (point, Date()) }

    /// A rotating praise line for this round (the same round always gets the same line). The shell
    /// floats it up from the last burst point; at level I (the youngest players) it may be spoken.
    @discardableResult
    func praise(_ roundID: Int, speak: Bool = false, show: Bool = true) -> String {
        let s = ArcadePraise.line(roundID)
        if show { praiseText = s; praiseSeq += 1 }
        if speak && level == 1 && !LibraryVoice.speaking { ShellVoice.say(s) }
        return s
    }

    /// The best streak of this game's last run (the 3-2-1 says "beat ×N").
    static func lastStreak(_ game: String) -> Int {
        #if DEBUG
        // LUDUS_STREAK=n: the last run's best streak reads as n (the "Beat ×n" dare), for captures.
        if let n = Int(ProcessInfo.processInfo.environment["LUDUS_STREAK"] ?? "") { return n }
        #endif
        return LudusStore.defaults.integer(forKey: "ludus_streak_\(game)")
    }

    /// A streak milestone: ×5, then every 5 more.
    static func isStreakMark(_ n: Int) -> Bool { n >= 5 && n % 5 == 0 }

    private func streakMark() {
        streakMarks += 1
        // A small bonus on top of the answer's own pay (×10, ×20 … pay 2): a separate award, a beat
        // after the answer's coins, with the sting.
        // Capped at `streakCapPerLevel` coins a level: pay is by the level (`payout`), and an uncapped
        // per-answer bonus would hand a game of 30 quick answers a level several times what a game
        // of 3 long puzzles gets. The sting still plays when the cap is spent.
        let bonus = min(combo % 10 == 0 ? 2 : 1, max(0, Self.streakCapPerLevel - streakPaid))
        streakPaid += bonus
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.3) { [weak self] in
            guard let self, self.phase == .playing || self.phase == .celebrating else { return }
            Sfx.play(.streak, volume: 0.85)
            self.award(bonus: bonus)
        }
    }

    /// Streak-bonus coins a level can pay at most (reset on every level-up and run).
    static let streakCapPerLevel = 2
    private var streakPaid = 0

    /// Credits a bonus outside the pay rates (streak milestones); the HUD flies the coins as usual.
    private func award(bonus n: Int) {
        guard n > 0 else { return }
        den += n; lastPay = n; pays += 1
    }

    /// The run in progress, if any (so the app can close it — e.g. before asking "Who's playing?").
    static weak var live: ArcadeModel?

    let key: String
    let goal: GameGoal
    let maxHearts = 3
    /// Correct answers needed to climb a level. Games may vary it with `level`. Each game sets it so
    /// a level takes a child about 75 s (≈ 75 s ÷ the child's seconds per answer), shorter at
    /// Level I; `d` moves 1/perLevel per answer, so content still ramps by the level.
    func perLevel(_ level: Int) -> Int { 6 }
    /// Turning the iPad mid-run keeps play going: games lay out from their geometry each frame.
    /// A game whose live objects were placed in absolute points of the OLD play area (fruit
    /// mid-flight, tiles mid-fall) returns true, and the shell pauses it on a change of shape.
    var pausesOnRelayout: Bool { false }
    /// The shell's idle nudge (a first-timer at level I who hasn't touched for a while hears the
    /// how-to again and sees a hand pulse over the play area) may fire right now. A game whose
    /// level I has long stretches of watching or listening (a melody, a sequence being shown)
    /// returns false while they play.
    var idleNudgeOK: Bool { true }

    init(key: String, goal: GameGoal? = nil) {
        self.key = key
        self.goal = goal ?? GameID(rawValue: key)?.spec?.goal ?? .standard
        #if DEBUG
        // LUDUS_START_LEVEL=n jumps a run straight to level n (for checking the later levels).
        if let s = ProcessInfo.processInfo.environment["LUDUS_START_LEVEL"], let n = Int(s) { debugStart = n }
        #endif
    }
    private var debugStart: Int?

    /// Relaxed timing (the Tabularium's per-player switch, `LudusPace`): `timeScale` is 1.5 when it's on, else 1.
    /// Timed games multiply every spawn gap, fall/walk duration and clock by it (`paced(_:)`) and
    /// divide speeds by it. Read once per run in `begin`, so it never changes mid-run.
    private(set) var timeScale: Double = LudusPace.factor
    /// A duration (seconds) stretched by relaxed timing.
    func paced(_ seconds: Double) -> Double { seconds * timeScale }
    #if DEBUG
    /// LUDUS_PACE=1: every begin / right answer / level-up / game over on the console with a
    /// timestamp and the purse, for measuring seconds per level and coins per minute.
    static let paceLog = ProcessInfo.processInfo.environment["LUDUS_PACE"] != nil
    #endif

    /// Levels a run may start from: I, plus every laurel level already reached.
    var startChoices: [Int] {
        let reached = LudusProgress.maxLevel(key)
        return [1] + goal.levels.filter { $0 <= reached && $0 > 1 }
    }

    func begin(level start: Int? = nil) {
        let lv = max(1, debugStart ?? start ?? startLevel)
        startLevel = lv
        score = 0; den = 0; hearts = maxHearts; combo = 0; ease = 0; bestStreak = 0; burstPoint = nil
        sinceHeart = 0; streakPaid = 0
        level = lv; progress = 0; result = nil; celebration = nil
        runID += 1
        medalAtStart = LudusProgress.medal(key, goal: goal)
        medalSoFar = medalAtStart
        bestAtStart = LudusProgress.maxLevel(key)
        Self.live = self
        timeScale = LudusPace.factor
        LudusPlays.bump(key)
        phase = .playing
        Haptics.prime()
        #if DEBUG
        if Self.paceLog { NSLog("PACE begin %@ t=%.3f lv=%d", key, Date().timeIntervalSince1970, lv) }
        LudusFreeze.see("PACE begin \(key) lv=\(lv)")
        #endif
        onBegin()
    }

    // MARK: Continuous difficulty
    //
    // `level` (Gradus) is the MILESTONE a child sees and the laurels are pinned to — but games should
    // NOT tune off it directly (that made difficulty jump in big steps at every level-up). Tune off
    // `d` instead: a smooth number that climbs a little with EVERY correct answer (2.5 = halfway
    // through Gradus II) and eases back a bit after a miss (rubber-banding), so the game always sits
    // just at the edge of what this child can do.
    //
    //   speed   = ramp(60, 140, to: 8)            // 60 at the start → 140 by Gradus VIII, smoothly
    //   maxN    = rampInt(5, 100, to: 9)          // numbers grow one answer at a time
    //   kind    = tier([1, 2.5, 4, 6])            // which content KIND to ask next: a new kind fades
    //                                             // in over ~1.5 levels and old kinds stay as review

    /// Relief after misses (0…1.2): each miss adds some, each hit takes a little back.
    @Published private(set) var ease: Double = 0

    /// Position on the ladder without relief: `level` plus the fraction of it already climbed.
    var skill: Double { Double(level) + Double(progress) / Double(max(1, perLevel(level))) }

    /// THE difficulty to tune by. Starts at the start level, never drops below it.
    var d: Double { max(Double(startLevel), skill - ease) }

    /// A value that moves linearly from `a` (at difficulty `from`) to `b` (at difficulty `to`), clamped.
    func ramp(_ a: Double, _ b: Double, from: Double = 1, to: Double) -> Double {
        let t = max(0, min(1, (d - from) / max(0.0001, to - from)))
        return a + (b - a) * t
    }
    func rampInt(_ a: Int, _ b: Int, from: Double = 1, to: Double) -> Int {
        Int(ramp(Double(a), Double(b), from: from, to: to).rounded())
    }

    /// Weights of content tiers that start at the given difficulties. A tier fades in over `fadeIn`
    /// levels; once the NEXT tier is fully in, it drops to `keep` (review) rather than vanishing.
    func tierWeights(_ starts: [Double], fadeIn: Double = 1.5, keep: Double = 0.3) -> [Double] {
        let inW = starts.map { s in max(0, min(1, (d - s) / fadeIn + (s <= 1 ? 1 : 0))) }
        // Review weight is shared out over the superseded tiers, so a game with many tiers isn't
        // swamped by its early content (8 tiers × 0.3 each would outweigh the newest one).
        let k = min(keep, 0.6 / Double(max(1, starts.count - 1)))
        return inW.indices.map { i in
            let next = i + 1 < inW.count ? inW[i + 1] : 0
            return inW[i] * (k + (1 - k) * (1 - next))
        }
    }
    /// Picks a content tier at random by `tierWeights` (always returns a valid index).
    func tier(_ starts: [Double], fadeIn: Double = 1.5, keep: Double = 0.3) -> Int {
        let w = tierWeights(starts, fadeIn: fadeIn, keep: keep)
        let total = w.reduce(0, +)
        guard total > 0 else { return 0 }
        var r = LudusDice.unit() * total
        for (i, x) in w.enumerated() { if r < x { return i }; r -= x }
        return 0
    }
    /// True with a probability that ramps from 0 at `from` to `p` at `to` — e.g. how often a trap appears.
    func chance(_ p: Double, from: Double, to: Double) -> Bool {
        LudusDice.unit() < ramp(0, p, from: from, to: to)
    }

    /// Reset the game's own board for a fresh run (`level` is already set).
    func onBegin() {}
    /// Called right after the level goes up (e.g. to rebuild a board at the new difficulty).
    func onLevelUp() {}

    /// DEBUG autoplayer hook: make ONE move — the right one if `correct`, else a wrong one — the
    /// way a child's tap/drag would (go through the same code path as the gesture). Called by the
    /// shell every `LUDUS_BOT_EVERY` s while playing when `LUDUS_BOT=<accuracy 0…1>` is set, so a
    /// game can be checked end to end (levels climb, laurels land, the run ends) without touching.
    ///
    /// An honest bot plays like a child at that accuracy: it decides right or wrong ONCE per round
    /// (`botRoll`), slips only when there is a real choice, picks its wrong answer at random, never
    /// reads what the child can't see, and waits for the prompt (`botReady`).
    func botAct(correct: Bool) {}

    /// DEBUG autoplayer: false while a child couldn't act yet — the prompt is still being spoken or
    /// shown, or the round's clock isn't armed. The shell skips `botAct` until it's true, so a bot
    /// run measures real seconds per level and can run out of time. Games override it.
    var botReady: Bool { true }

    private var botRound: AnyHashable?
    private var botRoundGood = true
    /// One right/wrong decision per round for the autoplayer: the first `correct` it is given for
    /// `round` is kept (later ticks of the same round get the same answer), so a round of many
    /// taps is right with the bot's accuracy, not that accuracy to the power of the taps.
    func botRoll(_ round: AnyHashable, _ correct: Bool) -> Bool {
        if botRound != round { botRound = round; botRoundGood = correct }
        return botRoundGood
    }

    /// THE payout rates, in denarii. Every game pays the same (fair across the arcade); change the
    /// rates in `LudusEconomy` and nowhere else. The HUD flies `lastPay` coins into the purse on each
    /// payout. Pay is by the LEVEL, not the answer (`LudusEconomy.pay(answer:of:level:best:)`): each
    /// level holds a purse — 12 when the child plays at or above their own best Gradus in this game,
    /// else 6 — shared out over its `perLevel` right answers with the fractions carried (so a game
    /// with many quick answers pays the same per level as one with a few long ones); climbing pays
    /// +10 for a new best level, else +5. Called before the new level is recorded, so `maxLevel` is
    /// still the best from before this answer.
    func payout(_ event: PayoutEvent) -> Int {
        let best = LudusProgress.maxLevel(key)
        switch event {
        case .rightAnswer: return LudusEconomy.pay(answer: progress, of: perLevel(level), level: level, best: best)
        case .levelUp: return LudusEconomy.climbBonus(level: level, best: best)
        }
    }

    private func pay(_ n: Int) {
        guard n > 0 else { return }
        den += n; lastPay = n; pays += 1
    }

    /// A correct answer. `points` is the base value; the combo multiplies it (capped so a long
    /// streak doesn't dwarf everything). Returns true if this answer climbed a level.
    @discardableResult
    func hit(points: Int = 1) -> Bool {
        guard phase == .playing else { return false }
        combo += 1
        hits += 1
        bestStreak = max(bestStreak, combo)
        if Self.isStreakMark(combo) { streakMark() }
        ease = max(0, ease - 0.15)
        let pts = points * min(combo, 5)
        score += pts
        progress += 1
        sinceHeart = hearts < maxHearts ? sinceHeart + 1 : 0   // counts only while a heart is missing
        #if DEBUG
        if Self.paceLog { NSLog("PACE hit %@ t=%.3f lv=%d prog=%d den=%d", key, Date().timeIntervalSince1970, level, progress, den) }
        LudusFreeze.see("PACE hit \(key) lv=\(level) prog=\(progress) den=\(den)")
        #endif
        if progress >= perLevel(level) {
            let share = payout(.rightAnswer)          // the level's last share, at the level it finishes
            progress = 0; level += 1; levelUps += 1
            pay(share + payout(.levelUp))
            #if DEBUG
            if Self.paceLog { NSLog("PACE up %@ t=%.3f lv=%d den=%d", key, Date().timeIntervalSince1970, level, den) }
            LudusFreeze.see("PACE up \(key) lv=\(level) den=\(den)")
            #endif
            heartBack = hearts < maxHearts
            hearts = min(maxHearts, hearts + 1)
            sinceHeart = 0; streakPaid = 0
            LudusProgress.record(level: level, for: key)
            Haptics.success()
            onLevelUp()
            // A new laurel: stop the run for its own moment (the shell shows and says it).
            let m = LudusProgress.medal(level: level, goal: goal)
            if m > medalSoFar {
                medalSoFar = m
                celebration = m
                phase = .celebrating
                Sfx.play(.win)
            } else {
                Sfx.play(.levelUp)
            }
            return true
        }
        pay(payout(.rightAnswer))
        if hearts < maxHearts && sinceHeart >= Self.heartEvery {
            hearts += 1; sinceHeart = 0
        }
        Haptics.tap(0.5 + Double(min(combo, 6)) * 0.06)
        Sfx.play(.correct(combo: combo))
        return false
    }

    /// A wrong answer / an escape. Ends the run when the hearts run out (after `delay`, so the
    /// game can show the right answer first). Returns true if that was the last heart.
    @discardableResult
    func miss(reason: String = "Out of hearts!", delay: Double = 0.9) -> Bool {
        guard phase == .playing else { return false }
        combo = 0
        lastMiss += 1
        #if DEBUG
        if Self.paceLog { NSLog("PACE miss %@ t=%.3f lv=%d", key, Date().timeIntervalSince1970, level) }
        LudusFreeze.see("PACE miss \(key) lv=\(level)")
        #endif
        ease = min(1.2, ease + 0.4)
        Sfx.play(.wrong)
        // Level I is practice: a miss costs no heart (the game still shows the right answer).
        if level == 1 { Haptics.light(); return false }
        hearts -= 1
        Haptics.error()
        if hearts <= 0 {
            hearts = 0
            // Only THIS run: a run restarted within the delay must not be ended by the old one's timer.
            let run = runID
            DispatchQueue.main.asyncAfter(deadline: .now() + delay) { [weak self] in
                guard let self, self.runID == run else { return }
                self.finish(reason)
            }
            return true
        }
        return false
    }

    var dying: Bool { hearts <= 0 }
    /// Bumped by every `begin`: delayed work of an old run checks it before touching this one.
    private(set) var runID = 0

    /// Right answers that win back a missing heart even mid-level (a level-up also gives one back).
    /// Five: a child answering ~85% right holds steady over a long level (a heart back per 5 hits ≈
    /// the misses 85% brings), so a 20–30-answer level is climbable at the same edge a 6-answer one
    /// was; at 6 an 85% bot died ~15 answers into Ninja's 30-answer levels and never climbed.
    static let heartEvery = 5
    /// Right answers while a heart has been missing, since one was last given back.
    private var sinceHeart = 0

    /// Stops the run where it stands (the pause card shows). Not once the last heart is gone:
    /// that run is already ending.
    func pause() {
        guard phase == .playing, !dying else { return }
        phase = .paused
    }

    /// After a laurel's moment: back into the run on a fresh board (the game's pending steps were
    /// dropped by its `phase == .playing` guards while the run stood still).
    func continueRun() {
        guard phase == .celebrating else { return }
        celebration = nil
        combo = 0
        phase = .playing
        onBegin()
    }

    /// Back into the run on a fresh board at the same level; score, hearts and progress stay.
    func resume() {
        guard phase == .paused else { return }
        combo = 0
        phase = .playing
        onBegin()
    }

    func finish(_ reason: String) {
        guard phase == .playing || phase == .paused || phase == .celebrating else { return }
        celebration = nil
        let before = medalAtStart
        // `record` already ran on each level-up; this covers runs that started at a level. The
        // level the run REACHED counts — a run that ends partway through level 3 has reached 3.
        LudusProgress.record(level: level, for: key)
        let after = LudusProgress.medal(key, goal: goal)
        LudusStore.award(den)
        let isBest = LudusStore.recordBest(key, score)
        result = ArcadeResult(reason: reason, score: score, best: LudusStore.best(key), den: den,
                              level: level, startLevel: startLevel, newBest: isBest,
                              medalBefore: before, medalAfter: after,
                              bestBefore: bestAtStart, bestAfter: LudusProgress.maxLevel(key),
                              outOfHearts: hearts <= 0, medalCelebrated: medalSoFar, bestStreak: bestStreak)
        LudusStore.defaults.set(bestStreak, forKey: "ludus_streak_\(key)")
        phase = .over
        #if DEBUG
        if Self.paceLog { NSLog("PACE over %@ t=%.3f lv=%d den=%d", key, Date().timeIntervalSince1970, level, den) }
        LudusFreeze.see("PACE over \(key) lv=\(level) den=\(den)")
        #endif
        if Self.live === self { Self.live = nil }
        // (A laurel won mid-run already had its fanfare.)
        if after > medalSoFar { Haptics.success(); Sfx.play(.win) }
    }

    /// The laurel held when the run began (`record(level:)` runs mid-run on each level-up).
    private var medalAtStart: Medal = .none
    /// The best laurel this run has celebrated so far.
    private var medalSoFar: Medal = .none
    /// The highest level ever reached in this game when the run began.
    private var bestAtStart = 0
}

/// How many runs a child has started in each game (the full intro shows for the first two).
enum LudusPlays {
    static func key(_ game: String) -> String { "ludus_plays_\(game)" }
    static func count(_ game: String) -> Int {
        let n = LudusStore.defaults.integer(forKey: key(game))
        // Saves from before this was counted: anyone past level 1 has clearly played it.
        return LudusProgress.maxLevel(game) > 1 ? max(n, 2) : n
    }
    static func bump(_ game: String) {
        LudusStore.defaults.set(LudusStore.defaults.integer(forKey: key(game)) + 1, forKey: key(game))
    }
    /// The full spoken how-to plays for the first two runs; after that, straight in.
    static func wantsFullIntro(_ game: String) -> Bool { count(game) < 2 }
}

extension GameID {
    /// The catalog entry for this game (title, goal, how-to).
    var spec: GameSpec? {
        for w in ludusWorlds { if let s = w.games.first(where: { $0.game == self }) { return s } }
        return nil
    }
}

// MARK: - Shell

/// Hooks other parts of the app plug into the shell (it's generic, so they can't be static stored
/// members of `ArcadeShell` itself — `ArcadeShell.goalView` forwards here).
@MainActor
enum ArcadeHooks {
    /// Drawn on the game-over card under the coins: what the child is saving up for (a picture and a
    /// fill bar). Nil = nothing. The economy sets this at launch.
    static var goalView: ((ArcadeResult) -> AnyView)? = nil
}

/// Wraps a game's play area with the shared HUD, intro, laurel moment, pause and game-over cards.
/// The play area should do nothing (no timers, no spawns) unless `model.phase == .playing`.
///
/// Every game should feel like its OWN place: pass a `backdrop` (the game's scene — a cave, a sea,
/// a kitchen…) and it is used behind play, the intro and the game-over card alike. Without
/// one, the shell falls back to the house Tyrian-purple field.
///
/// The shell SPEAKS (ShellVoice): the how-to on a first play, the laurel moment, the game-over
/// summary — a 7-year-old who can't read the cards still knows what happened.
struct ArcadeShell<Model: ArcadeModel, Content: View, Backdrop: View>: View {
    @ObservedObject var model: Model
    let spec: GameSpec
    var accent: UInt = Lu.gold
    var showHearts = true
    let onClose: () -> Void
    let backdrop: Backdrop
    let content: Content

    init(model: Model, spec: GameSpec, accent: UInt = Lu.gold, showHearts: Bool = true,
         onClose: @escaping () -> Void,
         @ViewBuilder backdrop: () -> Backdrop,
         @ViewBuilder content: () -> Content) {
        self.model = model; self.spec = spec; self.accent = accent; self.showHearts = showHearts
        self.onClose = onClose; self.backdrop = backdrop(); self.content = content()
    }

    /// The economy's goal widget on the game-over card (see `ArcadeHooks.goalView`).
    @MainActor static var goalView: ((ArcadeResult) -> AnyView)? {
        get { ArcadeHooks.goalView }
        set { ArcadeHooks.goalView = newValue }
    }

    /// 3-2-1 before a run (nil = not counting; 0 = "Go!"). `countLevel` = the level it starts at.
    @State private var count: Int?
    @State private var countLevel = 1
    @State private var countSeq = 0
    /// The intro shows its full spoken how-to (else the quick "start where?" card).
    @State private var fullIntro = true
    @State private var introReady = false
    /// The pause card was opened from "?": it reads the how-to aloud.
    @State private var helpMode = false
    @State private var leaving = false
    @State private var coins: [FlyingCoin] = []
    @State private var purseFrame: CGRect = .zero
    @State private var pursePulse = 0
    @State private var levelPulse = 0
    /// Idle nudge (first-timers at level I): when the run last moved (an answer, a miss, the start),
    /// how many nudges this run has had, and the hand currently shown.
    @State private var lastAct = Date()
    @State private var nudges = 0
    @State private var nudgeHand = false
    /// Feel (ShellFeel.swift): bursts and praise in flight, the miss glow and shake, the level ribbon.
    @State private var bursts: [ShellBurst] = []
    @State private var praises: [ShellPraise] = []
    @State private var missGlow = 0.0
    @State private var shakeT: CGFloat = 0
    /// HUD notices ("Level 4!", "Now hearts count!", "On fire!"): shown one at a time over the
    /// laurel path, never over the play area. `notice` is the one showing; the rest wait their turn.
    @State private var notice: HUDNotice?
    @State private var noticeQueue: [HUDNotice] = []
    /// The shell's frame on the screen (turns a touch's screen point into shell coordinates).
    @State private var shellOnScreen: CGRect = .zero
    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    private var feel: ArcadeFeel { ArcadeFeel.of(spec.game) }

    var body: some View {
        LudusStage(arcade: true) { stage }
        .statusBarHidden(true)
        .onChange(of: scenePhase) { p in
            if p != .active { model.pause() }
        }
    }

    private var stage: some View {
        GeometryReader { g in
            let layout = ArcadeLayout(size: g.size, wide: spec.game.map { ArcadeLayout.wideGames.contains($0) } ?? false)
            stage(layout, size: g.size)
                // Rotated mid-run: play carries on, except in the few games that can't re-lay out live.
                .onChange(of: layout) { _ in if model.pausesOnRelayout { model.pause() } }
        }
    }

    /// A pause, laurel or game-over card is up (the scene behind it is veiled).
    private var modalVeiled: Bool {
        switch model.phase {
        case .paused, .celebrating: return true
        case .over: return model.result != nil && !leaving && count == nil
        default: return false
        }
    }

    private func stage(_ layout: ArcadeLayout, size: CGSize) -> some View {
        // Behind a pause, laurel or game-over card the scene goes soft (blurred), so no line of a
        // prompt or a bubble half-shows, legible, past the card's edge — on any screen shape.
        let veil: CGFloat = modalVeiled ? ArcadeLayout.veilBlur : 0
        return ZStack {
            // (Blurred inside the full-screen frame, so the soft edge reaches the screen's corners.)
            backdrop
                .compositingGroup()
                .blur(radius: veil, opaque: true)
                .animation(.easeOut(duration: 0.2), value: modalVeiled)
                .ignoresSafeArea()
            // Off the tree under the intro, so a game's own animated scene isn't running
            // (or drawn a second time) behind it.
            // One branch for both shapes (column or full screen), so a turn of the iPad keeps the
            // game's views — and their state — alive instead of rebuilding them.
            // Under a game-over card that celebrates a laurel, the scene alone: the run usually
            // ended on a miss, and the game's frowning "wrong" state doesn't belong under a wreath.
            if model.phase != .intro && !(model.phase == .over && model.result?.newMedal == true) {
                content
                    .environment(\.ludusHUDOnTop, !layout.column)
                    .environment(\.ludusColumnBleed, layout.bleed)
                    .frame(width: layout.column ? ArcadeLayout.columnWidth : nil)
                    .frame(maxWidth: .infinity)
                    .modifier(ArcadeShake(t: shakeT))
                    .blur(radius: veil)
                    .animation(.easeOut(duration: 0.2), value: modalVeiled)
            }
            // Always in the tree (at 0 it isn't drawn), so the glow can fade out rather than vanish.
            MissVignette().opacity(missGlow)
            if layout.column { rails(layout) } else if layout.landscape { cornerHUD } else { hud }
            // Sparks of the world on right answers and streaks, and praise drifting up.
            ForEach(bursts) { b in ArcadeBurst(feel: feel, big: b.big, seed: b.seed).position(b.at) }
            ForEach(praises) { p in PraiseFloat(text: p.text).position(p.at) }
            // Coins flying from the play area into the purse.
            ForEach(coins) { c in
                CoinSprite(coin: c, to: CGPoint(x: purseFrame.midX, y: purseFrame.midY))
            }
            .allowsHitTesting(false)
            if nudgeHand && model.phase == .playing {
                IdleNudgeHand()
                    .position(x: size.width / 2, y: size.height * 0.66)
                    .transition(.opacity)
            }
            if model.phase == .intro { intro(layout) }
            if model.phase == .celebrating, let m = model.celebration {
                LaurelMoment(spec: spec, medal: m, goal: model.goal, maxWidth: layout.cardWidth,
                             onContinue: { withAnimation(.easeOut(duration: 0.25)) { model.continueRun() } })
                    .transition(.opacity)
            }
            if model.phase == .paused {
                ArcadePauseView(spec: spec, model: model, maxWidth: layout.cardWidth,
                                speakHowTo: helpMode,
                                onResume: { helpMode = false; withAnimation(.easeOut(duration: 0.2)) { model.resume() } },
                                onLeave: leave)
                    .transition(.opacity)
            }
            if model.phase == .over, let r = model.result, !leaving, count == nil {
                ArcadeOverView(spec: spec, result: r, goal: model.goal, maxWidth: layout.cardWidth,
                               nextStart: model.startChoices.last.flatMap { $0 > r.startLevel ? $0 : nil },
                               onAgain: { startCount(at: r.startLevel) },
                               onSkip: { lv in startCount(at: lv) },
                               onClose: onClose)
                    .transition(.opacity)
            }
            if let n = count {
                CountdownView(n: n, beat: ArcadeModel.lastStreak(model.key),
                              onClose: { cancelCount(); onClose() },
                              onHelp: {
                                  cancelCount()
                                  if model.phase == .over { model.phase = .intro }
                                  fullIntro = true; introReady = true
                              })
                    .transition(.opacity)
            }
        }
        .coordinateSpace(name: ArcadeShellSpace.name)
        .background(GeometryReader { p in
            Color.clear.preference(key: ShellScreenFrameKey.self, value: p.frame(in: .global))
        })
        .onPreferenceChange(ShellScreenFrameKey.self) { shellOnScreen = $0 }
        .onPreferenceChange(PurseFrameKey.self) { purseFrame = $0 }
        .onChange(of: model.pays) { _ in flyCoins(size: size) }
        .onChange(of: model.levelUps) { _ in
            levelPulse += 1
            // A laurel's level-up has its own moment (phase is .celebrating by now); a plain one
            // gets the ribbon, and play goes on.
            if model.phase == .playing { post(.level(model.level)) }
        }
        .onChange(of: model.hits) { _ in
            // Next turn of the run loop: a game that reports its point right AFTER `hit()` is heard.
            DispatchQueue.main.async { if model.shellBurst { fireBurst(at: hitPoint(size), big: false) } }
        }
        .onChange(of: model.streakMarks) { _ in streakMoment(size: size) }
        .onChange(of: model.combo) { c in
            if let n = notice, n.kind == .cheer { notice = n.counting(c) }
            noticeQueue = noticeQueue.map { $0.counting(c) }
        }
        .onChange(of: model.praiseSeq) { _ in
            DispatchQueue.main.async { floatPraise(model.praiseText, at: hitPoint(size).applying(.init(translationX: 0, y: -50))) }
        }
        // Anything the run does counts as the child acting (see `idleNudges`).
        .onChange(of: model.score) { _ in lastAct = Date() }
        .onChange(of: model.lastMiss) { _ in lastAct = Date(); missReaction() }
        .task { await idleNudges() }
        .onChange(of: model.level) { lv in
            // Level 1 was practice; from 2 a miss costs a heart — say so, once per run.
            guard lv == 2, model.startLevel == 1, showHearts, model.phase == .playing else { return }
            // After the "Level 2!" ribbon, in the same slot (not spoken: it would cut off the game's
            // own spoken prompt for the next question).
            DispatchQueue.main.async { post(.hearts) }
        }
        .onChange(of: model.phase) { p in
            // A notice belongs to the moment of play it marked: a pause, a laurel or the end clears them.
            if p != .playing { clearNotices() }
            if p == .intro && count == nil { prepareIntro() }
            if p == .playing { leaving = false }
            #if DEBUG
            // The autoplayer can't tap "Keep going": carry on by itself.
            if p == .celebrating, ProcessInfo.processInfo.environment["LUDUS_BOT"] != nil {
                DispatchQueue.main.asyncAfter(deadline: .now() + 3) { model.continueRun() }
            }
            #endif
        }
        .onAppear {
            // The world's instrument for the right-answer ding, synthesized before the first answer;
            // the touch watcher, so a burst can come from where the child touched.
            Sfx.timbre = feel.timbre
            Sfx.warm(feel.timbre)
            TouchClock.install()
            #if DEBUG
            let env = ProcessInfo.processInfo.environment
            if env["LUDUS_AUTOPLAY"] != nil || env["LUDUS_BOT"] != nil { model.begin(); return }
            if env["LUDUS_INTRO"] == "full" { fullIntro = true; introReady = true; return }
            if env["LUDUS_INTRO"] == "quick" { fullIntro = false; introReady = true; return }
            if env["LUDUS_INTRO"] == "count" { startCount(at: 1); return }
            if env["LUDUS_PAUSE"] != nil {   // straight into a run, then the "?" card (screenshots)
                model.begin()
                DispatchQueue.main.asyncAfter(deadline: .now() + (Double(env["LUDUS_PAUSE"] ?? "") ?? 1)) { openHelp() }
                return
            }
            #endif
            prepareIntro()
        }
        .onDisappear { ShellVoice.stop(); Sfx.timbre = .bell }
        #if DEBUG
        // The autoplayer runs as a task (not a Timer stored on this struct, which restarted on every
        // redraw and starved fast-redrawing games).
        .task {
            let env = ProcessInfo.processInfo.environment
            guard let acc = Double(env["LUDUS_BOT"] ?? "") else { return }
            let every = Double(env["LUDUS_BOT_EVERY"] ?? "") ?? 1.2
            while !Task.isCancelled {
                try? await Task.sleep(nanoseconds: UInt64(every * 1e9))
                if model.phase == .playing && model.botReady { model.botAct(correct: Double.random(in: 0..<1) < acc) }
            }
        }
        #endif
    }

    // MARK: Idle nudge
    //
    // A first-timer at level I who sits still (no touch, no answer) for ~6 s hears the how-to again,
    // one step per nudge, and sees a hand pulse over the middle of the play area. Purely a hint: it
    // never taps, answers or scores, and stops after three nudges a run. Generic — no game code.

    /// The nudge may fire: a first or second run, started at level I and still on it, playing.
    private var nudgeEligible: Bool {
        model.phase == .playing && model.level == 1 && model.startLevel == 1
            && LudusPlays.count(model.key) <= 2 && LudusProgress.maxLevel(model.key) <= 1
            && !spec.howTo.isEmpty && model.idleNudgeOK
    }

    private func idleNudges() async {
        #if DEBUG
        if ProcessInfo.processInfo.environment["LUDUS_BOT"] != nil { return }
        #endif
        // Only a first-timer's run can be nudged: nobody else gets the touch watcher at all.
        guard LudusPlays.count(model.key) <= 2, LudusProgress.maxLevel(model.key) <= 1 else { return }
        TouchClock.install()
        var wasPlaying = false
        while !Task.isCancelled {
            try? await Task.sleep(nanoseconds: 500_000_000)
            let playing = model.phase == .playing
            // Coming (back) into play — the start, a resume — restarts the quiet clock.
            if playing && !wasPlaying { lastAct = Date() }
            wasPlaying = playing
            if model.phase == .intro { nudges = 0 }
            guard nudgeEligible, nudges < 3, !LibraryVoice.speaking else { continue }
            let quiet = Date().timeIntervalSince(max(lastAct, TouchClock.last))
            guard quiet >= (nudges == 0 ? 6 : 12) else { continue }
            let step = spec.howTo[nudges % spec.howTo.count]
            nudges += 1
            lastAct = Date()
            ShellVoice.say(step.text)
            withAnimation(.easeOut(duration: 0.25)) { nudgeHand = true }
            #if DEBUG
            // The hand's appearance is a moment a capture can freeze on (LUDUS_FREEZE=[Nudge]).
            if ArcadeModel.paceLog { print("[Nudge] hand \(nudges)"); fflush(stdout); LudusFreeze.see("[Nudge] hand \(nudges)") }
            #endif
            try? await Task.sleep(nanoseconds: 2_600_000_000)
            withAnimation(.easeIn(duration: 0.3)) { nudgeHand = false }
        }
    }

    // MARK: Intro → 3-2-1 → play

    /// First two plays of a game: the full, spoken how-to. After that, straight into a 3-2-1 — or,
    /// once a laurel has opened a later starting level, a quick "start where?" card first.
    private func prepareIntro() {
        guard model.phase == .intro else { return }
        if !model.startChoices.contains(model.startLevel) { model.startLevel = 1 }
        fullIntro = LudusPlays.wantsFullIntro(model.key)
        introReady = true
        if !fullIntro && model.startChoices.count == 1 { startCount(at: 1) }
    }

    @ViewBuilder private func intro(_ layout: ArcadeLayout) -> some View {
        if introReady && count == nil {
            ArcadeIntroView(spec: spec, model: model, full: fullIntro, landscape: layout.landscape,
                            onClose: onClose,
                            onHelp: { withAnimation(.easeOut(duration: 0.2)) { fullIntro = true } },
                            onStart: { lv in startCount(at: lv) })
                .transition(.opacity)
        }
    }

    private func startCount(at level: Int) {
        ShellVoice.stop()
        countSeq += 1
        let seq = countSeq
        countLevel = level
        withAnimation(.easeOut(duration: 0.2)) {
            if model.phase == .over { model.phase = .intro }
            count = 3
        }
        Sfx.play(.tick)
        func step(_ n: Int) {
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.7) {
                guard seq == countSeq, count != nil else { return }
                #if DEBUG
                // LUDUS_COUNT_HOLD=n: the 3-2-1 stops on n (3, 2, 1, or 0 = "Go!") for a screenshot.
                if let h = Int(ProcessInfo.processInfo.environment["LUDUS_COUNT_HOLD"] ?? ""), n < h { return }
                #endif
                withAnimation(.spring(response: 0.3, dampingFraction: 0.6)) { count = n }
                if n > 0 {
                    Sfx.play(.tick)
                    step(n - 1)
                } else {
                    Sfx.play(.whoosh)
                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.45) {
                        guard seq == countSeq else { return }
                        withAnimation(.easeOut(duration: 0.2)) { count = nil; model.begin(level: countLevel) }
                    }
                }
            }
        }
        step(2)
    }

    private func cancelCount() {
        countSeq += 1
        withAnimation(.easeOut(duration: 0.15)) { count = nil }
    }

    /// Leaving from the pause card: the run ends (keeping what it earned) and the game closes at once;
    /// the world page shows the coins as a toast.
    private func leave() {
        ShellVoice.stop()
        let den = model.den
        leaving = true
        model.finish("You left")
        if den > 0 { ShellToast.shared.show(coins: den) }
        onClose()
    }

    // MARK: Coins

    private func flyCoins(size: CGSize) {
        guard model.phase == .playing || model.phase == .celebrating, purseFrame != .zero else { return }
        let n = min(max(model.lastPay, 1), 6)
        let base = CGPoint(x: size.width / 2, y: size.height * 0.5)
        let batch = (0..<n).map { i in
            FlyingCoin(from: CGPoint(x: base.x + .random(in: -50...50), y: base.y + .random(in: -40...40)),
                       delay: Double(i) * 0.07)
        }
        coins.append(contentsOf: batch)
        let ids = Set(batch.map(\.id))
        DispatchQueue.main.asyncAfter(deadline: .now() + CoinSprite.flight) {
            pursePulse += 1
            Sfx.play(.coin, volume: 0.3)
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + CoinSprite.flight + Double(n) * 0.07 + 0.1) {
            coins.removeAll { ids.contains($0.id) }
        }
    }

    // MARK: Feel (ShellFeel.swift)

    /// Where the last right answer happened: the point the game reported (`model.burst(at:)`), else
    /// where the child last touched (a tap or a drop), else the middle of the play area.
    private func hitPoint(_ size: CGSize) -> CGPoint {
        let now = Date()
        if let b = model.burstPoint, now.timeIntervalSince(b.when) < 0.6 { return b.at }
        if now.timeIntervalSince(TouchClock.lastPointAt) < 0.9, shellOnScreen.width > 0, size.width > 0 {
            let k = shellOnScreen.width / size.width        // >1 when the stage is scaled up (iPad)
            let p = CGPoint(x: (TouchClock.lastPoint.x - shellOnScreen.minX) / k,
                            y: (TouchClock.lastPoint.y - shellOnScreen.minY) / k)
            // Below the HUD row and on the screen: a touch up in the HUD isn't where an answer is.
            if p.x >= 0, p.x <= size.width, p.y >= 70, p.y <= size.height { return p }
        }
        return CGPoint(x: size.width / 2, y: size.height * 0.5)
    }

    private func fireBurst(at p: CGPoint, big: Bool) {
        guard model.phase == .playing || model.phase == .celebrating else { return }
        if bursts.count >= 4 { bursts.removeFirst() }
        let b = ShellBurst(at: p, big: big, seed: Int.random(in: 0..<10_000))
        bursts.append(b)
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.8 * ArcadeFX.hold) { bursts.removeAll { $0.id == b.id } }
    }

    private func floatPraise(_ text: String, at p: CGPoint) {
        guard !text.isEmpty, model.phase == .playing || model.phase == .celebrating else { return }
        if praises.count >= 2 { praises.removeFirst() }
        let item = ShellPraise(text: text, at: p)
        praises.append(item)
        DispatchQueue.main.asyncAfter(deadline: .now() + 1.3 * ArcadeFX.hold) { praises.removeAll { $0.id == item.id } }
    }

    /// ×5, ×10 …: a big burst at the purse (where the flame is) and the cheer in the HUD's notice
    /// slot over the laurel path (never on the play area). The sting and the bonus coin follow
    /// from the model a beat later.
    private func streakMoment(size: CGSize) {
        let n = model.combo
        let purse = purseFrame == .zero ? CGPoint(x: size.width - 50, y: 40) : CGPoint(x: purseFrame.midX, y: purseFrame.midY)
        // A small burst (the big one spilled over the game's prompt card); the cheer carries the moment.
        fireBurst(at: purse, big: false)
        post(.cheer(ArcadePraise.streak(n), n))
        Haptics.success()
    }

    private func missReaction() {
        // Level I is practice (no heart lost): a gentler glow.
        let peak = model.level == 1 ? 0.55 : 1.0
        #if DEBUG
        if ArcadeFX.hold > 1 { NSLog("[Feel] miss glow %.2f shake %@", peak, reduceMotion ? "off" : "on") }
        #endif
        withAnimation(.easeOut(duration: 0.06)) { missGlow = peak }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.06) {
            withAnimation(.easeIn(duration: 0.25 * ArcadeFX.hold)) { missGlow = 0 }
        }
        guard !reduceMotion else { return }
        shakeT = 0
        // (The shake keeps its real speed under LUDUS_FX_HOLD: a held screenshot shows the glow
        // with the scene already back in place, never caught mid-shake.)
        withAnimation(.linear(duration: 0.32)) { shakeT = 1 }
    }

    /// Queue a HUD notice: shown now if the slot is free, else after the ones before it. A newer
    /// level or cheer replaces a waiting one of the same kind (no stale "Level 3!" after level 4).
    private func post(_ n: HUDNotice) {
        guard model.phase == .playing else { return }
        if notice == nil { show(n); return }
        noticeQueue.removeAll { $0.kind == n.kind }
        if notice?.kind == n.kind && n.kind != .hearts {
            // Same kind showing: swap it in place (the timer restarts).
            show(n); return
        }
        noticeQueue.append(n)
    }

    private func show(_ n: HUDNotice) {
        #if DEBUG
        // Bot runs log each HUD notice as it comes up ("[Notice] Now hearts count!", as on Android),
        // so the order can be checked and a capture can wait for the right one.
        if ProcessInfo.processInfo.environment["LUDUS_BOT"] != nil { print("[Notice] \(n.text)"); fflush(stdout) }
        LudusFreeze.see("[Notice] \(n.text)")
        #endif
        withAnimation(LudusMotion.anim(.spring(response: 0.35, dampingFraction: 0.7))) { notice = n }   // Reduce Motion: a plain fade
        DispatchQueue.main.asyncAfter(deadline: .now() + n.duration * ArcadeFX.hold) {
            guard notice?.id == n.id else { return }
            if noticeQueue.isEmpty || model.phase != .playing {
                withAnimation(.easeIn(duration: 0.25)) { notice = nil }
                noticeQueue.removeAll()
            } else {
                show(noticeQueue.removeFirst())
            }
        }
    }

    private func clearNotices() {
        noticeQueue.removeAll()
        if notice != nil { withAnimation(.easeOut(duration: 0.15)) { notice = nil } }
    }

    // MARK: HUD

    private func openHelp() {
        guard model.phase == .playing, !model.dying else { return }
        helpMode = true
        withAnimation(.easeOut(duration: 0.2)) { model.pause() }
    }

    private func pauseRun() {
        helpMode = false
        withAnimation(.easeOut(duration: 0.2)) { model.pause() }
    }

    /// The laurel path on smoked glass (replaces the old GRADUS pill): where the run stands, the
    /// wreaths ahead, the way to the next step filling.
    private var path: some View {
        LaurelPath(goal: model.goal, level: model.level, best: LudusProgress.maxLevel(model.key),
                   progress: Double(model.progress) / Double(max(1, model.perLevel(model.level))),
                   style: .hud, pulse: levelPulse)
            .padding(.horizontal, 6)
            .background(luGlass(14))
            // The HUD's notices ("Level 4!", "Now hearts count!", "On fire!") take the path's place
            // for a moment, one at a time — inside the HUD row, never over the play area. The path
            // stays in the layout underneath (faded), so nothing shifts.
            .opacity(notice == nil ? 1 : 0.25)
            .overlay {
                if let n = notice {
                    HUDNoticeView(notice: n, feel: feel)
                        .id(n.id)
                        .motionSafeTransition(.scale(scale: 0.6).combined(with: .opacity))
                }
            }
    }

    private var status: some View {
        // The streak flame rides inside the purse (beside the coins) from ×3.
        StatusPill(hearts: model.hearts, maxHearts: model.maxHearts, showHearts: showHearts,
                   practice: model.level == 1, den: model.den, pulse: pursePulse,
                   streak: model.phase == .playing ? model.combo : 0)
            .animation(.spring(response: 0.3, dampingFraction: 0.6), value: model.combo >= 3)
    }

    private var hud: some View {
        VStack {
            HStack(alignment: .top, spacing: 6) {
                // Mid-run, ✕ pauses first: leaving from the pause card keeps what the run earned.
                LudusCloseButton { pauseRun() }
                HelpButton { openHelp() }
                path.frame(maxWidth: .infinity)
                status
            }
            Spacer()
        }
        .padding(.horizontal, 10).padding(.top, 4)
        .opacity(model.phase == .playing ? 1 : 0)
    }

    /// Landscape tablet: the HUD moves off the play column into the side rails, a size up, the
    /// laurel path as wide as its rail allows.
    private func rails(_ layout: ArcadeLayout) -> some View {
        let k = ArcadeLayout.railScale
        return HStack(alignment: .top, spacing: 0) {
            HStack(spacing: 10) {
                LudusCloseButton { pauseRun() }
                HelpButton { openHelp() }
            }
            .scaleEffect(k, anchor: .topLeading)
            .padding(.leading, 16).padding(.top, 16)
            Spacer(minLength: 0)
            VStack(alignment: .trailing, spacing: 12) {
                path.frame(width: layout.railPathWidth)
                status
            }
            .scaleEffect(k, anchor: .topTrailing)
            .padding(.trailing, 16).padding(.top, 16)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
        .opacity(model.phase == .playing ? 1 : 0)
    }

    /// Landscape tablet, wide game: the phone's HUD row, kept to the corners (the laurel path at
    /// rail size, not stretched across the screen), so ✕ and ? stay big and the middle is play.
    private var cornerHUD: some View {
        VStack {
            HStack(alignment: .top, spacing: 8) {
                LudusCloseButton { pauseRun() }
                HelpButton { openHelp() }
                Spacer(minLength: 0)
                path.frame(width: ArcadeLayout.cornerPathWidth)
                status
            }
            Spacer()
        }
        .padding(.horizontal, 14).padding(.top, 6)
        .opacity(model.phase == .playing ? 1 : 0)
    }
}

/// How a game sits on the screen. On a phone, or a tablet held upright, it fills the stage. On a
/// tablet held sideways, the stage is wider than tall: most games play in an upright column
/// (`columnWidth`, about what they were designed for) with the scene running on behind the side
/// rails, which carry the HUD. Naturally wide games (`wideGames`) keep the full width.
struct ArcadeLayout: Equatable {
    /// How soft the scene goes behind a pause, laurel or game-over card (Android: the same look).
    static let veilBlur: CGFloat = 7
    static let columnWidth: CGFloat = 600
    /// The least each side rail keeps beside the column (stage points): room for ✕ ? and the path.
    static let minRail: CGFloat = 170
    /// Rail HUD pieces draw a size up from the phone's.
    static let railScale: CGFloat = 1.12
    /// The laurel path in a wide game's corner HUD.
    static let cornerPathWidth: CGFloat = 210
    /// Games whose play field is horizontal (number lines, maps, races): full width sideways.
    static let wideGames: Set<GameID> = [.ballista, .zooFerry, .agrippaMap, .pigeonPost, .pianoMouse]

    let landscape: Bool
    let column: Bool
    /// How far the screen runs on past each side of the column (0 when there's no column).
    let bleed: CGFloat
    init(size: CGSize, wide: Bool) {
        landscape = size.width > size.height && size.width >= 900
        column = landscape && !wide
        bleed = column ? max(0, (size.width - Self.columnWidth) / 2) : 0
    }
    /// The laurel path's width in a side rail (before `railScale`): what the rail leaves.
    var railPathWidth: CGFloat { min(220, max(120, (bleed - 32) / Self.railScale)) }
    /// Pause / game-over card width.
    var cardWidth: CGFloat { landscape ? 540 : 440 }
    // A change of shape (not a resize within it) is what pauses a run.
    static func == (a: Self, b: Self) -> Bool { a.landscape == b.landscape && a.column == b.column }
}

private struct HUDOnTopKey: EnvironmentKey { static let defaultValue = true }
extension EnvironmentValues {
    /// False when the shell shows the HUD in side rails (landscape tablet), so games don't reserve
    /// room for it at the top of the play area (use `HUDSpace`).
    var ludusHUDOnTop: Bool {
        get { self[HUDOnTopKey.self] }
        set { self[HUDOnTopKey.self] = newValue }
    }
}

private struct ColumnBleedKey: EnvironmentKey { static let defaultValue: CGFloat = 0 }
extension EnvironmentValues {
    /// In the landscape column: how far the screen runs on past each side of the play area. Scenery
    /// a game draws in its play area (a street, a river, a sandy floor) widens by this on both
    /// sides (`ludusBleed`), so the column melts into the scene instead of ending in hard edges.
    var ludusColumnBleed: CGFloat {
        get { self[ColumnBleedKey.self] }
        set { self[ColumnBleedKey.self] = newValue }
    }
}

extension View {
    /// Widens a piece of play-area scenery past the column's edges (see `ludusColumnBleed`).
    /// The view is laid out that much wider, centred where it was.
    func ludusBleed() -> some View { modifier(LudusBleed()) }
}

private struct LudusBleed: ViewModifier {
    @Environment(\.ludusColumnBleed) private var bleed
    func body(content: Content) -> some View { content.padding(.horizontal, -bleed) }
}

/// Reads `ludusColumnBleed` for play content written straight inside `ArcadeShell { … }` (the
/// game view's own body sits outside the shell, where the value isn't set yet).
struct LudusColumnBleedReader<C: View>: View {
    @Environment(\.ludusColumnBleed) private var bleed
    @ViewBuilder let content: (CGFloat) -> C
    var body: some View { content(bleed) }
}

extension View {
    /// For a painted scene laid out in the column's own proportions (so it can't just be widened):
    /// a mirror image of it on each side of the column, so its sky, walls and ground run on
    /// seamlessly past the edges. Decoration only (no taps); nothing at all outside the column.
    func ludusMirrorBleed() -> some View { modifier(LudusMirrorBleed()) }
}

private struct LudusMirrorBleed: ViewModifier {
    @Environment(\.ludusColumnBleed) private var bleed
    func body(content: Content) -> some View {
        content.background {
            if bleed > 0 {
                GeometryReader { g in
                    let w = g.size.width, h = g.size.height
                    ZStack {
                        ForEach([-1.0, 1.0], id: \.self) { side in
                            content
                                .frame(width: w, height: h)
                                .scaleEffect(x: -1, y: 1)
                                .offset(x: side * w)
                        }
                    }
                    .allowsHitTesting(false)
                    .accessibilityHidden(true)
                }
            }
        }
    }
}

/// The gap a game leaves at the top of its play area for the shell's HUD row. Shrinks
/// to a small margin when the HUD lives in the side rails instead.
struct HUDSpace: View {
    var height: CGFloat = 56
    @Environment(\.ludusHUDOnTop) private var onTop
    init(_ height: CGFloat = 56) { self.height = height }
    var body: some View { Color.clear.frame(height: onTop ? height : 12) }
}

/// Every game is laid out for a phone. On a tablet the game is laid out on a phone-height stage
/// (`designHeight` points tall, as wide as the screen's shape allows, so wider than a phone) and
/// scaled up to fill the screen: an iPad shows the same game a third to a half bigger, with the
/// phone's proportions, instead of phone-sized pieces floating in empty space. The screen's real
/// safe-area insets are handed to the stage in its own (scaled) points. Games that need
/// screen-relative geometry use the `LudusStage.space` coordinate space, never `.global`.
struct LudusStage<Content: View>: View {
    static var space: String { "ludusStage" }
    /// The phone height games are designed against (iPhone Pro ≈ 874, Pro Max ≈ 956).
    static var designHeight: CGFloat { 900 }
    /// Sideways tablets lay out on a shorter stage, so they still scale up (11" ≈ 1.03×, 13" ≈ 1.28×)
    /// rather than dropping to phone point sizes on a big screen.
    static var landscapeDesignHeight: CGFloat { 800 }
    /// A game held sideways plays on a shorter stage still, so its pieces come out about 1.2× on an
    /// 11" iPad (1.45× on a 13"): the column game's play area is then ~720 × 820 pt instead of a
    /// phone-sized 615. The stage is kept at least `arcadeMinWidth` wide, so the 600-pt column
    /// always has its rails beside it (that caps the 13" scale).
    static var arcadeLandscapeHeight: CGFloat { 680 }
    static var arcadeMinWidth: CGFloat { ArcadeLayout.columnWidth + 2 * ArcadeLayout.minRail }
    /// 1 on phones (and narrow windows); height ÷ the design height on wider screens.
    static func scale(width: CGFloat, height: CGFloat, arcade: Bool = false) -> CGFloat {
        if width < 600 { return 1 }
        if height >= width { return max(1, height / designHeight) }
        if arcade { return max(1, min(height / arcadeLandscapeHeight, width / arcadeMinWidth)) }
        return max(1, height / landscapeDesignHeight)
    }
    /// The whole screen in stage points (for code that must size against the physical screen).
    static var screen: CGSize {
        let b = UIScreen.main.bounds.size
        let k = scale(width: b.width, height: b.height)
        return CGSize(width: b.width / k, height: b.height / k)
    }

    /// Where a game's play area starts below the screen's top edge, in stage points (the shell's
    /// top inset: the safe area, at least the status bar's room on a tablet). Backdrop art that
    /// must hang under the HUD (an awning, bunting) is placed from here, as on Android.
    static var arcadeTop: CGFloat {
        let win = UIApplication.shared.connectedScenes.compactMap { ($0 as? UIWindowScene)?.keyWindow }.first
        let ins = win?.safeAreaInsets.top ?? 0
        let b = UIScreen.main.bounds.size
        let k = scale(width: b.width, height: b.height, arcade: true)
        return k == 1 ? ins : max(ins, 24) / k
    }

    /// A game (`ArcadeShell`): the shorter sideways stage (`arcadeLandscapeHeight`).
    var arcade = false
    @ViewBuilder let content: () -> Content

    init(arcade: Bool = false, @ViewBuilder content: @escaping () -> Content) {
        self.arcade = arcade; self.content = content
    }

    var body: some View {
        GeometryReader { g in
            let ins = g.safeAreaInsets
            let w = g.size.width + ins.leading + ins.trailing
            let h = g.size.height + ins.top + ins.bottom
            let k = Self.scale(width: w, height: h, arcade: arcade)
            if k == 1 {
                content().coordinateSpace(name: Self.space)
            } else {
                // The stage ignores the real insets (so nothing inside sees them in screen points)
                // and carries its own, converted to stage points.
                // A game (and the album, the players' page, the Tabularium and the duel) hides the status
                // bar, and an iPad without a notch then has no top inset at all: the HUD or the back
                // button would sit against the screen's rounded top edge. Keep the status bar's room
                // (as Android does under its hidden status bar).
                let top = max(ins.top, 24)
                content()
                    .safeAreaInset(edge: .top, spacing: 0) { Color.clear.frame(height: top / k) }
                    .safeAreaInset(edge: .bottom, spacing: 0) { Color.clear.frame(height: ins.bottom / k) }
                    .frame(width: w / k, height: h / k)
                    .ignoresSafeArea()
                    .coordinateSpace(name: Self.space)
                    .scaleEffect(k)
                    .frame(width: w, height: h)
                    .position(x: w / 2 - ins.leading, y: h / 2 - ins.top)
            }
        }
    }
}

extension ArcadeShell where Backdrop == LudusBackground {
    /// The house look (no custom scene).
    init(model: Model, spec: GameSpec, accent: UInt = Lu.gold, showHearts: Bool = true,
         onClose: @escaping () -> Void,
         @ViewBuilder content: () -> Content) {
        self.init(model: model, spec: spec, accent: accent, showHearts: showHearts, onClose: onClose,
                  backdrop: { LudusBackground() }, content: content)
    }
}


// MARK: - Idle nudge pieces

/// When the screen was last touched, anywhere (for the shell's idle nudge). A watcher on the window
/// sees every touch begin and move without ever recognizing, delaying or cancelling anything.
@MainActor
enum TouchClock {
    private(set) static var last = Date.distantPast
    /// Where the screen was last touched (window points) and when — the shell's burst comes from
    /// there when a right answer follows a tap or a drop.
    private(set) static var lastPoint = CGPoint.zero
    private(set) static var lastPointAt = Date.distantPast
    static func touched() { last = Date() }
    static func touched(at p: CGPoint) { last = Date(); lastPoint = p; lastPointAt = last }

    static func install() {
        for scene in UIApplication.shared.connectedScenes {
            guard let ws = scene as? UIWindowScene else { continue }
            for w in ws.windows where !(w.gestureRecognizers ?? []).contains(where: { $0 is TouchWatcher }) {
                w.addGestureRecognizer(TouchWatcher())
            }
        }
    }

    private final class TouchWatcher: UIGestureRecognizer, UIGestureRecognizerDelegate {
        init() {
            super.init(target: nil, action: nil)
            cancelsTouchesInView = false
            delaysTouchesBegan = false
            delaysTouchesEnded = false
            delegate = self
        }
        private func note(_ touches: Set<UITouch>) {
            if let t = touches.first { TouchClock.touched(at: t.location(in: nil)) } else { TouchClock.touched() }
        }
        override func touchesBegan(_ touches: Set<UITouch>, with event: UIEvent) { note(touches) }
        override func touchesMoved(_ touches: Set<UITouch>, with event: UIEvent) { note(touches) }
        override func touchesEnded(_ touches: Set<UITouch>, with event: UIEvent) { note(touches); state = .failed }
        override func touchesCancelled(_ touches: Set<UITouch>, with event: UIEvent) { state = .failed }
        func gestureRecognizer(_ g: UIGestureRecognizer, shouldRecognizeSimultaneouslyWith o: UIGestureRecognizer) -> Bool { true }
    }
}

/// The idle nudge's hint: a hand pressing over the play area with a ring rippling out under it.
/// Only a picture — it can't be touched.
struct IdleNudgeHand: View {
    @State private var press = false
    @State private var ripple = false
    var body: some View {
        ZStack {
            Circle().stroke(Color(hex: Lu.gold), lineWidth: 4)
                .frame(width: 90, height: 90)
                .scaleEffect(ripple ? 1.6 : 0.5)
                .opacity(ripple ? 0 : 0.9)
            Text("👆").font(.system(size: 64))
                .shadow(color: .black.opacity(0.45), radius: 4, y: 3)
                .offset(y: press ? 34 : 50)
                .scaleEffect(press ? 0.92 : 1)
        }
        .frame(width: 160, height: 160)
        .onAppear {
            withAnimation(.easeInOut(duration: 0.5).repeatForever(autoreverses: true)) { press = true }
            withAnimation(.easeOut(duration: 1).repeatForever(autoreverses: false)) { ripple = true }
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

// MARK: - Game emblems

/// A game's emblem (intro card, world page, Tabularium). Usually an emoji; a game with no fitting
/// emoji names a drawn one instead (`"draw:pharos"` — there is no lighthouse emoji, and 🗼 is
/// the Tokyo Tower).
struct GameEmblem: View {
    let icon: String
    let size: CGFloat           // the emoji's font size; a drawn emblem fills the same box
    var body: some View {
        switch icon {
        case "draw:pharos": PharosEmblem().frame(width: size * 1.15, height: size * 1.2)
        default: Text(icon).font(.system(size: size))
        }
    }
}

/// A little lighthouse: a striped tower on a rock, its lamp lit and throwing two beams.
struct PharosEmblem: View {
    var body: some View {
        Canvas { ctx, s in
            let w = s.width, h = s.height
            func pt(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: x * w, y: y * h) }
            let ink = Color(hex: 0x3b2410), lw = max(1, w * 0.03)
            // Beams.
            for side in [-1.0, 1.0] as [CGFloat] {
                var b = Path()
                b.move(to: pt(0.5, 0.22))
                b.addLine(to: pt(0.5 + side * 0.5, 0.06)); b.addLine(to: pt(0.5 + side * 0.5, 0.36)); b.closeSubpath()
                ctx.fill(b, with: .linearGradient(Gradient(colors: [Color(hex: 0xffe680).opacity(0.95), Color(hex: 0xffe680).opacity(0.05)]),
                                                  startPoint: pt(0.5, 0.22), endPoint: pt(0.5 + side * 0.5, 0.22)))
            }
            // Rock and sea.
            var rock = Path()
            rock.move(to: pt(0.1, 0.97)); rock.addQuadCurve(to: pt(0.5, 0.82), control: pt(0.2, 0.82))
            rock.addQuadCurve(to: pt(0.9, 0.97), control: pt(0.8, 0.82)); rock.closeSubpath()
            ctx.fill(rock, with: .color(Color(hex: 0x7a6650)))
            ctx.fill(Path(roundedRect: CGRect(x: 0, y: 0.93 * h, width: w, height: 0.07 * h), cornerRadius: 0.035 * h),
                     with: .color(Color(hex: 0x3f87b3)))
            // Tower: a tapering trapezoid with red bands.
            let tower = Path { p in
                p.move(to: pt(0.39, 0.34)); p.addLine(to: pt(0.61, 0.34))
                p.addLine(to: pt(0.67, 0.88)); p.addLine(to: pt(0.33, 0.88)); p.closeSubpath()
            }
            ctx.fill(tower, with: .color(Color(hex: 0xfbf3df)))
            var bands = ctx
            bands.clip(to: tower)
            for y in [0.43, 0.61, 0.79] as [CGFloat] {
                bands.fill(Path(CGRect(x: 0, y: y * h, width: w, height: 0.09 * h)), with: .color(Color(hex: 0xd8473a)))
            }
            ctx.stroke(tower, with: .color(ink), lineWidth: lw)
            ctx.fill(Path(roundedRect: CGRect(x: 0.46 * w, y: 0.74 * h, width: 0.08 * w, height: 0.14 * h), cornerRadius: 0.04 * w),
                     with: .color(ink))
            // Gallery, lantern room, dome.
            ctx.fill(Path(roundedRect: CGRect(x: 0.33 * w, y: 0.31 * h, width: 0.34 * w, height: 0.05 * h), cornerRadius: 0.02 * w),
                     with: .color(ink))
            ctx.fill(Path(ellipseIn: CGRect(x: 0.32 * w, y: 0.07 * h, width: 0.36 * w, height: 0.3 * h)), with: .color(Color(hex: 0xffd27a).opacity(0.5)))
            let lamp = CGRect(x: 0.41 * w, y: 0.17 * h, width: 0.18 * w, height: 0.14 * h)
            ctx.fill(Path(lamp), with: .color(Color(hex: 0xfff3b0)))
            ctx.stroke(Path(lamp), with: .color(ink), lineWidth: lw)
            var dome = Path()
            dome.move(to: pt(0.38, 0.175)); dome.addQuadCurve(to: pt(0.62, 0.175), control: pt(0.5, 0.03)); dome.closeSubpath()
            ctx.fill(dome, with: .color(Color(hex: 0xd8473a)))
            ctx.stroke(dome, with: .color(ink), lineWidth: lw)
        }
    }
}
