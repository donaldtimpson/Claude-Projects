package com.timpsonlyceum.ludus.games.market

import com.timpsonlyceum.ludus.core.botPick
import com.timpsonlyceum.ludus.core.diceShuffled
import com.timpsonlyceum.ludus.core.dicePick
import com.timpsonlyceum.ludus.core.LudusDice
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.AnswerMark
import com.timpsonlyceum.ludus.core.AnswerVerdict
import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.core.Haptics
import com.timpsonlyceum.ludus.core.Heavy
import com.timpsonlyceum.ludus.core.LibraryVoice
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.core.PtCanvas
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.SfxKind
import com.timpsonlyceum.ludus.core.answerMark
import com.timpsonlyceum.ludus.core.answerStroke
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.easeInOut
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.fixedSize
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.mono
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.rememberGameTime
import com.timpsonlyceum.ludus.core.rounded
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tap
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.HUDSpace
import com.timpsonlyceum.ludus.kit.LibrarySpeakerButton
import com.timpsonlyceum.ludus.kit.LocalLudusColumnBleed
import com.timpsonlyceum.ludus.kit.feelAnchor
import com.timpsonlyceum.ludus.kit.feelShake
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

// MARK: - The Clock Tower (Market · Life skills) — telling time (ClockTowerView.swift)
//
// The town clock has stopped, and the townsfolk keep asking about the time. Two kinds of round,
// interleaved (never three of one kind in a row):
//   • SET the clock: grab the hands and turn them (the hour hand creeps along as the minute hand
//     goes round), nudge by a minute with − / +, then ring the bell.
//   • READ the clock: the hands are set — tap the time it shows (2 choices at first, 4 later).
// Gallus the rooster crows when it's right; on a miss the right time is shown. The town's sky
// follows the time on the clock — dawn, noon, sunset, night — so a.m. and p.m. are something you
// can see. Elapsed-time rounds that run past noon or midnight add the a.m./p.m. switch.
//
// Difficulty (continuous, `d`): o'clock → half past → quarter past / to → 5-minute times → times
// in words only → to-the-minute → elapsed time → hours-and-minutes elapsed, forwards and backwards.
// From d 5.8 the townsfolk get impatient (50 s, tightening to 18 s) — never on a kind of round less
// than a level old; patience starts once the request is said.

private val ctNums = listOf("twelve", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven",
    "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen", "twenty",
    "twenty-one", "twenty-two", "twenty-three", "twenty-four", "twenty-five", "twenty-six", "twenty-seven",
    "twenty-eight", "twenty-nine")

private fun mod(a: Int, m: Int): Int = ((a % m) + m) % m

/** 0…719 minutes on a 12-hour dial → "7:05". */
internal fun ctDigital(t0: Int): String {
    val t = mod(t0, 720)
    val h = if (t / 60 == 0) 12 else t / 60
    return String.format(Locale.US, "%d:%02d", h, t % 60)
}

/** "quarter past seven", "twenty-five to nine", "three o'clock". */
internal fun ctWords(t0: Int): String {
    val t = mod(t0, 720)
    val h = if (t / 60 == 0) 12 else t / 60
    val m = t % 60
    val next = h % 12 + 1
    val hw = ctNums[if (h % 12 == 0) 0 else h]
    val nw = ctNums[if (next % 12 == 0) 0 else next]
    return when {
        m == 0 -> "$hw o'clock"
        m == 15 -> "quarter past $hw"
        m == 30 -> "half past $hw"
        m == 45 -> "quarter to $nw"
        m in 1 until 30 -> "${ctNums[m]}${ctMinutes(m)} past $hw"
        else -> "${ctNums[60 - m]}${ctMinutes(60 - m)} to $nw"
    }
}

/** "ten past six" but "seven minutes past six" (and "one minute past") off the five-minute marks. */
private fun ctMinutes(n: Int): String = if (n % 5 == 0) "" else if (n == 1) " minute" else " minutes"

private fun ctDuration(m: Int): String {
    val h = m / 60
    val mm = m % 60
    val parts = ArrayList<String>()
    if (h > 0) parts.add(if (h == 1) "1 hour" else "$h hours")
    if (mm > 0) parts.add("$mm minutes")
    return parts.joinToString(" ")
}

/** A time of day (0…1439 minutes from midnight) → "11:40 a.m."; exactly 12:00 is "12:00 noon" / "12:00 midnight". */
internal fun ctAmPm(t24: Int): String {
    val t = mod(t24, 1440)
    if (t == 720) return "12:00 noon"
    if (t == 0) return "12:00 midnight"
    return ctDigital(t % 720) + if (t < 720) " a.m." else " p.m."
}

/** "in the morning", "in the afternoon", "in the evening", "at night". */
private fun ctPartOfDay(t24: Int): String = when (mod(t24, 1440) / 60) {
    in 5 until 12 -> "in the morning"
    in 12 until 17 -> "in the afternoon"
    in 17 until 21 -> "in the evening"
    else -> "at night"
}

/** Where a 12-hour time most likely falls in a waking day: 6–11 → a.m., 12 and 1–5 → p.m. */
private fun ctDayHalf(t12: Int): Int = if (mod(t12, 720) / 60 in 6..11) 0 else 1

private data class CTTask(
    var target: Int,                  // minutes on the 12-hour dial
    var start: Int,                   // where the hands begin (set) / what the clock shows on elapsed reads
    var snap: Int,                    // minute-hand snap
    var minuteLocked: Boolean = false, // o'clock rounds: only the short hand turns
    var who: String = "👩‍🌾",
    var picture: String = "⏰",
    var big: String = "",             // the big digital time on the card ("" = none)
    var line: String = "",            // the request, written
    var say: String = "",             // the request, spoken
    var kind: Int = 0,                // the content tier
    var age: Double = 9.0,            // how long (in d) that kind has been around
    var read: Boolean = false,        // READ the clock (pick a time) instead of SET it
    var choices: List<String> = emptyList(),
    var answer: Int = 0,
    var half: Int = 0,                // the target's half of the day: 0 a.m., 1 p.m.
    var fixedHalf: Int? = null,       // the sky's half for set rounds with a known part of day
    var askHalf: Boolean = false,     // the a.m./p.m. switch is part of the answer
    var forward: Boolean = true,      // elapsed: counting on (true) or back (false)
    var startHalf: Int = 0,           // the given time's half (where the switch starts)
    var shownHalf: Int = 0,           // read rounds: the half of the time the clock shows
) {
    val answerText: String get() = if (read) choices[answer] else if (askHalf) ctAmPm(target + half * 720) else ctDigital(target)
}

private data class CTDay(val who: String, val pic: String, val text: String, val hours: IntRange, val half: Int?)

/** Picture cues with sensible hours (o'clock rounds), and their half of the day (nil: lunch, 11 or 12). */
private val ctDay = listOf(
    CTDay("🧑‍🌾", "🛏️", "Wake me up at", 6..8, 0), CTDay("👩‍🏫", "🏫", "School starts at", 8..9, 0),
    CTDay("🧑‍🍳", "🍝", "Lunch is at", 11..12, null), CTDay("👵", "🍰", "Come for cake at", 2..4, 1),
    CTDay("👨‍🍳", "🍲", "Dinner is at", 5..7, 1), CTDay("👧", "🌙", "Bedtime is at", 7..9, 1), CTDay("🧔", "⚽️", "The game starts at", 1..5, 1),
)

private val ctTiers = listOf(1.0, 2.2, 3.2, 4.2, 5.4, 6.4, 7.5, 9.0)

/** Wrong-but-tempting times for `t`: the hour hand misread by one, the hands swapped, the minute
 *  hand's NUMBER read as minutes (3:20 → 3:04), a notch off. */
