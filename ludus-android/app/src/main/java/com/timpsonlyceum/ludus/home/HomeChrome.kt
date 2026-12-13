package com.timpsonlyceum.ludus.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.Heavy
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusImage
import com.timpsonlyceum.ludus.core.LudusImages
import com.timpsonlyceum.ludus.core.LudusWorld
import com.timpsonlyceum.ludus.core.Symbol
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.easeInOut
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.luCinzel
import com.timpsonlyceum.ludus.core.luGaramond
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.tracking
import kotlinx.coroutines.delay
import kotlin.math.min
import kotlin.math.roundToInt

// MARK: - The home map's chrome: seals, scroll rods, the name plate, the arrival card, the traveler
// (HomeView.swift / MapTravel.swift). Every piece is a baked image (@3x); only the text is live.

/** The asset catalog's scale for the baked chrome (every chrome PNG is the @3x rendition). */
internal const val chromeScale = 3f

/**
 * `Image(name).resizable(capInsets:)`: draws [img] into [dst] (px) keeping its caps unstretched.
 * Caps are in points ([density] px each on screen, [scale] px each in the image).
 */
internal fun DrawScope.drawCapped(img: ImageBitmap, dst: Rect, l: Float, t: Float, r: Float, b: Float,
                                  scale: Float = chromeScale, alpha: Float = 1f) {
    val iw = img.width.toFloat(); val ih = img.height.toFloat()
    val sx = floatArrayOf(0f, l * scale, iw - r * scale, iw)
    val sy = floatArrayOf(0f, t * scale, ih - b * scale, ih)
    val dx = floatArrayOf(dst.left, dst.left + l * density, dst.right - r * density, dst.right)
    val dy = floatArrayOf(dst.top, dst.top + t * density, dst.bottom - b * density, dst.bottom)
    for (i in 0..2) for (j in 0..2) {
        val sw = (sx[i + 1] - sx[i]).roundToInt(); val sh = (sy[j + 1] - sy[j]).roundToInt()
        val x0 = dx[i].roundToInt(); val x1 = dx[i + 1].roundToInt()
        val y0 = dy[j].roundToInt(); val y1 = dy[j + 1].roundToInt()
        if (sw <= 0 || sh <= 0 || x1 <= x0 || y1 <= y0) continue
        drawImage(img, IntOffset(sx[i].roundToInt(), sy[j].roundToInt()), IntSize(sw, sh),
            IntOffset(x0, y0), IntSize(x1 - x0, y1 - y0), alpha = alpha, filterQuality = FilterQuality.High)
    }
}

/** A baked image stretched to [dst] (px). */
internal fun DrawScope.drawChrome(name: String, dst: Rect, alpha: Float = 1f) {
    val img = LudusImages.bitmap(name) ?: return
    drawImage(img, IntOffset.Zero, IntSize(img.width, img.height),
        IntOffset(dst.left.roundToInt(), dst.top.roundToInt()),
        IntSize(dst.width.roundToInt(), dst.height.roundToInt()), alpha = alpha, filterQuality = FilterQuality.High)
}

/**
 * `PlaqueButtonStyle`: a baked plaque button — dips (0.97) and darkens a touch (brightness −0.08)
 * while pressed.
 */
internal fun Modifier.plaqueButton(label: String? = null, enabled: Boolean = true, tag: String? = null, onClick: () -> Unit): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val p by animateFloatAsState(if (pressed) 1f else 0f, easeOut(0.1), label = "plaque")
    this
        .then(if (tag != null) Modifier.testTag(tag) else Modifier)
        .graphicsLayer {
            val k = 1f - 0.03f * p
            scaleX = k; scaleY = k
            // Offscreen (for the SrcAtop darkening) clips to the button's bounds, so only while
            // pressed: at rest an overlay may hang outside it (the album hint over the coin corner).
            compositingStrategy = if (p > 0f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
        }
        .drawWithContent {
            drawContent()
            if (p > 0f) drawRect(Color.Black.opacity(0.08f * p), blendMode = BlendMode.SrcAtop)
        }
        .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier)
        .clickable(src, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
}

/** A text with a light (or dark) copy just under it: the scrolls' engraved lettering. */
@Composable
internal fun EngravedText(text: String, style: TextStyle, color: Color, under: Color, dy: Float,
                          modifier: Modifier = Modifier, maxLines: Int = 1, minimumScaleFactor: Float = 1f,
                          align: TextAlign = TextAlign.Start) {
    Box(modifier) {
        LuText(text, style, under, Modifier.graphicsLayer { translationY = dy * density }, maxLines = maxLines,
            minimumScaleFactor = minimumScaleFactor, align = align)
        LuText(text, style, color, maxLines = maxLines, minimumScaleFactor = minimumScaleFactor, align = align)
    }
}

