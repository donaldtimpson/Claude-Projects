import SwiftUI

// MARK: - The Album — where the arcade's silver goes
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
// Content: Resources/Album/cards.json (pages + cards), so a new page ships as data. Per-player state:
// `ludus_album` (JSON) in the player's store. Games finished: `ludus_runs` (LudusStore.award bumps it).

// MARK: Content

struct AlbumChoice: Hashable {
    let text: String
    let pic: String           // art spec (see CardArt) or "" for a word/number choice
}

enum CardTier: String, Decodable {
    case c, u, r, l
    var name: String { ["c": "Common", "u": "Uncommon", "r": "Rare", "l": "Legendary"][rawValue] ?? "" }
}

struct AlbumCard: Decodable, Identifiable, Hashable {
    let id: String
    let page: String
    let tier: CardTier
    let name: String
    let art: String
    let fact: String
    let q: String
    let a: AlbumChoice
    let w: [AlbumChoice]
    let sig: String?          // the game (GameID raw value) this card is the signature of
    let closed: Bool          // only two (or three) answers make sense: fewer wrong choices allowed
    let abstract: Bool        // a rare/legendary question about names only: word-only choices allowed

    enum K: String, CodingKey { case id, page, tier, name, art, fact, q, a, w, sig, closed, abstract }
    init(from d: Decoder) throws {
        let c = try d.container(keyedBy: K.self)
        id = try c.decode(String.self, forKey: .id)
        page = try c.decode(String.self, forKey: .page)
        tier = try c.decode(CardTier.self, forKey: .tier)
        name = try c.decode(String.self, forKey: .name)
        art = try c.decode(String.self, forKey: .art)
        fact = try c.decode(String.self, forKey: .fact)
        q = try c.decode(String.self, forKey: .q)
        func pair(_ a: [String]) -> AlbumChoice { AlbumChoice(text: a.first ?? "", pic: a.count > 1 ? a[1] : "") }
        a = pair(try c.decode([String].self, forKey: .a))
        w = try c.decode([[String]].self, forKey: .w).map(pair)
        sig = try c.decodeIfPresent(String.self, forKey: .sig)
        closed = try c.decodeIfPresent(Bool.self, forKey: .closed) ?? false
        abstract = try c.decodeIfPresent(Bool.self, forKey: .abstract) ?? false
    }

    var gold: Bool { tier == .l }
    var price: Int { AlbumData.deck.prices[tier.rawValue] ?? 40 }
    var pageInfo: AlbumPage? { AlbumData.page(page) }
}

struct AlbumPage: Decodable, Identifiable, Hashable {
    let id: String
    let title: String
    let latin: String
    let world: String         // LudusWorld.subject ("" for the Wonders page)
    let cover: String         // the wing whose room is the cover ("wonders" = the gold hall)
    var gold: Bool { id == "wonders" }
    var wing: VillaWing? { villaWings.first { $0.id == cover } }
    /// The world's place on the map (its seal art is `Seal<key>`); nil for the Wonders.
    var place: WorldPlace? { worldPlaces[world] }
}

struct AlbumDeck: Decodable {
    let version: Int
    let prices: [String: Int]
    let pages: [AlbumPage]
    let cards: [AlbumCard]
}

enum AlbumData {
    static let deck: AlbumDeck = {
        guard let url = Bundle.main.url(forResource: "cards", withExtension: "json"),
              let data = try? Data(contentsOf: url),
              let d = try? JSONDecoder().decode(AlbumDeck.self, from: data) else {
            assertionFailure("Album: cards.json missing or malformed")
            return AlbumDeck(version: 0, prices: [:], pages: [], cards: [])
        }
        return d
    }()
    static let byID: [String: AlbumCard] = Dictionary(deck.cards.map { ($0.id, $0) }, uniquingKeysWith: { a, _ in a })
    static func card(_ id: String) -> AlbumCard? { byID[id] }
    static func page(_ id: String) -> AlbumPage? { deck.pages.first { $0.id == id } }
    static func cards(on page: String) -> [AlbumCard] { deck.cards.filter { $0.page == page } }
    /// The eight silver pages (not the Wonders).
    static var silverPages: [AlbumPage] { deck.pages.filter { !$0.gold } }
    static var wonders: AlbumPage? { deck.pages.first { $0.gold } }
    static func signature(of game: String) -> AlbumCard? { deck.cards.first { $0.sig == game } }
}

// MARK: Per-player state

struct CardState: Codable, Hashable {
    var got: Date
    var gilded: Date?          // nil = still grey
    var reviews = 0            // polishes so far (spaces the next tarnish)
    var missRun: Int?          // missed while this many games had been played: try again after the next one
    var gift: Bool?            // arrived free with a laurel
}

