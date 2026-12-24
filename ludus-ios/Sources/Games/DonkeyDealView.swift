import SwiftUI

// MARK: - Market Day (Market · Money & life skills) — comparing, budgeting, change
//
// (GameID `donkeyDeal` — the slot that was "Donkey Deals" — so laurels already earned still count.)
//
// Asellus the donkey takes the family cart to market. Each trip starts at home with a shopping
// list and a purse of money. The cart trots down the street (the town scrolls past) and stops at
// 3–4 market moments, each one a decision with a REAL consequence for the purse:
//   • which stall sells the apples cheaper (2 stalls with pennies drawn → 3–4 stalls, cents, then
//     dollars-and-cents traps: $2.05 vs $2.50, 99¢ vs $1.05);
//   • "you need 6 eggs" — which pack is the better deal (no dominated pairs: a bigger pack always
//     costs more in total, so only the price EACH decides);
//   • a treat stall (a want) — can you buy it and still afford the bread on your list?
//   • % off vs a plain price, and "buy 2 get 1 free" vs a 3-pack;
//   • and last, the bakery: pay for the bread and check your change.
// The stall you pick is the one you pay: overspend early and the purse may be too light for the
// bread at the end. Home again, the cart unloads what you bought and a new list begins.
//
// Difficulty is continuous (`d`). Kinds arrive at 1 (cheaper + change), 2.0 (treat), 3.4
// (dollars-and-cents traps), 4.4 (pack deals), 6.6 (% off), 7.6 (buy 2 get 1 free). Pennies are
// drawn and 2 choices until 2.6. The market bell (a timer) starts at 5.6 — 1.2 after the last
// new kind and 1.0 before the next — and is half as long again for any kind still new.

// MARK: Content

enum MDKind: Int, CaseIterable { case cheaper, treat, decimal, deal, percent, b2g1, change }

/// Where each kind fades in (GameKit `tier` starts) — also drives the "still new" timer bonus.
private func mdStart(_ k: MDKind) -> Double {
    switch k {
    case .cheaper, .change: return 1
    case .treat: return 2.0
    case .decimal: return 3.4
    case .deal: return 4.4
    case .percent: return 6.6
    case .b2g1: return 7.6
    }
}

private let mdTimerFrom = 5.6

/// Seconds on the market bell for a moment of `kind` at difficulty `d` (0 = no bell).
private func mdPatience(_ kind: MDKind, d: Double) -> Double {
    guard d >= mdTimerFrom else { return 0 }
    let t = max(0, min(1, (d - mdTimerFrom) / (10 - mdTimerFrom)))
    var s = 30 - 15 * t
    switch kind {
    case .cheaper: s *= 0.7
    case .decimal, .treat: s *= 0.8
    case .change: s *= 1
    case .deal, .percent, .b2g1: s *= 1.3
    }
    if d < mdStart(kind) + 1.2 { s *= 1.5 }       // a kind still new gets a generous bell
    return s
}

enum MDDeal: Hashable { case plain, b2g1, pack, each }

struct MDOption {
    var pic: String
    var count = 1               // how many of `pic` to draw (a pack)
    var title: String           // the big line on the sign
    var ribbon = ""             // "25% OFF", "BUY 2 GET 1 FREE"
    var sub = ""
    var pennies = 0             // pennies drawn under the price (Gradus I)
    var coins: [USMoney] = []   // change options: the coins drawn
    var cost = 0                // what choosing it takes from the purse (cents)
    var work = ""               // revealed under the stall after answering ("= 20¢ each")
    // Raw numbers (the self-check recomputes the answer from these alone)
    var size = 1
    var total = 0               // the sign's price in cents (each price for `each`/`b2g1`)
    var pct = 0
    var deal: MDDeal = .plain
}

struct MDStop {
    var kind: MDKind
    var pic: String             // the list item's emoji
    var name: String            // "apples"
    var ask = ""
    var say = ""
    var hint = ""               // the line under the question before answering
    var options: [MDOption] = []
    var correct = 0
    var why = ""
    var need = 1                // deal / b2g1: how many you need
    var listSlot: Int?          // index into the trip's list (nil = the treat)
    // treat / change
    var bread = 0, tender = 0, purseAt = 0
    var noMoney = false         // bakery reached without enough for the bread
}

struct MDTrip {
    var stops: [MDStop]
    var list: [(pic: String, label: String)]
    var purse: Int
}

private struct MDGood { let pic: String, one: String, many: String }
private let mdProduce: [MDGood] = [
    .init(pic: "🍎", one: "apple", many: "apples"), .init(pic: "🍐", one: "pear", many: "pears"),
    .init(pic: "🥕", one: "carrot", many: "carrots"), .init(pic: "🥚", one: "egg", many: "eggs"),
    .init(pic: "🍋", one: "lemon", many: "lemons"), .init(pic: "🧅", one: "onion", many: "onions"),
    .init(pic: "🍑", one: "peach", many: "peaches"), .init(pic: "🧄", one: "garlic bulb", many: "garlic"),
    .init(pic: "🍇", one: "bunch of grapes", many: "grapes"), .init(pic: "🧀", one: "cheese", many: "cheese"),
    .init(pic: "🐟", one: "fish", many: "fish"), .init(pic: "🍯", one: "honey pot", many: "honey"),
]
/// Things counted in packs (plural names that read well as "6 eggs").
private let mdCountable: [MDGood] = [
    .init(pic: "🥚", one: "egg", many: "eggs"), .init(pic: "🍎", one: "apple", many: "apples"),
    .init(pic: "🍋", one: "lemon", many: "lemons"), .init(pic: "🍐", one: "pear", many: "pears"),
    .init(pic: "🧅", one: "onion", many: "onions"), .init(pic: "🍑", one: "peach", many: "peaches"),
    .init(pic: "🕯️", one: "candle", many: "candles"), .init(pic: "🧼", one: "soap bar", many: "soap bars"),
]
private let mdBig: [MDGood] = [
    .init(pic: "🍉", one: "melon", many: "melons"), .init(pic: "🍍", one: "pineapple", many: "pineapples"),
    .init(pic: "🥥", one: "coconut", many: "coconuts"), .init(pic: "🕯️", one: "candle", many: "candles"),
    .init(pic: "🧺", one: "basket", many: "baskets"), .init(pic: "🏺", one: "jar", many: "jars"),
]
private let mdPricey: [MDGood] = [
    .init(pic: "🧥", one: "warm cloak", many: ""), .init(pic: "👡", one: "pair of sandals", many: ""),
    .init(pic: "🏺", one: "big vase", many: ""), .init(pic: "🪔", one: "oil lamp", many: ""),
    .init(pic: "🎒", one: "school bag", many: ""), .init(pic: "🧣", one: "scarf", many: ""),
    .init(pic: "🪴", one: "plant pot", many: ""),
]
private let mdTreats: [MDGood] = [
    .init(pic: "🧁", one: "cupcake", many: ""), .init(pic: "🍭", one: "lollipop", many: ""),
    .init(pic: "🍦", one: "ice cream", many: ""), .init(pic: "🎈", one: "balloon", many: ""),
    .init(pic: "🪀", one: "yo-yo", many: ""), .init(pic: "🍩", one: "doughnut", many: ""),
    .init(pic: "🥨", one: "pretzel", many: ""), .init(pic: "🪁", one: "kite", many: ""),
]

/// Money as words, for the voice ("35 cents", "2 dollars and 5 cents").
func mdSay(_ c: Int) -> String {
    if c < 100 { return c == 1 ? "1 cent" : "\(c) cents" }
    let dd = c / 100, r = c % 100
    let dollars = "\(dd) dollar\(dd == 1 ? "" : "s")"
    return r == 0 ? dollars : dollars + " and " + (r == 1 ? "1 cent" : "\(r) cents")
}

/// Money on a sign: 45¢ / $1.25 / $2 (as `usMoney`), or always dollars-and-cents (`dollars`).
private func mdMoney(_ c: Int, dollars: Bool = false) -> String {
    dollars && c >= 100 ? usDollars(c) : usMoney(c)
}

private func mdShuffle(_ opts: [MDOption], correct: Int) -> ([MDOption], Int) {
    let idx = Array(opts.indices).diceShuffled()
    return (idx.map { opts[$0] }, idx.firstIndex(of: correct)!)
}

/// Index of the smallest value (callers guarantee it's unique).
private func mdArgMin(_ v: [Int]) -> Int { v.indices.min(by: { v[$0] < v[$1] })! }

// --- Which stall is cheaper (pictures + pennies → cents) -----------------------------------

@MainActor private func mdCheaper(_ m: ArcadeModel, _ g: MDGood) -> MDStop {
    let d = m.d
    let n = d < 2.6 ? 2 : m.rampInt(2, 4, from: 2.6, to: 5.5)
    var prices: [Int] = []
    if d < 2.6 {
        let top = m.rampInt(6, 10, to: 2.4)
        while prices.count < n {
            let p = LudusDice.int(1...top)
            if prices.allSatisfy({ abs($0 - p) >= 2 }) { prices.append(p) }
        }
    } else {
        let top = m.rampInt(10, 19, from: 2.6, to: 4)
        while prices.count < n {
            let p = 5 * LudusDice.int(2...top)
            if !prices.contains(p) { prices.append(p) }
        }
    }
    let best = mdArgMin(prices)
    let opts = prices.map { p in
        MDOption(pic: g.pic, title: usMoney(p), pennies: d < 2.6 ? p : 0, cost: p, total: p)
    }
    let (o, c) = mdShuffle(opts, correct: best)
    let word = n == 2 ? "CHEAPER" : "CHEAPEST"
    return MDStop(kind: .cheaper, pic: g.pic, name: g.many,
                  ask: "\(g.many.capitalized): which stall is \(word)?",
                  say: "Which stall sells \(g.many) \(n == 2 ? "cheaper" : "cheapest")?",
                  hint: d < 2.6 ? "Fewer pennies = cheaper" : "Lowest price wins",
                  options: o, correct: c,
                  why: "\(usMoney(prices[best])) is the lowest price")
}

// --- Dollars-and-cents traps -------------------------------------------------------------

@MainActor private func mdDecimal(_ m: ArcadeModel, _ g: MDGood) -> MDStop {
    let n = m.rampInt(2, 4, from: 3.4, to: 6)
    let D = LudusDice.int(1...m.rampInt(3, 9, from: 3.4, to: 6))
    let traps = [(5, 50), (4, 40), (15, 51), (45, 54), (9, 90), (25, 52), (6, 60)]
    let (a, b) = traps.dicePick()!
    var prices = [D * 100 + a, D * 100 + b]
    var extras = [D * 100 + LudusDice.int(10...95), (D + 1) * 100 + LudusDice.int(1...9)]
    if D >= 1 { extras.append((D - 1) * 100 + 99) }       // 99¢ vs $1.05, $2.99 vs $3.05
    extras = extras.diceShuffled()
    for e in extras where prices.count < n && !prices.contains(e) { prices.append(e) }
    while prices.count < n {
        let e = D * 100 + LudusDice.int(1...99)
        if !prices.contains(e) { prices.append(e) }
    }
    let best = mdArgMin(prices)
    let opts = prices.map { p in MDOption(pic: g.pic, title: mdMoney(p, dollars: true), cost: p, total: p) }
    let (o, c) = mdShuffle(opts, correct: best)
    let word = n == 2 ? "CHEAPER" : "CHEAPEST"
    return MDStop(kind: .decimal, pic: g.pic, name: g.many,
                  ask: "\(g.many.capitalized): which stall is \(word)?",
                  say: "Which stall sells \(g.many) \(n == 2 ? "cheaper" : "cheapest")?",
                  hint: "Dollars first, then dimes, then pennies",
                  options: o, correct: c,
                  why: "\(mdMoney(prices[best], dollars: true)) is the lowest — dollars first, then dimes")
}

