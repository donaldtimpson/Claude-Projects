package com.timpsonlyceum.ludus.home

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import com.timpsonlyceum.ludus.core.LudusWorld
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.ludusWorlds
import com.timpsonlyceum.ludus.core.rounded

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

// MARK: - Home — the arcade hub as a painted Roman province you travel (HomeView.swift, MapTravel.swift)
//
// The home screen is a tall, hand-painted province map (`ProvinceMap`). It is "the world": eight
// landmarks are subject-worlds strung along one winding road, and the child is a traveler who walks
// the road to a landmark before entering its games. Two taps, two meanings —
//
//   • tap a landmark = GO THERE (the traveler walks the road; a parchment card opens on arrival)
//   • tap PLAY       = PLAY HERE (enter that subject's game list)
//
// The road (Donald's RED line), each landmark's seal (his BLUE marks) and each traveler stop (his
// GREEN marks) are traced from his markup of the art. Every stop is a VERTEX of the road, so the chip
// walks the red line and rests exactly on the green mark — nothing is projected or estimated. The
// camera is a manual vertical offset (`manualCamY`) driven by the SAME animation that walks the
// chip, so the two never fight. Free exploration is a drag pan.
//
// This file: the authored geometry (road, landmarks) and the camera math, ported number for number.

object Prov {
    val red = colorHex(0x9e2b25)
    val ink = colorHex(0x3a2412)      // scroll ink
    val tint = colorHex(0x6a1a16)     // the red wash behind the plaque (and its echo at the bar)
    val coinInk = colorHex(0xfdf0d2)
    val rule = colorHex(0x9a7a3c)
}

/** The baked chrome's geometry (pt). Mirrors tools/chrome/chrome_build.py — change both together. */
object Chrome {
    const val barW = 440f; const val barSide = 52f; const val barTab = 76f; const val barShadow = 8f
    const val barWideW = 1000f              // BottomBarWide: stages wider than a phone
    val panel = Size(420f, 820f); const val panelShadow = 12f   // SidePanel (+ its shadow margin)
    val plaque = Size(262f, 72f)
    val rank = Size(220f, 76f)              // spans the whole tab; rank block centred in it
    const val coin = 25f
    const val sealBox = 84f                 // seal/ring/halo images are drawn in this square…
    const val mapSeal = 0.85f; const val cardSeal = 1.06f   // …shown at these scales
    const val cardW = 344f; const val cardH = 150f; const val cardRod = 13f
    const val plateH = 40f; const val plateRod = 5f
    val play = Size(308f, 54f)              // PLAY plaque image incl. its 6-pt shadow margin
    val standard = Size(42f, 62f); const val standardFoot = 58f; const val standardScale = 0.92f
}

/** Darken a packed-hex colour by `pct` percent (matches the bake's `shade(c, -pct)`). */
fun waxInk(hex: Int, pct: Double): Color {
    fun ch(s: Int) = (((hex shr s) and 0xff) / 255.0 * (1 - pct / 100)).toFloat()
    return Color(ch(16), ch(8), ch(0))
}

/** A world on the map. Two DISTINCT authored places (do not conflate): the seal `x,y` is his BLUE
 *  mark on the building; `stop` is the road vertex at his GREEN mark, where the traveler rests. */
internal data class Landmark(
    val subject: String,     // matches a LudusWorld.subject
    val name: String,        // the landmark's own name (the hero label)
    val key: String,         // chrome asset key: Seal<key>
    val wax: Int,            // the seal's wax colour (also tints its subject label)
    val x: Float,            // seal center: 0…1 across the image (blue mark)
    val y: Float,            // seal center: 0…1 down the image (blue mark)
    val stop: Int,           // index into `roadXY` points of the traveler's rest (green mark)
    val labelDX: Float = 0f, // nudge the nameplate sideways where the resting chip would cover it
    val plateAbove: Boolean = false, // the bottom seal: its scroll hangs above it, clear of the arrival card
) {
    val id: String get() = subject
    val world: LudusWorld? get() = ludusWorlds.firstOrNull { it.subject == subject }
    val arriveAt: Float get() = ludusRoad.t(atVertex = stop)
}

