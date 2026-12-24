package com.timpsonlyceum.ludus.games.library

import com.timpsonlyceum.ludus.core.botPick
import com.timpsonlyceum.ludus.core.LudusDice
import com.timpsonlyceum.ludus.core.diceShuffled
import com.timpsonlyceum.ludus.core.dicePick
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.AnswerVerdict
import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.core.GameSpec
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
import com.timpsonlyceum.ludus.core.answerMark
import com.timpsonlyceum.ludus.core.answerStroke
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.dropShadow
import com.timpsonlyceum.ludus.core.easeIn
import com.timpsonlyceum.ludus.core.easeInOut
import com.timpsonlyceum.ludus.core.fixedSize
import com.timpsonlyceum.ludus.core.linear
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luShade
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.rememberGameTime
import com.timpsonlyceum.ludus.core.shadow
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.HUDSpace
import com.timpsonlyceum.ludus.kit.LibrarySpeakerButton
import com.timpsonlyceum.ludus.kit.libHash
import com.timpsonlyceum.ludus.kit.libMarked
import com.timpsonlyceum.ludus.kit.libraryShake
import com.timpsonlyceum.ludus.kit.parchment
import com.timpsonlyceum.ludus.kit.shellFrame
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

// MARK: - Polyphemus Is Hungry  (Word Wizards · feed)  — PolyphemusView.swift
//
// A big, dim, lovable Cyclops only eats foods that have the sound on his bib (every pictured plate
// is a food). Drag a plate into his mouth — or tap it to HEAR it (free: the plate lifts) and tap it
// again to feed it. The right one he chomps; a wrong one turns him green — "BLEH!" — he spits it
// across the room, then the right plate glows and he gulps it, so every miss shows the answer
// (a rhyme miss highlights the shared ending: k*ite* / n*ight*). A 🔊 button (and once per round,
// automatically) says the cue. He sits in his cave on the Sicilian shore; clay plates, wooden table.
//
// Difficulty is continuous (GameKit `d`) — see `PPlan`: first sounds with pictures → named foods →
// blends & digraphs → ending sounds & long vowels → rhymes → prefixes & suffixes by meaning → beats &
// stress (d 8) → silent letters & homographs (d 8.8); plates 2 → 4; pictures fade out of the sound
// rounds; a patience bar from d 5 (18 s → 8 s), started only after he has asked.

// MARK: Word data

private data class PFood(val word: String, val emoji: String)
private fun f(w: String, e: String) = PFood(w, e)

/** A first-sound group (levels I–II). `sound` joins letters that start the same way (c / k). */
private class PLetter(val letter: String, val sound: String, val cue: PFood, val easy: List<PFood>, val more: List<PFood>) {
    val all: List<PFood> get() = easy + more
}

private val pLetters: List<PLetter> = listOf(
    PLetter("b", "b", f("bear", "🐻"), listOf(f("banana", "🍌"), f("bread", "🍞")),
        listOf(f("burger", "🍔"), f("broccoli", "🥦"), f("bagel", "🥯"))),
    PLetter("c", "k", f("cat", "🐱"), listOf(f("carrot", "🥕"), f("cake", "🍰"), f("cookie", "🍪"), f("corn", "🌽"), f("cupcake", "🧁")),
        listOf(f("coconut", "🥥"))),
    PLetter("p", "p", f("pig", "🐷"), listOf(f("pizza", "🍕"), f("pear", "🍐"), f("pie", "🥧"), f("popcorn", "🍿")),
        listOf(f("peach", "🍑"), f("potato", "🥔"), f("pineapple", "🍍"), f("pancakes", "🥞"))),
    PLetter("m", "m", f("monkey", "🐵"), listOf(f("milk", "🥛"), f("mushroom", "🍄")), listOf(f("mango", "🥭"), f("melon", "🍈"))),
    PLetter("t", "t", f("tiger", "🐯"), listOf(f("tomato", "🍅"), f("taco", "🌮")), listOf()),
    PLetter("h", "h", f("horse", "🐴"), listOf(f("hot dog", "🌭")), listOf(f("honey", "🍯"))),
    PLetter("l", "l", f("lion", "🦁"), listOf(f("lemon", "🍋")), listOf(f("lollipop", "🍭"))),
    PLetter("w", "w", f("wolf", "🐺"), listOf(f("watermelon", "🍉"), f("waffle", "🧇")), listOf()),
    PLetter("s", "s", f("sun", "☀️"), listOf(f("sandwich", "🥪"), f("salad", "🥗")), listOf(f("sushi", "🍣"))),
    PLetter("d", "d", f("dog", "🐶"), listOf(), listOf(f("donut", "🍩"), f("dumpling", "🥟"))),
    PLetter("f", "f", f("fox", "🦊"), listOf(), listOf(f("fries", "🍟"), f("fish", "🐟"))),
    PLetter("g", "g", f("goat", "🐐"), listOf(), listOf(f("grapes", "🍇"), f("garlic", "🧄"))),
    PLetter("n", "n", f("nose", "👃"), listOf(), listOf(f("noodles", "🍜"))),
    PLetter("r", "r", f("rabbit", "🐰"), listOf(), listOf(f("rice", "🍚"))),
    PLetter("k", "k", f("key", "🔑"), listOf(), listOf(f("kiwi", "🥝"))),
    PLetter("a", "a", f("ant", "🐜"), listOf(), listOf(f("apple", "🍎"), f("avocado", "🥑"))),
    PLetter("e", "e", f("elephant", "🐘"), listOf(), listOf(f("egg", "🥚"))),
    PLetter("o", "o", f("octopus", "🐙"), listOf(), listOf(f("olive", "🫒"))),
)

/** Sounds too alike to pit against each other at level I. */
private val pAlike: List<Set<String>> = listOf(setOf("b", "p", "d"), setOf("m", "n"), setOf("k", "g"), setOf("t", "d"), setOf("f", "v"), setOf("a", "e", "o"))
private fun pConfusable(a: String, b: String) = pAlike.any { a in it && b in it }

private enum class PKind { letter, start, end, vowel, rhyme, affix, syllables, stress, silent, homograph }

/** A level III+ deck: what he wants (`bib`), an example (`cue`), right answers (`yes`) and
 *  look-alike wrong ones (`no`). The two lists never overlap, so each round has one right plate. */
private class PSet(val kind: PKind, val bib: String, val cue: PFood, val yes: List<PFood>, val no: List<PFood>)

private fun w(list: String): List<PFood> = list.split(",").map { f(it.trim(), "") }

// III — the start of the word. Every plate is a FOOD.
private val pStarts: List<PSet> = listOf(
    PSet(PKind.start, "ch", f("chair", "🪑"),
        listOf(f("cheese", "🧀"), f("cherries", "🍒"), f("chocolate", "🍫"), f("chicken", "🍗"), f("chestnut", "🌰")),
        listOf(f("carrot", "🥕"), f("cake", "🍰"), f("cookie", "🍪"), f("corn", "🌽"), f("cupcake", "🧁"), f("honey", "🍯"))),
    PSet(PKind.start, "sh", f("shark", "🦈"),
        listOf(f("shrimp", "🍤"), f("shaved ice", "🍧"), f("shake", "🥤")),
        listOf(f("sandwich", "🥪"), f("salad", "🥗"), f("sushi", "🍣"), f("hot dog", "🌭"))),
    PSet(PKind.start, "br", f("brick", "🧱"),
        listOf(f("bread", "🍞"), f("broccoli", "🥦")),
        listOf(f("banana", "🍌"), f("burger", "🍔"), f("bagel", "🥯"), f("bacon", "🥓"), f("rice", "🍚"))),
    PSet(PKind.start, "cr", f("crown", "👑"),
        listOf(f("croissant", "🥐"), f("crab", "🦀"), f("cracker", "🍘")),
        listOf(f("carrot", "🥕"), f("cake", "🍰"), f("cookie", "🍪"), f("corn", "🌽"), f("cupcake", "🧁"), f("rice", "🍚"))),
    PSet(PKind.start, "sp", f("spider", "🕷️"),
        listOf(f("spaghetti", "🍝"), f("spinach", "🥬")),
        listOf(f("sandwich", "🥪"), f("salad", "🥗"), f("sushi", "🍣"), f("pizza", "🍕"), f("pie", "🥧"))),
    PSet(PKind.start, "st", f("star", "⭐"),
        listOf(f("strawberry", "🍓"), f("steak", "🥩"), f("stew", "🍲")),
        listOf(f("sandwich", "🥪"), f("salad", "🥗"), f("sushi", "🍣"), f("taco", "🌮"), f("tomato", "🍅"))),
    PSet(PKind.start, "fl", f("flower", "🌸"),
        listOf(f("flatbread", "🫓"), f("flan", "🍮")),
        listOf(f("fries", "🍟"), f("fish", "🐟"), f("lemon", "🍋"), f("lollipop", "🍭"))),
    PSet(PKind.start, "fr", f("frog", "🐸"),
        listOf(f("fries", "🍟"), f("fried egg", "🍳")),
        listOf(f("fish", "🐟"), f("flatbread", "🫓"), f("flan", "🍮"), f("rice", "🍚"))),
    PSet(PKind.start, "sw", f("swan", "🦢"),
        listOf(f("sweet potato", "🍠"), f("sweets", "🍬")),
        listOf(f("sushi", "🍣"), f("salad", "🥗"), f("sandwich", "🥪"), f("waffle", "🧇"), f("watermelon", "🍉"))),
    PSet(PKind.start, "pr", f("prince", "🤴"),
        listOf(f("pretzel", "🥨"), f("prawn", "🦐")),
        listOf(f("pizza", "🍕"), f("pear", "🍐"), f("pie", "🥧"), f("popcorn", "🍿"), f("rice", "🍚"))),
)

