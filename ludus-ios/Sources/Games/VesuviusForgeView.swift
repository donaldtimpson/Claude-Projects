import SwiftUI

// MARK: - Vulcan's Forge (Vesuvius · Science — states of matter)
//
// Deep inside Vesuvius, Vulcan's crucible sits over a fire. Each order says what to make — and
// how hot it may get: "Melt the chocolate, but keep it under 50°C!", "Boil the water — but don't
// let it boil dry!", "Melt the tin — no hotter than 310°C!". HOLD the bellows and the fire roars,
// the thermometer climbs, and the stuff in the pot really changes. HOLD the snow bucket to cool.
//
// Every order has a temperature WINDOW, and the ring on the order card fills only while the pot is
// in the asked-for state, inside the window, AND neither button is roaring at full ("let it sit") — so
// holding BLOW never wins: you have to stop in time. (Boiling and evaporating are processes that
// need the fire, so their rings fill while it works — and holding BLOW boils the pot dry or makes
// the brine boil.) Overshooting a window's ceiling spoils the order: chocolate scorches, wax
// smokes, overheated metal spoils the casting.
//
// The physics is honest: a substance sits AT its melting / boiling point while it changes state
// (the heat goes into melting, not warming), every material has its real melting point, and heat
// leaks toward room temperature when the fire is low (slowly in a hot mold, so casts start hot
// and must be actively cooled with snow).
//
// PREDICTION rounds (from d≈4.6): two pots on one fire — "Which melts first?" — tap a pot, then
// watch them heat and see. Later: "Both are molten — which turns SOLID first as they cool?", and
// dry ice: "Warm it — will it turn into a LIQUID or a GAS?" (it sublimes).
//
// Continuous difficulty (all off `d`):
//   • content tiers: melting (ice, chocolate) → water's other changes (boil, freeze, condense,
//     chill a drink) and wax → metals (melt within a ceiling; cast from hot) → predictions →
//     Vesuvius itself (rock ↔ lava) → evaporating sea water to salt, freeze-first and dry ice;
//   • the fire answers the bellows more and more lazily (heat momentum 0.15 s → 0.9 s), and the
//     heat moves faster (pace 0.6 → 1), so stopping in time takes planning;
//   • the hold-ring time grows 1.4 s → 2.6 s; metal windows narrow (20% → 10% of the scale);
//   • the window band on the thermometer fades out from d≈4 to d≈7; from d≈6 the thermometer has
//     only neutral ticks (no "1,538°" mark printing the answer) — the order states its ceiling;
//   • fuel for the fire: none below d≈3, then 45 s easing to 13 s (⏳ for cooling orders). The
//     counter waits until the order has been SAID (or the first press), sitting full. Metals
//     arrive 0.8 later than the fuel; predictions have no clock.
//
// Each order is read aloud for pre-readers (🔊 on the card repeats it); the words on the card
// are the words spoken. `fgSelfCheck` (DEBUG; printed with LUDUS_SELFCHECK) checks every
// melting / boiling point against a reference table and that every order is winnable by letting
// go and NOT winnable by holding one button.

// MARK: Materials

private enum FState: Int { case solid, liquid, gas
    var word: String { ["SOLID", "LIQUID", "GAS"][rawValue] }
}

private struct FMat {
    let key: String
    let name: String              // "gold"
    let melt: Double
    let boil: Double?             // only water (and sea water) boils inside the game's range
    let lo: Double, hi: Double    // thermometer range
    let solidHex: UInt, liquidHex: UInt
    let glows: Bool               // red-hot glow (metals, rock)
    let fact: String              // shown after the round
    var span: Double { hi - lo }
}

private let fWater = FMat(key: "water", name: "water", melt: 0, boil: 100, lo: -30, hi: 130,
                          solidHex: 0xc9ecff, liquidHex: 0x3f9be0, glows: false,
                          fact: "Ice melts at 0°C and water boils at 100°C")
private let fMats: [String: FMat] = [
    "water": fWater,
    "seawater": FMat(key: "seawater", name: "sea water", melt: -2, boil: 100, lo: -10, hi: 130,
                     solidHex: 0xd6eef5, liquidHex: 0x2f9a9a, glows: false,
                     fact: "Water evaporates even below boiling and leaves its salt behind — Romans made salt in salt pans"),
    "chocolate": FMat(key: "chocolate", name: "chocolate", melt: 34, boil: nil, lo: 0, hi: 70,
                      solidHex: 0x6b3b1f, liquidHex: 0x7a4425, glows: false,
                      fact: "Chocolate melts at about 34°C — just under body heat — and scorches above about 50°C"),
    "wax": FMat(key: "wax", name: "candle wax", melt: 60, boil: nil, lo: 0, hi: 120,
                solidHex: 0xf4ead2, liquidHex: 0xe9d9a8, glows: false,
                fact: "Candle wax melts at about 60°C; candle makers keep it below about 90°C"),
    "tin": FMat(key: "tin", name: "tin", melt: 232, boil: nil, lo: 0, hi: 400,
                solidHex: 0xbfc4c9, liquidHex: 0xdfe4ea, glows: false,
                fact: "Tin melts at 232°C"),
    "lead": FMat(key: "lead", name: "lead", melt: 327, boil: nil, lo: 0, hi: 500,
                 solidHex: 0x8d939c, liquidHex: 0xb3b9c2, glows: false,
                 fact: "Lead melts at 327°C — Romans made water pipes from it (Latin: plumbum)"),
    "silver": FMat(key: "silver", name: "silver", melt: 962, boil: nil, lo: 0, hi: 1400,
                   solidHex: 0xd9dde3, liquidHex: 0xf2f4f7, glows: true,
                   fact: "Silver melts at 962°C — a little cooler than gold"),
    "gold": FMat(key: "gold", name: "gold", melt: 1064, boil: nil, lo: 0, hi: 1500,
                 solidHex: 0xf2c230, liquidHex: 0xffd75a, glows: true,
                 fact: "Gold melts at 1064°C"),
    "iron": FMat(key: "iron", name: "iron", melt: 1538, boil: nil, lo: 0, hi: 2200,
                 solidHex: 0x6d6f75, liquidHex: 0xff9a3c, glows: true,
                 fact: "Iron melts at 1538°C — hotter than gold"),
    "rock": FMat(key: "rock", name: "rock", melt: 1150, boil: nil, lo: 0, hi: 1600,
                 solidHex: 0x4a4646, liquidHex: 0xff6a1a, glows: true,
                 fact: "Basalt rock melts at about 1000–1200°C into magma; out of a volcano it's called lava"),
    "dryice": FMat(key: "dryice", name: "dry ice", melt: -78.5, boil: nil, lo: -100, hi: 20,
                   solidHex: 0xf4f8fb, liquidHex: 0xf4f8fb, glows: false,
                   fact: "Dry ice (frozen carbon dioxide) turns straight into gas at −78.5°C — that's called sublimation"),
]

/// Reference melting / boiling points (°C) the self-check holds the table to.
private let fReference: [String: (Double, Double?)] = [
    "water": (0, 100), "seawater": (-2, 100), "chocolate": (34, nil), "wax": (60, nil), "tin": (232, nil),
    "lead": (327, nil), "silver": (962, nil), "gold": (1064, nil), "iron": (1538, nil), "rock": (1150, nil), "dryice": (-78.5, nil),
]

private func aOrAn(_ w: String) -> String { "aeiou".contains(w.lowercased().first ?? "x") ? "an" : "a" }

private enum FGoal: Equatable { case state(FState), boiling, evaporate }

private struct FOrder {
    var mat: FMat
    var start: FState
    var startT: Double
    var goal: FGoal
    var lo: Double, hi: Double             // the window (°C)
    var ruinAbove: Double? = nil           // spoiled above this
    var ruinWhy = ""
    var ruinFrozen = false                 // a liquid order that freezes solid is spoiled
    var ruinBoilDry = false
    var leak = 0.1                         // how fast heat drains toward room temperature
    var say: String                        // the order card's words
    var done: String                       // the cheer line
    var icon: String                       // the order card's picture
    var title: String                      // "MAKE IT LIQUID"
    /// A cooling order (the snow does the work): to a colder state, or colder within the same one.
    var cooling: Bool {
        guard let g = goalState else { return false }
        return start.rawValue > g.rawValue || (start == g && hi < startT)
    }
    var goalState: FState? {
        switch goal { case .state(let s): return s; case .boiling: return nil; case .evaporate: return .liquid }
    }
}

/// A prediction round: two pots (or dry ice and two answers).
private struct FPredict {
    enum Kind { case meltFirst, freezeFirst, sublime }
    var kind: Kind
    var mats: [FMat]                       // two for melt/freeze-first; one for sublime
    var labels: [String] = []              // the pots' names ("ice" for solid water)
    var answer: Int                       // the pot (or 0 = LIQUID, 1 = GAS)
    var say: String
    var fact: String
    var from: Double, to: Double           // the shared thermometer's sweep
}

private func niceUp(_ x: Double, _ step: Double) -> Double { (x / step).rounded(.up) * step }

