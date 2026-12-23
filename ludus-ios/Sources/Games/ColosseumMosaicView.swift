import SwiftUI

// MARK: - Mosaic Mender  (Brain Benders · patterns)
//
// Mus the mouse dashes across the Emperor's mosaic floor and pinches a tile! Work out the pattern
// and drag the right tile from the basket up into the gap (or just tap it). The right one clicks
// in with a sparkle; a wrong one pops back out and the right tile glides in, so the answer shows.
//
// Difficulty is continuous (`d`). Pattern KINDS fade in by `tier` and older kinds stay as review:
//   d 1    A B A B …               (two colours)
//   d 2.2  A B C / A A B / A B B   (longer units, the gap moves inside the row)
//   d 3.4  growing dots (1 2 3 …, or counting down) and tiles that turn a quarter each step
//   d 4.4  Roman-numeral tiles counting up: I II III IV … (small digits help until d≈6)
//   d 5.4  two rules at once — shapes in twos, colours in threes
//   d 6.2  3 × 3 grids, one rule ACROSS and one DOWN: shape by row + colour by column, a tile
//          that turns ¼ each step across while the colour changes down, or numerals that go up by
//          one step across and another down (II IV VI / V VII IX …)
//   d 7    numeral sequences that skip-count, count down, double or halve; Latin squares
//   d 7.8  mirror mosaics of LOPSIDED tiles (half-squares, flags, turned triangles): the right
//          half is the left half's reflection, so the copy is wrong — the reflected tile is right
//   d 8.8  four-way mirrors (left↔right and top↔bottom), and square / triangle / Fibonacci
//          numerals (I IV IX XVI …)
//   from d 8.4 some rounds have TWO gaps (up to half by d 10), filled one after the other
// Basket size grows 2 → 5, and the wrong tiles creep closer to the right one (one feature off;
// for mirrors the un-mirrored copy; for numbers the next-door numbers and the other rule's guess).
// Every puzzle is checked as it's made: each gap has exactly one tile that fits (`mCheck`).

// MARK: Tiles

private struct MTile: Hashable {
    var shape: Int          // 0 circle, 1 square, 2 triangle, 3 diamond, 4 half, 5 star, 6 dots, 7 flag, 8 numeral
    var colour: Int         // index into mColours
    var rot = 0             // quarter turns clockwise (triangle, half, flag)
    var flip = false        // flag only: drawn mirror-image (before the turn)
    var pips = 0            // dots (shape 6) or the number on a numeral (shape 8)
}

// Colour-blind safe (`CVDSafe`): red, blue, yellow, green, black step in lightness too, and each
// colour wears its house pattern (red stripes, blue dots, green chevrons; yellow and black plain),
// so a colour-only pattern can be solved without seeing hue.
private let mColours: [UInt] = [CVDSafe.red, CVDSafe.blue, CVDSafe.yellow, CVDSafe.green, 0x2f2a33]
private let mPatterns: [SwatchPattern] = [.stripes, .dots, .plain, .chevrons, .plain]
private let mColourWords = ["red", "blue", "yellow", "green", "black"]
private let mPlainShapes = [0, 1, 3, 5]        // never turned (a star stays upright)
private let mTurnShapes = [2, 4, 7]            // lopsided: turning — and mirroring — shows

private func mRandom(_ shapes: [Int] = mPlainShapes) -> MTile {
    MTile(shape: shapes.dicePick()!, colour: LudusDice.int(0..<mColours.count))
}

/// A lopsided tile in a random pose (a triangle only on its side, so a mirror moves it).
private func mLopsided(colour: Int? = nil) -> MTile {
    let s = mTurnShapes.dicePick()!
    var t = MTile(shape: s, colour: colour ?? LudusDice.int(0..<mColours.count))
    t.rot = s == 2 ? [1, 3].dicePick()! : LudusDice.int(0..<4)
    if s == 7 { t.flip = LudusDice.coin() }
    return t
}

/// The tile reflected left↔right. Rendering = flip (flag), then turn `rot` quarter-turns clockwise:
/// reflecting T·F^f gives T^-r·F^(1-f). The half-square (lower-left corner at rot 0) is its own
/// reflection across a diagonal, so its mirror is a turn: corner BL↔BR, TL↔TR = rot 3 − r.
/// The triangle (apex up at rot 0) mirrors to rot −r. Checked against real point sets in the selfcheck.
private func mH(_ t: MTile) -> MTile {
    var o = t
    switch t.shape {
    case 2: o.rot = (4 - t.rot) % 4
    case 4: o.rot = (7 - t.rot) % 4
    case 7: o.rot = (4 - t.rot) % 4; o.flip.toggle()
    default: break
    }
    return o
}

/// The tile reflected top↔bottom (= a half-turn after a left↔right mirror).
private func mV(_ t: MTile) -> MTile {
    var o = t
    switch t.shape {
    case 2: o.rot = (6 - t.rot) % 4
    case 4: o.rot = (5 - t.rot) % 4
    case 7: o.rot = (6 - t.rot) % 4; o.flip.toggle()
    default: break
    }
    return o
}

private func mRoman(_ n: Int) -> String {
    guard n > 0 else { return "–" }
    let table: [(Int, String)] = [(100, "C"), (90, "XC"), (50, "L"), (40, "XL"), (10, "X"), (9, "IX"),
                                  (5, "V"), (4, "IV"), (1, "I")]
    var n = n, out = ""
    for (v, s) in table { while n >= v { out += s; n -= v } }
    return out
}

/// How a puzzle's tiles are tied together — what the fit check tests.
private enum MRule { case row, grid, latin, mirror, quad }

private struct MPuzzle {
    var rows: Int, cols: Int
    var tiles: [MTile]
    var gaps: [Int]                 // one, or two (filled in this order)
    var rule: MRule = .row
    var hint = false                // numerals also show small digits
    var mirror: Bool { rule == .mirror || rule == .quad }
    func answer(_ k: Int) -> MTile { tiles[gaps[k]] }
}

// MARK: The fit check
//
// A row's features (shape, colour, pose, number) each have to follow SOME rule a child might see —
// repeat every q (q ≤ half the row), turn a steady amount, or for numbers: add a steady amount,
// multiply / halve, add a growing amount (steady 2nd difference), or add the last two. A grid's
// features follow one rule across and one down: the same along each row, the same down each column,
// or adding steady steps across and down. Latin squares: every row the same set, no repeats in a
// column. Mirrors: each tile is its partner's reflection. `mCheck` tries EVERY value in each gap and
// passes only if the intended tile is the single one that fits.

private func mPeriodic(_ v: [Int]) -> Bool {
    let n = v.count
    for q in 1...max(1, n / 2) where (q..<n).allSatisfy({ v[$0] == v[$0 - q] }) { return true }
    return false
}

private func mNumberRow(_ v: [Int]) -> Bool {
    let n = v.count
    guard n >= 3 else { return true }
    let d = (1..<n).map { v[$0] - v[$0 - 1] }
    if Set(d).count == 1 { return true }                                         // add a steady amount
    if (2..<n).allSatisfy({ d[$0 - 1] - d[$0 - 2] == d[1] - d[0] }) { return true }  // steady 2nd difference
    if (2..<n).allSatisfy({ v[$0] == v[$0 - 1] + v[$0 - 2] }) { return true }   // add the last two
    for k in 2...3 {
        if (1..<n).allSatisfy({ v[$0] == v[$0 - 1] * k }) { return true }        // × k
        if (1..<n).allSatisfy({ v[$0 - 1] == v[$0] * k }) { return true }        // ÷ k
    }
    return mPeriodic(v)
}

