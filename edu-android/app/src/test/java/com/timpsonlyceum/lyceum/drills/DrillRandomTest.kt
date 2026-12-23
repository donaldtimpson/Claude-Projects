package com.timpsonlyceum.lyceum.drills

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The seeded stream must be bit-for-bit the one iOS draws (edu-ios Tests/DrillRandomTests
 * pins the same vectors), or the debug seed can't make the two apps show the same problem.
 */
class DrillRandomTest {
    @After fun tearDown() { DrillRandom.seed = null }

    @Test fun seededIntsMatchTheSharedVector() {
        DrillRandom.seed = 7
        DrillRandom.restartStream()
        assertEquals(listOf(87, 4, 46, 3, 74, 5), List(6) { DrillRandom.int(0, 99) })
    }

    @Test fun seededShuffleMatchesTheSharedVector() {
        DrillRandom.seed = 7
        DrillRandom.restartStream()
        assertEquals(listOf(1, 4, 5, 2, 6, 0, 3, 7), (0..7).drillShuffled())
    }

    @Test fun restartingReplaysTheStream() {
        DrillRandom.seed = 42
        DrillRandom.restartStream()
        val a = List(5) { DrillRandom.int(-12, 12) }
        DrillRandom.restartStream()
        assertEquals(a, List(5) { DrillRandom.int(-12, 12) })
    }
}
