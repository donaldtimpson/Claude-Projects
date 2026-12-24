package com.timpsonlyceum.ludus.games.library

import com.timpsonlyceum.ludus.core.botPick
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.core.GameSpec
import com.timpsonlyceum.ludus.core.Heavy
import com.timpsonlyceum.ludus.core.LibraryVoice
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.LudusDice
import com.timpsonlyceum.ludus.core.dicePick
import com.timpsonlyceum.ludus.core.LudusMotion
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.core.PtCanvas
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.SfxKind
import com.timpsonlyceum.ludus.core.Symbol
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.rememberGameTime
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tap
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.HUDSpace
import com.timpsonlyceum.ludus.kit.LibraryBurst
import com.timpsonlyceum.ludus.kit.LibrarySpeakerButton
import com.timpsonlyceum.ludus.kit.libMarked
import com.timpsonlyceum.ludus.kit.parchment
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

// MARK: - Synonym Snake  (Word Wizards · steer, vocabulary) — SynonymSnakeView.swift
//
// Vipera the garden snake slithers round the hedges of a Roman garden. Steer her by tapping beside her
// head (she turns toward your finger) or by swiping. The sign says what to eat — fruit, words that MEAN
// the same, words that mean the OPPOSITE, words built on a Latin root — and the rest make her sick. No
// crash deaths (she wraps through the hedges and may cross herself). Bites are DELIBERATE: when her
// nose reaches a food she stops, says it, and asks "Eat it?" — Yum! or Leave it. Each new sign is read
// aloud while Vipera holds still ("Listen!").

private class SSSet(val target: String, val hint: String, val good: List<String>, val opposite: List<String>)

/** The pictures' names, so every picture lesson can be said aloud. */
private val ssNames: Map<String, String> = mapOf(
    "🍎" to "apple", "🍌" to "banana", "🍇" to "grapes", "🍓" to "strawberry", "🍊" to "orange", "🍐" to "pear", "🍒" to "cherries",
    "🍉" to "watermelon", "🍍" to "pineapple", "🚗" to "car", "⚽️" to "ball", "🧦" to "sock", "🪑" to "chair", "🐶" to "dog",
    "🎈" to "balloon", "✏️" to "pencil", "🧸" to "teddy bear", "🐱" to "cat", "🐮" to "cow", "🐷" to "pig", "🐸" to "frog",
    "🐵" to "monkey", "🐰" to "rabbit", "🦁" to "lion", "🐘" to "elephant", "🏠" to "house", "🚌" to "bus", "🚲" to "bike",
    "✈️" to "plane", "🚂" to "train", "🚀" to "rocket", "🚜" to "tractor", "⛵️" to "boat", "🌳" to "tree", "🎂" to "cake",
    "🍰" to "cake", "🍩" to "donut", "🍪" to "cookie", "🍭" to "lollipop", "🍬" to "candy", "🧁" to "cupcake", "🍫" to "chocolate",
    "🍦" to "ice cream", "🥦" to "broccoli", "🥕" to "carrot", "🐟" to "fish",
)

