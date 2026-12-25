import SwiftUI

// MARK: - Ursa's Measuring Cups (Market · Life skills) — measuring and recipes
//
// Ursa the baker bear reads out her recipe one step at a time. Tap a cup from her nested set
// (1, ½, ⅓, ¼ — later the tablespoon and teaspoon) to scoop it into the bowl; the bowl shows each
// scoop as its own coloured layer and the sum underneath ("1 + ¼ = 1¼ cups"). Fill every step and
// the bowl goes into the dome oven — out comes the muffins/bread/cake, and Ursa is delighted.
// Liquids (a minority of steps, from d≈3) are poured into a glass jug instead: hold to pour, then
// nudge up or down and press Done — judged by the READING, with a forgiving band, never by speed.
//
// Difficulty (continuous, `d`), as content kinds that fade in (`tier`):
//   1   whole cups (1–3), the 1 cup and ½ cup, cups pictured on the recipe, spoken
//   1.8 halves (½, 1½, 2½)
//   2.8 quarters (¼, ¾, 1¼, 1¾…) with the ¼ cup
//   3.8 "Only the ½ cup is clean — how many scoops make 1½ cups?" (pick a number, then watch)
//   4.6 the whole nest: thirds next to quarters (⅓ vs ¼ — pick the right one)
//   5.6 scaling as scoops: "¾ cup — double it!" (target hidden; press Done)
//   6.6 fewest scoops: a scoop budget (⅔ = ⅓ + ⅓, not ½ + …)
//   7.6 spoons: "the cups are in the wash — ⅓ cup with spoons" (5 Tbsp + 1 tsp); spoon facts
// Jug: quarters → thirds (d≥5) → the labels fade (d≥6.5) → scaled liquids (d≥7).
// No clock anywhere: measuring is a care skill, not a speed one.
//
// Amounts are kept in TEASPOONS (1 cup = 16 Tbsp = 48 tsp), so ¼ (12), ⅓ (16), ½ (24), the
// tablespoon (3) and the teaspoon (1) all share one ruler.

private let bkCup = 48

/// One of Ursa's measures. Raw value = teaspoons.
enum BKTool: Int, CaseIterable {
    case cup = 48, half = 24, third = 16, quarter = 12, tbsp = 3, tsp = 1
    var tsp: Int { rawValue }
    var isSpoon: Bool { self == .tbsp || self == .tsp }
    /// What's printed on the cup.
    var glyph: String {
        switch self {
        case .cup: return "1"
        case .half: return "½"
        case .third: return "⅓"
        case .quarter: return "¼"
        case .tbsp: return "Tbsp"
        case .tsp: return "tsp"
        }
    }
    var name: String {
        switch self {
        case .cup: return "1 cup"
        case .half: return "½ cup"
        case .third: return "⅓ cup"
        case .quarter: return "¼ cup"
        case .tbsp: return "tablespoon"
        case .tsp: return "teaspoon"
        }
    }
    var spoken: String {
        switch self {
        case .cup: return "the one-cup measure"
        case .half: return "the half-cup measure"
        case .third: return "the one-third cup"
        case .quarter: return "the one-quarter cup"
        case .tbsp: return "the tablespoon"
        case .tsp: return "the teaspoon"
        }
    }
    /// Colour of the plastic (spoons are steel). Thirds violet, quarters teal — easy to tell apart.
    var color: UInt {
        switch self {
        case .cup: return 0xd9473a
        case .half: return 0xe8973a
        case .third: return 0x8e5ad1
        case .quarter: return 0x2f9e8f
        case .tbsp, .tsp: return 0xaeb6bf
        }
    }
    /// Drawn size: cups by √volume so ⅓ is visibly bigger than ¼; spoons just small.
    var drawSize: CGFloat {
        switch self {
        case .cup: return 62
        case .half: return 50
        case .third: return 43
        case .quarter: return 37
        case .tbsp: return 50
        case .tsp: return 38
        }
    }
}

private let bkFracGlyph: [Int: String] = [0: "", 6: "⅛", 12: "¼", 16: "⅓", 24: "½", 32: "⅔", 36: "¾"]
private let bkFracSaid: [Int: String] = [6: "an eighth", 12: "a quarter", 16: "a third", 24: "a half", 32: "two thirds", 36: "three quarters"]
private let bkNumSaid = ["zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
                         "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen"]

/// True when `t` teaspoons is an everyday cup amount (whole cups + ¼ ⅓ ½ ⅔ ¾, or ⅛ cup).
func bkIsCupAmount(_ t: Int) -> Bool { t > 0 && bkFracGlyph[t % bkCup] != nil && (t % bkCup != 6 || t == 6) }

/// "¾ cup", "1¼ cups", "2 cups", "⅓ cup" — or, for a spoon amount, "5 Tbsp + 1 tsp".
func bkAmt(_ t: Int) -> String {
    guard bkIsCupAmount(t) else { return bkSpoons(t) }
    let w = t / bkCup, f = bkFracGlyph[t % bkCup] ?? "?"
    return (w == 0 ? f : "\(w)\(f)") + (t <= bkCup ? " cup" : " cups")
}

/// A spoon amount, written: "5 Tbsp + 1 tsp", "4 Tbsp", "1 tsp".
func bkSpoons(_ t: Int) -> String {
    let tb = t / 3, ts = t % 3
    var parts: [String] = []
    if tb > 0 { parts.append("\(tb) Tbsp") }
    if ts > 0 || tb == 0 { parts.append("\(ts) tsp") }
    return parts.joined(separator: " + ")
}

private func bkWord(_ n: Int) -> String { n < bkNumSaid.count ? bkNumSaid[n] : "\(n)" }

/// How an amount is SAID — the voice stumbles over "¾" and "1½", so speech never gets glyphs.
func bkSay(_ t: Int) -> String {
    guard bkIsCupAmount(t) else {
        let tb = t / 3, ts = t % 3
        var parts: [String] = []
        if tb > 0 { parts.append(tb == 1 ? "one tablespoon" : "\(bkWord(tb)) tablespoons") }
        if ts > 0 || tb == 0 { parts.append(ts == 1 ? "one teaspoon" : "\(bkWord(ts)) teaspoons") }
        return parts.joined(separator: " and ")
    }
    let w = t / bkCup, r = t % bkCup
    if r == 0 { return w == 1 ? "one cup" : "\(bkWord(w)) cups" }
    let part = bkFracSaid[r] ?? ""
    if w == 0 { return r == 24 ? "half a cup" : part + " of a cup" }
    return "\(bkWord(w)) and \(part) cups"
}

/// Scoops as a sum: "1 + ¼ + ¼"; spoons grouped ("¼ cup + 4 Tbsp").
private func bkEquation(_ s: [BKTool]) -> String {
    let cups = s.filter { !$0.isSpoon }.sorted { $0.tsp > $1.tsp }
    let spoons = s.filter(\.isSpoon).reduce(0) { $0 + $1.tsp }
    if spoons == 0 { return cups.map(\.glyph).joined(separator: " + ") }
    if cups.isEmpty { return bkSpoons(spoons) }
    return (cups.map(\.name) + [bkSpoons(spoons)]).joined(separator: " + ")
}

/// The fewest scoops that make exactly `t` from `tools` (largest first), or nil if none can.
func bkSolve(_ t: Int, _ tools: [BKTool]) -> [BKTool]? {
    guard t > 0, !tools.isEmpty else { return nil }
    var best = [Int](repeating: Int.max, count: t + 1), via = [BKTool?](repeating: nil, count: t + 1)
    best[0] = 0
    for a in 1...t {
        for tool in tools where tool.tsp <= a && best[a - tool.tsp] != Int.max && best[a - tool.tsp] + 1 < best[a] {
            best[a] = best[a - tool.tsp] + 1; via[a] = tool
        }
    }
    guard best[t] != Int.max else { return nil }
    var out: [BKTool] = [], a = t
    while a > 0, let tool = via[a] { out.append(tool); a -= tool.tsp }
    return out.sorted { $0.tsp > $1.tsp }
}

// MARK: - Ingredients and recipes

struct BKIngredient {
    let name: String, color: UInt, liquid: Bool
    var speck: UInt? = nil          // dots drawn on a dry ingredient (oats, chips…)
    var holder = "sack"             // liquids: bottle / jar
    var spoonOnly = false           // a spice: measured by the spoon, never by the cup
}
private let bkIngs: [BKIngredient] = [
    .init(name: "flour", color: 0xf1e2bd, liquid: false, speck: 0xd2bb8a),                 // 0
    .init(name: "sugar", color: 0xfdfaf2, liquid: false, speck: 0xe6e0f0),                 // 1
    .init(name: "brown sugar", color: 0xb9793a, liquid: false, speck: 0x8f5524),           // 2
    .init(name: "oats", color: 0xd9b877, liquid: false, speck: 0xa8834a),                  // 3
    .init(name: "cocoa", color: 0x8a5232, liquid: false, speck: 0x5e3119),                 // 4
    .init(name: "blueberries", color: 0x5566c4, liquid: false, speck: 0x2f3a86),           // 5
    .init(name: "chocolate chips", color: 0x5b3520, liquid: false, speck: 0x8a5a3a),       // 6
    .init(name: "cornmeal", color: 0xf0c03a, liquid: false, speck: 0xd09a1c),              // 7
    .init(name: "cinnamon", color: 0xb5652e, liquid: false, speck: 0x8a4318, spoonOnly: true), // 8
    .init(name: "milk", color: 0xfbfbf6, liquid: true, holder: "bottle"),                  // 9
    .init(name: "water", color: 0x6cc0f0, liquid: true, holder: "bottle"),                 // 10
    .init(name: "honey", color: 0xeea024, liquid: true, holder: "jar"),                    // 11
    .init(name: "olive oil", color: 0xd3bd3c, liquid: true, holder: "bottle"),             // 12
]

