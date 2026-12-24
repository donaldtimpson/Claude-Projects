import SwiftUI

// MARK: - Wing: Workshop (see VillaEstate.swift)
//
// The officina: a plastered workroom with a stone dado, a ceiling beam, a hanging oil lamp, a tool
// board (tongs, saw, dividers, set square) and an arched window onto the hills and an aqueduct. The
// back row stands against the wall (forge, water clock, Archimedes' screw, glass furnace); the front
// row stands on the flagstones (steam ball, anvil, potter's wheel, herb trough). Fire flickers,
// water drips and climbs, the steam ball spins. Every piece is drawn from Shapes in unit space
// (`Art` + `.at(x, y, w, h, s)`), so the same drawing serves the room and the shop card.

let workshopItems: [VillaItem] = [
    .init(id: "wrk_herbs", name: "Herb Garden", category: .garden, price: .denarii(50), blurb: "Mint, rosemary and thyme, for cooking and medicine.", place: "workshop"),
    .init(id: "wrk_anvil", name: "Anvil and Hammer", category: .garden, price: .denarii(60), blurb: "Beat hot iron into shape.", place: "workshop"),
    .init(id: "wrk_wheel", name: "Potter's Wheel", category: .garden, price: .denarii(80), blurb: "Spin wet clay into pots.", place: "workshop"),
    .init(id: "wrk_forge", name: "Forge", category: .garden, price: .denarii(105), blurb: "Hot enough to soften iron for the smith.", place: "workshop"),
    .init(id: "wrk_glass", name: "Glass Furnace", category: .garden, price: .denarii(120), blurb: "Romans blew glass into cups and bottles.", place: "workshop"),
    .init(id: "wrk_clock", name: "Water Clock", category: .garden, price: .denarii(135), blurb: "A clepsydra: dripping water tells the time.", place: "workshop"),
    .init(id: "wrk_screw", name: "Archimedes' Screw", category: .garden, price: .denarii(165), blurb: "Turn the handle and water climbs uphill.", place: "workshop"),
    .init(id: "wrk_steam", name: "Steam Ball", category: .garden, price: .denarii(240), blurb: "Hero of Alexandria's aeolipile, spun by steam.", place: "workshop"),
]

/// Feet at canvas fractions (x, y), box `size` canvas-widths; `shadow` = stands on the floor.
private let workshopSpots: [String: (x: CGFloat, y: CGFloat, size: CGFloat, shadow: CGFloat)] = [
    "wrk_forge": (0.155, 0.68, 0.31, 0.9),
    "wrk_clock": (0.405, 0.665, 0.22, 0.6),
    "wrk_screw": (0.61, 0.70, 0.27, 0.0),
    "wrk_glass": (0.87, 0.68, 0.26, 0.85),
    "wrk_steam": (0.15, 0.965, 0.27, 0.75),
    "wrk_anvil": (0.385, 0.935, 0.2, 0.6),
    "wrk_wheel": (0.62, 0.95, 0.23, 0.8),
    "wrk_herbs": (0.865, 0.975, 0.22, 0.85),
]

struct WorkshopRoom: View {
    let s: WingState
    var body: some View {
        WingRoom(floor: Color(hex: 0xb79c76), floorLine: 0.62) { w, h in
            ZStack(alignment: .topLeading) {
                WorkshopBackdrop(w: w, h: h, soot: s.has("wrk_forge"))
                ForEach(workshopItems.filter { s.has($0.id) }) { item in
                    if let p = workshopSpots[item.id] {
                        WingSpot(x: p.x, y: p.y, size: p.size, w: w, h: h, lift: s.lift(item.id)) {
                            ZStack(alignment: .bottom) {
                                if p.shadow > 0 {
                                    Ellipse().fill(Color.black.opacity(0.18))
                                        .frame(width: w * p.size * p.shadow, height: w * p.size * 0.09)
                                        .offset(y: w * p.size * 0.035)
                                }
                                workshopArt(item.id)
                                    // the clock stands mirrored, its pillar beside the forge
                                    .scaleEffect(x: item.id == "wrk_clock" ? -1 : 1)
                            }
                        }
                        .contentShape(Rectangle())
                        .onTapGesture { s.onTap(item.id) }
                        .zIndex(Double(p.y))
                    }
                }
            }
        }
    }
}

struct WorkshopThumb: View {
    let id: String
    var body: some View {
        GeometryReader { g in
            let side = min(g.size.width, g.size.height) * 0.92
            workshopArt(id, thumb: true)
                .frame(width: side, height: side)
                .position(x: g.size.width / 2, y: g.size.height - side / 2 - g.size.height * 0.03)
        }
        .clipped()   // smoke and steam stay inside the card's picture
    }
}

@ViewBuilder
private func workshopArt(_ id: String, thumb: Bool = false) -> some View {
    switch id {
    case "wrk_forge": Forge(chimney: !thumb)
    case "wrk_clock": WaterClock()
    case "wrk_screw": ArchimedesScrew()
    case "wrk_glass": GlassFurnace()
    case "wrk_steam": SteamBall()
    case "wrk_anvil": Anvil()
    case "wrk_wheel": PottersWheel()
    case "wrk_herbs": HerbTrough()
    default: EmptyView()
    }
}

// MARK: - Palette and drawing helpers

private enum K {
    static let iron = Color(hex: 0x4d4846), ironHi = Color(hex: 0x8f8882), ironDeep = Color(hex: 0x2b2826)
    static let bronze = Color(hex: 0xb7803d), bronzeHi = Color(hex: 0xebbd6a), bronzeDeep = Color(hex: 0x7a4e20)
    static let wood = Color(hex: 0x94623a), woodHi = Color(hex: 0xbb8653), woodDeep = Color(hex: 0x5e3b1e)
    static let brick = Color(hex: 0xae5b3e), brickDeep = Color(hex: 0x7e3b25), mortar = Color(hex: 0xd9b88f)
    static let stone = Color(hex: 0xb9ab90), stoneDeep = Color(hex: 0x8d7e65)
    static let clay = Color(hex: 0xb5552f), clayHi = Color(hex: 0xd9824f), clayDeep = Color(hex: 0x8a3b1f)
    static let fireCore = Color(hex: 0xfff2b0), fireMid = Color(hex: 0xffb440), fireEdge = Color(hex: 0xe2512a)
    static let glass = Color(hex: 0x6fc0b2), glassDeep = Color(hex: 0x3f8f86)
    static let water = Color(hex: 0x5fa6c4), waterDeep = Color(hex: 0x3f7f9a)
    static let soot = Color(hex: 0x3a2a22)
}

private func vg(_ a: Color, _ b: Color) -> LinearGradient { LinearGradient(colors: [a, b], startPoint: .top, endPoint: .bottom) }
private func hg(_ a: Color, _ b: Color) -> LinearGradient { LinearGradient(colors: [a, b], startPoint: .leading, endPoint: .trailing) }

