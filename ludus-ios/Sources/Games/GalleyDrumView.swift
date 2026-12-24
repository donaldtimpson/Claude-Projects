import QuartzCore
import SwiftUI

// MARK: - Galley Drum (Theatre · Music) — steady beat & rhythm
//
// A Roman galley rows across the sunset sea, and YOU are the drummer who keeps the rowers in
// time. Captain Brutus counts you in on his woodblock — "1, 2, 3, 4!" — and you beat the big drum:
//   • KEEP THE BEAT: tap on every click, with the drum skin glowing on the beat at first;
//   • ECHO: the captain drums a rhythm, then you drum it straight back (call and response), with
//     the rhythm shown as cards in the classroom syllables (ta = 1 beat, ti-ti = 2 halves, sh = rest).
// Every tap sounds the drum; a good bar makes the oars sweep and the ship surge. A miss marks the
// beats you missed (or the extra taps), and the captain plays the rhythm again while the cards
// light up, so the ear and eye both get the answer.
//
// The voyage: every Gradus is one leg between two Roman harbours (Ostia → Neapolis → Syracusae
// → Carthago …), raced against a rival galley. Each good bar rows your galley one stroke nearer;
// the rival sails on steadily every round, hit or miss, so a clean run docks first and a few
// misses let him slip past. The chart strip mid-screen shows both ships, the course and the port.
//
// Each card's dots carry a little timing gauge after you drum: a marker left of the notch = early,
// right = late, green = right on the beat — and the captain says "a bit late" when you drag.
//
// Timing is judged against the audio clock: ToneSynth.playTimed returns when the first click
// actually reaches the speaker (output latency included), and taps are stamped with
// CACurrentMediaTime on touch-down.
//
// Continuous ladder (all off `d`):
//   tempo 76 → 112 bpm by 8.5, then on to 132 by 10.5 (rounds with tika-tika hold at 116); timing window ±0.27 s → ±0.09 s (never more than 45% of the gap) —
//        a third of a beat either side at first, so a 7-year-old's "near enough" counts;
//   1    keep a steady beat, 4 taps, the drum glows on every beat
//   1.5  the glow fades out by 2.5
//   2.6  echo: ta and sh (quarters and rests) — the captain's whole phrase is heard before
//        your turn opens (taps during it just sound the drum)
//   3.2  keep-the-beat rounds (now review) run 8 beats
//   3.8  + ti-ti (eighths)
//   5    + ta-a (a 2-beat note), two-bar echoes fade in from 5.5
//   6    the cards start to hide (echo by ear alone, ~80% by 9)
//   7.5  + tika-tika (sixteenths)
//   8.5  + ti-ta-ti (syncopation)

private struct GDCell: Equatable {
    let label: String
    let onsets: [Double]     // within the cell, in beats
    let beats: Int
    static let ta = GDCell(label: "ta", onsets: [0], beats: 1)
    static let sh = GDCell(label: "sh", onsets: [], beats: 1)
    static let titi = GDCell(label: "ti-ti", onsets: [0, 0.5], beats: 1)
    static let taa = GDCell(label: "ta-a", onsets: [0], beats: 2)
    static let tika = GDCell(label: "tika-tika", onsets: [0, 0.25, 0.5, 0.75], beats: 1)
    static let synco = GDCell(label: "ti-ta-ti", onsets: [0, 0.5, 1.5], beats: 2)
}

private struct GDRound {
    var echo: Bool
    var cells: [GDCell]
    var bpm: Double
    var guide: Bool          // the drum glows on each beat of your turn
    var showCards: Bool
    var beatsLong: Int { cells.reduce(0) { $0 + $1.beats } }
    /// Onsets (in beats from the start of the phrase).
    var onsets: [Double] {
        var b = 0.0, out: [Double] = []
        for c in cells { out += c.onsets.map { b + $0 }; b += Double(c.beats) }
        return out
    }
}

private enum GDStage: Equatable { case idle, countIn, captain, yours, judged }

@MainActor
private final class GalleyModel: ArcadeModel {
    @Published var round = GDRound(echo: false, cells: Array(repeating: .ta, count: 4), bpm: 80, guide: true, showCards: true)
    @Published var stage = GDStage.idle
    @Published var t0 = 0.0                 // media time of the first count-in click
    @Published var hitOnsets: Set<Int> = [] // your onsets matched so far
    @Published var missedOnsets: Set<Int> = []
    @Published var extras = 0
    @Published var strokes = 0              // each good tap pulls the oars
    @Published var surge = 0                // each good bar
    @Published var skin = 0                 // each tap thumps the skin
    @Published var lesson: String?
    @Published var demo = false             // the captain is replaying the right rhythm
    @Published var demoT0 = 0.0
    @Published var distance = 0.0
    @Published var offsets: [Int: Double] = [:]   // onset → tap error (s), negative = early
    @Published var youPos = 0.0                   // this leg, 0 … 1
    @Published var rivalPos = 0.0
    @Published var leg = 1                        // which leg (= Gradus) is being sailed
    @Published var docked: String?               // "⚓ First into Neapolis!" when a leg ends
    var timingWord: String? = nil                 // "a bit late" after a good but dragging bar
    var shipAnchor: CGPoint?                      // the galley's waterline (shell coordinates): a good bar bursts there
    private var legDone = false
    private var expected: [Double] = []     // media times of your onsets
    private var window = 0.2
    var timingTolerance: Double { window }
    private var token = 0
    private var botPlanned = -1

    private var freshRun = true
    private var disruption: NSObjectProtocol?

    init() {
        super.init(key: GameID.galleyDrum.rawValue)
        // A call, Siri or pulled headphones stop the click track mid-bar: judging against it would be
        // unfair, so the run pauses (resume deals a fresh bar).
        disruption = NotificationCenter.default.addObserver(forName: ToneSynth.disrupted, object: nil, queue: .main) { [weak self] _ in
            MainActor.assumeIsolated {
                guard let self, self.phase == .playing, self.stage != .idle, self.stage != .judged else { return }
                self.pause()
            }
        }
    }

    override func begin(level start: Int? = nil) {
        freshRun = true
        super.begin(level: start)
    }
    /// About 75 s a level for a child: ~8 s a bar at I → 11 s by VI: 8 a level (65–90 s); the race runs the whole level.
    override func perLevel(_ level: Int) -> Int { 8 }
    override func onBegin() {
        if freshRun || leg != level {
            // A new run (or a new leg): both galleys at the quay.
            distance = 0; youPos = 0; rivalPos = 0; leg = level; docked = nil; legDone = false
        } else if !legDone {
            // Resuming after a pause: the race stands where it was — your galley as far as the
            // level's progress, the rival not a stroke further.
            youPos = Double(progress) / Double(perLevel(level))
        }
        freshRun = false
        next(after: 0.8)
    }

