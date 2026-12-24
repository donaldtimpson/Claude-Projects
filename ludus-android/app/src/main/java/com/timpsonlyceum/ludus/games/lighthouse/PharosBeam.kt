package com.timpsonlyceum.ludus.games.lighthouse

import com.timpsonlyceum.ludus.core.botPick
import com.timpsonlyceum.ludus.core.LudusDice
import com.timpsonlyceum.ludus.core.diceShuffled
import com.timpsonlyceum.ludus.core.dicePick
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.AnswerVerdict
import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.core.GameSpec
import com.timpsonlyceum.ludus.core.GeoAtlas
import com.timpsonlyceum.ludus.core.Heavy
import com.timpsonlyceum.ludus.core.LibraryVoice
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.LudusMotion
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.core.PtCanvas
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.SfxKind
import com.timpsonlyceum.ludus.core.answerMark
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.easeIn
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.fixedSize
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.measureTextPt
import com.timpsonlyceum.ludus.core.mono
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.rememberGameTime
import com.timpsonlyceum.ludus.core.rounded
import com.timpsonlyceum.ludus.core.shadow
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.FeelRipple
import com.timpsonlyceum.ludus.kit.HUDSpace
import com.timpsonlyceum.ludus.kit.LibrarySpeakerButton
import com.timpsonlyceum.ludus.kit.LocalLudusColumnBleed
import com.timpsonlyceum.ludus.kit.feelBump
import com.timpsonlyceum.ludus.kit.shellFrame
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tan
import kotlin.random.Random

// MARK: - Pharos Beam  (Globe Trotters · spinner)  — PharosBeamView.swift
//
// You keep the Pharos of Alexandria on a black night. Ships out on the sea can't see the rocks;
// each one calls where it is, and you swing the great beam onto it (drag, let go to lock). A lit
// ship sails in along your beam, past the rocks, into the harbour. Light the wrong patch of sea and
// the dark ship strikes a rock — then the beam swings to where it really was, so every miss shows
// the answer. The disc is the real chart around Alexandria (Mercator).
//
// Continuous difficulty (tuned off `d`) — kinds of call fade in by tier, old kinds stay as review:
//   1 visible ship, TOP/RIGHT… · 2 N/S/E/W in the dark · 3 8 directions · 4 the rose turned 90° steps
//   5 turned by 45° steps · 6 "a ship from Rome" · 7 bearings on 45° · 7.8 bearings on 30°
//   8.6 NAVIGATOR: bearing AND distance on a close chart with range rings every 100 miles.
// The printed letters go away step by step; from d 8 place/degree calls may come on a turned rose;
// a patience clock only from d 9.4 (25 s → 12 s by d 11), never running before the call is read.

private enum class PBLabels { four, eight, cardinal, north, none, degrees, degNorth }

private class PBPlace(val name: String, val flag: String, val sector: Int, val lat: Double, val lon: Double, val caravan: Boolean = false)

private val pbPlaces = listOf(
    PBPlace("Rome", "🇮🇹", 7, 41.9, 12.5),
    PBPlace("Athens", "🇬🇷", 7, 37.98, 23.73),
    PBPlace("Crete", "🇬🇷", 7, 35.3, 25.16),
    PBPlace("Byzantium", "🇹🇷", 0, 41.01, 28.98),
    PBPlace("Cyprus", "🇨🇾", 1, 35.0, 33.0),
    PBPlace("Antioch", "🇹🇷", 1, 36.2, 36.16),
    PBPlace("Petra", "🇯🇴", 2, 30.33, 35.44, caravan = true),
    PBPlace("the Pyramids", "🇪🇬", 3, 29.98, 31.13, caravan = true),
    PBPlace("Mount Sinai", "🇪🇬", 3, 28.54, 33.97, caravan = true),
    PBPlace("Abu Simbel", "🇪🇬", 4, 22.34, 31.63),
    PBPlace("Kharga Oasis", "🇪🇬", 4, 25.45, 30.55, caravan = true),
    PBPlace("Leptis Magna", "🇱🇾", 6, 32.64, 14.29),
    PBPlace("Benghazi", "🇱🇾", 6, 32.12, 20.07),
)
/** Every flag Pharos Beam can show (for the flag check). */
internal val pbFlagISOs: List<String> get() = pbPlaces.mapNotNull { LHFlags.iso(it.flag) }

private val pbNames8 = listOf("NORTH", "NORTH-EAST", "EAST", "SOUTH-EAST", "SOUTH", "SOUTH-WEST", "WEST", "NORTH-WEST")
private val pbShort8 = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")

// MARK: The chart

private object PBChart {
    val alex: Offset by lazy { GeoAtlas.point(31.2, 29.92) }
    /** The wide chart (compass rounds): map units from Alexandria to the disc's edge (~1,300 miles). */
    const val wide = 62f
    /** Statute miles per map unit at Alexandria's latitude. */
    val milesPerUnit: Double = 0.36 * 69.17 * cos(31.2 * PI / 180)
    /** The navigator's close chart: rings every 100 miles, the 400-mile ring at 0.87 of the radius. */
    const val ringStep: Double = 0.87 / 4
    val close: Float = (400 / 0.87 / milesPerUnit).toFloat()
    /** The map point under a true bearing / fraction of the radius, on a chart of `span`. */
    fun point(b: Double, f: Double, span: Float): Offset {
        val r = b * PI / 180
        return Offset(alex.x + (sin(r) * f).toFloat() * span, alex.y - (cos(r) * f).toFloat() * span)
    }
    /** Open water (not land, nor within ~`margin` map units of it). */
    fun atSea(p: Offset, margin: Float): Boolean {
        if (LH.country(p) != null) return false
        for (k in 0 until 8) {
            val a = k / 8.0 * 2 * PI
            if (LH.country(Offset(p.x + cos(a).toFloat() * margin, p.y + sin(a).toFloat() * margin)) != null) return false
        }
        return true
    }
}

private class PBRock(val bearing: Double, val frac: Double, val size: Float, val seed: Int)

private data class PBRound(
    var kind: Int = 0,
    var bearings: List<Double>,          // true bearings of the candidate spots
    var radii: List<Double> = emptyList(),// fraction of the radius of each spot (empty = the outer ring)
    var answer: Int,
    var rose: Double = 0.0,              // screen rotation of North (clockwise degrees)
    var fog: Boolean = true,
    var labels: PBLabels = PBLabels.four,
    var lead: String = "A ship from the",
    var title: String = "",
    var sub: String = "",
    var traveller: String = "⛵️",
    var mapStrong: Boolean = false,
    var ticks: Int = 0,                  // degree ticks round the rim: 0, 8 (45°) or 12 (30°) majors
    var miles: Int? = null,              // navigator: the answer's distance
    var rocks: List<PBRock> = emptyList(),
) {
    val nav: Boolean get() = miles != null
    val caravan: Boolean get() = traveller == "🐪"
    val span: Float get() = if (nav) PBChart.close else PBChart.wide
    val degrees: Boolean get() = labels == PBLabels.degrees || labels == PBLabels.degNorth || ticks > 0
    fun screen(i: Int): Double = rose + bearings[i]
    fun radius(i: Int): Double = if (radii.isEmpty()) (if (bearings.size > 8) 0.84 else 0.82) else radii[i]

    /** The call read aloud ("A ship from the north!", "A ship at 300 degrees, 200 miles out!"). */
    val spoken: String
        get() {
            miles?.let { return "A ship at ${bearings[answer].toInt()} degrees, $it miles out!" }
            if (degrees) return "$lead ${bearings[answer].toInt()} degrees!"
            val t = title.filter { it.isLetter() || it.isDigit() || it == ' ' || it == '-' }
                .replace("-", " ").trim().lowercase()
            return "$lead $t!"
        }
    val answerName: String
        get() {
            val b = bearings[answer]
            miles?.let { return "${pbDeg(b)}, $it miles" }
            if (degrees) return pbDeg(b)
            return pbNames8[(b / 45).rounded().toInt() % 8]
        }
}

