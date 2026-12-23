import SwiftUI

// MARK: - Chariot Code  (Brain Benders · coding)
//
// Program the chariot BEFORE it runs: tap arrows to lay down a route on the scroll, then GO. The
// horse trots the plan one square at a time — into a hay bale and it's "Neigh-ver mind!", onto the
// 🏁 with every 🍎 eaten and the crowd cheers.
//
// Debugging is the lesson, so a failed run is NOT the end of the puzzle: the chariot rolls home,
// the plan stays on the scroll with the step that went wrong marked in red and the route it took
// drawn on the sand, and the child gets ONE FREE FIX (no heart lost). Only a second failed run —
// or tapping "Show me" — costs the heart and puts a working program on the scroll and drives it,
// so the answer is always shown in the end.
//
// Difficulty is continuous (`d`):
//   • the arena grows from 3 × 3 to 6 × 7, and the shortest route from 2 moves to ~13;
//   • obstacles thicken; apples to collect fade in from d≈3 (order matters — a real plan);
//   • the planned-route preview line fades out (d 2.5 → 5) so the plan lives in your head;
//   • REPEAT steps (tap a step for ×2, ×3) fade in from d≈3.5, with a coach mark (a pointing
//     hand on a step worth repeating) until the child has used a repeat twice; every step has a
//     ✕ to delete it wherever it sits; the scroll gets fewer spare slots, so by d≈8 a route only
//     fits if you spot the loops;
//   • from d≈8 a PROCEDURE: a second little scroll "P" holds a reusable mini-program (up to 3
//     steps) and the main plan calls it with the P key (P ×2, P ×3 too). These boards are
//     staircases and zigzags built from a repeated motif, with apples on the corners and the
//     main scroll too short for the route without P — the solver proves a P plan fits and that
//     no plan without P does.

// MARK: Grid + solver

private enum CCDir: Int, CaseIterable {
    case up, right, down, left
    var dr: Int { [-1, 0, 1, 0][rawValue] }
    var dc: Int { [0, 1, 0, -1][rawValue] }
    var arrow: String { ["arrow.up", "arrow.right", "arrow.down", "arrow.left"][rawValue] }
}

private struct CCPos: Hashable { var r: Int, c: Int }

private enum CCThing: Equatable {
    case empty, hay, jar, lion, apple
    var blocks: Bool { self == .hay || self == .jar || self == .lion }
}

private struct CCCmd: Identifiable, Equatable {
    var id = UUID()
    var dir: CCDir
    var times = 1
    var proc = false             // a call of the procedure P (`dir` unused)
    static func p(_ times: Int = 1) -> CCCmd { CCCmd(dir: .up, times: times, proc: true) }
    /// Same instruction (ignoring identity).
    func same(_ o: CCCmd) -> Bool { proc == o.proc && times == o.times && (proc || dir == o.dir) }
}

private struct CCPuzzle {
    var rows: Int, cols: Int
    var cells: [[CCThing]]
    var start: CCPos, goal: CCPos
    var apples: [CCPos]
    var loops: Bool
    var slots: Int
    var preview: Bool
    var answer: [CCCmd]          // the shown / bot solution (fits `slots`)
    var moves: Int               // the shortest route length
    var procSlots = 0            // > 0: this board has a P scroll with that many slots
    var answerProc: [CCCmd] = [] // P's body in the answer

    func inside(_ p: CCPos) -> Bool { p.r >= 0 && p.r < rows && p.c >= 0 && p.c < cols }
    func free(_ p: CCPos) -> Bool { inside(p) && !cells[p.r][p.c].blocks }
}

/// Fewest commands (or fewest moves) from start to goal, eating every apple, as a 0-1 BFS over
/// (square, apples eaten, last direction, run length). `maxRun` 1 = no repeats (each step its own
/// command); 3 = a command may repeat ×2 or ×3. Returns the program.
private func ccSolve(_ p: CCPuzzle, maxRun: Int, fewestMoves: Bool) -> [CCCmd]? {
    struct S: Hashable { var pos: CCPos, mask: Int, dir: Int, run: Int }
    let all = (1 << p.apples.count) - 1
    func eat(_ pos: CCPos, _ m: Int) -> Int {
        if let i = p.apples.firstIndex(of: pos) { return m | (1 << i) }
        return m
    }
    let s0 = S(pos: p.start, mask: eat(p.start, 0), dir: -1, run: 0)
    var dist: [S: Int] = [s0: 0]
    var prev: [S: S] = [:]
    var dq: [S] = [s0]
    var head = 0
    // A deque emulated with a front-insert array is fine at this size (≤ 42 × 8 × 5 × 4 states).
    var front: [S] = []
    func pop() -> S? {
        if let f = front.popLast() { return f }
        if head < dq.count { head += 1; return dq[head - 1] }
        return nil
    }
    var end: S?
    while let s = pop() {
        let ds = dist[s]!
        if s.pos == p.goal && s.mask == all { end = s; break }
        for d in CCDir.allCases {
            let np = CCPos(r: s.pos.r + d.dr, c: s.pos.c + d.dc)
            guard p.free(np) else { continue }
            let same = d.rawValue == s.dir && s.run < maxRun
            let cost = fewestMoves ? 1 : (same ? 0 : 1)
            let ns = S(pos: np, mask: eat(np, s.mask), dir: d.rawValue, run: same ? s.run + 1 : 1)
            let nd = ds + cost
            if dist[ns] == nil || nd < dist[ns]! {
                dist[ns] = nd; prev[ns] = s
                if cost == 0 { front.append(ns) } else { dq.append(ns) }
            }
        }
    }
    guard var cur = end else { return nil }
    var dirs: [CCDir] = []
    while let pr = prev[cur] { dirs.append(CCDir(rawValue: cur.dir)!); cur = pr }
    dirs.reverse()
    var out: [CCCmd] = []
    for d in dirs {
        if let last = out.last, last.dir == d, last.times < maxRun { out[out.count - 1].times += 1 }
        else { out.append(CCCmd(dir: d)) }
    }
    return out
}

/// What a program does: the squares visited, whether it crashed (and where), apples eaten.
private struct CCTrace {
    var path: [CCPos]          // start + every square reached
    var crash: CCPos?          // the blocked / off-board square it tried to enter
    var stepOfCmd: [Int]       // for each step, which main command it belongs to
    var stepOfProc: [Int?]     // for each step, which P command (when inside a P call)
    var won: Bool
}

/// The single moves a program makes, each tagged with its main command and P command.
private func ccSteps(_ prog: [CCCmd], _ proc: [CCCmd]) -> [(CCDir, Int, Int?)] {
    var out: [(CCDir, Int, Int?)] = []
    for (ci, c) in prog.enumerated() {
        for _ in 0..<c.times {
            if c.proc {
                for (pi, q) in proc.enumerated() where !q.proc {
                    for _ in 0..<q.times { out.append((q.dir, ci, pi)) }
                }
            } else {
                out.append((c.dir, ci, nil))
            }
        }
    }
    return out
}

private func ccRun(_ p: CCPuzzle, _ prog: [CCCmd], proc: [CCCmd] = []) -> CCTrace {
    var pos = p.start
    var path = [pos]
    var eaten = Set<CCPos>()
    if p.apples.contains(pos) { eaten.insert(pos) }
    var owner: [Int] = [], powner: [Int?] = []
    for (d, ci, pi) in ccSteps(prog, proc) {
        let np = CCPos(r: pos.r + d.dr, c: pos.c + d.dc)
        guard p.free(np) else {
            return CCTrace(path: path, crash: np, stepOfCmd: owner + [ci], stepOfProc: powner + [pi], won: false)
        }
        pos = np; path.append(pos); owner.append(ci); powner.append(pi)
        if p.apples.contains(pos) { eaten.insert(pos) }
        if pos == p.goal && eaten.count == p.apples.count {
            return CCTrace(path: path, crash: nil, stepOfCmd: owner, stepOfProc: powner, won: true)
        }
    }
    return CCTrace(path: path, crash: nil, stepOfCmd: owner, stepOfProc: powner, won: false)
}

