import SwiftUI

// MARK: - Card pictures and the card itself
//
// A card's picture is an ART SPEC from cards.json:
//   e:🦉   an emoji (flags are emoji too)          n:XII  big lettering (numerals, symbols)
//   m:f    a music marking / letters (lower-case italic)
//   s:name an SF Symbol shape                       i:Img  an asset image (the coin art)
//   t:id   a wing's own drawing (Villa/Wing*.swift: the old villa furniture, drawn in code)
//   w:id   a Wonder silhouette (WonderShape below)
// Drawn for answer choices (so every choice can be a picture):
//   g:c:<continent> g:o:<ocean> g:eq g:np g:sp g:x:<country>  a little world map with one part lit
//   b:R-2 b:R+2 b:L-2 b:0   a balance scale: which pan, and what's done to it
//   k:h|m|s  a clock with one hand lit     y:<year>  a BC/AD time line     p:s|l|=  pan-pipes
//
// The card: a metal frame (SILVER while grey, GOLD once gilded, a dull bronze patina when tarnished)
// with an enamel rim in its RARITY's colour (common plain, uncommon blue, rare ruby, legendary
// violet), a page-coloured picture window, a name plate and tier gems. Every gilded card has a foil
// glint; rare and legendary gilded cards are holographic.

struct CardArt: View {
    let spec: String
    var tint: Color = .white
    var onLight = false             // drawn on a parchment tile (an answer choice), not a card window
    var body: some View {
        GeometryReader { g in
            let s = min(g.size.width, g.size.height)
            let kind = spec.prefix(2), v = String(spec.dropFirst(2))
            Group {
                switch kind {
                case "e:":
                    Text(v).font(.system(size: s * (v.count > 1 ? 0.42 : 0.66))).minimumScaleFactor(0.3).lineLimit(1)
                        .shadow(color: .black.opacity(0.25), radius: s * 0.02, y: s * 0.02)
                case "n:":
                    Text(v).font(luCinzel(s * (v.count <= 2 ? 0.58 : (v.count <= 4 ? 0.36 : 0.26)), bold: true))
                        .foregroundStyle(LinearGradient(colors: [.white, tint], startPoint: .top, endPoint: .bottom))
                        .minimumScaleFactor(0.3).lineLimit(1)
                        .shadow(color: .black.opacity(0.35), radius: 0, x: 0, y: max(1, s * 0.02))
                        .padding(.horizontal, s * 0.06)
                case "m:":      // a music marking / letters: lower-case bold italic serif (Cinzel has no lower case)
                    Text(v).font(.system(size: s * (v.count <= 1 ? 0.62 : 0.5), weight: .black, design: .serif).italic())
                        .foregroundStyle(LinearGradient(colors: [.white, tint], startPoint: .top, endPoint: .bottom))
                        .shadow(color: .black.opacity(0.35), radius: 0, x: 0, y: max(1, s * 0.02))
                case "s:":
                    if let n = ShapeArt.sides[v] {
                        ShapeArt(sides: n).frame(width: s * 0.66, height: s * 0.66)
                    } else {
                        Image(systemName: v).resizable().scaledToFit()
                            .foregroundStyle(LinearGradient(colors: [.white, tint], startPoint: .top, endPoint: .bottom))
                            .frame(width: s * 0.58, height: s * 0.58)
                            .shadow(color: .black.opacity(0.3), radius: 0, y: max(1, s * 0.02))
                    }
                case "i:":
                    Image(v).resizable().scaledToFit().frame(width: s * 0.7, height: s * 0.7)
                        .shadow(color: .black.opacity(0.3), radius: s * 0.03, y: s * 0.02)
                case "t:":
                    wingThumb(id: v).frame(width: s * 0.94, height: s * 0.94)
                case "w:":
                    WonderArt(kind: v).frame(width: s * 0.84, height: s * 0.84)
                case "g:":
                    MiniWorld(spec: v).frame(width: g.size.width * 0.96, height: g.size.height * 0.9)
                case "b:":
                    BalanceArt(spec: v, onLight: onLight).frame(width: s * 0.96, height: s * 0.9)
                case "k:":
                    ClockArt(hand: v).frame(width: s * 0.86, height: s * 0.86)
                case "y:":
                    TimelineArt(year: Int(v) ?? 0, onLight: onLight).frame(width: g.size.width * 0.96, height: s * 0.8)
                case "p:":
                    PipesArt(which: v, onLight: onLight).frame(width: s * 0.86, height: s * 0.86)
                default:
                    Text(v)
                }
            }
            .frame(width: g.size.width, height: g.size.height)
        }
    }

    /// Specs the art can draw (the self-check validates every card and choice against this).
    static func drawable(_ s: String) -> Bool? {
        let v = String(s.dropFirst(2))
        switch s.prefix(2) {
        case "g:": return MiniWorld.valid(v)
        case "b:": return ["R-2", "R+2", "L-2", "L+2", "0"].contains(v)
        case "k:": return ["h", "m", "s"].contains(v)
        case "y:": return Int(v).map { $0 != 0 } ?? false
        case "p:": return ["s", "l", "="].contains(v)
        default: return nil
        }
    }
}

// MARK: - Drawn choice pictures

/// A flat shape with its corners dotted (a card for a shape counts its sides).
struct ShapeArt: View {
    static let sides: [String: Int] = ["circle.fill": 0, "triangle.fill": 3, "square.fill": 4, "pentagon.fill": 5,
                                       "hexagon.fill": 6, "octagon.fill": 8]
    let sides: Int
    var body: some View {
        GeometryReader { g in
            let r = min(g.size.width, g.size.height) / 2
            let c = CGPoint(x: g.size.width / 2, y: g.size.height / 2)
            let pts: [CGPoint] = sides == 0 ? [] : (0..<sides).map { i in
                let a = -Double.pi / 2 + Double(i) * 2 * .pi / Double(sides) + (sides == 4 ? .pi / 4 : 0)
                let rr = sides == 4 ? r * 1.0 : r
                return CGPoint(x: c.x + CGFloat(cos(a)) * rr, y: c.y + CGFloat(sin(a)) * rr * (sides == 3 ? 1.0 : 1.0) + (sides == 3 ? r * 0.12 : 0))
            }
            let shape: Path = sides == 0 ? Path(ellipseIn: CGRect(x: c.x - r, y: c.y - r, width: 2 * r, height: 2 * r))
                : Path { p in p.addLines(pts); p.closeSubpath() }
            ZStack {
                shape.fill(LinearGradient(colors: [Color(hex: 0xfff6d8), Color(hex: 0xf1c24c), Color(hex: 0xc98a2c)],
                                          startPoint: .top, endPoint: .bottom))
                shape.stroke(Color(hex: 0x7a4a10), style: StrokeStyle(lineWidth: max(1.5, r * 0.07), lineJoin: .round))
                ForEach(Array(pts.enumerated()), id: \.offset) { _, p in
                    Circle().fill(Color(hex: 0xc0392b)).frame(width: r * 0.2, height: r * 0.2)
                        .overlay(Circle().stroke(Color.white, lineWidth: max(1, r * 0.04)))
                        .position(p)
                }
            }
            .shadow(color: .black.opacity(0.3), radius: 0, y: max(1, r * 0.04))
        }
    }
}

