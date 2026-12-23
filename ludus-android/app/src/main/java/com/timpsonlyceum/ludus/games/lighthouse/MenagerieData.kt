package com.timpsonlyceum.ludus.games.lighthouse

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import com.timpsonlyceum.ludus.core.GeoAtlas
import com.timpsonlyceum.ludus.core.Ludus
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.Main
import kotlinx.coroutines.delay
import kotlinx.coroutines.yield
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

// MARK: - The Escaped Menagerie — content + map geometry  (MenagerieData.swift)
//
// The deck lives in assets/menagerie.json (copied from the iOS Resources): every animal's NATIVE WILD
// range as atlas countries (optionally boxed to a lat/lon window), the polar zones, or the
// Galápagos (drawn here). The same file holds the biome map as coarse lat/lon polygons with a fixed
// precedence: polar > mountains > desert > rainforest > grassland > forest (all other land).

internal enum class EMBiome(val raw: String) {
    polar("polar"), mountains("mountains"), desert("desert"), rainforest("rainforest"), grassland("grassland"), forest("forest");

    val label: String get() = when (this) {
        polar -> "Ice & tundra"; mountains -> "Mountains"; desert -> "Desert"
        rainforest -> "Rainforest"; grassland -> "Grassland"; forest -> "Forest"
    }
    /** How it sits in a sentence ("to the desert", "to the Arctic ice"). */
    val spoken: String get() = when (this) {
        polar -> "the frozen polar lands"; mountains -> "the mountains"; desert -> "the desert"
        rainforest -> "the rainforest"; grassland -> "the grassland"; forest -> "the forest"
    }
    val icon: String get() = when (this) {
        polar -> "🧊"; mountains -> "🏔️"; desert -> "🏜️"
        rainforest -> "🌴"; grassland -> "🌾"; forest -> "🌲"
    }
    val hex: Int get() = when (this) {
        polar -> 0xeef6fb; mountains -> 0x9c8574; desert -> 0xedc97e
        rainforest -> 0x23824a; grassland -> 0xc9cf6a; forest -> 0x76ad6a
    }

    companion object {
        /** Precedence for overlapping polygons (forest = whatever land is left). */
        val order = listOf(polar, mountains, desert, rainforest, grassland)
        fun of(raw: String?): EMBiome? = entries.firstOrNull { it.raw == raw }
    }
}

/** One piece of an animal's range. */
internal sealed class EMPart {
    data class Country(val name: String, val lat: ClosedFloatingPointRange<Double>?, val lon: ClosedFloatingPointRange<Double>?) : EMPart()
    object Arctic : EMPart()
    object Antarctic : EMPart()
    object Galapagos : EMPart()

    val countryName: String?
        get() = when (this) {
            is Country -> name
            Galapagos -> "Ecuador"
            else -> null
        }
}

internal sealed class EMLook {
    data class Emoji(val e: String) : EMLook()
    data class Tint(val e: String, val how: String) : EMLook()      // emoji, tint name (snow, dark, gold, sand)
    data class Drawn(val k: String) : EMLook()
}

internal class EMAnimal(
    val id: String,
    val look: EMLook,
    val name: String,
    val fame: Int,
    val cont: Boolean,                  // may appear in "which continent?" rounds
    val homes: List<String>,            // continents taught
    val biome: EMBiome?,
    val star: String?,                  // the famous single home country (country rounds)
    val twins: List<String>,
    val fact: String,
    val parts: List<EMPart>,
) {
    override fun equals(other: Any?): Boolean = other is EMAnimal && other.id == id
    override fun hashCode(): Int = id.hashCode()

    /** The name mid-sentence: "the zebra", but "the Nile crocodile". */
    val lower: String
        get() {
            val proper = setOf("Nile", "Galápagos", "Humboldt", "Adélie", "Komodo", "Przewalski's", "Weddell", "Burmese",
                "Tasmanian", "Alpine", "Barbary")
            val first = name.split(" ").firstOrNull() ?: ""
            if (first in proper) return name
            return name.take(1).lowercase() + name.drop(1)
        }

    /** Every country of the range (Galápagos → Ecuador). */
    val countries: Set<String> get() = parts.mapNotNull { it.countryName }.toSet()
    val polar: Boolean get() = parts.any { it == EMPart.Arctic || it == EMPart.Antarctic }
    val arctic: Boolean get() = parts.any { it == EMPart.Arctic }
    val galapagos: Boolean get() = parts.any { it == EMPart.Galapagos }
}

