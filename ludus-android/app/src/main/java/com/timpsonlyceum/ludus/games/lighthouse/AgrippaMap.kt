package com.timpsonlyceum.ludus.games.lighthouse

import com.timpsonlyceum.ludus.core.botPick
import com.timpsonlyceum.ludus.core.LudusDice
import com.timpsonlyceum.ludus.core.diceShuffled
import com.timpsonlyceum.ludus.core.dicePick
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.AtlasCountry
import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.core.GameSpec
import com.timpsonlyceum.ludus.core.GeoAtlas
import com.timpsonlyceum.ludus.core.GeoShapes
import com.timpsonlyceum.ludus.core.Haptics
import com.timpsonlyceum.ludus.core.Heavy
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.LudusMotion
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.core.PtCanvas
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.SfxKind
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.HUDSpace
import com.timpsonlyceum.ludus.kit.shellFrame
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

// MARK: - Agrippa's Map  (Globe Trotters · jigsaw on the real map)  — AgrippaMapView.swift
//
// Marcus Agrippa's great map of the world hung in a colonnade in Rome. Here it lies unfinished on
// the mapmaker's desk and you finish it. Every miss shows the answer: the piece (or name) slides to
// where it really belongs and that land flashes; the map also says where you dropped it. A finished
// board gets a wax seal.
//
// Three ways to finish a board: HOLES (pieces + dashed holes), NAMES (drag each name tag onto its
// land), BLANK (coastlines only: drop each country's piece where it lies).
// Continuous difficulty (tuned off `d`): continents (1) → famous countries with holes (2.5) → more
// countries (3.8) → NAMES (5) → BLANK (6.2) → the hard neighbourhoods (7.4); pieces 2 → 5; hole
// outlines fade (d 4.6 → 6.5); snap tolerance 64 pt → 40 pt. Drag a piece, or tap it then tap its place.

private class APPart(val path: Path, val clip: Rect?) {
    val bounds: Rect = path.getBounds()
}

private enum class APMode { holes, names, blank }

private class APPiece(
    val id: String,
    val name: String,
    val badge: String,
    val parts: List<APPart>,
    val box: Rect,                       // map space
    val pin: Offset? = null,             // NAMES: where the tag sits (inside the land)
) {
    val home: Offset get() = pin ?: Offset(box.midX, box.midY)
}

private class APBoard(
    val title: String,
    val region: Rect,                    // map rect shown
    val pieces: List<APPiece>,
    val backdrop: List<APPart>,          // land already drawn (not pieces)
    val continentBoard: Boolean,
    val mode: APMode = APMode.holes,
)

/** Sub-outlines of a country (islands etc.) as separate paths. */
private fun apSubpaths(c: AtlasCountry): List<Path> = c.rings.map { it.path() }

/** Where each continent's land is gathered from (drops far-flung islands and the dateline wrap). */
private fun apWindow(cont: String): Rect = when (cont) {
    "Europe" -> LH.box(34.0, 82.0, -32.0, 60.0)
    "Asia" -> LH.box(-12.0, 82.0, 25.0, 180.0)
    "Africa" -> LH.box(-36.0, 38.0, -26.0, 64.0)
    "North America" -> LH.box(5.0, 84.0, -180.0, -10.0)
    "South America" -> LH.box(-57.0, 14.0, -92.0, -30.0)
    else -> LH.box(-50.0, 0.0, 110.0, 180.0)
}

private fun apParts(c: AtlasCountry, window: Rect, clip: Rect? = null): List<APPart> =
    c.rings.filter { r -> r.bounds.intersectsR(window) && (clip == null || r.bounds.intersectsR(clip)) }.map { APPart(it.path(), clip) }

private fun apBox(parts: List<APPart>): Rect {
    var acc: Rect? = null
    for (p in parts) {
        val b = if (p.clip != null) p.bounds.intersectionR(p.clip) else p.bounds
        if (b != null) acc = acc.unionR(b)
    }
    return acc ?: Rect.Zero
}

private val apRussiaWest: Rect by lazy { rectXYWH(400f, 0f, GeoAtlas.uralsX - 400, 900f) }
private val apRussiaEast: Rect by lazy { rectXYWH(GeoAtlas.uralsX, 0f, 1000 - GeoAtlas.uralsX, 900f) }

/** A continent as one piece. */
private fun apContinent(cont: String): APPiece {
    val win = apWindow(cont)
    val parts = ArrayList<APPart>()
    for (c in GeoAtlas.countries) {
        if (c.name == "Russia") {
            if (cont == "Europe") parts += apParts(c, win, apRussiaWest)
            if (cont == "Asia") parts += apParts(c, win, apRussiaEast)
        } else if (c.continent == cont) {
            parts += apParts(c, win)
        }
    }
    return APPiece(cont, cont, LH.icon(cont), parts, apBox(parts))
}

private val apRanks: Map<String, Int> by lazy {
    val m = HashMap<String, Int>()
    for (s in GeoShapes.all) if (s.name !in m) m[s.name] = s.rank
    m
}

/** Territories and disputed lands are drawn on the map but never asked as a piece. */
private val apNeverAsked = setOf("Russia", "Western Sahara", "Somaliland", "Somalia", "Northern Cyprus", "Palestine",
    "Kosovo", "Taiwan", "Puerto Rico", "Falkland Islands / Malvinas", "New Caledonia")

/** A country as a piece: its outline inside `window` (mainland + nearby islands), trimmed until its
 *  home lies on the board `region`. */
private fun apCountry(c: AtlasCountry, window: Rect, region: Rect, names: Boolean): APPiece {
    val parts = ArrayList(apParts(c, window))
    val main = LH.mainBox(c)
    fun mid(r: Rect) = Offset(r.midX, r.midY)
    while (parts.size > 1 && !region.containsP(mid(apBox(parts)))) {
        var far = 0
        var fd = -1f
        for (i in parts.indices) {
            val pm = mid(parts[i].bounds)
            val dd = hypot(pm.x - main.midX, pm.y - main.midY)
            if (dd > fd) { fd = dd; far = i }
        }
        parts.removeAt(far)
    }
    return APPiece(c.name, apShort[c.name] ?: c.name, apFlag(c.name), parts, apBox(parts), if (names) LH.pin(c) else null)
}