/// The world map, small, with one continent, ocean, country, line or pole lit up.
/// Map space is world-countries.json's (x 0…1000, y ≈ 49…692, Mercator-like; the equator at y ≈ 500).
struct MiniWorld: View {
    let spec: String

    private struct Land { let name: String; let continent: String; let path: Path }
    private static let lands: [Land] = {
        struct File: Decodable { let countries: [C]; struct C: Decodable { let name: String; let continent: String; let path: String } }
        guard let url = Bundle.main.url(forResource: "world-countries", withExtension: "json"),
              let data = try? Data(contentsOf: url),
              let f = try? JSONDecoder().decode(File.self, from: data) else { return [] }
        return f.countries.map { Land(name: $0.name, continent: $0.continent, path: parseSVGPath($0.path)) }
    }()
    /// Oceans as ellipses (centre x, y, width, height) in map space, checked against the outlines.
    static let oceans: [String: [CGRect]] = [
        "Pacific": [CGRect(x: 10, y: 340, width: 170, height: 260), CGRect(x: 945, y: 360, width: 60, height: 230)],
        "Atlantic": [CGRect(x: 350, y: 295, width: 110, height: 190), CGRect(x: 405, y: 535, width: 100, height: 110)],
        "Indian": [CGRect(x: 650, y: 510, width: 150, height: 110)],
        "Arctic": [CGRect(x: 380, y: 40, width: 600, height: 80)],
    ]
    static let continents = ["Africa", "Asia", "Europe", "North America", "South America", "Oceania", "Antarctica"]
    static func valid(_ v: String) -> Bool {
        if ["eq", "np", "sp"].contains(v) { return true }
        if v.hasPrefix("c:") { return continents.contains(String(v.dropFirst(2))) }
        if v.hasPrefix("o:") { return oceans[String(v.dropFirst(2))] != nil }
        if v.hasPrefix("x:") { let n = String(v.dropFirst(2)); return lands.contains { $0.name == n } }
        return false
    }

    var body: some View {
        Canvas { ctx, size in
            let box = CGRect(x: -6, y: 40, width: 1012, height: 700)        // the map plus Antarctica's strip
            let k = min(size.width / box.width, size.height / box.height)
            let ox = (size.width - box.width * k) / 2, oy = (size.height - box.height * k) / 2
            let frame = CGRect(x: ox, y: oy, width: box.width * k, height: box.height * k)
            ctx.fill(Path(roundedRect: frame, cornerRadius: 6 * k * 10), with: .color(Color(hex: 0x2f6f9e)))
            ctx.clip(to: Path(roundedRect: frame, cornerRadius: 6 * k * 10))
            var m = ctx
            m.translateBy(x: ox - box.minX * k, y: oy - box.minY * k)
            m.scaleBy(x: k, y: k)
            let lit = Color(hex: 0xf3b43a), land = Color(hex: 0xe8dcbc), edge = Color(hex: 0x7a5a2a)
            let sub = String(spec.dropFirst(2))
            for l in Self.lands {
                let on = (spec.hasPrefix("c:") && l.continent == sub) || (spec.hasPrefix("x:") && l.name == sub)
                m.fill(l.path, with: .color(on ? lit : land))
                if on { m.stroke(l.path, with: .color(edge), lineWidth: 1.5 / k * 0.5) }
                if on && spec.hasPrefix("x:") {
                    // one small country: ring it so it can be seen at a glance
                    let b = l.path.boundingRect
                    let d = max(b.width, b.height) + 70
                    m.stroke(Path(ellipseIn: CGRect(x: b.midX - d / 2, y: b.midY - d / 2, width: d, height: d)),
                             with: .color(Color(hex: 0xd8323a)), lineWidth: max(2.5, 3 / k) * 2)
                }
            }
            // Antarctica: a white strip along the bottom
            var ant = Path()
            ant.move(to: CGPoint(x: -6, y: 740))
            for i in 0...20 { ant.addLine(to: CGPoint(x: -6 + Double(i) * 50.6, y: 712 + 6 * sin(Double(i) * 1.7))) }
            ant.addLine(to: CGPoint(x: 1006, y: 740)); ant.closeSubpath()
            m.fill(ant, with: .color(spec == "c:Antarctica" ? lit : Color(hex: 0xf4f7fb)))
            let line = max(2.5, 3 / k)
            if spec.hasPrefix("o:"), let es = Self.oceans[sub] {
                for e in es {
                    m.fill(Path(ellipseIn: e), with: .color(lit.opacity(0.85)))
                    m.stroke(Path(ellipseIn: e), with: .color(Color(hex: 0xfff2b8)), style: StrokeStyle(lineWidth: line * 1.6, dash: [line * 3, line * 2]))
                }
            }
            if spec == "eq" {
                var p = Path(); p.move(to: CGPoint(x: -6, y: 500)); p.addLine(to: CGPoint(x: 1006, y: 500))
                m.stroke(p, with: .color(Color(hex: 0xd8323a)), lineWidth: line * 2.2)
            }
            if spec == "np" || spec == "sp" {
                let y: CGFloat = spec == "np" ? 95 : 700
                let pin = Path(ellipseIn: CGRect(x: 500 - 60, y: y - 60, width: 120, height: 120))
                m.fill(pin, with: .color(Color(hex: 0xd8323a)))
                m.stroke(pin, with: .color(.white), lineWidth: line * 1.6)
            }
        }
        .shadow(color: .black.opacity(0.25), radius: 1.5, y: 1)
    }
}

/// A balance scale. "R-2": two weights lifted off the right pan; "R+2": two added; "0": left alone.
struct BalanceArt: View {
    let spec: String
    var onLight = false
    var body: some View {
        Canvas { ctx, size in
            let w = size.width, h = size.height
            let wood = Color(hex: 0x8a5a2a), brass = Color(hex: 0xd9a944), ink = onLight ? Color(hex: 0x3a2412) : Color.white
            // post and beam
            ctx.fill(Path(CGRect(x: w * 0.485, y: h * 0.22, width: w * 0.03, height: h * 0.62)), with: .color(wood))
            ctx.fill(Path(CGRect(x: w * 0.36, y: h * 0.84, width: w * 0.28, height: h * 0.06)), with: .color(wood))
            ctx.fill(Path(roundedRect: CGRect(x: w * 0.08, y: h * 0.2, width: w * 0.84, height: h * 0.04), cornerRadius: 2), with: .color(brass))
            let side = spec.first, n = Int(spec.dropFirst()) ?? 0
            for (i, cx) in [w * 0.22, w * 0.78].enumerated() {
                // strings and pan
                var s = Path(); s.move(to: CGPoint(x: cx, y: h * 0.24)); s.addLine(to: CGPoint(x: cx - w * 0.12, y: h * 0.62))
                s.move(to: CGPoint(x: cx, y: h * 0.24)); s.addLine(to: CGPoint(x: cx + w * 0.12, y: h * 0.62))
                ctx.stroke(s, with: .color(wood.opacity(0.8)), lineWidth: 1.2)
                var pan = Path()
                pan.move(to: CGPoint(x: cx - w * 0.15, y: h * 0.62))
                pan.addQuadCurve(to: CGPoint(x: cx + w * 0.15, y: h * 0.62), control: CGPoint(x: cx, y: h * 0.74))
                pan.closeSubpath()
                ctx.fill(pan, with: .color(brass))
                // three weights on each pan
                let mine = (side == "L" && i == 0) || (side == "R" && i == 1)
                let bw = w * 0.07, by = h * 0.62 - bw
                for j in 0..<3 {
                    let x = cx - bw * 1.6 + CGFloat(j) * bw * 1.1
                    let gone = mine && n < 0 && j >= 3 + n
                    let r = CGRect(x: x, y: by, width: bw, height: bw)
                    if gone {
                        ctx.stroke(Path(roundedRect: r, cornerRadius: 2), with: .color(Color(hex: 0xd8323a)), style: StrokeStyle(lineWidth: 1.2, dash: [2, 2]))
                    } else {
                        ctx.fill(Path(roundedRect: r, cornerRadius: 2), with: .color(Color(hex: 0x5a5f68)))
                    }
                }
                if mine && n > 0 {
                    for j in 0..<n {
                        let r = CGRect(x: cx - bw * 1.6 + CGFloat(j) * bw * 1.1 + bw * 0.5, y: by - bw * 1.05, width: bw, height: bw)
                        ctx.fill(Path(roundedRect: r, cornerRadius: 2), with: .color(Color(hex: 0x3f9a4a)))
                    }
                }
                if mine && n != 0 {
                    let label = Text(n > 0 ? "+\(n)" : "−\(-n)").font(.system(size: h * 0.2, weight: .black, design: .rounded))
                        .foregroundColor(n > 0 ? Color(hex: 0x2f8a3a) : Color(hex: 0xd8323a))
                    ctx.draw(label, at: CGPoint(x: cx, y: h * 0.09))
                }
            }
            if n == 0 {
                ctx.draw(Text("=").font(.system(size: h * 0.22, weight: .black, design: .rounded)).foregroundColor(ink), at: CGPoint(x: w * 0.5, y: h * 0.09))
            }
        }
    }
}

