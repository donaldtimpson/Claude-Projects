package com.timpson.sounditout.core

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Voice's sequencing rules, off-device. There is no engine and no player here (no
 * Context), so every utterance and clip "finishes" at once — which is exactly what
 * lets the ordering be checked: Main.immediate runs the delayed steps inline.
 */
class VoiceTest {
    @Before fun setUp() {
        TestContent.install()          // sets Main.immediate
        Voice.foreground()
        Voice.clips = setOf("ph_k", "ph_a", "ph_t", "ph_s", "ph_ng")
    }

    @After fun tearDown() {
        Voice.foreground()
        Voice.clips = emptySet()
    }

    @Test fun sayCompletesOnce() {
        var n = 0
        Voice.say("cat") { n++ }
        assertEquals(1, n)
    }

    @Test fun hasPhonemeNeedsEveryClipAndIgnoresEmptyPieces() {
        assertTrue(Voice.hasPhoneme("k"))
        assertTrue(Voice.hasPhoneme("ng+k"))
        assertFalse(Voice.hasPhoneme("sh"))
        assertFalse(Voice.hasPhoneme("ng+sh"))
        assertFalse(Voice.hasPhoneme("_"))
        // Swift's split drops empty pieces, so "" asks for no clips at all.
        assertTrue(Voice.hasPhoneme(""))
        assertTrue(Voice.hasAnyLetterAudio)
    }

    @Test fun silentPhonemeFinishesStraightAway() {
        var n = 0
        Voice.phoneme("_") { n++ }
        Voice.phoneme("") { n++ }
        assertEquals(2, n)
    }

    @Test fun soundOutLightsEachSoundThenTheWholeWord() {
        val steps = mutableListOf<Int?>()
        var done = 0
        val sounds = listOf(Sound("c", "k"), Sound("a", "a"), Sound("t", "t"))
        Voice.soundOut(sounds, "cat", onStep = { steps += it }) { done++ }
        assertEquals(listOf(0, 1, 2, null), steps)
        assertEquals(1, done)
    }

    @Test fun soundOutSkipsSilentLettersWithoutLightingThem() {
        val steps = mutableListOf<Int?>()
        var done = 0
        // "kate"-like: the silent e makes no sound and gets no step of its own.
        val sounds = listOf(Sound("k", "k"), Sound("a", "a"), Sound("t", "t"), Sound("e", "_"))
        Voice.soundOut(sounds, "kate", onStep = { steps += it }) { done++ }
        assertEquals(listOf(0, 1, 2, null), steps)
        assertEquals(1, done)
    }

    @Test fun soundOutSaysAWordWholeWhenAnySoundHasNoClip() {
        val steps = mutableListOf<Int?>()
        var done = 0
        val sounds = listOf(Sound("sh", "sh"), Sound("i", "i"), Sound("p", "p"))
        Voice.soundOut(sounds, "ship", onStep = { steps += it }) { done++ }
        assertEquals(listOf<Int?>(null), steps)
        assertEquals(1, done)
    }

    @Test fun cancelSoundOutStopsTheRunAndItsCompletion() {
        val steps = mutableListOf<Int?>()
        var done = 0
        val sounds = listOf(Sound("c", "k"), Sound("a", "a"), Sound("t", "t"))
        Voice.soundOut(sounds, "cat", onStep = { i -> steps += i; if (i == 1) Voice.cancelSoundOut() }) { done++ }
        // Step 1 still plays (it was already asked for); nothing after it does.
        assertEquals(listOf<Int?>(0, 1), steps)
        assertEquals(0, done)
    }

    @Test fun aNewSoundOutCancelsTheOneInProgress() {
        val first = mutableListOf<Int?>()
        var firstDone = 0
        var secondDone = 0
        val cat = listOf(Sound("c", "k"), Sound("a", "a"), Sound("t", "t"))
        val sat = listOf(Sound("s", "s"), Sound("a", "a"), Sound("t", "t"))
        Voice.soundOut(cat, "cat", onStep = { i ->
            first += i
            if (i == 0) Voice.soundOut(sat, "sat", onStep = {}) { secondDone++ }
        }) { firstDone++ }
        assertEquals(listOf<Int?>(0), first)
        assertEquals(0, firstDone)
        assertEquals(1, secondDone)
    }

    @Test fun backgroundHoldsAPromptUntilTheAppComesBack() {
        Voice.background()
        var n = 0
        Voice.say("cat") { n++ }
        assertEquals("held while in the background", 0, n)
        Voice.foreground()
        assertEquals(1, n)
        Voice.foreground()   // a second start changes nothing
        assertEquals(1, n)
    }

    @Test fun aNewPromptInTheBackgroundReplacesTheHeldOne() {
        Voice.background()
        var a = 0
        var b = 0
        Voice.say("one") { a++ }
        Voice.say("two") { b++ }
        Voice.foreground()
        // As on iOS: an interrupted prompt's completion never runs.
        assertEquals(0, a)
        assertEquals(1, b)
    }

    @Test fun aPhonemeChainHeldInTheBackgroundCarriesOnWhenTheAppComesBack() {
        Voice.background()
        var n = 0
        Voice.phoneme("ng+k") { n++ }
        assertEquals("held while in the background", 0, n)
        Voice.foreground()
        assertEquals("both clips, then the completion once", 1, n)
    }

    @Test fun aSequenceEndsWhenItsSoundOutIsCancelled() {
        // Ending a sequence twice, or one that has already been replaced, is harmless.
        val seq = Voice.beginSequence()
        Voice.cancelSoundOut()
        Voice.endSequence(seq)
        var n = 0
        Voice.whenIdle { n++ }
        assertEquals("nothing left to wait for", 1, n)
    }

    @Test fun whenIdleRunsWhenNothingIsPlaying() {
        var n = 0
        Voice.whenIdle { n++ }
        assertEquals(1, n)
    }
}