private fun ctDistractors(t: Int, snap: Int): List<Int> {
    val h = t / 60
    val m = t % 60
    val c = ArrayList<Int>()
    if (m % 5 == 0) c.add(((m / 5) % 12) * 60 + (h % 12) * 5)      // hands swapped
    c += listOf(t + 60, t - 60)                                     // hour off by one
    if (m % 5 == 0 && m > 0) c.add(h * 60 + m / 5)                  // the number as minutes
    val notch = if (snap == 1) 1 else 5
    c += listOf(t + notch, t - notch, t + 30, t + 120)              // a notch off, half round off
    val out = ArrayList<Int>()
    for (x in c.map { mod(it, 720) }) if (x != t && x !in out) out.add(x)
    // The best three traps in random order first, so the right answer's neighbours vary.
    return out.take(3).diceShuffled() + out.drop(3)
}

private fun ctTask(m: ArcadeModel, read: Boolean): CTTask {
    val anyStart = { LudusDice.below(144) * 5 }
    fun far(t: Int, s: Int): Int {          // a start at least 40 minutes from the target
        var x = s
        var n = 0
        while ((abs(x - t) < 40 || abs(x - t) > 680) && n < 50) { x = anyStart(); n += 1 }
        return x
    }
    val k = m.tier(ctTiers, keep = 0.08)
    val nChoices = m.rampInt(2, 4, from = 1.5, to = 4.5)
    val h = rnd(1, 12)
    val task: CTTask
    when (k) {
        0 -> {
            val c = ctDay.dicePick()!!
            val hr = c.hours.dicePick()!!
            val t = (hr % 12) * 60
            var s = rnd(1, 12) * 60 % 720
            while (s == t) s = rnd(1, 12) * 60 % 720
            val half = c.half ?: (if (hr == 12) 1 else 0)
            task = CTTask(t, s, 60, minuteLocked = true, who = c.who, picture = c.pic, big = ctDigital(t),
                line = "${c.text} $hr o'clock!", say = "${c.text} ${ctWords(t)}.", half = half, fixedHalf = half)
            if (read) {
                task.big = ""
                task.line = "${c.text}… what time does the clock say?"
                task.say = "${c.text}… what time does the clock say?"
            }
        }
        1, 2 -> {
            val mins = if (k == 1) listOf(30, 30, 0) else listOf(15, 45, 30)
            val t = (h % 12) * 60 + mins.dicePick()!!
            task = CTTask(t, far(t, anyStart()), 5, who = listOf("🧑‍🌾", "👵", "👨‍🍳", "👧").dicePick()!!,
                picture = "⏰", big = ctDigital(t), line = "Set it to ${ctWords(t)}!", say = "Set the clock to ${ctWords(t)}.")
        }
        3 -> {
            val t = (h % 12) * 60 + 5 * rnd(0, 11)
            task = CTTask(t, far(t, anyStart()), 5, who = listOf("🧔", "👩‍🏫", "🧑‍🍳").dicePick()!!,
                picture = "⏰", big = ctDigital(t), line = "Set it to ${ctDigital(t)}!", say = "Set the clock to ${ctDigital(t)}.")
        }
        4 -> {
            val t = (h % 12) * 60 + 5 * rnd(1, 11)
            task = CTTask(t, far(t, anyStart()), 5, who = listOf("👴", "👩‍🏫", "🧑‍🌾").dicePick()!!,
                picture = "🗣️", big = "", line = "Set it to ${ctWords(t)}!", say = "Set the clock to ${ctWords(t)}.")
        }
        5 -> {
            var t = (h % 12) * 60 + rnd(1, 59)
            if (t % 5 == 0) t += 1
            task = CTTask(t, far(t, anyStart()), 1, who = listOf("🧑‍🚀", "👩‍🔬", "🧑‍✈️").dicePick()!!,
                picture = "⏱️", big = ctDigital(t), line = "Exactly ${ctDigital(t)}, please!", say = "Set the clock to exactly ${ctDigital(t)}.")
        }
        else -> return ctElapsed(m, k, read, nChoices)
    }
    task.kind = k; task.age = m.d - ctTiers[k]
    if (task.fixedHalf == null) task.half = ctDayHalf(task.target)
    task.shownHalf = task.half
    if (read) {
        // The clock shows the time; pick it. Words rounds answer in words.
        val words = k == 4
        val wrong = ctDistractors(task.target, task.snap).take(max(1, nChoices - 1))
        val fmt: (Int) -> String = if (words) ::ctWords else ::ctDigital
        val opts = (listOf(task.target) + wrong).diceShuffled()
        task.read = true
        task.choices = opts.map(fmt)
        task.answer = opts.indexOf(task.target)
        if (k != 0) {
            task.big = ""
            task.picture = if (words) "🗣️" else "👀"
            task.line = if (words) "Which words say the time on the clock?" else "What time does the clock say?"
            task.say = task.line
        }
    }
    return task
}

/** Elapsed time, worked in a real 24-hour day so a.m./p.m. come out right. */
private fun ctElapsed(m: ArcadeModel, k: Int, read: Boolean, n: Int): CTTask {
    var given24: Int
    var dur: Int
    var forward = true
    val story: Int          // 0…3 = a job, 10 = the train, 11 = the movie
    val jobs = listOf(listOf("🧑‍🍳", "🍞", "The bread goes in", "bakes for"), listOf("👧", "📺", "The show starts", "lasts"),
        listOf("🧔", "🚶", "We leave", "walk for"), listOf("👩‍🏫", "📝", "The test starts", "takes"))
    if (k == 6) {
        dur = 5 * rnd(m.rampInt(3, 5, from = 7.5, to = 9.0), m.rampInt(9, 11, from = 7.5, to = 9.0))
        if (LudusDice.coin()) {                                   // crosses noon
            given24 = 11 * 60 + 5 * rnd(0, 11)
            while (given24 + dur <= 720) given24 += 5
        } else {
            given24 = 7 * 60 + 5 * rnd(0, 13 * 12)   // 7:00 a.m. … 8:00 p.m.
        }
        story = LudusDice.below(jobs.size)
    } else {
        dur = 60 + 5 * rnd(1, m.rampInt(14, 23, from = 9.0, to = 11.0))
        if (LudusDice.coin()) {
            given24 = if (LudusDice.coin()) 10 * 60 + 5 * rnd(0, 23) else 6 * 60 + 5 * rnd(0, 15 * 12)
            story = 10
        } else {
            forward = false
            // A late show that ends after midnight, or an afternoon/evening one.
            given24 = if (LudusDice.coin()) 5 * rnd(0, 18) else 13 * 60 + 5 * rnd(0, 10 * 12)
            story = 11
        }
    }
    // Never an answer of exactly noon or midnight.
    var ans24 = 0
    for (i in 0 until 4) {
        ans24 = mod(given24 + if (forward) dur else -dur, 1440)
        if (ans24 % 720 != 0) break
        dur += 5
    }
    val who: String
    val pic: String
    val line: String
    when (story) {
        10 -> {
            who = "🧑‍✈️"; pic = "🚂"
            line = if (read) "The train leaves at the time on the clock, ${ctPartOfDay(given24)}. The trip takes ${ctDuration(dur)}. When does it arrive?"
            else "The train leaves at ${ctAmPm(given24)} and the trip takes ${ctDuration(dur)}. When does it arrive?"
        }
        11 -> {
            who = "🧑‍🎤"; pic = "🎬"
            line = if (read) "The movie ends at the time on the clock, ${ctPartOfDay(given24)}. It is ${ctDuration(dur)} long. When did it start?"
            else "The movie ends at ${ctAmPm(given24)} and is ${ctDuration(dur)} long. When did it start?"
        }
        else -> {
            val j = jobs[story]
            who = j[0]; pic = j[1]
            line = if (read) "${j[2]} at the time on the clock, ${ctPartOfDay(given24)}, and ${j[3]} $dur minutes. When is it over?"
            else "${j[2]} at ${ctAmPm(given24)} and ${j[3]} $dur minutes. When is it over?"
        }
    }
    val t = CTTask(ans24 % 720, given24 % 720, 5, who = who, picture = pic, big = "", line = line, say = line)
    t.kind = k; t.age = m.d - ctTiers[k]
    t.half = ans24 / 720
    t.startHalf = given24 / 720
    t.shownHalf = t.startHalf
    t.askHalf = true
    t.forward = forward
    if (read) {
        // Wrong-but-tempting: the other half of the day, an hour off, the wrong way round, a notch off.
        val crosses = t.half != t.startHalf
        val c = mutableListOf(ans24 + 60, ans24 - 60, given24 + if (forward) -dur else dur, ans24 + 10, ans24 - 10)
        c.add(if (crosses) 0 else 2, ans24 + 720)
        val wrong = ArrayList<Int>()
        for (x in c.map { mod(it, 1440) }) if (x != ans24 && x != given24 && x !in wrong) wrong.add(x)
        val opts = (listOf(ans24) + wrong.take(max(1, n - 1))).diceShuffled()
        t.read = true
        t.choices = opts.map(::ctAmPm)
        t.answer = opts.indexOf(ans24)
    }
    return t
}