// Mediterranean map (Oct 2026), ordered top→bottom along the road.
internal val landmarks: List<Landmark> = listOf(
    Landmark("Language Arts", "The Library", "Library", 0x3f8a4a, 0.5683f, 0.1835f, 11, labelDX = 32f),
    Landmark("History", "The Forum", "Forum", 0x8a5a34, 0.2754f, 0.2965f, 79),
    Landmark("Science", "Mount Vesuvius", "Vesuvius", 0xc8642a, 0.6700f, 0.3554f, 124),
    Landmark("Logic & Puzzles", "The Colosseum", "Colosseum", 0x7a4aa8, 0.2785f, 0.4367f, 164),
    Landmark("Math", "The Temple", "Temple", 0xb8402e, 0.5005f, 0.5075f, 211),
    Landmark("Money & Life Skills", "The Market", "Market", 0x1f7a6a, 0.7406f, 0.5886f, 269),
    Landmark("Geography", "The Lighthouse", "Lighthouse", 0x2f7fae, 0.2583f, 0.6605f, 289),
    Landmark("Music", "The Theatre", "Theatre", 0xa63a6a, 0.7019f, 0.8018f, 334, plateAbove = true),
)

// The painted map's pixel aspect: 724 × 2272 — the 2172-px art plus 100 px of extra top parchment
// (its torn top edge kept, then the parchment below it mirrored down) so the painting clears the banner.
internal const val mapAspect = 2272f / 724f

