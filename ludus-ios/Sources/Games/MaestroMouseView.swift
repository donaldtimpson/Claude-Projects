import AVFoundation
import QuartzCore
import SwiftUI

// MARK: - Maestro Mouse (Theatre · Music) — conduct the band, live
//
// The animal band plays on and on under the lamplit band shell, and YOU hold the baton:
//   • TAP the beat anywhere on the podium — the band plays at the speed you tap (each beat lands
//     one tap-interval after your tap, so a steady tapper is exactly in time with the band);
//   • the HEIGHT of your finger is how loud they play — baton up high = loud, down low = soft
//     (slide it while you hold, or just tap high or low).
// A score scrolls past the gold "now" line at the band's own speed, with markings on it. Each
// marked stretch is judged on what the BAND actually played (its tempo and loudness on every
// beat), never on the speaker: the device volume doesn't matter. The audience reacts as it
// plays — they dance when it's right, cover their ears (🙉) when it's too loud, fall asleep
// when it drags, get dizzy when it rushes; the little owl sleeps through soft music and wakes up
// when it gets loud. A missed stretch names the marking, says what went wrong and lights the
// right zone on the podium and the speed bar.
//
// Continuous ladder (all off `d`; every kind fades in over ~1.5 and stays as review):
//   1     pictures: 🦁 LOUD / 🐭 soft (big lion, small mouse) · 🐇 FAST / 🐢 slow — one at a time,
//         8-beat stretches, the right zone glows, each picture is spoken
//   2.2   picture swells: 🐭 ◁ 🦁 getting louder / 🦁 ▷ 🐭 getting softer (slide the baton)
//   3.2   Italian: f forte · p piano · Allegro · Adagio (glossed while new)
//   4.4   cresc. / dim. (hairpins) · rit. (slow down)
//   5.6   Andante · mf · fermata (hold the note: wait, then tap on)
//   6.8   ff · pp · Presto · accel. — dynamics in five zones; two markings at once
//   6.5+  stretches shorten to one bar
//   7.6+  markings LAST until a new one replaces them (as in real scores); labels fade by 8.8
// The glow/gloss help is per marking: on while it's new, faded 1.6–3 levels after it arrived,
// and back for the next two times after a miss on it.

// MARK: Markings

private enum MMMark: String, CaseIterable {
    case lion, mouse, rabbit, turtle, grow, shrink
    case forte, piano, allegro, adagio
    case cresc, dim, rit
    case andante, mf, fermata
    case ff, pp, presto, accel

    var isTempo: Bool { [.rabbit, .turtle, .allegro, .adagio, .rit, .andante, .presto, .accel].contains(self) }
    var isPicture: Bool { [.lion, .mouse, .rabbit, .turtle, .grow, .shrink].contains(self) }
    /// A gradual change (swell or tempo change) rather than a level to hold.
    var isChange: Bool { [.grow, .shrink, .cresc, .dim, .rit, .accel].contains(self) }

    /// Where on the ladder it first appears.
    var intro: Double {
        switch self {
        case .lion, .mouse, .rabbit, .turtle: return 1
        case .grow, .shrink: return 2.2
        case .forte, .piano, .allegro, .adagio: return 3.2
        case .cresc, .dim, .rit: return 4.4
        case .andante, .mf, .fermata: return 5.6
        case .ff, .pp, .presto, .accel: return 6.8
        }
    }

    /// What's printed on the score.
    var label: String {
        switch self {
        case .lion: return "🦁"
        case .mouse: return "🐭"
        case .rabbit: return "🐇"
        case .turtle: return "🐢"
        case .grow, .shrink: return ""
        case .forte: return "f"
        case .piano: return "p"
        case .allegro: return "Allegro"
        case .adagio: return "Adagio"
        case .cresc: return "cresc."
        case .dim: return "dim."
        case .rit: return "rit."
        case .andante: return "Andante"
        case .mf: return "mf"
        case .fermata: return ""
        case .ff: return "ff"
        case .pp: return "pp"
        case .presto: return "Presto"
        case .accel: return "accel."
        }
    }

    /// The meaning, printed small under a new marking.
    var gloss: String {
        switch self {
        case .lion: return "loud"
        case .mouse: return "soft"
        case .rabbit: return "fast"
        case .turtle: return "slow"
        case .grow: return "getting louder"
        case .shrink: return "getting softer"
        case .forte: return "forte · loud"
        case .piano: return "piano · soft"
        case .allegro: return "fast"
        case .adagio: return "slow"
        case .cresc: return "crescendo · getting louder"
        case .dim: return "diminuendo · getting softer"
        case .rit: return "ritardando · slowing down"
        case .andante: return "walking pace"
        case .mf: return "mezzo-forte · medium loud"
        case .fermata: return "fermata · hold"
        case .ff: return "fortissimo · very loud"
        case .pp: return "pianissimo · very soft"
        case .presto: return "very fast"
        case .accel: return "accelerando · speeding up"
        }
    }

    /// The lesson after a miss: what the marking means and what the baton should do.
    var lesson: String {
        switch self {
        case .lion: return "🦁 means LOUD — hold the baton up HIGH"
        case .mouse: return "🐭 means soft — keep the baton down LOW"
        case .rabbit: return "🐇 means FAST — tap quickly, hop hop hop!"
        case .turtle: return "🐢 means slow — tap s-l-o-w-l-y"
        case .grow: return "Small to BIG: getting louder — slide the baton UP"
        case .shrink: return "Big to small: getting softer — slide the baton DOWN"
        case .forte: return "f = forte = loud — baton HIGH"
        case .piano: return "p = piano = soft — baton LOW"
        case .allegro: return "Allegro = fast — tap quickly"
        case .adagio: return "Adagio = slow — tap slowly"
        case .cresc: return "cresc. = crescendo = getting louder — slide UP"
        case .dim: return "dim. = diminuendo = getting softer — slide DOWN"
        case .rit: return "rit. = ritardando = slowing down — tap slower and slower"
        case .andante: return "Andante = walking pace — tap like steady steps"
        case .mf: return "mf = mezzo-forte = medium loud — baton in the MIDDLE"
        case .fermata: return "Fermata = HOLD that note — wait, then tap on"
        case .ff: return "ff = fortissimo = very loud — baton at the TOP"
        case .pp: return "pp = pianissimo = very soft — baton at the BOTTOM"
        case .presto: return "Presto = very fast — tap as quick as you can"
        case .accel: return "accel. = accelerando = speeding up — tap faster and faster"
        }
    }

    /// The lesson said aloud after a miss (pre-readers; pictures only appear below 3.2).
    var spokenLesson: String {
        switch self {
        case .lion: return "The lion means loud. Hold the baton up high!"
        case .mouse: return "The mouse means soft. Keep the baton down low."
        case .rabbit: return "The rabbit means fast. Tap quickly!"
        case .turtle: return "The turtle means slow. Tap slowly."
        case .grow: return "Getting louder. Slide the baton up!"
        case .shrink: return "Getting softer. Slide the baton down."
        default: return ""
        }
    }

    /// Said aloud as the picture reaches the band (pre-readers).
    var spoken: String {
        switch self {
        case .lion: return "Lion! Loud!"
        case .mouse: return "Mouse. Soft."
        case .rabbit: return "Rabbit! Fast!"
        case .turtle: return "Turtle. Slow."
        case .grow: return "Getting louder!"
        case .shrink: return "Getting softer."
        default: return ""
        }
    }
}

/// How finely the podium and the speed bar are divided when a stretch is written.
private enum MMDynScheme { case coarse, mid, fine }    // loud/soft · + mf · pp p mf f ff
private enum MMTempoScheme { case coarse, mid, fine }  // fast/slow · + andante · + presto

/// The zone (baton height 0…1) a dynamic marking asks for.
private func mmDynZone(_ m: MMMark, _ s: MMDynScheme, tol: Double) -> ClosedRange<Double>? {
    switch m {
    case .lion: return 0.58...1
    case .mouse: return 0...0.42
    case .forte:
        switch s {
        case .coarse: return 0.58...1
        case .mid: return (0.6 - tol)...1
        case .fine: return (0.6 - tol)...(0.8 + tol)
        }
    case .piano:
        switch s {
        case .coarse: return 0...0.42
        case .mid: return 0...(0.4 + tol)
        case .fine: return (0.2 - tol)...(0.4 + tol)
        }
    case .mf: return (0.4 - tol)...(0.6 + tol)
    case .ff: return (0.8 - tol)...1
    case .pp: return 0...(0.2 + tol)
    default: return nil
    }
}

/// The zone (beats per minute) a tempo marking asks for.
private func mmTempoZone(_ m: MMMark, _ s: MMTempoScheme, tol: Double) -> ClosedRange<Double>? {
    switch m {
    case .rabbit: return 110...230
    case .turtle: return 40...90
    case .adagio: return s == .coarse ? 40...90 : 40...(80 + tol)
    case .allegro:
        switch s {
        case .coarse: return 110...230
        case .mid: return (116 - tol)...230
        case .fine: return (116 - tol)...(164 + tol)
        }
    case .andante: return (80 - tol)...(112 + tol)
    case .presto: return (168 - tol)...230
    default: return nil
    }
}

private enum MMRule: Equatable {
    case level(ClosedRange<Double>)       // baton height held in a zone
    case bpm(ClosedRange<Double>)         // band tempo held in a zone
    case swell(up: Bool)                  // baton slides up (crescendo) / down
    case tempoChange(faster: Bool)        // accelerando / ritardando
    case hold                             // fermata
}

private struct MMReq: Equatable {
    let mark: MMMark
    let rule: MMRule
    var persisted = false                 // an earlier marking still in force (no new sign)
    var grace = 1                         // opening beats not judged (time to react)
}

private enum MMResult: Equatable { case great, good, missed }

/// One stretch of the score: its markings and what they ask of the band.
private struct MMSection: Identifiable, Equatable {
    let id: Int
    let start: Int                        // global beat
    let beats: Int
    let marks: [MMMark]
    var reqs: [MMReq]
    var help: Bool
    var need: Double = 0.6                // fraction of judged beats that must be in the zone
    var result: MMResult?
    var end: Int { start + beats }
    var fermataBeat: Int? { marks.contains(.fermata) ? end - 1 : nil }
}

/// What the band played on one beat.
private struct MMSample: Equatable { let bpm: Double; let h: Double }

// MARK: Judging (pure, so the self-check can brute-test it)

private struct MMVerdict { var pass: Bool; var quality: Double; var failing: MMReq?; var diag: String? }

private func mmJudge(_ s: MMSection, samples: [MMSample], holdGap: Double?, beatLen: Double) -> MMVerdict {
    var v = MMVerdict(pass: true, quality: 1, failing: nil, diag: nil)
    func fail(_ r: MMReq, _ q: Double, _ diag: String?) {
        v.quality = min(v.quality, q)
        if v.pass { v.pass = false; v.failing = r; v.diag = diag }
    }
    func mean(_ xs: [Double]) -> Double { xs.isEmpty ? 0 : xs.reduce(0, +) / Double(xs.count) }
    for r in s.reqs {
        switch r.rule {
        case .level(let z), .bpm(let z):
            let isBpm: Bool = { if case .bpm = r.rule { return true }; return false }()
            let judged = samples.dropFirst(min(r.grace, max(0, samples.count - 1))).map { isBpm ? $0.bpm : $0.h }
            guard !judged.isEmpty else { continue }
            let frac = Double(judged.filter { z.contains($0) }.count) / Double(judged.count)
            if frac >= s.need { v.quality = min(v.quality, frac) } else {
                fail(r, frac, mmDiag(judged, z, isBpm: isBpm))
            }
        case .swell(let up):
            guard samples.count >= 4 else { continue }
            let a = mean(samples.prefix(2).map(\.h)), b = mean(samples.suffix(2).map(\.h))
            let delta = up ? b - a : a - b
            if delta >= 0.2 { v.quality = min(v.quality, min(1, 0.6 + delta)) }
            else { fail(r, max(0, delta), up ? "It didn't get louder" : "It didn't get softer") }
        case .tempoChange(let faster):
            guard samples.count >= 4 else { continue }
            let a = mean(samples.prefix(2).map(\.bpm)), b = mean(samples.suffix(2).map(\.bpm))
            let ok = faster ? b >= a * 1.15 : b <= a * 0.87
            let ratio = faster ? b / max(1, a) : a / max(1, b)
            if ok { v.quality = min(v.quality, min(1, 0.5 + (ratio - 1) * 1.5)) }
            else { fail(r, 0.3, faster ? "It didn't speed up" : "It didn't slow down") }
        case .hold:
            let g = holdGap ?? 99
            if g >= 1.7 * beatLen { v.quality = min(v.quality, 1) } else { fail(r, 0.2, "Too short") }
        }
    }
    return v
}

/// Why a held level was missed: where most of the off beats fell, or "keep it steady" when the
/// player swung both ways (so an uneven player isn't told the wrong reason by an average).
private func mmDiag(_ xs: [Double], _ z: ClosedRange<Double>, isBpm: Bool) -> String {
    let above = xs.filter { $0 > z.upperBound }.count, below = xs.filter { $0 < z.lowerBound }.count
    if above > 0 && below > 0 && max(above, below) < 2 * min(above, below) { return "Keep it steady" }
    if above >= below { return isBpm ? "Too fast" : "Too loud" }
    return isBpm ? "Too slow" : "Too soft"
}

// MARK: The composer — writes the score a stretch at a time, off `d`

