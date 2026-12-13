package com.timpson.sounditout.screens

import com.timpson.sounditout.core.Dice
import com.timpson.sounditout.core.dealt
import com.timpson.sounditout.core.dealtElement

import com.timpson.sounditout.core.ReadingContent
import com.timpson.sounditout.core.Sound
import com.timpson.sounditout.core.Voice
import com.timpson.sounditout.core.shuffledWithin

// The dealing logic of the games, kept free of Compose so the JVM tests can check
// it. Each function is the body of the Swift view's `deal()` / `setupRound()`.

internal object Deal {
    private val c get() = ReadingContent.shared

    // MARK: Sound Hunt / First Sound (SoundGameView)

    data class SoundRound(val answer: ReadingContent.Word, val choices: List<ReadingContent.Word>)

    /** Words with a picture, from the early levels — short enough to hold in the
     *  ear, and every one is a thing a child can point at. Only words whose every
     *  sound has a recording: the prompt is built from them. */
    fun soundBank(): List<ReadingContent.Word> = c.words.filter { w ->
        w.image != null && w.level in listOf("CVC", "Digraphs", "Blends") &&
            c.sounds(w).all { it.phoneme == "_" || Voice.hasPhoneme(it.phoneme) }
    }

    fun firstSound(w: ReadingContent.Word): String = c.sounds(w).firstOrNull()?.phoneme ?: ""

    /** The words that may be the ANSWER: in a session, only the letters being learnt. */
    fun soundAnswers(bank: List<ReadingContent.Word>, only: List<String>?): List<ReadingContent.Word> {
        if (only == null) return bank
        val wanted = only.mapNotNull { l -> c.letters.firstOrNull { it.lower == l }?.let { c.phoneme(it) } }.toSet()
        val a = bank.filter { firstSound(it) in wanted }
        return if (a.size >= 2) a else bank
    }

    fun soundRound(mode: SoundGameMode, only: List<String>?, quizChoices: Int): SoundRound? {
        val bank = soundBank()
        val answer = (if (mode == SoundGameMode.FIRST) soundAnswers(bank, only) else bank).dealtElement("sound.answer") ?: return null
        val n = minOf(maxOf(quizChoices, 2), 3)
        val aSounds = c.sounds(answer).map { it.phoneme }
        val others = bank.filter { it != answer && it.image != answer.image }
        val decoys: List<ReadingContent.Word> = if (mode == SoundGameMode.FIRST) {
            // Decoys that start with a different sound, so exactly one choice is right.
            others.filter { c.sounds(it).firstOrNull()?.phoneme != aSounds.firstOrNull() }.dealt("sound.decoys").take(n - 1)
        } else {
            // Blending: decoys that SHARE the first sound (dog / doll / duck), so the
            // first sound alone can't give it away — the whole word has to be put
            // together. Topped up with any other word when the bank runs short.
            val same = others.filter { w ->
                val s = c.sounds(w).map { it.phoneme }
                s.firstOrNull() == aSounds.firstOrNull() && s != aSounds
            }.dealt("sound.same")
            val rest = others.filter { c.sounds(it).map { s -> s.phoneme } != aSounds && it !in same }.dealt("sound.rest")
            (same + rest).take(n - 1)
        }
        return SoundRound(answer, (decoys + answer).dealt("sound.choices"))
    }

    // MARK: Letter Sounds (LetterSoundView)

    data class LetterRound(val answer: ReadingContent.Letter, val choices: List<ReadingContent.Letter>)

    private fun playableLetters() = c.letters.filter { Voice.hasPhoneme(c.phoneme(it)) }

    fun letterTargets(only: List<String>?): List<ReadingContent.Letter> {
        val all = playableLetters()
        if (only == null) return all
        val t = all.filter { it.lower in only }
        return t.ifEmpty { all }
    }

    fun letterDecoyPool(only: List<String>?, known: List<String>): List<ReadingContent.Letter> {
        val all = playableLetters()
        if (only == null) return all
        val pool = all.filter { it.lower in only || it.lower in known }
        return if (pool.size >= 3) pool else all
    }

