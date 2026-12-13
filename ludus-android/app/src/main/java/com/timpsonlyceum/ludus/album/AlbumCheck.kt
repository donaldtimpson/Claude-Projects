package com.timpsonlyceum.ludus.album

import com.timpsonlyceum.ludus.BuildConfig
import com.timpsonlyceum.ludus.core.Geo
import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.LudusDefaults
import com.timpsonlyceum.ludus.core.LudusEconomy
import com.timpsonlyceum.ludus.core.LudusImages
import com.timpsonlyceum.ludus.core.LudusProgress
import com.timpsonlyceum.ludus.core.LudusStore
import com.timpsonlyceum.ludus.core.ludusWorlds
import com.timpsonlyceum.ludus.villa.wingFurnishings
import java.util.Locale

// MARK: - LUDUS_SELFCHECK for the Album, and DEBUG album states (AlbumCheck.swift)
//
// The self-check brute-checks cards.json: shape (8 pages × 24 + 12 Wonders, tiers 12/8/4), unique ids,
// every answer distinct from its distractors, every picture spec valid (wing drawings exist, assets
// exist), one signature card per game, Roman numerals and sums worked out, flag answers matching
// GeoData, pacing. It also runs the stall, the tarnish schedule, frontier pay and the migration
// against a scratch store. Logs "ALBUM SELFCHECK …" lines; the last one says PASS or FAIL.

object AlbumCheck {
    private fun print(s: String) = LudusDebug.log(s)

