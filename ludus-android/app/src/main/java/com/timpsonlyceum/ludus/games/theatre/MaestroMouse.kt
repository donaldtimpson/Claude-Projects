package com.timpsonlyceum.ludus.games.theatre

import com.timpsonlyceum.ludus.core.LudusDice
import com.timpsonlyceum.ludus.core.dicePick
import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.rotateRad
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timpsonlyceum.ludus.core.AnswerVerdict
import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.core.Haptics
import com.timpsonlyceum.ludus.core.Heavy
import com.timpsonlyceum.ludus.core.LibraryVoice
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.LudusMixer
import com.timpsonlyceum.ludus.core.LudusMotion
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.core.PtCanvas
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.SfxKind
import com.timpsonlyceum.ludus.core.ToneEvent
import com.timpsonlyceum.ludus.core.ToneSynth
import com.timpsonlyceum.ludus.core.ToneVoice
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.drawSymbolIn
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.easeIn
import com.timpsonlyceum.ludus.core.easeInOut
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.rememberGameTime
import com.timpsonlyceum.ludus.core.rounded
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.HUDSpace
import com.timpsonlyceum.ludus.kit.feelAnchor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

// MARK: - Maestro Mouse (Theatre · Music) — conduct the band, live (MaestroMouseView.swift)
//
// The animal band plays on and on under the lamplit band shell, and YOU hold the baton:
//   • TAP the beat anywhere on the podium — the band plays at the speed you tap;
//   • the HEIGHT of your finger is how loud they play — baton up high = loud, down low = soft.
// A score scrolls past the gold "now" line at the band's own speed, with markings on it. Each marked
// stretch is judged on what the BAND actually played (its tempo and loudness on every beat). The
// audience reacts as it plays. A missed stretch names the marking, says what went wrong and lights
// the right zone on the podium and the speed bar.
//
// Continuous ladder (all off `d`; every kind fades in over ~1.5 and stays as review):
//   1 pictures 🦁 🐭 🐇 🐢 · 2.2 picture swells · 3.2 f p Allegro Adagio · 4.4 cresc. dim. rit. ·
//   5.6 Andante mf fermata · 6.8 ff pp Presto accel. (five zones; two markings at once) ·
//   6.5+ one-bar stretches · 7.6+ markings LAST until replaced; labels fade by 8.8.

// MARK: Markings

private enum class MMMark {
    lion, mouse, rabbit, turtle, grow, shrink,
    forte, piano, allegro, adagio,
    cresc, dim, rit,
    andante, mf, fermata,
    ff, pp, presto, accel;

    val isTempo: Boolean get() = this in listOf(rabbit, turtle, allegro, adagio, rit, andante, presto, accel)
    val isPicture: Boolean get() = this in listOf(lion, mouse, rabbit, turtle, grow, shrink)
    /** A gradual change (swell or tempo change) rather than a level to hold. */
    val isChange: Boolean get() = this in listOf(grow, shrink, cresc, dim, rit, accel)

    /** Where on the ladder it first appears. */
    val intro: Double
        get() = when (this) {
            lion, mouse, rabbit, turtle -> 1.0
            grow, shrink -> 2.2
            forte, piano, allegro, adagio -> 3.2
            cresc, dim, rit -> 4.4
            andante, mf, fermata -> 5.6
            ff, pp, presto, accel -> 6.8
        }

    /** What's printed on the score. */
    val label: String
        get() = when (this) {
            lion -> "🦁"; mouse -> "🐭"; rabbit -> "🐇"; turtle -> "🐢"
            grow, shrink -> ""
            forte -> "f"; piano -> "p"; allegro -> "Allegro"; adagio -> "Adagio"
            cresc -> "cresc."; dim -> "dim."; rit -> "rit."
            andante -> "Andante"; mf -> "mf"; fermata -> ""
            ff -> "ff"; pp -> "pp"; presto -> "Presto"; accel -> "accel."
        }

    /** The meaning, printed small under a new marking. */
    val gloss: String
        get() = when (this) {
            lion -> "loud"; mouse -> "soft"; rabbit -> "fast"; turtle -> "slow"
            grow -> "getting louder"; shrink -> "getting softer"
            forte -> "forte · loud"; piano -> "piano · soft"; allegro -> "fast"; adagio -> "slow"
            cresc -> "crescendo · getting louder"; dim -> "diminuendo · getting softer"; rit -> "ritardando · slowing down"
            andante -> "walking pace"; mf -> "mezzo-forte · medium loud"; fermata -> "fermata · hold"
            ff -> "fortissimo · very loud"; pp -> "pianissimo · very soft"; presto -> "very fast"; accel -> "accelerando · speeding up"
        }

    /** The lesson after a miss: what the marking means and what the baton should do. */
    val lesson: String
        get() = when (this) {
            lion -> "🦁 means LOUD — hold the baton up HIGH"
            mouse -> "🐭 means soft — keep the baton down LOW"
            rabbit -> "🐇 means FAST — tap quickly, hop hop hop!"
            turtle -> "🐢 means slow — tap s-l-o-w-l-y"
            grow -> "Small to BIG: getting louder — slide the baton UP"
            shrink -> "Big to small: getting softer — slide the baton DOWN"
            forte -> "f = forte = loud — baton HIGH"
            piano -> "p = piano = soft — baton LOW"
            allegro -> "Allegro = fast — tap quickly"
            adagio -> "Adagio = slow — tap slowly"
            cresc -> "cresc. = crescendo = getting louder — slide UP"
            dim -> "dim. = diminuendo = getting softer — slide DOWN"
            rit -> "rit. = ritardando = slowing down — tap slower and slower"
            andante -> "Andante = walking pace — tap like steady steps"
            mf -> "mf = mezzo-forte = medium loud — baton in the MIDDLE"
            fermata -> "Fermata = HOLD that note — wait, then tap on"
            ff -> "ff = fortissimo = very loud — baton at the TOP"
            pp -> "pp = pianissimo = very soft — baton at the BOTTOM"
            presto -> "Presto = very fast — tap as quick as you can"
            accel -> "accel. = accelerando = speeding up — tap faster and faster"
        }

    /** The lesson said aloud after a miss (pre-readers). */
    val spokenLesson: String
        get() = when (this) {
            lion -> "The lion means loud. Hold the baton up high!"
            mouse -> "The mouse means soft. Keep the baton down low."
            rabbit -> "The rabbit means fast. Tap quickly!"
            turtle -> "The turtle means slow. Tap slowly."
            grow -> "Getting louder. Slide the baton up!"
            shrink -> "Getting softer. Slide the baton down."
            else -> ""
        }

    /** Said aloud as the picture reaches the band (pre-readers). */
    val spoken: String
        get() = when (this) {
            lion -> "Lion! Loud!"
            mouse -> "Mouse. Soft."
            rabbit -> "Rabbit! Fast!"
            turtle -> "Turtle. Slow."
            grow -> "Getting louder!"
            shrink -> "Getting softer."
            else -> ""
        }
}

/** How finely the podium and the speed bar are divided. */
private enum class MMDynScheme { coarse, mid, fine }
private enum class MMTempoScheme { coarse, mid, fine }

private typealias MMRange = ClosedFloatingPointRange<Double>

private fun MMRange.overlaps(o: MMRange): Boolean = start <= o.endInclusive && o.start <= endInclusive

/** The zone (baton height 0…1) a dynamic marking asks for. */
private fun mmDynZone(m: MMMark, s: MMDynScheme, tol: Double): MMRange? = when (m) {
    MMMark.lion -> 0.58..1.0
    MMMark.mouse -> 0.0..0.42
    MMMark.forte -> when (s) {
        MMDynScheme.coarse -> 0.58..1.0
        MMDynScheme.mid -> (0.6 - tol)..1.0
        MMDynScheme.fine -> (0.6 - tol)..(0.8 + tol)
    }
    MMMark.piano -> when (s) {
        MMDynScheme.coarse -> 0.0..0.42
        MMDynScheme.mid -> 0.0..(0.4 + tol)
        MMDynScheme.fine -> (0.2 - tol)..(0.4 + tol)
    }
    MMMark.mf -> (0.4 - tol)..(0.6 + tol)
    MMMark.ff -> (0.8 - tol)..1.0
    MMMark.pp -> 0.0..(0.2 + tol)
    else -> null
}

/** The zone (beats per minute) a tempo marking asks for. */
private fun mmTempoZone(m: MMMark, s: MMTempoScheme, tol: Double): MMRange? = when (m) {
    MMMark.rabbit -> 110.0..230.0
    MMMark.turtle -> 40.0..90.0
    MMMark.adagio -> if (s == MMTempoScheme.coarse) 40.0..90.0 else 40.0..(80 + tol)
    MMMark.allegro -> when (s) {
        MMTempoScheme.coarse -> 110.0..230.0
        MMTempoScheme.mid -> (116 - tol)..230.0
        MMTempoScheme.fine -> (116 - tol)..(164 + tol)
    }
    MMMark.andante -> (80 - tol)..(112 + tol)
    MMMark.presto -> (168 - tol)..230.0
    else -> null
}

private sealed class MMRule {
    data class level(val z: MMRange) : MMRule()        // baton height held in a zone
    data class bpm(val z: MMRange) : MMRule()          // band tempo held in a zone
    data class swell(val up: Boolean) : MMRule()       // baton slides up (crescendo) / down
    data class tempoChange(val faster: Boolean) : MMRule()   // accelerando / ritardando
    data object hold : MMRule()                        // fermata
}

private data class MMReq(val mark: MMMark, val rule: MMRule, val persisted: Boolean = false, val grace: Int = 1)

private enum class MMResult { great, good, missed }

/** One stretch of the score: its markings and what they ask of the band. */
private data class MMSection(
    val id: Int,
    val start: Int,                        // global beat
    val beats: Int,
    val marks: List<MMMark>,
    val reqs: List<MMReq>,
    val help: Boolean,
    val need: Double = 0.6,                // fraction of judged beats that must be in the zone
    val result: MMResult? = null,
) {
    val end: Int get() = start + beats
    val fermataBeat: Int? get() = if (MMMark.fermata in marks) end - 1 else null
}

/** What the band played on one beat. */
private data class MMSample(val bpm: Double, val h: Double)

// MARK: Judging (pure, so the self-check can brute-test it)

private class MMVerdict(var pass: Boolean, var quality: Double, var failing: MMReq?, var diag: String?)

private fun mmJudge(s: MMSection, samples: List<MMSample>, holdGap: Double?, beatLen: Double): MMVerdict {
    val v = MMVerdict(true, 1.0, null, null)
    fun fail(r: MMReq, q: Double, diag: String?) {
        v.quality = min(v.quality, q)
        if (v.pass) { v.pass = false; v.failing = r; v.diag = diag }
    }
    fun mean(xs: List<Double>): Double = if (xs.isEmpty()) 0.0 else xs.sum() / xs.size
    for (r in s.reqs) {
        when (val rule = r.rule) {
            is MMRule.level, is MMRule.bpm -> {
                val isBpm = rule is MMRule.bpm
                val z = if (rule is MMRule.bpm) rule.z else (rule as MMRule.level).z
                val judged = samples.drop(min(r.grace, max(0, samples.size - 1))).map { if (isBpm) it.bpm else it.h }
                if (judged.isEmpty()) continue
                val frac = judged.count { it in z }.toDouble() / judged.size
                if (frac >= s.need) v.quality = min(v.quality, frac) else fail(r, frac, mmDiag(judged, z, isBpm))
            }
            is MMRule.swell -> {
                if (samples.size < 4) continue
                val a = mean(samples.take(2).map { it.h })
                val b = mean(samples.takeLast(2).map { it.h })
                val delta = if (rule.up) b - a else a - b
                if (delta >= 0.2) v.quality = min(v.quality, min(1.0, 0.6 + delta))
                else fail(r, max(0.0, delta), if (rule.up) "It didn't get louder" else "It didn't get softer")
            }
            is MMRule.tempoChange -> {
                if (samples.size < 4) continue
                val a = mean(samples.take(2).map { it.bpm })
                val b = mean(samples.takeLast(2).map { it.bpm })
                val ok = if (rule.faster) b >= a * 1.15 else b <= a * 0.87
                val ratio = if (rule.faster) b / max(1.0, a) else a / max(1.0, b)
                if (ok) v.quality = min(v.quality, min(1.0, 0.5 + (ratio - 1) * 1.5))
                else fail(r, 0.3, if (rule.faster) "It didn't speed up" else "It didn't slow down")
            }
            MMRule.hold -> {
                val g = holdGap ?: 99.0
                if (g >= 1.7 * beatLen) v.quality = min(v.quality, 1.0) else fail(r, 0.2, "Too short")
            }
        }
    }
    return v
}