private fun pbDeg(b: Double): String = String.format(Locale.US, "%03.0f°", b)

/** Signed shortest turn from a to b, degrees. */
private fun pbDelta(a: Double, b: Double): Double {
    var d = (b - a) % 360   // (Swift truncatingRemainder: the sign of the dividend, as Kotlin's %)
    if (d > 180) d -= 360; if (d < -180) d += 360
    return d
}

/** A probability that ramps from 0 at `from` to `p` at `to` (the model's `chance`, for a given d). */
private fun pbChance(p: Double, d: Double, from: Double, to: Double): Boolean =
    LudusDice.unit() < p * max(0.0, min(1.0, (d - from) / (to - from)))

/** How to find a direction when only some letters are printed. */
private fun pbHint(i8: Int, labels: PBLabels): String = when (labels) {
    PBLabels.four, PBLabels.eight -> "Find ${pbShort8[i8]} on the compass"
    PBLabels.cardinal ->
        if (i8 % 2 == 0) "Find ${pbShort8[i8]} on the compass" else "Halfway between ${pbShort8[i8 - 1]} and ${pbShort8[(i8 + 1) % 8]}"
    else -> listOf("Find the red N point", "Halfway from N round to E", "E is a quarter-turn right of N", "Halfway from E round to S",
        "S is straight across from N", "Halfway from S round to W", "W is a quarter-turn left of N", "Halfway from W round to N")[i8]
}

/** `kind` 0…8 (see the header) at difficulty `d`; `turned` puts the harder kinds on a turned rose. */
private fun makeRound(kind: Int, d: Double, turned: Boolean = false): PBRound {
    val four = listOf(0.0, 90.0, 180.0, 270.0)
    val eight = (0 until 8).map { it * 45.0 }
    val anyTurn = (LudusDice.int(1..7) * 45).toDouble()
    // Turned roses never carry E/S/W (the letters would just turn with the answer); late on, not even N.
    val turnedLabels = if (pbChance(1.0, d, 7.0, 9.0)) PBLabels.none else PBLabels.north
    val r: PBRound
    when (kind) {
        0 -> {
            val i = LudusDice.below(4)
            val words = listOf("TOP" to "⬆️", "RIGHT" to "➡️", "BOTTOM" to "⬇️", "LEFT" to "⬅️")[i]
            r = PBRound(bearings = four, answer = i, fog = false, title = "${words.first} ${words.second}", sub = "That's ${pbNames8[i * 2]}!")
        }
        1 -> {
            val i = LudusDice.below(4)
            val labels = if (pbChance(1.0, d, 3.0, 4.5)) (if (pbChance(1.0, d, 7.0, 9.0)) PBLabels.none else PBLabels.north) else PBLabels.four
            r = PBRound(bearings = four, answer = i, labels = labels, title = pbNames8[i * 2], sub = pbHint(i * 2, labels))
        }
        2 -> {
            val i = LudusDice.below(8)
            var labels = if (pbChance(1.0, d, 3.8, 5.0)) PBLabels.cardinal else PBLabels.eight
            if (labels == PBLabels.cardinal && pbChance(1.0, d, 5.5, 7.0)) labels = if (pbChance(1.0, d, 7.0, 9.0)) PBLabels.none else PBLabels.north
            r = PBRound(bearings = eight, answer = i, labels = labels, title = pbNames8[i], sub = pbHint(i, labels))
        }
        3 -> {
            val i = LudusDice.below(4)
            r = PBRound(bearings = four, answer = i, rose = (LudusDice.int(1..3) * 90).toDouble(), labels = turnedLabels,
                title = pbNames8[i * 2], sub = "Chart turned! " + pbHint(i * 2, PBLabels.north))
        }
        4 -> {
            val i = LudusDice.below(8)
            r = PBRound(bearings = eight, answer = i, rose = anyTurn, labels = turnedLabels, title = pbNames8[i],
                sub = if (i == 0) "Find the red N point" else "Find N first! " + pbHint(i, PBLabels.north))
        }
        5 -> {
            val p = pbPlaces.dicePick()!!
            val rose = if (turned) anyTurn else 0.0
            val labels = if (turned) turnedLabels else (if (pbChance(1.0, d, 6.8, 8.0)) PBLabels.north else PBLabels.cardinal)
            // The ship waits where the place really lies on the drawn chart.
            val mp = GeoAtlas.point(p.lat, p.lon)
            val dx = (mp.x - PBChart.alex.x).toDouble()
            val dy = (mp.y - PBChart.alex.y).toDouble()
            val off = pbDelta(p.sector * 45.0, atan2(dx, -dy) * 180 / PI)
            val frac = min(0.95, max(0.4, hypot(dx, dy) / PBChart.wide))
            r = PBRound(bearings = eight.map { (it + off + 360) % 360 }, radii = List(8) { frac }, answer = p.sector, rose = rose,
                labels = labels, lead = if (p.caravan) "A caravan from" else "A ship from",
                title = "${p.name.take(1).uppercase() + p.name.drop(1)} ${p.flag}",
                sub = "Which way is it from Alexandria?", traveller = if (p.caravan) "🐪" else "⛵️", mapStrong = true)
        }
        6 -> {
            val i = LudusDice.below(8)
            val labels = if (turned || pbChance(1.0, d, 7.8, 9.0)) PBLabels.degNorth else PBLabels.degrees
            r = PBRound(bearings = eight, answer = i, rose = if (turned) anyTurn else 0.0, labels = labels, lead = "A ship at bearing",
                title = pbDeg(eight[i]), sub = "0° is North · count clockwise", ticks = 8)
        }
        7 -> {
            val b = (0 until 12).map { it * 30.0 }
            val i = LudusDice.below(12)
            val labels = if (turned || pbChance(1.0, d, 8.6, 9.6)) PBLabels.degNorth else PBLabels.degrees
            r = PBRound(bearings = b, answer = i, rose = if (turned) (LudusDice.int(1..11) * 30).toDouble() else 0.0, labels = labels,
                lead = "A ship at bearing", title = pbDeg(b[i]), sub = "0° is North · count clockwise", ticks = 12)
        }
        else -> r = makeNavRound(d, turned)
    }
    r.kind = kind
    // A spot out over the desert is a camel caravan, a spot on open water a ship.
    if (PBChart.atSea(PBChart.point(r.bearings[r.answer], r.radius(r.answer), r.span), 0f)) {
        r.traveller = "⛵️"
        r.lead = r.lead.replace("A caravan", "A ship")
    } else {
        r.traveller = "🐪"
        r.lead = r.lead.replace("A ship", "A caravan")
    }
    r.rocks = pbRocks(r)
    return r
}

