package com.timpsonlyceum.ludus.games.library

// MARK: - Rana's Editor — content, rules and a small grammar (no UI here)  — WordBridgeContent.swift
//
// Every sentence is a list of stones: words, commas and end marks, each its own stone. An item lists
// EVERY order it accepts; the bank holds the stones of all of them plus traps (The/the, Rome/rome,
// their/there/they're, its/it's, dogs/dog's…). Punctuation follows the school's Harvey deck.
//
// LUDUS_SELFCHECK parses every accepted order with the little grammar below, lints its capitals and
// commas, proves every trap stone wrong where it could go, and searches (an Earley parser pruning dead
// prefixes) for EVERY sentence the bank can make.

enum class WBKind { hear, picture, capitals, commas, apostrophes, fix, idiom, join }

/** When each kind fades in (GameKit `tier`); older kinds stay as review. */
val wbKindStarts: List<Double> = listOf(1.0, 2.5, 3.3, 4.6, 5.8, 7.0, 8.0, 9.0)

val wbMarks: Set<String> = setOf(".", "?", "!")

data class WBItem(
    val kind: WBKind,
    var orders: List<List<String>>,
    var pile: List<String> = emptyList(),
    var traps: List<String> = emptyList(),
    var pic: String = "",
    var cue: String = "",
    var title: String = "",
    var rule: String = "",
    var reject: List<String> = emptyList(),
    var meaningTraps: Set<String> = emptySet(),
    var fixedOrder: Boolean = false,
    var shown: List<String> = emptyList(),
    var fixes: Map<Int, String> = emptyMap(),
) {
    val id: String get() = (orders.firstOrNull() ?: shown).joinToString(" ") + "#${kind.ordinal}"
}

/** "The big dog is brown . | The brown dog is big ." → orders. "[a_cat|a_dog|a_bird]" expands to
 *  every order of that series: "a cat , a dog , and a bird". */
fun wbOrders(s: String): List<List<String>> {
    val out = ArrayList<List<String>>()
    for (alt in s.split(" | ")) {
        var partial: List<List<String>> = listOf(emptyList())
        for (tok in alt.split(" ").filter { it.isNotEmpty() }) {
            if (tok.startsWith("[")) {
                val parts = tok.drop(1).dropLast(1).split("|").filter { it.isNotEmpty() }.map { it.split("_").filter { x -> x.isNotEmpty() } }
                val series = ArrayList<List<String>>()
                for (p in wbPermutations(parts.indices.toList())) {
                    val w = ArrayList<String>()
                    p.forEachIndexed { k, i ->
                        if (k > 0) w.add(",")
                        if (k == p.size - 1) w.add("and")
                        w.addAll(parts[i])
                    }
                    series.add(w)
                }
                partial = partial.flatMap { a -> series.map { a + it } }
            } else partial = partial.map { it + tok }
        }
        out.addAll(partial)
    }
    return out
}

fun <T> wbPermutations(a: List<T>): List<List<T>> {
    if (a.size <= 1) return listOf(a)
    val out = ArrayList<List<T>>()
    for (i in a.indices) {
        val rest = a.toMutableList()
        val x = rest.removeAt(i)
        out.addAll(wbPermutations(rest).map { listOf(x) + it })
    }
    return out
}

private fun toks(s: String): List<String> = s.split(" ").filter { it.isNotEmpty() }

// MARK: Builders

private fun hear(s: String, pic: String) = WBItem(WBKind.hear, wbOrders(s), pic = pic)

private fun build(kind: WBKind, s: String, pic: String, cue: String = "", traps: List<String> = emptyList(),
                  marks: String? = null, rule: String = "", meaning: List<String> = emptyList(), reject: List<String> = emptyList()): WBItem {
    val it = WBItem(kind, wbOrders(s), traps = traps, pic = pic, cue = cue, rule = rule, reject = reject, meaningTraps = meaning.toSet())
    it.traps = if (marks != null) it.traps + marks.map { c -> c.toString() } else it.traps + wbDefaultMarks(kind, it.orders)
    return it
}

private fun wbDefaultMarks(kind: WBKind, orders: List<List<String>>): List<String> {
    val used = orders.mapNotNull { it.lastOrNull() }.toSet()
    if (kind == WBKind.picture) return listOf(".", "?")
    if (used == setOf(".")) return listOf(".", "?")
    if (used == setOf("?")) return listOf("?", ".", "!")
    return listOf(".", "?", "!")
}

/** "{Rome>rome}" = the right stone Rome, shown wrongly as rome. */
private fun fix(s: String, extras: List<String>, rule: String, meaning: List<String> = emptyList()): WBItem {
    val right = ArrayList<String>()
    val shown = ArrayList<String>()
    val fixes = HashMap<Int, String>()
    for (t in toks(s)) {
        if (t.startsWith("{")) {
            val p = t.drop(1).dropLast(1).split(">")
            fixes[right.size] = p[0]; right.add(p[0]); shown.add(p[1])
        } else { right.add(t); shown.add(t) }
    }
    val it = WBItem(WBKind.fix, listOf(right), traps = extras, rule = rule, meaningTraps = meaning.toSet())
    it.shown = shown; it.fixes = fixes
    it.pile = fixes.keys.sorted().map { fixes[it]!! } + extras
    return it
}

/** Both directions of one saying. */
private fun idiom(saying: String, trap: String, meaning: String, mtrap: String, pic: String, reject: List<String> = emptyList()): List<WBItem> {
    val s = toks(saying).dropLast(1).joinToString(" ") + (toks(saying).lastOrNull() ?: "")
    val m = toks(meaning).dropLast(1).joinToString(" ") + (toks(meaning).lastOrNull() ?: "")
    val a = WBItem(WBKind.idiom, wbOrders(saying), traps = listOf(trap), pic = pic, cue = "It means: $m", title = "BUILD THE SAYING",
        rule = "*$s* means: $m", meaningTraps = setOf(trap))
    a.fixedOrder = true
    val b = WBItem(WBKind.idiom, wbOrders(meaning), traps = listOf(mtrap), pic = pic, cue = s, title = "WHAT DOES IT MEAN?",
        rule = "*$s* means: $m", reject = reject, meaningTraps = setOf(mtrap))
    return listOf(a, b)
}

