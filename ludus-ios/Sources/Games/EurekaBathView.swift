import SwiftUI

// MARK: - Eureka! Archimedes' Bath (Vesuvius · Science — density, sinking & floating)
//
// Old Archimedes soaks in a Roman bath. Things arrive on the shelf above the water; the child
// PREDICTS — sink or float? — and the moment they answer, the thing drops in and does what it
// really would: a floater plunges, bobs and settles with the right share of itself underwater
// (that share = its density ÷ the liquid's), a sinker drifts down (slowly if it's only a little
// denser, fast if it's metal), trailing bubbles, and rests on the tiles. Every answer ends with
// one line of why. Five right in a row and Archimedes leaps out of the bath shouting "Eureka!"
// (and the water level drops — he was displacing it).
//
// Content kinds fade in by `tier` (all off `d`):
//   1    familiar, obvious things (rock sinks, rubber duck floats) — pictures, 2 choices
//   2.3  surprising ones (a big log floats, a tiny coin sinks, an apple floats, grapes sink)
//   3.2  pairs — "which one sinks?" — big-floater vs small-sinker: size doesn't decide
//   4.2  same material, different shape (clay lump sinks / clay boat floats; steel bolt / ship;
//        an orange with / without its peel; ebony — the wood that sinks)
//   5.0  very salty water (1.2 g/cm³): the egg and the potato now float, rock still sinks
//   6.0  "how much is underwater?" — cork ¼, pine ½, oak ¾, ice / candle 9/10
//   6.8  ordering by density: which floats highest / lowest of three
//   7.8  compute: mass and volume given → density → sink or float in water, oil, syrup, mercury
//   8.5  compute the density itself (3 choices)
//   9.2  the crown: mass and displaced water → is it pure gold (19.3 g/cm³)?
// No clock at any level. Every prompt is read aloud; 🔊 repeats it.
// LUDUS_SELFCHECK=1 generates thousands of rounds and checks every outcome against the physics
// (object density vs liquid density), every fraction, every computed number.

// MARK: Content

private enum EBArt: Equatable {
    case emoji(String)
    case duck, clayLump, clayBoat, peeledOrange, cork, marble, goldRing
    case block(UInt)          // a wooden block of this colour
    case cube(UInt)           // a test block (compute rounds)
}

private struct EBItem: Equatable {
    let name: String          // shown under it ("Rubber duck")
    let noun: String          // in sentences ("the rubber duck")
    let art: EBArt
    let rho: Double           // g/cm³ — the WHOLE object, air inside included
    var size: CGFloat = 1     // drawing scale (1 ≈ 60 pt)
    var why: String = ""      // one line: what it does in fresh water, and why
    var plural = false        // "the grapes sink", not "sinks"

    func does(_ verb: String) -> String { plural ? verb : verb + "s" }   // sink → sinks
    var itIs: String { plural ? "they're" : "it's" }
    var isAre: String { plural ? "are" : "is" }

    /// Drawn box (w, h) in points.
    var box: CGSize {
        let s = 74 * size
        switch art {
        case .emoji: return CGSize(width: s, height: s)
        case .duck: return CGSize(width: s, height: s * 0.86)
        case .clayLump: return CGSize(width: s, height: s * 0.62)
        case .clayBoat: return CGSize(width: s * 1.3, height: s * 0.5)
        case .peeledOrange, .marble, .goldRing: return CGSize(width: s * 0.9, height: s * 0.9)
        case .cork: return CGSize(width: s * 0.62, height: s * 0.78)
        case .block: return CGSize(width: s, height: s * 0.62)
        case .cube: return CGSize(width: s * 0.86, height: s * 0.86)
        }
    }
}

private enum EBLiquid: Equatable {
    case water, salty, oil, syrup, mercury
    var rho: Double {
        switch self {
        case .water: return 1.0
        case .salty: return 1.2      // saturated brine ≈ 1.2 (the Dead Sea is ≈ 1.24)
        case .oil: return 0.9        // cooking oil ≈ 0.91–0.93
        case .syrup: return 1.3      // corn / golden syrup ≈ 1.3–1.4
        case .mercury: return 13.5   // 13.53 at room temperature
        }
    }
    var name: String {
        switch self {
        case .water: return "water"
        case .salty: return "very salty water"
        case .oil: return "oil"
        case .syrup: return "syrup"
        case .mercury: return "mercury"
        }
    }
    var colors: (UInt, UInt, Double) {
        switch self {
        case .water: return (0x9ad8f2, 0x2f86b8, 0.52)
        case .salty: return (0xb6e8dc, 0x3c9f98, 0.58)
        case .oil: return (0xf5dc78, 0xc9962a, 0.68)
        case .syrup: return (0xc9782c, 0x6b2e0c, 0.84)
        case .mercury: return (0xeef0f3, 0x8a929c, 0.93)
        }
    }
    /// Archimedes stays in for water and brine; for anything else he climbs out onto a plank.
    var bathable: Bool { self == .water || self == .salty }
}

private enum EB {
    // Tier 0 — the obvious ones.
    static let rock = EBItem(name: "Rock", noun: "the rock", art: .emoji("🪨"), rho: 2.6, size: 0.95,
                             why: "A rock is heavy for its size — it sinks!")
    static let duck = EBItem(name: "Rubber duck", noun: "the rubber duck", art: .duck, rho: 0.12,
                             why: "A rubber duck is full of air — it floats!")
    static let key = EBItem(name: "Iron key", noun: "the iron key", art: .emoji("🗝️"), rho: 7.9, size: 0.9,
                            why: "Iron is heavy for its size — the key sinks!")
    static let anchor = EBItem(name: "Anchor", noun: "the anchor", art: .emoji("⚓"), rho: 7.9, size: 1.05,
                               why: "An iron anchor is made to sink — and it does!")
    static let ball = EBItem(name: "Ball", noun: "the ball", art: .emoji("⚽"), rho: 0.08,
                             why: "A ball is full of air — it floats!")
    static let leaf = EBItem(name: "Leaf", noun: "the leaf", art: .emoji("🍃"), rho: 0.3, size: 0.85,
                             why: "A leaf is light and thin — it floats!")
    static let feather = EBItem(name: "Feather", noun: "the feather", art: .emoji("🪶"), rho: 0.1, size: 0.9,
                                why: "A feather is light as air — it floats!")
    static let spoon = EBItem(name: "Metal spoon", noun: "the spoon", art: .emoji("🥄"), rho: 7.9, size: 0.9,
                              why: "A metal spoon is heavy for its size — it sinks!")
    static let boat = EBItem(name: "Toy boat", noun: "the toy boat", art: .emoji("⛵"), rho: 0.3, size: 1.05,
                             why: "Boats are made to float — and it does!")
    static let ice = EBItem(name: "Ice", noun: "the ice", art: .emoji("🧊"), rho: 0.917, size: 0.9,
                            why: "Ice is a little lighter than water — it floats!")
    static let balloon = EBItem(name: "Balloon", noun: "the balloon", art: .emoji("🎈"), rho: 0.02,
                                why: "A balloon is full of air — it floats!")
    static let brick = EBItem(name: "Brick", noun: "the brick", art: .emoji("🧱"), rho: 1.9, size: 0.9,
                              why: "A brick is heavy for its size — it sinks!")
    static let obviousSink = [rock, key, anchor, spoon, brick]
    static let obviousFloat = [duck, ball, leaf, feather, boat, balloon]

    // Tier 1 — surprises.
    static let log = EBItem(name: "Big log", noun: "the big log", art: .emoji("🪵"), rho: 0.6, size: 1.55,
                            why: "A big log floats — wood is lighter than the same amount of water.")
    static let coin = EBItem(name: "Tiny coin", noun: "the tiny coin", art: .emoji("🪙"), rho: 8.0, size: 0.5,
                             why: "Tiny, but metal is heavy for its size — the coin sinks.")
    static let apple = EBItem(name: "Apple", noun: "the apple", art: .emoji("🍎"), rho: 0.8, size: 0.85,
                              why: "An apple is about a quarter air — it floats!")
    static let grapes = EBItem(name: "Grapes", noun: "the grapes", art: .emoji("🍇"), rho: 1.08, size: 0.75,
                               why: "Grapes are a little denser than water — they sink.", plural: true)
    static let pumpkin = EBItem(name: "Big pumpkin", noun: "the big pumpkin", art: .emoji("🎃"), rho: 0.6, size: 1.4,
                                why: "A big pumpkin is hollow inside — it floats!")
    static let egg = EBItem(name: "Fresh egg", noun: "the egg", art: .emoji("🥚"), rho: 1.08, size: 0.75,
                            why: "A fresh egg is a bit denser than water — it sinks. (An old egg floats — it gains an air pocket.)")
    static let potato = EBItem(name: "Potato", noun: "the potato", art: .emoji("🥔"), rho: 1.08, size: 0.85,
                               why: "A potato is a little denser than water — it sinks.")
    static let orange = EBItem(name: "Orange", noun: "the orange", art: .emoji("🍊"), rho: 0.85, size: 0.85,
                               why: "Its peel is full of tiny air pockets — the orange floats!")
    static let candle = EBItem(name: "Candle", noun: "the candle", art: .emoji("🕯️"), rho: 0.9, size: 0.95,
                               why: "Candle wax is a little lighter than water — it floats.")
    static let pencil = EBItem(name: "Pencil", noun: "the pencil", art: .emoji("✏️"), rho: 0.6, size: 0.9,
                               why: "A pencil is mostly wood — it floats!")
    static let bread = EBItem(name: "Bread", noun: "the bread", art: .emoji("🍞"), rho: 0.25, size: 0.9,
                              why: "Bread is full of air bubbles — it floats!")
    static let marble = EBItem(name: "Glass marble", noun: "the marble", art: .marble, rho: 2.5, size: 0.45,
                               why: "Tiny, but glass is heavy for its size — the marble sinks.")
    static let ring = EBItem(name: "Gold ring", noun: "the gold ring", art: .goldRing, rho: 19.3, size: 0.55,
                             why: "Gold is over 19 times denser than water — the ring sinks.")
    static let surpriseSink = [coin, grapes, egg, potato, marble, ring]
    static let surpriseFloat = [log, apple, pumpkin, orange, candle, pencil, bread, ice]

