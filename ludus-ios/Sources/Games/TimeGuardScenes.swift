import SwiftUI

// MARK: - Time Guard scenes (Forum · History)
//
// Each era is a hidden-object picture painted in code (a Canvas): a Roman street with a
// thermopolium counter, a Roman dining room, the Nile under the pyramids, a castle's great hall, a
// frontier street, a 1950s diner and an Ice-Age cave. Every scene lists SLOTS — on a counter or
// table, hung on a wall, in a local's hand, on the ground, on the water, in the sky — and the round
// generator puts each thing in a slot that suits it (a horse on the street, a phone in a hand, a
// plane in the sky), so the intruder has to be FOUND in the picture rather than picked from a grid.
// Things whose emoji look wrong for the time (🏺's Greek key in Egypt, a modern ⛵️) are drawn
// instead: a plain Roman amphora, a painted Egyptian jar, a papyrus reed boat, a legionary's
// scutum, a clay oil lamp, an aureus, a laurel wreath, a lyre, an ankh, a frontier lantern.

enum TGEra: CaseIterable { case rome, feast, egypt, castle, west, diner, cave }

/// Where a thing can sit. A ground slot also takes small things; a hand or table slot is `small`.
enum TGPlace { case small, ground, wall, sky, water }

struct TGSlot {
    let x: CGFloat, y: CGFloat        // unit position in the scene (ignored for hand slots)
    let kind: TGPlace
    var hand: Int? = nil              // the local (index) holding it
    var shadow: Bool { kind == .ground || (kind == .small && hand == nil) }
}

/// A local standing in the scene (unit position of the figure's centre).
struct TGLocal { let x: CGFloat; let y: CGFloat; let folk: TGFolk; let side: CGFloat }

struct TGFolk { let hat: ForumPerson.Hat; let tunic: UInt; let skin: UInt; let beard: Bool }

struct TGSceneDef {
    let era: TGEra
    let title: String
    let when: String
    let things: [String]              // right-time things (emoji, or "#drawn" keys)
    let locals: [TGLocal]
    let slots: [TGSlot]
    let top: UInt, bottom: UInt       // backdrop colours above / below the play area
}

let tgPersonSize: CGFloat = 96

/// Where a thing goes; anything not listed is small (table, shelf, hand).
func tgPlace(_ key: String) -> TGPlace {
    switch key {
    case "✈️", "🚁", "🚀": return .sky
    case "🐊", "🦆", "#reedBoat": return .water
    case "🐎", "🐐", "🐄", "🐖", "🐕", "🦬", "🦣", "🐻", "🦌", "🐺", "🚗", "🚲", "🚂", "🛹", "🚦", "🌵", "🪨", "🛞", "🦃":
        return .ground
    case "🛡️", "#scutum", "⚔️", "🏹", "🪓", "🔔", "💡", "#wreath", "#lyre", "#lantern", "🗝️", "🕰️": return .wall
    default: return .small
    }
}

func tgFits(_ key: String, _ slot: TGSlot) -> Bool {
    let p = tgPlace(key)
    switch slot.kind {
    case .ground: return p == .ground || p == .small
    case .small: return p == .small
    default: return p == slot.kind
    }
}

private func hand(_ i: Int) -> TGSlot { TGSlot(x: 0, y: 0, kind: .small, hand: i) }

