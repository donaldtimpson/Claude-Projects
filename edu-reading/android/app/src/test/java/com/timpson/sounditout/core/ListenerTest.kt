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
}