    /// Pairs for "which one sinks / floats?": (big, small). In most the BIG one floats.
    static let sizePairs: [(EBItem, EBItem)] = [(log, coin), (pumpkin, grapes), (log, marble), (pumpkin, ring),
                                                (log, key), (pumpkin, coin)]
    static let plainPairs: [(EBItem, EBItem)] = [(anchor, feather), (brick, balloon), (rock, leaf)]

    // Tier 3 — shape.
    static let clayLump = EBItem(name: "Clay lump", noun: "the clay lump", art: .clayLump, rho: 1.8, size: 1.0,
                                 why: "Squashed into a lump, the clay pushes aside only a little water — it sinks.")
    static let clayBoat = EBItem(name: "Clay boat", noun: "the clay boat", art: .clayBoat, rho: 0.4, size: 1.0,
                                 why: "Same clay — but the hollow boat pushes aside lots of water, so it floats!")
    static let bolt = EBItem(name: "Steel bolt", noun: "the steel bolt", art: .emoji("🔩"), rho: 7.9, size: 0.7,
                             why: "Solid steel is 8 times denser than water — the bolt sinks.")
    static let ship = EBItem(name: "Steel ship", noun: "the steel ship", art: .emoji("🚢"), rho: 0.3, size: 1.25,
                             why: "A steel ship is hollow and full of air — the whole ship is less dense than water.")
    static let peeled = EBItem(name: "Peeled orange", noun: "the peeled orange", art: .peeledOrange, rho: 1.04, size: 0.8,
                               why: "Without its airy peel the orange is a bit denser than water — it sinks!")
    static let ebony = EBItem(name: "Ebony wood", noun: "the ebony", art: .block(0x2e2622), rho: 1.2, size: 0.9,
                              why: "Ebony is about 1.2 g/cm³ — the wood that sinks! Not all wood floats.")

    // Tier 5 — how much is underwater.
    static let corkI = EBItem(name: "Cork", noun: "the cork", art: .cork, rho: 0.24, size: 1.0)
    static let pine = EBItem(name: "Pine block", noun: "the pine block", art: .block(0xe6c58c), rho: 0.5, size: 1.0)
    static let oak = EBItem(name: "Oak block", noun: "the oak block", art: .block(0xa8713e), rho: 0.75, size: 1.0)
    static let fractionPool = [corkI, pine, oak, ice, candle]
    static let rankPool = [duck, corkI, pine, oak, ice]

    static let fractions: [(Double, String)] = [(0.25, "¼"), (0.5, "½"), (0.75, "¾"), (0.9, "9/10")]
}

private enum EBChoiceStyle: Equatable { case sink, float, item(Int), fraction(Double), text }
private struct EBChoice: Equatable { let label: String; let style: EBChoiceStyle }

private struct EBRound {
    enum Kind: Int { case obvious, surprise, pair, shape, salty, fraction, rank, compute, density, crown }
    var kind: Kind = .obvious
    var items: [EBItem] = [EB.rock]   // what drops on the reveal
    var context: EBItem?              // already in the bath (shape rounds)
    var liquid: EBLiquid = .water
    var ask = "Sink or float?"
    var say = "Sink or float?"
    var tablet: [String] = []
    var choices: [EBChoice] = [EBChoice(label: "Sinks", style: .sink), EBChoice(label: "Floats", style: .float)]
    var answer = 0
    var verdict = "It sinks!"
    var why = ""
    // compute / crown numbers (for the self-check)
    var mass = 0.0, volume = 0.0
    var pure = false

    var itemChoices: Bool { if case .item = choices.first?.style { return true }; return false }
}

private let sinkFloat = [EBChoice(label: "Sinks", style: .sink), EBChoice(label: "Floats", style: .float)]

/// "1.5", "0.95", "2", "0.67".
private func ebFmt(_ x: Double) -> String {
    if abs(x - x.rounded()) < 1e-9 { return String(Int(x.rounded())) }
    var s = String(format: "%.2f", x)
    while s.hasSuffix("0") { s.removeLast() }
    return s
}

/// A (density, volume) pair from `rhos` whose mass comes out a whole number of grams.
private func ebWhole(_ rhos: [Double]) -> (Double, Double) {
    let vols: [Double] = [8, 10, 20, 25, 40, 50]
    let ok = rhos.flatMap { r in vols.compactMap { v in abs(r * v - (r * v).rounded()) < 1e-9 ? (r, v) : nil } }
    return ok.dicePick() ?? (rhos.first ?? 2, 10)
}

private func cap(_ s: String) -> String { s.prefix(1).uppercased() + s.dropFirst() }

