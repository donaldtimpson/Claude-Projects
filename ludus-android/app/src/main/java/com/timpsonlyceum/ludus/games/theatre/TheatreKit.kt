package com.timpsonlyceum.ludus.games.theatre

import com.timpsonlyceum.ludus.core.iosLineBox
import com.timpsonlyceum.ludus.core.PLAIN_DISABLED_ALPHA
import android.content.Context
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotateRad
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.sp
import com.timpsonlyceum.ludus.core.Heavy
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusMotion
import com.timpsonlyceum.ludus.core.PtCanvas
import com.timpsonlyceum.ludus.core.ToneSynth
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.rounded
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tap
import kotlin.math.abs
import kotlin.math.max

// MARK: - TheatreKit — shared music theory + stage chrome for the Theatre (Music) games
// (TheatreKit.swift + TheatreSongs.swift)
//
// Spelled notes (a letter + accidental, so G♭ and F♯ stay distinct names for one key), chord
// spelling by thirds, the sound-off hint, the "hear again" button, the drawn mouse and the staff,
// and the folk tunes children already carry in their heads.

// MARK: Notes

/** A spelled note: letter 0…6 = C D E F G A B, accidental −2…+2 (𝄫 ♭ ♮ ♯ 𝄪). */
data class Spelled(val letter: Int, val acc: Int = 0) {
    val pc: Int get() = ((naturalPC[letter] + acc) % 12 + 12) % 12
    val name: String get() = letters[letter] + (mapOf(-2 to "𝄫", -1 to "♭", 0 to "", 1 to "♯", 2 to "𝄪")[acc] ?: "?")
    /** The name as TalkBack should say it ("D flat", "F sharp"). */
    val spokenName: String
        get() = letters[letter] + (mapOf(-2 to " double flat", -1 to " flat", 0 to "", 1 to " sharp", 2 to " double sharp")[acc] ?: "")

    companion object {
        val letters = listOf("C", "D", "E", "F", "G", "A", "B")
        val naturalPC = listOf(0, 2, 4, 5, 7, 9, 11)

        /** Parses "C", "F♯", "B♭" (also "#"/"b"). */
        fun of(s: String): Spelled {
            val l = letters.indexOf(s.take(1)).let { if (it < 0) 0 else it }
            var a = 0
            // (Code points: 𝄪 / 𝄫 are outside the BMP.)
            var i = 1
            while (i < s.length) {
                val cp = s.codePointAt(i)
                a += when (cp) {
                    '♯'.code, '#'.code -> 1
                    '♭'.code, 'b'.code -> -1
                    0x1D12A -> 2
                    0x1D12B -> -2
                    else -> 0
                }
                i += Character.charCount(cp)
            }
            return Spelled(l, a)
        }
    }
}

fun pitchClass(midi: Int): Int = ((midi % 12) + 12) % 12
fun isBlackKey(midi: Int): Boolean = pitchClass(midi) in listOf(1, 3, 6, 8, 10)

/** The sharp and flat names of a black key's pitch class (e.g. 6 → F♯, G♭). */
fun blackKeyNames(pc: Int): Pair<Spelled, Spelled> {
    val sharpLetter = mapOf(1 to 0, 3 to 1, 6 to 3, 8 to 4, 10 to 5)[pc]!!
    return Spelled(sharpLetter, 1) to Spelled(sharpLetter + 1, -1)
}

/** The natural name of a white key. */
fun whiteKeyName(midi: Int): Spelled = Spelled(Spelled.naturalPC.indexOf(pitchClass(midi)), 0)

// MARK: Chords

enum class ChordQuality(val rawValue: Int) {
    major(0), minor(1), diminished(2), augmented(3);

    /** Semitones above the root of the third and the fifth. */
    val third: Int get() = if (this == major || this == augmented) 4 else 3
    val fifth: Int get() = listOf(7, 7, 6, 8)[rawValue]
    /** Lead-sheet suffix: C, Cm, C°, C+. */
    val suffix: String get() = listOf("", "m", "°", "+")[rawValue]
    val word: String get() = listOf("major", "minor", "diminished", "augmented")[rawValue]

    companion object { fun of(raw: Int): ChordQuality = entries[raw] }
}

