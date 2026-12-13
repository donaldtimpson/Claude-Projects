package com.timpsonlyceum.ludus.villa

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposePath
import com.timpsonlyceum.ludus.core.AmbientTrack
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.ToneEvent
import com.timpsonlyceum.ludus.core.ToneSynth
import com.timpsonlyceum.ludus.core.ToneVoice
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

// MARK: - Wing: the Music Room (WingOdeum.swift; see VillaEstate.kt)
//
// A little odeum: a stage-front of marble columns and black panels with the royal door and its red
// curtain in the middle, a plank stage with a niched marble front (pulpitum), and a cream mosaic
// floor with a Greek-key band and a great round emblem. The household band's instruments hang on the
// wall or stand about, and tapping one plays a short note on the Theatre's synth (silent when the
// sound switch is off). Drawings use the unit-square kit in WingCountingArt.kt.

val odeumItems: List<VillaItem> = listOf(
    VillaItem("ode_cymbals", "Cymbals", VillaCategory.garden, VillaPrice.denarii(45), "Little bronze cymbals clashed in parades.", "odeum"),
    VillaItem("ode_pipes", "Pan Pipes", VillaCategory.garden, VillaPrice.denarii(50), "Reeds of different lengths: short ones sing high.", "odeum"),
    VillaItem("ode_drum", "Tympanum", VillaCategory.garden, VillaPrice.denarii(60), "A Roman hand drum, beaten with the palm.", "odeum"),
    VillaItem("ode_aulos", "Double Pipes", VillaCategory.garden, VillaPrice.denarii(75), "Romans called them the tibia: two pipes played at once.", "odeum"),
    VillaItem("ode_lyre", "Lyre", VillaCategory.garden, VillaPrice.denarii(90), "Strings over a tortoise-shell sound box.", "odeum"),
    VillaItem("ode_masks", "Theatre Masks", VillaCategory.garden, VillaPrice.denarii(105), "Actors wore masks: smiling for comedy, sad for tragedy.", "odeum"),
    VillaItem("ode_cornu", "Cornu", VillaCategory.garden, VillaPrice.denarii(135), "A great G-shaped bronze horn that signalled the legions.", "odeum"),
    VillaItem("ode_organ", "Water Organ", VillaCategory.garden, VillaPrice.denarii(300), "The hydraulis: water in its tank kept the air pressure steady for the pipes.", "odeum"),
)

private class OdeSpot(val x: Float, val y: Float, val size: Float)

/** Where each thing stands (feet at canvas fractions; wall pieces hang with their feet on the wall). */
private val odeumSpots: Map<String, OdeSpot> = mapOf(
    "ode_masks" to OdeSpot(0.165f, 0.49f, 0.3f),
    "ode_pipes" to OdeSpot(0.5f, 0.3f, 0.21f),
    "ode_cornu" to OdeSpot(0.8f, 0.48f, 0.29f),
    "ode_organ" to OdeSpot(0.5f, 0.69f, 0.47f),
    "ode_aulos" to OdeSpot(0.165f, 0.695f, 0.27f),
    "ode_cymbals" to OdeSpot(0.84f, 0.69f, 0.2f),
    "ode_drum" to OdeSpot(0.15f, 0.975f, 0.28f),
    "ode_lyre" to OdeSpot(0.83f, 0.96f, 0.33f),
)

private val odeumThumbBox: Map<String, Rect> = mapOf(
    "ode_cymbals" to xywh(0.04f, 0.34f, 0.92f, 0.64f),
    "ode_pipes" to xywh(0.12f, 0.0f, 0.76f, 1.0f),
    "ode_drum" to xywh(0.0f, 0.08f, 1.0f, 0.92f),
    "ode_aulos" to xywh(0.04f, 0.36f, 0.94f, 0.64f),
    "ode_lyre" to xywh(0.1f, 0.08f, 0.8f, 0.92f),
    "ode_masks" to xywh(0.15f, 0.0f, 0.7f, 0.96f),
    "ode_cornu" to xywh(0.1f, 0.0f, 0.88f, 0.92f),
    "ode_organ" to xywh(0.02f, 0.06f, 0.96f, 0.94f),
)

// MARK: The room

@Composable
internal fun OdeumRoom(s: WingState) {
    val synth = remember { booleanArrayOf(false) }        // `@State synthOn` (no redraw needed)
    DisposableEffect(Unit) {
        onDispose { if (synth[0]) { ToneSynth.shared.stop(); synth[0] = false } }
    }
    WingRoom(floor = hex(0xe8d8b4)) { w, h ->
        val order = odeumItems.filter { s.has(it.id) }.sortedBy { odeumSpots[it.id]?.y ?: 0f }
        val things = order.mapNotNull { item ->
            odeumSpots[item.id]?.let { p ->
                val playing = s.lift(item.id) > 1f
                // a tapped drum or lyre plays (a clock only while it does)
                WingPlaced(item.id, p.x, p.y, p.size, z = p.y, moving = playing && item.id in listOf("ode_drum", "ode_lyre")) { sz ->
                    odeumArt(item.id, Rect(0f, 0f, sz.width, sz.height), t, playing)
                }
            }
        }
        WingStage(s, w, h, things, onTap = { id -> s.onTap(id); odeumSound(id, synth) }) {
            WingCanvas(Modifier.fillMaxSize()) {
                odeumBackdrop(w, h)
                odeumCurtain(w, h)
                odeumEmblem(ctr(w * 0.5f, h * 0.905f, w * 0.5f, w * 0.5f))
            }
        }
    }
}