private func mTurnRow(_ o: [Int]) -> Bool {
    // pose = rot + 4·flip: a steady quarter-turn step with the flip unchanged, or a repeat
    if Set(o.map { $0 / 4 }).count == 1 {
        let r = o.map { $0 % 4 }
        let s = (r[1] - r[0] + 4) % 4
        if (1..<r.count).allSatisfy({ (r[$0] - r[$0 - 1] + 4) % 4 == s }) { return true }
    }
    return mPeriodic(o)
}

private func mGridFits(_ v: [Int], rows: Int, cols: Int, additive: Bool, mod: Int? = nil) -> Bool {
    func at(_ r: Int, _ c: Int) -> Int { v[r * cols + c] }
    let rowConst = (0..<rows).allSatisfy { r in (0..<cols).allSatisfy { at(r, $0) == at(r, 0) } }
    let colConst = (0..<cols).allSatisfy { c in (0..<rows).allSatisfy { at($0, c) == at(0, c) } }
    if rowConst || colConst { return true }
    guard additive else { return false }
    if let m = mod {
        guard Set(v.map { $0 / 4 }).count == 1 else { return false }
        let dx = (at(0, 1) - at(0, 0) + m) % m, dy = (at(1, 0) - at(0, 0) + m) % m
        return (0..<rows).allSatisfy { r in (0..<cols).allSatisfy { c in
            ((at(r, c) - at(0, 0) - c * dx - r * dy) % m + m) % m == 0 } }
    }
    let dx = at(0, 1) - at(0, 0), dy = at(1, 0) - at(0, 0)
    return (0..<rows).allSatisfy { r in (0..<cols).allSatisfy { c in at(r, c) == at(0, 0) + c * dx + r * dy } }
}

/// The values one feature can take in each gap so that the feature still follows a rule. Returns
/// every fitting combination (1 gap: [[v]], 2 gaps: [[v1, v2]]).
private func mFeatureFits(_ p: MPuzzle, _ f: (MTile) -> Int, domain: ClosedRange<Int>, kind: Int) -> [[Int]] {
    var v = p.tiles.map(f)
    var out: [[Int]] = []
    func test() -> Bool {
        if p.rule == .row {
            switch kind {
            case 2: return mTurnRow(v)
            case 3: return mNumberRow(v)
            default: return mPeriodic(v)
            }
        }
        return mGridFits(v, rows: p.rows, cols: p.cols, additive: kind >= 2, mod: kind == 2 ? 4 : nil)
    }
    if p.gaps.count == 1 {
        for a in domain { v[p.gaps[0]] = a; if test() { out.append([a]) } }
    } else {
        for a in domain { for b in domain {
            v[p.gaps[0]] = a; v[p.gaps[1]] = b
            if test() { out.append([a, b]) }
        } }
    }
    return out
}

/// Every tile a gap could hold in a mirror / Latin check.
private let mUniverse: [MTile] = {
    var u: [MTile] = []
    for c in 0..<mColours.count {
        for s in mPlainShapes { u.append(MTile(shape: s, colour: c)) }
        for r in 0..<4 {
            u.append(MTile(shape: 2, colour: c, rot: r))
            u.append(MTile(shape: 4, colour: c, rot: r))
            u.append(MTile(shape: 7, colour: c, rot: r))
            u.append(MTile(shape: 7, colour: c, rot: r, flip: true))
        }
    }
    return u
}()

private func mWholeFits(_ p: MPuzzle, _ t: [MTile]) -> Bool {
    let R = p.rows, C = p.cols
    switch p.rule {
    case .latin:
        let set0 = Set(t[0..<C])
        guard set0.count == C else { return false }
        for r in 0..<R where Set(t[r * C..<(r + 1) * C]) != set0 { return false }
        for c in 0..<C where Set((0..<R).map { t[$0 * C + c] }).count != R { return false }
        return true
    case .mirror, .quad:
        for r in 0..<R { for c in 0..<C / 2 where t[r * C + C - 1 - c] != mH(t[r * C + c]) { return false } }
        if p.rule == .quad {
            for r in 0..<R / 2 { for c in 0..<C where t[(R - 1 - r) * C + c] != mV(t[r * C + c]) { return false } }
        }
        return true
    default:
        return false
    }
}

/// True when every gap has exactly one tile that fits — the intended one.
private func mCheck(_ p: MPuzzle) -> Bool {
    let want = p.gaps.map { p.tiles[$0] }
    switch p.rule {
    case .latin, .mirror, .quad:
        var t = p.tiles, fits = 0
        if p.gaps.count == 1 {
            for a in mUniverse { t[p.gaps[0]] = a; if mWholeFits(p, t) { fits += 1; if a != want[0] { return false } } }
        } else {
            // Only tiles a single gap could hold on its own need pairing up.
            for a in mUniverse { for b in mUniverse {
                t[p.gaps[0]] = a; t[p.gaps[1]] = b
                if mWholeFits(p, t) { fits += 1; if a != want[0] || b != want[1] { return false } }
            } }
        }
        return fits == 1
    case .row, .grid:
        // Numbers: every value up to three times the biggest one showing (×3 is the steepest rule).
        let top = p.tiles.enumerated()
            .filter { !p.gaps.contains($0.offset) && ($0.element.shape == 6 || $0.element.shape == 8) }
            .map(\.element.pips).max()
        let checks: [((MTile) -> Int, ClosedRange<Int>, Int)] = [
            ({ $0.shape }, 0...8, 0),
            ({ $0.colour }, 0...(mColours.count - 1), 0),
            ({ $0.rot + ($0.flip ? 4 : 0) }, 0...7, 2),
            ({ $0.pips }, 0...(top.map { $0 * 3 + 10 } ?? 0), 3),
        ]
        for (f, dom, kind) in checks {
            let fits = mFeatureFits(p, f, domain: dom, kind: kind)
            guard fits.count == 1, fits[0] == want.map(f) else { return false }
        }
        return true
    }
}

// MARK: Pattern makers

/// Distinct tiles (by colour, and by shape when `shapes` is true).
private func mDistinct(_ n: Int, shapes: Bool) -> [MTile] {
    let cs = Array(0..<mColours.count).diceShuffled()
    let ss = mPlainShapes.diceShuffled()
    let one = ss[0]
    return (0..<n).map { i in MTile(shape: shapes ? ss[i % ss.count] : one, colour: cs[i % cs.count]) }
}

/// A numeral sequence of the given difficulty band (0 count, 1 skip / double / down, 2 squares …).
private func mNumbers(_ band: Int) -> [Int] {
    switch band {
    case 0:
        let s = LudusDice.int(1...4)
        return (0..<6).map { s + $0 }
    case 1:
        switch LudusDice.int(0..<5) {
        case 0: let k = [2, 5, 10].dicePick()!; return (0..<6).map { k * ($0 + 1) }
        case 1: let s = [10, 12, 15].dicePick()!; return (0..<6).map { s - $0 }
        case 2: let s = [1, 3].dicePick()!; return (0..<5).map { s << $0 }
        case 3: let s = [48, 80, 64].dicePick()!; return (0..<5).map { s >> $0 }
        default: let k = 3, s = LudusDice.int(1...3); return (0..<6).map { s + k * $0 }
        }
    default:
        switch LudusDice.int(0..<5) {
        case 0: return (1...6).map { $0 * $0 }
        case 1: return (1...6).map { $0 * ($0 + 1) / 2 }
        case 2: return [1, 2, 3, 5, 8, 13]
        case 3: return [1, 3, 9, 27, 81]
        default: let s = LudusDice.int(1...3); return [0, 1, 3, 6, 10, 15].map { s + $0 }
        }
    }
}