/** Why a held level was missed: where most of the off beats fell, or "keep it steady". */
private fun mmDiag(xs: List<Double>, z: MMRange, isBpm: Boolean): String {
    val above = xs.count { it > z.endInclusive }
    val below = xs.count { it < z.start }
    if (above > 0 && below > 0 && max(above, below) < 2 * min(above, below)) return "Keep it steady"
    if (above >= below) return if (isBpm) "Too fast" else "Too loud"
    return if (isBpm) "Too slow" else "Too soft"
}

// MARK: The composer — writes the score a stretch at a time, off `d`

private class MMComposer {
    var nextId = 0
    var nextStart = 0
    var activeTempo: MMMark? = null              // the last level marking of each kind (still in force)
    var activeDyn: MMMark? = null
    var activeTempoZone: MMRange? = null
    var activeDynZone: MMRange? = null
    var lastDimTempo = false
    var lastMarks: List<MMMark> = emptyList()
    var lastWasFermata = false
    val boost = HashMap<MMMark, Int>()           // help returns for the next N times after a miss

    /** The warm-up: one bar with no marking, so the band gets going. */
    fun warmUp(d: Double): MMSection {
        val s = MMSection(nextId, nextStart, if (d < 2) 8 else 4, emptyList(), emptyList(), false)
        nextId += 1; nextStart += s.beats
        return s
    }

    fun next(m: ArcadeModel): List<MMSection> {
        val d = m.d
        val kind = m.tier(listOf(1.0, 2.2, 3.2, 4.4, 5.6, 6.8))
        val pools = listOf(listOf(MMMark.lion, MMMark.mouse, MMMark.rabbit, MMMark.turtle), listOf(MMMark.grow, MMMark.shrink),
            listOf(MMMark.forte, MMMark.piano, MMMark.allegro, MMMark.adagio), listOf(MMMark.cresc, MMMark.dim, MMMark.rit),
            listOf(MMMark.andante, MMMark.mf, MMMark.fermata), listOf(MMMark.ff, MMMark.pp, MMMark.presto, MMMark.accel))
        var pool = pools[kind]
        // Lean toward switching between speed and loudness (pictures), so both get practised.
        if (kind == 0) {
            val wantTempo = if (LudusDice.unit() < 0.65) !lastDimTempo else lastDimTempo
            pool = pool.filter { it.isTempo == wantTempo }
        }
        if (lastWasFermata) pool = pool.filter { it != MMMark.fermata }
        if (pool.isEmpty()) pool = listOf(MMMark.forte, MMMark.piano)
        var mark = pool.dicePick()!!
        for (i in 0 until 8) { if (!repeatsActive(mark, d)) break; mark = pool.dicePick()!! }

        val out = ArrayList<MMSection>()
        // A swell needs somewhere to go: louder only from soft, softer only from loud. Same for tempo.
        prerequisite(mark, d)?.let { out.add(section(listOf(it), m)) }
        val marks = mutableListOf(mark)
        // Two markings at once (one of each kind) once the five-zone marks are in.
        if (!mark.isChange && mark != MMMark.fermata && m.chance(0.5, from = 6.8, to = 8.5)) {
            val other = availableLevelMarks(d).filter { it.isTempo != mark.isTempo && !it.isPicture }
            other.filter { !repeatsActive(it, d) }.dicePick()?.let { marks.add(it) }
        }
        out.add(section(marks, m))
        return out
    }

    private fun availableLevelMarks(d: Double): List<MMMark> = MMMark.entries.filter { !it.isChange && it != MMMark.fermata && it.intro <= d + 0.0001 }

    /** Would this marking ask for the zone the band is already in (a free pass)? */
    private fun repeatsActive(mark: MMMark, d: Double): Boolean {
        if (mark in lastMarks) return true
        val dz = dynZone(mark, d)
        val ad = activeDynZone
        if (dz != null && ad != null && dz.overlaps(ad) && abs(dz.start - ad.start) < 0.15) return true
        val tz = tempoZone(mark, d)
        val at = activeTempoZone
        if (tz != null && at != null && abs(tz.start - at.start) < 15) return true
        return false
    }

    private fun prerequisite(mark: MMMark, d: Double): MMMark? {
        val soft = if (d >= 3.2) MMMark.piano else MMMark.mouse
        val loud = if (d >= 3.2) MMMark.forte else MMMark.lion
        return when (mark) {
            MMMark.grow, MMMark.cresc -> if (activeDynZone?.let { it.endInclusive <= 0.5 } == true) null else (if (mark == MMMark.grow) MMMark.mouse else soft)
            MMMark.shrink, MMMark.dim -> if (activeDynZone?.let { it.start >= 0.5 } == true) null else (if (mark == MMMark.shrink) MMMark.lion else loud)
            MMMark.rit -> if (activeTempoZone?.let { it.start >= 78 } == true) null else MMMark.allegro
            MMMark.accel -> if (activeTempoZone?.let { it.endInclusive <= 113 } == true) null else MMMark.adagio
            else -> null
        }
    }

    fun dynScheme(d: Double): MMDynScheme = if (d >= 6.8) MMDynScheme.fine else (if (d >= 5.6) MMDynScheme.mid else MMDynScheme.coarse)
    fun tempoScheme(d: Double): MMTempoScheme = if (d >= 6.8) MMTempoScheme.fine else (if (d >= 5.6) MMTempoScheme.mid else MMTempoScheme.coarse)
    fun tol(d: Double): Double = max(0.02, min(0.05, 0.05 - (d - 1) * 0.004))
    fun tempoTol(d: Double): Double = max(2.0, min(6.0, 6 - (d - 1) * 0.5))
    fun dynZone(m: MMMark, d: Double): MMRange? = mmDynZone(m, dynScheme(d), tol(d))
    fun tempoZone(m: MMMark, d: Double): MMRange? = mmTempoZone(m, tempoScheme(d), tempoTol(d))

    private fun section(marks: List<MMMark>, m: ArcadeModel): MMSection {
        val d = m.d
        val fermata = MMMark.fermata in marks
        val change = marks.any { it.isChange }
        val beats = if (fermata || (!change && m.chance(0.65, from = 6.5, to = 9.0))) 4 else 8
        val reqs = ArrayList<MMReq>()
        val young = d < 3
        for (mk in marks) {
            dynZone(mk, d)?.let { reqs.add(MMReq(mk, MMRule.level(it), grace = if (beats == 8) (if (young) 2 else 1) else 1)) }
            tempoZone(mk, d)?.let { reqs.add(MMReq(mk, MMRule.bpm(it), grace = if (beats == 8) (if (young) 3 else 2) else 2)) }
            when (mk) {
                MMMark.grow, MMMark.cresc -> reqs.add(MMReq(mk, MMRule.swell(true)))
                MMMark.shrink, MMMark.dim -> reqs.add(MMReq(mk, MMRule.swell(false)))
                MMMark.rit -> reqs.add(MMReq(mk, MMRule.tempoChange(false)))
                MMMark.accel -> reqs.add(MMReq(mk, MMRule.tempoChange(true)))
                MMMark.fermata -> reqs.add(MMReq(mk, MMRule.hold))
                else -> {}
            }
        }
        // Markings last until replaced: from ~7.6 the older one is judged too (no new sign printed).
        if (m.chance(1.0, from = 7.6, to = 8.8) && !fermata) {
            val at = activeTempo
            val atz = activeTempoZone
            if (marks.none { it.isTempo } && at != null && atz != null) reqs.add(MMReq(at, MMRule.bpm(atz), persisted = true, grace = 0))
            val ad = activeDyn
            val adz = activeDynZone
            if (marks.none { !it.isTempo } && ad != null && adz != null) reqs.add(MMReq(ad, MMRule.level(adz), persisted = true, grace = 0))
        }
        // Help (glow + gloss) while a marking is new, and again after a miss on it.
        var help = false
        for (mk in marks) {
            val age = d - mk.intro
            val p = if (age < 1.6) 1.0 else max(0.0, 1 - (age - 1.6) / 1.4)
            if (LudusDice.unit() < p) help = true
            val b = boost[mk]
            if (b != null && b > 0) { help = true; boost[mk] = b - 1 }
        }
        val s = MMSection(nextId, nextStart, beats, marks, reqs, help, need = max(0.6, min(0.75, 0.6 + (d - 1) * 0.02)))
        nextId += 1; nextStart += beats
        // What stays in force afterwards.
        for (mk in marks) {
            if (mk.isTempo) {
                if (mk.isChange) { activeTempo = null; activeTempoZone = null } else { activeTempo = mk; activeTempoZone = tempoZone(mk, d) }
            } else if (mk != MMMark.fermata) {
                if (mk.isChange) { activeDyn = null; activeDynZone = null } else { activeDyn = mk; activeDynZone = dynZone(mk, d) }
            }
        }
        marks.firstOrNull()?.let { f -> if (f != MMMark.fermata) lastDimTempo = f.isTempo }
        lastMarks = marks
        lastWasFermata = fermata
        return s
    }
}

// MARK: The band's tunes (C major, in the band's loop)

private class MMNote(val at: Double, val len: Double, val midi: Int)
private class MMTune(val name: String, seq: List<Pair<Int, Double>>, val chords: List<Int>) {
    val notes: List<MMNote>
    val beats: Int
    init {
        var t = 0.0
        val ns = ArrayList<MMNote>()
        for ((m, l) in seq) { ns.add(MMNote(t, l, m)); t += l }
        notes = ns; beats = t.rounded().toInt()
    }
}

private fun q(vararg p: Pair<Int, Number>): List<Pair<Int, Double>> = p.map { it.first to it.second.toDouble() }

// C5 = 72, D5 74, E5 76, F5 77, G5 79, A5 81; G4 = 67.
private val mmTunes = listOf(
    MMTune("Twinkle, Twinkle, Little Star",
        q(72 to 1, 72 to 1, 79 to 1, 79 to 1, 81 to 1, 81 to 1, 79 to 2, 77 to 1, 77 to 1, 76 to 1, 76 to 1, 74 to 1, 74 to 1, 72 to 2),
        listOf(0, 0, 5, 0, 5, 0, 7, 0)),
    MMTune("Ode to Joy",
        q(76 to 1, 76 to 1, 77 to 1, 79 to 1, 79 to 1, 77 to 1, 76 to 1, 74 to 1,
            72 to 1, 72 to 1, 74 to 1, 76 to 1, 76 to 1.5, 74 to 0.5, 74 to 2,
            76 to 1, 76 to 1, 77 to 1, 79 to 1, 79 to 1, 77 to 1, 76 to 1, 74 to 1,
            72 to 1, 72 to 1, 74 to 1, 76 to 1, 74 to 1.5, 72 to 0.5, 72 to 2),
        listOf(0, 0, 7, 7, 0, 0, 7, 7, 0, 0, 7, 7, 0, 0, 7, 0)),
    MMTune("Frère Jacques",
        q(72 to 1, 74 to 1, 76 to 1, 72 to 1, 72 to 1, 74 to 1, 76 to 1, 72 to 1,
            76 to 1, 77 to 1, 79 to 2, 76 to 1, 77 to 1, 79 to 2,
            79 to 0.5, 81 to 0.5, 79 to 0.5, 77 to 0.5, 76 to 1, 72 to 1,
            79 to 0.5, 81 to 0.5, 79 to 0.5, 77 to 0.5, 76 to 1, 72 to 1,
            72 to 1, 67 to 1, 72 to 2, 72 to 1, 67 to 1, 72 to 2),
        List(16) { 0 }),
)

private fun mmTriad(root: Int): List<Int> = when (root) {
    5 -> listOf(60, 65, 69)      // F/C
    7 -> listOf(59, 62, 67)      // G/B
    else -> listOf(60, 64, 67)   // C
}

private fun mmBass(root: Int): Int = mapOf(0 to 48, 5 to 41, 7 to 43)[root] ?: 48

/** Baton height → how hard the band plays (about 22 dB from bottom to top). */
private fun mmVel(h: Double): Float = (0.07 * (1 / 0.07).pow(max(0.0, min(1.0, h)))).toFloat()

// MARK: Model

private enum class MMMood { idle, dance, tooLoud, tooSoft, tooFast, tooSlow, hush }

private data class MMBeat(val b: Int, val t: Double, val len: Double, val h: Double)

private data class MMGlow(val dyn: Pair<MMRange, MMMark>?, val tempo: Pair<MMRange, MMMark>?, val swell: Boolean?, val change: Boolean?)

