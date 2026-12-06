import SwiftUI

// MARK: - Echo's Cave (Theatre · Music) — sing it back by ear
//
// Deep in a cave lives Echo, a little glowing spirit who can only repeat what she hears — and who
// loves to be echoed back. Singing crystals grow from the cave pool, BIG ones low and small ones
// high, each note always the same colour (C red, D orange, E yellow … like a classroom's bells).
// Echo sings — mostly the openings of songs every child knows (Hot Cross Buns, Mary Had a Little
// Lamb, Frère Jacques, Twinkle Twinkle, Jingle Bells, Ode to Joy …) in their real rhythms — and
// you play it back by tapping the crystals in order. Get it right and she names the song.
// A wrong crystal: she flies to the right one, it lights and sings, and she sings the whole tune
// again WITH the lights on, so the miss is heard as well as seen.
//
// Continuous ladder (all off `d`):
//   1     HIGH or LOW: two crystals an octave apart, one or two notes, lit as she sings
//   1.2   songs fade in — the first phrase of the easy ones (E D C), crystals lit as she sings;
//         more of each song as `d` climbs (≈14 notes by 7.5); the cave grows decoy crystals
//         either side of the tune from ~4
//   2.5   LIGHTS OUT fades in: she sings in the dark (only her first note lights, as a
//         starting pitch, until ~5) — ~70% of tunes by 4.3, ~90% by 8; a miss replays it lit
//   3.2   a made-up tune now and then (a minority, ≤ ~20%): 4 → 8 crystals, mostly steps
//   4     letter names under the crystals (they stay for the run once shown)
//   5.5   WRONG NOTE: she sings a famous song with one note wrong — tap the bead of the note
//         that was wrong (one 🔁 hear-again); she then sings it right with the lights on
//   tempo 88 → 132 bpm by 9

/// One colour per letter (C D E F G A B), C5 red again.
private let ecHues: [UInt] = [0xff5a5a, 0xff9a3a, 0xffd23a, 0x6ad86a, 0x3ad0c8, 0x4a9aff, 0xc36aff]
private func ecHue(_ midi: Int) -> UInt { ecHues[whiteKeyName(midi).letter] }

/// White keys from `lo` to `hi` (MIDI).
private func ecWhites(_ lo: Int, _ hi: Int) -> [Int] { (lo...hi).filter { !isBlackKey($0) } }

private enum ECStage: Equatable { case idle, singing, yours, done }
private enum ECKind: Equatable { case highLow, song, random, oddNote }

@MainActor
private final class EchoModel: ArcadeModel {
    @Published var pitches: [Int] = [60, 72]
    @Published var tune: [Int] = []          // crystal indices
    @Published var beats: [Double] = []      // each note's length (quarter beats)
    @Published var kind = ECKind.highLow
    @Published var song: FolkSong?
    @Published var stage = ECStage.idle
    @Published var lit: Int?                 // the crystal ringing now
    @Published var bead: Int?                // the note (position in the tune) sounding now
    @Published var echoAt: Int?              // which crystal Echo hovers over (nil = centre)
    @Published var played = 0                // how many notes of the tune you've got right
    @Published var wrong: Int?
    @Published var dark = false              // ear only: crystals don't light while she sings
    @Published var showNames = false
    @Published var twirl = 0
    @Published var sad = false
    @Published var lesson: String?
    @Published var cheer: String?            // the song's name on a right echo
    // Wrong-note rounds
    @Published var oddAt: Int?               // the note she sang wrong
    @Published var oddSung: [Int] = []       // what she actually sang (crystal indices)
    @Published var beadPicked: Int?
    @Published var replaysLeft = 0
    private var bpm = 88.0
    private var token = 0

    /// About 75 s a level for a child: ~5 s a tune at I → 16–20 s by VI (longer tunes): 8, then 6 from III, 4 from V (40–75 s).
    override func perLevel(_ level: Int) -> Int { level <= 2 ? 8 : (level <= 4 ? 6 : 4) }

    init() { super.init(key: GameID.echoCave.rawValue) }
    override func onBegin() { showNames = d >= 4; next(after: 0.7) }

    var beat: Double { 60 / bpm }

    // MARK: Building a round

    /// Weights of the four kinds at this `d`.
    func kindWeights() -> [Double] {
        [ramp(1, 0.08, from: 1.2, to: 2.4) * (d < 3.5 ? 1 : 0),
         ramp(0, 1, from: 1.2, to: 2.0),
         ramp(0, 0.28, from: 3.2, to: 5),
         ramp(0, 0.45, from: 5.5, to: 7)]
    }

