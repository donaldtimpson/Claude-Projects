package com.timpsonlyceum.ludus.games.forum

import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.LudusDice
import com.timpsonlyceum.ludus.core.dicePick
import com.timpsonlyceum.ludus.core.diceShuffled

// MARK: - Circus Maximus: the Latin-roots content (ChariotRaceView.swift, first part)
//
// What the herald asks, by `d` (tier([1, 2.3, 4.3, 6.3, 8.3])): Latin pictures → roots → "which word
// means…" → prefix + root → families and false friends. Every root and derivation is checked
// against standard etymologies (crSelfCheck runs the mechanical checks).

internal data class CROpt(val emoji: String?, val text: String)

internal class CRQ(
    val kind: Int,
    val ask: String,          // the small line ("WHICH WORD HAS PORT IN IT?")
    val cue: String,          // the big line
    val gloss: String? = null,// a help line under the cue (prefix + root meanings)
    val say: String,          // read aloud
    val answer: CROpt,
    val options: List<CROpt>,
    val why: String,          // the lesson, shown after the turn (right or wrong)
    val sayWhy: String,       // spoken after a miss
) {
    val correct: Int get() = options.indexOf(answer).let { if (it < 0) 0 else it }

    companion object {
        val empty = CRQ(0, "", "", null, "", CROpt(null, ""), emptyList(), "", "")
    }
}

private class CRPic(val latin: String, val emoji: String, val meaning: String, val english: String)

private val crPics = listOf(
    CRPic("AQUA", "💧", "water", "aquarium"),
    CRPic("SOL", "☀️", "sun", "solar"),
    CRPic("LUNA", "🌙", "moon", "lunar"),
    CRPic("MARE", "🌊", "sea", "marine"),
    CRPic("CANIS", "🐶", "dog", "canine"),
    CRPic("FELES", "🐱", "cat", "feline"),
    CRPic("EQUUS", "🐴", "horse", "equestrian"),
    CRPic("PES", "🦶", "foot", "pedal"),
    CRPic("MANUS", "✋", "hand", "manual"),
    CRPic("DENS", "🦷", "tooth", "dentist"),
    CRPic("STELLA", "⭐️", "star", "stellar"),
    CRPic("AVIS", "🐦", "bird", "aviary"),
    CRPic("IGNIS", "🔥", "fire", "ignite"),
    CRPic("TERRA", "🌍", "earth", "terrain"),
    CRPic("OCULUS", "👁️", "eye", "binoculars"),
    CRPic("CORONA", "👑", "crown", "coronation"),
    CRPic("NAVIS", "⛵️", "ship", "navy"),
    CRPic("LIBER", "📖", "book", "library"),
    CRPic("FLOS", "🌸", "flower", "floral"),
    CRPic("ARCUS", "🏹", "bow", "archery"),
    CRPic("PANIS", "🍞", "bread", "pantry"),
    CRPic("VOX", "🗣️", "voice", "vocal"),
    CRPic("ROTA", "🛞", "wheel", "rotate"),
)
private val crPicClash: List<Set<String>> = listOf(setOf("AQUA", "MARE"), setOf("SOL", "STELLA"), setOf("TERRA", "MARE"))

private class CRRoot(val key: String, val spoken: String, val spell: List<String>, val meaning: String, val latin: String, val words: List<String>)

