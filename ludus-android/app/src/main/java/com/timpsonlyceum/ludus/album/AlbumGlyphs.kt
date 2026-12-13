package com.timpsonlyceum.ludus.album

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.AmbientBob
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.LudusStore
import com.timpsonlyceum.ludus.core.Symbol
import com.timpsonlyceum.ludus.core.symbolBox
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.luCinzel
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.shadow
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.villa.Fr
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

// MARK: - The album on the home bar: its glyph, its "something's ready" dot, and the laurel count's wreath
// (AlbumGlyphs.swift)

private object BadgeCache {
    var key = ""
    var value: Boolean? = null
}

/** Something in the album is ready for the child: a grey card they can answer now, a tarnished card,
 *  or a stall card they can afford. (Drives the gold dot on the home bar's album corner.) */
val Album.homeBadge: Boolean
    get() {
        // The home view asks on every redraw: decode the album only when the save, the bank, the
        // run count or the hour changed.
        val d = LudusStore.defaults
        val key = "${d.name}|${d.string(saveKey)?.hashCode() ?: 0}|${LudusStore.denarii}|$runs|${nowDate().toLong() / 3600}"
        BadgeCache.value?.let { if (BadgeCache.key == key) return it }
        val v = computeHomeBadge()
        BadgeCache.key = key; BadgeCache.value = v
        return v
    }

private fun computeHomeBadge(): Boolean {
    val s = Album.load()
    val runs = Album.runs
    if (s.cards.values.any { Album.look(it) == CardLook.tarnished || (Album.look(it) == CardLook.grey && (it.missRun ?: -1) < runs) }) return true
    // the stall restocks after every game, so a game played = new cards to look at
    if (s.stallRun != runs) return LudusStore.denarii >= 20
    return s.stall.mapNotNull { AlbumData.card(it) }.any { s.cards[it.id] == null && it.price <= LudusStore.denarii }
}

const val albumHintKey = "ludus_album_hint_seen"
val Album.hintKey: String get() = albumHintKey

/** After the child's first game, until they've opened the album once: point at it. */
val Album.hintDue: Boolean
    get() {
        // LUDUS_ALBUM_HINT=1: show the hint now (screenshots)
        if (LudusDebug.has("LUDUS_ALBUM_HINT") && !LudusStore.defaults.bool(albumHintKey)) return true
        return runs >= 1 && !LudusStore.defaults.bool(albumHintKey)
    }

fun Album.hintSeen() = LudusStore.defaults.set(albumHintKey, true)

/** The pointing hand's box (the emoji at 40 pt), for lining its tip up with the glyph. */
const val albumHintHandHeight = 48f

/**
 * A one-time hand at the home bar's album corner: "Your coins go here!" (spoken once). It points
 * down at the album from above, its label beside it; or — `beside` (the sideways tablet's panel, where
 * the rank sits just above the coins and the panel's edge just left of them) — a smaller hand points
 * in from the left and the label sits just over the coins. Hang it on the album glyph with
 * [AlbumHinted].
 */
@Composable
fun AlbumHint(beside: Boolean = false, modifier: Modifier = Modifier) {
    LaunchedEffect(Unit) {
        delay(1000)
        AlbumVoice.say("You earned coins! Tap your album to buy picture cards.")
    }
    val dens = androidx.compose.ui.platform.LocalDensity.current.density
    AmbientBob(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (!beside) AlbumHintLabel()
            Box(Modifier.height(albumHintHandHeight.dp), contentAlignment = Alignment.Center) {
                LuText(if (beside) "👉" else "👇", sysFont(40f).shadow(Color.Black.opacity(0.4f), 3f, 0f, 2f, dens), maxLines = 1)
            }
        }
    }
}

/** The hint's "YOUR ALBUM" tag. */
@Composable
private fun AlbumHintLabel(modifier: Modifier = Modifier) {
    Box(modifier.drawBehind {
        drawRoundRect(Fr.frame, cornerRadius = CornerRadius(size.height / 2))
        val sw = 1.dp.toPx()
        drawRoundRect(Fr.gold, Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw), CornerRadius((size.height - sw) / 2), style = Stroke(sw))
    }.padding(horizontal = 10.dp, vertical = 4.dp)) {
        LuText("YOUR ALBUM", luCinzel(12f, bold = true).tracking(1.2f), colorHex(0xfff3d6), maxLines = 1)
    }
}

