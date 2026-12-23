package com.timpsonlyceum.ludus.games.lighthouse

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.measureTextPt
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.isSpecified
import com.timpsonlyceum.ludus.core.AtlasCountry
import com.timpsonlyceum.ludus.core.GeoAtlas
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.iosLineBox
import com.timpsonlyceum.ludus.core.Ludus
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.opacity
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

// MARK: - LighthouseKit — shared map plumbing for the Globe Trotters (Lighthouse) games (LighthouseKit.swift)
//
// The bundled atlas (`GeoAtlas`) is Web-Mercator in "map units": x = (lon + 180)·1000/360,
// y = 500.1 − 159.15·ln tan(45° + lat/2). It stops at ~56° S, so Antarctica is drawn as a stylised
// ice band below the Southern Ocean (`LH.iceTop`). Everything here is map-space maths, a camera that
// fits a map rect into a view, the 7-continent model the games share, and ocean classification.
//
// Android additions (private to this world): the atlas outlines as polygons (SwiftUI's
// `Path.contains` = a non-zero winding test here), CGRect helpers, and `LHFlags` — Android has no
// flag emoji, so every flag a game shows is drawn from a public-domain PNG (assets/flags).

// MARK: CGRect helpers (Swift semantics)

internal fun rectXYWH(x: Float, y: Float, w: Float, h: Float) = Rect(x, y, x + w, y + h)
/** `CGRect.insetBy(dx:dy:)` (negative grows). */
internal fun Rect.insetBy(dx: Float, dy: Float) = Rect(left + dx, top + dy, right - dx, bottom - dy)
internal fun Rect.offsetBy(dx: Float, dy: Float) = Rect(left + dx, top + dy, right + dx, bottom + dy)
internal val Rect.midX: Float get() = (left + right) / 2
internal val Rect.midY: Float get() = (top + bottom) / 2
/** `CGRect.union` with `CGRect.null` as `null`. */
internal fun Rect?.unionR(o: Rect): Rect = if (this == null) o else Rect(min(left, o.left), min(top, o.top), max(right, o.right), max(bottom, o.bottom))
internal fun Rect?.unionP(p: Offset): Rect = unionR(Rect(p.x, p.y, p.x, p.y))
/** `CGRect.intersection` (null = CGRect.null: no overlap at all). */
internal fun Rect.intersectionR(o: Rect): Rect? {
    val l = max(left, o.left); val t = max(top, o.top); val r = min(right, o.right); val b = min(bottom, o.bottom)
    return if (l > r || t > b) null else Rect(l, t, r, b)
}
/** `CGRect.intersects` (touching counts, as CoreGraphics). */
internal fun Rect.intersectsR(o: Rect): Boolean = left <= o.right && o.left <= right && top <= o.bottom && o.top <= bottom
/** `CGRect.contains(CGRect)`. */
internal fun Rect.containsR(o: Rect): Boolean = o.left >= left && o.right <= right && o.top >= top && o.bottom <= bottom
/** `CGRect.contains(CGPoint)`. */
internal fun Rect.containsP(p: Offset): Boolean = p.x >= left && p.x < right && p.y >= top && p.y < bottom

/** One outline (a ring of x, y pairs) and whether it was closed. */
internal class LHRing(val pts: FloatArray, val closed: Boolean) {
    val bounds: Rect by lazy {
        var l = Float.MAX_VALUE; var t = Float.MAX_VALUE; var r = -Float.MAX_VALUE; var b = -Float.MAX_VALUE
        var i = 0
        while (i < pts.size) { l = min(l, pts[i]); r = max(r, pts[i]); t = min(t, pts[i + 1]); b = max(b, pts[i + 1]); i += 2 }
        Rect(l, t, r, b)
    }
    fun path(): Path = Path().apply {
        if (pts.size >= 2) moveTo(pts[0], pts[1])
        var i = 2
        while (i < pts.size) { lineTo(pts[i], pts[i + 1]); i += 2 }
        if (closed) close()
    }
}

/** Non-zero winding (SwiftUI `Path.contains`, eoFill false) over every ring. */
internal fun windingContains(rings: List<LHRing>, x: Float, y: Float): Boolean {
    var wn = 0
    for (r in rings) {
        val p = r.pts
        val n = p.size / 2
        if (n < 2) continue
        for (i in 0 until n) {
            val x1 = p[i * 2]; val y1 = p[i * 2 + 1]
            val j = (i + 1) % n
            val x2 = p[j * 2]; val y2 = p[j * 2 + 1]
            val left = (x2 - x1) * (y - y1) - (x - x1) * (y2 - y1)
            if (y1 <= y) { if (y2 > y && left > 0) wn++ } else { if (y2 <= y && left < 0) wn-- }
        }
    }
    return wn != 0
}

/** The atlas outlines as rings (the same parse as `parseSVGPath`), by country name. */
internal object LHAtlasRings {
    @Serializable private data class F(val countries: List<C>)
    @Serializable private data class C(val name: String, val iso: String? = null, val path: String)

