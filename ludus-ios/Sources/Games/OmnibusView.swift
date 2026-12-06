import SwiftUI

// MARK: - Omnibus Driver (Temple · Math) — riders hop on and off the donkey-bus; how many now?
//
// The bus never stops running. It pulls up, riders hop on and off (a few quick seconds), and the
// inspector asks — then on it goes to the next stop, with everyone still aboard. The count CARRIES
// from question to question: early on the bus's badge tells you how many are riding as each leg
// starts; later it doesn't, and the child keeps a running total in their head. A question comes
// every ~5–8 s of play; a miss lights the right number and spells out the sum.
//
// (It used to be one long route per question — VI–VIII often ran >15 s of watching — with clear
// windows below ~IV, so a child could just count faces.)
//
// Difficulty is continuous (GameKit `d`); one new thing at a time —
//   • Gradus I: riders only get ON, the windows are clear (count the faces), 2 choices;
//   • ~I½–II¼: the windows mist over — count the riders walking up from the kerb and ADD;
//   • ~III: riders get off too (both ways in a leg); a full bus without "off" yet empties at the
//     terminus (shown, not asked);
//   • ~IV: families & crowds board as one token with a number; two stops a leg; two events a stop;
//   • ~IV¾: "Some get off…" — a ? group leaves, the bus says how many are left: HOW MANY GOT OFF?
//     (missing addend; also "some get on");
//   • ~V½–VI½: the badge no longer gives the count as a leg starts — keep the running total;
//   • ~VII¼: "3 families of 4", "half get off", "how many got off in all?", three-stop legs;
//   • ~VIII: fares ("each new rider paid 3 🪙") and "25% get off".
// No clock anywhere; the pace comes from the short legs.

// MARK: - Legs

private struct OBEvent {
    var on: Bool
    var count: Int
    var label: String       // caption ("2 get on", "Half get off", "Some get off…")
    var groups: [Int]       // how the riders move: [1,1] one by one, [4,4,4] three families, [9] a crowd
    var badge: String?      // tag on a group token (defaults to its size)
    var term: String        // its piece of the sum ("+ 3", "− 7 (½ of 14)", "− ?")
    var hidden = false      // the count isn't shown — it's the question
}

private enum OBAsk: Equatable { case now, change, offTotal, fare(Int) }

private struct OBLeg {
    var before: Int              // riders as the leg starts (after any terminus)
    var showBefore: Bool         // the badge shows `before` as the leg starts
    var terminus = false         // a full bus empties first (shown, not asked)
    var stops: [[OBEvent]]
    var ask: OBAsk
    var fog: Bool
    var final: Int
    var answer: Int
    var options: [Int]
    var sum: String
    var question: String {
        switch ask {
        case .now: return "How many are on the bus now?"
        case .change:
            let ev = stops.flatMap { $0 }.first { $0.hidden }
            return ev?.on == true ? "How many got ON?" : "How many got OFF?"
        case .offTotal: return "How many got OFF in all?"
        case .fare(let f): return "Each new rider paid \(f) 🪙. How many coins?"
        }
    }
}

private struct OBTier {
    var stops: Int
    var perStop: Int
    var each: ClosedRange<Int>
    var cap: Int
    var crowd = false        // a big group boards as one token with a number on it
    var family = false
    var multi = false        // "3 families of 4"
    var fraction = false     // half / a third / a quarter get off
}

private struct OBKnobs {
    var tier: OBTier
    var ask: OBAsk
    var fog: Bool            // the windows mist over: count the walkers and add
    var offs: Bool           // riders may get off
    var hideCount: Bool      // the badge no longer gives the count as a leg starts
    var percent: Bool        // "25% get off" opens the leg
    var choices: Int
    var tight: Bool          // distractors within ±2 (the very start)
}

@MainActor
private func obKnobs(_ m: ArcadeModel) -> OBKnobs {
    let stops = 1 + (m.chance(0.6, from: 4.0, to: 5.2) ? 1 : 0) + (m.chance(0.3, from: 7.2, to: 8.6) ? 1 : 0)
    let perStop = 1 + (m.chance(0.55, from: 4.0, to: 6.0) ? 1 : 0)
    let hi = m.rampInt(2, 9, to: 8.5)
    let t = OBTier(stops: stops, perStop: perStop, each: 1...hi, cap: m.rampInt(6, 60, to: 8.5),
                   crowd: m.chance(1, from: 4.0, to: 4.8), family: m.chance(1, from: 4.0, to: 4.8),
                   multi: m.chance(1, from: 7.2, to: 8.0), fraction: m.chance(1, from: 7.2, to: 8.2))
    let kinds: [OBAsk] = [.now, .change, .offTotal, .fare(Int.random(in: 2...m.rampInt(3, 9, from: 8, to: 9.5)))]
    // "How many now?" stays as review (keep 0.12 — it's the running-total skill itself, but at 0.45,
    // capped to 0.2, the older asks were over a third of the top rounds; now about a quarter).
    let ask = kinds[m.tier([1, 4.8, 7.2, 8.0], keep: 0.12)]
    return OBKnobs(tier: t, ask: ask, fog: m.chance(1, from: 1.6, to: 2.3),
                   offs: m.chance(1, from: 3.1, to: 3.8), hideCount: m.chance(1, from: 5.6, to: 6.4),
                   percent: m.chance(0.4, from: 8.0, to: 9.5), choices: m.d < 1.8 ? 2 : 3, tight: m.d < 1.8)
}

private struct OBGen {
    var start: Int
    var r: Int
    var stops: [[OBEvent]] = []
    var cur: [OBEvent] = []
    var onTotal = 0, offTotal = 0, offEvents = 0
    var peak = 0                     // most riders aboard at once
    var usedFraction = false

    init(_ start: Int) { self.start = start; r = start; peak = start }

    mutating func on(_ n: Int, label: String? = nil, groups: [Int]? = nil, badge: String? = nil, term: String? = nil,
                     crowd: Bool = false, hidden: Bool = false) {
        r += n; onTotal += n; peak = max(peak, r)
        // More than 6 walkers won't fit on the kerb one by one: they come as a crowd token.
        let g = groups ?? (crowd || n > 6 ? [n] : Array(repeating: 1, count: n))
        cur.append(OBEvent(on: true, count: n, label: label ?? (n == 1 ? "1 gets on" : "\(n) get on"),
                           groups: g, badge: badge, term: term ?? "+ \(n)", hidden: hidden))
    }
    mutating func off(_ n: Int, label: String? = nil, groups: [Int]? = nil, badge: String? = nil, term: String? = nil,
                      crowd: Bool = false, hidden: Bool = false) {
        r -= n; offTotal += n; offEvents += 1
        let g = groups ?? (crowd || n > 6 ? [n] : Array(repeating: 1, count: n))
        cur.append(OBEvent(on: false, count: n, label: label ?? (n == 1 ? "1 gets off" : "\(n) get off"),
                           groups: g, badge: badge, term: term ?? "− \(n)", hidden: hidden))
    }
    mutating func endStop() { stops.append(cur); cur = [] }

