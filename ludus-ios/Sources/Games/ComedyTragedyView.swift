import SwiftUI

// MARK: - Comedy & Tragedy (Theatre · Music)
//
// An open-air Roman theatre at dusk. The great masks hang on the stage wall, waiting for the
// music. A chord (or a little tune) plays: is it HAPPY or SAD? Tap the mask that fits — comedy
// (major) or tragedy (minor). The right mask comes alive (comedy laughs and bounces, tragedy
// weeps) and the crowd's lamps flare. A miss lights the right mask, says what it was, and plays
// the music again so the ear connects the two. A 🔁 hear-again button is always there, and the
// next piece never starts before the last one ends. The masks wake only once the piece has been
// heard to the end the first time (a tune's deciding note can come late), so nobody answers
// half-listened. Nothing ever glows the answer — this is an ear game.
//
// Continuous ladder (all off `d`):
//   1     A PAIR: two plain masks each sing a chord — C major and C minor, rolled up slowly with
//         the 3rd on top — "Which one was SAD?" (or HAPPY). Hearing the two side by side is how a
//         7-year-old first hears the difference; the masks then show their true faces.
//   1.6   one chord at a time: tap the happy or the sad mask (pairs stay as review to ~2.6)
//   ~2.3  any root (C … B, with flats and sharps) fades in; the roll quickens to a block chord
//   3     broken chords (arpeggios, up and back down) fade in
//   3.6   the SAME tune twice, once major and once minor — which time was sad? (pairs again)
//   4.4   short tunes alone, in a major or a minor key (only the 3rd of the scale differs)
//   5.2   + 😱 SPOOKY = diminished (a third mask)
//   6.5   + 💭 DREAMY = augmented (a fourth mask)
//   7.2   the masks carry chord names for the root shown: D · Dm · D° · D+
//   8     the chord's notes are spelled out too; close voicings creep in (harder to hear)
//   past gold: 8.5 inversions (the 3rd or 5th in the bass), 9 sevenths on top (C7 · Cm7 · C°7 —
//         the triad underneath still decides the mood), 9 cadences (I–IV–V–I in major vs
//         i–iv–V–i in minor: does the little piece end happy or sad?)

private enum CTMood: Int, CaseIterable {
    case happy, sad, spooky, dreamy
    var quality: ChordQuality { ChordQuality(rawValue: rawValue)! }
    var word: String { ["HAPPY", "SAD", "SPOOKY", "DREAMY"][rawValue] }
    var emoji: String { ["😀", "😢", "😱", "💭"][rawValue] }
    var hex: UInt { [Lu.gold, Lu.sky, Lu.grape, Lu.mint][rawValue] }
    /// The mask's colour (gilded comedy, silver-blue tragedy, violet spook, sea-green dream).
    var face: (UInt, UInt) { [(0xffe38a, 0xd89a2a), (0xcfe4f2, 0x6f9ab8), (0xd9c2f0, 0x8a5cb8), (0xc6f0d4, 0x4fa078)][rawValue] }
}

private enum CTKind { case block, arpeggio, melody, cadence }

/// Semitones of the 7th added on top past gold: C7 (minor 7th on a major triad), Cm7, C°7.
private func ctSeventh(_ m: CTMood) -> Int? { [10, 10, 9, nil][m.rawValue] }

private struct CTItem {
    var mood: CTMood
    var root: Spelled
    var kind: CTKind
    var events: [ToneEvent]
    var options: [CTMood]
    var names: Bool             // the masks show chord names
    var spelled: [Spelled]?     // the chord's notes on show
    /// A pair round: two plain masks sing in turn; `first` is the mood of the first, `ask` the
    /// mood to find; `split` is when the second one starts.
    var pair: (first: CTMood, ask: CTMood, split: Double)? = nil
    var seventh = false
    var inversion = 0
    var name: String { maskName(mood) }
    /// The chord name a mask carries (with the 7th when this piece has one).
    func maskName(_ m: CTMood) -> String {
        if seventh, ctSeventh(m) != nil { return root.name + ["7", "m7", "°7", ""][m.rawValue] }
        return chordName(root, m.quality)
    }
    /// Pair rounds: which slot (0 or 1) holds the asked-for mood.
    var pairAnswer: Int? { pair.map { $0.first == $0.ask ? 0 : 1 } }
}

private let ctRoots = ["C", "D♭", "D", "E♭", "E", "F", "F♯", "G", "A♭", "A", "B♭", "B"].map { Spelled($0) }
/// Minor and diminished chords take the sharp name for those two keys (C♯m, not D♭m — which would need F♭).
private let ctRootsMinor = ["C", "C♯", "D", "E♭", "E", "F", "F♯", "G", "G♯", "A", "B♭", "B"].map { Spelled($0) }
/// Notes a young reader shouldn't meet in a spelling: F♭, C♭, E♯, B♯ and any 𝄫/𝄪.
private let ctOddNotes: Set<Spelled> = Set([Spelled("F♭"), Spelled("C♭"), Spelled("E♯"), Spelled("B♯")]
    + (0..<7).flatMap { [Spelled($0, 2), Spelled($0, -2)] })
private func ctClean(_ notes: [Spelled]) -> Bool { ctOddNotes.isDisjoint(with: notes) }
/// A root works when every mask's chord exists; the piece's own chord spells cleanly; and — when the
/// masks carry chord names — every mask's chord spells cleanly too (so no D♭m, which needs F♭: the
/// minor masks get C♯m, and that pitch class sits out named rounds where a clean pair can't exist).
private func ctRootOK(_ root: Spelled, _ q: ChordQuality, _ moods: [CTMood], named: Bool = false) -> Bool {
    guard !moods.contains(where: { spellTriad(root, $0.quality) == nil }), let notes = spellTriad(root, q), ctClean(notes) else { return false }
    return !named || moods.allSatisfy { spellTriad(root, $0.quality).map(ctClean) == true }
}
/// Scale-degree tunes (0 = tonic … 4 = 5th); every one uses the 3rd, the note that makes it major or minor.
private let ctTunes: [[Int]] = [[0, 1, 2, 1, 0], [0, 2, 4, 2, 0], [4, 3, 2, 1, 0], [0, 1, 2, 3, 4, 2, 0], [2, 1, 0, 1, 2, 2, 2], [0, 2, 1, 3, 2, 0]]

@MainActor
private final class ComedyModel: ArcadeModel {
    @Published var item: CTItem
    @Published var revealed = false
    @Published var chosen: CTMood?
    @Published var listening = false
    @Published var heard = false
    @Published var performer: CTMood?
    @Published var lesson: String?
    @Published var chosenSlot: Int?
    @Published var singing: Int?             // pair rounds: which plain mask is singing now
    @Published var shows = 0
    /// Bumps on every note's onset while a piece plays: the footlights flare, the masks bob.
    @Published var beat = 0
    /// The curtain: closed for a moment between rounds.
    @Published var curtain = false
    /// The audience's answer to the last pick: flowers (right) or one soft tomato (wrong).
    @Published var toss: (hit: Bool, seq: Int)?
    /// The weather on the backdrop once a piece is revealed: its mood (sun, rain, mist, stars).
    @Published var weather: CTMood?
    /// This round's praise line (the caption shows it).
    @Published var bravo = "Bravo!"
    /// Each mask's middle in shell coordinates (mood masks by mood, pair masks by slot).
    var moodAnchor: [CTMood: CGPoint] = [:]
    var slotAnchor: [Int: CGPoint] = [:]
    private var tossSeq = 0
    private var soundUntil = Date.distantPast
    private var playToken = 0

    init() {
        item = CTItem(mood: .happy, root: Spelled("C"), kind: .block, events: [], options: [.happy, .sad], names: false, spelled: nil)
        super.init(key: GameID.comedyTragedy.rawValue)
    }
    /// Fresh run or resume after a pause: whatever was mid-piece is void (its "heard" callback and
    /// any pending next-piece timer belong to a round that no longer exists).
    override func onBegin() {
        listening = false; singing = nil; playToken += 1
        item.mood = .happy; next()
    }

    private var round = 0
    /// Runs `f` after `t` seconds if still playing the same round.
    private func later(_ t: Double, _ f: @escaping () -> Void) {
        let r = round
        DispatchQueue.main.asyncAfter(deadline: .now() + t) { [weak self] in
            guard let self, self.phase == .playing, self.round == r else { return }
            f()
        }
    }
    /// About 75 s a level for a child: ~11 s a tune at I (it has to play) → 6–8 s later: 7 at I (75 s), then 10 (60–80 s).
    override func perLevel(_ level: Int) -> Int { level == 1 ? 7 : 10 }

