import SwiftUI

// MARK: - Libra  (Number Crunchers · the balance — first algebra)
//
// In the temple treasury hangs a great bronze balance (libra — Latin for "scales"). It is LIVE: the
// beam swings on a spring to follow whatever is on the pans, so lifting a single weight tips it.
//
//   • Gradus I: apples on both pans — drag apples from the basket until the beam is level
//     (pictures, counting-size, no symbols). Too many tips it the other way: that's the miss.
//   • A mystery sack ("?", later "x") sits on a pan with apples, then bronze weights. The child
//     solves for it by doing the SAME move to both pans: drag 3 off the left, and the beam tips —
//     drag 3 off the right and it springs level again. A move that isn't the same on both sides
//     leaves the beam tipped: that IS the feedback (a miss), and the right moves are then played.
//   • Several identical sacks (3x = 12, 2x + 1 = 9): split BOTH pans into equal groups, keep one.
//   • Sacks on both pans (3x + 2 = x + 10) — always negative-free.
//   • Balloons that LIFT (x − 4 = 9): pop one (that pan gets 4 heavier) and add 4 to the other.
// When the sack stands alone, the other pan shows its weight and the child names it.
//
// The equation forms on the slate beside the scale as the child works ("x + 3 = 7", then
// "x = 4  −3 both"). Near the top the child writes the starting equation first (picks it from three).
// Every miss rewinds to the last level state and plays a correct move sequence to the answer.
// No clock anywhere: this is a thinking game.
//
// Weights are base ten: bronze 1-cubes and tall 10-bars; tap a 10 to break it into ten ones.
// Difficulty: content kind via `tier`, numbers within every kind off `d` (so a review round at the
// top still has top-sized numbers). LUDUS_SELFCHECK brute-checks the generator: every equation
// balances, has one positive whole solution, and the move planner reaches it with legal moves.

// MARK: Content

private enum LbK: Hashable { case sack, one, ten, apple, balloon(Int) }

private struct LbItem: Identifiable, Hashable { let id: Int; var k: LbK }

/// A pan as algebra: `s` sacks plus a constant `c` (weights; negative = a balloon's lift).
private struct LbPan: Hashable {
    var s: Int, c: Int
    static let zero = LbPan(s: 0, c: 0)
    static func + (a: LbPan, b: LbPan) -> LbPan { LbPan(s: a.s + b.s, c: a.c + b.c) }
    static func - (a: LbPan, b: LbPan) -> LbPan { LbPan(s: a.s - b.s, c: a.c - b.c) }
    func w(_ x: Int) -> Int { s * x + c }
}

private func panState(_ items: [LbItem]) -> LbPan {
    var p = LbPan.zero
    for it in items {
        switch it.k {
        case .sack: p.s += 1
        case .one, .apple: p.c += 1
        case .ten: p.c += 10
        case .balloon(let n): p.c -= n
        }
    }
    return p
}

/// What a pan in state `p` looks like, piece by piece (sacks, then tens and ones, or one balloon).
private func canonicalKinds(_ p: LbPan, apples: Bool) -> [LbK] {
    var k: [LbK] = Array(repeating: .sack, count: max(0, p.s))
    if apples { k += Array(repeating: .apple, count: max(0, p.c)) }
    else if p.c >= 0 { k += Array(repeating: .ten, count: p.c / 10) + Array(repeating: .one, count: p.c % 10) }
    else { k.append(.balloon(-p.c)) }
    return k
}

private struct LRound {
    var kind = 0
    var x = 1
    var L = LbPan.zero, R = LbPan.zero
    var apples = false     // units are apples (the picture rounds)
    var free = false       // Gradus I: just make it balance (no sack, no rule)
    var tray = false       // a basket / weight rack to ADD from
    var split = false      // the "split into groups" move is offered
    var write = false      // the child picks the starting equation first
    var letter = "x"
}

private func termString(_ p: LbPan, _ letter: String) -> String {
    var t = ""
    if p.s > 0 { t = p.s == 1 ? letter : "\(p.s)\(letter)" }
    if p.c > 0 { t += t.isEmpty ? "\(p.c)" : " + \(p.c)" }
    else if p.c < 0 { t += t.isEmpty ? "−\(-p.c)" : " − \(-p.c)" }
    return t.isEmpty ? "0" : t
}
private func eqString(_ L: LbPan, _ R: LbPan, _ letter: String) -> String {
    "\(termString(L, letter)) = \(termString(R, letter))"
}
/// The slate's note for a move, in words a child can't misread: "take 3 off both pans".
private func moveTag(_ d: LbPan, _ letter: String) -> String {
    var parts: [String] = []
    if d.s != 0 { parts.append(abs(d.s) == 1 ? letter : "\(abs(d.s))\(letter)") }
    if d.c != 0 { parts.append("\(abs(d.c))") }
    let what = parts.joined(separator: " and ")
    return d.s < 0 || d.c < 0 ? "take \(what) off both pans" : "add \(what) to both pans"
}
/// The short signed change under a pan while a move is half made ("− 3", "+ 4", "− x").
private func chipTag(_ d: LbPan, _ letter: String) -> String {
    var parts: [String] = []
    if d.s != 0 { parts.append("\(d.s > 0 ? "+" : "−") \(abs(d.s) == 1 ? letter : "\(abs(d.s))\(letter)")") }
    if d.c != 0 { parts.append("\(d.c > 0 ? "+" : "−") \(abs(d.c))") }
    return parts.joined(separator: "  ")
}

// MARK: The move planner (bot, the after-a-miss demo, and the self-check)

private enum LStep: Equatable { case pop(side: Int, n: Int), take(s: Int, c: Int), split(Int) }

/// The next move of a clean solution from a level state, or nil when the sack already stands alone.
private func libraPlan(_ L: LbPan, _ R: LbPan) -> LStep? {
    if L.c < 0 { return .pop(side: 0, n: -L.c) }
    if R.c < 0 { return .pop(side: 1, n: -R.c) }
    let m = min(L.s, R.s)
    if m > 0 { return .take(s: m, c: 0) }
    let S = L.s > 0 ? L : R, O = L.s > 0 ? R : L
    if S.s == 0 { return nil }
    if S.c > 0 { return .take(s: 0, c: min(S.c, O.c)) }
    if S.s > 1 { return .split(S.s) }
    return nil
}

/// A move applied to both pans, or nil when it can't be done.
private func libraApply(_ st: LStep, _ L: LbPan, _ R: LbPan) -> (LbPan, LbPan)? {
    switch st {
    case .pop(let side, let n):
        guard (side == 0 ? L : R).c == -n, n > 0 else { return nil }
        return (L + LbPan(s: 0, c: n), R + LbPan(s: 0, c: n))
    case .take(let s, let c):
        guard s >= 0, c >= 0, s + c > 0, L.s >= s, R.s >= s, L.c >= c, R.c >= c else { return nil }
        return (L - LbPan(s: s, c: c), R - LbPan(s: s, c: c))
    case .split(let k):
        guard k >= 2, L.s % k == 0, R.s % k == 0, L.c % k == 0, R.c % k == 0 else { return nil }
        return (LbPan(s: L.s / k, c: L.c / k), LbPan(s: R.s / k, c: R.c / k))
    }
}

private func libraSolved(_ L: LbPan, _ R: LbPan) -> Bool {
    (L == LbPan(s: 1, c: 0) && R.s == 0 && R.c > 0) || (R == LbPan(s: 1, c: 0) && L.s == 0 && L.c > 0)
}

// MARK: Pan layout (shared by drawing, hit-testing and the self-check)

private enum LB {
    static let panW: CGFloat = 150
    static let rowMax: CGFloat = 138
    static let hang: CGFloat = 150
    static let maxHeap: CGFloat = 120
    static func size(_ k: LbK) -> CGSize {
        switch k {
        case .sack: return CGSize(width: 40, height: 46)
        case .ten: return CGSize(width: 15, height: 50)
        case .one: return CGSize(width: 17, height: 17)
        case .apple: return CGSize(width: 25, height: 25)
        case .balloon: return CGSize(width: 50, height: 60)
        }
    }
    static func order(_ k: LbK) -> Int {
        switch k { case .sack: return 0; case .ten: return 1; case .one: return 2; case .apple: return 3; case .balloon: return 4 }
    }
}

private struct LbPlaced: Identifiable { let it: LbItem; let rect: CGRect; var id: Int { it.id } }

/// Items heaped on a pan whose rim centre is `a`: rows from the bottom up, each row centred.
private func panLayout(_ items: [LbItem], at a: CGPoint, rowMax: CGFloat = LB.rowMax, scale: CGFloat = 1) -> [LbPlaced] {
    let list = items.enumerated()
        .filter { if case .balloon = $0.element.k { return false }; return true }
        .sorted { (LB.order($0.element.k), $0.offset) < (LB.order($1.element.k), $1.offset) }
        .map(\.element)
    var rows: [[LbItem]] = [[]]
    var used: CGFloat = 0
    for it in list {
        let w = LB.size(it.k).width * scale
        if !rows[rows.count - 1].isEmpty && used + w > rowMax { rows.append([]); used = 0 }
        rows[rows.count - 1].append(it); used += w + 2 * scale
    }
    var out: [LbPlaced] = []
    var bottom = a.y - 1
    for row in rows where !row.isEmpty {
        let rw = row.reduce(CGFloat(0)) { $0 + LB.size($1.k).width * scale + 2 * scale } - 2 * scale
        let rh = row.map { LB.size($0.k).height * scale }.max() ?? 0
        var x = a.x - rw / 2
        for it in row {
            let s = LB.size(it.k)
            out.append(LbPlaced(it: it, rect: CGRect(x: x, y: bottom - s.height * scale, width: s.width * scale, height: s.height * scale)))
            x += s.width * scale + 2 * scale
        }
        bottom -= rh + 1
    }
    return out
}

private func balloonCenter(side: Int, a: CGPoint) -> CGPoint {
    CGPoint(x: a.x + (side == 0 ? -42 : 42), y: a.y - 118)
}

private func heapHeight(_ p: LbPan, apples: Bool) -> CGFloat {
    let items = canonicalKinds(p, apples: apples).enumerated().map { LbItem(id: $0.offset, k: $0.element) }
    let rects = panLayout(items, at: .zero).map(\.rect)
    return -(rects.map(\.minY).min() ?? 0)
}

// MARK: The round maker

