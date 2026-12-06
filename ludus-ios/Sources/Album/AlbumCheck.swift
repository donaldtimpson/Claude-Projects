import SwiftUI

// MARK: - LUDUS_SELFCHECK for the Album, and DEBUG album states
//
// The self-check brute-checks cards.json: shape (8 pages × 24 + 12 Wonders, tiers 12/8/4), unique ids,
// every answer distinct from its distractors, every picture spec valid (wing drawings exist, assets
// exist), one signature card per game, Roman numerals and sums worked out, flag answers matching
// GeoData, pacing. It also runs the stall, the tarnish schedule, frontier pay and the migration
// against a scratch store. Prints "ALBUM SELFCHECK …" lines; the last one says PASS or FAIL.

#if DEBUG
enum AlbumCheck {
    @MainActor
    static func run() {
        var fails: [String] = []
        func check(_ ok: Bool, _ what: String) { if !ok { fails.append(what) } }
        let deck = AlbumData.deck
        check(deck.version >= 1 && !deck.cards.isEmpty, "cards.json loads")

        // Shape
        for p in deck.pages {
            let cs = AlbumData.cards(on: p.id)
            if p.gold {
                check(cs.count == 12 && cs.allSatisfy { $0.tier == .l }, "\(p.id): 12 legendary cards")
            } else {
                check(cs.count == 24, "\(p.id): 24 cards (got \(cs.count))")
                for (t, n) in [(CardTier.c, 12), (.u, 8), (.r, 4)] {
                    check(cs.filter { $0.tier == t }.count == n, "\(p.id): \(n) \(t.name) cards")
                }
                check(p.wing != nil, "\(p.id): cover room exists")
                check(ludusWorlds.contains { $0.subject == p.world }, "\(p.id): world \(p.world) exists")
            }
        }
        check(Set(deck.cards.map(\.id)).count == deck.cards.count, "card ids are unique")
        check(Set(deck.cards.map(\.name)).count == deck.cards.count, "card names are unique")
        check(deck.cards.allSatisfy { AlbumData.page($0.page) != nil }, "every card's page exists")

        // Questions
        let jokes = ["pizza", "robot", "robots", "video game", "spaghetti", "hamsters", "chocolate", "cheese", "cake",
                     "ice cream", "snowmen", "movies", "dinosaurs'", "socks", "trampoline", "microwave", "racing cars",
                     "super-strong", "sandcastles", "kangaroos", "hat", "bicycles", "traffic lights", "jack and jill",
                     "snowstorm", "pizza queen", "toes", "animals", "hansel and gretel", "crayons", "butterflies"]
        let british = ["colour", "favourite", "theatre", "centre", "practis", "woollen", "labour", "traveller",
                       "kilometre", "harbour", "grey", "full stop", "spun round", "metre", "neighbour", "organis", "realis"]
        let thumbIDs = Set(wingFurnishings.values.flatMap { $0 }.map(\.id))
        let wonders: Set<String> = ["pyramid", "gardens", "zeus", "temple", "mausoleum", "colossus", "lighthouse",
                                    "pantheon", "wall", "stonehenge", "machu", "petra"]
        func validArt(_ s: String) -> Bool {
            if let ok = CardArt.drawable(s) { return ok }
            let v = String(s.dropFirst(2))
            switch s.prefix(2) {
            case "e:", "n:", "m:": return !v.isEmpty
            case "s:": return UIImage(systemName: v) != nil
            case "i:": return UIImage(named: v) != nil
            case "t:": return thumbIDs.contains(v)
            case "w:": return wonders.contains(v)
            default: return false
            }
        }
        for c in deck.cards {
            check(validArt(c.art), "\(c.id): art \(c.art)")
            check(!c.w.isEmpty, "\(c.id): at least one wrong choice")
            // later bands show 4 choices: 3 wrong ones unless only a few answers make sense
            check(c.closed || c.w.count >= 3, "\(c.id): 3 wrong choices (or marked closed)")
            // no joke wrong answers up front (young players see only the first), at most one light one
            let texts = c.w.map { $0.text.lowercased() }
            let funny = texts.filter { t in jokes.contains { Album.names(t, $0) } }
            check(!(texts.first.map { t in jokes.contains { Album.names(t, $0) } } ?? false), "\(c.id): first wrong choice is a joke")
            check(funny.count <= 1, "\(c.id): more than one joke choice")
            // American English
            let all = ([c.name, c.fact, c.q, c.a.text] + c.w.map(\.text)).joined(separator: " ").lowercased()
            for b in british where all.contains(b) { fails.append("\(c.id): British spelling \"\(b)\"") }
            check(!c.w.contains { $0.text == c.a.text || ($0.pic == c.a.pic && !$0.pic.isEmpty) }, "\(c.id): answer not among the wrong choices")
            check(Set(c.w.map(\.text)).count == c.w.count, "\(c.id): wrong choices are distinct")
            for ch in [c.a] + c.w where !ch.pic.isEmpty { check(validArt(ch.pic), "\(c.id): choice art \(ch.pic)") }
            // Picture choices: a pre-reader answers from pictures. Every non-legendary card has at least
            // two picture choices — and the two a young child is dealt (the answer and the first wrong
            // one) are both pictures — unless it is marked abstract, which only a rare or legendary
            // card may be. Pictures within a card are all different.
            let pics = ([c.a] + c.w).map(\.pic).filter { !$0.isEmpty }
            if !c.abstract {
                check(c.tier == .l || pics.count >= 2, "\(c.id): at least two picture choices")
                check(c.tier == .l || (!c.a.pic.isEmpty && !(c.w.first?.pic.isEmpty ?? true)), "\(c.id): the first two choices dealt are pictures")
            } else {
                check(c.tier == .r || c.tier == .l, "\(c.id): only rare or legendary cards may be abstract")
            }
            check(Set(pics).count == pics.count, "\(c.id): picture choices are all different")
            check(c.q.hasSuffix("?") || c.q.hasSuffix("…"), "\(c.id): question ends with ? or …")
            check(!c.fact.isEmpty && c.fact.count <= 210, "\(c.id): fact length")
            // the answer must not be given away by the question
            // the answer mustn't be given away by the question: either it's a picture-only choice (the
            // label is hidden when the question names it), or the question names every choice
            let named = Album.names(c.q, c.a.text)
            check(!named || !c.a.pic.isEmpty || c.w.allSatisfy { Album.names(c.q, $0.text) }, "\(c.id): question gives the answer away")
        }

        // Roman numeral cards: "What number is (the Roman numeral) X?" → its value
        for c in deck.cards where c.q.hasPrefix("What number is") {
            let numeral = c.q.replacingOccurrences(of: "What number is the Roman numeral ", with: "")
                .replacingOccurrences(of: "What number is ", with: "").replacingOccurrences(of: "?", with: "")
            check(romanValue(numeral) == Int(c.a.text), "\(c.id): \(numeral) = \(c.a.text)")
            check(!c.w.contains { Int($0.text) == romanValue(numeral) }, "\(c.id): no distractor equals \(numeral)")
        }
        // Sums: "What is a + b?" / "What is a × b?"
        for c in deck.cards where c.q.hasPrefix("What is ") && (c.q.contains("+") || c.q.contains("×")) {
            let parts = c.q.dropFirst(8).dropLast().split(separator: " ")
            if parts.count == 3, let a = Int(parts[0]), let b = Int(parts[2]) {
                let v = parts[1] == "+" ? a + b : a * b
                check(Int(c.a.text) == v, "\(c.id): \(a) \(parts[1]) \(b) = \(v)")
            } else { fails.append("\(c.id): couldn't parse the sum") }
        }
        // Flags: "Which is the flag of X?" → GeoData's flag for X (and the distractors' names match their flags)
        for c in deck.cards where c.q.hasPrefix("Which is the flag of") {
            let name = c.q.replacingOccurrences(of: "Which is the flag of the ", with: "")
                .replacingOccurrences(of: "Which is the flag of ", with: "").replacingOccurrences(of: "?", with: "")
            let geo = Geo.countries.first { $0.name == name }
            check(geo != nil, "\(c.id): \(name) is in GeoData")
            check(c.a.pic == "e:" + (geo?.flag ?? "?") && c.art == c.a.pic, "\(c.id): flag of \(name)")
            for w in c.w { check(Geo.countries.first { $0.name == w.text }.map { "e:" + $0.flag } == w.pic, "\(c.id): \(w.text)'s flag") }
        }
        // Flag pictures used anywhere as choices name the right country
        for c in deck.cards { for ch in [c.a] + c.w {
            if let g = Geo.countries.first(where: { "e:" + $0.flag == ch.pic }) {
                check(ch.text == g.name || ch.text.contains("(\(g.name))") || (ch.text == "Gaul (France)" && g.name == "France")
                      || (ch.text == "Britain" && g.name == "United Kingdom"), "\(c.id): \(ch.text) shows \(g.name)'s flag")
            }
        } }

        // Signatures: one per game, every game covered, on the game's own world page
        var sigs: [String: String] = [:]
        for c in deck.cards { if let s = c.sig { check(sigs[s] == nil, "\(s): one signature card"); sigs[s] = c.id } }
        for w in ludusWorlds { for g in w.games { if let id = g.game?.rawValue {
            let c = sigs[id].flatMap(AlbumData.card)
            check(c != nil, "\(id): has a signature card")
            check(c?.pageInfo?.world == w.subject, "\(id): signature card is on the \(w.subject) page")
        } } }

        // Pacing
        let silver = deck.cards.filter { !$0.gold }.reduce(0) { $0 + $1.price }
        let gold = deck.cards.filter(\.gold).reduce(0) { $0 + $1.price }
        let perPage = silver / max(1, AlbumData.silverPages.count)
        let day = Double(LudusEconomy.silverPerDay)
        print("ALBUM SELFCHECK pacing: \(silver) silver for the 8 pages (\(perPage) a page ≈ \(String(format: "%.1f", Double(perPage) / day)) days at \(LudusEconomy.silverPerDay)/day), \(gold) gold for the Wonders")
        check((3.5...5.5).contains(Double(perPage) / day), "a page takes about 4–5 days")
        check(deck.cards.filter { $0.tier == .c }.allSatisfy { $0.price == 40 } && deck.cards.filter { $0.tier == .u }.allSatisfy { $0.price == 70 }
              && deck.cards.filter { $0.tier == .r }.allSatisfy { $0.price == 120 }, "prices: common 40, uncommon 70, rare 120")

        // Frontier pay, by the level: every level pays exactly its purse, whatever perLevel is, in whole
        // coins that never run ahead of the answers
        for n in 1...40 {
            for (lv, best, purse) in [(3, 3, 12), (4, 3, 12), (2, 5, 6)] {
                let shares = (1...n).map { LudusEconomy.pay(answer: $0, of: n, level: lv, best: best) }
                check(shares.reduce(0, +) == purse, "pay: \(n) answers at level \(lv) (best \(best)) pay \(purse)")
                check(shares.allSatisfy { $0 >= 0 && $0 <= max(1, (purse + n - 1) / n) }, "pay: shares of \(purse) over \(n) are even")
            }
        }
        check(LudusEconomy.climbBonus(level: 6, best: 5) == 10 && LudusEconomy.climbBonus(level: 4, best: 5) == 5, "pay: +10 new best level, else +5")

        // Tarnish schedule
        let now = Date()
        check(Album.look(CardState(got: now, gilded: now.addingTimeInterval(-6 * 86_400))) == .gold, "bright for 7 days")
        check(Album.look(CardState(got: now, gilded: now.addingTimeInterval(-8 * 86_400))) == .tarnished, "tarnished after 7 days")
        check(Album.look(CardState(got: now, gilded: now.addingTimeInterval(-13 * 86_400), reviews: 1)) == .gold, "one polish: 14 days")
        check(Album.shineDays(reviews: 10) == 60, "spacing caps at 60 days")

        // Migration against a scratch store
        let name = "ludus.selfcheck.migrate"
        UserDefaults.standard.removePersistentDomain(forName: name)
        if let d = UserDefaults(suiteName: name) {
            d.set(999, forKey: LudusStore.denariiKey)
            d.set(["fountain", "wing_library"], forKey: "ludus_villa_owned")
            d.set([0.4, 0.7], forKey: "ludus_villa_place_dog")
            d.set(7, forKey: LudusEconomy.spentAureiKey)
            d.set(5, forKey: LudusProgress.levelKey("ballista"))
            d.set(321, forKey: LudusStore.bestKey("ballista"))
            Album.migrate(d, playerID: "selfcheck")
            check(d.integer(forKey: LudusStore.denariiKey) == 999, "migration: a bigger old bank is kept")
            check(d.object(forKey: "ludus_villa_owned") == nil && d.object(forKey: "ludus_villa_place_dog") == nil, "migration: villa keys gone")
            check(d.object(forKey: LudusEconomy.spentAureiKey) == nil, "migration: gold spending reset")
            check(d.integer(forKey: LudusProgress.levelKey("ballista")) == 5 && d.integer(forKey: LudusStore.bestKey("ballista")) == 321,
                  "migration: levels and bests untouched")
            let s = Album.load(d)
            check(s.cards["num_line"]?.gilded != nil && s.cards.count == 1, "migration: the laurel's signature card, gilded")
            check(s.welcome == true, "migration: welcome card pending")
            d.set(50, forKey: LudusStore.denariiKey)
            check(!Album.migrate(d, playerID: "selfcheck") && d.integer(forKey: LudusStore.denariiKey) == 50, "migration runs once")
        }
        UserDefaults.standard.removePersistentDomain(forName: name)
        if let d = UserDefaults(suiteName: name) {
            d.set(35, forKey: LudusStore.denariiKey)
            Album.migrate(d, playerID: "selfcheck")
            check(d.integer(forKey: LudusStore.denariiKey) == Album.starterPurse, "migration: a small bank tops up to the starter purse")
        }
        UserDefaults.standard.removePersistentDomain(forName: name)

        // A run with no right answer (start, then quit) doesn't count as a game for the stall
        let runs = Album.runs
        LudusStore.award(0)
        check(Album.runs == runs, "a run with no coins doesn't restock the stall")

        // Every page is named as its world's place on the map
        for p in AlbumData.silverPages {
            check(p.place?.name == p.title, "\(p.id): page title \(p.title) matches the map (\(p.place?.name ?? "?"))")
        }
        let pictured = deck.cards.filter { c in ([c.a] + c.w).allSatisfy { !$0.pic.isEmpty } }.count
        print("ALBUM SELFCHECK \(pictured) of \(deck.cards.count) cards have a picture on every choice")

        // Laurel gifts: a won game's signature card arrives (grey, flagged new); one already bought
        // brings another card from the same page instead; each game gives once.
        do {
            let saved = Album.load()
            let book = AlbumBook()
            if let w = ludusWorlds.first(where: { !$0.games.isEmpty }), let g = w.games.first(where: { $0.game != nil }),
               let id = g.game?.rawValue, let sig = AlbumData.signature(of: id) {
                let lk = LudusProgress.levelKey(id)
                let oldLevel = LudusStore.defaults.integer(forKey: lk)
                // every other game counts as already given, so only this one's laurel is new
                var others: [String: String] = [:]
                for x in ludusWorlds.flatMap(\.games) { if let gid = x.game?.rawValue, gid != id { others[gid] = "given" } }
                var s = AlbumSave(); s.giftFor = others
                Album.store(s)
                LudusStore.defaults.set(g.goal.won, forKey: lk)
                book.refresh()
                check(book.owns(sig.id) && book.pendingGifts.contains(sig) && book.justGiven.contains(sig), "gift: the laurel brings \(sig.id)")
                book.refresh()
                check(book.pendingGifts.filter { $0 == sig }.count == 1, "gift: given only once")
                var s2 = AlbumSave(); s2.giftFor = others; s2.cards[sig.id] = CardState(got: Date())
                Album.store(s2)
                book.refresh()
                check(book.pendingGifts.count == 1 && book.pendingGifts.first?.page == sig.page && book.pendingGifts.first != sig,
                      "gift: a bought signature card → another card from its page")
                LudusStore.defaults.set(oldLevel, forKey: lk)
            }
            Album.store(saved)
        }

        // Whole-word naming
        check(!Album.names("In Caesar's code, what does A become?", "C") && Album.names("Which is the flag of Japan?", "Japan"),
              "whole-word naming")

        print("ALBUM SELFCHECK \(deck.cards.count) cards on \(deck.pages.count) pages")
        for f in fails { print("ALBUM SELFCHECK FAIL: \(f)") }
        print("ALBUM SELFCHECK " + (fails.isEmpty ? "PASS" : "FAIL (\(fails.count))"))
    }