    /// The rival's stroke per round: he needs ~1.5 rounds for each good bar the leg asks of you.
    private var rivalStep: Double { 0.65 / Double(perLevel(level)) }

    var beat: Double { 60 / round.bpm }
    /// Where your turn starts (in beats from t0): after the 4-click count-in, and after the captain's phrase when echoing.
    var yourStart: Double { 4 + (round.echo ? Double(round.beatsLong) : 0) }

    /// Relaxed timing: the climb above the starting 76 bpm is stretched by `timeScale` (top tempo
    /// 132 → ~113, the tika cap 116 → ~103). One tempo per round, so every bar stays steady.
    private func relaxed(_ bpm: Double) -> Double { 76 + max(0, bpm - 76) / timeScale }

    func makeRound() -> GDRound {
        var bpm = ramp(76, 112, to: 8.5) + ramp(0, 20, from: 8.5, to: 10.5)
        // The plain steady-beat bars stay as review, fading to a rare one (~4%) by Gradus VII — at
        // the top they were a fifth of the bars, free points between the real echoes.
        let kind = tier([1, 2.6], fadeIn: 1.2, keep: ramp(0.25, 0.04, from: 5, to: 7))
        if kind == 0 {
            let n = d >= 3.2 ? 8 : 4
            return GDRound(echo: false, cells: Array(repeating: .ta, count: n), bpm: relaxed(bpm),
                           guide: LudusDice.unit() < ramp(1, 0, from: 1.5, to: 2.5), showCards: true)
        }
        // Echo: fill 4 (or 8) beats with cells whose kinds fade in with d.
        let bars = chance(0.6, from: 5.5, to: 8) ? 2 : 1
        var pool: [(GDCell, Double)] = [(.ta, 3), (.sh, 1.2)]
        pool.append((.titi, ramp(0, 2.5, from: 3.8, to: 5)))
        pool.append((.taa, ramp(0, 1, from: 5, to: 6)))
        pool.append((.tika, ramp(0, 1.4, from: 7.5, to: 8.5)))
        pool.append((.synco, ramp(0, 1.2, from: 8.5, to: 9.5)))
        func draw(maxBeats: Int) -> GDCell {
            let ok = pool.filter { $0.0.beats <= maxBeats && $0.1 > 0 }
            var r = LudusDice.unit() * ok.reduce(0) { $0 + $1.1 }
            for (c, w) in ok { if r < w { return c }; r -= w }
            return .ta
        }
        var cells: [GDCell] = []
        for _ in 0..<12 {
            cells = []
            var left = 4 * bars
            while left > 0 { let c = draw(maxBeats: left); cells.append(c); left -= c.beats }
            let onsets = cells.reduce(0) { $0 + $1.onsets.count }
            let allTa = cells.allSatisfy { $0 == .ta }
            // Start on a sound while young; at least 2 sounds; not just "ta ta ta ta" once rests exist.
            if (d < 6 && cells.first == .sh) || onsets < 2 || (allTa && d > 3) || cells.filter({ $0 == .sh }).count > bars + 0 { continue }
            break
        }
        if cells.contains(.tika) { bpm = min(bpm, 116) }
        bpm = relaxed(bpm)
        return GDRound(echo: true, cells: cells, bpm: bpm, guide: false,
                       showCards: LudusDice.unit() >= ramp(0, 0.8, from: 6, to: 9))
    }

    func next(after delay: Double) {
        token += 1
        let tok = token
        stage = .idle
        DispatchQueue.main.asyncAfter(deadline: .now() + delay) { [weak self] in
            guard let self, self.phase == .playing, self.token == tok else { return }
            self.start()
        }
    }

    private func start() {
        round = makeRound()
        hitOnsets = []; missedOnsets = []; extras = 0; lesson = nil; demo = false; offsets = [:]; timingWord = nil
        if legDone {          // a new leg: both ships back at the quay of the port just reached
            legDone = false; youPos = 0; rivalPos = 0; leg = level; docked = nil
        }
        let b = beat
        var ev: [ToneEvent] = []
        for i in 0..<4 { ev.append(ToneEvent(at: Double(i) * b, midi: i == 0 ? 88 : 81, vel: 0.9, dur: 0.08, voice: .block)) }
        if round.echo {
            for o in round.onsets { ev.append(ToneEvent(at: (4 + o) * b, midi: 43, vel: 0.9, dur: 0.5, voice: .tom)) }
            for i in 0..<round.beatsLong { ev.append(ToneEvent(at: Double(4 + i) * b, midi: i % 4 == 0 ? 88 : 81, vel: 0.35, dur: 0.08, voice: .block)) }
        }
        // The click carries on under your turn (softer), so there's always a pulse to lock to.
        let ys = Int(yourStart)
        for i in 0..<round.beatsLong { ev.append(ToneEvent(at: Double(ys + i) * b, midi: i % 4 == 0 ? 88 : 81, vel: 0.45, dur: 0.08, voice: .block)) }
        // Window: from ±0.27 s to ±0.09 s, and never so wide that two onsets share it.
        let gaps = zip(round.onsets.dropFirst(), round.onsets).map { ($0 - $1) * b }
        // (Relaxed timing widens it by `timeScale`, still inside the same 45% cap.)
        window = min(ramp(0.27, 0.09, to: 9) * timeScale, (gaps.min() ?? 1) * 0.45)
        // A short "Ready…" before the first click, so the count-in never takes anyone by surprise.
        t0 = ToneSynth.shared.playTimed(ev, lead: 0.7)
        expected = round.onsets.map { t0 + (yourStart + $0) * b }
        stage = .countIn
        let now = CACurrentMediaTime()
        let tok = token
        func at(_ t: Double, _ f: @escaping () -> Void) {
            DispatchQueue.main.asyncAfter(deadline: .now() + max(0, t - now)) { [weak self] in
                guard let self, self.phase == .playing, self.token == tok else { return }
                f()
            }
        }
        if round.echo { at(t0 + 4 * b - 0.05) { self.stage = .captain } }
        #if DEBUG
        // LUDUS_PACE: each count-in click on the audio clock, so a capture can freeze both platforms
        // on the same moment of the count-in (LUDUS_FREEZE=[Galley] count n).
        if ArcadeModel.paceLog {
            for i in 0..<4 { at(t0 + Double(i) * b) { let tag = "[Galley] count \(i + 1)"; print(tag); fflush(stdout); LudusFreeze.see(tag) } }
        }
        #endif
        at(t0 + yourStart * b - window - 0.02) { self.stage = .yours }
        at((expected.last ?? t0) + window + 0.15) { self.judge() }
    }

