import SwiftUI

// MARK: - Rana's Editor  (Word Wizards · build sentences, capitals, punctuation, idioms)
//
// Rana the frog hops home across the river on a sentence — and she is an editor: the stones must
// make a RIGHT sentence. Tap stones on the bank; each one that fits splashes into the river as
// the next stepping stone and Rana hops on. Capitals, commas and end marks are stones like the
// words (the first stone is never capitalised for you), and sound-alike or apostrophe stones
// compete (their/there/they're, its/it's, dog's/dogs). Any order that makes a right sentence about
// the picture is accepted (each item lists them; LUDUS_SELFCHECK proves the list complete against
// a little grammar — see WordBridgeContent.swift). A miss shows the corrected sentence with the
// fixed stone highlighted and a one-line rule; the right stone glows and drops in.
// Tapping a bank stone always says it — hearing is free.
//
// Continuous difficulty (GameKit `d`); content kinds fade in via `tier` and stay as review:
//   hear         I    a picture + the sentence spoken, 3–4 big stones, end mark laid  (d 1)
//   picture      III  no read-aloud: build a sentence about the picture, . or ?       (2.5)
//   capitals          The/the, Rome/rome, I/i stones; . ? ! by meaning               (3.3)
//   commas       V    lists ("eggs, milk, and bread"), opening words, names called   (4.6)
//   apostrophes       its/it's, dog's/dogs, their/there/they're, to/two/too…         (5.8)
//   fix          VII  a laid sentence with 1–2 wrong stones: tap one, swap it          (7)
//   idiom        IX   meaning → build the saying, or saying → build its meaning       (8)
//   join              two short sentences → one with and / but / because              (9)
// Faint "ghost" words in the river fade out between d 1.3 and 1.8 (hear only).

private struct WBStone: Identifiable, Hashable {
    let id: Int
    let text: String
}

/// How a stone is said aloud when tapped.
private func wbSpoken(_ t: String) -> String {
    switch t {
    case ".": return "period"
    case "?": return "question mark"
    case "!": return "exclamation point"
    case ",": return "comma"
    default: return t
    }
}

// MARK: - Model

@MainActor
private final class BridgeModel: ArcadeModel {
    @Published var item = wbItems[0]
    @Published var pile: [WBStone] = []
    @Published var placed: [WBStone] = []    // build: laid so far · fix: the whole sentence in the river
    @Published var sinking: WBStone?
    @Published var sinkSlot = 0
    @Published var glow: Int?                // a bank stone glowing: the right one after a miss
    @Published var frogAt = -1               // index of the stone Rana stands on; -1 = start pad
    @Published var home = false              // Rana reached the far bank
    @Published var roundID = 0
    @Published var busy = false
    @Published var lesson: String?           // the corrected sentence, the fixed stone *marked*
    @Published var lessonRule: String?       // …and the one-line rule
    @Published var ghost = false
    @Published var nod = 0                   // bumps on a wrong stone (Rana shakes her head)
    @Published var wobble: Int?              // a stone tapped too early (or a right one in fix mode)
    @Published var selected: Int?            // fix: the river slot picked to swap
    @Published var mended: Set<Int> = []     // fix: slots already put right
    @Published var nudge = false             // fix: "tap the wrong stone first"
    private var found: Set<Int> = []         // fix: mistakes already spotted (each pays once)

    private var gen = 0
    private var recent: [String] = []

    init() {
        super.init(key: GameID.wordBridge.rawValue)
        #if DEBUG
        if ProcessInfo.processInfo.environment["LUDUS_SELFCHECK"] != nil {
            DispatchQueue.global(qos: .utility).async {
                let t0 = Date()
                let out = wbSelfCheck(wbItems)
                let bad = out.dropLast()
                print("BRIDGE SELFCHECK: \(bad.isEmpty ? "OK" : "\(bad.count) PROBLEMS") \(out.last ?? "") in \(Int(Date().timeIntervalSince(t0)))s")
                bad.forEach { print("BRIDGE SELFCHECK ✗ \($0)") }
            }
        }
        #endif
    }

    /// About 75 s a level for a child: ~3 s a word at I → 4 s by VI: 15 at I (45 s), then 20 (~70–80 s).
    override func perLevel(_ level: Int) -> Int { level == 1 ? 15 : 20 }

    var isFix: Bool { item.kind == .fix }
    var markGiven: Bool { item.kind == .hear }
    private var laid: [String] { placed.map(\.text) }

    /// The accepted orders still open after the stones laid so far (hear: without the laid mark).
    private var open: [[String]] {
        let done = laid
        return item.orders.map { markGiven ? Array($0.dropLast()) : $0 }
            .filter { $0.count >= done.count && Array($0.prefix(done.count)) == done }
    }
    /// The sentence the river is laid out for: the first order still open (fix: the river itself).
    var target: [String] {
        if isFix { return laid }
        return (open.first.map { markGiven ? $0 + [item.orders[0].last!] : $0 }) ?? item.orders[0]
    }
    var slots: Int { target.count }

    override func onBegin() { recent = []; next() }

