package com.timpsonlyceum.ludus.core

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.PI
import kotlin.math.ln
import kotlin.math.tan

// MARK: - Geography: the content deck (GeoData.swift), the country shapes (GeoShapes.swift) and the
// whole bundled atlas (GeoAtlas.swift), all from assets/world-countries.json.
//
// Paths are in the file's map space (Web-Mercator, x 0…1000), as on iOS: draw them inside a
// `withTransform({ scale(...); translate(...) })` exactly as the Swift Canvas did.

data class GeoCountry(val name: String, val capital: String, val continent: String, val flag: String) {
    val id: String get() = name
}

object Geo {
    val continents = listOf("Africa", "Asia", "Europe", "North America", "South America", "Oceania")

    val countries: List<GeoCountry> = listOf(
        // Europe
        GeoCountry("France", "Paris", "Europe", "🇫🇷"),
        GeoCountry("Germany", "Berlin", "Europe", "🇩🇪"),
        GeoCountry("Spain", "Madrid", "Europe", "🇪🇸"),
        GeoCountry("Italy", "Rome", "Europe", "🇮🇹"),
        GeoCountry("United Kingdom", "London", "Europe", "🇬🇧"),
        GeoCountry("Portugal", "Lisbon", "Europe", "🇵🇹"),
        GeoCountry("Greece", "Athens", "Europe", "🇬🇷"),
        GeoCountry("Ireland", "Dublin", "Europe", "🇮🇪"),
        GeoCountry("Norway", "Oslo", "Europe", "🇳🇴"),
        GeoCountry("Sweden", "Stockholm", "Europe", "🇸🇪"),
        GeoCountry("Netherlands", "Amsterdam", "Europe", "🇳🇱"),
        GeoCountry("Switzerland", "Bern", "Europe", "🇨🇭"),
        GeoCountry("Poland", "Warsaw", "Europe", "🇵🇱"),
        GeoCountry("Russia", "Moscow", "Europe", "🇷🇺"),
        // Asia
        GeoCountry("China", "Beijing", "Asia", "🇨🇳"),
        GeoCountry("Japan", "Tokyo", "Asia", "🇯🇵"),
        GeoCountry("India", "New Delhi", "Asia", "🇮🇳"),
        GeoCountry("South Korea", "Seoul", "Asia", "🇰🇷"),
        GeoCountry("Thailand", "Bangkok", "Asia", "🇹🇭"),
        GeoCountry("Vietnam", "Hanoi", "Asia", "🇻🇳"),
        GeoCountry("Indonesia", "Jakarta", "Asia", "🇮🇩"),
        GeoCountry("Saudi Arabia", "Riyadh", "Asia", "🇸🇦"),
        GeoCountry("Turkey", "Ankara", "Asia", "🇹🇷"),
        GeoCountry("Philippines", "Manila", "Asia", "🇵🇭"),
        // Africa
        GeoCountry("Egypt", "Cairo", "Africa", "🇪🇬"),
        GeoCountry("Nigeria", "Abuja", "Africa", "🇳🇬"),
        GeoCountry("Kenya", "Nairobi", "Africa", "🇰🇪"),
        GeoCountry("South Africa", "Pretoria", "Africa", "🇿🇦"),
        GeoCountry("Morocco", "Rabat", "Africa", "🇲🇦"),
        GeoCountry("Ethiopia", "Addis Ababa", "Africa", "🇪🇹"),
        GeoCountry("Ghana", "Accra", "Africa", "🇬🇭"),
        GeoCountry("Tanzania", "Dodoma", "Africa", "🇹🇿"),
        // North America
        GeoCountry("United States", "Washington, D.C.", "North America", "🇺🇸"),
        GeoCountry("Canada", "Ottawa", "North America", "🇨🇦"),
        GeoCountry("Mexico", "Mexico City", "North America", "🇲🇽"),
        GeoCountry("Cuba", "Havana", "North America", "🇨🇺"),
        GeoCountry("Jamaica", "Kingston", "North America", "🇯🇲"),
        GeoCountry("Guatemala", "Guatemala City", "North America", "🇬🇹"),
        // South America
        GeoCountry("Brazil", "Brasília", "South America", "🇧🇷"),
        GeoCountry("Argentina", "Buenos Aires", "South America", "🇦🇷"),
        GeoCountry("Chile", "Santiago", "South America", "🇨🇱"),
        GeoCountry("Peru", "Lima", "South America", "🇵🇪"),
        GeoCountry("Colombia", "Bogotá", "South America", "🇨🇴"),
        GeoCountry("Venezuela", "Caracas", "South America", "🇻🇪"),
        // Oceania
        GeoCountry("Australia", "Canberra", "Oceania", "🇦🇺"),
        GeoCountry("New Zealand", "Wellington", "Oceania", "🇳🇿"),
        GeoCountry("Fiji", "Suva", "Oceania", "🇫🇯"),
    )

    fun inContinent(c: String) = countries.filter { it.continent == c }

    /** Countries a 7–12-year-old is likely to have heard of (the easier games ask these). */
    val famousNames: Set<String> = setOf(
        "France", "Germany", "Spain", "Italy", "United Kingdom", "Greece",
        "Japan", "China", "India", "Egypt",
        "United States", "Canada", "Mexico",
        "Brazil", "Argentina", "Australia", "Russia",
    )
    val famous: List<GeoCountry> get() = countries.filter { it.name in famousNames }
}

// MARK: The bundled file

@Serializable
private data class WorldFile(val countries: List<WorldCountry>)

