package com.timpson.sounditout.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ContentTest {
    private lateinit var c: ReadingContent

    @Before fun setUp() { c = TestContent.install() }

    private fun letter(l: String) = c.letters.first { it.lower == l }

    @Test fun parsesEverySection() {
        assertEquals(26, c.letters.size)
        assertEquals(11, c.colors.size)
        assertEquals(15, c.shapes.size)
        assertTrue(c.words.isNotEmpty())
        assertTrue(c.books!!.isNotEmpty())
        assertTrue(c.pictureCategories.isNotEmpty())
    }

    @Test fun phonemeOfLetter() {
        assertEquals("s", c.phoneme(letter("s")))
        assertEquals("k", c.phoneme(letter("c")))        // its usual sound
        assertEquals("ks", c.phoneme(letter("x")))
        assertEquals("kw", c.phoneme(letter("q")))       // only ever taught as qu
    }

    @Test fun soundsFromPartsWithOverrides() {
        val w = ReadingContent.Word("cake", "SilentE", parts = listOf("c", "a:ay", "k", "e:_"))
        assertEquals(
            listOf(Sound("c", "k"), Sound("a", "ay"), Sound("k", "k"), Sound("e", "_")),
            c.sounds(w),
        )
    }

    @Test fun soundsWithoutPartsFallsBackToLetters() {
        val w = ReadingContent.Word("cat", "CVC")
        assertEquals(listOf(Sound("c", "k"), Sound("a", "a"), Sound("t", "t")), c.sounds(w))
    }

    @Test fun digraphUsesDefaults() {
        val w = ReadingContent.Word("ship", "Digraphs", parts = listOf("sh", "i", "p"))
        assertEquals("sh", c.sounds(w)[0].phoneme)
        val nk = ReadingContent.Word("pink", "Blends", parts = listOf("p", "i", "nk"))
        assertEquals("ng+k", c.sounds(nk)[2].phoneme)
    }

    @Test fun everyContentWordSplitsBackIntoItself() {
        for (w in c.words) assertEquals(w.word, c.sounds(w).joinToString("") { it.grapheme })
    }

    @Test fun shuffledWithinKeepsGroupsInOrder() {
        val items = (1..30).toList()
        val out = shuffledWithin(items) { it / 10 }
        assertEquals(items.toSet(), out.toSet())
        assertEquals(out.map { it / 10 }, out.map { it / 10 }.sorted())
    }
}
