package com.timpsonlyceum.ludus.games.library

import com.timpsonlyceum.ludus.core.botPick
import com.timpsonlyceum.ludus.core.LudusDice
import com.timpsonlyceum.ludus.core.diceShuffled
import com.timpsonlyceum.ludus.core.dicePick
import com.timpsonlyceum.ludus.core.iosLineBox
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.AnswerVerdict
import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.core.GameSpec
import com.timpsonlyceum.ludus.core.Haptics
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
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.easeInOut
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.luShade
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.rememberGameTime
import com.timpsonlyceum.ludus.core.rounded
import com.timpsonlyceum.ludus.core.shadow
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tap
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.HUDSpace
import com.timpsonlyceum.ludus.kit.libHash
import com.timpsonlyceum.ludus.kit.libMarked
import com.timpsonlyceum.ludus.kit.parchment
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

// MARK: - Scriptorium  (Word Wizards · spell by sound)   GameID.scrollCatcher — ScriptoriumView.swift
//
// A spelling game about which LETTERS spell each SOUND. A word is spoken (with its picture, or a
// sentence when the sound alone can't tell — knight / night). Its sound boxes appear on the page —
// /k/ /ā/ /k/ for cake — and for each sound a wave of vellum tiles drifts down offering that sound's
// competing spellings (a_e · ai · ay · eigh). Tap the right one: it flies into its box and the word
// is written letter by letter, the illuminated initial gilding as it goes; a finished word is rolled
// up and added to the scroll rack on the desk.
//
// Hands are never punished: a tile that falls costs nothing — the wave just comes again (and after
// two in a row it falls slower, the right tile glowing). A WRONG tap is the only miss: the right tile
// glows, a card shows the spelling in the word with its one-line rule, and the wave comes again.
// Hearing is always free: tap the picture to hear the word, a sound box to hear its sound.
// Continuous difficulty: CVC (d 1) → digraphs (3) → long vowels (5) → endings (7) → tricky (9).

// MARK: - Sounds

private class SCSound(val label: String, val vowel: Boolean = false, val short: Boolean = false,
                      val contest: List<Pair<String, Double>> = emptyList())

private val scSounds: Map<String, SCSound> = HashMap<String, SCSound>().apply {
    for (c in listOf("b", "d", "p", "t", "v", "w", "y", "z", "th", "ng", "sh", "ks")) this[c] = SCSound("/$c/")
    this["g"] = SCSound("/g/", contest = listOf("g" to 1.0, "gh" to 9.0))
    this["h"] = SCSound("/h/", contest = listOf("h" to 1.0, "wh" to 9.0))
    this["j"] = SCSound("/j/", contest = listOf("j" to 1.0, "g" to 7.0, "dge" to 7.0, "ge" to 7.0))
    this["k"] = SCSound("/k/", contest = listOf("c" to 1.0, "k" to 3.0, "ck" to 3.0))
    this["l"] = SCSound("/l/", contest = listOf("l" to 1.0, "ll" to 3.0))
    this["m"] = SCSound("/m/", contest = listOf("m" to 1.0, "mb" to 9.0))
    this["n"] = SCSound("/n/", contest = listOf("n" to 1.0, "kn" to 9.0, "gn" to 9.0))
    this["r"] = SCSound("/r/", contest = listOf("r" to 1.0, "wr" to 9.0, "rh" to 9.0))
    this["s"] = SCSound("/s/", contest = listOf("s" to 1.0, "ss" to 3.0, "c" to 7.0))
    this["f"] = SCSound("/f/", contest = listOf("f" to 1.0, "ff" to 3.0, "ph" to 9.0))
    this["ch"] = SCSound("/ch/", contest = listOf("ch" to 1.0, "tch" to 3.0))
    for (v in listOf("ă", "ĭ", "ŏ", "ŭ")) this[v] = SCSound("/$v/", vowel = true, short = true)
    this["ĕ"] = SCSound("/ĕ/", vowel = true, short = true, contest = listOf("e" to 1.0))
    this["ā"] = SCSound("/ā/", vowel = true, contest = listOf("a_e" to 5.0, "ai" to 5.0, "ay" to 5.0, "eigh" to 5.0, "a" to 5.0))
    this["ē"] = SCSound("/ē/", vowel = true, contest = listOf("ee" to 5.0, "ea" to 5.0, "e_e" to 5.0, "y" to 5.0, "e" to 5.0))
    this["ī"] = SCSound("/ī/", vowel = true, contest = listOf("i_e" to 5.0, "igh" to 5.0, "y" to 5.0, "ie" to 5.0, "i" to 5.0))
    this["ō"] = SCSound("/ō/", vowel = true, contest = listOf("o_e" to 5.0, "oa" to 5.0, "ow" to 5.0, "o" to 5.0))
    this["oo"] = SCSound("/oo/", vowel = true, contest = listOf("oo" to 5.0, "ue" to 5.0, "u_e" to 5.0, "ew" to 5.0, "u" to 5.0))
    this["yoo"] = SCSound("/yoo/", vowel = true)
    this["er"] = SCSound("/er/", vowel = true)
    this["ə"] = SCSound("/ə/", vowel = true)
    this["əl"] = SCSound("/əl/", vowel = true)
    this["aw"] = SCSound("/aw/", vowel = true, contest = listOf("aw" to 9.0, "au" to 9.0, "augh" to 9.0, "ough" to 9.0))
    this["awf"] = SCSound("/awf/", vowel = true, contest = listOf("ough" to 9.0, "off" to 9.0, "auf" to 9.0))
    this["ŭf"] = SCSound("/ŭf/", vowel = true, contest = listOf("ough" to 9.0, "uff" to 9.0, "uf" to 9.0))
    this["air"] = SCSound("/air/", vowel = true, contest = listOf("air" to 9.0, "are" to 9.0, "ear" to 9.0))
    this["eer"] = SCSound("/eer/", vowel = true, contest = listOf("eer" to 9.0, "ear" to 9.0, "ere" to 9.0))
    this["shun"] = SCSound("/shun/", contest = listOf("tion" to 7.0, "sion" to 7.0, "ssion" to 7.0, "cian" to 7.0))
    this["zhun"] = SCSound("/zhun/", contest = listOf("sion" to 7.0, "tion" to 7.0))
}

// MARK: - Words

/** One sound of a word and how this word spells it. */
private data class SCSeg(val sound: String, val spell: String, val focus: Boolean = false,
                         val alts: List<String> = emptyList(), val rule: String? = null)

private data class SCWord(val text: String, val emoji: String, val segs: List<SCSeg>,
                          val sentence: String? = null, val pair: String? = null, val note: String? = null)

/** Parses "k:c* ā:a_e* k" — `sound[:spelling][*][/alt,alt][@rule]`. */
private fun w(text: String, emoji: String, spec: String, say: String? = null, pair: String? = null, note: String? = null): SCWord {
    val segs = spec.split(" ").filter { it.isNotEmpty() }.map { tok ->
        var t = tok
        var rule: String? = null
        t.indexOf('@').let { at -> if (at >= 0) { rule = t.substring(at + 1); t = t.substring(0, at) } }
        var alts: List<String> = emptyList()
        t.indexOf('/').let { sl -> if (sl >= 0) { alts = t.substring(sl + 1).split(",").filter { it.isNotEmpty() }; t = t.substring(0, sl) } }
        var focus = false
        if (t.endsWith("*")) { focus = true; t = t.dropLast(1) }
        val parts = t.split(":", limit = 2)
        SCSeg(parts[0], if (parts.size > 1) parts[1] else parts[0], focus, alts, rule)
    }
    return SCWord(text, emoji, segs, say, pair, note)
}

/** Writes spellings out as a word. A split spelling (a_e) puts its second part after the NEXT sound.
 *  Returns the word and, per letter, the index of the sound that wrote it. */
private fun scBuild(spells: List<String>): Pair<String, List<Int>> {
    val out = StringBuilder()
    val owner = ArrayList<Int>()
    var pending: Pair<String, Int>? = null
    spells.forEachIndexed { i, sp ->
        val parts = sp.split("_")
        for (c in parts[0]) { out.append(c); owner.add(i) }
        pending?.let { p -> for (c in p.first) { out.append(c); owner.add(p.second) }; pending = null }
        if (parts.size > 1) pending = parts[1] to i
    }
    pending?.let { p -> for (c in p.first) { out.append(c); owner.add(p.second) } }
    return out.toString() to owner
}

private val scCVC: List<SCWord> = listOf(
    w("cat", "🐱", "k:c* ă:a* t"), w("dog", "🐶", "d ŏ:o* g"), w("sun", "☀️", "s ŭ:u* n"),
    w("pig", "🐷", "p ĭ:i* g"), w("nut", "🥜", "n ŭ:u* t"), w("hat", "🎩", "h ă:a* t"),
    w("bed", "🛏️", "b ĕ:e* d"), w("pen", "🖊️", "p ĕ:e* n"), w("ten", "🔟", "t ĕ:e* n"),
    w("map", "🗺️", "m ă:a* p"), w("bat", "🦇", "b ă:a* t"), w("hen", "🐔", "h ĕ:e* n"),
    w("web", "🕸️", "w ĕ:e* b"), w("net", "🥅", "n ĕ:e* t"), w("cup", "🥤", "k:c* ŭ:u* p"),
    w("bug", "🐛", "b ŭ:u* g"), w("rat", "🐀", "r ă:a* t"), w("pin", "📌", "p ĭ:i* n"),
    w("log", "🪵", "l ŏ:o* g"), w("van", "🚐", "v ă:a* n"), w("leg", "🦵", "l ĕ:e* g"),
    w("can", "🥫", "k:c* ă:a* n"), w("hut", "🛖", "h ŭ:u* t"), w("mug", "☕️", "m ŭ:u* g"),
)

private val scDigraphs: List<SCWord> = listOf(
    w("duck", "🦆", "d ŭ:u k:ck*"), w("sock", "🧦", "s ŏ:o k:ck*"), w("lock", "🔒", "l ŏ:o k:ck*"),
    w("kid", "🧒", "k:k* ĭ:i d"), w("king", "🤴", "k:k* ĭ:i ng"), w("clock", "⏰", "k:c* l ŏ:o k:ck*"),
    w("crab", "🦀", "k:c* r ă:a b"), w("truck", "🚚", "t r ŭ:u k:ck*"), w("brick", "🧱", "b r ĭ:i k:ck*"),
    w("milk", "🥛", "m ĭ:i l k:k*"), w("mask", "🎭", "m ă:a s k:k*"), w("ship", "🚢", "sh* ĭ:i p"),
    w("fish", "🐟", "f ĭ:i sh*"), w("shell", "🐚", "sh ĕ:e l:ll*"), w("dish", "🍽️", "d ĭ:i sh*"),
    w("brush", "🖌️", "b r ŭ:u sh*"), w("chick", "🐥", "ch* ĭ:i k:ck*"), w("lunch", "🍱", "l ŭ:u n ch*"),
    w("witch", "🧙‍♀️", "w ĭ:i ch:tch*"), w("bath", "🛁", "b ă:a th*"), w("bell", "🔔", "b ĕ:e l:ll*"),
    w("doll", "🪆", "d ŏ:o l:ll*"), w("kiss", "💋", "k:k ĭ:i s:ss*"), w("dress", "👗", "d r ĕ:e s:ss*"),
    w("hill", "⛰️", "h ĭ:i l:ll*"), w("chess", "♟️", "ch ĕ:e s:ss*"),
)

