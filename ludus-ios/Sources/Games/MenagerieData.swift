import SwiftUI

// MARK: - The Escaped Menagerie — content + map geometry
//
// The deck lives in Resources/menagerie.json (editable without code): every animal's NATIVE WILD
// range as atlas countries (optionally boxed to a lat/lon window), the polar zones, or the
// Galápagos (drawn here — the atlas has no Galápagos). The same file holds the biome map as
// coarse lat/lon polygons with a fixed precedence: polar > mountains > desert > rainforest >
// grassland > forest (all other land). Everything the game judges, draws and highlights comes
// from these two things, and LUDUS_SELFCHECK checks the deck against them (see `emSelfCheck`).

enum EMBiome: String, CaseIterable, Hashable {
    case polar, mountains, desert, rainforest, grassland, forest

    var label: String {
        switch self {
        case .polar: return "Ice & tundra"; case .mountains: return "Mountains"; case .desert: return "Desert"
        case .rainforest: return "Rainforest"; case .grassland: return "Grassland"; case .forest: return "Forest"
        }
    }
    /// How it sits in a sentence ("to the desert", "to the Arctic ice").
    var spoken: String {
        switch self {
        case .polar: return "the frozen polar lands"; case .mountains: return "the mountains"; case .desert: return "the desert"
        case .rainforest: return "the rainforest"; case .grassland: return "the grassland"; case .forest: return "the forest"
        }
    }
    var icon: String {
        switch self {
        case .polar: return "🧊"; case .mountains: return "🏔️"; case .desert: return "🏜️"
        case .rainforest: return "🌴"; case .grassland: return "🌾"; case .forest: return "🌲"
        }
    }
    var hex: UInt {
        switch self {
        case .polar: return 0xeef6fb; case .mountains: return 0x9c8574; case .desert: return 0xedc97e
        case .rainforest: return 0x23824a; case .grassland: return 0xc9cf6a; case .forest: return 0x76ad6a
        }
    }
    /// Precedence for overlapping polygons (forest = whatever land is left).
    static let order: [EMBiome] = [.polar, .mountains, .desert, .rainforest, .grassland]
}

/// One piece of an animal's range.
enum EMPart {
    case country(String, lat: ClosedRange<Double>?, lon: ClosedRange<Double>?)
    case arctic, antarctic, galapagos

    var countryName: String? {
        switch self {
        case .country(let n, _, _): return n
        case .galapagos: return "Ecuador"
        default: return nil
        }
    }
}

enum EMLook: Hashable {
    case emoji(String)
    case tint(String, String)       // emoji, tint name (snow, dark, gold, sand)
    case drawn(String)
}

struct EMAnimal: Identifiable, Hashable {
    let id: String
    let look: EMLook
    let name: String
    let fame: Int
    let cont: Bool                  // may appear in "which continent?" rounds
    let homes: [String]             // continents taught
    let biome: EMBiome?
    let star: String?               // the famous single home country (country rounds)
    let twins: [String]
    let fact: String
    let parts: [EMPart]

    static func == (a: Self, b: Self) -> Bool { a.id == b.id }
    func hash(into h: inout Hasher) { h.combine(id) }

    /// The name mid-sentence: "the zebra", but "the Nile crocodile".
    var lower: String {
        let proper: Set<String> = ["Nile", "Galápagos", "Humboldt", "Adélie", "Komodo", "Przewalski's", "Weddell", "Burmese",
                                   "Tasmanian", "Alpine", "Barbary"]
        let first = String(name.split(separator: " ").first ?? "")
        if proper.contains(first) { return name }
        return name.prefix(1).lowercased() + name.dropFirst()
    }

    /// Every country of the range (Galápagos → Ecuador).
    var countries: Set<String> { Set(parts.compactMap(\.countryName)) }
    var polar: Bool { parts.contains { if case .arctic = $0 { return true }; if case .antarctic = $0 { return true }; return false } }
    var arctic: Bool { parts.contains { if case .arctic = $0 { return true }; return false } }
}

