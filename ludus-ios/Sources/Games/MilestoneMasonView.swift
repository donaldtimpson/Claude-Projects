import SwiftUI

// MARK: - Milestone Mason (Forum · History · Roman numerals)
//
// The Romans lined their roads with stone milestones, each carved with how many miles it was to
// Rome. You are the mason, and the road brings four kinds of job:
//   • CARVE — a traveller tells you a number and you carve it, tapping stone letters (I V X L C D M)
//     onto the blank milestone, then strike DONE. Early on the number comes as a picture: pebbles,
//     a ✋ for every five and 🙌 for every ten, so V and X are hands you can see;
//   • READ — a finished stone: "XLVII — how many miles?" Tap the number;
//   • FIX — a careless apprentice cut one wrong letter. Tap it, then tap the letter it should be;
//   • ADD (top) — two stones, XIV + IX: carve the total on a third.
// A right stone gets its letters painted red (the Romans really painted them) and the traveller
// cheers "Gratias!"; a wrong one shows the right numeral and how it adds up (X + IV = 10 + 4).
// History, honestly: Romans often wrote 4 as IIII and 9 as VIIII (the Colosseum's gate 44 reads
// XLIIII). So a stone carved that way is ACCEPTED as right, with the note that today we write IV.
// Other spellings that add up get a gentle no-heart nudge (VV for 10; IIX for 8, which Romans
// used only rarely — XIIX = 18 is attested, e.g. "LEG XIIX" on the Caelius cenotaph).
//
// Difficulty runs on `d` (GameKit):
//   • the numbers — tier([1, 2.2, 3.4, 5, 6.8]): counting-size numbers that ADD (2, 6, 7, 11, 15, 20 —
//     I, V and X from the start, no long runs of I) → one-before (4, 9, 14, 19) → 10–39 → 40–100
//     (L, C) → years AD on a dedication stone (D, M: AD 79 Vesuvius … this year);
//   • the job — reading from the start (30%), fixing from d≈3.6, adding from d≈7.4;
//   • help fades: the counting picture (gone by ~3.6), the live "= 7" read-out (gone by ~6);
//   • from d≈4.5 the traveller is walking up the road — finish before he arrives (35 s → 12 s).
//     He sets off only once the order has been spoken (the clock never runs during directions);
//     each new job kind gets ~1 level of calm before it is timed.

// MARK: Numerals

private let mmSymbols: [(Character, Int)] = [("I", 1), ("V", 5), ("X", 10), ("L", 50), ("C", 100), ("D", 500), ("M", 1000)]
private let mmTable: [(Int, String)] = [(1000, "M"), (900, "CM"), (500, "D"), (400, "CD"), (100, "C"), (90, "XC"),
                                        (50, "L"), (40, "XL"), (10, "X"), (9, "IX"), (5, "V"), (4, "IV"), (1, "I")]

/// The standard (modern) way to write n (1…3999).
func romanStandard(_ n: Int) -> String {
    var v = n, s = ""
    for (val, sym) in mmTable { while v >= val { s += sym; v -= val } }
    return s
}

/// Every spelling of n a Roman mason really used: the standard one, plus the additive IIII / VIIII
/// (and XXXX, LXXXX, CCCC, DCCCC) in any place — so XLIIII (the Colosseum's gate 44) counts.
private func romanAccepted(_ n: Int) -> Set<String> {
    let places: [(Int, Character, Character, Character)] = [(100, "C", "D", "M"), (10, "X", "L", "C"), (1, "I", "V", "X")]
    var outs: [String] = [String(repeating: "M", count: n / 1000)]
    for (p, one, five, _) in places {
        let digit = (n / p) % 10
        let std = romanStandard(digit * p)
        var opts = [std]
        if digit == 4 { opts.append(String(repeating: one, count: 4)) }
        if digit == 9 { opts.append(String(five) + String(repeating: one, count: 4)) }
        outs = outs.flatMap { o in opts.map { o + $0 } }
    }
    return Set(outs)
}

/// What a carving is worth, read the Roman way (a smaller letter before a bigger one subtracts).
private func romanValue(_ s: [Character]) -> Int {
    let vals = s.compactMap { c in mmSymbols.first { $0.0 == c }?.1 }
    var total = 0
    for (i, v) in vals.enumerated() {
        if i + 1 < vals.count && v < vals[i + 1] { total -= v } else { total += v }
    }
    return total
}

/// The value if every letter is simply added (the classic misreading of XLVII as 67).
private func romanAddAll(_ s: String) -> Int {
    s.compactMap { c in mmSymbols.first { $0.0 == c }?.1 }.reduce(0, +)
}

/// The standard numeral split into its parts with their values: XIV → [("X",10), ("IV",4)].
private func romanParts(_ n: Int) -> [(String, Int)] {
    var v = n, out: [(String, Int)] = []
    for (val, sym) in mmTable { while v >= val { out.append((sym, val)); v -= val } }
    // Merge runs of the same part (X, X → XX 20) so the sum reads simply.
    var merged: [(String, Int)] = []
    for p in out {
        if let last = merged.last, last.0.first == p.0.first, p.0.count == 1, last.0.allSatisfy({ $0 == p.0.first }) {
            merged[merged.count - 1] = (last.0 + p.0, last.1 + p.1)
        } else { merged.append(p) }
    }
    return merged
}

/// Letters spelled out for the voice: "X I V".
private func mmSay(_ s: String) -> String { s.map(String.init).joined(separator: " ") }

// MARK: Orders

/// A year worth carving (all AD; checked against standard references).
private let mmYears: [(Int, String, String)] = [
    (79, "🌋", "Vesuvius buries Pompeii"),
    (80, "🏟️", "The Colosseum opens"),
    (117, "🦅", "The Roman Empire at its biggest"),
    (122, "🧱", "Hadrian's Wall is begun"),
    (476, "🏛️", "The last emperor of the West loses his throne"),
    (1066, "⚔️", "The Battle of Hastings"),
    (1215, "📜", "Magna Carta is sealed"),
    (1492, "⛵️", "Columbus crosses the Atlantic"),
    (1620, "🚢", "The Mayflower sails"),
    (1776, "🦅", "The Declaration of Independence"),
    (1903, "✈️", "The first airplane flight"),
    (1912, "🧊", "The Titanic sinks"),
    (1969, "🌕", "People walk on the Moon"),
    (2000, "🎆", "The whole world parties for the year 2000"),
]

private enum MMKind { case carve, read, fix, sum }