private val scLongVowels: List<SCWord> = listOf(
    w("cake", "🍰", "k:c ā:a_e* k"), w("snake", "🐍", "s n ā:a_e* k"), w("lake", "🏞️", "l ā:a_e* k"),
    w("skate", "⛸️", "s k ā:a_e* t"), w("grapes", "🍇", "g r ā:a_e* p s"), w("train", "🚂", "t r ā:ai* n"),
    w("rain", "🌧️", "r ā:ai* n"), w("snail", "🐌", "s n ā:ai* l"), w("chain", "⛓️", "ch ā:ai* n"),
    w("paint", "🎨", "p ā:ai* n t"), w("say", "🗣️", "s ā:ay*"),
    w("play", "🎮", "p l ā:ay*", say = "Let's play a game."),
    w("tree", "🌳", "t r ē:ee*"), w("sheep", "🐑", "sh ē:ee* p"), w("teeth", "🦷", "t ē:ee* th"),
    w("three", "3️⃣", "th r ē:ee*"), w("bee", "🐝", "b ē:ee*"), w("leaf", "🍃", "l ē:ea* f"),
    w("peach", "🍑", "p ē:ea* ch"), w("jeans", "👖", "j ē:ea* n z:s"),
    w("puppy", "🐶", "p ŭ:u p:pp ē:y*"), w("candy", "🍬", "k:c ă:a n d ē:y*"), w("baby", "👶", "b ā:a b ē:y*"),
    w("bunny", "🐰", "b ŭ:u n:nn ē:y*"),
    w("kite", "🪁", "k ī:i_e* t"), w("bike", "🚲", "b ī:i_e* k"), w("five", "5️⃣", "f ī:i_e* v"),
    w("nine", "9️⃣", "n ī:i_e* n"), w("smile", "😊", "s m ī:i_e* l"), w("slide", "🛝", "s l ī:i_e* d"),
    w("flight", "✈️", "f l ī:igh* t"), w("fly", "🪰", "f l ī:y*"), w("cry", "😢", "k:c r ī:y*"),
    w("spy", "🕵️", "s p ī:y*"), w("tie", "👔", "t ī:ie*"),
    w("boat", "⛵️", "b ō:oa* t"), w("goat", "🐐", "g ō:oa* t"), w("soap", "🧼", "s ō:oa* p"),
    w("toast", "🍞", "t ō:oa* s t"), w("bone", "🦴", "b ō:o_e* n"), w("home", "🏠", "h ō:o_e* m"),
    w("globe", "🌍", "g l ō:o_e* b"), w("rope", "🪢", "r ō:o_e* p"), w("snow", "❄️", "s n ō:ow*"),
    w("window", "🪟", "w ĭ:i n d ō:ow*"), w("yellow", "🟡", "y ĕ:e l:ll ō:ow*"),
    w("moon", "🌙", "m oo:oo* n"), w("spoon", "🥄", "s p oo:oo* n"), w("boot", "👢", "b oo:oo* t"),
    w("stew", "🍲", "s t oo:ew*"), w("screw", "🔩", "s k:c r oo:ew*"),
    w("glue", "", "g l oo:ue*", say = "Glue the paper to the card."),
    w("feather", "🪶", "f ĕ:ea* th er"), w("heavy", "🏋️", "h ĕ:ea* v ē:y"),
)

private val scEndings: List<SCWord> = listOf(
    w("station", "🚉", "s t ā:a shun:tion*"), w("lotion", "🧴", "l ō:o shun:tion*"),
    w("potion", "🧪", "p ō:o shun:tion*"), w("vacation", "🏖️", "v ā:a k:c ā:a shun:tion*"),
    w("addition", "➕", "ə:a d:dd ĭ:i shun:tion*"), w("subtraction", "➖", "s ə:u b t r ă:a k:c shun:tion*"),
    w("magician", "🪄", "m ə:a j:g ĭ:i shun:cian*"), w("musician", "🎻", "m yoo:u z:s ĭ:i shun:cian*"),
    w("discussion", "🗣️", "d ĭ:i s k:c ŭ:u shun:ssion*", say = "We had a discussion about the book."),
    w("expression", "😜", "ĭ:e ks:x p r ĕ:e shun:ssion*", say = "What a funny expression!"),
    w("vision", "👓", "v ĭ:i zhun:sion*"), w("television", "📺", "t ĕ:e l ə:e v ĭ:i zhun:sion*"),
    w("explosion", "💥", "ĭ:e ks:x p l ō:o zhun:sion*"), w("division", "➗", "d ĭ:i v ĭ:i zhun:sion*"),
    w("hopping", "🐇", "h ŏ:o p:pp*/p@dbl ĭ:i ng", say = "The bunny is hopping.", pair = "hoping"),
    w("hoping", "🤞", "h ō:o p:p*/pp@drop ĭ:i ng", say = "I am hoping for snow.", pair = "hopping"),
    w("running", "🏃", "r ŭ:u n:nn*/n@dbl ĭ:i ng", say = "The dog is running."),
    w("swimming", "🏊", "s w ĭ:i m:mm*/m@dbl ĭ:i ng", say = "We went swimming."),
    w("sitting", "🪑", "s ĭ:i t:tt*/t@dbl ĭ:i ng", say = "The cat is sitting on the chair."),
    w("clapping", "👏", "k:c l ă:a p:pp*/p@dbl ĭ:i ng", say = "Everyone is clapping."),
    w("shopping", "🛒", "sh ŏ:o p:pp*/p@dbl ĭ:i ng", say = "Mom went shopping."),
    w("digging", "⛏️", "d ĭ:i g:gg*/g@dbl ĭ:i ng", say = "The dog is digging a hole."),
    w("stopped", "🛑", "s t ŏ:o p:pp*/p@dbl t:ed", say = "The bus stopped at the corner."),
    w("riding", "🚴", "r ī:i d:d*/dd@drop ĭ:i ng", say = "She is riding her bike."),
    w("smiling", "😊", "s m ī:i l:l*/ll@drop ĭ:i ng", say = "The baby is smiling."),
    w("skating", "⛸️", "s k ā:a t:t*/tt@drop ĭ:i ng", say = "We went skating on the pond."),
    w("dining", "🍽️", "d ī:i n:n*/nn@drop ĭ:i ng", say = "We are dining at a fancy table."),
    w("city", "🏙️", "s:c* ĭ:i t ē:y"), w("face", "🙂", "f ā:a_e s:c*"), w("mice", "🐁", "m ī:i_e s:c*"),
    w("ice", "🧊", "ī:i_e s:c*"), w("dice", "🎲", "d ī:i_e s:c*"), w("pencil", "✏️", "p ĕ:e n s:c* ə:i l"),
    w("circus", "🎪", "s:c* er:ir k:c ə:u s"),
    w("gem", "💎", "j:g* ĕ:e m"), w("germ", "🦠", "j:g* er m"),
    w("cage", "🐦", "k:c ā:a_e j:g*", say = "The bird sang in its cage."), w("page", "📄", "p ā:a_e j:g*"),
    w("bridge", "🌉", "b r ĭ:i j:dge*"), w("badge", "📛", "b ă:a j:dge*"), w("fudge", "🍫", "f ŭ:u j:dge*"),
    w("judge", "👨‍⚖️", "j ŭ:u j:dge*"),
)

private val scTricky: List<SCWord> = listOf(
    w("phone", "📱", "f:ph* ō:o_e n"), w("dolphin", "🐬", "d ŏ:o l f:ph* ĭ:i n"),
    w("elephant", "🐘", "ĕ:e l ə:e f:ph* ə:a n t"), w("trophy", "🏆", "t r ō:o f:ph* ē:y"),
    w("graph", "📈", "g r ă:a f:ph*"), w("alphabet", "🔤", "ă:a l f:ph* ə:a b ĕ:e t"),
    w("rhino", "🦏", "r:rh* ī:i n ō:o"), w("rhyme", "", "r:rh* ī:y m:me", say = "Cat and hat rhyme."),
    w("wrench", "🔧", "r:wr* ĕ:e n ch"), w("wrist", "⌚️", "r:wr* ĭ:i s t", say = "I wear my watch on my wrist."),
    w("knife", "🔪", "n:kn* ī:i_e f"), w("gnome", "", "n:gn* ō:o_e m", say = "The garden gnome has a red hat."),
    w("thumb", "👍", "th ŭ:u m:mb*"), w("climb", "🧗", "k:c l ī:i m:mb*"),
    w("comb", "", "k:c ō:o m:mb*", say = "Comb your hair before school."),
    w("ghost", "👻", "g:gh* ō:o s t"), w("castle", "🏰", "k:c ă:a s:st* əl:le"),
    w("listen", "👂", "l ĭ:i s:st* ə:e n"),
    w("cough", "😷", "k:c awf:ough*"), w("enough", "", "ĭ:e n ŭf:ough*", say = "Is there enough cake for everyone?"),
    w("thought", "💭", "th aw:ough* t"), w("bought", "🛍️", "b aw:ough* t"),
    w("daughter", "👧", "d aw:augh* t er"), w("naughty", "🙈", "n aw:augh* t ē:y"),
    w("knight", "🛡️", "n:kn* ī:igh t", say = "The knight wore shiny armor.", pair = "night",
        note = "knight = a soldier in armor · night = the dark time"),
    w("night", "🌙", "n:n* ī:igh t", say = "The stars shine at night.", pair = "knight",
        note = "night = the dark time · knight = a soldier in armor"),
    w("write", "✍️", "r:wr* ī:i_e t", say = "Write your name at the top.",
        note = "write = put words on paper · right = correct, or not left · rite = a ceremony"),
    w("right", "➡️", "r:r* ī:igh* t", say = "Turn right at the big tree.",
        note = "right = not left, or correct · write = put words on paper · rite = a ceremony"),
    w("sea", "🌊", "s ē:ea*", say = "We swam in the sea.", pair = "see", note = "sea = the ocean · see = look with your eyes"),
    w("see", "👀", "s ē:ee*", say = "I can see the moon.", pair = "sea", note = "see = look with your eyes · sea = the ocean"),
    w("eight", "8️⃣", "ā:eigh* t", say = "A spider has eight legs.", pair = "ate", note = "eight = the number 8 · ate = had food"),
    w("ate", "🍽️", "ā:a_e* t", say = "We ate pizza for lunch.", pair = "eight", note = "ate = had food · eight = the number 8"),
    w("pear", "🍐", "p air:ear*", say = "I ate a juicy pear.", pair = "pair", note = "pear = a fruit · pair = two that go together"),
    w("pair", "🧦", "p air:air*", say = "I need a new pair of socks.", pair = "pear", note = "pair = two that go together · pear = a fruit"),
    w("bear", "🐻", "b air:ear*", say = "The bear ate the honey.", pair = "bare", note = "bear = the animal · bare = with nothing on"),
    w("tail", "🐕", "t ā:ai* l", say = "The dog wagged its tail.", pair = "tale", note = "tail = what a dog wags · tale = a story"),
    w("tale", "📖", "t ā:a_e* l", say = "Grandpa told us a tale.", pair = "tail", note = "tale = a story · tail = what a dog wags"),
    w("mail", "📬", "m ā:ai* l", say = "A letter came in the mail.", pair = "male", note = "mail = letters and packages · male = a boy or man"),
    w("sail", "⛵️", "s ā:ai* l", say = "The wind filled the sail.", pair = "sale", note = "sail = cloth that catches the wind · sale = selling cheap"),
    w("sale", "🏷️", "s ā:a_e* l", say = "The toys are on sale.", pair = "sail", note = "sale = selling cheap · sail = cloth that catches the wind"),
    w("meat", "🥩", "m ē:ea* t", say = "The lion eats meat.", pair = "meet", note = "meat = food from animals · meet = get together"),
    w("meet", "🤝", "m ē:ee* t", say = "Nice to meet you!", pair = "meat", note = "meet = get together · meat = food from animals"),
    w("hole", "🕳️", "h:h* ō:o_e* l", say = "The rabbit dug a hole.", pair = "whole", note = "hole = an opening · whole = all of it"),
    w("whole", "🍕", "h:wh* ō:o_e l", say = "I ate the whole pizza.", pair = "hole", note = "whole = all of it · hole = an opening"),
    w("blue", "🔵", "b l oo:ue*", say = "The sky is blue.", pair = "blew", note = "blue = the color · blew = what the wind did"),
    w("blew", "🌬️", "b l oo:ew*", say = "The wind blew my hat off.", pair = "blue", note = "blew = what the wind did · blue = the color"),
    w("knot", "🪢", "n:kn* ŏ:o t", say = "Tie a knot in the rope.", pair = "not", note = "knot = a tie in a rope · not = no"),
    w("hair", "💇", "h air:air*", say = "She brushed her long hair.", pair = "hare", note = "hair = grows on your head · hare = a wild animal like a big rabbit"),
    w("hare", "🐇", "h air:are*", say = "The hare raced the tortoise.", pair = "hair", note = "hare = a wild animal like a big rabbit · hair = grows on your head"),
    w("deer", "🦌", "d eer:eer*", say = "A deer ran into the woods.", pair = "dear", note = "deer = the animal · dear = loved"),
    w("dear", "💌", "d eer:ear*", say = "Dear Grandma, thank you!", pair = "deer", note = "dear = loved · deer = the animal"),
    w("through", "🪟", "th r oo:ough*", say = "The ball flew through the window.", pair = "threw",
        note = "through = in one side and out the other · threw = tossed"),
)