/** Tray labels are small: the long official names get their everyday short form. */
private val apShort = mapOf(
    "Democratic Republic of the Congo" to "DR Congo", "Central African Republic" to "Central African Rep.",
    "Bosnia and Herzegovina" to "Bosnia", "Dominican Republic" to "Dominican Rep.", "United Arab Emirates" to "UAE",
    "Trinidad and Tobago" to "Trinidad", "Equatorial Guinea" to "Eq. Guinea", "Côte d'Ivoire" to "Ivory Coast",
    "North Macedonia" to "N. Macedonia",
)

private fun apFlag(name: String): String {
    val iso = LHAtlasRings.iso[name]
    if (iso == null || iso.length != 2) return "📍"
    return lhFlagEmoji(iso)
}

/** Boards of countries are drawn from these continents (Oceania is too small for a board). */
private val apBoardContinents = listOf("Africa", "Asia", "Europe", "North America", "South America")

/** The hard boards: neighbourhoods of less-famous countries whose neighbours look alike. */
private class APCluster(val title: String, val cont: String, val names: List<String>)
private val apClusters = listOf(
    APCluster("the Balkans", "Europe", listOf("Serbia", "Bosnia and Herzegovina", "Croatia", "Montenegro", "North Macedonia", "Albania", "Slovenia", "Bulgaria")),
    APCluster("the Baltic", "Europe", listOf("Estonia", "Latvia", "Lithuania", "Belarus")),
    APCluster("Central Europe", "Europe", listOf("Czechia", "Slovakia", "Austria", "Hungary", "Slovenia", "Switzerland")),
    APCluster("Eastern Europe", "Europe", listOf("Moldova", "Romania", "Ukraine", "Belarus")),
    APCluster("West Africa", "Africa", listOf("Guinea", "Guinea-Bissau", "Sierra Leone", "Liberia", "Senegal", "Gambia")),
    APCluster("the Gulf of Guinea", "Africa", listOf("Ghana", "Togo", "Benin", "Côte d'Ivoire", "Nigeria")),
    APCluster("Southern Africa", "Africa", listOf("Zambia", "Zimbabwe", "Malawi", "Mozambique", "Botswana", "Namibia")),
    APCluster("the Great Lakes", "Africa", listOf("Rwanda", "Burundi", "Uganda", "Tanzania", "Kenya")),
    APCluster("the Sahel", "Africa", listOf("Mali", "Niger", "Chad", "Burkina Faso", "Mauritania")),
    APCluster("Northeast Africa", "Africa", listOf("Ethiopia", "Eritrea", "Djibouti", "South Sudan", "Sudan")),
    APCluster("Central Asia", "Asia", listOf("Uzbekistan", "Turkmenistan", "Kyrgyzstan", "Tajikistan", "Afghanistan", "Kazakhstan")),
    APCluster("the Middle East", "Asia", listOf("Syria", "Iraq", "Jordan", "Lebanon", "Israel")),
    APCluster("Indochina", "Asia", listOf("Laos", "Cambodia", "Thailand", "Myanmar", "Vietnam")),
    APCluster("Arabia", "Asia", listOf("Saudi Arabia", "Yemen", "Oman", "United Arab Emirates", "Qatar", "Kuwait")),
    APCluster("the Caucasus", "Asia", listOf("Georgia", "Armenia", "Azerbaijan")),
    APCluster("South Asia", "Asia", listOf("Nepal", "Bhutan", "Bangladesh", "Sri Lanka", "Pakistan")),
    APCluster("Central America", "North America", listOf("Guatemala", "Honduras", "El Salvador", "Nicaragua", "Costa Rica", "Panama", "Belize")),
    APCluster("the Caribbean", "North America", listOf("Cuba", "Haiti", "Dominican Republic", "Jamaica", "Bahamas")),
    APCluster("the Andes", "South America", listOf("Ecuador", "Peru", "Bolivia", "Chile")),
    APCluster("southern South America", "South America", listOf("Paraguay", "Uruguay", "Bolivia", "Argentina")),
    APCluster("South America's north coast", "South America", listOf("Guyana", "Suriname", "Venezuela", "Colombia")),
)
private fun apAtlas(name: String): AtlasCountry? = GeoAtlas.countries.firstOrNull { it.name == name }

private class APFlash(val id: String, val wrong: Boolean, val at: Double)
private class APFlyer(val piece: String, val from: Offset, val start: Double)

private class AgrippaModel : ArcadeModel(GameID.agrippaMap.rawValue) {
    var board by mutableStateOf(APBoard("", LH.world, emptyList(), emptyList(), true))
    var placed by mutableStateOf(setOf<String>())
    var boardID by mutableIntStateOf(0)
    var flash by mutableStateOf<APFlash?>(null)
    var flyer by mutableStateOf<APFlyer?>(null)            // a wrong piece sliding home (map space)
    var wrongLand by mutableStateOf<String?>(null)         // NAMES: the land a wrong tag landed on
    var note by mutableStateOf<String?>(null)
    var sealed by mutableStateOf(false)
    /** The sheet's shape (height ÷ width), reported by the view, so a board's window fills it. */
    var sheetAspect = 1.45f
    /** The map board's frame in the shell's space (the view reports it), for the burst point. */
    var boardShell: Rect = Rect.Zero
    private var lastTitle = ""

    /** About 75 s a level for a child: ~4 s a land at I → 5.5 s by VI: 12 at I (50 s), then 15 (~70–80 s). */
    override fun perLevel(level: Int): Int = if (level == 1) 12 else 15

    val holeAlpha: Double get() = ramp(1.0, 0.0, from = 4.6, to = 6.5)
    val tolPt: Float get() = ramp(64.0, 40.0, to = 9.0).toFloat()
    val remaining: List<APPiece> get() = board.pieces.filter { it.id !in placed && flyer?.piece != it.id }

    override fun onBegin() = newBoard()

    fun newBoard() {
        var b = makeBoard()
        if (b.title == lastTitle) b = makeBoard()
        lastTitle = b.title
        board = b; placed = emptySet(); flash = null; flyer = null; note = null; sealed = false; wrongLand = null
        boardID += 1
    }

    // MARK: Making boards

    // Through LudusDice (one draw each, always), so LUDUS_SEED gives the same window as iOS.
    private fun rnd(a: Float, b: Float): Float { val u = LudusDice.unit().toFloat(); return if (b > a) a + u * (b - a) else a }