private struct MMOrder {
    var kind: MMKind = .carve
    let n: Int
    var year: (String, String)?      // (emoji, what happened) for a year stone
    var dots: Bool = false           // show the counting picture
    var live: Bool = false           // show the "= n" read-out while carving
    var limit: Double = 0            // seconds before the traveller arrives (0 = no rush)
    var choices: [Int] = []          // read: the numbers to tap
    var faulty: [Character] = []     // fix: the apprentice's carving
    var wrongAt = 0                  // fix: the bad letter
    var sum: (Int, Int)?             // add: the two stones
    var answer: String { romanStandard(n) }
}

/// Generators kept free of the model so the self-check can brute-force them.
private enum MMGen {
    /// The apprentice's stone: the standard numeral with ONE letter swapped for another bench
    /// letter so that it's a real numeral (standard, or a form Romans used) worth something else
    /// — never a non-numeral like VX or IIV. Nil if no such swap exists.
    static func fix(_ n: Int, letters: [Character]) -> ([Character], Int)? {
        let ans = Array(romanStandard(n))
        var options: [([Character], Int)] = []
        for p in ans.indices {
            for c in letters where c != ans[p] {
                var f = ans; f[p] = c
                let v = romanValue(f)
                if v != n && v > 0 && romanAccepted(v).contains(String(f)) { options.append((f, p)) }
            }
        }
        return options.dicePick()
    }

    /// Number choices for a reading round: the classic misreadings first (adding every letter:
    /// XLVII → 67), then near misses (±1, ±5, ±10…). `far` keeps them clearly apart for little ones.
    static func readChoices(_ n: Int, count: Int, far: Bool, year: Bool) -> [Int] {
        let s = romanStandard(n)
        var cands: [Int] = []
        let add = romanAddAll(s)
        if add != n { cands.append(add) }
        let steps = year ? [10, -10, 100, -100, 50, -50, 1, -1] : (far ? [5, -5, 10, -10, 4, -4, 3, -3]
                                                                      : [1, -1, 5, -5, 10, -10, 2, -2, 50, -50])
        cands += steps.diceShuffled().map { n + $0 }
        var picks: [Int] = []
        for c in cands where c > 0 && c <= 3999 && c != n && !picks.contains(c) && (!far || abs(c - n) >= 3) {
            picks.append(c)
            if picks.count == count - 1 { break }
        }
        return (picks + [n]).diceShuffled()
    }

    #if DEBUG
    static func selfCheck() {
        var problems: [String] = []
        for n in 1...3999 {
            if romanValue(Array(romanStandard(n))) != n { problems.append("std \(n)") }
            for a in romanAccepted(n) where romanValue(Array(a)) != n && romanAddAll(a) != n { problems.append("acc \(n) \(a)") }
            if !romanAccepted(n).contains(romanStandard(n)) { problems.append("acc-std \(n)") }
        }
        // Spot facts: the Colosseum's XLIIII, IIII and VIIII are accepted; IIX, VV are not.
        if !romanAccepted(44).contains("XLIIII") || !romanAccepted(4).contains("IIII") || !romanAccepted(9).contains("VIIII")
            || romanAccepted(8).contains("IIX") || romanAccepted(10).contains("VV") { problems.append("accepted forms") }
        let allLetters = mmSymbols.map(\.0)
        var fixes = 0
        for n in 2...2100 {
            for k in [3, 5, 7] {
                let letters = Array(allLetters.prefix(k))
                guard romanStandard(n).allSatisfy({ letters.contains($0) }),
                      let (f, p) = fix(n, letters: letters) else { continue }
                fixes += 1
                // Exactly one (place, letter) repair gives an accepted spelling of n.
                var repairs = 0
                for q in f.indices { for c in letters where c != f[q] {
                    var g = f; g[q] = c
                    if romanAccepted(n).contains(String(g)) { repairs += 1; if q != p { problems.append("fix2 \(n) \(String(f))") } }
                } }
                if repairs != 1 { problems.append("fix \(n) \(String(f)) repairs=\(repairs)") }
                if !romanAccepted(romanValue(f)).contains(String(f)) { problems.append("fix not a numeral \(n) \(String(f))") }
            }
        }
        for n in 1...2100 {
            for c in 2...4 {
                let ch = readChoices(n, count: c, far: n < 21, year: n > 400)
                if Set(ch).count != ch.count || ch.filter({ $0 == n }).count != 1 || ch.count < 2 { problems.append("read \(n) \(ch)") }
            }
        }
        print("MM-SELFCHECK fixes=\(fixes) problems=\(problems.count) \(problems.prefix(6))"); fflush(stdout)
    }
    #endif
}

// MARK: Model

@MainActor
private final class MasonModel: ArcadeModel {
    enum Stage: Equatable { case carving, right, wrong, hint }

    @Published var order = MMOrder(n: 2, dots: true, live: true)
    @Published var carved: [Character] = []
    @Published var stage: Stage = .carving
    @Published var roundNo = 0
    @Published var strikes = 0                   // bumps on every chisel strike (mason swings)
    @Published var deadline: Date?
    @Published var symbolsShown = 3
    @Published var picked: Int?                  // read: the number tapped; fix: the letter chosen
    @Published var oldWay = false                // the stone was carved the Roman way (IIII)

    init() {
        super.init(key: GameID.milestone.rawValue)
        #if DEBUG
        if ProcessInfo.processInfo.environment["LUDUS_SELFCHECK"] != nil { MMGen.selfCheck() }
        #endif
    }

    override func onBegin() { next() }

    var value: Int { romanValue(carved) }
    /// Counting help for little ones: ✋ and 🙌 labels on V and X.
    var hands: Bool { d < 3.4 }

    func next() {
        // The new stone replaces the old one outright (no cross-fade of old letters or numbers).
        var t = Transaction(); t.disablesAnimations = true
        withTransaction(t) {
            order = makeOrder()
            order.limit *= timeScale        // Relaxed timing: the traveller walks 1.5× slower
            carved = order.kind == .fix ? order.faulty : (order.kind == .read ? Array(order.answer) : [])
            stage = .carving
            picked = nil; oldWay = false
            roundNo += 1
        }
        deadline = nil
        // The traveller waits at the far end of the road until the order has been said.
        let round = roundNo
        forumAfter(self, 0.3, round: { $0.roundNo }) { m in
            m.sayOrder { [weak m] in
                guard let m, m.roundNo == round, m.phase == .playing else { return }
                m.startClock()
            }
        }
    }

    private func startClock() {
        guard order.limit > 0, stage == .carving || stage == .hint, deadline == nil else { return }
        deadline = Date().addingTimeInterval(order.limit)
        forumAfter(self, order.limit, round: { $0.roundNo }) { m in
            if m.stage == .carving || m.stage == .hint { m.timeUp() }
        }
    }