/** What the range samples say about an animal (computed once, from the map itself). */
internal class EMRangeStats(
    val points: List<Offset>,                    // map points inside the range (land; sea ice for the Arctic)
    val continentShare: Map<String, Double>,
    val countries: Set<String>,                  // countries the range actually touches
    val biomeShare: Map<EMBiome, Double>,
    val box: Rect,
)

internal object EM {
    // MARK: Deck
    @Serializable private data class F(val biomes: Map<String, List<List<List<Double>>>>, val animals: List<A>)
    @Serializable private data class A(
        val id: String, val look: String, val name: String, val fame: Int,
        val cont: Boolean? = null, val homes: List<String>, val biome: String? = null, val star: String? = null,
        val twins: List<String>? = null, val fact: String, val range: List<String>,
    )

    private val file: F? by lazy {
        runCatching {
            val text = Ludus.context.assets.open("menagerie.json").bufferedReader().use { it.readText() }
            Json { ignoreUnknownKeys = true }.decodeFromString(F.serializer(), text)
        }.onFailure { LudusDebug.log("Menagerie: deck failed to load — $it") }.getOrNull()
    }

    val deck: List<EMAnimal> by lazy {
        file?.animals.orEmpty().map { a ->
            val look: EMLook = when {
                a.look.startsWith("draw:") -> EMLook.Drawn(a.look.drop(5))
                a.look.startsWith("tint:") -> {
                    val bits = a.look.split(":")
                    EMLook.Tint(if (bits.size > 1) bits[1] else "", if (bits.size > 2) bits[2] else "")
                }
                else -> EMLook.Emoji(a.look)
            }
            val parts = a.range.map { s ->
                when (s) {
                    "zone:arctic" -> EMPart.Arctic
                    "zone:antarctic" -> EMPart.Antarctic
                    "Galápagos" -> EMPart.Galapagos
                    else -> {
                        val bits = s.split("@")
                        val name = bits[0]
                        val v = if (bits.size == 2) bits[1].split(",").mapNotNull { it.toDoubleOrNull() } else emptyList()
                        if (v.size == 4) EMPart.Country(name, v[0]..v[1], v[2]..v[3]) else EMPart.Country(name, null, null)
                    }
                }
            }
            EMAnimal(a.id, look, a.name, a.fame, a.cont ?: true, a.homes, EMBiome.of(a.biome), a.star, a.twins.orEmpty(), a.fact, parts)
        }
    }
    val byID: Map<String, EMAnimal> by lazy { deck.associateBy { it.id } }

    /** Look-alikes, made symmetric. */
    fun twins(a: EMAnimal): List<EMAnimal> {
        val ids = a.twins.toMutableSet()
        for (b in deck) if (a.id in b.twins) ids.add(b.id)
        // In deck order, as on iOS (where a Set's order changes from launch to launch).
        return deck.filter { it.id in ids }
    }

    // MARK: Biomes
    val biomePolys: Map<EMBiome, List<LHPoly>> by lazy {
        val out = HashMap<EMBiome, List<LHPoly>>()
        for ((k, rings) in file?.biomes.orEmpty()) {
            val b = EMBiome.of(k) ?: continue
            out[b] = rings.map { ring -> LHPoly(ring.map { it[0] to it[1] }) }
        }
        out
    }

    /** Each biome's exact area (its polygons minus every higher-precedence one); forest = the rest. */
    val biomeRegion: Map<EMBiome, Path> by lazy {
        val out = HashMap<EMBiome, Path>()
        var taken = Path()
        for (b in EMBiome.order) {
            var mine = Path()
            for (p in biomePolys[b].orEmpty()) mine = Path.combine(PathOperation.Union, mine, p.path)
            out[b] = Path.combine(PathOperation.Difference, mine, taken)
            taken = Path.combine(PathOperation.Union, taken, mine)
        }
        val all = Path().apply { addRect(rectXYWH(-60f, -60f, 1120f, LH.iceTop + 60)) }
        out[EMBiome.forest] = Path.combine(PathOperation.Difference, all, taken)
        out
    }

