import AVFoundation

// MARK: - Sfx — the arcade's little sound kit (asset-free)
//
// Short synthesized effects every game can use: a bright "ding" on a right answer that climbs a
// pentatonic step with each combo, a soft, friendly "bonk" on a miss (never scary for a 7-year-old),
// a fanfare on level-up, plus pops, coins, whooshes and chomps for games to sprinkle in — and a
// palette of scene sounds (bell, splash, crowd cheer/groan, gallop, creak, and animal blips: a
// mouse's squeak, a pigeon's coo, a donkey's bray, a rooster's crow).
//
// The right-answer ding plays on the instrument of the game's world (`Sfx.timbre`, set by the
// shell): marimba in the Temple, chimes at the Lighthouse, a kalimba in the Library, a horn call in
// the Colosseum, bubbles on Vesuvius, woodblocks in the Market, a harp in the Theatre, the bell
// in the Forum.
//
// Each effect is synthesized once (a few sine/noise partials with envelopes) and cached; playing one
// schedules the cached buffer on the next free node of a small pool. The engine starts lazily on the
// first sound and pauses itself when idle. Session: `.ambient` (respects the silent switch, mixes
// with other audio) unless a Theatre game has the session in `.playback` — then we just ride along.
//
// Muted with `LudusSettings.sound = false` or the LUDUS_MUTE env var (DEBUG). LUDUS_SFX_LOG=1 logs
// every effect asked for (even muted), LUDUS_SELFCHECK synthesizes every effect and checks levels.

enum SfxKind: Hashable {
    case correct(combo: Int)
    case wrong
    case levelUp
    case win          // a laurel earned
    case pop          // bubble / balloon
    case coin         // denarii clink
    case whoosh       // swipe / throw
    case chomp        // eating
    case tick         // a tiny UI tap
    case thud         // something lands
    case sparkle      // magic / reveal
    case streak       // a streak milestone (×5, ×10 …): a bright rising sting
    case bell         // a tower bell (clock, temple, harbour)
    case splash       // something lands in water
    case cheer        // a crowd cheers
    case groan        // a crowd goes "awww" (soft, never mocking)
    case gallop       // hooves
    case creak        // a wooden door / gate / oar
    case squeak       // a mouse
    case coo          // a pigeon / dove
    case bray         // a donkey's hee-haw
    case crow         // a rooster
    case hum          // a soft low hum (a lamp's beam sweeping; play it every few tenths while it moves)
    case horn         // a ship's horn: toot-toot
    case ooh          // a crowd's soft rising "oooh"
    case clang        // iron bars slamming
    case flap         // wings beating
    case sizzle       // snow on hot metal: a hiss and crackle
}

/// The voice of a world's right-answer `.correct` ding (the shell sets `Sfx.timbre` from the game's
/// world): the same climbing pentatonic, played on that place's instrument.
enum SfxTimbre: Hashable, CaseIterable {
    case bell       // the house ding (Forum, and anything unset)
    case marimba    // Temple
    case chime      // Lighthouse
    case kalimba    // Library
    case brass      // Colosseum
    case bubble     // Vesuvius
    case woodblock  // Market
    case harp       // Theatre
}

enum LudusSettings {
    static let soundKey = "ludus_sound_on"
    static var sound: Bool {
        get { UserDefaults.standard.object(forKey: soundKey) as? Bool ?? true }
        set { UserDefaults.standard.set(newValue, forKey: soundKey) }
    }
}

@MainActor
enum Sfx {
    private static var engine: AVAudioEngine?
    private static var players: [AVAudioPlayerNode] = []
    private static var next = 0
    private struct CacheKey: Hashable { let kind: SfxKind; let timbre: SfxTimbre }
    private static var cache: [CacheKey: AVAudioPCMBuffer] = [:]
    private static var idle: DispatchWorkItem?
    private static let format = AVAudioFormat(standardFormatWithSampleRate: 44_100, channels: 1)!

    /// The instrument `.correct` plays on (the shell sets it from the game's world).
    static var timbre: SfxTimbre = .bell