// MARK: - A landmark seal: wax body + progress ring (+ selection halo), all baked

@Composable
fun SealStack(key: String, progress: SealProgress, modifier: Modifier = Modifier, halo: Boolean = false, shadow: Boolean = false) {
    val ring = progress.ringAsset
    Box(modifier.drawBehind {
        val r = Rect(Offset.Zero, size)
        if (shadow) {
            // `.shadow(color: .black.opacity(0.25), radius: 3, y: 2)`: the seal's own silhouette, dropped
            val sh = r.translate(0f, 2 * density)
            val f = androidx.compose.ui.graphics.ColorFilter.tint(Color.Black)
            for ((dx, dy) in listOf(0f to 0f, 1f to 0f, -1f to 0f, 0f to 1f, 0f to -1f)) {
                val q = sh.translate(dx * 1.5f * density, dy * 1.5f * density)
                ring?.let { n -> LudusImages.bitmap(n)?.let { drawImage(it, IntOffset.Zero, IntSize(it.width, it.height),
                    IntOffset(q.left.roundToInt(), q.top.roundToInt()), IntSize(q.width.roundToInt(), q.height.roundToInt()), alpha = 0.06f, colorFilter = f) } }
                LudusImages.bitmap("Seal$key")?.let { drawImage(it, IntOffset.Zero, IntSize(it.width, it.height),
                    IntOffset(q.left.roundToInt(), q.top.roundToInt()), IntSize(q.width.roundToInt(), q.height.roundToInt()), alpha = 0.06f, colorFilter = f) }
            }
        }
        if (halo) drawChrome("SealHalo", r)
        if (ring != null) drawChrome(ring, r)
        drawChrome("Seal$key", r)
    })
}

// MARK: - Scroll rods: a wooden roller whose finials + cord wraps stay put as it stretches

/** Draws a rod (`asset`, diameter [d] pt) centred on ([cx], [cy]) px, [shaft] px long between its
 *  ends: the image is (shaft + 2d) × 1.6d, its 2d-wide ends never stretched. */
internal fun DrawScope.drawScrollRod(asset: String, d: Float, cx: Float, cy: Float, shaft: Float) {
    val img = LudusImages.bitmap(asset) ?: return
    val w = shaft + 2 * d * density
    val h = 1.6f * d * density
    drawCapped(img, Rect(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2), 2 * d, 0f, 2 * d, 0f)
}

// MARK: - The name scroll that hangs under the selected seal

/**
 * The plate's [open] (0 = rolled into its rod (hidden), 1 = hanging open). Laid out at its own size:
 * text + 20 each side, 40 × open tall, plus half a rod above and below.
 */
