package com.timpsonlyceum.ludus.games.forum

import com.timpsonlyceum.ludus.core.botPick
import com.timpsonlyceum.ludus.core.LudusDice
import com.timpsonlyceum.ludus.core.diceShuffled
import com.timpsonlyceum.ludus.core.dicePick
import com.timpsonlyceum.ludus.core.plainDisabled
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.AnswerMark
import com.timpsonlyceum.ludus.core.AnswerVerdict
import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.core.Haptics
import com.timpsonlyceum.ludus.core.Heavy
import com.timpsonlyceum.ludus.core.LibraryVoice
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.LudusMotion
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.core.PtCanvas
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.SfxKind
import com.timpsonlyceum.ludus.core.Symbol
import com.timpsonlyceum.ludus.core.answerMark
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.rounded
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tap
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.HUDSpace
import com.timpsonlyceum.ludus.kit.LibrarySpeakerButton
import com.timpsonlyceum.ludus.kit.libHash
import com.timpsonlyceum.ludus.kit.shellFrame
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

// MARK: - Caesar's Wheel (CaesarWheelView.swift · Forum · History)
//
// A secret message from Caesar arrives in code, in his command tent by lamplight. Turn the cipher
// wheel (drag it round, or tap ↺ ↻) so the real letters line up under the code letters, then say
// what the message says. Outer ring = CODE letters, inner disc = REAL letters; the key is where the
// inner A sits (A→D = shift 3).

// MARK: Cipher

private const val cwAlphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"

private fun cwIndex(c: Char): Int? = cwAlphabet.indexOf(c).takeIf { it >= 0 }
private fun cwLetter(i: Int): Char = cwAlphabet[((i % 26) + 26) % 26]

/** Shift every letter by `k` (spaces etc. stay put). */
private fun caesar(s: String, k: Int): String = s.map { c -> cwIndex(c)?.let { cwLetter(it + k) } ?: c }.joinToString("")

/** True when `b` is some Caesar shift of `a`. */
private fun isShift(a: String, b: String): Boolean {
    if (a.length != b.length) return false
    var k: Int? = null
    for (idx in a.indices) {
        val x = a[idx]
        val y = b[idx]
        val i = cwIndex(x)
        val j = cwIndex(y)
        if (i != null && j != null) {
            val d = ((j - i) % 26 + 26) % 26
            if (k != null && k != d) return false
            k = d
        } else if (i == null && j == null) {
            if (x != y) return false
        } else return false
    }
    return true
}

/** The letter pattern of a message: each letter numbered by first appearance, spaces kept. */
private fun cwPattern(s: String): List<Int> {
    val seen = HashMap<Char, Int>()
    val out = ArrayList<Int>()
    for (c in s) {
        if (c == ' ') { out.add(-1); continue }
        val i = seen[c]
        if (i != null) out.add(i) else { seen[c] = seen.size; out.add(seen[c]!!) }
    }
    return out
}

/** Code letters by how often they appear, commonest first. */
private fun cwTally(s: String): List<Pair<Char, Int>> {
    val n = HashMap<Char, Int>()
    for (c in s) if (cwIndex(c) != null) n[c] = (n[c] ?: 0) + 1
    return n.entries.sortedWith(compareByDescending<Map.Entry<Char, Int>> { it.value }.thenBy { it.key }).map { it.key to it.value }
}

// MARK: Content

private class CWWord(val word: String, val emoji: String?)

private fun cwWords(s: String): List<CWWord> = s.split(" ").filter { it.isNotEmpty() }.map { p ->
    val parts = p.split(":")
    CWWord(parts[0], if (parts.size > 1) parts[1] else null)
}

private val cwPic3 = cwWords("CAT:🐱 DOG:🐶 PIG:🐷 COW:🐮 BUS:🚌 SUN:☀️ HAT:🎩 BED:🛏️ FOX:🦊 BEE:🐝 EGG:🥚 CAR:🚗 OWL:🦉 ANT:🐜 BAT:🦇 HEN:🐔 CUP:☕️ KEY:🔑 BOX:📦 BUG:🐛 PIE:🥧 RAM:🐏 MAP:🗺️ TOE:🦶 SEE:👀")
private val cwPic4 = cwWords("FISH:🐟 BEAR:🐻 FROG:🐸 DUCK:🦆 LION:🦁 MOON:🌙 STAR:⭐️ CAKE:🎂 SHIP:🚢 BOOK:📖 TREE:🌳 BOAT:⛵️ MILK:🥛 GOAT:🐐 DEER:🦌 WOLF:🐺 KITE:🪁 BELL:🔔 DRUM:🥁 CRAB:🦀 RAIN:🌧️ LEAF:🍃 CORN:🌽 SOCK:🧦 SEAL:🦭 FOOT:🦶 BOOT:🥾 SEED:🌱 BALL:⚽️ DOLL:🪆 ROOF:🏠 WOOD:🪵 SHELL:🐚")
private val cwPic5 = cwWords("HORSE:🐎 TIGER:🐯 SNAKE:🐍 APPLE:🍎 CROWN:👑 SWORD:🗡️ WHALE:🐋 SHEEP:🐑 MOUSE:🐭 ZEBRA:🦓 CAMEL:🐫 HOUSE:🏠 TRAIN:🚂 GRAPE:🍇 LEMON:🍋 PIZZA:🍕 ROBOT:🤖 EAGLE:🦅 SHARK:🦈 PANDA:🐼 KOALA:🐨 TRUCK:🚚 BREAD:🍞 CHAIR:🪑 HEART:❤️ CLOUD:☁️ CHEESE:🧀 GREEN:🟢 SLEEP:😴 QUEEN:👸 SPOON:🥄 SHEET:🛏️")
private val cwRoman = cwWords("ROME ARMY GOLD WALL ROAD CAMP GATE FORT HILL SPEAR TENT SHIELD LEGION ARROW RIVER TOWER BRIDGE CHARIOT SENATE TEMPLE FORUM")
private val cwPhrases = listOf(
    "MEET AT DAWN", "HOLD THE BRIDGE", "SEND MORE GRAIN", "MARCH TO ROME", "CROSS THE RIVER",
    "GUARD THE GATE", "BRING THE HORSES", "WAIT FOR ME", "HIDE THE GOLD", "LIGHT THE FIRES",
    "ROME IS SAFE", "ATTACK AT NOON", "BUILD A ROAD", "FEED THE HORSES", "SAIL AT NIGHT",
    "STAY ON THE HILL", "THE EAGLE FLIES", "OPEN THE GATES", "COUNT THE SHIPS", "REST AT CAMP",
    "RAIN IS COMING", "BRING MORE BREAD", "WE WON THE RACE", "LOCK THE DOOR",
    "FIND THE SHIP", "MEET AT NOON", "HOLD THE HILL", "GUARD THE ROAD", "WATCH THE RIVER",
    "CLOSE THE GATES", "BRING THE SHIPS", "FEED THE TROOPS", "WAIT AT CAMP", "SAIL AT DAWN",
)
/** Long messages for the no-key frequency puzzles; each has E as its single commonest letter. */
private val cwLongMessages = listOf(
    "THE ENEMY SLEEPS HERE", "SEND THE SEVENTH LEGION", "MEET ME BESIDE THE TREE",
    "THE FLEET RETURNS AT EVENING", "KEEP THE GEESE IN THE PEN", "THE ELEPHANTS NEED WATER",
    "SEVEN SHIPS ENTER THE BAY", "BEWARE THE STEEP HILL", "THE GENERAL NEEDS MORE BREAD",
    "DEFEND THE EASTERN GATE", "THE RIVER RISES EVERY EVENING", "KEEP THE EAGLE SECRET",
    "WE SEE THE ENEMY RETREAT", "THESE STREETS ARE EMPTY", "THE SENATE MEETS AT SEVEN",
    "LEAVE THE GREEN TENTS", "FEED THE SHEEP AT DAWN", "THE EMPEROR SEES EVERYTHING",
    "THREE GREEDY GEESE ESCAPED",
)

