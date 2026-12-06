import SwiftUI

// MARK: - Leo's Fountain  (Number Crunchers · fill)
//
// In a sunny courtyard a bronze lion-head spout (Leo) fills glass jugs. The order card says how
// full: ½, ¾, 2⁄3, 0.7, 40 % … DRAG up anywhere and Leo pours — the water follows your finger;
// drag down and it drains out of the jug's little tap. Nudge it until you think it's right, then
// tap SERVE. Close enough to the order: Leo grins and the jug sparkles. Off: a gold ribbon drops
// onto the jug at the right level and the water slides to it ("this is ¾"), so every miss shows
// the answer. There is no clock: the skill is knowing where ¾ (or 0.35, or 5⁄8) lives on the jug.
//
// (It used to be hold-to-pour, let go to stop — at the top that left a ±0.1 s window, a reflex
// test rather than a fractions one.)
//
// Strand: fractions as "how full" → thirds/fifths → decimals → percentages → equivalents →
// comparing two jugs → fraction / decimal arithmetic. Tuned off `d`:
//   • content kind via `tier` (halves & quarters with a ribbon at the target → marks only →
//     thirds/fifths/sixths → tenths as decimals → percentages → equivalent names → two jugs:
//     match Leo's little jug in other parts / fill to the bigger of two → sums & differences);
//   • each kind arrives WITH marks on the jug; they fade out ~2 levels after that kind came in (and
//     later lie in a DIFFERENT denominator, so it's estimation) — so a new kind never also loses
//     its marks at once;
//   • an older kind drawn as review at the top uses harder numbers of that kind (5⁄8 not 2⁄4,
//     0.35 not 0.5, 65 % not 50 %), so review never drops back to starting numbers;
//   • the "close enough" band narrows (±7 % of the jug → ±4 %).

// MARK: Content

private enum FPart: Hashable { case frac(Int, Int), txt(String), blank(Int) }   // blank(d) = "?⁄d"

private struct FOrder {
    var target: Double
    var parts: [FPart]
    var say: String
    var header = "FILL IT TO"
    var ribbon = false           // the target level is drawn on the jug (the very start)
    var marks = 0                // parts the jug's side is marked in (0 = no marks)
    var picture = false          // a little jug icon on the card shows the level
    var result: FPart? = nil     // the worked answer ("= 2⁄3"), shown on the ribbon after a miss
    var ref: FRef? = nil         // Leo's own little jug, to match
}

/// Leo's little jug: filled to `level`, marked in `marks` parts, its label under it.
private struct FRef { var level: Double; var marks: Int; var label: FPart }

/// n⁄d in lowest terms, as a card part.
private func fReduced(_ n: Int, _ d: Int) -> FPart {
    let g = fGcd(n, d)
    return .frac(n / g, d / g)
}

private func fGcd(_ a: Int, _ b: Int) -> Int { b == 0 ? a : fGcd(b, a % b) }
private func fLcm(_ a: Int, _ b: Int) -> Int { a / fGcd(a, b) * b }

private func fSay(_ n: Int, _ d: Int) -> String {
    let names = [2: "half", 3: "third", 4: "quarter", 5: "fifth", 6: "sixth", 7: "seventh", 8: "eighth", 9: "ninth", 10: "tenth",
                 12: "twelfth", 15: "fifteenth", 16: "sixteenth", 20: "twentieth", 25: "twenty-fifth"]
    let nums = ["zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven",
                "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen", "twenty"]
    let base = names[d] ?? "\(d)th"
    if n == 1 { return "one " + base }
    return (n < nums.count ? nums[n] : "\(n)") + " " + (base == "half" ? "halves" : base + "s")
}

/// A decimal the way it's read aloud: 0.75 → "zero point seven five" (not "point seventy-five").
private func fSayDec(_ x: Double) -> String {
    let digits = ["zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine"]
    let parts = fDec(x).split(separator: ".")
    let whole = parts.first.flatMap { Int($0) }.map { $0 < 10 ? digits[$0] : "\($0)" } ?? "zero"
    guard parts.count > 1 else { return whole }
    return whole + " point " + parts[1].compactMap { $0.wholeNumberValue }.map { digits[$0] }.joined(separator: " ")
}

private func fDec(_ x: Double) -> String {
    var s = String(format: "%.2f", x)
    while s.hasSuffix("0") { s.removeLast() }
    if s.hasSuffix(".") { s.removeLast() }
    return s
}

/// The value a single card part names (a fraction, "0.35", "40%").
private func fValue(_ p: FPart) -> Double? {
    switch p {
    case .frac(let n, let d): return Double(n) / Double(d)
    case .txt(let s):
        if s.hasSuffix("%"), let v = Double(s.dropLast()) { return v / 100 }
        return Double(s)
    case .blank: return nil
    }
}
private func fSayPart(_ p: FPart) -> String {
    switch p {
    case .frac(let n, let d): return fSay(n, d)
    case .txt(let s): return s.hasSuffix("%") ? "\(s.dropLast()) percent" : fSayDec(Double(s) ?? 0)
    case .blank(let d): return "how many " + (fSay(2, d).split(separator: " ").last.map(String.init) ?? "parts")
    }
}

// MARK: Model

@MainActor
private final class FountainModel: ArcadeModel {
    enum Stage { case ready, judging, done }

    @Published var order = FOrder(target: 0.5, parts: [.frac(1, 2)], say: "one half", ribbon: true, marks: 2, picture: true)
    @Published var stage: Stage = .ready
    @Published var water: Double = 0           // the level (0…1)
    @Published var good = false
    @Published var perfect = false
    @Published var showAnswer = false
    @Published var verdict = ""
    @Published var roundID = 0
    /// When the level last rose / fell (drives Leo's stream and the tap's drips).
    var lastRise = Date.distantPast
    var lastFall = Date.distantPast
    private var lastPourSound = Date.distantPast