/// Shortest main program (≤ `maxMain` commands, each a direction ×1–3 or P ×1–3) that wins with
/// the given P body; breadth-first over (square, apples) after each whole command.
private func ccSolveMain(_ p: CCPuzzle, proc: [CCCmd], maxMain: Int) -> [CCCmd]? {
    struct S: Hashable { var pos: CCPos, mask: Int }
    let all = (1 << p.apples.count) - 1
    var cmds: [CCCmd] = []
    for d in CCDir.allCases { for t in 1...3 { cmds.append(CCCmd(dir: d, times: t)) } }
    if !proc.isEmpty { for t in 1...3 { cmds.append(.p(t)) } }
    // Each command's moves, precomputed.
    let moves = cmds.map { c in ccSteps([c], proc).map { $0.0 } }
    var frontier: [(S, [CCCmd])] = []
    let m0 = p.apples.firstIndex(of: p.start).map { 1 << $0 } ?? 0
    frontier.append((S(pos: p.start, mask: m0), []))
    var seen: Set<S> = [S(pos: p.start, mask: m0)]
    for _ in 0..<maxMain {
        var next: [(S, [CCCmd])] = []
        for (s, prog) in frontier {
            for (k, mv) in moves.enumerated() {
                var pos = s.pos, mask = s.mask, ok = true, won = false
                for d in mv {
                    let np = CCPos(r: pos.r + d.dr, c: pos.c + d.dc)
                    guard p.free(np) else { ok = false; break }
                    pos = np
                    if let i = p.apples.firstIndex(of: pos) { mask |= 1 << i }
                    if pos == p.goal && mask == all { won = true; break }
                }
                guard ok else { continue }
                if won { return prog + [cmds[k]] }
                let ns = S(pos: pos, mask: mask)
                if seen.insert(ns).inserted { next.append((ns, prog + [cmds[k]])) }
            }
        }
        frontier = next
    }
    return nil
}

// MARK: - Model

@MainActor
private final class ChariotModel: ArcadeModel {
    @Published var puzzle: CCPuzzle
    @Published var program: [CCCmd] = []
    @Published var procProgram: [CCCmd] = []
    @Published var editingProc = false      // the arrow keys write into P
    @Published var pos = CCPos(r: 0, c: 0)
    @Published var eaten: Set<CCPos> = []
    @Published var facingLeft = false
    @Published var running = false
    @Published var activeCmd: Int?
    @Published var activeProc: Int?
    @Published var crashAt: CCPos?
    @Published var showing = false        // playing the right answer after a miss
    @Published var cheer = false
    @Published var hintDir: CCDir?
    @Published var puzzleID = 0
    @Published var bubble: String?
    @Published var triedOnce = false      // the free fix has been used up on this puzzle
    @Published var failTrace: CCTrace?    // the last failed run's route, shown until the plan changes
    @Published var wrongCmd: Int?         // the main step where it went wrong (red)
    @Published var wrongProc: Int?        // …or the P step
    @Published var repeatUses = LudusStore.defaults.integer(forKey: "ludus_cc_repeat_uses")

    private var gen = 0

    init() {
        puzzle = CCPuzzle(rows: 3, cols: 3, cells: Array(repeating: Array(repeating: .empty, count: 3), count: 3),
                          start: CCPos(r: 1, c: 0), goal: CCPos(r: 1, c: 2), apples: [], loops: false,
                          slots: 4, preview: true, answer: [CCCmd(dir: .right, times: 1), CCCmd(dir: .right, times: 1)], moves: 2)
        super.init(key: GameID.chariotCode.rawValue)
        #if DEBUG
        if ProcessInfo.processInfo.environment["LUDUS_SELFCHECK"] != nil && !Self.checking {
            Self.checking = true
            LudusDice.quietly { ccSelfCheck() }
        }
        #endif
    }
    #if DEBUG
    static var checking = false
    #endif

    /// About 75 s a level for a child: ~9 s a route at I → 42 s by VI: 4, then 3 from IV, 2 from VI (35–125 s).
    override func perLevel(_ level: Int) -> Int { level <= 3 ? 4 : (level <= 5 ? 3 : 2) }
    override func onBegin() { newPuzzle() }

    private func later(_ s: Double, _ f: @escaping () -> Void) {
        let g = gen
        DispatchQueue.main.asyncAfter(deadline: .now() + s) { [weak self] in
            guard let self, self.gen == g, self.phase == .playing else { return }
            f()
        }
    }

    // MARK: Puzzle generation

    fileprivate func make() -> CCPuzzle {
        #if DEBUG
        let forceProc = ProcessInfo.processInfo.environment["LUDUS_CC_PROC"] != nil
        #else
        let forceProc = false
        #endif
        if forceProc || chance(0.6, from: 8, to: 9.5), let pz = makeProc() { return pz }
        let cols = rampInt(3, 6, to: 8)
        let rows = rampInt(3, 7, to: 9)
        let want = rampInt(2, 13, to: 9)
        let density = ramp(0, 0.28, from: 1.5, to: 7.5)
        let appleN = Int((ramp(0, 2.6, from: 2.6, to: 9) + LudusDice.unit() * 0.8).rounded(.down))
        let loopsOn = d >= 3.5 && (chance(1, from: 3.5, to: 5) || want > 8)
        let spare = rampInt(3, 0, from: 1, to: 8)
        let preview = !chance(1, from: 2.5, to: 5)
        var best: (CCPuzzle, Int)?
        for attempt in 0..<400 {
            var cells = Array(repeating: Array(repeating: CCThing.empty, count: cols), count: rows)
            let all = (0..<rows).flatMap { r in (0..<cols).map { CCPos(r: r, c: $0) } }.diceShuffled()
            let start = all[0], goal = all[1]
            if abs(start.r - goal.r) + abs(start.c - goal.c) < min(want, 2) { continue }
            let kinds: [CCThing] = [.hay, .hay, .jar, .lion]
            let nObs = Int(Double(rows * cols) * density)
            for p in all.dropFirst(2).prefix(nObs) { cells[p.r][p.c] = kinds.dicePick()! }
            let apples = Array(all.dropFirst(2 + nObs).prefix(appleN))
            for a in apples { cells[a.r][a.c] = .apple }
            var pz = CCPuzzle(rows: rows, cols: cols, cells: cells, start: start, goal: goal, apples: apples,
                              loops: loopsOn, slots: 0, preview: preview, answer: [], moves: 0)
            guard let short = ccSolve(pz, maxRun: 1, fewestMoves: true) else { continue }
            let moves = short.count
            if !loopsOn && moves > 8 { continue }
            let answer = loopsOn ? (ccSolve(pz, maxRun: 3, fewestMoves: false) ?? short) : short
            pz.moves = moves
            pz.answer = answer
            pz.slots = min(8, answer.count + spare)
            if answer.count > 8 { continue }
            let off = abs(moves - want)
            if off <= (attempt < 250 ? 1 : 3) { return pz }
            if best == nil || off < best!.1 { best = (pz, off) }
        }
        return best?.0 ?? puzzle
    }