/// How a card looks: not yours yet, grey (bought, not answered), gold, tarnished — and `fresh`, a
/// card for sale on the stall (silver frame, full colour).
enum CardLook { case empty, grey, gold, tarnished, fresh }

struct AlbumSave: Codable {
    var cards: [String: CardState] = [:]
    var stall: [String] = []           // the three cards on offer (a bought one stays as "sold")
    var stallRun = -1                  // the run count the stall was stocked at
    var goal: String?                  // a card id, or "prize:<id>"
    var welcome: Bool?                 // show "Your villa became an album" once
    var introHeard: Bool?              // the album has explained itself (spoken, first visit)
    var giftFor: [String: String]?     // game id → the card its laurel brought (nil = not set up yet)
    var giftsNew: [String]?            // laurel gifts not yet revealed (the album opens on them)
}

enum Album {
    static let saveKey = "ludus_album"
    static let runsKey = "ludus_runs"
    static let versionKey = "ludus_economy_version"
    static let economyVersion = 2

    /// Games finished by this player (bumped by `LudusStore.award` at the end of every run).
    static var runs: Int { LudusStore.defaults.integer(forKey: runsKey) }

    static func load(_ d: UserDefaults = LudusStore.defaults) -> AlbumSave {
        d.data(forKey: saveKey).flatMap { try? JSONDecoder().decode(AlbumSave.self, from: $0) } ?? AlbumSave()
    }
    static func store(_ s: AlbumSave, _ d: UserDefaults = LudusStore.defaults) {
        if let data = try? JSONEncoder().encode(s) { d.set(data, forKey: saveKey) }
    }

    /// Days a freshly polished card stays bright: 7, 14, 28, then 56–60.
    static func shineDays(reviews: Int) -> Double { min(60, 7 * pow(2, Double(max(0, reviews)))) }

    static func look(_ st: CardState?, now: Date = Date()) -> CardLook {
        guard let st else { return .empty }
        guard let g = st.gilded else { return .grey }
        return now.timeIntervalSince(g) > shineDays(reviews: st.reviews) * 86_400 ? .tarnished : .gold
    }

    /// Silver paid for each card polished.
    static let polishPay = 2

    /// Whether `text` names `word` as a whole word (or phrase): "the flag of Japan?" names "Japan",
    /// but "Caesar's code" doesn't name "C".
    static func names(_ text: String, _ word: String) -> Bool {
        guard !word.isEmpty else { return false }
        let pattern = "(?<![A-Za-z0-9])" + NSRegularExpression.escapedPattern(for: word) + "(?![A-Za-z0-9])"
        return text.range(of: pattern, options: .regularExpression) != nil
    }

    /// How many choices a question shows: 2 while a child is new to the arcade, then 3, then 4.
    static var choiceCount: Int {
        let l = LudusEconomy.laurels
        return l < 4 ? 2 : (l < 20 ? 3 : 4)
    }
}

// MARK: - The album book (one per screen; reads and writes the current player's save)

@MainActor
final class AlbumBook: ObservableObject {
    @Published private(set) var save: AlbumSave
    @Published private(set) var denarii: Int = LudusStore.denarii
    @Published private(set) var aurei: Int = LudusEconomy.aurei

    init() {
        save = Album.load()
        refresh()
    }

    /// Cards a laurel brought during this book's life (the game-over card shows them).
    @Published private(set) var justGiven: [AlbumCard] = []

    func refresh() {
        save = Album.load()
        let given = grantLaurelGifts()
        if !given.isEmpty { justGiven = given }
        stock()
        denarii = LudusStore.denarii
        aurei = LudusEconomy.aurei
    }

    private func commit() {
        Album.store(save)
        denarii = LudusStore.denarii
        aurei = LudusEconomy.aurei
    }

    // MARK: Reading

    func state(_ id: String) -> CardState? { save.cards[id] }
    func look(_ id: String) -> CardLook { Album.look(save.cards[id]) }
    func owns(_ id: String) -> Bool { save.cards[id] != nil }

    /// Cards on a page that are gilded (bright or tarnished) — what furnishes its cover.
    func gildedCount(_ page: String) -> Int {
        AlbumData.cards(on: page).filter { [.gold, .tarnished].contains(look($0.id)) }.count
    }
    func ownedCount(_ page: String) -> Int { AlbumData.cards(on: page).filter { owns($0.id) }.count }
    var greyCards: [AlbumCard] { AlbumData.deck.cards.filter { look($0.id) == .grey } }
    var tarnished: [AlbumCard] { AlbumData.deck.cards.filter { look($0.id) == .tarnished } }
    var stallCards: [AlbumCard] { save.stall.compactMap(AlbumData.card) }

