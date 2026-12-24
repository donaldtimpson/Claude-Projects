package com.timpsonlyceum.lyceum.ui.screens

import android.graphics.Matrix
import android.graphics.Region
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseIn
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import com.timpsonlyceum.lyceum.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.lyceum.drills.DrillDiagram
import com.timpsonlyceum.lyceum.drills.GeoAtlas
import com.timpsonlyceum.lyceum.drills.GeoMapData
import com.timpsonlyceum.lyceum.drills.GeoMapKind
import com.timpsonlyceum.lyceum.drills.GeoViewport
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.serif
import com.timpsonlyceum.lyceum.ui.theme.ui
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

// Inline figures for the drills, drawn on a Canvas with no assets — iOS
// DrillDiagram.swift + GeoMapDiagram.swift.

/** The figure that goes with a drill prompt, when it has one. */
@Composable
fun DrillDiagramView(diagram: DrillDiagram) {
    when (diagram) {
        is DrillDiagram.Matrix -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { MatrixBars(diagram.rows) }
        is DrillDiagram.MatrixVector -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            MatrixTimesVector(diagram.matrix, diagram.vector)
        }
        is DrillDiagram.UnitCircle -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            UnitCirclePlot(diagram.angleDeg, diagram.fn)
        }
        is DrillDiagram.Vector -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            VectorPlot(diagram.angleDeg, diagram.component)
        }
        is DrillDiagram.GeoMap -> GeoMapDiagram(diagram.kind, highlightId = diagram.highlightId)
    }
}

private fun minus(v: Int) = v.toString().replace("-", "−")

@Composable
private fun NumCell(v: Int, size: Int, minWidth: Int) {
    Text(
        minus(v),
        style = ui(size, FontWeight.SemiBold).copy(color = Theme.ink, textAlign = TextAlign.Center, fontFeatureSettings = "tnum"),
        modifier = Modifier.widthIn(min = minWidth.dp),
    )
}

/**
 * Numbers in rows and columns that line up — SwiftUI's `Grid`: every cell takes its
 * column's widest width and its row's tallest height, centred in that slot, so a
 * "−12" over a "3" doesn't push its row's other entries out of line.
 */
@Composable
private fun NumGrid(
    rows: List<List<Int>>,
    hSpacing: androidx.compose.ui.unit.Dp,
    vSpacing: androidx.compose.ui.unit.Dp,
    cell: @Composable (Int) -> Unit,
) {
    val cols = rows.maxOfOrNull { it.size } ?: 0
    androidx.compose.ui.layout.Layout(content = { rows.forEach { r -> r.forEach { cell(it) } } }) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val placeables = measurables.map { it.measure(loose) }
        val widths = IntArray(cols)
        val heights = IntArray(rows.size)
        var k = 0
        rows.forEachIndexed { ri, r ->
            r.indices.forEach { ci ->
                val p = placeables[k++]
                widths[ci] = maxOf(widths[ci], p.width)
                heights[ri] = maxOf(heights[ri], p.height)
            }
        }
        val hs = hSpacing.roundToPx()
        val vs = vSpacing.roundToPx()
        val w = widths.sum() + hs * (cols - 1).coerceAtLeast(0)
        val h = heights.sum() + vs * (rows.size - 1).coerceAtLeast(0)
        layout(w, h) {
            var i = 0
            var y = 0
            rows.forEachIndexed { ri, r ->
                var x = 0
                r.indices.forEach { ci ->
                    val p = placeables[i++]
                    p.place(x + (widths[ci] - p.width) / 2, y + (heights[ri] - p.height) / 2)
                    x += widths[ci] + hs
                }
                y += heights[ri] + vs
            }
        }
    }
}

/** Determinant matrix, drawn with the |·| bars. */
@Composable
private fun MatrixBars(rows: List<List<Int>>) {
    Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(3.dp, 68.dp).clip(RoundedCornerShape(1.5.dp)).background(Theme.gold400))
        NumGrid(rows, hSpacing = 20.dp, vSpacing = 10.dp) { NumCell(it, 28, 34) }
        Box(Modifier.size(3.dp, 68.dp).clip(RoundedCornerShape(1.5.dp)).background(Theme.gold400))
    }
}

