package com.timpsonlyceum.ludus.core

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PersonAddAlt1
import androidx.compose.material.icons.filled.Sailing
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

// MARK: - SF Symbols → Android
//
//   Image(systemName: "heart.fill").font(.system(size: 14, weight: .bold)).foregroundStyle(c)
//     → Symbol("heart.fill", 14f, color = c, weight = FontWeight.Bold)
//
// SF Symbols can't ship on Android (licence), so the shell's glyphs are drawn here in code (laurels,
// hearts, stars, sparkles, marks, arrows, play/forward) and the rest map to the nearest Material icon.
// The box is the glyph's: [symbolBox] (most are square at ~1.1× the point size; laurels are tall
// and narrow, as SF's are). An unknown name draws nothing and logs once — add it here (report it).

/** The layout box SF gives a symbol at point size `size` (dp). */
fun symbolBox(name: String, size: Float): Size {
    // Measured from SF Symbols (heavy) at 100 pt: the frame SwiftUI gives the image.
    val (w, h) = when (name) {
        "laurel.leading", "laurel.trailing" -> 0.72f to 1.30f
        "heart", "heart.fill" -> 1.30f to 1.14f
        "leaf.fill" -> 1.29f to 1.14f
        "star.fill" -> 1.35f to 1.28f
        "sparkle" -> 1.25f to 1.22f
        "xmark" -> 1.08f to 1.02f
        "checkmark" -> 1.19f to 1.06f
        "questionmark" -> 0.87f to 1.11f
        "play.fill" -> 0.99f to 1.11f
        "forward.end.fill" -> 1.32f to 1.04f
        "arrow.counterclockwise", "arrow.clockwise" -> 1.08f to 1.27f
        "building.columns.fill" -> 1.47f to 1.35f
        "speaker.wave.2.fill", "speaker.wave.1.fill", "speaker.slash.fill" -> 1.6f to 1.09f
        // measured from SF Symbols (bold) at 200 pt
        "sparkles" -> 1.145f to 1.315f
        "lock.shield.fill" -> 1.085f to 1.165f
        "exclamationmark.lock.fill" -> 0.99f to 1.175f
        "arrow.right", "arrow.left" -> 1.205f to 0.96f
        "arrow.up", "arrow.down" -> 1.035f to 1.11f
        else -> 1.2f to 1.1f
    }
    return Size(size * w, size * h)
}

private fun strokeW(size: Float, w: FontWeight): Float = size * when {
    w.weight >= 900 -> 0.155f
    w.weight >= 800 -> 0.14f
    w.weight >= 700 -> 0.122f
    w.weight >= 600 -> 0.105f
    w.weight >= 500 -> 0.095f
    else -> 0.085f
}

private val material: Map<String, ImageVector> by lazy {
    mapOf(
        "speaker.wave.2.fill" to Icons.AutoMirrored.Filled.VolumeUp,
        "speaker.wave.1.fill" to Icons.AutoMirrored.Filled.VolumeDown,
        "speaker.slash.fill" to Icons.AutoMirrored.Filled.VolumeOff,
        "building.columns.fill" to Icons.Filled.AccountBalance,
        "checkmark.circle.fill" to Icons.Filled.CheckCircle,
        "xmark.circle.fill" to Icons.Filled.Cancel,
        "plus.circle.fill" to Icons.Filled.AddCircle,
        "plus" to Icons.Filled.Add,
        "shield.fill" to Icons.Filled.Shield,
        "shield" to Icons.Outlined.Shield,
        "shield.lefthalf.filled" to Icons.Filled.Security,
        "shield.righthalf.filled" to Icons.Filled.Security,
        "lock.fill" to Icons.Filled.Lock,
        "eye.fill" to Icons.Filled.Visibility,
        "ear" to Icons.Filled.Hearing,
        "pencil" to Icons.Filled.Edit,
        "hourglass" to Icons.Filled.HourglassEmpty,
        "bus.fill" to Icons.Filled.DirectionsBus,
        "delete.left.fill" to Icons.AutoMirrored.Filled.Backspace,
        "text.bubble.fill" to Icons.Filled.Chat,
        "person.fill.badge.plus" to Icons.Filled.PersonAddAlt1,
        "checkmark.seal.fill" to Icons.Filled.Verified,
        "lightbulb.fill" to Icons.Filled.Lightbulb,
        "books.vertical.fill" to Icons.Filled.MenuBook,
        "puzzlepiece.fill" to Icons.Filled.Extension,
        "sailboat.fill" to Icons.Filled.Sailing,
        "hammer.fill" to Icons.Filled.Build,
        "arrow.uturn.backward" to Icons.AutoMirrored.Filled.Undo,
        "arrow.left.arrow.right" to Icons.Filled.SwapHoriz,
        "arrow.up.and.down" to Icons.Filled.SwapVert,
    )
}