private val ssPictureSets: List<SSSet> = listOf(
    SSSet("FRUIT", "🍎", listOf("🍎", "🍌", "🍇", "🍓", "🍊", "🍐", "🍒", "🍉", "🍍"), listOf("🚗", "⚽️", "🧦", "🪑", "🐶", "🎈", "✏️", "🧸")),
    SSSet("ANIMALS", "🐾", listOf("🐶", "🐱", "🐮", "🐷", "🐸", "🐵", "🐰", "🦁", "🐘"), listOf("🍎", "🚗", "⚽️", "🧦", "🎈", "🍌", "✏️", "🏠")),
    SSSet("THINGS THAT GO", "🚗", listOf("🚗", "🚌", "🚲", "✈️", "🚂", "🚀", "🚜", "⛵️"), listOf("🍎", "🪑", "🧦", "🌳", "🎂", "🏠", "🧸")),
    SSSet("TREATS", "🍭", listOf("🍰", "🍩", "🍪", "🍭", "🍬", "🧁", "🍫", "🍦"), listOf("🥦", "🥕", "🧦", "🚗", "🐟", "⚽️", "✏️")),
)
private val ssEasy: List<SSSet> = listOf(
    SSSet("BIG", "🐘", listOf("large", "huge", "giant", "gigantic", "enormous"), listOf("small", "tiny", "little", "mini")),
    SSSet("SMALL", "🐭", listOf("little", "tiny", "mini", "wee", "teeny"), listOf("big", "huge", "large", "giant")),
    SSSet("HAPPY", "😀", listOf("glad", "joyful", "cheerful", "merry", "jolly"), listOf("sad", "upset", "grumpy", "gloomy")),
    SSSet("SAD", "😢", listOf("unhappy", "upset", "gloomy", "glum", "miserable"), listOf("happy", "glad", "cheerful", "joyful")),
    SSSet("FAST", "🐇", listOf("quick", "speedy", "rapid", "swift", "zippy"), listOf("slow", "poky", "crawling", "slow-moving")),
    SSSet("COLD", "🧊", listOf("chilly", "icy", "freezing", "frosty", "frozen"), listOf("hot", "warm", "boiling", "scorching")),
    SSSet("SHOUT", "📣", listOf("yell", "scream", "roar", "howl", "call out"), listOf("whisper", "mumble", "hush", "speak softly")),
    SSSet("WET", "💧", listOf("damp", "soggy", "soaked", "drenched", "moist"), listOf("dry", "dried", "dusty", "dried-out")),
    SSSet("SCARED", "😱", listOf("afraid", "frightened", "fearful", "terrified", "alarmed"), listOf("brave", "bold", "calm", "fearless")),
    SSSet("TIRED", "😴", listOf("sleepy", "weary", "worn out", "drowsy", "exhausted"), listOf("awake", "lively", "rested", "energetic")),
)
private val ssMedium: List<SSSet> = listOf(
    SSSet("ANGRY", "😠", listOf("mad", "cross", "furious", "annoyed", "fuming"), listOf("calm", "pleased", "cheerful", "content")),
    SSSet("SMART", "🧠", listOf("clever", "bright", "wise", "brainy", "sharp"), listOf("foolish", "silly", "dim", "unwise")),
    SSSet("BRAVE", "🦁", listOf("bold", "fearless", "daring", "heroic", "courageous"), listOf("scared", "timid", "cowardly", "afraid")),
    SSSet("QUIET", "🤫", listOf("silent", "hushed", "muted", "soundless", "still"), listOf("loud", "noisy", "booming", "deafening")),
    SSSet("STRONG", "💪", listOf("powerful", "mighty", "tough", "sturdy", "muscular"), listOf("weak", "feeble", "frail", "puny")),
    SSSet("EASY", "✅", listOf("simple", "effortless", "painless", "basic", "elementary"), listOf("hard", "difficult", "tricky", "challenging")),
    SSSet("RICH", "💰", listOf("wealthy", "well-off", "affluent", "prosperous", "well-to-do"), listOf("poor", "needy", "penniless", "destitute")),
    SSSet("FUNNY", "🤣", listOf("comical", "hilarious", "amusing", "witty", "humorous"), listOf("serious", "solemn", "grave", "humorless")),
)
private val ssHard: List<SSSet> = listOf(
    SSSet("ENORMOUS", "🐋", listOf("immense", "massive", "colossal", "vast", "gigantic"), listOf("tiny", "microscopic", "puny", "miniature")),
    SSSet("FURIOUS", "🌋", listOf("enraged", "livid", "irate", "fuming", "seething"), listOf("calm", "content", "serene", "pleased")),
    SSSet("TIMID", "🐢", listOf("shy", "bashful", "meek", "mousy", "sheepish"), listOf("bold", "daring", "confident", "fearless")),
    SSSet("FRAGILE", "🥚", listOf("delicate", "breakable", "flimsy", "brittle", "frail"), listOf("sturdy", "tough", "solid", "durable")),
    SSSet("GLOOMY", "🌧️", listOf("dismal", "dreary", "bleak", "somber", "cheerless"), listOf("cheerful", "bright", "sunny", "merry")),
    SSSet("HUNGRY", "🍽️", listOf("starving", "famished", "ravenous", "starved", "voracious"), listOf("full", "stuffed", "satisfied", "sated")),
    SSSet("CALM", "🌊", listOf("peaceful", "tranquil", "serene", "relaxed", "placid"), listOf("frantic", "anxious", "restless", "agitated")),
    SSSet("HONEST", "🤝", listOf("truthful", "sincere", "frank", "trustworthy", "candid"), listOf("sneaky", "deceitful", "dishonest", "lying")),
    SSSet("STRANGE", "👽", listOf("odd", "peculiar", "bizarre", "weird", "unusual"), listOf("normal", "ordinary", "usual", "typical")),
    SSSet("EXHAUSTED", "😩", listOf("weary", "drained", "worn out", "spent", "fatigued"), listOf("lively", "energetic", "rested", "refreshed")),
    SSSet("ANCIENT", "🏛️", listOf("old", "aged", "age-old", "antique", "archaic"), listOf("modern", "new", "recent", "current")),
    SSSet("BRIEF", "⏱️", listOf("short", "quick", "concise", "fleeting", "momentary"), listOf("long", "lengthy", "endless", "drawn-out")),
)
/** Latin (and two Greek) roots. "good" really come from the root; "opposite" only look like it. */
private val ssRoots: List<SSSet> = listOf(
    SSSet("SCRIB / SCRIPT", "write ✍️", listOf("describe", "scribble", "script", "manuscript", "inscription"), listOf("scrub", "scrap", "screen", "scream", "crib")),
    SSSet("PORT", "carry 📦", listOf("transport", "portable", "import", "export", "report"), listOf("pork", "porch", "portion", "portrait")),
    SSSet("AUD", "hear 👂", listOf("audio", "audience", "audible", "auditorium", "audition"), listOf("aunt", "autumn", "author", "August")),
    SSSet("VIS / VID", "see 👁️", listOf("vision", "visible", "video", "invisible", "television", "supervise"), listOf("violin", "vinegar", "village", "vivid")),
    SSSet("DICT", "say 🗣️", listOf("dictionary", "predict", "dictate", "contradict", "verdict"), listOf("dinosaur", "district", "dish", "dice")),
    SSSet("SPECT", "look 🔍", listOf("inspect", "spectator", "spectacles", "respect", "suspect"), listOf("speech", "spend", "spell", "spill")),
    SSSet("AQUA", "water 💧", listOf("aquarium", "aquatic", "aqueduct", "aquamarine", "aquaplane"), listOf("equal", "acorn", "quack", "quality")),
    SSSet("PED", "foot 🦶", listOf("pedal", "pedestrian", "centipede", "pedicure", "biped"), listOf("pebble", "pencil", "pepper", "petal")),
    SSSet("RUPT", "break 💥", listOf("erupt", "interrupt", "rupture", "bankrupt", "disrupt"), listOf("rope", "rust", "rapid", "rabbit")),
    SSSet("MANU", "hand ✋", listOf("manual", "manuscript", "manicure", "manufacture", "manipulate"), listOf("mango", "many", "mane", "menu")),
    SSSet("TELE (Greek)", "far 🔭", listOf("telephone", "telescope", "television", "telegram", "telepathy"), listOf("tell", "tale", "telling", "tulip")),
    SSSet("PHON (Greek)", "sound 🔊", listOf("telephone", "microphone", "symphony", "phonics", "headphones"), listOf("photo", "pony", "fond", "phase")),
)

/** Shades of meaning (the top tier): the same idea from mild to strong, eaten IN ORDER. */
private class SSScale(val idea: String, val hint: String, val steps: List<String>, val traps: List<String>)
private val ssScales: List<SSScale> = listOf(
    SSScale("HOT", "🔥", listOf("warm", "hot", "scorching"), listOf("cool", "chilly", "icy")),
    SSScale("COLD", "🧊", listOf("cool", "cold", "freezing"), listOf("warm", "hot", "boiling")),
    SSScale("LOUD", "📣", listOf("whisper", "talk", "shout"), listOf("silence", "hush", "mute")),
    SSScale("FAST", "🏃", listOf("walk", "jog", "sprint"), listOf("stop", "rest", "sit")),
    SSScale("ANGRY", "😠", listOf("annoyed", "angry", "furious"), listOf("calm", "pleased", "happy")),
    SSScale("WET", "💧", listOf("damp", "wet", "soaked"), listOf("dry", "parched", "arid")),
    SSScale("SCARED", "😱", listOf("nervous", "scared", "terrified"), listOf("brave", "calm", "bold")),
    SSScale("RAIN", "🌧️", listOf("drizzle", "rain", "downpour"), listOf("sunshine", "drought", "dry spell")),
    SSScale("WIND", "🌬️", listOf("breeze", "gale", "hurricane"), listOf("still", "calm", "lull")),
    SSScale("LOVE", "❤️", listOf("like", "love", "adore"), listOf("hate", "dislike", "loathe")),
    SSScale("EATING", "🍽️", listOf("nibble", "eat", "devour"), listOf("refuse", "starve", "skip")),
    SSScale("SMALL", "🔬", listOf("small", "tiny", "microscopic"), listOf("big", "huge", "giant")),
)

private enum class SSMode { pictures, same, opposite, root, shades }

private data class SSRound(val mode: SSMode = SSMode.pictures, val set: SSSet = ssPictureSets[0]) {
    val good: List<String> get() = if (mode == SSMode.opposite) set.opposite else set.good
    val traps: List<String> get() = if (mode == SSMode.opposite) set.good else set.opposite
}

private val ssTierStarts: List<Double> = listOf(1.0, 2.4, 3.6, 4.8, 6.0, 7.2, 8.4)

// MARK: - Engine

