import SwiftUI

// MARK: - Pharos Beam  (Globe Trotters · spinner)
//
// You keep the Pharos of Alexandria on a black night. Ships out on the sea can't see the rocks;
// each one calls where it is, and you swing the great beam onto it (drag, let go to lock). A lit
// ship sails in along your beam, past the rocks, into the harbour (the tally on the footer counts
// them home). Light the wrong patch of sea and the dark ship strikes a rock — then the beam swings
// to where it really was, so every miss shows the answer. The disc is the real chart around
// Alexandria (Mercator, so on-chart directions are true compass directions).
//
// Continuous difficulty (tuned off `d`, never the level) — kinds of call fade in by tier, old kinds
// stay as review:
//   1    the ship is VISIBLE; "a ship from the TOP ⬆️ (North)"; N E S W printed
//   2    ships hide in the dark — NORTH / SOUTH / EAST / WEST off the rose
//   3    8 directions (NORTH-EAST …)
//   4    the rose (and chart) is turned 90/180/270° — find N first
//   5    turned by any 45° step; 8 directions
//   6    "a ship from Rome" — Mediterranean places relative to Alexandria
//   7    bearings in degrees (045°, 270°…) on 45° steps, a degree ring round the rim
//   7.8  bearings on 30° steps (12 spots)
//   8.6  NAVIGATOR: "a ship at 300°, 200 miles" on a close chart with range rings every 100 miles
//        — bearing AND distance: drag the beam out to the ship's ring.
// The printed letters go away step by step, so the rose has to be READ, not letter-matched:
//   every label while a kind is new → only N, E, S, W (on an 8-point rose, from d 3.8) → only N
//   (the unturned rose from d 3, and ALWAYS once the rose turns: the letters never turn with it)
//   → no letters at all, just the red north point (from d 7). Degree rounds: 0/90/180/270 → only
//   "N 0°" (from d 7.8).
// From d 8 the place / degree calls may come on a turned rose too (chance → 60 % by d 10). The call
// is read aloud; a patience clock appears only at d 9.4 (0.8 after the navigator kind lands) — a
// generous 25 s, tightening to 12 s by d 11 — and never runs until the call has been read.

private enum PBLabels { case four, eight, cardinal, north, none, degrees, degNorth }

private struct PBPlace {
    let name: String, flag: String
    let sector: Int         // 0 = N, 1 = NE … 7 = NW (true bearing from Alexandria)
    let lat: Double, lon: Double
    var caravan = false     // inland: a camel caravan, not a ship
}

/// Every place sits well inside its 45° sector by BOTH the great-circle and the rhumb (map)
/// bearing from Alexandria (31.20 N, 29.92 E) — ≥ 8° from any sector edge; bearings in degrees:
/// Rome 312 · Athens 325 · Crete (Knossos) 317 · Byzantium 356 · Cyprus 33 · Antioch 44 ·
/// Petra 99 · Giza 139 · Mt Sinai 126 · Abu Simbel 170 · Kharga 174 · Leptis Magna 280 · Benghazi 279.
private let pbPlaces: [PBPlace] = [
    PBPlace(name: "Rome", flag: "🇮🇹", sector: 7, lat: 41.9, lon: 12.5),
    PBPlace(name: "Athens", flag: "🇬🇷", sector: 7, lat: 37.98, lon: 23.73),
    PBPlace(name: "Crete", flag: "🇬🇷", sector: 7, lat: 35.3, lon: 25.16),
    PBPlace(name: "Byzantium", flag: "🇹🇷", sector: 0, lat: 41.01, lon: 28.98),
    PBPlace(name: "Cyprus", flag: "🇨🇾", sector: 1, lat: 35.0, lon: 33.0),
    PBPlace(name: "Antioch", flag: "🇹🇷", sector: 1, lat: 36.2, lon: 36.16),
    PBPlace(name: "Petra", flag: "🇯🇴", sector: 2, lat: 30.33, lon: 35.44, caravan: true),
    PBPlace(name: "the Pyramids", flag: "🇪🇬", sector: 3, lat: 29.98, lon: 31.13, caravan: true),
    PBPlace(name: "Mount Sinai", flag: "🇪🇬", sector: 3, lat: 28.54, lon: 33.97, caravan: true),
    PBPlace(name: "Abu Simbel", flag: "🇪🇬", sector: 4, lat: 22.34, lon: 31.63),
    PBPlace(name: "Kharga Oasis", flag: "🇪🇬", sector: 4, lat: 25.45, lon: 30.55, caravan: true),
    PBPlace(name: "Leptis Magna", flag: "🇱🇾", sector: 6, lat: 32.64, lon: 14.29),
    PBPlace(name: "Benghazi", flag: "🇱🇾", sector: 6, lat: 32.12, lon: 20.07),
]

private let pbNames8 = ["NORTH", "NORTH-EAST", "EAST", "SOUTH-EAST", "SOUTH", "SOUTH-WEST", "WEST", "NORTH-WEST"]
private let pbShort8 = ["N", "NE", "E", "SE", "S", "SW", "W", "NW"]

// MARK: The chart

private enum PBChart {
    static let alex = GeoAtlas.point(lat: 31.2, lon: 29.92)
    /// The wide chart (compass rounds): map units from Alexandria to the disc's edge (~1,300 miles).
    static let wide: CGFloat = 62
    /// Statute miles per map unit at Alexandria's latitude (0.36° of longitude × 69.17 mi × cos 31.2°).
    static let milesPerUnit: Double = 0.36 * 69.17 * cos(31.2 * .pi / 180)
    /// The navigator's close chart: rings every 100 miles, the 400-mile ring at 0.87 of the radius.
    static let ringStep: Double = 0.87 / 4                 // fraction of the radius per 100 miles
    static let close: CGFloat = CGFloat(400 / 0.87 / milesPerUnit)
    /// The map point under a true bearing / fraction of the radius, on a chart of `span`.
    static func point(bearing b: Double, frac f: Double, span: CGFloat) -> CGPoint {
        let r = b * .pi / 180
        return CGPoint(x: alex.x + CGFloat(sin(r) * f) * span, y: alex.y - CGFloat(cos(r) * f) * span)
    }
    /// Open water (not land, nor within ~`margin` map units of it).
    static func atSea(_ p: CGPoint, margin: CGFloat) -> Bool {
        if LH.country(at: p) != nil { return false }
        for k in 0..<8 {
            let a = Double(k) / 8 * 2 * .pi
            if LH.country(at: CGPoint(x: p.x + CGFloat(cos(a)) * margin, y: p.y + CGFloat(sin(a)) * margin)) != nil { return false }
        }
        return true
    }
}

private struct PBRock { let bearing: Double, frac: Double, size: CGFloat, seed: Int }

private struct PBRound {
    var kind = 0
    var bearings: [Double]          // true bearings of the candidate spots
    var radii: [Double] = []        // fraction of the radius of each spot (empty = the outer ring)
    var answer: Int
    var rose: Double = 0            // screen rotation of North (clockwise degrees)
    var fog = true
    var labels: PBLabels = .four
    var lead = "A ship from the"
    var title = ""
    var sub = ""
    var traveller = "⛵️"
    var mapStrong = false
    var ticks = 0                   // degree ticks round the rim: 0, 8 (45°) or 12 (30°) majors
    var miles: Int? = nil           // navigator: the answer's distance
    var rocks: [PBRock] = []

