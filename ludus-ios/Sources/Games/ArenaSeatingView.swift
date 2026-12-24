import Combine
import SwiftUI

// MARK: - Arena Seating  (Brain Benders · logic grid)
//
// The fans are pouring in and every seat must be filled: no fan twice in a row or a column (a Latin
// square). Tap a seat, then a fan (or tap a fan, then seats; or drag a fan onto a seat). Every
// placement is checked at once: a wrong fan is flagged with the reason ("there's already a 🦁 in
// this row") and the right one is seated in its place — every miss shows the answer. The 💡 hint
// teaches the METHOD for the easiest seat (first press: where to look and why; second press: the
// answer); it also comes by itself after a quiet spell. A finished block becomes a packed arena:
// the fans do the wave and the stands behind fill up as the grid does.
//
// Difficulty is continuous (`d`):
//   • I    — 2 × 2 then 3 × 3 of pictures, always ONE empty seat ("which fan is missing?"), spoken;
//   • II–IV — 3 × 3 with more empty seats: full houses, then naked singles, then hidden singles;
//   • V    — 4 × 4 with boxes (each box needs every fan too);
//   • VI–VII — 6 × 6 boxed (pairs and pointing near the top), and SIGHTLINES: fans numbered by height,
//     a number outside says how many fans you can see from there — tall fans hide short ones;
//   • IX   — CAGES: dashed fences whose numbers the fans add up to (killer sudoku), 4 × 4 → 6 × 6.
// Every puzzle is solvable by logic alone, with one answer (see ArenaSeatingLogic.swift).

private let asFans: [(emoji: String, name: String, hex: UInt)] = [
    ("🦁", "lion", 0xe8973a), ("🦅", "eagle", 0x4fa6cf), ("🐺", "wolf", 0x7a8494),
    ("🐘", "elephant", 0x5fae68), ("🐴", "horse", 0xc0503a), ("🤴", "emperor", 0x9a3c8c),
]
private let asNumberHex: [UInt] = [0xe0684f, 0xe8973a, 0xd9ad2c, 0x5fae68, 0x4fa6cf, 0xa96fd6]

private struct ASHint: Equatable {
    let cell: Int, value: Int
    let area: [Int]
    var clue: Int? = nil
    var cage: Int? = nil
    let strong: Bool
    let point: Bool              // pulse the very seat (otherwise only the area glows)
    let text: String, say: String
}

private struct ASLook: Equatable {
    var emoji: String? = nil
    var number: Int? = nil
    let hex: UInt
    var tall: CGFloat? = nil     // sightlines: height share 0…1
}

private enum ASTone { case plain, good, bad, hint, rule }

// MARK: - Model

@MainActor
private final class SeatModel: ArcadeModel {
    @Published var p: ASPuzzle?
    @Published var vals: [Int] = []
    @Published var shown: Set<Int> = []
    @Published var selected: Int?
    @Published var armed: Int?
    @Published var wrongCell: Int?
    @Published var wrongValue = 0
    @Published var shakeT: CGFloat = 0
    @Published var conflict: Int?
    @Published var hint: ASHint?
    @Published var text = ""
    @Published var tone: ASTone = .plain
    @Published var cheerStart: Date?
    @Published var newRule = false
    @Published var faces: [Int] = []
    @Published var puzzleID = 0
    /// Each seat's hop count (a right fan sits down with a bounce).
    @Published var seatHops: [Int: Int] = [:]
    /// A row / column that just filled: a little wave runs along it.
    @Published var lineWave: (cells: [Int], start: Date)?
    /// The board's frame in the shell's space (the view reports it), for the burst point.
    var boardFrame: CGRect = .zero

    /// Its own confetti is only for a full house: each right seat gets the shell's burst, from the seat.
    override var shellBurst: Bool { true }

    private(set) var sayLine = ""
    private var seenKinds: Set<ASKind> = []
    private var busy = true
    private var gen = 0
    private var hintGen = 0
    private var fetchGen = 0
    private var ready: ASPuzzle?
    private var waiting = false

    init() {
        super.init(key: GameID.torches.rawValue)
        _ = phaseWatch
        #if DEBUG
        // Hundreds of proved puzzles: off the main thread (as Caesar's Wheel), so the splash isn't held.
        if ProcessInfo.processInfo.environment["LUDUS_SELFCHECK"] != nil {
            DispatchQueue.global(qos: .utility).async { LudusDice.quietly { asSelfCheck() } }
        }
        #endif
    }

    /// One right seat = one answer, about 75 s a level for a child: a seat takes ~5.5 s at I → 10 s by VI (bigger grids, harder rules): 6 seats at I, one more a level, 10 from V on (35 s at I, ~100 s at the top) — the old 6 + (level−1)² took 5 minutes at VI.
    override func perLevel(_ level: Int) -> Int { min(10, 5 + level) }

    private var resuming = false

    override func resume() {
        resuming = true
        super.resume()
        resuming = false
    }

    override func onBegin() {
        gen += 1
        // Back from the pause card mid-puzzle: keep the part-filled board (a 6 × 6 is a lot to lose).
        if resuming, let p, vals.count == p.n * p.n, cheerStart == nil, !waiting {
            if let i = wrongCell {                      // paused mid-miss: finish showing the answer
                vals[i] = p.sol[i]; shown.insert(i); wrongCell = nil
            }
            conflict = nil; hint = nil
            if vals.contains(-1) {
                busy = false
                armIdle()
                return
            }
        }
        if score == 0 { seenKinds = [] }
        p = nil; vals = []; hint = nil; cheerStart = nil; text = ""; busy = true
        ready = nil
        fetch()
        waiting = true
    }

    private func later(_ s: Double, _ f: @escaping () -> Void) {
        let g = gen
        DispatchQueue.main.asyncAfter(deadline: .now() + s) { [weak self] in
            guard let self, self.gen == g, self.phase == .playing else { return }
            f()
        }
    }

    // MARK: Recipe

    private func recipe() -> ASRecipe {
        var kind = ASKind(rawValue: tier([1, 4.5, 6.2, 7.2, 8.6])) ?? .latin
        #if DEBUG
        // LUDUS_AS_KIND=n: always that kind (0 latin, 1 box4, 2 box6, 3 sight, 4 killer), for captures.
        if let k = Int(ProcessInfo.processInfo.environment["LUDUS_AS_KIND"] ?? ""), let f = ASKind(rawValue: k) { kind = f }
        #endif
        switch kind {
        case .latin:
            if d < 1.5 || (d < 2.3 && LudusDice.unit() < 0.3) {
                return ASRecipe(kind: .latin, n: 2, empties: d < 2 ? 1 : 2, tech: [.fullHouse])
            }
            let tech: ASTech = d < 2.3 ? [.fullHouse] : (d < 3.3 ? [.fullHouse, .naked] : .singles)
            return ASRecipe(kind: .latin, n: 3, empties: rampInt(1, 6, from: 2, to: 4.5), tech: tech)
        case .box4:
            return ASRecipe(kind: .box4, n: 4, bw: 2, bh: 2, empties: rampInt(6, 11, from: 4.5, to: 6.5), tech: .singles)
        case .box6:
            return ASRecipe(kind: .box6, n: 6, bw: 3, bh: 2, empties: rampInt(14, 26, from: 6.2, to: 9.5),
                            tech: d > 8 ? ASTech.singles.union(.pairs) : .singles)
        case .sight:
            let n = d < 8 || LudusDice.unit() < 0.25 ? 4 : 5
            return ASRecipe(kind: .sight, n: n, empties: n * n,
                            tech: ASTech.singles.union(d > 8.8 ? [.sight, .pairs] : [.sight]),
                            clueDrop: ramp(0, 0.55, from: 7.2, to: 10))
        case .killer:
            let tech = ASTech.singles.union([.cage, .pairs])
            if d < 9.6 || LudusDice.unit() < 0.3 {
                return ASRecipe(kind: .killer, n: 4, bw: 2, bh: 2, empties: 16, tech: tech, cageMax: d < 9.2 ? 2 : 3)
            }
            if LudusDice.coin() { return ASRecipe(kind: .killer, n: 5, empties: 25, tech: tech, cageMax: 3) }
            return ASRecipe(kind: .killer, n: 6, bw: 3, bh: 2, empties: 36, tech: tech, cageMax: 4)
        }
    }

    /// Makes the next puzzle off the main thread (a 6 × 6 can take a moment), ready for when the
    /// crowd stops cheering.
    ///
    /// Robust against a draw that never comes back in time: a watchdog re-asks after a few seconds
    /// (the late answer is then dropped), and the third try is a small 3 × 3 that is instant.
    private func fetch(attempt: Int = 0) {
        fetchGen += 1
        let f = fetchGen
        let r = attempt >= 2 ? ASRecipe(kind: .latin, n: 3, empties: rampInt(1, 6, from: 2, to: 4.5), tech: .singles) : recipe()
        DispatchQueue.global(qos: .userInitiated).async { [weak self] in
            let made = asMake(r)
            DispatchQueue.main.async {
                guard let self, self.fetchGen == f else { return }
                self.ready = made
                if self.waiting { self.show() }
            }
        }
        watch(f, attempt: attempt, r: r, after: 5)
    }

