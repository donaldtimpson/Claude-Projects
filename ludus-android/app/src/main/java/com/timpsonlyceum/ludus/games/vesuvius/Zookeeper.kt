package com.timpsonlyceum.ludus.games.vesuvius

import com.timpsonlyceum.ludus.core.botPick
import com.timpsonlyceum.ludus.core.diceShuffled
import com.timpsonlyceum.ludus.core.dicePick
import com.timpsonlyceum.ludus.core.LudusDice
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.timpsonlyceum.ludus.core.AnswerVerdict
import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.core.GameSpec
import com.timpsonlyceum.ludus.core.Heavy
import com.timpsonlyceum.ludus.core.LibraryVoice
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.LudusMotion
import com.timpsonlyceum.ludus.core.PtCanvas
import com.timpsonlyceum.ludus.core.Sfx
import com.timpsonlyceum.ludus.core.SfxKind
import com.timpsonlyceum.ludus.core.Symbol
import com.timpsonlyceum.ludus.core.answerMark
import com.timpsonlyceum.ludus.core.fadeLayer
import com.timpsonlyceum.ludus.core.answerStroke
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.drawTextPt
import com.timpsonlyceum.ludus.core.easeIn
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.fixedSize
import com.timpsonlyceum.ludus.core.linear
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luPanel
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.position
import com.timpsonlyceum.ludus.core.swiftSpring
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.tap
import com.timpsonlyceum.ludus.kit.ArcadeModel
import com.timpsonlyceum.ludus.kit.ArcadeShell
import com.timpsonlyceum.ludus.kit.HUDSpace
import com.timpsonlyceum.ludus.kit.LibrarySpeakerButton
import androidx.compose.ui.text.rememberTextMeasurer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.max
import kotlin.random.Random

// MARK: - Zookeeper's Breakfast (ZookeeperView.swift — Vesuvius · Science: food chains and food webs)
//
// Feeding time at the Emperor's menagerie. Drag (or tap) the right food to the hungry animal: it
// munches happily — or spits the wrong food back out ("Yuck!") and the right one is shown going in.
// Then the menagerie's food chains and webs: fill the gap in a chain, follow a web's arrows, sort
// living things into producers / consumers / decomposers, and "What if all the foxes vanish?".
// Round kinds and knobs fade in off `d` exactly as iOS; one right answer by construction (see
// `zkSelfCheck`).

// MARK: Foods

private data class Food(val emoji: String, val name: String, val plant: Boolean, val said: String)
private fun pf(e: String, n: String, s: String? = null) = Food(e, n, true, s ?: n)
private fun af(e: String, n: String, s: String? = null) = Food(e, n, false, s ?: n)

private object F {
    val grass = pf("🌾", "grass"); val hay = pf("🌾", "hay"); val leaves = pf("🍃", "leaves")
    val euc = pf("🌿", "eucalyptus", "eucalyptus leaves"); val bamboo = pf("🎋", "bamboo")
    val nectar = pf("🌸", "nectar", "flower nectar"); val bark = pf("🪵", "tree bark")
    val acorns = pf("🌰", "acorns"); val banana = pf("🍌", "banana", "bananas")
    val apple = pf("🍎", "apple", "apples"); val carrot = pf("🥕", "carrot", "carrots"); val cactus = pf("🌵", "cactus")
    val meat = af("🥩", "meat"); val fish = af("🐟", "fish"); val mouse = af("🐭", "mouse", "mice")
    val fly = af("🪰", "fly", "flies"); val ants = af("🐜", "ants"); val krill = af("🦐", "krill")
    val shrimp = af("🦐", "tiny shrimp"); val squid = af("🦑", "squid")
}
private val herbFar get() = listOf(F.meat, F.fish, F.mouse, F.fly)
private val carnFar get() = listOf(F.carrot, F.banana, F.apple, F.bamboo)

/** An animal at the feeding round: its food, wrong foods from its OWN kingdom it never eats
 *  (`near`), wrong foods from the other kingdom (`far`), and its fact line. */
private data class Eater(val emoji: String, val name: String, val food: Food, val near: List<Food> = emptyList(),
                         val far: List<Food>, val easy: Boolean = false, val fact: String? = null)

private val eaters: List<Eater> by lazy { listOf(
    // Plant-eaters. Rabbits really live on grass and hay (carrots are only an occasional treat).
    Eater("🐇", "rabbit", F.grass, far = herbFar, easy = true),
    Eater("🐄", "cow", F.hay, far = herbFar, easy = true),
    Eater("🐎", "horse", F.hay, far = herbFar, easy = true),
    Eater("🦒", "giraffe", F.leaves, far = herbFar, easy = true, fact = "Giraffes reach up high to eat tree leaves"),
    Eater("🐘", "elephant", F.hay, far = herbFar),
    Eater("🦓", "zebra", F.grass, far = herbFar),
    Eater("🦘", "kangaroo", F.grass, far = herbFar),
    Eater("🐐", "goat", F.hay, far = herbFar),
    Eater("🐼", "giant panda", F.bamboo, listOf(F.euc, F.nectar, F.cactus), listOf(F.ants, F.fly, F.krill), easy = true,
        fact = "Giant pandas eat almost nothing but bamboo — for about 12 hours a day"),
    Eater("🐨", "koala", F.euc, listOf(F.bamboo, F.grass, F.banana, F.acorns), listOf(F.meat, F.fish, F.ants),
        fact = "Koalas eat almost nothing but eucalyptus leaves"),
    Eater("🦫", "beaver", F.bark, listOf(F.nectar, F.cactus), listOf(F.fish, F.meat, F.ants),
        fact = "Beavers gnaw tree bark and twigs — they don't eat fish"),
    Eater("🐝", "honeybee", F.nectar, listOf(F.leaves, F.grass, F.bark), listOf(F.meat, F.fish),
        fact = "Bees drink flower nectar and turn it into honey"),
    Eater("🦋", "butterfly", F.nectar, listOf(F.leaves, F.grass, F.acorns), listOf(F.meat, F.fish),
        fact = "Butterflies sip nectar — it's their caterpillars that munch leaves"),
    Eater("🐛", "caterpillar", F.leaves, listOf(F.nectar), listOf(F.meat, F.fish, F.mouse),
        fact = "Caterpillars munch leaves — they grow up into butterflies or moths"),
    // Meat-eaters.
    Eater("🐅", "tiger", F.meat, listOf(F.ants, F.fly, F.krill), carnFar, easy = true),
    Eater("🐆", "leopard", F.meat, listOf(F.ants, F.krill), carnFar, easy = true),
    Eater("🦈", "shark", F.fish, listOf(F.ants, F.fly), carnFar, easy = true),
    Eater("🐧", "penguin", F.fish, listOf(F.mouse, F.ants), carnFar, easy = true),
    Eater("🦭", "seal", F.fish, listOf(F.mouse, F.ants), carnFar),
    Eater("🐬", "dolphin", F.fish, listOf(F.mouse, F.ants), carnFar),
    Eater("🦉", "owl", F.mouse, listOf(F.krill), carnFar),
    Eater("🐍", "snake", F.mouse, listOf(F.krill), carnFar),
    Eater("🐸", "frog", F.fly, listOf(F.meat, F.krill), carnFar, fact = "Frogs snap up flies with their long, sticky tongues"),
    Eater("🕷️", "spider", F.fly, listOf(F.krill, F.meat), carnFar, fact = "Spiders catch flies in their silk webs"),
    Eater("🦅", "sea eagle", F.fish, listOf(F.ants, F.krill), carnFar, fact = "Sea eagles swoop down and snatch fish from the water"),
    Eater("", "anteater", F.ants, listOf(F.fish, F.mouse, F.meat, F.krill), listOf(F.bamboo, F.hay),
        fact = "A giant anteater licks up thousands of ants with its long, sticky tongue"),
    Eater("🦩", "flamingo", F.shrimp, listOf(F.mouse, F.meat), listOf(F.bamboo, F.banana, F.carrot),
        fact = "Flamingos eat tiny shrimp and algae — that's what turns them pink"),
    Eater("🐋", "blue whale", F.krill, listOf(F.squid, F.meat), listOf(F.bamboo, F.grass),
        fact = "The blue whale — the biggest animal ever — eats tiny krill"),
) }

private data class Org(val emoji: String, val name: String)
private fun o(e: String, n: String) = Org(e, n)

