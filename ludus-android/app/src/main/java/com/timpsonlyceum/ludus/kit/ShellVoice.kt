package com.timpsonlyceum.ludus.kit

import android.icu.lang.UCharacter
import android.icu.lang.UProperty
import android.os.Build
import com.timpsonlyceum.ludus.core.LibraryVoice
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.Main

// MARK: - The shell's spoken voice (ShellViews.swift `ShellVoice`), on `LibraryVoice`
//
// Silent under the sound switch and LUDUS_MUTE, where `then` still runs after a reading pause.
// Follow-up lines: `sayAfterCurrent(_:)` queues a line to be said once the shell's current line is
// done — but only while it is still relevant. Every new shell line (`say`, `sayLines`), `stop()`,
// and the game-over card going away (`cancelAfterCurrent()`) drops whatever is queued.
//
// LUDUS_VOICE_LOG=1: every shell line on the console as "[ShellVoice] <line>" (the iOS format, so
// the two logs diff line for line).

object ShellVoice {
    private var token = 0
    private var busy = false
    private val queue = ArrayList<String>()

    fun say(text: String, then: (() -> Unit)? = null) {
        token += 1
        queue.clear()
        speak(text, token, then)
    }

    private fun speak(text: String, t: Int, then: (() -> Unit)? = null) {
        if (LudusDebug.has("LUDUS_VOICE_LOG")) LudusDebug.log("[ShellVoice] $text")
        busy = true
        LibraryVoice.say(clean(text), rate = 0.46f) {
            then?.invoke()
            if (t != token) return@say
            busy = false
            flush()
        }
    }

    private fun flush() {
        if (busy || queue.isEmpty()) return
        speak(queue.removeAt(0), token)
    }

    /** Says `text` once the shell's current line is done, if nothing has replaced it by then; at
     *  once if the shell is quiet. Waits one turn of the main loop (so a card can claim its line). */
    fun sayAfterCurrent(text: String) {
        val t = token
        Main.async {
            if (t != token && !busy) return@async
            queue.add(text)
            flush()
        }
    }

    /** Drops every queued follow-up (the card they belonged to has gone). */
    fun cancelAfterCurrent() {
        token += 1
        queue.clear()
        busy = false
    }

    /** A card that will speak a beat after it appears claims the voice now. Returns the ticket. */
    fun expectLine(): Int {
        token += 1
        queue.clear()
        busy = true
        return token
    }

    /** Says the line claimed with `expectLine` — unless anything has spoken or stopped since. */
    fun sayExpected(text: String, ticket: Int) {
        if (ticket != token) return
        speak(text, ticket)
    }

    /** Says `lines` one after another, calling `onLine(i)` as each starts and `onLine(-1)` when done. */
    fun sayLines(lines: List<String>, onLine: (Int) -> Unit) {
        token += 1
        queue.clear()
        busy = true
        val t = token
        fun next(i: Int) {
            if (t != token) return
            if (i >= lines.size) { busy = false; onLine(-1); flush(); return }
            onLine(i)
            // (Not logged as [ShellVoice], as on iOS; LibraryVoice logs it as "[LibraryVoice] …".)
            LibraryVoice.say(clean(lines[i]), rate = 0.46f) {
                Main.after(0.15) { next(i + 1) }
            }
        }
        next(0)
    }

    fun stop() {
        token += 1
        queue.clear()
        busy = false
        LibraryVoice.stop()
    }

    /** Emoji are pictures for the eye; the voice would read their names, so they're dropped. */
    fun clean(s: String): String {
        val out = StringBuilder()
        var i = 0
        while (i < s.length) {
            val cp = s.codePointAt(i)
            i += Character.charCount(cp)
            if (!dropped(cp)) out.appendCodePoint(cp)
        }
        return out.toString().split(' ').filter { it.isNotEmpty() }.joinToString(" ")
    }

    /** Swift: isEmojiPresentation || (isEmoji && value > 0x238C) || FE0F || 200D. */
    private fun dropped(cp: Int): Boolean {
        if (cp == 0xFE0F || cp == 0x200D) return true
        if (Build.VERSION.SDK_INT >= 28) {
            return UCharacter.hasBinaryProperty(cp, UProperty.EMOJI_PRESENTATION) ||
                (UCharacter.hasBinaryProperty(cp, UProperty.EMOJI) && cp > 0x238C)
        }
        return cp in 0x1F000..0x1FAFF || cp in 0x2600..0x27BF && cp !in 0x2713..0x2718 ||
            cp in 0x2B05..0x2B55 || cp in 0x23E9..0x23FA || cp == 0x231A || cp == 0x231B || cp in 0xE0020..0xE007F ||
            cp == 0x20E3 || cp in 0x25AA..0x25FE
    }
}