/**
 * `.albumHint(_:beside:)`: the album hint, anchored to [content] (the album glyph): its hand's tip just
 * above it, or just to its left when `beside`. Only [content]'s size counts for layout.
 */
@Composable
fun AlbumHinted(show: Boolean, beside: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    if (!show) { Box(modifier) { content() }; return }
    Layout(
        content = {
            Box { content() }
            if (beside) {
                AlbumHint(true, Modifier.graphicsLayer {
                    scaleX = 0.7f; scaleY = 0.7f
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0.5f)
                })
                AlbumHintLabel(Modifier.graphicsLayer {
                    scaleX = 0.8f; scaleY = 0.8f
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 1f)
                })
            } else {
                AlbumHint(false)
            }
        },
        modifier = modifier,
    ) { ms, c ->
        val g = ms[0].measure(c)
        val loose = Constraints()
        val others = ms.drop(1).map { it.measure(loose) }
        layout(g.width, g.height) {
            g.place(0, 0)
            if (beside) {
                // the hand's trailing edge 1 pt left of the glyph, centred on it; the label just above it
                val h = others[0]
                h.place(-h.width - (1 * density).roundToInt(), (g.height - h.height) / 2)
                val l = others[1]
                l.place(0, -l.height - (3 * density).roundToInt())
            } else {
                // the hand over the glyph, its label running off to the right (the album sits at the
                // bar's left end, so a centred label would leave the screen)
                val h = others[0]
                h.place(-(4 * density).roundToInt(), -h.height - (2 * density).roundToInt())
            }
        }
    }
}

/** A little fan of two cards (silver behind, gold in front) — the album's sign on the home bar. */
@Composable
fun AlbumGlyph(size: Float, modifier: Modifier = Modifier, ready: Boolean = false) {
    Box(modifier.size((size * 1.15f).dp, size.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size((size * 0.62f).dp, (size * 0.86f).dp)
            .graphicsLayer { translationX = -size * 0.14f * density; rotationZ = -14f }
            .drawBehind {
                drawRoundRect(Brush.linearGradient(listOf(colorHex(0xf4f5f7), colorHex(0x8a9099)), Offset.Zero, Offset(this.size.width, this.size.height)),
                    cornerRadius = CornerRadius(size * 0.1f * density))
            })
        Box(Modifier.size((size * 0.62f).dp, (size * 0.86f).dp)
            .graphicsLayer { translationX = size * 0.12f * density; rotationZ = 10f }
            .dropShadowCompat(size)
            .drawBehind {
                val k = density
                drawRoundRect(Brush.linearGradient(listOf(colorHex(0xfff0b0), colorHex(0xe6b43c), colorHex(0x9a6814)), Offset.Zero, Offset(this.size.width, this.size.height)),
                    cornerRadius = CornerRadius(size * 0.1f * k))
                val p = size * 0.08f * k
                drawRoundRect(colorHex(0x8f2a1e), Offset(p, p), Size(this.size.width - 2 * p, this.size.height - 2 * p), CornerRadius(size * 0.06f * k))
            }, contentAlignment = Alignment.Center) {
            Symbol("star.fill", size * 0.24f, colorHex(0xffe07a), weight = FontWeight.Black)
        }
        if (ready) {
            Box(Modifier.align(Alignment.TopEnd).graphicsLayer { translationX = size * 0.12f * density; translationY = -size * 0.12f * density }
                .size((size * 0.34f).dp).drawBehind {
                    drawCircle(colorHex(0xffd24a))
                    drawCircle(colorHex(0x5a1208), this.size.minDimension / 2, style = Stroke(1.5f * density))
                })
        }
    }
}

private fun Modifier.dropShadowCompat(size: Float): Modifier =
    this.dropShadow(androidx.compose.foundation.shape.RoundedCornerShape((size * 0.1f).dp), Color.Black.opacity(0.35f), 1.dp, y = 1.dp)

