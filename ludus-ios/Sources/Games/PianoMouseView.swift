import SwiftUI

// MARK: - Piano Mouse (Theatre · Music)
//
// A mouse lives INSIDE a grand piano (gold frame, strings, felt hammers) and hides cheese under
// the keys. The sheet on the music desk says which key — or the piano PLAYS it and you find it by
// ear; tap it — every key plays. Right: the mouse scampers along the key rail and nibbles the
// cheese. Wrong: she jumps in fright, runs to the right key, the key lights green with its name
// and sounds, and the sheet explains how to find it.
//
// Continuous ladder (all off `d`; new kinds fade in, old ones stay as review):
//   1    the WHITE key that shines (a black one now and then from ~1.6); spoken prompts for
//        pre-readers. Gone after d 2 — it's a warm-up, not a task.
//   1.8  a BLACK / WHITE key, the HIGHEST / LOWEST key (pictures + voice)
//   2.2  👂 FIND THE NOTE YOU HEAR: two keys glow, the piano plays one (far apart → a step apart)
//   2.6  C D E F by the black-key groups (with the hint)
//   3.5  any letter C–B; the hint fades out by ~5
//   4    👂 by ear within a group of 3–4 glowing keys
//   4.8  sharps & flats on the black keys (G♭ is the F♯ key)
//   5.8  read the note on a treble staff, middle C up to G5 (♯/♭ from ~8)
//   6.4  👂 anywhere: the piano plays C (lit), then a mystery note from C up to the next C
//   7    intervals UP from a lit key (count the start as 1), widening to an octave
//   7.8  👂 play a tune by ear: a song's first phrase (or a made-up one) from its lit first key
//   8.5  intervals DOWN
//   9    past gold: the BASS clef (C3–C4) on a keyboard that reaches down to C3
// The keyboard is one octave (C–B) until the staff arrives, then C4–G5.

// MARK: Model

private enum PMTask: Equatable {
    case glow(Int)
    case color(black: Bool)
    case end(high: Bool)
    case name(Spelled, hint: Bool)
    case staff(step: Int, note: Spelled, bass: Bool)
    case interval(from: Int, steps: Int, down: Bool)
    /// Find the key you hear among `candidates` (empty = anywhere); `ref` is a lit, named key played first.
    case ear(target: Int, candidates: [Int], ref: Int?)
    /// Play the heard tune from its lit first key, heard in its rhythm (`beats`); `song` names it.
    case tune(notes: [Int], beats: [Double], song: String?)
}

private struct PMQuestion {
    let task: PMTask
    let keys: ClosedRange<Int>
    var answers: Set<Int>
}

private let pmNameHint = [
    "C sits just left of the 2 black keys", "D sits between the 2 black keys", "E sits just right of the 2 black keys",
    "F sits just left of the 3 black keys", "G is the 1st key inside the 3 black keys", "A is the 2nd key inside the 3 black keys",
    "B sits just right of the 3 black keys",
]

/// How a note's name is said aloud ("B♭" → "B flat").
private func pmSpoken(_ s: Spelled) -> String {
    Spelled.letters[s.letter] + (s.acc > 0 ? " sharp" : s.acc < 0 ? " flat" : "")
}

/// MIDI of a staff step above middle C (0 = C4, 1 = D4 … 11 = G5; −7 = C3) plus an accidental.
private func pmStaffMidi(_ step: Int, _ acc: Int) -> Int {
    let oct = Int((Double(step) / 7).rounded(.down)), l = step - 7 * oct
    return 60 + 12 * oct + Spelled.naturalPC[l] + acc
}
private func pmLetter(_ step: Int) -> Int { ((step % 7) + 7) % 7 }

/// Tier starts (index = kind): glow, colour/end, ear-2, easy names, any letter, ear-group,
/// sharps/flats, staff, ear-anywhere, interval up, tune, interval down, bass clef.
private let pmStarts: [Double] = [1, 1.8, 2.2, 2.6, 3.5, 4, 4.8, 5.8, 6.4, 7, 7.8, 8.5, 9]

@MainActor
private final class PianoMouseModel: ArcadeModel {
    @Published var q = PMQuestion(task: .glow(64), keys: 60...71, answers: [64])
    @Published var mouseKey = 64
    @Published var mouseMood = StageMouse.Mood.calm
    @Published var cheeseKey: Int?
    @Published var wrongKey: Int?
    @Published var reveal: Set<Int> = []
    @Published var revealText: String?
    @Published var nibble = 0
    @Published var fright = 0
    @Published var locked = false
    @Published var tunePos = 0              // notes of a tune played right so far
    @Published var goodKey: Int?            // a right note mid-tune flashes green
    @Published var listening = false        // the piano is playing the question
    @Published var preview: Int?            // a candidate key sounding (and lit) before the mystery note
    @Published var mystery = false          // the mystery note itself is sounding
    private var token = 0

    /// About 75 s a level for a child: ~4 s a key at I → 7 s by VI: 12, then 10 from V (50–75 s).
    override func perLevel(_ level: Int) -> Int { level <= 4 ? 12 : 10 }

    init() { super.init(key: GameID.pianoMouse.rawValue) }
    override func onBegin() { mouseMood = .calm; next() }

    /// One octave until staff reading arrives, then middle C up to G5.
    var range: ClosedRange<Int> { d >= 5.5 ? 60...79 : 60...71 }

    /// Weights per kind; the shiny-key warm-up is gone once d passes 2.
    func weights() -> [Double] {
        var w = tierWeights(pmStarts)
        if d > 2 { w[0] = 0 }
        return w
    }

