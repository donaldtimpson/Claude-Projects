import SwiftUI

// MARK: - Ballista  (Number Crunchers · aim)
//
// The legion's practice range: clay pots hide in the grass along a long wooden number line marked
// by little milestones. The centurion calls a number — drag to aim the ballista along the line,
// let go to fire. The stone arcs over and lands; the pot for that number pops up — SMASH if the
// stone was close enough, otherwise it stands there with its number flag and a bracket showing how
// far off the shot was (so every miss shows where the number really lives).
//
// Strand: number sense → place value → negatives → fractions → decimals → estimation with expressions.
// Everything is tuned off the continuous difficulty `d` (GameKit):
//   • content kinds fade in via `tier`: 0–10 (snaps to whole numbers, every milestone labelled,
//     dots under the call, read aloud) → 0–20 → 0–100 → −10…10 → 0–1000 → fractions (on 0–1 ticked
//     in that fraction's parts, then other parts / mixed numbers on 0–3) → decimals → mixed
//     challenges (sums/products to place, "halfway between", 0–10 000);
//   • the called number is never one printed on a milestone (except the labelled 0–10 start);
//   • within each kind the milestone labels thin out (every one → a few → only the ends); on 0–10
//     the dots go first (~I¾), the labels thin only after 0–20 has arrived — one new thing at a time;
//   • the hit window shrinks from ~5 % of the line to ~1.8 %;
//   • a row of clay pots stands on the line's stakes: every stone smashes the pot where it lands,
//     and a hit bursts the hidden gold pot at the number.

// MARK: Content

private struct BQ {
    var lo: Double, hi: Double
    var minor: Double                 // tick spacing
    var labels: [Double]              // milestones with numbers on them
    var target: Double
    var call: String                  // what the centurion shouts
    var sub: String? = nil            // a small line under the call ("halfway between …")
    var say: String
    var snap: Double? = nil           // aim snaps to this step (the whole-number tiers)
    var tol: Double                   // hit window (± value units)
    var dots = 0                      // counting dots under the call (the very start)
    var frac: BFrac? = nil            // the call is a fraction (drawn stacked)
    var onLabelOK = false             // the fully labelled 0–10 start may ask a labelled number
    var rivals: [Int] = []            // fractions: the denominators in play (a hit must rule them all out)
    var span: Double { hi - lo }
}

/// A fraction or mixed number for the call: whole + n⁄d.
private struct BFrac: Equatable {
    var whole = 0, n: Int, d: Int
    var value: Double { Double(whole) + Double(n) / Double(d) }
    var text: String { whole > 0 ? "\(whole) \(n)/\(d)" : "\(n)/\(d)" }
    var say: String {
        let names = [2: "half", 3: "third", 4: "quarter", 5: "fifth", 6: "sixth", 8: "eighth", 10: "tenth"]
        let nums = ["zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve"]
        let base = names[d] ?? "\(d)th"
        let part = n == 1 ? (d == 2 ? "one half" : "one " + base)
                          : (n < nums.count ? nums[n] : "\(n)") + " " + (d == 2 ? "halves" : base + "s")
        return whole > 0 ? nums[whole] + " and " + part : part
    }
}

private func bGcd(_ a: Int, _ b: Int) -> Int { b == 0 ? a : bGcd(b, a % b) }

/// A number the way a child writes it: true minus sign, thousands comma, ≤ 2 decimals.
private func bFmt(_ v: Double) -> String {
    let neg = v < 0
    let a = abs(v)
    var s: String
    if abs(a - a.rounded()) < 1e-9 {
        let n = Int(a.rounded())
        s = n >= 10_000 ? String(format: "%d,%03d", n / 1000, n % 1000) : "\(n)"
    } else {
        s = String(format: "%.2f", a)
        while s.hasSuffix("0") { s.removeLast() }
    }
    return (neg ? "−" : "") + s
}
private func bSay(_ v: Double) -> String { v < 0 ? "negative " + bFmt(-v).replacingOccurrences(of: ",", with: "") : bFmt(v).replacingOccurrences(of: ",", with: "") }

private func stride(_ lo: Double, _ hi: Double, _ step: Double) -> [Double] {
    var out: [Double] = []
    var v = lo
    while v <= hi + step * 0.001 { out.append((v / step).rounded() * step); v += step }
    return out
}

// MARK: Model

@MainActor
private final class BallistaModel: ArcadeModel {
    enum Stage { case aiming, flying, landed }

    @Published var q = BQ(lo: 0, hi: 10, minor: 1, labels: stride(0, 10, 1), target: 5, call: "5", say: "5", snap: 1, tol: 0.4)
    @Published var stage: Stage = .aiming
    @Published var aim: Double?
    @Published var shot: Double?
    @Published var shotID = 0
    @Published var wasHit = false
    @Published var bullseye = false
    @Published var roundID = 0

    private var gen = 0

    /// About 75 s a level for a child: ~5 s an answer at I → 7.5 s by VI: 10 a level (50 s at I, 75 s at VI).
    override func perLevel(_ level: Int) -> Int { 10 }

    init() {
        super.init(key: GameID.ballista.rawValue)
    }

    override func onBegin() { next() }

    private func later(_ t: Double, _ f: @escaping (BallistaModel) -> Void) {
        let g = gen
        DispatchQueue.main.asyncAfter(deadline: .now() + t) { [weak self] in
            guard let self, self.gen == g, self.phase == .playing else { return }
            f(self)
        }
    }

    @Published var broken: Double?        // the tick whose pot the stone smashed (a miss)

    private func next() {
        gen += 1
        var nq = makeQ()
        var guardN = 0
        while (abs(nq.target - q.target) < 1e-9 || Self.onLabel(nq)) && guardN < 30 { nq = makeQ(); guardN += 1 }
        q = nq
        stage = .aiming; aim = nil; shot = nil; wasHit = false; bullseye = false; broken = nil
        roundID += 1
        if d < 3.6 { LibraryVoice.say(q.say, rate: 0.45) }
    }

    func sayCall() { LibraryVoice.say(q.say, rate: 0.45) }

    /// Clamp (and snap) a raw value on the current line.
    func settle(_ v: Double) -> Double {
        var x = min(q.hi, max(q.lo, v))
        if let s = q.snap { x = (x / s).rounded() * s }
        return x
    }

    func fire(at raw: Double) {
        guard phase == .playing, stage == .aiming else { return }
        let v = settle(raw)
        aim = v; shot = v; shotID += 1
        stage = .flying
        Sfx.play(.whoosh)
        Haptics.tap(0.6)
        later(0.72) { m in m.land() }
    }

    /// The called number is printed on a milestone (a free bullseye) — not allowed past the start.
    static func onLabel(_ q: BQ) -> Bool {
        !q.onLabelOK && q.labels.contains { abs($0 - q.target) < q.span * 1e-6 }
    }

    /// The stakes that carry a clay pot: every tick, or every k-th when ticks are dense.
    static func potTicks(_ q: BQ) -> [Double] {
        let n = Int((q.span / q.minor).rounded())
        let every = max(1, Int((Double(n) / 20).rounded(.up)))
        return Swift.stride(from: 0, through: n, by: every).map { q.lo + Double($0) * q.minor }
    }