    private func next() {
        gen += 1
        let k = WBKind(rawValue: tier(wbKindStarts)) ?? .hear
        var deck = wbItems.filter { $0.kind == k }
        if k == .hear {
            let most = rampInt(3, 4, from: 1, to: 1.8)
            deck = deck.filter { $0.orders[0].count - 1 <= most }
        }
        let fresh = deck.filter { !recent.contains($0.id) }
        item = (fresh.isEmpty ? deck : fresh).randomElement()!
        recent = Array((recent + [item.id]).suffix(14))
        ghost = k == .hear && !chance(1, from: 1.3, to: 1.8)
        // The new round replaces the old one outright (no animated hand-over between sentences).
        var t = Transaction()
        t.disablesAnimations = true
        withTransaction(t) {
            var id = 0
            pile = item.pile.shuffled().map { s in id += 1; return WBStone(id: id, text: s) }
            placed = isFix ? item.shown.map { s in id += 1; return WBStone(id: id, text: s) } : []
            sinking = nil; wobble = nil; glow = nil; frogAt = -1; home = false; busy = false
            lesson = nil; lessonRule = nil; selected = nil; mended = []; nudge = false; found = []
            roundID += 1
        }
        let id = roundID
        say { [weak self] in if self?.roundID == id { self?.heardFor = id } }
    }

    /// The round whose sentence / cue has been said (the autoplayer waits for "hear" rounds).
    private var heardFor = -1
    override var botReady: Bool { item.kind != .hear || heardFor == roundID }

    /// I: the sentence itself; later only the cue (never the answer).
    func say(then done: (() -> Void)? = nil) {
        if item.kind == .hear {
            speak(item.orders[0], then: done)
        } else if !item.cue.isEmpty {
            LibraryVoice.say(item.cue, then: done)
        } else {
            done?()
        }
    }

    /// Says a whole sentence — with a lift for a question and real excitement for a "!".
    private func speak(_ stones: [String], then done: (() -> Void)? = nil) {
        let text = wbSentence(stones)
        if stones.last == "!" { LibraryVoice.say(text, rate: 0.5, pitch: 1.32, then: done) } else { LibraryVoice.say(text, rate: 0.42, then: done) }
    }

    private func later(_ t: Double, _ step: @escaping (BridgeModel) -> Void) {
        let g = gen
        DispatchQueue.main.asyncAfter(deadline: .now() + t) { [weak self] in
            guard let self, self.gen == g, self.phase == .playing else { return }
            step(self)
        }
    }

    // MARK: Build

    private func fits(_ text: String) -> Bool { open.contains { $0.count > laid.count && $0[laid.count] == text } }
    /// The stone the first open order wants next.
    private var rightText: String? { open.first { $0.count > laid.count }.map { $0[laid.count] } }
    private var rightNext: WBStone? { rightText.flatMap { r in pile.first { $0.text == r } } }
    private var complete: Bool { open.contains { $0.count == laid.count } }

    /// True if `text` is still to come in some open order (so a stone with it must stay on the bank).
    private func stillNeeded(_ text: String) -> Bool {
        let wanted = open.map { $0.dropFirst(laid.count).filter { $0 == text }.count }.max() ?? 0
        return pile.filter { $0.text == text }.count <= wanted
    }

    func tap(_ s: WBStone) {
        guard phase == .playing, !busy, pile.contains(s) else { return }
        if isFix { swapIn(s); return }
        if fits(s.text) { lay(s, scoring: true); return }
        busy = true
        let right = rightText ?? ""
        // A trap (or a spare mark) sinks for good. A stone of the sentence tapped too early only
        // wobbles and stays on the bank: it's needed later.
        if stillNeeded(s.text) {
            wobble = s.id
        } else {
            pile.removeAll { $0 == s }
            sinkSlot = placed.count; sinking = s
        }
        nod += 1
        Sfx.play(.thud, volume: 0.7)
        lesson = wbSentence(laid + [right], mark: laid.count) + (laid.count + 1 < target.count ? " …" : "")
        lessonRule = wbRule(wrong: s.text, right: right, pos: laid.count, item: item)
        miss(delay: 2.8)
        later(1.0) { m in
            m.sinking = nil; m.wobble = nil
            guard let r = m.rightNext else { return }
            m.glow = r.id
            m.later(1.1) { m in
                m.glow = nil
                if m.dying { return }
                m.lay(r, scoring: false)
                m.later(1.4) { m in if !m.home { m.lesson = nil; m.lessonRule = nil } }
            }
        }
    }

    private func lay(_ s: WBStone, scoring: Bool) {
        busy = true
        pile.removeAll { $0 == s }
        placed.append(s)
        Sfx.play(.thud)
        Haptics.tap(0.5)
        if scoring { hit() }
        later(0.25) { m in
            m.frogAt = m.placed.count - 1
            Sfx.play(.pop, volume: 0.5)
            if m.complete { m.later(0.45) { $0.finishSentence() } } else { m.busy = false }
        }
    }

    // MARK: Fix

