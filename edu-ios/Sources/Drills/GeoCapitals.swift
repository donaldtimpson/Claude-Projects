import Foundation

// Capital cities for the "Capital of…" multiple-choice drills, keyed by the atlas
// region `id` (Natural Earth ADMIN for countries, state name for US states — see
// GeoData.swift). The table is the geo-capitals content pack (edu-web's
// lib/drills/geo/data/capitals.json; bundled Resources/Geo/capitals.json). Only askable regions need an entry; the drill pools filter to ids
// present here, so an omission simply drops that region from the drill (never a crash).
//
// Judgment calls on multi-/contested-capital cases (the single answer used here):
//   Bolivia → Sucre (constitutional; La Paz is the seat of government)
//   South Africa → Pretoria (executive; also Cape Town / Bloemfontein)
//   Ivory Coast → Yamoussoukro (official; Abidjan is economic)
//   Tanzania → Dodoma (official; Dar es Salaam is largest)
//   Benin → Porto-Novo (official; Cotonou is the seat of government)
//   Netherlands → Amsterdam (constitutional; The Hague is the seat of government)
//   Sri Lanka → Sri Jayawardenepura Kotte (official; Colombo is commercial)
//   eSwatini → Mbabane (administrative; Lobamba is royal/legislative)
//   Myanmar → Naypyidaw · Kazakhstan → Astana · Burundi → Gitega · Israel → Jerusalem
enum GeoCapitals {
    // Country id → capital, and US state id → capital. Loaded once from the pack; dropped
    // by reload() when ContentStore applies a new one.
    static var country: [String: String] { table.country }
    static var state: [String: String] { table.state }

    struct Table { let country: [String: String]; let state: [String: String] }
    private static let lock = NSLock()
    private static var cached: Table?
    private static var table: Table {
        lock.withLock {
            if let cached { return cached }
            let t = build()
            cached = t
            return t
        }
    }
    // A downloaded table that won't decode (or is empty) falls back to the bundled one.
    static func build() -> Table {
        func parse(_ d: Data?) -> Table? {
            guard let root = d.flatMap({ try? JSONSerialization.jsonObject(with: $0) as? [String: [String: String]] }),
                  let country = root["country"], let state = root["state"],
                  !country.isEmpty || !state.isEmpty else { return nil }
            return Table(country: country, state: state)
        }
        let t = parse(ContentStore.shared.data(.geoCapitals)) ?? parse(ContentStore.shared.bundledData(.geoCapitals))
        assert(t != nil, "GeoCapitals: could not load geo-capitals")
        return t ?? Table(country: [:], state: [:])
    }
    /// Install a table built by build() (off the main thread) in one step.
    static func install(_ t: Table) { lock.withLock { cached = t } }
}