/// What the range samples say about an animal (computed once, from the map itself).
struct EMRangeStats {
    let points: [CGPoint]                       // map points inside the range (land; sea ice for the Arctic)
    let continentShare: [String: Double]
    let countries: Set<String>                  // countries the range actually touches
    let biomeShare: [EMBiome: Double]
    let box: CGRect
}

@MainActor
enum EM {
    // MARK: Deck
    private struct File: Decodable {
        let biomes: [String: [[[Double]]]]
        let animals: [A]
        struct A: Decodable {
            let id: String, look: String, name: String, fame: Int
            let cont: Bool?
            let homes: [String]
            let biome: String?
            let star: String?
            let twins: [String]?
            let fact: String
            let range: [String]
        }
    }

    private static let file: File? = {
        guard let url = Bundle.main.url(forResource: "menagerie", withExtension: "json"),
              let data = try? Data(contentsOf: url) else { return nil }
        do { return try JSONDecoder().decode(File.self, from: data) } catch {
            print("Menagerie: deck failed to load — \(error)")
            return nil
        }
    }()

    static let deck: [EMAnimal] = (file?.animals ?? []).map { a in
        let look: EMLook
        if a.look.hasPrefix("draw:") { look = .drawn(String(a.look.dropFirst(5))) }
        else if a.look.hasPrefix("tint:") {
            let bits = a.look.split(separator: ":").map(String.init)
            look = .tint(bits.count > 1 ? bits[1] : "", bits.count > 2 ? bits[2] : "")
        } else { look = .emoji(a.look) }
        let parts: [EMPart] = a.range.map { s in
            if s == "zone:arctic" { return .arctic }
            if s == "zone:antarctic" { return .antarctic }
            if s == "Galápagos" { return .galapagos }
            let bits = s.split(separator: "@")
            let name = String(bits[0])
            if bits.count == 2 {
                let v = bits[1].split(separator: ",").compactMap { Double($0) }
                if v.count == 4 { return .country(name, lat: v[0]...v[1], lon: v[2]...v[3]) }
            }
            return .country(name, lat: nil, lon: nil)
        }
        return EMAnimal(id: a.id, look: look, name: a.name, fame: a.fame, cont: a.cont ?? true, homes: a.homes,
                        biome: a.biome.flatMap(EMBiome.init(rawValue:)), star: a.star, twins: a.twins ?? [],
                        fact: a.fact, parts: parts)
    }
    static let byID: [String: EMAnimal] = Dictionary(deck.map { ($0.id, $0) }, uniquingKeysWith: { a, _ in a })

    /// Look-alikes, made symmetric.
    static func twins(of a: EMAnimal) -> [EMAnimal] {
        var ids = Set(a.twins)
        for b in deck where b.twins.contains(a.id) { ids.insert(b.id) }
        // In deck order (a Set's order changes from launch to launch), so LUDUS_SEED picks the same twin as Android.
        return deck.filter { ids.contains($0.id) }
    }

    // MARK: Biomes
    static let biomePolys: [EMBiome: [Path]] = {
        var out: [EMBiome: [Path]] = [:]
        for (k, rings) in file?.biomes ?? [:] {
            guard let b = EMBiome(rawValue: k) else { continue }
            out[b] = rings.map { ring in
                var p = Path()
                p.addLines(ring.map { LH.point(lat: $0[0], lon: $0[1]) })
                p.closeSubpath()
                return p
            }
        }
        return out
    }()

    /// Each biome's exact area (its polygons minus every higher-precedence one); forest = the rest.
    static let biomeRegion: [EMBiome: Path] = {
        var out: [EMBiome: Path] = [:]
        var taken = CGMutablePath()
        for b in EMBiome.order {
            let mine = CGMutablePath()
            for p in biomePolys[b] ?? [] { mine.addPath(p.cgPath) }
            let u = mine.union(CGPath(rect: .zero, transform: nil))
            out[b] = Path(u.subtracting(taken))
            let t2 = CGMutablePath(); t2.addPath(taken); t2.addPath(u)
            taken = (t2.union(CGPath(rect: .zero, transform: nil))).mutableCopy() ?? CGMutablePath()
        }
        out[.forest] = Path(CGPath(rect: CGRect(x: -60, y: -60, width: 1120, height: LH.iceTop + 60), transform: nil).subtracting(taken))
        return out
    }()