/// A shape drawn in unit coordinates: `u(x, y)` maps 0…1 onto the frame.
private struct Pth: Shape {
    let d: (inout Path, (CGFloat, CGFloat) -> CGPoint) -> Void
    init(_ d: @escaping (inout Path, (CGFloat, CGFloat) -> CGPoint) -> Void) { self.d = d }
    func path(in r: CGRect) -> Path {
        var p = Path()
        d(&p, { x, y in CGPoint(x: r.minX + x * r.width, y: r.minY + y * r.height) })
        return p
    }
    static func poly(_ pts: [(CGFloat, CGFloat)]) -> Pth {
        Pth { p, u in
            p.move(to: u(pts[0].0, pts[0].1))
            for q in pts.dropFirst() { p.addLine(to: u(q.0, q.1)) }
            p.closeSubpath()
        }
    }
}

/// A rectangle with a round top (doorways, oven mouths, windows).
private struct ArchShape: Shape {
    func path(in r: CGRect) -> Path {
        let rad = r.width / 2, k: CGFloat = 0.5523
        let cy = r.minY + min(rad, r.height)
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.maxY))
        p.addLine(to: CGPoint(x: r.minX, y: cy))
        p.addCurve(to: CGPoint(x: r.midX, y: r.minY), control1: CGPoint(x: r.minX, y: cy - k * (cy - r.minY)), control2: CGPoint(x: r.midX - k * rad, y: r.minY))
        p.addCurve(to: CGPoint(x: r.maxX, y: cy), control1: CGPoint(x: r.midX + k * rad, y: r.minY), control2: CGPoint(x: r.maxX, y: cy - k * (cy - r.minY)))
        p.addLine(to: CGPoint(x: r.maxX, y: r.maxY))
        p.closeSubpath()
        return p
    }
}

/// Mortar joints: `rows` courses, `cols` blocks per course, every other course staggered.
private struct BrickLines: Shape {
    let rows: Int, cols: Int
    func path(in r: CGRect) -> Path {
        var p = Path()
        let rh = r.height / CGFloat(rows), cw = r.width / CGFloat(cols)
        for i in 0...rows { let y = r.minY + CGFloat(i) * rh; p.move(to: CGPoint(x: r.minX, y: y)); p.addLine(to: CGPoint(x: r.maxX, y: y)) }
        for i in 0..<rows {
            let y0 = r.minY + CGFloat(i) * rh
            let shift = i % 2 == 0 ? 0 : cw / 2
            var x = r.minX + shift
            while x < r.maxX { if x > r.minX { p.move(to: CGPoint(x: x, y: y0)); p.addLine(to: CGPoint(x: x, y: y0 + rh)) }; x += cw }
        }
        return p
    }
}

/// A teardrop flame, point up.
private struct FlameShape: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        let u = { (x: CGFloat, y: CGFloat) in CGPoint(x: r.minX + x * r.width, y: r.minY + y * r.height) }
        p.move(to: u(0.5, 0))
        p.addCurve(to: u(1, 0.72), control1: u(0.62, 0.28), control2: u(1, 0.42))
        p.addQuadCurve(to: u(0, 0.72), control: u(0.5, 1.12))
        p.addCurve(to: u(0.5, 0), control1: u(0, 0.42), control2: u(0.38, 0.28))
        p.closeSubpath()
        return p
    }
}

/// A small fire: `n` flickering tongues, a hot core in each.
/// `n` tongues of flame, each flickering about its base (Core Animation).
private struct Fire: View {
    var n = 3
    var body: some View {
        let wide: CGFloat = n == 1 ? 0.8 : 0.5
        let x = { (i: Int) -> Double in n == 1 ? 0.1 : Double(i) / Double(n - 1) * Double(1 - wide) }
        let tall = { (i: Int, t: Double) -> Double in
            let fi = Double(i)
            return (i == n / 2 ? 1.0 : 0.72) * (0.82 + 0.12 * sin(t * 9 + fi * 2.1) + 0.06 * sin(t * 23 + fi * 4))
        }
        ZStack {
            WingSprites(count: n, period: 2 * .pi, size: CGSize(width: wide, height: 1), pose: { i, t in
                let h = tall(i, t)
                return WingPose(x(i) + Double(wide) / 2, 1 - h / 2, sx: 1, sy: h)
            }) {
                FlameShape().fill(LinearGradient(colors: [K.fireEdge, K.fireMid, K.fireCore], startPoint: .top, endPoint: .bottom))
            }
            WingSprites(count: n, period: 2 * .pi, size: CGSize(width: wide * 0.4, height: 0.5), pose: { i, t in
                let h = tall(i, t)
                return WingPose(x(i) + Double(wide) / 2, 1 - h / 4, sx: 1, sy: h)
            }) {
                FlameShape().fill(K.fireCore.opacity(0.9))
            }
        }
    }
}

/// A drawing surface: content places its parts with `.at(…)` in unit coordinates of its size.
private struct Art<C: View>: View {
    @ViewBuilder let c: (CGSize) -> C
    var body: some View {
        GeometryReader { g in
            ZStack(alignment: .topLeading) { c(g.size) }
                .frame(width: g.size.width, height: g.size.height, alignment: .topLeading)
        }
    }
}

private extension View {
    /// Frames the view to the unit rect (x, y, w, h) of a size-`s` surface and places it there.
    func at(_ x: CGFloat, _ y: CGFloat, _ bw: CGFloat, _ bh: CGFloat, _ s: CGSize) -> some View {
        frame(width: max(0.1, bw * s.width), height: max(0.1, bh * s.height))
            .position(x: (x + bw / 2) * s.width, y: (y + bh / 2) * s.height)
    }
}

// MARK: - The empty room

private struct WorkshopBackdrop: View {
    let w: CGFloat, h: CGFloat
    var soot = false
    var body: some View {
        let fy = h * 0.62
        ZStack(alignment: .topLeading) {
            // warm plaster, a little darker toward the ceiling
            Rectangle().fill(vg(Color(hex: 0xc4a578), Color(hex: 0xdcc398)))
                .frame(width: w * 3, height: fy + h).position(x: w / 2, y: (fy - h) / 2)
            // soot breathed up the wall by years of fires (left, behind the forge)
            if soot {
                Ellipse().fill(RadialGradient(colors: [Color(hex: 0x6b5440).opacity(0.3), .clear], center: .center, startRadius: 0, endRadius: w * 0.2))
                    .frame(width: w * 0.45, height: h * 0.55).position(x: w * 0.155, y: h * 0.2)
            }
            // stone dado
            Rectangle().fill(vg(K.stone, K.stoneDeep))
                .frame(width: w * 3, height: h * 0.15).position(x: w / 2, y: fy - h * 0.075)
            BrickLines(rows: 2, cols: 27).stroke(K.stoneDeep.opacity(0.9), lineWidth: 1)
                .frame(width: w * 3, height: h * 0.15).position(x: w / 2, y: fy - h * 0.075)
            Rectangle().fill(Color(hex: 0xe6d3ad)).frame(width: w * 3, height: max(1, h * 0.008)).position(x: w / 2, y: fy - h * 0.15)
            // ceiling beam with joist ends
            Rectangle().fill(vg(K.woodHi, K.woodDeep)).frame(width: w * 3, height: h * 0.045).position(x: w / 2, y: h * 0.0225)
            ForEach(-4..<13, id: \.self) { i in
                Rectangle().fill(K.woodDeep).frame(width: w * 0.035, height: h * 0.03)
                    .position(x: w * (0.06 + CGFloat(i) * 0.125), y: h * 0.06)
            }
            // sunlight from the window, falling across the floor
            Pth.poly([(0.415, 0.40), (0.585, 0.40), (0.84, 0.88), (0.5, 0.88)])
                .fill(LinearGradient(colors: [Color(hex: 0xfff4d6).opacity(0.22), Color(hex: 0xfff4d6).opacity(0)], startPoint: .top, endPoint: .bottom))
                .frame(width: w, height: h).position(x: w / 2, y: h / 2)
            WorkshopWindow().frame(width: w * 0.2, height: h * 0.3).position(x: w * 0.5, y: h * 0.25)
            ToolBoard().frame(width: w * 0.25, height: h * 0.15).position(x: w * 0.845, y: h * 0.2)
            HangingLamp().frame(width: w * 0.08, height: h * 0.2).position(x: w * 0.3, y: h * 0.145)
            // flagstones
            Flagstones().stroke(Color(hex: 0x6b5638).opacity(0.28), lineWidth: 1)
                .frame(width: w * 3, height: h * 1.4).position(x: w / 2, y: fy + h * 0.7)
        }
    }
}