    /** A window of the sheet's shape `w` map units wide that holds all of `focus`, off-centre at random. */
    private fun window(focus: Rect, w0: Float): Rect {
        val a = max(0.6f, sheetAspect)
        var w = max(w0, focus.width * 1.25f)
        var h = w * a
        if (focus.height * 1.25f > h) { h = focus.height * 1.25f; w = h / a }
        val x = rnd(focus.right + w * 0.06f - w, max(focus.right + w * 0.06f - w, focus.left - w * 0.06f))
        val y = rnd(focus.bottom + h * 0.06f - h, max(focus.bottom + h * 0.06f - h, focus.top - h * 0.06f))
        return rectXYWH(x, y, w, h)
    }

    fun makeBoard(forced: Int? = null): APBoard {
        val n = rampInt(2, 5, to = 7.0)
        var kind = forced ?: tier(listOf(1.0, 2.5, 3.8, 5.0, 6.2, 7.4))
        if (forced == null) LudusDebug.int("LUDUS_AP_KIND")?.let { kind = it }
        return when (kind) {
            0 -> {
                val all = listOf("Africa", "Asia", "Europe", "North America", "South America", "Oceania").map(::apContinent)
                // Early on the big, easy shapes go missing first.
                val easy = listOf("Africa", "South America", "Oceania", "North America")
                val order = if (d < 2) all.filter { it.id in easy }.diceShuffled() else all.diceShuffled()
                val pieces = order.take(min(n + 1, 6))
                val ids = pieces.map { it.id }.toSet()
                val back = all.filter { it.id !in ids }.flatMap { it.parts }
                APBoard("the World", LH.world.insetBy(0f, 40f), pieces, back, true)
            }
            5 -> clusterBoard(max(3, n), if (LudusDice.coin()) APMode.names else APMode.blank)
            else -> {
                val mode = if (kind == 3) APMode.names else (if (kind == 4) APMode.blank else APMode.holes)
                val maxRank = mapOf(1 to 2, 2 to 3, 3 to 3, 4 to 4)[kind] ?: 3
                val minRank = mapOf(1 to 1, 2 to 3, 3 to 2, 4 to 3)[kind] ?: 1
                val width = mapOf(1 to 125f, 2 to 105f, 3 to 115f, 4 to 105f)[kind] ?: 110f
                neighbourhoodBoard(n, mode, minRank, maxRank, width)
            }
        }
    }

    /** A screen-shaped window of one continent around a seed country, with `n` pieces inside it. */
    private fun neighbourhoodBoard(n: Int, mode: APMode, minRank: Int, maxRank: Int, width: Float): APBoard {
        for (attempt in 0 until 30) {
            val cont = apBoardContinents.dicePick()!!
            val region = LH.region(cont)
            val usable = GeoAtlas.countries.filter { c ->
                val mb = LH.mainBox(c)
                val r = apRanks[c.name] ?: 9
                c.continent == cont && c.name !in apNeverAsked && r <= maxRank &&
                    (if (mode == APMode.names) mb.width >= 2.5f else (mb.width >= 5 && mb.height >= 4)) && region.intersectsR(mb)
            }
            val fresh = usable.filter { (apRanks[it.name] ?: 9) >= minRank }
            val seed = fresh.dicePick() ?: continue
            val w = width * (if (attempt > 15) 1.4f else 1f)
            val win = window(LH.mainBox(seed), w)
            val inside = usable.filter { it.name != seed.name && win.insetBy(2f, 2f).containsR(LH.mainBox(it)) }.diceShuffled()
            if (inside.isEmpty()) continue
            val chosen = listOf(seed) + inside.take(n - 1)
            return board(chosen, cont, win, mode)
        }
        return clusterBoard(n, mode)
    }

    private fun clusterBoard(n: Int, mode: APMode): APBoard {
        val cl = apClusters.dicePick()!!
        val all = cl.names.mapNotNull(::apAtlas)
        val chosen = all.diceShuffled().take(n)
        var focus: Rect? = null
        for (c in chosen) focus = focus.unionR(LH.mainBox(c))
        val f = focus!!
        val win = window(f, f.width * 1.3f)
        return board(chosen, cl.title, win, mode)
    }

    private fun board(chosen: List<AtlasCountry>, title: String, region: Rect, mode: APMode): APBoard {
        val pieces = chosen.map { apCountry(it, region.insetBy(-30f, -30f), region, mode == APMode.names) }
        val ids = pieces.map { it.id }.toSet()
        val win = region.insetBy(-40f, -40f)
        // Islands trimmed off a piece are still drawn, as land already in place.
        val trimmed = chosen.zip(pieces).flatMap { (c, pc) ->
            val kept = pc.parts.map { it.bounds }
            apParts(c, region.insetBy(-30f, -30f)).filter { it.bounds !in kept }
        }
        val back = GeoAtlas.countries.filter { it.name !in ids && it.box.intersectsR(win) }.flatMap { apParts(it, win) } + trimmed
        return APBoard(title, region, pieces, back, false, mode)
    }

    // MARK: Play

    /** A piece (or a name tag) dropped at map point `p`; `tol` = snap distance in map units. */
    fun drop(id: String, p: Offset, tol: Float) {
        val piece = board.pieces.firstOrNull { it.id == id }
        if (phase != Phase.playing || piece == null || id in placed || flyer != null) return
        val right: Boolean
        var landed: String? = null
        if (board.mode == APMode.names) {
            // Judged by the land under the pin: inside the country, or a fingertip from its middle.
            val under = LH.country(p)
            landed = under?.name
            right = under?.name == piece.id || hypot(p.x - piece.home.x, p.y - piece.home.y) <= tol * 0.5f
        } else {
            // Within the snap — and nearer its own home than any other piece's still-open home.
            val mine = hypot(p.x - piece.home.x, p.y - piece.home.y)
            val nearerOther = board.pieces.any { it.id != id && it.id !in placed && hypot(p.x - it.home.x, p.y - it.home.y) < mine }
            right = mine <= tol && !nearerOther
        }
        if (right) {
            placed = placed + id
            flash = APFlash(id, false, Main.now())
            note = "${piece.badge} ${piece.name}!"
            // Stamped down: a thud, an ink ring (drawn with the flash) and the sparks from the spot.
            Sfx.play(SfxKind.thud)
            if (boardShell.width > 0) {
                val v = LH.Camera(board.region, boardShell.size).view(piece.home)
                burst(Offset(boardShell.left + v.x, boardShell.top + v.y))
            }
            hit()
            checkDone()
        } else {
            // Where did it land? Name it, then slide the piece (or tag) home.
            if (board.mode == APMode.names) {
                val here = landed?.let { apShort[it] ?: it }
                note = here?.let { "That's $it — ${piece.name} is here!" } ?: "That's the sea — ${piece.name} is here!"
                wrongLand = landed
            } else {
                val near = board.pieces.firstOrNull { it.id !in placed && it.id != id && hypot(p.x - it.home.x, p.y - it.home.y) <= tol }
                note = near?.let { "That's where ${it.name} goes!" } ?: "${piece.name} goes here!"
            }
            flyer = APFlyer(id, p, Main.now())
            flash = APFlash(id, true, Main.now())
            Sfx.play(SfxKind.whoosh)
            miss(reason = "The map got muddled!", delay = 1.8)
            val bid = boardID
            Main.after(0.9) {
                if (phase != Phase.playing || boardID != bid) return@after
                flyer = null
                placed = placed + id
                Sfx.play(SfxKind.thud)
                checkDone()
            }
            Main.after(1.8) { if (boardID == bid) wrongLand = null }
        }
    }

