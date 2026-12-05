package com.timpson.sounditout.core

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.timpson.sounditout.BuildConfig
import kotlinx.serialization.Serializable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Port of Progress.swift.
//
// Everything the app remembers, per child, on the device. No account, no server,
// no identifier — so there is nothing to leak and nothing to ask permission for.
//
// The important change is WHAT counts. Words used to be collected by swiping past
// their card, which is attendance. A word is read when the child says it aloud
// (the on-device listener) or, with the microphone off, when the grown-up marks
// it. Both are moments, and a moment is what a badge can hang on.
//
// Every field is Compose state (the @Observable equivalent), read through
// LocalProgress. Sets are immutable values replaced on change, so a read in
// composition is observed.
class Progress(private val store: KeyValueStore) {
    var profileID: String? by mutableStateOf(null); private set

    var readWords: Set<String> by mutableStateOf(emptySet()); private set
    /** Vocabulary, kept apart from reading: a word found by ear in Find It, or said
     *  to a picture. Real progress for a two-year-old, but not decoding — so it no
     *  longer inflates "words read". */
    var knownWords: Set<String> by mutableStateOf(emptySet()); private set
    var seenLetters: Set<String> by mutableStateOf(emptySet()); private set
    var readSentences: Set<String> by mutableStateOf(emptySet()); private set
    var colours: Set<String> by mutableStateOf(emptySet()); private set
    var shapes: Set<String> by mutableStateOf(emptySet()); private set
    var counted: Set<Int> by mutableStateOf(emptySet()); private set
    var awards: Set<String> by mutableStateOf(emptySet()); private set
    var worlds: Set<String> by mutableStateOf(setOf(World.FREE)); private set
    var finishedDecks: Set<String> by mutableStateOf(emptySet()); private set
    var quizRight: Int by mutableStateOf(0); private set
    var wroteLetters: Set<String> by mutableStateOf(emptySet()); private set
    var spelledWords: Set<String> by mutableStateOf(emptySet()); private set
    var drawings: Set<String> by mutableStateOf(emptySet()); private set
    var books: Set<String> by mutableStateOf(emptySet()); private set
    /** First Sound: right answers per phoneme — how the path knows a letter's
     *  sound is secure, not just met. */
    var soundHits: Map<String, Int> by mutableStateOf(emptyMap()); private set
    /** Sound Hunt right answers (oral blending). */
    var blendRight: Int by mutableStateOf(0); private set
    /** Stickers chosen at the end of each Play session, in order — the board fills. */
    var stickers: List<String> by mutableStateOf(emptyList()); private set
    /** The grown-up's "start here": the path never places the child below it. */
    private var floor by mutableStateOf(0)
    val pathFloor: Int get() = floor
    var rhymeRight: Int by mutableStateOf(0); private set
    var matchWins: Int by mutableStateOf(0); private set
    var lastDay: String by mutableStateOf(""); private set

    /** Set by the engine when something is earned; the app shows it and clears it
     *  (the AwardToastHost removes from the front). */
    val pending = mutableStateListOf<Award>()

    /** Dev builds let every theme be browsed (see [opened]). Tests can turn it off. */
    var debugUnlocksAllWorlds: Boolean = BuildConfig.DEBUG

    @Serializable
    data class Snapshot(
        var words: List<String> = emptyList(), var letters: List<String> = emptyList(),
        var sentences: List<String> = emptyList(),
        var colours: List<String> = emptyList(), var shapes: List<String> = emptyList(),
        var counted: List<Int> = emptyList(),
        var awards: List<String> = emptyList(), var worlds: List<String> = emptyList(),
        var decks: List<String> = emptyList(),
        var quizRight: Int = 0,
        // Optional so a save written before these decks existed still decodes.
        var wrote: List<String>? = null, var spelled: List<String>? = null,
        var rhyme: Int? = null, var match: Int? = null,
        var known: List<String>? = null, var drawn: List<String>? = null, var books: List<String>? = null,
        var hits: Map<String, Int>? = null, var blend: Int? = null, var stickers: List<String>? = null,
        var floor: Int? = null,
        var lastDay: String = "",
    )