    /// Re-asks for a puzzle that hasn't come back while the child is waiting on an empty board
    /// (while the crowd still cheers, a slow 6 × 6 just keeps its time).
    private func watch(_ f: Int, attempt: Int, r: ASRecipe, after s: Double) {
        DispatchQueue.main.asyncAfter(deadline: .now() + s) { [weak self] in
            guard let self, self.fetchGen == f, self.ready == nil else { return }
            guard self.waiting else { self.watch(f, attempt: attempt, r: r, after: 2); return }
            NSLog("[Arena] puzzle draw slow (attempt %d, %@ %d×%d) — trying again", attempt + 1, "\(r.kind)", r.n, r.n)
            self.fetch(attempt: attempt + 1)
        }
    }

    private func newPuzzle() {
        waiting = true
        if ready != nil { show() }
    }

    /// A puzzle that arrived while play was frozen (a laurel moment, the pause card) is dealt the
    /// moment play resumes, so the board is never left empty.
    private lazy var phaseWatch: AnyCancellable = $phase
        .receive(on: DispatchQueue.main)
        .sink { [weak self] ph in
            guard let self, ph == .playing, self.waiting, self.ready != nil else { return }
            self.show()
        }

    private func show() {
        guard phase == .playing || phase == .paused, let next = ready else { return }
        waiting = false
        ready = nil
        gen += 1
        let fresh = !seenKinds.contains(next.kind)
        seenKinds.insert(next.kind)
        withAnimation(.spring(response: 0.45, dampingFraction: 0.8)) {
            faces = Array(Array(0..<asFans.count).diceShuffled().prefix(next.n))
            p = next
            vals = next.sol.indices.map { next.given[$0] ? next.sol[$0] : -1 }
            shown = []; armed = nil; wrongCell = nil; conflict = nil; hint = nil; cheerStart = nil
            selected = next.empties == 1 ? vals.firstIndex(of: -1) : nil
            puzzleID += 1
            newRule = fresh && !(next.kind == .latin && seenKinds.count == 1 && score > 0)
        }
        busy = false
        let (t, s) = prompt(for: next, fresh: fresh)
        setLine(t, fresh ? .rule : .plain)
        sayLine = s
        if (fresh || d < 3) && phase == .playing { LibraryVoice.say(s) }
        if fresh { later(4.5) { [unowned self] in withAnimation { newRule = false } } }
        armIdle()
    }

    private func prompt(for p: ASPuzzle, fresh: Bool) -> (String, String) {
        let noun = p.numbers ? "number" : "fan"
        switch p.kind {
        case .latin:
            if p.empties == 1 {
                return ("Which fan is missing? Each row and column has one of every fan.",
                        "Which fan is missing? Each row and column has one of every fan.")
            }
            return ("Seat the fans! No fan twice in a row or a column.", "Seat the fans! No fan twice in a row or a column.")
        case .box4, .box6:
            let t = fresh ? "New: boxes! Each thick box needs one of every fan too." : "No repeats in a row, a column or a box."
            return (t, t)
        case .sight:
            let t = fresh ? "New: sightlines! Fans are numbered by height. A number outside says how many fans you can see from there — tall fans hide short ones."
                          : "Each clue counts the fans you can see. Tall fans hide short ones."
            return (t, t.replacingOccurrences(of: "—", with: ","))
        case .killer:
            let t = fresh ? "New: cages! The \(noun)s in a dashed cage add up to its number, with no repeats inside."
                          : "Cages add up to their number. No repeats in a row, column\(p.boxed ? ", box" : "") or cage."
            return (t, t)
        }
    }

    private func setLine(_ t: String, _ tone: ASTone) {
        withAnimation(.easeOut(duration: 0.2)) { text = t; self.tone = tone }
    }

    func repeatLine() {
        guard phase == .playing else { return }
        LibraryVoice.say(hint?.say ?? sayLine)
    }

    // MARK: Looks

    func look(_ v: Int) -> ASLook {
        guard let p else { return ASLook(hex: 0x888888) }
        if p.numbers {
            return ASLook(number: v + 1, hex: asNumberHex[v % asNumberHex.count],
                          tall: p.kind == .sight ? CGFloat(v) / CGFloat(max(1, p.n - 1)) : nil)
        }
        let f = asFans[faces.indices.contains(v) ? faces[v] : v % asFans.count]
        return ASLook(emoji: f.emoji, hex: f.hex)
    }

    private func label(_ v: Int) -> String {
        guard let p else { return "" }
        return p.numbers ? "\(v + 1)" : asFans[faces[v]].emoji
    }
    private func name(_ v: Int) -> String {
        guard let p else { return "" }
        return p.numbers ? "\(v + 1)" : asFans[faces[v]].name
    }

    func left(_ v: Int) -> Int {
        guard let p else { return 0 }
        return p.n - vals.filter { $0 == v }.count
    }

    // MARK: Play

    func tapSeat(_ i: Int) {
        guard phase == .playing, !busy, p != nil, vals.indices.contains(i) else { return }
        guard vals[i] < 0 else {
            Sfx.play(.tick, volume: 0.4)
            withAnimation(.easeOut(duration: 0.15)) { selected = nil }
            return
        }
        if let a = armed { place(i, a); return }
        Sfx.play(.tick, volume: 0.6)
        Haptics.tap(0.3)
        withAnimation(.easeOut(duration: 0.15)) { selected = selected == i ? nil : i }
    }

    func tapToken(_ v: Int) {
        guard phase == .playing, !busy, p != nil, left(v) > 0 else { return }
        if let s = selected { place(s, v); return }
        Sfx.play(.pop, volume: 0.5)
        Haptics.tap(0.3)
        withAnimation(.spring(response: 0.25, dampingFraction: 0.6)) { armed = armed == v ? nil : v }
    }

    func drop(_ v: Int, on i: Int) {
        guard phase == .playing, !busy, p != nil, vals.indices.contains(i), vals[i] < 0, left(v) > 0 else { return }
        place(i, v)
    }

    private func place(_ i: Int, _ v: Int) {
        guard let p, vals[i] < 0 else { return }
        hintGen += 1
        hint = nil
        if v == p.sol[i] {
            withAnimation(.spring(response: 0.3, dampingFraction: 0.55)) {
                vals[i] = v
                selected = nil
                if left(v) == 0 { armed = nil }
            }
            Haptics.tap(0.5)
            seatHops[i, default: 0] += 1
            if boardFrame.width > 0 {
                let r = ASGeom(n: p.n, sight: p.kind == .sight, size: boardFrame.size).rect(i)
                burst(at: CGPoint(x: boardFrame.minX + r.midX, y: boardFrame.minY + r.midY))
            }
            hit()
            // The fan pops into the seat; the crowd's "oooh" swells as the stands fill.
            Sfx.play(.pop, volume: 0.7)
            let filled = Double(vals.filter { $0 >= 0 }.count) / Double(max(1, vals.count))
            if vals.contains(-1) { Sfx.play(.ooh, volume: Float(0.12 + 0.7 * filled * filled)) }
            if !vals.contains(-1) { solved() } else { cheerLine(i); armIdle() }
            return
        }
        // A wrong fan: flag it with the reason, then seat the right one.
        busy = true
        let (why, whySay, clash) = reason(i, v)
        let rightT = "The \(label(p.sol[i])) sits here."
        let rightS = "The \(name(p.sol[i])) sits here."
        wrongCell = i; wrongValue = v
        conflict = clash
        shakeT = 0
        withAnimation(.linear(duration: 0.5)) { shakeT = 1 }
        setLine("\(why) \(rightT)", .bad)
        if d < 3.5 { LibraryVoice.say("\(whySay) \(rightS)") }
        let dying = miss(reason: "Out of hearts!", delay: 1.8)
        later(0.85) { [unowned self] in
            withAnimation(.spring(response: 0.35, dampingFraction: 0.6)) {
                vals[i] = p.sol[i]
                shown.insert(i)
                wrongCell = nil
                selected = nil
                if left(p.sol[i]) == 0 && armed == p.sol[i] { armed = nil }
            }
            later(0.6) { [unowned self] in withAnimation { conflict = nil } }
            if dying { return }
            busy = false
            if !vals.contains(-1) { solved() } else { armIdle() }
        }
    }