/// A round of the given kind at difficulty `d` (numbers grow with `d` inside every kind).
private func libraRound(d: Double, kind: Int) -> LRound {
    func rp(_ a: Double, _ b: Double, _ f: Double, _ t: Double) -> Double {
        let u = max(0, min(1, (d - f) / max(0.001, t - f)))
        return a + (b - a) * u
    }
    func ri(_ a: Int, _ b: Int, _ f: Double, _ t: Double) -> Int { Int(rp(Double(a), Double(b), f, t).rounded()) }
    func r(_ a: Int, _ b: Int) -> Int { LudusDice.int(min(a, b)...max(a, b)) }

    for _ in 0..<80 {
        var o = LRound()
        o.kind = kind
        o.split = kind >= 3
        switch kind {
        case 0:     // make it balance: n apples against m (m < n), add the difference
            o.apples = true; o.free = true; o.tray = true; o.letter = ""
            let n = r(2, ri(5, 10, 1, 2.6))
            let m = d < 1.4 ? 0 : r(0, n - 1)
            o.L = LbPan(s: 0, c: n); o.R = LbPan(s: 0, c: m); o.x = 0
        case 1:     // ? + a = b in apples
            o.apples = true; o.letter = "?"
            let x = r(1, ri(3, 6, 2, 3.4)), a = r(1, ri(2, 4, 2, 3.4))
            o.x = x; o.L = LbPan(s: 1, c: a); o.R = LbPan(s: 0, c: x + a)
        case 2:     // x + a = b in bronze
            let x = r(2, ri(6, 19, 3, 9.5)), a = r(1, ri(4, 15, 3, 9.5))
            o.x = x; o.L = LbPan(s: 1, c: a); o.R = LbPan(s: 0, c: x + a)
        case 3:     // kx = b, kx + a = b
            let s = r(2, ri(3, 5, 4.4, 8)), x = r(2, ri(5, 9, 4.4, 9))
            let a = LudusDice.unit() < rp(0.3, 0.7, 4.4, 6.5) ? r(1, ri(4, 12, 4.4, 9)) : 0
            o.x = x; o.L = LbPan(s: s, c: a); o.R = LbPan(s: 0, c: s * x + a)
        case 4:     // sacks on both pans: kx + a = mx + b, negative-free
            let sR = r(1, 2), sL = sR + r(1, ri(1, 3, 6, 9))
            let x = r(2, ri(5, 10, 6, 9.5)), aL = r(0, ri(4, 10, 6, 9.5))
            o.x = x; o.L = LbPan(s: sL, c: aL); o.R = LbPan(s: sR, c: (sL - sR) * x + aL)
        default:    // balloons that lift
            o.tray = true
            switch d < 9.2 ? r(0, 1) : r(0, 2) {
            case 0:     // x − n = b
                let x = r(5, ri(12, 20, 8.6, 11)), n = r(2, min(9, x - 2))
                o.x = x; o.L = LbPan(s: 1, c: -n); o.R = LbPan(s: 0, c: x - n)
            case 1:     // kx − n = b
                let k = r(2, 3), x = r(2, ri(6, 10, 8.6, 11))
                let n = r(1, min(9, k * x - 2))
                o.x = x; o.L = LbPan(s: k, c: -n); o.R = LbPan(s: 0, c: k * x - n)
            default:    // kx − n = x + b
                let k = r(2, 3), x = r(3, 10), n = r(1, 9), b = (k - 1) * x - n
                guard b >= 1 else { continue }
                o.x = x; o.L = LbPan(s: k, c: -n); o.R = LbPan(s: 1, c: b)
            }
        }
        if LudusDice.coin() { swap(&o.L, &o.R) }
        // Every pan must sit inside its chains.
        guard heapHeight(o.L, apples: o.apples) <= LB.maxHeap, heapHeight(o.R, apples: o.apples) <= LB.maxHeap else { continue }
        return o
    }
    var o = LRound(); o.kind = 2; o.x = 3; o.L = LbPan(s: 1, c: 2); o.R = LbPan(s: 0, c: 5)
    return o
}

/// Three equations to choose from: the scale's, and two misreadings it does NOT satisfy.
private func libraEqChoices(_ o: LRound) -> ([String], Int) {
    let L = o.L, R = o.R
    let right = eqString(L, R, o.letter)
    let hasBalloon = L.c < 0 || R.c < 0
    var first: [(LbPan, LbPan)] = []
    var rest: [(LbPan, LbPan)] = []
    if L.c < 0 { first.append((LbPan(s: L.s, c: -L.c), R)) }        // a balloon read as a weight
    if R.c < 0 { first.append((L, LbPan(s: R.s, c: -R.c))) }
    rest.append((LbPan(s: L.s + 1, c: L.c), R))                      // a sack miscounted
    rest.append((L, LbPan(s: R.s + 1, c: R.c)))
    if L.s > 1 { rest.append((LbPan(s: L.s - 1, c: L.c), R)) }
    if R.s > 1 { rest.append((L, LbPan(s: R.s - 1, c: R.c))) }
    rest.append((LbPan(s: L.s, c: R.c), LbPan(s: R.s, c: L.c)))  // the weights read off the wrong pans
    for dc in [1, -1, 10, -10, 2] {                                     // a weight misread
        rest.append((L, LbPan(s: R.s, c: R.c + dc)))
        rest.append((LbPan(s: L.s, c: L.c + dc), R))
    }
    var picks: [String] = []
    for (a, b) in first.diceShuffled() + rest.diceShuffled() {
        guard a.s != b.s, a != .zero, b != .zero else { continue }   // solvable, both sides written
        if !hasBalloon && (a.c < 0 || b.c < 0) { continue }
        if a.w(o.x) == b.w(o.x) { continue }          // x would still fit: not a real misreading
        let s = eqString(a, b, o.letter)
        if s == right || picks.contains(s) { continue }
        picks.append(s)
        if picks.count == 2 { break }
    }
    let all = (picks + [right]).diceShuffled()
    return (all, all.firstIndex(of: right) ?? 0)
}

/// The answer and two near misses (±1, ±2, and a ten off for bigger numbers).
private func libraNumChoices(_ x: Int) -> [Int] {
    var c = [x + 1, x - 1, x + 2, x - 2]
    if x >= 8 { c += [x + 10, x - 10] }
    let pool = Array(Set(c.filter { $0 >= 1 && $0 != x })).sorted().diceShuffled()
    return (Array(pool.prefix(2)) + [x]).diceShuffled()
}

#if DEBUG
/// LUDUS_SELFCHECK: brute-checks every kind across the difficulty range.
private func libraSelfCheck() {
    var problems: [String] = []
    var n = 0
    for kind in 0...5 {
        for di in 0...22 {
            let d = 1 + Double(di) * 0.5
            for _ in 0..<80 {
                let o = libraRound(d: d, kind: kind)
                n += 1
                let tag = "k\(kind) d\(d) \(eqString(o.L, o.R, "x"))"
                if heapHeight(o.L, apples: o.apples) > LB.maxHeap || heapHeight(o.R, apples: o.apples) > LB.maxHeap { problems.append("\(tag): heap too tall") }
                if kind == 0 {
                    if o.L.s + o.R.s != 0 || o.L.c == o.R.c || min(o.L.c, o.R.c) < 0 || max(o.L.c, o.R.c) > 10 { problems.append("\(tag): bad apples") }
                    continue
                }
                if o.x < 1 { problems.append("\(tag): x = \(o.x)") }
                if o.L.w(o.x) != o.R.w(o.x) { problems.append("\(tag): unbalanced") }
                if o.L.w(o.x) < 1 || o.R.w(o.x) < 1 { problems.append("\(tag): a pan weighs nothing") }
                if kind < 5 && (o.L.c < 0 || o.R.c < 0) { problems.append("\(tag): negative before balloons") }
                if kind == 5 && o.L.c >= 0 && o.R.c >= 0 { problems.append("\(tag): balloon round without a balloon") }
                if kind == 1 && (o.L.w(o.x) > 10 || o.R.w(o.x) > 10) { problems.append("\(tag): too many apples") }
                // Exactly one whole-number answer.
                for y in 0...200 where y != o.x && o.L.w(y) == o.R.w(y) { problems.append("\(tag): \(y) also fits") }
                // The planner reaches "sack alone = x" by legal, level-keeping moves.
                var Lp = o.L, Rp = o.R, steps = 0
                while let st = libraPlan(Lp, Rp) {
                    guard let nx = libraApply(st, Lp, Rp) else { problems.append("\(tag): illegal step \(st)"); break }
                    (Lp, Rp) = nx; steps += 1
                    if Lp.w(o.x) != Rp.w(o.x) { problems.append("\(tag): step tipped the beam") }
                    if Lp.w(o.x) < 1 { problems.append("\(tag): a pan emptied") }
                    if kind < 5 && (Lp.c < 0 || Rp.c < 0) { problems.append("\(tag): went negative") }
                    if case .split = st, !o.split { problems.append("\(tag): split needed but not offered") }
                    if heapHeight(Lp, apples: o.apples) > LB.maxHeap + 20 || heapHeight(Rp, apples: o.apples) > LB.maxHeap + 20 { problems.append("\(tag): mid-solve heap too tall") }
                    if steps > 8 { problems.append("\(tag): no end"); break }
                }
                if !libraSolved(Lp, Rp) || (Lp.s == 1 ? Rp.c : Lp.c) != o.x { problems.append("\(tag): planner ended at \(eqString(Lp, Rp, "x"))") }
                // Choices.
                let (eqs, ri) = libraEqChoices(o)
                if eqs.count != 3 || Set(eqs).count != 3 || eqs[ri] != eqString(o.L, o.R, o.letter) { problems.append("\(tag): eq choices \(eqs)") }
                let nums = libraNumChoices(o.x)
                if nums.count != 3 || Set(nums).count != 3 || !nums.contains(o.x) || nums.contains(where: { $0 < 1 }) { problems.append("\(tag): num choices \(nums)") }
            }
        }
    }
    let uniq = Array(Set(problems)).sorted()
    print("LIBRA SELFCHECK: \(n) rounds — \(uniq.isEmpty ? "OK" : "\(uniq.count) problems: " + uniq.prefix(10).joined(separator: " | "))")
    fflush(stdout)
}
#endif

// MARK: Model

private struct LbLine: Identifiable, Equatable { let id: Int; let eq: String; let tag: String }
private struct LbDebris: Identifiable { let id: Int; let k: LbK; let p: CGPoint; let t0: Double; let vx: CGFloat }
private struct LbSplit: Equatable { let k: Int; let ok: Bool; let t0: Double }
private struct LbVerdict: Equatable { let text: String; let good: Bool }

/// Where the pans hang right now (written by the view every frame; read for hit-tests and debris).
private final class LibraGeo {
    var anchor: [CGPoint] = [CGPoint(x: 80, y: 360), CGPoint(x: 300, y: 360)]
}

@MainActor
private final class LibraModel: ArcadeModel {
    enum Stage { case write, solve, name, done, demo }