    /// A procedure board: a staircase / zigzag made of one motif repeated 3–4 times, the corners
    /// holding apples so the route must follow it, hay elsewhere. Accepted only if a plan with P
    /// fits the short main scroll and NO plan without P does (repeats allowed).
    private func makeProc() -> CCPuzzle? {
        let rows = 7, cols = 6
        let motifs: [[CCDir]] = [
            [.right, .up], [.right, .down], [.left, .up], [.left, .down],
            [.up, .right], [.down, .right], [.up, .left], [.down, .left],
            [.right, .right, .up], [.right, .right, .down], [.left, .left, .up], [.left, .left, .down],
            [.up, .up, .right], [.down, .down, .right], [.up, .up, .left], [.down, .down, .left],
            [.right, .up, .up], [.right, .down, .down], [.left, .up, .up], [.left, .down, .down],
            [.right, .down, .right, .up], [.down, .right, .up, .right],
        ]
        for _ in 0..<300 {
            let motif = motifs.dicePick()!
            let reps = LudusDice.int(3...4)
            let route = Array(Array(repeating: motif, count: reps).joined())
            if route.count < 7 || route.count > 13 { continue }
            let start = CCPos(r: LudusDice.below(rows), c: LudusDice.below(cols))
            var path = [start], ok = true
            for d in route {
                let n = CCPos(r: path.last!.r + d.dr, c: path.last!.c + d.dc)
                if n.r < 0 || n.r >= rows || n.c < 0 || n.c >= cols || path.contains(n) { ok = false; break }
                path.append(n)
            }
            guard ok else { continue }
            var cells = Array(repeating: Array(repeating: CCThing.empty, count: cols), count: rows)
            let onPath = Set(path)
            let kinds: [CCThing] = [.hay, .hay, .jar, .lion]
            for r in 0..<rows { for c in 0..<cols where !onPath.contains(CCPos(r: r, c: c)) {
                if LudusDice.unit() < 0.42 { cells[r][c] = kinds.dicePick()! }
            } }
            // Apples on corners of the motif (where the direction turns), two or three of them.
            var corners: [CCPos] = []
            for i in 1..<route.count where route[i] != route[i - 1] { corners.append(path[i]) }
            let apples = Array(corners.dropLast().diceShuffled().prefix(LudusDice.int(2...3)))
            for a in apples { cells[a.r][a.c] = .apple }
            var pz = CCPuzzle(rows: rows, cols: cols, cells: cells, start: start, goal: path.last!, apples: apples,
                              loops: true, slots: 0, preview: false, answer: [], moves: 0)
            guard let short = ccSolve(pz, maxRun: 1, fewestMoves: true) else { continue }
            pz.moves = short.count
            let noP = ccSolve(pz, maxRun: 3, fewestMoves: false)?.count ?? 99
            // P = the motif (runs folded into ×2 / ×3), called reps times.
            var body: [CCCmd] = []
            for d in motif {
                if let l = body.last, l.dir == d, l.times < 3 { body[body.count - 1].times += 1 } else { body.append(CCCmd(dir: d)) }
            }
            guard body.count <= 3, let main = ccSolveMain(pz, proc: body, maxMain: 3) else { continue }
            let slots = main.count + 1
            guard noP > slots, main.contains(where: { $0.proc }) else { continue }
            pz.slots = slots
            pz.procSlots = 3
            pz.answer = main
            pz.answerProc = body
            return pz
        }
        return nil
    }

    func newPuzzle() {
        gen += 1
        let pz = make()
        withAnimation(.spring(response: 0.45, dampingFraction: 0.8)) {
            puzzle = pz
            program = []; procProgram = []; editingProc = pz.procSlots > 0
            pos = pz.start
            eaten = pz.apples.contains(pz.start) ? [pz.start] : []
            facingLeft = pz.goal.c < pz.start.c
            running = false; activeCmd = nil; activeProc = nil; crashAt = nil; showing = false; cheer = false
            hintDir = nil; bubble = nil
            triedOnce = false; failTrace = nil; wrongCmd = nil; wrongProc = nil
            puzzleID += 1
        }
        #if DEBUG
        // LUDUS_CC_COACH=1: start with the answer laid out one square per step (as far as it
        // fits), so the ×2 coach mark shows without touching the screen.
        if ProcessInfo.processInfo.environment["LUDUS_CC_COACH"] != nil, pz.procSlots == 0 {
            let flat = pz.answer.flatMap { Array(repeating: CCCmd(dir: $0.dir), count: $0.times) }
            program = Array(flat.prefix(pz.slots)).map { CCCmd(dir: $0.dir) }
        }
        #endif
        armHint()
    }

    /// Young players (d < 4) who stall get the next right arrow glowing.
    private func armHint() {
        guard d < 4, puzzle.procSlots == 0 else { return }
        let n = program.count
        later(ramp(4, 12, to: 4)) { [unowned self] in
            guard !running, program.count == n else { return }
            // The next step of the answer, if the plan so far matches it.
            let flat = puzzle.answer.flatMap { Array(repeating: $0.dir, count: $0.times) }
            let mine = program.flatMap { Array(repeating: $0.dir, count: $0.times) }
            if mine.count < flat.count && Array(flat.prefix(mine.count)) == mine {
                withAnimation(.easeOut(duration: 0.25)) { hintDir = flat[mine.count] }
            }
        }
    }

    // MARK: Editing the program

    var full: Bool { program.count >= puzzle.slots }
    var procFull: Bool { procProgram.count >= puzzle.procSlots }
    /// Can the arrow keys add a step to the row being edited?
    var canAdd: Bool { editingProc ? (!procFull || puzzle.loops) : (!full || puzzle.loops) }

    /// Any edit wipes the red marks of the last failed run (the plan has changed).
    private func edited() {
        failTrace = nil; wrongCmd = nil; wrongProc = nil
        hintDir = nil
        if bubble != nil { bubble = nil }
    }

    func add(_ dir: CCDir) {
        guard phase == .playing, !running, !showing else { return }
        if editingProc {
            if let last = procProgram.last, !last.proc, last.dir == dir, last.times < 3, procFull {
                procProgram[procProgram.count - 1].times += 1
            } else {
                guard !procFull else { Haptics.light(); Sfx.play(.tick); return }
                withAnimation(.spring(response: 0.25, dampingFraction: 0.7)) { procProgram.append(CCCmd(dir: dir)) }
            }
        } else if puzzle.loops, let last = program.last, !last.proc, last.dir == dir, last.times < 3, full {
            // A full scroll: a repeated arrow folds into the last step.
            program[program.count - 1].times += 1
        } else {
            guard !full else { Haptics.light(); Sfx.play(.tick); return }
            withAnimation(.spring(response: 0.25, dampingFraction: 0.7)) { program.append(CCCmd(dir: dir)) }
        }
        edited()
        Haptics.tap(0.35)
        Sfx.play(.tick)
        armHint()
    }

    /// The P key: a call of the procedure in the main plan.
    func addProc() {
        guard phase == .playing, !running, !showing, puzzle.procSlots > 0 else { return }
        if editingProc { withAnimation(.easeOut(duration: 0.2)) { editingProc = false } }
        if let last = program.last, last.proc, last.times < 3, full {
            program[program.count - 1].times += 1
        } else {
            guard !full else { Haptics.light(); Sfx.play(.tick); return }
            withAnimation(.spring(response: 0.25, dampingFraction: 0.7)) { program.append(.p()) }
        }
        edited()
        Haptics.tap(0.35)
        Sfx.play(.tick)
    }

    func edit(proc: Bool) {
        guard !running, !showing, puzzle.procSlots > 0, editingProc != proc else { return }
        withAnimation(.easeOut(duration: 0.2)) { editingProc = proc }
        Haptics.tap(0.25)
    }