    /// A tap on the drum (touch-down time on the media clock).
    func tap(at t: Double) {
        guard phase == .playing else { return }
        ToneSynth.shared.play([ToneEvent(midi: 45, vel: 0.95, dur: 0.5, voice: .tom)])
        skin += 1
        Haptics.tap(0.7)
        guard stage == .yours else { return }
        // Match the nearest not-yet-hit onset inside the window.
        var best: Int?
        for (i, e) in expected.enumerated() where !hitOnsets.contains(i) && abs(t - e) <= window {
            if best == nil || abs(t - e) < abs(t - expected[best!]) { best = i }
        }
        if let i = best {
            hitOnsets.insert(i)
            offsets[i] = t - expected[i]
            strokes += 1
        } else {
            extras += 1
        }
    }

    private func judge() {
        guard stage == .yours || stage == .countIn || stage == .captain else { return }
        stage = .judged
        let missed = Set(expected.indices).subtracting(hitOnsets)
        // Very young drummers: a stray extra tap is forgiven at first.
        let extraOK = d < 2.2 ? 1 : 0
        rivalPos = min(1, rivalPos + rivalStep)
        if missed.isEmpty && extras <= extraOK {
            surge += 1          // the galley lunges ahead with a spray wake (GDShip)
            distance += 1
            Sfx.play(.whoosh, volume: 0.6)
            Sfx.play(.splash, volume: 0.35)
            if let p = shipAnchor { burst(at: p) }
            // How was the timing, on average? (Only worth a word when it clearly drags or rushes.)
            let mean = offsets.values.reduce(0, +) / Double(max(1, offsets.count))
            if abs(mean) > window * 0.4 { timingWord = mean > 0 ? "a bit late!" : "a bit early!" }
            let per = Double(perLevel(level))
            let climbed = hit()
            praise(surge)
            if climbed {
                youPos = 1; legDone = true
                let port = gdPorts[(leg) % gdPorts.count]
                docked = rivalPos >= 1 ? "⚓ \(port) — the rival got there first!" : "⚓ First into \(port)!"
            } else {
                youPos = Double(progress) / per
                if rivalPos >= 1 && docked == nil { docked = "🚩 The rival has docked — keep rowing!" }
            }
            next(after: climbed ? 1.6 : 0.9)
            return
        }
        if rivalPos >= 1 && docked == nil { docked = "🚩 The rival has docked — keep rowing!" }
        missedOnsets = missed
        if !missed.isEmpty {
            lesson = round.echo ? "Listen again: " + round.cells.map(\.label).joined(separator: " · ")
                                : (missed.count == expected.count ? "Tap the drum on every click!" : "Keep going on every beat — \(missed.count) missed")
        } else {
            lesson = "Too many taps — only drum on the sounds"
        }
        let lastHeart = miss(delay: 2.5)
        // The captain plays it again (cards lighting up) so the right rhythm is heard.
        let b = beat
        var ev: [ToneEvent] = []
        for o in round.onsets { ev.append(ToneEvent(at: o * b, midi: 43, vel: 0.9, dur: 0.5, voice: .tom)) }
        for i in 0..<round.beatsLong { ev.append(ToneEvent(at: Double(i) * b, midi: 81, vel: 0.3, dur: 0.08, voice: .block)) }
        let tok = token
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.6) { [weak self] in
            guard let self, self.phase == .playing, self.token == tok else { return }
            self.demoT0 = ToneSynth.shared.playTimed(ev, lead: 0.1)
            self.demo = true
            guard !lastHeart else { return }
            self.next(after: 0.1 + Double(self.round.beatsLong) * b + 1.0)
        }
    }

    // MARK: Bot — drums the phrase on the audio clock (right, or with one beat skipped)

    override func botAct(correct: Bool) {
        guard phase == .playing, stage == .countIn || stage == .captain, botPlanned != token else { return }
        botPlanned = token
        var times = expected
        if !correct, !times.isEmpty { times.remove(at: LudusDice.botBelow(times.count)) }
        let now = CACurrentMediaTime()
        for t in times {
            let when = t + Double.random(in: -0.025...0.025)
            DispatchQueue.main.asyncAfter(deadline: .now() + max(0, when - now)) { [weak self] in
                self?.tap(at: CACurrentMediaTime())
            }
        }
    }
}

// MARK: View

struct GalleyDrumView: View {
    let onClose: () -> Void
    @StateObject private var model = GalleyModel()

    var body: some View {
        ArcadeShell(model: model, spec: GameID.galleyDrum.spec!, accent: Lu.tangerine, onClose: onClose,
                    backdrop: { GDSea() }) {
            // A short stage (an iPad held sideways, any phone shorter than a Pro Max): the ship, map and drum give up
            // some height so the drum stays on screen.
            GeometryReader { g in
            // (A phone goes by its whole screen, so the safe area's size — the Dynamic Island, Android's
            // shorter bars — never flips a 874-pt phone between the two layouts.)
            let short = LudusStage<EmptyView>.screen.width < 600 ? LudusStage<EmptyView>.screen.height < 900 : g.size.height < 800
            VStack(spacing: 6) {
                HUDSpace(58)
                GDShip(model: model).frame(height: short ? 172 : 230)
                    // The burst sprays at the waterline, so the praise (which floats up from ~50 pt
                    // above it) reads gold on the dark hull, not on the cream sail.
                    .feelAnchor { model.shipAnchor = CGPoint(x: $0.x, y: $0.y + (short ? 72 : 96)) }
                GDCards(model: model).frame(height: 100)
                ZStack {
                    if let l = model.lesson {
                        Text(l).font(luFont(16, .heavy)).foregroundStyle(Color(hex: 0xffe6a0))
                            .multilineTextAlignment(.center).minimumScaleFactor(0.7).lineLimit(2)
                            .padding(.horizontal, 12).padding(.vertical, 5)
                            .background(Capsule().fill(Color.black.opacity(0.5)))
                    } else {
                        SoundHint()
                    }
                }
                .frame(height: 44)
                Spacer(minLength: 0)
                GDVoyage(model: model).frame(height: short ? 104 : 128)
                Spacer(minLength: 0)
                GDDrum(model: model).frame(height: short ? 176 : 236).padding(.bottom, 4)
            }
            .padding(.horizontal, 12)
            }
        }
        .theatreSound(playing: model.phase == .playing)
    }
}