    /// How often each presentation comes up: a pair of chords, a single piece, the same tune as a
    /// major/minor pair, a cadence.
    func presentation() -> Int {
        let w = [ramp(1, 0.15, from: 1.6, to: 2.6) * (d < 4 ? 1 : 0),
                 ramp(0, 1, from: 1.6, to: 2.4),
                 ramp(0, 0.35, from: 3.6, to: 4.4),
                 ramp(0, 0.3, from: 9, to: 10)]
        var r = LudusDice.unit() * max(0.0001, w.reduce(0, +))
        for (i, x) in w.enumerated() { if r < x { return i }; r -= x }
        return 1
    }

    /// The notes of one piece (block / arpeggio / melody / cadence) at `at` seconds.
    func voice(_ kind: CTKind, root r: Int, _ q: ChordQuality, sev: Int?, inversion: Int, close: Bool, tune: [Int], at t0: Double) -> [ToneEvent] {
        var ev: [ToneEvent] = []
        switch kind {
        case .block:
            // Open voicing with the 3rd doubled on top (the soprano is what the ear follows), rolled
            // up slowly at first so each note — the 3rd last — is heard, then held together.
            var notes = close ? [r, r + q.third, r + q.fifth] : [r - 12, r, r + q.third, r + q.fifth, r + 12 + q.third]
            if inversion == 1 { notes = [r + q.third - 12, r + q.fifth - 12, r, r + q.third, r + q.fifth] }
            if inversion == 2 { notes = [r + q.fifth - 12, r, r + q.third, r + q.fifth, r + 12 + q.third] }
            if let sev { notes = [r - 12, r, r + q.third, r + q.fifth, r + sev, r + 12 + q.third] }
            let roll = close ? 0.03 : ramp(0.22, 0.03, from: 1, to: 3)
            let hold = Double(notes.count - 1) * roll + (close ? 1.1 : 1.6)
            ev = notes.enumerated().map { ToneEvent(at: t0 + Double($0.offset) * roll, midi: $0.element, vel: 0.6, dur: hold - Double($0.offset) * roll) }
        case .arpeggio:
            var notes = [r, r + q.third, r + q.fifth, r + 12, r + q.fifth, r + q.third, r]
            if let sev { notes = [r, r + q.third, r + q.fifth, r + sev, r + 12, r + sev, r + q.fifth, r + q.third, r] }
            let beat = ramp(0.3, 0.2, from: 2.4, to: 8), total = Double(notes.count) * beat + 0.5
            ev = notes.enumerated().map { ToneEvent(at: t0 + Double($0.offset) * beat, midi: $0.element, vel: 0.6, dur: total - Double($0.offset) * beat) }
            ev.append(ToneEvent(at: t0, midi: r - 12, vel: 0.4, dur: total))
        case .melody:
            let scale = q == .major ? [0, 2, 4, 5, 7] : [0, 2, 3, 5, 7]
            let beat = ramp(0.4, 0.28, from: 3.6, to: 9)
            ev = tune.enumerated().map { ToneEvent(at: t0 + Double($0.offset) * beat, midi: r + 12 + scale[$0.element], vel: 0.65,
                                                   dur: $0.offset == tune.count - 1 ? 1.1 : beat * 0.95) }
            let end = t0 + Double(tune.count - 1) * beat
            ev += [r - 12, r, r + q.third, r + q.fifth].map { ToneEvent(at: end, midi: $0, vel: 0.32, dur: 1.1) }
        case .cadence:
            // I–IV–V–I (major) or i–iv–V–i (minor, with the raised 7th in V), simple close voicings
            // over the bass; only the key's quality differs.
            let m3 = q.third, iv3 = q == .major ? 9 : 8
            let chords: [(Int, [Int])] = [(r - 12, [r, r + m3, r + 7]), (r - 7, [r, r + 5, r + iv3]),
                                         (r - 5, [r - 1, r + 2, r + 7]), (r - 12, [r, r + m3, r + 7])]
            let step = ramp(0.75, 0.55, from: 9, to: 11)
            for (i, (bass, top)) in chords.enumerated() {
                let at = t0 + Double(i) * step, dur = i == 3 ? 1.4 : step * 0.95
                ev.append(ToneEvent(at: at, midi: bass, vel: 0.45, dur: dur))
                ev += top.map { ToneEvent(at: at, midi: $0 + 12, vel: 0.5, dur: dur) }
            }
        }
        return ev
    }

    /// Builds the next piece off `d`.
    func make(last: CTMood?) -> CTItem {
        var moods: [CTMood] = [.happy, .sad]
        if d >= 5.2 { moods.append(.spooky) }
        if d >= 6.5 { moods.append(.dreamy) }
        let pres = presentation()
        var mood: CTMood
        // Each new mood fades in and leads for a while, then the four settle evenly — happy, sad,
        // spooky, dreamy a quarter each at the top — so always guessing the newest mask (dreamy took
        // ~62% of the singles from d 7.7 with `tier`) wins no more than its share.
        let spooky = ramp(0, 0.5, from: 5.2, to: 6.4)
        let dreamy = d < 7.7 ? ramp(0, 0.7, from: 6.5, to: 7.7) : ramp(0.7, 0.5, from: 7.7, to: 8.7)
        let roll = LudusDice.unit() * (1 + spooky + dreamy)
        if roll >= 1 + spooky { mood = .dreamy }
        else if roll >= 1 { mood = .spooky }
        else { mood = LudusDice.coin() ? .happy : .sad }
        if pres != 1 { mood = LudusDice.coin() ? .happy : .sad }          // pairs and cadences: happy vs sad
        if mood == last && LudusDice.coin() && pres == 1 { mood = moods.dicePick()! }   // fewer long runs
        let names = pres == 1 && chance(1, from: 7.2, to: 8.2)
        var root = Spelled("C")
        if LudusDice.unit() < ramp(0, 0.85, from: 2.3, to: 3.6) {
            let pool = mood.quality == .minor || mood.quality == .diminished || pres != 1 ? ctRootsMinor : ctRoots
            repeat { root = pool.dicePick()! } while !ctRootOK(root, mood.quality, pres == 1 ? moods : [.happy, .sad], named: names)
        }
        let r = root.pc <= 6 ? 60 + root.pc : 48 + root.pc          // G3 … F♯4
        let q = mood.quality
        let tune = ctTunes.dicePick()!
        switch pres {
        case 0, 2:
            // The pair: the same thing twice, major and minor, in a random order.
            let kind: CTKind = pres == 0 ? .block : .melody
            let first: CTMood = LudusDice.coin() ? .happy : .sad
            let second: CTMood = first == .happy ? .sad : .happy
            let a = voice(kind, root: r, first.quality, sev: nil, inversion: 0, close: false, tune: tune, at: 0)
            let split = (a.map { $0.at + $0.dur }.max() ?? 2) + 0.45
            let b = voice(kind, root: r, second.quality, sev: nil, inversion: 0, close: false, tune: tune, at: split)
            let ask: CTMood = LudusDice.coin() ? .happy : .sad
            return CTItem(mood: ask, root: root, kind: kind, events: a + b, options: [.happy, .sad], names: false, spelled: nil,
                          pair: (first, ask, split))
        case 3:
            return CTItem(mood: mood, root: root, kind: .cadence,
                          events: voice(.cadence, root: r, q, sev: nil, inversion: 0, close: false, tune: tune, at: 0),
                          options: [.happy, .sad], names: false, spelled: nil)      // a key is major or minor
        default:
            var kind: CTKind = [.block, .arpeggio, .melody][tier([1, 3, 4.4])]
            if kind == .melody && q.rawValue > 1 { kind = .arpeggio }
            let close = chance(0.5, from: 8, to: 10)
            let sev = kind != .melody && chance(0.4, from: 9, to: 10.5) ? ctSeventh(mood) : nil
            let inv = kind == .block && sev == nil && chance(0.5, from: 8.5, to: 10) ? LudusDice.int(1...2) : 0
            var it = CTItem(mood: mood, root: root, kind: kind,
                            events: voice(kind, root: r, q, sev: sev, inversion: inv, close: close, tune: tune, at: 0),
                            options: moods, names: names,
                            spelled: names && sev == nil && chance(1, from: 8, to: 9.5) ? spellTriad(root, q) : nil)
            it.seventh = sev != nil; it.inversion = inv
            return it
        }
    }

