package com.timpson.sounditout.core

// Port of the data half of Achievements.swift (the toast is ui/AwardToast.kt).
//
// What counts as EARNING something is the whole question, and the old answer was
// wrong: a word was collected by swiping past its card, which is attendance
// rather than achievement. That is why the reward layer felt hollow.
//
// A word is now read when the child SAYS IT — the on-device listener already
// existed for this — or, with the microphone off, when the grown-up marks it.
// Both are real moments, which is what a badge and a toast need to hang on.

data class Award(
    val id: String,
    val name: String,
    val blurb: String,
    val face: String,
    val tint: Long,
    /** Null unless earning this opens a world. */
    val unlocksWorld: String? = null,
)

object Awards {
    val all: List<Award> = listOf(
        // Early and easy: the first one should land in the first minute.
        Award("first-word", "First Word", "You read a word out loud", "🌱", 0x6FA368),
        // Places must be reachable by a child who only ever presses Play — reading
        // badges need the microphone or a grown-up, so these open the first places.
        Award("three-plays", "Sticker Collector", "Three Plays finished", "🌟", 0xE0A038, unlocksWorld = "meadow"),
        Award("ten-words", "Ten Words", "Ten words read", "🔟", 0x4E8FBF, unlocksWorld = "meadow"),
        Award("letters-half", "Halfway Through", "Thirteen letters met", "🔤", 0xE0A038),
        Award("all-letters", "Every Letter", "All twenty-six letters met", "🅰️", 0xC8433A, unlocksWorld = "beach"),
        Award("twenty-five", "Twenty-Five", "Twenty-five words read", "🎯", 0xC98A3E),
        Award("a-sentence", "A Whole Sentence", "You read a sentence", "📖", 0x7A5EA8),
        Award("all-colours", "Every Color", "All eleven colors", "🌈", 0xD9646E),
        Award("all-shapes", "Every Shape", "All fifteen shapes", "🔷", 0x3E8FA8),
        Award("count-ten", "Count to Ten", "One to ten", "🔢", 0x2E7D6E),
        Award("fifty", "Fifty Words", "Fifty words read", "⭐️", 0xF0A93B, unlocksWorld = "snow"),
        Award("a-deck", "A Whole Deck", "You finished a set of cards", "🏅", 0xC77CB0),
        Award("hundred", "One Hundred", "A hundred words read", "🏆", 0xD62828, unlocksWorld = "space"),
        // Rewards coming BACK rather than never leaving. A streak punishes a family
        // holiday; this cannot be lost, only gained.
        Award("came-back", "Welcome Back", "You came back another day", "👋", 0x8A7BB5),
        Award("first-quiz", "Good Guess", "You found the right picture", "🎈", 0x3E8FA8),
        Award("quiz-twenty", "Sharp Eyes", "Twenty right in Find It", "👀", 0x2E7D6E),
        // Writing and spelling — doings, not sayings.
        Award("first-write", "First Letter Written", "You traced a letter", "✏️", 0x7A5EA8),
        Award("all-written", "Every Letter Written", "You traced all twenty-six", "✍️", 0x3E8FA8, unlocksWorld = "reef"),
        Award("first-book", "My First Book", "You read a whole book", "📗", 0x2E9E4F),
        Award("all-books", "Bookworm", "Every little book read", "📚", 0x7A5EA8),
        Award("first-drawing", "First Drawing", "You drew a picture", "🖍️", 0xE0724E),
        Award("ten-drawings", "Little Artist", "Ten pictures drawn", "🎨", 0xC77CB0, unlocksWorld = "beach"),
        Award("first-spell", "First Word Built", "You spelled a word", "🧩", 0xC98A3E),
        Award("spell-ten", "Ten Words Built", "Ten words spelled", "🔠", 0x4E8FBF),
        Award("first-rhyme", "First Rhyme", "You found a rhyme", "🎵", 0x7A5EA8),
        Award("rhyme-ten", "Rhyme Time", "Ten rhymes found", "🎶", 0xD9646E),
        Award("first-match", "First Match", "You found every pair", "🃏", 0x3E8FA8),
        Award("match-five", "Memory Master", "Five boards cleared", "🧠", 0x6FA368),
    )

    fun find(id: String): Award? = all.firstOrNull { it.id == id }
}