private struct Flagstones: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        var y = r.minY, rowH = r.height * 0.045, row = 0
        while y < r.maxY {
            p.move(to: CGPoint(x: r.minX, y: y)); p.addLine(to: CGPoint(x: r.maxX, y: y))
            let cw = rowH * 2.6
            var x = r.minX + (row % 2 == 0 ? 0 : cw * 0.5) + CGFloat(row % 3) * cw * 0.2
            while x < r.maxX { p.move(to: CGPoint(x: x, y: y)); p.addLine(to: CGPoint(x: x, y: y + rowH)); x += cw }
            y += rowH; rowH *= 1.18; row += 1
        }
        return p
    }
}

private struct WorkshopWindow: View {
    var body: some View {
        Art { s in
            // stone surround and sill
            ArchShape().fill(vg(K.stone, K.stoneDeep)).at(0, 0, 1, 0.94, s)
            Art { s in
                Rectangle().fill(vg(Color(hex: 0x9cc3cf), Color(hex: 0xf1ddb0))).at(0, 0, 1, 1, s)
                // a drifting cloud (Core Animation)
                let cx = { (t: Double) -> Double in (t * 0.01).truncatingRemainder(dividingBy: 1.6) - 0.4 }
                WingSprites(period: 160, size: CGSize(width: 0.4, height: 0.07), fps: 5, pose: { _, t in WingPose(cx(t) + 0.2, 0.275) }) {
                    Capsule().fill(Color.white.opacity(0.85))
                }
                .at(0, 0, 1, 1, s)
                WingSprites(period: 160, size: CGSize(width: 0.22, height: 0.07), fps: 5, pose: { _, t in WingPose(cx(t) + 0.21, 0.235) }) {
                    Capsule().fill(Color.white.opacity(0.85))
                }
                .at(0, 0, 1, 1, s)
                // hills and an aqueduct striding across them
                Ellipse().fill(Fr.hillBack).at(-0.4, 0.62, 1.3, 0.5, s)
                Ellipse().fill(Fr.hillFront).at(0.3, 0.7, 1.2, 0.5, s)
                Rectangle().fill(Color(hex: 0xd8c39a)).at(-0.1, 0.5, 1.2, 0.04, s)
                ForEach(0..<4, id: \.self) { i in
                    ArchShape().fill(Color(hex: 0x86a35a)).at(-0.06 + CGFloat(i) * 0.3, 0.56, 0.2, 0.2, s)
                    Rectangle().fill(Color(hex: 0xc9ae80)).at(0.14 + CGFloat(i) * 0.3 - 0.3, 0.54, 0.1, 0.22, s)
                }
                Rectangle().fill(Color(hex: 0xc9ae80)).at(-0.1, 0.54, 1.2, 0.025, s)
                Ellipse().fill(Fr.leafDark).at(0.68, 0.48, 0.1, 0.3, s)
            }
            .clipShape(ArchShape())
            .at(0.12, 0.08, 0.76, 0.8, s)
            // the sill
            RoundedRectangle(cornerRadius: 1).fill(vg(Color(hex: 0xe2d4b6), K.stoneDeep)).at(-0.06, 0.88, 1.12, 0.08, s)
        }
    }
}

private struct ToolBoard: View {
    var body: some View {
        Art { s in
            RoundedRectangle(cornerRadius: 2).fill(vg(K.woodHi, K.wood)).at(0, 0, 1, 1, s)
            RoundedRectangle(cornerRadius: 2).stroke(K.woodDeep, lineWidth: 1).at(0, 0, 1, 1, s)
            ForEach(0..<4, id: \.self) { i in
                Circle().fill(K.woodDeep).at(0.1 + CGFloat(i) * 0.25, 0.1, 0.05, 0.08, s)
            }
            // tongs
            Pth { p, u in p.move(to: u(0.12, 0.14)); p.addLine(to: u(0.07, 0.9)); p.move(to: u(0.12, 0.14)); p.addLine(to: u(0.2, 0.9)) }
                .stroke(K.iron, style: StrokeStyle(lineWidth: 2, lineCap: .round)).at(0, 0, 1, 1, s)
            // saw: wooden handle, toothed iron blade
            RoundedRectangle(cornerRadius: 2).fill(K.woodDeep).at(0.28, 0.16, 0.08, 0.2, s)
            Pth { p, u in
                p.move(to: u(0.3, 0.36)); p.addLine(to: u(0.36, 0.36))
                var y: CGFloat = 0.36
                while y < 0.86 { p.addLine(to: u(0.38, y + 0.04)); p.addLine(to: u(0.36, y + 0.08)); y += 0.08 }
                p.addLine(to: u(0.3, 0.9)); p.closeSubpath()
            }.fill(K.ironHi).at(0, 0, 1, 1, s)
            // dividers (a compass) for laying out circles
            Pth { p, u in p.move(to: u(0.6, 0.18)); p.addLine(to: u(0.52, 0.88)); p.move(to: u(0.6, 0.18)); p.addLine(to: u(0.7, 0.88)) }
                .stroke(K.bronze, style: StrokeStyle(lineWidth: 2.2, lineCap: .round)).at(0, 0, 1, 1, s)
            Circle().fill(K.bronzeHi).at(0.575, 0.13, 0.05, 0.1, s)
            // set square
            Pth.poly([(0.8, 0.2), (0.8, 0.86), (0.96, 0.86)]).stroke(K.bronze, lineWidth: 2).at(0, 0, 1, 1, s)
        }
    }
}