    fun letterRound(
        only: List<String>?, known: List<String>, lastAnswer: String?, soundHits: Map<String, Int>,
        coin: () -> Int = { Dice.int(0..2, "letter.coin") },
    ): LetterRound? {
        val targets = letterTargets(only)
        // Never the same answer twice running — it reads as the game being stuck.
        val pool = targets.filter { it.lower != lastAnswer }
        // Favour the sounds still short of two right answers — that's what the Play
        // step is waiting for — without ever making the game predictable.
        val needy = pool.filter { (soundHits[c.phoneme(it)] ?: 0) < 2 }
        val from = if (needy.isNotEmpty() && coin() > 0) needy else (if (pool.isEmpty()) targets else pool)
        val answer = from.dealtElement("letter.answer") ?: return null
        // Two choices while the set is new, three once the child has a few letters.
        val n = if (known.size + (only?.size ?: 26) >= 8) 3 else 2
        val ap = c.phoneme(answer)
        val decoys = letterDecoyPool(only, known).filter { it != answer && c.phoneme(it) != ap }.dealt("letter.decoys").take(n - 1)
        return LetterRound(answer, (decoys + answer).dealt("letter.choices"))
    }

    // MARK: Rhyme Time (RhymeView)

    data class RhymeRound(val target: ReadingContent.Pic, val answer: ReadingContent.Pic, val choices: List<ReadingContent.Pic>)

    fun rhymeRound(rhymeChoices: Int): RhymeRound? {
        val sets = c.rhymeSets ?: emptyList()
        val fam = sets.filter { it.words.size >= 2 }.dealtElement("rhyme.family") ?: return null
        val pair = fam.words.dealt("rhyme.pair").take(2)
        // Decoys from OTHER families, so they share no rime with the target.
        val others = sets.filter { it != fam }.flatMap { it.words }
        val n = minOf(maxOf(rhymeChoices, 2), 4)
        val decoys = others.dealt("rhyme.decoys").take(n - 1)
        return RhymeRound(pair[0], pair[1], (decoys + pair[1]).dealt("rhyme.choices"))
    }

    // MARK: Build a Word (SpellView)

    /** Level order (CVC, digraphs, blends …), shuffled within a level; inflected
     *  endings are left out — "jumping" is a reading word, not a spelling one. */
    fun spellPool(level: String?): List<ReadingContent.Word> {
        val order = c.wordLevels
        val spellable = c.words.filter { it.level != "Endings" && it.parts != null && (level == null || it.level == level) }
        return shuffledWithin(spellable, "spell") { w -> order.indexOf(w.level).let { if (it < 0) 9 else it } }
    }

    /** The tray for a word: its own sounds plus `n` decoys. */
    fun spellTray(word: ReadingContent.Word, n: Int): List<Sound> {
        val mine = c.sounds(word)
        val own = mine.map { it.grapheme.lowercase() }.toSet()
        // Decoys from graphemes already met at this level or before, the same kind
        // as the word's own (a digraph word gets a digraph decoy), and always one
        // vowel when there's room so a vowel slot isn't a giveaway.
        val lv = c.wordLevels.indexOf(word.level).let { if (it < 0) 0 else it }
        val bank = mutableListOf<Sound>()
        val seen = mutableSetOf<String>()
        for (w in c.words) {
            if (c.wordLevels.indexOf(w.level).let { if (it < 0) 9 else it } > lv) continue
            for (s in c.sounds(w)) {
                if (s.phoneme == "_") continue
                val g = s.grapheme.lowercase()
                if (g !in own && seen.add(g)) bank += Sound(g, s.phoneme)
            }
        }
        val vowels = "aeiou".toSet()
        val isVowel: (Sound) -> Boolean = { s -> s.grapheme.all { it in vowels } }
        val decoys = mutableListOf<Sound>()
        if (n > 0) bank.filter(isVowel).dealtElement("spell.vowel")?.let { decoys += it }
        if (mine.any { it.grapheme.length > 1 }) {
            bank.filter { it.grapheme.length > 1 && !isVowel(it) }.dealtElement("spell.digraph")?.let { decoys += it }
        }
        for (s in bank.dealt("spell.bank")) {
            if (decoys.size < n && decoys.none { it.grapheme == s.grapheme }) decoys += s
        }
        // Swift: decoys.prefix(max(n, decoys.count > n ? n : decoys.count)) — i.e. n.
        return (mine + decoys.take(maxOf(n, 0))).dealt("spell.tray")
    }
}