    func make(kind: Int) -> PMQuestion {
        let keys = range
        let all = Array(keys), whites = all.filter { !isBlackKey($0) }, blacks = all.filter(isBlackKey)
        func one(_ t: PMTask, _ a: Set<Int>, _ k: ClosedRange<Int>? = nil) -> PMQuestion { PMQuestion(task: t, keys: k ?? keys, answers: a) }
        switch kind {
        case 0:
            let k = chance(0.3, from: 1.6, to: 3) ? blacks.randomElement()! : whites.randomElement()!
            return one(.glow(k), [k])
        case 1:
            if Bool.random() {
                let black = Bool.random()
                return one(.color(black: black), Set(all.filter { isBlackKey($0) == black }))
            }
            let high = Bool.random()
            return one(.end(high: high), [high ? keys.upperBound : keys.lowerBound])
        case 2:
            // Two glowing white keys, far apart at first (a 6th+), a step apart by ~4.5.
            let minGap = rampInt(5, 1, from: 2.2, to: 4.5)
            let ws = Array(whites.prefix(8))
            var a = 0, b = 0
            repeat { a = Int.random(in: 0..<ws.count); b = Int.random(in: 0..<ws.count) } while abs(a - b) < minGap || abs(a - b) > max(minGap + 2, 3) || abs(ws[a] - ws[b]) < 2   // never a half step (E–F, B–C)
            let c = [ws[a], ws[b]].sorted()
            let t = c.randomElement()!
            return one(.ear(target: t, candidates: c, ref: nil), [t])
        case 3, 4:
            let easy = kind == 3
            let s = easy ? Spelled([0, 0, 1, 2, 3].randomElement()!) : Spelled(Int.random(in: 0..<7))
            let hint = Double.random(in: 0..<1) < ramp(1, 0, from: 3.5, to: 5)    // review at the top goes bare
            return one(.name(s, hint: hint), Set(all.filter { pitchClass($0) == s.pc }))
        case 5:
            // A group: 3–4 neighbouring white keys, or (later) the 2 or 3 black keys of a group.
            let blackGroup = chance(0.35, from: 5.5, to: 7)
            var c: [Int]
            if blackGroup {
                c = Bool.random() ? [61, 63] : [66, 68, 70]
            } else {
                let n = rampInt(3, 4, from: 4, to: 5.5)
                let i = Int.random(in: 0...(min(whites.count, 8) - n))
                c = Array(whites[i..<(i + n)])
            }
            let t = c.randomElement()!
            return one(.ear(target: t, candidates: c, ref: nil), [t])
        case 6:
            let (sh, fl) = blackKeyNames([1, 3, 6, 8, 10].randomElement()!)
            let s = Bool.random() ? sh : fl
            return one(.name(s, hint: false), Set(all.filter { pitchClass($0) == s.pc }))
        case 7, 12:
            let bass = kind == 12
            let lo = bass ? -7 : 0
            let hi = bass ? 0 : rampInt(4, 11, from: 5.8, to: 7.8)
            let step = Int.random(in: lo...hi)
            let k: ClosedRange<Int> = bass ? 48...64 : keys
            var acc = 0
            if chance(0.45, from: 8, to: 10) {
                let letter = pmLetter(step)
                let sharpOK = [0, 1, 3, 4, 5].contains(letter), flatOK = [1, 2, 4, 5, 6].contains(letter)
                acc = sharpOK && (!flatOK || Bool.random()) ? 1 : (flatOK ? -1 : 0)
                if !k.contains(pmStaffMidi(step, acc)) { acc = 0 }
            }
            return one(.staff(step: step, note: Spelled(pmLetter(step), acc), bass: bass), [pmStaffMidi(step, acc)], k)
        case 8:
            // Anywhere, against a reference: C4 played (and lit) first, then a note up to C5 — the
            // keyboard shrinks to just that octave, so every key on it is a fair answer.
            let pool = chance(0.3, from: 7.5, to: 9.5) ? Array(61...72) : [62, 64, 65, 67, 69, 71, 72]
            let t = pool.randomElement()!
            return one(.ear(target: t, candidates: [], ref: 60), [t], 60...72)
        case 10:
            // A tune by ear: a song's first phrase, or a made-up stepwise one, from its lit first key.
            if Bool.random(), let s = folkSongs.filter({ Set($0.phrases[0].map(\.midi)).count >= 2 }).randomElement() {
                let notes = s.phrases[0].map(\.midi)
                return one(.tune(notes: notes, beats: s.phrases[0].map(\.beats), song: s.name), [notes[0]])
            }
            let n = rampInt(3, 5, from: 7.8, to: 9.5)
            let ws = Array(whites.prefix(8))
            var i = Int.random(in: 0..<ws.count), notes = [ws[i]]
            while notes.count < n {
                i = max(0, min(ws.count - 1, i + [-2, -1, 1, 1, 2].randomElement()!))
                notes.append(ws[i])
            }
            if Set(notes).count == 1 { notes[n - 1] = ws[i == 0 ? 1 : i - 1] }
            return one(.tune(notes: notes, beats: notes.map { _ in 1 }, song: nil), [notes[0]])
        default:
            let down = kind == 11
            let n = Int.random(in: 2...rampInt(4, 8, from: 7, to: 9))
            let i = down ? Int.random(in: (n - 1)..<whites.count) : Int.random(in: 0...(whites.count - n))
            let from = whites[i], to = whites[down ? i - (n - 1) : i + (n - 1)]
            return one(.interval(from: from, steps: n, down: down), [to])
        }
    }

    fileprivate func pick(avoid: PMTask?) -> PMQuestion {
        var nq: PMQuestion
        var tries = 0
        repeat {
            let w = weights()
            var r = Double.random(in: 0..<max(0.0001, w.reduce(0, +))), kind = 3
            for (i, x) in w.enumerated() { if r < x { kind = i; break }; r -= x }
            #if DEBUG
            if let k = ProcessInfo.processInfo.environment["LUDUS_PM_KIND"].flatMap(Int.init), avoid != nil { kind = k }   // screenshots
            #endif
            nq = make(kind: kind)
            tries += 1
        } while nq.task == avoid && tries < 6
        return nq
    }