/** What the bubble says after a round: the headline, and (on a miss) the reason. */
private fun ctFeedback(t: CTTask, right: Boolean, setBy: Int): Pair<String, String> {
    if (right) return "Cock-a-doodle-doo! 🎉" to ""
    val head = if (t.read) "It's ${t.answerText}" else "It should be ${t.answerText}"
    val why: String = if (t.read) {
        if (t.kind >= 6) {
            if (t.half != t.startHalf) {
                // Which edge of the day did it cross? Forward: a.m. → p.m. is past noon.
                val noon = if (t.forward) t.startHalf == 0 else t.startHalf == 1
                if (t.forward) "It went past ${if (noon) "noon" else "midnight"} — so it's ${if (t.half == 1) "p.m." else "a.m."} now."
                else "It started before ${if (noon) "noon" else "midnight"} — so it was ${if (t.half == 1) "p.m." else "a.m."} then."
            } else {
                if (t.forward) "Count on from the clock's time." else "Count back from the clock's time."
            }
        } else if (t.kind != 4) "That's ${ctWords(t.target)}." else ""
    } else if (t.askHalf && setBy == mod(t.target, 720)) {
        "Right time — but it's ${if (t.half == 1) "p.m. (after noon)" else "a.m. (before noon)"}."
    } else {
        "You set ${ctDigital(setBy)} — that's ${ctWords(setBy)}"
    }
    return head to why
}

// MARK: - Model

private class ClockModel : ArcadeModel(GameID.clockTower.rawValue) {
    enum class Stage { setting, done }
    var task by mutableStateOf(CTTask(180, 0, 60, minuteLocked = true))
    var time by mutableIntStateOf(0)              // minutes on the dial, 0…719
    var chosenHalf by mutableIntStateOf(0)        // the a.m./p.m. switch
    var stage by mutableStateOf(Stage.setting)
    var right by mutableStateOf<Boolean?>(null)
    var picked by mutableStateOf<Int?>(null)      // read rounds: the choice tapped
    var serial by mutableIntStateOf(0)
    var crows by mutableIntStateOf(0)
    var strike by mutableIntStateOf(0)            // bumps on every stroke of the bell
    var faceAnchor: Offset? = null                // the clock face's middle (shell coordinates)
    var deadline by mutableStateOf<Double?>(null)
    var patience by mutableDoubleStateOf(0.0)
    var setBy by mutableIntStateOf(0)             // what the child had set (shown on a miss)
    /** Bumps when a miss turns the hands to the right time (the view animates that slowly). */
    var showRight by mutableIntStateOf(0)
    private var lastRead = false
    private var runOfKind = 0

    /** About 75 s a level for a child: ~6.5 s a time at I → 13 s by VI: 8, then 6 from IV (50–80 s). */
    override fun perLevel(level: Int): Int = if (level <= 3) 8 else 6

    override fun onBegin() {
        if (LudusDebug.has("LUDUS_SELFCHECK") || LudusDebug.has("LUDUS_SELFTEST")) selfTest()
        runOfKind = 0
        next()
    }

    /** The time of day the town's sky shows (0…1439): the clock's time, in its half of the day. */
    val skyTime: Int
        get() {
            val half: Int = if (task.read) task.shownHalf else if (task.askHalf) chosenHalf else {
                // A waking day: 6–11 is morning, 12–5 afternoon — but on an evening errand (dinner,
                // bedtime) 5–11 is evening. Never a midnight sky because the hands passed 12.
                val hr = time / 60
                if (task.fixedHalf == 1 && hr in 5..11) 1 else ctDayHalf(time)
            }
            return time + half * 720
        }

    private fun selfTest() {
        val errs = ArrayList<String>()
        for (read in listOf(false, true)) {
            marketSweep(this) {
                val t = ctTask(this, read)
                val tg = mod(t.target, 720)
                val st = mod(t.start, 720)
                if (!read && tg == st) errs.add("start = target ${t.line}")
                if (tg % t.snap != 0) errs.add("unreachable ${ctDigital(tg)} snap ${t.snap}")
                if (t.minuteLocked && (tg % 60 != 0 || st % 60 != 0)) errs.add("locked off the hour")
                if (ctWords(tg).isEmpty()) errs.add("words")
                val shown = ArrayList<String>(listOf(t.line, t.say) + t.choices)
                for ((r, by) in listOf(true to tg, false to (tg + 5) % 720, false to tg)) {
                    val fb = ctFeedback(t, r, by); shown += listOf(fb.first, fb.second)
                }
                for (s in shown) if (s.contains("a.m..") || s.contains("p.m..") || s.contains("..") && !s.contains("…")) errs.add("double stop: $s")
                if (t.kind >= 6 && t.read) {
                    val why = ctFeedback(t, false, tg).second
                    val given = st + t.startHalf * 720
                    if (t.half != t.startHalf) {
                        val noon = if (t.forward) given < 720 else given >= 720
                        if (!why.contains(if (noon) "noon" else "midnight") || why.contains(if (noon) "midnight" else " noon")) errs.add("crossing words: ${t.line} → $why")
                    } else if (why.contains("noon") || why.contains("midnight")) {
                        errs.add("says crossed but didn't: $why")
                    }
                }
                if (t.askHalf && tg == 0) errs.add("answer at exactly noon/midnight: ${t.line}")
                if (read) {
                    if (t.choices.size < 2 || t.choices.size > 4) errs.add("${t.choices.size} choices")
                    if (t.choices.toSet().size != t.choices.size) errs.add("duplicate choices ${t.choices}")
                    val want = if (t.askHalf) ctAmPm(tg + t.half * 720) else if (t.kind == 4) ctWords(tg) else ctDigital(tg)
                    if (t.choices[t.answer] != want) errs.add("answer ${t.choices[t.answer]} ≠ $want")
                    if (t.kind == 0 && d < 2 && t.choices.size != 2) errs.add("Level I has ${t.choices.size} choices")
                }
                if (t.kind >= 6) {
                    val given = st + t.startHalf * 720
                    val ans = tg + t.half * 720
                    val diff = mod(ans - given, 1440)
                    val fwd = !t.line.contains("start?")
                    val dur = if (fwd) diff else 1440 - diff
                    if (!t.line.contains("$dur minutes") && !t.line.contains(ctDuration(dur))) errs.add("elapsed ${t.line} → ${ctAmPm(ans)}")
                    if (!read && !t.line.contains(ctAmPm(given))) errs.add("given time missing ${t.line}")
                }
            }
        }
        val checks = listOf(0 to "twelve o'clock", 15 to "quarter past twelve", (7 * 60 + 45) to "quarter to eight",
            (8 * 60 + 35) to "twenty-five to nine", (11 * 60 + 50) to "ten to twelve", (6 * 60 + 10) to "ten past six",
            (3 * 60 + 30) to "half past three", (4 * 60 + 1) to "one minute past four", (9 * 60 + 53) to "seven minutes to ten")
        for ((t, w) in checks) if (ctWords(t) != w) errs.add("words $t: ${ctWords(t)} ≠ $w")
        if (ctDigital(0) != "12:00" || ctDigital(7 * 60 + 5) != "7:05") errs.add("digital")
        if (ctAmPm(0) != "12:00 midnight" || ctAmPm(720) != "12:00 noon" || ctAmPm(11 * 60 + 40 + 35) != "12:15 p.m."
            || ctAmPm(-50) != "11:10 p.m." || ctAmPm(5) != "12:05 a.m.") errs.add("a.m./p.m.")
        val back = CTTask(10 * 60 + 40, 60 + 30, 5, read = true, kind = 6, choices = listOf("10:40 a.m."), half = 0, startHalf = 1, forward = false, askHalf = true)
        if (!ctFeedback(back, false, 0).second.contains("before noon")) errs.add("backward noon")
        val late = back.copy(half = 1, startHalf = 0, target = 10 * 60, start = 30)
        if (!ctFeedback(late, false, 0).second.contains("before midnight")) errs.add("backward midnight")
        marketLog("CLOCK SELFTEST: ${if (errs.isEmpty()) "OK" else "${errs.size} errors ${errs.toSet().take(8)}"}")
    }

