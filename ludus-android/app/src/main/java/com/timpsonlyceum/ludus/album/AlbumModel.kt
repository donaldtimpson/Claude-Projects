package com.timpsonlyceum.ludus.album

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.timpsonlyceum.ludus.core.AlbumRuns
import com.timpsonlyceum.ludus.core.Ludus
import com.timpsonlyceum.ludus.core.LudusDefaults
import com.timpsonlyceum.ludus.core.LudusEconomy
import com.timpsonlyceum.ludus.core.LudusProfiles
import com.timpsonlyceum.ludus.core.LudusProgress
import com.timpsonlyceum.ludus.core.LudusStore
import com.timpsonlyceum.ludus.core.Main
import com.timpsonlyceum.ludus.core.WorldPlace
import com.timpsonlyceum.ludus.core.ludusWorlds
import com.timpsonlyceum.ludus.core.worldPlaces
import com.timpsonlyceum.ludus.villa.VillaWing
import com.timpsonlyceum.ludus.villa.villaWings
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.random.Random

// MARK: - The Album — where the arcade's silver goes (AlbumModel.swift)
//
// Coins buy picture-fact CARDS. Eight world pages of 24 (one per world, each with that world's room
// as its cover) and a Wonders page bought with gold. Cards come from a three-card MARKET STALL that
// restocks after every game: always face up, priced in plain silver, no packs, no odds, no duplicates.
//
// A bought card is GREY (a silver frame, its picture in pencil) until the child answers its question —
// spoken, with picture choices (2 for young players, up to 4 later). A right answer GILDS it. A miss
// shows the answer, costs nothing, and the card can be tried again after the next game.
//
// Gilded cards slowly TARNISH (7 days, then 14, 28… up to 60 between polishes — spaced review). One
// right answer polishes a card. Tarnish never takes anything away: a tarnished card still counts for
// its page and its cover; polishing is a little "polish 5" round that pays a few coins.
//
// Content: assets/Album/cards.json (pages + cards), so a new page ships as data. Per-player state:
// `ludus_album` (JSON) in the player's store. Games finished: `ludus_runs` (LudusStore.award bumps it).
//
// Dates are seconds since 1970 (Swift's `Date`s, as plain numbers).

// MARK: Content

data class AlbumChoice(val text: String, val pic: String)   // art spec (see CardArt) or "" for a word/number choice

enum class CardTier(val rawValue: String) {
    c("c"), u("u"), r("r"), l("l");

    val title: String get() = mapOf("c" to "Common", "u" to "Uncommon", "r" to "Rare", "l" to "Legendary")[rawValue] ?: ""

    companion object {
        fun of(s: String): CardTier = entries.firstOrNull { it.rawValue == s } ?: c
    }
}

data class AlbumCard(
    val id: String,
    val page: String,
    val tier: CardTier,
    val name: String,
    val art: String,
    val fact: String,
    val q: String,
    val a: AlbumChoice,
    val w: List<AlbumChoice>,
    val sig: String?,          // the game (GameID raw value) this card is the signature of
    val closed: Boolean,       // only two (or three) answers make sense: fewer wrong choices allowed
    val abstract: Boolean,     // a rare/legendary question about names only: word-only choices allowed
) {
    val gold: Boolean get() = tier == CardTier.l
    val price: Int get() = AlbumData.deck.prices[tier.rawValue] ?: 40
    val pageInfo: AlbumPage? get() = AlbumData.page(page)
}

data class AlbumPage(
    val id: String,
    val title: String,
    val latin: String,
    val world: String,         // LudusWorld.subject ("" for the Wonders page)
    val cover: String,         // the wing whose room is the cover ("wonders" = the gold hall)
) {
    val gold: Boolean get() = id == "wonders"
    val wing: VillaWing? get() = villaWings.firstOrNull { it.id == cover }
    /** The world's place on the map (its seal art is `Seal<key>`); null for the Wonders. */
    val place: WorldPlace? get() = worldPlaces[world]
}

class AlbumDeck(val version: Int, val prices: Map<String, Int>, val pages: List<AlbumPage>, val cards: List<AlbumCard>)