    /// One random on/off event within the tier's limits.
    mutating func random(_ t: OBTier, offs: Bool, fractions: Bool) {
        let space = t.cap - r
        let wantOn = !offs || r == 0 || (space >= 1 && Double.random(in: 0..<1) < (r < t.cap / 3 ? 0.7 : (r > t.cap * 3 / 4 ? 0.2 : 0.45)))
        if wantOn {
            let room = max(1, space)
            if t.multi && Double.random(in: 0..<1) < 0.35 {
                let k = Int.random(in: 2...3), g = Int.random(in: 3...5)
                if k * g <= room {
                    on(k * g, label: "\(k) families of \(g) get on", groups: Array(repeating: g, count: k),
                       badge: "\(g)", term: "+ \(k) × \(g)"); return
                }
            }
            if t.family && Double.random(in: 0..<1) < 0.3 {
                let g = Int.random(in: 3...5)
                if g <= room { on(g, label: "A family of \(g) gets on", groups: [g]); return }
            }
            let n = min(Int.random(in: t.each), room)
            on(n, crowd: t.crowd && n > 3)
        } else {
            if fractions && t.fraction && !usedFraction && Double.random(in: 0..<1) < 0.45 {
                let opts = [(2, "Half", "½"), (3, "A third", "⅓"), (4, "A quarter", "¼")].filter { r % $0.0 == 0 && r >= $0.0 * 2 }
                if let (d, name, sym) = opts.randomElement() {
                    usedFraction = true
                    off(r / d, label: "\(name) get off", groups: [r / d], badge: sym, term: "− \(r / d) (\(sym) of \(r))"); return
                }
            }
            let n = Int.random(in: min(t.each.lowerBound, r)...min(t.each.upperBound, r))
            off(n, crowd: t.crowd && n > 3)
        }
    }
}

/// The next leg, from `riders` aboard. `forceShow`: the child can't know the count (first leg,
/// after a question that didn't ask it) — the badge gives it.
@MainActor
private func obLeg(_ m: ArcadeModel, riders: Int, forceShow: Bool) -> OBLeg {
    var tries = 0
    while true {
        tries += 1
        let k = obKnobs(m)
        let ask: OBAsk = tries > 150 ? .now : k.ask
        var startR = riders
        var terminus = false
        // Without "off" yet, a full bus empties at the terminus (shown, not asked).
        if !k.offs && startR + k.tier.each.upperBound * k.tier.stops * k.tier.perStop > k.tier.cap { startR = 0; terminus = riders > 0 }
        // With "off", a bus far past this difficulty's cap (after a run's difficulty eased) also empties.
        if k.offs && startR > k.tier.cap + 10 { startR = 0; terminus = true }
        let pct = k.percent && ask == .now && [10, 20, 25, 50, 75].contains { startR > 0 && startR * $0 % 100 == 0 && startR * $0 / 100 >= 1 }
        var g = OBGen(startR)
        let nStops = ask == .change ? 1 : k.tier.stops
        for s in 0..<nStops {
            if s == 0 && pct {
                let p = [10, 20, 25, 50, 75].filter { startR * $0 % 100 == 0 && startR * $0 / 100 >= 1 }.randomElement()!
                let n = startR * p / 100
                g.off(n, label: "\(p)% get off", groups: [n], badge: "\(p)%", term: "− \(n) (\(p)% of \(startR))")
            }
            let events = ask == .change ? Int.random(in: 0...(k.tier.perStop - 1)) : k.tier.perStop
            for _ in 0..<events { g.random(k.tier, offs: k.offs, fractions: ask == .now) }
            if ask == .change {
                // "Some get off…" (or on): the count is the question; the badge then says how many are left.
                let offWay = g.r >= 2 && (Bool.random() || g.r > k.tier.cap * 2 / 3)
                if offWay {
                    let n = Int.random(in: 1...min(g.r - 1, max(1, k.tier.each.upperBound)))
                    g.off(n, label: "Some get off…", groups: [n], badge: "?", term: "− ?", hidden: true)
                } else {
                    let n = Int.random(in: 1...max(1, min(k.tier.each.upperBound, k.tier.cap - g.r)))
                    g.on(n, label: "Some get on…", groups: [n], badge: "?", term: "+ ?", hidden: true)
                }
            }
            g.endStop()
        }
        let events = g.stops.flatMap { $0 }
        if tries <= 300 {
            if events.isEmpty || events.contains(where: { $0.count <= 0 }) { continue }
            if case .offTotal = ask, g.offEvents < 2 { continue }
            if case .fare = ask, g.onTotal < 2 || g.onTotal > 30 { continue }
            if g.r < 0 || g.r > k.tier.cap + 10 { continue }
            // Once riders also get off, a two-event leg should usually show both ways.
            if k.offs && events.count >= 2 && (g.onTotal == 0 || g.offEvents == 0) && Bool.random() { continue }
        }

        let answer: Int, sum: String
        let terms = events.map(\.term).joined(separator: " ")
        switch ask {
        case .now: answer = g.r; sum = "\(g.start) \(terms) = \(g.r)"
        case .change:
            let h = events.first { $0.hidden }!
            answer = h.count
            sum = "\(g.start) \(terms) = \(g.r)   →   ? = \(h.count)"
        case .offTotal:
            answer = g.offTotal
            sum = events.filter { !$0.on }.map { "\($0.count)" }.joined(separator: " + ") + " = \(g.offTotal) got off"
        case .fare(let f): answer = g.onTotal * f; sum = "\(g.onTotal) got on × \(f) 🪙 = \(answer) 🪙"
        }

        // Distractors: near misses and the classic slips (a wrong sign, a forgotten step).
        let last = events.last?.count ?? 1
        var cands: [Int]
        switch ask {
        case .now: cands = [g.start + g.onTotal + g.offTotal, answer + last, answer - last, g.start, answer + 1, answer - 1, answer + 2, answer - 2]
        case .change: cands = [g.r, g.start, g.start + g.r, answer + 1, answer - 1, answer + 2, answer - 2]
        case .offTotal: cands = [g.onTotal, answer - last, answer + 1, answer - 1, answer + 2]
        case .fare(let f): cands = [answer + f, answer - f, g.onTotal + f, answer + 1, answer - 1]
        }
        let n = k.choices
        var opts = [answer]
        let picked = k.tight ? cands.filter { abs($0 - answer) <= 2 } : cands
        for c in picked.shuffled() where c >= 0 && !opts.contains(c) && opts.count < n { opts.append(c) }
        for c in [answer + 1, answer + 2, answer + 3] where opts.count < n && !opts.contains(c) { opts.append(c) }
        let show = forceShow || terminus || !k.hideCount || (ask == .change && m.d < 7.5)
        // The windows seat 10: a fuller bus is always misted (counted in your head, not by eye).
        return OBLeg(before: g.start, showBefore: show, terminus: terminus, stops: g.stops, ask: ask,
                     fog: k.fog || g.peak > 10 || g.start > 10, final: g.r, answer: answer, options: opts.sorted(), sum: sum)
    }
}