@MainActor
private func mMake(_ m: ArcadeModel) -> MPuzzle {
    for _ in 0..<60 {
        var p = mMakeOne(m)
        // Two gaps at the top (grids, Latin squares and mirrors), from 8.4 up to half by 10.
        if p.gaps.count == 1 && p.rows > 1 && m.chance(0.5, from: 8.4, to: 10) {
            let first = p.gaps[0]
            let others = (0..<p.tiles.count).filter { $0 != first }.diceShuffled()
            for g in others.prefix(8) {
                var q = p
                q.gaps = [first, g].sorted()
                if mCheck(q) { p = q; break }
            }
        }
        if mCheck(p) { return p }
    }
    // A plain A B A B never fails the check.
    let u = mDistinct(2, shapes: true)
    return MPuzzle(rows: 1, cols: 6, tiles: (0..<6).map { u[$0 % 2] }, gaps: [5])
}

@MainActor
private func mMakeOne(_ m: ArcadeModel) -> MPuzzle {
    func gapIn(_ n: Int, minIdx: Int) -> Int {
        m.chance(1, from: 2, to: 5) ? LudusDice.int(minIdx..<n) : n - 1
    }
    let hint = !m.chance(1, from: 5.6, to: 7)
    func numerals(_ vals: [Int], minIdx: Int) -> MPuzzle? {
        guard vals.allSatisfy({ mRoman($0).count <= 6 }) else { return nil }
        let c = LudusDice.int(0..<mColours.count)
        let tiles = vals.map { MTile(shape: 8, colour: c, pips: $0) }
        return MPuzzle(rows: 1, cols: tiles.count, tiles: tiles, gaps: [gapIn(tiles.count, minIdx: minIdx)], hint: hint)
    }
    switch m.tier([1, 2.2, 3.4, 4.4, 5.4, 6.2, 7, 7.8, 8.8]) {
    case 0:   // A B A B A B
        let u = mDistinct(2, shapes: m.d < 1.6)
        let n = 6
        return MPuzzle(rows: 1, cols: n, tiles: (0..<n).map { u[$0 % 2] }, gaps: [gapIn(n, minIdx: 2)])
    case 1:   // units of three
        let t = mDistinct(3, shapes: LudusDice.coin())
        let units = [[t[0], t[1], t[2]], [t[0], t[0], t[1]], [t[0], t[1], t[1]]]
        let u = units.dicePick()!
        let n = m.rampInt(6, 8, from: 2.2, to: 5)
        return MPuzzle(rows: 1, cols: n, tiles: (0..<n).map { u[$0 % 3] }, gaps: [gapIn(n, minIdx: 3)])
    case 2:   // growing dots, or a turning tile
        let c = LudusDice.int(0..<mColours.count)
        if LudusDice.coin() {
            let down = m.chance(0.5, from: 3.4, to: 6)
            let n = 5
            let start = down ? 6 : LudusDice.int(1...2)
            let tiles = (0..<n).map { MTile(shape: 6, colour: c, pips: down ? start - $0 : start + $0) }
            return MPuzzle(rows: 1, cols: n, tiles: tiles, gaps: [gapIn(n, minIdx: 2)])
        } else {
            var base = mLopsided(colour: c)
            if base.shape == 2 { base.rot = 0 }
            let step = m.chance(0.5, from: 4, to: 7) ? 3 : 1          // clockwise, or anticlockwise
            let n = 6
            let tiles = (0..<n).map { i -> MTile in var t = base; t.rot = (base.rot + step * i) % 4; return t }
            return MPuzzle(rows: 1, cols: n, tiles: tiles, gaps: [gapIn(n, minIdx: 2)])
        }
    case 3:   // Roman numerals counting up
        return numerals(mNumbers(0).prefix(m.rampInt(5, 6, from: 4.4, to: 6)).map { $0 }, minIdx: 2)
            ?? MPuzzle(rows: 1, cols: 5, tiles: (1...5).map { MTile(shape: 8, colour: 1, pips: $0) }, gaps: [4], hint: hint)
    case 4:   // two rules at once: shape period 2, colour period 3 (or turning + two colours)
        let n = 8
        if LudusDice.coin() {
            let ss = Array(mPlainShapes.diceShuffled().prefix(2)), cs = Array(Array(0..<mColours.count).diceShuffled().prefix(3))
            let tiles = (0..<n).map { MTile(shape: ss[$0 % 2], colour: cs[$0 % 3]) }
            return MPuzzle(rows: 1, cols: n, tiles: tiles, gaps: [LudusDice.int(6..<n)])
        } else {
            let cs = Array(Array(0..<mColours.count).diceShuffled().prefix(2))
            var base = mLopsided()
            if base.shape == 2 { base.rot = 0 }
            let tiles = (0..<n).map { i -> MTile in
                var t = base; t.colour = cs[i % 2]; t.rot = (base.rot + i) % 4; return t
            }
            return MPuzzle(rows: 1, cols: n, tiles: tiles, gaps: [LudusDice.int(4..<n)])
        }
    case 5:   // 3 × 3: one rule across, one rule down
        let rows = 3, cols = 3
        let cs = Array(Array(0..<mColours.count).diceShuffled().prefix(3))
        var tiles: [MTile]
        switch LudusDice.int(0..<3) {
        case 0:   // shape by row, colour by column
            let ss = Array(mPlainShapes.diceShuffled().prefix(rows))
            tiles = (0..<9).map { MTile(shape: ss[$0 / cols], colour: cs[$0 % cols]) }
        case 1:   // turns a quarter each step across; colour changes down
            var base = mLopsided()
            if base.shape == 2 { base.rot = 0 }
            let step = LudusDice.coin() ? 1 : 3
            tiles = (0..<9).map { i -> MTile in
                var t = base; t.colour = cs[i / cols]; t.rot = (base.rot + step * (i % cols)) % 4; return t
            }
        default:  // numerals: + dx across, + dy down
            let a = LudusDice.int(1...3), dx = LudusDice.int(1...2), dy = [2, 3, 4, 5].filter { $0 != dx }.dicePick()!
            let c = LudusDice.int(0..<mColours.count)
            tiles = (0..<9).map { MTile(shape: 8, colour: c, pips: a + ($0 % cols) * dx + ($0 / cols) * dy) }
            return MPuzzle(rows: rows, cols: cols, tiles: tiles, gaps: [LudusDice.int(0..<9)], rule: .grid, hint: hint)
        }
        return MPuzzle(rows: rows, cols: cols, tiles: tiles, gaps: [LudusDice.int(0..<9)], rule: .grid)
    case 6:   // numerals that skip, double, halve or count down — or a Latin square
        if LudusDice.coin(), let p = numerals(mNumbers(1), minIdx: 2) { return p }
        let n = m.rampInt(3, 4, from: 7.5, to: 9.5)
        let base = mDistinct(n, shapes: true)
        let dir = LudusDice.coin() ? 1 : n - 1
        let tiles = (0..<n * n).map { i in base[(i % n + (i / n) * dir) % n] }
        return MPuzzle(rows: n, cols: n, tiles: tiles, gaps: [LudusDice.int(n..<n * n)], rule: .latin)
    case 7:   // mirror of lopsided tiles: the right half reflects the left
        let rows = m.rampInt(3, 4, from: 8, to: 10)
        var tiles = Array(repeating: MTile(shape: 0, colour: 0), count: rows * 4)
        for r in 0..<rows { for c in 0..<2 {
            let t = LudusDice.unit() < 0.75 ? mLopsided() : mRandom()
            tiles[r * 4 + c] = t
            tiles[r * 4 + 3 - c] = mH(t)
        } }
        // The gap goes where the copy would be WRONG (the tile isn't its own reflection) — on a
        // flag when there is one: a half-square or triangle mirrored looks like the same tile
        // turned, so only a flag makes the child tell a reflection from a turn.
        let cands = (0..<tiles.count).filter { tiles[$0] != mH(tiles[$0]) }
        let flags = cands.filter { tiles[$0].shape == 7 }
        return MPuzzle(rows: rows, cols: 4, tiles: tiles, gaps: [(flags.isEmpty ? cands : flags).dicePick() ?? 0], rule: .mirror)
    default:  // four-way mirror, or the hardest numerals
        if LudusDice.coin(), let p = numerals(mNumbers(2), minIdx: 1) { return p }
        var tiles = Array(repeating: MTile(shape: 0, colour: 0), count: 16)
        for r in 0..<2 { for c in 0..<2 {
            let t = LudusDice.unit() < 0.8 ? mLopsided() : mRandom([0, 1, 3])   // no stars: they'd turn upside down
            tiles[r * 4 + c] = t
            tiles[r * 4 + 3 - c] = mH(t)
            tiles[(3 - r) * 4 + c] = mV(t)
            tiles[(3 - r) * 4 + 3 - c] = mH(mV(t))
        } }
        let cands = (0..<16).filter { tiles[$0] != mH(tiles[$0]) || tiles[$0] != mV(tiles[$0]) }
        let flags = cands.filter { tiles[$0].shape == 7 }
        return MPuzzle(rows: 4, cols: 4, tiles: tiles, gaps: [(flags.isEmpty ? cands : flags).dicePick() ?? 0], rule: .quad)
    }
}