/// The sunset sea: a warm sky, a low sun, and rolling bands of waves (they scroll with the ship).
private struct GDSea: View {
    var body: some View {
        GeometryReader { g in
            let h = g.size.height
            ZStack {
                LinearGradient(colors: [Color(hex: 0x2a2a6a), Color(hex: 0xc06070), Color(hex: 0xf4a860)], startPoint: .top, endPoint: .init(x: 0.5, y: 0.42))
                Circle().fill(RadialGradient(colors: [Color(hex: 0xfff0b0), Color(hex: 0xffb050).opacity(0.0)], center: .center, startRadius: 20, endRadius: 90))
                    .frame(width: 180, height: 180).position(x: g.size.width * 0.72, y: h * 0.33)
                LinearGradient(colors: [Color(hex: 0x2a5a8a), Color(hex: 0x123050), Color(hex: 0x0a1a30)], startPoint: .top, endPoint: .bottom)
                    .frame(height: h * 0.6).position(x: g.size.width / 2, y: h * 0.7)
            }
        }
    }
}

/// The galley: a hull with a curled stern, a striped sail, rowers' heads along the rail, oars
/// that sweep on every good beat, and Captain Brutus on the stern deck counting you in.
private struct GDShip: View {
    @ObservedObject var model: GalleyModel
    @State private var oar = false
    @State private var lunge = false
    @State private var spray = 0

    var body: some View {
        TimelineView(.animation(minimumInterval: 1 / 30, paused: model.phase != .playing)) { tl in
            let now = CACurrentMediaTime()
            let t = tl.date.timeIntervalSinceReferenceDate
            // The rowers' "hup!" on every click of the count-in and your turn (read off the audio
            // clock, like the cards: no timers, nothing added to the judging).
            let hup: Double = {
                guard model.stage == .countIn || model.stage == .yours || model.stage == .captain else { return 0 }
                let p = (now - model.t0) / model.beat
                guard p >= 0 else { return 0 }
                return max(0, 1 - (p - floor(p)) * 4)
            }()
            GeometryReader { g in
                let w = g.size.width, h = g.size.height
                ZStack {
                    // Waves scrolling past (faster as the ship goes farther)
                    Canvas { c, s in
                        let speed = 30 + min(60, model.distance * 3)
                        for row in 0..<3 {
                            let y = s.height * (0.72 + Double(row) * 0.1)
                            let shift = (t * speed * (1 + Double(row) * 0.4)).truncatingRemainder(dividingBy: 60)
                            var p = Path()
                            var x = -60 - shift
                            p.move(to: CGPoint(x: x, y: y))
                            while x < s.width + 60 {
                                p.addQuadCurve(to: CGPoint(x: x + 30, y: y), control: CGPoint(x: x + 15, y: y - 7))
                                p.addQuadCurve(to: CGPoint(x: x + 60, y: y), control: CGPoint(x: x + 45, y: y + 5))
                                x += 60
                            }
                            c.stroke(p, with: .color(.white.opacity(0.25 - Double(row) * 0.05)), lineWidth: 2)
                        }
                    }
                    let bob = sin(t * 1.6) * 3
                    ZStack {
                        GDHull().fill(LinearGradient(colors: [Color(hex: 0x8a4a22), Color(hex: 0x4a220e)], startPoint: .top, endPoint: .bottom))
                            .frame(width: w * 0.86, height: h * 0.26)
                            .position(x: w * 0.5, y: h * 0.66)
                        // Eye on the bow (Roman ships wore one)
                        Circle().fill(.white).frame(width: 12, height: 12).overlay(Circle().fill(.black).frame(width: 6)).position(x: w * 0.86, y: h * 0.63)
                        // Mast + sail
                        Rectangle().fill(Color(hex: 0x5a3216)).frame(width: 6, height: h * 0.55).position(x: w * 0.48, y: h * 0.3)
                        GDSail().fill(LinearGradient(colors: [Color(hex: 0xf3e3c0), Color(hex: 0xd8c098)], startPoint: .top, endPoint: .bottom))
                            .overlay(GDSail().stroke(Color(hex: 0x8a5a2a), lineWidth: 1.5))
                            .overlay(HStack(spacing: 14) { ForEach(0..<3, id: \.self) { _ in Rectangle().fill(Color(hex: 0xb83a2a)).frame(width: 9) } }.mask(GDSail()))
                            .frame(width: w * 0.36, height: h * 0.36)
                            .position(x: w * 0.48, y: h * 0.27)
                        // Rowers' heads
                        HStack(spacing: w * 0.045) {
                            ForEach(0..<7, id: \.self) { i in
                                Circle().fill(Color(hex: 0xe0a070)).frame(width: 14, height: 14)
                                    .overlay(alignment: .top) { Capsule().fill(Color(hex: 0x3a2010)).frame(width: 14, height: 6) }
                                    .offset(x: oar ? 3 : -3, y: -4 * hup)
                            }
                        }
                        .position(x: w * 0.47, y: h * 0.53)
                        Text("Hup!").font(luFont(19, .black)).foregroundStyle(Color(hex: 0xfff3c4))
                            .shadow(color: .black.opacity(0.7), radius: 0, y: 2)
                            .scaleEffect(0.8 + 0.35 * hup)
                            .opacity(min(1, hup * 1.6))
                            .position(x: w * 0.68, y: h * 0.45 - 8 * hup)
                        // Oars
                        HStack(spacing: w * 0.045 + 10) {
                            ForEach(0..<7, id: \.self) { _ in
                                Capsule().fill(Color(hex: 0xc89a5a)).frame(width: 4, height: h * 0.34)
                                    .rotationEffect(.degrees(oar ? -32 : 26), anchor: .top)
                            }
                        }
                        .position(x: w * 0.47, y: h * 0.78)
                        // Captain Brutus on the stern
                        GDCaptain(calling: model.stage == .countIn || model.stage == .captain || model.demo)
                            .frame(width: 54, height: 66)
                            .position(x: w * 0.13, y: h * 0.42)
                        bubble(now: now).position(x: w * 0.25, y: h * 0.12)
                        // a good bar: spray off the bow, a wake churned up behind the stern
                        if spray > 0 {
                            GDSpray(seed: spray).id(spray)
                                .frame(width: w, height: h)
                                .position(x: w / 2, y: h / 2)
                        }
                    }
                    .rotationEffect(.degrees(lunge ? -3 : 0), anchor: .bottom)
                    .offset(x: lunge ? w * 0.07 : 0, y: bob)
                }
            }
        }
        .onChange(of: model.strokes) { _ in
            withAnimation(.easeOut(duration: 0.12)) { oar.toggle() }
        }
        .onChange(of: model.surge) { _ in
            guard !LudusMotion.reduced else { return }   // Reduce Motion: no lunge, no spray
            spray += 1
            withAnimation(.easeOut(duration: 0.2)) { lunge = true }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.22) {
                withAnimation(.spring(response: 0.9, dampingFraction: 0.75)) { lunge = false }
            }
        }
    }

    /// The captain's speech: the count-in numbers, "Listen!" during his phrase, "Your turn!".
    @ViewBuilder private func bubble(now: Double) -> some View {
        let b = model.beat
        let beatNow = (now - model.t0) / b
        let text: String? = {
            switch model.stage {
            case .countIn: return beatNow < 0 ? "Ready…" : "\(min(4, Int(beatNow) + 1))!"
            case .captain: return "Listen!"
            case .yours: return model.round.echo ? "Your turn!" : "Drum!"
            case .judged: return model.demo ? "Like this!" : (model.lesson == nil ? (model.timingWord.map { "Bene — \($0)" } ?? "Bene! 👍") : nil)
            case .idle: return nil
            }
        }()
        if let text {
            Text(text).font(luFont(20, .black)).foregroundStyle(Color(hex: Lu.inkDark))
                .padding(.horizontal, 12).padding(.vertical, 6)
                .background(RoundedRectangle(cornerRadius: 14).fill(.white))
                .overlay(alignment: .bottomLeading) {
                    Triangle().fill(.white).frame(width: 14, height: 12).rotationEffect(.degrees(180)).offset(x: 12, y: 10)
                }
        }
    }
}