    private func next() {
        round += 1
        // The curtain swishes shut, the stage is reset behind it, and it opens on the next piece.
        let first = shows == 0 && !revealed
        if !first {
            Sfx.play(.whoosh, volume: 0.45)
            withAnimation(.easeIn(duration: 0.3)) { curtain = true }
        }
        later(first ? 0 : 0.34) { [weak self] in
            guard let self else { return }
            self.item = self.make(last: self.item.mood)
            self.revealed = false; self.chosen = nil; self.chosenSlot = nil; self.lesson = nil; self.performer = nil; self.heard = false
            self.toss = nil
            withAnimation(.easeOut(duration: 0.5)) { self.weather = nil }
            if !first { withAnimation(.easeOut(duration: 0.4)) { self.curtain = false } }
        }
        later(first ? 0.6 : 0.95) { [weak self] in
            guard let self else { return }
            self.play { [weak self] in
                guard let self else { return }
                self.heard = true                               // the masks wake once it has all been heard
                if let p = self.item.pair, self.d < 3.4 { LibraryVoice.say("Which one was \(p.ask == .sad ? "sad" : "happy")?") }
            }
        }
    }

    func play(then: (() -> Void)? = nil) {
        guard phase == .playing, !listening else { return }
        let d = ToneSynth.shared.play(item.events)
        listening = true
        soundUntil = Date().addingTimeInterval(d)
        playToken += 1
        let tok = playToken
        // the footlights flare on every note's onset (only the onsets, so a few per piece)
        let onsets = Set(item.events.map { ($0.at * 20).rounded() / 20 }).sorted()
        for t in onsets {
            DispatchQueue.main.asyncAfter(deadline: .now() + t) { [weak self] in
                guard let self, self.playToken == tok, self.phase == .playing else { return }
                self.beat += 1
            }
        }
        if let p = item.pair {
            singing = 0
            #if DEBUG
            // LUDUS_PACE: which mask starts singing, so a capture can freeze both platforms on it.
            if ArcadeModel.paceLog { print("[Comedy] mask 1"); fflush(stdout); LudusFreeze.see("[Comedy] mask 1") }
            #endif
            DispatchQueue.main.asyncAfter(deadline: .now() + p.split) { [weak self] in
                guard let self, self.playToken == tok else { return }
                self.singing = 1
                #if DEBUG
                if ArcadeModel.paceLog { print("[Comedy] mask 2"); fflush(stdout); LudusFreeze.see("[Comedy] mask 2") }
                #endif
            }
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + d) { [weak self] in
            guard let self, self.playToken == tok else { return }
            self.listening = false; self.singing = nil
            then?()
        }
    }

    func replay() { if !revealed { play { [weak self] in self?.heard = true } } }

    func choose(_ m: CTMood) {
        guard phase == .playing, heard, !revealed else { return }
        revealed = true; chosen = m
        let wait = max(0, soundUntil.timeIntervalSinceNow)
        if m == item.mood {
            performer = m; shows += 1
            applaud(at: moodAnchor[m])
            hit()
            bravo = praise(round)
            later(max(1.5, wait + 0.5)) { [weak self] in self?.next() }
        } else {
            performer = item.mood
            lesson = item.seventh ? "It was \(item.name) — a \(item.mood.word.lowercased()) (\(item.mood.quality.word)) chord with \(item.mood == .happy ? "a bluesy 7th" : "a 7th") on top"
                : item.kind == .cadence ? "It ended \(item.mood.word) \(item.mood.emoji) — a \(item.mood.quality.word) key"
                : item.names ? "It was \(item.name) — \(item.root.name) \(item.mood.quality.word)"
                : "It was \(item.mood.word) \(item.mood.emoji) — \(item.mood.quality.word)"
            boo()
            let lastHeart = miss(delay: wait + 3.2)
            // Hear it again, now knowing what it was; move on once it has finished.
            later(wait + 0.4) { [weak self] in
                guard let self else { return }
                self.listening = false
                self.play { [weak self] in
                    guard let self, !lastHeart else { return }
                    self.later(0.7) { [weak self] in self?.next() }
                }
            }
        }
    }

    /// Pair rounds: the child picks mask 1 or mask 2.
    func chooseSlot(_ i: Int) {
        guard phase == .playing, heard, !revealed, let p = item.pair, let ans = item.pairAnswer else { return }
        chosenSlot = i
        let right = i == ans
        revealed = true
        let wait = max(0, soundUntil.timeIntervalSinceNow)
        if right {
            performer = p.ask; shows += 1
            applaud(at: slotAnchor[i])
            hit()
            bravo = praise(round)
            later(max(1.8, wait + 0.5)) { [weak self] in self?.next() }
        } else {
            performer = p.ask
            lesson = "Number \(ans + 1) was \(p.ask.word) \(p.ask.emoji) — \(p.ask.quality.word). Listen again!"
            boo()
            let lastHeart = miss(delay: wait + 3.2)
            later(wait + 0.6) { [weak self] in
                guard let self else { return }
                self.listening = false
                self.play { [weak self] in
                    guard let self, !lastHeart else { return }
                    self.later(0.7) { [weak self] in self?.next() }
                }
            }
        }
    }

    /// A right pick: flowers thrown on stage, a pleased crowd, the weather turns to the mood.
    private func applaud(at p: CGPoint?) {
        tossSeq += 1
        withAnimation(.easeOut(duration: 0.2)) { toss = (true, tossSeq) }
        withAnimation(.easeInOut(duration: 0.6)) { weather = performer }
        Sfx.play(.sparkle, volume: 0.5)
        Sfx.play(.cheer, volume: 0.4)
        if let p { burst(at: p) }
    }

    /// A wrong pick: one soft tomato lands on the boards (never at a mask) and the crowd goes "aww";
    /// the weather still shows what the piece really was.
    private func boo() {
        tossSeq += 1
        withAnimation(.easeOut(duration: 0.2)) { toss = (false, tossSeq) }
        withAnimation(.easeInOut(duration: 0.6)) { weather = performer }
        Sfx.play(.groan, volume: 0.35)
    }

    override func botAct(correct: Bool) {
        guard phase == .playing, heard, !revealed else { return }
        if let ans = item.pairAnswer { chooseSlot(correct ? ans : 1 - ans); return }
        let wrong = item.options.filter { $0 != item.mood }
        choose(correct || wrong.isEmpty ? item.mood : wrong.botPick()!)
    }
}

// MARK: View

struct ComedyTragedyView: View {
    let onClose: () -> Void
    @StateObject private var model = ComedyModel()
    @StateObject private var sound = SoundCheck()
    /// "See the music" — the keyboard strip of the piece's notes. On by itself whenever the music
    /// can't be heard (sound switched off, or the volume all the way down); a child who can't hear
    /// well can turn it on for good with the 👀 button (kept per player).
    @State private var seeOn = LudusStore.defaults.bool(forKey: ComedyTragedyView.seeKey)
    static let seeKey = "ludus_ct_see"
    private var showSee: Bool { seeOn || sound.silent || Sfx.muted }