/// Wrong tiles for the basket: the most tempting near-misses first, then one feature off from an
/// answer (or two, early on). Never equal to any answer.
@MainActor
private func mDecoys(_ p: MPuzzle, _ k: Int, close: Bool) -> [MTile] {
    let answers = Set(p.gaps.map { p.tiles[$0] })
    let a = p.answer(0)
    var out: [MTile] = []
    func add(_ t: MTile) { if !answers.contains(t) && !out.contains(t) && out.count < k { out.append(t) } }
    if close {
        switch p.rule {
        case .mirror, .quad:
            // The copy (not reflected), and the wrong reflection.
            for g in p.gaps { add(mH(p.tiles[g])); add(mV(p.tiles[g])) }
        default:
            if a.shape == 8 || a.shape == 6 {
                // Next-door numbers, and what "add the same again" would have said.
                let i = p.gaps[0]
                if p.rule == .row && i >= 2 {
                    var t = a; t.pips = p.tiles[i - 1].pips * 2 - p.tiles[i - 2].pips
                    if t.pips > 0 { add(t) }
                }
                for dv in [1, -1, 2, -2] { var t = a; t.pips = a.pips + dv; if t.pips > 0 && (a.shape == 8 || t.pips <= 6) { add(t) } }
            }
        }
        // Tiles from the mosaic itself are tempting too.
        for t in p.tiles.diceShuffled() where p.rule != .mirror && p.rule != .quad { add(t) }
    }
    var tries = 0
    while out.count < k && tries < 300 {
        tries += 1
        var t = p.answer(LudusDice.int(0..<p.gaps.count))
        let flips = close ? 1 : 2
        var kinds = [0, 1]
        if mTurnShapes.contains(t.shape) { kinds.append(2) }
        if t.shape == 6 || t.shape == 8 { kinds = [3, 3, 0] }
        for kind in kinds.diceShuffled().prefix(flips) {
            switch kind {
            case 0: t.colour = (t.colour + LudusDice.int(1..<mColours.count)) % mColours.count
            case 1: if mTurnShapes.contains(t.shape) { t.rot = (t.rot + LudusDice.int(1...3)) % 4 }
                    else { t.shape = mPlainShapes.filter { $0 != t.shape }.dicePick()! }
            case 2: if t.shape == 7 { t.flip.toggle() } else { t.rot = (t.rot + LudusDice.int(1...3)) % 4 }
            default: t.pips = t.shape == 6 ? max(1, min(6, t.pips + [-2, -1, 1, 2].dicePick()!))
                                           : max(1, t.pips + [-3, -2, -1, 1, 2, 3].dicePick()!)
            }
        }
        add(t)
    }
    return out
}

// MARK: - Model

@MainActor
private final class MosaicModel: ArcadeModel {
    @Published var puzzle = MPuzzle(rows: 1, cols: 6, tiles: Array(repeating: MTile(shape: 0, colour: 0), count: 6), gaps: [5])
    @Published var basket: [MTile] = []
    @Published var holeOpen = false          // the mouse has taken the tile
    @Published var mouseX: CGFloat = -0.2    // 0…1 across the mosaic
    @Published var placed: [Int: MTile] = [:]   // what sits in each gap now (by tile index)
    @Published var current = 0               // which gap (index into puzzle.gaps) is being filled
    @Published var bounced: MTile?           // a wrong tile popping back out
    @Published var glowRight = false
    @Published var sparkle = false
    @Published var busy = true
    @Published var roundID = 0

    private var gen = 0

    init() {
        super.init(key: GameID.mosaicMender.rawValue)
        #if DEBUG
        if ProcessInfo.processInfo.environment["LUDUS_SELFCHECK"] != nil { mSelfCheck(self) }
        #endif
    }

    /// About 75 s a level for a child: ~4.5 s a tile at I → 10 s by VI: 12, then 8 from IV (55–80 s).
    override func perLevel(_ level: Int) -> Int { level <= 3 ? 12 : 8 }
    override func onBegin() { newRound() }

    private func later(_ s: Double, _ f: @escaping () -> Void) {
        let g = gen
        DispatchQueue.main.asyncAfter(deadline: .now() + s) { [weak self] in
            guard let self, self.gen == g, self.phase == .playing else { return }
            f()
        }
    }

    var gapIndex: Int? { current < puzzle.gaps.count ? puzzle.gaps[current] : nil }
    var answer: MTile? { gapIndex.map { puzzle.tiles[$0] } }

    func newRound() {
        gen += 1
        let p = mMake(self)
        let answers = Set(p.gaps.map { p.tiles[$0] }).count
        // Six tiles fit a phone — five when they carry numerals, so XLVIII stays readable.
        let room = p.tiles.contains { $0.shape == 8 } ? 5 : 6
        let k = min(room - answers, max(p.rows > 1 ? 2 : 1, rampInt(1, 4, to: 7)) + (p.gaps.count - 1))
        let decoys = mDecoys(p, k, close: chance(1, from: 2, to: 6))
        var t = Transaction(); t.disablesAnimations = true
        withTransaction(t) {
            puzzle = p
            basket = (decoys + p.gaps.map { p.tiles[$0] }.reduce(into: [MTile]()) { if !$0.contains($1) { $0.append($1) } }).diceShuffled()
            holeOpen = true; placed = [:]; current = 0; bounced = nil; glowRight = false; sparkle = false
            mouseX = -0.25
            busy = false
            roundID += 1
        }
        // Mus the mouse scampers off with his loot (the tile's in his sack — no peeking!).
        later(0.2) { [unowned self] in
            Sfx.play(.whoosh, volume: 0.5)
            withAnimation(.linear(duration: 1.3)) { mouseX = 1.25 }
        }
    }