    fun next() {
        // Read and set rounds interleave: never three of one kind in a row.
        val read = if (runOfKind >= 2) !lastRead else LudusDice.unit() < 0.45
        runOfKind = if (read == lastRead) runOfKind + 1 else 1
        lastRead = read
        task = ctTask(this, read)
        time = mod(if (task.read && task.kind < 6) task.target else task.start, 720)
        chosenHalf = task.startHalf
        stage = Stage.setting; right = null; picked = null
        serial += 1
        // Patience from d 5.8 only, and never on a kind of round less than a level old; it starts
        // running once the request has been said (or had time to be read).
        patience = if (d < 5.8 || task.age < 1) 0.0 else paced(ramp(50.0, 18.0, from = 5.8, to = 10.0))   // relaxed timing: 1.5×
        deadline = null
        val s = serial
        if (d < 6.5) {
            LibraryVoice.say(task.say) { startClock(s) }
        } else {
            // Not spoken any more, but the clock still waits as long as the card takes to say.
            Main.after(LibraryVoice.readingTime(task.say)) { startClock(s) }
        }
    }

    /** Starts the patience bar for round `s` (it sits full until now). */
    private fun startClock(s: Int) {
        if (serial != s || stage != Stage.setting || phase != Phase.playing) return
        toldFor = s
        if (patience <= 0) return
        deadline = Main.now() + patience
        Main.after(patience) {
            if (serial != s || stage != Stage.setting || phase != Phase.playing) return@after
            if (task.read) pick(-1) else ring()
        }
    }

    fun sayAgain() = LibraryVoice.say(task.say)

    /** Turn the minute hand to point at `minute` (0…59): the hour hand follows, as on a real clock. */
    fun setMinute(minute: Int) {
        if (stage != Stage.setting || task.minuteLocked || task.read) return
        val snapped = mod((minute.toDouble() / task.snap).rounded().toInt() * task.snap, 60)
        var delta = snapped - time % 60
        if (delta > 30) delta -= 60
        if (delta < -30) delta += 60
        if (delta == 0) return
        time = mod(time + delta, 720)
        Haptics.tap(0.25); Sfx.play(SfxKind.tick, 0.5f)
    }

    /** The − / + buttons: one notch of the minute hand (a minute on to-the-minute rounds). */
    fun nudge(dir: Int) {
        if (phase != Phase.playing || stage != Stage.setting || task.minuteLocked || task.read) return
        time = mod(time + dir * task.snap, 720)
        Haptics.tap(0.3); Sfx.play(SfxKind.tick, 0.55f)
    }

    /** Turn the hour hand to `hour` (0…11), keeping the minutes. */
    fun setHour(hour: Int) {
        if (stage != Stage.setting || task.read) return
        val t = mod(hour, 12) * 60 + time % 60
        if (t == time) return
        time = t
        Haptics.tap(0.4); Sfx.play(SfxKind.tick, 0.6f)
    }

    fun setHalf(h: Int) {
        if (phase != Phase.playing || stage != Stage.setting || !task.askHalf || task.read || h == chosenHalf) return
        chosenHalf = h
        Haptics.tap(0.4); Sfx.play(SfxKind.pop, 0.5f)
    }

    fun ring() {
        if (phase != Phase.playing || stage != Stage.setting || task.read) return
        stage = Stage.done; deadline = null
        setBy = time
        val ok = time == mod(task.target, 720) && (!task.askHalf || chosenHalf == task.half)
        right = ok
        // The bell strikes the hour the child set (at most 5 strokes): each swings the bell and shakes the face.
        val hour = if ((time / 60) % 12 == 0) 12 else (time / 60) % 12
        val s = serial
        for (k in 0 until min(hour, 5)) {
            Main.after(k * 0.42) {
                if (serial != s || phase != Phase.playing) return@after
                Sfx.play(SfxKind.bell, if (k == 0) 0.6f else 0.45f)
                strike += 1
            }
        }
        if (ok) {
            crows += 1
            crow()
            faceAnchor?.let { burst(it) }
            hit()
        } else {
            miss(delay = 2.8)
            showRight += 1
            time = mod(task.target, 720)
            chosenHalf = task.half
        }
        after(ok)
    }

    /** Read rounds: tap a choice (-1 = too slow). */
    fun pick(i: Int) {
        if (phase != Phase.playing || stage != Stage.setting || !task.read) return
        stage = Stage.done; deadline = null
        picked = i
        val ok = i == task.answer
        right = ok
        if (ok) {
            crows += 1
            crow()
            faceAnchor?.let { burst(it) }
            hit()
        } else miss(delay = 2.8)
        after(ok)
    }

    /** Gallus crows a beat after a right answer (over the first stroke of the bell). */
    private fun crow() {
        val s = serial
        Main.after(0.3) { if (serial == s && phase == Phase.playing) Sfx.play(SfxKind.crow, 0.8f) }
    }

    private fun after(ok: Boolean) {
        val s = serial
        Main.after(if (ok) 1.5 else 3.2) { if (serial == s && phase == Phase.playing && !dying) next() }
    }

    private var botSerial = -1
    private var botGood = true
    /** The round whose request has been said (or had its reading time): the autoplayer waits for it. */
    private var toldFor = -1
    override val botReady: Boolean get() = stage != Stage.setting || toldFor == serial
    override fun botAct(correct: Boolean) {
        if (stage != Stage.setting) return
        if (botSerial != serial) { botSerial = serial; botGood = correct }
        if (task.read) {
            pick(if (botGood) task.answer else (task.choices.indices.filter { it != task.answer }.botPick() ?: task.answer))
            return
        }
        val goal = mod(task.target + if (botGood) 0 else (if (task.minuteLocked) 60 else task.snap * listOf(1, -1, 2).botPick()!!), 720)
        if (task.askHalf && chosenHalf != task.half && botGood) { setHalf(task.half); return }
        if (time == goal) { ring(); return }
        // Like a child: hour hand first, then the minute hand, then a nudge or two.
        if (time / 60 != goal / 60) { setHour(goal / 60); if (time % 60 == goal % 60) return }
        val diff = mod(goal - time, 720)
        if (diff == task.snap || 720 - diff == task.snap) { nudge(if (diff == task.snap) 1 else -1); return }
        var guardN = 0
        while (time != goal && guardN < 80) {
            val df = mod(goal - time, 720)
            val stepTo = time % 60 + if (df <= 360) min(25, df) else -min(25, 720 - df)
            setMinute(mod(stepTo, 60))
            if (task.minuteLocked) break
            guardN += 1
        }
    }
}