    var body: some View {
        ArcadeShell(model: model, spec: GameID.comedyTragedy.spec!, accent: Lu.gold, onClose: onClose,
                    backdrop: { CTTheatre(lit: model.performer.map { Color(hex: $0.hex) }, beat: model.beat, weather: model.weather) }) {
            VStack(spacing: 8) {
                HUDSpace(58)
                caption.frame(height: 50)
                if showSee {
                    CTSeeStrip(item: model.item, revealed: model.revealed)
                        .transition(.opacity)
                }
                Spacer(minLength: 0)
                CTMasks(model: model)
                    .overlay {
                        if let t = model.toss { CTToss(hit: t.hit).id(t.seq) }
                    }
                ZStack {
                    if let l = model.lesson {
                        Text(l).font(luFont(18, .heavy)).foregroundStyle(Color(hex: 0xffe6a0))
                            .multilineTextAlignment(.center).minimumScaleFactor(0.75).lineLimit(3)
                            .padding(.horizontal, 14).padding(.vertical, 6)
                            .background(Capsule().fill(Color.black.opacity(0.5)))
                            .transition(.scale.combined(with: .opacity))
                    }
                }
                .frame(height: 52)
                .animation(.spring(response: 0.3, dampingFraction: 0.6), value: model.lesson)
                Spacer(minLength: 0)
                Spacer(minLength: 0)
                HStack(spacing: 10) {
                    ReplayButton(enabled: !model.listening && !model.revealed && model.heard) { model.replay() }
                    SoundHint()
                    Button {
                        seeOn.toggle()
                        LudusStore.defaults.set(seeOn, forKey: Self.seeKey)
                        Sfx.play(.tick)
                    } label: {
                        Text("👀").font(.system(size: 26))
                            .frame(width: 54, height: 54)
                            .background(Circle().fill(Color.black.opacity(seeOn ? 0.55 : 0.3)))
                            .overlay(Circle().stroke(Color(hex: Lu.gold), lineWidth: seeOn ? 3 : 1))
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("See the music")
                    .accessibilityValue(seeOn ? "On" : "Off")
                    .accessibilityHint("Shows the notes on a keyboard, for playing without sound")
                }
                .frame(height: 58)
                .padding(.bottom, 14)
            }
            .padding(.horizontal, 14)
            .overlay { CTCurtain(closed: model.curtain).ludusBleed() }
        }
        .theatreSound(playing: model.phase == .playing)
        #if DEBUG
        .onAppear { if ProcessInfo.processInfo.environment["LUDUS_SELFCHECK"] != nil { ctSelfCheck(model) } }
        #endif
    }

    @ViewBuilder private var caption: some View {
        Group {
            if let s = model.item.spelled {
                HStack(spacing: 14) {
                    ForEach(Array(s.enumerated()), id: \.offset) { _, n in
                        NoteName(note: n, size: 30, color: Color(hex: Lu.ink))
                    }
                }
            } else if model.item.names {
                Text("Root: \(model.item.root.name)").font(luSerif(28, .black)).foregroundStyle(Color(hex: Lu.ink))
            } else {
                HStack(spacing: 8) {
                    if model.listening || (!model.heard && !model.revealed) { CTNotes() }
                    Text(model.listening || !model.heard ? (model.item.pair != nil ? "Listen to both…" : "Listen…")
                         : model.revealed ? ((model.item.pair == nil ? model.chosen == model.item.mood : model.chosenSlot == model.item.pairAnswer) ? "\(model.bravo) 🎉" : "Listen again…")
                         : model.item.pair.map { "Which one was \($0.ask.word)? \($0.ask.emoji)" }
                         ?? (model.item.kind == .cadence ? "How does it end?" : model.item.options.count > 2 ? "Which mood?" : "Happy or sad?"))
                        .font(luFont(22, .heavy)).foregroundStyle(Color(hex: Lu.ink))
                }
            }
        }
        .padding(.horizontal, 18).padding(.vertical, 6)
        .background(Capsule().fill(Color.black.opacity(0.35)))
    }
}

/// "See the music": the piece's notes lit on a little keyboard, so the game can be played with the
/// sound off (or by a child who can't hear it). A chord's shape is the clue: count the keys from the
/// bottom note — HAPPY (major) is 4 then 3, SAD (minor) 3 then 4 (spooky 3+3, dreamy 4+4). Pair
/// rounds show the two pieces side by side, numbered like the masks.
private struct CTSeeStrip: View {
    let item: CTItem
    let revealed: Bool

    var body: some View {
        let groups: [[ToneEvent]] = {
            guard let p = item.pair else { return [item.events] }
            return [item.events.filter { $0.at < p.split - 0.01 }, item.events.filter { $0.at >= p.split - 0.01 }]
        }()
        VStack(spacing: 4) {
            HStack(spacing: 10) {
                ForEach(Array(groups.enumerated()), id: \.offset) { i, g in
                    VStack(spacing: 2) {
                        if groups.count > 1 { Text("\(i + 1)").font(luFont(14, .black)).foregroundStyle(Color(hex: Lu.ink)) }
                        CTKeys(notes: chordShape(g), bass: g.map(\.midi).min())
                            .frame(height: 54)
                    }
                }
            }
            if (item.kind == .block || item.kind == .arpeggio) && item.inversion == 0 && !item.seventh {
                Text("Count the keys up from the ★ note:  😀 4 + 3   ·   😢 3 + 4")
                    .font(luFont(13, .heavy)).foregroundStyle(Color(hex: Lu.ink))
                    .lineLimit(1).minimumScaleFactor(0.75)
            }
        }
        .padding(.horizontal, 10).padding(.vertical, 6)
        .background(RoundedRectangle(cornerRadius: 12).fill(Color.black.opacity(0.4)))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("The notes: " + item.events.map(\.midi).sorted().map { whiteOrBlackName($0) }.joined(separator: ", "))
    }

    /// Chords are shown CLOSE, one octave up from the bass (a spread voicing lit across two octaves
    /// can't be counted); tunes and cadences show every note they play.
    private func chordShape(_ g: [ToneEvent]) -> Set<Int> {
        guard item.kind == .block || item.kind == .arpeggio, let bass = g.map(\.midi).min() else { return Set(g.map(\.midi)) }
        return Set(g.map { bass + ((($0.midi - bass) % 12) + 12) % 12 })
    }