    func pickKind() -> ECKind {
        let w = kindWeights()
        var r = Double.random(in: 0..<w.reduce(0, +))
        for (i, x) in w.enumerated() { if r < x { return [.highLow, .song, .random, .oddNote][i] }; r -= x }
        return .song
    }

    /// The longest opening of a song that fits `cap` notes (≥ 2 different pitches), or nil.
    func songOpening(_ s: FolkSong, cap: Int) -> [SongNote]? {
        var best: [SongNote]?
        for k in 1...s.written.count where s.count(k) <= cap {
            let o = s.opening(k)
            if Set(o.map(\.midi)).count >= 2 { best = o }
        }
        return best
    }

    struct Round { var kind: ECKind; var song: FolkSong?; var pitches: [Int]; var tune: [Int]; var beats: [Double]; var odd: (at: Int, sung: [Int])? }

    func makeRound(_ k: ECKind) -> Round {
        switch k {
        case .highLow:
            let len = chance(1, from: 1.4, to: 2.2) ? 2 : 1
            var t = (0..<len).map { _ in Int.random(in: 0..<2) }
            if len == 2 && t[0] == t[1] && Bool.random() { t[1] = 1 - t[0] }
            return Round(kind: k, song: nil, pitches: [60, 72], tune: t, beats: t.map { _ in 1.5 }, odd: nil)
        case .random:
            let n = rampInt(4, 8, from: 3.2, to: 7.5)
            let ps = Array(ecWhites(60, 72).prefix(n))
            let len = rampInt(3, 7, from: 3.2, to: 9.5)
            var t = [Int.random(in: 0..<n)]
            while t.count < len {
                let nx = Double.random(in: 0..<1) < 0.75 ? t.last! + [-2, -1, -1, 0, 1, 1, 2].randomElement()! : Int.random(in: 0..<n)
                t.append(max(0, min(n - 1, nx)))
            }
            if Set(t).count == 1 { t[t.count - 1] = t[0] == 0 ? 1 : t[0] - 1 }
            return Round(kind: k, song: nil, pitches: ps, tune: t, beats: t.map { _ in 1 }, odd: nil)
        case .song, .oddNote:
            let odd = k == .oddNote
            let cap = odd ? max(7, rampInt(7, 11, from: 5.5, to: 9)) : rampInt(3, 14, from: 1.2, to: 7.5)
            let pool = folkSongs.filter { (!odd || $0.famous) && songOpening($0, cap: cap).map { !odd || $0.count >= 6 } == true }
            let s = pool.filter { $0.name != song?.name }.randomElement() ?? pool.randomElement() ?? folkSongs[0]
            let notes = songOpening(s, cap: cap) ?? s.opening(1)
            // The crystals: the tune's own span (at least 3), plus decoys either side as `d` climbs.
            var lo = notes.map(\.midi).min()!, hi = notes.map(\.midi).max()!
            let extra = odd ? 1 : rampInt(0, 2, from: 4, to: 7)
            for _ in 0..<extra { if lo > 60 { lo = ecWhites(60, lo).dropLast().last ?? lo }; if hi < 72 { hi = ecWhites(hi, 72).dropFirst().first ?? hi } }
            while ecWhites(lo, hi).count < 3 { if hi < 72 { hi = ecWhites(hi, 72).dropFirst().first! } else { lo = ecWhites(60, lo).dropLast().last! } }
            let ps = ecWhites(lo, hi)
            let t = notes.map { ps.firstIndex(of: $0.midi)! }
            var oddInfo: (Int, [Int])?
            if odd {
                // One note (never the first two — they set the key) moved a step or two off.
                let at = Int.random(in: 2..<t.count)
                var sung = t
                let moves = [-2, -1, 1, 2].map { t[at] + $0 }.filter { $0 >= 0 && $0 < ps.count }
                sung[at] = moves.randomElement()!
                oddInfo = (at, sung)
            }
            return Round(kind: k, song: s, pitches: ps, tune: t, beats: notes.map(\.beats), odd: oddInfo)
        }
    }