    /** The biome at a map point (land assumed; the Antarctic band is polar ice). */
    fun biome(p: Offset): EMBiome {
        if (p.y >= LH.iceTop) return EMBiome.polar
        val q = wrap(p)
        for (b in EMBiome.order) if (biomePolys[b].orEmpty().any { it.contains(q) }) return b
        return EMBiome.forest
    }

    /** All the land, as one path (to clip the biome colours to). */
    val landPath: Path by lazy {
        Path().apply {
            for (c in GeoAtlas.countries) addPath(c.path)
            addPath(galapagosPath)
        }
    }

    // MARK: Galápagos (not in the atlas)
    private val galapagosIsles = listOf(
        Triple(-0.75, -91.1, 0.38), Triple(-0.4, -91.5, 0.2), Triple(-0.65, -90.35, 0.22), Triple(-0.85, -89.45, 0.18), Triple(-0.3, -90.6, 0.12),
    )
    val galapagosPath: Path by lazy {
        Path().apply {
            for ((la, lo, rr) in galapagosIsles) {
                val c = LH.point(la, lo)
                val r = (rr * 1000 / 360).toFloat()
                addOval(rectXYWH(c.x - r, c.y - r * 0.85f, r * 2, r * 1.7f))
            }
        }
    }
    val galapagosCentre: Offset by lazy { LH.point(-0.6, -90.6) }
    fun onGalapagos(p: Offset, tol: Float): Boolean {
        val q = wrap(p)
        return hypot(q.x - galapagosCentre.x, q.y - galapagosCentre.y) <= 4.5f + tol
    }

    // MARK: Places
    /** x folded into the atlas' 0…1000 (the map wraps sideways). */
    fun wrap(p: Offset): Offset {
        var x = p.x % 1000      // (Swift truncatingRemainder: the sign of the dividend)
        if (x < -6) x += 1000
        return Offset(x, p.y)
    }

    /** The atlas country at a point (fingertip tolerance for coasts), or "Galápagos". */
    fun countryName(p: Offset, tol: Float = 0f): String? {
        val q = wrap(p)
        if (q.y >= LH.iceTop) return null
        if (onGalapagos(q, tol)) return "Galápagos"
        LH.country(q)?.let { return it.name }
        if (tol > 0) LH.countryNear(q, tol)?.let { return it.name }
        return null
    }

    /** The continent at a point — judged exactly as Pigeon Post judges it. */
    fun continent(p: Offset, tol: Float = 0f): String? {
        val q = wrap(p)
        if (q.y >= LH.iceTop) return "Antarctica"
        val n = countryName(q, tol) ?: return null
        if (n == "Galápagos") return "South America"
        val c = GeoAtlas.named(n) ?: return null
        return LH.continent(c, q)
    }
    /** Every continent a drop here may fairly be called, best first. */
    fun continents(p: Offset, tol: Float = 0f): List<String> {
        val q = wrap(p)
        if (q.y >= LH.iceTop) return listOf("Antarctica")
        val n = countryName(q, tol) ?: return emptyList()
        if (n == "Galápagos") return listOf("South America")
        val c = GeoAtlas.named(n) ?: return emptyList()
        return LH.continentChoices(c, q)
    }

    fun inArcticZone(p: Offset): Boolean {
        val q = wrap(p)
        return q.y < LH.iceTop && biomePolys[EMBiome.polar].orEmpty().any { it.contains(q) }
    }

    /** Is a (wrapped) point inside one piece of a range? */
    fun inPart(p: Offset, part: EMPart): Boolean {
        val q = wrap(p)
        return when (part) {
            EMPart.Arctic -> inArcticZone(q)
            EMPart.Antarctic -> q.y >= LH.iceTop + 2
            EMPart.Galapagos -> onGalapagos(q, 0f)
            is EMPart.Country -> {
                if (part.lat != null && LH.lat(q.y) !in part.lat) return false
                if (part.lon != null && LH.lon(q.x) !in part.lon) return false
                val c = GeoAtlas.named(part.name) ?: return false
                val b = c.box
                q.x >= b.left - 1 && q.x < b.right + 1 && q.y >= b.top - 1 && q.y < b.bottom + 1 && c.contains(q)
            }
        }
    }