// IV — the end of the word, and long vowels (foods only).
private val pEnds: List<PSet> = listOf(
    PSet(PKind.end, "-ch", f("beach", "🏖️"),
        listOf(f("peach", "🍑"), f("spinach", "🥬")),
        listOf(f("pear", "🍐"), f("salad", "🥗"), f("bread", "🍞"), f("corn", "🌽"), f("rice", "🍚"), f("milk", "🥛"))),
    PSet(PKind.end, "-n", f("sun", "☀️"),
        listOf(f("corn", "🌽"), f("popcorn", "🍿"), f("melon", "🍈"), f("lemon", "🍋"), f("onion", "🧅"), f("bacon", "🥓")),
        listOf(f("pear", "🍐"), f("rice", "🍚"), f("egg", "🥚"), f("cake", "🍰"), f("peach", "🍑"), f("milk", "🥛"), f("steak", "🥩"))),
    PSet(PKind.end, "-t", f("hat", "🎩"),
        listOf(f("carrot", "🥕"), f("coconut", "🥥"), f("peanut", "🥜")),
        listOf(f("pear", "🍐"), f("rice", "🍚"), f("corn", "🌽"), f("egg", "🥚"), f("cake", "🍰"), f("peach", "🍑"), f("milk", "🥛"))),
    PSet(PKind.end, "-k", f("duck", "🦆"),
        listOf(f("milk", "🥛"), f("steak", "🥩")),
        listOf(f("pear", "🍐"), f("rice", "🍚"), f("corn", "🌽"), f("egg", "🥚"), f("peach", "🍑"), f("bread", "🍞"))),
    PSet(PKind.end, "-g", f("pig", "🐷"),
        listOf(f("egg", "🥚"), f("hot dog", "🌭")),
        listOf(f("pear", "🍐"), f("rice", "🍚"), f("corn", "🌽"), f("peach", "🍑"), f("milk", "🥛"), f("cake", "🍰"))),
    PSet(PKind.vowel, "long a", f("cake", "🍰"),
        listOf(f("grapes", "🍇"), f("steak", "🥩"), f("bagel", "🥯")),
        listOf(f("apple", "🍎"), f("salad", "🥗"), f("banana", "🍌"), f("avocado", "🥑"))),
    PSet(PKind.vowel, "long i", f("kite", "🪁"),
        listOf(f("pie", "🥧"), f("rice", "🍚"), f("fries", "🍟"), f("pineapple", "🍍"), f("ice cream", "🍨")),
        listOf(f("fish", "🐟"), f("milk", "🥛"), f("chicken", "🍗"), f("shrimp", "🍤"), f("spinach", "🥬"))),
    PSet(PKind.vowel, "long o", f("goat", "🐐"),
        listOf(f("coconut", "🥥"), f("donut", "🍩"), f("taco", "🌮"), f("mango", "🥭")),
        listOf(f("olive", "🫒"), f("popcorn", "🍿"), f("hot dog", "🌭"), f("lollipop", "🍭"), f("broccoli", "🥦"))),
    PSet(PKind.vowel, "long e", f("bee", "🐝"),
        listOf(f("cheese", "🧀"), f("peach", "🍑"), f("beans", "🫘"), f("meat", "🍖")),
        listOf(f("egg", "🥚"), f("bread", "🍞"), f("lemon", "🍋"), f("melon", "🍈"), f("pepper", "🫑"))),
)

// V — rhymes (words only). Spelling traps on both sides.
private val pRhymes: List<PSet> = listOf(
    PSet(PKind.rhyme, "night", f("night", "🌙"), w("kite, light, white, bright, bite, height, fight"), w("eight, weight, net, knit, nut, nice, nine, neat")),
    PSet(PKind.rhyme, "cat", f("cat", "🐱"), w("hat, bat, mat, flat, that, rat"), w("cut, kit, cap, cot, can, coat")),
    PSet(PKind.rhyme, "cake", f("cake", "🍰"), w("lake, snake, make, bake, break, steak"), w("cook, back, kick, cape, cane, cap")),
    PSet(PKind.rhyme, "bee", f("bee", "🐝"), w("tree, three, key, sea, me, ski"), w("bye, bay, bow, bed, buy, boy")),
    PSet(PKind.rhyme, "sock", f("sock", "🧦"), w("clock, rock, knock, block, lock"), w("sack, sick, stuck, soak, sing")),
    PSet(PKind.rhyme, "ring", f("ring", "💍"), w("king, sing, swing, wing, thing, spring"), w("rang, rung, ran, rain, rug")),
    PSet(PKind.rhyme, "boat", f("boat", "⛵"), w("goat, coat, note, wrote, float, throat"), w("boot, bat, but, bought, bone")),
    PSet(PKind.rhyme, "blue", f("blue", "🔵"), w("shoe, two, glue, flew, zoo, you, through"), w("blow, low, toe, bee, bell")),
    PSet(PKind.rhyme, "sun", f("sun", "☀️"), w("fun, run, bun, one, done, won, ton"), w("sin, fan, soon, gone, on, seen")),
    PSet(PKind.rhyme, "bear", f("bear", "🐻"), w("chair, hair, pear, square, where, there, air"), w("deer, bar, here, ear, fear")),
    PSet(PKind.rhyme, "door", f("door", "🚪"), w("four, more, floor, store, roar, snore"), w("deer, dare, hour, star, dog")),
)

// VI — word parts by meaning. The "no" words merely LOOK like they have the part.
private val pAffixes: List<PSet> = listOf(
    PSet(PKind.affix, "un- im- in- dis-", f("NOT", ""),
        w("unhappy, unkind, unsafe, unfair, untrue, impossible, impolite, incorrect, dislike"),
        w("uncle, under, unicorn, insect, invite, inside, important, island, dish")),
    PSet(PKind.affix, "re-", f("AGAIN", ""), w("redo, rewrite, refill, replay, reread, retell, rebuild"), w("ready, real, reach, red, river, rest")),
    PSet(PKind.affix, "pre-", f("BEFORE", ""), w("preview, preheat, pretest, preschool"), w("pretty, press, prize, pray, prince")),
    PSet(PKind.affix, "-ful", f("FULL OF", ""), w("joyful, helpful, careful, hopeful, playful, colorful, thankful"), w("bully, pull, fuel, follow, flute")),
    PSet(PKind.affix, "-less", f("WITHOUT", ""), w("fearless, helpless, careless, sleepless, endless, toothless"), w("bless, unless, lesson, dress, chess")),
    PSet(PKind.affix, "-er", f("A PERSON WHO", ""), w("teacher, baker, painter, farmer, singer, swimmer, writer"), w("water, river, under, never, paper, after, corner")),
    PSet(PKind.affix, "-able", f("CAN BE", ""), w("washable, readable, breakable, bendable, fixable, drinkable"), w("table, cable, stable, fable, vegetable")),
    PSet(PKind.affix, "mis-", f("WRONGLY", ""), w("misspell, misread, misplace, misbehave, misprint"), w("mist, mister, mitten, mixture, minute")),
)

// VII — beats (syllables) and stress, on foods: each food split into its beats, the STRESSED beat in capitals.
private val pBeats: Map<String, Pair<String, String>> = mapOf(
    "corn" to ("🌽" to "CORN"), "rice" to ("🍚" to "RICE"), "cheese" to ("🧀" to "CHEESE"), "bread" to ("🍞" to "BREAD"),
    "egg" to ("🥚" to "EGG"), "milk" to ("🥛" to "MILK"), "peach" to ("🍑" to "PEACH"), "steak" to ("🥩" to "STEAK"),
    "fries" to ("🍟" to "FRIES"), "grapes" to ("🍇" to "GRAPES"), "beans" to ("🫘" to "BEANS"),
    "lemon" to ("🍋" to "LEM-on"), "melon" to ("🍈" to "MEL-on"), "carrot" to ("🥕" to "CAR-rot"), "cookie" to ("🍪" to "COOK-ie"),
    "pizza" to ("🍕" to "PIZ-za"), "waffle" to ("🧇" to "WAF-fle"), "mango" to ("🥭" to "MAN-go"), "bagel" to ("🥯" to "BA-gel"),
    "pretzel" to ("🥨" to "PRET-zel"), "olive" to ("🫒" to "OL-ive"), "taco" to ("🌮" to "TA-co"), "popcorn" to ("🍿" to "POP-corn"),
    "cupcake" to ("🧁" to "CUP-cake"), "donut" to ("🍩" to "DO-nut"), "pancakes" to ("🥞" to "PAN-cakes"), "garlic" to ("🧄" to "GAR-lic"),
    "honey" to ("🍯" to "HON-ey"), "noodles" to ("🍜" to "NOO-dles"),
    "baguette" to ("🥖" to "ba-GUETTE"), "croissant" to ("🥐" to "crois-SANT"), "fondue" to ("🫕" to "fon-DUE"),
    "banana" to ("🍌" to "ba-NA-na"), "tomato" to ("🍅" to "to-MA-to"), "potato" to ("🥔" to "po-TA-to"), "spaghetti" to ("🍝" to "spa-GHET-ti"),
    "broccoli" to ("🥦" to "BROC-co-li"), "pineapple" to ("🍍" to "PINE-ap-ple"), "coconut" to ("🥥" to "CO-co-nut"),
    "lollipop" to ("🍭" to "LOL-li-pop"), "strawberry" to ("🍓" to "STRAW-ber-ry"), "cucumber" to ("🥒" to "CU-cum-ber"),
    "avocado" to ("🥑" to "av-o-CA-do"), "watermelon" to ("🍉" to "WA-ter-mel-on"),
)
private fun pBeatCount(word: String): Int = pBeats[word]?.second?.split("-")?.filter { it.isNotEmpty() }?.size ?: 0
/** "ba-NA-na" → "da-DUM-da". */
private fun pStressOf(word: String): String {
    val b = pBeats[word]?.second ?: return ""
    return b.split("-").filter { it.isNotEmpty() }.joinToString("-") { if (it == it.uppercase()) "DUM" else "da" }
}
private val pBeatCues: Map<Int, PFood> = mapOf(1 to f("fox", "🦊"), 2 to f("tiger", "🐯"), 3 to f("elephant", "🐘"), 4 to f("alligator", "🐊"))
private val pStressCues: Map<String, PFood> = mapOf("DUM-da" to f("tiger", "🐯"), "da-DUM" to f("giraffe", "🦒"),
    "da-DUM-da" to f("gorilla", "🦍"), "DUM-da-da" to f("elephant", "🐘"))