    func place(_ tile: MTile) {
        guard phase == .playing, !busy, let gi = gapIndex, let ans = answer else { return }
        busy = true
        let right = tile == ans
        let more = current + 1 < puzzle.gaps.count
        withAnimation(.spring(response: 0.3, dampingFraction: 0.6)) { placed[gi] = tile }
        Sfx.play(.thud, volume: 0.6)
        if right {
            hit()
            if more {
                later(0.45) { [unowned self] in
                    withAnimation(.easeOut(duration: 0.25)) { current += 1 }
                    busy = false
                }
            } else {
                later(0.2) { [unowned self] in
                    withAnimation(.easeOut(duration: 0.5)) { sparkle = true }
                    Sfx.play(.sparkle)
                }
                later(1.3) { [unowned self] in newRound() }
            }
        } else {
            let last = miss(delay: 2.2)
            later(0.6) { [unowned self] in
                withAnimation(.spring(response: 0.3, dampingFraction: 0.5)) { placed[gi] = nil; bounced = tile; glowRight = true }
            }
            later(1.3) { [unowned self] in
                withAnimation(.spring(response: 0.4, dampingFraction: 0.7)) { placed[gi] = ans }
                Sfx.play(.sparkle)
            }
            if !last {
                if more {
                    later(2.4) { [unowned self] in
                        withAnimation(.easeOut(duration: 0.25)) { current += 1; glowRight = false; bounced = nil }
                        busy = false
                    }
                } else {
                    later(2.6) { [unowned self] in newRound() }
                }
            }
        }
    }

    override func botAct(correct: Bool) {
        guard !busy, let ans = answer else { return }
        if correct { place(ans) }
        else { place(basket.first { $0 != ans } ?? ans) }
    }
}

#if DEBUG
/// LUDUS_SELFCHECK=1: (1) the mirror maths matches the drawn shapes — reflect each lopsided tile's
/// outline and compare with the outline of `mH` / `mV` of it; (2) at every difficulty, hundreds of
/// rounds: every gap has exactly one fitting tile (re-run of `mCheck`), every answer is in the
/// basket, no decoy equals an answer, numerals stay short; tallies the kinds seen.
@MainActor private func mSelfCheck(_ m: MosaicModel) {
    // (1) Outlines in a −1…1 box, y down, as drawn: triangle apex up, half-square in the lower
    // left, flag with its pole on the left and pennant up top pointing right.
    let outline: [Int: [(Double, Double)]] = [
        2: [(0, -1), (1, 1), (-1, 1)],
        4: [(-1, -1), (1, 1), (-1, 1)],
        7: [(-0.7, -0.9), (-0.45, -0.9), (-0.45, 0.9), (-0.7, 0.9), (0.8, -0.45), (-0.45, 0)],
    ]
    func pose(_ t: MTile) -> Set<[Int]> {
        Set(outline[t.shape]!.map { p -> [Int] in
            var (x, y) = p
            if t.flip { x = -x }
            for _ in 0..<t.rot { (x, y) = (-y, x) }       // a quarter-turn clockwise (y down)
            return [Int((x * 100).rounded()), Int((y * 100).rounded())]
        })
    }
    var mirrorBad = 0
    for s in mTurnShapes { for r in 0..<4 { for f in (s == 7 ? [false, true] : [false]) {
        let t = MTile(shape: s, colour: 0, rot: r, flip: f)
        let reflectedX = Set(pose(t).map { [-$0[0], $0[1]] }), reflectedY = Set(pose(t).map { [$0[0], -$0[1]] })
        if pose(mH(t)) != reflectedX { mirrorBad += 1 }
        if pose(mV(t)) != reflectedY { mirrorBad += 1 }
        if mH(mH(t)) != t || mV(mV(t)) != t { mirrorBad += 1 }
    } } }
    // A flag's reflection is never just a turn of it (so mirror puzzles really test mirroring).
    var flagChiral = true
    for r in 0..<4 {
        let t = MTile(shape: 7, colour: 0, rot: r)
        for r2 in 0..<4 where pose(MTile(shape: 7, colour: 0, rot: r2)) == pose(mH(t)) { flagChiral = false }
    }
    // (2) Generated rounds.
    var lines = ["MOSAIC SELFCHECK", "mirror maths bad=\(mirrorBad) flagChiral=\(flagChiral)"]
    for lv in [1, 2, 3, 4, 5, 6, 7, 8, 9, 10] {
        m.startLevel = lv; m.level = lv
        var maxMs = 0.0
        var bad = 0, twoGap = 0, notInBasket = 0, decoyIsAnswer = 0, longNumeral = 0
        var kinds: [String: Int] = [:]
        for _ in 0..<(lv >= 8 ? 60 : 120) {
            let t0 = Date()
            let p = mMake(m)
            maxMs = max(maxMs, Date().timeIntervalSince(t0) * 1000)
            if !mCheck(p) { bad += 1 }
            if p.gaps.count == 2 { twoGap += 1 }
            let k = "\(p.rule)" + (p.tiles[0].shape == 8 ? "#" : "")
            kinds[k, default: 0] += 1
            let decoys = mDecoys(p, 4, close: LudusDice.coin())
            let answers = p.gaps.map { p.tiles[$0] }
            if decoys.contains(where: { answers.contains($0) }) { decoyIsAnswer += 1 }
            let basket = decoys + answers
            if answers.contains(where: { a in !basket.contains(a) }) { notInBasket += 1 }
            if p.tiles.contains(where: { $0.shape == 8 && mRoman($0.pips).count > 6 }) { longNumeral += 1 }
        }
        lines.append("L\(lv): maxMs=\(Int(maxMs)) bad=\(bad) twoGap=\(twoGap) decoyIsAnswer=\(decoyIsAnswer) notInBasket=\(notInBasket) longNumeral=\(longNumeral) kinds=\(kinds.sorted { $0.key < $1.key }.map { "\($0.key):\($0.value)" }.joined(separator: ","))")
    }
    m.startLevel = 1; m.level = 1
    print(lines.joined(separator: "\n"))
}
#endif

// MARK: - Tile pictures

private struct MTri: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.midX, y: r.minY))
        p.addLine(to: CGPoint(x: r.maxX, y: r.maxY))
        p.addLine(to: CGPoint(x: r.minX, y: r.maxY))
        p.closeSubpath()
        return p
    }
}

private struct MHalf: Shape {      // the lower-left half of a square
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.minY))
        p.addLine(to: CGPoint(x: r.maxX, y: r.maxY))
        p.addLine(to: CGPoint(x: r.minX, y: r.maxY))
        p.closeSubpath()
        return p
    }
}

/// A pennant on a pole: pole on the left, the flag up top pointing right (lopsided every way).
private struct MFlag: Shape {
    func path(in r: CGRect) -> Path {
        func pt(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: r.midX + x * r.width / 2, y: r.midY + y * r.height / 2) }
        var p = Path()
        p.move(to: pt(-0.7, -0.9)); p.addLine(to: pt(-0.45, -0.9)); p.addLine(to: pt(-0.45, 0.9)); p.addLine(to: pt(-0.7, 0.9))
        p.closeSubpath()
        p.move(to: pt(-0.45, -0.9)); p.addLine(to: pt(0.8, -0.45)); p.addLine(to: pt(-0.45, 0))
        p.closeSubpath()
        return p
    }
}

private struct MDiamond: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.midX, y: r.minY))
        p.addLine(to: CGPoint(x: r.maxX, y: r.midY))
        p.addLine(to: CGPoint(x: r.midX, y: r.maxY))
        p.addLine(to: CGPoint(x: r.minX, y: r.midY))
        p.closeSubpath()
        return p
    }
}