private fun join(a: String, b: String, s: String, traps: List<String> = emptyList(), rule: String, meaning: List<String> = emptyList(),
                 reject: List<String> = emptyList()): WBItem =
    WBItem(WBKind.join, wbOrders(s), traps = traps + ".", cue = "$a  $b", rule = rule, reject = reject, meaningTraps = meaning.toSet())

// MARK: The items

private const val rCap = "A sentence begins with a capital letter."
private const val rName = "Names of people, places, and days begin with a capital."
private const val rList = "Use a comma between things in a list — even before *and*."
private const val rOpen = "Put a comma after an opening word or phrase."
private const val rCall = "Set off the name of the person you speak to with a comma."
private const val rJoin = "Two sentences joined by *and* or *but* get a comma before it."
private const val rBut = "*but* joins two things that don't match. " + rJoin

val wbItems: List<WBItem> by lazy {
    val P = WBKind.picture
    val C = WBKind.capitals
    val M = WBKind.commas
    val A = WBKind.apostrophes
    wbFinishAll(listOf(
        hear("The cat naps .", "🐱💤"), hear("The dog digs .", "🐶🕳️"), hear("A bird sings .", "🐦🎵"),
        hear("Fish can swim .", "🐟🌊"), hear("The baby cries .", "👶😭"), hear("I see you .", "👀"),
        hear("We like cake .", "🍰"), hear("Frogs eat flies .", "🐸🪰"), hear("Pigs love mud .", "🐷"),
        hear("The bus stops .", "🚌🛑"), hear("Bees make honey .", "🐝🍯"), hear("Mom hugs me .", "🤗"),
        hear("We won the cup !", "🏆🎉"), hear("The sun is hot .", "☀️🥵"), hear("The duck can swim .", "🦆"),
        hear("I love my cat .", "🐱❤️"), hear("The fox is red .", "🦊"), hear("Look at me !", "🤸"),

        build(P, "The big balloon is red . | The red balloon is big .", "🎈"),
        build(P, "The cat is on the mat .", "🐱🟫", reject = listOf("The mat is on the cat .")),
        build(P, "Can a fish climb a tree ?", "🐟🌳❓", reject = listOf("Can a tree climb a fish ?")),
        build(P, "Where is my hat ?", "🎩❓"),
        build(P, "Do you like apples ?", "🍎❓", reject = listOf("Do apples like you ?")),
        build(P, "The frog sits on a log .", "🐸🪵", reject = listOf("The log sits on a frog .")),
        build(P, "Is the water cold ?", "🏊🥶"),
        build(P, "My cat has soft fur . | My soft cat has fur .", "🐱"),
        build(P, "The owl sleeps all day .", "🦉😴☀️"),
        build(P, "Who ate the last cookie ?", "🍪❓"),
        build(P, "Tom and Ann swim . | Ann and Tom swim .", "🏊‍♂️🏊‍♀️"),
        build(P, "The cat and the dog sleep . | The dog and the cat sleep .", "🐱🐶💤"),
        build(P, "We play in the park .", "🛝"),
        build(P, "The moon is big and bright . | The moon is bright and big .", "🌕"),
        build(P, "The bird is in the nest .", "🐦🪺", reject = listOf("The nest is in the bird .")),

        build(C, "The dog runs to the park .", "🐕🌳", rule = rCap, reject = listOf("The park runs to the dog .")),
        build(C, "We went to Rome .", "🏛️", traps = listOf("rome"), rule = rName),
        build(C, "Ana lives in Rome .", "👧🏛️", traps = listOf("ana", "rome"), rule = rName, reject = listOf("Rome lives in Ana .")),
        build(C, "I like my red hat .", "🎩", traps = listOf("i"), rule = "*I* is always a capital."),
        build(C, "What a tall tree !", "🌳", rule = "Strong feeling ends with an *exclamation point* ( ! )"),
        build(C, "What a big cake !", "🎂", rule = "Strong feeling ends with an *exclamation point* ( ! )"),
        build(C, "How fast the horse runs !", "🐎💨", rule = "Strong feeling ends with an *exclamation point* ( ! )"),
        build(C, "Watch out for the bee !", "🐝⚠️", marks = "!?", rule = "A warning ends with an *exclamation point* ( ! )"),
        build(C, "Can we go to Rome on Monday ? | Can we go on Monday to Rome ?", "🏛️📅",
            traps = listOf("rome", "monday"), rule = rName, reject = listOf("Can we go on Rome to Monday ?", "Can we go to Monday on Rome ?")),
        build(C, "Is the baby asleep ?", "👶💤", rule = "A question ends with a *question mark* ( ? )"),
        build(C, "Leo plays in Rome .", "👦🏛️", traps = listOf("leo", "rome"), rule = rName, reject = listOf("Rome plays in Leo .")),
        build(C, "Where is the cat ?", "🐱❓", rule = "A question ends with a *question mark* ( ? )"),
        build(C, "Rome is big and old . | Rome is old and big .", "🏛️", traps = listOf("rome"), rule = rName),
        build(C, "How tall the giraffe is ! | How tall is the giraffe ?", "🦒",
            rule = "*How tall the giraffe is!* feels; *How tall is the giraffe?* asks."),

        build(M, "We need [eggs|milk|bread] .", "🥚🥛🍞", rule = rList),
        build(M, "I see [a_cat|a_dog|a_bird] .", "🐱🐶🐦", rule = rList),
        build(M, "We visited [Rome|Paris|London] .", "🏛️🗼🎡", traps = listOf("paris"), rule = rList),
        build(M, "Yes , I like cake .", "🍰", cue = "Do you like cake?", rule = rOpen),
        build(M, "Yes , I can swim .", "🏊", cue = "Can you swim?", rule = rOpen, reject = listOf("Yes , can I swim ?")),
        build(M, "First , wash your hands .", "🧼🙌", cue = "Before we eat…", marks = ".?", rule = rOpen),
        build(M, "After lunch , we played . | We played after lunch .", "🍽️⚽", rule = rOpen),
        build(M, "On Monday , we swim . | We swim on Monday .", "📅🏊", traps = listOf("monday"), rule = rOpen),
        build(M, "Mom , can we go to the park ? | Can we go to the park , Mom ?", "🛝", cue = "Ask Mom.",
            traps = listOf("mom"), rule = rCall, reject = listOf("Mom , we can go to the park .", "Mom , we can go to the park !")),
        build(M, "Wow , that cake is huge !", "🎂😮", marks = "!?", rule = rOpen,
            reject = listOf("Wow , is that cake huge ?", "Wow , is that huge cake ?", "Wow , that is huge cake !")),
        build(M, "Oh no , the milk spilled !", "🥛💦", marks = "!?", rule = rOpen),
        build(M, "When the bell rang , we ran outside . | We ran outside when the bell rang .", "🔔🏃",
            rule = "When the *when* part comes first, a comma follows it.",
            reject = listOf("When the bell ran , we rang outside .", "When the bell ran outside , we rang .", "When the bell rang outside , we ran .",
                "When we ran , the bell rang outside .", "When we ran outside , the bell rang .", "When we rang , the bell ran outside .",
                "When we rang outside , the bell ran .", "We ran when the bell rang outside .", "We rang outside when the bell ran .",
                "We rang when the bell ran outside .")),

        build(A, "The cat licked its paw .", "🐱🐾", traps = listOf("it's"), reject = listOf("The paw licked its cat .")),
        build(A, "The bird built its nest .", "🐦🪺", traps = listOf("it's"), reject = listOf("The nest built its bird .")),
        build(A, "It's raining again .", "🌧️", traps = listOf("Its")),
        build(A, "The dog's bone is big .", "🐶🦴", traps = listOf("dogs"), reject = listOf("The big bone is dogs .", "The bone is big dogs .", "The dog's big bone is dogs .", "The dog's bone is big dogs .")),
        build(A, "The dogs are wet .", "🐶🐶💦", traps = listOf("dog's"), reject = listOf("The dog's dogs are wet .")),
        build(A, "Their dog is big .", "👧👦🐕", cue = "Whose dog?", traps = listOf("There", "They're")),
        build(A, "There is a frog in the pond .", "🐸💧", traps = listOf("Their", "They're"),
            reject = listOf("There is a pond in the frog .", "There is the frog in a pond .", "There is the pond in a frog .")),
        build(A, "They're playing tag .", "🏃‍♀️🏃", traps = listOf("Their", "There")),
        build(A, "You're my best friend .", "🤝", traps = listOf("Your")),
        build(A, "Is that your coat ?", "🧥", traps = listOf("you're")),
        build(A, "I ate two apples .", "🍎🍎", traps = listOf("to")),
        build(A, "We went to the beach .", "🏖️", traps = listOf("two")),
        build(A, "Can I come too ?", "🙋", traps = listOf("to", "two"), marks = "?"),
        build(A, "We can't find the key .", "🔑❓", traps = listOf("cant")),
        build(A, "Who's at the door ?", "🚪✊", traps = listOf("Whose")),
        build(A, "Whose hat is this ?", "🎩❓", traps = listOf("Who's")),
        build(A, "We swam in the sea .", "🏊🌊", traps = listOf("see")),
        build(A, "The knight rode a white horse . | The white knight rode a horse .", "🛡️🐴", traps = listOf("night", "road"), meaning = listOf("night"),
            reject = listOf("The horse rode a white knight .", "The white horse rode a knight .")),
        build(A, "The bear ate the berries .", "🐻🫐", traps = listOf("bare"), reject = listOf("The berries ate the bear .")),

        fix("{The>the} dog ate {its>it's} bone .", extras = listOf("they're"), rule = ""),
        fix("My friends lost {their>there} kite .", extras = listOf("they're"), rule = ""),
        fix("{I>i} live in {Rome>rome} .", extras = listOf("Live"), rule = ""),
        fix("Where is my hat {?>.}", extras = listOf("!"), rule = "A question ends with a *question mark* ( ? )"),
        fix("{You're>Your} late for {your>you're} lesson .", extras = listOf("You"), rule = ""),
        fix("The {dog's>dogs} tail is long .", extras = listOf("Dog's"), rule = ""),
        fix("Can we go {to>too} the park {?>.}", extras = listOf("two", "!"), rule = ""),
        fix("{Who's>Whose} knocking at the door ?", extras = listOf("Who"), rule = ""),
        fix("We need eggs {,>.} milk , and bread .", extras = listOf("?"), rule = rList),
        fix("{After>after} lunch , we went {to>two} the lake .", extras = listOf("too"), rule = ""),
        fix("Mom {,>.} can we have {our>hour} lunch now ?", extras = listOf("?"), rule = rCall),
        fix("{It's>Its} time for {your>you're} bath .", extras = listOf("It"), rule = ""),
        fix("{What>what} a big {bear>bare} !", extras = listOf("?"), rule = ""),
        fix("We saw {Ana>ana} on {Sunday>sunday} .", extras = emptyList(), rule = rName),
    ) + idiom("It is raining cats and dogs .", trap = "frogs", meaning = "It is raining very hard .", mtrap = "softly", pic = "🌧️🐱🐶")
        + idiom("That test was a piece of cake .", trap = "pie", meaning = "That test was very easy .", mtrap = "hard", pic = "📝🍰")
        + idiom("She is as busy as a bee .", trap = "snail", meaning = "She is working very hard .", mtrap = "slowly", pic = "🐝👩‍🍳")
        + idiom("He was as quiet as a mouse .", trap = "lion", meaning = "He was very quiet .", mtrap = "loud", pic = "🐭🤫")
        + idiom("My uncle is a couch potato .", trap = "carrot", meaning = "My uncle sits around all day .", mtrap = "runs", pic = "🛋️🥔📺")
        + idiom("I am all ears .", trap = "eyes", meaning = "I am listening closely .", mtrap = "talking", pic = "👂👂")
        + idiom("She spilled the beans .", trap = "peas", meaning = "She told the secret .", mtrap = "kept", pic = "🫘🤭")
        + idiom("It cost an arm and a leg .", trap = "ear", meaning = "It cost a lot of money .", mtrap = "little", pic = "💰💸")
        + idiom("Kayla has a green thumb .", trap = "red", meaning = "Kayla is good at growing plants .", mtrap = "bad", pic = "👍🌱",
            reject = listOf("Kayla is at growing good plants ."))
        + idiom("I feel under the weather .", trap = "over", meaning = "I feel sick .", mtrap = "great", pic = "🤒🌧️")
        + idiom("We are in the same boat .", trap = "car", meaning = "We have the same problem .", mtrap = "different", pic = "🚣🚣‍♀️")
        + idiom("He hit the hay .", trap = "grass", meaning = "He went to bed .", mtrap = "school", pic = "🛌💤")
        + idiom("Hold your horses !", trap = "cows", meaning = "Wait a minute !", mtrap = "year", pic = "🐎✋")
        + listOf(
            join("It rained.", "We stayed inside.", "We stayed inside because it rained . | Because it rained , we stayed inside .",
                traps = listOf("but", "It"), rule = "*because* tells why.", meaning = listOf("but"),
                reject = listOf("It rained because we stayed inside .", "It rained inside because we stayed .", "We stayed because it rained inside .",
                    "Because it rained inside , we stayed .", "Because we stayed , it rained inside .", "Because we stayed inside , it rained .")),
            join("I was hungry.", "I ate an apple.", "I ate an apple because I was hungry . | Because I was hungry , I ate an apple .",
                traps = listOf("but"), rule = "*because* tells why.", meaning = listOf("but"),
                reject = listOf("I was hungry because I ate an apple .", "Because I ate an apple , I was hungry .")),
            join("The sun came out.", "The snow melted.", "The snow melted because the sun came out . | Because the sun came out , the snow melted . | Because the sun came out , snow melted .",
                traps = listOf("but"), rule = "*because* tells why.", meaning = listOf("but"),
                reject = listOf("The snow came because the sun melted out .", "The snow came out because the sun melted .", "The snow melted out because the sun came .",
                    "The sun came because the snow melted out .", "The sun came out because the snow melted .", "The sun melted because the snow came out .",
                    "The sun melted out because the snow came .", "Because the snow came , the sun melted out .", "Because the snow came out , the sun melted .",
                    "Because the snow melted , the sun came out .", "Because the snow melted out , the sun came .", "Because the sun came , the snow melted out .",
                    "Because the sun melted , the snow came out .", "Because the sun melted out , the snow came .",
                    "Because snow came , the sun melted out .", "Because snow came out , the sun melted .", "Because snow melted , the sun came out .",
                    "Because snow melted out , the sun came .", "Because the sun came , snow melted out .", "Because the sun melted , snow came out .",
                    "Because the sun melted out , snow came .")),
            join("It was cold.", "We went swimming.", "It was cold , but we went swimming . | We went swimming , but it was cold .",
                traps = listOf("because"), rule = rBut, meaning = listOf("because")),
            join("The box was heavy.", "Ben lifted it.", "The box was heavy , but Ben lifted it . | Ben lifted the box , but it was heavy .",
                traps = listOf("because"), rule = rBut, meaning = listOf("because"),
                reject = listOf("Ben lifted it , but the box was heavy .", "Ben was heavy , but it lifted the box .",
                    "Ben was heavy , but the box lifted it .", "The box lifted Ben , but it was heavy .", "The box lifted it , but Ben was heavy .",
                    "The box was heavy , but it lifted Ben .")),
            join("I like cats.", "My sister likes dogs.", "I like cats , but my sister likes dogs . | My sister likes dogs , but I like cats . | My sister likes dogs , but I like my cats .",
                traps = listOf("because"), rule = rBut, meaning = listOf("because"),
                reject = listOf("I like dogs , but my sister likes cats .", "My sister likes cats , but I like dogs .", "My sister likes cats , but I like my dogs .",
                    "My sister likes my cats , but I like dogs .", "My sister likes my dogs , but I like cats .")),
            join("We were tired.", "We kept walking.", "We were tired , but we kept walking . | We kept walking , but we were tired .",
                traps = listOf("because"), rule = rBut, meaning = listOf("because")),
            join("The dog barked.", "The cat ran away.", "The dog barked , and the cat ran away . | The cat ran away , and the dog barked .",
                rule = rJoin, reject = listOf("The cat barked , and the dog ran away .", "The cat barked away , and the dog ran .", "The cat ran , and the dog barked away .",
                    "The dog barked away , and the cat ran .", "The dog ran , and the cat barked away .", "The dog ran away , and the cat barked .")),
            join("Mia sang.", "Leo played the drum.", "Mia sang , and Leo played the drum . | Leo played the drum , and Mia sang .",
                rule = rJoin, reject = listOf("Leo played Mia , and the drum sang .", "Leo sang , and Mia played the drum .", "Leo sang , and the drum played Mia .",
                    "Mia played Leo , and the drum sang .", "Mia played the drum , and Leo sang .", "Mia sang , and the drum played Leo .")),
            join("The horse was old.", "The horse was lame.", "The horse was old and lame . | The horse was lame and old .",
                rule = "Say the same part once: *old and lame*."),
            join("I see a dog.", "I see a boy.", "I see a dog and a boy . | I see a boy and a dog .",
                rule = "Say the same part once: *a dog and a boy*."),
        ))
}