/** Food chains, producer first; each link is eaten by the next. */
private val chains: List<List<Org>> = listOf(
    listOf(o("🌾", "grass"), o("🐰", "rabbit"), o("🦊", "fox")),
    listOf(o("🌾", "grass"), o("🦓", "zebra"), o("🦁", "lion")),
    listOf(o("🍃", "leaves"), o("🦒", "giraffe"), o("🦁", "lion")),
    listOf(o("🍃", "leaves"), o("🐛", "caterpillar"), o("🐦", "bird")),
    listOf(o("🌾", "grain"), o("🐭", "mouse"), o("🦉", "owl")),
    listOf(o("🌽", "corn"), o("🐔", "chicken"), o("🦊", "fox")),
    listOf(o("🌱", "plant"), o("🐌", "snail"), o("🦔", "hedgehog")),
    listOf(o("🌱", "plant"), o("🦗", "grasshopper"), o("🐸", "frog"), o("🐍", "snake")),
    listOf(o("🌾", "grain"), o("🐭", "mouse"), o("🐍", "snake"), o("🦅", "eagle")),
    listOf(o("🌿", "algae"), o("🦐", "krill"), o("🐟", "small fish"), o("🦭", "seal")),
)

/** Wrong-answer pools for chain gaps (see the Swift header for the rules). */
private val chainPlants = listOf(o("🌾", "grass"), o("🍃", "leaves"), o("🌱", "plant"), o("🌽", "corn"), o("🌻", "sunflower"), o("🌵", "cactus"))
private val strictHerbivores = listOf(o("🐮", "cow"), o("🐴", "horse"), o("🐰", "rabbit"), o("🦒", "giraffe"), o("🐘", "elephant"), o("🦓", "zebra"), o("🐨", "koala"))
private val strictCarnivores = listOf(o("🦁", "lion"), o("🐯", "tiger"), o("🦈", "shark"), o("🦉", "owl"), o("🦅", "eagle"), o("🐍", "snake"))
private val bigBeasts = listOf(o("🦁", "lion"), o("🐯", "tiger"), o("🦈", "shark"), o("🐘", "elephant"), o("🦅", "eagle"))

// MARK: Food webs

private data class WNode(val emoji: String, val name: String, val x: Float, val y: Float)
/** One question on a web: "What does <subject> eat?" (`eats`) or "Who eats <subject>?". */
private data class WAsk(val eats: Boolean, val subject: Int, val answer: Int, val wrong: List<Int>)
private data class FoodWeb(val place: String, val nodes: List<WNode>, val edges: List<Pair<Int, Int>>, val asks: List<WAsk>)

private val webs: List<FoodWeb> = listOf(
    FoodWeb("meadow",
        listOf(WNode("🌾", "grass", 0.5f, 0.86f), WNode("🐰", "rabbit", 0.2f, 0.5f), WNode("🐭", "mouse", 0.8f, 0.5f),
            WNode("🦊", "fox", 0.2f, 0.14f), WNode("🦉", "owl", 0.8f, 0.14f)),
        listOf(0 to 1, 0 to 2, 1 to 3, 2 to 3, 2 to 4),
        listOf(WAsk(true, 4, 2, listOf(0, 3)), WAsk(false, 1, 3, listOf(2, 0)), WAsk(true, 1, 0, listOf(3, 4)))),
    FoodWeb("pond",
        listOf(WNode("🌿", "pondweed", 0.2f, 0.86f), WNode("🌸", "flower", 0.8f, 0.86f), WNode("🐌", "snail", 0.2f, 0.5f),
            WNode("🦟", "mosquito", 0.8f, 0.56f), WNode("🦆", "duck", 0.2f, 0.14f), WNode("🐸", "frog", 0.55f, 0.32f),
            WNode("🐍", "snake", 0.82f, 0.12f)),
        listOf(0 to 2, 0 to 4, 2 to 4, 1 to 3, 3 to 5, 5 to 6),
        listOf(WAsk(true, 6, 5, listOf(0, 1)), WAsk(true, 5, 3, listOf(0, 1)), WAsk(false, 2, 4, listOf(1, 3)), WAsk(false, 3, 5, listOf(2, 1)))),
    FoodWeb("savanna",
        listOf(WNode("🌾", "grass", 0.22f, 0.86f), WNode("🌳", "acacia tree", 0.78f, 0.86f), WNode("🦓", "zebra", 0.22f, 0.5f),
            WNode("🦒", "giraffe", 0.78f, 0.5f), WNode("🦁", "lion", 0.5f, 0.14f)),
        listOf(0 to 2, 1 to 3, 2 to 4, 3 to 4),
        listOf(WAsk(true, 3, 1, listOf(2, 4)), WAsk(true, 2, 0, listOf(4, 3)), WAsk(false, 2, 4, listOf(3, 0)))),
    FoodWeb("ocean",
        listOf(WNode("🌿", "algae", 0.5f, 0.88f), WNode("🦐", "krill", 0.5f, 0.6f), WNode("🐟", "fish", 0.18f, 0.42f),
            WNode("🐋", "blue whale", 0.82f, 0.34f), WNode("🐧", "penguin", 0.22f, 0.12f), WNode("🦭", "leopard seal", 0.62f, 0.1f)),
        listOf(0 to 1, 1 to 2, 1 to 3, 2 to 4, 4 to 5),
        listOf(WAsk(true, 3, 1, listOf(5, 4)), WAsk(false, 4, 5, listOf(1, 0)), WAsk(true, 1, 0, listOf(3, 5)))),
)

// MARK: "What if…?" chains

private data class RLink(val emoji: String, val one: String, val many: String, val mass: Boolean, val plant: Boolean)
private fun rl(e: String, one: String, many: String, mass: Boolean = false, plant: Boolean = false) = RLink(e, one, many, mass, plant)
private val rippleChains: List<List<RLink>> = listOf(
    listOf(rl("🌾", "grass", "grass", mass = true, plant = true), rl("🐰", "rabbit", "rabbits"), rl("🦊", "fox", "foxes")),
    listOf(rl("🌾", "grass", "grass", mass = true, plant = true), rl("🦓", "zebra", "zebras"), rl("🦁", "lion", "lions")),
    listOf(rl("🌾", "grain", "grain", mass = true, plant = true), rl("🐭", "mouse", "mice"), rl("🦉", "owl", "owls")),
    listOf(rl("🍃", "leaf", "leaves", plant = true), rl("🐛", "caterpillar", "caterpillars"), rl("🐦", "bird", "birds")),
    listOf(rl("🌱", "plant", "plants", plant = true), rl("🦗", "grasshopper", "grasshoppers"), rl("🐸", "frog", "frogs"), rl("🐍", "snake", "snakes")),
    listOf(rl("🌿", "algae", "algae", mass = true, plant = true), rl("🦐", "krill", "krill"), rl("🐟", "fish", "fish"), rl("🦭", "seal", "seals")),
)

private enum class Role { producer, consumer, decomposer }
/** (emoji, name, role, article) — article "" for mass nouns ("Grass makes its own food"). */
private data class RoleThing(val emoji: String, val name: String, val role: Role, val article: String)
private val roleThings = listOf(
    RoleThing("🌾", "grass", Role.producer, ""), RoleThing("🌳", "tree", Role.producer, "a"), RoleThing("🌻", "sunflower", Role.producer, "a"),
    RoleThing("🌵", "cactus", Role.producer, "a"), RoleThing("🍀", "clover", Role.producer, ""), RoleThing("🌲", "pine tree", Role.producer, "a"),
    RoleThing("🦁", "lion", Role.consumer, "a"), RoleThing("🐰", "rabbit", Role.consumer, "a"), RoleThing("🐻", "bear", Role.consumer, "a"),
    RoleThing("🐸", "frog", Role.consumer, "a"), RoleThing("🦉", "owl", Role.consumer, "an"), RoleThing("🐮", "cow", Role.consumer, "a"),
    RoleThing("🐟", "fish", Role.consumer, "a"), RoleThing("🦊", "fox", Role.consumer, "a"),
    RoleThing("🍄", "mushroom", Role.decomposer, "a"), RoleThing("🪱", "earthworm", Role.decomposer, "an"),
)

// MARK: Rounds

private enum class ZKKind { feed, chain, web, roles, ripple }

private data class ZKItem(val id: Int, val emoji: String, val label: String)
private data class ZKZone(val id: Int, val emoji: String, val title: String, val sub: String)

private data class ZKRound(
    val kind: ZKKind,
    val question: String = "",
    val animal: Org = Org("", ""),     // feed: the hungry animal
    val tray: List<ZKItem>,            // what can be dragged / tapped
    val zones: List<ZKZone>,           // where it can go
    val answerItem: Int,
    val answerZone: Int,
    val chain: List<Org> = emptyList(),
    val gap: Int = 0,
    val web: Int? = null,
    val webAsk: WAsk? = null,
    val ripple: List<RLink> = emptyList(),
    val vanished: Int = 0,
    val asked: Int = 0,
    val lesson: String,                // the fact, shown after every answer
)

private val roleZones = listOf(
    ZKZone(0, "☀️", "PRODUCER", "makes its own food"),
    ZKZone(1, "🍴", "CONSUMER", "eats other living things"),
    ZKZone(2, "♻️", "DECOMPOSER", "breaks down dead things"),
)

