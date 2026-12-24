import SwiftUI

// MARK: - Archimedes' Seesaw (Vesuvius · Science — forces & levers)
//
// A long oak beam balances on a stone pivot in a sunny garden below Vesuvius. Bronze weights sit on
// one side; drag the weight from the bench onto a peg so the beam BALANCES. Let go and the prop
// drops: balanced, it bobs and settles level (sparkles); wrong, it slams down on the heavy side —
// then the right weight slides onto the right peg and the beam rises level, so every miss shows
// the answer. The lever law, felt with a finger: weight × distance on one side = weight × distance
// on the other (2 blocks on peg 3 balance 3 blocks on peg 2).
//
// Continuous difficulty (all off `d`):
//   • pegs per side 3 → 6;  heaviest weight 1 block → 5 blocks (at d≈1 every weight is one block,
//     so the answer is the MIRROR peg — pure "same on both sides").
//   • while a weight hovers over a peg the beam LEANS the way it would go — a full-strength hint at
//     d≈1 that holds until d≈3 and fades to nothing by d≈5 (the 12-year-old has to work it out).
//   • content kinds fade in by `tier`: one weight on the far side → two weights on one side →
//     weights on BOTH sides (the answer may then be on the left).
//   • the bench offers 1 weight at first, then 2 (from d≈2.4), 3, 4 to choose from (only one can balance).
//   • peg numbers fade in from d≈1.8, BEFORE heavier weights need them (counting pegs works before).
//   • a running tally under each side ("2×3 + 1×4 = 10") — weight × peg, added up — shows from
//     when the peg numbers arrive and fades out between d≈4.8 and d≈6.2 (it counts the hovering
//     weight only while the lean hint is still on, so it never just prints the answer late on);
//   • top tier (d≈7): TWO bench weights, both must go on — any placement that balances wins
//     (checked by the turning totals, not against one stored answer).
//   Staggered so the 2-block weights (d≈2), numbers, a second bench weight and the fading lean hint
//   never all arrive at once.
// Minerva's owl reacts: she follows the weight you carry, hops and hoots on a balance, ruffles on a
// bump. No clock at any level. Each round's prompt is read aloud for pre-readers; 🔊 repeats it.

// MARK: Rounds

private struct SSWeight: Identifiable, Equatable {
    let id: Int
    let w: Int          // blocks
    var peg: Int = 0    // signed peg: −n … −1 left, 1 … n right (0 = on the bench)
}

private struct SSRound {
    var pegs = 3
    var fixed: [SSWeight] = []
    var bench: [SSWeight] = []
    var answerID = 0
    var answerPeg = 1
    /// Two-weight rounds: both bench weights go on; `answer2` is one placement that balances
    /// (shown after a miss — any balancing placement is accepted).
    var needs = 1
    var answer2: [Int: Int] = [:]        // bench id → peg
    var torque: Int { fixed.reduce(0) { $0 + $1.w * $1.peg } }
}

/// A two-weight round: 1–2 fixed weights, two bench weights that must BOTH go on. Built so at
/// least one placement balances (usually several — any of them wins).
private func ssPairRound(pegs n: Int, maxW: Int, base: Int) -> SSRound {
    for _ in 0..<600 {
        var fixed: [SSWeight] = []
        var id = base
        let count = LudusDice.int(1...2)
        var used = Set<Int>()
        for _ in 0..<count {
            let p = (LudusDice.coin() ? 1 : -1) * LudusDice.int(1...n)
            guard !used.contains(p) else { continue }
            used.insert(p)
            fixed.append(SSWeight(id: id, w: LudusDice.int(1...maxW), peg: p)); id += 1
        }
        let t = fixed.reduce(0) { $0 + $1.w * $1.peg }
        guard t != 0 else { continue }
        let wa = LudusDice.int(1...maxW), wb = LudusDice.int(1...maxW)
        let pa = (LudusDice.coin() ? 1 : -1) * LudusDice.int(1...n)
        guard !used.contains(pa) else { continue }
        let rest = -(t + wa * pa)
        guard rest != 0, rest % wb == 0 else { continue }
        let pb = rest / wb
        guard abs(pb) <= n, pb != pa, !used.contains(pb) else { continue }
        // Not "both on the same side as everything" trivia: the two must not simply copy a fixed weight.
        let a = SSWeight(id: id, w: wa), b = SSWeight(id: id + 1, w: wb)
        var r = SSRound(pegs: n, fixed: fixed, bench: [a, b].diceShuffled())
        r.needs = 2
        r.answer2 = [a.id: pa, b.id: pb]
        r.answerID = a.id; r.answerPeg = pa
        return r
    }
    return SSRound(pegs: n, fixed: [SSWeight(id: base, w: 2, peg: -2)],
                   bench: [SSWeight(id: base + 1, w: 1), SSWeight(id: base + 2, w: 1)],
                   answerID: base + 1, answerPeg: 1, needs: 2, answer2: [base + 1: 1, base + 2: 3])
}