    /// A river stone tapped (fix mode): a wrong one is picked up for swapping.
    func tapRiver(_ i: Int) {
        guard phase == .playing, !busy, isFix, placed.indices.contains(i) else { return }
        LibraryVoice.say(wbSpoken(placed[i].text))
        if item.fixes[i] != nil && !mended.contains(i) {
            nudge = false
            selected = i
            if found.insert(i).inserted { hit() }
            return
        }
        // A right stone: show the next real mistake, mended.
        busy = true
        wobble = placed[i].id
        nod += 1
        Sfx.play(.thud, volume: 0.7)
        guard let slot = item.fixes.keys.sorted().first(where: { !mended.contains($0) }) else { busy = false; return }
        showFix(slot, rule: "*\(placed[i].text)* is right. " + wbRule(wrong: item.shown[slot], right: item.fixes[slot]!, pos: slot, item: item))
        miss(delay: 2.8)
        later(1.0) { m in m.wobble = nil; m.autoMend(slot) }
    }

    private func swapIn(_ s: WBStone) {
        guard let slot = selected else {
            nudge = true; wobble = s.id
            later(0.6) { $0.wobble = nil }
            return
        }
        let right = item.fixes[slot]!
        if s.text == right {
            mend(slot, with: s, scoring: true)
            return
        }
        busy = true
        nod += 1
        Sfx.play(.thud, volume: 0.7)
        wobble = s.id
        showFix(slot, rule: wbRule(wrong: s.text, right: right, pos: slot, item: item))
        miss(delay: 2.8)
        later(1.0) { m in m.wobble = nil; m.autoMend(slot) }
    }

    private func showFix(_ slot: Int, rule: String) {
        var fixed = laid
        fixed[slot] = item.fixes[slot]!
        lesson = wbSentence(fixed, mark: slot)
        lessonRule = rule
    }

    private func autoMend(_ slot: Int) {
        guard let r = pile.first(where: { $0.text == item.fixes[slot] }) else { return }
        selected = slot
        glow = r.id
        later(1.1) { m in
            m.glow = nil
            if m.dying { return }
            m.mend(slot, with: r, scoring: false)
            m.later(1.4) { m in if !m.home { m.lesson = nil; m.lessonRule = nil } }
        }
    }

    private func mend(_ slot: Int, with s: WBStone, scoring: Bool) {
        busy = true
        let old = placed[slot]
        pile.removeAll { $0 == s }
        placed[slot] = s
        sinkSlot = slot; sinking = old
        mended.insert(slot)
        selected = nil
        Sfx.play(.thud); Haptics.tap(0.5)
        if scoring { hit() }
        later(0.6) { m in
            m.sinking = nil
            if m.mended.count == m.item.fixes.count { m.hopAcross(0) } else { m.busy = false }
        }
    }

    /// Fix mode: once every mistake is mended Rana hops the whole sentence.
    private func hopAcross(_ i: Int) {
        if i >= placed.count { finishSentence(); return }
        frogAt = i
        Sfx.play(.pop, volume: 0.4)
        later(0.2) { $0.hopAcross(i + 1) }
    }

    private func finishSentence() {
        home = true
        lesson = nil; lessonRule = nil
        Sfx.play(.sparkle)
        speak(markGiven ? laid + [item.orders[0].last!] : laid)
        if item.kind == .idiom { lessonRule = item.rule }
        // Leftover trap stones sink.
        later(0.5) { m in withAnimation(.easeIn(duration: 0.4)) { m.pile = [] } }
        later(item.kind == .idiom ? 3.4 : 2.2) { $0.next() }
    }

    override func botAct(correct: Bool) {
        guard !busy, !home else { return }
        if isFix {
            if let sel = selected {
                let right = pile.first { $0.text == item.fixes[sel] }
                let wrong = pile.filter { $0.text != item.fixes[sel] }
                if correct || wrong.isEmpty { if let r = right { tap(r) } } else { tap(wrong.randomElement()!) }
            } else {
                let bad = item.fixes.keys.filter { !mended.contains($0) }
                let good = placed.indices.filter { item.fixes[$0] == nil }
                if correct || good.isEmpty { if let b = bad.randomElement() { tapRiver(b) } } else { tapRiver(good.randomElement()!) }
            }
            return
        }
        let wrong = pile.filter { !fits($0.text) }
        if correct || wrong.isEmpty { if let r = rightNext { tap(r) } } else { tap(wrong.randomElement()!) }
    }
}

// MARK: - Views

struct WordBridgeView: View {
    let onClose: () -> Void
    @StateObject private var model = BridgeModel()

    var body: some View {
        ArcadeShell(model: model,
                    spec: GameID.wordBridge.spec ?? GameSpec(title: "Rana's Editor", mechanic: "", premise: "", game: .wordBridge),
                    accent: 0x7fd6c2, onClose: { LibraryVoice.stop(); onClose() },
                    backdrop: { RiverScene() }) {
            BridgePlay(model: model)
        }
        .onDisappear { LibraryVoice.stop() }
    }
}

/// Behind everything (full screen): sky above, sandy bank below. The river itself is drawn in
/// the play area's own coordinates (`RiverBand`) so the stones always sit on the water.
private struct RiverScene: View {
    var body: some View {
        VStack(spacing: 0) {
            LinearGradient(colors: [Color(hex: 0x8fd0f0), Color(hex: 0xd6eef5)], startPoint: .top, endPoint: .bottom)
            LinearGradient(colors: [Color(hex: 0xc9a46a), Color(hex: 0x9c7a48)], startPoint: .top, endPoint: .bottom)
        }
    }
}

