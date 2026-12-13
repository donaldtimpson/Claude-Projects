package com.timpsonlyceum.ludus.core

// MARK: - Advancement: laurel goals, medals, per-game progress and plays (GameKit.swift)

/** The laurel goals of a game, in levels. */
data class GameGoal(val won: Int, val silver: Int, val gold: Int) {
    val levels: List<Int> get() = listOf(won, silver, gold)

    companion object {
        val standard = GameGoal(won = 3, silver = 5, gold = 8)
    }
}

enum class Medal(val rawValue: Int) {
    none(0), bronze(1), silver(2), gold(3);

    val hex: Int
        get() = when (this) {
            none -> Lu.line
            bronze -> 0xd08a4e
            silver -> 0xdcdfe4
            gold -> Lu.gold
        }

    val title: String
        get() = when (this) {
            none -> ""
            bronze -> "Bronze laurel"
            silver -> "Silver laurel"
            gold -> "Gold laurel"
        }

    /** The metal on a parchment ground (the in-game silver is too pale there). */
    val parchmentHex: Int
        get() = when (this) {
            none -> 0x8a6a3a
            bronze -> 0xa8612a
            silver -> 0x7f8b97
            gold -> 0xc28a12
        }

    val word: String get() = listOf("", "bronze", "silver", "gold")[rawValue]

    companion object {
        /** Which laurel a goal level gives. */
        fun at(level: Int, goal: GameGoal): Medal? = when (level) {
            goal.won -> bronze
            goal.silver -> silver
            goal.gold -> gold
            else -> null
        }
    }
}

/** Persistent per-game advancement (one key per game, next to `ludus_best_<game>`). */
object LudusProgress {
    fun levelKey(game: String) = "ludus_lvl_$game"
    fun maxLevel(game: String): Int = LudusStore.defaults.integer(levelKey(game))

    fun record(level: Int, game: String): Boolean {
        if (level <= maxLevel(game)) return false
        LudusStore.defaults.set(levelKey(game), level); return true
    }

    fun medal(level: Int, goal: GameGoal): Medal = when {
        level >= goal.gold -> Medal.gold
        level >= goal.silver -> Medal.silver
        level >= goal.won -> Medal.bronze
        else -> Medal.none
    }

    fun medal(game: String, goal: GameGoal): Medal = medal(maxLevel(game), goal)
    fun won(game: String, goal: GameGoal): Boolean = maxLevel(game) >= goal.won
}

/** How many runs a child has started in each game (the full intro shows for the first two). */
object LudusPlays {
    fun key(game: String) = "ludus_plays_$game"
    fun count(game: String): Int {
        val n = LudusStore.defaults.integer(key(game))
        // Saves from before this was counted: anyone past level 1 has clearly played it.
        return if (LudusProgress.maxLevel(game) > 1) maxOf(n, 2) else n
    }

    fun bump(game: String) {
        LudusStore.defaults.set(key(game), LudusStore.defaults.integer(key(game)) + 1)
    }

    /** The full spoken how-to plays for the first two runs; after that, straight in. */
    fun wantsFullIntro(game: String): Boolean = count(game) < 2
}

/** A short "how to play" line: a big glyph and a few words. */
data class HowTo(val icon: String, val text: String)