/// A clock face with one hand lit: "h" the short hour hand, "m" the long minute hand, "s" the thin second hand.
struct ClockArt: View {
    let hand: String
    var body: some View {
        Canvas { ctx, size in
            let r = min(size.width, size.height) / 2, c = CGPoint(x: size.width / 2, y: size.height / 2)
            ctx.fill(Path(ellipseIn: CGRect(x: c.x - r, y: c.y - r, width: 2 * r, height: 2 * r)), with: .color(Color(hex: 0xfffaf0)))
            ctx.stroke(Path(ellipseIn: CGRect(x: c.x - r, y: c.y - r, width: 2 * r, height: 2 * r).insetBy(dx: r * 0.04, dy: r * 0.04)),
                       with: .color(Color(hex: 0x6b4a2a)), lineWidth: r * 0.08)
            for i in 0..<12 {
                let a = Double(i) / 12 * 2 * .pi
                var t = Path()
                t.move(to: CGPoint(x: c.x + CGFloat(sin(a)) * r * 0.74, y: c.y - CGFloat(cos(a)) * r * 0.74))
                t.addLine(to: CGPoint(x: c.x + CGFloat(sin(a)) * r * 0.84, y: c.y - CGFloat(cos(a)) * r * 0.84))
                ctx.stroke(t, with: .color(Color(hex: 0x6b4a2a)), lineWidth: i % 3 == 0 ? r * 0.07 : r * 0.035)
            }
            func draw(_ id: String, _ angle: Double, _ len: CGFloat, _ width: CGFloat) {
                let on = id == hand
                var p = Path(); p.move(to: c)
                p.addLine(to: CGPoint(x: c.x + CGFloat(sin(angle)) * r * len, y: c.y - CGFloat(cos(angle)) * r * len))
                ctx.stroke(p, with: .color(on ? Color(hex: 0xd8323a) : Color(hex: 0x9a9088)),
                           style: StrokeStyle(lineWidth: on ? width * 1.5 : width * 0.8, lineCap: .round))
            }
            draw("h", 10.0 / 12 * 2 * .pi, 0.45, r * 0.12)
            draw("m", 2.0 / 12 * 2 * .pi, 0.74, r * 0.07)
            draw("s", 7.0 / 12 * 2 * .pi, 0.8, r * 0.025)
            ctx.fill(Path(ellipseIn: CGRect(x: c.x - r * 0.07, y: c.y - r * 0.07, width: r * 0.14, height: r * 0.14)), with: .color(Color(hex: 0x3a2412)))
        }
    }
}

/// A time line with the years BC to the left of the dividing point and AD to the right, one year marked.
struct TimelineArt: View {
    let year: Int                   // negative = BC
    var onLight = false
    var body: some View {
        Canvas { ctx, size in
            let w = size.width, h = size.height, y = h * 0.5
            let ink = onLight ? Color(hex: 0x3a2412) : Color.white
            var line = Path(); line.move(to: CGPoint(x: w * 0.06, y: y)); line.addLine(to: CGPoint(x: w * 0.94, y: y))
            ctx.stroke(line, with: .color(ink), lineWidth: 2.5)
            // arrow heads: time runs left to right
            var head = Path()
            head.move(to: CGPoint(x: w * 0.94, y: y)); head.addLine(to: CGPoint(x: w * 0.89, y: y - h * 0.07))
            head.move(to: CGPoint(x: w * 0.94, y: y)); head.addLine(to: CGPoint(x: w * 0.89, y: y + h * 0.07))
            ctx.stroke(head, with: .color(ink), lineWidth: 2.5)
            var mid = Path(); mid.move(to: CGPoint(x: w * 0.5, y: y - h * 0.12)); mid.addLine(to: CGPoint(x: w * 0.5, y: y + h * 0.12))
            ctx.stroke(mid, with: .color(ink), lineWidth: 2)
            let f = Font.system(size: h * 0.16, weight: .heavy, design: .serif)
            ctx.draw(Text("BC").font(f).foregroundColor(ink.opacity(0.7)), at: CGPoint(x: w * 0.27, y: y + h * 0.22))
            ctx.draw(Text("AD").font(f).foregroundColor(ink.opacity(0.7)), at: CGPoint(x: w * 0.73, y: y + h * 0.22))
            let x = w * 0.5 + CGFloat(year.signum()) * w * 0.24
            ctx.fill(Path(ellipseIn: CGRect(x: x - h * 0.08, y: y - h * 0.08, width: h * 0.16, height: h * 0.16)), with: .color(Color(hex: 0xd8323a)))
            let label = year < 0 ? "\(-year) BC" : "AD \(year)"
            ctx.draw(Text(label).font(.system(size: h * 0.17, weight: .black, design: .serif)).foregroundColor(Color(hex: 0xd8323a)),
                     at: CGPoint(x: x, y: y - h * 0.24))
        }
    }
}