private class MaestroModel : ArcadeModel(GameID.maestroMouse.rawValue) {
    var sections by mutableStateOf(listOf<MMSection>())
    var waiting by mutableStateOf(true)            // the band waits for the first tap
    var holding by mutableStateOf(false)           // a fermata is being held
    var lesson by mutableStateOf<String?>(null)
    var lessonMark by mutableStateOf<MMMark?>(null)
    var mood by mutableStateOf(MMMood.idle)
    var ovation by mutableIntStateOf(0)
    var roses by mutableIntStateOf(0)              // a great stretch: roses thrown onto the bandstand
    var bandAnchor: Offset? = null                 // the band's middle (shell coordinates)
    var nowMarks by mutableStateOf(listOf<MMMark>())   // the marking(s) the band is playing now
    var nowHelp by mutableStateOf(false)
    var height by mutableDoubleStateOf(0.5)        // the baton (0 = bottom … 1 = top)

    // Timing, on the Main.gameNow() clock (read every frame by the scene; not state).
    var beatClock: List<MMBeat> = emptyList(); private set
    var beatLen = 0.6; private set                 // 100 bpm until the conductor says otherwise
    var holdStart = 0.0; private set
    var tumbleAt = -10.0; private set
    var flickAt = -10.0; private set
    private var nextBeat = 0
    private var nextBeatTime = 0.0
    private var lastTap: Double? = null
    private var lastInterval: Double? = null
    private val gaps = ArrayList<Double>()         // the last few tap gaps (tempo = their median)
    private val samples = HashMap<Int, MMSample>()
    private var composer = MMComposer()
    private val tuneSegs = ArrayList<Pair<Int, Int>>().apply { add(0 to 0) }
    private var token = 0
    private val spokenOnce = HashSet<MMMark>()
    private var relight: Pair<MMReq, Double>? = null

    /** About 75 s a level for a child: 12 at I, then 15. */
    override fun perLevel(level: Int): Int = if (level == 1) 12 else 15

    override fun onBegin() {
        token += 1
        ToneSynth.shared.silence()
        composer = MMComposer()
        composer.nextStart = 0
        nextBeat = 0; lastTap = null; lastInterval = null; gaps.clear()
        relight = null; nowMarks = emptyList()
        sections = listOf(composer.warmUp(d))
        fillScore()
        tuneSegs.clear(); tuneSegs.add(0 to (startLevel - 1) % mmTunes.size)
        beatClock = emptyList(); samples.clear()
        beatLen = 0.6; height = 0.5
        waiting = true; holding = false; lesson = null; lessonMark = null; mood = MMMood.idle
        botIntent.clear(); botBase.clear()
        if (d < 3.2) LibraryVoice.say("Tap, tap, tap, to start the band!")
        val tok = token
        // The band's clock: 90 times a second while this run plays (Swift's Timer).
        fun loop() {
            Main.after(1.0 / 90) {
                if (token != tok) return@after
                tick()
                if (token == tok) loop()
            }
        }
        loop()
    }

    override fun onLevelUp() {
        // A new tune from the next loop boundary that's safely off the visible score.
        val seg = tuneSegs.last()
        val len = mmTunes[seg.second].beats
        var at = seg.first
        while (at < nextBeat + 10) at += len
        tuneSegs.add(at to (seg.second + 1) % mmTunes.size)
    }

    fun stopBand() { token += 1 }

    // MARK: Score lookup

    fun section(b: Int): MMSection? = sections.lastOrNull { it.start <= b && b < it.end }
    private fun sectionIndex(b: Int): Int? = sections.indexOfLast { it.start <= b && b < it.end }.takeIf { it >= 0 }

    fun tune(b: Int): Pair<MMTune, Int> {
        val seg = tuneSegs.lastOrNull { it.first <= b } ?: tuneSegs[0]
        val t = mmTunes[seg.second]
        return t to (((b - seg.first) % t.beats + t.beats) % t.beats)
    }

    private fun fillScore() {
        val list = sections.toMutableList()
        while ((list.lastOrNull()?.end ?: 0) < nextBeat + 28) list += composer.next(this)
        list.removeAll { it.end < nextBeat - 14 }
        if (list != sections) sections = list
        if (samples.size > 64) samples.keys.removeAll { it < nextBeat - 32 }
    }

    /** Where the band is, in beats (fractional), at clock time `now`. */
    fun position(now: Double): Double {
        val last = beatClock.lastOrNull { it.t <= now } ?: return if (waiting) -0.6 else nextBeat - 0.6
        val cap = if (last.b == holdBeat) 0.6 else 0.999
        return last.b + min(cap, (now - last.t) / last.len)
    }

    private val holdBeat: Int? get() = if (holding) beatClock.lastOrNull()?.b else null

    /** The baton level the band is playing at right now (for the dancers' bounce). */
    fun playedLevel(now: Double): Double = beatClock.lastOrNull { it.t <= now }?.h ?: height
    val bpm: Double get() = 60 / beatLen

    // MARK: The conductor

    fun setBaton(h: Double) {
        val v = max(0.0, min(1.0, h))
        if (v != height) height = v
    }

    /** Finger down on the podium: a beat (and a baton height). */
    fun touchDown(h: Double, t: Double = Main.gameNow()) {
        if (phase != Phase.playing) return
        setBaton(h)
        flickAt = t
        Haptics.tap(0.35 + 0.4 * h)
        if (waiting) {
            waiting = false
            lastTap = t
            nextBeatTime = t + 0.08
            return
        }
        if (holding) {
            if (t < holdStart + 0.15) return          // that was the tap for the held beat itself
            lastTap = t; lastInterval = null; gaps.clear()
            resolveHold(t - holdStart, t + beatLen)
            return
        }
        val last = lastTap
        if (last != null) {
            val iv = t - last
            if (iv < 0.24) return                       // a bounce, not a beat
            if (iv <= 1.6) {
                // The median of the last three gaps, so one hesitant tap doesn't jerk the band.
                gaps.add(iv)
                if (gaps.size > 3) gaps.removeAt(0)
                val sorted = gaps.sorted()
                val l = if (sorted.size == 2) (sorted[0] + sorted[1]) / 2 else sorted[sorted.size / 2]
                beatLen = max(0.27, min(1.5, l))
                lastInterval = iv
            } else {
                lastInterval = null; gaps.clear()       // a long pause: just pick up from here
            }
        }
        lastTap = t
        // The band plays its next beat one beat after the tap (so a steady tapper is in time).
        val lastT = beatClock.lastOrNull()?.t ?: t
        nextBeatTime = max(t + beatLen, lastT + 0.55 * beatLen)
    }

    // MARK: The band

    private fun tick() {
        if (phase != Phase.playing) { stopBand(); return }
        val now = Main.gameNow()
        botTick(now)
        if (waiting) return
        if (holding) {
            if (now > holdStart + max(3.2, 3.5 * beatLen)) resolveHold(99.0, now + 0.12)
            return
        }
        var n = 0
        while (!holding && nextBeatTime - now < 0.16 && n < 3) { scheduleBeat(now); n += 1 }
    }

    /** The output latency (what iOS reads from AVAudioSession): when a frame written now is heard. */
    private fun outputLatency(): Double = max(0.0, LudusMixer.timeOf(LudusMixer.writeHead) - Main.now())

    private fun scheduleBeat(now: Double) {
        val b = nextBeat
        fillScore()
        // Entering a new stretch: judge the one that just ended.
        val i = sectionIndex(b)
        if (i != null && sections[i].start == b && i > 0 && sections[i - 1].result == null && sections[i - 1].fermataBeat == null &&
            sections[i - 1].reqs.isNotEmpty()) {
            judge(i - 1, null, nextBeatTime)
        }
        val l = beatLen
        val h = height
        val v = mmVel(h)
        val sec = section(b)
        val isHold = sec?.fermataBeat == b
        val (tune, tb) = tune(b)
        val ev = ArrayList<ToneEvent>()
        for (note in tune.notes) {
            if (note.at >= tb - 0.001 && note.at < tb + 1 - 0.001) {
                ev.add(ToneEvent(at = (note.at - tb) * l, midi = note.midi, vel = v * 0.9f, dur = if (isHold) 2.4 else min(note.len * l * 0.92, 1.1)))
            }
        }
        val root = tune.chords[(tb / 2) % tune.chords.size]
        if (isHold) {
            ev += mmTriad(root).map { ToneEvent(midi = it, vel = v * 0.4f, dur = 2.4) }
            ev.add(ToneEvent(midi = mmBass(root), vel = v * 0.7f, dur = 2.4))
            ev.add(ToneEvent(midi = mmTriad(root)[0] + 24, vel = v * 0.35f, dur = 2.0, voice = ToneVoice.chime))
            ev.add(ToneEvent(midi = 0, vel = v * 0.6f, dur = 0.3, voice = ToneVoice.drum))
        } else if (tb % 2 == 0) {
            ev.add(ToneEvent(midi = mmBass(root), vel = v * 0.7f, dur = min(1.8 * l, 0.9)))
            ev.add(ToneEvent(midi = 0, vel = v * 0.6f, dur = 0.3, voice = ToneVoice.drum))
        } else {
            ev += mmTriad(root).map { ToneEvent(midi = it, vel = v * 0.32f, dur = min(0.5 * l, 0.3)) }
            ev.add(ToneEvent(midi = 81, vel = v * 0.35f, dur = 0.06, voice = ToneVoice.block))
        }
        // Aim so the beat reaches the SPEAKER at nextBeatTime (playTimed reports when it does).
        val lat = outputLatency()
        val tAud = ToneSynth.shared.playTimed(ev, lead = max(0.005, nextBeatTime - lat - now))
        samples[b] = MMSample(60 / l, h)
        // A capture can hold the band on an exact beat (LUDUS_FREEZE="[Maestro] beat=40.").
        if (LudusDebug.isDebug) LudusDebug.freezePoint("[Maestro] beat=$b.", tAud)
        beatClock = (beatClock + MMBeat(b, tAud, l, h)).takeLast(12)
        nextBeat = b + 1
        if (isHold) {
            holding = true
            holdStart = tAud
            nextBeatTime = Double.POSITIVE_INFINITY
        } else {
            nextBeatTime = tAud + l
        }
        val tok = token
        // Pre-readers hear each picture as it arrives.
        val up = section(b + 2)
        val mk = up?.marks?.firstOrNull()
        if (up != null && up.start == b + 2 && mk != null && mk.spoken.isNotEmpty() && (d < 2.4 || mk !in spokenOnce) && d < 3.4) {
            spokenOnce.add(mk)
            Main.after(max(0.0, tAud - now)) { if (phase == Phase.playing && token == tok) LibraryVoice.say(mk.spoken) }
        }
        // The audience reacts on the beat itself.
        val m = moodFor(sec, b, samples[b]!!)
        Main.after(max(0.0, tAud - now)) {
            if (phase != Phase.playing || token != tok) return@after
            if (mood != m) mood = m
            val marks = sec?.marks ?: emptyList()
            val help = sec?.help ?: false
            if (nowMarks != marks || nowHelp != help) { nowMarks = marks; nowHelp = help }
        }
    }

    private fun moodFor(s: MMSection?, b: Int, sample: MMSample): MMMood {
        if (s == null || s.reqs.isEmpty()) return MMMood.idle
        if (s.fermataBeat == b) return MMMood.hush
        val k = b - s.start
        var judged = false
        for (r in s.reqs) {
            when (val rule = r.rule) {
                is MMRule.level -> if (k >= r.grace) {
                    judged = true
                    if (sample.h > rule.z.endInclusive) return MMMood.tooLoud
                    if (sample.h < rule.z.start) return MMMood.tooSoft
                }
                is MMRule.bpm -> if (k >= r.grace) {
                    judged = true
                    if (sample.bpm > rule.z.endInclusive) return MMMood.tooFast
                    if (sample.bpm < rule.z.start) return MMMood.tooSlow
                }
                is MMRule.swell, is MMRule.tempoChange -> judged = true
                MMRule.hold -> {}
            }
        }
        return if (judged) MMMood.dance else (if (mood == MMMood.dance) MMMood.dance else MMMood.idle)
    }

    private fun resolveHold(gap: Double, resume: Double) {
        holding = false
        nextBeatTime = resume
        val i = sections.indexOfLast { it.fermataBeat != null && it.result == null && it.start < nextBeat }
        if (i >= 0) judge(i, gap, Main.gameNow())
    }