/** A short phrase on the Theatre's synth for each instrument (nothing when the sound is off). */
private fun odeumSound(id: String, synth: BooleanArray) {
    if (Sfx.muted) return
    val ts = ToneSynth.shared
    if (!synth[0]) { ts.start(); synth[0] = true }
    fun run(notes: List<Int>, gap: Double, vel: Float = 0.55f, dur: Double = 0.4, voice: ToneVoice = ToneVoice.piano): List<ToneEvent> =
        notes.mapIndexed { i, m -> ToneEvent(at = i * gap, midi = m, vel = vel, dur = dur, voice = voice) }
    when (id) {
        "ode_lyre" -> ts.chord(listOf(55, 60, 64, 67, 72), vel = 0.5f, dur = 1.4, roll = 0.05)
        "ode_pipes" -> ts.play(run(listOf(74, 76, 79, 81, 84), gap = 0.09, vel = 0.45f, dur = 0.3, voice = ToneVoice.chime))
        "ode_drum" -> ts.play(run(listOf(45, 45, 50), gap = 0.18, vel = 0.8f, dur = 0.25, voice = ToneVoice.tom))
        "ode_cymbals" -> ts.play(listOf(ToneEvent(midi = 96, vel = 0.45f, dur = 0.7, voice = ToneVoice.chime), ToneEvent(midi = 101, vel = 0.35f, dur = 0.7, voice = ToneVoice.chime)))
        "ode_aulos" -> ts.play(run(listOf(69, 71, 72, 71, 69), gap = 0.14, vel = 0.45f, dur = 0.18) + listOf(ToneEvent(midi = 57, vel = 0.35f, dur = 0.75)))
        "ode_cornu" -> ts.play(run(listOf(43, 50, 55), gap = 0.2, vel = 0.65f, dur = 0.35))
        "ode_organ" -> ts.chord(listOf(48, 55, 60, 64, 67), vel = 0.5f, dur = 1.8)
        else -> {}         // the masks are quiet
    }
}

@Composable
fun OdeumThumb(id: String, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.clipToBounds()) {
        WingCanvas(Modifier.fillMaxSize()) { sz ->
            coThumb(odeumThumbBox[id] ?: Rect(0f, 0f, 1f, 1f), sz.width, sz.height) { s ->
                odeumArt(id, Rect(0f, 0f, s, s), 0.0, false)
            }
        }
    }
}

private fun WD.odeumArt(id: String, r: Rect, t: Double, playing: Boolean) {
    when (id) {
        "ode_cymbals" -> odeCymbals(r, playing)
        "ode_pipes" -> odePanPipes(r)
        "ode_drum" -> odeTympanum(r, t, playing)
        "ode_aulos" -> odeAulosTable(r)
        "ode_lyre" -> odeLyre(r, t, playing)
        "ode_masks" -> odeMasks(r)
        "ode_cornu" -> odeCornu(r)
        "ode_organ" -> odeWaterOrgan(r)
    }
}

// MARK: The room itself
//
// The back wall is a little stage-front (scaenae frons): marble columns under a gilded entablature,
// black panels between them, and in the middle the royal door with its red curtain. A plank stage
// with a niched marble front runs along it, and the floor is a cream mosaic with a Greek-key band,
// a field of black crosslets and a great round emblem. (Shapes drawn straight in canvas points,
// spilling past the canvas to fill wide frames; gradients span the canvas `w × h`, as Swift's
// `OCanvas` shapes framed `w × h`.)

private val odeumColumns = listOf(-0.26f, 0.02f, 0.30f, 0.70f, 0.98f, 1.26f)