    private func whiteOrBlackName(_ m: Int) -> String {
        ["C", "C sharp", "D", "E flat", "E", "F", "F sharp", "G", "A flat", "A", "B flat", "B"][pitchClass(m)]
    }
}

/// A little keyboard from the C at or below the lowest note to the top note, notes lit gold, the
/// lowest (bass) note starred.
private struct CTKeys: View {
    let notes: Set<Int>
    let bass: Int?
    var body: some View {
        Canvas { ctx, size in
            guard let lo = notes.min(), let hi = notes.max() else { return }
            let start = lo - pitchClass(lo)
            let end = max(hi, start + 11)
            let whites = (start...end).filter { !isBlackKey($0) }
            let ww = size.width / CGFloat(whites.count)
            func whiteX(_ m: Int) -> CGFloat { CGFloat(whites.firstIndex(of: m) ?? 0) * ww }
            let lit = Color(hex: Lu.gold)
            for m in whites {
                let r = CGRect(x: whiteX(m) + 0.5, y: 0, width: ww - 1, height: size.height)
                ctx.fill(Path(roundedRect: r, cornerRadius: 3), with: .color(notes.contains(m) ? lit : Color(hex: 0xf6ecd4)))
                ctx.stroke(Path(roundedRect: r, cornerRadius: 3), with: .color(.black.opacity(0.5)), lineWidth: 1)
                if m == bass { ctx.draw(Text("★").font(.system(size: 12, weight: .black)).foregroundColor(Color(hex: 0x6a3a00)), at: CGPoint(x: r.midX, y: r.maxY - 9)) }
            }
            for m in start...end where isBlackKey(m) {
                let x = whiteX(m - 1) + ww * 0.68
                let r = CGRect(x: x, y: 0, width: ww * 0.64, height: size.height * 0.6)
                ctx.fill(Path(roundedRect: r, cornerRadius: 2), with: .color(notes.contains(m) ? Color(hex: 0xe0a020) : Color(hex: 0x241533)))
                if m == bass { ctx.draw(Text("★").font(.system(size: 10, weight: .black)).foregroundColor(.white), at: CGPoint(x: r.midX, y: r.maxY - 7)) }
            }
        }
        .frame(minWidth: 150)
    }
}

/// Little notes bouncing while the music plays.
private struct CTNotes: View {
    @State private var up = false
    var body: some View {
        HStack(spacing: 2) {
            Text("♪").offset(y: up ? -4 : 3)
            Text("♫").offset(y: up ? 3 : -4)
        }
        .font(.system(size: 24, weight: .bold)).foregroundStyle(Color(hex: Lu.gold))
        .onAppear { withAnimation(.easeInOut(duration: 0.3).repeatForever(autoreverses: true)) { up = true } }
    }
}

/// The theatre: a dusk sky, the stone stage wall (scaenae frons) with columns and arches, the
/// semicircle of stone seats, and oil lamps along the stage edge that flare when a mask performs.
private struct CTTheatre: View {
    var lit: Color?
    var beat = 0
    var weather: CTMood?
    @State private var flare = false
    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            ZStack {
                LinearGradient(colors: [Color(hex: 0x1b1b4a), Color(hex: 0x5a3a6e), Color(hex: 0xe08a5a)], startPoint: .top, endPoint: .bottom)
                // Stars
                Canvas { c, s in
                    var rng = SeededRNG(seed: 7)
                    for _ in 0..<40 {
                        let x = Double(rng.next() % 1000) / 1000 * s.width, y = Double(rng.next() % 1000) / 1000 * s.height * 0.3
                        c.fill(Path(ellipseIn: CGRect(x: x, y: y, width: 2, height: 2)), with: .color(.white.opacity(0.7)))
                    }
                }
                // Stage wall
                Canvas { c, s in
                    let top = s.height * 0.16, bottom = s.height * 0.78
                    let stone = Color(hex: 0xc9a77c), dark = Color(hex: 0x8a6a48)
                    c.fill(Path(CGRect(x: 0, y: top, width: s.width, height: bottom - top)), with: .linearGradient(
                        Gradient(colors: [stone, dark]), startPoint: CGPoint(x: 0, y: top), endPoint: CGPoint(x: 0, y: bottom)))
                    // Cornice
                    c.fill(Path(CGRect(x: -10, y: top - 14, width: s.width + 20, height: 18)), with: .color(Color(hex: 0xe0c49a)))
                    c.fill(Path(CGRect(x: -10, y: top + 4, width: s.width + 20, height: 4)), with: .color(dark))
                    // Arched doorways and columns
                    let n = 4
                    for i in 0..<n {
                        let cx = s.width * (Double(i) + 0.5) / Double(n)
                        let aw = s.width / Double(n) * 0.5
                        var arch = Path()
                        arch.move(to: CGPoint(x: cx - aw / 2, y: bottom))
                        arch.addLine(to: CGPoint(x: cx - aw / 2, y: top + s.height * 0.22))
                        arch.addArc(center: CGPoint(x: cx, y: top + s.height * 0.22), radius: aw / 2, startAngle: .degrees(180), endAngle: .degrees(0), clockwise: false)
                        arch.addLine(to: CGPoint(x: cx + aw / 2, y: bottom))
                        c.fill(arch, with: .color(Color(hex: 0x2a1a24).opacity(0.85)))
                    }
                    for i in 0...n {
                        let x = s.width * Double(i) / Double(n)
                        let cw = 16.0
                        c.fill(Path(CGRect(x: x - cw / 2, y: top + 10, width: cw, height: bottom - top - 10)), with: .color(Color(hex: 0xf0dcb8)))
                        for f in 0..<3 {
                            c.fill(Path(CGRect(x: x - cw / 2 + 3 + Double(f) * 4, y: top + 14, width: 1.2, height: bottom - top - 18)), with: .color(dark.opacity(0.6)))
                        }
                        c.fill(Path(CGRect(x: x - cw / 2 - 4, y: top + 8, width: cw + 8, height: 7)), with: .color(Color(hex: 0xe0c49a)))
                    }
                    // Stage floor
                    c.fill(Path(CGRect(x: 0, y: bottom, width: s.width, height: s.height * 0.06)), with: .linearGradient(
                        Gradient(colors: [Color(hex: 0x7a4a2a), Color(hex: 0x4a2a16)]), startPoint: CGPoint(x: 0, y: bottom), endPoint: CGPoint(x: 0, y: bottom + s.height * 0.06)))
                    // Seats: stone arcs in the foreground
                    for i in 0..<4 {
                        let y = s.height * (0.86 + Double(i) * 0.05)
                        var p = Path()
                        p.move(to: CGPoint(x: -20, y: y - 18))
                        p.addQuadCurve(to: CGPoint(x: s.width + 20, y: y - 18), control: CGPoint(x: s.width / 2, y: y + 22))
                        p.addLine(to: CGPoint(x: s.width + 20, y: s.height + 40)); p.addLine(to: CGPoint(x: -20, y: s.height + 40)); p.closeSubpath()
                        c.fill(p, with: .color(Color(hex: i % 2 == 0 ? 0x8f7356 : 0x7a6048)))
                    }
                }
                // The weather over the stage once a piece is revealed: its mood.
                if let m = weather {
                    CTWeather(mood: m).frame(width: w, height: h * 0.6).position(x: w / 2, y: h * 0.3)
                        .transition(.opacity)
                }
                // Lamps along the stage edge (flaring on every note while the music plays)
                HStack {
                    ForEach(0..<5, id: \.self) { _ in
                        VStack(spacing: 0) {
                            Ellipse().fill(RadialGradient(colors: [Color(hex: 0xfff2b0), (lit ?? Color(hex: 0xffa040)).opacity(0.6), .clear],
                                                          center: .center, startRadius: 0, endRadius: lit == nil ? 14 : 26))
                                .frame(width: 52, height: 52)
                                .scaleEffect(flare ? 1.6 : 1)
                                .brightness(flare ? 0.15 : 0)
                            Capsule().fill(Color(hex: 0x3a2414)).frame(width: 18, height: 7).offset(y: -18)
                        }
                        .frame(maxWidth: .infinity)
                    }
                }
                .position(x: w / 2, y: h * 0.77)
                .animation(.easeInOut(duration: 0.4), value: lit == nil)
            }
        }
        .onChange(of: beat) { _ in
            var t = Transaction(); t.disablesAnimations = true
            withTransaction(t) { flare = true }
            withAnimation(.easeOut(duration: 0.32)) { flare = false }
        }
    }
}

/// The sky's answer to the mood once a piece is revealed: sunbeams (happy), rain (sad), a creeping
/// mist (spooky), drifting sparkles (dreamy). Repeating Core Animation, drawn only after the reveal.
private struct CTWeather: View {
    let mood: CTMood
    @State private var go = false
    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            ZStack {
                switch mood {
                case .happy:
                    RadialGradient(colors: [Color(hex: 0xfff0a0).opacity(0.55), .clear], center: .init(x: 0.5, y: 0.05), startRadius: 0, endRadius: w * 0.8)
                    ForEach(0..<9, id: \.self) { i in
                        Capsule().fill(Color(hex: 0xfff4b8).opacity(0.22))
                            .frame(width: 26, height: h * 1.1)
                            .rotationEffect(.degrees(Double(i - 4) * 14 + (go ? 4 : -4)), anchor: .top)
                            .position(x: w / 2, y: h * 0.55)
                    }
                    Text("☀️").font(.system(size: 64)).rotationEffect(.degrees(go ? 12 : -12)).position(x: w / 2, y: 34)
                case .sad:
                    Color(hex: 0x2a3550).opacity(0.35)
                    ForEach(0..<26, id: \.self) { i in
                        let x = w * libHash(i, 5), y0 = h * libHash(i, 9)
                        Capsule().fill(Color(hex: 0xbcd8ff).opacity(0.7))
                            .frame(width: 2.5, height: 16)
                            .rotationEffect(.degrees(12))
                            .position(x: x + (go ? -26 : 0), y: go ? y0 + h * 0.5 : y0 - h * 0.5)
                    }
                    Text("🌧️").font(.system(size: 54)).position(x: w * 0.2, y: 34)
                    Text("☁️").font(.system(size: 60)).position(x: w * 0.78, y: 40)
                case .spooky:
                    Color(hex: 0x241238).opacity(0.4)
                    ForEach(0..<5, id: \.self) { i in
                        Ellipse().fill(Color(hex: 0xd8c8ff).opacity(0.22))
                            .frame(width: w * 0.7, height: 60).blur(radius: 14)
                            .position(x: w * (go ? 0.7 : 0.3) + CGFloat(i % 2) * 40, y: h * (0.35 + 0.14 * Double(i)))
                    }
                    CTMoon().frame(width: 46, height: 46).position(x: w * 0.8, y: 36)
                case .dreamy:
                    ForEach(0..<16, id: \.self) { i in
                        Text(i % 3 == 0 ? "✨" : "⭐️").font(.system(size: 14 + 10 * libHash(i, 3)))
                            .position(x: w * libHash(i, 11), y: h * libHash(i, 13) * 0.8 + (go ? -16 : 16))
                            .opacity(go ? 0.95 : 0.35)
                    }
                }
            }
            .frame(width: w, height: h)
            .clipped()
            .mask(LinearGradient(colors: [.black, .black.opacity(0.8), .clear], startPoint: .top, endPoint: .bottom))
        }
        .allowsHitTesting(false)
        .onAppear {
            let dur: Double = mood == .sad ? 0.8 : 1.6
            withAnimation(.linear(duration: dur).repeatForever(autoreverses: mood != .sad)) { go = true }
        }
    }
}