/// One order from content tier `t` (difficulty `d` narrows the metal windows).
private func fOrder(tier t: Int, d: Double) -> FOrder {
    func m(_ k: String) -> FMat { fMats[k]! }
    switch t {
    case 0:
        if LudusDice.coin() {
            return FOrder(mat: fWater, start: .solid, startT: -12, goal: .state(.liquid), lo: 0, hi: 99, ruinBoilDry: true,
                          say: "Melt the ice into water — then let it sit!", done: "Ice → water!", icon: "💧", title: "MAKE IT LIQUID")
        }
        let c = m("chocolate")
        return FOrder(mat: c, start: .solid, startT: 14, goal: .state(.liquid), lo: 34, hi: 50,
                      ruinAbove: 52, ruinWhy: "Burnt! Chocolate scorches above about 50°C",
                      say: "Melt the chocolate, but keep it under 50°C!", done: "Melted chocolate! 😋", icon: "🫗", title: "MAKE IT LIQUID")
    case 1:
        switch LudusDice.below(d > 3.2 ? 5 : 3) {
        case 0: return FOrder(mat: fWater, start: .liquid, startT: 20, goal: .boiling, lo: 100, hi: 100, ruinBoilDry: true,
                              say: "Boil the water — but don't let it boil dry!", done: "Bubbling away! ♨️", icon: "♨️", title: "KEEP IT BOILING")
        case 1: return FOrder(mat: fWater, start: .liquid, startT: 18, goal: .state(.solid), lo: -30, hi: -1,
                              say: "Freeze the water into ice!", done: "Water → ice!", icon: "🧊", title: "MAKE IT SOLID")
        case 2: return FOrder(mat: m("wax"), start: .solid, startT: 20, goal: .state(.liquid), lo: 60, hi: 90,
                              ruinAbove: 95, ruinWhy: "Too hot! Candle makers keep wax under 90°C",
                              say: "Melt the candle wax — no hotter than 90°C!", done: "Melted wax!", icon: "🕯️", title: "MAKE IT LIQUID")
        case 3: return FOrder(mat: fWater, start: .gas, startT: 118, goal: .state(.liquid), lo: 1, hi: 99, ruinFrozen: true,
                              say: "Cool the steam back into water!", done: "Steam → water drops!", icon: "💧", title: "MAKE IT LIQUID")
        default:
            return FOrder(mat: fWater, start: .liquid, startT: 26, goal: .state(.liquid), lo: 0, hi: 12, ruinFrozen: true,
                          say: "Chill the drink with snow — cold, but don't freeze it!", done: "Ice-cold, like Nero liked it!",
                          icon: "🥤", title: "MAKE IT COLD")
        }
    case 2, 4:
        let k = t == 4 ? "rock" : ["tin", "lead", "silver", "gold", "iron"].dicePick()!
        let mat = m(k)
        let w = max(0.1, min(0.2, 0.2 - (d - 3.8) / 5.2 * 0.1))
        let step: Double = mat.span > 1000 ? 50 : 10
        // Rock: lava is about 1,000–1,250°C, so its window stops there.
        let ceil = k == "rock" ? 1250 : niceUp(mat.melt + w * mat.span, step)
        let what = k == "rock" ? "the rock into lava" : "the \(mat.name)"
        if LudusDice.coin() {
            return FOrder(mat: mat, start: .solid, startT: 20, goal: .state(.liquid), lo: mat.melt, hi: ceil,
                          ruinAbove: ceil + mat.span * 0.04,
                          ruinWhy: k == "rock" ? "Too hot — that's hotter than real lava!" : "Too hot! Overheated metal spoils the casting",
                          say: "Melt \(what) — no hotter than \(Int(ceil).formatted())°C!",
                          done: k == "rock" ? "Rock → lava! 🌋" : "Molten \(mat.name)!", icon: "🔥", title: "MAKE IT LIQUID")
        }
        let bar = k == "rock" ? "new rock (basalt)" : "\(aOrAn(mat.name)) \(mat.name) bar"
        return FOrder(mat: mat, start: .liquid, startT: mat.melt + mat.span * 0.2, goal: .state(.solid),
                      lo: mat.lo, hi: mat.melt - mat.span * 0.05, leak: 0.03,
                      say: k == "rock" ? "Cool the lava into rock — use the snow!" : "Cast the \(mat.name): cool it SOLID with snow!",
                      done: k == "rock" ? "Lava → new rock (basalt)!" : cap(bar) + "!",
                      icon: k == "rock" ? "🪨" : "🧱", title: "MAKE IT SOLID")
    default:
        return FOrder(mat: m("seawater"), start: .liquid, startT: 20, goal: .evaporate, lo: 40, hi: 99,
                      ruinAbove: 99.5, ruinWhy: "It's boiling — the brine spits! Evaporate it gently, below 100°C",
                      say: "Dry the sea water into salt — warm, but don't let it boil!", done: "Salt! 🧂",
                      icon: "🧂", title: "EVAPORATE IT")
    }
}

private func cap(_ s: String) -> String { s.prefix(1).uppercased() + s.dropFirst() }

/// Melting-point pairs for "which melts first?", easy (far apart) to hard (close).
/// Like with like only: kitchen things on a gentle fire (the sweep stays below 100°C, so no
/// water turns to steam and no chocolate is heated to absurd temperatures), metals on a forge fire.
private let fKitchen: Set<String> = ["water", "chocolate", "wax"]
private let fPairsEasy: [(String, String)] = [("water", "wax"), ("tin", "gold"), ("lead", "iron"), ("tin", "iron")]
private let fPairsHard: [(String, String)] = [("water", "chocolate"), ("chocolate", "wax"), ("tin", "lead"), ("lead", "silver"), ("silver", "gold"), ("gold", "iron")]

private func fPredict(d: Double) -> FPredict {
    let roll = LudusDice.unit()
    if d >= 6.5 && roll < 0.3 {
        // Sublimation: dry ice (gas) — or, as a check, ordinary ice (liquid).
        let dry = LudusDice.unit() < 0.7
        let mat = dry ? fMats["dryice"]! : fWater
        return FPredict(kind: .sublime, mats: [mat], labels: [dry ? "dry ice" : "ice"], answer: dry ? 1 : 0,
                        say: dry ? "Dry ice is frozen carbon dioxide. Warm it: does it turn into a LIQUID or a GAS?"
                                 : "Warm the ice: what does it turn into first — a LIQUID or a GAS?",
                        fact: dry ? mat.fact : "Ice melts into liquid water first — it only boils into steam at 100°C",
                        from: dry ? -95 : -20, to: dry ? 10 : 30)
    }
    let hard = LudusDice.unit() < max(0, min(0.8, (d - 4.6) / 3))
    let p = (hard ? fPairsHard : fPairsEasy).dicePick()!
    var mats = [fMats[p.0]!, fMats[p.1]!].diceShuffled()
    let freeze = d >= 6.5 && roll < 0.65
    if mats[0].melt == mats[1].melt { mats = [fWater, fMats["iron"]!] }
    let low = mats[0].melt < mats[1].melt ? 0 : 1
    let top = max(mats[0].melt, mats[1].melt)
    let bottom = min(mats[0].melt, mats[1].melt)
    let pad = max(15, (top - bottom) * 0.25)
    // Never sweep far below room temperature (and never anywhere near absolute zero).
    let cold = max(min(20, bottom - 15), bottom - pad)
    if freeze {
        let hi = 1 - low
        let nm = mats.map(\.name)
        return FPredict(kind: .freezeFirst, mats: mats, labels: nm, answer: hi,
                        say: "Both are melted. As they cool, which turns SOLID first — the \(nm[0]) or the \(nm[1])?",
                        fact: "The \(nm[hi]) turns solid at \(Int(mats[hi].melt))°C, the \(nm[low]) only at \(Int(mats[low].melt))°C — a higher melting point sets sooner",
                        from: top + pad, to: cold)
    }
    let nm = mats.map { $0.key == "water" ? "ice" : $0.name }
    return FPredict(kind: .meltFirst, mats: mats, labels: nm, answer: low,
                    say: "Both on one fire: which melts first — the \(nm[0]) or the \(nm[1])?",
                    fact: "The \(nm[low]) melts at \(Int(mats[low].melt))°C, the \(nm[1 - low]) at \(Int(mats[1 - low].melt))°C",
                    from: cold, to: top + pad)
}

// MARK: Heat physics (enthalpy, in thermometer degrees)

/// The heat a material holds, with plateaus at its melting / boiling points (latent heat).
private struct FHeat {
    let mat: FMat
    var L1: Double { mat.span * 0.22 }
    var L2: Double { mat.span * 0.28 }

    func h(forT t: Double, state: FState) -> Double {
        switch state {
        case .solid: return min(t, mat.melt)
        case .liquid: return max(mat.melt, min(t, mat.boil ?? .infinity)) + L1
        case .gas: return max(t, mat.boil ?? t) + L1 + L2
        }
    }
    /// Temperature, fraction melted (0…1) and fraction boiled (0…1) for heat `h`.
    func read(_ h: Double) -> (t: Double, melted: Double, boiled: Double) {
        if h < mat.melt { return (h, 0, 0) }
        if h < mat.melt + L1 { return (mat.melt, (h - mat.melt) / L1, 0) }
        guard let b = mat.boil else { return (h - L1, 1, 0) }
        if h < b + L1 { return (h - L1, 1, 0) }
        if h < b + L1 + L2 { return (b, 1, (h - b - L1) / L2) }
        return (h - L1 - L2, 1, 1)
    }
    func state(_ h: Double) -> FState? {
        let r = read(h)
        if r.boiled >= 1 { return .gas }
        if r.melted >= 1 && r.boiled <= 0 { return .liquid }
        if r.melted <= 0 { return .solid }
        return nil      // part-way through a change
    }
    var hMin: Double { mat.lo }
    var hMax: Double { mat.hi + L1 + (mat.boil == nil ? 0 : L2) }
}

/// Is the order's goal met at heat `h` (state + window)?
private func fGoalMet(_ o: FOrder, _ h: Double) -> Bool {
    let p = FHeat(mat: o.mat)
    let r = p.read(h)
    switch o.goal {
    case .boiling: return r.boiled > 0.02 && r.boiled < 0.98
    case .evaporate: return p.state(h) == .liquid && r.t >= o.lo && r.t <= o.hi
    case .state(let s): return p.state(h) == s && r.t >= o.lo - 0.01 && r.t <= o.hi + 0.01
    }
}

/// A comfortable heat inside the goal (the answer shown after a miss; the bot's aim).
private func fGoalHeat(_ o: FOrder) -> Double {
    let p = FHeat(mat: o.mat)
    switch o.goal {
    case .boiling: return (o.mat.boil ?? 100) + p.L1 + p.L2 * 0.35
    case .evaporate: return p.h(forT: 80, state: .liquid)
    case .state(let s):
        let mid = s == .solid ? max(o.lo, o.hi - o.mat.span * 0.08) : (o.lo + o.hi) / 2
        return p.h(forT: mid, state: s)
    }
}

/// Why the pot is spoiled at heat `h` (nil = fine).
private func fRuin(_ o: FOrder, _ h: Double) -> String? {
    let p = FHeat(mat: o.mat)
    let r = p.read(h)
    if let top = o.ruinAbove, r.t > top { return o.ruinWhy }
    if o.ruinBoilDry && r.boiled >= 1 { return o.goal == .boiling ? "It boiled dry!" : "It all boiled away!" }
    if o.ruinFrozen && p.state(h) == .solid { return "Oops — it froze solid!" }
    return nil
}

/// How long the pot must keep boiling: longer than it takes to boil dry with the bellows held
/// flat out, so holding BLOW alone always boils it dry first.
private func fBoilDwell(_ o: FOrder, pace: Double, dwell: Double) -> Double {
    let p = FHeat(mat: o.mat)
    let net = o.mat.span * 0.2 * pace - ((o.mat.boil ?? 100) - 20) * o.leak
    return max(dwell, p.L2 / max(1, net) * 1.3)
}