/// One round of the given kind. Pure (the self-check calls it).
private func ebRound(_ kind: EBRound.Kind, d: Double, recent: [String], wantSink: Bool) -> EBRound {
    var r = EBRound()
    r.kind = kind
    func pick(_ pool: [EBItem]) -> EBItem {
        pool.filter { !recent.contains($0.name) }.dicePick() ?? pool.dicePick()!
    }
    func single(_ it: EBItem, liquid: EBLiquid = .water, why: String? = nil) {
        r.items = [it]
        r.liquid = liquid
        r.choices = sinkFloat
        let sinks = it.rho > liquid.rho
        r.answer = sinks ? 0 : 1
        r.verdict = it.plural ? (sinks ? "They sink!" : "They float!") : (sinks ? "It sinks!" : "It floats!")
        r.why = why ?? it.why
        r.ask = "\(it.name): sink or float?"
        r.say = r.ask
    }
    switch kind {
    case .obvious:
        single(pick(wantSink ? EB.obviousSink : EB.obviousFloat))
    case .surprise:
        single(pick(wantSink ? EB.surpriseSink : EB.surpriseFloat))
    case .pair:
        let surprising = LudusDice.unit() < 0.75
        let (a, b) = (surprising ? EB.sizePairs : EB.plainPairs).dicePick()!
        let pair = LudusDice.coin() ? [a, b] : [b, a]
        let askSink = LudusDice.coin()
        r.items = pair
        r.choices = pair.enumerated().map { EBChoice(label: $0.element.name, style: .item($0.offset)) }
        r.answer = pair.firstIndex { ($0.rho > 1) == askSink }!
        let sinker = pair.first { $0.rho > 1 }!, floater = pair.first { $0.rho < 1 }!
        r.ask = askSink ? "Which one sinks?" : "Which one floats?"
        r.say = r.ask
        r.verdict = askSink ? "\(cap(sinker.noun)) \(sinker.does("sink"))!" : "\(cap(floater.noun)) \(floater.does("float"))!"
        r.why = surprising
            ? "Size doesn't decide! \(cap(floater.noun)) \(floater.does("float")); \(sinker.noun) \(sinker.does("sink")) — \(sinker.itIs) heavy for \(sinker.plural ? "their" : "its") size."
            : "\(cap(sinker.noun)) \(sinker.isAre) heavy for \(sinker.plural ? "their" : "its") size; \(floater.noun) \(floater.isAre) light for \(floater.plural ? "their" : "its") size."
    case .shape:
        let sets: [(EBItem?, EBItem, String)] = [
            (EB.clayLump, EB.clayBoat, "This clay lump sank. Same clay, made into a boat:"),
            (EB.clayBoat, EB.clayLump, "This clay boat floats. Squash it into a lump:"),
            (EB.bolt, EB.ship, "A steel bolt sinks. A whole ship of steel:"),
            (EB.ship, EB.bolt, "A steel ship floats. A solid steel bolt:"),
            (EB.orange, EB.peeled, "An orange floats. Peel it:"),
            (nil, EB.ebony, "Ebony is a kind of wood:"),
        ]
        let fit = sets.filter { ($0.1.rho > 1) == wantSink }
        let s = fit.filter { !recent.contains($0.1.name) }.dicePick() ?? fit.dicePick()!
        single(s.1)
        r.context = s.0
        r.ask = "\(s.2) sink or float?"
        r.say = r.ask
    case .salty:
        // Mostly the ones salt changes; sometimes one it can't.
        let changed = [EB.egg, EB.potato]
        let unchanged = wantSink ? [EB.rock, EB.coin, EB.key] : [EB.ice, EB.apple, EB.log]
        let it = LudusDice.unit() < 0.65 ? pick(changed) : pick(unchanged)
        let why: String
        if it == EB.egg || it == EB.potato {
            why = d < 6.5 ? "Salt makes the water denser than \(it.noun) — now it floats!"
                          : "Salty water is 1.2 g/cm³; \(it.noun) is only about \(ebFmt(it.rho)) — it floats!"
        } else if it.rho > 1.2 {
            why = "Even salty water is far less dense than \(it.noun) — it still sinks."
        } else {
            why = "It floated in fresh water — salty water is denser still, so it floats even higher."
        }
        single(it, liquid: .salty, why: why)
        r.ask = "Very salty water! \(it.name): sink or float?"
        r.say = r.ask
    case .fraction:
        let it = pick(EB.fractionPool)
        r.items = [it]
        let best = EB.fractions.min { abs($0.0 - it.rho) < abs($1.0 - it.rho) }!
        let others = EB.fractions.filter { $0.0 != best.0 }.diceShuffled().prefix(2)
        let opts = ([best] + others).sorted { $0.0 < $1.0 }
        r.choices = opts.map { EBChoice(label: $0.1, style: .fraction($0.0)) }
        r.answer = opts.firstIndex { $0.0 == best.0 }!
        r.ask = "About how much of \(it.noun) is underwater?"
        r.say = r.ask
        r.verdict = "About \(best.1) underwater!"
        r.why = it == EB.ice
            ? "Ice is about 9/10 as dense as water — so 9/10 hides underwater, like an iceberg."
            : "\(cap(it.noun)) is about \(best.1) as dense as water, so about \(best.1) of it is underwater."
    case .rank:
        var trio: [EBItem] = []
        for _ in 0..<200 {
            let t = Array(EB.rankPool.diceShuffled().prefix(3))
            let ok = t.indices.allSatisfy { i in t.indices.allSatisfy { j in i == j || abs(t[i].rho - t[j].rho) >= 0.15 } }
            if ok { trio = t; break }
        }
        if trio.isEmpty { trio = [EB.corkI, EB.pine, EB.ice].diceShuffled() }
        let highest = LudusDice.coin()
        r.items = trio
        r.choices = trio.enumerated().map { EBChoice(label: $0.element.name, style: .item($0.offset)) }
        let lo = trio.indices.min { trio[$0].rho < trio[$1].rho }!
        let hi = trio.indices.max { trio[$0].rho < trio[$1].rho }!
        r.answer = highest ? lo : hi
        r.ask = highest ? "Which floats highest?" : "Which floats lowest — most underwater?"
        r.say = r.ask
        r.verdict = highest ? "\(cap(trio[lo].noun)) floats highest!" : "\(cap(trio[hi].noun)) sits lowest!"
        r.why = highest
            ? "\(cap(trio[lo].noun)) is the least dense, so the least of it is underwater."
            : "\(cap(trio[hi].noun)) is the densest (closest to water), so the most of it is underwater."
    case .compute:
        let roll = LudusDice.unit()
        let liquid: EBLiquid = roll < 0.3 ? .water : roll < 0.55 ? .oil : roll < 0.8 ? .syrup : (d >= 8.8 ? .mercury : .water)
        let L = liquid.rho
        let rhos: [Double]
        switch liquid {
        case .oil: rhos = wantSink ? [0.96, 1.1, 1.2] : [0.6, 0.75, 0.8]      // 0.96: floats in water, sinks in oil
        case .syrup: rhos = wantSink ? [1.4, 1.5, 2] : [0.96, 1.1, 1.2]       // 1.1–1.2: sink in water, float in syrup
        case .mercury: rhos = wantSink ? [19.3] : [7.9, 11.3, 8.9]
        default: rhos = wantSink ? [1.2, 1.25, 1.5, 2, 2.5] : [0.6, 0.75, 0.8, 0.9]
        }
        let (rho0, vol) = ebWhole(rhos)
        let mass = (rho0 * vol).rounded()
        let rho = mass / vol
        let names: [Double: String] = [7.9: "Iron", 11.3: "Lead", 8.9: "Copper", 19.3: "Gold"]
        let it = EBItem(name: liquid == .mercury ? "\(names[rho] ?? "Metal") block" : "Block", noun: "the block",
                        art: .cube(liquid == .mercury ? (rho > 15 ? 0xe8c04a : rho > 10 ? 0x7d8590 : rho > 8.5 ? 0xc2774a : 0x6e6a66)
                                                       : [0x8a9aa8, 0xb98a5e, 0x7da387, 0xb07ab0].dicePick()!),
                        rho: rho, size: 0.85)
        let sinks = rho > L
        r.mass = mass; r.volume = vol
        r.items = [it]; r.liquid = liquid
        r.choices = sinkFloat
        r.answer = sinks ? 0 : 1
        r.tablet = ["\(it.name): \(ebFmt(mass)) g, \(ebFmt(vol)) cm³",
                    "\(cap(liquid.name)): \(ebFmt(L)) g per cm³"]
        if d < 9.5 { r.tablet.append("density = mass ÷ volume") }
        r.ask = "Sink or float in \(liquid.name)?"
        r.say = r.ask
        r.verdict = sinks ? "It sinks!" : "It floats!"
        r.why = "\(ebFmt(mass)) ÷ \(ebFmt(vol)) = \(ebFmt(rho)) g/cm³ — \(sinks ? "more" : "less") than \(liquid.name)'s \(ebFmt(L)), so it \(sinks ? "sinks" : "floats")."
    case .density:
        let rhos = [0.4, 0.5, 0.6, 0.75, 0.8, 1.2, 1.25, 1.5, 2, 2.5, 3]
        let (rho0, vol) = ebWhole(rhos.filter { ($0 > 1) == wantSink })
        let mass = (rho0 * vol).rounded()
        let rho = mass / vol
        let right = ebFmt(rho)
        var opts = [right]
        for w in [vol / mass, rho * 2, rho + 0.5, rho / 2, rho + 1] {
            let s = ebFmt((w * 100).rounded() / 100)
            if !opts.contains(s) && opts.count < 3 { opts.append(s) }
        }
        opts = opts.diceShuffled()
        let it = EBItem(name: "Block", noun: "the block", art: .cube([0x8a9aa8, 0xb98a5e, 0x7da387, 0xb07ab0].dicePick()!),
                        rho: rho, size: 0.85)
        r.mass = mass; r.volume = vol
        r.items = [it]
        r.choices = opts.map { EBChoice(label: "\($0) g/cm³", style: .text) }
        r.answer = opts.firstIndex(of: right)!
        r.tablet = ["Block: \(ebFmt(mass)) g", "Volume: \(ebFmt(vol)) cm³"]
        if d < 9.5 { r.tablet.append("density = mass ÷ volume") }
        r.ask = "What is the block's density?"
        r.say = r.ask
        let sinks = rho > 1
        r.verdict = "\(right) g/cm³ — it \(sinks ? "sinks" : "floats")!"
        r.why = "\(ebFmt(mass)) ÷ \(ebFmt(vol)) = \(right) g/cm³ — \(sinks ? "denser" : "less dense") than water's 1, so it \(sinks ? "sinks" : "floats")."
    case .crown:
        let v0 = [20.0, 30, 40, 50, 60, 100].dicePick()!
        let mass = (19.3 * v0).rounded()
        let pure = !wantSink                     // (re-using the coin flip)
        var vol = v0
        if !pure {
            let silver = [0.2, 0.3, 0.4, 0.5].dicePick()!
            vol = (mass * (1 - silver) / 19.3 + mass * silver / 10.5).rounded()
        }
        let rho = mass / vol
        r.mass = mass; r.volume = vol; r.pure = pure
        r.items = [EBItem(name: "Crown", noun: "the crown", art: .emoji("👑"), rho: rho, size: 0.8)]
        r.choices = [EBChoice(label: "Pure gold", style: .text), EBChoice(label: "Not pure!", style: .text)]
        r.answer = pure ? 0 : 1
        r.tablet = ["Crown: \(ebFmt(mass)) g", "Pushes aside \(ebFmt(vol)) cm³ of water", "Pure gold: 19.3 g per cm³"]
        r.ask = "The king's crown: is it pure gold?"
        r.say = "Is the king's crown pure gold?"
        r.verdict = pure ? "Pure gold!" : "A cheat — not pure gold!"
        r.why = pure
            ? "\(ebFmt(mass)) ÷ \(ebFmt(vol)) = 19.3 g/cm³ — exactly gold's density."
            : "\(ebFmt(mass)) ÷ \(ebFmt(vol)) ≈ \(String(format: "%.1f", rho)) g/cm³ — less than gold's 19.3: less dense silver (lighter for its size) was mixed in!"
    }
    return r
}

/// How long the reveal takes to play out (fall + settle), from the physics below.
private func ebSettle(_ r: EBRound) -> Double {
    r.items.map { it in it.rho > r.liquid.rho ? ebFall + ebSinkTime(it.rho - r.liquid.rho) : ebFall + 1.05 }.max() ?? 1.3
}
private let ebFall = 0.34
/// Sinking time: a barely-denser egg drifts down; metal drops fast.
private func ebSinkTime(_ excess: Double) -> Double { 0.75 + 1.15 * (1 - min(1, excess / 1.5)) }

#if DEBUG
private func ebSelfCheck() {
    var problems: [String] = [], count = 0
    // The catalog: every pool says what the item does in fresh water — check it against density.
    for it in EB.obviousSink + EB.surpriseSink + [EB.clayLump, EB.bolt, EB.peeled, EB.ebony] where !(it.rho > 1.0) {
        problems.append("\(it.name) listed as a sinker, rho \(it.rho)")
    }
    for it in EB.obviousFloat + EB.surpriseFloat + [EB.clayBoat, EB.ship] + EB.fractionPool + EB.rankPool where !(it.rho < 1.0) {
        problems.append("\(it.name) listed as a floater, rho \(it.rho)")
    }
    for it in EB.obviousSink + EB.obviousFloat + EB.surpriseSink + EB.surpriseFloat where it.why.isEmpty {
        problems.append("\(it.name) has no why")
    }
    for kind in 0...9 {
        for i in 0..<800 {
            let d = LudusDice.double(1...11)
            let r = ebRound(EBRound.Kind(rawValue: kind)!, d: d, recent: [], wantSink: i % 2 == 0)
            count += 1
            let L = r.liquid.rho
            func bad(_ s: String) { problems.append("k\(kind): \(s) [\(r.ask)]") }
            if !r.choices.indices.contains(r.answer) { bad("answer out of range"); continue }
            if Set(r.choices.map(\.label)).count != r.choices.count { bad("duplicate choices") }
            switch r.kind {
            case .obvious, .surprise, .shape, .salty, .compute:
                guard r.items.count == 1 else { bad("items"); continue }
                let it = r.items[0]
                let sinks = it.rho > L
                if abs(it.rho - L) < 0.03 { bad("\(it.name) too close to \(r.liquid.name)") }
                if r.choices[r.answer].style != (sinks ? .sink : .float) { bad("\(it.name) in \(r.liquid.name) answer wrong") }
                if !r.verdict.contains(sinks ? "sink" : "float") { bad("verdict") }
                if r.why.contains("sinks") && !sinks && r.kind != .shape { bad("why says sinks") }
                if r.kind == .compute {
                    if abs(r.mass / r.volume - it.rho) > 1e-9 { bad("mass/volume") }
                    if abs(it.rho - L) < 0.055 { bad("compute too close \(it.rho) in \(L)") }
                    if r.mass != r.mass.rounded() { bad("mass not whole") }
                }
                if let c = r.context, (c.rho > 1) == (it.rho > 1) { bad("context does the same thing") }
            case .pair:
                let want: Bool = r.ask.contains("sinks")
                let matches = r.items.indices.filter { (r.items[$0].rho > 1) == want }
                if matches != [r.answer] { bad("pair \(r.items.map(\.name))") }
            case .fraction:
                let it = r.items[0]
                guard case .fraction(let f) = r.choices[r.answer].style else { bad("style"); continue }
                if abs(it.rho - f) > 0.06 { bad("\(it.name) rho \(it.rho) vs \(f)") }
                for c in r.choices where c != r.choices[r.answer] {
                    if case .fraction(let g) = c.style, abs(it.rho - g) < 0.1 { bad("\(it.name) distractor \(g) too close") }
                }
            case .rank:
                if !r.items.allSatisfy({ $0.rho < 1 }) { bad("rank sinker") }
                for a in r.items { for b in r.items where a != b && abs(a.rho - b.rho) < 0.15 { bad("rank gap") } }
                let want = r.ask.contains("highest") ? r.items.map(\.rho).min()! : r.items.map(\.rho).max()!
                if r.items[r.answer].rho != want { bad("rank answer") }
            case .density:
                let rho = r.mass / r.volume
                if r.choices[r.answer].label != "\(ebFmt(rho)) g/cm³" { bad("density label") }
                if abs(r.items[0].rho - rho) > 1e-9 { bad("density item") }
                if r.mass != r.mass.rounded() { bad("mass not whole") }
            case .crown:
                let rho = r.mass / r.volume
                if r.pure != (abs(rho - 19.3) < 0.05) { bad("crown pure \(rho)") }
                if !r.pure && rho > 18.5 { bad("crown fake too close \(rho)") }
                if (r.answer == 0) != r.pure { bad("crown answer") }
            }
        }
    }
    print("EB-SELFCHECK rounds=\(count) problems=\(problems.count) \(Array(Set(problems)).prefix(8))"); fflush(stdout)
}
#endif

