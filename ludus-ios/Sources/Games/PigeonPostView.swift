import SwiftUI

// MARK: - Pigeon Post  (Globe Trotters · tap the real map)
//
// Pippa the carrier pigeon lives on the lighthouse. Each letter has an address; tap the place on the
// real world map and she flies there. Right place: she drops the letter and the place lights up.
// Wrong place: she lands, the map says where she actually is ("That's Asia!"), then she flies on to
// the right place, which glows — every miss shows the answer.
//
// Continuous difficulty (tuned off `d`, never the level):
//   content kinds fade in by tier — continents (1) → oceans (2) → famous countries (3) → rivers,
//   mountains & deserts (4.5) → more countries (5.5) → latitude & longitude (7) → smaller
//   countries (8) — old kinds stay as review;
//   continent colours and picture badges fade out (d 2 → 4), the clue line fades out (d 5 → 7),
//   small countries zoom to their neighbourhood (off-centre) so they're finger-sized;
//   a patience bar appears from d 8.8 (a generous 24 s, once the last new kind — smaller countries
//   at 8 — has settled) and tightens to 10 s by d 11; lat/long tolerance 14° → 7°.
// The map fills the phone: below d 2.5 the whole world shows (continent badges for pre-readers);
// after that every letter's view is cropped to the screen's own shape around the place — never
// centred on it, so the middle of the map is never the answer — which roughly doubles the scale.
// The clock never runs while the letter is still being delivered: it waits (bar full) until the
// card has landed and the map has panned — or, while letters are read aloud, until the voice is done.

private struct PPFeature {
    let name: String, icon: String, kind: String     // kind: "river", "mountains", "desert", "reef", "mountain"
    let line: [(Double, Double)]                      // lat, lon polyline (one point = a spot)
    let radius: Double                                // tolerance, degrees
    let hint: String
    let minD: Double
    var region: String = ""                           // continent the map zooms to (a river is too thin on the world map)
}

/// Rivers, ranges and deserts. Coordinates follow each feature's real course/extent (decimal degrees).
private let ppFeatures: [PPFeature] = [
    PPFeature(name: "Sahara Desert", icon: "🐪", kind: "desert", line: [(22, -10), (23, 0), (24, 10), (24, 20), (23, 28)],
              radius: 7, hint: "The biggest hot desert — north Africa", minD: 4.5, region: "Africa"),
    PPFeature(name: "Nile River", icon: "🐊", kind: "river",
              line: [(31.4, 31), (30, 31.2), (27, 31), (24, 32.9), (21, 30.8), (18, 31.5), (15.6, 32.5), (12, 32.6), (9, 30.5), (4.8, 31.6), (1, 32.5), (-1, 33)],
              radius: 3.5, hint: "The longest river in Africa — it flows north to Egypt", minD: 4.5, region: "Africa"),
    PPFeature(name: "Amazon River", icon: "🐸", kind: "river",
              line: [(-0.5, -50), (-2, -54.5), (-3.1, -60), (-3.4, -64.5), (-4, -69), (-4.3, -73)],
              radius: 3.5, hint: "A giant river through the rainforest of South America", minD: 4.5, region: "South America"),
    PPFeature(name: "Himalayas", icon: "🏔️", kind: "mountains",
              line: [(35, 74.5), (32, 78), (29.5, 81.5), (28, 85), (27.8, 88), (27.8, 91), (28.2, 95)],
              radius: 3.5, hint: "The highest mountains — north of India", minD: 4.5, region: "Asia"),
    PPFeature(name: "Andes Mountains", icon: "🦙", kind: "mountains",
              line: [(10, -72), (2, -77), (-6, -78), (-14, -73), (-20, -68), (-28, -69), (-35, -70), (-42, -71.5), (-50, -73)],
              radius: 3, hint: "The long mountains down the west side of South America", minD: 5, region: "South America"),
    PPFeature(name: "Rocky Mountains", icon: "🐻", kind: "mountains",
              line: [(60, -127), (54, -120), (49, -114), (45, -111), (41, -106.5), (36, -105.5)],
              radius: 4, hint: "Big mountains in the west of North America", minD: 5.5, region: "North America"),
    PPFeature(name: "Mississippi River", icon: "🚣", kind: "river",
              line: [(47.2, -95.2), (44.5, -92), (41.5, -90.8), (38.6, -90.2), (35, -90.1), (32.3, -91), (30, -90.7), (29.2, -89.3)],
              radius: 3, hint: "A great river flowing south through the USA", minD: 6, region: "North America"),
    PPFeature(name: "Alps", icon: "⛷️", kind: "mountains", line: [(44.2, 7), (45.9, 7.5), (46.5, 10), (47.1, 12.5), (47.5, 15)],
              radius: 2.5, hint: "Snowy mountains in the middle of Europe", minD: 6, region: "Europe"),
    PPFeature(name: "Great Barrier Reef", icon: "🐠", kind: "reef",
              line: [(-11, 143.8), (-15, 145.8), (-18.5, 147.5), (-21.5, 151), (-24, 152.5)],
              radius: 3, hint: "A huge coral reef off north-east Australia", minD: 6.5, region: "Oceania"),
    PPFeature(name: "Gobi Desert", icon: "🐫", kind: "desert", line: [(43, 97), (43, 103), (43.5, 108), (44, 112)],
              radius: 4.5, hint: "A cold desert in Mongolia and China", minD: 7, region: "Asia"),
    PPFeature(name: "Mount Kilimanjaro", icon: "🗻", kind: "mountain", line: [(-3.07, 37.35)],
              radius: 3.5, hint: "Africa's highest mountain, in Tanzania", minD: 7.5, region: "Africa"),
    PPFeature(name: "Ural Mountains", icon: "⛰️", kind: "mountains", line: [(67.5, 65), (63, 59.5), (59, 59.5), (55, 59), (51.5, 58.5)],
              radius: 3, hint: "Mountains between Europe and Asia, in Russia", minD: 8, region: "Europe"),
    PPFeature(name: "Yangtze River", icon: "🐼", kind: "river",
              line: [(31.4, 121.6), (30.5, 117), (30.6, 114.3), (30.3, 111), (29.6, 106.5), (28.2, 104.5), (27, 101), (32, 96)],
              radius: 3, hint: "The longest river in Asia, across China", minD: 8, region: "Asia"),
    PPFeature(name: "Mount Everest", icon: "🧗", kind: "mountain", line: [(27.99, 86.93)],
              radius: 3, hint: "The highest mountain on Earth, Nepal–China border", minD: 8.5, region: "Asia"),
]

private struct PPOceanInfo { let name: String; let icon: String; let hint: String }
private let ppOceans: [PPOceanInfo] = [
    PPOceanInfo(name: "Pacific Ocean", icon: "🐋", hint: "The BIGGEST ocean — between Asia and the Americas"),
    PPOceanInfo(name: "Atlantic Ocean", icon: "⛵️", hint: "Between the Americas and Europe & Africa"),
    PPOceanInfo(name: "Indian Ocean", icon: "🐢", hint: "South of India, between Africa and Australia"),
    PPOceanInfo(name: "Arctic Ocean", icon: "🐻‍❄️", hint: "Icy ocean at the very top of the world"),
    PPOceanInfo(name: "Southern Ocean", icon: "🐧", hint: "Cold ocean all around Antarctica"),
]

/// Famous countries first (the 36 everyone's heard of), then rank 3, then 4–5 (not tiny ones).
private let ppCountries: [[AtlasCountry]] = {
    let shapes = Dictionary(GeoShapes.all.map { ($0.name, $0.rank) }, uniquingKeysWith: { a, _ in a })
    func pool(_ ranks: ClosedRange<Int>) -> [AtlasCountry] {
        GeoAtlas.countries.filter { c in
            guard let r = shapes[c.name], ranks.contains(r), c.name.count <= 22 else { return false }
            return LH.mainBox(c).width >= 7 || ranks.lowerBound <= 2
        }
    }
    return [pool(1...2), pool(3...3), pool(4...5)]
}()

