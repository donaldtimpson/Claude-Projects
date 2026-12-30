import SwiftUI

// MARK: - Leo's Clues  (Brain Benders · deduction)
//
// Leo the lion cub is hiding under one of a row of gladiator helmets. Each helmet has a coloured
// crest and a badge (🦅 🗡️ ⭐ 🌙 🔱). Clue tablets each rule some helmets out; the child works out
// the one helmet that must be Leo's and lifts it. Right — he bursts out with a "rawr!". Wrong —
// that helmet hides something silly, Leo's helmet lifts, and the tablet(s) that ruled the
// chosen helmet out glow and stamp their ✗ on it, so a miss always says WHY.
//
// The reasoning tool: tapping a tablet reads it aloud and (while that kind of clue is new) crosses
// out the helmets it rules out, tagged with the tablet's numeral. Once a kind is familiar the
// tablet only reads itself and the child crosses helmets out with the ✗ pebbles. Hearing is free.
//
// Difficulty is continuous (`d`); clue KINDS fade in by `tier` and stay on as review:
//   picture  (d 1)    "NOT 🔴", "🔵", "NOT 🦅" — 2 helmets → 3, one or two tablets, spoken aloud
//   position (d 2.5)  "next to 🦅", "left of 🗡️", "on an end" — 3 → 4 helmets, 2–3 tablets
//   logic    (d 4.5)  AND / OR (inclusive: either or both, as in Porta Custos and the Logic
//                     course) / NOT — 4 → 5 helmets, 2–3 tablets
//   grid     (d 6.5)  two hiders: Leo AND Mus the mouse; clues about each and between them
//                     ("🦁 is left of 🐭"); the ✗ pebbles become a little logic grid
//   lie      (d 8.5)  one tablet LIES: a helmet two tablets rule out can't be Leo's
// Every puzzle is brute-force checked (LCGen.problems): exactly one answer, every tablet needed,
// grid puzzles solvable one tablet at a time (no guessing), lie puzzles have exactly one helmet
// that makes exactly one tablet false. LUDUS_SELFCHECK=1 runs thousands through the same check.
// No clock anywhere: the challenge is the thinking.
//
// Now and then (from d 2.2) a BONUS round brings back the old shuffle: watch Leo's helmet as the
// helmets swap, then tap it. A bonus miss costs no heart.

// MARK: - Content

enum LCColour: Int, CaseIterable {
    case red, blue, green, yellow
    // Colour-blind safe (`CVDSafe`): the four crests differ in lightness too, and each wears its
    // pattern (red stripes, blue dots, green chevrons, yellow plain) — see `HLHelmetView`.
    var hex: UInt { [CVDSafe.red, CVDSafe.blue, CVDSafe.green, CVDSafe.yellow][rawValue] }
    var shade: UInt { [0x8a1f10, 0x173d85, 0x2f8a68, 0xc0a010][rawValue] }
    var word: String { ["red", "blue", "green", "yellow"][rawValue] }
    var pattern: SwatchPattern { [.stripes, .dots, .chevrons, .plain][rawValue] }
    var patternInk: Color { pattern.ink }
}

enum LCEmblem: Int, CaseIterable {
    case eagle, sword, star, moon, trident
    var emoji: String { ["🦅", "🗡️", "⭐", "🌙", "🔱"][rawValue] }
    var word: String { ["eagle", "sword", "star", "moon", "trident"][rawValue] }
}

struct LCLayout: Equatable {
    var colours: [LCColour]
    var emblems: [LCEmblem?]
    var n: Int { colours.count }
    func pos(_ e: LCEmblem) -> Int? { emblems.firstIndex(of: e) }
}

enum LCWho: Int { case leo, mus }

/// One hiding arrangement: which helmet Leo is under (and Mus, in two-hider puzzles).
struct LCWorld: Hashable { var leo: Int; var mus: Int? }

struct LCCell: Hashable { var who: LCWho; var h: Int }

enum LCAtom: Hashable {
    case colour(LCColour), emblem(LCEmblem), next(LCEmblem), left(LCEmblem), right(LCEmblem), end
    case nextMus, leftOfMus, rightOfMus           // Leo's helmet relative to Mus's

    var isPosition: Bool {
        switch self {
        case .next, .left, .right, .end, .nextMus, .leftOfMus, .rightOfMus: return true
        default: return false
        }
    }
    var isRelation: Bool {
        switch self { case .nextMus, .leftOfMus, .rightOfMus: return true; default: return false }
    }

    /// Does the helmet at `i` have this property? `j` = the other hider's helmet (two-hider puzzles).
    func holds(_ i: Int, other j: Int?, _ L: LCLayout) -> Bool {
        switch self {
        case .colour(let c): return L.colours[i] == c
        case .emblem(let e): return L.emblems[i] == e
        case .next(let e): guard let p = L.pos(e) else { return false }; return abs(i - p) == 1
        case .left(let e): guard let p = L.pos(e) else { return false }; return i < p
        case .right(let e): guard let p = L.pos(e) else { return false }; return i > p
        case .end: return i == 0 || i == L.n - 1
        case .nextMus: guard let j else { return false }; return abs(i - j) == 1
        case .leftOfMus: guard let j else { return false }; return i < j
        case .rightOfMus: guard let j else { return false }; return i > j
        }
    }
}

struct LCTerm: Hashable {
    var atom: LCAtom
    var not = false
}

/// One clue tablet: one term, or two joined by AND / OR (inclusive), about Leo's or Mus's helmet.
struct LCClue: Hashable {
    var who: LCWho = .leo
    var terms: [LCTerm]
    var isOr = false

    func holds(_ w: LCWorld, _ L: LCLayout) -> Bool {
        let i = who == .leo ? w.leo : (w.mus ?? w.leo)
        let j: Int? = who == .leo ? w.mus : w.leo
        var any = false, all = true
        for t in terms {
            let v = t.atom.holds(i, other: j, L) != t.not
            any = any || v; all = all && v
        }
        return isOr ? any : all
    }

    var compound: Bool { terms.count > 1 }
    var position: Bool { terms.contains { $0.atom.isPosition } }
    var relation: Bool { terms.contains { $0.atom.isRelation } }

    /// The tablet read aloud — a full sentence ("Leo's helmet is not red.").
    var spoken: String {
        let subject = who == .leo ? "Leo's helmet" : "Mus's helmet"
        let p = terms.map(Self.phrase)
        if p.count == 1 { return "\(subject) \(p[0])." }
        return isOr ? "\(subject) \(p[0]), or \(p[1]). Or both!" : "\(subject) \(p[0]), and \(p[1])."
    }

    /// While position words are new: what "left of" / "next to" exactly mean, in a short line under
    /// the tablet and spoken after it. "Left of" is ANYWHERE to the left; the 🦅 helmet itself is
    /// not next to the 🦅, so "NOT next to 🦅" allows it.
    var hint: String? {
        guard let t = terms.first(where: { $0.atom.isPosition }) else { return nil }
        switch (t.atom, t.not) {
        case (.left(let e), _): return "Anywhere to the left of the \(e.emoji) helmet"
        case (.right(let e), _): return "Anywhere to the right of the \(e.emoji) helmet"
        case (.next(let e), false): return "Right beside the \(e.emoji) helmet, either side"
        case (.next(let e), true): return "Not beside it — the \(e.emoji) helmet itself is fine"
        case (.end, false): return "The first helmet or the last one"
        case (.end, true): return "Not the first helmet, not the last one"
        case (.nextMus, false): return "Right beside Mus's helmet"
        case (.nextMus, true): return "Not beside Mus's helmet"
        case (.leftOfMus, _): return "Anywhere to the left of Mus's helmet"
        case (.rightOfMus, _): return "Anywhere to the right of Mus's helmet"
        default: return nil
        }
    }

    /// The hint as speech (badges said as words).
    var spokenHint: String? {
        guard var h = hint else { return nil }
        for e in LCEmblem.allCases { h = h.replacingOccurrences(of: e.emoji, with: e.word) }
        return h.replacingOccurrences(of: " — ", with: ". ") + "."
    }

    private static func phrase(_ t: LCTerm) -> String {
        let no = t.not
        switch t.atom {
        case .colour(let c): return no ? "is not \(c.word)" : "is \(c.word)"
        case .emblem(let e): return no ? "does not have the \(e.word)" : "has the \(e.word)"
        case .next(let e): return no ? "is not next to the \(e.word)" : "is next to the \(e.word)"
        case .left(let e): return no ? "is not left of the \(e.word)" : "is to the left of the \(e.word)"
        case .right(let e): return no ? "is not right of the \(e.word)" : "is to the right of the \(e.word)"
        case .end: return no ? "is not on an end" : "is on an end"
        case .nextMus: return no ? "is not next to Mus's" : "is next to Mus's"
        case .leftOfMus: return "is to the left of Mus's"
        case .rightOfMus: return "is to the right of Mus's"
        }
    }
}

enum LCKind: Int, CaseIterable { case picture, position, logic, grid, lie }

struct LCPuzzle {
    var kind: LCKind
    var layout: LCLayout
    var clues: [LCClue]
    var answer: LCWorld
    var liar: Int?                // index of the lying tablet (lie puzzles)
    var two: Bool { answer.mus != nil }
}

let lcRoman = ["I", "II", "III", "IV", "V"]
/// Tablet numerals as spoken ("Tablet two"), so speech matches the "II" on the tablet.
let lcSpokenNumber = ["one", "two", "three", "four", "five"]