/** The names drawn in code (anything else here falls back to [material]). */
private val drawn = setOf(
    "laurel.leading", "laurel.trailing", "heart", "heart.fill", "leaf.fill", "star.fill", "sparkle", "sparkles",
    "xmark", "checkmark", "questionmark", "play.fill", "forward.end.fill", "arrow.counterclockwise", "arrow.clockwise",
    "chevron.left", "chevron.right", "chevron.compact.down", "arrowtriangle.down.fill", "crown.fill",
    "circle.fill", "square.fill", "triangle.fill", "seal.fill", "circle.dashed", "hexagon.fill",
    "pentagon.fill", "octagon.fill", "square.split.diagonal.fill",
    "lock.shield.fill", "exclamationmark.lock.fill", "arrow.right", "arrow.left", "arrow.up", "arrow.down",
)

/** Drawn names that knock holes out of themselves (need an offscreen layer). */
private val cutout = setOf("leaf.fill", "lock.shield.fill", "exclamationmark.lock.fill")

private val warned = HashSet<String>()

/**
 * An SF Symbol at point size [size] in [color] (see the file header). [glow]: SwiftUI's
 * `.shadow(color: glow, radius: glowRadius)` on the glyph — a blurred copy behind it (API 31+;
 * older Android shows the glyph alone).
 */
@Composable
fun Symbol(name: String, size: Float, color: Color, modifier: Modifier = Modifier, weight: FontWeight = FontWeight.Normal,
           glow: Color? = null, glowRadius: Float = 0f) {
    val box = symbolBox(name, size)
    if (glow != null && glowRadius > 0f && android.os.Build.VERSION.SDK_INT >= 31 && name in drawn) {
        Box(modifier.size(box.width.dp, box.height.dp), contentAlignment = Alignment.Center) {
            val pad = glowRadius * 4f
            Canvas(Modifier.requiredSize((box.width + 2 * pad).dp, (box.height + 2 * pad).dp).graphicsLayer {
                renderEffect = BlurEffect(glowRadius * density * 1.6f, glowRadius * density * 1.6f, TileMode.Decal)
            }) {
                val p = pad * density
                translate(p, p) { drawSymbolIn(name, glow, weight, Size(box.width * density, box.height * density)) }
            }
            Symbol(name, size, color, Modifier, weight)
        }
        return
    }
    if (name in drawn) {
        val layer = if (name in cutout) Modifier.cutouts() else Modifier
        Canvas(modifier.size(box.width.dp, box.height.dp).then(layer)) { drawSymbol(name, color, weight) }
        return
    }
    val v = material[name]
    if (v == null) {
        if (warned.add(name)) LudusDebug.log("Symbol: no drawing for \"$name\" (add it to Symbols.kt)")
        Box(modifier.size(box.width.dp, box.height.dp))
        return
    }
    Box(modifier.size(box.width.dp, box.height.dp), contentAlignment = Alignment.Center) {
        Icon(v, contentDescription = null, tint = color, modifier = Modifier.size((size * 1.14f).dp))
    }
}

