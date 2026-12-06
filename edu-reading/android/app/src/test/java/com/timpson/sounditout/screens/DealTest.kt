package com.timpson.sounditout.screens

import com.timpson.sounditout.core.ReadingContent
import com.timpson.sounditout.core.TestContent
import com.timpson.sounditout.core.Voice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The games' dealing rules (SoundGameView, LetterSoundView, RhymeView, SpellView). */
class DealTest {
    private lateinit var c: ReadingContent

    @Before fun setUp() {
        c = TestContent.install()
        Voice.clips = TestContent.allClips
    }

    @Test fun firstSoundHasExactlyOneChoiceStartingWithTheSound() {
        repeat(200) {
            val r = Deal.soundRound(SoundGameMode.FIRST, null, 3)!!
            val first = Deal.firstSound(r.answer)
            assertEquals(3, r.choices.size)
            assertEquals(1, r.choices.count { Deal.firstSound(it) == first })
            assertTrue(r.answer in r.choices)
            assertEquals(r.choices.size, r.choices.map { it.image }.toSet().size)
        }
    }

    @Test fun firstSoundInASessionOnlyAsksTheLettersBeingLearnt() {
        val wanted = listOf("s", "a", "t", "p", "i", "n").map { l -> c.phoneme(c.letters.first { it.lower == l }) }.toSet()
        repeat(100) {
            val r = Deal.soundRound(SoundGameMode.FIRST, listOf("s", "a", "t", "p", "i", "n"), 2)!!
            assertTrue(Deal.firstSound(r.answer) in wanted)
            assertEquals(2, r.choices.size)
        }
    }

    @Test fun soundHuntNeverOffersTheSameSoundsTwice() {
        repeat(200) {
            val r = Deal.soundRound(SoundGameMode.BLEND, null, 3)!!
            val a = c.sounds(r.answer).map { it.phoneme }
            assertEquals(1, r.choices.count { w -> c.sounds(w).map { it.phoneme } == a })
        }
    }

    @Test fun soundBankIsEmptyWithoutClips() {
        Voice.clips = emptySet()
        assertTrue(Deal.soundBank().isEmpty())
        assertEquals(null, Deal.soundRound(SoundGameMode.BLEND, null, 2))
    }

    @Test fun letterSoundNeverRepeatsAndDecoysSoundDifferent() {
        var last: String? = null
        repeat(200) {
            val r = Deal.letterRound(listOf("s", "a", "t"), emptyList(), last, emptyMap())!!
            assertFalse(r.answer.lower == last)
            assertTrue(r.answer.lower in listOf("s", "a", "t"))
            // 0 known + 3 learning < 8: two choices.
            assertEquals(2, r.choices.size)
            assertEquals(1, r.choices.count { c.phoneme(it) == c.phoneme(r.answer) })
            last = r.answer.lower
        }
        val r = Deal.letterRound(listOf("m", "d"), listOf("s", "a", "t", "p", "i", "n"), null, emptyMap())!!
        assertEquals(3, r.choices.size)
        assertTrue(r.choices.all { it.lower in listOf("m", "d", "s", "a", "t", "p", "i", "n") })
    }

    @Test fun letterSoundFavoursSoundsStillShortOfTwo() {
        val hits = listOf("s", "a").associate { l -> c.phoneme(c.letters.first { it.lower == l }) to 2 }
        repeat(50) {
            val r = Deal.letterRound(listOf("s", "a", "t"), emptyList(), null, hits, coin = { 1 })!!
            assertEquals("t", r.answer.lower)
        }
    }

    @Test fun rhymeDecoysComeFromOtherFamilies() {
        repeat(200) {
            val r = Deal.rhymeRound(3)!!
            val fam = c.rhymeSets!!.first { r.target in it.words }
            assertTrue(r.answer in fam.words)
            assertFalse(r.target == r.answer)
            assertEquals(3, r.choices.size)
            assertEquals(1, r.choices.count { it in fam.words })
        }
    }

    @Test fun spellPoolRunsInLevelOrderWithoutEndings() {
        val pool = Deal.spellPool(null)
        assertTrue(pool.none { it.level == "Endings" || it.parts == null })
        val idx = pool.map { c.wordLevels.indexOf(it.level) }
        assertEquals(idx.sorted(), idx)
        assertTrue(Deal.spellPool("Digraphs").all { it.level == "Digraphs" })
    }

    @Test fun spellTrayHoldsTheWordPlusDecoysWithAVowel() {
        for (w in Deal.spellPool(null).take(120)) {
            val mine = c.sounds(w)
            val tray = Deal.spellTray(w, 2)
            assertEquals(mine.size + 2, tray.size)
            val decoys = tray.toMutableList().apply { mine.forEach { remove(it) } }
            assertEquals(2, decoys.size)
            assertTrue(decoys.none { d -> mine.any { it.grapheme.lowercase() == d.grapheme } })
            assertTrue(decoys.any { d -> d.grapheme.all { it in "aeiou" } })
        }
        assertEquals(c.sounds(Deal.spellPool("CVC").first()).size, Deal.spellTray(Deal.spellPool("CVC").first(), 0).size)
    }
}
