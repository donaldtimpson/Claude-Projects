import Foundation

// MARK: - Arena Seating · puzzle engine (pure, no UI)
//
// A puzzle is an n × n block of seats; every fan kind sits once in each row and each column (a Latin
// square), and once in each box when the puzzle has boxes (sudoku). Two clue kinds come later:
//   • sightlines — a number outside a row/column says how many fans can be seen from there, tall
//     fans hiding the shorter ones behind them (the "skyscrapers" puzzle; fans are numbered 1…n by
//     height);
//   • cages — a dashed fence whose fans add up to its number, no repeats inside (killer sudoku).
//
// Every puzzle is made by digging seats out of a full solution and keeping a seat empty only if
// `ASSolver` can still finish the whole puzzle by LOGIC ALONE with the techniques allowed for that
// difficulty — full houses, then naked and hidden singles, then pairs/pointing, line reasoning for
// sightlines and sum combinations for cages. The solver only ever makes sound deductions (it never
// guesses), so a puzzle it finishes has exactly one solution. The same solver gives the hints (the
// easiest next seat and WHY) and the autoplayer's moves. `asSelfCheck` re-proves uniqueness by
// brute force.

enum ASKind: Int, CaseIterable { case latin, box4, box6, sight, killer }

struct ASTech: OptionSet {
    let rawValue: Int
    static let fullHouse = ASTech(rawValue: 1)   // a row/column/box with one empty seat
    static let naked     = ASTech(rawValue: 2)   // a seat where only one fan fits
    static let hidden    = ASTech(rawValue: 4)   // a fan that fits only one seat of a row/column/box
    static let pairs     = ASTech(rawValue: 8)   // naked pairs + pointing / claiming
    static let sight     = ASTech(rawValue: 16)  // sightline line reasoning
    static let cage      = ASTech(rawValue: 32)  // cage sum combinations
    static let singles: ASTech = [.fullHouse, .naked, .hidden]
}

/// side: 0 top (looking down a column), 1 right (looking left along a row), 2 bottom, 3 left.
struct ASClue: Hashable { let side: Int, index: Int, count: Int }
struct ASCage: Hashable { let cells: [Int]; let sum: Int }

struct ASRecipe {
    var kind: ASKind
    var n: Int
    var bw = 0, bh = 0              // box width × height (0 = no boxes)
    var empties: Int                // seats to dig out (the most the logic allows, up to this)
    var tech: ASTech
    var clueDrop = 0.0              // sightlines: chance to try hiding each clue
    var cageMax = 3                 // killer: biggest cage
}

struct ASPuzzle {
    let kind: ASKind
    let n: Int, bw: Int, bh: Int
    let sol: [Int]                  // value 0…n-1 per seat (shown as fan kind, or as number value+1)
    var given: [Bool]
    var clues: [ASClue]
    var cages: [ASCage]
    let tech: ASTech
    let units: [[Int]]              // rows, then columns, then boxes
    let peers: [[Int]]
    let cageOf: [Int]               // cage index per seat, -1 = none

    var numbers: Bool { kind == .sight || kind == .killer }
    var boxed: Bool { bw > 0 }
    var empties: Int { given.filter { !$0 }.count }

    init(kind: ASKind, n: Int, bw: Int, bh: Int, sol: [Int], clues: [ASClue], cages: [ASCage], tech: ASTech) {
        self.kind = kind; self.n = n; self.bw = bw; self.bh = bh; self.sol = sol
        self.given = Array(repeating: true, count: n * n)
        self.clues = clues; self.cages = cages; self.tech = tech
        var us: [[Int]] = []
        for r in 0..<n { us.append((0..<n).map { r * n + $0 }) }
        for c in 0..<n { us.append((0..<n).map { $0 * n + c }) }
        if bw > 0 {
            for br in stride(from: 0, to: n, by: bh) {
                for bc in stride(from: 0, to: n, by: bw) {
                    var u: [Int] = []
                    for r in br..<(br + bh) { for c in bc..<(bc + bw) { u.append(r * n + c) } }
                    us.append(u)
                }
            }
        }
        units = us
        var ps: [[Int]] = Array(repeating: [], count: n * n)
        for u in us { for a in u { for b in u where b != a && !ps[a].contains(b) { ps[a].append(b) } } }
        // No repeats inside a cage either.
        for cg in cages { for a in cg.cells { for b in cg.cells where b != a && !ps[a].contains(b) { ps[a].append(b) } } }
        peers = ps
        var co = Array(repeating: -1, count: n * n)
        for (i, cg) in cages.enumerated() { for c in cg.cells { co[c] = i } }
        cageOf = co
    }

