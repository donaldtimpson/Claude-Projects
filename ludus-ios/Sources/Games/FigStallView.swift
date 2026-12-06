import SwiftUI

// MARK: - The Fig Stall (Market · Money) — making change
//
// You keep a fruit stall on a sunny market street, with a queue of customers waiting their turn.
// A customer buys fruit and puts their money on the counter; you give the CHANGE by tapping coins
// (and later bills) out of the till into their purse. The count-up strip does it the way real
// cashiers do: start at the price and count UP to what they paid — pennies to the next round
// number, then a nickel, dimes, quarters, bills: "37… 38, 39, 40, 50!". The strip shows those
// round-number checkpoints ahead of you; every miss replays the right change in that same order.
//
// Difficulty (continuous, `d`): paid with a nickel (I) → a dime → a quarter → a dollar → two
// fruits (add them first) → $5 and $10 bills → $20 with three fruits. Helps leave per KIND of sale,
// never with a new one: the count-up strip fades (d 4–6) only on kinds at least 2 levels old, the
// coins' value badges (6–8) only on kinds 1.5 old; the customers' patience bar (from d 5.8, 45 s
// tightening to 20 s, running only once they've set their money down) and the fewest-pieces rule
// (7.5–9.5) only on kinds a level old. Every fruit has its own price band (a fig is cheap, a
// basket of strawberries is not).

struct FSFruit: Hashable {
    let id: String, emoji: String, one: String
    let lo: Int, hi: Int            // its price band, in cents
    var basket = false              // drawn in a little basket
}

let fsFruits: [FSFruit] = [
    .init(id: "fig", emoji: "", one: "fig", lo: 1, hi: 45),            // drawn (there's no fig emoji)
    .init(id: "lemon", emoji: "🍋", one: "lemon", lo: 1, hi: 60),
    .init(id: "banana", emoji: "🍌", one: "banana", lo: 1, hi: 60),
    .init(id: "apple", emoji: "🍎", one: "apple", lo: 2, hi: 95),
    .init(id: "pear", emoji: "🍐", one: "pear", lo: 2, hi: 95),
    .init(id: "orange", emoji: "🍊", one: "orange", lo: 3, hi: 95),
    .init(id: "peach", emoji: "🍑", one: "peach", lo: 5, hi: 95),
    .init(id: "cherries", emoji: "🍒", one: "bag of cherries", lo: 40, hi: 300),
    .init(id: "grapes", emoji: "🍇", one: "bunch of grapes", lo: 50, hi: 300),
    .init(id: "coconut", emoji: "🥥", one: "coconut", lo: 100, hi: 400),
    .init(id: "pineapple", emoji: "🍍", one: "pineapple", lo: 150, hi: 500),
    .init(id: "melon", emoji: "🍉", one: "melon", lo: 150, hi: 700),
    .init(id: "strawberries", emoji: "🍓", one: "basket of strawberries", lo: 100, hi: 600, basket: true),
    .init(id: "figBasket", emoji: "", one: "basket of figs", lo: 300, hi: 1000, basket: true),
    .init(id: "orangeBasket", emoji: "🍊", one: "basket of oranges", lo: 400, hi: 1000, basket: true),
    .init(id: "appleBasket", emoji: "🍎", one: "basket of apples", lo: 400, hi: 1000, basket: true),
]

private func fsFruit(_ id: String) -> FSFruit { fsFruits.first { $0.id == id } ?? fsFruits[3] }

/// `n` different fruits, one for each price, each price inside that fruit's band.
private func fsPick(_ prices: [Int]) -> [String] {
    var out: [String] = []
    for p in prices {
        let fits = fsFruits.filter { p >= $0.lo && p <= $0.hi && !out.contains($0.id) }
        out.append((fits.randomElement() ?? fsFruits.filter { !out.contains($0.id) }.randomElement()!).id)
    }
    return out
}

// MARK: Counting up

/// The change in COUNT-UP order: the fewest pieces, smallest first — pennies up to the next round
/// number, then the nickel, the dimes, the quarters, the bills. (US money is greedy-optimal, so
/// this is also the fewest pieces; and because the paid amount is a round number, each kind of
/// piece finishes on a round checkpoint: 37 → 40 → 50, 60 → 65 → 75 → $1.)
func fsCountUp(_ change: Int, _ till: [USMoney]) -> [USMoney] {
    usFewest(change, from: till).sorted()
}

/// The checkpoints a cashier says counting up from `price`: where each kind of piece finishes.
/// The last one is what the customer paid.
func fsCheckpoints(_ price: Int, _ plan: [USMoney]) -> [Int] {
    var out: [Int] = [], run = price
    for (i, k) in plan.enumerated() {
        run += k.cents
        if i == plan.count - 1 || plan[i + 1] != k { out.append(run) }
    }
    return out
}

// MARK: Sales

struct FSSale {
    var items: [(fruit: String, price: Int)]
    var paid: [USMoney]            // what the customer hands over
    var till: [USMoney]            // the compartments you can give change from
    var kind = 0                   // which kind of sale (the tier)
    var age: Double = 9            // how long (in d) this kind has been around
    var showTrack = true
    var showValues = true
    var fewest = false             // must give the fewest pieces
    var total: Int { items.reduce(0) { $0 + $1.price } }
    var paidSum: Int { paid.reduce(0) { $0 + $1.cents } }
    var change: Int { paidSum - total }
    var plan: [USMoney] { fsCountUp(change, till) }
    var checkpoints: [Int] { fsCheckpoints(total, plan) }
}

private let fsTiers: [Double] = [1, 2, 3, 4, 5.2, 6.4, 7.8]