    /// Why `v` can't sit in seat `i`: (text, spoken, the clashing seat).
    private func reason(_ i: Int, _ v: Int) -> (String, String, Int?) {
        guard let p else { return ("", "", nil) }
        for (ui, u) in p.units.enumerated() where u.contains(i) {
            if let q = u.first(where: { $0 != i && vals[$0] == v }) {
                let un = p.unitName(ui)
                return ("There's already a \(label(v)) in this \(un)!", "There's already a \(name(v)) in this \(un)!", q)
            }
        }
        let ci = p.cageOf[i]
        if ci >= 0 {
            let cg = p.cages[ci]
            if let q = cg.cells.first(where: { $0 != i && vals[$0] == v }) {
                return ("There's already a \(v + 1) in this cage!", "There's already a \(v + 1) in this cage!", q)
            }
            if !cageCanMake(cg, with: v, at: i) {
                return ("No way to make the cage's \(cg.sum) with a \(v + 1) here.", "No way to make the cage's \(cg.sum) with a \(v + 1) here.", nil)
            }
        }
        if let k = brokenClue(v, at: i) {
            return ("With the \(k.count) clue, a \(v + 1) can't sit here.", "With the \(k.count) clue, a \(v + 1) can't sit here.", nil)
        }
        return ("Not here — that \(p.numbers ? "number" : "fan") belongs elsewhere.", "Not here.", nil)
    }

    /// Can the cage still reach its sum (no repeats, no clash with seated fans) with `v` in seat `i`?
    private func cageCanMake(_ cg: ASCage, with v: Int, at i: Int) -> Bool {
        guard let p else { return true }
        var trial = vals
        trial[i] = v
        let open = cg.cells.filter { trial[$0] < 0 }
        func fits(_ c: Int, _ w: Int) -> Bool { !p.peers[c].contains { trial[$0] == w } }
        func go(_ k: Int) -> Bool {
            if k == open.count { return cg.cells.reduce(0) { $0 + trial[$1] + 1 } == cg.sum }
            for w in 0..<p.n where fits(open[k], w) {
                trial[open[k]] = w
                if go(k + 1) { return true }
                trial[open[k]] = -1
            }
            return false
        }
        return go(0)
    }

    /// A sightline clue whose row/column can't be filled at all with `v` in seat `i`.
    private func brokenClue(_ v: Int, at i: Int) -> ASClue? {
        guard let p, p.kind == .sight else { return nil }
        for k in p.clues {
            let line = p.line(k)
            guard line.contains(i) else { continue }
            var trial = vals
            trial[i] = v
            let both = p.clues.filter { p.line($0).sorted() == line.sorted() }
            func ok() -> Bool { both.allSatisfy { asVisible(p.line($0).map { trial[$0] }) == $0.count } }
            func go(_ j: Int) -> Bool {
                if j == line.count { return ok() }
                let c = line[j]
                if trial[c] >= 0 { return go(j + 1) }
                for w in 0..<p.n where !p.peers[c].contains(where: { trial[$0] == w }) {
                    trial[c] = w
                    if go(j + 1) { return true }
                    trial[c] = -1
                }
                return false
            }
            if !go(0) { return k }
        }
        return nil
    }

    /// A little cheer when a row or column fills.
    private func cheerLine(_ i: Int) {
        guard let p else { return }
        let r = i / p.n, c = i % p.n
        let rowDone = (0..<p.n).allSatisfy { vals[r * p.n + $0] >= 0 }
        let colDone = (0..<p.n).allSatisfy { vals[$0 * p.n + c] >= 0 }
        if rowDone || colDone {
            var cells: [Int] = []
            if rowDone { cells += (0..<p.n).map { r * p.n + $0 } }
            if colDone { cells += (0..<p.n).map { $0 * p.n + c }.filter { !cells.contains($0) } }
            // Ripple out from the seat just filled.
            cells.sort { abs($0 / p.n - r) + abs($0 % p.n - c) < abs($1 / p.n - r) + abs($1 % p.n - c) }
            let start = Date()
            lineWave = (cells, start)
            later(1.2) { [unowned self] in if lineWave?.start == start { lineWave = nil } }
            setLine(rowDone && colDone ? "Row and column full! 👏" : (rowDone ? "Row full! 👏" : "Column full! 👏"), .good)
        } else if tone != .rule {
            setLine(p.numbers ? "Keep going — use the clues!" : "Keep going — no repeats!", .plain)
        }
    }

    private func solved() {
        busy = true
        hintGen += 1
        selected = nil; armed = nil
        if let p { score += 4 * p.n }                          // the crowd's bonus for a full house
        withAnimation(.easeOut(duration: 0.3)) { cheerStart = Date() }
        setLine("FULL HOUSE! The crowd roars!", .good)
        Sfx.play(.sparkle)
        Sfx.play(.cheer)
        Haptics.success()
        fetch()
        later(2.9) { [unowned self] in
            withAnimation(.easeOut(duration: 0.3)) { cheerStart = nil }
            newPuzzle()
        }
    }

    // MARK: Hints

    private func armIdle() {
        hintGen += 1
        let h = hintGen
        later(ramp(7, 26, to: 8)) { [unowned self] in
            guard h == hintGen, !busy, hint == nil else { return }
            showHint(strong: false, spoken: d < 4)
        }
    }

    /// The 💡 button: first press shows where to look and why, a second press gives the answer.
    func hintButton() {
        guard phase == .playing, !busy, p != nil else { return }
        showHint(strong: hint != nil, spoken: true)
    }

    private func showHint(strong: Bool, spoken: Bool) {
        guard let h = makeHint(strong: strong) else { return }
        hintGen += 1
        withAnimation(.spring(response: 0.3, dampingFraction: 0.7)) {
            hint = h
            if h.point { selected = h.cell; armed = nil }
        }
        setLine(h.text, .hint)
        Sfx.play(.sparkle, volume: 0.5)
        if spoken { LibraryVoice.say(h.say) }
    }