    private fun key(id: String?) = "sound-it-out.progress.${id ?: "solo"}"

    private fun clear() {
        readWords = emptySet(); seenLetters = emptySet(); readSentences = emptySet()
        colours = emptySet(); shapes = emptySet()
        counted = emptySet(); awards = emptySet(); worlds = setOf(World.FREE); finishedDecks = emptySet(); lastDay = ""
        quizRight = 0; wroteLetters = emptySet(); spelledWords = emptySet(); rhymeRight = 0; matchWins = 0
        knownWords = emptySet(); drawings = emptySet(); books = emptySet()
        soundHits = emptyMap(); blendRight = 0; stickers = emptyList(); floor = 0
    }

    fun load(profile: String?) {
        profileID = profile
        clear()
        val text = store.getString(key(profile)) ?: return
        val s = runCatching { ReadingContent.json.decodeFromString(Snapshot.serializer(), text) }.getOrNull() ?: return
        readWords = s.words.toSet(); seenLetters = s.letters.toSet(); readSentences = s.sentences.toSet()
        colours = s.colours.toSet(); shapes = s.shapes.toSet(); counted = s.counted.toSet()
        awards = s.awards.toSet(); worlds = s.worlds.toSet() + World.FREE
        finishedDecks = s.decks.toSet(); lastDay = s.lastDay; quizRight = s.quizRight
        wroteLetters = (s.wrote ?: emptyList()).toSet(); spelledWords = (s.spelled ?: emptyList()).toSet()
        rhymeRight = s.rhyme ?: 0; matchWins = s.match ?: 0
        knownWords = (s.known ?: emptyList()).toSet(); drawings = (s.drawn ?: emptyList()).toSet()
        books = (s.books ?: emptyList()).toSet()
        soundHits = s.hits ?: emptyMap(); blendRight = s.blend ?: 0
        stickers = s.stickers ?: emptyList(); floor = s.floor ?: 0
    }

    private fun save() {
        val s = Snapshot(
            words = readWords.toList(), letters = seenLetters.toList(), sentences = readSentences.toList(),
            colours = colours.toList(), shapes = shapes.toList(), counted = counted.toList(),
            awards = awards.toList(), worlds = worlds.toList(), decks = finishedDecks.toList(),
            quizRight = quizRight,
            wrote = wroteLetters.toList(), spelled = spelledWords.toList(),
            rhyme = rhymeRight, match = matchWins,
            known = knownWords.toList(), drawn = drawings.toList(), books = books.toList(),
            hits = soundHits, blend = blendRight, stickers = stickers, floor = pathFloor,
            lastDay = lastDay,
        )
        store.putString(key(profileID), ReadingContent.json.encodeToString(Snapshot.serializer(), s))
    }

    // MARK: earning

    fun readWord(w: String) { val k = w.lowercase(); if (k !in readWords) { readWords = readWords + k; check() } }
    fun knewWord(w: String) { val k = w.lowercase(); if (k !in knownWords) { knownWords = knownWords + k; check() } }
    fun metLetter(l: String) { val k = l.lowercase(); if (k !in seenLetters) { seenLetters = seenLetters + k; check() } }
    fun readSentence(s: String) { if (s !in readSentences) { readSentences = readSentences + s; check() } }
    fun namedColour(c: String) { if (c !in colours) { colours = colours + c; check() } }
    fun namedShape(s: String) { if (s !in shapes) { shapes = shapes + s; check() } }
    fun counted(n: Int) { if (n !in counted) { counted = counted + n; check() } }
    fun finishedDeck(d: String) { if (d !in finishedDecks) { finishedDecks = finishedDecks + d; check() } }
    /** Traced a letter's shape with a finger; spelled a word from tiles. Both are
     *  doings rather than sayings — the two active-recall decks. */
    fun wroteLetter(l: String) { val k = l.lowercase(); if (k !in wroteLetters) { wroteLetters = wroteLetters + k; check() } }
    fun heardFirstSound(phoneme: String) { soundHits = soundHits + (phoneme to (soundHits[phoneme] ?: 0) + 1); check() }
    fun blended() { blendRight += 1; check() }
    fun keptSticker(s: String) { stickers = stickers + s; check() }
    fun setPathFloor(i: Int) { floor = maxOf(0, i); save() }