/** A·v in proper notation: bracketed 2×2 matrix beside a bracketed column vector. */
@Composable
private fun MatrixTimesVector(m: List<List<Int>>, v: List<Int>) {
    Row(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Bracketed {
            NumGrid(m, hSpacing = 16.dp, vSpacing = 8.dp) { NumCell(it, 24, 28) }
        }
        Bracketed {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { v.forEach { NumCell(it, 24, 28) } }
        }
    }
}

@Composable
private fun Bracketed(content: @Composable () -> Unit) {
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        BracketShape(leading = true)
        Box(Modifier.padding(vertical = 2.dp)) { content() }
        BracketShape(leading = false)
    }
}

@Composable
private fun BracketShape(leading: Boolean) {
    val color = Theme.gold400
    Canvas(Modifier.width(8.dp).fillMaxHeight()) {
        val w = 2.dp.toPx()
        val x0 = if (leading) w / 2 else size.width - w / 2
        val x1 = if (leading) size.width else 0f
        val p = androidx.compose.ui.graphics.Path().apply {
            moveTo(x1, w / 2); lineTo(x0, w / 2); lineTo(x0, size.height - w / 2); lineTo(x1, size.height - w / 2)
        }
        drawPath(p, color, style = Stroke(w))
    }
}

private fun DrawScope.pt(v: Float) = v * density

private fun point(c: Offset, deg: Double, r: Float): Offset {
    val a = deg * PI / 180
    return Offset(c.x + r * cos(a).toFloat(), c.y - r * sin(a).toFloat())   // y up
}

private fun DrawScope.seg(p1: Offset, p2: Offset, color: Color, w: Float, dashed: Boolean = false) {
    drawLine(
        color, p1, p2, strokeWidth = pt(w),
        cap = if (dashed) StrokeCap.Butt else StrokeCap.Round,
        pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(pt(4f), pt(3f))) else null,
    )
}

private fun DrawScope.axes(c: Offset, r: Float) {
    val e = pt(8f)
    seg(Offset(c.x - r - e, c.y), Offset(c.x + r + e, c.y), Theme.line, 1f)
    seg(Offset(c.x, c.y - r - e), Offset(c.x, c.y + r + e), Theme.line, 1f)
}

/** The unit-circle dial with the angle's radius and the asked component highlighted. */
@Composable
private fun UnitCirclePlot(deg: Double, fn: String) {
    Canvas(Modifier.size(168.dp)) {
        val c = center
        val r = size.minDimension / 2 - pt(16f)
        axes(c, r)
        drawCircle(Theme.inkSoft.copy(alpha = 0.5f), radius = r, center = c, style = Stroke(pt(1.5f)))
        val p = point(c, deg, r)
        seg(c, p, Theme.ink, 2f)
        val accent = Theme.gold300
        if (fn == "cos") {
            seg(c, Offset(p.x, c.y), accent, 3f)
            seg(p, Offset(p.x, c.y), accent.copy(alpha = 0.6f), 1.5f, dashed = true)
        } else if (fn == "sin") {
            seg(c, Offset(c.x, p.y), accent, 3f)
            seg(p, Offset(c.x, p.y), accent.copy(alpha = 0.6f), 1.5f, dashed = true)
        }
        drawCircle(accent, radius = pt(4.5f), center = p)
    }
}

/** A vector arrow with its x or y component called out. */
@Composable
private fun VectorPlot(deg: Double, comp: String) {
    Canvas(Modifier.size(168.dp)) {
        val c = center
        val r = size.minDimension / 2 - pt(16f)
        axes(c, r)
        val p = point(c, deg, r)
        seg(c, p, Theme.ink, 2.5f)
        // Arrowhead.
        val ang = atan2(p.y - c.y, p.x - c.x)
        val len = pt(9f)
        val spread = (PI / 7).toFloat()
        for (s in listOf(spread, -spread)) {
            seg(p, Offset(p.x - len * cos(ang - s), p.y - len * sin(ang - s)), Theme.ink, 2.5f)
        }
        val accent = Theme.gold300
        if (comp == "x") {
            seg(c, Offset(p.x, c.y), accent, 3.5f)
            seg(p, Offset(p.x, c.y), accent.copy(alpha = 0.6f), 1.5f, dashed = true)
        } else {
            seg(c, Offset(c.x, p.y), accent, 3.5f)
            seg(p, Offset(c.x, p.y), accent.copy(alpha = 0.6f), 1.5f, dashed = true)
        }
        drawCircle(accent, radius = pt(4f), center = p)
    }
}