/// Pan-pipes: three pipes, the shortest ("s") or the longest ("l") lit, or three the same length ("=").
struct PipesArt: View {
    let which: String
    var onLight = false
    var body: some View {
        Canvas { ctx, size in
            let w = size.width, h = size.height
            let lens: [CGFloat] = which == "=" ? [0.62, 0.62, 0.62] : [0.86, 0.66, 0.46]
            for (i, len) in lens.enumerated() {
                let r = CGRect(x: w * (0.18 + CGFloat(i) * 0.23), y: h * 0.07, width: w * 0.18, height: h * len)
                let on = (which == "s" && i == 2) || (which == "l" && i == 0) || which == "="
                ctx.fill(Path(roundedRect: r, cornerRadius: w * 0.05),
                         with: .linearGradient(Gradient(colors: on ? [Color(hex: 0xfff0b0), Color(hex: 0xe6a83a)] : [Color(hex: 0xd8c9a8), Color(hex: 0xa8957a)]),
                                               startPoint: CGPoint(x: r.minX, y: 0), endPoint: CGPoint(x: r.maxX, y: 0)))
                ctx.stroke(Path(roundedRect: r, cornerRadius: w * 0.05), with: .color(on ? Color(hex: 0xd8323a) : Color(hex: 0x6b5a40)),
                           lineWidth: on ? 3 : 1.2)
                ctx.fill(Path(ellipseIn: CGRect(x: r.midX - w * 0.05, y: r.minY + w * 0.02, width: w * 0.1, height: w * 0.05)),
                         with: .color(Color(hex: 0x3a2412).opacity(0.7)))
            }
            // the binding band
            ctx.fill(Path(CGRect(x: w * 0.14, y: h * 0.3, width: w * 0.72, height: h * 0.06)), with: .color(Color(hex: 0x8a5a2a)))
        }
    }
}

/// The drawn thumbnail of a wing item by id (its prefix says which wing it belongs to).
@ViewBuilder
func wingThumb(id: String) -> some View {
    switch id.prefix(4) {
    case "lib_": LibraryThumb(id: id)
    case "cnt_": CountingThumb(id: id)
    case "ode_": OdeumThumb(id: id)
    case "har_": HarborThumb(id: id)
    case "wrk_": WorkshopThumb(id: id)
    case "coin", "tab_": TablinumThumb(id: id)
    case "kit_": KitchenThumb(id: id)
    case "pal_": PalaestraThumb(id: id)
    default: Color.clear
    }
}

// MARK: - Page colours

enum PageTint {
    static func colors(_ page: String) -> (Color, Color) {
        switch page {
        case "counting": return (Color(hex: 0x3f78a8), Color(hex: 0x1f3d63))
        case "harbor": return (Color(hex: 0x3aa0b8), Color(hex: 0x1a5470))
        case "library": return (Color(hex: 0xc0873e), Color(hex: 0x6e4218))
        case "palaestra": return (Color(hex: 0xc4693c), Color(hex: 0x6e2c16))
        case "workshop": return (Color(hex: 0xb8452c), Color(hex: 0x5a1a10))
        case "tablinum": return (Color(hex: 0x8a4a92), Color(hex: 0x3e1c48))
        case "kitchen": return (Color(hex: 0x6f9a48), Color(hex: 0x324d1e))
        case "odeum": return (Color(hex: 0xb83a62), Color(hex: 0x56152e))
        default: return (Color(hex: 0x3b2f78), Color(hex: 0x120c2e))
        }
    }
}

// MARK: - Rarity

enum CardRarity {
    /// The enamel rim inside the metal frame.
    static func enamel(_ t: CardTier) -> [Color] {
        switch t {
        case .c: return [Color(hex: 0xf3ead2), Color(hex: 0xcbbf9f)]
        case .u: return [Color(hex: 0x5fb4e6), Color(hex: 0x1f5f9a)]
        case .r: return [Color(hex: 0xf06a7a), Color(hex: 0x9a1830)]
        case .l: return [Color(hex: 0xb58aff), Color(hex: 0x4a2490)]
        }
    }
    /// Text colour for the tier's name on a dark ground.
    static func ink(_ t: CardTier) -> Color {
        switch t {
        case .c: return Color(hex: 0xf3ead2)
        case .u: return Color(hex: 0x8fd0f5)
        case .r: return Color(hex: 0xff9aa6)
        case .l: return Color(hex: 0xd6bcff)
        }
    }
}

/// The tier's gems: one pearl (common), two sapphires (uncommon), three rubies (rare), a laurel (legendary).
struct RarityGems: View {
    let tier: CardTier
    var size: CGFloat = 8
    var body: some View {
        HStack(spacing: size * 0.3) {
            if tier == .l {
                Image(systemName: "laurel.leading").font(.system(size: size * 1.6, weight: .bold))
                    .foregroundStyle(Color(hex: 0xfff2b8))
            } else {
                ForEach(0..<(tier == .c ? 1 : tier == .u ? 2 : 3), id: \.self) { _ in
                    Circle().fill(RadialGradient(colors: [.white, CardRarity.enamel(tier)[0], CardRarity.enamel(tier)[1]],
                                                 center: .init(x: 0.35, y: 0.3), startRadius: 0, endRadius: size * 0.7))
                        .frame(width: size, height: size)
                        .overlay(Circle().stroke(Color.black.opacity(0.4), lineWidth: 0.6))
                }
            }
        }
    }
}

// MARK: - The card

struct AlbumCardView: View {
    let card: AlbumCard
    let look: CardLook
    var width: CGFloat = 100
    var saving = false              // the saving goal: a gold ribbon
    var sold = false                // bought from the stall this round

    private var h: CGFloat { width * 1.4 }
    private var r: CGFloat { width * 0.09 }
    /// Small thumbnails (a goal chip, a fan of waiting cards) show only the picture.
    private var showsName: Bool { width >= 64 }
    /// Names are never set smaller than 12 pt.
    private var nameSize: CGFloat { max(12, width * 0.115) }
    private var oneWord: Bool { !card.name.contains(" ") }
    private var rim: CGFloat { max(2, width * 0.028) }

    var body: some View {
        ZStack {
            // the metal frame
            RoundedRectangle(cornerRadius: r).fill(frameFill)
            RoundedRectangle(cornerRadius: r).strokeBorder(Color.black.opacity(0.35), lineWidth: max(0.6, width * 0.008))
            // the rarity's enamel rim
            RoundedRectangle(cornerRadius: r * 0.75)
                .strokeBorder(LinearGradient(colors: rimColors, startPoint: .top, endPoint: .bottom), lineWidth: rim)
                .padding(width * 0.03)
            VStack(spacing: width * 0.03) {
                window
                if showsName { namePlate }
            }
            .padding(width * 0.03 + rim + width * 0.012)
            if look == .gold { Foil(radius: r, holo: card.tier == .r || card.tier == .l) }
            if look == .tarnished { Patina(radius: r) }
            if card.tier == .r || card.tier == .l { cornerGems }
        }
        .frame(width: width, height: h)
        .overlay(alignment: .top) {
            if look != .empty && showsName {
                RarityGems(tier: card.tier, size: max(5, width * 0.06))
                    .padding(.horizontal, width * 0.04).padding(.vertical, width * 0.012)
                    .background(Capsule().fill(Color.black.opacity(0.45)))
                    .offset(y: width * 0.035)
            }
        }
        .overlay(alignment: .top) {
            if saving {
                Text("SAVING").font(luCinzel(max(8, width * 0.085), bold: true)).tracking(0.6)
                    .foregroundStyle(Fr.frameDeep).padding(.horizontal, width * 0.07).padding(.vertical, width * 0.02)
                    .background(Capsule().fill(Fr.gold).overlay(Capsule().stroke(Color.white.opacity(0.7), lineWidth: 1)))
                    .offset(y: -width * 0.06)
            }
        }
        .overlay {
            if sold {
                ZStack {
                    RoundedRectangle(cornerRadius: r).fill(Color.black.opacity(0.45))
                    Text("SOLD").font(luCinzel(width * 0.17, bold: true)).tracking(1)
                        .foregroundStyle(Fr.parchment)
                        .padding(.horizontal, width * 0.08).padding(.vertical, width * 0.02)
                        .overlay(RoundedRectangle(cornerRadius: 4).stroke(Fr.parchment, lineWidth: 2))
                        .rotationEffect(.degrees(-14))
                }
            }
        }
        .shadow(color: card.tier == .l && look == .gold ? Color(hex: 0xb58aff).opacity(0.6) : .black.opacity(0.35),
                radius: width * 0.04, y: width * 0.03)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(card.name), \(card.tier.name) card, \(lookWord)")
    }