/// Builds a round with exactly one (bench weight, free peg) that balances the beam.
private func ssRound(pegs n: Int, maxW: Int, kind: Int, benchCount: Int, base: Int) -> SSRound {
    for _ in 0..<400 {
        let wa = LudusDice.int(1...maxW), pa = LudusDice.int(1...n)
        let need = wa * pa                     // torque the answer adds on the right
        var fixed: [SSWeight] = []
        var id = base
        func put(_ w: Int, _ p: Int) { fixed.append(SSWeight(id: id, w: w, peg: p)); id += 1 }
        // Ways to write t as w × p with w ≤ maxW, p ≤ n.
        func splits(_ t: Int) -> [(Int, Int)] {
            (1...maxW).compactMap { w in t % w == 0 && t / w >= 1 && t / w <= n ? (w, t / w) : nil }
        }
        switch kind {
        case 0:
            // One weight on the left. Prefer a different shape from the answer when there is one.
            let s = splits(need)
            let other = s.filter { $0.0 != wa }
            guard let (w, p) = (other.isEmpty || LudusDice.coin() && maxW <= 2 ? s : other).dicePick() else { continue }
            put(w, -p)
        case 1:
            // Two weights on the left, on different pegs.
            guard need >= 2 else { continue }
            let t1 = LudusDice.int(1..<need)
            guard let a = splits(t1).dicePick(), let b = splits(need - t1).filter({ $0.1 != a.1 }).dicePick() else { continue }
            put(a.0, -a.1); put(b.0, -b.1)
        default:
            // Weights on both sides: one on the right (not on the answer peg), the rest on the left.
            let rw = LudusDice.int(1...maxW)
            let rpChoices = (1...n).filter { $0 != pa }
            guard let rp = rpChoices.dicePick() else { continue }
            let left = need + rw * rp
            let s = splits(left)
            if let (w, p) = s.dicePick() { put(w, -p) }
            else {
                // Two on the left.
                let t1 = LudusDice.int(1..<left)
                guard let a = splits(t1).dicePick(), let b = splits(left - t1).filter({ $0.1 != a.1 }).dicePick() else { continue }
                put(a.0, -a.1); put(b.0, -b.1)
            }
            put(rw, rp)
        }
        var r = SSRound(pegs: n, fixed: fixed)
        // Mirror half the "both sides" rounds so the answer sits on the LEFT.
        let flip = kind == 2 && LudusDice.coin()
        if flip { r.fixed = r.fixed.map { var x = $0; x.peg = -x.peg; return x } }
        let answerPeg = flip ? -pa : pa
        // The bench: the answer + weights that can't balance on ANY free peg.
        let occupied = Set(r.fixed.map(\.peg))
        func works(_ w: Int) -> [Int] {
            (-n...n).filter { $0 != 0 && !occupied.contains($0) && r.torque + w * $0 == 0 }
        }
        guard works(wa) == [answerPeg] else { continue }
        var bench = [SSWeight(id: id, w: wa)]
        let answerID = id; id += 1
        for w in (1...max(maxW, 5)).diceShuffled() where bench.count < benchCount && w != wa && works(w).isEmpty {
            bench.append(SSWeight(id: id, w: w)); id += 1
        }
        r.bench = bench.diceShuffled()
        r.answerID = answerID
        r.answerPeg = answerPeg
        return r
    }
    // Fallback (never expected): the mirror round.
    return SSRound(pegs: n, fixed: [SSWeight(id: base, w: 1, peg: -2)], bench: [SSWeight(id: base + 1, w: 1)],
                   answerID: base + 1, answerPeg: 2)
}

#if DEBUG
private func ssSelfCheck() -> String? {
    for n in 3...6 {
        for maxW in 1...5 {
            for kind in 0...2 {
                for bc in 1...4 {
                    for i in 0..<60 {
                        let r = ssRound(pegs: n, maxW: maxW, kind: kind, benchCount: bc, base: i * 10)
                        let occupied = Set(r.fixed.map(\.peg))
                        if occupied.count != r.fixed.count { return "stacked pegs" }
                        var ways = 0
                        for b in r.bench {
                            for p in -n...n where p != 0 && !occupied.contains(p) && r.torque + b.w * p == 0 {
                                ways += 1
                                if b.id != r.answerID || p != r.answerPeg { return "second answer \(b.w)@\(p)" }
                            }
                        }
                        if ways != 1 { return "n\(n) w\(maxW) k\(kind): \(ways) answers" }
                        if r.torque == 0 { return "already balanced" }
                        if r.fixed.contains(where: { abs($0.peg) > n || $0.w > max(maxW, 5) }) { return "out of range" }
                    }
                }
            }
            // Two-weight rounds: the stored placement really balances, on free distinct pegs.
            for i in 0..<200 {
                let r = ssPairRound(pegs: n, maxW: 2 + i % 4, base: i * 10)
                let occupied = Set(r.fixed.map(\.peg))
                if occupied.count != r.fixed.count { return "pair: stacked pegs" }
                if r.bench.count != 2 || r.answer2.count != 2 { return "pair: bench" }
                let pegs = Array(r.answer2.values)
                if Set(pegs).count != 2 || pegs.contains(where: { $0 == 0 || abs($0) > n || occupied.contains($0) }) { return "pair: bad pegs" }
                let t = r.torque + r.bench.reduce(0) { $0 + $1.w * (r.answer2[$1.id] ?? 0) }
                if t != 0 { return "pair: stored answer doesn't balance" }
                if r.torque == 0 { return "pair: already balanced" }
            }
        }
    }
    return nil
}
#endif

// MARK: Model