    private fun checkDone() {
        if (placed.size != board.pieces.size) return
        val bid = boardID
        Main.after(0.4) {
            if (phase != Phase.playing || boardID != bid) return@after
            sealed = true
            Sfx.play(SfxKind.sparkle); Haptics.success()
        }
        Main.after(1.7) { if (phase == Phase.playing && !dying && boardID == bid) newBoard() }
    }

    override fun botAct(correct: Boolean) {
        val p = remaining.firstOrNull() ?: return
        if (flyer != null) return
        if (correct) { drop(p.id, p.home, 4f); return }
        // A plainly wrong spot: the far corner — checked to be outside the piece, else any grid point that is.
        val r = board.region
        fun wrong(q: Offset) = LH.country(q)?.name != p.id && hypot(q.x - p.home.x, q.y - p.home.y) > max(8f, r.width * 0.12f)
        // Most slips are the classic mix-up — onto another open piece's home.
        val mixUps = remaining.filter { it.id != p.id && wrong(it.home) }
        val o = mixUps.botPick()
        if (o != null && LudusDice.botUnit() < 0.7) { drop(p.id, o.home, 4f); return }
        var far = Offset(if (p.home.x > r.midX) r.left + r.width * 0.15f else r.right - r.width * 0.15f,
            if (p.home.y > r.midY) r.top + r.height * 0.15f else r.bottom - r.height * 0.15f)
        if (!wrong(far)) {
            val grid = ArrayList<Offset>()
            for (i in 1..9) for (j in 1..9) grid.add(Offset(r.left + r.width * i / 10f, r.top + r.height * j / 10f))
            far = grid.filter(::wrong).botPick() ?: far
        }
        drop(p.id, far, 4f)
    }

    /** LUDUS_SELFCHECK: every cluster name is a real atlas country; every board of every kind has 2+
     *  pieces, all inside the shown window; a NAMES pin lies inside its own country; no territory asked. */
    fun selfCheck() {
        val problems = ArrayList<String>()
        for (cl in apClusters) for (n in cl.names) if (apAtlas(n) == null) problems.add("no atlas country $n")
        val shape = sheetAspect
        var homes = 0
        for (a in listOf(0.6f, 1.0f, 1.45f, 2.1f)) {
            sheetAspect = a
            for (c in GeoAtlas.countries) {
                if (c.name in apNeverAsked) continue
                for (w in listOf(70f, 105f, 125f, 150f)) {
                    repeat(4) {
                        val win = window(LH.mainBox(c), w)
                        val p = apCountry(c, win.insetBy(-30f, -30f), win, false)
                        if (!win.containsP(p.home)) problems.add("${c.name}'s home outside a ${w.toInt()} window")
                        homes += 1
                    }
                }
            }
        }
        sheetAspect = shape
        var boards = 0
        for (kind in 0..5) {
            repeat(250) {
                val b = makeBoard(kind)
                if (b.pieces.size < 2) problems.add("board with ${b.pieces.size} pieces (kind $kind)")
                for (p in b.pieces) {
                    if (p.id in apNeverAsked && kind != 0) problems.add("asked ${p.id}")
                    if (kind > 0) {
                        if (!b.region.insetBy(-2f, -2f).intersectsR(p.box)) problems.add("${p.id} outside the window")
                        if (!b.region.containsP(p.home)) problems.add("${p.id}'s home outside the window")
                    }
                    if (b.mode == APMode.names) apAtlas(p.id)?.let { c -> if (LH.country(p.home)?.name != c.name) problems.add("${p.id} pin not inside it") }
                }
                boards += 1
            }
        }
        if (problems.isEmpty()) LudusDebug.log("SELFCHECK agrippaMap OK: ${apClusters.size} clusters, $homes country homes, $boards boards dealt")
        else LudusDebug.log("SELFCHECK FAIL agrippaMap (${problems.size}): ${problems.toSet().take(6)}")
    }
}

// MARK: - Drawing

private fun DrawScope.apFill(parts: List<APPart>, color: Color) {
    for (p in parts) {
        val c = p.clip
        if (c != null) clipRect(c.left, c.top, c.right, c.bottom) { drawPath(p.path, color) } else drawPath(p.path, color)
    }
}
private fun DrawScope.apStroke(parts: List<APPart>, color: Color, stroke: Stroke) {
    for (p in parts) {
        val c = p.clip
        if (c != null) clipRect(c.left, c.top, c.right, c.bottom) { drawPath(p.path, color, style = stroke) } else drawPath(p.path, color, style = stroke)
    }
}

private fun apPieceHex(piece: APPiece, board: APBoard): Int {
    if (board.continentBoard) return LH.hex(piece.id)
    val palette = listOf(0xe8973a, 0x63b96b, 0x4fa6cf, 0xa96fd6, 0xe0684f, 0xf5c542)
    val i = board.pieces.indexOfFirst { it.id == piece.id }.coerceAtLeast(0)
    return palette[i % palette.size]
}

/** One piece drawn to fit a box (tray slots, the dragged piece); `scale` = map → view scale, null = fit. */
private fun DrawScope.drawAPPiece(piece: APPiece, hex: Int, sz: Size, scale: Float? = null) {
    val b = piece.box
    val k = scale ?: (min(sz.width / max(b.width, 1f), sz.height / max(b.height, 1f)) * 0.92f)
    translate(sz.width / 2, sz.height / 2) {
        scale(k, k, Offset.Zero) {
            translate(-b.midX, -b.midY) {
                translate(1.5f / k, 2.5f / k) { apFill(piece.parts, Color.Black.opacity(0.35f)) }
                apFill(piece.parts, colorHex(hex))
                apStroke(piece.parts, colorHex(0x4a2f12), Stroke(1.2f / k, join = StrokeJoin.Round))
            }
        }
    }
}