/// A good bar's spray: white water thrown up off the bow and churned back off the stern, as the
/// galley lunges. One-shot.
private struct GDSpray: View {
    let seed: Int
    @State private var go = false
    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            ZStack {
                ForEach(0..<18, id: \.self) { i in
                    let bow = i % 3 == 0
                    let ox = bow ? w * 0.9 : w * 0.12
                    let oy = h * (bow ? 0.7 : 0.74)
                    let dx = bow ? 20 + 40 * libHash(i, seed) : -(30 + 90 * libHash(i, seed))
                    let dy = -(16 + 46 * libHash(i + 5, seed))
                    let r = 4 + 7 * libHash(i + 9, seed)
                    Circle().fill(.white.opacity(0.85))
                        .frame(width: r, height: r)
                        .position(x: ox + (go ? dx : 0), y: oy + (go ? dy : 0))
                        .opacity(go ? 0 : 1)
                }
                // the wake: a foamy streak stretching back from the stern
                Capsule().fill(LinearGradient(colors: [.white.opacity(0.0), .white.opacity(0.7)], startPoint: .leading, endPoint: .trailing))
                    .frame(width: go ? w * 0.45 : w * 0.05, height: 7)
                    .position(x: w * 0.12 - (go ? w * 0.2 : 0), y: h * 0.77)
                    .opacity(go ? 0 : 0.9)
            }
        }
        .allowsHitTesting(false)
        .onAppear { withAnimation(.easeOut(duration: 0.85)) { go = true } }
    }
}

private struct Triangle: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path(); p.move(to: CGPoint(x: r.midX, y: r.minY)); p.addLine(to: CGPoint(x: r.maxX, y: r.maxY)); p.addLine(to: CGPoint(x: r.minX, y: r.maxY)); p.closeSubpath(); return p
    }
}

private struct GDHull: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX + r.width * 0.02, y: r.minY - r.height * 0.6))     // curled stern post
        p.addQuadCurve(to: CGPoint(x: r.minX + r.width * 0.12, y: r.minY), control: CGPoint(x: r.minX - r.width * 0.04, y: r.minY))
        p.addLine(to: CGPoint(x: r.maxX - r.width * 0.02, y: r.minY))
        p.addQuadCurve(to: CGPoint(x: r.maxX - r.width * 0.12, y: r.maxY), control: CGPoint(x: r.maxX, y: r.maxY * 0.98))
        p.addLine(to: CGPoint(x: r.minX + r.width * 0.16, y: r.maxY))
        p.addQuadCurve(to: CGPoint(x: r.minX + r.width * 0.02, y: r.minY - r.height * 0.6), control: CGPoint(x: r.minX + r.width * 0.02, y: r.maxY))
        p.closeSubpath()
        return p
    }
}

private struct GDSail: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.minY))
        p.addLine(to: CGPoint(x: r.maxX, y: r.minY))
        p.addQuadCurve(to: CGPoint(x: r.maxX - r.width * 0.06, y: r.maxY), control: CGPoint(x: r.maxX + r.width * 0.1, y: r.midY))
        p.addLine(to: CGPoint(x: r.minX + r.width * 0.06, y: r.maxY))
        p.addQuadCurve(to: CGPoint(x: r.minX, y: r.minY), control: CGPoint(x: r.minX + r.width * 0.16, y: r.midY))
        p.closeSubpath()
        return p
    }
}

/// Captain Brutus: a round face under a bronze helmet with a red crest; his mouth opens to call.
private struct GDCaptain: View {
    var calling: Bool
    var body: some View {
        Canvas { c, s in
            let w = s.width, h = s.height
            // Body (red tunic)
            c.fill(Path(roundedRect: CGRect(x: w * 0.18, y: h * 0.58, width: w * 0.64, height: h * 0.42), cornerRadius: 10), with: .color(Color(hex: 0xb8302a)))
            // Face
            c.fill(Path(ellipseIn: CGRect(x: w * 0.17, y: h * 0.22, width: w * 0.66, height: h * 0.44)), with: .color(Color(hex: 0xf0c090)))
            // Helmet + crest
            var helm = Path()
            helm.addArc(center: CGPoint(x: w * 0.5, y: h * 0.36), radius: w * 0.36, startAngle: .degrees(180), endAngle: .degrees(0), clockwise: false)
            helm.closeSubpath()
            c.fill(helm, with: .linearGradient(Gradient(colors: [Color(hex: 0xf0c060), Color(hex: 0xa07020)]), startPoint: CGPoint(x: 0, y: 0), endPoint: CGPoint(x: w, y: h * 0.4)))
            var crest = Path()
            crest.addArc(center: CGPoint(x: w * 0.5, y: h * 0.2), radius: w * 0.3, startAngle: .degrees(200), endAngle: .degrees(340), clockwise: false)
            c.stroke(crest, with: .color(Color(hex: 0xd83a2a)), style: StrokeStyle(lineWidth: w * 0.14, lineCap: .round))
            // Eyes, beard, mouth
            c.fill(Path(ellipseIn: CGRect(x: w * 0.34, y: h * 0.4, width: w * 0.08, height: h * 0.07)), with: .color(.black))
            c.fill(Path(ellipseIn: CGRect(x: w * 0.58, y: h * 0.4, width: w * 0.08, height: h * 0.07)), with: .color(.black))
            c.fill(Path(ellipseIn: CGRect(x: w * 0.24, y: h * 0.5, width: w * 0.52, height: h * 0.2)), with: .color(Color(hex: 0x6a3a1a)))
            let mh = calling ? h * 0.1 : h * 0.03
            c.fill(Path(ellipseIn: CGRect(x: w * 0.42, y: h * 0.54, width: w * 0.16, height: mh)), with: .color(Color(hex: 0x3a0a0a)))
        }
    }
}