@MainActor
private func fsSale(_ m: ArcadeModel) -> FSSale {
    let coinsTill: [USMoney] = USMoney.coins
    let k = m.tier(fsTiers, keep: 0.08)
    var s: FSSale
    switch k {
    case 0:
        let p = Int.random(in: max(1, 4 - m.rampInt(1, 3, to: 2)) ... 4)
        s = FSSale(items: [(fsPick([p])[0], p)], paid: [.nickel], till: [.penny])
    case 1:
        let p = Int.random(in: m.rampInt(5, 2, from: 2, to: 3)...9)
        s = FSSale(items: [(fsPick([p])[0], p)], paid: [.dime], till: [.penny, .nickel])
    case 2:
        let p = Int.random(in: m.rampInt(15, 5, from: 3, to: 4)...24)
        s = FSSale(items: [(fsPick([p])[0], p)], paid: [.quarter], till: [.penny, .nickel, .dime])
    case 3:
        let p = Int.random(in: m.rampInt(50, 10, from: 4, to: 5.5)...95)
        s = FSSale(items: [(fsPick([p])[0], p)], paid: [.one], till: coinsTill)
    case 4:
        let a = Int.random(in: 10...45), b = Int.random(in: 10...(95 - a))
        s = FSSale(items: Array(zip(fsPick([a, b]), [a, b])).map { ($0, $1) }, paid: [.one], till: coinsTill)
    case 5:
        let bill: USMoney = m.d > 7.5 && Bool.random() ? .ten : .five
        let p = 5 * Int.random(in: 21...(bill == .five ? 95 : 190))
        s = FSSale(items: [(fsPick([p])[0], p)], paid: [bill], till: [.penny, .nickel, .dime, .quarter, .one, .five])
    default:
        let ps = (0..<3).map { _ in 5 * Int.random(in: 15...m.rampInt(80, 120, from: 8, to: 10)) }
        s = FSSale(items: Array(zip(fsPick(ps), ps)).map { ($0, $1) }, paid: [.twenty], till: [.penny, .nickel, .dime, .quarter, .one, .five, .ten])
    }
    // Helps leave per kind, never while that kind is new.
    let age = m.d - fsTiers[k]
    s.kind = k; s.age = age
    s.showTrack = k == 0 || m.d < 3 || age < 2 || !m.chance(1, from: 4, to: 6)
    s.showValues = k == 0 || m.d < 3 || age < 1.5 || !m.chance(1, from: 6, to: 8)
    s.fewest = k >= 3 && age >= 1 && m.chance(1, from: 7.5, to: 9.5)
    return s
}

// MARK: Customers

private struct FSCustomer: Equatable {
    let face: String, tunic: UInt, yay: String
}

private let fsCustomers: [FSCustomer] = [
    .init(face: "👵", tunic: 0x7a6bc4, yay: "Thank you, dear!"),
    .init(face: "🐻", tunic: 0x3f8f6a, yay: "Yum yum! Thanks!"),
    .init(face: "🦊", tunic: 0xd0603a, yay: "Perfect change!"),
    .init(face: "🐵", tunic: 0xd9a33a, yay: "Ooh-ooh! Thanks!"),
    .init(face: "🐰", tunic: 0x5f8fd0, yay: "Hop-hop, hooray!"),
    .init(face: "🐸", tunic: 0xa64d79, yay: "Ribbit! Thank you!"),
    .init(face: "👴", tunic: 0x6d7f3a, yay: "Grazie, friend!"),
    .init(face: "🐼", tunic: 0xc4553f, yay: "Bamboo-tiful!"),
    .init(face: "👧", tunic: 0x3d79a6, yay: "Yay! Thank you!"),
    .init(face: "🦁", tunic: 0x8a4fb0, yay: "A roaring good job!"),
]

// MARK: - Model

@MainActor
private final class FigStallModel: ArcadeModel {
    enum Stage { case giving, done }
    enum Mood { case waiting, happy, cross }

    @Published var sale = FSSale(items: [("fig", 3)], paid: [.nickel], till: [.penny])
    @Published var customer = fsCustomers[0]
    @Published var queue: [FSCustomer] = Array(fsCustomers.shuffled().prefix(3))
    @Published var served = 0
    @Published var given: [USMoney] = []
    @Published var stage: Stage = .giving
    @Published var mood: Mood = .waiting
    @Published var serial = 0
    @Published var reveal = false
    @Published var note = ""
    @Published var sparks = 0
    @Published var deadline: Date?
    @Published var patience: Double = 0

    init() { super.init(key: GameID.figStall.rawValue) }
    /// About 75 s a level for a child: ~8 s a sale at I → 15–25 s by VI: 6, then 4 from IV (50–80 s).
    override func perLevel(_ level: Int) -> Int { level <= 3 ? 6 : 4 }

    var givenSum: Int { given.reduce(0) { $0 + $1.cents } }
    var needsDone: Bool { !sale.showTrack || sale.fewest }

    override func onBegin() {
        #if DEBUG
        if ProcessInfo.processInfo.environment["LUDUS_SELFCHECK"] != nil || ProcessInfo.processInfo.environment["LUDUS_SELFTEST"] != nil { selfTest() }
        #endif
        served = 0
        next()
    }

    func next() {
        // The next in the queue steps up; a new face joins the back.
        let c = queue.isEmpty ? fsCustomers.randomElement()! : queue.removeFirst()
        customer = c
        var add = fsCustomers.randomElement()!
        while add == c || queue.contains(add) { add = fsCustomers.randomElement()! }
        queue.append(add)
        sale = fsSale(self)
        given = []; stage = .giving; mood = .waiting; reveal = false; note = ""
        serial += 1
        // Patience only from d 5.8, and never on a kind of sale that is still new.
        patience = d < 5.8 || sale.age < 1 ? 0 : paced(ramp(45, 20, from: 5.8, to: 10))   // relaxed timing: 1.5×
        deadline = nil
        let s = serial
        countPending = nil        // a stale count from the last sale is never said over this one
        if d < 3 {
            // Said exactly as the bubble shows it.
            LibraryVoice.say("\(order) Here's \(sale.paidSum) cents.")
        }
        // The customer's patience runs only once they've walked up and set their money down.
        DispatchQueue.main.asyncAfter(deadline: .now() + 1.2) { [weak self] in self?.startClock(s) }
    }

    /// What the customer asks for, as the bubble shows it: "One fig, please!", "These, please!"
    var order: String {
        guard sale.items.count == 1 else { return "These, please!" }
        return "One \(fsFruit(sale.items[0].fruit).one), please!"
    }

    /// Starts the patience bar for sale `s` (it sits full until now).
    private func startClock(_ s: Int) {
        guard serial == s, stage == .giving, phase == .playing, patience > 0 else { return }
        deadline = Date().addingTimeInterval(patience)
        DispatchQueue.main.asyncAfter(deadline: .now() + patience) { [weak self] in
            guard let self, self.serial == s, self.stage == .giving, self.phase == .playing else { return }
            self.note = "Too slow! The change was \(usMoney(self.sale.change))."
            self.resolve(false)
        }
    }

