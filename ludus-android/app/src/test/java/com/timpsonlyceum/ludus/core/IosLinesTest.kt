package com.timpsonlyceum.ludus.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The iOS line model, with a monospaced stand-in width (1 pt a character). */
class IosLinesTest {
    private val mono: (String) -> Float? = { s -> s.count { it != '​' && it != '\n' }.toFloat() }

    @Test fun greedyFill() {
        assertEquals(listOf("Tap the drum on", "every beat"), IosLines.lines("Tap the drum on every beat", 16f, mono))
    }

    @Test fun aLineExactlyAsWideAsTheBoxFitsAndAHairOverWraps() {
        // Eureka's crown question: iOS's "tells it): is the king's crown" is 300.0009 pt in a 300-pt box, and wraps.
        val hair: (String) -> Float? = { s -> mono(s)?.let { if (s.endsWith("cc")) it + 0.001f else it } }
        assertEquals(listOf("aa bb"), IosLines.lines("aa bb", 5f, mono))
        assertEquals(listOf("aa", "cc"), IosLines.lines("aa cc", 5f, hair))
    }

    @Test fun fitsOnOneLine() {
        assertEquals(listOf("Watch who gets on and off"), IosLines.lines("Watch who gets on and off", 25f, mono))
    }

    @Test fun loneLastWordIsPushedOut() {
        // "aaaa bb" / "ccc" → the lone word takes "bb" with it (6 ≤ 1.755 × 4)
        assertEquals(listOf("aaaa", "bb ccc"), IosLines.lines("aaaa bb ccc", 8f, mono))
    }

    @Test fun pushOutStopsAtTheRatio() {
        // "Minerva's Owl!" (14) is 2 × "You won" (7): over 1.755, so iOS leaves "Owl!" alone
        assertEquals(listOf("You won Minerva's", "Owl!"), IosLines.lines("You won Minerva's Owl!", 18f, mono))
    }

    @Test fun numbersWithHyphensAreNotOneWord() {
        assertEquals(listOf("The captain counts", "1-2-3-4"), IosLines.lines("The captain counts 1-2-3-4", 19f, mono))
    }

    @Test fun breaksAfterAHyphenInAWord() {
        val t = iosBreaks("Follow the food-web arrows")
        assertEquals(listOf("Follow the food-", "web arrows"), IosLines.lines(t, 19f, mono)?.map { it.replace("​", "") })
    }

    @Test fun dashStaysWithTheWordBefore() {
        val t = iosBreaks("Drum his rhythms back — beat the rival to port!")
        assertEquals(listOf("Drum his rhythms back —", "beat the rival to port!"), IosLines.lines(t, 24f, mono))
    }

    @Test fun aDashStartsTheLineWhenTheWordBeforeFitsButTheDashDoesNot() {
        val t = iosBreaks("A mirror! Reflect it — which fits?")
        assertEquals(listOf("A mirror! Reflect it", "— which fits?"), IosLines.lines(t, 21f, mono))
    }

    @Test fun hardBreaksAreKept() {
        assertEquals(listOf("One", "two three"), IosLines.lines("One\ntwo three", 20f, mono))
    }

    @Test fun aWordWiderThanTheBoxGivesUp() {
        assertNull(IosLines.lines("Antidisestablishmentarianism", 10f, mono))
    }
}
