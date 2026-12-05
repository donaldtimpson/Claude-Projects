package com.timpson.sounditout.core

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.Serializable

// Port of Settings.swift.
// Everything a grown-up chooses. None of it appears on a child's screen, because
// a chip on the card is something to tap forever rather than a setting.
//
// As on iOS, changing a property does not persist it — call save() (the grown-ups'
// screen does, on change).
class Settings(private val store: KeyValueStore) {
    var listenForVoice by mutableStateOf(false)      // off until a grown-up grants the microphone
    var showWordOnPictures by mutableStateOf(true)   // the label is for the adult, so it is theirs to hide
    // Two ways to turn a card, because "tap twice" asks for an intent a very young
    // child may not have yet. Off: tap speaks, tap again turns. On: tap speaks and
    // the card turns itself when the word finishes.
    var autoTurn by mutableStateOf(false)

    // Photographs and drawings are two ways of showing the same idea, and moving
    // between them is a real step: a beagle, a labrador and a cartoon dog are all
    // "dog". So by default they INTERLEAVE rather than living in separate decks —
    // the round-dealing already puts a word's pictures a full deck apart. Younger
    // children often read a simple drawing more easily than a busy photograph,
    // which is what the other two settings are for.
    enum class PictureStyle(val raw: String) {
        BOTH("Both"), PHOTOS("Photos"), DRAWINGS("Drawings");
        companion object { fun of(raw: String?) = entries.firstOrNull { it.raw == raw } }
    }
    var pictureStyle by mutableStateOf(PictureStyle.BOTH)

    // Card ids, for reporting a bad card without having to describe it.
    // Off by default: a number on every card is for whoever is testing, not a child.
    var showCardIds by mutableStateOf(false)

    // Levels rather than a free range: 1–10 and 1–20 are real boundaries. English
    // teens are irregular, and past twenty the lesson becomes place value.
    var numberLevel by mutableStateOf(10)

    // Two choices is a real question for a two-year-old and four is not; this is
    // the difficulty dial for the quiz.
    var quizChoices by mutableStateOf(2)
    // False: the app says the word and the child finds it — no reading needed.
    // True: the word is printed, which is the reading test.
    var quizReads by mutableStateOf(false)

    // Per-game difficulty. Build a Word's extra decoy letters, Rhyme Time's number
    // of choices, and Match Up's number of pairs.
    var spellDecoys by mutableStateOf(2)
    var rhymeChoices by mutableStateOf(3)
    var matchPairs by mutableStateOf(4)

    @Serializable
    data class Snapshot(
        val listen: Boolean, val label: Boolean,
        val autoTurn: Boolean? = null, val style: String? = null, val ids: Boolean? = null, val num: Int? = null,
        val qc: Int? = null, val qr: Boolean? = null,
        val sd: Int? = null, val rc: Int? = null, val mp: Int? = null,
    )

    init {
        store.getString(KEY)
            ?.let { runCatching { ReadingContent.json.decodeFromString(Snapshot.serializer(), it) }.getOrNull() }
            ?.let { s ->
                listenForVoice = s.listen; showWordOnPictures = s.label
                autoTurn = s.autoTurn ?: false
                pictureStyle = PictureStyle.of(s.style) ?: PictureStyle.BOTH
                showCardIds = s.ids ?: false
                numberLevel = s.num ?: 10
                quizChoices = s.qc ?: 2
                quizReads = s.qr ?: false
                spellDecoys = s.sd ?: 2
                rhymeChoices = s.rc ?: 3
                matchPairs = s.mp ?: 4
            }
    }

    fun save() {
        val s = Snapshot(
            listen = listenForVoice, label = showWordOnPictures,
            autoTurn = autoTurn, style = pictureStyle.raw, ids = showCardIds,
            num = numberLevel, qc = quizChoices, qr = quizReads,
            sd = spellDecoys, rc = rhymeChoices, mp = matchPairs,
        )
        store.putString(KEY, ReadingContent.json.encodeToString(Snapshot.serializer(), s))
    }

    companion object { const val KEY = "sound-it-out.settings.v1" }
}
