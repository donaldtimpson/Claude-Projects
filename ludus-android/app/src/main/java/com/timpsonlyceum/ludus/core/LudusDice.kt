package com.timpsonlyceum.ludus.core

import kotlin.random.Random

/**
 * The few random picks a game makes for its content go through here (GameKit.swift `LudusDice`).
 * In a release build (and in a debug build without the hook) this is plain system randomness.
 * DEBUG `LUDUS_SEED=n` makes them a fixed SplitMix64 sequence — the same as on iOS — so a
 * side-by-side capture shows the same words, prices and pictures on both platforms.
 */
object LudusDice {
    private var state: ULong? = null
    private var loaded = false
    val seeded: Boolean get() { load(); return state != null && quiet.get() != true }
    private val quiet = ThreadLocal<Boolean>()
    /** Runs [f] on plain system randomness (this thread only): the self-checks sample hundreds of
     *  rounds, and on the seeded sequence they would use up a different count on each platform. */
    fun <T> quietly(f: () -> T): T {
        val was = quiet.get()
        quiet.set(true)
        try { return f() } finally { quiet.set(was) }
    }

    private fun load() {
        if (loaded) return
        loaded = true
        state = LudusDebug.env("LUDUS_SEED")?.trim()?.toULongOrNull()
    }

    private fun next(): ULong {
        state = state!! + 0x9E3779B97F4A7C15uL
        var z = state!!
        z = (z xor (z shr 30)) * 0xBF58476D1CE4E5B9uL
        z = (z xor (z shr 27)) * 0x94D049BB133111EBuL
        return z xor (z shr 31)
    }

    /** An index in 0 until n. */
    fun below(n: Int): Int {
        if (!seeded) return Random.nextInt(maxOf(1, n))
        val v = (next() % maxOf(1, n).toULong()).toInt()
        if (logging) { count++; LudusDebug.log("[Dice] #$count below($n)=$v") }
        return v
    }
    /** DEBUG `LUDUS_DICE_LOG=1` (with LUDUS_SEED): every draw in logcat, numbered (as on iOS). */
    private val logging: Boolean by lazy { LudusDebug.has("LUDUS_DICE_LOG") }
    private var count = 0
    fun int(r: IntRange): Int = r.first + below(r.last - r.first + 1)
    fun coin(): Boolean = below(2) == 1
    fun unit(): Double {
        if (!seeded) return Random.nextDouble()
        val v = (next() shr 11).toDouble() / 9007199254740992.0
        if (logging) { count++; LudusDebug.log("[Dice] #$count unit=${"%.4f".format(java.util.Locale.US, v)}") }
        return v
    }
    fun double(lo: Double, hi: Double): Double = lo + unit() * (hi - lo)

    // The bots' choices (LUDUS_BOT: where it slips, which wrong answer, its aim) come from a second
    // sequence of the same seed, as on iOS, so a seeded miss shows the same wrong answer on both
    // while the content sequence never depends on how many moves a bot made.
    private var botState: ULong? = null
    private var botLoaded = false
    private fun botNext(): ULong {
        botState = botState!! + 0x9E3779B97F4A7C15uL
        var z = botState!!
        z = (z xor (z shr 30)) * 0xBF58476D1CE4E5B9uL
        z = (z xor (z shr 27)) * 0x94D049BB133111EBuL
        return z xor (z shr 31)
    }
    private fun botSeeded(): Boolean {
        if (!botLoaded) { botLoaded = true; load(); botState = state?.let { it xor 0xB075EEDuL } }
        return botState != null
    }
    fun botBelow(n: Int): Int = if (!botSeeded()) Random.nextInt(maxOf(1, n)) else (botNext() % maxOf(1, n).toULong()).toInt()
    fun botInt(r: IntRange): Int = r.first + botBelow(r.last - r.first + 1)
    fun botCoin(): Boolean = botBelow(2) == 1
    fun botUnit(): Double = if (!botSeeded()) Random.nextDouble() else (botNext() shr 11).toDouble() / 9007199254740992.0
    fun botDouble(lo: Double, hi: Double): Double = lo + botUnit() * (hi - lo)

    // Times Table Ninja's launches (value, skin, arc of each fruit) come from a third sequence of
    // the same seed, so a seeded run throws the same fruit in the same order on both platforms
    // (when each is thrown still follows the frame clock). Unseeded: plain system randomness.
    private var spawnState: ULong? = null
    private var spawnLoaded = false
    private fun spawnNext(): ULong {
        spawnState = spawnState!! + 0x9E3779B97F4A7C15uL
        var z = spawnState!!
        z = (z xor (z shr 30)) * 0xBF58476D1CE4E5B9uL
        z = (z xor (z shr 27)) * 0x94D049BB133111EBuL
        return z xor (z shr 31)
    }
    private fun spawnSeeded(): Boolean {
        if (!spawnLoaded) { spawnLoaded = true; spawnState = LudusDebug.env("LUDUS_SEED")?.trim()?.toULongOrNull()?.let { it xor 0x5BA3F00DuL } }
        return spawnState != null
    }
    fun spawnUnit(): Double = if (!spawnSeeded()) Random.nextDouble() else (spawnNext() shr 11).toDouble() / 9007199254740992.0
    fun spawnBelow(n: Int): Int = if (!spawnSeeded()) Random.nextInt(maxOf(1, n)) else (spawnNext() % maxOf(1, n).toULong()).toInt()
}

/** `random()` for a bot's move (the bot sequence). */
fun <T> List<T>.botPick(): T? = if (isEmpty()) null else this[LudusDice.botBelow(size)]
fun <T> Collection<T>.botPick(): T? = if (isEmpty()) null else elementAt(LudusDice.botBelow(size))
fun CharSequence.botPick(): Char? = if (isEmpty()) null else this[LudusDice.botBelow(length)]
/** `shuffled()` for a bot's move (the bot sequence). */
fun <T> Iterable<T>.botShuffled(): List<T> {
    val a = toMutableList()
    for (i in a.size - 1 downTo 1) { val j = LudusDice.botBelow(i + 1); val t = a[i]; a[i] = a[j]; a[j] = t }
    return a
}

/** `random()` / `randomOrNull()`, through LudusDice. */
fun <T> List<T>.dicePick(): T? = if (isEmpty()) null else this[LudusDice.below(size)]
fun <T> Collection<T>.dicePick(): T? = if (isEmpty()) null else elementAt(LudusDice.below(size))
fun <T> Array<T>.dicePick(): T? = if (isEmpty()) null else this[LudusDice.below(size)]
fun IntRange.dicePick(): Int? = if (isEmpty()) null else LudusDice.int(this)

/** `shuffled()`, through LudusDice (Fisher–Yates from the end, as on iOS). */
fun <T> Iterable<T>.diceShuffled(): List<T> {
    val a = toMutableList()
    for (i in a.size - 1 downTo 1) { val j = LudusDice.below(i + 1); val t = a[i]; a[i] = a[j]; a[j] = t }
    return a
}