    private func next() {
        token += 1
        q = pick(avoid: q.task)
        cheeseKey = nil; wrongKey = nil; reveal = []; revealText = nil; locked = false; mouseMood = .calm
        tunePos = 0; goodKey = nil; listening = false; preview = nil; mystery = false
        switch q.task {
        case .glow(let k): mouseKey = k
        case .interval(let from, _, _): mouseKey = from
        case .tune(let notes, _, _): mouseKey = notes[0]
        default: if !q.keys.contains(mouseKey) { mouseKey = q.keys.lowerBound + 4 }
        }
        // Pre-readers hear the job (voice), until the sheet is all notation.
        switch q.task {
        case .ear, .tune:
            // Ear questions: the piano plays it (after a word of warning while that's still new).
            locked = true; listening = true
            if d < 4.6 {
                LibraryVoice.say("Listen! Which key is it?") { [weak self] in self?.playQuestion(after: 0.2) }
            } else { playQuestion(after: 0.6) }
            return
        default: break
        }
        if d < 6 {
            switch q.task {
            case .glow: if d < 1.6 { LibraryVoice.say("Tap the shiny key") }
            case .color(let b): LibraryVoice.say(b ? "Tap a black key" : "Tap a white key")
            case .end(let h): LibraryVoice.say(h ? "Tap the highest key" : "Tap the lowest key")
            case .name(let s, _): LibraryVoice.say("Find \(pmSpoken(s))")
            default: break
            }
        }
    }

    /// Plays an ear/tune question; the keys unlock once it has been heard.
    func playQuestion(after delay: Double = 0) {
        let tok = token
        DispatchQueue.main.asyncAfter(deadline: .now() + delay) { [weak self] in
            guard let self, self.phase == .playing, self.token == tok else { return }
            self.listening = true; self.locked = true
            var len = 0.0
            switch self.q.task {
            case .ear(let t, let cands, let ref):
                // Never a perfect-pitch test: the glowing candidates each sound (and light) low → high
                // first — or the lit C does — and only then the mystery note.
                let refs = ref.map { [$0] } ?? cands.sorted()
                let gap = 0.7
                var ev = refs.enumerated().map { ToneEvent(at: Double($0.offset) * gap, midi: $0.element, vel: 0.68, dur: 0.6) }
                let mysteryAt = Double(refs.count) * gap + 0.55
                ev.append(ToneEvent(at: mysteryAt, midi: t, vel: 0.78, dur: 1.0))
                len = ToneSynth.shared.play(ev)
                for (i, k) in refs.enumerated() {
                    DispatchQueue.main.asyncAfter(deadline: .now() + Double(i) * gap) { [weak self] in
                        guard let self, self.phase == .playing, self.token == tok else { return }
                        self.preview = k
                    }
                }
                DispatchQueue.main.asyncAfter(deadline: .now() + mysteryAt - 0.25) { [weak self] in
                    guard let self, self.phase == .playing, self.token == tok else { return }
                    self.preview = nil; self.mystery = true
                }
            case .tune(let notes, let beats, _):
                let beat = self.ramp(0.55, 0.4, from: 7.8, to: 10)
                var at = 0.0, ev: [ToneEvent] = []
                for (m, b) in zip(notes, beats) { ev.append(ToneEvent(at: at, midi: m, vel: 0.72, dur: b * beat * 1.05)); at += b * beat }
                len = ToneSynth.shared.play(ev)
            default: break
            }
            DispatchQueue.main.asyncAfter(deadline: .now() + max(0.3, len - 0.4)) { [weak self] in
                guard let self, self.phase == .playing, self.token == tok else { return }
                self.listening = false; self.mystery = false; self.preview = nil
                if self.revealText == nil && self.cheeseKey == nil { self.locked = false }
            }
        }
    }

    func hearAgain() {
        guard phase == .playing, !listening, revealText == nil, cheeseKey == nil else { return }
        switch q.task { case .ear, .tune: playQuestion() ; default: break }
    }

    func press(_ k: Int) {
        guard phase == .playing, !locked, q.keys.contains(k) else { return }
        ToneSynth.shared.note(k, vel: 0.75)
        if case .tune(let notes, _, _) = q.task {
            if notes[tunePos] == k {
                tunePos += 1
                mouseKey = k
                if tunePos == notes.count { win(at: k) } else { flashGood(k) }
            } else { lose(tapped: k) }
            return
        }
        q.answers.contains(k) ? win(at: k) : lose(tapped: k)
    }