@MainActor
private struct MMComposer {
    var nextId = 0
    var nextStart = 0
    var activeTempo: MMMark?              // the last level marking of each kind (still in force)
    var activeDyn: MMMark?
    var activeTempoZone: ClosedRange<Double>?
    var activeDynZone: ClosedRange<Double>?
    var lastDimTempo = false
    var lastMarks: [MMMark] = []
    var lastWasFermata = false
    var boost: [MMMark: Int] = [:]        // help returns for the next N times after a miss

    /// The warm-up: one bar with no marking, so the band gets going.
    mutating func warmUp(d: Double) -> MMSection {
        let s = MMSection(id: nextId, start: nextStart, beats: d < 2 ? 8 : 4, marks: [], reqs: [], help: false)
        nextId += 1; nextStart += s.beats
        return s
    }

    mutating func next(_ m: ArcadeModel) -> [MMSection] {
        let d = m.d
        let kind = m.tier([1, 2.2, 3.2, 4.4, 5.6, 6.8])
        let pools: [[MMMark]] = [[.lion, .mouse, .rabbit, .turtle], [.grow, .shrink], [.forte, .piano, .allegro, .adagio],
                                 [.cresc, .dim, .rit], [.andante, .mf, .fermata], [.ff, .pp, .presto, .accel]]
        var pool = pools[kind]
        // Lean toward switching between speed and loudness (pictures), so both get practised.
        if kind == 0 {
            let wantTempo = LudusDice.unit() < 0.65 ? !lastDimTempo : lastDimTempo
            pool = pool.filter { $0.isTempo == wantTempo }
        }
        if lastWasFermata { pool.removeAll { $0 == .fermata } }
        if pool.isEmpty { pool = [.forte, .piano] }
        var mark = pool.dicePick()!
        for _ in 0..<8 where repeatsActive(mark, d: d) { mark = pool.dicePick()! }

        var out: [MMSection] = []
        // A swell needs somewhere to go: louder only from soft, softer only from loud. Same for tempo.
        if let pre = prerequisite(for: mark, d: d) { out.append(section([pre], m)) }
        var marks = [mark]
        // Two markings at once (one of each kind) once the five-zone marks are in.
        if !mark.isChange && mark != .fermata && m.chance(0.5, from: 6.8, to: 8.5) {
            let other = availableLevelMarks(d: d).filter { $0.isTempo != mark.isTempo && !$0.isPicture }
            if let o = other.filter({ !repeatsActive($0, d: d) }).dicePick() { marks.append(o) }
        }
        out.append(section(marks, m))
        return out
    }

    private func availableLevelMarks(d: Double) -> [MMMark] {
        MMMark.allCases.filter { !$0.isChange && $0 != .fermata && $0.intro <= d + 0.0001 }
    }

    /// Would this marking ask for the zone the band is already in (a free pass)?
    private func repeatsActive(_ mark: MMMark, d: Double) -> Bool {
        if lastMarks.contains(mark) { return true }
        if let z = dynZone(mark, d: d), let a = activeDynZone, z.overlaps(a), abs(z.lowerBound - a.lowerBound) < 0.15 { return true }
        if let z = tempoZone(mark, d: d), let a = activeTempoZone, abs(z.lowerBound - a.lowerBound) < 15 { return true }
        return false
    }

    private func prerequisite(for mark: MMMark, d: Double) -> MMMark? {
        let soft: MMMark = d >= 3.2 ? .piano : .mouse, loud: MMMark = d >= 3.2 ? .forte : .lion
        switch mark {
        case .grow, .cresc: return (activeDynZone.map { $0.upperBound <= 0.5 } ?? false) ? nil : (mark == .grow ? .mouse : soft)
        case .shrink, .dim: return (activeDynZone.map { $0.lowerBound >= 0.5 } ?? false) ? nil : (mark == .shrink ? .lion : loud)
        case .rit: return (activeTempoZone.map { $0.lowerBound >= 78 } ?? false) ? nil : .allegro
        case .accel: return (activeTempoZone.map { $0.upperBound <= 113 } ?? false) ? nil : .adagio
        default: return nil
        }
    }

    func dynScheme(_ d: Double) -> MMDynScheme { d >= 6.8 ? .fine : (d >= 5.6 ? .mid : .coarse) }
    func tempoScheme(_ d: Double) -> MMTempoScheme { d >= 6.8 ? .fine : (d >= 5.6 ? .mid : .coarse) }
    func tol(_ d: Double) -> Double { max(0.02, min(0.05, 0.05 - (d - 1) * 0.004)) }
    func tempoTol(_ d: Double) -> Double { max(2, min(6, 6 - (d - 1) * 0.5)) }
    func dynZone(_ m: MMMark, d: Double) -> ClosedRange<Double>? { mmDynZone(m, dynScheme(d), tol: tol(d)) }
    func tempoZone(_ m: MMMark, d: Double) -> ClosedRange<Double>? { mmTempoZone(m, tempoScheme(d), tol: tempoTol(d)) }

    private mutating func section(_ marks: [MMMark], _ m: ArcadeModel) -> MMSection {
        let d = m.d
        let fermata = marks.contains(.fermata)
        let change = marks.contains { $0.isChange }
        let beats = (fermata || (!change && m.chance(0.65, from: 6.5, to: 9))) ? 4 : 8
        var reqs: [MMReq] = []
        let young = d < 3
        for mk in marks {
            if let z = dynZone(mk, d: d) { reqs.append(MMReq(mark: mk, rule: .level(z), grace: beats == 8 ? (young ? 2 : 1) : 1)) }
            if let z = tempoZone(mk, d: d) { reqs.append(MMReq(mark: mk, rule: .bpm(z), grace: beats == 8 ? (young ? 3 : 2) : 2)) }
            switch mk {
            case .grow, .cresc: reqs.append(MMReq(mark: mk, rule: .swell(up: true)))
            case .shrink, .dim: reqs.append(MMReq(mark: mk, rule: .swell(up: false)))
            case .rit: reqs.append(MMReq(mark: mk, rule: .tempoChange(faster: false)))
            case .accel: reqs.append(MMReq(mark: mk, rule: .tempoChange(faster: true)))
            case .fermata: reqs.append(MMReq(mark: mk, rule: .hold))
            default: break
            }
        }
        // Markings last until replaced: from ~7.6 the older one is judged too (no new sign printed).
        if m.chance(1, from: 7.6, to: 8.8) && !fermata {
            if !marks.contains(where: { $0.isTempo }), let a = activeTempo, let z = activeTempoZone {
                reqs.append(MMReq(mark: a, rule: .bpm(z), persisted: true, grace: 0))
            }
            if !marks.contains(where: { !$0.isTempo }), let a = activeDyn, let z = activeDynZone {
                reqs.append(MMReq(mark: a, rule: .level(z), persisted: true, grace: 0))
            }
        }
        // Help (glow + gloss) while a marking is new, and again after a miss on it.
        var help = false
        for mk in marks {
            let age = d - mk.intro
            let p = age < 1.6 ? 1 : max(0, 1 - (age - 1.6) / 1.4)
            if LudusDice.unit() < p { help = true }
            if let b = boost[mk], b > 0 { help = true; boost[mk] = b - 1 }
        }
        let s = MMSection(id: nextId, start: nextStart, beats: beats, marks: marks, reqs: reqs, help: help,
                          need: max(0.6, min(0.75, 0.6 + (d - 1) * 0.02)))
        nextId += 1; nextStart += beats
        // What stays in force afterwards.
        for mk in marks {
            if mk.isTempo {
                if mk.isChange { activeTempo = nil; activeTempoZone = nil }
                else { activeTempo = mk; activeTempoZone = tempoZone(mk, d: d) }
            } else if mk != .fermata {
                if mk.isChange { activeDyn = nil; activeDynZone = nil }
                else { activeDyn = mk; activeDynZone = dynZone(mk, d: d) }
            }
        }
        if let f = marks.first, f != .fermata { lastDimTempo = f.isTempo }
        lastMarks = marks
        lastWasFermata = fermata
        return s
    }
}

// MARK: The band's tunes (C major, in the band's loop)

private struct MMNote { let at: Double; let len: Double; let midi: Int }
private struct MMTune {
    let name: String
    let notes: [MMNote]
    let chords: [Int]                     // one per two beats: 0 = C, 5 = F, 7 = G
    let beats: Int
    init(_ name: String, _ seq: [(Int, Double)], chords: [Int]) {
        var t = 0.0, ns: [MMNote] = []
        for (m, l) in seq { ns.append(MMNote(at: t, len: l, midi: m)); t += l }
        self.name = name; notes = ns; self.chords = chords; beats = Int(t.rounded())
    }
}

// C5 = 72, D5 74, E5 76, F5 77, G5 79, A5 81; G4 = 67.
private let mmTunes: [MMTune] = [
    MMTune("Twinkle, Twinkle, Little Star",
           [(72, 1), (72, 1), (79, 1), (79, 1), (81, 1), (81, 1), (79, 2),
            (77, 1), (77, 1), (76, 1), (76, 1), (74, 1), (74, 1), (72, 2)],
           chords: [0, 0, 5, 0, 5, 0, 7, 0]),
    MMTune("Ode to Joy",
           [(76, 1), (76, 1), (77, 1), (79, 1), (79, 1), (77, 1), (76, 1), (74, 1),
            (72, 1), (72, 1), (74, 1), (76, 1), (76, 1.5), (74, 0.5), (74, 2),
            (76, 1), (76, 1), (77, 1), (79, 1), (79, 1), (77, 1), (76, 1), (74, 1),
            (72, 1), (72, 1), (74, 1), (76, 1), (74, 1.5), (72, 0.5), (72, 2)],
           chords: [0, 0, 7, 7, 0, 0, 7, 7, 0, 0, 7, 7, 0, 0, 7, 0]),
    MMTune("Frère Jacques",
           [(72, 1), (74, 1), (76, 1), (72, 1), (72, 1), (74, 1), (76, 1), (72, 1),
            (76, 1), (77, 1), (79, 2), (76, 1), (77, 1), (79, 2),
            (79, 0.5), (81, 0.5), (79, 0.5), (77, 0.5), (76, 1), (72, 1),
            (79, 0.5), (81, 0.5), (79, 0.5), (77, 0.5), (76, 1), (72, 1),
            (72, 1), (67, 1), (72, 2), (72, 1), (67, 1), (72, 2)],
           chords: Array(repeating: 0, count: 16)),
]

private func mmTriad(_ root: Int) -> [Int] {
    switch root {
    case 5: return [60, 65, 69]      // F/C
    case 7: return [59, 62, 67]      // G/B
    default: return [60, 64, 67]     // C
    }
}
private func mmBass(_ root: Int) -> Int { [0: 48, 5: 41, 7: 43][root] ?? 48 }

/// Baton height → how hard the band plays (about 22 dB from bottom to top).
private func mmVel(_ h: Double) -> Float { Float(0.07 * pow(1 / 0.07, max(0, min(1, h)))) }

// MARK: Model

private enum MMMood: Equatable { case idle, dance, tooLoud, tooSoft, tooFast, tooSlow, hush }

@MainActor
private final class MaestroModel: ArcadeModel {
    @Published var sections: [MMSection] = []
    @Published var waiting = true             // the band waits for the first tap
    @Published var holding = false            // a fermata is being held
    @Published var lesson: String?
    @Published var lessonMark: MMMark?
    @Published var mood = MMMood.idle
    @Published var ovation = 0
    @Published var roses = 0                 // a great stretch: roses thrown onto the bandstand
    var bandAnchor: CGPoint?                 // the band's middle (shell coordinates)
    @Published var nowMarks: [MMMark] = []    // the marking(s) the band is playing now
    @Published var nowHelp = false
    @Published var height = 0.5               // the baton (0 = bottom … 1 = top)

    // Timing, on the media clock (read every frame by the scene; not published).
    private(set) var beatClock: [(b: Int, t: Double, len: Double, h: Double)] = []
    private(set) var beatLen = 0.6            // 100 bpm until the conductor says otherwise
    private(set) var holdStart = 0.0
    private(set) var tumbleAt = -10.0
    private(set) var flickAt = -10.0
    private var nextBeat = 0
    private var nextBeatTime = 0.0
    private var lastTap: Double?
    private var lastInterval: Double?
    private var gaps: [Double] = []           // the last few tap gaps (tempo = their median)
    private var samples: [Int: MMSample] = [:]
    private var composer = MMComposer()
    private var tuneSegs: [(start: Int, tune: Int)] = [(0, 0)]
    private var timer: Timer?
    private var token = 0
    private var spokenOnce: Set<MMMark> = []
    private var relight: (MMReq, Double)?

    init() { super.init(key: GameID.maestroMouse.rawValue) }
    /// About 75 s a level for a child: ~5.5 s a cue at I → 4 s by VI: 12 at I (65 s), then 15 (~60–75 s).
    override func perLevel(_ level: Int) -> Int { level == 1 ? 12 : 15 }

    override func onBegin() {
        token += 1
        timer?.invalidate()
        ToneSynth.shared.silence()
        composer = MMComposer()
        composer.nextStart = 0
        nextBeat = 0; lastTap = nil; lastInterval = nil; gaps = []
        relight = nil; nowMarks = []
        sections = [composer.warmUp(d: d)]
        fillScore()
        tuneSegs = [(0, (startLevel - 1) % mmTunes.count)]
        beatClock = []; samples = [:]
        beatLen = 0.6; height = 0.5
        waiting = true; holding = false; lesson = nil; lessonMark = nil; mood = .idle
        botIntent = [:]; botBase = [:]
        if d < 3.2 { LibraryVoice.say("Tap, tap, tap, to start the band!") }
        let tok = token
        timer = Timer.scheduledTimer(withTimeInterval: 1.0 / 90, repeats: true) { [weak self] t in
            Task { @MainActor in
                guard let self, self.token == tok else { t.invalidate(); return }
                self.tick()
            }
        }
    }