/** NAVIGATOR: the ship's bearing AND distance on the close chart. */
private fun makeNavRound(d: Double, turned: Boolean): PBRound {
    data class S(val b: Int, val ring: Int)                     // ring 2…4 = 200…400 miles
    fun pos(s: S): Offset {
        val f = s.ring * PBChart.ringStep
        val a = (s.b - 90.0) * PI / 180
        return Offset((cos(a) * f).toFloat(), (sin(a) * f).toFloat())
    }
    fun ok(s: S) = PBChart.atSea(PBChart.point(s.b.toDouble(), s.ring * PBChart.ringStep, PBChart.close), 0.7f)
    fun apart(s: S, list: List<S>) = list.all { t -> val a = pos(s); val b = pos(t); hypot(a.x - b.x, a.y - b.y) > 0.21f }
    val sea = (0 until 12).flatMap { b -> (2..4).map { S(b * 30, it) } }.filter(::ok)
    val ans = sea.dicePick()!!
    val spots = arrayListOf(ans)
    val sameB = sea.filter { it.b == ans.b && it.ring != ans.ring }.diceShuffled()
    val sameR = sea.filter { it.ring == ans.ring && it.b != ans.b }.diceShuffled()
    for (s in sameB.take(2) + sameR.take(2) + sea.diceShuffled()) {
        if (spots.size < 6 && s !in spots && apart(s, spots)) spots.add(s)
    }
    spots.diceShuffled().let { spots.clear(); spots.addAll(it) }
    val ai = spots.indexOf(ans)
    val rose = if (turned) (LudusDice.int(1..11) * 30).toDouble() else 0.0
    val labels = if (turned || pbChance(1.0, d, 9.6, 10.6)) PBLabels.degNorth else PBLabels.degrees
    return PBRound(bearings = spots.map { it.b.toDouble() }, radii = spots.map { it.ring * PBChart.ringStep },
        answer = ai, rose = rose, labels = labels, lead = "A ship calls at", title = "${pbDeg(ans.b.toDouble())} · ${ans.ring * 100} mi",
        sub = "Bearing from the Pharos · rings every 100 miles", mapStrong = true, ticks = 12, miles = ans.ring * 100)
}

/** Rocks in the dark water: never on a ship's spot or on the lane it sails in along, never on land. */
private fun pbRocks(r: PBRound): List<PBRock> {
    val out = ArrayList<PBRock>()
    val want = if (r.nav) 7 else 6
    for (n in 0 until 120) {
        if (out.size >= want) break
        val b = LudusDice.unit() * 360
        val f = if (r.nav) LudusDice.double(0.25, 0.95) else LudusDice.double(0.36, 0.95)
        val a = (b - 90) * PI / 180
        val px = cos(a) * f
        val py = sin(a) * f
        val clear = r.bearings.indices.all { i ->
            val sa = (r.bearings[i] - 90) * PI / 180
            val sf = r.radius(i)
            val sx = cos(sa) * sf
            val sy = sin(sa) * sf
            val t = max(0.0, min(1.0, (px * sx + py * sy) / max(1e-6, sx * sx + sy * sy)))
            hypot(px - sx * t, py - sy * t) > 0.13
        }
        if (!clear) continue
        if (!out.all { hypot(cos((it.bearing - 90) * PI / 180) * it.frac - px, sin((it.bearing - 90) * PI / 180) * it.frac - py) > 0.16 }) continue
        if (!PBChart.atSea(PBChart.point(b, f, r.span), if (r.nav) 0.4f else 1.2f)) continue
        out.add(PBRock(b, f, LudusDice.double(0.8, 1.25).toFloat(), LudusDice.below(1000)))
    }
    return out
}

/** Recomputes every place's bearing from Alexandria — great-circle AND rhumb — and (LUDUS_SELFCHECK)
 *  deals many rounds of every kind and checks each one. */
private fun pbSelfCheck() {
    val problems = ArrayList<String>()
    val la1 = 31.20 * PI / 180
    val lo1 = 29.92 * PI / 180
    fun merc(la: Double) = ln(tan(PI / 4 + la / 2))
    for (p in pbPlaces) {
        val la2 = p.lat * PI / 180
        val lo2 = p.lon * PI / 180
        val gc = atan2(sin(lo2 - lo1) * cos(la2), cos(la1) * sin(la2) - sin(la1) * cos(la2) * cos(lo2 - lo1)) * 180 / PI
        val rh = atan2(lo2 - lo1, merc(la2) - merc(la1)) * 180 / PI
        for (b in listOf(gc, rh)) if (abs(pbDelta(p.sector * 45.0, b)) > 22.5 - 8) problems.add("${p.name} bearing $b not inside sector ${p.sector}")
    }
    var n = 0
    val t0 = Main.now()
    for (kind in 0..8) {
        for (k in 0 until 150) {
            val d = 1.0 + (k % 11)
            val r = makeRound(kind, d, k % 2 == 0)
            if (r.answer !in r.bearings.indices) problems.add("answer out of range")
            val spots = r.bearings.indices.map { "${r.bearings[it].toInt()}/${r.radius(it)}" }
            if (spots.toSet().size != spots.size) problems.add("two spots in one place")
            if (r.rose % 360 != 0.0 && r.labels !in listOf(PBLabels.north, PBLabels.none, PBLabels.degNorth)) problems.add("letters printed on a turned rose")
            if (kind == 5 && r.radii.toSet().size != 1) problems.add("place spots at different distances")
            r.miles?.let { miles ->
                if (r.bearings.size < 4) problems.add("too few navigator spots")
                if (!r.bearings.all { abs(pbDelta(it, 195.0)) > 20 }) problems.add("navigator spot under the ring labels")
                for (i in r.bearings.indices) {
                    if (!PBChart.atSea(PBChart.point(r.bearings[i], r.radius(i), PBChart.close), 0.7f)) problems.add("navigator spot on land")
                }
                if ((r.radius(r.answer) / PBChart.ringStep).rounded().toInt() * 100 != miles) problems.add("miles mismatch")
                if (!r.title.startsWith(pbDeg(r.bearings[r.answer]))) problems.add("call doesn't match the answer")
            }
            n += 1
        }
    }
    if (problems.isEmpty()) LudusDebug.log("SELFCHECK pharosBeam OK: ${pbPlaces.size} places, $n rounds dealt in ${String.format(Locale.US, "%.2f", Main.now() - t0)} s")
    else LudusDebug.log("SELFCHECK FAIL pharosBeam: ${problems.toSet().take(6)}")
}

