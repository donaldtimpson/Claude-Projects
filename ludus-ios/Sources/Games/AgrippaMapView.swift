import SwiftUI

// MARK: - Agrippa's Map  (Globe Trotters · jigsaw on the real map)
//
// Marcus Agrippa's great map of the world hung in a colonnade in Rome. Here it lies unfinished on
// the mapmaker's desk and you finish it. Every miss shows the answer: the piece (or name) slides to
// where it really belongs and that land flashes; the map also says where you dropped it ("That's
// Laos!"). A finished board gets a wax seal.
//
// Three ways to finish a board:
//   HOLES   pieces of the world in the tray, each with a dashed hole waiting on the map;
//   NAMES   no holes at all — the map is whole, every border drawn: drag each NAME TAG onto its land
//           (the shape can't give it away, only knowing where the country is does);
//   BLANK   a blank map — coastlines only, no borders: drop each country's piece where it lies.
//
// Continuous difficulty (tuned off `d`):
//   boards fade in by tier — continents on the world (1) → famous countries with holes (2.5) → more
//   countries with holes (3.8) → NAMES (5) → BLANK map (6.2) → the hard neighbourhoods (7.4: the
//   Balkans, the Baltic, Central Asia, Indochina, Central America, West Africa… — less famous
//   countries whose neighbours look alike, as names or on the blank map); old boards stay as review;
//   pieces per board 2 → 5; the holes' dashed outlines fade (d 4.6 → 6.5), after the no-hole boards
//   have arrived; snap tolerance 64 pt → 40 pt (never under a fingertip and a half: the skill is
//   knowing WHERE, not steady hands).
// Two ways to move a piece: drag it, or tap it in the tray (it lifts, gold-ringed) and then tap its
// place on the map — for small hands and anyone for whom dragging is hard.
// The sheet fills the phone: a country board is a screen-shaped window of its continent around its
// pieces (off-centre at random), so pieces are 2–3× the size they'd be on a whole-continent map.

private struct APPart { let path: Path; let clip: CGRect? }

private enum APMode { case holes, names, blank }

private struct APPiece: Identifiable {
    let id: String
    let name: String
    let badge: String
    let parts: [APPart]
    let box: CGRect                       // map space
    var pin: CGPoint? = nil               // NAMES: where the tag sits (inside the land)
    var home: CGPoint { pin ?? CGPoint(x: box.midX, y: box.midY) }
}

private struct APBoard {
    let title: String
    let region: CGRect                    // map rect shown
    let pieces: [APPiece]
    let backdrop: [APPart]                // land already drawn (not pieces)
    let continentBoard: Bool
    var mode: APMode = .holes
}

/// Sub-outlines of a country (islands etc.) as separate paths.
private func apSubpaths(_ c: AtlasCountry) -> [Path] {
    var out: [Path] = [], cur = Path(), open = false
    c.path.forEach { e in
        switch e {
        case .move(let p): if open { out.append(cur) }; cur = Path(); cur.move(to: p); open = true
        case .line(let p): cur.addLine(to: p)
        case .closeSubpath: cur.closeSubpath()
        default: break
        }
    }
    if open { out.append(cur) }
    return out
}

/// Where each continent's land is gathered from (drops far-flung islands and the dateline wrap).
private func apWindow(_ cont: String) -> CGRect {
    switch cont {
    case "Europe": return LH.box(lat: 34...82, lon: -32...60)
    case "Asia": return LH.box(lat: -12...82, lon: 25...180)
    case "Africa": return LH.box(lat: -36...38, lon: -26...64)
    case "North America": return LH.box(lat: 5...84, lon: -180...(-10))
    case "South America": return LH.box(lat: -57...14, lon: -92...(-30))
    default: return LH.box(lat: -50...0, lon: 110...180)
    }
}

private func apParts(_ c: AtlasCountry, window: CGRect, clip: CGRect? = nil) -> [APPart] {
    apSubpaths(c).filter { $0.boundingRect.intersects(window) && (clip == nil || $0.boundingRect.intersects(clip!)) }
        .map { APPart(path: $0, clip: clip) }
}
private func apBox(_ parts: [APPart]) -> CGRect {
    parts.reduce(CGRect.null) { acc, p in
        let b = p.clip.map { p.path.boundingRect.intersection($0) } ?? p.path.boundingRect
        return acc.union(b)
    }
}

private let apRussiaWest = CGRect(x: 400, y: 0, width: GeoAtlas.uralsX - 400, height: 900)
private let apRussiaEast = CGRect(x: GeoAtlas.uralsX, y: 0, width: 1000 - GeoAtlas.uralsX, height: 900)

/// A continent as one piece.
private func apContinent(_ cont: String) -> APPiece {
    let win = apWindow(cont)
    var parts: [APPart] = []
    for c in GeoAtlas.countries {
        if c.name == "Russia" {
            if cont == "Europe" { parts += apParts(c, window: win, clip: apRussiaWest) }
            if cont == "Asia" { parts += apParts(c, window: win, clip: apRussiaEast) }
        } else if c.continent == cont {
            parts += apParts(c, window: win)
        }
    }
    return APPiece(id: cont, name: cont, badge: LH.icon(cont), parts: parts, box: apBox(parts))
}

private let apRanks: [String: Int] = Dictionary(GeoShapes.all.map { ($0.name, $0.rank) }, uniquingKeysWith: { a, _ in a })

/// Territories and disputed lands are drawn on the map but never asked as a piece.
private let apNeverAsked: Set<String> = ["Russia", "Western Sahara", "Somaliland", "Somalia", "Northern Cyprus", "Palestine",
                                         "Kosovo", "Taiwan", "Puerto Rico", "Falkland Islands / Malvinas", "New Caledonia"]

/// A country as a piece: its outline inside `window` (mainland + nearby islands).
/// `region` is the board shown: a piece's home (the middle of its box) must lie on it, so a country
/// strung out across the sea (Indonesia, the Philippines…) drops its farthest islands until it
/// does — they stay on the map as plain land (see `board`), only the piece is trimmed.
private func apCountry(_ c: AtlasCountry, window: CGRect, region: CGRect, names: Bool) -> APPiece {
    var parts = apParts(c, window: window)
    let main = LH.mainBox(c)
    func mid(_ r: CGRect) -> CGPoint { CGPoint(x: r.midX, y: r.midY) }
    while parts.count > 1, !region.contains(mid(apBox(parts))) {
        let far = parts.indices.max { a, b in
            let pa = mid(parts[a].path.boundingRect), pb = mid(parts[b].path.boundingRect)
            return hypot(pa.x - main.midX, pa.y - main.midY) < hypot(pb.x - main.midX, pb.y - main.midY)
        }!
        parts.remove(at: far)
    }
    return APPiece(id: c.name, name: apShort[c.name] ?? c.name, badge: apFlag(c.name), parts: parts, box: apBox(parts),
                   pin: names ? LH.pin(c) : nil)
}