/** A name tag (NAMES boards): the flag and the name on a parchment label. */
@Composable
private fun APTag(piece: APPiece, lifted: Boolean = false, picked: Boolean = false, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier
            .dropShadow(shape, Color.Black.opacity(if (lifted) 0.45f else 0.25f), (if (lifted) 6 else 2).dp, 0.dp, (if (lifted) 4 else 1).dp)
            .drawBehind {
                val r = CornerRadius(size.height / 2)
                drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xfbf0d6), colorHex(0xefdcb2))), cornerRadius = r)
                drawRoundRect(colorHex(0x9c7b33), cornerRadius = r, style = Stroke(1.5f * density))
                if (picked) drawRoundRect(colorHex(Lu.gold), cornerRadius = r, style = Stroke(3 * density))
            }
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        LHEmoji(piece.badge, 16f)
        LuText(piece.name, luFont(14f, Heavy), colorHex(lhInk), maxLines = 1, minimumScaleFactor = 0.75f)
    }
}

/** Where things are on screen (window px), for drags that cross from the tray to the map. */
private class APGeo {
    var root = Offset.Zero        // the play area's top-left
    var board = Rect.Zero         // the map board
}

@Composable
fun AgrippaMapView(onClose: () -> Unit) {
    val m = remember { AgrippaModel() }
    val geo = remember { APGeo() }
    var dragging by remember { mutableStateOf<String?>(null) }
    var picked by remember { mutableStateOf<String?>(null) }
    var dragAt by remember { mutableStateOf(Offset.Zero) }       // finger, in the play area (points)
    val density = LocalDensity.current.density
    val lift = if (m.board.mode == APMode.names) 40f else 46f
    fun cam(): LH.Camera = LH.Camera(m.board.region, Size(geo.board.width / density, geo.board.height / density))
    fun gone(p: APPiece) = p.id in m.placed || dragging == p.id || m.flyer?.piece == p.id
    fun pick(p: APPiece) {
        if (m.phase != ArcadeModel.Phase.playing || gone(p)) return
        Sfx.play(SfxKind.tick); Haptics.light()
        if (picked == p.id) { picked = null; m.note = null; return }
        picked = p.id
        m.note = if (m.board.mode == APMode.names) "Now tap the land called ${p.name}" else "Now tap where ${p.name} goes"
    }
    val ctl = APControls(
        pick = ::pick,
        gone = ::gone,
        picked = { picked },
        dragStart = { p, at ->
            if ((!gone(p) || dragging == p.id) && m.phase == ArcadeModel.Phase.playing) {
                if (dragging == null) { dragging = p.id; picked = null; Sfx.play(SfxKind.tick); Haptics.light() }
                dragAt = Offset((at.x - geo.root.x) / density, (at.y - geo.root.y) / density)
            }
        },
        dragMove = { p, at -> if (dragging == p.id) dragAt = Offset((at.x - geo.root.x) / density, (at.y - geo.root.y) / density) },
        dragEnd = { p ->
            if (dragging == p.id) {
                dragging = null
                val bx = (geo.board.left - geo.root.x) / density
                val by = (geo.board.top - geo.root.y) / density
                val point = Offset(dragAt.x - bx, dragAt.y - lift - by)
                val c = cam()
                m.drop(p.id, c.map(point), m.tolPt / c.scale)
            }
        },
    )
    LaunchedEffect(m.boardID) { picked = null }
    ArcadeShell(
        m, GameID.agrippaMap.spec ?: GameSpec("Agrippa's Map", "", "", GameID.agrippaMap),
        accent = Lu.gold, onClose = onClose, backdrop = { APDesk() },
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { geo.root = it.positionInWindow() }) {
            val rootW = maxWidth.value
            Column(Modifier.fillMaxSize().padding(start = 10.dp, end = 10.dp, bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HUDSpace(58f)
                APRibbon(m)
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                    val ow = maxWidth.value
                    val oh = maxHeight.value
                    LaunchedEffect(ow, oh) { m.sheetAspect = oh / max(1f, ow) }
                    // A country board fills the sheet; the world board keeps the world's shape.
                    val r = m.board.region
                    val h = if (m.board.continentBoard) min(oh, max(220f, ow * r.height / max(r.width, 1f) * 1.04f)) else oh
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        APBoardView(m, Size(ow, h), Modifier.size(ow.dp, h.dp)
                            .onGloballyPositioned { geo.board = it.boundsInWindow() }
                            .shellFrame { m.boardShell = it }) { local ->
                            // Tap-to-place: with a piece picked in the tray, a tap on the map puts it there.
                            val id = picked
                            if (id != null && m.phase == ArcadeModel.Phase.playing) {
                                picked = null
                                val c = cam()
                                m.drop(id, c.map(local), m.tolPt / c.scale)
                            }
                        }
                    }
                }
                // Sideways on a tablet the tray runs the full width: bigger pieces.
                val big = rootW > 900
                APTray(m, big, ctl, Modifier.fillMaxWidth().height((if (m.board.mode == APMode.names) 104 else (if (big) 150 else 132)).dp))
            }
            APDragged(m, dragging, dragAt, lift, density, geo)
        }
    }
    LaunchedEffect(Unit) { if (LudusDebug.has("LUDUS_SELFCHECK")) m.selfCheck() }
}

private class APControls(
    val pick: (APPiece) -> Unit,
    val gone: (APPiece) -> Boolean,
    val picked: () -> String?,
    val dragStart: (APPiece, Offset) -> Unit,
    val dragMove: (APPiece, Offset) -> Unit,
    val dragEnd: (APPiece) -> Unit,
)

@Composable
private fun APRibbon(m: AgrippaModel) {
    val b = m.board
    val hint = when (b.mode) {
        APMode.holes -> "Drag — or tap — each piece home"
        APMode.names -> "No holes! Drag or tap each name onto its land"
        APMode.blank -> "A blank map! Drag or tap each land where it lies"
    }
    Row(
        Modifier.fillMaxWidth().lhParchment(14f).padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        LuText("🏛️", sysFont(30f))
        Column(Modifier.weight(1f)) {
            LuText("AGRIPPA'S MAP OF", luFont(12f, Heavy).tracking(1.5f), colorHex(lhInkSoft))
            val title = if (b.title.isEmpty()) " " else (if (b.continentBoard) "The World" else b.title.take(1).uppercase() + b.title.drop(1))
            LuText(title, luSerif(26f, FontWeight.Black), colorHex(lhInk), maxLines = 1, minimumScaleFactor = 0.7f)
        }
        Spacer(Modifier.width(0.dp))   // iOS's Spacer(minLength: 0): one more spaced gap
        Box(Modifier.widthIn(max = 150.dp), contentAlignment = Alignment.CenterEnd) {
            LHText(m.note ?: hint, luFont(13f, Heavy), colorHex(lhInk), maxLines = 3, minimumScaleFactor = 0.75f, align = TextAlign.End)
        }
    }
}

