package com.timpson.sounditout.draw

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.timpson.sounditout.core.Pt
import com.timpson.sounditout.core.SavedDrawing
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

// Port of DrawStudio.swift's ColourTools: colouring in, scribbling and stickers,
// shared by the guided picture and the blank page. The Tray (UI) is in DrawTray.kt.

/** Seconds since Swift's reference date, so motion phases match iOS. Tests replace it. */
object DrawClock {
    @Volatile var now: () -> Double = { System.currentTimeMillis() / 1000.0 - 978_307_200.0 }
}

/** A fill that has just been poured: it spreads out from the finger. */
data class Pour(val part: Int, val at: Pt, val start: Double)

/** The little side effects (sound, touch) — swapped for a recorder in tests. */
interface DrawFx {
    fun say(text: String) {}
    fun chime() {}
    fun celebrate() {}
    fun pick() {}
    fun yes() {}
}

class ColourState {
    var colour by mutableLongStateOf(Crayon.colours[0])
    var scribble by mutableStateOf(listOf<Pt>())
    var travel = 0f
    var moving: Int? = null          // index of a sticker being dragged
    var moved = false                // the sticker has actually moved (worth an undo step)
    var began = false                // this touch started while colouring was on
    var history by mutableStateOf(listOf<SavedDrawing>())
    var pour by mutableStateOf<Pour?>(null)   // the last fill, for the spreading animation
    var acted = DrawClock.now()      // last time the child did anything (for the idle hint)
}

object ColourTools {
    val generalStickers = listOf("⭐️", "❤️", "🌸", "🦋", "🐶", "🐱", "🌈", "☀️", "🎈", "🦄", "🐞", "🍓")

    /** One finger movement (DragGesture.onChanged). `u` is in unit space; `travel` is the
     *  distance from where the touch began, in dp (SwiftUI points). */
    fun move(
        enabled: Boolean, s: ColourState, u: Pt, travel: Float,
        get: () -> SavedDrawing, set: (SavedDrawing) -> Unit,
    ) {
        // A drag that began while tracing (the finger still down after the
        // last part) must not turn into a scribble now that colouring is on.
        if (!enabled) return
        if (!s.began) {
            s.began = true
            s.acted = DrawClock.now()
            // Touching a sticker picks it up; anywhere else is crayon.
            val i = get().stickers.indexOfLast { hypot(it.at.x - u.x, it.at.y - u.y) < it.size * 0.55f }
            if (i >= 0) s.moving = i
        }
        s.travel = max(s.travel, travel)
        s.moving?.let { i ->
            if (s.travel <= 4f) return
            if (!s.moved) {
                s.history = s.history + get()
                s.moved = true
            }
            // It may be dragged right off the page — that's how it goes away.
            val d = get()
            val st = d.stickers.toMutableList()
            st[i] = st[i].copy(at = Pt(min(max(u.x, -0.15f), 1.15f), min(max(u.y, -0.15f), 1.15f)))
            set(d.copy(stickers = st))
            return
        }
        if (u.x < -0.02f || u.x > 1.02f || u.y < -0.02f || u.y > 1.02f) return
        val last = s.scribble.lastOrNull()
        if (last != null && hypot(last.x - u.x, last.y - u.y) < 0.004f) return
        s.scribble = s.scribble + u
    }

