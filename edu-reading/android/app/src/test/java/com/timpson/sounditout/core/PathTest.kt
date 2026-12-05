package com.timpson.sounditout.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PathTest {
    private lateinit var p: Progress

    @Before fun setUp() {
        TestContent.install()
        Voice.clips = TestContent.allClips
        LearningPath.rebuild()
        p = Progress(MemoryStore()).apply { debugUnlocksAllWorlds = false; load(null) }
    }

    @Test fun stepsRunInTeachingOrder() {
        val ids = LearningPath.steps.map { it.id }
        assertEquals("words", ids[0])
        assertEquals("ear", ids[1])
        assertEquals("letters-1", ids[2])
        assertEquals("letters-2", ids[3])
        assertEquals("first-words", ids[4])      // blending starts after the second set
        assertEquals("level-Endings", ids.last())
        assertEquals("Letters: s a t p i n", LearningPath.steps[2].title)
    }

    @Test fun freshChildStartsAtNamingThings() {
        assertEquals(0, LearningPath.currentIndex(p))
        val s = LearningPath.session(p)
        // LookMix, Find (the step's Draw is removed) + the closing picture.
        assertEquals(listOf(Activity.LookMix(8), Activity.Find(5), Activity.Draw(1)), s)
    }

    @Test fun floorMovesThePathForwardButNeverBack() {
        p.setPathFloor(2)
        assertEquals(2, LearningPath.currentIndex(p))
        p.setPathFloor(-5)
        assertEquals(0, p.pathFloor)
    }

    @Test fun lettersSessionHasReviewAndSoundsAndEndsDrawing() {
        p.setPathFloor(2)
        val s = LearningPath.session(p)
        // Current step's activities, the previous step's first not-already-present
        // activity inserted at 1, trimmed to 4, then the closing draw.
        assertEquals(5, s.size)
        assertEquals(Activity.Letters(listOf("s", "a", "t", "p", "i", "n")), s[0])
        assertEquals(Activity.Rhyme(4), s[1])                      // review from "ear"
        assertTrue(s[2] is Activity.LetterSound)
        assertTrue(s[3] is Activity.Trace)
        assertEquals(Activity.Draw(1), s.last())
    }

    @Test fun withoutClipsSoundActivitiesAreDropped() {
        Voice.clips = emptySet()
        LearningPath.rebuild()
        p.setPathFloor(2)
        val s = LearningPath.session(p)
        assertFalse(s.any { it.needsSounds })
    }

    @Test fun levelStepKeepsItsBookAndDrawsOneOfItsWords() {
        val i = LearningPath.steps.indexOfFirst { it.id == "level-CVC" }
        p.setPathFloor(i)
        val s = LearningPath.session(p)
        val book = s.filterIsInstance<Activity.Book>()
        assertEquals(1, book.size)
        assertTrue(s[s.size - 2] is Activity.Book)                 // the book closes the level
        val last = s.last()
        assertTrue(last is Activity.DrawWord || last == Activity.Draw(1))
        if (last is Activity.DrawWord) assertTrue(last.names.all { it in LearningPath.steps[i].words })
    }

    @Test fun traceRoundsCountTheLetters() {
        assertEquals(3, Activity.Trace(listOf("s", "a", "t")).rounds)
        assertEquals(5, Activity.Find(5).rounds)
        assertEquals(1, Activity.Words("CVC", null).rounds)
    }

    @Test fun namingThingsDoneAtFifteenWords() {
        val words = ReadingContent.shared.pictureWords.map { it.word }.distinct()
        words.take(14).forEach { p.knewWord(it) }
        assertEquals(0, LearningPath.currentIndex(p))
        p.readWord(words[14])                                      // read counts too
        assertEquals(1, LearningPath.currentIndex(p))
    }
}