/// Far bank with reeds and hills, the flowing river, the near bank's grassy lip and pebbles.
private struct RiverBand: View {
    let size: CGSize
    let top: CGFloat, bottom: CGFloat     // the river's edges
    var paused = false
    private static let ripple = AmbientArt(CGSize(width: 38, height: 10)) { ctx, size in
        // a ripple: 34 wide, its crest 2.5 above the ends (whose line sits 1.5 below the art's centre)
        let y = size.height / 2 + 1.5
        var p = Path()
        p.move(to: CGPoint(x: 2, y: y)); p.addQuadCurve(to: CGPoint(x: 36, y: y), control: CGPoint(x: 19, y: y - 5))
        ctx.stroke(p, with: .color(.white.opacity(0.28)), lineWidth: 2)
    }
    var body: some View {
        let w = size.width
        ZStack(alignment: .topLeading) {
            // distant hills + far bank
            Ellipse().fill(Color(hex: 0x9fcf86)).frame(width: w * 0.9, height: 120).position(x: w * 0.2, y: top - 30)
            Ellipse().fill(Color(hex: 0x8cc47a)).frame(width: w * 0.8, height: 100).position(x: w * 0.85, y: top - 22)
            Rectangle().fill(LinearGradient(colors: [Color(hex: 0x7fbf5a), Color(hex: 0x5a9c3f)], startPoint: .top, endPoint: .bottom))
                .frame(width: w, height: 64).position(x: w / 2, y: top - 26)
            // the river
            Rectangle().fill(LinearGradient(colors: [Color(hex: 0x46a6cf), Color(hex: 0x2a7fb0), Color(hex: 0x2b6f9f)], startPoint: .top, endPoint: .bottom))
                .frame(width: w, height: bottom - top).position(x: w / 2, y: (top + bottom) / 2)
            // ripples drifting downstream (Core Animation sprites: no per-frame work)
            AmbientLayer(fps: 20, paused: paused) { _ in
                (0..<24).map { i in
                    let y = top + 12 + libHash(i, 7) * (bottom - top - 24)
                    let span = Double(w) + 120, v = 18 * (0.6 + Double(libHash(i, 9))), x0 = Double(libHash(i, 8)) * span
                    return AmbientSprite(art: Self.ripple, center: CGPoint(x: 0, y: y - 1.5), tracks: [
                        AmbientTrack(keyPath: "position.x", period: span / v) { t in (x0 + t * v).truncatingRemainder(dividingBy: span) - 60 + 17 }])
                }
            }
            .frame(width: w, height: size.height)
            // banks' edges
            Capsule().fill(Color(hex: 0x4f8a35)).frame(width: w + 20, height: 10).position(x: w / 2, y: top)
            Capsule().fill(Color(hex: 0x6aa84a)).frame(width: w + 20, height: 14).position(x: w / 2, y: bottom)
            // reeds on the far bank
            ForEach(0..<6, id: \.self) { k in
                let x = w * (0.04 + CGFloat(k) * 0.13)
                Capsule().fill(Color(hex: 0x3f7a2f)).frame(width: 5, height: 36)
                    .rotationEffect(.degrees(Double(k % 3) * 6 - 6)).position(x: x, y: top - 14)
                Capsule().fill(Color(hex: 0x7a4a24)).frame(width: 8, height: 16).position(x: x + 1, y: top - 32)
            }
            // pebbles and flowers on the near bank
            ForEach(0..<10, id: \.self) { k in
                let x = libHash(k, 21) * w, y = bottom + 30 + libHash(k, 22) * (size.height - bottom - 40)
                if k % 3 == 0 {
                    Text(["🌼", "🌸", "🌿"][k % 3 == 0 ? (k / 3) % 3 : 0]).font(.system(size: 16)).position(x: x, y: y)
                } else {
                    Ellipse().fill(Color(hex: 0x8a6a40).opacity(0.6)).frame(width: 10 + libHash(k, 23) * 10, height: 7).position(x: x, y: y)
                }
            }
        }
        .frame(width: size.width, height: size.height)
        .allowsHitTesting(false)
    }
}


private struct BridgePlay: View {
    @ObservedObject var model: BridgeModel
    @Environment(\.ludusColumnBleed) private var bleed
    @State private var shakes: CGFloat = 0
    @State private var hop = false