// MARK: Model

@MainActor
private final class EurekaModel: ArcadeModel {
    enum Stage { case arriving, asking, dropping, result }
    @Published var round = EBRound()
    @Published var stage: Stage = .arriving
    @Published var picked: Int?
    @Published var right = false
    @Published var dropAt: Date?
    @Published var roundStart = Date()
    @Published var roundID = 0
    @Published var cheers = 0
    @Published var splashes = 0
    @Published var eureka = 0          // bumps on every "Eureka!" leap
    @Published var leaping = false
    private let clock = VesRunClock()
    private var recent: [String] = []
    private var outcomes: [Bool] = []
    private var toldCrown = false

    init() {
        super.init(key: GameID.dressMarcus.rawValue)   // the slot Dress Marcus held (laurels carry over)
        #if DEBUG
        if ProcessInfo.processInfo.environment["LUDUS_SELFCHECK"] != nil { LudusDice.quietly { ebSelfCheck() } }
        #endif
    }

    override func onBegin() {
        clock.reset()
        leaping = false
        if phase == .playing && score == 0 { toldCrown = false }
        newRound()
    }

    private func newRound() {
        roundID += 1
        var k = EBRound.Kind(rawValue: tier([1, 2.3, 3.2, 4.2, 5.0, 6.0, 6.8, 7.8, 8.5, 9.2]))!
        #if DEBUG
        // LUDUS_EB_KIND=n (or "a,b,…") forces the content kind(s), for checking each one.
        if let v = ProcessInfo.processInfo.environment["LUDUS_EB_KIND"] {
            let ks = v.split(separator: ",").compactMap { Int($0) }.compactMap(EBRound.Kind.init(rawValue:))
            if let f = ks.dicePick() { k = f }
        }
        #endif
        // Balance sinks and floats; never three the same in a row.
        var wantSink = LudusDice.coin()
        if outcomes.suffix(2).count == 2 && Set(outcomes.suffix(2)).count == 1 { wantSink = !outcomes.last! }
        var r = ebRound(k, d: d, recent: recent, wantSink: wantSink)
        // The crown is a legend: say so the first time it comes up in a run.
        if r.kind == .crown && !toldCrown {
            toldCrown = true
            r.ask = "The story goes (Vitruvius tells it): is the king's crown pure gold?"
            r.say = "The story goes — the Roman writer Vitruvius tells it — that a king asked Archimedes: is my new crown pure gold?"
        }
        // Only true sink/float questions count towards the balance.
        if [.obvious, .surprise, .shape, .salty, .compute].contains(r.kind) { outcomes.append(r.answer == 0) }
        recent = Array((recent + r.items.map(\.name)).suffix(5))
        // Swapped at once (no transition): the last round's things never linger under the new
        // question. The new things slide onto the shelf on `roundStart`'s clock instead.
        round = r
        picked = nil; dropAt = nil; stage = .arriving
        roundStart = Date()
        clock.after(0.5) {
            guard self.phase == .playing else { return }
            self.stage = .asking
            LibraryVoice.say(self.round.say)
        }
    }

    func choose(_ i: Int) {
        guard phase == .playing, stage == .asking, round.choices.indices.contains(i) else { return }
        picked = i
        right = i == round.answer
        stage = .dropping
        dropAt = Date()
        Sfx.play(.whoosh)
        clock.after(ebFall) {
            self.splashes += 1
            Sfx.play(.pop)
        }
        if round.items.contains(where: { $0.rho > round.liquid.rho }) {
            let t = ebFall + ebSinkTime((round.items.filter { $0.rho > round.liquid.rho }.map(\.rho).min() ?? 2) - round.liquid.rho)
            clock.after(t) { Sfx.play(.thud, volume: 0.5) }
        }
        clock.after(max(1.15, ebSettle(round))) { self.reveal() }
    }

    private func reveal() {
        guard phase == .playing else { return }
        withAnimation(.spring(response: 0.35, dampingFraction: 0.7)) { stage = .result }
        // Young players hear what happened and why; the next round waits until the voice is done.
        let speak = d < 4
        var hold = 2.3
        var ended = false
        if right {
            cheers += 1
            hit()
            if combo > 0 && combo % 5 == 0 {
                eureka += 1
                Sfx.play(.sparkle)
                withAnimation(.spring(response: 0.45, dampingFraction: 0.5)) { leaping = true }
                clock.after(2.0) {
                    withAnimation(.spring(response: 0.5, dampingFraction: 0.65)) { self.leaping = false }
                }
                hold = 2.9
            }
        } else {
            ended = miss(delay: speak ? 5.5 : 3.4)
            hold = 3.8
        }
        if speak {
            let token = roundID
            let start = Date()
            LibraryVoice.say(round.verdict + " " + round.why) {
                guard !ended, self.roundID == token else { return }
                // At least as long as the silent pause, plus a beat after the voice.
                let wait = max(0.6, hold - Date().timeIntervalSince(start))
                self.clock.after(wait) { self.next() }
            }
        } else if !ended {
            clock.after(hold) { self.next() }
        }
    }

    private func next() {
        guard phase == .playing else { return }
        newRound()
    }

    override func botAct(correct: Bool) {
        guard stage == .asking else { return }
        if correct { choose(round.answer); return }
        if let w = round.choices.indices.filter({ $0 != round.answer }).botPick() { choose(w) }
    }
}

// MARK: Physics (pure functions of time since the drop)

/// Where an item's centre sits (y) and how it tilts, `t` seconds after the drop.
private func ebPose(_ it: EBItem, liquid: EBLiquid, t: Double, shelfY: CGFloat, waterTop: CGFloat, bottom: CGFloat)
    -> (y: CGFloat, rot: Double, underwater: Bool) {
    let h = it.box.height
    let y0 = shelfY - h / 2                    // resting on the shelf
    let ys = waterTop - h / 2                  // bottom just touching the surface
    if t <= ebFall {
        let k = t / ebFall
        return (y0 + (ys - y0) * CGFloat(k * k), 0, false)
    }
    let s = t - ebFall
    let L = liquid.rho
    if it.rho < L {
        // Damped bob about the waterline where the share underwater = rho / L.
        let f = max(0.06, min(0.94, it.rho / L))
        let ye = waterTop + h * CGFloat(f - 0.5)
        let x0 = Double(ys - ye)
        let v0 = 260.0 * (0.4 + 0.6 * f)       // plunges in (denser → deeper plunge)
        let k = 2.6, w = 2 * Double.pi / 0.85
        let e = exp(-k * s)
        var y = Double(ye) + e * (x0 * cos(w * s) + (v0 + k * x0) / w * sin(w * s))
        y = min(y, Double(bottom - h / 2))
        y += sin(t * 2.1) * 1.4                // the water's gentle rocking
        let rot = e * sin(w * s * 0.7) * 10
        return (CGFloat(y), rot, true)
    } else {
        let T = ebSinkTime(it.rho - L)
        let p = min(1, s / T)
        let ease = 1 - pow(1 - p, 1.7)
        let yb = bottom - h / 2 - 3
        let y = ys + (yb - ys) * CGFloat(ease)
        let rot = (1 - p) * sin(s * 7) * 8
        return (y, rot, true)
    }
}

// MARK: Views

struct EurekaBathView: View {
    let onClose: () -> Void
    @StateObject private var model = EurekaModel()

    var body: some View {
        ArcadeShell(model: model,
                    spec: GameID.dressMarcus.spec ?? GameSpec(title: "Eureka! Archimedes' Bath", mechanic: "", premise: "", game: .dressMarcus),
                    accent: Lu.tangerine, onClose: onClose,
                    backdrop: { BathHall() }) {
            EurekaPlay(model: model)
        }
    }
}

private struct EurekaPlay: View {
    @ObservedObject var model: EurekaModel

    var body: some View {
        VStack(spacing: 6) {
            HUDSpace(54)
            promptCard
            GeometryReader { g in
                BathScene(model: model, size: g.size)
            }
            choiceRow
                .padding(.horizontal, 14)
                .padding(.bottom, 10)
        }
    }

    // The question — and, once the thing has landed, what happened and why.
    private var promptCard: some View {
        let r = model.round
        let done = model.stage == .result
        return HStack(spacing: 8) {
            LibrarySpeakerButton(size: 34) { LibraryVoice.say(done ? r.verdict + " " + r.why : r.say) }
            VStack(spacing: 2) {
                if done {
                    Text((model.right ? "✓ " : "✗ ") + r.verdict)
                        .font(luSerif(20, .black))
                        .foregroundStyle(Color(hex: model.right ? 0x1f6b2a : 0x9a2a14))
                    Text(r.why).font(luFont(15, .bold)).foregroundStyle(Color(hex: 0x3b2410))
                } else {
                    Text(r.ask).font(luSerif(21, .black)).foregroundStyle(Color(hex: 0x3b2410))
                }
            }
            .multilineTextAlignment(.center).lineLimit(3).minimumScaleFactor(0.7)
        }
        .transaction { $0.animation = nil }          // swap the words at once, never cross-fade
        .padding(.horizontal, 16).padding(.vertical, 8)
        .frame(maxWidth: .infinity, minHeight: 72)
        .background(RoundedRectangle(cornerRadius: 22)
            .fill(Color(hex: done ? (model.right ? 0xdff3d2 : 0xfbe3cf) : 0xf7ecd0).opacity(0.95))
            .overlay(RoundedRectangle(cornerRadius: 22).stroke(Color(hex: 0xb08a4a), lineWidth: 2)))
        .padding(.horizontal, 14)
    }

