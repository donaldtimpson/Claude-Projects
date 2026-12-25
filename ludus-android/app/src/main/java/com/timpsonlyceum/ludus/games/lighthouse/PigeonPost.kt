package com.timpsonlyceum.ludus.games.lighthouse

import com.timpsonlyceum.ludus.core.LudusDice
import com.timpsonlyceum.ludus.core.dicePick
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.AmbientArt
import com.timpsonlyceum.ludus.core.AmbientLayer
import com.timpsonlyceum.ludus.core.AmbientSprite
import com.timpsonlyceum.ludus.core.AmbientTrack
import com.timpsonlyceum.ludus.core.AnswerVerdict
import com.timpsonlyceum.ludus.core.AtlasCountry
import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.core.GameSpec
import com.timpsonlyceum.ludus.core.Geo
import com.timpsonlyceum.ludus.core.GeoAtlas
import com.timpsonlyceum.ludus.core.GeoShapes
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
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.measureTextPt
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.rememberGameTime
import com.timpsonlyceum.ludus.core.rounded
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.HUDSpace
import com.timpsonlyceum.ludus.kit.LibrarySpeakerButton
import com.timpsonlyceum.ludus.kit.shellFrame
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

// MARK: - Pigeon Post  (Globe Trotters · tap the real map)  — PigeonPostView.swift
//
// Pippa the carrier pigeon lives on the lighthouse. Each letter has an address; tap the place on the
// real world map and she flies there. Right place: she drops the letter and the place lights up.
// Wrong place: she lands, the map says where she actually is ("That's Asia!"), then she flies on to
// the right place, which glows — every miss shows the answer.
//
// Continuous difficulty (tuned off `d`, never the level): continents (1) → oceans (2) → famous
// countries (3) → rivers, mountains & deserts (4.5) → more countries (5.5) → latitude & longitude (7)
// → smaller countries (8); continent colours and badges fade (d 2 → 4), the clue line fades
// (d 5 → 7); a patience bar from d 8.8 (24 s → 10 s by d 11); lat/long tolerance 14° → 7°.

private class PPFeature(
    val name: String, val icon: String, val kind: String,     // kind: "river", "mountains", "desert", "reef", "mountain"
    val line: List<Pair<Double, Double>>,                      // lat, lon polyline (one point = a spot)
    val radius: Double,                                        // tolerance, degrees
    val hint: String,
    val minD: Double,
    val region: String = "",                                   // continent the map zooms to
)

private fun ll(vararg v: Double): List<Pair<Double, Double>> = (v.indices step 2).map { v[it] to v[it + 1] }

/** Rivers, ranges and deserts. Coordinates follow each feature's real course/extent (decimal degrees). */
private val ppFeatures = listOf(
    PPFeature("Sahara Desert", "🐪", "desert", ll(22.0, -10.0, 23.0, 0.0, 24.0, 10.0, 24.0, 20.0, 23.0, 28.0),
        7.0, "The biggest hot desert — north Africa", 4.5, "Africa"),
    PPFeature("Nile River", "🐊", "river",
        ll(31.4, 31.0, 30.0, 31.2, 27.0, 31.0, 24.0, 32.9, 21.0, 30.8, 18.0, 31.5, 15.6, 32.5, 12.0, 32.6, 9.0, 30.5, 4.8, 31.6, 1.0, 32.5, -1.0, 33.0),
        3.5, "The longest river in Africa — it flows north to Egypt", 4.5, "Africa"),
    PPFeature("Amazon River", "🐸", "river",
        ll(-0.5, -50.0, -2.0, -54.5, -3.1, -60.0, -3.4, -64.5, -4.0, -69.0, -4.3, -73.0),
        3.5, "A giant river through the rainforest of South America", 4.5, "South America"),
    PPFeature("Himalayas", "🏔️", "mountains",
        ll(35.0, 74.5, 32.0, 78.0, 29.5, 81.5, 28.0, 85.0, 27.8, 88.0, 27.8, 91.0, 28.2, 95.0),
        3.5, "The highest mountains — north of India", 4.5, "Asia"),
    PPFeature("Andes Mountains", "🦙", "mountains",
        ll(10.0, -72.0, 2.0, -77.0, -6.0, -78.0, -14.0, -73.0, -20.0, -68.0, -28.0, -69.0, -35.0, -70.0, -42.0, -71.5, -50.0, -73.0),
        3.0, "The long mountains down the west side of South America", 5.0, "South America"),
    PPFeature("Rocky Mountains", "🐻", "mountains",
        ll(60.0, -127.0, 54.0, -120.0, 49.0, -114.0, 45.0, -111.0, 41.0, -106.5, 36.0, -105.5),
        4.0, "Big mountains in the west of North America", 5.5, "North America"),
    PPFeature("Mississippi River", "🚣", "river",
        ll(47.2, -95.2, 44.5, -92.0, 41.5, -90.8, 38.6, -90.2, 35.0, -90.1, 32.3, -91.0, 30.0, -90.7, 29.2, -89.3),
        3.0, "A great river flowing south through the USA", 6.0, "North America"),
    PPFeature("Alps", "⛷️", "mountains", ll(44.2, 7.0, 45.9, 7.5, 46.5, 10.0, 47.1, 12.5, 47.5, 15.0),
        2.5, "Snowy mountains in the middle of Europe", 6.0, "Europe"),
    PPFeature("Great Barrier Reef", "🐠", "reef",
        ll(-11.0, 143.8, -15.0, 145.8, -18.5, 147.5, -21.5, 151.0, -24.0, 152.5),
        3.0, "A huge coral reef off north-east Australia", 6.5, "Oceania"),
    PPFeature("Gobi Desert", "🐫", "desert", ll(43.0, 97.0, 43.0, 103.0, 43.5, 108.0, 44.0, 112.0),
        4.5, "A cold desert in Mongolia and China", 7.0, "Asia"),
    PPFeature("Mount Kilimanjaro", "🗻", "mountain", ll(-3.07, 37.35),
        3.5, "Africa's highest mountain, in Tanzania", 7.5, "Africa"),
    PPFeature("Ural Mountains", "⛰️", "mountains", ll(67.5, 65.0, 63.0, 59.5, 59.0, 59.5, 55.0, 59.0, 51.5, 58.5),
        3.0, "Mountains between Europe and Asia, in Russia", 8.0, "Europe"),
    PPFeature("Yangtze River", "🐼", "river",
        ll(31.4, 121.6, 30.5, 117.0, 30.6, 114.3, 30.3, 111.0, 29.6, 106.5, 28.2, 104.5, 27.0, 101.0, 32.0, 96.0),
        3.0, "The longest river in Asia, across China", 8.0, "Asia"),
    PPFeature("Mount Everest", "🧗", "mountain", ll(27.99, 86.93),
        3.0, "The highest mountain on Earth, Nepal–China border", 8.5, "Asia"),
)

private class PPOceanInfo(val name: String, val icon: String, val hint: String)
private val ppOceans = listOf(
    PPOceanInfo("Pacific Ocean", "🐋", "The BIGGEST ocean — between Asia and the Americas"),
    PPOceanInfo("Atlantic Ocean", "⛵️", "Between the Americas and Europe & Africa"),
    PPOceanInfo("Indian Ocean", "🐢", "South of India, between Africa and Australia"),
    PPOceanInfo("Arctic Ocean", "🐻‍❄️", "Icy ocean at the very top of the world"),
    PPOceanInfo("Southern Ocean", "🐧", "Cold ocean all around Antarctica"),
)