/// The rhythm as cards: each cell is as wide as its beats, with a drum dot on every sound and its
/// syllable underneath. The cell sounding now is lit (captain's phrase, your turn, the replay).
private struct GDCards: View {
    @ObservedObject var model: GalleyModel

    var body: some View {
        TimelineView(.animation(minimumInterval: 1 / 30, paused: model.phase != .playing || model.stage == .idle)) { _ in
            let now = CACurrentMediaTime()
            let r = model.round
            let total = Double(r.beatsLong)
            let starts = r.cells.indices.map { i in Double(r.cells[..<i].reduce(0) { $0 + $1.beats }) }
            // Which beat (within the phrase) is sounding now, if any.
            let pos: Double? = {
                let b = model.beat
                if model.demo { return (now - model.demoT0) / b }
                switch model.stage {
                case .captain: return (now - model.t0) / b - 4
                case .yours: return (now - model.t0) / b - model.yourStart
                default: return nil
                }
            }()
            let onsetIdx = cellOnsetIndices(r)
            GeometryReader { g in
                HStack(spacing: 6) {
                    ForEach(Array(r.cells.enumerated()), id: \.offset) { i, c in
                        let lit = pos.map { $0 >= starts[i] && $0 < starts[i] + Double(c.beats) } ?? false
                        let hidden = !r.showCards && !model.demo && model.stage != .judged
                        card(c, lit: lit, hidden: hidden, onsetIdx: onsetIdx[i])
                            .frame(width: max(10, (g.size.width - 6 * CGFloat(r.cells.count - 1)) * CGFloat(Double(c.beats) / total)))
                    }
                }
            }
        }
    }

    private func cellOnsetIndices(_ r: GDRound) -> [[Int]] {
        var k = 0
        return r.cells.map { c in defer { k += c.onsets.count }; return Array(k..<(k + c.onsets.count)) }
    }

    private func card(_ c: GDCell, lit: Bool, hidden: Bool, onsetIdx: [Int]) -> some View {
        let small = model.round.cells.count > 6
        return VStack(spacing: 4) {
            if hidden {
                Text("?").font(luFont(30, .black)).foregroundStyle(Color(hex: 0x6a4a28))
            } else {
                GeometryReader { g in
                    ZStack {
                        if c == .taa {        // a long sound: the dot rings on across both beats
                            Capsule().fill(Color(hex: 0x5a3216).opacity(0.6)).frame(width: g.size.width * 0.62, height: 6)
                                .position(x: g.size.width * 0.31 + dot(c), y: g.size.height / 2)
                        }
                        if c.onsets.isEmpty {
                            Text("🤫").font(.system(size: small ? 20 : 26)).position(x: g.size.width / 2, y: g.size.height / 2)
                        }
                        ForEach(Array(c.onsets.enumerated()), id: \.offset) { j, o in
                            let idx = onsetIdx[j]
                            let missed = model.missedOnsets.contains(idx)
                            let got = model.hitOnsets.contains(idx)
                            let x = g.size.width * CGFloat((o + 0.5 / Double(max(1, c.onsets.count)) * (c.beats == 1 ? 1 : 0)) / Double(c.beats)) + (c.beats > 1 ? dot(c) : 0)
                            let off = model.offsets[idx]
                            let good = off.map { abs($0) <= model.timingTolerance * 0.4 } ?? true
                            Circle()
                                .fill(Color(hex: missed ? Lu.coral : (got ? (good ? Lu.mint : 0xe0a030) : 0x5a3216)))
                                // Not by colour alone: a missed beat wears ✗, a beat drummed ✓.
                                .overlay {
                                    if missed || got {
                                        Image(systemName: missed ? "xmark" : "checkmark")
                                            .font(.system(size: max(7, dot(c) * 0.6), weight: .black)).foregroundStyle(.white)
                                    }
                                }
                                .frame(width: dot(c), height: dot(c))
                                .position(x: x, y: g.size.height / 2)
                            if let off {
                                GDTick(offset: off / model.timingTolerance, width: min(28, max(14, g.size.width / CGFloat(max(1, c.onsets.count)) - 4)))
                                    .position(x: x, y: max(5, g.size.height / 2 - dot(c) / 2 - 7))
                            }
                        }
                    }
                }
            }
            Text(hidden ? " " : c.label).font(luFont(small ? 14 : 19, .black)).foregroundStyle(Color(hex: 0x4a2a10))
                .lineLimit(2).minimumScaleFactor(0.7).multilineTextAlignment(.center)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .padding(.vertical, 6).padding(.horizontal, 2)
        .background(RoundedRectangle(cornerRadius: 10).fill(Color(hex: lit ? 0xffe08a : 0xf3e6c8)))
        .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color(hex: lit ? Lu.tangerine : 0x8a6a48), lineWidth: lit ? 3 : 1.5))
        .scaleEffect(lit ? 1.06 : 1)
    }

    private func dot(_ c: GDCell) -> CGFloat { c.onsets.count >= 4 ? 10 : (c.onsets.count >= 2 ? 15 : 22) }
}

/// The big drum: tap anywhere on it. The skin glows on each beat of your turn while `guide` is
/// on, and thumps (squashes) on every tap.
private struct GDDrum: View {
    @ObservedObject var model: GalleyModel
    @State private var squash = false
    @State private var down = false
    @State private var ripple = 0