/// The theatre's red curtain: two halves that swish shut between pieces and open on the next.
private struct CTCurtain: View {
    let closed: Bool
    var body: some View {
        GeometryReader { g in
            let half = g.size.width / 2 + 6
            ZStack {
                drape.frame(width: half).offset(x: closed ? -half / 2 + 6 : -half * 1.5 - 10)
                drape.frame(width: half).offset(x: closed ? half / 2 - 6 : half * 1.5 + 10)
            }
            .frame(width: g.size.width, height: g.size.height)
        }
        .ignoresSafeArea()
        .allowsHitTesting(closed)
        .accessibilityHidden(true)
    }
    private var drape: some View {
        LinearGradient(stops: (0..<8).flatMap { i -> [Gradient.Stop] in
            let a = Double(i) / 8, b = a + 1 / 16
            return [.init(color: Color(hex: 0x8e1a22), location: a), .init(color: Color(hex: 0xc8323a), location: b)]
        }, startPoint: .leading, endPoint: .trailing)
        .overlay(alignment: .bottom) { Rectangle().fill(Color(hex: Lu.gold)).frame(height: 10) }
        .shadow(color: .black.opacity(0.5), radius: 8)
    }
}

/// The audience throws: a right pick → three flowers arc up onto the stage; a wrong pick → one soft
/// tomato lands on the boards in front of the masks (never on a face) and goes splat.
private struct CTToss: View {
    let hit: Bool
    @State private var up = false
    @State private var down = false
    @State private var fade = false
    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            let items = hit ? ["💐", "🌹", "🌸"] : ["🍅"]
            ZStack {
                ForEach(0..<items.count, id: \.self) { i in
                    let x0 = w * (hit ? [0.2, 0.5, 0.8][i] : 0.62)
                    let x1 = w * (hit ? [0.3, 0.52, 0.72][i] : 0.5)
                    let apex = h * (hit ? 0.15 : 0.35)
                    let land = h + (hit ? 46 : 104)     // the tomato lands below the lesson line, on the boards
                    if !hit && down {
                        // the splat: a squashed red blot with a few drops
                        ZStack {
                            Ellipse().fill(Color(hex: 0xd8392b)).frame(width: 56, height: 18)
                            ForEach(0..<5, id: \.self) { k in
                                Circle().fill(Color(hex: 0xe8513f)).frame(width: 7, height: 7)
                                    .offset(x: CGFloat(k - 2) * 15, y: CGFloat(-6 - (k % 2) * 6))
                            }
                        }
                        .position(x: x1, y: land)
                        .opacity(fade ? 0 : 0.9)
                    } else {
                        Text(items[i]).font(.system(size: hit ? 40 : 38))
                            .rotationEffect(.degrees(up ? (down ? 200 : 90) * (i % 2 == 0 ? 1 : -1) : 0))
                            .position(x: up ? x1 : x0, y: down ? land : (up ? apex : h + 140))
                            .opacity(fade ? 0 : 1)
                    }
                }
            }
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
        .onAppear {
            withAnimation(.easeOut(duration: 0.32)) { up = true }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.32) {
                withAnimation(.easeIn(duration: 0.28)) { down = true }
                if !hit { Sfx.play(.thud, volume: 0.35) }
            }
            DispatchQueue.main.asyncAfter(deadline: .now() + 1.7) {
                withAnimation(.easeIn(duration: 0.4)) { fade = true }
            }
        }
    }
}

/// A tiny deterministic RNG so the stars don't jump between redraws.
private struct SeededRNG {
    var state: UInt64
    init(seed: UInt64) { state = seed &* 0x9E3779B97F4A7C15 | 1 }
    mutating func next() -> UInt64 { state ^= state << 13; state ^= state >> 7; state ^= state << 17; return state }
}

/// The masks hang on the wall: 2 big ones, then 3, then a 2×2. They sway while the run plays;
/// the performing one bounces (comedy), droops and weeps (tragedy) or floats.
private struct CTMasks: View {
    @ObservedObject var model: ComedyModel
    @State private var sway = false

    var body: some View {
        Group { if model.item.pair != nil { pairMasks } else { moodMasks } }
            .onAppear { setSway(model.phase == .playing) }
            .onChange(of: model.phase) { setSway($0 == .playing) }
    }

    /// Pair rounds: two plain masks, numbered, each lighting while it sings; after the answer they
    /// show their true faces.
    private var pairMasks: some View {
        let p = model.item.pair!
        return HStack(spacing: 12) {
            ForEach(0..<2, id: \.self) { i in
                let mood: CTMood = i == 0 ? p.first : (p.first == .happy ? .sad : .happy)
                let isAns = i == model.item.pairAnswer
                let on = model.singing == i
                Button { model.chooseSlot(i) } label: {
                    VStack(spacing: 4) {
                        Circle().fill(RadialGradient(colors: [Color(hex: 0xf0c870), Color(hex: 0x7a5418)], center: .init(x: 0.35, y: 0.35), startRadius: 0, endRadius: 7))
                            .frame(width: 12, height: 12)
                        CTMaskFace(mood: mood, performing: model.revealed && model.performer == mood && isAns, blank: !model.revealed)
                            .frame(width: 150, height: 176)
                            .feelAnchor { model.slotAnchor[i] = $0 }
                            .brightness(on ? 0.08 : 0)
                            .shadow(color: on ? Color(hex: 0xffd860) : .black.opacity(0.5), radius: on ? 26 : 6)
                            .overlay(alignment: .top) {
                                if on { Text("♪").font(.system(size: 34, weight: .bold)).foregroundStyle(Color(hex: Lu.gold)).offset(x: 54, y: -14).transition(.scale) }
                            }
                            .scaleEffect(on ? 1.06 : 1)
                            .animation(.spring(response: 0.25, dampingFraction: 0.6), value: on)
                            .overlay(alignment: .topTrailing) {
                                if model.revealed && model.chosenSlot == i && !isAns { Text("✗").font(luFont(30, .black)).foregroundStyle(Color(hex: Lu.coral)) }
                            }
                        Text(model.revealed ? "\(i + 1) · \(mood.word)" : "\(i + 1)")
                            .font(luFont(model.revealed ? 18 : 26, .black)).foregroundStyle(Color(hex: Lu.inkDark))
                            .padding(.horizontal, 14).padding(.vertical, 3)
                            .background(RoundedRectangle(cornerRadius: 6).fill(Color(hex: model.revealed && isAns ? 0xb8f0b0 : (on ? Lu.gold : 0xf3e6c8))))
                            .overlay(RoundedRectangle(cornerRadius: 6).stroke(Color(hex: 0x6a4a28), lineWidth: 1.5))
                    }
                    .frame(maxWidth: .infinity, minHeight: 262)
                    .contentShape(Rectangle())
                    .saturation(model.heard || model.revealed ? 1 : 0.5)
                    .rotationEffect(.degrees(sway ? (i == 0 ? -3 : 3) : 0), anchor: .top)
                }
                .buttonStyle(.plain)
            }
        }
    }

    private var moodMasks: some View {
        let opts = model.item.options
        let cols = Array(repeating: GridItem(.flexible(), spacing: 10), count: opts.count == 3 ? 3 : 2)
        return LazyVGrid(columns: cols, spacing: 12) {
            ForEach(Array(opts.enumerated()), id: \.element) { i, m in
                maskButton(m, height: opts.count <= 2 ? 262 : (opts.count == 3 ? 200 : 176))
                    .rotationEffect(.degrees(sway ? (i % 2 == 0 ? -3 : 3) : 0), anchor: .top)
            }
        }
    }

    private func setSway(_ on: Bool) {
        if on { withAnimation(.easeInOut(duration: 1.4).repeatForever(autoreverses: true)) { sway = true } }
        else { withAnimation(.easeOut(duration: 0.2)) { sway = false } }
    }