private enum class CWMode { decode, encode }
private enum class CWAnswer { pick, spell, crack, setKey }

private class CWChoice(val text: String, val emoji: String?)

private class CWPuzzle(
    val mode: CWMode, val answerBy: CWAnswer, val plain: String, val shift: Int,
    val told: Boolean, val live: Boolean, val glow: Boolean, val turnHint: Boolean,
    val choices: List<CWChoice>, val correct: Int,
) {
    val coded: String get() = caesar(plain, shift)
    val shown: String get() = if (mode == CWMode.decode) coded else plain
    val answer: String get() = if (mode == CWMode.decode) plain else coded
    val spellLetters: List<Char> get() = answer.filter { it != ' ' }.toList()
    val pictured: Boolean get() = choices.any { it.emoji != null }
    val byWheel: Boolean get() = answerBy == CWAnswer.crack || answerBy == CWAnswer.setKey
}

// MARK: Generator

private object CWGen {
    fun puzzle(k: Int, d: Double, n: Int, spell: Boolean, avoid: String?): CWPuzzle {
        val words = if (d < 1.8) cwPic3 else if (d < 3) cwPic3 + cwPic4 else cwPic4 + cwPic5
        return when (k) {
            0 -> {
                val shift = if (d < 1.7) 1 else if (d < 2.6) LudusDice.int(1..2) else listOf(3, 3, 3, 1, 2).dicePick()!!
                decode(words, shift, told = true, live = true, glow = true, n = n, pics = true, hint = d < 3.5, spell = spell, avoid = avoid)
            }
            1 -> decode(cwPic4 + cwPic5, LudusDice.int(1..25), told = false, live = true, glow = true, n = n, pics = true, hint = false, spell = spell, avoid = avoid)
            2 -> {
                val ans = phrasePool.filter { it.word != avoid }.dicePick()!!
                CWPuzzle(CWMode.decode, CWAnswer.setKey, ans.word, LudusDice.int(1..25), told = false, live = true, glow = false, turnHint = false, choices = emptyList(), correct = 0)
            }
            3 -> encode(cwPic4 + cwPic5, LudusDice.int(4..12), max(3, n), spell, avoid)
            4 -> decode(cwPic4 + cwPic5 + cwRoman, LudusDice.int(4..22), told = true, live = false, glow = false, n = n, pics = false, hint = false, spell = spell, avoid = avoid)
            5 -> if (LudusDice.coin())
                decode(phrasePool, LudusDice.int(2..24), told = true, live = false, glow = false, n = n, pics = false, hint = false, spell = true, avoid = avoid)
            else encode(phrasePool, LudusDice.int(2..24), n, true, avoid)
            else -> crack(avoid)
        }
    }

    val phrasePool = cwPhrases.map { CWWord(it, null) }

    fun mates(w: CWWord, pool: List<CWWord>): List<CWWord> {
        val p = cwPattern(w.word)
        return pool.filter { it.word != w.word && cwPattern(it.word) == p && !isShift(w.word, it.word) }
    }

    fun decode(pool: List<CWWord>, shift: Int, told: Boolean, live: Boolean, glow: Boolean, n: Int,
               pics: Boolean, hint: Boolean, spell: Boolean, avoid: String?): CWPuzzle {
        val fresh = pool.filter { it.word != avoid }
        if (spell) {
            val ans = fresh.dicePick()!!
            return CWPuzzle(CWMode.decode, CWAnswer.spell, ans.word, shift, told, live = false, glow = glow,
                turnHint = hint && told && shift <= 3, choices = emptyList(), correct = 0)
        }
        var want = n
        var candidates: List<CWWord> = emptyList()
        while (want > 2) {
            candidates = fresh.filter { mates(it, pool).size >= want - 1 }
            if (candidates.isNotEmpty()) break
            want -= 1
        }
        if (candidates.isEmpty()) { candidates = fresh.filter { mates(it, pool).isNotEmpty() }; want = 2 }
        val ans = candidates.dicePick()!!
        val picks = listOf(ans) + mates(ans, pool).diceShuffled().take(want - 1)
        val choices = picks.map { CWChoice(it.word, if (pics) it.emoji else null) }.diceShuffled()
        return CWPuzzle(CWMode.decode, CWAnswer.pick, ans.word, shift, told, live, glow,
            turnHint = hint && told && shift <= 3, choices = choices, correct = choices.indexOfFirst { it.text == ans.word })
    }

    fun encode(pool: List<CWWord>, shift: Int, n: Int, spell: Boolean, avoid: String?): CWPuzzle {
        val ans = pool.filter { it.word != avoid }.dicePick()!!
        val right = caesar(ans.word, shift)
        if (spell) {
            return CWPuzzle(CWMode.encode, CWAnswer.spell, ans.word, shift, told = true, live = false, glow = false,
                turnHint = false, choices = emptyList(), correct = 0)
        }
        val opts = arrayListOf(right)
        for (k in listOf(shift + 1, shift - 1, -shift, shift + 2, shift - 2)) {
            if (opts.size >= n) break
            val s = caesar(ans.word, k)
            if (s !in opts && s != ans.word) opts.add(s)
        }
        val choices = opts.diceShuffled().map { CWChoice(it, null) }
        return CWPuzzle(CWMode.encode, CWAnswer.pick, ans.word, shift, told = true, live = false, glow = false,
            turnHint = false, choices = choices, correct = choices.indexOfFirst { it.text == right })
    }

    fun crack(avoid: String?): CWPuzzle {
        val m = cwLongMessages.filter { it != avoid }.dicePick()!!
        return CWPuzzle(CWMode.decode, CWAnswer.crack, m, LudusDice.int(3..23), told = false, live = false, glow = false,
            turnHint = false, choices = emptyList(), correct = 0)
    }

    fun selfCheck() {
        val problems = ArrayList<String>()
        var count = 0
        for (m in cwLongMessages) {
            val t = cwTally(m)
            if (t.firstOrNull()?.first != 'E' || (t.size > 1 && t[1].second >= t[0].second)) problems.add("E not commonest: $m")
        }
        for (k in 0..6) for (spell in listOf(false, true)) repeat(800) {
            val d = Random.nextDouble(1.0, 11.0)
            val n = (2..4).random()
            val p = puzzle(k, d, n, spell, null); count += 1
            var ok = p.shift % 26 != 0 && caesar(p.coded, -p.shift) == p.plain
            if (p.answerBy == CWAnswer.pick) {
                val texts = p.choices.map { it.text }
                ok = ok && texts.toSet().size == texts.size && p.correct >= 0 && texts[p.correct] == p.answer && texts.size >= 2
                    && texts.all { cwPattern(it) == cwPattern(p.answer) }
                ok = when (p.mode) {
                    CWMode.decode -> ok && texts.indices.all { it == p.correct || !isShift(p.coded, texts[it]) }
                    CWMode.encode -> ok && texts.indices.all { it == p.correct || caesar(p.plain, p.shift) != texts[it] }
                }
            }
            if (p.answerBy == CWAnswer.spell) ok = ok && !p.live
            if (p.answerBy == CWAnswer.crack) ok = ok && cwTally(p.coded).firstOrNull()?.first == cwLetter(cwIndex('E')!! + p.shift)
            if (!ok) problems.add("K$k ${p.plain} k${p.shift} ${p.choices.map { it.text }}")
        }
        LudusDebug.log("CW-SELFCHECK puzzles=$count problems=${problems.size} ${problems.take(5)}")
    }
}