    private func land() {
        guard let s = shot else { return }
        let err = abs(s - q.target)
        // The pot nearest the landing spot shatters (if the stone came down on one).
        let pots = Self.potTicks(q)
        let gap = pots.count > 1 ? pots[1] - pots[0] : q.span
        if let near = pots.min(by: { abs($0 - s) < abs($1 - s) }), abs(near - s) <= gap * 0.3 { broken = near }
        stage = .landed
        if err <= q.tol + 1e-9 {
            wasHit = true
            bullseye = err <= q.tol * 0.34 + 1e-9 && q.snap == nil
            Sfx.play(.thud, volume: 0.6)
            Sfx.play(.pop)
            hit(points: bullseye ? 2 : 1)
            if bullseye { Sfx.play(.coin) }
            later(1.25) { $0.next() }
        } else {
            wasHit = false
            Sfx.play(.thud)
            miss(delay: 2.4)
            later(0.35) { m in LibraryVoice.say("\(m.q.say) is here", rate: 0.48) }
            later(2.5) { m in if !m.dying { m.next() } }
        }
    }

    override func botAct(correct: Bool) {
        guard stage == .aiming else { return }
        if correct { fire(at: q.target + LudusDice.botDouble(-0.5...0.5) * q.tol); return }
        var v = q.target + (LudusDice.botCoin() ? 1 : -1) * q.tol * LudusDice.botDouble(2.5...5)
        if v < q.lo || v > q.hi { v = q.target + (q.target - v) }
        fire(at: v)
    }

    // MARK: Question maker (all of it off `d`)

    private func makeQ() -> BQ {
        let share = ramp(0.05, 0.018, from: 3, to: 9.5)       // hit window as a share of the line
        let starts: [Double] = [1, 2.2, 3.2, 4.4, 5.4, 6.2, 7.0, 7.8]
        let k = tier(starts, keep: 0.15)
        func r(_ x: ClosedRange<Int>) -> Int { LudusDice.int(x) }
        /// Thins the milestone labels as `d` climbs past `start`: every one → the given middle set → the ends.
        func thin(_ start: Double, all: [Double], mid: [Double], ends: [Double]) -> [Double] {
            let t = ramp(0, 1, from: start, to: start + 2.4)
            return t < 0.34 ? all : (t < 0.7 ? mid : ends)
        }
        func pick(_ cands: [Double], avoid labels: [Double]) -> Double {
            let free = cands.filter { c in !labels.contains { abs($0 - c) < 1e-9 } }
            return (free.isEmpty ? cands : free).dicePick()!
        }
        switch k {
        case 0:   // 0–10, whole numbers, snapping
            let labels = thin(1.9, all: stride(0, 10, 1), mid: [0, 5, 10], ends: [0, 10])
            let t = labels.count > 3 ? Double(r(1...9)) : pick(stride(1, 9, 1), avoid: labels)
            return BQ(lo: 0, hi: 10, minor: 1, labels: labels, target: t, call: bFmt(t), say: bSay(t),
                      snap: 1, tol: 0.4, dots: d < 1.75 ? Int(t) : 0, onLabelOK: labels.count > 3)
        case 1:   // 0–20
            let labels = thin(2.2, all: stride(0, 20, 2), mid: [0, 10, 20], ends: [0, 20])
            let t = pick(stride(1, 19, 1), avoid: labels)
            return BQ(lo: 0, hi: 20, minor: 1, labels: labels, target: t, call: bFmt(t), say: bSay(t), snap: 1, tol: 0.4)
        case 2:   // 0–100: tens first, then any number
            let labels = thin(3.2, all: stride(0, 100, 10), mid: [0, 50, 100], ends: [0, 100])
            let tens = chance(1, from: 3.2, to: 4.6) ? false : true
            // "Tens first": while every ten is printed, the round numbers asked are the fives
            // between them (15, 35 …); once the labels thin, the tens themselves come in.
            let t = tens ? pick(stride(5, 95, 5), avoid: labels) : pick(stride(3, 97, 1), avoid: labels)
            return BQ(lo: 0, hi: 100, minor: 10, labels: labels, target: t, call: bFmt(t), say: bSay(t),
                      tol: min(4, max(2.5, 100 * share)))
        case 3:   // −10…10
            let labels = thin(4.4, all: stride(-10, 10, 2), mid: [-10, -5, 0, 5, 10], ends: [-10, 0, 10])
            var t = pick(stride(-9, 9, 1), avoid: labels)
            if t >= 0 && LudusDice.unit() < 0.7 { t = -max(1, t) }      // mostly negatives
            if labels.contains(t) { t = pick(stride(-9, -1, 1), avoid: labels) }
            return BQ(lo: -10, hi: 10, minor: 1, labels: labels, target: t, call: bFmt(t), say: bSay(t), snap: 1, tol: 0.4)
        case 4:   // 0–1000
            let labels = thin(5.4, all: stride(0, 1000, 100), mid: [0, 500, 1000], ends: [0, 1000])
            let coarse = !chance(1, from: 5.4, to: 6.8)
            // Fine targets are any ten — but never one printed on a milestone (that was a free bullseye).
            let t = pick(coarse ? stride(50, 950, 50) : stride(10, 990, 10), avoid: labels)
            return BQ(lo: 0, hi: 1000, minor: 100, labels: labels, target: t, call: bFmt(t), say: bSay(t),
                      tol: 1000 * share)
        case 5:   // fractions
            return fractionQ(start: starts[5], share: share)
        case 6:   // decimals: tenths on 0–1, or x.y on 0–10
            if LudusDice.coin() {
                let labels = thin(7.0, all: stride(0, 1, 0.1), mid: [0, 0.5, 1], ends: [0, 1])
                // While every tenth is printed, ask the halfway hundredths (0.35); tenths come in
                // as the labels thin. The window stays under half a 0.05 step.
                let t = pick(stride(0.05, 0.95, 0.05), avoid: labels)
                return BQ(lo: 0, hi: 1, minor: 0.1, labels: labels, target: t, call: bFmt(t), say: bSay(t),
                          tol: min(0.024, max(0.02, share)))
            }
            let labels = thin(7.0, all: stride(0, 10, 1), mid: [0, 5, 10], ends: [0, 10])
            let t = Double(r(1...9)) + Double(r(1...9)) / 10
            return BQ(lo: 0, hi: 10, minor: 1, labels: labels, target: (t * 10).rounded() / 10, call: bFmt(t), say: bSay(t),
                      tol: max(0.2, 10 * share))
        default:  // challenges
            switch r(0...4) {
            case 0:   // a product on 0–100
                let a = r(3...9), b = r(3...9)
                let t = Double(a * b)
                return BQ(lo: 0, hi: 100, minor: 10, labels: [0, 50, 100], target: t, call: "\(a) × \(b)",
                          sub: "work it out, then aim", say: "\(a) times \(b)", tol: max(2, 100 * share))
            case 1:   // a sum or difference on 0–1000
                let a = r(12...60) * 10, b = r(5...35) * 10
                let plus = a + b <= 990 && LudusDice.coin()
                let t = Double(plus ? a + b : a - b)
                if t <= 0 || t == 500 { fallthrough }
                return BQ(lo: 0, hi: 1000, minor: 100, labels: [0, 500, 1000], target: t,
                          call: "\(a) \(plus ? "+" : "−") \(b)", sub: "work it out, then aim",
                          say: "\(a) \(plus ? "plus" : "minus") \(b)", tol: 1000 * share)
            case 2:   // signed sums on −20…20
                let a = r(-12...12), b = r(-12...12)
                let t = Double(a + b)
                if b == 0 || abs(t) > 19 || a == 0 || t == 0 { fallthrough }
                let bs = b < 0 ? "− \(-b)" : "+ \(b)"
                return BQ(lo: -20, hi: 20, minor: 5, labels: [-20, 0, 20], target: t,
                          call: "\(bFmt(Double(a))) \(bs)", sub: "work it out, then aim",
                          say: "\(bSay(Double(a))) \(b < 0 ? "minus" : "plus") \(abs(b))", snap: 1, tol: 0.4)
            case 3:   // halfway between two marked numbers
                // Kept apart (and off the end stones) so the four milestone labels never overlap.
                let a = r(10...40) * 10, gap = r(6...25) * 20
                let b = a + gap
                if b > 880 { fallthrough }
                let t = Double(a + b) / 2
                return BQ(lo: 0, hi: 1000, minor: 100, labels: [0, Double(a), Double(b), 1000], target: t,
                          call: "Halfway", sub: "between \(a) and \(b)", say: "halfway between \(a) and \(b)",
                          tol: 1000 * share)
            default:  // 0–10 000
                var t = Double(r(1...19) * 500 + (LudusDice.coin() ? 0 : r(1...4) * 100))
                if t == 5000 { t = 5500 }
                return BQ(lo: 0, hi: 10_000, minor: 1000, labels: [0, 5000, 10_000], target: min(9900, t),
                          call: bFmt(min(9900, t)), say: bSay(min(9900, t)), tol: 10_000 * share)
            }
        }
    }

