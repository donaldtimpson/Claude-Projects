package com.timpsonlyceum.ludus.games.forum

import com.timpsonlyceum.ludus.core.diceShuffled
import com.timpsonlyceum.ludus.core.dicePick
import com.timpsonlyceum.ludus.core.LudusDebug
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

// MARK: - The Dig: data, dates and the section generator (TheDigView.swift, first half)

data class DigFind(
    val id: Int,
    val emoji: String,
    val name: String,        // "Flint hand axe"
    val the: String,         // "the hand axe" — for sentences
    val lo: Int,             // first possible year (BC negative; there is no year 0)
    val hi: Int,             // last possible year
    val place: String,
    val easy: Boolean = false,       // Level I picture: a 7-year-old knows it's very old / very new
    val datesOnly: Boolean = false,  // its age isn't given away by its name: only shown with dates
) {
    val fossil: Boolean get() = hi < -1_000_000
    val mid: Double get() = (lo.toDouble() + hi.toDouble()) / 2
    val dates: String get() = DigDates.format(lo, hi)
}

private class R(val e: String, val n: String, val t: String, val lo: Int, val hi: Int, val p: String, val easy: Boolean, val dOnly: Boolean)

/** Real objects; each date range is the range for THIS find. */
val digFinds: List<DigFind> = listOf(
    // Stone Age
    R("🪨", "Flint hand axe", "the hand axe", -300_000, -40_000, "Europe", true, false),
    R("🦣", "Mammoth-ivory carving", "the ivory carving", -38_000, -33_000, "Germany", true, false),
    R("🪡", "Bone sewing needle", "the bone needle", -20_000, -12_000, "France", false, false),
    R("🏹", "Flint arrowhead", "the arrowhead", -4_000, -2_500, "Britain", true, false),
    R("🫙", "Early farmers' clay pot", "the farmers' pot", -5_500, -4_500, "Germany", false, false),
    // Bronze Age and early Egypt
    R("🪲", "Scarab of Pharaoh Amenhotep III", "the scarab", -1_390, -1_352, "Egypt", false, false),
    R("📜", "Book of the Dead papyrus", "the papyrus", -1_275, -1_225, "Egypt", false, false),
    R("🗡️", "Bronze Age sword", "the bronze sword", -1_200, -900, "Europe", false, false),
    // Greece, Egypt, Rome, Han China — overlapping worlds, ordered only by dates
    R("🏺", "Greek painted vase", "the Greek vase", -620, -480, "Greece", false, false),
    R("🦉", "Athenian owl coin", "the owl coin", -454, -404, "Greece", false, false),
    R("🐈", "Egyptian cat mummy", "the cat mummy", -664, -332, "Egypt", false, true),
    R("#caesar", "Coin of Julius Caesar", "Caesar's coin", -49, -44, "Rome", false, false),
    R("👑", "Coin of Queen Cleopatra", "Cleopatra's coin", -51, -30, "Egypt", false, true),
    R("#augustus", "Augustus coin with his grandsons", "the Augustus coin", -2, 14, "Rome", false, true),
    R("#knife", "Knife-shaped coin of Wang Mang", "the knife coin", 7, 9, "China", false, true),
    R("🍞", "Burnt loaf of bread from Pompeii", "the Pompeii loaf", 79, 79, "Italy", false, false),
    R("✉️", "Roman birthday invitation", "the invitation", 97, 105, "Britain", false, true),
    R("🪔", "Roman oil lamp", "the oil lamp", 100, 300, "Rome", false, false),
    // Early Middle Ages around the world
    R("🐎", "Glazed clay horse, Tang China", "the Tang horse", 700, 755, "China", false, true),
    R("#jade", "Maya jade mask", "the jade mask", 680, 800, "Mexico", false, true),
    R("💍", "Viking silver arm ring", "the Viking arm ring", 850, 1_000, "Scandinavia", false, false),
    // Middle Ages
    R("♟️", "Lewis chess piece", "the chess piece", 1_150, 1_200, "Scotland", false, false),
    R("⚔️", "Knight's sword", "the knight's sword", 1_300, 1_400, "England", true, false),
    R("📖", "Page of Gutenberg's Bible", "the Gutenberg page", 1_454, 1_455, "Germany", false, false),
    // Explorers
    R("🧭", "Ship's compass", "the ship's compass", 1_490, 1_600, "Portugal", false, true),
    R("#cob", "Spanish piece of eight", "the piece of eight", 1_650, 1_700, "Spain", false, false),
    R("🫖", "Blue Delft teapot", "the Delft teapot", 1_680, 1_720, "Holland", false, true),
    // Steam and Victorians
    R("🚂", "Tin toy steam train", "the toy train", 1_880, 1_910, "Germany", false, false),
    R("#penny", "Victorian penny", "the Victorian penny", 1_860, 1_894, "Britain", false, false),
    R("💡", "Old light bulb", "the light bulb", 1_880, 1_910, "USA", false, false),
    // The 1900s and now
    R("🧸", "Old teddy bear", "the teddy bear", 1_905, 1_930, "Germany", true, false),
    R("🚗", "Toy car", "the toy car", 1_955, 1_990, "Britain", true, false),
    R("🧱", "Plastic toy brick", "the toy brick", 1_960, 1_990, "Denmark", true, false),
    R("📼", "Video tape", "the video tape", 1_978, 2_005, "Japan", false, false),
    R("💾", "Floppy disk", "the floppy disk", 1_985, 1_998, "USA", false, false),
    R("📱", "Smartphone", "the smartphone", 2_007, 2_025, "USA", true, false),
    R("🎮", "Game controller", "the game controller", 2_005, 2_025, "Japan", true, false),
    // Fossils — the trap: far older than any people
    R("🐚", "Ammonite fossil", "the ammonite", -190_000_000, -66_000_000, "England", false, false),
    R("🦷", "Dinosaur tooth fossil", "the dinosaur tooth", -150_000_000, -66_000_000, "USA", false, false),
    R("🦴", "Dinosaur bone fossil", "the dinosaur bone", -150_000_000, -66_000_000, "Canada", false, false),
).mapIndexed { i, r -> DigFind(i, r.e, r.n, r.t, r.lo, r.hi, r.p, r.easy, r.dOnly) }