private val pBeatSets: List<PSet> = (1..4).map { n ->
    val foods = pBeats.keys.sorted().map { f(it, pBeats[it]!!.first) }
    PSet(PKind.syllables, if (n == 1) "1 beat" else "$n beats", pBeatCues[n]!!,
        foods.filter { pBeatCount(it.word) == n }, foods.filter { pBeatCount(it.word) != n })
}
private val pStressSets: List<PSet> = listOf("DUM-da", "da-DUM", "da-DUM-da", "DUM-da-da").map { pat ->
    val foods = pBeats.keys.sorted().filter { pBeatCount(it) >= 2 }.map { f(it, pBeats[it]!!.first) }
    PSet(PKind.stress, pat, pStressCues[pat]!!, foods.filter { pStressOf(it.word) == pat }, foods.filter { pStressOf(it.word) != pat })
}

// VIII — silent letters (words only) and homographs (one spelling, two sounds).
/** The silent letter in each "yes" word. */
private val pSilent: Map<String, String> = mapOf(
    "salmon" to "l", "doughnut" to "gh", "wrap" to "w", "raspberry" to "p", "yolk" to "l", "rhubarb" to "h",
    "lamb" to "b", "thyme" to "h",
)
private val pSilentSet = PSet(PKind.silent, "silent letter", f("SILENT", ""),
    pSilent.keys.sorted().map { f(it, "") },
    // No silent letter anywhere (no silent e, no doubled letters, no gh/kn/wr).
    w("melon, lemon, banana, tomato, potato, taco, mango, salad, corn, fig, fish, plum, bacon, pasta, salsa, tuna, kiwi, soda, mint, jam"))

/** A homograph in a sentence. `yes` rhymes with it as used HERE; `no[0]` rhymes with its other
 *  sound; the rest of `no` rhyme with neither. The sentence is never read aloud. */
private fun pHomo(sentence: String, word: String, emoji: String, right: String, other: String): PSet =
    PSet(PKind.homograph, sentence, f(word, emoji), listOf(f(right, "")), listOf(f(other, "")) + w("cup, frog, milk, hat, drum, sock"))

private val pHomographs: List<PSet> = listOf(
    pHomo("The *wind* 🌬️ is cold.", "wind", "🌬️", "pinned", "kind"),
    pHomo("*Wind* 🧶 up the yarn.", "wind", "🧶", "kind", "pinned"),
    pHomo("I *read* 📖 it yesterday.", "read", "📖", "bed", "seed"),
    pHomo("Please *read* 📖 to me.", "read", "📖", "seed", "bed"),
    pHomo("A *bow* 🎀 in her hair.", "bow", "🎀", "go", "cow"),
    pHomo("Take a *bow* 🙇 on stage.", "bow", "🙇", "cow", "go"),
    pHomo("A *tear* 💧 ran down.", "tear", "💧", "near", "bear"),
    pHomo("Don't *tear* 📄 the page.", "tear", "📄", "bear", "near"),
    pHomo("A *dove* 🕊️ sat on the roof.", "dove", "🕊️", "love", "stove"),
    pHomo("He *dove* 🏊 into the pool.", "dove", "🏊", "stove", "love"),
    pHomo("Fish *live* 🐟 in the sea.", "live", "🐟", "give", "five"),
    pHomo("The band played *live* 🎸.", "live", "🎸", "five", "give"),
    pHomo("*Close* 🚪 the door.", "close", "🚪", "rose", "dose"),
    pHomo("Stand *close* 🤝 to me.", "close", "🤝", "dose", "rose"),
    pHomo("A *bass* 🐟 swam by.", "bass", "🐟", "glass", "face"),
    pHomo("She plays the *bass* 🎸.", "bass", "🎸", "face", "glass"),
)

// MARK: Rounds

/** The rhyming part of a word as SPELLED: from its last vowel group to the end, a silent final e
 *  reaching back over one consonant ("kite" → "ite", "night" → "ight", "height" → "eight"). */
private fun pRime(word: String): Pair<String, String> {
    val s = word.lowercase().toList()
    val vowels = setOf('a', 'e', 'i', 'o', 'u', 'y')
    var end = s.size
    if (s.size > 2 && s.last() == 'e' && s[s.size - 2] !in vowels) end = s.size - 2
    var i = end - 1
    while (i >= 0 && s[i] !in vowels) i -= 1
    if (i < 0) return "" to word
    while (i > 0 && s[i - 1] in vowels) i -= 1
    return s.subList(0, i).joinToString("") to s.subList(i, s.size).joinToString("")
}
/** "k*ite*" — the rhyming part starred, for `libMarked`. */
private fun pRimeMarked(word: String): String { val (h, t) = pRime(word); return "$h*$t*" }

private fun isLetterChar(c: Char) = Character.isLetter(c)

private data class PRound(
    val kind: PKind = PKind.letter,
    val bib: String = "",
    val cue: PFood = f("", ""),
    val foods: List<PFood> = emptyList(),
    val correct: Int = 0,
    val pictures: Boolean = true,
    val labels: Boolean = false,
    val key: String = "",
) {
    val right: PFood get() = if (correct in foods.indices) foods[correct] else f("", "")

    /** The sound asked for, in phonics slashes — "/k/", "/sh/", "/br/". */
    val sound: String
        get() = when (kind) {
            PKind.letter -> "/${pLetters.firstOrNull { it.letter == bib }?.sound ?: bib}/"
            PKind.start -> "/$bib/"
            PKind.end -> {
                val tail = bib.dropWhile { it == '-' }
                "/${mapOf("ck" to "k", "ll" to "l")[tail] ?: tail}/"
            }
            PKind.vowel -> {
                val v = bib.split(" ").lastOrNull() ?: bib
                "/${mapOf("a" to "ā", "e" to "ē", "i" to "ī", "o" to "ō", "u" to "ū")[v] ?: v}/"
            }
            else -> bib
        }

    val isSound: Boolean get() = kind in listOf(PKind.letter, PKind.start, PKind.end, PKind.vowel)

    /** Spoken cue (auto once per round, and on 🔊): the sound itself, not a word that has it. */
    val say: String
        get() = when (kind) {
            PKind.letter, PKind.start -> "What starts with $sound?"
            PKind.end -> "What ends with $sound?"
            PKind.vowel -> "What has the ${bib.uppercase().replace("LONG", "long")} sound?"
            PKind.rhyme -> "What rhymes with ${cue.word}?"
            PKind.affix -> "Which word has a part that means ${cue.word.lowercase()}?"
            PKind.syllables -> "Which food has $bib? Clap it out, like ${cue.word}."
            PKind.stress -> "Which food goes ${bib.replace("-", " ")}, like ${cue.word}?"
            PKind.silent -> "Which word has a silent letter — one you write but don't say?"
            PKind.homograph -> "Read the sentence. Which word rhymes with the colored word, said the way it is here?"
        }

    val heading: String
        get() = when (kind) {
            PKind.letter, PKind.start -> "WHAT STARTS WITH"
            PKind.end -> "WHAT ENDS WITH"
            PKind.vowel -> "WHAT HAS THE SOUND"
            PKind.rhyme -> "WHAT RHYMES WITH"
            PKind.affix -> "WHICH HAS A PART THAT MEANS"
            PKind.syllables -> "WHICH FOOD HAS"
            PKind.stress -> "WHICH FOOD GOES"
            PKind.silent -> "WHICH WORD HAS A"
            PKind.homograph -> "WHAT RHYMES WITH IT, SAID AS HERE?"
        }

    val bibText: String
        get() = when (kind) {
            PKind.letter -> bib.uppercase() + bib
            PKind.homograph -> cue.word + "?"
            PKind.silent -> "🤫"
            else -> bib
        }

    /** Shown after a miss: why the right plate was right. *Starred* parts are highlighted. */
    val why: String
        get() {
            val r = right
            val pic = if (pictures && r.emoji.isNotEmpty()) r.emoji + "\u00A0" else ""
            val cuePic = if (cue.emoji.isEmpty()) "" else cue.emoji + "\u00A0"
            return when (kind) {
                PKind.letter, PKind.start -> "$pic${r.word} starts with $sound, like $cuePic${cue.word}"
                PKind.end -> "$pic${r.word} ends with $sound, like $cuePic${cue.word}"
                PKind.vowel -> "$pic${r.word} has $sound, like $cuePic${cue.word}"
                PKind.rhyme -> "${pRimeMarked(r.word)} rhymes with ${pRimeMarked(cue.word)}"
                PKind.affix -> {
                    val part = bib.split(" ").firstOrNull { p ->
                        if (p.endsWith("-")) r.word.startsWith(p.dropLast(1)) else r.word.endsWith(p.drop(1))
                    } ?: bib
                    "${r.word}: *$part* means ${cue.word}"
                }
                PKind.syllables -> {
                    val beats = pBeats[r.word]?.second?.lowercase()?.replace("-", " · ") ?: r.word
                    "$pic*$beats* — $bib"
                }
                PKind.stress -> "$pic*${pBeats[r.word]?.second ?: r.word}* goes $bib"
                PKind.silent -> {
                    val letter = pSilent[r.word] ?: ""
                    val at = if (letter.isEmpty()) -1 else r.word.indexOf(letter)
                    if (at >= 0) "${r.word.substring(0, at)}*$letter*${r.word.substring(at + letter.length)} — the *$letter* is silent"
                    else "${r.word} has a silent letter"
                }
                PKind.homograph -> "Here ${cue.word} ${cue.emoji} rhymes with *${r.word}*"
            }
        }

    /** The why, as the voice should say it (no stars, no pictures; never the homograph itself). */
    val whySpoken: String
        get() = when (kind) {
            PKind.homograph -> "Here, it rhymes with ${right.word}."
            PKind.syllables -> "${right.word} has $bib."
            PKind.stress -> "${right.word} goes ${bib.replace("-", " ")}."
            PKind.silent -> "In ${right.word}, the ${pSilent[right.word] ?: ""} is silent."
            else -> why.filter { isLetterChar(it) || it in " -:/," }
        }
}

