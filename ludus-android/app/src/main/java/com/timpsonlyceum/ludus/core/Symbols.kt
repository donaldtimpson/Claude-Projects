package com.timpsonlyceum.ludus.core

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PersonAddAlt1
import androidx.compose.material.icons.filled.Refresh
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
        "arrow.counterclockwise" -> 1.08f to 1.27f
        "building.columns.fill" -> 1.47f to 1.35f
        "speaker.wave.2.fill", "speaker.wave.1.fill", "speaker.slash.fill" -> 1.6f to 1.09f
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
        "lock.shield.fill" to Icons.Filled.EnhancedEncryption,
        "exclamationmark.lock.fill" to Icons.Filled.Lock,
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
        "arrow.clockwise" to Icons.Filled.Refresh,
        "arrow.uturn.backward" to Icons.AutoMirrored.Filled.Undo,
        "arrow.left.arrow.right" to Icons.Filled.SwapHoriz,
        "arrow.up.and.down" to Icons.Filled.SwapVert,
        "arrow.left" to Icons.AutoMirrored.Filled.ArrowBack,
        "arrow.right" to Icons.AutoMirrored.Filled.ArrowForward,
        "arrow.up" to Icons.Filled.ArrowUpward,
        "arrow.down" to Icons.Filled.ArrowDownward,
    )
}

/** The names drawn in code (anything else here falls back to [material]). */
private val drawn = setOf(
    "laurel.leading", "laurel.trailing", "heart", "heart.fill", "leaf.fill", "star.fill", "sparkle", "sparkles",
    "xmark", "checkmark", "questionmark", "play.fill", "forward.end.fill", "arrow.counterclockwise",
    "chevron.left", "chevron.right", "chevron.compact.down", "arrowtriangle.down.fill", "crown.fill",
    "circle.fill", "square.fill", "triangle.fill", "seal.fill", "circle.dashed", "hexagon.fill",
    "pentagon.fill", "octagon.fill", "square.split.diagonal.fill",
)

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
        val layer = if (name == "leaf.fill") Modifier.cutouts() else Modifier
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
        "laurel.leading" -> drawLaurel(color, mirror = false, weight)
        "laurel.trailing" -> drawLaurel(color, mirror = true, weight)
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
            drawPath(sparklePath(w * 0.42f, h * 0.58f, s * 0.4f), color)
            drawPath(sparklePath(w * 0.8f, h * 0.2f, s * 0.18f), color)
            drawPath(sparklePath(w * 0.82f, h * 0.82f, s * 0.13f), color)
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
fun sparklePath(cx: Float, cy: Float, r: Float): Path = Path().apply {
    val k = r * 0.16f
    moveTo(cx, cy - r)
    quadraticTo(cx + k, cy - k, cx + r, cy)
    quadraticTo(cx + k, cy + k, cx, cy + r)
    quadraticTo(cx - k, cy + k, cx - r, cy)
    quadraticTo(cx - k, cy - k, cx, cy - r)
    close()
}

/**
 * Half a laurel wreath (SF "laurel.leading"; `mirror` = "laurel.trailing"): a stem curving up the
 * left like "(", with leaves alternating out and in along it, the top leaf pointing up-right.
 */
private fun DrawScope.drawLaurel(color: Color, mirror: Boolean, weight: FontWeight) {
    val w = size.width
    val h = size.height
    withTransform({ if (mirror) scale(-1f, 1f, pivot = Offset(w / 2, h / 2)) }) {
        // An unseen spine from the bottom (the middle of a wreath) round the outside to the top;
        // pairs of lens leaves along it, splayed out and in, pointing toward the tip (SF draws no
        // stem).
        val p0 = Offset(w * 0.74f, h * 0.9f)
        val c1 = Offset(w * 0.1f, h * 0.78f)
        val c2 = Offset(w * 0.06f, h * 0.3f)
        val p3 = Offset(w * 0.5f, h * 0.1f)
        fun at(t: Float): Offset {
            val u = 1 - t
            return Offset(
                u * u * u * p0.x + 3 * u * u * t * c1.x + 3 * u * t * t * c2.x + t * t * t * p3.x,
                u * u * u * p0.y + 3 * u * u * t * c1.y + 3 * u * t * t * c2.y + t * t * t * p3.y,
            )
        }
        val heavy = ((weight.weight - 400) / 500f).coerceIn(0f, 1f)
        val leafL = w * 0.42f
        val leafW = w * (0.15f + 0.04f * heavy)
        val ts = floatArrayOf(0.0f, 0.2f, 0.4f, 0.6f, 0.8f, 1.0f)
        for (t in ts) {
            val a = at(t)
            val b = at(minOf(1f, t + 0.02f))
            val q = at(maxOf(0f, t - 0.02f))
            val dir = atan2(b.y - q.y, b.x - q.x)
            drawLeaf(a, dir - 0.62f, leafL, leafW, color)          // out of the wreath
            drawLeaf(a, dir + 0.55f, leafL * 0.86f, leafW, color)  // into it
        }
    }
}

private fun DrawScope.drawLeaf(base: Offset, angle: Float, len: Float, wid: Float, color: Color, fromBase: Boolean = true) {
    val deg = angle * 180f / PI.toFloat()
    rotate(deg, pivot = base) {
        val p = Path().apply {
            moveTo(base.x, base.y)
            quadraticTo(base.x + len * 0.45f, base.y - wid, base.x + len, base.y)
            quadraticTo(base.x + len * 0.45f, base.y + wid, base.x, base.y)
            close()
        }
        drawPath(p, color)
    }
}

/** A `Modifier` that lets a child draw with `BlendMode.Clear`/`DstOut` cut-outs (an offscreen layer). */
fun Modifier.cutouts(): Modifier = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