private class PharosModel : ArcadeModel(GameID.pharosBeam.rawValue) {
    enum class Outcome { none, lit, missed }
    var round by mutableStateOf(makeRound(0, 1.0))
    /** Screen angle, unwrapped (so springs take the short way); `beamSpring` = how the view moves to it. */
    var beam by mutableDoubleStateOf(0.0)
    var reach by mutableDoubleStateOf(1.0)
    var beamSeq by mutableIntStateOf(0)
    var beamSpring: Pair<Double, Double>? = null
    var chosen by mutableStateOf<Int?>(null)
    var outcome by mutableStateOf(Outcome.none)
    var showAnswer by mutableStateOf(false)
    var sailing by mutableStateOf(false)           // the lit ship sailing in to the harbour
    var roundID by mutableIntStateOf(0)
    var tLeft by mutableDoubleStateOf(0.0)
    var perQ by mutableDoubleStateOf(0.0)
    var clockOn by mutableStateOf(false)
    var home by mutableIntStateOf(0)               // ships brought safely into harbour this run
    var docked by mutableIntStateOf(0)             // bumps as each lit ship reaches the harbour
    /** The sea disc's frame in the shell's space (the view reports it), for the burst point. */
    var discFrame: Rect = Rect.Zero
    private var locked = false
    private var humAt = 0.0
    private var humAngle = 0.0

    /** About 75 s a level for a child: ~6 s a ship at I → 9 s by VI: 10, then 8 from IV (60–75 s). */
    override fun perLevel(level: Int): Int = if (level <= 3) 10 else 8

    override fun onBegin() { home = 0; docked = 0; next() }

    private fun roll(): PBRound {
        var kind = tier(listOf(1.0, 2.0, 3.0, 4.0, 5.0, 6.0, 7.0, 7.8, 8.6))
        LudusDebug.int("LUDUS_PB_KIND")?.let { kind = it }
        val turned = kind >= 5 && (if (kind == 8) chance(0.5, from = 9.2, to = 10.6) else chance(0.6, from = 8.0, to = 10.0))
        return makeRound(kind, d, turned)
    }

    private fun setBeam(b: Double, r: Double? = null, spring: Pair<Double, Double>?) {
        beam = b; r?.let { reach = it }; beamSpring = spring; beamSeq += 1
    }

    fun next() {
        var r = roll()
        // Don't repeat the same spot twice running.
        if (r.answer == round.answer && r.bearings.size == round.bearings.size && roundID > 0) r = roll()
        round = r
        chosen = null; outcome = Outcome.none; showAnswer = false; sailing = false; locked = false
        setBeam(beam, if (r.nav) 0.5 else 1.0, null)
        perQ = if (d < 9.4) 0.0 else paced(ramp(25.0, 12.0, from = 9.4, to = 11.0)); tLeft = perQ
        clockOn = false
        roundID += 1
        val id = roundID
        // The call is read aloud; the clock (if any) starts only once it has been said.
        LibraryVoice.say(r.spoken) { if (roundID == id && phase == Phase.playing) clockOn = true }
    }

    /** Point the beam at a screen angle (finger drag); `out` = the finger's distance (fraction of R). */
    fun aim(screen: Double, out: Double? = null) {
        if (phase != Phase.playing || locked) return
        val b = beam + pbDelta(beam, screen)
        val rr = if (round.nav && out != null) max(0.15, min(0.98, out)) else null
        setBeam(b, rr, null)
        // The lamp hums as the beam swings (a soft note every few tenths while it's moving).
        val now = Main.now()
        if (abs(beam - humAngle) >= 4 && now - humAt >= 0.26) {
            humAt = now; humAngle = beam
            Sfx.play(SfxKind.hum, 0.45f)
        }
    }

    /** Let go: snap to the nearest spot and light it. */
    fun release() {
        if (phase != Phase.playing || locked) return
        val r = round
        fun tip(a: Double, f: Double) = Offset((sin(a * PI / 180) * f).toFloat(), (-cos(a * PI / 180) * f).toFloat())
        val i: Int = if (r.nav) {
            val t = tip(beam, reach)
            r.bearings.indices.minByOrNull { a -> val pa = tip(r.screen(a), r.radius(a)); hypot(pa.x - t.x, pa.y - t.y) } ?: 0
        } else {
            r.bearings.indices.minByOrNull { abs(pbDelta(beam, r.screen(it))) } ?: 0
        }
        lock(i)
    }

    fun tick(dt: Double) {
        if (phase != Phase.playing || locked || perQ <= 0 || !clockOn) return
        tLeft -= dt
        if (tLeft <= 0) lock(null)
    }

    private fun later(t: Double, id: Int, f: () -> Unit) = Main.after(t) { if (phase == Phase.playing && roundID == id) f() }

    private fun lock(i: Int?) {
        locked = true
        chosen = i
        if (i != null) setBeam(beam + pbDelta(beam, round.screen(i)), if (round.nav) round.radius(i) else null, 0.3 to 0.6)
        val right = i == round.answer
        val id = roundID
        outcome = if (right) Outcome.lit else Outcome.missed
        if (right) {
            if (i != null && discFrame.width > 0) {
                val rR = discFrame.width / 2
                val u = pbUnit(round.screen(i))
                val rad = rR * round.radius(i).toFloat()
                burst(Offset(discFrame.left + rR + u.x * rad, discFrame.top + rR + u.y * rad))
            }
            hit()
            praise(roundID)
            home += 1
            Sfx.play(SfxKind.horn, 0.8f)
            // Lit, she sails in along the beam, past the rocks, into the harbour.
            later(0.35, id) { sailing = true }
            // …and docks: the harbour ripples and the count pops.
            later(1.25, id) { Sfx.play(SfxKind.splash, 0.35f); docked += 1 }
            later(1.5, id) { next() }
        } else {
            Sfx.play(SfxKind.thud)
            miss(reason = if (i == null) "The ship sailed away!" else "Out of hearts!", delay = 2.2)
            // Teach: the ship (on the rocks) is shown, and the beam swings to where it really was.
            later(0.45, id) {
                setBeam(beam + pbDelta(beam, round.screen(round.answer)), if (round.nav) round.radius(round.answer) else null, 0.5 to 0.7)
                showAnswer = true
            }
            later(2.3, id) { if (!dying) next() }
        }
    }

    override fun botAct(correct: Boolean) {
        if (locked) return
        val wrong = round.bearings.indices.filter { it != round.answer }
        val i = if (correct) round.answer else wrong.botPick()!!
        // A finger is never exact.
        aim(round.screen(i) + (if (round.nav) LudusDice.botDouble(-5.0, 5.0) else LudusDice.botDouble(-8.0, 8.0)),
            round.radius(i) + LudusDice.botDouble(-0.03, 0.03))
        release()
    }
}

// MARK: - Views

private fun pbUnit(deg: Double): Offset {
    val r = deg * PI / 180
    return Offset(sin(r).toFloat(), (-cos(r)).toFloat())
}

private val pbNear: List<com.timpsonlyceum.ludus.core.AtlasCountry> by lazy {
    val c = PBChart.alex
    val s = PBChart.wide
    val win = rectXYWH(c.x - s * 1.5f, c.y - s * 1.5f, s * 3, s * 3)
    GeoAtlas.countries.filter { it.box.intersectsR(win) }
}