    var nav: Bool { miles != nil }
    var caravan: Bool { traveller == "🐪" }
    var span: CGFloat { nav ? PBChart.close : PBChart.wide }
    var degrees: Bool { labels == .degrees || labels == .degNorth || ticks > 0 }
    func screen(_ i: Int) -> Double { rose + bearings[i] }
    func radius(_ i: Int) -> Double { radii.isEmpty ? (bearings.count > 8 ? 0.84 : 0.82) : radii[i] }

    /// The call read aloud ("A ship from the north!", "A ship at 300 degrees, 200 miles out!").
    var spoken: String {
        if let miles { return "A ship at \(Int(bearings[answer])) degrees, \(miles) miles out!" }
        if degrees { return "\(lead) \(Int(bearings[answer])) degrees!" }
        let t = title.filter { $0.isLetter || $0.isNumber || $0 == " " || $0 == "-" }
            .replacingOccurrences(of: "-", with: " ").trimmingCharacters(in: .whitespaces).lowercased()
        return "\(lead) \(t)!"
    }
    var answerName: String {
        let b = bearings[answer]
        if let miles { return "\(pbDeg(b)), \(miles) miles" }
        if degrees { return pbDeg(b) }
        return pbNames8[Int((b / 45).rounded()) % 8]
    }
}

private func pbDeg(_ b: Double) -> String { String(format: "%03.0f°", b) }

/// Signed shortest turn from a to b, degrees.
private func pbDelta(_ a: Double, _ b: Double) -> Double {
    var d = (b - a).truncatingRemainder(dividingBy: 360)
    if d > 180 { d -= 360 }; if d < -180 { d += 360 }
    return d
}

/// A probability that ramps from 0 at `from` to `p` at `to` (the model's `chance`, for a given d).
private func pbChance(_ p: Double, _ d: Double, from: Double, to: Double) -> Bool {
    Double.random(in: 0..<1) < p * max(0, min(1, (d - from) / (to - from)))
}

/// How to find a direction when only some letters are printed.
private func pbHint(_ i8: Int, _ labels: PBLabels) -> String {
    switch labels {
    case .four, .eight: return "Find \(pbShort8[i8]) on the compass"
    case .cardinal:
        return i8 % 2 == 0 ? "Find \(pbShort8[i8]) on the compass" : "Halfway between \(pbShort8[i8 - 1]) and \(pbShort8[(i8 + 1) % 8])"
    default:
        return ["Find the red N point", "Halfway from N round to E", "E is a quarter-turn right of N", "Halfway from E round to S",
                "S is straight across from N", "Halfway from S round to W", "W is a quarter-turn left of N", "Halfway from W round to N"][i8]
    }
}

/// `kind` 0…8 (see the header) at difficulty `d`; `turned` puts the harder kinds on a turned rose.
private func makeRound(_ kind: Int, d: Double, turned: Bool = false) -> PBRound {
    let four: [Double] = [0, 90, 180, 270]
    let eight: [Double] = (0..<8).map { Double($0) * 45 }
    let anyTurn = Double(Int.random(in: 1...7) * 45)
    // Turned roses never carry E/S/W (the letters would just turn with the answer); late on, not even N.
    let turnedLabels: PBLabels = pbChance(1, d, from: 7, to: 9) ? .none : .north
    var r: PBRound
    switch kind {
    case 0:
        let i = Int.random(in: 0..<4)
        let words = [("TOP", "⬆️"), ("RIGHT", "➡️"), ("BOTTOM", "⬇️"), ("LEFT", "⬅️")][i]
        r = PBRound(bearings: four, answer: i, fog: false, title: "\(words.0) \(words.1)", sub: "That's \(pbNames8[i * 2])!")
    case 1:
        let i = Int.random(in: 0..<4)
        let labels: PBLabels = pbChance(1, d, from: 3, to: 4.5) ? (pbChance(1, d, from: 7, to: 9) ? .none : .north) : .four
        r = PBRound(bearings: four, answer: i, labels: labels, title: pbNames8[i * 2], sub: pbHint(i * 2, labels))
    case 2:
        let i = Int.random(in: 0..<8)
        var labels: PBLabels = pbChance(1, d, from: 3.8, to: 5) ? .cardinal : .eight
        if labels == .cardinal && pbChance(1, d, from: 5.5, to: 7) { labels = pbChance(1, d, from: 7, to: 9) ? .none : .north }
        r = PBRound(bearings: eight, answer: i, labels: labels, title: pbNames8[i], sub: pbHint(i, labels))
    case 3:
        let i = Int.random(in: 0..<4)
        r = PBRound(bearings: four, answer: i, rose: Double(Int.random(in: 1...3) * 90), labels: turnedLabels,
                    title: pbNames8[i * 2], sub: "Chart turned! " + pbHint(i * 2, .north))
    case 4:
        let i = Int.random(in: 0..<8)
        r = PBRound(bearings: eight, answer: i, rose: anyTurn, labels: turnedLabels, title: pbNames8[i],
                    sub: i == 0 ? "Find the red N point" : "Find N first! " + pbHint(i, .north))
    case 5:
        let p = pbPlaces.randomElement()!
        let rose: Double = turned ? anyTurn : 0
        let labels: PBLabels = turned ? turnedLabels : (pbChance(1, d, from: 6.8, to: 8) ? .north : .cardinal)
        // The ship waits where the place really lies on the drawn chart: its true (map) bearing and
        // distance (clamped to stay clear of the tower and inside the rim); the other seven spots sit
        // at the same distance, 45° apart from it, so neither the ring nor the spacing gives it away.
        let mp = GeoAtlas.point(lat: p.lat, lon: p.lon)
        let dx = Double(mp.x - PBChart.alex.x), dy = Double(mp.y - PBChart.alex.y)
        let off = pbDelta(Double(p.sector) * 45, atan2(dx, -dy) * 180 / .pi)
        let frac = min(0.95, max(0.4, hypot(dx, dy) / Double(PBChart.wide)))
        r = PBRound(bearings: eight.map { ($0 + off + 360).truncatingRemainder(dividingBy: 360) },
                    radii: Array(repeating: frac, count: 8), answer: p.sector, rose: rose, labels: labels,
                    lead: p.caravan ? "A caravan from" : "A ship from",
                    title: "\(p.name.prefix(1).uppercased() + p.name.dropFirst()) \(p.flag)",
                    sub: "Which way is it from Alexandria?", traveller: p.caravan ? "🐪" : "⛵️", mapStrong: true)
    case 6:
        let i = Int.random(in: 0..<8)
        let labels: PBLabels = turned || pbChance(1, d, from: 7.8, to: 9) ? .degNorth : .degrees
        r = PBRound(bearings: eight, answer: i, rose: turned ? anyTurn : 0, labels: labels, lead: "A ship at bearing",
                    title: pbDeg(eight[i]), sub: "0° is North · count clockwise", ticks: 8)
    case 7:
        let b = (0..<12).map { Double($0) * 30 }
        let i = Int.random(in: 0..<12)
        let labels: PBLabels = turned || pbChance(1, d, from: 8.6, to: 9.6) ? .degNorth : .degrees
        r = PBRound(bearings: b, answer: i, rose: turned ? Double(Int.random(in: 1...11) * 30) : 0, labels: labels,
                    lead: "A ship at bearing", title: pbDeg(b[i]), sub: "0° is North · count clockwise", ticks: 12)
    default:
        r = makeNavRound(d: d, turned: turned)
    }
    r.kind = kind
    // A spot out over the desert is a camel caravan, a spot on open water a ship (the chart is real:
    // south is Egypt) — whatever the place, the picture matches the chart under it.
    if PBChart.atSea(PBChart.point(bearing: r.bearings[r.answer], frac: r.radius(r.answer), span: r.span), margin: 0) {
        r.traveller = "⛵️"
        r.lead = r.lead.replacingOccurrences(of: "A caravan", with: "A ship")
    } else {
        r.traveller = "🐪"
        r.lead = r.lead.replacingOccurrences(of: "A ship", with: "A caravan")
    }
    r.rocks = pbRocks(for: r)
    return r
}