// --- Pack deals: you need N; which pack is the better deal --------------------------------

/// The deal check shared by the generator and the self-check: no pack may be "more items for
/// less (or the same) money" than another — that comparison needs no maths.
func mdDominated(_ opts: [(size: Int, total: Int)]) -> Bool {
    for a in opts { for b in opts where a.size > b.size && a.total <= b.total { return true } }
    return false
}

@MainActor private func mdDeal(_ m: ArcadeModel, _ g: MDGood) -> MDStop? {
    let d = m.d
    let needs = d < 5.5 ? [4, 6] : (d < 7 ? [4, 6, 8, 10] : [6, 8, 10, 12])
    let N = needs.dicePick()!
    let divs = (1...N).filter { N % $0 == 0 }
    let n = min(divs.count, m.rampInt(2, 4, from: 4.4, to: 7.5))
    for _ in 0..<600 {
        let sizes = Array(divs.diceShuffled().prefix(n)).sorted()
        let units: [Int] = sizes.map { _ in d < 6 ? 5 * LudusDice.int(2...9) : LudusDice.int(8...60) }
        guard Set(units).count == n else { continue }
        let gap = d < 6 ? 5 : 2
        let su = units.sorted()
        guard zip(su, su.dropFirst()).allSatisfy({ $1 - $0 >= gap }) else { continue }
        let totals = zip(sizes, units).map { $0 * $1 }
        guard !mdDominated(Array(zip(sizes, totals)).map { (size: $0.0, total: $0.1) }) else { continue }
        let best = mdArgMin(units)
        let opts: [MDOption] = sizes.indices.map { i in
            let s = sizes[i], t = totals[i], u = units[i]
            return MDOption(pic: g.pic, count: s,
                            title: s == 1 ? "\(usMoney(u)) each" : "\(s) for \(usMoney(t))",
                            cost: N * u, work: "\(usMoney(u)) each",
                            size: s, total: t, deal: s == 1 ? .each : .pack)
        }
        let (o, c) = mdShuffle(opts, correct: best)
        let word = n == 2 ? "BETTER" : "BEST"
        return MDStop(kind: .deal, pic: g.pic, name: g.many,
                      ask: "You need \(N) \(g.many). Which is the \(word) DEAL?",
                      say: "You need \(N) \(g.many). Which is the \(n == 2 ? "better" : "best") deal?",
                      hint: "Work out the price of ONE",
                      options: o, correct: c,
                      why: "\(usMoney(units[best])) each is cheapest — \(N) for \(usMoney(N * units[best]))", need: N)
    }
    return nil
}

// --- % off vs a plain price ---------------------------------------------------------------

@MainActor private func mdPercent(_ m: ArcadeModel, _ g: MDGood) -> MDStop? {
    let d = m.d
    let n = m.rampInt(2, 3, from: 6.6, to: 8.2)
    let pcts = d < 7.5 ? [10, 20, 25, 50] : [10, 20, 25, 50, 30, 40, 75, 15]
    for _ in 0..<600 {
        var opts: [MDOption] = []
        var effs: [Int] = []
        var bases: [Int] = []
        // One (or two) discounts…
        let discounts = n == 3 && LudusDice.coin() ? 2 : 1
        for _ in 0..<discounts {
            let p = pcts.dicePick()!
            let step = 100 / [100, p].reduce(100) { gcdInt($0, $1) }   // base × p ÷ 100 whole
            let base = step * LudusDice.int(max(1, 8 / step + 1)...max(2, (d > 8 ? 90 : 60) / step))
            let eff = base - base * p / 100
            opts.append(MDOption(pic: g.pic, title: "$\(base)", ribbon: "\(p)% OFF", cost: eff * 100,
                                 work: "= $\(eff)", total: base * 100, pct: p))
            effs.append(eff); bases.append(base)
        }
        // …and plain prices close to them.
        while opts.count < n {
            let ref = effs.dicePick()!
            let plain = ref + (LudusDice.coin() ? 1 : -1) * LudusDice.int(1...max(2, ref / 4))
            opts.append(MDOption(pic: g.pic, title: "$\(plain)", cost: plain * 100, work: "= $\(plain)", total: plain * 100))
            effs.append(plain)
        }
        guard Set(effs).count == n, effs.allSatisfy({ $0 > 0 }) else { continue }
        // A plain price at or above a sale's ORIGINAL price is obviously worse — no maths needed.
        let plains = effs[discounts...]
        guard plains.allSatisfy({ p in bases.allSatisfy { p < $0 } }) else { continue }
        // Two sales where one is as cheap or cheaper before AND a bigger cut: no maths needed.
        let sales = opts.filter { $0.pct > 0 }
        guard !mdObviousSales(sales.map { (base: $0.total, pct: $0.pct) }) else { continue }
        let best = mdArgMin(effs)
        let (o, c) = mdShuffle(opts, correct: best)
        return MDStop(kind: .percent, pic: g.pic, name: mdA(g.one),
                      ask: "\(mdA(g.one, cap: true)): which costs \(n == 2 ? "LESS" : "LEAST")?",
                      say: "\(mdA(g.one, cap: true)). Which costs \(n == 2 ? "less" : "least")?",
                      hint: "Take the % off first",
                      options: o, correct: c,
                      why: "$\(effs[best]) is the lowest after the discount")
    }
    return nil
}

/// True when some sale starts no dearer than another AND takes at least as much off.
func mdObviousSales(_ s: [(base: Int, pct: Int)]) -> Bool {
    for i in s.indices { for j in s.indices where i != j && s[i].base <= s[j].base && s[i].pct >= s[j].pct { return true } }
    return false
}

private func gcdInt(_ a: Int, _ b: Int) -> Int { b == 0 ? a : gcdInt(b, a % b) }

// --- Buy 2 get 1 free vs a 3-pack ----------------------------------------------------------

@MainActor private func mdB2G1(_ m: ArcadeModel, _ g: MDGood) -> MDStop? {
    let n = m.rampInt(2, 3, from: 7.6, to: 9)
    for _ in 0..<600 {
        let E = 5 * LudusDice.int(10...60)           // $0.50 – $3.00 each
        let free = 2 * E
        let P = free + 5 * (LudusDice.coin() ? 1 : -1) * LudusDice.int(2...max(3, E / 20))
        var opts = [
            MDOption(pic: g.pic, count: 3, title: "\(usDollars(E)) each", ribbon: "BUY 2 GET 1 FREE", cost: free,
                     work: "3 cost \(usDollars(free))", total: E, deal: .b2g1),
            MDOption(pic: g.pic, count: 3, title: "3 for \(usDollars(P))", cost: P,
                     work: "3 cost \(usDollars(P))", size: 3, total: P, deal: .pack),
        ]
        var costs = [free, P]
        if n == 3 {
            let F = free / 3 + 5 * LudusDice.int(-3...3)     // a plain price each, close to the deals
            let F5 = max(5, F - F % 5)
            guard F5 != E else { continue }
            opts.append(MDOption(pic: g.pic, count: 3, title: "\(usDollars(F5)) each", cost: 3 * F5,
                                 work: "3 cost \(usDollars(3 * F5))", total: F5, deal: .each))
            costs.append(3 * F5)
        }
        guard P > 0, Set(costs).count == n else { continue }
        let sc = costs.sorted()
        guard zip(sc, sc.dropFirst()).allSatisfy({ $1 - $0 >= 10 }) else { continue }
        // The 3-pack must cost more than ONE at the plain price, or it's obviously the deal.
        guard P > E else { continue }
        let best = mdArgMin(costs)
        let (o, c) = mdShuffle(opts, correct: best)
        return MDStop(kind: .b2g1, pic: g.pic, name: g.many,
                      ask: "You need 3 \(g.many). Which costs \(n == 2 ? "LESS" : "LEAST")?",
                      say: "You need 3 \(g.many). Which costs \(n == 2 ? "less" : "least")?",
                      hint: "What do 3 cost each way?",
                      options: o, correct: c,
                      why: "\(usDollars(costs[best])) for 3 is the lowest", need: 3)
    }
    return nil
}

// --- Treat stall: buy it and still afford the bread? ---------------------------------------

/// "a cupcake" / "an ice cream".
func mdA(_ w: String, cap: Bool = false) -> String {
    let an = "aeiou".contains(w.lowercased().first ?? "x")
    return (cap ? (an ? "An" : "A") : (an ? "an" : "a")) + " " + w
}

private let mdToys: [MDGood] = [
    .init(pic: "🪀", one: "yo-yo", many: ""), .init(pic: "🪁", one: "kite", many: ""),
    .init(pic: "🧸", one: "teddy bear", many: ""), .init(pic: "⚽️", one: "ball", many: ""),
    .init(pic: "🎨", one: "paint set", many: ""), .init(pic: "🛶", one: "toy boat", many: ""),
]

/// Built on arrival, from what is really in the purse now. The price sits close to what can be
/// spared (just under or just over), so it's a real decision, and stays a believable price.
@MainActor func mdTreat(_ m: ArcadeModel, purse P: Int, bread b: Int) -> MDStop {
    let d = m.d
    let (lo, cap, step) = d < 2.6 ? (1, 12, 1) : (d < 4 ? (5, 95, 5) : (25, 500, 5))
    let margin = P - b
    let gap = d < 3 ? 1 : 0                     // young players: no exactly-enough edge
    let dearFrom = max(lo, margin + 1 + gap)
    var T: Int
    if margin >= lo + gap && (LudusDice.coin() || dearFrom > cap) {
        // Affordable: T <= margin.
        let top = min(cap, margin - gap)
        let spread = max(step * 3, margin / 2)
        T = LudusDice.int(max(lo, top - spread)...top)
        T = max(lo, T - T % step)
    } else {
        // Too dear: P - T < bread.
        let spread = max(step * 3, max(0, margin) / 3)
        // …but within the purse when it can be (so you COULD buy it — just not and the bread too).
        let upper = P >= dearFrom ? min(cap, dearFrom + spread, P) : dearFrom
        T = LudusDice.int(dearFrom...max(dearFrom, upper))
        T = (T + step - 1) / step * step
        if T > P && T - step >= dearFrom { T -= step }
    }
    let g = (T > 150 ? mdToys : mdTreats).dicePick()!
    let buy = P - T >= b
    // A factual question, not a value judgement: YES buys it, NO walks on.
    let opts = [
        MDOption(pic: g.pic, title: "YES", ribbon: usMoney(T), sub: "Buy the \(g.one)",
                 pennies: d < 2.6 ? T : 0, cost: T, total: T),
        MDOption(pic: "👛", title: "NO", sub: "Not enough", cost: 0, total: 0, deal: .each),
    ]
    let left = P - T
    let why: String
    if buy {
        why = "\(usMoney(P)) − \(usMoney(T)) = \(usMoney(left)) — still enough for bread (\(usMoney(b)))"
    } else if left >= 0 {
        why = "\(usMoney(P)) − \(usMoney(T)) = \(usMoney(left)) — not enough for bread (\(usMoney(b)))"
    } else {
        why = "Only \(usMoney(P)) — no, not even for the \(g.one)"
    }
    return MDStop(kind: .treat, pic: g.pic, name: g.one,
                  ask: "\(mdA(g.one, cap: true)) for \(usMoney(T)): can you buy it AND still afford the bread?",
                  say: "\(mdA(g.one, cap: true)) for \(mdSay(T)). You have \(mdSay(P)), and bread costs \(mdSay(b)). Can you buy it, and still afford the bread?",
                  hint: "You have \(usMoney(P)) · bread is \(usMoney(b))",
                  options: opts, correct: buy ? 0 : 1, why: why,
                  bread: b, tender: 0, purseAt: P)
}

