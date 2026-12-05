import SwiftUI

// MARK: - The Escaped Menagerie — animal pictures
//
// Most animals are emoji. A few emoji are recoloured where that really makes the animal (a grey
// 🐆 is a snow leopard, a white 🦊 an Arctic fox, a black 🦢 a black swan). Animals with no emoji
// are drawn here in code (kiwi, lemur, platypus…), on a 100 × 100 board facing right.

struct EMAnimalPic: View {
    let look: EMLook
    var size: CGFloat = 60

    var body: some View {
        switch look {
        case .emoji(let e):
            Text(e).font(.system(size: size * 0.86)).frame(width: size, height: size)
        case .tint(let e, let t):
            tinted(Text(e).font(.system(size: size * 0.86)), t).frame(width: size, height: size)
        case .drawn(let k):
            Canvas { ctx, sz in
                ctx.scaleBy(x: sz.width / 100, y: sz.height / 100)
                EMCritters.draw(k, &ctx)
            }
            .frame(width: size, height: size)
        }
    }

    @ViewBuilder private func tinted(_ t: Text, _ how: String) -> some View {
        switch how {
        case "snow": t.saturation(0).brightness(0.22).contrast(1.15)
        case "dark": t.colorMultiply(Color(white: 0.3)).contrast(1.2)
        case "dusk": t.colorMultiply(Color(white: 0.58)).contrast(1.1)
        case "gold": t.colorMultiply(Color(hex: 0xffb02e)).saturation(1.4).brightness(0.12)
        case "sand": t.saturation(0).brightness(0.15).colorMultiply(Color(hex: 0xe0a35e))
        case "gila": t.saturation(0).brightness(0.1).colorMultiply(Color(hex: 0xf2875a)).contrast(1.3)
        case "blue": t.hueRotation(.degrees(105)).saturation(1.3)
        default: t
        }
    }
}

enum EMCritters {
    static func draw(_ k: String, _ c: inout GraphicsContext) {
        switch k {
        case "kiwi": kiwi(&c)
        case "lemur": lemur(&c)
        case "platypus": platypus(&c)
        case "emu": bigBird(&c, body: 0x6d5a45, shag: 0x4d3e30, neck: 0x7c8fa8, head: 0x5f6f84, legs: 0x5a4a3a, casque: false, wattle: false)
        case "ostrich": ostrich(&c)
        case "cassowary": bigBird(&c, body: 0x1d1d22, shag: 0x0e0e12, neck: 0x2c74c9, head: 0x3a8be0, legs: 0x6e6a5a, casque: true, wattle: true)
        case "meerkat": meerkat(&c)
        case "redpanda": redPanda(&c)
        case "capybara": capybara(&c)
        case "toucan": toucan(&c)
        case "okapi": okapi(&c)
        case "devil": devil(&c)
        case "moose": moose(&c)
        default: c.fill(Path(ellipseIn: CGRect(x: 20, y: 30, width: 60, height: 40)), with: .color(.gray))
        }
    }

    private static func col(_ h: UInt) -> GraphicsContext.Shading { .color(Color(hex: h)) }
    private static func oval(_ x: CGFloat, _ y: CGFloat, _ w: CGFloat, _ h: CGFloat) -> Path { Path(ellipseIn: CGRect(x: x, y: y, width: w, height: h)) }
    private static func eye(_ c: inout GraphicsContext, _ x: CGFloat, _ y: CGFloat, _ r: CGFloat = 3.2, iris: UInt = 0x1a1208) {
        c.fill(oval(x - r, y - r, r * 2, r * 2), with: col(iris))
        c.fill(oval(x - r * 0.15, y - r * 0.75, r * 0.7, r * 0.7), with: .color(.white))
    }
    private static func line(_ c: inout GraphicsContext, _ pts: [CGPoint], _ h: UInt, _ w: CGFloat) {
        var p = Path(); p.addLines(pts)
        c.stroke(p, with: col(h), style: StrokeStyle(lineWidth: w, lineCap: .round, lineJoin: .round))
    }
    private static func shadow(_ c: inout GraphicsContext, _ x: CGFloat, _ w: CGFloat) {
        c.fill(oval(x, 88, w, 8), with: .color(.black.opacity(0.18)))
    }