struct BKRecipe {
    let name: String, emoji: String, dry: [Int], wet: [Int]
}
private let bkRecipes: [BKRecipe] = [
    .init(name: "Blueberry Muffins", emoji: "🧁", dry: [0, 1, 5], wet: [9]),
    .init(name: "Oat Cookies", emoji: "🍪", dry: [3, 2, 6, 0], wet: [12]),
    .init(name: "Honey Bread", emoji: "🍞", dry: [0, 3], wet: [11, 10]),
    .init(name: "Cocoa Cake", emoji: "🎂", dry: [0, 4, 1], wet: [9, 12]),
    .init(name: "Pancakes", emoji: "🥞", dry: [0, 1, 5], wet: [9]),
    .init(name: "Corn Muffins", emoji: "🧁", dry: [7, 0, 1], wet: [9, 11]),
    .init(name: "Spice Cake", emoji: "🍰", dry: [0, 2, 8], wet: [9]),
    .init(name: "Berry Pie", emoji: "🥧", dry: [0, 1, 5], wet: [10]),
]

// MARK: - Tasks

struct BKTask {
    enum Kind { case scoop, choice, jug }
    enum Mode { case auto, done }       // scoop: check itself on the exact amount / wait for Done
    var kind: Kind = .scoop
    var ing: Int
    var target: Int                     // teaspoons
    var tools: [BKTool] = []            // cups on the rack (scoop)
    var mode: Mode = .auto
    var budget: Int? = nil              // fewest-scoops rounds
    var picture = false                 // cups pictured on the recipe card
    var choiceTool: BKTool = .cup       // choice: the one cup you have
    var choices: [Int] = []
    var capacity = 96, grid = 12        // jug
    var labels = true
    var hidden = false                  // the amount must be worked out (scaled)
    var scale: [Int]? = nil             // [base, num, den] for a scaled step
    var line = "", say = "", why = ""
    var answer: Int { kind == .choice ? target / choiceTool.tsp : target }
    var solution: [BKTool] {
        switch kind {
        case .scoop: return bkSolve(target, tools) ?? []
        case .choice: return Array(repeating: choiceTool, count: max(0, answer))
        case .jug: return []
        }
    }
}

private let bkScaleWords: [String: (String, String, String)] = [      // "num/den": written, said, factor
    "2/1": ("Double it!", "Double it!", "2 ×"), "3/1": ("Triple it!", "Triple it!", "3 ×"),
    "1/2": ("Make half!", "Make half!", "½ of"), "3/2": ("Make 1½ batches!", "Make one and a half batches!", "1½ ×"),
]

@MainActor
private func bkTask(_ m: ArcadeModel, recipe: BKRecipe, used: Set<Int>) -> BKTask {
    func pick(_ pool: [Int]) -> Int { pool.filter { !used.contains($0) }.dicePick() ?? pool.dicePick()! }
    // A liquid step now and then (never in Gradus I): poured in the jug, read on its marks.
    // DEBUG LUDUS_BK_JUG=1: every step of a recipe with a liquid is a jug step (captures).
    var forceJug = false
    #if DEBUG
    forceJug = ProcessInfo.processInfo.environment["LUDUS_BK_JUG"] != nil
    #endif
    if !recipe.wet.isEmpty, LudusDice.unit() < m.ramp(0, 0.28, from: 3, to: 4.5) || forceJug {
        return bkJug(m, ing: pick(recipe.wet))
    }
    let kind = m.tier([1, 1.8, 2.8, 3.8, 4.6, 5.6, 6.6, 7.6])
    let spoonScoop = LudusDice.coin()          // top tier: measure with spoons, or a spoon-facts question
    // Spices only ever go in by the spoon (the spoon-facts question); never a cup of cinnamon.
    let ing = kind == 7 && !spoonScoop ? pick(recipe.dry) : pick(recipe.dry.filter { !bkIngs[$0].spoonOnly })
    let nm = bkIngs[ing].name
    let nest: [BKTool] = [.cup, .half, .third, .quarter]
    func plain(_ t: Int, _ tools: [BKTool], picture: Bool = false) -> BKTask {
        let sol = bkSolve(t, tools) ?? []
        return BKTask(ing: ing, target: t, tools: tools, picture: picture,
                      line: "\(bkAmt(t)) of \(nm)", say: "\(bkSay(t)) of \(nm), please!",
                      why: sol.count == 1 ? "\(bkAmt(t)): just one scoop of the \(sol[0].name)." : "\(bkAmt(t)) = \(bkEquation(sol))")
    }
    switch kind {
    case 0:
        let n = LudusDice.int(1...m.rampInt(2, 3, to: 1.6))
        return plain(n * bkCup, [.cup, .half], picture: true)
    case 1:
        return plain([24, 72, 120, 24, 72].dicePick()!, [.cup, .half], picture: true)
    case 2:
        return plain([12, 36, 60, 84, 108, 72, 36].dicePick()!, [.cup, .half, .quarter], picture: true)
    case 3:
        var opts: [(BKTool, [Int])] = [(.half, [48, 72, 96, 120]), (.quarter, [24, 36, 48, 72, 96])]
        if m.d >= 4.6 { opts += [(.third, [32, 48, 64, 96]), (.third, [48])] }
        let o = opts.dicePick()!
        return bkChoice(tool: o.0, target: o.1.dicePick()!, ing: ing)
    case 4:
        return plain([12, 16, 24, 32, 36, 60, 64, 80, 84, 16, 32].dicePick()!, nest)
    case 5:
        let opts = [[36, 2, 1], [24, 2, 1], [12, 3, 1], [48, 1, 2], [72, 1, 2], [16, 2, 1], [32, 2, 1],
                    [24, 3, 2], [48, 3, 2], [64, 1, 2], [96, 1, 2], [16, 3, 1], [36, 3, 1], [32, 1, 2]]
        let o = opts.dicePick()!
        let t = o[0] * o[1] / o[2]
        let w = bkScaleWords["\(o[1])/\(o[2])"]!
        let sol = bkSolve(t, nest) ?? []
        return BKTask(ing: ing, target: t, tools: nest, mode: .done, hidden: true, scale: o,
                      line: "Recipe: \(bkAmt(o[0])) of \(nm). \(w.0)",
                      say: "The recipe needs \(bkSay(o[0])) of \(nm). \(w.1)",
                      why: "\(w.2) \(bkAmt(o[0])) = \(bkAmt(t))" + (sol.count > 1 ? " = \(bkEquation(sol))" : ""))
    case 6:
        let t = [32, 36, 60, 64, 80, 84, 112, 120, 128, 132, 32, 80].dicePick()!
        let sol = bkSolve(t, nest) ?? []
        return BKTask(ing: ing, target: t, tools: nest, budget: sol.count,
                      line: "\(bkAmt(t)) of \(nm) in just \(sol.count) scoops!",
                      say: "\(bkSay(t)) of \(nm), in just \(bkWord(sol.count)) scoops!",
                      why: "\(bkAmt(t)) = \(bkEquation(sol)) — \(sol.count) scoops")
    default:
        if spoonScoop {
            let spoonOpts: [(Int, [BKTool])] = [(12, [.tbsp, .tsp]), (6, [.tbsp, .tsp]), (16, [.tbsp, .tsp]),
                                                (16, [.tbsp, .tsp]), (24, [.tbsp, .tsp])]
            let o = spoonOpts.dicePick()!
            let sol = bkSolve(o.0, o.1) ?? []
            return BKTask(ing: ing, target: o.0, tools: o.1, mode: .done, hidden: true,
                          line: "The cups are in the wash! Measure \(bkAmt(o.0)) of \(nm).",
                          say: "The cups are in the wash! Measure \(bkSay(o.0)) of \(nm) with what's left.",
                          why: "\(bkAmt(o.0)) = \(bkEquation(sol))")
        }
        // A spice gets only spice-sized amounts (1 Tbsp, ⅛ cup) — never "¼ cup of cinnamon".
        let quiz: [(BKTool, Int)] = [(.tsp, 3), (.tbsp, 12), (.tbsp, 24), (.tbsp, 48), (.tsp, 12), (.tbsp, 6)]
            .filter { !bkIngs[ing].spoonOnly || $0.1 <= 6 }
        let o = quiz.dicePick()!
        return bkChoice(tool: o.0, target: o.1, ing: ing)
    }
}

/// "Only the ⅓ cup — how many scoops make 1 cup?" (or "How many tablespoons make ¼ cup?").
private func bkChoice(tool: BKTool, target: Int, ing: Int) -> BKTask {
    let n = target / tool.tsp
    let nm = bkIngs[ing].name
    // A decoy from the OTHER family (thirds vs quarters) when it's a whole number — the classic slip.
    var contrast: Int? = nil
    if tool == .third, target % 12 == 0 { contrast = target / 12 }
    if tool == .quarter, target % 16 == 0 { contrast = target / 16 }
    var decoys: [Int] = []
    for c in [contrast, n + 1, n - 1, n + 2, n * 2].compactMap({ $0 }) where c > 0 && c != n && !decoys.contains(c) {
        decoys.append(c)
    }
    let choices = ([n] + decoys.prefix(2)).sorted()
    let amt = bkAmt(target)
    var t = BKTask(kind: .choice, ing: ing, target: target, choiceTool: tool, choices: choices)
    if tool.isSpoon {
        t.line = "How many \(tool.name)s of \(nm) make \(amt)?"
        t.say = "How many \(tool.name)s of \(nm) make \(bkSay(target))?"
        t.why = "\(n) \(tool.name)s = \(amt)"
    } else {
        t.line = "Only the \(tool.name) is clean! How many scoops make \(amt) of \(nm)?"
        t.say = "Only \(tool.spoken) is clean! How many scoops make \(bkSay(target)) of \(nm)?"
        t.why = "\(n) × \(tool.name) = \(amt)"
        if let c = contrast { t.why += tool == .third ? " (with ¼ cups it takes \(c))" : " (with ⅓ cups it takes \(c))" }
    }
    return t
}