/** What the next round asks — tuned off `d`. */
private data class PPlan(val tier: Int = 0, val n: Int = 2, val dropPictures: Boolean = false)
private val pTierStarts: List<Double> = listOf(1.0, 2.0, 3.2, 4.3, 5.4, 6.6, 8.0, 8.8)

private fun pRound(plan: PPlan, avoid: String): PRound {
    repeat(40) {
        val r = pRoundTry(plan)
        if (r.key != avoid && r.foods.size == pPlates(plan)) return r
    }
    return pRoundTry(plan)
}
private fun pPlates(plan: PPlan): Int = if (plan.tier == 0) min(plan.n, 3) else plan.n

private fun pRoundTry(plan: PPlan): PRound {
    if (plan.tier <= 1) return pLetterRound(plan.tier == 0, pPlates(plan))
    val sets: List<PSet> = when (plan.tier) {
        2 -> pStarts
        3 -> pEnds
        4 -> pRhymes
        5 -> pAffixes
        6 -> pBeatSets + pStressSets
        else -> listOf(pSilentSet, pSilentSet) + pHomographs.diceShuffled().take(2)
    }
    val s = sets.dicePick()!!
    val right = s.yes.filter { it.word != s.cue.word }.dicePick()!!
    var wrong = s.no.filter { it.word != s.cue.word }.diceShuffled()
    // A homograph always offers its other sound's rhyme: that's the real choice.
    if (s.kind == PKind.homograph) s.no.firstOrNull()?.let { other -> wrong = listOf(other) + wrong.filter { it != other } }
    // No two plates with the same picture (two cakes would be a guess).
    val foods = mutableListOf(right)
    for (x in wrong) if (foods.size < plan.n && (x.emoji.isEmpty() || foods.none { it.emoji == x.emoji })) foods.add(x)
    foods.diceShuffled().let { foods.clear(); foods.addAll(it) }
    val pictured = (s.kind == PKind.syllables || s.kind == PKind.stress || s.kind in listOf(PKind.start, PKind.end, PKind.vowel)) && !plan.dropPictures
    return PRound(s.kind, s.bib, s.cue, foods, foods.indexOf(right).let { if (it < 0) 0 else it }, pictured, true, s.bib)
}

/** Levels I–II: the first sound. Wrong plates start with another letter AND another sound. */
private fun pLetterRound(easy: Boolean, n: Int): PRound {
    val pool = if (easy) pLetters.filter { it.easy.isNotEmpty() } else pLetters
    val target = pool.dicePick()!!
    val right = (if (easy) target.easy else target.all).dicePick()!!
    var others = pool.filter { it.letter != target.letter && it.sound != target.sound }
    if (easy) others = others.filter { !pConfusable(it.sound, target.sound) }
    val foods = mutableListOf(right)
    for (o in others.diceShuffled()) if (foods.size < n) (if (easy) o.easy else o.all).dicePick()?.let { foods.add(it) }
    foods.diceShuffled().let { foods.clear(); foods.addAll(it) }
    return PRound(PKind.letter, target.letter, target.cue, foods, foods.indexOf(right).let { if (it < 0) 0 else it },
        true, !easy, target.letter)
}

/** Self-check of the decks and the generator: LUDUS_SELFCHECK=1 (logcat). */
private fun pSelfCheck() {
    val problems = ArrayList<String>()
    for (g in pLetters) {
        for (food in g.all) if (!food.word.startsWith(g.letter)) problems.add("${food.word} not ${g.letter}")
        for (food in g.all) if (listOf("ch", "sh", "th", "wh", "ph").any { food.word.startsWith(it) }) problems.add("${food.word} starts with a digraph")
        if (!g.cue.word.startsWith(g.letter)) problems.add("cue ${g.cue.word}")
    }
    val alsoSpelled = mapOf("k" to listOf("ck", "ke", "que"), "t" to listOf("te", "tt"), "n" to listOf("ne", "nn"), "ch" to listOf("tch"), "g" to listOf("gue", "gg"))
    val all = pStarts + pEnds + pRhymes + pAffixes + pBeatSets + pStressSets + listOf(pSilentSet) + pHomographs
    for (s in all) {
        val yes = s.yes.map { it.word }.toSet()
        val no = s.no.map { it.word }.toSet()
        if (yes.intersect(no).isNotEmpty()) problems.add("${s.bib} overlap ${yes.intersect(no)}")
        if (s.no.size < 3) problems.add("${s.bib} needs ≥3 wrong words")
        if (s.yes.isEmpty()) problems.add("${s.bib} has no right words")
        when (s.kind) {
            PKind.start -> {
                for (y in yes) if (!y.startsWith(s.bib)) problems.add("$y !${s.bib}")
                for (x in no) if (x.startsWith(s.bib)) problems.add("trap $x is ${s.bib}")
                if (!s.cue.word.startsWith(s.bib)) problems.add("cue ${s.cue.word}")
            }
            PKind.end -> {
                val tail = s.bib.drop(1)
                for (y in yes) if (!y.endsWith(tail)) problems.add("$y !${s.bib}")
                for (x in no) if (x.endsWith(tail) || (alsoSpelled[tail] ?: emptyList()).any { x.endsWith(it) }) problems.add("trap $x is ${s.bib}")
            }
            PKind.affix -> {
                val parts = s.bib.split(" ")
                for (y in yes) if (parts.none { if (it.endsWith("-")) y.startsWith(it.dropLast(1)) else y.endsWith(it.drop(1)) }) problems.add("$y lacks ${s.bib}")
            }
            PKind.silent -> {
                for (y in yes) pSilent[y]?.let { l -> if (!y.contains(l)) problems.add("$y has no $l") }
                for (x in no) {
                    if (x.endsWith("e") || x.zipWithNext().any { (a, b) -> a == b } ||
                        listOf("gh", "kn", "wr", "mb", "lk", "lm", "gn", "rh", "ps", "bt", "mn").any { x.contains(it) }) problems.add("silent trap $x")
                }
            }
            PKind.homograph -> {
                if (!s.bib.contains("*${s.cue.word}*") && !s.bib.lowercase().contains("*${s.cue.word}*")) problems.add("homograph ${s.bib}")
            }
            PKind.syllables, PKind.stress -> for (x in s.yes + s.no) if (x.emoji.isEmpty()) problems.add("no picture ${x.word}")
            else -> {}
        }
        if (s.kind in listOf(PKind.start, PKind.end, PKind.vowel)) for (x in s.yes + s.no) if (x.emoji.isEmpty()) problems.add("no picture ${x.word}")
    }
    for ((word, v) in pBeats) {
        val beats = v.second.split("-").filter { it.isNotEmpty() }
        if (beats.joinToString("").lowercase() != word) problems.add("beats spell ${v.second} not $word")
        if (beats.count { it == it.uppercase() } != 1) problems.add("stress ${v.second}")
    }
    val byEmoji = HashMap<String, String>()
    for (s in pStarts + pEnds) for (x in s.yes + s.no) if (x.emoji.isNotEmpty()) {
        val o = byEmoji[x.emoji]
        if (o != null && o != x.word) problems.add("${x.emoji} is $o and ${x.word}") else byEmoji[x.emoji] = x.word
    }
    for (s in pRhymes) for (y in s.yes) if (pRime(y.word).second.isEmpty()) problems.add("no rime ${y.word}")
    for (tier in pTierStarts.indices) for (n in 2..4) {
        val level = tier * 10 + n
        repeat(300) {
            val plan = PPlan(tier, n, kotlin.random.Random.nextBoolean())
            val r = pRound(plan, "")
            if (r.foods.size != pPlates(plan)) problems.add("T$tier ${r.bib} has ${r.foods.size} plates")
            if (r.foods.map { it.word }.toSet().size != r.foods.size || (r.foods.map { it.emoji }.toSet().size != r.foods.size && r.pictures)) {
                problems.add("L$level duplicate plate ${r.foods.map { it.word }}")
            }
            val rights: Int
            if (r.kind == PKind.letter) {
                val g = pLetters.first { it.letter == r.bib }
                rights = r.foods.count { food -> pLetters.any { it.sound == g.sound && food in it.all } }
            } else {
                val s = all.first { it.bib == r.bib }
                rights = r.foods.count { it in s.yes }
                if (r.foods.any { it.word == s.cue.word }) problems.add("cue offered ${s.cue.word}")
            }
            if (rights != 1) problems.add("L$level ${r.bib} has $rights right plates: ${r.foods.map { it.word }}")
        }
    }
    LudusDebug.log("POLY SELFCHECK: ${if (problems.isEmpty()) "OK" else problems.toSet().sorted().joinToString(" | ")}")
}

// MARK: - Model

private class PolyModel : ArcadeModel(GameID.polyphemus.rawValue) {
    enum class Stage { waiting, chomp, yuck, spit, reveal, gulp }

    var round by mutableStateOf(PRound())
    var roundID by mutableIntStateOf(0)
    var stage by mutableStateOf(Stage.waiting)
    var fed by mutableStateOf<Int?>(null)
    /** When his patience runs out (`Main.now()` seconds), or null while he's still asking. */
    var deadline by mutableStateOf<Double?>(null)
    var tooSlow by mutableStateOf(false)
    var roundPatience by mutableStateOf(0.0)
    /** His mouth's middle in shell coordinates (kept current by the view). */
    var mouthAnchor: Offset? = null

    private var gen = 0
    private var clock = 0

    /** About 75 s a level for a child: ~6 s a plate at I → 8 s by VI: 10 a level. */
    override fun perLevel(level: Int): Int = 10

    init { if (LudusDebug.has("LUDUS_SELFCHECK")) LudusDice.quietly { pSelfCheck() } }

    /** Seconds of patience for the next round (0 = none): none until d 5, then 18 s → 8 s by d 10. */
    val patience: Double get() = if (d < 5) 0.0 else ramp(18.0, 8.0, from = 5.0, to = 10.0)