// --- The bakery: pay and check the change --------------------------------------------------

/// The bread's price and the coin/bill you'll pay with, picked when the trip is planned.
@MainActor private func mdBread(_ m: ArcadeModel, treat: Bool = false) -> (bread: Int, tender: Int) {
    let d = m.d
    if d < 2.6 { return (LudusDice.int(3...8), 10) }
    if d < 4 {
        return LudusDice.coin() ? (LudusDice.int(11...22), 25) : (5 * LudusDice.int(7...19), 100)
    }
    if d < 6 {
        return LudusDice.coin() ? (LudusDice.int(41...97), 100) : (LudusDice.int(105...480), 500)
    }
    // A loaf stays a loaf ($1–$5); the bigger bill makes the change harder.
    // (A treat trip keeps to the $5 bill, so a treat can be "just too dear" at a sane price.)
    return (LudusDice.int(105...480), !treat && LudusDice.coin() ? 1000 : 500)
}

private func mdTenderName(_ t: Int) -> (text: String, said: String) {
    switch t {
    case 10: return ("a dime (10¢)", "a dime")
    case 25: return ("a quarter (25¢)", "a quarter")
    case 100: return ("a $1 bill", "a one-dollar bill")
    case 500: return ("a $5 bill", "a five-dollar bill")
    case 1000: return ("a $10 bill", "a ten-dollar bill")
    default: return ("a $20 bill", "a twenty-dollar bill")
    }
}

@MainActor func mdChange(_ m: ArcadeModel, purse P: Int, bread b: Int, tender T0: Int) -> MDStop {
    let d = m.d
    let g = MDGood(pic: "🍞", one: "bread", many: "bread")
    guard P >= b else {
        return MDStop(kind: .change, pic: g.pic, name: "bread",
                      ask: "Bread is \(usMoney(b)) — you only have \(usMoney(P))!",
                      say: "Oh no! Bread costs \(mdSay(b)), and you only have \(mdSay(P)). No bread today.",
                      hint: "", options: [], correct: 0,
                      why: "No bread today — spend carefully next trip!",
                      bread: b, tender: T0, purseAt: P, noMoney: true)
    }
    let paysTender = P >= T0
    let given = paysTender ? T0 : P
    let c = given - b
    let n = d < 2.6 ? 2 : m.rampInt(3, 4, from: 2.6, to: 5.5)
    var deltas: [Int]
    if d < 2.6 { deltas = [1, -1, 2, -2] }
    else if c < 100 { deltas = [10, -10, 5, -5, 1, -1] }
    else { deltas = [100, -100, 10, -10, 5, -5, 1] }
    var values = [c]
    for dl in deltas.diceShuffled() where values.count < n {
        let v = c + dl
        if v >= 0 && v <= given && !values.contains(v) { values.append(v) }
    }
    var k = 3
    while values.count < n { if !values.contains(c + k) { values.append(c + k) }; k += 1 }
    let opts = values.map { v in
        MDOption(pic: "🪙", title: v == 0 ? (paysTender ? "No change" : "Nothing left") : usMoney(v),
                 pennies: d < 2.6 ? v : 0,
                 coins: d >= 2.6 && v > 0 && v < 100 ? usFewest(v, from: USMoney.coins) : [],
                 cost: 0, total: v)
    }
    let (o, cc) = mdShuffle(opts, correct: 0)
    let tn = mdTenderName(T0)
    let ask: String, say: String, hint: String, why: String
    if paysTender {
        ask = "Bread is \(usMoney(b)). You pay with \(tn.text). Your change?"
        say = "Bread costs \(mdSay(b)). You pay with \(tn.said). How much change do you get?"
        hint = "Count up from \(usMoney(b)) to \(usMoney(T0))"
        why = "\(usMoney(b)) + \(usMoney(c)) = \(usMoney(T0)) — change \(usMoney(c))"
    } else {
        ask = "Bread is \(usMoney(b)). You have \(usMoney(P)). How much is left?"
        say = "Bread costs \(mdSay(b)). You have \(mdSay(P)). How much is left after you pay?"
        hint = "Count up from \(usMoney(b)) to \(usMoney(P))"
        why = "\(usMoney(P)) − \(usMoney(b)) = \(usMoney(c))"
    }
    return MDStop(kind: .change, pic: g.pic, name: "bread", ask: ask, say: say, hint: hint,
                  options: o, correct: cc, why: why, bread: b, tender: paysTender ? T0 : 0, purseAt: P)
}

// --- A whole trip ------------------------------------------------------------------------

/// Plans a trip at the current difficulty: 2–3 decision stalls (the last maybe a treat), then the
/// bakery. The purse holds exactly enough for the best choice at every stall plus the coin or bill
/// you'll pay the baker with — so every overspend comes out of the bread money.
@MainActor func mdPlan(_ m: ArcadeModel) -> MDTrip {
    let decisions = m.rampInt(2, 3, from: 2.4, to: 3.4)
    var treat = m.chance(0.55, from: mdStart(.treat), to: 3.5)
    #if DEBUG
    // LUDUS_MD_TREAT=1: every trip from d 2.0 has a treat stop (for checking it).
    if ProcessInfo.processInfo.environment["LUDUS_MD_TREAT"] != nil && m.d >= mdStart(.treat) { treat = true }
    #endif
    var stops: [MDStop] = []
    var used = Set<String>()
    func pick(_ pool: [MDGood]) -> MDGood {
        let fresh = pool.filter { !used.contains($0.pic) }
        let g = (fresh.isEmpty ? pool : fresh).dicePick()!
        used.insert(g.pic); return g
    }
    let real = treat ? decisions - 1 : decisions
    for _ in 0..<max(1, real) {
        var s: MDStop?
        // Superseded stall kinds stay as light review (keep 0.08, was 0.25): the bakery's change is
        // already a fixed easier stop on every trip, so the top trips are mostly the newest deals.
        var t = m.tier([1, 3.4, 4.4, 6.6, 7.6], keep: 0.08)
        #if DEBUG
        // LUDUS_MD_KIND=cheaper|decimal|deal|percent|b2g1: every decision stall is that kind (captures).
        if let k = ProcessInfo.processInfo.environment["LUDUS_MD_KIND"],
           let f = ["cheaper": 0, "decimal": 1, "deal": 2, "percent": 3, "b2g1": 4][k] { t = f }
        #endif
        switch t {
        case 1: s = mdDecimal(m, pick(mdProduce))
        case 2: s = mdDeal(m, pick(mdCountable))
        case 3: s = mdPercent(m, pick(mdPricey))
        case 4: s = mdB2G1(m, pick(mdBig))
        default: s = nil
        }
        stops.append(s ?? mdCheaper(m, pick(mdProduce)))
    }
    var list: [(pic: String, label: String)] = []
    for i in stops.indices {
        stops[i].listSlot = list.count
        let s = stops[i]
        list.append((s.pic, s.need > 1 ? "\(s.need)" : ""))
    }
    let (b, T0) = mdBread(m, treat: treat)
    if treat { stops.append(MDStop(kind: .treat, pic: "🍬", name: "treat", bread: b)) }
    stops.append(MDStop(kind: .change, pic: "🍞", name: "bread", listSlot: list.count, bread: b, tender: T0))
    list.append(("🍞", usMoney(b)))
    let best = stops.filter { $0.kind != .treat && $0.kind != .change }.map { $0.options[$0.correct].cost }.reduce(0, +)
    return MDTrip(stops: stops, list: list, purse: best + T0)
}

// MARK: - Model

@MainActor
final class MarketDayModel: ArcadeModel {
    enum Stage { case setOff, travel, choosing, trotting, done, home }
    enum Got { case pending, bought, missed }

    @Published var stops: [MDStop] = []
    @Published var at = -1
    @Published var stage: Stage = .setOff
    @Published var purse = 0
    @Published var list: [(pic: String, label: String)] = []
    @Published var got: [Got] = []
    @Published var haul: [String] = []
    @Published var chosen: Int?
    @Published var right: Bool?
    @Published var note = ""             // a consequence line ("Not enough money!")
    @Published var serial = 0
    @Published var deadline: Date?
    @Published var patience: Double = 0
    @Published var paid: (amount: Int, serial: Int) = (0, 0)
    @Published var unloaded = 0
    @Published var homeLine = ""
    // Travel: the camera is a pure function of time between two stop positions.
    @Published var travelFrom: Double = 0
    @Published var travelTo: Double = 0
    @Published var travelStart: Date?
    let travelDur = 1.9
    @Published var tripBase: Double = 0

    /// About 75 s a level for a child: ~13 s a stop at I → 15 s by VI: 5 a level (65–75 s).
    override func perLevel(_ level: Int) -> Int { 5 }

    init() { super.init(key: GameID.donkeyDeal.rawValue) }

    var stop: MDStop? { stops.indices.contains(at) ? stops[at] : nil }
    /// Stops sit 1.3 screens apart, so one stop's stalls leave before the next one's arrive.
    static let gap = 1.3
    func position(of i: Int) -> Double { tripBase + Double(i + 1) * Self.gap }
    var homePos: Double { position(of: stops.count) }

    func travel(at t: Date) -> Double {
        guard let s = travelStart else { return travelTo }
        let f = max(0, min(1, t.timeIntervalSince(s) / travelDur))
        let e = f < 0.5 ? 2 * f * f : 1 - pow(-2 * f + 2, 2) / 2
        return travelFrom + (travelTo - travelFrom) * e
    }

    override func onBegin() {
        #if DEBUG
        let env = ProcessInfo.processInfo.environment
        if env["LUDUS_SELFCHECK"] != nil || env["LUDUS_SELFTEST"] != nil { selfCheck() }
        #endif
        newTrip(at: travelTo)
    }

    private func newTrip(at base: Double) {
        let trip = mdPlan(self)
        tripBase = base
        travelFrom = base; travelTo = base; travelStart = nil
        stops = trip.stops; list = trip.list; purse = trip.purse
        got = Array(repeating: .pending, count: trip.list.count)
        haul = []; at = -1; unloaded = 0; homeLine = ""
        chosen = nil; right = nil; note = ""; deadline = nil; patience = 0
        stage = .setOff
        serial += 1
        let s = serial
        let names = trip.stops.compactMap { $0.listSlot == nil ? nil : $0.name }
        let line = "Today's list: " + names.dropLast().joined(separator: ", ") + " and bread."
        if d < 5 {
            LibraryVoice.say(line) { [weak self] in self?.after(0.3, s) { $0.go(to: 0) } }
        } else {
            after(1.6, s) { $0.go(to: 0) }
        }
    }