@MainActor
private func bkJug(_ m: ArcadeModel, ing: Int) -> BKTask {
    let nm = bkIngs[ing].name
    let grid = m.d >= 5 && LudusDice.coin() ? 16 : 12
    var t = BKTask(kind: .jug, ing: ing, target: grid, capacity: 96, grid: grid)
    t.labels = !m.chance(0.6, from: 6.5, to: 8)
    if m.d >= 7, LudusDice.unit() < 0.4 {
        let opts = grid == 12
            ? [[36, 2, 1], [24, 3, 2], [48, 3, 2], [72, 1, 2], [12, 3, 1], [24, 3, 1]]
            : [[32, 2, 1], [16, 3, 1], [64, 1, 2], [32, 3, 2], [48, 2, 1], [16, 2, 1]]
        let o = opts.dicePick()!
        let w = bkScaleWords["\(o[1])/\(o[2])"]!
        t.target = o[0] * o[1] / o[2]; t.hidden = true; t.scale = o
        t.line = "Recipe: \(bkAmt(o[0])) of \(nm). \(w.0)"
        t.say = "The recipe needs \(bkSay(o[0])) of \(nm). \(w.1)"
        t.why = "\(w.2) \(bkAmt(o[0])) = \(bkAmt(t.target))"
    } else {
        let top = m.d < 4 ? bkCup / grid : 96 / grid
        t.target = grid * LudusDice.int(1...top)
        t.line = "Pour \(bkAmt(t.target)) of \(nm)."
        t.say = "Pour \(bkSay(t.target)) of \(nm)."
        t.why = "\(bkAmt(t.target)) is this line"
    }
    return t
}

// MARK: - Model

@MainActor
private final class BakeryModel: ArcadeModel {
    enum Stage { case working, result, baking }
    enum Mood { case calm, watching, happy, oops, delight }
    @Published var recipe = bkRecipes[0]
    @Published var stepCount = 3
    @Published var doneIngs: [Int] = []          // ingredient of each finished step (the batter layers)
    @Published var task = BKTask(ing: 0, target: 48, tools: [.cup, .half])
    @Published var scoops: [BKTool] = []
    @Published var jug: Double = 0               // teaspoons in the jug
    @Published var holding = false
    @Published var stage: Stage = .working
    @Published var mood: Mood = .calm
    @Published var right: Bool?
    @Published var note = ""
    @Published var picked: Int?
    @Published var revealed = false              // the bowl now holds the right answer (after a miss)
    @Published var serial = 0
    @Published var bakes: [String] = []
    @Published var bakeStep = 0                  // 0 into the oven, 1 out it comes
    @Published var scoopBump = 0
    private var holdStart: Date?
    private var lastTick: Date?
    private var lastTrickle = Date.distantPast
    private var timer: Timer?

    init() { super.init(key: GameID.bakery.rawValue) }
    /// About 75 s a level for a child: ~9 s a scoop at I → 12 s by VI: 8, then 6 from IV (70 s).
    override func perLevel(_ level: Int) -> Int { level <= 3 ? 8 : 6 }

    var sum: Int { scoops.reduce(0) { $0 + $1.tsp } }
    /// Half-width of the jug's band that counts, in teaspoons (a nudge is 2 tsp, so it's always reachable).
    var band: Double { ramp(4.5, 3, from: 3, to: 9) }
    var pourSpeed: Double { ramp(12, 16, from: 3, to: 9) }   // tsp a second

    override func onBegin() {
        #if DEBUG
        let env = ProcessInfo.processInfo.environment
        if env["LUDUS_SELFCHECK"] != nil || env["LUDUS_SELFTEST"] != nil { selfTest() }
        #endif
        // A resumed run keeps its cooling rack; a fresh run starts with it empty.
        if !resuming { bakes = [] }
        resuming = false
        newRecipe()
    }

    private var resuming = false
    override func resume() {
        resuming = phase == .paused
        super.resume()
    }

    func newRecipe() {
        let last = recipe.name
        recipe = bkRecipes.filter { $0.name != last }.dicePick()!
        stepCount = d < 2 ? 2 : 3
        doneIngs = []
        nextStep()
    }

    func nextStep() {
        task = bkTask(self, recipe: recipe, used: Set(doneIngs))
        stopPour()
        scoops = []; jug = 0; stage = .working; mood = .calm; right = nil; note = ""; picked = nil; revealed = false
        serial += 1
        if d < 7 { sayAgain() }
    }

    func sayAgain() { LibraryVoice.say(task.say.prefix(1).uppercased() + task.say.dropFirst()) }

    // MARK: Scooping

    func scoop(_ tool: BKTool) {
        guard phase == .playing, stage == .working, task.kind == .scoop else { return }
        if let b = task.budget, scoops.count >= b { return }
        scoops.append(tool); scoopBump += 1
        Sfx.play(.pop, volume: 0.6); Haptics.light()
        guard task.mode == .auto else { return }
        if sum == task.target { resolve(true) }
        else if sum > task.target { resolve(false, note: "Too much!") }
        else if let b = task.budget, scoops.count >= b { resolve(false, note: "Out of scoops!") }
    }

    func tipOut() {
        guard phase == .playing, stage == .working, !scoops.isEmpty else { return }
        scoops.removeLast(); Sfx.play(.tick)
    }

    func done() {
        guard phase == .playing, stage == .working else { return }
        switch task.kind {
        case .scoop:
            guard !scoops.isEmpty else { return }
            resolve(sum == task.target, note: sum > task.target ? "Too much!" : "Not enough!")
        case .jug:
            stopPour()
            guard jug > 0.5 else { return }
            let diff = jug - Double(task.target)
            resolve(abs(diff) <= band, note: diff > 0 ? "A bit too much!" : "Not quite enough!")
        case .choice: break
        }
    }