private fun WD.odeumBackdrop(w: Float, h: Float) {
    val ink = hex(0x2b2220)
    val all = Rect(0f, 0f, w, h)
    // red wall
    fill(rectP(xywh(-w, -h, w * 3, h * 1.62f)), lg(hex(0x9c3222), hex(0x7a2218)), all)
    // black panels in the side bays, framed in gold
    val panels = Path()
    val frames = Path()
    for (i in 0 until odeumColumns.size - 1) {
        if (odeumColumns[i] == 0.30f) continue
        val x0 = odeumColumns[i] + 0.045f
        val x1 = odeumColumns[i + 1] - 0.045f
        panels.addRect(xywh(x0 * w, h * 0.13f, (x1 - x0) * w, h * 0.44f))
        val f0 = odeumColumns[i] + 0.06f
        val f1 = odeumColumns[i + 1] - 0.06f
        frames.addRect(xywh(f0 * w, h * 0.145f, (f1 - f0) * w, h * 0.41f))
    }
    fill(panels, hex(0x221a17))
    stroke(frames, Fr.gold.copy(alpha = 0.8f), max(1f, w * 0.004f))
    // the royal door: marble surround, dark opening
    fill(Path().apply {
        addRect(xywh(w * 0.355f, h * 0.3f, w * 0.29f, h * 0.32f))
        addOval(xywh(w * 0.355f, h * 0.3f - w * 0.145f, w * 0.29f, w * 0.29f))
    }, hlg(Fr.marble, Fr.marbleShade), all)
    fill(Path().apply {
        addRect(xywh(w * 0.38f, h * 0.3f, w * 0.24f, h * 0.32f))
        addOval(xywh(w * 0.38f, h * 0.3f - w * 0.12f, w * 0.24f, w * 0.24f))
    }, hex(0x1d1310))
    fill(Path().apply {       // keystone
        moveTo(w * 0.48f, h * 0.3f - w * 0.148f); lineTo(w * 0.52f, h * 0.3f - w * 0.148f)
        lineTo(w * 0.512f, h * 0.3f - w * 0.115f); lineTo(w * 0.488f, h * 0.3f - w * 0.115f); close()
    }, Fr.gold)
    // columns: fluted marble shafts, gilded capitals and bases
    fill(Path().apply { for (c in odeumColumns) addRect(xywh((c - 0.026f) * w, h * 0.11f, w * 0.052f, h * 0.49f)) }, Fr.marble)
    fill(Path().apply {
        for (c in odeumColumns) {
            addRect(xywh((c + 0.01f) * w, h * 0.11f, w * 0.016f, h * 0.49f))
            for (k in listOf(-0.014f, 0.0f)) addRect(xywh((c + k) * w, h * 0.12f, max(0.6f, w * 0.0025f), h * 0.47f))
        }
    }, Fr.marbleShade)
    fill(Path().apply {
        for (c in odeumColumns) {
            addRect(xywh((c - 0.038f) * w, h * 0.088f, w * 0.076f, h * 0.026f))
            addOval(xywh((c - 0.046f) * w, h * 0.096f, w * 0.02f, w * 0.02f))
            addOval(xywh((c + 0.026f) * w, h * 0.096f, w * 0.02f, w * 0.02f))
            addRect(xywh((c - 0.036f) * w, h * 0.595f, w * 0.072f, h * 0.025f))
        }
    }, lg(COC.bronzeLt, Fr.gold), all)
    // entablature, dentils and a frieze of gold rosettes
    fill(rectP(xywh(-w, h * 0.06f, w * 3, h * 0.03f)), Fr.marble)
    fill(rectP(xywh(-w, -h, w * 3, h * 1.06f)), lg(hex(0x5e1a12), hex(0x7a2218)), all)
    fill(Path().apply {
        addRect(xywh(-w, h * 0.05f, w * 3, h * 0.012f))
        var x = -w
        while (x < 2 * w) { addRect(xywh(x, h * 0.062f, w * 0.012f, h * 0.012f)); x += w * 0.024f }
    }, Fr.marbleShade)
    fill(Path().apply {
        var x = -w + w * 0.04f
        while (x < 2 * w) { addOval(xywh(x - w * 0.01f, h * 0.02f, w * 0.02f, w * 0.02f)); x += w * 0.08f }
    }, Fr.gold)
    // laurel garlands swagged between the columns
    fill(Path().apply {
        for (i in 0 until odeumColumns.size - 1) {
            val a = odeumColumns[i] * w
            val b = odeumColumns[i + 1] * w
            val q = Path()
            q.moveTo(a + w * 0.03f, h * 0.11f)
            q.quadTo(Offset(b - w * 0.03f, h * 0.11f), Offset((a + b) / 2, h * 0.19f))
            addPath(dashedStroke(q, w * 0.014f, floatArrayOf(w * 0.012f, w * 0.006f)))
        }
    }, Fr.leaf)
    // the stage: plank floor, then the niched marble front
    fill(rectP(xywh(-w, h * 0.62f, w * 3, h * 0.08f)), lg(hex(0x8a5a31), hex(0xa9773f)), all)
    fill(Path().apply {
        for (y in listOf(0.64f, 0.663f, 0.69f)) addRect(xywh(-w, h * y, w * 3, max(0.6f, h * 0.0025f)))
        addRect(xywh(-w, h * 0.62f, w * 3, h * 0.006f))
    }, Color.Black.copy(alpha = 0.2f))
    fill(rectP(xywh(-w, h * 0.7f, w * 3, h * 0.065f)), lg(Fr.marble, hex(0xe0d5bd)), all)
    fill(Path().apply {
        addRect(xywh(-w, h * 0.7f, w * 3, h * 0.007f))
        val top = h * 0.716f
        val bottom = h * 0.756f
        val nw = w * 0.036f
        var x = -w + w * 0.02f
        var i = 0
        while (x < 2 * w) {
            if (i % 2 == 0) {
                moveTo(x, bottom); lineTo(x, top + nw / 2)
                arc(Offset(x + nw / 2, top + nw / 2), nw / 2, 180f, 0f, clockwise = false)
                lineTo(x + nw, bottom); close()
            } else {
                addRect(xywh(x, top + h * 0.006f, nw * 1.5f, bottom - top - h * 0.006f))
            }
            x += w * 0.08f; i += 1
        }
    }, hex(0xc2b598))
    fill(rectP(xywh(-w, h * 0.765f, w * 3, max(1f, h * 0.006f))), Color.Black.copy(alpha = 0.22f))
    // floor mosaic: Greek-key band, then a field of black crosslets
    fill(Path().apply {
        addRect(xywh(-w, h * 0.778f, w * 3, h * 0.006f))
        addRect(xywh(-w, h * 0.836f, w * 3, h * 0.006f))
        val u = w * 0.05f
        val y0 = h * 0.79f
        val bh = h * 0.04f
        val unit = listOf(0f to 0.85f, 0f to 0.15f, 0.6f to 0.15f, 0.6f to 0.55f, 0.3f to 0.55f, 0.3f to 0.85f, 1f to 0.85f)
        val q = Path()
        var x = -w
        q.moveTo(x, y0 + bh * 0.85f)
        while (x < 2 * w) {
            for ((ux, uy) in unit) q.lineTo(x + ux * u, y0 + uy * bh)
            x += u
        }
        addPath(strokedPath(q, h * 0.0075f, StrokeCap.Square, StrokeJoin.Miter))
    }, ink)
    fill(Path().apply {
        var y = 0.87f
        var row = 0
        while (y < 1.6f) {
            val near = (y - 0.85f) / 0.15f
            val dx = w * 0.07f * (1 + near * 0.25f)
            val d = w * 0.008f * (1 + near * 0.3f)
            var x = -w + (if (row % 2 == 0) 0f else dx / 2)
            while (x < 2 * w) {
                addRect(xywh(x - d, y * h - d * 0.22f, d * 2, d * 0.44f))
                addRect(xywh(x - d * 0.3f, y * h - d * 0.75f, d * 0.6f, d * 1.5f))
                x += dx
            }
            y += 0.04f * (1 + near * 0.3f); row += 1
        }
    }, ink.copy(alpha = 0.55f))
}

/** A dashed stroke's outline (`strokedPath(StrokeStyle(lineWidth:, lineCap: .round, dash:))`). */
private fun dashedStroke(p: Path, width: Float, dash: FloatArray): Path {
    val paint = android.graphics.Paint().apply {
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = width
        strokeCap = android.graphics.Paint.Cap.ROUND
        strokeJoin = android.graphics.Paint.Join.MITER
        pathEffect = android.graphics.DashPathEffect(dash, 0f)
    }
    val dst = android.graphics.Path()
    @Suppress("DEPRECATION")
    paint.getFillPath(p.asAndroid(), dst)
    return dst.asComposePath()
}

private fun Path.asAndroid(): android.graphics.Path = this.asAndroidPath()

/** The red curtain in the royal door, tied back. */
private fun WD.odeumCurtain(w: Float, h: Float) {
    val all = Rect(0f, 0f, w, h)
    fill(Path().apply {
        val top = h * 0.3f - w * 0.12f
        for (side in listOf(-1f, 1f)) {
            val edge = w * (0.5f + side * 0.12f)
            val tie = w * (0.5f + side * 0.075f)
            moveTo(edge, top + w * 0.06f)
            quadTo(Offset(w * 0.5f + side * w * 0.01f, top + w * 0.01f), Offset(w * (0.5f + side * 0.06f), top - w * 0.005f))
            quadTo(Offset(tie, h * 0.45f), Offset(w * (0.5f + side * 0.02f), h * 0.36f))
            quadTo(Offset(edge - side * w * 0.01f, h * 0.62f), Offset(tie - side * w * 0.01f, h * 0.54f))
            lineTo(edge, h * 0.62f)
            close()
        }
    }, lg(hex(0xc23a2c), hex(0x7d1c16)), all)
    fill(Path().apply {       // folds
        for (side in listOf(-1f, 1f)) {
            for (k in listOf(0.035f, 0.07f)) {
                val q = Path()
                q.moveTo(w * (0.5f + side * (0.12f - k * 0.5f)), h * 0.3f - w * 0.04f)
                q.quadTo(Offset(w * (0.5f + side * (0.12f - k * 0.4f)), h * 0.6f), Offset(w * (0.5f + side * (0.09f - k * 0.3f)), h * 0.45f))
                addPath(strokedPath(q, max(0.8f, w * 0.004f)))
            }
        }
    }, Color.Black.copy(alpha = 0.22f))
    fill(Path().apply {       // gold tie-backs
        for (side in listOf(-1f, 1f)) addOval(xywh(w * (0.5f + side * 0.075f) - w * 0.022f, h * 0.445f, w * 0.044f, w * 0.016f))
    }, Fr.gold)
}