private struct HangingLamp: View {
    var body: some View {
        Art { s in
            // three chains to a bronze lamp
            Pth { p, u in p.move(to: u(0.5, 0)); p.addLine(to: u(0.5, 0.55)); p.addLine(to: u(0.15, 0.78)); p.move(to: u(0.5, 0.55)); p.addLine(to: u(0.85, 0.78)) }
                .stroke(K.bronzeDeep, lineWidth: 1).at(0, 0, 1, 1, s)
            Circle().fill(RadialGradient(colors: [K.fireMid.opacity(0.35), .clear], center: .center, startRadius: 0, endRadius: s.width * 0.9))
                .at(-0.5, 0.48, 2, 0.5, s)
            WingSprites(period: 2 * .pi, size: CGSize(width: 0.18, height: 0.12), pose: { _, t in
                let f = 0.85 + 0.15 * sin(t * 11) * sin(t * 3)
                return WingPose(0.87, 0.84 - 0.06 * f, sx: 1, sy: f)
            }) {
                FlameShape().fill(LinearGradient(colors: [K.fireEdge, K.fireMid, K.fireCore], startPoint: .top, endPoint: .bottom))
            }
            .at(0, 0, 1, 1, s)
            // lamp body: a boat-shaped bowl with a spout
            Pth { p, u in
                p.move(to: u(0.05, 0.8)); p.addQuadCurve(to: u(0.95, 0.84), control: u(0.5, 0.74))
                p.addQuadCurve(to: u(0.05, 0.8), control: u(0.4, 1.02))
            }.fill(vg(K.bronzeHi, K.bronzeDeep)).at(0, 0, 1, 1, s)
        }
    }
}

// MARK: - The items

private struct Forge: View {
    var chimney = true
    /// The fire's glow breathes (seamless over 2π s).
    private static func glow(_ t: Double) -> Double { 0.78 + 0.22 * sin(t * 3) * sin(t * 2 + 1) }
    private static let glowing = { (_: CGSize) in [AmbientTrack(keyPath: "opacity", period: 2 * .pi) { glow($0) }] }
    var body: some View {
        Art { s in
            if chimney {
                Rectangle().fill(vg(Color(hex: 0x7a6248), Color(hex: 0xb79b75))).at(0.37, -1.42, 0.26, 1.5, s)
            } else {
                Rectangle().fill(vg(Color(hex: 0x9a8060), Color(hex: 0xb79b75))).at(0.37, -0.02, 0.26, 0.1, s)
            }
            // hood
            Pth.poly([(0.06, 0.3), (0.94, 0.3), (0.64, 0.06), (0.36, 0.06)]).fill(vg(Color(hex: 0xa48764), Color(hex: 0xc7ab84))).at(0, 0, 1, 1, s)
            RoundedRectangle(cornerRadius: 1).fill(K.stoneDeep).at(0.03, 0.28, 0.94, 0.04, s)
            Ellipse().fill(RadialGradient(colors: [K.fireMid.opacity(0.5), .clear], center: .center, startRadius: 0, endRadius: s.width * 0.34))
                .frame(width: s.width * 0.84, height: s.height * 0.36).wingMotion(Self.glowing)
                .position(x: s.width * 0.5, y: s.height * 0.36)
            // brick hearth with a glowing ash pit
            Rectangle().fill(vg(K.brick, K.brickDeep)).at(0.05, 0.5, 0.9, 0.5, s)
            BrickLines(rows: 5, cols: 5).stroke(K.mortar.opacity(0.55), lineWidth: 1).at(0.05, 0.5, 0.9, 0.5, s)
            ArchShape().fill(K.soot).at(0.34, 0.7, 0.32, 0.3, s)
            ArchShape().fill(RadialGradient(colors: [K.fireMid.opacity(0.75), .clear], center: .bottom, startRadius: 0, endRadius: s.width * 0.18))
                .frame(width: s.width * 0.32, height: s.height * 0.3).wingMotion(Self.glowing)
                .position(x: s.width * 0.5, y: s.height * 0.85)
            // stone top, coal bed, fire
            RoundedRectangle(cornerRadius: 2).fill(vg(Color(hex: 0xcfc2a6), K.stoneDeep)).at(0.02, 0.46, 0.96, 0.07, s)
            Ellipse().fill(K.soot).at(0.18, 0.41, 0.56, 0.09, s)
            // glowing coals
            WingSprites(count: 7, period: 2 * .pi / 4, size: CGSize(width: 0.06, height: 0.045), pose: { i, t in
                WingPose(0.25 + Double(i) * 0.065, 0.4475 + (i % 2 == 0 ? 0 : 0.02), opacity: 0.55 + 0.45 * sin(t * 4 + Double(i) * 1.3))
            }) {
                Circle().fill(RadialGradient(colors: [K.fireMid, Color(hex: 0x8a2e14)], center: .top, startRadius: 0, endRadius: s.width * 0.04))
            }
            .at(0, 0, 1, 1, s)
            Fire(n: 3).at(0.26, 0.15, 0.4, 0.3, s)
            // sparks
            WingSprites(count: 4, period: 1 / 0.8, size: CGSize(width: 0.025, height: 0.025), pose: { i, t in
                let ph = (t * 0.8 + Double(i) * 0.25).truncatingRemainder(dividingBy: 1)
                return WingPose(0.4625 + 0.14 * sin(Double(i) * 2.3 + ph * 4), 0.3125 - 0.22 * ph, opacity: 1 - ph)
            }) {
                Circle().fill(K.fireCore)
            }
            .at(0, 0, 1, 1, s)
            // bellows, nozzle into the fire, pumping (Core Animation squeezes it)
            ZStack {
                Pth.poly([(0.97, 0.06), (0.28, 0.4), (0.28, 0.6), (0.97, 0.94)]).fill(vg(Color(hex: 0x8a5a36), Color(hex: 0x5e3b22)))
                Pth { p, u in p.move(to: u(0.97, 0.06)); p.addLine(to: u(0.28, 0.4)); p.move(to: u(0.97, 0.94)); p.addLine(to: u(0.28, 0.6)) }
                    .stroke(K.woodHi, style: StrokeStyle(lineWidth: 2, lineCap: .round))
            }
            .frame(width: s.width * 0.32, height: s.height * 0.17)
            .wingMotion { _ in [AmbientTrack(keyPath: "transform.scale.y", period: 2 * .pi / 2.2) { 1 - 0.12 * (1 + sin($0 * 2.2)) / 0.88 }] }
            .position(x: s.width * 0.84, y: s.height * 0.385)
            Pth.poly([(0.3, 0.4), (0, 0.5), (0.3, 0.6)]).fill(K.iron).at(0.6, 0.3, 0.14, 0.17, s)
        }
    }
}