/** Spells a triad by thirds; null when that needs a double sharp/flat — games skip those. */
fun spellTriad(root: Spelled, q: ChordQuality): List<Spelled>? {
    fun up(steps: Int, semis: Int): Spelled? {
        val l = (root.letter + steps) % 7
        var a = ((root.pc + semis) - Spelled.naturalPC[l]) % 12
        if (a > 6) a -= 12
        if (a < -6) a += 12
        return if (abs(a) <= 1) Spelled(l, a) else null
    }
    if (abs(root.acc) > 1) return null
    val t = up(2, q.third) ?: return null
    val f = up(4, q.fifth) ?: return null
    return listOf(root, t, f)
}

fun chordName(root: Spelled, q: ChordQuality): String = root.name + q.suffix

/** Ordinal for a generic interval number (2 → "2nd", 8 → "octave"). */
fun intervalName(n: Int): String = when (n) {
    8 -> "an octave"
    2 -> "a 2nd"
    3 -> "a 3rd"
    else -> "a ${n}th"
}

/** The accidental's glyph (`NoteName`). */
private fun accSymbol(acc: Int): String = mapOf(-2 to "𝄫", -1 to "♭", 0 to "", 1 to "♯", 2 to "𝄪")[acc] ?: ""

/**
 * A note name set as type: the letter in the serif face and its ♯/♭ beside it, small and raised to
 * sit snug against the letter like printed music. iOS sets the accidental from the system face; the
 * Android fonts' ♯/♭ are thin and sit on the baseline, so the accidental is drawn here instead, in
 * the size and place Apple's glyph takes (about 0.3 × 0.45 of the letter size, its foot a fifth of
 * it above the baseline). Double accidentals (never shown by these games) fall back to the font.
 */
@Composable
fun NoteName(note: Spelled, size: Float = 30f, color: Color = colorHex(Lu.ink), modifier: Modifier = Modifier) {
    val letterStyle = luSerif(size, FontWeight.Black).copy(color = color)
    if (note.acc == 0 || abs(note.acc) > 1) {
        val sym = accSymbol(note.acc)
        val s = buildAnnotatedString {
            append(Spelled.letters[note.letter])
            if (sym.isNotEmpty()) withStyle(SpanStyle(fontSize = (size * 0.74f).sp, fontWeight = FontWeight.Bold)) { append(sym) }
        }
        BasicText(s, modifier.semantics { contentDescription = note.spokenName }.iosLineBox(letterStyle), style = letterStyle, maxLines = 1, softWrap = false)
        return
    }
    val sharp = note.acc > 0
    val S = size
    Layout(
        content = {
            BasicText(Spelled.letters[note.letter], Modifier.iosLineBox(letterStyle), style = letterStyle, maxLines = 1, softWrap = false)
            Canvas(Modifier) { drawAccidental(sharp, color, S * density) }
        },
        modifier = modifier.semantics { contentDescription = note.spokenName },
    ) { ms, c ->
        val k = density
        val letter = ms[0].measure(c.copy(minWidth = 0, minHeight = 0))
        val aw = ((if (sharp) 0.31f else 0.245f) * S * k).toInt()
        val ah = ((if (sharp) 0.45f else 0.41f) * S * k).toInt()
        val foot = ((if (sharp) 0.245f else 0.19f) * S * k).toInt()
        val acc = ms[1].measure(Constraints.fixed(aw, ah))
        val base = letter[FirstBaseline].let { if (it == AlignmentLine.Unspecified) letter.height else it }
        val gap = (0.03f * S * k).toInt()
        val w = letter.width + gap + aw + (0.02f * S * k).toInt()
        layout(w, letter.height, mapOf(FirstBaseline to base, LastBaseline to base)) {
            letter.place(0, 0)
            acc.place(letter.width + gap, base - foot - ah)
        }
    }
}