    func give(_ k: USMoney) {
        guard phase == .playing, stage == .giving else { return }
        given.append(k)
        Sfx.play(.coin, volume: 0.7); Haptics.tap(0.45)
        // Count up out loud, the cashier's way — "38… 39… 40… 50!" — right up to the last piece.
        if givenSum <= sale.change && d < 3.5 && sale.showTrack {
            let v = sale.total + givenSum
            sayCount((v < 100 ? "\(v)" : usMoney(v)) + (givenSum == sale.change ? "!" : ""))
        }
        if givenSum > sale.change {
            note = "Too much! The change is \(usMoney(sale.change))."
            resolve(false)
        } else if givenSum == sale.change && !needsDone {
            resolve(true)
        }
    }

    /// Says a running total without cutting the one being said: a tap made while a number is
    /// still being spoken waits, and only the newest waiting total is said next.
    private var countSpeaking = false, countPending: String?
    private func sayCount(_ s: String) {
        if countSpeaking { countPending = s; return }
        countSpeaking = true
        LibraryVoice.say(s) { [weak self] in
            guard let self else { return }
            self.countSpeaking = false
            if let p = self.countPending { self.countPending = nil; self.sayCount(p) }
        }
    }

    /// Tap the purse: take the last piece back.
    func takeBack() {
        guard phase == .playing, stage == .giving, !given.isEmpty else { return }
        given.removeLast(); Sfx.play(.tick); Haptics.light()
    }

    func done() {
        guard phase == .playing, stage == .giving else { return }
        if givenSum != sale.change {
            note = givenSum < sale.change ? "Not enough! The change is \(usMoney(sale.change))."
                                          : "Too much! The change is \(usMoney(sale.change))."
            resolve(false)
        } else if sale.fewest && given.count > sale.plan.count {
            note = "Right amount — but use fewer coins!"
            resolve(false)
        } else {
            resolve(true)
        }
    }

    private func resolve(_ right: Bool) {
        stage = .done; deadline = nil
        if right {
            mood = .happy; sparks += 1; served += 1
            Sfx.play(.sparkle, volume: 0.5)
            hit()
        } else {
            mood = .cross; reveal = true
            miss(delay: 3.4)
        }
        let s = serial
        // A little longer after a counted-aloud win, so "…40, 50!" finishes before the next order.
        let counted = d < 3.5 && sale.showTrack
        DispatchQueue.main.asyncAfter(deadline: .now() + (right ? (counted ? 1.9 : 1.3) : 3.6)) { [weak self] in
            guard let self, self.serial == s, self.phase == .playing, !self.dying else { return }
            self.next()
        }
    }

    // One piece per call, counting UP as a cashier does (smallest first). A wrong round grabs a
    // piece bigger than what's left, or gives up short.
    private var botSerial = -1, botGood = true
    override func botAct(correct: Bool) {
        guard stage == .giving else { return }
        if botSerial != serial { botSerial = serial; botGood = correct }
        let left = sale.change - givenSum
        if left == 0 { done(); return }
        if !botGood {
            if let big = sale.till.first(where: { $0.cents > left }) { give(big) } else { done() }
            return
        }
        give(fsCountUp(left, sale.till).first!)
    }

    #if DEBUG
    private func selfTest() {
        var errs: [String] = []
        marketSweep(self) {
            let s = fsSale(self)
            if s.change <= 0 { errs.append("change \(s.change) paid \(s.paidSum) total \(s.total)") }
            if s.items.contains(where: { $0.price <= 0 }) { errs.append("price") }
            if s.till.allSatisfy({ $0.cents > s.change }) { errs.append("till can't make \(s.change)") }
            if Set(s.items.map(\.fruit)).count != s.items.count { errs.append("same fruit twice") }
            for it in s.items {
                let f = fsFruit(it.fruit)
                if it.price < f.lo || it.price > f.hi { errs.append("\(f.one) at \(usMoney(it.price)) outside its band") }
            }
            // The count-up plan: makes the change exactly, from the till, smallest first, and
            // ends on what they paid, through increasing checkpoints.
            let plan = s.plan
            if plan.reduce(0, { $0 + $1.cents }) != s.change { errs.append("plan sum") }
            if plan.contains(where: { !s.till.contains($0) }) { errs.append("plan off till") }
            if plan != plan.sorted() { errs.append("plan not ascending") }
            let cp = s.checkpoints
            if cp.last != s.paidSum { errs.append("last checkpoint \(cp.last ?? -1) ≠ paid \(s.paidSum)") }
            if zip(cp, cp.dropFirst()).contains(where: { $0 >= $1 }) || (cp.first ?? 0) <= s.total { errs.append("checkpoints not rising") }
            // Each checkpoint after the pennies is a multiple of 5 (a round number to count to).
            if cp.dropFirst().contains(where: { $0 % 5 != 0 }) || (plan.first != .penny && cp.contains(where: { $0 % 5 != 0 })) {
                errs.append("checkpoint not round \(cp)")
            }
            // Helps never leave a kind that is new.
            if s.age < 1.5 && !s.showValues { errs.append("badges gone on a new kind") }
            if s.age < 2 && !s.showTrack { errs.append("strip gone on a new kind") }
        }
        // Known count-ups.
        if fsCheckpoints(37, fsCountUp(13, USMoney.coins)) != [40, 50] { errs.append("37→50") }
        if fsCheckpoints(60, fsCountUp(40, USMoney.coins)) != [65, 75, 100] { errs.append("60→100") }
        if fsCheckpoints(345, fsCountUp(155, [.penny, .nickel, .dime, .quarter, .one, .five])) != [350, 400, 500] { errs.append("3.45→5") }
        marketLog("FIGSTALL SELFTEST: \(errs.isEmpty ? "OK" : "\(errs.count) errors \(Array(Set(errs)).prefix(8))")")
    }
    #endif
}
// MARK: - Scene