/** Finds of the same time from different places: their dates overlap, so they share a layer. */
val digTies: List<List<String>> = listOf(
    listOf("Egyptian cat mummy", "Athenian owl coin"),
    listOf("Augustus coin with his grandsons", "Knife-shaped coin of Wang Mang"),
    listOf("Glazed clay horse, Tang China", "Maya jade mask"),
    listOf("Spanish piece of eight", "Blue Delft teapot"),
)

object DigDates {
    /** "450–404 BC", "2 BC – AD 14", "AD 79", "1955–1990", "190–66 million years ago". */
    fun format(lo: Int, hi: Int): String {
        if (hi < -1_000_000) return "${-lo / 1_000_000}–${-hi / 1_000_000} million years ago"
        if (lo == hi) return year(lo)
        if (hi < 0) return "${group(-lo)}–${group(-hi)} BC"
        if (lo > 0) return if (lo >= 1_000) "$lo–$hi" else "AD $lo–$hi"
        return "${group(-lo)} BC – AD $hi"
    }

    fun year(y: Int): String = if (y < 0) "${group(-y)} BC" else (if (y >= 1_000) "$y" else "AD $y")

    fun group(n: Int): String = if (n >= 10_000) NumberFormat.getNumberInstance(Locale.US).format(n) else "$n"

    /** Reads a printed range back (self-check: what the child sees is the data). */
    fun parse(s: String): Pair<Int, Int>? {
        val t = s.replace(",", "")
        if (t.endsWith(" million years ago")) {
            val ns = t.replace(" million years ago", "").split("–").mapNotNull { it.toIntOrNull() }
            return if (ns.size == 2) (-ns[0] * 1_000_000) to (-ns[1] * 1_000_000) else null
        }
        fun one(p: String): Int? {
            val q = p.trim()
            if (q.endsWith(" BC")) q.dropLast(3).toIntOrNull()?.let { return -it }
            if (q.startsWith("AD ")) q.drop(3).toIntOrNull()?.let { return it }
            return q.toIntOrNull()
        }
        if (t.contains(" – ")) {
            val parts = t.split(" – ")
            if (parts.size != 2) return null
            val a = one(parts[0]) ?: return null
            val b = one(parts[1]) ?: return null
            return a to b
        }
        if (t.endsWith(" BC")) {
            val ns = t.dropLast(3).split("–").filter { it.isNotEmpty() }.mapNotNull { it.toIntOrNull() }
            return if (ns.size == 2) -ns[0] to -ns[1] else if (ns.size == 1) -ns[0] to -ns[0] else null
        }
        val ad = if (t.startsWith("AD ")) t.drop(3) else t
        val ns = ad.split("–").filter { it.isNotEmpty() }.mapNotNull { it.toIntOrNull() }
        return if (ns.size == 2) ns[0] to ns[1] else if (ns.size == 1) ns[0] to ns[0] else null
    }
}

