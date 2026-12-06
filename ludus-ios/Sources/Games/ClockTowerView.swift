import SwiftUI

// MARK: - The Clock Tower (Market · Life skills) — telling time
//
// The town clock has stopped, and the townsfolk keep asking about the time. Two kinds of round,
// interleaved (never three of one kind in a row):
//   • SET the clock: grab the hands and turn them (the hour hand creeps along as the minute hand
//     goes round, just like a real geared clock), nudge by a minute with − / +, then ring the bell.
//   • READ the clock: the hands are set — tap the time it shows (2 choices at first, 4 later;
//     words rounds answer in words).
// Gallus the rooster crows when it's right; on a miss the right time is shown. The town's sky
// follows the time on the clock — dawn, noon, sunset, night — so a.m. and p.m. are something you
// can see. Elapsed-time rounds that run past noon or midnight add the a.m./p.m. switch
// (🥣 before noon / 🛏️ after noon): it starts on the given time's half, so you flip it only when
// the time really crosses over.
//
// Difficulty (continuous, `d`): o'clock (only the short hand moves) → half past → quarter
// past / quarter to → 5-minute times → times in words only ("twenty-five to nine") →
// to-the-minute (8:47) → elapsed time ("in at 11:40 a.m., bakes 35 minutes") → hours-and-minutes
// elapsed, forwards and backwards. From d 5.8 the townsfolk get impatient (50 s, tightening to
// 18 s) — never on a kind of round less than a level old; patience starts once the request is said.

private let ctNums = ["twelve", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven",
                      "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen", "twenty",
                      "twenty-one", "twenty-two", "twenty-three", "twenty-four", "twenty-five", "twenty-six", "twenty-seven",
                      "twenty-eight", "twenty-nine"]

/// 0…719 minutes on a 12-hour dial → "7:05".
func ctDigital(_ t: Int) -> String {
    let t = ((t % 720) + 720) % 720
    let h = t / 60 == 0 ? 12 : t / 60
    return String(format: "%d:%02d", h, t % 60)
}

/// "quarter past seven", "twenty-five to nine", "three o'clock".
func ctWords(_ t: Int) -> String {
    let t = ((t % 720) + 720) % 720
    let h = t / 60 == 0 ? 12 : t / 60, m = t % 60
    let next = h % 12 + 1
    let hw = ctNums[h % 12 == 0 ? 0 : h], nw = ctNums[next % 12 == 0 ? 0 : next]
    switch m {
    case 0: return "\(hw) o'clock"
    case 15: return "quarter past \(hw)"
    case 30: return "half past \(hw)"
    case 45: return "quarter to \(nw)"
    case 1..<30: return "\(ctNums[m])\(ctMinutes(m)) past \(hw)"
    default: return "\(ctNums[60 - m])\(ctMinutes(60 - m)) to \(nw)"
    }
}

/// "ten past six" but "seven minutes past six" (and "one minute past") off the five-minute marks.
private func ctMinutes(_ n: Int) -> String { n % 5 == 0 ? "" : (n == 1 ? " minute" : " minutes") }

private func ctDuration(_ m: Int) -> String {
    let h = m / 60, mm = m % 60
    var parts: [String] = []
    if h > 0 { parts.append(h == 1 ? "1 hour" : "\(h) hours") }
    if mm > 0 { parts.append("\(mm) minutes") }
    return parts.joined(separator: " ")
}

/// A time of day (0…1439 minutes from midnight) → "11:40 a.m."; exactly 12:00 is written
/// "12:00 noon" / "12:00 midnight" (it is neither a.m. nor p.m. in plain speech).
func ctAmPm(_ t24: Int) -> String {
    let t = ((t24 % 1440) + 1440) % 1440
    if t == 720 { return "12:00 noon" }
    if t == 0 { return "12:00 midnight" }
    return ctDigital(t % 720) + (t < 720 ? " a.m." : " p.m.")
}

/// "in the morning", "in the afternoon", "in the evening", "at night".
private func ctPartOfDay(_ t24: Int) -> String {
    let h = (((t24 % 1440) + 1440) % 1440) / 60
    switch h {
    case 5..<12: return "in the morning"
    case 12..<17: return "in the afternoon"
    case 17..<21: return "in the evening"
    default: return "at night"
    }
}

/// Where a 12-hour time most likely falls in a waking day: 6–11 → a.m., 12 and 1–5 → p.m.
private func ctDayHalf(_ t12: Int) -> Int {
    let h = (((t12 % 720) + 720) % 720) / 60
    return (6...11).contains(h) ? 0 : 1
}

struct CTTask {
    var target: Int              // minutes on the 12-hour dial
    var start: Int               // where the hands begin (set) / what the clock shows on elapsed reads
    var snap: Int                // minute-hand snap
    var minuteLocked = false     // o'clock rounds: only the short hand turns
    var who = "👩‍🌾"
    var picture = "⏰"
    var big = ""                 // the big digital time on the card ("" = none)
    var line = ""                // the request, written
    var say = ""                 // the request, spoken
    var kind = 0                 // the content tier
    var age: Double = 9          // how long (in d) that kind has been around
    var read = false             // READ the clock (pick a time) instead of SET it
    var choices: [String] = []
    var answer = 0
    var half = 0                 // the target's half of the day: 0 a.m., 1 p.m.
    var fixedHalf: Int?          // the sky's half for set rounds with a known part of day (bedtime…)
    var askHalf = false          // the a.m./p.m. switch is part of the answer
    var forward = true           // elapsed: counting on (true) or back (false)
    var startHalf = 0            // the given time's half (where the switch starts)
    var shownHalf = 0            // read rounds: the half of the time the clock shows
    var answerText: String { read ? choices[answer] : (askHalf ? ctAmPm(target + half * 720) : ctDigital(target)) }
}

/// Picture cues with sensible hours (o'clock rounds), and their half of the day (nil: lunch, 11 or 12).
private let ctDay: [(who: String, pic: String, text: String, hours: ClosedRange<Int>, half: Int?)] = [
    ("🧑‍🌾", "🛏️", "Wake me up at", 6...8, 0), ("👩‍🏫", "🏫", "School starts at", 8...9, 0),
    ("🧑‍🍳", "🍝", "Lunch is at", 11...12, nil), ("👵", "🍰", "Come for cake at", 2...4, 1),
    ("👨‍🍳", "🍲", "Dinner is at", 5...7, 1), ("👧", "🌙", "Bedtime is at", 7...9, 1), ("🧔", "⚽️", "The game starts at", 1...5, 1),
]

private let ctTiers: [Double] = [1, 2.2, 3.2, 4.2, 5.4, 6.4, 7.5, 9]

/// Wrong-but-tempting times for `t` (12-hour dial minutes): the hour hand misread by one, the
/// hands swapped, the minute hand's NUMBER read as minutes (3:20 → 3:04), a notch off.
private func ctDistractors(_ t: Int, snap: Int) -> [Int] {
    let h = t / 60, m = t % 60
    var c: [Int] = []
    if m % 5 == 0 {
        c.append(((m / 5) % 12) * 60 + (h % 12) * 5)                 // hands swapped
    }
    c += [t + 60, t - 60]                                             // hour off by one
    if m % 5 == 0 && m > 0 { c.append(h * 60 + m / 5) }               // the number as minutes
    let notch = snap == 1 ? 1 : 5
    c += [t + notch, t - notch, t + 30, t + 120]                      // a notch off, half round off
    let norm = c.map { (($0 % 720) + 720) % 720 }
    var out: [Int] = []
    for x in norm where x != t && !out.contains(x) { out.append(x) }
    // The best three traps in random order first, so the right answer's neighbours vary.
    return Array(out.prefix(3)).shuffled() + out.dropFirst(3)
}