/** Fills each item's bank: every stone of every accepted order (most copies any order needs), plus
 *  the traps; from the capitals tier on, the first word's small-letter twin is a trap too. */
private fun wbFinishAll(items: List<WBItem>): List<WBItem> = items.map { it0 ->
    val it = it0.copy()
    if (it.kind == WBKind.fix) return@map it
    val need = HashMap<String, Int>()
    for (o in it.orders) {
        val c = HashMap<String, Int>()
        for (t in o) c[t] = (c[t] ?: 0) + 1
        for ((k, v) in c) need[k] = max(need[k] ?: 0, v)
    }
    val pile = ArrayList<String>()
    for (o in it.orders) for (t in o) if (pile.count { x -> x == t } < need[t]!!) pile.add(t)
    if (it.kind == WBKind.hear) pile.removeAll { x -> x in wbMarks }
    val extra = it.traps.toMutableList()
    for (m in wbMarks) if (need[m] != null) { val i = extra.indexOf(m); if (i >= 0 && it.kind != WBKind.join) extra.removeAt(i) }
    if (it.kind == WBKind.capitals || it.kind == WBKind.commas) {
        for (o in it.orders) {
            val f = o[0]
            val low = f.lowercase()
            if (f != low && f !in wbProper && low !in pile && low !in extra) extra.add(low)
        }
    }
    it.traps = extra
    it.pile = pile + extra
    it
}