let tgScenes: [TGSceneDef] = [
    TGSceneDef(era: .rome, title: "Roman Street", when: "About 2,000 years ago",
               things: ["#amphora", "#scutum", "⚔️", "🐎", "🌿", "📜", "#oilLamp", "🎲", "🐐", "🐓", "#coin", "#wreath", "🍇", "🍞"],
               locals: [TGLocal(x: 0.56, y: 0.70, folk: TGFolk(hat: .laurel, tunic: 0xf2ead8, skin: 0xe8b88e, beard: false), side: 1),
                        TGLocal(x: 0.86, y: 0.71, folk: TGFolk(hat: .helmet, tunic: 0xa82820, skin: 0xf0c49a, beard: true), side: -1)],
               slots: [TGSlot(x: 0.12, y: 0.555, kind: .small), TGSlot(x: 0.30, y: 0.555, kind: .small),
                       TGSlot(x: 0.69, y: 0.36, kind: .wall), TGSlot(x: 0.93, y: 0.40, kind: .wall),
                       TGSlot(x: 0.16, y: 0.80, kind: .ground), TGSlot(x: 0.40, y: 0.80, kind: .ground), TGSlot(x: 0.70, y: 0.81, kind: .ground),
                       TGSlot(x: 0.27, y: 0.23, kind: .sky), hand(0), hand(1)],
               top: 0x7fb6e0, bottom: 0xa49a84),
    TGSceneDef(era: .feast, title: "Roman Feast", when: "About 2,000 years ago",
               things: ["🍇", "🫒", "🍞", "🧀", "🍯", "🐟", "🍎", "🍐", "🥚", "#amphora", "#oilLamp", "🍗", "#lyre", "#wreath"],
               locals: [TGLocal(x: 0.15, y: 0.60, folk: TGFolk(hat: .laurel, tunic: 0xf2ead8, skin: 0xe8b88e, beard: false), side: 1),
                        TGLocal(x: 0.85, y: 0.60, folk: TGFolk(hat: .hair(0x3a2412), tunic: 0x4f7fb0, skin: 0xd9a27a, beard: false), side: -1)],
               slots: [TGSlot(x: 0.37, y: 0.635, kind: .small), TGSlot(x: 0.50, y: 0.615, kind: .small), TGSlot(x: 0.63, y: 0.635, kind: .small),
                       TGSlot(x: 0.20, y: 0.34, kind: .wall), TGSlot(x: 0.80, y: 0.34, kind: .wall),
                       TGSlot(x: 0.16, y: 0.80, kind: .ground), TGSlot(x: 0.50, y: 0.81, kind: .ground), TGSlot(x: 0.84, y: 0.80, kind: .ground),
                       TGSlot(x: 0.50, y: 0.30, kind: .sky), hand(0), hand(1)],
               top: 0x8e2f25, bottom: 0xd9ccb0),
    TGSceneDef(era: .egypt, title: "Pharaoh's Egypt", when: "Over 3,000 years ago",
               things: ["🐈", "🐊", "🪲", "🌾", "🍞", "🧅", "🐟", "🦆", "🐄", "#egyptJar", "🐍", "#reedBoat", "#ankh", "📜"],
               locals: [TGLocal(x: 0.20, y: 0.71, folk: TGFolk(hat: .hair(0x1a1410), tunic: 0xf4eedc, skin: 0xb07a4e, beard: false), side: 1),
                        TGLocal(x: 0.80, y: 0.72, folk: TGFolk(hat: .hair(0x1a1410), tunic: 0x3f8fb0, skin: 0xa86f44, beard: false), side: -1)],
               slots: [TGSlot(x: 0.40, y: 0.655, kind: .small), TGSlot(x: 0.58, y: 0.655, kind: .small),
                       TGSlot(x: 0.885, y: 0.33, kind: .wall), TGSlot(x: 0.885, y: 0.47, kind: .wall),
                       TGSlot(x: 0.30, y: 0.52, kind: .water), TGSlot(x: 0.60, y: 0.53, kind: .water),
                       TGSlot(x: 0.14, y: 0.81, kind: .ground), TGSlot(x: 0.48, y: 0.80, kind: .ground), TGSlot(x: 0.86, y: 0.81, kind: .ground),
                       TGSlot(x: 0.20, y: 0.23, kind: .sky), hand(0), hand(1)],
               top: 0xf2a541, bottom: 0xd9b46a),
    TGSceneDef(era: .castle, title: "Knight's Castle", when: "About 700 years ago",
               things: ["👑", "🛡️", "⚔️", "🐎", "🏹", "🍗", "🍞", "🧀", "🍎", "🕯️", "🪓", "🗝️", "🐕", "🪶", "📜", "🐖"],
               locals: [TGLocal(x: 0.13, y: 0.76, folk: TGFolk(hat: .helmet, tunic: 0x6b7a8a, skin: 0xf0c49a, beard: true), side: 1),
                        TGLocal(x: 0.87, y: 0.76, folk: TGFolk(hat: .hood, tunic: 0x6b5a8a, skin: 0xe8b88e, beard: false), side: -1)],
               slots: [TGSlot(x: 0.27, y: 0.625, kind: .small), TGSlot(x: 0.50, y: 0.625, kind: .small), TGSlot(x: 0.73, y: 0.625, kind: .small),
                       TGSlot(x: 0.28, y: 0.42, kind: .wall), TGSlot(x: 0.72, y: 0.42, kind: .wall),
                       TGSlot(x: 0.37, y: 0.81, kind: .ground), TGSlot(x: 0.63, y: 0.81, kind: .ground),
                       TGSlot(x: 0.50, y: 0.29, kind: .sky), hand(0), hand(1)],
               top: 0x5e5a56, bottom: 0x6e665c),
    TGSceneDef(era: .west, title: "Wild West Town", when: "About 150 years ago",
               things: ["🐎", "🌵", "🦬", "🪕", "🎻", "🚂", "🪓", "🎩", "⛏️", "🥾", "🐄", "🌽", "🥔", "🔔", "#lantern"],
               locals: [TGLocal(x: 0.34, y: 0.72, folk: TGFolk(hat: .sunHat, tunic: 0x8a4a2a, skin: 0xe8b88e, beard: true), side: -1),
                        TGLocal(x: 0.66, y: 0.73, folk: TGFolk(hat: .hair(0x8a5a2a), tunic: 0x4f7fb0, skin: 0xf0c49a, beard: false), side: 1)],
               slots: [TGSlot(x: 0.505, y: 0.585, kind: .small), TGSlot(x: 0.925, y: 0.6, kind: .small),
                       TGSlot(x: 0.25, y: 0.37, kind: .wall), TGSlot(x: 0.79, y: 0.37, kind: .wall),
                       TGSlot(x: 0.14, y: 0.81, kind: .ground), TGSlot(x: 0.50, y: 0.81, kind: .ground), TGSlot(x: 0.86, y: 0.81, kind: .ground),
                       TGSlot(x: 0.62, y: 0.22, kind: .sky), hand(0), hand(1)],
               top: 0xe8743b, bottom: 0xa25a2e),
    TGSceneDef(era: .diner, title: "1950s Diner", when: "About 70 years ago",
               things: ["🍔", "🍟", "🥤", "🍦", "🥧", "☕️", "📻", "🚗", "📺", "🍒", "🌭", "🥛", "🍩", "📰", "🕰️"],
               locals: [TGLocal(x: 0.20, y: 0.75, folk: TGFolk(hat: .hair(0x2a1a10), tunic: 0xe0684f, skin: 0xf0c49a, beard: false), side: 1),
                        TGLocal(x: 0.66, y: 0.75, folk: TGFolk(hat: .hair(0xd9a441), tunic: 0x4f9fd0, skin: 0xe8b88e, beard: false), side: -1)],
               slots: [TGSlot(x: 0.14, y: 0.575, kind: .small), TGSlot(x: 0.40, y: 0.575, kind: .small), TGSlot(x: 0.64, y: 0.575, kind: .small),
                       TGSlot(x: 0.62, y: 0.40, kind: .wall), TGSlot(x: 0.82, y: 0.40, kind: .wall),
                       TGSlot(x: 0.42, y: 0.81, kind: .ground), TGSlot(x: 0.88, y: 0.81, kind: .ground),
                       TGSlot(x: 0.94, y: 0.375, kind: .small), TGSlot(x: 0.25, y: 0.31, kind: .sky), hand(0), hand(1)],
               top: 0x8fd3c7, bottom: 0x2a2a2a),
    TGSceneDef(era: .cave, title: "Ice Age Cave", when: "Over 12,000 years ago",
               things: ["🦣", "🪨", "🦴", "🐺", "🦌", "🐻", "🍄", "🫐", "🐟", "🪶", "🐚"],
               locals: [TGLocal(x: 0.33, y: 0.72, folk: TGFolk(hat: .hair(0x3a2412), tunic: 0x9a7a5a, skin: 0xd9a27a, beard: true), side: -1),
                        TGLocal(x: 0.68, y: 0.72, folk: TGFolk(hat: .hair(0x5a3a22), tunic: 0x8a6a4a, skin: 0xe0b088, beard: false), side: 1)],
               slots: [TGSlot(x: 0.07, y: 0.585, kind: .small), TGSlot(x: 0.19, y: 0.59, kind: .small), TGSlot(x: 0.31, y: 0.60, kind: .small),
                       TGSlot(x: 0.62, y: 0.40, kind: .wall), TGSlot(x: 0.88, y: 0.45, kind: .wall),
                       TGSlot(x: 0.14, y: 0.81, kind: .ground), TGSlot(x: 0.86, y: 0.81, kind: .ground), TGSlot(x: 0.88, y: 0.64, kind: .ground),
                       TGSlot(x: 0.20, y: 0.31, kind: .sky), hand(0), hand(1)],
               top: 0x1d120c, bottom: 0x3b2516),
]