    func choose(_ n: Int) {
        guard phase == .playing, stage == .working, task.kind == .choice else { return }
        picked = n
        resolve(n == task.answer, note: "")
        // Either way, scoop the right number in so the child sees it add up.
        let s = serial, tool = task.choiceTool
        for i in 0..<task.answer {
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.35 + Double(i) * 0.24) { [weak self] in
                guard let self, self.serial == s, self.phase == .playing else { return }
                self.scoops.append(tool); self.scoopBump += 1; Sfx.play(.pop, volume: 0.4)
            }
        }
    }

    // MARK: Pouring (jug)

    func startPour() {
        guard phase == .playing, stage == .working, task.kind == .jug, !holding else { return }
        holding = true; mood = .watching
        holdStart = Date(); lastTick = Date()
        Sfx.play(.whoosh, volume: 0.4)
        timer?.invalidate()
        timer = Timer.scheduledTimer(withTimeInterval: 1.0 / 60, repeats: true) { [weak self] _ in
            Task { @MainActor in self?.tick() }
        }
    }

    func stopPour() {
        holding = false
        timer?.invalidate(); timer = nil
        if stage == .working { mood = .calm }
    }

    private func tick() {
        guard holding, stage == .working, phase == .playing, let h = holdStart, let l = lastTick else { stopPour(); return }
        let now = Date()
        let held = now.timeIntervalSince(h), dt = now.timeIntervalSince(l)
        lastTick = now
        pour(pourSpeed * min(1, 0.4 + held * 1.5) * dt)
        // a soft trickle while it pours, a little louder as the stream speeds up
        if now.timeIntervalSince(lastTrickle) > 0.3 {
            lastTrickle = now
            Sfx.play(.splash, volume: Float(0.1 + 0.08 * min(1, held)))
        }
    }

    /// Adds (or with a negative amount, pours back) teaspoons. Over the brim, it spills.
    func pour(_ amount: Double) {
        guard phase == .playing, stage == .working, task.kind == .jug else { return }
        jug = max(0, jug + amount)
        if jug > Double(task.capacity) + 3 {
            jug = Double(task.capacity) + 3
            stopPour()
            resolve(false, note: "Oh crumbs — it spilled!")
        }
    }

    func nudge(_ up: Bool) {
        guard phase == .playing, stage == .working, task.kind == .jug else { return }
        Sfx.play(.tick)
        pour(up ? 2 : -2)
    }

    // MARK: Results and baking

    private func resolve(_ ok: Bool, note: String = "") {
        guard stage == .working else { return }
        stopPour()
        stage = .result; right = ok
        self.note = note
        if ok {
            mood = .happy
            Sfx.play(.sparkle, volume: 0.5)
            hit()
            praise(serial)
        } else {
            mood = .oops
            miss(delay: 2.8)
            // Show the right amount: the bowl re-fills with the fewest-scoop answer.
            if task.kind == .scoop {
                let s = serial
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.7) { [weak self] in
                    guard let self, self.serial == s, self.phase == .playing else { return }
                    withAnimation(.spring(response: 0.4, dampingFraction: 0.8)) { self.scoops = self.task.solution; self.revealed = true }
                }
            } else if task.kind == .jug {
                let s = serial
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.8) { [weak self] in
                    guard let self, self.serial == s, self.phase == .playing else { return }
                    withAnimation(.easeInOut(duration: 0.6)) { self.jug = Double(self.task.target) }
                }
            }
        }
        let s = serial
        let extra = task.kind == .choice ? Double(task.answer) * 0.24 : 0
        DispatchQueue.main.asyncAfter(deadline: .now() + (ok ? 1.6 : 3.3) + extra) { [weak self] in
            guard let self, self.serial == s, self.phase == .playing, !self.dying else { return }
            self.doneIngs.append(self.task.ing)
            if self.doneIngs.count >= self.stepCount { self.bake() } else { self.nextStep() }
        }
    }

    private func bake() {
        serial += 1
        let s = serial
        stage = .baking; bakeStep = 0; mood = .calm; right = nil
        Sfx.play(.whoosh, volume: 0.5)
        DispatchQueue.main.asyncAfter(deadline: .now() + 1.3) { [weak self] in
            guard let self, self.serial == s, self.phase == .playing else { return }
            self.bakeStep = 1; self.mood = .delight
            self.bakes.append(self.recipe.emoji)
            Sfx.play(.bell, volume: 0.55)          // the oven's "ding!"
            Sfx.play(.sparkle, volume: 0.5); Haptics.success()
            LibraryVoice.say("\(self.recipe.name)! Yum!")
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 3.4) { [weak self] in
            guard let self, self.serial == s, self.phase == .playing else { return }
            self.newRecipe()
        }
    }

    // MARK: Bot

    private var botSerial = -1, botGood = true, botPlan: [BKTool] = [], botOver = true
    override func botAct(correct: Bool) {
        guard stage == .working else { return }
        if botSerial != serial {
            botSerial = serial; botGood = correct
            // A jug slip over- or under-pours at random (under only when there's room below).
            botOver = LudusDice.botCoin() || Double(task.target) - (band * 2 + 4) < 2
            botPlan = task.kind != .scoop ? [] : correct ? task.solution : botWrongPlan()
        }
        switch task.kind {
        case .choice:
            let a = task.answer
            choose(botGood ? a : (task.choices.filter { $0 != a }.botPick() ?? a + 1))
        case .jug:
            let goal = Double(task.target) + (botGood ? 0 : (botOver ? 1 : -1) * (band * 2 + 4))
            if abs(goal - jug) < 0.5 { done() } else { pour(goal - jug) }
        case .scoop:
            if let next = botPlan.first { botPlan.removeFirst(); scoop(next) } else { done() }
        }
    }

    /// A plausible wrong set of scoops, picked at random: Done rounds stop one scoop short or add
    /// one too many; auto rounds scoop random cups past the amount (or, with a scoop budget, may run
    /// out of scoops first).
    private func botWrongPlan() -> [BKTool] {
        guard !task.tools.isEmpty else { return [] }
        if task.mode == .done {
            let sol = task.solution
            return sol.count > 1 && LudusDice.botCoin() ? Array(sol.dropLast()) : sol + [task.tools.botPick()!]
        }
        var plan: [BKTool] = [], s = 0
        while s <= task.target && plan.count < 12 {
            let t = task.tools.filter { s + $0.tsp != task.target }.botPick() ?? task.tools[0]
            plan.append(t); s += t.tsp
            if let b = task.budget, plan.count >= b { break }
        }
        return plan
    }

    #if DEBUG
    /// Brute-checks every kind of step at every Gradus: the arithmetic, that the cups on offer can
    /// make the amount, that a scoop budget is the true fewest, that choices hold the answer once.
    private func selfTest() {
        var errs: [String] = [], n = 0
        if BKTool.tbsp.tsp * 16 != BKTool.cup.tsp || BKTool.tsp.tsp * 3 != BKTool.tbsp.tsp
            || BKTool.third.tsp * 3 != bkCup || BKTool.quarter.tsp * 4 != bkCup || BKTool.half.tsp * 2 != bkCup {
            errs.append("unit table")
        }
        // ⅓ cup = 5 Tbsp + 1 tsp, ¼ cup = 4 Tbsp, ⅛ cup = 2 Tbsp.
        if bkSpoons(16) != "5 Tbsp + 1 tsp" || bkSpoons(12) != "4 Tbsp" || bkSpoons(6) != "2 Tbsp" { errs.append("spoon facts") }
        let glyphs = CharacterSet(charactersIn: "¼⅓½⅔¾⅛×")
        marketSweep(self) {
            for r in bkRecipes {
                let t = bkTask(self, recipe: r, used: [])
                n += 1
                let tag = "\(t.kind) \(t.target) \(t.line)"
                if t.target <= 0 { errs.append("target ≤ 0: \(tag)") }
                if t.say.unicodeScalars.contains(where: { glyphs.contains($0) }) { errs.append("glyph in speech: \(t.say)") }
                if t.line.contains("?") && t.kind != .choice { errs.append("fmt: \(tag)") }
                if let s = t.scale {
                    if s[0] * s[1] % s[2] != 0 || s[0] * s[1] / s[2] != t.target { errs.append("scale: \(tag)") }
                    if !bkIsCupAmount(s[0]) || !bkIsCupAmount(t.target) { errs.append("scale amt: \(tag)") }
                }
                if !t.why.contains(bkAmt(t.target)) { errs.append("why: \(t.why) for \(bkAmt(t.target))") }
                if bkIngs[t.ing].liquid != (t.kind == .jug) { errs.append("dry/wet: \(tag)") }
                if bkIngs[t.ing].spoonOnly && !(t.tools.allSatisfy(\.isSpoon) && t.kind == .scoop) && !(t.kind == .choice && t.choiceTool.isSpoon) {
                    errs.append("spice by the cup: \(tag)")
                }
                if bkIngs[t.ing].spoonOnly && (t.target > 6 || !t.line.contains(bkIngs[t.ing].name)) { errs.append("spice amount/name: \(tag)") }
                if t.line.contains("in the wash") && !t.tools.allSatisfy(\.isSpoon) { errs.append("cup on the rack in the wash: \(tag)") }
                switch t.kind {
                case .scoop:
                    guard let sol = bkSolve(t.target, t.tools) else { errs.append("no solution: \(tag) \(t.tools)"); continue }
                    if sol.reduce(0, { $0 + $1.tsp }) != t.target { errs.append("solution sum: \(tag)") }
                    // Brute force: no combo of fewer scoops makes it.
                    if sol.count > 1, bkBrute(t.target, t.tools, maxCount: sol.count - 1) { errs.append("not fewest: \(tag)") }
                    if let b = t.budget, b != sol.count { errs.append("budget: \(tag)") }
                    if t.tools.count < 2 { errs.append("one cup: \(tag)") }
                    if t.mode == .auto && !t.line.contains(bkAmt(t.target)) { errs.append("auto hides amount: \(tag)") }
                case .choice:
                    if t.target % t.choiceTool.tsp != 0 { errs.append("choice not whole: \(tag)") }
                    if t.answer * t.choiceTool.tsp != t.target { errs.append("choice ans: \(tag)") }
                    if t.choices.filter({ $0 == t.answer }).count != 1 || Set(t.choices).count != t.choices.count
                        || t.choices.count < 2 || t.choices.contains(where: { $0 <= 0 }) { errs.append("choices: \(tag) \(t.choices)") }
                case .jug:
                    if t.target % t.grid != 0 || t.target > t.capacity { errs.append("jug grid: \(tag)") }
                    if !bkIsCupAmount(t.target) { errs.append("jug amt: \(tag)") }
                }
            }
        }
        marketLog("BAKERY SELFTEST: \(errs.isEmpty ? "OK (\(n) steps)" : "\(errs.count) errors \(Array(Set(errs)).prefix(8))")")
    }
    #endif
}

#if DEBUG
/// Is there ANY multiset of at most `maxCount` scoops from `tools` that sums to `t`?
private func bkBrute(_ t: Int, _ tools: [BKTool], maxCount: Int) -> Bool {
    if t == 0 { return true }
    if maxCount == 0 || t < 0 { return false }
    return tools.contains { bkBrute(t - $0.tsp, tools, maxCount: maxCount - 1) }
}
#endif

// MARK: - Scene

/// A warm Roman kitchen: blue-and-white tiles, a shelf of jars, a wooden worktop.
private struct BKKitchen: View {
    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            ZStack(alignment: .topLeading) {
                Color(hex: 0xf3e6cc)
                VStack(spacing: 0) {
                    ForEach(0..<Int(h * 0.75 / 34) + 1, id: \.self) { r in
                        HStack(spacing: 0) {
                            ForEach(0..<Int(w / 34) + 1, id: \.self) { c in
                                Rectangle().fill(Color(hex: (r + c) % 2 == 0 ? 0xf7efe0 : 0xdbe8f0))
                                    .frame(width: 34, height: 34)
                                    .overlay(Rectangle().stroke(Color(hex: 0xc9d6dc), lineWidth: 1))
                            }
                        }
                    }
                }
                // Worktop
                VStack(spacing: 0) {
                    Rectangle().fill(LinearGradient(colors: [Color(hex: 0xc48b55), Color(hex: 0x9a6334)], startPoint: .top, endPoint: .bottom)).frame(height: 18)
                    Rectangle().fill(LinearGradient(colors: [Color(hex: 0x7a4b25), Color(hex: 0x4e2e15)], startPoint: .top, endPoint: .bottom))
                }
                .frame(height: h * 0.25)
                .offset(y: h * 0.75)
            }
        }
    }
}