// MARK: Model

private class CaesarWheelModel : ArcadeModel(GameID.caesarWheel.rawValue) {
    sealed class Stage {
        object asking : Stage()
        object right : Stage()
        data class wrong(val i: Int) : Stage()
    }

    var puzzle by mutableStateOf(CWGen.puzzle(0, 1.0, 2, false, null))
    var stage by mutableStateOf<Stage>(Stage.asking)
    /** Wheel position in clicks (unbounded; snaps to whole). */
    var turn by mutableDoubleStateOf(0.0)
    /** How the wheel moves to `turn` (null = follow the finger); bumped with every change. */
    var turnSpring: Pair<Double, Double>? = null
    var turnSeq by mutableIntStateOf(0)
    var lit by mutableStateOf<Int?>(null)
    var read by mutableStateOf<Set<Int>>(emptySet())
    var typed by mutableStateOf<List<Char>>(emptyList())
    var puzzleNo by mutableIntStateOf(0)
    var unscrambled by mutableIntStateOf(Int.MAX_VALUE)
    var sealed by mutableStateOf(false)
    var scroll by mutableStateOf(false)
    var salute by mutableStateOf(false)
    /** The message board's frame in the shell's space (the view reports it), for the burst point. */
    var tilesFrame: Rect = Rect.Zero
    private var lastSaid = ""

    init {
        // ~11,000 puzzles: off the main thread, so the game (and the splash) aren't held up.
        if (LudusDebug.has("LUDUS_SELFCHECK")) Thread { CWGen.selfCheck() }.start()
    }

    override fun perLevel(level: Int): Int = if (level <= 3) 4 else (if (level <= 5) 3 else 2)
    override fun onBegin() { lastSaid = ""; next() }

    val rot: Int get() = ((turn.rounded().toInt() % 26) + 26) % 26
    val keyed: Boolean get() = rot == puzzle.shift

    fun partner(c: Char): Char {
        val i = cwIndex(c) ?: return c
        return cwLetter(if (puzzle.mode == CWMode.decode) i - rot else i + rot)
    }

    private fun setTurn(t: Double, spring: Pair<Double, Double>?) {
        turn = t; turnSpring = spring; turnSeq += 1
    }

    fun next() {
        val spell = chance(1.0, from = 4.6, to = 5.6)
        // DEBUG LUDUS_CW_KIND=0…6: always that puzzle kind (captures).
        val kind = LudusDebug.int("LUDUS_CW_KIND") ?: tier(listOf(1.0, 3.5, 4.8, 5.8, 7.0, 8.5, 9.2))
        val made = CWGen.puzzle(kind, d, rampInt(2, 4, to = 4.5), spell, puzzle.plain)
        puzzle = made
        stage = Stage.asking
        lit = null; read = emptySet(); typed = emptyList()
        unscrambled = Int.MAX_VALUE; sealed = false; scroll = false; salute = false
        puzzleNo += 1
        setTurn(0.0, 0.5 to 0.8)
        forumAfter(this, 0.35, { it.puzzleNo }) { m ->
            val line = m.jobLine
            if (line != m.lastSaid || m.d < 3) { m.lastSaid = line; LibraryVoice.say(line) }
        }
    }

    val jobLine: String
        get() {
            val p = puzzle
            if (p.answerBy == CWAnswer.crack) return "No key this time! E is usually the most common letter. Turn E under the commonest code letter, then crack it."
            if (p.answerBy == CWAnswer.setKey) return "Find the key! Turn until the bottom row makes words, then press read it."
            if (p.turnHint && p.shift == 1 && d < 2) return "Tap the turn button once, then tap what it says!"
            val answer = if (p.answerBy == CWAnswer.spell) "spell it" else "tap what it says"
            return when (p.mode) {
                CWMode.encode -> "Write ${p.plain.lowercase()} in code! Spell the code letters."
                CWMode.decode -> if (p.told) "Turn the wheel to the key, then $answer!"
                else if (p.glow) "Find the key! Turn until it glows, then $answer." else "Find the key! Turn until it makes words, then $answer."
            }
        }
    fun sayJob() = LibraryVoice.say(jobLine)

    fun drag(t: Double, spring: Pair<Double, Double>? = null) {
        if (!(phase == Phase.playing && stage == Stage.asking)) return
        val before = rot
        setTurn(t, spring)
        if (rot != before) { Haptics.tap(0.35); Sfx.play(SfxKind.tick, 0.6f); clickedTo() }
    }
    fun release() {
        val r = turn.rounded()
        if (r != turn) setTurn(r, 0.25 to 0.7)
    }
    fun step(dd: Int) {
        if (!(phase == Phase.playing && stage == Stage.asking)) return
        setTurn(turn.rounded() + dd, 0.3 to 0.65)
        Haptics.tap(0.35); Sfx.play(SfxKind.tick, 0.6f); clickedTo()
    }
    private fun clickedTo() {
        if (puzzle.glow && keyed) { Haptics.success(); Sfx.play(SfxKind.sparkle, 0.6f) }
    }

    fun tapTile(i: Int) {
        if (!(phase == Phase.playing && stage == Stage.asking)) return
        lit = i
        val c = puzzle.shown[i]
        if (cwIndex(c) != null) read = read + i
        Haptics.light()
    }

    fun choose(i: Int) {
        if (!(phase == Phase.playing && stage == Stage.asking && puzzle.answerBy == CWAnswer.pick)) return
        if (i == puzzle.correct) win() else lose(i)
    }

    fun type(c: Char) {
        if (!(phase == Phase.playing && stage == Stage.asking && puzzle.answerBy == CWAnswer.spell && typed.size < puzzle.spellLetters.size)) return
        typed = typed + c
        Sfx.play(SfxKind.pop, 0.5f); Haptics.light()
        if (typed.size == puzzle.spellLetters.size) {
            val n = puzzleNo
            Main.after(0.25) {
                if (phase == Phase.playing && puzzleNo == n && stage == Stage.asking) {
                    if (typed == puzzle.spellLetters) win() else lose(-1)
                }
            }
        }
    }
    fun backspace() {
        if (!(phase == Phase.playing && stage == Stage.asking && typed.isNotEmpty())) return
        typed = typed.dropLast(1)
        Haptics.light()
    }

    fun crack() {
        if (!(phase == Phase.playing && stage == Stage.asking && puzzle.byWheel)) return
        if (keyed) win() else lose(-1)
    }

    private fun win() {
        stage = Stage.right
        if (puzzle.byWheel) read = puzzle.shown.indices.toSet()
        if (tilesFrame.width > 0) burst(Offset(tilesFrame.center.x, tilesFrame.center.y))
        hit(if (puzzle.answerBy == CWAnswer.crack) 3 else if (puzzle.byWheel) 2 else 1)
        LibraryVoice.say(if (puzzle.byWheel) "Ave! It says: ${puzzle.plain.lowercase()}." else "Ave!")
        val n = puzzle.shown.count { cwIndex(it) != null }
        val step = min(0.08, 0.9 / max(1, n))
        unscrambled = 0
        for (k in 1..max(1, n)) {
            after(k * step) { m -> m.unscrambled = k; Sfx.play(SfxKind.tick, 0.55f) }
        }
        val done = max(1, n) * step
        after(done + 0.15) { m -> m.sealed = true; Sfx.play(SfxKind.thud); Haptics.success() }
        after(done + 0.45) { m -> m.scroll = true; m.salute = true; Sfx.play(SfxKind.sparkle, 0.7f) }
        after(max(if (puzzle.byWheel) 3.2 else 1.7, done + 1.8)) { it.next() }
    }