/** Draws a drawn-in-code symbol into a [box] (px) at the current origin — inside any Canvas. */
fun DrawScope.drawSymbolIn(name: String, color: Color, weight: FontWeight, box: Size) {
    val dc = drawContext
    val old = dc.size
    dc.size = box
    drawSymbol(name, color, weight)
    dc.size = old
}

/** Draws a drawn-in-code symbol filling this DrawScope (also usable inside any Canvas). */
fun DrawScope.drawSymbol(name: String, color: Color, weight: FontWeight = FontWeight.Normal) {
    val w = size.width
    val h = size.height
    val s = minOf(w, h)
    val sw = strokeW(s, weight)
    val round = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (name) {
        "laurel.leading" -> drawSFLaurel(color, mirror = false, weight)
        "laurel.trailing" -> drawSFLaurel(color, mirror = true, weight)
        "heart.fill" -> drawPath(heartPath(w, h), color)
        "heart" -> drawPath(heartPath(w, h), color, style = Stroke(width = sw * 0.85f, join = StrokeJoin.Round))
        "leaf.fill" -> {
            val p = Path().apply {
                moveTo(w * 0.14f, h * 0.88f)
                cubicTo(w * 0.02f, h * 0.38f, w * 0.38f, h * 0.06f, w * 0.92f, h * 0.08f)
                cubicTo(w * 0.96f, h * 0.62f, w * 0.62f, h * 0.94f, w * 0.14f, h * 0.88f)
                close()
            }
            drawPath(p, color)
            // The vein: a stroke cut out of the leaf, ending in the stem.
            drawLine(color, Offset(w * 0.06f, h * 0.98f), Offset(w * 0.3f, h * 0.72f), strokeWidth = sw * 0.8f, cap = StrokeCap.Round)
            drawLine(Color.Black, Offset(w * 0.3f, h * 0.72f), Offset(w * 0.72f, h * 0.3f), strokeWidth = sw * 0.45f,
                cap = StrokeCap.Round, blendMode = BlendMode.DstOut)
        }
        "star.fill" -> drawPath(starPath(w / 2, h / 2, s * 0.5f, s * 0.21f, 5), color)
        "sparkle" -> drawPath(sparklePath(w / 2, h / 2, s * 0.5f), color)
        "sparkles" -> {
            // SF's: the big star low on the right, a middle one on the left, a small one on top
            drawPath(sparklePath(w * 0.561f, h * 0.632f, w * 0.345f, 0.24f), color)
            drawPath(sparklePath(w * 0.256f, h * 0.370f, w * 0.168f, 0.24f), color)
            drawPath(sparklePath(w * 0.463f, h * 0.156f, w * 0.105f, 0.24f), color)
        }
        "lock.shield.fill" -> drawLockShield(color)
        "exclamationmark.lock.fill" -> drawExclamationLock(color)
        "arrow.right" -> drawArrow(color, weight)
        "arrow.left" -> withTransform({ scale(-1f, 1f, Offset(w / 2, h / 2)) }) { drawArrow(color, weight) }
        "arrow.up", "arrow.down" -> {
            // the sideways arrow's drawing turned a quarter (its box is the turned one)
            val up = name == "arrow.up"
            withTransform({
                translate(w / 2, h / 2); rotate(if (up) -90f else 90f, Offset.Zero); translate(-h / 2, -w / 2)
            }) {
                val dc = drawContext
                val old = dc.size
                dc.size = Size(h, w)
                drawArrow(color, weight)
                dc.size = old
            }
        }
        "xmark" -> {
            val a = s * 0.3f
            drawLine(color, Offset(w / 2 - a, h / 2 - a), Offset(w / 2 + a, h / 2 + a), sw * 1.15f, StrokeCap.Round)
            drawLine(color, Offset(w / 2 + a, h / 2 - a), Offset(w / 2 - a, h / 2 + a), sw * 1.15f, StrokeCap.Round)
        }
        "checkmark" -> {
            val p = Path().apply {
                moveTo(w * 0.2f, h * 0.54f); lineTo(w * 0.42f, h * 0.76f); lineTo(w * 0.82f, h * 0.24f)
            }
            drawPath(p, color, style = round)
        }
        "questionmark" -> {
            val p = Path().apply {
                moveTo(w * 0.14f, h * 0.3f)
                cubicTo(w * 0.14f, h * 0.02f, w * 0.9f, h * 0.0f, w * 0.88f, h * 0.29f)
                cubicTo(w * 0.87f, h * 0.48f, w * 0.5f, h * 0.48f, w * 0.5f, h * 0.66f)
            }
            drawPath(p, color, style = Stroke(width = sw * 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawCircle(color, sw * 1.05f, Offset(w * 0.5f, h * 0.87f))
        }
        "play.fill" -> {
            val p = Path().apply {
                moveTo(w * 0.24f, h * 0.12f); lineTo(w * 0.88f, h * 0.5f); lineTo(w * 0.24f, h * 0.88f); close()
            }
            drawPath(p, color)
            drawPath(p, color, style = Stroke(width = s * 0.08f, join = StrokeJoin.Round))
        }
        "forward.end.fill" -> {
            val p = Path().apply {
                moveTo(w * 0.12f, h * 0.18f); lineTo(w * 0.7f, h * 0.5f); lineTo(w * 0.12f, h * 0.82f); close()
            }
            drawPath(p, color)
            drawPath(p, color, style = Stroke(width = s * 0.07f, join = StrokeJoin.Round))
            drawRoundRect(color, Offset(w * 0.74f, h * 0.17f), Size(w * 0.14f, h * 0.66f),
                androidx.compose.ui.geometry.CornerRadius(w * 0.04f))
        }
        // SF's "arrow.clockwise" is "arrow.counterclockwise" mirrored left to right (rendered on the Mac).
        "arrow.clockwise" -> withTransform({ scale(-1f, 1f, Offset(w / 2, h / 2)) }) { drawSymbol("arrow.counterclockwise", color, weight) }
        "arrow.counterclockwise" -> {
            // From the left, down round the bottom and up the right to the top, then a short run
            // left into a chevron head pointing left.
            val r = w * 0.36f
            val c = Offset(w * 0.5f, h * 0.6f)
            val p = Path().apply {
                arcTo(Rect(c.x - r, c.y - r, c.x + r, c.y + r), 180f, -270f, true)
                lineTo(w * 0.34f, c.y - r)
            }
            drawPath(p, color, style = round)
            val tip = Offset(w * 0.3f, c.y - r)
            val head = Path().apply {
                moveTo(tip.x + w * 0.2f, tip.y - h * 0.17f); lineTo(tip.x, tip.y); lineTo(tip.x + w * 0.2f, tip.y + h * 0.17f)
            }
            drawPath(head, color, style = round)
        }
        "chevron.left", "chevron.right" -> {
            val d = if (name == "chevron.left") -1f else 1f
            val p = Path().apply {
                moveTo(w / 2 - d * s * 0.14f, h * 0.2f); lineTo(w / 2 + d * s * 0.14f, h * 0.5f); lineTo(w / 2 - d * s * 0.14f, h * 0.8f)
            }
            drawPath(p, color, style = round)
        }
        "chevron.compact.down" -> {
            val p = Path().apply { moveTo(w * 0.15f, h * 0.4f); lineTo(w * 0.5f, h * 0.6f); lineTo(w * 0.85f, h * 0.4f) }
            drawPath(p, color, style = round)
        }
        "arrowtriangle.down.fill" -> {
            val p = Path().apply { moveTo(w * 0.14f, h * 0.24f); lineTo(w * 0.86f, h * 0.24f); lineTo(w * 0.5f, h * 0.82f); close() }
            drawPath(p, color); drawPath(p, color, style = Stroke(s * 0.08f, join = StrokeJoin.Round))
        }
        "crown.fill" -> {
            val p = Path().apply {
                moveTo(w * 0.1f, h * 0.3f); lineTo(w * 0.32f, h * 0.55f); lineTo(w * 0.5f, h * 0.2f)
                lineTo(w * 0.68f, h * 0.55f); lineTo(w * 0.9f, h * 0.3f); lineTo(w * 0.82f, h * 0.78f)
                lineTo(w * 0.18f, h * 0.78f); close()
            }
            drawPath(p, color); drawPath(p, color, style = Stroke(s * 0.06f, join = StrokeJoin.Round))
            drawRoundRect(color, Offset(w * 0.18f, h * 0.82f), Size(w * 0.64f, h * 0.1f))
        }
        "circle.fill" -> drawCircle(color, s * 0.45f)
        "circle.dashed" -> drawCircle(color, s * 0.42f, style = Stroke(sw * 0.7f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(s * 0.12f, s * 0.1f))))
        "square.fill" -> drawRoundRect(color, Offset(w * 0.1f, h * 0.1f), Size(w * 0.8f, h * 0.8f), androidx.compose.ui.geometry.CornerRadius(s * 0.12f))
        "square.split.diagonal.fill" -> {
            drawRoundRect(color, Offset(w * 0.1f, h * 0.1f), Size(w * 0.8f, h * 0.8f), androidx.compose.ui.geometry.CornerRadius(s * 0.12f),
                style = Stroke(sw * 0.7f))
            val p = Path().apply { moveTo(w * 0.1f, h * 0.9f); lineTo(w * 0.9f, h * 0.1f); lineTo(w * 0.9f, h * 0.9f); close() }
            drawPath(p, color)
        }
        "triangle.fill" -> drawPath(polygon(w / 2, h / 2 + s * 0.06f, s * 0.48f, 3), color)
        "pentagon.fill" -> drawPath(polygon(w / 2, h / 2, s * 0.47f, 5), color)
        "hexagon.fill" -> drawPath(polygon(w / 2, h / 2, s * 0.47f, 6), color)
        "octagon.fill" -> drawPath(polygon(w / 2, h / 2, s * 0.47f, 8, PI / 8), color)
        "seal.fill" -> drawPath(starPath(w / 2, h / 2, s * 0.48f, s * 0.41f, 12), color)
    }
}

private fun polygon(cx: Float, cy: Float, r: Float, n: Int, rot: Double = 0.0): Path = Path().apply {
    for (i in 0 until n) {
        val a = -PI / 2 + rot + i * 2 * PI / n
        val x = cx + r * cos(a).toFloat()
        val y = cy + r * sin(a).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

fun heartPath(w: Float, h: Float): Path = Path().apply {
    moveTo(w * 0.5f, h * 0.95f)
    cubicTo(w * 0.18f, h * 0.72f, w * 0.02f, h * 0.52f, w * 0.03f, h * 0.31f)
    cubicTo(w * 0.04f, h * 0.12f, w * 0.18f, h * 0.03f, w * 0.29f, h * 0.03f)
    cubicTo(w * 0.4f, h * 0.03f, w * 0.47f, h * 0.1f, w * 0.5f, h * 0.18f)
    cubicTo(w * 0.53f, h * 0.1f, w * 0.6f, h * 0.03f, w * 0.71f, h * 0.03f)
    cubicTo(w * 0.82f, h * 0.03f, w * 0.96f, h * 0.12f, w * 0.97f, h * 0.31f)
    cubicTo(w * 0.98f, h * 0.52f, w * 0.82f, h * 0.72f, w * 0.5f, h * 0.95f)
    close()
}

fun starPath(cx: Float, cy: Float, outer: Float, inner: Float, points: Int): Path = Path().apply {
    for (i in 0 until points * 2) {
        val r = if (i % 2 == 0) outer else inner
        val a = -PI / 2 + i * PI / points
        val x = cx + r * cos(a).toFloat()
        val y = cy + r * sin(a).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** SF's "sparkle": a four-pointed star with concave sides. */
fun sparklePath(cx: Float, cy: Float, r: Float, pinch: Float = 0.16f): Path = Path().apply {
    val k = r * pinch
    moveTo(cx, cy - r)
    quadraticTo(cx + k, cy - k, cx + r, cy)
    quadraticTo(cx + k, cy + k, cx, cy + r)
    quadraticTo(cx - k, cy + k, cx - r, cy)
    quadraticTo(cx - k, cy - k, cx, cy - r)
    close()
}

/** Leaf centres (fractions of the glyph box) and headings (degrees clockwise from straight up), measured
 *  from SF's "laurel.leading" (bold): a "(" of lens leaves rising from the bottom middle round the
 *  outside, each node an outer leaf (pointing up and out) and an inner one (up and in), the top open. */
private val sfLaurelLeaves = listOf(
    // outer leaves, top to bottom
    floatArrayOf(0.42f, 0.15f, 10f), floatArrayOf(0.28f, 0.28f, 8f), floatArrayOf(0.22f, 0.44f, 5f),
    floatArrayOf(0.23f, 0.60f, 22f), floatArrayOf(0.40f, 0.75f, 48f), floatArrayOf(0.62f, 0.87f, 82f),
    // inner leaves, top to bottom
    floatArrayOf(0.69f, 0.13f, 55f), floatArrayOf(0.57f, 0.26f, 65f), floatArrayOf(0.48f, 0.38f, 65f),
    floatArrayOf(0.46f, 0.50f, 58f), floatArrayOf(0.51f, 0.62f, 45f), floatArrayOf(0.63f, 0.69f, 20f),
    floatArrayOf(0.80f, 0.78f, 3f),
)

/** Half a laurel wreath (SF "laurel.leading"; `mirror` = "laurel.trailing"). */
private fun DrawScope.drawSFLaurel(color: Color, mirror: Boolean, weight: FontWeight) {
    val w = size.width
    val h = size.height
    val len = w * 0.32f
    val heavy = ((weight.weight - 700) / 200f).coerceIn(-1f, 1f)
    // a rounded lens; its width set so the wreath carries SF's ink (measured at 131 pt bold: the same
    // extents, and 14 % more ink before this 0.88 — the leaves read fatter than SF's)
    val k = len * (0.28f + 0.03f * heavy) * 0.88f
    withTransform({ if (mirror) scale(-1f, 1f, pivot = Offset(w / 2, h / 2)) }) {
        for (l in sfLaurelLeaves) {
            val c = Offset(w * l[0], h * l[1])
            rotate(l[2], pivot = c) {
                val p = Path().apply {
                    moveTo(c.x, c.y + len / 2)
                    cubicTo(c.x + k, c.y + len * 0.3f, c.x + k, c.y - len * 0.3f, c.x, c.y - len / 2)
                    cubicTo(c.x - k, c.y - len * 0.3f, c.x - k, c.y + len * 0.3f, c.x, c.y + len / 2)
                    close()
                }
                drawPath(p, color)
            }
        }
    }
}

/** SF "arrow.right" (round-capped shaft and head), filling this DrawScope's box. */
private fun DrawScope.drawArrow(color: Color, weight: FontWeight) {
    val w = size.width
    val h = size.height
    val sw = h * 0.156f * strokeW(1f, weight) / strokeW(1f, FontWeight.Bold)
    val x0 = w * 0.104f + sw / 2
    val tip = w * 0.888f - sw / 2
    val arm = h * 0.5f - (h * 0.089f + sw / 2)
    val st = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawLine(color, Offset(x0, h / 2), Offset(tip, h / 2), sw, StrokeCap.Round)
    drawPath(Path().apply {
        moveTo(tip - arm, h / 2 - arm); lineTo(tip, h / 2); lineTo(tip - arm, h / 2 + arm)
    }, color, style = st)
}

/** SF "lock.shield.fill": a filled shield with a padlock knocked out of it (needs [cutouts]). */
private fun DrawScope.drawLockShield(color: Color) {
    val w = size.width
    val h = size.height
    val l = w * 0.115f; val r = w * 0.88f; val t = h * 0.073f; val b = h * 0.923f
    val cx = (l + r) / 2
    val shield = Path().apply {
        moveTo(cx, t)
        cubicTo(cx + (r - cx) * 0.4f, t + h * 0.035f, r - w * 0.12f, t + h * 0.045f, r - w * 0.03f, t + h * 0.05f)
        quadraticTo(r, t + h * 0.055f, r, t + h * 0.1f)
        lineTo(r, h * 0.47f)
        cubicTo(r, h * 0.7f, cx + w * 0.2f, h * 0.84f, cx + w * 0.04f, b - h * 0.01f)
        quadraticTo(cx, b + h * 0.005f, cx - w * 0.04f, b - h * 0.01f)
        cubicTo(cx - w * 0.2f, h * 0.84f, l, h * 0.7f, l, h * 0.47f)
        lineTo(l, t + h * 0.1f)
        quadraticTo(l, t + h * 0.055f, l + w * 0.03f, t + h * 0.05f)
        cubicTo(l + w * 0.12f, t + h * 0.045f, cx - (cx - l) * 0.4f, t + h * 0.035f, cx, t)
        close()
    }
    drawPath(shield, color)
    // the padlock, cut out: its body, and the shackle as a thick arch whose hole is x .433….558, top .309
    val clear = BlendMode.Clear
    drawRoundRect(Color.Black, Offset(w * 0.332f, h * 0.445f), Size(w * 0.332f, h * 0.246f),
        androidx.compose.ui.geometry.CornerRadius(w * 0.045f), blendMode = clear)
    val sw = w * 0.062f
    val cxl = w * 0.433f - sw / 2
    val cxr = w * 0.558f + sw / 2
    val top = h * 0.309f - sw / 2
    val d = cxr - cxl
    drawPath(Path().apply {
        moveTo(cxl, h * 0.47f)
        lineTo(cxl, top + d / 2)
        arcTo(androidx.compose.ui.geometry.Rect(cxl, top, cxr, top + d), 180f, 180f, false)
        lineTo(cxr, h * 0.47f)
    }, Color.Black, style = Stroke(sw), blendMode = clear)
}

/** SF "exclamationmark.lock.fill": a padlock with a "!" knocked out of its body (needs [cutouts]). */
private fun DrawScope.drawExclamationLock(color: Color) {
    val w = size.width
    val h = size.height
    val l = w * 0.136f; val r = w * 0.859f
    val bodyTop = h * 0.4f
    drawRoundRect(color, Offset(l, bodyTop), Size(r - l, h * 0.923f - bodyTop), androidx.compose.ui.geometry.CornerRadius(w * 0.11f))
    // the shackle: a thick arch whose hole is x .354….641, top .17
    val sw = w * 0.125f
    val cxl = w * 0.354f - sw / 2
    val cxr = w * 0.641f + sw / 2
    val top = h * 0.072f + sw / 2
    val d = cxr - cxl
    drawPath(Path().apply {
        moveTo(cxl, bodyTop + h * 0.02f)
        lineTo(cxl, top + d / 2)
        arcTo(androidx.compose.ui.geometry.Rect(cxl, top, cxr, top + d), 180f, 180f, false)
        lineTo(cxr, bodyTop + h * 0.02f)
    }, color, style = Stroke(sw))
    val clear = BlendMode.Clear
    drawRoundRect(Color.Black, Offset(w * 0.449f, h * 0.511f), Size(w * 0.091f, h * 0.191f),
        androidx.compose.ui.geometry.CornerRadius(w * 0.045f), blendMode = clear)
    drawCircle(Color.Black, w * 0.0535f, Offset(w * 0.4955f, h * 0.7785f), blendMode = clear)
}

/** A `Modifier` that lets a child draw with `BlendMode.Clear`/`DstOut` cut-outs (an offscreen layer). */
fun Modifier.cutouts(): Modifier = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