@Composable
private fun APBoardView(m: AgrippaModel, size: Size, modifier: Modifier, onTap: (Offset) -> Unit) {
    val density = LocalDensity.current.density
    val measurer = rememberTextMeasurer()
    // The live layer's clock: runs while a flash, a stamp or a sliding piece is playing, then stops.
    var live by remember { mutableDoubleStateOf(0.0) }
    val flash = m.flash
    val flyer = m.flyer
    LaunchedEffect(flash, flyer, m.phase) {
        var until = 0.0
        flash?.let { until = max(until, it.at + if (it.wrong) 1.6 else 0.6) }
        flyer?.let { until = max(until, it.start + 0.8) }
        while (m.phase == ArcadeModel.Phase.playing && Main.now() < until + 0.04) {
            withFrameNanos { }
            live = Main.now()
        }
        live = Main.now()
    }
    Box(modifier) {
        Box(
            Modifier.fillMaxSize()
                .dropShadow(RoundedCornerShape(10.dp), Color.Black.opacity(0.45f), 10.dp, 0.dp, 6.dp)
                .drawBehind { drawRoundRect(colorHex(0xb9d3cf), cornerRadius = CornerRadius(10.dp.toPx())) }
                .clip(RoundedCornerShape(10.dp))
                .testTag("agrippa.map")
                .semantics { contentDescription = "Agrippa's map" }
                .pointerInput(Unit) { detectTapGestures { v -> onTap(Offset(v.x / density, v.y / density)) } },
        ) {
            val board = m.board
            val placed = m.placed
            val wrongLand = m.wrongLand
            val holeA = m.holeAlpha
            PtCanvas(Modifier.fillMaxSize()) { sz -> drawAPSheet(LH.Camera(board.region, sz), board, placed, wrongLand, holeA, measurer) }
            PtCanvas(Modifier.fillMaxSize()) { sz -> drawAPLive(m, LH.Camera(board.region, sz), live, measurer) }
            Canvas(Modifier.fillMaxSize()) {
                drawRoundRect(colorHex(0x6b4a1f), Offset(2 * density, 2 * density), Size(this.size.width - 4 * density, this.size.height - 4 * density),
                    CornerRadius(8 * density), style = Stroke(4 * density))
            }
        }
        if (m.sealed) {
            val s = remember { Animatable(0f) }
            LaunchedEffect(Unit) { s.animateTo(1f, swiftSpring(0.4, 0.55)) }
            // position() first: it centres the 92-pt seal on the point (size() first left it a 0-size
            // node there, drawn down and to the right of it — off the map's corner).
            PtCanvas(Modifier.position(size.width - 64, size.height - 64).size(92.dp).graphicsLayer {
                val k = 2.4f - 1.4f * s.value
                scaleX = k; scaleY = k; alpha = s.value.coerceIn(0f, 1f); rotationZ = -12f
            }) { _ ->
                drawCircle(Brush.radialGradient(0f to colorHex(0xd8473a), (2f / 46f) to colorHex(0xd8473a), 1f to colorHex(0x8e1f17),
                    center = Offset(46f, 46f), radius = 46f), 46f, Offset(46f, 46f))
                drawCircle(colorHex(0x6e140e), 35f, Offset(46f, 46f), style = Stroke(3f))
                drawTextPt(measurer, "SPQR", luSerif(18f, FontWeight.Black).copy(color = colorHex(0xffd9c9)), Offset(46f, 46f))
            }
        }
    }
}

/** The still sheet: sea, grid, lands, holes and placed pieces, the names written on them, the rose. */
private fun DrawScope.drawAPSheet(cam: LH.Camera, b: APBoard, placed: Set<String>, wrongLand: String?, holeA: Double, measurer: TextMeasurer) {
    val full = cam.size
    // Sea: a sepia-blue wash on parchment.
    drawRect(Brush.linearGradient(listOf(colorHex(0xb9d3cf), colorHex(0x9fc1c0)), Offset.Zero, Offset(full.width, full.height)), size = full)
    val line = 0.8f / cam.scale
    val landHex = 0xe8d7ae
    val border = colorHex(0x7a5a36).opacity(0.6f)
    cam.apply(this) {
        LH.drawGrid(this, if (b.continentBoard) 30.0 else 10.0, 0.18, line, colorHex(0x3b5a66))
        val unplaced = b.pieces.filter { it.id !in placed }.flatMap { it.parts }
        when (b.mode) {
            APMode.blank -> {
                // Coastlines only: stroke every land first, then fill them all over it.
                val land = b.backdrop + unplaced
                apStroke(land, colorHex(0x6b4a26), Stroke(line * 2.6f, join = StrokeJoin.Round))
                apFill(land, colorHex(landHex))
                // …and a land-coloured hairline over every edge, so no seam between neighbours shows.
                apStroke(land, colorHex(landHex), Stroke(line * 1.3f, join = StrokeJoin.Round))
            }
            APMode.names -> {
                apFill(b.backdrop + unplaced, colorHex(landHex))
                apStroke(b.backdrop + unplaced, border, Stroke(line, join = StrokeJoin.Round))
            }
            APMode.holes -> {
                apFill(b.backdrop, colorHex(landHex))
                apStroke(b.backdrop, border, Stroke(line, join = StrokeJoin.Round))
            }
        }
        if (b.continentBoard) drawPath(LH.antarctica, colorHex(0xeef4f2))
        // NAMES: the land a wrong tag landed on blushes.
        if (wrongLand != null) GeoAtlas.countries.firstOrNull { it.name == wrongLand }?.let { drawPath(it.path, colorHex(Lu.coral).opacity(0.55f)) }
        // Holes and placed pieces.
        for (p in b.pieces) {
            if (p.id in placed) {
                apFill(p.parts, colorHex(apPieceHex(p, b)))
                apStroke(p.parts, colorHex(0x4a2f12), Stroke(line * 1.3f, join = StrokeJoin.Round))
            } else if (b.mode == APMode.holes) {
                // Unplaced: plain parchment; at low d a dark cut-out with a dashed edge.
                apFill(p.parts, colorHex(landHex))
                apFill(p.parts, colorHex(0x5b4127).opacity(0.55 * holeA))
                apStroke(p.parts, colorHex(0x3b2410).opacity(holeA),
                    Stroke(line * 1.8f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4 / cam.scale, 3 / cam.scale))))
            }
        }
    }
    // NAMES: the placed names, written on their lands (view space, so they stay readable).
    if (b.mode == APMode.names) for (p in b.pieces) if (p.id in placed) apLabel(cam, p, p.home, 0x9c7b33, measurer)
    // Compass rose in the corner (decoration).
    val rc = Offset(34f, cam.size.height - 34)
    for (k in 0 until 4) {
        val a = k * PI / 2
        val p = Path().apply {
            moveTo(rc.x + sin(a).toFloat() * 24, rc.y - cos(a).toFloat() * 24)
            lineTo(rc.x + sin(a + PI / 2).toFloat() * 5, rc.y - cos(a + PI / 2).toFloat() * 5)
            lineTo(rc.x + sin(a - PI / 2).toFloat() * 5, rc.y - cos(a - PI / 2).toFloat() * 5)
            close()
        }
        drawPath(p, colorHex(if (k == 0) 0xa8321f else 0x5b4127).opacity(0.75f))
    }
    drawTextPt(measurer, "N", luFont(11f).copy(color = colorHex(0xa8321f)), Offset(rc.x, rc.y - 32))
}