    private fun lose(i: Int) {
        stage = Stage.wrong(i)
        // Show the way: turn the wheel to the real key and read the whole thing out.
        setTurn(nearestTurn(puzzle.shift), 0.7 to 0.8)
        read = puzzle.shown.indices.toSet()
        val last = miss(delay = 3.2)
        val said = if (puzzle.mode == CWMode.decode) "It said: ${puzzle.plain.lowercase()}." else "In code it's ${puzzle.coded.map { it.toString() }.joinToString(" ")}."
        LibraryVoice.say(said)
        if (!last) after(3.4) { it.next() }
    }

    fun nearestTurn(k: Int): Double {
        val base = turn.rounded().toInt()
        val dd = ((k - base) % 26 + 39) % 26 - 13
        return (base + dd).toDouble()
    }

    private var botFor = -1
    private var botGood = true
    private var botKey = 0
    private var botSlipAt = 0
    override fun botAct(correct: Boolean) {
        if (stage != Stage.asking) return
        val p = puzzle
        if (botFor != puzzleNo) {
            botFor = puzzleNo; botGood = correct
            val wrongKey = !correct && (p.byWheel || (p.answerBy == CWAnswer.pick && LudusDice.botCoin()))
            botKey = if (wrongKey) (1..25).filter { it != p.shift }.botPick()!! else p.shift
            botSlipAt = LudusDice.botInt(0 until max(1, p.spellLetters.size))
        }
        if (rot != botKey && (p.answerBy != CWAnswer.spell || typed.isEmpty())) {
            if (p.told) {
                drag(nearestTurn(botKey), 0.6 to 0.8)
                release()
            } else {
                val gap = ((botKey - rot) % 26 + 39) % 26 - 13
                step(if (gap > 0) 1 else -1)
            }
            return
        }
        when (p.answerBy) {
            CWAnswer.pick -> choose(if (botGood) p.correct else p.choices.indices.filter { it != p.correct }.botPick()!!)
            CWAnswer.crack, CWAnswer.setKey -> crack()
            CWAnswer.spell -> {
                val want = p.spellLetters
                val k = typed.size
                if (k >= want.size) return
                type(if (botGood || k != botSlipAt) want[k] else cwAlphabet.filter { it != want[k] }.botPick()!!)
            }
        }
    }

    private fun after(s: Double, f: (CaesarWheelModel) -> Unit) {
        val n = puzzleNo
        Main.after(s) { if (phase == Phase.playing && puzzleNo == n) f(this) }
    }
}

// MARK: View

@Composable
fun CaesarWheelView(onClose: () -> Unit) {
    val model = remember { CaesarWheelModel() }
    ArcadeShell(model, GameID.caesarWheel.spec!!, accent = Lu.coral,
        onClose = { LibraryVoice.stop(); onClose() },
        backdrop = { CWTent() }) {
        Column(Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            HUDSpace(56f)
            CWHeader(model)
            Box {
                key(model.puzzleNo) { CWTiles(model, Modifier.shellFrame { model.tilesFrame = it }) }
                if (model.sealed) {
                    val s = remember { Animatable(0f) }
                    LaunchedEffect(Unit) { s.animateTo(1f, swiftSpring(0.3, 0.55)) }
                    CWSeal(Modifier.align(Alignment.BottomEnd).graphicsLayer {
                        translationX = 6 * density; translationY = 14 * density
                        val k = if (LudusMotion.reduced) 1f else 2.6f - 1.6f * s.value
                        scaleX = k; scaleY = k
                        alpha = s.value.coerceIn(0f, 1f)
                    })
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                val gw = maxWidth.value
                // Under a keyboard the wheel has the least room: one size on every phone (not the
                // screen's leftover), the turn buttons beside it rather than on its rim.
                val d = min(gw - 8, min(maxHeight.value, if (model.puzzle.answerBy == CWAnswer.spell) CW_SPELL_WHEEL else Float.MAX_VALUE))
                CWWheel(model, d)
                CWTurnButtons(model, d, gw)
                if (model.stage == CaesarWheelModel.Stage.right) {
                    CWScroll(if (model.puzzle.mode == CWMode.decode) model.puzzle.plain else model.puzzle.coded, model.scroll, min(gw - 16, 420f))
                }
            }
            key(model.puzzleNo) {
                when (model.puzzle.answerBy) {
                    CWAnswer.pick -> CWChoices(model)
                    CWAnswer.spell -> CWKeyboard(model)
                    CWAnswer.crack, CWAnswer.setKey -> CWCrackPanel(model)
                }
            }
        }
    }
    DisposableEffect(Unit) { onDispose { LibraryVoice.stop() } }
}

/** The messenger, the job and the key. */
@Composable
private fun CWHeader(model: CaesarWheelModel) {
    val p = model.puzzle
    val st = model.stage
    val face = when (st) {
        CaesarWheelModel.Stage.asking -> if (model.keyed && p.glow) ForumMood.happy else ForumMood.talk
        CaesarWheelModel.Stage.right -> ForumMood.cheer
        is CaesarWheelModel.Stage.wrong -> ForumMood.oops
    }
    val titleHex = when (st) {
        CaesarWheelModel.Stage.asking -> Lu.inkDark
        CaesarWheelModel.Stage.right -> 0x2f6a2a
        is CaesarWheelModel.Stage.wrong -> 0x9a3a1a
    }
    val bigTitle = p.turnHint && p.shift == 1 && model.d < 2 && st == CaesarWheelModel.Stage.asking
    val title = when (st) {
        CaesarWheelModel.Stage.right -> if (p.byWheel) "Cracked! It says…" else "Ave! You cracked it!"
        is CaesarWheelModel.Stage.wrong -> if (p.byWheel) "The key was A→${cwLetter(p.shift)}"
        else if (p.mode == CWMode.decode) "It said: ${p.plain}" else "In code: ${p.coded}"
        CaesarWheelModel.Stage.asking -> if (bigTitle) "Tap ↻ once!" else if (p.answerBy == CWAnswer.crack) "No key! Crack it with E"
        else if (p.mode == CWMode.encode) "Write ${p.plain} in code!" else if (p.told) "Turn the wheel to the key!" else "Find the key! Turn till it's a word"
    }
    val sub = if (st is CaesarWheelModel.Stage.wrong) {
        if (p.answerBy == CWAnswer.crack) {
            val top = cwTally(p.coded).firstOrNull()?.first ?: '?'
            "$top is the commonest code letter, so E→$top: a shift of ${p.shift}."
        } else "The key was A→${cwLetter(p.shift)} — a shift of ${p.shift}."
    } else if (p.answerBy == CWAnswer.crack) "E is usually the most common letter. Put E under the commonest code letter."
    else if (p.answerBy == CWAnswer.setKey) "Turn until the bottom row makes words, then press Read it!"
    else if (p.told && p.live && p.shift == 1) "Emperor Augustus wrote B for A — a shift of 1!"
    else if (p.told && p.live && p.shift == 3) "Julius Caesar wrote D for A — a shift of 3!"
    else if (p.mode == CWMode.encode) "Find each letter inside, read the code outside."
    else if (!p.told) (if (p.glow) "The wheel glows when the key is right." else "Turn until the bottom row makes sense.")
    else if (p.live) "The real words read out under the code." else "Tap each code letter to read it."
    val pop by animateFloatAsState(if (st == CaesarWheelModel.Stage.right && !LudusMotion.reduced) 1.1f else 1f, swiftSpring(0.3, 0.4), label = "pop")
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .dropShadow(RoundedCornerShape(16.dp), Color.Black.opacity(0.35f), 6.dp, 0.dp, 3.dp)
            .drawBehind {
                val k = density
                drawRoundRect(colorHex(0xf3e3c0), cornerRadius = CornerRadius(16 * k))
                drawRoundRect(colorHex(Lu.goldLine), Offset(k, k), Size(size.width - 2 * k, size.height - 2 * k), CornerRadius(15 * k), style = Stroke(2 * k))
            }
            .padding(end = 8.dp, top = 4.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        ForumPerson(Modifier.graphicsLayer { scaleX = pop; scaleY = pop }, mood = if (model.salute) ForumMood.happy else face,
            hat = ForumHat.helmet, tunic = 0xa82820, skin = 0xe8b88e, size = 70f, salute = model.salute)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (st == CaesarWheelModel.Stage.right) AnswerMark(AnswerVerdict.right, 22.dp)
                if (st is CaesarWheelModel.Stage.wrong) AnswerMark(AnswerVerdict.wrong, 22.dp)
                if (bigTitle) {
                    // iOS sets "↻" in SF's heavy arrow; Android's fallback glyph is a hairline: draw the arrow.
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LuText("Tap ", luFont(28f, Heavy), colorHex(titleHex), maxLines = 1)
                        Symbol("arrow.clockwise", 24f, colorHex(titleHex), weight = FontWeight.Black)
                        LuText(" once!", luFont(28f, Heavy), colorHex(titleHex), maxLines = 1)
                    }
                } else {
                    LuText(title, luFont(17f, Heavy), colorHex(titleHex), maxLines = 2, minimumScaleFactor = 0.7f)
                }
            }
            LuText(sub, luFont(13f, FontWeight.Bold), colorHex(0x6a5a48), maxLines = 2, minimumScaleFactor = 0.7f)
        }
        Spacer(Modifier.width(4.dp))   // iOS's Spacer(minLength: 4) in the spaced HStack
        if (p.told) {
            Column(
                Modifier
                    .semantics { contentDescription = "Key: A becomes ${cwLetter(p.shift)}" }
                    .drawBehind {
                        val k = density
                        drawRoundRect(colorHex(0x7a2a1a), cornerRadius = CornerRadius(12 * k))
                        drawRoundRect(colorHex(Lu.goldLine), Offset(k, k), Size(size.width - 2 * k, size.height - 2 * k), CornerRadius(11 * k), style = Stroke(2 * k))
                    }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                LuText("KEY", luFont(13f, Heavy).tracking(1.2f), colorHex(0xf3d9a8))
                LuText("A→${cwLetter(p.shift)}", luSerif(20f, FontWeight.Black), colorHex(Lu.gold))
                if (p.turnHint) Row(verticalAlignment = Alignment.CenterVertically) {
                    Symbol("arrow.clockwise", 11f, colorHex(Lu.mint), weight = FontWeight.Black)
                    LuText(" ${p.shift}", luFont(13f, Heavy), colorHex(Lu.mint), maxLines = 1)
                }
            }
        }
        LibrarySpeakerButton(size = 38f) { model.sayJob() }
    }
}