    /// Runs `f` after `t` seconds if this round is still current and the game is playing.
    private func after(_ t: Double, _ s: Int, _ f: @escaping (MarketDayModel) -> Void) {
        DispatchQueue.main.asyncAfter(deadline: .now() + t) { [weak self] in
            guard let self, self.serial == s, self.phase == .playing, !self.dying else { return }
            f(self)
        }
    }

    private func go(to i: Int) {
        at = i
        chosen = nil; right = nil; note = ""; deadline = nil
        travelFrom = travel(at: Date()); travelTo = position(of: i); travelStart = Date()
        stage = .travel
        serial += 1
        let s = serial
        Sfx.play(.whoosh, volume: 0.35)
        after(travelDur, s) { $0.arrive() }
    }

    private func arrive() {
        travelStart = nil; travelFrom = travelTo
        guard let st = stop else { return home() }
        if st.kind == .treat { stops[at] = mdTreat(self, purse: purse, bread: st.bread) }
        if st.kind == .change {
            var ns = mdChange(self, purse: purse, bread: st.bread, tender: st.tender)
            ns.listSlot = st.listSlot
            stops[at] = ns
        }
        serial += 1
        let s = serial
        let cur = stops[at]
        if cur.noMoney {
            stage = .done; right = false
            if let slot = cur.listSlot { got[slot] = .missed }
            Sfx.play(.thud, volume: 0.6)
            if d < 5 { LibraryVoice.say(cur.say) }
            after(3.2, s) { $0.go(to: $0.at + 1) }
            return
        }
        stage = .choosing
        Sfx.play(.tick, volume: 0.5)
        patience = paced(mdPatience(cur.kind, d: d))   // relaxed timing: 1.5×
        if d < 5 {
            LibraryVoice.say(cur.say) { [weak self] in self?.startClock(s) }
        } else {
            after(min(3, LibraryVoice.readingTime(cur.ask) * 0.6 + 0.6), s) { $0.startClock(s) }
        }
    }

    private func startClock(_ s: Int) {
        guard serial == s, stage == .choosing, phase == .playing else { return }
        askedFor = s
        guard patience > 0 else { return }
        deadline = Date().addingTimeInterval(patience)
        after(patience, s) { m in if m.stage == .choosing { m.resolve(nil) } }
    }

    func sayAgain() { if let st = stop, stage == .choosing { LibraryVoice.say(st.say) } }

    func choose(_ i: Int) {
        guard phase == .playing, stage == .choosing, let st = stop, st.options.indices.contains(i) else { return }
        chosen = i; stage = .trotting; deadline = nil
        Sfx.play(.whoosh, volume: 0.5)
        let s = serial
        after(0.5, s) { $0.resolve(i) }
    }

    private func resolve(_ i: Int?) {
        guard phase == .playing, stage == .choosing || stage == .trotting, let st = stop else { return }
        stage = .done; deadline = nil
        let ok = i == st.correct
        right = ok
        // The consequence: the stall you chose is the one you pay.
        switch st.kind {
        case .change:
            pay(st.bread); haul.append("🍞")
            if let slot = st.listSlot { got[slot] = .bought }
        case .treat:
            if i == nil { note = "Too slow — the stall packed up!" }
            if i == 0 {
                if st.options[0].cost <= purse { pay(st.options[0].cost); haul.append(st.pic) }
                else { note = "Not enough money in the purse!" }
            }
        default:
            if let i {
                let o = st.options[i]
                if o.cost <= purse {
                    pay(o.cost); haul.append(st.pic)
                    if let slot = st.listSlot { got[slot] = .bought }
                } else {
                    note = "Not enough money in the purse!"
                    if let slot = st.listSlot { got[slot] = .missed }
                }
            } else {
                note = "Too slow — the stall packed up!"
                if let slot = st.listSlot { got[slot] = .missed }
            }
        }
        if ok {
            Sfx.play(.coin, volume: 0.7)
            hit()
        } else {
            Sfx.play(.thud, volume: 0.5)
            miss(delay: 3)
        }
        let s = serial
        after(ok ? 1.7 : 3.4, s) { $0.go(to: $0.at + 1) }
    }

    private func pay(_ c: Int) {
        guard c > 0 else { return }
        purse -= c
        paid = (c, paid.serial + 1)
    }

    private func home() {
        stage = .home
        serial += 1
        let s = serial
        let have = got.filter { $0 == .bought }.count
        let full = have == got.count
        homeLine = full ? "Home! The whole list — and \(usMoney(purse)) left over."
                        : "Home with \(have) of \(got.count) things on the list."
        if full { score += 5 }
        Sfx.play(.chomp, volume: 0.4)
        for k in haul.indices {
            after(0.35 + Double(k) * 0.32, s) { m in
                m.unloaded = k + 1
                Sfx.play(.pop, volume: 0.45)
            }
        }
        after(0.6 + Double(haul.count) * 0.32, s) { _ in Sfx.play(full ? .sparkle : .thud, volume: 0.6) }
        after(2.9 + Double(haul.count) * 0.32, s) { $0.newTrip(at: $0.homePos) }
    }

    /// The stop whose question has been said (or had time to be read): the autoplayer waits for it.
    private var askedFor = -1
    override var botReady: Bool { stage != .choosing || askedFor == serial }
    override func botAct(correct: Bool) {
        guard stage == .choosing, let st = stop, !st.options.isEmpty else { return }
        if correct { choose(st.correct) }
        else { choose(st.options.indices.filter { $0 != st.correct }.dicePick() ?? st.correct) }
    }

    #if DEBUG
    /// Brute-checks generated content: every comparison has exactly one right answer (recomputed
    /// from the raw numbers alone), no dominated pack pairs at the better-deal tier, signs match
    /// their numbers, Level I is 2 pictured choices with no bell, and the bell obeys the rule.
    private func selfCheck() {
        var errs: [String] = []
        var count = [MDKind: Int](), bigBest = 0, deals = 0, buys = 0, treats = 0, overPurse = 0
        func err(_ s: String) { errs.append(s) }
        func check(_ st: MDStop, d: Double) {
            count[st.kind, default: 0] += 1
            let o = st.options
            guard !o.isEmpty else { if !st.noMoney { err("empty \(st.kind)") }; return }
            guard o.indices.contains(st.correct) else { return err("bad index \(st.kind)") }
            if Set(o.map { $0.title + $0.ribbon }).count != o.count { err("same sign \(st.kind) \(o.map(\.title))") }
            if !(2...4).contains(o.count) { err("count \(o.count) \(st.kind)") }
            if d < 2.6 && o.count != 2 { err("Level I \(st.kind) has \(o.count) choices") }
            // The value each choice really costs for what you need (lower = right).
            var val: [Int] = []
            switch st.kind {
            case .cheaper, .decimal:
                val = o.map { $0.total }
                for x in o where x.title != (st.kind == .decimal ? mdMoney(x.total, dollars: true) : usMoney(x.total)) { err("sign \(x.title)") }
                if d < 2.6 { for x in o where x.pennies != x.total || x.total > 10 { err("pennies \(x.total)") } }
            case .deal:
                deals += 1
                for x in o {
                    if st.need % x.size != 0 || x.total % x.size != 0 { err("deal not whole \(x.size) \(x.total)") }
                    let want = x.size == 1 ? "\(usMoney(x.total)) each" : "\(x.size) for \(usMoney(x.total))"
                    if x.title != want { err("deal sign \(x.title)") }
                }
                if mdDominated(o.map { (size: $0.size, total: $0.total) }) { err("DOMINATED \(o.map(\.title))") }
                val = o.map { st.need / $0.size * $0.total }
                if o[st.correct].size == o.map(\.size).max() { bigBest += 1 }
            case .percent:
                for x in o where x.pct > 0 && (x.total / 100 * x.pct) % 100 != 0 { err("pct not whole") }
                val = o.map { $0.pct > 0 ? $0.total - $0.total * $0.pct / 100 : $0.total }
                let bases = o.filter { $0.pct > 0 }.map(\.total)
                if bases.isEmpty { err("no discount") }
                if mdObviousSales(o.filter { $0.pct > 0 }.map { (base: $0.total, pct: $0.pct) }) { err("obvious sales") }
                for x in o where x.pct == 0 && bases.contains(where: { x.total >= $0 }) { err("plain ≥ base") }
            case .b2g1:
                val = o.map { x in
                    switch x.deal {
                    case .b2g1: return 2 * x.total
                    case .pack: return x.total
                    default: return 3 * x.total
                    }
                }
            case .treat:
                treats += 1
                let buy = st.purseAt - o[0].total >= st.bread
                if buy { buys += 1 }
                if st.correct != (buy ? 0 : 1) { err("treat answer") }
                if d < 2.6 && o[0].pennies != o[0].total { err("treat pennies") }
                if o[0].total > st.purseAt { overPurse += 1 }
                if d < mdStart(.treat) { err("treat before its start") }
                if o[0].total <= 0 || o[0].total > 500 { err("treat price \(o[0].total)") }
                return
            case .change:
                let given = st.tender > 0 ? st.tender : st.purseAt
                let c = given - st.bread
                if o.filter({ $0.total == c }).count != 1 || o[st.correct].total != c { err("change \(c)") }
                if o.contains(where: { $0.total < 0 }) { err("negative change") }
                if Set(o.map(\.total)).count != o.count { err("dup change") }
                return
            }
            let lo = val.min()!
            if val.filter({ $0 == lo }).count != 1 { err("TIE \(st.kind) \(o.map(\.title))") }
            if val[st.correct] != lo { err("WRONG \(st.kind) \(o.map(\.title))") }
            if o[st.correct].cost != lo { err("cost≠value \(st.kind)") }
        }
        let keepStart = startLevel, keepLevel = level
        startLevel = 1
        for k in MDKind.allCases where abs(mdTimerFrom - mdStart(k)) < 0.8 { err("bell within 0.8 of \(k)") }
        // The bell: silent below its start for every kind; from there generous (>= 10 s), and
        // half as long again for a kind still new.
        for k in MDKind.allCases {
            for t in stride(from: 1.0, through: 11.0, by: 0.05) {
                let p = mdPatience(k, d: t)
                if t < mdTimerFrom && p != 0 { err("bell at d\(t) for \(k)") }
                if t >= mdTimerFrom && p < 10 { err("bell too short \(p) at d\(t) for \(k)") }
                if t >= mdTimerFrom && t < mdStart(k) + 1.2 && mdPatience(k, d: mdStart(k) + 1.3) >= p { err("no newness bonus \(k)") }
            }
        }
        marketSweep(self) {
            let trip = mdPlan(self)
            var P = trip.purse
            var bread = 0, tender = 0
            for st in trip.stops {
                switch st.kind {
                case .treat:
                    let t = mdTreat(self, purse: P, bread: st.bread)
                    check(t, d: d)
                case .change:
                    bread = st.bread; tender = st.tender
                    // Best play reaches the bakery with at least the tender in hand.
                    if P < tender { err("purse short \(P) < \(tender)") }
                    check(mdChange(self, purse: P, bread: bread, tender: tender), d: d)
                    // …and an overspent purse, too.
                    check(mdChange(self, purse: LudusDice.int(0...max(0, P - 1)), bread: bread, tender: tender), d: d)
                default:
                    check(st, d: d)
                    P -= st.options[st.correct].cost
                }
            }
        }
        // Treats at many purse sizes.
        for lv in [2, 3, 5, 8] {
            level = lv
            for _ in 0..<300 {
                let (b, _) = mdBread(self)
                check(mdTreat(self, purse: LudusDice.int(0...(b * 3 + 20)), bread: b), d: d)
            }
        }
        level = keepLevel; startLevel = keepStart
        let kinds = MDKind.allCases.map { "\($0)=\(count[$0, default: 0])" }.joined(separator: " ")
        marketLog("MARKET DAY SELFCHECK: \(errs.isEmpty ? "OK" : "\(errs.count) errors \(Array(Set(errs)).prefix(10))") · \(kinds) · biggest-pack best \(bigBest)/\(deals) · treat buy \(buys)/\(treats), over purse \(overPurse)")
    }
    #endif
}