    private fun judge(i: Int, holdGap: Double?, t: Double) {
        val s = sections[i]
        if (s.result != null) return
        val ss = (s.start until s.end).mapNotNull { samples[it] }
        val v = mmJudge(s, ss, holdGap, beatLen)
        val list = sections.toMutableList()
        list[i] = s.copy(result = if (v.pass) (if (v.quality >= 0.9) MMResult.great else MMResult.good) else MMResult.missed)
        val failing = v.failing
        if (!v.pass && failing != null) {
            composer.boost[failing.mark] = 2
            // The lesson lands as the next stretch begins: give that stretch two extra beats of grace.
            val j = list.indexOfFirst { it.start == s.end }
            if (j >= 0) {
                val nx = list[j]
                list[j] = nx.copy(reqs = nx.reqs.map { it.copy(grace = min(nx.beats - 2, it.grace + 2)) })
            }
        }
        sections = list
        if (LudusDebug.has("LUDUS_MAESTRO_LOG")) {
            LudusDebug.log(String.format(Locale.US, "Maestro judge %s beats=%d end=%d pass=%d q=%.2f hold=%.2f bpm=%s h=%s", s.marks.joinToString("+") { it.name },
                s.beats, s.end, if (v.pass) 1 else 0, v.quality, holdGap ?: -1.0, ss.joinToString(",") { it.bpm.toInt().toString() },
                ss.joinToString(",") { String.format(Locale.US, "%.2f", it.h) }))
        }
        val tok = token
        Main.after(max(0.0, t - Main.gameNow())) {
            if (phase != Phase.playing || token != tok) return@after
            if (v.pass) {
                bandAnchor?.let { burst(it) }
                hit(if (v.quality >= 0.9) 2 else 1)
                ovation += 1
                praise(ovation)
                // The lawn cheers a well-played stretch (and throws roses at a great one).
                if (v.quality >= 0.9) { Sfx.play(SfxKind.cheer, 0.45f); roses += 1 } else Sfx.play(SfxKind.cheer, 0.22f)
            } else {
                val r = v.failing!!
                var text = r.mark.lesson
                val dg = v.diag
                if (r.persisted) text = "Still ${r.mark.label}! A marking lasts until a new one. " + text
                else if (dg != null) text = "$dg! $text"
                lesson = text; lessonMark = r.mark
                relight = r to Main.gameNow() + 3.5
                if (d < 3.2 && r.mark.spokenLesson.isNotEmpty()) LibraryVoice.say((dg?.let { "$it! " } ?: "") + r.mark.spokenLesson)
                tumbleAt = Main.gameNow()
                miss(delay = 2.6)
                val lt = token
                val shown = text
                Main.after(4.2) { if (token == lt && lesson == shown) { lesson = null; lessonMark = null } }
            }
        }
    }

    /** The zones the podium and speed bar should light (the stretch now playing, when help is on,
     *  or after a miss on its marking). */
    fun glow(b: Int): MMGlow {
        // Look one beat ahead, so the light comes on just as the sign reaches the line.
        val reqs = ArrayList<MMReq>()
        val s = section(max(0, b + 1)) ?: section(b)
        if (s != null && (s.help || (lessonMark?.let { it in s.marks } == true))) reqs += s.reqs.filter { !it.persisted }
        // Just after a miss, the missed marking's zone lights up whatever is playing now.
        relight?.let { (r, until) -> if (Main.gameNow() < until) reqs.add(r) }
        var dz: Pair<MMRange, MMMark>? = null
        var tz: Pair<MMRange, MMMark>? = null
        var sw: Boolean? = null
        var ch: Boolean? = null
        for (r in reqs) {
            when (val rule = r.rule) {
                is MMRule.level -> dz = rule.z to r.mark
                is MMRule.bpm -> tz = rule.z to r.mark
                is MMRule.swell -> sw = rule.up
                is MMRule.tempoChange -> ch = rule.faster
                MMRule.hold -> {}
            }
        }
        return MMGlow(dz, tz, sw, ch)
    }

    /** Which podium/speed-bar labels exist yet (and how strongly they show). */
    val schemeDyn: MMDynScheme get() = composer.dynScheme(d)
    val schemeTempo: MMTempoScheme get() = composer.tempoScheme(d)
    val labelOpacity: Double get() = max(0.0, min(1.0, 1 - (d - 7.8)))

    // MARK: Bot — conducts on the clock, right (or deliberately wrong) per stretch

    private var botOn = false
    private var botCorrect = true
    private val botIntent = HashMap<Int, Boolean>()
    private val botBase = HashMap<Int, Double>()

    override fun botAct(correct: Boolean) {
        botOn = true
        botCorrect = correct
    }

    private fun botTick(now: Double) {
        if (!botOn) return
        if (waiting) { touchDown(0.5, now); return }
        val s = section(if (holding) nextBeat - 1 else nextBeat) ?: return
        if (botIntent[s.id] == null) botIntent[s.id] = botCorrect
        val right = botIntent[s.id]!!
        val k = max(0, nextBeat - s.start)
        if (botBase[s.id] == null) botBase[s.id] = beatLen
        var hT = height
        var lT = botBase[s.id]!!
        for (r in s.reqs) {
            when (val rule = r.rule) {
                is MMRule.level -> {
                    val mid = (rule.z.start + rule.z.endInclusive) / 2
                    hT = if (right) mid else (if (mid > 0.5) 0.12 else 0.88)
                }
                is MMRule.bpm -> {
                    val mid = (rule.z.start + min(rule.z.endInclusive, 200.0)) / 2
                    lT = 60 / (if (right) mid else (if (mid > 100) 66.0 else 150.0))
                }
                is MMRule.swell -> if (right) {
                    val f = k.toDouble() / max(1, s.beats - 1)
                    hT = if (rule.up) 0.1 + 0.8 * f else 0.9 - 0.8 * f
                }
                is MMRule.tempoChange -> if (right) lT = botBase[s.id]!! * (if (rule.faster) 0.93 else 1.08).pow(k.toDouble())
                MMRule.hold -> {}
            }
        }
        setBaton(hT)
        // The bot taps ON its beat (not on the first tick after it), so its tempo is exactly
        // what it means to play, whatever the tick rate or a busy main thread.
        if (holding) {
            val due = holdStart + (if (right) 2.3 else 1.0) * beatLen
            if (now >= due) touchDown(hT, due)
            return
        }
        val last = lastTap ?: return
        val due = last + max(0.27, min(1.5, lT))
        if (now >= due) touchDown(hT, due)
    }

    companion object {
        /** LUDUS_SELFCHECK: the tunes are what they claim, the zones are in the right order for
         *  every scheme, the judge passes right playing and fails wrong playing for every marking,
         *  and the composer never writes a swell with nowhere to go. */
        fun selfCheck() {
            val model = MaestroModel()
            val fails = ArrayList<String>()
            val names = listOf("C", "C♯", "D", "D♯", "E", "F", "F♯", "G", "G♯", "A", "A♯", "B")
            val openings = mapOf("Twinkle, Twinkle, Little Star" to "C C G G A A G F F E E D D C",
                "Ode to Joy" to "E E F G G F E D C C D E E D D", "Frère Jacques" to "C D E C C D E C E F G E F G")
            for (t in mmTunes) {
                val total = t.notes.sumOf { it.len }
                if (abs(total - t.beats) > 0.001 || t.beats % 4 != 0) fails.add("${t.name} length")
                if (t.chords.size * 2 != t.beats) fails.add("${t.name} chords")
                if (t.notes.any { pitchClass(it.midi) in listOf(1, 3, 6, 8, 10) }) fails.add("${t.name} not in C")
                val want = openings[t.name] ?: "?"
                val got = t.notes.take(want.split(" ").size).joinToString(" ") { names[pitchClass(it.midi)] }
                if (got != want) fails.add("${t.name} opening $got")
                var at = 0.0
                for (n in t.notes) { if (floor((at + 0.0001) / 4) != floor((at + n.len - 0.0001) / 4)) fails.add("${t.name} bar at $at"); at += n.len }
                for ((i, ch) in t.chords.withIndex()) {
                    val n = t.notes.firstOrNull { it.at >= i * 2 - 0.001 } ?: continue
                    val pcs = mmTriad(ch).map { pitchClass(it) }.toSet()
                    if (pitchClass(n.midi) !in pcs && pcs.none { ((pitchClass(n.midi) - it + 12) % 12) in listOf(1, 2, 10, 11) }) fails.add("${t.name} chord $i")
                }
            }
            for (tol in listOf(0.02, 0.05)) {
                val fine = listOf(MMMark.pp, MMMark.piano, MMMark.mf, MMMark.forte, MMMark.ff)
                val cs = fine.mapNotNull { mmDynZone(it, MMDynScheme.fine, tol) }.map { (it.start + it.endInclusive) / 2 }
                if (cs != cs.sorted() || cs.toSet().size != 5) fails.add("dyn order fine")
                val mid = listOf(MMMark.piano, MMMark.mf, MMMark.forte)
                val cm = mid.mapNotNull { mmDynZone(it, MMDynScheme.mid, tol) }.map { (it.start + it.endInclusive) / 2 }
                if (cm != cm.sorted()) fails.add("dyn order mid")
                for (s in MMDynScheme.entries) {
                    val f = mmDynZone(MMMark.forte, s, tol)
                    val p = mmDynZone(MMMark.piano, s, tol)
                    if (f == null || p == null) { fails.add("dyn nil"); continue }
                    if (f.start <= p.endInclusive) fails.add("f/p overlap")
                }
                val tt = listOf(MMMark.adagio, MMMark.andante, MMMark.allegro, MMMark.presto)
                val tc = tt.mapNotNull { mmTempoZone(it, MMTempoScheme.fine, tol * 100) }.map { (it.start + min(it.endInclusive, 200.0)) / 2 }
                if (tc != tc.sorted() || tc.size != 4) fails.add("tempo order")
                for (s in MMTempoScheme.entries) {
                    val a = mmTempoZone(MMMark.adagio, s, 6.0)
                    val b = mmTempoZone(MMMark.allegro, s, 6.0)
                    if (a != null && b != null && a.endInclusive >= b.start) fails.add("adagio/allegro")
                }
                if (mmTempoZone(MMMark.turtle, MMTempoScheme.coarse, 6.0)!!.endInclusive >= mmTempoZone(MMMark.rabbit, MMTempoScheme.coarse, 6.0)!!.start) fails.add("turtle/rabbit")
                if (mmDynZone(MMMark.mouse, MMDynScheme.coarse, 0.05)!!.endInclusive >= mmDynZone(MMMark.lion, MMDynScheme.coarse, 0.05)!!.start) fails.add("mouse/lion")
            }
            if (100.0 in mmTempoZone(MMMark.rabbit, MMTempoScheme.coarse, 6.0)!! || 100.0 in mmTempoZone(MMMark.turtle, MMTempoScheme.coarse, 6.0)!!) fails.add("start in zone")
            val meaning = mapOf(MMMark.lion to "loud", MMMark.forte to "loud", MMMark.ff to "very loud", MMMark.mf to "medium loud", MMMark.mouse to "soft",
                MMMark.piano to "soft", MMMark.pp to "very soft", MMMark.rabbit to "fast", MMMark.allegro to "fast", MMMark.presto to "very fast",
                MMMark.turtle to "slow", MMMark.adagio to "slow", MMMark.andante to "walking", MMMark.cresc to "louder", MMMark.grow to "louder",
                MMMark.dim to "softer", MMMark.shrink to "softer", MMMark.rit to "slowing", MMMark.accel to "speeding", MMMark.fermata to "hold")
            for (m in MMMark.entries) {
                val mn = meaning[m]!!
                if (!(m.lesson.lowercase().contains(mn) && m.gloss.lowercase().contains(mn.split(" ").last()))) fails.add("lesson $m")
            }
            fun run(reqs: List<MMReq>, ss: List<MMSample>, gap: Double? = null): Boolean =
                mmJudge(MMSection(0, 0, ss.size, reqs.map { it.mark }, reqs, false, need = 0.75), ss, gap, 0.6).pass
            for (s in MMDynScheme.entries) for (m in MMMark.entries) {
                val z = mmDynZone(m, s, 0.03) ?: continue
                val mid = (z.start + z.endInclusive) / 2
                val wrong = if (mid > 0.5) 0.05 else 0.95
                val r = MMReq(m, MMRule.level(z), grace = 2)
                if (!run(listOf(r), List(8) { MMSample(100.0, mid) })) fails.add("judge right $m")
                if (run(listOf(r), List(8) { MMSample(100.0, wrong) })) fails.add("judge wrong $m")
                if (!run(listOf(r), listOf(MMSample(100.0, wrong), MMSample(100.0, wrong)) + List(6) { MMSample(100.0, mid) })) fails.add("grace $m")
            }
            for (s in MMTempoScheme.entries) for (m in MMMark.entries) {
                val z = mmTempoZone(m, s, 4.0) ?: continue
                val mid = (z.start + min(200.0, z.endInclusive)) / 2
                val wrong = if (mid > 100) 60.0 else 180.0
                val r = MMReq(m, MMRule.bpm(z), grace = 2)
                if (!run(listOf(r), List(8) { MMSample(mid, 0.5) })) fails.add("judge right $m")
                if (run(listOf(r), List(8) { MMSample(wrong, 0.5) })) fails.add("judge wrong $m")
            }
            mmDynZone(MMMark.mf, MMDynScheme.mid, 0.05)?.let { z ->
                if (mmDiag(listOf(0.95, 0.1, 0.95, 0.1, 0.95, 0.1), z, false) != "Keep it steady") fails.add("diag steady")
                if (mmDiag(listOf(0.1, 0.1, 0.1, 0.1, 0.7, 0.7), z, false) != "Too soft") fails.add("diag soft")
            }
            for (m in MMMark.entries) if (m.isPicture && m.spokenLesson.isEmpty()) fails.add("spoken $m")
            val rise = (0 until 8).map { MMSample(100.0, 0.1 + 0.1 * it) }
            val flat = List(8) { MMSample(100.0, 0.5) }
            if (!run(listOf(MMReq(MMMark.cresc, MMRule.swell(true))), rise) || run(listOf(MMReq(MMMark.cresc, MMRule.swell(true))), flat)) fails.add("cresc")
            if (!run(listOf(MMReq(MMMark.dim, MMRule.swell(false))), rise.reversed()) || run(listOf(MMReq(MMMark.dim, MMRule.swell(false))), rise)) fails.add("dim")
            val slowing = (0 until 8).map { MMSample(130 * 0.93.pow(it.toDouble()), 0.5) }
            if (!run(listOf(MMReq(MMMark.rit, MMRule.tempoChange(false))), slowing) || run(listOf(MMReq(MMMark.rit, MMRule.tempoChange(false))), flat)) fails.add("rit")
            if (!run(listOf(MMReq(MMMark.accel, MMRule.tempoChange(true))), slowing.reversed()) || run(listOf(MMReq(MMMark.accel, MMRule.tempoChange(true))), slowing)) fails.add("accel")
            val hold = MMReq(MMMark.fermata, MMRule.hold)
            if (!run(listOf(hold), flat.take(4), 1.4) || run(listOf(hold), flat.take(4), 0.6)) fails.add("fermata")
            for (level in 1..11) {
                model.level = level; model.startLevel = level
                val d = model.d
                val comp = MMComposer()
                val secs = mutableListOf(comp.warmUp(d))
                repeat(300) { secs += comp.next(model) }
                var expect = 0
                var dynZ: MMRange? = null
                var tempoZ: MMRange? = null
                for (s in secs) {
                    if (s.start != expect || s.start % 4 != 0 || s.beats !in listOf(4, 8)) fails.add("shape L$level")
                    expect = s.end
                    if (s.id > 0 && s.reqs.isEmpty()) fails.add("no reqs L$level")
                    for (m in s.marks) if (m.intro > d + 0.0001) fails.add("$m too early at L$level")
                    for (m in s.marks) {
                        when (m) {
                            MMMark.grow, MMMark.cresc -> if (dynZ?.let { it.endInclusive <= 0.5 } != true) fails.add("swell up from loud L$level")
                            MMMark.shrink, MMMark.dim -> if (dynZ?.let { it.start >= 0.5 } != true) fails.add("swell down from soft L$level")
                            MMMark.rit -> if (tempoZ?.let { it.start >= 78 } != true) fails.add("rit from slow L$level")
                            MMMark.accel -> if (tempoZ?.let { it.endInclusive <= 113 } != true) fails.add("accel from fast L$level")
                            else -> {}
                        }
                    }
                    for (r in s.reqs) {
                        if (r.persisted) continue
                        when (val rule = r.rule) {
                            is MMRule.level -> dynZ = rule.z
                            is MMRule.bpm -> tempoZ = rule.z
                            is MMRule.swell -> dynZ = null
                            is MMRule.tempoChange -> tempoZ = null
                            MMRule.hold -> {}
                        }
                    }
                    if (MMMark.fermata in s.marks && s.beats != 4) fails.add("fermata length")
                    if (level == 1 && s.marks.any { !it.isPicture }) fails.add("words at L1")
                }
            }
            LudusDebug.log("MaestroMouse self-check: ${failText(fails, 12)}")
        }
    }
}