private fun max(a: Int, b: Int) = if (a > b) a else b

/** Words that are always capitalized. */
val wbProper: Set<String> = setOf("I", "Rome", "Paris", "London", "Ana", "Tom", "Ann", "Leo", "Mia", "Ben", "Kayla", "Monday", "Sunday", "Mom")

// MARK: - Rules for a miss

val wbGloss: Map<String, String> = mapOf(
    "their" to "*their* = belonging to them", "there" to "*there* = in that place (or *there is*)",
    "they're" to "*they're* = they are", "your" to "*your* = belonging to you", "you're" to "*you're* = you are",
    "its" to "*its* = belonging to it", "it's" to "*it's* = it is", "to" to "*to* = toward (*to the park*)",
    "two" to "*two* = 2", "too" to "*too* = also", "whose" to "*whose* = belonging to whom?", "who's" to "*who's* = who is",
    "hear" to "*hear* = with your ears", "here" to "*here* = in this place", "see" to "*see* = with your eyes",
    "sea" to "*sea* = the ocean", "knight" to "*knight* = a soldier on horseback", "night" to "*night* = when it is dark",
    "rode" to "*rode* = went riding", "road" to "*road* = a street", "bear" to "*bear* = the animal",
    "bare" to "*bare* = with nothing on it", "dog's" to "*dog's* = belonging to the dog", "dogs" to "*dogs* = more than one dog",
    "can't" to "*can't* = cannot — the ' stands for the missing letters", "cant" to "*can't* needs its ' for the missing letter",
    "our" to "*our* = belonging to us", "hour" to "*hour* = sixty minutes",
)
val wbFamilies: List<List<String>> = listOf(listOf("their", "there", "they're"), listOf("your", "you're", "you"), listOf("its", "it's"), listOf("to", "two", "too"),
    listOf("whose", "who's", "who"), listOf("hear", "here"), listOf("see", "sea"), listOf("knight", "night"), listOf("rode", "road"),
    listOf("bear", "bare"), listOf("dog's", "dogs"), listOf("can't", "cant"), listOf("our", "hour"), listOf("i", "live"),
    listOf(",", ".", "?", "!"), listOf("and", "but", "because"))