private let obWalkers = ["🚶", "🚶‍♀️", "🧍", "🧍‍♀️", "🚶‍♂️", "🧍‍♂️"]
private let obPeople = ["👩", "👨", "👧", "👦", "👵", "👴", "🧔", "👱‍♀️", "🧕", "👮", "🧑‍🌾", "👷", "👩‍🦰", "🧒"]

// MARK: - Model

private enum OBLoc: Equatable { case curb(Int), door, seat(Int), inside, away(Int) }

private struct OBToken: Identifiable {
    let id: Int
    var faces: [String]
    var badge: String?
    var loc: OBLoc
    var hidden = false      // a "some get on/off" group: a shadowy crowd, so it can't be counted
}

@MainActor
private final class OmnibusModel: ArcadeModel {
    enum Stage { case watching, asking, revealed }
    @Published var route = OBLeg(before: 0, showBefore: true, stops: [], ask: .now, fog: false, final: 0, answer: 0, options: [0], sum: "")
    @Published var stage: Stage = .watching
    @Published var tokens: [OBToken] = []
    @Published var busX: CGFloat = -1.4         // in scene widths: 0 = at the stop
    @Published var caption = ""
    @Published var busBadge: String?
    @Published var chosen: Int?
    @Published var routeNo = 0
    /// Bumps on a right answer: the riders hop, the donkey brays and hops, ✓s pop over the faces.
    @Published var cheer = 0
    /// A right answer on a misted leg wipes the windows: the riders show through for a moment.
    @Published var lifted = false
    /// The bus's middle, in shell coordinates (where a right answer bursts).
    var busAnchor: CGPoint?

    /// Riders actually aboard (carries from leg to leg).
    private var riders = 0
    private var mustShow = true
    private var atStop = false
    private var task: Task<Void, Never>?
    private var nextID = 0

    /// About 75 s a level for a child: ~9.5 s a ride at I → 16 s by VI: 5 a level (~50 s at I, 80 s at VI).
    override func perLevel(_ level: Int) -> Int { 5 }

    init() { super.init(key: GameID.omnibus.rawValue) }

    override func onBegin() {
        riders = Int.random(in: 0...rampInt(2, 12, from: 1, to: 8))
        mustShow = true; atStop = false
        still { tokens = []; busX = -1.4 }
        newLeg()
    }

    func stop() { task?.cancel() }

    private func newLeg() {
        if lifted { still { lifted = false; busBadge = nil } }
        let next = obLeg(self, riders: riders, forceShow: mustShow)
        // the faces shown through a wiped window go before a misted leg drives on
        if next.fog { still { tokens.removeAll { if case .seat = $0.loc { return true }; return false } } }
        route = next; routeNo += 1
        #if DEBUG
        assert(route.options.filter { $0 == route.answer }.count == 1 && Set(route.options).count == route.options.count)
        #endif
        riders = route.final
        // After "how many got off in all" / fares the child wasn't asked the count: give it next time.
        switch route.ask { case .offTotal, .fare: mustShow = true; default: mustShow = false }
        run()
    }

    private func run() {
        task?.cancel()
        stage = .watching; chosen = nil
        task = Task { [weak self] in await self?.play() }
    }

    private func wait(_ s: Double) async -> Bool {
        try? await Task.sleep(nanoseconds: UInt64(s * 1_000_000_000))
        return !Task.isCancelled && phase == .playing
    }

    private func still(_ f: () -> Void) {
        var t = Transaction(); t.disablesAnimations = true
        withTransaction(t, f)
    }

    private func token(_ n: Int, badge: String?, at loc: OBLoc) -> OBToken {
        nextID += 1
        let hidden = badge == "?"
        let faces = (0..<(hidden ? 2 : min(n, n > 5 ? 3 : n))).map { _ in obPeople.randomElement()! }
        return OBToken(id: nextID, faces: faces, badge: n > 1 || hidden ? (badge ?? "\(n)") : nil, loc: loc, hidden: hidden)
    }

    private var seated: [OBToken] { tokens.filter { if case .seat = $0.loc { return true }; return false } }

    private func move(_ id: Int, to loc: OBLoc, _ dur: Double) {
        withAnimation(.easeInOut(duration: dur)) {
            if let i = tokens.firstIndex(where: { $0.id == id }) { tokens[i].loc = loc }
        }
    }

    private func say(_ text: String) {
        withAnimation(.spring(response: 0.3, dampingFraction: 0.7)) { caption = text }
    }

    /// Drives off to the right and pulls up at the next stop from the left.
    private func driveOn() async -> Bool {
        Sfx.play(.gallop, volume: 0.55)
        withAnimation(.easeIn(duration: 0.45)) { busX = 1.4 }
        guard await wait(0.47) else { return false }
        still { busX = -1.4; tokens.removeAll { if case .seat = $0.loc { return false }; return true } }
        withAnimation(.easeOut(duration: 0.6)) { busX = 0 }
        guard await wait(0.62) else { return false }
        Sfx.play(.bell, volume: 0.32)    // the stop's bell as the bus pulls up
        return true
    }