@MainActor
private func ctTask(_ m: ArcadeModel, read: Bool) -> CTTask {
    let anyStart = { Int.random(in: 0..<144) * 5 }
    func far(_ t: Int, _ s: Int) -> Int {          // a start at least 40 minutes from the target
        var x = s; var n = 0
        while (abs(x - t) < 40 || abs(x - t) > 680) && n < 50 { x = anyStart(); n += 1 }
        return x
    }
    let k = m.tier(ctTiers, keep: 0.08)
    let nChoices = m.rampInt(2, 4, from: 1.5, to: 4.5)
    let h = Int.random(in: 1...12)
    var task: CTTask
    switch k {
    case 0:
        let c = ctDay.randomElement()!
        let hr = Int.random(in: c.hours)
        let t = (hr % 12) * 60
        var s = Int.random(in: 1...12) * 60 % 720
        while s == t { s = Int.random(in: 1...12) * 60 % 720 }
        let half = c.half ?? (hr == 12 ? 1 : 0)
        task = CTTask(target: t, start: s, snap: 60, minuteLocked: true, who: c.who, picture: c.pic, big: ctDigital(t),
                      line: "\(c.text) \(hr) o'clock!", say: "\(c.text) \(ctWords(t)).", half: half, fixedHalf: half)
        if read {
            task.big = ""
            task.line = "\(c.text)… what time does the clock say?"
            task.say = "\(c.text)… what time does the clock say?"
        }
    case 1, 2:
        let mins = k == 1 ? [30, 30, 0] : [15, 45, 30]
        let t = (h % 12) * 60 + mins.randomElement()!
        task = CTTask(target: t, start: far(t, anyStart()), snap: 5, who: ["🧑‍🌾", "👵", "👨‍🍳", "👧"].randomElement()!,
                      picture: "⏰", big: ctDigital(t), line: "Set it to \(ctWords(t))!", say: "Set the clock to \(ctWords(t)).")
    case 3:
        let t = (h % 12) * 60 + 5 * Int.random(in: 0...11)
        task = CTTask(target: t, start: far(t, anyStart()), snap: 5, who: ["🧔", "👩‍🏫", "🧑‍🍳"].randomElement()!,
                      picture: "⏰", big: ctDigital(t), line: "Set it to \(ctDigital(t))!", say: "Set the clock to \(ctDigital(t)).")
    case 4:
        let t = (h % 12) * 60 + 5 * Int.random(in: 1...11)
        task = CTTask(target: t, start: far(t, anyStart()), snap: 5, who: ["👴", "👩‍🏫", "🧑‍🌾"].randomElement()!,
                      picture: "🗣️", big: "", line: "Set it to \(ctWords(t))!", say: "Set the clock to \(ctWords(t)).")
    case 5:
        var t = (h % 12) * 60 + Int.random(in: 1...59)
        if t % 5 == 0 { t += 1 }
        task = CTTask(target: t, start: far(t, anyStart()), snap: 1, who: ["🧑‍🚀", "👩‍🔬", "🧑‍✈️"].randomElement()!,
                      picture: "⏱️", big: ctDigital(t), line: "Exactly \(ctDigital(t)), please!", say: "Set the clock to exactly \(ctDigital(t)).")
    default:
        return ctElapsed(m, k: k, read: read, n: nChoices)
    }
    task.kind = k; task.age = m.d - ctTiers[k]
    if task.fixedHalf == nil { task.half = ctDayHalf(task.target) }
    task.shownHalf = task.half
    if read {
        // The clock shows the time; pick it. Words rounds answer in words.
        let words = k == 4
        let wrong = ctDistractors(task.target, snap: task.snap).prefix(max(1, nChoices - 1))
        let fmt: (Int) -> String = words ? ctWords : ctDigital
        var opts = [task.target] + wrong
        opts.shuffle()
        task.read = true
        task.choices = opts.map(fmt)
        task.answer = opts.firstIndex(of: task.target)!
        if k != 0 {
            task.big = ""
            task.picture = words ? "🗣️" : "👀"
            task.line = words ? "Which words say the time on the clock?" : "What time does the clock say?"
            task.say = task.line
        }
    }
    return task
}

/// Elapsed time, worked in a real 24-hour day so a.m./p.m. come out right. Often it runs past
/// noon (or a late show past midnight), and then the a.m./p.m. switch must flip.
@MainActor
private func ctElapsed(_ m: ArcadeModel, k: Int, read: Bool, n: Int) -> CTTask {
    var given24: Int, dur: Int, forward = true
    enum Story { case job(Int), train, movie }
    let story: Story
    let jobs = [("🧑‍🍳", "🍞", "The bread goes in", "bakes for"), ("👧", "📺", "The show starts", "lasts"),
                ("🧔", "🚶", "We leave", "walk for"), ("👩‍🏫", "📝", "The test starts", "takes")]
    if k == 6 {
        dur = 5 * Int.random(in: m.rampInt(3, 5, from: 7.5, to: 9)...m.rampInt(9, 11, from: 7.5, to: 9))
        if Bool.random() {                                   // crosses noon
            given24 = 11 * 60 + 5 * Int.random(in: 0...11)
            while given24 + dur <= 720 { given24 += 5 }
        } else {
            given24 = 7 * 60 + 5 * Int.random(in: 0...(13 * 12))   // 7:00 a.m. … 8:00 p.m.
        }
        story = .job(Int.random(in: 0..<jobs.count))
    } else {
        dur = 60 + 5 * Int.random(in: 1...m.rampInt(14, 23, from: 9, to: 11))
        if Bool.random() {
            given24 = Bool.random() ? 10 * 60 + 5 * Int.random(in: 0...23) : 6 * 60 + 5 * Int.random(in: 0...(15 * 12))
            story = .train
        } else {
            forward = false
            // A late show that ends after midnight, or an afternoon/evening one.
            given24 = Bool.random() ? 5 * Int.random(in: 0...18) : 13 * 60 + 5 * Int.random(in: 0...(10 * 12))
            story = .movie
        }
    }
    // Never an answer of exactly noon or midnight: "12:00" there is neither before nor after
    // noon, so the a.m./p.m. question has no fair answer for a child.
    var ans24 = 0
    for _ in 0..<4 {
        ans24 = ((given24 + (forward ? dur : -dur)) % 1440 + 1440) % 1440
        if ans24 % 720 != 0 { break }
        dur += 5
    }
    // (The a.m./p.m. never ends a sentence, so no "a.m.." double stop.)
    let who: String, pic: String, line: String
    switch story {
    case .job(let i):
        let j = jobs[i]
        who = j.0; pic = j.1
        line = read ? "\(j.2) at the time on the clock, \(ctPartOfDay(given24)), and \(j.3) \(dur) minutes. When is it over?"
                    : "\(j.2) at \(ctAmPm(given24)) and \(j.3) \(dur) minutes. When is it over?"
    case .train:
        who = "🧑‍✈️"; pic = "🚂"
        line = read ? "The train leaves at the time on the clock, \(ctPartOfDay(given24)). The trip takes \(ctDuration(dur)). When does it arrive?"
                    : "The train leaves at \(ctAmPm(given24)) and the trip takes \(ctDuration(dur)). When does it arrive?"
    case .movie:
        who = "🧑‍🎤"; pic = "🎬"
        line = read ? "The movie ends at the time on the clock, \(ctPartOfDay(given24)). It is \(ctDuration(dur)) long. When did it start?"
                    : "The movie ends at \(ctAmPm(given24)) and is \(ctDuration(dur)) long. When did it start?"
    }
    var t = CTTask(target: ans24 % 720, start: given24 % 720, snap: 5, who: who, picture: pic, big: "", line: line, say: line)
    t.kind = k; t.age = m.d - ctTiers[k]
    t.half = ans24 / 720
    t.startHalf = given24 / 720
    t.shownHalf = t.startHalf
    t.askHalf = true
    t.forward = forward
    if read {
        // Wrong-but-tempting: the other half of the day, an hour off, the wrong way round, a notch off.
        let crosses = t.half != t.startHalf
        var c = [ans24 + 60, ans24 - 60, given24 + (forward ? -dur : dur), ans24 + 10, ans24 - 10]
        c.insert(ans24 + 720, at: crosses ? 0 : 2)
        var wrong: [Int] = []
        for x in c.map({ (($0 % 1440) + 1440) % 1440 }) where x != ans24 && x != given24 && !wrong.contains(x) { wrong.append(x) }
        var opts = [ans24] + wrong.prefix(max(1, n - 1))
        opts.shuffle()
        t.read = true
        t.choices = opts.map(ctAmPm)
        t.answer = opts.firstIndex(of: ans24)!
    }
    return t
}