    func sayOrder(then done: (() -> Void)? = nil) {
        let o = order
        switch o.kind {
        case .carve:
            if let y = o.year { LibraryVoice.say("Carve the year \(o.n). \(y.1).", then: done) }
            else { LibraryVoice.say(o.n == 1 ? "Carve one mile!" : "Carve \(o.n) miles!", then: done) }
        case .read:
            LibraryVoice.say(o.year != nil ? "What year does this stone say?" : "How many miles does this stone say?", then: done)
        case .fix:
            LibraryVoice.say("This stone should say \(o.n). One letter is wrong. Tap it, then tap the right letter!", then: done)
        case .sum:
            LibraryVoice.say("Add the two stones. Carve the total!", then: done)
        }
    }

    private func makeOrder() -> MMOrder {
        let r = tier([1, 2.2, 3.4, 5, 6.8])
        let letters = mmSymbols.prefix(d < 5 ? 3 : d < 6.8 ? 5 : 7).map(\.0)
        var n = 2
        var year: (String, String)?
        switch r {
        case 0: n = [2, 3, 5, 6, 7, 8, 10, 11, 12, 15, 16, 20].dicePick()!
        case 1: n = [4, 9, 14, 19, 4, 9].dicePick()!
        case 2: n = LudusDice.int(10...rampInt(29, 39, from: 3.4, to: 5))
        case 3: n = LudusDice.int(40...rampInt(60, 100, from: 5, to: 6.5))
        default:
            if chance(0.5, from: 7.5, to: 10) {
                n = LudusDice.int(1000...2025)
                year = ("🏛️", "A cornerstone for a new building")
            } else if LudusDice.unit() < 0.12 {
                n = Calendar.current.component(.year, from: Date())
                year = ("🎂", "This year — now!")
            } else {
                let y = mmYears.dicePick()!
                n = y.0; year = (y.1, y.2)
            }
        }
        if n == order.n && year == nil { n = n == 2 ? 3 : n - 1 }       // never the same number twice running
        let rush = ramp(35, 12, from: 4.5, to: 10)
        let dots = n <= 20 && !chance(1, from: 2.4, to: 3.6)
        let live = !chance(1, from: 3.6, to: 6)

        // Add (top): two stones, carve the total.
        if chance(0.35, from: 7.4, to: 9) {
            let total = LudusDice.int(12...rampInt(60, 150, from: 7.4, to: 10))
            let a = LudusDice.int(4...(total - 4))
            let limit = d >= 8.4 ? rush + 6 + Double(romanStandard(total).count) * 0.8 : 0
            return MMOrder(kind: .sum, n: total, limit: limit, sum: (a, total - a))
        }
        // Fix the apprentice's stone.
        if romanStandard(n).count >= 2 && chance(0.3, from: 3.6, to: 5),
           let (f, p) = MMGen.fix(n, letters: Array(letters)) {
            let limit = d >= 5.5 ? rush : 0
            return MMOrder(kind: .fix, n: n, year: year, live: live, limit: limit, faulty: f, wrongAt: p)
        }
        // Read a finished stone.
        if LudusDice.unit() < 0.3 {
            let limit = d >= 4.5 && (year == nil || d >= 7.6) ? rush * 0.7 : 0
            return MMOrder(kind: .read, n: n, year: year, dots: false, limit: limit,
                           choices: MMGen.readChoices(n, count: rampInt(2, 4, to: 3.5), far: d < 2.2 && n < 21, year: year != nil))
        }
        let limit = d >= 4.5 && (year == nil || d >= 7.6) ? rush + Double(romanStandard(n).count) * 0.8 : 0
        return MMOrder(kind: .carve, n: n, year: year, dots: dots, live: live, limit: limit)
    }

    /// Letters on the bench: everything this difficulty uses (never just the ones this answer needs).
    var benchLetters: [(Character, Int)] {
        let rank = d < 5 ? 3 : d < 6.8 ? 5 : 7
        let need = (order.answer + String(order.faulty)).compactMap { c in mmSymbols.firstIndex { $0.0 == c } }.max() ?? 0
        return Array(mmSymbols.prefix(max(rank, need + 1)))
    }

    // Input — taps and the bot both come through here.
    var accepting: Bool { phase == .playing && (stage == .carving || stage == .hint) }

    func carve(_ c: Character) {
        guard accepting else { return }
        if order.kind == .fix {
            guard let p = picked else { return }
            carved[p] = c
            strikes += 1
            Sfx.play(.thud, volume: 0.7)
            if c == Array(order.answer)[p] { win() } else { fail(reason: "Out of hearts!") }
            return
        }
        guard order.kind != .read, carved.count < 16 else { return }
        stage = .carving
        carved.append(c)
        strikes += 1
        Sfx.play(.thud, volume: 0.7)
        Haptics.tap(0.55)
    }

    func undo() {
        guard accepting, order.kind == .carve || order.kind == .sum, !carved.isEmpty else { return }
        stage = .carving
        carved.removeLast()
        Sfx.play(.whoosh, volume: 0.5)
        Haptics.light()
    }

    func done() {
        guard accepting, order.kind == .carve || order.kind == .sum, !carved.isEmpty else { return }
        let s = String(carved)
        if s == order.answer {
            win()
        } else if romanAccepted(order.n).contains(s) {
            // IIII for 4: how Romans often really carved it — right, with today's form shown.
            oldWay = true
            win()
        } else if value == order.n {
            // Right amount, but not the way we carve it (VV for 10, IIX for 8): no heart, just a nudge.
            stage = .hint
            LibraryVoice.say("That makes \(order.n), but we carve it \(mmSay(order.answer)).")
            Sfx.play(.tick)
            Haptics.light()
        } else {
            fail(reason: "Out of hearts!")
        }
    }

    /// Reading: tap a number.
    func pick(_ v: Int) {
        guard accepting, order.kind == .read else { return }
        picked = v
        if v == order.n { win() } else { fail(reason: "Out of hearts!") }
    }

    /// Fixing: tap a letter on the stone.
    func tapLetter(_ i: Int) {
        guard accepting, order.kind == .fix, picked == nil else { return }
        if i == order.wrongAt {
            picked = i
            Sfx.play(.pop, volume: 0.6)
            Haptics.light()
        } else {
            picked = i
            fail(reason: "Out of hearts!")
        }
    }

    private func win() {
        stage = .right
        deadline = nil
        if order.kind != .read { carved = oldWay ? carved : Array(order.answer) }
        hit(points: 1 + order.answer.count / 3 + (order.kind == .sum ? 1 : 0))
        Sfx.play(.coin)
        if oldWay {
            LibraryVoice.say("Gratias! Romans often carved it that way. Today we write \(mmSay(order.answer)).")
        } else {
            LibraryVoice.say(order.kind == .read ? "Yes! \(order.n). Gratias!" : "Gratias!")
        }
        forumAfter(self, oldWay ? 3.2 : 1.9, round: { $0.roundNo }) { $0.next() }
    }