private fun zkCap(s: String): String = s.take(1).uppercase() + s.drop(1)

/** A feeding round (see the Swift for the rules). */
private fun feedRound(easy: Boolean, choices: Int, same: Double, specialists: Double, base: Int): ZKRound {
    var pool = if (easy) eaters.filter { it.easy } else eaters
    if (!easy && LudusDice.unit() < specialists) pool = pool.filter { it.near.isNotEmpty() }
    val a = pool.dicePick()!!
    val near = a.near.diceShuffled().toMutableList()
    val far = a.far.diceShuffled().toMutableList()
    val wrong = ArrayList<Food>()
    while (wrong.size < choices - 1) {
        val useNear = near.isNotEmpty() && (LudusDice.unit() < same || far.isEmpty())
        val f = if (useNear) near.removeAt(0) else (if (far.isEmpty()) null else far.removeAt(0))
        f ?: break
        if (f.emoji != a.food.emoji && wrong.none { it.emoji == f.emoji }) wrong.add(f)
    }
    val foods = (listOf(a.food) + wrong).diceShuffled()
    val tray = foods.mapIndexed { i, f -> ZKItem(base + i, f.emoji, f.name) }
    val right = tray.first { it.emoji == a.food.emoji }.id
    val fact = a.fact ?: "The ${a.name} eats ${a.food.said}"
    return ZKRound(ZKKind.feed, "What does the ${a.name} eat?", Org(a.emoji, a.name), tray,
        listOf(ZKZone(0, a.emoji, a.name, "")), right, 0,
        lesson = "${if (a.emoji.isEmpty()) "" else a.emoji + " "}$fact ${a.food.emoji}")
}

private fun roleRound(base: Int): ZKRound {
    val role = listOf(Role.producer, Role.consumer, Role.decomposer).dicePick()!!
    val t = roleThings.filter { it.role == role }.dicePick()!!
    val z = roleZones[role.ordinal]
    val subject = if (t.article.isEmpty()) t.name else "${t.article} ${t.name}"
    val asked = if (t.article.isEmpty()) t.name else "the ${t.name}"
    return ZKRound(ZKKind.roles, "Is $asked a producer, a consumer or a decomposer?",
        tray = listOf(ZKItem(base, t.emoji, t.name)), zones = roleZones, answerItem = base, answerZone = role.ordinal,
        lesson = "${t.emoji} ${zkCap(subject)} ${z.sub} — a ${z.title.lowercase()}.")
}

/** Fill the gap in a food chain. Wrong choices are picked by role so none of them can fit. */
private fun chainRound(links: Int?, choices: Int, base: Int): ZKRound {
    val pool = chains.filter { links == null || it.size == links }
    val c = pool.dicePick()!!
    val gap = LudusDice.below(c.size)
    val right = c[gap]
    val decoys = when (gap) {
        0 -> bigBeasts
        1 -> chainPlants + strictCarnivores
        else -> chainPlants + strictHerbivores
    }
    val inChain = c.map { it.emoji }.toSet()
    val picks = arrayListOf(right)
    for (d in decoys.diceShuffled()) if (!inChain.contains(d.emoji) && picks.none { it.emoji == d.emoji }) {
        picks.add(d); if (picks.size == choices) break
    }
    val shuffled = picks.diceShuffled()
    val tray = shuffled.mapIndexed { i, p -> ZKItem(base + i, p.emoji, p.name) }
    val lesson = if (gap + 1 < c.size) "${c[gap + 1].emoji} The ${c[gap + 1].name} eats the ${right.name}. ${right.emoji}"
    else "${right.emoji} The ${right.name} eats the ${c[gap - 1].name}. ${c[gap - 1].emoji}"
    return ZKRound(ZKKind.chain, "What fills the gap in the food chain?", tray = tray,
        zones = listOf(ZKZone(0, "❓", "", "")), answerItem = tray.first { it.emoji == right.emoji }.id, answerZone = 0,
        chain = c, gap = gap, lesson = lesson)
}

/** Read a food web's arrows: "What does the owl eat?" / "Who eats the rabbit?" */
private fun webRound(base: Int): ZKRound {
    val wi = LudusDice.below(webs.size)
    val w = webs[wi]
    val q = w.asks.dicePick()!!
    val s = w.nodes[q.subject]
    val a = w.nodes[q.answer]
    val opts = (listOf(q.answer) + q.wrong).diceShuffled()
    val tray = opts.mapIndexed { i, n -> ZKItem(base + i, w.nodes[n].emoji, w.nodes[n].name) }
    val question = if (q.eats) "Follow the arrows: what does the ${s.name} eat?" else "Follow the arrows: who eats the ${s.name}?"
    val lesson = if (q.eats) "${a.emoji} → ${s.emoji}  The ${s.name} eats the ${a.name}."
    else "${s.emoji} → ${a.emoji}  The ${a.name} eats the ${s.name}."
    return ZKRound(ZKKind.web, question, tray = tray, zones = listOf(ZKZone(0, "", "", "")),
        answerItem = tray.first { it.label == a.name }.id, answerZone = 0, web = wi, webAsk = q, lesson = lesson)
}

/** The true answer is MORE when the asked-about link lost the thing that ate it, FEWER when it lost its food. */
private fun rippleOutcome(c: List<RLink>, vanished: Int, asked: Int): Boolean {
    if (asked < vanished) return (vanished - asked) % 2 == 1
    return false
}

private fun rippleRound(twoSteps: Boolean, base: Int): ZKRound {
    data class Opt(val c: List<RLink>, val v: Int, val a: Int)
    val options = ArrayList<Opt>()
    for (c in rippleChains) {
        val n = c.size
        options.add(Opt(c, n - 1, n - 2))            // top vanishes → its food: more
        options.add(Opt(c, 0, 1))                    // producer dies → its eater: fewer
        for (k in 1 until n - 1) {                   // a middle link vanishes
            options.add(Opt(c, k, k + 1))            //   its eater: fewer
            options.add(Opt(c, k, k - 1))            //   its food: more
        }
        if (twoSteps) { options.add(Opt(c, n - 1, n - 3)); options.add(Opt(c, n - 1, n - 3)) }   // top → two down: less
    }
    val op = options.dicePick()!!
    val c = op.c
    val gone = c[op.v]
    val it = c[op.a]
    val more = rippleOutcome(c, op.v, op.a)
    val verb = if (gone.plant) (if (gone.mass) "dies" else "die") else (if (gone.mass) "vanishes" else "vanish")
    val question = "What if all the ${gone.many} $verb? What happens to the ${it.many}?"
    val fewerWord = if (it.mass) "Less" else "Fewer"
    val tray = listOf(ZKItem(base, "${it.emoji}⬆️", "More ${it.many}"), ZKItem(base + 1, "${it.emoji}⬇️", "$fewerWord ${it.many}")).diceShuffled()
    val pron = if (it.mass) "it" else "them"
    val lesson = if (op.a == op.v - 1) "No ${gone.many} to eat $pron → more ${it.many}!"
    else if (op.a == op.v + 1) "No ${gone.many} to eat → ${fewerWord.lowercase()} ${it.many}!"
    else {
        val mid = c[op.v - 1]
        "No ${gone.many} → more ${mid.many} → they eat more ${it.many} → ${fewerWord.lowercase()} ${it.many}!"
    }
    return ZKRound(ZKKind.ripple, question, tray = tray, zones = listOf(ZKZone(0, "", "", "")),
        answerItem = if (more) base else base + 1, answerZone = 0, ripple = c, vanished = op.v, asked = op.a, lesson = lesson)
}

/** The knobs of one round (read off the continuous difficulty `d` by the model). */
private data class ZKKnobs(
    var kind: Int = 0,             // 0 feed · 1 chain · 2 web · 3 roles · 4 what-if
    var easy: Boolean = true,      // level-I animals only
    var choices: Int = 2,          // foods on the tray (feed)
    var same: Double = 0.0,        // chance a wrong food is from the animal's own kingdom
    var specialists: Double = 0.0,
    var links: Int? = 3,           // chain length (null = any)
    var chainChoices: Int = 3,
    var twoSteps: Boolean = false,
)

private fun zkRound(k: ZKKnobs, base: Int): ZKRound = when (k.kind) {
    0 -> feedRound(k.easy, k.choices, k.same, k.specialists, base)
    1 -> chainRound(k.links, k.chainChoices, base)
    2 -> webRound(base)
    3 -> roleRound(base)
    else -> rippleRound(k.twoSteps, base)
}

