import SwiftUI

// Vector geography for the map drills — simplified Natural Earth boundaries
// projected (equirectangular) into a normalized viewBox and stored as SVG path
// strings (the geo-world / geo-us-states content packs; bundled Resources/Geo/*.json). Parsed once into SwiftUI Paths and cached, so a
// full world map is ~175 filled shapes with no image assets and no network. The
// same geometry backs both "name the highlighted region" (MC) and, later, tap-to-locate.

struct GeoRegion: Identifiable {
    let id: String          // stable key (Natural Earth ADMIN)
    let name: String        // display / answer text
    let continent: String
    let rank: Int           // prominence: 2 (most famous) … 7 (obscure)
    let askable: Bool        // false for disputed/dependency territories (still drawn)
    let iso: String?        // 2-letter ISO code, for the emoji flag
    let path: Path          // in viewBox coordinates
    let focus: CGRect       // bbox of the largest landmass (zoom target; ignores exclaves)
    var bounds: CGRect { path.boundingRect }

    // National flag as an emoji, built from the ISO code's regional-indicator letters
    // (🇨🇳 from "CN") — native rendering, no bundled flag images. "" if no code.
    var flag: String {
        guard let iso, iso.count == 2 else { return "" }
        let base: UInt32 = 0x1F1E6   // 🇦
        return iso.uppercased().unicodeScalars.reduce("") { acc, s in
            guard s.value >= 65, s.value <= 90, let scalar = Unicode.Scalar(base + (s.value - 65)) else { return acc }
            return acc + String(scalar)
        }
    }
}

// A named river centerline (open polyline), drawn as a blue line for context.
struct GeoRiver: Identifiable {
    let id = UUID()
    let name: String
    let path: Path
}

struct GeoMap {
    let viewBox: CGRect
    let regions: [GeoRegion]
    let rivers: [GeoRiver]
    let lakes: [Path]         // water bodies, drawn over land (carves lake-inclusive states)
    let neighbors: [Path]     // context countries (e.g. Canada/Mexico), drawn gray
    private let byId: [String: GeoRegion]

    init(viewBox: CGRect, regions: [GeoRegion], rivers: [GeoRiver] = [],
         lakes: [Path] = [], neighbors: [Path] = []) {
        self.viewBox = viewBox
        self.regions = regions
        self.rivers = rivers
        self.lakes = lakes
        self.neighbors = neighbors
        self.byId = Dictionary(regions.map { ($0.id, $0) }, uniquingKeysWith: { a, _ in a })
    }

    func region(_ id: String) -> GeoRegion? { byId[id] }
    var askable: [GeoRegion] { regions.filter(\.askable) }
    func askable(maxRank: Int) -> [GeoRegion] { regions.filter { $0.askable && $0.rank <= maxRank } }
}

enum GeoAtlas {
    // Parsed once and cached; dropped by reload() when ContentStore applies new map data.
    private static let lock = NSLock()
    private static var cachedWorld: GeoMap?
    private static var cachedUS: GeoMap?
    static var world: GeoMap {
        lock.withLock {
            if let cachedWorld { return cachedWorld }
            let m = load(.geoWorld, key: "countries")
            cachedWorld = m
            return m
        }
    }
    static var usStates: GeoMap {
        lock.withLock {
            if let cachedUS { return cachedUS }
            let m = load(.geoUSStates, key: "states")
            cachedUS = m
            return m
        }
    }
    /// Parse fresh maps from the current packs without installing them (see install).
    static func build() -> (world: GeoMap, usStates: GeoMap) {
        (load(.geoWorld, key: "countries"), load(.geoUSStates, key: "states"))
    }
    static func install(_ maps: (world: GeoMap, usStates: GeoMap)) {
        lock.withLock { cachedWorld = maps.world; cachedUS = maps.usStates }
    }