    override func onLevelUp() {
        // A new tune from the next loop boundary that's safely off the visible score.
        let seg = tuneSegs.last!
        let len = mmTunes[seg.tune].beats
        var at = seg.start
        while at < nextBeat + 10 { at += len }
        tuneSegs.append((at, (seg.tune + 1) % mmTunes.count))
    }

    func stopBand() { token += 1; timer?.invalidate(); timer = nil }

    // MARK: Score lookup

    func section(at b: Int) -> MMSection? { sections.last { $0.start <= b && b < $0.end } }
    private func sectionIndex(at b: Int) -> Int? { sections.lastIndex { $0.start <= b && b < $0.end } }

    func tune(at b: Int) -> (tune: MMTune, beat: Int) {
        let seg = tuneSegs.last { $0.start <= b } ?? tuneSegs[0]
        let t = mmTunes[seg.tune]
        return (t, ((b - seg.start) % t.beats + t.beats) % t.beats)
    }

    private func fillScore() {
        while (sections.last?.end ?? 0) < nextBeat + 28 { sections += composer.next(self) }
        sections.removeAll { $0.end < nextBeat - 14 }
        if samples.count > 64 { samples = samples.filter { $0.key >= nextBeat - 32 } }
    }

    /// Where the band is, in beats (fractional), at media time `now`.
    func position(_ now: Double) -> Double {
        guard let last = beatClock.last(where: { $0.t <= now }) else {
            return waiting ? -0.6 : Double(nextBeat) - 0.6
        }
        let cap = last.b == holdBeat ? 0.6 : 0.999
        return Double(last.b) + min(cap, (now - last.t) / last.len)
    }
    private var holdBeat: Int? { holding ? beatClock.last?.b : nil }

    /// The baton level the band is playing at right now (for the dancers' bounce).
    func playedLevel(_ now: Double) -> Double { beatClock.last(where: { $0.t <= now })?.h ?? height }
    var bpm: Double { 60 / beatLen }

    // MARK: The conductor

    func setHeight(_ h: Double) {
        let v = max(0, min(1, h))
        if v != height { height = v }       // a same-value set would still re-render every view on the model
    }

    /// Finger down on the podium: a beat (and a baton height).
    func touchDown(h: Double, at t: Double = ludusMediaTime()) {
        guard phase == .playing else { return }
        setHeight(h)
        flickAt = t
        Haptics.tap(0.35 + 0.4 * h)
        if waiting {
            waiting = false
            lastTap = t
            nextBeatTime = t + 0.08
            return
        }
        if holding {
            if t < holdStart + 0.15 { return }          // that was the tap for the held beat itself
            lastTap = t; lastInterval = nil; gaps = []
            resolveHold(gap: t - holdStart, resume: t + beatLen)
            return
        }
        if let last = lastTap {
            let iv = t - last
            if iv < 0.24 { return }                       // a bounce, not a beat
            if iv <= 1.6 {
                // The median of the last three gaps, so one hesitant tap doesn't jerk the band.
                gaps.append(iv)
                if gaps.count > 3 { gaps.removeFirst() }
                let sorted = gaps.sorted()
                let L = sorted.count == 2 ? (sorted[0] + sorted[1]) / 2 : sorted[sorted.count / 2]
                beatLen = max(0.27, min(1.5, L))
                lastInterval = iv
            } else {
                lastInterval = nil; gaps = []             // a long pause: just pick up from here
            }
        }
        lastTap = t
        // The band plays its next beat one beat after the tap (so a steady tapper is in time).
        let lastT = beatClock.last?.t ?? t
        nextBeatTime = max(t + beatLen, lastT + 0.55 * beatLen)
    }

    // MARK: The band

    private func tick() {
        guard phase == .playing else { stopBand(); return }
        let now = ludusMediaTime()
        botTick(now)
        if waiting { return }
        if holding {
            if now > holdStart + max(3.2, 3.5 * beatLen) { resolveHold(gap: 99, resume: now + 0.12) }
            return
        }
        var n = 0
        while !holding && nextBeatTime - now < 0.16 && n < 3 { scheduleBeat(now); n += 1 }
    }

    private func scheduleBeat(_ now: Double) {
        let b = nextBeat
        fillScore()
        // Entering a new stretch: judge the one that just ended.
        if let i = sectionIndex(at: b), sections[i].start == b, i > 0, sections[i - 1].result == nil, sections[i - 1].fermataBeat == nil,
           !sections[i - 1].reqs.isEmpty {
            judge(i - 1, holdGap: nil, at: nextBeatTime)
        }
        let L = beatLen, h = height, v = mmVel(h)
        let sec = section(at: b)
        let isHold = sec?.fermataBeat == b
        let (tune, tb) = tune(at: b)
        var ev: [ToneEvent] = []
        for note in tune.notes where note.at >= Double(tb) - 0.001 && note.at < Double(tb + 1) - 0.001 {
            ev.append(ToneEvent(at: (note.at - Double(tb)) * L, midi: note.midi, vel: v * 0.9,
                                dur: isHold ? 2.4 : min(note.len * L * 0.92, 1.1)))
        }
        let root = tune.chords[(tb / 2) % tune.chords.count]
        if isHold {
            ev += mmTriad(root).map { ToneEvent(midi: $0, vel: v * 0.4, dur: 2.4) }
            ev.append(ToneEvent(midi: mmBass(root), vel: v * 0.7, dur: 2.4))
            ev.append(ToneEvent(midi: mmTriad(root)[0] + 24, vel: v * 0.35, dur: 2.0, voice: .chime))
            ev.append(ToneEvent(midi: 0, vel: v * 0.6, dur: 0.3, voice: .drum))
        } else if tb % 2 == 0 {
            ev.append(ToneEvent(midi: mmBass(root), vel: v * 0.7, dur: min(1.8 * L, 0.9)))
            ev.append(ToneEvent(midi: 0, vel: v * 0.6, dur: 0.3, voice: .drum))
        } else {
            ev += mmTriad(root).map { ToneEvent(midi: $0, vel: v * 0.32, dur: min(0.5 * L, 0.3)) }
            ev.append(ToneEvent(midi: 81, vel: v * 0.35, dur: 0.06, voice: .block))
        }
        // Aim so the beat reaches the SPEAKER at nextBeatTime (playTimed reports when it does).
        let lat = AVAudioSession.sharedInstance().outputLatency
        let tAud = ToneSynth.shared.playTimed(ev, lead: max(0.005, nextBeatTime - lat - now))
        samples[b] = MMSample(bpm: 60 / L, h: h)
        #if DEBUG
        // A capture can hold the band on an exact beat (LUDUS_FREEZE="[Maestro] beat=40.").
        LudusFreeze.see("[Maestro] beat=\(b).", at: tAud)
        #endif
        beatClock.append((b, tAud, L, h))
        if beatClock.count > 12 { beatClock.removeFirst(beatClock.count - 12) }
        nextBeat = b + 1
        if isHold {
            holding = true
            holdStart = tAud
            nextBeatTime = .infinity
        } else {
            nextBeatTime = tAud + L
        }
        // Pre-readers hear each picture as it arrives.
        if let up = section(at: b + 2), up.start == b + 2, let mk = up.marks.first, !mk.spoken.isEmpty,
           d < 2.4 || !spokenOnce.contains(mk), d < 3.4 {
            spokenOnce.insert(mk)
            let tok = token
            DispatchQueue.main.asyncAfter(deadline: .now() + max(0, tAud - now)) { [weak self] in
                guard let self, self.phase == .playing, self.token == tok else { return }
                LibraryVoice.say(mk.spoken)
            }
        }
        // The audience reacts on the beat itself.
        let m = moodFor(sec, beat: b, sample: samples[b]!)
        let tok = token
        DispatchQueue.main.asyncAfter(deadline: .now() + max(0, tAud - now)) { [weak self] in
            guard let self, self.phase == .playing, self.token == tok else { return }
            if self.mood != m { self.mood = m }
            let marks = sec?.marks ?? [], help = sec?.help ?? false
            if self.nowMarks != marks || self.nowHelp != help { self.nowMarks = marks; self.nowHelp = help }
        }
    }

    private func moodFor(_ s: MMSection?, beat b: Int, sample: MMSample) -> MMMood {
        guard let s, !s.reqs.isEmpty else { return .idle }
        if s.fermataBeat == b { return .hush }
        let k = b - s.start
        var judged = false
        for r in s.reqs {
            switch r.rule {
            case .level(let z) where k >= r.grace:
                judged = true
                if sample.h > z.upperBound { return .tooLoud }
                if sample.h < z.lowerBound { return .tooSoft }
            case .bpm(let z) where k >= r.grace:
                judged = true
                if sample.bpm > z.upperBound { return .tooFast }
                if sample.bpm < z.lowerBound { return .tooSlow }
            case .swell, .tempoChange: judged = true
            default: break
            }
        }
        return judged ? .dance : (mood == .dance ? .dance : .idle)
    }

    private func resolveHold(gap: Double, resume: Double) {
        holding = false
        nextBeatTime = resume
        if let i = sections.lastIndex(where: { $0.fermataBeat != nil && $0.result == nil && $0.start < nextBeat }) {
            judge(i, holdGap: gap, at: ludusMediaTime())
        }
    }

    private func judge(_ i: Int, holdGap: Double?, at t: Double) {
        let s = sections[i]
        guard s.result == nil else { return }
        let ss = (s.start..<s.end).compactMap { samples[$0] }
        let v = mmJudge(s, samples: ss, holdGap: holdGap, beatLen: beatLen)
        sections[i].result = v.pass ? (v.quality >= 0.9 ? .great : .good) : .missed
        if !v.pass, let r = v.failing {
            composer.boost[r.mark] = 2
            // The lesson lands as the next stretch begins: give that stretch two extra beats of grace.
            if let j = sections.firstIndex(where: { $0.start == s.end }) {
                for k in sections[j].reqs.indices {
                    sections[j].reqs[k].grace = min(sections[j].beats - 2, sections[j].reqs[k].grace + 2)
                }
            }
        }
        #if DEBUG
        if ProcessInfo.processInfo.environment["LUDUS_MAESTRO_LOG"] != nil {
            NSLog("Maestro judge %@ beats=%d end=%d pass=%d q=%.2f hold=%.2f bpm=%@ h=%@", s.marks.map(\.rawValue).joined(separator: "+"), s.beats, s.end,
                  v.pass ? 1 : 0, v.quality, holdGap ?? -1, ss.map { String(Int($0.bpm)) }.joined(separator: ","),
                  ss.map { String(format: "%.2f", $0.h) }.joined(separator: ","))
        }
        #endif
        let tok = token
        DispatchQueue.main.asyncAfter(deadline: .now() + max(0, t - ludusMediaTime())) { [weak self] in
            guard let self, self.phase == .playing, self.token == tok else { return }
            if v.pass {
                if let p = self.bandAnchor { self.burst(at: p) }
                self.hit(points: v.quality >= 0.9 ? 2 : 1)
                self.ovation += 1
                self.praise(self.ovation)
                // The lawn cheers a well-played stretch (and throws roses at a great one); a
                // merely good one gets a smaller hand.
                if v.quality >= 0.9 {
                    Sfx.play(.cheer, volume: 0.45)
                    self.roses += 1
                } else {
                    Sfx.play(.cheer, volume: 0.22)
                }
            } else {
                let r = v.failing!
                var text = r.mark.lesson
                if r.persisted { text = "Still \(r.mark.label)! A marking lasts until a new one. " + text }
                else if let dg = v.diag { text = dg + "! " + text }
                withAnimation(.spring(response: 0.3, dampingFraction: 0.6)) { self.lesson = text; self.lessonMark = r.mark }
                self.relight = (r, ludusMediaTime() + 3.5)
                if self.d < 3.2, !r.mark.spokenLesson.isEmpty {
                    LibraryVoice.say((v.diag.map { $0 + "! " } ?? "") + r.mark.spokenLesson)
                }
                self.tumbleAt = ludusMediaTime()
                self.miss(delay: 2.6)
                let lt = self.token, shown = text
                DispatchQueue.main.asyncAfter(deadline: .now() + 4.2) { [weak self] in
                    guard let self, self.token == lt, self.lesson == shown else { return }
                    withAnimation(.easeOut(duration: 0.3)) { self.lesson = nil; self.lessonMark = nil }
                }
            }
        }
    }

    /// The zones the podium and speed bar should light (the stretch now playing, when help is on,
    /// or after a miss on its marking).
    func glow(at b: Int) -> (dyn: (ClosedRange<Double>, MMMark)?, tempo: (ClosedRange<Double>, MMMark)?, swell: Bool?, change: Bool?) {
        // Look one beat ahead, so the light comes on just as the sign reaches the line.
        var reqs: [MMReq] = []
        if let s = section(at: max(0, b + 1)) ?? section(at: b), s.help || (lessonMark.map { s.marks.contains($0) } ?? false) {
            reqs = s.reqs.filter { !$0.persisted }
        }
        // Just after a miss, the missed marking's zone lights up whatever is playing now.
        if let rl = relight, ludusMediaTime() < rl.1 { reqs.append(rl.0) }
        var dz: (ClosedRange<Double>, MMMark)?, tz: (ClosedRange<Double>, MMMark)?, sw: Bool?, ch: Bool?
        for r in reqs {
            switch r.rule {
            case .level(let z): dz = (z, r.mark)
            case .bpm(let z): tz = (z, r.mark)
            case .swell(let up): sw = up
            case .tempoChange(let f): ch = f
            case .hold: break
            }
        }
        return (dz, tz, sw, ch)
    }