    @Published var r = LRound()
    @Published var L: [LbItem] = []
    @Published var R: [LbItem] = []
    @Published var held: [LbItem] = []
    @Published var heldFrom = -1          // 0 left pan, 1 right pan, 2 the tray
    @Published var leader: Int?           // the pan touched first in the move being made
    @Published var stage: Stage = .solve
    @Published var lines: [LbLine] = []
    @Published var split: LbSplit?
    @Published var eqChoices: [String] = []
    @Published var eqRight = 0
    @Published var numChoices: [Int] = []
    @Published var picked: Int?
    @Published var verdict: LbVerdict?
    @Published var debris: [LbDebris] = []
    @Published var revealed = false
    @Published var kick: Double = 0        // a sack was poked (time)
    @Published var roundID = 0
    var base = (LbPan.zero, LbPan.zero)
    let geo = LibraGeo()
    private var gen = 0
    private var uid = 0
    private static var checked = false

    /// About 75 s a level for a child: ~10 s a puzzle at I → 35 s by VI: 4, then 3 from IV, 2 from VI (40–90 s).
    override func perLevel(_ level: Int) -> Int { level <= 3 ? 4 : (level <= 5 ? 3 : 2) }

    init() {
        super.init(key: GameID.libra.rawValue)
        #if DEBUG
        if ProcessInfo.processInfo.environment["LUDUS_SELFCHECK"] != nil && !Self.checked {
            Self.checked = true
            Thread.detachNewThread { LudusDice.quietly { libraSelfCheck() } }
        }
        #endif
    }

    override func onBegin() { next() }

    private func later(_ t: Double, _ f: @escaping (LibraModel) -> Void) {
        let g = gen
        DispatchQueue.main.asyncAfter(deadline: .now() + t) { [weak self] in
            guard let self, self.gen == g, self.phase == .playing else { return }
            f(self)
        }
    }
    private var now: Double { Date().timeIntervalSinceReferenceDate }
    private func newItem(_ k: LbK) -> LbItem { uid += 1; return LbItem(id: uid, k: k) }

    func items(_ side: Int) -> [LbItem] { side == 0 ? L : R }
    private func setItems(_ side: Int, _ v: [LbItem]) { if side == 0 { L = v } else { R = v } }

    /// The pan rebuilt in its tidy form, keeping the pieces that are still there.
    private func canon(_ p: LbPan, _ old: [LbItem]) -> [LbItem] {
        var pool = old
        return canonicalKinds(p, apples: r.apples).map { k in
            if let i = pool.firstIndex(where: { $0.k == k }) { return pool.remove(at: i) }
            return newItem(k)
        }
    }

    // MARK: Rounds

    private func pickKind() -> Int {
        #if DEBUG
        // LUDUS_LIBRA_KIND=n pins the content kind (0 apples … 5 balloons) for screenshots and UI tests.
        if let s = ProcessInfo.processInfo.environment["LUDUS_LIBRA_KIND"], let k = Int(s), (0...5).contains(k) { return k }
        #endif
        var w = tierWeights([1, 2.0, 3.0, 4.4, 6.0, 8.6], keep: 0.3)
        if d > 3.5 { w[0] = 0 }            // apples-only rounds stay at the start
        if d > 5.5 { w[1] = 0 }
        let total = w.reduce(0, +)
        guard total > 0 else { return 2 }
        var x = (LudusDice.unit() * (total))
        for (i, v) in w.enumerated() { if x < v { return i }; x -= v }
        return 2
    }

    private func next() {
        gen += 1
        let kind = pickKind()
        var o = libraRound(d: d, kind: kind)
        // The child writes the starting equation near the top (balloons get a little longer first).
        o.write = kind >= 2 && (kind < 5 || d >= 9.6) && LudusDice.unit() < ramp(0, 0.85, from: 7.0, to: 8.0)
        r = o
        base = (o.L, o.R)
        L = canon(o.L, []); R = canon(o.R, [])
        held = []; heldFrom = -1; leader = nil; split = nil; verdict = nil; picked = nil
        revealed = false; debris = []; eqChoices = []; numChoices = []
        lines = []
        if o.write {
            (eqChoices, eqRight) = libraEqChoices(o)
            stage = .write
        } else {
            stage = .solve
            if kind > 0 { lines = [line(eqString(o.L, o.R, o.letter), "")] }
        }
        roundID += 1
        if kind == 0 && d < 3 { LibraryVoice.say("Make it balance! Add apples.", rate: 0.45) }
        else if kind == 1 && d < 3.4 { LibraryVoice.say("Take the same apples off both pans, until the sack is alone.", rate: 0.45) }
    }

    private var lineID = 0
    private func line(_ eq: String, _ tag: String) -> LbLine { lineID += 1; return LbLine(id: lineID, eq: eq, tag: tag) }

    // MARK: The beam

    /// Degrees, + = right pan down. Follows the true difference (the sack's real weight).
    var targetAngle: Double {
        let lw = panState(L).w(r.x), rw = panState(R).w(r.x)
        let diff = rw - lw
        guard diff != 0 else { return 0 }
        let big = Double(max(lw, rw, 1))
        let mag = min(13, 3.5 + 9.5 * Double(abs(diff)) / max(5, big * 0.6))
        return diff > 0 ? mag : -mag
    }

    // MARK: Hands on the pans

    var canTouch: Bool { phase == .playing && stage == .solve && split == nil }

    var pendingDelta: (LbPan, LbPan) { (panState(L) - base.0, panState(R) - base.1) }

    func pickUp(_ id: Int, side: Int) {
        guard canTouch, heldFrom == -1 || heldFrom == side else { return }
        var arr = items(side)
        guard let i = arr.firstIndex(where: { $0.id == id }) else { return }
        if case .balloon = arr[i].k { return }
        held.append(arr.remove(at: i))
        setItems(side, arr)
        heldFrom = side
        Sfx.play(.tick, volume: 0.6); Haptics.light()
    }

    func pickTray(_ k: LbK) {
        guard canTouch, r.tray, held.isEmpty else { return }
        held = [newItem(k)]; heldFrom = 2
        Sfx.play(.tick, volume: 0.6); Haptics.light()
    }

    /// Let go: onto a pan (added / put back) or anywhere else (it drops to the floor).
    func drop(onto side: Int?, at p: CGPoint) {
        guard !held.isEmpty else { return }
        let from = heldFrom, h = held
        held = []; heldFrom = -1
        if from == 2 {
            guard let s = side else { return }        // back into the basket
            setItems(s, items(s) + h)
            Sfx.play(.thud, volume: 0.35); Haptics.tap(0.4)
            touched(s)
            return
        }
        if let s = side, s != from, r.free {
            // Level I: moving apples from pan to pan is a fair way to balance.
            setItems(s, items(s) + h)
            Sfx.play(.thud, volume: 0.35); Haptics.tap(0.4)
            evaluate()
            return
        }
        if let s = side {
            // Back where it came from (a weight can't hop pans).
            setItems(from, items(from) + h)
            Sfx.play(.tick, volume: 0.5)
            if s != from { Haptics.light() }
            return
        }
        spawnDebris(h.map(\.k), at: p)
        touched(from)
    }

    func tap(_ id: Int, side: Int) {
        guard canTouch, held.isEmpty else { return }
        var arr = items(side)
        guard let i = arr.firstIndex(where: { $0.id == id }) else { return }
        switch arr[i].k {
        case .ten:          // break it into ten ones
            arr.remove(at: i)
            arr += (0..<10).map { _ in newItem(.one) }
            setItems(side, arr)
            Sfx.play(.coin, volume: 0.6); Haptics.tap(0.6)
        case .balloon:      // pop: the pan is that much heavier
            let b = arr.remove(at: i)
            setItems(side, arr)
            debris.append(LbDebris(id: b.id, k: b.k, p: balloonCenter(side: side, a: geo.anchor[side]), t0: now, vx: 0))
            Sfx.play(.pop); Haptics.tap(0.8)
            touched(side)
        default:
            kick = now
            Sfx.play(.tick, volume: 0.4)
        }
    }

    /// Pieces still in hand from a touch that never finished go back where they came from.
    func returnHeld() {
        guard !held.isEmpty else { return }
        if heldFrom == 0 || heldFrom == 1 { setItems(heldFrom, items(heldFrom) + held) }
        held = []; heldFrom = -1
    }

    /// Puts the half-made move back (no penalty).
    func undoPending() {
        guard canTouch, leader != nil else { return }
        L = canon(base.0, L); R = canon(base.1, R)
        leader = nil
        Sfx.play(.whoosh, volume: 0.5)
    }

    private func spawnDebris(_ ks: [LbK], at p: CGPoint) {
        let t = now
        for (i, k) in ks.enumerated() {
            uid += 1
            let off = CGFloat(i % 5) * 9 - 18
            debris.append(LbDebris(id: uid, k: k, p: CGPoint(x: p.x + off, y: p.y - CGFloat(i / 5) * 10), t0: t, vx: CGFloat.random(in: -40...40)))
        }
        later(0.32) { _ in Sfx.play(.thud, volume: 0.3) }
        later(1.2) { m in m.debris.removeAll { m.now - $0.t0 > 1.1 } }
    }

    private func touched(_ side: Int) {
        if leader == nil && !r.free { leader = side }
        evaluate()
    }

    /// After every change on a pan: a finished move, a move under way, or one that can't be the same.
    private func evaluate() {
        guard stage == .solve || stage == .demo else { return }
        if r.free { evaluateFree(); return }
        let (dL, dR) = pendingDelta
        if dL == .zero && dR == .zero { leader = nil; return }
        if dL == dR { commit(tag: moveTag(dL, r.letter)); return }
        guard stage == .solve else { return }
        // Both pans must change the same way (not off one and onto the other), and one pan's change
        // must cover the other's: that pan leads and the other still has to catch up. Taking one too
        // many off the second pan just makes it the leader — the first pan can even up.
        func within(_ f: Int, _ l: Int) -> Bool { f == 0 || (f.signum() == l.signum() && abs(f) <= abs(l)) }
        let ld: Int
        if within(dR.s, dL.s) && within(dR.c, dL.c) { ld = 0 }
        else if within(dL.s, dR.s) && within(dL.c, dR.c) { ld = 1 }
        else { fail("Not the same!"); return }
        leader = ld
        let lead = ld == 0 ? dL : dR, fol = ld == 0 ? dR : dL
        // Can the other pan still be made to match?
        let need = lead - fol
        let fItems = items(1 - ld)
        let fs = panState(fItems)
        let weightOn = fItems.reduce(0) { s, it in
            switch it.k { case .one, .apple: return s + 1; case .ten: return s + 10; default: return s }
        }
        var ok = true
        if need.s > 0 { ok = false }
        if need.s < 0 && fs.s < -need.s { ok = false }
        if need.c < 0 && weightOn < -need.c { ok = false }
        if need.c > 0 && !r.tray && fs.c != -need.c { ok = false }
        if !ok { fail("The other pan can't match that!") }
    }

