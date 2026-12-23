package com.timpsonlyceum.lyceum.drills

import kotlin.random.Random

/**
 * Every random choice the drills make (numbers, options, shuffle bags, Learn's schedule)
 * goes through here. Normally that is just the platform generator.
 *
 * Debug builds can fix a seed (`adb shell am start … --es seed <n>`, the iOS debug build's
 * LYCEUM_SEED launch environment): each drill session then restarts the same SplitMix64
 * stream, with the same integer, shuffle and pick algorithms as iOS's DrillRandom.swift,
 * so a given drill shows the same problems on both platforms — what side-by-side
 * comparison needs. Release builds never set it (see net/DebugOverrides).
 */
object DrillRandom {
    @Volatile var seed: Long? = null
    private var state = 0L

    /**
     * Call when a drill session starts. With a fixed seed, restarts the stream and empties
     * every shuffle bag, so the session plays the same on every device; otherwise a no-op.
     */
    fun beginSession() {
        if (seed == null) return
        restartStream()
        DrillEngine.resetAllBags()
    }

    /** Restart the seeded stream (no bag reset) — beginSession's first half, and the unit tests'. */
    fun restartStream() {
        val s = seed ?: return
        synchronized(this) { state = s }
    }

    // SplitMix64 — the same bits as the Swift port (Long arithmetic wraps like &+ / &*).
    @Synchronized
    private fun next(): Long {
        state += -0x61c8864680b583ebL            // 0x9E3779B97F4A7C15
        var z = state
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L   // 0xBF58476D1CE4E5B9
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L   // 0x94D049BB133111EB
        return z xor (z ushr 31)
    }

    /** A uniform integer in [lo, hi], both inclusive. */
    fun int(lo: Int, hi: Int): Int {
        if (seed == null) return Random.nextInt(lo, hi + 1)
        val span = (hi.toLong() - lo + 1)
        return lo + java.lang.Long.remainderUnsigned(next(), span).toInt()
    }

    fun int(range: IntRange): Int = int(range.first, range.last)

    fun bool(): Boolean = if (seed == null) Random.nextBoolean() else int(0, 1) == 1

    /** Fisher–Yates from the end, one draw per position (same order as Swift). */
    fun <T> shuffled(items: Iterable<T>): List<T> {
        if (seed == null) return items.shuffled()
        val out = items.toMutableList()
        for (i in out.lastIndex downTo 1) {
            val j = int(0, i)
            val t = out[i]; out[i] = out[j]; out[j] = t
        }
        return out
    }
}

/** `shuffled()` through [DrillRandom] (seedable in debug builds). */
fun <T> Iterable<T>.drillShuffled(): List<T> = DrillRandom.shuffled(this)

/** `random()` through [DrillRandom] (seedable in debug builds). */
fun <T> List<T>.drillRandom(): T = this[DrillRandom.int(0, lastIndex)]

fun <T> List<T>.drillRandomOrNull(): T? = if (isEmpty()) null else drillRandom()

fun IntRange.drillRandom(): Int = DrillRandom.int(this)