    private func flashGood(_ k: Int) {
        goodKey = k
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.3) { [weak self] in if self?.goodKey == k { self?.goodKey = nil } }
    }

    private func win(at k: Int) {
        locked = true
        if abs(k - mouseKey) > 2 { Sfx.play(.whoosh, volume: 0.4) }
        mouseKey = k
        cheeseKey = k
        if case .tune(_, _, let song?) = q.task { revealText = "🎶 \(song)!" }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) { [weak self] in
            guard let self, self.phase == .playing else { return }
            self.nibble += 1; self.mouseMood = .glee
            Sfx.play(.chomp, volume: 0.7)
        }
        hit()
        let tok = token
        DispatchQueue.main.asyncAfter(deadline: .now() + (revealText == nil ? 1.1 : 1.7)) { [weak self] in
            guard let self, self.phase == .playing, self.token == tok else { return }
            self.next()
        }
    }

    private func lose(tapped k: Int) {
        locked = true
        wrongKey = k
        mouseMood = .scared
        fright += 1
        // Show the answer nearest the tap (a whole colour shows all of them; a tune shows the note it wanted).
        let show: [Int]
        if case .color = q.task { show = Array(q.answers) }
        else if case .tune(let notes, _, _) = q.task { show = [notes[tunePos]] }
        else { show = [q.answers.min(by: { abs($0 - k) < abs($1 - k) })!] }
        reveal = Set(show)
        revealText = teach(tapped: k)
        let tok = token
        var wait = 2.3
        if case .ear(_, _, let ref?) = q.task, let ans = show.first {
            // Against the reference: C (lit blue) then the answer (lit green), so the gap is heard.
            wait = 3.0
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.45) { [weak self] in
                guard let self, self.phase == .playing, self.token == tok else { return }
                self.mouseKey = ans
                ToneSynth.shared.play([ToneEvent(at: 0, midi: ref, vel: 0.66, dur: 0.7), ToneEvent(at: 0.85, midi: ans, vel: 0.72, dur: 1.0)])
            }
        } else {
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.35) { [weak self] in
                guard let self, self.phase == .playing, self.token == tok, let first = show.first else { return }
                self.mouseKey = first
                ToneSynth.shared.note(first, vel: 0.65)
            }
        }
        if case .tune(let notes, let beats, _) = q.task {
            // Hear the whole tune again (in its rhythm), now that the next note is showing.
            let beat = 0.5
            wait = 3.0 + beats.reduce(0, +) * beat
            DispatchQueue.main.asyncAfter(deadline: .now() + 1.3) { [weak self] in
                guard let self, self.phase == .playing, self.token == tok else { return }
                var at = 0.0, ev: [ToneEvent] = []
                for (m, b) in zip(notes, beats) { ev.append(ToneEvent(at: at, midi: m, vel: 0.7, dur: b * beat * 1.05)); at += b * beat }
                ToneSynth.shared.play(ev)
            }
        }
        let last = miss(delay: wait - 0.1)
        guard !last else { return }
        DispatchQueue.main.asyncAfter(deadline: .now() + wait) { [weak self] in
            guard let self, self.phase == .playing, self.token == tok else { return }
            self.next()
        }
    }

    /// What a miss teaches, per task.
    private func teach(tapped k: Int) -> String {
        switch q.task {
        case .glow: return "This key was shining ✨"
        case .color(let black): return black ? "Black keys are the short dark ones" : "White keys are the long ones"
        case .end(let high): return high ? "High notes live on the right ➡️" : "Low notes live on the left ⬅️"
        case .name(let s, _):
            if s.acc != 0 {
                let (sh, fl) = blackKeyNames(s.pc)
                return "\(s.acc > 0 ? "♯ = the key just to the right" : "♭ = the key just to the left") · \(sh.name) = \(fl.name)"
            }
            // The sheet already shows the hint: don't just repeat it, point at the key.
            if case .name(_, true) = q.task { return "Here is \(s.name) — spot the \(s.letter < 3 ? 2 : 3) black keys first" }
            return pmNameHint[s.letter]
        case .staff(let step, let n, let bass):
            let line = bass ? (step == 0 ? "on its own little line above" : nil) : (step == 0 ? "on its own little line below" : step == 1 ? "just under the bottom line" : nil)
            let where_ = line ?? ((step - (bass ? -10 : 2)) % 2 == 0 ? "on a line" : "in a space")
            return "That note is \(n.name) — \(where_)"
        case .interval(let from, let n, let down):
            return "\(whiteKeyName(from).name) is 1 — count \(n) white keys \(down ? "down" : "up")"
        case .ear(let t, let cands, let ref):
            let name = isBlackKey(t) ? blackKeyNames(pitchClass(t)).sharp.name : whiteKeyName(t).name
            if let ref {
                let steps = (ref...t).filter { !isBlackKey($0) }.count
                return isBlackKey(t) ? "It was \(name) — the black key just right of \(whiteKeyName(t - 1).name)"
                                     : "It was \(name) — \(intervalName(steps)) up from C"
            }
            if cands.count == 2 { return t > k ? "It was the HIGHER one ➡️" : "It was the LOWER one ⬅️" }
            return "It was \(t > k ? "higher ⬆️" : "lower ⬇️")" + (d >= 2.4 ? " — \(name)" : "")
        case .tune(let notes, _, _):
            let want = notes[tunePos], name = whiteKeyName(want).name
            guard tunePos > 0 else { return "The tune starts on the blue key — \(name)" }
            let prev = notes[tunePos - 1]
            return want == prev ? "Note \(tunePos + 1) stays on \(name)" : "Note \(tunePos + 1) goes \(want > prev ? "up ⬆️" : "down ⬇️") to \(name)"
        }
    }

    /// One decision per question (not per note): a wrong tune misses ONE note, at a random place;
    /// an ear slip picks one of the other glowing keys (the child's real choice), not any key.
    private var botFor = -1, botSlipAt: Int?
    override func botAct(correct: Bool) {
        guard phase == .playing, !locked else { return }
        if botFor != token {
            botFor = token
            var n = 1
            if case .tune(let notes, _, _) = q.task { n = notes.count }
            botSlipAt = correct ? nil : Int.random(in: 0..<n)
        }
        var right = Array(q.answers)
        var good = botSlipAt == nil
        if case .tune(let notes, _, _) = q.task { right = [notes[tunePos]]; good = botSlipAt != tunePos }
        var wrong = q.keys.filter { !right.contains($0) && (q.task.isTune || !q.answers.contains($0)) }
        if case .ear(_, let cands, _) = q.task, cands.count > 1 { wrong = cands.filter { !right.contains($0) } }
        if let k = (good || wrong.isEmpty ? right : wrong).randomElement() { press(k) }
    }
}

private extension PMTask {
    var isTune: Bool { if case .tune = self { return true }; return false }
    var isEar: Bool { switch self { case .ear, .tune: return true; default: return false } }
}

// MARK: View

struct PianoMouseView: View {
    let onClose: () -> Void
    @StateObject private var model = PianoMouseModel()

    var body: some View {
        ArcadeShell(model: model, spec: GameID.pianoMouse.spec!, accent: Lu.gold, onClose: onClose,
                    backdrop: { PianoInterior() }) {
            VStack(spacing: 8) {
                HUDSpace(58)
                // (Sideways on a tablet the keyboard runs the full width; the sheet stays sheet-sized.)
                PMMusicDesk(model: model).frame(maxWidth: 680)
                ZStack {
                    if let t = model.revealText {
                        Text(t).font(luFont(17, .heavy)).foregroundStyle(Color(hex: 0xffe6a0))
                            .multilineTextAlignment(.center).minimumScaleFactor(0.7).lineLimit(2)
                            .padding(.horizontal, 12).padding(.vertical, 6)
                            .background(Capsule().fill(Color.black.opacity(0.45)))
                            .motionSafeTransition(.scale.combined(with: .opacity))
                    }
                }
                .frame(height: 52)
                .animation(LudusMotion.anim(.spring(response: 0.3, dampingFraction: 0.6)), value: model.revealText)
                Spacer(minLength: 0)
                PMKeyboard(model: model)
                    .frame(minHeight: 320, maxHeight: 440)
                    .padding(.bottom, 6)
            }
            .padding(.horizontal, 10)
        }
        .theatreSound(playing: model.phase == .playing)
        #if DEBUG
        .onAppear { if ProcessInfo.processInfo.environment["LUDUS_SELFCHECK"] != nil { pmSelfCheck(model) } }
        #endif
    }
}