    /// The seats of a clue's line, nearest the clue first.
    func line(_ k: ASClue) -> [Int] {
        switch k.side {
        case 0: return (0..<n).map { $0 * n + k.index }
        case 2: return (0..<n).reversed().map { $0 * n + k.index }
        case 3: return (0..<n).map { k.index * n + $0 }
        default: return (0..<n).reversed().map { k.index * n + $0 }
        }
    }

    /// What a unit is called in a hint.
    func unitName(_ u: Int) -> String { u < n ? "row" : (u < 2 * n ? "column" : "box") }
}

/// How many fans are seen looking along `vals` (nearest first): each one taller than all before it.
func asVisible(_ vals: [Int]) -> Int {
    var top = -1, seen = 0
    for v in vals where v > top { top = v; seen += 1 }
    return seen
}

// MARK: Solver

enum ASWhy: Equatable {
    case fullHouse(unit: Int)
    case naked
    case hidden(unit: Int)
    case pair(unit: Int)
    /// A fan confined, inside unit `from`, to the seats it shares with unit `to`, so the rest of
    /// `to` can't have it (pointing: box → row/column; claiming: row/column → box).
    case pointing(from: Int, to: Int, value: Int)
    case sight(clue: Int)
    case cage(cage: Int)
}

struct ASStep: Equatable {
    let cell: Int, value: Int
    let why: ASWhy
    /// A hidden single that an advanced step made possible: the unit where the fan now has only
    /// this seat (`why` is the advanced step that ruled out the others).
    var via: Int? = nil
}

struct ASSolver {
    let p: ASPuzzle
    let tech: ASTech
    var val: [Int]                  // -1 = empty
    var cand: [Int]                 // bitmask of fans that may still sit here
    var elimBy: [ASWhy?]            // the advanced reason that last narrowed a seat
    var elimVal: [[ASWhy?]]         // per seat and fan: the advanced reason that ruled it out
    private(set) var broken = false
    let full: Int

    init(_ p: ASPuzzle, tech: ASTech? = nil, values: [Int]? = nil) {
        self.p = p
        self.tech = tech ?? p.tech
        full = (1 << p.n) - 1
        val = values ?? p.sol.indices.map { p.given[$0] ? p.sol[$0] : -1 }
        cand = Array(repeating: full, count: p.n * p.n)
        elimBy = Array(repeating: nil, count: p.n * p.n)
        elimVal = Array(repeating: Array(repeating: nil, count: p.n), count: p.n * p.n)
        for i in val.indices where val[i] >= 0 { cand[i] = 1 << val[i] }
        for i in val.indices where val[i] >= 0 {
            for q in p.peers[i] where val[q] < 0 { cand[q] &= ~(1 << val[i]) }
        }
    }

    var done: Bool { !val.contains(-1) }

    mutating func place(_ cell: Int, _ v: Int) {
        val[cell] = v
        cand[cell] = 1 << v
        for q in p.peers[cell] where val[q] < 0 { cand[q] &= ~(1 << v) }
    }

    /// The easiest next seat that logic fixes, and why; nil when the techniques are stuck.
    mutating func next() -> ASStep? {
        while !broken {
            if let s = singles() { return s }
            if !advance() { return nil }
        }
        return nil
    }