/** Famous countries first (the 36 everyone's heard of), then rank 3, then 4–5 (not tiny ones). */
private val ppCountries: List<List<AtlasCountry>> by lazy {
    val shapes = HashMap<String, Int>()
    for (s in GeoShapes.all) if (s.name !in shapes) shapes[s.name] = s.rank
    fun pool(lo: Int, hi: Int): List<AtlasCountry> = GeoAtlas.countries.filter { c ->
        val r = shapes[c.name] ?: return@filter false
        if (r !in lo..hi || c.name.length > 22) return@filter false
        LH.mainBox(c).width >= 7 || lo <= 2
    }
    listOf(pool(1, 2), pool(3, 3), pool(4, 5))
}

/** A flag emoji from an ISO code ("FR" → 🇫🇷). */
internal fun lhFlagEmoji(iso: String): String =
    iso.uppercase().map { String(Character.toChars(0x1F1E6 + (it - 'A'))) }.joinToString("")

private fun ppFlag(name: String): String {
    Geo.countries.firstOrNull { it.name == name }?.flag?.let { return it }
    val iso = LHAtlasRings.iso[name] ?: return "📍"
    return lhFlagEmoji(iso)
}

private sealed class PPTarget {
    data class Continent(val c: String) : PPTarget()
    data class Ocean(val o: PPOceanInfo) : PPTarget()
    data class Country(val c: AtlasCountry) : PPTarget()
    data class Feature(val f: PPFeature) : PPTarget()
    data class LatLon(val a: Double, val b: Double) : PPTarget()
}

private class PPTask(val target: PPTarget, val title: String, val icon: String, val hint: String, val camera: Rect) {
    /** What the voice says: a command, with degrees read out ("30 degrees north"). */
    val spoken: String
        get() {
            if (target is PPTarget.LatLon) {
                fun deg(v: Double, pos: String, neg: String) = if (v == 0.0) "0 degrees" else "${abs(v).toInt()} degrees ${if (v > 0) pos else neg}"
                return "Deliver to ${deg(target.a, "north", "south")}, ${deg(target.b, "east", "west")}!"
            }
            return "Deliver to ${ppThe(title)}!"
        }

    /** Where Pippa delivers the letter (map space). */
    val home: Offset
        get() = when (target) {
            is PPTarget.Continent -> LH.anchor(target.c)
            is PPTarget.Ocean -> LH.oceanPin(target.o.name)
            is PPTarget.Country -> LH.pin(target.c)
            is PPTarget.Feature -> { val mid = target.f.line[target.f.line.size / 2]; LH.point(mid.first, mid.second) }
            is PPTarget.LatLon -> LH.point(target.a, target.b)
        }
}

/** A place name as it sits in a sentence: "the Pacific Ocean", "the United States", "Africa". */
private fun ppThe(name: String): String {
    val lead = listOf("United ", "Netherlands", "Philippines", "Central African", "Dominican", "Czech")
    val kinds = listOf(" Ocean", " Sea", " River", " Desert", " Mountains", "Gulf of", "Bay of", "Himalayas", "Alps",
        "Andes", "Great Barrier", "Ural", "Rocky", "Gambia", "Bahamas", "Democratic Republic")
    if (lead.any { name.startsWith(it) } || kinds.any { name.contains(it) }) return "the $name"
    return name
}

private fun ppLat(v: Double): String = if (v == 0.0) "0°" else "${abs(v).toInt()}°${if (v > 0) "N" else "S"}"
private fun ppLon(v: Double): String = if (v == 0.0) "0°" else "${abs(v).toInt()}°${if (v > 0) "E" else "W"}"

/** Degrees between two lat/lon points on the map (longitude shrunk by latitude). */
private fun ppDeg(a: Pair<Double, Double>, b: Pair<Double, Double>): Double {
    var dl = abs(a.second - b.second); if (dl > 180) dl = 360 - dl
    val k = cos((a.first + b.first) / 2 * PI / 180)
    return sqrt((a.first - b.first) * (a.first - b.first) + dl * dl * k * k)
}
/** Degrees from a point to a polyline (lat, lon). */
private fun ppDistance(p: Pair<Double, Double>, line: List<Pair<Double, Double>>): Double {
    if (line.size <= 1) return ppDeg(p, line[0])
    var best = Double.POSITIVE_INFINITY
    for (i in 0 until line.size - 1) {
        val a = line[i]; val b = line[i + 1]
        for (s in 0..10) {
            val t = s / 10.0
            best = min(best, ppDeg(p, (a.first + (b.first - a.first) * t) to (a.second + (b.second - a.second) * t)))
        }
    }
    return best
}

private class PPFlight(val from: Offset?, val to: Offset, val start: Double, val dur: Double)

private class PigeonModel : ArcadeModel(GameID.pigeonPost.rawValue) {
    enum class Stage { waiting, flying, delivered, wrong }
    var task by mutableStateOf(PPTask(PPTarget.Continent("Africa"), "Africa", "🦁", "", LH.world))
    var stage by mutableStateOf(Stage.waiting)
    var taskID by mutableIntStateOf(0)
    var said by mutableStateOf<String?>(null)          // what Pippa found where she landed ("That's Asia!")
    var tapped by mutableStateOf<Offset?>(null)
    var wrongCountry by mutableStateOf<String?>(null)
    var reveal by mutableStateOf(false)                // the right place is glowing
    var tLeft by mutableDoubleStateOf(0.0)
    var perQ by mutableDoubleStateOf(0.0)
    var clockOn by mutableStateOf(false)               // false while the letter is still arriving (bar sits full)
    var flight by mutableStateOf<PPFlight?>(null)
    private val recent = ArrayList<String>()
    /** The map view's shape (height ÷ width), reported by the view, so each letter's view fills it. */
    var mapAspect = 1.3f
    /** Where Pippa is landing, in the shell's space (the view supplies it), for the burst point. */
    var landingPoint: (() -> Offset?)? = null

    /** About 75 s a level for a child: ~6.5 s a letter at I → 8.5 s by VI: 10 a level (65–85 s). */
    override fun perLevel(level: Int): Int = 10

    // Aids that fade as the child grows.
    val badgeAlpha: Double get() = ramp(1.0, 0.0, from = 2.0, to = 4.0)
    val tintAlpha: Double get() = ramp(1.0, 0.15, from = 2.0, to = 4.5)
    val hintShown: Boolean get() = task.target is PPTarget.LatLon || d < 7
    val latTol: Double get() = ramp(14.0, 7.0, from = 7.0, to = 10.0)

    override fun onBegin() { recent.clear(); next() }

    fun next() {
        task = makeTask()
        stage = Stage.waiting; said = null; tapped = null; wrongCountry = null; reveal = false
        flight = null
        perQ = if (d < 8.8) 0.0 else paced(ramp(24.0, 10.0, from = 8.8, to = 11.0)); tLeft = perQ
        clockOn = false
        taskID += 1
        val id = taskID
        val start = { if (taskID == id && phase == Phase.playing) clockOn = true }
        // Read aloud to the younger players; the clock (if any) starts once the voice is done.
        if (d < 6) LibraryVoice.say(task.spoken, then = start)
        // Otherwise once the card has landed and the map has panned to the region.
        else Main.after(0.9) { start() }
    }