    static var muted: Bool {
        #if DEBUG
        if ProcessInfo.processInfo.environment["LUDUS_MUTE"] != nil { return true }
        #endif
        return !LudusSettings.sound
    }

    static func play(_ kind: SfxKind, volume: Float = 1) {
        #if DEBUG
        if logging { NSLog("[Sfx] %@ (%@)", "\(kind)", "\(timbre)") }
        LudusFreeze.see("[Sfx] \(kind) (\(timbre))")
        #endif
        guard !muted else { return }
        let key: CacheKey
        if case .correct(let c) = kind { key = CacheKey(kind: .correct(combo: min(max(c, 1), 8)), timbre: timbre) }
        else { key = CacheKey(kind: kind, timbre: .bell) }
        if let buf = cache[key] { start(buf, volume: volume); return }
        // Not made yet: synthesized off the main thread (a crowd takes a moment), played when ready.
        waiting[key, default: []].append(volume)
        synthesize(key)
    }

    private static func start(_ buf: AVAudioPCMBuffer, volume: Float) {
        guard let e = ensureEngine() else { return }
        if !e.isRunning { do { try e.start() } catch { return } }
        let p = players[next]
        next = (next + 1) % players.count
        p.volume = volume
        p.scheduleBuffer(buf, at: nil, options: .interrupts)
        p.play()
        scheduleIdle()
    }

    /// Synthesizes a world's right-answer dings (and the streak sting) before the first answer.
    static func warm(_ t: SfxTimbre) {
        guard !muted else { return }
        for c in 1...8 { synthesize(CacheKey(kind: .correct(combo: c), timbre: t)) }
        synthesize(CacheKey(kind: .streak, timbre: .bell))
    }

    /// Volumes asked for while a sound was still being made (played the moment it is).
    private static var waiting: [CacheKey: [Float]] = [:]
    private static var making: Set<CacheKey> = []
    private static let synthQueue = DispatchQueue(label: "ludus.sfx.synth", qos: .userInitiated)

    private static func synthesize(_ k: CacheKey) {
        guard cache[k] == nil, !making.contains(k) else { return }
        making.insert(k)
        synthQueue.async {
            let samples = synth(k.kind, timbre: k.timbre)
            Task { @MainActor in
                making.remove(k)
                guard let b = buffer(samples) else { waiting[k] = nil; return }
                cache[k] = b
                for v in waiting.removeValue(forKey: k) ?? [] { start(b, volume: v) }
            }
        }
    }

    #if DEBUG
    private static let logging = ProcessInfo.processInfo.environment["LUDUS_SFX_LOG"] != nil

    /// LUDUS_SELFCHECK: every effect, and every timbre's ding, synthesizes to a short, audible,
    /// unclipped buffer. Logs "SFX SELFCHECK PASS" (or FAIL with the culprits).
    static func selfCheck() {
        let kinds: [SfxKind] = [.wrong, .levelUp, .win, .pop, .coin, .whoosh, .chomp, .tick, .thud, .sparkle,
                                .streak, .bell, .splash, .cheer, .groan, .gallop, .creak, .squeak, .coo, .bray, .crow,
                                .hum, .horn, .ooh, .clang, .flap, .sizzle]
        var bad: [String] = []
        func check(_ name: String, _ s: [Float]) {
            let peak = s.map { abs($0) }.max() ?? 0
            let rms = sqrt(s.reduce(0) { $0 + Double($1 * $1) } / Double(max(1, s.count)))
            let dur = Double(s.count) / sr
            if s.isEmpty || peak < 0.05 || peak > 0.91 || dur > 2.0 || s.contains(where: { $0.isNaN }) {
                bad.append("\(name) peak=\(peak) dur=\(dur)")
            }
            NSLog("[Sfx] check %@ peak=%.2f rms=%.3f dur=%.2fs", name, peak, rms, dur)
        }
        for k in kinds { check("\(k)", synth(k, timbre: .bell)) }
        for t in SfxTimbre.allCases { for c in [1, 4, 8] { check("correct\(c)/\(t)", synth(.correct(combo: c), timbre: t)) } }
        NSLog("SFX SELFCHECK %@ %@", bad.isEmpty ? "PASS" : "FAIL", bad.joined(separator: "; "))
    }
    #endif