    private func timeUp() { fail(reason: "The traveler walked on!") }

    private func fail(reason: String) {
        stage = .wrong
        deadline = nil
        let last = miss(reason: reason, delay: 3.2)
        LibraryVoice.say("\(order.n) is \(mmSay(order.answer))")
        if !last { forumAfter(self, 3.4, round: { $0.roundNo }) { $0.next() } }
    }

    /// One decision per stone (not per tap): a wrong stone makes exactly ONE slip — a wrong number,
    /// a wrong letter tapped or carved in its place, or a wrong letter carved at a random point of
    /// the stone and struck DONE — and every other tap is right.
    private var botFor = -1, botGood = true, botSlipAt = 0, botSlipTap = false
    override func botAct(correct: Bool) {
        guard accepting else { return }
        let ans = Array(order.answer)
        let letters = benchLetters.map(\.0)
        if botFor != roundNo {
            botFor = roundNo; botGood = correct
            botSlipAt = LudusDice.botInt(0...ans.count)      // carve: where the wrong letter goes (count = an extra one)
            botSlipTap = LudusDice.botCoin()                       // fix: the wrong letter tapped, or the wrong one carved
        }
        switch order.kind {
        case .read:
            pick(botGood ? order.n : order.choices.filter { $0 != order.n }.botPick()!)
        case .fix:
            if let p = picked {
                carve(botGood ? ans[p] : (letters.filter { $0 != ans[p] && $0 != order.faulty[p] }.botPick() ?? "I"))
            } else {
                let others = order.faulty.indices.filter { $0 != order.wrongAt }
                tapLetter(botGood || !botSlipTap || others.isEmpty ? order.wrongAt : others.botPick()!)
            }
        case .carve, .sum:
            // One tap per act, like a child. A wrong stone carves one wrong letter (never one that
            // still makes the number — that's a hint, not a miss) and strikes DONE on it.
            let onTrack = Array(ans.prefix(carved.count)) == carved
            if onTrack && carved.count < ans.count && (botGood || carved.count < botSlipAt) {
                carve(ans[carved.count])
            } else if onTrack && botGood {
                done()
            } else if onTrack {
                let n = order.n, ok = romanAccepted(n)
                let slips = letters.filter { c in
                    let s = carved + [c]
                    return (carved.count >= ans.count || c != ans[carved.count]) && romanValue(s) != n && !ok.contains(String(s))
                }
                carve(slips.botPick() ?? "I")
            } else {
                if botGood { undo() } else { done() }
            }
        }
    }
}

// MARK: View

struct MilestoneMasonView: View {
    let onClose: () -> Void
    @StateObject private var model = MasonModel()

    var body: some View {
        ArcadeShell(model: model, spec: GameID.milestone.spec!, accent: Lu.coral,
                    onClose: { LibraryVoice.stop(); onClose() },
                    backdrop: { MMRoadScene() }) {
            MMPlay(model: model)
        }
        .onDisappear { LibraryVoice.stop() }
    }
}

private struct MMPlay: View {
    @ObservedObject var model: MasonModel

    var body: some View {
        VStack(spacing: 6) {
            HUDSpace(58)
            MMOrderBubble(model: model)
            GeometryReader { g in
                MMYard(model: model, size: g.size)
            }
            Group {
                if model.order.kind == .read { MMChoices(model: model) } else { MMBench(model: model) }
            }
            .id(model.roundNo)
            .transition(.identity)
        }
        .padding(.horizontal, 14).padding(.bottom, 6)
    }
}

/// The traveller's request: the number (as a counting picture early on), a stone to read, a stone
/// to fix, two stones to add, or a year and its event.
private struct MMOrderBubble: View {
    @ObservedObject var model: MasonModel

    var body: some View {
        let o = model.order
        ForumBubble(fill: 0xfdf6e3, tailX: 0.82) {
            HStack(spacing: 12) {
                content(o)
                Spacer(minLength: 0)
                LibrarySpeakerButton(size: 44) { model.sayOrder() }
            }
        }
        .frame(minHeight: 84)
        .id(model.roundNo)
        .transition(.identity)
    }

    private func label(_ s: String) -> some View {
        Text(s).font(luFont(12, .heavy)).tracking(1.4).foregroundStyle(Color(hex: 0x8a6a3a))
    }

    @ViewBuilder private func content(_ o: MMOrder) -> some View {
        switch o.kind {
        case .read:
            VStack(alignment: .leading, spacing: 2) {
                label(o.year != nil ? "WHAT YEAR?" : "HOW FAR TO ROME?")
                Text(o.year != nil ? "Read the stone!" : "Read the stone — how many miles?")
                    .font(luSerif(22, .black)).foregroundStyle(Color(hex: Lu.inkDark))
                    .lineLimit(2).minimumScaleFactor(0.7)
            }
        case .fix:
            VStack(alignment: .leading, spacing: 2) {
                label("FIX THE CARVING")
                HStack(alignment: .firstTextBaseline, spacing: 6) {
                    Text("Should say").font(luFont(16, .heavy)).foregroundStyle(Color(hex: 0x5a4a3a))
                    Text(verbatim: o.year != nil ? "AD \(o.n)" : "\(o.n)").font(luSerif(34, .black)).foregroundStyle(Color(hex: Lu.inkDark))
                }
                Text(model.picked == nil ? "Tap the wrong letter" : "Now tap the right letter")
                    .font(luFont(13, .bold)).foregroundStyle(Color(hex: 0x8a2a1a))
            }
        case .sum:
            VStack(alignment: .leading, spacing: 2) {
                label("ADD THE TWO STONES")
                HStack(alignment: .firstTextBaseline, spacing: 6) {
                    if let s = o.sum {
                        Text(verbatim: "\(romanStandard(s.0)) + \(romanStandard(s.1))").font(luSerif(30, .black))
                            .foregroundStyle(Color(hex: Lu.inkDark)).lineLimit(1).minimumScaleFactor(0.7)
                    }
                    Text("miles").font(luFont(16, .heavy)).foregroundStyle(Color(hex: 0x5a4a3a))
                }
                Text("Carve the total").font(luFont(13, .bold)).foregroundStyle(Color(hex: 0x6a5a48))
            }
        case .carve:
            if let y = o.year {
                Text(y.0).font(.system(size: 40))
                VStack(alignment: .leading, spacing: 1) {
                    label("CARVE THE YEAR")
                    Text(verbatim: "AD \(o.n)").font(luSerif(30, .black)).foregroundStyle(Color(hex: Lu.inkDark))
                    Text(y.1).font(luFont(14, .bold)).foregroundStyle(Color(hex: 0x5a4a3a))
                        .lineLimit(2).minimumScaleFactor(0.7)
                }
            } else {
                VStack(alignment: .leading, spacing: 2) {
                    label("HOW FAR TO ROME?")
                    HStack(alignment: .firstTextBaseline, spacing: 6) {
                        Text(verbatim: "\(o.n)").font(luSerif(40, .black)).foregroundStyle(Color(hex: Lu.inkDark))
                        Text(o.n == 1 ? "mile" : "miles").font(luFont(18, .heavy)).foregroundStyle(Color(hex: 0x5a4a3a))
                    }
                }
                if o.dots { MMCount(n: o.n, lit: min(o.n, model.value)) }
            }
        }
    }
}