/// Ursa: a round brown bear in a baker's hat and apron. `mood` drives her face.
private struct UrsaBear: View {
    let mood: BakeryModel.Mood
    @State private var blink = false
    private let fur = [Color(hex: 0xb07a4a), Color(hex: 0x7a4f2a)]
    private var glad: Bool { mood == .happy || mood == .delight }
    var body: some View {
        ZStack {
            Ellipse().fill(LinearGradient(colors: fur, startPoint: .top, endPoint: .bottom)).frame(width: 120, height: 92).offset(y: 70)
            RoundedRectangle(cornerRadius: 14).fill(Color.white).frame(width: 64, height: 66).offset(y: 74)
                .overlay(Text("U").font(luSerif(22, .black)).foregroundStyle(Color(hex: Lu.coral)).offset(y: 74))
            // Paws: up in the air when delighted
            ForEach([-1.0, 1.0], id: \.self) { s in
                Ellipse().fill(fur[1]).frame(width: 30, height: 40)
                    .rotationEffect(.degrees(mood == .delight ? 150 * s : 20 * s))
                    .offset(x: (mood == .delight ? 62 : 52) * s, y: mood == .delight ? 20 : 74)
            }
            ForEach([-1.0, 1.0], id: \.self) { s in
                Circle().fill(fur[1]).frame(width: 34).offset(x: 40 * s, y: -32)
                Circle().fill(Color(hex: 0xe6b98c)).frame(width: 16).offset(x: 40 * s, y: -32)
            }
            Circle().fill(RadialGradient(colors: fur, center: UnitPoint(x: 0.4, y: 0.35), startRadius: 2, endRadius: 60)).frame(width: 106)
            ZStack {
                RoundedRectangle(cornerRadius: 6).fill(Color.white).frame(width: 70, height: 20).offset(y: 18)
                Circle().fill(Color.white).frame(width: 36).offset(x: -18)
                Circle().fill(Color.white).frame(width: 42).offset(y: -6)
                Circle().fill(Color.white).frame(width: 36).offset(x: 18)
            }
            .shadow(color: .black.opacity(0.12), radius: 1, y: 1)
            .offset(y: -66)
            Ellipse().fill(Color(hex: 0xe6c39a)).frame(width: 52, height: 40).offset(y: 18)
            Ellipse().fill(Color(hex: 0x2a1a10)).frame(width: 18, height: 12).offset(y: 8)
            mouth.offset(y: 26)
            ForEach([-1.0, 1.0], id: \.self) { s in
                Group {
                    if glad {
                        UrsaArc().stroke(Color(hex: 0x2a1a10), style: StrokeStyle(lineWidth: 4, lineCap: .round)).frame(width: 14, height: 7)
                    } else {
                        Ellipse().fill(Color(hex: 0x2a1a10)).frame(width: 11, height: blink ? 2 : (mood == .watching ? 15 : 12))
                    }
                }
                .offset(x: 20 * s, y: -10)
            }
            if mood == .oops {
                Text("💦").font(.system(size: 20)).offset(x: 48, y: -28)
            }
            if mood == .delight {
                Text("💛").font(.system(size: 22)).offset(x: -54, y: -60)
                Text("✨").font(.system(size: 20)).offset(x: 56, y: -52)
            }
            ForEach([-1.0, 1.0], id: \.self) { s in
                Circle().fill(Color(hex: 0xff8a8a).opacity(glad ? 0.6 : 0.35)).frame(width: 16).offset(x: 34 * s, y: 12)
            }
        }
        .frame(width: 130, height: 180)
        .offset(y: mood == .delight ? -10 : 0)
        .animation(.spring(response: 0.3, dampingFraction: 0.45), value: mood)
        .onAppear { blinkLoop() }
    }

    @ViewBuilder private var mouth: some View {
        switch mood {
        case .happy: Ellipse().fill(Color(hex: 0x8a2e2e)).frame(width: 18, height: 12)
        case .delight: Ellipse().fill(Color(hex: 0x8a2e2e)).frame(width: 24, height: 18)
        case .oops: Ellipse().fill(Color(hex: 0x8a2e2e)).frame(width: 12, height: 14)
        case .watching: Capsule().fill(Color(hex: 0x8a2e2e)).frame(width: 10, height: 5)
        case .calm: UrsaArc().stroke(Color(hex: 0x2a1a10), style: StrokeStyle(lineWidth: 3, lineCap: .round)).frame(width: 16, height: 6).scaleEffect(y: -1)
        }
    }

    private func blinkLoop() {
        #if DEBUG
        // LUDUS_NO_BLINK: eyes stay open, so side-by-side captures show the same face.
        if ProcessInfo.processInfo.environment["LUDUS_NO_BLINK"] != nil { return }
        #endif
        DispatchQueue.main.asyncAfter(deadline: .now() + Double.random(in: 2.5...4.5)) {
            withAnimation(.easeInOut(duration: 0.08)) { blink = true }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.14) {
                withAnimation(.easeInOut(duration: 0.08)) { blink = false }
                blinkLoop()
            }
        }
    }
}

private struct UrsaArc: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.maxY))
        p.addQuadCurve(to: CGPoint(x: r.maxX, y: r.maxY), control: CGPoint(x: r.midX, y: r.minY - r.height * 0.8))
        return p
    }
}

// MARK: - View

struct BakeryView: View {
    let onClose: () -> Void
    @StateObject private var model = BakeryModel()
    var body: some View {
        ArcadeShell(model: model, spec: GameID.bakery.spec!, accent: Lu.tangerine,
                    onClose: { LibraryVoice.stop(); onClose() },
                    backdrop: { BKKitchen() }) {
            BKPlay(model: model)
        }
        .onDisappear { LibraryVoice.stop() }
    }
}

private struct BKPlay: View {
    @ObservedObject var model: BakeryModel
    private var t: BKTask { model.task }
    private var ing: BKIngredient { bkIngs[t.ing] }

    var body: some View {
        VStack(spacing: 6) {
            HUDSpace(54)
            HStack(alignment: .top, spacing: 2) {
                UrsaBear(mood: model.mood)
                    .scaleEffect(0.88)
                    .frame(width: 116, height: 166)
                    .overlay(MarketSparks(trigger: model.bakes.count, glyphs: ["✨", "⭐️", model.bakes.last ?? "🥧"]))
                recipeCard
            }
            station.frame(maxHeight: .infinity)
            controls
        }
        .padding(.horizontal, 12).padding(.bottom, 6)
    }

    // MARK: Recipe card

    private var recipeCard: some View {
        VStack(alignment: .leading, spacing: 6) {
            HStack(spacing: 6) {
                Text("\(model.recipe.emoji) \(model.recipe.name.uppercased())")
                    .font(luFont(14, .heavy)).tracking(1.2).foregroundStyle(Color(hex: 0x8a5a2e))
                    .lineLimit(1).minimumScaleFactor(0.7)
                Spacer(minLength: 2)
                HStack(spacing: 4) {
                    ForEach(0..<model.stepCount, id: \.self) { i in
                        let done = i < model.doneIngs.count
                        Circle().fill(done ? Color(hex: bkIngs[model.doneIngs[i]].color) : Color.clear)
                            .overlay(Circle().stroke(Color(hex: i == model.doneIngs.count ? 0xd9473a : 0xb99a6a), lineWidth: 2))
                            .overlay(done ? Image(systemName: "checkmark").font(.system(size: 11, weight: .black)).foregroundStyle(Color(hex: 0x3a2510)) : nil)
                            .frame(width: 20, height: 20)
                    }
                }
            }
            if model.stage == .baking {
                Text(model.bakeStep == 0 ? "Into the oven…" : "\(model.recipe.name)! Yum!")
                    .font(luFont(22, .heavy)).foregroundStyle(Color(hex: 0x2f7a3a))
                    .lineLimit(2).minimumScaleFactor(0.7)
            } else if let r = model.right {
                HStack(alignment: .top, spacing: 6) {
                    AnswerMark(verdict: r ? .right : .wrong, size: 22)      // shape, not only the colour
                    Text(r ? "Mmm! Just right!" : (model.note.isEmpty ? "Oh crumbs!" : model.note))
                        .font(luFont(19, .heavy)).foregroundStyle(Color(hex: r ? 0x2f7a3a : 0xa33a24))
                }
                Text(t.why).font(luFont(17, .heavy)).foregroundStyle(Color(hex: Lu.inkDark))
                    .lineLimit(3).minimumScaleFactor(0.7)
            } else {
                Text(t.line).font(luFont(t.line.count > 44 ? 17 : (t.line.count > 26 ? 19 : 23), .heavy))
                    .foregroundStyle(Color(hex: Lu.inkDark))
                    .fixedSize(horizontal: false, vertical: true).lineLimit(4).minimumScaleFactor(0.7)
                if t.picture { BKAmountPicture(amount: t.target, color: ing.color) }
            }
            Spacer(minLength: 0)
            HStack {
                if let b = t.budget, t.kind == .scoop, model.stage == .working {
                    HStack(spacing: 4) {
                        Text("Scoops").font(luFont(15, .heavy)).foregroundStyle(Color(hex: 0x8a5a2e))
                        ForEach(0..<b, id: \.self) { i in
                            Circle().fill(Color(hex: i < b - model.scoops.count ? 0xe8973a : 0xe4d6bc)).frame(width: 16, height: 16)
                                .overlay(Circle().stroke(Color(hex: 0xb96b1e), lineWidth: 1.5))
                        }
                    }
                }
                Spacer()
                LibrarySpeakerButton(size: 34) { model.sayAgain() }
            }
        }
        .padding(12)
        .frame(maxWidth: .infinity, minHeight: 158, maxHeight: 170, alignment: .topLeading)
        .background(
            RoundedRectangle(cornerRadius: 6).fill(Color(hex: 0xfffaf0))
                .overlay(VStack(spacing: 18) { ForEach(0..<6, id: \.self) { _ in Rectangle().fill(Color(hex: 0xb9d4e6)).frame(height: 1) } }.padding(.top, 34))
                .overlay(RoundedRectangle(cornerRadius: 6).stroke(Color(hex: 0xc9a46a), lineWidth: 2))
                .rotationEffect(.degrees(1.2))
                .shadow(color: .black.opacity(0.2), radius: 4, y: 3)
        )
        .padding(.top, 8)
    }

    // MARK: Station