/// What a timed-out order says (each its own).
private func fTimeoutLine(_ o: FOrder) -> String {
    guard o.cooling else { return "The fire went out!" }
    switch o.goal {
    case .state(.solid):
        if o.mat.key == "water" { return "Too slow — the snow ran out before it froze!" }
        if o.mat.key == "rock" { return "Too slow — the lava's still glowing!" }
        return "Too slow — the \(o.mat.name) is still molten!"
    default:
        return o.start == .gas ? "Too slow — the steam drifted away!" : "Too slow — the drink got warm!"
    }
}

/// One step of the pot's heat (the same rule the game ticks and the self-check simulate).
private func fStep(_ o: FOrder, heat: Double, flame: Double, cooling: Double, pace: Double, dt: Double) -> Double {
    let p = FHeat(mat: o.mat)
    let span = o.mat.span
    let t = p.read(heat).t
    var dh = (span * 0.2 * flame - span * 0.28 * cooling) * pace
    dh -= (t - 20) * o.leak                          // heat leaks toward room temperature
    return max(p.hMin, min(p.hMax, heat + dh * dt))
}

#if DEBUG
/// Melting / boiling points match the reference; every order's window lies where its goal can be
/// met; holding ONE button the whole time never fills the ring (it either spoils the pot or ends
/// outside the window), while aiming for the goal and letting go does.
private func fgSelfCheck() -> String? {
    for (k, ref) in fReference {
        guard let m = fMats[k] else { return "missing \(k)" }
        if m.melt != ref.0 || m.boil != ref.1 { return "\(k): melting/boiling point" }
        if m.lo >= m.melt && k != "dryice" { return "\(k): range starts above melting" }
    }
    for d in stride(from: 1.0, through: 10.0, by: 0.5) {
        let pace = max(0.6, min(1, 0.6 + (d - 1) / 5 * 0.4))
        let lag = max(0.15, min(0.9, 0.15 + (d - 1) / 8 * 0.75))
        let dwell = max(1.4, min(2.6, 1.4 + (d - 1) / 8 * 1.2))
        for t in 0...5 {
            for _ in 0..<12 {
                let o = fOrder(tier: t, d: d)
                let p = FHeat(mat: o.mat)
                if o.say.contains("A iron") || o.done.hasPrefix("A i") || o.done.hasPrefix("A a") { return "article: \(o.done)" }
                if !fGoalMet(o, fGoalHeat(o)) { return "\(o.say): the answer heat misses the goal" }
                if fRuin(o, fGoalHeat(o)) != nil { return "\(o.say): the answer heat is spoiled" }
                // 0: hold BLOW the whole time · 1: hold COOL · 2: aim for the goal like the bot.
                for plan in 0...2 {
                    var h = p.h(forT: o.startT, state: o.start), flame = 0.0, cool = 0.0, ring = 0.0
                    var won = false
                    let goalH = fGoalHeat(o)
                    for _ in 0..<(30 * 45) {
                        let dt = 1.0 / 30
                        let fire = plan == 0 || (plan == 2 && h < goalH - o.mat.span * 0.02)
                        let snow = plan == 1 || (plan == 2 && h > goalH + o.mat.span * 0.02)
                        flame += ((fire ? 1 : 0) - flame) * min(1, dt / lag)
                        cool += ((snow ? 1 : 0) - cool) * min(1, dt / 0.15)
                        h = fStep(o, heat: h, flame: flame, cooling: cool, pace: pace, dt: dt)
                        if fRuin(o, h) != nil { break }
                        let handsOff = !fire && !snow && flame < 0.8 && cool < 0.8
                        if o.goal == .evaporate {
                            if fGoalMet(o, h) { ring += dt / 4 * max(0.3, (p.read(h).t - 25) / 60) }
                        } else if o.goal == .boiling {
                            if fGoalMet(o, h) && flame > 0.2 { ring += dt / fBoilDwell(o, pace: pace, dwell: dwell) }
                            else if !fGoalMet(o, h) { ring = max(0, ring - dt / (dwell * 1.5)) }
                        } else if fGoalMet(o, h) && handsOff {
                            ring += dt / dwell
                        } else if !fGoalMet(o, h) {
                            ring = max(0, ring - dt / (dwell * 1.5))
                        }
                        if ring >= 1 { won = true; break }
                    }
                    if plan < 2 && won { return "d\(d) \(o.say): holding \(plan == 0 ? "BLOW" : "COOL") wins" }
                    if plan == 2 && !won { return "d\(d) \(o.say): aiming for the goal doesn't win" }
                }
            }
        }
    }
    // Predictions: the answer really is the lower (melt) / higher (freeze) melting point.
    for (a, b) in fPairsEasy + fPairsHard where fKitchen.contains(a) != fKitchen.contains(b) { return "pair \(a)/\(b) mixes kitchen and metal" }
    for _ in 0..<300 {
        let q = fPredict(d: Double.random(in: 4.6...10))
        switch q.kind {
        case .meltFirst: if q.mats[q.answer].melt >= q.mats[1 - q.answer].melt { return "melt-first answer" }
        case .freezeFirst: if q.mats[q.answer].melt <= q.mats[1 - q.answer].melt { return "freeze-first answer" }
        case .sublime: if (q.mats[0].key == "dryice") != (q.answer == 1) { return "sublimation answer" }
        }
        if q.mats.count == 2 && abs(q.mats[0].melt - q.mats[1].melt) < 25 { return "pair too close" }
        if q.mats.contains(where: { $0.key == "water" }) && max(q.from, q.to) >= 100 { return "water would boil in a prediction" }
        if q.mats.contains(where: { fKitchen.contains($0.key) }) && max(q.from, q.to) > 100 { return "kitchen pot overheated" }
    }
    return nil
}
#endif

// MARK: Model

@MainActor
/// The pot's moment-to-moment physics, published 30 times a second while it moves. It lives on
/// its own object so only the views that draw it (the crucible, the thermometer, the ring, the
/// fuel, the buttons) re-render each tick — not the whole arcade shell.
private final class ForgeLive: ObservableObject {
    @Published var heat: Double = -10
    @Published var flame: Double = 0          // 0…1 — how hard the fire is burning
    @Published var cooling: Double = 0        // 0…1 — the snow bucket
    @Published var hold: Double = 0           // 0…1 — the "keep it there" ring
    @Published var evap: Double = 0           // 0…1 — sea water dried away
    @Published var fuel: Double? = nil        // seconds left (nil = no limit)
    @Published var letGoHint = false          // in the goal but a button is still held
    @Published var predT: Double = 0
}

/// Which button is held (changes only on a press or a release): the two big buttons watch this,
/// not the 30 Hz physics.
private final class ForgeButtons: ObservableObject {
    @Published var bellows = false            // finger on the bellows
    @Published var snow = false               // finger on the snow bucket
}

/// Writes only a real change (a @Published set always notifies, even with the same value).
private func fSet<T: Equatable>(_ v: inout T, _ n: T) { if v != n { v = n } }

private final class ForgeModel: ArcadeModel {
    enum Stage { case working, done, failed }
    let live = ForgeLive()
    let buttons = ForgeButtons()
    @Published var order = fOrder(tier: 0, d: 1)
    var heat: Double { get { live.heat } set { fSet(&live.heat, newValue) } }
    var flame: Double { get { live.flame } set { fSet(&live.flame, newValue < 0.002 ? 0 : newValue) } }
    var cooling: Double { get { live.cooling } set { fSet(&live.cooling, newValue < 0.002 ? 0 : newValue) } }
    var hold: Double { get { live.hold } set { fSet(&live.hold, newValue) } }
    var evap: Double { get { live.evap } set { fSet(&live.evap, newValue) } }
    @Published var stage: Stage = .working
    var fuel: Double? { get { live.fuel } set { fSet(&live.fuel, newValue) } }
    @Published var line: String?              // the cheer / the lesson
    @Published var roundID = 0
    @Published var cheers = 0
    @Published var oops = 0                   // a ruined pot: a puff of soot from the crucible
    @Published var steams = 0                 // snow on a hot pot: a puff of steam
    private(set) var sizzleAt = Date.distantPast
    var letGoHint: Bool { get { live.letGoHint } set { fSet(&live.letGoHint, newValue) } }
    // Prediction rounds
    @Published var predict: FPredict?
    @Published var picked: Int?
    var predT: Double { get { live.predT } set { fSet(&live.predT, newValue) } }

    var bellows: Bool { get { buttons.bellows } set { fSet(&buttons.bellows, newValue) } }
    var snow: Bool { get { buttons.snow } set { fSet(&buttons.snow, newValue) } }
    private var botGoal: Double?
    private var timer: Timer?
    private var last = Date()
    private let clock = VesRunClock()
    private var lastState: FState?
    private var dwell: Double = 1.4
    private var lag: Double = 0.15
    private var pace: Double = 0.6
    private var fuelLit = false               // the fuel burns only once the order has been said
    #if DEBUG
    private static let checked: Bool = {
        let bad = LudusDice.quietly { fgSelfCheck() }
        if ProcessInfo.processInfo.environment["LUDUS_SELFCHECK"] != nil { print("SELFCHECK forge: \(bad ?? "OK")") }
        if let bad { assertionFailure("Forge self-check: \(bad)") }
        return true
    }()
    #endif

    init() {
        super.init(key: GameID.forge.rawValue)
        #if DEBUG
        _ = ForgeModel.checked
        #endif
    }

    var physics: FHeat { FHeat(mat: order.mat) }

    /// 🔊: say the order again (the fuel keeps waiting if it hasn't started).
    func sayAgain() { LibraryVoice.say(predict?.say ?? order.say) }
    var reading: (t: Double, melted: Double, boiled: Double) { physics.read(heat) }
    /// How visible the window band on the thermometer is (1 → 0 between d 4 and 7).
    var bandAlpha: Double { ramp(1, 0, from: 4, to: 7) }
    /// From d≈6 the thermometer shows only neutral round-number ticks.
    var neutralTicks: Bool { d >= 6 }
    var showSnow: Bool { order.cooling || d >= 2.5 }
    var processGoal: Bool { order.goal == .evaporate }

    /// About 75 s a level for a child: ~14 s an experiment at I → 20 s by VI: 5, then 4 from V (70–80 s).
    override func perLevel(_ level: Int) -> Int { level <= 4 ? 5 : 4 }