    /** The finger lifts (DragGesture.onEnded). */
    fun end(
        enabled: Boolean, s: ColourState, u: Pt, picture: DrawPicture?,
        get: () -> SavedDrawing, set: (SavedDrawing) -> Unit, fx: DrawFx,
    ) {
        if (!enabled || !s.began) return
        try {
            s.moving?.let { i ->
                val d = get()
                val at = d.stickers[i].at
                if (at.x < 0.02f || at.x > 0.98f || at.y < 0.02f || at.y > 0.98f) {
                    set(d.copy(stickers = d.stickers.filterIndexed { k, _ -> k != i }))
                    fx.pick()
                }
                return
            }
            if (s.travel < 12f && picture != null) {
                // A tap: pour colour into the shape under the finger, or recolour a
                // line that was tapped.
                val d = get()
                val i = DrawShapes.shapeAt(u, picture, d.choices ?: emptyMap())
                if (i != null) {
                    s.history = s.history + d
                    set(d.copy(fills = d.fills + (i to s.colour)))
                    s.pour = Pour(i, u, DrawClock.now())
                    fx.pick()
                    fx.chime()
                    return
                }
                val li = d.lines.indexOfLast { l -> l.part != null && l.points.any { hypot(it.x - u.x, it.y - u.y) < 0.05f } }
                if (li >= 0) {
                    s.history = s.history + d
                    val lines = d.lines.toMutableList()
                    lines[li] = lines[li].copy(colour = s.colour)
                    set(d.copy(lines = lines))
                    fx.pick()
                    return
                }
            }
            val pts = s.scribble
            if (pts.isEmpty()) return
            val d = get()
            s.history = s.history + d
            set(d.copy(lines = d.lines + SavedDrawing.Line(
                colour = s.colour, width = DrawArtStyle.inkWidth * 1.15f, points = pts, part = null,
                inside = picture?.let { DrawShapes.shapeAt(pts[0], it, d.choices ?: emptyMap()) },
            )))
        } finally {
            s.scribble = emptyList(); s.travel = 0f
            s.moving = null; s.moved = false; s.began = false
        }
    }

    /** The system took the touch back (a resting palm, a system gesture): nothing lands —
     *  no tap, no scribble — as a cancelled touch never reaches DragGesture.onEnded on iOS.
     *  A sticker already dragged stays where it got to (its undo step is kept). */
    fun cancel(s: ColourState) {
        s.scribble = emptyList(); s.travel = 0f
        s.moving = null; s.moved = false; s.began = false
    }

    /** A sticker from the tray. An anchored sticker has one place; tapping it again takes it off. */
    fun add(sticker: DrawSticker, s: ColourState, get: () -> SavedDrawing, set: (SavedDrawing) -> Unit, fx: DrawFx) {
        val d = get()
        s.history = s.history + d
        s.acted = DrawClock.now()
        val at = sticker.at
        if (at != null) {
            val i = d.stickers.indexOfFirst { it.emoji == sticker.emoji && it.at == at }
            if (i >= 0) set(d.copy(stickers = d.stickers.filterIndexed { k, _ -> k != i }))
            else set(d.copy(stickers = d.stickers + SavedDrawing.Placed(sticker.emoji, at, sticker.size)))
        } else {
            set(d.copy(stickers = d.stickers + SavedDrawing.Placed(sticker.emoji, emptySpot(d), 0.15f)))
        }
        fx.pick()
    }

    /** The spot on the page furthest from any line or sticker, so a new sticker
     *  never lands on the snowman's eye. */
    fun emptySpot(d: SavedDrawing): Pt {
        // A picture's traced parts count where the picture has them (every part, the
        // given ones too), not where the finger wandered, as on iOS. Scribbles count.
        val outline = d.picture?.let { DrawLibrary.find(it) }
            ?.strokes(d.choices ?: emptyMap())?.flatMap { s -> s.flatMap { it.points } } ?: emptyList()
        val own = d.lines.filter { outline.isEmpty() || it.part == null }
        val taken = outline + own.flatMap { l -> (l.points.indices step 3).map { l.points[it] } } + d.stickers.map { it.at }
        var best = Pt(0.5f, 0.5f); var bestD = -1f
        for (gx in 0 until 7) for (gy in 0 until 7) {
            val p = Pt(0.12f + gx * 0.127f, 0.12f + gy * 0.127f)
            val dd = taken.minOfOrNull { hypot(it.x - p.x, it.y - p.y) } ?: 1f
            if (dd > bestD) { bestD = dd; best = p }
        }
        return best
    }

    fun undo(s: ColourState, set: (SavedDrawing) -> Unit) {
        val last = s.history.lastOrNull() ?: return
        s.history = s.history.dropLast(1)
        set(last)
    }

    /** The picture's own stickers first, then the general ones it doesn't already offer. */
    fun allStickers(own: List<DrawSticker>): List<DrawSticker> =
        own + generalStickers.filter { e -> own.none { it.emoji == e } }.map { DrawSticker(it) }
}