object AlbumData {
    val deck: AlbumDeck by lazy {
        runCatching {
            val text = Ludus.context.assets.open("Album/cards.json").bufferedReader().use { it.readText() }
            val root = Json.parseToJsonElement(text).jsonObject
            fun pair(a: JsonArray): AlbumChoice =
                AlbumChoice(a.getOrNull(0)?.jsonPrimitive?.content ?: "", if (a.size > 1) a[1].jsonPrimitive.content else "")
            fun str(o: JsonObject, k: String) = o[k]!!.jsonPrimitive.content
            AlbumDeck(
                version = root["version"]!!.jsonPrimitive.int,
                prices = root["prices"]!!.jsonObject.mapValues { it.value.jsonPrimitive.int },
                pages = root["pages"]!!.jsonArray.map { p ->
                    val o = p.jsonObject
                    AlbumPage(str(o, "id"), str(o, "title"), str(o, "latin"), str(o, "world"), str(o, "cover"))
                },
                cards = root["cards"]!!.jsonArray.map { e ->
                    val o = e.jsonObject
                    AlbumCard(
                        id = str(o, "id"), page = str(o, "page"), tier = CardTier.of(str(o, "tier")),
                        name = str(o, "name"), art = str(o, "art"), fact = str(o, "fact"), q = str(o, "q"),
                        a = pair(o["a"]!!.jsonArray), w = o["w"]!!.jsonArray.map { pair(it.jsonArray) },
                        sig = o["sig"]?.jsonPrimitive?.content,
                        closed = o["closed"]?.jsonPrimitive?.booleanOrNull ?: false,
                        abstract = o["abstract"]?.jsonPrimitive?.booleanOrNull ?: false,
                    )
                },
            )
        }.getOrElse {
            com.timpsonlyceum.ludus.core.LudusDebug.log("Album: cards.json missing or malformed: $it")
            AlbumDeck(0, emptyMap(), emptyList(), emptyList())
        }
    }
    val byID: Map<String, AlbumCard> by lazy {
        val m = LinkedHashMap<String, AlbumCard>()
        for (c in deck.cards) if (c.id !in m) m[c.id] = c
        m
    }
    fun card(id: String): AlbumCard? = byID[id]
    fun page(id: String): AlbumPage? = deck.pages.firstOrNull { it.id == id }
    fun cards(on: String): List<AlbumCard> = deck.cards.filter { it.page == on }
    /** The eight silver pages (not the Wonders). */
    val silverPages: List<AlbumPage> get() = deck.pages.filter { !it.gold }
    val wonders: AlbumPage? get() = deck.pages.firstOrNull { it.gold }
    fun signature(of: String): AlbumCard? = deck.cards.firstOrNull { it.sig == of }
}

// MARK: Per-player state

@Serializable
data class CardState(
    val got: Double,
    val gilded: Double? = null,         // null = still grey
    val reviews: Int = 0,               // polishes so far (spaces the next tarnish)
    val missRun: Int? = null,           // missed while this many games had been played: try again after the next one
    val gift: Boolean? = null,          // arrived free with a laurel
)

/** How a card looks: not yours yet, grey (bought, not answered), gold, tarnished — and `fresh`, a
 *  card for sale on the stall (silver frame, full colour). */
enum class CardLook { empty, grey, gold, tarnished, fresh }

@Serializable
data class AlbumSave(
    val cards: Map<String, CardState> = emptyMap(),
    val stall: List<String> = emptyList(),        // the three cards on offer (a bought one stays as "sold")
    val stallRun: Int = -1,                        // the run count the stall was stocked at
    val goal: String? = null,                      // a card id, or "prize:<id>"
    val welcome: Boolean? = null,                  // show "Your villa became an album" once
    val introHeard: Boolean? = null,               // the album has explained itself (spoken, first visit)
    val giftFor: Map<String, String>? = null,      // game id → the card its laurel brought (null = not set up yet)
    val giftsNew: List<String>? = null,            // laurel gifts not yet revealed (the album opens on them)
)

/** Seconds since 1970 (Swift `Date()`). */
internal fun nowDate(): Double = Main.wallMillis() / 1000.0

object Album {
    const val saveKey = "ludus_album"
    const val runsKey = AlbumRuns.runsKey
    const val versionKey = AlbumRuns.versionKey
    const val economyVersion = AlbumRuns.economyVersion

    internal val json = Json { ignoreUnknownKeys = true }

    /** Games finished by this player (bumped by `LudusStore.award` at the end of every run). */
    val runs: Int get() = AlbumRuns.runs