/// "I", "I and II", "I, II and III" (or the spoken numbers).
func lcList(_ names: [String]) -> String {
    names.count <= 1 ? (names.first ?? "") : names.dropLast().joined(separator: ", ") + " and " + names.last!
}

// MARK: - Generator + checker

enum LCGen {
    static func worlds(_ n: Int, two: Bool) -> [LCWorld] {
        two ? (0..<n).flatMap { l in (0..<n).filter { $0 != l }.map { LCWorld(leo: l, mus: $0) } }
            : (0..<n).map { LCWorld(leo: $0, mus: nil) }
    }

    struct Params { var n: Int; var ks: [Int]; var colours: Int; var emblems: Bool }

    /// Size of a puzzle of `kind` at difficulty `d` (smooth within each kind).
    static func params(_ kind: LCKind, d: Double) -> Params {
        func lerp(_ a: Double, _ b: Double, _ from: Double, _ to: Double) -> Int {
            Int((a + (b - a) * max(0, min(1, (d - from) / (to - from)))).rounded())
        }
        switch kind {
        case .picture:
            // Gradus I is two helmets, one tablet (two choices); the third helmet comes in Gradus II.
            let n = d < 2 ? 2 : lerp(2, 3, 2.0, 2.3)
            return Params(n: n, ks: n == 2 ? [1] : [1, 2], colours: d < 2 ? 2 : 3, emblems: d >= 1.5)
        case .position:
            let n = lerp(3, 4, 2.5, 4.5)
            return Params(n: n, ks: n == 3 ? [2] : [2, 3], colours: 3, emblems: true)
        case .logic:
            let n = lerp(4, 5, 4.5, 6.5)
            return Params(n: n, ks: [2, 3], colours: n == 5 ? 4 : 3, emblems: true)
        case .grid:
            let n = lerp(4, 5, 7.5, 9.5)
            return Params(n: n, ks: n == 4 ? [3, 4] : [4], colours: 3, emblems: true)
        case .lie:
            let n = lerp(4, 5, 8.5, 10)
            return Params(n: n, ks: [3, 4], colours: 3, emblems: true)
        }
    }

    static func layout(_ p: Params) -> LCLayout {
        let pal = Array(LCColour.allCases.diceShuffled().prefix(max(2, p.colours)))
        var cs: [LCColour] = []
        repeat { cs = (0..<p.n).map { _ in pal.dicePick()! } } while Set(cs).count < 2
        let es: [LCEmblem?] = p.emblems ? Array(LCEmblem.allCases.diceShuffled().prefix(p.n))
                                        : Array(repeating: nil, count: p.n)
        return LCLayout(colours: cs, emblems: es)
    }

    /// Every tablet a puzzle of `kind` may use on this row of helmets.
    static func pool(_ kind: LCKind, _ L: LCLayout) -> [LCClue] {
        let cols = Set(L.colours).sorted { $0.rawValue < $1.rawValue }
        let embs = L.emblems.compactMap { $0 }
        var picture: [LCTerm] = cols.map { LCTerm(atom: .colour($0), not: true) } + embs.map { LCTerm(atom: .emblem($0), not: true) }
        // "🔵" alone on two helmets is just matching; it needs a third helmet to be a clue.
        if kind != .picture || L.n >= 3 { picture += cols.map { LCTerm(atom: .colour($0)) } }
        var position: [LCTerm] = embs.flatMap { e in
            [LCTerm(atom: .next(e)), LCTerm(atom: .next(e), not: true), LCTerm(atom: .left(e)), LCTerm(atom: .right(e))]
        }
        if L.n >= 3 { position += [LCTerm(atom: .end), LCTerm(atom: .end, not: true)] }
        func singles(_ ts: [LCTerm], _ who: LCWho = .leo) -> [LCClue] { ts.map { LCClue(who: who, terms: [$0]) } }

        switch kind {
        case .picture: return singles(picture)
        case .position: return singles(picture + position)
        case .logic, .lie:
            var out = singles(picture + position)
            // Two-part tablets: a colour, a badge or "next to a badge", joined by AND or OR.
            let atoms: [(group: Int, atom: LCAtom, emb: LCEmblem?)] =
                cols.map { (0, LCAtom.colour($0), nil) } + embs.map { (1, LCAtom.emblem($0), $0) } + embs.map { (2, LCAtom.next($0), $0) }
            for a in atoms { for b in atoms where a.group < b.group && (a.emb == nil || a.emb != b.emb) {
                for na in [false, true] { for nb in [false, true] where !(na && nb) {
                    let ta = LCTerm(atom: a.atom, not: na), tb = LCTerm(atom: b.atom, not: nb)
                    out.append(LCClue(terms: [ta, tb], isOr: true))
                    // AND with a plain badge just names the helmet — not a clue.
                    let namesIt = (a.group == 1 && !na) || (b.group == 1 && !nb)
                    if !namesIt { out.append(LCClue(terms: [ta, tb])) }
                } }
            } }
            return out
        case .grid:
            let ts = picture + position
            var out = singles(ts, .leo) + singles(ts, .mus)
            out += [LCTerm(atom: .nextMus), LCTerm(atom: .nextMus, not: true), LCTerm(atom: .leftOfMus), LCTerm(atom: .rightOfMus)]
                .map { LCClue(who: .leo, terms: [$0]) }
            return out
        }
    }

    static func meetsKind(_ p: LCPuzzle) -> Bool {
        switch p.kind {
        case .picture, .lie: return true
        case .position: return p.clues.contains { $0.position }
        case .logic: return p.clues.contains { $0.compound }
        case .grid: return p.clues.contains { $0.relation } && p.clues.contains { $0.who == .mus }
        }
    }

    /// A fresh puzzle, or nil if none turned up (the caller drops to an easier kind).
    static func make(_ kind: LCKind, _ pr: Params) -> LCPuzzle? {
        let two = kind == .grid
        let W = worlds(pr.n, two: two)
        let full: UInt32 = (1 << UInt32(W.count)) - 1
        for _ in 0..<60 {
            let L = layout(pr)
            let ai = LudusDice.int(0..<W.count)
            var seen = Set<UInt32>()
            var truths: [(LCClue, UInt32)] = [], lies: [(LCClue, UInt32)] = []
            for c in pool(kind, L).diceShuffled() {
                var m: UInt32 = 0
                for (i, w) in W.enumerated() where c.holds(w, L) { m |= 1 << UInt32(i) }
                guard m != 0, m != full, seen.insert(m).inserted else { continue }
                if m & (1 << UInt32(ai)) != 0 { truths.append((c, m)) } else { lies.append((c, m)) }
            }
            for _ in 0..<120 {
                let k = pr.ks.dicePick()!
                var pick: [(LCClue, UInt32)]
                var liar: Int?
                if kind == .lie {
                    guard truths.count >= k - 1, let f = lies.dicePick() else { break }
                    pick = Array(truths.diceShuffled().prefix(k - 1))
                    let at = LudusDice.int(0...pick.count)
                    pick.insert(f, at: at); liar = at
                } else {
                    guard truths.count >= k else { break }
                    pick = Array(truths.diceShuffled().prefix(k))
                }
                let p = LCPuzzle(kind: kind, layout: L, clues: pick.map(\.0), answer: W[ai], liar: liar)
                guard meetsKind(p), quickOK(pick.map(\.1), W, ai, lie: liar != nil, n: pr.n) else { continue }
                if problems(p).isEmpty { return p }
            }
        }
        return nil
    }

    /// Mask pre-filter (the real check is `problems`).
    private static func quickOK(_ ms: [UInt32], _ W: [LCWorld], _ ai: Int, lie: Bool, n: Int) -> Bool {
        func leoSpots(_ m: UInt32) -> Int {
            var s = Set<Int>()
            for (i, w) in W.enumerated() where m & (1 << UInt32(i)) != 0 { s.insert(w.leo) }
            return s.count
        }
        let full: UInt32 = (1 << UInt32(W.count)) - 1
        if lie {
            func candidates(_ ms: [UInt32]) -> [Int] {
                (0..<n).filter { h in ms.filter { $0 & (1 << UInt32(h)) == 0 }.count <= 1 }
            }
            let fc = (0..<n).map { h in ms.filter { $0 & (1 << UInt32(h)) == 0 }.count }
            guard fc.filter({ $0 == 1 }).count == 1, fc[ai] == 1, !fc.contains(0) else { return false }
            for c in ms.indices {
                var rest = ms; rest.remove(at: c)
                if candidates(rest).count <= 1 { return false }
            }
            return true
        }
        guard ms.reduce(full, &) == 1 << UInt32(ai) else { return false }
        for c in ms.indices {
            var rest = ms; rest.remove(at: c)
            if leoSpots(rest.reduce(full, &)) <= 1 { return false }
        }
        return true
    }

    /// The cells (hider, helmet) that tablet `c` alone rules out, given the cells still open —
    /// "is there ANY hiding arrangement using open cells where this tablet is true?"
    static func closes(_ c: LCClue, open: [LCCell: Bool], _ L: LCLayout, two: Bool) -> [LCCell] {
        let W = worlds(L.n, two: two)
        func isOpen(_ x: LCCell) -> Bool { open[x] ?? true }
        var out: [LCCell] = []
        for who in two ? [LCWho.leo, .mus] : [.leo] {
            for h in 0..<L.n where isOpen(LCCell(who: who, h: h)) {
                let ok = W.contains { w in
                    (who == .leo ? w.leo : w.mus) == h
                        && isOpen(LCCell(who: .leo, h: w.leo))
                        && (w.mus.map { isOpen(LCCell(who: .mus, h: $0)) } ?? true)
                        && c.holds(w, L)
                }
                if !ok { out.append(LCCell(who: who, h: h)) }
            }
        }
        return out
    }