// The road: the centerline of Donald's RED line, detouring to each GREEN center along a path that
// stays inside the drawn ink (simplified to ≤0.35 px). Normalized x, y pairs, top→bottom.
private val roadXY = floatArrayOf(
    0.56354f, 0.19278f, 0.55816f, 0.19415f, 0.54714f, 0.19886f, 0.53938f, 0.20136f, 0.53522f, 0.20240f, 0.52919f, 0.20308f,
    0.52263f, 0.20335f, 0.50744f, 0.20335f, 0.50357f, 0.20313f, 0.50023f, 0.20251f, 0.48841f, 0.19887f, 0.48606f, 0.19853f,
    0.48851f, 0.19930f, 0.49030f, 0.20104f, 0.49023f, 0.20631f, 0.48760f, 0.20816f, 0.48080f, 0.21034f, 0.47527f, 0.21140f,
    0.46527f, 0.21221f, 0.44687f, 0.21287f, 0.43659f, 0.21382f, 0.43219f, 0.21487f, 0.42966f, 0.21591f, 0.42711f, 0.21840f,
    0.42776f, 0.21970f, 0.43002f, 0.22079f, 0.43706f, 0.22216f, 0.45192f, 0.22610f, 0.45939f, 0.22722f, 0.47253f, 0.22854f,
    0.47710f, 0.22950f, 0.48055f, 0.23087f, 0.48293f, 0.23293f, 0.48296f, 0.23380f, 0.48092f, 0.23493f, 0.47653f, 0.23599f,
    0.47136f, 0.23660f, 0.42785f, 0.23893f, 0.42234f, 0.23903f, 0.40616f, 0.24015f, 0.37206f, 0.24492f, 0.36146f, 0.24589f,
    0.33839f, 0.24711f, 0.33480f, 0.24775f, 0.32978f, 0.24926f, 0.32748f, 0.25034f, 0.32728f, 0.25120f, 0.33083f, 0.25356f,
    0.33517f, 0.25461f, 0.34866f, 0.25550f, 0.35886f, 0.25683f, 0.36690f, 0.25745f, 0.38347f, 0.25748f, 0.38890f, 0.25780f,
    0.39287f, 0.25818f, 0.40759f, 0.26058f, 0.41956f, 0.26160f, 0.43604f, 0.26385f, 0.44786f, 0.26507f, 0.47503f, 0.26654f,
    0.49078f, 0.26816f, 0.51380f, 0.26963f, 0.52150f, 0.27061f, 0.52714f, 0.27185f, 0.53010f, 0.27332f, 0.53039f, 0.27772f,
    0.52958f, 0.27901f, 0.52741f, 0.28063f, 0.52490f, 0.28168f, 0.51806f, 0.28386f, 0.51243f, 0.28512f, 0.49715f, 0.28715f,
    0.47368f, 0.28971f, 0.46238f, 0.29135f, 0.44508f, 0.29463f, 0.43990f, 0.29489f, 0.42059f, 0.29487f, 0.40897f, 0.29424f,
    0.40059f, 0.29325f, 0.39515f, 0.29310f, 0.39235f, 0.29320f, 0.38899f, 0.29380f, 0.37233f, 0.29905f, 0.36708f, 0.30032f,
    0.34917f, 0.30248f, 0.34308f, 0.30353f, 0.33820f, 0.30521f, 0.33623f, 0.30636f, 0.33564f, 0.30854f, 0.33646f, 0.30982f,
    0.33886f, 0.31088f, 0.34960f, 0.31431f, 0.35502f, 0.31566f, 0.38397f, 0.31850f, 0.40587f, 0.32119f, 0.41727f, 0.32275f,
    0.44423f, 0.32719f, 0.44959f, 0.32857f, 0.45319f, 0.32990f, 0.45559f, 0.33241f, 0.45570f, 0.33416f, 0.45388f, 0.33580f,
    0.44995f, 0.33702f, 0.42077f, 0.34200f, 0.40761f, 0.34520f, 0.38474f, 0.35011f, 0.37311f, 0.35446f, 0.37014f, 0.35594f,
    0.36798f, 0.35847f, 0.36906f, 0.36017f, 0.37134f, 0.36127f, 0.37589f, 0.36225f, 0.38244f, 0.36293f, 0.39065f, 0.36319f,
    0.40401f, 0.36427f, 0.41883f, 0.36746f, 0.43190f, 0.36872f, 0.45381f, 0.36886f, 0.46015f, 0.36930f, 0.47052f, 0.37089f,
    0.48552f, 0.37104f, 0.49179f, 0.37055f, 0.50071f, 0.36891f, 0.50564f, 0.36846f, 0.50844f, 0.36846f, 0.49364f, 0.37307f,
    0.49058f, 0.37486f, 0.49033f, 0.37703f, 0.49101f, 0.37826f, 0.49555f, 0.38074f, 0.49921f, 0.38378f, 0.50560f, 0.38601f,
    0.50997f, 0.38690f, 0.52386f, 0.38819f, 0.53504f, 0.39077f, 0.54361f, 0.39218f, 0.56301f, 0.39447f, 0.58799f, 0.39696f,
    0.59629f, 0.39852f, 0.60972f, 0.40160f, 0.61583f, 0.40397f, 0.61701f, 0.40522f, 0.61695f, 0.40610f, 0.61624f, 0.40694f,
    0.60922f, 0.41123f, 0.60298f, 0.41611f, 0.59931f, 0.41797f, 0.59376f, 0.41993f, 0.58943f, 0.42102f, 0.57864f, 0.42297f,
    0.54546f, 0.42730f, 0.53061f, 0.42964f, 0.52035f, 0.43094f, 0.50320f, 0.43260f, 0.46871f, 0.43709f, 0.46685f, 0.43706f,
    0.46479f, 0.43760f, 0.45414f, 0.43897f, 0.43303f, 0.44292f, 0.42790f, 0.44322f, 0.41417f, 0.44316f, 0.40950f, 0.44250f,
    0.40239f, 0.44053f, 0.39877f, 0.44017f, 0.39508f, 0.44018f, 0.40577f, 0.44356f, 0.40836f, 0.44498f, 0.40884f, 0.44888f,
    0.40754f, 0.45179f, 0.40746f, 0.45398f, 0.40806f, 0.45522f, 0.40992f, 0.45630f, 0.41571f, 0.45817f, 0.41894f, 0.45887f,
    0.43195f, 0.46045f, 0.45137f, 0.46440f, 0.46316f, 0.46561f, 0.49051f, 0.46658f, 0.50663f, 0.46776f, 0.51615f, 0.46827f,
    0.52303f, 0.46837f, 0.54883f, 0.46984f, 0.57439f, 0.47313f, 0.58620f, 0.47433f, 0.62022f, 0.47606f, 0.64267f, 0.47819f,
    0.65212f, 0.47882f, 0.66171f, 0.48054f, 0.67339f, 0.48187f, 0.68668f, 0.48418f, 0.69716f, 0.48528f, 0.71340f, 0.48627f,
    0.73371f, 0.48903f, 0.75583f, 0.49150f, 0.76056f, 0.49239f, 0.76428f, 0.49369f, 0.77184f, 0.49737f, 0.77360f, 0.49856f,
    0.77431f, 0.49985f, 0.77386f, 0.50116f, 0.77180f, 0.50279f, 0.76487f, 0.50607f, 0.76068f, 0.50720f, 0.73995f, 0.51069f,
    0.73226f, 0.51167f, 0.72435f, 0.51242f, 0.72238f, 0.51232f, 0.69677f, 0.51494f, 0.68716f, 0.51494f, 0.68082f, 0.51451f,
    0.66701f, 0.51238f, 0.65906f, 0.51022f, 0.65864f, 0.51098f, 0.65591f, 0.51238f, 0.63735f, 0.51829f, 0.63193f, 0.51943f,
    0.61142f, 0.52066f, 0.58864f, 0.52114f, 0.57773f, 0.52163f, 0.53454f, 0.52449f, 0.51390f, 0.52700f, 0.46882f, 0.53104f,
    0.44466f, 0.53286f, 0.40453f, 0.53758f, 0.38577f, 0.53903f, 0.38162f, 0.54016f, 0.37749f, 0.54293f, 0.37722f, 0.54599f,
    0.38182f, 0.54918f, 0.38619f, 0.55088f, 0.39901f, 0.55488f, 0.40259f, 0.55554f, 0.41993f, 0.55698f, 0.43797f, 0.55915f,
    0.45566f, 0.56004f, 0.46689f, 0.56171f, 0.48634f, 0.56395f, 0.49232f, 0.56504f, 0.49839f, 0.56683f, 0.50144f, 0.56829f,
    0.50356f, 0.57038f, 0.50414f, 0.57168f, 0.50363f, 0.57519f, 0.50251f, 0.57599f, 0.49900f, 0.57734f, 0.48383f, 0.58115f,
    0.47128f, 0.58523f, 0.46342f, 0.58701f, 0.44900f, 0.58960f, 0.43172f, 0.59399f, 0.42504f, 0.59621f, 0.42057f, 0.59893f,
    0.41861f, 0.60195f, 0.41991f, 0.60410f, 0.42262f, 0.60562f, 0.42679f, 0.60677f, 0.43040f, 0.60741f, 0.43948f, 0.60846f,
    0.45555f, 0.60965f, 0.47496f, 0.61299f, 0.48992f, 0.61524f, 0.49171f, 0.61532f, 0.50166f, 0.61829f, 0.50742f, 0.61917f,
    0.52068f, 0.61960f, 0.53325f, 0.62056f, 0.55114f, 0.62060f, 0.55615f, 0.62020f, 0.56688f, 0.61853f, 0.56947f, 0.61851f,
    0.56711f, 0.61902f, 0.55168f, 0.62403f, 0.55009f, 0.62514f, 0.54953f, 0.62726f, 0.54819f, 0.62841f, 0.53766f, 0.63177f,
    0.50162f, 0.63894f, 0.47411f, 0.64301f, 0.44530f, 0.64822f, 0.42300f, 0.65169f, 0.41721f, 0.65288f, 0.40785f, 0.65548f,
    0.40540f, 0.65704f, 0.40331f, 0.65977f, 0.40345f, 0.66415f, 0.40510f, 0.66614f, 0.41452f, 0.67018f, 0.41766f, 0.67196f,
    0.41851f, 0.67361f, 0.41886f, 0.68021f, 0.42127f, 0.68002f, 0.44199f, 0.68002f, 0.44588f, 0.68021f, 0.46003f, 0.68208f,
    0.47526f, 0.68311f, 0.47995f, 0.68375f, 0.48546f, 0.68494f, 0.50671f, 0.69054f, 0.51257f, 0.69241f, 0.52605f, 0.69798f,
    0.53375f, 0.70050f, 0.54531f, 0.70543f, 0.56174f, 0.71077f, 0.57645f, 0.71714f, 0.59858f, 0.72311f, 0.62149f, 0.72799f,
    0.62833f, 0.73017f, 0.63786f, 0.73394f, 0.64257f, 0.73661f, 0.64365f, 0.73833f, 0.64420f, 0.74227f, 0.64353f, 0.74489f,
    0.64263f, 0.74618f, 0.64062f, 0.74733f, 0.63553f, 0.74880f, 0.61540f, 0.75263f, 0.59592f, 0.75485f, 0.56530f, 0.75990f,
    0.50161f, 0.76835f, 0.48875f, 0.77093f, 0.46749f, 0.77581f, 0.45981f, 0.77833f, 0.45524f, 0.78103f, 0.45304f, 0.78580f,
    0.45566f, 0.79100f, 0.45747f, 0.79266f, 0.46472f, 0.79640f, 0.46863f, 0.79922f, 0.47458f, 0.80162f, 0.49698f, 0.80593f,
    0.51845f, 0.80852f, 0.53461f, 0.81096f, 0.53849f, 0.81117f, 0.56058f, 0.81118f, 0.56836f, 0.81042f, 0.56768f, 0.81118f,
    0.56821f, 0.81331f, 0.57367f, 0.81875f, 0.57746f, 0.82045f, 0.58819f, 0.82388f, 0.59072f, 0.82530f, 0.59070f, 0.83042f,
    0.58765f, 0.83205f, 0.58045f, 0.83409f, 0.51808f, 0.84627f, 0.50134f, 0.84832f, 0.48125f, 0.84984f, 0.47422f, 0.85121f,
    0.47024f, 0.85297f, 0.46986f, 0.85427f, 0.47206f, 0.85816f, 0.47614f, 0.86281f, 0.48380f, 0.86987f, 0.48887f, 0.87717f,
    0.48890f, 0.88200f, 0.48785f, 0.88373f, 0.48427f, 0.88658f, 0.48043f, 0.88841f, 0.46734f, 0.89350f, 0.44835f, 0.89787f,
    0.43666f, 0.89920f, 0.42424f, 0.90110f, 0.37337f, 0.90663f, 0.35620f, 0.90944f, 0.34850f, 0.91041f, 0.33260f, 0.91184f,
    0.31859f, 0.91370f, 0.30399f, 0.91619f, 0.29707f, 0.91831f, 0.29040f, 0.92165f, 0.28636f, 0.92492f, 0.28453f, 0.92883f,
)
private val roadPoints: List<Offset> = (roadXY.indices step 2).map { Offset(roadXY[it], roadXY[it + 1]) }
internal val ludusRoad = RoadPath(roadPoints, aspect = mapAspect)