    private var choiceRow: some View {
        let r = model.round
        return HStack(spacing: 10) {
            ForEach(Array(r.choices.enumerated()), id: \.offset) { i, c in
                Button { model.choose(i) } label: { ChoiceFace(choice: c, round: r, state: state(i)) }
                    .buttonStyle(.plain)
                    .disabled(model.stage != .asking)
            }
        }
        .frame(height: 68)
        .opacity(model.stage == .arriving ? 0.5 : 1)
    }

    private func state(_ i: Int) -> ChoiceFace.State {
        guard model.stage == .result || model.stage == .dropping else { return .idle }
        if model.stage == .result && i == model.round.answer { return .right }
        if i == model.picked { return model.stage == .result ? (model.right ? .right : .wrong) : .picked }
        return .dim
    }
}

/// One answer button: SINKS / FLOATS with a little drawing, a fraction gauge, an item, or text.
private struct ChoiceFace: View {
    enum State { case idle, picked, right, wrong, dim }
    let choice: EBChoice
    let round: EBRound
    let state: State

    var body: some View {
        let base: UInt = {
            switch choice.style {
            case .sink: return 0x3f6e95
            case .float: return 0xe9a93a
            default: return 0x8a5a34
            }
        }()
        let fill: UInt = state == .right ? 0x3f9a4a : state == .wrong ? 0xc0442c : base
        HStack(spacing: 8) {
            icon
            Text(isBig ? choice.label.uppercased() : choice.label)
                .font(isBig ? luFont(22, .black) : luFont(16, .heavy))
                .foregroundStyle(.white)
                .lineLimit(2).minimumScaleFactor(0.7)
                .multilineTextAlignment(.center)
        }
        .padding(.horizontal, 10)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(RoundedRectangle(cornerRadius: 20)
            .fill(LinearGradient(colors: [luShade(fill, 30), Color(hex: fill)], startPoint: .top, endPoint: .bottom))
            .overlay(RoundedRectangle(cornerRadius: 20).stroke(luShade(fill, -60), lineWidth: 2.5)))
        .shadow(color: .black.opacity(0.3), radius: 0, y: 4)
        // Right / wrong as ✓ / ✗ too, not by the fill colour alone.
        .answerMark(state == .right ? .right : (state == .wrong ? .wrong : nil), size: 26)
        .scaleEffect(state == .picked ? 0.96 : 1)
        .opacity(state == .dim ? 0.45 : 1)
        .animation(.spring(response: 0.3, dampingFraction: 0.6), value: state)
    }

    private var isBig: Bool {
        if case .fraction = choice.style { return true }
        return choice.style == .sink || choice.style == .float
    }

    @ViewBuilder private var icon: some View {
        switch choice.style {
        case .sink, .float:
            ZStack {
                RoundedRectangle(cornerRadius: 6).fill(Color.white.opacity(0.25))
                Rectangle().fill(Color(hex: 0x9ad8f2)).frame(height: 22).frame(maxHeight: .infinity, alignment: .bottom)
                    .clipShape(RoundedRectangle(cornerRadius: 6))
                Circle().fill(Color(hex: choice.style == .sink ? 0x6e6a66 : 0xffd23f))
                    .overlay(Circle().stroke(Color.black.opacity(0.35), lineWidth: 1.5))
                    .frame(width: 14, height: 14)
                    .offset(y: choice.style == .sink ? 11 : -5)
                Image(systemName: choice.style == .sink ? "arrow.down" : "arrow.up")
                    .font(.system(size: 11, weight: .black)).foregroundStyle(.white)
                    .offset(x: 10, y: -8)
            }
            .frame(width: 36, height: 36)
        case .fraction(let f):
            // A block standing in water with that share under.
            ZStack(alignment: .bottom) {
                RoundedRectangle(cornerRadius: 3).fill(Color(hex: 0xe6c58c)).frame(width: 18, height: 30)
                Rectangle().fill(Color(hex: 0x2f86b8).opacity(0.75)).frame(width: 30, height: 30 * f)
            }
            .frame(width: 30, height: 34, alignment: .bottom)
            .clipShape(RoundedRectangle(cornerRadius: 3))
        case .item(let i):
            if round.items.indices.contains(i) {
                ItemArt(item: round.items[i]).frame(width: 30, height: 30)
            }
        case .text:
            EmptyView()
        }
    }
}

/// The bath: shelf, water, Archimedes, the things — positioned by the physics while they drop.
private struct BathScene: View {
    @ObservedObject var model: EurekaModel
    let size: CGSize

    var body: some View {
        let W = size.width, H = size.height
        let r = model.round
        let out = !r.liquid.bathable
        let shelfY = H * 0.36
        let baseTop = H * 0.52
        // Archimedes displaces water: out of the bath (leaping or on his plank), it sits lower.
        let waterTop = baseTop + (out || model.leaping ? 7 : 0)
        let bottom = H - 22
        let lanes = laneXs(W)
        // Only what moves is redrawn each frame, at 30 Hz: the static bath (walls, shelf, marble,
        // Archimedes, the tablet) sits outside the clock, so a tick never re-renders it.
        ZStack {
            ZStack {
                bathBack(W: W, waterTop: baseTop, bottom: bottom)
                // The shelf the things arrive on.
                Shelf().frame(width: W * 0.64, height: 16).position(x: W * 0.66, y: shelfY + 8)
            }
            .drawingGroup()
            // Archimedes — in the bath, on his plank, or mid-leap.
            archimedes(W: W, waterTop: baseTop, out: out)
            TimelineView(.animation(minimumInterval: 1.0 / 30, paused: model.phase != .playing)) { tl in
                let now = tl.date
                let t = model.dropAt.map { now.timeIntervalSince($0) } ?? -1
                let clockT = now.timeIntervalSinceReferenceDate
                ZStack {
                    if let c = r.context {
                        let p = ebPose(c, liquid: r.liquid, t: 30, shelfY: shelfY, waterTop: waterTop, bottom: bottom)
                        ItemArt(item: c)
                            .frame(width: c.box.width, height: c.box.height)
                            .rotationEffect(.degrees(sin(clockT * 1.3) * 2))
                            .position(x: W * 0.47, y: p.y)
                    }
                    // The things.
                    // New things slide in from the right along the shelf.
                    let a = min(1, max(0, now.timeIntervalSince(model.roundStart) / 0.45))
                    let slide = W * 0.6 * CGFloat(pow(1 - a, 3))
                    ZStack {
                        ForEach(Array(r.items.enumerated()), id: \.offset) { i, it in
                            item(it, i: i, x: lanes[min(i, lanes.count - 1)] + (t < 0 ? slide : 0), t: t, shelfY: shelfY, waterTop: waterTop, bottom: bottom, clock: clockT)
                        }
                    }
                    .id(model.roundID)
                    // Bubbles behind sinkers, ripples where things went in.
                    if t > ebFall {
                        ForEach(Array(r.items.enumerated()), id: \.offset) { i, it in
                            effects(it, x: lanes[min(i, lanes.count - 1)], t: t, shelfY: shelfY, waterTop: waterTop, bottom: bottom)
                        }
                    }
                    // The water itself, over everything in it.
                    Water(liquid: r.liquid, time: clockT)
                        .frame(width: W - 24, height: bottom - waterTop + 6)
                        .position(x: W / 2, y: waterTop - 6 + (bottom - waterTop + 6) / 2)   // surface line = waterTop
                        .allowsHitTesting(false)
                        .animation(.easeInOut(duration: 0.6), value: waterTop)
                }
            }
            bathFront(W: W, waterTop: baseTop, bottom: bottom, r: r)
                .drawingGroup()
            TimelineView(.animation(minimumInterval: 1.0 / 30, paused: model.phase != .playing)) { tl in
                Steam(time: tl.date.timeIntervalSinceReferenceDate)
            }
            .frame(width: W * 0.8, height: 70).position(x: W * 0.5, y: baseTop - 30).allowsHitTesting(false)
            ForEach(Array(lanes.prefix(max(1, r.items.count)).enumerated()), id: \.offset) { _, x in
                VesBurst(trigger: model.splashes, emojis: ["💧", "💦", "💧"], radius: 52, size: 18)
                    .position(x: x, y: waterTop - 6)
            }
            VesBurst(trigger: model.cheers, emojis: ["✨", "⭐️", "💛", "🫧"], radius: 120, size: 26)
                .position(x: W * 0.62, y: waterTop - 40)
            if !r.tablet.isEmpty { tablet(r.tablet).position(x: W * 0.64, y: 44) }
            if model.leaping {
                VesBubble(text: "Εὕρηκα!\nEureka!", hex: Lu.gold)
                    .fixedSize()
                    .position(x: W * 0.17 + 120, y: baseTop - (out ? 190 : 215))
                    .zIndex(5)
                    .transition(.scale(scale: 0.4).combined(with: .opacity))
            }
        }
    }

    private func laneXs(_ W: CGFloat) -> [CGFloat] {
        let r = model.round
        if r.context != nil { return [W * 0.78] }
        switch r.items.count {
        case 1: return [W * 0.66]
        case 2: return [W * 0.52, W * 0.8]
        default: return [W * 0.44, W * 0.64, W * 0.85]
        }
    }

    @ViewBuilder
    private func item(_ it: EBItem, i: Int, x: CGFloat, t: Double, shelfY: CGFloat, waterTop: CGFloat, bottom: CGFloat, clock: Double) -> some View {
        let dropped = t >= 0
        let p = dropped ? ebPose(it, liquid: model.round.liquid, t: t, shelfY: shelfY, waterTop: waterTop, bottom: bottom)
                        : (y: shelfY - it.box.height / 2, rot: 0.0, underwater: false)
        let tappable = model.round.itemChoices && model.stage == .asking
        let mark: UInt? = model.stage == .result && model.round.itemChoices
            ? (i == model.round.answer ? 0x3f9a4a : (i == model.picked ? 0xc0442c : nil)) : nil
        ZStack {
            if tappable || mark != nil {
                Circle().fill(Color(hex: mark ?? Lu.gold).opacity(0.35))
                    .frame(width: max(it.box.width, it.box.height) + 18, height: max(it.box.width, it.box.height) + 18)
                    .blur(radius: 4)
            }
            ItemArt(item: it).frame(width: it.box.width, height: it.box.height)
        }
        .rotationEffect(.degrees(p.rot))
        // Right / wrong as ✓ / ✗ too, not by the glow's colour alone.
        .answerMark(mark == nil ? nil : (i == model.round.answer ? .right : .wrong), size: 26, inset: -2)
        .contentShape(Rectangle())
        .onTapGesture { if tappable { model.choose(i) } }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(it.name)
        .accessibilityAddTraits(tappable ? .isButton : [])
        .position(x: x, y: p.y)
        .overlay(
            Text(it.name).font(luFont(13, .heavy)).foregroundStyle(Color(hex: 0x3b2410))
                .padding(.horizontal, 7).padding(.vertical, 2)
                .background(Capsule().fill(Color(hex: 0xf7ecd0)))
                .fixedSize()
                .position(x: x, y: shelfY + 30)
                .opacity(dropped ? 0 : 1)
                .allowsHitTesting(false)
        )
    }