    override func onBegin() {
        clock.reset()
        newOrder()
        last = Date(); stepAcc = 0
        timer?.invalidate()
        let t = Timer(timeInterval: 1.0 / 30, repeats: true) { [weak self] tm in
            guard let self else { tm.invalidate(); return }
            Task { @MainActor in self.tick() }
        }
        RunLoop.main.add(t, forMode: .common)
        timer = t
    }

    private func newOrder() {
        roundID += 1
        flame = 0; cooling = 0; hold = 0; evap = 0; line = nil; letGoHint = false
        stage = .working
        botGoal = nil
        picked = nil
        bellows = false; snow = false
        let t = tier([1, 2.3, 3.8, 4.6, 5.3, 6.5])
        if t == 3 || (t == 5 && LudusDice.coin()) {
            let q = fPredict(d: d)
            predict = q
            predT = q.from
            fuel = nil
            LibraryVoice.say(q.say)
            return
        }
        predict = nil
        var o = fOrder(tier: t, d: d)
        if o.say == order.say { o = fOrder(tier: t, d: d) }
        order = o
        heat = FHeat(mat: o.mat).h(forT: o.startT, state: o.start)
        lastState = o.start
        dwell = ramp(1.4, 2.6, to: 9)
        lag = ramp(0.15, 0.9, to: 9)
        pace = ramp(0.6, 1, to: 6)
        fuel = d < 3 ? nil : paced(ramp(45, 13, from: 3, to: 9.5))   // relaxed timing: more fuel
        fuelLit = false
        let id = roundID
        LibraryVoice.say(o.say) { [weak self] in
            guard let self, self.roundID == id else { return }
            self.fuelLit = true
        }
    }

    private func tick() {
        let now = Date()
        let dt = min(0.1, now.timeIntervalSince(last))
        last = now
        guard phase == .playing else {
            if phase == .over { timer?.invalidate(); timer = nil }
            return
        }
        if let q = predict {
            // The two pots heat (or cool) together once a guess is in.
            if picked != nil {
                let step = (q.to - q.from) / 3.4 * dt
                predT = q.to > q.from ? min(q.to, predT + step) : max(q.to, predT + step)
            }
            return
        }
        // Fixed 1/60 s steps (the clock's own frame time wobbles), so the pot follows the same curve
        // on every device: the thermometer reads the same at the same moment on both platforms.
        stepAcc += dt
        while stepAcc >= Self.stepDT {
            stepAcc -= Self.stepDT
            step(Self.stepDT, now: now)
        }
    }

    private static let stepDT = 1.0 / 60
    private var stepAcc = 0.0

    private func step(_ dt: Double, now: Date) {
        // The bot holds the buttons the way a finger would.
        if let g = botGoal, stage == .working {
            let band = physics.mat.span * 0.02
            bellows = heat < g - band
            snow = heat > g + band
        }
        // The fire and the snow follow the buttons with some lag (momentum).
        flame += ((bellows && stage == .working ? 1 : 0) - flame) * min(1, dt / max(0.05, lag))
        cooling += ((snow && stage == .working ? 1 : 0) - cooling) * min(1, dt / 0.15)
        guard stage == .working else { return }
        // Snow held on a hot pot keeps hissing (and steaming) while it's held.
        if snow && reading.t > 60 && now.timeIntervalSince(sizzleAt) > 0.7 { snowHits() }
        heat = fStep(order, heat: heat, flame: flame, cooling: cooling, pace: pace, dt: dt)
        if fuelLit, let f = fuel {
            fuel = max(0, f - dt)
            if fuel == 0 { fail(fTimeoutLine(order)); return }
        }
        // State bookkeeping.
        let s = physics.state(heat)
        if let s, s != lastState {
            lastState = s
            Sfx.play(s == .gas ? .whoosh : (s == .solid ? .thud : .pop))
            Haptics.tap(0.6)
        }
        if let why = fRuin(order, heat) { fail(why); return }
        let met = fGoalMet(order, heat)
        let handsOff = !bellows && !snow && flame < 0.8 && cooling < 0.8
        if order.goal == .evaporate {
            if met { evap = min(1, evap + dt / 4 * max(0.3, (reading.t - 25) / 60)) }
            hold = evap
            if evap >= 1 { succeed() }
            return
        }
        if order.goal == .boiling {
            // Boiling needs the fire: the ring fills while it bubbles with the fire lit.
            if met && flame > 0.2 {
                hold = min(1, hold + dt / fBoilDwell(order, pace: pace, dwell: dwell))
                if hold >= 1 { succeed() }
            } else if !met {
                hold = max(0, hold - dt / (dwell * 1.5))
            }
            letGoHint = false
            return
        }
        if met && (handsOff || processGoal) {
            hold = min(1, hold + dt / dwell)
            if hold >= 1 { succeed() }
        } else if !met {
            hold = max(0, hold - dt / (dwell * 1.5))
        }
        letGoHint = met && !handsOff && !processGoal && d < 4
    }

    private func succeed() {
        stage = .done
        #if DEBUG
        // LUDUS_PACE: the thermometer's reading as the pot stops (captures check both platforms match).
        if ArcadeModel.paceLog { let tag = "[Forge] \(stage == .done ? "done" : "fail") \(Int(reading.t.rounded()))°C"; print(tag); fflush(stdout); LudusFreeze.see(tag) }
        #endif
        bellows = false; snow = false; letGoHint = false
        line = order.done
        cheers += 1
        Sfx.play(.sparkle)
        hit()
        clock.after(1.0) { self.line = self.order.mat.fact }
        clock.after(2.8) { self.next() }
    }

    private func fail(_ why: String) {
        stage = .failed
        #if DEBUG
        // LUDUS_PACE: the thermometer's reading as the pot stops (captures check both platforms match).
        if ArcadeModel.paceLog { let tag = "[Forge] \(stage == .done ? "done" : "fail") \(Int(reading.t.rounded()))°C"; print(tag); fflush(stdout); LudusFreeze.see(tag) }
        #endif
        bellows = false; snow = false; letGoHint = false
        line = why
        oops += 1
        let lastHeart = miss(delay: 3.8)
        // Show the answer: bring the pot to the asked-for state, and say the fact.
        clock.after(1.1) {
            withAnimation(.easeInOut(duration: 1.0)) { self.heat = fGoalHeat(self.order) }
            self.line = self.order.mat.fact
        }
        if !lastHeart { clock.after(3.8) { self.next() } }
    }

    /// A prediction: tap a pot (or LIQUID / GAS); then watch.
    func pick(_ i: Int) {
        guard phase == .playing, let q = predict, picked == nil else { return }
        picked = i
        Sfx.play(.tick)
        let right = i == q.answer
        if right {
            cheers += 1
            line = "Watch…"
            hit()
        } else {
            oops += 1
            line = "Watch…"
            _ = miss(delay: 4.6)
        }
        clock.after(3.5) {
            self.line = q.fact
            if right { Sfx.play(.sparkle) }
        }
        clock.after(right ? 6.2 : 6.6) { self.next() }
    }

    private func next() {
        guard phase == .playing else { return }
        withAnimation(.easeInOut(duration: 0.3)) { newOrder() }
    }

    func press(_ which: String, _ down: Bool) {
        guard phase == .playing, stage == .working, predict == nil else { bellows = false; snow = false; return }
        if down { fuelLit = true }
        if which == "fire" {
            if down && !bellows { Sfx.play(.whoosh, volume: 0.5) }
            bellows = down
        } else {
            if down && !snow {
                if reading.t > 60 { snowHits() } else { Sfx.play(.splash, volume: 0.3) }
            }
            snow = down
        }
    }

    /// Snow meets hot metal: a sizzle and a puff of steam.
    private func snowHits() {
        sizzleAt = Date()
        Sfx.play(.sizzle, volume: 0.8)
        steams += 1
    }

    override func botAct(correct: Bool) {
        if let q = predict {
            if picked == nil { pick(correct ? q.answer : 1 - q.answer) }
            return
        }
        guard stage == .working, botGoal == nil else { return }
        if correct { botGoal = fGoalHeat(order) }
        else {
            // A wrong plan: hold the one button all the way.
            botGoal = order.cooling ? physics.hMin : physics.hMax
            fuel = min(fuel ?? 4, 4)
        }
    }
}

// MARK: Views

struct ForgeView: View {
    let onClose: () -> Void
    @StateObject private var model = ForgeModel()

    var body: some View {
        ArcadeShell(model: model,
                    spec: GameID.forge.spec ?? GameSpec(title: "Vulcan's Forge", mechanic: "", premise: "", game: .forge),
                    accent: Lu.tangerine, onClose: onClose,
                    backdrop: { ForgeCave(paused: model.phase != .playing) }) {
            ForgePlay(model: model)
        }
    }
}

private struct ForgePlay: View {
    @ObservedObject var model: ForgeModel

    var body: some View {
        GeometryReader { g in
            let W = g.size.width, H = g.size.height
            VStack(spacing: 10) {
                HUDSpace(50)
                orderCard
                if let q = model.predict {
                    PredictStage(model: model, live: model.live, q: q)
                        .frame(maxHeight: .infinity)
                    lineView
                    predictControls(q)
                        .padding(.bottom, max(8, H * 0.01))
                } else {
                    HStack(alignment: .center, spacing: 6) {
                        FLiveRead(live: model.live) {
                            ForgeThermometer(lo: model.order.mat.lo, hi: model.order.mat.hi, t: model.reading.t,
                                             marks: marks(model.order), band: band(model.order),
                                             bandAlpha: model.stage == .failed ? 1 : model.bandAlpha)
                        }
                        .frame(width: 78)
                        ZStack {
                            Crucible(model: model, live: model.live)
                            VesBurst(trigger: model.cheers, emojis: ["✨", "⭐️", "🔥", "💛"], radius: 120, size: 28)
                            // A ruined pot coughs soot; snow on a hot one steams.
                            // (From the pot's mouth, where the metal sits.)
                            GeometryReader { pg in
                                let mouth = CGPoint(x: pg.size.width / 2, y: pg.size.height * 0.33)
                                if model.oops > 0 && model.stage == .failed {
                                    FeelDust(color: Color(hex: 0x3a3330).opacity(0.9), count: 10, spread: 70, rise: 90, blob: 40, seed: model.oops)
                                        .id("soot\(model.oops)").position(mouth)
                                }
                                if model.steams > 0 && Date().timeIntervalSince(model.sizzleAt) < 0.8 {
                                    FeelDust(color: Color.white.opacity(0.75), count: 7, spread: 50, rise: 80, blob: 32, seed: model.steams + 99)
                                        .id("steam\(model.steams)").position(mouth)
                                }
                            }
                            .allowsHitTesting(false)
                        }
                        .frame(maxWidth: .infinity)
                    }
                    .frame(maxHeight: .infinity)
                    lineView
                    controls(width: W)
                        .padding(.bottom, max(8, H * 0.01))
                }
            }
            .padding(.horizontal, 14)
        }
    }