    // Kiwi: round brown body, long thin beak to the ground, stout legs.
    static func kiwi(_ c: inout GraphicsContext) {
        shadow(&c, 18, 62)
        line(&c, [CGPoint(x: 38, y: 70), CGPoint(x: 34, y: 90)], 0xc9a77a, 5)
        line(&c, [CGPoint(x: 52, y: 70), CGPoint(x: 54, y: 90)], 0xc9a77a, 5)
        line(&c, [CGPoint(x: 28, y: 91), CGPoint(x: 40, y: 91)], 0xc9a77a, 3)
        line(&c, [CGPoint(x: 48, y: 91), CGPoint(x: 60, y: 91)], 0xc9a77a, 3)
        c.fill(oval(14, 34, 62, 46), with: .linearGradient(Gradient(colors: [Color(hex: 0x9a7650), Color(hex: 0x6b4c2e)]), startPoint: CGPoint(x: 40, y: 34), endPoint: CGPoint(x: 40, y: 80)))
        for i in 0..<9 {      // shaggy feather strokes
            let x = CGFloat(20 + i * 6), y = CGFloat(44 + (i % 3) * 9)
            line(&c, [CGPoint(x: x, y: y), CGPoint(x: x - 4, y: y + 7)], 0x4e3620, 1.6)
        }
        c.fill(oval(58, 32, 22, 20), with: col(0x8a6744))
        eye(&c, 70, 39, 2.4)
        var beak = Path()
        beak.move(to: CGPoint(x: 77, y: 41)); beak.addQuadCurve(to: CGPoint(x: 97, y: 82), control: CGPoint(x: 93, y: 52))
        c.stroke(beak, with: col(0xd9c08a), style: StrokeStyle(lineWidth: 4, lineCap: .round))
    }

    // Ring-tailed lemur: grey body, white face with a black mask, a tall black-and-white ringed tail.
    static func lemur(_ c: inout GraphicsContext) {
        shadow(&c, 14, 66)
        // tail: a curl of alternating rings
        for i in 0..<12 {
            let t = CGFloat(i) / 11
            let x = 26 - 14 * sin(t * 2.4), y = 70 - 62 * t
            c.fill(oval(x - 5, y - 5, 10, 10), with: col(i % 2 == 0 ? 0x1c1c1c : 0xf2f2ee))
        }
        line(&c, [CGPoint(x: 40, y: 68), CGPoint(x: 38, y: 88)], 0x8c8a86, 6)
        line(&c, [CGPoint(x: 64, y: 68), CGPoint(x: 66, y: 88)], 0x8c8a86, 6)
        c.fill(oval(28, 48, 46, 28), with: .linearGradient(Gradient(colors: [Color(hex: 0xa9a49c), Color(hex: 0x7f7a73)]), startPoint: CGPoint(x: 50, y: 48), endPoint: CGPoint(x: 50, y: 76)))
        c.fill(oval(62, 30, 26, 26), with: col(0xf4f2ec))
        c.fill(oval(60, 27, 9, 10), with: col(0x3a3836))         // ears
        c.fill(oval(80, 27, 9, 10), with: col(0x3a3836))
        c.fill(oval(64, 37, 9, 9), with: col(0x1d1d1d))          // mask around the eyes
        c.fill(oval(76, 37, 9, 9), with: col(0x1d1d1d))
        eye(&c, 68.5, 41.5, 2.6, iris: 0xe58a1c)
        eye(&c, 80.5, 41.5, 2.6, iris: 0xe58a1c)
        c.fill(oval(71, 46, 10, 9), with: col(0x1d1d1d))         // muzzle
    }

    // Platypus: flat brown body, a broad flat duck's bill, a beaver's paddle tail, webbed feet.
    static func platypus(_ c: inout GraphicsContext) {
        shadow(&c, 10, 82)
        c.fill(oval(4, 50, 30, 20), with: col(0x5b3f28))            // tail
        line(&c, [CGPoint(x: 34, y: 72), CGPoint(x: 30, y: 84)], 0x3d2a1a, 5)
        line(&c, [CGPoint(x: 62, y: 72), CGPoint(x: 66, y: 84)], 0x3d2a1a, 5)
        c.fill(oval(24, 84, 12, 5), with: col(0x2f2f35))
        c.fill(oval(60, 84, 12, 5), with: col(0x2f2f35))
        c.fill(oval(20, 46, 60, 32), with: .linearGradient(Gradient(colors: [Color(hex: 0x8a613c), Color(hex: 0x5e4027)]), startPoint: CGPoint(x: 50, y: 46), endPoint: CGPoint(x: 50, y: 78)))
        c.fill(oval(66, 46, 20, 22), with: col(0x7a5534))
        eye(&c, 76, 52, 2.2)
        var bill = Path()
        bill.addRoundedRect(in: CGRect(x: 80, y: 52, width: 18, height: 12), cornerSize: CGSize(width: 6, height: 6))
        c.fill(bill, with: col(0x3a3a42))
        c.fill(oval(91, 55, 2, 2), with: col(0x15151a))
    }

