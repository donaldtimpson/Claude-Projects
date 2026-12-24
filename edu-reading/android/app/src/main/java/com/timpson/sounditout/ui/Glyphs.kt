package com.timpson.sounditout.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The few iOS glyphs whose shape the child learns to recognise (the ear that means
 * "listen for the sounds", the waveform that means "hear the sound", the speaker on a
 * picture card, the pointing hand that replays a tracing demo), drawn here so Android
 * shows the same pictures rather than Material's look-alikes (Hearing, GraphicEq,
 * VolumeUp, TouchApp are all visibly different drawings).
 *
 * Each glyph is laid out in the box iOS gives that symbol at a 200 pt font, so
 * [Glyph] at `pointSize` takes the same room the iOS image does at that font size.
 * Ops run in order inside one layer: fills and strokes in the tint, `clear` ops
 * knock the shape out so the ground shows through, as on iOS.
 */
class Glyph internal constructor(val width: Float, val height: Float, internal val ops: List<GlyphOp>)

internal class GlyphOp(val d: String, val stroke: Float = 0f, val clear: Boolean = false) {
    val path: Path by lazy { PathParser().parsePathString(d).toPath() }
}

private fun fill(d: String) = GlyphOp(d)
private fun line(d: String, w: Float) = GlyphOp(d, stroke = w)
private fun cut(d: String, w: Float) = GlyphOp(d, stroke = w, clear = true)

object Glyphs {
    /** A speaker and two waves (Rhyme Time's word card, Little Books' question). */
    val speakerWave2 = Glyph(
        295f, 212f, listOf(
            fill("M47,64 L76,64 L139,21 Q152,12 152,30 L152,182 Q152,200 139,191 L76,148 L47,148 Q31,148 31,132 L31,80 Q31,64 47,64 Z"),
            line("M193.3,69.2 A68.5,68.5 0 0 1 193.3,142.8", 20f),
            line("M234.1,42.8 A120.2,120.2 0 0 1 234.1,169.2", 20f),
        ),
    )

    /** An ear (Sound Hunt: listen for the sounds). */
    val ear = Glyph(
        198f, 249f, listOf(
            fill("M25,95 C25,50 55,18 102,18 C150,18 181,52 181,98 C181,129 167,145 153,159 C139,173 129,183 119,204 C109,223 90,232 68,232 C42,232 25,214 25,188 Z"),
            cut("M62,143 L62,95 A42,40 0 0 1 146,95", 16f),
            cut("M62,109 L97,109 A21,21 0 0 1 114,142 L95,161", 16f),
        ),
    )

    /** Six bars (First Sound and Letter Sounds: hear the sound). */
    val waveform = Glyph(
        240f, 247f, listOf(
            line("M34,105 L34,142", 18.5f),
            line("M68.5,64 L68.5,184", 18.5f),
            line("M102.5,27 L102.5,221", 18.5f),
            line("M137,77 L137,171", 18.5f),
            line("M171,48 L171,199", 18.5f),
            line("M205,96 L205,152", 18.5f),
        ),
    )

    /** A house with a chimney (the end of a session: go home). */
    val house = Glyph(
        293f, 248f, listOf(
            fill("M209,38 L231,38 Q237,38 237,44 L237,100 L205,100 L205,44 Q205,38 209,38 Z"),
            cut("M38,120 L146,26 L255,120", 36f),
            line("M38,120 L146,26 L255,120", 25f),
            fill("M58,135 L140,65 Q146,60 152,65 L234,135 L234,214 Q234,232 216,232 L76,232 Q58,232 58,214 Z"),
            GlyphOp("M128,146 L165,146 Q173,146 173,154 L173,210 L120,210 L120,154 Q120,146 128,146 Z", clear = true),
        ),
    )

    /** A hand pointing up and left (Trace: show me again). */
    val handPoint = Glyph(
        210f, 232f, listOf(
            fill("M62,160 L82,84 C84,66 106,62 111,77 C117,62 136,62 141,76 C146,64 166,62 174,80 C182,100 191,122 191,150 C191,185 160,208 125,208 C98,208 78,196 58,178 Z"),
            cut("M44,30 L71.2,104", 34f),
            cut("M31,122 L41.5,136", 34f),
            cut("M110,78 L113,93", 5f),
            cut("M144,77 L148,85", 5f),
            line("M44,30 L83,136", 25f),
            line("M31,122 L73,178", 25f),
        ),
    )
}

internal fun DrawScope.drawGlyph(g: Glyph, tint: Color) {
    val k = minOf(size.width / g.width, size.height / g.height)
    drawIntoCanvas { c ->
        c.saveLayer(Rect(0f, 0f, size.width, size.height), Paint())
        translate((size.width - g.width * k) / 2, (size.height - g.height * k) / 2) {
            scale(k, k, pivot = androidx.compose.ui.geometry.Offset.Zero) {
                for (op in g.ops) {
                    val style = if (op.stroke > 0f) Stroke(op.stroke, cap = StrokeCap.Round, join = StrokeJoin.Round) else Fill
                    if (op.clear) drawPath(op.path, Color.Black, style = style, blendMode = BlendMode.Clear)
                    else drawPath(op.path, tint, style = style)
                }
            }
        }
        c.restore()
    }
}

/** The glyph at an iOS font size: `Image(systemName:).font(.system(size: pointSize))`. */
@Composable
fun GlyphIcon(g: Glyph, tint: Color, pointSize: Float, modifier: Modifier = Modifier) {
    val w: Dp = (g.width / 200f * pointSize).dp
    val h: Dp = (g.height / 200f * pointSize).dp
    Canvas(modifier.size(w, h)) { drawGlyph(g, tint) }
}

/** SF `speaker.wave.2.circle.fill`: a filled disc with the speaker knocked out of it. */
@Composable
fun SpeakerCircleGlyph(diameter: Dp, tint: Color, modifier: Modifier = Modifier) {
    val g = remember { Glyphs.speakerWave2 }
    Canvas(modifier.size(diameter)) {
        // The inner speaker is 114 x 88 of the 205 disc, a little right of centre.
        val box = size.minDimension
        drawIntoCanvas { c ->
            c.saveLayer(Rect(0f, 0f, size.width, size.height), Paint())
            drawCircle(tint)
            val k = box / 205f * 0.49f
            translate(box / 205f * 27.8f, box / 205f * 49.7f) {
                scale(k, k, pivot = androidx.compose.ui.geometry.Offset.Zero) {
                    for (op in g.ops) {
                        val style = if (op.stroke > 0f) Stroke(op.stroke, cap = StrokeCap.Round, join = StrokeJoin.Round) else Fill
                        drawPath(op.path, Color.Black, style = style, blendMode = BlendMode.Clear)
                    }
                }
            }
            c.restore()
        }
    }
}