    var body: some View {
        TimelineView(.animation(minimumInterval: 1 / 60, paused: model.phase != .playing || model.stage == .idle)) { _ in
            let now = CACurrentMediaTime()
            let glow: Double = {
                guard model.round.guide, model.stage == .yours || model.stage == .countIn else { return 0 }
                let p = (now - model.t0) / model.beat
                guard p >= -0.1 else { return 0 }
                let f = p - p.rounded()
                return max(0, 1 - abs(f) * 5)
            }()
            GeometryReader { g in
                let w = min(g.size.width * 0.9, 340), h = g.size.height
                ZStack {
                    // Body
                    RoundedRectangle(cornerRadius: 20)
                        .fill(LinearGradient(colors: [Color(hex: 0xa8321e), Color(hex: 0x6a1a10), Color(hex: 0xa8321e)], startPoint: .leading, endPoint: .trailing))
                        .frame(width: w, height: h * 0.55)
                        .position(x: g.size.width / 2, y: h * 0.62)
                    // Lacing
                    Canvas { c, s in
                        let n = 10
                        var p = Path()
                        for i in 0...n {
                            let x = s.width * Double(i) / Double(n)
                            p.move(to: CGPoint(x: x, y: 4)); p.addLine(to: CGPoint(x: x + s.width / Double(n) / 2, y: s.height - 4))
                            p.move(to: CGPoint(x: x + s.width / Double(n) / 2, y: s.height - 4)); p.addLine(to: CGPoint(x: x + s.width / Double(n), y: 4))
                        }
                        c.stroke(p, with: .color(Color(hex: 0xf0dcb0)), lineWidth: 2.2)
                    }
                    .frame(width: w * 0.94, height: h * 0.4).position(x: g.size.width / 2, y: h * 0.62)
                    // Bottom hoop
                    Ellipse().stroke(Color(hex: 0xd8a850), lineWidth: 6).frame(width: w, height: h * 0.16).position(x: g.size.width / 2, y: h * 0.9).mask(Rectangle().frame(height: h * 0.1).offset(y: h * 0.42))
                    // Skin
                    Ellipse()
                        .fill(RadialGradient(colors: [Color(hex: 0xfff2d0), Color(hex: 0xe0c08a)], center: .center, startRadius: 4, endRadius: w * 0.5))
                        .overlay(Ellipse().fill(Color(hex: Lu.gold).opacity(glow * 0.75)))
                        .overlay(Ellipse().stroke(Color(hex: 0xd8a850), lineWidth: 7))
                        .frame(width: w * (squash ? 1.03 : 1), height: h * 0.36 * (squash ? 0.8 : 1))
                        .position(x: g.size.width / 2, y: h * 0.34 + (squash ? 5 : 0))
                        .shadow(color: Color(hex: Lu.gold).opacity(glow), radius: 20)
                    // each tap rings out across the skin
                    if ripple > 0 {
                        GDRipple().id(ripple)
                            .frame(width: w * 0.9, height: h * 0.3)
                            .position(x: g.size.width / 2, y: h * 0.34)
                    }
                    Text("TAP").font(luFont(22, .black)).foregroundStyle(Color(hex: 0x8a5a2a).opacity(model.stage == .yours ? 0.9 : 0.35))
                        .position(x: g.size.width / 2, y: h * 0.34)
                }
                .contentShape(Rectangle())
                .gesture(DragGesture(minimumDistance: 0)
                    .onChanged { _ in
                        guard !down else { return }
                        down = true
                        model.tap(at: CACurrentMediaTime())
                    }
                    .onEnded { _ in down = false })
                .accessibilityElement(children: .ignore)
                .accessibilityLabel("Drum")
                .accessibilityHint("Tap in time with the beat")
                .accessibilityAddTraits([.isButton, .allowsDirectInteraction])
                .accessibilityAction { model.tap(at: CACurrentMediaTime()) }
            }
        }
        .onChange(of: model.skin) { _ in
            ripple += 1
            withAnimation(.easeOut(duration: 0.05)) { squash = true }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.07) { withAnimation(.spring(response: 0.2, dampingFraction: 0.4)) { squash = false } }
        }
    }
}

/// A ring spreading out over the drum skin from a tap. One-shot.
private struct GDRipple: View {
    @State private var go = false
    var body: some View {
        Ellipse().stroke(Color(hex: 0x8a5a2a).opacity(0.7), lineWidth: 3)
            .scaleEffect(go ? 1 : 0.2)
            .opacity(go ? 0 : 0.9)
            .allowsHitTesting(false)
            .onAppear { withAnimation(.easeOut(duration: 0.4)) { go = true } }
    }
}

/// One tap's timing: a little bar with a centre notch and a marker where the tap landed (left =
/// early, right = late), green when it was right on the beat.
private struct GDTick: View {
    let offset: Double          // tap error ÷ the timing window, −1 … 1
    let width: CGFloat
    var body: some View {
        let o = max(-1, min(1, offset))
        let good = abs(o) <= 0.4
        ZStack {
            Capsule().fill(Color(hex: 0x5a3216).opacity(0.25)).frame(width: width, height: 4)
            Rectangle().fill(Color(hex: 0x5a3216).opacity(0.6)).frame(width: 1.5, height: 8)
            Circle().fill(Color(hex: good ? Lu.mint : 0xe0a030)).frame(width: 7, height: 7)
                .overlay(Circle().stroke(Color(hex: 0x4a2a10), lineWidth: 1))
                .offset(x: CGFloat(o) * width / 2)
        }
        .frame(width: width, height: 9)
    }
}

/// Roman harbours, one leg per Gradus.
private let gdPorts = ["Ostia", "Neapolis", "Syracusae", "Carthago", "Alexandria", "Rhodos", "Athenae",
                       "Brundisium", "Massilia", "Gades", "Tarraco", "Roma"]

/// The chart strip in the open sea: today's leg from one port to the next, with the course
/// dotted across, buoys at each stroke of the leg, your galley (red sail) and the rival (blue),
/// and the harbour's lighthouse at the far end.
private struct GDVoyage: View {
    @ObservedObject var model: GalleyModel