    /// Value of a Roman numeral (subtractive pairs allowed), nil if it isn't one.
    static func romanValue(_ s: String) -> Int? {
        let v: [Character: Int] = ["I": 1, "V": 5, "X": 10, "L": 50, "C": 100, "D": 500, "M": 1000]
        let ds = s.compactMap { v[$0] }
        guard !ds.isEmpty, ds.count == s.count else { return nil }
        var total = 0
        for (i, d) in ds.enumerated() { total += (i + 1 < ds.count && ds[i + 1] > d) ? -d : d }
        return total
    }

    /// LUDUS_ALBUM=empty|starter|half|full|tarnish — sets the current player's album (once per launch).
    @MainActor
    static func seed(_ mode: String) {
        var s = AlbumSave()
        let now = Date()
        let silver = AlbumData.deck.cards.filter { !$0.gold }
        switch mode {
        case "starter":
            for (i, c) in silver.filter({ $0.tier == .c }).prefix(6).enumerated() {
                s.cards[c.id] = CardState(got: now, gilded: i < 3 ? now : nil)
            }
        case "half", "tarnish":
            for (i, c) in silver.enumerated() where i % 2 == 0 || i % 5 == 1 {
                let old = mode == "tarnish" && i % 3 == 0
                s.cards[c.id] = CardState(got: now, gilded: i % 7 == 3 ? nil : now.addingTimeInterval(old ? -20 * 86_400 : 0))
            }
            for c in AlbumData.cards(on: "wonders").prefix(3) { s.cards[c.id] = CardState(got: now, gilded: now) }
        case "full":
            for c in AlbumData.deck.cards { s.cards[c.id] = CardState(got: now, gilded: now) }
        default: break
        }
        s.introHeard = true
        // laurels already won count as given (a seeded album doesn't open on gift reveals);
        // LUDUS_GIFT=<game id> leaves that game's gift due, to show the game-over gift and its reveal
        var given: [String: String] = [:]
        for g in ludusWorlds.flatMap(\.games) { if let id = g.game?.rawValue { given[id] = "seeded" } }
        if let g = ProcessInfo.processInfo.environment["LUDUS_GIFT"] {
            given[g] = nil
            let won = GameID(rawValue: g)?.spec?.goal.won ?? 3
            LudusStore.defaults.set(max(LudusStore.defaults.integer(forKey: LudusProgress.levelKey(g)), won), forKey: LudusProgress.levelKey(g))
        }
        s.giftFor = given
        Album.store(s)
        LudusStore.defaults.set(Album.economyVersion, forKey: Album.versionKey)
    }

    /// LUDUS_MIGRATE_DEMO=1: puts an old villa save in the current player's store (version 1), so the
    /// next launch step migrates it and shows the welcome card.
    @MainActor
    static func seedOldVilla() {
        let d = LudusStore.defaults
        d.set(0, forKey: Album.versionKey)
        d.removeObject(forKey: Album.saveKey)
        d.set(1234, forKey: LudusStore.denariiKey)
        d.set(["fountain", "dog", "wing_library", "lib_lamp"], forKey: "ludus_villa_owned")
        d.set(4, forKey: LudusEconomy.spentAureiKey)
        for id in ["ballista", "flagFrenzy", "echoCave", "polyphemus"] { d.set(4, forKey: LudusProgress.levelKey(id)) }
        let legacy = [["name": "Pick tonight's dinner", "emoji": "🍝", "cost": 200, "silver": true] as [String: Any]]
        d.set(try? JSONSerialization.data(withJSONObject: legacy), forKey: "ludus_prizes")
    }
}
#endif