/** Each round has exactly one right (item, zone) pair, and every wrong choice is wrong by the rules. */
private fun zkSelfCheck(): String? {
    for (e in eaters) {
        if (e.near.any { it.plant != e.food.plant }) return "${e.name}: a near food from the other kingdom"
        if (e.far.any { it.plant == e.food.plant }) return "${e.name}: a far food from its own kingdom"
        if ((e.near + e.far).any { it.emoji == e.food.emoji }) return "${e.name}: its own food listed as wrong"
        if (e.near.size + e.far.size < 3) return "${e.name}: too few wrong foods"
    }
    for ((wi, w) in webs.withIndex()) {
        for ((a, b) in w.edges) if (a == b || a !in w.nodes.indices || b !in w.nodes.indices) return "web $wi: bad edge"
        for (q in w.asks) {
            val follow = if (q.eats) w.edges.filter { it.second == q.subject }.map { it.first } else w.edges.filter { it.first == q.subject }.map { it.second }
            if (follow != listOf(q.answer)) return "web ${w.place}: ${w.nodes[q.subject].name} has ${follow.size} arrows to follow"
            if (q.wrong.contains(q.answer) || q.wrong.contains(q.subject) || q.wrong.toSet().size != q.wrong.size) return "web ${w.place}: bad options"
        }
    }
    val herbs = strictHerbivores.map { it.emoji }.toSet()
    val carns = strictCarnivores.map { it.emoji }.toSet()
    val plants = chainPlants.map { it.emoji }.toSet()
    val bigs = bigBeasts.map { it.emoji }.toSet()
    for (kind in 0..4) {
        for (i in 0 until 500) {
            val k = ZKKnobs(kind, i % 3 == 0, 2 + i % 3, (i % 5) / 4.0, (i % 2).toDouble(), listOf(3, 4, null)[i % 3], 3 + i % 2, i % 2 == 0)
            val r = zkRound(k, 0)
            if (r.tray.none { it.id == r.answerItem } || r.zones.none { it.id == r.answerZone }) return "kind $kind: answer missing"
            if (r.tray.map { it.emoji }.toSet().size != r.tray.size) return "kind $kind: duplicate choice"
            if (r.question.isEmpty() || r.question.contains("  ")) return "kind $kind: question"
            when (r.kind) {
                ZKKind.feed -> {
                    val e = eaters.firstOrNull { it.name == r.animal.name } ?: return "unknown eater"
                    val wrongOK = (e.near + e.far).map { it.emoji }.toSet()
                    for (it in r.tray) if (it.id != r.answerItem && !wrongOK.contains(it.emoji)) return "${e.name} offered ${it.emoji}"
                    if (r.tray.firstOrNull { it.id == r.answerItem }?.emoji != e.food.emoji) return "${e.name}: wrong answer"
                    if (k.easy && !e.easy) return "easy feed round with a hard animal"
                    if (r.tray.size != k.choices) return "feed with ${r.tray.size} foods"
                }
                ZKKind.roles -> {
                    if (r.tray.size != 1) return "role round with ${r.tray.size} items"
                    if (r.lesson.contains(" A grass") || r.lesson.startsWith("🌾 A ")) return "role article"
                }
                ZKKind.chain -> {
                    for (it in r.tray) if (it.id != r.answerItem) {
                        val ok = if (r.gap == 0) bigs.contains(it.emoji)
                        else if (r.gap == 1) (plants.contains(it.emoji) || carns.contains(it.emoji))
                        else (plants.contains(it.emoji) || herbs.contains(it.emoji))
                        if (!ok || r.chain.any { c -> c.emoji == it.emoji }) return "chain decoy ${it.emoji} could fit"
                    }
                    if (r.tray.size < 3) return "chain with ${r.tray.size} choices"
                }
                ZKKind.web -> {
                    val wi = r.web ?: return "web missing"
                    val q = r.webAsk ?: return "web missing"
                    val right = r.tray.first { it.id == r.answerItem }
                    if (right.label != webs[wi].nodes[q.answer].name) return "web answer"
                }
                ZKKind.ripple -> {
                    val d = r.vanished - r.asked
                    val expectMore = when (d) {
                        1 -> true
                        -1 -> false
                        2 -> false
                        else -> return "ripple distance $d"
                    }
                    val right = r.tray.first { it.id == r.answerItem }
                    if (right.label.startsWith("More") != expectMore) return "ripple answer ${r.question}"
                }
            }
        }
    }
    return null
}

// MARK: Model

private class ZooModel : ArcadeModel(GameID.zookeeper.rawValue) {
    enum class Outcome { none, yum, yuck }

    var round by mutableStateOf(ZKRound(ZKKind.feed, tray = emptyList(), zones = emptyList(), answerItem = 0, answerZone = 0, lesson = ""))
    var outcome by mutableStateOf(Outcome.none)
    var revealing by mutableStateOf(false)
    var wrongItem by mutableStateOf<Int?>(null)
    var wrongZone by mutableStateOf<Int?>(null)
    var beat by mutableIntStateOf(0)          // bumps on each reaction (shake / munch)
    var cheers by mutableIntStateOf(0)
    var roundID by mutableIntStateOf(0)
    /** False while one board fades out and the next comes in: the question and its board change together. */
    var showing by mutableStateOf(true)
    val space = VesSpace()                    // the zone frames (kept current by the view)
    private var locked = false
    private val clock = VesRunClock()

    /** About 75 s a level for a child: ~7 s a meal at I → 10 s by VI: 8 a level. */
    override fun perLevel(level: Int): Int = 8

    override fun onBegin() {
        clock.reset()
        showing = true
        newRound()
    }

    /** Item `item` was dropped on zone `zone`. True = it's taken (the right pair). */
    fun drop(item: Int, zone: Int): Boolean {
        if (phase != Phase.playing || locked || !showing) return false
        locked = true
        if (item == round.answerItem && zone == round.answerZone) {
            outcome = Outcome.yum
            beat += 1; cheers += 1
            hit()
            // Fed: two big chomps in time with the munching, then a happy squeak. Other boards: the squeak.
            if (round.kind == ZKKind.feed) {
                Sfx.play(SfxKind.chomp, 0.8f)
                clock.after(0.44) { Sfx.play(SfxKind.chomp, 0.65f) }
                clock.after(0.8) { Sfx.play(SfxKind.squeak, 0.7f) }
            } else {
                clock.after(0.15) { Sfx.play(SfxKind.squeak, 0.7f) }
            }
            clock.after(if (round.kind == ZKKind.feed) 1.6 else 2.2) { next() }
            return true
        }
        wrongItem = item; wrongZone = zone
        outcome = Outcome.yuck; beat += 1
        // "Bleh": the head-shake with a soft, sympathetic groan.
        Sfx.play(SfxKind.groan, 0.3f)
        val last = miss(delay = 3.0)
        clock.after(0.8) { revealing = true }
        if (!last) clock.after(3.2) { next() }
        return false
    }

    /** A drag of `item` released at `p`: hit-test the zones, then drop. False = spring home. */
    fun release(item: Int, p: Offset): Boolean {
        val z = vesZoneHit(p, space.zones) ?: return false
        return drop(item, z)
    }

    private fun next() {
        if (phase != Phase.playing) return
        // Fade the old board (and its question) out first, then bring the new pair in together.
        showing = false
        clock.after(0.3) {
            if (phase != Phase.playing) return@after
            newRound()
            showing = true
        }
    }

    private fun newRound() {
        locked = false; outcome = Outcome.none; revealing = false; wrongItem = null; wrongZone = null
        roundID += 1
        val k = knobs()
        var r = zkRound(k, roundID * 100)
        // Avoid the same animal / question twice in a row.
        if (r.question == round.question || (r.kind == ZKKind.feed && r.animal.name == round.animal.name)) r = zkRound(k, roundID * 100)
        round = r
        LibraryVoice.say(r.question)
    }

    val ask: String get() = round.question

    /** Everything about the next round, read off the continuous difficulty `d`. */
    private fun knobs(): ZKKnobs {
        val k = ZKKnobs()
        k.kind = tier(listOf(1.0, 2.6, 4.0, 5.0, 6.2), keep = 0.08)
        k.easy = !chance(1.0, from = 1.3, to = 2.3)
        k.choices = rampInt(2, 4, from = 1.4, to = 4.5)
        k.same = ramp(0.0, 0.9, from = 2.0, to = 4.0)
        k.specialists = ramp(0.0, 0.6, from = 2.2, to = 4.0)
        k.links = if (chance(0.6, from = 3.4, to = 5.5)) 4 else 3
        k.chainChoices = rampInt(3, 4, from = 3.6, to = 5.5)
        k.twoSteps = LudusDice.unit() < ramp(0.0, 0.5, from = 7.2, to = 8.5) + ramp(0.0, 0.3, from = 8.5, to = 9.5)
        return k
    }

    val words: Double get() = ramp(0.0, 1.0, from = 1.5, to = 2.1)
    val penHint: Double get() = ramp(1.0, 0.0, from = 5.5, to = 6.5)