/// NAVIGATOR: the ship's bearing AND distance on the close chart. The answer and five decoys sit on
/// open water on the 200/300/400-mile rings, 30° apart — two on the answer's bearing at other
/// distances, two at the answer's distance on other bearings — so both numbers matter.
private func makeNavRound(d: Double, turned: Bool) -> PBRound {
    struct S: Hashable { let b: Int, ring: Int }                     // ring 2…4 = 200…400 miles
    func pos(_ s: S) -> CGPoint {
        let f = Double(s.ring) * PBChart.ringStep
        let a = (Double(s.b) - 90) * .pi / 180
        return CGPoint(x: cos(a) * f, y: sin(a) * f)
    }
    func ok(_ s: S) -> Bool {
        PBChart.atSea(PBChart.point(bearing: Double(s.b), frac: Double(s.ring) * PBChart.ringStep, span: PBChart.close), margin: 0.7)
    }
    func apart(_ s: S, _ list: [S]) -> Bool {
        list.allSatisfy { t in let a = pos(s), b = pos(t); return hypot(a.x - b.x, a.y - b.y) > 0.21 }
    }
    let sea = (0..<12).flatMap { b in (2...4).map { S(b: b * 30, ring: $0) } }.filter(ok)
    let ans = sea.randomElement()!
    var spots = [ans]
    let sameB = sea.filter { $0.b == ans.b && $0.ring != ans.ring }.shuffled()
    let sameR = sea.filter { $0.ring == ans.ring && $0.b != ans.b }.shuffled()
    for s in sameB.prefix(2) + sameR.prefix(2) + sea.shuffled() where spots.count < 6 && !spots.contains(s) && apart(s, spots) {
        spots.append(s)
    }
    spots.shuffle()
    let ai = spots.firstIndex(of: ans)!
    let rose: Double = turned ? Double(Int.random(in: 1...11) * 30) : 0
    let labels: PBLabels = turned || pbChance(1, d, from: 9.6, to: 10.6) ? .degNorth : .degrees
    return PBRound(bearings: spots.map { Double($0.b) }, radii: spots.map { Double($0.ring) * PBChart.ringStep },
                   answer: ai, rose: rose, labels: labels, lead: "A ship calls at", title: "\(pbDeg(Double(ans.b))) · \(ans.ring * 100) mi",
                   sub: "Bearing from the Pharos · rings every 100 miles", mapStrong: true, ticks: 12, miles: ans.ring * 100)
}

/// Rocks in the dark water: never on a ship's spot or on the lane it sails in along, never on land.
private func pbRocks(for r: PBRound) -> [PBRock] {
    var out: [PBRock] = []
    let want = r.nav ? 7 : 6
    for _ in 0..<120 where out.count < want {
        let b = Double.random(in: 0..<360), f = Double.random(in: r.nav ? 0.25...0.95 : 0.36...0.95)
        let a = (b - 90) * .pi / 180
        let p = CGPoint(x: cos(a) * f, y: sin(a) * f)
        let clear = r.bearings.indices.allSatisfy { i in
            let sa = (r.bearings[i] - 90) * .pi / 180, sf = r.radius(i)
            let s = CGPoint(x: cos(sa) * sf, y: sin(sa) * sf)
            // distance from the rock to the lane (segment centre → spot)
            let t = max(0, min(1, (p.x * s.x + p.y * s.y) / max(1e-6, s.x * s.x + s.y * s.y)))
            return hypot(p.x - s.x * t, p.y - s.y * t) > 0.13
        }
        guard clear, out.allSatisfy({ hypot(cos(($0.bearing - 90) * .pi / 180) * $0.frac - p.x,
                                             sin(($0.bearing - 90) * .pi / 180) * $0.frac - p.y) > 0.16 }),
              PBChart.atSea(PBChart.point(bearing: b, frac: f, span: r.span), margin: r.nav ? 0.4 : 1.2) else { continue }
        out.append(PBRock(bearing: b, frac: f, size: CGFloat.random(in: 0.8...1.25), seed: Int.random(in: 0..<1000)))
    }
    return out
}

#if DEBUG
/// Recomputes every place's bearing from Alexandria — great-circle AND rhumb (the map's) — and
/// checks both sit ≥ 8° inside the stated 45° sector; then (LUDUS_SELFCHECK) deals many rounds of
/// every kind and checks each one: one answer, distinct spots, labels never turned with the rose,
/// navigator ships and decoys on open water at distinct (bearing, ring) spots.
private func pbSelfCheck() {
    let (la1, lo1) = (31.20 * Double.pi / 180, 29.92 * Double.pi / 180)
    func merc(_ la: Double) -> Double { log(tan(.pi / 4 + la / 2)) }
    for p in pbPlaces {
        let la2 = p.lat * .pi / 180, lo2 = p.lon * .pi / 180
        let gc = atan2(sin(lo2 - lo1) * cos(la2), cos(la1) * sin(la2) - sin(la1) * cos(la2) * cos(lo2 - lo1)) * 180 / .pi
        let rh = atan2(lo2 - lo1, merc(la2) - merc(la1)) * 180 / .pi
        for b in [gc, rh] {
            let off = abs(pbDelta(Double(p.sector) * 45, b))
            precondition(off <= 22.5 - 8, "Pharos: \(p.name) bearing \(b) not inside sector \(p.sector)")
        }
    }
    guard ProcessInfo.processInfo.environment["LUDUS_SELFCHECK"] != nil else { print("Pharos self-check OK: \(pbPlaces.count) places"); return }
    var n = 0
    let t0 = Date()
    for kind in 0...8 {
        for k in 0..<150 {
            let d = 1 + Double(k % 11)
            let r = makeRound(kind, d: d, turned: k % 2 == 0)
            precondition(r.bearings.indices.contains(r.answer), "Pharos: answer out of range")
            let spots = r.bearings.indices.map { "\(Int(r.bearings[$0]))/\(r.radius($0))" }
            precondition(Set(spots).count == spots.count, "Pharos: two spots in one place")
            if r.rose.truncatingRemainder(dividingBy: 360) != 0 {
                precondition([.north, .none, .degNorth].contains(r.labels), "Pharos: letters printed on a turned rose")
            }
            if kind == 5 {
                precondition(Set(r.radii).count == 1, "Pharos: place spots at different distances")
            }
            if let miles = r.miles {
                precondition(r.bearings.count >= 4, "Pharos: too few navigator spots")
                precondition(r.bearings.allSatisfy { abs(pbDelta($0, 195)) > 20 }, "Pharos: navigator spot under the ring labels")
                for i in r.bearings.indices {
                    let p = PBChart.point(bearing: r.bearings[i], frac: r.radius(i), span: PBChart.close)
                    precondition(PBChart.atSea(p, margin: 0.7), "Pharos: navigator spot on land")
                }
                precondition(Int((r.radius(r.answer) / PBChart.ringStep).rounded()) * 100 == miles, "Pharos: miles mismatch")
                precondition(r.title.hasPrefix(pbDeg(r.bearings[r.answer])), "Pharos: call doesn't match the answer")
            }
            n += 1
        }
    }
    print("SELFCHECK pharosBeam OK: \(pbPlaces.count) places, \(n) rounds dealt in \(String(format: "%.2f", Date().timeIntervalSince(t0))) s")
}
#endif