private data class SSCell(val col: Int, val row: Int)

private enum class SSDir {
    up, down, left, right;
    val delta: Pair<Int, Int> get() = when (this) { up -> 0 to -1; down -> 0 to 1; left -> -1 to 0; right -> 1 to 0 }
    fun isOpposite(o: SSDir): Boolean = (this == up && o == down) || (this == down && o == up) || (this == left && o == right) || (this == right && o == left)
}

private var ssNextID = 0L
private data class SSFood(val cell: SSCell, val word: String, val good: Boolean, val trap: Boolean, val id: Long = ++ssNextID)
private data class SSPop(val cell: SSCell, val good: Boolean, val id: Long = ++ssNextID)

/** A character (grapheme) Swift would call an emoji: dropped from spoken lessons. */
private fun stripEmoji(s: String): String {
    val sb = StringBuilder()
    var i = 0
    while (i < s.length) {
        val cp = s.codePointAt(i)
        val n = Character.charCount(cp)
        val emoji = cp == 0xFE0F || cp == 0x200D || (cp > 0x238C && (Character.getType(cp) == Character.OTHER_SYMBOL.toInt() || cp in 0x1F000..0x1FAFF))
        if (!emoji) sb.appendCodePoint(cp)
        i += n
    }
    return sb.toString()
}

private class SynonymSnakeModel : ArcadeModel(GameID.synonymSnake.rawValue) {
    val cols = 6
    val rows = 9

    var snake by mutableStateOf<List<SSCell>>(emptyList())
    var foods by mutableStateOf<List<SSFood>>(emptyList())
    var round by mutableStateOf(SSRound())
    var mood by mutableIntStateOf(0)
    var lesson by mutableStateOf<String?>(null)
    var pops by mutableStateOf<List<SSPop>>(emptyList())
    var asking by mutableStateOf<SSFood?>(null)
    var shadeStep by mutableIntStateOf(0)

    var prevSnake: List<SSCell> = emptyList(); private set
    var stepAt = Main.now(); private set
    var dir by mutableStateOf(SSDir.right); private set
    private var queued: SSDir? = null
    private var eatenThisSet = 0
    private var usedThisSet = HashSet<String>()
    private var loopGen = 0
    private var botGoal: Long? = null
    private var botGoalGood = true
    private var lessonToken = 0
    var listening by mutableStateOf(false); private set
    private var setGen = 0

    override fun perLevel(level: Int): Int = if (level == 1) 10 else 12

    init { if (LudusDebug.has("LUDUS_SELFCHECK")) LudusDice.quietly { ssSelfCheck() } }

    /** 0.8 s a square at Level I, quickening to 0.32 s by d 9. Relaxed timing stretches every step. */
    val stepTime: Double get() = paced(ramp(0.8, 0.32, to = 9.0))
    private val goodOnBoard: Int get() = if (round.mode == SSMode.shades) round.good.size else rampInt(2, 3, from = 3.0, to = 5.0)
    private val badOnBoard: Int get() = rampInt(1, 4, from = 1.0, to = 7.0)
    val pictures: Boolean get() = round.mode == SSMode.pictures
    val heading: Float get() = when (dir) { SSDir.right -> 0f; SSDir.down -> (PI / 2).toFloat(); SSDir.left -> PI.toFloat(); SSDir.up -> (-PI / 2).toFloat() }
    private val setSize: Int get() = if (round.mode == SSMode.shades) round.good.size else 3

    override fun onBegin() {
        snake = listOf(SSCell(2, rows / 2), SSCell(1, rows / 2), SSCell(0, rows / 2))
        prevSnake = snake; stepAt = Main.now()
        dir = SSDir.right; queued = null; mood = 0; lesson = null; pops = emptyList(); botGoal = null; asking = null
        newSet()
        loopGen += 1
        tick(loopGen)
    }

    private fun tick(g: Int) {
        Main.after(stepTime) {
            if (g != loopGen || phase != Phase.playing) return@after
            step()
            tick(g)
        }
    }

    fun stop() { loopGen += 1 }

    private fun newSet() {
        val t = tier(ssTierStarts)
        var r = SSRound()
        for (k in 0 until 8) {
            r = when (t) {
                0 -> SSRound(SSMode.pictures, ssPictureSets.dicePick()!!)
                1 -> SSRound(SSMode.same, ssEasy.dicePick()!!)
                2 -> SSRound(SSMode.opposite, ssEasy.dicePick()!!)
                3 -> SSRound(if (LudusDice.coin()) SSMode.same else SSMode.opposite, ssMedium.dicePick()!!)
                4 -> SSRound(if (LudusDice.coin()) SSMode.same else SSMode.opposite, ssHard.dicePick()!!)
                5 -> SSRound(SSMode.root, ssRoots.dicePick()!!)
                else -> { val s = ssScales.dicePick()!!; SSRound(SSMode.shades, SSSet(s.idea, s.hint, s.steps, s.traps)) }
            }
            if (r.set.target != round.set.target) break
        }
        round = r; eatenThisSet = 0; shadeStep = 0; usedThisSet = HashSet()
        foods = emptyList(); asking = null
        refill()
        // Hold still while the new sign is read — the rules just changed, so listen before moving on.
        listening = true
        setGen += 1
        val g = setGen
        LibraryVoice.say(sayCue) {
            if (setGen != g) return@say
            stepAt = Main.now()
            listening = false
        }
    }

    val sayCue: String
        get() = when (round.mode) {
            SSMode.pictures -> "Eat all the ${round.set.target.lowercase()}!"
            SSMode.same -> "Eat words that mean ${round.set.target.lowercase()}!"
            SSMode.opposite -> "Eat the opposites of ${round.set.target.lowercase()}!"
            SSMode.root -> "Eat words from the root that means $rootMeaning!"
            SSMode.shades -> "Eat the words for ${round.set.target.lowercase()} in order — the mildest first, the strongest last!"
        }
    val rootMeaning: String get() = round.set.hint.filter { it.isLetter() || it == ' ' }.trim()

    /** A food's name as said aloud: a picture by its name, a word as itself. */
    fun spoken(w: String): String = ssNames[w] ?: w
    /** A food's name as written in a lesson: a picture with its name. */
    // (A no-break space: the picture never wraps away from its word.)
    private fun shown(w: String): String = ssNames[w]?.let { "$w\u00A0$it" } ?: w

    fun shouldEat(f: SSFood): Boolean =
        if (round.mode == SSMode.shades) shadeStep in round.good.indices && f.word == round.good[shadeStep] else f.good