private func ppFlag(_ name: String) -> String {
    if let f = Geo.countries.first(where: { $0.name == name })?.flag { return f }
    guard let iso = ppISO[name] else { return "📍" }
    return iso.unicodeScalars.compactMap { UnicodeScalar(127397 + $0.value) }.map(String.init).joined()
}
/// ISO codes for the flags (read from the bundled atlas).
private let ppISO: [String: String] = {
    struct F: Decodable { let countries: [C]; struct C: Decodable { let name: String; let iso: String? } }
    guard let url = Bundle.main.url(forResource: "world-countries", withExtension: "json"),
          let data = try? Data(contentsOf: url), let f = try? JSONDecoder().decode(F.self, from: data) else { return [:] }
    return Dictionary(f.countries.compactMap { c in c.iso.map { (c.name, $0) } }, uniquingKeysWith: { a, _ in a })
}()

private enum PPTarget {
    case continent(String)
    case ocean(PPOceanInfo)
    case country(AtlasCountry)
    case feature(PPFeature)
    case latlon(Double, Double)
}

private struct PPTask {
    let target: PPTarget
    let title: String
    let icon: String
    let hint: String
    let camera: CGRect
    /// What the voice says: a command, with degrees read out ("30 degrees north").
    var spoken: String {
        if case .latlon(let a, let b) = target {
            func deg(_ v: Double, _ pos: String, _ neg: String) -> String {
                v == 0 ? "0 degrees" : "\(Int(abs(v))) degrees \(v > 0 ? pos : neg)"
            }
            return "Deliver to \(deg(a, "north", "south")), \(deg(b, "east", "west"))!"
        }
        return "Deliver to \(ppThe(title))!"
    }

    /// Where Pippa delivers the letter (map space).
    var home: CGPoint {
        switch target {
        case .continent(let c): return LH.anchor(c)
        case .ocean(let o): return LH.oceanPin(o.name)
        case .country(let c): return LH.pin(c)
        case .feature(let f):
            let mid = f.line[f.line.count / 2]
            return LH.point(lat: mid.0, lon: mid.1)
        case .latlon(let a, let b): return LH.point(lat: a, lon: b)
        }
    }
}

/// A place name as it sits in a sentence: "the Pacific Ocean", "the United States", "Africa".
private func ppThe(_ name: String) -> String {
    let lead = ["United ", "Netherlands", "Philippines", "Central African", "Dominican", "Czech"]
    let kinds = [" Ocean", " Sea", " River", " Desert", " Mountains", "Gulf of", "Bay of", "Himalayas", "Alps",
                 "Andes", "Great Barrier", "Ural", "Rocky", "Gambia", "Bahamas", "Democratic Republic"]
    if lead.contains(where: { name.hasPrefix($0) }) || kinds.contains(where: { name.contains($0) }) { return "the \(name)" }
    return name
}

private func ppLat(_ v: Double) -> String { v == 0 ? "0°" : "\(Int(abs(v)))°\(v > 0 ? "N" : "S")" }
private func ppLon(_ v: Double) -> String { v == 0 ? "0°" : "\(Int(abs(v)))°\(v > 0 ? "E" : "W")" }

/// Degrees between two lat/lon points on the map (longitude shrunk by latitude).
private func ppDeg(_ a: (Double, Double), _ b: (Double, Double)) -> Double {
    var dl = abs(a.1 - b.1); if dl > 180 { dl = 360 - dl }
    let k = cos((a.0 + b.0) / 2 * .pi / 180)
    return sqrt((a.0 - b.0) * (a.0 - b.0) + dl * dl * k * k)
}
/// Degrees from a point to a polyline (lat, lon).
private func ppDistance(_ p: (Double, Double), to line: [(Double, Double)]) -> Double {
    guard line.count > 1 else { return ppDeg(p, line[0]) }
    var best = Double.infinity
    for i in 0..<(line.count - 1) {
        let a = line[i], b = line[i + 1]
        for s in 0...10 {
            let t = Double(s) / 10
            best = min(best, ppDeg(p, (a.0 + (b.0 - a.0) * t, a.1 + (b.1 - a.1) * t)))
        }
    }
    return best
}

@MainActor
private final class PigeonModel: ArcadeModel {
    enum Stage { case waiting, flying, delivered, wrong }
    @Published var task: PPTask
    @Published var stage: Stage = .waiting
    @Published var taskID = 0
    @Published var said: String?            // what Pippa found where she landed ("That's Asia!")
    @Published var tapped: CGPoint?         // map point of the tap
    @Published var wrongCountry: String?
    @Published var reveal = false           // the right place is glowing
    @Published var tLeft: Double = 0
    @Published var perQ: Double = 0
    @Published var clockOn = false          // false while the letter is still arriving (bar sits full)
    /// The letter is for a continent (VoiceOver can send it from a list of the seven).
    var continentTask: Bool { if case .continent = task.target { return true }; return false }
    // Flight (map space) — the view animates Pippa along it.
    @Published var flight: (from: CGPoint?, to: CGPoint, start: Date, dur: Double)?
    private var recent: [String] = []
    /// The map view's shape (height ÷ width), reported by the view, so each letter's view fills it.
    var mapAspect: CGFloat = 1.3
    /// Where Pippa is landing, in the shell's space (the view supplies it), for the burst point.
    var landingPoint: (() -> CGPoint?)?

    /// About 75 s a level for a child: ~6.5 s a letter at I → 8.5 s by VI: 10 a level (65–85 s).
    override func perLevel(_ level: Int) -> Int { 10 }

    init() {
        task = PPTask(target: .continent("Africa"), title: "Africa", icon: "🦁", hint: "", camera: LH.world)
        super.init(key: GameID.pigeonPost.rawValue)
        #if DEBUG
        LudusDice.quietly { ppSelfCheck() }
        #endif
    }

    // Aids that fade as the child grows.
    var badgeAlpha: Double { ramp(1, 0, from: 2, to: 4) }
    var tintAlpha: Double { ramp(1, 0.15, from: 2, to: 4.5) }
    var hintShown: Bool {
        if case .latlon = task.target { return true }
        return d < 7
    }
    var latTol: Double { ramp(14, 7, from: 7, to: 10) }

    override func onBegin() { recent = []; next() }