/// A sunny market street: sky, terracotta roofs and columns, and the stall's striped awning.
private struct FSStreet: View {
    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            ZStack(alignment: .topLeading) {
                LinearGradient(colors: [Color(hex: 0x7cc3ea), Color(hex: 0xcfe9f2)], startPoint: .top, endPoint: .bottom)
                MarketCloud(w: 130).position(x: w * 0.2, y: h * 0.16)
                MarketCloud(w: 90).position(x: w * 0.8, y: h * 0.11)
                // Houses across the street — tall, so the town fills the sky and the queue stands
                // on the street (the horizon sits high, at 32%).
                let horizon = h * 0.32
                HStack(alignment: .bottom, spacing: 0) {
                    ForEach(0..<5, id: \.self) { i in
                        VStack(spacing: 0) {
                            FSRoof().fill(Color(hex: [0xb5532e, 0xa4482a, 0xc0603a, 0xa94f2c, 0xb85a32][i])).frame(height: 28)
                            Rectangle().fill(Color(hex: [0xf1d9a8, 0xe8c48e, 0xf4e2bd, 0xdcb684, 0xefd09e][i]))
                                .overlay(
                                    VStack(spacing: 14) {
                                        ForEach(0..<3, id: \.self) { _ in
                                            HStack(spacing: 14) {
                                                ForEach(0..<2, id: \.self) { _ in
                                                    RoundedRectangle(cornerRadius: 3).fill(Color(hex: 0x6b4a2e).opacity(0.7)).frame(width: 14, height: 20)
                                                }
                                            }
                                        }
                                    }.padding(.top, 14), alignment: .top)
                                .clipped()
                        }
                        .frame(width: w / 5, height: max(60, min(horizon - 10, CGFloat([170, 215, 150, 200, 182][i]))))
                    }
                }
                .frame(width: w, height: horizon, alignment: .bottom)
                // The street (a darker kerb along the far side)
                VStack(spacing: 0) {
                    Rectangle().fill(Color(hex: 0x9a7f5a)).frame(height: 6)
                    Rectangle().fill(LinearGradient(colors: [Color(hex: 0xc9b08a), Color(hex: 0xa88d68)], startPoint: .top, endPoint: .bottom))
                }
                .frame(height: h - horizon).offset(y: horizon)
                // Awning
                VStack(spacing: 0) {
                    HStack(spacing: 0) {
                        ForEach(0..<8, id: \.self) { i in
                            Rectangle().fill(Color(hex: i % 2 == 0 ? 0xd9473a : 0xfaf1dc))
                        }
                    }
                    .frame(height: 70)
                    HStack(spacing: 0) {
                        ForEach(0..<8, id: \.self) { i in
                            FSScallop().fill(Color(hex: i % 2 == 0 ? 0xd9473a : 0xfaf1dc))
                        }
                    }
                    .frame(height: 18)
                }
                .frame(width: w)
                .shadow(color: .black.opacity(0.25), radius: 4, y: 3)
            }
        }
    }
}

private struct FSRoof: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX - 4, y: r.maxY)); p.addLine(to: CGPoint(x: r.midX, y: r.minY))
        p.addLine(to: CGPoint(x: r.maxX + 4, y: r.maxY)); p.closeSubpath()
        return p
    }
}

private struct FSScallop: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.minY))
        p.addLine(to: CGPoint(x: r.maxX, y: r.minY))
        p.addQuadCurve(to: CGPoint(x: r.minX, y: r.minY), control: CGPoint(x: r.midX, y: r.maxY * 2))
        return p
    }
}
// MARK: - Pieces

/// A fruit picture — the emoji (or a drawn fig); baskets show three in a little basket.
struct FSFruitIcon: View {
    let id: String
    var size: CGFloat = 40
    var body: some View {
        let f = fsFruit(id)
        if f.basket {
            ZStack(alignment: .bottom) {
                HStack(spacing: -size * 0.14) {
                    ForEach(0..<3, id: \.self) { _ in single(f, size * 0.44) }
                }
                .offset(y: -size * 0.4)
                Text("🧺").font(.system(size: size * 0.74))
            }
            .frame(width: size, height: size)
        } else {
            single(f, size)
        }
    }

    @ViewBuilder private func single(_ f: FSFruit, _ size: CGFloat) -> some View {
        if f.emoji.isEmpty {
            ZStack {
                Circle().fill(RadialGradient(colors: [Color(hex: 0xa86bb8), Color(hex: 0x5b2a6e)],
                                             center: UnitPoint(x: 0.35, y: 0.35), startRadius: 1, endRadius: size * 0.45))
                    .frame(width: size * 0.74, height: size * 0.74).offset(y: size * 0.1)
                Ellipse().fill(Color(hex: 0x6e3482)).frame(width: size * 0.34, height: size * 0.42).offset(y: -size * 0.16)
                Capsule().fill(Color(hex: 0x6a9a3a)).frame(width: size * 0.09, height: size * 0.2)
                    .rotationEffect(.degrees(15)).offset(x: size * 0.02, y: -size * 0.4)
            }
            .frame(width: size, height: size)
        } else {
            Text(f.emoji).font(.system(size: size * 0.86)).frame(width: size, height: size)
        }
    }
}

/// The top of the stall: its hanging sign (with the day's tally), the queue of customers waiting
/// their turn, and the fruit piled in crates.
private struct FSStallTop: View {
    @ObservedObject var model: FigStallModel
    var body: some View {
        GeometryReader { g in
            let h = g.size.height
            ZStack(alignment: .bottom) {
                if h > 170 {
                    sign.frame(maxHeight: .infinity, alignment: .top).padding(.top, 4)
                }
                if h > 90 {
                    HStack(alignment: .bottom, spacing: 0) {
                        queue
                        Spacer(minLength: 8)
                        FSCrates()
                    }
                    .padding(.horizontal, 4)
                }
            }
            .frame(width: g.size.width, height: h)
        }
    }

