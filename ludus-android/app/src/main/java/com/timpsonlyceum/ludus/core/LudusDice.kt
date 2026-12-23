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
    val seeded: Boolean get() { load(); return state != null }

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
    fun below(n: Int): Int = if (seeded) (next() % maxOf(1, n).toULong()).toInt() else Random.nextInt(maxOf(1, n))
    fun int(r: IntRange): Int = r.first + below(r.last - r.first + 1)
    fun coin(): Boolean = below(2) == 1
    fun unit(): Double = if (seeded) (next() shr 11).toDouble() / 9007199254740992.0 else Random.nextDouble()
    fun double(lo: Double, hi: Double): Double = lo + unit() * (hi - lo)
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