    func next(after delay: Double) {
        token += 1
        let tok = token
        stage = .idle
        DispatchQueue.main.asyncAfter(deadline: .now() + delay) { [weak self] in
            guard let self, self.phase == .playing, self.token == tok else { return }
            var k = self.pickKind()
            #if DEBUG
            if let f = ProcessInfo.processInfo.environment["LUDUS_EC_KIND"].flatMap(Int.init) { k = [.highLow, .song, .random, .oddNote][f] }   // screenshots
            #endif
            let r = self.makeRound(k)
            self.kind = r.kind; self.song = r.song; self.pitches = r.pitches; self.tune = r.tune; self.beats = r.beats
            self.oddAt = r.odd?.at; self.oddSung = r.odd?.sung ?? []
            self.beadPicked = nil; self.replaysLeft = r.kind == .oddNote ? 1 : 0
            self.bpm = self.ramp(88, 132, to: 9)
            // Lights out: 0 → 70% (2.5 → 4.3), → 90% by 8. Wrong-note rounds are always dark.
            let pDark = self.ramp(0, 0.7, from: 2.5, to: 4.3) + self.ramp(0, 0.2, from: 6.5, to: 8)
            self.dark = r.kind == .oddNote || (r.kind != .highLow && Double.random(in: 0..<1) < pDark)
            self.showNames = self.showNames || self.d >= 4     // once learned, the names stay for the run
            self.played = 0; self.wrong = nil; self.sad = false; self.lesson = nil; self.cheer = nil
            let starter = self.dark && r.kind != .oddNote && Double.random(in: 0..<1) < self.ramp(1, 0, from: 4.2, to: 5.5)
            self.sing(r.kind == .oddNote ? self.oddSung : self.tune, lights: !self.dark, firstLit: starter) { [weak self] in
                self?.stage = .yours; self?.echoAt = nil
            }
        }
    }

    /// Echo sings `notes` (crystal indices) in the round's rhythm; crystals light unless `lights`
    /// is off (`firstLit` still shows her starting note), and she floats along.
    func sing(_ notes: [Int], lights: Bool, firstLit: Bool = false, then: @escaping () -> Void) {
        stage = .singing
        let tok = token
        var at = 0.0
        var ev: [ToneEvent] = [], onsets: [Double] = []
        for (i, c) in notes.enumerated() {
            let len = beats[i] * beat
            onsets.append(at)
            ev.append(ToneEvent(at: at, midi: pitches[c], vel: 0.72, dur: max(0.35, len * 1.25), voice: .chime))
            at += len
        }
        ToneSynth.shared.play(ev)
        for (i, c) in notes.enumerated() {
            DispatchQueue.main.asyncAfter(deadline: .now() + onsets[i]) { [weak self] in
                guard let self, self.phase == .playing, self.token == tok else { return }
                self.bead = i
                if lights || (firstLit && i == 0) { self.lit = c; self.echoAt = lights ? c : nil } else { self.lit = nil; self.echoAt = nil }
            }
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + at + 0.1) { [weak self] in
            guard let self, self.phase == .playing, self.token == tok else { return }
            self.lit = nil; self.bead = nil
            then()
        }
    }

    // MARK: Playing back