/** A gold laurel wreath — the laurel count's sign on the home bar. */
@Composable
fun LaurelGlyph(size: Float, modifier: Modifier = Modifier) {
    val brush = Brush.verticalGradient(listOf(colorHex(0xfff0b0), colorHex(0xe6b43c), colorHex(0x9a6814)))
    Box(modifier.height(size.dp), contentAlignment = Alignment.Center) {
        // the shadow: the wreath again, dark, 1 pt down
        Row(Modifier.graphicsLayer { translationY = density }, horizontalArrangement = Arrangement.spacedBy((-size * 0.28f).dp)) {
            AlbumSymbol("laurel.leading", size * 0.78f, Color.Black.opacity(0.4f), weight = FontWeight.Bold)
            AlbumSymbol("laurel.trailing", size * 0.78f, Color.Black.opacity(0.4f), weight = FontWeight.Bold)
        }
        Row(horizontalArrangement = Arrangement.spacedBy((-size * 0.28f).dp)) {
            GradientSymbol("laurel.leading", size * 0.78f, brush, FontWeight.Bold)
            GradientSymbol("laurel.trailing", size * 0.78f, brush, FontWeight.Bold)
        }
    }
}

/**
 * `Symbol`, except the laurels, drawn here as SF Symbols draws "laurel.leading" / "laurel.trailing":
 * a "(" of lens leaves rising from the bottom middle round the outside, each node an outer leaf
 * (pointing up and out) and an inner one (pointing up and in), the top open, the stems meeting at the
 * bottom. (core/Symbols.kt's laurel reads upside down beside Apple's — reported; private until fixed.)
 */
@Composable
internal fun AlbumSymbol(name: String, size: Float, color: Color, modifier: Modifier = Modifier, weight: FontWeight = FontWeight.Normal) {
    if (name == "exclamationmark.lock.fill") {
        // a padlock with a "!" knocked out of its body (core/Symbols.kt shows a plain lock)
        Canvas(modifier.size((size * 0.78f).dp, (size * 1.08f).dp).graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }) {
            val w = this.size.width
            val h = this.size.height
            val sw = w * 0.16f
            drawPath(Path().apply {
                moveTo(w * 0.24f, h * 0.48f); lineTo(w * 0.24f, h * 0.3f)
                cubicTo(w * 0.24f, h * 0.02f, w * 0.76f, h * 0.02f, w * 0.76f, h * 0.3f); lineTo(w * 0.76f, h * 0.48f)
            }, color, style = Stroke(sw))
            drawRoundRect(color, Offset(0f, h * 0.42f), Size(w, h * 0.58f), CornerRadius(w * 0.14f))
            val clear = androidx.compose.ui.graphics.BlendMode.Clear
            drawRoundRect(Color.Black, Offset(w * 0.43f, h * 0.53f), Size(w * 0.14f, h * 0.24f), CornerRadius(w * 0.07f), blendMode = clear)
            drawCircle(Color.Black, w * 0.08f, Offset(w * 0.5f, h * 0.87f), blendMode = clear)
        }
    } else if (name == "sparkles") {
        // SF's current "sparkles": the big star low on the right, a middle one left, a small one on top
        // (core/Symbols.kt draws the older, mirrored arrangement).
        Canvas(modifier.size((size * 0.95f).dp, (size * 1.14f).dp)) {
            val w = this.size.width
            val h = this.size.height
            drawSparkStar(color, Offset(w * 0.58f, h * 0.65f), w * 0.415f)
            drawSparkStar(color, Offset(w * 0.21f, h * 0.35f), w * 0.208f)
            drawSparkStar(color, Offset(w * 0.46f, h * 0.10f), w * 0.12f)
        }
    } else if (name == "arrow.right") {
        // core/Symbols.kt's Material arrow is thin beside SF's heavy one: drawn here, round-capped.
        Canvas(modifier.size((size * 1.13f).dp, (size * 0.95f).dp)) {
            val w = this.size.width
            val h = this.size.height
            val sw = h * (if (weight.weight >= 800) 0.2f else 0.15f)
            val st = androidx.compose.ui.graphics.drawscope.Stroke(sw, cap = androidx.compose.ui.graphics.StrokeCap.Round,
                join = androidx.compose.ui.graphics.StrokeJoin.Round)
            drawLine(color, Offset(sw / 2 + w * 0.04f, h / 2), Offset(w - sw / 2 - w * 0.02f, h / 2), sw, androidx.compose.ui.graphics.StrokeCap.Round)
            drawPath(Path().apply {
                moveTo(w * 0.52f, sw / 2 + h * 0.04f); lineTo(w - sw / 2 - w * 0.02f, h / 2); lineTo(w * 0.52f, h - sw / 2 - h * 0.04f)
            }, color, style = st)
        }
    } else if (name == "lock.shield.fill") {
        // core/Symbols.kt maps this to a lock with a plus (Material "enhanced encryption"): drawn here as
        // SF draws it — a filled shield with a padlock knocked out of it.
        Canvas(modifier.size((size * 0.84f).dp, (size * 1.04f).dp).graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }) {
            drawLockShield(color)
        }
    } else if (name == "laurel.leading" || name == "laurel.trailing") {
        val box = symbolBox(name, size)
        Canvas(modifier.size(box.width.dp, box.height.dp)) { drawSFLaurel(color, mirror = name == "laurel.trailing") }
    } else {
        Symbol(name, size, color, modifier, weight = weight)
    }
}