    /// The window band (°C) on the thermometer.
    private func band(_ o: FOrder) -> (Double, Double) {
        o.goal == .boiling ? (97, 103) : (o.lo, o.hi)
    }

    /// Thermometer ticks: the material's melting / boiling marks (until d≈6), then only neutral
    /// round numbers so the scale never prints the answer.
    private func marks(_ o: FOrder) -> [Double] {
        let m = o.mat
        var v: [Double] = []
        if !model.neutralTicks {
            v.append(m.melt)
            if let b = m.boil { v.append(b) }
        }
        let step = m.span > 1000 ? 500.0 : (m.span > 300 ? 100.0 : (m.span > 100 ? 50 : 20))
        var x = (m.lo / step).rounded(.up) * step
        while x <= m.hi {
            if v.allSatisfy({ abs($0 - x) > m.span * 0.11 }) { v.append(x) }
            x += step
        }
        return v
    }

    private var orderCard: some View {
        let o = model.order
        let q = model.predict
        return HStack(spacing: 12) {
            Text(q == nil ? o.icon : (q!.kind == .sublime ? "❓" : (q!.kind == .freezeFirst ? "🧊" : "🫕")))
                .font(.system(size: 36))
                .frame(width: 58, height: 58)
                .background(Circle().fill(Color(hex: 0x2a1410)))
                .overlay(FLiveRead(live: model.live) {
                    Circle().trim(from: 0, to: q == nil ? model.hold : 0)
                        .stroke(Color(hex: Lu.gold), style: StrokeStyle(lineWidth: 5, lineCap: .round))
                        .rotationEffect(.degrees(-90))
                })
            VStack(alignment: .leading, spacing: 2) {
                Text(q == nil ? o.title : "PREDICT!").font(luFont(13, .heavy)).tracking(1.5).foregroundStyle(Color(hex: Lu.gold))
                Text(q?.say ?? o.say).font(luSerif(q == nil ? 21 : 18, .black)).foregroundStyle(Color(hex: 0xfff1d6))
                    .lineLimit(3).minimumScaleFactor(0.7)
            }
            Spacer(minLength: 0)
            LibrarySpeakerButton(size: 38) { model.sayAgain() }
            FLiveRead(live: model.live) {
                if let f = model.fuel {
                    VStack(spacing: 0) {
                        Text(o.cooling ? "⏳" : "🪵").font(.system(size: 22))
                        Text("\(Int(f.rounded(.up)))").font(luFont(16)).monospacedDigit()
                            .foregroundStyle(Color(hex: f < 5 ? Lu.coral : 0xfff1d6))
                    }
                }
            }
        }
        .padding(.horizontal, 12).padding(.vertical, 8)
        .background(RoundedRectangle(cornerRadius: 18).fill(Color(hex: 0x1c0d0a).opacity(0.82))
            .overlay(RoundedRectangle(cornerRadius: 18).stroke(Color(hex: 0x9c5a2a), lineWidth: 2)))
        .id(model.roundID)
        .transition(.scale(scale: 0.9).combined(with: .opacity))
    }

    private var lineView: some View { FLiveRead(live: model.live) { lineBody } }

    @ViewBuilder private var lineBody: some View {
        let text = model.line ?? (model.letGoHint ? "Now let go — let it sit! ✋" : nil)
        ZStack {
            if let l = text {
                Text(l).font(luFont(17, .heavy))
                    .foregroundStyle(Color(hex: model.stage == .failed ? 0xffd27a : (model.line == nil ? 0xfff1d6 : Lu.mint)))
                    .multilineTextAlignment(.center).lineLimit(3).minimumScaleFactor(0.75)
                    .padding(.horizontal, 12).padding(.vertical, 6)
                    .background(Capsule().fill(Color.black.opacity(0.55)))
                    .transition(.scale(scale: 0.8).combined(with: .opacity))
                    .id(l)
            }
        }
        .frame(height: 60)
        .animation(.spring(response: 0.3, dampingFraction: 0.7), value: text)
    }

    private func controls(width: CGFloat) -> some View {
        FButtonsRead(buttons: model.buttons) { controlsBody }
    }

    private var controlsBody: some View {
        HStack(spacing: 14) {
            HoldButton(label: "BLOW", sub: "the bellows", art: AnyView(FLiveRead(live: model.live) { BellowsArt(squeeze: model.flame) }),
                       tint: 0xd8622a, active: model.bellows) { model.press("fire", $0) }
            if model.showSnow {
                HoldButton(label: "COOL", sub: "snow bucket", art: AnyView(Text("❄️").font(.system(size: 40))),
                           tint: 0x4f8fc9, active: model.snow) { model.press("snow", $0) }
                    .transition(.scale.combined(with: .opacity))
            }
        }
        .frame(height: 112)
        .animation(.spring(response: 0.35, dampingFraction: 0.7), value: model.showSnow)
    }

    /// Prediction answers: tap a pot (the pots themselves are buttons too), or LIQUID / GAS.
    private func predictControls(_ q: FPredict) -> some View {
        let opts: [(String, String)] = q.kind == .sublime ? [("💧", "LIQUID"), ("💨", "GAS")]
                                                          : q.labels.map { ("👆", $0.uppercased()) }
        return HStack(spacing: 14) {
            ForEach(Array(opts.enumerated()), id: \.offset) { i, o in
                let reveal = model.picked != nil
                let isAnswer = i == q.answer
                Button { model.pick(i) } label: {
                    VStack(spacing: 2) {
                        Text(o.0).font(.system(size: 34))
                        Text(o.1).font(luSerif(20, .black)).foregroundStyle(.white).lineLimit(1).minimumScaleFactor(0.7)
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .background(RoundedRectangle(cornerRadius: 22)
                        .fill(LinearGradient(colors: [luShade(0x8a5a2e, 10), luShade(0x8a5a2e, -50)], startPoint: .top, endPoint: .bottom))
                        .overlay(RoundedRectangle(cornerRadius: 22)
                            .stroke(Color(hex: reveal && isAnswer ? Lu.mint : (reveal && model.picked == i ? Lu.coral : 0xffffff)).opacity(reveal ? 1 : 0.35),
                                    style: answerStroke(reveal && !isAnswer && model.picked == i ? .wrong : nil,
                                                        width: reveal && (isAnswer || model.picked == i) ? 4 : 2))))
                    // Right / wrong as ✓ / ✗ too, not by the border's colour alone.
                    .answerMark(reveal && isAnswer ? .right : (reveal && model.picked == i ? .wrong : nil), size: 28)
                }
                .buttonStyle(.plain)
                .accessibilityLabel(o.1.capitalized)
                .disabled(model.picked != nil)
            }
        }
        .frame(height: 100)
    }
}

/// The buttons row: re-renders only when a button is pressed or let go.
private struct FButtonsRead<Content: View>: View {
    @ObservedObject var buttons: ForgeButtons
    @ViewBuilder let content: () -> Content
    var body: some View { content() }
}

/// A bit of the play screen that reads the pot's live physics: it alone re-renders on each tick.
private struct FLiveRead<Content: View>: View {
    @ObservedObject var live: ForgeLive
    @ViewBuilder let content: () -> Content
    var body: some View { content() }
}

/// A prediction: one shared fire under two small pots (or one pot of dry ice), a shared
/// thermometer sweeping from `from` to `to` once a guess is in.
private struct PredictStage: View {
    @ObservedObject var model: ForgeModel
    @ObservedObject var live: ForgeLive
    let q: FPredict

    var body: some View {
        TimelineView(.animation(minimumInterval: 1.0 / 30, paused: model.phase != .playing)) { tl in
            let time = tl.date.timeIntervalSinceReferenceDate
            let lo = min(q.from, q.to), hi = max(q.from, q.to)
            HStack(spacing: 6) {
                ForgeThermometer(lo: lo, hi: hi, t: model.predT, marks: neutral(lo, hi), band: nil, bandAlpha: 0)
                    .frame(width: 78)
                GeometryReader { g in
                    let W = g.size.width, H = g.size.height
                    let n = q.mats.count
                    let potW = min(W / CGFloat(n) * 0.82, 170)
                    let heating = q.kind != .freezeFirst
                    ZStack {
                        Flames(power: model.picked == nil ? 0.25 : (heating ? 0.9 : 0.05), time: time)
                            .frame(width: W * 0.9, height: 90)
                            .position(x: W / 2, y: H * 0.78)
                        ForEach(0..<n, id: \.self) { i in
                            let m = q.mats[i]
                            let melted = meltedFraction(m)
                            let x = n == 1 ? W / 2 : W * (i == 0 ? 0.27 : 0.73)
                            let reveal = model.picked != nil && model.predT == q.to
                            MiniPot(mat: m, melted: melted, sublime: q.kind == .sublime && m.key == "dryice", time: time,
                                    ring: reveal && q.kind != .sublime && i == q.answer)
                                .frame(width: potW, height: potW * 0.95)
                                .answerMark(reveal && q.kind != .sublime ? (i == q.answer ? .right : (model.picked == i ? .wrong : nil)) : nil,
                                            size: 30, inset: -4)
                                .position(x: x, y: H * 0.5)
                                .onTapGesture { if q.kind != .sublime { model.pick(i) } }
                                .accessibilityElement(children: .ignore)
                                .accessibilityLabel(q.kind == .sublime ? m.name : q.labels[i].capitalized)
                                .accessibilityAddTraits(q.kind == .sublime ? [] : .isButton)
                            if q.kind != .sublime {
                                Text(q.labels[i].capitalized).font(luFont(16, .heavy)).foregroundStyle(Color(hex: 0xfff1d6))
                                    .padding(.horizontal, 10).padding(.vertical, 3)
                                    .background(Capsule().fill(Color.black.opacity(0.5)))
                                    .position(x: x, y: H * 0.5 + potW * 0.6)
                            }
                        }
                        VesBurst(trigger: model.cheers, emojis: ["✨", "⭐️", "🔥", "💛"], radius: 120, size: 28)
                            .position(x: W / 2, y: H / 2)
                    }
                }
            }
        }
    }