    /// Which podium/speed-bar labels exist yet (and how strongly they show).
    var schemeDyn: MMDynScheme { composer.dynScheme(d) }
    var schemeTempo: MMTempoScheme { composer.tempoScheme(d) }
    var labelOpacity: Double { max(0, min(1, 1 - (d - 7.8))) }

    // MARK: Bot — conducts on the media clock, right (or deliberately wrong) per stretch

    private var botOn = false
    private var botCorrect = true
    private var botIntent: [Int: Bool] = [:]
    private var botBase: [Int: Double] = [:]

    override func botAct(correct: Bool) {
        botOn = true
        botCorrect = correct
    }

    private func botTick(_ now: Double) {
        guard botOn else { return }
        if waiting { touchDown(h: 0.5, at: now); return }
        guard let s = section(at: holding ? nextBeat - 1 : nextBeat) else { return }
        if botIntent[s.id] == nil { botIntent[s.id] = botCorrect }
        let right = botIntent[s.id]!
        let k = max(0, nextBeat - s.start)
        if botBase[s.id] == nil { botBase[s.id] = beatLen }
        var hT = height, LT = botBase[s.id]!
        for r in s.reqs {
            switch r.rule {
            case .level(let z):
                let mid = (z.lowerBound + z.upperBound) / 2
                hT = right ? mid : (mid > 0.5 ? 0.12 : 0.88)
            case .bpm(let z):
                let mid = (z.lowerBound + min(z.upperBound, 200)) / 2
                LT = 60 / (right ? mid : (mid > 100 ? 66 : 150))
            case .swell(let up):
                if right { let f = Double(k) / Double(max(1, s.beats - 1)); hT = up ? 0.1 + 0.8 * f : 0.9 - 0.8 * f }
            case .tempoChange(let faster):
                if right { LT = botBase[s.id]! * pow(faster ? 0.93 : 1.08, Double(k)) }
            case .hold: break
            }
        }
        setHeight(hT)
        // The bot taps ON its beat (not on the first tick after it), so its tempo is exactly
        // what it means to play, whatever the tick rate or a busy main thread.
        if holding {
            let due = holdStart + (right ? 2.3 : 1.0) * beatLen
            if now >= due { touchDown(h: hT, at: due) }
            return
        }
        if let last = lastTap {
            let due = last + max(0.27, min(1.5, LT))
            if now >= due { touchDown(h: hT, at: due) }
        }
    }
}

// MARK: View

struct MaestroMouseView: View {
    let onClose: () -> Void
    @StateObject private var model = MaestroModel()

    var body: some View {
        ArcadeShell(model: model, spec: GameID.maestroMouse.spec!, accent: Lu.coral, onClose: onClose,
                    backdrop: { MMGarden() }) {
            // A short stage (an iPad held sideways, a small phone): the band shell gives up some
            // height so the podium stays whole.
            GeometryReader { g in
            let short = g.size.height < 760
            // One shared 30 Hz frame clock drives the stage, the score, the speed bar and the
            // podium (the band's timing and the judging run on the audio clock, not this).
            TimelineView(.animation(minimumInterval: 1.0 / 30, paused: model.phase != .playing)) { tl in
            let frame = ludusFrameDate(tl.date)
            VStack(spacing: 6) {
                HUDSpace(56)
                MMStage(model: model, frame: frame).frame(height: short ? 186 : 232)
                MMScore(model: model, frame: frame).frame(height: 128)
                MMMessage(model: model).frame(height: 52)
                MMTempoBar(model: model, frame: frame).frame(height: 50)
                MMPodium(model: model, frame: frame).frame(minHeight: short ? 168 : 200)
                    .padding(.bottom, 8)
            }
            .padding(.horizontal, 12)
            }
            }
        }
        .theatreSound(playing: model.phase == .playing)
        .onDisappear { model.stopBand(); LibraryVoice.stop() }
        .onChange(of: model.phase) { p in if p != .playing { LibraryVoice.stop() } }
        #if DEBUG
        .onAppear { if ProcessInfo.processInfo.environment["LUDUS_SELFCHECK"] != nil { mmSelfCheck(model) } }
        #endif
    }
}

// MARK: Stage — the band shell, the band, the conductor, the audience

private struct MMStage: View {
    @ObservedObject var model: MaestroModel
    let frame: Date
    private let players: [(head: String, inst: String, tunic: UInt)] = [("🐘", "🎺", 0x4a7ac8), ("🐻", "🥁", 0xc84a3a), ("🐸", "🎻", 0x3a9a5a), ("🐷", "🎷", 0xc87ab8)]
    private let crowd = ["🦔", "🐰", "🦉", "🐿️", "🦊"]

    var body: some View {
        Group {
            let now = ludusMediaTime()
            let t = frame.timeIntervalSinceReferenceDate
            let pos = model.position(now)
            let f = pos - floor(pos)
            let playing = !model.waiting && pos >= 0
            let vol = playing ? model.playedLevel(now) : 0
            let hop = playing && !model.holding ? pow(1 - f, 2) : 0
            GeometryReader { g in
                let w = g.size.width, h = g.size.height
                ZStack {
                    MMShell().frame(width: w, height: h * 0.76).position(x: w / 2, y: h * 0.38)
                    // Notes floating up from the band, bigger when it's louder.
                    if playing {
                        ForEach(0..<3, id: \.self) { k in
                            let b = Int(floor(pos)) - k
                            if b >= 0 {
                                let age = (pos - Double(b)) / 3
                                let col = [0xffe070, 0xff9ad0, 0x9ae0ff][b % 3]
                                Text(b % 2 == 0 ? "♪" : "♫")
                                    .font(.system(size: 14 + 18 * vol, weight: .bold))
                                    .foregroundStyle(Color(hex: UInt(col)))
                                    .opacity(max(0, 1 - age))
                                    .position(x: w * (0.14 + 0.17 * Double(b % 4)) + sin(age * 6 + Double(b)) * 8,
                                              y: h * 0.42 - age * h * 0.38)
                            }
                        }
                    }
                    // The band
                    ForEach(Array(players.enumerated()), id: \.offset) { j, p in
                        let bounce = hop * (3 + 22 * vol) * (j % 2 == 0 ? 1 : 0.8)
                        let wobble = now - model.tumbleAt < 0.9 ? sin((now - model.tumbleAt) * 30 + Double(j)) * 14 : 0
                        ZStack(alignment: .top) {
                            RoundedRectangle(cornerRadius: 12).fill(Color(hex: p.tunic))
                                .frame(width: 38, height: 36).offset(y: 34)
                            Text(p.head).font(.system(size: 38))
                            Text(p.inst).font(.system(size: 24)).offset(x: 15, y: 38)
                                .rotationEffect(.degrees(model.holding ? -18 : -hop * 10 * vol))
                        }
                        .frame(height: 76, alignment: .top)
                        .scaleEffect(1 + hop * 0.08 * vol, anchor: .bottom)
                        .rotationEffect(.degrees(wobble))
                        .offset(y: -bounce)
                        .position(x: w * (0.13 + 0.165 * Double(j)), y: h * 0.56)
                    }
                    MMConductor(model: model, now: now, hop: hop)
                        .frame(width: 70, height: 96)
                        .position(x: w * 0.87, y: h * 0.56)
                    // The audience on the lawn
                    MMLawn().frame(width: w + 24, height: h * 0.3).position(x: w / 2, y: h * 0.86)
                    ForEach(0..<crowd.count, id: \.self) { i in
                        MMCritter(face: crowd[i], index: i, mood: model.mood, t: t, hop: hop, vol: vol,
                                  owl: crowd[i] == "🦉", playing: playing)
                            .position(x: w * (0.1 + 0.2 * Double(i)), y: h * 0.86)
                    }
                    if model.ovation > 0 { MMOvation(trigger: model.ovation).position(x: w / 2, y: h * 0.3) }
                    // a great stretch: roses thrown from the lawn onto the bandstand (not under Reduce Motion)
                    if model.roses > 0 && !LudusMotion.reduced {
                        MMRoses().id(model.roses).frame(width: w, height: h).position(x: w / 2, y: h / 2)
                    }
                    // where a well-played stretch bursts: the middle of the band
                    Color.clear.frame(width: 2, height: 2).position(x: w * 0.45, y: h * 0.5)
                        .feelAnchor { model.bandAnchor = $0 }
                }
            }
        }
    }
}

/// The mouse on her box, facing the band, baton raised to the height of your finger.
private struct MMConductor: View {
    @ObservedObject var model: MaestroModel
    let now: Double
    let hop: Double
    var body: some View {
        let tumbling = now - model.tumbleAt < 0.9
        let flick = max(0, 1 - (now - model.flickAt) / 0.18)
        let angle = -20 - 75 * model.height + 18 * flick
        ZStack(alignment: .bottom) {
            RoundedRectangle(cornerRadius: 4)
                .fill(LinearGradient(colors: [Color(hex: 0xa06a38), Color(hex: 0x6a4020)], startPoint: .top, endPoint: .bottom))
                .frame(width: 54, height: 20)
            ZStack(alignment: .bottom) {
                Capsule().fill(LinearGradient(colors: [.white, Color(hex: 0xf3e0b0)], startPoint: .top, endPoint: .bottom))
                    .frame(width: 3.5, height: 40)
                    .overlay(alignment: .bottom) { Capsule().fill(Color(hex: 0x8a5a30)).frame(width: 6, height: 10) }
                    .overlay(alignment: .top) {
                        Circle().fill(Color(hex: 0xfff2a0)).frame(width: 7, height: 7)
                            .shadow(color: Color(hex: 0xffe070), radius: 4 + 6 * model.height)
                            .offset(y: -3)
                    }
            }
            .frame(height: 40)
            .rotationEffect(.degrees(angle), anchor: .bottom)
            .offset(x: -16, y: -48)
            StageMouse(mood: tumbling ? .scared : (model.mood == .dance ? .glee : .calm), facingLeft: true)
                .frame(width: 60, height: 50)
                .rotationEffect(.degrees(tumbling ? -40 * sin(min(1, (now - model.tumbleAt) / 0.9) * .pi) : 0))
                .offset(y: -18 - hop * 3)
        }
    }
}

/// One member of the audience and their reaction to how the band is playing.
private struct MMCritter: View {
    let face: String
    let index: Int
    let mood: MMMood
    let t: Double
    let hop: Double
    let vol: Double
    let owl: Bool
    let playing: Bool

    var body: some View {
        let ph = Double(index) * 1.3
        var dx = 0.0, dy = 0.0, rot = 0.0, scale = 1.0
        var bubble: String?
        switch mood {
        case .dance:
            dy = -hop * 12 * (index % 2 == 0 ? 1 : 0.7); rot = sin(t * 4 + ph) * 10
            bubble = index % 2 == 0 ? "♪" : nil
        case .tooLoud: dx = sin(t * 38 + ph) * 2.5; scale = 0.88; bubble = "🙉"
        case .tooSoft: scale = 1.08; rot = -8; bubble = "👂"
        case .tooFast: rot = sin(t * 9 + ph) * 24; bubble = "😵‍💫"
        case .tooSlow: rot = 14; dy = 4; bubble = "💤"
        case .hush: bubble = index == 2 ? "😮" : nil
        case .idle: rot = playing ? sin(t * 1.6 + ph) * 4 : 0
        }
        // The owl sleeps through soft music and is wide awake when it's loud.
        if owl && playing && mood != .tooLoud && mood != .tooFast && mood != .tooSlow {
            bubble = vol < 0.36 ? "💤" : (vol > 0.75 ? "‼️" : bubble)
        }
        return ZStack {
            Text(face).font(.system(size: 34))
                .scaleEffect(scale)
                .rotationEffect(.degrees(rot))
                .offset(x: dx, y: dy)
            if let bubble {
                Text(bubble).font(.system(size: bubble == "♪" ? 18 : 20, weight: .bold))
                    .foregroundStyle(Color(hex: 0xffe9a0))
                    .padding(3)
                    .background(Circle().fill(Color.black.opacity(bubble == "♪" ? 0 : 0.35)))
                    .offset(x: 14, y: -30 + (bubble == "💤" ? -sin(t * 2 + ph) * 4 : 0))
                    .transition(.scale.combined(with: .opacity))
            }
        }
        .frame(width: 60, height: 70)
        .animation(.spring(response: 0.25, dampingFraction: 0.6), value: mood)
    }
}