    private val file: F? by lazy {
        runCatching {
            val text = Ludus.context.assets.open("world-countries.json").bufferedReader().use { it.readText() }
            Json { ignoreUnknownKeys = true }.decodeFromString(F.serializer(), text)
        }.getOrNull()
    }
    val rings: Map<String, List<LHRing>> by lazy { file?.countries.orEmpty().associate { it.name to parseRings(it.path) } }
    /** ISO codes (read from the bundled atlas), as Swift's `ppISO` / `apISO`. */
    val iso: Map<String, String> by lazy { file?.countries.orEmpty().mapNotNull { c -> c.iso?.let { c.name to it } }.toMap() }

    fun parseRings(d: String): List<LHRing> {
        val s = StringBuilder()
        for (ch in d) {
            when {
                ch.isLetter() -> s.append(' ').append(ch).append(' ')
                ch == ',' -> s.append(' ')
                ch == '-' -> s.append(" -")
                else -> s.append(ch)
            }
        }
        val tokens = s.split(' ').filter { it.isNotEmpty() }
        val out = ArrayList<LHRing>()
        var cur = ArrayList<Float>()
        var open = false
        var i = 0
        var cmd = ""
        fun flush(closed: Boolean) { if (open) out.add(LHRing(cur.toFloatArray(), closed)); cur = ArrayList(); open = false }
        fun num(): Float? { if (i >= tokens.size) return null; val v = tokens[i].toFloatOrNull() ?: return null; i += 1; return v }
        while (i < tokens.size) {
            if (tokens[i].first().isLetter()) {
                cmd = tokens[i]; i += 1
                if (cmd == "Z" || cmd == "z") { flush(true); continue }
            }
            when (cmd) {
                "M" -> {
                    val x = num(); val y = num()
                    if (x == null || y == null) { i += 1; continue }
                    flush(false); cur.add(x); cur.add(y); open = true
                    cmd = "L"
                }
                "L" -> {
                    val x = num(); val y = num()
                    if (x == null || y == null) { i += 1; continue }
                    if (!open) open = true
                    cur.add(x); cur.add(y)
                }
                else -> i += 1
            }
        }
        flush(false)
        return out
    }
}

private val ringsByCountry = java.util.concurrent.ConcurrentHashMap<String, List<LHRing>>()
internal val AtlasCountry.rings: List<LHRing> get() = ringsByCountry.getOrPut(name) { LHAtlasRings.rings[name].orEmpty() }
/** `Path.contains` for an atlas country. */
internal fun AtlasCountry.contains(p: Offset): Boolean = windingContains(rings, p.x, p.y)

/** A polygon given as (lat, lon) pairs, as map rings + a Path. */
internal class LHPoly(pts: List<Pair<Double, Double>>) {
    val ring: LHRing = LHRing(FloatArray(pts.size * 2).also { a ->
        pts.forEachIndexed { i, (la, lo) -> val p = LH.point(la, lo); a[i * 2] = p.x; a[i * 2 + 1] = p.y }
    }, true)
    val path: Path = ring.path()
    fun contains(p: Offset) = ring.bounds.inflateR(0.5f).containsP(p) && windingContains(listOf(ring), p.x, p.y)
}
private fun Rect.inflateR(d: Float) = Rect(left - d, top - d, right + d, bottom + d)

internal object LH {
    // MARK: Projection
    fun point(lat: Double, lon: Double): Offset = GeoAtlas.point(lat, lon)
    fun lon(x: Float): Double = x.toDouble() * 360 / 1000 - 180
    fun lat(y: Float): Double {
        val m = (500.1 - y.toDouble()) / 159.15
        return (2 * atan(exp(m)) - PI / 2) * 180 / PI
    }
    /** A lat/lon box as a map rect. */
    fun box(latLo: Double, latHi: Double, lonLo: Double, lonHi: Double): Rect {
        val a = point(latHi, lonLo); val b = point(latLo, lonHi)
        return Rect(a.x, a.y, b.x, b.y)
    }

    /** The whole world as drawn (Arctic to the Antarctic ice band). */
    val world = rectXYWH(-6f, 40f, 1012f, 760f)
    /** Top of the Antarctic ice band (≈ 66° S); the Southern Ocean lies between the land data and it. */
    const val iceTop = 742f

    val antarctica: Path by lazy {
        Path().apply {
            moveTo(-20f, iceTop + 12)
            var x = -20f
            var i = 0
            val dips = floatArrayOf(0f, 7f, 2f, 10f, 4f, 1f, 8f, 3f)
            while (x < 1030) {
                x += 26; i += 1
                lineTo(x, iceTop + dips[i % 8])
            }
            lineTo(1030f, 2400f); lineTo(-20f, 2400f); close()
        }
    }

    // MARK: Continents (7-continent school model; Oceania = Australia & the Pacific islands)
    val continents = listOf("Africa", "Asia", "Europe", "North America", "South America", "Oceania", "Antarctica")