    private var rimColors: [Color] {
        let c = CardRarity.enamel(card.tier)
        return look == .grey ? c.map { $0.opacity(0.55) } : c
    }

    private var lookWord: String {
        switch look { case .empty: return "not yet yours"; case .grey: return "gray — answer to make it gold"
        case .gold: return "gold"; case .tarnished: return "needs a polish"; case .fresh: return "for sale" }
    }

    private var frameFill: LinearGradient {
        switch look {
        case .gold:
            return LinearGradient(colors: [Color(hex: 0xfff0b0), Color(hex: 0xe6b43c), Color(hex: 0xb07a1c), Color(hex: 0xf4d27a), Color(hex: 0x9a6814)],
                                  startPoint: .topLeading, endPoint: .bottomTrailing)
        case .tarnished:
            return LinearGradient(colors: [Color(hex: 0xc9b27a), Color(hex: 0x9a7d3e), Color(hex: 0x6e5a2e), Color(hex: 0xa89058)],
                                  startPoint: .topLeading, endPoint: .bottomTrailing)
        default:
            return LinearGradient(colors: [Color(hex: 0xf4f5f7), Color(hex: 0xb9bec6), Color(hex: 0x8a9099), Color(hex: 0xdfe2e7), Color(hex: 0x7b818a)],
                                  startPoint: .topLeading, endPoint: .bottomTrailing)
        }
    }

    /// A gem in each corner of a rare or legendary card.
    private var cornerGems: some View {
        let g = max(4, width * 0.055), inset = width * 0.03 + rim / 2 - g / 2 + width * 0.005
        return ZStack {
            ForEach(0..<4, id: \.self) { i in
                Circle().fill(RadialGradient(colors: [.white, CardRarity.enamel(card.tier)[0], CardRarity.enamel(card.tier)[1]],
                                             center: .init(x: 0.35, y: 0.3), startRadius: 0, endRadius: g * 0.7))
                    .frame(width: g, height: g)
                    .overlay(Circle().stroke(Color.black.opacity(0.4), lineWidth: 0.5))
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: [.topLeading, .topTrailing, .bottomLeading, .bottomTrailing][i])
            }
        }
        .padding(inset + r * 0.2)
        .opacity(look == .grey ? 0.6 : 1)
        .allowsHitTesting(false)
    }

    private var window: some View {
        let (a, b) = PageTint.colors(card.page)
        let medal = card.art.hasPrefix("e:") || card.art.hasPrefix("s:")
        return ZStack {
            RoundedRectangle(cornerRadius: r * 0.6)
                .fill(LinearGradient(colors: [a, b], startPoint: .top, endPoint: .bottom))
            // a faint pattern on the ground (the page's own fresco), so no window is a flat square
            WindowPattern(page: card.page).opacity(0.16)
            RadialGradient(colors: [Color.white.opacity(0.35), .clear], center: .init(x: 0.5, y: 0.4),
                           startRadius: 0, endRadius: width * 0.5)
            if medal && look != .grey { Medallion().padding(width * 0.07) }
            // grey: the picture waits as a shadow (a "who's that?") until its question is answered
            CardArt(spec: card.art, tint: Color(hex: 0xf7dc8a)).padding(width * (medal ? 0.11 : 0.05))
                .colorMultiply(look == .grey ? Color(hex: 0x1c2230) : .white)
                .opacity(look == .grey ? 0.8 : 1)
            if look == .grey {
                Hatch().stroke(Color.white.opacity(0.12), lineWidth: 1)
                    .clipShape(RoundedRectangle(cornerRadius: r * 0.6))
            }
        }
        .saturation(look == .grey ? 0.15 : 1)
        .clipShape(RoundedRectangle(cornerRadius: r * 0.6))
        .overlay(RoundedRectangle(cornerRadius: r * 0.6).strokeBorder(Color.black.opacity(0.4), lineWidth: max(0.6, width * 0.01)))
    }

    private var namePlate: some View {
        Text(card.name)
            .font(luCinzel(nameSize, bold: true))
            .foregroundStyle(look == .grey ? Color(hex: 0x3a3f47) : Fr.ink)
            // A one-word name ("Knucklebones") stays one word: one line, shrunk to fit, rather than
            // broken mid-word over two lines. Longer names wrap at their spaces as before.
            .lineLimit(oneWord ? 1 : 2).minimumScaleFactor(oneWord ? 0.5 : 12 / nameSize).multilineTextAlignment(.center)
            .padding(.horizontal, 2)
            .frame(maxWidth: .infinity).frame(height: max(width * 0.26, nameSize * 2.8))
            .background(RoundedRectangle(cornerRadius: r * 0.5)
                .fill(look == .grey ? Color(hex: 0xe9ebee) : Fr.parchment))
    }
}

/// A laurel-ringed disc behind an emoji or symbol picture, so a single glyph sits like a coin's device.
private struct Medallion: View {
    var body: some View {
        GeometryReader { g in
            let d = min(g.size.width, g.size.height)
            ZStack {
                Circle().fill(RadialGradient(colors: [Color.white.opacity(0.32), Color.white.opacity(0.08)], center: .center, startRadius: 0, endRadius: d / 2))
                Circle().strokeBorder(Color(hex: 0xfff0b0).opacity(0.55), lineWidth: max(1, d * 0.02))
                Circle().strokeBorder(Color(hex: 0xfff0b0).opacity(0.3), style: StrokeStyle(lineWidth: max(1, d * 0.012), dash: [d * 0.03, d * 0.03]))
                    .padding(d * 0.05)
                HStack(spacing: d * 0.36) {
                    Image(systemName: "laurel.leading"); Image(systemName: "laurel.trailing")
                }
                .font(.system(size: d * 0.42, weight: .bold))
                .foregroundStyle(Color(hex: 0xfff0b0).opacity(0.45))
                .offset(y: d * 0.08)
            }
            .frame(width: d, height: d)
            .frame(width: g.size.width, height: g.size.height)
        }
    }
}

/// The page's motif, repeated faintly across a picture window.
private struct WindowPattern: View {
    let page: String
    var body: some View {
        Canvas { ctx, size in
            let step = max(10, size.width / 6)
            var p = Path()
            for i in -1...Int(size.width / step) + 1 {
                for j in -1...Int(size.height / step) + 1 {
                    let c = CGPoint(x: CGFloat(i) * step + (j % 2 == 0 ? 0 : step / 2), y: CGFloat(j) * step * 0.8)
                    let s = step * 0.18
                    switch page {
                    case "harbor":
                        p.move(to: CGPoint(x: c.x - s * 1.5, y: c.y)); p.addQuadCurve(to: CGPoint(x: c.x + s * 1.5, y: c.y), control: CGPoint(x: c.x, y: c.y - s * 1.4))
                    case "odeum", "library":
                        p.addEllipse(in: CGRect(x: c.x - s / 2, y: c.y - s / 2, width: s, height: s))
                    default:
                        p.move(to: CGPoint(x: c.x, y: c.y - s)); p.addLine(to: CGPoint(x: c.x + s, y: c.y))
                        p.addLine(to: CGPoint(x: c.x, y: c.y + s)); p.addLine(to: CGPoint(x: c.x - s, y: c.y)); p.closeSubpath()
                    }
                }
            }
            ctx.stroke(p, with: .color(.white), lineWidth: 1)
        }
        .allowsHitTesting(false)
    }
}