/** A unit-space path transformed by `m` (built with Compose's Matrix: T·S·R order as written). */
private fun unitEllipse(x: Float, y: Float, w: Float, h: Float, m: Matrix): Path =
    Path().apply { addOval(xywh(x, y, w, h)) }.transformed(m)

/** The great round emblem in the floor: rings of black, red and ochre around an eight-petalled rosette. */
private fun WD.odeumEmblem(r: Rect) {
    co(r, hex(0x2b2220)) { coDot(0.5f, 0.5f, 0.5f, 0.17f) }
    co(r, Fr.marble) { coDot(0.5f, 0.5f, 0.46f, 0.152f) }
    co(r, Fr.frame) {
        val pts = (0..48).map { i ->
            val a = i / 48.0 * PI * 2
            val rr = if (i % 2 == 0) 0.43f else 0.385f
            coPt(0.5f + rr * cos(a).toFloat(), 0.5f + rr * 0.33f * sin(a).toFloat())
        }
        addLines(pts); close()
    }
    co(r, Fr.ochre) { coDot(0.5f, 0.5f, 0.36f, 0.118f) }
    co(r, hex(0xf3e8cf)) { coDot(0.5f, 0.5f, 0.33f, 0.108f) }
    co(r, Fr.leaf) {
        for (i in 0 until 26) {
            val a = i / 26.0 * PI * 2
            val c = Offset(0.5f + 0.28f * cos(a).toFloat(), 0.5f + 0.092f * sin(a).toFloat())
            val m = Matrix().apply {
                translate(c.x, c.y); scale(1f, 0.4f); rotateZ(((a + PI / 2 + 0.5) * 180 / PI).toFloat())
            }
            addPath(unitEllipse(-0.03f, -0.01f, 0.06f, 0.02f, m))
        }
    }
    co(r, Fr.frame) {
        for (i in 0 until 8) {
            val a = i / 8.0 * PI * 2
            val m = Matrix().apply { translate(0.5f, 0.5f); scale(1f, 0.33f); rotateZ((a * 180 / PI).toFloat()) }
            addPath(unitEllipse(0.015f, -0.022f, 0.14f, 0.044f, m))
        }
    }
    co(r, Fr.gold) { coDot(0.5f, 0.5f, 0.03f, 0.01f) }
}

// MARK: The instruments

private fun WD.odeCymbals(r: Rect, playing: Boolean) {
    co(r, COC.shadow) { coOval(0.04f, 0.89f, 0.92f, 0.09f) }
    // one lying flat …
    co(r, COC.bronzeFill(UP.top, UP.bottom)) { coOval(0.05f, 0.8f, 0.52f, 0.14f) }
    co(r, COC.bronzeDk.copy(alpha = 0.5f)) { coRing(0.31f, 0.87f, 0.2f, 0.05f, 0.008f) }
    co(r, COC.bronzeDk) { coOval(0.24f, 0.83f, 0.14f, 0.055f) }
    // … one leaning up against it
    co(r, COC.bronzeFill()) { coOval(0.38f, 0.34f, 0.54f, 0.56f) }
    co(r, COC.bronzeDk.copy(alpha = 0.45f)) { coRing(0.65f, 0.62f, 0.19f, 0.195f, 0.01f); coRing(0.65f, 0.62f, 0.25f, 0.26f, 0.006f) }
    co(r, COC.bronzeFill(UP.bottomTrailing, UP.topLeading)) { coDot(0.65f, 0.62f, 0.075f) }
    co(r, Color.White.copy(alpha = 0.5f)) { coDot(0.63f, 0.6f, 0.025f) }
    co(r, COC.red) { coQuad(coPt(0.31f, 0.855f), coPt(0.4f, 0.6f), coPt(0.6f, 0.6f), 0.022f) }
    // a star of light: full while played, otherwise now and then. (`UnitPlace`: a 26-pt glint scaled
    // by s/100, centred at a unit point of the bottom-centred square.)
    val s = min(r.width, r.height)
    val g = ctr(r.left + (r.width - s) / 2 + 0.52f * s, r.top + r.height - s + 0.47f * s, 26f * s / 100, 26f * s / 100)
    if (playing) {
        fill(coGlintPath(g), Color.White.copy(alpha = 0.95f))
    } else {
        motion(r, anchor = Offset(0.52f, 0.47f), showsAtRest = false, art = g, tracks = {
            fun gl(t: Double): Double = max(0.0, sin(t * 0.8)).pow(14)
            listOf(AmbientTrack("transform.scale", 2 * PI / 0.8) { 0.2 + 0.8 * gl(it) },
                AmbientTrack("opacity", 2 * PI / 0.8) { gl(it) })
        }) { fill(coGlintPath(g), Color.White.copy(alpha = 0.95f)) }
    }
}

private const val pipesN = 7
private fun pipeX(i: Int): Float = 0.2f + i * 0.088f
private fun pipeBottom(i: Int): Float = 0.97f - i * 0.055f

private fun WD.odePanPipes(r: Rect) {
    co(r, COC.red) {      // peg and hanging cord
        coLine(listOf(coPt(0.24f, 0.36f), coPt(0.5f, 0.05f), coPt(0.76f, 0.36f)), 0.014f)
    }
    co(r, COC.woodDk) { coDot(0.5f, 0.05f, 0.035f) }
    co(r, hlg(hex(0xead08a), COC.cane, COC.caneDk)) { for (i in 0 until pipesN) coBox(pipeX(i), 0.34f, 0.08f, pipeBottom(i) - 0.34f, r = 0.02f) }
    co(r, Color.Black.copy(alpha = 0.13f)) { for (i in 0 until pipesN) coBox(pipeX(i) + 0.055f, 0.35f, 0.02f, pipeBottom(i) - 0.36f, r = 0.01f) }
    co(r, hex(0x6e5222)) {
        for (i in 0 until pipesN) {
            coDot(pipeX(i) + 0.04f, 0.35f, 0.026f, 0.012f)
            val node = 0.34f + (pipeBottom(i) - 0.34f) * 0.72f
            coLine(listOf(coPt(pipeX(i) + 0.005f, node), coPt(pipeX(i) + 0.075f, node)), 0.008f)
        }
    }
    // two wrapped cords binding the reeds
    co(r, COC.red) { coBox(0.18f, 0.42f, 0.64f, 0.035f, r = 0.01f); coBox(0.18f, 0.53f, 0.6f, 0.035f, r = 0.01f) }
    co(r, hex(0x7a1d17)) {
        for (i in 0 until 14) { val x = 0.19f + i * 0.045f; coLine(listOf(coPt(x, 0.422f), coPt(x + 0.02f, 0.453f)), 0.006f) }
        for (i in 0 until 13) { val x = 0.19f + i * 0.045f; coLine(listOf(coPt(x, 0.532f), coPt(x + 0.02f, 0.563f)), 0.006f) }
    }
}