private val scDecks: List<List<SCWord>> = listOf(scCVC, scDigraphs, scLongVowels, scEndings, scTricky)
private val scTierStarts: List<Double> = listOf(1.0, 3.0, 5.0, 7.0, 9.0)

// MARK: - Rules (one line each, shown on a miss)

private val scRules: Map<String, String> = mapOf(
    "c|k" to "c usually spells /k/ before a, o, u or a consonant: cat, cup, clock",
    "k|k" to "k before e, i or y, or after a consonant or long vowel: kid, milk, cake",
    "ck|k" to "ck right after a short vowel: duck, sock, chick",
    "ch|ch" to "ch at the start, or after a consonant or long vowel: chick, lunch, peach",
    "tch|ch" to "tch right after a short vowel: witch, match, catch",
    "ll|l" to "ll after a short vowel at the end of a short word: bell, doll, hill",
    "ss|s" to "ss after a short vowel at the end of a short word: kiss, dress, chess",
    "c|s" to "Here /s/ is spelled c — c says /s/ before e, i or y: city, face, pencil",
    "ph|f" to "ph says /f/ in words from Greek: phone, dolphin, graph",
    "g|j" to "Here /j/ is spelled g — g can say /j/ before e, i or y: gem, germ, cage",
    "dge|j" to "dge right after a short vowel: bridge, badge, fudge",
    "a_e|ā" to "a_e — the silent e makes a say its name: cake, lake, snake",
    "ai|ā" to "ai in the middle of a word — a_e is too, so learn which: rain, snail, paint",
    "ay|ā" to "ay at the end of a word: day, say, play",
    "eigh|ā" to "eigh says /ā/ in a few words: eight, weigh, sleigh",
    "ee|ē" to "ee says /ē/: tree, sheep, teeth — learn which words use ee",
    "ea|ē" to "ea says /ē/: leaf, peach, jeans — learn which words use ea",
    "y|ē" to "y at the end of a longer word says /ē/: baby, candy, puppy",
    "i_e|ī" to "i_e — the silent e makes i say its name: kite, bike, smile",
    "igh|ī" to "igh says /ī/, often before t: flight, light, night",
    "y|ī" to "y at the end of a short word says /ī/: fly, cry, spy",
    "ie|ī" to "ie at the end of a few short words: tie, pie, lie",
    "o_e|ō" to "o_e — the silent e makes o say its name: bone, home, rope",
    "oa|ō" to "oa in the middle of a word — o_e is too, so learn which: boat, goat, soap",
    "ow|ō" to "ow at the end of a word: snow, window, yellow",
    "oo|oo" to "oo in the middle of a word — u_e is too, so learn which: moon, spoon, boot",
    "ue|oo" to "ue and ew both end words — learn which: glue, blue · stew, new",
    "ew|oo" to "ew and ue both end words — learn which: stew, screw · glue, blue",
    "ea|ĕ" to "ea can say /ĕ/: feather, heavy, bread",
    "e|ĕ" to "e is the usual way to spell /ĕ/: bed, ten, web",
    "tion|shun" to "tion is the most common way to spell /shun/: station, lotion, addition",
    "ssion|shun" to "ssion when the base word ends in ss or mit: discuss → discussion, admit → admission",
    "cian|shun" to "cian for a person's job or skill: magician, musician",
    "sion|zhun" to "/zhun/ is spelled sion: vision, television, explosion",
    "kn|n" to "kn — the k is silent: knife, knot, knee",
    "gn|n" to "gn — the g is silent: gnome, gnat, sign",
    "wr|r" to "wr — the w is silent: wrench, wrist, write",
    "rh|r" to "rh says /r/ in a few words from Greek: rhino, rhyme",
    "mb|m" to "mb at the end — the b is silent: thumb, climb, comb",
    "gh|g" to "gh — the h is silent: ghost, spaghetti",
    "st|s" to "st — the t is silent in a few words: castle, listen, whistle",
    "ough|awf" to "ough says /awf/ in cough — learn it",
    "ough|ŭf" to "ough says /ŭf/ in enough, rough, tough — learn them",
    "ough|aw" to "ough says /aw/ in a few words — learn them: thought, bought, brought",
    "augh|aw" to "augh says /aw/ in a few words — learn them: daughter, naughty, caught",
)
private val scRuleIDs: Map<String, String> = mapOf(
    "dbl" to "One short vowel + one final consonant: double it before -ing or -ed: hop → hopping",
    "drop" to "Silent-e word: drop the e and keep one consonant: hope → hoping",
)

/** The line the miss card shows for sound `i` of `wd`. `specific` is false for the generic fallback. */
private fun scRule(wd: SCWord, i: Int): Pair<String, Boolean> {
    wd.note?.let { return it to true }
    val s = wd.segs[i]
    s.rule?.let { id -> scRuleIDs[id]?.let { return it to true } }
    scRules["${s.spell}|${s.sound}"]?.let { return it to true }
    val label = scSounds[s.sound]?.label ?: "/${s.sound}/"
    return "Hear $label in ${wd.text}? Write ${s.spell}." to false
}

// MARK: - Waves (pure, so the self-check runs the same code)

/** Words a wrong tile must never spell (a decoy that builds one is dropped). */
private val scBlocked: Set<String> = ("shit prick crap fuck bitch piss cum dick suck nig wog jap lez vag bum hell hun damn ass cock cunt fag homo slut tit " +
    "twat wank poo poop pee butt sex nazi kike spic coon dyke wop chink gook spaz turd fart porn crud puss pussy jizz " +
    "boob boobs hoe ho tard rape kill pube dic fuk fuc shat sod git nob knob bra gay").split(" ").filter { it.isNotEmpty() }.toSet()

private fun scBlockedSwap(wd: SCWord, i: Int, sp: String): Boolean {
    val spells = wd.segs.map { it.spell }.toMutableList(); spells[i] = sp
    return scBuild(spells).first in scBlocked
}

private val scInitialOnly = setOf("kn", "gn", "wr", "rh", "wh", "gh")
private val scFinalOnly = setOf("mb", "ge", "me", "ie", "tion", "sion", "ssion", "cian")
private val scAfterShort = setOf("ck", "tch", "dge", "ff", "ll", "ss", "zz", "pp", "tt", "mm", "nn", "gg", "dd", "bb", "rr")

/** Whether `sp` is a believable wrong spelling at sound `i`. */
private fun scValid(sp: String, i: Int, segs: List<SCSeg>): Boolean {
    val last = i == segs.size - 1
    val sound = segs[i].sound
    if (sp in scInitialOnly && i != 0) return false
    if (sp in scFinalOnly && !last) return false
    if (sp in scAfterShort && (i == 0 || !(scSounds[segs[i - 1].sound]?.short ?: false))) return false
    if (sp.contains("_")) {
        if (!(i + 2 == segs.size && !(scSounds[segs[i + 1].sound]?.vowel ?: true) && !segs[i + 1].spell.contains("_"))) return false
    }
    if (i > 0 && segs[i - 1].spell.contains("_") && (sp.endsWith("e") || sp.contains("_"))) return false
    if (sp == "y" && (sound == "ē" || sound == "ī")) {
        val vowels = segs.count { scSounds[it.sound]?.vowel == true }
        if (!last || (sound == "ē" && vowels < 2) || (sound == "ī" && vowels > 1)) return false
    }
    // a long vowel's bare letter (cak, kit, bon) — the classic missing-e slip — but never at the end
    if (sp.length == 1 && "aeiou".contains(sp) && scSounds[sound]?.vowel == true && scSounds[sound]?.short == false && last) return false
    if (sp == "g" && sound == "j" && last) return false
    return true
}

private val scVowelPool: Map<String, List<String>> = mapOf(
    "ă" to listOf("e", "i", "o", "u"), "ĕ" to listOf("o", "u"), "ĭ" to listOf("a", "o", "u"), "ŏ" to listOf("e", "i", "u"), "ŭ" to listOf("a", "e", "i"),
)
private val scNear: Map<String, List<String>> = mapOf(
    "b" to listOf("d", "p"), "d" to listOf("b", "t"), "p" to listOf("b", "t"), "t" to listOf("d", "p"), "g" to listOf("d", "b"), "k" to listOf("g", "t"),
    "m" to listOf("n"), "n" to listOf("m"), "f" to listOf("v", "s"), "v" to listOf("f", "w"), "s" to listOf("f", "z"), "z" to listOf("v"), "l" to listOf("r"),
    "r" to listOf("l", "w"), "w" to listOf("r", "v"), "h" to listOf("n", "f"), "j" to listOf("d", "y"), "y" to listOf("w"),
    "sh" to listOf("ch", "s"), "ch" to listOf("sh", "t"), "th" to listOf("f", "t"), "ng" to listOf("n", "m"),
)
private val scFar: List<String> = "bdfghjlmnprstvwz".map { it.toString() }
private val scNotFor: Map<String, Set<String>> = mapOf("j" to setOf("g"), "z" to setOf("s"), "s" to setOf("c", "z"), "k" to setOf("c", "k"))

private fun scDiscrim(wd: SCWord, i: Int, near: Boolean): List<String> {
    val s = wd.segs[i]
    scVowelPool[s.sound]?.let { return it.diceShuffled() }
    val nearList = scNear[s.sound] ?: return emptyList()
    val bad = (scNotFor[s.sound] ?: emptySet()) + s.spell
    val inWord = wd.text.map { it.toString() }.toSet()
    val far = scFar.filter { it !in bad && it !in inWord && it !in nearList }.diceShuffled()
    val nearOK = nearList.filter { it !in bad }.diceShuffled()
    if (s.sound.length > 1) return nearOK
    return if (near) nearOK + far else far + nearOK
}

/** One wave: the right spelling and up to `n − 1` decoys. `pure` = every tile spells this sound. */
private data class SCWave(val seg: Int, val tiles: List<String>, val pure: Boolean)

private fun scWave(wd: SCWord, i: Int, d: Double, n: Int, fill: Boolean, near: Boolean): SCWave {
    val s = wd.segs[i]
    val contest = ArrayList<String>()
    for (c in (scSounds[s.sound]?.contest ?: emptyList()).filter { it.second <= d }.map { it.first } + s.alts) {
        if (c in contest) continue
        if (c != s.spell && (c in s.alts || scValid(c, i, wd.segs)) && !scBlockedSwap(wd, i, c)) contest.add(c)
    }
    val out = contest.diceShuffled().take(max(1, n - 1)).toMutableList()
    var pure = out.isNotEmpty()
    if (out.size < n - 1 && (fill || out.isEmpty())) {
        for (m in scDiscrim(wd, i, near)) {
            if (out.size < n - 1 && m != s.spell && m !in out && !scBlockedSwap(wd, i, m)) { out.add(m); pure = false }
        }
    }
    return SCWave(i, (listOf(s.spell) + out).diceShuffled(), pure)
}