/// Inside the grand piano: dark mahogany case, the gold iron frame with its round holes, and a
/// fan of bronze strings running back toward the hammers.
private struct PianoInterior: View {
    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            ZStack {
                LinearGradient(colors: [Color(hex: 0x3c1d10), Color(hex: 0x1e0d06)], startPoint: .top, endPoint: .bottom)
                // The gold plate
                RoundedRectangle(cornerRadius: 40)
                    .fill(LinearGradient(colors: [Color(hex: 0xc4964a), Color(hex: 0x8a6226)], startPoint: .topLeading, endPoint: .bottomTrailing))
                    .frame(width: w * 1.1, height: h * 0.62)
                    .position(x: w * 0.5, y: h * 0.3)
                    .opacity(0.85)
                ForEach(0..<5, id: \.self) { i in
                    Circle().fill(Color(hex: 0x2a1408)).frame(width: w * 0.12)
                        .overlay(Circle().stroke(Color(hex: 0xe8c070), lineWidth: 2))
                        .position(x: w * (0.12 + Double(i) * 0.19), y: h * (0.12 + (i % 2 == 0 ? 0.0 : 0.05)))
                }
                // Strings
                Canvas { c, s in
                    for i in 0..<34 {
                        let x0 = s.width * (-0.05 + Double(i) * 0.033)
                        var p = Path()
                        p.move(to: CGPoint(x: x0 + s.width * 0.08, y: s.height * 0.02))
                        p.addLine(to: CGPoint(x: x0, y: s.height * 0.6))
                        c.stroke(p, with: .color(Color(hex: i % 3 == 0 ? 0xe9d3a0 : 0xb89458).opacity(0.75)), lineWidth: i < 12 ? 1.6 : 1)
                    }
                }
                // Bridge
                Capsule().fill(Color(hex: 0x6a3a18)).frame(width: w * 1.1, height: 10)
                    .position(x: w / 2, y: h * 0.5)
                // Shadow down toward the keys
                LinearGradient(colors: [.clear, Color.black.opacity(0.65)], startPoint: .top, endPoint: .bottom)
                    .frame(height: h * 0.55).position(x: w / 2, y: h * 0.78)
            }
        }
    }
}

/// The sheet on the music desk: what to find (pictures, a name, a staff, or an interval).
private struct PMMusicDesk: View {
    @ObservedObject var model: PianoMouseModel
    private let ink = Color(hex: 0x2a1a10)

    var body: some View {
        HStack(spacing: 12) {
            if case .staff(let step, let n, let bass) = model.q.task {
                TrebleStaff(step: step, accidental: n.acc, noteColor: model.revealText != nil ? Color(hex: 0x2e8a3a) : ink, bass: bass)
                    .frame(width: 190, height: 112)
                VStack(alignment: .leading, spacing: 2) {
                    Text("Find this note").font(luFont(20, .black)).foregroundStyle(ink)
                    if bass { Text("Bass clef 𝄢").font(luFont(14, .bold)).foregroundStyle(ink.opacity(0.7)) }
                    if model.revealText != nil { NoteName(note: n, size: 34, color: Color(hex: 0x2e8a3a)) }
                }
            } else {
                Text(icon).font(.system(size: 46)).frame(width: 58)
                VStack(alignment: .leading, spacing: 3) {
                    main
                    if let s = sub {
                        Text(s).font(luFont(15, .bold)).foregroundStyle(ink.opacity(0.7))
                            .minimumScaleFactor(0.7).lineLimit(2)
                    }
                }
            }
            Spacer(minLength: 0)
            if model.q.task.isEar {
                Button { model.hearAgain() } label: {
                    Text("🔁").font(.system(size: 26))
                        .frame(width: 56, height: 56)
                        .background(Circle().fill(Color(hex: 0xe8d4a4)).overlay(Circle().stroke(Color(hex: 0x8a6a3a), lineWidth: 2)))
                }
                .buttonStyle(.plain)
                .opacity(model.listening ? 0.4 : 1)
                .accessibilityLabel("Hear it again")
            }
        }
        .padding(.horizontal, 14).padding(.vertical, 10)
        .frame(maxWidth: .infinity, minHeight: 124)
        .background(
            RoundedRectangle(cornerRadius: 6)
                .fill(LinearGradient(colors: [Color(hex: 0xfaf0d6), Color(hex: 0xead9b0)], startPoint: .top, endPoint: .bottom))
                .shadow(color: .black.opacity(0.5), radius: 6, y: 4)
        )
        .padding(.bottom, 10)
        .background(alignment: .bottom) {          // the wooden ledge the sheet rests on
            RoundedRectangle(cornerRadius: 4).fill(LinearGradient(colors: [Color(hex: 0x7a4422), Color(hex: 0x40200e)], startPoint: .top, endPoint: .bottom))
                .frame(height: 16).padding(.horizontal, -6)
        }
    }

    private var icon: String {
        switch model.q.task {
        case .glow: return "✨"
        case .color: return "🎹"
        case .end(let high): return high ? "🐦" : "🐻"
        case .name: return "🧀"
        case .interval: return "🪜"
        case .staff: return "🎼"
        case .ear: return "🎧"
        case .tune: return "🎶"
        }
    }