private fun WD.odeTympanum(r: Rect, t: Double, playing: Boolean) {
    val wob = if (playing) 3 * sin(t * 40) else 0.0
    co(r, COC.shadow) { coOval(0.08f, 0.91f, 0.84f, 0.08f) }
    rotated(wob.toFloat(), Offset(r.center.x, r.bottom)) {
        co(r, COC.blue) {      // ribbons tied at the rim
            coCurve(coPt(0.14f, 0.58f), coPt(0.0f, 0.66f), coPt(0.12f, 0.8f), coPt(0.02f, 0.94f), 0.03f)
        }
        co(r, COC.red) { coCurve(coPt(0.16f, 0.62f), coPt(0.06f, 0.74f), coPt(0.18f, 0.84f), coPt(0.1f, 0.96f), 0.03f) }
        co(r, lg(hex(0xc23a2c), hex(0x7d1c16))) { coOval(0.1f, 0.1f, 0.8f, 0.84f) }
        co(r, Fr.gold) {
            val pts = (0..36).map { i ->
                val a = i / 36.0 * PI * 2
                val rr = if (i % 2 == 0) 1f else 0.91f
                coPt(0.5f + 0.37f * rr * cos(a).toFloat(), 0.52f + 0.39f * rr * sin(a).toFloat())
            }
            coLine(pts, 0.012f)
        }
        co(r, lg(hex(0xf8ecd0), hex(0xd8bf8e), start = UP.topLeading, end = UP.bottomTrailing)) { coOval(0.18f, 0.19f, 0.64f, 0.66f) }
        co(r, Fr.frame.copy(alpha = 0.8f)) {
            for (i in 0 until 8) {
                val a = i / 8.0 * PI * 2
                val m = Matrix().apply { translate(0.5f, 0.52f); rotateZ((a * 180 / PI).toFloat()) }
                addPath(unitEllipse(0.03f, -0.026f, 0.12f, 0.052f, m))
            }
            coRing(0.5f, 0.52f, 0.22f, 0.225f, 0.01f)
        }
        co(r, Fr.gold) { coDot(0.5f, 0.52f, 0.035f) }
        if (playing) {
            val k = ((t * 3) % 1.0).toFloat()
            co(r, Fr.ink.copy(alpha = 0.5f * (1 - k))) { coRing(0.5f, 0.52f, 0.06f + 0.24f * k, 0.06f + 0.25f * k, 0.012f) }
        }
    }
}

private fun WD.odeAulosTable(r: Rect) {
    co(r, COC.shadow) { coOval(0.1f, 0.93f, 0.8f, 0.07f) }
    // a bronze tripod table with lion's-paw feet
    co(r, COC.bronzeFill(UP.leading, UP.trailing)) {
        coQuad(coPt(0.28f, 0.6f), coPt(0.16f, 0.76f), coPt(0.19f, 0.975f), 0.032f)
        coQuad(coPt(0.72f, 0.6f), coPt(0.84f, 0.76f), coPt(0.81f, 0.975f), 0.032f)
        coLine(listOf(coPt(0.5f, 0.62f), coPt(0.5f, 0.955f)), 0.03f)
        coDot(0.19f, 0.975f, 0.04f, 0.022f); coDot(0.81f, 0.975f, 0.04f, 0.022f); coDot(0.5f, 0.955f, 0.036f, 0.02f)
        coQuad(coPt(0.22f, 0.82f), coPt(0.5f, 0.86f), coPt(0.78f, 0.82f), 0.014f)
    }
    co(r, COC.bronzeDk) { coOval(0.1f, 0.56f, 0.8f, 0.09f) }
    co(r, COC.bronzeFill(UP.top, UP.bottom)) { coOval(0.1f, 0.535f, 0.8f, 0.09f) }
    // the pair of pipes, mouthpieces together, bells apart
    aulosPipe(r, coPt(0.1f, 0.52f), coPt(0.86f, 0.45f))
    aulosPipe(r, coPt(0.1f, 0.545f), coPt(0.9f, 0.6f))
}

private fun WD.aulosPipe(r: Rect, a: Offset, b: Offset) {
    fun at(f: Float) = coPt(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f)
    val dx = b.x - a.x
    val dy = b.y - a.y
    val len = sqrt(dx * dx + dy * dy)
    val nx = -dy / len
    val ny = dx / len
    co(r, lg(COC.ivory, hex(0xcdb98c))) { coLine(listOf(a, b), 0.034f, cap = StrokeCap.Round) }
    co(r, COC.bronzeFill()) {      // flared bell
        val w0 = 0.018f
        val w1 = 0.05f
        val e = coPt(b.x + dx / len * 0.06f, b.y + dy / len * 0.06f)
        coPoly(listOf(coPt(b.x + nx * w0, b.y + ny * w0), coPt(e.x + nx * w1, e.y + ny * w1),
            coPt(e.x - nx * w1, e.y - ny * w1), coPt(b.x - nx * w0, b.y - ny * w0)))
    }
    co(r, COC.bronze) {
        for (f in listOf(0.12f, 0.45f, 0.78f)) {
            val c = at(f)
            coLine(listOf(coPt(c.x + nx * 0.02f, c.y + ny * 0.02f), coPt(c.x - nx * 0.02f, c.y - ny * 0.02f)), 0.016f, cap = StrokeCap.Butt)
        }
        coDot(a.x - dx / len * 0.02f, a.y - dy / len * 0.02f, 0.026f, 0.024f)    // the bulb at the mouthpiece
    }
    co(r, hex(0x3a2a1a)) { for (f in listOf(0.53f, 0.6f, 0.67f, 0.86f)) { val c = at(f); coDot(c.x, c.y, 0.009f) } }
}