internal fun clampCG(v: Float, lo: Float, hi: Float): Float = max(lo, min(hi, v))

/**
 * A road as normalized (0…1) points over the map image, ordered along the journey. Positions are
 * parameterized by arc-length fraction `t` (0 = first point, 1 = last) for an even walking pace.
 * (MapTravel.swift)
 */
internal class RoadPath(pts: List<Offset>, val aspect: Float) {
    val points: List<Offset> = pts.ifEmpty { listOf(Offset(0.5f, 0.5f)) }
    private val cum: FloatArray   // cumulative arc-length fraction at each point (0…1)

    init {
        val lens = FloatArray(points.size)
        var total = 0f
        for (i in 1 until points.size) {
            val dx = points[i].x - points[i - 1].x
            val dy = (points[i].y - points[i - 1].y) * aspect
            total += sqrt(dx * dx + dy * dy)
            lens[i] = total
        }
        cum = if (total > 0) FloatArray(lens.size) { lens[it] / total } else FloatArray(lens.size)
    }

    /** The normalized point at arc-length fraction `t`. */
    fun point(at: Float): Offset {
        if (points.size <= 1) return points[0]
        val tt = min(1f, max(0f, at))
        for (i in 1 until cum.size) {
            if (tt <= cum[i]) {
                val span = cum[i] - cum[i - 1]
                val f = if (span > 0) (tt - cum[i - 1]) / span else 0f
                return Offset(points[i - 1].x + (points[i].x - points[i - 1].x) * f,
                    points[i - 1].y + (points[i].y - points[i - 1].y) * f)
            }
        }
        return points.last()
    }