    /// How melted a pot is at the sweep's temperature (a short melt once it passes the point).
    private func meltedFraction(_ m: FMat) -> Double {
        let width = abs(q.to - q.from) * 0.06
        let k = max(0, min(1, (model.predT - m.melt) / max(1, width)))
        return k
    }

    private func neutral(_ lo: Double, _ hi: Double) -> [Double] {
        let span = hi - lo
        let step = span > 1000 ? 500.0 : (span > 300 ? 100.0 : (span > 100 ? 50 : 20))
        var v: [Double] = []
        var x = (lo / step).rounded(.up) * step
        while x <= hi { v.append(x); x += step }
        return v
    }
}

/// A small crucible for predictions: a solid lump that shrinks into a pool as it melts (or, for
/// dry ice, into curling fog with no puddle at all).
private struct MiniPot: View {
    let mat: FMat
    let melted: Double
    let sublime: Bool
    let time: Double
    let ring: Bool
    var body: some View {
        GeometryReader { g in
            let W = g.size.width, H = g.size.height
            let rimY = H * 0.42
            ZStack {
                Ellipse().fill(Color(hex: 0x2a120a)).frame(width: W - 6, height: H * 0.2).position(x: W / 2, y: rimY)
                if !sublime && melted > 0.02 {
                    Ellipse().fill(LinearGradient(colors: [luShade(mat.liquidHex, 45), Color(hex: mat.liquidHex)], startPoint: .top, endPoint: .bottom))
                        .frame(width: (W - 14) * CGFloat(0.5 + 0.5 * melted), height: H * 0.16 * CGFloat(0.5 + 0.5 * melted))
                        .shadow(color: mat.glows ? Color.orange.opacity(0.7) : .clear, radius: 10)
                        .position(x: W / 2, y: rimY + 2)
                }
                if melted < 0.99 {
                    SolidLump(mat: mat, glow: 0)
                        .frame(width: W * 0.5, height: H * 0.45)
                        .scaleEffect(CGFloat(0.2 + 0.8 * (1 - melted)), anchor: .bottom)
                        .position(x: W / 2, y: rimY + 8 - H * 0.45 / 2)
                }
                if sublime && melted > 0.02 {
                    ForEach(0..<6, id: \.self) { i in
                        let k = (time * 0.45 + Double(i) / 6).truncatingRemainder(dividingBy: 1)
                        Circle().fill(Color.white.opacity(0.7 * (1 - k) * min(1, melted * 2)))
                            .frame(width: 24 + 40 * k, height: 24 + 40 * k)
                            .position(x: W / 2 + CGFloat(sin(time + Double(i) * 2)) * 20, y: rimY - CGFloat(k) * H * 0.4)
                    }
                }
                PotShape(rim: H * 0.1).fill(LinearGradient(colors: [Color(hex: 0xb8643a), Color(hex: 0x7a3a1c), Color(hex: 0x4e220e)], startPoint: .top, endPoint: .bottom))
                    .overlay(PotShape(rim: H * 0.1).stroke(Color(hex: 0x3a1808), lineWidth: 2))
                    .frame(width: W, height: H * 0.5)
                    .position(x: W / 2, y: rimY + H * 0.25)
                Ellipse().stroke(Color(hex: ring ? Lu.mint : 0xd27848), lineWidth: ring ? 7 : 5).frame(width: W + 4, height: H * 0.21)
                    .position(x: W / 2, y: rimY)
            }
        }
    }
}

/// A big press-and-hold button.
private struct HoldButton: View {
    let label: String
    let sub: String
    let art: AnyView
    let tint: UInt
    let active: Bool
    let onPress: (Bool) -> Void
    @State private var down = false

    var body: some View {
        VStack(spacing: 2) {
            art.frame(width: 64, height: 52)
            Text(label).font(luSerif(22, .black)).foregroundStyle(.white).lineLimit(1).minimumScaleFactor(0.7)
            Text(sub).font(luFont(13, .bold)).foregroundStyle(.white.opacity(0.85)).lineLimit(1).minimumScaleFactor(0.8)
        }
        .padding(.horizontal, 10)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(RoundedRectangle(cornerRadius: 22)
            .fill(LinearGradient(colors: [luShade(tint, active ? 30 : 10), luShade(tint, active ? -10 : -50)], startPoint: .top, endPoint: .bottom))
            .overlay(RoundedRectangle(cornerRadius: 22).stroke(Color.white.opacity(active ? 0.9 : 0.35), lineWidth: active ? 3 : 2)))
        .scaleEffect(down ? 0.95 : 1)
        .shadow(color: Color(hex: tint).opacity(active ? 0.8 : 0), radius: 16)
        .contentShape(Rectangle())
        .gesture(DragGesture(minimumDistance: 0)
            .onChanged { _ in if !down { down = true; Haptics.tap(0.5); onPress(true) } }
            .onEnded { _ in down = false; onPress(false) })
        .animation(.easeOut(duration: 0.1), value: down)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(label.capitalized) \(sub)")
        .accessibilityAddTraits(.isButton)
        .accessibilityHint("Double-tap and hold to keep it going; let go to stop")
    }
}

/// A leather bellows that squeezes as the fire is blown.
private struct BellowsArt: View {
    let squeeze: Double
    var body: some View {
        ZStack {
            Capsule().fill(Color(hex: 0x9a9aa2)).frame(width: 26, height: 8).offset(x: 26)
            Ellipse().fill(Color(hex: 0x8a4a22))
                .frame(width: 46, height: 46 - squeeze * 18)
            Ellipse().stroke(Color(hex: 0x4a220e), lineWidth: 2)
                .frame(width: 46, height: 46 - squeeze * 18)
            Capsule().fill(Color(hex: 0xc58b4e)).frame(width: 50, height: 7).offset(y: -(23 - squeeze * 9))
            Capsule().fill(Color(hex: 0xc58b4e)).frame(width: 50, height: 7).offset(y: 23 - squeeze * 9)
        }
    }
}

/// The thermometer: range ticks, the window band, the reading.
private struct ForgeThermometer: View {
    let lo: Double, hi: Double
    let t: Double
    let marks: [Double]
    let band: (Double, Double)?
    let bandAlpha: Double
    var body: some View {
        GeometryReader { g in
            let H = g.size.height
            let span = hi - lo
            let top: CGFloat = 14, bottom: CGFloat = 40
            let tubeH = max(40, H - top - bottom)
            let y: (Double) -> CGFloat = { v in top + tubeH * CGFloat(1 - (min(hi, max(lo, v)) - lo) / span) }
            ZStack(alignment: .topLeading) {
                if let b = band {
                    Rectangle().fill(Color(hex: 0x7be07f).opacity(0.45 * bandAlpha))
                        .frame(width: 34, height: max(3, y(b.0) - y(b.1)))
                        .position(x: 22, y: (y(b.0) + y(b.1)) / 2)
                }
                Capsule().fill(Color.white.opacity(0.9)).frame(width: 18, height: tubeH + 10).position(x: 22, y: top + tubeH / 2)
                Capsule().fill(Color(hex: 0xd8352a))
                    .frame(width: 9, height: max(6, y(lo) - y(max(lo, t)) + 6))
                    .position(x: 22, y: (y(max(lo, t)) + y(lo)) / 2 + 2)
                Circle().fill(Color(hex: 0xd8352a)).frame(width: 28, height: 28).position(x: 22, y: top + tubeH + 14)
                ForEach(marks, id: \.self) { v in
                    HStack(spacing: 2) {
                        Rectangle().fill(Color.white.opacity(0.8)).frame(width: 8, height: 2)
                        Text(v == v.rounded() ? "\(Int(v))°" : String(format: "%.1f°", v)).font(luFont(13, .heavy)).foregroundStyle(Color.white.opacity(0.85))
                            .fixedSize()
                    }
                    .position(x: 52, y: y(v))
                }
                Text("\(Int(t.rounded()))°C").font(luFont(15)).monospacedDigit().foregroundStyle(Color(hex: 0xfff1d6))
                    .lineLimit(1).minimumScaleFactor(0.75)
                    .frame(width: 74)
                    .position(x: 37, y: H - 6)
            }
        }
    }
}

/// The crucible on its fire, with the material inside in whatever state it's in.
private struct Crucible: View {
    @ObservedObject var model: ForgeModel
    @ObservedObject var live: ForgeLive