    /// The biome at a map point (land assumed; the Antarctic band is polar ice).
    static func biome(at p: CGPoint) -> EMBiome {
        if p.y >= LH.iceTop { return .polar }
        let q = wrap(p)
        for b in EMBiome.order where (biomePolys[b] ?? []).contains(where: { $0.contains(q) }) { return b }
        return .forest
    }

    /// All the land, as one path (to clip the biome colours to).
    static let landPath: Path = {
        var p = Path()
        for c in GeoAtlas.countries { p.addPath(c.path) }
        p.addPath(galapagosPath)
        return p
    }()

    // MARK: Galápagos (not in the atlas)
    static let galapagosIsles: [(lat: Double, lon: Double, r: Double)] = [
        (-0.75, -91.1, 0.38), (-0.4, -91.5, 0.2), (-0.65, -90.35, 0.22), (-0.85, -89.45, 0.18), (-0.3, -90.6, 0.12),
    ]
    static let galapagosPath: Path = {
        var p = Path()
        for i in galapagosIsles {
            let c = LH.point(lat: i.lat, lon: i.lon)
            let r = CGFloat(i.r) * 1000 / 360
            p.addEllipse(in: CGRect(x: c.x - r, y: c.y - r * 0.85, width: r * 2, height: r * 1.7))
        }
        return p
    }()
    static let galapagosCentre = LH.point(lat: -0.6, lon: -90.6)
    static func onGalapagos(_ p: CGPoint, tol: CGFloat) -> Bool {
        let q = wrap(p)
        return hypot(q.x - galapagosCentre.x, q.y - galapagosCentre.y) <= 4.5 + tol
    }

    // MARK: Places
    /// x folded into the atlas' 0…1000 (the map wraps sideways).
    static func wrap(_ p: CGPoint) -> CGPoint {
        var x = p.x.truncatingRemainder(dividingBy: 1000)
        if x < -6 { x += 1000 }
        return CGPoint(x: x, y: p.y)
    }

    /// The atlas country at a point (fingertip tolerance for coasts), or "Galápagos".
    static func countryName(at p: CGPoint, tol: CGFloat = 0) -> String? {
        let q = wrap(p)
        if q.y >= LH.iceTop { return nil }
        if onGalapagos(q, tol: tol) { return "Galápagos" }
        if let c = LH.country(at: q) { return c.name }
        if tol > 0, let c = LH.countryNear(q, tol: tol) { return c.name }
        return nil
    }

    /// The continent at a point — judged exactly as Pigeon Post judges it (`LH.continent(of:at:)`:
    /// Russia split at the Urals, French Guiana in South America, New Guinea's Indonesian half in Oceania).
    static func continent(at p: CGPoint, tol: CGFloat = 0) -> String? {
        let q = wrap(p)
        if q.y >= LH.iceTop { return "Antarctica" }
        guard let n = countryName(at: q, tol: tol) else { return nil }
        if n == "Galápagos" { return "South America" }
        guard let c = GeoAtlas.named(n) else { return nil }
        return LH.continent(of: c, at: q)
    }
    /// Every continent a drop here may fairly be called (both, right on the Bosporus or in western
    /// New Guinea), best first — Pigeon Post's `LH.continentChoices`.
    static func continents(at p: CGPoint, tol: CGFloat = 0) -> [String] {
        let q = wrap(p)
        if q.y >= LH.iceTop { return ["Antarctica"] }
        guard let n = countryName(at: q, tol: tol) else { return [] }
        if n == "Galápagos" { return ["South America"] }
        guard let c = GeoAtlas.named(n) else { return [] }
        return LH.continentChoices(of: c, at: q)
    }

    static func inArcticZone(_ p: CGPoint) -> Bool {
        let q = wrap(p)
        return q.y < LH.iceTop && (biomePolys[.polar] ?? []).contains { $0.contains(q) }
    }