// MARK: - Geography

/**
 * The map palette — iOS's "natural Earth" look: land tinted by a latitude-driven
 * biome gradient (lush tropics → tan desert belts → temperate green → icy poles),
 * a realistic ocean, and gold for the target. Fixed in both themes, as on iOS.
 */
private object MapPalette {
    val sea = Color(0xFF24506B)
    val border = Color(0xFF2C2416).copy(alpha = 0.30f)
    val frame = Color(0xFF14202B)
    val highlight get() = Theme.gold300
    val highlightStroke get() = Theme.gold500
    val river = Color(0xFF2F6FA8)
    val neighbor = Color(0xFF6F747A)
    val neighborBorder = Color(0xFF4A4E52)
    val biome: List<Pair<Double, Long>> = listOf(
        90.0 to 0xFFE9EDEE, 72.0 to 0xFF93A074, 52.0 to 0xFF5D7D46, 37.0 to 0xFF8F9457,
        26.0 to 0xFFCDB679, 15.0 to 0xFF9AA653, 2.0 to 0xFF3C7A3A, -16.0 to 0xFF93A24D,
        -27.0 to 0xFFC4AF6D, -45.0 to 0xFF5D7D46, -60.0 to 0xFF828F6D,
    )
}

private fun mercY(lat: Double): Double {
    val l = lat.coerceIn(-83.0, 83.0) * PI / 180
    return (PI - ln(tan(PI / 4 + l / 2))) * (1000 / (2 * PI))
}

/** The biome land shading, in atlas (viewBox) coordinates. */
private val landBrush: Brush by lazy {
    val y0 = mercY(90.0)
    val y1 = mercY(-90.0)
    val stops = MapPalette.biome
        .map { ((mercY(it.first) - y0) / (y1 - y0)).toFloat() to Color(it.second) }
        .sortedBy { it.first }
        .toTypedArray()
    Brush.verticalGradient(*stops, startY = y0.toFloat(), endY = y1.toFloat())
}

internal fun atlas(kind: GeoMapKind): GeoMapData = if (kind == GeoMapKind.WORLD) GeoAtlas.world else GeoAtlas.usStates

/** Hit regions per atlas, built once: each region's path rasterised at ×[HIT_SCALE]. */
private const val HIT_SCALE = 8f
private val hitCache = mutableMapOf<GeoMapKind, List<Pair<String, Region>>>()

private fun hitRegions(kind: GeoMapKind): List<Pair<String, Region>> = hitCache.getOrPut(kind) {
    val map = atlas(kind)
    val vb = map.viewBox
    val clip = Region(
        ((vb.left - 2) * HIT_SCALE).toInt(), ((vb.top - 2) * HIT_SCALE).toInt(),
        ((vb.right + 2) * HIT_SCALE).toInt(), ((vb.bottom + 2) * HIT_SCALE).toInt(),
    )
    val m = Matrix().apply { setScale(HIT_SCALE, HIT_SCALE) }
    map.regions.mapNotNull { r ->
        runCatching {
            val p = android.graphics.Path(r.path.asAndroidPath())
            p.transform(m)
            r.id to Region().apply { setPath(p, clip) }
        }.getOrNull()
    }
}

/**
 * Which region a tap belongs to: point-in-shape first; a near miss (a thin coast,
 * a small state) snaps to the nearest region within a tolerance; beyond that,
 * null — a clear miss into open sea.
 */
private fun regionAt(kind: GeoMapKind, x: Float, y: Float, portWidth: Float): String? {
    val xi = (x * HIT_SCALE).toInt()
    val yi = (y * HIT_SCALE).toInt()
    hitRegions(kind).firstOrNull { it.second.contains(xi, yi) }?.let { return it.first }
    val tol = portWidth * 0.055f
    var best: Pair<String, Float>? = null
    for (r in atlas(kind).regions) {
        val f = r.focusRect
        val dx = max(max(f.left - x, 0f), x - f.right)
        val dy = max(max(f.top - y, 0f), y - f.bottom)
        val d = sqrt(dx * dx + dy * dy)
        if (best == null || d < best.second) best = r.id to d
    }
    return best?.takeIf { it.second <= tol }?.first
}