enum class DigTrap { none, fossil, pit }

class DigSection(val finds: List<DigFind>, val pit: Boolean = false)

sealed class DigSlot {
    data class gap(val k: Int) : DigSlot() { override fun toString() = "gap$k" }       // a new layer: 0 = the very bottom
    data class layer(val i: Int) : DigSlot() { override fun toString() = "layer$i" }   // the same layer as an existing one
}

object DigGen {
    fun overlap(a: DigFind, b: DigFind): Boolean = a.lo <= b.hi && b.lo <= a.hi

    /** The broad age a find belongs to (what a child "knows" without dates). */
    fun rank(f: DigFind): Int {
        if (f.fossil) return 0
        val m = f.mid
        val edges = listOf(-10_000.0, -3_000.0, -800.0, 450.0, 1_000.0, 1_450.0, 1_750.0, 1_900.0, 1_990.0)
        val i = edges.indexOfFirst { m < it }
        return 1 + (if (i >= 0) i else edges.size)
    }

    fun tiePairs(): List<List<DigFind>> = digTies.map { names -> names.mapNotNull { n -> digFinds.firstOrNull { it.name == n } } }

    /** A section of `n` finds. Without dates, eras at least `gap` apart; with dates, close together. */
    fun section(n: Int, gap: Int, dates0: Boolean, tie: Boolean, trap: DigTrap, easy: Boolean): DigSection {
        val dates = dates0 || tie
        val pool = digFinds.filter { !it.fossil && (dates || !it.datesOnly) && (!easy || it.easy) }
        val base: List<DigFind> = if (tie) (tiePairs().dicePick() ?: emptyList()) else emptyList()
        val want = max(2, if (trap == DigTrap.fossil) n - 1 else n)
        var best: List<DigFind> = base
        if (dates) {
            var w = 1
            for (attempt in 0 until 800) {
                if (attempt > 0 && attempt % 200 == 0) w += 1
                val anchor = base.firstOrNull() ?: pool.dicePick() ?: break
                val cur = ArrayList(if (base.isEmpty()) listOf(anchor) else base)
                for (f in pool.diceShuffled()) {
                    if (cur.size < want && abs(rank(f) - rank(anchor)) <= w && cur.all { it.id != f.id && !overlap(it, f) }) cur.add(f)
                }
                if (cur.size > best.size) best = cur
                if (cur.size >= want) break
            }
        } else {
            var g = max(1, gap)
            for (attempt in 0 until 800) {
                if (attempt > 0 && attempt % 200 == 0) g = max(1, g - 1)
                val cur = ArrayList<DigFind>()
                for (f in pool.diceShuffled()) {
                    if (cur.size < want && cur.all { !overlap(it, f) && abs(rank(it) - rank(f)) >= g }) cur.add(f)
                }
                if (cur.size > best.size) best = cur
                if (cur.size >= want) break
            }
        }
        val finds = best.diceShuffled().toMutableList()
        if (trap == DigTrap.fossil) {
            digFinds.filter { it.fossil }.dicePick()?.let { fos -> finds.add((1..finds.size).dicePick()!!, fos) }
        }
        var pit = false
        if (trap == DigTrap.pit && finds.size >= 4) {
            val newest = finds.maxByOrNull { it.lo }
            if (newest != null && finds.none { it.id != newest.id && overlap(it, newest) }) {
                finds.removeAll { it.id == newest.id }
                finds.add(newest)
                pit = true
            }
        }
        return DigSection(finds, pit)
    }

    /** The one right place for `f` among `layers` (bottom → top). */
    fun slot(f: DigFind, layers: List<List<DigFind>>): DigSlot {
        val i = layers.indexOfFirst { l -> l.any { overlap(it, f) } }
        if (i >= 0) return DigSlot.layer(i)
        return DigSlot.gap(layers.count { l -> l.all { it.hi < f.lo } })
    }

    /** True if dropping `f` at `s` keeps the section in time order. */
    fun valid(s: DigSlot, f: DigFind, layers: List<List<DigFind>>): Boolean = when (s) {
        is DigSlot.layer -> layers[s.i].all { overlap(it, f) } && layers.indices.all { j -> j == s.i || layers[j].all { !overlap(it, f) } }
        is DigSlot.gap -> layers.take(s.k).all { l -> l.all { it.hi < f.lo } } && layers.drop(s.k).all { l -> l.all { it.lo > f.hi } }
    }