private struct MStar: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        let c = CGPoint(x: r.midX, y: r.midY + r.height * 0.04)
        for i in 0..<10 {
            let a = Double(i) * .pi / 5 - .pi / 2
            let rad = (i % 2 == 0 ? r.width / 2 : r.width * 0.21)
            let pt = CGPoint(x: c.x + CGFloat(cos(a)) * rad, y: c.y + CGFloat(sin(a)) * rad)
            if i == 0 { p.move(to: pt) } else { p.addLine(to: pt) }
        }
        p.closeSubpath()
        return p
    }
}

/// A tile in words, for VoiceOver ("red triangle, pointing right").
private func mSpoken(_ t: MTile) -> String {
    let c = mColourWords[t.colour]
    switch t.shape {
    case 6: return "\(t.pips) \(c) dot\(t.pips == 1 ? "" : "s")"
    case 8: return "numeral \(mRoman(t.pips)), \(t.pips)"
    default:
        let name = ["circle", "square", "triangle", "diamond", "half square", "star", "", "flag"][t.shape]
        let turn = [2, 4, 7].contains(t.shape) ? ", turned \(t.rot) quarter\(t.rot == 1 ? "" : "s")" + (t.flip ? ", mirrored" : "") : ""
        return "\(c) \(name)\(turn)"
    }
}

private struct MTileView: View {
    let tile: MTile
    let s: CGFloat
    var hint = false                 // numerals: small digits underneath
    var body: some View {
        let col = Color(hex: mColours[tile.colour])
        let ink = LinearGradient(colors: [luShade(mColours[tile.colour], 30), col], startPoint: .top, endPoint: .bottom)
        let pat = mPatterns[tile.colour]
        let pink = pat.ink
        let u = max(4, s * 0.12)
        ZStack {
            RoundedRectangle(cornerRadius: s * 0.1).fill(Color(hex: 0xf3e6c8))
            RoundedRectangle(cornerRadius: s * 0.1).stroke(Color(hex: 0xd8c49a), lineWidth: 1)
            switch tile.shape {
            case 0: Circle().fill(ink, pattern: pat, ink: pink, unit: u).padding(s * 0.16)
            case 1: RoundedRectangle(cornerRadius: s * 0.06).fill(ink, pattern: pat, ink: pink, unit: u).padding(s * 0.2)
            case 2: MTri().fill(ink, pattern: pat, ink: pink, unit: u).padding(s * 0.16).rotationEffect(.degrees(Double(tile.rot) * 90))
            case 3: MDiamond().fill(ink, pattern: pat, ink: pink, unit: u).padding(s * 0.12)
            case 4: MHalf().fill(ink, pattern: pat, ink: pink, unit: u).padding(s * 0.08).rotationEffect(.degrees(Double(tile.rot) * 90))
            case 5: MStar().fill(ink, pattern: pat, ink: pink, unit: u).padding(s * 0.1)
            case 6: MPips(n: tile.pips, colour: col).padding(s * 0.12)
            case 7: MFlag().fill(ink, pattern: pat, ink: pink, unit: u).padding(s * 0.12)
                    .scaleEffect(x: tile.flip ? -1 : 1, y: 1)
                    .rotationEffect(.degrees(Double(tile.rot) * 90))
            default:
                VStack(spacing: 0) {
                    Text(mRoman(tile.pips))
                        .font(luSerif(s * 0.42, .black)).foregroundStyle(col)
                        .lineLimit(1).minimumScaleFactor(0.35)
                        .padding(.horizontal, s * 0.06)
                    if hint {
                        Text("\(tile.pips)").font(luFont(s * 0.18, .heavy)).foregroundStyle(Color(hex: 0x8a7350))
                    }
                }
            }
        }
        .frame(width: s, height: s)
    }
}

/// Dots laid out like a die face.
private struct MPips: View {
    let n: Int
    let colour: Color
    var body: some View {
        GeometryReader { g in
            let s = g.size.width
            let spots: [[(CGFloat, CGFloat)]] = [
                [], [(0.5, 0.5)], [(0.25, 0.25), (0.75, 0.75)], [(0.22, 0.22), (0.5, 0.5), (0.78, 0.78)],
                [(0.25, 0.25), (0.75, 0.25), (0.25, 0.75), (0.75, 0.75)],
                [(0.22, 0.22), (0.78, 0.22), (0.5, 0.5), (0.22, 0.78), (0.78, 0.78)],
                [(0.27, 0.2), (0.73, 0.2), (0.27, 0.5), (0.73, 0.5), (0.27, 0.8), (0.73, 0.8)],
            ]
            ForEach(Array(spots[max(0, min(6, n))].enumerated()), id: \.offset) { _, p in
                Circle().fill(colour).frame(width: s * 0.24).position(x: s * p.0, y: s * p.1)
            }
        }
        .aspectRatio(1, contentMode: .fit)
    }
}

/// Mus the mouse, drawn: grey body, big pink ears, a long tail — carrying the stolen tile.
private struct MMouse: View {
    let s: CGFloat
    var body: some View {
        ZStack {
            Path { p in
                p.move(to: CGPoint(x: s * 0.15, y: s * 0.62))
                p.addCurve(to: CGPoint(x: -s * 0.2, y: s * 0.4), control1: CGPoint(x: 0, y: s * 0.8), control2: CGPoint(x: -s * 0.1, y: s * 0.3))
            }
            .stroke(Color(hex: 0xd99aa0), style: StrokeStyle(lineWidth: s * 0.04, lineCap: .round))
            Ellipse().fill(Color(hex: 0x9a929e)).frame(width: s * 0.62, height: s * 0.42).position(x: s * 0.42, y: s * 0.6)
            Circle().fill(Color(hex: 0x9a929e)).frame(width: s * 0.34).position(x: s * 0.76, y: s * 0.48)
            Circle().fill(Color(hex: 0xb0a8b4)).frame(width: s * 0.22).position(x: s * 0.68, y: s * 0.26)
            Circle().fill(Color(hex: 0xf3a8b0)).frame(width: s * 0.13).position(x: s * 0.68, y: s * 0.26)
            Circle().fill(Color(hex: 0x2a1a20)).frame(width: s * 0.06).position(x: s * 0.82, y: s * 0.44)
            Circle().fill(Color(hex: 0xf08a9a)).frame(width: s * 0.07).position(x: s * 0.94, y: s * 0.52)
            Capsule().fill(Color(hex: 0x7a727e)).frame(width: s * 0.08, height: s * 0.14).position(x: s * 0.3, y: s * 0.82)
            Capsule().fill(Color(hex: 0x7a727e)).frame(width: s * 0.08, height: s * 0.14).position(x: s * 0.55, y: s * 0.82)
        }
        .frame(width: s, height: s)
    }
}

// MARK: - Scene

/// A villa floor of small tesserae around the Emperor's mosaic.
private struct MBackdrop: View {
    var body: some View {
        Canvas { ctx, size in
            ctx.fill(Path(CGRect(origin: .zero, size: size)), with: .color(Color(hex: 0x6a4630)))
            let t: CGFloat = 13
            let tones: [UInt] = [0xb07850, 0xa36d47, 0xbd865a, 0x9a6440, 0xc49166]
            var y: CGFloat = 0, row = 0
            while y < size.height {
                var x: CGFloat = row % 2 == 0 ? 0 : -t / 2, col = 0
                while x < size.width {
                    let h = tones[(row * 7 + col * 13 + (row * col) % 5) % tones.count]
                    ctx.fill(Path(roundedRect: CGRect(x: x + 1, y: y + 1, width: t - 2, height: t - 2), cornerRadius: 2),
                             with: .color(Color(hex: h)))
                    x += t; col += 1
                }
                y += t; row += 1
            }
            // A soft vignette
            ctx.fill(Path(CGRect(origin: .zero, size: size)),
                     with: .radialGradient(Gradient(colors: [.clear, .black.opacity(0.45)]),
                                           center: CGPoint(x: size.width / 2, y: size.height * 0.45),
                                           startRadius: size.width * 0.3, endRadius: size.height * 0.75))
        }
    }
}

