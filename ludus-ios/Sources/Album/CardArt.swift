import SwiftUI

// MARK: - Card pictures and the card itself
//
// A card's picture is an ART SPEC from cards.json:
//   e:🦉   an emoji (flags are emoji too)          n:XII  big lettering (numerals, symbols)
//   m:f    a music marking (lower-case italic)
//   s:name an SF Symbol shape                       i:Img  an asset image (the coin art)
//   t:id   a wing's own drawing (Villa/Wing*.swift: the old villa furniture, drawn in code)
//   w:id   a Wonder silhouette (WonderShape below)
//
// The card: a metal frame (SILVER while grey, GOLD once gilded, a dull bronze patina when tarnished),
// a page-coloured picture window, a name plate and tier pips. Rare and legendary gilded cards shimmer.

struct CardArt: View {
    let spec: String
    var tint: Color = .white
    var body: some View {
        GeometryReader { g in
            let s = min(g.size.width, g.size.height)
            let kind = spec.prefix(2), v = String(spec.dropFirst(2))
            Group {
                switch kind {
                case "e:":
                    Text(v).font(.system(size: s * 0.66)).minimumScaleFactor(0.3).lineLimit(1)
                        .shadow(color: .black.opacity(0.25), radius: s * 0.02, y: s * 0.02)
                case "n:":
                    Text(v).font(luCinzel(s * (v.count <= 2 ? 0.58 : (v.count <= 4 ? 0.36 : 0.26)), bold: true))
                        .foregroundStyle(LinearGradient(colors: [.white, tint], startPoint: .top, endPoint: .bottom))
                        .minimumScaleFactor(0.3).lineLimit(1)
                        .shadow(color: .black.opacity(0.35), radius: 0, x: 0, y: max(1, s * 0.02))
                        .padding(.horizontal, s * 0.06)
                case "m:":      // a music marking: lower-case bold italic serif (Cinzel has no lower case)
                    Text(v).font(.system(size: s * 0.62, weight: .black, design: .serif).italic())
                        .foregroundStyle(LinearGradient(colors: [.white, tint], startPoint: .top, endPoint: .bottom))
                        .shadow(color: .black.opacity(0.35), radius: 0, x: 0, y: max(1, s * 0.02))
                case "s:":
                    Image(systemName: v).resizable().scaledToFit()
                        .foregroundStyle(LinearGradient(colors: [.white, tint], startPoint: .top, endPoint: .bottom))
                        .frame(width: s * 0.58, height: s * 0.58)
                        .shadow(color: .black.opacity(0.3), radius: 0, y: max(1, s * 0.02))
                case "i:":
                    Image(v).resizable().scaledToFit().frame(width: s * 0.7, height: s * 0.7)
                        .shadow(color: .black.opacity(0.3), radius: s * 0.03, y: s * 0.02)
                case "t:":
                    wingThumb(id: v).frame(width: s * 0.94, height: s * 0.94)
                case "w:":
                    WonderArt(kind: v).frame(width: s * 0.84, height: s * 0.84)
                default:
                    Text(v)
                }
            }
            .frame(width: g.size.width, height: g.size.height)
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

// MARK: - The card

struct AlbumCardView: View {
    let card: AlbumCard
    let look: CardLook
    var width: CGFloat = 100
    var saving = false              // the saving goal: a gold ribbon
    var sold = false                // bought from the stall this round

    private var h: CGFloat { width * 1.4 }
    private var r: CGFloat { width * 0.09 }

    var body: some View {
        ZStack {
            // the metal frame
            RoundedRectangle(cornerRadius: r).fill(frameFill)
            RoundedRectangle(cornerRadius: r).strokeBorder(Color.black.opacity(0.35), lineWidth: max(0.6, width * 0.008))
            RoundedRectangle(cornerRadius: r * 0.7).strokeBorder(Color.white.opacity(look == .grey ? 0.55 : 0.6), lineWidth: max(0.5, width * 0.006))
                .padding(width * 0.03)
            VStack(spacing: width * 0.035) {
                window
                namePlate
            }
            .padding(width * 0.06)
            if (card.tier == .r || card.tier == .l) && look == .gold { Shimmer(radius: r) }
            if look == .tarnished { Patina(radius: r) }
        }
        .frame(width: width, height: h)
        .overlay(alignment: .topLeading) { pips.padding(width * 0.085) }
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
        .shadow(color: .black.opacity(0.35), radius: width * 0.04, y: width * 0.03)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(card.name) card, \(lookWord)")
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

    private var window: some View {
        let (a, b) = PageTint.colors(card.page)
        return ZStack {
            RoundedRectangle(cornerRadius: r * 0.6)
                .fill(LinearGradient(colors: [a, b], startPoint: .top, endPoint: .bottom))
            RadialGradient(colors: [Color.white.opacity(0.35), .clear], center: .init(x: 0.5, y: 0.4),
                           startRadius: 0, endRadius: width * 0.5)
            // grey: the picture waits as a shadow (a "who's that?") until its question is answered
            CardArt(spec: card.art, tint: Color(hex: 0xf7dc8a)).padding(width * 0.05)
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
            .font(luCinzel(max(7.5, width * 0.105), bold: true))
            .foregroundStyle(look == .grey ? Color(hex: 0x3a3f47) : Fr.ink)
            .lineLimit(2).minimumScaleFactor(0.6).multilineTextAlignment(.center)
            .frame(maxWidth: .infinity).frame(height: width * 0.27)
            .background(RoundedRectangle(cornerRadius: r * 0.5)
                .fill(look == .grey ? Color(hex: 0xe9ebee) : Fr.parchment))
    }

    /// Tier pips: one, two or three gems; a laurel for the Wonders.
    private var pips: some View {
        HStack(spacing: width * 0.02) {
            if card.tier == .l {
                Image(systemName: "laurel.leading").font(.system(size: width * 0.11, weight: .bold))
                    .foregroundStyle(Color(hex: 0xfff2b8))
            } else {
                ForEach(0..<(card.tier == .c ? 1 : card.tier == .u ? 2 : 3), id: \.self) { _ in
                    Circle().fill(card.tier == .r ? Color(hex: 0xe0465a) : (card.tier == .u ? Color(hex: 0x4fa6cf) : Color(hex: 0xf6ecd4)))
                        .frame(width: width * 0.065, height: width * 0.065)
                        .overlay(Circle().stroke(Color.black.opacity(0.35), lineWidth: 0.6))
                }
            }
        }
        .opacity(look == .empty ? 0 : 1)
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

/// An empty slot on a page: a dented outline that says which tier will fill it.
struct EmptySlotView: View {
    let card: AlbumCard
    var width: CGFloat = 84
    var showArt = false          // the Wonders page shows what's to come as a dark silhouette
    var body: some View {
        let r = width * 0.09
        ZStack {
            RoundedRectangle(cornerRadius: r).fill(Color.black.opacity(0.22))
            RoundedRectangle(cornerRadius: r)
                .strokeBorder(Color(hex: card.gold ? 0xd9a944 : 0xe9d6ad).opacity(0.45),
                              style: StrokeStyle(lineWidth: 1.5, dash: [5, 4]))
            if showArt {
                CardArt(spec: card.art).padding(width * 0.16).colorMultiply(.black).opacity(0.55)
            } else {
                Text("?").font(luCinzel(width * 0.38, bold: true)).foregroundStyle(Color.white.opacity(0.16))
            }
        }
        .frame(width: width, height: width * 1.4)
        .accessibilityLabel("Empty space for a card")
    }
}

/// A slow diagonal glint across a rare card.
private struct Shimmer: View {
    let radius: CGFloat
    var body: some View {
        TimelineView(.animation(minimumInterval: 1 / 30)) { tl in
            let t = tl.date.timeIntervalSinceReferenceDate
            let ph = CGFloat((t * 0.35).truncatingRemainder(dividingBy: 1.6)) - 0.3   // pause between sweeps
            GeometryReader { g in
                LinearGradient(stops: [.init(color: .clear, location: 0), .init(color: Color.white.opacity(0.55), location: 0.5),
                                       .init(color: .clear, location: 1)], startPoint: .leading, endPoint: .trailing)
                    .frame(width: g.size.width * 0.35, height: g.size.height * 1.6)
                    .rotationEffect(.degrees(20))
                    .offset(x: g.size.width * ph * 1.3 - g.size.width * 0.2, y: -g.size.height * 0.3)
                    .blendMode(.overlay)
            }
            .clipShape(RoundedRectangle(cornerRadius: radius))
            .allowsHitTesting(false)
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