    var body: some View {
        GeometryReader { g in
            let size = g.size
            let slots = slotCenters(in: size)
            let start = CGPoint(x: 34, y: (slots.first?.y ?? size.height * 0.35))
            let homeP = CGPoint(x: size.width - 58, y: riverTop(size) - 30)
            ZStack {
                // The river runs on past the column's edges when sideways.
                RiverBand(size: CGSize(width: size.width + bleed * 2, height: size.height), top: riverTop(size), bottom: riverBottom(size), paused: model.phase != .playing)
                    .frame(width: size.width, height: size.height)
                LilyPad(size: 70).position(homeP)
                LilyPad(size: 56).position(start)
                ForEach(0..<model.slots, id: \.self) { i in
                    if slots.indices.contains(i) { slot(i, at: slots[i]) }
                }
                if let s = model.sinking, let p = slots[safe: model.sinkSlot] {
                    StoneView(text: s.text, small: small, sunk: true)
                        .position(p)
                        .transition(.asymmetric(insertion: .scale(scale: 1.4).combined(with: .opacity), removal: .offset(y: 30).combined(with: .opacity)))
                }
                frog(slots: slots, start: start, home: homeP)
                pileView(size: size)
                banner.frame(maxHeight: .infinity, alignment: .top).padding(.top, 58).padding(.horizontal, 14)
            }
            .animation(.spring(response: 0.38, dampingFraction: 0.7), value: model.placed)
            .animation(.easeInOut(duration: 0.3), value: model.sinking)
            // A new round is a fresh scene: no cross-fade from the last sentence's stones/banner.
            .id(model.roundID)
        }
        .onChange(of: model.nod) { _ in withAnimation(.linear(duration: 0.5)) { shakes += 1 } }
        .onChange(of: model.frogAt) { _ in
            withAnimation(.easeOut(duration: 0.12)) { hop = true }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.13) { withAnimation(.easeIn(duration: 0.14)) { hop = false } }
        }
        .onChange(of: model.home) { h in
            if h {
                withAnimation(.easeOut(duration: 0.18)) { hop = true }
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.2) { withAnimation(.easeIn(duration: 0.2)) { hop = false } }
            }
        }
    }

    /// Smaller stones once the sentence or the bank gets long.
    private var small: Bool { model.slots > 6 || model.item.pile.count > 9 }
    private func riverTop(_ s: CGSize) -> CGFloat { max(236, s.height * 0.33) }
    private func riverBottom(_ s: CGSize) -> CGFloat { s.height * 0.68 }
    private func stoneW(_ s: String) -> CGFloat {
        if s.count == 1 && !(s.first?.isLetter ?? false) { return small ? 34 : 40 }
        return CGFloat(max(s.count, 1)) * (small ? 11.2 : 13) + (small ? 22 : 28)
    }

    /// Slots flow like text across the river, centred row by row.
    private func slotCenters(in size: CGSize) -> [CGPoint] {
        let words = model.target
        let maxW = size.width - 74
        let gapX: CGFloat = small ? 6 : 8
        var rows: [[Int]] = [[]], widths: [CGFloat] = [0]
        for i in words.indices {
            let w = stoneW(words[i]) + gapX
            // A mark never starts a row: if it doesn't fit, the word before it goes down with it.
            if widths[widths.count - 1] + w > maxW && !rows[rows.count - 1].isEmpty {
                var carry: [Int] = []
                let isMark = words[i] == "," || wbMarks.contains(words[i])
                if isMark, rows[rows.count - 1].count > 1, let last = rows[rows.count - 1].popLast() {
                    carry = [last]; widths[widths.count - 1] -= stoneW(words[last]) + gapX
                }
                rows.append(carry); widths.append(carry.map { stoneW(words[$0]) + gapX }.reduce(0, +))
            }
            rows[rows.count - 1].append(i); widths[widths.count - 1] += w
        }
        let mid = (riverTop(size) + riverBottom(size)) / 2
        let gap = min(94, (riverBottom(size) - riverTop(size) - 56) / CGFloat(max(1, rows.count - 1)))
        var out = [CGPoint](repeating: .zero, count: words.count)
        for (r, row) in rows.enumerated() {
            let y = mid + (CGFloat(r) - CGFloat(rows.count - 1) / 2) * gap
            var x = 66 + (maxW - widths[r]) / 2
            for i in row { let w = stoneW(words[i]) + gapX; out[i] = CGPoint(x: x + w / 2, y: y); x += w }
        }
        return out
    }

    @ViewBuilder private func slot(_ i: Int, at p: CGPoint) -> some View {
        let word = model.target[i]
        let isMark = i == model.target.count - 1
        if i < model.placed.count {
            let s = model.placed[i]
            let stone = StoneView(text: s.text, small: small,
                                  wrong: model.wobble == s.id,
                                  picked: model.selected == i, mended: model.mended.contains(i))
                .modifier(LibraryShake(amount: 7, shakes: model.wobble == s.id ? 1 : 0))
                .animation(.linear(duration: 0.45), value: model.wobble)
            if model.isFix {
                Button { model.tapRiver(i) } label: { stone }
                    .buttonStyle(.plain)
                    .accessibilityLabel(wbSpoken(s.text))
                    .accessibilityHint("Double-tap to pick this stone to swap")
                    .position(p)
                    .transition(.scale(scale: 1.5).combined(with: .opacity))
            } else {
                stone.position(p).transition(.scale(scale: 1.5).combined(with: .opacity))
            }
        } else if isMark && model.markGiven {
            StoneView(text: word, small: small).position(p)
        } else {
            // An empty ripple where the next stone goes (a faint ghost word while it's easy).
            let next = i == model.placed.count
            Text(model.ghost ? word : " ")
                .font(luFont(small ? 17 : 20, .heavy)).foregroundStyle(.white.opacity(0.45))
                .frame(width: stoneW(word), height: small ? 40 : 46)
                .background(Ellipse().stroke(Color.white.opacity(next ? 0.75 : 0.3), style: StrokeStyle(lineWidth: next ? 3 : 2, dash: [6, 6])))
                .position(p)
        }
    }

    private func frog(slots: [CGPoint], start: CGPoint, home: CGPoint) -> some View {
        let p: CGPoint = {
            if model.home { return home }
            if model.frogAt >= 0, slots.indices.contains(model.frogAt) { return slots[model.frogAt] }
            return start
        }()
        return FrogView(happy: model.home, sad: model.lesson != nil && !model.home)
            .modifier(LibraryShake(amount: 7, shakes: shakes))
            .scaleEffect(0.82)
            .offset(y: hop ? -54 : -42)      // perched on the stone's top edge, so its word stays readable
            .position(p)
            .animation(.spring(response: 0.36, dampingFraction: 0.72), value: model.frogAt)
            .animation(.spring(response: 0.6, dampingFraction: 0.7), value: model.home)
    }

    private func pileView(size: CGSize) -> some View {
        VStack(spacing: 6) {
            Spacer()
            if model.isFix && !model.home {
                Text(model.selected == nil ? "SWAP-IN STONES" : "TAP THE STONE TO SWAP IN")
                    .font(luFont(13, .heavy)).tracking(1.4)
                    .foregroundStyle(Color(hex: model.selected == nil ? 0x5a4426 : 0x2a1d10).opacity(model.selected == nil ? 0.7 : 1))
                    .padding(.horizontal, 10).padding(.vertical, 4)
                    .background(Capsule().fill(Color(hex: 0xf3e2b8).opacity(model.selected == nil ? 0.55 : 0.95)))
            }
            FlowRows(spacing: small ? 8 : 10, items: model.pile) { s in
                Button {
                    LibraryVoice.say(wbSpoken(s.text))
                    model.tap(s)
                } label: {
                    StoneView(text: s.text, small: small, glow: model.glow == s.id, wrong: model.wobble == s.id)
                        .modifier(LibraryShake(amount: 8, shakes: model.wobble == s.id ? 1 : 0))
                        .animation(.linear(duration: 0.45), value: model.wobble)
                        .frame(minHeight: 48)
                }
                .buttonStyle(.plain)
                .accessibilityLabel(wbSpoken(s.text))
                .transition(.scale(scale: 0.4).combined(with: .opacity))
            }
            .frame(width: size.width - 24)
            .frame(height: size.height * 0.25, alignment: .center)
            .padding(.bottom, 10)
        }
        .animation(.spring(response: 0.35, dampingFraction: 0.7), value: model.pile)
    }

    // MARK: Banner

    private var heading: String {
        if model.home { return model.item.kind == .idiom ? "SAYING LEARNED!" : "HOP HOME!" }
        switch model.item.kind {
        case .hear: return "BUILD WHAT YOU HEAR"
        case .picture, .capitals: return "SAY WHAT YOU SEE"
        case .commas: return model.item.cue.isEmpty ? "SAY WHAT YOU SEE" : "ANSWER IN A SENTENCE"
        case .apostrophes: return "PICK THE RIGHT WORD"
        case .fix: return "FIX THE SENTENCE"
        case .idiom: return model.item.title
        case .join: return "JOIN THEM INTO ONE"
        }
    }

    private var prompt: String {
        if model.home { return wbSentence(model.markGiven ? model.placed.map(\.text) + [model.item.orders[0].last!] : model.placed.map(\.text)) }
        if model.isFix {
            if model.nudge { return "First tap a *wrong* stone in the river" }
            let left = model.item.fixes.count - model.mended.count
            if model.selected != nil { return "Now tap the stone to swap in" }
            return left == 1 ? "*1 stone* is wrong — tap it" : "*\(left) stones* are wrong — tap one"
        }
        if !model.item.cue.isEmpty {
            switch model.item.kind {
            case .idiom where model.item.title == "WHAT DOES IT MEAN?": return "*\(model.item.cue)*"
            case .join: return model.item.cue
            default: return model.item.cue
            }
        }
        switch model.item.kind {
        case .hear: return "Tap the stones in order"
        case .picture: return "Build a sentence about the picture"
        case .capitals: return "Capitals and end marks count!"
        case .commas: return "Commas are stones too"
        default: return "Build a sentence about the picture"
        }
    }

    private var showSpeaker: Bool { model.item.kind == .hear || !model.item.cue.isEmpty }

    private var banner: some View {
        HStack(spacing: 12) {
            if !model.item.pic.isEmpty {
                Text(model.item.pic).font(.system(size: 46)).lineLimit(1).minimumScaleFactor(0.4)
                    .frame(width: 84, height: 62)
                    .background(RoundedRectangle(cornerRadius: 14, style: .continuous).fill(Color.white.opacity(0.55)))
                    .overlay(RoundedRectangle(cornerRadius: 14, style: .continuous).stroke(Color(hex: 0x8a5a2b).opacity(0.35), lineWidth: 1.5))
            }
            ZStack(alignment: .leading) {
                VStack(alignment: .leading, spacing: 3) {
                    Text(heading).font(luFont(13, .heavy)).tracking(1.4)
                        .foregroundStyle(Color(hex: 0x6a4a22))
                    libMarked(prompt, base: 0x2a1d10, mark: 0x1f6f5c)
                        .font(luFont(model.home ? 18 : 16, .heavy))
                        .lineLimit(2).minimumScaleFactor(0.7)
                    if model.home, let r = model.lessonRule {
                        libMarked(r, base: 0x5a4426, mark: 0x1f6f5c).font(luFont(13, .bold)).lineLimit(2).minimumScaleFactor(0.85)
                    }
                }
                .opacity(model.lesson == nil ? 1 : 0)
                .transaction { $0.animation = nil }     // steps aside at once for the lesson
                if let l = model.lesson {
                    VStack(alignment: .leading, spacing: 3) {
                        libMarked(l, base: 0x2a1d10, mark: 0xb0371c).font(luFont(17, .heavy))
                            .lineLimit(2).minimumScaleFactor(0.7)
                        if let r = model.lessonRule {
                            libMarked(r, base: 0x5a4426, mark: 0xb0371c).font(luFont(13, .bold))
                                .lineLimit(2).minimumScaleFactor(0.85)
                        }
                    }
                    .transition(.asymmetric(insertion: .opacity, removal: .identity))
                }
            }
            Spacer(minLength: 0)
            if showSpeaker { LibrarySpeakerButton(size: 46) { model.say() } }
        }
        .padding(.horizontal, 12).padding(.vertical, 10)
        .frame(minHeight: 84)
        .background(Parchment(radius: 18))
        .animation(.easeOut(duration: 0.2), value: model.lesson)
    }
}