    /// Tap a step: cycles ×1 → ×2 → ×3 when repeats are on; otherwise removes it.
    func tapStep(_ i: Int, inProc: Bool = false) {
        guard phase == .playing, !running, !showing else { return }
        if puzzle.procSlots > 0 { editingProc = inProc }
        if inProc { guard i < procProgram.count else { return } } else { guard i < program.count else { return } }
        if puzzle.loops {
            withAnimation(.spring(response: 0.25, dampingFraction: 0.6)) {
                if inProc { procProgram[i].times = procProgram[i].times % 3 + 1 }
                else { program[i].times = program[i].times % 3 + 1 }
            }
            if repeatUses < 2 {
                repeatUses += 1
                LudusStore.defaults.set(repeatUses, forKey: "ludus_cc_repeat_uses")
            }
            Sfx.play(.pop, volume: 0.6)
        } else {
            remove(i, inProc: inProc)
            return
        }
        edited()
        Haptics.tap(0.3)
    }

    /// The ✕ on a step: delete it, wherever it sits.
    func remove(_ i: Int, inProc: Bool = false) {
        guard phase == .playing, !running, !showing else { return }
        withAnimation(.spring(response: 0.25, dampingFraction: 0.7)) {
            if inProc { if i < procProgram.count { procProgram.remove(at: i) } }
            else if i < program.count { program.remove(at: i) }
        }
        edited()
        Sfx.play(.whoosh, volume: 0.4)
        Haptics.tap(0.3)
        armHint()
    }

    func undo() {
        guard phase == .playing, !running, !showing else { return }
        if editingProc {
            guard !procProgram.isEmpty else { return }
            _ = withAnimation(.spring(response: 0.25, dampingFraction: 0.7)) { procProgram.removeLast() }
        } else {
            guard !program.isEmpty else { return }
            _ = withAnimation(.spring(response: 0.25, dampingFraction: 0.7)) { program.removeLast() }
        }
        edited()
        Sfx.play(.whoosh, volume: 0.4)
        Haptics.tap(0.3)
        armHint()
    }

    /// The step a coach hand points at to teach ×2 / ×3: the first of two equal arrows in a row
    /// (or the last step of a full scroll), until the child has used a repeat twice.
    /// Only where repeating is RIGHT: the plan so far follows the solver's route, and the next
    /// square it needs is the same way again (so ×2 fits) — never nudging a child toward a crash.
    var coachStep: Int? {
        guard puzzle.loops, puzzle.procSlots == 0, repeatUses < 2, !running, !showing, !editingProc,
              !program.contains(where: { $0.proc }) else { return nil }
        let need = puzzle.answer.flatMap { Array(repeating: $0.dir, count: $0.times) }
        func moves(_ cmds: ArraySlice<CCCmd>) -> [CCDir] { cmds.flatMap { Array(repeating: $0.dir, count: $0.times) } }
        // Two equal arrows in a row that the route really takes: fold them into one ×2.
        for i in 0..<max(0, program.count - 1) where program[i].same(program[i + 1]) && program[i].times == 1 {
            let upTo = moves(program[...(i + 1)])
            if upTo.count <= need.count && Array(need.prefix(upTo.count)) == upTo { return i }
        }
        // A full scroll whose last arrow is also the next arrow needed: make it ×2.
        if full, let last = program.last, last.times < 3 {
            let mine = moves(program[...])
            if mine.count < need.count && Array(need.prefix(mine.count)) == mine && need[mine.count] == last.dir {
                return program.count - 1
            }
        }
        return nil
    }

    /// The route the current plan traces (for the preview line).
    var planTrace: CCTrace { ccRun(puzzle, program, proc: procProgram) }

    // MARK: Running

    func go() {
        guard phase == .playing, !running, !showing, !program.isEmpty else { return }
        run(program, proc: procProgram, isAnswer: false)
    }

    /// "Show me": give up on this puzzle — a miss, and the right program drives.
    func giveUp() {
        guard phase == .playing, !running, !showing else { return }
        gen += 1
        let last = miss(delay: 3.5 + 0.3 * Double(puzzle.moves))
        showAnswer(final: last)
    }

    private func run(_ prog: [CCCmd], proc: [CCCmd], isAnswer: Bool) {
        running = true
        hintDir = nil
        edited()
        let trace = ccRun(puzzle, prog, proc: proc)
        let step = isAnswer ? 0.3 : ramp(0.42, 0.3, to: 6)
        Sfx.play(.whoosh, volume: 0.7)
        for k in 1..<max(1, trace.path.count) {
            let p = trace.path[k], prevP = trace.path[k - 1]
            let ci = trace.stepOfCmd[k - 1], pi = trace.stepOfProc[k - 1]
            later(step * Double(k)) { [unowned self] in
                activeCmd = ci; activeProc = pi
                if p.c != prevP.c { facingLeft = p.c < prevP.c }
                withAnimation(.easeInOut(duration: step * 0.9)) { pos = p }
                if puzzle.apples.contains(p) && !eaten.contains(p) {
                    _ = withAnimation(.spring(response: 0.3, dampingFraction: 0.5)) { eaten.insert(p) }
                    Sfx.play(.chomp)
                    Haptics.tap(0.5)
                } else {
                    Sfx.play(.tick, volume: 0.5)
                }
            }
        }
        let endT = step * Double(trace.path.count) + 0.15
        later(endT) { [unowned self] in
            if let c = trace.crash {
                activeCmd = trace.stepOfCmd.last; activeProc = trace.stepOfProc.last ?? nil
                withAnimation(.spring(response: 0.2, dampingFraction: 0.3)) { crashAt = c }
                Sfx.play(.thud)
                bubble = "Neigh-ver mind!"
            }
            if isAnswer {
                withAnimation(.spring(response: 0.35, dampingFraction: 0.5)) { cheer = true }
                bubble = "That's one way!"
                later(1.3) { [unowned self] in if !dying { newPuzzle() } }
                return
            }
            if trace.won {
                withAnimation(.spring(response: 0.35, dampingFraction: 0.5)) { cheer = true }
                bubble = ["Hay-hay!", "Whinny-ner!", "Neigh-ce!", "Gallop-tastic!"].dicePick()!
                Sfx.play(.coin)
                // First time, as tidy as the solver's plan: 2. Fixed on the free try: 1.
                let tidy = program.count <= puzzle.answer.count && !triedOnce
                hit(points: tidy ? 2 : 1)
                later(1.4) { [unowned self] in newPuzzle() }
            } else {
                if trace.crash == nil {
                    bubble = eaten.count < puzzle.apples.count && trace.path.last == puzzle.goal
                        ? "I'm still hungry!" : "Where's the flag?"
                }
                if !triedOnce {
                    // The free fix: roll home, keep the plan, mark where it went wrong.
                    triedOnce = true
                    Haptics.light()
                    later(1.4) { [unowned self] in rollHome(after: trace) }
                } else {
                    let last = miss(delay: 3.5 + 0.3 * Double(puzzle.moves))
                    later(1.3) { [unowned self] in showAnswer(final: last) }
                }
            }
        }
    }

    /// After the first failed run: back to the start with the plan kept, the bad step in red and
    /// the route it took left on the sand. "Fix it!" — no heart lost.
    private func rollHome(after trace: CCTrace) {
        withAnimation(.easeInOut(duration: 0.4)) {
            pos = puzzle.start
            eaten = puzzle.apples.contains(puzzle.start) ? [puzzle.start] : []
            crashAt = nil; activeCmd = nil; activeProc = nil
            facingLeft = puzzle.goal.c < puzzle.start.c
            running = false
            failTrace = trace
            if trace.crash != nil {
                wrongCmd = trace.stepOfCmd.last
                wrongProc = trace.stepOfProc.last ?? nil
            } else {
                wrongCmd = nil; wrongProc = nil
            }
            bubble = trace.crash != nil ? "Fix the red step!" : "Fix it — try again!"
        }
    }