    private func evaluateFree() {
        let lw = panState(L).c, rw = panState(R).c
        let start = (base.1.c - base.0.c).signum()
        if lw == rw && lw > 0 {
            stage = .done
            verdict = LbVerdict(text: "Balanced!", good: true)
            Sfx.play(.coin)
            hit(points: 1)
            later(1.5) { $0.next() }
        } else if (rw - lw).signum() == -start && lw != rw {
            fail("Now it tips the other way!")
        }
    }

    private func commit(tag: String) {
        base = (panState(L), panState(R))
        L = canon(base.0, L); R = canon(base.1, R)
        leader = nil
        // The finished line is written the way it's read: "x = 4", sack first.
        let done = libraSolved(base.0, base.1)
        let eq = done && base.1.s == 1 ? eqString(base.1, base.0, r.letter) : eqString(base.0, base.1, r.letter)
        lines.append(line(eq, tag))
        Sfx.play(.sparkle, volume: 0.35); Haptics.tap(0.5)
        if stage == .solve && libraSolved(base.0, base.1) { toName() }
    }

    func doSplit(_ k: Int) {
        guard (canTouch && leader == nil && held.isEmpty && r.split) || stage == .demo else { return }
        guard split == nil else { return }
        let res = libraApply(.split(k), base.0, base.1)
        split = LbSplit(k: k, ok: res != nil, t0: now)
        Sfx.play(.whoosh, volume: 0.7)
        if let (nl, nr) = res {
            later(1.25) { m in
                m.split = nil
                m.L = m.canon(nl, m.L); m.R = m.canon(nr, m.R)
                m.commit(tag: "split both into \(k) groups")
            }
        } else {
            later(0.9) { m in m.fail("Can't share that into \(k) equal groups") }
        }
    }

    private func toName() {
        stage = .name
        numChoices = libraNumChoices(r.x)
        picked = nil
        if d < 3.6 { LibraryVoice.say(r.apples ? "How many apples are in the sack?" : "What does the sack weigh?", rate: 0.45) }
    }

    func name(_ v: Int) {
        guard phase == .playing, stage == .name else { return }
        picked = v
        if v == r.x {
            stage = .done
            revealed = true
            verdict = LbVerdict(text: "\(r.letter) = \(r.x)", good: true)
            Sfx.play(.coin)
            hit(points: 1 + r.kind / 2)
            later(1.7) { $0.next() }
        } else {
            stage = .demo
            revealed = true
            verdict = LbVerdict(text: "\(r.letter) = \(r.x)", good: false)
            miss(delay: 2.4)
            later(2.4) { m in if !m.dying { m.next() } }
        }
    }

    func write(_ i: Int) {
        guard phase == .playing, stage == .write else { return }
        picked = i
        if i == eqRight {
            Sfx.play(.sparkle, volume: 0.5)
            stage = .solve
            lines = [line(eqChoices[i], "")]
        } else {
            stage = .demo
            miss(delay: 2.4 + Double(demoLength()) * 2.0 + 2.0)
            later(1.6) { m in
                m.lines = [m.line(m.eqChoices[m.eqRight], "")]
                m.verdict = LbVerdict(text: "Watch", good: false)
                m.later(0.8) { $0.demoStep() }
            }
        }
    }

    // MARK: A miss: rewind to level, then show the moves

    private func fail(_ why: String) {
        guard stage == .solve else { return }
        stage = .demo
        verdict = LbVerdict(text: why, good: false)
        let steps = demoLength()
        miss(delay: 2.0 + Double(steps) * 2.0 + 2.2)
        later(1.3) { m in
            // Everything goes back on, and the beam swings level.
            m.held = []; m.heldFrom = -1; m.split = nil
            m.L = m.canon(m.base.0, m.L); m.R = m.canon(m.base.1, m.R)
            m.leader = nil
            m.verdict = LbVerdict(text: "Watch", good: false)
            m.later(0.7) { m in m.r.free ? m.demoFree() : m.demoStep() }
        }
    }

    private func demoLength() -> Int {
        var l = base.0, rr = base.1, n = 0
        while let st = libraPlan(l, rr), let nx = libraApply(st, l, rr), n < 8 { (l, rr) = nx; n += 1 }
        return n
    }

    private func demoFree() {
        // Fill the light pan up to the heavy one.
        let heavy = max(base.0.c, base.1.c)
        let light = base.0.c < base.1.c ? 0 : 1
        setItems(light, canon(LbPan(s: 0, c: heavy), items(light)))
        Sfx.play(.thud, volume: 0.4)
        verdict = LbVerdict(text: "\(heavy) and \(heavy)", good: true)
        later(1.8) { m in if !m.dying { m.next() } }
    }

    /// One planned move, both halves, then the next (until the sack is alone and named).
    private func demoStep() {
        guard let st = libraPlan(base.0, base.1) else {
            revealed = true
            verdict = LbVerdict(text: "\(r.letter) = \(r.x)", good: true)
            Sfx.play(.sparkle)
            later(2.0) { m in if !m.dying { m.next() } }
            return
        }
        switch st {
        case .pop(let side, let n):
            popBalloon(side)
            later(0.8) { m in m.addWeight(1 - side, n); m.evaluate(); m.later(0.9) { $0.demoStep() } }
        case .take(let s, let c):
            takeOff(0, s: s, c: c)
            later(0.8) { m in m.takeOff(1, s: s, c: c); m.evaluate(); m.later(0.9) { $0.demoStep() } }
        case .split(let k):
            doSplit(k)
            later(2.0) { $0.demoStep() }
        }
    }

    private func takeOff(_ side: Int, s: Int, c: Int) {
        let now = panState(items(side))
        let a = geo.anchor[side]
        spawnDebris(canonicalKinds(LbPan(s: s, c: c), apples: r.apples), at: CGPoint(x: a.x, y: a.y - 30))
        setItems(side, canon(now - LbPan(s: s, c: c), items(side)))
        Sfx.play(.tick, volume: 0.6)
    }

    private func addWeight(_ side: Int, _ n: Int) {
        setItems(side, canon(panState(items(side)) + LbPan(s: 0, c: n), items(side)))
        Sfx.play(.thud, volume: 0.4)
    }

    private func popBalloon(_ side: Int) {
        var arr = items(side)
        guard let i = arr.firstIndex(where: { if case .balloon = $0.k { return true }; return false }) else { return }
        let b = arr.remove(at: i)
        setItems(side, arr)
        debris.append(LbDebris(id: b.id, k: b.k, p: balloonCenter(side: side, a: geo.anchor[side]), t0: now, vx: 0))
        Sfx.play(.pop)
    }

    // MARK: Autoplayer

    /// One decision per puzzle (not per step): a wrong puzzle slips at ONE step — writing the
    /// equation, a move on the pans, or naming the sack — chosen at random; every other step is right.
    private var botFor = -1, botSlip: Stage?
    override func botAct(correct: Bool) {
        if botFor != roundID {
            botFor = roundID
            let steps: [Stage] = r.free ? [.solve] : [.solve, .name] + (r.write ? [.write] : [])
            botSlip = correct ? nil : steps.botPick()
        }
        let ok = botSlip != stage
        switch stage {
        case .write:
            write(ok ? eqRight : eqChoices.indices.filter { $0 != eqRight }.botPick() ?? eqRight)
        case .name:
            name(ok ? r.x : (numChoices.filter { $0 != r.x }.botPick() ?? r.x + 1))
        case .solve:
            guard canTouch else { return }
            if leader != nil { undoPending(); return }
            if r.free {
                let lw = panState(L).c, rw = panState(R).c
                let light = lw < rw ? 0 : 1
                if ok {
                    // One apple at a time, like a child, onto the lighter pan.
                    pickTray(.apple); drop(onto: light, at: geo.anchor[light])
                } else {
                    // Too many in one handful.
                    held = (0...abs(rw - lw)).map { _ in newItem(.apple) }; heldFrom = 2
                    drop(onto: light, at: geo.anchor[light])
                }
                return
            }
            if ok {
                guard let st = libraPlan(base.0, base.1) else { return }
                switch st {
                case .pop(let side, let n):
                    if let b = items(side).first(where: { if case .balloon = $0.k { return true }; return false }) { tap(b.id, side: side) }
                    addWeight(1 - side, n); evaluate()
                case .take(let s, let c):
                    takeOff(0, s: s, c: c); takeOff(1, s: s, c: c); leader = 0; evaluate()
                case .split(let k):
                    doSplit(k)
                }
            } else {
                // A one-sided move: weight off one pan, a different amount off the other.
                let ones0 = panState(L).c, ones1 = panState(R).c
                if ones0 >= 2 && ones1 >= 1 {
                    takeOff(0, s: 0, c: 2); leader = 0; takeOff(1, s: 0, c: 1); evaluate()
                } else if base.0.s > 0 {
                    takeOff(0, s: 1, c: 0); leader = 0
                    if ones1 >= 1 { takeOff(1, s: 0, c: 1) }
                    evaluate()
                } else {
                    takeOff(1, s: 1, c: 0); leader = 1
                    if ones0 >= 1 { takeOff(0, s: 0, c: 1) }
                    evaluate()
                }
                if stage == .solve { fail("Not the same!") }
            }
        default:
            break
        }
    }
}

// MARK: - View

struct TempleLibraView: View {
    let onClose: () -> Void
    @StateObject private var model = LibraModel()

    var body: some View {
        ArcadeShell(model: model,
                    spec: GameID.libra.spec ?? GameSpec(title: "Libra", mechanic: "balance", premise: "", game: .libra),
                    accent: Lu.gold, onClose: { LibraryVoice.stop(); onClose() },
                    backdrop: { Treasury() }) {
            LibraPlay(model: model)
        }
        .onDisappear { LibraryVoice.stop() }
    }
}