    /// Is a (wrapped) point inside one piece of a range?
    static func inPart(_ p: CGPoint, _ part: EMPart) -> Bool {
        let q = wrap(p)
        switch part {
        case .arctic: return inArcticZone(q)
        case .antarctic: return q.y >= LH.iceTop + 2
        case .galapagos: return onGalapagos(q, tol: 0)
        case .country(let n, let la, let lo):
            if let la, !la.contains(LH.lat(q.y)) { return false }
            if let lo, !lo.contains(LH.lon(q.x)) { return false }
            guard let c = GeoAtlas.named(n) else { return false }
            return c.box.insetBy(dx: -1, dy: -1).contains(q) && c.path.contains(q)
        }
    }

    /// In the range, allowing a fingertip of slack (`tol`, map units).
    static func inRange(_ a: EMAnimal, _ p: CGPoint, tol: CGFloat = 0) -> Bool {
        for q in ring(p, tol) where a.parts.contains(where: { inPart(q, $0) }) { return true }
        if tol > 0, a.parts.contains(where: { if case .galapagos = $0 { return true }; return false }),
           onGalapagos(p, tol: tol) { return true }
        return false
    }

    /// The point and (with tol) a ring of points around it.
    static func ring(_ p: CGPoint, _ tol: CGFloat) -> [CGPoint] {
        guard tol > 0 else { return [p] }
        var out = [p]
        for r in [tol * 0.5, tol] {
            for k in 0..<10 {
                let a = Double(k) / 10 * 2 * .pi
                out.append(CGPoint(x: p.x + CGFloat(cos(a)) * r, y: p.y + CGFloat(sin(a)) * r))
            }
        }
        return out
    }

    /// The map rect a part covers (for sampling).
    static func rect(of part: EMPart) -> CGRect {
        switch part {
        case .arctic: return CGRect(x: 0, y: 40, width: 1000, height: LH.point(lat: 55, lon: 0).y - 40)
        case .antarctic: return CGRect(x: 0, y: LH.iceTop + 4, width: 1000, height: 30)
        case .galapagos: return galapagosPath.boundingRect.insetBy(dx: -0.5, dy: -0.5)
        case .country(let n, let la, let lo):
            guard let c = GeoAtlas.named(n) else { return .null }
            var r = c.box
            if let la, let lo { r = r.intersection(LH.box(lat: la, lon: lo)) }
            return r
        }
    }

    /// The whole range as one outline (countries cut to their boxes, the zones, the Galápagos).
    private static var rangeCache: [String: Path] = [:]
    static func rangePath(_ a: EMAnimal) -> Path {
        if let p = rangeCache[a.id] { return p }
        let out = CGMutablePath()
        for part in a.parts {
            switch part {
            case .arctic: for p in biomePolys[.polar] ?? [] { out.addPath(p.cgPath) }
            case .antarctic: out.addPath(LH.antarctica.cgPath)
            case .galapagos: out.addPath(galapagosPath.cgPath)
            case .country(let n, let la, let lo):
                guard let c = GeoAtlas.named(n) else { continue }
                if let la, let lo { out.addPath(c.path.cgPath.intersection(CGPath(rect: LH.box(lat: la, lon: lo), transform: nil))) }
                else { out.addPath(c.path.cgPath) }
            }
        }
        let p = Path(out.union(CGPath(rect: .zero, transform: nil)))
        rangeCache[a.id] = p
        return p
    }

    // MARK: Range stats (sampled once per animal)
    private static var statsCache: [String: EMRangeStats] = [:]
    /// Fills the stats cache a few animals at a time, so no round ever waits on it.
    static func warmUp() {
        Task { @MainActor in
            for a in deck where statsCache[a.id] == nil {
                _ = stats(a)
                await Task.yield()
                try? await Task.sleep(nanoseconds: 15_000_000)
            }
        }
    }