    /// After a miss: roll home, put the right program on the scroll, and drive it.
    private func showAnswer(final: Bool) {
        withAnimation(.easeInOut(duration: 0.4)) {
            pos = puzzle.start
            eaten = puzzle.apples.contains(puzzle.start) ? [puzzle.start] : []
            crashAt = nil; activeCmd = nil; activeProc = nil; bubble = nil
            failTrace = nil; wrongCmd = nil; wrongProc = nil
            program = puzzle.answer
            procProgram = puzzle.answerProc
            editingProc = false
            showing = true
            running = true
            facingLeft = puzzle.goal.c < puzzle.start.c
        }
        later(0.7) { [unowned self] in run(puzzle.answer, proc: puzzle.answerProc, isAnswer: true) }
    }

    override func botAct(correct: Bool) {
        guard !running, !showing else { return }
        if correct {
            program = puzzle.answer
            procProgram = puzzle.answerProc
        } else {
            // A plausible slip that really fails: one arrow turned, a P call one short, or a stray
            // arrow up front — never an empty plan (an all-P answer has no arrow to turn).
            let ans = puzzle.answer
            var tries: [[CCCmd]] = []
            for i in ans.indices.botShuffled() {   // the bot sequence: a seeded miss shows the same slip
                var w = ans
                if w[i].proc {
                    if w[i].times > 1 { w[i].times -= 1 } else { w.remove(at: i) }
                } else {
                    w[i].dir = CCDir(rawValue: (w[i].dir.rawValue + 1 + LudusDice.botBelow(3)) % 4)!
                }
                tries.append(w)
            }
            for d in CCDir.allCases.botShuffled() { tries.append([CCCmd(dir: d)] + ans) }
            let wrong = tries.first { !$0.isEmpty && !ccRun(puzzle, $0, proc: puzzle.answerProc).won } ?? [CCCmd(dir: .up)]
            program = Array(wrong.prefix(puzzle.slots))
            procProgram = puzzle.answerProc
        }
        go()
    }
}

#if DEBUG
/// LUDUS_SELFCHECK=1: at every difficulty, every board's answer really wins and fits its scroll;
/// procedure boards use P and have NO plan without P that fits the main scroll.
@MainActor private func ccSelfCheck() {
    let m = ChariotModel()
    var lines: [String] = []
    for lv in [1, 3, 5, 7, 8, 9, 10] {
        m.startLevel = lv; m.level = lv
        var bad = 0, procN = 0, procBad = 0, n = 0, maxMoves = 0
        for _ in 0..<(lv >= 8 ? 40 : 80) {
            let pz = m.make()
            n += 1
            let t = ccRun(pz, pz.answer, proc: pz.answerProc)
            if !t.won || pz.answer.count > pz.slots { bad += 1 }
            maxMoves = max(maxMoves, pz.moves)
            if pz.procSlots > 0 {
                procN += 1
                let noP = ccSolve(pz, maxRun: 3, fewestMoves: false)?.count ?? 99
                if noP <= pz.slots || !pz.answer.contains(where: { $0.proc }) || pz.answerProc.count > pz.procSlots { procBad += 1 }
            }
        }
        lines.append("L\(lv): boards=\(n) bad=\(bad) maxMoves=\(maxMoves) proc=\(procN) procBad=\(procBad)")
    }
    let out = "CHARIOT SELFCHECK\n" + lines.joined(separator: "\n")
    print(out)
}

#endif

// MARK: - Pictures

/// The arena: blue sky, a ring of stands with a dotted crowd, and raked sand below.
private struct CCBackdrop: View {
    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            ZStack(alignment: .top) {
                LinearGradient(colors: [Color(hex: 0xe7c48a), Color(hex: 0xd6a964), Color(hex: 0xc9965a)],
                               startPoint: .top, endPoint: .bottom)
                // Rake lines in the sand
                Canvas { ctx, size in
                    var y: CGFloat = h * 0.2
                    var k = 0
                    while y < size.height {
                        var p = Path()
                        p.move(to: CGPoint(x: 0, y: y))
                        p.addCurve(to: CGPoint(x: size.width, y: y + 6),
                                   control1: CGPoint(x: size.width * 0.3, y: y - 8),
                                   control2: CGPoint(x: size.width * 0.7, y: y + 14))
                        ctx.stroke(p, with: .color(.black.opacity(k % 2 == 0 ? 0.05 : 0.03)), lineWidth: 2)
                        y += 26; k += 1
                    }
                }
                // Sky + stands
                VStack(spacing: 0) {
                    LinearGradient(colors: [Color(hex: 0x5fa8e0), Color(hex: 0x9fd0f0)], startPoint: .top, endPoint: .bottom)
                        .frame(height: h * 0.06)
                    CCStands().frame(height: h * 0.13)
                    Rectangle().fill(Color(hex: 0x7a5232)).frame(height: 6)
                }
                .frame(width: w)
            }
        }
    }
}

/// Tiers of the stands with a dotted crowd.
private struct CCStands: View {
    var body: some View {
        Canvas { ctx, size in
            let tiers = 3
            let th = size.height / CGFloat(tiers)
            let colours: [UInt] = [0xe0684f, 0x4fa6cf, 0xf5c542, 0x63b96b, 0xa96fd6, 0xf6ecd4]
            for t in 0..<tiers {
                let y = CGFloat(t) * th
                ctx.fill(Path(CGRect(x: 0, y: y, width: size.width, height: th)),
                         with: .color(Color(hex: t % 2 == 0 ? 0xb88a5c : 0xa77a4f)))
                var x: CGFloat = CGFloat(t % 2) * 7 + 4
                var i = t * 3
                while x < size.width {
                    let c = colours[(i * 7 + t) % colours.count]
                    ctx.fill(Path(ellipseIn: CGRect(x: x, y: y + th * 0.18, width: 10, height: 10)),
                             with: .color(Color(hex: 0xf1c79a)))
                    ctx.fill(Path(roundedRect: CGRect(x: x - 1, y: y + th * 0.18 + 9, width: 12, height: th * 0.5),
                                  cornerRadius: 3), with: .color(Color(hex: c)))
                    x += 15; i += 1
                }
            }
        }
    }
}

/// A hay bale: a rounded golden block with straw lines and a twine band.
private struct CCHay: View {
    let s: CGFloat
    var body: some View {
        ZStack {
            RoundedRectangle(cornerRadius: s * 0.16)
                .fill(LinearGradient(colors: [Color(hex: 0xf3d36b), Color(hex: 0xc99a2e)], startPoint: .top, endPoint: .bottom))
            VStack(spacing: s * 0.08) {
                ForEach(0..<4, id: \.self) { _ in
                    Capsule().fill(Color(hex: 0xa77a1e).opacity(0.5)).frame(height: s * 0.03)
                }
            }
            .padding(.horizontal, s * 0.1)
            Rectangle().fill(Color(hex: 0x8a4b2a)).frame(width: s * 0.07)
        }
        .frame(width: s * 0.78, height: s * 0.6)
        .shadow(color: .black.opacity(0.25), radius: 0, x: 0, y: s * 0.05)
    }
}

/// The chariot: a horse pulling a little two-wheeled cart with a charioteer.
private struct CCChariot: View {
    let s: CGFloat
    let left: Bool
    var bump = false
    var body: some View {
        HStack(alignment: .bottom, spacing: -s * 0.12) {
            // Cart (behind the horse)
            ZStack(alignment: .bottom) {
                CCDriver(s: s * 0.3).offset(y: -s * 0.3)
                CCCartBody().fill(LinearGradient(colors: [Color(hex: 0xe0684f), Color(hex: 0x9c3a26)], startPoint: .top, endPoint: .bottom))
                    .frame(width: s * 0.34, height: s * 0.3).offset(y: -s * 0.08)
                CCWheel().frame(width: s * 0.3, height: s * 0.3).offset(x: -s * 0.02, y: s * 0.02)
            }
            .frame(width: s * 0.36, height: s * 0.62, alignment: .bottom)
            Text("🐎").font(.system(size: s * 0.6))
                .scaleEffect(x: -1, y: 1)            // the emoji faces left; flip to face the cart's way
        }
        .scaleEffect(x: left ? -1 : 1, y: 1)
        .rotationEffect(.degrees(bump ? -10 : 0))
    }
}