    override fun botAct(correct: Boolean) {
        if (locked || !showing || round.tray.isEmpty()) return
        // Release the item over the centre of a zone, through the same hit test a finger uses.
        fun fling(item: Int, zone: Int) {
            val f = space.zones[zone]
            if (f == null) { drop(item, zone); return }
            release(item, f.center)
        }
        if (correct) { fling(round.answerItem, round.answerZone); return }
        // A random slip: a wrong item where the right one goes, or the right item in a wrong zone.
        val wrongItems = round.tray.filter { it.id != round.answerItem }.map { it.id to round.answerZone }
        val wrongZones = round.zones.filter { it.id != round.answerZone }.map { round.answerItem to it.id }
        (wrongItems + wrongZones).botPick()?.let { (item, zone) -> fling(item, zone) }
    }
}

// MARK: Views

@Composable
fun ZookeeperView(onClose: () -> Unit) {
    val model = remember { ZooModel() }
    ArcadeShell(
        model,
        GameID.zookeeper.spec ?: GameSpec("Zookeeper's Breakfast", "", "", GameID.zookeeper),
        accent = Lu.mint,
        onClose = onClose,
        backdrop = { Menagerie(paused = model.phase != ArcadeModel.Phase.playing) },
    ) {
        ZooPlay(model)
    }
    LaunchedEffect(Unit) {
        if (LudusDebug.has("LUDUS_SELFCHECK")) Thread { LudusDebug.log("SELFCHECK zookeeper: ${LudusDice.quietly { zkSelfCheck() } ?: "OK"}") }.start()
    }
}

@Composable
private fun ZooPlay(model: ZooModel) {
    val showAlpha by animateFloatAsState(if (model.showing) 1f else 0f,
        if (model.showing) swiftSpring(0.45, 0.8) else easeIn(0.25), label = "showing")
    Column(
        Modifier.fillMaxSize().padding(horizontal = 14.dp).padding(bottom = 6.dp).vesSpace(model.space),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HUDSpace(54f)
        Row(
            Modifier
                .graphicsLayer { alpha = showAlpha }
                .drawBehind {
                    val cr = CornerRadius(size.height / 2)
                    drawRoundRect(colorHex(0xf7ecd0).opacity(0.92f), cornerRadius = cr)
                    drawRoundRect(colorHex(0x9c7b33), cornerRadius = cr, style = Stroke(2.dp.toPx()))
                }
                .padding(start = 6.dp, end = 14.dp, top = 5.dp, bottom = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LibrarySpeakerButton(size = 34f) { LibraryVoice.say(model.ask) }
            LuText(model.ask, luSerif(18f, FontWeight.Black), colorHex(0x3a2410), maxLines = 2, minimumScaleFactor = 0.7f)
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Appear(
                model.showing,
                Modifier.fillMaxSize(),
                enter = LudusMotion.enter(slideInHorizontally(swiftSpring(0.45, 0.8)) { it } + fadeIn(swiftSpring(0.45, 0.8))),
                exit = fadeOut(easeIn(0.25)),
            ) {
                Column(Modifier.fillMaxSize()) {
                    when (model.round.kind) {
                        ZKKind.feed -> FeedStage(model)
                        ZKKind.chain -> ChainStage(model)
                        ZKKind.web -> WebStage(model)
                        ZKKind.roles -> PenStage(model)
                        ZKKind.ripple -> RippleStage(model)
                    }
                }
            }
        }
        Lesson(model)
    }
}

private val showWords: (ZooModel) -> Boolean = { it.words > 0.5 }

/** The fact behind the answer — after every answer, right or wrong. */
@Composable
private fun Lesson(model: ZooModel) {
    val on = model.showing && (model.outcome == ZooModel.Outcome.yum || model.revealing)
    val a by animateFloatAsState(if (on) 1f else 0f, swiftSpring(0.35, 0.6), label = "lesson")
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp)
            .graphicsLayer { alpha = a }
            .drawBehind { drawRoundRect(Color.Black.opacity(0.7f), cornerRadius = CornerRadius(14.dp.toPx())) }
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        LuText(model.round.lesson, luFont(17f, Heavy), colorHex(if (model.outcome == ZooModel.Outcome.yum) Lu.mint else Lu.gold),
            maxLines = 2, minimumScaleFactor = 0.7f, align = TextAlign.Center)
    }
}

/** Feed: the animal (the drop zone) above a tray of foods. */
@Composable
private fun ColumnScope.FeedStage(model: ZooModel) {
    val r = model.round
    val rightFood = r.tray.firstOrNull { it.id == r.answerItem }
    val spat = r.tray.firstOrNull { it.id == model.wrongItem }
    Box(Modifier.weight(1f).fillMaxWidth().vesDropZone(0, model.space)) {
        // The enclosure: a fence across the back, trampled earth, a stone water trough.
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val w = maxWidth.value
            val h = maxHeight.value
            PtCanvas(Modifier.fillMaxSize()) {
                val top = 30f
                drawRect(colorHex(0x8a5a2e), Offset(0f, top), Size(w, 6f))
                drawRect(colorHex(0x8a5a2e), Offset(0f, top + 20), Size(w, 6f))
                val sp = (w - 8 * 8) / 9
                for (i in 0 until 8) drawRect(colorHex(0x6e4220), Offset(sp + i * (sp + 8), top + 13 - 25), Size(8f, 50f))
                // trampled earth
                val ec = Offset(w / 2, h - 20 - 60)
                scale(1f, 120f / 330f, pivot = ec) {
                    drawCircle(Brush.radialGradient(0f to colorHex(0xc9a46a), (10f / 170f) to colorHex(0xc9a46a), 1f to colorHex(0xb08850).opacity(0f),
                        center = ec, radius = 170f), 165f, ec)
                }
                // trough
                drawRoundRect(colorHex(0xbdb3a2), Offset(16f, h - 16 - 26), Size(70f, 26f), CornerRadius(6f))
                drawRoundRect(colorHex(0x5fa8d8), Offset(21f, h - 16 - 21), Size(60f, 16f), CornerRadius(4f))
            }
        }
        AnimalActor(r.animal.emoji, model.outcome, model.beat, 160f, Modifier.align(Alignment.Center))
        // A wrong food is spat back out — off to the side, never over the animal's face.
        if (model.outcome == ZooModel.Outcome.yuck && spat != null) androidx.compose.runtime.key(model.beat) { SpatFood(spat.emoji, Modifier.align(Alignment.Center)) }
        val showRight = model.outcome == ZooModel.Outcome.yum || model.revealing
        Appear(showRight && rightFood != null, Modifier.align(Alignment.Center),
            enter = LudusMotion.enter(fadeIn(swiftSpring(0.45, 0.6)) + scaleIn(swiftSpring(0.45, 0.6), 0.2f)), exit = fadeOut()) {
            val sc by animateFloatAsState(if (model.outcome == ZooModel.Outcome.yum) 0.6f else 1f, swiftSpring(0.35, 0.6), label = "food")
            LuText(rightFood?.emoji ?: "", sysFont(54f), modifier = Modifier.offset(78.dp, 66.dp).graphicsLayer { scaleX = sc; scaleY = sc })
        }
        VesBurst(model.cheers, listOf("❤️", "✨", "😋", "⭐️"), Modifier.fillMaxSize(), radius = 120f, size = 28f)
        Box(Modifier.align(Alignment.TopEnd).padding(14.dp)) { ZooBubble(model) }
        if (showWords(model)) {
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp)
                .drawBehind { drawRoundRect(Color.Black.opacity(0.3f), cornerRadius = CornerRadius(size.height / 2)) }
                .padding(horizontal = 12.dp, vertical = 4.dp)) {
                LuText(r.animal.name, luFont(18f, Heavy), colorHex(Lu.ink))
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    Tray(model, r.tray, big = r.tray.size <= 2)
}

@Composable
private fun ZooBubble(model: ZooModel) {
    val o = model.outcome
    val feed = model.round.kind == ZKKind.feed
    AnimatedContent(
        targetState = Triple(o, feed, model.roundID),
        transitionSpec = {
            LudusMotion.enter(fadeIn(swiftSpring(0.35, 0.6)) + scaleIn(swiftSpring(0.35, 0.6), 0f)) togetherWith
                LudusMotion.exit(fadeOut(swiftSpring(0.35, 0.6)) + scaleOut(swiftSpring(0.35, 0.6), 0f)) using androidx.compose.animation.SizeTransform(clip = false)
        },
        contentAlignment = Alignment.TopEnd,
        label = "bubble",
    ) { (oc, fd, rid) ->
        when (oc) {
            ZooModel.Outcome.yum -> VesBubble(if (fd) listOf("Yum! 😋", "Mmm! 😋", "Thank you! 💛")[rid % 3] else listOf("Right! ⭐️", "Yes! 😄", "Bene! 💛")[rid % 3])
            ZooModel.Outcome.yuck -> VesBubble(if (fd) "Yuck! 🤢" else "Not quite! 🤔", hex = 0xf3c4b8)
            ZooModel.Outcome.none -> if (fd) VesBubble("I'm hungry! 🍽️")
        }
    }
}