/** What moves over the still sheet: a piece's flash, the stamp's ink ring, a wrong piece sliding home. */
private fun DrawScope.drawAPLive(m: AgrippaModel, cam: LH.Camera, now: Double, measurer: TextMeasurer) {
    val line = 0.8f / cam.scale
    val b = m.board
    val pulse = 0.5 + 0.5 * sin(now * 6)
    val f = m.flash
    if (f != null) {
        val p = b.pieces.firstOrNull { it.id == f.id }
        if (p != null) {
            val age = now - f.at
            if (age < (if (f.wrong) 1.6 else 0.6)) {
                val a = if (f.wrong) (0.4 + 0.5 * pulse) else (1 - age / 0.6)
                cam.apply(this) {
                    apFill(p.parts, colorHex(if (f.wrong) Lu.mint else 0xffffff).opacity(a * 0.75))
                    apStroke(p.parts, colorHex(if (f.wrong) 0x2e7d32 else 0xfff3c4).opacity(a), Stroke(line * 3))
                }
                // Its name stays written over the flash, as on the sheet.
                if (b.mode == APMode.names && p.id in m.placed) apLabel(cam, p, p.home, 0x9c7b33, measurer)
            }
            // A piece stamped home: an ink ring slams out from it, with a ring of short ink strokes.
            if (!f.wrong) {
                val k = (now - f.at) / 0.5
                if (k >= 0 && k < 1) {
                    val v = cam.view(p.home)
                    val ink = colorHex(0x8e1f17)
                    val r = (16 + 38 * (1 - (1 - k).pow(3))).toFloat()
                    drawCircle(ink.opacity(0.85 * (1 - k)), r, v, style = Stroke((5 * (1 - k) + 1).toFloat()))
                    val ticks = Path()
                    for (j in 0 until 10) {
                        val ang = j / 10.0 * 2 * PI
                        val ux = cos(ang).toFloat(); val uy = sin(ang).toFloat()
                        ticks.moveTo(v.x + ux * r * 1.12f, v.y + uy * r * 1.12f)
                        ticks.lineTo(v.x + ux * r * 1.32f, v.y + uy * r * 1.32f)
                    }
                    drawPath(ticks, colorHex(0xb8862e).opacity(1 - k), style = Stroke(3f, cap = StrokeCap.Round))
                }
            }
        }
    }
    // A wrong piece (or tag) sliding to its home.
    val fl = m.flyer ?: return
    val p = b.pieces.firstOrNull { it.id == fl.piece } ?: return
    val t = LH.smooth((now - fl.start) / 0.8)
    val dx = (fl.from.x - p.home.x) * (1 - t)
    val dy = (fl.from.y - p.home.y) * (1 - t)
    if (b.mode == APMode.names) {
        apLabel(cam, p, Offset(p.home.x + dx, p.home.y + dy), Lu.coral, measurer)
    } else {
        cam.apply(this) {
            translate(dx, dy) {
                apFill(p.parts, colorHex(apPieceHex(p, b)))
                apStroke(p.parts, colorHex(Lu.coral), Stroke(line * 2.5f))
            }
        }
    }
}

/** A name written on its land (NAMES boards), in view space. */
private fun DrawScope.apLabel(cam: LH.Camera, p: APPiece, mp: Offset, hex: Int, measurer: TextMeasurer) {
    val v = cam.view(mp)
    val text = "${p.badge} ${p.name}"
    val st = luFont(13f, Heavy).copy(color = colorHex(lhInk))
    val s = LHFlags.measure(measurer, text, st)
    val r = rectXYWH(v.x - s.width / 2 - 6, v.y - s.height / 2 - 3, s.width + 12, s.height + 6)
    drawRoundRect(colorHex(0xfbf0d6).opacity(0.95f), r.topLeft, r.size, CornerRadius(r.height / 2))
    drawRoundRect(colorHex(hex), r.topLeft, r.size, CornerRadius(r.height / 2), style = Stroke(1.5f))
    LHFlags.drawText(this, measurer, text, st, v)
}

// MARK: Tray

@Composable
private fun APTray(m: AgrippaModel, big: Boolean, ctl: APControls, modifier: Modifier) {
    BoxWithConstraints(
        modifier
            .dropShadow(RoundedCornerShape(14.dp), Color.Black.opacity(0.4f), 6.dp, 0.dp, 3.dp)
            .drawBehind {
                val r = CornerRadius(14.dp.toPx())
                drawRoundRect(Brush.verticalGradient(listOf(colorHex(0x5a3a1c), colorHex(0x3f2712))), cornerRadius = r)
                drawRoundRect(colorHex(0x2a190b), cornerRadius = r, style = Stroke(2.dp.toPx()))
            },
        contentAlignment = Alignment.Center,
    ) {
        val tw = maxWidth.value - 16
        key(m.boardID) {
            val pieces = m.board.pieces
            if (m.board.mode == APMode.names) {
                val cw = (tw - 12) / 3
                Column(Modifier.padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (row in pieces.chunked(3)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (p in row) Box(Modifier.width(cw.dp), contentAlignment = Alignment.Center) { APTagSlot(m, p, ctl) }
                            repeat(3 - row.size) { Spacer(Modifier.width(cw.dp)) }
                        }
                    }
                }
            } else {
                val n = max(1, pieces.size)
                val w = min(if (big) 112f else 80f, (tw - 6f * (n - 1)) / n)
                Row(Modifier.padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    for (p in pieces) APSlot(m, p, big, w, ctl)
                }
            }
        }
    }
}