/// A number as a picture you can count: 🙌 for each ten, ✋ for each five, a pebble for each one —
/// the same chunks X, V and I carve. Each lights gold as the carving reaches it.
private struct MMCount: View {
    let n: Int
    let lit: Int
    var compact = false

    var body: some View {
        let tens = n / 10, fives = (n % 10) / 5, ones = n % 5
        let chunks: [(String?, Int)] = Array(repeating: ("🙌", 10), count: tens) + Array(repeating: ("✋", 5), count: fives)
            + Array(repeating: (nil, 1), count: ones)
        var running = 0
        let ends = chunks.map { c -> Int in running += c.1; return running }
        let big: CGFloat = compact ? 22 : (chunks.count <= 4 ? 30 : 24)
        return HStack(spacing: 3) {
            ForEach(Array(chunks.enumerated()), id: \.offset) { i, c in
                let on = lit >= ends[i]
                Group {
                    if let e = c.0 {
                        Text(e).font(.system(size: big))
                            .padding(2)
                            .background(Circle().fill(Color(hex: on ? Lu.gold : 0xe8dcc0)))
                    } else {
                        Circle().fill(Color(hex: on ? Lu.gold : 0xb9ad98))
                            .overlay(Circle().stroke(Color(hex: 0x6a5a48), lineWidth: 1.5))
                            .frame(width: big * 0.62, height: big * 0.62)
                    }
                }
                .scaleEffect(on ? 1.1 : 1)
            }
        }
        .animation(.spring(response: 0.25, dampingFraction: 0.5), value: lit)
    }
}

/// The work yard: the mason, the milestone, and the traveller on the road.
private struct MMYard: View {
    @ObservedObject var model: MasonModel
    let size: CGSize
    @State private var swing = false
    @State private var shakes: CGFloat = 0

    var body: some View {
        let stoneH = min(size.height * 0.94, 330)
        let stoneW = min(stoneH * 0.6, size.width * 0.5)
        ZStack {
            // The traveller: walks up the road while there's a rush, otherwise waits by the stone.
            traveller
            MMStone(model: model, width: stoneW, height: stoneH)
                .modifier(ForumShake(amount: 8, shakes: shakes))
                .position(x: size.width * 0.5, y: size.height - stoneH / 2)
            // The mason with his mallet, left of the stone.
            ZStack(alignment: .topTrailing) {
                ForumPerson(mood: masonMood, hat: .cap, tunic: 0x6f8f4e, skin: 0xe6b48a, size: 140, beard: true, lookX: 1)
                MMMallet()
                    .rotationEffect(.degrees(swing ? 35 : -30), anchor: .bottomLeading)
                    .offset(x: 16, y: 54)
            }
            .position(x: size.width * 0.5 - stoneW / 2 - 34, y: size.height - 72)
        }
        .onChange(of: model.strikes) { _ in
            withAnimation(.easeIn(duration: 0.08)) { swing = true }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.1) { withAnimation(.spring(response: 0.25, dampingFraction: 0.5)) { swing = false } }
        }
        .onChange(of: model.stage) { s in
            if s == .wrong || s == .hint { withAnimation(.linear(duration: 0.45)) { shakes += 1 } }
        }
    }

    private var masonMood: ForumPerson.Mood {
        switch model.stage {
        case .right: return .cheer
        case .wrong: return .oops
        case .hint: return .think
        case .carving: return model.order.kind == .fix || model.order.kind == .read ? .think : .idle
        }
    }

    private var traveller: some View {
        let mood: ForumPerson.Mood = model.stage == .right ? .cheer : (model.stage == .wrong ? .oops : .talk)
        let near = CGPoint(x: size.width * 0.5 + min(size.height * 0.94, 330) * 0.3 + 40, y: size.height - 72)
        return TimelineView(.animation(minimumInterval: 1 / 20, paused: model.deadline == nil || model.phase != .playing)) { tl in
            let t: CGFloat = {
                guard model.order.limit > 0 else { return 1 }
                guard let dl = model.deadline else {
                    // Rush round, order still being spoken: he waits far up the road.
                    return model.stage == .carving || model.stage == .hint ? 0 : 1
                }
                return CGFloat(1 - max(0, dl.timeIntervalSince(tl.date)) / model.order.limit)
            }()
            let far = CGPoint(x: size.width * 0.86, y: size.height * 0.08)
            let x = far.x + (near.x - far.x) * t, y = far.y + (near.y - far.y) * t
            let walking = model.deadline != nil
            let step = walking ? sin(tl.date.timeIntervalSinceReferenceDate * 9) : 0
            ForumPerson(mood: mood, hat: model.order.year == nil ? .hood : .laurel,
                        tunic: model.order.year == nil ? 0x4f7fb0 : 0xf2ead8, skin: 0xd9a27a, size: 140, lookX: -1)
                .scaleEffect(0.45 + 0.55 * t)
                .rotationEffect(.degrees(step * 4))
                .offset(y: CGFloat(abs(step)) * -3)
                .position(x: x, y: y)
                .opacity(model.phase == .playing ? 1 : 0)
        }
        .offset(y: model.stage == .right && !LudusMotion.reduced ? -10 : 0)
        .animation(.spring(response: 0.3, dampingFraction: 0.4), value: model.stage)
    }
}

/// The milestone: a stone column on a plinth with ROMA … M·P around the carving (or ANNO …
/// DOMINI on a year stone). Letters are cut dark, then painted red when the stone is right.
private struct MMStone: View {
    @ObservedObject var model: MasonModel
    let width: CGFloat, height: CGFloat