@Composable
private fun Tray(model: ZooModel, items: List<ZKItem>, big: Boolean) {
    Row(Modifier.fillMaxWidth().zIndex(2f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for (it in items) {
            val used = model.outcome == ZooModel.Outcome.yum && it.id == model.round.answerItem && model.round.kind == ZKKind.feed
            val state = if ((model.revealing || model.outcome == ZooModel.Outcome.yum) && it.id == model.round.answerItem) ZKMark.right
            else if (model.wrongItem == it.id) ZKMark.wrong else ZKMark.plain
            VesDragToken(
                model.space,
                Modifier.weight(1f).fadeLayer(8.dp) { alpha = if (used) 0.15f else 1f }.testTag("zoo.item.${it.id}"),   // room for the ✓ that overhangs the corner
                enabled = model.outcome == ZooModel.Outcome.none,
                label = it.label,
                onRelease = { p -> model.release(it.id, p) },
                onTap = { model.drop(it.id, 0) },
                onLift = { Sfx.play(SfxKind.tick, 0.6f) },
            ) {
                ZKCard(it, big, showWords(model) || model.round.kind != ZKKind.feed, state)
            }
        }
    }
}

private enum class ZKMark { plain, right, wrong }

@Composable
private fun ZKCard(item: ZKItem, big: Boolean, words: Boolean, state: ZKMark) {
    val sc by animateFloatAsState(if (state == ZKMark.right) 1.06f else 1f, swiftSpring(0.35, 0.6), label = "card")
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = (if (big) 124 else 90).dp)
            .graphicsLayer { scaleX = sc; scaleY = sc }
            .answerMark(if (state == ZKMark.right) AnswerVerdict.right else (if (state == ZKMark.wrong) AnswerVerdict.wrong else null), 24.dp)
            .drawBehind {
                val cr = CornerRadius(18.dp.toPx())
                if (state == ZKMark.right) drawRoundRect(colorHex(0xc8eec0), cornerRadius = cr)
                else drawRoundRect(Brush.verticalGradient(listOf(colorHex(0xe9c98e), colorHex(0xc99a5a))), cornerRadius = cr)
                drawRoundRect(colorHex(if (state == ZKMark.right) Lu.mint else if (state == ZKMark.wrong) Lu.coral else 0x8a5a2e),
                    cornerRadius = cr, style = Stroke((if (state == ZKMark.plain) 3 else 4).dp.toPx()))
            }
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        LuText(item.emoji, sysFont(if (big) 66f else 46f))
        if (words) LuText(item.label, luFont(13f, Heavy), colorHex(0x3a2410), maxLines = 1, minimumScaleFactor = 0.8f)
    }
}

/** Chain: the links with a ❓ gap (the drop zone), then the choices. */
@Composable
private fun ColumnScope.ChainStage(model: ZooModel) {
    val r = model.round
    val filled = model.outcome == ZooModel.Outcome.yum || model.revealing
    val right = r.tray.firstOrNull { it.id == r.answerItem }
    Spacer(Modifier.weight(1f))
    Box(Modifier.fillMaxWidth().luPanel(22.dp).padding(vertical = 18.dp, horizontal = 8.dp), contentAlignment = Alignment.Center) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            r.chain.forEachIndexed { i, o ->
                if (i > 0) Symbol("arrow.right", 18f, colorHex(Lu.gold), weight = FontWeight.Black)
                if (i == r.gap) {
                    ChainCard(if (filled) (right?.emoji ?: "❓") else "❓", if (filled) (right?.label ?: "") else "?",
                        if (filled) (if (model.outcome == ZooModel.Outcome.yum) Lu.mint else Lu.gold) else Lu.coral, !filled, r.chain.size,
                        Modifier.answerMark(if (filled) AnswerVerdict.right else null, 24.dp).vesDropZone(0, model.space))
                } else {
                    ChainCard(o.emoji, o.name, Lu.line, false, r.chain.size)
                }
            }
        }
        VesBurst(model.cheers, listOf("✨", "⭐️", "🌿"), Modifier.matchParentSize(), radius = 110f)
    }
    Spacer(Modifier.height(14.dp))
    Box(Modifier.align(Alignment.CenterHorizontally)) { ArrowKey() }
    Spacer(Modifier.weight(1f))
    Spacer(Modifier.height(14.dp))
    Tray(model, r.tray, big = false)
}

@Composable
private fun ArrowKey() {
    Row(
        Modifier
            .drawBehind { drawRoundRect(Color.Black.opacity(0.35f), cornerRadius = CornerRadius(size.height / 2)) }
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Symbol("arrow.right", 15f, colorHex(Lu.gold), weight = FontWeight.Black)
        LuText("means \"is eaten by\"", luFont(15f, FontWeight.Bold), colorHex(Lu.inkDim))
    }
}

/** Web: a little food web with arrows; pick the one the arrows point to (or from). */
@Composable
private fun ColumnScope.WebStage(model: ZooModel) {
    val r = model.round
    val wi = r.web
    val q = r.webAsk
    if (wi != null && q != null) {
        val lit = model.outcome == ZooModel.Outcome.yum || model.revealing
        // At most 440 tall, so a taller screen doesn't stretch the web out of shape.
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
            Box(Modifier.fillMaxWidth().heightIn(max = 440.dp).fillMaxHeight().luPanel(22.dp).vesDropZone(0, model.space)) {
                FoodWebView(webs[wi], q.subject, q.answer, q.eats, lit, r.tray.firstOrNull { it.id == model.wrongItem }?.label)
                VesBurst(model.cheers, listOf("✨", "⭐️", "🌿"), Modifier.matchParentSize(), radius = 110f)
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    Box(Modifier.align(Alignment.CenterHorizontally)) { ArrowKey() }
    Spacer(Modifier.height(12.dp))
    Tray(model, r.tray, big = false)
}

/** What if…? The chain with one link crossed out; two answers: more or fewer. */
@Composable
private fun ColumnScope.RippleStage(model: ZooModel) {
    val r = model.round
    val lit = model.outcome == ZooModel.Outcome.yum || model.revealing
    val more = r.tray.firstOrNull { it.id == r.answerItem }?.label?.startsWith("More") ?: true
    Spacer(Modifier.weight(1f))
    Box(Modifier.fillMaxWidth().luPanel(22.dp).vesDropZone(0, model.space).padding(vertical = 18.dp, horizontal = 8.dp), contentAlignment = Alignment.Center) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            r.ripple.forEachIndexed { i, o ->
                if (i > 0) Symbol("arrow.right", 18f, colorHex(Lu.gold), weight = FontWeight.Black)
                val sc by animateFloatAsState(if (i == r.asked && lit) (if (more) 1.12f else 0.88f) else 1f, swiftSpring(0.4, 0.5), label = "ripple")
                Box(Modifier.graphicsLayer { scaleX = sc; scaleY = sc }, contentAlignment = Alignment.Center) {
                    ChainCard(o.emoji, o.many, if (i == r.asked) Lu.gold else Lu.line, false, r.ripple.size,
                        Modifier.graphicsLayer { alpha = if (i == r.vanished) 0.35f else 1f })
                    if (i == r.vanished) Symbol("xmark", 54f, colorHex(Lu.coral), weight = FontWeight.Black)
                    Appear(i == r.asked && lit, Modifier.align(Alignment.TopEnd).offset(8.dp, (-12).dp),
                        enter = LudusMotion.enter(fadeIn(swiftSpring(0.4, 0.5)) + scaleIn(swiftSpring(0.4, 0.5), 0f)), exit = fadeOut()) {
                        LuText(if (more) "⬆️" else "⬇️", sysFont(26f))
                    }
                }
            }
        }
        VesBurst(model.cheers, listOf("✨", "⭐️", "🌿"), Modifier.matchParentSize(), radius = 110f)
    }
    Spacer(Modifier.height(14.dp))
    Box(Modifier.align(Alignment.CenterHorizontally)) { ArrowKey() }
    Spacer(Modifier.weight(1f))
    Spacer(Modifier.height(14.dp))
    Tray(model, r.tray, big = true)
}