@MainActor
private final class SeesawModel: ArcadeModel {
    enum Stage { case waiting, balanced, slam, fix }
    @Published var round = SSRound()
    @Published var placed: [SSWeight] = []  // the bench weights the child put on the beam
    @Published var stage: Stage = .waiting
    @Published var hover: (id: Int, peg: Int)?   // a weight held over a peg (drives the lean hint)
    @Published var selected: Int?           // tap-to-select on the bench
    @Published var roundID = 0
    @Published var cheers = 0
    @Published var thuds = 0
    private let clock = VesRunClock()
    #if DEBUG
    private static let checked: Bool = {
        let bad = LudusDice.quietly { ssSelfCheck() }
        if ProcessInfo.processInfo.environment["LUDUS_SELFCHECK"] != nil {
            print("SELFCHECK seesaw: \(bad ?? "OK")")
        }
        if let bad { assertionFailure("Seesaw self-check: \(bad)") }
        return true
    }()
    #endif

    init() {
        super.init(key: GameID.seesaw.rawValue)
        #if DEBUG
        _ = SeesawModel.checked
        #endif
    }

    /// About 75 s a level for a child: ~6 s a balance at I → 11–15 s by VI (two weights): 10, then 7 from IV (60–100 s).
    override func perLevel(_ level: Int) -> Int { level <= 3 ? 10 : 7 }

    /// How strongly the beam leans while a weight hovers (full until d≈3 → 0 by d≈5).
    var hint: Double { ramp(1, 0, from: 3, to: 5) }
    var showNumbers: Double { ramp(0, 1, from: 1.8, to: 2.6) }
    /// The per-side "weight × peg" tally: arrives with the numbers, gone by d≈6.2.
    var tallyAlpha: Double { showNumbers * ramp(1, 0, from: 4.8, to: 6.2) }
    /// Owl's line (a hoot on a balance, a gasp on a bump) — bumps `owlBeat` so she hops.
    @Published var owlSays: String?
    @Published var owlBeat = 0

    override func onBegin() {
        clock.reset()
        newRound()
    }

    private func newRound() {
        roundID += 1
        let n = rampInt(3, 6, to: 7)
        let maxW = rampInt(1, 5, from: 1.3, to: 6.5)
        let kind = maxW == 1 ? 0 : tier([1, 3.5, 6, 7])
        let bench = rampInt(1, 4, from: 2.4, to: 8)
        round = kind == 3 ? ssPairRound(pegs: n, maxW: maxW, base: roundID * 100)
                          : ssRound(pegs: n, maxW: maxW, kind: kind, benchCount: bench, base: roundID * 100)
        placed = []; hover = nil; stage = .waiting; owlSays = nil
        selected = round.bench.count == 1 ? round.bench[0].id : nil
        LibraryVoice.say(ask)
    }

    /// The round's question (shown and said).
    var ask: String {
        if round.needs == 2 { return placed.isEmpty ? "Use BOTH weights — make it balance!" : "Now the other one!" }
        if d < 2.5 { return "Make it balance!" }
        return round.bench.count > 1 ? "Which weight, which peg?" : "Which peg balances it?"
    }

    /// Net turning effect (positive = right side down).
    var torque: Int {
        round.torque + placed.reduce(0) { $0 + $1.w * $1.peg }
    }

    /// The beam angle (degrees) the scene should show right now.
    var angle: Double {
        func tilt(_ t: Int) -> Double { max(-14, min(14, Double(t) * 2.2 + (t == 0 ? 0 : (t > 0 ? 5 : -5)))) }
        switch stage {
        case .waiting:
            guard let h = hover, let w = round.bench.first(where: { $0.id == h.id }) else { return 0 }
            return tilt(torque + w.w * h.peg) * hint * 0.6
        case .balanced: return 0
        case .slam: return tilt(torque)
        case .fix: return 0
        }
    }

    func isFree(_ peg: Int) -> Bool {
        peg != 0 && abs(peg) <= round.pegs && !round.fixed.contains { $0.peg == peg } && !placed.contains { $0.peg == peg }
    }

    /// Turning terms on one side (−1 left, +1 right): fixed weights, the ones placed, and — while
    /// the lean hint is on — the weight hovering over a peg.
    func tally(side: Int) -> [(w: Int, p: Int)] {
        var all = round.fixed.map { ($0.w, $0.peg) } + placed.map { ($0.w, $0.peg) }
        if stage == .waiting, hint > 0.05, let h = hover, let w = round.bench.first(where: { $0.id == h.id }) {
            all.append((w.w, h.peg))
        }
        return all.filter { $0.1 * side > 0 }.map { (w: $0.0, p: abs($0.1)) }.sorted { $0.p > $1.p }
    }

    /// Take a placed weight back to the bench (two-weight rounds, before the second goes on).
    func unplace(_ id: Int) {
        guard phase == .playing, stage == .waiting, round.needs == 2 else { return }
        Sfx.play(.tick)
        withAnimation(.spring(response: 0.3, dampingFraction: 0.7)) { placed.removeAll { $0.id == id } }
    }