    private var sign: some View {
        VStack(spacing: 0) {
            VStack(spacing: 2) {
                HStack(spacing: 6) {
                    FSFruitIcon(id: "fig", size: 26)
                    Text("THE FIG STALL").font(luSerif(20, .black)).tracking(1.5).foregroundStyle(Color(hex: 0xfdf3d7))
                    FSFruitIcon(id: "fig", size: 26)
                }
                Text(model.served == 0 ? "Open for business!" : "Customers served: \(model.served)")
                    .font(luFont(13, .heavy)).foregroundStyle(Color(hex: 0xf3d9b0).opacity(0.9))
                    .contentTransition(.numericText())
            }
            .padding(.horizontal, 16).padding(.vertical, 8)
            .background(
                RoundedRectangle(cornerRadius: 8)
                    .fill(LinearGradient(colors: [Color(hex: 0x8a5a30), Color(hex: 0x5e3a1c)], startPoint: .top, endPoint: .bottom))
                    .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color(hex: 0xc9a46a), lineWidth: 2.5))
                    .shadow(color: .black.opacity(0.3), radius: 4, y: 3)
            )
        }
        .animation(.spring(response: 0.4, dampingFraction: 0.7), value: model.served)
    }

    private var post: some View {
        VStack(spacing: 0) {
            Circle().fill(Color(hex: Lu.gold)).frame(width: 12, height: 12)
            Rectangle().fill(Color(hex: 0xb8902e)).frame(width: 5, height: 26)
            Capsule().fill(Color(hex: 0x8a6a1e)).frame(width: 20, height: 5)
        }
    }

    /// The queue: the next customer first (nearest the counter), the rest behind, a little smaller.
    private var queue: some View {
        HStack(alignment: .bottom, spacing: -6) {
            ForEach(Array(model.queue.enumerated()), id: \.element.face) { i, c in
                let k: CGFloat = [0.6, 0.52, 0.45][min(i, 2)]
                VStack(spacing: 0) {
                    if i == 0 {
                        Text("NEXT").font(luFont(11, .heavy)).tracking(1.5).foregroundStyle(Color(hex: Lu.inkDark))
                            .padding(.horizontal, 6).padding(.vertical, 2)
                            .background(Capsule().fill(Color(hex: 0xfdf3d7)))
                    }
                    FSCustomerView(c: c, mood: .waiting)
                        .scaleEffect(k)
                        .frame(width: 130 * k, height: 150 * k)
                }
                .zIndex(Double(10 - i))
                .transition(.asymmetric(insertion: .move(edge: .trailing).combined(with: .opacity), removal: .opacity))
            }
        }
        // A rope line in front of the queue, on two brass posts.
        .overlay(alignment: .bottom) {
            ZStack {
                Capsule().fill(Color(hex: 0xa8322c)).frame(height: 6).padding(.horizontal, 6).offset(y: -14)
                HStack {
                    post
                    Spacer()
                    post
                }
            }
            .frame(height: 44).offset(y: 4)
        }
        .animation(.spring(response: 0.5, dampingFraction: 0.8), value: model.serial)
    }
}

/// Wooden crates heaped with fruit, stacked two and one.
private struct FSCrates: View {
    var body: some View {
        VStack(spacing: -4) {
            crate(["🍊", "🍊", "🍊"])
            HStack(spacing: 4) {
                crate(["🍎", "🍎", "🍎"])
                crate(["fig", "fig", "fig"])
            }
        }
    }

    private func crate(_ fruit: [String]) -> some View {
        VStack(spacing: -12) {
            HStack(spacing: -8) {
                ForEach(Array(fruit.enumerated()), id: \.offset) { _, f in
                    if f == "fig" { FSFruitIcon(id: "fig", size: 26) } else { Text(f).font(.system(size: 22)) }
                }
            }
            .zIndex(0)
            ZStack {
                RoundedRectangle(cornerRadius: 3)
                    .fill(LinearGradient(colors: [Color(hex: 0xc48a4c), Color(hex: 0x8d5a2e)], startPoint: .top, endPoint: .bottom))
                VStack(spacing: 5) {
                    ForEach(0..<2, id: \.self) { _ in Rectangle().fill(Color(hex: 0x6e4524).opacity(0.7)).frame(height: 2) }
                }
                .padding(.horizontal, 4)
            }
            .overlay(RoundedRectangle(cornerRadius: 3).stroke(Color(hex: 0x5a3519), lineWidth: 2))
            .frame(width: 66, height: 28)
            .zIndex(1)
        }
    }
}

/// The customer: a face over a tunic, arms resting on the counter.
private struct FSCustomerView: View {
    let c: FSCustomer
    let mood: FigStallModel.Mood
    @State private var bob = false
    var body: some View {
        ZStack {
            // Tunic + arms
            FSTunic().fill(LinearGradient(colors: [luShade(c.tunic, 25), luShade(c.tunic, -30)], startPoint: .top, endPoint: .bottom))
                .frame(width: 120, height: 90).offset(y: 52)
            Capsule().fill(Color(hex: 0xdcb48c)).frame(width: 66, height: 8).offset(y: 44)       // the belt
            Text(c.face).font(.system(size: 84))
                .offset(y: -18 + (bob ? -3 : 0))
                .rotationEffect(.degrees(mood == .happy ? -8 : 0))
            if mood != .waiting {
                Text(mood == .happy ? "😍" : "😠").font(.system(size: 30)).offset(x: 46, y: -54)
                    .transition(.scale)
            }
        }
        .frame(width: 130, height: 150)
        .modifier(MarketShake(shakes: mood == .cross ? 1 : 0))
        .animation(.spring(response: 0.3, dampingFraction: 0.45), value: mood)
        .onAppear { withAnimation(.easeInOut(duration: 1.1).repeatForever()) { bob = true } }
    }
}

private struct FSTunic: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.midX - r.width * 0.2, y: r.minY))
        p.addLine(to: CGPoint(x: r.midX + r.width * 0.2, y: r.minY))
        p.addQuadCurve(to: CGPoint(x: r.maxX, y: r.minY + r.height * 0.35), control: CGPoint(x: r.maxX - 6, y: r.minY))
        p.addLine(to: CGPoint(x: r.maxX - 8, y: r.maxY))
        p.addLine(to: CGPoint(x: r.minX + 8, y: r.maxY))
        p.addLine(to: CGPoint(x: r.minX, y: r.minY + r.height * 0.35))
        p.addQuadCurve(to: CGPoint(x: r.midX - r.width * 0.2, y: r.minY), control: CGPoint(x: r.minX + 6, y: r.minY))
        p.closeSubpath()
        return p
    }
}