    private func maskButton(_ m: CTMood, height: CGFloat) -> some View {
        let it = model.item
        let right = model.revealed && m == it.mood
        let wrong = model.revealed && model.chosen == m && m != it.mood
        let small = it.options.count > 2
        return Button { model.choose(m) } label: {
            VStack(spacing: 2) {
                // The bronze peg it hangs on
                Circle().fill(RadialGradient(colors: [Color(hex: 0xf0c870), Color(hex: 0x7a5418)], center: .init(x: 0.35, y: 0.35), startRadius: 0, endRadius: 7))
                    .frame(width: 12, height: 12).shadow(color: .black.opacity(0.5), radius: 1, y: 1)
                CTMaskFace(mood: m, performing: model.performer == m, dim: model.revealed && !right && !wrong)
                    .frame(width: small ? 112 : 176, height: small ? 128 : 204)
                    .feelAnchor { model.moodAnchor[m] = $0 }
                    .feelHop(model.beat, height: model.listening ? 5 : 0)
                    .shadow(color: right ? Color(hex: m.hex) : .black.opacity(0.5), radius: right ? 16 : 6)
                    .overlay(alignment: .topTrailing) {
                        if wrong { Text("✗").font(luFont(30, .black)).foregroundStyle(Color(hex: Lu.coral)) }
                    }
                VStack(spacing: 0) {
                    if it.names {
                        Text(it.maskName(m)).font(luSerif(small ? 24 : 30, .black)).foregroundStyle(Color(hex: Lu.inkDark))
                    }
                    Text(m.word).font(luFont(small ? 14 : 19, .black)).foregroundStyle(Color(hex: Lu.inkDark))
                }
                .padding(.horizontal, 10).padding(.vertical, 3)
                .background(RoundedRectangle(cornerRadius: 6).fill(Color(hex: right ? 0xb8f0b0 : 0xf3e6c8)))
                .overlay(RoundedRectangle(cornerRadius: 6).stroke(Color(hex: 0x6a4a28), lineWidth: 1.5))
            }
            .frame(maxWidth: .infinity, minHeight: height)
            .contentShape(Rectangle())
            // Asleep (greyed, still solid) until the piece has been heard to the end.
            .saturation(model.heard || model.revealed ? 1 : 0.6)
            .brightness(model.heard || model.revealed ? 0 : -0.06)
            .animation(.easeOut(duration: 0.3), value: model.heard)
            .scaleEffect(right ? 1.06 : 1)
            .animation(.spring(response: 0.3, dampingFraction: 0.55), value: model.revealed)
        }
        .buttonStyle(.plain)
    }
}

/// A theatre mask drawn with a Canvas: a shield-shaped face with carved eye holes and an open
/// mouth whose shape is the mood. Performing: comedy bounces, tragedy weeps, the others float.
private struct CTMaskFace: View {
    let mood: CTMood
    var performing = false
    var dim = false
    /// A plain, expressionless mask (pair rounds, before the answer).
    var blank = false
    @State private var t = false

    var body: some View {
        Canvas { c, s in
            let w = s.width, h = s.height
            // Face: a rounded shield
            var face = Path()
            face.move(to: CGPoint(x: w * 0.5, y: h * 0.02))
            face.addCurve(to: CGPoint(x: w * 0.98, y: h * 0.32), control1: CGPoint(x: w * 0.82, y: h * 0.02), control2: CGPoint(x: w * 0.98, y: h * 0.12))
            face.addCurve(to: CGPoint(x: w * 0.5, y: h * 0.99), control1: CGPoint(x: w * 0.98, y: h * 0.7), control2: CGPoint(x: w * 0.75, y: h * 0.99))
            face.addCurve(to: CGPoint(x: w * 0.02, y: h * 0.32), control1: CGPoint(x: w * 0.25, y: h * 0.99), control2: CGPoint(x: w * 0.02, y: h * 0.7))
            face.addCurve(to: CGPoint(x: w * 0.5, y: h * 0.02), control1: CGPoint(x: w * 0.02, y: h * 0.12), control2: CGPoint(x: w * 0.18, y: h * 0.02))
            let (hi, lo) = blank ? (UInt(0xf4ead2), UInt(0xb8a47e)) : mood.face
            c.fill(face, with: .linearGradient(Gradient(colors: [Color(hex: hi), Color(hex: lo)]),
                                               startPoint: CGPoint(x: w * 0.3, y: 0), endPoint: CGPoint(x: w * 0.7, y: h)))
            c.stroke(face, with: .color(Color(hex: 0x3a2414).opacity(0.6)), lineWidth: 2)
            let hole = Color(hex: 0x1a0e16)
            if blank {
                // Calm almond eyes and a small round "o" — it's waiting to sing.
                for cx in [0.32, 0.68] {
                    c.fill(Path(ellipseIn: CGRect(x: (cx - 0.11) * w, y: 0.33 * h, width: 0.22 * w, height: 0.09 * h)), with: .color(hole))
                }
                c.fill(Path(ellipseIn: CGRect(x: 0.42 * w, y: 0.64 * h, width: 0.16 * w, height: 0.13 * h)), with: .color(hole))
                return
            }
            // Brows + eyes
            func eye(_ cx: Double, _ flip: Double) {
                var e = Path()
                switch mood {
                case .happy:   // crescent eyes, smiling
                    e.move(to: CGPoint(x: (cx - 0.12) * w, y: 0.4 * h))
                    e.addQuadCurve(to: CGPoint(x: (cx + 0.12) * w, y: 0.4 * h), control: CGPoint(x: cx * w, y: 0.26 * h))
                    e.addQuadCurve(to: CGPoint(x: (cx - 0.12) * w, y: 0.4 * h), control: CGPoint(x: cx * w, y: 0.34 * h))
                case .sad:     // eyes sloping down at the outside
                    e.move(to: CGPoint(x: (cx - 0.12 * flip) * w, y: 0.42 * h))
                    e.addQuadCurve(to: CGPoint(x: (cx + 0.12 * flip) * w, y: 0.34 * h), control: CGPoint(x: (cx - 0.02 * flip) * w, y: 0.48 * h))
                    e.addQuadCurve(to: CGPoint(x: (cx - 0.12 * flip) * w, y: 0.42 * h), control: CGPoint(x: cx * w, y: 0.33 * h))
                case .spooky:  // big round staring eyes
                    e.addEllipse(in: CGRect(x: (cx - 0.1) * w, y: 0.27 * h, width: 0.2 * w, height: 0.17 * h))
                case .dreamy:  // sleepy half-closed
                    e.move(to: CGPoint(x: (cx - 0.12) * w, y: 0.37 * h))
                    e.addQuadCurve(to: CGPoint(x: (cx + 0.12) * w, y: 0.37 * h), control: CGPoint(x: cx * w, y: 0.46 * h))
                    e.closeSubpath()
                }
                c.fill(e, with: .color(hole))
                var brow = Path()
                let by: Double = mood == .spooky ? 0.2 : 0.25
                switch mood {
                case .sad:
                    brow.move(to: CGPoint(x: (cx + 0.1 * flip) * w, y: by * h - 7))
                    brow.addLine(to: CGPoint(x: (cx - 0.12 * flip) * w, y: by * h + 5))
                default:
                    brow.move(to: CGPoint(x: (cx - 0.12) * w, y: by * h))
                    brow.addQuadCurve(to: CGPoint(x: (cx + 0.12) * w, y: by * h), control: CGPoint(x: cx * w, y: (by - 0.06) * h))
                }
                c.stroke(brow, with: .color(Color(hex: lo).opacity(0.9)), style: StrokeStyle(lineWidth: 3, lineCap: .round))
            }
            eye(0.32, 1); eye(0.68, -1)
            // Mouth
            var m = Path()
            switch mood {
            case .happy:
                m.move(to: CGPoint(x: 0.24 * w, y: 0.6 * h))
                m.addQuadCurve(to: CGPoint(x: 0.76 * w, y: 0.6 * h), control: CGPoint(x: 0.5 * w, y: 0.64 * h))
                m.addQuadCurve(to: CGPoint(x: 0.24 * w, y: 0.6 * h), control: CGPoint(x: 0.5 * w, y: (performing && t ? 0.98 : 0.9) * h))
            case .sad:
                m.move(to: CGPoint(x: 0.26 * w, y: 0.8 * h))
                m.addQuadCurve(to: CGPoint(x: 0.74 * w, y: 0.8 * h), control: CGPoint(x: 0.5 * w, y: 0.56 * h))
                m.addQuadCurve(to: CGPoint(x: 0.26 * w, y: 0.8 * h), control: CGPoint(x: 0.5 * w, y: 0.72 * h))
            case .spooky:
                m.addEllipse(in: CGRect(x: 0.38 * w, y: 0.6 * h, width: 0.24 * w, height: (performing && t ? 0.3 : 0.24) * h))
            case .dreamy:
                m.move(to: CGPoint(x: 0.3 * w, y: 0.7 * h))
                m.addCurve(to: CGPoint(x: 0.7 * w, y: 0.7 * h), control1: CGPoint(x: 0.43 * w, y: 0.62 * h), control2: CGPoint(x: 0.57 * w, y: 0.78 * h))
                m.addCurve(to: CGPoint(x: 0.3 * w, y: 0.7 * h), control1: CGPoint(x: 0.57 * w, y: 0.84 * h), control2: CGPoint(x: 0.43 * w, y: 0.7 * h))
            }
            c.fill(m, with: .color(hole))
            // Cheeks
            if mood == .happy || mood == .dreamy {
                c.fill(Path(ellipseIn: CGRect(x: 0.12 * w, y: 0.5 * h, width: 0.14 * w, height: 0.08 * h)), with: .color(Color(hex: 0xf08a7a).opacity(0.5)))
                c.fill(Path(ellipseIn: CGRect(x: 0.74 * w, y: 0.5 * h, width: 0.14 * w, height: 0.08 * h)), with: .color(Color(hex: 0xf08a7a).opacity(0.5)))
            }
            // Tears while weeping
            if mood == .sad && performing {
                for (x, off) in [(0.24, 0.0), (0.72, 0.5)] {
                    let y = 0.45 + ((t ? 0.35 : 0.05) + off * 0.1)
                    var d = Path()
                    d.move(to: CGPoint(x: x * w, y: (y - 0.07) * h))
                    d.addQuadCurve(to: CGPoint(x: x * w, y: (y + 0.04) * h), control: CGPoint(x: (x + 0.07) * w, y: (y + 0.02) * h))
                    d.addQuadCurve(to: CGPoint(x: x * w, y: (y - 0.07) * h), control: CGPoint(x: (x - 0.07) * w, y: (y + 0.02) * h))
                    c.fill(d, with: .color(Color(hex: 0x6ac0f0)))
                }
            }
        }
        .offset(y: performing ? (mood == .happy ? (t ? -14 : 0) : (mood == .sad ? 4 : (t ? -8 : 0))) : 0)
        .rotationEffect(.degrees(performing ? (mood == .happy ? (t ? 8 : -8) : (mood == .dreamy ? (t ? -6 : 6) : 0)) : 0))
        .saturation(dim ? 0.3 : 1).brightness(dim ? -0.2 : 0)     // dimmed but solid (the wall mustn't show through)
        .onChange(of: performing) { p in
            t = false
            if p { withAnimation(.easeInOut(duration: 0.3).repeatCount(6, autoreverses: true)) { t = true } }
        }
    }
}