    // Emu / cassowary: a shaggy oval body on long legs, a long bare neck.
    static func bigBird(_ c: inout GraphicsContext, body: UInt, shag: UInt, neck: UInt, head: UInt, legs: UInt, casque: Bool, wattle: Bool) {
        shadow(&c, 22, 56)
        line(&c, [CGPoint(x: 42, y: 62), CGPoint(x: 38, y: 91)], legs, 5)
        line(&c, [CGPoint(x: 56, y: 62), CGPoint(x: 60, y: 91)], legs, 5)
        line(&c, [CGPoint(x: 31, y: 92), CGPoint(x: 44, y: 92)], legs, 3)
        line(&c, [CGPoint(x: 54, y: 92), CGPoint(x: 67, y: 92)], legs, 3)
        c.fill(oval(18, 34, 56, 36), with: col(body))
        for i in 0..<10 {
            let x = CGFloat(22 + i * 5)
            line(&c, [CGPoint(x: x, y: 58), CGPoint(x: x - 3, y: 72)], shag, 2)
        }
        var n = Path()
        n.move(to: CGPoint(x: 62, y: 44)); n.addQuadCurve(to: CGPoint(x: 72, y: 14), control: CGPoint(x: 74, y: 34))
        c.stroke(n, with: col(neck), style: StrokeStyle(lineWidth: 8, lineCap: .round))
        c.fill(oval(66, 6, 16, 14), with: col(head))
        if casque {
            var h = Path(); h.move(to: CGPoint(x: 68, y: 9)); h.addQuadCurve(to: CGPoint(x: 79, y: 8), control: CGPoint(x: 72, y: -6)); h.closeSubpath()
            c.fill(h, with: col(0x8a6a3a))
        }
        if wattle {
            c.fill(oval(64, 22, 6, 12), with: col(0xd8322a))
            c.fill(oval(69, 22, 6, 12), with: col(0xd8322a))
        }
        eye(&c, 75, 12, 1.8, iris: 0x7a3e10)
        var beak = Path(); beak.move(to: CGPoint(x: 81, y: 11)); beak.addLine(to: CGPoint(x: 90, y: 14)); beak.addLine(to: CGPoint(x: 81, y: 17)); beak.closeSubpath()
        c.fill(beak, with: col(0x3b3328))
    }

    // Ostrich: black body with white plumes, long pink neck and legs.
    static func ostrich(_ c: inout GraphicsContext) {
        bigBird(&c, body: 0x1e1b1b, shag: 0x111010, neck: 0xe7a8a0, head: 0xd99a92, legs: 0xe0a39a, casque: false, wattle: false)
        c.fill(oval(12, 40, 16, 12), with: col(0xf5f2ea))      // white wing and tail plumes
        c.fill(oval(40, 38, 22, 12), with: col(0xf5f2ea))
    }

    // Meerkat: standing tall on its back legs, dark eye patches, paws tucked.
    static func meerkat(_ c: inout GraphicsContext) {
        shadow(&c, 26, 50)
        var tail = Path(); tail.move(to: CGPoint(x: 44, y: 84)); tail.addQuadCurve(to: CGPoint(x: 22, y: 90), control: CGPoint(x: 30, y: 92))
        c.stroke(tail, with: col(0x8a6c46), style: StrokeStyle(lineWidth: 5, lineCap: .round))
        c.fill(oval(36, 34, 28, 56), with: .linearGradient(Gradient(colors: [Color(hex: 0xd9b88a), Color(hex: 0xb38f5f)]), startPoint: CGPoint(x: 40, y: 34), endPoint: CGPoint(x: 60, y: 90)))
        c.fill(oval(42, 44, 16, 38), with: col(0xead1a8))       // pale belly
        c.fill(oval(37, 10, 28, 26), with: col(0xd2b083))
        c.fill(oval(34, 15, 7, 8), with: col(0x3a2a1a))           // ears
        c.fill(oval(61, 15, 7, 8), with: col(0x3a2a1a))
        c.fill(oval(41, 18, 9, 9), with: col(0x3a2a1a))           // eye patches
        c.fill(oval(53, 18, 9, 9), with: col(0x3a2a1a))
        eye(&c, 45.5, 22.5, 2.3); eye(&c, 57.5, 22.5, 2.3)
        c.fill(oval(48, 28, 6, 5), with: col(0x2a1a10))
        line(&c, [CGPoint(x: 40, y: 48), CGPoint(x: 46, y: 56)], 0xb38f5f, 5)
        line(&c, [CGPoint(x: 60, y: 48), CGPoint(x: 54, y: 56)], 0xb38f5f, 5)
    }