/** A ♯ or ♭ filling this scope (`s` = the letter size in px, for the stroke weights). */
internal fun DrawScope.drawAccidental(sharp: Boolean, color: Color, s: Float) {
    val w = size.width
    val h = size.height
    if (sharp) {
        val v = 0.07f * s
        val bar = 0.08f * s
        drawLine(color, Offset(0.26f * w, 0.06f * h), Offset(0.26f * w, h), v)
        drawLine(color, Offset(0.77f * w, 0f), Offset(0.77f * w, 0.94f * h), v)
        drawLine(color, Offset(0f, 0.40f * h), Offset(w, 0.30f * h), bar)
        drawLine(color, Offset(0f, 0.69f * h), Offset(w, 0.59f * h), bar)
    } else {
        drawLine(color, Offset(0.16f * w, 0f), Offset(0.16f * w, h), 0.08f * s)
        val bowl = Path().apply {
            moveTo(0.16f * w, 0.52f * h)
            cubicTo(0.45f * w, 0.33f * h, 1.0f * w, 0.38f * h, 0.88f * w, 0.62f * h)
            cubicTo(0.78f * w, 0.82f * h, 0.45f * w, 0.92f * h, 0.16f * w, 1.0f * h)
        }
        drawPath(bowl, color, style = Stroke(0.065f * s, cap = StrokeCap.Round))
    }
}

/** Spot-checks the theory helpers against hand-written spellings (LUDUS_SELFCHECK logs the result). */
fun theatreTheoryCheck(): MutableList<String> {
    val fails = ArrayList<String>()
    val expect = listOf(
        Triple("C", ChordQuality.major, "C E G"), Triple("D", ChordQuality.major, "D F♯ A"), Triple("E", ChordQuality.major, "E G♯ B"),
        Triple("F", ChordQuality.major, "F A C"), Triple("G", ChordQuality.major, "G B D"), Triple("A", ChordQuality.major, "A C♯ E"),
        Triple("B♭", ChordQuality.major, "B♭ D F"), Triple("E♭", ChordQuality.major, "E♭ G B♭"), Triple("A♭", ChordQuality.major, "A♭ C E♭"),
        Triple("D♭", ChordQuality.major, "D♭ F A♭"), Triple("F♯", ChordQuality.major, "F♯ A♯ C♯"), Triple("B", ChordQuality.major, "B D♯ F♯"),
        Triple("A", ChordQuality.minor, "A C E"), Triple("D", ChordQuality.minor, "D F A"), Triple("E", ChordQuality.minor, "E G B"),
        Triple("C", ChordQuality.minor, "C E♭ G"), Triple("G", ChordQuality.minor, "G B♭ D"), Triple("F", ChordQuality.minor, "F A♭ C"),
        Triple("B", ChordQuality.minor, "B D F♯"), Triple("F♯", ChordQuality.minor, "F♯ A C♯"), Triple("C♯", ChordQuality.minor, "C♯ E G♯"),
        Triple("E♭", ChordQuality.minor, "E♭ G♭ B♭"),
        Triple("B", ChordQuality.diminished, "B D F"), Triple("C", ChordQuality.diminished, "C E♭ G♭"), Triple("F♯", ChordQuality.diminished, "F♯ A C"),
        Triple("C♯", ChordQuality.diminished, "C♯ E G"), Triple("D", ChordQuality.diminished, "D F A♭"),
        Triple("C", ChordQuality.augmented, "C E G♯"), Triple("F", ChordQuality.augmented, "F A C♯"), Triple("E♭", ChordQuality.augmented, "E♭ G B"),
        Triple("G", ChordQuality.augmented, "G B D♯"),
    )
    for ((r, q, want) in expect) {
        val got = spellTriad(Spelled.of(r), q)?.joinToString(" ") { it.name } ?: "nil"
        if (got != want) fails.add("$r${q.suffix}: got $got, want $want")
    }
    for ((r, q) in listOf("B" to ChordQuality.augmented, "E♭" to ChordQuality.diminished, "G♯" to ChordQuality.augmented)) {
        if (spellTriad(Spelled.of(r), q) != null) fails.add("$r${q.suffix} should be skipped")
    }
    for (l in 0 until 7) for (a in -1..1) for (q in ChordQuality.entries) {
        val r = Spelled(l, a)
        val s = spellTriad(r, q) ?: continue
        if (s[1].letter != (l + 2) % 7 || s[2].letter != (l + 4) % 7) fails.add("${r.name}${q.suffix} letters")
        if ((s[1].pc - r.pc + 12) % 12 != q.third || (s[2].pc - r.pc + 12) % 12 != q.fifth) fails.add("${r.name}${q.suffix} shape")
    }
    for (pc in listOf(1, 3, 6, 8, 10)) {
        val (s, f) = blackKeyNames(pc)
        if (s.pc != pc || f.pc != pc || s.acc != 1 || f.acc != -1) fails.add("black key $pc")
    }
    if (blackKeyNames(6).first.name != "F♯" || blackKeyNames(6).second.name != "G♭" || blackKeyNames(10).second.name != "B♭") fails.add("names")
    return fails
}