/// The charioteer: a round face in a bronze helmet with a red crest.
private struct CCDriver: View {
    let s: CGFloat
    var body: some View {
        ZStack {
            Circle().fill(Color(hex: 0xf1c79a)).frame(width: s * 0.8).offset(y: s * 0.1)
            Circle().fill(Color(hex: 0x2a1a10)).frame(width: s * 0.1).offset(x: s * 0.16, y: s * 0.12)
            Capsule().fill(Color(hex: 0x8a2a1a)).frame(width: s * 0.2, height: s * 0.06).offset(x: s * 0.12, y: s * 0.3)
            Circle().trim(from: 0.5, to: 1).fill(Color(hex: 0xd9a84a)).frame(width: s * 0.9).offset(y: s * 0.02)
            Capsule().fill(Color(hex: 0xd0402a)).frame(width: s * 0.7, height: s * 0.22).offset(y: -s * 0.42)
        }
        .frame(width: s, height: s)
    }
}

private struct CCCartBody: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.minY))
        p.addQuadCurve(to: CGPoint(x: r.maxX, y: r.maxY * 0.75 + r.minY * 0.25), control: CGPoint(x: r.maxX * 0.95, y: r.minY))
        p.addLine(to: CGPoint(x: r.maxX, y: r.maxY))
        p.addLine(to: CGPoint(x: r.minX, y: r.maxY))
        p.closeSubpath()
        return p
    }
}

private struct CCWheel: View {
    var body: some View {
        GeometryReader { g in
            let s = g.size.width
            ZStack {
                Circle().stroke(Color(hex: 0x4a2a14), lineWidth: s * 0.14)
                ForEach(0..<4, id: \.self) { i in
                    Capsule().fill(Color(hex: 0x6a3a1c)).frame(width: s * 0.08, height: s * 0.86)
                        .rotationEffect(.degrees(Double(i) * 45))
                }
                Circle().fill(Color(hex: Lu.gold)).frame(width: s * 0.22)
            }
        }
    }
}

/// The finish post: a chequered flag on a pole, ringed by a laurel.
private struct CCFlag: View {
    let s: CGFloat
    var wave = false
    var body: some View {
        ZStack {
            Circle().fill(Color(hex: Lu.gold).opacity(0.28)).frame(width: s * 0.84)
            Image(systemName: "laurel.leading").font(.system(size: s * 0.42, weight: .bold))
                .foregroundStyle(Color(hex: 0x4e8a3a)).offset(x: -s * 0.2, y: s * 0.06)
            Image(systemName: "laurel.trailing").font(.system(size: s * 0.42, weight: .bold))
                .foregroundStyle(Color(hex: 0x4e8a3a)).offset(x: s * 0.2, y: s * 0.06)
            Text("🏁").font(.system(size: s * 0.46)).rotationEffect(.degrees(wave ? -8 : 4))
        }
    }
}

// MARK: - View

struct ChariotCodeView: View {
    let onClose: () -> Void
    @StateObject private var model = ChariotModel()
    @State private var wave = false

    var body: some View {
        ArcadeShell(model: model,
                    spec: GameID.chariotCode.spec ?? GameSpec(title: "Chariot Code", mechanic: "", premise: "", game: .chariotCode),
                    accent: Lu.coral, onClose: onClose,
                    backdrop: { CCBackdrop() }) {
            VStack(spacing: 10) {
                HUDSpace(60)
                GeometryReader { geo in arena(geo.size) }
                scroll
                pad
            }
            .padding(.horizontal, 12).padding(.bottom, 8)
        }
        .onAppear { withAnimation(.easeInOut(duration: 0.6).repeatForever(autoreverses: true)) { wave = true } }
    }

    // MARK: Arena

    private func arena(_ size: CGSize) -> some View {
        let pz = model.puzzle
        let gap: CGFloat = 4
        // A tablet's play area is wider than a phone's: let the small boards' squares grow a little.
        let cs = min(size.width > 500 ? 128 : 118, (size.width - gap * CGFloat(pz.cols - 1)) / CGFloat(pz.cols),
                     (size.height - gap * CGFloat(pz.rows - 1)) / CGFloat(pz.rows))
        let gw = cs * CGFloat(pz.cols) + gap * CGFloat(pz.cols - 1)
        let gh = cs * CGFloat(pz.rows) + gap * CGFloat(pz.rows - 1)
        func centre(_ p: CCPos) -> CGPoint {
            CGPoint(x: CGFloat(p.c) * (cs + gap) + cs / 2, y: CGFloat(p.r) * (cs + gap) + cs / 2)
        }
        let trace = model.planTrace
        return ZStack(alignment: .topLeading) {
            // Track squares
            ForEach(0..<pz.rows, id: \.self) { r in
                ForEach(0..<pz.cols, id: \.self) { c in
                    RoundedRectangle(cornerRadius: cs * 0.14)
                        .fill(Color(hex: (r + c) % 2 == 0 ? 0xf0d59c : 0xe6c78a))
                        .overlay(RoundedRectangle(cornerRadius: cs * 0.14).stroke(Color(hex: 0xb98c52).opacity(0.6), lineWidth: 1.5))
                        .frame(width: cs, height: cs)
                        .position(centre(CCPos(r: r, c: c)))
                }
            }
            // Planned route (preview) — or the answer being shown
            if (pz.preview || model.showing) && !model.program.isEmpty && !model.running && model.failTrace == nil {
                routeLine(trace, centre: centre)
                    .stroke(Color(hex: 0x7a3e1c).opacity(0.55), style: StrokeStyle(lineWidth: cs * 0.1, lineCap: .round, lineJoin: .round, dash: [cs * 0.02, cs * 0.2]))
            }
            // The route the failed run took, in red, with a ✕ where it crashed — until the plan changes.
            if let f = model.failTrace, !model.running {
                routeLine(f, centre: centre)
                    .stroke(Color(hex: 0xc0392b).opacity(0.7), style: StrokeStyle(lineWidth: cs * 0.09, lineCap: .round, lineJoin: .round, dash: [cs * 0.16, cs * 0.12]))
                if let c = f.crash {
                    let a = centre(f.path.last!), b = centre(c)
                    Image(systemName: "xmark.circle.fill").font(.system(size: cs * 0.34, weight: .bold))
                        .foregroundStyle(.white, Color(hex: 0xc0392b))
                        .position(x: (a.x + b.x) / 2, y: (a.y + b.y) / 2)
                } else if let end = f.path.last {
                    Circle().stroke(Color(hex: 0xc0392b), lineWidth: 3).frame(width: cs * 0.8, height: cs * 0.8)
                        .position(centre(end))
                }
            }
            // Things
            ForEach(0..<pz.rows, id: \.self) { r in
                ForEach(0..<pz.cols, id: \.self) { c in
                    let p = CCPos(r: r, c: c)
                    thing(pz.cells[r][c], at: p, cs: cs)
                        .position(centre(p))
                }
            }
            CCFlag(s: cs, wave: wave).position(centre(pz.goal))
            if let c = model.crashAt, pz.inside(c) {
                Text("💥").font(.system(size: cs * 0.5)).position(centre(c))
                    .transition(.scale(scale: 0.2).combined(with: .opacity))
            }
            // On the big boards the squares are small: the chariot overhangs its square a little
            // so it still reads as a horse and cart (it was a speck on 6 × 7).
            CCChariot(s: max(cs, min(cs * 1.4, 88)), left: model.facingLeft, bump: model.crashAt != nil)
                .position(centre(model.pos))
                .shadow(color: .black.opacity(0.25), radius: 2, y: 2)
            if let b = model.bubble {
                Text(b).font(luFont(15, .heavy)).foregroundStyle(Color(hex: Lu.inkDark))
                    .padding(.horizontal, 10).padding(.vertical, 6)
                    .background(Capsule().fill(.white).shadow(color: .black.opacity(0.2), radius: 3, y: 2))
                    .fixedSize()
                    .position(x: min(max(centre(model.pos).x, 70), gw - 70), y: max(14, centre(model.pos).y - cs * 0.62))
                    .transition(.scale(scale: 0.3).combined(with: .opacity))
            }
            if model.cheer {
                Text("🎉").font(.system(size: cs * 0.6)).position(x: min(gw - cs * 0.3, centre(pz.goal).x + cs * 0.55), y: centre(pz.goal).y + cs * 0.1)
                    .transition(.scale(scale: 0.2).combined(with: .opacity))
            }
        }
        .frame(width: gw, height: gh)
        .padding(8)
        .background(RoundedRectangle(cornerRadius: 18).fill(Color(hex: 0x8a5a32))
            .overlay(RoundedRectangle(cornerRadius: 18).stroke(Color(hex: 0x5e3a1e), lineWidth: 3)))
        .shadow(color: .black.opacity(0.25), radius: 8, y: 4)
        .id(model.puzzleID)
        .transition(.scale(scale: 0.9).combined(with: .opacity))
        .frame(width: size.width, height: size.height)
        .animation(.spring(response: 0.3, dampingFraction: 0.6), value: model.bubble)
        .animation(.spring(response: 0.3, dampingFraction: 0.6), value: model.crashAt)
    }