    /// The "close enough" band, as a share of the jug.
    var tol: Double { ramp(0.07, 0.04, to: 9) }

    private var gen = 0

    /// About 75 s a level for a child: ~6 s a jug at I → 9.5 s by VI: 10, then 8 from IV (60–75 s).
    override func perLevel(_ level: Int) -> Int { level <= 3 ? 10 : 8 }

    init() { super.init(key: GameID.fountain.rawValue) }

    override func onBegin() { next() }

    private func later(_ t: Double, _ f: @escaping (FountainModel) -> Void) {
        let g = gen
        DispatchQueue.main.asyncAfter(deadline: .now() + t) { [weak self] in
            guard let self, self.gen == g, self.phase == .playing else { return }
            f(self)
        }
    }

    private func next() {
        gen += 1
        var o = makeOrder()
        var n = 0
        while abs(o.target - order.target) < 0.001 && n < 6 { o = makeOrder(); n += 1 }
        order = o
        water = 0; good = false; perfect = false; showAnswer = false; verdict = ""
        stage = .ready
        roundID += 1
        if d < 4 { sayOrder() }
    }

    func sayOrder() {
        let line = order.header == "FILL IT TO" ? "Fill it to " + order.say : order.say
        LibraryVoice.say(line, rate: 0.45)
    }

    /// The finger moved the level (drag up = Leo pours, drag down = the tap drains).
    func setLevel(_ v: Double) {
        guard phase == .playing, stage == .ready else { return }
        let nv = min(1, max(0, v))
        if nv > water + 0.0005 {
            lastRise = Date()
            if lastRise.timeIntervalSince(lastPourSound) > 0.45 { lastPourSound = lastRise; Sfx.play(.whoosh, volume: 0.22) }
        } else if nv < water - 0.0005 { lastFall = Date() }
        water = nv
    }

    var canServe: Bool { stage == .ready && water > 0.004 && phase == .playing }

    func serve() {
        guard canServe else { return }
        stage = .judging
        Haptics.tap(0.6)
        later(0.3) { $0.judge() }
    }

    private func judge() {
        let err = abs(water - order.target)
        if err <= tol + 1e-9 {
            good = true
            perfect = err <= tol * 0.35
            verdict = perfect ? "PERFECT!" : "LOVELY!"
            stage = .done
            Sfx.play(.sparkle)
            hit(points: perfect ? 2 : 1)
            later(1.3) { $0.next() }
        } else {
            good = false
            verdict = water > order.target ? "Too full!" : "Not enough!"
            stage = .done
            miss(reason: "Out of hearts!", delay: 2.6)
            later(0.4) { m in
                m.showAnswer = true
                withAnimation(.easeInOut(duration: 0.9)) { m.water = m.order.target }
                LibraryVoice.say(m.answerLine, rate: 0.48)
            }
            later(2.8) { m in if !m.dying { m.next() } }
        }
    }

    /// What a miss says aloud: the ANSWER, never the question read back — the card's own amount
    /// for a single amount ("This is six eighths"), else the worked result ("This is four tenths",
    /// the bigger one's name), else the level as a decimal.
    var answerLine: String {
        let o = order
        if o.parts.count == 1 { return "This is " + fSayPart(o.parts[0]) }
        if let r = o.result {
            return (o.header == "FILL TO THE BIGGER" ? "The bigger is " : "This is ") + fSayPart(r)
        }
        return "This is " + fSayDec(o.target)
    }

    override func botAct(correct: Bool) {
        guard stage == .ready else { return }
        // A slip misses by 1.8–3 tolerances, up or down at random — but only a way the jug has room
        // for (clamped near the brim or the bottom, it would land back inside the tolerance).
        let off = tol * Double.random(in: 1.8...3)
        let ways = [1.0, -1.0].filter { order.target + $0 * off <= 0.99 && order.target + $0 * off >= 0.01 }
        let aim = correct ? order.target + Double.random(in: -0.3...0.3) * tol
                          : order.target + (ways.randomElement() ?? (order.target < 0.5 ? 1 : -1)) * off
        setLevel(min(0.99, max(0.01, aim)))
        serve()
    }

    // MARK: Orders