    /// Put bench weight `id` on `peg` (a drag's drop, a tap on a peg, and the bot all land here).
    func place(_ id: Int, on peg: Int) {
        guard phase == .playing, stage == .waiting, isFree(peg), !placed.contains(where: { $0.id == id }),
              var w = round.bench.first(where: { $0.id == id }) else { return }
        hover = nil
        w.peg = peg
        Sfx.play(.thud)
        withAnimation(.spring(response: 0.3, dampingFraction: 0.7)) { placed.append(w) }
        if placed.count < round.needs {
            // The prop holds the beam until both are on.
            selected = round.bench.first { b in !placed.contains { $0.id == b.id } }?.id
            LibraryVoice.say(ask)
            return
        }
        if torque == 0 {
            withAnimation(.spring(response: 0.7, dampingFraction: 0.35)) { stage = .balanced }
            cheers += 1
            owlSays = ["Hoo-ray!", "Hoo hoo! Balanced!", "Wise work!"][roundID % 3]; owlBeat += 1
            Sfx.play(.sparkle)
            hit()
            clock.after(1.6) { self.next() }
        } else {
            clock.after(0.25) {
                withAnimation(.spring(response: 0.45, dampingFraction: 0.5)) { self.stage = .slam }
                self.thuds += 1
                self.owlSays = "Hoo! It tipped!"; self.owlBeat += 1
                Sfx.play(.thud)
                Haptics.tap(1)
            }
            let last = miss(delay: 3.0)
            clock.after(1.4) {
                // The right weight slides onto the right peg and the beam rises level.
                let fix: [SSWeight]
                if self.round.needs == 2 {
                    fix = self.round.bench.map { var x = $0; x.peg = self.round.answer2[$0.id] ?? 1; return x }
                } else {
                    guard let right = self.round.bench.first(where: { $0.id == self.round.answerID }) else { return }
                    var r = right; r.peg = self.round.answerPeg
                    fix = [r]
                }
                Sfx.play(.whoosh)
                self.owlSays = "Like this!"
                withAnimation(.spring(response: 0.8, dampingFraction: 0.6)) {
                    self.placed = fix
                    self.stage = .fix
                }
            }
            if !last { clock.after(3.2) { self.next() } }
        }
    }

    private func next() {
        guard phase == .playing else { return }
        withAnimation(.easeInOut(duration: 0.4)) { newRound() }
    }

    override func botAct(correct: Bool) {
        guard stage == .waiting else { return }
        if round.needs == 2 {
            if !correct, placed.isEmpty, round.bench.count == 2 {
                // A wrong plan: both weights on the side that is already down.
                let side = round.torque > 0 ? 1 : -1
                let pegs = (1...round.pegs).map { $0 * side }.filter(isFree)
                if pegs.count >= 2 { place(round.bench[0].id, on: pegs[0]); place(round.bench[1].id, on: pegs[1]); return }
            }
            // Clear anything placed off-plan, then follow the stored balancing placement.
            for p in placed where round.answer2[p.id] != p.peg { unplace(p.id) }
            if let b = round.bench.first(where: { b in !placed.contains { $0.id == b.id } }), let p = round.answer2[b.id] {
                place(b.id, on: p)
            }
            return
        }
        if correct { place(round.answerID, on: round.answerPeg); return }
        // A wrong move: about half the time the answer weight on a wrong free peg, else a wrong
        // weight (on any free peg) — never a placement that happens to balance.
        let free = (-round.pegs...round.pegs).filter(isFree)
        let moves = round.bench.flatMap { b in free.map { (b, $0) } }.filter { round.torque + $0.0.w * $0.1 != 0 }
        let rightWeight = moves.filter { $0.0.id == round.answerID }, wrongWeight = moves.filter { $0.0.id != round.answerID }
        let pool = wrongWeight.isEmpty || (!rightWeight.isEmpty && LudusDice.botCoin()) ? rightWeight : wrongWeight
        if let (b, p) = pool.botPick() { place(b.id, on: p) }
    }
}

// MARK: Views

struct SeesawView: View {
    let onClose: () -> Void
    @StateObject private var model = SeesawModel()

    var body: some View {
        ArcadeShell(model: model,
                    spec: GameID.seesaw.spec ?? GameSpec(title: "Archimedes' Seesaw", mechanic: "", premise: "", game: .seesaw),
                    accent: Lu.tangerine, onClose: onClose,
                    backdrop: { SeesawGarden(paused: model.phase != .playing) }) {
            SeesawPlay(model: model)
        }
    }
}

private let ssSpace = "seesaw"

private struct SeesawPlay: View {
    @ObservedObject var model: SeesawModel
    @State private var drag: (id: Int, at: CGPoint)?