    private fun plan() = PPlan(tier(pTierStarts), rampInt(2, 4, from = 1.2, to = 6.5), chance(0.75, from = 4.5, to = 8.5))

    override fun onBegin() = next()

    private fun next() {
        gen += 1
        clock += 1
        round = pRound(plan(), round.key)
        roundID += 1
        fed = null; tooSlow = false
        stage = Stage.waiting
        // The top kinds get NO clock until they've fully faded in: new content never meets a timer.
        val freshUntil = mapOf(PKind.syllables to 9.5, PKind.stress to 9.5, PKind.silent to 10.3, PKind.homograph to 10.3)
        val patience = if (d < (freshUntil[round.kind] ?: 0.0)) 0.0 else paced(this.patience)
        roundPatience = patience
        deadline = null
        // The patience clock starts once he has finished asking.
        val g = gen
        LibraryVoice.say(round.say) {
            if (gen != g || phase != Phase.playing || stage != Stage.waiting) return@say
            askedFor = g
            if (patience <= 0) return@say
            startClock(patience)
        }
    }

    private fun startClock(patience: Double) {
        deadline = Main.now() + patience
        val g = gen
        val c = clock
        Main.after(patience) {
            if (gen != g || clock != c || phase != Phase.playing || stage != Stage.waiting) return@after
            timedOut()
        }
    }

    /** Run `step` after `t` s, unless the round or run has moved on. */
    private fun later(t: Double, step: (PolyModel) -> Unit) {
        val g = gen
        Main.after(t) { if (gen == g && phase == Phase.playing) step(this) }
    }

    /** Feed plate `i` (a drag's drop, a second tap, and the bot all land here). */
    fun feed(i: Int) {
        if (phase != Phase.playing || stage != Stage.waiting || i !in round.foods.indices) return
        clock += 1; deadline = null
        fed = i
        if (i == round.correct) {
            stage = Stage.chomp
            mouthAnchor?.let { burst(it) }
            hit()
            later(1.0) { it.next() }
        } else {
            stage = Stage.yuck
            miss(delay = 3.1)
            LibraryVoice.say("Bleh!", rate = 0.5f)
            reveal(0.6)
        }
    }

    private fun timedOut() {
        deadline = null
        tooSlow = true
        stage = Stage.yuck
        miss(reason = "Too slow!", delay = 2.6)
        reveal(0.1)
    }

    /** Spit the wrong plate, then show and gulp the right one. */
    private fun reveal(t: Double) {
        later(t) { it.stage = Stage.spit }
        later(t + 0.5) { m -> m.stage = Stage.reveal; LibraryVoice.say(m.round.whySpoken) }
        later(t + 1.9) { it.stage = Stage.gulp }
        later(t + 2.6) { m -> if (!m.dying) m.next() }
    }

    fun sayCue() = LibraryVoice.say(round.say)

    /** The round whose question he has finished asking (the autoplayer feeds him only after it). */
    private var askedFor = -1
    override val botReady: Boolean get() = stage != Stage.waiting || askedFor == gen
    override fun botAct(correct: Boolean) {
        if (stage != Stage.waiting || round.foods.isEmpty()) return
        val wrong = round.foods.indices.filter { it != round.correct }
        feed(if (correct || wrong.isEmpty()) round.correct else wrong.botPick()!!)
    }
}

// MARK: - Views

@Composable
fun PolyphemusView(onClose: () -> Unit) {
    val model = remember { PolyModel() }
    ArcadeShell(
        model,
        GameID.polyphemus.spec ?: GameSpec("Polyphemus Is Hungry", "", "", GameID.polyphemus),
        accent = Lu.mint,
        onClose = { LibraryVoice.stop(); onClose() },
        backdrop = { PolyCave() },
    ) { PolyPlay(model) }
    DisposableEffect(Unit) { onDispose { LibraryVoice.stop() } }
}

/** Frames in the play column's space (points). */
private class PolyFrames {
    var root: LayoutCoordinates? = null
    val plates = mutableStateMapOf<Int, Rect>()
    var cyclops by mutableStateOf(Rect.Zero)
}

/** The cyclops box is 260 × 300; his mouth sits at (130, 144) in it. */
private val pMouthInBox = Offset(130f, 144f)