/// The back of a card: Pompeian red, a gold border and a laurel round a big question mark.
struct CardBack: View {
    var width: CGFloat = 100
    var body: some View {
        let r = width * 0.09
        ZStack {
            RoundedRectangle(cornerRadius: r)
                .fill(LinearGradient(colors: [Color(hex: 0xfff0b0), Color(hex: 0xe6b43c), Color(hex: 0x9a6814)], startPoint: .topLeading, endPoint: .bottomTrailing))
            RoundedRectangle(cornerRadius: r * 0.7)
                .fill(RadialGradient(colors: [Color(hex: 0xa8392a), Color(hex: 0x6b1d14)], center: .center, startRadius: 0, endRadius: width * 0.8))
                .padding(width * 0.05)
            RoundedRectangle(cornerRadius: r * 0.5).strokeBorder(Color(hex: 0xe6b43c).opacity(0.7), lineWidth: max(1, width * 0.012))
                .padding(width * 0.1)
            // a lozenge pattern
            Canvas { ctx, size in
                let step = size.width / 6
                for i in -2..<10 { for j in -2..<14 {
                    let c = CGPoint(x: CGFloat(i) * step + (j % 2 == 0 ? 0 : step / 2), y: CGFloat(j) * step * 0.6)
                    var p = Path()
                    p.move(to: CGPoint(x: c.x, y: c.y - 3)); p.addLine(to: CGPoint(x: c.x + 3, y: c.y))
                    p.addLine(to: CGPoint(x: c.x, y: c.y + 3)); p.addLine(to: CGPoint(x: c.x - 3, y: c.y)); p.closeSubpath()
                    ctx.fill(p, with: .color(Color(hex: 0xe6b43c).opacity(0.18)))
                } }
            }
            .padding(width * 0.13)
            .clipShape(RoundedRectangle(cornerRadius: r * 0.4))
            HStack(spacing: -width * 0.1) {
                Image(systemName: "laurel.leading"); Image(systemName: "laurel.trailing")
            }
            .font(.system(size: width * 0.5, weight: .bold))
            .foregroundStyle(LinearGradient(colors: [Color(hex: 0xfff0b0), Color(hex: 0xd9a944)], startPoint: .top, endPoint: .bottom))
            Text("?").font(luCinzel(width * 0.34, bold: true)).foregroundStyle(Color(hex: 0xfff0b0))
                .shadow(color: .black.opacity(0.4), radius: 0, y: 2)
        }
        .frame(width: width, height: width * 1.4)
        .shadow(color: .black.opacity(0.4), radius: width * 0.05, y: width * 0.03)
    }
}

/// An empty slot on a page: a dented outline in its tier's colour with the card's picture as a dark
/// silhouette — so the child can see what's still to find.
struct EmptySlotView: View {
    let card: AlbumCard
    var width: CGFloat = 84
    var showArt = true
    var body: some View {
        let r = width * 0.09
        ZStack {
            RoundedRectangle(cornerRadius: r).fill(Color.black.opacity(0.24))
            RoundedRectangle(cornerRadius: r)
                .strokeBorder(CardRarity.enamel(card.tier)[0].opacity(card.tier == .c ? 0.35 : 0.55),
                              style: StrokeStyle(lineWidth: 1.5, dash: [5, 4]))
            if showArt {
                CardArt(spec: card.art).padding(width * 0.16).padding(.bottom, width * 0.2)
                    .colorMultiply(.black).opacity(0.5)
            }
            VStack {
                Spacer()
                RarityGems(tier: card.tier, size: max(5, width * 0.06)).opacity(0.5)
                    .padding(.bottom, width * 0.09)
            }
        }
        .frame(width: width, height: width * 1.4)
        .accessibilityLabel("Empty space for a \(card.tier.name.lowercased()) card")
    }
}

/// Foil: a slow diagonal glint across every gilded card; rare and legendary ones are holographic too
/// (a rainbow sheen that drifts). Played by Core Animation on pre-drawn gradients (the app does no
/// per-frame work), on one clock shared by every card, so a page's glints sweep together. Only cards
/// on screen exist (the album's grids are lazy) and a card off the window stops its animations.
private struct Foil: View {
    let radius: CGFloat
    var holo = false
    var body: some View {
        FoilLayers(radius: radius, holo: holo).allowsHitTesting(false).accessibilityHidden(true)
    }
}

private struct FoilLayers: UIViewRepresentable {
    let radius: CGFloat, holo: Bool
    func makeUIView(context: Context) -> FoilView { FoilView() }
    func updateUIView(_ v: FoilView, context: Context) { v.configure(radius: radius, holo: holo) }
}

private final class FoilView: UIView {
    private static let fps = 24.0
    private let glint = CAGradientLayer()
    private let sheen = CAGradientLayer()
    private var holo = false
    private var laidOut: CGSize = .zero

    override init(frame: CGRect) {
        super.init(frame: frame)
        isUserInteractionEnabled = false
        backgroundColor = .clear
        layer.masksToBounds = true
        sheen.type = .conic
        sheen.colors = [UIColor.systemRed, .systemYellow, .systemGreen, .systemCyan, .systemBlue, .systemPurple, .systemRed].map(\.cgColor)
        sheen.opacity = 0.22
        sheen.compositingFilter = "overlayBlendMode"
        glint.startPoint = CGPoint(x: 0, y: 0.5); glint.endPoint = CGPoint(x: 1, y: 0.5)
        glint.compositingFilter = "overlayBlendMode"
        layer.addSublayer(sheen)
        layer.addSublayer(glint)
    }
    required init?(coder: NSCoder) { fatalError() }