    var body: some View {
        GeometryReader { g in
            let W = g.size.width, H = g.size.height
            let beamW = min(W - 24, 560)
            let n = model.round.pegs
            let gap = beamW / 2 / (CGFloat(n) + 0.55)
            // The beam sits at a fixed height on the SCREEN (the garden behind it is laid out
            // full-screen, the play area inside the safe area), so its tallies always clear the
            // terrace's mosaic band.
            let top = g.frame(in: .global).minY
            let fullH = LudusStage<EmptyView>.screen.height
            let pivot = CGPoint(x: W / 2, y: W < 600 ? fullH * 0.58 - top : H * 0.6)
            let blockW = min(54, gap * 0.9)
            ZStack {
                // Prompt
                HStack(spacing: 8) {
                    if model.stage == .waiting { LibrarySpeakerButton(size: 34) { LibraryVoice.say(model.ask) } }
                    Text(prompt).font(luSerif(22, .black)).foregroundStyle(Color(hex: 0x3b2410))
                        .multilineTextAlignment(.center).lineLimit(2).minimumScaleFactor(0.7)
                }
                // Swap the words at once: a cross-fade printed two prompts on top of each other.
                .transaction { $0.animation = nil }
                .padding(.horizontal, 18).padding(.vertical, 8)
                .background(Capsule().fill(Color(hex: 0xf7ecd0).opacity(0.92))
                    .overlay(Capsule().stroke(Color(hex: 0xb08a4a), lineWidth: 2)))
                .position(x: W / 2, y: 92)

                // Pivot (stone wedge) — drawn under the beam.
                PivotStone().fill(LinearGradient(colors: [Color(hex: 0xb9b2a4), Color(hex: 0x7d766a)], startPoint: .top, endPoint: .bottom))
                    .overlay(PivotStone().stroke(Color(hex: 0x5c564c), lineWidth: 2))
                    .frame(width: 92, height: 96)
                    .position(x: pivot.x, y: pivot.y + 50)

                // The beam + everything on it, rotating about the pivot.
                beam(width: beamW, gap: gap, blockW: blockW)
                    .frame(width: beamW, height: 260)
                    .rotationEffect(.degrees(model.angle), anchor: UnitPoint(x: 0.5, y: 230.0 / 260.0))
                    .position(x: pivot.x, y: pivot.y - 230 + 130)
                    .animation(model.stage == .waiting ? .spring(response: 0.5, dampingFraction: 0.55) : nil, value: model.angle)
                    .modifier(VesShake(amount: 3, shakes: 4, beats: CGFloat(model.thuds)))
                    .animation(.linear(duration: 0.35), value: model.thuds)

                VesBurst(trigger: model.cheers, emojis: ["✨", "⭐️", "⚖️", "💛"], radius: 140, size: 30)
                    .position(x: pivot.x, y: pivot.y - 40)

                // The running tally under each end of the beam: weight × peg, added up.
                if model.tallyAlpha > 0.01 {
                    ForEach([-1, 1], id: \.self) { side in
                        TallyPill(terms: model.tally(side: side), lit: model.stage == .balanced || model.stage == .fix)
                            .opacity(model.tallyAlpha)
                            // (Lower while the beam is tipped: its low end would run through the pill.)
                            .position(x: pivot.x + CGFloat(side) * beamW * 0.29, y: pivot.y + (abs(model.angle) > 3 ? 72 : 40))
                    }
                }

                // Minerva's owl stands on the terrace and watches the beam (and the weight you carry).
                SeesawOwl(mood: model.stage == .balanced ? .cheer : (model.stage == .slam || model.stage == .fix ? .shock : .watch),
                          lean: model.angle,
                          look: drag.map { max(-1, min(1, ($0.at.x - (W - 52)) / 160)) } ?? 0,
                          beat: model.owlBeat)
                    .frame(width: 64, height: 70)
                    .overlay(alignment: .bottomTrailing) {
                        if let line = model.owlSays {
                            VesBubble(text: line, hex: 0xfff6e0)
                                .fixedSize()
                                .scaleEffect(0.78, anchor: .topTrailing)
                                .offset(x: -2, y: 48)
                                .transition(.scale(scale: 0.4, anchor: .bottomTrailing).combined(with: .opacity))
                        }
                    }
                    .animation(.spring(response: 0.3, dampingFraction: 0.6), value: model.owlSays)
                    .position(x: W - 52, y: pivot.y + 84)

                // Bench of weights
                bench(width: W, y: H - 110, blockW: min(56, max(44, blockW * 1.1)), pivot: pivot, gap: gap)
                // The weight in the hand (it hangs just above the finger so it isn't hidden).
                if let d = drag, let w = model.round.bench.first(where: { $0.id == d.id }) {
                    WeightStack(w: w.w, blockW: blockW, tint: Lu.tangerine, glow: true)
                        .position(x: d.at.x, y: d.at.y - stackH(w.w, blockW) / 2 - 24)
                        .allowsHitTesting(false)
                }
            }
            .coordinateSpace(name: ssSpace)
            .onChange(of: drag?.at) { _ in
                guard let d = drag else { model.hover = nil; return }
                let p = pegAt(d.at, pivot: pivot, gap: gap)
                if let p, model.isFree(p) { if model.hover?.peg != p || model.hover?.id != d.id { model.hover = (d.id, p); Sfx.play(.tick, volume: 0.4) } }
                else if model.hover != nil { model.hover = nil }
            }
        }
    }

    private var prompt: String {
        switch model.stage {
        case .waiting: return model.ask
        case .balanced: return ["Balanced! ⚖️", "Perfect balance!", "Aequilibrium!"][model.roundID % 3]
        case .slam: return "Bump! It tipped over"
        case .fix: return explain
        }
    }

    /// After a miss: why the right peg balances (weight × distance on each side).
    private var explain: String {
        let r = model.round
        if r.needs == 2 {
            let each = model.tally(side: 1).reduce(0) { $0 + $1.w * $1.p }
            return "Like this: weight × peg = \(each) on each side"
        }
        let a = r.bench.first { $0.id == r.answerID }?.w ?? 1
        if r.fixed.count == 1, r.fixed[0].w == a { return "Same weight, same distance!" }
        let s = r.answerPeg > 0 ? 1 : -1
        let each = r.fixed.filter { $0.peg * s > 0 }.reduce(a * abs(r.answerPeg)) { $0 + $1.w * abs($1.peg) }
        return "\(a) on peg \(abs(r.answerPeg)): weight × distance = \(each) on each side"
    }