    func canTry(_ id: String) -> Bool {
        guard let m = save.cards[id]?.missRun else { return true }
        return Album.runs > m
    }

    func canAfford(_ c: AlbumCard) -> Bool { c.gold ? aurei >= c.price : denarii >= c.price }
    func need(_ c: AlbumCard) -> Int { max(0, c.price - (c.gold ? aurei : denarii)) }

    // MARK: Buying

    @discardableResult
    func buy(_ c: AlbumCard) -> Bool {
        guard !owns(c.id), canAfford(c) else { return false }
        if c.gold { LudusEconomy.spendAurei(c.price) } else { LudusEconomy.spendDenarii(c.price) }
        save.cards[c.id] = CardState(got: Date())
        if save.goal == c.id { save.goal = nil }
        commit()
        return true
    }

    // MARK: Answering — gilding a grey card, or polishing a tarnished one

    /// Records an answer. Returns true when the card changed (gilded or polished).
    @discardableResult
    func answer(_ c: AlbumCard, right: Bool) -> Bool {
        guard var st = save.cards[c.id] else { return false }
        let wasLook = Album.look(st)
        if right {
            if wasLook == .tarnished { st.reviews += 1 }
            st.gilded = Date(); st.missRun = nil
        } else if wasLook == .grey {
            st.missRun = Album.runs
        }
        save.cards[c.id] = st
        commit()
        return right
    }

    /// A few coins for a polishing round.
    func payPolish(_ n: Int) {
        guard n > 0 else { return }
        LudusStore.defaults.set(LudusStore.denarii + n, forKey: LudusStore.denariiKey)
        commit()
    }

    // MARK: Saving goal (one at a time: a card or a prize)

    var goal: String? { save.goal }
    func setGoal(_ id: String?) { save.goal = id; commit() }

    // MARK: The stall

    /// Restocks after every game: three fresh cards (the saving goal stays put). Within one game's
    /// worth, a bought card stays on the stall as "sold".
    func stock(force: Bool = false) {
        let runs = Album.runs
        let unowned = AlbumData.deck.cards.filter { !$0.gold && !owns($0.id) }
        guard force || save.stallRun != runs || save.stall.isEmpty else { return }
        var keep: [String] = []
        if let g = save.goal, save.stall.contains(g), !owns(g) { keep = [g] }
        var pool = unowned.filter { !keep.contains($0.id) }
        func pick(_ from: [AlbumCard]) -> AlbumCard? {
            // cheaper cards come up more often, so there's usually something within reach
            let weights: [Double] = from.map { c -> Double in c.tier == .c ? 3 : (c.tier == .u ? 2 : 1.2) }
            let total = weights.reduce(0.0, +)
            guard total > 0 else { return nil }
            var r = Double.random(in: 0..<total)
            for (c, w) in zip(from, weights) { if r < w { return c }; r -= w }
            return from.last
        }
        var picks: [AlbumCard] = []
        // 1) the page the child is furthest into (finishing pages feels great), 2) another page, 3) any
        let pages = AlbumData.silverPages.map(\.id).filter { p in pool.contains { $0.page == p } }
        let focus = pages.max { ownedCount($0) < ownedCount($1) } ?? pages.first
        var sources: [[AlbumCard]] = []
        if let f = focus { sources.append(pool.filter { $0.page == f }) }
        if let other = pages.filter({ $0 != focus }).randomElement() { sources.append(pool.filter { $0.page == other }) }
        sources.append(pool)
        for src in sources where keep.count + picks.count < 3 {
            let avail = src.filter { c in !picks.contains(c) }
            if let c = pick(avail) { picks.append(c); pool.removeAll { $0 == c } }
        }
        while keep.count + picks.count < 3, let c = pick(pool) { picks.append(c); pool.removeAll { $0 == c } }
        // If nothing on offer is affordable, swap the last pick for the cheapest card left (if any).
        let all = keep + picks.map(\.id)
        if !all.compactMap(AlbumData.card).contains(where: { $0.price <= max(LudusStore.denarii, AlbumData.deck.prices["c"] ?? 40) }),
           let cheap = pool.filter({ $0.tier == .c }).randomElement(), !picks.isEmpty {
            picks[picks.count - 1] = cheap
        }
        save.stall = (keep + picks.map(\.id)).shuffled()
        save.stallRun = runs
        Album.store(save)
    }

    // MARK: Laurel gifts — winning a game brings its signature card (grey, ready to gild)