/// The treasury: warm ochre walls, a painted frieze, two marble columns, hanging lamps, a mosaic floor.
private struct Treasury: View {
    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            ZStack(alignment: .topLeading) {
                LinearGradient(colors: [Color(hex: 0x5a2219), Color(hex: 0x9a4430), Color(hex: 0xbe6a43)],
                               startPoint: .top, endPoint: .bottom)
                // Lamp glow behind the balance.
                RadialGradient(colors: [Color(hex: 0xffd88a).opacity(0.38), .clear], center: UnitPoint(x: 0.5, y: 0.36),
                               startRadius: 10, endRadius: w * 0.75)
                // Frieze band: a gilt key pattern.
                Rectangle().fill(Color(hex: 0x3c1a14)).frame(width: w, height: 20).offset(y: h * 0.115)
                HStack(spacing: 9) {
                    ForEach(0..<18, id: \.self) { _ in
                        Image(systemName: "square.split.diagonal.fill").font(.system(size: 9))
                            .foregroundStyle(Color(hex: 0xd9a441).opacity(0.65))
                    }
                }
                .frame(width: w).offset(y: h * 0.115 + 5)
                // Wall panels (Pompeian red boxes).
                ForEach([0.18, 0.82], id: \.self) { fx in
                    RoundedRectangle(cornerRadius: 2).stroke(Color(hex: 0xe8b46a).opacity(0.28), lineWidth: 2)
                        .frame(width: w * 0.26, height: h * 0.3).position(x: w * fx, y: h * 0.55)
                }
                ForEach([0.035, 0.965], id: \.self) { fx in
                    Column().frame(width: 30, height: h * 0.66).position(x: w * fx, y: h * 0.5)
                }
                // Hanging lamps.
                ForEach([0.2, 0.8], id: \.self) { fx in
                    VStack(spacing: 0) {
                        Rectangle().fill(Color(hex: 0x2a140c)).frame(width: 1.5, height: h * 0.07)
                        Text("🪔").font(.system(size: 22))
                            .shadow(color: Color(hex: 0xffcf6a).opacity(0.9), radius: 10)
                    }
                    // Hung from the play area's top, like the prompt card in front of them (62 pt + 82 =
                    // the old h × 0.165 on an iPhone Pro), so they peek out the same on every screen.
                    .position(x: w * fx, y: LudusStage<EmptyView>.arcadeTop + 82)
                }
                // Mosaic floor
                Canvas { ctx, sz in
                    let top = sz.height * 0.82
                    ctx.fill(Path(CGRect(x: 0, y: top, width: sz.width, height: sz.height - top)), with: .color(Color(hex: 0xd8c39a)))
                    let s: CGFloat = 18
                    var row = 0
                    var y = top
                    while y < sz.height {
                        var x: CGFloat = row % 2 == 0 ? 0 : -s / 2
                        while x < sz.width {
                            let i = Int(x / s) + row
                            let hex: UInt = i % 5 == 0 ? 0x8c3b24 : (i % 3 == 0 ? 0xbfa070 : 0xe6d4ad)
                            ctx.fill(Path(roundedRect: CGRect(x: x + 1, y: y + 1, width: s - 2, height: s - 2), cornerRadius: 2),
                                     with: .color(Color(hex: hex)))
                            x += s
                        }
                        y += s; row += 1
                    }
                    ctx.fill(Path(CGRect(x: 0, y: top - 6, width: sz.width, height: 6)), with: .color(Color(hex: 0x5a2618)))
                }
            }
        }
    }
}

private struct Column: View {
    var body: some View {
        VStack(spacing: 0) {
            RoundedRectangle(cornerRadius: 3).fill(Color(hex: 0xefe6d2)).frame(height: 14)
            HStack(spacing: 3) {
                ForEach(0..<5, id: \.self) { _ in
                    Rectangle().fill(LinearGradient(colors: [Color(hex: 0xf4ecda), Color(hex: 0xcfc4ab)], startPoint: .leading, endPoint: .trailing))
                }
            }
            .padding(.horizontal, 4)
            RoundedRectangle(cornerRadius: 3).fill(Color(hex: 0xefe6d2)).frame(height: 14)
        }
        .shadow(color: .black.opacity(0.25), radius: 6, x: 3)
    }
}

/// The beam's spring: the angle chases its target with a little overshoot and wobble.
private final class LbPhys {
    var th = 0.0, om = 0.0, last = 0.0
    func step(_ target: Double, _ now: Double) -> Double {
        let dt = last == 0 ? 0 : min(1.0 / 20, max(0, now - last))
        last = now
        let h = dt / 3
        for _ in 0..<3 {
            let acc = -55 * (th - target) - 4.2 * om
            om += acc * h
            th += om * h
        }
        return th
    }
}

/// The play area's fixed geometry.
private struct LbGeo {
    let w: CGFloat, h: CGFloat
    let pivot: CGPoint
    let arm: CGFloat
    let baseY: CGFloat
    let slateY: CGFloat
    let trayY: CGFloat
    init(_ size: CGSize, top: CGFloat) {
        w = size.width; h = size.height
        let py = max(top + 118, size.height * 0.27)
        pivot = CGPoint(x: w / 2, y: py)
        arm = min(w * 0.29, 150)
        baseY = py + LB.hang + 70
        slateY = py + LB.hang + 70 + 84
        trayY = size.height - 150
    }
    var trayLeft: CGPoint { CGPoint(x: w / 2 - 56, y: trayY) }
    var trayRight: CGPoint { CGPoint(x: w / 2 + 56, y: trayY) }
}

private struct LibraPlay: View {
    @ObservedObject var model: LibraModel
    @Environment(\.ludusHUDOnTop) private var hudOnTop
    @State private var phys = LbPhys()
    @State private var finger: CGPoint?
    @State private var tapTarget: (id: Int, side: Int)?
    @State private var touchStart: CGPoint?
    static let space = "libraPlay"

    private var r: LRound { model.r }

    var body: some View {
        GeometryReader { g in
            let G = LbGeo(g.size, top: (hudOnTop ? 58 : 12) + 56)
            ZStack(alignment: .topLeading) {
                scene(G)
                controls(G)
            }
            .coordinateSpace(name: Self.space)
        }
    }

    // MARK: The live scene (beam, pans, everything you can touch)

    private func scene(_ G: LbGeo) -> some View {
        GameClock(model.phase) { now in
            let t = now.timeIntervalSinceReferenceDate
            let th = phys.step(model.targetAngle, t)
            let rad = th * .pi / 180
            let dx = G.arm * CGFloat(cos(rad)), dy = G.arm * CGFloat(sin(rad))
            let ends = [CGPoint(x: G.pivot.x - dx, y: G.pivot.y - dy), CGPoint(x: G.pivot.x + dx, y: G.pivot.y + dy)]
            let anchors = ends.map { CGPoint(x: $0.x, y: $0.y + LB.hang) }
            let _ = { model.geo.anchor = anchors }()
            ZStack(alignment: .topLeading) {
                Color.clear
                stand(G)
                chains(ends: ends, anchors: anchors)
                ForEach(0..<2, id: \.self) { side in
                    PanBowl().frame(width: LB.panW, height: 24).position(x: anchors[side].x, y: anchors[side].y + 10)
                    deltaChip(side).position(x: anchors[side].x, y: anchors[side].y + 36)
                }
                beam(G, th: th, ends: ends)
                ForEach(0..<2, id: \.self) { side in panItems(side, anchor: anchors[side], t: t) }
                ForEach(0..<2, id: \.self) { side in pieceMarker(side, anchor: anchors[side]) }
                needle(G, th: th)
                tray(G)
                debrisLayer(G, t: t)
                heldLayer
            }
            .frame(width: G.w, height: G.h)
            .contentShape(Rectangle())
            .gesture(touch(G))
        }
    }

    private func stand(_ G: LbGeo) -> some View {
        ZStack(alignment: .topLeading) {
            RoundedRectangle(cornerRadius: 6)
                .fill(LinearGradient(colors: [Color(hex: 0xe0a64e), Color(hex: 0x8a5a22), Color(hex: 0x5e3a14)], startPoint: .leading, endPoint: .trailing))
                .frame(width: 18, height: G.baseY - G.pivot.y)
                .position(x: G.pivot.x, y: (G.baseY + G.pivot.y) / 2)
            // Bands on the post.
            ForEach([0.3, 0.62], id: \.self) { f in
                Capsule().fill(Color(hex: 0xf2c66c)).frame(width: 26, height: 7)
                    .position(x: G.pivot.x, y: G.pivot.y + (G.baseY - G.pivot.y) * f)
            }
            Trapezoid().fill(LinearGradient(colors: [Color(hex: 0xb07a34), Color(hex: 0x6a4216)], startPoint: .top, endPoint: .bottom))
                .frame(width: 130, height: 26).position(x: G.pivot.x, y: G.baseY)
            RoundedRectangle(cornerRadius: 3).fill(Color(hex: 0x4a2c10)).frame(width: 160, height: 9)
                .position(x: G.pivot.x, y: G.baseY + 16)
        }
    }

    private func chains(ends: [CGPoint], anchors: [CGPoint]) -> some View {
        Canvas { ctx, _ in
            for i in 0..<2 {
                var p = Path()
                for dx in [-LB.panW / 2 + 6, 0, LB.panW / 2 - 6] {
                    p.move(to: ends[i]); p.addLine(to: CGPoint(x: anchors[i].x + dx, y: anchors[i].y))
                }
                ctx.stroke(p, with: .color(Color(hex: 0x3a2410)), style: StrokeStyle(lineWidth: 3, lineCap: .round, dash: [4, 2.5]))
                ctx.stroke(p, with: .color(Color(hex: 0xd9a95a).opacity(0.7)), style: StrokeStyle(lineWidth: 1.2, lineCap: .round, dash: [4, 2.5]))
            }
        }
        .allowsHitTesting(false)
    }

    private func beam(_ G: LbGeo, th: Double, ends: [CGPoint]) -> some View {
        ZStack(alignment: .topLeading) {
            Capsule()
                .fill(LinearGradient(colors: [Color(hex: 0xffe39a), Color(hex: 0xd69a3c), Color(hex: 0x8a5a1e)], startPoint: .top, endPoint: .bottom))
                .overlay(Capsule().stroke(Color(hex: 0x5e3a12), lineWidth: 2))
                .frame(width: G.arm * 2 + 26, height: 15)
                .rotationEffect(.degrees(th))
                .position(G.pivot)
            ForEach(0..<2, id: \.self) { i in
                Circle().fill(RadialGradient(colors: [Color(hex: 0xfff0b8), Color(hex: 0xb07a2a)], center: .topLeading, startRadius: 1, endRadius: 14))
                    .overlay(Circle().stroke(Color(hex: 0x5e3a12), lineWidth: 1.5))
                    .frame(width: 16, height: 16).position(ends[i])
            }
            Circle().fill(RadialGradient(colors: [Color(hex: 0xfff0b8), Color(hex: 0xc8902e)], center: .topLeading, startRadius: 2, endRadius: 22))
                .overlay(Circle().stroke(Color(hex: 0x5e3a12), lineWidth: 2))
                .frame(width: 26, height: 26).position(G.pivot)
        }
    }