/** The message as letter tiles (tap one to light it and its partner on the wheel), and under them
 *  what the wheel reads them as. Long messages wrap onto up to three lines. */
@Composable
private fun CWTiles(model: CaesarWheelModel, modifier: Modifier) {
    val chars = model.puzzle.shown
    val ls: List<List<Pair<Int, Char>>> = run {
        if (chars.length <= 11) return@run listOf(chars.mapIndexed { i, c -> i to c })
        val words = arrayListOf(ArrayList<Pair<Int, Char>>())
        chars.forEachIndexed { i, c -> if (c == ' ') words.add(ArrayList()) else words.last().add(i to c) }
        val total = chars.length
        val target = if (total > 22) (total + 2) / 3 else (total + 1) / 2
        val out = arrayListOf(ArrayList<Pair<Int, Char>>())
        for (w in words) {
            val cur = out.last()
            if (cur.isNotEmpty() && cur.size + 1 + w.size > max(target, w.size) + 2) out.add(ArrayList())
            if (out.last().isNotEmpty()) out.last().add(-1 to ' ')
            out.last().addAll(w)
        }
        out
    }
    val h = if (ls.size > 2) 206 else if (ls.size > 1) 168 else 112
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(h.dp)
            .dropShadow(RoundedCornerShape(14.dp), Color.Black.opacity(0.4f), 6.dp, 0.dp, 3.dp)
            .drawBehind {
                val k = density
                drawRoundRect(colorHex(0x3a2616), cornerRadius = CornerRadius(14 * k))
                drawRoundRect(Brush.verticalGradient(listOf(colorHex(0x5a4224), colorHex(0x4a3418)), 6 * k, size.height - 6 * k),
                    Offset(6 * k, 6 * k), Size(size.width - 12 * k, size.height - 12 * k), CornerRadius(10 * k))
                drawRoundRect(colorHex(0x8a5a34), Offset(1.5f * k, 1.5f * k), Size(size.width - 3 * k, size.height - 3 * k), CornerRadius(12.5f * k), style = Stroke(3 * k))
            }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        val longest = ls.maxOfOrNull { it.size } ?: 1
        val cap = if (ls.size > 2) 30f else if (ls.size > 1) 34f else 46f
        val w = min(cap, (maxWidth.value - (longest - 1) * 4) / max(longest, 1))
        Column(verticalArrangement = Arrangement.spacedBy((if (ls.size > 2) 4 else 6).dp), horizontalAlignment = Alignment.CenterHorizontally) {
            for (line in ls) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for ((i, c) in line) {
                        if (c == ' ') Spacer(Modifier.width((w * 0.5f).dp)) else CWTile(model, i, c, w)
                    }
                }
            }
        }
    }
}

@Composable
private fun CWTile(model: CaesarWheelModel, i: Int, c: Char, w: Float) {
    val p = model.puzzle
    val showPartner = if (model.stage != CaesarWheelModel.Stage.asking) true
    else if (p.answerBy == CWAnswer.spell) model.lit == i else p.live || i in model.read
    val order = p.shown.take(i).count { cwIndex(it) != null }
    val settling = model.stage == CaesarWheelModel.Stage.right && model.unscrambled != Int.MAX_VALUE
    val scrambled = settling && order >= model.unscrambled
    val partner = if (scrambled) cwLetter((libHash(i * 31 + model.unscrambled, 7) * 26).toInt()) else model.partner(c)
    val pop = settling && order == model.unscrambled - 1
    val good = ((p.glow && model.keyed) || model.stage == CaesarWheelModel.Stage.right) && !scrambled
    val lit = model.lit == i
    val twin = p.answerBy == CWAnswer.crack && model.lit?.let { p.shown[it] == c } == true
    val codeHex = if (p.mode == CWMode.decode) Lu.coral else 0xefe4cc
    val k by animateFloatAsState(if (LudusMotion.reduced) 1f else (if (pop) 1.3f else (if (good) 1.08f else 1f)), swiftSpring(0.25, 0.5), label = "tile")
    Column(
        Modifier
            .semantics { contentDescription = "Code letter $c" + (if (showPartner && !scrambled) ", reads $partner" else "") }
            .testTag("cw.tile.$i")
            .tap { model.tapTile(i) },
        verticalArrangement = Arrangement.spacedBy(3.dp), horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(w.dp, (w * 1.05f).dp).drawBehind {
                val d = density
                drawRoundRect(colorHex(codeHex), cornerRadius = CornerRadius(8 * d))
                val lw = (if (lit || twin) 3f else 1.5f) * d
                drawRoundRect(colorHex(if (lit || twin) Lu.gold else Lu.line), Offset(lw / 2, lw / 2), Size(size.width - lw, size.height - lw),
                    CornerRadius(8 * d - lw / 2), style = Stroke(lw))
            },
            contentAlignment = Alignment.Center,
        ) {
            LuText(c.toString(), luSerif(w * 0.62f, FontWeight.Black), colorHex(if (p.mode == CWMode.decode) Lu.ink else Lu.inkDark))
        }
        Box(
            Modifier.size(w.dp, (w * 0.9f).dp)
                .graphicsLayer { scaleX = k; scaleY = k; alpha = if (scrambled) 0.55f else 1f }
                .drawBehind {
                    val d = density
                    drawRoundRect(colorHex(if (good) Lu.mint else 0x8a6a44), Offset(0.75f * d, 0.75f * d), Size(size.width - 1.5f * d, size.height - 1.5f * d),
                        CornerRadius(7.25f * d), style = Stroke(1.5f * d))
                },
            contentAlignment = Alignment.Center,
        ) {
            LuText(if (showPartner) partner.toString() else "?", luSerif(w * 0.6f, FontWeight.Black),
                colorHex(if (good) Lu.mint else (if (showPartner) Lu.gold else 0x8a6a44)))
        }
    }
}