    // MARK: Engine

    private static func ensureEngine() -> AVAudioEngine? {
        if let engine { return engine }
        LudusAudio.forEffects()      // off the main thread (see LudusAudio)
        let e = AVAudioEngine()
        for _ in 0..<6 {
            let p = AVAudioPlayerNode()
            e.attach(p)
            e.connect(p, to: e.mainMixerNode, format: format)
            players.append(p)
        }
        e.mainMixerNode.outputVolume = 0.8
        e.prepare()
        engine = e
        return e
    }

    private static func scheduleIdle() {
        idle?.cancel()
        let w = DispatchWorkItem {
            guard let e = engine, e.isRunning else { return }
            players.forEach { $0.stop() }
            e.pause()
        }
        idle = w
        DispatchQueue.main.asyncAfter(deadline: .now() + 5, execute: w)
    }

    // MARK: Synthesis

    private static func buffer(_ s: [Float]) -> AVAudioPCMBuffer? {
        guard !s.isEmpty, let b = AVAudioPCMBuffer(pcmFormat: format, frameCapacity: AVAudioFrameCount(s.count)) else { return nil }
        b.frameLength = AVAudioFrameCount(s.count)
        s.withUnsafeBufferPointer { b.floatChannelData![0].update(from: $0.baseAddress!, count: s.count) }
        return b
    }

    // (Synthesis is pure and runs on `synthQueue`.)
    nonisolated private static let sr: Double = 44_100

    nonisolated private static func hz(_ midi: Double) -> Double { 440 * pow(2, (midi - 69) / 12) }

    /// A tone: sum of (harmonic, amp) partials, attack/decay envelope, optional pitch glide.
    nonisolated private static func tone(_ out: inout [Float], at t0: Double, midi: Double, dur: Double,
                             gain: Float, partials: [(Double, Double)] = [(1, 1), (2, 0.35), (3, 0.12)],
                             attack: Double = 0.004, decay: Double = 6, glide: Double = 0) {
        let start = Int(t0 * sr), n = Int(dur * sr)
        if out.count < start + n { out += [Float](repeating: 0, count: start + n - out.count) }
        var phase = [Double](repeating: 0, count: partials.count)
        for i in 0..<n {
            let t = Double(i) / sr
            let f = hz(midi + glide * t / dur)
            let env = min(1, t / attack) * exp(-decay * t) * min(1, (dur - t) / 0.01)
            var v = 0.0
            for (j, p) in partials.enumerated() {
                phase[j] += 2 * .pi * f * p.0 / sr
                v += sin(phase[j]) * p.1
            }
            out[start + i] += Float(v * env) * gain
        }
    }

    nonisolated private static func noise(_ out: inout [Float], at t0: Double, dur: Double, gain: Float,
                              decay: Double = 20, lowpass: Double = 0.3, attack: Double = 0.003) {
        let start = Int(t0 * sr), n = Int(dur * sr)
        if out.count < start + n { out += [Float](repeating: 0, count: start + n - out.count) }
        var y = 0.0
        for i in 0..<n {
            let t = Double(i) / sr
            let x = Double.random(in: -1...1)
            y += lowpass * (x - y)
            let env = min(1, t / attack) * exp(-decay * t) * min(1, (dur - t) / 0.01)
            out[start + i] += Float(y * env) * gain
        }
    }

    /// A train of tiny woody clicks at a varying rate (a creak). `period(x)` is the gap at x ∈ 0…1.
    nonisolated private static func clicks(_ out: inout [Float], at t0: Double, dur: Double, gain: Float,
                               period: (Double) -> Double) {
        var t = 0.0
        while t < dur {
            let env = Float(sin(.pi * t / dur))
            noise(&out, at: t0 + t, dur: 0.012, gain: gain * env, decay: 260, lowpass: 0.35)
            tone(&out, at: t0 + t, midi: 50, dur: 0.012, gain: gain * 0.6 * env, partials: [(1, 1), (3, 0.5)], decay: 200)
            t += period(t / dur)
        }
    }