    fun icon(c: String): String = when (c) {
        "Africa" -> "🦁"; "Asia" -> "🐼"; "Europe" -> "🏰"
        "North America" -> "🦅"; "South America" -> "🦜"; "Oceania" -> "🦘"
        else -> "🐧"
    }
    fun hex(c: String): Int = when (c) {
        "Africa" -> 0xe8973a
        "Asia" -> 0xe0684f
        "Europe" -> 0xa96fd6
        "North America" -> 0x63b96b
        "South America" -> 0xf5c542
        "Oceania" -> 0x4fa6cf
        else -> 0xe6f2f8
    }
    /** Where a continent's badge / answer pin sits. */
    fun anchor(c: String): Offset = when (c) {
        "Africa" -> point(6.0, 20.0)
        "Asia" -> point(42.0, 92.0)
        "Europe" -> point(50.0, 16.0)
        "North America" -> point(45.0, -100.0)
        "South America" -> point(-10.0, -57.0)
        "Oceania" -> point(-25.0, 134.0)
        else -> Offset(500f, iceTop + 30)
    }
    /** The map region a continent's countries are asked in. */
    fun region(c: String): Rect = when (c) {
        "Africa" -> box(-36.0, 38.0, -20.0, 55.0)
        "Asia" -> box(-11.0, 56.0, 25.0, 150.0)
        "Europe" -> box(34.0, 71.0, -25.0, 45.0)
        "North America" -> box(7.0, 72.0, -170.0, -50.0)
        "South America" -> box(-56.0, 13.0, -82.0, -34.0)
        "Oceania" -> box(-48.0, 0.0, 110.0, 180.0)
        else -> world
    }
    /** The continent a country (or, for Russia, which half of it) belongs to. */
    fun continent(of: AtlasCountry, at: Offset? = null): String = continentChoices(of, at)[0]

    /** The parts of two-continent countries that lie on the OTHER continent from the atlas's filing. */
    class SplitRegion(val country: String, val continent: String, val poly: LHPoly) {
        val path: Path get() = poly.path
    }
    val splitRegions: List<SplitRegion> by lazy {
        listOf(
            // East Thrace: west of the Bosporus, north of the Sea of Marmara, north-west of the Dardanelles.
            SplitRegion("Turkey", "Europe", LHPoly(listOf(
                42.3 to 25.6, 42.3 to 29.05, 40.75 to 29.05, 40.75 to 28.0, 40.5 to 28.0, 40.5 to 26.9,
                40.41 to 26.67, 40.0 to 26.15, 40.0 to 25.6))),
            // Sinai: east of the Suez Canal and of the Gulf of Suez, north of 27.7 N.
            SplitRegion("Egypt", "Asia", LHPoly(listOf(
                31.6 to 32.6, 31.6 to 35.2, 27.7 to 35.2, 27.7 to 34.28, 29.97 to 32.57))),
            // French Guiana (part of France) lies in South America.
            SplitRegion("France", "South America", LHPoly(listOf(
                6.5 to -55.5, 6.5 to -50.5, 1.5 to -50.5, 1.5 to -55.5))),
            // Indonesia's half of New Guinea (Papua, from the Bird's Head east) lies in Oceania.
            SplitRegion("Indonesia", "Oceania", LHPoly(listOf(
                1.0 to 131.0, 1.0 to 141.2, -11.0 to 141.2, -11.0 to 131.0))),
        )
    }

    /** Every continent a tap at `p` inside country `c` may fairly be called, best first. */
    fun continentChoices(c: AtlasCountry, p: Offset? = null): List<String> {
        if (c.name == "Russia") return if ((p?.x ?: 0f) > GeoAtlas.uralsX) listOf("Asia") else listOf("Europe")
        if (p == null) return listOf(c.continent)
        val la = lat(p.y)
        val lo = lon(p.x)
        val other = splitRegions.firstOrNull { it.country == c.name && it.poly.contains(p) }?.continent
        val primary = other ?: c.continent
        when (c.name) {
            "Turkey" -> {
                val bosporus = lo > 28.9 && lo < 29.3 && la > 40.95
                val dardanelles = lo > 26.1 && lo < 26.95 && abs(la - (40.0 + (lo - 26.15) * 0.79)) < 0.1
                if (bosporus || dardanelles) return listOf(primary, if (primary == "Europe") "Asia" else "Europe")
            }
            "Egypt" -> if (la > 29.9 && lo > 32.1 && lo < 32.6) return listOf(primary, if (primary == "Asia") "Africa" else "Asia")
            "Indonesia" -> if (lo > 130.5) return listOf(primary, if (primary == "Oceania") "Asia" else "Oceania")
            "Kazakhstan" -> if (lo < 52) return listOf("Asia", "Europe")
            "Georgia", "Azerbaijan", "Armenia", "Cyprus" -> return listOf("Asia", "Europe")
        }
        return listOf(primary)
    }