    func next() {
        task = makeTask()
        stage = .waiting; said = nil; tapped = nil; wrongCountry = nil; reveal = false
        flight = nil
        perQ = d < 8.8 ? 0 : paced(ramp(24, 10, from: 8.8, to: 11)); tLeft = perQ   // relaxed timing stretches the clock
        clockOn = false
        taskID += 1
        let id = taskID
        let start = { [weak self] in
            guard let self, self.taskID == id, self.phase == .playing else { return }
            self.clockOn = true
        }
        // Read aloud to the younger players; the clock (if any) starts once the voice is done.
        if d < 6 { LibraryVoice.say(task.spoken, then: start) }
        // Otherwise once the card has landed and the map has panned to the region.
        else {
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.9) { [weak self] in
                guard let self, self.taskID == id, self.phase == .playing else { return }
                self.clockOn = true
            }
        }
    }

    private func fresh<T>(_ pool: [T], _ name: (T) -> String) -> T {
        let ok = pool.filter { !recent.contains(name($0)) }
        let pick = (ok.isEmpty ? pool : ok).dicePick()!
        recent.append(name(pick)); if recent.count > 4 { recent.removeFirst() }
        return pick
    }

    /// A view of `region` cropped to the map's own shape (so it fills the screen) that still shows
    /// all of `focus` — placed off-centre at random, so "the middle" is never the answer. If the
    /// focus can't fit the crop, the plain region (letterboxed) is used.
    private func fill(_ region: CGRect, focus: CGRect) -> CGRect {
        let a = max(0.5, mapAspect)
        var w = region.width, h = region.height
        if h / w < a { w = h / a } else { h = w * a }       // crop the long side to the screen's shape
        // A focus sticking out past the region (a pin near the dateline) is clamped into it first, so
        // the random placement below still applies — never a crop centred on the answer.
        var fc = focus.intersection(region)
        if fc.isNull || fc.isEmpty {
            let c = CGPoint(x: min(max(focus.midX, region.minX), region.maxX), y: min(max(focus.midY, region.minY), region.maxY))
            fc = CGRect(x: c.x - 1, y: c.y - 1, width: 2, height: 2)
        }
        let f = fc.insetBy(dx: -max(6, w * 0.08), dy: -max(6, h * 0.08))
        guard f.width <= w, f.height <= h else { return region.union(focus) }   // can't crop: show it all
        // Anywhere the crop still covers the focus and stays inside the region (where it can).
        let lo = CGPoint(x: max(region.minX, f.maxX - w), y: max(region.minY, f.maxY - h))
        let hi = CGPoint(x: min(region.maxX - w, f.minX), y: min(region.maxY - h, f.minY))
        // (If the padded focus pokes past the region's edge the two bounds cross; any value between
        // them still shows the focus — never just its centre.)
        // Through LudusDice (one draw each), so LUDUS_SEED gives the same crop on Android.
        let x = min(lo.x, hi.x) + CGFloat(LudusDice.unit()) * abs(hi.x - lo.x)
        let y = min(lo.y, hi.y) + CGFloat(LudusDice.unit()) * abs(hi.y - lo.y)
        return CGRect(x: x, y: y, width: w, height: h)
    }

    /// The world as a letter's view: whole while the youngest still need every continent (and its
    /// badge) in sight; later a screen-shaped crop of the whole map (on a phone
    /// ≈ 180° of longitude, about twice the scale of the whole world).
    private func worldView(_ focus: CGPoint, pad: CGFloat = 40) -> CGRect {
        if d < 2.5 { return LH.world }
        return fill(LH.world, focus: CGRect(x: focus.x - pad, y: focus.y - pad, width: pad * 2, height: pad * 2))
    }

    private func makeTask() -> PPTask {
        let kind = tier([1, 2, 3, 4.5, 5.5, 7, 8])
        switch kind {
        case 0:
            // Antarctica waits until the badges have faded a little (it's the odd one, drawn as ice).
            let pool = LH.continents.filter { $0 != "Antarctica" || d >= 2 }
            let c = fresh(pool) { $0 }
            return PPTask(target: .continent(c), title: c, icon: LH.icon(c), hint: "A continent", camera: worldView(LH.anchor(c), pad: 60))
        case 1:
            let o = fresh(ppOceans) { $0.name }
            return PPTask(target: .ocean(o), title: o.name, icon: o.icon, hint: o.hint, camera: worldView(LH.oceanPin(o.name), pad: 60))
        case 3:
            let pool = ppFeatures.filter { $0.minD <= d + 0.5 }
            let f = fresh(pool.isEmpty ? Array(ppFeatures.prefix(4)) : pool) { $0.name }
            // Zoom to the feature's part of the world, so a river or a peak is a finger-sized target.
            let pts = f.line.map { LH.point(lat: $0.0, lon: $0.1) }
            let box = pts.dropFirst().reduce(CGRect(origin: pts[0], size: .zero)) { $0.union(CGRect(origin: $1, size: .zero)) }
            let cam = fill(LH.region(f.region).union(box.insetBy(dx: -30, dy: -30)), focus: box.insetBy(dx: -8, dy: -8))
            return PPTask(target: .feature(f), title: f.name, icon: f.icon, hint: f.hint, camera: cam)
        case 5:
            let lat = Double([-30, -15, 0, 15, 30, 45, 60].dicePick()!)
            let lon = Double(LudusDice.int(-11...11) * 15)
            return PPTask(target: .latlon(lat, lon), title: "\(ppLat(lat))  \(ppLon(lon))", icon: "🧭",
                          hint: "Latitude: N/S of the equator · Longitude: E/W of 0°",
                          camera: worldView(LH.point(lat: lat, lon: lon), pad: 70))
        default:
            let pool = kind == 2 ? ppCountries[0] : (kind == 4 ? ppCountries[1] : ppCountries[2])
            let c = fresh(pool) { $0.name }
            let cont = c.name == "Russia" ? "Europe" : c.continent
            var cam = c.name == "Russia" ? LH.world : LH.region(cont).union(LH.mainBox(c).insetBy(dx: -10, dy: -10))
            // A small country (Panama, Rwanda…) would be a few points wide on a whole-continent map:
            // zoom to its neighbourhood (still ~40% of the continent, so there's context to find it by).
            let mb = LH.mainBox(c)
            if c.name != "Russia", max(mb.width, mb.height) < cam.width * 0.07 {
                let w = max(cam.width * 0.4, mb.width * 6), h = max(cam.height * 0.4, mb.height * 6)
                // Off-centre by a random amount, so "the middle of the map" isn't the answer.
                let jx = CGFloat(LudusDice.double(-0.28...0.28)) * w, jy = CGFloat(LudusDice.double(-0.25...0.25)) * h
                cam = CGRect(x: mb.midX - w / 2 + jx, y: mb.midY - h / 2 + jy, width: w, height: h)
            }
            if c.name != "Russia" { cam = fill(cam, focus: mb) }
            return PPTask(target: .country(c), title: c.name, icon: ppFlag(c.name), hint: "In \(LH.continent(of: c, at: LH.pin(c)))", camera: cam)
        }
    }

    func tick(_ dt: Double) {
        guard phase == .playing, stage == .waiting, perQ > 0, clockOn else { return }
        tLeft -= dt
        if tLeft <= 0 { timeout() }
    }

    private func timeout() {
        stage = .wrong; said = "Too slow — the letter's late!"
        miss(reason: "The letters piled up!", delay: 2.4)
        showAnswer(from: nil)
    }

    /// Judges a tap (map space): right, or what was hit instead.
    private func judge(_ p: CGPoint, tol: CGFloat) -> (Bool, String) {
        let land = p.y >= LH.iceTop ? nil : LH.country(at: p)
        let onIce = p.y >= LH.iceTop
        func placeName() -> String {
            if onIce { return "Antarctica" }
            if let land { return land.name }
            return LH.water(at: p).name
        }
        switch task.target {
        case .continent(let c):
            if onIce { return (c == "Antarctica", "Antarctica") }
            if let n = land ?? LH.countryNear(p, tol: tol) {
                let ks = LH.continentChoices(of: n, at: p)
                return (ks.contains(c), ks.contains(c) ? c : ks[0])
            }
            return (false, LH.water(at: p).name)
        case .ocean(let o):
            if onIce { return (false, "Antarctica — that's ice, not sea!") }
            if let land { return (false, "\(land.name) — that's land!") }
            let w = LH.water(at: p)
            return (w.name == o.name, w.name)
        case .country(let c):
            if let land, land.name == c.name { return (true, c.name) }
            if land == nil, LH.countryNear(p, tol: tol)?.name == c.name { return (true, c.name) }
            return (false, placeName())
        case .feature(let f):
            // Never tighter than a fingertip (`tol` ≈ 12 pt, in map units → degrees of longitude).
            let r = max(f.radius, Double(tol) * 0.36 * 1.4)
            let ok = ppDistance((LH.lat(p.y), LH.lon(p.x)), to: f.line) <= r
            return (ok, placeName())
        case .latlon(let a, let b):
            let la = LH.lat(p.y), lo = LH.lon(p.x)
            let ok = ppDeg((la, lo), (a, b)) <= latTol
            return (ok, "\(ppLat((la / 5).rounded() * 5)) \(ppLon((lo / 5).rounded() * 5))")
        }
    }

    /// A tap on the map (map space). `tol` = how far (map units) a coast tap may be from land.
    func send(to p: CGPoint, tol: CGFloat) {
        guard phase == .playing, stage == .waiting else { return }
        let (ok, name) = judge(p, tol: tol)
        tapped = p
        stage = .flying
        Sfx.play(.flap); Sfx.play(.whoosh, volume: 0.5); Haptics.tap(0.4)
        let dur = 0.75
        flight = (nil, p, Date(), dur)
        DispatchQueue.main.asyncAfter(deadline: .now() + dur) { [weak self] in
            guard let self, self.phase == .playing else { return }
            if ok {
                withAnimation(.spring(response: 0.35, dampingFraction: 0.6)) { self.stage = .delivered; self.reveal = true }
                self.said = "Delivered to \(ppThe(self.task.title))!"
                // She lands with a flutter and a happy coo; the sparks fly from where she landed.
                Sfx.play(.flap, volume: 0.8); Sfx.play(.coo)
                if let at = self.landingPoint?() { self.burst(at: at) }
                self.hit()
                DispatchQueue.main.asyncAfter(deadline: .now() + 1.2) { [weak self] in
                    guard let self, self.phase == .playing else { return }
                    self.next()
                }
            } else {
                withAnimation(.spring(response: 0.35, dampingFraction: 0.6)) { self.stage = .wrong }
                Sfx.play(.flap, volume: 0.8); Sfx.play(.coo, volume: 0.6)
                let place = ppThe(name)
                self.said = "Coo? That's \(place)\(place.hasSuffix("!") ? "" : ".")"
                if case .country = self.task.target, let land = LH.country(at: p) { self.wrongCountry = land.name }
                self.miss(reason: "The letters got lost!", delay: 2.6)
                self.showAnswer(from: p)
            }
        }
    }

    /// Pippa flies on to the right place, which lights up; then the next letter.
    private func showAnswer(from p: CGPoint?) {
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.9) { [weak self] in
            guard let self, self.phase == .playing else { return }
            self.flight = (p, self.task.home, Date(), 0.8)
            withAnimation(.easeInOut(duration: 0.4)) { self.reveal = true }
            Sfx.play(.sparkle)
            Sfx.play(.flap, volume: 0.6)
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 2.7) { [weak self] in
            guard let self, self.phase == .playing, !self.dying else { return }
            self.next()
        }
    }

    /// The autoplayer waits for the card to be read (or land) and the clock to start, like a child.
    override var botReady: Bool { stage != .waiting || clockOn }
    override func botAct(correct: Bool) {
        guard stage == .waiting else { return }
        if correct {
            var p = task.home
            if case .ocean(let o) = task.target { p = LH.oceanPin(o.name) }
            send(to: p, tol: 4)
        } else {
            // Somewhere plainly wrong: the far side of the world.
            let h = task.home
            send(to: CGPoint(x: (h.x + 500).truncatingRemainder(dividingBy: 1000), y: max(200, min(600, 800 - h.y))), tol: 4)
        }
    }
}