/**
 * The bundled vector atlas with one region highlighted (identify), or the
 * interactive tap-to-locate map. When the target changes the view flies from the
 * last one — out, across, and back in — so the player keeps spatial context.
 *
 * - [focus]: zoom to a window around the target (identify); off = whole atlas.
 * - [highlights]: id → colour fills (locate's green target / red tap); suppresses the ring.
 * - [locateTargetId]: frame an off-centre regional window around this target.
 * - [fillFrame]: fill the given frame edge to edge with pan + pinch (the locate screen);
 *   off = the bordered fixed-aspect card the identify drills use.
 */
@Composable
fun GeoMapDiagram(
    kind: GeoMapKind,
    modifier: Modifier = Modifier,
    highlightId: String = "",
    focus: Boolean = true,
    highlights: Map<String, Color>? = null,
    interactive: Boolean = false,
    onTapRegion: ((String?) -> Unit)? = null,
    locateTargetId: String? = null,
    aspect: Float = 1.6f,
    fillFrame: Boolean = false,
) {
    val map = atlas(kind)
    if (map.regions.isEmpty()) {
        Text("Atlas unavailable", style = serif(14).copy(color = Theme.inkSoft))
        return
    }
    val vb = map.viewBox
    var frameSize by remember { mutableStateOf(Size.Zero) }
    val frameAspect = if (fillFrame && frameSize.height > 0f) frameSize.width / frameSize.height else 0f
    val aspectE = if (frameAspect > 0f) frameAspect else aspect
    val targetId = locateTargetId ?: highlightId

    fun settledPort(id: String) = if (!focus) vb else GeoViewport.settled(map, id, aspectE)
    fun portFor(id: String) =
        if (locateTargetId != null) GeoViewport.locate(map, id, kind, aspectE) else settledPort(id)

    val port = remember(kind) { Animatable(if (fillFrame) vb else portFor(targetId), Rect.VectorConverter) }
    var lastTarget by remember(kind) { mutableStateOf<String?>(null) }
    var introDone by remember(kind) { mutableStateOf(!fillFrame) }
    val scope = rememberCoroutineScope()
    val tapCallback by rememberUpdatedState(onTapRegion)
    val aspectNow by rememberUpdatedState(aspectE)

    // Open on the target (identify), or — full-screen locate — hold the whole atlas
    // a beat, then glide in so the player gets global context before the close-up.
    // A new target flies there; a far one zooms out to a bridge first.
    LaunchedEffect(kind, targetId) {
        if (fillFrame) snapshotFlow { frameSize }.first { it.height > 0f }
        // The frame's shape as it is now, not as it was when this effect launched: the
        // phone turns to landscape while the intro runs.
        fun destNow() = if (locateTargetId != null) GeoViewport.locate(map, targetId, kind, aspectNow)
            else if (!focus) vb else GeoViewport.settled(map, targetId, aspectNow)
        val dest = destNow()
        val prev = lastTarget
        lastTarget = targetId
        when {
            prev == null && fillFrame -> {
                port.snapTo(vb)
                delay(350)
                port.animateTo(destNow(), tween(1000, easing = EaseInOut))
                introDone = true
                // Turned mid-glide: the re-frame effect skipped it, so settle on the new shape.
                val settled = destNow()
                if (settled != port.value) port.animateTo(settled, tween(300, easing = EaseInOut))
            }
            prev == null -> port.snapTo(dest)
            prev != targetId -> {
                val bridge = GeoViewport.bridge(vb, port.value, dest, aspectE)
                if (bridge == null) {
                    port.animateTo(dest, tween(500, easing = EaseInOut))
                } else {
                    port.animateTo(bridge, tween(420, easing = EaseIn))
                    port.animateTo(dest, tween(460, easing = EaseOut))
                }
            }
        }
    }
    // The frame changed shape after settling (a rotation): re-frame on the target.
    LaunchedEffect(frameAspect) {
        if (fillFrame && introDone && frameAspect > 0f) port.snapTo(portFor(targetId))
    }

    val fills = highlights ?: mapOf(highlightId to MapPalette.highlight)
    val ringId = if (highlights == null) highlightId else null

    val shape = RoundedCornerShape(if (fillFrame) 0.dp else 10.dp)
    var m = modifier
    m = if (fillFrame) m.fillMaxSize() else m.fillMaxWidth().aspectRatio(aspect)
    m = m.clip(shape).background(MapPalette.sea)
    if (!fillFrame) m = m.border(1.dp, MapPalette.frame, shape)
    m = m.onSizeChanged { frameSize = Size(it.width.toFloat(), it.height.toFloat()) }
    if (interactive) {
        m = m.pointerInput(kind, interactive) {
            detectTapGestures { pos ->
                val p = port.value
                if (size.width == 0 || p.width <= 0f) return@detectTapGestures
                val scale = min(size.width / p.width, size.height / p.height)
                val tx = (size.width - p.width * scale) / 2f - p.left * scale
                val ty = (size.height - p.height * scale) / 2f - p.top * scale
                tapCallback?.invoke(regionAt(kind, (pos.x - tx) / scale, (pos.y - ty) / scale, p.width))
            }
        }
        if (fillFrame) {
            // Drag to pan, pinch to zoom, clamped to the atlas.
            m = m.pointerInput(kind, interactive) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val base = port.value
                    val scale = min(size.width / base.width, size.height / base.height)
                    var w = (base.width / max(zoom, 0.2f)).coerceIn(vb.width * 0.05f, vb.width)
                    var h = w / aspectNow
                    if (h > vb.height) { h = vb.height; w = h * aspectNow }
                    val cx = base.center.x - pan.x / scale
                    val cy = base.center.y - pan.y / scale
                    val next = GeoViewport.clamp(vb, Rect(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2))
                    scope.launch { port.snapTo(next) }
                }
            }
        }
    }

    Canvas(m) {
        val p = port.value
        if (p.width <= 0f || p.height <= 0f) return@Canvas
        val scale = min(size.width / p.width, size.height / p.height)
        val tx = (size.width - p.width * scale) / 2f - p.left * scale
        val ty = (size.height - p.height * scale) / 2f - p.top * scale
        val onePt = density / scale   // one point, in atlas units

        withTransform({
            translate(tx, ty)
            scale(scale, scale, pivot = Offset.Zero)
        }) {
            // Context countries (Canada/Mexico) at the bottom, flat grey.
            map.neighbors.forEach {
                drawPath(it, MapPalette.neighbor)
                drawPath(it, MapPalette.neighborBorder, style = Stroke(0.4f * onePt))
            }
            map.regions.forEach { r ->
                if (fills[r.id] == null) {
                    drawPath(r.path, landBrush)
                    drawPath(r.path, MapPalette.border, style = Stroke(0.4f * onePt))
                }
            }
            map.regions.forEach { r ->
                val c = fills[r.id] ?: return@forEach
                drawPath(r.path, c)
                drawPath(r.path, MapPalette.highlightStroke, style = Stroke(1f * onePt))
            }
            // Lakes over land and fills (carves Michigan's lake out), then rivers.
            map.lakes.forEach {
                drawPath(it, MapPalette.sea)
                drawPath(it, MapPalette.sea.copy(alpha = 0.9f), style = Stroke(0.3f * onePt))
            }
            map.riverPaths.forEach { drawPath(it, MapPalette.river, style = Stroke(1.4f * onePt)) }
        }

        // A locator ring so a tiny highlighted region is still findable.
        val target = ringId?.let { map.region(it) } ?: return@Canvas
        val b = target.path.getBounds()
        val sb = Rect(b.left * scale + tx, b.top * scale + ty, b.right * scale + tx, b.bottom * scale + ty)
        if (min(sb.width, sb.height) < 30 * density) {
            val rad = max(sb.width, sb.height) / 2 + 13 * density
            drawCircle(MapPalette.highlightStroke, radius = rad, center = sb.center, style = Stroke(1.5f * density))
        }
    }
}

/**
 * A tap-to-locate map: the whole map, no highlight — the player taps the named
 * region. After answering, the correct region is green and a wrong tap red.
 */
@Composable
fun MapTapCard(
    kind: GeoMapKind,
    targetId: String,
    revealed: Boolean,
    tappedId: String?,
    modifier: Modifier = Modifier,
    aspect: Float = 1.6f,
    fillFrame: Boolean = false,
    onTap: (String?) -> Unit,
) {
    val fills: Map<String, Color> = if (!revealed) emptyMap() else buildMap {
        put(targetId, Theme.success)
        if (tappedId != null && tappedId != targetId) put(tappedId, Theme.danger)
    }
    GeoMapDiagram(
        kind, modifier, focus = false, highlights = fills, interactive = !revealed,
        onTapRegion = onTap, locateTargetId = targetId, aspect = aspect, fillFrame = fillFrame,
    )
}