    /** Known places judged by the part of the country they're in (DEBUG). */
    fun selfCheckContinents(): Boolean {
        val tr = GeoAtlas.countries.firstOrNull { it.name == "Turkey" }
        val eg = GeoAtlas.countries.firstOrNull { it.name == "Egypt" }
        if (tr == null || eg == null) { LudusDebug.log("SELFCHECK FAIL LH: atlas"); return false }
        data class K(val c: AtlasCountry, val name: String, val la: Double, val lo: Double, val want: Set<String>)
        val cases = listOf(
            K(eg, "Aswan", 24.09, 32.90, setOf("Africa")), K(eg, "Luxor", 25.69, 32.64, setOf("Africa")),
            K(eg, "Hurghada", 27.26, 33.81, setOf("Africa")), K(eg, "Ras Gharib", 28.36, 33.08, setOf("Africa")),
            K(eg, "Cairo", 30.04, 31.24, setOf("Africa")),
            K(eg, "St Catherine", 28.56, 33.95, setOf("Asia")), K(eg, "Sharm el-Sheikh", 27.91, 34.33, setOf("Asia")),
            K(eg, "El Arish", 31.13, 33.80, setOf("Asia")),
            K(eg, "Port Said", 31.26, 32.30, setOf("Africa", "Asia")), K(eg, "Ismailia", 30.59, 32.27, setOf("Africa", "Asia")),
            K(tr, "Edirne", 41.68, 26.56, setOf("Europe")), K(tr, "Tekirdağ", 40.98, 27.51, setOf("Europe")),
            K(tr, "Bursa", 40.19, 29.06, setOf("Asia")), K(tr, "İzmit", 40.77, 29.92, setOf("Asia")),
            K(tr, "Balıkesir", 39.65, 27.88, setOf("Asia")), K(tr, "Ankara", 39.93, 32.86, setOf("Asia")),
            K(tr, "Istanbul (Bosporus)", 41.05, 29.03, setOf("Europe", "Asia")),
            K(tr, "Çanakkale (Dardanelles)", 40.15, 26.41, setOf("Europe", "Asia")),
        )
        var ok = true
        for (k in cases) {
            val got = continentChoices(k.c, point(k.la, k.lo)).toSet()
            if (got != k.want) { ok = false; LudusDebug.log("SELFCHECK FAIL LH: ${k.name} judged $got, want ${k.want}") }
        }
        if (ok) LudusDebug.log("SELFCHECK continents OK: ${cases.size} places")
        return ok
    }

    // MARK: Hit testing
    fun country(at: Offset): AtlasCountry? {
        val x = at.x
        val y = at.y
        for (c in GeoAtlas.countries) {
            val b = c.box
            if (x >= b.left - 1 && x < b.right + 1 && y >= b.top - 1 && y < b.bottom + 1 && windingContains(c.rings, x, y)) return c
        }
        return null
    }

    /** The country under `p`, or failing that the nearest one within `tol` map units (coast taps). */
    fun countryNear(p: Offset, tol: Float): AtlasCountry? {
        country(p)?.let { return it }
        for (r in listOf(tol * 0.5f, tol)) {
            for (k in 0 until 12) {
                val a = k / 12.0 * 2 * PI
                country(Offset(p.x + cos(a).toFloat() * r, p.y + sin(a).toFloat() * r))?.let { return it }
            }
        }
        return null
    }

    private val mainBoxCache = java.util.concurrent.ConcurrentHashMap<String, Rect>()
    /** The biggest piece of a country's outline (its mainland), for pins and labels. */
    fun mainBox(c: AtlasCountry): Rect = mainBoxCache.getOrPut(c.name) {
        var best: Rect? = null
        for (r in c.rings) {
            val b = r.bounds
            if (best == null || b.width * b.height > best.width * best.height) best = b
        }
        best ?: c.box
    }

    private val pinCache = java.util.concurrent.ConcurrentHashMap<String, Offset>()
    fun pin(c: AtlasCountry): Offset = pinCache.getOrPut(c.name) {
        val b = mainBox(c)
        val mid = Offset(b.midX, b.midY)
        // A pin must hit-test back to its own country.
        fun mine(q: Offset) = country(q)?.name == c.name
        if (mine(mid)) return@getOrPut mid
        // Long, bent countries: walk in from the box centre to the first point inside.
        for (k in 1..5) {
            val f = k * 0.1f
            for (q in listOf(Offset(b.midX, b.top + b.height * f), Offset(b.midX, b.bottom - b.height * f),
                Offset(b.left + b.width * f, b.midY), Offset(b.right - b.width * f, b.midY))) {
                if (mine(q)) return@getOrPut q
            }
        }
        // Last resort: the inside grid point nearest the centre.
        var best: Offset? = null
        var bestD = Float.MAX_VALUE
        for (i in 1 until 12) for (j in 1 until 12) {
            val q = Offset(b.left + b.width * i / 12, b.top + b.height * j / 12)
            val d = hypot(q.x - mid.x, q.y - mid.y)
            if (d < bestD && mine(q)) { best = q; bestD = d }
        }
        best ?: mid
    }