    /** In the range, allowing a fingertip of slack (`tol`, map units). */
    fun inRange(a: EMAnimal, p: Offset, tol: Float = 0f): Boolean {
        for (q in ring(p, tol)) if (a.parts.any { inPart(q, it) }) return true
        if (tol > 0 && a.galapagos && onGalapagos(p, tol)) return true
        return false
    }

    /** The point and (with tol) a ring of points around it. */
    fun ring(p: Offset, tol: Float): List<Offset> {
        if (tol <= 0) return listOf(p)
        val out = arrayListOf(p)
        for (r in listOf(tol * 0.5f, tol)) for (k in 0 until 10) {
            val a = k / 10.0 * 2 * PI
            out.add(Offset(p.x + cos(a).toFloat() * r, p.y + sin(a).toFloat() * r))
        }
        return out
    }

    /** The map rect a part covers (for sampling); null = CGRect.null. */
    fun rect(part: EMPart): Rect? = when (part) {
        EMPart.Arctic -> rectXYWH(0f, 40f, 1000f, LH.point(55.0, 0.0).y - 40)
        EMPart.Antarctic -> rectXYWH(0f, LH.iceTop + 4, 1000f, 30f)
        EMPart.Galapagos -> galapagosPath.getBounds().insetBy(-0.5f, -0.5f)
        is EMPart.Country -> {
            val c = GeoAtlas.named(part.name)
            if (c == null) null
            else if (part.lat != null && part.lon != null) c.box.intersectionR(LH.box(part.lat.start, part.lat.endInclusive, part.lon.start, part.lon.endInclusive))
            else c.box
        }
    }

    /** The whole range as one outline (countries cut to their boxes, the zones, the Galápagos). */
    private val rangeCache = java.util.concurrent.ConcurrentHashMap<String, Path>()
    fun rangePath(a: EMAnimal): Path = rangeCache.getOrPut(a.id) {
        var out = Path()
        for (part in a.parts) {
            val piece: Path = when (part) {
                EMPart.Arctic -> Path().apply { for (p in biomePolys[EMBiome.polar].orEmpty()) addPath(p.path) }
                EMPart.Antarctic -> LH.antarctica
                EMPart.Galapagos -> galapagosPath
                is EMPart.Country -> {
                    val c = GeoAtlas.named(part.name) ?: continue
                    if (part.lat != null && part.lon != null) {
                        val box = Path().apply { addRect(LH.box(part.lat.start, part.lat.endInclusive, part.lon.start, part.lon.endInclusive)) }
                        Path.combine(PathOperation.Intersect, c.path, box)
                    } else c.path
                }
            }
            out = Path.combine(PathOperation.Union, out, piece)
        }
        out
    }

    // MARK: Range stats (sampled once per animal)
    private val statsCache = java.util.concurrent.ConcurrentHashMap<String, EMRangeStats>()
    private var warming = false
    /** Fills the stats cache a few animals at a time, so no round ever waits on it. */
    fun warmUp() {
        if (warming) return
        warming = true
        val todo = deck.filter { !statsCache.containsKey(it.id) }.toMutableList()
        fun step() {
            val a = todo.removeFirstOrNull() ?: run { warming = false; return }
            stats(a)
            Main.after(0.015) { step() }
        }
        Main.async { step() }
    }