    private func makeHint(strong: Bool) -> ASHint? {
        guard let p else { return nil }
        var s = ASSolver(p, tech: p.tech.union(.singles), values: vals)
        guard let st = s.next() else {
            // (Never expected: every puzzle is logic-solvable.) Show any seat's answer.
            guard let i = vals.firstIndex(of: -1) else { return nil }
            return ASHint(cell: i, value: p.sol[i], area: [i], strong: true, point: true,
                          text: "The \(label(p.sol[i])) sits here.", say: "The \(name(p.sol[i])) sits here.")
        }
        let n = p.n, i = st.cell, v = st.value
        let noun = p.numbers ? "number" : "fan"
        let pl = p.numbers ? "numbers" : "fans"
        func both(_ f: (String) -> String) -> (String, String) { (f(label(v)), f(name(v))) }
        var area: [Int] = []
        var t: (String, String)
        var clue: Int?, cage: Int?
        var point = true
        if let u = st.via {
            // A hidden single unlocked by a clue, a cage, a pair or a pointing fan.
            let un = p.unitName(u)
            var tool = ""
            var extra: [Int] = []
            switch st.why {
            case .sight(let ki): tool = "the \(p.clues[ki].count) clue"; clue = ki; extra = p.line(p.clues[ki])
            case .cage(let ci): tool = "the \(p.cages[ci].sum) cage"; cage = ci; extra = p.cages[ci].cells
            case .pair(let pu): tool = "a pair in this \(p.unitName(pu))"; extra = p.units[pu]
            case .pointing(let f, let to, _): tool = "the \(p.unitName(f)) where it's stuck in one \(p.unitName(to))"; extra = p.units[f] + p.units[to]
            default: tool = "the other clues"
            }
            let areaAll = Array(Set(p.units[u]).union(extra))
            let tt = strong ? both { "\(tool.prefix(1).uppercased() + tool.dropFirst()) rules the \($0) out of the other seats in this \(un), so it can only sit here." }
                            : both { "Where can the \($0) go in this \(un)? Use \(tool) to rule seats out." }
            return ASHint(cell: i, value: v, area: areaAll, clue: clue, cage: cage, strong: strong,
                          point: strong, text: tt.0, say: tt.1)
        }
        switch st.why {
        case .fullHouse(let u):
            let un = p.unitName(u)
            area = p.units[u]
            t = strong ? both { "This \(un) is missing only the \($0)!" }
                       : ("This \(un) has just one empty seat. Which \(noun) is missing?",
                          "This \(un) has just one empty seat. Which \(noun) is missing?")
        case .naked:
            for (ui, u) in p.units.enumerated() where u.contains(i) { _ = ui; area += u }
            if p.cageOf[i] >= 0 { area += p.cages[p.cageOf[i]].cells }
            let parts = ["row", "column"] + (p.boxed ? ["box"] : []) + (p.cageOf[i] >= 0 ? ["cage"] : [])
            let look = parts.dropLast().joined(separator: ", ") + " and " + parts.last!
            t = strong ? both { "Only the \($0) fits here — every other \(noun) is already in its \(look)." }
                       : ("Check this seat's \(look): only one \(noun) is left for it.",
                          "Check this seat's \(look). Only one \(noun) is left for it.")
        case .hidden(let u):
            let un = p.unitName(u)
            area = p.units[u]
            point = strong
            t = strong ? both { "The \($0) can only sit here in this \(un)." }
                       : both { "Where can the \($0) sit in this \(un)? Only one seat works." }
        case .pair(let u):
            let un = p.unitName(u)
            area = p.units[u]
            t = strong ? both { "Two seats in this \(un) share the same two \(pl), so the others can't have them. That leaves the \($0) here." }
                       : ("Look for two seats in this \(un) that can only hold the same two \(pl) — no other seat can have those.",
                          "Look for two seats in this \(un) that can only hold the same two \(pl). No other seat can have those.")
        case .pointing(let from, let to, let w):
            let a = p.unitName(from), b = p.unitName(to)
            area = Array(Set(p.units[from]).union(p.units[to]))
            point = strong
            let lw = label(w), sw = name(w)
            if strong {
                t = ("In this \(a), the \(lw) can only go in seats of one \(b), so the rest of that \(b) can't have it. That leaves the \(label(v)) here.",
                     "In this \(a), the \(sw) can only go in seats of one \(b), so the rest of that \(b) can't have it. That leaves the \(name(v)) here.")
            } else {
                t = ("Where can the \(lw) go in this \(a)? Only in one \(b) — so the rest of that \(b) can't have it.",
                     "Where can the \(sw) go in this \(a)? Only in one \(b). So the rest of that \(b) can't have it.")
            }
        case .sight(let ki):
            let k = p.clues[ki]
            let line = p.line(k)
            area = line
            clue = ki
            let pos = line.firstIndex(of: i) ?? 0
            if k.count == 1 && pos == 0 && v == n - 1 {
                t = ("A 1 means you see just one fan, so the tallest, \(n), sits right by the clue.",
                     "A 1 means you see just one fan, so the tallest, \(n), sits right by the clue.")
            } else if k.count == n {
                t = ("A \(n) means you see every fan, so they go 1, 2, 3… from the clue.",
                     "A \(n) means you see every fan, so they go 1, 2, 3, from the clue.")
            } else if v == n - 1 && k.count > 1 {
                t = strong ? both { "The \($0) is the tallest: it hides everyone behind it. With the \(k.count) clue it can only sit here." }
                           : ("Where can the tallest fan, \(n), sit? It hides everyone behind it — count with the \(k.count) clue.",
                              "Where can the tallest fan, \(n), sit? It hides everyone behind it. Count with the \(k.count) clue.")
            } else {
                t = strong ? both { "Only the \($0) fits here with the \(k.count) clue." }
                           : ("Look along from the \(k.count) clue: tall fans hide short ones. Which number fits here?",
                              "Look along from the \(k.count) clue. Tall fans hide short ones. Which number fits here?")
            }
        case .cage(let ci):
            let cg = p.cages[ci]
            area = cg.cells
            cage = ci
            let others = cg.cells.filter { $0 != i }
            if others.allSatisfy({ vals[$0] >= 0 }) {
                let have = others.reduce(0) { $0 + vals[$1] + 1 }
                t = strong ? both { "\(cg.sum) − \(have) = \($0)." }
                           : ("This cage adds up to \(cg.sum). The others make \(have) — what's left?",
                              "This cage adds up to \(cg.sum). The others make \(have). What's left?")
            } else {
                t = strong ? both { "Only the \($0) fits here to make \(cg.sum) with no repeats." }
                           : ("This cage adds up to \(cg.sum) with no repeats. Which numbers can make \(cg.sum)?",
                              "This cage adds up to \(cg.sum) with no repeats. Which numbers can make \(cg.sum)?")
            }
        }
        return ASHint(cell: i, value: v, area: area, clue: clue, cage: cage, strong: strong,
                      point: point, text: t.0, say: t.1)
    }

    // MARK: Autoplayer

    override func botAct(correct: Bool) {
        guard !busy, let p, vals.contains(-1) else { return }
        armed = nil; selected = nil
        if correct {
            var s = ASSolver(p, tech: p.tech.union(.singles), values: vals)
            let st = s.next()
            let i = st?.cell ?? vals.firstIndex(of: -1)!
            tapSeat(i)
            tapToken(st?.value ?? p.sol[i])
        } else {
            let i = vals.indices.filter { vals[$0] < 0 }.botPick()!
            let wrong = (0..<p.n).filter { $0 != p.sol[i] && left($0) > 0 }.botPick() ?? ((p.sol[i] + 1) % p.n)
            tapSeat(i)
            place(i, wrong)
        }
    }
}

#if DEBUG
/// LUDUS_SELFCHECK=1: for every puzzle kind across its range, make puzzles and prove each one
/// (a) is finished by the logic solver with only its allowed techniques, matching the solution,
/// (b) has exactly one solution by brute force, (c) shows clues/cage sums that match the solution
/// and cages with no repeats; and time the generator.
private func asSelfCheck() {
    let recipes: [(String, ASRecipe)] = [
        ("latin 2x2 I", ASRecipe(kind: .latin, n: 2, empties: 1, tech: [.fullHouse])),
        ("latin 3x3 fullhouse", ASRecipe(kind: .latin, n: 3, empties: 3, tech: [.fullHouse])),
        ("latin 3x3 naked", ASRecipe(kind: .latin, n: 3, empties: 5, tech: [.fullHouse, .naked])),
        ("latin 3x3 singles", ASRecipe(kind: .latin, n: 3, empties: 6, tech: .singles)),
        ("box 4x4", ASRecipe(kind: .box4, n: 4, bw: 2, bh: 2, empties: 11, tech: .singles)),
        ("box 6x6", ASRecipe(kind: .box6, n: 6, bw: 3, bh: 2, empties: 20, tech: .singles)),
        ("box 6x6 pairs", ASRecipe(kind: .box6, n: 6, bw: 3, bh: 2, empties: 26, tech: ASTech.singles.union(.pairs))),
        ("sight 4x4", ASRecipe(kind: .sight, n: 4, empties: 16, tech: ASTech.singles.union(.sight))),
        ("sight 5x5 drop", ASRecipe(kind: .sight, n: 5, empties: 25, tech: ASTech.singles.union([.sight, .pairs]), clueDrop: 0.55)),
        ("killer 4x4", ASRecipe(kind: .killer, n: 4, bw: 2, bh: 2, empties: 16, tech: ASTech.singles.union([.cage, .pairs]), cageMax: 2)),
        ("killer 5x5", ASRecipe(kind: .killer, n: 5, empties: 25, tech: ASTech.singles.union([.cage, .pairs]), cageMax: 3)),
        ("killer 6x6", ASRecipe(kind: .killer, n: 6, bw: 3, bh: 2, empties: 36, tech: ASTech.singles.union([.cage, .pairs]), cageMax: 4)),
    ]
    var lines: [String] = []
    var allOK = true
    for (name, r) in recipes {
        let count = r.n >= 6 && r.kind == .killer ? 6 : 25
        var bad = 0, emp: [Int] = [], worst = 0.0
        for _ in 0..<count {
            let t0 = Date()
            let p = asMake(r)
            worst = max(worst, Date().timeIntervalSince(t0))
            emp.append(p.empties)
            var ok = asSolves(p) && asCountSolutions(p) == 1
            for k in p.clues where asVisible(p.line(k).map { p.sol[$0] }) != k.count { ok = false }
            for cg in p.cages {
                if cg.cells.reduce(0, { $0 + p.sol[$1] + 1 }) != cg.sum { ok = false }
                if Set(cg.cells.map { p.sol[$0] }).count != cg.cells.count { ok = false }
            }
            for u in p.units where Set(u.map { p.sol[$0] }).count != p.n { ok = false }
            if !ok { bad += 1 }
        }
        if bad > 0 { allOK = false }
        lines.append("\(name): \(count) made, bad=\(bad), empties \(emp.min()!)…\(emp.max()!), slowest \(Int(worst * 1000)) ms")
    }
    let out = "ARENA SEATING SELFCHECK \(allOK ? "PASS" : "FAIL")\n" + lines.joined(separator: "\n")
    print(out)
    try? out.write(to: FileManager.default.temporaryDirectory.appendingPathComponent("arena_seating_selfcheck.txt"),
                   atomically: true, encoding: .utf8)
}
#endif

// MARK: - Pictures

/// A spectator's toga: rounded shoulders, straight sides.
private struct ASToga: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        let k = r.width * 0.34
        p.move(to: CGPoint(x: r.minX, y: r.maxY))
        p.addLine(to: CGPoint(x: r.minX, y: r.minY + k))
        p.addQuadCurve(to: CGPoint(x: r.minX + k, y: r.minY), control: CGPoint(x: r.minX, y: r.minY))
        p.addLine(to: CGPoint(x: r.maxX - k, y: r.minY))
        p.addQuadCurve(to: CGPoint(x: r.maxX, y: r.minY + k), control: CGPoint(x: r.maxX, y: r.minY))
        p.addLine(to: CGPoint(x: r.maxX, y: r.maxY))
        p.closeSubpath()
        return p
    }
}