    /// Which tablets rule out Leo under helmet `h`: for a one-hider puzzle every tablet false
    /// there; for two hiders the smallest set of tablets that together leave Leo no way to be there.
    static func blame(_ p: LCPuzzle, _ h: Int) -> [Int] {
        let W = worlds(p.layout.n, two: p.two).filter { $0.leo == h }
        if !p.two { return p.clues.indices.filter { !p.clues[$0].holds(W[0], p.layout) } }
        let idx = Array(p.clues.indices)
        for size in 1...max(1, idx.count) {
            var found: [[Int]] = []
            func rec(_ start: Int, _ cur: [Int]) {
                if cur.count == size {
                    if !W.contains(where: { w in cur.allSatisfy { p.clues[$0].holds(w, p.layout) } }) { found.append(cur) }
                    return
                }
                guard start < idx.count else { return }
                for i in start..<idx.count { rec(i + 1, cur + [idx[i]]) }
            }
            rec(0, [])
            if size == 1, !found.isEmpty { return found.flatMap { $0 } }
            if let f = found.first { return f }
        }
        return []
    }

    /// Brute-force audit of a puzzle; empty = sound.
    static func problems(_ p: LCPuzzle) -> [String] {
        var out: [String] = []
        let L = p.layout, n = L.n
        guard L.emblems.count == n, n >= 2 else { return ["bad layout"] }
        let embs = L.emblems.compactMap { $0 }
        if Set(embs).count != embs.count { out.append("badges repeat") }
        if Set(L.colours).count < 2 { out.append("one colour only") }
        for c in p.clues { for t in c.terms {
            switch t.atom {
            case .emblem(let e), .next(let e), .left(let e), .right(let e):
                if L.pos(e) == nil { out.append("tablet names a missing badge") }
            default: break
            }
            if t.atom.isRelation && (!p.two || c.who != .leo) { out.append("relation without Mus") }
        } }
        let W = worlds(n, two: p.two)
        for (i, c) in p.clues.enumerated() {
            let m = W.filter { c.holds($0, L) }.count
            if m == 0 || m == W.count { out.append("tablet \(i) rules nothing (or everything) out") }
        }
        if let liar = p.liar {
            if p.two { out.append("lie with two hiders") }
            let fc = (0..<n).map { h in p.clues.filter { !$0.holds(LCWorld(leo: h), L) }.count }
            let ones = (0..<n).filter { fc[$0] == 1 }
            if ones != [p.answer.leo] { out.append("lie: \(ones.count) helmets fit") }
            if fc.contains(0) { out.append("lie: a helmet makes every tablet true") }
            if p.clues[liar].holds(p.answer, L) { out.append("lie: the liar is true") }
            for c in p.clues.indices {
                var rest = p.clues; rest.remove(at: c)
                let cand = (0..<n).filter { h in rest.filter { !$0.holds(LCWorld(leo: h), L) }.count <= 1 }
                if cand.count <= 1 { out.append("lie: tablet \(c) not needed") }
            }
            return out
        }
        let sols = W.filter { w in p.clues.allSatisfy { $0.holds(w, L) } }
        if sols != [p.answer] { out.append("\(sols.count) answers") }
        for c in p.clues.indices {
            var rest = p.clues; rest.remove(at: c)
            let spots = Set(W.filter { w in rest.allSatisfy { $0.holds(w, L) } }.map(\.leo))
            if spots.count <= 1 { out.append("tablet \(c) not needed") }
        }
        // Solvable one tablet at a time (the cross-out tool alone can finish it).
        var open: [LCCell: Bool] = [:]
        var changed = true
        while changed {
            changed = false
            for c in p.clues { for x in closes(c, open: open, L, two: p.two) { open[x] = false; changed = true } }
        }
        let leoOpen = (0..<n).filter { open[LCCell(who: .leo, h: $0)] ?? true }
        if leoOpen != [p.answer.leo] { out.append("needs guessing (\(leoOpen.count) left)") }
        return out
    }

    /// A puzzle of `kind` at `d`, dropping to easier kinds if none turns up (never fails).
    static func makeChain(_ kind: LCKind, d: Double) -> LCPuzzle {
        var kind = kind
        while true {
            if let p = make(kind, params(kind, d: d)) { return p }
            guard kind != .picture, let k = LCKind(rawValue: kind.rawValue - 1) else { break }
            kind = k
        }
        return fallback()
    }

    /// The always-there easy puzzle: two helmets, "NOT 🔴".
    static func fallback() -> LCPuzzle {
        let L = LCLayout(colours: [.red, .blue], emblems: [nil, nil])
        return LCPuzzle(kind: .picture, layout: L, clues: [LCClue(terms: [LCTerm(atom: .colour(.red), not: true)])],
                        answer: LCWorld(leo: 1), liar: nil)
    }
}

/// LUDUS_SELFCHECK: thousands of puzzles across every kind and size, each re-audited; plus the
/// generator's yield (how often a kind had to fall back) and the clue sentences.
@MainActor
private func lcSelfCheck() {
    var problems: [String] = []
    var made = 0, failed = 0
    var worst: [LCKind: Double] = [:]        // slowest single make(), ms
    let start = Date()
    for kind in LCKind.allCases {
        for d in stride(from: 1.0, through: 11.0, by: 0.5) {
            let pr = LCGen.params(kind, d: d)
            for _ in 0..<40 {
                let t0 = Date()
                let made1 = LCGen.make(kind, pr)
                worst[kind] = max(worst[kind] ?? 0, Date().timeIntervalSince(t0) * 1000)
                guard let p = made1 else { failed += 1; continue }
                made += 1
                let ps = LCGen.problems(p)
                if !ps.isEmpty { problems.append("\(kind) d\(d): \(ps.joined(separator: ","))") }
                if p.layout.n != pr.n { problems.append("\(kind) size") }
                // A miss must always name at least one tablet.
                for h in 0..<p.layout.n where h != p.answer.leo {
                    if LCGen.blame(p, h).isEmpty { problems.append("\(kind) d\(d): no blame for \(h)") }
                }
            }
        }
    }
    // Gradus I (d < 2) is always two helmets, one tablet.
    for d in [1.0, 1.5, 1.99] where LCGen.params(.picture, d: d).n != 2 { problems.append("Gradus I not 2 helmets at \(d)") }
    // Hand-checked sentences.
    let s1 = LCClue(terms: [LCTerm(atom: .colour(.red), not: true)]).spoken
    if s1 != "Leo's helmet is not red." { problems.append("speech: \(s1)") }
    let s2 = LCClue(terms: [LCTerm(atom: .colour(.red)), LCTerm(atom: .emblem(.eagle))], isOr: true).spoken
    if s2 != "Leo's helmet is red, or has the eagle. Or both!" { problems.append("speech: \(s2)") }
    // Hand-built puzzle: [🔴🦅, 🔵🗡️, 🔴⭐]; "NOT 🔴" → helmet 1 only.
    let L = LCLayout(colours: [.red, .blue, .red], emblems: [.eagle, .sword, .star])
    let hp = LCPuzzle(kind: .picture, layout: L, clues: [LCClue(terms: [LCTerm(atom: .colour(.red), not: true)])],
                      answer: LCWorld(leo: 1), liar: nil)
    if !LCGen.problems(hp).isEmpty { problems.append("hand puzzle: \(LCGen.problems(hp))") }
    // "next to ⭐" on that row = helmet 1 only; "left of 🗡️" = helmet 0 only.
    if LCAtom.next(.star).holds(1, other: nil, L) == false || LCAtom.next(.star).holds(0, other: nil, L) { problems.append("next") }
    if !LCAtom.left(.sword).holds(0, other: nil, L) || LCAtom.left(.sword).holds(2, other: nil, L) { problems.append("left") }
    let ms = Int(Date().timeIntervalSince(start) * 1000)
    print("LEO SELFCHECK: \(problems.isEmpty ? "OK" : problems.prefix(12).joined(separator: " | ")) — \(made) puzzles audited, \(failed) generator misses, \(ms) ms; worst make() ms: \(LCKind.allCases.map { "\($0)=\(String(format: "%.1f", worst[$0] ?? 0))" }.joined(separator: " "))")
}

// MARK: - Model

private let hlJunk = ["🧦", "🍌", "🐸", "🥄", "🧀", "🦆", "🪶", "🍕", "🥾", "🐌", "🧽", "🥕"]

private struct HLHelmet: Identifiable, Equatable {
    let id: Int
    var slot: Int
    var junk: String
}

private enum HLStage { case show, cover, shuffle, guess, reveal }

@MainActor
private final class LeoCluesModel: ArcadeModel {
    @Published var puzzle = LCGen.fallback()
    @Published var helmets: [HLHelmet] = []
    @Published var stage = HLStage.guess
    @Published var bonus = false
    @Published var leoID = 0
    @Published var musID: Int?
    @Published var lifted: Set<Int> = []
    @Published var dropped: Set<Int> = []
    @Published var hop: [Int: CGFloat] = [:]
    @Published var picked: Int?
    @Published var right = false
    @Published var roundID = 0
    @Published var swapDur = 0.9
    /// ✗ marks the tablets made (cell → numerals of the tablets that crossed it).
    @Published var marks: [LCCell: [Int]] = [:]
    /// ✗ marks the child made with the pebbles (scratch work, never judged).
    @Published var chalk: Set<LCCell> = []
    @Published var applied: Set<Int> = []
    @Published var pulse: Int?
    @Published var blamed: [Int] = []
    @Published var helps: [Bool] = []
    /// Show + speak what position words mean (until a level past their cross-out help ends).
    @Published var showHints = false