    @ViewBuilder
    private func effects(_ it: EBItem, x: CGFloat, t: Double, shelfY: CGFloat, waterTop: CGFloat, bottom: CGFloat) -> some View {
        let s = t - ebFall
        // Ripple rings on the surface.
        ForEach(0..<2, id: \.self) { k in
            let q = (s - Double(k) * 0.25) / 1.1
            if q > 0 && q < 1 {
                Ellipse().stroke(Color.white.opacity(0.7 * (1 - q)), lineWidth: 2)
                    .frame(width: 30 + 120 * q, height: 6 + 10 * q)
                    .position(x: x, y: waterTop)
            }
        }
        // Bubbles trailing a sinker.
        if it.rho > model.round.liquid.rho && s < ebSinkTime(it.rho - model.round.liquid.rho) + 0.8 {
            let p = ebPose(it, liquid: model.round.liquid, t: t, shelfY: shelfY, waterTop: waterTop, bottom: bottom)
            ForEach(0..<5, id: \.self) { j in
                let ph = (s * 1.6 + Double(j) / 5).truncatingRemainder(dividingBy: 1)
                let by = p.y - it.box.height * 0.3 - CGFloat(ph) * 70
                if by > waterTop + 4 {
                    Circle().stroke(Color.white.opacity(0.85 * (1 - ph)), lineWidth: 1.5)
                        .frame(width: 5 + CGFloat(j % 3) * 3, height: 5 + CGFloat(j % 3) * 3)
                        .position(x: x + CGFloat(sin(s * 5 + Double(j) * 1.7)) * 8 + CGFloat(j - 2) * 5, y: by)
                }
            }
        }
    }

    // Back wall of the bath: blue mosaic tiles.
    private func bathBack(W: CGFloat, waterTop: CGFloat, bottom: CGFloat) -> some View {
        let top = waterTop - 16
        return ZStack {
            Rectangle().fill(LinearGradient(colors: [Color(hex: 0x2c6d96), Color(hex: 0x1d4e73)], startPoint: .top, endPoint: .bottom))
            Path { p in
                var y: CGFloat = 0
                while y < bottom - top { p.move(to: CGPoint(x: 0, y: y)); p.addLine(to: CGPoint(x: W, y: y)); y += 18 }
                var x: CGFloat = 0
                while x < W { p.move(to: CGPoint(x: x, y: 0)); p.addLine(to: CGPoint(x: x, y: bottom - top)); x += 18 }
            }
            .stroke(Color(hex: 0x6fb0d6).opacity(0.35), lineWidth: 1)
            // a dolphin-and-wave band
            HStack(spacing: 22) {
                ForEach(0..<8, id: \.self) { i in Text(i % 3 == 1 ? "🐬" : "〰️").font(.system(size: 16)).opacity(0.55) }
            }
            .position(x: W / 2, y: (bottom - top) * 0.62)
        }
        .frame(width: W - 24, height: bottom - top)
        .clipped()
        .position(x: W / 2, y: (top + bottom) / 2)
    }

    // Marble walls, floor and rim, and the label of the liquid.
    private func bathFront(W: CGFloat, waterTop: CGFloat, bottom: CGFloat, r: EBRound) -> some View {
        let top = waterTop - 16
        let marble = LinearGradient(colors: [Color(hex: 0xfaf4e6), Color(hex: 0xd8cdb6)], startPoint: .top, endPoint: .bottom)
        return ZStack {
            Rectangle().fill(marble).frame(width: 14, height: bottom - top + 16).position(x: 7, y: (top + bottom) / 2 + 8)
            Rectangle().fill(marble).frame(width: 14, height: bottom - top + 16).position(x: W - 7, y: (top + bottom) / 2 + 8)
            Rectangle().fill(marble).frame(width: W, height: 16).position(x: W / 2, y: bottom + 8)
            RoundedRectangle(cornerRadius: 4).fill(Color(hex: 0xfffaf0)).frame(width: 30, height: 10).position(x: 12, y: top - 2)
            RoundedRectangle(cornerRadius: 4).fill(Color(hex: 0xfffaf0)).frame(width: 30, height: 10).position(x: W - 12, y: top - 2)
            if r.liquid != .water {
                Text(r.liquid == .salty ? "🧂 VERY SALTY WATER"
                     : r.liquid == .mercury ? "☠️ MERCURY · a liquid metal, poisonous! · 13.5 g/cm³"
                     : "\(r.liquid.name.uppercased()) · \(ebFmt(r.liquid.rho)) g/cm³")
                    .font(luFont(13, .black)).foregroundStyle(Color(hex: 0x3b2410))
                    .padding(.horizontal, 8).padding(.vertical, 3)
                    .background(Capsule().fill(Color(hex: 0xf7ecd0)).overlay(Capsule().stroke(Color(hex: 0xb08a4a), lineWidth: 1.5)))
                    .position(x: W * 0.66, y: bottom - 14)
                    .transition(.identity)
            }
        }
    }

    @ViewBuilder
    private func archimedes(W: CGFloat, waterTop: CGFloat, out: Bool) -> some View {
        let mood: Archimedes.Mood = model.leaping ? .eureka
            : model.stage == .result ? (model.right ? .cheer : .shock) : .watch
        if out {
            // A plank across the corner of the bath; he stands on it in his toga.
            RoundedRectangle(cornerRadius: 3)
                .fill(LinearGradient(colors: [Color(hex: 0xc58b4e), Color(hex: 0x8a5528)], startPoint: .top, endPoint: .bottom))
                .frame(width: W * 0.34, height: 12)
                .position(x: W * 0.17, y: waterTop - 6)
            Archimedes(mood: mood, dressed: true)
                .frame(width: 120, height: 220)
                .position(x: W * 0.17, y: waterTop - 120 + (model.leaping ? -30 : 0))
        } else {
            Archimedes(mood: mood, dressed: false, submerged: !model.leaping)
                .frame(width: 120, height: 220)
                .position(x: W * 0.17, y: waterTop + 2 + (model.leaping ? -150 : 0))
        }
    }

    private func tablet(_ lines: [String]) -> some View {
        VStack(spacing: 3) {
            ForEach(Array(lines.enumerated()), id: \.offset) { i, l in
                Text(l).font(i == 2 && l.hasPrefix("density") ? luFont(13, .bold).italic() : luFont(16, .heavy))
                    .foregroundStyle(Color(hex: i == 2 && l.hasPrefix("density") ? 0x6b4a1e : 0x2a1606))
                    .lineLimit(1).minimumScaleFactor(0.75)
            }
        }
        .padding(.horizontal, 12).padding(.vertical, 8)
        .frame(width: size.width * 0.62)
        .background(RoundedRectangle(cornerRadius: 10).fill(Color(hex: 0xd9b56a))
            .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color(hex: 0x6b4a1e), lineWidth: 3)))
        .shadow(color: .black.opacity(0.3), radius: 0, y: 3)
    }
}

/// The liquid: a translucent body with a moving wavy surface. The body below the lowest dip of
/// the wave is a static gradient (drawn once); only the thin surface band and its white line are
/// re-drawn each frame — same gradient, same shapes, a sliver of the pixels.
private struct Water: View {
    let liquid: EBLiquid
    let time: Double
    var body: some View {
        let (a, b, op) = liquid.colors
        let fill = LinearGradient(colors: [Color(hex: a).opacity(op * 0.85), Color(hex: b).opacity(min(1, op + 0.15))],
                                  startPoint: .top, endPoint: .bottom)
        ZStack {
            WaterDeep(liquid: liquid)
            WaveBody(phase: time * 1.6, amp: 2.5, bandOnly: true)
                .fill(fill)
            WaveBody(phase: time * 1.6, amp: 2.5, lineOnly: true)
                .stroke(Color.white.opacity(0.75), lineWidth: 2)
            if liquid == .salty {
                ForEach(0..<14, id: \.self) { i in
                    Circle().fill(Color.white.opacity(0.6 + 0.3 * sin(time * 2 + Double(i))))
                        .frame(width: 3, height: 3)
                        .position(x: CGFloat(i) * 27 + 12, y: 30 + CGFloat((i * 37) % 120))
                }
            }
        }
        .animation(nil, value: time)
    }
}

/// The still body of the water, under the wave band (it never changes while the liquid is the same).
private struct WaterDeep: View, Equatable {
    let liquid: EBLiquid
    var body: some View {
        let (a, b, op) = liquid.colors
        WaveBody(phase: 0, amp: 2.5, deepOnly: true)
            .fill(LinearGradient(colors: [Color(hex: a).opacity(op * 0.85), Color(hex: b).opacity(min(1, op + 0.15))],
                                 startPoint: .top, endPoint: .bottom))
            .drawingGroup()
    }
}

private struct WaveBody: Shape {
    var phase: Double
    var amp: CGFloat
    var lineOnly = false
    /// Only the surface band: from the wave down to its lowest dip (`top + amp`).
    var bandOnly = false
    /// Only the still body below the band.
    var deepOnly = false
    func path(in r: CGRect) -> Path {
        let top: CGFloat = 6
        if deepOnly {
            return Path(CGRect(x: r.minX, y: top + amp, width: r.width, height: max(0, r.maxY - top - amp)))
        }
        return Path { p in
            p.move(to: CGPoint(x: r.minX, y: top + amp * CGFloat(sin(phase))))
            var x: CGFloat = 0
            while x <= r.width {
                p.addLine(to: CGPoint(x: x, y: top + amp * CGFloat(sin(phase + Double(x) / 26))))
                x += 6
            }
            if bandOnly {
                p.addLine(to: CGPoint(x: r.maxX, y: top + amp))
                p.addLine(to: CGPoint(x: r.minX, y: top + amp))
                p.closeSubpath()
            } else if !lineOnly {
                p.addLine(to: CGPoint(x: r.maxX, y: r.maxY))
                p.addLine(to: CGPoint(x: r.minX, y: r.maxY))
                p.closeSubpath()
            }
        }
    }
}