private fun WD.odeLyre(r: Rect, t: Double, playing: Boolean) {
    co(r, COC.shadow) { coOval(0.2f, 0.94f, 0.6f, 0.06f) }
    co(r, COC.woodDk) { coBox(0.32f, 0.925f, 0.36f, 0.05f, r = 0.012f) }
    // the two arms
    co(r, hlg(hex(0x8a5a30), hex(0x5a3519))) {
        coCurve(coPt(0.38f, 0.72f), coPt(0.18f, 0.6f), coPt(0.1f, 0.3f), coPt(0.25f, 0.1f), 0.055f)
        coCurve(coPt(0.62f, 0.72f), coPt(0.82f, 0.6f), coPt(0.9f, 0.3f), coPt(0.75f, 0.1f), 0.055f)
    }
    co(r, hex(0xc08b55).copy(alpha = 0.7f)) {
        coCurve(coPt(0.36f, 0.7f), coPt(0.19f, 0.6f), coPt(0.12f, 0.32f), coPt(0.24f, 0.12f), 0.012f)
        coCurve(coPt(0.64f, 0.7f), coPt(0.81f, 0.6f), coPt(0.88f, 0.32f), coPt(0.76f, 0.12f), 0.012f)
    }
    // yoke with tuning pegs
    co(r, COC.wood) { coLine(listOf(coPt(0.19f, 0.17f), coPt(0.81f, 0.17f)), 0.045f) }
    co(r, COC.bronzeFill()) { coDot(0.19f, 0.17f, 0.032f); coDot(0.81f, 0.17f, 0.032f) }
    co(r, COC.woodDk) { for (i in 0 until 7) coDot(0.32f + i * 0.06f, 0.17f, 0.012f, 0.02f) }
    // the tortoise-shell sound box
    co(r, lg(hex(0xa8743d), hex(0x5e3b1e), start = UP.topLeading, end = UP.bottomTrailing)) { coOval(0.23f, 0.6f, 0.54f, 0.36f) }
    co(r, hex(0x3b2413)) {
        val c = coPt(0.5f, 0.775f)
        val hx = (0 until 6).map { i ->
            val a = i / 6.0 * PI * 2 + PI / 6
            coPt(c.x + 0.085f * cos(a).toFloat(), c.y + 0.065f * sin(a).toFloat())
        }
        coLine(hx + listOf(hx[0]), 0.01f)
        hx.forEachIndexed { i, q ->
            val a = i / 6.0 * PI * 2 + PI / 6
            coLine(listOf(q, coPt(c.x + 0.26f * cos(a).toFloat(), c.y + 0.17f * sin(a).toFloat())), 0.01f)
        }
        coRing(0.5f, 0.78f, 0.27f, 0.18f, 0.014f)
    }
    co(r, Color.White.copy(alpha = 0.14f)) { coOval(0.3f, 0.63f, 0.16f, 0.06f) }
    co(r, COC.ivory) { coBox(0.4f, 0.82f, 0.2f, 0.026f, r = 0.006f); coBox(0.45f, 0.9f, 0.1f, 0.03f, r = 0.008f) }
    // strings (they shiver when played)
    co(r, hex(0xfaf0d4)) {
        for (i in 0 until 7) {
            val top = coPt(0.32f + i * 0.06f, 0.18f)
            val bot = coPt(0.42f + i * 0.0267f, 0.905f)
            val amp = if (playing) 0.012f * sin(t * 70 + i * 1.3).toFloat() else 0f
            coQuad(top, coPt((top.x + bot.x) / 2 + amp, (top.y + bot.y) / 2), bot, 0.008f)
        }
    }
    // a red ribbon tied to one arm
    co(r, COC.red) {
        coCurve(coPt(0.18f, 0.4f), coPt(0.1f, 0.48f), coPt(0.18f, 0.56f), coPt(0.12f, 0.64f), 0.022f)
        coCurve(coPt(0.19f, 0.41f), coPt(0.24f, 0.5f), coPt(0.17f, 0.56f), coPt(0.22f, 0.62f), 0.022f)
    }
}