@Composable
internal fun NamePlate(name: String, subject: String, wax: Int, open: () -> Float, modifier: Modifier = Modifier) {
    val rodH = Chrome.plateRod * 1.6f
    Box(modifier
        .graphicsLayer { alpha = if (open() > 0.01f) 1f else 0f }
        .padding(vertical = (rodH / 2).dp)) {
        Box(Modifier
            .layout { m, c ->
                val p = m.measure(c)
                val hh = (p.height * open().coerceIn(0f, 1f)).roundToInt()
                layout(p.width, hh) { p.place(0, 0) }
            }
            .clipToBounds()) {
            Column(
                Modifier
                    .drawBehind {
                        LudusImages.bitmap("PlateParchment")?.let { drawCapped(it, Rect(Offset.Zero, size), 12f, 0f, 12f, 0f) }
                    }
                    .height(Chrome.plateH.dp)
                    .padding(horizontal = 20.dp)
                    .padding(top = 1.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                LuText(name.uppercase(), luCinzel(11f).tracking(0.5f), Prov.ink, maxLines = 1)
                LuText(subject, luGaramond(11.5f, semibold = true), waxInk(wax, 25.0), maxLines = 1)
            }
        }
        // Text rides the top rod; the bottom rod drops to unroll (the frame grows downward).
        Spacer(Modifier
            .matchParentSize()
            .drawBehind {
                val d = Chrome.plateRod
                drawScrollRod("PlateRod", d, size.width / 2, 0f, size.width)
                drawScrollRod("PlateRod", d, size.width / 2, size.height, size.width)
            })
    }
}

// MARK: - The arrival card: a scroll docked on the bar's tab

internal object DestinationCardMetrics {
    val rodH: Float = Chrome.cardRod * 1.6f
}

/**
 * The arrival card, [width] wide (the parchment; the rods' finials reach ~13 pt further), [open]
 * (0 = furled: rods together, 1 = unrolled). Height = cardH × open + cardRod + rodH.
 */
@Composable
internal fun DestinationCard(
    landmark: Landmark, world: LudusWorld, progress: SealProgress, width: Float,
    open: () -> Float, onPlay: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier,
) {
    val rodH = DestinationCardMetrics.rodH
    Box(modifier
        .width(width.dp)
        .layout { m, c ->
            val vis = Chrome.cardH * open().coerceIn(0f, 1f)
            val h = ((vis + Chrome.cardRod + rodH) * density).roundToInt()
            val p = m.measure(c.copy(minHeight = h, maxHeight = h))
            layout(p.width, h) { p.place(0, 0) }
        }) {
        // The shadow, the sheet (clipped to what's unrolled, content riding the top rod), the rods.
        Spacer(Modifier.matchParentSize().drawBehind {
            val vis = Chrome.cardH * open().coerceIn(0f, 1f)
            val k = density
            val top = rodH / 2
            LudusImages.bitmap("CardShadow")?.let {
                drawCapped(it, Rect(-16 * k, (top - 16 + 6) * k, (width + 16) * k, (top + vis + Chrome.cardRod + 16 + 6) * k),
                    40f, 40f, 40f, 40f)
            }
        })
        Box(Modifier
            .padding(top = (rodH / 2 + Chrome.cardRod / 2).dp)
            .layout { m, c ->
                val vis = Chrome.cardH * open().coerceIn(0f, 1f)
                val h = (vis * density).roundToInt()
                val p = m.measure(c.copy(minHeight = 0, maxHeight = (Chrome.cardH * density).roundToInt()))
                layout(p.width, h) { p.place(0, 0) }
            }
            .clipToBounds()) {
            CardSheet(landmark, world, progress, width, onPlay, onClose)
            // curl shade where the sheet meets the bottom rod
            Spacer(Modifier.matchParentSize().drawBehind {
                val hh = min(6f * density, size.height)
                drawRect(Brush.verticalGradient(listOf(colorHex(0x3c230a).opacity(0f), colorHex(0x3c230a).opacity(0.43f)),
                    startY = size.height - hh, endY = size.height), Offset(0f, size.height - hh), Size(size.width, hh))
            })
        }
        Spacer(Modifier.matchParentSize().drawBehind {
            val vis = Chrome.cardH * open().coerceIn(0f, 1f)
            val k = density
            drawScrollRod("CardRod", Chrome.cardRod, size.width / 2, rodH / 2 * k, size.width)
            drawScrollRod("CardRod", Chrome.cardRod, size.width / 2, (rodH / 2 + vis + Chrome.cardRod) * k, size.width)
        })
    }
}

@Composable
private fun CardSheet(landmark: Landmark, world: LudusWorld, progress: SealProgress, width: Float,
                      onPlay: () -> Unit, onClose: () -> Unit) {
    val colX = 104f
    val colW = width - colX - 40                          // clear of the close button
    val k = width / Chrome.cardW
    val n = progress.n
    val done = min(progress.done, progress.n)
    Box(Modifier
        .wrapContentHeight(Alignment.Top, unbounded = true)
        .size(width.dp, Chrome.cardH.dp)
        .drawBehind { drawChrome("CardParchment", Rect(Offset.Zero, size)) }) {
        // the selected seal, larger, with its ring — the same object as on the map
        SealStack(landmark.key, progress, Modifier.position(52f, 47f).size((Chrome.sealBox * Chrome.cardSeal).dp))
        Box(Modifier.position(colX + colW / 2, 24f).width(colW.dp)) {
            LuText(world.subject.uppercase(), luCinzel(10f, bold = true).tracking(1.6f), waxInk(landmark.wax, 35.0), maxLines = 1)
        }
        Box(Modifier.position(colX + colW / 2, 46f).width(colW.dp)) {
            EngravedText(landmark.name.uppercase(), luCinzel(22f).tracking(0.6f), Prov.ink, colorHex(0xfff5dc).opacity(0.55f), 0.7f,
                minimumScaleFactor = 0.68f)
        }
        Box(Modifier.position(colX + colW / 2, 70f).width(colW.dp)) {
            LuText(if (done == 0) "$n game${if (n == 1) "" else "s"} to win" else "$done of $n game${if (n == 1) "" else "s"} won",
                luGaramond(14f), Prov.ink.opacity(0.62f), maxLines = 1)
        }
        Box(Modifier.position(width - 22, 22f).size(44.dp).plaqueTap("Close", tag = "card.close", onClick = onClose),
            contentAlignment = Alignment.Center) {
            Box(Modifier.size(26.dp).drawBehind {
                drawCircle(colorHex(0x78501e).opacity(0.10f))
                val w = 0.8f * density
                drawCircle(colorHex(0xc99a3a).opacity(0.45f), radius = size.minDimension / 2 - w / 2, style = Stroke(w))
            }, contentAlignment = Alignment.Center) {
                Symbol("xmark", 10f, Prov.ink.opacity(0.55f), weight = Heavy)
            }
        }
        // inked rule with a crimson lozenge between the header and PLAY
        InkedRule(width - 52, 16f, 0.7f, Prov.rule.opacity(0.8f), 4.8f, colorHex(0x9e2b25), Modifier.position(width / 2, 92f))
        Box(Modifier
            .position(width / 2, 94 + Chrome.play.height * k / 2)
            .size((Chrome.play.width * k).dp, (Chrome.play.height * k).dp)
            .plaqueButton("Play", tag = "card.play", onClick = onPlay)
            .drawBehind { drawChrome("PlayPlaque", Rect(Offset.Zero, size)) })
    }
}

/** A plain button (`.buttonStyle(.plain)`) with an id. */
internal fun Modifier.plaqueTap(label: String, tag: String? = null, onClick: () -> Unit): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    this
        .then(if (tag != null) Modifier.testTag(tag) else Modifier)
        .semantics { contentDescription = label }
        .clickable(src, indication = null, role = Role.Button, onClick = onClick)
}