fun wbFamily(a: String, b: String): Boolean {
    val x = a.lowercase()
    val y = b.lowercase()
    if (x == y) return true
    return wbFamilies.any { x in it && y in it }
}

/** The one-line rule for laying `wrong` where `right` belongs (at `pos` in the sentence). */
fun wbRule(wrong: String, right: String, pos: Int, item: WBItem): String {
    val mood = mapOf("." to "A telling sentence or a command ends with a *period* ( . )",
        "?" to "A question asks — it ends with a *question mark* ( ? )",
        "!" to "Strong feeling or a warning ends with an *exclamation point* ( ! )")
    if (right in wbMarks && wrong in wbMarks) return mood[right]!!
    if (right in wbMarks) return "The sentence is done. " + mood[right]!!
    if (right == ",") {
        if (item.kind == WBKind.join && item.rule.contains("because")) return "When the *because* part comes first, a comma follows it."
        return if (item.rule.isEmpty()) rList else item.rule
    }
    if ((wrong == "," || wrong in wbMarks) && right !in wbMarks) {
        return if (item.kind == WBKind.join) "It's ONE sentence now — no end mark in the middle." else "No mark here yet — a word comes next."
    }
    if (wrong.lowercase() == right.lowercase()) {
        if (pos == 0 && right != right.lowercase()) return rCap
        if (right in wbProper) return if (right == "I") "*I* is always a capital." else "*$right* is a name — names get capitals."
        return "Only the first word and names get capitals."
    }
    val g = wbGloss[right.lowercase()]
    if (g != null && wbFamily(wrong, right)) return g
    if (item.kind == WBKind.idiom) {
        val inIt = item.orders.any { wrong in it }
        if (item.fixedOrder) return if (inIt) "A saying keeps its exact words, in order." else "A saying keeps its exact words. *$wrong* isn't one of them."
        return if (inIt) "Rana needs a word that makes sense next." else "*$wrong* doesn't fit what the saying means."
    }
    if (item.rule.isNotEmpty() && wrong in item.traps) return item.rule
    if (item.kind == WBKind.fix) return "That word doesn't fit here."
    return "Rana needs a word that makes sense next."
}

/** "The dog ate *its* …" — the sentence with stones laid so far plus the fix, highlighted. */
fun wbSentence(stones: List<String>, mark: Int? = null): String {
    val out = StringBuilder()
    stones.forEachIndexed { i, t ->
        val piece = if (i == mark) "*$t*" else t
        if (i > 0 && !(t == "," || t in wbMarks)) out.append(" ")
        out.append(piece)
    }
    return out.toString()
}

// MARK: - A small grammar (for the self-check)

private val wbLexicon: Map<String, Set<String>> by lazy {
    val table = """
D: the a an my your their its our his her this that some
Num: two
Poss: dog's
P: we you she he they it this that
a3: she he it this that naps digs sings cries stops runs sits sleeps lives plays hugs has likes is was makes swims
ap: we you they swim sleep play eat love make like see need find hear feel have are were live
a1: swim sleep play eat love make like see need find hear feel have am was live
past: swam won spilled kept ate ran rang went played sang barked melted stayed came licked built rode lost lifted cost told hit saw visited
Po: me you it us them him her
Np: rome paris london ana tom ann leo mia ben kayla monday sunday mom
Person: ana tom ann leo mia ben kayla mom
N: frog mouse apple boy cat dog bird sun baby bus duck fox moon hat balloon mat fish tree log owl cookie park nest kite giraffe horse bee cake bell key door sea knight night bear coat friend beach paw bone pond tail drum test piece uncle potato thumb boat box sister lesson lake minute arm leg ear secret problem day lot cup game
Nb: friends fish frogs flies pigs bees apples cats dogs berries eggs hands hats horses beans peas plants cows ears eyes bath honey mud cake fur milk bread lunch tag money weather bed time hay grass school fun snow water
pl: friends fish frogs flies pigs bees apples cats dogs berries eggs hands hats horses beans peas plants cows ears eyes
ms: bath honey mud cake fur milk bread lunch tag money weather bed time hay grass school fun snow water
A: big red hot brown soft last tall fast huge bright old lame white wet best busy quiet cold heavy hungry tired green easy hard sick good same different asleep long late little great loud couch
Vi: swam won spilled kept live naps digs sings swim cries stops runs sits sleeps sleep play lives plays went played rang ran walking sang barked melted stayed feel came swims
Vw: rained
Vwg: raining
Vt: saw see like eat love make hugs ate has licked built need find hear rode lost lifted likes played cost spilled told kept hit have won visited
Vl: feel
Vbt: wait climb like find hear fly wash hold have wear let see
Vbi: swim go come look watch wait fly
Vg: playing knocking listening working growing walking swimming talking
Vgi: playing knocking listening working walking swimming talking
Be: is are was were am
Mod: can
Do: do
Neg: not
Av: too again outside inside closely softly hard fast slowly here there now
Prt: out away around
Deg: very
Pr: to in on at for of under after with from over
Pra: to in on at for under after with from over
Conj: and but so
Sub: because when
Intj: yes no wow oh first
Lit: where who whose what how all as oh no there day i
""".trim()
    val lex = HashMap<String, MutableSet<String>>()
    for (line in table.split("\n")) {
        val parts = line.split(":", limit = 2)
        val tag = parts[0].trim()
        for (w in parts[1].split(" ").filter { it.isNotEmpty() }) {
            if (tag == "past") lex.getOrPut(w) { HashSet() }.addAll(listOf("a3", "ap", "a1"))
            else lex.getOrPut(w) { HashSet() }.add(tag)
        }
    }
    lex
}