/// A fan: a picture head on a coloured toga, or (numbered puzzles) a person as tall as their number.
private struct ASFan: View {
    let look: ASLook
    let size: CGFloat

    var body: some View {
        if let e = look.emoji {
            ZStack(alignment: .bottom) {
                toga(width: size * 0.72, height: size * 0.32)
                Text(e).font(.system(size: size * 0.56))
                    .shadow(color: .black.opacity(0.3), radius: 1.5, y: 1)
                    .offset(y: -size * 0.2)
            }
            .frame(width: size, height: size, alignment: .bottom)
        } else {
            let h = size * (look.tall.map { 0.6 + 0.38 * $0 } ?? 0.9)
            let head = size * 0.27
            ZStack(alignment: .bottom) {
                toga(width: size * 0.7, height: h - head * 0.8)
                    .overlay(alignment: .center) {
                        Text("\(look.number ?? 0)").font(luFont(min(size * 0.36, (h - head * 0.8) * 0.72)))
                            .foregroundStyle(.white)
                            .shadow(color: .black.opacity(0.55), radius: 1.5, y: 1)
                            .offset(y: size * 0.02)
                    }
                ZStack {
                    Circle().fill(Color(hex: 0xf0c596))
                    Circle().trim(from: 0.5, to: 1).fill(Color(hex: 0x5a3a22)).rotationEffect(.degrees(0))
                        .frame(width: head, height: head).offset(y: -head * 0.12)
                        .mask(Circle().frame(width: head, height: head))
                    HStack(spacing: head * 0.22) {
                        Circle().fill(Color(hex: 0x2a1a10)).frame(width: head * 0.12)
                        Circle().fill(Color(hex: 0x2a1a10)).frame(width: head * 0.12)
                    }
                    .offset(y: head * 0.08)
                }
                .frame(width: head, height: head)
                .offset(y: -(h - head * 0.8) + head * 0.25)
            }
            .frame(width: size, height: size, alignment: .bottom)
        }
    }

    private func toga(width: CGFloat, height: CGFloat) -> some View {
        ZStack {
            ASToga().fill(LinearGradient(colors: [luShade(look.hex, 25), Color(hex: look.hex)], startPoint: .top, endPoint: .bottom))
            // The drape of the toga over one shoulder
            Path { p in
                p.move(to: CGPoint(x: width * 0.18, y: 0))
                p.addQuadCurve(to: CGPoint(x: width * 0.92, y: height * 0.85), control: CGPoint(x: width * 0.3, y: height * 0.7))
            }
            .stroke(Color.white.opacity(0.35), lineWidth: max(1.5, width * 0.06))
            ASToga().stroke(luShade(look.hex, -60), lineWidth: 1.2)
        }
        .frame(width: width, height: height)
    }
}

/// A short side-to-side shake that dies away (t: 0 → 1).
private struct ASShake: GeometryEffect {
    var t: CGFloat
    var animatableData: CGFloat { get { t } set { t = newValue } }
    func effectValue(size: CGSize) -> ProjectionTransform {
        guard !LudusMotion.reduced else { return ProjectionTransform(.identity) }   // Reduce Motion: no shake
        return ProjectionTransform(CGAffineTransform(translationX: sin(t * .pi * 6) * 7 * (1 - t), y: 0))
    }
}

/// One stone seat of the stands, with its fan (or a dashed cushion when empty).
private struct ASSeat: View {
    let s: CGFloat
    let look: ASLook?
    let selected: Bool
    let lane: Bool          // in the selected seat's row/column/box
    let area: Bool          // in the hint's row/column/box/cage
    let point: Bool         // the hint's seat
    let shown: Bool         // seated for the child after a miss
    let wrong: Bool
    let clash: Bool
    let hop: CGFloat        // the wave
    var cushion = true      // the dashed empty-seat mark (off where cage fences are dashed)

    var body: some View {
        let r = s * 0.13
        ZStack {
            RoundedRectangle(cornerRadius: r)
                .fill(LinearGradient(colors: [Color(hex: 0xe9cf98), Color(hex: 0xc9a066)], startPoint: .top, endPoint: .bottom))
            VStack(spacing: 0) {
                Spacer(minLength: 0)
                Rectangle().fill(Color(hex: 0x9a7044)).frame(height: s * 0.13)
            }
            .clipShape(RoundedRectangle(cornerRadius: r))
            if lane { RoundedRectangle(cornerRadius: r).fill(Color(hex: Lu.gold).opacity(0.22)) }
            if area { RoundedRectangle(cornerRadius: r).fill(Color(hex: 0x8fd8ff).opacity(0.38)) }
            if look == nil && cushion {
                RoundedRectangle(cornerRadius: r * 0.8)
                    .stroke(Color(hex: 0x7a5530).opacity(0.45), style: StrokeStyle(lineWidth: 1.5, dash: [4, 3]))
                    .padding(s * 0.17)
            }
            if shown {
                RoundedRectangle(cornerRadius: r).stroke(Color(hex: 0xfff0b0), style: StrokeStyle(lineWidth: 2, dash: [3, 3]))
                    .padding(2)
            }
            if let look {
                ASFan(look: look, size: s * 0.9)
                    .offset(y: -s * 0.03 - hop)
                    .transition(.scale(scale: 1.4).combined(with: .opacity))
            }
            if wrong {
                RoundedRectangle(cornerRadius: r).fill(Color(hex: Lu.coral).opacity(0.45))
                Image(systemName: "xmark").font(.system(size: s * 0.4, weight: .black))
                    .foregroundStyle(.white).shadow(color: .black.opacity(0.5), radius: 2)
            }
        }
        .frame(width: s, height: s)
        .overlay(RoundedRectangle(cornerRadius: r)
            .stroke(Color(hex: selected ? Lu.gold : 0x6e4c2a), lineWidth: selected ? 3.5 : 1))
        // The clashing seat: a dashed coral ring (shape, not just colour, marks it).
        .overlay(RoundedRectangle(cornerRadius: r).stroke(Color(hex: Lu.coral), style: answerStroke(.wrong, width: 4)).opacity(clash ? 1 : 0))
        .overlay { if point { ASPulse(s: s, r: r) } }
        .shadow(color: selected ? Color(hex: Lu.gold).opacity(0.8) : .clear, radius: 6)
    }
}

private struct ASPulse: View {
    let s: CGFloat, r: CGFloat
    @State private var on = false
    var body: some View {
        RoundedRectangle(cornerRadius: r).stroke(Color(hex: 0x8fd8ff), lineWidth: 4)
            .scaleEffect(on ? 1.08 : 0.97)
            .opacity(on ? 1 : 0.5)
            .allowsHitTesting(false)
            .onAppear { withAnimation(.easeInOut(duration: 0.6).repeatForever(autoreverses: true)) { on = true } }
    }
}

/// A bronze sightline tablet with a chevron pointing into its row/column.
private struct ASClueTag: View {
    let count: Int
    let side: Int
    let size: CGFloat
    let lit: Bool
    var body: some View {
        ZStack {
            Image(systemName: "chevron.compact.down")
                .font(.system(size: size * 0.32, weight: .heavy))
                .foregroundStyle(Color(hex: 0xf6dc9c).opacity(0.85))
                .offset(y: size * 0.36)
                .rotationEffect(.degrees([0, 90, 180, 270][side]))
            Circle().fill(LinearGradient(colors: [Color(hex: lit ? 0xfff0b0 : 0xe2b464), Color(hex: lit ? 0xe8b040 : 0x9c6a2c)],
                                         startPoint: .top, endPoint: .bottom))
                .overlay(Circle().stroke(Color(hex: 0x5a3a16), lineWidth: 1.5))
                .frame(width: size * 0.62, height: size * 0.62)
            Text("\(count)").font(luFont(size * 0.38)).foregroundStyle(Color(hex: 0x3a220c))
        }
        .frame(width: size, height: size)
        .shadow(color: lit ? Color(hex: 0x8fd8ff) : .clear, radius: 6)
    }
}

/// Where the seats sit inside the board area.
private struct ASGeom {
    let n: Int
    let s: CGFloat
    let m: CGFloat          // clue margin (sightlines)
    let origin: CGPoint