    @ViewBuilder private var main: some View {
        switch model.q.task {
        case .glow: Text("Tap the shiny key!").font(luFont(25)).foregroundStyle(ink)
        case .color(let b): Text(b ? "Tap a BLACK key" : "Tap a WHITE key").font(luFont(25)).foregroundStyle(ink)
        case .end(let high): Text(high ? "Tap the HIGHEST key ➡️" : "⬅️ Tap the LOWEST key").font(luFont(23)).foregroundStyle(ink).minimumScaleFactor(0.7)
        case .name(let s, _):
            HStack(alignment: .firstTextBaseline, spacing: 12) {
                Text("Find").font(luSerif(38, .black)).foregroundStyle(ink)
                NoteName(note: s, size: 38, color: ink)
            }
        case .ear(_, let cands, let ref):
            Text(model.listening ? (model.mystery ? "…and the mystery note!" : (ref != nil ? "Here's C…" : "Here are the keys…")) : (ref != nil ? "C first… then which key?" : cands.count == 2 ? "Which key did you hear?" : "Which one did you hear?"))
                .font(luFont(24)).foregroundStyle(ink).minimumScaleFactor(0.7).lineLimit(2)
        case .tune: Text(model.listening ? "Listen…" : "Play the tune back!").font(luFont(24)).foregroundStyle(ink).minimumScaleFactor(0.7)
        case .interval(let from, let n, let down):
            Text("From \(whiteKeyName(from).name), \(down ? "down" : "up") \(intervalName(n))").font(luFont(25)).foregroundStyle(ink).minimumScaleFactor(0.7)
        case .staff: EmptyView()
        }
    }

    private var sub: String? {
        switch model.q.task {
        case .glow: return "Then the mouse gets her cheese"
        case .name(let s, let hint): return hint ? pmNameHint[s.letter] : nil
        case .interval(let from, _, let down): return "\(whiteKeyName(from).name) is 1 · count white keys \(down ? "down" : "up")"
        case .ear(_, let cands, let ref):
            if ref != nil { return "The blue key is C · the mystery note is higher" }
            return cands.count == 2 ? "One of the 2 glowing keys" : "One of the glowing keys"
        case .tune(let notes, _, _): return "It starts on the blue key · \(notes.count) notes"
        default: return nil
        }
    }
}

/// The keyboard: a wooden rail the mouse runs along, white keys in a row, black keys over the
/// gaps. One drag gesture finds the key under the finger (black keys first) on touch-down.
private struct PMKeyboard: View {
    @ObservedObject var model: PianoMouseModel
    @State private var touching = false
    @State private var pressed: Int?
    @State private var hop = false