// MARK: View

@Composable
fun MaestroMouseView(onClose: () -> Unit) {
    val model = remember { MaestroModel() }
    ArcadeShell(model, GameID.maestroMouse.spec!!, accent = Lu.coral, onClose = onClose, backdrop = { MMGarden() }) {
        // A short stage: the band shell gives up some height so the podium stays whole.
        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
            val short = maxHeight.value < 760
            // One shared 30 Hz frame clock drives the stage, the score, the speed bar and the podium
            // (the band's timing and the judging run on the audio clock, not this).
            val time = rememberGameTime(model.phase)
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                HUDSpace(56f)
                MMStage(model, time, Modifier.fillMaxWidth().height((if (short) 186 else 232).dp))
                MMScore(model, time, Modifier.fillMaxWidth().height(128.dp))
                Box(Modifier.fillMaxWidth().height(52.dp), contentAlignment = Alignment.Center) { MMMessage(model) }
                MMTempoBar(model, time, Modifier.fillMaxWidth().height(50.dp))
                MMPodium(model, time, Modifier.fillMaxWidth().weight(1f).heightIn(min = (if (short) 168 else 200).dp).padding(bottom = 8.dp))
            }
        }
    }
    TheatreSound(model.phase == ArcadeModel.Phase.playing)
    DisposableEffect(Unit) { onDispose { model.stopBand(); LibraryVoice.stop() } }
    val firstPhase = remember { arrayOf(model.phase) }
    LaunchedEffect(model.phase) {
        if (firstPhase[0] == model.phase) return@LaunchedEffect
        firstPhase[0] = model.phase
        if (model.phase != ArcadeModel.Phase.playing) LibraryVoice.stop()
    }
    LaunchedEffect(Unit) { if (LudusDebug.has("LUDUS_SELFCHECK")) MaestroModel.selfCheck() }
}

// MARK: Stage — the band shell, the band, the conductor, the audience

private val mmPlayers = listOf(Triple("🐘", "🎺", 0x4a7ac8), Triple("🐻", "🥁", 0xc84a3a), Triple("🐸", "🎻", 0x3a9a5a), Triple("🐷", "🎷", 0xc87ab8))
private val mmCrowd = listOf("🦔", "🐰", "🦉", "🐿️", "🦊")

@Composable
private fun MMStage(model: MaestroModel, time: State<Double>, modifier: Modifier) {
    val measurer = rememberTextMeasurer(cacheSize = 32)
    BoxWithConstraints(modifier) {
        val w = maxWidth.value
        val h = maxHeight.value
        PtCanvas(Modifier.position(w / 2, h * 0.38f).size(w.dp, (h * 0.76f).dp)) { s -> mmShell(s) }
        // The moving band (notes, players, conductor) — drawn on the frame clock.
        PtCanvas(Modifier.fillMaxSize()) { _ ->
            val now = Main.gameNow(time.value)
            val pos = model.position(now)
            val f = pos - floor(pos)
            val playing = !model.waiting && pos >= 0
            val vol = if (playing) model.playedLevel(now) else 0.0
            val hop = if (playing && !model.holding) (1 - f).pow(2) else 0.0
            // Notes floating up from the band, bigger when it's louder.
            if (playing) {
                for (k in 0 until 3) {
                    val b = floor(pos).toInt() - k
                    if (b < 0) continue
                    val age = (pos - b) / 3
                    val col = listOf(0xffe070, 0xff9ad0, 0x9ae0ff)[b % 3]
                    drawTextPt(measurer, if (b % 2 == 0) "♪" else "♫", TextStyle(fontSize = (14 + 18 * vol).sp, fontWeight = FontWeight.Bold, color = colorHex(col)),
                        Offset((w * (0.14 + 0.17 * (b % 4)) + sin(age * 6 + b) * 8).toFloat(), (h * 0.42 - age * h * 0.38).toFloat()),
                        alpha = max(0.0, 1 - age).toFloat())
                }
            }
            // The band
            for ((j, p) in mmPlayers.withIndex()) {
                val bounce = (hop * (3 + 22 * vol) * (if (j % 2 == 0) 1.0 else 0.8)).toFloat()
                val wobble = if (now - model.tumbleAt < 0.9) (sin((now - model.tumbleAt) * 30 + j) * 14).toFloat() else 0f
                val cx = w * (0.13f + 0.165f * j)
                val cy = h * 0.56f - bounce
                val sc = (1 + hop * 0.08 * vol).toFloat()
                rotate(wobble, Offset(cx, cy)) {
                    scale(sc, sc, Offset(cx, cy + 38)) {
                        val top = cy - 38
                        drawRoundRect(colorHex(p.third), Offset(cx - 19, top + 34), Size(38f, 36f), CornerRadius(12f))
                        drawTextPt(measurer, p.first, sysFont(38f), Offset(cx, top), anchor = Offset(0.5f, 0f))
                        val ic = Offset(cx + 15, top + 38 + 14.4f)
                        val ang = if (model.holding) -18f else (-hop * 10 * vol).toFloat()
                        rotate(ang, ic) { drawTextPt(measurer, p.second, sysFont(24f), ic) }
                    }
                }
            }
            // The conductor
            mmConductor(model, now, hop, Offset(w * 0.87f - 35, h * 0.56f - 48))
        }
        // The audience on the lawn
        PtCanvas(Modifier.position(w / 2, h * 0.86f).size((w + 24).dp, (h * 0.3f).dp)) { s -> mmLawn(s) }
        for (i in mmCrowd.indices) {
            MMCritter(mmCrowd[i], i, model, time, mmCrowd[i] == "🦉", Modifier.position(w * (0.1f + 0.2f * i), h * 0.86f).size(60.dp, 70.dp))
        }
        if (model.ovation > 0) MMOvation(model.ovation, Modifier.position(w / 2, h * 0.3f))
        // a great stretch: roses thrown from the lawn onto the bandstand (not under Reduce Motion)
        if (model.roses > 0 && !LudusMotion.reduced) key(model.roses) { MMRoses(Modifier.fillMaxSize()) }
        // where a well-played stretch bursts: the middle of the band
        Box(Modifier.position(w * 0.45f, h * 0.5f).size(2.dp).feelAnchor { model.bandAnchor = it })
    }
}

/** The mouse on her box, facing the band, baton raised to the height of your finger (drawn in a
 *  70 × 96 box at `o`). */
private fun DrawScope.mmConductor(model: MaestroModel, now: Double, hop: Double, o: Offset) {
    // iOS: the conductor's ZStack is only as tall as the mouse (50 pt) and is CENTRED in its
    // 70 × 96 frame, so the box's bottom sits at 73, not 96 — everything here rides 23 pt higher
    // (the box on the bandstand floor, not hanging over the stage's front edge).
    translate(o.x, o.y - 23f) {
        val tumbling = now - model.tumbleAt < 0.9
        val flick = max(0.0, 1 - (now - model.flickAt) / 0.18)
        val angle = (-20 - 75 * model.height + 18 * flick).toFloat()
        // the box
        drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xa06a38), colorHex(0x6a4020)), 76f, 96f), Offset(8f, 76f), Size(54f, 20f), CornerRadius(4f))
        // the baton, pivoting at its grip
        val pivot = Offset(35f - 16, 48f)
        rotate(angle, pivot) {
            drawRoundRect(Brush.verticalGradient(listOf(Color.White, colorHex(0xf3e0b0)), 8f, 48f), Offset(pivot.x - 1.75f, 8f), Size(3.5f, 40f), CornerRadius(1.75f))
            drawRoundRect(colorHex(0x8a5a30), Offset(pivot.x - 3, 38f), Size(6f, 10f), CornerRadius(3f))
            val tip = Offset(pivot.x, 8f + 3.5f - 3)
            val gr = (4 + 6 * model.height).toFloat()
            drawCircle(thtRadial(listOf(colorHex(0xffe070).opacity(0.8f), colorHex(0xffe070).opacity(0f)), tip, 3.5f, 3.5f + gr), 3.5f + gr, tip)
            drawCircle(colorHex(0xfff2a0), 3.5f, tip)
        }
        // the mouse
        val mood = if (tumbling) StageMouseMood.scared else (if (model.mood == MMMood.dance) StageMouseMood.glee else StageMouseMood.calm)
        val mcx = 35f
        val mcy = 96f - 18 - (hop * 3).toFloat() - 25
        val rot = if (tumbling) (-40 * sin(min(1.0, (now - model.tumbleAt) / 0.9) * PI)).toFloat() else 0f
        rotate(rot, Offset(mcx, mcy)) {
            translate(mcx - 30, mcy - 25) {
                scale(-1f, 1f, Offset(30f, 25f)) { drawStageMouse(Size(60f, 50f), mood) }
            }
        }
    }
}