    private var station: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            let ovenW = min(120, w * 0.3)
            let bowlW = min(260, w * 0.64), bowlH = min(h * 0.62, bowlW * 0.78)
            let baking = model.stage == .baking
            ZStack(alignment: .bottomLeading) {
                // The cooling rack: everything baked this run.
                BKRack(bakes: model.bakes)
                    .frame(width: min(w, 330))
                    .position(x: w / 2, y: 40)
                // The dome oven, always waiting on the worktop.
                BKOven(glow: baking && model.bakeStep == 0, open: baking && model.bakeStep == 1)
                    .frame(width: ovenW, height: ovenW * 1.05)
                    .position(x: w - ovenW / 2 - 2, y: h - ovenW * 0.525)

                if t.kind == .jug && !baking {
                    jugStation(w: w - ovenW - 8, h: h)
                } else {
                    VStack(spacing: 8) {
                        Spacer(minLength: 0)
                        if !baking { sumStrip }
                        HStack(alignment: .bottom, spacing: 6) {
                            if t.kind == .choice && !baking {
                                VStack(spacing: 2) {
                                    BKToolView(tool: t.choiceTool, fill: ing.color, size: t.choiceTool.drawSize * 1.3)
                                    Text("only this!").font(luFont(15, .heavy)).foregroundStyle(Color(hex: 0x6a3a0e))
                                        .lineLimit(1).fixedSize()
                                        .padding(.horizontal, 8).padding(.vertical, 2)
                                        .background(Capsule().fill(Color(hex: 0xfffaf0).opacity(0.92)))
                                }
                            }
                            let small = t.kind == .choice && !baking
                            BKBowl(layers: bowlLayers, batter: model.doneIngs.map { bkIngs[$0].color },
                                   capacity: bowlCapacity, reveal: model.revealed,
                                   width: small ? bowlW * 0.74 : bowlW, height: small ? bowlH * 0.8 : bowlH)
                                .modifier(MarketShake(shakes: CGFloat(model.lastMiss)))
                                .animation(.linear(duration: 0.4), value: model.lastMiss)
                        }
                    }
                    .frame(width: w - ovenW - 6, height: h, alignment: .bottom)
                    // Into the oven it slides.
                    // Shrinks along the worktop into the oven's mouth, then is gone (no ghost over the oven).
                    .scaleEffect(baking ? 0.16 : 1, anchor: .bottom)
                    .offset(x: baking ? (w - ovenW / 2 - 2) - (w - ovenW - 6) / 2 : 0, y: baking ? -ovenW * 1.05 * 0.22 : 0)
                    .animation(.easeIn(duration: 0.7), value: baking)
                    .opacity(baking ? 0 : 1)
                    .animation(baking ? .easeIn(duration: 0.15).delay(0.65) : .default, value: baking)
                }

                if baking && model.bakeStep == 1 {
                    VStack(spacing: 2) {
                        Text(model.recipe.emoji).font(.system(size: 110))
                            .shadow(color: Color(hex: 0xffb347).opacity(0.8), radius: 18)
                        Text(model.recipe.name).font(luSerif(24, .black)).foregroundStyle(Color(hex: 0x5a2e10))
                            .padding(.horizontal, 12).padding(.vertical, 4)
                            .background(Capsule().fill(Color(hex: 0xfffaf0).opacity(0.92)))
                    }
                    .overlay(MarketSparks(trigger: model.bakes.count, glyphs: ["✨", "⭐️", "💛"], radius: 120))
                    .position(x: w * 0.42, y: h * 0.45)
                    .transition(.scale(scale: 0.2, anchor: .bottomTrailing).combined(with: .opacity))
                }
            }
            .animation(.spring(response: 0.5, dampingFraction: 0.6), value: model.bakeStep)
        }
    }

    private var bowlLayers: [BKLayer] {
        let reveal = model.revealed
        return model.scoops.enumerated().map { i, s in
            BKLayer(id: "\(model.serial)-\(i)-\(s.rawValue)\(reveal ? "r" : "")", color: ing.color, speck: ing.speck, tsp: s.tsp, label: s.glyph)
        }
    }

    private var bowlCapacity: Double {
        let base = Double(t.kind == .choice ? t.target : max(t.target, (t.solution.map(\.tsp).max() ?? 12)))
        return max(base * 1.35, Double(model.sum) * 1.08, 20)
    }

    /// "1 + ¼ + ¼ = 1½ cups" under the bowl's rim — the scoops as a sum.
    @ViewBuilder private var sumStrip: some View {
        let spoony = model.scoops.contains(where: \.isSpoon)
        let text: String = {
            if model.scoops.isEmpty { return t.kind == .choice ? " " : "Tap a cup to scoop!" }
            if model.scoops.count == 1 && !spoony { return bkAmt(model.sum) }
            let eq = bkEquation(model.scoops)
            return !spoony && bkIsCupAmount(model.sum) ? eq + " = " + bkAmt(model.sum) : eq
        }()
        Text(text)
            .font(luFont(model.scoops.isEmpty ? 17 : 22, .heavy))
            .foregroundStyle(Color(hex: model.revealed ? 0x2f7a3a : 0x3a2510))
            .lineLimit(1).minimumScaleFactor(0.6)
            .padding(.horizontal, 14).padding(.vertical, 6)
            .background(Capsule().fill(Color(hex: 0xfffaf0).opacity(0.92)))
            .overlay(Capsule().stroke(Color(hex: model.revealed ? Lu.mint : 0xc9a46a), lineWidth: 2))
            // Nothing scooped yet on an "only this cup" step: the strip keeps its room but isn't
            // drawn (an empty capsule read as a stray disc over the bowl).
            .opacity(text.trimmingCharacters(in: .whitespaces).isEmpty ? 0 : 1)
            // No spring on the swap: a spring cross-fades the old and new words inside a capsule
            // sized for neither ("Tap a cup to scoop!" over "1 cup"). The new sum just appears.
            .transaction { $0.animation = nil }
    }

    private func jugStation(w: CGFloat, h: CGFloat) -> some View {
        let jugH = min(h - 165, 300.0), jugW = min(150.0, w * 0.55)
        let frac = CGFloat(min(model.jug, Double(t.capacity) + 3) / Double(t.capacity))
        return ZStack(alignment: .bottom) {
            if model.holding {
                Rectangle().fill(Color(hex: ing.color))
                    .frame(width: 10, height: max(0, jugH * (1 - min(1, frac)) + 60))
                    .overlay(Rectangle().stroke(Color.black.opacity(0.15), lineWidth: 1))
                    .offset(x: -jugW * 0.12, y: -jugH * min(1, frac))
                    .transition(.opacity)
            }
            BKJug(fill: frac, color: ing.color, capacity: t.capacity, grid: t.grid, labels: t.labels,
                  answer: model.right == false ? CGFloat(t.target) / CGFloat(t.capacity) : nil,
                  width: jugW, height: jugH)
                .modifier(MarketShake(shakes: CGFloat(model.lastMiss)))
                .animation(.linear(duration: 0.4), value: model.lastMiss)
            BKHolder(ing: ing)
                .rotationEffect(.degrees(model.holding ? -110 : -20), anchor: .bottomLeading)
                .offset(x: jugW * 0.12 + 14, y: -jugH + 4)
                .animation(.spring(response: 0.3, dampingFraction: 0.7), value: model.holding)
        }
        .frame(width: w, height: h, alignment: .bottom)
    }

    // MARK: Controls

    @ViewBuilder private var controls: some View {
        let open = model.stage == .working
        Group {
            switch t.kind {
            case .scoop:
                VStack(spacing: 8) {
                    if t.mode == .done {
                        HStack(spacing: 10) {
                            smallButton("↩︎  Tip one out", fill: 0xf0e2c4, edge: 0xb99a6a, enabled: open && !model.scoops.isEmpty) { model.tipOut() }
                            smallButton("✓  Done!", fill: Lu.mint, edge: 0x2a6a33, enabled: open && !model.scoops.isEmpty) { model.done() }
                        }
                    }
                    HStack(spacing: 8) {
                        ForEach(t.tools, id: \.self) { tool in
                            BKRackButton(tool: tool, fill: ing.color, bump: model.scoops.last == tool ? model.scoopBump : 0,
                                         enabled: open && (t.budget.map { model.scoops.count < $0 } ?? true)) { model.scoop(tool) }
                        }
                    }
                }
            case .choice:
                HStack(spacing: 10) {
                    ForEach(t.choices, id: \.self) { n in
                        MarketChoiceButton(text: "\(n)", state: choiceState(n), height: 84) { model.choose(n) }
                    }
                }
            case .jug:
                VStack(spacing: 8) {
                    HStack(spacing: 10) {
                        smallButton("−  pour back", fill: 0xf0e2c4, edge: 0xb99a6a, enabled: open && model.jug > 0) { model.nudge(false) }
                        smallButton("+  a drop more", fill: 0xf0e2c4, edge: 0xb99a6a, enabled: open) { model.nudge(true) }
                    }
                    HStack(spacing: 10) {
                        Text(model.holding ? "Pouring…" : "Hold to pour")
                            .font(luSerif(20, .black)).textCase(.uppercase).tracking(1)
                            .foregroundStyle(Color(hex: 0x3a2708))
                            .frame(maxWidth: .infinity, minHeight: 72)
                            .background(RoundedRectangle(cornerRadius: 18).fill(LinearGradient(
                                colors: model.holding ? [Color(hex: Lu.tangerine), Color(hex: 0xc0702a)] : [Color(hex: Lu.gold), Color(hex: Lu.tangerine)],
                                startPoint: .top, endPoint: .bottom)))
                            .overlay(RoundedRectangle(cornerRadius: 18).stroke(Color(hex: 0xb96b1e), lineWidth: 3))
                            .scaleEffect(model.holding ? 0.96 : 1)
                            .gesture(DragGesture(minimumDistance: 0)
                                .onChanged { _ in model.startPour() }
                                .onEnded { _ in model.stopPour() })
                            .accessibilityLabel(model.holding ? "Pouring" : "Hold to pour")
                            .accessibilityAddTraits(.isButton)
                            .opacity(open ? 1 : 0.5)
                        Button(action: { model.done() }) {
                            VStack(spacing: 0) {
                                Text("🥣").font(.system(size: 28))
                                Text("Into the bowl!").font(luFont(13, .heavy)).foregroundStyle(Color(hex: 0x1f3d29))
                            }
                            .frame(width: 120, height: 72)
                            .background(RoundedRectangle(cornerRadius: 18).fill(Color(hex: Lu.mint)))
                            .overlay(RoundedRectangle(cornerRadius: 18).stroke(Color(hex: 0x2a6a33), lineWidth: 3))
                        }
                        .buttonStyle(.plain)
                        .disabled(!open || model.jug < 0.5)
                        .opacity(open && model.jug >= 0.5 ? 1 : 0.5)
                    }
                }
            }
        }
        .opacity(model.stage == .baking ? 0.35 : 1)
        .frame(minHeight: 120, alignment: .bottom)
    }

    private func choiceState(_ n: Int) -> MarketChoiceState {
        guard let p = model.picked else { return .open }
        if n == t.answer { return .right }
        return n == p ? .wrong : .faded
    }

    private func smallButton(_ title: String, fill: UInt, edge: UInt, enabled: Bool, _ action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title).font(luFont(17, .heavy)).foregroundStyle(Color(hex: 0x2a1a10))
                .frame(maxWidth: .infinity, minHeight: 48)
                .background(RoundedRectangle(cornerRadius: 14).fill(Color(hex: fill)))
                .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(hex: edge), lineWidth: 2.5))
        }
        .buttonStyle(.plain)
        .disabled(!enabled)
        .opacity(enabled ? 1 : 0.45)
    }
}