func tgScene(_ e: TGEra) -> TGSceneDef { tgScenes.first { $0.era == e }! }

/// Scene position of a slot (hand slots follow their local).
func tgSlotPoint(_ s: TGSlot, scene: TGSceneDef, size: CGSize) -> CGPoint {
    if let h = s.hand, h < scene.locals.count {
        let l = scene.locals[h]
        let k = tgPersonSize / 100
        return CGPoint(x: l.x * size.width + l.side * 30 * k, y: l.y * size.height + 22 * k)
    }
    return CGPoint(x: s.x * size.width, y: s.y * size.height)
}

// MARK: Painted scenes

struct TGScenePainting: View {
    let era: TGEra

    var body: some View {
        Canvas { ctx, size in
            let p = TGPainter(ctx: ctx, w: size.width, h: size.height)
            switch era {
            case .rome: p.rome()
            case .feast: p.feast()
            case .egypt: p.egypt()
            case .castle: p.castle()
            case .west: p.west()
            case .diner: p.diner()
            case .cave: p.cave()
            }
        }
    }
}

/// Little drawing helpers in unit coordinates.
private struct TGPainter {
    let ctx: GraphicsContext
    let w: CGFloat, h: CGFloat

    func r(_ x: CGFloat, _ y: CGFloat, _ rw: CGFloat, _ rh: CGFloat) -> CGRect { CGRect(x: x * w, y: y * h, width: rw * w, height: rh * h) }
    func pt(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: x * w, y: y * h) }
    func c(_ hex: UInt, _ o: Double = 1) -> GraphicsContext.Shading { .color(Color(hex: hex).opacity(o)) }

    func rect(_ x: CGFloat, _ y: CGFloat, _ rw: CGFloat, _ rh: CGFloat, _ hex: UInt, _ o: Double = 1, corner: CGFloat = 0) {
        ctx.fill(Path(roundedRect: r(x, y, rw, rh), cornerRadius: corner), with: c(hex, o))
    }
    func vgrad(_ x: CGFloat, _ y: CGFloat, _ rw: CGFloat, _ rh: CGFloat, _ a: UInt, _ b: UInt) {
        let rr = r(x, y, rw, rh)
        ctx.fill(Path(rr), with: .linearGradient(Gradient(colors: [Color(hex: a), Color(hex: b)]),
                                                 startPoint: CGPoint(x: rr.midX, y: rr.minY), endPoint: CGPoint(x: rr.midX, y: rr.maxY)))
    }
    func oval(_ x: CGFloat, _ y: CGFloat, _ rw: CGFloat, _ rh: CGFloat, _ hex: UInt, _ o: Double = 1) {
        ctx.fill(Path(ellipseIn: r(x, y, rw, rh)), with: c(hex, o))
    }
    func poly(_ pts: [(CGFloat, CGFloat)], _ hex: UInt, _ o: Double = 1) {
        var p = Path(); p.addLines(pts.map { pt($0.0, $0.1) }); p.closeSubpath()
        ctx.fill(p, with: c(hex, o))
    }
    func line(_ a: (CGFloat, CGFloat), _ b: (CGFloat, CGFloat), _ hex: UInt, _ lw: CGFloat, _ o: Double = 1) {
        var p = Path(); p.move(to: pt(a.0, a.1)); p.addLine(to: pt(b.0, b.1))
        ctx.stroke(p, with: c(hex, o), style: StrokeStyle(lineWidth: lw, lineCap: .round))
    }
    func glow(_ x: CGFloat, _ y: CGFloat, _ radius: CGFloat, _ hex: UInt, _ o: Double) {
        let center = pt(x, y)
        ctx.fill(Path(ellipseIn: CGRect(x: center.x - radius * w, y: center.y - radius * w, width: radius * w * 2, height: radius * w * 2)),
                 with: .radialGradient(Gradient(colors: [Color(hex: hex).opacity(o), .clear]), center: center, startRadius: 0, endRadius: radius * w))
    }

    // MARK: Roman street — a thermopolium (street-food bar) on the left, a house on the right.
    func rome() {
        vgrad(0, 0, 1, 0.68, 0x7fb6e0, 0xf3d9a8)
        oval(0.70, 0.02, 0.2, 0.09, 0xffffff, 0.5)
        // A temple on the hill beyond.
        oval(0.30, 0.40, 0.6, 0.12, 0x9cbf7a)
        poly([(0.42, 0.26), (0.64, 0.26), (0.53, 0.215)], 0xefe4cc, 0.85)
        for i in 0..<5 { rect(0.435 + CGFloat(i) * 0.044, 0.265, 0.016, 0.13, 0xf4ecda, 0.85) }
        rect(0.42, 0.39, 0.22, 0.02, 0xe2d4b6, 0.85)
        // Thermopolium: ochre wall, red tile roof edge, a striped awning and the marble counter.
        rect(0, 0.30, 0.47, 0.38, 0xd89a5a)
        rect(0, 0.285, 0.49, 0.03, 0xa8452e)
        for i in 0..<9 { oval(CGFloat(i) * 0.055, 0.275, 0.05, 0.03, 0xb85238) }
        rect(0.06, 0.33, 0.08, 0.06, 0x5a3a22); rect(0.30, 0.33, 0.08, 0.06, 0x5a3a22)
        rect(0.02, 0.44, 0.43, 0.24, 0x4a2c18)                       // the open shop front
        for i in 0..<8 { rect(0.02 + CGFloat(i) * 0.054, 0.41, 0.054, 0.04, i.isMultiple(of: 2) ? 0xc0392b : 0xf3e3c0) }
        poly([(0.02, 0.45), (0.45, 0.45), (0.47, 0.47), (0.0, 0.47)], 0x8a2a1a, 0.6)
        for i in 0..<3 { oval(0.06 + CGFloat(i) * 0.12, 0.47, 0.06, 0.03, 0xc07040) }   // jars on the shelf
        rect(0.0, 0.575, 0.46, 0.022, 0xefe8da)                        // marble counter top
        rect(0.0, 0.597, 0.44, 0.09, 0xb5493a)
        for i in 0..<3 { rect(0.03 + CGFloat(i) * 0.14, 0.61, 0.1, 0.055, 0xe8b04a, 0.55, corner: 3) }
        // House: plaster wall, red dado, a doorway, a painted sign.
        rect(0.58, 0.27, 0.42, 0.41, 0xe8c9a0)
        rect(0.58, 0.60, 0.42, 0.08, 0xa83a2a)
        rect(0.58, 0.255, 0.42, 0.025, 0xa8452e)
        rect(0.755, 0.46, 0.1, 0.22, 0x4a2c18, corner: 4)
        oval(0.755, 0.43, 0.1, 0.07, 0x4a2c18)
        rect(0.6, 0.29, 0.18, 0.03, 0x8a2a1a, 0.8, corner: 2)
        // Paved road with big polygon stones, a kerb and stepping stones.
        rect(0, 0.68, 1, 0.32, 0xa49a84)
        rect(0, 0.675, 1, 0.02, 0xd8cfba)
        for row in 0..<4 {
            for col in 0..<6 {
                let x = CGFloat(col) * 0.18 + (row.isMultiple(of: 2) ? 0 : 0.09) - 0.04
                let y = 0.71 + CGFloat(row) * 0.075
                poly([(x, y), (x + 0.15, y + 0.005), (x + 0.16, y + 0.06), (x + 0.01, y + 0.065)], row % 3 == 0 ? 0xb8ae98 : 0xaea48e)
            }
        }
        for i in 0..<3 { oval(0.52 + CGFloat(i) * 0.09, 0.76, 0.07, 0.035, 0xd8cfba) }
    }

    // MARK: Roman feast — a dining room: red walls, yellow panels, a doorway to the garden.
    func feast() {
        rect(0, 0, 1, 0.62, 0x9a3324)
        // Doorway onto the garden (sky + a tree).
        rect(0.40, 0.17, 0.2, 0.39, 0x7fb6e0)
        oval(0.40, 0.42, 0.2, 0.16, 0x5f8f3e)
        rect(0.385, 0.16, 0.23, 0.02, 0xe8b04a); rect(0.385, 0.16, 0.015, 0.4, 0xe8b04a); rect(0.6, 0.16, 0.015, 0.4, 0xe8b04a)
        // Panels with garlands.
        for x in [0.06, 0.70] as [CGFloat] {
            rect(x, 0.22, 0.24, 0.24, 0x6e2219, 0.6)
            ctx.stroke(Path(r(x, 0.22, 0.24, 0.24)), with: c(0xe8b04a, 0.8), lineWidth: 3)
            var g = Path(); g.move(to: pt(x, 0.22)); g.addQuadCurve(to: pt(x + 0.24, 0.22), control: pt(x + 0.12, 0.29))
            ctx.stroke(g, with: c(0x5f9e3a), style: StrokeStyle(lineWidth: 6, lineCap: .round))
        }
        rect(0, 0.52, 1, 0.1, 0x231410)                               // black dado
        rect(0, 0.515, 1, 0.008, 0xe8b04a)
        // Mosaic floor with a border.
        rect(0, 0.62, 1, 0.38, 0xd9ccb0)
        ctx.stroke(Path(r(0.04, 0.70, 0.92, 0.26)), with: c(0x2a1a10, 0.7), lineWidth: 4)
        for i in 0..<12 { rect(0.06 + CGFloat(i) * 0.075, 0.72, 0.02, 0.02, 0x2a1a10, 0.6) }
        // Couches (lecti) left and right with cushions; the round table in the middle.
        for x in [0.0, 0.70] as [CGFloat] {
            rect(x, 0.60, 0.30, 0.07, 0x6a3a1e, corner: 6)
            rect(x + 0.01, 0.585, 0.28, 0.035, 0xc98a2a, corner: 8)
            oval(x + (x == 0 ? 0.01 : 0.19), 0.57, 0.10, 0.03, 0x4f7fb0)
        }
        oval(0.28, 0.635, 0.44, 0.05, 0x4a2a14)
        oval(0.28, 0.625, 0.44, 0.05, 0x8a5a30)
        rect(0.48, 0.66, 0.04, 0.08, 0x4a2a14)
        oval(0.42, 0.73, 0.16, 0.02, 0x000000, 0.2)
    }

    // MARK: Egypt — the Nile, pyramids beyond, a temple wall with painted glyphs, an offering table.
    func egypt() {
        vgrad(0, 0, 1, 0.5, 0xf2a541, 0xfbe3a0)
        oval(0.70, 0.08, 0.14, 0.065, 0xfff3c4)
        poly([(0.04, 0.47), (0.24, 0.26), (0.44, 0.47)], 0xd9a95b)
        poly([(0.24, 0.26), (0.44, 0.47), (0.30, 0.47)], 0xb98a44)
        poly([(0.40, 0.47), (0.53, 0.33), (0.66, 0.47)], 0xcf9d50)
        // Palms.
        for (x, s) in [(0.06, 1.0), (0.64, 0.8)] as [(CGFloat, CGFloat)] {
            line((x, 0.48), (x + 0.02, 0.48 - 0.14 * s), 0x7a5a2a, 5)
            for a in stride(from: -2.6, through: -0.5, by: 0.52) {
                line((x + 0.02, 0.48 - 0.14 * s), (x + 0.02 + 0.08 * s * CGFloat(cos(a)), 0.48 - 0.14 * s + 0.05 * s * CGFloat(sin(a)) + 0.03), 0x3f7a2a, 5)
            }
        }
        // The Nile and its reeds.
        rect(0, 0.47, 1, 0.11, 0x3f8fb0)
        for i in 0..<6 { rect(CGFloat(i) * 0.18, 0.50 + CGFloat(i % 2) * 0.03, 0.1, 0.005, 0xbfe4f2, 0.7) }
        for x in [0.02, 0.12, 0.82, 0.9] as [CGFloat] {
            for k in 0..<3 { line((x + CGFloat(k) * 0.015, 0.59), (x + CGFloat(k) * 0.02 - 0.01, 0.50), 0x5f8f3e, 3) }
            oval(x - 0.01, 0.485, 0.03, 0.02, 0x7bbf4a)
        }
        // Sand.
        vgrad(0, 0.58, 1, 0.42, 0xe6c27a, 0xc9a157)
        // Temple wall on the right with bands of glyphs.
        rect(0.78, 0.22, 0.22, 0.42, 0xe8d2a0)
        rect(0.775, 0.21, 0.23, 0.025, 0x3f8fb0)
        for row in 0..<5 {
            let y = 0.27 + CGFloat(row) * 0.07
            rect(0.79, y + 0.05, 0.2, 0.004, 0x8a6a3a, 0.6)
            for k in 0..<4 {
                let x = 0.80 + CGFloat(k) * 0.05
                switch (row + k) % 4 {
                case 0: oval(x, y + 0.01, 0.025, 0.02, 0x3f8fb0, 0.7)
                case 1: rect(x, y + 0.012, 0.012, 0.03, 0xb5493a, 0.7)
                case 2: poly([(x, y + 0.04), (x + 0.025, y + 0.04), (x + 0.012, y + 0.012)], 0x3f7a2a, 0.7)
                default: line((x, y + 0.03), (x + 0.025, y + 0.02), 0x2a1a10, 2, 0.6)
                }
            }
        }
        // Offering table (reed mat on legs).
        rect(0.32, 0.675, 0.34, 0.018, 0x8a5a30)
        rect(0.34, 0.69, 0.02, 0.06, 0x6a3a1e); rect(0.62, 0.69, 0.02, 0.06, 0x6a3a1e)
        oval(0.33, 0.745, 0.33, 0.015, 0x000000, 0.15)
    }

    // MARK: Castle — the great hall: stone walls, banners, torches, a window, the long table.
    func castle() {
        rect(0, 0, 1, 0.66, 0x8d8a86)
        for row in 0..<13 {
            let y = CGFloat(row) * 0.05
            line((0, y), (1, y), 0x6e6a66, 1.5, 0.8)
            for col in 0..<7 {
                let x = CGFloat(col) * 0.16 + (row.isMultiple(of: 2) ? 0.08 : 0)
                line((x, y), (x, y + 0.05), 0x6e6a66, 1.5, 0.8)
            }
        }
        // Tall arched window.
        rect(0.43, 0.20, 0.14, 0.22, 0x9fc7e8)
        oval(0.43, 0.15, 0.14, 0.11, 0x9fc7e8)
        line((0.5, 0.15), (0.5, 0.42), 0x4a4642, 3)
        line((0.43, 0.30), (0.57, 0.30), 0x4a4642, 3)
        ctx.stroke(Path(r(0.43, 0.20, 0.14, 0.22)), with: c(0x4a4642), lineWidth: 4)
        // Banners.
        for (x, col) in [(0.06, 0xb3261e), (0.84, 0x2a4a8a)] as [(CGFloat, UInt)] {
            rect(x - 0.01, 0.17, 0.12, 0.012, 0x5a3a1a)
            poly([(x, 0.18), (x + 0.10, 0.18), (x + 0.10, 0.40), (x + 0.05, 0.36), (x, 0.40)], col)
            oval(x + 0.025, 0.24, 0.05, 0.05, 0xe8b04a)
        }
        // Torches in sconces.
        for x in [0.30, 0.70] as [CGFloat] {
            glow(x, 0.26, 0.12, 0xffb060, 0.45)
            rect(x - 0.01, 0.27, 0.02, 0.06, 0x3a2a1a)
            poly([(x - 0.02, 0.27), (x + 0.02, 0.27), (x, 0.22)], 0xf08a2a)
            poly([(x - 0.01, 0.27), (x + 0.01, 0.27), (x, 0.24)], 0xffe08a)
        }
        // Flagstone floor with rushes.
        rect(0, 0.66, 1, 0.34, 0x6e665c)
        for i in 0..<5 { line((0, 0.70 + CGFloat(i) * 0.07), (1, 0.70 + CGFloat(i) * 0.07), 0x5a524a, 1.5) }
        for i in 0..<10 { line((CGFloat(i) * 0.11 + 0.03, 0.82), (CGFloat(i) * 0.11 + 0.07, 0.80), 0xc9b26a, 2, 0.6) }
        // The long oak table and bench.
        rect(0.06, 0.645, 0.88, 0.03, 0x7a4a26)
        rect(0.06, 0.675, 0.88, 0.02, 0x5a3418)
        rect(0.10, 0.69, 0.025, 0.08, 0x5a3418); rect(0.875, 0.69, 0.025, 0.08, 0x5a3418)
        rect(0.16, 0.74, 0.68, 0.018, 0x6a3e1e)
    }

    // MARK: Wild West — a saloon, a general store, a boardwalk, mesas at sunset.
    func west() {
        vgrad(0, 0, 1, 0.56, 0xe8743b, 0xf6c177)
        oval(0.30, 0.38, 0.2, 0.1, 0xffe08a, 0.9)
        poly([(0.0, 0.52), (0.08, 0.40), (0.26, 0.40), (0.34, 0.52)], 0xb4572c)
        poly([(0.56, 0.52), (0.62, 0.43), (0.78, 0.43), (0.86, 0.52)], 0xa64f28)
        // Saloon (false front) on the left.
        rect(0, 0.26, 0.46, 0.38, 0xa0612e)
        for i in 0..<9 { line((CGFloat(i) * 0.05 + 0.02, 0.26), (CGFloat(i) * 0.05 + 0.02, 0.64), 0x7a4420, 1.2) }
        rect(0.06, 0.28, 0.34, 0.05, 0xf3e3c0, corner: 3)
        ctx.draw(Text("SALOON").font(.system(size: w * 0.05, weight: .black, design: .serif)).foregroundColor(Color(hex: 0x6a2a14)),
                 at: pt(0.23, 0.305))
        rect(0.17, 0.48, 0.12, 0.13, 0x4a2410)
        rect(0.175, 0.50, 0.05, 0.07, 0xc98a4a); rect(0.235, 0.50, 0.05, 0.07, 0xc98a4a)
        rect(0, 0.40, 0.47, 0.02, 0x6a3a1e)                             // porch roof
        rect(0.03, 0.42, 0.015, 0.2, 0x6a3a1e); rect(0.43, 0.42, 0.015, 0.2, 0x6a3a1e)
        // General store on the right.
        rect(0.58, 0.30, 0.42, 0.34, 0xc98a4a)
        rect(0.62, 0.32, 0.34, 0.04, 0x6a3a1e, corner: 2)
        ctx.draw(Text("STORE").font(.system(size: w * 0.04, weight: .black, design: .serif)).foregroundColor(Color(hex: 0xf3e3c0)),
                 at: pt(0.79, 0.34))
        rect(0.63, 0.43, 0.13, 0.11, 0x8fc0d8); ctx.stroke(Path(r(0.63, 0.43, 0.13, 0.11)), with: c(0x6a3a1e), lineWidth: 3)
        rect(0.83, 0.45, 0.09, 0.17, 0x5a2e14)
        // Boardwalk.
        rect(0, 0.62, 1, 0.04, 0x8a5a30)
        for i in 0..<20 { line((CGFloat(i) * 0.05, 0.62), (CGFloat(i) * 0.05, 0.66), 0x6a3a1e, 1) }
        // Barrel and crate.
        rect(0.47, 0.60, 0.07, 0.06, 0x7a4420, corner: 6)
        line((0.47, 0.615), (0.54, 0.615), 0x3a2a1a, 2); line((0.47, 0.645), (0.54, 0.645), 0x3a2a1a, 2)
        rect(0.89, 0.615, 0.08, 0.05, 0xb88a4a)
        // Dirt street.
        vgrad(0, 0.66, 1, 0.34, 0xc8743f, 0xa25a2e)
        for i in 0..<7 { oval(CGFloat(i) * 0.15 + 0.03, 0.76 + CGFloat(i % 3) * 0.06, 0.06, 0.012, 0x8a4a22, 0.5) }
        // Hitching post.
        rect(0.02, 0.70, 0.18, 0.012, 0x6a3a1e); rect(0.03, 0.70, 0.012, 0.05, 0x6a3a1e); rect(0.18, 0.70, 0.012, 0.05, 0x6a3a1e)
    }

    // MARK: 1950s diner — mint walls, chrome, a red counter with stools, checkerboard floor, jukebox.
    func diner() {
        rect(0, 0, 1, 0.62, 0x8fd3c7)
        rect(0, 0.16, 1, 0.012, 0xd8dde3)
        // Big window onto the street.
        rect(0.04, 0.21, 0.42, 0.22, 0xbfe0f2)
        oval(0.06, 0.37, 0.2, 0.08, 0x9cbf7a)
        ctx.stroke(Path(roundedRect: r(0.04, 0.21, 0.42, 0.22), cornerRadius: 8), with: c(0xd8dde3), lineWidth: 6)
        line((0.25, 0.21), (0.25, 0.43), 0xd8dde3, 4)
        // Menu board and clock.
        rect(0.54, 0.20, 0.42, 0.13, 0x2a2a2a, corner: 6)
        ctx.draw(Text("MENU").font(.system(size: w * 0.04, weight: .black, design: .rounded)).foregroundColor(Color(hex: 0xffe08a)), at: pt(0.75, 0.225))
        for i in 0..<3 { rect(0.57, 0.25 + CGFloat(i) * 0.025, 0.24, 0.008, 0xf6ecd4, 0.8); rect(0.86, 0.25 + CGFloat(i) * 0.025, 0.07, 0.008, 0xf6ecd4, 0.8) }
        // Neon sign.
        ctx.draw(Text("DINER").font(.system(size: w * 0.08, weight: .heavy, design: .rounded)).foregroundColor(Color(hex: 0xff5a8a)), at: pt(0.25, 0.12))
        glow(0.25, 0.12, 0.16, 0xff5a8a, 0.25)
        // Jukebox.
        rect(0.88, 0.44, 0.12, 0.2, 0xc0392b, corner: 10)
        oval(0.885, 0.40, 0.11, 0.09, 0xf0a030)
        rect(0.9, 0.48, 0.08, 0.06, 0xffe08a, 0.8, corner: 4)
        // The counter: chrome edge, red front, stools.
        rect(0, 0.59, 0.86, 0.02, 0xe8eef2)
        rect(0, 0.61, 0.86, 0.06, 0xc0392b)
        rect(0, 0.655, 0.86, 0.008, 0xe8eef2)
        // Checkerboard floor.
        rect(0, 0.67, 1, 0.33, 0xf4f4f0)
        for row in 0..<8 {
            for col in 0..<10 where (row + col).isMultiple(of: 2) {
                rect(CGFloat(col) * 0.1, 0.67 + CGFloat(row) * 0.042, 0.1, 0.042, 0x2a2a2a)
            }
        }
        for x in [0.08, 0.30, 0.52, 0.74] as [CGFloat] {
            rect(x - 0.006, 0.69, 0.012, 0.07, 0xd8dde3)
            oval(x - 0.05, 0.675, 0.1, 0.03, 0xe04a3a)
            oval(x - 0.04, 0.755, 0.08, 0.015, 0xb8bec4)
        }
    }

    // MARK: Ice-Age cave — rock walls, a mouth onto snowy hills, paintings, the fire.
    func cave() {
        rect(0, 0, 1, 1, 0x3a2618)
        // Rock texture first, then the mouth cut through it.
        for i in 0..<16 {
            let x = CGFloat((i * 37) % 100) / 100, y = CGFloat((i * 53) % 100) / 100
            oval(x, y, 0.16, 0.07, i.isMultiple(of: 2) ? 0x4a3222 : 0x2e1e12, 0.5)
        }
        // The cave mouth: dusk sky and snowy hills, seen through the opening.
        var mouth = Path()
        mouth.move(to: pt(0, 0.50)); mouth.addCurve(to: pt(0.44, 0.48), control1: pt(0.02, 0.14), control2: pt(0.40, 0.12))
        mouth.addLine(to: pt(0, 0.50)); mouth.closeSubpath()
        var inside = ctx
        inside.clip(to: mouth)
        inside.fill(mouth, with: .linearGradient(Gradient(colors: [Color(hex: 0x4a5a8a), Color(hex: 0xd9b0a0)]),
                                                 startPoint: pt(0.2, 0.18), endPoint: pt(0.2, 0.48)))
        inside.fill(Path(ellipseIn: r(-0.1, 0.40, 0.4, 0.14)), with: c(0xeef2f6))
        inside.fill(Path(ellipseIn: r(0.16, 0.42, 0.34, 0.12)), with: c(0xdfe6ee))
        inside.fill(Path(ellipseIn: r(0.30, 0.22, 0.05, 0.025)), with: c(0xfff3c4, 0.8))
        ctx.stroke(mouth, with: c(0x1d120c), lineWidth: 6)
        // Paintings: ochre and charcoal animals on the right wall.
        ctx.draw(Text("🦬").font(.system(size: w * 0.10)), at: pt(0.66, 0.26))
        ctx.draw(Text("🦌").font(.system(size: w * 0.07)), at: pt(0.86, 0.30))
        rect(0.55, 0.18, 0.45, 0.2, 0x3a2618, 0.55)                    // fade them into the rock
        for k in 0..<5 { oval(0.58 + CGFloat(k) * 0.07, 0.36, 0.025, 0.03, 0xb5493a, 0.5) }   // hand prints
        // Ledges.
        poly([(0, 0.6), (0.38, 0.62), (0.36, 0.66), (0, 0.66)], 0x5a3a24)
        poly([(0.8, 0.66), (1, 0.64), (1, 0.70), (0.8, 0.70)], 0x5a3a24)
        // Floor.
        vgrad(0, 0.66, 1, 0.34, 0x5a3a24, 0x3b2516)
        // The fire, with its glow.
        glow(0.5, 0.74, 0.55, 0xf08a3a, 0.45)
        for k in 0..<5 { line((0.42 + CGFloat(k) * 0.04, 0.80), (0.5, 0.77), 0x4a2a14, 5) }
        poly([(0.44, 0.79), (0.56, 0.79), (0.5, 0.67)], 0xf08a2a)
        poly([(0.465, 0.79), (0.535, 0.79), (0.5, 0.71)], 0xffd060)
        for k in 0..<7 { oval(0.40 + CGFloat(k) * 0.03, 0.795, 0.03, 0.02, 0x6a6a6a) }
    }
}