@Serializable
private data class WorldCountry(
    val name: String,
    val continent: String,
    val rank: Int = 9,
    val askable: Boolean = false,
    val focus: List<Double> = emptyList(),
    val path: String,
)

private object WorldData {
    val file: WorldFile? by lazy {
        runCatching {
            val text = Ludus.context.assets.open("world-countries.json").bufferedReader().use { it.readText() }
            Json { ignoreUnknownKeys = true }.decodeFromString(WorldFile.serializer(), text)
        }.getOrNull()
    }
}

/** A country outline (GeoShapes): only the askable ones. */
class GeoShape(val name: String, val continent: String, val rank: Int, val focus: Rect, val path: Path) {
    val id: String get() = name
}

object GeoShapes {
    val all: List<GeoShape> by lazy {
        WorldData.file?.countries.orEmpty().mapNotNull { c ->
            if (!c.askable || c.focus.size != 4) return@mapNotNull null
            GeoShape(c.name, c.continent, c.rank,
                Rect(c.focus[0].toFloat(), c.focus[1].toFloat(), (c.focus[0] + c.focus[2]).toFloat(), (c.focus[1] + c.focus[3]).toFloat()),
                parseSVGPath(c.path))
        }
    }

    /** The famous, recognizable set — short names only so the answer buttons stay clean. */
    val quizPool: List<GeoShape> by lazy { all.filter { it.rank <= 2 && it.name.length <= 20 } }
}

/** One country of the whole atlas (GeoAtlas): every outline, Greenland & co. included. */
class AtlasCountry(val name: String, val continent: String, val box: Rect, val path: Path)

object GeoAtlas {
    val countries: List<AtlasCountry> by lazy {
        WorldData.file?.countries.orEmpty().map { c ->
            val p = parseSVGPath(c.path)
            AtlasCountry(c.name, c.continent, p.getBounds(), p)
        }
    }

    /** Map space: x = (lon + 180)·1000/360, y = 500.1 − 159.15·ln tan(45° + lat/2). */
    fun point(lat: Double, lon: Double): Offset {
        val m = ln(tan(PI / 4 + lat * PI / 360))
        return Offset(((lon + 180) * 1000 / 360).toFloat(), (500.1 - 159.15 * m).toFloat())
    }

    /** Countries of a continent (Russia is filed under Europe — see `uralsX`). */
    fun of(continent: String) = countries.filter { it.continent == continent }
    fun named(n: String) = countries.firstOrNull { it.name == n }

    /** The Urals, roughly: Russia west of 60°E is drawn as Europe, east of it as Asia. */
    val uralsX: Float = ((60 + 180) * 1000 / 360).toFloat()
}

/** Minimal SVG path parser for these decks — absolute M / L / Z (simplified polygons, possibly
 *  multiple subpaths for island nations). */
fun parseSVGPath(d: String): Path {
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
    val path = Path()
    var i = 0
    var cmd = ""
    fun nextNum(): Float? {
        if (i >= tokens.size) return null
        val v = tokens[i].toFloatOrNull() ?: return null
        i += 1; return v
    }
    while (i < tokens.size) {
        val first = tokens[i].first()
        if (first.isLetter()) {
            cmd = tokens[i]; i += 1
            if (cmd == "Z" || cmd == "z") { path.close(); continue }
        }
        when (cmd) {
            "M" -> {
                val x = nextNum(); val y = nextNum()
                if (x == null || y == null) { i += 1; continue }
                path.moveTo(x, y)
                cmd = "L"   // implicit line-tos follow a moveto
            }
            "L" -> {
                val x = nextNum(); val y = nextNum()
                if (x == null || y == null) { i += 1; continue }
                path.lineTo(x, y)
            }
            else -> i += 1
        }
    }
    return path
}

/** The target country in gold WITHIN its neighbourhood (dim "land" around it), zoomed to a region
 *  a few times the country's own size. */
@Composable
fun CountryContextView(target: GeoShape, modifier: Modifier = Modifier, zoom: Float = 3f) {
    Canvas(modifier) {
        val f = target.focus
        if (f.width <= 0 || f.height <= 0) return@Canvas
        val cx = f.center.x
        val cy = f.center.y
        val aspect = size.width / maxOf(size.height, 1f)
        var rw = f.width * zoom
        var rh = f.height * zoom
        if (rw / rh < aspect) rw = rh * aspect else rh = rw / aspect
        val pad = 8.dp.toPx()
        val scale = minOf((size.width - 2 * pad) / rw, (size.height - 2 * pad) / rh)
        val viewport = Rect(cx - (size.width / 2) / scale, cy - (size.height / 2) / scale,
            cx + (size.width / 2) / scale, cy + (size.height / 2) / scale)
        translate(size.width / 2, size.height / 2) {
            withTransform({ scale(scale, scale, pivot = Offset.Zero); translate(-cx, -cy) }) {
                for (c in GeoShapes.all) {
                    if (c.name == target.name || !c.focus.overlaps(viewport)) continue
                    drawPath(c.path, colorHex(Lu.inkDim).opacity(0.20f))
                    drawPath(c.path, colorHex(Lu.inkDim).opacity(0.35f), style = Stroke(width = 0.7.dp.toPx() / scale))
                }
                drawPath(target.path, Brush.linearGradient(listOf(colorHex(Lu.gold), colorHex(Lu.tangerine)),
                    start = f.topLeft, end = f.bottomRight))
                drawPath(target.path, colorHex(Lu.ink), style = Stroke(width = 1.6.dp.toPx() / scale))
            }
        }
    }
}