    private fun refill() {
        fun freeCell(): SSCell? {
            val head = snake.firstOrNull() ?: SSCell(0, 0)
            val (hc, hr) = dir.delta
            val free = ArrayList<SSCell>()
            for (r in 0 until rows) for (c in 0 until cols) {
                val cell = SSCell(c, r)
                if (cell in snake) continue
                if (abs(c - head.col) + abs(r - head.row) < 3) continue
                if (r == (head.row + hr + rows) % rows && c == (head.col + hc + cols) % cols) continue
                if (foods.any { (it.cell.row == r && abs(it.cell.col - c) < 2) || (it.cell.col == c && abs(it.cell.row - r) < 1) }) continue
                free.add(cell)
            }
            return free.dicePick()
        }
        fun fresh(list: List<String>) = list.filter { w -> w !in usedThisSet && foods.none { it.word == w } }
        var guardCount = 0
        while (foods.count { it.good } < goodOnBoard && guardCount < 10) {
            guardCount += 1
            val w = fresh(round.good).dicePick() ?: break
            val cell = freeCell() ?: break
            foods = foods + SSFood(cell, w, true, false)
        }
        guardCount = 0
        while (foods.count { !it.good } < badOnBoard && guardCount < 10) {
            guardCount += 1
            val w = fresh(round.traps).filter { it !in round.good }.dicePick() ?: break
            val cell = freeCell() ?: break
            foods = foods + SSFood(cell, w, false, true)
        }
    }

    // MARK: Input

    fun steer(d: SSDir) {
        if (phase != Phase.playing || asking != null) return
        val cur = queued ?: dir
        if (d.isOpposite(cur) || d == cur) return
        queued = d
        Sfx.play(SfxKind.tick, 0.5f)
    }

    /** Tap steering: turn toward the finger, relative to the head. */
    fun tapSteer(dc: Float, dr: Float) {
        val horizontal = dir == SSDir.left || dir == SSDir.right
        if (horizontal && abs(dr) >= 0.5f) steer(if (dr < 0) SSDir.up else SSDir.down)
        else if (!horizontal && abs(dc) >= 0.5f) steer(if (dc < 0) SSDir.left else SSDir.right)
    }

    // MARK: Step

    private fun next(head: SSCell): SSCell {
        val (dc, dr) = dir.delta
        return SSCell((head.col + dc + cols) % cols, (head.row + dr + rows) % rows)
    }

    private fun step() {
        // The autoplayer acts on Vipera's own steps (see `botReady`).
        if (botOn && phase == Phase.playing) botAct(kotlin.random.Random.nextDouble() < botAccuracy)
        if (phase != Phase.playing || listening || asking != null) return
        val head = snake.firstOrNull() ?: return
        // LUDUS_PACE: each step numbered, so a capture can freeze both platforms on the same step.
        if (com.timpsonlyceum.ludus.core.LudusDebug.isDebug && com.timpsonlyceum.ludus.core.LudusDebug.has("LUDUS_PACE")) {
            stepCount += 1; com.timpsonlyceum.ludus.core.LudusDebug.log("[Snake] step $stepCount")
        }
        botSteer(head)
        queued?.let { dir = it; queued = null }
        val nxt = next(head)
        val f = foods.firstOrNull { covers(it, nxt) }
        if (f != null) {
            // Nose to a food: stop and ask. Nothing is eaten by accident.
            asking = f
            Sfx.play(SfxKind.pop, 0.5f)
            LibraryVoice.say(spoken(f.word))
            return
        }
        prevSnake = snake
        stepAt = Main.now()
        snake = listOf(nxt) + snake.dropLast(1)
    }

    val foodHalfWidth: Float get() = if (pictures) 0.5f else 0.8f

    /** Does the food, as DRAWN, cover `cell`'s centre? */
    fun covers(f: SSFood, cell: SSCell): Boolean {
        if (f.cell.row != cell.row) return false
        val half = foodHalfWidth
        val mid = min(max(f.cell.col + 0.5f, half), cols - half)
        return abs(cell.col + 0.5f - mid) < half
    }

    /** The child's answer to "eat it?". */
    fun answer(eat: Boolean) {
        val f = asking
        val i = f?.let { a -> foods.indexOfFirst { it.id == a.id } } ?: -1
        val head = snake.firstOrNull()
        if (phase != Phase.playing || f == null || i < 0 || head == null) { asking = null; return }
        asking = null
        botGoal = null
        val right = shouldEat(f)
        if (eat && round.mode == SSMode.shades && f.good && !right) {
            mood = -1
            hop(i)
            teach(lessonForBite(f))
            miss(delay = 1.6)
            Main.after(0.8) { if (phase == Phase.playing) mood = 0 }
        } else if (eat) {
            val cell = next(head)
            foods = foods.filterIndexed { k, _ -> k != i }
            usedThisSet.add(f.word)
            prevSnake = snake; stepAt = Main.now()
            val body = (listOf(cell) + snake).toMutableList()
            if (right) { if (body.size > 12) body.removeAt(body.size - 1) }
            else { body.removeAt(body.size - 1); if (body.size > 3) body.removeAt(body.size - 1) }
            snake = body
            val pv = prevSnake.toMutableList()
            while (pv.size < snake.size) pv.add(pv.lastOrNull() ?: cell)
            prevSnake = pv
            val p = SSPop(cell, right)
            pops = pops + p
            Main.after(0.8) {
                pops = pops.filter { it.id != p.id }
                if (phase == Phase.playing) mood = 0
            }
            if (right) {
                mood = 1
                Sfx.play(SfxKind.chomp)
                hit()
                eatenThisSet += 1
                if (round.mode == SSMode.shades) shadeStep += 1
                if (eatenThisSet >= setSize) newSet() else refill()
            } else {
                mood = -1
                teach(lessonForBite(f))
                miss(delay = 1.6)
                refill()
            }
        } else {
            if (!f.good) {
                // A trap, dodged — a right decision, paid once.
                foods = foods.filterIndexed { k, _ -> k != i }
                usedThisSet.add(f.word)
                refill()
                Sfx.play(SfxKind.whoosh)
                hit()
                teach("Good — *${shown(f.word)}* doesn't fit", speak = false)
            } else if (round.mode == SSMode.shades && !right) {
                hop(i)
                Sfx.play(SfxKind.whoosh)
            } else {
                hop(i)
                Sfx.play(SfxKind.tick)
                teach(lessonForLeave(f))
            }
        }
        stepAt = Main.now()
    }

    private fun hop(i: Int) {
        val f = foods[i]
        foods = foods.filterIndexed { k, _ -> k != i }
        val head = snake.firstOrNull() ?: SSCell(0, 0)
        val ahead = next(head)
        val free = ArrayList<SSCell>()
        for (r in 0 until rows) for (c in 0 until cols) {
            val cell = SSCell(c, r)
            if (cell in snake || abs(c - head.col) + abs(r - head.row) < 3 || cell == ahead) continue
            if (foods.any { (it.cell.row == r && abs(it.cell.col - c) < 2) || (it.cell.col == c && abs(it.cell.row - r) < 1) }) continue
            free.add(cell)
        }
        foods = foods + SSFood(free.dicePick() ?: f.cell, f.word, f.good, f.trap)
    }