    /// Fractions on the line. It arrives on 0–1 ticked in the fraction's own parts (count the
    /// parts); ~1.2 levels on, the ticks may be in OTHER parts (place 2⁄3 on a line in quarters —
    /// estimate), equivalent names show up (6⁄8 on quarters) and the line grows to 0–2 / 0–3 with
    /// improper and mixed numbers.
    private func fractionQ(start s: Double, share: Double) -> BQ {
        let late = chance(1, from: s + 1.2, to: s + 2.6)
        var whole = 0, hi = 1.0
        if late && LudusDice.coin() {                       // a longer line: 0–2 or 0–3
            hi = LudusDice.coin() ? 2 : 3
            whole = LudusDice.int(0...(Int(hi) - 1))
        }
        // Halves/thirds/quarters first; fifths, sixths, eighths join on 0–1. The long lines keep
        // to halves/thirds/quarters: 2⅕ vs 2⅙ would need a window narrower than a fingertip.
        let dens = d < s + 0.8 || hi > 1 ? [2, 3, 4] : [2, 3, 4, 5, 6, 8]
        var dd = dens.dicePick()!
        var n = LudusDice.int(1...(dd - 1))
        // On 0–1, skip a fraction with a rival closer than 0.03 (2⁄5 vs 3⁄8): it can't be fairly told apart.
        for _ in 0..<40 {
            dd = dens.dicePick()!
            n = LudusDice.int(1...(dd - 1))
            if bGcd(n, dd) == 1 && Self.rivalGap(Double(whole) + Double(n) / Double(dd), dens: dens, hi: hi) >= 0.03 { break }
        }
        while bGcd(n, dd) != 1 { n = LudusDice.int(1...(dd - 1)) }
        var f = BFrac(whole: whole, n: n, d: dd)
        // Ticks: the fraction's own parts early; later sometimes a different split (estimate).
        var tickDen = dd
        if late && LudusDice.unit() < 0.5 {
            let other = [2, 3, 4, 5, 10].filter { $0 != dd && dd % $0 != 0 && $0 % dd != 0 }
            tickDen = other.dicePick() ?? dd
        }
        // Equivalent names: 6⁄8 on a line in quarters.
        if late && whole == 0 && tickDen == dd && dd <= 4 && LudusDice.coin() {
            let m = dd == 2 ? [2, 3, 4].dicePick()! : 2
            f = BFrac(whole: 0, n: n * m, d: dd * m)
        }
        // Past 1, a mixed number or (half the time) the improper fraction.
        if f.whole > 0 && LudusDice.coin() { f = BFrac(whole: 0, n: f.whole * f.d + f.n, d: f.d) }
        // The window: the usual share of the line, but always under half the gap to the nearest
        // OTHER fraction in play — so a hit can never be a different fraction (2⁄5 vs 3⁄8, 2¼ vs 2⅓).
        let gap = Self.rivalGap(f.value, dens: dens, hi: hi)
        let tol = min(max(0.02, min(hi * share, 0.4 / Double(f.d))), gap * 0.45)
        return BQ(lo: 0, hi: hi, minor: 1 / Double(tickDen), labels: stride(0, hi, 1), target: f.value,
                  call: f.text, say: f.say, tol: tol, frac: f, rivals: dens)
    }

    /// The distance from `v` to the nearest different fraction k⁄e (e in `dens`) on 0…hi.
    static func rivalGap(_ v: Double, dens: [Int], hi: Double) -> Double {
        var gap = Double.infinity
        for e in dens {
            for k in 0...(e * Int(hi)) {
                let w = Double(k) / Double(e)
                if abs(w - v) > 1e-9 { gap = min(gap, abs(w - v)) }
            }
        }
        return gap
    }

    #if DEBUG
    /// LUDUS_SELFCHECK: every question at every difficulty is on its line, fractions mean what they
    /// say, windows are positive and narrower than the gap between neighbouring fractions, and the
    /// milestone reroll in `next()` can always escape a labelled target.
    static func selfCheck() {
        let m = BallistaModel()
        var problems: [String] = [], count = 0, rerolled = 0
        for step in 0..<54 {                       // d = 1, 1⅙, 1⅓ … 9⅚: the fractional difficulties too
            let lv = 1 + step / 6
            m.startLevel = lv; m.level = lv; m.progress = step % 6 * m.perLevel(lv) / 6
            var stepRerolls = 0
            for _ in 0..<120 {
                var q = m.makeQ(); count += 1
                var n = 0
                while onLabel(q) && n < 30 { q = m.makeQ(); n += 1 }
                if n > 0 { rerolled += 1; stepRerolls += 1 }
                if onLabel(q) { problems.append("stuck on a milestone \(q.call)") }
                if q.target < q.lo - 1e-9 || q.target > q.hi + 1e-9 { problems.append("off line \(q.call)") }
                if q.tol <= 0 { problems.append("tol \(q.call)") }
                if let f = q.frac {
                    if abs(f.value - q.target) > 1e-9 || f.n <= 0 || f.d < 2 { problems.append("frac \(f.text)") }
                    if q.rivals.isEmpty { problems.append("no rivals \(f.text)") }
                    // No OTHER fraction in play may land inside the hit window (brute force over
                    // every k⁄e on the line, independent of rivalGap).
                    for e in q.rivals {
                        for k in 0...(e * Int(q.hi)) {
                            let w = Double(k) / Double(e)
                            if abs(w - q.target) > 1e-9 && abs(w - q.target) <= q.tol {
                                problems.append("\(k)/\(e) inside the window of \(f.text) ±\(String(format: "%.3f", q.tol))")
                            }
                        }
                    }
                    if q.tol < 0.008 * q.span { problems.append("window too tight for \(f.text)") }
                }
                if q.sub == nil && q.frac == nil && abs((Double(q.call.replacingOccurrences(of: "−", with: "-").replacingOccurrences(of: ",", with: "")) ?? .nan) - q.target) > 1e-9 {
                    problems.append("call \(q.call) ≠ \(q.target)")
                }
                if q.call.isEmpty || q.say.isEmpty { problems.append("empty call") }
            }
            // A phase must not depend on the reroll (that silently swaps in another kind).
            if stepRerolls > 12 { problems.append(String(format: "d=%.2f rerolls %d/120", m.d, stepRerolls)) }
        }
        print("BALLISTA SELFCHECK questions=\(count) rerolled=\(rerolled) problems=\(problems.count) \(Array(Set(problems)).prefix(6))"); fflush(stdout)
    }
    #endif
}