// MARK: - Scene

private func mdHash(_ i: Int) -> Int {
    var x = UInt64(bitPattern: Int64(i)) &* 0x9E37_79B9_7F4A_7C15
    x ^= x >> 29; x = x &* 0xBF58_476D_1CE4_E5B9; x ^= x >> 32
    return Int(x % 1000)
}

/// The sky (static): warm afternoon gradient, the sun, and two slow clouds.
private struct MDSky: View {
    var body: some View {
        GeometryReader { g in
            ZStack {
                LinearGradient(colors: [Color(hex: 0x7cc3e8), Color(hex: 0xbfe2ef), Color(hex: 0xf7e3b5)],
                               startPoint: .top, endPoint: .bottom)
                Circle().fill(RadialGradient(colors: [Color(hex: 0xfff6c8), Color(hex: 0xffd86b).opacity(0)],
                                             center: .center, startRadius: 10, endRadius: 80))
                    .frame(width: 160).position(x: g.size.width * 0.82, y: g.size.height * 0.2)
                Circle().fill(Color(hex: 0xfff1a8)).frame(width: 46).position(x: g.size.width * 0.82, y: g.size.height * 0.2)
                MarketCloud(w: 120).position(x: g.size.width * 0.22, y: g.size.height * 0.16)
                MarketCloud(w: 80).position(x: g.size.width * 0.6, y: g.size.height * 0.26).opacity(0.8)
            }
        }
    }
}

/// The moving town: far hills with cypresses, a temple, the near town, the kerb and the
/// cobbled road — each layer scrolls at its own speed off one number, `pos` (in screen widths).
private struct MDLand: View {
    let pos: Double
    let groundY: CGFloat
    /// Screen width the scroll is measured in (the canvas may be wider: the iPad column bleed).
    var unit: CGFloat = 0
    var body: some View {
        Canvas { ctx, size in
            let W = size.width
            let U = Double(unit > 0 ? unit : W)
            // Far hills
            let o1 = pos * U * 0.12
            func hillY(_ u: Double) -> Double { Double(groundY) - 235 - 30 * sin(u / 110) - 14 * sin(u / 47 + 1.3) }
            var hill = Path()
            hill.move(to: CGPoint(x: 0, y: groundY))
            for x in stride(from: 0.0, through: W + 4, by: 4) { hill.addLine(to: CGPoint(x: x, y: hillY(x + o1))) }
            hill.addLine(to: CGPoint(x: W, y: groundY)); hill.closeSubpath()
            ctx.fill(hill, with: .color(Color(hex: 0xa9c79b)))
            // Temple on the far hill every 9 slots; cypresses elsewhere
            let j0 = Int(floor(o1 / 70)) - 1
            for j in j0...(j0 + Int(W / 70) + 3) {
                let u = Double(j) * 70, x = u - o1, y = hillY(u)
                if j % 9 == 0 {
                    let base = CGRect(x: x - 34, y: y - 30, width: 68, height: 30)
                    ctx.fill(Path(base), with: .color(Color(hex: 0xe9e1cf)))
                    for c in 0..<5 { ctx.fill(Path(CGRect(x: x - 30 + Double(c) * 14, y: y - 28, width: 5, height: 26)), with: .color(Color(hex: 0xc9bfa8))) }
                    var roof = Path(); roof.move(to: CGPoint(x: x - 40, y: y - 30)); roof.addLine(to: CGPoint(x: x, y: y - 48)); roof.addLine(to: CGPoint(x: x + 40, y: y - 30)); roof.closeSubpath()
                    ctx.fill(roof, with: .color(Color(hex: 0xe9e1cf)))
                } else if mdHash(j) % 3 == 0 {
                    ctx.fill(Path(ellipseIn: CGRect(x: x - 6, y: y - 52, width: 12, height: 56)), with: .color(Color(hex: 0x587a52)))
                }
            }
            // Nearer hills
            let o2 = pos * U * 0.25
            var hill2 = Path()
            hill2.move(to: CGPoint(x: 0, y: groundY))
            for x in stride(from: 0.0, through: W + 4, by: 4) {
                let u = x + o2
                hill2.addLine(to: CGPoint(x: x, y: Double(groundY) - 175 - 22 * sin(u / 80 + 2) - 10 * sin(u / 31)))
            }
            hill2.addLine(to: CGPoint(x: W, y: groundY)); hill2.closeSubpath()
            ctx.fill(hill2, with: .color(Color(hex: 0x8fb57f)))
            // The town (houses with tiled roofs)
            let o3 = pos * U * 0.5
            let hw = 104.0
            let k0 = Int(floor(o3 / hw)) - 1
            let walls: [UInt] = [0xf1dcb5, 0xe8c59a, 0xf4e6cc, 0xdfb48a, 0xead2ae]
            for k in k0...(k0 + Int(W / hw) + 3) {
                let r = mdHash(k)
                let x0 = Double(k) * hw - o3
                let hgt = 120 + Double(r % 100)
                let wall = CGRect(x: x0 + 3, y: Double(groundY) - hgt, width: hw - 6, height: hgt)
                ctx.fill(Path(wall), with: .color(Color(hex: walls[r % walls.count])))
                var roof = Path()
                roof.move(to: CGPoint(x: wall.minX - 8, y: wall.minY + 2))
                roof.addLine(to: CGPoint(x: wall.midX, y: wall.minY - 22))
                roof.addLine(to: CGPoint(x: wall.maxX + 8, y: wall.minY + 2)); roof.closeSubpath()
                ctx.fill(roof, with: .color(Color(hex: r % 2 == 0 ? 0xc0583b : 0xa9472e)))
                ctx.stroke(Path { p in p.move(to: CGPoint(x: wall.minX - 8, y: wall.minY + 2)); p.addLine(to: CGPoint(x: wall.maxX + 8, y: wall.minY + 2)) },
                           with: .color(Color(hex: 0x7d3220)), lineWidth: 3)
                for wdx in [0.22, 0.62] {
                    let win = CGRect(x: wall.minX + wall.width * wdx, y: wall.minY + 18, width: 18, height: 24)
                    ctx.fill(Path(roundedRect: win, cornerRadius: 9), with: .color(Color(hex: 0x5b3a26)))
                }
                if r % 3 == 0 {
                    ctx.fill(Path(roundedRect: CGRect(x: wall.midX - 13, y: wall.maxY - 44, width: 26, height: 44), cornerRadius: 12),
                             with: .color(Color(hex: 0x6e4524)))
                }
                if r % 5 == 1 {   // a little window plant
                    ctx.draw(Text("🪴").font(.system(size: 16)), at: CGPoint(x: wall.minX + wall.width * 0.22 + 9, y: wall.minY + 46))
                }
            }
            // Haze so the town sits behind the stalls
            ctx.fill(Path(CGRect(x: 0, y: 0, width: W, height: groundY)), with: .color(Color(hex: 0xf7e3b5).opacity(0.18)))
            // Kerb
            ctx.fill(Path(CGRect(x: 0, y: groundY - 4, width: W, height: 14)), with: .color(Color(hex: 0xcab79a)))
            ctx.fill(Path(CGRect(x: 0, y: groundY + 10, width: W, height: 3)), with: .color(Color(hex: 0x8f7a60)))
            // Road + cobbles
            let roadTop = groundY + 13
            ctx.fill(Path(CGRect(x: 0, y: roadTop, width: W, height: size.height - roadTop)),
                     with: .linearGradient(Gradient(colors: [Color(hex: 0xc4a983), Color(hex: 0x9c8263)]),
                                           startPoint: CGPoint(x: 0, y: roadTop), endPoint: CGPoint(x: 0, y: size.height)))
            let o4 = pos * U
            let cw = 36.0
            var row = 0
            for y in stride(from: Double(roadTop) + 6, to: Double(size.height), by: 15) {
                let shift = (row % 2 == 0 ? 0 : cw / 2)
                let start = -((o4 + shift).truncatingRemainder(dividingBy: cw)) - cw
                for x in stride(from: start, to: W + cw, by: cw) {
                    ctx.fill(Path(roundedRect: CGRect(x: x + 2, y: y, width: cw - 5, height: 11), cornerRadius: 5),
                             with: .color(Color.black.opacity(0.07)))
                }
                row += 1
            }
            // Tufts and flowers along the kerb
            let t0 = Int(floor(o4 / 46)) - 1
            for t in t0...(t0 + Int(W / 46) + 2) where mdHash(t + 7) % 3 == 0 {
                let x = Double(t) * 46 - o4
                ctx.draw(Text(mdHash(t) % 4 == 0 ? "🌼" : "🌿").font(.system(size: 15)), at: CGPoint(x: x, y: groundY - 2))
            }
        }
    }
}

/// The shell's backdrop: the sky — plus a still town for the intro card.
private struct MDBackdrop: View {
    @ObservedObject var model: MarketDayModel
    var body: some View {
        ZStack {
            MDSky()
            if model.phase == .intro {
                GeometryReader { g in MDLand(pos: 0, groundY: g.size.height - 230) }
            }
        }
    }
}

// MARK: - Asellus and the cart