private struct Anvil: View {
    var body: some View {
        Art { s in
            // the stump, rings on its top
            Rectangle().fill(hg(K.woodHi, K.woodDeep)).at(0.28, 0.66, 0.44, 0.32, s)
            Ellipse().fill(vg(K.woodHi, K.wood)).at(0.28, 0.62, 0.44, 0.08, s)
            Ellipse().fill(K.woodDeep.opacity(0.9)).at(0.27, 0.94, 0.46, 0.06, s)
            Pth { p, u in p.move(to: u(0.36, 0.7)); p.addLine(to: u(0.38, 0.96)); p.move(to: u(0.6, 0.72)); p.addLine(to: u(0.62, 0.95)) }
                .stroke(K.woodDeep.opacity(0.6), lineWidth: 1).at(0, 0, 1, 1, s)
            // the anvil: horn to the left, a heavy waist and foot
            Pth { p, u in
                p.move(to: u(0.06, 0.42))
                p.addQuadCurve(to: u(0.32, 0.36), control: u(0.16, 0.36))
                p.addLine(to: u(0.88, 0.36)); p.addLine(to: u(0.88, 0.46)); p.addLine(to: u(0.65, 0.48))
                p.addLine(to: u(0.6, 0.56)); p.addLine(to: u(0.72, 0.6)); p.addLine(to: u(0.72, 0.65))
                p.addLine(to: u(0.28, 0.65)); p.addLine(to: u(0.28, 0.6)); p.addLine(to: u(0.4, 0.56))
                p.addLine(to: u(0.36, 0.48))
                p.addQuadCurve(to: u(0.06, 0.42), control: u(0.2, 0.47))
                p.closeSubpath()
            }.fill(vg(K.ironHi, K.ironDeep)).at(0, 0, 1, 1, s)
            Rectangle().fill(Color.white.opacity(0.35)).at(0.32, 0.36, 0.56, 0.015, s)
            // a red-hot bar on the horn, cooling and glowing
            ZStack(alignment: .topLeading) {
                Capsule().fill(hg(K.fireEdge, K.fireCore)).at(0.12, 0.31, 0.34, 0.05, s)
                Capsule().fill(K.fireMid.opacity(0.3)).blur(radius: 2).at(0.1, 0.27, 0.38, 0.12, s)
            }
            .frame(width: s.width, height: s.height, alignment: .topLeading)
            .wingMotion { _ in [AmbientTrack(keyPath: "opacity", period: .pi) { 0.75 + 0.25 * sin($0 * 2) }] }
            // the hammer resting on the face
            Capsule().fill(hg(K.woodHi, K.wood)).frame(width: s.width * 0.46, height: s.width * 0.045)
                .rotationEffect(.degrees(-24)).position(x: s.width * 0.8, y: s.height * 0.24)
            RoundedRectangle(cornerRadius: 1.5).fill(hg(K.ironHi, K.iron)).frame(width: s.width * 0.1, height: s.width * 0.2)
                .rotationEffect(.degrees(-24)).position(x: s.width * 0.6, y: s.height * 0.3)
        }
    }
}

private struct PottersWheel: View {
    var body: some View {
        Art { s in
            // a finished jug waiting beside the wheel
            Rectangle().fill(hg(K.clayHi, K.clayDeep)).at(0.065, 0.72, 0.07, 0.12, s)
            Ellipse().fill(hg(K.clayHi, K.clayDeep)).at(0.0, 0.8, 0.2, 0.2, s)
            Capsule().fill(K.clayHi).at(0.05, 0.71, 0.1, 0.03, s)
            // heavy kick wheel below, turning
            Ellipse().fill(vg(K.woodHi, K.woodDeep)).at(0.16, 0.8, 0.7, 0.18, s)
            Rectangle().fill(K.woodDeep).at(0.16, 0.88, 0.7, 0.04, s)
            // spokes going round (Core Animation)
            WingSprites(count: 4, period: 2 * .pi / 2.4, size: CGSize(width: 0.02, height: 0.07), pose: { i, t in
                let a = t * 2.4 + Double(i) * .pi / 2
                return WingPose(0.51 + 0.3 * cos(a), 0.855, opacity: sin(a) > 0 ? 1 : 0.31)
            }) {
                Rectangle().fill(K.woodDeep.opacity(0.8))
            }
            .at(0, 0, 1, 1, s)
            // shaft and wheel head
            Rectangle().fill(hg(K.woodHi, K.woodDeep)).at(0.47, 0.52, 0.08, 0.32, s)
            Ellipse().fill(vg(K.woodHi, K.wood)).at(0.24, 0.48, 0.54, 0.09, s)
            Rectangle().fill(K.woodDeep).at(0.24, 0.52, 0.54, 0.03, s)
            // the wet clay pot, spinning (a sheen sliding round it)
            Pth { p, u in
                p.move(to: u(0.4, 0.2)); p.addLine(to: u(0.62, 0.2))
                p.addQuadCurve(to: u(0.6, 0.31), control: u(0.58, 0.25))
                p.addQuadCurve(to: u(0.6, 0.52), control: u(0.76, 0.44))
                p.addLine(to: u(0.42, 0.52))
                p.addQuadCurve(to: u(0.42, 0.31), control: u(0.26, 0.44))
                p.addQuadCurve(to: u(0.4, 0.2), control: u(0.44, 0.25))
                p.closeSubpath()
            }.fill(hg(Color(hex: 0xb8775a), Color(hex: 0x8a4e38))).at(0, 0, 1, 1, s)
            WingSprites(period: 2 * .pi / 5, size: CGSize(width: 0.03, height: 0.2), pose: { _, t in
                WingPose(0.395 + 0.22 * (0.5 + 0.5 * sin(t * 5)), 0.4)
            }) {
                Capsule().fill(Color.white.opacity(0.28))
            }
            .at(0, 0, 1, 1, s)
            Ellipse().fill(Color(hex: 0x6e3a28)).at(0.415, 0.19, 0.19, 0.035, s)
            Pth { p, u in for y in [0.36, 0.42, 0.47] as [CGFloat] { p.move(to: u(0.33, y)); p.addLine(to: u(0.69, y)) } }
                .stroke(Color(hex: 0x6e3a28).opacity(0.35), lineWidth: 0.8).at(0, 0, 1, 1, s)
                .mask(Rectangle().at(0.3, 0.3, 0.42, 0.22, s))
            // a bowl of water for wetting the hands
            Ellipse().fill(vg(K.clayHi, K.clayDeep)).at(0.8, 0.88, 0.2, 0.1, s)
            Ellipse().fill(K.water).at(0.82, 0.885, 0.16, 0.04, s)
        }
    }
}

