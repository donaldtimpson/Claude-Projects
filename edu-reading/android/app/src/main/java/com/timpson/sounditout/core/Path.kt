package com.timpson.sounditout.core

import androidx.compose.runtime.staticCompositionLocalOf
import com.timpson.sounditout.draw.DrawLibrary

// Port of Path.swift.
//
// The guided path: what this child should do next, decided by the app rather than
// by a grown-up choosing from a list of fourteen decks.
//
// Steps run in the order reading actually develops — naming things, hearing the
// sounds inside words, letters in teaching sets with blending started early, then
// the reading levels. A step is DONE on evidence the app can trust: right answers
// it can check (Find It, Sound Hunt, First Sound), letters traced, words spelled
// or read, a book finished with its question answered. Never on time spent.
//
// The path only ever moves forward from where the evidence puts the child, and a
// grown-up can set a floor ("start at letters") for a child who is past the start.

/** One activity inside a Play session: which game, and what to feed it.
 *  Data classes, so equality is structural like Swift's Hashable enum. */
sealed class Activity {
    data class LookMix(val n: Int) : Activity()                       // Look and Say Mix, n cards
    data class Find(val n: Int) : Activity()                          // Find It (by ear), n right
    data class Draw(val n: Int) : Activity()                          // Draw, n pictures
    data class DrawWord(val names: List<String>) : Activity()         // Draw a picture of a word being read
    data class Rhyme(val n: Int) : Activity()
    data class SoundHunt(val n: Int) : Activity()
    data class FirstSound(val n: Int, val only: List<String>) : Activity()   // limited to these letters' sounds
    data class LetterSound(val n: Int, val learning: List<String>, val known: List<String>) : Activity() // hear a sound, tap its letter
    data class Letters(val only: List<String>) : Activity()           // these letters' cards
    data class Trace(val only: List<String>) : Activity()             // these letters
    data class Words(val level: String, val allowed: List<String>?) : Activity() // a level, optionally only these graphemes
    data class Spell(val n: Int, val level: String) : Activity()
    data class Sentences(val level: Int) : Activity()
    data class Book(val title: String) : Activity()                   // by title

    /** What the child sees between activities — one picture, no words needed. */
    val emoji: String
        get() = when (this) {
            is LookMix -> "🖼️"
            is Find -> "🔎"
            is Draw, is DrawWord -> "🖍️"
            is Rhyme -> "🎵"
            is SoundHunt -> "👂"
            is FirstSound -> "🔉"
            is LetterSound -> "🅰️"
            is Letters -> "🔤"
            is Trace -> "✏️"
            is Words -> "📝"
            is Spell -> "🧩"
            is Sentences -> "💬"
            is Book -> "📗"
        }

    /** Said aloud on the up-next screen, so a child who can't read knows what's coming. */
    val spoken: String
        get() = when (this) {
            is LookMix -> "Look and say!"
            is Find -> "Find it!"
            is Draw, is DrawWord -> "Drawing time!"
            is Rhyme -> "Rhyme time!"
            is SoundHunt -> "Sound hunt!"
            is FirstSound -> "First sounds!"
            is LetterSound -> "Letter sounds!"
            is Letters -> "New letters!"
            is Trace -> "Let's write!"
            is Words -> "Let's read!"
            is Spell -> "Build a word!"
            is Sentences -> "Read a sentence!"
            is Book -> "Story time!"
        }

    /** Card decks and books show their own position dots. */
    val hasOwnDots: Boolean
        get() = this is LookMix || this is Letters || this is Words || this is Sentences || this is Book

    /** Activities that need the phoneme clips are dropped when there are none. */
    val needsSounds: Boolean
        get() = this is SoundHunt || this is FirstSound || this is LetterSound

    /** The target a SessionStep counts to (SessionView.rounds on iOS). */
    val rounds: Int
        get() = when (this) {
            is DrawWord -> 1
            is Find -> n
            is Draw -> n
            is Rhyme -> n
            is SoundHunt -> n
            is FirstSound -> n
            is LetterSound -> n
            is Spell -> n
            is Trace -> only.size
            else -> 1        // decks finish at their last card; a book at its end
        }
}