    private var gen = 0
    private var sinceBonus = 0

    init() { super.init(key: GameID.whereLeo.rawValue) }

    /// About 75 s a level for a child: ~8 s a hider at I → 32 s by VI: 4, then 3 from IV, 2 from VI (30–75 s).
    override func perLevel(_ level: Int) -> Int { level <= 3 ? 4 : (level <= 5 ? 3 : 2) }
    override func onBegin() { sinceBonus = 0; newRound() }

    private func later(_ s: Double, _ f: @escaping () -> Void) {
        let g = gen
        DispatchQueue.main.asyncAfter(deadline: .now() + s) { [weak self] in
            guard let self, self.gen == g, self.phase == .playing else { return }
            f()
        }
    }

    var count: Int { helmets.count }
    var anyHelp: Bool { helps.contains(true) }

    func cellOut(_ c: LCCell) -> Bool {
        let m = marks[c]?.count ?? 0
        return puzzle.liar != nil ? m >= 2 : m >= 1
    }

    // MARK: Rounds

    func newRound() {
        gen += 1
        sinceBonus += 1
        var forceBonus = false
        #if DEBUG
        forceBonus = ProcessInfo.processInfo.environment["LUDUS_LEO_BONUS"] != nil   // screenshot the bonus round
        #endif
        if forceBonus || (d >= 2.2 && sinceBonus >= 5 && LudusDice.unit() < 0.3) {
            sinceBonus = 0
            newBonus()
            return
        }
        // Generated off the main thread (a two-hider puzzle can take a couple dozen ms on the
        // simulator, more on an old phone); the round starts the moment it's ready.
        let kind = LCKind(rawValue: tier([1, 2.5, 4.5, 6.5, 8.5])) ?? .picture
        let d0 = d, g = gen
        if stage == .guess { stage = .cover }     // nothing can be lifted until the new row lands
        Task.detached(priority: .userInitiated) {
            let p = LCGen.makeChain(kind, d: d0)
            await MainActor.run { [weak self] in
                guard let self, self.gen == g, self.phase == .playing else { return }
                self.start(p)
            }
        }
    }

    private func start(_ p: LCPuzzle) {
        let junk = hlJunk.diceShuffled()
        var t = Transaction(); t.disablesAnimations = true
        withTransaction(t) {
            bonus = false
            puzzle = p
            helmets = (0..<p.layout.n).map { HLHelmet(id: $0, slot: $0, junk: junk[$0]) }
            leoID = p.answer.leo; musID = p.answer.mus
            lifted = []; dropped = []; hop = [:]; picked = nil; right = false
            marks = [:]; chalk = []; applied = []; pulse = nil; blamed = []
            helps = p.clues.map { helpOn($0, p.kind) }
            showHints = d < 6.5
            stage = .guess
            roundID += 1
        }
        // The helmets thump down onto the stage, one after another.
        for i in helmets.indices {
            later(0.1 + Double(i) * 0.09) { [unowned self] in
                withAnimation(.spring(response: 0.32, dampingFraction: 0.58)) { _ = dropped.insert(i) }
                Sfx.play(.thud, volume: 0.5)
            }
        }
        // Pre-readers hear every tablet; later on a tap reads one.
        let id = roundID
        let heard: () -> Void = { [weak self] in if self?.roundID == id { self?.spokenFor = id } }
        if p.two {
            later(0.5) { LibraryVoice.say("Leo and Mus are hiding under different helmets!", then: heard) }
        } else if d < 3.5 {
            let lines = p.clues.enumerated().map { i, c in
                (p.clues.count > 1 ? "Tablet \(lcSpokenNumber[i]). " : "") + say(c)
            }
            later(0.5) { LibraryVoice.say("Where's Leo? " + lines.joined(separator: " "), then: heard) }
        } else if p.kind == .lie && d < 9.5 {
            later(0.5) { LibraryVoice.say("One tablet is a lie!", then: heard) }
        } else {
            later(0.5, heard)
        }
    }

    /// A tablet read aloud, with what its position words mean while they're new.
    private func say(_ c: LCClue) -> String {
        guard showHints, let h = c.spokenHint else { return c.spoken }
        return c.spoken + " " + h
    }

    /// While a kind of clue is new, its tablet crosses helmets out for the child. Each help ends
    /// a good while after its kind arrived and never within ~0.8 of the NEXT kind arriving
    /// (kinds arrive at 2.5 / 4.5 / 6.5 / 8.5).
    private func helpOn(_ c: LCClue, _ kind: LCKind) -> Bool {
        let until: Double
        switch kind {
        case .lie: until = 10.5
        case .grid: until = 9.5
        default: until = c.compound ? 7.5 : (c.position ? 5.5 : 3.5)
        }
        return d < until
    }

    // MARK: Play

    /// Tapping a tablet always reads it; while its help is on it also crosses out what it rules out.
    func tapClue(_ t: Int) {
        guard phase == .playing, stage == .guess, !bonus, puzzle.clues.indices.contains(t) else { return }
        LibraryVoice.say(say(puzzle.clues[t]))
        withAnimation(.easeOut(duration: 0.15)) { pulse = t }
        later(0.7) { [unowned self] in if pulse == t { withAnimation(.easeIn(duration: 0.3)) { pulse = nil } } }
        guard helps.indices.contains(t), helps[t] else { Sfx.play(.tick); return }
        applied.insert(t)
        var newCells: [LCCell] = []
        if puzzle.liar != nil {
            // Lie puzzles: every helmet this tablet calls wrong gets a tally; two tallies = out.
            for h in 0..<puzzle.layout.n where !puzzle.clues[t].holds(LCWorld(leo: h), puzzle.layout) {
                let c = LCCell(who: .leo, h: h)
                if !(marks[c] ?? []).contains(t) { newCells.append(c) }
            }
        } else {
            var open: [LCCell: Bool] = [:]
            for (c, m) in marks where !m.isEmpty { open[c] = false }
            newCells = LCGen.closes(puzzle.clues[t], open: open, puzzle.layout, two: puzzle.two)
        }
        withAnimation(.spring(response: 0.3, dampingFraction: 0.6)) {
            for c in newCells { marks[c, default: []].append(t) }
        }
        if newCells.isEmpty { Sfx.play(.tick) } else { Sfx.play(.whoosh, volume: 0.3); Haptics.light() }
    }

    /// A pebble: the child's own ✗ (scratch work).
    func toggleChalk(_ c: LCCell) {
        guard phase == .playing, stage == .guess, !bonus else { return }
        Sfx.play(.tick)
        withAnimation(.spring(response: 0.25, dampingFraction: 0.6)) {
            if chalk.contains(c) { chalk.remove(c) } else { chalk.insert(c) }
        }
    }

    func lift(_ id: Int) {
        guard phase == .playing, stage == .guess else { return }
        if bonus { liftBonus(id); return }
        stage = .reveal
        picked = id
        right = id == leoID
        withAnimation(.spring(response: 0.3, dampingFraction: 0.55)) { lifted = [id] }
        if right {
            Sfx.play(.pop)
            hit()
            if let m = musID {
                later(0.45) { [unowned self] in withAnimation(.spring(response: 0.3, dampingFraction: 0.55)) { _ = lifted.insert(m) } }
            }
            later(puzzle.liar != nil ? 2.4 : 1.7) { [unowned self] in newRound() }
        } else {
            Sfx.play(.tick)
            let b = LCGen.blame(puzzle, id)
            withAnimation(.easeOut(duration: 0.25)) {
                blamed = b
                let c = LCCell(who: .leo, h: id)
                var m = marks[c] ?? []
                for i in b where !m.contains(i) { m.append(i) }
                marks[c] = m.sorted()
            }
            let last = miss(delay: 3.0)
            later(0.8) { [unowned self] in
                withAnimation(.spring(response: 0.3, dampingFraction: 0.55)) {
                    lifted.insert(leoID)
                    if let m = musID { lifted.insert(m) }
                }
                Sfx.play(.sparkle)
            }
            // Every miss is spoken too (pre-readers can't read the line on screen).
            let spokenList = lcList(b.map { lcSpokenNumber[$0] })
            if puzzle.liar != nil {
                LibraryVoice.say("Tablets \(spokenList) \(b.count == 2 ? "both" : "all") say no. Only one tablet can lie.")
            } else if b.count == 1 {
                LibraryVoice.say("Tablet \(spokenList) says: \(puzzle.clues[b[0]].spoken)")
            } else if !b.isEmpty {
                LibraryVoice.say("Tablets \(spokenList) rule that helmet out together.")
            }
            if !last { later(3.4) { [unowned self] in newRound() } }
        }
    }

    var revealLine: String {
        guard stage == .reveal, !bonus else { return "" }
        if right {
            if let l = puzzle.liar { return "Found him! Tablet \(lcRoman[l]) was the lie." }
            return musID != nil ? "Found Leo — and Mus!" : "You found Leo! 🎉"
        }
        let names = blamed.map { lcRoman[$0] }
        let list = lcList(names)
        if puzzle.liar != nil { return "Tablets \(list) \(names.count == 2 ? "both" : "all") say no — only one can lie." }
        let who = picked == musID ? "That's Mus! " : ""
        return names.count == 1 ? "\(who)Tablet \(list) rules that one out." : "\(who)Tablets \(list) rule that one out."
    }