/** Two hairlines with a lozenge between them (`HStack(spacing:) { Rect; Rect }.overlay(lozenge)`). */
@Composable
internal fun InkedRule(width: Float, gap: Float, line: Float, color: Color, lozenge: Float, lozengeColor: Color,
                       modifier: Modifier = Modifier) {
    Spacer(modifier.size(width.dp, maxOf(line, lozenge * 1.42f).dp).drawBehind {
        val k = density
        val cy = size.height / 2
        val half = (size.width - gap * k) / 2
        drawRect(color, Offset(0f, cy - line * k / 2), Size(half, line * k))
        drawRect(color, Offset(size.width - half, cy - line * k / 2), Size(half, line * k))
        rotate(45f, Offset(size.width / 2, cy)) {
            drawRect(lozengeColor, Offset(size.width / 2 - lozenge * k / 2, cy - lozenge * k / 2), Size(lozenge * k, lozenge * k))
        }
    })
}

// MARK: - The traveler

/**
 * The child: a crimson standard (signum) planted on the road, one gilt honour disc per rank above
 * Tiro (Consul's is wreathed). Baked art (Standard0…3); it sways about its foot while walking.
 * Never mirrored (the "L" on the cloth would read backwards).
 */
internal object Traveler {
    val size = Size(42f * 0.92f, 62f * 0.92f)
    const val foot = 58f / 62f                       // road-contact point, as a fraction of the height
    /** The offset that puts the foot (not the center) on the road point. */
    val centerToFoot: Float = -(foot - 0.5f) * size.height
}

/** The standard, centred in its box; [walking] sways it ±4° about its foot (0.3 s each way). */
@Composable
internal fun TravelerView(walking: Boolean, rank: Int, modifier: Modifier = Modifier) {
    val sway = remember { Animatable(0f) }      // 0 = −4° (or upright when still), 1 = +4°, lifted 1.5
    val on = remember { Animatable(0f) }        // how much of the sway applies (walking)
    LaunchedEffect(walking) {
        if (walking) {
            on.animateTo(1f, easeOut(0.15))
            while (true) {
                sway.animateTo(1f, easeInOut(0.3))
                sway.animateTo(0f, easeInOut(0.3))
            }
        } else {
            on.animateTo(0f, easeOut(0.15))
            sway.snapTo(0f)
        }
    }
    Box(modifier
        .size(Traveler.size.width.dp, Traveler.size.height.dp)
        .graphicsLayer {
            val u = sway.value
            rotationZ = on.value * (-4f + 8f * u)
            translationY = on.value * (-1.5f * u) * density
            transformOrigin = TransformOrigin(0.5f, Traveler.foot)
        }) {
        LudusImage("Standard${rank.coerceIn(0, 3)}", Modifier.matchParentSize())
    }
}