    /// The examen: the tongue above the pivot that shows level, against a little gilt arc.
    private func needle(_ G: LbGeo, th: Double) -> some View {
        let level = abs(th) < 0.6 && abs(phys.om) < 4 && model.targetAngle == 0
        return ZStack {
            LbArc().stroke(Color(hex: 0x3a2410).opacity(0.55), style: StrokeStyle(lineWidth: 5, lineCap: .round))
                .frame(width: 70, height: 70)
            Capsule().fill(Color(hex: level ? Lu.mint : 0xfff0b8)).frame(width: 4, height: 12).offset(y: -35)
            Capsule().fill(LinearGradient(colors: [Color(hex: 0xfff0b8), Color(hex: 0xb07a2a)], startPoint: .top, endPoint: .bottom))
                .frame(width: 6, height: 34)
                .offset(y: -17)
                .rotationEffect(.degrees(th))
                .shadow(color: level ? Color(hex: Lu.mint) : .clear, radius: 6)
        }
        .frame(width: 70, height: 70)
        .position(G.pivot)
        .allowsHitTesting(false)
    }

    // MARK: Pans

    /// An accessibility handle on a loose piece (a 1 or an apple) on each pan — for VoiceOver and
    /// for UI tests, which find pieces by it instead of by screen coordinates.
    /// A pan holding only tens (a lone 10) marks a ten instead ("libra.pan0.ten"): tap it to break it.
    @ViewBuilder private func pieceMarker(_ side: Int, anchor a: CGPoint) -> some View {
        let placed = panLayout(model.items(side), at: a)
        if let pl = placed.last(where: { $0.it.k == .one || $0.it.k == .apple }) {
            marker(pl, label: pl.it.k == .apple ? "An apple" : "A 1 weight", id: "libra.pan\(side).piece")
        } else if let pl = placed.first(where: { $0.it.k == .ten }) {
            marker(pl, label: "A 10 weight", id: "libra.pan\(side).ten")
        }
    }

    private func marker(_ pl: LbPlaced, label: String, id: String) -> some View {
        Rectangle().fill(Color.white.opacity(0.001))
            .frame(width: pl.rect.width, height: pl.rect.height)
            .position(x: pl.rect.midX, y: pl.rect.midY)
            .allowsHitTesting(false)
            .accessibilityElement()
            .accessibilityLabel(label)
            .accessibilityIdentifier(id)
    }

    private func panItems(_ side: Int, anchor a: CGPoint, t: Double) -> some View {
        let arr = model.items(side)
        let sp = model.split
        return ZStack(alignment: .topLeading) {
            if let sp, sp.ok {
                splitGroups(side, anchor: a, sp: sp, t: t)
            } else {
                ForEach(panLayout(arr, at: a)) { pl in
                    glyph(pl.it, t: t)
                        .frame(width: pl.rect.width, height: pl.rect.height)
                        .position(x: pl.rect.midX, y: pl.rect.midY)
                }
                if let sp, !sp.ok {
                    // Dividers that can't make equal groups.
                    ForEach(1..<sp.k, id: \.self) { i in
                        Rectangle().fill(Color(hex: 0xff6a5a))
                            .frame(width: 2.5, height: 70)
                            .position(x: a.x - LB.panW / 2 + LB.panW * CGFloat(i) / CGFloat(sp.k), y: a.y - 34)
                    }
                }
            }
            ForEach(arr.filter { if case .balloon = $0.k { return true }; return false }) { b in
                balloon(b, side: side, a: a, t: t)
            }
        }
    }

    private func splitGroups(_ side: Int, anchor a: CGPoint, sp: LbSplit, t: Double) -> some View {
        let p = panState(model.items(side))
        let per = LbPan(s: p.s / sp.k, c: p.c / sp.k)
        let kinds = canonicalKinds(per, apples: r.apples)
        let colW = LB.panW / CGFloat(sp.k)
        let scale = min(1, max(0.5, colW / 52))
        let e = t - sp.t0
        return ZStack(alignment: .topLeading) {
            ForEach(0..<sp.k, id: \.self) { g in
                let cx = a.x - LB.panW / 2 + colW * (CGFloat(g) + 0.5)
                let items = kinds.enumerated().filter { if case .balloon = $0.element { return false }; return true }
                    .map { LbItem(id: g * 1000 + $0.offset, k: $0.element) }
                let fade = g == 0 ? 1 : max(0, min(1, 1 - (e - 0.55) / 0.5))
                ForEach(panLayout(items, at: CGPoint(x: cx, y: a.y), rowMax: colW - 4, scale: scale)) { pl in
                    glyph(pl.it, t: t)
                        .frame(width: pl.rect.width / scale, height: pl.rect.height / scale)
                        .scaleEffect(scale)
                        .frame(width: pl.rect.width, height: pl.rect.height)
                        .position(x: pl.rect.midX, y: pl.rect.midY + (g == 0 ? 0 : CGFloat(max(0, e - 0.55)) * 60))
                        .opacity(fade)
                }
                if g > 0 {
                    Rectangle().fill(Color(hex: Lu.mint).opacity(max(0, 1 - e)))
                        .frame(width: 2, height: 60).position(x: a.x - LB.panW / 2 + colW * CGFloat(g), y: a.y - 30)
                }
            }
            if per.c < 0 {
                LbBalloon(n: -per.c).frame(width: 50, height: 60).position(balloonCenter(side: side, a: a))
            }
        }
    }

    @ViewBuilder private func glyph(_ it: LbItem, t: Double) -> some View {
        switch it.k {
        case .sack:
            let swing = sin(t * 10 + Double(it.id)) * min(8, abs(phys.om) * 0.35)
            let poke = max(0, 1 - (t - model.kick) / 0.6)
            SackIcon(label: model.revealed ? "\(r.x)" : r.letter, size: 44, glow: model.revealed)
                .rotationEffect(.degrees(swing + sin(t * 26) * 7 * poke + sin(t * 1.3 + Double(it.id)) * 1.2), anchor: .bottom)
        case .ten: LbTen()
        case .one: LbOne()
        case .apple: Text("🍎").font(.system(size: 22))
        case .balloon(let n): LbBalloon(n: n)
        }
    }

    private func balloon(_ b: LbItem, side: Int, a: CGPoint, t: Double) -> some View {
        let c0 = balloonCenter(side: side, a: a)
        let c = CGPoint(x: c0.x + CGFloat(sin(t * 1.1 + Double(side))) * 3, y: c0.y + CGFloat(sin(t * 1.7 + Double(side))) * 3)
        let tie = CGPoint(x: a.x + (side == 0 ? -54 : 54), y: a.y - 2)
        return ZStack(alignment: .topLeading) {
            Path { p in
                p.move(to: CGPoint(x: c.x, y: c.y + 30))
                p.addQuadCurve(to: tie, control: CGPoint(x: (c.x + tie.x) / 2 + 8, y: (c.y + tie.y) / 2))
            }
            .stroke(Color.white.opacity(0.85), lineWidth: 1.5)
            if case .balloon(let n) = b.k {
                LbBalloon(n: n).frame(width: 50, height: 60).position(c)
            }
        }
    }

    /// Under each pan, while a move is half made: what has changed on it so far.
    @ViewBuilder private func deltaChip(_ side: Int) -> some View {
        if model.leader != nil && model.stage == .solve && !r.free {
            let (dL, dR) = model.pendingDelta
            let dd = side == 0 ? dL : dR
            let same = dL == dR
            Text(dd == .zero ? "?" : chipTag(dd, r.letter))
                .font(luFont(17)).foregroundStyle(Color(hex: dd == .zero ? Lu.ink : (same ? Lu.mint : 0xffd27a)))
                .padding(.horizontal, 10).padding(.vertical, 3)
                .background(Capsule().fill(Color.black.opacity(0.5)))
                .allowsHitTesting(false)
        }
    }

    // MARK: Tray (basket of apples / rack of weights to ADD)