    fun load(d: LudusDefaults = LudusStore.defaults): AlbumSave =
        d.string(saveKey)?.let { runCatching { json.decodeFromString(AlbumSave.serializer(), it) }.getOrNull() } ?: AlbumSave()

    fun store(s: AlbumSave, d: LudusDefaults = LudusStore.defaults) {
        d.set(saveKey, json.encodeToString(AlbumSave.serializer(), s))
    }

    /** Days a freshly polished card stays bright: 7, 14, 28, then 56–60. */
    fun shineDays(reviews: Int): Double = min(60.0, 7 * 2.0.pow(max(0, reviews).toDouble()))

    fun look(st: CardState?, now: Double = nowDate()): CardLook {
        if (st == null) return CardLook.empty
        val g = st.gilded ?: return CardLook.grey
        return if (now - g > shineDays(st.reviews) * 86_400) CardLook.tarnished else CardLook.gold
    }

    /** Silver paid for each card polished. */
    const val polishPay = 2

    /** Whether `text` names `word` as a whole word (or phrase): "the flag of Japan?" names "Japan",
     *  but "Caesar's code" doesn't name "C". */
    fun names(text: String, word: String): Boolean {
        if (word.isEmpty()) return false
        val pattern = "(?<![A-Za-z0-9])" + Regex.escape(word) + "(?![A-Za-z0-9])"
        return Regex(pattern).containsMatchIn(text)
    }

    /** How many choices a question shows: 2 while a child is new to the arcade, then 3, then 4. */
    val choiceCount: Int
        get() {
            val l = LudusEconomy.laurels
            return if (l < 4) 2 else (if (l < 20) 3 else 4)
        }

    // MARK: Migration (economy version 2): the Villa becomes the Album
    //
    // Once per player: the villa's things and its coins are reset (laurels, levels and best scores are
    // untouched), the child gets a starter purse and — for every game they hold a laurel in — that game's
    // signature card, already gilded. Each player's prize list is merged into one family list.

    const val starterPurse = 400

    fun migrateAll() {
        var ids = LudusProfiles.all.map { it.id }
        if (ids.isEmpty()) ids = listOf(LudusProfiles.firstID)
        for (id in ids) migrate(LudusProfiles.defaults(id), id)
    }

    fun migrate(d: LudusDefaults, playerID: String): Boolean {
        if (d.integer(versionKey) >= economyVersion) return false
        val villaKeys = d.keys.filter { it.startsWith("ludus_villa_") }
        val levels = HashMap<String, Int>()
        for (w in ludusWorlds) for (g in w.games) g.game?.rawValue?.let { levels[it] = d.integer(LudusProgress.levelKey(it)) }
        val played = d.integer(LudusStore.denariiKey) > 0 || villaKeys.isNotEmpty() ||
            d.has(LudusEconomy.spentAureiKey) || levels.values.any { it > 0 }

        // Prizes first (they live in the player's store before v2).
        PrizeBook.mergeLegacy(d, playerID)

        for (k in villaKeys) d.remove(k)
        d.remove(LudusEconomy.spentAureiKey)       // the villa's gold purchases are refunded
        if (played) {
            d.set(LudusStore.denariiKey, max(starterPurse, d.integer(LudusStore.denariiKey)))
            val s = load(d)
            val cards = s.cards.toMutableMap()
            val now = nowDate()
            for (w in ludusWorlds) for (g in w.games) {
                val id = g.game?.rawValue ?: continue
                if ((levels[id] ?: 0) < g.goal.won) continue
                val c = AlbumData.signature(id) ?: continue
                cards[c.id] = CardState(got = now, gilded = now)
            }
            store(s.copy(cards = cards, welcome = true), d)
        }
        d.set(versionKey, economyVersion)
        return true
    }
}

// MARK: - The album book (one per screen; reads and writes the current player's save)

class AlbumBook {
    var save: AlbumSave by mutableStateOf(Album.load())
        private set
    var denarii: Int by mutableIntStateOf(LudusStore.denarii)
        private set
    var aurei: Int by mutableIntStateOf(LudusEconomy.aurei)
        private set
    /** Cards a laurel brought during this book's life (the game-over card shows them). */
    var justGiven: List<AlbumCard> by mutableStateOf(emptyList())
        private set

    init { refresh() }