private val crRoots = listOf(
    CRRoot("PORT", "port", listOf("port"), "carry", "PORTARE", listOf("portable", "transport", "export", "import", "porter", "support", "report")),
    CRRoot("SPECT", "spect", listOf("spect"), "look", "SPECTARE", listOf("spectator", "inspect", "respect", "spectacles", "suspect", "spectacular")),
    CRRoot("DICT", "dict", listOf("dict"), "say", "DICERE", listOf("dictionary", "predict", "dictate", "contradict", "verdict")),
    CRRoot("SCRIB / SCRIPT", "scrib, or script,", listOf("script", "scrib"), "write", "SCRIBERE",
        listOf("scribble", "describe", "manuscript", "script", "subscribe", "inscription", "postscript")),
    CRRoot("TERR", "terr", listOf("terr"), "land", "TERRA", listOf("territory", "terrain", "terrestrial", "Mediterranean", "terrace", "terrier")),
    CRRoot("MAR", "mar", listOf("mar"), "sea", "MARE", listOf("marine", "submarine", "maritime", "mariner", "aquamarine")),
    CRRoot("PED", "ped", listOf("ped"), "foot", "PES, PEDIS", listOf("pedal", "pedestrian", "centipede", "biped", "quadruped", "expedition")),
    CRRoot("MAN", "man", listOf("man"), "hand", "MANUS", listOf("manual", "manuscript", "manicure", "manufacture", "manipulate")),
)

private class CRDef(val word: String, val def: String, val parts: String, val root: String)

private val crDefs = listOf(
    CRDef("portable", "easy to carry", "PORT (carry) + ABLE", "PORT"),
    CRDef("export", "to send goods out of a country", "EX (out) + PORT (carry)", "PORT"),
    CRDef("aquarium", "a tank for keeping fish", "AQUA (water) + ARIUM (a place for)", "AQUA"),
    CRDef("aqueduct", "a stone channel that leads water to a city", "AQUA (water) + DUCT (lead)", "AQUA"),
    CRDef("aquatic", "living in water", "AQUA (water)", "AQUA"),
    CRDef("inspect", "to look closely at", "IN (into) + SPECT (look)", "SPECT"),
    CRDef("spectator", "someone who watches a show or game", "SPECT (look) + ATOR (one who)", "SPECT"),
    CRDef("spectacles", "glasses you look through", "SPECT (look)", "SPECT"),
    CRDef("dictate", "to say words for someone to write down", "DICT (say)", "DICT"),
    CRDef("predict", "to say what will happen before it does", "PRE (before) + DICT (say)", "DICT"),
    CRDef("dictionary", "a book that tells what words mean", "DICTIO (a word) — a book of words", "DICT"),
    CRDef("manuscript", "a book written by hand", "MANU (hand) + SCRIPT (written)", "MAN"),
    CRDef("manual", "done by hand, not by machine", "MANU (hand)", "MAN"),
    CRDef("inscription", "words carved on stone", "IN (on) + SCRIPT (written)", "SCRIB"),
    CRDef("pedestrian", "someone walking along the street", "PED (foot) — going on foot", "PED"),
    CRDef("pedal", "a lever you push with your foot", "PED (foot)", "PED"),
    CRDef("terrestrial", "living on land", "TERR (land)", "TERR"),
    CRDef("submarine", "a boat that goes under the sea", "SUB (under) + MAR (sea)", "MAR"),
    CRDef("maritime", "to do with ships and the sea", "MAR (sea)", "MAR"),
    CRDef("solar", "to do with the sun", "SOL (sun)", "SOL"),
)
private val crDefClash: List<Set<String>> = listOf(setOf("maritime", "aquatic"), setOf("aquatic", "aquarium"), setOf("submarine", "aquatic"))

private class CRPart(val word: String, val pre: String, val preMean: String, val root: String, val rootMean: String, val literal: String, val wrong: List<String>)