    private func makeOrder() -> FOrder {
        func r(_ a: Int, _ b: Int) -> Int { Int.random(in: a...b) }
        let starts: [Double] = [1, 2, 3, 4.2, 5.2, 6.2, 7.0, 7.8]
        let k = tier(starts, keep: 0.15)
        // The jug's side marks fade out ~2 levels after this kind arrived (never with it).
        let marksGone = chance(1, from: starts[k] + 2, to: starts[k] + 4)
        // Review at the top: an old kind comes back with that kind's HARDER numbers. Those harder
        // numbers are new content in their own right, so THEY keep their marks until ~1.2 levels
        // after they start arriving.
        let hardFrom = starts[k] + 2.5
        let hard = chance(1, from: hardFrom, to: starts[k] + 4)
        let hardMarksGone = chance(1, from: hardFrom + 1.2, to: hardFrom + 3)
        switch k {
        case 0:   // halves and quarters, with a ribbon at the level
            if hard { return eighths(marksGone: hardMarksGone) }
            let (n, dd) = [(1, 2), (1, 4), (3, 4), (1, 2)].randomElement()!
            return FOrder(target: Double(n) / Double(dd), parts: [.frac(n, dd)], say: fSay(n, dd),
                          ribbon: d < 1.8, marks: marksGone ? 0 : dd, picture: d < 2.6)
        case 1:   // halves & quarters (and 2⁄4), marks only
            if hard { return eighths(marksGone: hardMarksGone) }
            let (n, dd) = [(1, 2), (1, 4), (3, 4), (2, 4)].randomElement()!
            return FOrder(target: Double(n) / Double(dd), parts: [.frac(n, dd)], say: fSay(n, dd),
                          marks: marksGone ? 0 : 4, picture: d < 2.6)
        case 2:   // thirds & fifths, then sixths & eighths; at the top ninths, tenths, twelfths
            // sixths & eighths from 3.8, so they've had 1.2 levels with marks before marks fade (5)
            let dens = hard ? [6, 8, 9, 10, 12] : (d < 3.8 ? [3, 5] : [3, 5, 6, 8])
            let gone = hard ? hardMarksGone : marksGone
            let dd = dens.randomElement()!
            var n = r(1, dd - 1)
            while fGcd(n, dd) != 1 || (hard && n == 1) { n = r(1, dd - 1) }
            return FOrder(target: Double(n) / Double(dd), parts: [.frac(n, dd)], say: fSay(n, dd),
                          marks: gone ? (chance(1, from: 5, to: 7) ? [4, 10].filter { $0 != dd }.randomElement()! : 0) : dd)
        case 3:   // decimals: tenths, then hundredths in fives
            let hundredths = hard || chance(0.5, from: 5.5, to: 7)
            let t = hundredths ? Double(r(1, 9) * 10 + 5) / 100 : Double(r(1, 9)) / 10
            // hundredths arrive from 5.5: their marks (in twentieths) stay until 6.7
            let gone = hundredths ? chance(1, from: 6.7, to: 8.5) : marksGone
            return FOrder(target: t, parts: [.txt(fDec(t))], say: fSayDec(t), marks: gone ? 0 : (hundredths ? 20 : 10))
        case 4:   // percentages: tens and quarters, then any five
            let p = hard ? [15, 35, 45, 55, 65, 85, 95, 5].randomElement()! : [10, 20, 25, 30, 40, 50, 60, 70, 75, 80, 90].randomElement()!
            return FOrder(target: Double(p) / 100, parts: [.txt("\(p)%")], say: "\(p) percent",
                          marks: (hard ? hardMarksGone : marksGone) ? 0 : (p % 10 == 0 ? 10 : (p % 25 == 0 ? 4 : 20)))
        case 5:   // equivalent names: 6⁄8 on a jug marked in quarters
            let base = [(1, 2), (1, 3), (2, 3), (1, 4), (3, 4), (2, 5), (3, 5), (4, 5)].randomElement()!
            let m = hard ? r(3, 5) : r(2, 3)
            let n = base.0 * m, dd = base.1 * m
            return FOrder(target: Double(base.0) / Double(base.1), parts: [.frac(n, dd)], say: fSay(n, dd),
                          marks: (hard ? hardMarksGone : marksGone) ? 0 : base.1, result: .frac(base.0, base.1))
        case 6:   // two jugs: match Leo's little jug, or fill to the bigger of two amounts
            return Bool.random() ? matchJug(hard: hard, marksGone: hardMarksGone) : bigger(hard: hard, marksGone: hard ? hardMarksGone : marksGone)
        default:  // arithmetic
            switch r(0, 3) {
            case 0:   // a/b + c/d
                let pairs = [((1, 2), (1, 4)), ((1, 3), (1, 3)), ((1, 4), (1, 4)), ((1, 3), (1, 6)), ((1, 2), (1, 3)),
                             ((1, 4), (1, 2)), ((2, 5), (1, 5)), ((1, 6), (1, 2)), ((1, 8), (1, 2)), ((1, 4), (1, 3)),
                             ((3, 8), (1, 4)), ((1, 5), (1, 2))]
                let (a, b) = pairs.randomElement()!
                let t = Double(a.0) / Double(a.1) + Double(b.0) / Double(b.1)
                let lcm = fLcm(a.1, b.1)
                return FOrder(target: t, parts: [.frac(a.0, a.1), .txt("+"), .frac(b.0, b.1)],
                              say: fSay(a.0, a.1) + " plus " + fSay(b.0, b.1), marks: marksGone ? 0 : lcm,
                              result: fReduced(a.0 * (lcm / a.1) + b.0 * (lcm / b.1), lcm))
            case 1:   // 1 − a/b
                let (n, dd) = [(1, 3), (1, 4), (3, 4), (2, 5), (1, 6), (3, 8), (5, 8), (3, 10)].randomElement()!
                return FOrder(target: 1 - Double(n) / Double(dd), parts: [.txt("1 −"), .frac(n, dd)],
                              say: "one minus " + fSay(n, dd), marks: marksGone ? 0 : dd, result: fReduced(dd - n, dd))
            case 2:   // a fraction of a fraction
                let (a, b) = [((1, 2), (1, 2)), ((1, 2), (3, 4)), ((2, 3), (3, 4)), ((1, 3), (3, 4)), ((1, 2), (4, 5)),
                              ((3, 4), (2, 3)), ((1, 2), (2, 3))].randomElement()!
                let t = Double(a.0 * b.0) / Double(a.1 * b.1)
                return FOrder(target: t, parts: [.frac(a.0, a.1), .txt("of"), .frac(b.0, b.1)],
                              say: fSay(a.0, a.1) + " of " + fSay(b.0, b.1), marks: marksGone || a.1 * b.1 > 12 ? 0 : a.1 * b.1,
                              result: fReduced(a.0 * b.0, a.1 * b.1))
            default:  // decimals sum
                let a = Double(r(1, 4)) / 10, b = Double(r(1, 9)) * 0.05
                let t = ((a + b) * 100).rounded() / 100
                return FOrder(target: t, parts: [.txt(fDec(a)), .txt("+"), .txt(fDec(b))],
                              say: fSayDec(a) + " plus " + fSayDec(b), marks: marksGone ? 0 : 20, result: .txt(fDec(t)))
            }
        }
    }

    private func eighths(marksGone: Bool) -> FOrder {
        let n = [1, 3, 5, 7].randomElement()!
        return FOrder(target: Double(n) / 8, parts: [.frac(n, 8)], say: fSay(n, 8), marks: marksGone ? 0 : 8)
    }