private struct GlassFurnace: View {
    private static let glowing = { (_: CGSize) in
        [AmbientTrack(keyPath: "opacity", period: 2 * .pi) { 0.8 + 0.2 * sin($0 * 3) * sin($0 + 2) }]
    }
    var body: some View {
        Art { s in
            // flue with a shimmer of heat
            Rectangle().fill(vg(K.brickDeep, K.brick)).at(0.43, 0.02, 0.14, 0.16, s)
            WingSprites(count: 2, period: 1 / 0.4, size: CGSize(width: 0.26, height: 0.2), pose: { i, t in
                let ph = (t * 0.4 + Double(i) * 0.5).truncatingRemainder(dividingBy: 1)
                return WingPose(0.5 + 0.11 * ph, -0.02 - 0.31 * ph, scale: (0.16 + 0.1 * ph) / 0.26, opacity: 1 - ph)
            }) {
                Circle().fill(Color(hex: 0x8a7a6a).opacity(0.35))
            }
            .at(0, 0, 1, 1, s)
            // beehive dome of brick and clay
            Pth { p, u in
                p.move(to: u(0.08, 1.0)); p.addCurve(to: u(0.5, 0.14), control1: u(0.04, 0.5), control2: u(0.22, 0.14))
                p.addCurve(to: u(0.92, 1.0), control1: u(0.78, 0.14), control2: u(0.96, 0.5))
                p.closeSubpath()
            }.fill(LinearGradient(colors: [Color(hex: 0xc98a5e), K.brick, K.brickDeep], startPoint: .topLeading, endPoint: .bottomTrailing)).at(0, 0, 1, 1, s)
            Pth { p, u in for y in [0.34, 0.5, 0.66, 0.82] as [CGFloat] { p.move(to: u(0.05, y)); p.addQuadCurve(to: u(0.95, y), control: u(0.5, y - 0.06)) } }
                .stroke(K.mortar.opacity(0.4), lineWidth: 1).at(0, 0, 1, 1, s)
                .mask(Pth { p, u in
                    p.move(to: u(0.08, 1.0)); p.addCurve(to: u(0.5, 0.14), control1: u(0.04, 0.5), control2: u(0.22, 0.14))
                    p.addCurve(to: u(0.92, 1.0), control1: u(0.78, 0.14), control2: u(0.96, 0.5)); p.closeSubpath()
                }.at(0, 0, 1, 1, s))
            // the glory hole, white-hot
            Circle().fill(RadialGradient(colors: [K.fireMid.opacity(0.55), .clear], center: .center, startRadius: 0, endRadius: s.width * 0.3))
                .frame(width: s.width * 0.6, height: s.height * 0.6).wingMotion(Self.glowing)
                .position(x: s.width * 0.5, y: s.height * 0.6)
            Circle().fill(K.soot).at(0.33, 0.46, 0.34, 0.3, s)
            Circle().fill(RadialGradient(colors: [K.fireCore, K.fireMid, K.fireEdge], center: .center, startRadius: 0, endRadius: s.width * 0.14))
                .frame(width: s.width * 0.28, height: s.height * 0.24).wingMotion(Self.glowing)
                .position(x: s.width * 0.5, y: s.height * 0.61)
            Rectangle().fill(vg(K.stone, K.stoneDeep)).at(0.04, 0.92, 0.92, 0.08, s)
            // a blowpipe with a glowing gather of glass
            Capsule().fill(K.iron).frame(width: s.width * 0.6, height: s.width * 0.025)
                .rotationEffect(.degrees(-32)).position(x: s.width * 0.76, y: s.height * 0.43)
            Circle().fill(RadialGradient(colors: [K.fireCore, K.fireMid], center: .center, startRadius: 0, endRadius: s.width * 0.05)).at(0.47, 0.54, 0.1, 0.1, s)
            // finished glass at the foot: a flask and a beaker
            GlassFlask().at(0.0, 0.66, 0.2, 0.34, s)
            GlassBeaker().at(0.8, 0.76, 0.18, 0.24, s)
        }
    }
}

private struct GlassFlask: View {
    var body: some View {
        Art { s in
            Pth { p, u in
                p.move(to: u(0.4, 0)); p.addLine(to: u(0.6, 0)); p.addLine(to: u(0.6, 0.4))
                p.addQuadCurve(to: u(0.5, 1), control: u(1.15, 0.85)); p.addQuadCurve(to: u(0.4, 0.4), control: u(-0.15, 0.85))
                p.closeSubpath()
            }.fill(LinearGradient(colors: [K.glass.opacity(0.9), K.glassDeep.opacity(0.85)], startPoint: .leading, endPoint: .trailing)).at(0, 0, 1, 1, s)
            Capsule().fill(Color.white.opacity(0.55)).at(0.24, 0.55, 0.08, 0.25, s)
        }
    }
}

private struct GlassBeaker: View {
    var body: some View {
        Art { s in
            Pth.poly([(0.05, 0), (0.95, 0), (0.8, 1), (0.2, 1)]).fill(LinearGradient(colors: [Color(hex: 0x8fd3e6).opacity(0.85), Color(hex: 0x4b98b5).opacity(0.85)], startPoint: .leading, endPoint: .trailing)).at(0, 0, 1, 1, s)
            Ellipse().fill(Color.white.opacity(0.5)).at(0.05, -0.08, 0.9, 0.16, s)
            Capsule().fill(Color.white.opacity(0.55)).at(0.24, 0.2, 0.1, 0.6, s)
        }
    }
}

private struct WaterClock: View {
    /// One fill every 40 seconds: the water rises, the float lifts the pointer up the hours. At rest
    /// (t = 0) it stands 60 % through a fill, so a still cover shows its water.
    private static func level(_ t: Double) -> Double { 0.86 - 0.34 * (t / 40 + 0.6).truncatingRemainder(dividingBy: 1) }
    var body: some View {
        Art { s in
            // marble pillar ruled with the hours
            Rectangle().fill(hg(Fr.marble, Fr.marbleShade)).at(0.56, 0.1, 0.24, 0.84, s)
            Rectangle().fill(Fr.marbleShade).at(0.53, 0.07, 0.3, 0.04, s)
            Pth { p, u in for i in 0...11 { let y = 0.2 + CGFloat(i) * 0.05; p.move(to: u(0.6, y)); p.addLine(to: u(i % 3 == 0 ? 0.76 : 0.7, y)) } }
                .stroke(Color(hex: 0x8a6a22), lineWidth: 1).at(0, 0, 1, 1, s)
            // the receiving vessel, cut away to show its water
            RoundedRectangle(cornerRadius: 2).fill(Color(hex: 0xe8f1f0).opacity(0.75)).at(0.15, 0.42, 0.36, 0.5, s)
            WingSprites(period: 40, size: CGSize(width: 0.36, height: 0.4), fps: 5, pose: { _, t in
                let l = Self.level(t)
                return WingPose(0.33, (l + 0.92) / 2, sx: 1, sy: (0.92 - l) / 0.4)
            }) {
                Rectangle().fill(vg(K.water, K.waterDeep))
            }
            .at(0, 0, 1, 1, s)
            WingSprites(period: 40, size: CGSize(width: 0.36, height: 0.012), fps: 5, pose: { _, t in WingPose(0.33, Self.level(t) + 0.006) }) {
                Rectangle().fill(Color.white.opacity(0.5))
            }
            .at(0, 0, 1, 1, s)
            RoundedRectangle(cornerRadius: 2).stroke(K.bronze, lineWidth: 2).at(0.15, 0.42, 0.36, 0.5, s)
            Rectangle().fill(K.bronze).at(0.13, 0.42, 0.4, 0.025, s)
            // float, rod and gold pointer
            WingSprites(period: 40, size: CGSize(width: 0.37, height: 0.405), fps: 5, pose: { _, t in WingPose(0.405, Self.level(t) - 0.1975) }) {
                Art { b in
                    Capsule().fill(K.woodHi).at(0, 0.901, 0.595, 0.099, b)
                    Rectangle().fill(K.bronzeDeep).at(0.27, 0.074, 0.054, 0.84, b)
                    Pth.poly([(0, 0.2), (0.75, 0.2), (1, 0.5), (0.75, 0.8), (0, 0.8)]).fill(Fr.gold).at(0.27, 0, 0.73, 0.148, b)
                }
            }
            .at(0, 0, 1, 1, s)
            // the upper tank on its bracket, dripping
            Rectangle().fill(K.bronzeDeep).at(0.4, 0.17, 0.18, 0.025, s)
            Pth { p, u in p.move(to: u(0, 0)); p.addLine(to: u(1, 0)); p.addQuadCurve(to: u(0.5, 1), control: u(0.98, 0.95)); p.addQuadCurve(to: u(0, 0), control: u(0.02, 0.95)) }
                .fill(vg(K.bronzeHi, K.bronzeDeep)).at(0.06, 0.1, 0.34, 0.16, s)
            Ellipse().fill(K.water).at(0.08, 0.09, 0.3, 0.035, s)
            Rectangle().fill(K.bronzeDeep).at(0.215, 0.25, 0.03, 0.03, s)
            // a drop falling (56 drops to a fill)
            WingSprites(period: 40, size: CGSize(width: 0.04, height: 0.05), pose: { _, t in
                let d = (t * 1.4).truncatingRemainder(dividingBy: 1)
                return WingPose(0.23, 0.305 + (Self.level(t) - 0.3) * d * d)
            }) {
                FlameShape().fill(K.water)
            }
            .at(0, 0, 1, 1, s)
            // plinth
            Rectangle().fill(vg(Fr.marble, Fr.marbleShade)).at(0.1, 0.92, 0.76, 0.08, s)
        }
    }
}