private val crParts = listOf(
    CRPart("transport", "TRANS", "across", "PORT", "carry", "carry across", listOf("carry back", "look across", "carry under")),
    CRPart("report", "RE", "back", "PORT", "carry", "carry back", listOf("carry across", "look back", "carry out")),
    CRPart("deport", "DE", "away", "PORT", "carry", "carry away", listOf("carry in", "carry back", "write away")),
    CRPart("export", "EX", "out", "PORT", "carry", "carry out", listOf("carry in", "look out", "carry across")),
    CRPart("import", "IM", "in", "PORT", "carry", "carry in", listOf("carry out", "say in", "carry back")),
    CRPart("inspect", "IN", "into", "SPECT", "look", "look into", listOf("carry into", "look away", "say into")),
    CRPart("respect", "RE", "back", "SPECT", "look", "look back at", listOf("carry back", "look across", "write back")),
    CRPart("predict", "PRE", "before", "DICT", "say", "say before", listOf("say against", "look before", "write before")),
    CRPart("contradict", "CONTRA", "against", "DICT", "say", "say against", listOf("say before", "write against", "carry against")),
    CRPart("subscribe", "SUB", "under", "SCRIBE", "write", "write under", listOf("write across", "say under", "write back")),
    CRPart("describe", "DE", "down", "SCRIBE", "write", "write down", listOf("write across", "look down", "write before")),
    CRPart("transcribe", "TRANS", "across", "SCRIBE", "write", "write across (copy over)", listOf("carry across", "write before", "say across")),
    CRPart("submarine", "SUB", "under", "MARINE", "of the sea", "under the sea", listOf("across the sea", "under the ground", "beside the sea")),
    CRPart("subterranean", "SUB", "under", "TERRANEAN", "of the earth", "under the ground", listOf("across the land", "under the sea", "above the ground")),
    CRPart("transatlantic", "TRANS", "across", "ATLANTIC", "the Atlantic Ocean", "across the Atlantic", listOf("under the Atlantic", "beside the Atlantic", "between two seas")),
    CRPart("international", "INTER", "between", "NATIONAL", "of a nation", "between nations", listOf("inside one nation", "across the sea", "under the nation")),
    CRPart("descend", "DE", "down", "SCEND", "climb", "climb down", listOf("climb across", "climb back", "climb up")),
)
private val crPartClash: List<Set<String>> = listOf(setOf("export", "deport"), setOf("describe", "descend"), setOf("subscribe", "describe"))

private class CRFam(val word: String, val def: String, val parts: String, val family: String, val spell: List<String>)