    /// Leo's little jug holds a/b (it's labelled); yours is marked in OTHER parts — fill yours just
    /// as full: 2⁄3 = ?⁄6. At the top the label may be a decimal or a percent, and your jug unmarked.
    private func matchJug(hard: Bool, marksGone: Bool) -> FOrder {
        let base = [(1, 2), (1, 3), (2, 3), (1, 4), (3, 4), (2, 5), (3, 5), (4, 5), (1, 5)].randomElement()!
        let m = base.1 == 2 ? [3, 4, 5].randomElement()! : (base.1 == 5 ? 2 : [2, 3].randomElement()!)
        let big = base.1 * m
        let t = Double(base.0) / Double(base.1)
        var label = FPart.frac(base.0, base.1)
        if hard && (base.1 == 2 || base.1 == 4 || base.1 == 5) && Bool.random() {
            let pct = Int((t * 100).rounded())
            label = Bool.random() ? .txt("\(pct)%") : .txt(fDec(t))
        }
        return FOrder(target: t, parts: [label, .txt("="), .blank(big)],
                      say: "Make your jug as full as Leo's: " + fSayPart(label) + " is how many " + (fSay(2, big).split(separator: " ").last.map(String.init) ?? "") + "?",
                      header: "MATCH LEO'S LITTLE JUG", marks: hard && marksGone ? 0 : big,
                      result: .frac(base.0 * m, big), ref: FRef(level: t, marks: base.1, label: label))
    }

    /// Fill to the bigger of two amounts (fractions; at the top a fraction against a decimal or %).
    private func bigger(hard: Bool, marksGone: Bool) -> FOrder {
        let fr = [(1, 2), (1, 3), (2, 3), (1, 4), (3, 4), (2, 5), (3, 5), (4, 5), (3, 8), (5, 8), (5, 6), (1, 6), (7, 10), (3, 10)]
        for _ in 0..<60 {
            let a = fr.randomElement()!
            var bPart: FPart
            if hard && Bool.random() {
                let v = [0.3, 0.45, 0.55, 0.6, 0.7, 0.8, 0.35, 0.65].randomElement()!
                bPart = Bool.random() ? .txt(fDec(v)) : .txt("\(Int((v * 100).rounded()))%")
            } else {
                let b = fr.randomElement()!
                bPart = .frac(b.0, b.1)
            }
            let aPart = FPart.frac(a.0, a.1)
            guard let av = fValue(aPart), let bv = fValue(bPart) else { continue }
            // Far enough apart to tell by the level, close enough to need thought.
            guard abs(av - bv) > tol * 1.6, abs(av - bv) < 0.3 else { continue }
            let parts = Bool.random() ? [aPart, .txt("or"), bPart] : [bPart, .txt("or"), aPart]
            let win = av > bv ? aPart : bPart
            let dens = [aPart, bPart].compactMap { p -> Int? in if case .frac(_, let d) = p { return d }; return nil }
            let l = dens.reduce(1) { fLcm($0, $1) }
            return FOrder(target: max(av, bv), parts: parts,
                          say: "The bigger: " + fSayPart(parts[0]) + " or " + fSayPart(parts[2]),
                          header: "FILL TO THE BIGGER", marks: marksGone || l > 12 || dens.count < 2 ? 0 : l, result: win)
        }
        return eighths(marksGone: marksGone)
    }

    #if DEBUG
    /// LUDUS_SELFCHECK: every order at every difficulty names a level that really is its target
    /// (fractions, decimals, percents, sums, "of", matches and "the bigger" all re-evaluated from
    /// the card), sits inside the jug, and its worked answer equals the target.
    static func selfCheck() {
        let m = FountainModel()
        var problems: [String] = [], count = 0
        var kinds: [String: Int] = [:]
        for step in 0..<54 {                       // d = 1, 1⅙, 1⅓ … 9⅚: fractional difficulties too
            let lv = 1 + step / 6
            m.startLevel = lv; m.level = lv; m.progress = step % 6 * m.perLevel(lv) / 6
            for _ in 0..<100 {
                let o = m.makeOrder(); count += 1
                kinds[o.header, default: 0] += 1
                var v: Double?
                let p = o.parts
                if p.count == 1 { v = fValue(p[0]) }
                else if p.count == 3, case .txt(let op) = p[1] {
                    switch op {
                    case "+": if let a = fValue(p[0]), let b = fValue(p[2]) { v = a + b }
                    case "of": if let a = fValue(p[0]), let b = fValue(p[2]) { v = a * b }
                    case "or": if let a = fValue(p[0]), let b = fValue(p[2]) { v = max(a, b); if abs(a - b) <= m.tol { problems.append("too close \(p)") } }
                    case "=": v = fValue(p[0]); if let r = o.ref, abs(r.level - (v ?? -1)) > 1e-9 { problems.append("ref \(p)") }
                        if case .blank(let d) = p[2], let rr = o.result, case .frac(let n, let dd) = rr, dd != d || abs(Double(n) / Double(dd) - o.target) > 1e-9 { problems.append("blank \(p)") }
                    default: break
                    }
                } else if p.count == 2, case .txt("1 −") = p[0], let b = fValue(p[1]) { v = 1 - b }
                guard let val = v else { problems.append("unchecked \(p)"); continue }
                if abs(val - o.target) > 1e-6 { problems.append("\(p) = \(val) ≠ \(o.target)") }
                if o.target <= 0.02 || o.target > 1 { problems.append("out of jug \(o.target)") }
                if let r = o.result, let rv = fValue(r), abs(rv - o.target) > 1e-6 { problems.append("result \(r) ≠ \(o.target)") }
                if o.marks == 1 || o.marks > 20 { problems.append("marks \(o.marks)") }
                if o.say.isEmpty { problems.append("say") }
                // every fraction is spoken with a real name ("twenty-fifths", not "25ths")
                for part in o.parts + [o.result].compactMap({ $0 }) {
                    if case .frac(let n, let dd) = part, fSay(n, dd).contains(where: \.isNumber) { problems.append("unnamed \(n)/\(dd)") }
                }
                // the miss line speaks the answer, not the question
                m.order = o
                let line = m.answerLine
                if line.contains("Make") || line.contains(" or ") || line.contains(" plus ") || line.contains(" of ") || line.contains("minus") {
                    problems.append("miss line reads the question: \(line)")
                }
            }
        }
        print("FOUNTAIN SELFCHECK orders=\(count) kinds=\(kinds) problems=\(problems.count) \(Array(Set(problems)).prefix(6))"); fflush(stdout)
    }
    #endif
}

