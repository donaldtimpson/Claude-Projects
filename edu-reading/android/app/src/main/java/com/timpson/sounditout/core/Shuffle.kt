package com.timpson.sounditout.core

// Port of Shuffle.swift.

/**
 * Shuffles inside each group but never across them.
 *
 * A fixed order gets memorised: a child starts reciting from position rather than
 * reading the card, so decks reshuffle each time they are opened. But the phonics
 * levels — CVC before digraphs before blends before silent e — are the teaching,
 * and shuffling across them would hand a beginner "strength" on card three.
 * Grouping keeps the progression and randomises everything inside it.
 */
fun <T> shuffledWithin(items: List<T>, key: String, group: (T) -> Int): List<T> =
    items.groupBy(group).toSortedMap().entries.flatMap { (g, v) -> v.dealt("$key.$g") }

/**
 * Every deal in the app — a deck's order, a game's question and its decoys, the
 * stickers on offer — goes through [dealt] / [dealtElement] / [Dice.int]. Normally
 * that is just `shuffled()` / `randomOrNull()` / `random()`.
 *
 * DEBUG `fixeddeal` swaps in a seeded generator keyed by what is being dealt and how
 * many times it has been dealt before, written identically on iOS (Shuffle.swift).
 * Same key, same list → same order on both, whatever else the app did first, so
 * screenshots of the two platforms show the same cards.
 */
object Dice {
    /** Set from MainActivity's debug extras only. */
    @Volatile var fixed = false
    private val counts = HashMap<String, Int>()

    /** SplitMix64, seeded with FNV-1a of "key#n". */
    class Gen(private var state: ULong) {
        fun next(): ULong {
            state += 0x9E3779B97F4A7C15uL
            var z = state
            z = (z xor (z shr 30)) * 0xBF58476D1CE4E5B9uL
            z = (z xor (z shr 27)) * 0x94D049BB133111EBuL
            return z xor (z shr 31)
        }
        fun below(n: Int): Int = (next() % n.toULong()).toInt()
    }

    @Synchronized
    fun gen(key: String): Gen {
        val n = counts[key] ?: 0
        counts[key] = n + 1
        var h = 0xCBF29CE484222325uL
        for (b in "$key#$n".encodeToByteArray()) {
            h = h xor (b.toInt() and 0xFF).toULong()
            h *= 0x100000001B3uL
        }
        return Gen(h)
    }

    /** The same generator, but always the first draw for the key and never counted
     *  (as iOS needs for a pick made in a view's init, which SwiftUI runs often). */
    fun first(key: String): Gen {
        var h = 0xCBF29CE484222325uL
        for (b in "$key#0".encodeToByteArray()) {
            h = h xor (b.toInt() and 0xFF).toULong()
            h *= 0x100000001B3uL
        }
        return Gen(h)
    }

    /** [int] that does not count (see [first]). */
    fun pickInt(r: IntRange, key: String): Int {
        if (!fixed) return r.random()
        return r.first + first(key).below(r.last - r.first + 1)
    }

    fun int(r: IntRange, key: String): Int {
        if (!fixed) return r.random()
        return r.first + gen(key).below(r.last - r.first + 1)
    }
}

fun <T> List<T>.dealt(key: String): List<T> {
    if (!Dice.fixed) return shuffled()
    val g = Dice.gen(key)
    val a = toMutableList()
    var i = a.size - 1
    while (i > 0) {
        val j = g.below(i + 1)
        val t = a[i]; a[i] = a[j]; a[j] = t
        i--
    }
    return a
}

fun <T> List<T>.dealtElement(key: String): T? {
    if (!Dice.fixed) return randomOrNull()
    if (isEmpty()) return null
    return this[Dice.gen(key).below(size)]
}

/** [dealtElement] that does not count (see [Dice.first]). */
fun <T> List<T>.pickedElement(key: String): T? {
    if (!Dice.fixed) return randomOrNull()
    if (isEmpty()) return null
    return this[Dice.first(key).below(size)]
}