    fun run() {
        if (!BuildConfig.DEBUG) return
        val fails = ArrayList<String>()
        fun check(ok: Boolean, what: String) { if (!ok) fails.add(what) }
        val deck = AlbumData.deck
        check(deck.version >= 1 && deck.cards.isNotEmpty(), "cards.json loads")

        // Shape
        for (p in deck.pages) {
            val cs = AlbumData.cards(p.id)
            if (p.gold) {
                check(cs.size == 12 && cs.all { it.tier == CardTier.l }, "${p.id}: 12 legendary cards")
            } else {
                check(cs.size == 24, "${p.id}: 24 cards (got ${cs.size})")
                for ((t, n) in listOf(CardTier.c to 12, CardTier.u to 8, CardTier.r to 4)) {
                    check(cs.count { it.tier == t } == n, "${p.id}: $n ${t.title} cards")
                }
                check(p.wing != null, "${p.id}: cover room exists")
                check(ludusWorlds.any { it.subject == p.world }, "${p.id}: world ${p.world} exists")
            }
        }
        check(deck.cards.map { it.id }.toSet().size == deck.cards.size, "card ids are unique")
        check(deck.cards.map { it.name }.toSet().size == deck.cards.size, "card names are unique")
        check(deck.cards.all { AlbumData.page(it.page) != null }, "every card's page exists")

        // Questions
        val jokes = listOf("pizza", "robot", "robots", "video game", "spaghetti", "hamsters", "chocolate", "cheese", "cake",
            "ice cream", "snowmen", "movies", "dinosaurs'", "socks", "trampoline", "microwave", "racing cars",
            "super-strong", "sandcastles", "kangaroos", "hat", "bicycles", "traffic lights", "jack and jill",
            "snowstorm", "pizza queen", "toes", "animals", "hansel and gretel", "crayons", "butterflies")
        val british = listOf("colour", "favourite", "theatre", "centre", "practis", "woollen", "labour", "traveller",
            "kilometre", "harbour", "grey", "full stop", "spun round", "metre", "neighbour", "organis", "realis")
        val thumbIDs = wingFurnishings.values.flatten().map { it.id }.toSet()
        val wonders = setOf("pyramid", "gardens", "zeus", "temple", "mausoleum", "colossus", "lighthouse",
            "pantheon", "wall", "stonehenge", "machu", "petra")
        fun validArt(s: String): Boolean {
            CardArtSpec.drawable(s)?.let { return it }
            val v = s.drop(2)
            return when (s.take(2)) {
                "e:", "n:", "m:" -> v.isNotEmpty()
                // (Android: an SF Symbol name is valid when the album draws it — a shape or one of its own)
                "s:" -> ShapeArt.sides.containsKey(v) || v in albumSymbols
                "i:" -> LudusImages.bitmap(v) != null
                "t:" -> v in thumbIDs
                "w:" -> v in wonders
                else -> false
            }
        }
        for (c in deck.cards) {
            check(validArt(c.art), "${c.id}: art ${c.art}")
            check(c.w.isNotEmpty(), "${c.id}: at least one wrong choice")
            // later bands show 4 choices: 3 wrong ones unless only a few answers make sense
            check(c.closed || c.w.size >= 3, "${c.id}: 3 wrong choices (or marked closed)")
            // no joke wrong answers up front (young players see only the first), at most one light one
            val texts = c.w.map { it.text.lowercase() }
            val funny = texts.filter { t -> jokes.any { Album.names(t, it) } }
            check(!(texts.firstOrNull()?.let { t -> jokes.any { Album.names(t, it) } } ?: false), "${c.id}: first wrong choice is a joke")
            check(funny.size <= 1, "${c.id}: more than one joke choice")
            // American English
            val all = (listOf(c.name, c.fact, c.q, c.a.text) + c.w.map { it.text }).joinToString(" ").lowercase()
            for (b in british) if (all.contains(b)) fails.add("${c.id}: British spelling \"$b\"")
            check(c.w.none { it.text == c.a.text || (it.pic == c.a.pic && it.pic.isNotEmpty()) }, "${c.id}: answer not among the wrong choices")
            check(c.w.map { it.text }.toSet().size == c.w.size, "${c.id}: wrong choices are distinct")
            for (ch in listOf(c.a) + c.w) if (ch.pic.isNotEmpty()) check(validArt(ch.pic), "${c.id}: choice art ${ch.pic}")
            // Picture choices: a pre-reader answers from pictures. Every non-legendary card has at least
            // two picture choices — and the two a young child is dealt (the answer and the first wrong
            // one) are both pictures — unless it is marked abstract, which only a rare or legendary
            // card may be. Pictures within a card are all different.
            val pics = (listOf(c.a) + c.w).map { it.pic }.filter { it.isNotEmpty() }
            if (!c.abstract) {
                check(c.tier == CardTier.l || pics.size >= 2, "${c.id}: at least two picture choices")
                check(c.tier == CardTier.l || (c.a.pic.isNotEmpty() && !(c.w.firstOrNull()?.pic?.isEmpty() ?: true)), "${c.id}: the first two choices dealt are pictures")
            } else {
                check(c.tier == CardTier.r || c.tier == CardTier.l, "${c.id}: only rare or legendary cards may be abstract")
            }
            check(pics.toSet().size == pics.size, "${c.id}: picture choices are all different")
            check(c.q.endsWith("?") || c.q.endsWith("…"), "${c.id}: question ends with ? or …")
            // Swift `String.count` (graphemes)
            check(c.fact.isNotEmpty() && graphemes(c.fact) <= 210, "${c.id}: fact length")
            // the answer mustn't be given away by the question: either it's a picture-only choice (the
            // label is hidden when the question names it), or the question names every choice
            val named = Album.names(c.q, c.a.text)
            check(!named || c.a.pic.isNotEmpty() || c.w.all { Album.names(c.q, it.text) }, "${c.id}: question gives the answer away")
        }

        // Roman numeral cards: "What number is (the Roman numeral) X?" → its value
        for (c in deck.cards) if (c.q.startsWith("What number is")) {
            val numeral = c.q.replace("What number is the Roman numeral ", "").replace("What number is ", "").replace("?", "")
            check(romanValue(numeral) == c.a.text.toIntOrNull(), "${c.id}: $numeral = ${c.a.text}")
            check(c.w.none { it.text.toIntOrNull() == romanValue(numeral) }, "${c.id}: no distractor equals $numeral")
        }
        // Sums: "What is a + b?" / "What is a × b?"
        for (c in deck.cards) if (c.q.startsWith("What is ") && (c.q.contains("+") || c.q.contains("×"))) {
            val parts = c.q.drop(8).dropLast(1).split(" ").filter { it.isNotEmpty() }
            val a = parts.getOrNull(0)?.toIntOrNull()
            val b = parts.getOrNull(2)?.toIntOrNull()
            if (parts.size == 3 && a != null && b != null) {
                val v = if (parts[1] == "+") a + b else a * b
                check(c.a.text.toIntOrNull() == v, "${c.id}: $a ${parts[1]} $b = $v")
            } else fails.add("${c.id}: couldn't parse the sum")
        }
        // Flags: "Which is the flag of X?" → GeoData's flag for X (and the distractors' names match their flags)
        for (c in deck.cards) if (c.q.startsWith("Which is the flag of")) {
            val name = c.q.replace("Which is the flag of the ", "").replace("Which is the flag of ", "").replace("?", "")
            val geo = Geo.countries.firstOrNull { it.name == name }
            check(geo != null, "${c.id}: $name is in GeoData")
            check(c.a.pic == "e:" + (geo?.flag ?: "?") && c.art == c.a.pic, "${c.id}: flag of $name")
            for (w in c.w) check(Geo.countries.firstOrNull { it.name == w.text }?.let { "e:" + it.flag } == w.pic, "${c.id}: ${w.text}'s flag")
        }
        // Flag pictures used anywhere as choices name the right country
        for (c in deck.cards) for (ch in listOf(c.a) + c.w) {
            val g = Geo.countries.firstOrNull { "e:" + it.flag == ch.pic } ?: continue
            check(ch.text == g.name || ch.text.contains("(${g.name})") || (ch.text == "Gaul (France)" && g.name == "France") ||
                (ch.text == "Britain" && g.name == "United Kingdom"), "${c.id}: ${ch.text} shows ${g.name}'s flag")
        }

        // Signatures: one per game, every game covered, on the game's own world page
        val sigs = HashMap<String, String>()
        for (c in deck.cards) c.sig?.let { s -> check(sigs[s] == null, "$s: one signature card"); sigs[s] = c.id }
        for (w in ludusWorlds) for (g in w.games) {
            val id = g.game?.rawValue ?: continue
            val c = sigs[id]?.let { AlbumData.card(it) }
            check(c != null, "$id: has a signature card")
            check(c?.pageInfo?.world == w.subject, "$id: signature card is on the ${w.subject} page")
        }

        // Pacing
        val silver = deck.cards.filter { !it.gold }.sumOf { it.price }
        val gold = deck.cards.filter { it.gold }.sumOf { it.price }
        val perPage = silver / maxOf(1, AlbumData.silverPages.size)
        val day = LudusEconomy.silverPerDay.toDouble()
        print("ALBUM SELFCHECK pacing: $silver silver for the 8 pages ($perPage a page ≈ ${String.format(Locale.US, "%.1f", perPage / day)} days at ${LudusEconomy.silverPerDay}/day), $gold gold for the Wonders")
        check((perPage / day) in 3.5..5.5, "a page takes about 4–5 days")
        check(deck.cards.filter { it.tier == CardTier.c }.all { it.price == 40 } && deck.cards.filter { it.tier == CardTier.u }.all { it.price == 70 } &&
            deck.cards.filter { it.tier == CardTier.r }.all { it.price == 120 }, "prices: common 40, uncommon 70, rare 120")

        // Frontier pay, by the level: every level pays exactly its purse, whatever perLevel is, in whole
        // coins that never run ahead of the answers
        for (n in 1..40) {
            for ((lv, best, purse) in listOf(Triple(3, 3, 12), Triple(4, 3, 12), Triple(2, 5, 6))) {
                val shares = (1..n).map { LudusEconomy.pay(it, n, lv, best) }
                check(shares.sum() == purse, "pay: $n answers at level $lv (best $best) pay $purse")
                check(shares.all { it >= 0 && it <= maxOf(1, (purse + n - 1) / n) }, "pay: shares of $purse over $n are even")
            }
        }
        check(LudusEconomy.climbBonus(6, 5) == 10 && LudusEconomy.climbBonus(4, 5) == 5, "pay: +10 new best level, else +5")

        // Tarnish schedule
        val now = nowDate()
        check(Album.look(CardState(got = now, gilded = now - 6 * 86_400)) == CardLook.gold, "bright for 7 days")
        check(Album.look(CardState(got = now, gilded = now - 8 * 86_400)) == CardLook.tarnished, "tarnished after 7 days")
        check(Album.look(CardState(got = now, gilded = now - 13 * 86_400, reviews = 1)) == CardLook.gold, "one polish: 14 days")
        check(Album.shineDays(10) == 60.0, "spacing caps at 60 days")

        // Migration against a scratch store
        val scratch = LudusDefaults("ludus.selfcheck.migrate")
        scratch.clear()
        run {
            val d = scratch
            d.set(LudusStore.denariiKey, 999)
            d.prefs.edit().putStringSet("ludus_villa_owned", setOf("fountain", "wing_library")).apply()
            d.set("ludus_villa_place_dog", "[0.4,0.7]")
            d.set(LudusEconomy.spentAureiKey, 7)
            d.set(LudusProgress.levelKey("ballista"), 5)
            d.set(LudusStore.bestKey("ballista"), 321)
            Album.migrate(d, "selfcheck")
            check(d.integer(LudusStore.denariiKey) == 999, "migration: a bigger old bank is kept")
            check(!d.has("ludus_villa_owned") && !d.has("ludus_villa_place_dog"), "migration: villa keys gone")
            check(!d.has(LudusEconomy.spentAureiKey), "migration: gold spending reset")
            check(d.integer(LudusProgress.levelKey("ballista")) == 5 && d.integer(LudusStore.bestKey("ballista")) == 321,
                "migration: levels and bests untouched")
            val s = Album.load(d)
            check(s.cards["num_line"]?.gilded != null && s.cards.size == 1, "migration: the laurel's signature card, gilded")
            check(s.welcome == true, "migration: welcome card pending")
            d.set(LudusStore.denariiKey, 50)
            check(!Album.migrate(d, "selfcheck") && d.integer(LudusStore.denariiKey) == 50, "migration runs once")
        }
        scratch.clear()
        run {
            val d = scratch
            d.set(LudusStore.denariiKey, 35)
            Album.migrate(d, "selfcheck")
            check(d.integer(LudusStore.denariiKey) == Album.starterPurse, "migration: a small bank tops up to the starter purse")
        }
        scratch.clear()

        // A run with no right answer (start, then quit) doesn't count as a game for the stall
        val runs = Album.runs
        LudusStore.award(0)
        check(Album.runs == runs, "a run with no coins doesn't restock the stall")

        // Every page is named as its world's place on the map
        for (p in AlbumData.silverPages) {
            check(p.place?.name == p.title, "${p.id}: page title ${p.title} matches the map (${p.place?.name ?: "?"})")
        }
        val pictured = deck.cards.count { c -> (listOf(c.a) + c.w).all { it.pic.isNotEmpty() } }
        print("ALBUM SELFCHECK $pictured of ${deck.cards.size} cards have a picture on every choice")

        // Laurel gifts: a won game's signature card arrives (grey, flagged new); one already bought
        // brings another card from the same page instead; each game gives once.
        run {
            val saved = Album.load()
            val book = AlbumBook()
            val w = ludusWorlds.firstOrNull { it.games.isNotEmpty() }
            val g = w?.games?.firstOrNull { it.game != null }
            val id = g?.game?.rawValue
            val sig = id?.let { AlbumData.signature(it) }
            if (g != null && id != null && sig != null) {
                val lk = LudusProgress.levelKey(id)
                val oldLevel = LudusStore.defaults.integer(lk)
                // every other game counts as already given, so only this one's laurel is new
                val others = HashMap<String, String>()
                for (x in ludusWorlds.flatMap { it.games }) { val gid = x.game?.rawValue; if (gid != null && gid != id) others[gid] = "given" }
                Album.store(AlbumSave(giftFor = others))
                LudusStore.defaults.set(lk, g.goal.won)
                book.refresh()
                check(book.owns(sig.id) && book.pendingGifts.contains(sig) && book.justGiven.contains(sig), "gift: the laurel brings ${sig.id}")
                book.refresh()
                check(book.pendingGifts.count { it == sig } == 1, "gift: given only once")
                Album.store(AlbumSave(giftFor = others, cards = mapOf(sig.id to CardState(got = nowDate()))))
                book.refresh()
                check(book.pendingGifts.size == 1 && book.pendingGifts.firstOrNull()?.page == sig.page && book.pendingGifts.firstOrNull() != sig,
                    "gift: a bought signature card → another card from its page")
                LudusStore.defaults.set(lk, oldLevel)
            }
            Album.store(saved)
        }

        // Whole-word naming
        check(!Album.names("In Caesar's code, what does A become?", "C") && Album.names("Which is the flag of Japan?", "Japan"),
            "whole-word naming")

        print("ALBUM SELFCHECK ${deck.cards.size} cards on ${deck.pages.size} pages")
        for (f in fails) print("ALBUM SELFCHECK FAIL: $f")
        print("ALBUM SELFCHECK " + (if (fails.isEmpty()) "PASS" else "FAIL (${fails.size})"))
    }