/// Tray labels are small: the long official names get their everyday short form.
private let apShort: [String: String] = [
    "Democratic Republic of the Congo": "DR Congo", "Central African Republic": "Central African Rep.",
    "Bosnia and Herzegovina": "Bosnia", "Dominican Republic": "Dominican Rep.", "United Arab Emirates": "UAE",
    "Trinidad and Tobago": "Trinidad", "Equatorial Guinea": "Eq. Guinea", "Côte d'Ivoire": "Ivory Coast",
    "North Macedonia": "N. Macedonia",
]

private let apISO: [String: String] = {
    struct F: Decodable { let countries: [C]; struct C: Decodable { let name: String; let iso: String? } }
    guard let url = Bundle.main.url(forResource: "world-countries", withExtension: "json"),
          let data = try? Data(contentsOf: url), let f = try? JSONDecoder().decode(F.self, from: data) else { return [:] }
    return Dictionary(f.countries.compactMap { c in c.iso.map { (c.name, $0) } }, uniquingKeysWith: { a, _ in a })
}()
private func apFlag(_ name: String) -> String {
    guard let iso = apISO[name], iso.count == 2 else { return "📍" }
    return iso.uppercased().unicodeScalars.compactMap { UnicodeScalar(127397 + $0.value) }.map(String.init).joined()
}

/// Boards of countries are drawn from these continents (Oceania is too small for a board).
private let apBoardContinents = ["Africa", "Asia", "Europe", "North America", "South America"]

/// The hard boards: neighbourhoods of less-famous countries whose neighbours look alike.
private struct APCluster { let title: String; let cont: String; let names: [String] }
private let apClusters: [APCluster] = [
    APCluster(title: "the Balkans", cont: "Europe", names: ["Serbia", "Bosnia and Herzegovina", "Croatia", "Montenegro", "North Macedonia", "Albania", "Slovenia", "Bulgaria"]),
    APCluster(title: "the Baltic", cont: "Europe", names: ["Estonia", "Latvia", "Lithuania", "Belarus"]),
    APCluster(title: "Central Europe", cont: "Europe", names: ["Czechia", "Slovakia", "Austria", "Hungary", "Slovenia", "Switzerland"]),
    APCluster(title: "Eastern Europe", cont: "Europe", names: ["Moldova", "Romania", "Ukraine", "Belarus"]),
    APCluster(title: "West Africa", cont: "Africa", names: ["Guinea", "Guinea-Bissau", "Sierra Leone", "Liberia", "Senegal", "Gambia"]),
    APCluster(title: "the Gulf of Guinea", cont: "Africa", names: ["Ghana", "Togo", "Benin", "Côte d'Ivoire", "Nigeria"]),
    APCluster(title: "Southern Africa", cont: "Africa", names: ["Zambia", "Zimbabwe", "Malawi", "Mozambique", "Botswana", "Namibia"]),
    APCluster(title: "the Great Lakes", cont: "Africa", names: ["Rwanda", "Burundi", "Uganda", "Tanzania", "Kenya"]),
    APCluster(title: "the Sahel", cont: "Africa", names: ["Mali", "Niger", "Chad", "Burkina Faso", "Mauritania"]),
    APCluster(title: "Northeast Africa", cont: "Africa", names: ["Ethiopia", "Eritrea", "Djibouti", "South Sudan", "Sudan"]),
    APCluster(title: "Central Asia", cont: "Asia", names: ["Uzbekistan", "Turkmenistan", "Kyrgyzstan", "Tajikistan", "Afghanistan", "Kazakhstan"]),
    APCluster(title: "the Middle East", cont: "Asia", names: ["Syria", "Iraq", "Jordan", "Lebanon", "Israel"]),
    APCluster(title: "Indochina", cont: "Asia", names: ["Laos", "Cambodia", "Thailand", "Myanmar", "Vietnam"]),
    APCluster(title: "Arabia", cont: "Asia", names: ["Saudi Arabia", "Yemen", "Oman", "United Arab Emirates", "Qatar", "Kuwait"]),
    APCluster(title: "the Caucasus", cont: "Asia", names: ["Georgia", "Armenia", "Azerbaijan"]),
    APCluster(title: "South Asia", cont: "Asia", names: ["Nepal", "Bhutan", "Bangladesh", "Sri Lanka", "Pakistan"]),
    APCluster(title: "Central America", cont: "North America", names: ["Guatemala", "Honduras", "El Salvador", "Nicaragua", "Costa Rica", "Panama", "Belize"]),
    APCluster(title: "the Caribbean", cont: "North America", names: ["Cuba", "Haiti", "Dominican Republic", "Jamaica", "Bahamas"]),
    APCluster(title: "the Andes", cont: "South America", names: ["Ecuador", "Peru", "Bolivia", "Chile"]),
    APCluster(title: "southern South America", cont: "South America", names: ["Paraguay", "Uruguay", "Bolivia", "Argentina"]),
    APCluster(title: "South America's north coast", cont: "South America", names: ["Guyana", "Suriname", "Venezuela", "Colombia"]),
]
private func apAtlas(_ name: String) -> AtlasCountry? { GeoAtlas.countries.first { $0.name == name } }

@MainActor
private final class AgrippaModel: ArcadeModel {
    @Published var board: APBoard
    @Published var placed: Set<String> = []
    @Published var boardID = 0
    @Published var flash: (id: String, wrong: Bool, at: Date)?
    @Published var flyer: (piece: String, from: CGPoint, start: Date)?     // a wrong piece sliding home (map space)
    @Published var wrongLand: String?                                      // NAMES: the land a wrong tag landed on
    @Published var note: String?
    @Published var sealed = false
    /// The sheet's shape (height ÷ width), reported by the view, so a board's window fills it.
    var sheetAspect: CGFloat = 1.45
    /// The map board's frame in the shell's space (the view reports it), for the burst point.
    var boardShell: CGRect = .zero
    private var lastTitle = ""

    /// About 75 s a level for a child: ~4 s a land at I → 5.5 s by VI: 12 at I (50 s), then 15 (~70–80 s).
    override func perLevel(_ level: Int) -> Int { level == 1 ? 12 : 15 }

    init() {
        board = APBoard(title: "", region: LH.world, pieces: [], backdrop: [], continentBoard: true)
        super.init(key: GameID.agrippaMap.rawValue)
        #if DEBUG
        if ProcessInfo.processInfo.environment["LUDUS_SELFCHECK"] != nil { selfCheck() }
        #endif
    }