    fun stats(a: EMAnimal): EMRangeStats = statsCache.getOrPut(a.id) {
        val pts = ArrayList<Offset>()
        val cw = HashMap<String, Double>()
        val bw = HashMap<EMBiome, Double>()
        val countries = HashSet<String>()
        var box: Rect? = null
        for (part in a.parts) {
            val r = rect(part) ?: continue
            if (r.width <= 0 || r.height <= 0) continue
            val step = max(0.25f, sqrt(r.width * r.height / 260))
            var y = r.top + step / 2
            while (y < r.bottom) {
                var x = r.left + step / 2
                while (x < r.right) {
                    val p = Offset(x, y)
                    if (inPart(p, part)) {
                        val w = (step * step).toDouble()
                        pts.add(p); box = box.unionP(p)
                        val k = continent(p)
                        if (k != null) {
                            cw[k] = (cw[k] ?: 0.0) + w
                            if (k == "Antarctica") countries.add("Antarctica")
                            else countryName(p)?.let { n -> countries.add(if (n == "Galápagos") "Ecuador" else n) }
                            val b = biome(p)
                            bw[b] = (bw[b] ?: 0.0) + w
                        } else if (part == EMPart.Arctic) {
                            bw[EMBiome.polar] = (bw[EMBiome.polar] ?: 0.0) + w            // sea ice
                        }
                    }
                    x += step
                }
                y += step
            }
        }
        val ct = cw.values.sum()
        val bt = bw.values.sum()
        EMRangeStats(pts, cw.mapValues { if (ct > 0) it.value / ct else 0.0 }, countries,
            bw.mapValues { if (bt > 0) it.value / bt else 0.0 }, box ?: LH.world)
    }

    /** Range points in a given biome (biome rounds). */
    fun points(a: EMAnimal, b: EMBiome): List<Offset> = stats(a).points.filter { p ->
        if (a.arctic && countryName(p) == null) b == EMBiome.polar else biome(p) == b
    }

    /** A pin for "it lives HERE": the range point nearest the middle of its densest part. */
    fun homePin(a: EMAnimal, b: EMBiome? = null, near: Offset? = null): Offset {
        var pts = b?.let { points(a, it) } ?: stats(a).points
        if (pts.isEmpty()) pts = stats(a).points
        if (pts.isEmpty()) return LH.anchor(a.homes.firstOrNull() ?: "Africa")
        if (near != null) return pts.minBy { hypot(it.x - near.x, it.y - near.y) }
        val cx = pts.sumOf { it.x.toDouble() }.toFloat() / pts.size
        val cy = pts.sumOf { it.y.toDouble() }.toFloat() / pts.size
        return pts.minBy { hypot(it.x - cx, it.y - cy) }
    }

    /** Does the animal live (at all) on this continent? */
    fun livesOn(a: EMAnimal, continent: String): Boolean = continent in a.homes || (stats(a).continentShare[continent] ?: 0.0) > 0
    fun livesIn(a: EMAnimal, country: String): Boolean = country in stats(a).countries || country in a.countries

    /** A continent as a map region (Antarctica = the ice band). */
    fun region(c: String): Rect = if (c == "Antarctica") rectXYWH(0f, LH.iceTop - 20, 1000f, 70f) else LH.region(c)
    /** A point inside a continent's land (bot + pins). */
    fun anchor(c: String): Offset = if (c == "Antarctica") Offset(500f, LH.iceTop + 22) else LH.anchor(c)

    /** Prose for a place in a sentence. */
    fun place(c: String): String = when (c) {
        "United States" -> "the United States"
        "Democratic Republic of the Congo" -> "the Democratic Republic of the Congo"
        "Philippines" -> "the Philippines"
        "Galápagos" -> "the Galápagos"
        else -> c
    }
}

// MARK: - Self-check (LUDUS_SELFCHECK=1)

/** Brute-checks the deck against the map it is judged on (see MenagerieData.swift `emSelfCheck`).
 *  A slice per animal and per grid row, so it can run while the game plays. */