// MARK: - Scene

/** Sky colours (top, middle, horizon) through the day, by minute of the day. */
private val ctKeys = listOf(
    listOf(0, 0x0b1433, 0x1b2a5a, 0x2e3b6e),
    listOf(300, 0x101c44, 0x2a3a72, 0x4a4f86),
    listOf(390, 0x4a69b0, 0xe8a27a, 0xf6cf8e),     // dawn
    listOf(480, 0x5ba8e0, 0xa9d8f0, 0xf6e3b4),
    listOf(1020, 0x5ba8e0, 0xa9d8f0, 0xf6e3b4),
    listOf(1110, 0x3d5aa0, 0xe48a62, 0xf5b56e),    // sunset
    listOf(1200, 0x14204c, 0x2c3770, 0x50457a),
    listOf(1440, 0x0b1433, 0x1b2a5a, 0x2e3b6e),
)

private fun ctMix(a: Int, b: Int, f: Float): Color {
    fun ch(x: Int, s: Int) = ((x shr s) and 0xff) / 255f
    return Color(ch(a, 16) + (ch(b, 16) - ch(a, 16)) * f, ch(a, 8) + (ch(b, 8) - ch(a, 8)) * f, ch(a, 0) + (ch(b, 0) - ch(a, 0)) * f)
}

/** Rolling hills under a sky that follows the clock: night, dawn, day, sunset. */
@Composable
private fun CTSky(model: ClockModel) {
    val target = mod(model.skyTime, 1440).toFloat()
    val anim = remember { Animatable(target) }
    LaunchedEffect(target) {
        if (abs(anim.value - target) > 720) anim.snapTo(target) else anim.animateTo(target, easeInOut(0.5))
    }
    PtCanvas(Modifier.fillMaxSize()) { sz ->
        val w = sz.width
        val h = sz.height
        val tf = anim.value
        var i = 0
        for ((j, k) in ctKeys.withIndex()) if (k[0] <= tf) i = j
        val a = ctKeys[i]
        val b = ctKeys[min(i + 1, ctKeys.size - 1)]
        val f = if (b[0] == a[0]) 0f else (tf - a[0]) / (b[0] - a[0])
        val night = tf < 330 || tf > 1170
        val dark = if (tf < 360) 1f else if (tf < 450) (450 - tf) / 90 else if (tf > 1170) 1f else if (tf > 1080) (tf - 1080) / 90 else 0f
        drawRect(Brush.verticalGradient(listOf(ctMix(a[1], b[1], f), ctMix(a[2], b[2], f), ctMix(a[3], b[3], f)), 0f, h), Offset.Zero, sz)
        // Stars at night
        if (dark > 0) for (s in 0 until 18) {
            drawCircle(Color.White.opacity(dark * 0.85f), if (s % 3 == 0) 1.5f else 1f, Offset(w * (s * 37 % 100) / 100f, h * (4 + s * 53 % 50) / 100f))
        }
        // The sun crosses from 6 a.m. (left) to 6 p.m. (right); the moon from 6 p.m. to 6 a.m.
        val sunF = (tf - 360) / 720
        if (sunF > -0.06f && sunF < 1.06f) {
            val c = Offset(w * (0.08f + 0.84f * sunF), h * (0.5f - 0.4f * sin(PI.toFloat() * min(1f, max(0f, sunF)))))
            drawCircle(Brush.radialGradient(0f to colorHex(0xffe27a).opacity(0.9f), 0.5f to colorHex(0xffe27a).opacity(0.35f), 1f to Color.Transparent,
                center = c, radius = 42f + 40f), 42f + 40f, c)
            drawCircle(colorHex(if (sunF < 0.12f || sunF > 0.88f) 0xffc27a else 0xfff2b0), 42f, c)
        }
        val moonF = ((tf + 360) % 1440) / 720
        if (moonF > -0.06f && moonF < 1.06f && night) {
            val c = Offset(w * (0.08f + 0.84f * moonF), h * (0.5f - 0.4f * sin(PI.toFloat() * min(1f, max(0f, moonF)))))
            drawCircle(Brush.radialGradient(0f to colorHex(0xfff4c9).opacity(0.6f), 0.55f to colorHex(0xfff4c9).opacity(0.2f), 1f to Color.Transparent,
                center = c, radius = 30f + 20f), 30f + 20f, c)
            drawCircle(colorHex(0xfff4c9), 30f, c)
            drawCircle(ctMix(a[1], b[1], f), 26f, Offset(c.x + 16, c.y - 8))
        }
        drawMarketCloud(Offset(w * 0.18f, h * 0.24f), 120f, 1 - dark * 0.7f)
        drawMarketCloud(Offset(w * 0.62f, h * 0.15f), 80f, 1 - dark * 0.7f)
        drawOval(colorHex(0x8cc06a), Offset(w * 0.2f - w * 0.65f, h * 0.86f - h * 0.2f), Size(w * 1.3f, h * 0.4f))
        drawOval(colorHex(0x6fa651), Offset(w * 0.95f - w * 0.6f, h * 0.92f - h * 0.18f), Size(w * 1.2f, h * 0.36f))
        drawRect(colorHex(0x0b1433).opacity(dark * 0.35f), Offset.Zero, sz)    // dusk over the hills
    }
}

// MARK: - View

@Composable
fun ClockTowerView(onClose: () -> Unit) {
    val model = remember { ClockModel() }
    ArcadeShell(model, GameID.clockTower.spec!!, accent = Lu.sky,
        onClose = { LibraryVoice.stop(); onClose() }, backdrop = { CTSky(model) }) { CTPlay(model) }
    DisposableEffect(Unit) { onDispose { LibraryVoice.stop() } }
}

private enum class CTHandKind { hour, minute }

/** SwiftUI `.saturation(s).brightness(b)` on a whole view (an offscreen layer with a colour matrix). */
private fun Modifier.saturated(s: Float, brightness: Float): Modifier = this.graphicsLayer {
    compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
}.drawWithContent {
    if (s >= 0.999f && brightness <= 0.001f) { drawContent(); return@drawWithContent }
    val m = ColorMatrix().apply { setToSaturation(s) }
    val add = brightness * 255
    val v = m.values
    v[4] += add; v[9] += add; v[14] += add
    val paint = Paint().apply { colorFilter = ColorFilter.colorMatrix(m) }
    drawIntoCanvas { c ->
        c.saveLayer(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height), paint)
        drawContent()
        c.restore()
    }
}