    /// Solves as far as logic goes; true if every seat got filled.
    mutating func solveAll() -> Bool {
        while let s = next() { place(s.cell, s.value) }
        return done && !broken
    }

    private mutating func singles() -> ASStep? {
        for i in val.indices where val[i] < 0 && cand[i] == 0 { broken = true; return nil }
        if tech.contains(.fullHouse) {
            for (ui, u) in p.units.enumerated() {
                var empty = -1, count = 0, used = 0
                for c in u { if val[c] < 0 { empty = c; count += 1 } else { used |= 1 << val[c] } }
                if count == 1 {
                    let m = full & ~used
                    if m.nonzeroBitCount == 1, cand[empty] & m != 0 {
                        return ASStep(cell: empty, value: m.trailingZeroBitCount, why: .fullHouse(unit: ui))
                    }
                }
            }
        }
        if tech.contains(.naked) {
            for i in val.indices where val[i] < 0 && cand[i].nonzeroBitCount == 1 {
                return ASStep(cell: i, value: cand[i].trailingZeroBitCount, why: elimBy[i] ?? .naked)
            }
        }
        if tech.contains(.hidden) {
            for (ui, u) in p.units.enumerated() {
                var placed = 0
                for c in u where val[c] >= 0 { placed |= 1 << val[c] }
                for v in 0..<p.n where placed & (1 << v) == 0 {
                    var spot = -1, count = 0
                    for c in u where val[c] < 0 && cand[c] & (1 << v) != 0 { spot = c; count += 1 }
                    if count == 1 {
                        // If an advanced step ruled the fan out of another seat here, that step is the why.
                        var via: ASWhy?
                        for c in u where val[c] < 0 && c != spot { if let w = elimVal[c][v] { via = w; break } }
                        if let via { return ASStep(cell: spot, value: v, why: via, via: ui) }
                        return ASStep(cell: spot, value: v, why: .hidden(unit: ui))
                    }
                }
            }
        }
        return nil
    }

    /// One round of the advanced techniques (the clue kinds first); true if anything narrowed.
    private mutating func advance() -> Bool {
        if tech.contains(.sight) && sightlines() { return true }
        if tech.contains(.cage) && cageSums() { return true }
        if tech.contains(.pairs) && pairsAndPointing() { return true }
        return false
    }

    private mutating func narrow(_ cell: Int, to m: Int, _ why: ASWhy) -> Bool {
        guard val[cell] < 0, cand[cell] & ~m != 0 else { return false }
        var gone = cand[cell] & ~m
        while gone != 0 { elimVal[cell][gone.trailingZeroBitCount] = why; gone &= gone - 1 }
        cand[cell] &= m
        elimBy[cell] = why
        return true
    }