// MARK: Sound-off hint

/** `SoundCheck`: true while the media volume is at zero (Android has no silent switch to read). */
@Composable
fun rememberSoundSilent(): Boolean {
    val ctx = LocalContext.current
    val am = remember { ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    fun read(): Boolean = (am?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 1) == 0
    var silent by remember { mutableStateOf(read()) }
    DisposableEffect(Unit) {
        val obs = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { silent = read() }
        }
        runCatching { ctx.contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, obs) }
        onDispose { runCatching { ctx.contentResolver.unregisterContentObserver(obs) } }
    }
    return silent
}

@Composable
fun SoundHint() {
    val silent = rememberSoundSilent()
    AnimatedVisibility(silent, enter = LudusMotion.enter(scaleIn() + fadeIn()), exit = LudusMotion.exit(scaleOut() + fadeOut())) {
        LuText("🔇 Turn the sound on!", luFont(15f, Heavy), colorHex(Lu.inkDark),
            modifier = Modifier
                .semantics { contentDescription = "Turn the sound on — this game is played by ear" }
                .drawBehind { drawRoundRect(colorHex(Lu.gold), cornerRadius = CornerRadius(size.height / 2)) }
                .padding(horizontal = 14.dp, vertical = 7.dp))
    }
}

/** The big "hear it again" button every listening question carries. */
@Composable
fun ReplayButton(enabled: Boolean = true, modifier: Modifier = Modifier, action: () -> Unit) {
    Row(
        modifier
            .alpha(if (enabled) 1f else 0.45f * PLAIN_DISABLED_ALPHA)   // .opacity(0.45) + .disabled
            .tap("Hear it again", enabled) { action() }
            .drawBehind {
                val r = CornerRadius(size.height / 2)
                drawRoundRect(colorHex(Lu.panel2), cornerRadius = r)
                val k = 2.dp.toPx()
                drawRoundRect(colorHex(Lu.goldLine), Offset(k / 2, k / 2), Size(size.width - k, size.height - k), CornerRadius(size.height / 2 - k / 2), style = Stroke(k))
            }
            .heightIn(min = 56.dp)
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ReplayKeycap()
        LuText("Hear again", luFont(18f, Heavy), colorHex(Lu.ink))
    }
}

/** `.theatreSound(playing:)`: owns the synth for a Theatre game — on while the game is open,
 *  silenced between runs. */
@Composable
fun TheatreSound(playing: Boolean) {
    DisposableEffect(Unit) {
        ToneSynth.shared.start()
        onDispose { ToneSynth.shared.stop() }
    }
    val first = remember { booleanArrayOf(true) }
    LaunchedEffect(playing) {
        if (first[0]) { first[0] = false; return@LaunchedEffect }
        if (!playing) ToneSynth.shared.silence()
    }
}

// MARK: Drawing helpers (Swift Canvas → points)

/** `RadialGradient(colors:center:startRadius:endRadius:)` — colours spread evenly from r0 to r1. */
internal fun thtRadial(colors: List<Color>, center: Offset, r0: Float, r1: Float): Brush {
    val rr = max(r1, 0.01f)
    val n = colors.size
    val stops = colors.mapIndexed { i, c -> ((r0 + (r1 - r0) * i / max(1, n - 1)) / rr).coerceIn(0f, 1f) to c }.toTypedArray()
    return Brush.radialGradient(*stops, center = center, radius = rr)
}

/** `Path(ellipseIn: CGRect(x, y, w, h))` filled. */
internal fun DrawScope.ellipse(x: Float, y: Float, w: Float, h: Float, color: Color) = drawOval(color, Offset(x, y), Size(w, h))
internal fun DrawScope.ellipse(x: Float, y: Float, w: Float, h: Float, brush: Brush) = drawOval(brush, Offset(x, y), Size(w, h))

// MARK: The Theatre's mouse

enum class StageMouseMood { calm, glee, scared }

/**
 * A small grey mouse drawn with shapes (side view, facing right) — Piano Mouse's cheese-hunter and
 * Maestro Mouse's conductor. `scared` widens her eyes and lifts her ears; `glee` closes her eyes
 * into happy arcs.
 */