private fun WD.odeMasks(r: Rect) {
    val hole = hex(0x24180f)
    val paint = hex(0x6b4426)      // painted brows and hair
    val lip = hex(0xa8432f)
    // the cord they hang by, and its nail
    co(r, COC.red) { coLine(listOf(coPt(0.33f, 0.33f), coPt(0.5f, 0.05f), coPt(0.68f, 0.22f)), 0.014f) }
    co(r, COC.woodDk) { coDot(0.5f, 0.05f, 0.035f) }

    // TRAGEDY (behind): a tall crown of hair (the onkos), a cool marble face, brows lifted in grief
    // and a gaping, down-turned mouth.
    co(r, lg(hex(0x7a5232), hex(0x4a2f1c))) {
        move(coPt(0.47f, 0.5f))
        curve(coPt(0.65f, 0.09f), coPt(0.42f, 0.28f), coPt(0.52f, 0.09f))
        curve(coPt(0.83f, 0.5f), coPt(0.78f, 0.09f), coPt(0.88f, 0.28f))
        close()
    }
    co(r, hex(0x2e1d12).copy(alpha = 0.55f)) {
        for (i in 0 until 4) {
            coQuad(coPt(0.5f + i * 0.075f, 0.42f), coPt(0.53f + i * 0.075f, 0.2f + (if (i == 1 || i == 2) -0.03f else 0.04f)), coPt(0.6f + i * 0.03f, 0.13f), 0.009f)
        }
    }
    co(r, hlg(hex(0xf2eee6), hex(0xc3bcae))) {
        move(coPt(0.49f, 0.36f))
        quad(coPt(0.81f, 0.36f), coPt(0.65f, 0.27f))
        curve(coPt(0.65f, 0.95f), coPt(0.84f, 0.66f), coPt(0.76f, 0.93f))
        curve(coPt(0.49f, 0.36f), coPt(0.54f, 0.93f), coPt(0.46f, 0.66f))
        close()
    }
    co(r, Color.Black.copy(alpha = 0.07f)) {      // hollow cheeks
        coDot(0.555f, 0.7f, 0.03f, 0.06f); coDot(0.745f, 0.7f, 0.03f, 0.06f)
    }
    co(r, paint) {
        coQuad(coPt(0.535f, 0.53f), coPt(0.6f, 0.53f), coPt(0.635f, 0.465f), 0.02f)
        coQuad(coPt(0.665f, 0.465f), coPt(0.7f, 0.53f), coPt(0.765f, 0.53f), 0.02f)
    }
    co(r, hole) {
        for (cx in listOf(0.59f, 0.71f)) {
            val d = if (cx < 0.65f) -1f else 1f
            move(coPt(cx - 0.042f, 0.585f + d * 0.006f))
            quad(coPt(cx + 0.042f, 0.585f - d * 0.006f), coPt(cx, 0.545f))
            quad(coPt(cx - 0.042f, 0.585f + d * 0.006f), coPt(cx, 0.612f))
        }
    }
    co(r, hex(0x8d8473)) { coLine(listOf(coPt(0.65f, 0.58f), coPt(0.635f, 0.7f), coPt(0.665f, 0.705f)), 0.011f) }
    co(r, lip) {      // the mouth: a dark O pulled down at the corners, painted lips round it
        move(coPt(0.575f, 0.85f))
        quad(coPt(0.725f, 0.85f), coPt(0.65f, 0.71f))
        quad(coPt(0.575f, 0.85f), coPt(0.65f, 0.9f))
    }
    co(r, hole) {
        move(coPt(0.592f, 0.842f))
        quad(coPt(0.708f, 0.842f), coPt(0.65f, 0.74f))
        quad(coPt(0.592f, 0.842f), coPt(0.65f, 0.875f))
    }

    // COMEDY (in front): warm painted marble, a crown of sculpted curls, high-arched brows, laughing
    // eyes and the huge open grin of the comic stage.
    co(r, lg(hex(0xf7ecd2), hex(0xdcc59a), start = UP.topLeading, end = UP.bottomTrailing)) {
        move(coPt(0.15f, 0.48f))
        quad(coPt(0.57f, 0.48f), coPt(0.36f, 0.25f))
        curve(coPt(0.36f, 0.97f), coPt(0.6f, 0.78f), coPt(0.5f, 0.97f))
        curve(coPt(0.15f, 0.48f), coPt(0.22f, 0.97f), coPt(0.12f, 0.78f))
        close()
    }
    co(r, hex(0xb07a4a).copy(alpha = 0.16f)) {      // cheeks lifted by the laugh
        coDot(0.215f, 0.69f, 0.035f, 0.05f); coDot(0.505f, 0.69f, 0.035f, 0.05f)
    }
    co(r, lg(hex(0x9a6a3c), paint)) {      // the curls: a ring of little spirals over the brow
        for (i in 0 until 7) {
            val a = PI * (1.08 + i * 0.14)
            coDot(0.36f + 0.215f * cos(a).toFloat(), 0.49f + 0.17f * sin(a).toFloat(), 0.042f)
        }
    }
    co(r, hex(0x3e2614).copy(alpha = 0.6f)) {
        for (i in 0 until 7) {
            val a = PI * (1.08 + i * 0.14)
            coRing(0.36f + 0.215f * cos(a).toFloat(), 0.49f + 0.17f * sin(a).toFloat(), 0.02f, 0.02f, 0.009f)
        }
    }
    co(r, paint) {
        coQuad(coPt(0.235f, 0.505f), coPt(0.29f, 0.43f), coPt(0.345f, 0.49f), 0.02f)
        coQuad(coPt(0.375f, 0.49f), coPt(0.43f, 0.43f), coPt(0.485f, 0.505f), 0.02f)
    }
    co(r, hole) {      // eyes squeezed into upturned crescents
        for (cx in listOf(0.29f, 0.43f)) {
            move(coPt(cx - 0.042f, 0.56f))
            quad(coPt(cx + 0.042f, 0.56f), coPt(cx, 0.505f))
            quad(coPt(cx - 0.042f, 0.56f), coPt(cx, 0.545f))
        }
    }
    co(r, hex(0xa98a5e)) {
        coQuad(coPt(0.335f, 0.6f), coPt(0.36f, 0.66f), coPt(0.39f, 0.655f), 0.012f)
        coDot(0.335f, 0.655f, 0.012f, 0.009f); coDot(0.385f, 0.655f, 0.012f, 0.009f)
    }
    co(r, lip) {      // the grin: wide, with thick painted lips
        move(coPt(0.205f, 0.7f))
        quad(coPt(0.515f, 0.7f), coPt(0.36f, 0.74f))
        quad(coPt(0.205f, 0.7f), coPt(0.36f, 1.0f))
    }
    co(r, hole) {
        move(coPt(0.235f, 0.715f))
        quad(coPt(0.485f, 0.715f), coPt(0.36f, 0.75f))
        quad(coPt(0.235f, 0.715f), coPt(0.36f, 0.955f))
    }
    // a wool fillet tied at the brow, its ends hanging loose
    co(r, COC.ivory) {
        coCurve(coPt(0.16f, 0.5f), coPt(0.08f, 0.6f), coPt(0.15f, 0.7f), coPt(0.09f, 0.82f), 0.022f)
        coCurve(coPt(0.165f, 0.51f), coPt(0.19f, 0.62f), coPt(0.13f, 0.7f), coPt(0.17f, 0.8f), 0.022f)
    }
    co(r, hex(0xd8c79f)) { coDot(0.16f, 0.5f, 0.025f) }
}

private val cornuC = coPt(0.5f, 0.54f)
private const val cornuR = 0.33f
private fun cornuOn(deg: Double, rr: Float = cornuR): Offset =
    coPt(cornuC.x + rr * cos(deg * PI / 180).toFloat(), cornuC.y + rr * sin(deg * PI / 180).toFloat())