    var body: some View {
        TimelineView(.animation(minimumInterval: 1.0 / 30, paused: model.phase != .playing)) { tl in
            let time = tl.date.timeIntervalSinceReferenceDate
            GeometryReader { g in
                let W = g.size.width, H = g.size.height
                let potW = min(W * 0.84, 250), potH = potW * 0.6
                let rimY = H * 0.36
                let potBottom = rimY + potH
                let m = model.order.mat
                let r = model.reading
                let heatGlow = m.glows ? max(0, min(1, (r.t - m.lo - m.span * 0.35) / (m.span * 0.4))) : 0
                let liquid = r.melted * (1 - r.boiled) * (1 - 0.8 * model.evap)
                let liquidColor = blend(m.liquidHex, 0xff7a1a, heatGlow * 0.5)
                let flameH = 46 + 110 * model.flame
                ZStack {
                    Flames(power: model.flame, time: time)
                        .frame(width: potW * 0.95, height: flameH)
                        .position(x: W / 2, y: potBottom + 40 - flameH / 2)
                    HStack(spacing: 3) {
                        ForEach(0..<7, id: \.self) { i in
                            Ellipse().fill(Color(hex: i % 2 == 0 ? 0x5a4c46 : 0x463a35)).frame(width: potW / 7.4, height: 24)
                        }
                    }
                    .position(x: W / 2, y: potBottom + 46)
                    Ellipse().fill(Color(hex: 0x2a120a)).frame(width: potW - 6, height: 52).position(x: W / 2, y: rimY)
                    // salt left behind as the sea water dries
                    if model.evap > 0.15 {
                        ForEach(0..<9, id: \.self) { i in
                            Rectangle().fill(Color.white.opacity(min(1, model.evap * 1.4)))
                                .frame(width: 7, height: 7).rotationEffect(.degrees(45))
                                .position(x: W / 2 + CGFloat((i * 37) % 120 - 60), y: rimY + CGFloat((i * 13) % 14) - 4)
                        }
                    }
                    if liquid > 0.01 {
                        Ellipse().fill(LinearGradient(colors: [luShade(m.liquidHex, 45), liquidColor], startPoint: .top, endPoint: .bottom))
                            .overlay(Ellipse().stroke(Color.white.opacity(0.35), lineWidth: 2).padding(6))
                            .frame(width: (potW - 16) * CGFloat(0.6 + 0.4 * liquid), height: 42 * CGFloat(0.6 + 0.4 * liquid))
                            .overlay(bubbles(m: m, r: r, time: time, glow: heatGlow).offset(y: -6))
                            .shadow(color: heatGlow > 0.2 ? Color.orange.opacity(heatGlow) : .clear, radius: 14)
                            .position(x: W / 2, y: rimY + 2 + CGFloat(1 - liquid) * 8)
                    }
                    if r.melted < 0.99 {
                        SolidLump(mat: m, glow: heatGlow)
                            .frame(width: potW * 0.5, height: potH * 0.8)
                            .scaleEffect(CGFloat(0.25 + 0.75 * (1 - r.melted)), anchor: .bottom)
                            .position(x: W / 2, y: rimY + 14 - potH * 0.8 / 2)
                    }
                    if model.cooling > 0.05 {
                        Canvas { c, size in
                            for i in 0..<26 {
                                let x = Double((i * 53) % 100) / 100 * size.width
                                let y = (time * 160 + Double(i * 29)).truncatingRemainder(dividingBy: size.height)
                                c.fill(Path(ellipseIn: CGRect(x: x, y: y, width: 7, height: 7)), with: .color(.white.opacity(0.95 * model.cooling)))
                            }
                        }
                        .frame(width: potW, height: rimY)
                        .position(x: W / 2, y: rimY / 2)
                    }
                    PotShape(rim: 27).fill(LinearGradient(colors: [Color(hex: 0xb8643a), Color(hex: 0x7a3a1c), Color(hex: 0x4e220e)], startPoint: .top, endPoint: .bottom))
                        .overlay(PotShape(rim: 27).stroke(Color(hex: 0x3a1808), lineWidth: 2))
                        .overlay(Rectangle().fill(Color(hex: 0xe0a83e).opacity(0.75)).frame(width: potW * 0.86, height: 5).offset(y: -potH * 0.22))
                        .overlay(Rectangle().fill(Color(hex: 0xe0a83e).opacity(0.5)).frame(width: potW * 0.8, height: 2).offset(y: -potH * 0.12))
                        .frame(width: potW, height: potH)
                        .shadow(color: Color.orange.opacity(0.35 * model.flame), radius: 18, y: 10)
                        .position(x: W / 2, y: rimY + potH / 2)
                    Ellipse().stroke(Color(hex: 0xd27848), lineWidth: 7).frame(width: potW + 4, height: 54)
                        .position(x: W / 2, y: rimY)
                    Salamander(mood: model.stage == .done ? .cheer : (model.stage == .failed ? .worried : (model.flame > 0.6 ? .hot : .idle)),
                               time: time)
                        .frame(width: 96, height: 64)
                        .position(x: min(W - 50, W / 2 + potW * 0.42), y: potBottom + 92)
                    // steam (or the gentle vapour of evaporation)
                    if m.boil != nil {
                        let steam = max(r.boiled, r.t > 70 ? (r.t - 70) / 60 : 0, model.order.start == .gas && r.boiled > 0 ? 1 : 0,
                                        model.order.goal == .evaporate && r.t > 40 ? 0.35 : 0)
                        ForEach(0..<7, id: \.self) { i in
                            let k = (time * 0.5 + Double(i) / 7).truncatingRemainder(dividingBy: 1)
                            Circle().fill(Color.white.opacity(0.65 * (1 - k) * min(1, steam)))
                                .frame(width: 30 + 60 * k, height: 30 + 60 * k)
                                .position(x: W / 2 + CGFloat(sin(time * 1.3 + Double(i) * 2)) * 34, y: rimY - 14 - CGFloat(k) * rimY * 0.95)
                        }
                    }
                }
            }
        }
    }

    @ViewBuilder
    private func bubbles(m: FMat, r: (t: Double, melted: Double, boiled: Double), time: Double, glow: Double) -> some View {
        if (m.boil.map { r.t > $0 - 25 } ?? (glow > 0.6)) {
            HStack(spacing: 12) {
                ForEach(0..<5, id: \.self) { i in
                    Circle().stroke(Color.white.opacity(0.7), lineWidth: 2)
                        .frame(width: 6 + CGFloat((Int(time * 7) + i * 2) % 4) * 3)
                }
            }
        }
    }

    private func blend(_ a: UInt, _ b: UInt, _ t: Double) -> Color {
        func c(_ x: UInt, _ s: UInt) -> Double { Double((x >> s) & 0xff) / 255 }
        let k = max(0, min(1, t))
        return Color(red: c(a, 16) * (1 - k) + c(b, 16) * k, green: c(a, 8) * (1 - k) + c(b, 8) * k, blue: c(a, 0) * (1 - k) + c(b, 0) * k)
    }
}

/// What a solid looks like: an ice cube, a chocolate bar, a candle, an ingot, a lump of basalt,
/// smoking blocks of dry ice.
private struct SolidLump: View {
    let mat: FMat
    let glow: Double
    var body: some View {
        let base = Color(hex: mat.solidHex)
        ZStack {
            switch mat.key {
            case "water", "seawater":
                RoundedRectangle(cornerRadius: 12).fill(LinearGradient(colors: [.white, base, Color(hex: 0x8fd0f5)], startPoint: .topLeading, endPoint: .bottomTrailing))
                    .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color.white, lineWidth: 2))
                    .overlay(alignment: .topLeading) { Capsule().fill(.white.opacity(0.9)).frame(width: 30, height: 7).rotationEffect(.degrees(-30)).padding(10) }
                    .aspectRatio(1, contentMode: .fit)
            case "dryice":
                HStack(alignment: .bottom, spacing: 3) {
                    ForEach(0..<3, id: \.self) { i in
                        RoundedRectangle(cornerRadius: 5).fill(LinearGradient(colors: [.white, Color(hex: 0xdfe9f0)], startPoint: .top, endPoint: .bottom))
                            .overlay(RoundedRectangle(cornerRadius: 5).stroke(Color(hex: 0xb9c9d4), lineWidth: 1.5))
                            .frame(height: i == 1 ? 46 : 34)
                    }
                }
            case "chocolate":
                RoundedRectangle(cornerRadius: 6).fill(base)
                    .overlay(GridLines().stroke(Color(hex: 0x4a2612), lineWidth: 3))
                    .overlay(RoundedRectangle(cornerRadius: 6).stroke(Color(hex: 0x4a2612), lineWidth: 2))
                    .aspectRatio(0.8, contentMode: .fit)
            case "wax":
                ZStack(alignment: .top) {
                    RoundedRectangle(cornerRadius: 8).fill(base).frame(width: 46)
                        .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color(hex: 0xc9b98a), lineWidth: 2))
                    Capsule().fill(Color(hex: 0x3a2a1a)).frame(width: 3, height: 12).offset(y: -10)
                }
            case "rock":
                RockShape().fill(LinearGradient(colors: [luShade(mat.solidHex, 30), base], startPoint: .top, endPoint: .bottom))
                    .overlay(RockShape().stroke(Color(hex: 0x2a2626), lineWidth: 2))
                    .overlay(RockCracks().stroke(Color(hex: 0xff7a1a).opacity(glow), lineWidth: 3))
            default:   // metal ingot
                IngotShape().fill(LinearGradient(colors: [luShade(mat.solidHex, 50), base, luShade(mat.solidHex, -40)], startPoint: .top, endPoint: .bottom))
                    .overlay(IngotShape().stroke(luShade(mat.solidHex, -70), lineWidth: 2))
                    .overlay(IngotShape().fill(Color(hex: 0xff5a1a).opacity(glow * 0.6)))
                    .frame(maxHeight: 64)
                    .shadow(color: Color.orange.opacity(glow), radius: 12)
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottom)
    }
}

private struct GridLines: Shape {
    func path(in r: CGRect) -> Path {
        Path { p in
            for i in 1..<4 { let x = r.minX + r.width * CGFloat(i) / 4; p.move(to: CGPoint(x: x, y: r.minY)); p.addLine(to: CGPoint(x: x, y: r.maxY)) }
            p.move(to: CGPoint(x: r.minX, y: r.midY)); p.addLine(to: CGPoint(x: r.maxX, y: r.midY))
        }
    }
}

private struct IngotShape: Shape {
    func path(in r: CGRect) -> Path {
        Path { p in
            p.move(to: CGPoint(x: r.minX + r.width * 0.14, y: r.minY))
            p.addLine(to: CGPoint(x: r.maxX - r.width * 0.14, y: r.minY))
            p.addLine(to: CGPoint(x: r.maxX, y: r.maxY))
            p.addLine(to: CGPoint(x: r.minX, y: r.maxY))
            p.closeSubpath()
        }
    }
}

private struct RockShape: Shape {
    func path(in r: CGRect) -> Path {
        let pts: [(CGFloat, CGFloat)] = [(0.05, 1), (0, 0.6), (0.15, 0.25), (0.42, 0.05), (0.7, 0.12), (0.92, 0.35), (1, 0.75), (0.9, 1)]
        return Path { p in
            p.move(to: CGPoint(x: r.minX + r.width * pts[0].0, y: r.minY + r.height * pts[0].1))
            for q in pts.dropFirst() { p.addLine(to: CGPoint(x: r.minX + r.width * q.0, y: r.minY + r.height * q.1)) }
            p.closeSubpath()
        }
    }
}

private struct RockCracks: Shape {
    func path(in r: CGRect) -> Path {
        Path { p in
            p.move(to: CGPoint(x: r.minX + r.width * 0.3, y: r.minY + r.height * 0.3))
            p.addLine(to: CGPoint(x: r.minX + r.width * 0.45, y: r.minY + r.height * 0.6))
            p.addLine(to: CGPoint(x: r.minX + r.width * 0.4, y: r.minY + r.height * 0.9))
            p.move(to: CGPoint(x: r.minX + r.width * 0.45, y: r.minY + r.height * 0.6))
            p.addLine(to: CGPoint(x: r.minX + r.width * 0.75, y: r.minY + r.height * 0.55))
        }
    }
}