    init(n: Int, sight: Bool, size: CGSize) {
        self.n = max(1, n)
        let k = CGFloat(self.n)
        if sight {
            s = max(10, min(120, (size.width - 10) / (k + 1.3), (size.height - 10) / (k + 1.3)))
            m = s * 0.65
        } else {
            // Capped so a 3×3 doesn't turn into slabs, yet big enough to fill an upright iPad.
            s = max(10, min(150, (size.width - 28) / k, (size.height - 28) / k))
            m = 0
        }
        origin = CGPoint(x: (size.width - s * k) / 2, y: (size.height - s * k) / 2)
    }
    func rect(_ i: Int) -> CGRect {
        CGRect(x: origin.x + CGFloat(i % n) * s, y: origin.y + CGFloat(i / n) * s, width: s, height: s)
    }
    func cell(at pt: CGPoint) -> Int? {
        let c = Int(floor((pt.x - origin.x) / s)), r = Int(floor((pt.y - origin.y) / s))
        guard r >= 0, r < n, c >= 0, c < n else { return nil }
        return r * n + c
    }
    func cluePoint(_ k: ASClue) -> CGPoint {
        let span = s * CGFloat(n)
        let along = CGFloat(k.index) * s + s / 2
        switch k.side {
        case 0: return CGPoint(x: origin.x + along, y: origin.y - m / 2 - 4)
        case 2: return CGPoint(x: origin.x + along, y: origin.y + span + m / 2 + 4)
        case 3: return CGPoint(x: origin.x - m / 2 - 4, y: origin.y + along)
        default: return CGPoint(x: origin.x + span + m / 2 + 4, y: origin.y + along)
        }
    }
}

private struct ASBoardFrame: PreferenceKey {
    static var defaultValue: CGRect = .zero
    static func reduce(value: inout CGRect, nextValue: () -> CGRect) { value = nextValue() }
}

/// The block of stands: stone tiers, seats, box walls, cage fences, sightline tablets, the wave.
private struct ASBoard: View {
    @ObservedObject var model: SeatModel
    let size: CGSize
    let dropTarget: Int?

    var body: some View {
        if let p = model.p, model.vals.count == p.n * p.n {
            let g = ASGeom(n: p.n, sight: p.kind == .sight, size: size)
            TimelineView(.animation(minimumInterval: 1 / 30, paused: model.cheerStart == nil && model.lineWave == nil)) { tl in
                board(p, g, wave: model.cheerStart.map { tl.date.timeIntervalSince($0) }, now: tl.date)
            }
            .id(model.puzzleID)
            .transition(.scale(scale: 0.9).combined(with: .opacity))
        } else {
            VStack(spacing: 10) {
                ProgressView().tint(Color(hex: 0xf6dc9c))
                Text("The fans are coming…").font(luSerif(17)).foregroundStyle(Color(hex: 0xf6ecd4))
            }
            .frame(width: size.width, height: size.height)
        }
    }

    private func board(_ p: ASPuzzle, _ g: ASGeom, wave: Double?, now: Date) -> some View {
        let span = g.s * CGFloat(p.n)
        let lane = laneCells(p)
        let hint = model.hint
        let areaSet = Set(hint?.area ?? [])
        return ZStack(alignment: .topLeading) {
            // The marble rim and the stone of the stands
            RoundedRectangle(cornerRadius: 16)
                .fill(LinearGradient(colors: [Color(hex: 0x6a4a30), Color(hex: 0x4a3222)], startPoint: .top, endPoint: .bottom))
                .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(hex: 0xf0e2c0), lineWidth: 4))
                .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color(hex: 0xb8862e), lineWidth: 1.5).padding(5))
                .frame(width: span + 18, height: span + 18)
                .shadow(color: .black.opacity(0.45), radius: 10, y: 6)
                .position(x: g.origin.x + span / 2, y: g.origin.y + span / 2)
            ForEach(0..<(p.n * p.n), id: \.self) { i in
                let r = g.rect(i)
                // Bounds-checked: a board leaving (animated out under the next puzzle) still renders
                // with ITS puzzle `p` while the model already holds the next puzzle's seats.
                let live = model.vals.count == p.n * p.n
                let v = live && model.wrongCell == i ? model.wrongValue
                    : (live && model.vals.indices.contains(i) ? model.vals[i] : -1)
                ASSeat(s: g.s - 3, look: v >= 0 ? model.look(v) : nil,
                       selected: model.selected == i || dropTarget == i,
                       lane: lane.contains(i), area: areaSet.contains(i),
                       point: hint?.point == true && hint?.cell == i,
                       shown: model.shown.contains(i), wrong: model.wrongCell == i,
                       clash: model.conflict == i, hop: hop(i, p.n, g.s, wave) + lineHop(i, g.s, now), cushion: p.cages.isEmpty)
                    .modifier(FeelBump(t: CGFloat(model.seatHops[i] ?? 0), dy: -g.s * 0.12, grow: 0.16))
                    .animation(.easeOut(duration: 0.38), value: model.seatHops[i] ?? 0)
                    .modifier(ASShake(t: model.wrongCell == i ? model.shakeT : 0))
                    .position(x: r.midX, y: r.midY)
                    .onTapGesture { model.tapSeat(i) }
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel("Seat row \(i / p.n + 1), column \(i % p.n + 1)")
                    .accessibilityValue(v >= 0 ? (model.look(v).emoji ?? model.look(v).number.map(String.init) ?? "a fan")
                                            + (model.wrongCell == i ? ", wrong" : "") : "empty")
                    .accessibilityAddTraits(.isButton)
            }
            if p.boxed { boxWalls(p, g).allowsHitTesting(false) }
            if !p.cages.isEmpty { cageFences(p, g, lit: hint?.cage).allowsHitTesting(false) }
            ForEach(Array(p.clues.enumerated()), id: \.offset) { ki, k in
                ASClueTag(count: k.count, side: k.side, size: g.m, lit: hint?.clue == ki)
                    .position(g.cluePoint(k))
                    .allowsHitTesting(false)
            }
            // (Reduce Motion: no falling confetti — the cheering stands say it.)
            if wave != nil && !LudusMotion.reduced { ASConfetti(start: model.cheerStart ?? Date()).allowsHitTesting(false) }
        }
        .frame(width: size.width, height: size.height)
    }

    /// A filled row / column: each fan along it hops in turn, out from the seat just taken.
    private func lineHop(_ i: Int, _ s: CGFloat, _ now: Date) -> CGFloat {
        guard let w = model.lineWave, let k = w.cells.firstIndex(of: i) else { return 0 }
        let phase = now.timeIntervalSince(w.start) * 11 - Double(k) * 1.1
        guard phase > 0, phase < .pi else { return 0 }
        return CGFloat(sin(phase)) * s * 0.22
    }

    /// The Mexican wave sweeping the block, column by column.
    private func hop(_ i: Int, _ n: Int, _ s: CGFloat, _ t: Double?) -> CGFloat {
        guard let t else { return 0 }
        let c = Double(i % n), r = Double(i / n)
        let phase = t * 7 - c * 0.75 - r * 0.25
        guard phase > 0, phase < .pi * 3 else { return 0 }
        return CGFloat(max(0, sin(phase))) * s * 0.2
    }

    private func laneCells(_ p: ASPuzzle) -> Set<Int> {
        guard let sel = model.selected, p.cageOf.indices.contains(sel) else { return [] }   // (stale board: skip)
        var out = Set<Int>()
        for u in p.units where u.contains(sel) { out.formUnion(u) }
        if p.cageOf[sel] >= 0 { out.formUnion(p.cages[p.cageOf[sel]].cells) }
        out.remove(sel)
        return out
    }

    private func boxWalls(_ p: ASPuzzle, _ g: ASGeom) -> some View {
        Canvas { ctx, _ in
            var path = Path()
            let span = g.s * CGFloat(p.n)
            for c in stride(from: p.bw, to: p.n, by: p.bw) {
                let x = g.origin.x + CGFloat(c) * g.s
                path.move(to: CGPoint(x: x, y: g.origin.y - 2)); path.addLine(to: CGPoint(x: x, y: g.origin.y + span + 2))
            }
            for r in stride(from: p.bh, to: p.n, by: p.bh) {
                let y = g.origin.y + CGFloat(r) * g.s
                path.move(to: CGPoint(x: g.origin.x - 2, y: y)); path.addLine(to: CGPoint(x: g.origin.x + span + 2, y: y))
            }
            ctx.stroke(path, with: .color(Color(hex: 0x2a1608)), style: StrokeStyle(lineWidth: 5, lineCap: .round))
            ctx.stroke(path, with: .color(Color(hex: 0xd9a84a)), style: StrokeStyle(lineWidth: 2, lineCap: .round))
        }
    }

    private func cageFences(_ p: ASPuzzle, _ g: ASGeom, lit: Int?) -> some View {
        Canvas { ctx, _ in
            let inset: CGFloat = max(3.5, g.s * 0.07)
            for (ci, cg) in p.cages.enumerated() {
                let members = Set(cg.cells)
                var path = Path()
                for c in cg.cells {
                    let r = g.rect(c).insetBy(dx: 1.5, dy: 1.5)
                    let row = c / p.n, col = c % p.n
                    let up = row > 0 && members.contains(c - p.n), down = row < p.n - 1 && members.contains(c + p.n)
                    let lf = col > 0 && members.contains(c - 1), rt = col < p.n - 1 && members.contains(c + 1)
                    let x0 = lf ? r.minX - 1.5 : r.minX + inset, x1 = rt ? r.maxX + 1.5 : r.maxX - inset
                    let y0 = up ? r.minY - 1.5 : r.minY + inset, y1 = down ? r.maxY + 1.5 : r.maxY - inset
                    if !up { path.move(to: CGPoint(x: x0, y: y0)); path.addLine(to: CGPoint(x: x1, y: y0)) }
                    if !down { path.move(to: CGPoint(x: x0, y: y1)); path.addLine(to: CGPoint(x: x1, y: y1)) }
                    if !lf { path.move(to: CGPoint(x: x0, y: y0)); path.addLine(to: CGPoint(x: x0, y: y1)) }
                    if !rt { path.move(to: CGPoint(x: x1, y: y0)); path.addLine(to: CGPoint(x: x1, y: y1)) }
                }
                let on = lit == ci
                ctx.stroke(path, with: .color(Color(hex: on ? 0x1a5a8a : 0x3a2210)),
                           style: StrokeStyle(lineWidth: on ? 3 : 2, lineCap: .round, dash: [5, 4]))
                // The sum, in the cage's top-left seat
                let first = g.rect(cg.cells[0])
                let label = Text("\(cg.sum)").font(luFont(max(10, g.s * 0.22))).foregroundColor(Color(hex: 0xfff6e0))
                let res = ctx.resolve(label)
                let ts = res.measure(in: CGSize(width: 100, height: 100))
                let box = CGRect(x: first.minX + inset - 1, y: first.minY + inset - 1, width: ts.width + 6, height: ts.height + 1)
                ctx.fill(Path(roundedRect: box, cornerRadius: 4), with: .color(Color(hex: on ? 0x1a5a8a : 0x3a2210)))
                ctx.draw(res, at: CGPoint(x: box.midX, y: box.midY))
            }
        }
    }
}