/** The sea disc: the real coast around Alexandria, turned with the rose (`R` points). */
private fun DrawScope.drawPBSea(R: Float, rose: Double, strong: Boolean, span: Float) {
    drawCircle(Brush.radialGradient(listOf(colorHex(0x2f6f95), colorHex(0x173a5a)), Offset(R, R), R), R, Offset(R, R))
    clipPath(Path().apply { addOval(Rect(0f, 0f, R * 2, R * 2)) }) {
        val k = R / span
        withTransform({
            translate(R, R); rotate(rose.toFloat(), Offset.Zero); scale(k, k, Offset.Zero)
            translate(-PBChart.alex.x, -PBChart.alex.y)
        }) {
            for (c in pbNear) {
                drawPath(c.path, colorHex(0xd9c49a).opacity(if (strong) 0.85f else 0.5f))
                drawPath(c.path, colorHex(0x6b5530).opacity(if (strong) 0.9f else 0.5f), style = Stroke(0.9f / k))
            }
        }
    }
}

/** Rocks awash in the dark water, each with a ring of surf (they turn with the chart). */
private fun DrawScope.drawPBRocks(round: PBRound, R: Float) {
    val c = Offset(R, R)
    for (rock in round.rocks) {
        val u = pbUnit(round.rose + rock.bearing)
        val p = Offset(c.x + u.x * R * rock.frac.toFloat(), c.y + u.y * R * rock.frac.toFloat())
        val s = 8 * rock.size
        drawOval(Color.White.opacity(0.35f), Offset(p.x - s * 1.7f, p.y - s * 1.1f), Size(s * 3.4f, s * 2.2f), style = Stroke(1.4f))
        val jag = Path()
        for (k in 0 until 7) {
            val a = k / 7.0 * 2 * PI
            val rr = s * (0.75f + 0.35f * ((rock.seed * (k + 3)) % 7) / 6f)
            val q = Offset(p.x + cos(a).toFloat() * rr * 1.2f, p.y + sin(a).toFloat() * rr * 0.8f - s * 0.2f)
            if (k == 0) jag.moveTo(q.x, q.y) else jag.lineTo(q.x, q.y)
        }
        jag.close()
        drawPath(jag, colorHex(0x2b2622))
        drawPath(jag, colorHex(0x7d7064), style = Stroke(1.2f))
        drawOval(colorHex(0x9a8c7c).opacity(0.8f), Offset(p.x - s * 0.5f, p.y - s * 0.75f), Size(s * 0.6f, s * 0.35f))
    }
}

/** The compass rose star (drawn turned), the degree ring and the navigator's range rings. */
private fun DrawScope.drawPBRose(round: PBRound, R: Float, measurer: androidx.compose.ui.text.TextMeasurer) {
    val c = Offset(R, R)
    // Range rings (navigator), labelled just clockwise of north.
    if (round.nav) {
        for (k in 1..4) {
            val rr = R * (k * PBChart.ringStep).toFloat()
            drawCircle(Color.White.opacity(if (k == 4) 0.5f else 0.32f), rr, c,
                style = Stroke(1.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f))))
            if (k <= 1) continue       // the 100 ring hides behind the tower
            // Labelled along true bearing 195°: inland Egypt, where no ship's spot can be.
            val u = pbUnit(round.rose + 195)
            val txt = "${k * 100}${if (k == 4) " mi" else ""}"
            val st = luFont(13f, Heavy).copy(color = colorHex(lhInk))
            val sz = measureTextPt(measurer, txt, st)
            val at = Offset(c.x + u.x * rr, c.y + u.y * rr)
            drawRoundRect(colorHex(0xfbf0d6).opacity(0.85f), Offset(at.x - sz.width / 2 - 4, at.y - sz.height / 2 - 1),
                Size(sz.width + 8, sz.height + 2), CornerRadius((sz.height + 2) / 2))
            drawTextPt(measurer, txt, st, at)
        }
    }
    val star = if (round.nav) 0.5f else 1f
    for (k in 0 until 8) {
        val a = round.rose + k * 45
        val len = R * (if (k % 2 == 0) 0.44f else 0.28f) * star
        val tip = Offset(c.x + pbUnit(a).x * len, c.y + pbUnit(a).y * len)
        for (side in listOf(-1.0, 1.0)) {
            val s = pbUnit(a + side * 45)
            val w = R * 0.07f * star
            val p = Path().apply { moveTo(c.x, c.y); lineTo(tip.x, tip.y); lineTo(c.x + s.x * w, c.y + s.y * w); close() }
            val hex = if (k == 0) (if (side < 0) 0xc0392b else 0xe0684f) else (if (side < 0) Lu.gold else 0xb8902a)
            drawPath(p, colorHex(hex).opacity(if (k % 2 == 0) 0.95f else 0.6f))
        }
    }
    // Degree ring: majors every 45° / 30°, minors every 15° / 10°.
    if (round.ticks > 0) {
        val minors = if (round.ticks == 12) 36 else 24
        for (t in 0 until minors) {
            val major = t % (minors / round.ticks) == 0
            val u = pbUnit(round.rose + t * 360.0 / minors)
            val r0 = if (major) 0.92f else 0.96f
            drawLine(colorHex(Lu.ink).opacity(if (major) 0.8f else 0.45f), Offset(c.x + u.x * R * r0, c.y + u.y * R * r0),
                Offset(c.x + u.x * R * 0.995f, c.y + u.y * R * 0.995f), if (major) 2f else 1f)
        }
    }
}

private class PBLabel(val text: String, val angle: Double, val big: Boolean, val hex: Int)

private fun pbLabels(round: PBRound): List<PBLabel> {
    val red = 0xff7a66
    return when (round.labels) {
        PBLabels.four, PBLabels.cardinal -> listOf(PBLabel("N", 0.0, true, red), PBLabel("E", 90.0, true, Lu.ink), PBLabel("S", 180.0, true, Lu.ink), PBLabel("W", 270.0, true, Lu.ink))
        PBLabels.eight -> (0 until 8).map { k -> PBLabel(pbShort8[k], k * 45.0, k % 2 == 0, if (k == 0) red else (if (k % 2 == 0) Lu.ink else Lu.inkDim)) }
        PBLabels.north -> listOf(PBLabel("N", 0.0, true, red))
        PBLabels.none -> emptyList()
        PBLabels.degrees ->
            if (round.nav) listOf(PBLabel("N", 0.0, true, red), PBLabel("90°", 90.0, false, Lu.ink), PBLabel("180°", 180.0, false, Lu.ink), PBLabel("270°", 270.0, false, Lu.ink))
            else listOf(PBLabel("N 0°", 0.0, true, red), PBLabel("90°", 90.0, true, Lu.ink), PBLabel("180°", 180.0, true, Lu.ink), PBLabel("270°", 270.0, true, Lu.ink))
        PBLabels.degNorth -> listOf(PBLabel(if (round.nav) "N" else "N 0°", 0.0, true, red))
    }
}

/** The Pharos seen from the gallery: a stone tower with a living flame on top (drawn about its
 *  centre: the 60-wide, 101-tall stack, lifted 30 pt as in Swift). */