    func tap(_ i: Int) {
        guard phase == .playing, stage == .yours, kind != .oddNote, i < pitches.count else { return }
        ToneSynth.shared.play([ToneEvent(midi: pitches[i], vel: 0.75, dur: 0.9, voice: .chime)])
        flash(i)
        if tune[played] == i {
            played += 1
            if played == tune.count {
                stage = .done
                twirl += 1
                Sfx.play(.sparkle, volume: 0.6)
                if let s = song { cheer = "\(s.emoji) \(s.name)!" }
                hit()
                next(after: song == nil ? 1.3 : 2.0)
            }
        } else {
            stage = .done
            wrong = i
            sad = true
            let want = tune[played]
            lesson = ecLesson(tapped: i, want: want)
            let lastHeart = miss(delay: 3.0)
            let tok = token
            // Show the right crystal, then sing the whole tune again with the lights on.
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) { [weak self] in
                guard let self, self.phase == .playing, self.token == tok else { return }
                self.echoAt = want; self.lit = want
                ToneSynth.shared.play([ToneEvent(midi: self.pitches[want], vel: 0.75, dur: 0.9, voice: .chime)])
            }
            DispatchQueue.main.asyncAfter(deadline: .now() + 1.5) { [weak self] in
                guard let self, self.phase == .playing, self.token == tok else { return }
                self.lit = nil; self.dark = false
                self.sing(self.tune, lights: true) { [weak self] in
                    guard let self, !lastHeart else { return }
                    self.stage = .done
                    self.next(after: 0.8)
                }
            }
        }
    }

    /// Wrong-note rounds: which note (bead) was wrong?
    func pickBead(_ i: Int) {
        guard phase == .playing, stage == .yours, kind == .oddNote, let odd = oddAt, i < tune.count else { return }
        stage = .done
        beadPicked = i
        let right = i == odd
        let should = whiteKeyName(pitches[tune[odd]]).name, sang = whiteKeyName(pitches[oddSung[odd]]).name
        let dir = tune[odd] > oddSung[odd] ? "higher ⬆️" : "lower ⬇️"
        var lastHeart = false
        if right {
            twirl += 1
            Sfx.play(.sparkle, volume: 0.6)
            lesson = "Yes! Note \(odd + 1) should go \(dir)" + (showNames ? " — \(should), not \(sang)" : "")
            hit()
        } else {
            sad = true
            lesson = "It was note \(odd + 1) — it should go \(dir)" + (showNames ? " (\(should), not \(sang))" : "")
            lastHeart = miss(delay: 3.5)
        }
        // Then she sings it the right way, lit, so the fix is heard.
        let tok = token
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.9) { [weak self] in
            guard let self, self.phase == .playing, self.token == tok else { return }
            self.dark = false
            self.sing(self.tune, lights: true) { [weak self] in
                guard let self, !lastHeart else { return }
                if let s = self.song, right { self.cheer = "\(s.emoji) \(s.name)!" }
                self.stage = .done
                self.next(after: 1.2)
            }
        }
    }

    func replayOdd() {
        guard phase == .playing, stage == .yours, kind == .oddNote, replaysLeft > 0 else { return }
        replaysLeft -= 1
        sing(oddSung, lights: false) { [weak self] in self?.stage = .yours }
    }

    private func ecLesson(tapped: Int, want: Int) -> String {
        let higher = pitches[want] > pitches[tapped]
        if kind == .highLow { return higher ? "She sang HIGH — the small crystal" : "She sang LOW — the big crystal" }
        return "Note \(played + 1) was \(higher ? "higher ⬆️" : "lower ⬇️")" + (showNames ? " — \(whiteKeyName(pitches[want]).name)" : "")
    }

    @Published var flashKey = 0
    @Published var flashIdx: Int?
    private func flash(_ i: Int) {
        flashIdx = i; flashKey += 1
        let k = flashKey
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.3) { [weak self] in if self?.flashKey == k { self?.flashIdx = nil } }
    }

    /// One decision per tune (not per note): a wrong tune misses ONE note, at a random place in it.
    private var botFor = -1, botSlipAt: Int?
    override func botAct(correct: Bool) {
        guard phase == .playing, stage == .yours else { return }
        if botFor != token {
            botFor = token
            botSlipAt = correct ? nil : Int.random(in: 0..<max(1, tune.count))
        }
        if kind == .oddNote, let odd = oddAt {
            let others = tune.indices.filter { $0 != odd }
            pickBead(botSlipAt == nil || others.isEmpty ? odd : others.randomElement()!)
            return
        }
        guard played < tune.count else { return }
        let want = tune[played]
        let wrongs = pitches.indices.filter { $0 != want }
        tap(botSlipAt != played || wrongs.isEmpty ? want : wrongs.randomElement()!)
    }
}

// MARK: View

struct EchoCaveView: View {
    let onClose: () -> Void
    @StateObject private var model = EchoModel()

    var body: some View {
        ArcadeShell(model: model, spec: GameID.echoCave.spec!, accent: Lu.sky, onClose: onClose,
                    backdrop: { ECCave() }) {
            GeometryReader { g in
                VStack(spacing: 0) {
                    HUDSpace(64)
                    ECStatus(model: model).frame(height: 44)
                    if model.kind == .oddNote {
                        ECBeads(model: model).frame(height: 64).padding(.top, 8)
                    }
                    ZStack(alignment: .bottom) {
                        ECCrystals(model: model)
                        ECSpirit(model: model, width: g.size.width)
                    }
                    .frame(maxHeight: .infinity)
                    ZStack {
                        if let c = model.cheer {
                            Text("🎶 " + c).font(luSerif(22, .black)).foregroundStyle(Color(hex: Lu.inkDark))
                                .multilineTextAlignment(.center).minimumScaleFactor(0.7).lineLimit(2)
                                .padding(.horizontal, 18).padding(.vertical, 8)
                                .background(Capsule().fill(LinearGradient(colors: [Color(hex: 0xffe9a0), Color(hex: Lu.gold)], startPoint: .top, endPoint: .bottom)))
                                .shadow(color: Color(hex: Lu.gold).opacity(0.7), radius: 12)
                                .motionSafeTransition(.scale.combined(with: .opacity))
                        } else if let l = model.lesson {
                            Text(l).font(luFont(17, .heavy)).foregroundStyle(Color(hex: 0xd8f0ff))
                                .multilineTextAlignment(.center).minimumScaleFactor(0.7).lineLimit(2)
                                .padding(.horizontal, 14).padding(.vertical, 6)
                                .background(Capsule().fill(Color.black.opacity(0.45)))
                        } else if model.kind == .oddNote && model.stage == .yours && model.replaysLeft > 0 {
                            ReplayButton { model.replayOdd() }
                        } else { SoundHint() }
                    }
                    .frame(height: 60).padding(.bottom, 8)
                    .animation(LudusMotion.anim(.spring(response: 0.35, dampingFraction: 0.6)), value: model.cheer)
                }
            }
            .padding(.horizontal, 4)
        }
        .theatreSound(playing: model.phase == .playing)
        #if DEBUG
        .onAppear { if ProcessInfo.processInfo.environment["LUDUS_SELFCHECK"] != nil { ecSelfCheck(model) } }
        #endif
    }
}