private struct Steam: View {
    let time: Double
    var body: some View {
        GeometryReader { g in
            ZStack {
                ForEach(0..<6, id: \.self) { i in
                    let k = (time * 0.12 + Double(i) / 6).truncatingRemainder(dividingBy: 1)
                    Ellipse().fill(Color.white.opacity(0.22 * sin(k * .pi)))
                        .frame(width: 30 + 30 * k, height: 18 + 14 * k)
                        .blur(radius: 6)
                        .position(x: g.size.width * CGFloat((Double(i) * 0.37).truncatingRemainder(dividingBy: 1)) + CGFloat(sin(time + Double(i))) * 8,
                                  y: g.size.height * (1 - CGFloat(k)))
                }
            }
        }
    }
}

private struct Shelf: View {
    var body: some View {
        ZStack {
            RoundedRectangle(cornerRadius: 4)
                .fill(LinearGradient(colors: [Color(hex: 0xc58b4e), Color(hex: 0x8a5528)], startPoint: .top, endPoint: .bottom))
                .overlay(RoundedRectangle(cornerRadius: 4).stroke(Color(hex: 0x5a3416), lineWidth: 2))
            HStack { Spacer(); Capsule().fill(Color(hex: 0x7a4820).opacity(0.4)).frame(width: 40, height: 2); Spacer()
                Capsule().fill(Color(hex: 0x7a4820).opacity(0.4)).frame(width: 26, height: 2); Spacer() }
        }
        .shadow(color: .black.opacity(0.25), radius: 0, y: 3)
    }
}

/// An item, drawn: emoji, or a code drawing for the things emoji don't have.
private struct ItemArt: View {
    let item: EBItem
    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            switch item.art {
            case .emoji(let e):
                // fixedSize: Apple Color Emoji's advance (~1.13 em) is wider than a square box at
                // 0.9 em, and a Text squeezed into a narrower frame clips — the steel ship lost its stern.
                Text(e).font(.system(size: min(w, h) * 0.9)).fixedSize().frame(width: w, height: h)
            case .duck:
                ZStack {
                    Ellipse().fill(Color(hex: 0xffd23f)).frame(width: w * 0.86, height: h * 0.52).position(x: w * 0.46, y: h * 0.7)
                    Circle().fill(Color(hex: 0xffd23f)).frame(width: w * 0.44).position(x: w * 0.66, y: h * 0.32)
                    Ellipse().fill(Color(hex: 0xf08a1c)).frame(width: w * 0.24, height: h * 0.11).position(x: w * 0.9, y: h * 0.36)
                    Circle().fill(Color(hex: 0x2a1a10)).frame(width: w * 0.07).position(x: w * 0.7, y: h * 0.27)
                    Ellipse().fill(Color(hex: 0xf2b91c)).frame(width: w * 0.36, height: h * 0.2).position(x: w * 0.4, y: h * 0.66)
                }
                .overlay(Ellipse().stroke(Color(hex: 0xc9921a), lineWidth: 1.5).frame(width: w * 0.86, height: h * 0.52).position(x: w * 0.46, y: h * 0.7))
            case .clayLump:
                Ellipse().fill(RadialGradient(colors: [Color(hex: 0xc98b66), Color(hex: 0x8e5536)], center: UnitPoint(x: 0.35, y: 0.3), startRadius: 2, endRadius: w * 0.6))
                    .overlay(Ellipse().stroke(Color(hex: 0x6b3a20), lineWidth: 1.5))
                    .overlay(Circle().fill(Color(hex: 0x7c4628).opacity(0.5)).frame(width: w * 0.12).position(x: w * 0.62, y: h * 0.55))
            case .clayBoat:
                ZStack {
                    ClayBoatShape().fill(LinearGradient(colors: [Color(hex: 0xc98b66), Color(hex: 0x8e5536)], startPoint: .top, endPoint: .bottom))
                    ClayBoatShape().stroke(Color(hex: 0x6b3a20), lineWidth: 1.5)
                    Ellipse().fill(Color(hex: 0x6b3a20).opacity(0.55)).frame(width: w * 0.8, height: h * 0.22).position(x: w / 2, y: h * 0.14)
                }
            case .peeledOrange:
                ZStack {
                    Circle().fill(RadialGradient(colors: [Color(hex: 0xffc070), Color(hex: 0xf0903a)], center: .center, startRadius: 2, endRadius: w * 0.5))
                    ForEach(0..<6, id: \.self) { k in
                        Capsule().fill(Color(hex: 0xfff1d6).opacity(0.85)).frame(width: 2, height: h * 0.46)
                            .offset(y: -h * 0.23).rotationEffect(.degrees(Double(k) * 30))
                    }
                    Circle().stroke(Color(hex: 0xfff1d6), lineWidth: 2)
                }
            case .cork:
                ZStack {
                    CorkShape().fill(LinearGradient(colors: [Color(hex: 0xdcb07a), Color(hex: 0xa9783f)], startPoint: .leading, endPoint: .trailing))
                    CorkShape().stroke(Color(hex: 0x7a5228), lineWidth: 1.5)
                    ForEach(0..<9, id: \.self) { k in
                        Circle().fill(Color(hex: 0x7a5228).opacity(0.6)).frame(width: 3)
                            .position(x: w * (0.3 + 0.4 * CGFloat((k * 37) % 10) / 10), y: h * (0.15 + 0.7 * CGFloat((k * 53) % 10) / 10))
                    }
                }
            case .goldRing:
                // A plain gold band (the 💍 emoji is a diamond ring — not what the fact is about).
                ZStack {
                    Ellipse().stroke(LinearGradient(colors: [Color(hex: 0xfff1a8), Color(hex: 0xe5b23a), Color(hex: 0xa8721c)], startPoint: .top, endPoint: .bottom), lineWidth: w * 0.15)
                        .frame(width: w * 0.82, height: h * 0.58)
                    Ellipse().stroke(Color(hex: 0x7a5212).opacity(0.55), lineWidth: 1).frame(width: w * 0.97, height: h * 0.73)
                    Ellipse().stroke(Color(hex: 0x7a5212).opacity(0.55), lineWidth: 1).frame(width: w * 0.67, height: h * 0.43)
                    Ellipse().trim(from: 0.55, to: 0.8).stroke(Color.white.opacity(0.75), style: StrokeStyle(lineWidth: w * 0.035, lineCap: .round))
                        .frame(width: w * 0.82, height: h * 0.58)
                }
            case .marble:
                ZStack {
                    Circle().fill(RadialGradient(colors: [Color(hex: 0x9fe0ff), Color(hex: 0x2a7fb8)], center: UnitPoint(x: 0.35, y: 0.3), startRadius: 1, endRadius: w * 0.55))
                    Capsule().fill(Color(hex: 0xff6a3d).opacity(0.85)).frame(width: w * 0.5, height: h * 0.14).rotationEffect(.degrees(-30))
                    Circle().fill(Color.white.opacity(0.85)).frame(width: w * 0.22).position(x: w * 0.33, y: h * 0.3)
                }
            case .block(let c):
                ZStack {
                    RoundedRectangle(cornerRadius: 4).fill(LinearGradient(colors: [luShade(c, 25), Color(hex: c)], startPoint: .top, endPoint: .bottom))
                    VStack(spacing: h * 0.16) { ForEach(0..<3, id: \.self) { k in Capsule().fill(luShade(c, -40).opacity(0.6)).frame(width: w * (0.5 + 0.15 * CGFloat(k % 2)), height: 1.5) } }
                    RoundedRectangle(cornerRadius: 4).stroke(luShade(c, -70), lineWidth: 1.5)
                }
            case .cube(let c):
                ZStack {
                    RoundedRectangle(cornerRadius: 5).fill(LinearGradient(colors: [luShade(c, 40), Color(hex: c), luShade(c, -30)], startPoint: .topLeading, endPoint: .bottomTrailing))
                    RoundedRectangle(cornerRadius: 5).stroke(luShade(c, -80), lineWidth: 2)
                    RoundedRectangle(cornerRadius: 3).stroke(Color.white.opacity(0.35), lineWidth: 1.5).padding(5)
                }
            }
        }
    }
}

private struct ClayBoatShape: Shape {
    func path(in r: CGRect) -> Path {
        Path { p in
            p.move(to: CGPoint(x: r.minX, y: r.minY + r.height * 0.1))
            p.addLine(to: CGPoint(x: r.maxX, y: r.minY + r.height * 0.1))
            p.addCurve(to: CGPoint(x: r.midX, y: r.maxY), control1: CGPoint(x: r.maxX - r.width * 0.05, y: r.maxY * 0.8),
                       control2: CGPoint(x: r.maxX - r.width * 0.25, y: r.maxY))
            p.addCurve(to: CGPoint(x: r.minX, y: r.minY + r.height * 0.1), control1: CGPoint(x: r.minX + r.width * 0.25, y: r.maxY),
                       control2: CGPoint(x: r.minX + r.width * 0.05, y: r.maxY * 0.8))
            p.closeSubpath()
        }
    }
}

private struct CorkShape: Shape {
    func path(in r: CGRect) -> Path {
        Path { p in
            p.move(to: CGPoint(x: r.minX, y: r.minY + 4))
            p.addLine(to: CGPoint(x: r.maxX, y: r.minY + 4))
            p.addLine(to: CGPoint(x: r.maxX - r.width * 0.14, y: r.maxY - 3))
            p.addLine(to: CGPoint(x: r.minX + r.width * 0.14, y: r.maxY - 3))
            p.closeSubpath()
        }
    }
}

// MARK: Archimedes