/** Rules: "#Tag" matches a word wearing that tag ("#Be&a3" both tags), "'word" the word itself.
 *  A line with `$` stands for three: one each for a3, ap and a1 (subject–verb agreement). */
private val wbRules: Map<String, List<List<String>>> by lazy {
    val text = """
Top = S '. | S '! | Q '? | Ex '! | Im '. | Im '! | In ', S '. | In ', S '! | In ', Q '? | In ', Im '. | In ', Im '! | Q ', #Person '? | S ', #Person '.
In = #Intj | 'oh 'no | #Person | PP | #Sub Cl
S = Cl | Cl ', #Conj Cl | Cl #Sub Cl
Cl = NSa3 VPa3 | NSap VPap | NSa1 VPa1 | 'there #Be NPx Advs | 'it #Vw Advs | 'it #Be&a3 #Vwg Advs | 'it #Be&a3 #Vwg NPo Advs
NSa3 = #P&a3 | NP3
NSap = #P&ap | NPp
NSa1 = 'i
NSany = NSa3 | NSap | NSa1
NPo = #Po | NPx
NPx = NP3 | NPp
NP3 = Det1 Nom3 | Det1 Nom3 PPn | NomB3 | NomB3 'for NPo | #Np
NPp = Det NomP | Det NomP PPn | NomBP | NPc 'and NPc | NPc ', NPc ', 'and NPc
NPc = Det1 Nom3 | Det NomP | NomB | #Np
PPn = 'of NPo | 'for NPo
Det = #D | #D #Poss | #Num
Det1 = #D | #D #Poss
Nom = Nom3 | NomP
Nom3 = Adjs #N | Adjs #Nb&ms
NomP = Adjs #Nb&pl
NomB = NomB3 | NomBP
NomB3 = Adjs #Nb&ms
NomBP = Adjs #Nb&pl
Adjs = | #A Adjs
VP§ = #Vi&§ Advs | #Vi&§ #Prt Advs | #Vi&§ #Vg Advs | #Vt&§ NPo Advs | #Be&§ Pred Advs | #Be&§ #Vgi Advs | #Be&§ #Vg NPo Advs | #Mod VPb | #Mod #Neg VPb | #Vl&§ AP
VPb = #Vbi Advs | #Vbi #Prt Advs | #Vbt NPo Advs | #Vbt NPo #Prt Advs
Pred = AP | NPx | PP | #Av | 'all #Nb
AP = #A | #A 'and #A | #Deg #A | 'as #A 'as NPx | #A PP
Advs = | Adv Advs
Adv = #Av | PPa | #Deg #Av | 'all 'day
PPa = #Pra NPo | #Pra #Vg NPo
PP = #Pr NPo | #Pr #Vg NPo
Q = #Mod NSany VPb | #Do NSany VPb | #Be&a3 NSa3 Pred | #Be&ap NSap Pred | 'where #Be&a3 NSa3 | 'where #Be&ap NSap | 'who VPa3 | 'whose Nom #Be NSany | 'how #A #Be&a3 NSa3 | 'how #A #Be&ap NSap
Ex = 'what #D Nom | 'how #A NSa3 #Be&a3 | 'how #A NSap #Be&ap | 'how #Av NSa3 #Vi&a3 | 'how #Av NSap #Vi&ap
Im = VPb | #Do #Neg VPb
""".trim()
    val r = HashMap<String, List<List<String>>>()
    for (line in text.split("\n")) {
        val copies = if (line.contains("§")) listOf("a3", "ap", "a1").map { line.replace("§", it) } else listOf(line)
        for (c in copies) {
            val p = c.split(" = ")
            r[p[0].trim()] = p[1].split("|").map { alt -> alt.split(" ").filter { it.isNotEmpty() } }
        }
    }
    r
}

/** Splits contractions for parsing: it's → it is. */
fun wbWords(stones: List<String>): List<String> = stones.flatMap { s -> val l = s.lowercase(); wbContractions[l] ?: listOf(l) }
private val wbContractions: Map<String, List<String>> = mapOf("it's" to listOf("it", "is"), "you're" to listOf("you", "are"), "they're" to listOf("they", "are"),
    "who's" to listOf("who", "is"), "can't" to listOf("can", "not"), "don't" to listOf("do", "not"))

private sealed class WBTerm { data class Word(val x: String) : WBTerm(); data class Tags(val need: List<String>) : WBTerm() }
private class WBCompiled {
    val alts = ArrayList<List<IntArray>>()
    val terms = ArrayList<WBTerm?>()
    var top = 0
}
private val wbCompiled: WBCompiled by lazy {
    val g = WBCompiled()
    val index = HashMap<String, Int>()
    fun id(name: String): Int {
        index[name]?.let { return it }
        val i = g.alts.size
        index[name] = i
        g.alts.add(emptyList())
        g.terms.add(when {
            name.startsWith("#") -> WBTerm.Tags(name.drop(1).split("&"))
            name.startsWith("'") -> WBTerm.Word(name.drop(1))
            else -> null
        })
        return i
    }
    for ((name, alts) in wbRules) {
        val me = id(name)
        val compiled = alts.map { a -> a.map { id(it) }.toIntArray() }
        g.alts[me] = compiled
    }
    g.top = id("Top")
    g
}