    var holeAlpha: Double { ramp(1, 0, from: 4.6, to: 6.5) }
    var tolPt: CGFloat { CGFloat(ramp(64, 40, to: 9)) }
    var remaining: [APPiece] { board.pieces.filter { !placed.contains($0.id) && flyer?.piece != $0.id } }

    override func onBegin() { newBoard() }

    func newBoard() {
        var b = makeBoard()
        if b.title == lastTitle { b = makeBoard() }
        lastTitle = b.title
        board = b; placed = []; flash = nil; flyer = nil; note = nil; sealed = false; wrongLand = nil
        boardID += 1
    }

    // MARK: Making boards

    /// A window of the sheet's shape `w` map units wide that holds all of `focus`, off-centre at random.
    private func window(around focus: CGRect, width w0: CGFloat) -> CGRect {
        let a = max(0.6, sheetAspect)
        var w = max(w0, focus.width * 1.25), h = w * a
        if focus.height * 1.25 > h { h = focus.height * 1.25; w = h / a }
        // Through LudusDice (one draw each, always), so LUDUS_SEED gives the same window on Android.
        let x0 = focus.maxX + w * 0.06 - w, y0 = focus.maxY + h * 0.06 - h
        let x = x0 + CGFloat(LudusDice.unit()) * (max(x0, focus.minX - w * 0.06) - x0)
        let y = y0 + CGFloat(LudusDice.unit()) * (max(y0, focus.minY - h * 0.06) - y0)
        return CGRect(x: x, y: y, width: w, height: h)
    }

    private func makeBoard(kind forced: Int? = nil) -> APBoard {
        let n = rampInt(2, 5, to: 7)
        var kind = forced ?? tier([1, 2.5, 3.8, 5, 6.2, 7.4])
        #if DEBUG
        if forced == nil, let k = Int(ProcessInfo.processInfo.environment["LUDUS_AP_KIND"] ?? "") { kind = k }
        #endif
        switch kind {
        case 0:
            let all = ["Africa", "Asia", "Europe", "North America", "South America", "Oceania"].map(apContinent)
            // Early on the big, easy shapes go missing first.
            let easy = ["Africa", "South America", "Oceania", "North America"]
            let order = d < 2 ? all.filter { easy.contains($0.id) }.diceShuffled() : all.diceShuffled()
            let pieces = Array(order.prefix(min(n + 1, 6)))
            let ids = Set(pieces.map(\.id))
            let back = all.filter { !ids.contains($0.id) }.flatMap(\.parts)
            return APBoard(title: "the World", region: LH.world.insetBy(dx: 0, dy: 40), pieces: pieces, backdrop: back, continentBoard: true)
        case 5:
            return clusterBoard(n: max(3, n), mode: LudusDice.coin() ? .names : .blank)
        default:
            let mode: APMode = kind == 3 ? .names : (kind == 4 ? .blank : .holes)
            let maxRank = [1: 2, 2: 3, 3: 3, 4: 4][kind] ?? 3
            let minRank = [1: 1, 2: 3, 3: 2, 4: 3][kind] ?? 1
            let width: CGFloat = [1: 125, 2: 105, 3: 115, 4: 105][kind] ?? 110
            return neighbourhoodBoard(n: n, mode: mode, minRank: minRank, maxRank: maxRank, width: width)
        }
    }

    /// A screen-shaped window of one continent around a seed country, with `n` pieces inside it.
    private func neighbourhoodBoard(n: Int, mode: APMode, minRank: Int, maxRank: Int, width: CGFloat) -> APBoard {
        for attempt in 0..<30 {
            let cont = apBoardContinents.dicePick()!
            let region = LH.region(cont)
            let usable = GeoAtlas.countries.filter { c in
                let mb = LH.mainBox(c), r = apRanks[c.name] ?? 9
                return c.continent == cont && !apNeverAsked.contains(c.name) && r <= maxRank &&
                    (mode == .names ? mb.width >= 2.5 : (mb.width >= 5 && mb.height >= 4)) && region.intersects(mb)
            }
            let fresh = usable.filter { (apRanks[$0.name] ?? 9) >= minRank }
            guard let seed = fresh.dicePick() else { continue }
            let w = width * (attempt > 15 ? 1.4 : 1)
            let win = window(around: LH.mainBox(seed), width: w)
            let inside = usable.filter { $0.name != seed.name && win.insetBy(dx: 2, dy: 2).contains(LH.mainBox($0)) }.diceShuffled()
            guard inside.count >= 1 else { continue }
            let chosen = [seed] + Array(inside.prefix(n - 1))
            return board(chosen, title: cont, region: win, mode: mode)
        }
        return clusterBoard(n: n, mode: mode)
    }

    private func clusterBoard(n: Int, mode: APMode) -> APBoard {
        let cl = apClusters.dicePick()!
        let all = cl.names.compactMap(apAtlas)
        let chosen = Array(all.diceShuffled().prefix(n))
        let focus = chosen.map(LH.mainBox).reduce(CGRect.null) { $0.union($1) }
        let win = window(around: focus, width: focus.width * 1.3)
        return board(chosen, title: cl.title, region: win, mode: mode)
    }

    private func board(_ chosen: [AtlasCountry], title: String, region: CGRect, mode: APMode) -> APBoard {
        let pieces = chosen.map { apCountry($0, window: region.insetBy(dx: -30, dy: -30), region: region, names: mode == .names) }
        let ids = Set(pieces.map(\.id))
        let win = region.insetBy(dx: -40, dy: -40)
        // Islands trimmed off a piece (see `apCountry`) are still drawn, as land already in place.
        let trimmed = zip(chosen, pieces).flatMap { c, pc -> [APPart] in
            let kept = pc.parts.map { $0.path.boundingRect }
            return apParts(c, window: region.insetBy(dx: -30, dy: -30)).filter { !kept.contains($0.path.boundingRect) }
        }
        let back = GeoAtlas.countries.filter { !ids.contains($0.name) && $0.box.intersects(win) }
            .flatMap { apParts($0, window: win) } + trimmed
        return APBoard(title: title, region: region, pieces: pieces, backdrop: back, continentBoard: false, mode: mode)
    }

    // MARK: Play

