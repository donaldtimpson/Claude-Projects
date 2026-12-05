package com.timpson.sounditout.core

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// Port of Content.swift.
// Mirrors content/reading/reading.json. That file is the source of truth for all
// the decks; this app only ever reads it. Gradle copies it from
// ios/Resources/Content at build time (see app/build.gradle.kts).

/** One grapheme of a word and the phoneme clip id it makes ("_" = silent). */
data class Sound(val grapheme: String, val phoneme: String)

@Serializable
data class ReadingContent(
    val pictureWords: List<PictureWord>,
    val letters: List<Letter>,
    val rimes: List<Rime>,
    val words: List<Word>,
    val sentences: List<Sentence>,
    /** The consonants the Blending deck pairs with each vowel (b→ba be bi bo bu …).
     *  "qu" is one unit and gets a single sound-dot. Optional so older content
     *  without the field still decodes, falling back to the default set. */
    val blendConsonants: List<String>? = null,
    val heartWords: List<HeartWord>,
    val world: WorldSpells,
    val sightWords: List<String>,
    val deckOrder: List<String>,
    val colors: List<Swatch>,
    val shapes: List<Shape2>,
    val numbers: Numbers,
    /** Each grapheme's usual phoneme (the audio clip id), exported by phonics.py. */
    val phonemeDefaults: Map<String, String>? = null,
    val rhymeSets: List<RhymeSet>? = null,
    val books: List<Book>? = null,
) {
    @Serializable data class PictureWord(val word: String, val category: String, val images: List<String>)
    @Serializable data class Letter(
        val upper: String, val lower: String,
        val sound: String, val asIn: String, val avoid: String, val set: Int,
    )
    @Serializable data class Rime(val rime: String, val words: List<String>)
    /** `parts` are the word's graphemes in order, each optionally "grapheme:phoneme"
     *  when it isn't that grapheme's usual sound ("c", "a:ay", "k", "e:_" — "_" is
     *  silent). Written and checked by tools/phonics.py. */
    @Serializable data class Word(
        val word: String, val level: String, val image: String? = null, val parts: List<String>? = null,
    )
    /** `level` ramps the deck the way word levels ramp Words: a CVC reader meets
     *  CVC sentences first. Optional so a sentence saved before levels existed still
     *  decodes (it sorts to the end). */
    @Serializable data class Sentence(val text: String, val level: Int? = null)
    @Serializable data class HeartPart(val grapheme: String, val regular: Boolean)
    /** `level` is the sentence level a heart word is first needed at — the deck
     *  teaches them in that order, just in time. */
    @Serializable data class HeartWord(
        val word: String, val parts: List<HeartPart>, val sentence: String, val level: Int? = null,
    )
    /** Picturable rhyme families for Rhyme Time — every word has a drawing, so the
     *  game needs no reading at all. */
    @Serializable data class RhymeSet(val words: List<Pic>)
    @Serializable data class Pic(val word: String, val image: String)
    /** A little decodable book: a few pages at one level, then one picture question. */
    @Serializable data class Book(
        val title: String, val level: Int, val cover: String,
        val pages: List<Page>, val question: Question,
    ) {
        @Serializable data class Page(val text: String, val picture: String)
        @Serializable data class Question(val prompt: String, val answer: String, val choices: List<String>)
    }
    @Serializable data class Spell(val text: String, val target: String, val effect: String)
    @Serializable data class Biome(val id: String, val icon: String, val unlockAt: Int)
    /** `world` in the JSON (Swift: ReadingContent.World). */
    @Serializable data class WorldSpells(val spells: List<Spell>, val biomes: List<Biome>)
    @Serializable data class Swatch(val word: String, val hex: String)
    @Serializable data class Shape2(val word: String)
    @Serializable data class Numbers(val levels: List<Int>, val words: List<String>)

    /** A letter's phoneme clip id: its usual sound ("c" -> "k", "x" -> "ks"), and
     *  "kw" for q, which is only ever taught as qu. */
    fun phoneme(of: Letter): String {
        val g = of.lower.lowercase()
        return if (g == "q") "kw" else (phonemeDefaults?.get(g) ?: g)
    }

    val sightSet: Set<String> get() = sightWords.map { it.lowercase() }.toSet()

    /** A word's sounds in order: (the letters as written, the phoneme clip id).
     *  Silent letters come back with phoneme "_". */
    fun sounds(of: Word): List<Sound> =
        (of.parts ?: of.word.map { it.toString() }).map { part ->
            val bits = part.split(":", limit = 2)
            val g = bits[0]
            Sound(g, if (bits.size > 1) bits[1] else (phonemeDefaults?.get(g.lowercase()) ?: g.lowercase()))
        }

    /** The five short vowels, in teaching order, painted red everywhere in the app. */
    val blendVowels: List<String> get() = listOf("a", "e", "i", "o", "u")
    val syllableConsonants: List<String>
        get() = blendConsonants ?: listOf(
            "b", "d", "f", "g", "h", "j", "k", "l", "m", "n",
            "p", "qu", "r", "s", "t", "v", "w", "y", "z",
        )

    /** The phonics ladder, in teaching order. Words and Sentences both order by a
     *  word's position here, so a beginner never meets "strength" on card three.
     *  Adding a stage is an edit to this list plus content tagged with its name. */
    val wordLevels: List<String>
        get() = listOf("CVC", "Digraphs", "Blends", "SilentE", "VowelTeams", "RControlled", "Diphthongs", "Endings")

    /** Deck order comes from the content file, so re-ordering the decks is an edit
     *  to content rather than to code. */
    val pictureCategories: List<String>
        get() = deckOrder.filter { d -> pictureWords.any { it.category == d } }

    fun words(inDeck: String): List<PictureWord> = pictureWords.filter { it.category == inDeck }

    /** The collectible objects in the world are exactly the words that have art.
     *  One asset set, two jobs — the flip-card reveal and the reward. */
    val collectibles: List<Word> get() = words.filter { it.image != null }

    companion object {
        val json = Json { ignoreUnknownKeys = true }

        @Volatile private var installed: ReadingContent? = null

        /** The app's content. Loaded once from assets in SoundItOutApp.onCreate. */
        val shared: ReadingContent
            get() = installed
                ?: error("reading.json missing or malformed — run edu-reading/tools/sync-content.sh")

        fun parse(text: String): ReadingContent = json.decodeFromString(serializer(), text)

        /** Install explicitly (JVM tests) or from assets (the app). */
        fun install(c: ReadingContent) { installed = c }

        fun load(context: Context) {
            if (installed != null) return
            val text = context.assets.open("reading.json").bufferedReader().use { it.readText() }
            installed = parse(text)
        }
    }
}