// MARK: - Pieces

/// A wire cooling rack on the wall, filling up with what Ursa has baked this run.
private struct BKRack: View {
    let bakes: [String]
    var body: some View {
        VStack(spacing: 0) {
            HStack(spacing: 2) {
                if bakes.isEmpty {
                    Text("Ursa's cooling rack").font(luFont(16, .heavy)).foregroundStyle(Color(hex: 0x6a4a2a))
                } else {
                    ForEach(Array(bakes.suffix(8).enumerated()), id: \.offset) { _, b in
                        Text(b).font(.system(size: 30)).transition(.scale.combined(with: .opacity))
                    }
                }
            }
            .frame(height: 38)
            .animation(.spring(response: 0.4, dampingFraction: 0.6), value: bakes.count)
            ZStack {
                Capsule().fill(Color(hex: 0x6a5a4a)).frame(height: 4)
                HStack { ForEach(0..<9, id: \.self) { _ in Rectangle().fill(Color(hex: 0x8a7a6a)).frame(width: 2, height: 10); Spacer(minLength: 0) } }
                    .padding(.horizontal, 6).offset(y: 5)
            }
            .frame(height: 12)
        }
    }
}

/// A cup on the rack: tap it to scoop. It tips when it has just been used.
private struct BKRackButton: View {
    let tool: BKTool
    let fill: UInt
    let bump: Int
    let enabled: Bool
    let action: () -> Void
    @State private var tip = false
    var body: some View {
        Button(action: action) {
            VStack(spacing: 3) {
                BKToolView(tool: tool, fill: fill, size: tool.drawSize)
                    .rotationEffect(.degrees(tip ? -35 : 0), anchor: .bottom)
                    .frame(height: 66, alignment: .bottom)
                Text(tool.name)
                    .font(luFont(tool.isSpoon ? 13 : 16, .heavy)).foregroundStyle(Color(hex: 0x2a1a10))
                    .lineLimit(1).minimumScaleFactor(0.7)
            }
            .frame(maxWidth: .infinity, minHeight: 100)
            .background(RoundedRectangle(cornerRadius: 16).fill(Color(hex: 0xfff6e4)))
            .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(hex: tool.color), lineWidth: 3))
        }
        .buttonStyle(.plain)
        .disabled(!enabled)
        .accessibilityLabel("Scoop: \(tool.name)")
        .opacity(enabled ? 1 : 0.5)
        .onChange(of: bump) { b in
            guard b > 0 else { return }
            withAnimation(.easeOut(duration: 0.12)) { tip = true }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.18) { withAnimation(.spring(response: 0.3, dampingFraction: 0.5)) { tip = false } }
        }
    }
}

/// A nested measuring cup (coloured plastic, heaped with the ingredient) or a steel spoon.
private struct BKToolView: View {
    let tool: BKTool
    let fill: UInt
    let size: CGFloat
    var body: some View {
        if tool.isSpoon { spoon } else { cup }
    }

    private var cup: some View {
        let s = size, c = Color(hex: tool.color)
        return ZStack {
            // Handle
            RoundedRectangle(cornerRadius: s * 0.08).fill(c.opacity(0.9))
                .frame(width: s * 0.62, height: s * 0.16)
                .offset(x: s * 0.66, y: -s * 0.16)
            // Heaped ingredient
            Ellipse().fill(Color(hex: fill)).frame(width: s * 0.92, height: s * 0.34)
                .overlay(Ellipse().stroke(Color.black.opacity(0.18), lineWidth: 1))
                .offset(y: -s * 0.38)
            // Body
            BKCupShape().fill(LinearGradient(colors: [c.opacity(0.95), c.opacity(0.75)], startPoint: .leading, endPoint: .trailing))
                .overlay(BKCupShape().stroke(Color.black.opacity(0.25), lineWidth: 1.5))
                .frame(width: s, height: s * 0.8)
                .offset(y: s * 0.02)
            Text(tool.glyph).font(luFont(s * 0.46, .black)).foregroundStyle(.white)
                .shadow(color: .black.opacity(0.35), radius: 1, y: 1)
                .offset(y: s * 0.06)
        }
        .frame(width: s * 1.7, height: s * 1.05)
        .offset(x: s * 0.2)
    }

    private var spoon: some View {
        let s = size
        return ZStack {
            Capsule().fill(LinearGradient(colors: [Color(hex: 0xe6eaee), Color(hex: 0x8d969f)], startPoint: .top, endPoint: .bottom))
                .frame(width: s * 1.1, height: s * 0.16)
                .offset(x: s * 0.62, y: -s * 0.05)
            Ellipse().fill(LinearGradient(colors: [Color(hex: 0xf2f4f6), Color(hex: 0x8d969f)], startPoint: .topLeading, endPoint: .bottomTrailing))
                .frame(width: s * 0.78, height: s * 0.5)
                .overlay(Ellipse().fill(Color(hex: fill)).padding(s * 0.08).offset(y: -s * 0.04))
                .overlay(Ellipse().stroke(Color(hex: 0x5d666f), lineWidth: 1.2))
        }
        .frame(width: s * 1.9, height: s * 0.8)
        .offset(x: -s * 0.25)
        .scaleEffect(1.15)
    }
}

private struct BKCupShape: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.minY))
        p.addLine(to: CGPoint(x: r.maxX, y: r.minY))
        p.addLine(to: CGPoint(x: r.maxX - r.width * 0.1, y: r.maxY - r.height * 0.18))
        p.addQuadCurve(to: CGPoint(x: r.minX + r.width * 0.1, y: r.maxY - r.height * 0.18),
                       control: CGPoint(x: r.midX, y: r.maxY + r.height * 0.12))
        p.closeSubpath()
        return p
    }
}

/// A cup amount drawn as cups for the recipe card: 1¾ → one full cup and a ¾ cup.
private struct BKAmountPicture: View {
    let amount: Int
    let color: UInt
    var body: some View {
        let whole = amount / bkCup, part = amount % bkCup
        HStack(spacing: 5) {
            ForEach(0..<whole, id: \.self) { _ in glyph(1) }
            if part > 0 { glyph(CGFloat(part) / CGFloat(bkCup)) }
        }
    }
    private func glyph(_ f: CGFloat) -> some View {
        ZStack(alignment: .bottom) {
            RoundedRectangle(cornerRadius: 5).fill(Color(hex: 0x3a4658))
            RoundedRectangle(cornerRadius: 4).fill(Color(hex: color)).frame(height: 40 * f)
                .overlay(alignment: .top) { Rectangle().fill(Color.black.opacity(0.25)).frame(height: f < 1 ? 1.5 : 0) }
            RoundedRectangle(cornerRadius: 5).stroke(Color(hex: 0x6a4a2a), lineWidth: 2)
        }
        .frame(width: 34, height: 40)
        .overlay(alignment: .trailing) {
            RoundedRectangle(cornerRadius: 3).stroke(Color(hex: 0x6a4a2a), lineWidth: 2).frame(width: 9, height: 18).offset(x: 8)
        }
        .padding(.trailing, 6)
    }
}

struct BKLayer: Identifiable {
    let id: String
    let color: UInt
    let speck: UInt?
    let tsp: Int
    let label: String
}

/// The smoky-glass mixing bowl: every scoop a layer you can count, the finished steps as batter
/// at the bottom. `reveal`: the layers are the right answer (outlined green).
private struct BKBowl: View {
    let layers: [BKLayer]
    let batter: [UInt]
    let capacity: Double
    let reveal: Bool
    let width: CGFloat, height: CGFloat

    var body: some View {
        let inner = height * 0.9
        let batterH = CGFloat(batter.count) * 9
        let usable = max(10, inner - batterH - 4)
        ZStack(alignment: .bottom) {
            BKBowlShape().fill(LinearGradient(colors: [Color(hex: 0x3a465a), Color(hex: 0x252d3b)], startPoint: .top, endPoint: .bottom))
            VStack(spacing: 0) {
                ForEach(layers.reversed()) { l in
                    let lh = max(3, usable * CGFloat(Double(l.tsp) / capacity))
                    ZStack {
                        Rectangle().fill(Color(hex: l.color))
                        if let sp = l.speck { BKSpeckle(color: sp, seed: l.id.hashValue) }
                        if lh >= 18 {
                            Text(l.label).font(luFont(min(18, lh * 0.6), .black))
                                .foregroundStyle(Color.black.opacity(0.55))
                        }
                    }
                    .frame(height: lh)
                    .overlay(alignment: .top) { Rectangle().fill(Color.white.opacity(0.75)).frame(height: 1.5) }
                    .overlay(alignment: .top) { reveal ? Rectangle().fill(Color(hex: Lu.mint)).frame(height: 3) : nil }
                    .transition(.move(edge: .top).combined(with: .opacity))
                }
                ForEach(Array(batter.enumerated().reversed()), id: \.offset) { _, c in
                    Rectangle().fill(Color(hex: c).opacity(0.85)).frame(height: 9)
                        .overlay(alignment: .top) { Rectangle().fill(Color.black.opacity(0.15)).frame(height: 1) }
                }
            }
            .frame(width: width, height: height, alignment: .bottom)
            .clipShape(BKBowlShape())
            .animation(.spring(response: 0.35, dampingFraction: 0.75), value: layers.map(\.id))
            // Glass sheen + rim
            BKBowlShape().stroke(Color.white.opacity(0.85), lineWidth: 4)
            BKBowlShape().stroke(Color(hex: 0x1a2030), lineWidth: 1.2)
            Ellipse().stroke(Color.white.opacity(0.7), lineWidth: 3)
                .frame(width: width, height: 16)
                .frame(maxHeight: .infinity, alignment: .top).offset(y: -8)
            Capsule().fill(Color.white.opacity(0.18)).frame(width: 10, height: height * 0.5)
                .rotationEffect(.degrees(18)).offset(x: -width * 0.36, y: -height * 0.35)
            // Foot
            Capsule().fill(Color(hex: 0x2a3344)).frame(width: width * 0.36, height: 10).offset(y: 6)
        }
        .frame(width: width, height: height)
        .shadow(color: .black.opacity(0.3), radius: 6, y: 4)
    }
}