/** True if the grammar accepts the whole sentence (stones, end mark last). */
fun wbParses(stones: List<String>): Boolean {
    val w = wbWords(stones)
    val n = w.size
    if (n >= 31) return false
    val g = wbCompiled
    val tags = w.map { wbLexicon[it] ?: emptySet() }
    val memo = LongArray(g.alts.size * (n + 1))
    val done = BooleanArray(g.alts.size * (n + 1))
    fun ends(s: Int, i: Int): Long {
        val t = g.terms[s]
        if (t != null) {
            if (i >= n) return 0
            return when (t) {
                is WBTerm.Word -> if (w[i] == t.x) 1L shl (i + 1) else 0
                is WBTerm.Tags -> if (t.need.all { it in tags[i] }) 1L shl (i + 1) else 0
            }
        }
        val k = s * (n + 1) + i
        if (done[k]) return memo[k]
        done[k] = true
        var out = 0L
        for (alt in g.alts[s]) {
            var cur = 1L shl i
            for (sym in alt) {
                var next = 0L
                var c = cur
                var k2 = 0
                while (c != 0L) {
                    if (c and 1L != 0L) next = next or ends(sym, k2)
                    c = c ushr 1; k2 += 1
                }
                cur = next
                if (cur == 0L) break
            }
            out = out or cur
        }
        memo[k] = out
        return out
    }
    return ends(g.top, 0) and (1L shl n) != 0L
}

/** Capitals and punctuation, apart from the grammar. Null if fine, else what's wrong. */
fun wbLint(o: List<String>): String? {
    val first = o.firstOrNull() ?: return "empty"
    val last = o.last()
    if (last !in wbMarks) return "no end mark"
    if (o.dropLast(1).any { it in wbMarks }) return "end mark inside"
    if (first == "," || o[kotlin.math.max(0, o.size - 2)] == ",") return "stray comma"
    for (i in 1 until o.size) if (o[i] == "," && o[i - 1] == ",") return "double comma"
    val c = first.firstOrNull()
    if (c == null || !c.isUpperCase()) return "small first letter"
    o.forEachIndexed { i, t ->
        if (t.firstOrNull()?.isLetter() == true) {
            val proper = wbProper.firstOrNull { it.lowercase() == t.lowercase() }
            if (proper != null && t != proper) return "$t should be $proper"
            if (i > 0 && proper == null && t != t.lowercase()) return "capital inside: $t"
            if (i == 0 && t.length > 1 && t.drop(1) != t.drop(1).lowercase() && proper == null) return "shouting: $t"
        }
    }
    return null
}

fun wbGood(o: List<String>): Boolean = wbLint(o) == null && wbParses(o)

// MARK: - Every sentence the bank can make (Earley parser with prefix pruning)

private class WBEarley {
    class Rule(val lhs: Int, val rhs: IntArray)
    data class Item(val rule: Int, val dot: Int, val origin: Int)
    val rules = ArrayList<Rule>()
    val byLhs: Array<ArrayList<Int>>
    val nullable = HashSet<Int>()
    val g = wbCompiled

    init {
        byLhs = Array(g.alts.size) { ArrayList() }
        g.alts.forEachIndexed { s, alts ->
            if (g.terms[s] == null) for (a in alts) { byLhs[s].add(rules.size); rules.add(Rule(s, a)) }
        }
        var changed = true
        while (changed) {
            changed = false
            for (r in rules) if (r.lhs !in nullable && r.rhs.all { it in nullable }) { nullable.add(r.lhs); changed = true }
        }
    }

    fun matches(s: Int, w: String): Boolean = when (val t = g.terms[s]) {
        is WBTerm.Word -> t.x == w
        is WBTerm.Tags -> { val tg = wbLexicon[w]; tg != null && t.need.all { it in tg } }
        null -> false
    }

    fun close(set: List<Item>, k: Int, chart: List<List<Item>>): List<Item> {
        val out = ArrayList(set)
        val seen = HashSet(set)
        var i = 0
        while (i < out.size) {
            val it = out[i]; i += 1
            val r = rules[it.rule]
            if (it.dot < r.rhs.size) {
                val s = r.rhs[it.dot]
                if (g.terms[s] != null) continue
                for (ri in byLhs[s]) { val n = Item(ri, 0, k); if (seen.add(n)) out.add(n) }
                if (s in nullable) { val n = Item(it.rule, it.dot + 1, it.origin); if (seen.add(n)) out.add(n) }
            } else {
                val from = if (it.origin == k) out.toList() else chart[it.origin]
                for (p in from) {
                    val pr = rules[p.rule]
                    if (p.dot < pr.rhs.size && pr.rhs[p.dot] == r.lhs) {
                        val n = Item(p.rule, p.dot + 1, p.origin)
                        if (seen.add(n)) out.add(n)
                    }
                }
            }
        }
        return out
    }

    fun start(): List<List<Item>> = listOf(close(byLhs[g.top].map { Item(it, 0, 0) }, 0, emptyList()))

    fun scan(chart: List<List<Item>>, w: String): List<List<Item>>? {
        val k = chart.size - 1
        val next = ArrayList<Item>()
        for (it in chart[k]) {
            val r = rules[it.rule]
            if (it.dot < r.rhs.size && g.terms[r.rhs[it.dot]] != null && matches(r.rhs[it.dot], w)) next.add(Item(it.rule, it.dot + 1, it.origin))
        }
        if (next.isEmpty()) return null
        return chart + listOf(close(next, k + 1, chart))
    }

    fun complete(chart: List<List<Item>>): Boolean =
        chart.last().any { rules[it.rule].lhs == g.top && it.dot == rules[it.rule].rhs.size && it.origin == 0 }
}

/** Every sentence (end mark last, capitals right) of at least `minLen` stones that can be laid from
 *  `bank` and that the grammar accepts. Null if the search ran past `limit` steps. */