/// Asellus, side-on facing right, pulling the cart. `gait` is the leg swing (−1…1, 0 = standing);
/// `roll` turns the wheels (radians).
private struct MDDonkey: View {
    let gait: Double
    let roll: Double
    let mood: Bool?
    let haul: [String]
    let unloaded: Int
    var body: some View {
        let bob = CGFloat(abs(gait)) * 3
        ZStack {
            // Shafts
            Capsule().fill(Color(hex: 0x6b4122)).frame(width: 74, height: 6).rotationEffect(.degrees(-6)).position(x: 126, y: 84 - bob / 2)
            // Cart
            ZStack {
                // Load
                HStack(spacing: -8) {
                    ForEach(Array(haul.enumerated()), id: \.offset) { k, h in
                        Text(h).font(.system(size: 24)).opacity(k < unloaded ? 0 : 1)
                    }
                }
                .frame(width: 110).position(x: 50, y: 50)
                RoundedRectangle(cornerRadius: 5)
                    .fill(LinearGradient(colors: [Color(hex: 0xc08a52), Color(hex: 0x7a4b25)], startPoint: .top, endPoint: .bottom))
                    .frame(width: 100, height: 40).position(x: 50, y: 80)
                ForEach(0..<3, id: \.self) { p in
                    Rectangle().fill(Color(hex: 0x5c3519)).frame(width: 2, height: 36).position(x: 18 + CGFloat(p) * 32, y: 80)
                }
                RoundedRectangle(cornerRadius: 3).fill(Color(hex: 0x5c3519)).frame(width: 106, height: 6).position(x: 50, y: 61)
                MDWheel(roll: roll).frame(width: 52, height: 52).position(x: 50, y: 112)
            }
            .frame(width: 110, height: 150).position(x: 55, y: 75)
            // Tail
            Capsule().fill(Color(hex: 0x6b6f75)).frame(width: 6, height: 34)
                .overlay(alignment: .bottom) { Capsule().fill(Color(hex: 0x3e4247)).frame(width: 10, height: 12) }
                .rotationEffect(.degrees(24 + gait * 12), anchor: .top).position(x: 120, y: 92 - bob)
            // Legs (far pair darker)
            ForEach(0..<4, id: \.self) { i in
                let far = i % 2 == 1
                let sw = (i == 0 || i == 3 ? 1.0 : -1.0) * gait * 24
                Capsule().fill(Color(hex: far ? 0x7c8188 : 0x9a9fa6)).frame(width: 11, height: 44)
                    .overlay(alignment: .bottom) { Capsule().fill(Color(hex: 0x3a3a3a)).frame(width: 11, height: 7) }
                    .rotationEffect(.degrees(sw), anchor: .top)
                    .position(x: [140, 150, 188, 198][i], y: 116 - bob)
            }
            // Body
            Ellipse().fill(LinearGradient(colors: [Color(hex: 0xbfc3c8), Color(hex: 0x8d9298)], startPoint: .top, endPoint: .bottom))
                .frame(width: 96, height: 52).position(x: 168, y: 88 - bob)
            Ellipse().fill(Color(hex: 0xe9e5dd)).frame(width: 58, height: 18).position(x: 170, y: 104 - bob)
            // Saddle blanket
            RoundedRectangle(cornerRadius: 5).fill(Color(hex: 0xb8432f)).frame(width: 34, height: 30)
                .overlay(RoundedRectangle(cornerRadius: 5).stroke(Color(hex: Lu.gold), lineWidth: 2))
                .position(x: 162, y: 80 - bob)
            // Near-side shaft to the collar
            Capsule().fill(Color(hex: 0x7a4b25)).frame(width: 104, height: 6).rotationEffect(.degrees(-5)).position(x: 150, y: 84 - bob)
            // Neck + mane
            Capsule().fill(Color(hex: 0xa6abb1)).frame(width: 30, height: 58).rotationEffect(.degrees(28)).position(x: 206, y: 62 - bob)
            Capsule().fill(Color(hex: 0x4e5258)).frame(width: 8, height: 48).rotationEffect(.degrees(28)).position(x: 197, y: 54 - bob)
            // Collar
            Capsule().fill(Color(hex: 0x7a4b25)).frame(width: 10, height: 34).rotationEffect(.degrees(28)).position(x: 200, y: 74 - bob)
                .overlay(Circle().fill(Color(hex: Lu.gold)).frame(width: 7).position(x: 203, y: 84 - bob))
            // Head
            ZStack {
                Capsule().fill(Color(hex: 0x9da2a8)).frame(width: 12, height: 40)
                    .rotationEffect(.degrees(mood == false ? -70 : -18), anchor: .bottom).position(x: 12, y: 2)
                Capsule().fill(Color(hex: 0x8d9298)).frame(width: 12, height: 40)
                    .overlay(Capsule().fill(Color(hex: 0xd6a3a3)).frame(width: 5, height: 24))
                    .rotationEffect(.degrees(mood == false ? -55 : 4), anchor: .bottom).position(x: 22, y: 0)
                Ellipse().fill(LinearGradient(colors: [Color(hex: 0xc0c4c9), Color(hex: 0x9da2a8)], startPoint: .top, endPoint: .bottom))
                    .frame(width: 34, height: 54).rotationEffect(.degrees(-58)).position(x: 26, y: 34)
                Ellipse().fill(Color(hex: 0xe9e5dd)).frame(width: 24, height: 22).position(x: 44, y: 44)
                Circle().fill(Color(hex: 0x3a3a3a)).frame(width: 4).position(x: 48, y: 40)
                if mood == true {
                    MDSmile().stroke(Color(hex: 0x2a2a2a), style: StrokeStyle(lineWidth: 2.5, lineCap: .round)).frame(width: 10, height: 5).position(x: 22, y: 26)
                } else {
                    Circle().fill(Color(hex: 0x2a2a2a)).frame(width: 8).position(x: 22, y: 26)
                    Circle().fill(Color.white).frame(width: 3).position(x: 21, y: 24)
                }
                if mood == true {
                    Path { p in p.move(to: CGPoint(x: 38, y: 52)); p.addQuadCurve(to: CGPoint(x: 50, y: 50), control: CGPoint(x: 44, y: 57)) }
                        .stroke(Color(hex: 0x2a2a2a), style: StrokeStyle(lineWidth: 2, lineCap: .round))
                }
            }
            .frame(width: 60, height: 60)
            .rotationEffect(.degrees(mood == false ? 14 : gait * 3))
            .position(x: 220, y: 34 - bob)
        }
        .frame(width: 256, height: 150)
    }
}

private struct MDWheel: View {
    let roll: Double
    var body: some View {
        ZStack {
            Circle().stroke(Color(hex: 0x4e2e15), lineWidth: 6)
            ForEach(0..<6, id: \.self) { k in
                Rectangle().fill(Color(hex: 0x6b4122)).frame(width: 3, height: 44).rotationEffect(.degrees(Double(k) * 30))
            }
            Circle().fill(Color(hex: 0x4e2e15)).frame(width: 10)
        }
        .rotationEffect(.radians(roll))
    }
}

private struct MDSmile: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.maxY))
        p.addQuadCurve(to: CGPoint(x: r.maxX, y: r.maxY), control: CGPoint(x: r.midX, y: r.minY - r.height * 0.8))
        return p
    }
}

/// Home: a little villa with a red roof and an open door.
private struct MDHome: View {
    var body: some View {
        ZStack(alignment: .bottom) {
            // Roof
            MDRoof().fill(LinearGradient(colors: [Color(hex: 0xd0623f), Color(hex: 0x9c3e25)], startPoint: .top, endPoint: .bottom))
                .frame(width: 210, height: 54).offset(y: -150)
            RoundedRectangle(cornerRadius: 4).fill(Color(hex: 0xf6e7c9)).frame(width: 180, height: 152)
                .overlay(alignment: .top) { Rectangle().fill(Color(hex: 0xd8c3a0)).frame(height: 8) }
            HStack(spacing: 92) {
                ForEach(0..<2, id: \.self) { _ in
                    Capsule().fill(Color(hex: 0xe9dbbd)).frame(width: 14, height: 140)
                        .overlay(Capsule().stroke(Color(hex: 0xc7b38f), lineWidth: 1.5))
                }
            }
            RoundedRectangle(cornerRadius: 28).fill(Color(hex: 0x3b2414)).frame(width: 58, height: 92)
            RoundedRectangle(cornerRadius: 5).fill(Color(hex: 0x7a4b25)).frame(width: 20, height: 88)
                .rotation3DEffect(.degrees(60), axis: (x: 0, y: 1, z: 0), anchor: .leading).offset(x: -29)
            Text("DOMUS").font(luSerif(13, .black)).tracking(2).foregroundStyle(Color(hex: 0x7a4b25)).offset(y: -116)
            Text("🪴").font(.system(size: 26)).offset(x: 62, y: -2)
            Text("🐈").font(.system(size: 22)).offset(x: -60, y: -2)
        }
        .frame(width: 210, height: 210, alignment: .bottom)
    }
}

private struct MDRoof: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.maxY))
        p.addLine(to: CGPoint(x: r.midX, y: r.minY))
        p.addLine(to: CGPoint(x: r.maxX, y: r.maxY))
        p.closeSubpath()
        return p
    }
}

// MARK: - Stalls

private let mdAwnings: [UInt] = [0x3f8f6a, 0x2f6fa0, 0xc0563b, 0x8a5ac2]
private let mdKeepers = ["👨‍🌾", "👵", "🧔", "👩‍🌾", "👴", "👩"]

/// One market stall with its goods, price sign, and (after answering) its working.
private struct MDStall: View {
    let o: MDOption
    let index: Int
    let width: CGFloat
    let height: CGFloat
    let lit: UInt?
    let showWork: Bool
    let keeper: String
    var body: some View {
        VStack(spacing: 0) {
            awning
            ZStack(alignment: .top) {
                Color(hex: 0xfdf3d7)
                VStack(spacing: 4) {
                    goods
                    Text(o.title)
                        .font(luFont(width < 100 ? 19 : 24, .black)).foregroundStyle(Color(hex: Lu.inkDark))
                        .multilineTextAlignment(.center).lineLimit(2).minimumScaleFactor(0.65)
                    if !o.ribbon.isEmpty {
                        Text(o.ribbon).font(luFont(13, .black)).foregroundStyle(.white)
                            .lineLimit(2).minimumScaleFactor(0.75).multilineTextAlignment(.center)
                            .padding(.horizontal, 6).padding(.vertical, 3)
                            .background(RoundedRectangle(cornerRadius: 5).fill(Color(hex: 0xc0392b)))
                            .rotationEffect(.degrees(-4))
                    }
                    if !o.sub.isEmpty {
                        Text(o.sub).font(luFont(13, .heavy)).foregroundStyle(Color(hex: 0x6e4524))
                            .lineLimit(2).minimumScaleFactor(0.8).multilineTextAlignment(.center)
                    }
                    if o.pennies > 0 { MDPennies(n: o.pennies, width: width - 14) }
                }
                .padding(.top, 8).padding(.horizontal, 5)
            }
            .frame(maxHeight: .infinity)
            counter
        }
        .frame(width: width, height: height)
        .overlay(alignment: .top) {
            // The working, once answered — pinned on the awning, clear of the sign and of
            // Asellus' ears.
            if showWork && !o.work.isEmpty {
                Text(o.work).font(luFont(width < 100 ? 13 : 15, .black)).foregroundStyle(Color(hex: 0xfff4d6))
                    .lineLimit(2).minimumScaleFactor(0.75).multilineTextAlignment(.center)
                    .padding(.horizontal, 6).padding(.vertical, 4)
                    .background(Capsule().fill(Color(hex: 0x4e2e15)).overlay(Capsule().stroke(Color(hex: 0xc9a46a), lineWidth: 1.5)))
                    .padding(.horizontal, 3).padding(.top, 3)
                    .transition(.scale.combined(with: .opacity))
            }
        }
        .clipShape(RoundedRectangle(cornerRadius: 10))
        .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color(hex: lit ?? 0x4e2e15), lineWidth: lit == nil ? 3 : 6))
        .shadow(color: lit.map { Color(hex: $0).opacity(0.8) } ?? .black.opacity(0.25), radius: lit == nil ? 4 : 12, y: 3)
    }

    private var awning: some View {
        let c = mdAwnings[index % mdAwnings.count]
        return ZStack(alignment: .bottom) {
            HStack(spacing: 0) {
                ForEach(0..<6, id: \.self) { k in Rectangle().fill(Color(hex: k % 2 == 0 ? c : 0xfaf1dc)) }
            }
            HStack(spacing: 0) {
                ForEach(0..<6, id: \.self) { k in
                    Circle().fill(Color(hex: k % 2 == 0 ? c : 0xfaf1dc)).frame(width: width / 6, height: width / 6)
                }
            }
            .frame(height: 10).offset(y: 5).clipped()
        }
        .frame(height: 30)
    }

    private var counter: some View {
        ZStack {
            Rectangle().fill(LinearGradient(colors: [Color(hex: 0xb07a46), Color(hex: 0x7a4b25)], startPoint: .top, endPoint: .bottom))
            Text(keeper).font(.system(size: 20)).frame(maxWidth: .infinity, alignment: .leading).padding(.leading, 6).offset(y: -12)
        }
        .frame(height: 30)
    }

    /// The goods: one big picture, or exactly `count` of them (rows), so counting gives the sign's number.
    @ViewBuilder private var goods: some View {
        if o.count <= 1 {
            Text(o.pic).font(.system(size: min(66, width * 0.55))).padding(.vertical, 4)
        } else {
            let cols = o.count <= 4 ? 2 : (o.count <= 9 ? 3 : 4)
            let sz = min(26, (width - 16) / CGFloat(cols) * 0.8)
            VStack(spacing: -2) {
                ForEach(Array(stride(from: 0, to: o.count, by: cols)), id: \.self) { r in
                    Text(String(repeating: o.pic, count: min(cols, o.count - r))).font(.system(size: sz))
                        .lineLimit(1).minimumScaleFactor(0.5)   // a row stays one row (12 candles = 3 rows of 4)
                }
            }
        }
    }
}