/// A leather purse, open: the change you give lands in it.
private struct FSPurse: View {
    let given: [USMoney]
    let showValues: Bool
    var body: some View {
        ZStack(alignment: .top) {
            FSPurseShape().fill(LinearGradient(colors: [Color(hex: 0x9a5b2e), Color(hex: 0x6a3a18)], startPoint: .top, endPoint: .bottom))
                .overlay(FSPurseShape().stroke(Color(hex: 0x3f210c), lineWidth: 3))
            Ellipse().fill(Color(hex: 0x2c160a)).frame(height: 22).padding(.horizontal, 14).offset(y: 2)
            // The gold kiss-lock frame, sprung open
            HStack(spacing: 0) {
                FSClasp().stroke(Color(hex: Lu.gold), style: StrokeStyle(lineWidth: 4, lineCap: .round)).frame(width: 60, height: 20)
                    .rotationEffect(.degrees(-14), anchor: .bottomTrailing)
                Spacer()
                FSClasp().stroke(Color(hex: Lu.gold), style: StrokeStyle(lineWidth: 4, lineCap: .round)).frame(width: 60, height: 20)
                    .scaleEffect(x: -1).rotationEffect(.degrees(14), anchor: .bottomLeading)
            }
            .padding(.horizontal, 8).offset(y: -10)
            if given.isEmpty {
                Text("CHANGE").font(luFont(13, .heavy)).tracking(2).foregroundStyle(Color(hex: 0xf3d9b0).opacity(0.7))
                    .offset(y: 44)
            }
            // Coins piling up
            // Bills three to a row and coins six, so a fistful of change stays inside the purse.
            let rows: [[Int]] = {
                var out: [[Int]] = []
                for bills in [true, false] {
                    let idx = given.indices.filter { given[$0].isBill == bills }
                    let cols = bills ? 3 : 6
                    for r in stride(from: 0, to: idx.count, by: cols) { out.append(Array(idx[r..<min(idx.count, r + cols)])) }
                }
                return out
            }()
            VStack(spacing: -10) {
                ForEach(rows, id: \.self) { row in
                    HStack(spacing: -8) {
                        ForEach(row, id: \.self) { i in
                            USMoneyView(kind: given[i], size: given[i].isBill ? 22 : 34, showValue: showValues)
                                .transition(.move(edge: .bottom).combined(with: .opacity))
                        }
                    }
                }
            }
            .offset(y: -14)
        }
        .frame(width: 150, height: 84)
        .animation(.spring(response: 0.3, dampingFraction: 0.65), value: given.count)
    }
}

/// Half of a purse's clasp: an arc ending in a little ball.
private struct FSClasp: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.maxY))
        p.addQuadCurve(to: CGPoint(x: r.maxX, y: r.maxY), control: CGPoint(x: r.minX + r.width * 0.2, y: r.minY))
        p.addEllipse(in: CGRect(x: r.maxX - 5, y: r.maxY - 12, width: 9, height: 9))
        return p
    }
}

private struct FSPurseShape: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX + 6, y: r.minY + 10))
        p.addLine(to: CGPoint(x: r.maxX - 6, y: r.minY + 10))
        p.addQuadCurve(to: CGPoint(x: r.maxX - 22, y: r.maxY), control: CGPoint(x: r.maxX + 6, y: r.maxY - 6))
        p.addLine(to: CGPoint(x: r.minX + 22, y: r.maxY))
        p.addQuadCurve(to: CGPoint(x: r.minX + 6, y: r.minY + 10), control: CGPoint(x: r.minX - 6, y: r.maxY - 6))
        p.closeSubpath()
        return p
    }
}

// MARK: - View

struct FigStallView: View {
    let onClose: () -> Void
    @StateObject private var model = FigStallModel()

    var body: some View {
        ArcadeShell(model: model, spec: GameID.figStall.spec!, accent: Lu.tangerine,
                    onClose: { LibraryVoice.stop(); onClose() },
                    backdrop: { FSStreet() }) {
            FSPlay(model: model)
        }
        .onDisappear { LibraryVoice.stop() }
    }
}

private struct FSPlay: View {
    @ObservedObject var model: FigStallModel
    private var s: FSSale { model.sale }

    var body: some View {
        VStack(spacing: 6) {
            Color.clear.frame(height: 96)
            // Spare height goes up here — the stall's sign, the queue and the fruit crates — so
            // the counter stays in one piece right above the till.
            FSStallTop(model: model).frame(maxHeight: .infinity)
            patienceBar
            customerRow
            counter
            track
            Color.clear.frame(height: 10)
            Text("THE TILL — tap to give change").font(luFont(13, .heavy)).tracking(1)
                .foregroundStyle(Color(hex: 0x4e2e15).opacity(0.8))
            till
            if model.needsDone {
                let ready = model.stage == .giving
                LudusButton(title: "Give change 🤝",
                            fill: ready ? [Lu.mint, 0x3f8f4a] : [Lu.silver, 0xa79f8b],
                            shadow: ready ? 0x2a6a33 : 0x6f6857, fullWidth: true) { model.done() }
                    .opacity(model.given.isEmpty ? 0.6 : 1)
                    .disabled(model.given.isEmpty)
            }
        }
        .padding(.horizontal, 12).padding(.bottom, 6)
    }

    @ViewBuilder private var patienceBar: some View {
        TimelineView(.animation(minimumInterval: 0.1, paused: model.deadline == nil || model.phase != .playing)) { tl in
            // Full until the customer has settled; then it drains.
            let left = model.deadline.map { max(0, $0.timeIntervalSince(tl.date)) } ?? model.patience
            let f = model.patience > 0 ? CGFloat(left / model.patience) : 0
            HStack(spacing: 6) {
                Text("⏳").font(.system(size: 14))
                GeometryReader { g in
                    ZStack(alignment: .leading) {
                        Capsule().fill(Color.black.opacity(0.25))
                        Capsule().fill(Color(hex: f < 0.3 ? Lu.coral : Lu.mint)).frame(width: max(0, g.size.width * f))
                    }
                }
                .frame(height: 8)
            }
        }
        .frame(height: 14)
        .opacity(model.patience > 0 && model.stage == .giving ? 1 : 0)
    }