    func configure(radius: CGFloat, holo: Bool) {
        layer.cornerRadius = radius
        layer.cornerCurve = .continuous
        let a: CGFloat = holo ? 0.7 : 0.55
        glint.colors = [UIColor(white: 1, alpha: 0), UIColor(white: 1, alpha: a), UIColor(white: 1, alpha: 0)].map(\.cgColor)
        sheen.isHidden = !holo
        if holo != self.holo { self.holo = holo; laidOut = .zero; setNeedsLayout() }
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        guard bounds.size != laidOut, bounds.width > 0 else { return }
        laidOut = bounds.size
        let w = bounds.width, h = bounds.height
        CATransaction.begin(); CATransaction.setDisableActions(true)
        // (Placement matches the SwiftUI layout this replaced: the glint is a 0.35w × 1.6h band
        // tilted 20°, centred 0.2h down the card.)
        sheen.frame = CGRect(x: 0, y: 0, width: w, height: h)
        glint.bounds = CGRect(x: 0, y: 0, width: w * 0.35, height: h * 1.6)
        glint.position = CGPoint(x: glintX(0), y: h * 0.2)
        glint.setAffineTransform(CGAffineTransform(rotationAngle: .pi / 9))
        setSheenCenter(t: 0)
        CATransaction.commit()
        start()
    }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        start()
    }

    /// Glint centre at time t: a sweep every 6 s (ph −0.3 … 1.5, off the card for the last part).
    private func glintX(_ t: Double) -> CGFloat {
        let w = bounds.width
        let ph = CGFloat((t * 0.3).truncatingRemainder(dividingBy: 1.8)) - 0.3
        return w * ph * 1.3 + w * 0.3
    }
    private func sheenCenter(_ t: Double) -> CGPoint { CGPoint(x: 0.5 + 0.3 * cos(t * 0.5), y: 0.5 + 0.3 * sin(t * 0.4)) }
    private func setSheenCenter(t: Double) {
        let c = sheenCenter(t); sheen.startPoint = c; sheen.endPoint = CGPoint(x: c.x + 0.5, y: c.y)
    }

    private func start() {
        glint.removeAllAnimations(); sheen.removeAllAnimations()
        guard window != nil, laidOut != .zero, !LudusMotion.reduced else { return }
        let g = ambientStepped("position.x", period: 6, fps: Self.fps) { Double(glintX($0)) }
        g.beginTime = ambientPhaseStart(glint, period: g.duration)
        glint.add(g, forKey: "sweep")
        guard holo else { return }
        let period = 20 * Double.pi, n = Int((period * Self.fps).rounded()), dur = Double(n) / Self.fps
        let pts = (0..<n).map { sheenCenter(Double($0) * dur / Double(n)) }
        for (key, pick) in [("startPoint", { (c: CGPoint) in c }), ("endPoint", { (c: CGPoint) in CGPoint(x: c.x + 0.5, y: c.y) })] {
            let a = CAKeyframeAnimation(keyPath: key)
            a.values = pts.map { NSValue(cgPoint: pick($0)) }
            a.calculationMode = .discrete
            a.duration = dur; a.repeatCount = .infinity; a.isRemovedOnCompletion = false
            a.beginTime = ambientPhaseStart(sheen, period: dur)
            sheen.add(a, forKey: key)
        }
    }
}

/// Tarnish: a soft green-brown bloom over the gold (cleared by one right answer).
private struct Patina: View {
    let radius: CGFloat
    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            ZStack {
                ForEach(0..<5, id: \.self) { i in
                    let x = [0.15, 0.82, 0.3, 0.75, 0.5][i], y = [0.12, 0.2, 0.9, 0.78, 0.5][i]
                    Ellipse().fill(Color(hex: 0x5f7a52).opacity(0.28))
                        .frame(width: w * 0.5, height: w * 0.36)
                        .position(x: w * x, y: h * y)
                        .blur(radius: w * 0.05)
                }
                Color(hex: 0x3a3020).opacity(0.12)
                Image(systemName: "sparkles").font(.system(size: w * 0.14, weight: .bold))
                    .foregroundStyle(Color.white.opacity(0.9))
                    .padding(5).background(Circle().fill(Color(hex: 0x6a5a30).opacity(0.85)))
                    .position(x: w * 0.84, y: w * 0.14)
            }
            .clipShape(RoundedRectangle(cornerRadius: radius))
        }
        .allowsHitTesting(false)
    }
}

private struct Hatch: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        var x = r.minX - r.height
        while x < r.maxX {
            p.move(to: CGPoint(x: x, y: r.maxY)); p.addLine(to: CGPoint(x: x + r.height, y: r.minY))
            x += 7
        }
        return p
    }
}

// MARK: - Wonders: twelve silhouettes, drawn as solid parts with cut-out holes (unit square)

struct WonderArt: View {
    let kind: String
    var dark = false              // a silhouette still to win
    var body: some View {
        Canvas { ctx, size in
            let (solids, holes) = wonderParts(kind, in: CGRect(origin: .zero, size: size))
            ctx.drawLayer { l in
                let shading: GraphicsContext.Shading = dark
                    ? .color(Color(hex: 0x0c0820).opacity(0.75))
                    : .linearGradient(Gradient(colors: [Color(hex: 0xfff2b8), Color(hex: 0xf1c24c), Color(hex: 0xa8741c)]),
                                      startPoint: .zero, endPoint: CGPoint(x: 0, y: size.height))
                for s in solids { l.fill(s, with: shading) }
                l.blendMode = .destinationOut
                for h in holes { l.fill(h, with: .color(.black)) }
            }
        }
        .shadow(color: dark ? .clear : Color(hex: 0xffd76a).opacity(0.5), radius: 6)
    }
}