    /// Plays one leg: (drive on) → the count → riders on and off → the question.
    private func play() async {
        let rt = route
        #if DEBUG
        let began = Date()
        defer { if stage == .asking, ProcessInfo.processInfo.environment["LUDUS_TRACE"] != nil {
            print(String(format: "OMNIBUS d=%.2f leg %.1fs ask=\(rt.ask) fog=\(rt.fog) show=\(rt.showBefore) events=\(rt.stops.map(\.count))", d, Date().timeIntervalSince(began))) } }
        #endif
        let stagger = ramp(0.34, 0.14, to: 8.5)        // seconds between riders stepping off the kerb
        let walk = ramp(0.42, 0.26, to: 8.5)           // a rider's walk to the door
        // Windows: clear → the seated faces match the count; misted → nobody shows inside.
        func seatAll(_ n: Int) {
            still {
                tokens.removeAll { if case .seat = $0.loc { return true }; return false }
                if !rt.fog { tokens += (0..<n).map { token(1, badge: nil, at: .seat($0)) } }
            }
        }
        let wasAtStop = atStop
        if atStop {
            say("Next stop! 🫏")
            guard await driveOn() else { return }
        } else {
            seatAll(rt.before)
            still { busX = -1.4 }
            say("Here comes the bus!")
            Sfx.play(.gallop, volume: 0.55)
            withAnimation(.easeOut(duration: 0.8)) { busX = 0 }
            guard await wait(0.82) else { return }
            Sfx.play(.bell, volume: 0.32)
            atStop = true
        }
        if rt.terminus && wasAtStop {
            say("Last stop — all off! 🏁")
            let t = token(max(2, seated.count), badge: "all", at: .inside)
            still { tokens.removeAll { if case .seat = $0.loc { return true }; return false }; tokens.append(t) }
            move(t.id, to: .curb(0), 0.6)
            guard await wait(0.9) else { return }
            withAnimation(.easeIn(duration: 0.7)) { for i in tokens.indices { if case .curb(let k) = tokens[i].loc { tokens[i].loc = .away(k) } } }
            seatAll(rt.before)
        } else if seated.count != (rt.fog ? 0 : rt.before) {
            seatAll(rt.before)
        }
        if rt.showBefore {
            withAnimation(.spring(response: 0.3, dampingFraction: 0.6)) { busBadge = "\(rt.before)" }
            say(rt.before == 0 ? "The bus is empty" : (rt.before == 1 ? "1 is riding" : "\(rt.before) are riding"))
            guard await wait(ramp(1.0, 0.6, to: 6)) else { return }
        } else {
            busBadge = nil
            say("Keep counting! 🧠")
            guard await wait(0.5) else { return }
        }

        for (si, stop) in rt.stops.enumerated() {
            if si > 0 {
                say("Next stop! 🫏")
                guard await driveOn() else { return }
            }
            for ev in stop {
                withAnimation(.spring(response: 0.3, dampingFraction: 0.7)) {
                    caption = (ev.on ? "⬆️ " : "⬇️ ") + ev.label
                    busBadge = nil
                }
                if ev.on {
                    let waiting = ev.groups.enumerated().map { k, g in token(g, badge: ev.badge, at: .curb(k)) }
                    withAnimation(.easeOut(duration: 0.25)) { tokens += waiting }
                    guard await wait(0.35) else { return }
                    for (i, t) in waiting.enumerated() {
                        let id = t.id, seat = rt.fog ? nil : freeSeatAfter(reserving: i, of: waiting)
                        Task { @MainActor [weak self] in
                            guard let self else { return }
                            self.move(id, to: .door, walk)
                            guard await self.wait(walk + 0.02) else { return }
                            Sfx.play(.pop, volume: 0.45)
                            self.move(id, to: seat.map { .seat($0) } ?? .inside, 0.25)
                            guard await self.wait(0.27) else { return }
                            if seat == nil { self.still { self.tokens.removeAll { $0.id == id } } }
                        }
                        guard await wait(stagger) else { return }
                    }
                    guard await wait(walk + 0.3) else { return }
                } else {
                    var leaving: [Int] = []
                    for g in ev.groups {
                        if rt.fog || g > 1 || ev.hidden {
                            let t = token(g, badge: ev.badge, at: .inside)
                            still { tokens.append(t) }
                            leaving.append(t.id)
                        } else if let t = seated.filter({ !leaving.contains($0.id) }).randomElement() {
                            leaving.append(t.id)
                        }
                    }
                    if !rt.fog && !ev.hidden && ev.groups.contains(where: { $0 > 1 }) {
                        // a group stepping off a clear bus: its faces leave the windows too
                        let gone = Set(seated.prefix(ev.count).map(\.id))
                        still { tokens.removeAll { gone.contains($0.id) } }
                    }
                    guard await wait(0.05) else { return }
                    for (k, id) in leaving.enumerated() {
                        Task { @MainActor [weak self] in
                            guard let self else { return }
                            self.move(id, to: .door, walk * 0.8)
                            guard await self.wait(walk * 0.8 + 0.02) else { return }
                            Sfx.play(.pop, volume: 0.4)
                            self.move(id, to: .curb(k), walk)
                        }
                        guard await wait(stagger) else { return }
                    }
                    guard await wait(walk * 1.8 + 0.15) else { return }
                }
                if ev.hidden {
                    withAnimation(.spring(response: 0.3, dampingFraction: 0.6)) { busBadge = "\(rt.final)" }
                    say("Now \(rt.final) \(rt.final == 1 ? "is" : "are") riding")
                    guard await wait(0.9) else { return }
                } else {
                    guard await wait(0.25) else { return }
                }
                // riders who got off stroll away, clearing the kerb for the next event
                withAnimation(.easeIn(duration: 0.8)) {
                    for i in tokens.indices { if case .curb(let k) = tokens[i].loc { tokens[i].loc = .away(k) } }
                }
            }
        }
        guard await wait(0.2) else { return }
        withAnimation(.spring(response: 0.3, dampingFraction: 0.7)) { caption = rt.question; stage = .asking }
        if self.d < 3.6 { LibraryVoice.say(rt.question.replacingOccurrences(of: "OFF", with: "off")
                                             .replacingOccurrences(of: "ON", with: "on"), rate: 0.46) }
    }

    /// A right answer: misted windows wipe clear to show who's riding now, the riders hop with a ✓
    /// each, the donkey brays and hops, and the sparks burst from the bus.
    private func celebrate() {
        if route.fog {
            let n = route.final
            let faces = (0..<min(n, 10)).map { token(1, badge: nil, at: .seat($0)) }
            withAnimation(.easeOut(duration: 0.35)) {
                lifted = true
                tokens.removeAll { if case .seat = $0.loc { return true }; return false }
                tokens += faces
                busBadge = "\(n)"
            }
        }
        cheer += 1
        Sfx.play(.bray, volume: 0.75)
        if let p = busAnchor { burst(at: p) }
    }

    /// Distinct free seats for a group boarding together (the i-th walker's seat).
    private func freeSeatAfter(reserving i: Int, of group: [OBToken]) -> Int {
        let used = Set(tokens.compactMap { if case .seat(let s) = $0.loc { return s } else { return nil } })
        let free = (0..<40).filter { !used.contains($0) }
        return free[min(i, free.count - 1)]
    }