/// Petals and coins thrown from the stands for a full house.
private struct ASConfetti: View {
    let start: Date
    var body: some View {
        TimelineView(.animation(minimumInterval: 1 / 30)) { tl in
            Canvas { ctx, size in
                let t = tl.date.timeIntervalSince(start)
                let colours: [UInt] = [0xe0684f, 0xf5c542, 0xffffff, 0x63b96b, 0xa96fd6, 0xff9ab0]
                for i in 0..<70 {
                    let seed = Double(i) * 12.9898
                    let x0 = (sin(seed) * 43758.5453).truncatingRemainder(dividingBy: 1)
                    let delay = Double(i % 10) * 0.08
                    let tt = t - delay
                    guard tt > 0 else { continue }
                    let x = abs(x0) * size.width + CGFloat(sin(tt * 3 + seed)) * 14
                    let y = -20 + CGFloat(tt) * (size.height * 0.45 + CGFloat(i % 7) * 18)
                    guard y < size.height + 20 else { continue }
                    var c = ctx
                    c.translateBy(x: x, y: y)
                    c.rotate(by: .radians(tt * 5 + seed))
                    c.fill(Path(ellipseIn: CGRect(x: -5, y: -3, width: 10, height: 6)),
                           with: .color(Color(hex: colours[i % colours.count])))
                }
            }
        }
    }
}

/// The Colosseum by day: the striped velarium overhead, the packed upper stands (fuller as the
/// grid fills, cheering on a full house), the marble podium, the lower tiers and the sand.
private struct ASBackdrop: View {
    let fill: Double
    let cheer: Date?

    var body: some View {
        TimelineView(.animation(minimumInterval: 1 / 30, paused: cheer == nil)) { tl in
            let t = cheer.map { tl.date.timeIntervalSince($0) }
            GeometryReader { g in
                let w = g.size.width, h = g.size.height
                ZStack(alignment: .top) {
                    LinearGradient(colors: [Color(hex: 0x4d2f1e), Color(hex: 0x3a2418)], startPoint: .top, endPoint: .bottom)
                    crowd(t).frame(height: h * 0.2).offset(y: h * 0.03)
                    velarium.frame(height: h * 0.06)
                    // The marble podium wall with its red band
                    VStack(spacing: 0) {
                        Rectangle().fill(Color(hex: 0xefe4cc)).frame(height: h * 0.014)
                        Rectangle().fill(Color(hex: 0xa8322a)).frame(height: h * 0.01)
                        Rectangle().fill(Color(hex: 0xd8c8a4)).frame(height: h * 0.012)
                    }
                    .offset(y: h * 0.23)
                    lowerTiers.frame(height: h * 0.5).offset(y: h * 0.266)
                    // The sand, where the fans queue at the gate
                    LinearGradient(colors: [Color(hex: 0xe6c98f), Color(hex: 0xc99e62)], startPoint: .top, endPoint: .bottom)
                        .overlay(alignment: .top) { Rectangle().fill(Color(hex: 0x8a6236)).frame(height: 4) }
                        .frame(height: h * 0.24)
                        .offset(y: h * 0.76)
                }
                .frame(width: w, height: h, alignment: .top)
            }
        }
    }

    private var velarium: some View {
        Canvas { ctx, size in
            let stripes = 14
            let sw = size.width / CGFloat(stripes)
            for i in 0..<stripes {
                var p = Path()
                let x = CGFloat(i) * sw
                p.move(to: CGPoint(x: x, y: 0))
                p.addLine(to: CGPoint(x: x + sw, y: 0))
                p.addLine(to: CGPoint(x: x + sw, y: size.height * 0.7))
                p.addQuadCurve(to: CGPoint(x: x, y: size.height * 0.7), control: CGPoint(x: x + sw / 2, y: size.height * 1.05))
                p.closeSubpath()
                ctx.fill(p, with: .color(Color(hex: i % 2 == 0 ? 0xb8382c : 0xf2e6c8)))
            }
            var rope = Path()
            rope.move(to: CGPoint(x: 0, y: size.height * 0.12)); rope.addLine(to: CGPoint(x: size.width, y: size.height * 0.12))
            ctx.stroke(rope, with: .color(Color(hex: 0x6a4a2a).opacity(0.6)), lineWidth: 1.5)
        }
        .shadow(color: .black.opacity(0.35), radius: 4, y: 3)
    }

    /// Five tiers of spectators; a spectator shows once the grid is full enough for them.
    private func crowd(_ t: Double?) -> some View {
        Canvas { ctx, size in
            let tiers = 5
            let th = size.height / CGFloat(tiers)
            let colours: [UInt] = [0xe0684f, 0x4fa6cf, 0xf5c542, 0x63b96b, 0xa96fd6, 0xf6ecd4, 0xc0503a]
            let skins: [UInt] = [0xf1c79a, 0xd9a070, 0xa8704a, 0xf6d4b0]
            for tier in 0..<tiers {
                let y = CGFloat(tier) * th
                ctx.fill(Path(CGRect(x: 0, y: y, width: size.width, height: th)),
                         with: .color(Color(hex: tier % 2 == 0 ? 0xb88a5c : 0xa77a4f)))
                ctx.fill(Path(CGRect(x: 0, y: y + th - 3, width: size.width, height: 3)), with: .color(.black.opacity(0.18)))
                var x: CGFloat = CGFloat(tier % 2) * 7 + 3
                var i = tier * 37
                while x < size.width {
                    let r = abs(sin(Double(i) * 78.233) * 43758.5453).truncatingRemainder(dividingBy: 1)
                    if r < 0.3 + 0.7 * fill {
                        var bob: CGFloat = 0
                        if let t { bob = CGFloat(max(0, sin(t * 9 - Double(x) * 0.03 + Double(tier)))) * th * 0.28 }
                        let hy = y + th * 0.12 - bob
                        ctx.fill(Path(ellipseIn: CGRect(x: x, y: hy, width: 9, height: 9)),
                                 with: .color(Color(hex: skins[i % skins.count])))
                        ctx.fill(Path(roundedRect: CGRect(x: x - 1, y: hy + 8, width: 11, height: th * 0.5), cornerRadius: 3),
                                 with: .color(Color(hex: colours[(i * 5 + i / 3 + tier) % colours.count])))
                        if bob > th * 0.15 {
                            // arms up
                            var arms = Path()
                            arms.move(to: CGPoint(x: x, y: hy + 10)); arms.addLine(to: CGPoint(x: x - 3, y: hy - 2))
                            arms.move(to: CGPoint(x: x + 9, y: hy + 10)); arms.addLine(to: CGPoint(x: x + 12, y: hy - 2))
                            ctx.stroke(arms, with: .color(Color(hex: skins[i % skins.count])), lineWidth: 2)
                        }
                    }
                    x += 14; i += 1
                }
            }
        }
    }