    fun selfCheck() {
        val problems = ArrayList<String>()
        for (f in digFinds) {
            if (f.lo > f.hi) problems.add("${f.name}: lo>hi")
            if (f.lo == 0 || f.hi == 0) problems.add("${f.name}: year 0 does not exist")
            if (f.hi > 2_026) problems.add("${f.name}: in the future")
            if (!f.fossil && f.lo < -1_000_000) problems.add("${f.name}: straddles fossil line")
            val p = DigDates.parse(f.dates)
            if (p != null) {
                if (p != (f.lo to f.hi)) problems.add("${f.name}: '${f.dates}' reads back $p")
            } else problems.add("${f.name}: can't read '${f.dates}'")
            if (digFinds.count { it.name == f.name } > 1) problems.add("dup ${f.name}")
        }
        for (pair in tiePairs()) {
            if (pair.size != 2) { problems.add("tie names missing: ${pair.map { it.name }}"); continue }
            if (!overlap(pair[0], pair[1])) problems.add("tie ${pair[0].name} doesn't overlap")
            if (pair[0].place == pair[1].place) problems.add("tie ${pair[0].name} same place")
        }
        var sets = 0
        var short = 0
        var arrivals = 0
        var pits = 0
        for (k in 0 until 4_000) {
            val dates = k % 3 == 0
            val tie = k % 7 == 0
            val n = if (dates || tie) 2 + k % 5 else 2 + k % 4
            val gap = if (dates || tie) 1 else max(2, min(5, 7 - n - (k / 5) % 3))
            val trap = if (k % 11 == 0) DigTrap.fossil else if (k % 13 == 0) DigTrap.pit else DigTrap.none
            val easy = k % 17 == 0 && n <= 3
            val s = section(n, if (easy) 4 else gap, dates, tie, trap, easy)
            sets += 1
            val core = s.finds.filter { !it.fossil }
            if (core.size < (if (trap == DigTrap.fossil) max(2, n - 1) else n)) short += 1
            if (trap == DigTrap.fossil && s.finds.none { it.fossil }) problems.add("fossil trap lost")
            for (a in s.finds) for (b in s.finds) {
                if (a.id < b.id && overlap(a, b) && digTies.none { it.toSet() == setOf(a.name, b.name) }) problems.add("overlap ${a.name} / ${b.name}")
            }
            if (!dates && !tie && !easy) {
                for (a in core) for (b in core) if (a.id < b.id && abs(rank(a) - rank(b)) < 2) problems.add("eras too close w/o dates ${a.name} / ${b.name}")
                if (core.any { it.datesOnly }) problems.add("dates-only find without dates")
            }
            val layers = ArrayList<MutableList<DigFind>>()
            for ((i, f) in s.finds.withIndex()) {
                if (i > 0) {
                    arrivals += 1
                    val all: List<DigSlot> = (0..layers.size).map { DigSlot.gap(it) } + layers.indices.map { DigSlot.layer(it) }
                    val ok = all.filter { valid(it, f, layers) }
                    val right = slot(f, layers)
                    if (ok != listOf(right)) problems.add("${f.name}: right slots $ok vs $right")
                    if (f.fossil && right != DigSlot.gap(0)) problems.add("fossil not at bottom")
                    if (s.pit && i == s.finds.size - 1) {
                        pits += 1
                        if (right != DigSlot.gap(layers.size) || layers.size < 2) problems.add("pit find not newest")
                    }
                }
                when (val sl = slot(f, layers)) {
                    is DigSlot.gap -> layers.add(sl.k, mutableListOf(f))
                    is DigSlot.layer -> layers[sl.i].add(f)
                }
            }
            for ((a, b) in layers.zipWithNext()) {
                if (!a.all { x -> b.all { x.hi < it.lo } }) problems.add("section out of order")
            }
        }
        LudusDebug.log("DIG-SELFCHECK finds=${digFinds.size} sets=$sets arrivals=$arrivals pits=$pits short=$short problems=${problems.size} ${problems.toSet().take(8)}")
    }
}

/** Distinct strata: sand, red clay, loam, grey ash, rust gravel, chalky marl, dark humus. */
object DigSoil {
    val palette: List<Int> = listOf(0xc79a5e, 0x9a5a3a, 0x7a5f45, 0x9a9184, 0xa8693c, 0xc2b48e, 0x5e4534)
}

/** The xorshift the Swift grain uses (UInt64 state). */
class DigRNG(seed: ULong) {
    private var state: ULong = if (seed == 0UL) 0x9E3779B97F4A7C15UL else seed
    fun next(): ULong {
        state = state xor (state shl 13)
        state = state xor (state shr 7)
        state = state xor (state shl 17)
        return state
    }
}