    /// The right-answer ding on a world's instrument; `base` climbs the pentatonic with the combo.
    nonisolated private static func ding(_ o: inout [Float], base: Double, timbre: SfxTimbre) {
        switch timbre {
        case .bell:
            tone(&o, at: 0, midi: base, dur: 0.18, gain: 0.32, decay: 14)
            tone(&o, at: 0.07, midi: base + 7, dur: 0.28, gain: 0.28, decay: 10)
        case .marimba:     // warm wooden bars, an octave down
            let m: [(Double, Double)] = [(1, 1), (3.9, 0.22), (9.2, 0.05)]
            tone(&o, at: 0, midi: base - 12, dur: 0.22, gain: 0.36, partials: m, attack: 0.002, decay: 13)
            tone(&o, at: 0.08, midi: base - 5, dur: 0.32, gain: 0.32, partials: m, attack: 0.002, decay: 10)
        case .chime:       // a glassy wind-chime pair
            let c: [(Double, Double)] = [(1, 1), (2.76, 0.35), (5.4, 0.12)]
            tone(&o, at: 0, midi: base + 5, dur: 0.3, gain: 0.25, partials: c, decay: 8)
            tone(&o, at: 0.09, midi: base + 12, dur: 0.5, gain: 0.22, partials: c, decay: 6)
        case .kalimba:     // a plucked thumb-piano
            let k: [(Double, Double)] = [(1, 1), (5.9, 0.14), (2, 0.1)]
            tone(&o, at: 0, midi: base - 5, dur: 0.25, gain: 0.36, partials: k, attack: 0.002, decay: 11)
            tone(&o, at: 0.075, midi: base + 2, dur: 0.38, gain: 0.32, partials: k, attack: 0.002, decay: 8)
        case .brass:       // a short, rounded horn call (not a blare)
            let b: [(Double, Double)] = [(1, 1), (2, 0.55), (3, 0.3), (4, 0.15), (5, 0.07)]
            tone(&o, at: 0, midi: base - 12, dur: 0.14, gain: 0.2, partials: b, attack: 0.025, decay: 6)
            tone(&o, at: 0.12, midi: base - 5, dur: 0.3, gain: 0.22, partials: b, attack: 0.03, decay: 5)
        case .bubble:      // two rising bloops
            tone(&o, at: 0, midi: base - 7, dur: 0.12, gain: 0.34, partials: [(1, 1), (2, 0.1)], decay: 16, glide: 9)
            tone(&o, at: 0.08, midi: base, dur: 0.18, gain: 0.3, partials: [(1, 1), (2, 0.1)], decay: 12, glide: 7)
        case .woodblock:   // two knocks, low then high
            let w: [(Double, Double)] = [(1, 1), (2.6, 0.3)]
            tone(&o, at: 0, midi: base - 12, dur: 0.07, gain: 0.38, partials: w, attack: 0.001, decay: 45)
            noise(&o, at: 0, dur: 0.015, gain: 0.1, decay: 200, lowpass: 0.5)
            tone(&o, at: 0.09, midi: base - 5, dur: 0.09, gain: 0.38, partials: w, attack: 0.001, decay: 38)
            noise(&o, at: 0.09, dur: 0.015, gain: 0.1, decay: 200, lowpass: 0.5)
        case .harp:        // a quick three-note arpeggio
            let h: [(Double, Double)] = [(1, 1), (2, 0.45), (3, 0.2), (4, 0.08)]
            for (i, m) in [0.0, 4, 7].enumerated() {
                tone(&o, at: Double(i) * 0.05, midi: base - 12 + m, dur: 0.45, gain: 0.21, partials: h, attack: 0.002, decay: 6)
            }
        }
    }