@Composable
private fun PBTower(glow: Boolean, paused: Boolean, modifier: Modifier) {
    val time = rememberGameTime(paused)
    PtCanvas(modifier.size(60.dp, 101.dp)) { _ ->
        val t = time.value
        val flick = (1 + 0.08 * sin(t * 13) + 0.05 * sin(t * 7.3)).toFloat()
        val cx = 30f
        // A soft drop shadow under the stone (the SwiftUI shadow, as a dark copy).
        translate(0f, 3f) {
            drawPBTowerBody(cx, Color.Black.opacity(0.35f))
        }
        // glow + flame (the 30-high top frame)
        val gs = if (glow) 1.6f else flick
        drawCircle(Brush.radialGradient(0f to colorHex(0xfff3c4).opacity(0.9f), (2f / 30f) to colorHex(0xfff3c4).opacity(0.9f),
            1f to colorHex(Lu.tangerine).opacity(0f), center = Offset(cx, 15f), radius = 30f * gs), 30f * gs, Offset(cx, 15f))
        val fh = 22 * flick
        drawOval(Brush.verticalGradient(listOf(Color.White, colorHex(Lu.gold), colorHex(0xe0602a)), 15 + 2 - fh / 2, 15 + 2 + fh / 2),
            Offset(cx - 7, 15 + 2 - fh / 2), Size(14f, fh))
        drawPBTowerBody(cx, null)
    }
}

/** The lantern room, three tiers and the base, from y = 30 down (`tint` = one flat colour for the shadow). */
private fun DrawScope.drawPBTowerBody(cx: Float, tint: Color?) {
    var y = 30f
    drawRoundRect(tint ?: colorHex(0x3b2a18), Offset(cx - 11, y), Size(22f, 8f), CornerRadius(2f))
    if (tint == null) for (k in 0 until 3) drawRect(colorHex(0xffe7a0), Offset(cx - 7 + k * 7f - 2, y + 1), Size(4f, 6f))
    y += 8
    fun trap(w: Float, h: Float, top: Float, c0: Int, c1: Int) {
        val inset = w * (1 - top) / 2
        val p = Path().apply { moveTo(cx - w / 2 + inset, y); lineTo(cx + w / 2 - inset, y); lineTo(cx + w / 2, y + h); lineTo(cx - w / 2, y + h); close() }
        if (tint != null) drawPath(p, tint) else drawPath(p, Brush.horizontalGradient(listOf(colorHex(c0), colorHex(c1)), cx - w / 2, cx + w / 2))
        y += h
    }
    trap(22f, 14f, 0.7f, 0xf1e6cc, 0xc9b58c)
    trap(30f, 18f, 0.75f, 0xe9dcc0, 0xbca57a)
    trap(40f, 22f, 0.8f, 0xdccba5, 0xa98f62)
    drawRoundRect(tint ?: colorHex(0x5a4a35), Offset(cx - 28, y), Size(56f, 9f), CornerRadius(4.5f))
}

/** Night over the harbour: deep sky, twinkling stars, a moon, rolling swell. The sky is drawn once;
 *  the stars and swell are redrawn on a 24 Hz clock that stops off play. */
@Composable
private fun PBNight(paused: Boolean) {
    Box(Modifier.fillMaxSize()) {
        PtCanvas(Modifier.fillMaxSize()) { sz ->
            drawRect(Brush.verticalGradient(listOf(colorHex(0x0b1030), colorHex(0x15285a), colorHex(0x0e3a5c)), 0f, sz.height), size = sz)
        }
        val time = rememberGameTime(paused, fps = 24.0)
        PtCanvas(Modifier.fillMaxSize()) { sz ->
            val t = time.value
            val w = sz.width
            val h = sz.height
            for (i in 0 until 70) {
                val x = ((i * 7919) % 1000) / 1000f * w
                val y = ((i * 104729) % 1000) / 1000f * h * 0.5f
                val tw = 0.45 + 0.55 * (0.5 + 0.5 * sin(t * (1.5 + (i % 5) * 0.4) + i))
                val r = if (i % 9 == 0) 1.8f else 1.1f
                drawCircle(Color.White.opacity(tw), r, Offset(x, y))
            }
            // Moon.
            val mc = Offset(w * 0.66f, h * 0.155f)   // clear of the HUD and the intro's speaker
            drawCircle(colorHex(0xfff4c8).opacity(0.12f), 46f, mc)
            drawCircle(colorHex(0xfff4c8), 22f, mc)
            drawOval(colorHex(0xe6d9a8), Offset(mc.x - 9, mc.y - 12), Size(9f, 9f))
            // Swell.
            for (k in 0 until 7) {
                val y0 = h * (0.66f + k * 0.055f)
                val p = Path().apply {
                    moveTo(0f, y0)
                    var x = 0f
                    while (x <= w) {
                        lineTo(x, y0 + sin(x / 28.0 + t * (0.8 + k * 0.15) + k).toFloat() * 4)
                        x += 8
                    }
                }
                drawPath(p, colorHex(0x6fb3d9).opacity(0.10 + k * 0.025), style = Stroke(2f))
            }
        }
    }
}

@Composable
fun PharosBeamView(onClose: () -> Unit) {
    val m = remember { PharosModel() }
    ArcadeShell(
        m, GameID.pharosBeam.spec ?: GameSpec("Pharos Beam", "", "", GameID.pharosBeam),
        accent = Lu.sky, onClose = onClose, backdrop = { PBNight(paused = m.phase != ArcadeModel.Phase.playing) },
    ) {
        val bleed = LocalLudusColumnBleed.current
        val sideBanner = bleed >= 150
        // Reduce Motion: the ships and the traveller sit still on the water.
        val playing = m.phase == ArcadeModel.Phase.playing && !LudusMotion.reduced
        val inf = rememberInfiniteTransition(label = "bob")
        val bobInf by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1100, easing = com.timpsonlyceum.ludus.core.SwiftEaseInOut), RepeatMode.Reverse), label = "bob")
        val bob: () -> Float = { if (playing) bobInf else 0f }
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                HUDSpace(56f)
                if (!sideBanner) PBBanner(m, side = false, bob)
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                    val gw = maxWidth.value
                    val gh = maxHeight.value
                    val R = min(gw, gh) / 2 - 16
                    PBDisc(m, R, bob, Modifier.position(gw / 2, gh / 2))
                    // The harbour ripples as each ship docks.
                    if (m.docked > 0) key(m.docked) {
                        FeelRipple(Modifier.position(gw / 2, gh / 2 + R * 0.1f), colorHex(0xcff3ff), R * 0.95f)
                    }
                }
                PBFooter(m, Modifier.height(54.dp).fillMaxWidth())
            }
            if (sideBanner) {
                val w = bleed - 32
                Box(Modifier.offset((-(10 + w)).dp, 96.dp).width(w.dp)) { PBBanner(m, side = true, bob) }
            }
        }
    }
    LaunchedEffect(Unit) {
        if (LudusDebug.has("LUDUS_SELFCHECK")) LudusDice.quietly { pbSelfCheck() }
        while (true) { delay(100); m.tick(0.1) }
    }
}