/// What the bubble says after a round: the headline, and (on a miss) the reason. Shared by the
/// view and the self-check so every line the child sees is checked.
func ctFeedback(_ t: CTTask, right: Bool, setBy: Int) -> (String, String) {
    if right { return ("Cock-a-doodle-doo! 🎉", "") }
    let head = t.read ? "It's \(t.answerText)" : "It should be \(t.answerText)"
    let why: String
    if t.read {
        if t.kind >= 6 {
            if t.half != t.startHalf {
                // Which edge of the day did it cross? Forward: a.m. → p.m. is past noon.
                // Backward: a p.m. end with an a.m. start went back before noon.
                let noon = t.forward ? t.startHalf == 0 : t.startHalf == 1
                why = t.forward ? "It went past \(noon ? "noon" : "midnight") — so it's \(t.half == 1 ? "p.m." : "a.m.") now."
                                : "It started before \(noon ? "noon" : "midnight") — so it was \(t.half == 1 ? "p.m." : "a.m.") then."
            } else {
                why = t.forward ? "Count on from the clock's time." : "Count back from the clock's time."
            }
        } else if t.kind != 4 {
            why = "That's \(ctWords(t.target))."
        } else {
            why = ""
        }
    } else if t.askHalf && setBy == ((t.target % 720) + 720) % 720 {
        why = "Right time — but it's \(t.half == 1 ? "p.m. (after noon)" : "a.m. (before noon)")."
    } else {
        why = "You set \(ctDigital(setBy)) — that's \(ctWords(setBy))"
    }
    return (head, why)
}


// MARK: - Model

@MainActor
private final class ClockModel: ArcadeModel {
    enum Stage { case setting, done }
    @Published var task = CTTask(target: 180, start: 0, snap: 60, minuteLocked: true)
    @Published var time = 0              // minutes on the dial, 0…719
    @Published var chosenHalf = 0        // the a.m./p.m. switch
    @Published var stage: Stage = .setting
    @Published var right: Bool?
    @Published var picked: Int?          // read rounds: the choice tapped
    @Published var serial = 0
    @Published var crows = 0
    @Published var strike = 0            // bumps on every stroke of the bell
    var faceAnchor: CGPoint?             // the clock face's middle (shell coordinates)
    @Published var deadline: Date?
    @Published var patience: Double = 0
    @Published var setBy = 0             // what the child had set (shown on a miss)
    private var lastRead = false, runOfKind = 0

    init() { super.init(key: GameID.clockTower.rawValue) }
    /// About 75 s a level for a child: ~6.5 s a time at I → 13 s by VI: 8, then 6 from IV (50–80 s).
    override func perLevel(_ level: Int) -> Int { level <= 3 ? 8 : 6 }

    override func onBegin() {
        #if DEBUG
        if ProcessInfo.processInfo.environment["LUDUS_SELFCHECK"] != nil || ProcessInfo.processInfo.environment["LUDUS_SELFTEST"] != nil { selfTest() }
        #endif
        runOfKind = 0
        next()
    }

    /// The time of day the town's sky shows (0…1439): the clock's time, in its half of the day.
    var skyTime: Int {
        let half: Int
        if task.read { half = task.shownHalf }
        else if task.askHalf { half = chosenHalf }
        else {
            // A waking day: 6–11 is morning, 12–5 afternoon — but on an evening errand (dinner,
            // bedtime) 5–11 is evening. Never a midnight sky because the hands passed 12.
            let hr = time / 60
            half = task.fixedHalf == 1 && (5...11).contains(hr) ? 1 : ctDayHalf(time)
        }
        return time + half * 720
    }