#if DEBUG
private func ppSelfCheck() {
    // Every country / feature / ocean pin must judge right at its own home.
    for c in ppCountries.flatMap({ $0 }) {
        let p = LH.pin(c)
        if !(LH.country(at: p)?.name == c.name || LH.countryNear(p, tol: 3)?.name == c.name) { print("SELFCHECK FAIL pin \(c.name)") }
    }
    for o in ppOceans {
        let p = LH.oceanPin(o.name)
        if !(LH.country(at: p) == nil && LH.water(at: p).name == o.name) { print("SELFCHECK FAIL ocean \(o.name)") }
    }
    for c in LH.continents where c != "Antarctica" {
        let p = LH.anchor(c)
        let k = LH.country(at: p).map { LH.continent(of: $0, at: p) }
        if k != c { print("SELFCHECK FAIL anchor \(c) \(k ?? "sea")") }
    }
    LH.selfCheckContinents()
    print("SELFCHECK pigeonPost OK: \(ppCountries.map(\.count)) countries")
}
#endif

// MARK: - Pippa

/// Pippa the pigeon, drawn (not an emoji): grey body, petrol-green neck, a letter in her beak.
private struct PPPigeon: View {
    var flap: Double          // 0…1 wing position
    var facingLeft = false
    var letter = true
    var mood: PigeonModel.Stage = .waiting
    var body: some View {
        ZStack {
            // tail
            Path { p in p.move(to: CGPoint(x: 8, y: 34)); p.addLine(to: CGPoint(x: -6, y: 28)); p.addLine(to: CGPoint(x: -4, y: 42)); p.closeSubpath() }
                .fill(Color(hex: 0x5d6670))
            // feet
            if mood != .flying {
                HStack(spacing: 6) {
                    Capsule().fill(Color(hex: 0xe07a74)).frame(width: 3, height: 9)
                    Capsule().fill(Color(hex: 0xe07a74)).frame(width: 3, height: 9)
                }.offset(x: 2, y: 25)
            }
            // body
            Ellipse().fill(LinearGradient(colors: [Color(hex: 0xb8c0c9), Color(hex: 0x8a939e)], startPoint: .top, endPoint: .bottom))
                .frame(width: 44, height: 32).offset(x: 4, y: 8)
            Ellipse().fill(Color(hex: 0xd7dde3)).frame(width: 26, height: 16).offset(x: 10, y: 14)
            // neck sheen
            Circle().fill(LinearGradient(colors: [Color(hex: 0x4caf8f), Color(hex: 0x8a5fb5)], startPoint: .topLeading, endPoint: .bottomTrailing))
                .frame(width: 22, height: 22).offset(x: 17, y: -4)
            // head
            Circle().fill(Color(hex: 0xa9b2bc)).frame(width: 22, height: 22).offset(x: 22, y: -14)
            Circle().fill(.white).frame(width: 8, height: 8).offset(x: 26, y: -16)
            Circle().fill(Color(hex: 0x2a1a10)).frame(width: 4.5, height: 4.5).offset(x: 27, y: -16)
            Path { p in p.move(to: CGPoint(x: 0, y: 0)); p.addLine(to: CGPoint(x: 9, y: 3)); p.addLine(to: CGPoint(x: 0, y: 6)); p.closeSubpath() }
                .fill(Color(hex: 0xe8a23a)).frame(width: 9, height: 6).offset(x: 36, y: -12)
            if letter {
                ZStack {
                    RoundedRectangle(cornerRadius: 2).fill(Color(hex: 0xfbf3df)).frame(width: 20, height: 14)
                        .overlay(RoundedRectangle(cornerRadius: 2).stroke(Color(hex: 0x9c7b33), lineWidth: 1))
                    Path { p in p.move(to: CGPoint(x: 0, y: 0)); p.addLine(to: CGPoint(x: 10, y: 7)); p.addLine(to: CGPoint(x: 20, y: 0)) }
                        .stroke(Color(hex: 0x9c7b33), lineWidth: 1).frame(width: 20, height: 14)
                    Circle().fill(Color(hex: 0xc0392b)).frame(width: 5, height: 5).offset(y: 1)
                }
                .rotationEffect(.degrees(-12)).offset(x: 46, y: -6)
            }
            // wing
            Ellipse().fill(LinearGradient(colors: [Color(hex: 0x9aa3ad), Color(hex: 0x6c757f)], startPoint: .top, endPoint: .bottom))
                .overlay(VStack(spacing: 3) { Capsule().fill(Color(hex: 0x3f464d)).frame(width: 20, height: 2.5)
                                              Capsule().fill(Color(hex: 0x3f464d)).frame(width: 16, height: 2.5) }.offset(x: 4, y: 4))
                .frame(width: 34, height: 18)
                .rotationEffect(.degrees(-10 - flap * 70), anchor: .trailing)
                .offset(x: -2, y: 4 - flap * 6)
            if mood == .delivered {
                Text("♥").font(.system(size: 14, weight: .black)).foregroundStyle(Color(hex: Lu.coral)).offset(x: 30, y: -36)
            }
        }
        .frame(width: 60, height: 60)
        .scaleEffect(x: facingLeft ? -1 : 1, y: 1)
    }
}