    var body: some View {
        GeometryReader { g in
            let keys = model.q.keys
            let whites = keys.filter { !isBlackKey($0) }
            let ww = g.size.width / CGFloat(whites.count)
            let laneH: CGFloat = 70
            let kh = g.size.height - laneH
            let bw = ww * 0.6, bh = kh * 0.6
            let centerX: (Int) -> CGFloat = { k in
                isBlackKey(k) ? CGFloat(whites.firstIndex(of: k - 1)! + 1) * ww : (CGFloat(whites.firstIndex(of: k)!) + 0.5) * ww
            }
            ZStack(alignment: .topLeading) {
                // The rail and the felt hammers behind it
                HStack(spacing: 2) {
                    ForEach(0..<whites.count * 2, id: \.self) { _ in
                        Capsule().fill(Color(hex: 0xd8cbb0)).frame(height: 18)
                            .overlay(alignment: .bottom) { Rectangle().fill(Color(hex: 0x8a2a2a)).frame(height: 6) }
                    }
                }
                .frame(width: g.size.width, height: 18).position(x: g.size.width / 2, y: 18)
                RoundedRectangle(cornerRadius: 4)
                    .fill(LinearGradient(colors: [Color(hex: 0x6e3a1a), Color(hex: 0x3a1a0a)], startPoint: .top, endPoint: .bottom))
                    .frame(width: g.size.width, height: 22).position(x: g.size.width / 2, y: laneH - 11)
                // White keys
                ForEach(whites, id: \.self) { k in
                    whiteKey(k).frame(width: ww - 3, height: kh)
                        .position(x: centerX(k), y: laneH + kh / 2)
                }
                // Black keys
                ForEach(keys.filter(isBlackKey), id: \.self) { k in
                    blackKey(k).frame(width: bw, height: bh)
                        .position(x: centerX(k), y: laneH + bh / 2)
                }
                // A named black key gets a big callout above it (its two names, sharp and flat)
                ForEach(keys.filter { isBlackKey($0) && blackNamed($0) }, id: \.self) { k in
                    let (sh, fl) = blackKeyNames(pitchClass(k))
                    HStack(spacing: 4) {
                        NoteName(note: sh, size: 20, color: Color(hex: Lu.inkDark))
                        Text("=").font(luFont(15, .black)).foregroundStyle(Color(hex: Lu.inkDark).opacity(0.6))
                        NoteName(note: fl, size: 20, color: Color(hex: Lu.inkDark))
                    }
                    .padding(.horizontal, 10).padding(.vertical, 4)
                    .background(Capsule().fill(Color(hex: Lu.mint)).shadow(color: .black.opacity(0.4), radius: 3, y: 2))
                    .fixedSize()
                    .position(x: min(max(centerX(k), 60), g.size.width - 60), y: laneH + bh + 26)
                    .zIndex(2)
                    .motionSafeTransition(.scale)
                }
                // The mouse on the rail
                StageMouse(mood: model.mouseMood, facingLeft: false)
                    .frame(width: 78, height: 62)
                    .scaleEffect(model.nibble % 2 == 1 ? 1.12 : 1)
                    .offset(y: hop ? -18 : 0)
                    .position(x: min(max(centerX(model.mouseKey), 30), g.size.width - 30), y: laneH - 50)
                    .animation(.spring(response: 0.42, dampingFraction: 0.7), value: model.mouseKey)
                    .animation(.spring(response: 0.3, dampingFraction: 0.45), value: model.nibble)
                    .allowsHitTesting(false)
            }
            .contentShape(Rectangle())
            .gesture(DragGesture(minimumDistance: 0)
                .onChanged { v in
                    guard !touching else { return }
                    touching = true
                    let p = v.startLocation
                    guard p.y > laneH else { return }
                    let y = p.y - laneH
                    var hitKey: Int?
                    if y < bh { hitKey = keys.filter(isBlackKey).first { abs(centerX($0) - p.x) < bw / 2 + 2 } }
                    if hitKey == nil { hitKey = whites[min(whites.count - 1, max(0, Int(p.x / ww)))] }
                    if let k = hitKey { pressed = k; model.press(k) }
                }
                .onEnded { _ in touching = false; pressed = nil })
        }
        .onChange(of: model.fright) { _ in
            guard !LudusMotion.reduced else { return }   // Reduce Motion: no fright hop
            withAnimation(.spring(response: 0.2, dampingFraction: 0.4)) { hop = true }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.25) { withAnimation(.spring(response: 0.3, dampingFraction: 0.5)) { hop = false } }
        }
    }

    private func fill(_ k: Int, black: Bool) -> Color {
        if model.cheeseKey == k || model.reveal.contains(k) { return Color(hex: Lu.mint) }
        if model.wrongKey == k { return Color(hex: Lu.coral) }
        if isCandidate(k) { return black ? Color(hex: 0x2a5a7a) : Color(hex: 0xd4ecfa) }
        if case .glow(let g) = model.q.task, g == k { return Color(hex: Lu.gold) }
        if model.goodKey == k { return Color(hex: Lu.mint) }
        if model.preview == k { return black ? Color(hex: 0x3a7ab0) : Color(hex: 0x9fd4f4) }
        if case .interval(let from, _, _) = model.q.task, from == k { return Color(hex: Lu.sky) }
        if case .ear(_, _, let ref?) = model.q.task, ref == k { return Color(hex: Lu.sky) }
        if case .tune(let notes, _, _) = model.q.task, notes[0] == k, model.tunePos == 0 { return Color(hex: Lu.sky) }
        if pressed == k { return black ? Color(hex: 0x4a4458) : Color(hex: 0xd8d0c0) }
        return black ? Color(hex: 0x15121c) : Color(hex: 0xfaf4e6)
    }

    /// Ear questions: the candidate keys wear a pulsing blue ring.
    private func isCandidate(_ k: Int) -> Bool {
        if case .ear(_, let c, _) = model.q.task, c.contains(k), model.cheeseKey == nil, model.reveal.isEmpty { return true }
        return false
    }

    private func isGlow(_ k: Int) -> Bool {
        if case .glow(let g) = model.q.task, g == k, model.cheeseKey == nil { return true }
        return false
    }

    /// Letters appear on keys as they're learned: on the answer after a miss, on every white key
    /// once intervals are being counted (it's counting, not naming, being tested there).
    private func label(_ k: Int) -> String? {
        let named = model.cheeseKey == k || model.reveal.contains(k)
        if case .interval(let from, _, _) = model.q.task {
            if from == k || named { return whiteKeyName(k).name }
            return nil
        }
        if case .ear(_, _, let ref?) = model.q.task, ref == k { return whiteKeyName(k).name }
        if isBlackKey(k) { return nil }       // black keys are named in a callout above the key
        if named && model.d >= 2.4 { return whiteKeyName(k).name }
        return nil
    }

    private func blackNamed(_ k: Int) -> Bool {
        (model.cheeseKey == k || model.reveal.contains(k)) && model.d >= 4.5
    }

    /// Not by colour alone: ✓ on the cheese key / the answer shown after a miss, ✗ on a wrong tap.
    private func verdict(_ k: Int) -> AnswerVerdict? {
        if model.cheeseKey == k || model.reveal.contains(k) { return .right }
        if model.wrongKey == k { return .wrong }
        return nil
    }

    /// VoiceOver: keys are named by place (white key 3 of 8; the black key after white key 3) so a
    /// "find the note" question isn't answered by the label; the name is read once the key shows it.
    private func axLabel(_ k: Int) -> String {
        let whites = model.q.keys.filter { !isBlackKey($0) }
        if isBlackKey(k), let i = whites.firstIndex(of: k - 1) { return "Black key after white key \(i + 1)" }
        if let i = whites.firstIndex(of: k) { return "White key \(i + 1) of \(whites.count)" }
        return "Key"
    }
    private func axValue(_ k: Int) -> String {
        var parts: [String] = []
        if let lbl = label(k) { parts.append(Spelled(lbl).spokenName) }
        if model.cheeseKey == k { parts.append("cheese, right") }
        else if model.reveal.contains(k) { parts.append("the right key") }
        else if model.wrongKey == k { parts.append("wrong") }
        if isGlow(k) { parts.append("glowing") }
        if isCandidate(k) { parts.append("one of the glowing keys") }
        return parts.joined(separator: ", ")
    }

    private func whiteKey(_ k: Int) -> some View {
        let lbl = label(k)
        return RoundedRectangle(cornerRadius: 9)
            .fill(fill(k, black: false))
            .overlay(RoundedRectangle(cornerRadius: 9).stroke(Color(hex: 0x5a4a3a), lineWidth: 1.5))
            .overlay(alignment: .bottom) {
                Rectangle().fill(Color.black.opacity(0.08)).frame(height: 10)
            }
            .overlay { if isGlow(k) { PMGlowRing(radius: 9, width: 5) } }
            .overlay { if isCandidate(k) { PMGlowRing(radius: 9, width: 5, hex: Lu.sky) } }
            .overlay(alignment: .bottom) {
                VStack(spacing: 2) {
                    if model.cheeseKey == k { Text("🧀").font(.system(size: 30)).transition(.scale) }
                    if let lbl {
                        Text(lbl).font(luFont(model.q.keys.count > 12 ? 19 : 23, .black)).foregroundStyle(Color(hex: Lu.inkDark))
                    }
                }
                .padding(.bottom, 14)
            }
            .overlay(alignment: .top) {
                if let v = verdict(k) { AnswerMark(verdict: v, size: 26).padding(.top, 8) }
            }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(axLabel(k))
            .accessibilityValue(axValue(k))
            .accessibilityAddTraits(.isButton)
            .accessibilityAction { model.press(k) }
    }

    private func blackKey(_ k: Int) -> some View {
        let lbl = label(k)
        return RoundedRectangle(cornerRadius: 5)
            .fill(fill(k, black: true))
            .overlay(alignment: .bottom) {
                Rectangle().fill(Color.white.opacity(0.12)).frame(height: 6).padding(.horizontal, 3).padding(.bottom, 4)
            }
            .overlay { if isGlow(k) { PMGlowRing(radius: 5, width: 4) } }
            .overlay { if isCandidate(k) { PMGlowRing(radius: 5, width: 4, hex: Lu.sky) } }
            .overlay(alignment: .bottom) {
                VStack(spacing: 0) {
                    if model.cheeseKey == k { Text("🧀").font(.system(size: 20)) }
                    if let lbl { Text(lbl).font(luFont(13, .black)).foregroundStyle(Color(hex: Lu.inkDark)).multilineTextAlignment(.center) }
                }
                .padding(.bottom, 10)
            }
            .overlay(alignment: .top) {
                if let v = verdict(k) { AnswerMark(verdict: v, size: 20).padding(.top, 6) }
            }
            .shadow(color: .black.opacity(0.4), radius: 2, x: 1, y: 2)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(axLabel(k))
            .accessibilityValue(axValue(k))
            .accessibilityAddTraits(.isButton)
            .accessibilityAction { model.press(k) }
    }
}