    #if DEBUG
    private func selfTest() {
        var errs: [String] = []
        for read in [false, true] {
            marketSweep(self) {
                let t = ctTask(self, read: read)
                let tg = (t.target % 720 + 720) % 720, st = (t.start % 720 + 720) % 720
                if !read && tg == st { errs.append("start = target \(t.line)") }
                if tg % t.snap != 0 { errs.append("unreachable \(ctDigital(tg)) snap \(t.snap)") }
                if t.minuteLocked && (tg % 60 != 0 || st % 60 != 0) { errs.append("locked off the hour") }
                if ctWords(tg).isEmpty { errs.append("words") }
                // Every string the child sees or hears: card, speech, choices, and the feedback for
                // a right answer, a wrong time, and the right time in the wrong half.
                var shown = [t.line, t.say] + t.choices
                for (r, by) in [(true, tg), (false, (tg + 5) % 720), (false, tg)] {
                    let fb = ctFeedback(t, right: r, setBy: by); shown += [fb.0, fb.1]
                }
                for s in shown where s.contains("a.m..") || s.contains("p.m..") || s.contains("..") && !s.contains("…") {
                    errs.append("double stop: \(s)")
                }
                // Feedback about crossing noon/midnight must match the direction and the halves.
                if t.kind >= 6 && t.read {
                    let why = ctFeedback(t, right: false, setBy: tg).1
                    let given = st + t.startHalf * 720
                    if t.half != t.startHalf {
                        // The edge crossed: going forward from a.m., or back from p.m., it's noon.
                        let noon = t.forward ? given < 720 : given >= 720
                        if !why.contains(noon ? "noon" : "midnight") || why.contains(noon ? "midnight" : " noon") {
                            errs.append("crossing words: \(t.line) → \(why)")
                        }
                    } else if why.contains("noon") || why.contains("midnight") {
                        errs.append("says crossed but didn't: \(why)")
                    }
                }
                if t.askHalf && tg == 0 { errs.append("answer at exactly noon/midnight: \(t.line)") }
                if read {
                    if t.choices.count < 2 || t.choices.count > 4 { errs.append("\(t.choices.count) choices") }
                    if Set(t.choices).count != t.choices.count { errs.append("duplicate choices \(t.choices)") }
                    let want = t.askHalf ? ctAmPm(tg + t.half * 720) : (t.kind == 4 ? ctWords(tg) : ctDigital(tg))
                    if t.choices[t.answer] != want { errs.append("answer \(t.choices[t.answer]) ≠ \(want)") }
                    if t.kind == 0 && self.d < 2 && t.choices.count != 2 { errs.append("Level I has \(t.choices.count) choices") }
                }
                if t.kind >= 6 {
                    // Recompute the elapsed answer from the words on the card.
                    let given = st + t.startHalf * 720, ans = tg + t.half * 720
                    let diff = ((ans - given) % 1440 + 1440) % 1440
                    let fwd = !t.line.contains("start?")
                    let dur = fwd ? diff : 1440 - diff
                    if t.line.contains("\(dur) minutes") == false && t.line.contains(ctDuration(dur)) == false { errs.append("elapsed \(t.line) → \(ctAmPm(ans))") }
                    if !read && !t.line.contains(ctAmPm(given)) { errs.append("given time missing \(t.line)") }
                }
            }
        }
        let checks: [(Int, String)] = [(0, "twelve o'clock"), (15, "quarter past twelve"), (7 * 60 + 45, "quarter to eight"),
                                        (8 * 60 + 35, "twenty-five to nine"), (11 * 60 + 50, "ten to twelve"), (6 * 60 + 10, "ten past six"),
                                        (3 * 60 + 30, "half past three"), (4 * 60 + 1, "one minute past four"), (9 * 60 + 53, "seven minutes to ten")]
        for (t, w) in checks where ctWords(t) != w { errs.append("words \(t): \(ctWords(t)) ≠ \(w)") }
        if ctDigital(0) != "12:00" || ctDigital(7 * 60 + 5) != "7:05" { errs.append("digital") }
        if ctAmPm(0) != "12:00 midnight" || ctAmPm(720) != "12:00 noon" || ctAmPm(11 * 60 + 40 + 35) != "12:15 p.m."
            || ctAmPm(-50) != "11:10 p.m." || ctAmPm(5) != "12:05 a.m." {
            errs.append("a.m./p.m.")
        }
        // Hand-made crossing cases: 1:30 p.m. − 2 h 50 started before NOON (not midnight).
        var back = CTTask(target: 10 * 60 + 40, start: 60 + 30, snap: 5)
        back.read = true; back.kind = 6; back.choices = ["10:40 a.m."]; back.half = 0; back.startHalf = 1; back.forward = false; back.askHalf = true
        if !ctFeedback(back, right: false, setBy: 0).1.contains("before noon") { errs.append("backward noon") }
        var late = back; late.half = 1; late.startHalf = 0; late.target = 10 * 60; late.start = 30
        if !ctFeedback(late, right: false, setBy: 0).1.contains("before midnight") { errs.append("backward midnight") }
        marketLog("CLOCK SELFTEST: \(errs.isEmpty ? "OK" : "\(errs.count) errors \(Array(Set(errs)).prefix(8))")")
    }
    #endif

    func next() {
        // Read and set rounds interleave: never three of one kind in a row.
        let read = runOfKind >= 2 ? !lastRead : Double.random(in: 0..<1) < 0.45
        runOfKind = read == lastRead ? runOfKind + 1 : 1
        lastRead = read
        task = ctTask(self, read: read)
        time = ((task.read && task.kind < 6 ? task.target : task.start) % 720 + 720) % 720
        chosenHalf = task.startHalf
        stage = .setting; right = nil; picked = nil
        serial += 1
        // Patience from d 5.8 only, and never on a kind of round less than a level old; it starts
        // running once the request has been said (or had time to be read).
        patience = d < 5.8 || task.age < 1 ? 0 : paced(ramp(50, 18, from: 5.8, to: 10))   // relaxed timing: 1.5×
        deadline = nil
        let s = serial
        if d < 6.5 {
            LibraryVoice.say(task.say) { [weak self] in self?.startClock(s) }
        } else {
            // Not spoken any more, but the clock still waits as long as the card takes to say,
            // so a long elapsed-time card gets its full reading time first.
            DispatchQueue.main.asyncAfter(deadline: .now() + LibraryVoice.readingTime(task.say)) { [weak self] in
                self?.startClock(s)
            }
        }
    }

    /// Starts the patience bar for round `s` (it sits full until now).
    private func startClock(_ s: Int) {
        guard serial == s, stage == .setting, phase == .playing else { return }
        toldFor = s
        guard patience > 0 else { return }
        deadline = Date().addingTimeInterval(patience)
        DispatchQueue.main.asyncAfter(deadline: .now() + patience) { [weak self] in
            guard let self, self.serial == s, self.stage == .setting, self.phase == .playing else { return }
            if self.task.read { self.pick(-1) } else { self.ring() }
        }
    }

    func sayAgain() { LibraryVoice.say(task.say) }

    /// Turn the minute hand to point at `minute` (0…59): the hour hand follows, as on a real clock.
    func setMinute(_ minute: Int) {
        guard stage == .setting, !task.minuteLocked, !task.read else { return }
        let snapped = ((Int((Double(minute) / Double(task.snap)).rounded()) * task.snap) % 60 + 60) % 60
        var delta = snapped - time % 60
        if delta > 30 { delta -= 60 }
        if delta < -30 { delta += 60 }
        guard delta != 0 else { return }
        time = ((time + delta) % 720 + 720) % 720
        Haptics.tap(0.25); Sfx.play(.tick, volume: 0.5)
    }

    /// The − / + buttons: one notch of the minute hand (a minute on to-the-minute rounds).
    func nudge(_ dir: Int) {
        guard phase == .playing, stage == .setting, !task.minuteLocked, !task.read else { return }
        time = ((time + dir * task.snap) % 720 + 720) % 720
        Haptics.tap(0.3); Sfx.play(.tick, volume: 0.55)
    }

    /// Turn the hour hand to `hour` (0…11), keeping the minutes.
    func setHour(_ hour: Int) {
        guard stage == .setting, !task.read else { return }
        let t = ((hour % 12 + 12) % 12) * 60 + time % 60
        guard t != time else { return }
        time = t
        Haptics.tap(0.4); Sfx.play(.tick, volume: 0.6)
    }

    func setHalf(_ h: Int) {
        guard phase == .playing, stage == .setting, task.askHalf, !task.read, h != chosenHalf else { return }
        chosenHalf = h
        Haptics.tap(0.4); Sfx.play(.pop, volume: 0.5)
    }

    func ring() {
        guard phase == .playing, stage == .setting, !task.read else { return }
        stage = .done; deadline = nil
        setBy = time
        let ok = time == ((task.target % 720) + 720) % 720 && (!task.askHalf || chosenHalf == task.half)
        right = ok
        // The bell strikes the hour the child set (1 … 12 strokes, at most 5 so the next errand
        // isn't kept waiting): each stroke swings the bell and shakes the face.
        let hour = (time / 60) % 12 == 0 ? 12 : (time / 60) % 12
        let s = serial
        for k in 0..<min(hour, 5) {
            DispatchQueue.main.asyncAfter(deadline: .now() + Double(k) * 0.42) { [weak self] in
                guard let self, self.serial == s, self.phase == .playing else { return }
                Sfx.play(.bell, volume: k == 0 ? 0.6 : 0.45)
                self.strike += 1
            }
        }
        if ok {
            crows += 1
            crow()
            if let p = faceAnchor { burst(at: p) }
            hit()
        } else {
            miss(delay: 2.8)
            withAnimation(.easeInOut(duration: 1.0)) {
                time = ((task.target % 720) + 720) % 720
                chosenHalf = task.half
            }
        }
        after(ok)
    }