    // Decode the pack and pre-parse every path. Fails loud in DEBUG (no readable copy
    // means the bundled resource is missing — a build mistake, not a runtime condition).
    // A downloaded pack that won't decode, or has no regions, falls back to the bundled copy.
    private static func load(_ pack: ContentStore.Pack, key: String) -> GeoMap {
        let store = ContentStore.shared
        if let m = store.data(pack).flatMap({ parse($0, key: key) }), !m.regions.isEmpty { return m }
        if let m = store.bundledData(pack).flatMap({ parse($0, key: key) }), !m.regions.isEmpty { return m }
        assertionFailure("GeoAtlas: could not load \(pack.rawValue)")
        return GeoMap(viewBox: .zero, regions: [])
    }

    private static func parse(_ data: Data, key: String) -> GeoMap? {
        guard let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
              let vb = root["viewBox"] as? [Double], vb.count == 4,
              let rows = root[key] as? [[String: Any]]
        else { return nil }
        let viewBox = CGRect(x: vb[0], y: vb[1], width: vb[2], height: vb[3])
        let regions: [GeoRegion] = rows.compactMap { r in
            guard let id = r["id"] as? String,
                  let name = r["name"] as? String,
                  let d = r["path"] as? String else { return nil }
            let path = parsePath(d)
            let fb = (r["focus"] as? [Double]).flatMap { $0.count == 4 ? $0 : nil }
            let focus = fb.map { CGRect(x: $0[0], y: $0[1], width: $0[2], height: $0[3]) } ?? path.boundingRect
            return GeoRegion(
                id: id, name: name,
                continent: r["continent"] as? String ?? "",
                rank: (r["rank"] as? NSNumber)?.intValue ?? 5,
                askable: r["askable"] as? Bool ?? true,
                iso: r["iso"] as? String,
                path: path, focus: focus
            )
        }
        let rivers: [GeoRiver] = (root["rivers"] as? [[String: Any]] ?? []).compactMap { r in
            guard let name = r["name"] as? String, let d = r["path"] as? String else { return nil }
            return GeoRiver(name: name, path: parsePath(d))
        }
        let pathList: ([[String: Any]]?) -> [Path] = { rows in
            (rows ?? []).compactMap { ($0["path"] as? String).map(parsePath) }
        }
        return GeoMap(viewBox: viewBox, regions: regions, rivers: rivers,
                      lakes: pathList(root["lakes"] as? [[String: Any]]),
                      neighbors: pathList(root["neighbors"] as? [[String: Any]]))
    }

    // Minimal SVG path parser — absolute M/L with implicit-lineto, and Z. That's the
    // full command set our converter emits ("M x yL x y…Z", subpaths concatenated).
    static func parsePath(_ s: String) -> Path {
        var path = Path()
        var nums: [Double] = []
        var token = ""
        var cmd: Character = " "
        var start = CGPoint.zero

        func flushNumber() {
            if !token.isEmpty { if let v = Double(token) { nums.append(v) }; token = "" }
        }
        func emit() {
            flushNumber()
            switch cmd {
            case "M":
                var i = 0
                while i + 1 < nums.count {
                    let p = CGPoint(x: nums[i], y: nums[i + 1])
                    if i == 0 { path.move(to: p); start = p } else { path.addLine(to: p) }
                    i += 2
                }
            case "L":
                var i = 0
                while i + 1 < nums.count { path.addLine(to: CGPoint(x: nums[i], y: nums[i + 1])); i += 2 }
            case "Z":
                path.closeSubpath()
                _ = start
            default: break
            }
            nums = []
        }

        for ch in s {
            if ch == "M" || ch == "L" || ch == "Z" {
                emit()
                cmd = ch
            } else if ch == " " || ch == "," {
                flushNumber()
            } else {   // digit, '-', or '.'
                if ch == "-" { flushNumber() }   // '-' starts a new number
                token.append(ch)
            }
        }
        emit()
        return path
    }
}