private struct BKBowlShape: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        let w = r.width, h = r.height
        p.move(to: CGPoint(x: r.minX, y: r.minY))
        p.addLine(to: CGPoint(x: r.maxX, y: r.minY))
        p.addCurve(to: CGPoint(x: r.minX + w * 0.68, y: r.maxY),
                   control1: CGPoint(x: r.maxX, y: r.minY + h * 0.7), control2: CGPoint(x: r.minX + w * 0.86, y: r.maxY))
        p.addLine(to: CGPoint(x: r.minX + w * 0.32, y: r.maxY))
        p.addCurve(to: CGPoint(x: r.minX, y: r.minY),
                   control1: CGPoint(x: r.minX + w * 0.14, y: r.maxY), control2: CGPoint(x: r.minX, y: r.minY + h * 0.7))
        p.closeSubpath()
        return p
    }
}

/// Little dots so oats, berries and chips read as what they are.
private struct BKSpeckle: View {
    let color: UInt
    let seed: Int
    var body: some View {
        Canvas { ctx, size in
            var x = UInt64(bitPattern: Int64(seed)) | 1
            func rnd() -> CGFloat { x ^= x << 13; x ^= x >> 7; x ^= x << 17; return CGFloat(x % 1000) / 1000 }
            let n = Int(size.width * size.height / 140)
            for _ in 0..<n {
                let r = 1.5 + rnd() * 2.5
                ctx.fill(Path(ellipseIn: CGRect(x: rnd() * size.width, y: rnd() * size.height, width: r, height: r)), with: .color(Color(hex: color)))
            }
        }
    }
}

/// Ursa's dome oven (a Roman bakery oven like the ones at Pompeii): brick dome, arched mouth.
private struct BKOven: View {
    let glow: Bool
    let open: Bool
    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            ZStack(alignment: .bottom) {
                // Base
                RoundedRectangle(cornerRadius: 4).fill(Color(hex: 0x8a8070)).frame(width: w, height: h * 0.22)
                // Dome
                BKArch().fill(LinearGradient(colors: [Color(hex: 0xc0683e), Color(hex: 0x8a4428)], startPoint: .top, endPoint: .bottom))
                    .overlay(BKArch().stroke(Color(hex: 0x5a2a18), lineWidth: 2))
                    .overlay(
                        VStack(spacing: h * 0.11) { ForEach(0..<4, id: \.self) { _ in Rectangle().fill(Color(hex: 0x6a3420).opacity(0.5)).frame(height: 1.5) } }
                            .padding(.top, h * 0.12).clipShape(BKArch())
                    )
                    .frame(width: w * 0.92, height: h * 0.72)
                    .offset(y: -h * 0.2)
                // Mouth
                BKArch().fill(glow
                              ? AnyShapeStyle(RadialGradient(colors: [Color(hex: 0xffe08a), Color(hex: 0xff8a2a), Color(hex: 0x6a1a08)], center: .bottom, startRadius: 2, endRadius: w * 0.4))
                              : AnyShapeStyle(LinearGradient(colors: [Color(hex: 0x2a1208), Color(hex: open ? 0x8a3a12 : 0x4a2210)], startPoint: .top, endPoint: .bottom)))
                    .frame(width: w * 0.42, height: h * 0.3)
                    .offset(y: -h * 0.2)
                    .shadow(color: glow ? Color(hex: 0xff9a3a) : .clear, radius: glow ? 16 : 0)
                // Chimney
                Rectangle().fill(Color(hex: 0x8a4428)).frame(width: w * 0.14, height: h * 0.16)
                    .offset(x: w * 0.18, y: -h * 0.86)
                if glow || open {
                    Text("💨").font(.system(size: w * 0.2)).offset(x: w * 0.22, y: -h * 1.02).opacity(0.8)
                }
            }
            .frame(width: w, height: h, alignment: .bottom)
        }
    }
}

private struct BKArch: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.maxY))
        p.addLine(to: CGPoint(x: r.minX, y: r.minY + r.width / 2))
        p.addArc(center: CGPoint(x: r.midX, y: r.minY + r.width / 2), radius: r.width / 2,
                 startAngle: .degrees(180), endAngle: .degrees(0), clockwise: false)
        p.addLine(to: CGPoint(x: r.maxX, y: r.maxY))
        p.closeSubpath()
        return p
    }
}

/// The liquid's container: a bottle or a honey jar.
private struct BKHolder: View {
    let ing: BKIngredient
    var body: some View {
        ZStack {
            if ing.holder == "jar" {
                RoundedRectangle(cornerRadius: 18).fill(Color(hex: ing.color))
                    .overlay(RoundedRectangle(cornerRadius: 18).stroke(Color(hex: 0x8a5a10), lineWidth: 2))
                    .frame(width: 70, height: 66)
                    .overlay(Text("HONEY").font(luFont(11, .heavy)).foregroundStyle(Color(hex: 0x6a3a0e)))
                RoundedRectangle(cornerRadius: 4).fill(Color(hex: 0xd9a33a)).frame(width: 58, height: 12).offset(y: -36)
            } else {
                RoundedRectangle(cornerRadius: 12).fill(Color(hex: ing.color).opacity(0.95))
                    .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color(hex: 0x3a4658), lineWidth: 2.5))
                    .frame(width: 52, height: 80)
                    .overlay(Text(ing.name.uppercased()).font(luFont(11, .heavy)).foregroundStyle(Color(hex: 0x2f3e5a))
                        .lineLimit(1).fixedSize().rotationEffect(.degrees(-90)))
                RoundedRectangle(cornerRadius: 4).fill(Color(hex: ing.color))
                    .overlay(RoundedRectangle(cornerRadius: 4).stroke(Color(hex: 0x3a4658), lineWidth: 2.5))
                    .frame(width: 22, height: 26).offset(y: -50)
            }
        }
        .frame(width: 80, height: 90)
    }
}

/// The glass jug, smoked dark so milk and water show, with bright marks. `answer`: the right
/// line, shown in green after a miss.
private struct BKJug: View {
    let fill: CGFloat
    let color: UInt
    let capacity: Int, grid: Int
    let labels: Bool
    let answer: CGFloat?
    let width: CGFloat, height: CGFloat

    var body: some View {
        let inner = height - 16
        ZStack(alignment: .bottom) {
            RoundedRectangle(cornerRadius: 14).fill(LinearGradient(colors: [Color(hex: 0x33404f), Color(hex: 0x1f2834)], startPoint: .top, endPoint: .bottom))
                .frame(width: width, height: height)
            RoundedRectangle(cornerRadius: 10).fill(Color(hex: color))
                .overlay(RoundedRectangle(cornerRadius: 10).fill(LinearGradient(colors: [.white.opacity(0.3), .clear], startPoint: .top, endPoint: .bottom)))
                .frame(width: width - 16, height: max(0, inner * min(1.02, fill)))
                .padding(.bottom, 8)
                .animation(.linear(duration: 0.05), value: fill)
            RoundedRectangle(cornerRadius: 14).stroke(Color.white.opacity(0.85), lineWidth: 4)
                .frame(width: width, height: height)
            RoundedRectangle(cornerRadius: 20).stroke(Color(hex: 0x33404f), lineWidth: 10)
                .overlay(RoundedRectangle(cornerRadius: 20).stroke(Color.white.opacity(0.7), lineWidth: 2))
                .frame(width: 46, height: height * 0.5)
                .offset(x: width / 2 + 24, y: -height * 0.3)
            let n = capacity / grid
            ForEach(1...n, id: \.self) { i in
                let tw = i * grid
                let y = inner * CGFloat(tw) / CGFloat(capacity)
                let whole = tw % bkCup == 0, half = tw % 24 == 0
                HStack(spacing: 4) {
                    Spacer()
                    if labels || whole || half {
                        Text(mark(tw)).font(luFont(whole ? 18 : 15, .heavy)).foregroundStyle(Color(hex: 0x2a1a10))
                            .padding(.horizontal, 4).background(Capsule().fill(Color(hex: 0xffe7a8)))
                    }
                    Rectangle().fill(Color(hex: 0xffd27a)).frame(width: whole ? 44 : 28, height: whole ? 4 : 3)
                        .shadow(color: .black.opacity(0.5), radius: 0.5)
                }
                .frame(width: width - 8)
                .frame(height: 0)
                .offset(y: -(8 + y))
            }
            if let a = answer {
                HStack(spacing: 2) {
                    Rectangle().fill(Color(hex: Lu.mint)).frame(height: 6)
                    Text("◀︎").font(luFont(22)).foregroundStyle(Color(hex: Lu.mint))
                    AnswerMark(verdict: .right, size: 22)     // the right level, by shape too
                }
                .frame(width: width + 30)
                .frame(height: 0)
                .offset(x: 14, y: -(8 + inner * a))
                .transition(.opacity)
            }
        }
        .frame(width: width, height: height)
    }

    private func mark(_ tw: Int) -> String {
        let w = tw / bkCup, f = bkFracGlyph[tw % bkCup] ?? ""
        return w == 0 ? f : "\(w)\(f)"
    }
}