/// The band shell: a cream half-dome with ribbed arches over a wooden stage, footlights glowing.
private struct MMShell: View {
    var body: some View {
        Canvas { c, s in
            let w = s.width, h = s.height
            var dome = Path()
            dome.move(to: CGPoint(x: w * 0.03, y: h * 0.86))
            dome.addLine(to: CGPoint(x: w * 0.03, y: h * 0.45))
            dome.addQuadCurve(to: CGPoint(x: w * 0.97, y: h * 0.45), control: CGPoint(x: w * 0.5, y: -h * 0.35))
            dome.addLine(to: CGPoint(x: w * 0.97, y: h * 0.86))
            dome.closeSubpath()
            c.fill(dome, with: .radialGradient(Gradient(colors: [Color(hex: 0xfff2d6), Color(hex: 0xd8b888), Color(hex: 0x7a5a40)]),
                                               center: CGPoint(x: w * 0.5, y: h * 0.75), startRadius: 10, endRadius: w * 0.6))
            for k in 1..<4 {
                let f = Double(k) * 0.11
                var rib = Path()
                rib.move(to: CGPoint(x: w * (0.03 + f), y: h * 0.86))
                rib.addLine(to: CGPoint(x: w * (0.03 + f), y: h * (0.45 + f * 0.5)))
                rib.addQuadCurve(to: CGPoint(x: w * (0.97 - f), y: h * (0.45 + f * 0.5)), control: CGPoint(x: w * 0.5, y: h * (-0.35 + f * 2.2)))
                rib.addLine(to: CGPoint(x: w * (0.97 - f), y: h * 0.86))
                c.stroke(rib, with: .color(Color(hex: 0xb08a5a).opacity(0.6)), lineWidth: 2)
            }
            c.stroke(dome, with: .color(Color(hex: 0xf5e0b0)), lineWidth: 5)
            c.fill(Path(roundedRect: CGRect(x: 0, y: h * 0.84, width: w, height: h * 0.16), cornerRadius: 6),
                   with: .linearGradient(Gradient(colors: [Color(hex: 0x9a6a3a), Color(hex: 0x5a3418)]), startPoint: CGPoint(x: 0, y: h * 0.84), endPoint: CGPoint(x: 0, y: h)))
            for i in 0..<7 {
                let x = w * (0.08 + Double(i) * 0.14)
                c.fill(Path(ellipseIn: CGRect(x: x - 16, y: h * 0.84 - 10, width: 32, height: 20)),
                       with: .radialGradient(Gradient(colors: [Color(hex: 0xffe9a0).opacity(0.55), .clear]), center: CGPoint(x: x, y: h * 0.84), startRadius: 1, endRadius: 16))
                c.fill(Path(ellipseIn: CGRect(x: x - 3, y: h * 0.84 - 2, width: 6, height: 4)), with: .color(Color(hex: 0xfff2c0)))
            }
        }
    }
}

/// The dark lawn the audience sits on.
private struct MMLawn: View {
    var body: some View {
        Canvas { c, s in
            var p = Path()
            p.move(to: CGPoint(x: 0, y: s.height * 0.3))
            p.addQuadCurve(to: CGPoint(x: s.width, y: s.height * 0.3), control: CGPoint(x: s.width / 2, y: -s.height * 0.05))
            p.addLine(to: CGPoint(x: s.width, y: s.height)); p.addLine(to: CGPoint(x: 0, y: s.height)); p.closeSubpath()
            c.fill(p, with: .linearGradient(Gradient(colors: [Color(hex: 0x2a5a3a), Color(hex: 0x10261a)]),
                                            startPoint: CGPoint(x: 0, y: 0), endPoint: CGPoint(x: 0, y: s.height)))
        }
    }
}

/// Night garden: a deep sky with stars and the moon, a string of coloured lanterns, dark hedges.
private struct MMGarden: View {
    var body: some View {
        ZStack {
            LinearGradient(colors: [Color(hex: 0x0e1238), Color(hex: 0x2a2060), Color(hex: 0x3a2a50)], startPoint: .top, endPoint: .bottom)
            Canvas { c, s in
                var seed: UInt64 = 7
                func rnd() -> Double { seed = seed &* 6364136223846793005 &+ 1442695040888963407; return Double(seed >> 33) / Double(1 << 31) }
                for _ in 0..<70 {
                    let x = rnd() * s.width, y = rnd() * s.height * 0.5, r = 0.6 + rnd() * 1.4
                    c.fill(Path(ellipseIn: CGRect(x: x, y: y, width: r, height: r)), with: .color(.white.opacity(0.35 + rnd() * 0.5)))
                }
                let mx = s.width * 0.82, my = s.height * 0.09
                c.fill(Path(ellipseIn: CGRect(x: mx - 60, y: my - 60, width: 120, height: 120)),
                       with: .radialGradient(Gradient(colors: [Color(hex: 0xfff4c8).opacity(0.35), .clear]), center: CGPoint(x: mx, y: my), startRadius: 10, endRadius: 60))
                c.fill(Path(ellipseIn: CGRect(x: mx - 20, y: my - 20, width: 40, height: 40)), with: .color(Color(hex: 0xfff4d0)))
                c.fill(Path(ellipseIn: CGRect(x: mx - 10, y: my - 26, width: 40, height: 40)), with: .color(Color(hex: 0x141846)))
                let y0 = s.height * 0.09
                var wire = Path()
                wire.move(to: CGPoint(x: -10, y: y0))
                wire.addQuadCurve(to: CGPoint(x: s.width + 10, y: y0), control: CGPoint(x: s.width / 2, y: y0 + 60))
                c.stroke(wire, with: .color(.black.opacity(0.5)), lineWidth: 1.5)
                let hues: [UInt] = [0xffb040, 0xff6a5a, 0xffe070, 0x7ad0ff, 0xff8ad0]
                for i in 0..<9 {
                    let tt = (Double(i) + 0.5) / 9
                    let x = -10 + (s.width + 20) * tt
                    let y = y0 + 60 * 2 * tt * (1 - tt) + 4
                    let col = Color(hex: hues[i % hues.count])
                    c.fill(Path(ellipseIn: CGRect(x: x - 18, y: y - 12, width: 36, height: 36)),
                           with: .radialGradient(Gradient(colors: [col.opacity(0.6), .clear]), center: CGPoint(x: x, y: y + 6), startRadius: 1, endRadius: 18))
                    c.fill(Path(roundedRect: CGRect(x: x - 6, y: y - 2, width: 12, height: 16), cornerRadius: 5), with: .color(col))
                }
                var hedge = Path()
                hedge.move(to: CGPoint(x: 0, y: s.height * 0.5))
                var x = 0.0
                while x < s.width { hedge.addQuadCurve(to: CGPoint(x: x + 40, y: s.height * 0.5), control: CGPoint(x: x + 20, y: s.height * 0.46)); x += 40 }
                hedge.addLine(to: CGPoint(x: s.width, y: s.height)); hedge.addLine(to: CGPoint(x: 0, y: s.height)); hedge.closeSubpath()
                c.fill(hedge, with: .linearGradient(Gradient(colors: [Color(hex: 0x1a3a2a), Color(hex: 0x0a1810)]),
                                                    startPoint: CGPoint(x: 0, y: s.height * 0.5), endPoint: CGPoint(x: 0, y: s.height)))
            }
        }
    }
}

/// Roses and applause that rise from the stage on every stretch played right.
/// Three roses arc up from the audience and land on the bandstand with a soft thump. One-shot.
private struct MMRoses: View {
    @State private var up = false
    @State private var down = false
    @State private var fade = false
    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            ZStack {
                ForEach(0..<3, id: \.self) { i in
                    let x0 = w * [0.15, 0.5, 0.85][i], x1 = w * [0.3, 0.48, 0.66][i]
                    Text("🌹").font(.system(size: 30))
                        .rotationEffect(.degrees(up ? (down ? 100 : 40) * (i == 1 ? -1 : 1) : -30))
                        .position(x: up ? x1 : x0, y: down ? h * 0.66 : (up ? h * 0.3 : h * 0.95))
                        .opacity(fade ? 0 : 1)
                }
            }
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
        .onAppear {
            withAnimation(.easeOut(duration: 0.35)) { up = true }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.35) {
                withAnimation(.easeIn(duration: 0.25)) { down = true }
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.25) { Sfx.play(.thud, volume: 0.25) }
            }
            DispatchQueue.main.asyncAfter(deadline: .now() + 1.8) { withAnimation(.easeIn(duration: 0.4)) { fade = true } }
        }
    }
}

private struct MMOvation: View {
    let trigger: Int
    @State private var up = false
    var body: some View {
        HStack(spacing: 18) { ForEach(0..<4, id: \.self) { i in Text(["👏", "🌹", "👏", "⭐️"][(i + trigger) % 4]).font(.system(size: 26)) } }
            .offset(y: LudusMotion.reduced ? 0 : (up ? -40 : 20)).opacity(up ? 0 : 1)   // Reduce Motion: fades in place
            .onChange(of: trigger) { _ in
                up = false
                withAnimation(.easeOut(duration: 1.1)) { up = true }
            }
            .onAppear { withAnimation(.easeOut(duration: 1.1)) { up = true } }
            .allowsHitTesting(false)
    }
}

// MARK: The score — a staff that scrolls at the band's own speed

private struct MMScore: View {
    @ObservedObject var model: MaestroModel
    let frame: Date
    private let ppb: CGFloat = 46                      // points per beat
    private let ink = Color(hex: 0x2a1a10)