// MARK: - View

struct MosaicMenderView: View {
    let onClose: () -> Void
    @StateObject private var model = MosaicModel()
    @State private var drag: (MTile, CGSize)?

    var body: some View {
        ArcadeShell(model: model,
                    spec: GameID.mosaicMender.spec ?? GameSpec(title: "Mosaic Mender", mechanic: "", premise: "", game: .mosaicMender),
                    accent: Lu.tangerine, onClose: onClose,
                    backdrop: { MBackdrop() }) {
            VStack(spacing: 10) {
                HUDSpace(58)
                emperor
                GeometryReader { geo in mosaic(geo.size) }
                basket
            }
            .padding(.horizontal, 12).padding(.bottom, 10)
        }
    }

    /// Emperor Pompous watches over his floor and has opinions.
    private var emperor: some View {
        let mood: MEmperor.Mood = model.sparkle ? .pleased : (model.glowRight ? .cross : .neutral)
        let line: String
        switch mood {
        case .pleased: line = ["Splendid!", "Magnificent!", "Bravo, little tiler!", "Perfect fit!"][model.roundID % 4]
        case .cross: line = "Bah! THIS one fits!"
        case .neutral:
            let p = model.puzzle
            if !model.holeOpen { line = "Ah, my beautiful floor…" }
            else if p.gaps.count > 1 { line = model.current == 0 ? "Mus took TWO tiles! The glowing one first." : "One more! Which fits?" }
            else if p.rule == .quad { line = "Mirrored both ways! Which fits?" }
            else if p.rule == .mirror { line = "A mirror! Reflect it — which fits?" }
            else { line = "Mus took a tile! Which fits?" }
        }
        return HStack(spacing: 6) {
            MEmperor(s: 118, mood: mood)
            Text(line)
                .font(luSerif(21, .black)).foregroundStyle(Color(hex: Lu.inkDark))
                .multilineTextAlignment(.leading).lineLimit(2).minimumScaleFactor(0.7)
                .padding(.horizontal, 14).padding(.vertical, 10)
                .frame(maxWidth: .infinity, minHeight: 64, alignment: .leading)
                // A fresh line swaps in whole: animating the text itself cross-faded two
                // different-length lines on top of each other.
                .id(line)
                .transition(.identity)
                .background(MBubble().fill(Color(hex: 0xfbf3e0)).shadow(color: .black.opacity(0.35), radius: 4, y: 2))
        }
    }

    private func mosaic(_ size: CGSize) -> some View {
        let p = model.puzzle
        let gap: CGFloat = 4
        let frameW: CGFloat = 14
        let s = min(96, (size.width - frameW * 2 - gap * CGFloat(p.cols - 1)) / CGFloat(p.cols),
                    (size.height - frameW * 2 - 40 - gap * CGFloat(p.rows - 1)) / CGFloat(p.rows))
        let w = s * CGFloat(p.cols) + gap * CGFloat(p.cols - 1)
        let h = s * CGFloat(p.rows) + gap * CGFloat(p.rows - 1)
        return ZStack(alignment: .topLeading) {
            ForEach(0..<p.tiles.count, id: \.self) { i in
                let x = CGFloat(i % p.cols) * (s + gap) + s / 2, y = CGFloat(i / p.cols) * (s + gap) + s / 2
                Group {
                    if p.gaps.contains(i) && model.holeOpen {
                        // With two gaps, the one being filled glows; the other waits, dimmer.
                        let now = model.gapIndex == i && p.gaps.count > 1
                        ZStack {
                            RoundedRectangle(cornerRadius: s * 0.1).fill(Color(hex: 0x2a1a12))
                            RoundedRectangle(cornerRadius: s * 0.1)
                                .stroke(Color(hex: Lu.gold).opacity(model.gapIndex == i || p.gaps.count == 1 ? 0.95 : 0.4),
                                        style: StrokeStyle(lineWidth: now ? 4 : 2.5, dash: now ? [] : [6, 4]))
                                .shadow(color: Color(hex: Lu.gold).opacity(now ? 0.9 : 0), radius: 6)
                            if let t = model.placed[i] {
                                MTileView(tile: t, s: s, hint: p.hint)
                                    .transition(.scale(scale: 1.5).combined(with: .opacity))
                            } else {
                                Text("?").font(luFont(s * 0.45)).foregroundStyle(Color(hex: Lu.gold).opacity(model.gapIndex == i ? 0.85 : 0.4))
                            }
                        }
                        .frame(width: s, height: s)
                    } else {
                        MTileView(tile: p.tiles[i], s: s, hint: p.hint)
                    }
                }
                .scaleEffect(model.sparkle ? 1.06 : 1)
                .animation(.spring(response: 0.3, dampingFraction: 0.4).delay(Double(i) * 0.02), value: model.sparkle)
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(p.gaps.contains(i) && model.holeOpen
                                    ? (model.placed[i].map { "Gap, filled with " + mSpoken($0) } ?? "Missing tile")
                                    : mSpoken(p.tiles[i]))
                .position(x: x, y: y)
            }
            if p.mirror {
                Rectangle().fill(Color(hex: Lu.gold).opacity(0.85)).frame(width: 2, height: h + 10)
                    .position(x: w / 2, y: h / 2)
            }
            if p.rule == .quad {
                Rectangle().fill(Color(hex: Lu.gold).opacity(0.85)).frame(width: w + 10, height: 2)
                    .position(x: w / 2, y: h / 2)
            }
            if model.sparkle, let lg = p.gaps.last {
                Text("✨").font(.system(size: s * 0.8))
                    .position(x: CGFloat(lg % p.cols) * (s + gap) + s / 2, y: CGFloat(lg / p.cols) * (s + gap))
                    .transition(.scale.combined(with: .opacity))
            }
            // Mus the mouse, running along the bottom edge with the tile.
            MMouse(s: min(70, s * 0.9))
                .overlay(alignment: .top) {
                    // His loot sack
                    ZStack {
                        Circle().fill(Color(hex: 0xa0703a)).frame(width: 22, height: 22)
                        Capsule().fill(Color(hex: 0x6a4a22)).frame(width: 12, height: 4).offset(y: -10)
                    }
                    .offset(x: -4, y: 4)
                }
                .position(x: -20 + (w + 40) * model.mouseX, y: h + frameW + 6)
                .opacity(model.mouseX > -0.2 && model.mouseX < 1.2 ? 1 : 0)
        }
        .frame(width: w, height: h)
        .padding(frameW)
        .background(MFrame())
        .id(model.roundID)
        .transition(.opacity)
        .frame(width: size.width, height: size.height)
    }