    /// For each row/column with a sightline clue, try every arrangement the seats still allow; a
    /// fan that sits in no arrangement fitting the clue(s) can't sit there.
    private mutating func sightlines() -> Bool {
        let n = p.n
        var changed = false
        for lineNo in 0..<(2 * n) {
            let isRow = lineNo < n, idx = lineNo % n
            let near = p.clues.firstIndex { $0.side == (isRow ? 3 : 0) && $0.index == idx }
            let far = p.clues.firstIndex { $0.side == (isRow ? 1 : 2) && $0.index == idx }
            guard near != nil || far != nil else { continue }
            let cells = isRow ? (0..<n).map { idx * n + $0 } : (0..<n).map { $0 * n + idx }
            if cells.allSatisfy({ val[$0] >= 0 }) { continue }
            let nearCount = near.map { p.clues[$0].count }, farCount = far.map { p.clues[$0].count }
            // Supports under the near clue alone, the far clue alone, and both together — so a
            // narrowed seat names the clue that really forced it.
            var sNear = Array(repeating: 0, count: n), sFar = sNear, support = sNear
            var cur = Array(repeating: 0, count: n)
            func dfs(_ k: Int, _ used: Int) {
                if k == n {
                    let okNear = nearCount.map { asVisible(cur) == $0 } ?? true
                    let okFar = farCount.map { asVisible(cur.reversed()) == $0 } ?? true
                    for j in 0..<n {
                        if okNear { sNear[j] |= 1 << cur[j] }
                        if okFar { sFar[j] |= 1 << cur[j] }
                        if okNear && okFar { support[j] |= 1 << cur[j] }
                    }
                    return
                }
                var m = cand[cells[k]] & ~used
                while m != 0 {
                    let v = m.trailingZeroBitCount
                    m &= m - 1
                    cur[k] = v
                    dfs(k + 1, used | (1 << v))
                }
            }
            dfs(0, 0)
            for j in 0..<n {
                let c = cells[j]
                guard val[c] < 0, cand[c] & ~support[j] != 0 else { continue }
                // The clue that does it alone; if it takes both, the one that does more of it.
                let soloNear = near != nil && cand[c] & sNear[j] == cand[c] & support[j]
                let soloFar = far != nil && cand[c] & sFar[j] == cand[c] & support[j]
                let ki: Int
                if soloNear { ki = near! } else if soloFar { ki = far! }
                else if let a = near, let b = far {
                    ki = (cand[c] & ~sNear[j]).nonzeroBitCount >= (cand[c] & ~sFar[j]).nonzeroBitCount ? a : b
                } else { ki = near ?? far! }
                if narrow(c, to: support[j], .sight(clue: ki)) { changed = true }
            }
            if changed { return true }
        }
        return changed
    }

    /// For each cage, try every set of different fans that adds up to its sum (and fits the seats).
    private mutating func cageSums() -> Bool {
        var changed = false
        for (ci, cg) in p.cages.enumerated() {
            let cells = cg.cells
            if cells.allSatisfy({ val[$0] >= 0 }) { continue }
            var support = Array(repeating: 0, count: cells.count)
            var cur = Array(repeating: 0, count: cells.count)
            func dfs(_ k: Int, _ used: Int, _ sum: Int) {
                if sum > cg.sum { return }
                if k == cells.count {
                    if sum == cg.sum { for j in cells.indices { support[j] |= 1 << cur[j] } }
                    return
                }
                var m = cand[cells[k]] & ~used
                while m != 0 {
                    let v = m.trailingZeroBitCount
                    m &= m - 1
                    cur[k] = v
                    dfs(k + 1, used | (1 << v), sum + v + 1)
                }
            }
            dfs(0, 0, 0)
            for j in cells.indices where narrow(cells[j], to: support[j], .cage(cage: ci)) { changed = true }
            if changed { return true }
        }
        return changed
    }

    /// Naked pairs in any unit; pointing (a box's fan confined to one line) and claiming (a line's
    /// fan confined to one box).
    private mutating func pairsAndPointing() -> Bool {
        for (ui, u) in p.units.enumerated() {
            let open = u.filter { val[$0] < 0 }
            for a in 0..<open.count where cand[open[a]].nonzeroBitCount == 2 {
                for b in (a + 1)..<max(a + 1, open.count) where cand[open[b]] == cand[open[a]] {
                    var hit = false
                    for c in open where c != open[a] && c != open[b] {
                        if narrow(c, to: ~cand[open[a]] & full, .pair(unit: ui)) { hit = true }
                    }
                    if hit { return true }
                }
            }
        }
        guard p.boxed else { return false }
        let n = p.n
        for (bi, box) in p.units.enumerated() where bi >= 2 * n {
            for v in 0..<n {
                let spots = box.filter { val[$0] < 0 && cand[$0] & (1 << v) != 0 }
                guard spots.count >= 2 else { continue }
                for lineUnit in [Set(spots.map { $0 / n }), Set(spots.map { $0 % n })] where lineUnit.count == 1 {
                    let isRow = lineUnit == Set(spots.map { $0 / n })
                    let li = lineUnit.first!
                    let lineCells = isRow ? (0..<n).map { li * n + $0 } : (0..<n).map { $0 * n + li }
                    var hit = false
                    for c in lineCells where !box.contains(c) {
                        if narrow(c, to: full & ~(1 << v), .pointing(from: bi, to: isRow ? li : n + li, value: v)) { hit = true }
                    }
                    if hit { return true }
                }
            }
        }
        for li in 0..<(2 * n) {
            let line = p.units[li]
            for v in 0..<n {
                let spots = line.filter { val[$0] < 0 && cand[$0] & (1 << v) != 0 }
                guard spots.count >= 2 else { continue }
                let boxes = Set(spots.map { p.boxIndex($0) })
                guard boxes.count == 1, let b = boxes.first else { continue }
                var hit = false
                for c in p.units[2 * n + b] where !line.contains(c) {
                    if narrow(c, to: full & ~(1 << v), .pointing(from: li, to: 2 * n + b, value: v)) { hit = true }
                }
                if hit { return true }
            }
        }
        return false
    }
}