fun wbAllSentences(bank: List<String>, minLen: Int, limit: Int = 3_000_000): List<List<String>>? {
    val e = WBEarley()
    val count = HashMap<String, Int>()
    for (b in bank) count[b] = (count[b] ?: 0) + 1
    val kinds = count.keys.sorted()
    val out = ArrayList<List<String>>()
    val cur = ArrayList<String>()
    var steps = 0
    fun dfs(chart: List<List<WBEarley.Item>>) {
        steps += 1
        if (steps > limit) return
        for (s in kinds) {
            if (count[s]!! <= 0) continue
            val f = s.firstOrNull()
            if (f != null && f.isLetter()) {
                val proper = s in wbProper
                if (cur.isEmpty()) { if (!f.isUpperCase()) continue }
                else if (!proper && s != s.lowercase()) continue
            } else if (cur.isEmpty()) continue
            var ch: List<List<WBEarley.Item>>? = chart
            for (w in wbWords(listOf(s))) { ch = ch?.let { e.scan(it, w) }; if (ch == null) break }
            val c = ch ?: continue
            count[s] = count[s]!! - 1; cur.add(s)
            if (s in wbMarks) {
                if (cur.size >= minLen && e.complete(c) && wbLint(cur) == null) out.add(cur.toList())
            } else dfs(c)
            cur.removeAt(cur.size - 1); count[s] = count[s]!! + 1
        }
    }
    dfs(e.start())
    return if (steps > limit) null else out
}

// MARK: - The self-check

fun wbSelfCheck(items: List<WBItem>): List<String> {
    val problems = ArrayList<String>()
    val seen = HashSet<String>()
    var checkedOrders = 0
    var provedTraps = 0
    var meaningTraps = 0
    var skipped = 0
    for (it in items) {
        val name = wbSentence(it.orders.firstOrNull() ?: it.shown)
        if (!seen.add(it.id)) problems.add("duplicate: $name")
        val accepted = it.orders.map { o -> o.joinToString(" ") }.toSet()
        val rejected = it.reject.map { r -> wbSentence(wbOrders(r)[0]) }.toSet()
        for (o in it.orders) {
            for (w in wbWords(o)) if (wbLexicon[w] == null && w.firstOrNull()?.isLetter() == true) problems.add("unknown word $w in $name")
            wbLint(o)?.let { l -> problems.add("lint ($l): ${wbSentence(o)}") }
            if (!wbParses(o)) problems.add("grammar rejects: ${wbSentence(o)}")
        }
        val bank = HashMap<String, Int>()
        for (b in it.pile) bank[b] = (bank[b] ?: 0) + 1
        for (o in it.orders) {
            var c: Map<String, Int> = o.groupingBy { x -> x }.eachCount()
            if (it.kind == WBKind.hear) c = c.filter { e -> e.key !in wbMarks }
            if (it.kind != WBKind.fix && !c.all { e -> (bank[e.key] ?: 0) >= e.value }) problems.add("bank short: ${wbSentence(o)}")
        }
        if (it.kind == WBKind.hear && !(it.orders.size == 1 && (it.orders[0].size - 1) in 3..4)) problems.add("hear size: $name")
        if (it.kind == WBKind.fix) {
            val right = it.orders[0]
            if (wbGood(it.shown)) problems.add("fix: the shown sentence is fine: ${wbSentence(it.shown)}")
            for ((slot, r) in it.fixes) {
                if (r !in it.pile) problems.add("fix: no $r in bank")
                val one = right.toMutableList(); one[slot] = it.shown[slot]
                if (wbGood(one) && it.shown[slot] !in it.meaningTraps) problems.add("fix: ${it.shown[slot]} is not wrong in ${wbSentence(one)}")
                for (b in it.pile.toSet()) {
                    if (b == r || b in it.fixes.values) continue
                    val s = right.toMutableList(); s[slot] = b
                    if (wbGood(s) && b !in it.meaningTraps) problems.add("fix: bank $b fits slot $slot of $name") else provedTraps += 1
                }
            }
            continue
        }
        val solution = it.orders.flatten().toSet()
        for (t in it.traps) {
            if (t in solution) continue
            var related = false
            for (o in it.orders) {
                for (i in o.indices) {
                    if (!wbFamily(o[i], t)) continue
                    related = true
                    val s = o.toMutableList(); s[i] = t
                    if (s.joinToString(" ") in accepted) problems.add("trap $t is accepted in $name")
                    if (t in it.meaningTraps) { meaningTraps += 1; continue }
                    if (wbGood(s)) problems.add("trap $t fits: ${wbSentence(s)}") else provedTraps += 1
                }
            }
            if (!related && it.kind != WBKind.idiom) problems.add("trap $t has no twin in $name")
        }
        if (it.fixedOrder) continue
        val minLen = it.orders.minOfOrNull { o -> o.size } ?: 0
        val fullBank = if (it.kind == WBKind.hear) it.pile + it.orders[0].last() else it.pile
        val all = wbAllSentences(fullBank, minLen)
        if (all == null) { skipped += 1; problems.add("search too big: $name"); continue }
        checkedOrders += all.size
        val content = it.orders.map { o -> o.filter { x -> x.firstOrNull()?.isLetter() == true }.map { x -> x.lowercase() }.filter { x -> x !in listOf("a", "an", "the") } }
        fun coversAnswer(a: List<String>): Boolean {
            val have = HashMap<String, Int>()
            for (w in a) if (w.firstOrNull()?.isLetter() == true) have[w.lowercase()] = (have[w.lowercase()] ?: 0) + 1
            return content.any { c ->
                val need = c.groupingBy { x -> x }.eachCount()
                need.all { e -> (have[e.key] ?: 0) >= e.value }
            }
        }
        for (a in all) if (a.any { x -> x in it.meaningTraps }) meaningTraps += 1
        for (a in all) {
            if (a.joinToString(" ") !in accepted && wbSentence(a) !in rejected && a.none { x -> x in it.meaningTraps } && coversAnswer(a)) {
                problems.add("grammatical but not accepted: ${wbSentence(a)}  [item $name]")
            }
        }
        for (r in it.reject) if (!wbGood(wbOrders(r)[0])) problems.add("stale reject: $r")
    }
    for (k in WBKind.entries) if (items.none { it.kind == k }) problems.add("no items of kind $k")
    problems.add("— ${items.size} items, $checkedOrders grammatical sentences found in the banks, $provedTraps trap placements proved wrong, $meaningTraps wrong-by-meaning (hand-checked), $skipped skipped")
    return problems
}