private fun Modifier.apGestures(p: APPiece, ctl: APControls, m: AgrippaModel): Modifier = composed {
    val origin = remember { arrayOf(Offset.Zero, Offset.Zero) }   // [slot's window origin, finger]
    this
        .onGloballyPositioned { origin[0] = it.positionInWindow() }
        .pointerInput(p.id) {
            detectDragGestures(
                onDragStart = { o -> if (p.id !in m.placed && m.flyer == null) { origin[1] = origin[0] + o; ctl.dragStart(p, origin[1]) } },
                onDragEnd = { ctl.dragEnd(p) },
                onDragCancel = { ctl.dragEnd(p) },
                onDrag = { c, d -> origin[1] = origin[1] + d; c.consume(); ctl.dragMove(p, origin[1]) },
            )
        }
        .pointerInput(p.id) { detectTapGestures { if (p.id !in m.placed && m.flyer == null) ctl.pick(p) } }
}

@Composable
private fun APSlot(m: AgrippaModel, p: APPiece, big: Boolean, w: Float, ctl: APControls) {
    val isPicked = ctl.picked() == p.id
    val gone = ctl.gone(p)
    Column(
        Modifier.width(w.dp)
            .graphicsLayer { alpha = if (gone) 0.15f else 1f }
            .drawBehind {
                val r = CornerRadius(10.dp.toPx())
                drawRoundRect(Color.Black.opacity(if (isPicked) 0.35f else 0.18f), cornerRadius = r)
                if (isPicked) drawRoundRect(colorHex(Lu.gold), cornerRadius = r, style = Stroke(3.dp.toPx()))
            }
            .semantics { contentDescription = "${p.name}, map piece"; stateDescription = if (isPicked) "Picked up — tap its place on the map" else "" }
            .apGestures(p, ctl, m)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        val hex = apPieceHex(p, m.board)
        PtCanvas(Modifier.fillMaxWidth().height((if (big) 92 else 78).dp)) { sz -> drawAPPiece(p, hex, sz) }
        Box(Modifier.height(30.dp), contentAlignment = Alignment.Center) {
            LHText("${p.badge} ${p.name}", luFont(if (big) 13f else 12f, Heavy), colorHex(0xf6ecd4), maxLines = 2,
                minimumScaleFactor = 0.7f, align = TextAlign.Center)
        }
    }
}

@Composable
private fun APTagSlot(m: AgrippaModel, p: APPiece, ctl: APControls) {
    val isPicked = ctl.picked() == p.id
    APTag(p, lifted = isPicked, picked = isPicked, modifier = Modifier
        .graphicsLayer { alpha = if (ctl.gone(p)) 0.15f else 1f }
        .semantics { contentDescription = "Name tag: ${p.name}"; stateDescription = if (isPicked) "Picked up — tap its land on the map" else "" }
        .apGestures(p, ctl, m))
}

/** Under the finger: a piece at true map scale (so it matches its place), or a name tag on a pin —
 *  lifted above the finger, so the finger never hides where it will land. */
@Composable
private fun APDragged(m: AgrippaModel, dragging: String?, dragAt: Offset, lift: Float, density: Float, geo: APGeo) {
    val id = dragging ?: return
    val p = m.board.pieces.firstOrNull { it.id == id } ?: return
    if (m.board.mode == APMode.names) {
        Box(Modifier.fillMaxSize()) {
            Canvas(Modifier.fillMaxSize()) {
                val k = density
                drawRect(colorHex(0x3b2410), Offset((dragAt.x - 1) * k, (dragAt.y - lift - 26) * k), Size(2 * k, 26 * k))
                drawCircle(colorHex(0xc0392b), 5 * k, Offset(dragAt.x * k, (dragAt.y - lift) * k))
                drawCircle(Color.White, 5 * k, Offset(dragAt.x * k, (dragAt.y - lift) * k), style = Stroke(1.5f * k))
            }
            APTag(p, lifted = true, modifier = Modifier.position(dragAt.x, dragAt.y - lift - 40))
        }
    } else {
        val bw = geo.board.width / density
        val bh = geo.board.height / density
        val k = LH.Camera(m.board.region, Size(bw, bh)).scale
        val w = max(p.box.width * k, 10f)
        val h = max(p.box.height * k, 10f)
        val hex = apPieceHex(p, m.board)
        Box(Modifier.fillMaxSize()) {
            PtCanvas(Modifier.size((w + 8).dp, (h + 8).dp).position(dragAt.x, dragAt.y - lift)) { sz ->
                if (max(w, h) < 40) drawCircle(colorHex(Lu.gold), 23f, Offset(sz.width / 2, sz.height / 2), style = Stroke(3f))
                drawAPPiece(p, hex, sz, k)
            }
        }
    }
}

/** The mapmaker's desk: dark walnut with grain and lamp-light pooling on it. */
@Composable
private fun APDesk() {
    PtCanvas(Modifier.fillMaxSize()) { size ->
        drawRect(Brush.verticalGradient(listOf(colorHex(0x6b4423), colorHex(0x4a2c15)), 0f, size.height), size = size)
        for (i in 0 until 34) {
            val y = i / 34f * size.height
            val p = Path().apply {
                moveTo(0f, y)
                var x = 0f
                while (x < size.width) {
                    x += 40
                    lineTo(x, y + sin(x / 60.0 + i).toFloat() * 3)
                }
            }
            drawPath(p, Color.Black.opacity(if (i % 3 == 0) 0.16f else 0.08f), style = Stroke(if (i % 3 == 0) 2f else 1f))
        }
        // Lamp-light pooling on the desk.
        val r = size.height * 0.6f
        drawRect(Brush.radialGradient(0f to colorHex(0xffd27a).opacity(0.22f), (10f / r) to colorHex(0xffd27a).opacity(0.22f), 1f to Color.Transparent,
            center = Offset(size.width * 0.5f, size.height * 0.45f), radius = r), size = size)
    }
}