    /// The signed peg nearest to a point (nil if far from the beam).
    private func pegAt(_ p: CGPoint, pivot: CGPoint, gap: CGFloat) -> Int? {
        guard p.y > pivot.y - 230, p.y < pivot.y + 60 else { return nil }
        let x = (p.x - pivot.x) / gap
        let k = Int(x.rounded())
        guard k != 0, abs(k) <= model.round.pegs else { return nil }
        return k
    }

    @ViewBuilder
    private func beam(width: CGFloat, gap: CGFloat, blockW: CGFloat) -> some View {
        let n = model.round.pegs
        let beamY: CGFloat = 230
        ZStack {
            // Oak plank
            RoundedRectangle(cornerRadius: 7)
                .fill(LinearGradient(colors: [Color(hex: 0xc58b4e), Color(hex: 0x8a5528)], startPoint: .top, endPoint: .bottom))
                .overlay(RoundedRectangle(cornerRadius: 7).stroke(Color(hex: 0x5a3416), lineWidth: 2))
                .overlay(HStack(spacing: 40) { ForEach(0..<8, id: \.self) { _ in Capsule().fill(Color(hex: 0x7a4820).opacity(0.35)).frame(width: 26, height: 2) } })
                .frame(width: width, height: 18)
                .position(x: width / 2, y: beamY)
            // Bronze pivot pin
            Circle().fill(Color(hex: Lu.gold)).overlay(Circle().stroke(Color(hex: 0x7a5a16), lineWidth: 2))
                .frame(width: 16, height: 16).position(x: width / 2, y: beamY)
            // Pegs
            ForEach(Array((-n...n).filter { $0 != 0 }), id: \.self) { p in
                let x = width / 2 + CGFloat(p) * gap
                let hovering = model.hover?.peg == p
                let showFix = model.stage == .fix && (model.round.needs == 2 ? model.round.answer2.values.contains(p) : p == model.round.answerPeg)
                ZStack {
                    Capsule().fill(Color(hex: hovering || showFix ? Lu.gold : 0x4a2c12))
                        .frame(width: hovering ? 12 : 8, height: 14)
                    Text("\(abs(p))").font(luFont(13, .heavy)).foregroundStyle(Color(hex: 0xfff4dc))
                        .offset(y: 22).opacity(model.showNumbers)
                    // The right peg shown after a miss: a ✓, not only the gold.
                    if showFix { AnswerMark(verdict: .right, size: 20).offset(y: -22) }
                }
                .position(x: x, y: beamY - 12)
                .onTapGesture { if let s = model.selected { model.place(s, on: p) } }
                .accessibilityElement(children: .ignore)
                .accessibilityLabel("Peg \(abs(p)) on the \(p < 0 ? "left" : "right")")
                .accessibilityAddTraits(.isButton)
                .accessibilityHint("Double-tap to put the weight here")
            }
            // Weights on the beam
            ForEach(model.round.fixed) { w in
                WeightStack(w: w.w, blockW: blockW, tint: 0x8d6f53)
                    .position(x: width / 2 + CGFloat(w.peg) * gap, y: beamY - 9 - stackH(w.w, blockW) / 2)
            }
            ForEach(model.placed) { w in
                WeightStack(w: w.w, blockW: blockW, tint: Lu.tangerine, glow: model.stage == .fix || model.stage == .balanced)
                    .position(x: width / 2 + CGFloat(w.peg) * gap, y: beamY - 9 - stackH(w.w, blockW) / 2)
                    .transition(.scale.combined(with: .opacity))
                    .onTapGesture { model.unplace(w.id) }
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel("\(w.w) weight on peg \(abs(w.peg)) \(w.peg < 0 ? "left" : "right")")
                    .accessibilityAddTraits(.isButton)
                    .accessibilityHint("Double-tap to take it off")
            }
        }
    }

    private func stackH(_ w: Int, _ bw: CGFloat) -> CGFloat { CGFloat(w) * bw * 0.5 + 7 }

    private func bench(width: CGFloat, y: CGFloat, blockW: CGFloat, pivot: CGPoint, gap: CGFloat) -> some View {
        let items = model.round.bench
        return ZStack {
            // Stone bench
            RoundedRectangle(cornerRadius: 14)
                .fill(LinearGradient(colors: [Color(hex: 0xe6dccb), Color(hex: 0xb9ad97)], startPoint: .top, endPoint: .bottom))
                .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(hex: 0x8a7e69), lineWidth: 2))
                .frame(width: width - 28, height: 40)
                .position(x: width / 2, y: y + 48)
            HStack(spacing: 18) {
                ForEach(items) { w in
                    let used = model.placed.contains { $0.id == w.id }
                    let isDragging = drag?.id == w.id
                    WeightStack(w: w.w, blockW: blockW, tint: Lu.tangerine, glow: model.selected == w.id && items.count > 1)
                        .frame(minWidth: 64, minHeight: 92, alignment: .bottom)
                        .contentShape(Rectangle())
                        .opacity(used || isDragging ? 0 : 1)
                        .accessibilityElement(children: .ignore)
                        .accessibilityLabel("\(w.w) weight")
                        .accessibilityAddTraits(model.selected == w.id ? [.isButton, .isSelected] : .isButton)
                        .accessibilityHint("Double-tap to pick it up, then choose a peg")
                        .accessibilityAction { if model.stage == .waiting && !used { model.selected = w.id; Sfx.play(.tick) } }
                        .accessibilityHidden(used)
                        .gesture(
                            DragGesture(minimumDistance: 0, coordinateSpace: .named(ssSpace))
                                .onChanged { v in
                                    guard model.stage == .waiting, !used else { return }
                                    if hypot(v.translation.width, v.translation.height) > 6 {
                                        drag = (w.id, v.location)
                                    }
                                }
                                .onEnded { v in
                                    defer { withAnimation(.spring(response: 0.4, dampingFraction: 0.6)) { drag = nil }; model.hover = nil }
                                    guard model.stage == .waiting, !used else { return }
                                    if hypot(v.translation.width, v.translation.height) < 8 {
                                        model.selected = w.id; Sfx.play(.tick)
                                        return
                                    }
                                    if let p = pegAt(v.location, pivot: pivot, gap: gap), model.isFree(p) {
                                        model.place(w.id, on: p)
                                    }
                                }
                        )
                }
            }
            .position(x: width / 2, y: y)
        }
    }
}