    var body: some View {
        // The staff and the clef / "now" line never move: drawn once (Equatable layers). What
        // scrolls — the stretch washes under the staff, the notes and markings over it — is drawn
        // once per BEAT, one beat wider than the score, and slid left by the beat's fraction each
        // frame: a moving layer, not a redraw.
        let pos = model.position(ludusMediaTime())
        let base = floor(pos)
        let shift = -CGFloat(pos - base) * ppb
        GeometryReader { g in
            ZStack(alignment: .topLeading) {
                MMScoreStrip(model: model, base: Int(base), washes: true, sections: model.sections, size: g.size).equatable()
                    .offset(x: shift)
                MMScoreStill(top: false).equatable().frame(width: g.size.width, height: g.size.height)   // the score's width, not the wider strip's
                MMScoreStrip(model: model, base: Int(base), washes: false, sections: model.sections, size: g.size).equatable()
                    .offset(x: shift)
                MMScoreStill(top: true).equatable().frame(width: g.size.width, height: g.size.height)
            }
        }
        .background(RoundedRectangle(cornerRadius: 14)
            .fill(LinearGradient(colors: [Color(hex: 0xf8ecd0), Color(hex: 0xe8d4a8)], startPoint: .top, endPoint: .bottom)))
        .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(hex: Lu.gold), lineWidth: 2.5))
        .clipShape(RoundedRectangle(cornerRadius: 14))
    }

    /// Draws the scrolling score as it stands at `pos`, for a score `w` wide.
    func draw(_ c: GraphicsContext, _ s: CGSize, pos: Double, washes: Bool, w: CGFloat) {
        let h = s.height
        let nowX = w * 0.27
        let gap: CGFloat = 8
        let mid = h * 0.5
        let bottom = mid + gap * 2                        // E4 line
        func x(_ beat: Double) -> CGFloat { nowX + CGFloat(beat - pos) * ppb }
        func y(_ step: Int) -> CGFloat { bottom - CGFloat(step - 2) * gap / 2 }
        let first = Int(floor(pos - Double(nowX / ppb))) - 1
        let last = Int(ceil(pos + Double((w - nowX) / ppb))) + 1

        // Stretch washes: green when played right, red when missed; a faint wash for the stretch now.
        if washes {
        for sec in model.sections where sec.end >= first && sec.start <= last {
            let r = CGRect(x: x(Double(sec.start)), y: 0, width: CGFloat(sec.beats) * ppb, height: h)
            switch sec.result {
            case .great?, .good?:
                c.fill(Path(r), with: .color(Color(hex: Lu.mint).opacity(0.2)))
                mark(c, .right, at: CGPoint(x: r.maxX - 12, y: 11))
            case .missed?:
                c.fill(Path(r), with: .color(Color(hex: Lu.coral).opacity(0.2)))
                mark(c, .wrong, at: CGPoint(x: r.maxX - 12, y: 11))
            case nil: if Double(sec.start) <= pos && pos < Double(sec.end) && !sec.marks.isEmpty {
                c.fill(Path(r), with: .color(Color(hex: Lu.gold).opacity(0.12)))
            }
            }
        }
        return
        }
        // (The staff lines sit between the washes and the notes: MMScoreStill.)
        // Bar lines every 4 beats
        if first <= last {
            for b in first...last where b >= 0 && b % 4 == 0 {
                var p = Path(); p.move(to: CGPoint(x: x(Double(b)) - 6, y: bottom - gap * 4)); p.addLine(to: CGPoint(x: x(Double(b)) - 6, y: bottom))
                c.stroke(p, with: .color(ink.opacity(0.75)), lineWidth: 1.2)
            }
            // The tune's notes
            for b in max(0, first)...max(0, last) {
                let (tune, tb) = model.tune(at: b)
                for n in tune.notes where n.at >= Double(tb) - 0.001 && n.at < Double(tb + 1) - 0.001 {
                    drawNote(c, n, x: x(Double(b) + n.at - Double(tb)) + 8, y: y(mmStep(n.midi)), step: mmStep(n.midi), gap: gap, bottom: bottom)
                }
            }
        }
        // Markings
        for sec in model.sections where sec.end >= first && sec.start <= last {
            drawMarks(c, sec, x0: x(Double(sec.start)), x1: x(Double(sec.end)), top: bottom - gap * 4, bottom: bottom, h: h)
            if let r = sec.result {
                let badge = r == .great ? "⭐️" : (r == .good ? "✓" : "✗")
                c.draw(Text(badge).font(.system(size: r == .great ? 15 : 18, weight: .black))
                    .foregroundColor(Color(hex: r == .missed ? 0xb03a2a : 0x2f7a3a)),
                       at: CGPoint(x: x(Double(sec.end)) - 14, y: 12))
            }
        }
    }

    /// The still parts of the score: the five staff lines (under the notes), or the clef over its
    /// parchment fade and the gold "now" line (over everything).
    static func drawStill(_ c: GraphicsContext, _ s: CGSize, top: Bool) {
        let w = s.width, h = s.height
        let nowX = w * 0.27
        let gap: CGFloat = 8
        let bottom = h * 0.5 + gap * 2                    // E4 line
        let ink = Color(hex: 0x2a1a10)
        guard top else {
            for i in 0..<5 {
                var p = Path(); let ly = bottom - CGFloat(i) * gap
                p.move(to: CGPoint(x: 0, y: ly)); p.addLine(to: CGPoint(x: w, y: ly))
                c.stroke(p, with: .color(ink.opacity(0.75)), lineWidth: 1.1)
            }
            return
        }
        // The clef, over a parchment fade on the left
        c.fill(Path(CGRect(x: 0, y: 0, width: 46, height: h)), with: .linearGradient(
            Gradient(colors: [Color(hex: 0xf3e4c0), Color(hex: 0xf3e4c0).opacity(0)]), startPoint: CGPoint(x: 26, y: 0), endPoint: CGPoint(x: 52, y: 0)))
        c.draw(Text("𝄞").font(.system(size: gap * 6.4)).foregroundColor(ink), at: CGPoint(x: 16, y: bottom - gap * 1.55))
        // The "now" line — where the band is playing
        var nl = Path(); nl.move(to: CGPoint(x: nowX, y: 4)); nl.addLine(to: CGPoint(x: nowX, y: h - 4))
        c.stroke(nl, with: .color(Color(hex: 0xd09a20)), lineWidth: 3)
        var tri = Path()
        tri.move(to: CGPoint(x: nowX - 7, y: 0)); tri.addLine(to: CGPoint(x: nowX + 7, y: 0)); tri.addLine(to: CGPoint(x: nowX, y: 9)); tri.closeSubpath()
        c.fill(tri, with: .color(Color(hex: 0xd09a20)))
        var tri2 = Path()
        tri2.move(to: CGPoint(x: nowX - 7, y: h)); tri2.addLine(to: CGPoint(x: nowX + 7, y: h)); tri2.addLine(to: CGPoint(x: nowX, y: h - 9)); tri2.closeSubpath()
        c.fill(tri2, with: .color(Color(hex: 0xd09a20)))
    }

    private func drawNote(_ c: GraphicsContext, _ n: MMNote, x: CGFloat, y: CGFloat, step: Int, gap: CGFloat, bottom: CGFloat) {
        let col = ink.opacity(0.85)
        // Ledger lines (A5 and up / C4 and down)
        if step >= 12 { var l = 12; while l <= step { var p = Path(); let ly = bottom - CGFloat(l - 2) * gap / 2
            p.move(to: CGPoint(x: x - gap, y: ly)); p.addLine(to: CGPoint(x: x + gap, y: ly)); c.stroke(p, with: .color(col), lineWidth: 1.1); l += 2 } }
        if step <= 0 { var l = 0; while l >= step { var p = Path(); let ly = bottom - CGFloat(l - 2) * gap / 2
            p.move(to: CGPoint(x: x - gap, y: ly)); p.addLine(to: CGPoint(x: x + gap, y: ly)); c.stroke(p, with: .color(col), lineWidth: 1.1); l -= 2 } }
        var head = Path(ellipseIn: CGRect(x: -gap * 0.62, y: -gap * 0.44, width: gap * 1.24, height: gap * 0.88))
        head = head.applying(CGAffineTransform(rotationAngle: -0.35)).applying(CGAffineTransform(translationX: x, y: y))
        if n.len >= 2 { c.stroke(head, with: .color(col), lineWidth: 1.6) } else { c.fill(head, with: .color(col)) }
        let up = step < 6
        let sx = up ? x + gap * 0.56 : x - gap * 0.56
        let ey = up ? y - gap * 3.2 : y + gap * 3.2
        var stem = Path(); stem.move(to: CGPoint(x: sx, y: y)); stem.addLine(to: CGPoint(x: sx, y: ey))
        c.stroke(stem, with: .color(col), lineWidth: 1.2)
        if n.len == 0.5 {                                  // an eighth: one flag
            var fl = Path(); fl.move(to: CGPoint(x: sx, y: ey))
            fl.addQuadCurve(to: CGPoint(x: sx + gap * 0.9, y: ey + (up ? gap * 2 : -gap * 2)), control: CGPoint(x: sx + gap * 1.1, y: ey + (up ? gap * 0.7 : -gap * 0.7)))
            c.stroke(fl, with: .color(col), lineWidth: 1.4)
        }
        if n.len == 1.5 {                                  // dotted
            c.fill(Path(ellipseIn: CGRect(x: x + gap * 0.95, y: y - (step % 2 == 0 ? gap * 0.7 : gap * 0.2), width: 3, height: 3)), with: .color(col))
        }
    }

    /// Not by colour alone: a stretch played right wears ✓ in its corner, a missed one ✗.
    private func mark(_ c: GraphicsContext, _ v: AnswerVerdict, at p: CGPoint) {
        let disc = Path(ellipseIn: CGRect(x: p.x - 9, y: p.y - 9, width: 18, height: 18))
        c.fill(disc, with: .color(Color(hex: v.fill)))
        c.stroke(disc, with: .color(.white), lineWidth: 1.5)
        c.draw(Text(Image(systemName: v.symbol)).font(.system(size: 10, weight: .black)).foregroundColor(.white), at: p)
    }

    private func drawMarks(_ c: GraphicsContext, _ s: MMSection, x0: CGFloat, x1: CGFloat, top: CGFloat, bottom: CGFloat, h: CGFloat) {
        let markInk = Color(hex: 0x3a1c0c)
        let glossInk = Color(hex: 0x8a5a30)
        for m in s.marks {
            let help = s.help
            if m.isTempo {
                let ty = top - 18
                if m.isPicture {
                    c.draw(Text(m.label).font(.system(size: 26)), at: CGPoint(x: x0 + 14, y: ty + 2), anchor: .leading)
                } else {
                    let t = Text(m.label).font(.system(size: 17, weight: .bold, design: .serif).italic()).foregroundColor(markInk)
                    c.draw(t, at: CGPoint(x: x0 + 4, y: ty), anchor: .leading)
                    let gx = x0 + (m.isChange ? 50 : 74)
                    if help {
                        c.draw(Text(m.gloss).font(.system(size: 13, weight: .semibold)).foregroundColor(glossInk),
                               at: CGPoint(x: gx, y: ty), anchor: .leading)
                    }
                    if m.isChange {                         // rit. / accel. - - - - over the stretch
                        let dx = help ? gx + CGFloat(m.gloss.count) * 7.3 + 6 : gx
                        var p = Path(); p.move(to: CGPoint(x: dx, y: ty)); p.addLine(to: CGPoint(x: x1 - 8, y: ty))
                        c.stroke(p, with: .color(markInk.opacity(0.7)), style: StrokeStyle(lineWidth: 1.4, dash: [5, 5]))
                    }
                }
            } else if m == .fermata {
                let fx = x1 - ppb + 8, fy = top - 12
                var arc = Path()
                arc.addArc(center: CGPoint(x: fx, y: fy + 6), radius: 10, startAngle: .degrees(180), endAngle: .degrees(0), clockwise: false)
                c.stroke(arc, with: .color(markInk), lineWidth: 2.6)
                c.fill(Path(ellipseIn: CGRect(x: fx - 2.5, y: fy + 1, width: 5, height: 5)), with: .color(markInk))
                if help { c.draw(Text("hold").font(.system(size: 13, weight: .semibold)).foregroundColor(glossInk), at: CGPoint(x: fx + 14, y: fy - 2), anchor: .leading) }
            } else {
                let dy = bottom + 20
                switch m {
                case .lion: c.draw(Text("🦁").font(.system(size: 30)), at: CGPoint(x: x0 + 18, y: dy + 2))
                case .mouse: c.draw(Text("🐭").font(.system(size: 17)), at: CGPoint(x: x0 + 14, y: dy))
                case .grow, .shrink, .cresc, .dim:
                    let up = m == .grow || m == .cresc
                    let a = x0 + (m.isPicture ? 26 : 8), b = x1 - (m.isPicture ? 26 : 12)
                    var p = Path()
                    let open = up ? b : a, tip = up ? a : b
                    p.move(to: CGPoint(x: open, y: dy - 8)); p.addLine(to: CGPoint(x: tip, y: dy)); p.addLine(to: CGPoint(x: open, y: dy + 8))
                    c.stroke(p, with: .color(markInk), style: StrokeStyle(lineWidth: 2, lineCap: .round, lineJoin: .round))
                    if m.isPicture {
                        c.draw(Text("🐭").font(.system(size: 14)), at: CGPoint(x: up ? x0 + 12 : x1 - 12, y: dy))
                        c.draw(Text("🦁").font(.system(size: 22)), at: CGPoint(x: up ? x1 - 13 : x0 + 13, y: dy))
                    } else {
                        c.draw(Text(m.label).font(.system(size: 13, weight: .semibold, design: .serif).italic()).foregroundColor(markInk),
                               at: CGPoint(x: x0 + 8, y: dy + 16), anchor: .leading)
                        if help { c.draw(Text(m.gloss).font(.system(size: 13, weight: .semibold)).foregroundColor(glossInk), at: CGPoint(x: x0 + 50, y: dy + 16), anchor: .leading) }
                    }
                default:
                    c.draw(Text(m.label).font(.system(size: 25, weight: .heavy, design: .serif).italic()).foregroundColor(markInk),
                           at: CGPoint(x: x0 + 6, y: dy), anchor: .leading)
                    if help {
                        c.draw(Text(m.gloss).font(.system(size: 13, weight: .semibold)).foregroundColor(glossInk),
                               at: CGPoint(x: x0 + 8 + CGFloat(m.label.count) * 14, y: dy + 2), anchor: .leading)
                    }
                }
            }
        }
    }
}

/// Diatonic staff step of a natural note (C4 = 0, D4 = 1 … C5 = 7).
private func mmStep(_ midi: Int) -> Int {
    let letter = [0: 0, 2: 1, 4: 2, 5: 3, 7: 4, 9: 5, 11: 6][pitchClass(midi)] ?? 0
    return (midi / 12 - 5) * 7 + letter
}

// MARK: Message line — the lesson after a miss, the start cue, or how it's going right now

private struct MMMessage: View {
    @ObservedObject var model: MaestroModel
    var body: some View {
        ZStack {
            if let l = model.lesson {
                chip(l, fg: 0xffe6a0, bg: 0.6)
            } else if model.waiting && model.phase == .playing {
                chip("👆 Tap the podium to start the band!", fg: Lu.ink, bg: 0.45)
            } else if model.holding {
                chip("✋ Hold it… hold it…", fg: Lu.ink, bg: 0.45)
            } else if let t = moodText {
                chip(t, fg: Lu.ink, bg: 0.45)
            } else if !model.nowMarks.isEmpty {
                nowPlaying
            } else {
                SoundHint()
            }
        }
        .animation(LudusMotion.anim(.spring(response: 0.3, dampingFraction: 0.65)), value: model.lesson)
        .animation(.easeOut(duration: 0.2), value: model.mood)
        .animation(LudusMotion.anim(.spring(response: 0.3, dampingFraction: 0.7)), value: model.nowMarks)
    }

    /// The marking the band is playing now, big, for pre-readers (and its meaning while it's new).
    private var nowPlaying: some View {
        HStack(spacing: 16) {
            ForEach(model.nowMarks, id: \.self) { m in
                HStack(spacing: 8) {
                    markIcon(m)
                    if m.isPicture || model.nowHelp {
                        Text(m.isPicture ? m.gloss.uppercased() : m.gloss).font(luFont(m.isPicture ? 17 : 13, .heavy))
                            .foregroundStyle(Color(hex: Lu.ink)).lineLimit(1).minimumScaleFactor(0.7)
                    }
                }
            }
        }
        .padding(.horizontal, 18).padding(.vertical, 4)
        .background(Capsule().fill(Color.black.opacity(0.4)))
        .motionSafeTransition(.scale(scale: 0.8).combined(with: .opacity))
    }

    @ViewBuilder private func markIcon(_ m: MMMark) -> some View {
        switch m {
        case .grow: Text("🐭 ➜ 🦁").font(.system(size: 28))
        case .shrink: Text("🦁 ➜ 🐭").font(.system(size: 28))
        case .fermata: Text("✋").font(.system(size: 28))
        default:
            if m.isPicture { Text(m.label).font(.system(size: m == .mouse ? 26 : 34)) }
            else { Text(m.label).font(.system(size: 26, weight: .heavy, design: .serif).italic()).foregroundStyle(Color(hex: 0xffe6a0)) }
        }
    }

    private var moodText: String? {
        switch model.mood {
        case .tooLoud: return "🙉 Too loud!"
        case .tooSoft: return "👂 Too soft!"
        case .tooFast: return "😵‍💫 Too fast!"
        case .tooSlow: return "😴 Too slow!"
        default: return nil
        }
    }

    private func chip(_ s: String, fg: UInt, bg: Double) -> some View {
        Text(s).font(luFont(16, .heavy)).foregroundStyle(Color(hex: fg))
            .multilineTextAlignment(.center).minimumScaleFactor(0.7).lineLimit(2)
            .padding(.horizontal, 14).padding(.vertical, 5)
            .background(Capsule().fill(Color.black.opacity(bg)))
            .motionSafeTransition(.scale(scale: 0.8).combined(with: .opacity))
    }
}

// MARK: Speed bar — 🐢 slow … fast 🐇, with the band's tempo pulsing on every beat

private func mmTempoX(_ bpm: Double) -> Double { max(0, min(1, log(bpm / 40) / log(230 / 40))) }