/** The waves of a word: every sound while `all`, otherwise the focus sounds. */
private fun scWaveSegs(wd: SCWord, all: Boolean): List<Int> {
    val f = wd.segs.indices.filter { wd.segs[it].focus }
    return if (all || f.isEmpty()) wd.segs.indices.toList() else f
}

private fun scTileCount(d: Double): Int = (2 + 2 * max(0.0, min(1.0, (d - 1.6) / (5.5 - 1.6)))).rounded().toInt()

/** Homophone groups: a wrong tile must never build a word that SOUNDS like the target. */
private val scHomophones: Map<String, Set<String>> by lazy {
    val m = HashMap<String, MutableSet<String>>()
    ("son sun|rite wright right write|nite night knight|not knot|lite light|site sight cite|sea see|ate eight|tale tail|male mail|sale sail|meet meat mete|hole whole|blue blew|pair pear pare|bare bear|hare hair|deer dear|threw through|rain rein reign|plain plane|made maid|gait gate|waive wave|wait weight|way weigh whey|hay hey|slay sleigh|neigh nay|bee be|tea tee|flea flee|peak peek|beach beech|week weak|heel heal|steel steal|feet feat|seel seal|road rode rowed|toe tow|so sew sow|no know|nose knows noes|rose rows roes|cote coat|bole bowl|roll role|groan grown|moan mown|lone loan|throne thrown|pie pi|tie thai|by bye buy|high hi|eye i|sight site|dye die|plait plate|flour flower|bred bread|wether weather|led lead|red read|rap wrap|ring wring|nit knit|new knew gnu|rime rhyme|ruff rough|tuff tough|doe dough|ought aught|taut taught|nun none|won one|sum some|hour our|cent scent sent|cell sell|mussel muscle|cymbal symbol|phase faze|nome gnome|lam lamb|nee knee|nock knock|naught nought|fir fur|heard herd|hymn him|in inn|jeans genes|kernel colonel|morning mourning|pail pale|pause paws|pole poll|prey pray|principal principle|sees seas seize|stair stare|stake steak|tacks tax|there their|toad towed|vain vane vein|wear where|which witch|wood would|yolk yoke|chews choose|dew due do|two to too|four for fore|ad add|cot caught|bus buss|rack wrack|rest wrest|wrote rote|rung wrung|knead need|ruff rough|tuff tough|cheap cheep|creak creek|dual duel|fair fare|flew flu flue|grate great|hall haul|heir air|hole whole|idle idol|knight night|lessen lesson|mane main|meddle medal|might mite|mind mined|pain pane|peace piece|peal peel|plum plumb|real reel|ring wring|sole soul|stairs stares|suite sweet|tide tied|toad towed|vial vile|wade weighed|waist waste|ware wear where|weak week")
        .split("|").forEach { g ->
            val set = g.split(" ").toSet()
            for (x in set) m.getOrPut(x) { HashSet() }.addAll(set - x)
        }
    m
}

/** LUDUS_SELFCHECK: every word's sounds spell it; every wave at every difficulty has exactly one right
 *  tile, unique tiles, 2+ tiles; a wrong tile never builds the word, a homophone or another game word. */
private fun scSelfCheck() {
    val problems = ArrayList<String>()
    val all = scDecks.flatten()
    val texts = all.map { it.text }.toSet()
    if (texts.size != all.size) problems.add("duplicate words")
    scDecks.forEachIndexed { t, deck ->
        for (wd in deck) {
            val (built, owner) = scBuild(wd.segs.map { it.spell })
            if (built != wd.text) problems.add("${wd.text} builds $built")
            if (owner.size != wd.text.length) problems.add("${wd.text} owners")
            if (wd.text.any { it !in 'a'..'z' }) problems.add("${wd.text} chars")
            if (wd.emoji.isEmpty() && wd.sentence == null) problems.add("${wd.text} no picture or sentence")
            wd.sentence?.let { if (!it.lowercase().contains(wd.text)) problems.add("${wd.text} not in its sentence") }
            if (t == 0 && (wd.segs.size != 3 || wd.segs.any { it.spell.length != 1 })) problems.add("${wd.text} not CVC")
            for (s in wd.segs) {
                if (scSounds[s.sound] == null) problems.add("${wd.text} unknown sound ${s.sound}")
                if (LibraryVoice.phonics[s.sound.lowercase()] == null) problems.add("${wd.text} can't say /${s.sound}/")
                s.rule?.let { r -> if (scRuleIDs[r] == null) problems.add("${wd.text} rule $r") }
            }
            for (i in wd.segs.indices) {
                val sg = wd.segs[i]
                if (sg.focus && !scRule(wd, i).second && (sg.alts.isNotEmpty() || (scSounds[sg.sound]?.contest ?: emptyList()).any { it.first != sg.spell })) {
                    problems.add("${wd.text} no rule for ${sg.spell}")
                }
            }
            var pairSeen = false
            for (i in wd.segs.indices) {
                val s = wd.segs[i]
                val cands = (scSounds[s.sound]?.contest ?: emptyList()).map { it.first to true } + s.alts.map { it to true } +
                    scDiscrim(wd, i, true).map { it to false }
                for ((c, isContest) in cands) {
                    if (c == s.spell) continue
                    if (isContest && c !in s.alts && !scValid(c, i, wd.segs)) continue
                    val sp = wd.segs.map { it.spell }.toMutableList(); sp[i] = c
                    val alt = scBuild(sp).first
                    if (alt == wd.text) problems.add("${wd.text}: $c also spells it")
                    if (alt in scBlocked) continue
                    if (alt == wd.pair) pairSeen = true
                    if (wd.sentence == null && (scHomophones[wd.text] ?: emptySet()).contains(alt)) problems.add("${wd.text}: $c builds homophone $alt")
                    if (wd.sentence == null && isContest && alt in texts) problems.add("${wd.text}: $c builds $alt")
                }
            }
            wd.pair?.let { p -> if (!pairSeen) problems.add("${wd.text}: pair $p never offered") }
            var d = scTierStarts[t]
            while (d <= 11) {
                val n = scTileCount(d)
                for (allWave in if (d < 4.5) listOf(true, false) else listOf(false)) {
                    for (i in scWaveSegs(wd, allWave)) {
                        repeat(12) {
                            val wv = scWave(wd, i, d, n, allWave, d >= 2.5)
                            val right = wd.segs[i].spell
                            val rc = wv.tiles.count { it == right }
                            if (rc != 1) problems.add("${wd.text}[$i] right ×$rc")
                            if (wv.tiles.toSet().size != wv.tiles.size) problems.add("${wd.text}[$i] dup tiles ${wv.tiles}")
                            if (wv.tiles.size < 2) problems.add("${wd.text}[$i] d$d only ${wv.tiles}")
                            if (wv.tiles.size > 4) problems.add("${wd.text}[$i] too many")
                            if (wv.tiles.any { scBlockedSwap(wd, i, it) }) problems.add("${wd.text}[$i] blocked word")
                        }
                    }
                }
                d += 0.5
            }
        }
    }
    val unique = LinkedHashSet(problems).toList()
    LudusDebug.log("SCRIPTORIUM SELFCHECK: ${if (unique.isEmpty()) "OK (${all.size} words)" else unique.joinToString(" | ")}")
}

// MARK: - Model

private enum class SCState { falling, flying, wrong, fading, frozen }

private class SCTile(val text: String, val right: Boolean, val slot: Int, var delay: Double, val sway: Double) {
    var prog = 0f
    var state = SCState.falling
    var t = 0f
    var from = Offset.Zero
    var to = Offset.Zero
}
private class SCSpark(var x: Float, var y: Float, val vx: Float, var vy: Float, var life: Float, val glyph: String, val size: Float)

/** What the miss card shows. */
private data class SCLesson(val spell: String, val marked: String, val rule: String)

private class ScriptModel : ArcadeModel(GameID.scrollCatcher.rawValue) {
    var word by mutableStateOf(scCVC[0])
    var owner by mutableStateOf<List<Int>>(emptyList())
    var filled by mutableIntStateOf(0)
    var waves by mutableStateOf<Map<Int, SCWave>>(emptyMap())
    var wordID by mutableIntStateOf(0)
    var done by mutableStateOf(false)
    var lesson by mutableStateOf<SCLesson?>(null)
    var scrolls by mutableIntStateOf(0)
    var hush by mutableStateOf(false)

    var boxFrames: Map<Int, Rect> = emptyMap()
    var panelBottom by mutableStateOf(270f)

    // Frame-loop state (the Canvas redraws every frame).
    val tiles = ArrayList<SCTile>()
    val sparks = ArrayList<SCSpark>()
    var glow = false; private set
    var tileW = 70f; private set
    var tileFont = 30f; private set
    private var cols = 1
    private var longest = 1f
    private val gap = 20f
    val tileH: Float get() = min(64f, tileW * 0.74f)
    var size = Size.Zero; private set
    private var lastTick: Double? = null
    private var gen = 0
    private var recent: List<String> = emptyList()
    private var missRun = 0
    private var paid = true
    private var waveNo = 0
    private var botWave = -1
    val floorY: Float get() = size.height - max(84f, size.height * 0.11f)

    init { if (LudusDebug.has("LUDUS_SELFCHECK")) LudusDice.quietly { scSelfCheck() } }

    /** About 75 s a level: 12 a level to III, then 10. */
    override fun perLevel(level: Int): Int = if (level <= 3) 12 else 10

    override fun onBegin() {
        if (score == 0 && progress == 0) scrolls = 0
        tiles.clear(); sparks.clear()
        lastTick = null; missRun = 0; lesson = null
        newWord()
    }

    private fun later(t: Double, f: (ScriptModel) -> Unit) {
        val g = gen
        Main.after(t) { if (gen == g && phase == Phase.playing) f(this) }
    }

    private fun newWord() {
        gen += 1
        val deck = scDecks[tier(scTierStarts)]
        val fresh = deck.filter { it.text !in recent }
        val wd = (if (fresh.isEmpty()) deck else fresh).dicePick()!!
        recent = (recent + wd.text).takeLast(8)
        val all = !chance(1.0, from = 3.0, to = 4.5)
        val n = scTileCount(d)
        val wv = HashMap<Int, SCWave>()
        for (i in scWaveSegs(wd, all)) wv[i] = scWave(wd, i, d, n, all, chance(1.0, from = 2.0, to = 3.5))
        word = wd
        owner = scBuild(wd.segs.map { it.spell }).second
        waves = wv
        filled = 0; done = false; lesson = null; tiles.clear()
        wordID += 1
        val g = gen
        LibraryVoice.say(cueText, rate = if (wd.sentence == null) 0.38f else 0.42f) {
            if (gen != g || phase != Phase.playing) return@say
            advance()
        }
    }

    private val cueText: String get() = word.sentence?.let { "${word.text}. $it" } ?: word.text

    /** Hearing is free: the word (with its sentence) again. */
    fun sayWord() = LibraryVoice.say(cueText, rate = if (word.sentence == null) 0.38f else 0.42f)
    fun saySound(i: Int) {
        if (i !in word.segs.indices) return
        LibraryVoice.say("/${word.segs[i].sound}/")
    }

    /** The quill writes the sounds that aren't waves, one by one, then the next wave falls. */
    private fun advance() {
        if (filled >= word.segs.size) { finishWord(); return }
        if (waves[filled] == null) {
            filled += 1
            Sfx.play(SfxKind.tick)
            later(0.28) { it.advance() }
            return
        }
        startWave()
    }

    private fun startWave() {
        gen += 1
        tiles.clear()
        hush = true
        val i = filled
        later(0.15) { m ->
            LibraryVoice.say("/${m.word.segs[i].sound}/") {
                if (m.phase != Phase.playing || m.filled != i || m.tiles.isNotEmpty() || m.lesson != null) return@say
                m.hush = false
                m.spawn()
            }
        }
    }