@Composable
fun StageMouse(modifier: Modifier = Modifier, mood: StageMouseMood = StageMouseMood.calm, facingLeft: Boolean = false) {
    PtCanvas(modifier.graphicsLayer { scaleX = if (facingLeft) -1f else 1f }) { s ->
        drawStageMouse(s, mood)
    }
}

internal fun DrawScope.drawStageMouse(s: Size, mood: StageMouseMood) {
    val w = s.width
    val h = s.height
    fun r(x: Float, y: Float, rw: Float, rh: Float, c: Color) = ellipse((x - rw / 2) * w, (y - rh / 2) * h, rw * w, rh * h, c)
    val fur = colorHex(0x9b93ad)
    val furDark = colorHex(0x6f6784)
    val pink = colorHex(0xf3a0b4)
    // Tail
    val tail = Path().apply {
        moveTo(0.22f * w, 0.74f * h)
        cubicTo(0f * w, 0.92f * h, -0.02f * w, 0.55f * h, 0.03f * w, 0.42f * h)
    }
    drawPath(tail, pink, style = Stroke(max(2f, w * 0.035f), cap = StrokeCap.Round))
    // Feet
    r(0.36f, 0.93f, 0.16f, 0.08f, pink)
    r(0.6f, 0.93f, 0.16f, 0.08f, pink)
    // Body + belly
    drawOval(Brush.linearGradient(listOf(fur, furDark), Offset(0.4f * w, 0.45f * h), Offset(0.45f * w, 0.92f * h)),
        Offset((0.45f - 0.28f) * w, (0.68f - 0.24f) * h), Size(0.56f * w, 0.48f * h))
    r(0.56f, 0.75f, 0.26f, 0.28f, colorHex(0xd9d3e2))
    // Ear (behind the head)
    val earY = if (mood == StageMouseMood.scared) 0.13f else 0.2f
    r(0.6f, earY, 0.27f, 0.3f, fur)
    r(0.6f, earY + 0.01f, 0.17f, 0.2f, pink)
    // Head + snout
    r(0.72f, 0.44f, 0.36f, 0.38f, fur)
    val snout = Path().apply {
        moveTo(0.7f * w, 0.3f * h)
        quadraticTo(0.9f * w, 0.33f * h, 0.97f * w, 0.5f * h)
        quadraticTo(0.88f * w, 0.62f * h, 0.72f * w, 0.62f * h)
        close()
    }
    drawPath(snout, fur)
    r(0.96f, 0.49f, 0.08f, 0.09f, colorHex(0xe0607e))
    r(0.76f, 0.54f, 0.1f, 0.07f, pink.opacity(0.6f))
    // Eye
    val ink = colorHex(0x1a1022)
    when (mood) {
        StageMouseMood.calm -> {
            r(0.79f, 0.39f, 0.075f, 0.095f, ink)
            r(0.8f, 0.37f, 0.025f, 0.03f, Color.White)
        }
        StageMouseMood.scared -> {
            r(0.79f, 0.38f, 0.13f, 0.15f, Color.White)
            drawOval(furDark, Offset((0.79f - 0.065f) * w, (0.38f - 0.075f) * h), Size(0.13f * w, 0.15f * h), style = Stroke(1f))
            r(0.81f, 0.38f, 0.045f, 0.055f, ink)
        }
        StageMouseMood.glee -> {
            val a = Path().apply {
                moveTo(0.75f * w, 0.41f * h)
                quadraticTo(0.795f * w, 0.32f * h, 0.84f * w, 0.41f * h)
            }
            drawPath(a, ink, style = Stroke(max(1.5f, w * 0.03f), cap = StrokeCap.Round))
        }
    }
    // Whiskers
    for (dy in listOf(-0.03f, 0.03f)) {
        drawLine(colorHex(0x3a3048).opacity(0.7f), Offset(0.88f * w, (0.53f + dy) * h), Offset(1.06f * w, (0.5f + dy * 2.2f) * h), 1f)
    }
}

/**
 * A treble (or, with `bass`, a bass) staff with one note on it (positions from middle C = 0, one per
 * letter step), drawn with lines and an ellipse; the clef is drawn too.
 */
