package com.timpson.sounditout.draw

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.timpson.sounditout.core.Main
import com.timpson.sounditout.core.Pt
import com.timpson.sounditout.core.SavedDrawing
import kotlin.math.max
import kotlin.math.min

/**
 * The state and rules of GuidedDrawView (DrawStudio.swift), without the UI, so the
 * forgiving tracing can be tested on the JVM exactly as the screen runs it. Every
 * tolerance and timing here is the Swift one; GuidedDrawScreen only draws this and
 * feeds it touches.
 *
 * Swift's Timers become `schedule(seconds) { }` with a token check, so stopping one
 * is bumping its token.
 */
class GuidedDrawModel(
    val start: DrawPicture,
    /** Whether ▶ moves on to the following picture (the hub) — not in a Play session. */
    val chain: Boolean,
    var fx: DrawFx = object : DrawFx {},
    var schedule: (Double, () -> Unit) -> Unit = { s, b -> Main.after(s, b) },
) {
    enum class Phase { TRACE, COLOUR, ALIVE }

    /** Keeps the finished picture (store + progress). Set by the screen. */
    var onKeep: (SavedDrawing) -> Unit = {}
    /** Says the picture's word (sounded out when it is a reading word). */
    var sayWordFn: () -> Unit = {}

    var phase by mutableStateOf(Phase.TRACE)
    var drawing by mutableStateOf(SavedDrawing())
    var order by mutableStateOf(listOf<Int>())        // traceable part indices, in order
    var step by mutableIntStateOf(0)                   // index into order
    var progressPt by mutableIntStateOf(0)             // points traced along the current part
    var ink by mutableStateOf(listOf<Pt>())            // the current part's crayon so far
    var faint by mutableStateOf(listOf<Pt>())          // this touch, off the path
    var touching by mutableStateOf(false)
    var started = false
    var nudge by mutableStateOf(false)
    /** When the hand demo began (DrawClock seconds), and how long one pass takes. */
    var demoStart by mutableStateOf<Double?>(null)
    var demoDuration = 1.0
    var swapped by mutableStateOf<DrawPicture?>(null)
    var colourState by mutableStateOf(ColourState())
    var needsLift = false                              // a part just finished under this finger
    var segs by mutableStateOf(listOf<List<Pt>>())     // the current part's earlier touches
    var visited = HashSet<Int>()                       // points of the current part the finger has been along
    var reversed by mutableStateOf(false)              // a closed shape being drawn the other way round
    var freeToken = 0                                  // a new touch keeps a free part open
    var colourReady by mutableStateOf(true)            // short grace after the switch to colouring
    var hintAt by mutableStateOf<Pt?>(null)            // colouring hint: a tapping hand here

    private var demoToken = 0
    private var idleToken = 0
    private var hintToken = 0
    private var disposed = false

    val picture: DrawPicture get() = swapped ?: start
    val next: DrawPicture? get() = if (chain) DrawLibrary.after(picture) else null
    val strokes: List<List<Strokes.Stroke>> get() = picture.strokes(drawing.choices ?: emptyMap())
    val currentPart: Int? get() = if (step < order.size) order[step] else null

    /** The current part is waiting for the child to choose its shape. */
    val choosing: Boolean
        get() {
            val p = currentPart ?: return false
            if (picture.parts[p].options == null) return false
            return drawing.choices?.get(p) == null
        }

    /** What the canvas says about itself (the iOS accessibilityValue, used by tests). */
    val stateLabel: String
        get() = when (phase) { Phase.TRACE -> "trace $step"; Phase.COLOUR -> "colour"; Phase.ALIVE -> "alive" }

    /** White ink would vanish on the white card while it's being drawn. */
    val traceInk: Long
        get() {
            val c = currentPart?.let { picture.parts[it].ink } ?: Crayon.ink
            return if (c == 0xFFFFFFL) 0xB8C2CCL else c
        }

    private fun later(s: Double, b: () -> Unit) = schedule(s) { if (!disposed) b() }

    // MARK: tracing

    /** The current part's points in the direction the child is going: a closed
     *  shape may be drawn either way round (children do both). */
    fun points(part: Int): List<Pt> {
        val p = strokes[part].firstOrNull()?.points ?: emptyList()
        return if (reversed) p.reversed() else p
    }

    /** One finger movement. `u` is in unit space; `sideDp` the canvas side in dp. */
    fun touchMove(u: Pt, sideDp: Float) {
        if (phase != Phase.TRACE || needsLift || choosing) return
        val part = currentPart ?: return
        val s = strokes[part].firstOrNull() ?: return
        if (s.points.isEmpty()) return
        stopDemo(); armIdle()
        val band = max(30f / sideDp, 0.085f)
        val fresh = !touching
        var pts = points(part)
        val p = picture.parts[part]
        if (fresh) {
            touching = true
            freeToken += 1                        // a new touch keeps a free part open
            if (ink.size > 1) segs = segs + listOf(ink)  // each touch is its own line — never bridged
            ink = emptyList()
            // Start on the dot — or anywhere close to where the line has got to.
            started = dist(u, pts[min(progressPt, pts.size - 1)]) < band * 2.6f
            // …or, on a closed shape not yet begun, the other way round.
            if (p.closed && progressPt == 0 && visited.isEmpty() && started) reversed = false
            if (!started) pulse()
        }
        val area = p.area
        if (area != null) {
            // Free drawing inside the area: any lines, the child's own. It stays
            // open across lifts (grass is many blades) until the child pauses.
            if (fresh) started = area.insetBy(-0.06f, -0.06f).contains(u)
            if (started) appendInk(u) else faint = faint + u
            return
        }
        if (s.isDot) {
            // Generous — but a tap nearer another dot still to come is for that one.
            val others = order.drop(step + 1).mapNotNull { i ->
                strokes[i].firstOrNull()?.let { if (it.isDot) it.points.firstOrNull() else null }
            }
            val d = dist(u, s.points[0])
            if (d < band * 2 && others.none { dist(u, it) < d }) completePart(part, listOf(listOf(s.points[0])))
            else faint = faint + u
            return
        }
        if (!started) { faint = faint + u; return }
        // Closed shape, first moves: if the finger is heading round the other way, flip.
        if (p.closed && progressPt < 3 && visited.size < 4) {
            val back = s.points.reversed()
            val fwdHit = (1 until min(12, pts.size)).any { dist(u, pts[it]) < band * 0.7f }
            val backHit = (1 until min(12, back.size)).any { dist(u, back[it]) < band * 0.7f }
            if (backHit && !fwdHit && !reversed) { reversed = true; pts = back }
            else if (fwdHit && !backHit && reversed) { reversed = false; pts = s.points }
        }
        // Forward only, never back — and never further ahead than a short reach
        // ALONG the line, so a quick swipe can't skip round a small circle.
        val cum = arcLengths(pts)
        var j: Int? = null
        var k = progressPt + 1
        while (k < pts.size && cum[k] - cum[progressPt] <= 0.12f) {
            if (dist(u, pts[k]) < band) j = k
            k += 1
        }
        if (j != null) progressPt = j
        // Which parts of the line the finger has actually been along.
        var touched = false
        for (q in pts.indices) if (dist(u, pts[q]) < band * 0.9f) {
            visited.add(if (reversed) pts.size - 1 - q else q); touched = true
        }
        if (touched || dist(u, pts[min(progressPt, pts.size - 1)]) < band * 1.3f) {
            // The child's own line, from where their finger actually is.
            appendInk(u)
        } else {
            faint = faint + u
        }
        // Done at the end — and only if most of the way was really travelled.
        if (progressPt >= pts.size - 2 && visited.size.toDouble() >= pts.size * 0.6) {
            val lines = (segs + if (ink.size > 1) listOf(ink) else emptyList()).toMutableList()
            val total = lines.sumOf { arcLengths(it).last().toDouble() }
            // Too little of the child's own line to keep? Use the guide's shape.
            if (total < (cum.lastOrNull() ?: 0f) * 0.4) { lines.clear(); lines.add(pts) }
            // A quick finger finishes a little short; carry the crayon home.
            val end = pts[pts.size - 1]
            if (lines.isNotEmpty()) {
                val last = lines.removeAt(lines.size - 1)
                val e = last.lastOrNull()
                lines.add(if (e != null && dist(e, end) < band * 1.6f) last + end else last)
            }
            completePart(part, lines)
        }
    }

    private fun appendInk(u: Pt) {
        val last = ink.lastOrNull()
        if (last == null || dist(last, u) > 0.006f) ink = ink + u
    }

    /** The finger lifts. */
    fun touchEnd() {
        val part = currentPart
        if (phase == Phase.TRACE && part != null && picture.parts[part].kind == DrawPart.Kind.FREE) {
            if (ink.size > 1) segs = segs + listOf(ink)
            ink = emptyList()
            // A free part is done when the child stops drawing for a moment.
            val total = segs.sumOf { arcLengths(it).last().toDouble() }
            if (total > 0.18) {
                val token = freeToken
                later(1.6) {
                    if (token == freeToken && !touching && currentPart == part) completePart(part, segs)
                }
            }
        }
        touching = false; started = false; faint = emptyList(); needsLift = false
    }

    fun completePart(part: Int, lines: List<List<Pt>>) {
        val colour = picture.parts[part].ink ?: Crayon.ink
        drawing = drawing.copy(lines = drawing.lines + lines.filter { it.isNotEmpty() }.map {
            SavedDrawing.Line(colour = colour, width = DrawArtStyle.inkWidth, points = it, part = part)
        })
        ink = emptyList(); segs = emptyList(); faint = emptyList(); progressPt = 0; started = false
        visited = HashSet(); reversed = false
        needsLift = touching  // the next part starts with a new touch
        fx.pick()
        fx.chime()
        step += 1
        if (step >= order.size) {
            idleToken += 1
            colourReady = false
            phase = Phase.COLOUR
            // A short grace: the tail of the last stroke must not land as colouring.
            later(0.6) { colourReady = true }
            var c = picture.parts.firstOrNull { it.closed && it.kind != DrawPart.Kind.GIVEN }?.fill ?: Crayon.colours[0]
            if (c == 0xFFFFFFL) c = Crayon.colours[4]
            colourState.colour = c
            later(0.4) { fx.say("Now color it in!") }
            colourState.acted = DrawClock.now()
            armColourHint()
        } else {
            val say = currentPart?.let { picture.parts[it].say }
            if (say != null) later(0.4) { fx.say(say) }
            else later(0.5) { if (demoStart == null && !touching) runDemo() }
        }
    }

    /** Choose-your-own: the child picked option `k` for the current part. */
    fun choose(k: Int) {
        val p = currentPart ?: return
        drawing = drawing.copy(choices = (drawing.choices ?: emptyMap()) + (p to k))
        fx.pick()
        later(0.3) { runDemo() }
    }

    /** Colouring, stalled: show a tapping hand on a shape still to colour, and say how. */
    private fun armColourHint() {
        hintToken += 1
        val token = hintToken
        fun tick() {
            if (token != hintToken) return
            if (phase != Phase.COLOUR) return
            if (DrawClock.now() - colourState.acted > 7 && hintAt == null) {
                val empty = picture.parts.indices.firstOrNull {
                    picture.parts[it].closed && picture.parts[it].kind != DrawPart.Kind.GIVEN && drawing.fills[it] == null
                }
                val at = empty?.let { DrawShapes.openPoint(it, picture, strokes) }
                if (at != null) {
                    hintAt = at
                    fx.say("Tap a shape to color it in.")
                } else {
                    fx.say("Tap the check when it's finished.")
                }
                colourState.acted = DrawClock.now()
                later(3.0) { hintAt = null }
            }
            later(1.5) { tick() }
        }
        later(1.5) { tick() }
    }

    /** A fill was poured: the hint goes, and the pour animation is cleared after it runs. */
    fun poured() {
        val p = colourState.pour ?: return
        hintAt = null
        later(0.65) { if (colourState.pour == p) colourState.pour = null }
    }

    private fun pulse() {
        nudge = true
        later(0.3) { nudge = false }
    }

    // MARK: the hand demo — slow enough to follow, and again whenever the child pauses

    fun runDemo() {
        stopDemo()
        if (phase != Phase.TRACE) return
        val part = currentPart ?: return
        val s = strokes[part].firstOrNull() ?: return
        if (picture.parts[part].kind == DrawPart.Kind.FREE || choosing) return
        val length = arcLengths(s.points).lastOrNull() ?: 0f
        demoDuration = if (s.isDot) 0.8 else max(1.1, length / 0.32)
        demoStart = DrawClock.now()
        val token = demoToken
        later(demoDuration * 1.25) { if (token == demoToken) { stopDemo(); armIdle() } }
    }

    fun stopDemo() { demoToken += 1; demoStart = null }

    private fun armIdle() {
        idleToken += 1
        val token = idleToken
        later(5.0) { if (token == idleToken && phase == Phase.TRACE && !touching) runDemo() }
    }

    // MARK: flow

    /** `drawState` is the DEBUG `-drawstate colour|alive|freegrass` screenshot argument. */
    fun begin(drawState: String? = null) {
        if (order.isNotEmpty()) return
        drawing = SavedDrawing(picture = picture.name)
        order = picture.traceable
        if (drawState != null) {
            // Screenshots: `drawstate colour|alive` starts with the example already traced.
            val ex = DrawLibrary.example(picture)
            drawing = drawing.copy(lines = ex.lines)
            step = order.size
            val c = order.indexOfFirst { picture.parts[it].options != null }
            if (drawState == "choose" && c >= 0) {
                // Every part before the first choose-your-own one already traced, as
                // the example draws it.
                val before = order.take(c).toSet()
                drawing = drawing.copy(lines = ex.lines.filter { it.part in before })
                step = c
                return
            }
            if (drawState == "part") {
                // Only the first part traced, as the example draws it, so both apps
                // show the same crayon line (a finger or an adb swipe leaves wobbles).
                drawing = drawing.copy(lines = ex.lines.filter { it.part == order.first() })
                step = 1
                return
            }
            if (drawState == "freegrass") {
                // Everything traced but the last (free) part — to test free drawing.
                drawing = drawing.copy(lines = ex.lines.filter { it.part != order.last() })
                step = order.size - 1
                return
            }
            if (drawState == "alive") {
                drawing = drawing.copy(fills = ex.fills, stickers = ex.stickers); phase = Phase.ALIVE
            } else {
                phase = Phase.COLOUR; colourState.colour = Crayon.colours[0]
            }
            return
        }
        fx.say("Let's draw ${DrawLibrary.withArticle(picture.name)}!")
        later(1.6) { if (demoStart == null && !touching) runDemo() }
    }

    fun finish() {
        hintToken += 1; hintAt = null
        fx.yes()
        fx.celebrate()
        drawing = drawing.copy(date = System.currentTimeMillis())
        onKeep(drawing)
        phase = Phase.ALIVE
        later(1.0) { sayWordFn() }
    }

    fun again() {
        reset()
        drawing = SavedDrawing(picture = picture.name)
        order = picture.traceable
        phase = Phase.TRACE
        later(0.4) { runDemo() }
    }

    /** ▶ outside a session: swap the next picture in place (Back still goes straight home). */
    fun goNext(n: DrawPicture) { swapped = n; reset(); begin() }

    fun reset() {
        stopDemo(); idleToken += 1; hintToken += 1
        step = 0; progressPt = 0; ink = emptyList(); segs = emptyList(); visited = HashSet(); reversed = false
        faint = emptyList(); hintAt = null; needsLift = false
        colourState = ColourState()
        order = emptyList()
        phase = Phase.TRACE
    }

    /** onDisappear: every pending timer goes quiet. */
    fun dispose() { disposed = true; stopDemo(); idleToken += 1; hintToken += 1 }
}