    /** The arc-length fraction of vertex `i` — so a stop authored as a vertex is hit exactly. */
    fun t(atVertex: Int): Float = cum[min(max(atVertex, 0), cum.size - 1)]
}

// Where the painting itself begins under the map's top parchment (fraction of the image height):
// the first cloud tops, measured on the 724-px art. And where it ends above the bottom parchment.
private const val paintTop = 268f / 2272f
private const val paintBottom = 2132f / 2272f

/** The map's viewport and the chrome floating over it — everything the camera and travel math
 *  need, measured per layout (so the map works the same in a phone, an upright tablet or a column). */
internal data class MapFrame(
    var w: Float = 0f, var vh: Float = 0f,   // viewport (map width × visible height)
    var topInset: Float = 150f,              // floating chrome the camera keeps the traveler clear of
    var cardBand: Float = 280f,              // reserved bottom band (card + bar) used for framing
    var travelPad: Float = Chrome.barSide,   // over-scroll for the bottom node — never past the bar
                                             // beside the tab, or the void shows
    var bottomPad: Float = Chrome.barSide,   // max scroll stops with the map's bottom edge at the
                                             // bar's top (beside the tab)
    var paintY: Float = 163f,                // the painting's top edge may rise to here on screen: on a
                                             // phone (≤ 440 wide) the top clamp (offset 0) holds first,
                                             // on a wider stage this trims the scaled-up top parchment
    var paintKeep: Float = (1 - paintBottom) * 440 * mapAspect,   // …and at most this much parchment
                                             // shows below the painting (a 440-wide phone's whole margin)
) {
    val h: Float get() = w * mapAspect
    private val bottomTrim: Float get() = max(0f, (1 - paintBottom) * h - paintKeep)
    // The camera never scrolls past the map's top edge (offset ≤ 0) — the art's own parchment border
    // is the margin, so nothing but the painting is ever on screen.
    val camMax: Float get() = min(0f, paintY - paintTop * h)
    val minIdle: Float get() = min(camMax, vh - h - bottomPad + bottomTrim)     // free-scroll bottom bound
    val minTravel: Float get() = min(camMax, vh - h - travelPad + bottomTrim)   // travel/card over-scroll

    /** The camera offset that frames road position `t` between the chrome bands. */
    fun cam(at: Float, travel: Boolean): Float {
        val desiredY = topInset + (vh - topInset - cardBand) / 2
        return clampCG(desiredY - ludusRoad.point(at).y * h, if (travel) minTravel else minIdle, camMax)
    }
}