    @ViewBuilder private func tray(_ G: LbGeo) -> some View {
        if r.tray && (model.stage == .solve || model.stage == .demo) {
            ZStack {
                RoundedRectangle(cornerRadius: 14)
                    .fill(LinearGradient(colors: [Color(hex: 0x8a5a2b), Color(hex: 0x5e3a18)], startPoint: .top, endPoint: .bottom))
                    .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(hex: 0x3a220c), lineWidth: 2))
                    .frame(width: 220, height: 78)
                if r.apples {
                    HStack(spacing: 10) {
                        Text("🧺").font(.system(size: 44))
                        VStack(spacing: -4) {
                            Text("🍎🍎").font(.system(size: 18))
                            Text("🍎🍎🍎").font(.system(size: 18))
                        }
                        Text("drag").font(luFont(13, .heavy)).foregroundStyle(Color(hex: 0xf3e2c0).opacity(0.8))
                    }
                } else {
                    HStack(spacing: 30) {
                        LbOne().frame(width: 30, height: 30)
                        LbTen().frame(width: 20, height: 58)
                    }
                    Text("add").font(luFont(13, .heavy)).foregroundStyle(Color(hex: 0xf3e2c0).opacity(0.75))
                        .offset(x: 82, y: 22)
                }
            }
            .position(x: G.w / 2, y: G.trayY)
            .allowsHitTesting(false)
        }
    }

    // MARK: Things in flight

    private func debrisLayer(_ G: LbGeo, t: Double) -> some View {
        ForEach(model.debris) { d in
            let e = max(0, t - d.t0)
            if case .balloon(let n) = d.k {
                LbBalloon(n: n).frame(width: 50, height: 60)
                    .scaleEffect(1 + e * 1.6).opacity(max(0, 1 - e * 3.5))
                    .position(d.p)
            } else {
                let fall = min(CGFloat(0.5 * 1500 * e * e), max(0, G.baseY + 30 - d.p.y))
                glyph(LbItem(id: d.id, k: d.k), t: t)
                    .frame(width: LB.size(d.k).width, height: LB.size(d.k).height)
                    .rotationEffect(.degrees(Double(d.vx) * e * 2))
                    .position(x: d.p.x + d.vx * CGFloat(e), y: d.p.y + fall)
                    .opacity(max(0, 1 - max(0, e - 0.45) / 0.45))
            }
        }
        .allowsHitTesting(false)
    }

    @ViewBuilder private var heldLayer: some View {
        if let f = finger, !model.held.isEmpty {
            let p = panState(model.held)
            ZStack {
                ForEach(Array(model.held.enumerated()), id: \.element.id) { i, it in
                    glyph(it, t: 0)
                        .frame(width: LB.size(it.k).width, height: LB.size(it.k).height)
                        .offset(x: CGFloat(i % 5) * 9 - CGFloat(min(model.held.count, 5) - 1) * 4.5, y: -CGFloat(i / 5) * 9)
                }
                if model.held.count > 1 || p.s > 0 {
                    Text(termString(p, r.letter == "" ? "x" : r.letter))
                        .font(luFont(16)).foregroundStyle(.white)
                        .padding(.horizontal, 7).padding(.vertical, 2)
                        .background(Capsule().fill(Color.black.opacity(0.6)))
                        .offset(y: -40)
                }
            }
            .scaleEffect(1.12)
            .shadow(color: .black.opacity(0.4), radius: 6, y: 6)
            .position(x: f.x, y: f.y - 34)
            .allowsHitTesting(false)
        }
    }

    // MARK: Touch

    private func hitItem(_ p: CGPoint) -> (LbItem, Int)? {
        for side in 0..<2 {
            let a = model.geo.anchor[side]
            if let b = model.items(side).first(where: { if case .balloon = $0.k { return true }; return false }) {
                let c = balloonCenter(side: side, a: a)
                if hypot(p.x - c.x, p.y - c.y) < 32 { return (b, side) }
            }
            for pl in panLayout(model.items(side), at: a).reversed() where pl.rect.insetBy(dx: -5, dy: -5).contains(p) {
                return (pl.it, side)
            }
        }
        // Small fingers: a touch on the bowl or just beside the heap takes the nearest piece.
        var best: (LbItem, Int, CGFloat)?
        for side in 0..<2 {
            for pl in panLayout(model.items(side), at: model.geo.anchor[side]) {
                // Vertical distance counts half: a press on the bowl just under a piece takes it.
                let dd = hypot(p.x - pl.rect.midX, (p.y - pl.rect.midY) * 0.5)
                if dd < 30, dd < (best?.2 ?? .infinity) { best = (pl.it, side, dd) }
            }
        }
        if let b = best { return (b.0, b.1) }
        return nil
    }

    private func zoneSide(_ p: CGPoint) -> Int? {
        for side in 0..<2 {
            let a = model.geo.anchor[side]
            if CGRect(x: a.x - 90, y: a.y - 165, width: 180, height: 205).contains(p) { return side }
        }
        return nil
    }

    private func hitTray(_ p: CGPoint, _ G: LbGeo) -> LbK? {
        guard r.tray, CGRect(x: G.w / 2 - 115, y: G.trayY - 45, width: 230, height: 90).contains(p) else { return nil }
        if r.apples { return .apple }
        return p.x < G.w / 2 ? .one : .ten
    }

    private func touch(_ G: LbGeo) -> some Gesture {
        DragGesture(minimumDistance: 0, coordinateSpace: .named(Self.space))
            .onChanged { v in
                guard model.canTouch else { return }
                if touchStart != v.startLocation {
                    // A new touch. (A drag cut off by a pause or a call never reaches onEnded, so
                    // don't rely on a flag it would have reset; put back anything it left held.)
                    touchStart = v.startLocation
                    tapTarget = nil
                    model.returnHeld()
                    if let (it, side) = hitItem(v.startLocation) {
                        switch it.k {
                        case .ten, .balloon, .sack: tapTarget = (it.id, side)
                        default: model.pickUp(it.id, side: side)
                        }
                    } else if let k = hitTray(v.startLocation, G) {
                        model.pickTray(k)
                    }
                }
                finger = v.location
                if let tt = tapTarget, hypot(v.translation.width, v.translation.height) > 14 {
                    if let it = model.items(tt.side).first(where: { $0.id == tt.id }) {
                        if case .balloon = it.k {} else { model.pickUp(tt.id, side: tt.side) }
                    }
                    tapTarget = nil
                }
                // Rake: sweeping ACROSS a pan gathers more of the same piece. Only a sideways sweep
                // rakes — lifting a piece off the top row and dragging it down off the pan passes over
                // the row beneath, and must not quietly take a second one with it.
                if (model.heldFrom == 0 || model.heldFrom == 1), let first = model.held.first,
                   abs(v.translation.width) > abs(v.translation.height),
                   zoneSide(v.location) == model.heldFrom,
                   v.location.y < model.geo.anchor[model.heldFrom].y - 2,
                   let pl = panLayout(model.items(model.heldFrom), at: model.geo.anchor[model.heldFrom])
                       .first(where: { $0.rect.contains(v.location) && $0.it.k == first.k }) {
                    let side = model.heldFrom, it = pl.it
                    model.pickUp(it.id, side: side)
                }
            }
            .onEnded { v in
                defer { touchStart = nil; finger = nil; tapTarget = nil }
                if let tt = tapTarget { model.tap(tt.id, side: tt.side); return }
                if !model.held.isEmpty { model.drop(onto: zoneSide(v.location), at: v.location) }
            }
    }

    // MARK: Words and buttons (above the scene)

    private func controls(_ G: LbGeo) -> some View {
        ZStack(alignment: .topLeading) {
            VStack(spacing: 0) {
                HUDSpace(58)
                plaque.frame(width: G.w - 32)
                Spacer(minLength: 0)
            }
            .frame(width: G.w, height: G.h)
            .allowsHitTesting(false)

            if let v = model.verdict {
                Text(v.text).font(luFont(v.text.count > 14 ? 19 : 26))
                    .foregroundStyle(Color(hex: v.good ? Lu.gold : 0xffd0c0))
                    .padding(.horizontal, 14).padding(.vertical, 5)
                    .background(Capsule().fill(Color.black.opacity(0.55)))
                    .shadow(color: .black.opacity(0.5), radius: 0, x: 0, y: 2)
                    .position(x: G.w / 2, y: G.pivot.y + 96)
                    .transition(.scale(scale: 0.5).combined(with: .opacity))
                    .id(v.text)
                    .allowsHitTesting(false)
            }

            if !r.free && !model.lines.isEmpty {
                slate.frame(width: min(G.w - 40, 360)).position(x: G.w / 2, y: G.slateY)
                    .allowsHitTesting(false)
            }

            if model.leader != nil && model.stage == .solve {
                Button { model.undoPending() } label: {
                    Label("Put it back", systemImage: "arrow.uturn.backward")
                        .font(luFont(15, .heavy)).foregroundStyle(Color(hex: Lu.inkDark))
                        .padding(.horizontal, 14).frame(height: 40)
                        .background(Capsule().fill(Color(hex: 0xf3e2c0)))
                }
                .buttonStyle(PressScale())
                .position(x: G.w / 2, y: G.baseY + 2)
            }

            bottom(G)
        }
        .animation(.spring(response: 0.35, dampingFraction: 0.75), value: model.verdict)
        .animation(.easeOut(duration: 0.25), value: model.stage)
        .animation(.easeOut(duration: 0.25), value: model.lines)
    }

    private var plaque: some View {
        Text(prompt)
            .font(luSerif(prompt.count > 30 ? 19 : 22, .black)).foregroundStyle(Color(hex: 0x3a2410))
            .multilineTextAlignment(.center).lineLimit(2).minimumScaleFactor(0.7)
            .padding(.vertical, 8).padding(.horizontal, 14)
            .frame(maxWidth: .infinity, minHeight: 48)
            .background(RoundedRectangle(cornerRadius: 10).fill(LinearGradient(colors: [Color(hex: 0xf6edd8), Color(hex: 0xdccba5)], startPoint: .top, endPoint: .bottom))
                .shadow(color: .black.opacity(0.35), radius: 0, x: 0, y: 4))
            .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color(hex: 0x9c7b33), lineWidth: 3))
            .transaction { $0.animation = nil }
            .accessibilityIdentifier("libra.prompt")
    }

    private var prompt: String {
        let x = r.letter
        switch model.stage {
        case .write: return "Which equation does the scale show?"
        case .name: return r.apples ? "The sack is alone! How many apples is it?" : "The sack is alone! What is \(x)?"
        case .done: return r.free ? "Just right!" : "Solved!"
        case .demo: return r.free ? "Watch: the same on each pan balances" : "Watch: the same move on both pans"
        case .solve:
            if r.free { return "Make it balance — add apples!" }
            if model.split != nil { return "Splitting both pans…" }
            if let ld = model.leader {
                let (dL, dR) = model.pendingDelta
                let need = (ld == 0 ? dL : dR) - (ld == 0 ? dR : dL)
                let other = model.items(1 - ld)
                let ones = other.filter { $0.k == .one }.count, tens = other.filter { $0.k == .ten }.count
                if need.c < 0 && ones < (-need.c) % 10 && tens > 0 { return "Tap a 10 to break it into ones" }
                return "Now do the same to the other pan!"
            }
            let (l, rr) = model.base
            if l.c < 0 || rr.c < 0 {
                return model.d < 10 ? "🎈 lifts! Pop it — then add the same to the other pan" : "Do the same to both pans — get \(x) alone"
            }
            if r.split && model.d < 6 && ((l.s > 1 && l.c == 0 && rr.s == 0) || (rr.s > 1 && rr.c == 0 && l.s == 0)) {
                return "Split both pans into equal groups"
            }
            if r.apples { return "Take the same apples off BOTH pans" }
            return model.d < 4.5 ? "Take the same off BOTH pans — get \(x) alone" : "Do the same to both pans — get \(x) alone"
        }
    }

    /// The last two lines with the move that joins them written between, as on a board:
    /// "x + 3 = 7" / "↓ take 3 off both pans" / "x = 4".
    private var slate: some View {
        let shown = Array(model.lines.suffix(2))
        return VStack(spacing: 3) {
            ForEach(Array(shown.enumerated()), id: \.element.id) { i, ln in
                let last = i == shown.count - 1
                if i > 0 && !ln.tag.isEmpty {
                    Text("↓  " + ln.tag).font(luFont(17, .heavy)).foregroundStyle(Color(hex: Lu.gold))
                        .lineLimit(1).minimumScaleFactor(0.95)
                }
                Text(ln.eq).font(luSerif(last ? 26 : 20, .black))
                    .foregroundStyle(Color(hex: 0xf4efe2).opacity(last ? 1 : 0.7))
                    .lineLimit(1).minimumScaleFactor(0.8)
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(model.lines.map { $0.tag.isEmpty ? $0.eq : "\($0.tag), \($0.eq)" }.joined(separator: "; "))
        .accessibilityIdentifier("libra.slate")
        .padding(.vertical, 8).padding(.horizontal, 14)
        .frame(maxWidth: .infinity)
        .background(RoundedRectangle(cornerRadius: 10).fill(Color(hex: 0x24302a)))
        .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color(hex: 0x8a5a2b), lineWidth: 5))
        .shadow(color: .black.opacity(0.35), radius: 4, y: 3)
    }

    private enum Panel { case write, name, split, none }
    private var panel: Panel {
        let st = model.stage
        if !model.eqChoices.isEmpty && model.lines.isEmpty && (st == .write || st == .demo) { return .write }
        if !model.numChoices.isEmpty && !r.free && (st == .name || st == .done || (st == .demo && model.picked != nil)) { return .name }
        if st == .solve && r.split { return .split }
        return .none
    }

    @ViewBuilder private func bottom(_ G: LbGeo) -> some View {
        switch panel {
        case .write:
            VStack(spacing: 10) {
                ForEach(Array(model.eqChoices.enumerated()), id: \.offset) { i, eq in
                    let shown = model.picked != nil
                    let hex: UInt = shown && i == model.eqRight ? Lu.mint : (model.picked == i ? Lu.coral : 0xf6edd8)
                    Button { model.write(i) } label: {
                        Text(eq).font(luSerif(26, .black)).foregroundStyle(Color(hex: 0x2b1606))
                            .lineLimit(1).minimumScaleFactor(0.7)
                            .frame(maxWidth: .infinity).frame(height: 54)
                            .background(RoundedRectangle(cornerRadius: 12).fill(Color(hex: hex)).shadow(color: .black.opacity(0.35), radius: 0, x: 0, y: 4))
                            .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color(hex: 0x9c7b33), lineWidth: 2.5))
                            .answerMark(right: shown && i == model.eqRight, wrong: model.picked == i && i != model.eqRight)
                    }
                    .buttonStyle(PressScale())
                    .accessibilityLabel(eq)
                }
            }
            .frame(width: min(G.w - 48, 360))
            .position(x: G.w / 2, y: G.h - 112)
        case .name:
            HStack(spacing: 12) {
                Text("\(r.letter) =").font(luSerif(30, .black)).foregroundStyle(Color(hex: 0xf6edd8))
                ForEach(model.numChoices, id: \.self) { v in
                    let hex: UInt = model.stage != .name && v == r.x ? Lu.mint : (model.picked == v ? Lu.coral : 0xf6edd8)
                    Button { model.name(v) } label: {
                        Text("\(v)").font(luFont(30)).foregroundStyle(Color(hex: 0x2b1606))
                            .frame(width: 76, height: 64)
                            .background(RoundedRectangle(cornerRadius: 14).fill(Color(hex: hex)).shadow(color: .black.opacity(0.35), radius: 0, x: 0, y: 4))
                            .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(hex: 0x9c7b33), lineWidth: 2.5))
                            .answerMark(right: model.stage != .name && v == r.x, wrong: model.picked == v && v != r.x)
                    }
                    .accessibilityLabel("\(r.letter) equals \(v)")
                    .buttonStyle(PressScale())
                    .disabled(model.stage != .name)
                }
            }
            .position(x: G.w / 2, y: G.h - 70)
        case .split:
            HStack(spacing: 8) {
                VStack(alignment: .trailing, spacing: -2) {
                    Text("SPLIT BOTH").font(luFont(13, .heavy))
                    Text("into groups").font(luFont(13, .bold))
                }
                .foregroundStyle(Color(hex: 0xf3e2c0))
                ForEach(2...5, id: \.self) { k in
                    Button { model.doSplit(k) } label: {
                        Text("\(k)").font(luFont(26)).foregroundStyle(Color(hex: 0x2b1606))
                            .frame(width: 54, height: 50)
                            .background(RoundedRectangle(cornerRadius: 12).fill(LinearGradient(colors: [Color(hex: 0xffe08a), Color(hex: Lu.gold)], startPoint: .top, endPoint: .bottom))
                                .shadow(color: .black.opacity(0.35), radius: 0, x: 0, y: 4))
                            .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color(hex: 0x7a5a12), lineWidth: 2.5))
                    }
                    .buttonStyle(PressScale())
                    .accessibilityLabel("Split both pans into \(k) groups")
                    .disabled(model.leader != nil || model.split != nil)
                    .opacity(model.leader != nil || model.split != nil ? 0.5 : 1)
                }
            }
            .padding(.horizontal, 12).padding(.vertical, 8)
            .background(RoundedRectangle(cornerRadius: 16).fill(Color(hex: 0x3c1a14).opacity(0.8)))
            .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(hex: 0x9c7b33), lineWidth: 2))
            .position(x: G.w / 2, y: G.h - 58)
        case .none:
            EmptyView()
        }
    }
}