@Composable
fun TrebleStaff(
    step: Int,
    modifier: Modifier = Modifier,
    accidental: Int = 0,
    ink: Color = colorHex(0x2a1a10),
    noteColor: Color = colorHex(0x2a1a10),
    bass: Boolean = false,
) {
    val measurer = rememberTextMeasurer()
    PtCanvas(modifier) { s ->
        val gap = s.height / 6.6f
        val bottom = s.height * 0.5f + gap * 2          // the bottom line (E4 treble, G2 bass)
        for (i in 0 until 5) {
            val y = bottom - i * gap
            drawLine(ink, Offset(0f, y), Offset(s.width, y), 1.6f)
        }
        if (bass) {
            // F clef: a bold hook curling from the F line (4th line), plus its two dots.
            val fy = bottom - 3 * gap
            val x0 = gap * 0.9f
            ellipse(x0 - gap * 0.42f, fy - gap * 0.42f, gap * 0.84f, gap * 0.84f, ink)
            val hook = Path().apply {
                moveTo(x0, fy - gap * 0.1f)
                cubicTo(x0 + gap * 0.2f, fy - gap * 1.5f, x0 + gap * 2.4f, fy - gap * 1.2f, x0 + gap * 2.3f, fy + gap * 0.3f)
                cubicTo(x0 + gap * 2.2f, fy + gap * 1.6f, x0 + gap * 1.0f, fy + gap * 2.6f, x0 - gap * 0.1f, fy + gap * 3.0f)
            }
            drawPath(hook, ink, style = Stroke(gap * 0.32f, cap = StrokeCap.Round))
            for (dy in listOf(-0.5f, 0.5f)) ellipse(x0 + gap * 2.75f, fy + dy * gap - gap * 0.2f, gap * 0.4f, gap * 0.4f, ink)
        } else {
            drawGClef(measurer, Offset(gap * 1.6f, bottom - gap * 1.55f), gap, ink)
        }
        // The note
        val pos = step - (if (bass) -10 else 2)
        val y = bottom - pos * gap / 2
        val x = s.width * 0.62f
        if (pos <= -2) {
            var l = -2
            while (l >= pos) { val ly = bottom - l * gap / 2; drawLine(ink, Offset(x - gap * 1.1f, ly), Offset(x + gap * 1.1f, ly), 1.6f); l -= 2 }
        }
        if (pos >= 10) {
            var l = 10
            while (l <= pos) { val ly = bottom - l * gap / 2; drawLine(ink, Offset(x - gap * 1.1f, ly), Offset(x + gap * 1.1f, ly), 1.6f); l += 2 }
        }
        noteHead(x, y, gap * 0.68f, gap * 0.48f, noteColor, fill = true)
        if (pos < 4) drawLine(noteColor, Offset(x + gap * 0.62f, y - gap * 0.1f), Offset(x + gap * 0.62f, y - gap * 3.4f), 1.8f)
        else drawLine(noteColor, Offset(x - gap * 0.62f, y + gap * 0.1f), Offset(x - gap * 0.62f, y + gap * 3.4f), 1.8f)
        if (accidental != 0) {
            // iOS sets a bold system ♯/♭ at gap × 2.2 here; drawn in that glyph's box and place.
            val f = gap * 2.2f
            val sharp = accidental > 0
            val bw = f * (if (sharp) 0.42f else 0.33f)
            val bh = f * (if (sharp) 0.61f else 0.55f)
            val cy = if (sharp) y else y - gap * 0.5f - 0.07f * f
            translate(x - gap * 1.9f - bw / 2, cy - bh / 2) {
                val dc = drawContext
                val old = dc.size
                dc.size = Size(bw, bh)
                drawAccidental(sharp, noteColor, f / 0.74f)
                dc.size = old
            }
        }
    }
}

/** A tilted oval note head (rx × ry half-axes, rotated −0.35 rad) centred at (x, y). */
internal fun DrawScope.noteHead(x: Float, y: Float, rx: Float, ry: Float, color: Color, fill: Boolean, stroke: Float = 1.6f) {
    translate(x, y) {
        rotateRad(-0.35f, pivot = Offset.Zero) {
            if (fill) drawOval(color, Offset(-rx, -ry), Size(rx * 2, ry * 2))
            else drawOval(color, Offset(-rx, -ry), Size(rx * 2, ry * 2), style = Stroke(stroke))
        }
    }
}