    private fun rightOnBoard(besides: SSFood): String? {
        if (round.mode == SSMode.shades) return if (shadeStep in round.good.indices) round.good[shadeStep] else null
        return foods.firstOrNull { it.good && it.id != besides.id }?.word
    }

    private val oneOf: Map<String, String> = mapOf("FRUIT" to "a fruit", "ANIMALS" to "an animal", "THINGS THAT GO" to "a thing that goes", "TREATS" to "a treat")

    private fun lessonForBite(f: SSFood): String {
        val t = round.set.target.lowercase()
        val r = rightOnBoard(f)?.let { shown(it) }
        return when (round.mode) {
            SSMode.pictures -> "*${shown(f.word)}* isn't ${oneOf[round.set.target] ?: t}" + (r?.let { " — eat the *$it*" } ?: "")
            SSMode.same -> "*${f.word}* is the OPPOSITE of $t" + (r?.let { " — *$it* means $t" } ?: "")
            SSMode.opposite -> "*${f.word}* means the SAME as $t" + (r?.let { " — *$it* is the opposite" } ?: "")
            SSMode.root -> "*${f.word}* isn't from ${round.set.target} ($rootMeaning)" + (r?.let { " — *$it* is" } ?: "")
            SSMode.shades -> if (f.good && r != null) "Not yet! *$r* comes before *${f.word}* — it's milder"
                else "*${f.word}* isn't $t at all" + (r?.let { " — find *$it*" } ?: "")
        }
    }

    private fun lessonForLeave(f: SSFood): String {
        val t = round.set.target.lowercase()
        return when (round.mode) {
            SSMode.pictures -> "*${shown(f.word)}* IS ${oneOf[round.set.target] ?: t} — eat it!"
            SSMode.same -> "*${f.word}* DOES mean $t — eat it!"
            SSMode.opposite -> "*${f.word}* IS the opposite of $t — eat it!"
            SSMode.root -> "*${f.word}* IS from ${round.set.target} ($rootMeaning) — eat it!"
            SSMode.shades -> "*${f.word}* is the mildest one left — eat it next!"
        }
    }

    /** Show a lesson on the sign and (unless told not to) say it. */
    private fun teach(s: String, speak: Boolean = true) {
        lessonToken += 1
        val t = lessonToken
        lesson = s
        if (speak) LibraryVoice.say(stripEmoji(s.replace("*", "")))
        Main.after(if (speak) 3.0 else 1.4) { if (lessonToken == t) lesson = null }
    }

    // MARK: Bot

    /** DEBUG autoplayer: it acts on Vipera's own steps, not on the shell's wall-clock timer, so a bot
     *  run steers the same path on every device (and on iOS), however smoothly the frames come. */
    override val botReady: Boolean get() = false
    private val botAccuracy = com.timpsonlyceum.ludus.core.LudusDebug.double("LUDUS_BOT") ?: 1.0
    private val botOn = com.timpsonlyceum.ludus.core.LudusDebug.isDebug && com.timpsonlyceum.ludus.core.LudusDebug.double("LUDUS_BOT") != null
    private var stepCount = 0

    override fun botAct(correct: Boolean) {
        asking?.let { a ->
            val good = if (a.id == botGoal) botGoalGood else correct
            answer(if (good) shouldEat(a) else !shouldEat(a))
            return
        }
        val g = botGoal
        if (g != null && foods.any { it.id == g }) return
        botGoal = foods.filter { shouldEat(it) == correct }.botPick()?.id
        botGoalGood = correct
    }

    private fun botSteer(head: SSCell) {
        val g = botGoal
        val f = g?.let { id -> foods.firstOrNull { it.id == id } }
        if (f == null) { botGoal = null; return }
        fun wrapDelta(a: Int, b: Int, n: Int): Int { var d = (b - a) % n; if (d > n / 2) d -= n; if (d < -n / 2) d += n; return d }
        val dc = wrapDelta(head.col, f.cell.col, cols)
        val dr = wrapDelta(head.row, f.cell.row, rows)
        val want = ArrayList<SSDir>()
        if (dc != 0) want.add(if (dc > 0) SSDir.right else SSDir.left)
        if (dr != 0) want.add(if (dr > 0) SSDir.down else SSDir.up)
        val legal = listOf(SSDir.up, SSDir.down, SSDir.left, SSDir.right).filter { !it.isOpposite(dir) }
        val order = (if (dir in want) listOf(dir) else emptyList()) + want.filter { it in legal } + dir + legal
        val safe = order.firstOrNull { d ->
            val (x, y) = d.delta
            val n = SSCell((head.col + x + cols) % cols, (head.row + y + rows) % rows)
            foods.none { covers(it, n) && it.id != g }
        } ?: dir
        if (safe != dir) steer(safe)
    }
}

private fun ssSelfCheck() {
    val problems = ArrayList<String>()
    for (s in ssPictureSets + ssEasy + ssMedium + ssHard + ssRoots) {
        if (s.good.toSet().intersect(s.opposite.toSet()).isNotEmpty()) problems.add("${s.target} overlap")
        if (s.good.toSet().size != s.good.size || s.opposite.toSet().size != s.opposite.size) problems.add("${s.target} duplicate")
        if (s.good.size < 5) problems.add("${s.target} only ${s.good.size} right words")
        if (s.opposite.size < 4) problems.add("${s.target} only ${s.opposite.size} traps")
        if (s.target.lowercase() in s.good) problems.add("${s.target} lists itself")
    }
    for (s in ssPictureSets) for (w in s.good + s.opposite) if (ssNames[w] == null) problems.add("no name for $w")
    for (s in ssRoots) {
        val root = s.target.split(" ").firstOrNull()?.lowercase() ?: ""
        if (!s.target.contains("/")) for (g in s.good) if (!g.lowercase().contains(root.take(3))) problems.add("$g lacks $root")
    }
    for (s in ssScales) {
        if (s.steps.size != 3 || s.steps.toSet().size != 3) problems.add("${s.idea} steps")
        if (s.steps.toSet().intersect(s.traps.toSet()).isNotEmpty() || s.traps.size < 3) problems.add("${s.idea} traps")
    }
    LudusDebug.log("SNAKE SELFCHECK: ${if (problems.isEmpty()) "OK" else problems.joinToString(" | ")}")
}

// MARK: - View

@Composable
fun SynonymSnakeView(onClose: () -> Unit) {
    val model = remember { SynonymSnakeModel() }
    ArcadeShell(
        model,
        GameID.synonymSnake.spec ?: GameSpec("Synonym Snake", "", "", GameID.synonymSnake),
        accent = Lu.mint,
        onClose = { LibraryVoice.stop(); onClose() },
        backdrop = { SSGardenBackdrop() },
    ) { SSPlayArea(model) }
    DisposableEffect(Unit) { onDispose { model.stop(); LibraryVoice.stop() } }
}