    private fun <T> fresh(pool: List<T>, name: (T) -> String): T {
        val ok = pool.filter { name(it) !in recent }
        val pick = (if (ok.isEmpty()) pool else ok).dicePick()!!
        recent.add(name(pick)); if (recent.size > 4) recent.removeAt(0)
        return pick
    }

    // Through LudusDice (one draw each, always), so LUDUS_SEED gives the same crop as iOS.
    private fun rnd(a: Float, b: Float): Float { val u = LudusDice.unit().toFloat(); return if (b > a) a + u * (b - a) else a }

    /** A view of `region` cropped to the map's own shape that still shows all of `focus` — placed
     *  off-centre at random, so "the middle" is never the answer. */
    private fun fill(region: Rect, focus: Rect): Rect {
        val a = max(0.5f, mapAspect)
        var w = region.width
        var h = region.height
        if (h / w < a) w = h / a else h = w * a
        var fc = focus.intersectionR(region)
        if (fc == null || fc.isEmpty) {
            val c = Offset(min(max(focus.midX, region.left), region.right), min(max(focus.midY, region.top), region.bottom))
            fc = rectXYWH(c.x - 1, c.y - 1, 2f, 2f)
        }
        val f = fc.insetBy(-max(6f, w * 0.08f), -max(6f, h * 0.08f))
        if (!(f.width <= w && f.height <= h)) return region.unionR(focus)
        val lo = Offset(max(region.left, f.right - w), max(region.top, f.bottom - h))
        val hi = Offset(min(region.right - w, f.left), min(region.bottom - h, f.top))
        val x = rnd(min(lo.x, hi.x), max(lo.x, hi.x))
        val y = rnd(min(lo.y, hi.y), max(lo.y, hi.y))
        return rectXYWH(x, y, w, h)
    }

    /** The world as a letter's view: whole while the youngest still need every continent in sight. */
    private fun worldView(focus: Offset, pad: Float = 40f): Rect {
        if (d < 2.5) return LH.world
        return fill(LH.world, rectXYWH(focus.x - pad, focus.y - pad, pad * 2, pad * 2))
    }

    fun makeTask(): PPTask {
        val kind = tier(listOf(1.0, 2.0, 3.0, 4.5, 5.5, 7.0, 8.0))
        when (kind) {
            0 -> {
                // Antarctica waits until the badges have faded a little.
                val pool = LH.continents.filter { it != "Antarctica" || d >= 2 }
                val c = fresh(pool) { it }
                return PPTask(PPTarget.Continent(c), c, LH.icon(c), "A continent", worldView(LH.anchor(c), 60f))
            }
            1 -> {
                val o = fresh(ppOceans) { it.name }
                return PPTask(PPTarget.Ocean(o), o.name, o.icon, o.hint, worldView(LH.oceanPin(o.name), 60f))
            }
            3 -> {
                val pool = ppFeatures.filter { it.minD <= d + 0.5 }
                val f = fresh(if (pool.isEmpty()) ppFeatures.take(4) else pool) { it.name }
                // Zoom to the feature's part of the world, so a river or a peak is a finger-sized target.
                val pts = f.line.map { LH.point(it.first, it.second) }
                var box: Rect? = null
                for (p in pts) box = box.unionP(p)
                val b = box!!
                val cam = fill(LH.region(f.region).unionR(b.insetBy(-30f, -30f)), b.insetBy(-8f, -8f))
                return PPTask(PPTarget.Feature(f), f.name, f.icon, f.hint, cam)
            }
            5 -> {
                val lat = listOf(-30, -15, 0, 15, 30, 45, 60).dicePick()!!.toDouble()
                val lon = (LudusDice.int(-11..11) * 15).toDouble()
                return PPTask(PPTarget.LatLon(lat, lon), "${ppLat(lat)}  ${ppLon(lon)}", "🧭",
                    "Latitude: N/S of the equator · Longitude: E/W of 0°", worldView(LH.point(lat, lon), 70f))
            }
            else -> {
                val pool = if (kind == 2) ppCountries[0] else (if (kind == 4) ppCountries[1] else ppCountries[2])
                val c = fresh(pool) { it.name }
                val cont = if (c.name == "Russia") "Europe" else c.continent
                var cam = if (c.name == "Russia") LH.world else LH.region(cont).unionR(LH.mainBox(c).insetBy(-10f, -10f))
                // A small country would be a few points wide on a whole-continent map: zoom to its neighbourhood.
                val mb = LH.mainBox(c)
                if (c.name != "Russia" && max(mb.width, mb.height) < cam.width * 0.07f) {
                    val w = max(cam.width * 0.4f, mb.width * 6)
                    val h = max(cam.height * 0.4f, mb.height * 6)
                    // Off-centre by a random amount, so "the middle of the map" isn't the answer.
                    val jx = rnd(-0.28f, 0.28f) * w
                    val jy = rnd(-0.25f, 0.25f) * h
                    cam = rectXYWH(mb.midX - w / 2 + jx, mb.midY - h / 2 + jy, w, h)
                }
                if (c.name != "Russia") cam = fill(cam, mb)
                return PPTask(PPTarget.Country(c), c.name, ppFlag(c.name), "In ${LH.continent(c, LH.pin(c))}", cam)
            }
        }
    }

    fun tick(dt: Double) {
        if (phase != Phase.playing || stage != Stage.waiting || perQ <= 0 || !clockOn) return
        tLeft -= dt
        if (tLeft <= 0) timeout()
    }

    private fun timeout() {
        stage = Stage.wrong; said = "Too slow — the letter's late!"
        miss(reason = "The letters piled up!", delay = 2.4)
        showAnswer(null)
    }

    /** Judges a tap (map space): right, or what was hit instead. */
    private fun judge(p: Offset, tol: Float): Pair<Boolean, String> {
        val land = if (p.y >= LH.iceTop) null else LH.country(p)
        val onIce = p.y >= LH.iceTop
        fun placeName(): String = if (onIce) "Antarctica" else land?.name ?: LH.water(p).name
        return when (val t = task.target) {
            is PPTarget.Continent -> {
                if (onIce) return (t.c == "Antarctica") to "Antarctica"
                val n = land ?: LH.countryNear(p, tol)
                if (n != null) {
                    val ks = LH.continentChoices(n, p)
                    return (t.c in ks) to (if (t.c in ks) t.c else ks[0])
                }
                false to LH.water(p).name
            }
            is PPTarget.Ocean -> {
                if (onIce) return false to "Antarctica — that's ice, not sea!"
                if (land != null) return false to "${land.name} — that's land!"
                val w = LH.water(p)
                (w.name == t.o.name) to w.name
            }
            is PPTarget.Country -> {
                if (land != null && land.name == t.c.name) return true to t.c.name
                if (land == null && LH.countryNear(p, tol)?.name == t.c.name) return true to t.c.name
                false to placeName()
            }
            is PPTarget.Feature -> {
                // Never tighter than a fingertip (`tol` ≈ 12 pt, in map units → degrees of longitude).
                val r = max(t.f.radius, tol * 0.36 * 1.4)
                val ok = ppDistance(LH.lat(p.y) to LH.lon(p.x), t.f.line) <= r
                ok to placeName()
            }
            is PPTarget.LatLon -> {
                val la = LH.lat(p.y)
                val lo = LH.lon(p.x)
                val ok = ppDeg(la to lo, t.a to t.b) <= latTol
                ok to "${ppLat((la / 5).rounded() * 5)} ${ppLon((lo / 5).rounded() * 5)}"
            }
        }
    }