/// "Listen…" / "Ears only!" / your progress through the tune as dots.
private struct ECStatus: View {
    @ObservedObject var model: EchoModel
    var body: some View {
        HStack(spacing: 10) {
            Text(text).font(luFont(20, .black)).foregroundStyle(Color(hex: Lu.ink))
                .lineLimit(1).minimumScaleFactor(0.7)
            if model.kind != .oddNote {
                HStack(spacing: 5) {
                    ForEach(0..<model.tune.count, id: \.self) { i in
                        Circle().fill(Color(hex: i < model.played ? Lu.mint : 0x3a4a7a))
                            .overlay(Circle().stroke(Color.white.opacity(0.5), lineWidth: 1))
                            .frame(width: 11, height: 11)
                    }
                }
            }
        }
        .padding(.horizontal, 16).padding(.vertical, 6)
        .background(Capsule().fill(Color.black.opacity(0.3)))
    }

    private var text: String {
        switch model.stage {
        case .singing: return model.kind == .oddNote ? "👂 One note is WRONG…" : (model.dark ? "🌑 Lights out — listen…" : "👂 Listen…")
        case .yours: return model.kind == .oddNote ? "Which note was wrong?" : (model.dark ? "👂 By ear — your turn!" : "Your turn!")
        default: return " "
        }
    }
}

/// Wrong-note rounds: one bead per note of the song, lighting in time as she sings; tap the bead
/// of the note that sounded wrong.
private struct ECBeads: View {
    @ObservedObject var model: EchoModel
    var body: some View {
        GeometryReader { g in
            let n = max(1, model.tune.count)
            let size = min(44, (g.size.width - 16) / CGFloat(n) - 4)
            HStack(spacing: 4) {
                ForEach(0..<n, id: \.self) { i in
                    let on = model.bead == i
                    let picked = model.beadPicked == i
                    let isOdd = model.oddAt == i && model.beadPicked != nil
                    let fill: UInt = isOdd ? Lu.mint : (picked ? Lu.coral : (on ? 0xbfe6ff : 0x2a3a6a))
                    Text("♪").font(.system(size: size * 0.5, weight: .bold))
                        .foregroundStyle(Color(hex: on || isOdd || picked ? Lu.inkDark : 0xbfe6ff))
                        .frame(width: size, height: size)
                        .background(Circle().fill(Color(hex: fill)))
                        .overlay(Circle().stroke(Color.white.opacity(0.6), lineWidth: 1.5))
                        // Not by colour alone: ✓ on the wrong-sung note, ✗ on a wrong pick.
                        .answerMark(isOdd ? .right : (picked ? .wrong : nil), size: max(16, size * 0.45), inset: 4)
                        .scaleEffect(on ? 1.15 : 1)
                        .animation(.spring(response: 0.18, dampingFraction: 0.55), value: on)
                        .frame(width: size + 4, height: 60)
                        .contentShape(Rectangle())
                        .onTapGesture { model.pickBead(i) }
                        .accessibilityElement(children: .ignore)
                        .accessibilityLabel("Note \(i + 1)")
                        .accessibilityValue(isOdd ? "The wrong note" : (picked ? "Not this one" : ""))
                        .accessibilityAddTraits(.isButton)
                }
            }
            .frame(width: g.size.width)
        }
    }
}