    func choose(_ i: Int) {
        guard phase == .playing, stage == .asking, route.options.indices.contains(i) else { return }
        chosen = i
        let right = route.options[i] == route.answer
        withAnimation(.spring(response: 0.3, dampingFraction: 0.6)) { stage = .revealed }
        if right {
            celebrate()
            hit()
            praise(routeNo)
        } else { miss(reason: "Out of hearts!", delay: 2.6) }
        let no = routeNo
        DispatchQueue.main.asyncAfter(deadline: .now() + (right ? 1.2 : 3.0)) { [weak self] in
            guard let self, self.routeNo == no, self.phase == .playing, !self.dying else { return }
            self.newLeg()
        }
    }

    override func botAct(correct: Bool) {
        guard stage == .asking else { return }
        let right = route.options.firstIndex(of: route.answer) ?? 0
        let wrong = route.options.indices.filter { $0 != right }
        choose(correct || wrong.isEmpty ? right : wrong.randomElement()!)
    }

    #if DEBUG
    /// LUDUS_SELFCHECK: a long chain of legs at every difficulty — the running total never goes
    /// negative, each leg's answer re-computes from its events, the options hold the answer once,
    /// and the windows are misted whenever more than 10 would have to show.
    static func selfCheck() {
        let m = OmnibusModel()
        var problems: [String] = [], legs = 0
        var seen: [String: Int] = [:]
        for lv in 1...9 {
            m.startLevel = lv; m.level = lv
            var r = Int.random(in: 0...4), show = true
            for _ in 0..<400 {
                let l = obLeg(m, riders: r, forceShow: show); legs += 1
                let evs = l.stops.flatMap { $0 }
                var x = l.before, on = 0, off = 0
                for e in evs { if e.on { x += e.count; on += e.count } else { x -= e.count; off += e.count }; if x < 0 { problems.append("negative") } }
                if x != l.final { problems.append("final \(x) ≠ \(l.final)") }
                if !l.terminus && l.before != r { problems.append("carry \(r) → \(l.before)") }
                if l.terminus && l.before != 0 { problems.append("terminus not empty") }
                let want: Int
                switch l.ask {
                case .now: want = x; seen["now", default: 0] += 1
                case .change: want = evs.first { $0.hidden }?.count ?? -1; seen["change", default: 0] += 1
                    if evs.filter(\.hidden).count != 1 { problems.append("hidden count") }
                case .offTotal: want = off; seen["offTotal", default: 0] += 1
                case .fare(let f): want = on * f; seen["fare", default: 0] += 1
                }
                if want != l.answer { problems.append("answer \(l.answer) ≠ \(want) (\(l.ask))") }
                if l.options.filter({ $0 == l.answer }).count != 1 || Set(l.options).count != l.options.count || l.options.contains(where: { $0 < 0 }) {
                    problems.append("options \(l.options)")
                }
                var peak = l.before
                var y = l.before
                for e in evs { y += e.on ? e.count : -e.count; peak = max(peak, y) }
                if peak > 10 && !l.fog { problems.append("clear windows with \(peak)") }
                if lv == 1 && l.fog == false && evs.contains(where: { !$0.on }) { problems.append("offs at I") }
                r = l.final
                switch l.ask { case .offTotal, .fare: show = true; default: show = false }
            }
        }
        print("OMNIBUS SELFCHECK legs=\(legs) asks=\(seen) problems=\(problems.count) \(Array(Set(problems)).prefix(6))"); fflush(stdout)
    }
    #endif
}

// MARK: - Views

struct OmnibusView: View {
    let onClose: () -> Void
    @StateObject private var model = OmnibusModel()

    var body: some View {
        ArcadeShell(model: model, spec: GameID.omnibus.spec!, accent: Lu.gold, onClose: { LibraryVoice.stop(); onClose() },
                    backdrop: { OBStreetBackdrop() }) {
            GeometryReader { outer in
            // The street scene is laid out at 330 pt and scaled up into whatever height the screen
            // has spare (so a tall phone isn't half empty pavement under the answers).
            let k = min(1.4, max(1, (outer.size.height - 56 - 74 - 200) / 330))
            VStack(spacing: 10) {
                HUDSpace(56)
                Text(model.caption)
                    .font(luFont(model.stage == .watching ? 26 : 22))
                    .foregroundStyle(Color(hex: 0x2b1708))
                    .multilineTextAlignment(.center).lineLimit(2).minimumScaleFactor(0.7)
                    .frame(maxWidth: .infinity, minHeight: 64)
                    .padding(.horizontal, 12)
                    .background(OBSign())
                    // A new caption replaces the old at once: a crossfade laid "5 are riding" over
                    // "2 get on" in the sign for a moment.
                    .transaction { $0.animation = nil }

                // The street runs edge to edge (past the column too, when sideways).
                GeometryReader { geo in
                    OBScene(model: model, size: CGSize(width: geo.size.width / k, height: 330))
                        .scaleEffect(k, anchor: .topLeading)
                }
                .frame(height: 330 * k)
                .padding(.horizontal, -14)
                .ludusBleed()

                answerArea
                Spacer(minLength: 0)
            }
            .padding(.horizontal, 14)
            }
        }
        .onDisappear { model.stop(); LibraryVoice.stop() }
        #if DEBUG
        .onAppear { if ProcessInfo.processInfo.environment["LUDUS_SELFCHECK"] != nil { OmnibusModel.selfCheck() } }
        #endif
    }

    @ViewBuilder private var answerArea: some View {
        if model.stage == .watching {
            HStack(spacing: 8) {
                Image(systemName: "eye.fill")
                Text("Watch the bus!")
            }
            .font(luFont(20, .heavy)).foregroundStyle(Color(hex: 0x3a2410))
            .padding(.horizontal, 20).padding(.vertical, 10)
            .background(Capsule().fill(Color(hex: 0xf3e6c8).opacity(0.9)))
            .frame(height: 96)
        } else {
            VStack(spacing: 10) {
                HStack(spacing: 12) {
                    ForEach(Array(model.route.options.enumerated()), id: \.offset) { i, v in
                        OBChoice(value: v, isAnswer: v == model.route.answer, chosen: model.chosen == i,
                                 revealed: model.stage == .revealed) { model.choose(i) }
                    }
                }
                if model.stage == .revealed {
                    let gotIt = model.chosen.map { model.route.options[$0] == model.route.answer } == true
                    Text((gotIt ? "✓ " : "✗ ") + model.route.sum)
                        .font(luFont(19, .heavy)).foregroundStyle(Color(hex: 0x2b1708))
                        .multilineTextAlignment(.center).lineLimit(3).minimumScaleFactor(0.7)
                        .padding(.vertical, 10).padding(.horizontal, 12)
                        .frame(maxWidth: .infinity)
                        .background(RoundedRectangle(cornerRadius: 16).fill(Color(hex: 0xf6ecd4))
                            .overlay(RoundedRectangle(cornerRadius: 16)
                                .stroke(Color(hex: gotIt ? Lu.mint : Lu.coral), style: answerStroke(gotIt ? .right : .wrong, width: 3))))
                        .transition(.scale(scale: 0.9).combined(with: .opacity))
                }
            }
        }
    }
}