    /** A tap on the map (map space). `tol` = how far (map units) a coast tap may be from land. */
    fun send(p: Offset, tol: Float) {
        if (phase != Phase.playing || stage != Stage.waiting) return
        val (ok, name) = judge(p, tol)
        tapped = p
        stage = Stage.flying
        Sfx.play(SfxKind.flap); Sfx.play(SfxKind.whoosh, 0.5f); Haptics.tap(0.4)
        val dur = 0.75
        flight = PPFlight(null, p, Main.now(), dur)
        Main.after(dur) {
            if (phase != Phase.playing) return@after
            if (ok) {
                stage = Stage.delivered; reveal = true
                said = "Delivered to ${ppThe(task.title)}!"
                // She lands with a flutter and a happy coo; the sparks fly from where she landed.
                Sfx.play(SfxKind.flap, 0.8f); Sfx.play(SfxKind.coo)
                landingPoint?.invoke()?.let { burst(it) }
                hit()
                Main.after(1.2) { if (phase == Phase.playing) next() }
            } else {
                stage = Stage.wrong
                Sfx.play(SfxKind.flap, 0.8f); Sfx.play(SfxKind.coo, 0.6f)
                val place = ppThe(name)
                said = "Coo? That's $place${if (place.endsWith("!")) "" else "."}"
                if (task.target is PPTarget.Country) LH.country(p)?.let { wrongCountry = it.name }
                miss(reason = "The letters got lost!", delay = 2.6)
                showAnswer(p)
            }
        }
    }

    /** Pippa flies on to the right place, which lights up; then the next letter. */
    private fun showAnswer(p: Offset?) {
        Main.after(0.9) {
            if (phase != Phase.playing) return@after
            flight = PPFlight(p, task.home, Main.now(), 0.8)
            reveal = true
            Sfx.play(SfxKind.sparkle)
            Sfx.play(SfxKind.flap, 0.6f)
        }
        Main.after(2.7) { if (phase == Phase.playing && !dying) next() }
    }

    /** The autoplayer waits for the card to be read (or land) and the clock to start, like a child. */
    override val botReady: Boolean get() = stage != Stage.waiting || clockOn
    override fun botAct(correct: Boolean) {
        if (stage != Stage.waiting) return
        if (correct) {
            var p = task.home
            (task.target as? PPTarget.Ocean)?.let { p = LH.oceanPin(it.o.name) }
            send(p, 4f)
        } else {
            // Somewhere plainly wrong: the far side of the world.
            val h = task.home
            send(Offset((h.x + 500) % 1000, max(200f, min(600f, 800 - h.y))), 4f)
        }
    }
}

private fun ppSelfCheck() {
    var fails = 0
    // Every country / feature / ocean pin must judge right at its own home.
    for (c in ppCountries.flatten()) {
        val p = LH.pin(c)
        if (!(LH.country(p)?.name == c.name || LH.countryNear(p, 3f)?.name == c.name)) { fails++; LudusDebug.log("SELFCHECK FAIL pin ${c.name}") }
    }
    for (o in ppOceans) {
        val p = LH.oceanPin(o.name)
        if (!(LH.country(p) == null && LH.water(p).name == o.name)) { fails++; LudusDebug.log("SELFCHECK FAIL ocean ${o.name}") }
    }
    for (c in LH.continents) {
        if (c == "Antarctica") continue
        val p = LH.anchor(c)
        val k = LH.country(p)?.let { LH.continent(it, p) }
        if (k != c) { fails++; LudusDebug.log("SELFCHECK FAIL anchor $c ${k ?: "sea"}") }
    }
    LH.selfCheckContinents()
    LudusDebug.log("SELFCHECK pigeonPost ${if (fails == 0) "OK" else "FAILED ($fails)"}: ${ppCountries.map { it.size }} countries")
}

// MARK: - Pippa

/** Pippa the pigeon, drawn (not an emoji) in a 60 × 60 box: grey body, petrol-green neck, a letter in her beak. */
private fun DrawScope.drawPigeon(flap: Float, facingLeft: Boolean, letter: Boolean, mood: PigeonModel.Stage, measurer: TextMeasurer) {
    scale(if (facingLeft) -1f else 1f, 1f, Offset(30f, 30f)) {
        // tail
        drawPath(Path().apply { moveTo(8f, 34f); lineTo(-6f, 28f); lineTo(-4f, 42f); close() }, colorHex(0x5d6670))
        // feet
        if (mood != PigeonModel.Stage.flying) {
            drawRoundRect(colorHex(0xe07a74), Offset(32 - 6f, 55 - 4.5f), Size(3f, 9f), CornerRadius(1.5f))
            drawRoundRect(colorHex(0xe07a74), Offset(32 + 3f, 55 - 4.5f), Size(3f, 9f), CornerRadius(1.5f))
        }
        // body
        drawOval(Brush.verticalGradient(listOf(colorHex(0xb8c0c9), colorHex(0x8a939e)), 22f, 54f), Offset(34 - 22f, 38 - 16f), Size(44f, 32f))
        drawOval(colorHex(0xd7dde3), Offset(40 - 13f, 44 - 8f), Size(26f, 16f))
        // neck sheen
        drawCircle(Brush.linearGradient(listOf(colorHex(0x4caf8f), colorHex(0x8a5fb5)), Offset(36f, 15f), Offset(58f, 37f)), 11f, Offset(47f, 26f))
        // head
        drawCircle(colorHex(0xa9b2bc), 11f, Offset(52f, 16f))
        drawCircle(Color.White, 4f, Offset(56f, 14f))
        drawCircle(colorHex(0x2a1a10), 2.25f, Offset(57f, 14f))
        drawPath(Path().apply { moveTo(61.5f, 15f); lineTo(70.5f, 18f); lineTo(61.5f, 21f); close() }, colorHex(0xe8a23a))
        if (letter) {
            rotate(-12f, Offset(76f, 24f)) {
                val o = Offset(76 - 10f, 24 - 7f)
                drawRoundRect(colorHex(0xfbf3df), o, Size(20f, 14f), CornerRadius(2f))
                drawRoundRect(colorHex(0x9c7b33), o, Size(20f, 14f), CornerRadius(2f), style = Stroke(1f))
                drawPath(Path().apply { moveTo(o.x, o.y); lineTo(o.x + 10, o.y + 7); lineTo(o.x + 20, o.y) }, colorHex(0x9c7b33), style = Stroke(1f))
                drawCircle(colorHex(0xc0392b), 2.5f, Offset(76f, 25f))
            }
        }
        // wing
        val wc = Offset(28f, 34 - flap * 6)
        rotate(-10 - flap * 70, Offset(wc.x + 17, wc.y)) {
            drawOval(Brush.verticalGradient(listOf(colorHex(0x9aa3ad), colorHex(0x6c757f)), wc.y - 9, wc.y + 9), Offset(wc.x - 17, wc.y - 9), Size(34f, 18f))
            drawRoundRect(colorHex(0x3f464d), Offset(wc.x + 4 - 10, wc.y + 4 - 4), Size(20f, 2.5f), CornerRadius(1.25f))
            drawRoundRect(colorHex(0x3f464d), Offset(wc.x + 4 - 8, wc.y + 4 + 1.5f), Size(16f, 2.5f), CornerRadius(1.25f))
        }
    }
    if (mood == PigeonModel.Stage.delivered) {
        drawTextPt(measurer, "\u2665\uFE0E", sysFont(14f, FontWeight.Black).copy(color = colorHex(Lu.coral)), Offset(if (facingLeft) 0f else 60f, -6f))
    }
}