    //
    // Granted when the game-over card appears (the shell's goal hook builds an AlbumBook, whose
    // refresh runs this), so the gift is shown right there; the album opens on it next time
    // (`giftsNew`). If the child already bought that game's card, the laurel brings the cheapest card
    // still missing from the same page instead.

    /// Grants any laurel gifts due. Returns the newly given cards.
    @discardableResult
    func grantLaurelGifts() -> [AlbumCard] {
        let wonGames = ludusWorlds.flatMap(\.games).filter(\.won).compactMap { $0.game?.rawValue }
        var given: [String: String]
        if let g = save.giftFor {
            given = g
        } else {
            // First time this bookkeeping runs: games already won whose card is owned have had their
            // gift (or the migration's gilded card); a won game whose card is missing gets it below.
            given = [:]
            for id in wonGames { if let c = AlbumData.signature(of: id), save.cards[c.id] != nil { given[id] = c.id } }
        }
        var new: [AlbumCard] = []
        for id in wonGames where given[id] == nil {
            guard let sig = AlbumData.signature(of: id) else { continue }
            var card: AlbumCard? = sig
            if owns(sig.id) {
                card = AlbumData.cards(on: sig.page).filter { !owns($0.id) && !new.contains($0) }
                    .min { ($0.price, $0.id) < ($1.price, $1.id) }
            }
            given[id] = card?.id ?? sig.id
            guard let c = card else { continue }
            save.cards[c.id] = CardState(got: Date(), gift: true)
            new.append(c)
        }
        let changed = save.giftFor != given || !new.isEmpty
        save.giftFor = given
        if !new.isEmpty {
            save.giftsNew = (save.giftsNew ?? []) + new.map(\.id)
        }
        if changed { Album.store(save) }
        return new
    }

    /// Laurel gifts the child hasn't been shown yet.
    var pendingGifts: [AlbumCard] { (save.giftsNew ?? []).compactMap(AlbumData.card) }
    func giftsShown() {
        guard save.giftsNew != nil else { return }
        save.giftsNew = nil; Album.store(save)
    }

    // MARK: The one-time "your villa became an album" card

    var welcomePending: Bool { save.welcome == true }
    func dismissWelcome() { save.welcome = nil; Album.store(save) }
    var introHeard: Bool { save.introHeard == true }
    func heardIntro() { save.introHeard = true; Album.store(save) }
}

// MARK: - Migration (economy version 2): the Villa becomes the Album
//
// Once per player: the villa's things and its coins are reset (laurels, levels and best scores are
// untouched), the child gets a starter purse and — for every game they hold a laurel in — that game's
// signature card, already gilded. Each player's prize list is merged into one family list.

extension Album {
    static let starterPurse = 400

    @MainActor
    static func migrateAll() {
        var ids = LudusProfiles.shared.all.map(\.id)
        if ids.isEmpty { ids = [LudusProfiles.firstID] }
        for id in ids { migrate(LudusProfiles.defaults(for: id), playerID: id) }
    }

    @discardableResult
    static func migrate(_ d: UserDefaults, playerID: String) -> Bool {
        guard d.integer(forKey: versionKey) < economyVersion else { return false }
        let keys = d.dictionaryRepresentation().keys
        let villaKeys = keys.filter { $0.hasPrefix("ludus_villa_") }
        var levels: [String: Int] = [:]
        for w in ludusWorlds { for g in w.games { if let id = g.game?.rawValue {
            levels[id] = d.integer(forKey: LudusProgress.levelKey(id))
        } } }
        let played = d.integer(forKey: LudusStore.denariiKey) > 0 || !villaKeys.isEmpty
            || d.object(forKey: spentAureiKeyCompat) != nil || levels.values.contains { $0 > 0 }

        // Prizes first (they live in the player's store before v2).
        PrizeBook.mergeLegacy(from: d, playerID: playerID)

        for k in villaKeys { d.removeObject(forKey: k) }
        d.removeObject(forKey: spentAureiKeyCompat)       // the villa's gold purchases are refunded
        if played {
            d.set(max(starterPurse, d.integer(forKey: LudusStore.denariiKey)), forKey: LudusStore.denariiKey)
            var s = load(d)
            let now = Date()
            for w in ludusWorlds { for g in w.games {
                guard let id = g.game?.rawValue, (levels[id] ?? 0) >= g.goal.won,
                      let c = AlbumData.signature(of: id) else { continue }
                s.cards[c.id] = CardState(got: now, gilded: now)
            } }
            s.welcome = true
            store(s, d)
        }
        d.set(economyVersion, forKey: versionKey)
        return true
    }
    private static var spentAureiKeyCompat: String { LudusEconomy.spentAureiKey }
}