    private fun spawn() {
        val wv = waves[filled] ?: return
        if (size.width <= 0) return
        val n = wv.tiles.size
        cols = n
        longest = (wv.tiles.maxOfOrNull { it.length } ?: 1).toFloat()
        sizeTiles()
        val slots = (0 until n).diceShuffled()
        tiles.clear()
        wv.tiles.forEachIndexed { k, s ->
            tiles.add(SCTile(s, s == word.segs[filled].spell, slots[k], slots[k] * 0.18 + Random.nextDouble(0.0, 0.25), Random.nextDouble(0.0, 6.28)))
        }
        waveNo += 1
        glow = missRun >= 2
    }

    private fun sizeTiles() {
        val n = cols.toFloat()
        tileW = min(max(70f, 34 + longest * 17), (size.width - 28 - gap * (n - 1)) / n)
        tileFont = min(32f, (tileW - 18) / max(1.6f, longest * 0.6f))
    }

    private fun tileX(t: SCTile): Float {
        val n = cols.toFloat()
        val span = n * tileW + (n - 1) * gap
        return (size.width - span) / 2 + tileW / 2 + t.slot * (tileW + gap)
    }
    private val fallTop: Float get() = panelBottom + 30
    private fun tileY(t: SCTile): Float = fallTop + t.prog * (floorY - fallTop)

    // MARK: Frame loop

    fun step(now: Double, sz: Size) {
        val resized = size != sz
        size = sz
        if (resized && tiles.isNotEmpty()) sizeTiles()
        val prev = lastTick
        if (prev == null) { lastTick = now; return }
        lastTick = now
        val dt = min(max(now - prev, 0.0), 0.05)
        stepSparks(dt)
        if (phase != Phase.playing) return

        var fall = paced(ramp(8.0, 4.0, from = 1.0, to = 10.5))
        if (missRun >= 2) fall *= 1.35
        var rightFell = false
        for (t in tiles) {
            when (t.state) {
                SCState.falling -> {
                    if (t.delay > 0) { t.delay -= dt; continue }
                    t.prog += (dt / fall).toFloat()
                    if (tileY(t) >= floorY - 20) { t.state = SCState.fading; t.t = 0f; if (t.right) rightFell = true }
                }
                SCState.flying -> t.t = min(1f, t.t + dt.toFloat() / 0.42f)
                SCState.wrong, SCState.fading -> t.t = min(1f, t.t + dt.toFloat() / 0.5f)
                SCState.frozen -> {}
            }
        }
        tiles.removeAll { (it.state == SCState.fading || it.state == SCState.flying) && it.t >= 1f }
        if (rightFell) dropped()
    }

    /** The child's tap (and the bot's) lands here. */
    fun tap(p: Offset) {
        if (phase != Phase.playing || lesson != null) return
        val h = tileH
        val hit = tiles.indices.filter { i ->
            val t = tiles[i]
            if (t.state != SCState.falling || t.delay > 0) return@filter false
            val c = drawPos(t)
            abs(p.x - c.x) <= tileW / 2 + 8 && abs(p.y - c.y) <= h / 2 + 10
        }.minByOrNull { abs(drawPos(tiles[it]).y - p.y) } ?: return
        if (tiles[hit].right) caughtRight(hit) else caughtWrong(hit)
    }

    private fun caughtRight(i: Int) {
        val seg = filled
        val start = drawPos(tiles[i])
        val target = boxFrames[seg]?.center ?: Offset(size.width / 2, panelBottom - 60)
        tiles[i].state = SCState.flying; tiles[i].t = 0f; tiles[i].from = start; tiles[i].to = target
        for (k in tiles.indices) if (k != i) { tiles[k].state = SCState.fading; tiles[k].t = 0f }
        burst(start, "✨", 6)
        missRun = 0
        val pays = paid
        paid = true
        gen += 1
        Main.async { if (pays) hit() else { Sfx.play(SfxKind.pop); Haptics.tap(0.4) } }
        later(0.42) { m ->
            m.filled = seg + 1
            Sfx.play(SfxKind.tick)
            m.later(0.3) { it.advance() }
        }
    }

    private fun caughtWrong(i: Int) {
        tiles[i].state = SCState.wrong; tiles[i].t = 0f
        for (k in tiles.indices) if (k != i) { tiles[k].state = if (tiles[k].right) SCState.frozen else SCState.fading; tiles[k].t = 0f }
        glow = true
        missRun += 1
        paid = false
        botWave = -1
        gen += 1
        val seg = filled
        val s = word.segs[seg]
        val marked = word.text.mapIndexed { j, c -> if (owner[j] == seg) "*$c*" else "$c" }.joinToString("").replace("**", "")        // A spelling rule only explains a mix-up between spellings of the SAME sound.
        val rivals = (scSounds[s.sound]?.contest ?: emptyList()).map { it.first } + s.alts
        val rule = if (tiles[i].text in rivals || word.note != null) scRule(word, seg).first
        else "Hear ${scSounds[s.sound]?.label ?: s.sound} in ${word.text}? Write ${s.spell}."
        Main.async {
            val last = miss(delay = 2.6)
            lesson = SCLesson(s.spell, marked, rule)
            LibraryVoice.say(word.text, rate = 0.38f)
            if (last) return@async
            later(3.2) { m ->
                m.lesson = null
                m.startWave()
            }
        }
    }

    /** The right tile reached the desk: no heart — the wave just comes again. */
    private fun dropped() {
        missRun += 1
        for (t in tiles) if (t.state == SCState.falling) { t.state = SCState.fading; t.t = 0f }
        gen += 1
        later(0.6) { it.startWave() }
    }

    private fun finishWord() {
        done = true
        scrolls += 1
        Sfx.play(SfxKind.sparkle)
        burst(Offset(size.width * 0.3f, panelBottom - 90), "✨", 10)
        LibraryVoice.say(word.text, rate = 0.4f)
        later(1.5) { it.newWord() }
    }

    // MARK: Drawing helpers

    fun drawPos(t: SCTile): Offset = when (t.state) {
        SCState.flying -> {
            val e = 1 - (1 - t.t).toDouble().pow(3).toFloat()
            val arc = sin(e * PI).toFloat() * -60
            Offset(t.from.x + (t.to.x - t.from.x) * e, t.from.y + (t.to.y - t.from.y) * e + arc)
        }
        else -> {
            val y = tileY(t)
            Offset(tileX(t) + (sin(t.sway + y / 46) * 4).toFloat(), y)
        }
    }

    private fun burst(p: Offset, glyph: String, n: Int) {
        val still = LudusMotion.reduced
        for (k in 0 until n) {
            if (still) {
                val a = k.toDouble() / n * 2 * PI
                sparks.add(SCSpark(p.x + cos(a).toFloat() * 26, p.y + sin(a).toFloat() * 26, 0f, 0f, 1f, glyph, 18f))
                continue
            }
            val a = Random.nextDouble(0.0, 2 * PI)
            val v = Random.nextDouble(80.0, 200.0)
            sparks.add(SCSpark(p.x, p.y, (cos(a) * v).toFloat(), (sin(a) * v - 110).toFloat(), 1f, glyph, Random.nextDouble(16.0, 24.0).toFloat()))
        }
    }

    private fun stepSparks(dt: Double) {
        for (s in sparks) {
            s.life -= dt.toFloat() * 1.3f
            if (s.vx != 0f || s.vy != 0f) s.vy += (300 * dt).toFloat()
            s.x += s.vx * dt.toFloat()
            s.y += s.vy * dt.toFloat()
        }
        sparks.removeAll { it.life <= 0 }
    }

    /** One decision per wave, like a child: tap the right tile, or a wrong one. */
    override fun botAct(correct: Boolean) {
        val live = tiles.filter { it.state == SCState.falling && it.delay <= 0 && tileY(it) > panelBottom + 50 }
        if (botWave == waveNo || lesson != null) return
        val right = live.firstOrNull { it.right } ?: return
        val good = botRoll(waveNo, correct)
        val pick = if (good) right else live.filter { !it.right }.botPick() ?: return
        botWave = waveNo
        tap(drawPos(pick))
    }

    fun render(ds: DrawScope, measurer: androidx.compose.ui.text.TextMeasurer) {
        for (t in tiles) if (t.delay <= 0 || t.state != SCState.falling) ds.drawTile(t, measurer)
        for (s in sparks) ds.drawTextPt(measurer, s.glyph, sysFont(s.size), Offset(s.x, s.y), alpha = max(0f, min(1f, s.life)))
    }

    private fun DrawScope.drawTile(t: SCTile, measurer: androidx.compose.ui.text.TextMeasurer) {
        val p = drawPos(t)
        var k = 1f
        var alpha = 1f
        when (t.state) {
            SCState.flying -> k = 1 - t.t * 0.45f
            SCState.fading -> { alpha = 1 - t.t; k = 1 - t.t * 0.2f }
            SCState.wrong -> alpha = max(0f, 1 - t.t * 0.6f)
            else -> {}
        }
        val w = tileW * k
        val h = tileH * k
        val r = Rect(p.x - w / 2, p.y - h / 2, p.x + w / 2, p.y + h / 2)
        val lit = t.right && glow && (t.state == SCState.falling || t.state == SCState.frozen)
        if (lit) {
            val g = r.inflate(22f)
            drawOval(Brush.radialGradient(0f to colorHex(Lu.gold).opacity(0.9f * alpha), 0.2f / 0.85f to colorHex(Lu.gold).opacity(0.9f * alpha),
                1f to Color.Transparent, center = p, radius = w * 0.85f), g.topLeft, g.size)
        }
        drawRoundRect(Color.Black.opacity(0.28f * alpha), Offset(r.left + 2, r.top + 5), r.size, CornerRadius(10f))
        val wrong = t.state == SCState.wrong
        drawRoundRect(Brush.verticalGradient(if (wrong) listOf(colorHex(0xf0a08c), colorHex(0xd8624a)) else listOf(colorHex(0xfdf6e3), colorHex(0xead7a8)), r.top, r.bottom),
            r.topLeft, r.size, CornerRadius(10f), alpha = alpha)
        drawRoundRect(colorHex(0xb2442e).opacity(0.35f * alpha), Offset(r.left + 4, r.top + 4), Size(r.width - 8, r.height - 8), CornerRadius(7f), style = Stroke(1f))
        drawRoundRect(colorHex(if (wrong) 0x8a2a1a else if (lit) Lu.gold else 0x9c7b33).opacity(alpha), r.topLeft, r.size, CornerRadius(10f), style = Stroke(if (lit) 3.5f else 2.5f))
        for ((cx, cy) in listOf(r.left + 7 to r.top + 7, r.right - 7 to r.top + 7, r.left + 7 to r.bottom - 7, r.right - 7 to r.bottom - 7)) {
            drawCircle(colorHex(0xc99a2e).opacity(alpha), 2.5f, Offset(cx, cy))
        }
        drawTextPt(measurer, t.text, luSerif(tileFont * k, FontWeight.Bold).copy(color = colorHex(if (wrong) 0x4a1208 else 0x2a1608)), Offset(p.x, p.y - 1), alpha = alpha)
        if (wrong || lit) {
            val c = Offset(r.right - 6, r.top + 4)
            drawCircle(Color.White.opacity(alpha), 13f, c)
            drawCircle(colorHex((if (wrong) AnswerVerdict.wrong else AnswerVerdict.right).fill).opacity(alpha), 10.5f, c)
            drawTextPt(measurer, if (wrong) "✗" else "✓", luFont(16f).copy(color = Color.White), c, alpha = alpha)
        }
    }
}

// MARK: - Views

@Composable
fun ScriptoriumView(onClose: () -> Unit) {
    val model = remember { ScriptModel() }
    ArcadeShell(
        model,
        GameID.scrollCatcher.spec ?: GameSpec("Scriptorium", "", "", GameID.scrollCatcher),
        accent = Lu.mint,
        onClose = { LibraryVoice.stop(); onClose() },
        backdrop = { ScriptoriumHall(model) },
    ) { ScriptPlay(model) }
    DisposableEffect(Unit) { onDispose { LibraryVoice.stop() } }
}