/** The call: a signal note pinned up in the lamp room. */
@Composable
private fun PBBanner(m: PharosModel, side: Boolean, bob: () -> Float) {
    key(m.roundID) {
        val r = m.round
        val pop = remember { Animatable(0f) }
        LaunchedEffect(Unit) { pop.animateTo(1f, swiftSpring(0.4, 0.7)) }
        val reduced = LudusMotion.reduced
        Box(
            Modifier.fillMaxWidth().heightIn(min = 84.dp)
                .graphicsLayer { val s = 0.92f + 0.08f * pop.value; scaleX = s; scaleY = s; alpha = pop.value.coerceIn(0f, 1f) }
                .lhParchment(),
        ) {
            val traveller: @Composable () -> Unit = {
                Box(Modifier.width(54.dp), contentAlignment = Alignment.Center) {
                    LuText(r.traveller, sysFont(42f), modifier = Modifier.graphicsLayer {
                        rotationZ = if (reduced) 0f else 6f - 12f * bob()
                    })
                }
            }
            val words: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    LuText(r.lead.uppercase(), luFont(13f, Heavy).tracking(1.4f), colorHex(lhInkSoft))
                    LHText(r.title, luSerif(30f, FontWeight.Black), colorHex(lhInk), maxLines = if (side) 2 else 1, minimumScaleFactor = 0.7f)
                    if (r.sub.isNotEmpty()) LuText(r.sub, luFont(if (side) 14f else 13f, FontWeight.Bold), colorHex(lhInkSoft),
                        maxLines = if (side) 3 else 1, minimumScaleFactor = 0.7f)
                }
            }
            val pad = Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 10.dp + (if (side && m.perQ > 0) 10.dp else 0.dp))
            if (side) {
                Column(pad, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        traveller()
                        Spacer(Modifier.weight(1f))
                        LibrarySpeakerButton(size = 40f) { LibraryVoice.say(r.spoken) }
                    }
                    words()
                }
            } else {
                Row(pad.fillMaxWidth().heightIn(min = 64.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    traveller()
                    Box(Modifier.weight(1f)) { words() }
                    LibrarySpeakerButton(size = 40f) { LibraryVoice.say(r.spoken) }
                }
            }
            if (m.perQ > 0 && m.outcome == PharosModel.Outcome.none) {
                LHPatienceBar({ if (m.clockOn) m.tLeft else m.perQ }, m.perQ,
                    Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = 5.dp))
            }
        }
    }
}

@Composable
private fun PBFooter(m: PharosModel, modifier: Modifier) {
    val r = m.round
    val (text, hex) = when (m.outcome) {
        PharosModel.Outcome.none -> (if (r.nav) "👆 Drag out to her ring — let go to shine!" else "👆 Drag the beam — let go to shine!") to Lu.ink
        PharosModel.Outcome.lit -> (if (r.caravan) "✓ Safe in from the sand!" else "✓ Safe past the rocks!") to Lu.mint
        PharosModel.Outcome.missed -> {
            val lost = if (r.caravan) "✗ Lost in the sand!" else "✗ Crunch — the rocks!"
            (if (r.degrees) "$lost It was at ${r.answerName}" else "$lost It was in the ${r.answerName}") to 0xffb3a3
        }
    }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        LuText(text, luFont(18f, Heavy), colorHex(hex), align = TextAlign.Center, minimumScaleFactor = 0.7f, maxLines = 1,
            modifier = Modifier.weight(1f, fill = false)
                .drawBehind { drawRoundRect(Color.Black.opacity(0.35f), cornerRadius = CornerRadius(size.height / 2)) }
                .padding(horizontal = 16.dp, vertical = 10.dp))
        if (m.docked > 0) PBHomeBadge(m.docked, if (r.caravan) "🐪" else "⚓")
    }
}

/** "⚓ N home": pops (and counts up) as each ship docks. */
@Composable
private fun PBHomeBadge(n: Int, icon: String) {
    val bump = remember { Animatable(n.toFloat()) }
    LaunchedEffect(n) { bump.animateTo(n.toFloat(), easeOut(0.45)) }
    LuText("$icon $n home", luFont(17f).mono(), colorHex(Lu.inkDark), maxLines = 1,
        modifier = Modifier.fixedSize().feelBump(dy = -6f, grow = 0.35f) { bump.value }
            .drawBehind { drawRoundRect(colorHex(Lu.gold), cornerRadius = CornerRadius(size.height / 2)) }
            .padding(horizontal = 10.dp, vertical = 4.dp))
}