/** The keyboard answer: slots for each letter of the answer and a QWERTY board of stone keys. */
@Composable
private fun CWKeyboard(model: CaesarWheelModel) {
    val p = model.puzzle
    val want = p.spellLetters
    val st = model.stage
    val shownAnswer = if (st is CaesarWheelModel.Stage.wrong) want else model.typed
    val rows = listOf("QWERTYUIOP", "ASDFGHJKL", "ZXCVBNM")
    val enabled = st == CaesarWheelModel.Stage.asking
    fun mended(k: Int): Boolean = st is CaesarWheelModel.Stage.wrong && !(k < model.typed.size && model.typed[k] == want[k])
    fun ink(k: Int): Int = when (st) {
        CaesarWheelModel.Stage.asking -> Lu.inkDark
        CaesarWheelModel.Stage.right -> 0x2f6a2a
        is CaesarWheelModel.Stage.wrong -> if (k < model.typed.size && model.typed[k] == want[k]) Lu.inkDark else 0x2f6a2a
    }
    Column(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                val k = density
                drawRoundRect(colorHex(0x4a2a14).opacity(0.92f), cornerRadius = CornerRadius(16 * k))
                drawRoundRect(colorHex(Lu.goldLine), Offset(k, k), Size(size.width - 2 * k, size.height - 2 * k), CornerRadius(15 * k), style = Stroke(2 * k))
            }
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(38.dp), contentAlignment = Alignment.Center) {
            val words = p.answer.split(" ").map { it.length }
            val n = want.size + max(0, words.size - 1) * 0.5f
            val w = min(30f, (maxWidth.value - (want.size + words.size) * 3) / max(1f, n))
            val layout = ArrayList<Int>().apply {
                var k = 0
                words.forEachIndexed { i, len -> if (i > 0) add(-1); repeat(len) { add(k); k += 1 } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                for (k in layout) {
                    if (k < 0) { Spacer(Modifier.width((w * 0.5f).dp)); continue }
                    val c = if (k < shownAnswer.size) shownAnswer[k] else null
                    Box(
                        Modifier.size(w.dp, (w * 1.15f).dp).drawBehind {
                            val d = density
                            drawRoundRect(colorHex(if (k == shownAnswer.size && st == CaesarWheelModel.Stage.asking) 0xfff4d6 else 0xf3e3c0), cornerRadius = CornerRadius(6 * d))
                            drawRoundRect(colorHex(Lu.goldLine), Offset(0.75f * d, 0.75f * d), Size(size.width - 1.5f * d, size.height - 1.5f * d),
                                CornerRadius(5.25f * d), style = Stroke(1.5f * d))
                        },
                        contentAlignment = Alignment.Center,
                    ) {
                        LuText(c?.toString() ?: "", luSerif(w * 0.7f, FontWeight.Black).copy(textDecoration = if (mended(k)) TextDecoration.Underline else null), colorHex(ink(k)))
                    }
                }
            }
        }
        rows.forEachIndexed { r, row ->
            Row(Modifier.fillMaxWidth().padding(horizontal = (if (r == 1) 14 else 0).dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (c in row) {
                    Box(
                        Modifier
                            .weight(1f)
                            .plainDisabled(enabled)   // the keyboard is .disabled: each plain key fades
                            .tap(c.toString(), enabled) { model.type(c) }
                            .testTag("cw.key.$c")
                            .heightIn(min = 40.dp)
                            .drawBehind {
                                val d = density
                                drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xf6ecd4), colorHex(0xd9c9a2))), cornerRadius = CornerRadius(8 * d))
                                drawRoundRect(colorHex(0x8a6a3a), Offset(0.6f * d, 0.6f * d), Size(size.width - 1.2f * d, size.height - 1.2f * d), CornerRadius(7.4f * d), style = Stroke(1.2f * d))
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        LuText(c.toString(), luSerif(19f, FontWeight.Black), colorHex(Lu.inkDark))
                    }
                }
                if (r == 2) {
                    Box(
                        Modifier
                            .plainDisabled(enabled)
                            .tap("Delete", enabled) { model.backspace() }
                            .testTag("cw.delete")
                            .size(58.dp, 40.dp)
                            .drawBehind { drawRoundRect(colorHex(0x7a4a26), cornerRadius = CornerRadius(8 * density)) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Symbol("delete.left.fill", 18f, colorHex(Lu.ink), weight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/** Frequency puzzles: the commonest code letters counted, and the button that tries the wheel's key. */
@Composable
private fun CWCrackPanel(model: CaesarWheelModel) {
    val tally = cwTally(model.puzzle.coded).take(4)
    val crack = model.puzzle.answerBy == CWAnswer.crack
    Column(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                val k = density
                drawRoundRect(colorHex(0x4a2a14).opacity(0.92f), cornerRadius = CornerRadius(16 * k))
                drawRoundRect(colorHex(Lu.goldLine), Offset(k, k), Size(size.width - 2 * k, size.height - 2 * k), CornerRadius(15 * k), style = Stroke(2 * k))
            }
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (crack) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            LuText("COUNT", luFont(13f, Heavy).tracking(1f), colorHex(0xf3d9a8))
            for (t in tally) {
                Row(
                    Modifier.drawBehind { drawRoundRect(colorHex(Lu.coral).opacity(0.85f), cornerRadius = CornerRadius(size.height / 2)) }
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    LuText(t.first.toString(), luSerif(18f, FontWeight.Black), colorHex(Lu.ink))
                    LuText("×${t.second}", luFont(13f, Heavy), colorHex(Lu.gold))
                }
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .plainDisabled(model.stage == CaesarWheelModel.Stage.asking)
                .tap(null, model.stage == CaesarWheelModel.Stage.asking) { model.crack() }
                .testTag("cw.crack")
                .heightIn(min = 56.dp)
                .drawBehind {
                    val k = density
                    drawRoundRect(Brush.verticalGradient(listOf(colorHex(Lu.gold), colorHex(Lu.tangerine))), cornerRadius = CornerRadius(16 * k))
                    drawRoundRect(colorHex(0xb96b1e), Offset(k, k), Size(size.width - 2 * k, size.height - 2 * k), CornerRadius(15 * k), style = Stroke(2 * k))
                },
            contentAlignment = Alignment.Center,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                LuText(if (crack) "🔓" else "📜", sysFont(24f))
                LuText("${if (crack) "Crack it" else "Read it"} with A→${cwLetter(model.rot)}", luSerif(20f, FontWeight.Black), colorHex(0x3a2708))
            }
        }
    }
}

/** The cipher wheel: the fixed outer ring holds the CODE letters, the inner disc (dragged round) the
 *  REAL letters. Letters stay upright; the inner A carries a red dot — its spot is the key. */
@Composable
private fun CWWheel(model: CaesarWheelModel, size: Float) {
    val measurer = rememberTextMeasurer()
    val shown = remember { Animatable(model.turn.toFloat()) }
    LaunchedEffect(model.turnSeq) {
        val sp = model.turnSpring
        if (sp == null) shown.snapTo(model.turn.toFloat())
        else shown.animateTo(model.turn.toFloat(), swiftSpring(sp.first, sp.second))
    }
    val step = 2 * PI / 26
    val p = model.puzzle
    val glowing = (p.glow && model.keyed) || model.stage == CaesarWheelModel.Stage.right
    val litIdx = model.lit?.let { i -> cwIndex(p.shown[i]) }
    val rot = model.rot
    val density = LocalDensity.current.density
    var dragStart by remember { mutableStateOf<Triple<Double, Double, Double>?>(null) }
    Box(
        Modifier
            .size(size.dp)
            .semantics {
                contentDescription = "Cipher wheel"
                stateDescription = "A becomes ${cwLetter(rot)}" + (if (glowing) ", glowing: the key is right" else "")
            }
            .testTag("cw.wheel")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val r = this.size.width / 2f
                    var started = false
                    while (true) {
                        val e = awaitPointerEvent()
                        val c = e.changes.firstOrNull { it.id == down.id } ?: break
                        if (!c.pressed) break
                        if (!started && (c.position - down.position).getDistance() / density >= 2f) started = true
                        if (!started) continue
                        c.consume()
                        val a = atan2((c.position.y - r).toDouble(), (c.position.x - r).toDouble())
                        val s0 = dragStart ?: Triple(model.turn, a, 0.0)
                        var dd = a - s0.second
                        while (dd > PI) dd -= 2 * PI
                        while (dd < -PI) dd += 2 * PI
                        val s = Triple(s0.first, a, s0.third + dd)
                        dragStart = s
                        model.drag(s.first + s.third / step)
                    }
                    if (started) { dragStart = null; model.release() }
                }
            },
    ) {
        PtCanvas(Modifier.fillMaxSize()) { sz ->
            val r = sz.width / 2
            val c = Offset(r, r)
            val t = shown.value.toDouble()
            fun pt(a: Double, rad: Float) = Offset(r + rad * sin(a).toFloat(), r - rad * cos(a).toFloat())
            fun pill(a: Double, hex: Int, width: Float) {
                val pc = pt(a, r * 0.775f)
                rotate((a * 180 / PI).toFloat(), pc) {
                    drawRoundRect(colorHex(hex), Offset(pc.x - r * 0.1f, pc.y - r * 0.22f), Size(r * 0.2f, r * 0.44f), CornerRadius(r * 0.1f), style = Stroke(width))
                }
            }
            // Outer ring (code).
            drawCircle(Brush.verticalGradient(listOf(colorHex(0x5a2a2a), colorHex(0x3a1a24)), 0f, sz.height), r, c)
            if (glowing) drawCircle(colorHex(Lu.mint).opacity(0.35f), r, c, style = Stroke(16f))
            drawCircle(colorHex(if (glowing) Lu.mint else Lu.goldLine), r, c, style = Stroke(if (glowing) 6f else 3f))
            // Inner disc (real letters).
            drawCircle(Brush.radialGradient(listOf(colorHex(0xf8e7b0), colorHex(0xd9b25a)), c, r * 0.78f), r * 0.78f, c)
            drawCircle(colorHex(0x9c7b33), r * 0.78f, c, style = Stroke(2f))
            // Key window: the inner A and the code letter over it.
            pill(t.rounded() * step, Lu.gold, 4f)
            if (litIdx != null) pill(if (p.mode == CWMode.decode) litIdx * step else (litIdx + t) * step, Lu.mint, 5f)
            val outer = luSerif(r * 0.13f, FontWeight.Black).copy(color = colorHex(0xffb39a))
            for (i in 0 until 26) drawTextPt(measurer, cwAlphabet[i].toString(), outer, pt(i * step, r * 0.89f))
            val inner = luSerif(r * 0.12f, FontWeight.Black).copy(color = colorHex(Lu.inkDark))
            for (j in 0 until 26) {
                val q = pt((j + t) * step, r * 0.66f)
                if (j == 0) drawCircle(colorHex(Lu.coral), r * 0.03f, Offset(q.x, q.y - r * 0.085f))
                drawTextPt(measurer, cwAlphabet[j].toString(), inner, q)
            }
            // Hub.
            drawCircle(Brush.radialGradient(listOf(colorHex(0x6a3a1e), colorHex(0x3a1e0e)), c, r * 0.31f), r * 0.31f, c)
            drawCircle(colorHex(Lu.goldLine), r * 0.31f, c, style = Stroke(2f))
            val ks = luSerif(r * 0.15f, FontWeight.Black).copy(color = colorHex(if (glowing) Lu.mint else Lu.gold))
            val es = sysFont(r * 0.11f)
            val kh = com.timpsonlyceum.ludus.core.measureTextPt(measurer, "A→${cwLetter(rot)}", ks).height
            val eh = com.timpsonlyceum.ludus.core.measureTextPt(measurer, if (glowing) "✨" else "🏛️", es).height
            drawTextPt(measurer, "A→${cwLetter(rot)}", ks, Offset(r, r - (kh + eh) / 2 + kh / 2))
            drawTextPt(measurer, if (glowing) "✨" else "🏛️", es, Offset(r, r - (kh + eh) / 2 + kh + eh / 2))
        }
    }
}

/** Big ↺ ↻ buttons in the wheel's lower corners (one click each). */
private const val CW_SPELL_WHEEL = 232f

@Composable
private fun CWTurnButtons(model: CaesarWheelModel, size: Float, room: Float) {
    Row(Modifier.width(min(room, max(size + 8, size + 136)).dp).height(size.dp), verticalAlignment = Alignment.Bottom) {
        CWTurnButton(model, "arrow.counterclockwise", -1)
        Spacer(Modifier.weight(1f))
        CWTurnButton(model, "arrow.clockwise", 1)
    }
}

@Composable
private fun CWTurnButton(model: CaesarWheelModel, icon: String, d: Int) {
    val hint = model.puzzle.turnHint && d == 1 && !model.keyed && model.stage == CaesarWheelModel.Stage.asking
    val h by animateFloatAsState(if (hint) 1f else 0f, easeOut(0.2), label = "hint")
    Box(
        Modifier
            .tap(if (d < 0) "Turn the wheel back" else "Turn the wheel on") { model.step(d) }
            .testTag(if (d < 0) "cw.back" else "cw.on")
            .size(64.dp)
            .dropShadow(CircleShape, Color.Black.opacity(0.35f), 4.dp, 0.dp, 3.dp)
            .drawBehind {
                drawCircle(Brush.verticalGradient(listOf(colorHex(0xc08a4a), colorHex(0x7a4a22))))
                if (h > 0f) drawCircle(colorHex(Lu.mint).opacity(h))
                drawCircle(colorHex(0x4a2c16), size.minDimension / 2 - 1.25f * density, style = Stroke(2.5f * density))
            },
        contentAlignment = Alignment.Center,
    ) {
        Symbol(icon, 24f, if (hint) colorHex(Lu.inkDark) else colorHex(0xfdf0d0), weight = FontWeight.Black)
    }
}

/** The answer buttons: pictures (with the word) early on, then words, phrases or codes. */
@Composable
private fun CWChoices(model: CaesarWheelModel) {
    val p = model.puzzle
    val cols = if (p.pictured) p.choices.size else 2
    val st = model.stage
    fun verdict(i: Int): AnswerVerdict? = when (st) {
        CaesarWheelModel.Stage.asking -> null
        CaesarWheelModel.Stage.right -> if (i == p.correct) AnswerVerdict.right else null
        is CaesarWheelModel.Stage.wrong -> if (i == p.correct) AnswerVerdict.right else if (i == st.i) AnswerVerdict.wrong else null
    }
    fun fill(i: Int): Int = when (st) {
        CaesarWheelModel.Stage.asking -> 0xf3e3c0
        CaesarWheelModel.Stage.right -> if (i == p.correct) Lu.mint else 0xf3e3c0
        is CaesarWheelModel.Stage.wrong -> if (i == p.correct) Lu.mint else if (i == st.i) Lu.coral else 0xf3e3c0
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (row in p.choices.indices.chunked(cols)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (i in row) {
                    val c = p.choices[i]
                    val k by animateFloatAsState(if (st != CaesarWheelModel.Stage.asking && i == p.correct && !LudusMotion.reduced) 1.05f else 1f,
                        swiftSpring(0.3, 0.5), label = "choice")
                    Box(
                        Modifier
                            .weight(1f)
                            .graphicsLayer { scaleX = k; scaleY = k }
                            .answerMark(verdict(i), 26.dp)
                            .semantics { stateDescription = verdict(i)?.spoken ?: "" }
                            .tap(c.text) { model.choose(i) }
                            .testTag("cw.choice.$i")
                            .heightIn(min = (if (c.emoji != null) 96 else 58).dp)
                            .dropShadow(RoundedCornerShape(16.dp), Color.Black.opacity(0.3f), 4.dp, 0.dp, 3.dp)
                            .drawBehind {
                                val d = density
                                drawRoundRect(colorHex(fill(i)), cornerRadius = CornerRadius(16 * d))
                                drawRoundRect(colorHex(Lu.goldLine), Offset(d, d), Size(size.width - 2 * d, size.height - 2 * d), CornerRadius(15 * d), style = Stroke(2 * d))
                            }
                            .padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            if (c.emoji != null) LuText(c.emoji, sysFont(44f))
                            LuText(c.text, luSerif(if (c.emoji != null) 17f else 16f, FontWeight.Black).tracking(1f), colorHex(Lu.inkDark),
                                maxLines = 2, minimumScaleFactor = 0.7f, align = TextAlign.Center)
                        }
                    }
                }
                repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** The wax seal stamped on a cracked message. */
@Composable
private fun CWSeal(modifier: Modifier) {
    val measurer = rememberTextMeasurer()
    PtCanvas(modifier.size(64.dp).graphicsLayer { rotationZ = -14f }) { sz ->
        val c = Offset(sz.width / 2, sz.height / 2)
        drawCircle(Color.Black.opacity(0.3f), 32f, Offset(c.x, c.y + 3))
        drawCircle(Brush.radialGradient(0f to colorHex(0xd8473a), 2f / 34f to colorHex(0xd8473a), 1f to colorHex(0x8e1f17), center = c, radius = 34f), 32f, c)
        drawCircle(colorHex(0x6e140e), 24f, c, style = Stroke(2.5f))
        drawTextPt(measurer, "SPQR", luSerif(13f, FontWeight.Black).copy(color = colorHex(0xffd9c9)), c)
    }
}

/** The cracked message written out on a scroll that unrolls from the middle. */
@Composable
private fun CWScroll(text: String, open: Boolean, width: Float) {
    val k by animateFloatAsState(if (open) 1f else 0.06f, easeOut(0.5), label = "scroll")
    val bodyW = width - 40
    Box(contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size((bodyW * k).dp, 118.dp)
                .dropShadow(RoundedCornerShape(6.dp), Color.Black.opacity(0.45f), 8.dp, 0.dp, 4.dp)
                .drawBehind {
                    val d = density
                    drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xf8ecd0), colorHex(0xe6d0a0))), cornerRadius = CornerRadius(6 * d))
                    drawRoundRect(colorHex(0x9c7b33), Offset(d, d), Size(size.width - 2 * d, size.height - 2 * d), CornerRadius(5 * d), style = Stroke(2 * d))
                },
            contentAlignment = Alignment.Center,
        ) {
            if (open) Column(Modifier.widthIn(max = bodyW.dp).padding(horizontal = 18.dp).graphicsLayer { alpha = k },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LuText("AVE!", luFont(13f, Heavy).tracking(2f), colorHex(0x9a3a1a))
                LuText(text, luSerif(28f, FontWeight.Black), colorHex(Lu.inkDark), maxLines = 3, minimumScaleFactor = 0.6f, align = TextAlign.Center)
            }
        }
        for (side in listOf(-1f, 1f)) {
            PtCanvas(Modifier.size(20.dp, 138.dp).graphicsLayer { translationX = side * (bodyW * k / 2 + 8) * density }) { sz ->
                val cr = CornerRadius(10f)
                drawRoundRect(Brush.horizontalGradient(listOf(colorHex(0xb07a3a), colorHex(0x6a3e16), colorHex(0xb07a3a)), 0f, sz.width), Offset.Zero, sz, cr)
                drawRoundRect(colorHex(0x4a2a0e), Offset(0.75f, 0.75f), Size(sz.width - 1.5f, sz.height - 1.5f), CornerRadius(9.25f), style = Stroke(1.5f))
            }
        }
    }
}