@Composable
private fun PolyPlay(model: PolyModel) {
    val frames = remember { PolyFrames() }
    var dragIndex by remember { mutableStateOf<Int?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var dragPoint by remember { mutableStateOf<Offset?>(null) }
    var chew by remember { mutableStateOf(false) }
    val shakes = remember { Animatable(0f) }
    var hop by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density

    val mouth = if (frames.cyclops == Rect.Zero) Offset.Zero else frames.cyclops.topLeft + pMouthInBox

    fun chewSequence() {
        for (k in 0 until 5) scope.launch {
            delay(((0.25 + k * 0.13) * 1000).toLong())
            chew = k % 2 == 0
            // a crunch as the jaw closes (the chomp sound is two bites itself)
            if (k == 0 || k == 4) Sfx.play(SfxKind.chomp, if (k == 0) 0.85f else 0.6f)
        }
        scope.launch { delay(950); chew = false }
    }

    LaunchedEffect(model.stage) {
        val s = model.stage
        if (s == PolyModel.Stage.chomp || s == PolyModel.Stage.gulp) chewSequence()
        if (s == PolyModel.Stage.yuck) scope.launch { shakes.animateTo(shakes.value + 1, linear(0.5)) }
        // a wrong plate spat across the cave: a raspberry of air and a wet splat
        if (s == PolyModel.Stage.spit) { Sfx.play(SfxKind.whoosh, 0.5f); Sfx.play(SfxKind.splash, 0.22f) }
        if (s == PolyModel.Stage.chomp) { hop = true; delay(250); hop = false }
    }
    LaunchedEffect(model.roundID) { dragIndex = null; dragOffset = Offset.Zero; dragPoint = null; picked = null }

    Column(
        Modifier.fillMaxSize().padding(horizontal = 10.dp).onGloballyPositioned { frames.root = it },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HUDSpace(56f)
        PatienceBar(model)
        Bubble(model)
        // The cyclops
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Cyclops(model, dragIndex, dragPoint, chew, mouth, { shakes.value }, hop,
                Modifier.onGloballyPositioned { c ->
                    val root = frames.root ?: return@onGloballyPositioned
                    if (!root.isAttached || !c.isAttached) return@onGloballyPositioned
                    val r = root.localBoundingBoxOf(c, clipBounds = false)
                    frames.cyclops = Rect(r.left / density, r.top / density, r.right / density, r.bottom / density)
                }.shellFrame { r -> model.mouthAnchor = r.topLeft + pMouthInBox })
        }
        // Plates on the table
        Box(Modifier.fillMaxWidth().polyTable().padding(start = 10.dp, end = 10.dp, top = 14.dp, bottom = 10.dp)) {
            val r = model.round
            androidx.compose.runtime.key(model.roundID) {
                val n = r.foods.size
                val rows: List<List<Int>> = if (n == 4) listOf(listOf(0, 1), listOf(2, 3)) else listOf((0 until n).toList())
                val tall = if (n == 2) 132f else if (n == 3) (if (r.pictures) 124f else 96f) else (if (r.pictures) 100f else 76f)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (row in rows) {
                        Row(Modifier.fillMaxWidth().zIndexIf(row.contains(dragIndex ?: -9)), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            for (i in row) {
                                Box(Modifier.weight(1f).zIndexIf(dragIndex == i)) {
                                    Plate(model, i, tall, frames, picked, dragIndex, dragOffset, mouth,
                                        onPick = { picked = it },
                                        onDrag = { idx, off, pt -> dragIndex = idx; dragOffset = off; dragPoint = pt },
                                        onDragEnd = { idx, pt ->
                                            if (dragIndex == idx) {
                                                dragPoint = null
                                                val body = frames.cyclops
                                                val inBody = pt.x >= body.left - 28 && pt.x <= body.right + 28 && pt.y >= body.top - 28 && pt.y <= body.bottom + 28
                                                if (model.stage == PolyModel.Stage.waiting && inBody) {
                                                    dragIndex = null
                                                    model.feed(idx)
                                                } else { dragIndex = null; dragOffset = Offset.Zero }
                                            }
                                        })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun Modifier.zIndexIf(on: Boolean): Modifier = zIndex(if (on) 2f else 0f)

// MARK: Patience

@Composable
private fun PatienceBar(model: PolyModel) {
    val per = model.roundPatience
    val deadline = model.deadline
    val t = rememberGameTime(paused = model.phase != ArcadeModel.Phase.playing || deadline == null, fps = 10.0)
    Canvas(Modifier.fillMaxWidth().height(8.dp).alpha(if (per > 0) 1f else 0f).graphicsLayer()) {
        val now = t.value
        val left = deadline?.let { max(0.0, it - now) } ?: 0.0
        val frac = if (per > 0) (if (deadline == null) 1f else (left / per).toFloat()) else 0f
        val r = CornerRadius(size.height / 2)
        drawRoundRect(colorHex(0x1a120d).opacity(0.7f), cornerRadius = r)
        val fw = max(0f, size.width * frac)
        if (fw > 0) drawRoundRect(colorHex(if (frac < 0.3f) Lu.coral else Lu.mint), size = Size(fw, size.height), cornerRadius = CornerRadius(min(fw, size.height) / 2))
    }
}

// MARK: Speech bubble — the cue

@Composable
private fun Bubble(model: PolyModel) {
    val r = model.round
    val showWhy = model.stage == PolyModel.Stage.reveal || model.stage == PolyModel.Stage.gulp
    Box(Modifier.fillMaxWidth().heightIn(min = 92.dp).parchment(20f), contentAlignment = Alignment.Center) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp).alpha(if (showWhy) 0f else 1f),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                LuText(r.heading, luFont(13f, Heavy).tracking(1.2f), colorHex(0x7a5a32), maxLines = 1, minimumScaleFactor = 0.7f)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LibRich(cueText(r), luFont(42f).tracking(1.5f), Modifier.weight(1f, fill = false), maxLines = 1, minimumScaleFactor = 0.5f)
                    // A picture hint for the sound rounds: a word that has it (never spoken).
                    if ((r.isSound || r.kind == PKind.syllables || r.kind == PKind.stress) && r.cue.emoji.isNotEmpty() && r.pictures) {
                        Row(
                            Modifier.drawBehind { drawRoundRect(Color.White.opacity(0.45f), cornerRadius = CornerRadius(size.height / 2)) }
                                .padding(start = 10.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            LuText("like", luFont(16f, Heavy), colorHex(0x7a5a32))
                            LuText(r.cue.emoji, sysFont(30f))
                        }
                    }
                }
                if (r.kind == PKind.affix) LuText(r.bib, luFont(16f, Heavy).tracking(0.5f), colorHex(0xa0581c))
            }
            Spacer(Modifier.width(0.dp))   // iOS's Spacer(minLength: 0): one more spaced gap
            LibrarySpeakerButton(size = 48f) { model.sayCue() }
        }
        AnimatedVisibility(showWhy, enter = fadeIn(swiftSpring(0.3, 0.7)) + scaleIn(swiftSpring(0.3, 0.7), 0.8f), exit = fadeOut(androidx.compose.animation.core.snap())) {
            LibRich(libMarked(if (model.tooSlow) "Too slow! " + r.why else r.why, 0x2f7a2f, 0xc0501c), luFont(20f, Heavy).copy(color = colorHex(0x2f7a2f)),
                Modifier.fillMaxWidth().padding(horizontal = 12.dp), maxLines = 2, minimumScaleFactor = 0.7f, align = TextAlign.Center)
        }
    }
}

/** The bubble's big line. A sound's slashes are thin and pale so the letters inside stand out. */
private fun cueText(r: PRound) = rich {
    val ink = colorHex(0x2a1d10)
    val pale = colorHex(0x9a7a52)
    when (r.kind) {
        PKind.rhyme, PKind.affix -> run(r.cue.word.lowercase(), luFont(if (r.kind == PKind.affix) 30f else 42f, FontWeight.Black), ink)
        PKind.syllables -> {
            val n = r.bib.take(1).toIntOrNull() ?: 1
            run("👏".repeat(n) + " ", sysFont(26f))
            run(r.bib, luFont(34f, FontWeight.Black), ink)
        }
        PKind.stress -> r.bib.split("-").forEachIndexed { k, beat ->
            if (k > 0) run("·", luFont(28f, FontWeight.Light), pale)
            if (beat == "DUM") run("DUM", luFont(40f, FontWeight.Black), ink) else run("da", luFont(24f, FontWeight.Bold), pale)
        }
        PKind.silent -> run("silent letter 🤫", luFont(32f, FontWeight.Black), ink)
        PKind.homograph -> {
            val m = libMarked(r.bib, 0x2a1d10, 0xc0501c)
            withStyleBlock(luFont(26f, Heavy)) { append(m) }
        }
        else -> {
            val inner = r.sound.drop(1).dropLast(1)
            run("/", luFont(40f, FontWeight.Light), pale)
            run(inner, luFont(42f, FontWeight.Black), ink)
            run("/", luFont(40f, FontWeight.Light), pale)
        }
    }
}

private inline fun androidx.compose.ui.text.AnnotatedString.Builder.withStyleBlock(style: androidx.compose.ui.text.TextStyle, block: androidx.compose.ui.text.AnnotatedString.Builder.() -> Unit) {
    val i = pushStyle(style.toSpanStyle())
    block()
    pop(i)
}

// MARK: The Cyclops

@Composable
private fun Cyclops(
    model: PolyModel, dragIndex: Int?, dragPoint: Offset?, chew: Boolean, mouth: Offset,
    shakes: () -> Float, hop: Boolean, modifier: Modifier,
) {
    val mood = when (model.stage) {
        PolyModel.Stage.chomp, PolyModel.Stage.gulp -> CMood.happy
        PolyModel.Stage.yuck, PolyModel.Stage.spit -> CMood.yuck
        PolyModel.Stage.reveal -> CMood.sad
        PolyModel.Stage.waiting -> if (dragIndex != null) CMood.hungry else CMood.idle
    }
    val open = when (model.stage) {
        PolyModel.Stage.chomp, PolyModel.Stage.gulp -> if (chew) 0.15f else 0.9f
        PolyModel.Stage.yuck -> 0.55f
        PolyModel.Stage.spit -> 1f
        PolyModel.Stage.reveal -> 0.2f
        PolyModel.Stage.waiting -> if (dragPoint == null) 0.25f else if (hypot(dragPoint.x - mouth.x, dragPoint.y - mouth.y) < 160) 1f else 0.6f
    }
    val look = if (dragPoint == null || mouth == Offset.Zero) Offset(0f, 0.6f) else {
        val dx = dragPoint.x - mouth.x
        val dy = dragPoint.y - (mouth.y - 70)
        val len = max(1f, hypot(dx, dy))
        Offset(dx / len, dy / len)
    }
    val belly by animateFloatAsState(1 + min(model.combo, 5) * 0.045f, swiftSpring(0.3, 0.6), label = "belly")
    val hopScale by animateFloatAsState(if (hop) 1f else 0f, if (hop) swiftSpring(0.25, 0.4) else swiftSpring(), label = "hop")
    val bib = model.round.bibText
    val density = LocalDensity.current.density
    // The exclaim
    val exclaim: String? = when (model.stage) {
        PolyModel.Stage.chomp -> if (model.combo > 0 && model.combo % 5 == 0) "BURP!" else listOf("YUM!", "MMM!", "CHOMP!")[model.roundID % 3]
        PolyModel.Stage.yuck, PolyModel.Stage.spit -> "BLEH!"
        PolyModel.Stage.gulp -> "GULP!"
        else -> null
    }
    Box(modifier.requiredSize(260.dp, 300.dp)) {
        Box(Modifier.fillMaxSize().graphicsLayer {
            translationX = libraryShake(shakes(), 10f) * density
            val h = hopScale
            scaleX = 1 + 0.06f * h; scaleY = 1 - 0.06f * h
            transformOrigin = TransformOrigin(0.5f, 1f)
        }) {
            CyclopsFace(mood, open, look, belly)
            // Bib: a new bib snaps in, never cross-fades.
            Box(Modifier.offset(130.dp - 52.dp, 234.dp - 27.dp).size(104.dp, 54.dp)
                .drawBehind {
                    drawRoundRect(colorHex(0xfdf6e3), cornerRadius = CornerRadius(12.dp.toPx()))
                    drawRoundRect(colorHex(Lu.goldLine), topLeft = Offset(1.dp.toPx(), 1.dp.toPx()), size = Size(size.width - 2.dp.toPx(), size.height - 2.dp.toPx()),
                        cornerRadius = CornerRadius(11.dp.toPx()), style = Stroke(2.dp.toPx()))
                }.padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                LuText(bib, luFont(if (bib.length <= 3) 32f else if (bib.length <= 6) 24f else 15f, FontWeight.Black).tracking(1f), colorHex(Lu.inkDark),
                    maxLines = if (bib.length <= 6) 1 else 2, minimumScaleFactor = 0.7f, align = TextAlign.Center)
            }
        }
        // Exclaim: top-centre, nudged right and tilted.
        AnimatedContent(
            targetState = exclaim?.let { it + model.roundID },
            transitionSpec = {
                (fadeIn(swiftSpring(0.35, 0.8)) + scaleIn(swiftSpring(0.35, 0.8), 0.3f)) togetherWith
                    (fadeOut(swiftSpring(0.35, 0.8)) + scaleOut(swiftSpring(0.35, 0.8), 0.3f)) using androidx.compose.animation.SizeTransform(clip = false)
            },
            modifier = Modifier.align(Alignment.TopCenter).offset(92.dp, 4.dp),
            label = "exclaim",
        ) { key ->
            if (key != null) {
                val text = key.trimEnd { it.isDigit() }
                Box(Modifier.graphicsLayer { rotationZ = -10f }) {
                    LuText(text, luFont(30f).shadow(colorHex(0x1a120d).opacity(0.6f), 4f, 0f, 0f, density), colorHex(0x1a120d).opacity(0f))
                    LuText(text, luFont(30f).shadow(colorHex(0x1a120d), 0f, 2f, 2f, density), colorHex(if (text == "BLEH!") Lu.mint else Lu.gold))
                }
            }
        }
    }
}

private enum class CMood { idle, hungry, happy, yuck, sad }

/** Polyphemus, built from shapes: one huge eye, a unibrow, a mouth that gapes and chews, a tunic
 *  (the bib is laid over it), and a belly that swells as the streak grows. 260 × 300 points. */
@Composable
private fun CyclopsFace(mood: CMood, open: Float, look: Offset, belly: Float) {
    val moodSpec = swiftSpring<Float>(0.3, 0.6)
    val yuck = mood == CMood.yuck
    val skin0 by animateColorAsState(if (yuck) colorHex(0xb9d98c) else colorHex(0xf6caa0), swiftSpring(0.3, 0.6), label = "s0")
    val skin1 by animateColorAsState(if (yuck) colorHex(0x7fae5e) else colorHex(0xd9976a), swiftSpring(0.3, 0.6), label = "s1")
    val arm by animateFloatAsState(if (mood == CMood.happy) -40f else 18f, moodSpec, label = "arm")
    val brow by animateFloatAsState(if (mood == CMood.yuck) 8f else if (mood == CMood.sad) -8f else 0f, moodSpec, label = "brow")
    val browY by animateFloatAsState(if (mood == CMood.hungry) -76f else -66f, moodSpec, label = "browY")
    val pupil by animateFloatAsState(if (mood == CMood.hungry) 26f else 18f, moodSpec, label = "pupil")
    val lid by animateFloatAsState(if (mood == CMood.yuck || mood == CMood.sad) 1f else 0f, moodSpec, label = "lid")
    val smile by animateFloatAsState(if (mood == CMood.happy) 1f else 0f, moodSpec, label = "smile")
    val tongue by animateFloatAsState(if (yuck) 1f else 0f, moodSpec, label = "tongue")
    val op by animateFloatAsState(open, swiftSpring(0.25, 0.7), label = "open")
    val lookX by animateFloatAsState(look.x, moodSpec, label = "lx")
    val lookY by animateFloatAsState(look.y, moodSpec, label = "ly")
    PtCanvas(Modifier.fillMaxSize()) {
        val skin = Brush.verticalGradient(listOf(skin0, skin1))
        fun skinV(top: Float, bottom: Float) = Brush.verticalGradient(listOf(skin0, skin1), top, bottom)
        // Body + tunic (centre 130, 242)
        val bw = 200 * belly
        val bc = Offset(130f, 242f)
        drawOval(skinV(bc.y - 70, bc.y + 70), Offset(bc.x - bw / 2, bc.y - 70), Size(bw, 140f))
        clipRect(0f, bc.y - 18, size.width, bc.y + 78) {
            drawOval(Brush.verticalGradient(listOf(colorHex(Lu.coral), luShade(Lu.coral, -40)), bc.y - 70, bc.y + 70), Offset(bc.x - bw / 2, bc.y - 70), Size(bw, 140f))
        }
        // Arms
        for (side in listOf(-1, 1)) {
            val c = Offset(130f + side * 104 * belly, 236f)
            rotate(if (side < 0) arm else -arm, c) {
                drawRoundRect(skinV(c.y - 46, c.y + 46), Offset(c.x - 17, c.y - 46), Size(34f, 92f), CornerRadius(17f))
            }
        }
        // Head (centre 130, 98)
        val hc = Offset(130f, 98f)
        for (k in 0 until 3) {
            val c = Offset(hc.x + (k - 1) * 26, hc.y - 78)
            rotate((k - 1) * 28f, c) { drawOval(colorHex(0x4a2f1e), Offset(c.x - 17, c.y - 13), Size(34f, 26f)) }
        }
        drawCircle(skin1, 17f, Offset(hc.x - 80, hc.y + 4))
        drawCircle(skin1, 17f, Offset(hc.x + 80, hc.y + 4))
        drawCircle(skinV(hc.y - 86, hc.y + 86), 86f, hc)
        drawCircle(colorHex(Lu.coral).opacity(0.35f), 15f, Offset(hc.x - 54, hc.y + 30))
        drawCircle(colorHex(Lu.coral).opacity(0.35f), 15f, Offset(hc.x + 54, hc.y + 30))
        // Eye (centre 130, 80; 88 × 80)
        val ec = Offset(hc.x, hc.y - 18)
        val eyeRect = Rect(ec.x - 44, ec.y - 40, ec.x + 44, ec.y + 40)
        val eyePath = Path().apply { addOval(eyeRect) }
        clipPath(eyePath) {
            drawOval(Color.White, eyeRect.topLeft, eyeRect.size)
            val ic = Offset(ec.x + lookX * 16, ec.y + lookY * 14)
            drawCircle(Brush.radialGradient(0f to colorHex(0x8a5a2b), 2f / 22f to colorHex(0x8a5a2b), 1f to colorHex(0x4a2f1e), center = ic, radius = 22f), 21f, ic)
            drawCircle(Color.Black, pupil / 2, ic)
            drawCircle(Color.White, 4f, Offset(ic.x - 6, ic.y - 7))
            if (lid > 0.01f) drawRect(skin0.copy(alpha = skin0.alpha * lid), Offset(ec.x - 46, ec.y - 26 - 17), Size(92f, 34f))
            if (smile > 0.01f) {
                val lc = Offset(ec.x, ec.y + 44)
                drawOval(skin0.copy(alpha = smile), Offset(lc.x - 60, lc.y - 32), Size(120f, 64f))
                drawOval(colorHex(0x3a2412).opacity(0.6f * smile), Offset(lc.x - 58, lc.y - 30), Size(116f, 60f), style = Stroke(4f))
            }
        }
        // The eye's outline (only its upper part when he smiles)
        val outlineH = 80f - 34f * smile
        clipRect(eyeRect.left - 4, eyeRect.top - 4, eyeRect.right + 4, eyeRect.top + outlineH) {
            drawOval(colorHex(0x3a2412).opacity(0.5f), Offset(eyeRect.left + 1.5f, eyeRect.top + 1.5f), Size(85f, 77f), style = Stroke(3f))
        }
        // Unibrow
        val brc = Offset(hc.x, hc.y + browY)
        rotate(brow, brc) { drawRoundRect(colorHex(0x4a2f1e), Offset(brc.x - 48, brc.y - 6.5f), Size(96f, 13f), CornerRadius(6.5f)) }
        // Mouth (centre 130, 144)
        val mc = Offset(hc.x, hc.y + 46)
        val mw = 66 + op * 18
        val mh = 10 + op * 40
        drawOval(colorHex(0x5a1a1a), Offset(mc.x - mw / 2, mc.y - mh / 2), Size(mw, mh))
        if (op > 0.3f) {
            val ty = mc.y - op * 20 + 1
            drawRoundRect(Color.White, Offset(mc.x - 17, ty - 5), Size(12f, 10f), CornerRadius(2f))
            drawRoundRect(Color.White, Offset(mc.x + 5, ty - 5), Size(12f, 10f), CornerRadius(2f))
        }
        if (tongue > 0.01f) {
            val tc = Offset(mc.x + 6, mc.y + 18 + op * 10)
            drawOval(colorHex(0xe77f8f).opacity(tongue), Offset(tc.x - 13, tc.y - 11), Size(26f, 22f))
        }
    }
}

// MARK: Plates

@Composable
private fun Plate(
    model: PolyModel, i: Int, height: Float, frames: PolyFrames, picked: Int?, dragIndex: Int?, dragOffset: Offset, mouth: Offset,
    onPick: (Int?) -> Unit, onDrag: (Int, Offset, Offset) -> Unit, onDragEnd: (Int, Offset) -> Unit,
) {
    val r = model.round
    if (i !in r.foods.indices) return
    val food = r.foods[i]
    val stage = model.stage
    val isRight = i == r.correct
    val isFed = model.fed == i
    val glow = (stage == PolyModel.Stage.reveal || stage == PolyModel.Stage.gulp) && isRight
    val wrong = isFed && !isRight
    val density = LocalDensity.current.density
    val pickedNowState = rememberUpdatedState(picked)
    val dragIndexState = rememberUpdatedState(dragIndex)

    fun toMouth(): Offset {
        val fr = frames.plates[i] ?: return Offset.Zero
        if (mouth == Offset.Zero) return Offset.Zero
        return Offset(mouth.x - fr.center.x, mouth.y - fr.center.y)
    }
    val targetOffset: Offset = when (stage) {
        PolyModel.Stage.waiting -> if (dragIndex == i) dragOffset else Offset.Zero
        PolyModel.Stage.chomp, PolyModel.Stage.yuck -> if (isFed) toMouth() else Offset.Zero
        PolyModel.Stage.spit, PolyModel.Stage.reveal -> if (isFed) {
            val fr = frames.plates[i] ?: Rect.Zero
            Offset((if (fr.center.x < mouth.x) -1 else 1) * 560f, -420f)
        } else Offset.Zero
        PolyModel.Stage.gulp -> if (isRight) toMouth() else if (isFed) Offset(560f, -420f) else Offset.Zero
    }
    val targetScale = when (stage) {
        PolyModel.Stage.waiting -> if (dragIndex == i || picked == i) 1.08f else 1f
        PolyModel.Stage.chomp -> if (isFed) 0.1f else 1f
        PolyModel.Stage.yuck -> if (isFed) 0.45f else 1f
        PolyModel.Stage.spit, PolyModel.Stage.reveal -> if (isFed) 0.6f else (if (isRight && stage == PolyModel.Stage.reveal) 1.08f else 1f)
        PolyModel.Stage.gulp -> if (isRight) 0.1f else 1f
    }
    val targetOpacity = when (stage) {
        PolyModel.Stage.chomp -> if (isFed) 0f else 0.5f
        PolyModel.Stage.gulp -> if (isRight) 0f else 0.4f
        PolyModel.Stage.reveal -> if (isRight || isFed) 1f else 0.4f
        else -> 1f
    }
    val spin = !LudusMotion.reduced && isFed && !isRight &&
        (stage == PolyModel.Stage.spit || stage == PolyModel.Stage.reveal || stage == PolyModel.Stage.gulp)
    val dragging = stage == PolyModel.Stage.waiting && dragIndex == i
    val spec: AnimationSpec<Float> = when {
        stage == PolyModel.Stage.spit -> easeIn(0.55)
        dragging -> swiftSpring(0.15, 0.86)
        stage == PolyModel.Stage.waiting && dragIndex == null && picked == null -> swiftSpring(0.35, 0.65)
        else -> swiftSpring(0.42, 0.78)
    }
    val ox by animateFloatAsState(targetOffset.x, spec, label = "ox")
    val oy by animateFloatAsState(targetOffset.y, spec, label = "oy")
    val sc by animateFloatAsState(targetScale, if (stage == PolyModel.Stage.spit) easeIn(0.55) else swiftSpring(0.42, 0.78), label = "sc")
    val al by animateFloatAsState(targetOpacity, if (stage == PolyModel.Stage.spit) easeIn(0.55) else swiftSpring(0.42, 0.78), label = "al")
    val rot by animateFloatAsState(if (spin) 540f else 0f, if (stage == PolyModel.Stage.spit) easeIn(0.55) else swiftSpring(0.42, 0.78), label = "rot")
    val pickedNow = picked == i && stage == PolyModel.Stage.waiting
    val ring by animateFloatAsState(if (pickedNow) 1f else 0f, swiftSpring(0.3, 0.6), label = "ring")

    Box(
        Modifier
            .fillMaxWidth()
            .height(height.dp)
            .testTag("plate.$i")
            .semantics { contentDescription = food.word }
            .onGloballyPositioned { c ->
                val root = frames.root ?: return@onGloballyPositioned
                if (!root.isAttached || !c.isAttached) return@onGloballyPositioned
                val rr = root.localBoundingBoxOf(c, clipBounds = false)
                frames.plates[i] = Rect(rr.left / density, rr.top / density, rr.right / density, rr.bottom / density)
            }
            .pointerInput(i) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (model.stage != PolyModel.Stage.waiting || model.phase != ArcadeModel.Phase.playing) return@awaitEachGesture
                    val start = down.position
                    var dragged = false
                    var last = start
                    while (true) {
                        val e = awaitPointerEvent()
                        val c = e.changes.firstOrNull { it.id == down.id } ?: break
                        last = c.position
                        if (!c.pressed) break
                        val tr = (c.position - start) / density
                        if (!dragged && hypot(tr.x, tr.y) >= 4f) dragged = true
                        if (dragged && model.stage == PolyModel.Stage.waiting && model.phase == ArcadeModel.Phase.playing) {
                            if (dragIndexState.value != i) Haptics.light()
                            val fr = frames.plates[i] ?: Rect.Zero
                            onDrag(i, tr, Offset(fr.left + c.position.x / density, fr.top + c.position.y / density))
                            c.consume()
                        }
                    }
                    val fr = frames.plates[i] ?: Rect.Zero
                    if (dragged) onDragEnd(i, Offset(fr.left + last.x / density, fr.top + last.y / density))
                    else if (model.stage == PolyModel.Stage.waiting && model.phase == ArcadeModel.Phase.playing) {
                        // A tap only says the food (hearing is free) and lifts the plate; a second
                        // tap on the lifted plate feeds it (as does a drag to his mouth).
                        if (pickedNowState.value == i) { onPick(null); model.feed(i) }
                        else { LibraryVoice.say(food.word); Haptics.light(); onPick(i) }
                    }
                }
            },
    ) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                translationX = ox * density; translationY = oy * density
                scaleX = sc; scaleY = sc; rotationZ = rot; alpha = al
            }.answerMark(glow, wrong, 28.dp, Alignment.TopEnd, 2.dp),
        ) {
            PlateView(food, r.pictures, r.labels, height, glow, wrong)
            if (ring > 0f) Canvas(Modifier.fillMaxSize()) {
                drawOval(colorHex(Lu.gold).opacity(ring), Offset(2.dp.toPx(), 2.dp.toPx()), Size(size.width - 4.dp.toPx(), size.height - 4.dp.toPx()), style = Stroke(4.dp.toPx()))
            }
        }
        AnimatedVisibility(pickedNow && dragIndex == null, Modifier.align(Alignment.TopCenter).offset(y = (-16).dp - 12.dp),
            enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fixedSize().drawBehind { drawRoundRect(colorHex(0x1a120d).opacity(0.85f), cornerRadius = CornerRadius(size.height / 2)) }
                .padding(horizontal = 10.dp, vertical = 4.dp)) {
                LuText("👆 again to feed him", luFont(13f, Heavy), colorHex(0xfff3c4), maxLines = 1)
            }
        }
    }
}