@MainActor
private final class PharosModel: ArcadeModel {
    enum Outcome { case none, lit, missed }
    @Published var round = makeRound(0, d: 1)
    @Published var beam: Double = 0          // screen angle, unwrapped (so springs take the short way)
    @Published var reach: Double = 1         // navigator: how far out the beam reaches (fraction of R)
    @Published var chosen: Int?
    @Published var outcome: Outcome = .none
    @Published var showAnswer = false
    @Published var sailing = false           // the lit ship sailing in to the harbour
    @Published var roundID = 0
    @Published var tLeft: Double = 0
    @Published var perQ: Double = 0
    @Published var clockOn = false
    @Published var home = 0                  // ships brought safely into harbour this run
    @Published var docked = 0                // bumps as each lit ship reaches the harbour (ripple + counter pop)
    /// The sea disc's frame in the shell's space (the view reports it), for the burst point.
    var discFrame: CGRect = .zero
    private var locked = false
    private var humAt = Date.distantPast
    private var humAngle: Double = 0

    /// About 75 s a level for a child: ~6 s a ship at I → 9 s by VI: 10, then 8 from IV (60–75 s).
    override func perLevel(_ level: Int) -> Int { level <= 3 ? 10 : 8 }

    init() {
        super.init(key: GameID.pharosBeam.rawValue)
        #if DEBUG
        pbSelfCheck()
        #endif
    }

    override func onBegin() { home = 0; docked = 0; next() }

    private func roll() -> PBRound {
        var kind = tier([1, 2, 3, 4, 5, 6, 7, 7.8, 8.6])
        #if DEBUG
        if let k = Int(ProcessInfo.processInfo.environment["LUDUS_PB_KIND"] ?? "") { kind = k }
        #endif
        let turned = kind >= 5 && (kind == 8 ? chance(0.5, from: 9.2, to: 10.6) : chance(0.6, from: 8, to: 10))
        return makeRound(kind, d: d, turned: turned)
    }

    func next() {
        var r = roll()
        // Don't repeat the same spot twice running.
        if r.answer == round.answer && r.bearings.count == round.bearings.count && roundID > 0 { r = roll() }
        round = r
        chosen = nil; outcome = .none; showAnswer = false; sailing = false; locked = false
        reach = r.nav ? 0.5 : 1
        perQ = d < 9.4 ? 0 : paced(ramp(25, 12, from: 9.4, to: 11)); tLeft = perQ   // relaxed timing stretches the clock
        clockOn = false
        roundID += 1
        let id = roundID
        // The call is read aloud; the clock (if any) starts only once it has been said.
        LibraryVoice.say(r.spoken) { [weak self] in
            guard let self, self.roundID == id, self.phase == .playing else { return }
            self.clockOn = true
        }
    }

    /// Point the beam at a screen angle (finger drag); `out` = the finger's distance (fraction of R).
    func aim(_ screen: Double, out: Double? = nil) {
        guard phase == .playing, !locked else { return }
        beam += pbDelta(beam, screen)
        if round.nav, let out { reach = max(0.15, min(0.98, out)) }
        // The lamp hums as the beam swings (a soft note every few tenths while it's moving).
        let now = Date()
        if abs(beam - humAngle) >= 4, now.timeIntervalSince(humAt) >= 0.26 {
            humAt = now; humAngle = beam
            Sfx.play(.hum, volume: 0.45)
        }
    }

    /// Let go: snap to the nearest spot and light it.
    func release() {
        guard phase == .playing, !locked else { return }
        let r = round
        func tip(_ a: Double, _ f: Double) -> CGPoint { CGPoint(x: sin(a * .pi / 180) * f, y: -cos(a * .pi / 180) * f) }
        let i: Int
        if r.nav {
            let t = tip(beam, reach)
            i = r.bearings.indices.min { a, b in
                let pa = tip(r.screen(a), r.radius(a)), pb = tip(r.screen(b), r.radius(b))
                return hypot(pa.x - t.x, pa.y - t.y) < hypot(pb.x - t.x, pb.y - t.y)
            } ?? 0
        } else {
            i = r.bearings.indices.min { abs(pbDelta(beam, r.screen($0))) < abs(pbDelta(beam, r.screen($1))) } ?? 0
        }
        lock(i)
    }

    func tick(_ dt: Double) {
        guard phase == .playing, !locked, perQ > 0, clockOn else { return }
        tLeft -= dt
        if tLeft <= 0 { lock(nil) }
    }

    private func lock(_ i: Int?) {
        locked = true
        chosen = i
        if let i {
            withAnimation(.spring(response: 0.3, dampingFraction: 0.6)) {
                beam += pbDelta(beam, round.screen(i))
                if round.nav { reach = round.radius(i) }
            }
        }
        let right = i == round.answer
        let id = roundID
        withAnimation(.spring(response: 0.35, dampingFraction: 0.55)) { outcome = right ? .lit : .missed }
        if right {
            if let i, discFrame.width > 0 {
                let R = discFrame.width / 2, u = pbUnit(round.screen(i)), rad = R * CGFloat(round.radius(i))
                burst(at: CGPoint(x: discFrame.minX + R + u.x * rad, y: discFrame.minY + R + u.y * rad))
            }
            hit()
            praise(roundID)
            home += 1
            Sfx.play(.horn, volume: 0.8)
            // Lit, she sails in along the beam, past the rocks, into the harbour.
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.35) { [weak self] in
                guard let self, self.phase == .playing, self.roundID == id else { return }
                withAnimation(.easeIn(duration: 0.95)) { self.sailing = true }
            }
            // …and docks: the harbour ripples and the count pops.
            DispatchQueue.main.asyncAfter(deadline: .now() + 1.25) { [weak self] in
                guard let self, self.phase == .playing, self.roundID == id else { return }
                Sfx.play(.splash, volume: 0.35)
                withAnimation(.spring(response: 0.3, dampingFraction: 0.45)) { self.docked += 1 }
            }
            DispatchQueue.main.asyncAfter(deadline: .now() + 1.5) { [weak self] in
                guard let self, self.phase == .playing, self.roundID == id else { return }
                self.next()
            }
        } else {
            Sfx.play(.thud)
            miss(reason: i == nil ? "The ship sailed away!" : "Out of hearts!", delay: 2.2)
            // Teach: the ship (on the rocks) is shown, and the beam swings to where it really was.
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.45) { [weak self] in
                guard let self, self.phase == .playing, self.roundID == id else { return }
                withAnimation(.spring(response: 0.5, dampingFraction: 0.7)) {
                    self.beam += pbDelta(self.beam, self.round.screen(self.round.answer))
                    if self.round.nav { self.reach = self.round.radius(self.round.answer) }
                    self.showAnswer = true
                }
            }
            DispatchQueue.main.asyncAfter(deadline: .now() + 2.3) { [weak self] in
                guard let self, self.phase == .playing, !self.dying, self.roundID == id else { return }
                self.next()
            }
        }
    }

    override func botAct(correct: Bool) {
        guard !locked else { return }
        let wrong = round.bearings.indices.filter { $0 != round.answer }
        let i = correct ? round.answer : wrong.randomElement()!
        // A finger is never exact.
        aim(round.screen(i) + Double.random(in: round.nav ? -5...5 : -8...8), out: round.radius(i) + Double.random(in: -0.03...0.03))
        release()
    }
}