/** A Roman peristyle garden: warm stone colonnade above, clipped box hedges, roses. Drawn once. */
@Composable
private fun SSGardenBackdrop() {
    val measurer = rememberTextMeasurer()
    PtCanvas(Modifier.fillMaxSize()) { sz ->
        val w = sz.width
        val h = sz.height
        drawRect(Brush.verticalGradient(listOf(colorHex(0x9ed0e8), colorHex(0xe8f1d8)), 0f, h))
        val slot = w / 7
        for (k in 0 until 7) {
            val x = slot * k + slot / 2 - 9
            drawRect(Brush.horizontalGradient(listOf(colorHex(0xe9dcc0), colorHex(0xfaf3e2), colorHex(0xcdbd9c)), x, x + 18), Offset(x, 0f), Size(18f, h * 0.3f))
        }
        drawRect(colorHex(0xc9744a), size = Size(w, 26f))
        val tiles = 30 * 8 + 29 * 6
        val x0 = (w - tiles) / 2
        clipPath(Path().apply { addRect(Rect(0f, 0f, w, 26f)) }) {
            for (k in 0 until 30) drawRoundRect(colorHex(0xa85a36), Offset(x0 + k * 14f, 0f), Size(8f, 26f), CornerRadius(4f))
        }
        drawRect(Brush.verticalGradient(listOf(colorHex(0x7cbf5c), colorHex(0x5a9e43)), h * 0.24f, h), Offset(0f, h * 0.24f), Size(w, h * 0.76f))
        for (k in 0 until 8) drawTextPt(measurer, if (k % 2 == 0) "🌹" else "🌿", sysFont(20f), Offset(w * (0.06f + k * 0.125f), h * 0.255f))
    }
}

@Composable
private fun SSPlayArea(model: SynonymSnakeModel) {
    val density = LocalDensity.current.density
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HUDSpace(52f)
        SSBanner(model)
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).padding(top = 8.dp, bottom = 12.dp)) {
            val gw = maxWidth.value
            val cell = min(gw / model.cols, maxHeight.value / model.rows)
            val w = cell * model.cols
            val h = cell * model.rows
            val ox = (gw - w) / 2
            fun center(c: SSCell) = Offset(ox + (c.col + 0.5f) * cell, (c.row + 0.5f) * cell)
            var swiped by remember { mutableStateOf(false) }
            Box(
                Modifier.size(gw.dp, h.dp)
                    .semantics { contentDescription = "Vipera the snake" }
                    .pointerInput(cell, ox) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var last = down.position
                            swiped = false
                            while (true) {
                                val e = awaitPointerEvent()
                                val c = e.changes.firstOrNull { it.id == down.id } ?: break
                                last = c.position
                                if (!c.pressed) break
                                val t = (c.position - down.position) / density
                                if (!swiped && max(abs(t.x), abs(t.y)) > 22) {
                                    swiped = true
                                    if (abs(t.x) > abs(t.y)) model.steer(if (t.x > 0) SSDir.right else SSDir.left)
                                    else model.steer(if (t.y > 0) SSDir.down else SSDir.up)
                                }
                            }
                            if (!swiped) model.snake.firstOrNull()?.let { head ->
                                val hp = Offset(ox + (head.col + 0.5f) * cell, (head.row + 0.5f) * cell)
                                model.tapSteer((last.x / density - hp.x) / cell, (last.y / density - hp.y) / cell)
                            }
                            swiped = false
                        }
                    },
            ) {
                // hedge border + checker lawn
                // (unbounded: the hedge is 16 pt bigger than the play box, as SwiftUI's ZStack lets it be)
                Box(Modifier.offset((ox - 8).dp, (-8).dp).wrapContentSize(Alignment.TopStart, unbounded = true).size((w + 16).dp, (h + 16).dp)
                    .dropShadow(RoundedCornerShape(22.dp), Color.Black.opacity(0.3f), 6.dp, y = 4.dp)
                    .drawBehind { drawRoundRect(colorHex(0x2f6b2a), cornerRadius = CornerRadius(22 * density)) })
                PtCanvas(Modifier.size(gw.dp, h.dp)) {
                    clipPath(Path().apply { addRoundRect(RoundRect(0f, 0f, gw, h, CornerRadius(16f))) }) {
                        for (r in 0 until model.rows) for (c in 0 until model.cols) {
                            val p = center(SSCell(c, r))
                            drawRect(colorHex(if ((r + c) % 2 == 0) 0x8fd06a else 0x80c35c), Offset(p.x - cell / 2, p.y - cell / 2), Size(cell, cell))
                        }
                        for (k in 0 until ((w + h) * 2 / 22).toInt()) {
                            val t = k * 22f
                            val pt = when {
                                t < w -> Offset(ox + t, -4f)
                                t < w + h -> Offset(ox + w + 4, t - w)
                                t < 2 * w + h -> Offset(ox + w - (t - w - h), h + 4)
                                else -> Offset(ox - 4, h - (t - 2 * w - h))
                            }
                            drawCircle(colorHex(0x3d8a35), 9f, pt)
                        }
                    }
                }
                // Foods (every food this set has shown; the gone ones animate out)
                val ever = remember(model.runID) { mutableStateListOf<SSFood>() }
                for (f in model.foods) if (ever.none { it.id == f.id }) ever.add(f)
                val live = model.foods.map { it.id }.toSet()
                if (ever.size > 40) ever.removeAll { it.id !in live }
                for (f in ever.toList()) androidx.compose.runtime.key(f.id) {
                    val p = center(f.cell)
                    val half = if (model.pictures) cell / 2 else cell * 0.8f
                    val asked = model.asking?.id == f.id
                    val ask by animateFloatAsState(if (asked) 1f else 0f, swiftSpring(0.28, 0.8), label = "ask")
                    androidx.compose.animation.AnimatedVisibility(f.id in live, Modifier.position(min(max(p.x, ox + half), ox + w - half), p.y),
                        enter = fadeIn(swiftSpring(0.3, 0.7)) + scaleIn(swiftSpring(0.3, 0.7)),
                        exit = fadeOut(swiftSpring(0.3, 0.7)) + scaleOut(swiftSpring(0.3, 0.7))) {
                        Box(Modifier.graphicsLayer { val s = 1 + 0.12f * ask; scaleX = s; scaleY = s }) {
                            SSFoodView(f, model.pictures, cell, paused = model.phase != ArcadeModel.Phase.playing)
                            if (ask > 0.01f) Canvas(Modifier.matchParentSize()) {
                                val k = density
                                val r = CornerRadius(size.height / 2)
                                drawRoundRect(colorHex(0xffe27a).opacity(0.5f * ask), Offset(-4 * k, -4 * k), Size(size.width + 8 * k, size.height + 8 * k), CornerRadius(size.height / 2 + 4 * k), style = Stroke(6 * k))
                                drawRoundRect(colorHex(0xffe27a).opacity(ask), Offset(2 * k, 2 * k), Size(size.width - 4 * k, size.height - 4 * k), r, style = Stroke(4 * k))
                            }
                        }
                    }
                }
                // The snake (glides between grid steps)
                val t = rememberGameTime(model.phase)
                Canvas(Modifier.size(gw.dp, h.dp).graphicsLayer()) {
                    // Clipped to the board: a snake crossing a wrapping edge never draws over the hedge.
                    val board = androidx.compose.ui.graphics.Path().apply {
                        addRoundRect(androidx.compose.ui.geometry.RoundRect(ox * density, 0f, (ox + w) * density, h * density, CornerRadius(16 * density)))
                    }
                    clipPath(board) { scale(density, density, Offset.Zero) { drawSnake(model, t.value, cell, ::center) } }
                }
                // "Listen!" over Vipera's head while the new sign is read
                val head = model.snake.firstOrNull()
                androidx.compose.animation.AnimatedVisibility(model.listening && model.phase == ArcadeModel.Phase.playing && head != null,
                    Modifier.position(head?.let { min(max(center(it).x, ox + 70), ox + w - 70) } ?: 0f,
                        head?.let { val hp = center(it); if (hp.y < cell * 1.5f) hp.y + cell * 0.9f else hp.y - cell * 0.9f } ?: 0f),
                    enter = fadeIn(), exit = fadeOut()) {
                    Box(Modifier.drawBehind { drawRoundRect(colorHex(0x2f6b2a).opacity(0.9f), cornerRadius = CornerRadius(size.height / 2)) }
                        .padding(horizontal = 14.dp, vertical = 6.dp)) {
                        LuText("👂 Listen!", luFont(18f, Heavy), colorHex(0xfff3c4), maxLines = 1)
                    }
                }
                for (p in model.pops) androidx.compose.runtime.key(p.id) {
                    LibraryBurst(Modifier.position(center(p.cell)), if (p.good) listOf("✨", "⭐️", "✨", "🌟", "✨") else listOf("💥", "🤢", "💥"))
                }
                // Nose to a food, Vipera asks: the card sits at the board's far end from the food.
                val shownAsk = remember { arrayOfNulls<SSFood>(1) }
                model.asking?.let { shownAsk[0] = it }
                val af = shownAsk[0]
                androidx.compose.animation.AnimatedVisibility(model.asking != null && model.phase == ArcadeModel.Phase.playing,
                    Modifier.position(ox + w / 2, if ((af?.cell?.row ?: 0) < model.rows / 2) h - 62 else 62f),
                    enter = fadeIn(swiftSpring(0.28, 0.8)) + scaleIn(swiftSpring(0.28, 0.8), 0.85f),
                    exit = fadeOut(swiftSpring(0.28, 0.8)) + scaleOut(swiftSpring(0.28, 0.8), 0.85f)) {
                    if (af != null) SSAskCard(model, af, min(w - 16, 330f))
                }
            }
        }
    }
}