    fun refresh() {
        save = Album.load()
        val given = grantLaurelGifts()
        if (given.isNotEmpty()) justGiven = given
        stock()
        denarii = LudusStore.denarii
        aurei = LudusEconomy.aurei
    }

    private fun commit() {
        Album.store(save)
        denarii = LudusStore.denarii
        aurei = LudusEconomy.aurei
    }

    // MARK: Reading

    fun state(id: String): CardState? = save.cards[id]
    fun look(id: String): CardLook = Album.look(save.cards[id])
    fun owns(id: String): Boolean = save.cards[id] != null

    /** Cards on a page that are gilded (bright or tarnished) — what furnishes its cover. */
    fun gildedCount(page: String): Int = AlbumData.cards(page).count { look(it.id) == CardLook.gold || look(it.id) == CardLook.tarnished }
    fun ownedCount(page: String): Int = AlbumData.cards(page).count { owns(it.id) }
    val greyCards: List<AlbumCard> get() = AlbumData.deck.cards.filter { look(it.id) == CardLook.grey }
    val tarnished: List<AlbumCard> get() = AlbumData.deck.cards.filter { look(it.id) == CardLook.tarnished }
    val stallCards: List<AlbumCard> get() = save.stall.mapNotNull { AlbumData.card(it) }

    fun canTry(id: String): Boolean {
        val m = save.cards[id]?.missRun ?: return true
        return Album.runs > m
    }

    fun canAfford(c: AlbumCard): Boolean = if (c.gold) aurei >= c.price else denarii >= c.price
    fun need(c: AlbumCard): Int = max(0, c.price - (if (c.gold) aurei else denarii))

    // MARK: Buying

    fun buy(c: AlbumCard): Boolean {
        if (owns(c.id) || !canAfford(c)) return false
        if (c.gold) LudusEconomy.spendAurei(c.price) else LudusEconomy.spendDenarii(c.price)
        save = save.copy(cards = save.cards + (c.id to CardState(got = nowDate())), goal = if (save.goal == c.id) null else save.goal)
        commit()
        return true
    }

    // MARK: Answering — gilding a grey card, or polishing a tarnished one

    /** Records an answer. Returns true when the card changed (gilded or polished). */
    fun answer(c: AlbumCard, right: Boolean): Boolean {
        var st = save.cards[c.id] ?: return false
        val wasLook = Album.look(st)
        if (right) {
            if (wasLook == CardLook.tarnished) st = st.copy(reviews = st.reviews + 1)
            st = st.copy(gilded = nowDate(), missRun = null)
        } else if (wasLook == CardLook.grey) {
            st = st.copy(missRun = Album.runs)
        }
        save = save.copy(cards = save.cards + (c.id to st))
        commit()
        return right
    }

    /** A few coins for a polishing round. */
    fun payPolish(n: Int) {
        if (n <= 0) return
        LudusStore.defaults.set(LudusStore.denariiKey, LudusStore.denarii + n)
        commit()
    }

    // MARK: Saving goal (one at a time: a card or a prize)

    val goal: String? get() = save.goal
    fun setGoal(id: String?) { save = save.copy(goal = id); commit() }

    // MARK: The stall