/** A ✓ / ✗ pin (the shell's AnswerMark) centred at `c`, `d` points across. */
internal fun DrawScope.drawAnswerPin(verdict: AnswerVerdict, c: Offset, d: Float, alpha: Float = 1f) {
    drawCircle(Color.Black.opacity(0.18f), d / 2, Offset(c.x, c.y + d * 0.05f), alpha = alpha)
    drawCircle(Color.White, d / 2, c, alpha = alpha)
    drawCircle(colorHex(verdict.fill), d / 2 - d * 0.09f, c, alpha = alpha)
    if (verdict == AnswerVerdict.right) drawCheck(c, d * 0.5f, alpha)
    else {
        val a = d * 0.5f * 0.26f
        val sw = d * 0.5f * 0.17f
        drawLine(Color.White, Offset(c.x - a, c.y - a), Offset(c.x + a, c.y + a), sw, StrokeCap.Round, alpha = alpha)
        drawLine(Color.White, Offset(c.x + a, c.y - a), Offset(c.x - a, c.y + a), sw, StrokeCap.Round, alpha = alpha)
    }
}

// MARK: - View

/** The camera's flight between letters (plain fields; `to` is state so the view's derived rect follows). */
private class PPCamState {
    var from: Rect = LH.world
    var to by mutableStateOf(LH.world)
    var start = -1e9
    fun at(now: Double): Rect = LH.lerp(from, to, LH.smooth((now - start) / 0.7))
}

@Composable
fun PigeonPostView(onClose: () -> Unit) {
    val m = remember { PigeonModel() }
    val cam = remember { PPCamState() }
    var mapShell by remember { mutableStateOf(Rect.Zero) }
    val mapSize = remember { arrayOf(Size(300f, 400f)) }
    ArcadeShell(
        m, GameID.pigeonPost.spec ?: GameSpec("Pigeon Post", "", "", GameID.pigeonPost),
        accent = Lu.sky, onClose = onClose, backdrop = { PPSky(paused = m.phase != ArcadeModel.Phase.playing) },
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            HUDSpace(58f)
            PPLetterCard(m)
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                // The map takes all the space between the letter and Pippa's rail.
                val gw = maxWidth.value
                val full = max(200f, maxHeight.value - 74)
                LaunchedEffect(gw, full) { m.mapAspect = full / max(1f, gw) }
                mapSize[0] = Size(gw, full)
                PPMapArea(m, cam, Size(gw, full)) { mapShell = it }
            }
        }
    }
    LaunchedEffect(m.taskID) {
        if (m.taskID == 0) return@LaunchedEffect
        val now = Main.now()
        cam.from = cam.at(now); cam.to = m.task.camera; cam.start = now
    }
    DisposableEffect(Unit) {
        m.landingPoint = {
            val f = m.flight
            val shell = mapShell
            if (f == null || shell.width <= 0) null else {
                val size = shell.size
                val c = LH.Camera(ppMapCam(cam.at(Main.now()), size), size)
                val b = c.view(f.to)
                Offset(shell.left + min(max(b.x, 26f), size.width - 26), shell.top + min(max(b.y, 44f), size.height - 10))
            }
        }
        onDispose { m.landingPoint = null }
    }
    LaunchedEffect(Unit) {
        if (LudusDebug.has("LUDUS_SELFCHECK")) LudusDice.quietly { ppSelfCheck() }
        while (true) { delay(100); m.tick(0.1) }
    }
}

/** A view rect fitted to the map frame's shape: a rect shorter than the frame grows taller, but never
 *  past the Antarctic ice (the extra room is open northern sea). */
private fun ppMapCam(r: Rect, size: Size): Rect {
    val a = size.height / max(1f, size.width)
    val h = r.width * a
    if (h <= r.height) return r
    var g = rectXYWH(r.left, r.midY - h / 2, r.width, h)
    if (g.bottom > LH.world.bottom) g = g.offsetBy(0f, -min(g.bottom - LH.world.bottom, (h - r.height) / 2))
    return g
}

// MARK: The letter (the call)
@Composable
private fun PPLetterCard(m: PigeonModel) {
    key(m.taskID) {
        val t = m.task
        val grow = remember { Animatable(if (m.taskID == 0) 1f else 0f) }
        LaunchedEffect(Unit) { grow.animateTo(1f, swiftSpring(0.4, 0.75)) }
        Box(
            Modifier.fillMaxWidth().heightIn(min = 92.dp)
                .graphicsLayer {
                    val s = 0.9f + 0.1f * grow.value
                    scaleX = s; scaleY = s; transformOrigin = TransformOrigin(0.5f, 0f); alpha = grow.value.coerceIn(0f, 1f)
                }
                .lhParchment(),
        ) {
            Row(Modifier.fillMaxWidth().heightIn(min = 92.dp).padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(62.dp, 46.dp).graphicsLayer { rotationZ = -4f }
                    .drawBehind {
                        val r = CornerRadius(8.dp.toPx())
                        drawRoundRect(colorHex(0xfffaf0), cornerRadius = r)
                        drawRoundRect(colorHex(0x9c7b33), cornerRadius = r, style = Stroke(1.5f * density))
                    }, contentAlignment = Alignment.Center) {
                    LHEmoji(t.icon, 34f)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    LuText("PLEASE DELIVER TO", luFont(13f, Heavy).tracking(1.5f), colorHex(lhInkSoft))
                    LuText(t.title, luSerif(if (t.title.length > 16) 23f else 28f, FontWeight.Black), colorHex(lhInk),
                        maxLines = if (t.title.length > 20) 2 else 1, minimumScaleFactor = 0.7f)
                    if (m.hintShown && t.hint.isNotEmpty()) {
                        LuText(t.hint, luFont(13f, FontWeight.Bold), colorHex(lhInkSoft), maxLines = 2, minimumScaleFactor = 0.7f)
                    }
                }
                Spacer(Modifier.width(0.dp))   // iOS's Spacer(minLength: 0): one more spaced gap
                LibrarySpeakerButton(size = 44f) { LibraryVoice.say(t.spoken) }
            }
            if (m.perQ > 0 && m.stage == PigeonModel.Stage.waiting) {
                LHPatienceBar({ m.tLeft }, m.perQ, Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = 5.dp))
            }
        }
    }
}