private val crFams = listOf(
    CRFam("century", "a hundred years", "CENT (CENTUM, a hundred)", "CENT", listOf("cent")),
    CRFam("centipede", "a crawler named for its 'hundred feet'", "CENTI (a hundred) + PEDE (feet)", "CENT", listOf("cent")),
    CRFam("percent", "out of every hundred", "PER (for each) + CENT (a hundred)", "CENT", listOf("cent")),
    CRFam("centennial", "a hundredth anniversary", "CENT (a hundred) + ENN (year)", "CENT", listOf("cent")),
    CRFam("centurion", "a Roman officer who led a century of soldiers", "CENT (a hundred) — a 'century' was once 100 men", "CENT", listOf("cent")),
    CRFam("millennium", "a thousand years", "MILL (MILLE, a thousand) + ENN (year)", "MILL", listOf("mill")),
    CRFam("millipede", "a crawler named for its 'thousand feet'", "MILLI (a thousand) + PEDE (feet)", "MILL", listOf("mill")),
    CRFam("million", "a thousand thousands", "MILL (a thousand), made bigger", "MILL", listOf("mill")),
    CRFam("annual", "happening once every year", "ANN (ANNUS, year)", "ANN", listOf("ann", "enn")),
    CRFam("biennial", "happening every two years", "BI (two) + ENN (year)", "ANN", listOf("ann", "enn")),
    CRFam("perennial", "lasting year after year", "PER (through) + ENN (year)", "ANN", listOf("ann", "enn")),
    CRFam("vocal", "using the voice", "VOC (VOX, voice)", "VOC", listOf("voc", "vok")),
    CRFam("vocabulary", "all the words a person knows", "VOC (call, name) — VOCABULUM, a name", "VOC", listOf("voc", "vok")),
    CRFam("provoke", "to stir someone up — to call out their anger", "PRO (forth) + VOKE (call)", "VOC", listOf("voc", "vok")),
    CRFam("revoke", "to cancel — to call back", "RE (back) + VOKE (call)", "VOC", listOf("voc", "vok")),
    CRFam("advocate", "someone who speaks up for another", "AD (to) + VOC (call) — one called to help", "VOC", listOf("voc", "vok")),
    CRFam("eject", "to throw out", "E (out) + JECT (throw)", "JECT", listOf("ject")),
    CRFam("reject", "to refuse — to throw back", "RE (back) + JECT (throw)", "JECT", listOf("ject")),
    CRFam("inject", "to force a liquid in", "IN (in) + JECT (throw)", "JECT", listOf("ject")),
    CRFam("projectile", "something thrown or fired forward", "PRO (forward) + JECT (throw)", "JECT", listOf("ject")),
    CRFam("interject", "to throw a remark in between", "INTER (between) + JECT (throw)", "JECT", listOf("ject")),
    CRFam("erupt", "to burst out, like Vesuvius", "E (out) + RUPT (break)", "RUPT", listOf("rupt")),
    CRFam("interrupt", "to break in while someone is talking", "INTER (between) + RUPT (break)", "RUPT", listOf("rupt")),
    CRFam("rupture", "a tear or split in something", "RUPT (break)", "RUPT", listOf("rupt")),
    CRFam("abrupt", "sudden — broken off", "AB (off) + RUPT (break)", "RUPT", listOf("rupt")),
    CRFam("bankrupt", "having no money left to pay", "BANK + RUPT (broken) — a 'broken bench'", "RUPT", listOf("rupt")),
    CRFam("construct", "to build", "CON (together) + STRUCT (build)", "STRUCT", listOf("struct")),
    CRFam("instruct", "to teach", "IN (in) + STRUCT (build) — to build in", "STRUCT", listOf("struct")),
    CRFam("obstruct", "to block the way", "OB (against) + STRUCT (build)", "STRUCT", listOf("struct")),
    CRFam("destruction", "tearing something down", "DE (down) + STRUCT (build) — un-building", "STRUCT", listOf("struct")),
)
private val crFamClash: List<Set<String>> = listOf(setOf("interject", "interrupt"), setOf("eject", "reject"), setOf("erupt", "rupture"), setOf("erupt", "eject"),
    setOf("reject", "revoke"), setOf("destruction", "rupture"), setOf("abrupt", "interrupt"), setOf("century", "centennial"),
    setOf("millennium", "centennial"), setOf("annual", "perennial"))

private class CRFalse(val word: String, val root: String, val spoken: String, val meaning: String, val spell: List<String>, val real: List<String>, val from: String)

private val crFalse = listOf(
    CRFalse("terrible", "TERRA", "terra", "land", listOf("terr"), listOf("territory", "terrain", "terrace", "Mediterranean"), "TERRERE, 'to frighten'"),
    CRFalse("pediatrician", "PES", "pes", "foot", listOf("ped"), listOf("pedal", "pedestrian", "centipede", "biped"), "Greek PAIS, 'child'"),
    CRFalse("mansion", "MANUS", "manus", "hand", listOf("man"), listOf("manual", "manuscript", "manicure"), "MANERE, 'to stay'"),
    CRFalse("portrait", "PORTARE", "portare", "carry", listOf("port"), listOf("portable", "transport", "export", "import"), "PROTRAHERE, 'to draw forth'"),
    CRFalse("portion", "PORTARE", "portare", "carry", listOf("port"), listOf("portable", "transport", "export", "import"), "PORTIO, 'a share'"),
    CRFalse("center", "CENTUM", "centum", "a hundred", listOf("cent"), listOf("century", "percent", "centipede"), "Greek KENTRON, 'a sharp point'"),
    CRFalse("annoy", "ANNUS", "annus", "year", listOf("ann", "enn"), listOf("annual", "anniversary", "perennial"), "IN ODIO, 'in hatred'"),
    CRFalse("soldier", "SOL", "sol", "sun", listOf("sol"), listOf("solar", "solstice", "parasol"), "SOLIDUS, a gold coin — a soldier's pay"),
    CRFalse("market", "MARE", "mare", "sea", listOf("mar"), listOf("marine", "submarine", "maritime"), "MERCATUS, 'trade'"),
    CRFalse("windmill", "MILLE", "mille", "a thousand", listOf("mill"), listOf("million", "millennium", "millipede"), "MOLINA, 'a mill for grinding'"),
)