    /// A piece (or a name tag) dropped at map point `p`; `tol` = snap distance in map units.
    func drop(_ id: String, at p: CGPoint, tol: CGFloat) {
        guard phase == .playing, let piece = board.pieces.first(where: { $0.id == id }), !placed.contains(id), flyer == nil else { return }
        let right: Bool
        var landed: String?
        if board.mode == .names {
            // Judged by the land under the pin: inside the country, or a fingertip from its middle.
            let under = LH.country(at: p)
            landed = under?.name
            right = under?.name == piece.id || hypot(p.x - piece.home.x, p.y - piece.home.y) <= tol * 0.5
        } else {
            // Within the (generous, ≥ 40 pt) snap — and nearer its own home than any other piece's
            // still-open home, so a wide snap never accepts a piece dropped on its neighbour's spot.
            let mine = hypot(p.x - piece.home.x, p.y - piece.home.y)
            let nearerOther = board.pieces.contains {
                $0.id != id && !placed.contains($0.id) && hypot(p.x - $0.home.x, p.y - $0.home.y) < mine
            }
            right = mine <= tol && !nearerOther
        }
        if right {
            withAnimation(.spring(response: 0.3, dampingFraction: 0.6)) { _ = placed.insert(id) }
            flash = (id, false, Date())
            note = "\(piece.badge) \(piece.name)!"
            // Stamped down: a thud, an ink ring (drawn with the flash) and the sparks from the spot.
            Sfx.play(.thud)
            if boardShell.width > 0 {
                let v = LH.Camera(board.region, boardShell.size).view(piece.home)
                burst(at: CGPoint(x: boardShell.minX + v.x, y: boardShell.minY + v.y))
            }
            hit()
            checkDone()
        } else {
            // Where did it land? Name it, then slide the piece (or tag) home.
            if board.mode == .names {
                let here = landed.map { apShort[$0] ?? $0 }
                note = here.map { "That's \($0) — \(piece.name) is here!" } ?? "That's the sea — \(piece.name) is here!"
                wrongLand = landed
            } else {
                let near = board.pieces.first { !placed.contains($0.id) && $0.id != id && hypot(p.x - $0.home.x, p.y - $0.home.y) <= tol }
                note = near.map { "That's where \($0.name) goes!" } ?? "\(piece.name) goes here!"
            }
            flyer = (id, p, Date())
            flash = (id, true, Date())
            Sfx.play(.whoosh)
            miss(reason: "The map got muddled!", delay: 1.8)
            let bid = boardID
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.9) { [weak self] in
                guard let self, self.phase == .playing, self.boardID == bid else { return }
                self.flyer = nil
                withAnimation(.spring(response: 0.3, dampingFraction: 0.6)) { _ = self.placed.insert(id) }
                Sfx.play(.thud)
                self.checkDone()
            }
            DispatchQueue.main.asyncAfter(deadline: .now() + 1.8) { [weak self] in
                guard let self, self.boardID == bid else { return }
                self.wrongLand = nil
            }
        }
    }

    private func checkDone() {
        guard placed.count == board.pieces.count else { return }
        let bid = boardID
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) { [weak self] in
            guard let self, self.phase == .playing, self.boardID == bid else { return }
            withAnimation(.spring(response: 0.4, dampingFraction: 0.55)) { self.sealed = true }
            Sfx.play(.sparkle); Haptics.success()
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 1.7) { [weak self] in
            guard let self, self.phase == .playing, !self.dying, self.boardID == bid else { return }
            self.newBoard()
        }
    }

    override func botAct(correct: Bool) {
        guard let p = remaining.first, flyer == nil else { return }
        if correct { drop(p.id, at: p.home, tol: 4) }
        else {
            // A plainly wrong spot: the far corner — checked to be outside the piece (a big country
            // can reach the corner on a NAMES board), else any grid point that is.
            let r = board.region
            func wrong(_ q: CGPoint) -> Bool {
                LH.country(at: q)?.name != p.id && hypot(q.x - p.home.x, q.y - p.home.y) > max(8, r.width * 0.12)
            }
            // Most slips are the classic mix-up — onto another open piece's home (so "That's where X
            // goes!" and the neighbour's land are tested); the rest go somewhere plainly wrong.
            let mixUps = remaining.filter { $0.id != p.id && wrong($0.home) }
            if let o = mixUps.botPick(), LudusDice.botUnit() < 0.7 { drop(p.id, at: o.home, tol: 4); return }
            var far = CGPoint(x: p.home.x > r.midX ? r.minX + r.width * 0.15 : r.maxX - r.width * 0.15,
                              y: p.home.y > r.midY ? r.minY + r.height * 0.15 : r.maxY - r.height * 0.15)
            if !wrong(far) {
                var grid: [CGPoint] = []
                for i in 1...9 {
                    for j in 1...9 {
                        let fx = CGFloat(i) / 10, fy = CGFloat(j) / 10
                        grid.append(CGPoint(x: r.minX + r.width * fx, y: r.minY + r.height * fy))
                    }
                }
                far = grid.filter(wrong).botPick() ?? far
            }
            drop(p.id, at: far, tol: 4)
        }
    }

    #if DEBUG
    /// LUDUS_SELFCHECK: every cluster name is a real atlas country; every board of every kind has 2+
    /// pieces, all inside the shown window; a NAMES pin lies inside its own country (so the right
    /// drop is judged right); no territory/disputed land is ever a piece.
    private func selfCheck() {
        for cl in apClusters {
            for n in cl.names { precondition(apAtlas(n) != nil, "Agrippa: no atlas country \(n)") }
        }
        // Every country (the strung-out island ones are the risk) in many windows around it, at
        // every sheet shape: its home always lands on the board.
        let shape = sheetAspect
        var homes = 0
        for a in [0.6, 1.0, 1.45, 2.1] as [CGFloat] {
            sheetAspect = a
            for c in GeoAtlas.countries where !apNeverAsked.contains(c.name) {
                for w in [70, 105, 125, 150] as [CGFloat] {
                    for _ in 0..<4 {
                        let win = window(around: LH.mainBox(c), width: w)
                        let p = apCountry(c, window: win.insetBy(dx: -30, dy: -30), region: win, names: false)
                        precondition(win.contains(p.home), "Agrippa: \(c.name)'s home outside a \(Int(w)) window")
                        homes += 1
                    }
                }
            }
        }
        sheetAspect = shape
        var boards = 0
        for kind in 0...5 {
            for _ in 0..<250 {
                let b = makeBoard(kind: kind)
                precondition(b.pieces.count >= 2, "Agrippa: board with \(b.pieces.count) pieces (kind \(kind))")
                for p in b.pieces {
                    precondition(!apNeverAsked.contains(p.id) || kind == 0, "Agrippa: asked \(p.id)")
                    if kind > 0 {
                        precondition(b.region.insetBy(dx: -2, dy: -2).intersects(p.box), "Agrippa: \(p.id) outside the window")
                        precondition(b.region.contains(p.home), "Agrippa: \(p.id)'s home outside the window")
                    }
                    if b.mode == .names, let c = apAtlas(p.id) {
                        precondition(LH.country(at: p.home)?.name == c.name, "Agrippa: \(p.id) pin not inside it")
                    }
                }
                boards += 1
            }
        }
        print("SELFCHECK agrippaMap OK: \(apClusters.count) clusters, \(homes) country homes, \(boards) boards dealt")
    }
    #endif
}

// MARK: - Drawing