// MARK: The map
@Composable
private fun PPMapArea(m: PigeonModel, cam: PPCamState, size: Size, onShell: (Rect) -> Unit) {
    val time = rememberGameTime(m.phase)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current.density
    // The view rect: easing between letters, still otherwise (so the chart redraws only while it moves).
    val camRect by remember(size) { derivedStateOf { ppMapCam(cam.at(time.value), size) } }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.padding(0.dp).size(size.width.dp, size.height.dp)
                .dropShadow(RoundedCornerShape(18.dp), Color.Black.opacity(0.35f), 8.dp, 0.dp, 4.dp)
                .drawBehind { drawRoundRect(colorHex(0x3f87b3), cornerRadius = CornerRadius(18.dp.toPx())) }
                .clip(RoundedCornerShape(18.dp))
                .shellFrame(onShell)
                // TalkBack: the map is one element; a continent letter can be sent from its actions.
                .semantics {
                    contentDescription = "World map"
                    onClick(label = "Tap the map where the letter goes") { false }
                    if (m.task.target is PPTarget.Continent) customActions = LH.continents.map { c ->
                        CustomAccessibilityAction("Send to $c") { m.send(LH.anchor(c), 12 / LH.Camera(camRect, size).scale); true }
                    }
                }
                .pointerInput(size) {   // camRect is remembered per size: re-install with the new one
                    detectTapGestures { v ->
                        val c = LH.Camera(camRect, size)
                        m.send(c.map(Offset(v.x / density, v.y / density)), 12 / c.scale)
                    }
                },
        ) {
            PtCanvas(Modifier.fillMaxSize()) { sz ->
                drawRect(Brush.verticalGradient(listOf(colorHex(0x6fb6d6), colorHex(0x3f87b3)), 0f, sz.height), size = sz)
            }
            // Wave marks: drawn for the camera, slid sideways on an 8 s loop.
            PtCanvas(Modifier.fillMaxSize().graphicsLayer {
                val c = LH.Camera(camRect, size)
                translationX = (ppWaveDrift(time.value) * c.scale) * density
            }) { sz -> drawPPWaves(LH.Camera(camRect, sz)) }
            // The chart: redrawn only when the camera or what it shows changes.
            val task = m.task
            val reveal = m.reveal
            val tint = m.tintAlpha
            val wrong = m.wrongCountry
            PtCanvas(Modifier.fillMaxSize()) { sz -> drawPPChart(LH.Camera(camRect, sz), task, reveal, tint, wrong, measurer) }
            // A ship bobbing along the top of the chart.
            PtCanvas(Modifier.fillMaxSize()) { sz ->
                val c = LH.Camera(camRect, sz)
                val ns = ppNorthSea(c.visible) ?: return@PtCanvas
                val t = time.value
                val bob = sin(t * 1.3).toFloat() * 3
                val v = c.view(Offset(LH.world.right - 190, ns.first + bob))
                rotate((sin(t * 1.1) * 3).toFloat(), v) {
                    drawTextPt(measurer, "⛵", sysFont(ns.second * 0.9f * c.scale), v)
                }
            }
            // Pale frame stroke.
            Canvas(Modifier.fillMaxSize()) {
                drawRoundRect(colorHex(0x9c7b33), Offset(1.5f * density, 1.5f * density),
                    Size(this.size.width - 3 * density, this.size.height - 3 * density), CornerRadius(16.5f * density), style = Stroke(3 * density))
            }
        }
        // The continent picture badges for pre-readers (fade out as d rises).
        val a = m.badgeAlpha * (if (m.stage == PigeonModel.Stage.waiting) 1.0 else 0.35)
        if (a > 0.01) {
            PtCanvas(Modifier.size(size.width.dp, size.height.dp)) { sz ->
                val c = LH.Camera(camRect, sz)
                if (c.rect.width <= 600) return@PtCanvas
                for (k in LH.continents) {
                    val v = c.view(LH.anchor(k))
                    val ts = measureTextPt(measurer, LH.icon(k), sysFont(22f))
                    drawCircle(Color.White.opacity(0.75f), max(ts.width, ts.height) / 2 + 3, v, alpha = a.toFloat())
                    drawTextPt(measurer, LH.icon(k), sysFont(22f), v, alpha = a.toFloat())
                }
            }
        }
        PPSaid(m, size)
        PPPerch(m, size)
        PPPigeonLayer(m, size, { camRect }, time)
    }
}

private fun ppWaveDrift(now: Double): Float = ((now % 8) / 8).toFloat() * 60f

/** The wave marks on open water (repeat every `step`, so the slide is seamless). */
private fun DrawScope.drawPPWaves(cam: LH.Camera) {
    val step = 60f
    cam.apply(this) {
        val vis = cam.visible
        var y = floor(vis.top / step) * step
        val marks = Path()
        while (y < vis.bottom) {
            var x = floor(vis.left / step) * step - step
            while (x < vis.right) {
                marks.moveTo(x, y + 6); marks.quadraticTo(x + 7, y, x + 14, y + 6)
                x += step
            }
            y += step / 2
        }
        drawPath(marks, Color.White.opacity(0.18f), style = Stroke(1.4f / cam.scale))
    }
}

@Composable
private fun PPSaid(m: PigeonModel, size: Size) {
    val said = m.said
    if (said != null && m.stage != PigeonModel.Stage.waiting && m.stage != PigeonModel.Stage.flying) {
        key(said, m.stage) {
            val pop = remember { Animatable(0f) }
            LaunchedEffect(Unit) { pop.animateTo(1f, swiftSpring(0.35, 0.6)) }
            val good = m.stage == PigeonModel.Stage.delivered
            Box(Modifier.size(size.width.dp, size.height.dp), contentAlignment = Alignment.BottomCenter) {
                LuText((if (good) "✓ " else "✗ ") + said, luFont(17f, Heavy), colorHex(lhInk), maxLines = 1, minimumScaleFactor = 0.7f,
                    modifier = Modifier.padding(start = 10.dp, end = 10.dp, bottom = 26.dp - 16.dp)
                        .graphicsLayer { scaleX = pop.value; scaleY = pop.value; alpha = pop.value.coerceIn(0f, 1f) }
                        .drawBehind {
                            val r = CornerRadius(size.height / 2)
                            drawRoundRect(colorHex(if (good) 0xd6f0c8 else 0xfbe3d6), cornerRadius = r)
                            drawRoundRect(colorHex(if (good) Lu.mint else Lu.coral), Offset(density, density),
                                Size(this.size.width - 2 * density, this.size.height - 2 * density), CornerRadius(r.x - density), style = Stroke(2 * density))
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp))
            }
        }
    }
}

/** The lighthouse gallery rail under the map, where Pippa waits. */
@Composable
private fun PPPerch(m: PigeonModel, size: Size) {
    val measurer = rememberTextMeasurer()
    val waiting = m.stage == PigeonModel.Stage.waiting
    PtCanvas(Modifier.size(size.width.dp, size.height.dp)) { _ ->
        val cy = size.height + 44
        drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xd8c9a8), colorHex(0xa8946b)), cy - 8, cy + 8),
            Offset(0f, cy - 8), Size(size.width, 16f), CornerRadius(6f))
        for (i in 0 until 14) {
            drawRoundRect(colorHex(0x8a7350), Offset(8 + i * 23f, cy + 22 - 15), Size(5f, 30f), CornerRadius(2.5f))
        }
        if (waiting) {
            val st = luFont(14f, Heavy).copy(color = colorHex(lhInk))
            val txt = "👆 Tap the map where my letter goes!"
            val ts = measureTextPt(measurer, txt, st)
            val w = ts.width + 20
            val h = ts.height + 10
            val top = cy - 22 - h / 2
            drawRoundRect(Color.White.opacity(0.85f), Offset(92f, top), Size(w, h), CornerRadius(h / 2))
            drawTextPt(measurer, txt, st, Offset(92 + w / 2, top + h / 2))
        }
    }
}