// MARK: - View

struct TempleBallistaView: View {
    let onClose: () -> Void
    @StateObject private var model = BallistaModel()

    var body: some View {
        ArcadeShell(model: model,
                    spec: GameID.ballista.spec ?? GameSpec(title: "Ballista", mechanic: "aim", premise: "", game: .ballista),
                    accent: Lu.tangerine, onClose: { LibraryVoice.stop(); onClose() },
                    backdrop: { BallistaRange() }) {
            BallistaPlay(model: model)
        }
        .onDisappear { LibraryVoice.stop() }
        #if DEBUG
        .onAppear { if ProcessInfo.processInfo.environment["LUDUS_SELFCHECK"] != nil { BallistaModel.selfCheck() } }
        #endif
    }
}

/// The practice range: dawn sky, a sun, rolling hills with cypresses, a grassy field.
private struct BallistaRange: View {
    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            ZStack(alignment: .topLeading) {
                LinearGradient(colors: [Color(hex: 0x3d6fa8), Color(hex: 0x8fb9d9), Color(hex: 0xf3d9a4)],
                               startPoint: .top, endPoint: UnitPoint(x: 0.5, y: 0.5))
                Circle().fill(RadialGradient(colors: [Color(hex: 0xfff4c4), Color(hex: 0xf8c95a).opacity(0)],
                                             center: .center, startRadius: 10, endRadius: 90))
                    .frame(width: 180, height: 180).position(x: w * 0.78, y: h * 0.27)
                Circle().fill(Color(hex: 0xfff1b8)).frame(width: 54).position(x: w * 0.78, y: h * 0.27)
                Hills(phase: 0.3, amp: 0.035, base: 0.40).fill(Color(hex: 0x8aa37a))
                Hills(phase: 2.1, amp: 0.03, base: 0.44).fill(Color(hex: 0x6f9460))
                ForEach(0..<5) { i in
                    let x = w * [0.08, 0.15, 0.62, 0.88, 0.94][i]
                    Capsule().fill(Color(hex: 0x2f5a33)).frame(width: 12, height: [44, 32, 38, 50, 34][i])
                        .position(x: x, y: h * 0.44 - CGFloat([44, 32, 38, 50, 34][i]) / 2 + 6)
                }
                LinearGradient(colors: [Color(hex: 0x6aa04f), Color(hex: 0x4f8a3c), Color(hex: 0x3d6f30)],
                               startPoint: .top, endPoint: .bottom)
                    .frame(height: h * 0.54).offset(y: h * 0.46)
                // A worn path from the ballista out to the line.
                Path { p in
                    p.move(to: CGPoint(x: w * 0.42, y: h))
                    p.addLine(to: CGPoint(x: w * 0.47, y: h * 0.6))
                    p.addLine(to: CGPoint(x: w * 0.53, y: h * 0.6))
                    p.addLine(to: CGPoint(x: w * 0.58, y: h))
                }
                .fill(Color(hex: 0xb79a63).opacity(0.35))
                // Grass tufts
                ForEach(0..<14) { i in
                    let x = w * CGFloat((i * 37) % 100) / 100, y = h * (0.62 + CGFloat((i * 53) % 34) / 100)
                    Text("ʌʌ").font(.system(size: 12, weight: .bold)).foregroundStyle(Color(hex: 0x2f5f2a).opacity(0.6))
                        .position(x: x, y: y)
                }
            }
        }
    }
}

private struct Hills: Shape {
    let phase: Double, amp: Double, base: Double
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: 0, y: r.height))
        for i in 0...40 {
            let x = Double(i) / 40
            let y = base + amp * sin(x * 5.2 + phase) + amp * 0.5 * sin(x * 11 + phase * 2)
            p.addLine(to: CGPoint(x: r.width * x, y: r.height * y))
        }
        p.addLine(to: CGPoint(x: r.width, y: r.height))
        p.closeSubpath()
        return p
    }
}

private struct BallistaPlay: View {
    @ObservedObject var model: BallistaModel
    @State private var flight: CGFloat = 0
    @State private var dragging = false
    @State private var cheer = false

    private var q: BQ { model.q }

    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            let x0: CGFloat = 30, x1 = w - 30
            let lineY = h * 0.6
            let engine = CGPoint(x: w / 2, y: h - 74)
            let xOf: (Double) -> CGFloat = { v in x0 + CGFloat((v - q.lo) / q.span) * (x1 - x0) }
            let vOf: (CGFloat) -> Double = { x in q.lo + Double((x - x0) / (x1 - x0)) * q.span }