// MARK: - View

struct PigeonPostView: View {
    let onClose: () -> Void
    @StateObject private var m = PigeonModel()
    @State private var camFrom = LH.world
    @State private var camTo = LH.world
    @State private var camStart = Date.distantPast
    @State private var mapShell: CGRect = .zero      // the map's frame in the shell's space

    var body: some View {
        ArcadeShell(model: m, spec: GameID.pigeonPost.spec ?? GameSpec(title: "Pigeon Post", mechanic: "", premise: "", game: .pigeonPost),
                    accent: Lu.sky, onClose: onClose, backdrop: { PPSky(paused: m.phase != .playing) }) {
            VStack(spacing: 10) {
                HUDSpace(58)
                letterCard
                GeometryReader { geo in
                    // The map takes all the space between the letter and Pippa's rail — no dead band
                    // of sky. Each letter's view is cropped to this shape (`fill`); the whole world
                    // (the youngest), on a frame taller than the world, opens up the northern sea
                    // above the Arctic, where the chart's compass rose and a ship sit (`mapCam`).
                    let full = max(200, geo.size.height - 74)
                    VStack(spacing: 0) {
                        mapArea(CGSize(width: geo.size.width, height: full)).frame(height: full)
                            .shellFrame { mapShell = $0 }
                        Spacer(minLength: 74)
                    }
                    .onAppear { m.mapAspect = full / max(1, geo.size.width) }
                    .onChange(of: geo.size) { s in m.mapAspect = max(200, s.height - 74) / max(1, s.width) }
                }
            }
            .padding(.horizontal, 12)
        }
        // A task, not a Timer stored on this struct (that was rebuilt on every redraw).
        .task {
            while !Task.isCancelled {
                try? await Task.sleep(nanoseconds: 100_000_000)
                m.tick(0.1)
            }
        }
        .onChange(of: m.taskID) { _ in
            camFrom = currentCam(Date()); camTo = m.task.camera; camStart = Date()
        }
        .onAppear { m.landingPoint = { landingPoint() } }
        .onDisappear { m.landingPoint = nil }
    }

    private func currentCam(_ now: Date) -> CGRect {
        LH.lerp(camFrom, camTo, LH.smooth(now.timeIntervalSince(camStart) / 0.7))
    }

    /// A view rect fitted to the map frame's shape. A rect shorter than the frame (the whole world in
    /// portrait) grows taller, but never past the Antarctic ice: the ice band stays on the bottom
    /// edge and the extra room is open northern sea. Continuous in `r`, so camera moves stay smooth.
    private func mapCam(_ r: CGRect, _ size: CGSize) -> CGRect {
        let a = size.height / max(1, size.width)
        let h = r.width * a
        guard h > r.height else { return r }
        var g = CGRect(x: r.minX, y: r.midY - h / 2, width: r.width, height: h)
        if g.maxY > LH.world.maxY { g.origin.y -= min(g.maxY - LH.world.maxY, (h - r.height) / 2) }
        return g
    }