    /// Read rounds: tap a choice (-1 = too slow).
    func pick(_ i: Int) {
        guard phase == .playing, stage == .setting, task.read else { return }
        stage = .done; deadline = nil
        picked = i
        let ok = i == task.answer
        right = ok
        if ok {
            crows += 1
            crow()
            if let p = faceAnchor { burst(at: p) }
            hit()
        } else { miss(delay: 2.8) }
        after(ok)
    }

    /// Gallus crows a beat after a right answer (over the first stroke of the bell).
    private func crow() {
        let s = serial
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.3) { [weak self] in
            guard let self, self.serial == s, self.phase == .playing else { return }
            Sfx.play(.crow, volume: 0.8)
        }
    }

    private func after(_ ok: Bool) {
        let s = serial
        DispatchQueue.main.asyncAfter(deadline: .now() + (ok ? 1.5 : 3.2)) { [weak self] in
            guard let self, self.serial == s, self.phase == .playing, !self.dying else { return }
            self.next()
        }
    }

    private var botSerial = -1, botGood = true
    /// The round whose request has been said (or had its reading time): the autoplayer waits for it.
    private var toldFor = -1
    override var botReady: Bool { stage != .setting || toldFor == serial }
    override func botAct(correct: Bool) {
        guard stage == .setting else { return }
        if botSerial != serial { botSerial = serial; botGood = correct }
        if task.read {
            pick(botGood ? task.answer : (task.choices.indices.filter { $0 != task.answer }.randomElement() ?? task.answer))
            return
        }
        let goal = ((task.target + (botGood ? 0 : (task.minuteLocked ? 60 : task.snap * [1, -1, 2].randomElement()!))) % 720 + 720) % 720
        if task.askHalf && chosenHalf != task.half && botGood { setHalf(task.half); return }
        if time == goal { ring(); return }
        // Like a child: hour hand first, then the minute hand, then a nudge or two.
        if time / 60 != goal / 60 { withAnimation(.spring()) { setHour(goal / 60) }; if time % 60 == goal % 60 { return } }
        let diff = ((goal - time) % 720 + 720) % 720
        if diff == task.snap || 720 - diff == task.snap { nudge(diff == task.snap ? 1 : -1); return }
        withAnimation(.spring()) {
            var guardN = 0
            while time != goal && guardN < 80 {
                let diff = ((goal - time) % 720 + 720) % 720
                let stepTo = (time % 60 + (diff <= 360 ? min(25, diff) : -min(25, 720 - diff)))
                setMinute(((stepTo % 60) + 60) % 60)
                if task.minuteLocked { break }
                guardN += 1
            }
        }
    }
}

// MARK: - Scene

/// Rolling hills under a sky that follows the clock: night, dawn, day, sunset.
private struct CTSky: View {
    @ObservedObject var model: ClockModel

    /// Sky colours (top, middle, horizon) through the day, by minute of the day.
    private static let keys: [(Int, UInt, UInt, UInt)] = [
        (0, 0x0b1433, 0x1b2a5a, 0x2e3b6e),
        (300, 0x101c44, 0x2a3a72, 0x4a4f86),
        (390, 0x4a69b0, 0xe8a27a, 0xf6cf8e),     // dawn
        (480, 0x5ba8e0, 0xa9d8f0, 0xf6e3b4),
        (1020, 0x5ba8e0, 0xa9d8f0, 0xf6e3b4),
        (1110, 0x3d5aa0, 0xe48a62, 0xf5b56e),    // sunset
        (1200, 0x14204c, 0x2c3770, 0x50457a),
        (1440, 0x0b1433, 0x1b2a5a, 0x2e3b6e),
    ]

    private func mix(_ a: UInt, _ b: UInt, _ f: Double) -> Color {
        func ch(_ x: UInt, _ s: UInt) -> Double { Double((x >> s) & 0xff) / 255 }
        return Color(red: ch(a, 16) + (ch(b, 16) - ch(a, 16)) * f,
                     green: ch(a, 8) + (ch(b, 8) - ch(a, 8)) * f,
                     blue: ch(a, 0) + (ch(b, 0) - ch(a, 0)) * f)
    }

    var body: some View {
        let t = ((model.skyTime % 1440) + 1440) % 1440
        let i = max(0, (Self.keys.lastIndex { $0.0 <= t } ?? 0))
        let a = Self.keys[i], b = Self.keys[min(i + 1, Self.keys.count - 1)]
        let f = b.0 == a.0 ? 0 : Double(t - a.0) / Double(b.0 - a.0)
        let night = t < 330 || t > 1170
        let dark = t < 360 ? 1.0 : t < 450 ? Double(450 - t) / 90 : t > 1170 ? 1.0 : t > 1080 ? Double(t - 1080) / 90 : 0
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            ZStack {
                LinearGradient(colors: [mix(a.1, b.1, f), mix(a.2, b.2, f), mix(a.3, b.3, f)], startPoint: .top, endPoint: .bottom)
                // Stars at night
                ForEach(0..<18, id: \.self) { s in
                    Circle().fill(Color.white).frame(width: s % 3 == 0 ? 3 : 2)
                        .position(x: w * CGFloat((s * 37 % 100)) / 100, y: h * CGFloat(4 + (s * 53 % 50)) / 100)
                        .opacity(dark * 0.85)
                }
                // The sun crosses from 6 a.m. (left) to 6 p.m. (right); the moon from 6 p.m. to 6 a.m.
                let sunF = Double(t - 360) / 720
                if sunF > -0.06 && sunF < 1.06 {
                    Circle().fill(Color(hex: sunF < 0.12 || sunF > 0.88 ? 0xffc27a : 0xfff2b0)).frame(width: 84)
                        .shadow(color: Color(hex: 0xffe27a).opacity(0.9), radius: 30)
                        .position(x: w * (0.08 + 0.84 * sunF), y: h * (0.5 - 0.4 * sin(.pi * min(1, max(0, sunF)))))
                }
                let moonF = Double((t + 360) % 1440) / 720       // 0 at 6 p.m., 1 at 6 a.m.
                if moonF > -0.06 && moonF < 1.06 && night {
                    ZStack {
                        Circle().fill(Color(hex: 0xfff4c9)).frame(width: 60)
                        Circle().fill(mix(a.1, b.1, f)).frame(width: 52).offset(x: 16, y: -8)
                    }
                    .shadow(color: Color(hex: 0xfff4c9).opacity(0.6), radius: 14)
                    .position(x: w * (0.08 + 0.84 * moonF), y: h * (0.5 - 0.4 * sin(.pi * min(1, max(0, moonF)))))
                }
                MarketCloud(w: 120).position(x: w * 0.18, y: h * 0.24).opacity(1 - dark * 0.7)
                MarketCloud(w: 80).position(x: w * 0.62, y: h * 0.15).opacity(1 - dark * 0.7)
                Ellipse().fill(Color(hex: 0x8cc06a)).frame(width: w * 1.3, height: h * 0.4).position(x: w * 0.2, y: h * 0.86)
                Ellipse().fill(Color(hex: 0x6fa651)).frame(width: w * 1.2, height: h * 0.36).position(x: w * 0.95, y: h * 0.92)
                Color(hex: 0x0b1433).opacity(dark * 0.35)       // dusk over the hills
            }
        }
        .animation(.easeInOut(duration: 0.5), value: t)
    }
}

// MARK: - View

struct ClockTowerView: View {
    let onClose: () -> Void
    @StateObject private var model = ClockModel()
    var body: some View {
        ArcadeShell(model: model, spec: GameID.clockTower.spec!, accent: Lu.sky,
                    onClose: { LibraryVoice.stop(); onClose() },
                    backdrop: { CTSky(model: model) }) {
            CTPlay(model: model)
        }
        .onDisappear { LibraryVoice.stop() }
    }
}