    /** Value of a Roman numeral (subtractive pairs allowed), null if it isn't one. */
    fun romanValue(s: String): Int? {
        val v = mapOf('I' to 1, 'V' to 5, 'X' to 10, 'L' to 50, 'C' to 100, 'D' to 500, 'M' to 1000)
        val ds = s.mapNotNull { v[it] }
        if (ds.isEmpty() || ds.size != s.length) return null
        var total = 0
        for ((i, d) in ds.withIndex()) total += if (i + 1 < ds.size && ds[i + 1] > d) -d else d
        return total
    }

    /** LUDUS_ALBUM=empty|starter|half|full|tarnish — sets the current player's album (once per launch). */
    fun seed(mode: String) {
        val cards = LinkedHashMap<String, CardState>()
        val now = nowDate()
        val silver = AlbumData.deck.cards.filter { !it.gold }
        when (mode) {
            "starter" -> for ((i, c) in silver.filter { it.tier == CardTier.c }.take(6).withIndex()) {
                cards[c.id] = CardState(got = now, gilded = if (i < 3) now else null)
            }
            "half", "tarnish" -> {
                for ((i, c) in silver.withIndex()) {
                    if (!(i % 2 == 0 || i % 5 == 1)) continue
                    val old = mode == "tarnish" && i % 3 == 0
                    cards[c.id] = CardState(got = now, gilded = if (i % 7 == 3) null else now - (if (old) 20 * 86_400 else 0))
                }
                for (c in AlbumData.cards("wonders").take(3)) cards[c.id] = CardState(got = now, gilded = now)
            }
            "full" -> for (c in AlbumData.deck.cards) cards[c.id] = CardState(got = now, gilded = now)
            else -> {}
        }
        // laurels already won count as given (a seeded album doesn't open on gift reveals);
        // LUDUS_GIFT=<game id> leaves that game's gift due, to show the game-over gift and its reveal
        val given = LinkedHashMap<String, String>()
        for (g in ludusWorlds.flatMap { it.games }) g.game?.rawValue?.let { given[it] = "seeded" }
        LudusDebug.env("LUDUS_GIFT")?.let { g ->
            given.remove(g)
            val won = GameID.of(g)?.spec?.goal?.won ?: 3
            LudusStore.defaults.set(LudusProgress.levelKey(g), maxOf(LudusStore.defaults.integer(LudusProgress.levelKey(g)), won))
        }
        Album.store(AlbumSave(cards = cards, introHeard = true, giftFor = given))
        LudusStore.defaults.set(Album.versionKey, Album.economyVersion)
    }

    /** LUDUS_MIGRATE_DEMO=1: puts an old villa save in the current player's store (version 1), so the
     *  next launch step migrates it and shows the welcome card. */
    fun seedOldVilla() {
        val d = LudusStore.defaults
        d.set(Album.versionKey, 0)
        d.remove(Album.saveKey)
        d.set(LudusStore.denariiKey, 1234)
        d.prefs.edit().putStringSet("ludus_villa_owned", setOf("fountain", "dog", "wing_library", "lib_lamp")).apply()
        d.set(LudusEconomy.spentAureiKey, 4)
        for (id in listOf("ballista", "flagFrenzy", "echoCave", "polyphemus")) d.set(LudusProgress.levelKey(id), 4)
        d.set("ludus_prizes", "[{\"name\":\"Pick tonight's dinner\",\"emoji\":\"🍝\",\"cost\":200,\"silver\":true}]")
    }
}
