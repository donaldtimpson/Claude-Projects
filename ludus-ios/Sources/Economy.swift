import SwiftUI

// MARK: - The Ludus economy
//
// Two coins, two jobs:
//   • DENARII (silver) — spending money, earned in every game by `pay` below ("frontier pay"). They
//     buy picture-fact cards for the Album (Album/) and everyday prizes a grown-up writes.
//   • AUREI (gold) — earned only by LAURELS: bronze 1, silver 2 more, gold 3 more (6 a game, 240 in
//     all). Computed from progress, never bought. Gold buys the Album's Wonders page and big prizes.
//
// RANK is pinned to aurei EARNED (not the balance), so spending never demotes a child:
//   Tiro → Legionary (5) → Centurion (20) → Tribune (45) → Legate (80) → Consul (130) → Caesar (200).

enum LudusEconomy {
    static let spentAureiKey = "ludus_aurei_spent"

    // MARK: Frontier pay — the one payout rule (GameKit's `hit()` calls it)
    //
    // A right answer pays 2 when the child plays at or above their OWN best Gradus in that game, else
    // 1; climbing a level pays 10 when it's a new best, else 5. Relative to the child, so a 7-year-old
    // at the edge of what they can do earns as much as a 12-year-old at theirs, and farming the easy
    // first levels of a game you've mastered pays half.
    //
    // `level` is the level being played (for a climb: the level just reached); `best` is the child's
    // best level in this game BEFORE this answer was recorded.
    static func pay(level: Int, best: Int, climbed: Bool = false) -> Int {
        climbed ? (level > best ? 10 : 5) : (level >= best ? 2 : 1)
    }

    // MARK: Aurei

    /// Aurei earned so far — from every laurel held across the arcade.
    static var aureiEarned: Int {
        var n = 0
        for w in ludusWorlds {
            for g in w.games where g.playable { n += [0, 1, 3, 6][g.medal.rawValue] }
        }
        return n
    }
    static var aureiSpent: Int { LudusStore.defaults.integer(forKey: spentAureiKey) }
    static var aurei: Int { max(0, aureiEarned - aureiSpent) }

    static func spendAurei(_ n: Int) {
        LudusStore.defaults.set(aureiSpent + n, forKey: spentAureiKey)
    }
    static func spendDenarii(_ n: Int) {
        LudusStore.defaults.set(max(0, LudusStore.denarii - n), forKey: LudusStore.denariiKey)
    }

    /// Laurels held across the arcade (each game: bronze, silver, gold — 120 in all).
    static var laurels: Int {
        ludusWorlds.flatMap(\.games).filter(\.playable).reduce(0) { $0 + $1.medal.rawValue }
    }
    static var laurelsPossible: Int { ludusWorlds.flatMap(\.games).filter(\.playable).count * 3 }

    // MARK: Rank

    struct Rank { let index: Int; let name: String; let next: Int? }
    /// Runs the whole way to the 240 aurei the laurels can earn, so the last laurels still promote.
    /// (Ranks past Centurion reuse the top insignia art, `Rank3` / `Standard3`, until they get their own.)
    static let rankSteps: [(String, Int)] = [("Tiro", 0), ("Legionary", 5), ("Centurion", 20), ("Tribune", 45),
                                             ("Legate", 80), ("Consul", 130), ("Caesar", 200)]
    static var rank: Rank { rank(forAurei: aureiEarned) }
    static func rank(forAurei a: Int) -> Rank {
        var i = 0
        for (k, s) in rankSteps.enumerated() where a >= s.1 { i = k }
        return Rank(index: i, name: rankSteps[i].0, next: i + 1 < rankSteps.count ? rankSteps[i + 1].1 : nil)
    }

    // MARK: Words

    /// "1 denarius" / "12 denarii" — the spoken and written name of an amount of silver.
    static func silver(_ n: Int) -> String { "\(n) silver coin\(n == 1 ? "" : "s")" }
    static func gold(_ n: Int) -> String { "\(n) gold coin\(n == 1 ? "" : "s")" }

    /// The current player's name, or nil (single unnamed player).
    @MainActor static var playerName: String? { LudusProfiles.shared.current?.name }
}

/// "The Library" → "the Library" for use mid-sentence.
func midSentence(_ name: String) -> String { name.hasPrefix("The ") ? "the " + name.dropFirst(4) : name }