/** One member of the audience and their reaction to how the band is playing. */
@Composable
private fun MMCritter(face: String, index: Int, model: MaestroModel, time: State<Double>, owl: Boolean, modifier: Modifier) {
    val mood = model.mood
    val moodK = remember { Animatable(1f) }
    LaunchedEffect(mood) { moodK.snapTo(0f); moodK.animateTo(1f, swiftSpring(0.25, 0.6)) }
    val measurer = rememberTextMeasurer(cacheSize = 8)
    PtCanvas(modifier) { s ->
        val t = Main.gameNow(time.value)
        val now = t
        val pos = model.position(now)
        val playing = !model.waiting && pos >= 0
        val f = pos - floor(pos)
        val hop = if (playing && !model.holding) (1 - f).pow(2) else 0.0
        val vol = if (playing) model.playedLevel(now) else 0.0
        val ph = index * 1.3
        var dx = 0.0
        var dy = 0.0
        var rot = 0.0
        var sc = 1.0
        var bubble: String? = null
        when (mood) {
            MMMood.dance -> { dy = -hop * 12 * (if (index % 2 == 0) 1.0 else 0.7); rot = sin(t * 4 + ph) * 10; bubble = if (index % 2 == 0) "♪" else null }
            MMMood.tooLoud -> { dx = sin(t * 38 + ph) * 2.5; sc = 0.88; bubble = "🙉" }
            MMMood.tooSoft -> { sc = 1.08; rot = -8.0; bubble = "👂" }
            MMMood.tooFast -> { rot = sin(t * 9 + ph) * 24; bubble = "😵‍💫" }
            MMMood.tooSlow -> { rot = 14.0; dy = 4.0; bubble = "💤" }
            MMMood.hush -> bubble = if (index == 2) "😮" else null
            MMMood.idle -> rot = if (playing) sin(t * 1.6 + ph) * 4 else 0.0
        }
        // The owl sleeps through soft music and is wide awake when it's loud.
        if (owl && playing && mood != MMMood.tooLoud && mood != MMMood.tooFast && mood != MMMood.tooSlow) {
            bubble = if (vol < 0.36) "💤" else (if (vol > 0.75) "‼️" else bubble)
        }
        val c = Offset(s.width / 2 + dx.toFloat(), s.height / 2 + dy.toFloat())
        rotate(rot.toFloat(), c) {
            scale(sc.toFloat(), sc.toFloat(), c) { drawTextPt(measurer, face, sysFont(34f), c) }
        }
        bubble?.let { b ->
            val k = moodK.value
            val bc = Offset(s.width / 2 + 14, s.height / 2 - 30 + (if (b == "💤") (-sin(t * 2 + ph) * 4).toFloat() else 0f))
            scale(k, k, bc) {
                val st = if (b == "♪") TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, color = colorHex(0xffe9a0)) else sysFont(20f, FontWeight.Bold)
                val sz = com.timpsonlyceum.ludus.core.measureTextPt(measurer, b, st)
                if (b != "♪") drawCircle(Color.Black.opacity(0.35f * k), min(sz.width, sz.height) / 2 + 3, bc)
                drawTextPt(measurer, b, st, bc, alpha = k)
            }
        }
    }
}

/** The band shell: a cream half-dome with ribbed arches over a wooden stage, footlights glowing. */
private fun DrawScope.mmShell(s: Size) {
    val w = s.width
    val h = s.height
    val dome = Path().apply {
        moveTo(w * 0.03f, h * 0.86f)
        lineTo(w * 0.03f, h * 0.45f)
        quadraticTo(w * 0.5f, -h * 0.35f, w * 0.97f, h * 0.45f)
        lineTo(w * 0.97f, h * 0.86f)
        close()
    }
    drawPath(dome, thtRadial(listOf(colorHex(0xfff2d6), colorHex(0xd8b888), colorHex(0x7a5a40)), Offset(w * 0.5f, h * 0.75f), 10f, w * 0.6f))
    for (k in 1 until 4) {
        val f = k * 0.11f
        val rib = Path().apply {
            moveTo(w * (0.03f + f), h * 0.86f)
            lineTo(w * (0.03f + f), h * (0.45f + f * 0.5f))
            quadraticTo(w * 0.5f, h * (-0.35f + f * 2.2f), w * (0.97f - f), h * (0.45f + f * 0.5f))
            lineTo(w * (0.97f - f), h * 0.86f)
        }
        drawPath(rib, colorHex(0xb08a5a).opacity(0.6f), style = Stroke(2f))
    }
    drawPath(dome, colorHex(0xf5e0b0), style = Stroke(5f))
    drawRoundRect(Brush.verticalGradient(listOf(colorHex(0x9a6a3a), colorHex(0x5a3418)), h * 0.84f, h), Offset(0f, h * 0.84f), Size(w, h * 0.16f), CornerRadius(6f))
    for (i in 0 until 7) {
        val x = w * (0.08f + i * 0.14f)
        drawOval(thtRadial(listOf(colorHex(0xffe9a0).opacity(0.55f), colorHex(0xffe9a0).opacity(0f)), Offset(x, h * 0.84f), 1f, 16f), Offset(x - 16, h * 0.84f - 10), Size(32f, 20f))
        drawOval(colorHex(0xfff2c0), Offset(x - 3, h * 0.84f - 2), Size(6f, 4f))
    }
}

/** The dark lawn the audience sits on. */
private fun DrawScope.mmLawn(s: Size) {
    val p = Path().apply {
        moveTo(0f, s.height * 0.3f)
        quadraticTo(s.width / 2, -s.height * 0.05f, s.width, s.height * 0.3f)
        lineTo(s.width, s.height); lineTo(0f, s.height); close()
    }
    drawPath(p, Brush.verticalGradient(listOf(colorHex(0x2a5a3a), colorHex(0x10261a)), 0f, s.height))
}

/** Night garden: a deep sky with stars and the moon, a string of coloured lanterns, dark hedges. */
@Composable
private fun MMGarden() {
    PtCanvas(Modifier.fillMaxSize()) { s ->
        drawRect(Brush.verticalGradient(listOf(colorHex(0x0e1238), colorHex(0x2a2060), colorHex(0x3a2a50)), 0f, s.height), Offset.Zero, s)
        var seed = 7uL
        fun rnd(): Double { seed = seed * 6364136223846793005uL + 1442695040888963407uL; return (seed shr 33).toDouble() / (1L shl 31).toDouble() }
        for (i in 0 until 70) {
            val x = rnd() * s.width
            val y = rnd() * s.height * 0.5
            val r = 0.6 + rnd() * 1.4
            drawOval(Color.White.opacity((0.35 + rnd() * 0.5).toFloat()), Offset(x.toFloat(), y.toFloat()), Size(r.toFloat(), r.toFloat()))
        }
        val mx = s.width * 0.82f
        val my = s.height * 0.09f
        drawOval(thtRadial(listOf(colorHex(0xfff4c8).opacity(0.35f), colorHex(0xfff4c8).opacity(0f)), Offset(mx, my), 10f, 60f), Offset(mx - 60, my - 60), Size(120f, 120f))
        drawOval(colorHex(0xfff4d0), Offset(mx - 20, my - 20), Size(40f, 40f))
        drawOval(colorHex(0x141846), Offset(mx - 10, my - 26), Size(40f, 40f))
        val y0 = s.height * 0.09f
        val wire = Path().apply { moveTo(-10f, y0); quadraticTo(s.width / 2, y0 + 60, s.width + 10, y0) }
        drawPath(wire, Color.Black.opacity(0.5f), style = Stroke(1.5f))
        val hues = listOf(0xffb040, 0xff6a5a, 0xffe070, 0x7ad0ff, 0xff8ad0)
        for (i in 0 until 9) {
            val tt = (i + 0.5f) / 9
            val x = -10 + (s.width + 20) * tt
            val y = y0 + 60 * 2 * tt * (1 - tt) + 4
            val col = colorHex(hues[i % hues.size])
            drawOval(thtRadial(listOf(col.opacity(0.6f), col.opacity(0f)), Offset(x, y + 6), 1f, 18f), Offset(x - 18, y - 12), Size(36f, 36f))
            drawRoundRect(col, Offset(x - 6, y - 2), Size(12f, 16f), CornerRadius(5f))
        }
        val hedge = Path()
        hedge.moveTo(0f, s.height * 0.5f)
        var x = 0f
        while (x < s.width) { hedge.quadraticTo(x + 20, s.height * 0.46f, x + 40, s.height * 0.5f); x += 40 }
        hedge.lineTo(s.width, s.height); hedge.lineTo(0f, s.height); hedge.close()
        drawPath(hedge, Brush.verticalGradient(listOf(colorHex(0x1a3a2a), colorHex(0x0a1810)), s.height * 0.5f, s.height))
    }
}

/** Three roses arc up from the audience and land on the bandstand with a soft thump. One-shot. */
@Composable
private fun MMRoses(modifier: Modifier) {
    val up = remember { Animatable(0f) }
    val down = remember { Animatable(0f) }
    val fade = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { delay(1800); fade.animateTo(1f, easeIn(0.4)) }
        up.animateTo(1f, easeOut(0.35))
        launch { delay(250); Sfx.play(SfxKind.thud, 0.25f) }
        down.animateTo(1f, easeIn(0.25))
    }
    val measurer = rememberTextMeasurer()
    PtCanvas(modifier) { s ->
        val w = s.width
        val h = s.height
        for (i in 0 until 3) {
            val x0 = w * listOf(0.15f, 0.5f, 0.85f)[i]
            val x1 = w * listOf(0.3f, 0.48f, 0.66f)[i]
            val u = up.value
            val dn = down.value
            val x = x0 + (x1 - x0) * u
            val y = if (dn > 0) h * 0.3f + (h * 0.66f - h * 0.3f) * dn else h * 0.95f + (h * 0.3f - h * 0.95f) * u
            val sign = if (i == 1) -1f else 1f
            val rot = if (dn > 0) (40f + 60f * dn) * sign else -30f + (40f * sign + 30f) * u
            rotate(rot, Offset(x, y)) { drawTextPt(measurer, "🌹", sysFont(30f), Offset(x, y), alpha = 1 - fade.value) }
        }
    }
}

@Composable
private fun MMOvation(trigger: Int, modifier: Modifier) {
    val up = remember { Animatable(0f) }
    LaunchedEffect(trigger) { up.snapTo(0f); up.animateTo(1f, easeOut(1.1)) }
    Row(modifier.graphicsLayer {
        val u = up.value
        translationY = (if (LudusMotion.reduced) 0f else 20f - 60f * u) * density
        alpha = 1 - u
    }, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        for (i in 0 until 4) LuText(listOf("👏", "🌹", "👏", "⭐️")[(i + trigger) % 4], sysFont(26f))
    }
}

// MARK: The score — a staff that scrolls at the band's own speed

private const val mmPpb = 46f                       // points per beat
private val mmInk = Color(0xff2a1a10)

/** Diatonic staff step of a natural note (C4 = 0, D4 = 1 … C5 = 7). */
private fun mmStep(midi: Int): Int {
    val letter = mapOf(0 to 0, 2 to 1, 4 to 2, 5 to 3, 7 to 4, 9 to 5, 11 to 6)[pitchClass(midi)] ?: 0
    return (midi / 12 - 5) * 7 + letter
}

private fun serifItalic(size: Float, weight: FontWeight, color: Color): TextStyle =
    luSerif(size / 1.04f, weight).copy(fontStyle = FontStyle.Italic, color = color)

private fun sysText(size: Float, weight: FontWeight, color: Color): TextStyle = TextStyle(fontSize = size.sp, fontWeight = weight, color = color)

@Composable
private fun MMScore(model: MaestroModel, time: State<Double>, modifier: Modifier) {
    val measurer = rememberTextMeasurer(cacheSize = 48)
    PtCanvas(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .drawBehind {
                drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xf8ecd0), colorHex(0xe8d4a8))), cornerRadius = CornerRadius(14.dp.toPx()))
            },
    ) { s ->
        val pos = model.position(Main.gameNow(time.value))
        mmDrawScore(model, measurer, s, pos, washes = true)
        mmDrawStill(measurer, s, top = false)
        mmDrawScore(model, measurer, s, pos, washes = false)
        mmDrawStill(measurer, s, top = true)
        drawRoundRect(colorHex(Lu.gold), Offset.Zero, s, CornerRadius(14f), style = Stroke(2.5f))
    }
}