/** Leaf centres (fractions of the glyph box) and headings (degrees clockwise from straight up), measured
 *  from SF's "laurel.leading" (bold). */
private val sfLaurelLeaves = listOf(
    // outer leaves, top to bottom
    floatArrayOf(0.42f, 0.15f, 10f), floatArrayOf(0.28f, 0.28f, 8f), floatArrayOf(0.22f, 0.44f, 5f),
    floatArrayOf(0.23f, 0.60f, 22f), floatArrayOf(0.40f, 0.75f, 48f), floatArrayOf(0.62f, 0.87f, 82f),
    // inner leaves, top to bottom
    floatArrayOf(0.69f, 0.13f, 55f), floatArrayOf(0.57f, 0.26f, 65f), floatArrayOf(0.48f, 0.38f, 65f),
    floatArrayOf(0.46f, 0.50f, 58f), floatArrayOf(0.51f, 0.62f, 45f), floatArrayOf(0.63f, 0.69f, 20f),
    floatArrayOf(0.80f, 0.78f, 3f),
)

private fun DrawScope.drawSFLaurel(color: Color, mirror: Boolean) {
    val w = size.width
    val h = size.height
    val len = w * 0.32f
    val k = len * 0.28f                      // a rounded lens: about 0.42 as wide as it is long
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

private fun DrawScope.drawLockShield(color: Color) {
    val w = size.width
    val h = size.height
    val shield = Path().apply {
        moveTo(w * 0.5f, 0f)
        cubicTo(w * 0.66f, h * 0.09f, w * 0.84f, h * 0.12f, w, h * 0.12f)
        lineTo(w, h * 0.46f)
        cubicTo(w, h * 0.74f, w * 0.78f, h * 0.9f, w * 0.5f, h)
        cubicTo(w * 0.22f, h * 0.9f, 0f, h * 0.74f, 0f, h * 0.46f)
        lineTo(0f, h * 0.12f)
        cubicTo(w * 0.16f, h * 0.12f, w * 0.34f, h * 0.09f, w * 0.5f, 0f)
        close()
    }
    drawPath(shield, color)
    // the padlock: a body and its shackle, cut out of the shield
    val bw = w * 0.42f
    val bh = h * 0.26f
    val bx = (w - bw) / 2
    val by = h * 0.47f
    drawRoundRect(Color.Black, Offset(bx, by), Size(bw, bh), CornerRadius(w * 0.05f), blendMode = androidx.compose.ui.graphics.BlendMode.Clear)
    val sw = w * 0.075f
    val sr = w * 0.13f
    val shackle = Path().apply {
        moveTo(w / 2 - sr, by + h * 0.01f)
        lineTo(w / 2 - sr, by - h * 0.07f)
        cubicTo(w / 2 - sr, by - h * 0.07f - sr * 1.3f, w / 2 + sr, by - h * 0.07f - sr * 1.3f, w / 2 + sr, by - h * 0.07f)
        lineTo(w / 2 + sr, by + h * 0.01f)
    }
    drawPath(shackle, Color.Black, style = Stroke(sw), blendMode = androidx.compose.ui.graphics.BlendMode.Clear)
}

/** A four-pointed sparkle with pinched (concave) sides, centred at [c], tips [r] away. */
private fun DrawScope.drawSparkStar(color: Color, c: Offset, r: Float) {
    val k = r * 0.16f
    drawPath(Path().apply {
        moveTo(c.x, c.y - r)
        quadraticTo(c.x + k, c.y - k, c.x + r, c.y)
        quadraticTo(c.x + k, c.y + k, c.x, c.y + r)
        quadraticTo(c.x - k, c.y + k, c.x - r, c.y)
        quadraticTo(c.x - k, c.y - k, c.x, c.y - r)
        close()
    }, color)
}