    // MARK: Oceans
    class Water(val name: String, val ocean: Boolean, val pts: List<Pair<Double, Double>>)
    val waters: List<Water> = listOf(
        Water("Pacific Ocean", true, listOf(0.0 to -140.0, 0.0 to -110.0, 20.0 to -150.0, 30.0 to -130.0, -20.0 to -120.0, -30.0 to -100.0,
            -40.0 to -140.0, 40.0 to 170.0, 30.0 to 150.0, 10.0 to 160.0, 0.0 to 170.0, -20.0 to 170.0, -40.0 to -160.0, 50.0 to -150.0, 15.0 to -100.0,
            -10.0 to -85.0, 20.0 to 130.0, -45.0 to -90.0, 50.0 to 170.0, 5.0 to -95.0, -5.0 to -82.0, 40.0 to -130.0, 55.0 to -140.0, -10.0 to -170.0, 10.0 to -170.0)),
        Water("Atlantic Ocean", true, listOf(30.0 to -40.0, 0.0 to -25.0, -20.0 to -15.0, -35.0 to -30.0, 45.0 to -30.0, 55.0 to -35.0,
            15.0 to -50.0, -45.0 to -40.0, 32.0 to -70.0, 10.0 to -30.0, -10.0 to -30.0, 40.0 to -60.0, 60.0 to -20.0, -30.0 to 5.0, 20.0 to -25.0, 45.0 to -10.0,
            5.0 to -5.0, -50.0 to -55.0, -50.0 to -20.0, 25.0 to -60.0)),
        Water("Indian Ocean", true, listOf(-10.0 to 75.0, -25.0 to 80.0, -30.0 to 60.0, -15.0 to 55.0, 0.0 to 65.0, 10.0 to 65.0,
            -35.0 to 100.0, -20.0 to 100.0, -10.0 to 95.0, 15.0 to 88.0, -40.0 to 80.0, -40.0 to 50.0, -20.0 to 40.0, -35.0 to 115.0, -15.0 to 110.0, 12.0 to 55.0, 5.0 to 80.0)),
        Water("Arctic Ocean", true, listOf(82.0 to 0.0, 82.0 to 90.0, 82.0 to -90.0, 82.0 to 180.0, 76.0 to -160.0, 76.0 to 40.0, 76.0 to 120.0,
            73.0 to -140.0, 78.0 to 10.0, 74.0 to 160.0, 80.0 to -40.0, 75.0 to 70.0)),
        Water("Southern Ocean", true, listOf(-63.0 to -180.0, -63.0 to -135.0, -63.0 to -90.0, -63.0 to -45.0, -63.0 to 0.0, -63.0 to 45.0,
            -63.0 to 90.0, -63.0 to 135.0, -63.0 to 180.0, -61.0 to -65.0)),
        Water("Mediterranean Sea", false, listOf(35.0 to 18.0, 38.0 to 5.0, 34.0 to 28.0, 40.0 to 25.0, 37.0 to 12.0)),
        Water("Caribbean Sea", false, listOf(15.0 to -75.0, 15.0 to -80.0, 14.0 to -68.0)),
        Water("Gulf of Mexico", false, listOf(25.0 to -90.0, 26.0 to -86.0)),
        Water("Black Sea", false, listOf(43.0 to 34.0)),
        Water("Caspian Sea", false, listOf(42.0 to 51.0)),
        Water("Baltic Sea", false, listOf(58.0 to 20.0, 55.0 to 16.0)),
        Water("North Sea", false, listOf(56.0 to 3.0)),
        Water("Hudson Bay", false, listOf(60.0 to -85.0)),
        Water("Red Sea", false, listOf(20.0 to 38.0)),
        Water("Persian Gulf", false, listOf(27.0 to 51.0)),
        Water("South China Sea", false, listOf(12.0 to 113.0)),
        Water("Sea of Japan", false, listOf(40.0 to 135.0)),
        Water("Baffin Bay", false, listOf(73.0 to -65.0)),
        Water("Norwegian Sea", false, listOf(68.0 to 3.0)),
        Water("Bay of Bengal", false, listOf(15.0 to 88.5)),
    )
    /** The water at a map point (call only where there is no land). */
    fun water(at: Offset): Water {
        val la = if (at.y > iceTop - 30) -63.0 else lat(at.y)
        val lo = lon(at.x)
        var best = waters[0]
        var bd = Double.POSITIVE_INFINITY
        for (w in waters) {
            for ((a, b) in w.pts) {
                var dl = abs(lo - b); if (dl > 180) dl = 360 - dl
                val d = (la - a) * (la - a) + dl * dl * cos((la + a) / 2 * PI / 180).pow(2)
                if (d < bd) { bd = d; best = w }
            }
        }
        return best
    }
    /** An open-ocean point for an ocean's pin. */
    fun oceanPin(name: String): Offset = when (name) {
        "Pacific Ocean" -> point(5.0, -140.0)
        "Atlantic Ocean" -> point(25.0, -40.0)
        "Indian Ocean" -> point(-20.0, 78.0)
        "Arctic Ocean" -> point(82.5, 10.0)
        else -> point(-61.0, 20.0)
    }

    // MARK: Drawing
    /** Fits a map rect into a view (aspect-fit around its centre, so the rect is always fully shown). */
    class Camera(val rect: Rect, val size: Size) {
        val scale: Float = min(size.width / max(rect.width, 1f), size.height / max(rect.height, 1f))
        val origin = Offset(rect.midX - size.width / 2 / scale, rect.midY - size.height / 2 / scale)
        fun view(p: Offset) = Offset((p.x - origin.x) * scale, (p.y - origin.y) * scale)
        fun map(v: Offset) = Offset(v.x / scale + origin.x, v.y / scale + origin.y)
        val visible: Rect get() = rectXYWH(origin.x, origin.y, size.width / scale, size.height / scale)
        /** Draws `block` in map space (Swift `cam.apply(&ctx)`). */
        inline fun apply(scope: DrawScope, block: DrawScope.() -> Unit) {
            scope.withTransform({ scale(scale, scale, pivot = Offset.Zero); translate(-origin.x, -origin.y) }) { block() }
        }
    }

    fun lerp(a: Rect, b: Rect, t: Float): Rect = rectXYWH(a.left + (b.left - a.left) * t, a.top + (b.top - a.top) * t,
        a.width + (b.width - a.width) * t, a.height + (b.height - a.height) * t)
    fun smooth(t: Double): Float { val x = max(0.0, min(1.0, t)); return (x * x * (3 - 2 * x)).toFloat() }