@Composable
private fun PPPigeonLayer(m: PigeonModel, size: Size, camRect: () -> Rect, time: androidx.compose.runtime.State<Double>) {
    val measurer = rememberTextMeasurer()
    PtCanvas(Modifier.size(size.width.dp, size.height.dp)) { sz ->
        val now = if (m.phase == ArcadeModel.Phase.playing) time.value else Main.now()
        val c = LH.Camera(camRect(), sz)
        val home = Offset(44f, size.height + 18)
        var pos = home
        var flying = false
        var facingLeft = false
        val f = m.flight
        if (f != null) {
            val a = f.from?.let(c::view) ?: home
            val b = c.view(f.to)
            val t = LH.smooth((now - f.start) / f.dur)
            val lift = min(140f, hypot(b.x - a.x, b.y - a.y) * 0.35f)
            pos = Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t - lift * 4 * t * (1 - t))
            flying = t < 1
            facingLeft = b.x < a.x
            if (t >= 1) pos = b
            // Keep her (and her pin) inside the map frame, even for a tap on its very edge.
            if (f.from != null || t > 0.5f) pos = Offset(min(max(pos.x, 26f), size.width - 26), min(max(pos.y, 44f), size.height - 10))
        }
        // Just landed: a flutter of the wings as she settles.
        val landT = f?.let { now - it.start - it.dur } ?: -1.0
        val flap = if (flying) ((sin(now * 22) + 1) / 2).toFloat()
        else if (landT >= 0 && landT < 0.5) (0.25 + 0.5 * (sin(landT * 38) + 1) / 2 * (1 - landT / 0.5)).toFloat()
        else if (m.stage == PigeonModel.Stage.waiting) (0.1 + 0.1 * sin(now * 3)).toFloat() else 0.25f
        val landed = f != null && !flying
        val showLetter = !(landed && m.stage == PigeonModel.Stage.delivered)
        if (landed) {   // a pin where she landed: a check mark or a cross, not colour alone
            drawAnswerPin(if (m.stage == PigeonModel.Stage.delivered || m.reveal) AnswerVerdict.right else AnswerVerdict.wrong, pos, 18f)
        }
        val s = if (flying) 1.05f else 0.95f
        val py = pos.y - (if (landed) 22 else 0)
        translate(pos.x - 30, py - 30) {
            scale(s, s, Offset(30f, 30f)) {
                drawPigeon(flap, facingLeft, showLetter, if (flying) PigeonModel.Stage.flying else m.stage, measurer)
            }
        }
    }
}

// MARK: Drawing the map

/** The north sea's geometry (null when there's no room for it): where the rose and ship sit, and their size. */
private fun ppNorthSea(vis: Rect): Pair<Float, Float>? {
    val room = LH.world.top - vis.top
    if (room <= 70) return null
    val titled = room > 260
    return (vis.top + room * (if (titled) 0.64f else 0.55f)) to min(150f, room * (if (titled) 0.2f else 0.36f))
}

/** When the whole world sits in a tall frame, the open sea above the Arctic gets an old chart's
 *  furniture: a compass rose (north up) on the left (and, on a phone, the chart's title scroll). */
private var loggedRoom = -1f

private fun DrawScope.drawNorthSea(vis: Rect, measurer: TextMeasurer) {
    val room = LH.world.top - vis.top
    if (com.timpsonlyceum.ludus.core.LudusDebug.isDebug && com.timpsonlyceum.ludus.core.LudusDebug.has("LUDUS_PACE") && kotlin.math.abs(room - loggedRoom) > 1) {
        loggedRoom = room; com.timpsonlyceum.ludus.core.LudusDebug.log("[Pigeon] sea room ${room.toInt()}")
    }
    if (room <= 70) return
    val titled = room > 260
    val cy = vis.top + room * (if (titled) 0.64f else 0.55f)
    val r = min(150f, room * (if (titled) 0.2f else 0.36f))
    val ink = colorHex(0xfdf6e3)
    if (titled) drawCartouche(Offset(LH.world.midX, vis.top + room * 0.28f), min(64f, room * 0.085f), measurer)
    translate(LH.world.left + 150, cy) {
        val o = 0.9f
        drawCircle(ink.opacity(0.7f), r * 0.78f, Offset.Zero, alpha = o, style = Stroke(r * 0.03f))
        drawCircle(ink.opacity(0.45f), r * 0.62f, Offset.Zero, alpha = o, style = Stroke(r * 0.02f))
        // Eight points: the four long ones split light/dark like an engraved rose.
        for (k in 0 until 8) {
            val long = k % 2 == 0
            val len = r * (if (long) 0.95f else 0.55f)
            val wid = r * (if (long) 0.16f else 0.11f)
            rotate(k * 45f, Offset.Zero) {
                val left = Path().apply { moveTo(0f, 0f); lineTo(0f, -len); lineTo(-wid, -wid); close() }
                val right = Path().apply { moveTo(0f, 0f); lineTo(0f, -len); lineTo(wid, -wid); close() }
                drawPath(left, if (k == 0) colorHex(0xc0392b) else ink, alpha = o)
                drawPath(right, if (k == 0) colorHex(0x8e2a1f) else colorHex(0x9c7b33), alpha = o)
            }
        }
        drawCircle(colorHex(0x9c7b33), r * 0.07f, Offset.Zero, alpha = o)
        drawTextPt(measurer, "N", luSerif(r * 0.34f, FontWeight.Black).copy(color = ink), Offset(0f, -r * 1.18f), alpha = o)
    }
}

/** A parchment scroll across the top of the chart: ORBIS TERRARUM ("the circle of the lands"). */
private fun DrawScope.drawCartouche(p: Offset, fs: Float, measurer: TextMeasurer) {
    val st = luSerif(fs, FontWeight.Bold).copy(color = colorHex(lhInk))
    val tw = measureTextPt(measurer, "ORBIS TERRARUM", st).width
    val w = tw + fs * 2.2f
    val h = fs * 1.9f
    val body = rectXYWH(p.x - w / 2, p.y - h / 2, w, h)
    val paper = colorHex(0xf6ead0)
    val shade = colorHex(0xd9c393)
    val edge = colorHex(0x9c7b33)
    // Rolled ends: a curl on each side, a little lower and darker than the face.
    for (side in listOf(-1f, 1f)) {
        val x = if (side < 0) body.left else body.right
        val curl = rectXYWH(x - fs * 0.55f, body.top + fs * 0.25f, fs * 1.1f, h)
        drawRoundRect(shade, curl.topLeft, curl.size, CornerRadius(fs * 0.5f))
        drawRoundRect(edge, curl.topLeft, curl.size, CornerRadius(fs * 0.5f), style = Stroke(fs * 0.05f))
    }
    drawRoundRect(Color.Black.opacity(0.18f), Offset(body.left, body.top + fs * 0.12f), body.size, CornerRadius(fs * 0.2f))
    drawRoundRect(Brush.verticalGradient(listOf(paper, shade), body.top, body.bottom), body.topLeft, body.size, CornerRadius(fs * 0.2f))
    drawRoundRect(edge, body.topLeft, body.size, CornerRadius(fs * 0.2f), style = Stroke(fs * 0.06f))
    val inner = body.insetBy(fs * 0.22f, fs * 0.22f)
    drawRoundRect(colorHex(0xb2442e).opacity(0.45f), inner.topLeft, inner.size, CornerRadius(fs * 0.12f), style = Stroke(fs * 0.03f))
    drawTextPt(measurer, "ORBIS TERRARUM", st, Offset(p.x, p.y + fs * 0.04f))
}