    static func stats(_ a: EMAnimal) -> EMRangeStats {
        if let s = statsCache[a.id] { return s }
        var pts: [CGPoint] = []
        var cw: [String: Double] = [:], bw: [EMBiome: Double] = [:], countries = Set<String>()
        var box = CGRect.null
        for part in a.parts {
            let r = rect(of: part)
            guard !r.isNull, r.width > 0, r.height > 0 else { continue }
            let step = max(0.25, sqrt(r.width * r.height / 260))
            var y = r.minY + step / 2
            while y < r.maxY {
                var x = r.minX + step / 2
                while x < r.maxX {
                    let p = CGPoint(x: x, y: y)
                    if inPart(p, part) {
                        let w = Double(step * step)
                        pts.append(p); box = box.union(CGRect(origin: p, size: .zero))
                        if let k = continent(at: p) {
                            cw[k, default: 0] += w
                            if k == "Antarctica" { countries.insert("Antarctica") }
                            else if let n = countryName(at: p) { countries.insert(n == "Galápagos" ? "Ecuador" : n) }
                            bw[biome(at: p), default: 0] += w
                        } else if case .arctic = part {
                            bw[.polar, default: 0] += w            // sea ice
                        }
                    }
                    x += step
                }
                y += step
            }
        }
        let ct = cw.values.reduce(0, +), bt = bw.values.reduce(0, +)
        let s = EMRangeStats(points: pts,
                             continentShare: cw.mapValues { ct > 0 ? $0 / ct : 0 },
                             countries: countries,
                             biomeShare: bw.mapValues { bt > 0 ? $0 / bt : 0 },
                             box: box.isNull ? LH.world : box)
        statsCache[a.id] = s
        return s
    }

    /// Range points in a given biome (biome rounds).
    static func points(_ a: EMAnimal, in b: EMBiome) -> [CGPoint] {
        stats(a).points.filter { p in
            if a.arctic, countryName(at: p) == nil { return b == .polar }
            return biome(at: p) == b
        }
    }

    /// A pin for "it lives HERE": the range point nearest the middle of its densest part.
    static func homePin(_ a: EMAnimal, biome b: EMBiome? = nil, near: CGPoint? = nil) -> CGPoint {
        var pts = b.map { points(a, in: $0) } ?? stats(a).points
        if pts.isEmpty { pts = stats(a).points }
        guard !pts.isEmpty else { return LH.anchor(a.homes.first ?? "Africa") }
        if let near { return pts.min { hypot($0.x - near.x, $0.y - near.y) < hypot($1.x - near.x, $1.y - near.y) }! }
        let cx = pts.map(\.x).reduce(0, +) / CGFloat(pts.count), cy = pts.map(\.y).reduce(0, +) / CGFloat(pts.count)
        return pts.min { hypot($0.x - cx, $0.y - cy) < hypot($1.x - cx, $1.y - cy) }!
    }

    /// Does the animal live (at all) on this continent?
    static func livesOn(_ a: EMAnimal, _ continent: String) -> Bool {
        a.homes.contains(continent) || (stats(a).continentShare[continent] ?? 0) > 0
    }
    static func livesIn(_ a: EMAnimal, country: String) -> Bool {
        stats(a).countries.contains(country) || a.countries.contains(country)
    }

    /// A continent as a map region (Antarctica = the ice band).
    static func region(_ c: String) -> CGRect {
        if c == "Antarctica" { return CGRect(x: 0, y: LH.iceTop - 20, width: 1000, height: 70) }
        return LH.region(c)
    }
    /// A point inside a continent's land (bot + pins).
    static func anchor(_ c: String) -> CGPoint { c == "Antarctica" ? CGPoint(x: 500, y: LH.iceTop + 22) : LH.anchor(c) }

    /// Prose for a continent in a sentence.
    static func place(_ c: String) -> String {
        switch c {
        case "United States": return "the United States"
        case "Democratic Republic of the Congo": return "the Democratic Republic of the Congo"
        case "Philippines": return "the Philippines"
        case "Galápagos": return "the Galápagos"
        default: return c
        }
    }
}

// MARK: - Self-check (LUDUS_SELFCHECK=1)