/** `word` with the first spelling of the root in capitals: "transPORT". */
private fun crMark(word: String, spells: List<String>): String {
    val low = word.lowercase()
    for (s in spells.sortedByDescending { it.length }) {
        val i = low.indexOf(s)
        if (i >= 0) return word.substring(0, i) + word.substring(i, i + s.length).uppercase() + word.substring(i + s.length)
    }
    return word
}

private fun <T> crPick(pool: List<T>, n: Int): List<T> = pool.diceShuffled().take(maxOf(0, n))

private fun capitalized(s: String): String = s.lowercase().replaceFirstChar { it.uppercase() }

/** One question of `kind` with `n` gates. `gloss` shows the prefix/root meanings (tier VII). */
internal fun crMake(kind: Int, n: Int, gloss: Boolean, reverse: Boolean, english: Boolean = false, avoid: List<String>): CRQ {
    fun <T> fresh(pool: List<T>, key: (T) -> String): T {
        val ok = pool.filter { key(it) !in avoid }
        return (if (ok.isEmpty()) pool else ok).dicePick()!!
    }
    when (kind) {
        0 -> {
            val p = fresh(crPics) { it.latin }
            val clash = crPicClash.filter { p.latin in it }.fold(emptySet<String>()) { a, b -> a + b }
            val wrong = crPick(crPics.filter { it.latin != p.latin && it.latin !in clash }, n - 1)
            val name = capitalized(p.latin)
            if (english) {
                val ans = CROpt(null, p.english)
                return CRQ(0, "WHICH ENGLISH WORD GREW FROM…", "${p.latin} = ${p.meaning}", null,
                    "$name means ${p.meaning}. Which English word grew from it?",
                    ans, (wrong.map { CROpt(null, it.english) } + ans).diceShuffled(),
                    "${p.latin} = ${p.meaning} ${p.emoji}  → ${p.english}",
                    "$name means ${p.meaning}. It gave us ${p.english}.")
            }
            val ans = CROpt(p.emoji, p.meaning)
            val opts = (wrong.map { CROpt(it.emoji, it.meaning) } + ans).diceShuffled()
            return CRQ(0, "WHICH PICTURE IS…", p.latin, null, "$name! Which picture is ${name.lowercase()}?",
                ans, opts, "${p.latin} = ${p.meaning} ${p.emoji}  → ${p.english}", "$name means ${p.meaning}. Think of ${p.english}!")
        }
        1 -> {
            val r = fresh(crRoots) { it.key }
            val word = r.words.dicePick()!!
            val pool = crRoots.filter { it.key != r.key }.flatMap { it.words }
                .filter { w -> r.spell.none { w.lowercase().contains(it) } && w !in r.words }
            val wrong = crPick(pool.toSet().toList(), n - 1)
            val ans = CROpt(null, word)
            return CRQ(1, "WHICH WORD HAS ${r.key} IN IT?", "${r.key} = ${r.meaning}", null,
                "${r.spoken} means ${r.meaning}. Which word has ${r.spoken} in it?",
                ans, (wrong.map { CROpt(null, it) } + ans).diceShuffled(),
                "${crMark(word, r.spell)} — ${r.key} = ${r.meaning} (Latin ${r.latin})",
                "$word has ${r.spoken} in it. ${r.spoken} means ${r.meaning}.")
        }
        2 -> {
            val a = fresh(crDefs) { it.word }
            val clash = crDefClash.filter { a.word in it }.fold(emptySet<String>()) { x, y -> x + y }
            val wrong = crPick(crDefs.filter { it.root != a.root && it.word !in clash }, n - 1)
            val ans = CROpt(null, a.word)
            return CRQ(2, "WHICH WORD MEANS…", "“${a.def}”", null, "Which word means: ${a.def}?",
                ans, (wrong.map { CROpt(null, it.word) } + ans).diceShuffled(),
                "${a.word.uppercase()}: ${a.parts}", "${a.word} means ${a.def}.")
        }
        3 -> {
            val p = fresh(crParts) { it.word }
            val why = "${p.word.uppercase()} = ${p.pre} (${p.preMean}) + ${p.root} (${p.rootMean}): ${p.literal}"
            val sayWhy = "${p.pre.lowercase()} means ${p.preMean}, ${p.root.lowercase()} means ${p.rootMean}. ${p.word}: ${p.literal}."
            if (reverse) {
                val clash = crPartClash.filter { p.word in it }.fold(emptySet<String>()) { x, y -> x + y }
                val others = crParts.filter { it.word != p.word && it.literal != p.literal && it.word !in clash }
                val same = others.filter { it.root == p.root }.diceShuffled()
                val rest = others.filter { it.root != p.root }.diceShuffled()
                val wrong = (same + rest).take(n - 1)
                val ans = CROpt(null, p.word)
                return CRQ(3, "WHICH WORD MEANS…", "“${p.literal}”", null, "Which word means ${p.literal}?",
                    ans, (wrong.map { CROpt(null, it.word) } + ans).diceShuffled(), why, sayWhy)
            }
            val ans = CROpt(null, p.literal)
            val wrong = crPick(p.wrong, n - 1)
            return CRQ(3, "WHAT DOES IT MEAN, PART BY PART?", "${p.pre} · ${p.root}",
                if (gloss) "${p.pre} = ${p.preMean}  ·  ${p.root} = ${p.rootMean}" else null,
                if (gloss) "${p.word}. ${p.pre.lowercase()} means ${p.preMean}, ${p.root.lowercase()} means ${p.rootMean}. So ${p.word} means?"
                else "${p.word}. What do its parts mean?",
                ans, (wrong.map { CROpt(null, it) } + ans).diceShuffled(), why, sayWhy)
        }
        else -> {
            if (LudusDice.coin()) {
                val f = fresh(crFalse) { it.word }
                val real = crPick(f.real, n - 1)
                val ans = CROpt(null, f.word)
                return CRQ(4, "WHICH ONE IS NOT FROM…", "${f.root} = ${f.meaning}", null,
                    "Careful! Which word does not come from ${f.spoken}, ${f.meaning}?",
                    ans, (real.map { CROpt(null, it) } + ans).diceShuffled(),
                    "${f.word.uppercase()} comes from ${f.from} — not ${f.root}!",
                    "${f.word} only looks like it. It comes from ${f.from.replace("'", "").lowercase()}.")
            }
            val a = fresh(crFams) { it.word }
            val clash = crFamClash.filter { a.word in it }.fold(emptySet<String>()) { x, y -> x + y }
            val others = crFams.filter { it.word != a.word && it.def != a.def && it.word !in clash }
            val wrong = (others.filter { it.family == a.family }.diceShuffled() + others.filter { it.family != a.family }.diceShuffled()).take(n - 1)
            val ans = CROpt(null, a.word)
            return CRQ(4, "WHICH WORD MEANS…", "“${a.def}”", null, "Which word means: ${a.def}?",
                ans, (wrong.map { CROpt(null, it.word) } + ans).diceShuffled(),
                "${crMark(a.word, a.spell)}: ${a.parts}", "${a.word} means ${a.def}.")
        }
    }
}

/** LUDUS_SELFCHECK: brute-checks the data and thousands of generated questions. */
internal fun crSelfCheck() {
    val problems = ArrayList<String>()
    fun check(ok: Boolean, msg: () -> String) { if (!ok) problems.add(msg()) }
    check(crPics.map { it.latin }.toSet().size == crPics.size) { "duplicate Latin picture word" }
    check(crPics.map { it.emoji }.toSet().size == crPics.size) { "duplicate picture" }
    check(crPics.map { it.meaning }.toSet().size == crPics.size) { "duplicate picture meaning" }
    for (r in crRoots) for (w in r.words) check(r.spell.any { w.lowercase().contains(it) }) { "root ${r.key}: $w lacks the root" }
    check(crDefs.map { it.def }.toSet().size == crDefs.size) { "duplicate definition" }
    check(crFams.map { it.def }.toSet().size == crFams.size) { "duplicate family meaning" }
    for (f in crFams) check(f.spell.any { f.word.lowercase().contains(it) }) { "family ${f.family}: ${f.word} lacks the root" }
    for (p in crParts) {
        check(p.word.uppercase().startsWith(p.pre)) { "${p.word} doesn't start with ${p.pre}" }
        check(p.wrong.size >= 2 && p.literal !in p.wrong && p.wrong.toSet().size == p.wrong.size) { "${p.word}: bad wrong meanings" }
    }
    check(crParts.map { it.literal }.toSet().size == crParts.size) { "two prefix words share a literal meaning" }
    for (f in crFalse) {
        check(f.word !in f.real) { "${f.word} listed as its own family" }
        for (w in f.real) check(f.spell.any { w.lowercase().contains(it) }) { "false-friend family ${f.root}: $w lacks the root" }
        check(f.spell.any { f.word.lowercase().contains(it) }) { "false friend ${f.word} doesn't even look like ${f.root}" }
    }
    for (kind in 0..4) for (n in 2..3) for (i in 0 until 600) {
        val q = crMake(kind, n, i % 2 == 0, i % 3 == 0, i % 4 == 1, emptyList())
        val tag = "k$kind n$n ${q.cue}"
        check(q.options.size == n) { "$tag: ${q.options.size} options" }
        check(q.options.map { it.text }.toSet().size == q.options.size) { "$tag: repeated option" }
        check(q.answer in q.options) { "$tag: answer missing" }
        if (kind == 1) {
            val r = crRoots.firstOrNull { q.ask.contains(it.key) }
            if (r != null) for (o in q.options) if (o != q.answer) {
                check(r.spell.none { o.text.lowercase().contains(it) }) { "$tag: distractor ${o.text} holds the root" }
            }
        }
        if ((kind == 2 || kind == 4) && q.cue.startsWith("“")) {
            val defs = crDefs.map { it.word to it.def } + crFams.map { it.word to it.def }
            val d = q.cue.drop(1).dropLast(1)
            val fits = q.options.filter { o -> defs.any { it.first == o.text && it.second == d } }
            check(fits.size == 1 && fits.first() == q.answer) { "$tag: ${fits.size} options fit" }
        }
        if (kind == 3 && q.cue.startsWith("“")) {
            val lit = q.cue.drop(1).dropLast(1)
            val fits = q.options.filter { o -> crParts.any { it.word == o.text && it.literal == lit } }
            check(fits.size == 1 && fits.first() == q.answer) { "$tag: ${fits.size} words fit" }
        }
        if (kind == 4 && q.ask.startsWith("WHICH ONE IS NOT")) {
            val f = crFalse.firstOrNull { it.word == q.answer.text }
            if (f != null) for (o in q.options) if (o != q.answer) check(o.text in f.real) { "$tag: ${o.text} not in family" }
        }
    }
    LudusDebug.log("CHARIOT SELFCHECK: " + if (problems.isEmpty()) "OK" else "${problems.size} problems — " + problems.toSet().take(8).joinToString(" | "))
}