@Composable
private fun ScriptPlay(model: ScriptModel) {
    val density = LocalDensity.current.density
    val measurer = rememberTextMeasurer(cacheSize = 24)
    val rootRef = remember { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(1) }
    Box(Modifier.fillMaxSize().onGloballyPositioned { rootRef[0] = it }) {
        // The falling tiles and sparks: one canvas, stepped every frame while playing.
        val t = rememberGameTime(model.phase)
        Canvas(
            Modifier.fillMaxSize().graphicsLayer()
                .semantics { contentDescription = "Letter tiles" }
                .pointerInput(Unit) { detectTapGestures { model.tap(Offset(it.x / density, it.y / density)) } },
        ) {
            val k = density
            val now = t.value
            model.step(now, Size(size.width / k, size.height / k))
            val dc = drawContext
            dc.transform.scale(k, k, Offset.Zero)
            model.render(this, measurer)
            dc.transform.scale(1 / k, 1 / k, Offset.Zero)
        }

        Column(Modifier.fillMaxWidth()) {
            HUDSpace(54f)
            Box(Modifier.padding(horizontal = 12.dp).onGloballyPositioned { c ->
                val root = rootRef[0] ?: return@onGloballyPositioned
                if (!root.isAttached || !c.isAttached) return@onGloballyPositioned
                model.panelBottom = root.localBoundingBoxOf(c, clipBounds = false).bottom / density
            }) {
                ScriptPage(model, rootRef)
            }
        }

        val shown = remember { arrayOfNulls<SCLesson>(1) }
        model.lesson?.let { shown[0] = it }
        AnimatedVisibility(model.lesson != null, Modifier.fillMaxSize(),
            enter = fadeIn(swiftSpring(0.35, 0.8)) + scaleIn(swiftSpring(0.35, 0.8), 0.85f),
            exit = fadeOut(easeOut(0.2)) + scaleOut(easeOut(0.2), 0.85f)) {
            Column(Modifier.fillMaxSize().padding(top = model.panelBottom.dp).padding(horizontal = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.weight(1f))
                shown[0]?.let { LessonCard(it) }
                Spacer(Modifier.weight(2f))
            }
        }
    }
}

/** The manuscript page: the picture (tap to hear), the word being written behind its illuminated
 *  initial, the sound boxes, and the sentence when there is one. */
@Composable
private fun ScriptPage(model: ScriptModel, rootRef: Array<androidx.compose.ui.layout.LayoutCoordinates?>) {
    val wd = model.word
    Column(
        Modifier.fillMaxWidth().pageBackground().pointerInput(Unit) { detectTapGestures { } }
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp), horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(72.dp).tap("Hear the word") { model.sayWord() }.testTag("scrip.picture")) { Picture(wd) }
            WrittenWord(model, Modifier.weight(1f))
        }
        SoundBoxes(model, rootRef)
        wd.sentence?.let { s ->
            LuText(blanked(s, wd.text), luSerif(17f, FontWeight.SemiBold).copy(fontStyle = FontStyle.Italic), colorHex(0x4a2a12),
                Modifier.tap("Hear the word") { model.sayWord() }, maxLines = 2, minimumScaleFactor = 0.7f, align = TextAlign.Center)
        }
    }
}

private fun blanked(s: String, word: String): String {
    val at = s.lowercase().indexOf(word.lowercase())
    if (at < 0) return s
    return s.substring(0, at) + "______" + s.substring(at + word.length)
}

@Composable
private fun Picture(wd: SCWord) {
    Box(Modifier.fillMaxSize().drawBehind {
        val k = density
        val r = size.minDimension / 2
        drawCircle(Brush.radialGradient(0f to colorHex(0xfff7e2), 4f / 40f to colorHex(0xfff7e2), 1f to colorHex(0xe9d3a0), center = center, radius = 40 * k), r)
        drawCircle(colorHex(0xb8862e), r, style = Stroke(3 * k))
        drawCircle(colorHex(0x7a2e1c).opacity(0.5f), r - 5 * k, style = Stroke(1 * k))
    }, contentAlignment = Alignment.Center) {
        if (wd.emoji.isEmpty()) Symbol("text.bubble.fill", 30f, colorHex(0x7a4a20))
        else LuText(wd.emoji, sysFont(42f))
        Box(Modifier.align(Alignment.BottomEnd).offset(3.dp, 3.dp).size(24.dp).drawBehind {
            drawCircle(colorHex(Lu.gold))
            drawCircle(colorHex(Lu.goldLine), size.minDimension / 2 - 0.75f * density, style = Stroke(1.5f * density))
        }, contentAlignment = Alignment.Center) {
            Symbol("speaker.wave.2.fill", 12f, colorHex(Lu.inkDark), weight = FontWeight.Bold)
        }
    }
}

/** Parchment on the slanted desk: cream vellum, ruled margins, a red-and-blue border. */
private fun Modifier.pageBackground(): Modifier = this
    .dropShadow(RoundedCornerShape(6.dp), Color.Black.opacity(0.45f), 10.dp, y = 6.dp)
    .drawBehind {
        val k = density
        drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xfaf0d6), colorHex(0xecd9ab))), cornerRadius = CornerRadius(6 * k))
        drawRoundRect(colorHex(0x9a3524).opacity(0.55f), Offset(5 * k, 5 * k), Size(size.width - 10 * k, size.height - 10 * k), CornerRadius(4 * k), style = Stroke(1.2f * k))
        drawRoundRect(colorHex(0x2b4c8c).opacity(0.45f), Offset(8 * k, 8 * k), Size(size.width - 16 * k, size.height - 16 * k), CornerRadius(3 * k), style = Stroke(1 * k))
        val clip = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(6 * k))) }
        clipPath(clip) {
            drawRect(Brush.radialGradient(0f to Color.Transparent, 90f / 260f to Color.Transparent, 1f to colorHex(0xb08a4a).opacity(0.28f),
                center = center, radius = 260 * k))
        }
    }

/** The word as the scribe writes it: an illuminated initial that gilds as the sounds fill in, then
 *  the rest in ink, with faint rules where letters are still to come. */