/** The still chart over the sea and its waves: grid, compass rose, lands, the reveal, labels. */
private fun DrawScope.drawPPChart(cam: LH.Camera, task: PPTask, reveal: Boolean, tint: Double, wrong: String?, measurer: TextMeasurer) {
    val line = 0.7f / cam.scale
    val vis = cam.visible
    val target = task.target
    val isLatLon = target is PPTarget.LatLon
    cam.apply(this) {
        // Lat/long grid: always faint, clearer on lat/long letters.
        LH.drawGrid(this, if (isLatLon) 15.0 else 30.0, if (isLatLon) 0.35 else 0.12, line * (if (isLatLon) 1.4f else 1f), Color.White)
        drawNorthSea(vis, measurer)

        // Land.
        val land = colorHex(0xe9dcb8)
        val answerCountry = (target as? PPTarget.Country)?.c?.name
        val answerContinent = (target as? PPTarget.Continent)?.c
        val tints = HashMap<String, Color>()
        // On the reveal the other lands go plain, so the green answer can't be mistaken for a tint.
        for (k in LH.continents) tints[k] = if (tint > 0.2 && !reveal) land.mix(colorHex(LH.hex(k)), tint * 0.85) else land
        LH.drawLand(this, vis, line) { country, cont ->
            if (reveal && answerCountry != null && country.name == answerCountry) colorHex(Lu.mint)
            else if (reveal && answerContinent != null && cont == answerContinent) colorHex(Lu.mint)
            else if (wrong != null && country.name == wrong) colorHex(Lu.coral).opacity(0.85f)
            else tints[cont] ?: land
        }
        // Thrace (Europe) and Sinai (Asia) are coloured — and revealed — by their own continent.
        for (r in LH.splitRegions) {
            if (r.country == wrong) continue
            val country = GeoAtlas.countries.firstOrNull { it.name == r.country } ?: continue
            if (!country.box.intersectsR(vis)) continue
            if (reveal && answerCountry == r.country) continue
            clipPath(r.path) {
                val col = if (reveal && answerContinent == r.continent) colorHex(Lu.mint) else (tints[r.continent] ?: land)
                drawPath(country.path, col)
                drawPath(country.path, Color.Black.opacity(0.28f), style = Stroke(line))
            }
        }
        // Antarctica.
        val iceRight = reveal && answerContinent == "Antarctica"
        drawPath(LH.antarctica, colorHex(if (iceRight) Lu.mint else 0xf4fbff))
        drawPath(LH.antarctica, colorHex(0x9cc3d8), style = Stroke(line * 1.5f))

        // The revealed feature / ocean / lat-long target.
        if (reveal) {
            when (target) {
                is PPTarget.Feature -> {
                    val f = target.f
                    val pts = f.line.map { LH.point(it.first, it.second) }
                    if (pts.size == 1) {
                        drawCircle(colorHex(Lu.mint).opacity(0.55f), (f.radius * 2.2).toFloat(), pts[0])
                    } else {
                        val p = Path().apply { moveTo(pts[0].x, pts[0].y); for (q in pts.drop(1)) lineTo(q.x, q.y) }
                        val hex = when (f.kind) { "river" -> 0x1f6fd1; "desert" -> 0xe8b04a; "reef" -> 0xff7f9a; else -> 0x7a5230 }
                        drawPath(p, colorHex(Lu.mint).opacity(0.5f), style = Stroke((f.radius * 4).toFloat(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                        drawPath(p, colorHex(hex), style = Stroke(if (f.kind == "river") 2.4f else 5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
                is PPTarget.Ocean -> {
                    val p = LH.oceanPin(target.o.name)
                    drawOval(colorHex(Lu.mint).opacity(0.45f), Offset(p.x - 40, p.y - 26), Size(80f, 52f))
                }
                is PPTarget.LatLon -> {
                    val p = LH.point(target.a, target.b)
                    drawLine(colorHex(Lu.mint), LH.point(target.a, -180.0), LH.point(target.a, 180.0), 2 / cam.scale)
                    drawLine(colorHex(Lu.mint), LH.point(84.0, target.b), Offset(p.x, LH.iceTop), 2 / cam.scale)
                }
                else -> {}
            }
        }
    }
    // Lat/long labels along the edges (in view space).
    if (isLatLon) {
        val st = luFont(13f, Heavy).copy(color = colorHex(lhInk))
        var lat = -30.0
        while (lat <= 60) {
            val p = cam.view(LH.point(lat, 0.0))
            if (p.y > 8 && p.y < cam.size.height - 8) drawTextPt(measurer, ppLat(lat), st, Offset(22f, p.y))
            lat += 15
        }
        // Longitudes on two staggered rows, so neighbours never run into each other.
        var k = 0
        var lon = -150.0
        while (lon <= 150) {
            val p = cam.view(LH.point(0.0, lon))
            val yy = min(cam.view(Offset(0f, LH.iceTop - 6)).y, cam.size.height - 26) + (if (k % 2 == 0) 0 else 16)
            if (p.x > 14 && p.x < cam.size.width - 14) drawTextPt(measurer, ppLon(lon), st, Offset(p.x, yy))
            lon += 30; k += 1
        }
    }
}

/** The sky above the lighthouse: soft dawn blue with drifting clouds (ambient sprites, still off play). */
@Composable
private fun PPSky(paused: Boolean) {
    val clouds = remember {
        listOf(Size(130f, 56f), Size(180f, 74f)).map { sz -> AmbientArt(sz) { s -> drawLHCloud(s.width, s.height, Color.White.opacity(0.85f)) } }
    }
    Box(Modifier.fillMaxSize()) {
        PtCanvas(Modifier.fillMaxSize()) { sz ->
            drawRect(Brush.verticalGradient(listOf(colorHex(0x8fd0ef), colorHex(0xc9e8f2), colorHex(0xf7e2c0)), 0f, sz.height), size = sz)
        }
        AmbientLayer(Modifier.fillMaxSize(), fps = 15.0, paused = paused) { size ->
            val span = size.width + 240.0
            (0 until 4).map { i ->
                val speed = 8 + i * 3.0
                val start = i * 170.0
                AmbientSprite(clouds[i % 2], Offset(0f, listOf(120f, 300f, 520f, 760f)[i] / 874f * size.height), tracks = listOf(
                    AmbientTrack("position.x", span / speed) { t -> (t * speed + start) % span - 120 }))
            }
        }
    }
}