/** Caesar's command tent at night: striped canvas walls, a hanging lamp's warm glow, a map table. */
@Composable
private fun CWTent() {
    PtCanvas(Modifier.fillMaxSize()) { sz ->
        val w = sz.width
        val h = sz.height
        drawRect(colorHex(0x3a1a14), Offset.Zero, sz)
        for (i in 0 until 8) drawRect(colorHex(if (i % 2 == 0) 0x8a2a1e else 0xb89a6a).opacity(0.85f), Offset(w * i / 8, 0f), Size(w / 8 + 0.5f, h))
        drawRect(Brush.horizontalGradient(0f to Color.Black.opacity(0.55f), 1f / 3 to Color.Transparent, 2f / 3 to Color.Transparent,
            1f to Color.Black.opacity(0.55f), startX = 0f, endX = w), Offset.Zero, sz)
        drawPath(forumTriangle(Rect(w / 2 - w * 0.65f, h * 0.04f - h * 0.06f, w / 2 + w * 0.65f, h * 0.04f + h * 0.06f)).apply {
            transform(androidx.compose.ui.graphics.Matrix().apply { translate(w / 2, h * 0.04f); rotateZ(180f); translate(-w / 2, -h * 0.04f) })
        }, colorHex(0x2a120c))
        drawRect(Brush.radialGradient(listOf(colorHex(0xffc46a).opacity(0.55f), Color.Transparent), Offset(w * 0.5f, h * 0.42f), w * 0.9f), Offset.Zero, sz)
        drawRect(Brush.verticalGradient(listOf(colorHex(0x7a4a26), colorHex(0x4a2a14)), h * 0.8f, h), Offset(0f, h * 0.8f), Size(w, h * 0.2f))
        drawRect(colorHex(0x9a6a3a), Offset(0f, h * 0.8f - 2), Size(w, 4f))
    }
}