            ZStack(alignment: .topLeading) {
                // The whole field aims: drag sets the aim, letting go fires.
                Color.clear.contentShape(Rectangle())
                    .gesture(DragGesture(minimumDistance: 0)
                        .onChanged { v in
                            guard model.stage == .aiming, model.phase == .playing, v.startLocation.y > 190 else { return }
                            let nv = model.settle(vOf(v.location.x))
                            if model.aim.map({ abs($0 - nv) > 1e-9 }) ?? true, q.snap != nil { Sfx.play(.tick, volume: 0.5) }
                            if !dragging { dragging = true; Haptics.light() }
                            model.aim = nv
                        }
                        .onEnded { v in
                            guard dragging else { return }
                            dragging = false
                            if let a = model.aim { model.fire(at: a) }
                        })
                    .accessibilityElement()
                    .accessibilityLabel("Number line from \(bFmt(q.lo)) to \(bFmt(q.hi))")
                    .accessibilityValue(model.aim.map { "Aiming at \(bFmt($0))" } ?? "Not aimed")
                    .accessibilityHint("Swipe up or down to move the aim, double-tap to fire")
                    .accessibilityAddTraits(.isButton)
                    .accessibilityAdjustableAction { dir in
                        guard model.stage == .aiming, model.phase == .playing else { return }
                        let step = q.snap ?? q.span / 20
                        let cur = model.aim ?? (q.lo + q.hi) / 2
                        model.aim = model.settle(cur + (dir == .increment ? step : -step))
                    }
                    .accessibilityAction {
                        guard model.stage == .aiming, model.phase == .playing, let a = model.aim else { return }
                        model.fire(at: a)
                    }

                NumberLine(q: q, x0: x0, x1: x1, y: lineY)
                    .allowsHitTesting(false)

                PotRow(q: q, x0: x0, x1: x1, y: lineY, broken: model.stage == .landed ? model.broken : nil,
                       burst: model.stage == .landed && model.wasHit ? q.target : nil)
                    .id(model.roundID)
                    .transition(.opacity)
                    .allowsHitTesting(false)

                FieldDressing(w: w, h: h, lineY: lineY)
                    .allowsHitTesting(false)

                aimGuide(engine: engine, lineY: lineY, xOf: xOf)
                    .allowsHitTesting(false)

                reveal(lineY: lineY, xOf: xOf)
                    .allowsHitTesting(false)

                stone(engine: engine, lineY: lineY, xOf: xOf)
                    .allowsHitTesting(false)

                BallistaEngine(angle: engineAngle(engine: engine, lineY: lineY, xOf: xOf),
                               loaded: model.stage == .aiming)
                    .position(engine)
                    .allowsHitTesting(false)

                Legionary(cheer: cheer, sad: model.stage == .landed && !model.wasHit)
                    .position(x: w - 58, y: h - 70)
                    .allowsHitTesting(false)

                // The call sign sits just under the HUD row (not under the pills).
                VStack(spacing: 0) {
                    HUDSpace(58)
                    callSign.frame(width: w - 28)
                    Spacer(minLength: 0)
                }
                .frame(width: w, height: h)
            }
        }
        .padding(.top, 4)
        .onChange(of: model.shotID) { _ in
            flight = 0
            withAnimation(.timingCurve(0.3, 0.1, 0.7, 1, duration: 0.7)) { flight = 1 }
        }
        .onChange(of: model.stage) { s in
            if s == .landed && model.wasHit {
                withAnimation(.spring(response: 0.3, dampingFraction: 0.5)) { cheer = true }
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.9) { withAnimation(.spring()) { cheer = false } }
            }
        }
        .onChange(of: model.roundID) { _ in flight = 0 }
    }

    private func engineAngle(engine: CGPoint, lineY: CGFloat, xOf: (Double) -> CGFloat) -> Double {
        guard let a = model.aim else { return 0 }
        let dx = xOf(a) - engine.x, dy = engine.y - lineY
        return atan2(Double(dx), Double(dy)) * 180 / .pi
    }

    // MARK: Call sign

    private var callSign: some View {
        HStack(spacing: 12) {
            VStack(spacing: 2) {
                Text(model.q.sub == nil ? "HIT" : "AIM FOR").font(luFont(13, .heavy)).tracking(2)
                    .foregroundStyle(Color(hex: 0x5b3a1c))
                if let f = q.frac {
                    HStack(spacing: 8) {
                        if f.whole > 0 { Text("\(f.whole)").font(luSerif(46, .black)) }
                        VStack(spacing: 0) {
                            Text("\(f.n)").font(luSerif(28, .black))
                            Capsule().frame(width: f.n > 9 || f.d > 9 ? 36 : 26, height: 3.5)
                            Text("\(f.d)").font(luSerif(28, .black))
                        }
                    }
                    .foregroundStyle(Color(hex: 0x2b1708))
                } else {
                    Text(q.call).font(luSerif(q.call.count > 7 ? 34 : 46, .black)).foregroundStyle(Color(hex: 0x2b1708))
                        .lineLimit(1).minimumScaleFactor(0.7)
                }
                if let s = q.sub {
                    Text(s).font(luFont(16, .heavy)).foregroundStyle(Color(hex: 0x5b3a1c))
                        .lineLimit(1).minimumScaleFactor(0.7)
                }
                if q.dots > 0 { CountDots(n: q.dots) }
            }
            .frame(maxWidth: .infinity)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel("\(model.q.sub == nil ? "Hit" : "Aim for") \(q.say)")
            LibrarySpeakerButton(size: 46) { model.sayCall() }
        }
        .padding(.horizontal, 16).padding(.vertical, 10)
        .background(WoodSign())
        .id(model.roundID)
        .motionSafeTransition(.scale(scale: 0.9).combined(with: .opacity))
        .animation(.spring(response: 0.35, dampingFraction: 0.7), value: model.roundID)
    }

    // MARK: Aim guide

    @ViewBuilder
    private func aimGuide(engine: CGPoint, lineY: CGFloat, xOf: @escaping (Double) -> CGFloat) -> some View {
        if model.stage == .aiming, let a = model.aim {
            let ax = xOf(a)
            ZStack(alignment: .topLeading) {
                Path { p in
                    p.move(to: CGPoint(x: engine.x, y: engine.y - 30))
                    p.addQuadCurve(to: CGPoint(x: ax, y: lineY),
                                   control: CGPoint(x: (engine.x + ax) / 2, y: lineY - 150))
                }
                .stroke(Color.white.opacity(0.75), style: StrokeStyle(lineWidth: 3, lineCap: .round, dash: [2, 9]))
                Circle().stroke(Color(hex: Lu.coral), lineWidth: 4).frame(width: 34, height: 34)
                    .overlay(Rectangle().fill(Color(hex: Lu.coral)).frame(width: 2, height: 46))
                    .position(x: ax, y: lineY)
            }
        }
    }

    // MARK: Stone in flight / resting

    @ViewBuilder
    private func stone(engine: CGPoint, lineY: CGFloat, xOf: @escaping (Double) -> CGFloat) -> some View {
        if let s = model.shot, model.stage != .aiming {
            let to = CGPoint(x: xOf(s), y: lineY - 4)
            Circle().fill(RadialGradient(colors: [Color(hex: 0xd9d4c7), Color(hex: 0x7d766a)], center: UnitPoint(x: 0.35, y: 0.3),
                                         startRadius: 1, endRadius: 14))
                .frame(width: 22, height: 22)
                .modifier(ArcFlight(t: flight, from: CGPoint(x: engine.x, y: engine.y - 30), to: to, peak: 190))
                .opacity(model.stage == .landed && model.wasHit ? 0 : 1)
            if model.stage == .landed {
                Dust(hit: model.wasHit).position(to)
            }
        }
    }

    // MARK: Reveal — the pot at the true spot

    @ViewBuilder
    private func reveal(lineY: CGFloat, xOf: @escaping (Double) -> CGFloat) -> some View {
        if model.stage == .landed {
            let tx = xOf(q.target)
            ZStack(alignment: .topLeading) {
                if model.wasHit {
                    GoldBurst().position(x: tx, y: lineY - 34)
                    Text("✓ " + (model.bullseye ? "BULLSEYE!" : (model.roundID % 2 == 0 ? "SMASH!" : "CRACK!")))
                        .font(luFont(30)).foregroundStyle(Color(hex: Lu.gold))
                        .shadow(color: .black.opacity(0.5), radius: 0, x: 2, y: 2)
                        .position(x: min(max(tx, 90), xOf(q.hi) - 60), y: lineY - 92)
                        .transition(.scale(scale: 0.3).combined(with: .opacity))
                } else {
                    if let s = model.shot {
                        let sx = xOf(s)
                        Path { p in
                            p.move(to: CGPoint(x: sx, y: lineY + 34)); p.addLine(to: CGPoint(x: sx, y: lineY + 42))
                            p.addLine(to: CGPoint(x: tx, y: lineY + 42)); p.addLine(to: CGPoint(x: tx, y: lineY + 34))
                        }
                        .stroke(Color(hex: Lu.coral), style: StrokeStyle(lineWidth: 3, lineCap: .round))
                    }
                    PotOnPost(label: q.sub == nil ? q.call : bFmt(q.target))
                        .answerMark(.right, size: 26, alignment: tx < 80 ? .trailing : .leading, inset: 30)   // where it really was: beside the pot, clear of its number tag
                        .scaleEffect(0.9)
                        .position(x: tx, y: lineY - 44)
                        .transition(.move(edge: .bottom).combined(with: .opacity))
                }
            }
            .animation(.spring(response: 0.4, dampingFraction: 0.6), value: model.stage)
        }
    }
}