    private func routeLine(_ t: CCTrace, centre: (CCPos) -> CGPoint) -> Path {
        Path { p in
            p.move(to: centre(t.path[0]))
            for q in t.path.dropFirst() { p.addLine(to: centre(q)) }
            if let c = t.crash {
                let a = centre(t.path.last!), b = centre(c)
                p.addLine(to: CGPoint(x: (a.x + b.x) / 2, y: (a.y + b.y) / 2))
            }
        }
    }

    @ViewBuilder private func thing(_ t: CCThing, at p: CCPos, cs: CGFloat) -> some View {
        switch t {
        case .hay: CCHay(s: cs)
        case .jar: Text("🏺").font(.system(size: cs * 0.6))
        case .lion:
            ZStack(alignment: .topTrailing) {
                Text("🦁").font(.system(size: cs * 0.56))
                Text("💤").font(.system(size: cs * 0.26)).offset(x: cs * 0.1, y: -cs * 0.12)
            }
        case .apple:
            if !model.eaten.contains(p) {
                Text("🍎").font(.system(size: cs * 0.5)).transition(.scale(scale: 0.1).combined(with: .opacity))
            }
        case .empty: EmptyView()
        }
    }

    // MARK: The program scroll

    private var scroll: some View {
        let pz = model.puzzle
        let proc = pz.procSlots > 0
        return VStack(spacing: 6) {
            if proc {
                row(label: "P", count: pz.procSlots, steps: model.procProgram, inProc: true)
            }
            row(label: proc ? "GO" : nil, count: pz.slots, steps: model.program, inProc: false)
            // Hidden (not removed) while running, so the scroll doesn't change height mid-drive.
            if pz.loops || model.triedOnce {
                HStack(spacing: 8) {
                    Text(model.triedOnce && !model.showing ? "One free fix — change the plan, then GO"
                         : proc ? "P = a mini-plan. Fill P, then use it with the P key"
                         : "Tap a step for ×2, ×3 · ✕ deletes it")
                        .font(luFont(13, .heavy)).foregroundStyle(Color(hex: model.triedOnce && !model.showing ? 0x9c2a1a : 0x5a3414))
                        .lineLimit(1).minimumScaleFactor(0.7)
                    if model.triedOnce && !model.showing {
                        Button { model.giveUp() } label: {
                            Text("Show me").font(luFont(14, .heavy)).foregroundStyle(.white)
                                .padding(.horizontal, 9).padding(.vertical, 4)
                                .background(Capsule().fill(Color(hex: 0x6a4a3a)))
                        }
                        .buttonStyle(.plain)
                    }
                }
                .opacity(model.running ? 0 : 1)
            }
        }
        .padding(.horizontal, 10).padding(.top, 13).padding(.bottom, 9)
        .background(CCScrollShape().fill(LinearGradient(colors: [Color(hex: 0xf7e7c0), Color(hex: 0xe8cf98)], startPoint: .top, endPoint: .bottom))
            .overlay(CCScrollShape().stroke(Color(hex: 0xa77a44), lineWidth: 2)))
        .overlay(alignment: .topTrailing) {
            if model.showing {
                Text("ONE WAY THAT WORKS").font(luFont(11, .heavy)).tracking(1.2)
                    .foregroundStyle(.white).padding(.horizontal, 8).padding(.vertical, 3)
                    .background(Capsule().fill(Color(hex: 0x4e8a3a))).offset(x: -10, y: -9)
            }
        }
    }

    /// One row of slots — the main plan, or P's body. With a P scroll, tapping a row picks which
    /// one the arrow keys write into (its label lights up).
    private func row(label: String?, count: Int, steps: [CCCmd], inProc: Bool) -> some View {
        let pz = model.puzzle
        let editing = pz.procSlots > 0 && model.editingProc == inProc && !model.running && !model.showing
        return HStack(spacing: 6) {
            if let label {
                Button { model.edit(proc: inProc) } label: {
                    Text(label).font(luFont(label.count > 1 ? 13 : 18, .black))
                        .foregroundStyle(Color(hex: editing ? Lu.inkDark : 0xfff4dc))
                        .frame(width: 34, height: 34)
                        .background(RoundedRectangle(cornerRadius: 9).fill(Color(hex: editing ? Lu.gold : (inProc ? 0x6a3a8a : 0x6a4a3a))))
                }
                .buttonStyle(.plain)
            }
            ForEach(0..<count, id: \.self) { i in
                slot(i, steps: steps, inProc: inProc)
            }
        }
        .padding(4)
        .background(RoundedRectangle(cornerRadius: 12).stroke(Color(hex: Lu.gold), lineWidth: editing ? 2.5 : 0))
        .contentShape(Rectangle())
        .onTapGesture { model.edit(proc: inProc) }
        .frame(maxWidth: .infinity)
    }