    private var lowerTiers: some View {
        Canvas { ctx, size in
            let tiers = 9
            let th = size.height / CGFloat(tiers)
            for tier in 0..<tiers {
                let y = CGFloat(tier) * th
                ctx.fill(Path(CGRect(x: 0, y: y, width: size.width, height: th)),
                         with: .color(Color(hex: tier % 2 == 0 ? 0x8a6440 : 0x7a5636)))
                ctx.fill(Path(CGRect(x: 0, y: y, width: size.width, height: 2)), with: .color(Color(hex: 0xc49a66).opacity(0.5)))
            }
            // Stairways
            for x in stride(from: size.width * 0.12, to: size.width, by: size.width * 0.38) {
                ctx.fill(Path(CGRect(x: x, y: 0, width: 10, height: size.height)), with: .color(Color(hex: 0x5a3e26).opacity(0.7)))
            }
        }
    }
}

// MARK: - View

struct ArenaSeatingView: View {
    let onClose: () -> Void
    @StateObject private var model = SeatModel()
    @State private var boardFrame: CGRect = .zero
    @State private var dragValue: Int?
    @State private var dragAt: CGPoint = .zero

    private var fillShare: Double {
        let n = model.vals.count
        guard n > 0 else { return 0 }
        return Double(model.vals.filter { $0 >= 0 }.count) / Double(n)
    }

    var body: some View {
        ArcadeShell(model: model,
                    spec: GameID.torches.spec ?? GameSpec(title: "Arena Seating", mechanic: "", premise: "", game: .torches),
                    accent: Lu.grape, onClose: onClose,
                    backdrop: { ASBackdrop(fill: fillShare, cheer: model.cheerStart).animation(.easeOut(duration: 0.5), value: fillShare) }) {
            VStack(spacing: 8) {
                HUDSpace(64)
                ruleStrip
                GeometryReader { geo in
                    ASBoard(model: model, size: geo.size, dropTarget: dropCell)
                        .shellFrame { model.boardFrame = $0 }
                        .background(GeometryReader { b in
                            Color.clear.preference(key: ASBoardFrame.self, value: b.frame(in: .named("asPlay")))
                        })
                }
                message
                tray
            }
            .padding(.horizontal, 12).padding(.bottom, 10)
            .coordinateSpace(name: "asPlay")
            .onPreferenceChange(ASBoardFrame.self) { boardFrame = $0 }
            .overlay(alignment: .topLeading) {
                if let v = dragValue, model.p != nil {
                    ASFan(look: model.look(v), size: 64)
                        .scaleEffect(1.15)
                        .shadow(color: .black.opacity(0.4), radius: 6, y: 4)
                        .position(x: dragAt.x, y: dragAt.y - 30)
                        .allowsHitTesting(false)
                }
            }
        }
    }

    private var dropCell: Int? {
        guard dragValue != nil, let p = model.p else { return nil }
        let g = ASGeom(n: p.n, sight: p.kind == .sight, size: boardFrame.size)
        let i = g.cell(at: CGPoint(x: dragAt.x - boardFrame.minX, y: dragAt.y - boardFrame.minY - 30))
        return i.flatMap { model.vals.indices.contains($0) && model.vals[$0] < 0 ? $0 : nil }
    }

    // MARK: Rules + buttons

    private var ruleStrip: some View {
        HStack(spacing: 8) {
            roundButton("speaker.wave.2.fill") { model.repeatLine() }
            Spacer(minLength: 0)
            HStack(spacing: 6) {
                chip("↔︎↕︎", "no repeats")
                if model.p?.boxed == true { chip("▦", "boxes") }
                if model.p?.kind == .sight { chip("👁", "sightlines") }
                if model.p?.kind == .killer { chip("∑", "cages") }
            }
            .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color(hex: Lu.gold), lineWidth: 3)
                .shadow(color: Color(hex: Lu.gold), radius: 6).padding(-4).opacity(model.newRule ? 1 : 0))
            Spacer(minLength: 0)
            roundButton("lightbulb.fill", tint: Lu.gold) { model.hintButton() }
        }
        .frame(height: 44)
    }

    /// Three rule chips at once (boxes + sightlines or cages) are set a size down, so each stays on
    /// one line.
    private var threeChips: Bool { model.p?.boxed == true && (model.p?.kind == .sight || model.p?.kind == .killer) }

    private func chip(_ icon: String, _ text: String) -> some View {
        HStack(spacing: threeChips ? 3 : 4) {
            Text(icon).font(.system(size: threeChips ? 12 : 14, weight: .bold)).foregroundStyle(Color(hex: Lu.gold))
            Text(text).font(luFont(threeChips ? 12 : 13, .heavy)).foregroundStyle(Color(hex: Lu.ink))
                .lineLimit(1).fixedSize()
        }
        .padding(.horizontal, threeChips ? 6 : 8).padding(.vertical, 6)
        .background(luGlass(10))
    }

    private func roundButton(_ symbol: String, tint: UInt = Lu.ink, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: symbol).font(.system(size: 18, weight: .bold))
                .foregroundStyle(Color(hex: tint))
                .frame(width: 44, height: 44)
                .background(luGlass(22))
        }
        .buttonStyle(.plain)
    }

    // MARK: Message

    private var message: some View {
        let hex: UInt = {
            switch model.tone {
            case .good: return Lu.mint
            case .bad: return 0xff9a86
            case .hint: return 0x8fd8ff
            case .rule: return Lu.gold
            case .plain: return Lu.ink
            }
        }()
        return Text(model.text)
            .font(luFont(model.text.count > 70 ? 14 : 16, .heavy))
            .foregroundStyle(Color(hex: hex))
            .multilineTextAlignment(.center)
            .lineLimit(3)
            .minimumScaleFactor(0.7)
            .padding(.horizontal, 14).padding(.vertical, 6)
            .frame(maxWidth: .infinity, minHeight: 60, maxHeight: 60)
            // Darker than plain glass: mint / sky hint lines must read on the sandy floor.
            .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(Color(hex: 0x2a1a10).opacity(0.8))
                .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).stroke(Color.white.opacity(0.2), lineWidth: 1)))
            .overlay(alignment: .top) {
                if model.cheerStart != nil {
                    Text("🎉 FULL HOUSE! 🎉").font(luFont(30)).foregroundStyle(Color(hex: Lu.gold))
                        .shadow(color: .black.opacity(0.6), radius: 4)
                        .offset(y: -54)
                        .transition(.scale(scale: 0.3).combined(with: .opacity))
                }
            }
            .animation(.spring(response: 0.35, dampingFraction: 0.55), value: model.cheerStart)
    }

    // MARK: Tray — the fans waiting at the gate

    private var tray: some View {
        GeometryReader { geo in
            let n = model.p?.n ?? 0
            let size = n == 0 ? 0 : min(74, (geo.size.width - 6 * CGFloat(n - 1) - 16) / CGFloat(n))
            HStack(spacing: 6) {
                ForEach(0..<n, id: \.self) { v in token(v, size: size) }
            }
            .frame(width: geo.size.width, height: geo.size.height)
        }
        .frame(height: 92)
    }

    private func token(_ v: Int, size: CGFloat) -> some View {
        let left = model.left(v)
        let armed = model.armed == v
        return ZStack(alignment: .topTrailing) {
            RoundedRectangle(cornerRadius: 14)
                .fill(LinearGradient(colors: [Color(hex: armed ? 0x8a6a2a : 0x5a3e2a), Color(hex: armed ? 0x5a4218 : 0x3a281c)],
                                     startPoint: .top, endPoint: .bottom))
                .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(hex: armed ? Lu.gold : 0xb89060), lineWidth: armed ? 3.5 : 1.5))
            ASFan(look: model.look(v), size: size * 0.92)
                .frame(width: size, height: size)
            Text("\(left)")
                .font(luFont(13, .heavy)).foregroundStyle(Color(hex: Lu.inkDark))
                .frame(minWidth: 22, minHeight: 22)
                .background(Circle().fill(Color(hex: left > 0 ? Lu.gold : 0x8a8070)))
                .offset(x: 6, y: -6)
        }
        .frame(width: size, height: size)
        .opacity(left > 0 ? 1 : 0.35)
        .scaleEffect(armed ? 1.1 : 1)
        .offset(y: armed ? -6 : 0)
        .shadow(color: armed ? Color(hex: Lu.gold).opacity(0.7) : .black.opacity(0.3), radius: armed ? 8 : 3, y: 2)
        .contentShape(Rectangle())
        .onTapGesture { model.tapToken(v) }
        .gesture(DragGesture(minimumDistance: 8, coordinateSpace: .named("asPlay"))
            .onChanged { g in
                guard left > 0, model.phase == .playing else { return }
                if dragValue != v { dragValue = v; Haptics.tap(0.3) }
                dragAt = g.location
            }
            .onEnded { _ in
                if let i = dropCell { model.drop(v, on: i) }
                dragValue = nil
            })
        .animation(.spring(response: 0.25, dampingFraction: 0.6), value: armed)
    }
}