/// The clay pots on the line's stakes. The stone smashes the one it comes down on (`broken`); a
/// hit makes a gold pot burst at the number (`burst`, drawn by the reveal), and the stake pot there
/// goes with it.
private struct PotRow: View {
    let q: BQ
    let x0: CGFloat, x1: CGFloat, y: CGFloat
    let broken: Double?
    let burst: Double?
    @State private var shown = false

    var body: some View {
        let ticks = BallistaModel.potTicks(q)
        let gap = (x1 - x0) / CGFloat(max(1, ticks.count - 1))
        let size = max(14, min(30, gap * 0.78))
        ZStack(alignment: .topLeading) {
            ForEach(Array(ticks.enumerated()), id: \.offset) { i, v in
                let x = x0 + CGFloat((v - q.lo) / q.span) * (x1 - x0)
                let gone = isGone(v)
                ClayPot(size: size, tint: i % 3)
                    .position(x: x, y: y - 22 - size * 0.5)
                    .scaleEffect(shown ? 1 : 0.2, anchor: .bottom)
                    .opacity(gone ? 0 : 1)
                    .animation(.spring(response: 0.35, dampingFraction: 0.6).delay(Double(i) * 0.015), value: shown)
                if gone && broken.map({ abs($0 - v) < q.span * 1e-6 }) == true {
                    Shards().position(x: x, y: y - 22 - size * 0.5)
                }
            }
        }
        .onAppear { shown = true }
    }

    private func isGone(_ v: Double) -> Bool {
        if let b = broken, abs(b - v) < q.span * 1e-6 { return true }
        if let t = burst, abs(t - v) < q.span * 1e-6 { return true }
        return false
    }
}

/// A plain clay pot (amphora-ish): a round belly, a neck, a rim, a highlight.
private struct ClayPot: View {
    let size: CGFloat
    var tint = 0
    var body: some View {
        let body: [UInt] = [0xc8683a, 0xb85a32, 0xd27a48]
        ZStack {
            RoundedRectangle(cornerRadius: size * 0.08).fill(Color(hex: 0x8a3f1f))
                .frame(width: size * 0.5, height: size * 0.16).offset(y: -size * 0.46)
            RoundedRectangle(cornerRadius: size * 0.06).fill(Color(hex: body[tint % 3]))
                .frame(width: size * 0.36, height: size * 0.3).offset(y: -size * 0.32)
            Ellipse().fill(LinearGradient(colors: [Color(hex: body[tint % 3]), Color(hex: 0x8a3f1f)], startPoint: .leading, endPoint: .trailing))
                .frame(width: size, height: size * 0.82).offset(y: size * 0.06)
            Capsule().fill(Color(hex: 0xf3d3a0).opacity(0.55)).frame(width: size * 0.7, height: max(1.5, size * 0.08)).offset(y: size * 0.02)
            Ellipse().fill(Color.white.opacity(0.35)).frame(width: size * 0.18, height: size * 0.3).offset(x: -size * 0.24, y: -size * 0.02)
        }
        .frame(width: size, height: size * 1.1)
    }
}

/// The field between the line and the engine: a stack of stones, wildflowers, a target post and
/// a basket of spare pots, so the near grass reads as a busy practice range, not a lawn.
private struct FieldDressing: View {
    let w: CGFloat, h: CGFloat, lineY: CGFloat
    var body: some View {
        let top = lineY + 52, bottom = h - 150
        ZStack(alignment: .topLeading) {
            // Furrows of the worn range, receding toward the line.
            ForEach(0..<4) { i in
                let yy = top + (bottom - top) * CGFloat(i) / 3
                Capsule().fill(Color(hex: 0x3f7530).opacity(0.35))
                    .frame(width: w * (0.55 + CGFloat(i) * 0.12), height: 3)
                    .position(x: w / 2, y: yy)
            }
            // Wildflowers
            ForEach(0..<12) { i in
                let x = w * CGFloat([0.06, 0.2, 0.31, 0.7, 0.82, 0.93, 0.12, 0.88, 0.26, 0.74, 0.4, 0.62][i])
                let yy = top + (bottom - top + 40) * CGFloat([0.1, 0.5, 0.2, 0.15, 0.55, 0.3, 0.85, 0.9, 0.95, 0.75, 0.05, 0.08][i])
                Text(["🌼", "🌸", "🌾"][i % 3]).font(.system(size: i % 3 == 2 ? 22 : 15)).position(x: x, y: yy)
            }
            // A pile of practice stones by the engine.
            ZStack {
                ForEach(0..<6) { i in
                    let p = [(0, 0), (18, 0), (36, 0), (9, -14), (27, -14), (18, -28)][i]
                    Circle().fill(RadialGradient(colors: [Color(hex: 0xd9d4c7), Color(hex: 0x7d766a)], center: UnitPoint(x: 0.35, y: 0.3),
                                                 startRadius: 1, endRadius: 11))
                        .frame(width: 19).offset(x: CGFloat(p.0), y: CGFloat(p.1))
                }
            }
            .position(x: w * 0.14, y: h - 62)
            // A basket of spare pots.
            ZStack {
                ClayPot(size: 24, tint: 1).offset(x: -14, y: -16)
                ClayPot(size: 24, tint: 2).offset(x: 12, y: -18)
                ClayPot(size: 22).offset(x: -1, y: -26)
                RoundedRectangle(cornerRadius: 8).fill(LinearGradient(colors: [Color(hex: 0xc99a5a), Color(hex: 0x8a5a2b)], startPoint: .top, endPoint: .bottom))
                    .frame(width: 64, height: 30)
                ForEach(0..<3) { i in
                    Rectangle().fill(Color(hex: 0x6b4220).opacity(0.5)).frame(width: 60, height: 2).offset(y: CGFloat(i - 1) * 8)
                }
            }
            .position(x: w * 0.2, y: bottom - 10)
            // A straw target on a post.
            ZStack {
                Rectangle().fill(Color(hex: 0x6b4220)).frame(width: 6, height: 50).offset(y: 22)
                Circle().fill(Color(hex: 0xe9d29a)).frame(width: 46)
                Circle().stroke(Color(hex: 0xb8322a), lineWidth: 5).frame(width: 32)
                Circle().fill(Color(hex: 0xb8322a)).frame(width: 11)
            }
            .position(x: w * 0.84, y: bottom - 30)
        }
        .frame(width: w, height: h)
    }
}

/// A gold pot bursting: gold shards, coins and a flash.
private struct GoldBurst: View {
    @State private var go = false
    /// Reduce Motion: only the flash fades; no shards or coins fly.
    private let still = LudusMotion.reduced
    var body: some View {
        ZStack {
            Circle().fill(RadialGradient(colors: [Color(hex: 0xfff3b0), Color(hex: Lu.gold).opacity(0)], center: .center, startRadius: 2, endRadius: 60))
                .frame(width: 120, height: 120).scaleEffect(go ? 1.4 : 0.3).opacity(go ? 0 : 1)
            ForEach(0..<(still ? 0 : 10), id: \.self) { i in
                let a = Double(i) / 10 * 2 * .pi - .pi / 2
                ShardShape().fill(Color(hex: i % 2 == 0 ? Lu.gold : 0xc0643a))
                    .frame(width: 16, height: 13)
                    .rotationEffect(.degrees(go ? Double(i * 80) : 0))
                    .offset(x: go ? CGFloat(cos(a)) * 80 : 0, y: go ? CGFloat(sin(a)) * 56 + 26 : 0)
                    .opacity(go ? 0 : 1)
            }
            ForEach(0..<(still ? 0 : 5), id: \.self) { i in
                Text("🪙").font(.system(size: 20))
                    .offset(x: go ? CGFloat(i - 2) * 26 : 0, y: go ? -70 - CGFloat(i % 2) * 18 : 0)
                    .opacity(go ? 0 : 1)
            }
        }
        .onAppear { withAnimation(.easeOut(duration: 0.9)) { go = true } }
    }
}