private func apFill(_ ctx: GraphicsContext, _ parts: [APPart], _ shading: GraphicsContext.Shading) {
    for p in parts {
        var c = ctx
        if let clip = p.clip { c.clip(to: Path(clip)) }
        c.fill(p.path, with: shading)
    }
}
private func apStroke(_ ctx: GraphicsContext, _ parts: [APPart], _ color: Color, _ style: StrokeStyle) {
    for p in parts {
        var c = ctx
        if let clip = p.clip { c.clip(to: Path(clip)) }
        c.stroke(p.path, with: .color(color), style: style)
    }
}

private func apPieceHex(_ piece: APPiece, _ board: APBoard) -> UInt {
    if board.continentBoard { return LH.hex(piece.id) }
    let palette: [UInt] = [0xe8973a, 0x63b96b, 0x4fa6cf, 0xa96fd6, 0xe0684f, 0xf5c542]
    let i = board.pieces.firstIndex { $0.id == piece.id } ?? 0
    return palette[i % palette.count]
}

/// One piece drawn to fit a box (tray slots, the dragged piece).
private struct APPieceShape: View {
    let piece: APPiece
    let hex: UInt
    var scale: CGFloat? = nil      // map → view scale; nil = fit the frame
    var body: some View {
        Canvas { ctx, size in
            let b = piece.box
            let k = scale ?? min(size.width / max(b.width, 1), size.height / max(b.height, 1)) * 0.92
            ctx.translateBy(x: size.width / 2, y: size.height / 2)
            ctx.scaleBy(x: k, y: k)
            ctx.translateBy(x: -b.midX, y: -b.midY)
            var shadow = ctx
            shadow.translateBy(x: 1.5 / k, y: 2.5 / k)
            apFill(shadow, piece.parts, .color(.black.opacity(0.35)))
            apFill(ctx, piece.parts, .color(Color(hex: hex)))
            apStroke(ctx, piece.parts, Color(hex: 0x4a2f12), StrokeStyle(lineWidth: 1.2 / k, lineJoin: .round))
        }
    }
}

/// A name tag (NAMES boards): the flag and the name on a parchment label.
private struct APTag: View {
    let piece: APPiece
    var lifted = false
    var body: some View {
        HStack(spacing: 5) {
            Text(piece.badge).font(.system(size: 16))
            Text(piece.name).font(luFont(14, .heavy)).foregroundStyle(Color(hex: lhInk))
                .lineLimit(1).minimumScaleFactor(0.75)
        }
        .padding(.horizontal, 10).padding(.vertical, 7)
        .background(Capsule().fill(LinearGradient(colors: [Color(hex: 0xfbf0d6), Color(hex: 0xefdcb2)], startPoint: .top, endPoint: .bottom)))
        .overlay(Capsule().stroke(Color(hex: 0x9c7b33), lineWidth: 1.5))
        .shadow(color: .black.opacity(lifted ? 0.45 : 0.25), radius: lifted ? 6 : 2, y: lifted ? 4 : 1)
    }
}

// MARK: - View

struct AgrippaMapView: View {
    let onClose: () -> Void
    @StateObject private var m = AgrippaModel()
    @State private var dragging: String?
    /// Tap-to-place: the piece (or tag) tapped in the tray, waiting for a tap on the map.
    @State private var picked: String?
    @State private var dragAt: CGPoint = .zero          // finger, in the "ap" space
    @State private var boardFrame: CGRect = .zero

    /// How far above the finger a dragged piece's middle / a tag's pin sits (so the finger never hides it).
    private var lift: CGFloat { m.board.mode == .names ? 40 : 46 }

    var body: some View {
        ArcadeShell(model: m, spec: GameID.agrippaMap.spec ?? GameSpec(title: "Agrippa's Map", mechanic: "", premise: "", game: .agrippaMap),
                    accent: Lu.gold, onClose: onClose, backdrop: { APDesk() }) {
            GeometryReader { root in
                VStack(spacing: 8) {
                    HUDSpace(58)
                    ribbon
                    GeometryReader { outer in
                        // A country board fills the sheet (its window was cut to this shape); the
                        // world board keeps the world's shape.
                        let r = m.board.region
                        let h = m.board.continentBoard
                            ? min(outer.size.height, max(220, outer.size.width * r.height / max(r.width, 1) * 1.04))
                            : outer.size.height
                        VStack(spacing: 0) {
                            Spacer(minLength: 0)
                            GeometryReader { g in
                                boardView(g.size)
                                    .shellFrame { m.boardShell = $0 }
                                    .onAppear { boardFrame = g.frame(in: .named("ap")) }
                                    .onChange(of: g.frame(in: .named("ap"))) { f in boardFrame = f }
                            }
                            .frame(height: h)
                            Spacer(minLength: 0)
                        }
                        .onAppear { m.sheetAspect = outer.size.height / max(1, outer.size.width) }
                        .onChange(of: outer.size) { s in m.sheetAspect = s.height / max(1, s.width) }
                    }
                    // Sideways on a tablet the tray runs the full width: bigger pieces, so they
                    // don't huddle in the middle of it.
                    tray(big: root.size.width > 900).frame(height: m.board.mode == .names ? 104 : (root.size.width > 900 ? 150 : 132))
                }
                .padding(.horizontal, 10).padding(.bottom, 6)
                .overlay { draggedPiece(root.size) }
            }
            .coordinateSpace(name: "ap")
        }
    }

    private var cam: LH.Camera { LH.Camera(m.board.region, boardFrame.size) }

    private var ribbon: some View {
        let b = m.board
        let hint: String
        switch b.mode {
        case .holes: hint = "Drag — or tap — each piece home"
        case .names: hint = "No holes! Drag or tap each name onto its land"
        case .blank: hint = "A blank map! Drag or tap each land where it lies"
        }
        return HStack(spacing: 10) {
            Text("🏛️").font(.system(size: 30))
            VStack(alignment: .leading, spacing: 0) {
                Text("AGRIPPA'S MAP OF").font(luFont(12, .heavy)).tracking(1.5).foregroundStyle(Color(hex: lhInkSoft))
                Text(b.title.isEmpty ? " " : (b.continentBoard ? "The World" : b.title.prefix(1).uppercased() + b.title.dropFirst()))
                    .font(luSerif(26, .black)).foregroundStyle(Color(hex: lhInk)).lineLimit(1).minimumScaleFactor(0.7)
            }
            Spacer(minLength: 0)
            Text(m.note ?? hint)
                .font(luFont(13, .heavy)).foregroundStyle(Color(hex: lhInk))
                .multilineTextAlignment(.trailing).lineLimit(3).minimumScaleFactor(0.75)
                .frame(maxWidth: 150, alignment: .trailing)
        }
        .padding(.horizontal, 14).padding(.vertical, 8)
        .background(LHParchment(radius: 14))
    }