    private var basket: some View {
        HStack(spacing: model.basket.count > 4 ? 7 : 12) {   // five tiles at 12 overran a 402-pt phone
            ForEach(Array(model.basket.enumerated()), id: \.offset) { _, t in
                let isDragging = drag?.0 == t
                let isAnswer = model.answer == t
                let inGap = model.gapIndex.flatMap { model.placed[$0] } == t
                MTileView(tile: t, s: model.basket.count > 5 ? 50 : (model.basket.count > 4 ? 60 : 70), hint: model.puzzle.hint)
                    .shadow(color: model.glowRight && isAnswer ? Color(hex: Lu.gold) : .black.opacity(0.35),
                            radius: model.glowRight && isAnswer ? 12 : 3, y: 2)
                    .scaleEffect(isDragging ? 1.15 : 1)
                    .offset(isDragging ? drag!.1 : .zero)
                    .opacity(inGap ? 0.25 : 1)
                    // ✓ on the right tile when it's shown after a miss, ✗ on a tile that bounced out.
                    .answerMark(model.glowRight && isAnswer ? .right : (model.bounced == t ? .wrong : nil), size: 24, inset: 6)
                    .rotationEffect(.degrees(model.bounced == t ? 10 : 0))
                    .zIndex(isDragging ? 2 : 1)
                    .gesture(DragGesture(minimumDistance: 0)
                        .onChanged { v in drag = (t, v.translation) }
                        .onEnded { v in
                            let moved = hypot(v.translation.width, v.translation.height)
                            // A tap, or a toss up toward the mosaic, places it.
                            if moved < 12 || v.translation.height < -50 { model.place(t) }
                            withAnimation(.spring(response: 0.3, dampingFraction: 0.7)) { drag = nil }
                        })
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel(mSpoken(t))
                    .accessibilityHint("Puts this tile in the gap")
                    .accessibilityAddTraits(.isButton)
                    .accessibilityAction { model.place(t) }
            }
        }
        .padding(.horizontal, 16).padding(.vertical, 14)
        .frame(maxWidth: .infinity)
        .background(
            RoundedRectangle(cornerRadius: 22)
                .fill(LinearGradient(colors: [Color(hex: 0xc99a5a), Color(hex: 0x8a5e30)], startPoint: .top, endPoint: .bottom))
                .overlay(
                    VStack(spacing: 7) { ForEach(0..<6, id: \.self) { _ in Rectangle().fill(.black.opacity(0.1)).frame(height: 2) } }
                        .clipShape(RoundedRectangle(cornerRadius: 22))
                )
                .overlay(RoundedRectangle(cornerRadius: 22).stroke(Color(hex: 0x5e3a1e), lineWidth: 3))
        )
        .overlay(alignment: .top) {
            Text("BASKET").font(luFont(12, .heavy)).tracking(2).foregroundStyle(Color(hex: 0xfff4dc))
                .padding(.horizontal, 8).padding(.vertical, 2)
                .background(Capsule().fill(Color(hex: 0x5e3a1e))).offset(y: -9)
        }
    }
}

/// Emperor Pompous: a round face under a laurel wreath, a toga with a purple stripe.
private struct MEmperor: View {
    enum Mood { case neutral, pleased, cross }
    let s: CGFloat
    let mood: Mood
    var body: some View {
        ZStack {
            // Toga
            RoundedRectangle(cornerRadius: s * 0.2).fill(Color(hex: 0xf4efe4))
                .frame(width: s * 0.78, height: s * 0.4).position(x: s * 0.5, y: s * 0.9)
            Capsule().fill(Color(hex: 0x7a2a6a)).frame(width: s * 0.1, height: s * 0.5)
                .rotationEffect(.degrees(-35)).position(x: s * 0.42, y: s * 0.86)
            // Head
            Ellipse().fill(Color(hex: 0xf1c79a)).frame(width: s * 0.56, height: s * 0.6).position(x: s * 0.5, y: s * 0.46)
            Circle().fill(Color(hex: 0xf1c79a)).frame(width: s * 0.12).position(x: s * 0.22, y: s * 0.5)
            Circle().fill(Color(hex: 0xf1c79a)).frame(width: s * 0.12).position(x: s * 0.78, y: s * 0.5)
            // Hair + wreath
            Capsule().fill(Color(hex: 0x6a4a2a)).frame(width: s * 0.5, height: s * 0.14).position(x: s * 0.5, y: s * 0.22)
            HStack(spacing: -s * 0.06) {
                Image(systemName: "laurel.leading"); Image(systemName: "laurel.trailing")
            }
            .font(.system(size: s * 0.3, weight: .bold)).foregroundStyle(Color(hex: 0x4e8a3a))
            .rotationEffect(.degrees(180)).position(x: s * 0.5, y: s * 0.2)
            // Brows
            Capsule().fill(Color(hex: 0x5a3a20)).frame(width: s * 0.12, height: s * 0.03)
                .rotationEffect(.degrees(mood == .cross ? 20 : -8)).position(x: s * 0.39, y: s * 0.37)
            Capsule().fill(Color(hex: 0x5a3a20)).frame(width: s * 0.12, height: s * 0.03)
                .rotationEffect(.degrees(mood == .cross ? -20 : 8)).position(x: s * 0.61, y: s * 0.37)
            // Eyes
            ForEach([0.4, 0.6], id: \.self) { x in
                Group {
                    if mood == .pleased {
                        MSmile().stroke(Color(hex: 0x2a1a10), style: StrokeStyle(lineWidth: s * 0.025, lineCap: .round))
                            .frame(width: s * 0.08, height: s * 0.04).rotationEffect(.degrees(180))
                    } else {
                        Circle().fill(Color(hex: 0x2a1a10)).frame(width: s * 0.06)
                    }
                }
                .position(x: s * x, y: s * 0.44)
            }
            // Nose (a proper Roman one) + cheeks
            Capsule().fill(Color(hex: 0xe0a87a)).frame(width: s * 0.07, height: s * 0.14).position(x: s * 0.5, y: s * 0.52)
            Circle().fill(Color(hex: 0xf08a6a).opacity(0.45)).frame(width: s * 0.08).position(x: s * 0.33, y: s * 0.56)
            Circle().fill(Color(hex: 0xf08a6a).opacity(0.45)).frame(width: s * 0.08).position(x: s * 0.67, y: s * 0.56)
            // Mouth
            MSmile().stroke(Color(hex: 0x7a2a1a), style: StrokeStyle(lineWidth: s * 0.03, lineCap: .round))
                .frame(width: s * (mood == .pleased ? 0.2 : 0.12), height: s * 0.06)
                .rotationEffect(.degrees(mood == .cross ? 180 : 0))
                .position(x: s * 0.5, y: s * 0.64)
        }
        .frame(width: s, height: s)
        .animation(.spring(response: 0.3, dampingFraction: 0.6), value: mood)
    }
}

private struct MSmile: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.minY))
        p.addQuadCurve(to: CGPoint(x: r.maxX, y: r.minY), control: CGPoint(x: r.midX, y: r.maxY * 2 - r.minY))
        return p
    }
}

/// A speech bubble with its tail on the left.
private struct MBubble: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path(roundedRect: r, cornerRadius: 16)
        p.move(to: CGPoint(x: r.minX + 2, y: r.midY - 8))
        p.addLine(to: CGPoint(x: r.minX - 12, y: r.midY + 4))
        p.addLine(to: CGPoint(x: r.minX + 2, y: r.midY + 8))
        p.closeSubpath()
        return p
    }
}

/// The mosaic's dark border with a gold meander band.
private struct MFrame: View {
    var body: some View {
        RoundedRectangle(cornerRadius: 10)
            .fill(Color(hex: 0x2a1f24))
            .overlay(RoundedRectangle(cornerRadius: 7).stroke(Color(hex: 0xe0b860), style: StrokeStyle(lineWidth: 3, dash: [8, 4, 2, 4])).padding(4))
            .shadow(color: .black.opacity(0.5), radius: 10, y: 6)
    }
}
