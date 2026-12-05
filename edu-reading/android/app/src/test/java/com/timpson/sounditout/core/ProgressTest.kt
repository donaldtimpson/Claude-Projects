package com.timpson.sounditout.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Locale

class ProgressTest {
    private lateinit var store: MemoryStore
    private lateinit var p: Progress

    @Before fun setUp() {
        TestContent.install()
        store = MemoryStore()
        p = Progress(store).apply { debugUnlocksAllWorlds = false; load("KID") }
    }

    @Test fun firstWordAndTenWordsUnlockMeadow() {
        p.readWord("Cat")
        assertTrue(p.has("first-word"))
        assertEquals(listOf("first-word"), p.pending.map { it.id })
        assertFalse(p.opened(World.find("meadow")))
        (1..9).forEach { p.readWord("w$it") }
        assertTrue(p.has("ten-words"))
        assertTrue(p.opened(World.find("meadow")))
        assertTrue(p.knows("CAT"))
    }

    @Test fun duplicateWordsDoNotCount() {
        repeat(20) { p.readWord("dog") }
        assertEquals(1, p.readWords.size)
        assertFalse(p.has("ten-words"))
    }

    @Test fun threePlaysIsReachableFromPlayAlone() {
        p.keptSticker("🦄"); p.keptSticker("🚀")
        assertFalse(p.has("three-plays"))
        p.keptSticker("🐬")
        assertTrue(p.has("three-plays"))
        assertTrue("meadow" in p.worlds)
    }

    @Test fun countToTenNeedsAllOfOneToTen() {
        (1..9).forEach { p.counted(it) }
        p.counted(11)
        assertFalse(p.has("count-ten"))
        p.counted(10)
        assertTrue(p.has("count-ten"))
    }

    @Test fun allLettersAndAllWritten() {
        ReadingContent.shared.letters.forEach { p.metLetter(it.upper) }
        assertTrue(p.has("letters-half"))
        assertTrue(p.has("all-letters"))
        ReadingContent.shared.letters.forEach { p.wroteLetter(it.lower) }
        assertTrue(p.has("all-written"))
        assertTrue("reef" in p.worlds)
    }

    @Test fun savesAndReloadsPerProfile() {
        p.readWord("sun"); p.heardFirstSound("s"); p.heardFirstSound("s"); p.setPathFloor(3)
        val again = Progress(store).apply { load("KID") }
        assertEquals(setOf("sun"), again.readWords)
        assertEquals(2, again.soundHits["s"])
        assertEquals(3, again.pathFloor)
        assertTrue(again.has("first-word"))
        assertTrue(again.pending.isEmpty())                  // pending is not persisted
        val other = Progress(store).apply { load("OTHER") }
        assertTrue(other.readWords.isEmpty())
        assertTrue(store.map.containsKey("sound-it-out.progress.KID"))
    }

    @Test fun oldSnapshotWithoutNewerFieldsStillLoads() {
        store.putString("sound-it-out.progress.solo",
            """{"words":["a"],"letters":[],"sentences":[],"colours":[],"shapes":[],"counted":[],"awards":[],"worlds":[],"decks":[],"quizRight":2,"lastDay":"2026-01-01"}""")
        val q = Progress(store).apply { load(null) }
        assertEquals(setOf("a"), q.readWords)
        assertEquals(2, q.quizRight)
        assertEquals(setOf(World.FREE), q.worlds)
        assertEquals(0, q.pathFloor)
    }

    @Test fun cameBackOnlyOnALaterDay() {
        val f = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        p.openedToday(f.parse("2026-12-01")!!)
        assertFalse(p.has("came-back"))                      // first open ever
        p.openedToday(f.parse("2026-12-01")!!)
        assertFalse(p.has("came-back"))
        p.openedToday(f.parse("2026-12-09")!!)               // a holiday costs nothing
        assertTrue(p.has("came-back"))
    }

    @Test fun resetClearsEverythingButTheFreeWorld() {
        p.readWord("cat"); p.keptSticker("🦄"); p.setPathFloor(4)
        p.reset()
        assertTrue(p.readWords.isEmpty())
        assertTrue(p.stickers.isEmpty())
        assertEquals(0, p.pathFloor)
        assertEquals(setOf(World.FREE), p.worlds)
        assertTrue(p.awards.isEmpty())
    }

    @Test fun settingsRoundTrip() {
        val s = Settings(store)
        s.quizChoices = 4; s.pictureStyle = Settings.PictureStyle.DRAWINGS; s.save()
        val t = Settings(store)
        assertEquals(4, t.quizChoices)
        assertEquals(Settings.PictureStyle.DRAWINGS, t.pictureStyle)
        assertEquals(3, t.rhymeChoices)
    }

    @Test fun profilesMakeADefaultChildAndRemember() {
        val a = Profiles(store)
        assertEquals(1, a.all.size)
        assertEquals("Me", a.current?.name)
        val b = a.add("Sam", "🦊", 0x4E8FBF)
        a.setWorld("beach")
        val again = Profiles(store)
        assertEquals(b.id, again.currentID)
        assertEquals("beach", again.current?.world)
        again.remove(again.current!!)
        assertEquals(1, again.all.size)
        assertEquals(again.all[0].id, again.currentID)
    }
}