/// A wooden street sign for the caption.
private struct OBSign: View {
    var body: some View {
        RoundedRectangle(cornerRadius: 14)
            .fill(LinearGradient(colors: [Color(hex: 0xf3dfb0), Color(hex: 0xd9b97c)], startPoint: .top, endPoint: .bottom))
            .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(hex: 0x8a5a2b), lineWidth: 3))
            .shadow(color: .black.opacity(0.3), radius: 0, x: 0, y: 4)
    }
}

/// Morning over the city: a warm sky, a sun, clouds; flagstones below the street.
private struct OBStreetBackdrop: View {
    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            ZStack(alignment: .topLeading) {
                LinearGradient(colors: [Color(hex: 0x6fb2e0), Color(hex: 0xcfe6f0), Color(hex: 0xf7e2b8)], startPoint: .top, endPoint: .bottom)
                Circle().fill(Color(hex: 0xfff2c0)).frame(width: 70).position(x: w * 0.18, y: h * 0.2)
                ForEach(0..<3) { i in
                    OBCloud().frame(width: 110, height: 40)
                        .position(x: w * [0.62, 0.86, 0.36][i], y: h * [0.12, 0.24, 0.3][i])
                }
                Canvas { ctx, sz in
                    let top = sz.height * 0.55
                    ctx.fill(Path(CGRect(x: 0, y: top, width: sz.width, height: sz.height - top)), with: .color(Color(hex: 0xb8a27a)))
                    var y = top, row = 0
                    while y < sz.height {
                        var x: CGFloat = row % 2 == 0 ? 0 : -35
                        while x < sz.width {
                            ctx.fill(Path(roundedRect: CGRect(x: x + 2, y: y + 2, width: 66, height: 36), cornerRadius: 6),
                                     with: .color(Color(hex: (row + Int(x / 70)) % 3 == 0 ? 0xcdb88f : 0xc6b086)))
                            x += 70
                        }
                        y += 40; row += 1
                    }
                }
            }
        }
    }
}

private struct OBCloud: View {
    var body: some View {
        ZStack {
            Capsule().fill(Color.white.opacity(0.9)).frame(height: 26).offset(y: 8)
            Circle().fill(Color.white.opacity(0.9)).frame(width: 40).offset(x: -18)
            Circle().fill(Color.white.opacity(0.9)).frame(width: 34).offset(x: 14, y: 2)
        }
    }
}

/// An answer: a bronze-edged token with the number.
private struct OBChoice: View {
    let value: Int
    let isAnswer: Bool, chosen: Bool, revealed: Bool
    let action: () -> Void
    private var fill: UInt { revealed ? (isAnswer ? 0x8fd27f : (chosen ? 0xf08a70 : 0xf6ecd4)) : 0xf6ecd4 }
    var body: some View {
        Button(action: action) {
            Text("\(value)").font(luFont(46)).monospacedDigit()
                .foregroundStyle(Color(hex: 0x2b1708))
                .lineLimit(1).minimumScaleFactor(0.7)
                .frame(maxWidth: .infinity, minHeight: 96)
                .background(RoundedRectangle(cornerRadius: 20).fill(Color(hex: fill))
                    .overlay(RoundedRectangle(cornerRadius: 20).stroke(Color(hex: 0x9a6634), lineWidth: 4))
                    .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(hex: 0x9a6634).opacity(0.35), style: StrokeStyle(lineWidth: 2, dash: [5, 4])).padding(7))
                    .shadow(color: .black.opacity(0.3), radius: 0, x: 0, y: 4))
                .scaleEffect(revealed && isAnswer ? 1.06 : 1)
                // Right and wrong are marked, not only coloured.
                .answerMark(right: revealed && isAnswer, wrong: revealed && chosen && !isAnswer, size: 28)
                .opacity(revealed && !isAnswer && !chosen ? 0.45 : 1)
                .animation(.spring(response: 0.3, dampingFraction: 0.5), value: revealed)
        }
        .buttonStyle(.plain)
        .disabled(revealed)
        .accessibilityLabel("\(value)")
        .accessibilityValue(revealed ? (isAnswer ? "Right answer" : (chosen ? "Wrong" : "")) : "")
    }
}

/// Scene geometry: the road, the bus (moved by `busX`), the kerb.
private struct OBGeo {
    let w: CGFloat, h: CGFloat, busX: CGFloat
    var roadTop: CGFloat { h * 0.62 }
    var curbTop: CGFloat { roadTop + 30 }
    var busW: CGFloat { min(w * 0.64, 260) }
    let busH: CGFloat = 124
    var busCX: CGFloat { w * 0.40 + busX * w }
    var busBottom: CGFloat { roadTop + 6 }
    var busTop: CGFloat { busBottom - busH }
    var busLeft: CGFloat { busCX - busW / 2 }
    var busRight: CGFloat { busCX + busW / 2 }
    var door: CGPoint { CGPoint(x: busLeft + 23, y: busBottom - 40) }
    var winLeft: CGFloat { busLeft + 44 }
    func seat(_ i: Int) -> CGPoint {
        let col = i % 5, row = i / 5
        return CGPoint(x: winLeft + (busRight - 8 - winLeft) * (CGFloat(col) + 0.5) / 5, y: busTop + 36 + CGFloat(row) * 36)
    }
    func curb(_ k: Int, wide: Bool) -> CGPoint {
        CGPoint(x: wide ? 60 + CGFloat(k) * 100 : 30 + CGFloat(k) * 46, y: curbTop + (h - curbTop) / 2)
    }
    func point(_ t: OBToken) -> CGPoint {
        switch t.loc {
        case .curb(let k): return curb(k, wide: t.faces.count > 1)
        case .away(let k): let p = curb(k, wide: t.faces.count > 1); return CGPoint(x: p.x - w * 0.55, y: p.y)
        case .door, .inside: return door
        case .seat(let i): return seat(i)
        }
    }
}