// MARK: - View

struct TempleFountainView: View {
    let onClose: () -> Void
    @StateObject private var model = FountainModel()

    var body: some View {
        ArcadeShell(model: model,
                    spec: GameID.fountain.spec ?? GameSpec(title: "Leo's Fountain", mechanic: "fill", premise: "", game: .fountain),
                    accent: Lu.sky, onClose: { LibraryVoice.stop(); onClose() },
                    backdrop: { Courtyard() }) {
            FountainPlay(model: model)
        }
        .onDisappear { LibraryVoice.stop() }
        #if DEBUG
        .onAppear { if ProcessInfo.processInfo.environment["LUDUS_SELFCHECK"] != nil { FountainModel.selfCheck() } }
        #endif
    }
}

/// A sunny courtyard: blue sky, a stone wall with ivy, a terracotta roof edge, the fountain basin.
private struct Courtyard: View {
    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            ZStack(alignment: .topLeading) {
                LinearGradient(colors: [Color(hex: 0x5aa3d8), Color(hex: 0xb5dcf0)], startPoint: .top, endPoint: .bottom)
                // Roof tiles, all the way across however wide the screen is.
                HStack(spacing: 0) {
                    ForEach(0..<(Int(w / 30) + 2), id: \.self) { _ in
                        Capsule().fill(LinearGradient(colors: [Color(hex: 0xd2704a), Color(hex: 0x9a4426)], startPoint: .top, endPoint: .bottom))
                            .frame(width: 30, height: 30)
                    }
                }
                .frame(width: w, alignment: .leading)
                .offset(y: h * 0.15)
                // Stone wall
                Canvas { ctx, sz in
                    let top = sz.height * 0.18
                    ctx.fill(Path(CGRect(x: 0, y: top, width: sz.width, height: sz.height - top)), with: .color(Color(hex: 0xd9c9a6)))
                    var y = top, row = 0
                    let bh: CGFloat = 34
                    while y < sz.height {
                        var x: CGFloat = row % 2 == 0 ? -20 : -50
                        while x < sz.width {
                            let shade: Double = 0.06 * Double((Int(x) / 60 + row) % 3)
                            ctx.fill(Path(roundedRect: CGRect(x: x + 2, y: y + 2, width: 60 - 4, height: bh - 4), cornerRadius: 4),
                                     with: .color(Color(hex: 0xe8dbbb).opacity(1 - shade)))
                            x += 60
                        }
                        y += bh; row += 1
                    }
                }
                // Ivy down the sides
                ForEach(0..<9) { i in
                    Text("🌿").font(.system(size: 26)).rotationEffect(.degrees(Double(i * 40)))
                        .position(x: i % 2 == 0 ? 14 : 30, y: h * 0.2 + CGFloat(i) * 28)
                    Text("🌿").font(.system(size: 24)).rotationEffect(.degrees(Double(-i * 35)))
                        .position(x: w - (i % 2 == 0 ? 16 : 32), y: h * 0.22 + CGFloat(i) * 26)
                }
                // Basin
                RoundedRectangle(cornerRadius: 18)
                    .fill(LinearGradient(colors: [Color(hex: 0xcfc6b3), Color(hex: 0x9b927f)], startPoint: .top, endPoint: .bottom))
                    .frame(width: w * 0.9, height: h * 0.16)
                    .position(x: w / 2, y: h * 0.86)
                RoundedRectangle(cornerRadius: 10)
                    .fill(LinearGradient(colors: [Color(hex: 0x4d9cc9), Color(hex: 0x2f6f99)], startPoint: .top, endPoint: .bottom))
                    .frame(width: w * 0.8, height: 22)
                    .position(x: w / 2, y: h * 0.795)
                Capsule().fill(Color(hex: 0xe9e2d1)).frame(width: w * 0.94, height: 16).position(x: w / 2, y: h * 0.78)
            }
        }
    }
}

private struct FountainPlay: View {
    @ObservedObject var model: FountainModel
    @State private var dragFrom: Double?

    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            let two = model.order.ref != nil
            let jugW = min(150, w * 0.38), jugH = min(250, h * 0.3)
            let jugBottom = h * 0.76
            let jugCX = two ? w * 0.64 : w / 2
            let jugRect = CGRect(x: jugCX - jugW / 2, y: jugBottom - jugH, width: jugW, height: jugH)
            let mouth = CGPoint(x: jugCX, y: jugRect.minY - 64)
            // Leo's little jug: shorter and narrower, so matching it takes the fraction, not the eye.
            let refRect = CGRect(x: w * 0.2 - jugW * 0.33, y: jugBottom - jugH * 0.62, width: jugW * 0.66, height: jugH * 0.62)