    // MARK: Bonus shuffle (the old game, now and then)

    private func newBonus() {
        let n = rampInt(3, 4, from: 2.2, to: 6)
        let junk = hlJunk.diceShuffled()
        var t = Transaction(); t.disablesAnimations = true
        withTransaction(t) {
            bonus = true
            puzzle = LCGen.fallback()
            helps = []
            helmets = (0..<n).map { HLHelmet(id: $0, slot: $0, junk: junk[$0]) }
            leoID = LudusDice.int(0..<n); musID = nil
            lifted = Set(helmets.map(\.id)); dropped = Set(helmets.map(\.id))
            hop = [:]; picked = nil; right = false
            marks = [:]; chalk = []; applied = []; pulse = nil; blamed = []
            stage = .show
            roundID += 1
        }
        swapDur = ramp(0.85, 0.45, from: 2, to: 9)
        later(1.8) { [unowned self] in
            withAnimation(.spring(response: 0.3, dampingFraction: 0.62)) { lifted = [] }
            stage = .cover
            Sfx.play(.thud)
            Haptics.tap(0.6)
            later(0.7) { [unowned self] in shuffle() }
        }
    }

    private func plan() -> [(Int, Int)] {
        let n = count
        return (0..<rampInt(3, 7, from: 2, to: 9)).map { _ in
            if n == 2 || LudusDice.coin() { let a = LudusDice.int(0..<(n - 1)); return (a, a + 1) }
            let s = (0..<n).diceShuffled(); return (s[0], s[1])
        }
    }

    private func shuffle() {
        stage = .shuffle
        let steps = plan()
        let gap = 0.06
        for (i, step) in steps.enumerated() {
            later(Double(i) * (swapDur + gap)) { [unowned self] in doSwap(step) }
        }
        later(Double(steps.count) * (swapDur + gap) + 0.15) { [unowned self] in
            stage = .guess
            Haptics.light()
        }
    }

    private func doSwap(_ step: (Int, Int)) {
        let (a, b) = step
        guard let ia = helmets.firstIndex(where: { $0.slot == a }),
              let ib = helmets.firstIndex(where: { $0.slot == b }) else { return }
        var arcs: [Int: CGFloat] = [:]
        withAnimation(.easeInOut(duration: swapDur)) {
            helmets[ia].slot = b; helmets[ib].slot = a
        }
        let lift = CGFloat(18 + 10 * abs(a - b))
        arcs[helmets[ia].id] = -lift; arcs[helmets[ib].id] = lift * 0.55
        withAnimation(.easeOut(duration: swapDur / 2)) { hop = arcs }
        later(swapDur / 2) { [unowned self] in withAnimation(.easeIn(duration: swapDur / 2)) { hop = [:] } }
        Sfx.play(.whoosh, volume: 0.35)
    }

    private func liftBonus(_ id: Int) {
        stage = .reveal
        picked = id
        right = id == leoID
        withAnimation(.spring(response: 0.3, dampingFraction: 0.55)) { lifted = [id] }
        if right {
            Sfx.play(.pop)
            hit()
            later(1.4) { [unowned self] in newRound() }
        } else {
            // A bonus round is a treat: a miss shows Leo but costs nothing.
            Sfx.play(.tick)
            later(0.7) { [unowned self] in
                withAnimation(.spring(response: 0.3, dampingFraction: 0.55)) { _ = lifted.insert(leoID) }
                Sfx.play(.sparkle)
            }
            later(2.2) { [unowned self] in newRound() }
        }
    }

    /// One decision per hider: right or wrong, the bot first taps every tablet that still helps
    /// (one a tick, like a child reading them), then lifts — Leo, or on a wrong round a helmet the
    /// tablets have NOT crossed out (a crossed-out one is no real choice). It waits for the tablets
    /// to be read aloud first (`botReady`).
    override func botAct(correct: Bool) {
        guard stage == .guess else { return }
        let good = botRoll(roundID, correct)
        if !bonus, let t = helps.indices.first(where: { helps[$0] && !applied.contains($0) }) {
            tapClue(t); return
        }
        if good { lift(leoID); return }
        let open = helmets.filter { $0.id != leoID && (bonus || !cellOut(LCCell(who: .leo, h: $0.id))) }
        lift(open.botPick()?.id ?? leoID)
    }

    /// The tablets (and any spoken help) have been said: a child could choose now.
    private var spokenFor = -1
    override var botReady: Bool { stage != .guess || bonus || spokenFor == roundID }
}

// MARK: - Leo

/// Leo the lion cub, drawn from shapes: a fluffy mane, round face, big eyes, a little body and tail.
private struct HLLeoCub: View {
    let s: CGFloat
    var happy = true
    var wave = false
    var body: some View {
        ZStack {
            // Tail
            Path { p in
                p.move(to: CGPoint(x: s * 0.62, y: s * 0.9))
                p.addCurve(to: CGPoint(x: s * 0.95, y: s * 0.55),
                           control1: CGPoint(x: s * 0.9, y: s * 0.95), control2: CGPoint(x: s * 0.98, y: s * 0.75))
            }
            .stroke(Color(hex: 0xd99a3c), style: StrokeStyle(lineWidth: s * 0.05, lineCap: .round))
            Circle().fill(Color(hex: 0x9c5a1e)).frame(width: s * 0.11).position(x: s * 0.95, y: s * 0.53)
            // Body + paws
            Ellipse().fill(Color(hex: 0xe9b04f)).frame(width: s * 0.46, height: s * 0.36).position(x: s * 0.5, y: s * 0.82)
            Ellipse().fill(Color(hex: 0xf6d9a0)).frame(width: s * 0.24, height: s * 0.22).position(x: s * 0.5, y: s * 0.84)
            Ellipse().fill(Color(hex: 0xe9b04f)).frame(width: s * 0.16, height: s * 0.1).position(x: s * 0.37, y: s * 0.97)
            Ellipse().fill(Color(hex: 0xe9b04f)).frame(width: s * 0.16, height: s * 0.1).position(x: s * 0.63, y: s * 0.97)
            // Waving arm
            Capsule().fill(Color(hex: 0xe9b04f)).frame(width: s * 0.1, height: s * 0.26)
                .rotationEffect(.degrees(wave ? 150 : 120), anchor: .bottom)
                .position(x: s * 0.3, y: s * 0.68)
            // Mane
            ForEach(0..<12, id: \.self) { i in
                let a = Double(i) / 12 * 2 * .pi
                Circle().fill(Color(hex: i % 2 == 0 ? 0xb8641f : 0xc97a2a))
                    .frame(width: s * 0.24)
                    .position(x: s * 0.5 + cos(a) * s * 0.24, y: s * 0.38 + sin(a) * s * 0.24)
            }
            // Ears
            Circle().fill(Color(hex: 0xe9b04f)).frame(width: s * 0.14).position(x: s * 0.33, y: s * 0.2)
            Circle().fill(Color(hex: 0xe9b04f)).frame(width: s * 0.14).position(x: s * 0.67, y: s * 0.2)
            Circle().fill(Color(hex: 0xf3a0a0)).frame(width: s * 0.06).position(x: s * 0.33, y: s * 0.2)
            Circle().fill(Color(hex: 0xf3a0a0)).frame(width: s * 0.06).position(x: s * 0.67, y: s * 0.2)
            // Face
            Circle().fill(Color(hex: 0xf0c060)).frame(width: s * 0.44).position(x: s * 0.5, y: s * 0.4)
            // Eyes
            ForEach([0.41, 0.59], id: \.self) { x in
                ZStack {
                    Ellipse().fill(Color(hex: 0x2a1a10)).frame(width: s * 0.07, height: s * 0.09)
                    Circle().fill(.white).frame(width: s * 0.025).offset(x: s * 0.01, y: -s * 0.018)
                }
                .position(x: s * x, y: s * 0.36)
            }
            // Cheeks
            Circle().fill(Color(hex: 0xf08a6a).opacity(0.5)).frame(width: s * 0.07).position(x: s * 0.35, y: s * 0.45)
            Circle().fill(Color(hex: 0xf08a6a).opacity(0.5)).frame(width: s * 0.07).position(x: s * 0.65, y: s * 0.45)
            // Muzzle, nose, mouth
            Ellipse().fill(Color(hex: 0xfbe6bc)).frame(width: s * 0.2, height: s * 0.13).position(x: s * 0.5, y: s * 0.47)
            Ellipse().fill(Color(hex: 0x6a3a22)).frame(width: s * 0.08, height: s * 0.05).position(x: s * 0.5, y: s * 0.43)
            if happy {
                Ellipse().fill(Color(hex: 0x8a2a2a)).frame(width: s * 0.08, height: s * 0.06).position(x: s * 0.5, y: s * 0.5)
            } else {
                Capsule().fill(Color(hex: 0x6a3a22)).frame(width: s * 0.06, height: s * 0.015).position(x: s * 0.5, y: s * 0.5)
            }
        }
        .frame(width: s, height: s)
    }
}