    var body: some View {
        let from = gdPorts[(model.leg - 1) % gdPorts.count], to = gdPorts[model.leg % gdPorts.count]
        let per = model.perLevel(model.level)
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            let x0 = w * 0.1, x1 = w * 0.84
            let lane = { (p: Double) in x0 + (x1 - x0) * CGFloat(p) }
            ZStack {
                // The parchment chart
                RoundedRectangle(cornerRadius: 14)
                    .fill(LinearGradient(colors: [Color(hex: 0x24527e).opacity(0.9), Color(hex: 0x163a5e).opacity(0.9)], startPoint: .top, endPoint: .bottom))
                    .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(hex: 0xd8b878).opacity(0.7), lineWidth: 2))
                Canvas { c, s in
                    // Wave marks
                    for i in 0..<14 {
                        let x = Double((i * 53) % Int(max(1, s.width))), y = 18 + Double((i * 37) % Int(max(1, s.height - 30)))
                        var p = Path(); p.move(to: CGPoint(x: x, y: y))
                        p.addQuadCurve(to: CGPoint(x: x + 14, y: y), control: CGPoint(x: x + 7, y: y - 5))
                        c.stroke(p, with: .color(.white.opacity(0.18)), lineWidth: 1.5)
                    }
                    // Islands
                    for (ix, iy, r) in [(0.34, 0.2, 10.0), (0.62, 0.17, 7.0), (0.08, 0.86, 9.0)] {
                        let rect = CGRect(x: ix * s.width - r, y: iy * s.height - r * 0.6, width: r * 2, height: r * 1.2)
                        c.fill(Path(ellipseIn: rect), with: .color(Color(hex: 0xc9a86a)))
                        c.fill(Path(ellipseIn: rect.insetBy(dx: r * 0.35, dy: r * 0.25).offsetBy(dx: 0, dy: -2)), with: .color(Color(hex: 0x5f8a4a)))
                    }
                    // The course
                    for lane in [0.42, 0.66] {
                        var p = Path(); p.move(to: CGPoint(x: x0, y: s.height * lane)); p.addLine(to: CGPoint(x: x1, y: s.height * lane))
                        c.stroke(p, with: .color(Color(hex: 0xf3e3c0).opacity(0.45)), style: StrokeStyle(lineWidth: 2, dash: [4, 6]))
                    }
                }
                // Buoys: one per good bar the leg needs
                ForEach(1..<per, id: \.self) { i in
                    Circle().fill(Color(hex: Double(i) / Double(per) <= model.youPos ? Lu.gold : 0xd8d0c0)).frame(width: 7, height: 7)
                        .position(x: lane(Double(i) / Double(per)), y: h * 0.42)
                }
                // Ports
                Text(from).font(luFont(14, .heavy)).foregroundStyle(Color(hex: 0xf3e3c0).opacity(0.9))
                    .lineLimit(1).fixedSize()
                    .frame(width: w - 16, alignment: .leading)
                    .position(x: w / 2, y: h * 0.13)
                GDLighthouse().frame(width: 26, height: 46)
                    .position(x: w * 0.92, y: h * 0.5)
                Text("⚓ " + to).font(luFont(15, .black)).foregroundStyle(Color(hex: Lu.gold))
                    .lineLimit(1).fixedSize()
                    .frame(width: w - 16, alignment: .trailing)
                    .position(x: w / 2, y: h * 0.13)
                // The rival (blue sail) and you (red stripes)
                GDMiniShip(sail: 0x3a7ac8, stripe: 0xdbe8f5)
                    .frame(width: 40, height: 30)
                    .position(x: lane(model.rivalPos), y: h * 0.66 - 8)
                    .animation(.easeInOut(duration: 0.9), value: model.rivalPos)
                GDMiniShip(sail: 0xf3e3c0, stripe: 0xb83a2a)
                    .frame(width: 46, height: 34)
                    .position(x: lane(model.youPos), y: h * 0.42 - 10)
                    .animation(.spring(response: 0.7, dampingFraction: 0.75), value: model.youPos)
                // Leg title / docking news
                Text(model.docked ?? "Leg \(model.leg): race to \(to)!")
                    .font(luFont(13, .heavy)).foregroundStyle(Color(hex: Lu.ink))
                    .padding(.horizontal, 10).padding(.vertical, 3)
                    .background(Capsule().fill(Color.black.opacity(0.35)))
                    .position(x: w * 0.47, y: h * 0.88)
                    .lineLimit(1).minimumScaleFactor(0.7)
            }
        }
    }
}

/// A small galley seen side-on, for the chart.
private struct GDMiniShip: View {
    let sail: UInt, stripe: UInt
    var body: some View {
        Canvas { c, s in
            let w = s.width, h = s.height
            var hull = Path()
            hull.move(to: CGPoint(x: 0, y: h * 0.62)); hull.addLine(to: CGPoint(x: w, y: h * 0.62))
            hull.addQuadCurve(to: CGPoint(x: w * 0.8, y: h * 0.92), control: CGPoint(x: w * 0.95, y: h * 0.9))
            hull.addLine(to: CGPoint(x: w * 0.15, y: h * 0.92))
            hull.addQuadCurve(to: CGPoint(x: 0, y: h * 0.62), control: CGPoint(x: w * 0.02, y: h * 0.9))
            c.fill(hull, with: .color(Color(hex: 0x6a3a1a)))
            c.fill(Path(CGRect(x: w * 0.47, y: h * 0.05, width: 2, height: h * 0.6)), with: .color(Color(hex: 0x3a2010)))
            let sailRect = CGRect(x: w * 0.27, y: h * 0.08, width: w * 0.44, height: h * 0.44)
            c.fill(Path(roundedRect: sailRect, cornerRadius: 3), with: .color(Color(hex: sail)))
            c.fill(Path(CGRect(x: sailRect.midX - 2, y: sailRect.minY, width: 4, height: sailRect.height)), with: .color(Color(hex: stripe)))
            for i in 0..<4 {
                var o = Path(); let x = w * (0.2 + Double(i) * 0.17)
                o.move(to: CGPoint(x: x, y: h * 0.8)); o.addLine(to: CGPoint(x: x - 4, y: h))
                c.stroke(o, with: .color(Color(hex: 0xc89a5a)), lineWidth: 1.2)
            }
        }
    }
}

/// The harbour's lighthouse (a Pharos in miniature): stone tiers and a fire on top.
private struct GDLighthouse: View {
    var body: some View {
        Canvas { c, s in
            let w = s.width, h = s.height
            c.fill(Path(ellipseIn: CGRect(x: w * 0.2, y: 0, width: w * 0.6, height: h * 0.22)), with: .radialGradient(
                Gradient(colors: [Color(hex: 0xfff0a0), Color(hex: 0xffa040).opacity(0)]), center: CGPoint(x: w / 2, y: h * 0.11), startRadius: 1, endRadius: w * 0.4))
            c.fill(Path(CGRect(x: w * 0.38, y: h * 0.16, width: w * 0.24, height: h * 0.2)), with: .color(Color(hex: 0xe8dcc0)))
            c.fill(Path(CGRect(x: w * 0.3, y: h * 0.36, width: w * 0.4, height: h * 0.26)), with: .color(Color(hex: 0xd8c8a0)))
            c.fill(Path(CGRect(x: w * 0.2, y: h * 0.62, width: w * 0.6, height: h * 0.38)), with: .color(Color(hex: 0xc8b488)))
        }
    }
}
