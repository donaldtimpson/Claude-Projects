package com.timpsonlyceum.lyceum.drills

import com.timpsonlyceum.lyceum.content.ContentStore
import android.content.Context
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposePath
import androidx.core.graphics.PathParser
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// Bundled vector geography for the map drills — simplified Natural Earth
// boundaries, projected equirectangular into a normalised viewBox and stored as
// SVG path strings (assets/drills/*.json, the same files the iOS app ships).
//
// A full world map is ~175 filled shapes: no image assets, no network, and it
// scales to any screen. The paths are parsed once and cached, because
// PathParser over 175 shapes is not something to redo per frame.

@Serializable
private data class RegionJson(
    val id: String,
    val name: String,
    val continent: String = "",
    val rank: Int = 5,
    val askable: Boolean = true,
    val iso: String? = null,
    val focus: List<Float> = emptyList(),
    val path: String = "",
)

@Serializable
private data class WorldJson(val viewBox: List<Float> = emptyList(), val countries: List<RegionJson> = emptyList())

@Serializable
private data class StatesJson(
    val viewBox: List<Float> = emptyList(),
    val states: List<RegionJson> = emptyList(),
    val rivers: List<RiverJson> = emptyList(),
    val lakes: List<RiverJson> = emptyList(),
    val neighbors: List<RiverJson> = emptyList(),
)

@Serializable
private data class RiverJson(val name: String = "", val path: String = "")

/** Parse SVG path data once; a malformed string draws nothing rather than crashing. */
internal fun parsePathData(d: String): Path = try {
    PathParser.createPathFromPathData(d).asComposePath()
} catch (e: Exception) {
    Path()
}

class GeoRegion(
    val id: String,
    val name: String,
    val continent: String,
    /** Prominence: 2 (most famous) … 7 (obscure). */
    val rank: Int,
    /** False for disputed or dependent territories — still drawn, never asked. */
    val askable: Boolean,
    val iso: String?,
    val pathData: String,
    val focus: Rect?,
) {
    /** Parsed lazily: a drill touches a handful of regions, not all 175. */
    val path: Path by lazy {
        try {
            PathParser.createPathFromPathData(pathData).asComposePath()
        } catch (e: Exception) {
            Path()
        }
    }

    /** The zoom target: the largest landmass's box, or the whole shape's when absent. */
    val focusRect: Rect by lazy { focus ?: path.getBounds() }

    /**
     * The national flag as an emoji, built from the ISO code's regional-indicator
     * letters (🇨🇳 from "CN") — rendered natively, with no bundled flag images.
     * Empty when there is no code, which is the case for US states: their `iso`
     * is a postal abbreviation, not a country code.
     */
    val flag: String
        get() {
            val code = iso ?: return ""
            if (code.length != 2) return ""
            val base = 0x1F1E6
            val sb = StringBuilder()
            for (ch in code.uppercase()) {
                if (ch !in 'A'..'Z') return ""
                sb.appendCodePoint(base + (ch - 'A'))
            }
            return sb.toString()
        }
}

class GeoMapData(
    val viewBox: Rect,
    val regions: List<GeoRegion>,
    val rivers: List<Pair<String, String>> = emptyList(),
    /** Water bodies, drawn over land (carves the lake out of lake-inclusive states). */
    private val lakeData: List<String> = emptyList(),
    /** Context countries (Canada, Mexico), drawn flat grey under the states. */
    private val neighborData: List<String> = emptyList(),
) {
    val riverPaths: List<Path> by lazy { rivers.map { parsePathData(it.second) } }
    val lakes: List<Path> by lazy { lakeData.map(::parsePathData) }
    val neighbors: List<Path> by lazy { neighborData.map(::parsePathData) }
    val askable: List<GeoRegion> = regions.filter { it.askable }
    private val byId = regions.associateBy { it.id }
    fun region(id: String): GeoRegion? = byId[id]
}

object GeoAtlas {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    var world: GeoMapData = GeoMapData(Rect(0f, 0f, 1000f, 500f), emptyList())
        private set
    var usStates: GeoMapData = GeoMapData(Rect(0f, 0f, 1000f, 600f), emptyList())
        private set

    val loaded: Boolean get() = world.regions.isNotEmpty()

    /** Loads the maps (downloaded or bundled, see ContentStore); [force] reloads after new content lands. */
    fun load(context: Context, force: Boolean = false) {
        if (loaded && !force) return
        prepare(context)()
    }

    /**
     * Parses both maps without touching the live ones (safe off the main thread) and returns
     * the swap that installs them. Each map comes from the downloaded copy if it has
     * regions, else the bundled one; if neither parses, the current map stays.
     */
    fun prepare(context: Context): () -> Unit {
        val newWorld = ContentStore.read(context, "drills/world-countries.json") { text ->
            val w = json.decodeFromString(WorldJson.serializer(), text)
            GeoMapData(rect(w.viewBox), w.countries.map { it.toRegion() }).takeIf { it.regions.isNotEmpty() }
        }
        val newStates = ContentStore.read(context, "drills/us-states.json") { text ->
            val s = json.decodeFromString(StatesJson.serializer(), text)
            GeoMapData(
                rect(s.viewBox),
                s.states.map { it.toRegion() },
                s.rivers.map { it.name to it.path },
                s.lakes.map { it.path },
                s.neighbors.map { it.path },
            ).takeIf { it.regions.isNotEmpty() }
        }
        return {
            newWorld?.let { world = it }
            newStates?.let { usStates = it }
        }
    }

    private fun rect(v: List<Float>): Rect =
        if (v.size == 4) Rect(v[0], v[1], v[0] + v[2], v[1] + v[3]) else Rect(0f, 0f, 1000f, 500f)

    private fun RegionJson.toRegion() = GeoRegion(
        id = id,
        name = name,
        continent = continent,
        rank = rank,
        askable = askable,
        iso = iso,
        pathData = path,
        focus = if (focus.size == 4) Rect(focus[0], focus[1], focus[0] + focus[2], focus[1] + focus[3]) else null,
    )
}

/** Capital cities, keyed by atlas region id. */
object GeoCapitals {
    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class CapitalsJson(
        val country: Map<String, String> = emptyMap(),
        val state: Map<String, String> = emptyMap(),
    )

    var country: Map<String, String> = emptyMap()
        private set
    var state: Map<String, String> = emptyMap()
        private set

    fun load(context: Context, force: Boolean = false) {
        if (country.isNotEmpty() && !force) return
        prepare(context)()
    }

    /** Parses the capitals (downloaded if usable, else bundled) and returns the swap. */
    fun prepare(context: Context): () -> Unit {
        val c = ContentStore.read(context, "drills/capitals.json") { text ->
            json.decodeFromString(CapitalsJson.serializer(), text).takeIf { it.country.isNotEmpty() }
        }
        return {
            if (c != null) {
                country = c.country
                state = c.state
            }
        }
    }
}