/// A river stone with a word (or a mark) chiselled into it.
private struct StoneView: View {
    let text: String
    var small = false
    var glow = false
    var wrong = false
    var sunk = false
    var picked = false
    var mended = false

    private var isMark: Bool { text.count == 1 && !(text.first?.isLetter ?? false) }

    var body: some View {
        Text(text)
            .font(luFont(isMark ? (small ? 30 : 34) : (small ? 17 : 20), .heavy))
            .foregroundStyle(Color(hex: 0x2b2620))
            .lineLimit(1).fixedSize()
            .offset(y: isMark && text != "?" && text != "!" ? -7 : 0)
            .padding(.horizontal, isMark ? 4 : (small ? 11 : 14))
            .frame(minWidth: isMark ? (small ? 30 : 36) : 40, minHeight: small ? 40 : 46)
            .background(
                ZStack {
                    RoundedRectangle(cornerRadius: 16, style: .continuous).fill(Color(hex: 0x6f6a60)).offset(y: 4)
                    RoundedRectangle(cornerRadius: 16, style: .continuous)
                        .fill(LinearGradient(colors: mended ? [Color(hex: 0xe6f4dc), Color(hex: 0xa9c79a)]
                                                            : [Color(hex: 0xe9e2d2), Color(hex: 0xb9b09c)],
                                             startPoint: .top, endPoint: .bottom))
                    Circle().fill(Color.white.opacity(0.25)).frame(width: 10).offset(x: -12, y: -10)
                }
            )
            .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous)
                .stroke(Color(hex: glow ? 0xffd23f : (wrong || picked ? Lu.coral : (mended ? Lu.mint : 0x6f6a60))),
                        lineWidth: glow || wrong || picked ? 4 : (mended ? 2.5 : 1.5)))
            .shadow(color: glow ? Color(hex: 0xffd23f).opacity(0.9) : .black.opacity(0.25), radius: glow ? 12 : 3, y: 2)
            .scaleEffect(glow ? 1.1 : (picked ? 1.08 : 1))
            .offset(y: picked ? -6 : 0)
            .opacity(sunk ? 0.55 : 1)
            // Right / wrong as ✓ / ✗ too (the right stone shown after a miss, a mended slot), not by colour alone.
            .answerMark(glow || mended ? .right : (wrong ? .wrong : nil), size: small ? 18 : 20, inset: 4)
            .animation(LudusMotion.reduced ? .easeInOut(duration: 0.3) : .easeInOut(duration: 0.4).repeatForever(autoreverses: true), value: glow)
            .animation(.spring(response: 0.3, dampingFraction: 0.6), value: picked)
    }
}