/// The cave: a blue-violet hollow, stalactites hanging from the roof, and a dark still pool.
private struct ECCave: View {
    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            ZStack {
                RadialGradient(colors: [Color(hex: 0x2a3a7a), Color(hex: 0x141a40), Color(hex: 0x080a1c)], center: .init(x: 0.5, y: 0.45), startRadius: 20, endRadius: h * 0.7)
                Canvas { c, s in
                    // Stalactites
                    let tips: [(Double, Double, Double)] = [(0.04, 0.1, 0.16), (0.14, 0.06, 0.24), (0.27, 0.08, 0.13), (0.38, 0.05, 0.19), (0.52, 0.07, 0.1),
                                                          (0.63, 0.06, 0.21), (0.75, 0.09, 0.14), (0.86, 0.05, 0.26), (0.96, 0.08, 0.12)]
                    for (x, hw, len) in tips {
                        var p = Path()
                        p.move(to: CGPoint(x: (x - hw) * s.width, y: 0))
                        p.addQuadCurve(to: CGPoint(x: x * s.width, y: len * s.height), control: CGPoint(x: (x - hw * 0.3) * s.width, y: len * 0.6 * s.height))
                        p.addQuadCurve(to: CGPoint(x: (x + hw) * s.width, y: 0), control: CGPoint(x: (x + hw * 0.3) * s.width, y: len * 0.6 * s.height))
                        p.closeSubpath()
                        c.fill(p, with: .linearGradient(Gradient(colors: [Color(hex: 0x1a1a3a), Color(hex: 0x3a4a8a)]),
                                                        startPoint: CGPoint(x: 0, y: 0), endPoint: CGPoint(x: 0, y: len * s.height)))
                        c.fill(Path(ellipseIn: CGRect(x: x * s.width - 2, y: len * s.height + 6, width: 4, height: 6)), with: .color(Color(hex: 0x8ad0ff).opacity(0.6)))
                    }
                    // Back wall rocks
                    var rock = Path()
                    rock.move(to: CGPoint(x: 0, y: s.height * 0.62))
                    rock.addCurve(to: CGPoint(x: s.width, y: s.height * 0.6), control1: CGPoint(x: s.width * 0.3, y: s.height * 0.52), control2: CGPoint(x: s.width * 0.7, y: s.height * 0.68))
                    rock.addLine(to: CGPoint(x: s.width, y: s.height)); rock.addLine(to: CGPoint(x: 0, y: s.height)); rock.closeSubpath()
                    c.fill(rock, with: .color(Color(hex: 0x10142e)))
                }
                // The pool
                Ellipse().fill(LinearGradient(colors: [Color(hex: 0x1a3a6a), Color(hex: 0x0a1630)], startPoint: .top, endPoint: .bottom))
                    .frame(width: w * 1.3, height: h * 0.2).position(x: w / 2, y: h * 0.86)
                Ellipse().stroke(Color(hex: 0x6ab0ff).opacity(0.25), lineWidth: 2)
                    .frame(width: w * 1.1, height: h * 0.14).position(x: w / 2, y: h * 0.86)
            }
        }
    }
}

/// The crystals: a row standing in the pool, each as tall as its note is low (C4 tallest, C5
/// smallest — the same height every round) and coloured by its letter. Each column — the whole
/// strip, not just the gem — is the tap target. In the dark they turn to ice.
private struct ECCrystals: View {
    @ObservedObject var model: EchoModel

    var body: some View {
        GeometryReader { g in
            let n = model.pitches.count
            let cw = g.size.width / CGFloat(max(1, n))
            HStack(alignment: .bottom, spacing: 0) {
                ForEach(0..<n, id: \.self) { i in
                    let midi = model.pitches[i]
                    let ch = g.size.height * (0.3 + 0.34 * CGFloat(72 - midi) / 12)      // big = low
                    let on = model.lit == i || model.flashIdx == i
                    let isWrong = model.wrong == i
                    let hue: UInt = model.dark && !on ? 0xbfe6ff : ecHue(midi)
                    VStack(spacing: 4) {
                        ECGem()
                            .fill(LinearGradient(colors: [Color(hex: hue).opacity(on ? 1 : 0.6), Color(hex: hue).opacity(on ? 0.8 : 0.28)],
                                                 startPoint: .top, endPoint: .bottom))
                            .overlay(ECGem().stroke(Color.white.opacity(on ? 0.95 : 0.45), lineWidth: on ? 3 : 1.5))
                            .overlay(ECFacets().stroke(Color.white.opacity(0.3), lineWidth: 1))
                            // ✗ on a wrong crystal; ✓ on the right one while it lights after the miss.
                            .overlay(isWrong ? AnswerMark(verdict: .wrong, size: 34) : nil)
                            .overlay(!isWrong && model.wrong != nil && model.lit == i ? AnswerMark(verdict: .right, size: 34) : nil)
                            .frame(width: min(cw * 0.86, 96), height: ch)
                            .shadow(color: Color(hex: hue).opacity(on ? 1 : 0), radius: on ? 22 : 0)
                            .scaleEffect(on ? 1.07 : 1, anchor: .bottom)
                            .animation(.spring(response: 0.18, dampingFraction: 0.5), value: on)
                        Text(model.showNames ? whiteKeyName(midi).name : " ")
                            .font(luSerif(20, .black)).foregroundStyle(Color(hex: 0xd8ecff))
                    }
                    .frame(width: cw)
                    .frame(maxHeight: .infinity, alignment: .bottom)
                    .contentShape(Rectangle())
                    .onTapGesture { model.tap(i) }
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel(model.showNames ? "Crystal \(whiteKeyName(midi).name)" : "Crystal \(i + 1) of \(n)")
                    .accessibilityHint(i == 0 ? "Biggest, lowest note" : (i == n - 1 ? "Smallest, highest note" : ""))
                    .accessibilityAddTraits(.isButton)
                }
            }
            .opacity(model.kind == .oddNote && model.stage != .done ? 0.75 : 1)
        }
        .padding(.bottom, 6)
    }
}