    private func slot(_ i: Int, steps: [CCCmd], inProc: Bool) -> some View {
        let cmd = i < steps.count ? steps[i] : nil
        let active = model.running && (inProc ? model.activeProc == i : model.activeCmd == i)
        let wrong = !model.running && (inProc ? model.wrongProc == i : model.wrongCmd == i)
        let side: CGFloat = (inProc ? model.puzzle.slots : max(model.puzzle.slots, model.puzzle.procSlots > 0 ? 7 : 0)) > 6 ? 38 : 44
        let coach = !inProc && model.coachStep == i
        return Button { model.tapStep(i, inProc: inProc) } label: {
            ZStack {
                RoundedRectangle(cornerRadius: 9)
                    .fill(cmd == nil ? Color(hex: 0xd9bd84).opacity(0.5)
                          : Color(hex: model.showing ? 0x4e8a3a : (active ? Lu.gold : (wrong ? 0xc0392b : (cmd!.proc ? 0x6a3a8a : 0x8a4b2a)))))
                    .overlay(RoundedRectangle(cornerRadius: 9)
                        .stroke(Color(hex: 0x8a6a3a).opacity(cmd == nil ? 0.5 : 0), style: StrokeStyle(lineWidth: 1.5, dash: [4, 3])))
                if let c = cmd {
                    if c.proc {
                        Text("P").font(luFont(side * 0.5, .black)).foregroundStyle(Color(hex: active ? Lu.inkDark : 0xfff4dc))
                    } else {
                        Image(systemName: c.dir.arrow).font(.system(size: side * 0.48, weight: .black))
                            .foregroundStyle(Color(hex: active ? Lu.inkDark : 0xfff4dc))
                    }
                    if c.times > 1 {
                        // Dark on the lit (gold) step, so the badge doesn't melt into it.
                        Text("×\(c.times)").font(luFont(13, .black)).foregroundStyle(Color(hex: active ? Lu.gold : Lu.inkDark))
                            .padding(.horizontal, 4).padding(.vertical, 1)
                            .background(Capsule().fill(Color(hex: active ? Lu.inkDark : Lu.gold)))
                            .offset(x: side * 0.34, y: -side * 0.38)
                    }
                }
            }
            .frame(width: side, height: side)
            // The step to fix: a dashed white ring and a ✗ badge, not red alone.
            .overlay(RoundedRectangle(cornerRadius: 9).stroke(Color.white, style: answerStroke(.wrong, width: 2.5)).opacity(wrong ? 1 : 0))
            .answerMark(wrong ? .wrong : nil, size: 18, alignment: .topLeading, inset: 5)
            .scaleEffect(active ? 1.12 : 1)
        }
        .buttonStyle(.plain)
        .disabled(cmd == nil)
        .accessibilityLabel(cmd.map { c in
            "Step \(i + 1): " + (c.proc ? "P, the mini-plan" : ["up", "right", "down", "left"][c.dir.rawValue])
                + (c.times > 1 ? " times \(c.times)" : "") + (wrong ? ", fix this step" : "")
        } ?? "Step \(i + 1): empty")
        // With repeats on, a tap cycles ×1 → ×2 → ×3 — so every step also wears a ✕ to delete it.
        .overlay(alignment: .bottomLeading) {
            if cmd != nil && model.puzzle.loops && !model.running && !model.showing {
                Button { model.remove(i, inProc: inProc) } label: {
                    Image(systemName: "xmark.circle.fill").font(.system(size: 17, weight: .bold))
                        .foregroundStyle(.white, Color(hex: 0x5a3414))
                        .frame(width: 26, height: 26)
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .offset(x: -9, y: 9)
            }
        }
        .overlay(alignment: .top) {
            if coach { CCCoach().offset(y: -46).allowsHitTesting(false) }
        }
        .zIndex(coach ? 2 : 0)
        .animation(.spring(response: 0.2, dampingFraction: 0.5), value: active)
    }

    // MARK: Arrow pad + GO

    private var pad: some View {
        let proc = model.puzzle.procSlots > 0
        let editable = !model.running && !model.showing
        return HStack(spacing: proc ? 6 : 8) {
            ForEach([CCDir.left, .up, .down, .right], id: \.self) { d in
                CCArrowKey(dir: d, glow: model.hintDir == d, width: proc ? 46 : 54,
                           enabled: editable && model.canAdd) { model.add(d) }
            }
            if proc {
                Button { model.addProc() } label: {
                    Text("P").font(luFont(26, .black)).foregroundStyle(Color(hex: 0xfff4dc))
                        .frame(width: 46, height: 64)
                        .background(RoundedRectangle(cornerRadius: 14)
                            .fill(LinearGradient(colors: [Color(hex: 0x8a5aaa), Color(hex: 0x6a3a8a)], startPoint: .top, endPoint: .bottom)))
                        .background(RoundedRectangle(cornerRadius: 14).fill(Color(hex: 0x3a1a4a)).offset(y: 4))
                }
                .buttonStyle(.plain)
                .disabled(!editable || (model.full && model.program.last?.proc != true))
                .opacity(editable ? 1 : 0.5)
                .accessibilityLabel("Add P, the mini-plan")
            }
            Button { model.undo() } label: {
                Image(systemName: "delete.left.fill").font(.system(size: 22, weight: .bold))
                    .foregroundStyle(Color(hex: 0xfff4dc))
                    .frame(width: proc ? 42 : 48, height: 64)
                    .background(RoundedRectangle(cornerRadius: 14).fill(Color(hex: 0x6a4a3a)))
            }
            .buttonStyle(.plain)
            .disabled(!editable || (model.editingProc ? model.procProgram.isEmpty : model.program.isEmpty))
            .opacity(!editable || (model.editingProc ? model.procProgram.isEmpty : model.program.isEmpty) ? 0.45 : 1)
            .accessibilityLabel("Delete the last step")
            Button { model.go() } label: {
                VStack(spacing: 0) {
                    Text("🏇").font(.system(size: 26))
                    Text("GO").font(luFont(20)).foregroundStyle(Color(hex: Lu.inkDark))
                }
                .frame(maxWidth: .infinity, minHeight: 64)
                .background(RoundedRectangle(cornerRadius: 16)
                    .fill(LinearGradient(colors: [Color(hex: 0x8fd987), Color(hex: Lu.mint)], startPoint: .top, endPoint: .bottom)))
                .background(RoundedRectangle(cornerRadius: 16).fill(luShade(Lu.mint, -70)).offset(y: 4))
            }
            .buttonStyle(.plain)
            .disabled(!editable || model.program.isEmpty)
            .opacity(!editable || model.program.isEmpty ? 0.5 : 1)
        }
    }
}

/// The coach mark for repeats: a bouncing hand over a step, "Tap me: ×2!".
private struct CCCoach: View {
    @State private var bob = false
    var body: some View {
        VStack(spacing: -2) {
            Text("Tap: ×2!").font(luFont(14, .heavy)).foregroundStyle(Color(hex: Lu.inkDark))
                .padding(.horizontal, 7).padding(.vertical, 3)
                .background(Capsule().fill(.white).shadow(color: .black.opacity(0.25), radius: 2, y: 1))
                .fixedSize()
            Text("👇").font(.system(size: 22))
        }
        .offset(y: bob ? 4 : -2)
        .onAppear { withAnimation(.easeInOut(duration: 0.5).repeatForever(autoreverses: true)) { bob = true } }
    }
}

private struct CCArrowKey: View {
    let dir: CCDir
    let glow: Bool
    var width: CGFloat = 54
    let enabled: Bool
    let action: () -> Void
    @State private var pulse = false
    var body: some View {
        Button(action: action) {
            Image(systemName: dir.arrow).font(.system(size: 26, weight: .black))
                .accessibilityLabel("Add a step: " + ["up", "right", "down", "left"][dir.rawValue])
                .foregroundStyle(Color(hex: 0xfff4dc))
                .frame(width: width, height: 64)
                .background(RoundedRectangle(cornerRadius: 14)
                    .fill(LinearGradient(colors: [Color(hex: 0xb0643a), Color(hex: 0x8a4b2a)], startPoint: .top, endPoint: .bottom)))
                .background(RoundedRectangle(cornerRadius: 14).fill(Color(hex: 0x4a2a14)).offset(y: 4))
                .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(hex: Lu.gold), lineWidth: glow ? 4 : 0)
                    .scaleEffect(glow && pulse ? 1.08 : 1))
        }
        .buttonStyle(.plain)
        .disabled(!enabled)
        .opacity(enabled ? 1 : 0.5)
        .onAppear { withAnimation(.easeInOut(duration: 0.5).repeatForever(autoreverses: true)) { pulse = true } }
    }
}

/// A parchment scroll: a rounded strip with curled ends.
private struct CCScrollShape: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path(roundedRect: r.insetBy(dx: 6, dy: 0), cornerRadius: 8)
        p.addRoundedRect(in: CGRect(x: r.minX, y: r.minY + 2, width: 12, height: r.height - 4), cornerSize: CGSize(width: 6, height: 6))
        p.addRoundedRect(in: CGRect(x: r.maxX - 12, y: r.minY + 2, width: 12, height: r.height - 4), cornerSize: CGSize(width: 6, height: 6))
        return p
    }
}