    var body: some View {
        let o = model.order
        let showAnswer = model.stage == .wrong
        let text = showAnswer ? o.answer : String(model.carved)
        let painted = model.stage == .right || showAnswer
        let fontSize = min(width * 0.36, (width * 0.9) / CGFloat(max(3, text.count)) * 1.55)
        ZStack {
            // Plinth.
            RoundedRectangle(cornerRadius: 6)
                .fill(LinearGradient(colors: [Color(hex: 0xb7ae9c), Color(hex: 0x8e8574)], startPoint: .top, endPoint: .bottom))
                .frame(width: width * 1.18, height: height * 0.1)
                .offset(y: height * 0.45)
            // Column, shaded round.
            RoundedRectangle(cornerRadius: width * 0.16)
                .fill(LinearGradient(colors: [Color(hex: 0xa59d8c), Color(hex: 0xe9e2d2), Color(hex: 0xd6cdb9), Color(hex: 0x948b7a)],
                                     startPoint: .leading, endPoint: .trailing))
                .frame(width: width, height: height * 0.9)
                .offset(y: -height * 0.04)
            // Weathering speckles.
            ForEach(0..<14, id: \.self) { i in
                Circle().fill(Color(hex: 0x7d7566).opacity(0.25))
                    .frame(width: CGFloat(3 + (i * 7) % 5))
                    .offset(x: width * (CGFloat((i * 37) % 80) / 100 - 0.4), y: height * (CGFloat((i * 53) % 84) / 100 - 0.46))
            }
            VStack(spacing: height * 0.02) {
                Text(o.year == nil ? "ROMA" : "ANNO").font(luSerif(width * 0.17, .black)).tracking(3)
                    .foregroundStyle(Color(hex: 0x6a6153))
                Rectangle().fill(Color(hex: 0x8a8170)).frame(width: width * 0.7, height: 2)
                ZStack {
                    if text.isEmpty {
                        Text("?").font(luSerif(width * 0.3, .black)).foregroundStyle(Color(hex: 0x8a8170).opacity(0.5))
                    }
                    MMCarving(text: text, painted: painted, fontSize: o.kind == .fix ? fontSize * 0.82 : fontSize,
                              tappable: o.kind == .fix && model.stage == .carving && model.picked == nil,
                              marked: o.kind == .fix && model.stage != .right ? (showAnswer ? o.wrongAt : model.picked) : nil,
                              markGood: showAnswer,
                              cutIn: o.kind == .carve || o.kind == .sum) { model.tapLetter($0) }
                        .frame(width: width * 0.94)
                        .id(model.roundNo)          // fresh letters each stone (no red paint fading over)
                        .transition(.identity)      // …and the old stone's letters don't ghost over the new
                }
                .frame(height: height * 0.3)
                Rectangle().fill(Color(hex: 0x8a8170)).frame(width: width * 0.7, height: 2)
                Text(o.year == nil ? "M · P" : "DOMINI").font(luSerif(width * 0.13, .black)).tracking(2)
                    .foregroundStyle(Color(hex: 0x6a6153))
                // The read-out's slot is always there, empty or not: an empty read-out (a fresh stone,
                // nothing carved yet) was dropped from the stack, which then re-centred ~25 pt lower —
                // the inscription jumped down and the hint hand landed on M · P.
                ZStack {
                    Color.clear.frame(width: 1)
                    readout
                        .frame(maxWidth: width * 0.92)      // stay on the column (scale down, never spill)
                }
                .frame(height: height * 0.13)
                    .transaction { $0.animation = nil }     // no cross-fade of old and new lines
            }
            .offset(y: -height * 0.03)
        }
        .frame(width: width * 1.2, height: height)
        .animation(.spring(response: 0.3, dampingFraction: 0.6), value: model.stage)
    }

    /// Under the carving: what it's worth (early levels), a gentle hint, or how the answer adds up.
    @ViewBuilder private var readout: some View {
        let o = model.order
        switch model.stage {
        case .wrong:
            // How it adds up: the parts on one line, their values under them (a year's sum is too
            // long for one line on the stone).
            let parts = romanParts(o.n)
            VStack(spacing: 0) {
                if parts.count > 1 {
                    Text(verbatim: parts.map(\.0).joined(separator: " + "))
                    Text(verbatim: parts.map { "\($0.1)" }.joined(separator: "+") + " = \(o.n)")
                } else {
                    Text(verbatim: "\(parts.first?.0 ?? "") = \(o.n)")
                }
            }
            .font(luFont(width * 0.085, .heavy)).foregroundStyle(Color(hex: 0x8a2a1a))
            .lineLimit(1).minimumScaleFactor(0.6).padding(.horizontal, 6)
        case .hint:
            Text("That makes \(o.n) — but we carve it \(o.answer)").font(luFont(width * 0.085, .heavy))
                .foregroundStyle(Color(hex: 0x8a2a1a)).multilineTextAlignment(.center)
                .lineLimit(2).minimumScaleFactor(0.7).padding(.horizontal, 8)
        case .right:
            if model.oldWay {
                Text("✓ Romans often wrote \(String(model.carved)) — today: \(o.answer)").font(luFont(width * 0.08, .heavy))
                    .foregroundStyle(Color(hex: 0x3f7a3a)).multilineTextAlignment(.center)
                    .lineLimit(2).minimumScaleFactor(0.7).padding(.horizontal, 8)
            } else {
                Text(verbatim: "✓ \(o.n)").font(luFont(width * 0.14, .heavy)).foregroundStyle(Color(hex: 0x3f7a3a))
            }
        case .carving:
            switch o.kind {
            case .carve, .sum:
                if o.live && !model.carved.isEmpty {
                    Text(verbatim: "= \(model.value)").font(luFont(width * 0.14, .heavy))
                        .foregroundStyle(Color(hex: model.value == o.n ? 0x3f7a3a : 0x5a5246))
                }
            case .fix:
                if o.live {
                    Text(verbatim: "says \(romanValue(o.faulty))?").font(luFont(width * 0.11, .heavy))
                        .foregroundStyle(Color(hex: 0x8a2a1a))
                }
            case .read:
                EmptyView()
            }
        }
    }
}

/// The cut letters: each pops in with a puff of chips; dark when cut, red when painted. On a
/// fix stone they're tappable, and the chosen (or, after a miss, the really wrong) one is ringed.
private struct MMCarving: View {
    let text: String
    let painted: Bool
    let fontSize: CGFloat
    var tappable = false
    var marked: Int?
    var markGood = false
    var cutIn = true
    var onTap: (Int) -> Void = { _ in }

    var body: some View {
        HStack(spacing: 0) {
            ForEach(Array(text.enumerated()), id: \.offset) { i, c in
                MMLetter(c: c, painted: painted, size: fontSize, cutIn: cutIn)
                    .padding(.horizontal, tappable ? 1 : 0)
                    .background(
                        RoundedRectangle(cornerRadius: 6)
                            .stroke(Color(hex: marked == i ? (markGood ? 0x3f7a3a : Lu.coral) : 0x8a8170),
                                    style: StrokeStyle(lineWidth: marked == i ? 3.5 : 1.2, dash: marked == i ? [] : [4, 3]))
                            .opacity(tappable || marked == i ? 1 : 0)
                    )
                    // After a miss the mended letter (now shown right) is ringed: ✓ on it, not colour alone.
                    .answerMark(marked == i && markGood ? .right : nil, size: 20)
                    .contentShape(Rectangle())
                    .onTapGesture { if tappable { onTap(i) } }
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel("Letter \(String(c))")
                    .accessibilityAddTraits(tappable ? .isButton : [])
                    .accessibilityAction { if tappable { onTap(i) } }
            }
        }
        .lineLimit(1)
    }
}