    // Red panda: rust fur, white face markings, dark legs, ringed bushy tail.
    static func redPanda(_ c: inout GraphicsContext) {
        shadow(&c, 12, 74)
        for i in 0..<7 {
            let x = CGFloat(30 - i * 4), y = CGFloat(62 + i * 3)
            c.fill(oval(x - 7, y - 7, 15, 15), with: col(i % 2 == 0 ? 0xc0582a : 0x7a3416))
        }
        line(&c, [CGPoint(x: 38, y: 68), CGPoint(x: 37, y: 88)], 0x2a1810, 7)
        line(&c, [CGPoint(x: 62, y: 68), CGPoint(x: 63, y: 88)], 0x2a1810, 7)
        c.fill(oval(28, 46, 46, 30), with: .linearGradient(Gradient(colors: [Color(hex: 0xd2652e), Color(hex: 0x9c421c)]), startPoint: CGPoint(x: 50, y: 46), endPoint: CGPoint(x: 50, y: 76)))
        c.fill(oval(58, 24, 32, 28), with: col(0xd2652e))
        c.fill(oval(57, 20, 10, 10), with: col(0xf2ece0))         // ears, white-rimmed
        c.fill(oval(81, 20, 10, 10), with: col(0xf2ece0))
        c.fill(oval(59, 22, 6, 6), with: col(0x7a3416))
        c.fill(oval(83, 22, 6, 6), with: col(0x7a3416))
        c.fill(oval(62, 32, 10, 8), with: col(0xf6f1e6))          // white brows and cheeks
        c.fill(oval(76, 32, 10, 8), with: col(0xf6f1e6))
        c.fill(oval(66, 42, 20, 10), with: col(0xf6f1e6))
        eye(&c, 67, 39, 2.4); eye(&c, 81, 39, 2.4)
        c.fill(oval(73, 44, 6, 4), with: col(0x1a1008))
    }

    // Capybara: a big brown barrel with a blunt square head.
    static func capybara(_ c: inout GraphicsContext) {
        shadow(&c, 10, 80)
        for x in [26.0, 40.0, 60.0, 72.0] {
            line(&c, [CGPoint(x: x, y: 70), CGPoint(x: x, y: 88)], 0x6a4a2c, 7)
        }
        c.fill(oval(12, 36, 66, 42), with: .linearGradient(Gradient(colors: [Color(hex: 0xa77a4b), Color(hex: 0x7c5532)]), startPoint: CGPoint(x: 40, y: 36), endPoint: CGPoint(x: 40, y: 78)))
        var head = Path()
        head.addRoundedRect(in: CGRect(x: 62, y: 30, width: 32, height: 28), cornerSize: CGSize(width: 12, height: 12))
        c.fill(head, with: col(0x9a6f44))
        c.fill(oval(64, 26, 9, 8), with: col(0x6a4a2c))
        eye(&c, 74, 38, 2.3)
        c.fill(oval(86, 42, 6, 5), with: col(0x3a2414))
    }