/** The snake: one thick, rounded, striped tube that glides between grid steps, and a head with eyes
 *  (happy squint on a good bite, queasy green on a bad one) and a flicking tongue. Points. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSnake(model: SynonymSnakeModel, now: Double, cell: Float, center: (SSCell) -> Offset) {
    val body = model.snake
    val prev = model.prevSnake
    if (body.isEmpty()) return
    val f = min(1.0, max(0.0, (now - model.stepAt) / max(0.05, model.stepTime * 0.9))).toFloat()
    val pts = body.indices.map { i ->
        val to = center(body[i])
        val from = center(if (i in prev.indices) prev[i] else body[i])
        if (abs(to.x - from.x) > cell * 1.5f || abs(to.y - from.y) > cell * 1.5f) to
        else Offset(from.x + (to.x - from.x) * f, from.y + (to.y - from.y) * f)
    }
    val runs = mutableListOf(mutableListOf(pts[0]))
    for (i in 1 until pts.size) {
        val dx = pts[i].x - pts[i - 1].x
        val dy = pts[i].y - pts[i - 1].y
        if (hypot(dx, dy) > cell * 1.5f) {
            val sx = if (abs(dx) > cell * 1.5f) (if (dx > 0) 1f else -1f) else 0f
            val sy = if (abs(dy) > cell * 1.5f) (if (dy > 0) 1f else -1f) else 0f
            runs.last().add(Offset(pts[i - 1].x - sx * cell * 0.5f, pts[i - 1].y - sy * cell * 0.5f))
            runs.add(mutableListOf(Offset(pts[i].x + sx * cell * 0.5f, pts[i].y + sy * cell * 0.5f)))
        }
        runs.last().add(pts[i])
    }
    val sick = model.mood < 0
    val skin = colorHex(if (sick) 0xa8b84a else 0x3f9a4a)
    val belly = colorHex(if (sick) 0xd8e08a else 0xf2d66b)
    for (run in runs) {
        val p = Path()
        if (run.size == 1) p.addOval(Rect(run[0].x - 1, run[0].y - 1, run[0].x + 1, run[0].y + 1))
        else { p.moveTo(run[0].x, run[0].y); for (q in run.drop(1)) p.lineTo(q.x, q.y) }
        drawPath(p, Color.Black.opacity(0.18f), style = Stroke(cell * 0.62f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(p, skin, style = Stroke(cell * 0.56f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(p, belly, style = Stroke(cell * 0.16f, cap = StrokeCap.Round, join = StrokeJoin.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(cell * 0.22f, cell * 0.2f))))
    }
    val h = pts[0]
    val a = model.heading
    val dx = cos(a)
    val dy = sin(a)
    val r = cell * 0.4f
    if ((now * 3).toLong() % 3 == 0L || model.mood > 0) {
        val tip = Offset(h.x + dx * r * 1.9f, h.y + dy * r * 1.9f)
        val tong = Path().apply {
            moveTo(h.x + dx * r * 0.9f, h.y + dy * r * 0.9f); lineTo(tip.x, tip.y)
            moveTo(tip.x, tip.y); lineTo(tip.x + (dx - dy) * 5, tip.y + (dy + dx) * 5)
            moveTo(tip.x, tip.y); lineTo(tip.x + (dx + dy) * 5, tip.y + (dy - dx) * 5)
        }
        drawPath(tong, colorHex(0xd8344a), style = Stroke(2.5f, cap = StrokeCap.Round))
    }
    drawCircle(skin, r, h)
    for (s in listOf(-1f, 1f)) {
        val e = Offset(h.x + dx * r * 0.35f - dy * r * 0.5f * s, h.y + dy * r * 0.35f + dx * r * 0.5f * s)
        val er = r * 0.36f
        drawCircle(Color.White, er, e)
        if (model.mood > 0) {
            val arc = Path().apply { arcTo(Rect(e.x - er * 0.6f, e.y - er * 0.6f, e.x + er * 0.6f, e.y + er * 0.6f), 200f, 140f, true) }
            drawPath(arc, Color.Black, style = Stroke(2.5f))
        } else {
            val pr = er * (if (model.mood < 0) 0.35f else 0.55f)
            drawCircle(Color.Black, pr, Offset(e.x + dx * er * 0.3f, e.y + dy * er * 0.3f))
        }
    }
}

@Composable
private fun SSBanner(model: SynonymSnakeModel) {
    val set = model.round.set
    val heading = when (model.round.mode) {
        SSMode.pictures -> "EAT ALL THE"
        SSMode.same -> "EAT WORDS THAT MEAN"
        SSMode.opposite -> "EAT THE OPPOSITES OF"
        SSMode.root -> "EAT WORDS FROM THE ROOT"
        SSMode.shades -> "IN ORDER, MILDEST FIRST:"
    }
    Box(Modifier.fillMaxWidth().heightIn(min = 70.dp).parchment(16f).padding(horizontal = 14.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
        Row(Modifier.fillMaxWidth().alpha(if (model.lesson == null) 1f else 0f), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                LuText(heading, luFont(13f, Heavy).tracking(1.6f), colorHex(0x6a4a22))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (model.round.mode != SSMode.root) LuText(set.hint, sysFont(30f))
                    LuText(set.target, luSerif(28f, FontWeight.Black), colorHex(if (model.round.mode == SSMode.opposite) 0xb0371c else 0x2a5a1c),
                        Modifier.weight(1f, fill = false), maxLines = 1, minimumScaleFactor = 0.7f)
                    if (model.round.mode == SSMode.root) LuText("= " + set.hint, luFont(18f, Heavy), colorHex(0x2a1d10), Modifier.weight(1f, fill = false), maxLines = 1, minimumScaleFactor = 0.75f)
                    if (model.round.mode == SSMode.shades) {
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                            for (k in set.good.indices) {
                                if (k > 0) LuText("<", luFont(14f, Heavy), colorHex(0x6a4a22))
                                val done = k < model.shadeStep
                                Box(Modifier.drawBehind { drawRoundRect(colorHex(if (done) 0x2f6b2a else 0xe9d6b0), cornerRadius = CornerRadius(size.height / 2)) }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)) {
                                    LuText(if (done) set.good[k] else "?", luFont(13f, Heavy), colorHex(if (done) 0xfff3c4 else 0x6a4a22), maxLines = 1, minimumScaleFactor = 0.8f)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.width(0.dp))   // iOS's Spacer(minLength: 0): one more spaced gap
            if (model.combo >= 2 && model.lesson == null) {
                Box(Modifier.drawBehind { drawRoundRect(colorHex(0x2f6b2a), cornerRadius = CornerRadius(size.height / 2)) }.padding(horizontal = 8.dp, vertical = 3.dp)) {
                    LuText("×${model.combo}", luFont(16f), colorHex(0xfff3c4), maxLines = 1)
                }
            }
            LibrarySpeakerButton(size = 44f) { LibraryVoice.say(model.sayCue) }
        }
        val shown = remember { arrayOfNulls<String>(1) }
        model.lesson?.let { shown[0] = it }
        androidx.compose.animation.AnimatedVisibility(model.lesson != null,
            enter = fadeIn(swiftSpring(0.3, 0.6)) + scaleIn(swiftSpring(0.3, 0.6), 0.8f), exit = fadeOut(snap())) {
            shown[0]?.let { LibRich(libMarked(it, 0x2a1d10, 0xb0371c), luFont(17f, Heavy), Modifier.fillMaxWidth(), maxLines = 2, minimumScaleFactor = 0.75f, align = TextAlign.Center) }
        }
    }
}

@Composable
private fun SSFoodView(food: SSFood, picture: Boolean, cell: Float, paused: Boolean) {
    // The bob runs only in play (a paused game draws no frames); read in the layer, not composition.
    val bob = if (!LudusMotion.reduced && !paused) rememberInfiniteTransition(label = "bob").animateFloat(0f, 1f,
        infiniteRepeatable(tween(900, easing = com.timpsonlyceum.ludus.core.SwiftEaseInOut), RepeatMode.Reverse), label = "b") else null
    Box(Modifier.graphicsLayer { val s = 0.96f + 0.08f * (bob?.value ?: 0f); scaleX = s; scaleY = s }) {
        if (picture) {
            Box(Modifier.size((cell * 0.96f).dp)
                .dropShadow(androidx.compose.foundation.shape.CircleShape, Color.Black.opacity(0.25f), 2.dp, y = 2.dp)
                .drawBehind { drawCircle(colorHex(0xfdf6e3)) }, contentAlignment = Alignment.Center) {
                LuText(food.word, sysFont(cell * 0.7f), maxLines = 1)
            }
        } else {
            Box(Modifier.size((cell * 1.6f).dp, (cell * 0.68f).dp)
                .dropShadow(RoundedCornerShape(50), Color.Black.opacity(0.25f), 2.dp, y = 2.dp)
                .drawBehind {
                    val k = density
                    val r = CornerRadius(size.height / 2)
                    drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xfffaf0), colorHex(0xf0e2c0))), cornerRadius = r)
                    drawRoundRect(colorHex(0x6a4a22).opacity(0.6f), Offset(k, k), Size(size.width - 2 * k, size.height - 2 * k), CornerRadius(size.height / 2 - k), style = Stroke(2 * k))
                }.padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                LuText(food.word, luFont(max(14f, min(18f, cell * 0.3f))), colorHex(0x2a1d10), maxLines = 1, minimumScaleFactor = 0.6f)
            }
        }
    }
}

/** Vipera's question with her nose at a food: eat it, or leave it? */
@Composable
private fun SSAskCard(model: SynonymSnakeModel, food: SSFood, width: Float) {
    Column(Modifier.width(width.dp).parchment(16f).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.tap("Say it") { LibraryVoice.say(model.spoken(food.word)) }, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            LibRich(rich {
                run("Eat ", luFont(20f, Heavy), colorHex(0x2a1d10))
                run(food.word, if (model.pictures) sysFont(30f) else luFont(22f, FontWeight.Black), colorHex(0x2a5a1c))
                run("?", luFont(20f, Heavy), colorHex(0x2a1d10))
            }, luFont(20f, Heavy), Modifier.weight(1f, fill = false), maxLines = 1, minimumScaleFactor = 0.7f)
            Symbol("speaker.wave.2.fill", 14f, colorHex(0x6a4a22), weight = FontWeight.Bold)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SSChoice("😋  Yum!", 0x3f9a4a, "snake.yum", Modifier.weight(1f)) { model.answer(true) }
            SSChoice("✋  Leave it", 0xb0371c, "snake.leave", Modifier.weight(1f)) { model.answer(false) }
        }
    }
}

@Composable
private fun SSChoice(label: String, color: Int, tag: String, modifier: Modifier, act: () -> Unit) {
    Box(modifier.heightIn(min = 46.dp).drawBehind { drawRoundRect(colorHex(color), cornerRadius = CornerRadius(12 * density)) }
        .tap(label, onClick = act).testTag(tag), contentAlignment = Alignment.Center) {
        LuText(label, luFont(18f, Heavy), Color.White, maxLines = 1)
    }
}