/// A bell's stroke ringing out: two bronze rings spreading off the clock face. One-shot.
private struct CTDong: View {
    @State private var go = false
    var body: some View {
        ZStack {
            ForEach(0..<2, id: \.self) { i in
                Circle().stroke(Color(hex: Lu.gold).opacity(0.8), lineWidth: 5 - CGFloat(i) * 2)
                    .scaleEffect(go ? 1.25 + CGFloat(i) * 0.15 : 1)
                    .opacity(go ? 0 : 0.9)
            }
        }
        .allowsHitTesting(false)
        .onAppear { withAnimation(.easeOut(duration: 0.6)) { go = true } }
    }
}

/// The bell swings on every stroke: out one way, back past the middle, settling.
private struct CTSwing: ViewModifier {
    let strikes: Int
    @State private var angle: Double = 0
    func body(content: Content) -> some View {
        content
            .rotationEffect(.degrees(angle), anchor: .top)
            .onChange(of: strikes) { n in
                withAnimation(.easeOut(duration: 0.12)) { angle = n % 2 == 0 ? 28 : -28 }
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.12) {
                    withAnimation(.spring(response: 0.35, dampingFraction: 0.35)) { angle = 0 }
                }
            }
    }
}

private struct CTPlay: View {
    @ObservedObject var model: ClockModel
    @State private var grabbing: Hand?
    @State private var hop = false
    enum Hand { case hour, minute }

    /// Sideways tablet: the column is short, so the answers move out beside the tower (into the
    /// right-hand rail, under the HUD) and the clock gets the column's whole height.
    @Environment(\.ludusColumnBleed) private var bleed
    private var sideAnswers: Bool { bleed >= 150 }