@Composable
private fun CTPlay(model: ClockModel) {
    var grabbing by remember { mutableStateOf<CTHandKind?>(null) }
    val bleed = LocalLudusColumnBleed.current
    val sideAnswers = bleed >= 150
    var hop by remember { mutableStateOf(false) }
    LaunchedEffect(model.crows) {
        if (model.crows == 0) return@LaunchedEffect
        hop = true
        delay(500)
        hop = false
    }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            HUDSpace(54f)
            if (!sideAnswers) {
                CTRequest(model, false)
                CTPatienceBar(model)
            }
            Box(Modifier.fillMaxWidth().weight(1f).padding(top = if (sideAnswers) 40.dp else 54.dp)) {
                CTTower(model, sideAnswers, grabbing, { grabbing = it }, hop)
            }
            if (!sideAnswers) CTAnswers(model, false)
        }
        // Sideways tablet: the two rails balance — who's asking on the left, the answers on the right.
        if (sideAnswers) {
            val w = bleed - 32
            Column(Modifier.align(Alignment.CenterStart).offset(x = (-(10 + w)).dp, y = 40.dp).width(w.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CTRequest(model, true); CTPatienceBar(model)
            }
            Column(Modifier.align(Alignment.CenterEnd).offset(x = (10 + w).dp, y = 40.dp).width(w.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CTAnswers(model, true)
            }
        }
    }
}

/** The answer row(s): the times to pick from, or a.m./p.m. and the setting controls. */
@Composable
private fun CTAnswers(model: ClockModel, side: Boolean) {
    if (model.task.read) CTChoices(model, side) else {
        Column(verticalArrangement = Arrangement.spacedBy(if (side) 12.dp else 8.dp)) {
            if (model.task.askHalf) CTHalfSwitch(model, side)
            CTControls(model, side)
        }
    }
}

/** Who's asking and what they want. */
@Composable
private fun CTRequest(model: ClockModel, side: Boolean) {
    run {
        if (!side) {
            Row(Modifier.fillMaxWidth().heightIn(min = 96.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                LuText(model.task.who, sysFont(52f), maxLines = 1)
                CTRequestBubble(model, false, Modifier.weight(1f))
            }
        } else {
            Column(Modifier.fillMaxWidth().heightIn(min = 96.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                CTRequestBubble(model, true, Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    LuText(model.task.who, sysFont(52f), maxLines = 1)
                    Spacer(Modifier.weight(1f))
                    LibrarySpeakerButton(size = 44f) { model.sayAgain() }
                }
            }
        }
    }
}

@Composable
private fun CTRequestBubble(model: ClockModel, side: Boolean, modifier: Modifier) {
    val t = model.task
    MarketBubble(modifier, fill = 0xfdf6e3) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val r = model.right
                if (model.stage == ClockModel.Stage.done && r != null) {
                    val fb = ctFeedback(t, r, model.setBy)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
                        AnswerMark(if (r) AnswerVerdict.right else AnswerVerdict.wrong, 22.dp)   // shape, not only the colour
                        LuText(fb.first, luFont(19f, Heavy), colorHex(if (r) 0x2f7a3a else 0xa33a24),
                            maxLines = if (side) 4 else 2, minimumScaleFactor = 0.7f)
                    }
                    if (fb.second.isNotEmpty()) {
                        LuText(fb.second, luFont(14f, FontWeight.Bold), colorHex(Lu.inkDark).opacity(0.75f), maxLines = if (side) 4 else 2, minimumScaleFactor = 0.7f)
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        LuText(t.picture, sysFont(30f), maxLines = 1)
                        if (t.big.isNotEmpty()) LuText(t.big, luFont(40f).mono(), colorHex(Lu.inkDark), maxLines = 1, minimumScaleFactor = 0.7f)
                    }
                    LuText(t.line, luFont(if (t.line.length > 70) 15f else 18f, Heavy), colorHex(Lu.inkDark),
                        maxLines = if (side) 8 else 4, minimumScaleFactor = 0.7f)
                }
            }
            if (!side) LibrarySpeakerButton(size = 40f) { model.sayAgain() }
        }
    }
}

@Composable
private fun CTPatienceBar(model: ClockModel) {
    val on = model.patience > 0 && model.stage == ClockModel.Stage.setting
    val t = rememberGameTime(model.phase, moving = model.deadline != null)
    Box(Modifier.fillMaxWidth().height(8.dp).graphicsLayer { alpha = if (on) 1f else 0f }.drawBehind {
        // Full while the request is still being said; then it drains.
        val f = patienceLeft(model.deadline, model.patience, t.value)
        val r = CornerRadius(size.height / 2)
        drawRoundRect(Color.Black.opacity(0.2f), cornerRadius = r)
        drawRoundRect(colorHex(if (f < 0.3f) Lu.coral else Lu.mint), size = Size(max(0f, size.width * f), size.height), cornerRadius = r)
    })
}

/** The stone tower with its roof, Gallus on top, and the big clock face. */
@Composable
private fun CTTower(model: ClockModel, side: Boolean, grabbing: CTHandKind?, setGrab: (CTHandKind?) -> Unit, hop: Boolean) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val gw = maxWidth.value
        val gh = maxHeight.value
        // While the minute numbers ride on the rim, the bezel is wider: the dial shrinks to fit.
        val rim = model.d < 7 && !model.task.minuteLocked
        val face = min(min(gw - 50, gh - 110), if (side) 400f else 320f) - if (rim) 28f else 0f
        val hopA by animateFloatAsState(if (hop) 1f else 0f, if (hop) swiftSpring(0.25, 0.4) else swiftSpring(), label = "hop")
        // Tower body
        PtCanvas(Modifier.align(Alignment.TopCenter).padding(top = 70.dp).size((face + 36).dp, (gh - 70).dp)) { sz ->
            drawRoundRect(Brush.horizontalGradient(listOf(colorHex(0xd8c6a3), colorHex(0xb59f78)), 0f, sz.width), Offset.Zero, sz, CornerRadius(6f))
            drawPath(ctBricks(sz), colorHex(0x8c7752).opacity(0.5f), style = Stroke(1.5f))
        }
        // Roof
        PtCanvas(Modifier.align(Alignment.TopCenter).offset(y = (-6).dp).size((face + 64).dp, 80.dp)) { sz ->
            val p = Path().apply { moveTo(0f, sz.height); lineTo(sz.width / 2, 0f); lineTo(sz.width, sz.height); close() }
            drawPath(p, Brush.verticalGradient(listOf(colorHex(0xc4552f), colorHex(0x8e3518)), 0f, sz.height))
        }
        // Gallus on the weathervane
        Box(Modifier.align(Alignment.TopCenter).offset(y = (-60).dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy((-6).dp)) {
                LuText("🐓", sysFont(46f), maxLines = 1, modifier = Modifier.graphicsLayer {
                    scaleX = -1f
                    rotationZ = -14f * hopA
                    translationY = -18f * hopA * density
                })
                Box(Modifier.size(4.dp, 16.dp).drawBehind { drawRect(colorHex(0x4a3a2a)) })
            }
            // His crow hangs off to his LEFT, so it stays on screen.
            Box(Modifier.align(Alignment.CenterStart).anchorEnd()) {
                androidx.compose.animation.AnimatedVisibility(hop,
                    enter = fadeIn(swiftSpring(0.25, 0.4)) + scaleIn(swiftSpring(0.25, 0.4)), exit = fadeOut(swiftSpring()) + scaleOut(swiftSpring())) {
                    LuText("Cock-a-doodle-doo!", luFont(15f, Heavy), colorHex(Lu.inkDark), maxLines = 1,
                        modifier = Modifier.offset(x = (-4).dp, y = (-66).dp).drawBehind { drawRoundRect(Color.White, cornerRadius = CornerRadius(size.height / 2)) }
                            .padding(horizontal = 8.dp, vertical = 4.dp))
                }
            }
        }
        Box(Modifier.align(Alignment.TopCenter).padding(top = 88.dp)) {
            CTFaceBox(model, face, grabbing, setGrab)
        }
    }
}

/** A zero-size anchor: the child at its natural size, its right edge on this point, centred
 *  vertically (SwiftUI `.fixedSize().frame(width: 0, alignment: .trailing)` in a leading overlay). */