    /** Read a little book to the end AND answered its question about it. */
    fun finishedBook(t: String) { if (t !in books) { books = books + t; check() } }
    fun drewPicture(p: String) { if (p !in drawings) { drawings = drawings + p; check() } }
    fun spelledWord(w: String) { val k = w.lowercase(); if (k !in spelledWords) { spelledWords = spelledWords + k; check() } }
    fun rhymeGot() { rhymeRight += 1; check() }
    fun matchWon() { matchWins += 1; check() }
    /** A right answer out of several is the one unambiguous signal in the app. */
    fun answeredQuiz() { quizRight += 1; check() }

    /** Called once when the app opens. Rewards coming back rather than never
     *  having left — there is no streak to break, so a holiday costs nothing. */
    fun openedToday(now: Date = Date()) {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(now)
        if (today == lastDay) return
        val hadBefore = lastDay.isNotEmpty()
        lastDay = today
        if (hadBefore) grant("came-back")
        save()
    }

    fun has(id: String): Boolean = id in awards

    /** Dev builds let every theme be browsed without grinding out its award — but
     *  ephemerally: the unlocks are NOT written into `worlds`, so they never leak into
     *  the saved snapshot (a release build on the same device still earns them honestly). */
    fun opened(w: World): Boolean = debugUnlocksAllWorlds || w.id in worlds

    fun knows(word: String): Boolean = word.lowercase() in readWords

    // MARK: granting

    private fun grant(id: String) {
        if (id in awards) return
        val a = Awards.find(id) ?: return
        awards = awards + id
        a.unlocksWorld?.let { worlds = worlds + it }
        pending.add(a)
    }

    private fun check() {
        val c = ReadingContent.shared
        if (readWords.size >= 1) grant("first-word")
        if (readWords.size >= 10) grant("ten-words")
        if (readWords.size >= 25) grant("twenty-five")
        if (readWords.size >= 50) grant("fifty")
        if (readWords.size >= 100) grant("hundred")
        if (seenLetters.size >= 13) grant("letters-half")
        if (seenLetters.size >= c.letters.size) grant("all-letters")
        if (readSentences.isNotEmpty()) grant("a-sentence")
        if (colours.size >= c.colors.size) grant("all-colours")
        if (shapes.size >= c.shapes.size) grant("all-shapes")
        if (counted.containsAll((1..10).toSet())) grant("count-ten")
        if (finishedDecks.isNotEmpty()) grant("a-deck")
        if (quizRight >= 1) grant("first-quiz")
        if (quizRight >= 20) grant("quiz-twenty")
        if (wroteLetters.isNotEmpty()) grant("first-write")
        if (wroteLetters.size >= c.letters.size) grant("all-written")
        if (books.isNotEmpty()) grant("first-book")
        if (books.size >= (c.books?.size ?: 99)) grant("all-books")
        if (drawings.isNotEmpty()) grant("first-drawing")
        if (drawings.size >= 10) grant("ten-drawings")
        if (stickers.size >= 3) grant("three-plays")
        if (spelledWords.isNotEmpty()) grant("first-spell")
        if (spelledWords.size >= 10) grant("spell-ten")
        if (rhymeRight >= 1) grant("first-rhyme")
        if (rhymeRight >= 10) grant("rhyme-ten")
        if (matchWins >= 1) grant("first-match")
        if (matchWins >= 5) grant("match-five")
        save()
    }

    fun reset() {
        clear()
        DrawingStore.shared.removeAll(profileID)   // "start over" includes the fridge
        save()
    }
}