/**
 * The G-clef glyph (𝄞) on a staff of line gap `gap`; `at` is where iOS centres its `Text` (gap × 1.6
 * in, 1.55 gaps above the bottom line). Fonts draw this glyph at very different sizes (Android's
 * music font sets it about twice as tall as Apple's), so the glyph's own ink bounds are fitted to
 * the box Apple's takes: from 3.47 gaps above the bottom line to 1.22 below it, centred on `at.x`.
 */
internal fun DrawScope.drawGClef(@Suppress("UNUSED_PARAMETER") measurer: androidx.compose.ui.text.TextMeasurer, at: Offset, gap: Float, ink: Color) {
    val bottom = at.y + gap * 1.55f
    val top = bottom - gap * 3.47f
    val targetH = gap * (3.47f + 1.22f)
    val p = clefPaint
    p.color = android.graphics.Color.argb((ink.alpha * 255).toInt(), (ink.red * 255).toInt(), (ink.green * 255).toInt(), (ink.blue * 255).toInt())
    p.textSize = 100f
    val r = android.graphics.Rect()
    p.getTextBounds("𝄞", 0, "𝄞".length, r)
    if (r.height() <= 0) return
    val k = targetH / r.height()
    p.textSize = 100f * k
    val left = r.left * k
    val w = r.width() * k
    drawContext.canvas.nativeCanvas.drawText("𝄞", at.x - (left + w / 2), top - r.top * k, p)
}

private val clefPaint by lazy { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG) }

// MARK: - TheatreSongs — the folk tunes children already carry in their heads
//
// The openings of well-known public-domain songs, with their real rhythms, written phrase by phrase.
// Every note is a white key in the octave starting at middle C; durations are in quarter-note beats.

data class SongNote(val midi: Int, val beats: Double)

class FolkSong(val name: String, val emoji: String, val written: List<Pair<String, String>>, val famous: Boolean) {
    val phrases: List<List<SongNote>> = written.map { (letters, beats) ->
        val ls = letters.split(" ")
        val bs = beats.split(" ").mapNotNull { it.toDoubleOrNull() }
        ls.zip(bs).map { (l, b) -> SongNote(60 + Spelled.naturalPC[Spelled.letters.indexOf(l).let { if (it < 0) 0 else it }], b) }
    }

    /** The first `k` phrases as one tune. */
    fun opening(k: Int): List<SongNote> = phrases.take(max(1, k)).flatten()

    /** How many notes the first `k` phrases hold. */
    fun count(k: Int): Int = opening(k).size
}

val folkSongs: List<FolkSong> = listOf(
    FolkSong("Hot Cross Buns", "🥯", listOf("E D C" to "1 1 2", "E D C" to "1 1 2", "C C C C D D D D" to "0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5", "E D C" to "1 1 2"), true),
    FolkSong("Mary Had a Little Lamb", "🐑", listOf("E D C D" to "1 1 1 1", "E E E" to "1 1 2", "D D D" to "1 1 2", "E G G" to "1 1 2"), true),
    FolkSong("Au Clair de la Lune", "🌙", listOf("C C C D" to "1 1 1 1", "E D" to "2 2", "C E D D" to "1 1 1 1", "C" to "4"), false),
    FolkSong("This Old Man", "👴", listOf("G E G" to "1 1 2", "G E G" to "1 1 2"), true),
    FolkSong("Frère Jacques", "🔔", listOf("C D E C" to "1 1 1 1", "C D E C" to "1 1 1 1", "E F G" to "1 1 2", "E F G" to "1 1 2"), true),
    FolkSong("Twinkle, Twinkle, Little Star", "⭐️", listOf("C C G G" to "1 1 1 1", "A A G" to "1 1 2", "F F E E" to "1 1 1 1", "D D C" to "1 1 2"), true),
    FolkSong("Jingle Bells", "🛷", listOf("E E E" to "1 1 2", "E E E" to "1 1 2", "E G C D" to "1 1 1.5 0.5", "E" to "4"), true),
    FolkSong("Old MacDonald", "🐮", listOf("F F F C" to "1 1 1 1", "D D C" to "1 1 2", "A A G G" to "1 1 1 1", "F" to "2"), true),
    FolkSong("London Bridge", "🌉", listOf("G A G F" to "1.5 0.5 1 1", "E F G" to "1 1 2", "D E F" to "1 1 2", "E F G" to "1 1 2"), true),
    FolkSong("Ode to Joy", "🎻", listOf("E E F G" to "1 1 1 1", "G F E D" to "1 1 1 1", "C C D E" to "1 1 1 1", "E D D" to "1.5 0.5 2"), false),
    FolkSong("Row, Row, Row Your Boat", "🚣", listOf("C C C D E" to "1.5 1.5 1 0.5 1.5", "E D E F G" to "1 0.5 1 0.5 3"), true),
)