/// The shiny key's pulsing gold ring. Its own view, so the endless pulse lives and dies with the
/// glow (a shared repeat-forever animation left other keys stuck mid-pulse).
private struct PMGlowRing: View {
    let radius: CGFloat, width: CGFloat
    var hex: UInt = Lu.gold
    @State private var on = false
    var body: some View {
        RoundedRectangle(cornerRadius: radius).stroke(Color(hex: hex), lineWidth: width)
            .shadow(color: Color(hex: hex), radius: on ? 10 : 2)
            .opacity(on ? 1 : 0.4)
            .onAppear { withAnimation(.easeInOut(duration: 0.6).repeatForever(autoreverses: true)) { on = true } }
            .allowsHitTesting(false)
    }
}

#if DEBUG
/// LUDUS_SELFCHECK: every generated question at every difficulty has a reachable answer and the
/// answers are exactly the keys described (names by pitch class, staff notes by MIDI, intervals
/// by counting white keys, ear notes among their glowing candidates, tunes within the keyboard).
@MainActor private func pmSelfCheck(_ m: PianoMouseModel) {
    var fails = theatreTheoryCheck() + folkSongCheck()
    // Hand-checked staff spots: C4 = 60, E4 = 64, B4 = 71, C5 = 72, E5 = 76, G5 = 79, F♯4 = 66, B♭4 = 70;
    // bass: C3 = 48, G2 = 43, F3 = 53, A3 = 57.
    for (s, a, want) in [(0, 0, 60), (2, 0, 64), (6, 0, 71), (7, 0, 72), (9, 0, 76), (11, 0, 79), (3, 1, 66), (6, -1, 70),
                         (-7, 0, 48), (-10, 0, 43), (-4, 0, 53), (-2, 0, 57)] where pmStaffMidi(s, a) != want {
        fails.append("staff \(s),\(a)")
    }
    if blackKeyNames(pitchClass(66)).flat.name != "G♭" { fails.append("66 = G♭") }
    var seen = Set<String>()
    for i in 0..<4000 {
        let lv = 1 + i % 11
        m.level = lv; m.startLevel = lv
        if m.d > 2 && m.weights()[0] > 0 { fails.append("glow past 2") }
        let q = m.pick(avoid: nil)
        if q.answers.isEmpty || !q.answers.isSubset(of: Set(q.keys)) { fails.append("answers L\(lv) \(q.task)"); continue }
        switch q.task {
        case .glow(let k): seen.insert("glow"); if q.answers != [k] || m.d > 2 { fails.append("glow") }
        case .color(let b): if q.answers != Set(q.keys.filter { isBlackKey($0) == b }) { fails.append("color") }
        case .end(let h): if q.answers != [h ? q.keys.upperBound : q.keys.lowerBound] || isBlackKey(q.keys.upperBound) { fails.append("end") }
        case .name(let s, _): if q.answers != Set(q.keys.filter { pitchClass($0) == s.pc }) { fails.append("name \(s.name)") }
        case .staff(let step, let n, let bass):
            seen.insert(bass ? "bass" : "staff")
            if q.answers != [pmStaffMidi(step, n.acc)] || n.letter != pmLetter(step) { fails.append("staff \(step)") }
            if bass ? !(step >= -7 && step <= 0) : !(step >= 0 && step <= 11) { fails.append("staff range \(step)") }
        case .interval(let from, let steps, let down):
            let to = q.answers.first!
            let whites = q.keys.filter { !isBlackKey($0) && $0 >= min(from, to) && $0 <= max(from, to) }
            if isBlackKey(from) || isBlackKey(to) || whites.count != steps || (down ? to >= from : to <= from) { fails.append("interval") }
        case .ear(let t, let c, let ref):
            seen.insert(ref != nil ? "ear-any" : "ear-\(c.count)")
            if q.answers != [t] || (!c.isEmpty && !c.contains(t)) || Set(c).count != c.count { fails.append("ear \(t) \(c)") }
            if let ref, t <= ref || t > ref + 12 || q.keys != ref...(ref + 12) { fails.append("ear ref \(t)") }
            if c.count == 2, abs(c[0] - c[1]) < 2 { fails.append("ear pair \(c)") }
        case .tune(let notes, let beats, let song):
            seen.insert("tune")
            if beats.count != notes.count || beats.contains(where: { $0 <= 0 }) { fails.append("tune beats") }
            if let song, folkSongs.first(where: { $0.name == song })?.phrases[0].map(\.beats) != beats { fails.append("tune rhythm \(song)") }
            if notes.count < 3 || !notes.allSatisfy({ q.keys.contains($0) }) || q.answers != [notes[0]] || Set(notes).count < 2 { fails.append("tune \(notes)") }
            if let song, folkSongs.first(where: { $0.name == song })?.phrases[0].map(\.midi) != notes { fails.append("tune song \(song)") }
        }
    }
    for k in ["glow", "staff", "bass", "ear-2", "ear-any", "tune"] where !seen.contains(k) { fails.append("never saw \(k)") }
    m.level = 1; m.startLevel = 1
    NSLog("PianoMouse self-check: %@", fails.isEmpty ? "PASS" : "FAIL \(Array(Set(fails)).prefix(10))")
}
#endif