// MARK: Drawn things (where an emoji would look wrong for the time)

struct TGDrawnThing: View {
    let key: String
    let size: CGFloat

    var body: some View {
        Canvas { ctx, sz in
            let s = min(sz.width, sz.height)
            func P(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: x * s, y: y * s) }
            func fill(_ p: Path, _ hex: UInt, _ o: Double = 1) { ctx.fill(p, with: .color(Color(hex: hex).opacity(o))) }
            func stroke(_ p: Path, _ hex: UInt, _ lw: CGFloat) { ctx.stroke(p, with: .color(Color(hex: hex)), style: StrokeStyle(lineWidth: lw * s / 50, lineCap: .round, lineJoin: .round)) }
            func oval(_ x: CGFloat, _ y: CGFloat, _ w: CGFloat, _ h: CGFloat) -> Path { Path(ellipseIn: CGRect(x: x * s, y: y * s, width: w * s, height: h * s)) }
            switch key {
            case "#amphora":
                // Plain Roman clay: tall body, narrow neck, two handles, a pointed foot.
                var b = Path()
                b.move(to: P(0.42, 0.18)); b.addLine(to: P(0.58, 0.18))
                b.addCurve(to: P(0.52, 0.92), control1: P(0.86, 0.34), control2: P(0.70, 0.76))
                b.addLine(to: P(0.48, 0.92))
                b.addCurve(to: P(0.42, 0.18), control1: P(0.30, 0.76), control2: P(0.14, 0.34))
                fill(b, 0xc0703a)
                fill(oval(0.36, 0.30, 0.12, 0.42), 0xe09a5a, 0.5)
                fill(Path(CGRect(x: 0.42 * s, y: 0.06 * s, width: 0.16 * s, height: 0.14 * s)), 0xb0602e)
                fill(Path(CGRect(x: 0.39 * s, y: 0.04 * s, width: 0.22 * s, height: 0.05 * s)), 0x9a5228)
                var h1 = Path(); h1.move(to: P(0.42, 0.10)); h1.addCurve(to: P(0.38, 0.30), control1: P(0.26, 0.10), control2: P(0.26, 0.28))
                var h2 = Path(); h2.move(to: P(0.58, 0.10)); h2.addCurve(to: P(0.62, 0.30), control1: P(0.74, 0.10), control2: P(0.74, 0.28))
                stroke(h1, 0x9a5228, 4); stroke(h2, 0x9a5228, 4)
            case "#egyptJar":
                // A round-bellied jar painted with blue lotus bands.
                fill(oval(0.18, 0.28, 0.64, 0.62), 0xd9a46a)
                fill(Path(CGRect(x: 0.36 * s, y: 0.12 * s, width: 0.28 * s, height: 0.2 * s)), 0xc98f58)
                fill(Path(CGRect(x: 0.32 * s, y: 0.10 * s, width: 0.36 * s, height: 0.05 * s)), 0xb07a46)
                fill(Path(CGRect(x: 0.2 * s, y: 0.48 * s, width: 0.6 * s, height: 0.06 * s)), 0x2f7fb0)
                for k in 0..<5 {
                    var leaf = Path(); let x = 0.26 + CGFloat(k) * 0.12
                    leaf.move(to: P(x, 0.54)); leaf.addLine(to: P(x + 0.04, 0.66)); leaf.addLine(to: P(x + 0.08, 0.54)); leaf.closeSubpath()
                    fill(leaf, 0x2f7fb0)
                }
                fill(Path(CGRect(x: 0.24 * s, y: 0.40 * s, width: 0.52 * s, height: 0.025 * s)), 0x1a1a1a, 0.7)
            case "#reedBoat":
                // Papyrus bundles bound into a crescent, ends curling up, a tall narrow sail.
                var hull = Path()
                hull.move(to: P(0.02, 0.48)); hull.addQuadCurve(to: P(0.98, 0.48), control: P(0.5, 0.98))
                hull.addQuadCurve(to: P(0.02, 0.48), control: P(0.5, 0.72)); hull.closeSubpath()
                fill(hull, 0xc9a84a)
                for k in 1..<8 { let x = CGFloat(k) * 0.12; stroke(Path { $0.move(to: P(x, 0.62 + abs(x - 0.5) * -0.2)); $0.addLine(to: P(x + 0.02, 0.74 - abs(x - 0.5) * 0.24)) }, 0x8a6a2a, 2) }
                stroke(Path { $0.move(to: P(0.5, 0.70)); $0.addLine(to: P(0.5, 0.06)) }, 0x6a4a22, 3)
                var sail = Path(); sail.move(to: P(0.36, 0.10)); sail.addLine(to: P(0.64, 0.10)); sail.addLine(to: P(0.62, 0.56)); sail.addLine(to: P(0.38, 0.56)); sail.closeSubpath()
                fill(sail, 0xf3ead2)
                stroke(Path { $0.move(to: P(0.34, 0.10)); $0.addLine(to: P(0.66, 0.10)) }, 0x6a4a22, 3)
            case "#scutum":
                // The legionary's curved red shield: gold rim, boss and lightning bolts.
                let shield = Path(roundedRect: CGRect(x: 0.22 * s, y: 0.04 * s, width: 0.56 * s, height: 0.92 * s), cornerRadius: 0.1 * s)
                fill(shield, 0xb3261e)
                fill(Path(roundedRect: CGRect(x: 0.22 * s, y: 0.04 * s, width: 0.18 * s, height: 0.92 * s), cornerRadius: 0.1 * s), 0x8a1a14, 0.6)
                stroke(shield, 0xe8b04a, 3)
                fill(oval(0.39, 0.39, 0.22, 0.22), 0xe8b04a)
                for dy in [-1.0, 1.0] as [CGFloat] {
                    var bolt = Path()
                    bolt.move(to: P(0.5, 0.5 + dy * 0.12)); bolt.addLine(to: P(0.44, 0.5 + dy * 0.24)); bolt.addLine(to: P(0.56, 0.5 + dy * 0.3)); bolt.addLine(to: P(0.48, 0.5 + dy * 0.42))
                    stroke(bolt, 0xe8b04a, 3)
                }
            case "#oilLamp":
                // A clay oil lamp: round body, filling hole, a nozzle with its flame, a handle loop.
                fill(oval(0.66, 0.06, 0.14, 0.34), 0xffb030, 0.9)
                fill(oval(0.69, 0.18, 0.08, 0.2), 0xffe08a)
                var body = Path()
                body.move(to: P(0.14, 0.62)); body.addQuadCurve(to: P(0.62, 0.52), control: P(0.36, 0.30))
                body.addLine(to: P(0.80, 0.46)); body.addLine(to: P(0.80, 0.58))
                body.addQuadCurve(to: P(0.14, 0.62), control: P(0.42, 0.90)); body.closeSubpath()
                fill(body, 0xb5643a)
                fill(oval(0.30, 0.48, 0.18, 0.08), 0x5a2a14)
                stroke(Path { $0.addArc(center: P(0.13, 0.56), radius: 0.09 * s, startAngle: .degrees(100), endAngle: .degrees(260), clockwise: false) }, 0x8a4a26, 4)
            case "#coin":
                fill(oval(0.08, 0.08, 0.84, 0.84), 0xd9a42a)
                stroke(oval(0.16, 0.16, 0.68, 0.68), 0xa87a1a, 2)
                fill(oval(0.36, 0.26, 0.3, 0.34), 0xb88a1e)                  // the emperor's head
                fill(oval(0.30, 0.52, 0.42, 0.22), 0xb88a1e)
                for k in 0..<5 { fill(oval(0.36 + CGFloat(k) * 0.06, 0.22 + CGFloat(k % 2) * 0.02, 0.06, 0.06), 0x8a6a14) }
            case "#wreath":
                for k in 0..<14 {
                    let a = Double(k) / 14 * 2 * .pi
                    let cx = 0.5 + 0.34 * CGFloat(cos(a)), cy = 0.5 + 0.34 * CGFloat(sin(a))
                    var leaf = Path(ellipseIn: CGRect(x: -0.06 * s, y: -0.12 * s, width: 0.12 * s, height: 0.24 * s))
                    leaf = leaf.applying(CGAffineTransform(rotationAngle: CGFloat(a) + .pi / 4)).applying(CGAffineTransform(translationX: cx * s, y: cy * s))
                    fill(leaf, k.isMultiple(of: 2) ? 0x5f9e3a : 0x7bbf4a)
                }
                fill(oval(0.44, 0.80, 0.12, 0.12), 0xb3261e)
            case "#lyre":
                var arms = Path()
                arms.move(to: P(0.24, 0.10)); arms.addQuadCurve(to: P(0.34, 0.86), control: P(0.04, 0.6))
                arms.move(to: P(0.76, 0.10)); arms.addQuadCurve(to: P(0.66, 0.86), control: P(0.96, 0.6))
                stroke(arms, 0xe8b04a, 6)
                fill(Path(roundedRect: CGRect(x: 0.28 * s, y: 0.76 * s, width: 0.44 * s, height: 0.18 * s), cornerRadius: 0.06 * s), 0xd9a42a)
                stroke(Path { $0.move(to: P(0.18, 0.16)); $0.addLine(to: P(0.82, 0.16)) }, 0x6a3e1a, 4)
                for k in 0..<5 { let x = 0.36 + CGFloat(k) * 0.07; stroke(Path { $0.move(to: P(x, 0.16)); $0.addLine(to: P(x, 0.78)) }, 0xf3e3c0, 1.4) }
            case "#ankh":
                stroke(oval(0.32, 0.04, 0.36, 0.36), 0x1f7fa0, 8)
                stroke(Path { $0.move(to: P(0.5, 0.40)); $0.addLine(to: P(0.5, 0.96)) }, 0x1f7fa0, 9)
                stroke(Path { $0.move(to: P(0.18, 0.48)); $0.addLine(to: P(0.82, 0.48)) }, 0x1f7fa0, 9)
            case "#lantern":
                stroke(Path { $0.addArc(center: P(0.5, 0.2), radius: 0.16 * s, startAngle: .degrees(180), endAngle: .degrees(360), clockwise: false) }, 0x3a3a3a, 3)
                fill(Path(CGRect(x: 0.3 * s, y: 0.22 * s, width: 0.4 * s, height: 0.06 * s)), 0x4a4a4a)
                fill(oval(0.3, 0.28, 0.4, 0.5), 0xffe7a0, 0.85)
                fill(oval(0.44, 0.42, 0.12, 0.2), 0xf0a030)
                stroke(oval(0.3, 0.28, 0.4, 0.5), 0x4a4a4a, 3)
                fill(Path(CGRect(x: 0.28 * s, y: 0.76 * s, width: 0.44 * s, height: 0.1 * s)), 0x4a4a4a)
            default:
                break
            }
        }
        .frame(width: size, height: size)
    }
}