private fun Modifier.anchorEnd(): Modifier = this.layout { m, _ ->
    val p = m.measure(androidx.compose.ui.unit.Constraints())
    layout(0, 0) { p.place(-p.width, -p.height / 2) }
}

@Composable
private fun CTFaceBox(model: ClockModel, face: Float, grabbing: CTHandKind?, setGrab: (CTHandKind?) -> Unit) {
    val shake = remember { Animatable(model.lastMiss.toFloat()) }
    LaunchedEffect(model.lastMiss) { shake.animateTo(model.lastMiss.toFloat(), com.timpsonlyceum.ludus.core.linear(0.4)) }
    val density = LocalDensity.current.density
    val r = model.right
    val grabNow = remember { arrayOfNulls<CTHandKind>(1) }
    Box(Modifier
        .graphicsLayer { translationX = marketShake(shake.value) * density }
        .feelShake(model.strike, amount = 2f, degrees = 2.5f)
        .feelAnchor { model.faceAnchor = it }
        .semantics { contentDescription = "Clock"; stateDescription = ctWords(model.time) }
        .testTag("clockface")
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                fun move(p: Offset) {
                    val m = model
                    if (m.phase != ArcadeModel.Phase.playing || m.stage != ClockModel.Stage.setting || m.task.read) return
                    val fpx = size.width.toFloat()
                    val dx = (p.x - fpx / 2) / density
                    val dy = (p.y - fpx / 2) / density
                    var deg = atan2(dx.toDouble(), -dy.toDouble()) * 180 / PI
                    if (deg < 0) deg += 360
                    var g = grabNow[0]
                    if (g == null) {
                        val rr = hypot(dx, dy) / (fpx / density / 2)
                        // Which hand? The one nearest the finger's angle; the inner circle prefers the hour hand.
                        val hourDeg = m.time / 720.0 * 360
                        val minDeg = (m.time % 60) / 60.0 * 360
                        fun gap(a: Double): Double { val x = abs(a - deg) % 360; return min(x, 360 - x) }
                        g = if (m.task.minuteLocked) CTHandKind.hour
                        else if (rr < 0.45) (if (gap(minDeg) < 20 && gap(hourDeg) > 30) CTHandKind.minute else CTHandKind.hour)
                        else (if (gap(hourDeg) + 15 < gap(minDeg) && rr < 0.7) CTHandKind.hour else CTHandKind.minute)
                        grabNow[0] = g
                        setGrab(g)
                        Haptics.light()
                    }
                    if (g == CTHandKind.minute) {
                        m.setMinute(kotlin.math.floor(deg / 6 + 0.5).toInt() % 60)
                    } else {
                        val mm = (m.time % 60).toDouble()
                        m.setHour(kotlin.math.floor(deg / 30 - mm / 60 + 0.5).toInt())
                    }
                }
                move(down.position)
                while (true) {
                    val e = awaitPointerEvent()
                    val c = e.changes.firstOrNull { it.id == down.id } ?: break
                    if (!c.pressed) break
                    move(c.position)
                }
                grabNow[0] = null
                setGrab(null)
            }
        }
        .answerMark(r?.let { if (it) AnswerVerdict.right else AnswerVerdict.wrong }, 34.dp, inset = 0.dp)) {
        CTFace(model, face, grabbing)
        if (r != null) {
            PtCanvas(Modifier.size(face.dp)) {
                val k = 1f
                drawCircle(colorHex(if (r) Lu.mint else Lu.coral), (face + 6) / 2, Offset(face / 2, face / 2),
                    style = answerStroke(if (r) AnswerVerdict.right else AnswerVerdict.wrong, 8f * k))
            }
        }
        // each stroke of the bell: a "dong" ring spreading off the face
        if (model.strike > 0) key(model.strike) { CTDong(face) }
    }
}


/** A bell's stroke ringing out: two bronze rings spreading off the clock face. One-shot. */
@Composable
private fun CTDong(face: Float) {
    val go = remember { Animatable(0f) }
    LaunchedEffect(Unit) { go.animateTo(1f, easeOut(0.6)) }
    PtCanvas(Modifier.size(face.dp)) {
        val g = go.value
        for (i in 0 until 2) {
            val s = 1 + (0.25f + i * 0.15f) * g
            drawCircle(colorHex(Lu.gold).opacity(0.8f * (0.9f - 0.9f * g)), face / 2 * s, Offset(face / 2, face / 2), style = Stroke((5 - i * 2f) * s))
        }
    }
}

/** The clock face: numbers, minute ticks, and the two hands (with grab knobs). */
@Composable
private fun CTFace(model: ClockModel, size: Float, grabbing: CTHandKind?) {
    val time = model.time
    val minuteLocked = model.task.minuteLocked
    val labelsHours = model.d < 3.5
    val fiveMarks = model.d < 7
    val slow = model.stage == ClockModel.Stage.done && model.right == false
    val spec = if (slow) easeInOut<Float>(1.0) else swiftSpring(0.25, 0.8)
    // Each hand turns from its last angle (as SwiftUI animates each rotation).
    val hourDeg by animateFloatAsState(time / 720f * 360, spec, label = "hour")
    val minDeg by animateFloatAsState((time % 60) / 60f * 360, spec, label = "min")
    val measurer = rememberTextMeasurer()
    val r = size / 2
    val rim = fiveMarks && !minuteLocked
    PtCanvas(Modifier.size(size.dp)) {
        val c = Offset(r, r)
        // The dark bezel (wide, with the minute numbers, while learning 5-minute times).
        drawCircle(colorHex(0x4a3a2a), (size + if (rim) 44 else 18) / 2, c)
        if (rim) {
            val st = luFont(13f, Heavy).copy(color = colorHex(0xf8e6b8))
            for (i in 0 until 12) {
                val a = i * 30 * PI / 180
                drawTextPt(measurer, String.format(Locale.US, "%02d", i * 5), st,
                    Offset(r + sin(a).toFloat() * (r + 12), r - cos(a).toFloat() * (r + 12)))
            }
        }
        drawCircle(Brush.radialGradient(0f to colorHex(0xfffaf0), 4f / r to colorHex(0xfffaf0), 1f to colorHex(0xf1e4c8), center = c, radius = r), r, c)
        drawCircle(colorHex(0xc9a46a), r, c, style = Stroke(6f))
        // Minute ticks
        for (i in 0 until 60) {
            val big = i % 5 == 0
            val tw = if (big) 4f else 2f
            val th = if (big) 14f else 8f
            rotate(i * 6f, c) {
                drawRoundRect(colorHex(0x4a3a2a).opacity(if (big) 0.9f else 0.45f), Offset(r - tw / 2, 14f - th / 2), Size(tw, th), CornerRadius(tw / 2))
            }
        }
        // Hour numbers, inside the ticks and inside the minute hand's knob.
        val ns = luSerif(size * if (labelsHours) 0.12f else 0.1f, FontWeight.Black).copy(color = colorHex(0x3a2a1a))
        for (n in 1..12) {
            val a = n * 30 * PI / 180
            val rr = r - size * 0.19f
            drawTextPt(measurer, "$n", ns, Offset(r + sin(a).toFloat() * rr, r - cos(a).toFloat() * rr))
        }
        // Hour hand, minute hand
        ctHand(c, r * 0.5f, 14f, colorHex(0x3a2a1a), colorHex(if (grabbing == CTHandKind.hour) Lu.gold else 0xe0684f), hourDeg, 1f)
        ctHand(c, r * 0.9f, 8f, colorHex(0x2a3a4a), colorHex(if (grabbing == CTHandKind.minute) Lu.gold else 0x4fa6cf), minDeg, if (minuteLocked) 0.85f else 1f)
        drawCircle(colorHex(0xc9a46a), 9f, c)
    }
}