/** Roles: one thing to sort (dragged) and three pens (drop zones, also tappable). */
@Composable
private fun ColumnScope.PenStage(model: ZooModel) {
    val r = model.round
    val item = r.tray.first()
    val placed = model.outcome == ZooModel.Outcome.yum
    // VesShake(amount: 10, shakes: 3) animated linearly over 0.5 s on a wrong pen.
    val beats = rememberVesBeats(if (model.outcome == ZooModel.Outcome.yuck) model.beat else 0, 0.5)
    Spacer(Modifier.weight(1f))
    Box(Modifier.fillMaxWidth().zIndex(2f), contentAlignment = Alignment.Center) {
        VesDragToken(
            model.space,
            Modifier.vesShake(10f, 3f) { beats.value }.graphicsLayer { alpha = if (placed) 0.2f else 1f }.testTag("zoo.item.${item.id}"),
            enabled = model.outcome == ZooModel.Outcome.none,
            label = item.label,
            onRelease = { p -> model.release(item.id, p) },
            onLift = { Sfx.play(SfxKind.tick, 0.6f) },
        ) {
            Column(
                Modifier.size(176.dp).drawBehind {
                    val c = center
                    val rr = size.minDimension / 2
                    drawCircle(Brush.radialGradient(0f to colorHex(0xf3dc9a), (10f * density / (90f * density)) to colorHex(0xf3dc9a), 1f to colorHex(0xd9b464),
                        center = c, radius = 90 * density), rr, c)
                    drawCircle(colorHex(0x9c7b33), rr, c,
                        style = Stroke(4 * density, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3 * density, 3 * density))))
                },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
            ) {
                LuText(item.emoji, sysFont(92f))
                LuText(item.label, luFont(18f, Heavy), colorHex(0x3a2410))
            }
        }
        Box(Modifier.offset(110.dp, (-80).dp)) { ZooBubble(model) }
    }
    Spacer(Modifier.height(14.dp))
    LuText("Drag it to the right pen", luFont(15f, FontWeight.Bold), colorHex(Lu.inkDim),
        Modifier.align(Alignment.CenterHorizontally).graphicsLayer { alpha = model.penHint.toFloat() })
    Spacer(Modifier.weight(1f))
    Spacer(Modifier.height(14.dp))
    Box(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (z in r.zones) {
                val isAnswer = z.id == r.answerZone
                val st = if ((placed || model.revealing) && isAnswer) ZKMark.right else (if (model.wrongZone == z.id) ZKMark.wrong else ZKMark.plain)
                PenView(z, r.zones.size, st, if ((placed || model.revealing) && isAnswer) item.emoji else null,
                    Modifier.weight(1f)
                        .answerMark(if ((placed || model.revealing) && isAnswer) AnswerVerdict.right else (if (model.wrongZone == z.id) AnswerVerdict.wrong else null), 28.dp)
                        .vesDropZone(z.id, model.space)
                        .tap("${z.title}. ${z.sub}") { model.drop(item.id, z.id) }
                        .testTag("zoo.pen.${z.id}"))
            }
        }
        VesBurst(model.cheers, listOf("✨", "⭐️", "💛"), Modifier.matchParentSize(), radius = 120f)
    }
}

/** A small food web: nodes at their places, an arrow from each food to whatever eats it. After an
 *  answer the arrow that answers the question glows. */