private struct MMTempoBar: View {
    @ObservedObject var model: MaestroModel
    let frame: Date
    var body: some View {
        ZStack {
            // The coloured track and the 🐢 / 🐇 never move: one still layer.
            MMTempoTrack().equatable()
            let now = ludusMediaTime()
            let pos = model.position(now)
            let f = pos - floor(pos)
            let glow = model.glow(at: Int(floor(pos)))
            Canvas { c, s in
                let x0: CGFloat = 40, x1 = s.width - 40, cy = s.height / 2
                func X(_ bpm: Double) -> CGFloat { x0 + (x1 - x0) * CGFloat(mmTempoX(bpm)) }
                if let z = glow.tempo?.0 {
                    let a = X(z.lowerBound), b = X(z.upperBound)
                    let r = Path(roundedRect: CGRect(x: a, y: cy - 15, width: max(8, b - a), height: 30), cornerRadius: 10)
                    c.fill(r, with: .color(Color(hex: Lu.mint).opacity(0.35 + 0.15 * (1 - f))))
                    c.stroke(r, with: .color(Color(hex: 0xc8ffc8)), style: StrokeStyle(lineWidth: 2, dash: [5, 3]))
                }
                if let faster = glow.change {
                    let arrow = Text(faster ? "faster ▶︎▶︎" : "◀︎◀︎ slower").font(.system(size: 13, weight: .heavy)).foregroundColor(Color(hex: 0xc8ffc8))
                    c.draw(arrow, at: CGPoint(x: X(model.bpm) + (faster ? 46 : -46), y: cy - 17))
                }
            }
            // Word ticks (Italian) once they're in play: still, redrawn only when they change.
            MMTempoTicks(scheme: model.d >= 3.2 ? model.schemeTempo : nil, op: model.labelOpacity).equatable()
            Canvas { c, s in
                let x0: CGFloat = 40, x1 = s.width - 40, cy = s.height / 2
                func X(_ bpm: Double) -> CGFloat { x0 + (x1 - x0) * CGFloat(mmTempoX(bpm)) }
                // The band's tempo: a gold puck that thumps on every beat.
                if !model.waiting {
                    let px = X(model.bpm)
                    let k = model.holding ? 0 : pow(1 - f, 3)
                    let r: CGFloat = 11 + 6 * k
                    c.fill(Path(ellipseIn: CGRect(x: px - r - 3, y: cy - r - 3, width: 2 * r + 6, height: 2 * r + 6)), with: .color(Color(hex: 0xffe070).opacity(0.35 * k)))
                    c.fill(Path(ellipseIn: CGRect(x: px - r, y: cy - r, width: 2 * r, height: 2 * r)), with: .color(Color(hex: Lu.gold)))
                    c.stroke(Path(ellipseIn: CGRect(x: px - r, y: cy - r, width: 2 * r, height: 2 * r)), with: .color(Color(hex: 0x6a4010)), lineWidth: 2)
                    c.draw(Text("♩").font(.system(size: 15, weight: .black)).foregroundColor(Color(hex: 0x3a2008)), at: CGPoint(x: px, y: cy))
                }
            }
        }
        .background(Capsule().fill(Color.black.opacity(0.3)))
    }
}

/// The speed bar's still track: the slow-to-fast colours, the tortoise and the hare.
private struct MMTempoTrack: View, Equatable {
    var body: some View {
        Canvas { c, s in
            let x0: CGFloat = 40, x1 = s.width - 40, cy = s.height / 2
            let track = Path(roundedRect: CGRect(x: x0, y: cy - 7, width: x1 - x0, height: 14), cornerRadius: 7)
            c.fill(track, with: .linearGradient(Gradient(colors: [Color(hex: 0x4fa6cf), Color(hex: 0x63b96b), Color(hex: 0xe8973a), Color(hex: 0xe0684f)]),
                                                startPoint: CGPoint(x: x0, y: 0), endPoint: CGPoint(x: x1, y: 0)))
            c.stroke(track, with: .color(.black.opacity(0.35)), lineWidth: 1)
            c.draw(Text("🐢").font(.system(size: 24)), at: CGPoint(x: 18, y: cy))
            c.draw(Text("🐇").font(.system(size: 24)), at: CGPoint(x: s.width - 18, y: cy))
        }
    }
}

/// The scrolling score at a whole beat, one beat wider than the score (it's slid left by the
/// beat's fraction). Redrawn only when the beat turns or a stretch changes.
private struct MMScoreStrip: View, Equatable {
    let model: MaestroModel
    let base: Int
    let washes: Bool
    let sections: [MMSection]
    let size: CGSize
    static func == (a: Self, b: Self) -> Bool {
        a.base == b.base && a.washes == b.washes && a.size == b.size && a.sections == b.sections && a.model === b.model
    }
    var body: some View {
        Canvas { c, s in
            MMScore(model: model, frame: .distantPast).draw(c, s, pos: Double(base), washes: washes, w: size.width)
        }
        .frame(width: size.width + 46, height: size.height)
    }
}

/// The speed bar's Italian words (Adagio to Presto), once they're in play.
private struct MMTempoTicks: View, Equatable {
    let scheme: MMTempoScheme?
    let op: Double
    var body: some View {
        Canvas { c, s in
            guard let scheme, op > 0 else { return }
            let x0: CGFloat = 40, x1 = s.width - 40, cy = s.height / 2
            func X(_ bpm: Double) -> CGFloat { x0 + (x1 - x0) * CGFloat(mmTempoX(bpm)) }
            var ticks: [(String, Double)] = [("Adagio", 62), ("Allegro", 136)]
            if scheme != .coarse { ticks.append(("Andante", 96)) }
            if scheme == .fine { ticks.append(("Presto", 190)) }
            for (wd, b) in ticks {
                c.draw(Text(wd).font(.system(size: 12, weight: .bold, design: .serif).italic()).foregroundColor(Color(hex: Lu.ink).opacity(0.85 * op)),
                       at: CGPoint(x: X(b), y: cy + 17))
            }
        }
    }
}

/// The score's still layers (Equatable: never redrawn by the frame clock).
private struct MMScoreStill: View, Equatable {
    let top: Bool
    var body: some View { Canvas { c, s in MMScore.drawStill(c, s, top: top) } }
}

// MARK: The podium — tap the beat, height = loudness

private struct MMPodium: View {
    @ObservedObject var model: MaestroModel
    let frame: Date
    @State private var down = false
    @State private var ripples: [(id: Int, p: CGPoint, t: Double)] = []
    @State private var rid = 0
    private let inset: CGFloat = 22

    var body: some View {
        GeometryReader { g in
            ZStack {
                // The wooden podium, its wedge and its marks: a still layer (redrawn only when the
                // marks change); each frame draws just the glowing zone, the baton and the ripples.
                MMPodiumWood(scheme: model.d >= 3.2 ? model.schemeDyn : nil, op: model.labelOpacity, inset: inset).equatable()
                let now = ludusMediaTime()
                let pos = model.position(now)
                let glow = model.glow(at: Int(floor(pos)))
                Canvas { c, s in draw(c, s, now: now, glow: glow, t: frame.timeIntervalSinceReferenceDate) }
            }
            .overlay {
                if model.waiting && model.phase == .playing {
                    TapCue()
                }
            }
            .contentShape(Rectangle())
            .gesture(DragGesture(minimumDistance: 0)
                .onChanged { v in
                    let h = level(v.location.y, g.size.height)
                    if !down {
                        down = true
                        model.touchDown(h: h)
                        rid += 1
                        ripples.append((rid, v.location, ludusMediaTime()))
                        if ripples.count > 6 { ripples.removeFirst() }
                    } else {
                        model.setHeight(h)
                    }
                }
                .onEnded { _ in down = false })
            .accessibilityElement(children: .ignore)
            .accessibilityLabel("Podium")
            .accessibilityHint("Tap the beat to set the band's speed. Tap high for loud, low for soft.")
            .accessibilityAddTraits(.allowsDirectInteraction)
        }
    }

    private func level(_ y: CGFloat, _ H: CGFloat) -> Double { Double(1 - (y - inset) / max(1, H - 2 * inset)) }

    private func draw(_ c: GraphicsContext, _ s: CGSize, now: Double, glow: (dyn: (ClosedRange<Double>, MMMark)?, tempo: (ClosedRange<Double>, MMMark)?, swell: Bool?, change: Bool?), t: Double) {
        let w = s.width, H = s.height
        func Y(_ h: Double) -> CGFloat { inset + CGFloat(1 - h) * (H - 2 * inset) }
        // The zone the marking asks for.
        let pulse = 0.5 + 0.5 * sin(t * 5)
        if let gd = glow.dyn {
            let z = gd.0, mk = gd.1
            let r = CGRect(x: 122, y: Y(z.upperBound), width: w - 134, height: Y(z.lowerBound) - Y(z.upperBound))
            let zp = Path(roundedRect: r, cornerRadius: 12)
            c.fill(zp, with: .color(Color(hex: Lu.mint).opacity(0.18 + 0.1 * pulse)))
            c.stroke(zp, with: .color(Color(hex: 0xc8ffc8).opacity(0.9)), style: StrokeStyle(lineWidth: 2, dash: [7, 4]))
            c.draw(Text(mk.label).font(mk.isPicture ? .system(size: 30) : .system(size: 24, weight: .heavy, design: .serif).italic()).foregroundColor(Color(hex: 0xd8ffd8)),
                   at: CGPoint(x: w - 34, y: r.midY))
        }
        if let up = glow.swell {
            let ax = 152.0
            var p = Path(); p.move(to: CGPoint(x: ax, y: Y(up ? 0.15 : 0.85))); p.addLine(to: CGPoint(x: ax, y: Y(up ? 0.85 : 0.15)))
            c.stroke(p, with: .color(Color(hex: 0xc8ffc8).opacity(0.5 + 0.4 * pulse)), style: StrokeStyle(lineWidth: 6, lineCap: .round, dash: [2, 12]))
            c.draw(Text(up ? "⬆️" : "⬇️").font(.system(size: 28)), at: CGPoint(x: ax, y: Y(up ? 0.92 : 0.08)))
        }
        // The baton: a line of light at your height, and the stick swinging from the corner.
        let by = Y(model.height)
        var line = Path(); line.move(to: CGPoint(x: 52, y: by)); line.addLine(to: CGPoint(x: w - 16, y: by))
        c.stroke(line, with: .color(Color(hex: 0xfff2a0).opacity(0.35)), style: StrokeStyle(lineWidth: 2, dash: [3, 6]))
        let tip = CGPoint(x: w * 0.6, y: by)
        let pivot = CGPoint(x: w - 30, y: H - 18)
        var stick = Path(); stick.move(to: pivot); stick.addLine(to: tip)
        c.stroke(stick, with: .color(.white), style: StrokeStyle(lineWidth: 4.5, lineCap: .round))
        var grip = Path(); grip.move(to: pivot)
        grip.addLine(to: CGPoint(x: pivot.x + (tip.x - pivot.x) * 0.12, y: pivot.y + (tip.y - pivot.y) * 0.12))
        c.stroke(grip, with: .color(Color(hex: 0x8a5a30)), style: StrokeStyle(lineWidth: 10, lineCap: .round))
        let flick = max(0, 1 - (now - model.flickAt) / 0.25)
        let gr = 14 + 10 * flick
        c.fill(Path(ellipseIn: CGRect(x: tip.x - gr, y: tip.y - gr, width: 2 * gr, height: 2 * gr)),
               with: .radialGradient(Gradient(colors: [Color(hex: 0xfff2a0).opacity(0.9), .clear]), center: tip, startRadius: 1, endRadius: gr))
        c.draw(Text("✦").font(.system(size: 18, weight: .black)).foregroundColor(Color(hex: 0xfff6c0)), at: tip)
        // Ripples where you tapped
        for r in ripples {
            let age = now - r.t
            guard age < 0.6 else { continue }
            let rr = 14 + age * 110
            c.stroke(Path(ellipseIn: CGRect(x: r.p.x - rr, y: r.p.y - rr, width: 2 * rr, height: 2 * rr)),
                     with: .color(Color(hex: 0xffe9a0).opacity(0.8 * (1 - age / 0.6))), lineWidth: 3)
        }
    }
}