// MARK: - Views

private func pbUnit(_ deg: Double) -> CGPoint {
    let r = deg * .pi / 180
    return CGPoint(x: sin(r), y: -cos(r))
}

/// The sea disc: the real coast around Alexandria, turned with the rose.
private struct PBSea: View {
    let rose: Double
    let strong: Bool
    let span: CGFloat
    static let near: [AtlasCountry] = {
        let c = PBChart.alex, s = PBChart.wide
        let win = CGRect(x: c.x - s * 1.5, y: c.y - s * 1.5, width: s * 3, height: s * 3)
        return GeoAtlas.countries.filter { $0.box.intersects(win) }
    }()

    var body: some View {
        Canvas { ctx, size in
            let R = min(size.width, size.height) / 2
            ctx.fill(Path(ellipseIn: CGRect(origin: .zero, size: size)),
                     with: .radialGradient(Gradient(colors: [Color(hex: 0x2f6f95), Color(hex: 0x173a5a)]),
                                           center: CGPoint(x: R, y: R), startRadius: 0, endRadius: R))
            ctx.clip(to: Path(ellipseIn: CGRect(origin: .zero, size: size)))
            let k = R / span
            ctx.translateBy(x: R, y: R)
            ctx.rotate(by: .degrees(rose))
            ctx.scaleBy(x: k, y: k)
            ctx.translateBy(x: -PBChart.alex.x, y: -PBChart.alex.y)
            for c in Self.near {
                ctx.fill(c.path, with: .color(Color(hex: 0xd9c49a).opacity(strong ? 0.85 : 0.5)))
                ctx.stroke(c.path, with: .color(Color(hex: 0x6b5530).opacity(strong ? 0.9 : 0.5)), lineWidth: 0.9 / k)
            }
        }
    }
}

/// Rocks awash in the dark water, each with a ring of surf (they turn with the chart).
private struct PBRocks: View {
    let round: PBRound
    let R: CGFloat
    var body: some View {
        Canvas { ctx, size in
            let c = CGPoint(x: size.width / 2, y: size.height / 2)
            for rock in round.rocks {
                let u = pbUnit(round.rose + rock.bearing)
                let p = CGPoint(x: c.x + u.x * R * rock.frac, y: c.y + u.y * R * rock.frac)
                let s = 8 * rock.size
                ctx.stroke(Path(ellipseIn: CGRect(x: p.x - s * 1.7, y: p.y - s * 1.1, width: s * 3.4, height: s * 2.2)),
                           with: .color(.white.opacity(0.35)), lineWidth: 1.4)
                var jag = Path()
                for k in 0..<7 {
                    let a = Double(k) / 7 * 2 * .pi
                    let rr = s * (0.75 + 0.35 * CGFloat(((rock.seed * (k + 3)) % 7)) / 6)
                    let q = CGPoint(x: p.x + CGFloat(cos(a)) * rr * 1.2, y: p.y + CGFloat(sin(a)) * rr * 0.8 - s * 0.2)
                    if k == 0 { jag.move(to: q) } else { jag.addLine(to: q) }
                }
                jag.closeSubpath()
                ctx.fill(jag, with: .color(Color(hex: 0x2b2622)))
                ctx.stroke(jag, with: .color(Color(hex: 0x7d7064)), lineWidth: 1.2)
                ctx.fill(Path(ellipseIn: CGRect(x: p.x - s * 0.5, y: p.y - s * 0.75, width: s * 0.6, height: s * 0.35)),
                         with: .color(Color(hex: 0x9a8c7c).opacity(0.8)))
            }
        }
        .frame(width: R * 2, height: R * 2)
        .allowsHitTesting(false)
    }
}

/// The compass rose star (drawn turned), the degree ring and the navigator's range rings; the
/// letters are a separate layer above the tower, so its flame never hides N.
private struct PBRose: View {
    let round: PBRound
    let R: CGFloat
    var lettersOnly = false
    var body: some View {
        ZStack {
            if !lettersOnly { Canvas { ctx, size in
                let c = CGPoint(x: size.width / 2, y: size.height / 2)
                // Range rings (navigator), labelled just clockwise of north.
                if round.nav {
                    for k in 1...4 {
                        let rr = R * CGFloat(Double(k) * PBChart.ringStep)
                        ctx.stroke(Path(ellipseIn: CGRect(x: c.x - rr, y: c.y - rr, width: rr * 2, height: rr * 2)),
                                   with: .color(.white.opacity(k == 4 ? 0.5 : 0.32)), style: StrokeStyle(lineWidth: 1.2, dash: [5, 4]))
                        guard k > 1 else { continue }       // the 100 ring hides behind the tower
                        // Labelled along true bearing 195°: inland Egypt, where no ship's spot can be.
                        let u = pbUnit(round.rose + 195)
                        let t = ctx.resolve(Text("\(k * 100)\(k == 4 ? " mi" : "")").font(luFont(13, .heavy))
                                    .foregroundColor(Color(hex: lhInk)))
                        let sz = t.measure(in: CGSize(width: 80, height: 20))
                        let at = CGPoint(x: c.x + u.x * rr, y: c.y + u.y * rr)
                        let pill = CGRect(x: at.x - sz.width / 2 - 4, y: at.y - sz.height / 2 - 1, width: sz.width + 8, height: sz.height + 2)
                        ctx.fill(Path(roundedRect: pill, cornerRadius: pill.height / 2), with: .color(Color(hex: 0xfbf0d6).opacity(0.85)))
                        ctx.draw(t, at: at)
                    }
                }
                let star = round.nav ? 0.5 : 1.0
                for k in 0..<8 {
                    let a = round.rose + Double(k) * 45
                    let len = R * (k % 2 == 0 ? 0.44 : 0.28) * star
                    let tip = CGPoint(x: c.x + pbUnit(a).x * len, y: c.y + pbUnit(a).y * len)
                    for side in [-1.0, 1.0] {
                        let s = pbUnit(a + side * 45)
                        let w = R * 0.07 * star
                        var p = Path()
                        p.move(to: c); p.addLine(to: tip)
                        p.addLine(to: CGPoint(x: c.x + s.x * w, y: c.y + s.y * w)); p.closeSubpath()
                        let hex: UInt = k == 0 ? (side < 0 ? 0xc0392b : 0xe0684f)
                                               : (side < 0 ? Lu.gold : 0xb8902a)
                        ctx.fill(p, with: .color(Color(hex: hex).opacity(k % 2 == 0 ? 0.95 : 0.6)))
                    }
                }
                // Degree ring: majors every 45° / 30°, minors every 15° / 10°.
                if round.ticks > 0 {
                    let minors = round.ticks == 12 ? 36 : 24
                    for t in 0..<minors {
                        let major = t % (minors / round.ticks) == 0
                        let u = pbUnit(round.rose + Double(t) * 360 / Double(minors))
                        let r0 = major ? 0.92 : 0.96
                        var p = Path()
                        p.move(to: CGPoint(x: c.x + u.x * R * r0, y: c.y + u.y * R * r0))
                        p.addLine(to: CGPoint(x: c.x + u.x * R * 0.995, y: c.y + u.y * R * 0.995))
                        ctx.stroke(p, with: .color(Color(hex: Lu.ink).opacity(major ? 0.8 : 0.45)), lineWidth: major ? 2 : 1)
                    }
                }
            } }
            if lettersOnly { ForEach(labels, id: \.0) { l in
                let u = pbUnit(round.rose + l.1)
                Text(l.0)
                    .font(luFont(l.2 ? 22 : 14, .black))
                    .foregroundStyle(Color(hex: l.3))
                    .shadow(color: .black.opacity(0.7), radius: 2)
                    .position(x: R + u.x * R * labelR, y: R + u.y * R * labelR)
            } }
        }
        .frame(width: R * 2, height: R * 2)
    }