#if DEBUG
/// LUDUS_SELFCHECK: the song tables match their hand-written melodies; across the ladder every
/// round's tune lands on its own crystals (songs: exactly the written notes), crystals are white
/// keys in order, wrong-note rounds change exactly one note (not the first two) by a step or two.
@MainActor private func ecSelfCheck(_ m: EchoModel) {
    var fails = theatreTheoryCheck() + folkSongCheck()
    var kinds: [ECKind: Int] = [:]
    for i in 0..<4000 {
        let lv = 1 + i % 11
        m.level = lv; m.startLevel = lv
        let k = m.pickKind()
        let r = m.makeRound(k)
        kinds[k, default: 0] += 1
        if r.tune.isEmpty || r.tune.count != r.beats.count || r.tune.contains(where: { $0 < 0 || $0 >= r.pitches.count }) { fails.append("tune \(k)"); continue }
        if r.pitches != r.pitches.sorted() || r.pitches.contains(where: isBlackKey) || r.pitches.first! < 60 || r.pitches.last! > 72 { fails.append("crystals \(r.pitches)") }
        if r.pitches.count > 8 || r.pitches.count < 2 { fails.append("crystal count \(r.pitches.count)") }
        if let s = r.song {
            let got = r.tune.map { r.pitches[$0] }
            let full = s.opening(s.written.count).map(\.midi)
            if Array(full.prefix(got.count)) != got { fails.append("song \(s.name)") }
            if Set(got).count < 2 { fails.append("one-note \(s.name)") }
        }
        if k == .oddNote {
            guard let o = r.odd, let s = r.song else { fails.append("odd missing"); continue }
            let diffs = r.tune.indices.filter { r.tune[$0] != o.sung[$0] }
            if diffs != [o.at] || o.at < 2 || abs(r.tune[o.at] - o.sung[o.at]) > 2 || !s.famous { fails.append("odd \(s.name) \(diffs)") }
        }
    }
    if kinds[.oddNote, default: 0] == 0 || kinds[.random, default: 0] == 0 || kinds[.song, default: 0] < 1000 { fails.append("kind mix \(kinds)") }
    m.level = 1; m.startLevel = 1
    NSLog("EchoCave self-check: %@ (kinds %@)", fails.isEmpty ? "PASS" : "FAIL \(Array(Set(fails)).prefix(10))", "\(kinds)")
}
#endif

private struct ECGem: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.midX, y: r.minY))
        p.addLine(to: CGPoint(x: r.maxX, y: r.minY + r.width * 0.55))
        p.addLine(to: CGPoint(x: r.maxX - r.width * 0.08, y: r.maxY))
        p.addLine(to: CGPoint(x: r.minX + r.width * 0.08, y: r.maxY))
        p.addLine(to: CGPoint(x: r.minX, y: r.minY + r.width * 0.55))
        p.closeSubpath()
        return p
    }
}

private struct ECFacets: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.midX, y: r.minY)); p.addLine(to: CGPoint(x: r.midX - r.width * 0.12, y: r.maxY))
        p.move(to: CGPoint(x: r.minX, y: r.minY + r.width * 0.55)); p.addLine(to: CGPoint(x: r.midX - r.width * 0.12, y: r.minY + r.width * 0.9))
        p.addLine(to: CGPoint(x: r.maxX, y: r.minY + r.width * 0.55))
        return p
    }
}

/// Echo: a round glowing spirit with big eyes, a wispy tail, and a mouth that opens into an "o"
/// as she sings. She floats over the crystal she's singing, twirls when echoed right, droops on
/// a miss.
private struct ECSpirit: View {
    @ObservedObject var model: EchoModel
    let width: CGFloat
    @State private var spin = 0.0