/// Mus the mouse (Leo's hide-and-seek partner from Mosaic Mender): grey, big pink ears, long tail.
private struct HLMouse: View {
    let s: CGFloat
    var body: some View {
        ZStack {
            Path { p in
                p.move(to: CGPoint(x: s * 0.2, y: s * 0.78))
                p.addCurve(to: CGPoint(x: s * 0.02, y: s * 0.5), control1: CGPoint(x: s * 0.0, y: s * 0.9), control2: CGPoint(x: -s * 0.04, y: s * 0.6))
            }
            .stroke(Color(hex: 0xd99aa0), style: StrokeStyle(lineWidth: s * 0.04, lineCap: .round))
            Ellipse().fill(Color(hex: 0x9a929e)).frame(width: s * 0.56, height: s * 0.44).position(x: s * 0.46, y: s * 0.74)
            Ellipse().fill(Color(hex: 0xc8c0cc)).frame(width: s * 0.26, height: s * 0.24).position(x: s * 0.5, y: s * 0.78)
            Circle().fill(Color(hex: 0xb0a8b4)).frame(width: s * 0.24).position(x: s * 0.3, y: s * 0.24)
            Circle().fill(Color(hex: 0xb0a8b4)).frame(width: s * 0.24).position(x: s * 0.7, y: s * 0.24)
            Circle().fill(Color(hex: 0xf3a8b0)).frame(width: s * 0.14).position(x: s * 0.3, y: s * 0.24)
            Circle().fill(Color(hex: 0xf3a8b0)).frame(width: s * 0.14).position(x: s * 0.7, y: s * 0.24)
            Ellipse().fill(Color(hex: 0x9a929e)).frame(width: s * 0.4, height: s * 0.36).position(x: s * 0.5, y: s * 0.42)
            ForEach([0.42, 0.58], id: \.self) { x in
                ZStack {
                    Circle().fill(Color(hex: 0x2a1a20)).frame(width: s * 0.07)
                    Circle().fill(.white).frame(width: s * 0.022).offset(x: s * 0.012, y: -s * 0.014)
                }
                .position(x: s * x, y: s * 0.4)
            }
            Circle().fill(Color(hex: 0xf08a9a)).frame(width: s * 0.07).position(x: s * 0.5, y: s * 0.5)
            ForEach([-1.0, 1.0], id: \.self) { side in
                Capsule().fill(Color(hex: 0x5a525e)).frame(width: s * 0.16, height: s * 0.012)
                    .rotationEffect(.degrees(side * 8))
                    .position(x: s * (0.5 + side * 0.13), y: s * 0.52)
            }
        }
        .frame(width: s, height: s)
    }
}

// MARK: - Helmet

/// A bronze gladiator helmet (galea): coloured crest, dome with a badge, eye grille, brim.
private struct HLHelmetView: View {
    let s: CGFloat
    var crest: LCColour = .red
    var emblem: LCEmblem?
    var glow = false
    var body: some View {
        ZStack {
            // Crest
            // Crest: colour + its pattern, so the crests part without seeing hue.
            HLCrest().fill(LinearGradient(colors: [Color(hex: crest.hex), Color(hex: crest.shade)], startPoint: .top, endPoint: .bottom),
                           pattern: crest.pattern, ink: crest.patternInk, unit: max(4, s * 0.1))
                .frame(width: s * 0.74, height: s * 0.32).position(x: s * 0.5, y: s * 0.14)
            if crest.pattern == .plain {
                ForEach(0..<6, id: \.self) { i in
                    Capsule().fill(Color(hex: crest.shade).opacity(0.6)).frame(width: s * 0.02, height: s * 0.14)
                        .position(x: s * (0.24 + 0.1 * CGFloat(i)), y: s * 0.17)
                }
            }
            // Dome
            HLDome().fill(LinearGradient(colors: [Color(hex: 0xf2d38a), Color(hex: 0xc9973e), Color(hex: 0x8a5e22)],
                                         startPoint: .topLeading, endPoint: .bottomTrailing))
                .frame(width: s * 0.86, height: s * 0.74).position(x: s * 0.5, y: s * 0.6)
            // Badge
            if let e = emblem {
                Circle().fill(Color(hex: 0xfaf0d2))
                    .overlay(Circle().stroke(Color(hex: 0x8a5e22), lineWidth: max(1.5, s * 0.025)))
                    .frame(width: s * 0.3, height: s * 0.3)
                    .position(x: s * 0.5, y: s * 0.39)
                Text(e.emoji).font(.system(size: s * 0.19)).position(x: s * 0.5, y: s * 0.395)
            }
            // Grille
            RoundedRectangle(cornerRadius: s * 0.06).fill(Color(hex: 0x3a2a1a))
                .frame(width: s * 0.42, height: s * 0.22).position(x: s * 0.5, y: s * 0.68)
            ForEach(0..<4, id: \.self) { i in
                Rectangle().fill(Color(hex: 0xc9973e)).frame(width: s * 0.025, height: s * 0.22)
                    .position(x: s * (0.38 + 0.08 * CGFloat(i)), y: s * 0.68)
            }
            Rectangle().fill(Color(hex: 0xc9973e)).frame(width: s * 0.42, height: s * 0.025).position(x: s * 0.5, y: s * 0.68)
            // Brim
            Capsule().fill(LinearGradient(colors: [Color(hex: 0xe0b860), Color(hex: 0x8a5e22)], startPoint: .top, endPoint: .bottom))
                .frame(width: s * 1.0, height: s * 0.1).position(x: s * 0.5, y: s * 0.95)
            // Shine
            Ellipse().fill(.white.opacity(0.3)).frame(width: s * 0.09, height: s * 0.2)
                .rotationEffect(.degrees(25)).position(x: s * 0.23, y: s * 0.55)
            // Rivets
            ForEach(0..<5, id: \.self) { i in
                Circle().fill(Color(hex: 0xfbe3a0)).frame(width: s * 0.04)
                    .position(x: s * (0.2 + 0.15 * CGFloat(i)), y: s * 0.86)
            }
        }
        .frame(width: s, height: s)
        .shadow(color: glow ? Color(hex: Lu.gold) : .clear, radius: glow ? 12 : 0)
    }
}

private struct HLDome: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.maxY))
        p.addCurve(to: CGPoint(x: r.midX, y: r.minY), control1: CGPoint(x: r.minX, y: r.minY + r.height * 0.3),
                   control2: CGPoint(x: r.minX + r.width * 0.2, y: r.minY))
        p.addCurve(to: CGPoint(x: r.maxX, y: r.maxY), control1: CGPoint(x: r.maxX - r.width * 0.2, y: r.minY),
                   control2: CGPoint(x: r.maxX, y: r.minY + r.height * 0.3))
        p.closeSubpath()
        return p
    }
}

private struct HLCrest: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.maxY))
        p.addQuadCurve(to: CGPoint(x: r.maxX, y: r.maxY), control: CGPoint(x: r.midX, y: r.minY - r.height * 0.6))
        p.closeSubpath()
        return p
    }
}

/// A big ✗ — red when a tablet made it, chalk-white when the child did.
private struct HLCross: View {
    let size: CGFloat
    var chalk = false
    var body: some View {
        let c = Color(hex: chalk ? 0xf6ecd4 : 0xd2322a)
        ZStack {
            Capsule().fill(c).frame(width: size * 0.13, height: size).rotationEffect(.degrees(45))
            Capsule().fill(c).frame(width: size * 0.13, height: size).rotationEffect(.degrees(-45))
        }
        .shadow(color: .black.opacity(0.5), radius: 2, y: 1)
        .opacity(chalk ? 0.85 : 0.9)
        .frame(width: size, height: size)
    }
}

// MARK: - Clue tablets

/// The picture-and-word line of a tablet: "NOT 🔴", "next to 🦅", "🔴 OR 🦅", "🐭 is left of ⭐"…
private struct LCClueLine: View {
    let clue: LCClue
    let two: Bool
    let size: CGFloat
    private var ink: Color { Color(hex: Lu.inkDark) }

    var body: some View {
        HStack(spacing: size * 0.22) {
            if two {
                Text(clue.who == .leo ? "🦁" : "🐭").font(.system(size: size * 1.05))
                Text("is").font(luFont(size * 0.72, .heavy)).foregroundStyle(ink.opacity(0.7))
            }
            ForEach(Array(clue.terms.enumerated()), id: \.offset) { i, t in
                if i > 0 {
                    Text(clue.isOr ? "OR" : "AND").font(luFont(size * 0.66, .black))
                        .foregroundStyle(Color(hex: 0x9a6a10))
                }
                term(t)
            }
        }
        .fixedSize()
    }

    @ViewBuilder private func term(_ t: LCTerm) -> some View {
        HStack(spacing: size * 0.16) {
            if t.not {
                Text("NOT").font(luFont(size * 0.56, .black)).tracking(0.5).foregroundStyle(.white)
                    .padding(.horizontal, size * 0.18).padding(.vertical, size * 0.06)
                    .background(Capsule().fill(Color(hex: 0xb02a22)))
            }
            atom(t.atom)
        }
    }

    private func word(_ s: String) -> some View {
        Text(s).font(luFont(size * 0.7, .heavy)).foregroundStyle(ink)
    }
    private func emoji(_ s: String) -> some View { Text(s).font(.system(size: size)) }

    @ViewBuilder private func atom(_ a: LCAtom) -> some View {
        switch a {
        case .colour(let c):
            // A little helmet with that crest and its colour's name: "NOT [red-crested helmet] red".
            HStack(spacing: size * 0.1) {
                HLHelmetView(s: size * 1.35, crest: c)
                word(c.word)
            }
        case .emblem(let e): emoji(e.emoji)
        case .next(let e): HStack(spacing: size * 0.14) { word("next to"); emoji(e.emoji) }
        case .left(let e): HStack(spacing: size * 0.14) { word("left of"); emoji(e.emoji) }
        case .right(let e): HStack(spacing: size * 0.14) { word("right of"); emoji(e.emoji) }
        case .end: word("on an end")
        case .nextMus: HStack(spacing: size * 0.14) { word("next to"); emoji("🐭") }
        case .leftOfMus: HStack(spacing: size * 0.14) { word("left of"); emoji("🐭") }
        case .rightOfMus: HStack(spacing: size * 0.14) { word("right of"); emoji("🐭") }
        }
    }
}