/** A clock hand pointing up from the centre, with a round grab knob at its tip. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.ctHand(c: Offset, length: Float, width: Float, color: Color, knob: Color, deg: Float, alpha: Float) {
    rotate(deg, c) {
        drawRoundRect(color.opacity(alpha), Offset(c.x - width / 2, c.y - length), Size(width, length + width / 2), CornerRadius(width / 2))
        val kc = Offset(c.x, c.y - length + width * 1.2f)
        drawCircle(knob.opacity(alpha), width * 1.2f, kc)
        drawCircle(Color.White.opacity(alpha), width * 1.2f - 1f, kc, style = Stroke(2f))
    }
}

/** Staggered stone courses. */
private fun ctBricks(sz: Size): Path {
    val p = Path()
    val rowH = 22f
    val brickW = 44f
    var y = rowH
    var row = 0
    while (y < sz.height) {
        p.moveTo(0f, y); p.lineTo(sz.width, y)
        var x = if (row % 2 == 0) brickW / 2 else 0f
        while (x < sz.width) { p.moveTo(x, y - rowH); p.lineTo(x, y); x += brickW }
        y += rowH; row += 1
    }
    return p
}

/** − notch · RING THE BELL · + notch (the nudges only once the minute hand turns). */
@Composable
private fun CTControls(model: ClockModel, side: Boolean) {
    if (side) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            CTBell(model, true, Modifier.fillMaxWidth())
            if (!model.task.minuteLocked) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { CTNudge(model, -1); CTNudge(model, 1) }
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!model.task.minuteLocked) CTNudge(model, -1)
            CTBell(model, false, Modifier.weight(1f))
            if (!model.task.minuteLocked) CTNudge(model, 1)
        }
    }
}

@Composable
private fun CTNudge(model: ClockModel, dir: Int) {
    Column(
        Modifier
            .size(62.dp, 60.dp)
            .dropShadow(RoundedCornerShape(16.dp), Color.Black.opacity(0.2f), 4.dp, y = 3.dp)
            .drawBehind {
                val k = density
                drawRoundRect(colorHex(0xfdf3d7), cornerRadius = CornerRadius(16 * k))
                drawRoundRect(colorHex(0xb96b1e), Offset(1.5f * k, 1.5f * k), Size(size.width - 3 * k, size.height - 3 * k), CornerRadius(14.5f * k), style = Stroke(3 * k))
            }
            .tap(if (dir < 0) "Back ${model.task.snap} minutes" else "On ${model.task.snap} minutes", enabled = model.stage == ClockModel.Stage.setting) { model.nudge(dir) }
            .testTag(if (dir < 0) "nudge.minus" else "nudge.plus"),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        LuText(if (dir < 0) "−" else "+", luFont(26f), colorHex(0x3a2708), maxLines = 1)
        LuText("${model.task.snap} min", luFont(13f, Heavy), colorHex(0x3a2708), maxLines = 1)
    }
}

@Composable
private fun CTBell(model: ClockModel, side: Boolean, modifier: Modifier) {
    val on = model.stage == ClockModel.Stage.setting
    // The bell swings on every stroke: out one way, back past the middle, settling.
    val swing = remember { Animatable(0f) }
    LaunchedEffect(model.strike) {
        if (model.strike == 0) return@LaunchedEffect
        swing.animateTo(if (model.strike % 2 == 0) 28f else -28f, easeOut(0.12))
        swing.animateTo(0f, swiftSpring(0.35, 0.35))
    }
    val content: @Composable () -> Unit = {
        LuText("🔔", sysFont(30f), maxLines = 1, modifier = Modifier.graphicsLayer {
            transformOrigin = TransformOrigin(0.5f, 0f); rotationZ = swing.value
        })
        LuText("RING THE BELL", luSerif(if (model.task.minuteLocked) 22f else 18f, FontWeight.Black).tracking(1f), colorHex(0x3a2708),
            maxLines = 1, minimumScaleFactor = 0.7f)
    }
    Box(
        modifier
            .heightIn(min = 60.dp)
            .saturated(if (on) 1f else 0.25f, if (on) 0f else 0.08f)
            .dropShadow(RoundedCornerShape(16.dp), Color.Black.opacity(0.25f), 6.dp, y = 4.dp)
            .drawBehind {
                val k = density
                drawRoundRect(Brush.verticalGradient(listOf(colorHex(Lu.gold), colorHex(Lu.tangerine))), cornerRadius = CornerRadius(16 * k))
                drawRoundRect(colorHex(0xb96b1e), Offset(1.5f * k, 1.5f * k), Size(size.width - 3 * k, size.height - 3 * k), CornerRadius(14.5f * k), style = Stroke(3 * k))
            }
            .tap("Ring the bell", enabled = on) { model.ring() }
            .testTag("bell")
            .padding(horizontal = 6.dp, vertical = if (side) 6.dp else 0.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (side) Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) { content() }
        else Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) { content() }
    }
}

/** The a.m./p.m. switch, with picture cues: breakfast is a.m., bedtime is p.m. */
@Composable
private fun CTHalfSwitch(model: ClockModel, side: Boolean) {
    val items: @Composable (Modifier) -> Unit = { m ->
        for (h in 0 until 2) {
            val on = model.chosenHalf == h
            val k by animateFloatAsState(if (on) 1f else 0.96f, swiftSpring(0.25, 0.7), label = "half")
            Row(
                m
                    .heightIn(min = 50.dp)
                    .graphicsLayer { scaleX = k; scaleY = k }
                    .drawBehind {
                        val d = density
                        val lw = if (on) 3f else 1.5f
                        drawRoundRect(colorHex(if (on) (if (h == 0) 0xffe08a else 0xb9c4f5) else 0xf3ead6), cornerRadius = CornerRadius(14 * d))
                        drawRoundRect(colorHex(if (on) 0xb96b1e else 0xcbbd9d), Offset(lw / 2 * d, lw / 2 * d), Size(size.width - lw * d, size.height - lw * d),
                            CornerRadius((14 - lw / 2) * d), style = Stroke(lw * d))
                    }
                    .tap(if (h == 0) "a.m." else "p.m.", enabled = model.stage == ClockModel.Stage.setting) { model.setHalf(h) }
                    .testTag(if (h == 0) "half.am" else "half.pm"),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
            ) {
                val ink = colorHex(if (on) Lu.inkDark else 0x5a4a3a)
                LuText(if (h == 0) "🥣" else "🛏️", sysFont(24f), maxLines = 1)
                Column {
                    LuText(if (h == 0) "a.m." else "p.m.", luFont(20f), ink, maxLines = 1)
                    LuText(if (h == 0) "before noon" else "after noon", luFont(13f, Heavy), ink.opacity(0.75f), maxLines = 1)
                }
            }
        }
    }
    if (side) Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) { items(Modifier.fillMaxWidth()) }
    else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(Modifier.weight(1f)) }
}

/** Read rounds: the times to pick from, two to a row (one beside the tower on a sideways tablet). */
@Composable
private fun CTChoices(model: ClockModel, side: Boolean) {
    val t = model.task
    val cols = if (side) 1 else 2
    key(model.serial) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (row in t.choices.indices.chunked(cols)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (i in row) {
                        val p = model.picked
                        val state = if (p == null) MarketChoiceState.open else if (i == t.answer) MarketChoiceState.right
                        else if (i == p) MarketChoiceState.wrong else MarketChoiceState.faded
                        Box(Modifier.weight(1f).testTag("choice.$i")) {
                            MarketChoiceButton(t.choices[i], state, if (t.choices.size > 2) 58f else 68f) { model.pick(i) }
                        }
                    }
                    if (row.size < cols) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}