@Composable
private fun PBDisc(m: PharosModel, R: Float, bob: () -> Float, modifier: Modifier) {
    val r = m.round
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current.density
    val beamA = remember { Animatable(m.beam.toFloat()) }
    val reachA = remember { Animatable(m.reach.toFloat()) }
    LaunchedEffect(m.beamSeq) {
        val s = m.beamSpring
        if (s == null) { beamA.snapTo(m.beam.toFloat()); reachA.snapTo(m.reach.toFloat()) }
        else {
            coroutineScope {
                launch { beamA.animateTo(m.beam.toFloat(), swiftSpring(s.first, s.second)) }
                launch { reachA.animateTo(m.reach.toFloat(), swiftSpring(s.first, s.second)) }
            }
        }
    }
    val beamHex = if (m.outcome == PharosModel.Outcome.lit) Lu.mint else if (m.showAnswer) Lu.mint
        else if (m.outcome == PharosModel.Outcome.missed) Lu.coral else 0xfff1b8
    Box(
        modifier.size((R * 2).dp)
            .shellFrame { m.discFrame = it }
            // TalkBack: one action per spot of sea ("Shine NORTH", "Shine 45 degrees").
            .semantics {
                contentDescription = "The lamp's beam"
                onClick(label = "Choose an action to shine the beam on a spot of sea") { false }
                val r = m.round
                customActions = r.bearings.indices.map { i ->
                    CustomAccessibilityAction("Shine ${pbSpotName(r, i)}") { m.aim(r.screen(i), r.radius(i)); m.release(); true }
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val rr = size.width / 2f
                    fun inside(p: Offset) = hypot(p.x - rr, p.y - rr) <= rr
                    if (!inside(down.position)) return@awaitEachGesture
                    fun move(p: Offset) {
                        val dx = (p.x - rr) / density
                        val dy = (p.y - rr) / density
                        if (dx * dx + dy * dy <= 64) return
                        m.aim(atan2(dx.toDouble(), (-dy).toDouble()) * 180 / PI, hypot(dx, dy).toDouble() / (rr / density))
                    }
                    move(down.position)
                    while (true) {
                        val e = awaitPointerEvent()
                        val c = e.changes.firstOrNull { it.id == down.id } ?: break
                        if (!c.pressed) break
                        move(c.position)
                    }
                    m.release()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // The brass gallery ring.
        Canvas(Modifier.requiredSize((R * 2 + 24).dp)
            .dropShadow(androidx.compose.foundation.shape.CircleShape, Color.Black.opacity(0.6f), 10.dp, 0.dp, 6.dp)) {
            val k = density
            drawCircle(Brush.linearGradient(listOf(colorHex(0xe2c06a), colorHex(0x8a6a22)), Offset.Zero, Offset(size.width, size.height)))
            for (j in 0 until 24) {
                val u = pbUnit(j * 15.0)
                drawCircle(colorHex(0x5e4512), 2 * k, Offset((R + 12 + u.x * (R + 6)) * k, (R + 12 + u.y * (R + 6)) * k))
            }
        }
        PtCanvas(Modifier.size((R * 2).dp)) { drawPBSea(R, r.rose, r.mapStrong, r.span) }
        PtCanvas(Modifier.size((R * 2).dp)) {
            drawCircle(colorHex(0x5e4512), R, Offset(R, R), style = Stroke(2f))
            drawPBRocks(r, R)
            drawPBRose(r, R, measurer)
        }
        // The beam (screen-blended onto the sea; no layer of its own, so the blend sees the chart).
        Canvas(Modifier.size((R * 2).dp)) {
            val k = density
            scale(k, k, Offset.Zero) {
                rotate(beamA.value, Offset(R, R)) {
                    val half = if (r.nav) 8f else 14f
                    val reach = reachA.value
                    val p = Path().apply {
                        moveTo(R, R)
                        val rr = R * 0.98f * reach
                        arcTo(Rect(R - rr, R - rr, R + rr, R + rr), -90f - half, 2 * half, false)
                        close()
                    }
                    val er = R * max(0.3f, reach)
                    drawPath(p, Brush.radialGradient(0f to colorHex(beamHex).opacity(0.9f), (4f / er) to colorHex(beamHex).opacity(0.9f),
                        1f to colorHex(beamHex).opacity(0.08f), center = Offset(R, R), radius = er), blendMode = BlendMode.Screen)
                }
            }
        }
        Box(Modifier.size((R * 2).dp)) { for (i in r.bearings.indices) PBSpot(m, i, R, bob) }
        PBTower(m.outcome == PharosModel.Outcome.lit, m.phase != ArcadeModel.Phase.playing,
            Modifier.graphicsLayer {
                val s = if (r.nav) 0.62f else 1f
                scaleX = s; scaleY = s
                translationY = ((-30f) * s + (if (r.nav) -2f else 0f)) * density
            })
        // The letters sit above the tower, so its flame never hides N.
        Box(Modifier.size((R * 2).dp)) {
            val labelR = if (r.nav) 1 + 6 / R else (if (r.degrees) 0.5f else 0.52f)
            for (l in pbLabels(r)) {
                val u = pbUnit(r.rose + l.angle)
                LuText(l.text, luFont(if (l.big) 22f else 14f).shadow(Color.Black.opacity(0.7f), 2f, 0f, 0f, density), colorHex(l.hex),
                    maxLines = 1, modifier = Modifier.position(R + u.x * R * labelR, R + u.y * R * labelR))
            }
        }
    }
}

/** One candidate spot: a patch of dark water (or the open sea), the ship when it's there and
 *  showing; a lit ship sails in to the harbour, a missed one is shown aground on the rocks. */
@Composable
private fun PBSpot(m: PharosModel, i: Int, R: Float, bob: () -> Float) {
    val r = m.round
    val isShip = i == r.answer
    val lit = m.chosen == i && m.outcome != PharosModel.Outcome.none
    val shipShown = isShip && (!r.fog || (lit && m.outcome == PharosModel.Outcome.lit) || m.showAnswer)
    val fogShown = r.fog && !(lit || (isShip && m.showAnswer))
    val u = pbUnit(r.screen(i))
    val rad = R * r.radius(i).toFloat()
    val small = r.bearings.size > 8 || r.nav
    val aground = isShip && m.showAnswer && m.outcome == PharosModel.Outcome.missed && !r.caravan
    val reduced = LudusMotion.reduced
    val sail = remember { Animatable(0f) }
    LaunchedEffect(isShip && m.sailing) { if (isShip && m.sailing) sail.animateTo(1f, easeIn(0.95)) else sail.snapTo(0f) }
    val home = Offset(R + u.x * rad, R + u.y * rad)
    Box(Modifier.graphicsLayer {
        val s = sail.value
        val bobY = if (r.fog) 0f else (if (reduced) 3f else 3f - 6f * bob())
        translationX = (home.x + (R - home.x) * s) * density
        translationY = (home.y + bobY + (R - home.y - bobY) * s) * density
    }) {
        Box(Modifier.size(0.dp)) {
            // Fog over a patch of dark water: it puffs away when lit.
            val fog = remember { Animatable(if (fogShown) 1f else 0f) }
            LaunchedEffect(fogShown) { fog.animateTo(if (fogShown) 1f else 0f, swiftSpring(0.35, 0.6)) }
            if (fog.value > 0.01f || fogShown) {
                LuText("☁️", sysFont(if (small) 32f else 42f), modifier = Modifier.fixedSize().position(0f, 0f).graphicsLayer {
                    val f = fog.value
                    val b = if (reduced) 0.96f else 0.96f + 0.1f * bob()
                    val s = b * (1 + 0.8f * (1 - f))
                    scaleX = s; scaleY = s; alpha = 0.92f * f
                })
            }
            if (lit && !isShip) {
                val w = remember { Animatable(0f) }
                LaunchedEffect(Unit) { w.animateTo(1f, swiftSpring(0.35, 0.55)) }
                LuText("🌊", sysFont(if (small) 28f else 34f), modifier = Modifier.fixedSize().position(0f, 0f)
                    .graphicsLayer { scaleX = w.value; scaleY = w.value }
                    .answerMark(AnswerVerdict.wrong, (if (small) 20 else 24).dp, Alignment.TopEnd, 2.dp))
            }
            if (shipShown) {
                val appear = remember { Animatable(if (r.fog) 0f else 1f) }
                LaunchedEffect(Unit) { appear.animateTo(1f, swiftSpring(0.35, 0.55)) }
                // (A ZStack centred on the spot: unbounded, so the ring isn't squeezed to the 0-size anchor.)
                Box(Modifier.wrapContentSize(Alignment.Center, unbounded = true).graphicsLayer {
                    val a = appear.value
                    val s = (0.3f + 0.7f * a) * (1 - 0.65f * sail.value)
                    scaleX = s; scaleY = s
                    alpha = a.coerceIn(0f, 1f) * (1 - sail.value)
                }, contentAlignment = Alignment.Center) {
                    if (m.showAnswer) Canvas(Modifier.size((if (small) 46 else 54).dp)) {
                        drawCircle(colorHex(Lu.mint), size.minDimension / 2 - 2 * density, style = Stroke(4 * density))
                    }
                    if (aground) {
                        LuText("🪨", sysFont(if (small) 24f else 28f), modifier = Modifier.fixedSize().offset(12.dp, 12.dp))
                        LuText("💥", sysFont(if (small) 20f else 24f), modifier = Modifier.fixedSize().offset((-14).dp, (-14).dp))
                    }
                    LuText(r.traveller, sysFont(if (small) 36f else (if (r.fog) 42f else 48f)), modifier = Modifier.fixedSize()
                        .graphicsLayer { rotationZ = if (aground) 32f else (if (reduced) 0f else 7f - 14f * bob()) }
                        // The ship shown after a miss wears a check mark (where she really was).
                        .answerMark(if (m.showAnswer) AnswerVerdict.right else null, (if (small) 20 else 24).dp, Alignment.TopEnd, 2.dp))
                }
            }
        }
    }
}

/** A spot's name for TalkBack: its compass point, or its bearing in degrees. */
private fun pbSpotName(r: PBRound, i: Int): String {
    val b = r.bearings[i]
    if (r.nav || r.degrees || r.bearings.size > 8 || b % 45 != 0.0) return "${b.toInt()} degrees"
    return pbNames8[(b / 45).rounded().toInt() % 8]
}