private struct PressScale: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label.scaleEffect(configuration.isPressed ? 0.9 : 1)
            .animation(.spring(response: 0.2, dampingFraction: 0.6), value: configuration.isPressed)
    }
}

// MARK: Pieces

/// A small bronze 1-cube.
private struct LbOne: View {
    var body: some View {
        GeometryReader { g in
            let s = min(g.size.width, g.size.height)
            ZStack {
                RoundedRectangle(cornerRadius: s * 0.2)
                    .fill(LinearGradient(colors: [Color(hex: 0xe8a865), Color(hex: 0x8a5426)], startPoint: .topLeading, endPoint: .bottomTrailing))
                    .overlay(RoundedRectangle(cornerRadius: s * 0.2).stroke(Color(hex: 0x4a2c10), lineWidth: 1.2))
                Text("1").font(luFont(s * 0.6)).foregroundStyle(Color(hex: 0x2b1606))
            }
            .frame(width: s, height: s)
            .frame(width: g.size.width, height: g.size.height)
        }
    }
}

/// A tall gilt 10-bar (ten cubes' worth), its number stamped up the side.
private struct LbTen: View {
    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            ZStack {
                RoundedRectangle(cornerRadius: w * 0.25)
                    .fill(LinearGradient(colors: [Color(hex: 0xffe39a), Color(hex: 0xc58b2e), Color(hex: 0x8a5a1e)], startPoint: .leading, endPoint: .trailing))
                    .overlay(RoundedRectangle(cornerRadius: w * 0.25).stroke(Color(hex: 0x4a2c10), lineWidth: 1.2))
                VStack(spacing: 0) {
                    ForEach(0..<4, id: \.self) { _ in
                        Rectangle().fill(Color(hex: 0x6a4216).opacity(0.35)).frame(height: 1).frame(maxHeight: .infinity)
                    }
                }
                .padding(.vertical, h * 0.06)
                Text("10").font(luFont(w * 0.62)).foregroundStyle(Color(hex: 0x2b1606))
                    .fixedSize().rotationEffect(.degrees(-90))
            }
        }
    }
}

private struct LbBalloon: View {
    let n: Int
    var body: some View {
        ZStack {
            Ellipse().fill(RadialGradient(colors: [Color(hex: 0xffa898), Color(hex: 0xd8352a)], center: UnitPoint(x: 0.35, y: 0.3), startRadius: 2, endRadius: 32))
                .frame(width: 48, height: 54)
                .offset(y: -3)
            LbTriangle().fill(Color(hex: 0xb82a20)).frame(width: 9, height: 7).offset(y: 27)
            VStack(spacing: -3) {
                Text("lifts").font(luFont(13, .heavy))
                Text("\(n)").font(luFont(22))
            }
            .foregroundStyle(.white)
            .offset(y: -3)
        }
    }
}

private struct LbTriangle: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.midX, y: r.minY)); p.addLine(to: CGPoint(x: r.maxX, y: r.maxY)); p.addLine(to: CGPoint(x: r.minX, y: r.maxY))
        p.closeSubpath()
        return p
    }
}

/// A tied burlap sack with a tag.
private struct SackIcon: View {
    let label: String
    var size: CGFloat = 44
    var glow = false
    var body: some View {
        ZStack {
            SackShape().fill(LinearGradient(colors: [Color(hex: 0xe8c890), Color(hex: 0xa98450)], startPoint: .top, endPoint: .bottom))
                .overlay(SackShape().stroke(Color(hex: 0x5e4320), lineWidth: 1.5))
            Capsule().fill(Color(hex: 0x7a5228)).frame(width: size * 0.42, height: size * 0.08).offset(y: -size * 0.24)
            Group {
                if label == "x" {
                    Text(label).font(.system(size: size * 0.46, weight: .black, design: .serif)).italic()
                } else {
                    Text(label).font(luFont(size * (label.count > 2 ? 0.3 : 0.4)))
                }
            }
            .foregroundStyle(Color(hex: 0x2b1606))
            .lineLimit(1).minimumScaleFactor(0.7).frame(width: size * 0.8)
            .offset(y: size * 0.12)
        }
        .frame(width: size, height: size)
        .shadow(color: glow ? Color(hex: Lu.mint) : .clear, radius: glow ? 8 : 0)
    }
}
private struct SackShape: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.midX - r.width * 0.16, y: r.minY + r.height * 0.26))
        p.addLine(to: CGPoint(x: r.midX - r.width * 0.26, y: r.minY))
        p.addLine(to: CGPoint(x: r.midX + r.width * 0.26, y: r.minY))
        p.addLine(to: CGPoint(x: r.midX + r.width * 0.16, y: r.minY + r.height * 0.26))
        p.addQuadCurve(to: CGPoint(x: r.midX + r.width * 0.36, y: r.maxY), control: CGPoint(x: r.maxX + r.width * 0.08, y: r.midY + r.height * 0.1))
        p.addLine(to: CGPoint(x: r.midX - r.width * 0.36, y: r.maxY))
        p.addQuadCurve(to: CGPoint(x: r.midX - r.width * 0.16, y: r.minY + r.height * 0.26), control: CGPoint(x: r.minX - r.width * 0.08, y: r.midY + r.height * 0.1))
        p.closeSubpath()
        return p
    }
}

private struct PanBowl: View {
    var body: some View {
        ZStack {
            HalfBowl().fill(LinearGradient(colors: [Color(hex: 0xf0c066), Color(hex: 0x8a5f1e)], startPoint: .top, endPoint: .bottom))
            Capsule().fill(Color(hex: 0xf7d98c)).frame(height: 6).frame(maxHeight: .infinity, alignment: .top)
        }
        .shadow(color: .black.opacity(0.3), radius: 0, x: 0, y: 3)
    }
}
private struct HalfBowl: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.minY))
        p.addLine(to: CGPoint(x: r.maxX, y: r.minY))
        p.addQuadCurve(to: CGPoint(x: r.minX, y: r.minY), control: CGPoint(x: r.midX, y: r.maxY * 2))
        p.closeSubpath()
        return p
    }
}
private struct Trapezoid: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX + r.width * 0.2, y: r.minY)); p.addLine(to: CGPoint(x: r.maxX - r.width * 0.2, y: r.minY))
        p.addLine(to: CGPoint(x: r.maxX, y: r.maxY)); p.addLine(to: CGPoint(x: r.minX, y: r.maxY)); p.closeSubpath()
        return p
    }
}
/// The gilt arc behind the needle (the top third of a circle).
private struct LbArc: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.addArc(center: CGPoint(x: r.midX, y: r.midY), radius: r.width / 2, startAngle: .degrees(-120), endAngle: .degrees(-60), clockwise: false)
        return p
    }
}