extension ASPuzzle {
    func boxIndex(_ cell: Int) -> Int {
        guard bw > 0 else { return -1 }
        let r = cell / n, c = cell % n
        return (r / bh) * (n / bw) + c / bw
    }
}

// MARK: Generator

/// A random full solution: a Latin square (or sudoku when boxed) by randomised backtracking.
func asRandomSolution(n: Int, bw: Int, bh: Int) -> [Int] {
    if bw > 0 {
        // Boxed: a base sudoku pattern, then shuffled bands, rows within bands, stacks, columns
        // within stacks and fan labels — instant, and plain backtracking can stall on a bad draw.
        let rows = Array(0..<(n / bh)).diceShuffled().flatMap { b in Array(0..<bh).diceShuffled().map { b * bh + $0 } }
        let cols = Array(0..<(n / bw)).diceShuffled().flatMap { s in Array(0..<bw).diceShuffled().map { s * bw + $0 } }
        let label = Array(0..<n).diceShuffled()
        var g = Array(repeating: 0, count: n * n)
        for r in 0..<n {
            for c in 0..<n {
                let rr = rows[r], cc = cols[c]
                g[r * n + c] = label[(bw * (rr % bh) + rr / bh + cc) % n]
            }
        }
        return g
    }
    var g = Array(repeating: -1, count: n * n)
    func ok(_ i: Int, _ v: Int) -> Bool {
        let r = i / n, c = i % n
        for k in 0..<n where g[r * n + k] == v || g[k * n + c] == v { return false }
        if bw > 0 {
            let br = (r / bh) * bh, bc = (c / bw) * bw
            for rr in br..<(br + bh) { for cc in bc..<(bc + bw) where g[rr * n + cc] == v { return false } }
        }
        return true
    }
    func fill(_ i: Int) -> Bool {
        if i == n * n { return true }
        for v in (0..<n).diceShuffled() where ok(i, v) {
            g[i] = v
            if fill(i + 1) { return true }
            g[i] = -1
        }
        return false
    }
    _ = fill(0)
    return g
}

/// Random cages of 2…`maxSize` neighbouring seats with no repeated fan; a seat left alone stays
/// uncaged.
func asMakeCages(sol: [Int], n: Int, maxSize: Int) -> [ASCage] {
    var owner = Array(repeating: -1, count: n * n)
    var cages: [ASCage] = []
    for start in (0..<(n * n)).diceShuffled() where owner[start] < 0 {
        var cells = [start]
        owner[start] = cages.count
        let want = LudusDice.int(2...maxSize)
        while cells.count < want {
            var options: [Int] = []
            for c in cells {
                let r = c / n, col = c % n
                for (dr, dc) in [(0, 1), (1, 0), (0, -1), (-1, 0)] {
                    let rr = r + dr, cc = col + dc
                    guard rr >= 0, rr < n, cc >= 0, cc < n else { continue }
                    let q = rr * n + cc
                    if owner[q] < 0 && !cells.contains(where: { sol[$0] == sol[q] }) && !options.contains(q) { options.append(q) }
                }
            }
            guard let q = options.dicePick() else { break }
            cells.append(q); owner[q] = cages.count
        }
        if cells.count == 1 { owner[start] = -2; continue }
        cages.append(ASCage(cells: cells.sorted(), sum: cells.reduce(0) { $0 + sol[$1] + 1 }))
    }
    return cages
}