    private func boardView(_ size: CGSize) -> some View {
        // The sheet is still almost all the time: it's an Equatable layer drawn only when a piece
        // lands or the board changes. Only a stamp, a flash or a wrong piece sliding home moves,
        // on a 30 Hz layer that runs while one of them is playing and then stops.
        let until = m.phase == .playing ? liveUntil : .distantPast
        return ZStack {
            ZStack {
                APSheet(board: m.board, boardID: m.boardID, placed: m.placed, wrongLand: m.wrongLand,
                        holeAlpha: m.holeAlpha, size: size).equatable()
                TimelineView(APFrames(until: until)) { tl in
                    Canvas { ctx, sz in drawLive(&ctx, LH.Camera(m.board.region, sz), tl.date) }
                }
                .id(until)
            }
                // Tap-to-place: with a piece picked in the tray, a tap on the map puts it there.
                .contentShape(Rectangle())
                .gesture(SpatialTapGesture().onEnded { v in placePicked(at: v.location) })
                .accessibilityIdentifier("agrippa.map")
                .clipShape(RoundedRectangle(cornerRadius: 10))
                .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color(hex: 0x6b4a1f), lineWidth: 4))
                // The shadow hangs off a still backing card, never off the moving layer.
                .background(RoundedRectangle(cornerRadius: 10).fill(Color(hex: 0xb9d3cf))
                    .shadow(color: .black.opacity(0.45), radius: 10, y: 6))
            if m.sealed {
                ZStack {
                    Circle().fill(RadialGradient(colors: [Color(hex: 0xd8473a), Color(hex: 0x8e1f17)], center: .center, startRadius: 2, endRadius: 46))
                        .frame(width: 92, height: 92)
                    Circle().stroke(Color(hex: 0x6e140e), lineWidth: 3).frame(width: 70, height: 70)
                    Text("SPQR").font(luSerif(18, .black)).foregroundStyle(Color(hex: 0xffd9c9))
                }
                .rotationEffect(.degrees(-12))
                .position(x: size.width - 64, y: size.height - 64)
                .transition(.scale(scale: 2.4).combined(with: .opacity))
            }
        }
    }

    /// When the last thing moving on the sheet (a flash, a stamp, a sliding piece) is done.
    private var liveUntil: Date {
        var t = Date.distantPast
        if let f = m.flash { t = max(t, f.at.addingTimeInterval(f.wrong ? 1.6 : 0.6)) }
        if let fl = m.flyer { t = max(t, fl.start.addingTimeInterval(0.8)) }
        return t
    }

    /// The still sheet: sea, grid, lands, holes and placed pieces, the names written on them, the rose.
    fileprivate static func drawSheet(_ ctx: inout GraphicsContext, _ cam: LH.Camera, board b: APBoard, placed: Set<String>,
                                      wrongLand: String?, holeA: Double) {
        let full = CGRect(origin: .zero, size: cam.size)
        // Sea: a sepia-blue wash on parchment.
        ctx.fill(Path(full), with: .linearGradient(Gradient(colors: [Color(hex: 0xb9d3cf), Color(hex: 0x9fc1c0)]),
                                                   startPoint: .zero, endPoint: CGPoint(x: cam.size.width, y: cam.size.height)))
        var c = ctx
        cam.apply(&c)
        let line = 0.8 / cam.scale
        let landHex: UInt = 0xe8d7ae
        let border = Color(hex: 0x7a5a36).opacity(0.6)
        LH.drawGrid(c, step: b.continentBoard ? 30 : 10, alpha: 0.18, line: line, color: Color(hex: 0x3b5a66))
        let unplaced = b.pieces.filter { !placed.contains($0.id) }.flatMap(\.parts)
        switch b.mode {
        case .blank:
            // Coastlines only: stroke every land first, then fill them all over it — the shared
            // borders are covered by the neighbours' fills; only the coast's outer edge stays.
            let land = b.backdrop + unplaced
            apStroke(c, land, Color(hex: 0x6b4a26), StrokeStyle(lineWidth: line * 2.6, lineJoin: .round))
            apFill(c, land, .color(Color(hex: landHex)))
            // …and a land-coloured hairline over every edge, so no seam between neighbours shows.
            apStroke(c, land, Color(hex: landHex), StrokeStyle(lineWidth: line * 1.3, lineJoin: .round))
        case .names:
            apFill(c, b.backdrop + unplaced, .color(Color(hex: landHex)))
            apStroke(c, b.backdrop + unplaced, border, StrokeStyle(lineWidth: line, lineJoin: .round))
        case .holes:
            apFill(c, b.backdrop, .color(Color(hex: landHex)))
            apStroke(c, b.backdrop, border, StrokeStyle(lineWidth: line, lineJoin: .round))
        }
        if b.continentBoard {
            c.fill(LH.antarctica, with: .color(Color(hex: 0xeef4f2)))
        }
        // NAMES: the land a wrong tag landed on blushes.
        if let w = wrongLand, let land = GeoAtlas.countries.first(where: { $0.name == w }) {
            c.fill(land.path, with: .color(Color(hex: Lu.coral).opacity(0.55)))
        }
        // Holes and placed pieces.
        for p in b.pieces {
            if placed.contains(p.id) {
                apFill(c, p.parts, .color(Color(hex: apPieceHex(p, b))))
                apStroke(c, p.parts, Color(hex: 0x4a2f12), StrokeStyle(lineWidth: line * 1.3, lineJoin: .round))
            } else if b.mode == .holes {
                // Unplaced: plain parchment; at low d a dark cut-out with a dashed edge.
                apFill(c, p.parts, .color(Color(hex: landHex)))
                apFill(c, p.parts, .color(Color(hex: 0x5b4127).opacity(0.55 * holeA)))
                apStroke(c, p.parts, Color(hex: 0x3b2410).opacity(holeA), StrokeStyle(lineWidth: line * 1.8, dash: [4 / cam.scale, 3 / cam.scale]))
            }
        }
        // NAMES: the placed names, written on their lands (view space, so they stay readable).
        if b.mode == .names {
            for p in b.pieces where placed.contains(p.id) { apLabel(ctx, cam, p, at: p.home, hex: 0x9c7b33) }
        }
        // Compass rose in the corner (decoration).
        let rc = CGPoint(x: 34, y: cam.size.height - 34)
        for k in 0..<4 {
            let a = Double(k) * .pi / 2
            var p = Path()
            p.move(to: CGPoint(x: rc.x + CGFloat(sin(a)) * 24, y: rc.y - CGFloat(cos(a)) * 24))
            p.addLine(to: CGPoint(x: rc.x + CGFloat(sin(a + .pi / 2)) * 5, y: rc.y - CGFloat(cos(a + .pi / 2)) * 5))
            p.addLine(to: CGPoint(x: rc.x + CGFloat(sin(a - .pi / 2)) * 5, y: rc.y - CGFloat(cos(a - .pi / 2)) * 5))
            p.closeSubpath()
            ctx.fill(p, with: .color(Color(hex: k == 0 ? 0xa8321f : 0x5b4127).opacity(0.75)))
        }
        ctx.draw(ctx.resolve(Text("N").font(luFont(11, .black)).foregroundColor(Color(hex: 0xa8321f))), at: CGPoint(x: rc.x, y: rc.y - 32))
    }

    /// What moves over the still sheet: a piece's flash, the stamp's ink ring, a wrong piece (or tag) sliding home.
    private func drawLive(_ ctx: inout GraphicsContext, _ cam: LH.Camera, _ now: Date) {
        var c = ctx
        cam.apply(&c)
        let line = 0.8 / cam.scale
        let b = m.board
        let pulse = 0.5 + 0.5 * sin(now.timeIntervalSinceReferenceDate * 6)
        if let f = m.flash, let p = b.pieces.first(where: { $0.id == f.id }) {
            let age = now.timeIntervalSince(f.at)
            if age < (f.wrong ? 1.6 : 0.6) {
                let a = f.wrong ? (0.4 + 0.5 * pulse) : (1 - age / 0.6)
                apFill(c, p.parts, .color(Color(hex: f.wrong ? Lu.mint : 0xffffff).opacity(a * 0.75)))
                apStroke(c, p.parts, Color(hex: f.wrong ? 0x2e7d32 : 0xfff3c4).opacity(a), StrokeStyle(lineWidth: line * 3))
                // Its name stays written over the flash, as on the sheet.
                if b.mode == .names && m.placed.contains(p.id) { Self.apLabel(ctx, cam, p, at: p.home, hex: 0x9c7b33) }
            }
        }
        // A piece stamped home: an ink ring slams out from it, with a ring of short ink strokes.
        if let f = m.flash, !f.wrong, let p = b.pieces.first(where: { $0.id == f.id }) {
            let k = now.timeIntervalSince(f.at) / 0.5
            if k >= 0 && k < 1 {
                let v = cam.view(p.home)
                let ink = Color(hex: 0x8e1f17)
                let r = CGFloat(16 + 38 * (1 - pow(1 - k, 3)))
                ctx.stroke(Path(ellipseIn: CGRect(x: v.x - r, y: v.y - r, width: r * 2, height: r * 2)),
                           with: .color(ink.opacity(0.85 * (1 - k))), lineWidth: CGFloat(5 * (1 - k) + 1))
                var ticks = Path()
                for j in 0..<10 {
                    let a = Double(j) / 10 * 2 * .pi
                    let u = CGPoint(x: cos(a), y: sin(a))
                    ticks.move(to: CGPoint(x: v.x + u.x * r * 1.12, y: v.y + u.y * r * 1.12))
                    ticks.addLine(to: CGPoint(x: v.x + u.x * r * 1.32, y: v.y + u.y * r * 1.32))
                }
                ctx.stroke(ticks, with: .color(Color(hex: 0xb8862e).opacity(1 - k)), style: StrokeStyle(lineWidth: 3, lineCap: .round))
            }
        }
        // A wrong piece (or tag) sliding to its home.
        if let fl = m.flyer, let p = b.pieces.first(where: { $0.id == fl.piece }) {
            let t = LH.smooth(now.timeIntervalSince(fl.start) / 0.8)
            let dx = (fl.from.x - p.home.x) * (1 - t), dy = (fl.from.y - p.home.y) * (1 - t)
            if b.mode == .names {
                Self.apLabel(ctx, cam, p, at: CGPoint(x: p.home.x + dx, y: p.home.y + dy), hex: Lu.coral)
            } else {
                var mc = c
                mc.translateBy(x: dx, y: dy)
                apFill(mc, p.parts, .color(Color(hex: apPieceHex(p, b))))
                apStroke(mc, p.parts, Color(hex: Lu.coral), StrokeStyle(lineWidth: line * 2.5))
            }
        }
    }

    /// A name written on its land (NAMES boards), in view space.
    fileprivate static func apLabel(_ ctx: GraphicsContext, _ cam: LH.Camera, _ p: APPiece, at mp: CGPoint, hex: UInt) {
        let v = cam.view(mp)
        let t = ctx.resolve(Text("\(p.badge) \(p.name)").font(luFont(13, .heavy)).foregroundColor(Color(hex: lhInk)))
        let s = t.measure(in: CGSize(width: 300, height: 40))
        let r = CGRect(x: v.x - s.width / 2 - 6, y: v.y - s.height / 2 - 3, width: s.width + 12, height: s.height + 6)
        ctx.fill(Path(roundedRect: r, cornerRadius: r.height / 2), with: .color(Color(hex: 0xfbf0d6).opacity(0.95)))
        ctx.stroke(Path(roundedRect: r, cornerRadius: r.height / 2), with: .color(Color(hex: hex)), lineWidth: 1.5)
        ctx.draw(t, at: v)
    }

    // MARK: Tray
    private func tray(big: Bool) -> some View {
        ZStack {
            RoundedRectangle(cornerRadius: 14)
                .fill(LinearGradient(colors: [Color(hex: 0x5a3a1c), Color(hex: 0x3f2712)], startPoint: .top, endPoint: .bottom))
                .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(hex: 0x2a190b), lineWidth: 2))
                .shadow(color: .black.opacity(0.4), radius: 6, y: 3)
            if m.board.mode == .names {
                LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 6), count: 3), spacing: 8) {
                    ForEach(m.board.pieces) { p in tagSlot(p) }
                }
                .padding(.horizontal, 8)
                .id(m.boardID)
            } else {
                HStack(spacing: 6) {
                    ForEach(m.board.pieces) { p in slot(p, big: big) }
                }
                .padding(.horizontal, 8)
                .id(m.boardID)
            }
        }
        .onChange(of: m.boardID) { _ in picked = nil }
    }

    /// Tap-to-place: put the picked piece where the map was tapped (board-local point).
    private func placePicked(at local: CGPoint) {
        guard let id = picked, m.phase == .playing else { return }
        picked = nil
        let camNow = cam
        m.drop(id, at: camNow.map(local), tol: m.tolPt / camNow.scale)
    }

    /// A tap on a tray piece picks it up (again: puts it back).
    private func pick(_ p: APPiece) {
        guard m.phase == .playing, !gone(p) else { return }
        Sfx.play(.tick); Haptics.light()
        if picked == p.id { picked = nil; m.note = nil; return }
        picked = p.id
        m.note = m.board.mode == .names ? "Now tap the land called \(p.name)" : "Now tap where \(p.name) goes"
    }

    private func gone(_ p: APPiece) -> Bool { m.placed.contains(p.id) || dragging == p.id || m.flyer?.piece == p.id }

    private func dragGesture(_ p: APPiece) -> some Gesture {
        DragGesture(minimumDistance: 2, coordinateSpace: .named("ap"))
            .onChanged { g in
                guard !gone(p) || dragging == p.id, m.phase == .playing else { return }
                if dragging == nil { dragging = p.id; picked = nil; Sfx.play(.tick); Haptics.light() }
                dragAt = g.location
            }
            .onEnded { g in
                guard dragging == p.id else { return }
                dragging = nil
                let point = CGPoint(x: g.location.x - boardFrame.minX, y: g.location.y - lift - boardFrame.minY)
                let camNow = cam
                m.drop(p.id, at: camNow.map(point), tol: m.tolPt / camNow.scale)
            }
    }

    private func slot(_ p: APPiece, big: Bool) -> some View {
        VStack(spacing: 2) {
            APPieceShape(piece: p, hex: apPieceHex(p, m.board))
                .frame(height: big ? 92 : 78)
            Text("\(p.badge) \(p.name)").font(luFont(big ? 13 : 12, .heavy)).foregroundStyle(Color(hex: 0xf6ecd4))
                .lineLimit(2).minimumScaleFactor(0.7).multilineTextAlignment(.center)
                .frame(height: 30)
        }
        .frame(maxWidth: big ? 112 : 80)
        .padding(.vertical, 4)
        .background(RoundedRectangle(cornerRadius: 10).fill(Color.black.opacity(picked == p.id ? 0.35 : 0.18)))
        .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color(hex: Lu.gold), lineWidth: picked == p.id ? 3 : 0))
        .opacity(gone(p) ? 0.15 : 1)
        .contentShape(Rectangle())
        .gesture(dragGesture(p))
        .onTapGesture { pick(p) }
        .allowsHitTesting(!m.placed.contains(p.id) && m.flyer == nil)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(p.name), map piece")
        .accessibilityValue(picked == p.id ? "Picked up — tap its place on the map" : "")
        .accessibilityAddTraits(.isButton)
    }

    private func tagSlot(_ p: APPiece) -> some View {
        APTag(piece: p, lifted: picked == p.id)
            .overlay(Capsule().stroke(Color(hex: Lu.gold), lineWidth: picked == p.id ? 3 : 0))
            .opacity(gone(p) ? 0.15 : 1)
            .contentShape(Rectangle())
            .gesture(dragGesture(p))
            .onTapGesture { pick(p) }
            .allowsHitTesting(!m.placed.contains(p.id) && m.flyer == nil)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel("Name tag: \(p.name)")
            .accessibilityValue(picked == p.id ? "Picked up — tap its land on the map" : "")
            .accessibilityAddTraits(.isButton)
    }

    /// Under the finger: a piece at true map scale (so it matches its place), or a name tag on a
    /// pin — lifted above the finger, so the finger never hides where it will land.
    @ViewBuilder private func draggedPiece(_ size: CGSize) -> some View {
        if let id = dragging, let p = m.board.pieces.first(where: { $0.id == id }) {
            if m.board.mode == .names {
                ZStack {
                    Rectangle().fill(Color(hex: 0x3b2410)).frame(width: 2, height: 26)
                        .position(x: dragAt.x, y: dragAt.y - lift - 13)
                    Circle().fill(Color(hex: 0xc0392b)).frame(width: 10, height: 10)
                        .overlay(Circle().stroke(.white, lineWidth: 1.5))
                        .position(x: dragAt.x, y: dragAt.y - lift)
                    APTag(piece: p, lifted: true).fixedSize()
                        .position(x: dragAt.x, y: dragAt.y - lift - 40)
                }
                .allowsHitTesting(false)
            } else {
                let k = cam.scale
                let w = max(p.box.width * k, 10), h = max(p.box.height * k, 10)
                ZStack {
                    if max(w, h) < 40 { Circle().stroke(Color(hex: Lu.gold), lineWidth: 3).frame(width: 46, height: 46) }
                    APPieceShape(piece: p, hex: apPieceHex(p, m.board), scale: k)
                        .frame(width: w + 8, height: h + 8)
                }
                .position(x: dragAt.x, y: dragAt.y - lift)
                .allowsHitTesting(false)
            }
        }
    }
}