/// A little drawn owl: watches (tilting its head with the beam), cheers (wings up), or gasps.
private struct SeesawOwl: View {
    enum Mood { case watch, cheer, shock }
    let mood: Mood
    let lean: Double
    var look: CGFloat = 0          // −1…1: where her eyes follow (the weight in your hand)
    var beat = 0                   // bumps → she hops
    @State private var hop: CGFloat = 0
    var body: some View {
        let brown = Color(hex: 0x8a5a34), light = Color(hex: 0xe9cfa4)
        ZStack {
            // wings
            Ellipse().fill(Color(hex: 0x6e4424)).frame(width: 20, height: 34)
                .rotationEffect(.degrees(mood == .cheer ? 60 : 10), anchor: .top).position(x: 12, y: 40)
            Ellipse().fill(Color(hex: 0x6e4424)).frame(width: 20, height: 34)
                .rotationEffect(.degrees(mood == .cheer ? -60 : -10), anchor: .top).position(x: 52, y: 40)
            // body
            Ellipse().fill(brown).frame(width: 46, height: 52).position(x: 32, y: 42)
            Ellipse().fill(light).frame(width: 28, height: 32).position(x: 32, y: 48)
            // head
            ZStack {
                Ellipse().fill(brown).frame(width: 48, height: 36)
                // ear tufts
                Triangle().fill(brown).frame(width: 12, height: 12).offset(x: -16, y: -18)
                Triangle().fill(brown).frame(width: 12, height: 12).offset(x: 16, y: -18)
                ForEach([-11.0, 11.0], id: \.self) { x in
                    ZStack {
                        Circle().fill(.white).frame(width: mood == .shock ? 19 : 16)
                        if mood == .cheer {
                            Capsule().fill(Color(hex: 0x2a1a10)).frame(width: 10, height: 3).offset(y: 1)
                        } else {
                            Circle().fill(Color(hex: 0x2a1a10)).frame(width: mood == .shock ? 6 : 8)
                                .offset(x: look * 3.5)
                        }
                    }
                    .offset(x: x, y: -1)
                }
                Triangle().fill(Color(hex: 0xf0a030)).frame(width: 8, height: 7).rotationEffect(.degrees(180)).offset(y: 10)
            }
            .rotationEffect(.degrees(lean * 1.5))
            .position(x: 32, y: 18)
            // feet
            HStack(spacing: 8) { Capsule().fill(Color(hex: 0xf0a030)).frame(width: 8, height: 5); Capsule().fill(Color(hex: 0xf0a030)).frame(width: 8, height: 5) }
                .position(x: 32, y: 68)
        }
        .frame(width: 64, height: 70)
        // ruffled feathers on a bump
        .overlay {
            if mood == .shock {
                ForEach(0..<3, id: \.self) { i in
                    Capsule().fill(Color(hex: 0x6e4424)).frame(width: 3, height: 9)
                        .rotationEffect(.degrees(Double(i - 1) * 30))
                        .offset(x: CGFloat(i - 1) * 10, y: -40)
                }
            }
        }
        .offset(y: -hop)
        .animation(.spring(response: 0.3, dampingFraction: 0.5), value: mood)
        .animation(.easeOut(duration: 0.15), value: look)
        .onChange(of: beat) { _ in
            guard !LudusMotion.reduced else { return }   // Reduce Motion: no hop
            let jumps = mood == .cheer ? 2 : 1
            for i in 0..<jumps {
                DispatchQueue.main.asyncAfter(deadline: .now() + Double(i) * 0.32) {
                    withAnimation(.easeOut(duration: 0.14)) { hop = mood == .cheer ? 14 : 6 }
                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.15) {
                        withAnimation(.easeIn(duration: 0.14)) { hop = 0 }
                    }
                }
            }
        }
    }
}

/// One side's turning total: "2×3 + 1×4 = 10" (weight × peg, added up); "0" on an empty side.
private struct TallyPill: View {
    let terms: [(w: Int, p: Int)]
    let lit: Bool
    var body: some View {
        let total = terms.reduce(0) { $0 + $1.w * $1.p }
        let text = terms.isEmpty ? "0"
            : terms.map { "\($0.w)×\($0.p)" }.joined(separator: " + ") + " = \(total)"
        // Balanced: a ✓ too, not only the green.
        Text(lit ? text + " ✓" : text)
            .font(luFont(15, .black)).monospacedDigit()
            .foregroundStyle(Color(hex: 0x3b2410))
            .lineLimit(1).minimumScaleFactor(0.75)
            .padding(.horizontal, 10).padding(.vertical, 4)
            .background(Capsule().fill(Color(hex: lit ? 0xd6f5c8 : 0xf7ecd0).opacity(0.94))
                .overlay(Capsule().stroke(Color(hex: lit ? Lu.mint : 0xb08a4a), lineWidth: 2)))
            .frame(maxWidth: 160)
            .animation(nil, value: text)
    }
}