internal suspend fun emSelfCheck() {
    var fails = 0
    fun fail(s: String) { fails += 1; LudusDebug.log("SELFCHECK FAIL menagerie: $s") }
    val deck = EM.deck
    if (deck.size < 100) fail("only ${deck.size} animals")
    if (deck.map { it.id }.toSet().size != deck.size) fail("duplicate ids")
    val continents = LH.continents.toSet()
    for (a in deck) {
        delay(2)
        for (part in a.parts) if (part is EMPart.Country && GeoAtlas.named(part.name) == null) fail("${a.id}: no atlas country ${part.name}")
        for ((i, part) in a.parts.withIndex()) {
            val r = EM.rect(part)
            var hit = false
            if (r != null && r.width > 0) {
                val step = max(0.2f, min(r.width, r.height) / 12)
                var y = r.top
                outer@ while (y <= r.bottom) {
                    var x = r.left
                    while (x <= r.right) { if (EM.inPart(Offset(x, y), part)) { hit = true; break@outer }; x += step }
                    y += step
                }
            }
            if (!hit) fail("${a.id}: range piece #$i is empty on the map")
        }
        for (h in a.homes) if (h !in continents) fail("${a.id}: unknown continent $h")
        val s = EM.stats(a)
        if (s.points.size < 20) fail("${a.id}: only ${s.points.size} range points")
        for ((k, f) in s.continentShare) if (f >= 0.35 && k !in a.homes) fail("${a.id}: ${(f * 100).toInt()}% in $k, not taught")
        for (h in a.homes) if ((s.continentShare[h] ?: 0.0) < 0.08) fail("${a.id}: taught $h but only ${((s.continentShare[h] ?: 0.0) * 100).toInt()}% there")
        a.biome?.let { b ->
            val f = s.biomeShare[b] ?: 0.0
            if (f < 0.12 || EM.points(a, b).size < 8) fail("${a.id}: biome ${b.raw} only ${(f * 100).toInt()}%")
            val pin = EM.homePin(a, b)
            if (EM.biome(pin) != b && !(a.arctic && EM.countryName(pin) == null)) fail("${a.id}: biome pin not in ${b.raw}")
        }
        a.star?.let { star ->
            if (!EM.livesIn(a, star)) fail("${a.id}: star $star not in range")
            if (GeoAtlas.named(star) == null) fail("${a.id}: star $star not on the map")
        }
        val pin = EM.homePin(a)
        if (!EM.inRange(a, pin)) fail("${a.id}: home pin outside its own range")
        if (a.cont && !a.polar) EM.continent(pin)?.let { k -> if (k !in a.homes && !EM.inRange(a, pin)) fail("${a.id}: pin continent $k") }
        for (t in EM.twins(a)) {
            if (a.homes.toSet() == t.homes.toSet() && s.countries == EM.stats(t).countries) fail("${a.id} and twin ${t.id} live in the same places")
        }
        val look = a.look
        if (look is EMLook.Emoji && look.e.isEmpty()) fail("${a.id}: no picture")
    }
    // Biome region paths vs the classifier, on a grid (a region's `contains` = a 1-px probe of the path).
    var agree = 0
    var total = 0
    val probe = EMRegionProbe()
    var y = 60f
    while (y < LH.iceTop - 4) {
        delay(2)
        var x = 3f
        while (x < 1000) {
            val p = Offset(x, y)
            if (LH.country(p) != null) {
                total += 1
                val b = EM.biome(p)
                if (probe.contains(b, p)) agree += 1
            }
            x += 9
        }
        y += 9
    }
    if (total == 0 || agree.toDouble() / total < 0.995) fail("biome regions agree on only $agree/$total points")
    LudusDebug.log("SELFCHECK menagerie ${if (fails == 0) "OK" else "FAILED ($fails)"}: ${deck.size} animals, biome grid $agree/$total")
}

/** `Path.contains` for the boolean-op biome regions (Compose paths can't be hit-tested): the region is
 *  rasterised into an android Region in a tiny window around the point, at 1024 px per map unit (so a
 *  point a hair from an edge is judged as CoreGraphics judges it). */
private class EMRegionProbe {
    private val k = 1024f
    private val paths = HashMap<EMBiome, android.graphics.Path>()
    private val clip = android.graphics.Region(-2, -2, 2, 2)
    private val reg = android.graphics.Region()
    fun contains(b: EMBiome, p: Offset): Boolean {
        val base = paths.getOrPut(b) {
            android.graphics.Path(EM.biomeRegion[b]?.let { (it as androidx.compose.ui.graphics.AndroidPath).internalPath })
        }
        val ap = android.graphics.Path(base)
        ap.transform(android.graphics.Matrix().apply { setTranslate(-p.x, -p.y); postScale(k, k) })
        reg.setPath(ap, clip)
        return reg.contains(0, 0)
    }
}