    var body: some View {
        GeometryReader { g in
            let n = model.pitches.count
            let cw = g.size.width / CGFloat(max(1, n))
            let x = model.echoAt.map { (CGFloat($0) + 0.5) * cw } ?? g.size.width / 2
            let singing = model.stage == .singing && model.lit != nil
            TimelineView(.animation(minimumInterval: 1 / 30, paused: model.phase != .playing)) { tl in
                let t = tl.date.timeIntervalSinceReferenceDate
                Canvas { c, s in
                    let w = s.width, h = s.height
                    let glow = Color(hex: model.lit.map { $0 < model.pitches.count ? ecHue(model.pitches[$0]) : 0xbfe6ff } ?? 0xbfe6ff)
                    // Halo
                    c.fill(Path(ellipseIn: CGRect(x: 0, y: 0, width: w, height: h * 0.85)),
                           with: .radialGradient(Gradient(colors: [glow.opacity(0.55), .clear]), center: CGPoint(x: w / 2, y: h * 0.42), startRadius: 4, endRadius: w * 0.5))
                    // Wispy tail
                    var tail = Path()
                    tail.move(to: CGPoint(x: w * 0.32, y: h * 0.55))
                    tail.addQuadCurve(to: CGPoint(x: w * 0.5 + sin(t * 3) * 10, y: h * 0.98), control: CGPoint(x: w * 0.3, y: h * 0.85))
                    tail.addQuadCurve(to: CGPoint(x: w * 0.68, y: h * 0.55), control: CGPoint(x: w * 0.7, y: h * 0.8))
                    c.fill(tail, with: .color(Color(hex: 0xe8f6ff).opacity(0.85)))
                    // Body
                    c.fill(Path(ellipseIn: CGRect(x: w * 0.22, y: h * 0.14, width: w * 0.56, height: h * 0.52)),
                           with: .radialGradient(Gradient(colors: [.white, Color(hex: 0xcfeaff)]), center: CGPoint(x: w * 0.42, y: h * 0.3), startRadius: 2, endRadius: w * 0.4))
                    // Eyes
                    let eyeY = h * 0.34
                    if model.sad {
                        for ex in [0.4, 0.6] {
                            var a = Path(); a.move(to: CGPoint(x: (ex - 0.05) * w, y: eyeY - 2)); a.addLine(to: CGPoint(x: (ex + 0.05) * w, y: eyeY + 3))
                            c.stroke(a, with: .color(Color(hex: 0x1a2048)), style: StrokeStyle(lineWidth: 3, lineCap: .round))
                        }
                    } else {
                        for ex in [0.4, 0.6] {
                            c.fill(Path(ellipseIn: CGRect(x: ex * w - 6, y: eyeY - 8, width: 12, height: 16)), with: .color(Color(hex: 0x1a2048)))
                            c.fill(Path(ellipseIn: CGRect(x: ex * w - 3, y: eyeY - 6, width: 5, height: 5)), with: .color(.white))
                        }
                    }
                    // Cheeks
                    c.fill(Path(ellipseIn: CGRect(x: w * 0.3, y: h * 0.42, width: 10, height: 6)), with: .color(Color(hex: 0xffa0c0).opacity(0.7)))
                    c.fill(Path(ellipseIn: CGRect(x: w * 0.7 - 10, y: h * 0.42, width: 10, height: 6)), with: .color(Color(hex: 0xffa0c0).opacity(0.7)))
                    // Mouth: "o" while singing, smile otherwise, wobble when sad
                    if singing {
                        c.fill(Path(ellipseIn: CGRect(x: w * 0.5 - 6, y: h * 0.45, width: 12, height: 13)), with: .color(Color(hex: 0x6a2a4a)))
                    } else {
                        var m = Path()
                        m.move(to: CGPoint(x: w * 0.45, y: h * (model.sad ? 0.5 : 0.47)))
                        m.addQuadCurve(to: CGPoint(x: w * 0.55, y: h * (model.sad ? 0.5 : 0.47)), control: CGPoint(x: w * 0.5, y: h * (model.sad ? 0.45 : 0.52)))
                        c.stroke(m, with: .color(Color(hex: 0x6a2a4a)), style: StrokeStyle(lineWidth: 2.5, lineCap: .round))
                    }
                    if singing {
                        let note = Text("♪").font(.system(size: 22, weight: .bold)).foregroundColor(glow)
                        c.draw(note, at: CGPoint(x: w * 0.85, y: h * 0.12 - CGFloat(sin(t * 6)) * 4))
                    }
                }
                .frame(width: 110, height: 120)
                .rotationEffect(.degrees(spin))
                .offset(y: model.sad ? 14 : CGFloat(sin(t * 2)) * 6)
            }
            .position(x: min(max(x, 55), g.size.width - 55), y: g.size.height * 0.2)
            .animation(.spring(response: 0.35, dampingFraction: 0.7), value: model.echoAt)
            .animation(.spring(response: 0.4, dampingFraction: 0.6), value: model.sad)
        }
        .allowsHitTesting(false)
        .onChange(of: model.twirl) { _ in
            guard !LudusMotion.reduced else { return }   // Reduce Motion: no twirl
            withAnimation(.easeInOut(duration: 0.7)) { spin += 360 }
        }
    }
}