            ZStack(alignment: .topLeading) {
                // Drag anywhere: up pours, down drains. The level follows the finger 1:1 with the jug.
                Color.clear.contentShape(Rectangle())
                    .gesture(DragGesture(minimumDistance: 0)
                        .onChanged { v in
                            guard model.stage == .ready else { return }
                            if dragFrom == nil { dragFrom = model.water; Haptics.light() }
                            model.setLevel((dragFrom ?? 0) - Double(v.translation.height / jugRect.height))
                        }
                        .onEnded { _ in dragFrom = nil })
                    // VoiceOver: the jug is adjustable — swipe up to pour, down to drain.
                    .accessibilityElement()
                    .accessibilityLabel("Water jug")
                    .accessibilityValue("\(Int((model.water * 100).rounded())) percent full")
                    .accessibilityHint("Swipe up to pour, down to drain, then press Serve")
                    .accessibilityAdjustableAction { dir in
                        guard model.stage == .ready else { return }
                        model.setLevel(model.water + (dir == .increment ? 0.05 : -0.05))
                    }

                // The order card sits just under the HUD row (not under the pills).
                VStack(spacing: 0) {
                    HUDSpace(58)
                    orderCard.frame(width: w - 28)
                    Spacer(minLength: 0)
                }
                .frame(width: w, height: h)

                TimelineView(.animation(minimumInterval: 1 / 30, paused: model.phase != .playing)) { tl in
                    let lv = model.water
                    let t = tl.date.timeIntervalSinceReferenceDate
                    let pouring = tl.date.timeIntervalSince(model.lastRise) < 0.18
                    let draining = tl.date.timeIntervalSince(model.lastFall) < 0.25
                    ZStack(alignment: .topLeading) {
                        if pouring {
                            Stream(t: t)
                                .frame(width: 16, height: max(0, jugRect.maxY - jugRect.height * CGFloat(min(1, lv)) - mouth.y - 10))
                                .position(x: mouth.x, y: (mouth.y + 10 + jugRect.maxY - jugRect.height * CGFloat(min(1, lv))) / 2)
                        }
                        if let r = model.order.ref {
                            Jug(level: r.level, t: t + 1.3, order: FOrder(target: r.level, parts: [], say: "", marks: r.marks),
                                showRibbon: false, answerLabel: false, glow: false, draining: false)
                                .frame(width: refRect.width, height: refRect.height)
                                .position(x: refRect.midX, y: refRect.midY)
                            refTag(r.label).position(x: refRect.midX, y: refRect.maxY + 24)
                        }
                        Jug(level: lv, t: t, order: model.order, showRibbon: model.order.ribbon || model.showAnswer,
                            answerLabel: model.showAnswer, glow: model.good, draining: draining)
                            .frame(width: jugRect.width, height: jugRect.height)
                            .position(x: jugRect.midX, y: jugRect.midY)
                        LionSpout(open: pouring, mood: mood)
                            .position(x: mouth.x, y: mouth.y - 23)
                    }
                }
                .allowsHitTesting(false)

                verdict.position(x: jugRect.midX, y: jugRect.minY + 34).allowsHitTesting(false)

                serveBar.position(x: w / 2, y: h - 52)
            }
        }
    }

    private var mood: LionSpout.Mood {
        switch model.stage {
        case .done: return model.good ? .happy : .oops
        default: return .idle
        }
    }

    private func refTag(_ p: FPart) -> some View {
        HStack(spacing: 4) {
            Text("🦁").font(.system(size: 16))
            partView(p, size: 18)
        }
        .padding(.horizontal, 8).padding(.vertical, 4)
        .background(RoundedRectangle(cornerRadius: 8).fill(Color(hex: 0xf8f3e6)))
        .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color(hex: 0x2f6f99), lineWidth: 2))
        .fixedSize()
    }

    @ViewBuilder private func partView(_ part: FPart, size: CGFloat) -> some View {
        switch part {
        case .frac(let n, let d): FracView(n: n, d: d, size: size)
        case .blank(let d): FracView(n: nil, d: d, size: size)
        case .txt(let s):
            let op = ["+", "=", "or", "of", "1 −"].contains(s)
            Text(s).font(op ? luFont(size * 0.8, .heavy) : luSerif(size * 1.15, .black)).foregroundStyle(Color(hex: 0x14283a))
                .lineLimit(1).minimumScaleFactor(0.7).fixedSize()
        }
    }

    private var orderCard: some View {
        HStack(spacing: 12) {
            VStack(spacing: 2) {
                Text(model.order.header).font(luFont(13, .heavy)).tracking(2).foregroundStyle(Color(hex: 0x2c4a63))
                HStack(spacing: 10) {
                    ForEach(Array(model.order.parts.enumerated()), id: \.offset) { _, part in partView(part, size: 34) }
                    if model.order.picture { MiniJug(fill: model.order.target).frame(width: 30, height: 46) }
                }
            }
            .frame(maxWidth: .infinity)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(model.order.say)
            LibrarySpeakerButton(size: 46) { model.sayOrder() }
        }
        .padding(.horizontal, 16).padding(.vertical, 10)
        .background(RoundedRectangle(cornerRadius: 16).fill(LinearGradient(colors: [Color(hex: 0xf8f3e6), Color(hex: 0xe3d7b8)], startPoint: .top, endPoint: .bottom))
            .shadow(color: .black.opacity(0.25), radius: 0, x: 0, y: 4))
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(hex: 0x2f6f99), lineWidth: 3))
        .id(model.roundID)
        .motionSafeTransition(.scale(scale: 0.9).combined(with: .opacity))
        .animation(.spring(response: 0.35, dampingFraction: 0.7), value: model.roundID)
    }

    @ViewBuilder private var verdict: some View {
        if model.stage == .done {
            Text((model.good ? "✓ " : "✗ ") + model.verdict)
                .font(luFont(28)).foregroundStyle(Color(hex: model.good ? Lu.gold : 0xffffff))
                .shadow(color: .black.opacity(0.5), radius: 0, x: 2, y: 2)
                .padding(.horizontal, 14).padding(.vertical, 4)
                .background(Capsule().fill(Color.black.opacity(model.good ? 0 : 0.35)))
                .motionSafeTransition(.scale(scale: 0.4).combined(with: .opacity))
        }
    }

    /// "↕ drag to fill" until there's water, then the SERVE button.
    private var serveBar: some View {
        HStack(spacing: 12) {
            HStack(spacing: 6) {
                Image(systemName: "arrow.up.and.down").font(.system(size: 18, weight: .heavy))
                Text(model.water > 0.004 ? "nudge" : "drag up to fill").font(luFont(16, .heavy))
            }
            .foregroundStyle(Color(hex: 0x2b2216))
            .padding(.horizontal, 14).frame(height: 52)
            .background(Capsule().fill(Color(hex: 0xf3ead6).opacity(0.92)))
            .allowsHitTesting(false)
            Button { model.serve() } label: {
                HStack(spacing: 8) {
                    Text("🏺").font(.system(size: 22))
                    Text("SERVE").font(luFont(24))
                }
                .foregroundStyle(Color(hex: Lu.inkDark))
                .padding(.horizontal, 24).frame(height: 58)
                .background(Capsule().fill(LinearGradient(colors: [Color(hex: 0xffe08a), Color(hex: Lu.gold)], startPoint: .top, endPoint: .bottom))
                    .shadow(color: .black.opacity(0.3), radius: 0, x: 0, y: 4))
                .overlay(Capsule().stroke(Color(hex: 0x9c7b33), lineWidth: 3))
            }
            .buttonStyle(.plain)
            .disabled(!model.canServe)
            .opacity(model.canServe ? 1 : 0.45)
        }
        .opacity(model.stage == .ready ? 1 : 0)
        .animation(.easeOut(duration: 0.2), value: model.canServe)
    }
}