    // MARK: The letter (the call)
    private var letterCard: some View {
        let t = m.task
        return HStack(spacing: 12) {
            ZStack {
                RoundedRectangle(cornerRadius: 8).fill(Color(hex: 0xfffaf0)).frame(width: 62, height: 46)
                    .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color(hex: 0x9c7b33), lineWidth: 1.5))
                Text(t.icon).font(.system(size: 34))
            }
            .rotationEffect(.degrees(-4))
            VStack(alignment: .leading, spacing: 1) {
                Text("PLEASE DELIVER TO").font(luFont(13, .heavy)).tracking(1.5).foregroundStyle(Color(hex: lhInkSoft))
                Text(t.title).font(luSerif(t.title.count > 16 ? 23 : 28, .black)).foregroundStyle(Color(hex: lhInk))
                    .lineLimit(t.title.count > 20 ? 2 : 1).minimumScaleFactor(0.7)
                if m.hintShown && !t.hint.isEmpty {
                    Text(t.hint).font(luFont(13, .bold)).foregroundStyle(Color(hex: lhInkSoft))
                        .lineLimit(2).minimumScaleFactor(0.7)
                }
            }
            .accessibilityElement(children: .combine)
            Spacer(minLength: 0)
            LibrarySpeakerButton(size: 44) { LibraryVoice.say(t.spoken) }
        }
        .padding(.horizontal, 14).padding(.vertical, 10)
        .frame(maxWidth: .infinity, minHeight: 92)
        .background(LHParchment())
        .overlay(alignment: .bottom) {
            if m.perQ > 0 && m.stage == .waiting {
                LHPatienceBar(left: m.tLeft, total: m.perQ).padding(.horizontal, 16).padding(.bottom, 5)
            }
        }
        .id(m.taskID)
        // A new letter grows in where it stands. (It used to slide down from the top edge, so for
        // its first moments — longer while a cold launch is still busy — it lay over ✕ and ?.)
        .transition(.asymmetric(insertion: .scale(scale: 0.9, anchor: .top).combined(with: .opacity), removal: .opacity))
        .animation(.spring(response: 0.4, dampingFraction: 0.75), value: m.taskID)
    }

    // MARK: The map
    private func mapArea(_ size: CGSize) -> some View {
        // 30 Hz, and only the moving things are redrawn on a tick: the chart itself (land, grid,
        // compass, labels) is an Equatable layer that redraws only when the camera or the letter
        // changes; the wave marks are a still pattern slid sideways; the ship and Pippa are views.
        TimelineView(.animation(minimumInterval: 1.0 / 30, paused: m.phase != .playing)) { tl in
            let now = tl.date
            let cam = LH.Camera(mapCam(currentCam(now), size), size)
            ZStack {
                ZStack {
                    LinearGradient(colors: [Color(hex: 0x6fb6d6), Color(hex: 0x3f87b3)], startPoint: .top, endPoint: .bottom)
                    PPWaves(rect: cam.rect, size: size).equatable()
                        .offset(x: PPWaves.drift(now) * cam.scale - PPWaves.step * cam.scale)
                    PPChart(rect: cam.rect, size: size, task: m.task, taskID: m.taskID, reveal: m.reveal,
                            tint: m.tintAlpha, wrong: m.wrongCountry).equatable()
                    ppShip(cam, now)
                }
                    .frame(width: size.width, height: size.height)
                    .clipShape(RoundedRectangle(cornerRadius: 18))
                    .overlay(RoundedRectangle(cornerRadius: 18).stroke(Color(hex: 0x9c7b33), lineWidth: 3))
                    // The shadow hangs off a still backing card, not the moving chart.
                    .background(RoundedRectangle(cornerRadius: 18).fill(Color(hex: 0x3f87b3))
                        .shadow(color: .black.opacity(0.35), radius: 8, y: 4))
                    .contentShape(Rectangle())
                    .gesture(SpatialTapGesture().onEnded { v in
                        m.send(to: cam.map(v.location), tol: 12 / cam.scale)
                    })
                    // VoiceOver: the map is one element; a continent letter can be sent from its actions.
                    .accessibilityElement()
                    .accessibilityLabel("World map")
                    .accessibilityHint("Tap the map where the letter goes")
                    .accessibilityActions {
                        if m.continentTask {
                            ForEach(LH.continents, id: \.self) { c in
                                Button("Send to \(c)") { m.send(to: LH.anchor(c), tol: 12 / cam.scale) }
                            }
                        }
                    }
                badges(cam)
                if let said = m.said, m.stage != .waiting, m.stage != .flying {
                    Text((m.stage == .delivered ? "✓ " : "✗ ") + said).font(luFont(17, .heavy)).foregroundStyle(Color(hex: lhInk))
                        .padding(.horizontal, 14).padding(.vertical, 8)
                        .background(Capsule().fill(Color(hex: m.stage == .delivered ? 0xd6f0c8 : 0xfbe3d6))
                            .overlay(Capsule().stroke(Color(hex: m.stage == .delivered ? Lu.mint : Lu.coral), lineWidth: 2)))
                        .lineLimit(1).minimumScaleFactor(0.7)
                        .padding(.horizontal, 10)
                        .position(x: size.width / 2, y: size.height - 26)
                        .transition(.scale.combined(with: .opacity))
                        .allowsHitTesting(false)
                }
                perch(size)
                pigeon(cam, size, now)
            }
        }
    }

    /// The continent picture badges for pre-readers (fade out as d rises).
    @ViewBuilder private func badges(_ cam: LH.Camera) -> some View {
        let a = m.badgeAlpha * (m.stage == .waiting ? 1 : 0.35)    // out of Pippa's way once she lands
        if a > 0.01, cam.rect.width > 600 {
            ForEach(LH.continents, id: \.self) { c in
                Text(LH.icon(c)).font(.system(size: 22))
                    .padding(3).background(Circle().fill(Color.white.opacity(0.75)))
                    .position(cam.view(LH.anchor(c)))
                    .opacity(a)
                    .allowsHitTesting(false)
            }
        }
    }

    /// The lighthouse gallery rail under the map, where Pippa waits.
    private func perch(_ size: CGSize) -> some View {
        ZStack(alignment: .leading) {
            RoundedRectangle(cornerRadius: 6).fill(LinearGradient(colors: [Color(hex: 0xd8c9a8), Color(hex: 0xa8946b)], startPoint: .top, endPoint: .bottom))
                .frame(height: 16)
            HStack(spacing: 18) { ForEach(0..<14, id: \.self) { _ in Capsule().fill(Color(hex: 0x8a7350)).frame(width: 5, height: 30) } }
                .offset(y: 22).padding(.leading, 8)
            Text(m.stage == .waiting ? "👆 Tap the map where my letter goes!" : " ")
                .font(luFont(14, .heavy)).foregroundStyle(Color(hex: lhInk))
                .padding(.horizontal, 10).padding(.vertical, 5)
                .background(Capsule().fill(Color.white.opacity(0.85)))
                .offset(x: 92, y: -22)
                .opacity(m.stage == .waiting ? 1 : 0)
        }
        .frame(width: size.width)
        .position(x: size.width / 2, y: size.height + 44)
        .allowsHitTesting(false)
    }

    private func perchSpot(_ size: CGSize) -> CGPoint { CGPoint(x: 44, y: size.height + 18) }

    /// Where Pippa's flight ends (her pin), in the shell's space.
    private func landingPoint() -> CGPoint? {
        guard let f = m.flight, mapShell.width > 0 else { return nil }
        let size = mapShell.size
        let cam = LH.Camera(mapCam(currentCam(Date()), size), size)
        let b = cam.view(f.to)
        return CGPoint(x: mapShell.minX + min(max(b.x, 26), size.width - 26),
                       y: mapShell.minY + min(max(b.y, 44), size.height - 10))
    }

    private func pigeon(_ cam: LH.Camera, _ size: CGSize, _ now: Date) -> some View {
        let home = perchSpot(size)
        var pos = home
        var flying = false
        var facingLeft = false
        if let f = m.flight {
            let a = f.from.map(cam.view) ?? home
            let b = cam.view(f.to)
            let t = LH.smooth(now.timeIntervalSince(f.start) / f.dur)
            let lift = min(140, hypot(b.x - a.x, b.y - a.y) * 0.35)
            pos = CGPoint(x: a.x + (b.x - a.x) * t, y: a.y + (b.y - a.y) * t - lift * 4 * t * (1 - t))
            flying = t < 1
            facingLeft = b.x < a.x
            if t >= 1 { pos = b }
            // Keep her (and her pin) inside the map frame, even for a tap on its very edge.
            if f.from != nil || t > 0.5 {
                pos.x = min(max(pos.x, 26), size.width - 26)
                pos.y = min(max(pos.y, 44), size.height - 10)
            }
        }
        // Just landed: a flutter of the wings as she settles.
        let landT = m.flight.map { now.timeIntervalSince($0.start) - $0.dur } ?? -1
        let flap = flying ? (sin(now.timeIntervalSinceReferenceDate * 22) + 1) / 2
                          : (landT >= 0 && landT < 0.5 ? 0.25 + 0.5 * (sin(landT * 38) + 1) / 2 * (1 - landT / 0.5)
                          : (m.stage == .waiting ? 0.1 + 0.1 * sin(now.timeIntervalSinceReferenceDate * 3) : 0.25))
        let landed = m.flight != nil && !flying
        let showLetter = !(landed && m.stage == .delivered)
        return ZStack {
            if landed {      // a pin where she landed: a check mark or a cross, not colour alone
                AnswerMark(verdict: m.stage == .delivered || m.reveal ? .right : .wrong, size: 18)
                    .position(pos)
            }
            PPPigeon(flap: flap, facingLeft: facingLeft, letter: showLetter, mood: flying ? .flying : m.stage)
                .scaleEffect(flying ? 1.05 : 0.95)
                .position(x: pos.x, y: pos.y - (landed ? 22 : 0))
                .shadow(color: .black.opacity(0.3), radius: 3, y: 2)
        }
        .allowsHitTesting(false)
    }

    // MARK: Drawing the map
    /// When the whole world sits in a tall frame, the open sea above the Arctic gets an old chart's
    /// furniture: a compass rose (north up) on the left and a little ship on the right.
    #if DEBUG
    private static var loggedRoom: CGFloat = -1
    #endif
    fileprivate static func drawNorthSea(_ c: GraphicsContext, vis: CGRect) {
        let room = LH.world.minY - vis.minY           // map units of sea above the drawn world
        #if DEBUG
        if ArcadeModel.paceLog, abs(room - loggedRoom) > 1 { loggedRoom = room; print("[Pigeon] sea room \(Int(room))"); fflush(stdout) }
        #endif
        guard room > 70 else { return }
        // A tall frame (a phone) has room for the chart's title scroll as well.
        let titled = room > 260
        let cy = vis.minY + room * (titled ? 0.64 : 0.55)
        let r = min(150, room * (titled ? 0.2 : 0.36))
        let ink = Color(hex: 0xfdf6e3)
        if titled { drawCartouche(c, at: CGPoint(x: LH.world.midX, y: vis.minY + room * 0.28), size: min(64, room * 0.085)) }
        var rc = c
        rc.translateBy(x: LH.world.minX + 150, y: cy)
        rc.opacity = 0.9
        rc.stroke(Path(ellipseIn: CGRect(x: -r * 0.78, y: -r * 0.78, width: r * 1.56, height: r * 1.56)), with: .color(ink.opacity(0.7)), lineWidth: r * 0.03)
        rc.stroke(Path(ellipseIn: CGRect(x: -r * 0.62, y: -r * 0.62, width: r * 1.24, height: r * 1.24)), with: .color(ink.opacity(0.45)), lineWidth: r * 0.02)
        // Eight points: the four long ones split light/dark like an engraved rose.
        for k in 0..<8 {
            let long = k % 2 == 0
            let len = r * (long ? 0.95 : 0.55), wid = r * (long ? 0.16 : 0.11)
            let ang = Double(k) * .pi / 4
            var pc = rc
            pc.rotate(by: .radians(ang))
            var left = Path(); left.move(to: .zero); left.addLine(to: CGPoint(x: 0, y: -len)); left.addLine(to: CGPoint(x: -wid, y: -wid)); left.closeSubpath()
            var right = Path(); right.move(to: .zero); right.addLine(to: CGPoint(x: 0, y: -len)); right.addLine(to: CGPoint(x: wid, y: -wid)); right.closeSubpath()
            pc.fill(left, with: .color(k == 0 ? Color(hex: 0xc0392b) : ink))
            pc.fill(right, with: .color(k == 0 ? Color(hex: 0x8e2a1f) : Color(hex: 0x9c7b33)))
        }
        rc.fill(Path(ellipseIn: CGRect(x: -r * 0.07, y: -r * 0.07, width: r * 0.14, height: r * 0.14)), with: .color(Color(hex: 0x9c7b33)))
        rc.draw(Text("N").font(.system(size: r * 0.34, weight: .black, design: .serif)).foregroundColor(ink),
                at: CGPoint(x: 0, y: -r * 1.18))
    }

    /// The north sea's geometry (nil when there's no room for it): where the rose and ship sit, and their size.
    fileprivate static func northSea(_ vis: CGRect) -> (cy: CGFloat, r: CGFloat)? {
        let room = LH.world.minY - vis.minY
        guard room > 70 else { return nil }
        let titled = room > 260
        return (vis.minY + room * (titled ? 0.64 : 0.55), min(150, room * (titled ? 0.2 : 0.36)))
    }

    /// A ship bobbing along the top of the chart (a view over the still chart, so only it moves).
    @ViewBuilder private func ppShip(_ cam: LH.Camera, _ now: Date) -> some View {
        if let (cy, r) = Self.northSea(cam.visible) {
            let t = now.timeIntervalSinceReferenceDate
            let bob = CGFloat(sin(t * 1.3)) * 3
            Text("⛵").font(.system(size: r * 0.9 * cam.scale))
                .fixedSize()
                .rotationEffect(.degrees(sin(t * 1.1) * 3))
                .position(cam.view(CGPoint(x: LH.world.maxX - 190, y: cy + bob)))
                .allowsHitTesting(false)
        }
    }

    /// A parchment scroll across the top of the chart: ORBIS TERRARUM ("the circle of the lands",
    /// the Romans' name for the whole world).
    private static func drawCartouche(_ c: GraphicsContext, at p: CGPoint, size fs: CGFloat) {
        let text = c.resolve(Text("ORBIS TERRARUM").font(.system(size: fs, weight: .bold, design: .serif))
            .foregroundColor(Color(hex: lhInk)))
        let tw = text.measure(in: CGSize(width: 2000, height: 400)).width
        let w = tw + fs * 2.2, h = fs * 1.9
        let body = CGRect(x: p.x - w / 2, y: p.y - h / 2, width: w, height: h)
        let paper = Color(hex: 0xf6ead0), shade = Color(hex: 0xd9c393), edge = Color(hex: 0x9c7b33)
        // Rolled ends: a curl on each side, a little lower and darker than the face.
        for side in [-1.0, 1.0] as [CGFloat] {
            let x = side < 0 ? body.minX : body.maxX
            let curl = CGRect(x: x - fs * 0.55, y: body.minY + fs * 0.25, width: fs * 1.1, height: h)
            c.fill(Path(roundedRect: curl, cornerRadius: fs * 0.5), with: .color(shade))
            c.stroke(Path(roundedRect: curl, cornerRadius: fs * 0.5), with: .color(edge), lineWidth: fs * 0.05)
        }
        c.fill(Path(roundedRect: body.offsetBy(dx: 0, dy: fs * 0.12), cornerRadius: fs * 0.2), with: .color(.black.opacity(0.18)))
        c.fill(Path(roundedRect: body, cornerRadius: fs * 0.2), with: .linearGradient(
            Gradient(colors: [paper, shade]), startPoint: CGPoint(x: 0, y: body.minY), endPoint: CGPoint(x: 0, y: body.maxY)))
        c.stroke(Path(roundedRect: body, cornerRadius: fs * 0.2), with: .color(edge), lineWidth: fs * 0.06)
        c.stroke(Path(roundedRect: body.insetBy(dx: fs * 0.22, dy: fs * 0.22), cornerRadius: fs * 0.12),
                 with: .color(Color(hex: 0xb2442e).opacity(0.45)), lineWidth: fs * 0.03)
        c.draw(text, at: CGPoint(x: p.x, y: p.y + fs * 0.04))
    }

    /// The still chart over the sea and its waves: grid, compass rose, lands, the reveal, labels.
    fileprivate static func drawChart(_ ctx: inout GraphicsContext, _ cam: LH.Camera, task: PPTask, reveal: Bool, tint: Double, wrong: String?) {
        var c = ctx
        cam.apply(&c)
        let line = 0.7 / cam.scale
        let vis = cam.visible

        // Lat/long grid: always faint, clearer on lat/long letters.
        var isLatLon = false
        if case .latlon = task.target { isLatLon = true }
        LH.drawGrid(c, step: isLatLon ? 15 : 30, alpha: isLatLon ? 0.35 : 0.12, line: line * (isLatLon ? 1.4 : 1), color: .white)
        drawNorthSea(c, vis: vis)

        // Land.
        let land = Color(hex: 0xe9dcb8)
        var answerCountry: String?
        if case .country(let a) = task.target { answerCountry = a.name }
        var answerContinent: String?
        if case .continent(let a) = task.target { answerContinent = a }
        var tints: [String: Color] = [:]
        // On the reveal the other lands go plain, so the green answer can't be mistaken for a tint
        // (North America's own colour is a green too).
        for k in LH.continents { tints[k] = tint > 0.2 && !reveal ? land.mix(Color(hex: LH.hex(k)), tint * 0.85) : land }
        LH.drawLand(c, visible: vis, line: line) { country, cont in
            if reveal, let answerCountry, country.name == answerCountry { return Color(hex: Lu.mint) }
            if reveal, let answerContinent, cont == answerContinent { return Color(hex: Lu.mint) }
            if let wrong, country.name == wrong { return Color(hex: Lu.coral).opacity(0.85) }
            return tints[cont] ?? land
        }
        // Thrace (Europe) and Sinai (Asia) are coloured — and revealed — by their own continent, the
        // same areas the judge uses (`LH.splitRegions`).
        for r in LH.splitRegions where r.country != wrong {
            guard let country = GeoAtlas.countries.first(where: { $0.name == r.country }), country.box.intersects(vis) else { continue }
            if reveal, answerCountry == r.country { continue }
            var rc = c
            rc.clip(to: r.path)
            let col = reveal && answerContinent == r.continent ? Color(hex: Lu.mint) : (tints[r.continent] ?? land)
            rc.fill(country.path, with: .color(col))
            rc.stroke(country.path, with: .color(.black.opacity(0.28)), lineWidth: line)
        }
        // Antarctica.
        let iceRight = reveal && answerContinent == "Antarctica"
        c.fill(LH.antarctica, with: .color(Color(hex: iceRight ? Lu.mint : 0xf4fbff)))
        c.stroke(LH.antarctica, with: .color(Color(hex: 0x9cc3d8)), lineWidth: line * 1.5)

        // The revealed feature / ocean / lat-long target.
        if reveal {
            switch task.target {
            case .feature(let f):
                let pts = f.line.map { LH.point(lat: $0.0, lon: $0.1) }
                if pts.count == 1 {
                    let r = CGFloat(f.radius) * 2.2
                    c.fill(Path(ellipseIn: CGRect(x: pts[0].x - r, y: pts[0].y - r, width: r * 2, height: r * 2)), with: .color(Color(hex: Lu.mint).opacity(0.55)))
                } else {
                    var p = Path(); p.addLines(pts)
                    let hex: UInt = f.kind == "river" ? 0x1f6fd1 : (f.kind == "desert" ? 0xe8b04a : (f.kind == "reef" ? 0xff7f9a : 0x7a5230))
                    c.stroke(p, with: .color(Color(hex: Lu.mint).opacity(0.5)), style: StrokeStyle(lineWidth: CGFloat(f.radius) * 4, lineCap: .round, lineJoin: .round))
                    c.stroke(p, with: .color(Color(hex: hex)), style: StrokeStyle(lineWidth: f.kind == "river" ? 2.4 : 5, lineCap: .round, lineJoin: .round))
                }
            case .ocean(let o):
                let p = LH.oceanPin(o.name)
                c.fill(Path(ellipseIn: CGRect(x: p.x - 40, y: p.y - 26, width: 80, height: 52)), with: .color(Color(hex: Lu.mint).opacity(0.45)))
            case .latlon(let a, let b):
                let p = LH.point(lat: a, lon: b)
                var h = Path(); h.move(to: LH.point(lat: a, lon: -180)); h.addLine(to: LH.point(lat: a, lon: 180))
                var v = Path(); v.move(to: LH.point(lat: 84, lon: b)); v.addLine(to: CGPoint(x: p.x, y: LH.iceTop))
                c.stroke(h, with: .color(Color(hex: Lu.mint)), lineWidth: 2 / cam.scale)
                c.stroke(v, with: .color(Color(hex: Lu.mint)), lineWidth: 2 / cam.scale)
            default: break
            }
        }
        // Lat/long labels along the edges (in view space).
        if isLatLon {
            for lat in stride(from: -30.0, through: 60, by: 15) {
                let p = cam.view(LH.point(lat: lat, lon: 0))
                guard p.y > 8, p.y < cam.size.height - 8 else { continue }
                ctx.draw(ctx.resolve(Text(ppLat(lat)).font(luFont(13, .heavy)).foregroundColor(Color(hex: lhInk))),
                         at: CGPoint(x: 22, y: p.y))
            }
            // Longitudes on two staggered rows, so neighbours never run into each other.
            for (k, lon) in stride(from: -150.0, through: 150, by: 30).enumerated() {
                let p = cam.view(LH.point(lat: 0, lon: lon))
                let yy = min(cam.view(CGPoint(x: 0, y: LH.iceTop - 6)).y, cam.size.height - 26) + (k % 2 == 0 ? 0 : 16)
                guard p.x > 14, p.x < cam.size.width - 14 else { continue }
                ctx.draw(ctx.resolve(Text(ppLon(lon)).font(luFont(13, .heavy)).foregroundColor(Color(hex: lhInk))),
                         at: CGPoint(x: p.x, y: yy))
            }
        }
    }
}