/** Hand-written melodies (letter names, phrases run together) to check the tables against. */
private val folkCheck = mapOf(
    "Hot Cross Buns" to "E D C E D C C C C C D D D D E D C",
    "Mary Had a Little Lamb" to "E D C D E E E D D D E G G",
    "Au Clair de la Lune" to "C C C D E D C E D D C",
    "This Old Man" to "G E G G E G",
    "Frère Jacques" to "C D E C C D E C E F G E F G",
    "Twinkle, Twinkle, Little Star" to "C C G G A A G F F E E D D C",
    "Jingle Bells" to "E E E E E E E G C D E",
    "Old MacDonald" to "F F F C D D C A A G G F",
    "London Bridge" to "G A G F E F G D E F E F G",
    "Ode to Joy" to "E E F G G F E D C C D E E D D",
    "Row, Row, Row Your Boat" to "C C C D E E D E F G",
)

/** Every song: letters match the hand-written melody, letters/beats line up, phrases fill whole
 *  beats (a 6/8 phrase may end on a half), notes are white keys within C4…B4. */
fun folkSongCheck(): MutableList<String> {
    val fails = ArrayList<String>()
    for (s in folkSongs) {
        for ((l, b) in s.written) if (l.split(" ").size != b.split(" ").size) fails.add("${s.name}: letters/beats mismatch in $l")
        val notes = s.opening(s.written.size)
        val names = notes.joinToString(" ") { whiteKeyName(it.midi).name }
        if (names != folkCheck[s.name]) fails.add("${s.name}: $names")
        if (notes.any { it.midi < 60 || it.midi > 71 || isBlackKey(it.midi) || it.beats <= 0 }) fails.add("${s.name} range")
        for (ph in s.phrases) {
            val b = ph.sumOf { it.beats }
            if ((b * 2).rounded() != b * 2) fails.add("${s.name} phrase beats $b")
        }
    }
    return fails
}

/** `Array(Set(fails)).prefix(n)` for the self-check lines. */
internal fun failText(fails: List<String>, n: Int = 10): String =
    if (fails.isEmpty()) "PASS" else "FAIL " + fails.toSet().take(n).toString()

/** iOS's 🔁 (Apple's steel-blue keycap with white loop arrows), drawn: Noto's is an orange square,
 *  which read as "still lit" when the button is dimmed. 26-pt square, as the emoji at 26 pt. */
@Composable
internal fun ReplayKeycap() {
    com.timpsonlyceum.ludus.core.PtCanvas(Modifier.size(27.dp)) {
        val o = 0.5f
        drawRoundRect(Brush.verticalGradient(listOf(colorHex(0x9ab9d6), colorHex(0x5a80a5)), o, o + 26f),
            Offset(o, o), Size(26f, 26f), CornerRadius(5.5f))
        drawRoundRect(colorHex(0x4c7194), Offset(o, o), Size(26f, 26f), CornerRadius(5.5f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(0.6f))
        val st = androidx.compose.ui.graphics.drawscope.Stroke(2.7f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
        val top = Path().apply { moveTo(o + 6.5f, o + 16.5f); lineTo(o + 6.5f, o + 12f); quadraticTo(o + 6.5f, o + 9f, o + 9.5f, o + 9f); lineTo(o + 16.5f, o + 9f) }
        val bot = Path().apply { moveTo(o + 19.5f, o + 9.5f); lineTo(o + 19.5f, o + 14f); quadraticTo(o + 19.5f, o + 17f, o + 16.5f, o + 17f); lineTo(o + 9.5f, o + 17f) }
        drawPath(top, Color.White, style = st)
        drawPath(bot, Color.White, style = st)
        drawPath(Path().apply { moveTo(o + 15.5f, o + 5f); lineTo(o + 21.5f, o + 9f); lineTo(o + 15.5f, o + 13f); close() }, Color.White)
        drawPath(Path().apply { moveTo(o + 10.5f, o + 13f); lineTo(o + 4.5f, o + 17f); lineTo(o + 10.5f, o + 21f); close() }, Color.White)
    }
}