private struct OBScene: View {
    @ObservedObject var model: OmnibusModel
    let size: CGSize

    var body: some View {
        let g = OBGeo(w: size.width, h: size.height, busX: model.busX)
        let fog = model.route.fog
        let misted = fog && !model.lifted
        let seated = model.tokens.filter { if case .seat = $0.loc { return true }; return false }
            .sorted { a, b in if case .seat(let i) = a.loc, case .seat(let j) = b.loc { return i < j }; return false }
        ZStack(alignment: .topLeading) {
            // the city behind the street
            OBFacades(w: size.width, base: g.roadTop)
            // road (cobbles), kerb, pavement
            Rectangle().fill(Color(hex: 0x6e655c)).frame(height: g.curbTop - g.roadTop).offset(y: g.roadTop)
            HStack(spacing: 4) {
                ForEach(0..<Int(size.width / 22) + 1, id: \.self) { _ in
                    RoundedRectangle(cornerRadius: 4).fill(Color(hex: 0x857a6e)).frame(width: 18, height: 10)
                }
            }
            .frame(width: size.width, alignment: .leading).offset(y: g.roadTop + 10)
            Rectangle().fill(Color(hex: 0xb8a27a)).frame(height: size.height - g.curbTop).offset(y: g.curbTop)
            Rectangle().fill(Color(hex: 0xe2d3b0)).frame(height: 6).offset(y: g.curbTop)
            // the stop: a post with a sign
            // (Inset so the sign's board and its rim sit wholly on the screen.)
            Capsule().fill(Color(hex: 0x6b4423)).frame(width: 6, height: 60).position(x: size.width - 40, y: g.curbTop + 40)
            VStack(spacing: 0) {
                Text("STATIO").font(luSerif(11, .black)).foregroundStyle(Color(hex: 0x2b1708))
                Image(systemName: "bus.fill").font(.system(size: 14, weight: .bold)).foregroundStyle(Color(hex: 0x8a2a1c))
            }
            .frame(width: 52, height: 36)
            .background(RoundedRectangle(cornerRadius: 6).fill(Color(hex: Lu.gold)).overlay(RoundedRectangle(cornerRadius: 6).stroke(Color(hex: 0x6b4423), lineWidth: 2)))
            .position(x: size.width - 40, y: g.curbTop + 8)

            OBBus(g: g, fog: misted, badge: model.busBadge, cheer: model.cheer)
            // where a right answer bursts: the middle of the bus
            Color.clear.frame(width: 2, height: 2)
                .position(x: g.busCX, y: g.busTop + g.busH * 0.4)
                .feelAnchor { model.busAnchor = $0 }

            ForEach(model.tokens) { t in
                let num = model.stage == .revealed && !fog ? seated.firstIndex(where: { $0.id == t.id }).map { $0 + 1 } : nil
                let seat = seated.firstIndex(where: { $0.id == t.id })
                OBTokenView(token: t, count: num, cheer: model.cheer, hopDelay: Double(seat ?? 0) * 0.035)
                    .position(g.point(t))
                    .opacity(t.loc == .inside || { if case .away = t.loc { return true }; return false }() ? 0 : 1)
                    .scaleEffect(t.loc == .inside ? 0.6 : 1)
                    .transition(.opacity)
            }
        }
        .frame(width: size.width, height: size.height)
    }
}

private struct OBTokenView: View {
    let token: OBToken
    let count: Int?
    var cheer = 0
    var hopDelay: Double = 0
    @State private var check = false
    var body: some View {
        HStack(spacing: token.faces.count > 3 ? -14 : -10) {
            ForEach(Array(token.faces.enumerated()), id: \.offset) { k, f in
                // In a window you see a face; on the street, the whole person walking.
                if case .seat = token.loc { Text(f).font(.system(size: 34)) }
                else if token.hidden {
                    // a shadowy crowd — how many is the question, so it can't be counted
                    Text(obWalkers[(token.id + k) % obWalkers.count]).font(.system(size: 50))
                        .colorMultiply(.black).opacity(0.55).blur(radius: 1.5)
                } else { Text(obWalkers[(token.id + k) % obWalkers.count]).font(.system(size: 50)) }
            }
        }
        .overlay(alignment: .topTrailing) {
            if let b = token.badge {
                Text(b).font(luFont(14, .heavy)).foregroundStyle(Color(hex: Lu.inkDark))
                    .padding(.horizontal, 6).padding(.vertical, 2)
                    .background(Capsule().fill(Color(hex: Lu.gold)))
                    .offset(x: 10, y: -10)
            }
        }
        .overlay(alignment: .top) {
            if let c = count {
                Text("\(c)").font(luFont(15, .heavy)).foregroundStyle(Color(hex: Lu.inkDark))
                    .frame(width: 22, height: 22).background(Circle().fill(Color(hex: Lu.gold)))
                    .offset(y: -20)
                    .transition(.scale.combined(with: .opacity))
            }
        }
        // a right answer: each rider hops and a ✓ pops over the face
        .overlay(alignment: .bottomTrailing) {
            if check {
                Image(systemName: "checkmark.circle.fill")
                    .font(.system(size: 17, weight: .black))
                    .foregroundStyle(.white, Color(hex: 0x3f9e4a))
                    .offset(x: 6, y: 4)
                    .transition(.scale(scale: 0.2).combined(with: .opacity))
            }
        }
        .feelHop(cheer, height: 10, delay: hopDelay)
        .onChange(of: cheer) { _ in
            guard cheer > 0 else { return }
            DispatchQueue.main.asyncAfter(deadline: .now() + hopDelay) {
                withAnimation(.spring(response: 0.25, dampingFraction: 0.5)) { check = true }
            }
            DispatchQueue.main.asyncAfter(deadline: .now() + 1.1 + hopDelay) {
                withAnimation(.easeIn(duration: 0.25)) { check = false }
            }
        }
    }
}

/// The donkey-bus: a terracotta carriage with a gold canopy, windows, a door, cart wheels.
private struct OBBus: View {
    let g: OBGeo
    let fog: Bool
    let badge: String?
    var cheer = 0