#if DEBUG
/// LUDUS_SELFCHECK: across the whole difficulty range each piece's notes really are the answer's
/// chord quality, tunes use the scale's 3rd, options are distinct and contain the answer, and
/// chord names/spellings exist and match.
@MainActor private func ctSelfCheck(_ model: ComedyModel) {
    var fails = theatreTheoryCheck()
    var last: CTMood?
    // Sweep the ladder: `d` follows the level while the intro card is up (restored afterwards).
    for i in 0..<3000 {
        let lv = 1 + i % 12
        model.level = lv; model.startLevel = lv
        let it = model.make(last: last); last = it.mood
        if !it.options.contains(it.mood) || Set(it.options).count != it.options.count { fails.append("options") }
        if model.d < 1.5 && it.pair == nil { fails.append("level I not a pair") }
        let rel: (ToneEvent) -> Int = { (pitchClass($0.midi) - it.root.pc + 12) % 12 }
        if let p = it.pair {
            // Two halves, the same shape, one major and one minor; the asked mood is in the answer slot.
            let a = it.events.filter { $0.at < p.split }, b = it.events.filter { $0.at >= p.split }
            let qa = p.first.quality, qb: ChordQuality = p.first == .happy ? .minor : .major
            for (half, q) in [(a, qa), (b, qb)] {
                let pcs = Set(half.map(rel))
                if it.kind == .block ? pcs != [0, q.third, q.fifth] : (!pcs.contains(q.third) || pcs.contains(q == .major ? 3 : 4)) { fails.append("pair half \(pcs.sorted())") }
            }
            if a.count != b.count || a.map({ $0.at + $0.dur }).max()! > p.split { fails.append("pair overlap") }
            let slotMood = it.pairAnswer == 0 ? p.first : (p.first == .happy ? CTMood.sad : .happy)
            if slotMood != p.ask || it.mood != p.ask { fails.append("pair answer") }
            continue
        }
        let q = it.mood.quality
        let pcs = Set(it.events.filter { $0.voice == .piano }.map(rel))
        let sev = it.seventh ? ctSeventh(it.mood) : nil
        if it.seventh && sev == nil { fails.append("7th on \(it.mood)") }
        switch it.kind {
        case .block, .arpeggio:
            if pcs != Set([0, q.third, q.fifth] + (sev.map { [$0] } ?? [])) { fails.append("chord shape \(it.name) \(pcs.sorted())") }
            if it.inversion > 0, let low = it.events.min(by: { $0.midi < $1.midi }), rel(low) != (it.inversion == 1 ? q.third : q.fifth) { fails.append("inversion bass") }
        case .melody: if q.rawValue > 1 || !pcs.contains(q.third) || pcs.contains(q == .major ? 3 : 4) { fails.append("tune \(it.name)") }
        case .cadence:
            if q.rawValue > 1 { fails.append("cadence mood") }
            let lastAt = it.events.map(\.at).max()!
            let tonic = Set(it.events.filter { $0.at == lastAt }.map(rel))
            if tonic != [0, q.third, 7] { fails.append("cadence tonic \(tonic.sorted())") }
            // The dominant (3rd chord) is major in both: its 3rd is the leading tone (11).
            let times = Array(Set(it.events.map(\.at))).sorted()
            let dom = Set(it.events.filter { $0.at == times[2] }.map(rel))
            if dom != [7, 11, 2] { fails.append("cadence V \(dom.sorted())") }
            let sub = Set(it.events.filter { $0.at == times[1] }.map(rel))
            if sub != [5, q == .major ? 9 : 8, 0] { fails.append("cadence IV \(sub.sorted())") }
        }
        for o in it.options where spellTriad(it.root, o.quality) == nil { fails.append("unspellable \(it.root.name)\(o.quality.suffix)") }
        if let notes = spellTriad(it.root, q), !ctOddNotes.isDisjoint(with: notes) { fails.append("odd spelling \(it.name)") }
        if it.names {
            for o in it.options where spellTriad(it.root, o.quality).map(ctClean) != true { fails.append("named mask \(it.maskName(o))") }
            if it.options.contains(.sad) && it.maskName(.sad).hasPrefix("D♭") { fails.append("D♭m") }
        }
    }
    model.level = 1; model.startLevel = 1
    NSLog("ComedyTragedy self-check: %@", fails.isEmpty ? "PASS" : "FAIL \(Array(Set(fails)).prefix(10))")
}
#endif

/// The spooky scene's full moon, drawn (the 🌕 emoji is yellow on iOS but grey-beige on Android).
private struct CTMoon: View {
    var body: some View {
        Canvas { ctx, s in
            let r = min(s.width, s.height) / 2
            let c = CGPoint(x: s.width / 2, y: s.height / 2)
            ctx.fill(Path(ellipseIn: CGRect(x: c.x - r, y: c.y - r, width: 2 * r, height: 2 * r)),
                     with: .radialGradient(Gradient(colors: [Color(hex: 0xfff4b8), Color(hex: 0xf6d04d), Color(hex: 0xd9a12c)]),
                                           center: CGPoint(x: c.x - r * 0.3, y: c.y - r * 0.35), startRadius: 0, endRadius: r * 1.45))
            for (x, y, k) in [(0.62, 0.36, 0.13), (0.34, 0.62, 0.1), (0.68, 0.7, 0.075), (0.4, 0.3, 0.06)] as [(CGFloat, CGFloat, CGFloat)] {
                let cr = 2 * r * k
                ctx.fill(Path(ellipseIn: CGRect(x: 2 * r * x - cr + c.x - r, y: 2 * r * y - cr + c.y - r, width: 2 * cr, height: 2 * cr)),
                         with: .color(Color(hex: 0xc8922a).opacity(0.42)))
            }
        }
        .allowsHitTesting(false)
    }
}