private struct LilyPad: View {
    let size: CGFloat
    var body: some View {
        ZStack {
            Circle().fill(LinearGradient(colors: [Color(hex: 0x6cbf4f), Color(hex: 0x3f8a33)], startPoint: .top, endPoint: .bottom))
                .mask(Circle().overlay(Rectangle().frame(width: size * 0.5, height: size * 0.12).rotationEffect(.degrees(-30))
                    .offset(x: size * 0.22, y: -size * 0.12).blendMode(.destinationOut)).compositingGroup())
            Circle().fill(Color(hex: 0xf3a6c8)).frame(width: size * 0.18).offset(x: -size * 0.2, y: size * 0.12)
        }
        .frame(width: size, height: size * 0.62)
        .scaleEffect(x: 1, y: 0.62 / 0.62)
    }
}

/// Rana the frog: round body, big eye bumps, a wide smile — and an editor's pencil behind one eye.
private struct FrogView: View {
    let happy: Bool
    let sad: Bool
    var body: some View {
        ZStack {
            // the editor's pencil
            ZStack(alignment: .leading) {
                Capsule().fill(Color(hex: 0xf2c14e)).frame(width: 30, height: 6)
                Capsule().fill(Color(hex: 0xe8899a)).frame(width: 6, height: 6)
                WBPencilTip().fill(Color(hex: 0xf1dcb4)).frame(width: 7, height: 6).offset(x: 29)
            }
            .frame(width: 36, alignment: .leading)
            .rotationEffect(.degrees(-28))
            .offset(x: 24, y: -30)
            // back legs
            Ellipse().fill(Color(hex: 0x3f9a3a)).frame(width: 24, height: 16).offset(x: -24, y: 14)
            Ellipse().fill(Color(hex: 0x3f9a3a)).frame(width: 24, height: 16).offset(x: 24, y: 14)
            Ellipse().fill(LinearGradient(colors: [Color(hex: 0x7ed957), Color(hex: 0x3f9a3a)], startPoint: .top, endPoint: .bottom))
                .frame(width: 58, height: 44)
            Ellipse().fill(Color(hex: 0xd9f5b0)).frame(width: 34, height: 20).offset(y: 10)
            ForEach([-1.0, 1.0], id: \.self) { s in
                ZStack {
                    Circle().fill(Color(hex: 0x6cc94a)).frame(width: 24)
                    Circle().fill(.white).frame(width: 17)
                    if happy { Text("^").font(.system(size: 14, weight: .black)).foregroundStyle(.black).offset(y: 2) }
                    else { Circle().fill(.black).frame(width: 8).offset(y: sad ? 3 : 0) }
                }
                .offset(x: s * 14, y: -20)
            }
            // mouth
            Path { p in
                p.move(to: CGPoint(x: -12, y: 0))
                p.addQuadCurve(to: CGPoint(x: 12, y: 0), control: CGPoint(x: 0, y: sad ? -6 : 8))
            }
            .stroke(Color(hex: 0x1f4f1a), style: StrokeStyle(lineWidth: 2.5, lineCap: .round))
            .frame(width: 0, height: 0).offset(y: 0)
            Circle().fill(Color(hex: 0xf28b82).opacity(0.6)).frame(width: 8).offset(x: -18, y: -2)
            Circle().fill(Color(hex: 0xf28b82).opacity(0.6)).frame(width: 8).offset(x: 18, y: -2)
        }
        .frame(width: 70, height: 64)
        .shadow(color: .black.opacity(0.25), radius: 3, y: 3)
    }
}

