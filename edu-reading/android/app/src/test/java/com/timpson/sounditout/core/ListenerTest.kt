package com.timpson.sounditout.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// Listener.swift's matching rules: generous on purpose, and it can only ever say yes.
class ListenerTest {
    @Test fun normalizeKeepsLettersAndSpaces() {
        assertEquals("the cat sat", Listener.normalize(" The cat, sat! "))
        assertEquals("its", Listener.normalize("it's"))
    }

    @Test fun editDistance() {
        assertEquals(0, Listener.editDistance("cat", "cat"))
        assertEquals(1, Listener.editDistance("sad", "sat"))
        assertEquals(3, Listener.editDistance("", "cat"))
        assertEquals(3, Listener.editDistance("kitten", "sitting"))
    }

    @Test fun matchesAnywhereAndToleratesASlip() {
        assertTrue(Listener.matches("i see a cat", "cat"))
        assertTrue(Listener.matches("sad", "sat"))            // one letter off, short word
        assertFalse(Listener.matches("dog", "sat"))
        assertTrue(Listener.matches("jumpin", "jumping"))     // two off allowed past three letters
        assertFalse(Listener.matches("sun", "jumping"))
        assertFalse(Listener.matches("sod", "sat"))           // two off on a short word is a no
    }

    @Test fun normalizeDropsDigitsAndPunctuationThenTrimsSpaces() {
        assertEquals("cats", Listener.normalize("3 cats"))
        assertEquals("sun", Listener.normalize("  Sun.  "))
        assertEquals("the  dog", Listener.normalize("The - dog"))  // inner spaces kept, as Swift
        assertEquals("", Listener.normalize("42!"))
        assertEquals("café", Listener.normalize("Café"))
    }

    @Test fun substringAnywhereCounts() {
        assertTrue(Listener.matches("cats", "cat"))            // contains, like String.contains
        assertTrue(Listener.matches("scatter", "cat"))
        assertTrue(Listener.matches("the  dog ran", "dog"))    // double space from normalize
    }

    @Test fun toleranceIsOneUpToThreeLettersAndTwoBeyond() {
        assertTrue(Listener.matches("run", "sun"))             // 1 off, 3 letters
        assertFalse(Listener.matches("fan", "sun"))            // 2 off, 3 letters
        assertTrue(Listener.matches("at", "a"))                // contains
        assertTrue(Listener.matches("flag", "frog"))           // 2 off, 4 letters
        assertFalse(Listener.matches("flat", "frog"))          // 3 off
        assertTrue(Listener.matches("su", "sun"))              // a dropped letter is one edit
        assertTrue(Listener.matches("me a fog", "frog"))       // any token may be the near miss
        assertFalse(Listener.matches("hot dog", "hotdog"))     // tokens are compared whole
        assertFalse(Listener.matches("", "cat"))
    }

    @Test fun editDistanceIsSymmetricAndCountsInsertsAndDeletes() {
        assertEquals(Listener.editDistance("frog", "flag"), Listener.editDistance("flag", "frog"))
        assertEquals(2, Listener.editDistance("frog", "flag"))
        assertEquals(1, Listener.editDistance("su", "sun"))
        assertEquals(1, Listener.editDistance("suun", "sun"))
        assertEquals(3, Listener.editDistance("cat", ""))
        assertEquals(0, Listener.editDistance("", ""))
    }
}
