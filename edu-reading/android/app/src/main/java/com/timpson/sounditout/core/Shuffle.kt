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
fun <T> shuffledWithin(items: List<T>, group: (T) -> Int): List<T> =
    items.groupBy(group).toSortedMap().values.flatMap { it.shuffled() }