    var body: some View {
        VStack(spacing: 8) {
            HUDSpace(54)
            if !sideAnswers {
                request
                patienceBar
            }
            tower.frame(maxHeight: .infinity).padding(.top, sideAnswers ? 40 : 54)
            if !sideAnswers { answers }
        }
        .padding(.horizontal, 14).padding(.bottom, 6)
        // Sideways tablet: the two rails balance — who's asking (and the patience bar) on the left
        // under ✕ and ?, the answers on the right under the HUD — and the tower has the column.
        .overlay(alignment: .leading) {
            if sideAnswers {
                let w = bleed - 32
                VStack(spacing: 12) { request; patienceBar }
                    .frame(width: w)
                    .offset(x: -(14 + 10 + w), y: 40)
            }
        }
        .overlay(alignment: .trailing) {
            if sideAnswers {
                let w = bleed - 32
                VStack(spacing: 12) { answers }
                    .frame(width: w)
                    .offset(x: 14 + 10 + w, y: 40)
            }
        }
        .onChange(of: model.crows) { _ in
            withAnimation(.spring(response: 0.25, dampingFraction: 0.4)) { hop = true }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) { withAnimation(.spring()) { hop = false } }
        }
    }

    /// The answer row(s): the times to pick from, or a.m./p.m. and the setting controls.
    @ViewBuilder private var answers: some View {
        if model.task.read { choices } else {
            if model.task.askHalf { halfSwitch }
            controls
        }
    }

    /// Who's asking and what they want. In the side rail it stands: the bubble on top, its tail
    /// pointing down at the asker, the read-aloud button beside them.
    private var request: some View {
        let stack = sideAnswers ? AnyLayout(VStackLayout(alignment: .leading, spacing: 14))
                                : AnyLayout(HStackLayout(alignment: .center, spacing: 8))
        return stack {
            if !sideAnswers { Text(model.task.who).font(.system(size: 52)) }
            requestBubble
            if sideAnswers {
                HStack {
                    Text(model.task.who).font(.system(size: 52))
                    Spacer()
                    LibrarySpeakerButton(size: 44) { model.sayAgain() }
                }
            }
        }
        .frame(minHeight: 96)
        .id(model.serial)
        .transition(.opacity)
    }

    private var requestBubble: some View {
        let t = model.task
        return MarketBubble(fill: 0xfdf6e3) {
                HStack(spacing: 10) {
                    VStack(alignment: .leading, spacing: 2) {
                        if model.stage == .done, let r = model.right {
                            let fb = ctFeedback(t, right: r, setBy: model.setBy)
                            HStack(alignment: .top, spacing: 6) {
                                AnswerMark(verdict: r ? .right : .wrong, size: 22)   // shape, not only the colour
                                Text(fb.0)
                                    .font(luFont(19, .heavy)).foregroundStyle(Color(hex: r ? 0x2f7a3a : 0xa33a24))
                                    .lineLimit(sideAnswers ? 4 : 2).minimumScaleFactor(0.7)
                            }
                            if !fb.1.isEmpty {
                                Text(fb.1)
                                    .font(luFont(14, .bold)).foregroundStyle(Color(hex: Lu.inkDark).opacity(0.75))
                                    .lineLimit(sideAnswers ? 4 : 2).minimumScaleFactor(0.7)
                            }
                        } else {
                            HStack(spacing: 8) {
                                Text(t.picture).font(.system(size: 30))
                                if !t.big.isEmpty {
                                    Text(t.big).font(luFont(40)).foregroundStyle(Color(hex: Lu.inkDark)).monospacedDigit()
                                        .lineLimit(1).minimumScaleFactor(0.7)     // "10:30" stays one line in the side rail
                                }
                            }
                            Text(t.line).font(luFont(t.line.count > 70 ? 15 : 18, .heavy)).foregroundStyle(Color(hex: Lu.inkDark))
                                .fixedSize(horizontal: false, vertical: true)
                                .lineLimit(sideAnswers ? 8 : 4).minimumScaleFactor(0.7)
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    if !sideAnswers { LibrarySpeakerButton(size: 40) { model.sayAgain() } }
                }
            }
    }

    @ViewBuilder private var patienceBar: some View {
        TimelineView(.animation(minimumInterval: 0.1, paused: model.deadline == nil || model.phase != .playing)) { tl in
            // Full while the request is still being said; then it drains.
            let left = model.deadline.map { max(0, $0.timeIntervalSince(tl.date)) } ?? model.patience
            let f = model.patience > 0 ? CGFloat(left / model.patience) : 0
            GeometryReader { g in
                ZStack(alignment: .leading) {
                    Capsule().fill(Color.black.opacity(0.2))
                    Capsule().fill(Color(hex: f < 0.3 ? Lu.coral : Lu.mint)).frame(width: max(0, g.size.width * f))
                }
            }
            .frame(height: 8)
        }
        .frame(height: 8)
        .opacity(model.patience > 0 && model.stage == .setting ? 1 : 0)
    }

    // The stone tower with its roof, Gallus on top, and the big clock face.
    private var tower: some View {
        GeometryReader { g in
            // While the minute numbers ride on the rim, the bezel is wider: the dial shrinks to fit.
            let rim = model.d < 7 && !model.task.minuteLocked
            let face = min(g.size.width - 50, g.size.height - 110, sideAnswers ? 400 : 320) - (rim ? 28 : 0)
            ZStack(alignment: .top) {
                // Tower body
                RoundedRectangle(cornerRadius: 6)
                    .fill(LinearGradient(colors: [Color(hex: 0xd8c6a3), Color(hex: 0xb59f78)], startPoint: .leading, endPoint: .trailing))
                    .overlay(CTBricks().stroke(Color(hex: 0x8c7752).opacity(0.5), lineWidth: 1.5))
                    .frame(width: face + 36)
                    .padding(.top, 70)
                // Roof
                CTRoof().fill(LinearGradient(colors: [Color(hex: 0xc4552f), Color(hex: 0x8e3518)], startPoint: .top, endPoint: .bottom))
                    .frame(width: face + 64, height: 80)
                    .offset(y: -6)
                // Gallus on the weathervane
                VStack(spacing: -6) {
                    Text("🐓").font(.system(size: 46)).scaleEffect(x: -1)
                        .rotationEffect(.degrees(hop ? -14 : 0))
                        .offset(y: hop ? -18 : 0)
                    Rectangle().fill(Color(hex: 0x4a3a2a)).frame(width: 4, height: 16)
                }
                .offset(y: -60)
                // His crow hangs off to his LEFT (a zero-width anchor at his side), so it stays on
                // screen — out to the right it ran off the edge of a phone.
                .overlay(alignment: .leading) {
                    if hop {
                        Text("Cock-a-doodle-doo!").font(luFont(15, .heavy)).foregroundStyle(Color(hex: Lu.inkDark))
                            .padding(.horizontal, 8).padding(.vertical, 4)
                            .background(Capsule().fill(Color.white))
                            .fixedSize()
                            .frame(width: 0, alignment: .trailing)
                            .offset(x: -4, y: -66)
                            .transition(.scale.combined(with: .opacity))
                    }
                }
                CTFace(time: model.time, size: face, minuteLocked: model.task.minuteLocked,
                       grabbing: grabbing, labelsHours: model.d < 3.5, fiveMarks: model.d < 7)
                    .overlay(alignment: .center) {
                        if let r = model.right {
                            Circle().stroke(Color(hex: r ? Lu.mint : Lu.coral), style: answerStroke(r ? .right : .wrong, width: 8))
                                .frame(width: face + 6, height: face + 6)
                        }
                    }
                    .answerMark(model.right.map { $0 ? .right : .wrong }, size: 34, inset: 0)
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel("Clock")
                    .accessibilityValue(ctWords(model.time))
                    .accessibilityAdjustableAction { dir in
                        guard !model.task.read, model.phase == .playing else { return }
                        let k = dir == .increment ? 1 : -1
                        if model.task.minuteLocked { model.setHour(model.time / 60 + k) } else { model.nudge(k) }
                    }
                    // each stroke of the bell: a "dong" ring spreading off the face, which shudders
                    .overlay {
                        if model.strike > 0 {
                            CTDong().id(model.strike).frame(width: face, height: face)
                        }
                    }
                    .feelShake(model.strike, amount: 2, degrees: 2.5)
                    .feelAnchor { model.faceAnchor = $0 }
                    .contentShape(Circle())
                    .gesture(dragGesture(face: face), including: model.task.read ? .none : .all)
                    .padding(.top, 88)
                    .modifier(MarketShake(shakes: CGFloat(model.lastMiss)))
                    .animation(.linear(duration: 0.4), value: model.lastMiss)
            }
            .frame(maxWidth: .infinity)
        }
    }

    private func dragGesture(face: CGFloat) -> some Gesture {
        DragGesture(minimumDistance: 0)
            .onChanged { v in
                guard model.phase == .playing, model.stage == .setting, !model.task.read else { return }
                let c = CGPoint(x: face / 2, y: face / 2)
                let dx = v.location.x - c.x, dy = v.location.y - c.y
                var deg = atan2(dx, -dy) * 180 / .pi
                if deg < 0 { deg += 360 }
                if grabbing == nil {
                    let r = hypot(dx, dy) / (face / 2)
                    // Which hand? The one nearest the finger's angle; the inner circle prefers the hour hand.
                    let hourDeg = Double(model.time) / 720 * 360, minDeg = Double(model.time % 60) / 60 * 360
                    func gap(_ a: Double) -> Double { let x = abs(a - deg).truncatingRemainder(dividingBy: 360); return min(x, 360 - x) }
                    if model.task.minuteLocked { grabbing = .hour }
                    else if r < 0.45 { grabbing = gap(minDeg) < 20 && gap(hourDeg) > 30 ? .minute : .hour }
                    else { grabbing = gap(hourDeg) + 15 < gap(minDeg) && r < 0.7 ? .hour : .minute }
                    Haptics.light()
                }
                if grabbing == .minute {
                    model.setMinute(Int((deg / 6).rounded()) % 60)
                } else {
                    let m = Double(model.time % 60)
                    let hour = Int((deg / 30 - m / 60).rounded())
                    model.setHour(hour)
                }
            }
            .onEnded { _ in grabbing = nil }
    }

    /// − notch · RING THE BELL · + notch (the nudges only once the minute hand turns).
    @ViewBuilder private var controls: some View {
        if sideAnswers {
            // Beside the tower: the bell, the nudges under it.
            VStack(spacing: 10) {
                bell
                if !model.task.minuteLocked {
                    HStack(spacing: 10) { nudgeButton(-1); nudgeButton(1) }
                }
            }
        } else {
            HStack(spacing: 8) {
                if !model.task.minuteLocked { nudgeButton(-1) }
                bell
                if !model.task.minuteLocked { nudgeButton(1) }
            }
        }
    }

    private func nudgeButton(_ dir: Int) -> some View {
        Button(action: { model.nudge(dir) }) {
            VStack(spacing: 0) {
                Text(dir < 0 ? "−" : "+").font(luFont(26, .black))
                Text("\(model.task.snap) min").font(luFont(13, .heavy))
            }
            .foregroundStyle(Color(hex: 0x3a2708))
            .frame(width: 62, height: 60)
            .background(RoundedRectangle(cornerRadius: 16).fill(Color(hex: 0xfdf3d7)))
            .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(hex: 0xb96b1e), lineWidth: 3))
            .shadow(color: .black.opacity(0.2), radius: 4, y: 3)
        }
        .buttonStyle(.plain)
        .allowsHitTesting(model.stage == .setting)   // (not .disabled: that faded it see-through)
        .accessibilityLabel(dir < 0 ? "Back \(model.task.snap) minutes" : "On \(model.task.snap) minutes")
    }

    private var bell: some View {
        Button(action: { model.ring() }) {
            // In the narrow side rail (sideways iPad) the bell stands over its words, so "RING THE
            // BELL" fits whole instead of shrinking to "RING THE B…".
            let stack = sideAnswers ? AnyLayout(VStackLayout(spacing: 2)) : AnyLayout(HStackLayout(spacing: 10))
            stack {
                Text("🔔").font(.system(size: 30))
                    .modifier(CTSwing(strikes: model.strike))
                Text("Ring the bell").font(luSerif(model.task.minuteLocked ? 22 : 18, .black)).textCase(.uppercase).tracking(1)
                    .foregroundStyle(Color(hex: 0x3a2708))
                    .lineLimit(1).minimumScaleFactor(0.7)
            }
            .padding(.horizontal, 6).padding(.vertical, sideAnswers ? 6 : 0)
            .frame(maxWidth: .infinity, minHeight: 60)
            .background(RoundedRectangle(cornerRadius: 16).fill(LinearGradient(colors: [Color(hex: Lu.gold), Color(hex: Lu.tangerine)], startPoint: .top, endPoint: .bottom)))
            .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(hex: 0xb96b1e), lineWidth: 3))
            .shadow(color: .black.opacity(0.25), radius: 6, y: 4)
        }
        .buttonStyle(.plain)
        .allowsHitTesting(model.stage == .setting)   // (not .disabled: that faded it see-through)
        // Resting between rounds: greyed but still opaque (at 0.6 opacity the sky's sun showed
        // through the button, a faded "RING THE BELL" over the sun disc).
        .saturation(model.stage == .setting ? 1 : 0.25)
        .brightness(model.stage == .setting ? 0 : 0.08)
    }

    /// The a.m./p.m. switch, with picture cues: breakfast is a.m., bedtime is p.m.
    private var halfSwitch: some View {
        let stack = sideAnswers ? AnyLayout(VStackLayout(spacing: 8)) : AnyLayout(HStackLayout(spacing: 8))
        return stack {
            ForEach(0..<2, id: \.self) { h in
                let on = model.chosenHalf == h
                Button(action: { model.setHalf(h) }) {
                    HStack(spacing: 6) {
                        Text(h == 0 ? "🥣" : "🛏️").font(.system(size: 24))
                        VStack(alignment: .leading, spacing: 0) {
                            Text(h == 0 ? "a.m." : "p.m.").font(luFont(20, .black))
                            Text(h == 0 ? "before noon" : "after noon").font(luFont(13, .heavy)).opacity(0.75)
                        }
                    }
                    .foregroundStyle(Color(hex: on ? Lu.inkDark : 0x5a4a3a))
                    .frame(maxWidth: .infinity, minHeight: 50)
                    .background(RoundedRectangle(cornerRadius: 14).fill(Color(hex: on ? (h == 0 ? 0xffe08a : 0xb9c4f5) : 0xf3ead6)))
                    .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(hex: on ? 0xb96b1e : 0xcbbd9d), lineWidth: on ? 3 : 1.5))
                    .scaleEffect(on ? 1 : 0.96)
                }
                .buttonStyle(.plain)
                .allowsHitTesting(model.stage == .setting)   // (not .disabled: that faded it see-through)
            }
        }
        .animation(.spring(response: 0.25, dampingFraction: 0.7), value: model.chosenHalf)
    }

    /// Read rounds: the times to pick from, two to a row.
    private var choices: some View {
        let t = model.task
        // (One to a row beside the tower on a sideways tablet.)
        let cols = Array(repeating: GridItem(.flexible(), spacing: 10), count: sideAnswers ? 1 : 2)
        return LazyVGrid(columns: cols, spacing: 10) {
            ForEach(Array(t.choices.enumerated()), id: \.offset) { i, c in
                let state: MarketChoiceState = model.picked == nil ? .open
                    : i == t.answer ? .right : i == model.picked ? .wrong : .faded
                MarketChoiceButton(text: c, state: state, height: t.choices.count > 2 ? 58 : 68) { model.pick(i) }
            }
        }
        .id(model.serial)
    }
}