class PathStep(
    val id: String,
    val emoji: String,
    val title: String,          // for the grown-up
    val detail: String,         // for the grown-up: what "done" means here
    val isDone: (Progress) -> Boolean,
    val activities: (Progress) -> List<Activity>,
    /** The words this step reads, if any — so its closing picture can be one of them. */
    val words: List<String> = emptyList(),
)

object LearningPath {
    private var built: List<PathStep>? = null

    /** Built once, on first use (it reads the content and which clips exist). */
    val steps: List<PathStep> get() = built ?: build().also { built = it }

    /** Tests: rebuild after changing the content or the available clips. */
    internal fun rebuild() { built = null }

    /** Where the child is: the first step not yet done, never below the floor. */
    fun currentIndex(p: Progress): Int {
        val first = steps.indexOfFirst { !it.isDone(p) }.let { if (it < 0) steps.size - 1 else it }
        return minOf(maxOf(first, p.pathFloor), steps.size - 1)
    }

    fun current(p: Progress): PathStep = steps[currentIndex(p)]

    /** Today's session: the current step's activities, plus one review from the
     *  step before, so earlier skills keep getting used. */
    fun session(p: Progress): List<Activity> {
        val i = currentIndex(p)
        val acts = steps[i].activities(p).toMutableList()
        if (i > 0) {
            steps[i - 1].activities(p).firstOrNull { it !in acts }?.let { review ->
                acts.add(minOf(1, acts.size), review)
            }
        }
        if (!Voice.hasAnyLetterAudio) acts.removeAll { it.needsSounds }
        // Every session closes with a picture to draw — the part children ask for,
        // and a calm way to end. (Steps that already draw keep theirs at the end.)
        acts.removeAll { it is Activity.Draw }
        // A reading step closes by drawing one of its own words (sun, fish, kite…):
        // read it, draw it, and the finished picture sounds it out.
        val drawable = DrawLibrary.all.map { it.name }.filter { it in steps[i].words }
        // A level's book is what closes the level — it must never be trimmed away.
        val book = acts.firstOrNull { it is Activity.Book }
        acts.removeAll { it is Activity.Book }
        return acts.take(if (book == null) 4 else 3) + listOfNotNull(book) +
            listOf(if (drawable.isEmpty()) Activity.Draw(1) else Activity.DrawWord(drawable))
    }

    // MARK: building