    private var customerRow: some View {
        HStack(alignment: .bottom, spacing: 4) {
            FSCustomerView(c: model.customer, mood: model.mood)
                .id(model.serial)
                .transition(.asymmetric(insertion: .move(edge: .top).combined(with: .opacity), removal: .opacity))
                .overlay(MarketSparks(trigger: model.sparks, glyphs: ["✨", "⭐️", "🪙"]))   // (a fade in place under Reduce Motion)
            MarketBubble(fill: 0xfdf6e3) {
                VStack(alignment: .leading, spacing: 6) {
                    if model.mood == .happy {
                        HStack(spacing: 6) {
                            AnswerMark(verdict: .right, size: 22)
                            Text(model.customer.yay).font(luFont(20, .heavy)).foregroundStyle(Color(hex: Lu.inkDark))
                        }
                    } else if model.reveal {
                        // A miss: ✗ by shape as well as the red words.
                        HStack(alignment: .top, spacing: 6) {
                            AnswerMark(verdict: .wrong, size: 22)
                            Text(model.note).font(luFont(18, .heavy)).foregroundStyle(Color(hex: 0xa33a24))
                                .fixedSize(horizontal: false, vertical: true)
                        }
                    } else {
                        Text(model.order)
                            .font(luFont(17, .heavy)).foregroundStyle(Color(hex: Lu.inkDark))
                            .lineLimit(2).minimumScaleFactor(0.8)
                        HStack(spacing: 4) {
                            Text("Here's").font(luFont(17, .heavy)).foregroundStyle(Color(hex: Lu.inkDark))
                            Text(usMoney(s.paidSum)).font(luFont(22)).foregroundStyle(Color(hex: 0x2f7a3a))
                        }
                    }
                }
                .frame(maxWidth: .infinity, minHeight: 60, alignment: .leading)
            }
            .padding(.bottom, 60)
        }
        .padding(.bottom, -14)
        .animation(.spring(response: 0.45, dampingFraction: 0.75), value: model.serial)
    }