/** One food on a plate: a big picture and/or its name, on a clay plate with a painted rim. */
@Composable
private fun PlateView(food: PFood, pictures: Boolean, labels: Boolean, height: Float, glow: Boolean, wrong: Boolean) {
    Column(
        Modifier.fillMaxSize()
            .then(if (glow) Modifier.dropShadow(OvalShape, colorHex(0x7dff8a).opacity(0.8f), 12.dp) else Modifier)
            .drawBehind {
                val k = density
                drawOval(Color.Black.opacity(0.28f), Offset(0f, 6 * k), size)
                drawOval(Brush.verticalGradient(listOf(colorHex(0xd9824a), colorHex(0xa9542a))), size = size)
                drawOval(Brush.verticalGradient(listOf(colorHex(0xfbf1dc), colorHex(0xe9d6b2)), 7 * k, size.height - 7 * k),
                    Offset(7 * k, 7 * k), Size(size.width - 14 * k, size.height - 14 * k))
                drawOval(colorHex(0x2b1a10).opacity(0.55f), Offset(3.5f * k, 3.5f * k), Size(size.width - 7 * k, size.height - 7 * k),
                    style = Stroke(2 * k, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5 * k, 4 * k))))
                // (iOS: `Color(hex: 0x00000000)` is opaque black — every plate wears a dark rim.)
                val lw = (if (glow) 5 else 4) * k
                drawOval(if (glow) colorHex(0x7dff8a) else if (wrong) colorHex(Lu.coral) else Color.Black, Offset(lw / 2, lw / 2), Size(size.width - lw, size.height - lw),
                    style = answerStroke(if (wrong) AnswerVerdict.wrong else null, lw))
            }
            .padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        if (pictures && food.emoji.isNotEmpty()) LuText(food.emoji, sysFont(if (labels) height * 0.42f else height * 0.52f))
        if (labels) LuText(food.word, luFont(if (pictures) 16f else 22f, Heavy), colorHex(0x2a1d10),
            Modifier.padding(horizontal = 12.dp), maxLines = 1, minimumScaleFactor = 0.75f)
    }
}