func wonderParts(_ kind: String, in r: CGRect) -> (solids: [Path], holes: [Path]) {
    var solids: [Path] = [], holes: [Path] = []
    func pt(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: r.minX + x * r.width, y: r.minY + y * r.height) }
    func poly(_ pts: [(CGFloat, CGFloat)], hole: Bool = false) {
        var p = Path(); p.addLines(pts.map { pt($0.0, $0.1) }); p.closeSubpath()
        hole ? holes.append(p) : solids.append(p)
    }
    func box(_ x: CGFloat, _ y: CGFloat, _ w: CGFloat, _ h: CGFloat, hole: Bool = false) {
        let p = Path(CGRect(origin: pt(x, y), size: CGSize(width: w * r.width, height: h * r.height)))
        hole ? holes.append(p) : solids.append(p)
    }
    func oval(_ x: CGFloat, _ y: CGFloat, _ w: CGFloat, _ h: CGFloat, hole: Bool = false) {
        let p = Path(ellipseIn: CGRect(origin: pt(x, y), size: CGSize(width: w * r.width, height: h * r.height)))
        hole ? holes.append(p) : solids.append(p)
    }
    func columns(_ x0: CGFloat, _ x1: CGFloat, _ y: CGFloat, _ h: CGFloat, _ n: Int, _ cw: CGFloat) {
        for i in 0..<n { box(x0 + (x1 - x0) * CGFloat(i) / CGFloat(max(1, n - 1)) - cw / 2, y, cw, h) }
    }
    func ground() { box(0.04, 0.9, 0.92, 0.035) }
    switch kind {
    case "pyramid":
        poly([(0.04, 0.88), (0.4, 0.14), (0.76, 0.88)])
        poly([(0.4, 0.14), (0.76, 0.88), (0.52, 0.88)], hole: false)
        poly([(0.4, 0.17), (0.52, 0.88), (0.5, 0.88)], hole: true)          // the sunlit edge
        poly([(0.72, 0.88), (0.85, 0.62), (0.98, 0.88)])
        ground()
    case "gardens":
        box(0.12, 0.72, 0.76, 0.16); box(0.22, 0.54, 0.56, 0.18); box(0.32, 0.36, 0.36, 0.18)
        for (x, y, s) in [(0.18, 0.66, 0.1), (0.82, 0.66, 0.1), (0.28, 0.48, 0.09), (0.72, 0.48, 0.09),
                          (0.38, 0.3, 0.08), (0.62, 0.3, 0.08), (0.5, 0.22, 0.1)] as [(CGFloat, CGFloat, CGFloat)] {
            oval(x - s / 2, y - s / 2, s, s * 1.15)
        }
        for x in stride(from: CGFloat(0.18), through: 0.78, by: 0.12) { oval(x, 0.76, 0.06, 0.16, hole: true) }
        for x in stride(from: CGFloat(0.28), through: 0.66, by: 0.12) { oval(x, 0.58, 0.05, 0.14, hole: true) }
        ground()
    case "zeus":
        poly([(0.1, 0.3), (0.5, 0.1), (0.9, 0.3)])
        box(0.1, 0.3, 0.8, 0.05)
        columns(0.15, 0.85, 0.35, 0.53, 2, 0.07)
        box(0.33, 0.52, 0.34, 0.36)                                      // throne
        oval(0.44, 0.36, 0.12, 0.12)                                     // head
        poly([(0.4, 0.49), (0.6, 0.49), (0.64, 0.74), (0.36, 0.74)])     // seated figure
        box(0.67, 0.33, 0.025, 0.55)                                     // sceptre
        poly([(0.4, 0.17), (0.5, 0.13), (0.6, 0.17)], hole: true)
        ground()
    case "temple":
        poly([(0.06, 0.3), (0.5, 0.12), (0.94, 0.3)])
        poly([(0.22, 0.27), (0.5, 0.16), (0.78, 0.27)], hole: true)
        box(0.06, 0.3, 0.88, 0.05)
        columns(0.12, 0.88, 0.37, 0.45, 8, 0.05)
        box(0.05, 0.82, 0.9, 0.04); box(0.02, 0.86, 0.96, 0.04)
    case "mausoleum":
        box(0.18, 0.58, 0.64, 0.3)
        columns(0.22, 0.78, 0.38, 0.21, 6, 0.045)
        box(0.18, 0.34, 0.64, 0.045)
        poly([(0.18, 0.34), (0.32, 0.24), (0.68, 0.24), (0.82, 0.34)])
        poly([(0.32, 0.24), (0.42, 0.15), (0.58, 0.15), (0.68, 0.24)])
        box(0.44, 0.08, 0.12, 0.07)                                       // the chariot on top
        oval(0.43, 0.13, 0.05, 0.05); oval(0.52, 0.13, 0.05, 0.05)
        box(0.24, 0.64, 0.52, 0.02, hole: true)
        ground()
    case "colossus":
        oval(0.43, 0.15, 0.14, 0.13)
        for i in 0..<7 {
            let a = CGFloat.pi * (1.08 + CGFloat(i) * 0.14)
            poly([(0.5 + cos(a - 0.05) * 0.07, 0.215 + sin(a - 0.05) * 0.07), (0.5 + cos(a) * 0.15, 0.215 + sin(a) * 0.14),
                  (0.5 + cos(a + 0.05) * 0.07, 0.215 + sin(a + 0.05) * 0.07)])
        }
        poly([(0.39, 0.3), (0.61, 0.3), (0.63, 0.58), (0.37, 0.58)])
        poly([(0.58, 0.32), (0.64, 0.29), (0.75, 0.1), (0.7, 0.08)])
        box(0.69, 0.04, 0.07, 0.04)
        poly([(0.69, 0.04), (0.725, -0.04), (0.76, 0.04)])
        poly([(0.39, 0.58), (0.48, 0.58), (0.46, 0.84), (0.38, 0.84)])
        poly([(0.52, 0.58), (0.61, 0.58), (0.62, 0.84), (0.54, 0.84)])
        box(0.28, 0.84, 0.44, 0.06)
        ground()
    case "lighthouse":
        poly([(0.3, 0.88), (0.35, 0.47), (0.65, 0.47), (0.7, 0.88)])
        box(0.32, 0.43, 0.36, 0.045)
        poly([(0.38, 0.43), (0.4, 0.24), (0.6, 0.24), (0.62, 0.43)])
        box(0.39, 0.205, 0.22, 0.035)
        box(0.43, 0.1, 0.14, 0.11)
        poly([(0.43, 0.1), (0.5, -0.01), (0.57, 0.1)])
        for y in [0.55, 0.67, 0.79] as [CGFloat] { box(0.47, y, 0.06, 0.06, hole: true) }
        box(0.47, 0.3, 0.06, 0.06, hole: true)
        ground()
    case "pantheon":
        var dome = Path()
        dome.addArc(center: pt(0.6, 0.44), radius: 0.27 * r.width, startAngle: .degrees(180), endAngle: .degrees(0), clockwise: false)
        dome.closeSubpath(); solids.append(dome)
        box(0.33, 0.43, 0.54, 0.45)
        box(0.575, 0.16, 0.05, 0.035, hole: true)                         // the oculus
        poly([(0.04, 0.5), (0.29, 0.35), (0.54, 0.5)])
        box(0.04, 0.5, 0.5, 0.045)
        columns(0.08, 0.5, 0.545, 0.335, 5, 0.045)
        ground()
    case "wall":
        poly([(0.02, 0.96), (0.25, 0.74), (0.5, 0.84), (0.76, 0.7), (0.98, 0.96)])
        var top: [(CGFloat, CGFloat)] = []
        for i in 0...10 { let x = 0.02 + CGFloat(i) * 0.096; top.append((x, 0.62 - 0.15 * sin(CGFloat(i) * 0.7))) }
        poly(top + top.reversed().map { ($0.0, $0.1 + 0.13) })
        for (k, q) in top.enumerated() where k % 2 == 0 { box(q.0 - 0.018, q.1 - 0.05, 0.036, 0.055) }
        box(0.55, 0.3, 0.14, 0.3)
        poly([(0.53, 0.3), (0.62, 0.2), (0.71, 0.3)])
        box(0.6, 0.4, 0.04, 0.07, hole: true)
    case "stonehenge":
        for (x, s) in [(0.06, 0.88), (0.37, 1.0), (0.68, 0.9)] as [(CGFloat, CGFloat)] {
            box(x, 0.88 - 0.46 * s, 0.075, 0.46 * s); box(x + 0.165, 0.88 - 0.46 * s, 0.075, 0.46 * s)
            box(x - 0.01, 0.88 - 0.46 * s - 0.07, 0.26, 0.075)
        }
        box(0.3, 0.73, 0.055, 0.15); box(0.61, 0.69, 0.05, 0.19)
        ground()
    case "machu":
        poly([(0.46, 0.88), (0.7, 0.1), (0.79, 0.15), (0.97, 0.88)])
        for (i, y) in ([0.62, 0.7, 0.78] as [CGFloat]).enumerated() { box(0.03 + CGFloat(i) * 0.03, y, 0.5, 0.05) }
        box(0.1, 0.5, 0.1, 0.12); poly([(0.08, 0.5), (0.15, 0.42), (0.22, 0.5)])
        box(0.28, 0.52, 0.12, 0.1); poly([(0.26, 0.52), (0.34, 0.44), (0.42, 0.52)])
        box(0.135, 0.55, 0.03, 0.05, hole: true); box(0.325, 0.56, 0.03, 0.05, hole: true)
        ground()
    case "petra":
        poly([(0.04, 0.92), (0.06, 0.2), (0.2, 0.04), (0.8, 0.04), (0.94, 0.2), (0.96, 0.92)])
        for i in 0..<5 { box(0.21 + CGFloat(i) * 0.13, 0.6, 0.05, 0.28, hole: true) }
        poly([(0.17, 0.57), (0.5, 0.47), (0.83, 0.57)], hole: true)
        box(0.29, 0.2, 0.06, 0.22, hole: true); box(0.65, 0.2, 0.06, 0.22, hole: true)
        oval(0.42, 0.14, 0.16, 0.28, hole: true)
    default:
        oval(0.2, 0.2, 0.6, 0.6)
    }
    return (solids, holes)
}