private struct MMLetter: View {
    let c: Character
    let painted: Bool
    let size: CGFloat
    var cutIn = true
    @State private var cut = false

    var body: some View {
        ZStack {
            Text(String(c)).font(luSerif(size, .black)).foregroundStyle(Color.white.opacity(0.55)).offset(x: 1, y: 1.5)
            Text(String(c)).font(luSerif(size, .black))
                .foregroundStyle(Color(hex: painted ? 0xb3261e : 0x4a443a))
            // Chips flying off the chisel.
            if cutIn && !LudusMotion.reduced {
                ForEach(0..<5, id: \.self) { k in
                    let a = Double(k) / 5 * 2 * .pi + 0.4
                    Circle().fill(Color(hex: 0xd8d0bf)).frame(width: 4, height: 4)
                        .offset(x: cut ? CGFloat(cos(a)) * size * 0.6 : 0, y: cut ? CGFloat(sin(a)) * size * 0.6 : 0)
                        .opacity(cut ? 0 : 1)
                }
            }
        }
        .scaleEffect(cut || !cutIn ? 1 : 1.6)
        .opacity(cut || !cutIn ? 1 : 0.2)
        .onAppear { if cutIn { withAnimation(.spring(response: 0.25, dampingFraction: 0.55)) { cut = true } } }
        .animation(.easeOut(duration: 0.4), value: painted)
    }
}

/// Reading rounds: the numbers to choose from (with a counting picture for little ones).
private struct MMChoices: View {
    @ObservedObject var model: MasonModel

    var body: some View {
        let o = model.order
        let pics = model.hands && o.choices.allSatisfy { $0 <= 20 }
        HStack(spacing: 8) {
            ForEach(o.choices, id: \.self) { v in
                Button { model.pick(v) } label: {
                    VStack(spacing: 4) {
                        Text(verbatim: o.year != nil ? "AD \(v)" : "\(v)").font(luSerif(o.year != nil ? 22 : 32, .black))
                            .foregroundStyle(Color(hex: 0x3a342a)).lineLimit(1).minimumScaleFactor(0.7)
                        if pics { MMCount(n: v, lit: 0, compact: true) }
                    }
                    .padding(.horizontal, 4)
                    .frame(maxWidth: .infinity, minHeight: pics ? 96 : 70)
                    .background(RoundedRectangle(cornerRadius: 14).fill(Color(hex: fill(v))))
                    .background(MMStoneTile())
                    .answerMark(verdict(v), size: 24)
                }
                .buttonStyle(MMPress())
                .accessibilityLabel(o.year != nil ? "A D \(v)" : "\(v)")
                .accessibilityValue(verdict(v)?.spoken ?? "")
            }
        }
        .padding(10)
        .background(
            RoundedRectangle(cornerRadius: 20)
                .fill(LinearGradient(colors: [Color(hex: 0x8a5a34), Color(hex: 0x6a4224)], startPoint: .top, endPoint: .bottom))
                .overlay(RoundedRectangle(cornerRadius: 20).stroke(Color(hex: 0x4a2c16), lineWidth: 3))
                .shadow(color: .black.opacity(0.35), radius: 8, y: 4)
        )
        .disabled(model.stage != .carving)
    }

    private func verdict(_ v: Int) -> AnswerVerdict? {
        switch model.stage {
        case .right where v == model.order.n, .wrong where v == model.order.n: return .right
        case .wrong where v == model.picked: return .wrong
        default: return nil
        }
    }

    private func fill(_ v: Int) -> UInt {
        let o = model.order
        switch model.stage {
        case .right where v == o.n, .wrong where v == o.n: return 0xa8d8a0
        case .wrong where v == model.picked: return 0xf0a090
        default: return 0xefe8d8
        }
    }
}

/// The mason's bench: stone letters to carve, undo, and the DONE strike. On a fix stone only the
/// letters (to put in the chosen gap).
private struct MMBench: View {
    @ObservedObject var model: MasonModel

    var body: some View {
        let syms = model.benchLetters
        let busy = model.stage == .right || model.stage == .wrong
        let fix = model.order.kind == .fix
        let waiting = fix && model.picked == nil
        VStack(spacing: 8) {
            HStack(spacing: 6) {
                ForEach(syms, id: \.0) { s in
                    Button { model.carve(s.0) } label: {
                        VStack(spacing: 0) {
                            Text(String(s.0)).font(luSerif(syms.count > 5 ? 28 : 34, .black))
                                .foregroundStyle(Color(hex: 0x3a342a))
                            if model.hands && s.1 == 5 {
                                Text("✋ 5").font(luFont(13, .heavy)).foregroundStyle(Color(hex: 0x6a6153))
                            } else if model.hands && s.1 == 10 {
                                Text("🙌 10").font(luFont(13, .heavy)).foregroundStyle(Color(hex: 0x6a6153))
                            } else if model.order.live || model.d < 5 {
                                Text(verbatim: "\(s.1)").font(luFont(13, .heavy)).foregroundStyle(Color(hex: 0x6a6153))
                            }
                        }
                        .frame(maxWidth: .infinity, minHeight: 64)
                        .background(MMStoneTile())
                    }
                    .buttonStyle(MMPress())
                    .accessibilityLabel("Letter \(String(s.0)), \(s.1)")
                }
            }
            .opacity(waiting ? 0.45 : 1)
            if fix {
                Text(waiting ? "Tap the wrong letter on the stone" : "Which letter should it be?")
                    .font(luFont(16, .heavy)).foregroundStyle(Color(hex: Lu.ink))
                    .frame(maxWidth: .infinity, minHeight: 54)
            } else {
                HStack(spacing: 10) {
                    Button { model.undo() } label: {
                        Image(systemName: "delete.left.fill").font(.system(size: 22, weight: .bold))
                            .foregroundStyle(Color(hex: Lu.ink))
                            .frame(width: 76, height: 54)
                            .background(RoundedRectangle(cornerRadius: 16).fill(Color(hex: 0x6a5240))
                                .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(hex: 0x3a2a1a), lineWidth: 2)))
                    }
                    .buttonStyle(MMPress())
                    .accessibilityLabel("Undo")
                    .opacity(model.carved.isEmpty ? 0.45 : 1)
                    Button { model.done() } label: {
                        HStack(spacing: 8) {
                            Text("🔨").font(.system(size: 24))
                            Text("Done!").font(luSerif(22, .black)).foregroundStyle(Color(hex: 0x3a2708))
                        }
                        .frame(maxWidth: .infinity, minHeight: 54)
                        .background(RoundedRectangle(cornerRadius: 16)
                            .fill(LinearGradient(colors: [Color(hex: Lu.gold), Color(hex: Lu.tangerine)], startPoint: .top, endPoint: .bottom))
                            .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(hex: 0xb96b1e), lineWidth: 2)))
                    }
                    .buttonStyle(MMPress())
                    .opacity(model.carved.isEmpty ? 0.5 : 1)
                }
            }
        }
        .padding(10)
        .background(
            RoundedRectangle(cornerRadius: 20)
                .fill(LinearGradient(colors: [Color(hex: 0x8a5a34), Color(hex: 0x6a4224)], startPoint: .top, endPoint: .bottom))
                .overlay(RoundedRectangle(cornerRadius: 20).stroke(Color(hex: 0x4a2c16), lineWidth: 3))
                .shadow(color: .black.opacity(0.35), radius: 8, y: 4)
        )
        .disabled(busy || waiting)
    }
}