    // Toucan: black bird on a branch, white throat, huge orange bill with a black tip.
    static func toucan(_ c: inout GraphicsContext) {
        line(&c, [CGPoint(x: 6, y: 82), CGPoint(x: 94, y: 78)], 0x6b4a2a, 6)
        var tail = Path(); tail.move(to: CGPoint(x: 24, y: 64)); tail.addLine(to: CGPoint(x: 12, y: 92)); tail.addLine(to: CGPoint(x: 22, y: 94)); tail.addLine(to: CGPoint(x: 32, y: 70)); tail.closeSubpath()
        c.fill(tail, with: col(0x141414))
        c.fill(oval(20, 30, 32, 48), with: col(0x1a1a1a))
        c.fill(oval(34, 30, 18, 22), with: col(0xfaf3d2))          // throat
        c.fill(oval(33, 54, 10, 6), with: col(0xd8322a))
        c.fill(oval(30, 18, 24, 22), with: col(0x1a1a1a))
        c.fill(oval(40, 23, 10, 10), with: col(0x6fc3e6))          // blue eye ring
        eye(&c, 45, 28, 2.4)
        var bill = Path()
        bill.move(to: CGPoint(x: 51, y: 22)); bill.addQuadCurve(to: CGPoint(x: 96, y: 34), control: CGPoint(x: 82, y: 14))
        bill.addQuadCurve(to: CGPoint(x: 52, y: 36), control: CGPoint(x: 78, y: 40)); bill.closeSubpath()
        c.fill(bill, with: .linearGradient(Gradient(colors: [Color(hex: 0xffc21e), Color(hex: 0xf36d1b)]), startPoint: CGPoint(x: 52, y: 22), endPoint: CGPoint(x: 92, y: 34)))
        c.fill(oval(88, 29, 9, 7), with: col(0x141414))
        line(&c, [CGPoint(x: 36, y: 76), CGPoint(x: 36, y: 81)], 0x5a6a8a, 3)
    }

    // Okapi: dark chocolate body, zebra-striped legs and rump, a giraffe-like head.
    static func okapi(_ c: inout GraphicsContext) {
        shadow(&c, 12, 72)
        for x in [24.0, 34.0] {            // striped hind legs
            line(&c, [CGPoint(x: x, y: 60), CGPoint(x: x, y: 90)], 0xf2ece0, 7)
            for k in 0..<4 { line(&c, [CGPoint(x: x - 3.5, y: 64 + Double(k) * 7), CGPoint(x: x + 3.5, y: 66 + Double(k) * 7)], 0x2a1a12, 3) }
        }
        line(&c, [CGPoint(x: 58, y: 60), CGPoint(x: 58, y: 90)], 0xe9e1cf, 6)
        line(&c, [CGPoint(x: 67, y: 60), CGPoint(x: 67, y: 90)], 0xe9e1cf, 6)
        c.fill(oval(16, 36, 58, 30), with: col(0x4a2a1e))
        for k in 0..<3 { line(&c, [CGPoint(x: 20 + Double(k) * 5, y: 50), CGPoint(x: 18 + Double(k) * 5, y: 64)], 0xf2ece0, 2.5) }
        var neck = Path(); neck.move(to: CGPoint(x: 62, y: 44)); neck.addLine(to: CGPoint(x: 74, y: 16)); neck.addLine(to: CGPoint(x: 84, y: 20)); neck.addLine(to: CGPoint(x: 74, y: 50)); neck.closeSubpath()
        c.fill(neck, with: col(0x55311f))
        c.fill(oval(72, 10, 26, 16), with: col(0x55311f))
        c.fill(oval(84, 15, 14, 11), with: col(0xd9cdb5))           // pale face
        c.fill(oval(70, 4, 8, 12), with: col(0x3a1f14))             // big ears
        eye(&c, 82, 15, 2)
    }