private struct Triangle: Shape {
    func path(in r: CGRect) -> Path {
        Path { p in
            p.move(to: CGPoint(x: r.midX, y: r.minY)); p.addLine(to: CGPoint(x: r.maxX, y: r.maxY))
            p.addLine(to: CGPoint(x: r.minX, y: r.maxY)); p.closeSubpath()
        }
    }
}

/// A stack of bronze blocks (one per unit of weight), with its number on the top block.
private struct WeightStack: View {
    let w: Int
    let blockW: CGFloat
    var tint: UInt = Lu.tangerine
    var glow = false
    var body: some View {
        let h = blockW * 0.5
        VStack(spacing: 0) {
            // little lifting ring
            Circle().stroke(Color(hex: 0x5a3a1a), lineWidth: 2.5).frame(width: 10, height: 10).padding(.bottom, -3)
            ForEach(0..<w, id: \.self) { i in
                ZStack {
                    RoundedRectangle(cornerRadius: 4)
                        .fill(LinearGradient(colors: [luShade(tint, 40), Color(hex: tint), luShade(tint, -50)], startPoint: .top, endPoint: .bottom))
                        .overlay(RoundedRectangle(cornerRadius: 4).stroke(luShade(tint, -90), lineWidth: 1.5))
                    if i == 0 {
                        Text("\(w)").font(luFont(min(15, h * 0.85), .black)).foregroundStyle(Color(hex: 0x2a1606))
                    }
                }
                .frame(width: blockW, height: h)
            }
        }
        .shadow(color: glow ? Color(hex: Lu.gold).opacity(0.9) : .black.opacity(0.25), radius: glow ? 10 : 2, y: glow ? 0 : 2)
    }
}

private struct PivotStone: Shape {
    func path(in r: CGRect) -> Path {
        Path { p in
            p.move(to: CGPoint(x: r.midX - 8, y: r.minY))
            p.addLine(to: CGPoint(x: r.midX + 8, y: r.minY))
            p.addLine(to: CGPoint(x: r.maxX, y: r.maxY))
            p.addLine(to: CGPoint(x: r.minX, y: r.maxY))
            p.closeSubpath()
        }
    }
}

/// The garden: a warm sky, Vesuvius smoking on the horizon, a colonnade and a mosaic terrace.
private struct SeesawGarden: View {
    var paused = false
    var body: some View {
        GeometryReader { g in
            let W = g.size.width, H = g.size.height
            ZStack {
                LinearGradient(colors: [Color(hex: 0x7cc3ea), Color(hex: 0xcfe9f2), Color(hex: 0xf6e3bf)], startPoint: .top, endPoint: .bottom)
                Circle().fill(Color(hex: 0xfff2b0)).frame(width: 70, height: 70).blur(radius: 1)
                    .shadow(color: Color(hex: 0xffe680), radius: 30).position(x: W * 0.82, y: H * 0.12)
                VesMountain(smoke: true, paused: paused)
                    .frame(width: W * 0.9, height: H * 0.24)
                    .position(x: W * 0.36, y: H * 0.36)
                // distant cypress trees
                ForEach(0..<5, id: \.self) { i in
                    Capsule().fill(Color(hex: 0x3e6b3a)).frame(width: 14, height: 54 + CGFloat(i % 2) * 14)
                        .position(x: W * (0.58 + CGFloat(i) * 0.09), y: H * 0.44 - CGFloat(i % 2) * 7)
                }
                // garden lawn + terrace
                Rectangle().fill(LinearGradient(colors: [Color(hex: 0x8fbf6a), Color(hex: 0x6a9a4c)], startPoint: .top, endPoint: .bottom))
                    .frame(height: H * 0.18).position(x: W / 2, y: H * 0.56)
                Rectangle().fill(Color(hex: 0xe9dcc2)).frame(height: H * 0.38).position(x: W / 2, y: H * 0.84)
                // terrace flagstones in perspective
                Path { p in
                    let top = H * 0.66
                    for i in 0...10 { let x = W * CGFloat(i) / 10; p.move(to: CGPoint(x: x, y: top)); p.addLine(to: CGPoint(x: W / 2 + (x - W / 2) * 1.8, y: H)) }
                    var y = top; var step: CGFloat = 16
                    while y < H { p.move(to: CGPoint(x: 0, y: y)); p.addLine(to: CGPoint(x: W, y: y)); y += step; step *= 1.35 }
                }
                .stroke(Color(hex: 0xc9b896), lineWidth: 1.5)
                VesMosaicBand().frame(height: 14).position(x: W / 2, y: H * 0.66)
                // colonnade at the sides (sideways on a tablet, flanking the play column instead of
                // standing under the HUD rails at the screen's edges)
                let off = W > H ? min(W * 0.45, ArcadeLayout.columnWidth / 2 + 40) : W * 0.45
                ForEach([-1.0, 1.0], id: \.self) { s in
                    VesColumn().frame(width: 34, height: H * 0.5).position(x: W / 2 + s * off, y: H * 0.42)
                }
            }
        }
    }
}