    /// The counter: the fruit with price tags, their open purse (the change goes in), and the
    /// money they paid.
    private var counter: some View {
        HStack(alignment: .center, spacing: 6) {
            VStack(spacing: 4) {
                ForEach(Array(s.items.enumerated()), id: \.offset) { _, it in
                    HStack(spacing: 2) {
                        FSFruitIcon(id: it.fruit, size: s.items.count > 1 ? 30 : 46)
                        Text(usMoney(it.price)).font(luFont(s.items.count > 1 ? 14 : 18, .heavy)).foregroundStyle(Color(hex: Lu.inkDark))
                            .padding(.horizontal, 5)
                            .background(Capsule().fill(Color(hex: 0xfdf3d7)))
                            .lineLimit(1).fixedSize()
                    }
                }
            }
            .frame(minWidth: 84)
            Button(action: { model.takeBack() }) {
                FSPurse(given: model.given, showValues: s.showValues)
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Their purse: change given so far" + (s.showValues ? ", \(usMoney(model.given.reduce(0) { $0 + $1.cents }))" : ""))
            .accessibilityHint("Tap to take the last coin back")
            .frame(maxWidth: .infinity)
            VStack(spacing: 2) {
                Text("PAID").font(luFont(11, .heavy)).tracking(1.5).foregroundStyle(Color(hex: 0xfdf3d7))
                ForEach(Array(s.paid.enumerated()), id: \.offset) { _, k in USMoneyView(kind: k, size: k.isBill ? 34 : 50, showValue: true) }
            }
            .frame(minWidth: 70)
        }
        .padding(.horizontal, 10).padding(.vertical, 10)
        .frame(maxWidth: .infinity, minHeight: 120)
        .background(
            RoundedRectangle(cornerRadius: 10)
                .fill(LinearGradient(colors: [Color(hex: 0xb07a46), Color(hex: 0x7a4b25)], startPoint: .top, endPoint: .bottom))
                .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color(hex: 0x4e2e15), lineWidth: 3))
                .shadow(color: .black.opacity(0.3), radius: 5, y: 3)
        )
    }

    /// Count UP from the price to what they paid. While giving: the price, every running total so
    /// far, and the round-number checkpoints still ahead (dashed) — a running total that lands on
    /// one turns gold. On a miss: the right change, piece by piece in count-up order.
    private var track: some View {
        let steps: [Int] = model.given.indices.map { i in s.total + model.given[0...i].reduce(0) { $0 + $1.cents } }
        let cur = steps.last ?? s.total
        let cps = s.checkpoints
        let ahead = cps.filter { $0 > cur }
        return VStack(spacing: 4) {
            if model.reveal {
                ViewThatFits(in: .horizontal) {
                    answerRow(big: true)
                    answerRow(big: false)
                    answerTwoRows
                }
            } else if s.showTrack {
                ScrollViewReader { sv in
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 4) {
                            chip(usMoney(s.total), Lu.ink, Lu.inkDark)
                            ForEach(Array(steps.enumerated()), id: \.offset) { i, v in
                                arrow
                                chip(usMoney(v), v > s.paidSum ? Lu.coral : (v == s.paidSum ? Lu.mint : (cps.contains(v) ? Lu.gold : 0xfdf3d7)), Lu.inkDark)
                                    // Too far (✗) / just right (✓) by shape as well as colour.
                                    .answerMark(v > s.paidSum ? .wrong : (v == s.paidSum ? .right : nil), size: 18, inset: 4)
                                    .id(i)
                            }
                            ForEach(ahead, id: \.self) { v in
                                Text(cur == s.total && v == ahead.first ? "→" : "…").font(luFont(14)).foregroundStyle(Color(hex: Lu.inkDark).opacity(0.5))
                                ghost(usMoney(v), last: v == s.paidSum)
                            }
                        }
                        .padding(.horizontal, 4)
                    }
                    .onChange(of: model.given.count) { n in
                        withAnimation { sv.scrollTo(max(0, n - 1), anchor: .center) }
                    }
                }
            } else {
                Text(s.items.count > 1 ? "Add it up, then count up to \(usMoney(s.paidSum))!" : "Count up from \(usMoney(s.total)) to \(usMoney(s.paidSum))!")
                    .font(luFont(16, .heavy)).foregroundStyle(Color(hex: Lu.inkDark)).opacity(0.75)
                    .lineLimit(1).minimumScaleFactor(0.7)
            }
        }
        .padding(8)
        .frame(maxWidth: .infinity, minHeight: 58)
        .background(RoundedRectangle(cornerRadius: 14).fill(Color.white.opacity(model.reveal ? 0.85 : 0.6)))
        .animation(.spring(response: 0.25, dampingFraction: 0.7), value: model.given.count)
    }

    private var arrow: some View {
        Text("→").font(luFont(14)).foregroundStyle(Color(hex: Lu.inkDark).opacity(0.6))
    }

    /// The right change, counted up: 37¢ ·1¢×3→ 40¢ ·10¢→ 50¢.
    /// A long count-up (three or more kinds of piece) that won't fit one line goes on two.
    private var answerTwoRows: some View {
        let n = answerGroups.count, cut = (n + 1) / 2
        return VStack(alignment: .leading, spacing: 4) {
            answerRow(big: false, range: 0..<cut)
            answerRow(big: false, range: cut..<n)
        }
    }

    private var answerGroups: [(USMoney, Int)] {
        s.plan.reduce(into: []) { acc, k in
            if let l = acc.last, l.0 == k { acc[acc.count - 1].1 += 1 } else { acc.append((k, 1)) }
        }
    }

    private func answerRow(big: Bool, range: Range<Int>? = nil) -> some View {
        let groups = answerGroups
        let r = range ?? 0..<groups.count
        let cps = s.checkpoints
        return HStack(spacing: big ? 4 : 2) {
            smallChip(usMoney(r.lowerBound == 0 ? s.total : cps[r.lowerBound - 1]), r.lowerBound == 0 ? Lu.ink : Lu.gold, big)
            ForEach(Array(groups.enumerated()).filter { r.contains($0.offset) }, id: \.offset) { i, g in
                HStack(spacing: 1) {
                    Text("+").font(luFont(big ? 14 : 12, .heavy)).foregroundStyle(Color(hex: Lu.inkDark).opacity(0.6))
                    USMoneyView(kind: g.0, size: g.0.isBill ? (big ? 22 : 18) : (big ? 30 : 24), showValue: true)
                    if g.1 > 1 { Text("×\(g.1)").font(luFont(big ? 14 : 13, .heavy)).foregroundStyle(Color(hex: Lu.inkDark)) }
                }
                Text("→").font(luFont(big ? 13 : 11)).foregroundStyle(Color(hex: Lu.inkDark).opacity(0.6))
                smallChip(usMoney(cps[i]), i == cps.count - 1 ? Lu.mint : Lu.gold, big)
            }
        }
        .fixedSize()
        .padding(.horizontal, 4)
    }

    private func smallChip(_ t: String, _ bg: UInt, _ big: Bool) -> some View {
        Text(t).font(luFont(big ? 17 : 14, .heavy)).foregroundStyle(Color(hex: Lu.inkDark)).monospacedDigit()
            .padding(.horizontal, big ? 6 : 4).padding(.vertical, 3)
            .background(Capsule().fill(Color(hex: bg)))
            .fixedSize()
    }

    private func chip(_ t: String, _ bg: UInt, _ fg: UInt) -> some View {
        Text(t).font(luFont(model.d < 4 ? 24 : 18, .heavy)).foregroundStyle(Color(hex: fg)).monospacedDigit()
            .padding(.horizontal, 8).padding(.vertical, 4)
            .background(Capsule().fill(Color(hex: bg)))
    }

    /// A checkpoint still ahead: dashed, waiting to be counted to.
    private func ghost(_ t: String, last: Bool) -> some View {
        Text(t).font(luFont(model.d < 4 ? 22 : 16, .heavy)).foregroundStyle(Color(hex: Lu.inkDark).opacity(last ? 0.85 : 0.55)).monospacedDigit()
            .padding(.horizontal, 8).padding(.vertical, 4)
            .background(Capsule().fill(Color(hex: last ? Lu.gold : 0xfdf3d7).opacity(last ? 0.6 : 0.35)))
            .overlay(Capsule().stroke(Color(hex: Lu.inkDark).opacity(0.35), style: StrokeStyle(lineWidth: 1.5, dash: [4, 3])))
    }

    /// The till: a drawer of compartments; tap one to give that coin or bill.
    private var till: some View {
        let bills = s.till.filter(\.isBill), coins = s.till.filter { !$0.isBill }
        return VStack(spacing: 8) {
            if !bills.isEmpty {
                HStack(spacing: 6) {
                    ForEach(bills, id: \.self) { k in compartment(k) }
                }
            }
            HStack(spacing: 6) {
                ForEach(coins, id: \.self) { k in compartment(k) }
            }
        }
        .padding(10)
        .background(
            RoundedRectangle(cornerRadius: 16)
                .fill(LinearGradient(colors: [Color(hex: 0x5a3519), Color(hex: 0x3e230f)], startPoint: .top, endPoint: .bottom))
                .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(hex: 0xc9a46a), lineWidth: 3))
                .shadow(color: .black.opacity(0.35), radius: 6, y: 3)
        )
    }

    private func compartment(_ k: USMoney) -> some View {
        Button(action: { model.give(k) }) {
            ZStack {
                ForEach(0..<3, id: \.self) { i in
                    USMoneyView(kind: k, size: k.isBill ? 36 : 64, showValue: false)
                        .offset(x: k.isBill ? CGFloat(i) * 2 : 0, y: CGFloat(2 - i) * -3).opacity(0.85)
                }
                USMoneyView(kind: k, size: k.isBill ? 36 : 64, showValue: s.showValues)
            }
            .frame(maxWidth: .infinity, minHeight: k.isBill ? 54 : 80)
            .background(RoundedRectangle(cornerRadius: 10).fill(Color(hex: 0x2a170a)))
        }
        .buttonStyle(FSPressStyle())
        .disabled(model.stage != .giving)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Give a \(k.spokenValue)")
        .accessibilityAddTraits(.isButton)
    }
}

private struct FSPressStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label.scaleEffect(configuration.isPressed ? 0.92 : 1)
            .animation(.spring(response: 0.2, dampingFraction: 0.6), value: configuration.isPressed)
    }
}