/** The wooden table the plates sit on (put it before the padding). */
private fun Modifier.polyTable(): Modifier = this
    .dropShadow(RoundedCornerShape(14.dp), Color.Black.opacity(0.5f), 10.dp, y = 6.dp)
    .drawBehind {
        val k = density
        val r = CornerRadius(14 * k)
        val clip = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, size.width, size.height, r)) }
        clipPath(clip) {
            drawRect(Brush.verticalGradient(listOf(colorHex(0x8a5a33), colorHex(0x5e3a1e))))
            for (j in 0 until 6) drawRect(Color.Black.opacity(0.12f), Offset(0f, (16 + j * 20) * k), Size(size.width, 2 * k))
            drawRect(colorHex(0xb07a48), size = Size(size.width, 8 * k))
        }
    }

/** Polyphemus's cave on the Sicilian shore: rough rock walls, the bright cave mouth showing the sea,
 *  stalactites, a fire's glow, his sheep dozing by the wall. Drawn once. */
@Composable
private fun PolyCave() {
    val measurer = rememberTextMeasurer()
    PtCanvas(Modifier.fillMaxSize()) { sz ->
        val w = sz.width
        val h = sz.height
        val mouth = Rect(w * 0.04f, h * 0.06f, w * 0.96f, h * 0.48f)
        drawRect(Brush.verticalGradient(listOf(colorHex(0x2a201b), colorHex(0x3d2e25), colorHex(0x4d3a2c)), 0f, h))
        // rock texture
        for (i in 0 until 46) {
            val x = libHash(i, 31) * w
            val y = libHash(i, 32) * h
            val r = 10 + libHash(i, 33) * 34
            drawOval(Color.Black.opacity(0.08f + libHash(i, 34) * 0.1f), Offset(x - r, y - r * 0.6f), Size(r * 2, r * 1.2f))
        }
        // the cave mouth: sky, the sun, the sea, a far island, a ship
        clipPath(caveMouth(mouth)) {
            drawRect(Brush.verticalGradient(listOf(colorHex(0x8fcdee), colorHex(0xf9e3b4)), 0f, h))
            val sun = Offset(w * 0.24f, mouth.top + mouth.height * 0.32f)
            drawCircle(Brush.radialGradient(0f to Color.Yellow.opacity(0.5f), 0.55f to Color.Yellow.opacity(0.25f), 1f to Color.Yellow.opacity(0f), center = sun, radius = 23f + 20f), 43f, sun)
            drawCircle(colorHex(0xfff3c0), 23f, sun)
            val isl = Offset(w * 0.7f, mouth.bottom - mouth.height * 0.24f)
            drawOval(colorHex(0x7f9f70), Offset(isl.x - w * 0.17f, isl.y - 22), Size(w * 0.34f, 44f))
            val seaH = mouth.height * 0.24f
            val seaC = mouth.bottom - mouth.height * 0.12f
            drawRect(Brush.verticalGradient(listOf(colorHex(0x3a9ccb), colorHex(0x1f6f9a)), seaC - seaH / 2, seaC + seaH / 2), Offset(0f, seaC - seaH / 2), Size(w, seaH))
            drawTextPt(measurer, "⛵️", sysFont(22f), Offset(w * 0.36f, mouth.bottom - mouth.height * 0.22f))
        }
        // stalactites over the top
        for (i in 0 until 10) {
            val x = i / 9f * w + (libHash(i, 35) - 0.5f) * 30
            val len = 26 + libHash(i, 36) * 56
            drawPath(Path().apply { moveTo(x - 15, 0f); lineTo(x + 15, 0f); lineTo(x + 2, len); close() }, colorHex(0x33261e))
        }
        // fire glow (left) and sheep (right) on the cave floor
        val fire = Offset(16f, h * 0.6f)
        drawCircle(Brush.radialGradient(0f to colorHex(0xffa040).opacity(0.5f), 4f / 150f to colorHex(0xffa040).opacity(0.5f), 1f to Color.Transparent, center = fire, radius = 150f), 150f, fire)
        drawTextPt(measurer, "🔥", sysFont(40f), Offset(26f, h * 0.6f))
        drawTextPt(measurer, "🐑", sysFont(34f), Offset(w - 30, h * 0.6f))
        scale(-1f, 1f, Offset(w - 60, h * 0.64f)) { drawTextPt(measurer, "🐑", sysFont(26f), Offset(w - 60, h * 0.64f)) }
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, colorHex(0x1d1511).opacity(0.85f)), h * 0.65f, h), Offset(0f, h * 0.65f), Size(w, h * 0.35f))
    }
}

/** The ragged outline of the cave's opening. */
private fun caveMouth(r: Rect): Path = Path().apply {
    moveTo(r.left + r.width * 0.06f, r.bottom)
    cubicTo(r.left - 10, r.center.y, r.left + r.width * 0.2f, r.top, r.center.x - 10, r.top + 8)
    cubicTo(r.right - r.width * 0.2f, r.top + 20, r.right + 10, r.center.y, r.right - r.width * 0.05f, r.bottom)
    close()
}