    // Letters sit well inside the ring of ships, so a ship (or the fog) never covers its letter;
    // on the navigator's chart they sit out on the brass rim, clear of the range rings.
    private var labelR: CGFloat { round.nav ? 1 + 6 / R : (round.degrees ? 0.5 : 0.52) }

    private var labels: [(String, Double, Bool, UInt)] {
        let red: UInt = 0xff7a66
        switch round.labels {
        case .four: return [("N", 0, true, red), ("E", 90, true, Lu.ink), ("S", 180, true, Lu.ink), ("W", 270, true, Lu.ink)]
        case .eight:
            return (0..<8).map { k in (pbShort8[k], Double(k) * 45, k % 2 == 0, k == 0 ? red : (k % 2 == 0 ? Lu.ink : Lu.inkDim)) }
        case .cardinal: return [("N", 0, true, red), ("E", 90, true, Lu.ink), ("S", 180, true, Lu.ink), ("W", 270, true, Lu.ink)]
        case .north: return [("N", 0, true, red)]
        case .none: return []
        case .degrees:
            if round.nav { return [("N", 0, true, red), ("90°", 90, false, Lu.ink), ("180°", 180, false, Lu.ink), ("270°", 270, false, Lu.ink)] }
            return [("N 0°", 0, true, red), ("90°", 90, true, Lu.ink), ("180°", 180, true, Lu.ink), ("270°", 270, true, Lu.ink)]
        case .degNorth: return [(round.nav ? "N" : "N 0°", 0, true, red)]
        }
    }
}

/// The light cone, drawn pointing up; rotated by the beam angle. `reach` = how far out it shines.
private struct PBBeamShape: Shape {
    var reach: CGFloat = 1
    var half: Double = 14
    var animatableData: CGFloat {
        get { reach }
        set { reach = newValue }
    }
    func path(in rect: CGRect) -> Path {
        let c = CGPoint(x: rect.midX, y: rect.midY)
        let R = rect.width / 2
        var p = Path()
        p.move(to: c)
        p.addArc(center: c, radius: R * 0.98 * reach, startAngle: .degrees(-90 - half), endAngle: .degrees(-90 + half), clockwise: false)
        p.closeSubpath()
        return p
    }
}
/// The Pharos: three stacked tiers and a fire on top.
/// The Pharos seen from the gallery: a stone tower with a living flame on top.
private struct PBTower: View {
    let glow: Bool
    var paused = false
    var body: some View {
        GameClock(paused: paused) { now in
            let t = now.timeIntervalSinceReferenceDate
            let flick = 1 + 0.08 * sin(t * 13) + 0.05 * sin(t * 7.3)
            VStack(spacing: 0) {
                ZStack {
                    Circle().fill(RadialGradient(colors: [Color(hex: 0xfff3c4).opacity(0.9), Color(hex: Lu.tangerine).opacity(0)],
                                                 center: .center, startRadius: 2, endRadius: 30))
                        .frame(width: 60, height: 60).scaleEffect(glow ? 1.6 : flick)
                    Ellipse().fill(LinearGradient(colors: [.white, Color(hex: Lu.gold), Color(hex: 0xe0602a)], startPoint: .top, endPoint: .bottom))
                        .frame(width: 14, height: 22 * flick).offset(y: 2)
                }
                .frame(height: 30)
                // lantern room
                ZStack {
                    RoundedRectangle(cornerRadius: 2).fill(Color(hex: 0x3b2a18)).frame(width: 22, height: 8)
                    HStack(spacing: 3) { ForEach(0..<3, id: \.self) { _ in Rectangle().fill(Color(hex: 0xffe7a0)).frame(width: 4, height: 6) } }
                }
                Trapezoid(top: 0.7).fill(LinearGradient(colors: [Color(hex: 0xf1e6cc), Color(hex: 0xc9b58c)], startPoint: .leading, endPoint: .trailing))
                    .frame(width: 22, height: 14)
                Trapezoid(top: 0.75).fill(LinearGradient(colors: [Color(hex: 0xe9dcc0), Color(hex: 0xbca57a)], startPoint: .leading, endPoint: .trailing))
                    .frame(width: 30, height: 18)
                Trapezoid(top: 0.8).fill(LinearGradient(colors: [Color(hex: 0xdccba5), Color(hex: 0xa98f62)], startPoint: .leading, endPoint: .trailing))
                    .frame(width: 40, height: 22)
                Capsule().fill(Color(hex: 0x5a4a35)).frame(width: 56, height: 9)
            }
            .offset(y: -30)
            .shadow(color: .black.opacity(0.6), radius: 4, y: 3)
        }
    }
}

private struct Trapezoid: Shape {
    var top: CGFloat
    func path(in r: CGRect) -> Path {
        var p = Path()
        let inset = r.width * (1 - top) / 2
        p.move(to: CGPoint(x: r.minX + inset, y: r.minY)); p.addLine(to: CGPoint(x: r.maxX - inset, y: r.minY))
        p.addLine(to: CGPoint(x: r.maxX, y: r.maxY)); p.addLine(to: CGPoint(x: r.minX, y: r.maxY)); p.closeSubpath()
        return p
    }
}