private struct MDPennies: View {
    let n: Int
    let width: CGFloat
    var body: some View {
        let per = 5
        VStack(spacing: 2) {
            ForEach(Array(stride(from: 0, to: n, by: per)), id: \.self) { r in
                HStack(spacing: 2) {
                    ForEach(0..<min(per, n - r), id: \.self) { _ in
                        USMoneyView(kind: .penny, size: min(22, width / 5.4), showValue: false)
                    }
                }
            }
        }
    }
}

// MARK: - View

struct DonkeyDealView: View {
    let onClose: () -> Void
    @StateObject private var model = MarketDayModel()
    var body: some View {
        ArcadeShell(model: model, spec: GameID.donkeyDeal.spec!, accent: Lu.coral,
                    onClose: { LibraryVoice.stop(); onClose() },
                    backdrop: { MDBackdrop(model: model) }) {
            MDPlay(model: model)
        }
        .onDisappear { LibraryVoice.stop() }
    }
}

private struct MDPlay: View {
    @ObservedObject var model: MarketDayModel
    @Environment(\.ludusColumnBleed) private var bleed

    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            let groundY = h - 168
            let top: CGFloat = 262
            let bh = min(250, max(190, groundY - top))
            ZStack(alignment: .topLeading) {
                GameClock(model.phase, moving: model.stage == .travel || model.stage == .trotting) { now in
                    let pos = model.travel(at: now)
                    scene(pos: pos, date: now, w: w, h: h, groundY: groundY, bh: bh)
                }
                VStack(spacing: 8) {
                    HUDSpace(54)
                    MDListBar(model: model)
                    MDSign(model: model)
                }
                .padding(.horizontal, 10)
            }
        }
    }

    @ViewBuilder
    private func scene(pos: Double, date: Date, w: CGFloat, h: CGFloat, groundY: CGFloat, bh: CGFloat) -> some View {
        let moving = model.stage == .travel
        let t = date.timeIntervalSinceReferenceDate
        let gait: Double = moving ? sin(pos * Double(w) / 16) : (model.stage == .trotting ? sin(t * 16) : 0)
        ZStack(alignment: .topLeading) {
            MDLand(pos: pos, groundY: groundY, unit: w)
                .frame(width: w + 2 * bleed, height: h + 220)
                .frame(width: w, height: h, alignment: .top)
            // Homes: where this trip started and where it ends.
            ForEach([model.tripBase, model.homePos], id: \.self) { hp in
                let x = w / 2 + CGFloat(hp - pos) * w + w * 0.2
                if abs(hp - pos) < 1.5 {
                    MDHome().position(x: x, y: groundY - 105)
                }
            }
            // Stalls for the stops in view.
            ForEach(Array(model.stops.enumerated()), id: \.offset) { i, st in
                let sp = model.position(of: i)
                if abs(sp - pos) < 1.5 {
                    stopView(st, i: i, w: w, bh: bh)
                        .frame(width: w, height: bh)
                        .position(x: w / 2 + CGFloat(sp - pos) * w, y: groundY - bh / 2 + 4)
                }
            }
            donkey(w: w, groundY: groundY, gait: gait, pos: pos)
            if model.stage == .home {
                let n = model.haul.count
                ForEach(0..<min(model.unloaded, n), id: \.self) { k in
                    MDHop(text: model.haul[k],
                          from: CGPoint(x: w * 0.42 - 78 + (CGFloat(k) - CGFloat(n - 1) / 2) * 22, y: groundY + 45),
                          to: CGPoint(x: w / 2 + CGFloat(model.homePos - pos) * w + w * 0.2, y: groundY - 46))
                }
            }
            payFloat(w: w)
        }
    }

    // MARK: Stops

    @ViewBuilder private func stopView(_ st: MDStop, i: Int, w: CGFloat, bh: CGFloat) -> some View {
        let current = i == model.at
        if st.kind == .change {
            MDBakery(model: model, st: st, current: current, w: w, h: bh)
        } else if st.options.isEmpty {
            // A stall not reached yet (the treat is set out on arrival): a closed booth.
            MDStall(o: MDOption(pic: "🍬", title: "Treats!"), index: 3, width: min(160, w * 0.42), height: bh * 0.8,
                    lit: nil, showWork: false, keeper: "🧑")
                .frame(maxHeight: .infinity, alignment: .bottom)
        } else {
            let n = st.options.count
            let bw = min(180, (w - 20 - 8 * CGFloat(n - 1)) / CGFloat(n))
            HStack(alignment: .bottom, spacing: 8) {
                ForEach(0..<n, id: \.self) { k in
                    let done = current && model.stage == .done
                    let lit: UInt? = done ? (k == st.correct ? Lu.mint : (k == model.chosen ? Lu.coral : nil)) : nil
                    Button { model.choose(k) } label: {
                        MDStall(o: st.options[k], index: (k + i) % 4, width: bw,
                                height: st.kind == .treat && k == 1 ? bh * 0.8 : bh,
                                lit: lit, showWork: done, keeper: mdKeepers[(k + i * 2) % mdKeepers.count])
                            .scaleEffect(lit == Lu.mint && !LudusMotion.reduced ? 1.03 : 1)
                            .opacity(done && lit == nil ? 0.6 : 1)
                            // Right / wrong stall by shape too (✓ / ✗), not only the glow colour.
                            .answerMark(done ? (k == st.correct ? .right : (k == model.chosen ? .wrong : nil)) : nil, size: 28, inset: 2)
                    }
                    .buttonStyle(.plain)
                    .allowsHitTesting(current && model.stage == .choosing)
                    .accessibilityLabel([st.options[k].title, st.options[k].ribbon, st.options[k].sub].filter { !$0.isEmpty }.joined(separator: ", "))
                }
            }
            .frame(maxHeight: .infinity, alignment: .bottom)
            .animation(.spring(response: 0.3, dampingFraction: 0.6), value: model.stage)
        }
    }

    // MARK: Donkey

    private func donkey(w: CGFloat, groundY: CGFloat, gait: Double, pos: Double) -> some View {
        // Trots toward the chosen stall (and back to the road after).
        var dx: CGFloat = 0
        if let st = model.stop, let c = model.chosen, st.kind != .change, model.stage == .trotting || model.stage == .done {
            let n = CGFloat(max(1, st.options.count))
            let bw = min(180, (w - 20 - 8 * (n - 1)) / n)
            let total = n * bw + 8 * (n - 1)
            let cx = (w - total) / 2 + CGFloat(c) * (bw + 8) + bw / 2
            dx = max(-w * 0.1, min(w * 0.28, cx - w * 0.62))   // (the cart stays on screen)
        }
        let roll = pos * Double(w) / 26 + Double(dx) / 26
        return MDDonkey(gait: gait, roll: roll, mood: model.stage == .done ? model.right : nil,
                        haul: model.haul, unloaded: model.unloaded)
            .position(x: w * 0.42 + dx, y: groundY + 70)
            .animation(.spring(response: 0.5, dampingFraction: 0.8), value: model.chosen)
            .animation(.spring(response: 0.5, dampingFraction: 0.8), value: model.stage)
            .modifier(MarketShake(shakes: CGFloat(model.lastMiss)))
            .animation(.linear(duration: 0.4), value: model.lastMiss)
    }

    @ViewBuilder private func payFloat(w: CGFloat) -> some View {
        if model.paid.serial > 0 {
            MDPayFloat(text: "−" + usMoney(model.paid.amount)).id(model.paid.serial)
                .position(x: w - 70, y: 90)
        }
    }
}

/// One thing hopping from the cart in through the front door.
private struct MDHop: View {
    let text: String
    let from: CGPoint
    let to: CGPoint
    @State private var go = false
    @State private var gone = false
    var body: some View {
        Text(text).font(.system(size: 28))
            .scaleEffect(go ? 0.55 : 1.15)
            .opacity(gone ? 0 : 1)
            .position(go ? to : from)
            .onAppear {
                withAnimation(.easeInOut(duration: 0.5)) { go = true }
                withAnimation(.easeIn(duration: 0.15).delay(0.45)) { gone = true }
            }
            .allowsHitTesting(false)
    }
}

/// "−35¢" rising from the purse when you pay.
private struct MDPayFloat: View {
    let text: String
    @State private var go = false
    var body: some View {
        Text(text).font(luFont(20, .black)).foregroundStyle(Color(hex: 0xffe08a))
            .shadow(color: .black.opacity(0.5), radius: 2)
            .offset(y: go ? 50 : 10).opacity(go ? 0 : 1)
            .onAppear { withAnimation(.easeOut(duration: 1.2)) { go = true } }
            .allowsHitTesting(false)
    }
}