@Composable
private fun WrittenWord(model: ScriptModel, modifier: Modifier) {
    val wd = model.word
    val letters = wd.text.toList()
    val n = wd.segs.size
    val progress = model.filled.toFloat() / max(1, n)
    val rest = max(1, letters.size - 1)
    BoxWithConstraints(modifier.height(66.dp), contentAlignment = Alignment.CenterStart) {
        val slot = min(30f, (maxWidth.value - 70) / rest)
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Initial(if (written(model, 0)) letters[0].toString().uppercase() else null, progress, model.done, Modifier.size(62.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                for (j in 1 until max(2, letters.size)) {
                    Box(Modifier.size(slot.dp, (slot * 1.55f).dp), contentAlignment = Alignment.BottomCenter) {
                        Box(Modifier.fillMaxWidth().padding(horizontal = 2.dp).height(1.5.dp).drawBehind { drawRect(colorHex(0x8a5a2b).opacity(0.35f)) })
                        val on = j < letters.size && written(model, j)
                        val a by animateFloatAsState(if (on) 1f else 0f, swiftSpring(0.3, 0.55), label = "letter")
                        if (a > 0.001f && j < letters.size) {
                            Box(Modifier.padding(bottom = 2.dp).graphicsLayer {
                                val s = 0.3f + 0.7f * a
                                scaleX = s; scaleY = s; alpha = a.coerceIn(0f, 1f)
                                transformOrigin = TransformOrigin(0.5f, 1f)
                            }) {
                                LuText(letters[j].toString(), luSerif(slot * 1.25f, FontWeight.SemiBold), colorHex(0x2a1608), maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Letter `j` of the word is on the page. */
private fun written(m: ScriptModel, j: Int): Boolean = j < m.owner.size && m.owner[j] < m.filled

/** The illuminated initial: a lapis square with a red frame. Its letter appears in ink when the first
 *  sound is written; gold leaf rises through it with every sound after; finished, it shines. */
@Composable
private fun Initial(letter: String?, progress: Float, done: Boolean, modifier: Modifier) {
    val prog by animateFloatAsState(progress, easeOut(0.35), label = "gild")
    val shown = remember { arrayOfNulls<String>(1) }
    if (letter != null) shown[0] = letter
    val la by animateFloatAsState(if (letter != null) 1f else 0f, swiftSpring(0.35, 0.6), label = "initial")
    val sweep = remember { Animatable(0f) }
    LaunchedEffect(done) { if (done) { sweep.snapTo(0f); sweep.animateTo(1f, easeInOut(0.8)) } else sweep.snapTo(0f) }
    val measurer = rememberTextMeasurer()
    val doneGlow by animateFloatAsState(if (done) 1f else 0f, easeOut(0.35), label = "glow")
    Box(modifier
        .then(if (doneGlow > 0f) Modifier.dropShadow(RoundedCornerShape(4.dp), colorHex(Lu.gold).opacity(0.8f * doneGlow), 10.dp) else Modifier)
        .graphicsLayer()
        .drawWithContent {
            val k = density
            val s = size.width / k
            scalePt(k) {
                val clip = Path().apply { addRoundRect(RoundRect(0f, 0f, s, s, CornerRadius(4f))) }
                clipPath(clip) {
                    drawRect(colorHex(0x8a2a1c))
                    drawRoundRect(Brush.verticalGradient(listOf(colorHex(0x2f56a0), colorHex(0x1d3770)), 4f, s - 4), Offset(4f, 4f), Size(s - 8, s - 8), CornerRadius(3f))
                    val vine = Path().apply { moveTo(s * 0.16f, s * 0.84f); cubicTo(s * 0.1f, s * 0.3f, s * 0.6f, s * 0.1f, s * 0.84f, s * 0.16f) }
                    drawPath(vine, colorHex(0x6fa36a).opacity(0.75f), style = Stroke(1.6f, cap = StrokeCap.Round))
                    for (kk in 0 until 4) drawCircle(colorHex(if (kk % 2 == 0) 0xe8c25a else 0xf3ead2), 2.5f,
                        Offset(if (kk % 2 == 0) 8f else s - 8, if (kk < 2) 8f else s - 8))
                    val l = shown[0]
                    if (l != null && la > 0.001f) {
                        val st = luSerif(s * 0.66f, FontWeight.Black)
                        val c = Offset(s / 2, s / 2)
                        val sc = 0.4f + 0.6f * la
                        scale(sc, sc, c) {
                            drawTextPt(measurer, l, st.copy(color = Color.Black.opacity(0.5f)), Offset(c.x, c.y + 1), alpha = la)
                            drawTextPt(measurer, l, st.copy(color = colorHex(0xf3ead2)), c, alpha = la)
                            clipRect(0f, s - s * prog, s, s) {
                                drawTextPt(measurer, l, st.copy(brush = Brush.verticalGradient(listOf(colorHex(0xfff1a8), colorHex(0xe2a92a), colorHex(0xa8741a)))), c, alpha = la)
                            }
                        }
                    }
                    if (la < 0.999f) drawTextPt(measurer, "❦", sysFont(s * 0.42f).copy(color = colorHex(0xe8c25a).opacity(0.65f)), Offset(s / 2, s / 2), alpha = 1 - la)
                    if (done) {
                        val x = -s + 2 * s * sweep.value
                        rotate(20f, Offset(s / 2 + x, s / 2)) {
                            drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.opacity(0.75f), Color.Transparent), s / 2 + x - s * 0.2f, s / 2 + x + s * 0.2f),
                                Offset(s / 2 + x - s * 0.2f, -s), Size(s * 0.4f, s * 3), blendMode = BlendMode.Plus)
                        }
                    }
                }
                drawRoundRect(colorHex(if (done) Lu.gold else 0xc9952e), Offset(if (done) 1.5f else 1f, if (done) 1.5f else 1f),
                    Size(s - (if (done) 3f else 2f), s - (if (done) 3f else 2f)), CornerRadius(4f), style = Stroke(if (done) 3f else 2f))
            }
        })
}

private inline fun DrawScope.scalePt(k: Float, block: DrawScope.() -> Unit) {
    val dc = drawContext
    dc.transform.scale(k, k, Offset.Zero)
    block()
    dc.transform.scale(1 / k, 1 / k, Offset.Zero)
}

/** One box per sound. Filled boxes show the spelling in ink under the sound; the box now falling
 *  pulses. Tap any box to hear its sound. */
@Composable
private fun SoundBoxes(model: ScriptModel, rootRef: Array<androidx.compose.ui.layout.LayoutCoordinates?>) {
    val segs = model.word.segs
    val n = segs.size
    val density = LocalDensity.current.density
    // The pulse runs only in play: a paused game draws no frames (it holds full strength meanwhile).
    val pulseT = if (model.phase == ArcadeModel.Phase.playing) rememberInfiniteTransition(label = "pulse").animateFloat(0f, 1f,
        infiniteRepeatable(tween(700, easing = com.timpsonlyceum.ludus.core.SwiftEaseInOut), RepeatMode.Reverse), label = "p") else null
    BoxWithConstraints(Modifier.fillMaxWidth().height(54.dp), contentAlignment = Alignment.Center) {
        val bw = min(64f, (maxWidth.value - (n - 1) * 5) / n)
        val frames = remember(model.wordID) { HashMap<Int, Rect>() }
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            for (i in segs.indices) {
                val s = segs[i]
                val isFilled = i < model.filled
                val isNow = i == model.filled && !model.done && model.waves[i] != null
                val showLabel = isFilled || (model.waves[i]?.pure ?: true)
                val label = scSounds[s.sound]?.label ?: s.sound
                val scale by animateFloatAsState(if (isNow) 1.06f else 1f, swiftSpring(0.3, 0.55), label = "box")
                Box(
                    Modifier.size(bw.dp, 50.dp)
                        .onGloballyPositioned { c ->
                            val root = rootRef[0] ?: return@onGloballyPositioned
                            if (!root.isAttached || !c.isAttached) return@onGloballyPositioned
                            val r = root.localBoundingBoxOf(c, clipBounds = false)
                            frames[i] = Rect(r.left / density, r.top / density, r.right / density, r.bottom / density)
                            model.boxFrames = HashMap(frames)
                        }
                        .graphicsLayer { scaleX = scale; scaleY = scale }
                        .tap(if (isFilled) "Sound ${i + 1}, spelled ${s.spell}" else "Sound ${i + 1}") { model.saySound(i) }
                        .testTag("scrip.box.$i")
                        .drawBehind {
                            val k = density
                            drawRoundRect(colorHex(if (isFilled) (if (model.done) 0xd9e7b8 else 0xf1d98c) else 0xefe2bf), cornerRadius = CornerRadius(7 * k))
                            val lw = (if (isNow) 3f else 1.5f) * k
                            drawRoundRect(colorHex(if (isNow) 0xb2442e else 0xa88a5a).opacity(if (isNow) 0.4f + 0.6f * (pulseT?.value ?: 1f) else 1f),
                                Offset(lw / 2, lw / 2), Size(size.width - lw, size.height - lw), CornerRadius(7 * k - lw / 2), style = Stroke(lw))
                        }
                        .padding(horizontal = 2.dp),
                ) {
                    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        if (showLabel) LuText(label, luFont(min(15f, bw * 0.3f), FontWeight.Bold), colorHex(if (isFilled) 0x7a4a20 else 0x5a3412),
                            maxLines = 1, minimumScaleFactor = 0.7f)
                        else Symbol("ear", min(16f, bw * 0.32f), colorHex(0x5a3412), weight = FontWeight.Bold)
                        LuText(if (isFilled) s.spell else " ", luSerif(min(19f, bw * 0.42f), FontWeight.Bold), colorHex(0x2a1608), maxLines = 1, minimumScaleFactor = 0.7f)
                    }
                    if (isNow && model.hush) Box(Modifier.align(Alignment.TopEnd).padding(3.dp)) {
                        Symbol("speaker.wave.1.fill", 11f, colorHex(0xb2442e), weight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/** The miss card: the right spelling, the word with it marked, and the rule. */
@Composable
private fun LessonCard(lesson: SCLesson) {
    Column(
        Modifier.widthIn(max = 380.dp).fillMaxWidth().parchment(14f).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.drawBehind { drawRoundRect(colorHex(Lu.gold), cornerRadius = CornerRadius(8 * density)) }.padding(horizontal = 14.dp, vertical = 4.dp)) {
                LuText(lesson.spell, luSerif(30f, FontWeight.Bold), colorHex(0x2a1608))
            }
            androidx.compose.foundation.text.BasicText(libMarked(lesson.marked, 0x2a1608, 0xb2442e), Modifier.iosLineBox(luSerif(34f, FontWeight.Bold)),
                style = luSerif(34f, FontWeight.Bold), maxLines = 1, softWrap = false)
        }
        LuText(lesson.rule, luSerif(16f, FontWeight.SemiBold), colorHex(0x4a2a12), align = TextAlign.Center)
    }
}

// MARK: - The scriptorium

/** Stone walls, a tall arched window at dusk with its shaft of light, armaria of scrolls on both sides,
 *  and the monk's desk across the front: candle, open codex, inkwell and quill, and the scroll rack. */
@Composable
private fun ScriptoriumHall(model: ScriptModel) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth.value
        val h = maxHeight.value
        val deskTop = h * 0.86f
        PtCanvas(Modifier.fillMaxSize()) { sz -> drawRoom(sz, deskTop, measurer) }
        val t = rememberGameTime(paused = model.phase != ArcadeModel.Phase.playing, fps = 24.0)
        PtCanvas(Modifier.fillMaxSize()) { sz -> drawLiving(sz, deskTop, t.value) }
        val rw = min(150f, w * 0.32f)
        Box(Modifier.position(w - rw / 2 - 12, deskTop - 47).size(rw.dp, 58.dp)) { ScrollRack(model.scrolls, rw) }
    }
}

private fun windowRect(size: Size, deskTop: Float): Rect {
    val ww = min(170f, size.width * 0.38f)
    val top = size.height * 0.36f
    val bottom = deskTop - size.height * 0.1f
    return Rect(size.width / 2 - ww / 2, top, size.width / 2 + ww / 2, top + max(120f, bottom - top))
}

private fun arch(r: Rect): Path = Path().apply {
    val rad = r.width / 2
    moveTo(r.left, r.bottom)
    lineTo(r.left, r.top + rad)
    arcTo(Rect(r.center.x - rad, r.top, r.center.x + rad, r.top + 2 * rad), 180f, 180f, false)
    lineTo(r.right, r.bottom)
    close()
}

private fun DrawScope.drawRoom(size: Size, deskTop: Float, measurer: androidx.compose.ui.text.TextMeasurer) {
    val w = size.width
    val h = size.height
    drawRect(Brush.verticalGradient(listOf(colorHex(0x2e1d10), colorHex(0x5e432a), colorHex(0x6c4e31)), 0f, deskTop), size = size)
    val rowH = 30f
    val bw = 62f
    var row = 0
    var y = 0f
    while (y < deskTop) {
        var x = if (row % 2 == 0) 0f else -bw / 2
        var col = 0
        while (x < w) {
            val v = libHash(row * 31 + col, 7)
            val lift = 0.05f + 0.1f * (y / deskTop)
            drawRoundRect(colorHex(if (v > 0.5f) 0xc9a676 else 0xb8935f).opacity(lift + v * 0.06f), Offset(x + 1.5f, y + 1.5f), Size(bw - 3, rowH - 3), CornerRadius(3f))
            x += bw; col += 1
        }
        y += rowH; row += 1
    }

    // The window: dusk over the hills, leaded panes, a stone surround and sill.
    val win = windowRect(size, deskTop)
    val surround = win.inflate(13f)
    drawPath(arch(surround), Brush.horizontalGradient(listOf(colorHex(0xd8b98a), colorHex(0xa88456)), surround.left, surround.right))
    drawPath(arch(surround), colorHex(0x5a3d22).opacity(0.6f), style = Stroke(2f))
    clipPath(arch(win)) {
        drawRect(Brush.verticalGradient(listOf(colorHex(0x1d2a5c), colorHex(0x4d5f9e), colorHex(0xe9a868), colorHex(0xf6d08c)), win.top, win.bottom), win.topLeft, win.size)
        drawOval(colorHex(0xfff4d0), Offset(win.left + win.width * 0.66f, win.top + win.width * 0.32f), Size(16f, 16f))
        drawOval(colorHex(0x24336a), Offset(win.left + win.width * 0.66f + 5, win.top + win.width * 0.32f - 3), Size(15f, 15f))
        drawOval(Color.White.opacity(0.8f), Offset(win.left + win.width * 0.25f, win.top + win.width * 0.45f), Size(3f, 3f))
        val hills = Path().apply {
            moveTo(win.left, win.bottom - win.height * 0.2f)
            cubicTo(win.left + win.width * 0.35f, win.bottom - win.height * 0.36f, win.left + win.width * 0.6f, win.bottom - win.height * 0.1f, win.right, win.bottom - win.height * 0.26f)
            lineTo(win.right, win.bottom); lineTo(win.left, win.bottom); close()
        }
        drawPath(hills, colorHex(0x4a4a3a))
        val near = Path().apply {
            moveTo(win.left, win.bottom - win.height * 0.08f)
            quadraticTo(win.center.x, win.bottom - win.height * 0.2f, win.right, win.bottom - win.height * 0.12f)
            lineTo(win.right, win.bottom); lineTo(win.left, win.bottom); close()
        }
        drawPath(near, colorHex(0x2c3524))
        for ((fx, hh) in listOf(0.24f to 0.3f, 0.31f to 0.22f, 0.78f to 0.27f)) {
            val cx = win.left + win.width * fx
            val base = win.bottom - win.height * 0.12f
            drawOval(colorHex(0x1c2618), Offset(cx - 6, base - win.height * hh), Size(12f, win.height * hh + 4))
        }
        val lead = Path()
        val step = 22f
        var k = -win.height
        while (k < win.width + win.height) {
            lead.moveTo(win.left + k, win.top); lead.lineTo(win.left + k - win.height, win.bottom)
            lead.moveTo(win.left + k, win.top); lead.lineTo(win.left + k + win.height, win.bottom)
            k += step
        }
        drawPath(lead, colorHex(0x241608).opacity(0.55f), style = Stroke(1.2f))
        drawRect(colorHex(0x3a2614), Offset(win.center.x - 2.5f, win.top), Size(5f, win.height))
        drawRect(colorHex(0x3a2614), Offset(win.left, win.top + win.height * 0.55f), Size(win.width, 4f))
    }
    drawRoundRect(colorHex(0xc4a274), Offset(surround.left - 8, win.bottom), Size(surround.width + 16, 12f), CornerRadius(2f))
    drawTextPt(measurer, "🪴", sysFont(22f), Offset(win.left + 12, win.bottom - 9))

    // The light shaft from the window down to the desk.
    val shaft = Path().apply {
        moveTo(win.left + 6, win.center.y); lineTo(win.right - 6, win.top + win.width * 0.4f)
        lineTo(w * 0.86f, deskTop); lineTo(w * 0.22f, deskTop); close()
    }
    drawPath(shaft, Brush.verticalGradient(listOf(colorHex(0xffd894).opacity(0.22f), colorHex(0xffd894).opacity(0.03f)), win.top, deskTop))

    // Armaria — tall scroll cupboards at both sides.
    val caseW = min(78f, w * 0.18f)
    val caseTop = h * 0.3f
    for (side in 0 until 2) {
        val x0 = if (side == 0) -6f else w - caseW + 6
        val frame = Rect(x0, caseTop, x0 + caseW, deskTop)
        drawRect(Brush.horizontalGradient(listOf(colorHex(0x5a3518), colorHex(0x3a2210)), frame.left, frame.right), frame.topLeft, frame.size)
        drawRect(colorHex(0x6e4422), Offset(frame.left - 4, caseTop - 10), Size(caseW + 8, 12f))
        val rows = max(3, ((frame.height - 10) / 52).toInt())
        val cellH = (frame.height - 10) / rows
        for (r in 0 until rows) {
            val cell = Rect(frame.left + 7, frame.top + 6 + r * cellH, frame.left + 7 + caseW - 14, frame.top + 6 + r * cellH + cellH - 6)
            drawRoundRect(colorHex(0x1e1108), cell.topLeft, cell.size, CornerRadius(2f))
            val d = min(15f, (cell.width - 6) / 4)
            val base = 2 + (libHash(side * 50 + r * 7, 3) * 2.99f).toInt()
            for (rw in 0 until base) {
                val kk = base - rw
                for (e in 0 until kk) {
                    val cx = cell.center.x + (e - (kk - 1) / 2f) * (d + 1)
                    val cy = cell.bottom - d / 2 - 2 - rw * (d - 1.5f)
                    if (cy - d / 2 <= cell.top + 2) continue
                    val rr = Rect(cx - d / 2, cy - d / 2, cx + d / 2, cy + d / 2)
                    drawOval(colorHex(listOf(0xe8d4a6, 0xd9c08a, 0xf0e2c0)[(r + e + rw) % 3]).opacity(0.85f), rr.topLeft, rr.size)
                    val i1 = rr.deflate(d * 0.18f)
                    drawOval(colorHex(0xa88456).opacity(0.7f), i1.topLeft, i1.size, style = Stroke(0.8f))
                    val i2 = rr.deflate(d * 0.4f)
                    drawOval(colorHex(0x7a4a22), i2.topLeft, i2.size)
                }
            }
            if (libHash(side * 9 + r * 3, 11) > 0.5f) drawRect(colorHex(0xb2442e), Offset(cell.right - 9, cell.top + 3), Size(5f, 12f))
        }
    }

    // The desk across the front: a slanted writing top over a carved walnut front.
    val slope = Path().apply {
        moveTo(-10f, deskTop + 4); lineTo(6f, deskTop - 18); lineTo(w - 6, deskTop - 18); lineTo(w + 10, deskTop + 4); close()
    }
    drawPath(slope, Brush.verticalGradient(listOf(colorHex(0x8e5c33), colorHex(0x6b4024)), deskTop - 18, deskTop + 4))
    drawRect(colorHex(0xb07a45), Offset(-10f, deskTop + 4), Size(w + 20, 7f))
    drawRect(Brush.verticalGradient(listOf(colorHex(0x5a341a), colorHex(0x2e1a0c)), deskTop + 11, h), Offset(-10f, deskTop + 11), Size(w + 20, h - deskTop))
    val arches = max(4, (w / 70).toInt())
    for (k in 0 until arches) {
        val aw = w / arches
        val r = Rect(k * aw + 10, deskTop + 24, k * aw + 10 + aw - 20, deskTop + 24 + min(60f, h - deskTop - 34))
        drawPath(arch(r), colorHex(0x1e1006).opacity(0.6f), style = Stroke(3f))
        drawPath(arch(r.translate(1f, 1f)), colorHex(0x8a5a33).opacity(0.35f), style = Stroke(1f))
    }

    // The open codex in the middle of the desk.
    val bx = w * 0.42f
    val by = deskTop - 12
    for (side in listOf(-1f, 1f)) {
        val page = Path().apply {
            moveTo(bx, by + 4)
            quadraticTo(bx + side * 28, by - 6, bx + side * 58, by + 2)
            lineTo(bx + side * 52, by - 30)
            quadraticTo(bx + side * 26, by - 36, bx, by - 26)
            close()
        }
        drawPath(page, colorHex(if (side < 0) 0xf1e3bf else 0xe8d6aa))
        drawPath(page, colorHex(0x8a6a3a).opacity(0.6f), style = Stroke(1f))
        for (ln in 0 until 4) {
            val yy = by - 22 + ln * 6
            drawLine(colorHex(0x5a3a1a).opacity(0.35f), Offset(bx + side * 10, yy), Offset(bx + side * 44, yy - 1), 1.2f)
        }
    }
    drawRect(colorHex(0x2f56a0), Offset(bx - 46, by - 25), Size(9f, 10f))
    drawLine(colorHex(0x6a4a22), Offset(bx, by - 26), Offset(bx, by + 4), 1.5f)

    // Inkwell and quill.
    val ix = w * 0.56f
    val iy = deskTop - 14
    drawOval(Color.Black.opacity(0.3f), Offset(ix - 14, iy - 4), Size(28f, 10f))
    drawRoundRect(colorHex(0x1b1f2e), Offset(ix - 12, iy - 20), Size(24f, 20f), CornerRadius(8f))
    drawRoundRect(colorHex(0x2a3044), Offset(ix - 7, iy - 25), Size(14f, 7f), CornerRadius(2f))
    drawOval(Color.White.opacity(0.25f), Offset(ix - 8, iy - 17), Size(5f, 8f))
    val shaftQ = Path().apply { moveTo(ix - 1, iy - 22); quadraticTo(ix + 4, iy - 60, ix + 30, iy - 84) }
    drawPath(shaftQ, colorHex(0xd8c8a8), style = Stroke(1.6f))
    val vane = Path().apply {
        moveTo(ix + 3, iy - 40)
        quadraticTo(ix - 6, iy - 82, ix + 34, iy - 92)
        quadraticTo(ix + 30, iy - 56, ix + 8, iy - 36)
        close()
    }
    drawPath(vane, Brush.linearGradient(listOf(colorHex(0xfaf6ec), colorHex(0xcfc4ae)), Offset(ix, iy - 90), Offset(ix + 20, iy - 40)))

    // Candle holder (the flame is alive — see drawLiving).
    val cx = w * 0.13f
    val cy = deskTop - 12
    drawOval(colorHex(0xa8782a), Offset(cx - 20, cy - 4), Size(40f, 11f))
    drawOval(colorHex(0xe0b04a), Offset(cx - 16, cy - 6), Size(32f, 8f))
    drawRoundRect(Brush.horizontalGradient(listOf(colorHex(0xf8efd8), colorHex(0xd9c9a2)), cx - 7, cx + 7), Offset(cx - 7, cy - 50), Size(14f, 46f), CornerRadius(3f))
    drawOval(colorHex(0xf8efd8), Offset(cx - 3, cy - 46), Size(5f, 14f))

    // Vignette so the page and tiles pop.
    val inner = min(w, h) * 0.35f
    val outer = max(w, h) * 0.75f
    drawRect(Brush.radialGradient(0f to Color.Transparent, inner / outer to Color.Transparent, 1f to Color.Black.opacity(0.45f),
        center = Offset(w / 2, h * 0.55f), radius = outer), size = size)
}

/** The living bits: the candle flame and its glow, and dust motes drifting in the window light. */
private fun DrawScope.drawLiving(size: Size, deskTop: Float, t: Double) {
    val w = size.width
    val cx = w * 0.13f
    val fy = deskTop - 12 - 50
    val flick = (sin(t * 9) * 0.5 + sin(t * 13.7) * 0.3).toFloat()
    drawOval(Brush.radialGradient(0f to colorHex(0xffc46b).opacity(0.32f + flick * 0.04f), 4f / 90f to colorHex(0xffc46b).opacity(0.32f + flick * 0.04f),
        1f to Color.Transparent, center = Offset(cx, fy), radius = 90f), Offset(cx - 90, fy - 90), Size(180f, 180f))
    val fh = 20 + flick * 3
    val flame = Path().apply {
        moveTo(cx, fy - fh)
        quadraticTo(cx + 9 + flick * 2, fy - 4, cx, fy + 2)
        quadraticTo(cx - 9 + flick * 2, fy - 4, cx, fy - fh)
    }
    drawPath(flame, Brush.verticalGradient(listOf(colorHex(0xfff3c0), colorHex(0xffa53a)), fy - fh, fy))
    drawOval(colorHex(0x6a8ad8).opacity(0.7f), Offset(cx - 2.5f, fy - 7), Size(5f, 8f))
    val win = windowRect(size, deskTop)
    for (i in 0 until 14) {
        val a = libHash(i, 5).toDouble()
        val b = libHash(i, 9).toDouble()
        val period = 14 + a * 10
        val ph = ((t / period + b) % 1.0).let { if (it < 0) it + 1 else it }
        val y = win.center.y + ph.toFloat() * (deskTop - win.center.y)
        val span = (w * 0.86f - w * 0.22f) * ph.toFloat() + win.width * (1 - ph).toFloat()
        val x0 = win.left + (w * 0.22f - win.left) * ph.toFloat()
        val x = x0 + span * a.toFloat() + (sin(t * 0.7 + i) * 6).toFloat()
        drawOval(colorHex(0xfff0c8).opacity((0.5 * sin(ph * PI)).toFloat()), Offset(x, y), Size(2.6f, 2.6f))
    }
}

/** The rack on the desk: each finished word is rolled up and laid on the pile (up to 10 shown). */
@Composable
private fun ScrollRack(count: Int, width: Float) {
    val sw = width / 4.3f
    val sh = 16f
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(7.dp).drawBehind { drawRoundRect(colorHex(0x4a2a12), cornerRadius = CornerRadius(3 * density)) })
        for (k in 0 until min(count, 10)) {
            androidx.compose.runtime.key(k) {
                val (row, col) = rackSlot(k)
                val perRow = 4 - row
                val x = (col - (perRow - 1) / 2f) * (sw + 2)
                val a = remember { Animatable(0f) }
                LaunchedEffect(Unit) { a.animateTo(1f, swiftSpring(0.4, 0.6)) }
                Box(Modifier.align(Alignment.BottomCenter).offset(x.dp, (-7 - row * (sh - 1)).dp).size(sw.dp, sh.dp).graphicsLayer {
                    val v = a.value
                    val s = 0.2f + 0.8f * v
                    scaleX = s; scaleY = s; alpha = v.coerceIn(0f, 1f)
                    translationY = -40f * (1 - v) * density
                }) { ScrollRoll(listOf(0xf3e5c0, 0xead39c, 0xf6ebd2)[k % 3], listOf(0xb2442e, 0x2f56a0, 0x5a8a3a)[k % 3]) }
            }
        }
        if (count > 10) {
            Box(Modifier.align(Alignment.BottomCenter).offset((width / 2 - 10).dp, (-74).dp)) {
                Box(Modifier.drawBehind { drawRoundRect(colorHex(Lu.gold), cornerRadius = CornerRadius(size.height / 2)) }.padding(horizontal = 6.dp, vertical = 1.dp)) {
                    LuText("×$count", luFont(13f), colorHex(Lu.inkDark))
                }
            }
        }
    }
}

/** Pyramid slots: 4 on the bottom row, then 3, 2, 1. */
private fun rackSlot(k0: Int): Pair<Int, Int> {
    var k = k0
    var row = 0
    while (k >= 4 - row) { k -= 4 - row; row += 1 }
    return row to k
}

@Composable
private fun ScrollRoll(tint: Int, ribbon: Int) {
    Canvas(Modifier.fillMaxSize()) {
        val k = density
        val r = CornerRadius(size.height / 2)
        drawRoundRect(Brush.verticalGradient(listOf(colorHex(tint), luShade(tint, -40))), cornerRadius = r)
        drawRoundRect(colorHex(0x7a5a2a).opacity(0.6f), Offset(0.5f * k, 0.5f * k), Size(size.width - k, size.height - k), r, style = Stroke(1 * k))
        drawRect(colorHex(ribbon), Offset(size.width / 2 - 2 * k, 0f), Size(4 * k, size.height))
        drawCircle(colorHex(0x8a5a2b), 3 * k, Offset(4 * k, size.height / 2))
        drawCircle(colorHex(0x8a5a2b), 3 * k, Offset(size.width - 4 * k, size.height / 2))
    }
}