    /** Fills each country (Russia twice, clipped at the Urals) with the colour `style` picks. */
    fun drawLand(ds: DrawScope, visible: Rect, line: Float, stroke: Color = Color.Black.opacity(0.28f),
                 style: (AtlasCountry, String) -> Color?) = with(ds) {
        for (c in GeoAtlas.countries) {
            if (!c.box.intersectsR(visible)) continue
            if (c.name == "Russia") {
                for (east in listOf(false, true)) {
                    val r = if (east) rectXYWH(GeoAtlas.uralsX, 0f, 1100f, 900f) else rectXYWH(-100f, 0f, GeoAtlas.uralsX + 100, 900f)
                    clipRect(r.left, r.top, r.right, r.bottom) {
                        style(c, if (east) "Asia" else "Europe")?.let { drawPath(c.path, it) }
                        drawPath(c.path, stroke, style = Stroke(line))
                    }
                }
            } else {
                style(c, c.continent)?.let { drawPath(c.path, it) }
                drawPath(c.path, stroke, style = Stroke(line))
            }
        }
    }

    /** Lat/long grid lines every `step` degrees (equator and prime meridian a little stronger). */
    fun drawGrid(ds: DrawScope, step: Double, alpha: Double, line: Float, color: Color) = with(ds) {
        var la = -60.0
        while (la <= 80) {
            drawLine(color.opacity(if (la == 0.0) alpha * 1.8 else alpha), point(la, -180.0), point(la, 180.0),
                if (la == 0.0) line * 1.6f else line)
            la += step
        }
        var lo = -180.0
        while (lo <= 180) {
            drawLine(color.opacity(if (lo == 0.0) alpha * 1.8 else alpha), point(84.0, lo), Offset(point(0.0, lo).x, iceTop),
                if (lo == 0.0) line * 1.6f else line)
            lo += step
        }
    }
}

/** Blend toward another colour by t (0…1) — sRGB components (Swift `Color.mix` / `emMix`). */
internal fun Color.mix(o: Color, t: Double): Color {
    val k = t.toFloat()
    return Color(red + (o.red - red) * k, green + (o.green - green) * k, blue + (o.blue - blue) * k, 1f)
}

// MARK: - Shared little scene pieces

/** A soft cartoon cloud drawn in a w × h box (points; Swift `LHCloud`). */
internal fun DrawScope.drawLHCloud(w: Float, h: Float, color: Color) {
    drawOval(color, Offset(w * 0.36f - w * 0.275f, h * 0.55f - h * 0.375f), Size(w * 0.55f, h * 0.75f))
    drawOval(color, Offset(w * 0.6f - w * 0.25f, h * 0.45f - h * 0.475f), Size(w * 0.5f, h * 0.95f))
    drawOval(color, Offset(w * 0.8f - w * 0.21f, h * 0.65f - h * 0.3f), Size(w * 0.42f, h * 0.6f))
    drawRoundRect(color, Offset(w * 0.5f - w * 0.46f, h * 0.76f - h * 0.21f), Size(w * 0.92f, h * 0.42f), CornerRadius(h * 0.21f))
}

/** The parchment card games put their "call" on (`LHParchment`): put it BEFORE the padding. */
internal fun Modifier.lhParchment(radius: Float = 16f): Modifier = this
    .dropShadow(RoundedCornerShape(radius.dp), Color.Black.opacity(0.3f), 6.dp, 0.dp, 3.dp)
    .drawBehind {
        val r = CornerRadius(radius.dp.toPx())
        drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xfbf0d6), colorHex(0xefdcb2))), cornerRadius = r)
        val w = 2.dp.toPx()
        drawRoundRect(colorHex(0x9c7b33), Offset(w / 2, w / 2), Size(size.width - w, size.height - w),
            CornerRadius(r.x - w / 2), style = Stroke(w))
    }

const val lhInk = 0x3b2410        // dark sepia ink
const val lhInkSoft = 0x7a5a36

/** A countdown sliver for a card's bottom edge (`LHPatienceBar`). */
@Composable
internal fun LHPatienceBar(left: () -> Double, total: Double, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(6.dp).semantics { contentDescription = "Time left" }) {
        val f = if (total > 0) max(0.0, min(1.0, left() / total)).toFloat() else 0f
        val r = CornerRadius(size.height / 2)
        drawRoundRect(Color.Black.opacity(0.12f), cornerRadius = r)
        if (f > 0) drawRoundRect(colorHex(if (f < 0.3f) Lu.coral else 0x4f8f5a), size = Size(size.width * f, size.height), cornerRadius = r)
    }
}

// MARK: - Flags (Android has no flag emoji: draw the real flag, as iOS shows it)

internal object LHFlags {
    private val cache = HashMap<String, ImageBitmap?>()

    /** A flag emoji ("🇫🇷") → its ISO code ("FR"), or null for anything else. */
    fun iso(flag: String): String? {
        val cps = flag.codePoints().toArray()
        if (cps.size != 2 || cps.any { it !in 0x1F1E6..0x1F1FF }) return null
        return cps.joinToString("") { (it - 0x1F1E6 + 'A'.code).toChar().toString() }
    }
    fun isFlag(s: String) = iso(s) != null