/// The bakery: the baker, the bread's price, what you pay with, and the change choices.
private struct MDBakery: View {
    @ObservedObject var model: MarketDayModel
    let st: MDStop
    let current: Bool
    let w: CGFloat
    let h: CGFloat
    var body: some View {
        VStack(spacing: 8) {
            ZStack(alignment: .top) {
                RoundedRectangle(cornerRadius: 10).fill(Color(hex: 0xfdf3d7))
                VStack(spacing: 0) {
                    HStack(spacing: 0) {
                        ForEach(0..<8, id: \.self) { k in Rectangle().fill(Color(hex: k % 2 == 0 ? 0xd9a13b : 0xfaf1dc)) }
                    }
                    .frame(height: 26)
                    HStack(alignment: .center, spacing: 10) {
                        Text("👩‍🍳").font(.system(size: 46))
                        VStack(spacing: 2) {
                            Text("🍞🥖🍞").font(.system(size: 26))
                            Text("Bread \(usMoney(st.bread))").font(luFont(22, .black)).foregroundStyle(Color(hex: Lu.inkDark))
                                .lineLimit(1).minimumScaleFactor(0.7)
                        }
                        if current && st.tender > 0 && !st.noMoney, let kind = USMoney(rawValue: st.tender) {
                            VStack(spacing: 2) {
                                Text("YOU PAY").font(luFont(12, .heavy)).tracking(1).foregroundStyle(Color(hex: 0x6e4524))
                                USMoneyView(kind: kind, size: kind.isBill ? 30 : 46)
                            }
                        } else if !st.noMoney && st.purseAt > 0 && current {
                            VStack(spacing: 2) {
                                Text("YOU HAVE").font(luFont(12, .heavy)).tracking(1).foregroundStyle(Color(hex: 0x6e4524))
                                Text("👛 " + usMoney(st.purseAt)).font(luFont(18, .black)).foregroundStyle(Color(hex: Lu.inkDark))
                            }
                        }
                    }
                    .padding(.horizontal, 8).padding(.vertical, 6)
                }
                .clipShape(RoundedRectangle(cornerRadius: 10))
            }
            .frame(width: min(w - 30, 380), height: min(150, max(110, h - 120)))
            .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color(hex: 0x4e2e15), lineWidth: 3))
            .shadow(color: .black.opacity(0.25), radius: 4, y: 3)
            if current && !st.options.isEmpty {
                HStack(spacing: 8) {
                    ForEach(0..<st.options.count, id: \.self) { k in changeButton(k) }
                }
                .padding(.horizontal, 12)
                .frame(height: 104)
            } else {
                Color.clear.frame(height: 104)
            }
        }
        .frame(maxHeight: .infinity, alignment: .bottom)
    }

    private func changeButton(_ k: Int) -> some View {
        let o = st.options[k]
        let done = model.stage == .done
        let lit: UInt? = done ? (k == st.correct ? Lu.mint : (k == model.chosen ? Lu.coral : nil)) : nil
        return Button { model.choose(k) } label: {
            VStack(spacing: 4) {
                Text(o.title).font(luFont(o.title.count > 6 ? 17 : 22, .black)).foregroundStyle(Color(hex: Lu.inkDark))
                    .lineLimit(1).minimumScaleFactor(0.75)
                if o.pennies > 0 {
                    MDPennies(n: o.pennies, width: 110)
                } else if !o.coins.isEmpty {
                    VStack(spacing: 1) {
                        ForEach(Array(stride(from: 0, to: o.coins.count, by: 5)), id: \.self) { r in
                            HStack(spacing: -3) {
                                ForEach(r..<min(o.coins.count, r + 5), id: \.self) { k in
                                    USMoneyView(kind: o.coins[k], size: 20, showValue: false)
                                }
                            }
                        }
                    }
                }
            }
            .padding(6)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(RoundedRectangle(cornerRadius: 14).fill(Color(hex: lit ?? 0xf3e2bd))
                .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(hex: 0x7a4b25), lineWidth: 3)))
            .opacity(done && lit == nil ? 0.55 : 1)
            .answerMark(done ? (k == st.correct ? .right : (k == model.chosen ? .wrong : nil)) : nil, size: 24)
            .scaleEffect(lit == Lu.mint && !LudusMotion.reduced ? 1.05 : 1)
        }
        .buttonStyle(.plain)
        .accessibilityLabel(o.title)
        .allowsHitTesting(model.stage == .choosing)
        .animation(.spring(response: 0.3, dampingFraction: 0.6), value: model.stage)
    }
}

/// The shopping list (what's still to buy, ticked or crossed) and the purse.
private struct MDListBar: View {
    @ObservedObject var model: MarketDayModel
    var body: some View {
        // A four-thing list draws everything a size down (pictures, gaps, the scroll and the purse),
        // so a purse like "$24.04" fits at one size on every phone instead of being shrunk to fit.
        let four = model.list.count >= 4
        let pic: CGFloat = four ? 16 : 20
        HStack(spacing: 6) {
            Text("📜").font(.system(size: four ? 18 : 22)).fixedSize()
            HStack(spacing: four ? 3 : 5) {
                ForEach(Array(model.list.enumerated()), id: \.offset) { k, item in
                    let s = k < model.got.count ? model.got[k] : .pending
                    HStack(spacing: 1) {
                        Text(item.pic).font(.system(size: pic)).fixedSize()   // never squeezed away when the list is long
                        if !item.label.isEmpty {
                            Text(item.label).font(luFont(13, .black)).foregroundStyle(Color(hex: 0x4e2e15))
                                .lineLimit(1).fixedSize()
                        }
                    }
                    .padding(.horizontal, four ? 3 : 5).padding(.vertical, 3)
                    .background(RoundedRectangle(cornerRadius: 8).fill(Color.white.opacity(s == .pending ? 0.5 : 0.85)))
                    .overlay(alignment: .topTrailing) {
                        if s != .pending {
                            Text(s == .bought ? "✓" : "✗").font(luFont(13, .black)).foregroundStyle(.white)
                                .frame(width: 18, height: 18)
                                .background(Circle().fill(Color(hex: s == .bought ? 0x3f8f4a : 0xc0392b)))
                                .offset(x: 6, y: -6)
                                .transition(.scale)
                        }
                    }
                    .opacity(s == .missed ? 0.6 : 1)
                }
            }
            .animation(.spring(response: 0.3, dampingFraction: 0.6), value: model.got.map { "\($0)" })
            Spacer(minLength: 4)
            HStack(spacing: 4) {
                Text("👛").font(.system(size: 22))
                Text(usMoney(model.purse)).font(luFont(four ? 18 : 20, .black)).foregroundStyle(Color(hex: 0x4e2e15))
                    .monospacedDigit().lineLimit(1).minimumScaleFactor(0.5)   // a long list and a $17.20 purse: shrink, never "$17…"
            }
            .padding(.horizontal, 10).padding(.vertical, 4)
            .background(Capsule().fill(Color(hex: 0xffe9a8)).overlay(Capsule().stroke(Color(hex: 0xc9a46a), lineWidth: 2)))
            .layoutPriority(1)   // the purse takes its full size before the spacer does (it only shrinks when the row is full)
        }
        .padding(.horizontal, 10).padding(.vertical, 6)
        .frame(height: 50)
        .background(RoundedRectangle(cornerRadius: 12).fill(Color(hex: 0xf6e6c2))
            .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color(hex: 0xc9a46a), lineWidth: 2))
            .shadow(color: .black.opacity(0.2), radius: 4, y: 2))
    }
}

/// The question sign: the ask (≤ 2 lines), a fixed row for the hint / the working, and a thin
/// bell bar of its own — nothing ever draws over the words.
private struct MDSign: View {
    @ObservedObject var model: MarketDayModel
    var body: some View {
        let st = model.stop
        let choosing = model.stage == .choosing || model.stage == .trotting
        VStack(alignment: .leading, spacing: 4) {
            HStack(spacing: 10) {
                Text(icon).font(.system(size: 32))
                Text(title).font(luFont(title.count > 40 ? 18 : 21, .heavy)).foregroundStyle(Color(hex: 0xfdf3d7))
                    .lineLimit(2).minimumScaleFactor(0.65)
                    .frame(maxWidth: .infinity, alignment: .leading)
                if choosing { LibrarySpeakerButton(size: 38) { model.sayAgain() } }
            }
            .frame(height: 56)
            HStack(spacing: 6) {
                // Answered: ✓ / ✗ by shape too, not only the line's colour.
                if model.stage == .done, let r = model.right { AnswerMark(verdict: r ? .right : .wrong, size: 22) }
                Text(line).font(luFont(15, .heavy)).foregroundStyle(Color(hex: lineHex))
                    .lineLimit(3).minimumScaleFactor(0.7)
            }
            .frame(maxWidth: .infinity, minHeight: 38, maxHeight: 56, alignment: .leading)
            bell.opacity(model.patience > 0 && choosing && st != nil ? 1 : 0)
        }
        .padding(.horizontal, 12).padding(.vertical, 8)
        .background(
            RoundedRectangle(cornerRadius: 12)
                .fill(LinearGradient(colors: [Color(hex: 0x6e4524), Color(hex: 0x4e2e15)], startPoint: .top, endPoint: .bottom))
                .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color(hex: 0xc9a46a), lineWidth: 3))
                .shadow(color: .black.opacity(0.3), radius: 5, y: 3)
        )
    }

    private var icon: String {
        switch model.stage {
        case .setOff: return "📜"
        case .travel: return "🫏"
        case .home: return "🏠"
        default:
            guard let st = model.stop else { return "🛒" }
            switch st.kind {
            case .cheaper, .decimal: return "🏷️"
            case .deal: return "⚖️"
            case .percent, .b2g1: return "🏷️"
            case .treat: return "🤔"
            case .change: return "🪙"
            }
        }
    }

    private var title: String {
        switch model.stage {
        case .setOff: return "Today's shopping list!"
        case .travel: return model.at >= model.stops.count ? "Home we go!" : "Trot on to the next stall…"
        case .home: return model.homeLine
        default: return model.stop?.ask ?? ""
        }
    }

    private var line: String {
        switch model.stage {
        case .setOff:
            return "Buy everything — and keep enough for the bread (\(model.list.last?.label ?? ""))"
        case .travel:
            guard let st = model.stop else { return "" }
            if st.kind == .change { return "Next stop: the bakery 🍞" }
            if st.kind == .treat { return "Next stop: the sweet stall 🍬" }
            return "Next stop: \(st.name) \(st.pic)"
        case .home: return model.stage == .home && model.got.contains(.missed) ? "Spend carefully, and the bread money lasts." : ""
        case .done:
            guard let st = model.stop else { return "" }
            let head = model.right == true ? "Hee-haw! " : ""
            return model.note.isEmpty ? head + st.why : model.note + " " + st.why
        default: return model.stop?.hint ?? ""
        }
    }

    private var lineHex: UInt {
        if model.stage == .done { return model.right == true ? 0xb8f0a8 : Lu.gold }
        return 0xe8d3a8
    }

    private var bell: some View {
        TimelineView(.animation(minimumInterval: 0.1, paused: model.deadline == nil || model.phase != .playing)) { tl in
            let left = model.deadline.map { max(0, $0.timeIntervalSince(tl.date)) } ?? model.patience
            let f = model.patience > 0 ? CGFloat(left / model.patience) : 0
            HStack(spacing: 6) {
                Text("🔔").font(.system(size: 11))
                GeometryReader { g in
                    ZStack(alignment: .leading) {
                        Capsule().fill(Color.black.opacity(0.3))
                        Capsule().fill(Color(hex: f < 0.3 ? Lu.coral : Lu.mint)).frame(width: max(0, g.size.width * f))
                    }
                }
                .frame(height: 6)
            }
        }
        .frame(height: 10)
    }
}