@Composable
private fun FoodWebView(web: FoodWeb, subject: Int, answer: Int, eats: Boolean, lit: Boolean, wrongName: String?) {
    BoxWithConstraints(Modifier.fillMaxSize().padding(6.dp)) {
        val w = maxWidth.value
        val h = maxHeight.value
        val pad = 34f
        fun pt(n: WNode) = Offset(pad + (w - 2 * pad) * n.x, pad + (h - 2 * pad) * n.y)
        val key = if (eats) answer to subject else subject to answer
        PtCanvas(Modifier.fillMaxSize()) {
            for (e in web.edges) {
                val a = pt(web.nodes[e.first])
                val b = pt(web.nodes[e.second])
                val hot = lit && e.first == key.first && e.second == key.second
                drawPath(webArrow(a, b, 30f), colorHex(if (hot) Lu.mint else Lu.gold).opacity(if (hot) 1f else 0.85f),
                    style = Stroke(if (hot) 5f else 3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        web.nodes.forEachIndexed { i, n ->
            val isSubject = i == subject
            val isAnswer = lit && i == answer
            val isWrong = n.name == wrongName
            val sc by animateFloatAsState(if (isAnswer) 1.12f else 1f, swiftSpring(0.35, 0.55), label = "node")
            val p = pt(n)
            Column(
                Modifier.position(p.x, p.y).size(70.dp, 60.dp)   // room for "pondweed" without crowding the edges
                    .graphicsLayer { scaleX = sc; scaleY = sc }
                    .answerMark(if (isAnswer) AnswerVerdict.right else (if (isWrong) AnswerVerdict.wrong else null), 22.dp)
                    .drawBehind {
                        val cr = CornerRadius(12.dp.toPx())
                        drawRoundRect(colorHex(Lu.panel), cornerRadius = cr)
                        drawRoundRect(colorHex(if (isAnswer) Lu.mint else if (isWrong) Lu.coral else if (isSubject) Lu.gold else Lu.line),
                            cornerRadius = cr, style = Stroke((if (isSubject || isAnswer || isWrong) 3.5f else 1.5f) * density))
                    }
                    .semantics { contentDescription = n.name },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                LuText(n.emoji, sysFont(34f))
                LuText(n.name, luFont(13f, Heavy), colorHex(Lu.ink), Modifier.width(64.dp), maxLines = 1, minimumScaleFactor = 0.75f, align = TextAlign.Center)
            }
        }
    }
}

/** A straight arrow from `from` to `to`, both ends pulled in by `inset`. */
private fun webArrow(from: Offset, to: Offset, inset: Float): Path {
    val dx = to.x - from.x
    val dy = to.y - from.y
    val len = max(1f, hypot(dx, dy))
    val ux = dx / len
    val uy = dy / len
    val a = Offset(from.x + ux * inset, from.y + uy * inset)
    val b = Offset(to.x - ux * (inset + 2), to.y - uy * (inset + 2))
    val h = 11f
    return Path().apply {
        moveTo(a.x, a.y); lineTo(b.x, b.y)
        moveTo(b.x - ux * h - uy * h * 0.6f, b.y - uy * h + ux * h * 0.6f)
        lineTo(b.x, b.y)
        lineTo(b.x - ux * h + uy * h * 0.6f, b.y - uy * h - ux * h * 0.6f)
    }
}

/** The wrong food, spat out: it pops from the mouth and tumbles off to the side, then fades. */
@Composable
private fun SpatFood(emoji: String, modifier: Modifier) {
    val out = remember { Animatable(0f) }
    val still = remember { LudusMotion.reduced }   // Reduce Motion: it just fades where it was spat
    LaunchedEffect(Unit) { out.animateTo(1f, easeOut(1.1)) }
    LuText(emoji, sysFont(50f), modifier = modifier.graphicsLayer {
        val o = out.value
        rotationZ = if (still) 0f else -260f * o
        translationX = (if (still) -30f else -30f - 100f * o) * density
        translationY = (if (still) 0f else 70f * o) * density
        alpha = 1f - o
    })
}

/** The hungry animal: munches (bounces) when fed right, shakes its head when not. The anteater
 *  (no emoji) is drawn. */
@Composable
private fun AnimalActor(emoji: String, outcome: ZooModel.Outcome, beat: Int, size: Float, modifier: Modifier) {
    val shake = remember { Animatable(0f) }
    val munch = remember { Animatable(1f) }
    val first = remember { intArrayOf(beat) }
    val oc by rememberUpdatedState(outcome)
    LaunchedEffect(beat) {
        if (beat == first[0]) return@LaunchedEffect
        first[0] = Int.MIN_VALUE
        if (oc == ZooModel.Outcome.yuck) {
            shake.animateTo(shake.value.let { kotlin.math.floor(it) } + 1f, linear(0.55))
        } else if (!LudusMotion.reduced) {   // Reduce Motion: no munching bounce
            // three quick munches
            for (i in 0 until 3) {
                launch {
                    delay((i * 220).toLong())
                    munch.animateTo(1.14f, swiftSpring(0.12, 0.5))
                }
                launch {
                    delay((i * 220 + 110).toLong())
                    munch.animateTo(1f, swiftSpring(0.12, 0.5))
                }
            }
        }
    }
    val mod = modifier
        .vesShake(12f, 3f) { shake.value }
        .graphicsLayer { scaleX = munch.value; scaleY = munch.value; transformOrigin = TransformOrigin(0.5f, 1f) }
    if (emoji.isEmpty()) {
        PtCanvas(mod.size((size * 1.35f).dp, size.dp)) { sz -> drawAnteater(sz) }
    } else {
        LuText(emoji, sysFont(size), modifier = mod)
    }
}

/** A giant anteater, side on, facing left. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawAnteater(sz: Size) {
    val w = sz.width
    val h = sz.height
    fun p(x: Float, y: Float) = Offset(x * w, y * h)
    val coat = colorHex(0x8c8073)
    val dark = colorHex(0x3a332c)
    val leg = colorHex(0x5a5048)
    // bushy tail (behind)
    val tail = Path().apply {
        moveTo(0.78f * w, 0.42f * h)
        quadraticTo(0.97f * w, 0.42f * h, 0.99f * w, 0.2f * h)
        quadraticTo(1.05f * w, 0.62f * h, 0.9f * w, 0.78f * h)
        quadraticTo(0.8f * w, 0.72f * h, 0.74f * w, 0.62f * h)
        close()
    }
    drawPath(tail, colorHex(0x6e655b))
    for (i in 0 until 6) {
        val y = 0.3f + i * 0.08f
        drawLine(dark.opacity(0.35f), p(0.86f, y), p(0.97f, y + 0.05f), 1.5f)
    }
    // legs
    for (x in listOf(0.34f, 0.42f, 0.66f, 0.74f)) drawRoundRect(leg, Offset(x * w, 0.6f * h), Size(0.07f * w, 0.3f * h), CornerRadius(6f))
    // front feet: pale with claws
    for (x in listOf(0.34f, 0.42f)) drawOval(colorHex(0xd8d0c2), Offset((x - 0.01f) * w, 0.86f * h), Size(0.1f * w, 0.07f * h))
    // body
    drawOval(coat, Offset(0.26f * w, 0.3f * h), Size(0.56f * w, 0.4f * h))
    // the stripe: black band edged white, from the chest up over the shoulder
    val stripe = Path().apply { moveTo(0.3f * w, 0.62f * h); quadraticTo(0.46f * w, 0.4f * h, 0.66f * w, 0.34f * h) }
    drawPath(stripe, colorHex(0xf0ebe0), style = Stroke(0.1f * h, cap = StrokeCap.Round))
    drawPath(stripe, colorHex(0x1e1a16), style = Stroke(0.06f * h, cap = StrokeCap.Round))
    // head + long snout
    val head = Path().apply {
        moveTo(0.32f * w, 0.36f * h)
        quadraticTo(0.14f * w, 0.38f * h, 0.02f * w, 0.5f * h)
        lineTo(0.02f * w, 0.54f * h)
        quadraticTo(0.18f * w, 0.6f * h, 0.34f * w, 0.56f * h)
        close()
    }
    drawPath(head, coat)
    drawOval(dark, Offset(0.005f * w, 0.49f * h), Size(0.03f * w, 0.05f * h))
    // ear + eye
    drawOval(dark, Offset(0.27f * w, 0.32f * h), Size(0.04f * w, 0.06f * h))
    drawOval(Color.Black, Offset(0.205f * w, 0.42f * h), Size(0.03f * w, 0.04f * h))
    // tongue flick
    val tongue = Path().apply { moveTo(0.02f * w, 0.53f * h); quadraticTo(-0.03f * w, 0.56f * h, -0.02f * w, 0.66f * h) }
    drawPath(tongue, colorHex(0xd2557a), style = Stroke(2.5f))
}

@Composable
private fun ChainCard(emoji: String, name: String, hex: Int, dashed: Boolean, count: Int, modifier: Modifier = Modifier) {
    val w = if (count >= 4) 70f else 92f
    Column(
        modifier
            .size(w.dp, (w + 16).dp)
            .drawBehind {
                val cr = CornerRadius(14.dp.toPx())
                drawRoundRect(colorHex(Lu.panel), cornerRadius = cr)
                val lw = (if (dashed) 3 else 2).dp.toPx()
                drawRoundRect(colorHex(hex), cornerRadius = cr, style = Stroke(lw,
                    pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx())) else null))
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        LuText(emoji, sysFont(if (count >= 4) 38f else 48f))
        LuText(name, luFont(13f, Heavy), colorHex(Lu.ink), maxLines = 2, minimumScaleFactor = 0.75f, align = TextAlign.Center)
    }
}

@Composable
private fun PenView(zone: ZKZone, count: Int, state: ZKMark, resident: String?, modifier: Modifier) {
    Box(modifier) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 170.dp)
                .drawBehind {
                    val cr = CornerRadius(20.dp.toPx())
                    drawRoundRect(colorHex(if (state == ZKMark.right) 0x3f7a45 else if (state == ZKMark.wrong) 0x8a3a2a else 0x6e4a2a).opacity(0.92f), cornerRadius = cr)
                    drawRoundRect(colorHex(if (state == ZKMark.right) Lu.mint else if (state == ZKMark.wrong) Lu.coral else Lu.goldLine),
                        cornerRadius = cr, style = Stroke((if (state == ZKMark.plain) 2 else 4).dp.toPx()))
                }
                .padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        ) {
            LuText(zone.emoji, sysFont(34f))
            LuText(zone.title, luFont(if (count >= 3) 13f else 16f), colorHex(Lu.ink), maxLines = 1, minimumScaleFactor = 0.8f)
            LuText(zone.sub, luFont(13f, FontWeight.Bold), colorHex(Lu.inkDim), maxLines = 2, minimumScaleFactor = 0.7f, align = TextAlign.Center)
            Box(Modifier.height(44.dp), contentAlignment = Alignment.Center) {
                Appear(resident != null, enter = LudusMotion.enter(fadeIn() + scaleIn(initialScale = 0f)), exit = fadeOut()) {
                    LuText(resident ?: "", sysFont(40f))
                }
            }
        }
        // a picket fence along the top: it's a pen
        PtCanvas(Modifier.matchParentSize()) { sz ->
            val top = -12f
            val slot = sz.width / 6
            drawRect(colorHex(0x9a6a3a), Offset(0f, top + 11 + 3 - 2), Size(sz.width, 4f))
            for (i in 0 until 6) {
                val x = slot * i + slot / 2 - 4
                val p = Path().apply {
                    moveTo(x, top + 22); lineTo(x, top + 4); lineTo(x + 4, top); lineTo(x + 8, top + 4); lineTo(x + 8, top + 22); close()
                }
                drawPath(p, colorHex(0xc9965a))
            }
        }
    }
}

/** The Emperor's menagerie at breakfast time. */
@Composable
private fun Menagerie(paused: Boolean) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth.value
        val h = maxHeight.value
        val measurer = rememberTextMeasurer()
        PtCanvas(Modifier.fillMaxSize()) { sz ->
            drawRect(Brush.verticalGradient(listOf(colorHex(0xf7b878), colorHex(0xfbe0b0), colorHex(0xcfe8d0)), 0f, h / 2), Offset.Zero, sz)
            val sun = Offset(w * 0.2f, h * 0.16f)
            drawCircle(Brush.radialGradient(0f to colorHex(0xffe08a), (43f / 47f) to colorHex(0xffe08a), 1f to colorHex(0xffe08a).opacity(0f), center = sun, radius = 47f), 47f, sun)
        }
        VesMountain(Modifier.position(w * 0.6f, h * 0.2f).size((w * 0.8f).dp, (h * 0.16f).dp), smoke = true, tint = 0x8a6f7c, paused = paused)
        PtCanvas(Modifier.fillMaxSize()) {
            for (i in 0 until 6) {
                val ch = 60f + (i % 3) * 10
                val cx = w * (0.06f + i * 0.18f)
                val cy = h * 0.27f - (i % 3) * 5
                drawRoundRect(colorHex(0x40663a), Offset(cx - 8, cy - ch / 2), Size(16f, ch), CornerRadius(8f))
            }
            drawRect(Brush.verticalGradient(listOf(colorHex(0x9cc46e), colorHex(0x6f9e4c)), h * 0.3f, h * 1.02f), Offset(0f, h * 0.3f), Size(w, h * 0.72f))
            // stone wall along the back of the meadow
            drawRect(colorHex(0xcdbb98), Offset(0f, h * 0.305f - 8), Size(w, 16f))
            drawRect(colorHex(0x9c8a6a), Offset(0f, h * 0.315f - 1), Size(w, 2f))
            // grass tufts
            for (i in 0 until 14) {
                drawTextPt(measurer, "🌱", sysFont(14f), Offset(w * ((i * 37) % 100) / 100f, h * (0.36f + ((i * 53) % 60) / 100f)), alpha = 0.45f)
            }
            // fence at the bottom
            val fy = h * 0.965f
            drawRect(colorHex(0x8a5a2e), Offset(0f, fy - 15), Size(w, 7f))
            drawRect(colorHex(0x8a5a2e), Offset(0f, fy + 2), Size(w, 7f))
            val gap = w / 7
            val total = 7 * 8f + 6 * gap
            for (i in 0 until 7) drawRect(colorHex(0x6e4220), Offset(w / 2 - total / 2 + i * (8 + gap), h * 0.96f - 23), Size(8f, 46f))
        }
    }
}

/** `AnimatedVisibility` without a Row/Column scope (inside a scoped composable a Box child would
 *  otherwise pick the scope's overload). */
@Composable
private fun Appear(visible: Boolean, modifier: Modifier = Modifier, enter: androidx.compose.animation.EnterTransition = fadeIn(),
                   exit: androidx.compose.animation.ExitTransition = fadeOut(), content: @Composable () -> Unit) {
    AnimatedVisibility(visible, modifier, enter, exit) { content() }
}