    /** The flag picture (assets/flags/xx.png), decoded once. */
    fun image(iso: String): ImageBitmap? = cache.getOrPut(iso) {
        runCatching {
            Ludus.context.assets.open("flags/${iso.lowercase()}.png").use { s ->
                BitmapFactory.decodeStream(s)?.also { it.setHasMipMap(true) }?.asImageBitmap()
            }
        }.getOrNull()
    }

    /** Splits text into its flag emoji (as placeholders) and the rest. */
    fun split(text: String): Pair<String, List<String>> {
        val out = StringBuilder()
        val isos = ArrayList<String>()
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            val n = Character.charCount(cp)
            if (cp in 0x1F1E6..0x1F1FF && i + n < text.length) {
                val cp2 = text.codePointAt(i + n)
                if (cp2 in 0x1F1E6..0x1F1FF) {
                    isos.add("${(cp - 0x1F1E6 + 'A'.code).toChar()}${(cp2 - 0x1F1E6 + 'A'.code).toChar()}")
                    out.append('￼')
                    i += n + Character.charCount(cp2)
                    continue
                }
            }
            out.append(text, i, i + n)
            i += n
        }
        return out.toString() to isos
    }
    fun hasFlag(text: String) = text.codePoints().anyMatch { it in 0x1F1E6..0x1F1FF }

    /** The text with each flag as an em-sized placeholder (an Apple flag glyph is ~1.25 em wide). */
    fun annotated(text: String): Pair<AnnotatedString, List<AnnotatedString.Range<Placeholder>>> {
        val (plain, isos) = split(text)
        val ph = ArrayList<AnnotatedString.Range<Placeholder>>()
        var k = 0
        for ((i, ch) in plain.withIndex()) if (ch == '￼') {
            ph.add(AnnotatedString.Range(Placeholder(1.25.em, 1.0.em, PlaceholderVerticalAlign.TextCenter), i, i + 1))
            k++
        }
        return AnnotatedString(plain) to ph
    }

    /** Draws one flag the way the emoji shows it: a 4 : 3 rectangle with softly rounded corners
     *  (square and tall flags — Switzerland, Nepal — keep their shape), a faint sheen and edge,
     *  centred in `r` (any units). */
    fun draw(ds: DrawScope, iso: String, r: Rect) = with(ds) {
        val img = image(iso) ?: return@with
        val aspect = img.width.toFloat() / img.height
        // An Apple flag glyph is ~0.92 em wide and ~0.69 em tall (r is the 1.25 em × 1 em glyph box).
        val em = min(r.width / 1.25f, r.height)
        var w = em * 0.92f
        var h = w * 0.75f
        if (aspect < 1.1f) { w = h * aspect }
        val x = r.center.x - w / 2
        val y = r.center.y - h / 2
        val rad = h * 0.09f
        val clip = Path().apply { addRoundRect(RoundRect(x, y, x + w, y + h, CornerRadius(rad))) }
        val square = aspect < 1.1f && iso != "NP"
        if (iso == "NP") {
            // Nepal's pennants: drawn as they are, no card behind them.
            withTransform({ translate(x, y); scale(w / img.width, h / img.height, pivot = Offset.Zero) }) { drawImage(img) }
            return@with
        }
        clipPath(clip) {
            withTransform({ translate(x, y); scale(w / img.width, h / img.height, pivot = Offset.Zero) }) { drawImage(img) }
            // A soft light from the top-left, as the emoji's cloth.
            drawRect(Brush.linearGradient(listOf(Color.White.opacity(0.16f), Color.Transparent, Color.Black.opacity(0.10f)),
                Offset(x, y), Offset(x + w, y + h)), Offset(x, y), Size(w, h))
        }
        drawRoundRect(Color.Black.opacity(if (square) 0.18f else 0.14f), Offset(x, y), Size(w, h), CornerRadius(rad),
            style = Stroke(max(0.5f, h * 0.025f)))
    }

    /** The laid-out text (flags as placeholders), points: measure once, then [drawLayout] the same result. */
    fun layout(measurer: TextMeasurer, text: String, style: TextStyle): TextLayoutResult {
        val (a, ph) = annotated(text)
        return measurer.measure(a, style, placeholders = ph, density = Density(1f, 1f))
    }

    /** Text with its flags drawn in place, centred at `at` (points scope, as `drawTextPt`). */
    fun drawText(ds: DrawScope, measurer: TextMeasurer, text: String, style: TextStyle, at: Offset,
                 anchor: Offset = Offset(0.5f, 0.5f), alpha: Float = 1f): Size =
        drawLayout(ds, layout(measurer, text, style), text, at, anchor, alpha)

    /** Draws a [layout] result (the very one a pill behind it was sized from). */
    fun drawLayout(ds: DrawScope, res: TextLayoutResult, text: String, at: Offset,
                   anchor: Offset = Offset(0.5f, 0.5f), alpha: Float = 1f): Size = with(ds) {
        val isos = split(text).second
        val w = res.size.width.toFloat()
        val h = res.size.height.toFloat()
        val tl = Offset(at.x - w * anchor.x, at.y - h * anchor.y)
        if (alpha <= 0.001f) return@with Size(w, h)
        // The flags are bitmaps, which ignore a text alpha: fade text and flags together through a
        // layer (as `drawTextPt(alpha =)` does for emoji).
        drawIntoCanvas { cv ->
            if (alpha < 0.999f) cv.saveLayer(Rect(tl.x - 2, tl.y - 2, tl.x + w + 2, tl.y + h + 2),
                androidx.compose.ui.graphics.Paint().apply { this.alpha = alpha })
            drawText(res, topLeft = tl)
            res.placeholderRects.forEachIndexed { i, pr ->
                if (pr != null && i < isos.size) draw(this, isos[i], pr.translate(tl))
            }
            if (alpha < 0.999f) cv.restore()
        }
        Size(w, h)
    }

    fun measure(measurer: TextMeasurer, text: String, style: TextStyle): Size {
        val (a, ph) = annotated(text)
        val res = measurer.measure(a, style, placeholders = ph, density = Density(1f, 1f))
        return Size(res.size.width.toFloat(), res.size.height.toFloat())
    }

    /** Every flag the Lighthouse games can show has a picture (LUDUS_SELFCHECK). */
    fun selfCheck(extra: Collection<String>) {
        val want = (LHAtlasRings.iso.values + extra).toSortedSet()
        val missing = want.filter { image(it) == null }
        LudusDebug.log("SELFCHECK lighthouse flags ${if (missing.isEmpty()) "OK" else "FAILED $missing"}: ${want.size - missing.size}/${want.size} drawn")
    }
}