/** Draws the scrolling score as it stands at `pos`. */
private fun DrawScope.mmDrawScore(model: MaestroModel, measurer: TextMeasurer, s: Size, pos: Double, washes: Boolean) {
    val w = s.width
    val h = s.height
    val nowX = w * 0.27f
    val gap = 8f
    val bottom = h * 0.5f + gap * 2                        // E4 line
    fun x(beat: Double): Float = nowX + ((beat - pos) * mmPpb).toFloat()
    fun y(step: Int): Float = bottom - (step - 2) * gap / 2
    val first = floor(pos - nowX / mmPpb).toInt() - 1
    val last = kotlin.math.ceil(pos + (w - nowX) / mmPpb).toInt() + 1
    val base = floor(pos)
    if (washes) {
        // Stretch washes: green when played right, red when missed; a faint wash for the stretch now.
        for (sec in model.sections) {
            if (sec.end < first || sec.start > last) continue
            val r = Rect(Offset(x(sec.start.toDouble()), 0f), Size(sec.beats * mmPpb, h))
            when (sec.result) {
                MMResult.great, MMResult.good -> {
                    drawRect(colorHex(Lu.mint).opacity(0.2f), r.topLeft, r.size)
                    mmMark(AnswerVerdict.right, Offset(r.right - 12, 11f))
                }
                MMResult.missed -> {
                    drawRect(colorHex(Lu.coral).opacity(0.2f), r.topLeft, r.size)
                    mmMark(AnswerVerdict.wrong, Offset(r.right - 12, 11f))
                }
                null -> if (sec.start <= base && base < sec.end && sec.marks.isNotEmpty()) drawRect(colorHex(Lu.gold).opacity(0.12f), r.topLeft, r.size)
            }
        }
        return
    }
    if (first <= last) {
        for (b in first..last) {
            if (b >= 0 && b % 4 == 0) drawLine(mmInk.opacity(0.75f), Offset(x(b.toDouble()) - 6, bottom - gap * 4), Offset(x(b.toDouble()) - 6, bottom), 1.2f)
        }
        // The tune's notes
        for (b in max(0, first)..max(0, last)) {
            val (tune, tb) = model.tune(b)
            for (n in tune.notes) {
                if (n.at >= tb - 0.001 && n.at < tb + 1 - 0.001) {
                    val st = mmStep(n.midi)
                    mmDrawNote(n, x(b + n.at - tb) + 8, y(st), st, gap, bottom)
                }
            }
        }
    }
    // Markings
    for (sec in model.sections) {
        if (sec.end < first || sec.start > last) continue
        mmDrawMarks(measurer, sec, x(sec.start.toDouble()), x(sec.end.toDouble()), bottom - gap * 4, bottom)
        sec.result?.let { r ->
            val badge = if (r == MMResult.great) "⭐️" else (if (r == MMResult.good) "✓" else "✗")
            val st = if (r == MMResult.great) sysFont(15f, FontWeight.Black)
            else sysText(18f, FontWeight.Black, colorHex(if (r == MMResult.missed) 0xb03a2a else 0x2f7a3a))
            drawTextPt(measurer, badge, st, Offset(x(sec.end.toDouble()) - 14, 12f))
        }
    }
}

/** The still parts of the score: the five staff lines (under the notes), or the clef over its
 *  parchment fade and the gold "now" line (over everything). */
private fun DrawScope.mmDrawStill(measurer: TextMeasurer, s: Size, top: Boolean) {
    val w = s.width
    val h = s.height
    val nowX = w * 0.27f
    val gap = 8f
    val bottom = h * 0.5f + gap * 2
    if (!top) {
        for (i in 0 until 5) { val ly = bottom - i * gap; drawLine(mmInk.opacity(0.75f), Offset(0f, ly), Offset(w, ly), 1.1f) }
        return
    }
    drawRect(Brush.horizontalGradient(listOf(colorHex(0xf3e4c0), colorHex(0xf3e4c0).opacity(0f)), 26f, 52f), Offset.Zero, Size(46f, h))
    drawGClef(measurer, Offset(16f, bottom - gap * 1.55f), gap, mmInk)
    drawLine(colorHex(0xd09a20), Offset(nowX, 4f), Offset(nowX, h - 4), 3f)
    val tri = Path().apply { moveTo(nowX - 7, 0f); lineTo(nowX + 7, 0f); lineTo(nowX, 9f); close() }
    drawPath(tri, colorHex(0xd09a20))
    val tri2 = Path().apply { moveTo(nowX - 7, h); lineTo(nowX + 7, h); lineTo(nowX, h - 9); close() }
    drawPath(tri2, colorHex(0xd09a20))
}

private fun DrawScope.mmDrawNote(n: MMNote, x: Float, y: Float, step: Int, gap: Float, bottom: Float) {
    val col = mmInk.opacity(0.85f)
    if (step >= 12) { var l = 12; while (l <= step) { val ly = bottom - (l - 2) * gap / 2; drawLine(col, Offset(x - gap, ly), Offset(x + gap, ly), 1.1f); l += 2 } }
    if (step <= 0) { var l = 0; while (l >= step) { val ly = bottom - (l - 2) * gap / 2; drawLine(col, Offset(x - gap, ly), Offset(x + gap, ly), 1.1f); l -= 2 } }
    noteHead(x, y, gap * 0.62f, gap * 0.44f, col, fill = n.len < 2)
    val up = step < 6
    val sx = if (up) x + gap * 0.56f else x - gap * 0.56f
    val ey = if (up) y - gap * 3.2f else y + gap * 3.2f
    drawLine(col, Offset(sx, y), Offset(sx, ey), 1.2f)
    if (n.len == 0.5) {                                  // an eighth: one flag
        val fl = Path().apply {
            moveTo(sx, ey)
            quadraticTo(sx + gap * 1.1f, ey + (if (up) gap * 0.7f else -gap * 0.7f), sx + gap * 0.9f, ey + (if (up) gap * 2 else -gap * 2))
        }
        drawPath(fl, col, style = Stroke(1.4f))
    }
    if (n.len == 1.5) drawOval(col, Offset(x + gap * 0.95f, y - (if (step % 2 == 0) gap * 0.7f else gap * 0.2f)), Size(3f, 3f))
}

/** Not by colour alone: a stretch played right wears ✓ in its corner, a missed one ✗. */
private fun DrawScope.mmMark(v: AnswerVerdict, p: Offset) {
    drawCircle(colorHex(v.fill), 9f, p)
    drawCircle(Color.White, 9f, p, style = Stroke(1.5f))
    translate(p.x - 5, p.y - 5) { drawSymbolIn(v.symbol, Color.White, FontWeight.Black, Size(10f, 10f)) }
}

private fun DrawScope.mmDrawMarks(measurer: TextMeasurer, s: MMSection, x0: Float, x1: Float, top: Float, bottom: Float) {
    val markInk = colorHex(0x3a1c0c)
    val glossInk = colorHex(0x8a5a30)
    val lead = Offset(0f, 0.5f)
    for (m in s.marks) {
        val help = s.help
        if (m.isTempo) {
            val ty = top - 18
            if (m.isPicture) {
                drawTextPt(measurer, m.label, sysFont(26f), Offset(x0 + 14, ty + 2), anchor = lead)
            } else {
                drawTextPt(measurer, m.label, serifItalic(17f, FontWeight.Bold, markInk), Offset(x0 + 4, ty), anchor = lead)
                val gx = x0 + (if (m.isChange) 50 else 74)
                if (help) drawTextPt(measurer, m.gloss, sysText(13f, FontWeight.SemiBold, glossInk), Offset(gx, ty), anchor = lead)
                if (m.isChange) {                         // rit. / accel. - - - - over the stretch
                    val dx = if (help) gx + m.gloss.length * 7.3f + 6 else gx
                    drawLine(markInk.opacity(0.7f), Offset(dx, ty), Offset(x1 - 8, ty), 1.4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f)))
                }
            }
        } else if (m == MMMark.fermata) {
            val fx = x1 - mmPpb + 8
            val fy = top - 12
            val arc = Path().apply { arcTo(Rect(Offset(fx, fy + 6), 10f), 180f, 180f, false) }
            drawPath(arc, markInk, style = Stroke(2.6f))
            drawOval(markInk, Offset(fx - 2.5f, fy + 1), Size(5f, 5f))
            if (help) drawTextPt(measurer, "hold", sysText(13f, FontWeight.SemiBold, glossInk), Offset(fx + 14, fy - 2), anchor = lead)
        } else {
            val dy = bottom + 20
            when (m) {
                MMMark.lion -> drawTextPt(measurer, "🦁", sysFont(30f), Offset(x0 + 18, dy + 2))
                MMMark.mouse -> drawTextPt(measurer, "🐭", sysFont(17f), Offset(x0 + 14, dy))
                MMMark.grow, MMMark.shrink, MMMark.cresc, MMMark.dim -> {
                    val up = m == MMMark.grow || m == MMMark.cresc
                    val a = x0 + (if (m.isPicture) 26 else 8)
                    val b = x1 - (if (m.isPicture) 26 else 12)
                    val open = if (up) b else a
                    val tip = if (up) a else b
                    val p = Path().apply { moveTo(open, dy - 8); lineTo(tip, dy); lineTo(open, dy + 8) }
                    drawPath(p, markInk, style = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    if (m.isPicture) {
                        drawTextPt(measurer, "🐭", sysFont(14f), Offset(if (up) x0 + 12 else x1 - 12, dy))
                        drawTextPt(measurer, "🦁", sysFont(22f), Offset(if (up) x1 - 13 else x0 + 13, dy))
                    } else {
                        drawTextPt(measurer, m.label, serifItalic(13f, FontWeight.SemiBold, markInk), Offset(x0 + 8, dy + 16), anchor = lead)
                        if (help) drawTextPt(measurer, m.gloss, sysText(13f, FontWeight.SemiBold, glossInk), Offset(x0 + 50, dy + 16), anchor = lead)
                    }
                }
                else -> {
                    drawTextPt(measurer, m.label, serifItalic(25f, FontWeight.ExtraBold, markInk), Offset(x0 + 6, dy), anchor = lead)
                    if (help) drawTextPt(measurer, m.gloss, sysText(13f, FontWeight.SemiBold, glossInk), Offset(x0 + 8 + m.label.length * 14, dy + 2), anchor = lead)
                }
            }
        }
    }
}

// MARK: Message line — the lesson after a miss, the start cue, or how it's going right now

private sealed class MMMsg {
    data class Chip(val text: String, val fg: Int, val bg: Float) : MMMsg()
    data class Now(val marks: List<MMMark>, val help: Boolean) : MMMsg()
    data object Hint : MMMsg()
}

@Composable
private fun MMMessage(model: MaestroModel) {
    val moodText = when (model.mood) {
        MMMood.tooLoud -> "🙉 Too loud!"
        MMMood.tooSoft -> "👂 Too soft!"
        MMMood.tooFast -> "😵‍💫 Too fast!"
        MMMood.tooSlow -> "😴 Too slow!"
        else -> null
    }
    val msg: MMMsg = model.lesson?.let { MMMsg.Chip(it, 0xffe6a0, 0.6f) }
        ?: (if (model.waiting && model.phase == ArcadeModel.Phase.playing) MMMsg.Chip("👆 Tap the podium to start the band!", Lu.ink, 0.45f) else null)
        ?: (if (model.holding) MMMsg.Chip("✋ Hold it… hold it…", Lu.ink, 0.45f) else null)
        ?: moodText?.let { MMMsg.Chip(it, Lu.ink, 0.45f) }
        ?: (if (model.nowMarks.isNotEmpty()) MMMsg.Now(model.nowMarks, model.nowHelp) else MMMsg.Hint)
    AnimatedContent(msg, transitionSpec = {
        if (targetState is MMMsg.Hint && initialState is MMMsg.Hint) ContentTransform(fadeIn(snap()), fadeOut(snap()))
        else ContentTransform(LudusMotion.enter(scaleIn(swiftSpring(0.3, 0.65), 0.8f) + fadeIn(easeOut(0.2))),
            LudusMotion.exit(scaleOut(easeOut(0.2), 0.8f) + fadeOut(easeOut(0.2))))
    }, contentAlignment = Alignment.Center, label = "mmMsg") { m ->
        when (m) {
            is MMMsg.Chip -> LuText(m.text, luFont(16f, Heavy), colorHex(m.fg), maxLines = 2, minimumScaleFactor = 0.7f, align = TextAlign.Center,
                modifier = Modifier
                    .drawBehind { drawRoundRect(Color.Black.opacity(m.bg), cornerRadius = CornerRadius(size.height / 2)) }
                    .padding(horizontal = 14.dp, vertical = 5.dp))
            is MMMsg.Now -> Row(
                Modifier
                    .drawBehind { drawRoundRect(Color.Black.opacity(0.4f), cornerRadius = CornerRadius(size.height / 2)) }
                    .padding(horizontal = 18.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                for (mk in m.marks) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        MMMarkIcon(mk)
                        if (mk.isPicture || m.help) {
                            LuText(if (mk.isPicture) mk.gloss.uppercase() else mk.gloss, luFont(if (mk.isPicture) 17f else 13f, Heavy), colorHex(Lu.ink),
                                maxLines = 1, minimumScaleFactor = 0.7f)
                        }
                    }
                }
            }
            MMMsg.Hint -> SoundHint()
        }
    }
}