    var body: some View {
        let wheelR: CGFloat = 19
        let spin = Angle.radians(Double(g.busX * g.w / wheelR))
        ZStack(alignment: .topLeading) {
            // shafts to the donkey
            Path { p in p.move(to: CGPoint(x: g.busRight - 4, y: g.busBottom - 34)); p.addLine(to: CGPoint(x: g.busRight + 34, y: g.busBottom - 26)) }
                .stroke(Color(hex: 0x6b4423), lineWidth: 5)
            Text("🫏").font(.system(size: 54)).scaleEffect(x: -1, y: 1)
                .feelHop(cheer, height: 16)
                .position(x: g.busRight + 42, y: g.busBottom - 22)
            // body
            RoundedRectangle(cornerRadius: 14)
                .fill(LinearGradient(colors: [Color(hex: Lu.coral), Color(hex: 0xa9452f)], startPoint: .top, endPoint: .bottom))
                .frame(width: g.busW, height: g.busH)
                .offset(x: g.busLeft, y: g.busTop)
            // canopy
            RoundedRectangle(cornerRadius: 6).fill(Color(hex: Lu.gold))
                .frame(width: g.busW + 14, height: 14)
                .offset(x: g.busLeft - 7, y: g.busTop - 8)
            // windows (fogged from Gradus III)
            RoundedRectangle(cornerRadius: 8)
                .fill(fog ? LinearGradient(colors: [Color(hex: 0xf4f6f8), Color(hex: 0xc8d3de)], startPoint: .topLeading, endPoint: .bottomTrailing)
                          : LinearGradient(colors: [Color(hex: 0xbfe3f0), Color(hex: 0xbfe3f0)], startPoint: .top, endPoint: .bottom))
                .overlay {
                    if fog {
                        // steamed-up glass: soft blooms and a couple of wiped streaks
                        ZStack {
                            ForEach(0..<5) { i in
                                Ellipse().fill(Color.white.opacity(0.7))
                                    .frame(width: [70, 50, 64, 44, 58][i], height: [30, 24, 28, 22, 26][i])
                                    .offset(x: [-60, 10, 62, -20, 40][i], y: [-14, 18, -6, 10, 20][i])
                            }
                            ForEach(0..<3) { i in
                                Capsule().fill(Color.white.opacity(0.85)).frame(width: 46, height: 4)
                                    .rotationEffect(.degrees(-24)).offset(x: CGFloat(i * 54 - 54), y: -22 + CGFloat(i * 6))
                            }
                        }
                        .blur(radius: 3)
                    }
                }
                .clipShape(RoundedRectangle(cornerRadius: 8))
                .frame(width: g.busRight - 8 - g.winLeft, height: 76)
                .offset(x: g.winLeft, y: g.busTop + 12)
            // door
            RoundedRectangle(cornerRadius: 5).fill(Color(hex: 0x6b4423))
                .overlay(RoundedRectangle(cornerRadius: 5).stroke(Color(hex: Lu.gold), lineWidth: 2))
                .frame(width: 30, height: 84)
                .offset(x: g.busLeft + 8, y: g.busTop + 16)
            // gold stripe
            Rectangle().fill(Color(hex: Lu.gold).opacity(0.8))
                .frame(width: g.busRight - 6 - g.winLeft, height: 4)
                .offset(x: g.winLeft, y: g.busBottom - 18)
            ForEach([g.busLeft + 44, g.busRight - 40], id: \.self) { x in
                OBWheel(r: wheelR).rotationEffect(spin).position(x: x, y: g.busBottom)
            }
            if let b = badge {
                Text("👥 \(b)").font(luFont(22)).foregroundStyle(Color(hex: Lu.inkDark))
                    .padding(.horizontal, 12).padding(.vertical, 4)
                    .background(Capsule().fill(Color(hex: Lu.gold)).overlay(Capsule().stroke(Color(hex: Lu.inkDark).opacity(0.4), lineWidth: 2)))
                    .position(x: g.busCX, y: g.busTop - 30)
                    .transition(.scale.combined(with: .opacity))
            }
        }
    }
}

private struct OBWheel: View {
    let r: CGFloat
    var body: some View {
        ZStack {
            Circle().fill(Color(hex: 0x3b2a1a))
            Circle().stroke(Color(hex: 0xc89a5a), lineWidth: 4)
            ForEach(0..<4) { i in
                Capsule().fill(Color(hex: 0xc89a5a)).frame(width: 3, height: r * 2 - 4).rotationEffect(.degrees(Double(i) * 45))
            }
        }
        .frame(width: r * 2, height: r * 2)
    }
}

/// A row of Roman town houses (insulae) behind the street: ochre and terracotta walls, shuttered
/// windows, tiled roof edges, an arched shop front.
private struct OBFacades: View {
    let w: CGFloat
    let base: CGFloat
    var body: some View {
        let cols: [UInt] = [0xd99a5a, 0xe6c288, 0xc9714a, 0xe0b070]
        let widths: [CGFloat] = [0.3, 0.26, 0.24, 0.3]
        let heights: [CGFloat] = [0.78, 0.62, 0.86, 0.7]
        ZStack(alignment: .topLeading) {
            ForEach(0..<4) { i in
                let x0 = w * widths.prefix(i).reduce(0, +)
                let bw = w * widths[i], bh = base * heights[i]
                ZStack(alignment: .top) {
                    Rectangle().fill(Color(hex: cols[i]))
                    Rectangle().fill(Color(hex: 0x9a4426)).frame(height: 10)
                    VStack(spacing: 14) {
                        ForEach(0..<max(1, Int(bh / 60)), id: \.self) { _ in
                            HStack(spacing: 14) {
                                ForEach(0..<2, id: \.self) { _ in
                                    RoundedRectangle(cornerRadius: 3).fill(Color(hex: 0x4a2c1a).opacity(0.8)).frame(width: 18, height: 24)
                                        .overlay(Rectangle().fill(Color(hex: 0x7a8a4a)).frame(width: 22, height: 4).offset(y: 14))
                                }
                            }
                        }
                    }
                    .padding(.top, 24)
                    if i == 2 {
                        ArchShape().fill(Color(hex: 0x3a2014).opacity(0.85)).frame(width: 46, height: 54)
                            .frame(maxHeight: .infinity, alignment: .bottom)
                    }
                }
                .frame(width: bw + 1, height: bh)
                .offset(x: x0, y: base - bh)
            }
        }
        .frame(width: w, height: base, alignment: .topLeading)
    }
}

private struct ArchShape: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.maxY))
        p.addLine(to: CGPoint(x: r.minX, y: r.minY + r.width / 2))
        p.addArc(center: CGPoint(x: r.midX, y: r.minY + r.width / 2), radius: r.width / 2, startAngle: .degrees(180), endAngle: .degrees(0), clockwise: false)
        p.addLine(to: CGPoint(x: r.maxX, y: r.maxY))
        p.closeSubpath()
        return p
    }
}