/// A stacked fraction: numerator (or a "?" box) over a bar over denominator.
private struct FracView: View {
    let n: Int?, d: Int
    var size: CGFloat = 34
    var color = Color(hex: 0x14283a)
    var body: some View {
        VStack(spacing: 1) {
            if let n { Text("\(n)").font(luSerif(size, .black)) }
            else {
                Text("?").font(luSerif(size * 0.85, .black)).frame(width: size * 0.9, height: size * 1.05)
                    .background(RoundedRectangle(cornerRadius: 5).stroke(color, style: StrokeStyle(lineWidth: 2, dash: [4, 3])))
            }
            Capsule().frame(width: size * ((n ?? 0) > 9 || d > 9 ? 1.25 : 0.8), height: max(3, size * 0.09))
            Text("\(d)").font(luSerif(size, .black))
        }
        .foregroundStyle(color)
        .fixedSize()
    }
}

/// A tiny jug pictogram filled to a level (the picture hint).
private struct MiniJug: View {
    let fill: Double
    var body: some View {
        GeometryReader { g in
            ZStack(alignment: .bottom) {
                RoundedRectangle(cornerRadius: 5).fill(Color.white.opacity(0.6))
                Rectangle().fill(Color(hex: 0x3b8fd0)).frame(height: g.size.height * CGFloat(fill))
            }
            .clipShape(RoundedRectangle(cornerRadius: 5))
            .overlay(RoundedRectangle(cornerRadius: 5).stroke(Color(hex: 0x2c4a63), lineWidth: 2))
        }
    }
}

/// The falling stream of water, gently wobbling.
private struct Stream: View {
    let t: Double
    var body: some View {
        GeometryReader { g in
            let h = g.size.height, w = g.size.width
            Path { p in
                p.move(to: CGPoint(x: w * 0.25, y: 0))
                for i in 0...12 {
                    let y = h * CGFloat(i) / 12
                    p.addLine(to: CGPoint(x: w * 0.2 + CGFloat(sin(t * 18 + Double(i))) * 1.5, y: y))
                }
                for i in (0...12).reversed() {
                    let y = h * CGFloat(i) / 12
                    p.addLine(to: CGPoint(x: w * 0.8 + CGFloat(sin(t * 16 + Double(i) * 1.3)) * 1.5, y: y))
                }
                p.closeSubpath()
            }
            .fill(LinearGradient(colors: [Color(hex: 0xbfe6ff), Color(hex: 0x4ea6e0)], startPoint: .leading, endPoint: .trailing))
        }
    }
}

/// The glass jug: water with a wavy top, side marks, the gold ribbon (answer), and a tag.
private struct Jug: View {
    let level: Double
    let t: Double
    let order: FOrder
    let showRibbon: Bool
    let answerLabel: Bool
    let glow: Bool
    let draining: Bool

    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            let inner = CGRect(x: 8, y: 0, width: w - 16, height: h - 8)
            let lv = CGFloat(min(1, max(0, level)))
            let waterTop = inner.maxY - inner.height * lv
            ZStack(alignment: .topLeading) {
                // glass back
                RoundedRectangle(cornerRadius: 16).fill(Color.white.opacity(0.22))
                // water
                Wave(top: waterTop, t: t, calm: lv <= 0.001)
                    .fill(LinearGradient(colors: [Color(hex: 0x7cc6f2), Color(hex: 0x2a78b8)], startPoint: .top, endPoint: .bottom))
                    .clipShape(RoundedRectangle(cornerRadius: 14).inset(by: 6))
                // marks
                if order.marks > 1 {
                    ForEach(1..<order.marks, id: \.self) { i in
                        let y = inner.maxY - inner.height * CGFloat(i) / CGFloat(order.marks)
                        Rectangle().fill(Color(hex: 0x14283a).opacity(0.7)).frame(width: 18, height: 3)
                            .position(x: w - 14, y: y)
                    }
                }
                // ribbon at the target
                if showRibbon {
                    let y = inner.maxY - inner.height * CGFloat(order.target)
                    ZStack {
                        Rectangle().fill(Color(hex: Lu.gold)).frame(width: w + 20, height: 6)
                        if answerLabel {
                            answerTag.offset(x: w / 2 + 34)
                        }
                    }
                    .position(x: w / 2, y: y)
                    .shadow(color: .black.opacity(0.3), radius: 0, x: 0, y: 2)
                    .transition(.opacity)
                }
                // glass front + rim
                RoundedRectangle(cornerRadius: 16).stroke(Color.white.opacity(0.85), lineWidth: 5)
                Capsule().fill(Color.white.opacity(0.45)).frame(width: 8, height: h * 0.6).position(x: 18, y: h * 0.42)
                Capsule().fill(Color(hex: 0xe9e2d1)).frame(width: w + 12, height: 12).position(x: w / 2, y: 0)
                // The little bronze tap at the foot (drag down: it drips the water out).
                Capsule().fill(Color(hex: 0xb7832e)).frame(width: 16, height: 7).position(x: w + 4, y: h - 22)
                Circle().fill(Color(hex: 0x8f5f1f)).frame(width: 7).position(x: w + 11, y: h - 19)
                if draining {
                    ForEach(0..<3) { i in
                        let f = CGFloat((t * 2.2 + Double(i) / 3).truncatingRemainder(dividingBy: 1))
                        Circle().fill(Color(hex: 0x7cc6f2)).frame(width: 7, height: 9)
                            .position(x: w + 11, y: h - 14 + f * 34)
                            .opacity(Double(1 - f))
                    }
                }
            }
            .shadow(color: glow ? Color(hex: Lu.gold).opacity(0.9) : .clear, radius: glow ? 16 : 0)
        }
    }

    private var answerTag: some View {
        Group {
            if let r = order.result {
                switch r {
                case .frac(let n, let d):
                    HStack(spacing: 3) {
                        Text("=").font(luFont(15, .heavy)).foregroundStyle(Color(hex: 0x14283a))
                        FracView(n: n, d: d, size: 16)
                    }
                case .txt(let s): Text("= " + s).font(luFont(15, .heavy)).foregroundStyle(Color(hex: 0x14283a))
                case .blank: EmptyView()
                }
            } else if order.parts.count == 1, case .frac(let n, let d) = order.parts[0] {
                FracView(n: n, d: d, size: 16)
            } else if order.parts.count == 1, case .txt(let s) = order.parts[0] {
                Text(s).font(luFont(17, .heavy)).foregroundStyle(Color(hex: 0x14283a))
            } else {
                Text("= " + fDec(order.target)).font(luFont(15, .heavy)).foregroundStyle(Color(hex: 0x14283a))
            }
        }
        .padding(.horizontal, 6).padding(.vertical, 3)
        .background(RoundedRectangle(cornerRadius: 6).fill(Color(hex: Lu.gold)))
        .fixedSize()
    }
}