/** A flag emoji drawn as the real flag, `size` points (the emoji's font size). */
@Composable
internal fun LHFlag(flag: String, size: Float, modifier: Modifier = Modifier) {
    val iso = LHFlags.iso(flag)
    Canvas(modifier.size((size * 1.25f).dp, (size * 1.0f).dp)) {
        if (iso != null) LHFlags.draw(this, iso, Rect(Offset.Zero, this.size))
    }
}

/** An emoji that may be a flag: the flag picture, else the emoji itself (`Text(e).font(.system(size:))`). */
@Composable
internal fun LHEmoji(e: String, size: Float, modifier: Modifier = Modifier) {
    if (LHFlags.isFlag(e)) LHFlag(e, size, modifier)
    else LuText(e, com.timpsonlyceum.ludus.core.sysFont(size), modifier = modifier, maxLines = 1)
}

/**
 * `LuText` that draws flag emoji as real flags (Swift `Text("\(flag) \(name)")`). Without a flag in
 * it, it is plain `LuText`. Shrinks like `LuText` (`minimumScaleFactor`).
 */
@Composable
internal fun LHText(
    text: String,
    style: TextStyle,
    color: Color = Color.Unspecified,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    minimumScaleFactor: Float = 1f,
    align: TextAlign = TextAlign.Start,
) {
    if (!LHFlags.hasFlag(text)) {
        LuText(text, style, color, modifier, maxLines, minimumScaleFactor, align)
        return
    }
    val st = style.copy(color = if (color.isSpecified) color else style.color, textAlign = align)
    val measurer = rememberTextMeasurer(cacheSize = 8)
    val holder = remember { mutableStateOf<TextLayoutResult?>(null, referentialEqualityPolicy()) }
    val (annotated, ph) = remember(text) { LHFlags.annotated(text) }
    val isos = remember(text) { LHFlags.split(text).second }
    Layout(
        content = {},
        // iOS's line box, as LuText (the whole node moves up by half the trim, drawing included)
        modifier = (if (com.timpsonlyceum.ludus.core.LocalIosLineBox.current) Modifier.iosLineBox(st) else Modifier).then(modifier)
            .semantics { this.text = AnnotatedString(text) }
            .drawWithContent {
                holder.value?.let { r ->
                    drawText(r)
                    r.placeholderRects.forEachIndexed { i, pr -> if (pr != null && i < isos.size) LHFlags.draw(this, isos[i], pr) }
                }
            },
    ) { _, c ->
        fun measure(k: Float, overflow: TextOverflow = TextOverflow.Clip): TextLayoutResult {
            val s = if (k == 1f) st else st.copy(
                fontSize = st.fontSize * k,
                letterSpacing = if (st.letterSpacing.isSpecified) st.letterSpacing * k else st.letterSpacing,
            )
            return measurer.measure(annotated, s, overflow = overflow, softWrap = maxLines > 1, maxLines = maxLines,
                placeholders = ph, constraints = Constraints(maxWidth = c.maxWidth, maxHeight = c.maxHeight))
        }
        fun overflows(r: TextLayoutResult) = r.didOverflowWidth || r.didOverflowHeight || r.hasVisualOverflow
        var k = 1f
        var r = measure(k)
        while (overflows(r) && k > minimumScaleFactor) {
            k = max(minimumScaleFactor, k - 0.04f)
            r = measure(k)
        }
        if (overflows(r)) r = measure(k, TextOverflow.Ellipsis)   // SwiftUI truncates the tail, never clips
        if (holder.value !== r) holder.value = r
        val w = ceil(r.size.width.toFloat()).toInt().coerceIn(c.minWidth, c.maxWidth)
        val h = ceil(r.size.height.toFloat()).toInt().coerceIn(c.minHeight, c.maxHeight)
        layout(w, h) {}
    }
}