/// Night over the harbour: deep sky, twinkling stars, a moon, rolling swell. The sky is drawn once;
/// the stars and swell are redrawn on a 24 Hz clock that stops off play. (Not Core Animation: 70
/// separately twinkling layers cost the render server far more than this Canvas costs the app.)
private struct PBNight: View {
    var paused = false
    var body: some View {
        ZStack {
            Canvas { ctx, size in
                ctx.fill(Path(CGRect(origin: .zero, size: size)),
                         with: .linearGradient(Gradient(colors: [Color(hex: 0x0b1030), Color(hex: 0x15285a), Color(hex: 0x0e3a5c)]),
                                               startPoint: .zero, endPoint: CGPoint(x: 0, y: size.height)))
            }
            GameClock(paused: paused, fps: 24) { now in
                let t = now.timeIntervalSinceReferenceDate
                Canvas { ctx, size in
                    let w = size.width, h = size.height
                    for i in 0..<70 {
                        let x = CGFloat((i * 7919) % 1000) / 1000 * w
                        let y = CGFloat((i * 104729) % 1000) / 1000 * h * 0.5
                        let tw = 0.45 + 0.55 * (0.5 + 0.5 * sin(t * (1.5 + Double(i % 5) * 0.4) + Double(i)))
                        let r: CGFloat = i % 9 == 0 ? 1.8 : 1.1
                        ctx.fill(Path(ellipseIn: CGRect(x: x - r, y: y - r, width: r * 2, height: r * 2)), with: .color(.white.opacity(tw)))
                    }
                    // Moon.
                    let mc = CGPoint(x: w * 0.84, y: h * 0.13)
                    ctx.fill(Path(ellipseIn: CGRect(x: mc.x - 46, y: mc.y - 46, width: 92, height: 92)), with: .color(Color(hex: 0xfff4c8).opacity(0.12)))
                    ctx.fill(Path(ellipseIn: CGRect(x: mc.x - 22, y: mc.y - 22, width: 44, height: 44)), with: .color(Color(hex: 0xfff4c8)))
                    ctx.fill(Path(ellipseIn: CGRect(x: mc.x - 9, y: mc.y - 12, width: 9, height: 9)), with: .color(Color(hex: 0xe6d9a8)))
                    // Swell.
                    for k in 0..<7 {
                        let y0 = h * (0.66 + CGFloat(k) * 0.055)
                        var p = Path()
                        p.move(to: CGPoint(x: 0, y: y0))
                        var x: CGFloat = 0
                        while x <= w {
                            p.addLine(to: CGPoint(x: x, y: y0 + CGFloat(sin(Double(x) / 28 + t * (0.8 + Double(k) * 0.15) + Double(k))) * 4))
                            x += 8
                        }
                        ctx.stroke(p, with: .color(Color(hex: 0x6fb3d9).opacity(0.10 + Double(k) * 0.025)), lineWidth: 2)
                    }
                }
            }
        }
    }
}

struct PharosBeamView: View {
    let onClose: () -> Void
    @StateObject private var m = PharosModel()
    @State private var bob = false

    var body: some View {
        ArcadeShell(model: m, spec: GameID.pharosBeam.spec ?? GameSpec(title: "Pharos Beam", mechanic: "", premise: "", game: .pharosBeam),
                    accent: Lu.sky, onClose: onClose, backdrop: { PBNight(paused: m.phase != .playing) }) {
            LudusColumnBleedReader { bleed in
            let sideBanner = bleed >= 150
            VStack(spacing: 12) {
                HUDSpace(56)
                if !sideBanner { banner(side: false) }
                GeometryReader { geo in
                    let R = min(geo.size.width, geo.size.height) / 2 - 16
                    disc(R).position(x: geo.size.width / 2, y: geo.size.height / 2)
                    // The harbour ripples as each ship docks (outside the disc, which is redrawn
                    // for the next ship, so the rings play out across the change).
                    if m.docked > 0 {
                        FeelRipple(color: Color(hex: 0xcff3ff), size: R * 0.95).id(m.docked)
                            .position(x: geo.size.width / 2, y: geo.size.height / 2 + R * 0.1)
                    }
                }
                footer.frame(height: 54)
            }
            .padding(.horizontal, 14).padding(.bottom, 8)
            // Sideways tablet: the signal note hangs in the left rail, under ✕ ?, and the lamp
            // room's disc takes the column's whole height.
            .overlay(alignment: .topLeading) {
                if sideBanner {
                    let w = bleed - 32
                    banner(side: true).frame(width: w).offset(x: -(14 + 10 + w), y: 96)
                }
            }
            }
        }
        // A task, not a Timer stored on this struct (that was rebuilt on every redraw).
        .task {
            while !Task.isCancelled {
                try? await Task.sleep(nanoseconds: 100_000_000)
                m.tick(0.1)
            }
        }
        .onChange(of: m.phase) { p in
            // Reduce Motion: the ships and the traveller sit still on the water.
            if p == .playing && !LudusMotion.reduced { withAnimation(.easeInOut(duration: 1.1).repeatForever(autoreverses: true)) { bob = true } }
            else { withAnimation(.linear(duration: 0.1)) { bob = false } }
        }
    }

    /// The call: a signal note pinned up in the lamp room.
    private func banner(side: Bool) -> some View {
        let r = m.round
        let stack = side ? AnyLayout(VStackLayout(alignment: .leading, spacing: 8)) : AnyLayout(HStackLayout(spacing: 12))
        return stack {
            HStack {
                Text(r.traveller).font(.system(size: 42))
                    .rotationEffect(.degrees(bob ? -6 : (LudusMotion.reduced ? 0 : 6)))
                    .frame(width: 54)
                if side {
                    Spacer(minLength: 0)
                    LibrarySpeakerButton(size: 40) { LibraryVoice.say(r.spoken) }
                }
            }
            VStack(alignment: .leading, spacing: 1) {
                Text(r.lead.uppercased()).font(luFont(13, .heavy)).tracking(1.4).foregroundStyle(Color(hex: lhInkSoft))
                Text(r.title).font(luSerif(30, .black)).foregroundStyle(Color(hex: lhInk))
                    .lineLimit(side ? 2 : 1).minimumScaleFactor(0.7)
                if !r.sub.isEmpty {
                    Text(r.sub).font(luFont(side ? 14 : 13, .bold)).foregroundStyle(Color(hex: lhInkSoft))
                        .lineLimit(side ? 3 : 1).minimumScaleFactor(0.7)
                }
            }
            if !side {
                Spacer(minLength: 0)
                LibrarySpeakerButton(size: 40) { LibraryVoice.say(r.spoken) }
            }
        }
        .accessibilityElement(children: .contain)
        .padding(.bottom, side && m.perQ > 0 ? 10 : 0)
        .padding(.horizontal, 14).padding(.vertical, 10)
        .frame(maxWidth: .infinity, minHeight: 84)
        .background(LHParchment())
        .overlay(alignment: .bottom) {
            if m.perQ > 0 && m.outcome == .none {
                LHPatienceBar(left: m.clockOn ? m.tLeft : m.perQ, total: m.perQ).padding(.horizontal, 16).padding(.bottom, 5)
            }
        }
        .id(m.roundID)
        .transition(.asymmetric(insertion: .scale(scale: 0.92).combined(with: .opacity), removal: .opacity))
        .animation(.spring(response: 0.4, dampingFraction: 0.7), value: m.roundID)
    }

    private var footer: some View {
        let r = m.round
        let text: String, hex: UInt
        switch m.outcome {
        case .none: (text, hex) = (r.nav ? "👆 Drag out to her ring — let go to shine!" : "👆 Drag the beam — let go to shine!", Lu.ink)
        case .lit: (text, hex) = (r.caravan ? "✓ Safe in from the sand!" : "✓ Safe past the rocks!", Lu.mint)
        case .missed:
            let lost = r.caravan ? "✗ Lost in the sand!" : "✗ Crunch — the rocks!"
            (text, hex) = (r.degrees ? "\(lost) It was at \(r.answerName)" : "\(lost) It was in the \(r.answerName)", 0xffb3a3)
        }
        return HStack(spacing: 8) {
            Text(text).font(luFont(18, .heavy)).foregroundStyle(Color(hex: hex))
                .multilineTextAlignment(.center).minimumScaleFactor(0.7).lineLimit(1)
                .padding(.horizontal, 16).padding(.vertical, 10)
                .background(Capsule().fill(Color.black.opacity(0.35)))
                .transaction { $0.animation = nil }
            if m.docked > 0 { homeBadge(r.caravan ? "🐪" : "⚓") }
        }
    }