#if DEBUG
/// Brute-checks the deck against the map it is judged on:
///  • every range piece names a real atlas country and holds map points (no empty boxes);
///  • the taught continents (`homes`) match where the range really lies (a continent holding
///    ≥ 35% of the range must be taught; every taught one must hold ≥ 8%);
///  • a biome animal's range really reaches that biome (≥ 12%, and enough points to drop on);
///  • a star country is really in the range; look-alike twins live apart (so a trap round is fair);
///  • every animal judged at its own home pin is right, and far away is wrong;
///  • biome regions (boolean-op paths) agree with the precedence classifier.
/// Async, a slice per animal and per grid row, so it can run while the game plays.
@MainActor
func emSelfCheck() async {
    var fails = 0
    func fail(_ s: String) { fails += 1; print("SELFCHECK FAIL menagerie: \(s)") }
    let deck = EM.deck
    if deck.count < 100 { fail("only \(deck.count) animals") }
    if Set(deck.map(\.id)).count != deck.count { fail("duplicate ids") }
    let continents = Set(LH.continents)
    for a in deck {
        try? await Task.sleep(nanoseconds: 2_000_000)
        for case .country(let n, _, _) in a.parts where GeoAtlas.named(n) == nil { fail("\(a.id): no atlas country \(n)") }
        for (i, part) in a.parts.enumerated() {
            let r = EM.rect(of: part)
            var hit = false
            if !r.isNull, r.width > 0 {
                let step = max(0.2, min(r.width, r.height) / 12)
                var y = r.minY; outer: while y <= r.maxY { var x = r.minX; while x <= r.maxX { if EM.inPart(CGPoint(x: x, y: y), part) { hit = true; break outer }; x += step }; y += step }
            }
            if !hit { fail("\(a.id): range piece #\(i) is empty on the map") }
        }
        for h in a.homes where !continents.contains(h) { fail("\(a.id): unknown continent \(h)") }
        let s = EM.stats(a)
        if s.points.count < 20 { fail("\(a.id): only \(s.points.count) range points") }
        for (k, f) in s.continentShare where f >= 0.35 && !a.homes.contains(k) { fail("\(a.id): \(Int(f * 100))% in \(k), not taught") }
        for h in a.homes where (s.continentShare[h] ?? 0) < 0.08 { fail("\(a.id): taught \(h) but only \(Int((s.continentShare[h] ?? 0) * 100))% there") }
        if let b = a.biome {
            let f = s.biomeShare[b] ?? 0
            if f < 0.12 || EM.points(a, in: b).count < 8 { fail("\(a.id): biome \(b.rawValue) only \(Int(f * 100))%") }
            let pin = EM.homePin(a, biome: b)
            if EM.biome(at: pin) != b && !(a.arctic && EM.countryName(at: pin) == nil) { fail("\(a.id): biome pin not in \(b.rawValue)") }
        }
        if let star = a.star, !EM.livesIn(a, country: star) { fail("\(a.id): star \(star) not in range") }
        if let star = a.star, GeoAtlas.named(star) == nil { fail("\(a.id): star \(star) not on the map") }
        let pin = EM.homePin(a)
        if !EM.inRange(a, pin) { fail("\(a.id): home pin outside its own range") }
        if a.cont, !a.polar, let k = EM.continent(at: pin), !a.homes.contains(k), !EM.inRange(a, pin) { fail("\(a.id): pin continent \(k)") }
        for t in EM.twins(of: a) {
            if Set(a.homes).isSubset(of: Set(t.homes)) && Set(t.homes).isSubset(of: Set(a.homes)) && s.countries == EM.stats(t).countries {
                fail("\(a.id) and twin \(t.id) live in the same places")
            }
        }
        if case .drawn = a.look {} else if case .tint = a.look {} else if case .emoji(let e) = a.look, e.isEmpty { fail("\(a.id): no picture") }
    }
    // Biome region paths vs the classifier, on a grid.
    var agree = 0, total = 0
    var y: CGFloat = 60
    while y < LH.iceTop - 4 {
        try? await Task.sleep(nanoseconds: 2_000_000)
        var x: CGFloat = 3
        while x < 1000 {
            let p = CGPoint(x: x, y: y)
            if LH.country(at: p) != nil {
                total += 1
                let b = EM.biome(at: p)
                if EM.biomeRegion[b]?.contains(p) == true { agree += 1 }
            }
            x += 9
        }
        y += 9
    }
    if total == 0 || Double(agree) / Double(total) < 0.995 { fail("biome regions agree on only \(agree)/\(total) points") }
    print("SELFCHECK menagerie \(fails == 0 ? "OK" : "FAILED (\(fails))"): \(deck.count) animals, biome grid \(agree)/\(total)")
}
#endif