/// The still map sheet (Equatable: redrawn only when a piece lands or the board changes).
private struct APSheet: View, Equatable {
    let board: APBoard
    let boardID: Int
    let placed: Set<String>
    let wrongLand: String?
    let holeAlpha: Double
    let size: CGSize
    static func == (a: Self, b: Self) -> Bool {
        a.boardID == b.boardID && a.placed == b.placed && a.wrongLand == b.wrongLand && a.holeAlpha == b.holeAlpha && a.size == b.size
            && a.board.mode == b.board.mode && a.board.region == b.board.region
    }
    var body: some View {
        Canvas { ctx, sz in
            AgrippaMapView.drawSheet(&ctx, LH.Camera(board.region, sz), board: board, placed: placed, wrongLand: wrongLand, holeA: holeAlpha)
        }
    }
}

/// 30 frames a second until `until`, then one last frame and stop: a layer that animates only
/// while something on it is moving.
private struct APFrames: TimelineSchedule {
    let until: Date
    func entries(from start: Date, mode: TimelineScheduleMode) -> AnyIterator<Date> {
        var next = start
        var done = false
        return AnyIterator {
            guard !done else { return nil }
            let d = next
            if d >= until { done = true }
            next = d.addingTimeInterval(1.0 / 30)
            return d
        }
    }
}

/// The mapmaker's desk: dark walnut with grain, an inkwell and a quill.
private struct APDesk: View {
    var body: some View {
        GeometryReader { g in
            ZStack {
                LinearGradient(colors: [Color(hex: 0x6b4423), Color(hex: 0x4a2c15)], startPoint: .top, endPoint: .bottom)
                Canvas { ctx, size in
                    for i in 0..<34 {
                        let y = CGFloat(i) / 34 * size.height
                        var p = Path()
                        p.move(to: CGPoint(x: 0, y: y))
                        var x: CGFloat = 0
                        while x < size.width {
                            x += 40
                            p.addLine(to: CGPoint(x: x, y: y + CGFloat(sin(Double(x) / 60 + Double(i))) * 3))
                        }
                        ctx.stroke(p, with: .color(.black.opacity(i % 3 == 0 ? 0.16 : 0.08)), lineWidth: i % 3 == 0 ? 2 : 1)
                    }
                }
                // Lamp-light pooling on the desk.
                RadialGradient(colors: [Color(hex: 0xffd27a).opacity(0.22), .clear], center: .init(x: 0.5, y: 0.45),
                               startRadius: 10, endRadius: g.size.height * 0.6)
            }
        }
    }
}