private struct ArchimedesScrew: View {
    var body: some View {
        Art { s in
            // tub of water at the low end
            Rectangle().fill(hg(K.woodHi, K.woodDeep)).at(0.0, 0.8, 0.3, 0.2, s)
            Pth { p, u in for x in [0.25, 0.5, 0.75] as [CGFloat] { p.move(to: u(x, 0)); p.addLine(to: u(x, 1)) } }
                .stroke(K.woodDeep.opacity(0.6), lineWidth: 1).at(0.0, 0.8, 0.3, 0.2, s)
            Rectangle().fill(K.iron).at(0.0, 0.86, 0.3, 0.02, s)
            Ellipse().fill(vg(K.water, K.waterDeep)).at(0.0, 0.77, 0.3, 0.07, s)
            // trestle under the middle
            Pth { p, u in p.move(to: u(0.38, 1)); p.addLine(to: u(0.49, 0.58)); p.addLine(to: u(0.6, 1)) }
                .stroke(K.woodDeep, style: StrokeStyle(lineWidth: 3, lineCap: .round)).at(0, 0, 1, 1, s)
            // trough and post at the high end, water pouring in and running off
            Rectangle().fill(K.woodDeep).at(0.9, 0.36, 0.05, 0.64, s)
            Pth.poly([(0.74, 0.3), (1.0, 0.33), (1.0, 0.39), (0.76, 0.36)]).fill(vg(K.woodHi, K.wood)).at(0, 0, 1, 1, s)
            Capsule().fill(K.water)
                .frame(width: s.width * 0.035, height: s.height * 0.08)
                .wingMotion { _ in [AmbientTrack(keyPath: "opacity", period: 2 * .pi / 6) { 0.7 + 0.3 * sin($0 * 6) }] }
                .position(x: s.width * 0.8525, y: s.height * 0.31)
            Rectangle().fill(K.water.opacity(0.8)).at(0.78, 0.315, 0.22, 0.02, s)
            // the screw itself: a wooden drum wound with a helix, turning so the water climbs
            ScrewDrum().frame(width: s.width * 0.92, height: s.width * 0.2)
                .rotationEffect(.degrees(-36)).position(x: s.width * 0.47, y: s.height * 0.56)
            // crank at the top
            Pth { p, u in p.move(to: u(0.84, 0.29)); p.addLine(to: u(0.9, 0.2)); p.addLine(to: u(0.96, 0.22)) }
                .stroke(K.iron, style: StrokeStyle(lineWidth: 2.5, lineCap: .round, lineJoin: .round)).at(0, 0, 1, 1, s)
            Capsule().fill(K.woodHi).at(0.94, 0.16, 0.035, 0.08, s)
        }
    }
}

private struct ScrewDrum: View {
    var body: some View {
        ZStack {
            Capsule().fill(vg(K.woodHi, K.woodDeep))
            // the helix: its turns slide up the drum (Core Animation), one turn every 2.2 s
            ZStack {
                Pth { p, u in
                    for i in -2..<10 { let x = CGFloat(i) / 7; p.move(to: u(x + 0.06, 0)); p.addLine(to: u(x - 0.06, 1)) }
                }.stroke(K.water, lineWidth: 5)
                Pth { p, u in
                    for i in -2..<10 { let x = (CGFloat(i) + 0.5) / 7; p.move(to: u(x + 0.06, 0)); p.addLine(to: u(x - 0.06, 1)) }
                }.stroke(K.woodDeep, lineWidth: 3)
            }
            .wingMotion { s in
                [AmbientTrack(keyPath: "transform.translation.x", period: 1 / 0.45) { Double(s.width) / 7 * ($0 * 0.45).truncatingRemainder(dividingBy: 1) }]
            }
            HStack {
                ForEach(0..<3, id: \.self) { _ in Rectangle().fill(K.iron).frame(width: 3) }.frame(maxWidth: .infinity)
            }.padding(.horizontal, 14)
            Capsule().stroke(K.woodDeep, lineWidth: 1)
            VStack { Capsule().fill(Color.white.opacity(0.18)).frame(height: 3).padding(.horizontal, 10).padding(.top, 2); Spacer() }
        }
        .clipShape(Capsule())
    }
}