    nonisolated private static func synth(_ k: SfxKind, timbre: SfxTimbre) -> [Float] {
        var o: [Float] = []
        // C major pentatonic, climbing with the combo.
        let penta: [Double] = [0, 2, 4, 7, 9, 12, 14, 16]
        // A reedy, voice-like spectrum (crowds, donkeys, roosters).
        let nasal: [(Double, Double)] = [(1, 1), (2, 0.75), (3, 0.55), (4, 0.35), (5, 0.2), (6, 0.1)]
        switch k {
        case .correct(let c):
            ding(&o, base: 76 + penta[min(max(c, 1), 8) - 1], timbre: timbre)
        case .wrong:
            tone(&o, at: 0, midi: 52, dur: 0.26, gain: 0.34, partials: [(1, 1), (2, 0.2)], decay: 9, glide: -5)
            noise(&o, at: 0, dur: 0.05, gain: 0.08, decay: 60)
        case .levelUp:
            for (i, m) in [72.0, 76, 79, 84].enumerated() {
                tone(&o, at: Double(i) * 0.085, midi: m, dur: i == 3 ? 0.7 : 0.22, gain: 0.26, decay: i == 3 ? 3.5 : 9)
            }
            tone(&o, at: 0.255, midi: 88, dur: 0.6, gain: 0.12, decay: 4)
        case .win:
            for (i, m) in [67.0, 72, 76, 79, 84, 88].enumerated() {
                tone(&o, at: Double(i) * 0.09, midi: m, dur: 0.9 - Double(i) * 0.05, gain: 0.2, decay: 3)
            }
            for i in 0..<6 { tone(&o, at: 0.55 + Double(i) * 0.05, midi: 96 + Double(i % 3) * 3, dur: 0.25, gain: 0.05, partials: [(1, 1)], decay: 12) }
        case .pop:
            tone(&o, at: 0, midi: 84, dur: 0.09, gain: 0.35, partials: [(1, 1)], decay: 30, glide: 10)
            noise(&o, at: 0, dur: 0.03, gain: 0.12, decay: 120, lowpass: 0.6)
        case .coin:
            tone(&o, at: 0, midi: 95, dur: 0.12, gain: 0.18, partials: [(1, 1), (2.76, 0.5), (5.4, 0.25)], decay: 25)
            tone(&o, at: 0.06, midi: 100, dur: 0.4, gain: 0.18, partials: [(1, 1), (2.76, 0.5), (5.4, 0.25)], decay: 8)
        case .whoosh:
            noise(&o, at: 0, dur: 0.25, gain: 0.3, decay: 8, lowpass: 0.08)
        case .chomp:
            noise(&o, at: 0, dur: 0.07, gain: 0.35, decay: 50, lowpass: 0.25)
            noise(&o, at: 0.11, dur: 0.07, gain: 0.3, decay: 50, lowpass: 0.25)
            tone(&o, at: 0, midi: 45, dur: 0.08, gain: 0.25, partials: [(1, 1)], decay: 40)
        case .tick:
            tone(&o, at: 0, midi: 96, dur: 0.035, gain: 0.15, partials: [(1, 1)], decay: 80)
        case .thud:
            tone(&o, at: 0, midi: 40, dur: 0.18, gain: 0.45, partials: [(1, 1), (1.5, 0.3)], decay: 22, glide: -6)
            noise(&o, at: 0, dur: 0.06, gain: 0.12, decay: 70, lowpass: 0.15)
        case .sparkle:
            for i in 0..<5 {
                tone(&o, at: Double(i) * 0.045, midi: 88 + [0, 4, 7, 11, 14][i], dur: 0.3, gain: 0.1, partials: [(1, 1), (3, 0.2)], decay: 9)
            }
        case .streak:
            // A quick rising run into a held top note with a shimmer: brighter than a ding,
            // shorter than the level-up fanfare.
            for (i, m) in [79.0, 83, 86, 91].enumerated() {
                tone(&o, at: Double(i) * 0.055, midi: m, dur: i == 3 ? 0.5 : 0.12, gain: 0.22,
                     partials: [(1, 1), (2, 0.3)], decay: i == 3 ? 6 : 18)
            }
            tone(&o, at: 0.165, midi: 95, dur: 0.45, gain: 0.08, partials: [(1, 1), (2.76, 0.3)], decay: 7)
            noise(&o, at: 0.15, dur: 0.3, gain: 0.04, decay: 10, lowpass: 0.9)
        case .bell:
            // A tower bell: inharmonic partials (hum, strike, minor third, fifth, octave …), long ring.
            let partials: [(Double, Double)] = [(0.5, 0.5), (1, 1), (1.19, 0.45), (1.5, 0.3), (2, 0.28), (2.5, 0.15), (3, 0.1)]
            tone(&o, at: 0, midi: 67, dur: 1.7, gain: 0.3, partials: partials, attack: 0.002, decay: 2.2)
        case .splash:
            noise(&o, at: 0, dur: 0.45, gain: 0.55, decay: 9, lowpass: 0.22)
            noise(&o, at: 0.02, dur: 0.2, gain: 0.2, decay: 18, lowpass: 0.6)
            for i in 0..<4 {
                tone(&o, at: 0.08 + Double(i) * 0.07, midi: 80 + Double(i * 3 % 7), dur: 0.08, gain: 0.08,
                     partials: [(1, 1)], decay: 30, glide: 8)
            }
        case .cheer:
            // A crowd: many voices sliding up, over a swell of breath.
            for i in 0..<10 {
                let t0 = Double(i) * 0.04
                tone(&o, at: t0, midi: 57 + Double((i * 5) % 12), dur: 1.1 - t0, gain: 0.05, partials: nasal,
                     attack: 0.12, decay: 2.2, glide: 3 + Double(i % 3))
            }
            for j in 0..<6 { noise(&o, at: Double(j) * 0.12, dur: 0.5, gain: 0.12, decay: 4, lowpass: 0.12, attack: 0.08) }
        case .groan:
            // "Awww": a few soft voices sliding down together (sympathetic, never a boo).
            for i in 0..<6 {
                tone(&o, at: Double(i) * 0.03, midi: 55 + Double((i * 4) % 9), dur: 0.8, gain: 0.05, partials: nasal,
                     attack: 0.1, decay: 2.5, glide: -5)
            }
            noise(&o, at: 0, dur: 0.6, gain: 0.06, decay: 4, lowpass: 0.1, attack: 0.08)
        case .gallop:
            // Two bars of ba-da-dum hooves.
            for bar in 0..<2 {
                for (j, dt) in [0.0, 0.085, 0.17].enumerated() {
                    let t = Double(bar) * 0.38 + dt
                    tone(&o, at: t, midi: 43 + Double(j), dur: 0.07, gain: 0.34, partials: [(1, 1), (2.3, 0.3)], decay: 50)
                    noise(&o, at: t, dur: 0.04, gain: 0.16, decay: 90, lowpass: 0.4)
                }
            }
        case .creak:
            clicks(&o, at: 0, dur: 0.55, gain: 0.6) { x in 0.012 + 0.02 * abs(sin(x * .pi * 1.5)) }
        case .squeak:
            tone(&o, at: 0, midi: 96, dur: 0.09, gain: 0.16, partials: [(1, 1), (2, 0.2)], attack: 0.01, decay: 12, glide: 5)
            tone(&o, at: 0.13, midi: 98, dur: 0.11, gain: 0.15, partials: [(1, 1), (2, 0.2)], attack: 0.01, decay: 10, glide: 4)
        case .coo:
            let soft: [(Double, Double)] = [(1, 1), (2, 0.12)]
            tone(&o, at: 0, midi: 62, dur: 0.18, gain: 0.32, partials: soft, attack: 0.04, decay: 4, glide: 2)
            tone(&o, at: 0.2, midi: 65, dur: 0.34, gain: 0.34, partials: soft, attack: 0.05, decay: 3, glide: -3)
            tone(&o, at: 0.58, midi: 61, dur: 0.22, gain: 0.24, partials: soft, attack: 0.04, decay: 5, glide: -1)
        case .bray:
            for r in 0..<2 {
                let t = Double(r) * 0.62
                tone(&o, at: t, midi: 74, dur: 0.24, gain: 0.09, partials: nasal, attack: 0.03, decay: 3, glide: 2)
                tone(&o, at: t + 0.26, midi: 58, dur: 0.32, gain: 0.11, partials: nasal, attack: 0.03, decay: 3, glide: -3)
            }
        case .crow:
            // Cock-a-doodle-doo: three quick steps up, then the long falling "doo".
            let notes: [(Double, Double, Double, Double)] = [(0, 72, 0.1, 0), (0.12, 77, 0.1, 0), (0.24, 79, 0.12, 0), (0.39, 79, 0.5, -5)]
            for n in notes {
                tone(&o, at: n.0, midi: n.1, dur: n.2, gain: 0.1, partials: nasal, attack: 0.015, decay: 2.5, glide: n.3)
            }
        case .hum:
            // A warm low hum with a breath of air, faded in and out so repeats overlap smoothly.
            tone(&o, at: 0, midi: 50, dur: 0.34, gain: 0.22, partials: [(1, 1), (2, 0.45), (3, 0.15)], attack: 0.08, decay: 2, glide: 0.6)
            tone(&o, at: 0, midi: 57, dur: 0.34, gain: 0.08, partials: [(1, 1)], attack: 0.1, decay: 2)
            noise(&o, at: 0, dur: 0.34, gain: 0.04, decay: 3, lowpass: 0.05, attack: 0.1)
        case .horn:
            // Two reedy horn blasts, the second longer.
            let reed: [(Double, Double)] = [(1, 1), (2, 0.8), (3, 0.55), (4, 0.3), (5, 0.15), (6, 0.08)]
            tone(&o, at: 0, midi: 50, dur: 0.24, gain: 0.12, partials: reed, attack: 0.03, decay: 1.5)
            tone(&o, at: 0.3, midi: 50, dur: 0.6, gain: 0.13, partials: reed, attack: 0.04, decay: 1.4, glide: -0.6)
            tone(&o, at: 0.3, midi: 57, dur: 0.6, gain: 0.05, partials: reed, attack: 0.05, decay: 1.6, glide: -0.6)
        case .ooh:
            // A crowd's "oooh": round voices rising together, then easing off.
            for i in 0..<7 {
                tone(&o, at: Double(i) * 0.025, midi: 57 + Double((i * 5) % 9), dur: 0.7, gain: 0.07,
                     partials: [(1, 1), (2, 0.3), (3, 0.08)], attack: 0.14, decay: 3, glide: 2.5)
            }
            noise(&o, at: 0, dur: 0.5, gain: 0.05, decay: 5, lowpass: 0.08, attack: 0.1)
        case .clang:
            // Iron on stone: a heavy knock under a short metallic ring.
            tone(&o, at: 0, midi: 43, dur: 0.16, gain: 0.35, partials: [(1, 1), (1.5, 0.3)], decay: 26, glide: -4)
            tone(&o, at: 0, midi: 74, dur: 0.6, gain: 0.12, partials: [(1, 1), (2.76, 0.55), (5.4, 0.3), (8.9, 0.12)], decay: 7)
            noise(&o, at: 0, dur: 0.05, gain: 0.18, decay: 80, lowpass: 0.5)
        case .flap:
            // Three quick feathery beats.
            for i in 0..<3 {
                noise(&o, at: Double(i) * 0.085, dur: 0.07, gain: 0.8 - Float(i) * 0.15, decay: 45, lowpass: 0.22, attack: 0.012)
            }
        case .sizzle:
            // A hiss that fades, with a few crackles.
            noise(&o, at: 0, dur: 0.75, gain: 0.2, decay: 4, lowpass: 0.85, attack: 0.02)
            for i in 0..<7 {
                noise(&o, at: 0.03 + Double((i * 37) % 60) / 100, dur: 0.01, gain: 0.22, decay: 300, lowpass: 0.7)
            }
        }
        // Normalize gently so nothing clips.
        let peak = o.map { abs($0) }.max() ?? 0
        if peak > 0.9 { let g = 0.9 / peak; o = o.map { $0 * g } }
        return o
    }
}