/// The wave marks on open water, drawn once for a camera and slid sideways by `drift` (they
/// repeat every `step`, so the slide is seamless). One spare column on the left covers the slide.
private struct PPWaves: View, Equatable {
    let rect: CGRect
    let size: CGSize
    static let step: CGFloat = 60
    /// How far the marks have drifted (map units), on an 8 s loop.
    static func drift(_ now: Date) -> CGFloat { CGFloat(now.timeIntervalSinceReferenceDate.truncatingRemainder(dividingBy: 8) / 8) * step }
    var body: some View {
        let cam = LH.Camera(rect, size)
        let spare = Self.step * cam.scale
        Canvas { ctx, _ in
            var c = ctx
            c.translateBy(x: spare, y: 0)
            cam.apply(&c)
            let vis = cam.visible
            let wave = Color.white.opacity(0.18)
            let step = Self.step
            var y = floor(vis.minY / step) * step
            var marks = Path()
            while y < vis.maxY {
                var x = floor(vis.minX / step) * step - step
                while x < vis.maxX {
                    marks.move(to: CGPoint(x: x, y: y + 6)); marks.addQuadCurve(to: CGPoint(x: x + 14, y: y + 6), control: CGPoint(x: x + 7, y: y))
                    x += step
                }
                y += step / 2
            }
            c.stroke(marks, with: .color(wave), lineWidth: 1.4 / cam.scale)
        }
        .frame(width: size.width + spare, height: size.height)
        .frame(width: size.width, height: size.height, alignment: .leading)
    }
}