/// A point to the right (the pencil's sharpened tip).
private struct WBPencilTip: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.minY)); p.addLine(to: CGPoint(x: r.maxX, y: r.midY)); p.addLine(to: CGPoint(x: r.minX, y: r.maxY))
        p.closeSubpath()
        return p
    }
}

/// Wraps its items into centred rows.
private struct FlowRows<Item: Identifiable & Hashable, V: View>: View {
    let spacing: CGFloat
    let items: [Item]
    let content: (Item) -> V
    var body: some View {
        FlowLayout(spacing: spacing) { ForEach(items) { content($0) } }
    }
}

@available(iOS 16.0, *)
private struct FlowLayout: Layout {
    let spacing: CGFloat
    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let rows = arrange(proposal.width ?? 360, subviews)
        let h = rows.map(\.h).reduce(0, +) + spacing * CGFloat(max(0, rows.count - 1))
        return CGSize(width: proposal.width ?? 360, height: h)
    }
    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        let rows = arrange(bounds.width, subviews)
        var y = bounds.minY
        for r in rows {
            var x = bounds.minX + (bounds.width - r.w) / 2
            for i in r.idx {
                let s = subviews[i].sizeThatFits(.unspecified)
                subviews[i].place(at: CGPoint(x: x, y: y + (r.h - s.height) / 2), proposal: .unspecified)
                x += s.width + spacing
            }
            y += r.h + spacing
        }
    }
    private func arrange(_ width: CGFloat, _ subviews: Subviews) -> [(idx: [Int], w: CGFloat, h: CGFloat)] {
        var rows: [(idx: [Int], w: CGFloat, h: CGFloat)] = [([], 0, 0)]
        for i in subviews.indices {
            let s = subviews[i].sizeThatFits(.unspecified)
            let add = (rows[rows.count - 1].idx.isEmpty ? 0 : spacing) + s.width
            if rows[rows.count - 1].w + add > width && !rows[rows.count - 1].idx.isEmpty { rows.append(([], 0, 0)) }
            let extra = (rows[rows.count - 1].idx.isEmpty ? 0 : spacing) + s.width
            rows[rows.count - 1].idx.append(i); rows[rows.count - 1].w += extra
            rows[rows.count - 1].h = max(rows[rows.count - 1].h, s.height)
        }
        return rows
    }
}

private extension Array {
    subscript(safe i: Int) -> Element? { indices.contains(i) ? self[i] : nil }
}