    /** Restocks after every game: three fresh cards (the saving goal stays put). Within one game's
     *  worth, a bought card stays on the stall as "sold". */
    fun stock(force: Boolean = false) {
        val runs = Album.runs
        val unowned = AlbumData.deck.cards.filter { !it.gold && !owns(it.id) }
        if (!(force || save.stallRun != runs || save.stall.isEmpty())) return
        var keep: List<String> = emptyList()
        val g = save.goal
        if (g != null && save.stall.contains(g) && !owns(g)) keep = listOf(g)
        val pool = unowned.filter { it.id !in keep }.toMutableList()
        fun pick(from: List<AlbumCard>): AlbumCard? {
            // cheaper cards come up more often, so there's usually something within reach
            val weights = from.map { c -> if (c.tier == CardTier.c) 3.0 else (if (c.tier == CardTier.u) 2.0 else 1.2) }
            val total = weights.sum()
            if (total <= 0) return null
            var r = Random.nextDouble(0.0, total)
            for ((i, c) in from.withIndex()) { if (r < weights[i]) return c; r -= weights[i] }
            return from.lastOrNull()
        }
        val picks = ArrayList<AlbumCard>()
        // 1) the page the child is furthest into (finishing pages feels great), 2) another page, 3) any
        val pages = AlbumData.silverPages.map { it.id }.filter { p -> pool.any { it.page == p } }
        val focus = pages.maxByOrNull { ownedCount(it) } ?: pages.firstOrNull()
        val sources = ArrayList<List<AlbumCard>>()
        if (focus != null) sources.add(pool.filter { it.page == focus })
        pages.filter { it != focus }.randomOrNull()?.let { other -> sources.add(pool.filter { it.page == other }) }
        sources.add(pool.toList())
        for (src in sources) {
            if (keep.size + picks.size >= 3) break
            val avail = src.filter { it !in picks }
            pick(avail)?.let { c -> picks.add(c); pool.removeAll { it == c } }
        }
        while (keep.size + picks.size < 3) {
            val c = pick(pool) ?: break
            picks.add(c); pool.removeAll { it == c }
        }
        // If nothing on offer is affordable, swap the last pick for the cheapest card left (if any).
        val all = keep + picks.map { it.id }
        val reach = max(LudusStore.denarii, AlbumData.deck.prices["c"] ?: 40)
        if (all.mapNotNull { AlbumData.card(it) }.none { it.price <= reach }) {
            val cheap = pool.filter { it.tier == CardTier.c }.randomOrNull()
            if (cheap != null && picks.isNotEmpty()) picks[picks.size - 1] = cheap
        }
        save = save.copy(stall = (keep + picks.map { it.id }).shuffled(), stallRun = runs)
        Album.store(save)
    }

    // MARK: Laurel gifts — winning a game brings its signature card (grey, ready to gild)
    //
    // Granted when the game-over card appears (the shell's goal hook builds an AlbumBook, whose
    // refresh runs this), so the gift is shown right there; the album opens on it next time
    // (`giftsNew`). If the child already bought that game's card, the laurel brings the cheapest card
    // still missing from the same page instead.

    /** Grants any laurel gifts due. Returns the newly given cards. */
    fun grantLaurelGifts(): List<AlbumCard> {
        val wonGames = ludusWorlds.flatMap { it.games }.filter { it.won }.mapNotNull { it.game?.rawValue }
        val given: MutableMap<String, String>
        val g0 = save.giftFor
        if (g0 != null) {
            given = g0.toMutableMap()
        } else {
            // First time this bookkeeping runs: games already won whose card is owned have had their
            // gift (or the migration's gilded card); a won game whose card is missing gets it below.
            given = LinkedHashMap()
            for (id in wonGames) { val c = AlbumData.signature(id); if (c != null && save.cards[c.id] != null) given[id] = c.id }
        }
        val new = ArrayList<AlbumCard>()
        val cards = save.cards.toMutableMap()
        for (id in wonGames) {
            if (given[id] != null) continue
            val sig = AlbumData.signature(id) ?: continue
            var card: AlbumCard? = sig
            if (cards[sig.id] != null) {
                card = AlbumData.cards(sig.page).filter { cards[it.id] == null && it !in new }
                    .minWithOrNull(compareBy<AlbumCard> { it.price }.thenBy { it.id })
            }
            given[id] = card?.id ?: sig.id
            val c = card ?: continue
            cards[c.id] = CardState(got = nowDate(), gift = true)
            new.add(c)
        }
        val changed = save.giftFor != given || new.isNotEmpty()
        save = save.copy(
            cards = cards, giftFor = given,
            giftsNew = if (new.isNotEmpty()) (save.giftsNew ?: emptyList()) + new.map { it.id } else save.giftsNew,
        )
        if (changed) Album.store(save)
        return new
    }

    /** Laurel gifts the child hasn't been shown yet. */
    val pendingGifts: List<AlbumCard> get() = (save.giftsNew ?: emptyList()).mapNotNull { AlbumData.card(it) }
    fun giftsShown() {
        if (save.giftsNew == null) return
        save = save.copy(giftsNew = null); Album.store(save)
    }

    // MARK: The one-time "your villa became an album" card

    val welcomePending: Boolean get() = save.welcome == true
    fun dismissWelcome() { save = save.copy(welcome = null); Album.store(save) }
    val introHeard: Boolean get() = save.introHeard == true
    fun heardIntro() { save = save.copy(introHeard = true); Album.store(save) }
}