private struct Wave: Shape {
    var top: CGFloat
    let t: Double
    let calm: Bool
    func path(in r: CGRect) -> Path {
        var p = Path()
        guard !calm else { return p }
        p.move(to: CGPoint(x: r.minX, y: r.maxY))
        for i in 0...20 {
            let x = r.width * CGFloat(i) / 20
            let y = top + CGFloat(sin(t * 4 + Double(i) * 0.7)) * 2.5
            p.addLine(to: CGPoint(x: x, y: y))
        }
        p.addLine(to: CGPoint(x: r.maxX, y: r.maxY))
        p.closeSubpath()
        return p
    }
}

/// Leo, the bronze lion-head spout: a shaggy mane, a broad nose, a mouth that opens to pour.
private struct LionSpout: View {
    enum Mood { case idle, happy, oops }
    let open: Bool
    let mood: Mood

    var body: some View {
        ZStack {
            // Wall plaque
            Circle().fill(Color(hex: 0xbfb197)).frame(width: 128).overlay(Circle().stroke(Color(hex: 0x8f846c), lineWidth: 3))
            // Mane
            ForEach(0..<14) { i in
                Ellipse().fill(Color(hex: i % 2 == 0 ? 0xb07a2e : 0x8f5f1f)).frame(width: 30, height: 44)
                    .offset(y: -40).rotationEffect(.degrees(Double(i) / 14 * 360))
            }
            Circle().fill(RadialGradient(colors: [Color(hex: 0xe7b65a), Color(hex: 0xb7832e)], center: UnitPoint(x: 0.4, y: 0.35),
                                         startRadius: 4, endRadius: 46))
                .frame(width: 84)
            // Ears
            Circle().fill(Color(hex: 0xc48f3c)).frame(width: 20).offset(x: -30, y: -32)
            Circle().fill(Color(hex: 0xc48f3c)).frame(width: 20).offset(x: 30, y: -32)
            // Eyes
            eyes.offset(y: -10)
            // Muzzle + nose
            Ellipse().fill(Color(hex: 0xf0cf8a)).frame(width: 46, height: 30).offset(y: 12)
            Triangle().fill(Color(hex: 0x5a3414)).frame(width: 16, height: 11).offset(y: 3)
            // Mouth
            Ellipse().fill(Color(hex: 0x4a1d10))
                .frame(width: open ? 26 : (mood == .happy ? 24 : 16), height: open ? 18 : (mood == .happy ? 8 : 4))
                .offset(y: 23)
            if mood == .oops {
                Text("💦").font(.system(size: 20)).offset(x: 40, y: -30)
            }
        }
        .scaleEffect(mood == .happy ? 1.06 : 1)
        .animation(.spring(response: 0.3, dampingFraction: 0.5), value: mood)
        .animation(.spring(response: 0.2, dampingFraction: 0.7), value: open)
    }

    @ViewBuilder private var eyes: some View {
        HStack(spacing: 18) {
            ForEach(0..<2) { _ in
                if mood == .happy {
                    SmileEye().stroke(Color(hex: 0x3a2008), style: StrokeStyle(lineWidth: 3, lineCap: .round)).frame(width: 12, height: 6)
                } else {
                    ZStack {
                        Ellipse().fill(Color.white).frame(width: 12, height: mood == .oops ? 14 : 11)
                        Circle().fill(Color(hex: 0x2a1606)).frame(width: 6).offset(y: open ? 2 : 0)
                    }
                }
            }
        }
    }
}
private struct Triangle: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.minY)); p.addLine(to: CGPoint(x: r.maxX, y: r.minY)); p.addLine(to: CGPoint(x: r.midX, y: r.maxY))
        p.closeSubpath(); return p
    }
}
private struct SmileEye: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.maxY))
        p.addQuadCurve(to: CGPoint(x: r.maxX, y: r.maxY), control: CGPoint(x: r.midX, y: r.minY - r.height))
        return p
    }
}