/// A marble clue tablet with its numeral. Tapped → reads aloud (and, while helping, crosses out).
private struct LCTablet: View {
    let index: Int
    let clue: LCClue
    let two: Bool
    let size: CGFloat
    let width: CGFloat
    var used = false
    var lit = false
    var blamed = false
    var invite = false
    var lie = false
    var hint: String?

    @State private var breathe = false

    var body: some View {
        HStack(spacing: 10) {
            Text(lcRoman[index]).font(luSerif(size * 0.62, .black)).foregroundStyle(Color(hex: Lu.inkDark))
                .frame(width: size * 1.35, height: size * 1.35)
                .background(Circle().fill(Color(hex: Lu.gold)))
                .overlay(Circle().stroke(Color(hex: 0x9a6a10), lineWidth: 1.5))
            Spacer(minLength: 0)
            VStack(spacing: 2) {
                LCClueLine(clue: clue, two: two, size: size)
                if let h = hint {
                    Text(h).font(luFont(max(11, size * 0.5), .semibold))
                        .foregroundStyle(Color(hex: Lu.inkDark).opacity(0.7))
                        .lineLimit(1).minimumScaleFactor(0.7)
                }
            }
            Spacer(minLength: 0)
            Image(systemName: "speaker.wave.2.fill").font(.system(size: size * 0.5, weight: .bold))
                .foregroundStyle(Color(hex: Lu.inkDark).opacity(0.35))
                .frame(width: size * 0.9)
        }
        .padding(.horizontal, 10).padding(.vertical, size * 0.3)
        .frame(width: width)
        .background(
            RoundedRectangle(cornerRadius: 12)
                .fill(LinearGradient(colors: [Color(hex: 0xf4ecda), Color(hex: 0xd9ccb0)], startPoint: .top, endPoint: .bottom))
        )
        .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color(hex: 0x8a6a3a).opacity(0.6), lineWidth: 2))
        .overlay(
            RoundedRectangle(cornerRadius: 12)
                .stroke(Color(hex: blamed ? Lu.coral : Lu.gold), lineWidth: 4)
                .shadow(color: Color(hex: blamed ? Lu.coral : Lu.gold), radius: 8)
                .opacity(lit || blamed ? 1 : (invite && breathe ? 0.85 : 0))
        )
        .overlay(alignment: .topTrailing) {
            if used {
                Image(systemName: "checkmark.circle.fill").font(.system(size: 20, weight: .bold))
                    .foregroundStyle(.white, Color(hex: Lu.mint))
                    .offset(x: 6, y: -6)
                    .transition(.scale)
            }
        }
        .overlay(alignment: .trailing) {
            if lie {
                Text("LIE!").font(luSerif(size * 0.95, .black)).tracking(2).foregroundStyle(Color(hex: 0xd2322a))
                    .padding(.horizontal, 10).padding(.vertical, 2)
                    .overlay(RoundedRectangle(cornerRadius: 6).stroke(Color(hex: 0xd2322a), lineWidth: 3))
                    .rotationEffect(.degrees(-10))
                    .padding(.trailing, 6)
                    .transition(.scale(scale: 2).combined(with: .opacity))
            }
        }
        .scaleEffect(lit ? 1.04 : 1)
        .shadow(color: .black.opacity(0.35), radius: 5, y: 3)
        .onAppear { withAnimation(.easeInOut(duration: 0.8).repeatForever(autoreverses: true)) { breathe = true } }
    }
}

// MARK: - Scene

/// Backstage at the Colosseum: a striped awning, warm lamplight, and a wooden stage.
private struct HLBackdrop: View {
    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            ZStack(alignment: .top) {
                LinearGradient(colors: [Color(hex: 0x3a1a2a), Color(hex: 0x5a2a2a), Color(hex: 0x2a1418)],
                               startPoint: .top, endPoint: .bottom)
                RadialGradient(colors: [Color(hex: 0xffc070).opacity(0.35), .clear],
                               center: UnitPoint(x: 0.5, y: 0.62), startRadius: 10, endRadius: w * 0.9)
                // Stone arches at the back
                HStack(spacing: w * 0.06) {
                    ForEach(0..<4, id: \.self) { _ in
                        HLArchShape().fill(Color(hex: 0x1a0c12).opacity(0.55))
                            .frame(width: w * 0.18, height: h * 0.26)
                    }
                }
                .position(x: w / 2, y: h * 0.42)
                // Awning: red/cream scallops
                HStack(spacing: 0) {
                    ForEach(0..<9, id: \.self) { i in
                        // Hung from the top of the play area (under the HUD), not from the screen's
                        // edge, so the question below it clears its scallops on any phone.
                        HLScallop().fill(Color(hex: i % 2 == 0 ? 0xc0392b : 0xf3e3c3))
                            .frame(width: w / 9, height: LudusStage<EmptyView>.arcadeTop + 43)
                    }
                }
                .shadow(color: .black.opacity(0.35), radius: 6, y: 4)
                // Stage floor
                VStack(spacing: 0) {
                    Spacer()
                    Rectangle().fill(Color(hex: 0x6a3e22)).frame(height: 10)
                    LinearGradient(colors: [Color(hex: 0xa8703e), Color(hex: 0x7a4a26)], startPoint: .top, endPoint: .bottom)
                        .overlay(
                            HStack(spacing: w / 7) {
                                ForEach(0..<7, id: \.self) { _ in Rectangle().fill(.black.opacity(0.12)).frame(width: 2) }
                            }
                        )
                        .frame(height: h * 0.36)
                }
            }
        }
    }
}

private struct HLScallop: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.minY))
        p.addLine(to: CGPoint(x: r.maxX, y: r.minY))
        p.addLine(to: CGPoint(x: r.maxX, y: r.maxY * 0.7))
        p.addQuadCurve(to: CGPoint(x: r.minX, y: r.maxY * 0.7), control: CGPoint(x: r.midX, y: r.maxY * 1.25))
        p.closeSubpath()
        return p
    }
}

private struct HLArchShape: Shape {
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

// MARK: - View

struct WhereLeoView: View {
    let onClose: () -> Void
    @StateObject private var model = LeoCluesModel()
    @State private var wave = false

    var body: some View {
        ArcadeShell(model: model,
                    spec: GameID.whereLeo.spec ?? GameSpec(title: "Leo's Clues", mechanic: "", premise: "", game: .whereLeo),
                    accent: Lu.tangerine, onClose: onClose,
                    backdrop: { HLBackdrop() }) {
            GeometryReader { geo in LCStage(model: model, size: geo.size, wave: wave) }
        }
        .onAppear {
            withAnimation(.easeInOut(duration: 0.4).repeatForever(autoreverses: true)) { wave = true }
            #if DEBUG
            if ProcessInfo.processInfo.environment["LUDUS_SELFCHECK"] != nil { LudusDice.quietly { lcSelfCheck() } }
            #endif
        }
    }
}

private struct LCStage: View {
    @ObservedObject var model: LeoCluesModel
    let size: CGSize
    let wave: Bool

    private var n: Int { max(1, model.count) }
    private var slotW: CGFloat { (size.width - 8) / CGFloat(n) }
    private var hs: CGFloat { min(model.count <= 3 ? 150 : 118, slotW * 0.9) }
    private var floorY: CGFloat { min(size.height * 0.72, size.height - (model.puzzle.two ? 150 : 118)) }
    private func slotX(_ slot: Int) -> CGFloat { 4 + slotW * (CGFloat(slot) + 0.5) }

    var body: some View {
        ZStack {
            VStack(spacing: 8) {
                HUDSpace(58)
                header
                if !model.bonus { tablets }
                Spacer(minLength: 0)
            }
            .frame(width: size.width, height: size.height, alignment: .top)
            ForEach(model.helmets) { h in helmet(h) }
            if !model.bonus && model.stage == .guess { pebbles }
            footer
        }
        .id(model.roundID)
        .frame(width: size.width, height: size.height)
    }

    // MARK: Header + tablets

    private var header: some View {
        let text: String
        if model.bonus {
            switch model.stage {
            case .show: text = "Bonus! Say hi to Leo 👋"
            case .cover, .shuffle: text = "Keep your eyes on Leo… 👀"
            case .guess: text = "Where's Leo? Tap his helmet!"
            case .reveal: text = model.right ? "You found him! 🎉" : "Leo was here!"
            }
        } else if model.stage == .reveal {
            text = model.revealLine
        } else if model.puzzle.liar != nil {
            text = "One tablet LIES! Where's Leo?"
        } else if model.puzzle.two {
            text = "🦁 Leo and 🐭 Mus: different helmets!"
        } else {
            text = "Leo's helmet is…"
        }
        return Text(text)
            .font(luSerif(model.stage == .reveal ? 19 : 22, .black)).foregroundStyle(Color(hex: Lu.ink))
            .multilineTextAlignment(.center)
            .lineLimit(2).minimumScaleFactor(0.7)
            .padding(.horizontal, 16).padding(.vertical, 8)
            .background(Capsule().fill(Color.black.opacity(0.4)))
            .shadow(color: .black.opacity(0.5), radius: 4)
            .padding(.horizontal, 14)
    }