private fun WD.odeCornu(r: Rect) {
    val top = cornuOn(270.0)
    co(r, COC.red) { coLine(listOf(cornuOn(225.0), coPt(0.42f, 0.03f), coPt(0.52f, 0.2f)), 0.012f) }
    co(r, COC.woodDk) { coDot(0.42f, 0.03f, 0.03f) }
    // the crossbar the player rests on his shoulder
    co(r, COC.wood) { coLine(listOf(cornuOn(155.0, 0.36f), cornuOn(335.0, 0.36f)), 0.04f) }
    co(r, COC.bronzeDk) {
        coDot(cornuOn(155.0, 0.36f).x, cornuOn(155.0, 0.36f).y, 0.028f); coDot(cornuOn(335.0, 0.36f).x, cornuOn(335.0, 0.36f).y, 0.028f)
    }
    // the great round tube, then out to the bell
    co(r, COC.bronzeFill()) {
        coRing(cornuC.x, cornuC.y, cornuR, cornuR, 0.062f)
        coBox(0.5f, top.y - 0.031f, 0.24f, 0.062f)
    }
    co(r, COC.bronzeLt.copy(alpha = 0.85f)) {
        val arc = (0..20).map { cornuOn(150.0 + it * 5.0, cornuR - 0.012f) }      // stride(150 through 250 by 5)
        coLine(arc, 0.014f)
        coLine(listOf(coPt(0.52f, top.y - 0.014f), coPt(0.72f, top.y - 0.014f)), 0.012f)
    }
    co(r, COC.bronzeFill(UP.top, UP.bottom)) {
        coPoly(listOf(coPt(0.72f, top.y - 0.032f), coPt(0.94f, top.y - 0.115f), coPt(0.94f, top.y + 0.115f), coPt(0.72f, top.y + 0.032f)))
    }
    co(r, COC.bronzeDk) { coOval(0.915f, top.y - 0.12f, 0.05f, 0.24f) }
    co(r, hex(0x4a3015)) { coOval(0.925f, top.y - 0.1f, 0.03f, 0.2f) }
    // mouthpiece at the start of the tube
    co(r, COC.bronzeDk) {
        val s = cornuOn(325.0)
        coLine(listOf(s, coPt(s.x - 0.07f, s.y + 0.03f)), 0.026f)
        coDot(s.x - 0.075f, s.y + 0.032f, 0.026f, 0.02f)
    }
}

private fun WD.odeWaterOrgan(r: Rect) {
    waterOrganBody(r)
    // a glint sliding over the water in the cistern's window
    motion(r, art = coRect(r, 0.41f, 0.76f, 0.47f, 0.79f), tracks = { s ->
        listOf(AmbientTrack("transform.translation.x", 1 / 0.35) { min(s.width, s.height) * 0.12 * ((it * 0.35) % 1.0) })
    }) { co(r, Color.White.copy(alpha = 0.7f)) { coDot(0.44f, 0.775f, 0.018f, 0.006f) } }
}

private const val organPipes = 13
private fun organPx(i: Int): Float = 0.215f + i * 0.0465f
private fun organTop(i: Int): Float = 0.05f + i * 0.022f

private fun WD.waterOrganBody(r: Rect) {
    co(r, COC.shadow) { coOval(0.04f, 0.94f, 0.92f, 0.06f) }
    // two pump cylinders with their rocking levers
    co(r, COC.bronzeFill(UP.leading, UP.trailing)) {
        coBox(0.1f, 0.68f, 0.1f, 0.29f, r = 0.01f); coBox(0.8f, 0.68f, 0.1f, 0.29f, r = 0.01f)
    }
    co(r, COC.bronzeDk) {
        coBox(0.085f, 0.66f, 0.13f, 0.03f, r = 0.008f); coBox(0.785f, 0.66f, 0.13f, 0.03f, r = 0.008f)
        coBox(0.085f, 0.95f, 0.13f, 0.03f, r = 0.008f); coBox(0.785f, 0.95f, 0.13f, 0.03f, r = 0.008f)
        coLine(listOf(coPt(0.15f, 0.66f), coPt(0.15f, 0.6f)), 0.016f); coLine(listOf(coPt(0.85f, 0.66f), coPt(0.85f, 0.6f)), 0.016f)
    }
    co(r, COC.wood) {
        coLine(listOf(coPt(0.03f, 0.62f), coPt(0.27f, 0.56f)), 0.022f); coLine(listOf(coPt(0.97f, 0.62f), coPt(0.73f, 0.56f)), 0.022f)
    }
    // the cistern pedestal: dark sides, a lit front, a window onto the water
    co(r, COC.bronzeDk) { coBox(0.27f, 0.62f, 0.46f, 0.34f) }
    co(r, COC.bronzeFill(UP.top, UP.bottom)) { coBox(0.34f, 0.62f, 0.32f, 0.34f) }
    co(r, COC.bronzeDk) { coBox(0.24f, 0.6f, 0.52f, 0.03f, r = 0.006f); coBox(0.24f, 0.95f, 0.52f, 0.035f, r = 0.006f) }
    co(r, hex(0x3a2a14)) { coBox(0.4f, 0.71f, 0.2f, 0.12f, r = 0.06f) }
    co(r, lg(Fr.water, hex(0x3f7f9a))) { coBox(0.41f, 0.765f, 0.18f, 0.055f, r = 0.027f) }
    co(r, COC.bronzeLt.copy(alpha = 0.8f)) {
        coLine(listOf(coPt(0.36f, 0.67f), coPt(0.64f, 0.67f)), 0.01f); coLine(listOf(coPt(0.36f, 0.89f), coPt(0.64f, 0.89f)), 0.01f)
    }
    // the wind chest and its keys
    co(r, lg(COC.woodLt, COC.wood)) { coBox(0.17f, 0.5f, 0.66f, 0.11f, r = 0.01f) }
    co(r, COC.ivory) { for (i in 0 until 14) coBox(0.205f + i * 0.042f, 0.565f, 0.034f, 0.04f, r = 0.006f) }
    co(r, Color.Black.copy(alpha = 0.15f)) { for (i in 0 until 14) coBox(0.205f + i * 0.042f, 0.595f, 0.034f, 0.01f) }
    // the rank of pipes, tall to short
    co(r, lg(COC.bronzeLt, COC.bronze)) { for (i in 0 until organPipes) coBox(organPx(i), organTop(i), 0.034f, 0.5f - organTop(i)) }
    co(r, COC.bronzeDk.copy(alpha = 0.55f)) { for (i in 0 until organPipes) coBox(organPx(i) + 0.024f, organTop(i), 0.01f, 0.5f - organTop(i)) }
    co(r, Color.White.copy(alpha = 0.3f)) { for (i in 0 until organPipes) coBox(organPx(i) + 0.005f, organTop(i), 0.007f, 0.5f - organTop(i)) }
    co(r, hex(0x3a2412)) {
        for (i in 0 until organPipes) {
            coDot(organPx(i) + 0.017f, organTop(i), 0.017f, 0.006f)
            coBox(organPx(i) + 0.008f, 0.415f, 0.018f, 0.02f, r = 0.006f)
        }
    }
    co(r, COC.bronzeDk) { coBox(0.195f, 0.455f, 0.61f, 0.018f, r = 0.004f) }
}