/// The clock face: numbers, minute ticks, and the two hands (with grab knobs).
private struct CTFace: View {
    let time: Int
    let size: CGFloat
    let minuteLocked: Bool
    let grabbing: CTPlay.Hand?
    let labelsHours: Bool
    let fiveMarks: Bool

    var body: some View {
        let r = size / 2
        let hourDeg = Double(time) / 720 * 360
        let minDeg = Double(time % 60) / 60 * 360
        let rim = fiveMarks && !minuteLocked
        ZStack {
            Circle().fill(RadialGradient(colors: [Color(hex: 0xfffaf0), Color(hex: 0xf1e4c8)], center: .center, startRadius: 4, endRadius: r))
                .overlay(Circle().stroke(Color(hex: 0xc9a46a), lineWidth: 6))
            // Minute ticks
            ForEach(0..<60, id: \.self) { i in
                Capsule().fill(Color(hex: 0x4a3a2a).opacity(i % 5 == 0 ? 0.9 : 0.45))
                    .frame(width: i % 5 == 0 ? 4 : 2, height: i % 5 == 0 ? 14 : 8)
                    .offset(y: -r + 14)
                    .rotationEffect(.degrees(Double(i) * 6))
            }
            // Hour numbers, inside the ticks and inside the minute hand's knob.
            ForEach(1...12, id: \.self) { n in
                let a = Double(n) * 30 * .pi / 180
                let rr = r - size * 0.19
                Text("\(n)").font(luSerif(size * (labelsHours ? 0.12 : 0.1), .black))
                    .foregroundStyle(Color(hex: 0x3a2a1a))
                    .position(x: r + sin(a) * rr, y: r - cos(a) * rr)
            }
            // Hour hand
            CTHand(length: r * 0.5, width: 14, color: 0x3a2a1a, knob: grabbing == .hour ? Lu.gold : 0xe0684f)
                .rotationEffect(.degrees(hourDeg))
            // Minute hand
            CTHand(length: r * 0.9, width: 8, color: 0x2a3a4a, knob: grabbing == .minute ? Lu.gold : 0x4fa6cf)
                .rotationEffect(.degrees(minDeg))
                .opacity(minuteLocked ? 0.85 : 1)
            Circle().fill(Color(hex: 0xc9a46a)).frame(width: 18, height: 18)
        }
        .frame(width: size, height: size)
        // The dark bezel. While learning 5-minute times it is wide and carries the minute numbers,
        // outside the dial, where no hand or hour number can cover them.
        .background(
            ZStack {
                Circle().fill(Color(hex: 0x4a3a2a))
                if rim {
                    ForEach(0..<12, id: \.self) { i in
                        let a = Double(i) * 30 * .pi / 180
                        Text(String(format: "%02d", i * 5)).font(luFont(13, .heavy)).foregroundStyle(Color(hex: 0xf8e6b8))
                            .offset(x: sin(a) * (r + 12), y: -cos(a) * (r + 12))
                    }
                }
            }
            .frame(width: size + (rim ? 44 : 18), height: size + (rim ? 44 : 18))
        )
        .animation(.spring(response: 0.25, dampingFraction: 0.8), value: time)
    }
}

/// A clock hand pointing up from the centre, with a round grab knob at its tip (out past the
/// hour numbers for the long hand, so it never hides one). The view is
/// twice the hand's length tall, so rotating it about its centre turns the hand about the dial's.
private struct CTHand: View {
    let length: CGFloat, width: CGFloat
    let color: UInt, knob: UInt
    var body: some View {
        VStack(spacing: 0) {
            ZStack(alignment: .top) {
                Capsule().fill(Color(hex: color)).frame(width: width, height: length + width / 2)
                Circle().fill(Color(hex: knob)).frame(width: width * 2.4, height: width * 2.4)
                    .overlay(Circle().stroke(Color.white, lineWidth: 2))
            }
            .frame(height: length, alignment: .top)
            Color.clear.frame(height: length)
        }
        .frame(width: width * 2.4)
    }
}

private struct CTRoof: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.maxY)); p.addLine(to: CGPoint(x: r.midX, y: r.minY))
        p.addLine(to: CGPoint(x: r.maxX, y: r.maxY)); p.closeSubpath()
        return p
    }
}

/// Staggered stone courses.
private struct CTBricks: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        let rowH: CGFloat = 22, brickW: CGFloat = 44
        var y = r.minY + rowH, row = 0
        while y < r.maxY {
            p.move(to: CGPoint(x: r.minX, y: y)); p.addLine(to: CGPoint(x: r.maxX, y: y))
            var x = r.minX + (row % 2 == 0 ? brickW / 2 : 0)
            while x < r.maxX { p.move(to: CGPoint(x: x, y: y - rowH)); p.addLine(to: CGPoint(x: x, y: y)); x += brickW }
            y += rowH; row += 1
        }
        return p
    }
}