/// The chart: redrawn only when the camera or what it shows changes (never on a plain tick).
private struct PPChart: View, Equatable {
    let rect: CGRect
    let size: CGSize
    let task: PPTask
    let taskID: Int
    let reveal: Bool
    let tint: Double
    let wrong: String?
    static func == (a: Self, b: Self) -> Bool {
        a.rect == b.rect && a.size == b.size && a.taskID == b.taskID && a.reveal == b.reveal && a.tint == b.tint && a.wrong == b.wrong
    }
    var body: some View {
        Canvas { ctx, sz in
            PigeonPostView.drawChart(&ctx, LH.Camera(rect, sz), task: task, reveal: reveal, tint: tint, wrong: wrong)
        }
    }
}

private extension Color {
    /// Blend toward another colour by t (0…1) — sRGB components.
    func mix(_ o: Color, _ t: Double) -> Color {
        let a = UIColor(self), b = UIColor(o)
        var r1: CGFloat = 0, g1: CGFloat = 0, b1: CGFloat = 0, a1: CGFloat = 0
        var r2: CGFloat = 0, g2: CGFloat = 0, b2: CGFloat = 0, a2: CGFloat = 0
        a.getRed(&r1, green: &g1, blue: &b1, alpha: &a1); b.getRed(&r2, green: &g2, blue: &b2, alpha: &a2)
        let k = CGFloat(t)
        return Color(red: Double(r1 + (r2 - r1) * k), green: Double(g1 + (g2 - g1) * k), blue: Double(b1 + (b2 - b1) * k))
    }
}

/// The sky above the lighthouse: soft dawn blue with drifting clouds. The sky is drawn once; the
/// clouds are Core Animation sprites (no per-frame work in the app) that hold still off play.
private struct PPSky: View {
    var paused = false
    private static let clouds: [AmbientArt] = [CGSize(width: 130, height: 56), CGSize(width: 180, height: 74)].map { sz in
        AmbientArt(sz, view: LHCloud(color: .white.opacity(0.85)))
    }

    var body: some View {
        ZStack {
            LinearGradient(colors: [Color(hex: 0x8fd0ef), Color(hex: 0xc9e8f2), Color(hex: 0xf7e2c0)],
                           startPoint: .top, endPoint: .bottom)
            AmbientLayer(fps: 15, paused: paused) { size in
                let span = Double(size.width + 240)
                return (0..<4).map { i in
                    let speed = 8 + Double(i) * 3, start = Double(i) * 170
                    return AmbientSprite(art: Self.clouds[i % 2],
                                         center: CGPoint(x: 0, y: CGFloat([120, 300, 520, 760][i]) / 874 * size.height),
                                         tracks: [AmbientTrack(keyPath: "position.x", period: span / speed) { t in
                                             (t * speed + start).truncatingRemainder(dividingBy: span) - 120 }])
                }
            }
        }
    }
}