func asSolves(_ p: ASPuzzle) -> Bool {
    var s = ASSolver(p)
    return s.solveAll() && s.val == p.sol
}

/// Builds a puzzle for `r`: a solution, its clues, then seats dug out while logic still solves it.
func asMake(_ r: ASRecipe) -> ASPuzzle {
    let sol = asRandomSolution(n: r.n, bw: r.bw, bh: r.bh)
    var clues: [ASClue] = []
    var cages: [ASCage] = []
    if r.kind == .sight {
        for side in 0..<4 {
            for i in 0..<r.n {
                let base = ASPuzzle(kind: r.kind, n: r.n, bw: 0, bh: 0, sol: sol, clues: [], cages: [], tech: r.tech)
                let k0 = ASClue(side: side, index: i, count: 0)
                clues.append(ASClue(side: side, index: i, count: asVisible(base.line(k0).map { sol[$0] })))
            }
        }
    }
    if r.kind == .killer { cages = asMakeCages(sol: sol, n: r.n, maxSize: r.cageMax) }
    var p = ASPuzzle(kind: r.kind, n: r.n, bw: r.bw, bh: r.bh, sol: sol, clues: clues, cages: cages, tech: r.tech)
    var dug = 0
    for c in (0..<(r.n * r.n)).diceShuffled() where dug < r.empties {
        p.given[c] = false
        if asSolves(p) { dug += 1 } else { p.given[c] = true }
    }
    if r.kind == .sight && r.clueDrop > 0 {
        for k in p.clues.diceShuffled() where LudusDice.unit() < r.clueDrop {
            var q = ASPuzzle(kind: p.kind, n: p.n, bw: 0, bh: 0, sol: sol,
                             clues: p.clues.filter { $0 != k }, cages: [], tech: r.tech)
            q.given = p.given
            if asSolves(q) { p = q }
        }
    }
    return p
}

// MARK: Brute force (self-check only)

/// Counts solutions (stopping at `limit`) by plain backtracking over every rule — no logic.
func asCountSolutions(_ p: ASPuzzle, limit: Int = 2) -> Int {
    let n = p.n
    var g = p.sol.indices.map { p.given[$0] ? p.sol[$0] : -1 }
    var count = 0
    func lineOK(_ k: ASClue) -> Bool {
        let vals = p.line(k).map { g[$0] }
        if vals.contains(-1) { return true }
        return asVisible(vals) == k.count
    }
    func cageOK(_ cg: ASCage) -> Bool {
        var sum = 0, open = false
        for c in cg.cells { if g[c] < 0 { open = true } else { sum += g[c] + 1 } }
        let openCount = cg.cells.filter { g[$0] < 0 }.count
        return open ? sum + openCount <= cg.sum : sum == cg.sum
    }
    func ok(_ i: Int) -> Bool {
        let v = g[i]
        for q in p.peers[i] where g[q] == v { return false }
        let ci = p.cageOf[i]
        if ci >= 0 {
            for q in p.cages[ci].cells where q != i && g[q] == v { return false }
            if !cageOK(p.cages[ci]) { return false }
        }
        for k in p.clues where p.line(k).contains(i) && !lineOK(k) { return false }
        return true
    }
    func go(_ i: Int) {
        if count >= limit { return }
        if i == n * n { count += 1; return }
        if g[i] >= 0 { go(i + 1); return }
        for v in 0..<n {
            g[i] = v
            if ok(i) { go(i + 1) }
            g[i] = -1
            if count >= limit { return }
        }
    }
    // The givens themselves must already be consistent.
    for i in g.indices where g[i] >= 0 && !ok(i) { return 0 }
    go(0)
    return count
}