/** Safe-area insets in stage points. */
internal data class Insets(val top: Float = 0f, val bottom: Float = 0f, val leading: Float = 0f, val trailing: Float = 0f)

/** The home's two shapes. Portrait (phones, upright tablets): the map fills the stage under the
 *  plaque and the bar. Sideways tablets ("Atlas and Ledger"): the map is a left column and the
 *  chrome lives in a lacquer side panel on the right. */
internal data class HomeLayout(
    val stage: Size = Size.Zero,     // the whole physical stage (under status bar + navigation bar)
    val insets: Insets = Insets(),
) {
    val atlas: Boolean get() = stage.width > stage.height && stage.width >= 900
    val panelW: Float get() = if (atlas) clampCG((stage.width * 0.35f).rounded(), 380f, Chrome.panel.width) else 0f
    val map: MapFrame
        get() {
            val m = MapFrame(w = stage.width - panelW, vh = stage.height)
            if (m.w > Chrome.barW) m.paintY = 150f   // wide portrait: the painting starts where a phone's does
            if (atlas) {   // nothing floats over the column but the status bar's tint
                m.topInset = insets.top + 40; m.cardBand = insets.bottom + 40
                m.travelPad = 0f; m.bottomPad = 0f
                m.paintY = insets.top + 30; m.paintKeep = insets.bottom + 16
            }
            return m
        }
}

/** A world's progress as its seal shows it: `n` ring segments (one per game in that world, ≤ 6
 *  baked), `done` of them gilded (games the child has won — GameKit's bronze laurel). All won = the
 *  laurel crown. */
data class SealProgress(val n: Int, val done: Int) {
    val ringAsset: String?
        get() {
            if (n <= 0) return null
            if (done >= n) return "RingCrown"
            val segs = min(n, 6)
            return "Ring${segs}_${min(segs - 1, done * segs / n)}"
        }
}

