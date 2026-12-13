package com.timpsonlyceum.ludus.core

// MARK: - The Ludus economy (Economy.swift)
//
// Two coins, two jobs:
//   • DENARII (silver) — spending money, earned in every game by `pay` below ("frontier pay").
//   • AUREI (gold) — earned only by LAURELS: bronze 1, silver 2 more, gold 3 more (6 a game, 240 in
//     all). Computed from progress, never bought.
// RANK is pinned to aurei EARNED (not the balance), so spending never demotes a child:
//   Tiro → Legionary (5) → Centurion (20) → Tribune (45) → Legate (80) → Consul (130) → Caesar (200).

object LudusEconomy {
    const val spentAureiKey = "ludus_aurei_spent"

    // Frontier pay, by the level — the one payout rule (GameKit's `hit()` calls it). Each level holds
    // a purse — 12 when the child plays at or above their OWN best Gradus in that game, else 6 —
    // shared out over the level's right answers, fractions carried; climbing pays 10 more when it's
    // a new best, else 5.
    const val frontierPurse = 12
    const val replayPurse = 6
    /** A typical day of play, in silver (the album's pacing and the prize suggestions assume it). */
    const val silverPerDay = 325

    /** The silver a whole level pays over its right answers. */
    fun levelPurse(level: Int, best: Int): Int = if (level >= best) frontierPurse else replayPurse

    /** The `k`-th right answer (1…n) of a level that needs `n`: its share of the purse, fractions
     *  carried (floor(k·P/n) − floor((k−1)·P/n)), so the n answers pay exactly the purse. */
    fun pay(answer: Int, of: Int, level: Int, best: Int): Int {
        val p = levelPurse(level, best)
        val n = maxOf(1, of)
        val k = minOf(maxOf(1, answer), n)
        return k * p / n - (k - 1) * p / n
    }

    /** Climbing to `level` (the level just reached): 10 for a new best, else 5. */
    fun climbBonus(level: Int, best: Int): Int = if (level > best) 10 else 5

    // MARK: Aurei

    /** Aurei earned so far — from every laurel held across the arcade. */
    val aureiEarned: Int
        get() {
            var n = 0
            for (w in ludusWorlds) for (g in w.games) if (g.playable) n += intArrayOf(0, 1, 3, 6)[g.medal.rawValue]
            return n
        }
    val aureiSpent: Int get() = LudusStore.defaults.integer(spentAureiKey)
    val aurei: Int get() = maxOf(0, aureiEarned - aureiSpent)

    fun spendAurei(n: Int) = LudusStore.defaults.set(spentAureiKey, aureiSpent + n)
    fun spendDenarii(n: Int) = LudusStore.defaults.set(LudusStore.denariiKey, maxOf(0, LudusStore.denarii - n))

    /** Laurels held across the arcade (each game: bronze, silver, gold — 120 in all). */
    val laurels: Int get() = ludusWorlds.flatMap { it.games }.filter { it.playable }.sumOf { it.medal.rawValue }
    val laurelsPossible: Int get() = ludusWorlds.flatMap { it.games }.count { it.playable } * 3

    // MARK: Rank

    data class Rank(val index: Int, val name: String, val next: Int?)

    /** Runs the whole way to the 240 aurei the laurels can earn. */
    val rankSteps: List<Pair<String, Int>> = listOf(
        "Tiro" to 0, "Legionary" to 5, "Centurion" to 20, "Tribune" to 45,
        "Legate" to 80, "Consul" to 130, "Caesar" to 200,
    )
    val rank: Rank get() = rank(aureiEarned)
    fun rank(forAurei: Int): Rank {
        var i = 0
        for ((k, s) in rankSteps.withIndex()) if (forAurei >= s.second) i = k
        return Rank(i, rankSteps[i].first, if (i + 1 < rankSteps.size) rankSteps[i + 1].second else null)
    }

    // MARK: Words

    /** "1 silver coin" / "12 silver coins" — the spoken and written name of an amount of silver. */
    fun silver(n: Int) = "$n silver coin${if (n == 1) "" else "s"}"
    fun gold(n: Int) = "$n gold coin${if (n == 1) "" else "s"}"

    /** The current player's name, or null (single unnamed player). */
    val playerName: String? get() = LudusProfiles.current?.name
}

/** The child's Roman rank (aurei earned; the parameter is legacy and ignored). */
fun ludusRank(forDenarii: Int = 0): String = LudusEconomy.rank.name

/** "The Library" → "the Library" for use mid-sentence. */
fun midSentence(name: String): String = if (name.startsWith("The ")) "the " + name.drop(4) else name

/** Roman numerals for small counts (I, II, III …). Digits above 39. */
fun romanNumeral(n: Int): String {
    if (n <= 0 || n >= 40) return "$n"
    val table = listOf(10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I")
    var v = n
    val s = StringBuilder()
    for ((value, sym) in table) while (v >= value) { s.append(sym); v -= value }
    return s.toString()
}