@Composable
private fun MMMarkIcon(m: MMMark) {
    when (m) {
        MMMark.grow -> LuText("🐭 ➜ 🦁", sysFont(28f), Color.White)   // iOS: no foregroundStyle, so the dark scheme's primary (white) arrow
        MMMark.shrink -> LuText("🦁 ➜ 🐭", sysFont(28f), Color.White)
        MMMark.fermata -> LuText("✋", sysFont(28f))
        else -> if (m.isPicture) LuText(m.label, sysFont(if (m == MMMark.mouse) 26f else 34f))
        else LuText(m.label, serifItalic(26f, FontWeight.ExtraBold, colorHex(0xffe6a0)))
    }
}

// MARK: Speed bar — 🐢 slow … fast 🐇, with the band's tempo pulsing on every beat

private fun mmTempoX(bpm: Double): Double = max(0.0, min(1.0, ln(bpm / 40) / ln(230.0 / 40)))

@Composable
private fun MMTempoBar(model: MaestroModel, time: State<Double>, modifier: Modifier) {
    val measurer = rememberTextMeasurer(cacheSize = 16)
    Box(modifier.drawBehind { drawRoundRect(Color.Black.opacity(0.3f), cornerRadius = CornerRadius(size.height / 2)) }) {
        // The coloured track and the 🐢 / 🐇 never move: one still layer.
        PtCanvas(Modifier.fillMaxSize()) { s ->
            val x0 = 40f
            val x1 = s.width - 40
            val cy = s.height / 2
            drawRoundRect(Brush.horizontalGradient(listOf(colorHex(0x4fa6cf), colorHex(0x63b96b), colorHex(0xe8973a), colorHex(0xe0684f)), x0, x1),
                Offset(x0, cy - 7), Size(x1 - x0, 14f), CornerRadius(7f))
            drawRoundRect(Color.Black.opacity(0.35f), Offset(x0, cy - 7), Size(x1 - x0, 14f), CornerRadius(7f), style = Stroke(1f))
            drawTextPt(measurer, "🐢", sysFont(24f), Offset(18f, cy))
            drawTextPt(measurer, "🐇", sysFont(24f), Offset(s.width - 18, cy))
        }
        // Word ticks (Italian) once they're in play.
        val scheme = if (model.d >= 3.2) model.schemeTempo else null
        val op = model.labelOpacity
        if (scheme != null && op > 0) {
            PtCanvas(Modifier.fillMaxSize()) { s ->
                val x0 = 40f
                val x1 = s.width - 40
                val cy = s.height / 2
                fun X(b: Double) = x0 + (x1 - x0) * mmTempoX(b).toFloat()
                val ticks = mutableListOf("Adagio" to 62.0, "Allegro" to 136.0)
                if (scheme != MMTempoScheme.coarse) ticks.add("Andante" to 96.0)
                if (scheme == MMTempoScheme.fine) ticks.add("Presto" to 190.0)
                for ((wd, b) in ticks) drawTextPt(measurer, wd, serifItalic(12f, FontWeight.Bold, colorHex(Lu.ink).opacity((0.85 * op).toFloat())), Offset(X(b), cy + 17))
            }
        }
        PtCanvas(Modifier.fillMaxSize()) { s ->
            val now = Main.gameNow(time.value)
            val pos = model.position(now)
            val f = pos - floor(pos)
            val glow = model.glow(floor(pos).toInt())
            val x0 = 40f
            val x1 = s.width - 40
            val cy = s.height / 2
            fun X(b: Double) = x0 + (x1 - x0) * mmTempoX(b).toFloat()
            glow.tempo?.first?.let { z ->
                val a = X(z.start)
                val b = X(z.endInclusive)
                val tl = Offset(a, cy - 15)
                val sz = Size(max(8f, b - a), 30f)
                drawRoundRect(colorHex(Lu.mint).opacity((0.35 + 0.15 * (1 - f)).toFloat()), tl, sz, CornerRadius(10f))
                drawRoundRect(colorHex(0xc8ffc8), tl, sz, CornerRadius(10f), style = Stroke(2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 3f))))
            }
            glow.change?.let { faster ->
                drawTextPt(measurer, if (faster) "faster ▶︎▶︎" else "◀︎◀︎ slower", sysText(13f, FontWeight.ExtraBold, colorHex(0xc8ffc8)),
                    Offset(X(model.bpm) + (if (faster) 46 else -46), cy - 17))
            }
            // The band's tempo: a gold puck that thumps on every beat.
            if (!model.waiting) {
                val px = X(model.bpm)
                val k = if (model.holding) 0.0 else (1 - f).pow(3)
                val r = (11 + 6 * k).toFloat()
                drawCircle(colorHex(0xffe070).opacity((0.35 * k).toFloat()), r + 3, Offset(px, cy))
                drawCircle(colorHex(Lu.gold), r, Offset(px, cy))
                drawCircle(colorHex(0x6a4010), r, Offset(px, cy), style = Stroke(2f))
                drawTextPt(measurer, "♩", sysText(15f, FontWeight.Black, colorHex(0x3a2008)), Offset(px, cy))
            }
        }
    }
}

// MARK: The podium — tap the beat, height = loudness

private class MMRipple(val p: Offset, val t: Double)

@Composable
private fun MMPodium(model: MaestroModel, time: State<Double>, modifier: Modifier) {
    val inset = 22f
    val ripples = remember { ArrayList<MMRipple>() }
    val measurer = rememberTextMeasurer(cacheSize = 16)
    BoxWithConstraints(
        modifier
            .semantics { contentDescription = "Podium. Tap the beat to set the band's speed. Tap high for loud, low for soft." }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val hPt = size.height / density
                    fun level(yPx: Float): Double = (1 - (yPx / density - inset) / max(1f, hPt - 2 * inset)).toDouble()
                    val ago = (SystemClock.uptimeMillis() - down.uptimeMillis) / 1000.0
                    val t = Main.gameNow() - max(0.0, ago)
                    model.touchDown(level(down.position.y), t)
                    ripples.add(MMRipple(down.position / density, Main.gameNow()))
                    if (ripples.size > 6) ripples.removeAt(0)
                    while (true) {
                        val e = awaitPointerEvent()
                        val c = e.changes.firstOrNull { it.id == down.id } ?: break
                        if (!c.pressed) break
                        model.setBaton(level(c.position.y))
                    }
                }
            },
    ) {
        // The wooden podium, its wedge and its marks: a still layer.
        val scheme = if (model.d >= 3.2) model.schemeDyn else null
        val op = model.labelOpacity
        PtCanvas(Modifier.fillMaxSize()) { s -> mmPodiumWood(measurer, s, scheme, op, inset) }
        // Each frame: the glowing zone, the baton and the ripples.
        PtCanvas(Modifier.fillMaxSize()) { s ->
            val now = Main.gameNow(time.value)
            val pos = model.position(now)
            val glow = model.glow(floor(pos).toInt())
            val w = s.width
            val H = s.height
            fun Y(hh: Double): Float = inset + (1 - hh).toFloat() * (H - 2 * inset)
            val pulse = (0.5 + 0.5 * sin(now * 5)).toFloat()
            glow.dyn?.let { (z, mk) ->
                val r = Rect(122f, Y(z.endInclusive), w - 12, Y(z.start))
                drawRoundRect(colorHex(Lu.mint).opacity(0.18f + 0.1f * pulse), r.topLeft, r.size, CornerRadius(12f))
                drawRoundRect(colorHex(0xc8ffc8).opacity(0.9f), r.topLeft, r.size, CornerRadius(12f), style = Stroke(2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 4f))))
                val st = if (mk.isPicture) sysFont(30f) else serifItalic(24f, FontWeight.ExtraBold, colorHex(0xd8ffd8))
                drawTextPt(measurer, mk.label, st, Offset(w - 34, r.center.y))
            }
            glow.swell?.let { up ->
                val ax = 152f
                drawLine(colorHex(0xc8ffc8).opacity(0.5f + 0.4f * pulse), Offset(ax, Y(if (up) 0.15 else 0.85)), Offset(ax, Y(if (up) 0.85 else 0.15)), 6f,
                    StrokeCap.Round, PathEffect.dashPathEffect(floatArrayOf(2f, 12f)))
                drawTextPt(measurer, if (up) "⬆️" else "⬇️", sysFont(28f), Offset(ax, Y(if (up) 0.92 else 0.08)))
            }
            // The baton: a line of light at your height, and the stick swinging from the corner.
            val by = Y(model.height)
            drawLine(colorHex(0xfff2a0).opacity(0.35f), Offset(52f, by), Offset(w - 16, by), 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 6f)))
            val tip = Offset(w * 0.6f, by)
            val pivot = Offset(w - 30, H - 18)
            drawLine(Color.White, pivot, tip, 4.5f, StrokeCap.Round)
            drawLine(colorHex(0x8a5a30), pivot, Offset(pivot.x + (tip.x - pivot.x) * 0.12f, pivot.y + (tip.y - pivot.y) * 0.12f), 10f, StrokeCap.Round)
            val flick = max(0.0, 1 - (now - model.flickAt) / 0.25).toFloat()
            val gr = 14 + 10 * flick
            drawCircle(thtRadial(listOf(colorHex(0xfff2a0).opacity(0.9f), colorHex(0xfff2a0).opacity(0f)), tip, 1f, gr), gr, tip)
            drawTextPt(measurer, "✦", sysText(18f, FontWeight.Black, colorHex(0xfff6c0)), tip)
            // Ripples where you tapped
            for (r in ripples.toList()) {
                val age = now - r.t
                if (age >= 0.6 || age < 0) continue
                val rr = (14 + age * 110).toFloat()
                drawCircle(colorHex(0xffe9a0).opacity((0.8 * (1 - age / 0.6)).toFloat()), rr, r.p, style = Stroke(3f))
            }
        }
        if (model.waiting && model.phase == ArcadeModel.Phase.playing) TapCue(Modifier.align(Alignment.Center))
    }
}

/** The podium's still wood: grain, the gold edge, the loudness wedge with 🦁 / 🐭, and the Italian
 *  marks beside it once they're in play. */
private fun DrawScope.mmPodiumWood(measurer: TextMeasurer, s: Size, scheme: MMDynScheme?, op: Double, inset: Float) {
    val w = s.width
    val H = s.height
    fun Y(h: Double): Float = inset + (1 - h).toFloat() * (H - 2 * inset)
    drawRoundRect(Brush.linearGradient(listOf(colorHex(0x7a4a26), colorHex(0x4a2a14)), Offset.Zero, Offset(0f, H)), Offset.Zero, s, CornerRadius(22f))
    for (i in 0 until 9) {
        val gy = H * (0.06f + i * 0.11f)
        val p = Path().apply { moveTo(10f, gy); cubicTo(w * 0.3f, gy - 8, w * 0.7f, gy + 12, w - 10, gy + 6) }
        drawPath(p, Color.Black.opacity(0.08f), style = Stroke(2f))
    }
    drawRoundRect(colorHex(Lu.gold).opacity(0.8f), Offset.Zero, s, CornerRadius(22f), style = Stroke(2.5f))
    val wedge = Path().apply { moveTo(16f, Y(1.0)); lineTo(48f, Y(1.0)); lineTo(34f, Y(0.0)); lineTo(30f, Y(0.0)); close() }
    drawPath(wedge, Brush.linearGradient(listOf(colorHex(0xe0684f), colorHex(0xf5c542), colorHex(0x4fa6cf)), Offset(0f, Y(1.0)), Offset(0f, Y(0.0))))
    drawTextPt(measurer, "🦁", sysFont(30f), Offset(74f, Y(1.0) + 10))
    drawTextPt(measurer, "🐭", sysFont(18f), Offset(70f, Y(0.0) - 8))
    if (scheme != null && op > 0) {
        val marks = when (scheme) {
            MMDynScheme.coarse -> listOf("f" to 0.8, "p" to 0.2)
            MMDynScheme.mid -> listOf("f" to 0.8, "mf" to 0.5, "p" to 0.2)
            MMDynScheme.fine -> listOf("ff" to 0.9, "f" to 0.7, "mf" to 0.5, "p" to 0.3, "pp" to 0.1)
        }
        for ((m, lv) in marks) drawTextPt(measurer, m, serifItalic(18f, FontWeight.ExtraBold, colorHex(Lu.ink).opacity((0.9 * op).toFloat())), Offset(104f, Y(lv)))
    }
}

/** "Tap to start": a hand bouncing on the podium. */
@Composable
private fun TapCue(modifier: Modifier) {
    val bob = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (LudusMotion.reduced) return@LaunchedEffect
        while (true) { bob.animateTo(1f, easeInOut(0.45)); bob.animateTo(0f, easeInOut(0.45)) }
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LuText("👆", sysFont(64f), modifier = Modifier.graphicsLayer { translationY = (8f - 18f * bob.value) * density })
        LuText("tap · tap · tap", luFont(20f, Heavy), colorHex(Lu.ink))
    }
}