/// Old Archimedes: bald crown, white fringe and beard. In the bath (bare shoulders, a towel at the
/// waist under the water) or out on his plank in a toga. Watches, cheers, gasps, or leaps "Eureka!".
private struct Archimedes: View {
    enum Mood { case watch, cheer, shock, eureka }
    let mood: Mood
    let dressed: Bool
    var submerged = false        // sitting in the bath: no legs or towel to see

    private let skin = Color(hex: 0xe8b48a), skinDark = Color(hex: 0xc98e64)
    private let white = Color(hex: 0xf4f1ea), whiteShade = Color(hex: 0xd6d0c4)

    var body: some View {
        let armsUp = mood == .cheer || mood == .eureka
        ZStack {
            // legs (only seen out of the water)
            if !submerged { ForEach([-14.0, 14.0], id: \.self) { x in
                Capsule().fill(skin).frame(width: 15, height: 52).position(x: 60 + x, y: 190)
                Capsule().fill(Color(hex: 0x8a5528)).frame(width: 20, height: 9).position(x: 60 + x + 3, y: 214)
            } }
            // arms (behind the torso)
            ForEach([-1.0, 1.0], id: \.self) { s in
                // resting along the water (watch), flung up (cheer / eureka), hands to cheeks (shock)
                Capsule().fill(skin).frame(width: 16, height: 54)
                    .overlay(Circle().fill(skin).frame(width: 19).offset(y: 22))
                    .rotationEffect(.degrees(armsUp ? -s * 150 : mood == .shock ? s * 158 : -s * 62), anchor: .top)
                    .position(x: 60 + s * 30, y: 124)
            }
            // torso
            if dressed {
                RoundedRectangle(cornerRadius: 22).fill(LinearGradient(colors: [white, whiteShade], startPoint: .top, endPoint: .bottom))
                    .frame(width: 78, height: 96).position(x: 60, y: 140)
                Capsule().fill(Color(hex: 0x9a3b2e)).frame(width: 10, height: 104).rotationEffect(.degrees(28)).position(x: 62, y: 138)
                RoundedRectangle(cornerRadius: 22).stroke(Color(hex: 0xb5ab98), lineWidth: 1.5).frame(width: 78, height: 96).position(x: 60, y: 140)
            } else {
                RoundedRectangle(cornerRadius: 24).fill(LinearGradient(colors: [skin, skinDark], startPoint: .top, endPoint: .bottom))
                    .frame(width: 74, height: 80).position(x: 60, y: 130)
                // towel at the waist
                if !submerged { RoundedRectangle(cornerRadius: 8).fill(Color(hex: 0xf4f1ea))
                    .overlay(HStack(spacing: 8) { ForEach(0..<4, id: \.self) { _ in Rectangle().fill(Color(hex: 0x5a8fc0)).frame(width: 3) } })
                    .frame(width: 78, height: 26).position(x: 60, y: 168) }
            }
            // beard (long, white, wavy)
            BeardShape().fill(LinearGradient(colors: [white, whiteShade], startPoint: .top, endPoint: .bottom))
                .frame(width: 58, height: 52).position(x: 60, y: 82)
            // head
            Circle().fill(skin).frame(width: 56, height: 56).position(x: 60, y: 46)
            Ellipse().fill(Color.white.opacity(0.35)).frame(width: 18, height: 9).rotationEffect(.degrees(-20)).position(x: 50, y: 26)
            // fringe of white hair
            ForEach([-1.0, 1.0], id: \.self) { s in
                Ellipse().fill(white).frame(width: 18, height: 30).position(x: 60 + s * 27, y: 48)
            }
            // ears
            // brows + eyes
            let up: CGFloat = mood == .shock || mood == .eureka ? -4 : 0
            ForEach([-1.0, 1.0], id: \.self) { s in
                Capsule().fill(white).frame(width: 13, height: 4)
                    .rotationEffect(.degrees(mood == .cheer ? s * -8 : s * 8))
                    .position(x: 60 + s * 11, y: 36 + up)
                if mood == .cheer {
                    EyeSmile().stroke(Color(hex: 0x2a1a10), lineWidth: 2.5).frame(width: 9, height: 5).position(x: 60 + s * 11, y: 45)
                } else {
                    Circle().fill(.white).frame(width: 11, height: 11).position(x: 60 + s * 11, y: 45)
                    Circle().fill(Color(hex: 0x2a1a10)).frame(width: 5.5, height: 5.5)
                        .position(x: 60 + s * 11 + (mood == .watch ? 2.5 : 0), y: 45 + (mood == .watch ? 1 : 0))
                }
            }
            // nose + cheeks
            Ellipse().fill(skinDark).frame(width: 10, height: 13).position(x: 60, y: 53)
            ForEach([-1.0, 1.0], id: \.self) { s in
                Circle().fill(Color(hex: 0xf08a8a).opacity(0.45)).frame(width: 10).position(x: 60 + s * 17, y: 56)
            }
            // moustache + mouth
            MoustacheShape().fill(white).frame(width: 30, height: 9).position(x: 60, y: 62)
            Group {
                switch mood {
                case .watch: Capsule().fill(Color(hex: 0x7a3a2a)).frame(width: 10, height: 3)
                case .cheer: SmileShape().fill(Color(hex: 0x7a3a2a)).frame(width: 18, height: 9)
                case .shock, .eureka: Ellipse().fill(Color(hex: 0x5a1f14)).frame(width: 12, height: mood == .eureka ? 16 : 12)
                }
            }
            .position(x: 60, y: 70)
        }
        .frame(width: 120, height: 220)
        .animation(.spring(response: 0.3, dampingFraction: 0.55), value: mood)
    }
}

private struct BeardShape: Shape {
    func path(in r: CGRect) -> Path {
        Path { p in
            p.move(to: CGPoint(x: r.minX, y: r.minY))
            p.addQuadCurve(to: CGPoint(x: r.maxX, y: r.minY), control: CGPoint(x: r.midX, y: r.minY + 14))
            p.addCurve(to: CGPoint(x: r.midX, y: r.maxY), control1: CGPoint(x: r.maxX, y: r.maxY * 0.6), control2: CGPoint(x: r.midX + 14, y: r.maxY))
            p.addCurve(to: CGPoint(x: r.minX, y: r.minY), control1: CGPoint(x: r.midX - 14, y: r.maxY), control2: CGPoint(x: r.minX, y: r.maxY * 0.6))
            p.closeSubpath()
        }
    }
}

private struct MoustacheShape: Shape {
    func path(in r: CGRect) -> Path {
        Path { p in
            p.move(to: CGPoint(x: r.midX, y: r.minY))
            p.addQuadCurve(to: CGPoint(x: r.minX, y: r.maxY), control: CGPoint(x: r.minX + 4, y: r.minY))
            p.addQuadCurve(to: CGPoint(x: r.midX, y: r.midY + 1), control: CGPoint(x: r.midX - 6, y: r.maxY))
            p.addQuadCurve(to: CGPoint(x: r.maxX, y: r.maxY), control: CGPoint(x: r.midX + 6, y: r.maxY))
            p.addQuadCurve(to: CGPoint(x: r.midX, y: r.minY), control: CGPoint(x: r.maxX - 4, y: r.minY))
        }
    }
}

private struct SmileShape: Shape {
    func path(in r: CGRect) -> Path {
        Path { p in
            p.move(to: CGPoint(x: r.minX, y: r.minY))
            p.addQuadCurve(to: CGPoint(x: r.maxX, y: r.minY), control: CGPoint(x: r.midX, y: r.maxY * 1.6))
            p.closeSubpath()
        }
    }
}

private struct EyeSmile: Shape {
    func path(in r: CGRect) -> Path {
        Path { p in
            p.move(to: CGPoint(x: r.minX, y: r.maxY))
            p.addQuadCurve(to: CGPoint(x: r.maxX, y: r.maxY), control: CGPoint(x: r.midX, y: r.minY - 3))
        }
    }
}

// MARK: Backdrop

/// A Roman bath hall: warm plaster, a red frieze, an arched window onto smoking Vesuvius,
/// columns, a hanging lamp, and a mosaic floor.
private struct BathHall: View {
    var body: some View {
        GeometryReader { g in
            let W = g.size.width, H = g.size.height
            ZStack {
                LinearGradient(colors: [Color(hex: 0xf0d6ac), Color(hex: 0xe2b886)], startPoint: .top, endPoint: .bottom)
                // red frieze + key pattern
                Rectangle().fill(Color(hex: 0x9a3b2e)).frame(height: 16).position(x: W / 2, y: H * 0.07)
                VesMosaicBand(a: 0x9a3b2e, b: 0x2f5d8a).frame(height: 10).position(x: W / 2, y: H * 0.085)
                // arched window with the volcano
                ZStack {
                    ArchWindow().fill(LinearGradient(colors: [Color(hex: 0x7cc3ea), Color(hex: 0xf6e3bf)], startPoint: .top, endPoint: .bottom))
                    VesMountain(smoke: true).frame(width: 150, height: 90).offset(x: 10, y: 52)
                    ArchWindow().stroke(Color(hex: 0xb0814a), lineWidth: 6)
                }
                .frame(width: 140, height: 170)
                .clipShape(ArchWindow())
                .overlay(ArchWindow().stroke(Color(hex: 0xb0814a), lineWidth: 6))
                .position(x: W * 0.5, y: H * 0.33)
                // columns
                let off = W > H ? min(W * 0.45, ArcadeLayout.columnWidth / 2 + 40) : W * 0.44
                ForEach([-1.0, 1.0], id: \.self) { s in
                    VesColumn().frame(width: 30, height: H * 0.5).position(x: W / 2 + s * off, y: H * 0.36)
                }
                // floor
                Rectangle().fill(Color(hex: 0xd9c7a4)).frame(height: H * 0.2).position(x: W / 2, y: H * 0.9)
                VesMosaicBand().frame(height: 12).position(x: W / 2, y: H * 0.8)
            }
        }
    }
}

private struct ArchWindow: Shape {
    func path(in r: CGRect) -> Path {
        Path { p in
            let rad = r.width / 2
            p.move(to: CGPoint(x: r.minX, y: r.maxY))
            p.addLine(to: CGPoint(x: r.minX, y: r.minY + rad))
            p.addArc(center: CGPoint(x: r.midX, y: r.minY + rad), radius: rad, startAngle: .degrees(180), endAngle: .degrees(0), clockwise: false)
            p.addLine(to: CGPoint(x: r.maxX, y: r.maxY))
            p.closeSubpath()
        }
    }
}