/// A wooden plank sign, hung by two ropes.
private struct WoodSign: View {
    var body: some View {
        ZStack {
            RoundedRectangle(cornerRadius: 12)
                .fill(LinearGradient(colors: [Color(hex: 0xe2b77a), Color(hex: 0xc48f52)], startPoint: .top, endPoint: .bottom))
            VStack(spacing: 14) {
                ForEach(0..<3) { _ in Rectangle().fill(Color(hex: 0x9a6a36).opacity(0.25)).frame(height: 1.5) }
            }
            .padding(.horizontal, 10)
            RoundedRectangle(cornerRadius: 12).stroke(Color(hex: 0x6e4520), lineWidth: 3)
            HStack {
                Circle().fill(Color(hex: 0x5a3a1c)).frame(width: 7)
                Spacer()
                Circle().fill(Color(hex: 0x5a3a1c)).frame(width: 7)
            }
            .padding(.horizontal, 10)
            .frame(maxHeight: .infinity, alignment: .top).padding(.top, 8)
        }
        .shadow(color: .black.opacity(0.3), radius: 0, x: 0, y: 4)
    }
}

/// Up to 10 counting dots in rows of five.
private struct CountDots: View {
    let n: Int
    var body: some View {
        VStack(spacing: 4) {
            ForEach(0..<((n + 4) / 5), id: \.self) { row in
                HStack(spacing: 5) {
                    ForEach(0..<min(5, n - row * 5), id: \.self) { _ in
                        Circle().fill(Color(hex: Lu.coral)).frame(width: 13, height: 13)
                            .overlay(Circle().stroke(Color(hex: 0x6e2a1c), lineWidth: 1.5))
                    }
                }
            }
        }
        .padding(.top, 2)
    }
}

/// The long wooden number line with stakes and stone milestones carrying the labels.
private struct NumberLine: View {
    let q: BQ
    let x0: CGFloat, x1: CGFloat, y: CGFloat

    var body: some View {
        Canvas { ctx, _ in
            let x: (Double) -> CGFloat = { v in x0 + CGFloat((v - q.lo) / q.span) * (x1 - x0) }
            // Shadow + beam
            ctx.fill(Path(roundedRect: CGRect(x: x0 - 12, y: y + 3, width: x1 - x0 + 24, height: 14), cornerRadius: 7),
                     with: .color(.black.opacity(0.2)))
            ctx.fill(Path(roundedRect: CGRect(x: x0 - 12, y: y - 7, width: x1 - x0 + 24, height: 14), cornerRadius: 7),
                     with: .linearGradient(Gradient(colors: [Color(hex: 0xc99359), Color(hex: 0x8a5a2b)]),
                                           startPoint: CGPoint(x: 0, y: y - 7), endPoint: CGPoint(x: 0, y: y + 7)))
            ctx.stroke(Path(roundedRect: CGRect(x: x0 - 12, y: y - 7, width: x1 - x0 + 24, height: 14), cornerRadius: 7),
                       with: .color(Color(hex: 0x5a3818)), lineWidth: 2)
            // Ticks (stakes)
            let n = Int((q.span / q.minor).rounded())
            let showHalf = n <= 10 && q.minor >= 1 && q.span > 20
            for i in 0...n {
                let v = q.lo + Double(i) * q.minor
                let isLabel = q.labels.contains { abs($0 - v) < q.minor * 0.01 }
                let tx = x(v)
                let tall: CGFloat = isLabel ? 22 : 14
                ctx.fill(Path(roundedRect: CGRect(x: tx - 2, y: y - tall, width: 4, height: tall), cornerRadius: 1.5),
                         with: .color(Color(hex: 0x4a2c12)))
                if showHalf && i < n {
                    let hx = x(v + q.minor / 2)
                    ctx.fill(Path(CGRect(x: hx - 1, y: y - 8, width: 2, height: 8)), with: .color(Color(hex: 0x4a2c12).opacity(0.5)))
                }
            }
            // Milestones with labels
            for v in q.labels {
                let tx = x(v)
                let text = ctx.resolve(Text(bFmt(v)).font(luFont(q.labels.count > 9 ? 13 : 16, .heavy))
                    .foregroundColor(Color(hex: 0x2d2a26)))
                let tw = max(24, text.measure(in: CGSize(width: 200, height: 40)).width + 10)
                let rect = CGRect(x: tx - tw / 2, y: y + 10, width: tw, height: 24)
                var stone = Path()
                stone.addRoundedRect(in: rect, cornerSize: CGSize(width: 8, height: 8))
                ctx.fill(stone, with: .color(Color(hex: 0xe9e3d3)))
                ctx.stroke(stone, with: .color(Color(hex: 0x8d8576)), lineWidth: 1.5)
                ctx.draw(text, at: CGPoint(x: tx, y: y + 22))
            }
        }
    }
}

/// Moves a view along a parabola from `from` to `to` as `t` goes 0 → 1.
private struct ArcFlight: GeometryEffect {
    var t: CGFloat
    let from: CGPoint, to: CGPoint
    let peak: CGFloat
    var animatableData: CGFloat { get { t } set { t = newValue } }
    func effectValue(size: CGSize) -> ProjectionTransform {
        let x = from.x + (to.x - from.x) * t
        let y = from.y + (to.y - from.y) * t - peak * 4 * t * (1 - t)
        let s = 1 - 0.35 * t
        let tf = CGAffineTransform(translationX: x - size.width / 2, y: y - size.height / 2)
            .translatedBy(x: size.width / 2, y: size.height / 2).scaledBy(x: s, y: s)
            .translatedBy(x: -size.width / 2, y: -size.height / 2)
        return ProjectionTransform(tf)
    }
}

/// A puff of dust (miss) or a ring of gold sparks (hit).
private struct Dust: View {
    let hit: Bool
    @State private var go = false
    var body: some View {
        ZStack {
            // Reduce Motion: nothing flies (the pot simply goes).
            ForEach(0..<(LudusMotion.reduced ? 0 : 8), id: \.self) { i in
                let a = Double(i) / 8 * 2 * .pi
                Circle().fill(hit ? Color(hex: Lu.gold) : Color(hex: 0xcdb48a))
                    .frame(width: hit ? 8 : 14, height: hit ? 8 : 14)
                    .offset(x: go ? CGFloat(cos(a)) * 34 : 0, y: go ? CGFloat(sin(a)) * 16 - 8 : 0)
                    .opacity(go ? 0 : 0.9)
            }
        }
        .onAppear { withAnimation(.easeOut(duration: 0.6)) { go = true } }
    }
}