private struct MMMallet: View {
    var body: some View {
        ZStack(alignment: .bottomLeading) {
            Capsule().fill(Color(hex: 0x7a4a26)).frame(width: 6, height: 34).offset(x: 2)
            RoundedRectangle(cornerRadius: 4).fill(Color(hex: 0x9a6a3a)).frame(width: 26, height: 16).offset(x: -8, y: -30)
        }
        .frame(width: 30, height: 44, alignment: .bottomLeading)
    }
}

private struct MMStoneTile: View {
    var body: some View {
        RoundedRectangle(cornerRadius: 12)
            .fill(LinearGradient(colors: [Color(hex: 0xefe8d8), Color(hex: 0xc9bfa9)], startPoint: .top, endPoint: .bottom))
            .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color(hex: 0x8a8170), lineWidth: 2))
            .shadow(color: .black.opacity(0.3), radius: 0, y: 3)
    }
}

private struct MMPress: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.92 : 1)
            .offset(y: configuration.isPressed ? 2 : 0)
            .animation(.easeOut(duration: 0.08), value: configuration.isPressed)
    }
}

/// The Via Appia at morning: sky, hills with cypresses, Rome on the horizon, a paved road.
private struct MMRoadScene: View {
    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            let horizon = h * 0.36
            ZStack {
                LinearGradient(colors: [Color(hex: 0x6fb2e6), Color(hex: 0xbfe0f2), Color(hex: 0xf6dfb0)],
                               startPoint: .top, endPoint: UnitPoint(x: 0.5, y: 0.4))
                Circle().fill(Color(hex: 0xfff3c4)).frame(width: w * 0.22).position(x: w * 0.18, y: h * 0.13)
                    .shadow(color: Color(hex: 0xffe08a), radius: 30)
                // Far hills.
                Ellipse().fill(Color(hex: 0x9cbf7a)).frame(width: w * 1.1, height: h * 0.16).position(x: w * 0.2, y: horizon + h * 0.02)
                Ellipse().fill(Color(hex: 0x8db46c)).frame(width: w * 1.0, height: h * 0.13).position(x: w * 0.95, y: horizon + h * 0.02)
                // Rome on the horizon: a dome, a temple, walls.
                ZStack {
                    Rectangle().fill(Color(hex: 0xd9c9a8)).frame(width: w * 0.3, height: h * 0.025).offset(y: h * 0.0)
                    ForumDome().fill(Color(hex: 0xe8dcc0)).frame(width: w * 0.08, height: h * 0.03).offset(x: -w * 0.06, y: -h * 0.025)
                    ForumTriangle().fill(Color(hex: 0xe8dcc0)).frame(width: w * 0.09, height: h * 0.018).offset(x: w * 0.06, y: -h * 0.035)
                    ForEach(0..<4, id: \.self) { i in
                        Rectangle().fill(Color(hex: 0xefe5cc)).frame(width: w * 0.008, height: h * 0.022)
                            .offset(x: w * (0.03 + 0.02 * Double(i)), y: -h * 0.015)
                    }
                }
                .position(x: w * 0.5, y: horizon - h * 0.005)
                // Fields.
                Rectangle().fill(LinearGradient(colors: [Color(hex: 0x86b25e), Color(hex: 0x5f8f3e)], startPoint: .top, endPoint: .bottom))
                    .frame(height: h - horizon).position(x: w / 2, y: horizon + (h - horizon) / 2)
                // The road, paved in big stones, narrowing to Rome.
                MMRoad(horizon: horizon / h)
                    .fill(LinearGradient(colors: [Color(hex: 0xb8ae98), Color(hex: 0x8f8572)], startPoint: .top, endPoint: .bottom))
                MMRoadJoints(horizon: horizon / h).stroke(Color(hex: 0x6f6656).opacity(0.5), lineWidth: 1.5)
                // Cypresses along the road.
                ForEach(0..<6, id: \.self) { i in
                    let t = Double(i) / 6
                    let side: Double = i.isMultiple(of: 2) ? -1 : 1
                    let y = horizon + (h - horizon) * CGFloat(0.04 + t * t * 0.5)
                    let s = CGFloat(0.25 + t * 1.4)
                    Ellipse().fill(Color(hex: 0x2f5a2a))
                        .frame(width: 18 * s, height: 70 * s)
                        .position(x: w * 0.5 + CGFloat(side) * (w * 0.06 + w * 0.5 * CGFloat(t)), y: y - 30 * s)
                }
            }
        }
    }
}

private struct MMRoad: Shape {
    let horizon: CGFloat
    func path(in r: CGRect) -> Path {
        Path { p in
            p.move(to: CGPoint(x: r.midX - r.width * 0.015, y: r.height * horizon))
            p.addLine(to: CGPoint(x: r.midX + r.width * 0.015, y: r.height * horizon))
            p.addLine(to: CGPoint(x: r.midX + r.width * 0.5, y: r.maxY))
            p.addLine(to: CGPoint(x: r.midX - r.width * 0.5, y: r.maxY))
            p.closeSubpath()
        }
    }
}

/// Cross-joints between paving rows, closer together toward the horizon.
private struct MMRoadJoints: Shape {
    let horizon: CGFloat
    func path(in r: CGRect) -> Path {
        Path { p in
            let top = r.height * horizon
            for k in 1..<14 {
                let t = pow(CGFloat(k) / 14, 2)
                let y = top + (r.maxY - top) * t
                let half = r.width * (0.015 + 0.485 * t)
                p.move(to: CGPoint(x: r.midX - half, y: y))
                p.addLine(to: CGPoint(x: r.midX + half, y: y))
            }
        }
    }
}