/// The podium's still wood: grain, the gold edge, the loudness wedge with 🦁 / 🐭, and the
/// Italian marks beside it once they're in play.
private struct MMPodiumWood: View, Equatable {
    let scheme: MMDynScheme?
    let op: Double
    let inset: CGFloat
    var body: some View {
        Canvas { c, s in
            let w = s.width, H = s.height
            func Y(_ h: Double) -> CGFloat { inset + CGFloat(1 - h) * (H - 2 * inset) }
        let body = Path(roundedRect: CGRect(origin: .zero, size: s), cornerRadius: 22)
        c.fill(body, with: .linearGradient(Gradient(colors: [Color(hex: 0x7a4a26), Color(hex: 0x4a2a14)]), startPoint: .zero, endPoint: CGPoint(x: 0, y: H)))
        // wood grain
        for i in 0..<9 {
            var p = Path(); let gy = H * (0.06 + Double(i) * 0.11)
            p.move(to: CGPoint(x: 10, y: gy)); p.addCurve(to: CGPoint(x: w - 10, y: gy + 6), control1: CGPoint(x: w * 0.3, y: gy - 8), control2: CGPoint(x: w * 0.7, y: gy + 12))
            c.stroke(p, with: .color(.black.opacity(0.08)), lineWidth: 2)
        }
        c.stroke(body, with: .color(Color(hex: Lu.gold).opacity(0.8)), lineWidth: 2.5)
        // The loudness wedge on the left: thin and quiet at the bottom, big and loud at the top.
        var wedge = Path()
        wedge.move(to: CGPoint(x: 16, y: Y(1))); wedge.addLine(to: CGPoint(x: 48, y: Y(1)))
        wedge.addLine(to: CGPoint(x: 34, y: Y(0))); wedge.addLine(to: CGPoint(x: 30, y: Y(0))); wedge.closeSubpath()
        c.fill(wedge, with: .linearGradient(Gradient(colors: [Color(hex: 0xe0684f), Color(hex: 0xf5c542), Color(hex: 0x4fa6cf)]),
                                            startPoint: CGPoint(x: 0, y: Y(1)), endPoint: CGPoint(x: 0, y: Y(0))))
        c.draw(Text("🦁").font(.system(size: 30)), at: CGPoint(x: 74, y: Y(1) + 10))
        c.draw(Text("🐭").font(.system(size: 18)), at: CGPoint(x: 70, y: Y(0) - 8))
        // Italian marks beside the wedge, once they're in play.
        if let scheme, op > 0 {
            let marks: [(String, Double)]
            switch scheme {
            case .coarse: marks = [("f", 0.8), ("p", 0.2)]
            case .mid: marks = [("f", 0.8), ("mf", 0.5), ("p", 0.2)]
            case .fine: marks = [("ff", 0.9), ("f", 0.7), ("mf", 0.5), ("p", 0.3), ("pp", 0.1)]
            }
            for (m, lv) in marks {
                c.draw(Text(m).font(.system(size: 18, weight: .heavy, design: .serif).italic()).foregroundColor(Color(hex: Lu.ink).opacity(0.9 * op)),
                       at: CGPoint(x: 104, y: Y(lv)))
            }
        }
        }
    }
}

/// "Tap to start": a hand bouncing on the podium.
private struct TapCue: View {
    @State private var bob = false
    var body: some View {
        VStack(spacing: 6) {
            Text("👆").font(.system(size: 64)).offset(y: LudusMotion.reduced ? 0 : (bob ? -10 : 8))
            Text("tap · tap · tap").font(luFont(20, .heavy)).foregroundStyle(Color(hex: Lu.ink))
        }
        .allowsHitTesting(false)
        .onAppear { withAnimation(.easeInOut(duration: 0.45).repeatForever(autoreverses: true)) { bob = true } }
    }
}

// MARK: Self-check

#if DEBUG
/// LUDUS_SELFCHECK: the tunes are what they claim (lengths, openings, all in C), the zones are in
/// the right order for every scheme, the judge passes right playing and fails wrong playing for
/// every marking, and the composer never writes a swell with nowhere to go.
@MainActor private func mmSelfCheck(_ model: ArcadeModel) {
    var fails: [String] = []
    // Tunes
    let names = ["C", "C♯", "D", "D♯", "E", "F", "F♯", "G", "G♯", "A", "A♯", "B"]
    let openings = ["Twinkle, Twinkle, Little Star": "C C G G A A G F F E E D D C",
                    "Ode to Joy": "E E F G G F E D C C D E E D D", "Frère Jacques": "C D E C C D E C E F G E F G"]
    for t in mmTunes {
        let total = t.notes.reduce(0) { $0 + $1.len }
        if abs(total - Double(t.beats)) > 0.001 || t.beats % 4 != 0 { fails.append("\(t.name) length") }
        if t.chords.count * 2 != t.beats { fails.append("\(t.name) chords") }
        if t.notes.contains(where: { [1, 3, 6, 8, 10].contains(pitchClass($0.midi)) }) { fails.append("\(t.name) not in C") }
        let want = openings[t.name] ?? "?"
        let got = t.notes.prefix(want.split(separator: " ").count).map { names[pitchClass($0.midi)] }.joined(separator: " ")
        if got != want { fails.append("\(t.name) opening \(got)") }
        // Every bar is four beats (no note crosses a bar line).
        var at = 0.0
        for n in t.notes { if floor((at + 0.0001) / 4) != floor((at + n.len - 0.0001) / 4) { fails.append("\(t.name) bar at \(at)") }; at += n.len }
        // Chord fits: the melody's first note in each two-beat cell is a chord tone or a step away.
        for (i, ch) in t.chords.enumerated() {
            guard let n = t.notes.first(where: { $0.at >= Double(i * 2) - 0.001 }) else { continue }
            let pcs = Set(mmTriad(ch).map(pitchClass))
            if !pcs.contains(pitchClass(n.midi)) && !pcs.contains(where: { [1, 2, 10, 11].contains((pitchClass(n.midi) - $0 + 12) % 12) }) {
                fails.append("\(t.name) chord \(i)")
            }
        }
    }
    // Zones in order
    for tol in [0.02, 0.05] {
        let fine: [MMMark] = [.pp, .piano, .mf, .forte, .ff]
        let cs = fine.compactMap { mmDynZone($0, .fine, tol: tol) }.map { ($0.lowerBound + $0.upperBound) / 2 }
        if cs != cs.sorted() || Set(cs).count != 5 { fails.append("dyn order fine") }
        let mid: [MMMark] = [.piano, .mf, .forte]
        let cm = mid.compactMap { mmDynZone($0, .mid, tol: tol) }.map { ($0.lowerBound + $0.upperBound) / 2 }
        if cm != cm.sorted() { fails.append("dyn order mid") }
        for s in [MMDynScheme.coarse, .mid, .fine] {
            guard let f = mmDynZone(.forte, s, tol: tol), let p = mmDynZone(.piano, s, tol: tol) else { fails.append("dyn nil"); continue }
            if f.lowerBound <= p.upperBound { fails.append("f/p overlap") }
        }
        let tt: [MMMark] = [.adagio, .andante, .allegro, .presto]
        let tc = tt.compactMap { mmTempoZone($0, .fine, tol: tol * 100) }.map { ($0.lowerBound + min($0.upperBound, 200)) / 2 }
        if tc != tc.sorted() || tc.count != 4 { fails.append("tempo order") }
        for s in [MMTempoScheme.coarse, .mid, .fine] {
            if let a = mmTempoZone(.adagio, s, tol: 6), let b = mmTempoZone(.allegro, s, tol: 6), a.upperBound >= b.lowerBound { fails.append("adagio/allegro") }
        }
        if mmTempoZone(.turtle, .coarse, tol: 6)!.upperBound >= mmTempoZone(.rabbit, .coarse, tol: 6)!.lowerBound { fails.append("turtle/rabbit") }
        if mmDynZone(.mouse, .coarse, tol: 0.05)!.upperBound >= mmDynZone(.lion, .coarse, tol: 0.05)!.lowerBound { fails.append("mouse/lion") }
    }
    // The start (100 bpm, half height) is a free pass for no marking.
    if mmTempoZone(.rabbit, .coarse, tol: 6)!.contains(100) || mmTempoZone(.turtle, .coarse, tol: 6)!.contains(100) { fails.append("start in zone") }
    // Lessons say what the marking means.
    let meaning: [MMMark: String] = [.lion: "loud", .forte: "loud", .ff: "very loud", .mf: "medium loud", .mouse: "soft", .piano: "soft",
                                     .pp: "very soft", .rabbit: "fast", .allegro: "fast", .presto: "very fast", .turtle: "slow",
                                     .adagio: "slow", .andante: "walking", .cresc: "louder", .grow: "louder", .dim: "softer",
                                     .shrink: "softer", .rit: "slowing", .accel: "speeding", .fermata: "hold"]
    for m in MMMark.allCases where !(m.lesson.lowercased().contains(meaning[m]!) && m.gloss.lowercased().contains(meaning[m]!.components(separatedBy: " ").last!)) {
        fails.append("lesson \(m)")
    }
    // The judge
    func run(_ reqs: [MMReq], _ ss: [MMSample], gap: Double? = nil) -> Bool {
        mmJudge(MMSection(id: 0, start: 0, beats: ss.count, marks: reqs.map(\.mark), reqs: reqs, help: false, need: 0.75), samples: ss, holdGap: gap, beatLen: 0.6).pass
    }
    for s in [MMDynScheme.coarse, .mid, .fine] {
        for m in MMMark.allCases {
            guard let z = mmDynZone(m, s, tol: 0.03) else { continue }
            let mid = (z.lowerBound + z.upperBound) / 2, wrong = mid > 0.5 ? 0.05 : 0.95
            let r = MMReq(mark: m, rule: .level(z), grace: 2)
            if !run([r], Array(repeating: MMSample(bpm: 100, h: mid), count: 8)) { fails.append("judge right \(m)") }
            if run([r], Array(repeating: MMSample(bpm: 100, h: wrong), count: 8)) { fails.append("judge wrong \(m)") }
            // late but in time: wrong for the grace beats only → still passes
            if !run([r], [MMSample(bpm: 100, h: wrong), MMSample(bpm: 100, h: wrong)] + Array(repeating: MMSample(bpm: 100, h: mid), count: 6)) { fails.append("grace \(m)") }
        }
    }
    for s in [MMTempoScheme.coarse, .mid, .fine] {
        for m in MMMark.allCases {
            guard let z = mmTempoZone(m, s, tol: 4) else { continue }
            let mid = (z.lowerBound + min(200, z.upperBound)) / 2, wrong = mid > 100 ? 60.0 : 180.0
            let r = MMReq(mark: m, rule: .bpm(z), grace: 2)
            if !run([r], Array(repeating: MMSample(bpm: mid, h: 0.5), count: 8)) { fails.append("judge right \(m)") }
            if run([r], Array(repeating: MMSample(bpm: wrong, h: 0.5), count: 8)) { fails.append("judge wrong \(m)") }
        }
    }
    if let z = mmDynZone(.mf, .mid, tol: 0.05) {
        let swing = [0.95, 0.1, 0.95, 0.1, 0.95, 0.1]
        if mmDiag(swing, z, isBpm: false) != "Keep it steady" { fails.append("diag steady") }
        if mmDiag([0.1, 0.1, 0.1, 0.1, 0.7, 0.7], z, isBpm: false) != "Too soft" { fails.append("diag soft") }
    }
    for m in MMMark.allCases where m.isPicture && m.spokenLesson.isEmpty { fails.append("spoken \(m)") }
    let rise = (0..<8).map { MMSample(bpm: 100, h: 0.1 + 0.1 * Double($0)) }, flat = Array(repeating: MMSample(bpm: 100, h: 0.5), count: 8)
    if !run([MMReq(mark: .cresc, rule: .swell(up: true))], rise) || run([MMReq(mark: .cresc, rule: .swell(up: true))], flat) { fails.append("cresc") }
    if !run([MMReq(mark: .dim, rule: .swell(up: false))], rise.reversed()) || run([MMReq(mark: .dim, rule: .swell(up: false))], rise) { fails.append("dim") }
    let slowing = (0..<8).map { MMSample(bpm: 130 * pow(0.93, Double($0)), h: 0.5) }
    if !run([MMReq(mark: .rit, rule: .tempoChange(faster: false))], slowing) || run([MMReq(mark: .rit, rule: .tempoChange(faster: false))], flat) { fails.append("rit") }
    if !run([MMReq(mark: .accel, rule: .tempoChange(faster: true))], slowing.reversed()) || run([MMReq(mark: .accel, rule: .tempoChange(faster: true))], slowing) { fails.append("accel") }
    let hold = MMReq(mark: .fermata, rule: .hold)
    if !run([hold], flat.prefix(4).map { $0 }, gap: 1.4) || run([hold], flat.prefix(4).map { $0 }, gap: 0.6) { fails.append("fermata") }
    // The composer
    for level in 1...11 {
        model.level = level; model.startLevel = level
        let d = model.d
        var comp = MMComposer()
        var secs = [comp.warmUp(d: d)]
        for _ in 0..<300 { secs += comp.next(model) }
        var expect = 0
        var dynZ: ClosedRange<Double>?, tempoZ: ClosedRange<Double>?
        for s in secs {
            if s.start != expect || s.start % 4 != 0 || ![4, 8].contains(s.beats) { fails.append("shape L\(level)") }
            expect = s.end
            if s.id > 0 && s.reqs.isEmpty { fails.append("no reqs L\(level)") }
            for m in s.marks where m.intro > d + 0.0001 { fails.append("\(m) too early at L\(level)") }
            for m in s.marks {
                switch m {
                case .grow, .cresc: if !(dynZ.map { $0.upperBound <= 0.5 } ?? false) { fails.append("swell up from loud L\(level)") }
                case .shrink, .dim: if !(dynZ.map { $0.lowerBound >= 0.5 } ?? false) { fails.append("swell down from soft L\(level)") }
                case .rit: if !(tempoZ.map { $0.lowerBound >= 78 } ?? false) { fails.append("rit from slow L\(level)") }
                case .accel: if !(tempoZ.map { $0.upperBound <= 113 } ?? false) { fails.append("accel from fast L\(level)") }
                default: break
                }
            }
            for r in s.reqs where !r.persisted {
                switch r.rule {
                case .level(let z): dynZ = z
                case .bpm(let z): tempoZ = z
                case .swell: dynZ = nil
                case .tempoChange: tempoZ = nil
                case .hold: break
                }
            }
            if s.marks.contains(.fermata) && s.beats != 4 { fails.append("fermata length") }
            if level == 1 && s.marks.contains(where: { !$0.isPicture }) { fails.append("words at L1") }
        }
    }
    model.level = 1; model.startLevel = 1
    NSLog("MaestroMouse self-check: %@", fails.isEmpty ? "PASS" : "FAIL \(Array(Set(fails)).prefix(12))")
}
#endif