    private var tablets: some View {
        let clues = model.puzzle.clues
        // A lone tablet for the youngest is big; a stack of four stays compact.
        let sz: CGFloat = clues.count == 1 ? (model.count <= 2 ? 34 : 28) : (clues.count >= 4 ? 21 : 23)
        let w = min(size.width - 28, 380)
        return VStack(spacing: clues.count >= 4 ? 7 : 9) {
            ForEach(Array(clues.enumerated()), id: \.offset) { i, c in
                LCTablet(index: i, clue: c, two: model.puzzle.two, size: sz, width: w,
                         used: model.applied.contains(i),
                         lit: model.pulse == i,
                         blamed: model.stage == .reveal && !model.right && model.blamed.contains(i),
                         invite: model.stage == .guess && model.d < 2.5 && model.helps.indices.contains(i)
                             && model.helps[i] && !model.applied.contains(i),
                         lie: model.stage == .reveal && model.puzzle.liar == i,
                         hint: model.showHints ? c.hint : nil)
                    .contentShape(Rectangle())
                    .onTapGesture { model.tapClue(i) }
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel("Tablet \(i + 1): \(c.spoken)")
                    .accessibilityAddTraits(.isButton)
            }
        }
        .animation(.spring(response: 0.35, dampingFraction: 0.6), value: model.stage == .reveal)
    }

    // MARK: Helmets

    private func helmet(_ h: HLHelmet) -> some View {
        let up = model.lifted.contains(h.id)
        let isLeo = h.id == model.leoID
        let isMus = h.id == model.musID
        let L = model.puzzle.layout
        let crest: LCColour = model.bonus ? .red : (L.colours.indices.contains(h.id) ? L.colours[h.id] : .red)
        let emblem: LCEmblem? = model.bonus ? nil : (L.emblems.indices.contains(h.id) ? L.emblems[h.id] : nil)
        let cell = LCCell(who: .leo, h: h.id)
        let tags = model.marks[cell] ?? []
        let lie = model.puzzle.liar != nil
        let out = !model.puzzle.two && (model.cellOut(cell) || model.chalk.contains(cell))
        let dropped = model.dropped.contains(h.id)
        return ZStack {
            // What's underneath
            Group {
                if isLeo {
                    HLLeoCub(s: hs * 0.9, happy: true, wave: (model.stage == .show || (model.stage == .reveal && model.right)) && wave)
                        .scaleEffect(model.stage == .reveal && model.right ? 1.15 : 1, anchor: .bottom)
                } else if isMus {
                    HLMouse(s: hs * 0.72).offset(y: hs * 0.08)
                } else {
                    Text(h.junk).font(.system(size: hs * 0.5))
                }
            }
            .offset(y: -hs * 0.02)
            .opacity(up ? 1 : 0)
            HLHelmetView(s: hs, crest: crest, emblem: emblem,
                         glow: model.stage == .reveal && isLeo && !model.right && up)
                .overlay {
                    if out && !up {
                        HLCross(size: hs * 0.78, chalk: tags.count < (lie ? 2 : 1)).offset(y: hs * 0.08)
                            .transition(.scale(scale: 1.6).combined(with: .opacity))
                    }
                }
                .overlay(alignment: .topTrailing) {
                    if !model.puzzle.two && !tags.isEmpty && !up { tagBadge(tags, lie: lie) }
                }
                .offset(y: up ? -hs * 1.05 : 0)
                .rotationEffect(.degrees(up ? -8 : 0))
                .opacity(out && !up ? 0.72 : 1)
        }
        .frame(width: hs, height: hs)
        .background(alignment: .bottom) {
            Ellipse().fill(.black.opacity(0.3)).frame(width: hs * 0.9, height: hs * 0.14).offset(y: hs * 0.05)
        }
        // Right / wrong by shape too: ✓ on Leo's helmet at the reveal, ✗ on a wrong pick.
        .answerMark(model.stage != .reveal || !up ? nil
                        : (isLeo ? .right : (h.id == model.picked && !isMus ? .wrong : nil)),
                    size: max(24, hs * 0.26), inset: 2)
        .offset(y: dropped ? 0 : -size.height * 0.6)
        .position(x: slotX(h.slot), y: floorY - hs / 2 + (model.hop[h.id] ?? 0))
        .zIndex((model.hop[h.id] ?? 0) < 0 ? 2 : 1)
        .contentShape(Rectangle())
        .onTapGesture { model.lift(h.id) }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(model.bonus ? "Helmet \(h.slot + 1)"
                            : "Helmet \(h.slot + 1): \(crest.word) crest" + (emblem.map { ", \($0.word) badge" } ?? "")
                                + (out && !up ? ", crossed out" : ""))
        .accessibilityAddTraits(.isButton)
    }

    /// The numerals of the tablets that crossed this helmet (one ✗ each in a lie puzzle).
    private func tagBadge(_ tags: [Int], lie: Bool) -> some View {
        HStack(spacing: 2) {
            if lie { Text("✗").font(luFont(13, .black)).foregroundStyle(.white) }
            Text(tags.map { lcRoman[$0] }.joined(separator: lie ? " ✗ " : " ")).font(luSerif(13, .black)).foregroundStyle(.white)
        }
        .padding(.horizontal, 6).padding(.vertical, 2)
        .background(Capsule().fill(Color(hex: 0xb02a22)))
        .overlay(Capsule().stroke(.white.opacity(0.7), lineWidth: 1))
        .fixedSize()
        .offset(x: 4, y: hs * 0.12)
        .transition(.scale.combined(with: .opacity))
    }

    // MARK: Pebbles (the child's own ✗) — a logic grid when two are hiding

    private var pebbles: some View {
        let rows: [LCWho] = model.puzzle.two ? [.leo, .mus] : [.leo]
        let chip = min(38, slotW * 0.5)
        return ZStack {
            ForEach(rows, id: \.rawValue) { who in
                let y = floorY + 12 + chip / 2 + CGFloat(who.rawValue) * (chip + 8)
                ForEach(0..<model.count, id: \.self) { h in
                    pebble(LCCell(who: who, h: h), size: chip)
                        .position(x: slotX(h), y: y)
                }
            }
        }
    }

    private func pebble(_ c: LCCell, size: CGFloat) -> some View {
        let auto = model.puzzle.two && model.cellOut(c)
        let mine = model.chalk.contains(c)
        return ZStack {
            Circle().fill(Color.black.opacity(0.45))
            Circle().stroke(Color(hex: Lu.ink).opacity(0.5), lineWidth: 1.5)
            if model.puzzle.two {
                Text(c.who == .leo ? "🦁" : "🐭").font(.system(size: size * 0.55)).opacity(auto || mine ? 0.4 : 1)
            } else if !mine {
                Text("✗").font(luFont(size * 0.5, .black)).foregroundStyle(Color(hex: Lu.ink).opacity(0.75))
            }
            if auto || mine { HLCross(size: size * 0.72, chalk: !auto) }
        }
        .frame(width: size, height: size)
        .contentShape(Circle())
        .onTapGesture { if !auto { model.toggleChalk(c) } }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(c.who == .leo ? "Leo" : "Mus") not under helmet \(c.h + 1)")
        .accessibilityValue(auto || mine ? "Crossed out" : "Open")
        .accessibilityAddTraits(.isButton)
    }

    // MARK: Footer

    @ViewBuilder private var footer: some View {
        let y = size.height - 22
        if model.bonus {
            if model.stage == .reveal, let p = model.picked, let h = model.helmets.first(where: { $0.id == p }), !model.right {
                bubble("Not Leo — \(h.junk)!", gold: false).position(x: size.width / 2, y: y)
            }
        } else if model.stage == .guess {
            let text: String = {
                if model.puzzle.liar != nil && model.anyHelp { return "Tap each tablet. Two ✗ on a helmet = not Leo." }
                if model.puzzle.two { return model.anyHelp ? "Tap tablets (again as ✗s pile up), then lift Leo." : "✗ = can't be there · tap a helmet to lift it" }
                if model.anyHelp { return "Tap a tablet to cross out empty helmets." }
                return "Tap ✗ to cross out · tap a helmet to lift it"
            }()
            Text(text).font(luFont(15, .heavy)).foregroundStyle(Color(hex: Lu.ink).opacity(0.9))
                .lineLimit(1).minimumScaleFactor(0.7)
                .padding(.horizontal, 12).padding(.vertical, 5)
                .background(Capsule().fill(Color.black.opacity(0.35)))
                .padding(.horizontal, 10)
                .position(x: size.width / 2, y: y)
        } else if model.stage == .reveal {
            if model.right {
                bubble("rawr! 🎉", gold: true).position(x: size.width / 2, y: floorY + 46)
            } else if let p = model.picked, p != model.musID, let h = model.helmets.first(where: { $0.id == p }) {
                bubble("Not Leo — \(h.junk)!", gold: false).position(x: min(max(slotX(h.slot), 90), size.width - 90), y: floorY + 46)
            }
        }
    }

    private func bubble(_ s: String, gold: Bool) -> some View {
        Text(s).font(luFont(20, .heavy)).foregroundStyle(Color(hex: gold ? Lu.gold : Lu.ink))
            .padding(.horizontal, 12).padding(.vertical, 6)
            .background(Capsule().fill(Color.black.opacity(0.45)))
            .fixedSize()
            .transition(.scale.combined(with: .opacity))
    }
}