/// A round-bellied clay crucible (open at the top). Its top edge is the NEAR half of the rim
/// ellipse (`rim` = the ellipse's half-height), so the mouth and whatever is in it show whole.
private struct PotShape: Shape {
    var rim: CGFloat = 0
    func path(in r: CGRect) -> Path {
        Path { p in
            p.move(to: CGPoint(x: r.minX, y: r.minY))
            p.addQuadCurve(to: CGPoint(x: r.maxX, y: r.minY), control: CGPoint(x: r.midX, y: r.minY + rim * 2))
            p.addCurve(to: CGPoint(x: r.midX + r.width * 0.25, y: r.maxY),
                       control1: CGPoint(x: r.maxX + r.width * 0.02, y: r.minY + r.height * 0.6),
                       control2: CGPoint(x: r.maxX - r.width * 0.1, y: r.maxY))
            p.addLine(to: CGPoint(x: r.midX - r.width * 0.25, y: r.maxY))
            p.addCurve(to: CGPoint(x: r.minX, y: r.minY),
                       control1: CGPoint(x: r.minX + r.width * 0.1, y: r.maxY),
                       control2: CGPoint(x: r.minX - r.width * 0.02, y: r.minY + r.height * 0.6))
            p.closeSubpath()
        }
    }
}

/// Sal: a black-and-yellow fire salamander (the Romans thought salamanders could live in fire).
private struct Salamander: View {
    enum Mood { case idle, hot, cheer, worried }
    let mood: Mood
    let time: Double
    var body: some View {
        let hop = mood == .cheer ? abs(sin(time * 9)) * 12 : 0
        let blink = mood == .idle && (time.truncatingRemainder(dividingBy: 3.2)) < 0.12
        ZStack {
            // tail
            Path { p in
                p.move(to: CGPoint(x: 30, y: 40))
                p.addQuadCurve(to: CGPoint(x: 2, y: 30 + sin(time * 3) * 6), control: CGPoint(x: 8, y: 52))
            }
            .stroke(Color(hex: 0x1c1a1a), style: StrokeStyle(lineWidth: 9, lineCap: .round))
            // legs
            ForEach([28.0, 58.0], id: \.self) { x in
                Capsule().fill(Color(hex: 0x1c1a1a)).frame(width: 7, height: 14).position(x: x, y: 52)
                Capsule().fill(Color(hex: 0x1c1a1a)).frame(width: 7, height: 14).position(x: x + 8, y: 52)
            }
            // body
            Ellipse().fill(Color(hex: 0x1c1a1a)).frame(width: 56, height: 26).position(x: 46, y: 40)
            ForEach(0..<4, id: \.self) { i in
                Ellipse().fill(Color(hex: 0xf5c518)).frame(width: 10, height: 7)
                    .position(x: 30 + CGFloat(i) * 11, y: i % 2 == 0 ? 34 : 44)
            }
            // head
            Ellipse().fill(Color(hex: 0x1c1a1a)).frame(width: 34, height: 28).position(x: 78, y: 32)
            Ellipse().fill(Color(hex: 0xf5c518)).frame(width: 10, height: 8).position(x: 72, y: 22)
            // eyes
            ForEach([72.0, 86.0], id: \.self) { x in
                ZStack {
                    Circle().fill(.white).frame(width: mood == .worried ? 13 : 11)
                    if !blink { Circle().fill(.black).frame(width: 5).offset(x: 1, y: mood == .worried ? -1 : 1) }
                }
                .frame(width: 12, height: blink ? 2 : 12).clipped()
                .position(x: x, y: 26)
            }
            // mouth
            Group {
                switch mood {
                case .cheer:
                    Ellipse().fill(Color(hex: 0xe05a5a)).frame(width: 12, height: 8)
                case .worried:
                    Capsule().fill(Color(hex: 0xe05a5a)).frame(width: 8, height: 4)
                case .hot:
                    Capsule().fill(Color(hex: 0xe05a5a)).frame(width: 10, height: 6).overlay(Capsule().fill(Color(hex: 0xff8a8a)).frame(width: 4, height: 6).offset(y: 3))
                case .idle:
                    Capsule().fill(Color(hex: 0xe05a5a)).frame(width: 12, height: 3)
                }
            }
            .position(x: 82, y: 39)
            if mood == .cheer { Text("✨").font(.system(size: 16)).position(x: 92, y: 6) }
            if mood == .worried { Text("💦").font(.system(size: 14)).position(x: 96, y: 12) }
        }
        .frame(width: 96, height: 64)
        .offset(y: -hop)
    }
}

/// Flickering flames; `power` 0…1 (a few embers at 0).
private struct Flames: View {
    let power: Double
    let time: Double
    var body: some View {
        Canvas { c, size in
            let n = 7
            for i in 0..<n {
                let fx = (Double(i) + 0.5) / Double(n)
                let flick = 0.75 + 0.25 * sin(time * (9 + Double(i)) + Double(i) * 1.7)
                let h = size.height * (0.25 + 0.75 * power) * flick * (1 - abs(fx - 0.5) * 0.9)
                let w = size.width / Double(n) * 1.5
                let x = size.width * fx
                let base = size.height
                var p = Path()
                p.move(to: CGPoint(x: x - w / 2, y: base))
                p.addQuadCurve(to: CGPoint(x: x + sin(time * 5 + Double(i)) * 4, y: base - h), control: CGPoint(x: x - w * 0.55, y: base - h * 0.5))
                p.addQuadCurve(to: CGPoint(x: x + w / 2, y: base), control: CGPoint(x: x + w * 0.55, y: base - h * 0.5))
                c.fill(p, with: .linearGradient(Gradient(colors: [Color(hex: 0xffe27a), Color(hex: 0xff8a1e), Color(hex: 0xd8341a).opacity(0.7)]),
                                                startPoint: CGPoint(x: x, y: base), endPoint: CGPoint(x: x, y: base - h)))
            }
            // embers
            for i in 0..<5 {
                let x = size.width * (0.15 + 0.7 * Double(i) / 4)
                c.fill(Path(ellipseIn: CGRect(x: x - 9, y: size.height - 10, width: 18, height: 10)),
                       with: .color(Color(hex: 0xff5a1a).opacity(0.6 + 0.3 * sin(time * 3 + Double(i)))))
            }
        }
    }
}

/// Vulcan's forge, deep in the volcano: dark basalt walls, glowing magma cracks, drifting embers.
private struct ForgeCave: View {
    var paused = false
    private static let ember = AmbientArt(CGSize(width: 4, height: 4)) { c, size in
        c.fill(Path(ellipseIn: CGRect(origin: .zero, size: size)), with: .color(Color(hex: 0xffa040)))
    }
    var body: some View {
        GeometryReader { g in
            let W = g.size.width, H = g.size.height
            ZStack {
                LinearGradient(colors: [Color(hex: 0x1a0e0c), Color(hex: 0x2e1712), Color(hex: 0x40160c)], startPoint: .top, endPoint: .bottom)
                // cave wall slabs
                ForEach(0..<7, id: \.self) { i in
                    let fx = CGFloat(i) / 6
                    RockShape().fill(Color(hex: i % 2 == 0 ? 0x2a1915 : 0x231410))
                        .frame(width: W * 0.42, height: H * 0.22)
                        .position(x: W * fx, y: H * (i % 2 == 0 ? 0.08 : 0.16))
                }
                // magma river at the bottom
                RadialGradient(colors: [Color(hex: 0xff7a1a).opacity(0.75), .clear], center: .bottom, startRadius: 0, endRadius: H * 0.4)
                Path { p in
                    p.move(to: CGPoint(x: 0, y: H * 0.93))
                    p.addCurve(to: CGPoint(x: W, y: H * 0.9), control1: CGPoint(x: W * 0.3, y: H * 0.87), control2: CGPoint(x: W * 0.7, y: H * 0.97))
                    p.addLine(to: CGPoint(x: W, y: H)); p.addLine(to: CGPoint(x: 0, y: H)); p.closeSubpath()
                }
                .fill(LinearGradient(colors: [Color(hex: 0xffb347), Color(hex: 0xe8481a)], startPoint: .top, endPoint: .bottom))
                // glowing cracks up the walls
                Path { p in
                    p.move(to: CGPoint(x: W * 0.06, y: H * 0.9)); p.addLine(to: CGPoint(x: W * 0.1, y: H * 0.7)); p.addLine(to: CGPoint(x: W * 0.04, y: H * 0.52))
                    p.move(to: CGPoint(x: W * 0.95, y: H * 0.88)); p.addLine(to: CGPoint(x: W * 0.9, y: H * 0.66)); p.addLine(to: CGPoint(x: W * 0.97, y: H * 0.45))
                }
                .stroke(Color(hex: 0xff6a1a).opacity(0.7), style: StrokeStyle(lineWidth: 3, lineCap: .round))
                .shadow(color: .orange, radius: 6)
                // embers drifting up (Core Animation sprites: no per-frame work)
                AmbientLayer(fps: 20, paused: paused) { size in
                    (0..<18).map { i in
                        let sp = 0.05 + Double(i % 4) * 0.015, k0 = Double(i) * 0.137
                        func k(_ t: Double) -> Double { (t * sp + k0).truncatingRemainder(dividingBy: 1) }
                        let w = Double(size.width), h = Double(size.height)
                        return AmbientSprite(art: Self.ember, center: CGPoint(x: Double((i * 67) % 100) / 100 * w + 2, y: 0), tracks: [
                            AmbientTrack(keyPath: "position.y", period: 1 / sp) { t in h * (1 - k(t)) + 2 },
                            AmbientTrack(keyPath: "opacity", period: 1 / sp) { t in 0.8 * (1 - k(t)) },
                            AmbientTrack(keyPath: "transform.translation.x", period: 2 * .pi / 0.7) { t in sin(t * 0.7 + Double(i)) * 0.02 * w },
                        ])
                    }
                }
                // anvil silhouette
                AnvilShape().fill(Color(hex: 0x120908)).frame(width: 90, height: 50).position(x: W * 0.86, y: H * 0.86)
            }
        }
    }
}

private struct AnvilShape: Shape {
    func path(in r: CGRect) -> Path {
        Path { p in
            p.move(to: CGPoint(x: r.minX, y: r.minY))
            p.addLine(to: CGPoint(x: r.maxX, y: r.minY))
            p.addLine(to: CGPoint(x: r.maxX - r.width * 0.1, y: r.minY + r.height * 0.3))
            p.addLine(to: CGPoint(x: r.midX + r.width * 0.12, y: r.minY + r.height * 0.4))
            p.addLine(to: CGPoint(x: r.midX + r.width * 0.25, y: r.maxY))
            p.addLine(to: CGPoint(x: r.midX - r.width * 0.25, y: r.maxY))
            p.addLine(to: CGPoint(x: r.midX - r.width * 0.12, y: r.minY + r.height * 0.4))
            p.addLine(to: CGPoint(x: r.minX + r.width * 0.2, y: r.minY + r.height * 0.3))
            p.closeSubpath()
        }
    }
}