/// A clay pot bursting into shards.
private struct Shards: View {
    @State private var go = false
    var body: some View {
        ZStack {
            // Reduce Motion: no flying shards (the pot simply goes).
            ForEach(0..<(LudusMotion.reduced ? 0 : 9), id: \.self) { i in
                let a = Double(i) / 9 * 2 * .pi - .pi / 2
                ShardShape().fill(Color(hex: i % 2 == 0 ? 0xc0643a : 0xa44f2c))
                    .frame(width: 16, height: 13)
                    .rotationEffect(.degrees(go ? Double(i * 90) : 0))
                    .offset(x: go ? CGFloat(cos(a)) * 70 : 0, y: go ? CGFloat(sin(a)) * 50 + 30 : 0)
                    .opacity(go ? 0 : 1)
            }
        }
        .onAppear { withAnimation(.easeOut(duration: 0.8)) { go = true } }
    }
}
private struct ShardShape: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.maxY)); p.addLine(to: CGPoint(x: r.midX * 0.8, y: r.minY))
        p.addLine(to: CGPoint(x: r.maxX, y: r.midY)); p.closeSubpath()
        return p
    }
}

/// The pot that was hiding there, on its post, with a flag showing its number.
private struct PotOnPost: View {
    let label: String
    var body: some View {
        VStack(spacing: -4) {
            Text(label).font(luFont(20, .heavy)).foregroundStyle(Color(hex: Lu.inkDark))
                .padding(.horizontal, 9).padding(.vertical, 3)
                .background(RoundedRectangle(cornerRadius: 8).fill(Color(hex: Lu.gold)))
                .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color(hex: 0x7a5a12), lineWidth: 2))
                .fixedSize()
                .padding(.bottom, 6)
            ZStack {
                Ellipse().fill(LinearGradient(colors: [Color(hex: 0xd77a48), Color(hex: 0x9c4a26)], startPoint: .leading, endPoint: .trailing))
                    .frame(width: 30, height: 30)
                RoundedRectangle(cornerRadius: 3).fill(Color(hex: 0xb85f35)).frame(width: 14, height: 10).offset(y: -17)
                Capsule().fill(Color(hex: 0xf3d3a0).opacity(0.6)).frame(width: 24, height: 3).offset(y: -2)
            }
            Rectangle().fill(Color(hex: 0x5a3818)).frame(width: 5, height: 22)
        }
    }
}

/// The siege engine: a wheeled base and a bow-armed slider that swings toward the aim.
private struct BallistaEngine: View {
    let angle: Double
    let loaded: Bool
    var body: some View {
        ZStack {
            // Base
            Trapezoid().fill(LinearGradient(colors: [Color(hex: 0x9a6634), Color(hex: 0x6b4220)], startPoint: .top, endPoint: .bottom))
                .frame(width: 110, height: 34).offset(y: 26)
            HStack(spacing: 64) {
                Wheel()
                Wheel()
            }
            .offset(y: 44)
            // Swivel part
            ZStack {
                RoundedRectangle(cornerRadius: 5).fill(Color(hex: 0x8a5a2b)).frame(width: 18, height: 82).offset(y: -18)
                BowArc().stroke(Color(hex: 0x5a3818), style: StrokeStyle(lineWidth: 8, lineCap: .round))
                    .frame(width: 100, height: 30).offset(y: -40)
                Path { p in
                    p.move(to: CGPoint(x: 0, y: 0)); p.addLine(to: CGPoint(x: 50, y: loaded ? 26 : 2)); p.addLine(to: CGPoint(x: 100, y: 0))
                }
                .stroke(Color(hex: 0xf1e6cc), lineWidth: 2).frame(width: 100, height: 30).offset(y: -40)
                if loaded {
                    Circle().fill(RadialGradient(colors: [Color(hex: 0xd9d4c7), Color(hex: 0x7d766a)], center: UnitPoint(x: 0.35, y: 0.3),
                                                 startRadius: 1, endRadius: 12))
                        .frame(width: 20).offset(y: -18)
                }
            }
            .rotationEffect(.degrees(angle * 0.85), anchor: UnitPoint(x: 0.5, y: 0.75))
            .animation(.interactiveSpring(), value: angle)
        }
        .frame(width: 130, height: 120)
    }
}
private struct Wheel: View {
    var body: some View {
        ZStack {
            Circle().fill(Color(hex: 0x4a2c12)).frame(width: 30)
            Circle().stroke(Color(hex: 0xb07d48), lineWidth: 3).frame(width: 22)
            Rectangle().fill(Color(hex: 0xb07d48)).frame(width: 3, height: 22)
            Rectangle().fill(Color(hex: 0xb07d48)).frame(width: 22, height: 3)
        }
    }
}
private struct Trapezoid: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX + r.width * 0.15, y: r.minY)); p.addLine(to: CGPoint(x: r.maxX - r.width * 0.15, y: r.minY))
        p.addLine(to: CGPoint(x: r.maxX, y: r.maxY)); p.addLine(to: CGPoint(x: r.minX, y: r.maxY)); p.closeSubpath()
        return p
    }
}
private struct BowArc: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.minY))
        p.addQuadCurve(to: CGPoint(x: r.maxX, y: r.minY), control: CGPoint(x: r.midX, y: r.maxY + 10))
        return p
    }
}

/// A little legionary who works the ballista — cheers on a hit, droops on a miss.
private struct Legionary: View {
    let cheer: Bool, sad: Bool
    var body: some View {
        ZStack {
            // Arms
            Capsule().fill(Color(hex: 0xf0c49a)).frame(width: 10, height: 34)
                .rotationEffect(.degrees(cheer ? 150 : 20), anchor: .top).offset(x: -15, y: 2)
            Capsule().fill(Color(hex: 0xf0c49a)).frame(width: 10, height: 34)
                .rotationEffect(.degrees(cheer ? -150 : -20), anchor: .top).offset(x: 15, y: 2)
            // Tunic + belt
            Trapezoid().fill(Color(hex: 0xb8322a)).frame(width: 36, height: 42).offset(y: 18)
            Rectangle().fill(Color(hex: 0x6b4220)).frame(width: 30, height: 5).offset(y: 14)
            // Head + helmet + crest
            Circle().fill(Color(hex: 0xf0c49a)).frame(width: 30).offset(y: -14)
            HalfDisc().fill(LinearGradient(colors: [Color(hex: 0xd9d9d9), Color(hex: 0x8c8c8c)], startPoint: .top, endPoint: .bottom))
                .frame(width: 34, height: 18).offset(y: -24)
            Capsule().fill(Color(hex: 0xd33b2c)).frame(width: 26, height: 9).offset(y: -35)
            // Face
            HStack(spacing: 8) { Circle().fill(Color.black).frame(width: 4); Circle().fill(Color.black).frame(width: 4) }.offset(y: -12)
            SmileArc(up: !sad).stroke(Color(hex: 0x5a2a12), style: StrokeStyle(lineWidth: 2, lineCap: .round))
                .frame(width: 12, height: 5).offset(y: -4)
            // Legs
            HStack(spacing: 8) {
                Capsule().fill(Color(hex: 0xf0c49a)).frame(width: 8, height: 16)
                Capsule().fill(Color(hex: 0xf0c49a)).frame(width: 8, height: 16)
            }
            .offset(y: 44)
        }
        .offset(y: cheer ? -8 : 0)
        .frame(width: 70, height: 110)
    }
}
private struct HalfDisc: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.addArc(center: CGPoint(x: r.midX, y: r.maxY), radius: r.width / 2, startAngle: .degrees(180), endAngle: .degrees(0), clockwise: false)
        p.closeSubpath()
        return p
    }
}
private struct SmileArc: Shape {
    let up: Bool
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: up ? r.minY : r.maxY))
        p.addQuadCurve(to: CGPoint(x: r.maxX, y: up ? r.minY : r.maxY), control: CGPoint(x: r.midX, y: up ? r.maxY + 3 : r.minY - 3))
        return p
    }
}