    private fun build(): List<PathStep> {
        val c = ReadingContent.shared
        val out = mutableListOf<PathStep>()

        out += PathStep(
            id = "words", emoji = "🐶", title = "Naming things",
            detail = "Finds 15 different pictures by ear in Find It.",
            // Read mode in Find It credits words READ rather than known; either counts.
            isDone = { (it.knownWords + it.readWords).size >= 15 },
            activities = { listOf(Activity.LookMix(8), Activity.Find(5), Activity.Draw(1)) },
        )

        out += PathStep(
            id = "ear", emoji = "👂", title = "Hearing sounds",
            detail = "8 rhymes found and 8 words heard sound by sound (Sound Hunt).",
            isDone = { it.rhymeRight >= 8 && (it.blendRight >= 8 || !Voice.hasAnyLetterAudio) },
            activities = { listOf(Activity.Rhyme(4), Activity.SoundHunt(4), Activity.Draw(1)) },
        )

        // Letters in their teaching sets (s a t p i n first). Blending starts after
        // the second set, with words made only of the letters met so far.
        val sets = c.letters.groupBy { it.set }.toSortedMap()
        val taught = mutableListOf<String>()
        for ((n, letters) in sets) {
            val lower = letters.map { it.lower }
            // Only sounds the app can actually play can be asked — a letter whose clip
            // is missing must not hold the path shut.
            val phon = letters.map { c.phoneme(it) }.filter { Voice.hasPhoneme(it) }
            val before = taught.toList()
            taught += lower
            out += PathStep(
                id = "letters-$n", emoji = "🔤",
                title = "Letters: " + lower.joinToString(" "),
                detail = "Each letter's sound matched to its letter twice (Letter Sounds), and each letter traced.",
                isDone = { p ->
                    lower.all { it in p.wroteLetters } &&
                        (phon.all { (p.soundHits[it] ?: 0) >= 2 } || !Voice.hasAnyLetterAudio)
                },
                // Trace the letters NOT yet written (three at a time), so every letter
                // in the set is reached from Play alone — the step needs them all.
                activities = { p ->
                    val toWrite = lower.filter { it !in p.wroteLetters }
                    listOf(
                        Activity.Letters(lower), Activity.LetterSound(6, lower, before),
                        Activity.Trace((if (toWrite.isEmpty()) lower else toWrite).take(3)),
                        Activity.FirstSound(4, lower),
                    )
                },
            )
            if (n == 2) {
                val allowed = taught.toList() + listOf("ss", "ll", "ff", "zz")
                val pool = c.words.filter { w ->
                    w.level == "CVC" && c.sounds(w).all { it.grapheme.lowercase() in allowed }
                }.map { it.word }
                out += PathStep(
                    id = "first-words", emoji = "📝", title = "First words: sat, pin, dog",
                    detail = "6 words read or built from the letters met so far.",
                    isDone = { p -> pool.count { p.knows(it) || it in p.spelledWords } >= minOf(6, pool.size) },
                    activities = { listOf(Activity.Words("CVC", allowed), Activity.Spell(3, "CVC"), Activity.SoundHunt(4)) },
                    words = pool,
                )
            }
        }

        // The reading levels, each closed by its book.
        for ((i, level) in c.wordLevels.withIndex()) {
            val pool = c.words.filter { it.level == level }.map { it.word }
            val book = c.books?.firstOrNull { it.level == i + 1 }
            val title = levelTitle[level] ?: level
            out += PathStep(
                id = "level-$level", emoji = "📗", title = title,
                detail = "6 words read or built at this level" +
                    (book?.let { ", and “${it.title}” finished" } ?: "") + ".",
                isDone = { p ->
                    pool.count { p.knows(it) || it in p.spelledWords } >= minOf(6, pool.size) &&
                        (book?.let { it.title in p.books } ?: true)
                },
                activities = { p ->
                    val a = mutableListOf<Activity>(Activity.Words(level, null))
                    if (level != "Endings") a += Activity.Spell(3, level)
                    a += Activity.Sentences(i + 1)
                    if (book != null && book.title !in p.books) a += Activity.Book(book.title)
                    a
                },
                words = pool,
            )
        }
        return out
    }

    val levelTitle: Map<String, String> = mapOf(
        "CVC" to "Three-sound words", "Digraphs" to "sh, ch, th, ck",
        "Blends" to "Blends: frog, jump", "SilentE" to "Magic e: cake, bike",
        "VowelTeams" to "Vowel teams: rain, tree", "RControlled" to "ar, or, er",
        "Diphthongs" to "ou, ow, oi, oy", "Endings" to "Endings: -s, -ing",
    )
}

// MARK: - session plumbing

/** Present while an activity is running inside a Play session. A game counts its
 *  right answers against `rounds` and calls `finish()` when it reaches them; a deck
 *  calls it on reaching its last card. Absent (null) everywhere else, so every game
 *  behaves exactly as before when opened from home. Read it with LocalSession.current. */
class SessionStep(val rounds: Int, private val onFinish: () -> Unit) {
    /** Set once the step has reached its target (its hand-over to the next is queued). */
    var finished = false
        private set
    private var count = 0

    fun finish() {
        if (finished) return
        finished = true
        // A beat to see the green, then wait for the game's last line ("cat, bat",
        // the word sounded out) to finish: "up next" speaking over it cut it off.
        // whenIdle can call back twice; the session's own guard (only the step on
        // screen may advance it) makes the second a no-op.
        Main.after(0.9) { Voice.whenIdle { onFinish() } }
    }

    /** Convenience for games: report one more success; finishes at `rounds`. */
    fun scored() { count += 1; if (count >= rounds) finish() }
}

/** The `@Environment(\.session)` value. Null outside a Play session. */
val LocalSession = staticCompositionLocalOf<SessionStep?> { null }