private struct SteamBall: View {
    var body: some View {
        Art { s in
            let a = 0.0           // the ball's turn, drawn once (Core Animation spins it)
            let cx: CGFloat = 0.5, cy: CGFloat = 0.3, r: CGFloat = 0.15
            // stone hearth with a fire under the boiler
            Rectangle().fill(vg(K.stone, K.stoneDeep)).at(0.12, 0.88, 0.76, 0.12, s)
            BrickLines(rows: 1, cols: 4).stroke(K.stoneDeep, lineWidth: 1).at(0.12, 0.88, 0.76, 0.12, s)
            Fire(n: 3).at(0.28, 0.7, 0.44, 0.2, s)
            // the bronze boiler on short legs
            Pth { p, u in p.move(to: u(0.3, 0.72)); p.addLine(to: u(0.26, 0.88)); p.move(to: u(0.7, 0.72)); p.addLine(to: u(0.74, 0.88)) }
                .stroke(K.bronzeDeep, style: StrokeStyle(lineWidth: 2.5, lineCap: .round)).at(0, 0, 1, 1, s)
            Pth { p, u in p.move(to: u(0.2, 0.52)); p.addLine(to: u(0.8, 0.52)); p.addQuadCurve(to: u(0.5, 0.8), control: u(0.84, 0.8)); p.addQuadCurve(to: u(0.2, 0.52), control: u(0.16, 0.8)) }
                .fill(LinearGradient(colors: [K.bronzeHi, K.bronze, K.bronzeDeep], startPoint: .topLeading, endPoint: .bottomTrailing)).at(0, 0, 1, 1, s)
            Capsule().fill(vg(K.bronzeHi, K.bronze)).at(0.17, 0.5, 0.66, 0.05, s)
            // the steam pipe up to the ball's pivot
            Rectangle().fill(hg(K.bronzeHi, K.bronzeDeep)).at(0.47, cy, 0.06, 0.21, s)
            // the ball
            Circle().fill(RadialGradient(colors: [K.bronzeHi, K.bronze, K.bronzeDeep], center: UnitPoint(x: 0.35, y: 0.32), startRadius: 0, endRadius: s.width * 0.18))
                .at(cx - r, cy - r, 2 * r, 2 * r, s)
            // seams, nozzles and steam, all turning with it
            ZStack(alignment: .topLeading) {
            Pth { p, u in
                for k in 0..<2 {
                    let b = a + Double(k) * .pi / 2
                    p.move(to: u(cx + r * 0.95 * CGFloat(cos(b)), cy + r * 0.95 * CGFloat(sin(b))))
                    p.addLine(to: u(cx - r * 0.95 * CGFloat(cos(b)), cy - r * 0.95 * CGFloat(sin(b))))
                }
            }.stroke(K.bronzeDeep.opacity(0.45), lineWidth: 1).at(0, 0, 1, 1, s)
            // two bent nozzles, puffing steam backward as it spins
            ForEach(0..<2, id: \.self) { k in
                let b = a + Double(k) * .pi
                let ux = CGFloat(cos(b)), uy = CGFloat(sin(b))
                let tx = CGFloat(-sin(b)), ty = CGFloat(cos(b))   // direction of travel
                let base = (cx + ux * r * 0.9, cy + uy * r * 0.9)
                let elbow = (cx + ux * r * 1.4, cy + uy * r * 1.4)
                let tip = (elbow.0 - tx * 0.07, elbow.1 - ty * 0.07)
                Pth { p, u in p.move(to: u(base.0, base.1)); p.addLine(to: u(elbow.0, elbow.1)); p.addLine(to: u(tip.0, tip.1)) }
                    .stroke(K.bronzeDeep, style: StrokeStyle(lineWidth: s.width * 0.04, lineCap: .round, lineJoin: .round)).at(0, 0, 1, 1, s)
                Pth { p, u in p.move(to: u(base.0, base.1)); p.addLine(to: u(elbow.0, elbow.1)); p.addLine(to: u(tip.0, tip.1)) }
                    .stroke(K.bronzeHi, style: StrokeStyle(lineWidth: s.width * 0.015, lineCap: .round, lineJoin: .round)).at(0, 0, 1, 1, s)
                ForEach(0..<4, id: \.self) { j in
                    let fj = CGFloat(j)
                    let back = b - Double(j) * 0.45 - 0.25
                    let rr = r * (1.55 + fj * 0.14)
                    let sz = 0.07 + fj * 0.03
                    Circle().fill(Color.white.opacity(0.75 - Double(j) * 0.17))
                        .at(cx + rr * CGFloat(cos(back)) - sz / 2, cy + rr * CGFloat(sin(back)) - sz / 2, sz, sz, s)
                }
            }
            }
            .frame(width: s.width, height: s.height, alignment: .topLeading)
            .wingMotion(anchor: UnitPoint(x: cx, y: cy)) { _ in
                [AmbientTrack(keyPath: "transform.rotation.z", period: 2 * .pi / 2.6) { $0 * 2.6 }]
            }
            Circle().fill(K.bronzeDeep).at(cx - 0.025, cy - 0.025, 0.05, 0.05, s)
        }
    }
}

private struct HerbTrough: View {
    var body: some View {
        Art { s in
            // soil
            Ellipse().fill(Color(hex: 0x5a3e28)).at(0.06, 0.6, 0.88, 0.08, s)
            // mint: broad bright leaves
            ForEach(0..<16, id: \.self) { i in
                let ang = Double(i) * 2.39996, rr = sqrt(Double(i) / 16)
                let x = 0.22 + 0.15 * CGFloat(rr * cos(ang)), y = 0.47 + 0.14 * CGFloat(rr * sin(ang))
                Ellipse().fill(vg(i % 3 == 0 ? Color(hex: 0x9fd06a) : Color(hex: 0x79b44e), Color(hex: 0x4f8a34)))
                    .overlay(Capsule().fill(Color(hex: 0x3f7a2c).opacity(0.55)).frame(width: 0.8).padding(.vertical, 1))
                    .frame(width: s.width * 0.075, height: s.width * 0.1)
                    .rotationEffect(.degrees(Double(i) * 47))
                    .position(x: x * s.width, y: y * s.height)
            }
            // rosemary: tall needled stems with pale blue flowers
            Pth { p, u in
                for i in 0..<5 {
                    let x0: CGFloat = 0.5, top = 0.08 + CGFloat(i % 2) * 0.08
                    let x1 = 0.38 + CGFloat(i) * 0.06
                    p.move(to: u(x0, 0.64)); p.addLine(to: u(x1, top))
                    var k: CGFloat = 0.1
                    while k < 0.95 {
                        let x = x0 + (x1 - x0) * k, y = 0.64 + (top - 0.64) * k
                        p.move(to: u(x, y)); p.addLine(to: u(x - 0.035, y - 0.03))
                        p.move(to: u(x, y)); p.addLine(to: u(x + 0.035, y - 0.03))
                        k += 0.1
                    }
                }
            }.stroke(Color(hex: 0x3f6a44), style: StrokeStyle(lineWidth: 1.4, lineCap: .round)).at(0, 0, 1, 1, s)
            ForEach(0..<5, id: \.self) { i in
                Circle().fill(Color(hex: 0xa9c4ee)).at(0.4 + CGFloat(i) * 0.05, 0.2 + CGFloat((i * 7) % 5) * 0.06, 0.035, 0.035, s)
            }
            // thyme: a low cushion of tiny leaves and pink-purple flowers
            ForEach(0..<30, id: \.self) { i in
                let ang = Double(i) * 2.39996, rr = sqrt(Double(i) / 30)
                let x = 0.79 + 0.14 * CGFloat(rr * cos(ang)), y = 0.5 + 0.12 * CGFloat(rr * sin(ang))
                Circle().fill(i % 3 == 0 ? Color(hex: 0x5f7d3d) : Color(hex: 0x7f9d56)).at(x - 0.03, y - 0.03, 0.06, 0.06, s)
            }
            ForEach(0..<8, id: \.self) { i in
                let ang = Double(i) * 2.2 + 0.5
                Circle().fill(Color(hex: 0xc996d6)).at(0.775 + 0.11 * CGFloat(cos(ang)), 0.46 + 0.08 * CGFloat(sin(ang)), 0.035, 0.035, s)
            }
            // terracotta trough with a raised garland
            Pth.poly([(0.04, 0.66), (0.96, 0.66), (0.9, 1), (0.1, 1)]).fill(vg(K.clayHi, K.clay)).at(0, 0, 1, 1, s)
            RoundedRectangle(cornerRadius: 1.5).fill(vg(Color(hex: 0xe39563), K.clayHi)).at(0.02, 0.62, 0.96, 0.07, s)
            Pth { p, u in
                p.move(to: u(0.14, 0.76))
                for i in 0..<4 { let x = 0.14 + CGFloat(i) * 0.18; p.addQuadCurve(to: u(x + 0.18, 0.76), control: u(x + 0.09, 0.9)) }
            }.stroke(Color(hex: 0xe8a070), lineWidth: 1.5).at(0, 0, 1, 1, s)
            ForEach(0..<5, id: \.self) { i in Circle().fill(Color(hex: 0xe8a070)).at(0.125 + CGFloat(i) * 0.18, 0.745, 0.03, 0.03, s) }
        }
    }
}