    // Moose (🫎 needs iOS 16.4): dark brown, long legs, a shoulder hump, a long drooping nose, flat
    // palm-shaped antlers.
    static func moose(_ c: inout GraphicsContext) {
        shadow(&c, 12, 70)
        for x in [24.0, 34.0, 56.0, 64.0] { line(&c, [CGPoint(x: x, y: 58), CGPoint(x: x, y: 91)], 0x3b2a1e, 5) }
        var body = Path()
        body.move(to: CGPoint(x: 16, y: 50)); body.addQuadCurve(to: CGPoint(x: 48, y: 30), control: CGPoint(x: 26, y: 32))
        body.addQuadCurve(to: CGPoint(x: 70, y: 40), control: CGPoint(x: 60, y: 26))          // the hump
        body.addLine(to: CGPoint(x: 70, y: 60)); body.addQuadCurve(to: CGPoint(x: 16, y: 60), control: CGPoint(x: 42, y: 68))
        body.closeSubpath()
        c.fill(body, with: .linearGradient(Gradient(colors: [Color(hex: 0x6b4a32), Color(hex: 0x4a3222)]), startPoint: CGPoint(x: 40, y: 28), endPoint: CGPoint(x: 40, y: 66)))
        var head = Path()
        head.move(to: CGPoint(x: 66, y: 36)); head.addLine(to: CGPoint(x: 78, y: 30))
        head.addQuadCurve(to: CGPoint(x: 96, y: 50), control: CGPoint(x: 96, y: 36))
        head.addQuadCurve(to: CGPoint(x: 84, y: 56), control: CGPoint(x: 92, y: 58))
        head.addLine(to: CGPoint(x: 70, y: 48)); head.closeSubpath()
        c.fill(head, with: col(0x5a3e2a))
        c.fill(oval(72, 48, 8, 12), with: col(0x4a3222))                // the bell under the chin
        eye(&c, 82, 38, 2)
        c.fill(oval(90, 47, 4, 3), with: col(0x1e140c))
        for side in [-1.0, 1.0] {                                           // palmate antlers
            var a = Path()
            let bx = 76.0 + side * 3
            a.move(to: CGPoint(x: bx, y: 30))
            a.addQuadCurve(to: CGPoint(x: bx + side * 20, y: 18), control: CGPoint(x: bx + side * 8, y: 20))
            a.addLine(to: CGPoint(x: bx + side * 22, y: 8)); a.addLine(to: CGPoint(x: bx + side * 17, y: 13))
            a.addLine(to: CGPoint(x: bx + side * 15, y: 5)); a.addLine(to: CGPoint(x: bx + side * 11, y: 12))
            a.addLine(to: CGPoint(x: bx + side * 8, y: 6)); a.addQuadCurve(to: CGPoint(x: bx, y: 28), control: CGPoint(x: bx + side * 2, y: 20))
            a.closeSubpath()
            c.fill(a, with: col(0xcbb48a))
            c.stroke(a, with: col(0x8a7350), lineWidth: 1)
        }
    }

    // Tasmanian devil: black, a white band across the chest, pink ears, mouth open.
    static func devil(_ c: inout GraphicsContext) {
        shadow(&c, 14, 72)
        for x in [30.0, 42.0, 60.0, 70.0] { line(&c, [CGPoint(x: x, y: 66), CGPoint(x: x, y: 88)], 0x161414, 7) }
        var tail = Path(); tail.move(to: CGPoint(x: 22, y: 56)); tail.addQuadCurve(to: CGPoint(x: 6, y: 72), control: CGPoint(x: 10, y: 58))
        c.stroke(tail, with: col(0x1a1818), style: StrokeStyle(lineWidth: 7, lineCap: .round))
        c.fill(oval(18, 42, 60, 32), with: col(0x1f1c1c))
        c.fill(oval(56, 48, 10, 22), with: col(0xf2eee6))           // white chest band
        c.fill(oval(60, 28, 32, 28), with: col(0x252222))
        c.fill(oval(60, 22, 11, 11), with: col(0xe58f97))           // pink ears
        c.fill(oval(80, 22, 11, 11), with: col(0xe58f97))
        eye(&c, 72, 37, 2.4); eye(&c, 83, 37, 2.4)
        var mouth = Path(); mouth.move(to: CGPoint(x: 78, y: 46)); mouth.addLine(to: CGPoint(x: 96, y: 44)); mouth.addLine(to: CGPoint(x: 90, y: 54)); mouth.closeSubpath()
        c.fill(mouth, with: col(0xc94550))
        c.fill(Path(CGRect(x: 86, y: 44, width: 2, height: 3)), with: .color(.white))
        c.fill(Path(CGRect(x: 91, y: 44, width: 2, height: 3)), with: .color(.white))
    }
}

#if DEBUG
/// LUDUS_EM_GALLERY=0|1|2: every animal's picture with its name, 40 a page (art review).
struct EMGallery: View {
    let page: Int
    var body: some View {
        let list = Array(EM.deck.dropFirst(page * 40).prefix(40))
        ScrollView {
            LazyVGrid(columns: Array(repeating: GridItem(.flexible()), count: 5), spacing: 6) {
                ForEach(list) { a in
                    VStack(spacing: 0) {
                        EMAnimalPic(look: a.look, size: 54)
                        Text(a.name).font(.system(size: 9, weight: .bold)).lineLimit(2).multilineTextAlignment(.center)
                    }
                }
            }
            .padding(.top, 60).padding(.horizontal, 6)
        }
        .background(Color(hex: 0xfbf0d6))
    }
}
#endif