    /// "⚓ N home": pops (and counts up) as each ship docks.
    private func homeBadge(_ icon: String) -> some View {
        let n = m.docked
        return Text("\(icon) \(n) home").font(luFont(17, .black)).foregroundStyle(Color(hex: Lu.inkDark))
            .monospacedDigit()
            .padding(.horizontal, 10).padding(.vertical, 4)
            .background(Capsule().fill(Color(hex: Lu.gold)))
            .modifier(FeelBump(t: CGFloat(n), dy: -6, grow: 0.35))
            .animation(.easeOut(duration: 0.45), value: n)
            .fixedSize()
    }

    private func disc(_ R: CGFloat) -> some View {
        let r = m.round
        let beamHex: UInt = m.outcome == .lit ? Lu.mint : (m.showAnswer ? Lu.mint : (m.outcome == .missed ? Lu.coral : 0xfff1b8))
        return ZStack {
            // The brass gallery ring.
            Circle().fill(LinearGradient(colors: [Color(hex: 0xe2c06a), Color(hex: 0x8a6a22)], startPoint: .topLeading, endPoint: .bottomTrailing))
                .frame(width: R * 2 + 24, height: R * 2 + 24)
                .shadow(color: .black.opacity(0.6), radius: 10, y: 6)
            ForEach(0..<24, id: \.self) { k in
                let u = pbUnit(Double(k) * 15)
                Circle().fill(Color(hex: 0x5e4512)).frame(width: 4, height: 4)
                    .position(x: R + 12 + u.x * (R + 6), y: R + 12 + u.y * (R + 6))
            }
            .frame(width: R * 2 + 24, height: R * 2 + 24)
            PBSea(rose: r.rose, strong: r.mapStrong, span: r.span).frame(width: R * 2, height: R * 2)
            Circle().stroke(Color(hex: 0x5e4512), lineWidth: 2).frame(width: R * 2, height: R * 2)
            PBRocks(round: r, R: R)
            PBRose(round: r, R: R)
            PBBeamShape(reach: CGFloat(m.reach), half: r.nav ? 8 : 14)
                .fill(RadialGradient(colors: [Color(hex: beamHex).opacity(0.9), Color(hex: beamHex).opacity(0.08)],
                                     center: .center, startRadius: 4, endRadius: R * CGFloat(max(0.3, m.reach))))
                .frame(width: R * 2, height: R * 2)
                .rotationEffect(.degrees(m.beam))
                .blendMode(.screen)
                .allowsHitTesting(false)
            ForEach(r.bearings.indices, id: \.self) { i in spot(i, R) }
            PBTower(glow: m.outcome == .lit, paused: m.phase != .playing).scaleEffect(r.nav ? 0.62 : 1).offset(y: r.nav ? -2 : 0)
            PBRose(round: r, R: R, lettersOnly: true).allowsHitTesting(false)
        }
        .frame(width: R * 2, height: R * 2)
        .shellFrame { m.discFrame = $0 }
        .contentShape(Circle())
        .gesture(DragGesture(minimumDistance: 0)
            .onChanged { g in
                let dx = g.location.x - R, dy = g.location.y - R
                guard dx * dx + dy * dy > 64 else { return }
                var t = Transaction(); t.disablesAnimations = true
                withTransaction(t) { m.aim(atan2(dx, -dy) * 180 / .pi, out: Double(hypot(dx, dy) / R)) }
            }
            .onEnded { _ in m.release() })
        // VoiceOver: one action per spot of sea ("Shine north", "Shine 45 degrees").
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("The lamp's beam")
        .accessibilityHint("Choose an action to shine the beam on a spot of sea")
        .accessibilityActions {
            ForEach(r.bearings.indices, id: \.self) { i in
                Button("Shine \(spotName(r, i))") { m.aim(r.screen(i), out: r.radius(i)); m.release() }
            }
        }
        .id(m.roundID)
        .transition(.opacity)
    }

    /// A spot's name for VoiceOver: its compass point, or its bearing in degrees.
    private func spotName(_ r: PBRound, _ i: Int) -> String {
        let b = r.bearings[i]
        if r.nav || r.degrees || r.bearings.count > 8 || b.truncatingRemainder(dividingBy: 45) != 0 { return "\(Int(b)) degrees" }
        return pbNames8[Int((b / 45).rounded()) % 8]
    }

    /// One candidate spot: a patch of dark water (or the open sea), the ship when it's there and
    /// showing; a lit ship sails in to the harbour, a missed one is shown aground on the rocks.
    @ViewBuilder private func spot(_ i: Int, _ R: CGFloat) -> some View {
        let r = m.round
        let isShip = i == r.answer
        let lit = m.chosen == i && m.outcome != .none
        let shipShown = isShip && (!r.fog || (lit && m.outcome == .lit) || m.showAnswer)
        let fogShown = r.fog && !(lit || (isShip && m.showAnswer))
        let u = pbUnit(r.screen(i))
        let rad = R * CGFloat(r.radius(i))
        let small = r.bearings.count > 8 || r.nav
        let sail = isShip && m.sailing
        let aground = isShip && m.showAnswer && m.outcome == .missed && !r.caravan
        ZStack {
            if fogShown {
                Text("☁️").font(.system(size: small ? 32 : 42))
                    .opacity(0.92).scaleEffect(bob ? 1.06 : 0.96)
                    .transition(.scale(scale: 1.8).combined(with: .opacity))
            }
            if lit && !isShip {
                Text("🌊").font(.system(size: small ? 28 : 34)).transition(.scale)
                    .answerMark(.wrong, size: small ? 20 : 24, inset: 2)
            }
            if shipShown {
                ZStack {
                    if m.showAnswer { Circle().stroke(Color(hex: Lu.mint), lineWidth: 4).frame(width: small ? 46 : 54, height: small ? 46 : 54) }
                    if aground {
                        Text("🪨").font(.system(size: small ? 24 : 28)).offset(x: 12, y: 12)
                        Text("💥").font(.system(size: small ? 20 : 24)).offset(x: -14, y: -14)
                    }
                    Text(r.traveller).font(.system(size: small ? 36 : (r.fog ? 42 : 48)))
                        .rotationEffect(.degrees(aground ? 32 : (bob ? -7 : (LudusMotion.reduced ? 0 : 7))))
                        // The ship shown after a miss wears a check mark (where she really was).
                        .answerMark(m.showAnswer ? .right : nil, size: small ? 20 : 24, inset: 2)
                    if m.outcome == .lit && !m.sailing {
                        Text("TOOT!").font(luFont(13, .black)).foregroundStyle(Color(hex: Lu.inkDark))
                            .padding(.horizontal, 6).padding(.vertical, 2)
                            .background(Capsule().fill(Color(hex: Lu.ink)))
                            .offset(x: 26, y: -30)
                            .transition(.scale.combined(with: .opacity))
                    }
                }
                .scaleEffect(sail ? 0.35 : 1)
                .opacity(sail ? 0 : 1)
                .transition(.scale(scale: 0.3).combined(with: .opacity))
            }
        }
        .position(x: sail ? R : R + u.x * rad, y: sail ? R : R + u.y * rad + (r.fog ? 0 : (bob ? -3 : 3)))
        .allowsHitTesting(false)
    }
}
