import SwiftUI

// The Draw studio. A child builds a picture part by part (DrawLibrary), colours it
// in, adds stickers, and watches it come alive — then it is kept on their fridge.
//
// What v1 got wrong, and what this does instead:
//  • Ink only appeared on the path; anywhere else the finger left nothing, which
//    reads as "broken" to a three-year-old. Here the finger ALWAYS leaves crayon.
//  • The finished picture was covered by an emoji. Here the child's own wobbly
//    line IS the picture, and it is the thing that moves.
//  • There was no goal and the demo was gone in a second. Here a small finished
//    picture sits in the corner, and a hand shows each part slowly, again when idle.
//  • Nothing was kept. Here every picture goes on the fridge (My Drawings).

// MARK: - saved drawings

struct SavedDrawing: Codable, Identifiable, Equatable {
    var id = UUID()
    var picture: String?          // nil = a blank-page drawing
    var date = Date()
    var lines: [Line] = []
    var fills: [Int: UInt] = [:]  // part index → colour
    var stickers: [Placed] = []
    /// Choose-your-own picks: part index → option. Optional so older saves still load.
    var choices: [Int: Int]? = nil

    struct Line: Codable, Equatable {
        var colour: UInt
        var width: CGFloat         // in unit space
        var points: [CGPoint]      // unit space (0–1 square)
        var part: Int? = nil       // a traced part's outline; nil = a scribble
        var inside: Int? = nil     // a scribble drawn inside this (closed) part
    }
    struct Placed: Codable, Equatable {
        var emoji: String
        var at: CGPoint
        var size: CGFloat
    }
}

/// Every drawing a child has kept, per profile, as JSON in Application Support.
@Observable
final class DrawingStore {
    static let shared = DrawingStore()
    private(set) var drawings: [SavedDrawing] = []
    private var profile: UUID?
    static let limit = 120

    func load(_ id: UUID?) {
        guard id != profile || drawings.isEmpty else { return }
        profile = id
        drawings = (try? Data(contentsOf: url(id))).flatMap { try? JSONDecoder().decode([SavedDrawing].self, from: $0) } ?? []
    }
    func keep(_ d: SavedDrawing) {
        drawings.removeAll { $0.id == d.id }
        drawings.insert(d, at: 0)
        if drawings.count > Self.limit { drawings.removeLast(drawings.count - Self.limit) }
        save()
    }
    func remove(_ d: SavedDrawing) { drawings.removeAll { $0.id == d.id }; save() }
    func removeAll(for id: UUID?) {
        try? FileManager.default.removeItem(at: url(id))
        if id == profile { drawings = [] }
    }
    private func save() {
        if let d = try? JSONEncoder().encode(drawings) { try? d.write(to: url(profile), options: .atomic) }
    }
    private func url(_ id: UUID?) -> URL {
        let dir = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        return dir.appendingPathComponent("drawings-\(id?.uuidString ?? "default").json")
    }
}

extension DrawLibrary {
    /// The finished example: ideal lines in each part's ink, closed parts in their
    /// colour, stickers in place. Shown small, as the goal, and on the hub.
    static func example(_ p: DrawPicture) -> SavedDrawing {
        var d = SavedDrawing(picture: p.name)
        let strokes = p.strokes
        for i in p.parts.indices where p.parts[i].kind != .given {
            if let f = p.parts[i].fill, p.parts[i].closed { d.fills[i] = f }
            d.lines.append(.init(colour: p.parts[i].ink ?? Crayon.ink, width: DrawArt.inkWidth,
                                 points: strokes[i].first?.points ?? [], part: i))
        }
        d.stickers = p.stickers.compactMap { s in s.at.map { .init(emoji: s.emoji, at: $0, size: s.size) } }
        return d
    }
}

// MARK: - rendering

/// Draws a SavedDrawing (and its picture's given parts and colour regions) into a
/// square. `alive` runs the picture's motion, wiggles and particles.
struct DrawArt: View {
    let drawing: SavedDrawing
    var alive = false
    /// Faint guides for parts still to draw (the tracing view uses this).
    var guides: [Int] = []
    /// The part being traced right now, drawn as a dotted line over its guide.
    var current: Int? = nil
    var liveInk: [[CGPoint]] = []
    var liveColour: UInt = Crayon.ink
    var liveFaint: [CGPoint] = []
    /// A fill that has just been poured: it spreads out from the finger.
    var pour: Pour? = nil
    /// Paint the picture's scene (sky and ground) behind it — finished pictures only.
    var scenery = false
    struct Pour: Equatable { let part: Int; let at: CGPoint; let start: Date }

    static let inkWidth: CGFloat = 0.034
    static let paleInk = Color(hex: 0xA9B4BF)

    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    private var picture: DrawPicture? { drawing.picture.flatMap(DrawLibrary.find) }

    /// DEBUG `-drawtime t`: every living picture holds still at that moment, so both
    /// apps can be photographed with the fish (or the snow) in the same place.
    static let frozenT: Double? = {
        #if DEBUG
        let a = ProcessInfo.processInfo.arguments
        if let i = a.firstIndex(of: "-drawtime"), i + 1 < a.count { return Double(a[i + 1]) }
        #endif
        return nil
    }()

    var body: some View {
        // Reduce Motion: the finished picture holds still (no bobbing, no falling snow).
        let alive = alive && !reduceMotion
        let pouring = pour.map { Date().timeIntervalSince($0.start) < 0.6 } ?? false
        TimelineView(.animation(minimumInterval: 1 / 30, paused: (!alive || Self.frozenT != nil) && !pouring)) { tl in
            let t = Self.frozenT ?? tl.date.timeIntervalSinceReferenceDate
            Canvas { ctx, size in
                let side = min(size.width, size.height)
                let ox = (size.width - side) / 2, oy = (size.height - side) / 2
                func v(_ p: CGPoint) -> CGPoint { CGPoint(x: ox + p.x * side, y: oy + p.y * side) }
                func path(_ pts: [CGPoint], closed: Bool = false) -> Path {
                    var p = Path()
                    guard let f = pts.first else { return p }
                    p.move(to: v(f))
                    for q in pts.dropFirst() { p.addLine(to: v(q)) }
                    if closed { p.closeSubpath() }
                    return p
                }
                let strokes = picture?.strokes(choices: drawing.choices ?? [:]) ?? []

                if scenery, let scene = picture?.scene {
                    let look = scene.look
                    let box = CGRect(x: ox, y: oy, width: side, height: side)
                    let clip = Path(roundedRect: box, cornerRadius: side * 0.04)
                    var bg = ctx
                    bg.clip(to: clip)
                    bg.fill(Path(box), with: .linearGradient(
                        Gradient(colors: [Color(hex: look.top), Color(hex: look.bottom)]),
                        startPoint: CGPoint(x: box.midX, y: box.minY), endPoint: CGPoint(x: box.midX, y: box.maxY)))
                    if let g = look.ground {
                        let gy = box.maxY - side * look.groundHeight
                        var hill = Path()
                        hill.move(to: CGPoint(x: box.minX, y: gy + side * 0.02))
                        hill.addQuadCurve(to: CGPoint(x: box.maxX, y: gy), control: CGPoint(x: box.midX, y: gy - side * 0.05))
                        hill.addLine(to: CGPoint(x: box.maxX, y: box.maxY)); hill.addLine(to: CGPoint(x: box.minX, y: box.maxY))
                        hill.closeSubpath()
                        bg.fill(hill, with: .color(Color(hex: g)))
                    }
                }

                var whole = ctx
                if alive {
                    // A blank-page drawing has no motion of its own; it gently bobs.
                    Self.motion(picture?.motion ?? .bob, t: t, side: side, ctx: &whole,
                                center: CGPoint(x: size.width / 2, y: size.height / 2))
                }
                /// Fill a closed part — spreading from the finger if it was just poured.
                func fillPart(_ g: GraphicsContext, _ i: Int, _ colour: UInt, own: [SavedDrawing.Line]) {
                    // Colour fills the shape the CHILD drew (wobbles and all), so it
                    // neither spills past their line nor leaves white gaps inside it.
                    let mine = own.flatMap(\.points)
                    let shape = path(mine.count >= 12 ? mine : (strokes[i].first?.points ?? []), closed: true)
                    var c = g
                    if let p = pour, p.part == i {
                        let e = min(tl.date.timeIntervalSince(p.start) / 0.45, 1)
                        if e < 1 {
                            let r = side * 1.3 * CGFloat(e * (2 - e)), q = v(p.at)
                            c.clip(to: Path(ellipseIn: CGRect(x: q.x - r, y: q.y - r, width: r * 2, height: r * 2)))
                        }
                    }
                    c.fill(shape, with: .color(Color(hex: colour).opacity(0.92)))
                }

                // 2. Guides for the parts still to draw: wide and faint — where the ink goes.
                for i in guides where i < strokes.count {
                    if let area = picture?.parts[i].area {
                        let box = CGRect(x: ox + area.minX * side, y: oy + area.minY * side,
                                         width: area.width * side, height: area.height * side)
                        whole.stroke(Path(roundedRect: box, cornerRadius: side * 0.03),
                                     with: .color((i == current ? Theme.go : Self.paleInk).opacity(i == current ? 0.8 : 0.4)),
                                     style: StrokeStyle(lineWidth: 2.5, dash: [7, 6]))
                        if i == current {
                            whole.draw(Text("✨").font(.system(size: side * 0.06)), at: CGPoint(x: box.midX, y: box.midY))
                        }
                        continue
                    }
                    let pts = strokes[i].first?.points ?? []
                    if strokes[i].first?.isDot == true, let p = pts.first {
                        let r = side * 0.03
                        whole.fill(Path(ellipseIn: CGRect(x: v(p).x - r, y: v(p).y - r, width: r * 2, height: r * 2)),
                                   with: .color(Self.paleInk.opacity(0.45)))
                    } else {
                        whole.stroke(path(pts), with: .color(Self.paleInk.opacity(i == current ? 0.4 : 0.2)),
                                     style: StrokeStyle(lineWidth: side * (i == current ? 0.075 : 0.05), lineCap: .round, lineJoin: .round))
                    }
                }
                if let c = current, c < strokes.count, strokes[c].first?.isDot == false, picture?.parts[c].area == nil {
                    whole.stroke(path(strokes[c].first?.points ?? []), with: .color(Theme.go.opacity(0.7)),
                                 style: StrokeStyle(lineWidth: 2.5, lineCap: .round, dash: [2, 9]))
                }

                // 3. Scribbles drawn outside every shape sit underneath it all.
                let partCount = picture?.parts.count ?? 0
                for line in drawing.lines where line.part == nil && line.inside == nil {
                    Self.crayon(line, side: side, ctx: whole, path: path)
                }
                // Then each part in drawing order — its fill, the scribbles inside it,
                // its outline — so a later part (the frog's eyes) sits cleanly over an
                // earlier one (his body). A wiggling part moves as one piece.
                for i in 0..<partCount {
                    guard let part = picture?.parts[i] else { continue }
                    var g = whole
                    if alive, let w = part.wiggle {
                        let a = v(w.anchor)
                        g.translateBy(x: a.x, y: a.y)
                        if w.degrees == 0 {
                            // A flap: squash towards the anchor and back (wings).
                            g.scaleBy(x: 0.55 + 0.45 * abs(cos(t * w.speed)), y: 1)
                        } else {
                            g.rotate(by: .degrees(w.degrees * sin(t * w.speed)))
                        }
                        g.translateBy(x: -a.x, y: -a.y)
                    }
                    let own = drawing.lines.filter { $0.part == i }
                    if part.kind == .given {
                        let pts = strokes[i].first?.points ?? []
                        if part.closed, let f = drawing.fills[i] ?? part.fill {
                            if drawing.fills[i] != nil { fillPart(g, i, f, own: []) }
                            else { g.fill(path(pts, closed: true), with: .color(Color(hex: f))) }
                        }
                        g.stroke(path(pts, closed: part.closed),
                                 with: .color(part.ink.map { Color(hex: $0) } ?? Self.paleInk),
                                 style: StrokeStyle(lineWidth: side * 0.022, lineCap: .round, lineJoin: .round))
                    } else if let f = drawing.fills[i], i < strokes.count {
                        fillPart(g, i, f, own: own)
                    }
                    for line in drawing.lines where line.part == nil && line.inside == i {
                        Self.crayon(line, side: side, ctx: g, path: path)
                    }
                    for line in own { Self.crayon(line, side: side, ctx: g, path: path) }
                }

                // 4. The finger, right now: crayon where it counts, faint where it wanders.
                if liveFaint.count > 1 {
                    whole.stroke(path(liveFaint), with: .color(Color(hex: liveColour).opacity(0.25)),
                                 style: StrokeStyle(lineWidth: side * Self.inkWidth * 0.8, lineCap: .round, lineJoin: .round))
                }
                for seg in liveInk where seg.count > 1 {
                    Self.crayon(.init(colour: liveColour, width: Self.inkWidth, points: seg), side: side, ctx: whole, path: path)
                }

                // 5. Stickers.
                for s in drawing.stickers {
                    let fs = s.size * side
                    var sc = whole
                    if alive {
                        let k = Double(abs(s.emoji.hashValue % 7))
                        sc.translateBy(x: 0, y: CGFloat(sin(t * 2 + k)) * side * 0.006)
                    }
                    sc.draw(Text(s.emoji).font(.system(size: fs)), at: v(s.at))
                }

                // 6. Particles (not moved by the picture's own motion).
                if alive, let pic = picture { Self.particles(pic.particles, t: t, side: side, ox: ox, oy: oy, ctx: ctx) }
            }
        }
        .aspectRatio(1, contentMode: .fit)
    }

    /// A waxy crayon line: the colour, a slightly darker edge, a light sheen.
    static func crayon(_ l: SavedDrawing.Line, side: CGFloat, ctx: GraphicsContext,
                       path: ([CGPoint], Bool) -> Path) {
        let w = l.width * side
        let c = Color(hex: l.colour)
        if l.points.count == 1, let p = l.points.first {
            let r = w * 0.75
            let dot = path([p], false)
            let at = dot.boundingRect.origin
            ctx.fill(Path(ellipseIn: CGRect(x: at.x - r, y: at.y - r, width: r * 2, height: r * 2)), with: .color(c))
            return
        }
        let p = path(l.points, false)
        ctx.stroke(p, with: .color(c.mixed(with: .black, amount: 0.12)),
                   style: StrokeStyle(lineWidth: w * 1.08, lineCap: .round, lineJoin: .round))
        ctx.stroke(p, with: .color(c), style: StrokeStyle(lineWidth: w, lineCap: .round, lineJoin: .round))
        // Wax grain: broken light flecks along the stroke, like a crayon on paper.
        ctx.stroke(p, with: .color(.white.opacity(0.16)),
                   style: StrokeStyle(lineWidth: w * 0.55, lineCap: .butt, lineJoin: .round, dash: [1.5, 3.5]))
        var edge = ctx
        edge.translateBy(x: w * 0.18, y: w * 0.12)
        edge.stroke(p, with: .color(.white.opacity(0.1)),
                    style: StrokeStyle(lineWidth: w * 0.25, lineCap: .butt, lineJoin: .round, dash: [0.8, 5]))
    }

    static func motion(_ m: DrawMotion, t: Double, side: CGFloat, ctx: inout GraphicsContext, center: CGPoint) {
        func rotate(_ deg: Double, about p: CGPoint) {
            ctx.translateBy(x: p.x, y: p.y); ctx.rotate(by: .degrees(deg)); ctx.translateBy(x: -p.x, y: -p.y)
        }
        switch m {
        case .bob: ctx.translateBy(x: 0, y: CGFloat(sin(t * 2.2)) * side * 0.02)
        case .bounce: ctx.translateBy(x: 0, y: -CGFloat(abs(sin(t * 3.2))) * side * 0.12 + side * 0.04)
        case .float:
            ctx.translateBy(x: CGFloat(sin(t * 0.9)) * side * 0.03, y: CGFloat(sin(t * 1.4)) * side * 0.03)
            rotate(sin(t * 1.1) * 4, about: center)
        case .sway: rotate(sin(t * 1.6) * 4, about: CGPoint(x: center.x, y: center.y + side * 0.45))
        case .drive: ctx.translateBy(x: CGFloat(sin(t * 1.2)) * side * 0.08, y: CGFloat(abs(sin(t * 9))) * -side * 0.006)
        case .swim:
            ctx.translateBy(x: CGFloat(sin(t * 1.3)) * side * 0.08, y: CGFloat(sin(t * 2.6)) * side * 0.015)
        case .rock: rotate(sin(t * 2.0) * 5, about: CGPoint(x: center.x, y: center.y + side * 0.3))
        case .pulse:
            let s = 1 + 0.04 * sin(t * 3)
            ctx.translateBy(x: center.x, y: center.y); ctx.scaleBy(x: s, y: s); ctx.translateBy(x: -center.x, y: -center.y)
        case .crawl: ctx.translateBy(x: CGFloat(sin(t * 0.6)) * -side * 0.06, y: 0)
        case .launch:
            // A rumble, rising and settling smoothly — never a snap back.
            ctx.translateBy(x: CGFloat(sin(t * 40)) * side * 0.004, y: -CGFloat(0.5 - 0.5 * cos(t * 1.1)) * side * 0.07)
        case .still: break
        }
    }

    static func particles(_ kind: DrawParticles, t: Double, side: CGFloat, ox: CGFloat, oy: CGFloat, ctx: GraphicsContext) {
        func v(_ x: Double, _ y: Double) -> CGPoint { CGPoint(x: ox + CGFloat(x) * side, y: oy + CGFloat(y) * side) }
        func seeded(_ i: Int) -> Double { let x = sin(Double(i) * 12.9898) * 43758.5453; return x - floor(x) }
        func glyph(_ s: String, _ size: CGFloat, _ at: CGPoint, _ opacity: Double = 1) {
            var c = ctx; c.opacity = opacity
            c.draw(Text(s).font(.system(size: size)), at: at)
        }
        switch kind {
        case .none: break
        case .rain:
            for i in 0..<14 {
                let x = 0.08 + seeded(i) * 0.84, speed = 0.5 + seeded(i + 40) * 0.3
                let y = (t * speed + seeded(i + 80)).truncatingRemainder(dividingBy: 1) * 0.5 + 0.48
                var p = Path(); p.move(to: v(x, y)); p.addLine(to: v(x - 0.01, y + 0.05))
                ctx.stroke(p, with: .color(Color(hex: 0x3B8ED0).opacity(0.55)), style: StrokeStyle(lineWidth: 3, lineCap: .round))
            }
        case .snow:
            for i in 0..<22 {
                let x = seeded(i) + sin(t * 0.8 + Double(i)) * 0.03
                let y = (t * (0.06 + seeded(i + 9) * 0.05) + seeded(i + 30)).truncatingRemainder(dividingBy: 1)
                let r = side * (0.008 + seeded(i + 60) * 0.008)
                let p = v(x.truncatingRemainder(dividingBy: 1), y)
                ctx.fill(Path(ellipseIn: CGRect(x: p.x - r, y: p.y - r, width: r * 2, height: r * 2)),
                         with: .color(Color(hex: 0x9FC6E8).opacity(0.85)))
            }
        case .bubbles:
            for i in 0..<9 {
                let y = 1 - (t * (0.08 + seeded(i) * 0.06) + seeded(i + 20)).truncatingRemainder(dividingBy: 1)
                let x = 0.1 + seeded(i + 40) * 0.8 + sin(t * 2 + Double(i)) * 0.02
                let r = side * (0.015 + seeded(i + 70) * 0.02)
                let p = v(x, y)
                ctx.stroke(Path(ellipseIn: CGRect(x: p.x - r, y: p.y - r, width: r * 2, height: r * 2)),
                           with: .color(Color(hex: 0x3B8ED0).opacity(0.45)), lineWidth: 2)
            }
        case .sparkles, .stars:
            for i in 0..<10 {
                let phase = (t * 0.7 + seeded(i)).truncatingRemainder(dividingBy: 1)
                let a = sin(phase * .pi)
                glyph(kind.isStars ? "⭐️" : "✨", side * 0.05 * CGFloat(0.6 + a * 0.5),
                      v(0.06 + seeded(i + 5) * 0.88, 0.06 + seeded(i + 15) * 0.88), a)
            }
        case .hearts:
            for i in 0..<6 {
                let f = (t * 0.18 + seeded(i)).truncatingRemainder(dividingBy: 1)
                glyph("❤️", side * 0.05, v(0.15 + seeded(i + 3) * 0.7 + sin(t + Double(i)) * 0.03, 0.95 - f * 0.9), 1 - f)
            }
        case .leaves:
            for i in 0..<6 {
                let f = (t * 0.12 + seeded(i)).truncatingRemainder(dividingBy: 1)
                var c = ctx
                let p = v(0.1 + seeded(i + 7) * 0.8 + sin(t * 1.5 + Double(i)) * 0.05, f)
                c.translateBy(x: p.x, y: p.y); c.rotate(by: .degrees(sin(t * 2 + Double(i)) * 40))
                c.opacity = sin(f * .pi)
                c.draw(Text("🍃").font(.system(size: side * 0.05)), at: .zero)
            }
        case .smoke(let from):
            for i in 0..<5 {
                let f = (t * 0.25 + Double(i) / 5).truncatingRemainder(dividingBy: 1)
                let r = side * (0.02 + f * 0.05)
                let p = v(Double(from.x) + f * 0.08 + sin(t + Double(i)) * 0.015, Double(from.y) - f * 0.22)
                ctx.fill(Path(ellipseIn: CGRect(x: p.x - r, y: p.y - r, width: r * 2, height: r * 2)),
                         with: .color(Color(hex: 0xB8C2CC).opacity(0.6 * (1 - f))))
            }
        }
    }
}

private extension DrawParticles {
    var isStars: Bool { if case .stars = self { return true }; return false }
}

// MARK: - the guided picture

struct GuidedDrawView: View {
    /// The picture to start with. "Next" swaps pictures in place rather than
    /// pushing another screen, so Back always goes straight home.
    let start: DrawPicture
    /// Whether ▶ moves on to the following picture (the hub) — not in a Play session.
    var chain = false

    init(picture: DrawPicture, next: DrawPicture? = nil) {
        start = picture
        chain = next != nil
    }

    @Environment(Progress.self) private var progress
    @Environment(\.dismiss) private var dismiss
    @Environment(\.session) private var session
    private let store = DrawingStore.shared

    enum Phase { case trace, colour, alive }
    @State private var phase: Phase = .trace
    @State private var drawing = SavedDrawing()
    @State private var order: [Int] = []          // traceable part indices, in order
    @State private var step = 0                   // index into order
    @State private var progressPt = 0             // points traced along the current part
    @State private var ink: [CGPoint] = []        // the current part's crayon so far
    @State private var faint: [CGPoint] = []      // this touch, off the path
    @State private var touching = false
    @State private var started = false
    @State private var nudge = false
    @State private var demo: CGFloat? = nil
    @State private var demoTimer: Timer?
    @State private var idle: Timer?
    @State private var swapped: DrawPicture?
    @State private var colourState = ColourTools.State()
    @State private var needsLift = false          // a part just finished under this finger
    @State private var segs: [[CGPoint]] = []     // the current part's earlier touches
    @State private var visited: Set<Int> = []     // points of the current part the finger has been along
    @State private var reversed = false           // a closed shape being drawn the other way round
    @State private var freeToken = 0              // a new touch keeps a free part open
    @State private var colourReady = true         // short grace after the switch to colouring
    @State private var hop = false                // tap a finished picture: it jumps
    @Environment(\.verticalSizeClass) private var vClass
    @State private var hintAt: CGPoint?           // colouring hint: a tapping hand here
    @State private var hintTimer: Timer?

    private var picture: DrawPicture { swapped ?? start }
    private var next: DrawPicture? { chain ? DrawLibrary.after(picture) : nil }
    private var strokes: [[Strokes.Stroke]] { picture.strokes(choices: drawing.choices ?? [:]) }
    /// The current part is waiting for the child to choose its shape.
    private var choosing: Bool {
        guard let p = currentPart, picture.parts[p].options != nil else { return false }
        return drawing.choices?[p] == nil
    }
    private var currentPart: Int? { step < order.count ? order[step] : nil }

    var body: some View {
        ZStack {
            Skin.current.appGround.ignoresSafeArea()
            if vClass == .compact {
                // iPhone in landscape: canvas and tools side by side.
                HStack(spacing: 16) {
                    canvasCard.aspectRatio(1, contentMode: .fit)
                    VStack { Spacer(minLength: 70); tray; Spacer() }.frame(maxWidth: 380)
                }
                .padding(.horizontal, 56).padding(.vertical, 8)
            } else {
                VStack(spacing: 14) {
                    Spacer(minLength: 78)
                    // Square: the drawing (and its scene) fills the card — no empty bands.
                    canvasCard.aspectRatio(1, contentMode: .fit)
                    Spacer(minLength: 4)
                    tray.frame(minHeight: 120)
                }
                // In a Play session the session's skip button and dots sit along the
                // bottom edge; without room for them, skip covered the ✓ (Finished).
                .padding(.horizontal, 16).padding(.bottom, session == nil ? 12 : 56)
            }
        }
        .overlay(alignment: .topLeading) { BackChevron { dismiss() }.padding(.leading, 10).padding(.top, 6) }
        .overlay(alignment: .topTrailing) { goal.padding(.trailing, 12).padding(.top, 4) }
        .toolbar(.hidden, for: .navigationBar)
        .noBackSwipe()
        .onAppear(perform: begin)
        .onDisappear { stopDemo(); idle?.invalidate(); hintTimer?.invalidate() }
        .onChange(of: colourState.pour) { _, p in
            guard p != nil else { return }
            hintAt = nil
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.65) { if colourState.pour == p { colourState.pour = nil } }
        }
    }

    // MARK: layout

    private var canvasCard: some View {
        GeometryReader { geo in
            let side = min(geo.size.width, geo.size.height)
            let ox = (geo.size.width - side) / 2, oy = (geo.size.height - side) / 2
            ZStack {
                DrawArt(drawing: drawing, alive: phase == .alive,
                        guides: phase == .trace ? Array(order[step...]) : [],
                        current: phase == .trace ? currentPart : nil,
                        liveInk: phase == .trace ? segs + [ink] : [colourState.scribble],
                        liveColour: phase == .trace ? traceInk : colourState.colour,
                        liveFaint: faint, pour: colourState.pour, scenery: phase == .alive)
                    .scaleEffect(hop ? 1.07 : 1).offset(y: hop ? -side * 0.05 : 0)
                if let h = hintAt {
                    TapHint().position(x: ox + h.x * side, y: oy + h.y * side).allowsHitTesting(false)
                }
                if phase == .trace, !choosing, let p = currentPart, picture.parts[p].kind != .free { marker(p, side: side, ox: ox, oy: oy) }
                if let d = demo, let p = currentPart, let pts = strokes[p].first?.points, !pts.isEmpty {
                    let q = pts[min(Int(d * CGFloat(pts.count - 1)), pts.count - 1)]
                    Text("👆").font(.system(size: side * 0.11))
                        .position(x: ox + q.x * side + side * 0.02, y: oy + q.y * side + side * 0.05)
                        .allowsHitTesting(false)
                }
                if phase == .alive { ReadItCelebration(accent: Theme.go).allowsHitTesting(false) }
            }
            .frame(width: geo.size.width, height: geo.size.height)
            .contentShape(Rectangle())
            .accessibilityElement(children: .ignore)
            .accessibilityIdentifier("drawCanvas")
            .accessibilityValue(phase == .trace ? "trace \(step)" : (phase == .colour ? "colour" : "alive"))
            .gesture(traceGesture(side: side, ox: ox, oy: oy))
            .simultaneousGesture(TapGesture().onEnded {
                guard phase == .alive else { return }
                Buzz.pick()
                withAnimation(.spring(response: 0.22, dampingFraction: 0.35)) { hop = true }
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.22) {
                    withAnimation(.spring(response: 0.35, dampingFraction: 0.45)) { hop = false }
                }
                sayWord()
            })
            .simultaneousGesture(ColourTools.gesture(enabled: phase == .colour && !needsLift && colourReady, state: $colourState, drawing: $drawing,
                                                     picture: picture, side: side, ox: ox, oy: oy))
        }
        .padding(10)
        .modifier(CardSurfaceStyle(skin: Skin.current))
    }

    private var goal: some View {
        DrawArt(drawing: DrawLibrary.example(picture))
            .frame(width: 56, height: 56)
            .padding(6)
            .background(Skin.live.card, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
            .shadow(color: .black.opacity(0.1), radius: 4, y: 2)
            .opacity(phase == .alive ? 0 : 1)
            .accessibilityLabel("The picture: \(picture.name)")
    }

    @ViewBuilder private var tray: some View {
        switch phase {
        case .trace where choosing:
            if let p = currentPart, let opts = picture.parts[p].options {
                HStack(spacing: 18) {
                    ForEach(opts.indices, id: \.self) { k in
                        Button {
                            var c = drawing.choices ?? [:]; c[p] = k; drawing.choices = c
                            Buzz.pick()
                            DispatchQueue.main.asyncAfter(deadline: .now() + 0.3) { runDemo() }
                        } label: {
                            OptionPreview(path: opts[k], ink: picture.parts[p].ink ?? Crayon.ink)
                                .frame(width: 84, height: 84).padding(10)
                                .background(Skin.live.card, in: RoundedRectangle(cornerRadius: 22, style: .continuous))
                                .overlay(RoundedRectangle(cornerRadius: 22, style: .continuous)
                                    .stroke(Theme.go.opacity(0.5), lineWidth: 2))
                                .shadow(color: .black.opacity(0.08), radius: 5, y: 3)
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel("Choice \(k + 1)")
                    }
                }
                .frame(maxWidth: .infinity)
            }
        case .trace:
            HStack(spacing: 16) {
                Button { runDemo() } label: {
                    Text("👆").font(.system(size: 30)).frame(width: 64, height: 64)
                        .background(Skin.live.card, in: Circle())
                        .shadow(color: .black.opacity(0.08), radius: 4, y: 2)
                }
                .buttonStyle(.plain).accessibilityLabel("Show me how")
                // How many parts to go: one dot each, filled as they're drawn.
                HStack(spacing: 6) {
                    ForEach(order.indices, id: \.self) { i in
                        Circle().fill(i < step ? Theme.go : Skin.live.onSkySoft.opacity(0.3))
                            .frame(width: i == step ? 14 : 10, height: i == step ? 14 : 10)
                    }
                }
                .frame(maxWidth: .infinity)
            }
        case .colour:
            ColourTools.Tray(state: $colourState, drawing: $drawing,
                             stickers: picture.stickers, done: finish)
        case .alive:
            VStack(spacing: 12) {
                Button { sayWord() } label: {
                    phonics(picture.name, size: 46).padding(.horizontal, 18)
                }
                .buttonStyle(.plain)
                HStack(spacing: 22) {
                    if session == nil {
                        roundButton("arrow.counterclockwise", tint: Skin.live.cardInk, filled: false) { again() }
                            .accessibilityLabel("Draw it again")
                    }
                    roundButton(session == nil && next == nil ? "checkmark" : "play.fill", tint: Theme.go, filled: true) {
                        if let session { session.scored() }
                        else if let next { swapped = next; reset(); begin() }
                        else { dismiss() }
                    }
                    .accessibilityLabel("Next")
                }
            }
        }
    }

    private func roundButton(_ symbol: String, tint: Color, filled: Bool, _ action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: symbol).font(.system(size: filled ? 30 : 22, weight: .heavy))
                .foregroundStyle(filled ? .white : tint)
                .frame(width: filled ? 78 : 60, height: filled ? 78 : 60)
                .background(filled ? AnyShapeStyle(tint) : AnyShapeStyle(Skin.live.card), in: Circle())
                .shadow(color: .black.opacity(0.12), radius: 6, y: 3)
        }
        .buttonStyle(.plain)
    }

    /// Green dot where the finger goes next, with an arrow the way the line runs.
    @ViewBuilder private func marker(_ part: Int, side: CGFloat, ox: CGFloat, oy: CGFloat) -> some View {
        if let s = strokes[part].first, !s.points.isEmpty {
            let pts = points(part)
            let at = pts[min(progressPt, pts.count - 1)]
            let p = CGPoint(x: ox + at.x * side, y: oy + at.y * side)
            let d = max(34, side * 0.09)
            Circle().fill(Theme.go).frame(width: d, height: d)
                .overlay(Circle().stroke(.white, lineWidth: 3))
                .shadow(color: Theme.go.opacity(0.5), radius: nudge ? 12 : 4)
                .scaleEffect(nudge ? 1.3 : (touching ? 0.8 : 1))
                .position(p)
                .animation(.spring(response: 0.25, dampingFraction: 0.5), value: nudge)
                .allowsHitTesting(false)
            if !s.isDot, progressPt < pts.count - 4 {
                let ahead = pts[min(progressPt + 5, pts.count - 1)]
                let angle = atan2(ahead.y - at.y, ahead.x - at.x)
                Image(systemName: "arrowtriangle.right.fill")
                    .font(.system(size: d * 0.45)).foregroundStyle(Theme.go)
                    .rotationEffect(.radians(Double(angle)))
                    .position(x: p.x + cos(angle) * d * 0.95, y: p.y + sin(angle) * d * 0.95)
                    .allowsHitTesting(false)
            }
        }
    }

    // MARK: tracing

    /// The current part's points in the direction the child is going: a closed
    /// shape may be drawn either way round (children do both).
    private func points(_ part: Int) -> [CGPoint] {
        let p = strokes[part].first?.points ?? []
        return reversed ? Array(p.reversed()) : p
    }

    private func traceGesture(side: CGFloat, ox: CGFloat, oy: CGFloat) -> some Gesture {
        DragGesture(minimumDistance: 0)
            .onChanged { v in
                guard phase == .trace, !needsLift, !choosing, let part = currentPart, let s = strokes[part].first, !s.points.isEmpty else { return }
                stopDemo(); armIdle()
                let u = CGPoint(x: (v.location.x - ox) / side, y: (v.location.y - oy) / side)
                let band = max(30 / side, 0.085)
                let fresh = !touching
                var pts = points(part)
                if fresh {
                    touching = true
                    freeToken += 1                       // a new touch keeps a free part open
                    if ink.count > 1 { segs.append(ink) } // each touch is its own line — never bridged
                    ink = []
                    // Start on the dot — or anywhere close to where the line has got to.
                    started = dist(u, pts[min(progressPt, pts.count - 1)]) < band * 2.6
                    // …or, on a closed shape not yet begun, the other way round.
                    if picture.parts[part].closed, progressPt == 0, visited.isEmpty, started {
                        reversed = false
                    }
                    if !started { pulse() }
                }
                if let area = picture.parts[part].area {
                    // Free drawing inside the area: any lines, the child's own. It stays
                    // open across lifts (grass is many blades) until the child pauses.
                    if fresh { started = area.insetBy(dx: -0.06, dy: -0.06).contains(u) }
                    if started {
                        if let last = ink.last { if dist(last, u) > 0.006 { ink.append(u) } } else { ink.append(u) }
                    } else { faint.append(u) }
                    return
                }
                if s.isDot {
                    // Generous — but a tap nearer another dot still to come is for that one.
                    let others = order[(step + 1)...].compactMap { i in strokes[i].first.flatMap { $0.isDot ? $0.points.first : nil } }
                    let d = dist(u, s.points[0])
                    if d < band * 2, !others.contains(where: { dist(u, $0) < d }) { completePart(part, lines: [[s.points[0]]]) }
                    else { faint.append(u) }
                    return
                }
                guard started else { faint.append(u); return }
                // Closed shape, first moves: if the finger is heading round the other way, flip.
                if picture.parts[part].closed, progressPt < 3, visited.count < 4 {
                    let back = Array(s.points.reversed())
                    let fwdHit = (1..<min(12, pts.count)).contains { dist(u, pts[$0]) < band * 0.7 }
                    let backHit = (1..<min(12, back.count)).contains { dist(u, back[$0]) < band * 0.7 }
                    if backHit && !fwdHit && !reversed { reversed = true; pts = back }
                    else if fwdHit && !backHit && reversed { reversed = false; pts = s.points }
                }
                // Forward only, never back — and never further ahead than a short reach
                // ALONG the line, so a quick swipe can't skip round a small circle.
                let cum = arcLengths(pts)
                let window = (progressPt + 1 ..< pts.count).prefix { cum[$0] - cum[progressPt] <= 0.12 }
                if let j = window.last(where: { dist(u, pts[$0]) < band }) { progressPt = j }
                // Which parts of the line the finger has actually been along.
                var touched = false
                for k in pts.indices where dist(u, pts[k]) < band * 0.9 { visited.insert(reversed ? pts.count - 1 - k : k); touched = true }
                if touched || dist(u, pts[min(progressPt, pts.count - 1)]) < band * 1.3 {
                    // The child's own line, from where their finger actually is.
                    if let last = ink.last { if dist(last, u) > 0.006 { ink.append(u) } } else { ink.append(u) }
                } else {
                    faint.append(u)
                }
                // Done at the end — and only if most of the way was really travelled.
                if progressPt >= pts.count - 2, Double(visited.count) >= Double(pts.count) * 0.6 {
                    var lines = segs + (ink.count > 1 ? [ink] : [])
                    let total = lines.reduce(CGFloat(0)) { $0 + arcLengths($1).last! }
                    // Too little of the child's own line to keep? Use the guide's shape.
                    if total < (cum.last ?? 0) * 0.4 { lines = [pts] }
                    // A quick finger finishes a little short; carry the crayon home.
                    let end = pts[pts.count - 1]
                    if var last = lines.popLast() {
                        if let e = last.last, dist(e, end) < band * 1.6 { last.append(end) }
                        lines.append(last)
                    }
                    completePart(part, lines: lines)
                }
            }
            .onEnded { _ in
                if phase == .trace, let part = currentPart, picture.parts[part].kind == .free {
                    if ink.count > 1 { segs.append(ink) }
                    ink = []
                    // A free part is done when the child stops drawing for a moment.
                    let total = segs.reduce(CGFloat(0)) { $0 + arcLengths($1).last! }
                    if total > 0.18 {
                        let token = freeToken
                        DispatchQueue.main.asyncAfter(deadline: .now() + 1.6) {
                            if token == freeToken, !touching, currentPart == part { completePart(part, lines: segs) }
                        }
                    }
                }
                touching = false; started = false; faint = []; needsLift = false
            }
    }

    /// Distance along a line to each of its points.
    private func arcLengths(_ pts: [CGPoint]) -> [CGFloat] {
        var out: [CGFloat] = [0]
        for (a, b) in zip(pts, pts.dropFirst()) { out.append(out.last! + dist(a, b)) }
        return out
    }

    private func completePart(_ part: Int, lines: [[CGPoint]]) {
        for l in lines where !l.isEmpty {
            drawing.lines.append(.init(colour: picture.parts[part].ink ?? Crayon.ink, width: DrawArt.inkWidth,
                                       points: l, part: part))
        }
        ink = []; segs = []; faint = []; progressPt = 0; started = false; visited = []; reversed = false
        needsLift = touching  // the next part starts with a new touch
        Buzz.pick()
        Voice.shared.chime()
        step += 1
        if step >= order.count {
            idle?.invalidate()
            colourReady = false
            withAnimation(.spring(response: 0.4, dampingFraction: 0.7)) { phase = .colour }
            // A short grace: the tail of the last stroke must not land as colouring.
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.6) { colourReady = true }
            colourState.colour = picture.parts.first(where: { $0.closed && $0.kind != .given })?.fill ?? Crayon.colours[0]
            if colourState.colour == 0xFFFFFF { colourState.colour = Crayon.colours[4] }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) { Voice.shared.say("Now color it in!") }
            colourState.acted = Date()
            armColourHint()
        } else if let say = currentPart.flatMap({ picture.parts[$0].say }) {
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) { Voice.shared.say(say) }
        } else {
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) { if demo == nil && !touching { runDemo() } }
        }
    }

    /// A point inside shape `i` that no later shape covers (the wall, not the door).
    private func openPoint(in i: Int) -> CGPoint? {
        guard let pts = strokes[i].first?.points, !pts.isEmpty else { return nil }
        func shape(_ k: Int) -> Path {
            var p = Path(); let q = strokes[k].first?.points ?? []
            if let f = q.first { p.move(to: f); q.dropFirst().forEach { p.addLine(to: $0) }; p.closeSubpath() }
            return p
        }
        let me = shape(i)
        let above = picture.parts.indices.filter { $0 > i && picture.parts[$0].closed }.map(shape)
        let xs = pts.map(\.x), ys = pts.map(\.y)
        let (x0, x1, y0, y1) = (xs.min()!, xs.max()!, ys.min()!, ys.max()!)
        let c = CGPoint(x: (x0 + x1) / 2, y: (y0 + y1) / 2)
        var candidates: [CGPoint] = []
        for gx in 0...8 { for gy in 0...8 {
            candidates.append(CGPoint(x: x0 + (x1 - x0) * CGFloat(gx) / 8, y: y0 + (y1 - y0) * CGFloat(gy) / 8))
        } }
        return candidates
            .filter { p in me.contains(p) && !above.contains { $0.contains(p) } }
            .min { dist($0, c) < dist($1, c) }
    }

    /// Colouring, stalled: show a tapping hand on a shape still to colour, and say how.
    private func armColourHint() {
        hintTimer?.invalidate()
        hintTimer = Timer.scheduledTimer(withTimeInterval: 1.5, repeats: true) { t in
            guard phase == .colour else { t.invalidate(); return }
            guard Date().timeIntervalSince(colourState.acted) > 7, hintAt == nil else { return }
            let empty = picture.parts.indices.first { picture.parts[$0].closed && picture.parts[$0].kind != .given && drawing.fills[$0] == nil }
            if let i = empty, let at = openPoint(in: i) {
                hintAt = at
                Voice.shared.say("Tap a shape to color it in.")
            } else {
                Voice.shared.say("Tap the check when it's finished.")
            }
            colourState.acted = Date()
            DispatchQueue.main.asyncAfter(deadline: .now() + 3) { hintAt = nil }
        }
    }

    private func pulse() {
        nudge = true
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.3) { nudge = false }
    }

    private func dist(_ a: CGPoint, _ b: CGPoint) -> CGFloat { hypot(a.x - b.x, a.y - b.y) }

    // MARK: the hand demo — slow enough to follow, and again whenever the child pauses

    private func runDemo() {
        stopDemo()
        guard phase == .trace, let part = currentPart, let s = strokes[part].first else { return }
        if picture.parts[part].kind == .free || choosing { return }
        let length = zip(s.points, s.points.dropFirst()).reduce(0) { $0 + dist($1.0, $1.1) }
        let duration = s.isDot ? 0.8 : max(1.1, Double(length) / 0.32)
        demo = 0
        let start = Date()
        demoTimer = Timer.scheduledTimer(withTimeInterval: 1 / 60, repeats: true) { _ in
            let f = Date().timeIntervalSince(start) / duration
            if f >= 1.25 { stopDemo(); armIdle() } else { demo = CGFloat(min(f, 1)) }
        }
    }
    private func stopDemo() { demoTimer?.invalidate(); demoTimer = nil; demo = nil }
    private func armIdle() {
        idle?.invalidate()
        idle = Timer.scheduledTimer(withTimeInterval: 5, repeats: false) { _ in
            if phase == .trace && !touching { runDemo() }
        }
    }

    // MARK: flow

    private func begin() {
        guard order.isEmpty else { return }
        DrawingStore.shared.load(progress.profileID)
        drawing = SavedDrawing(picture: picture.name)
        order = picture.traceable
        #if DEBUG
        // Screenshots: `-drawstate colour|alive` starts with the example already traced.
        let a = ProcessInfo.processInfo.arguments
        if let i = a.firstIndex(of: "-drawstate"), i + 1 < a.count {
            let ex = DrawLibrary.example(picture)
            drawing.lines = ex.lines
            step = order.count
            if a[i + 1] == "choose", let c = order.firstIndex(where: { picture.parts[$0].options != nil }) {
                // Every part before the first choose-your-own one already traced, as
                // the example draws it (a finger in a UI test leaves corners).
                drawing.lines = ex.lines.filter { l in order.prefix(c).contains(l.part ?? -1) }
                step = c
                return
            }
            if a[i + 1] == "part" {
                // Only the first part traced, as the example draws it, so both apps
                // show the same crayon line (a finger or an adb swipe leaves wobbles).
                drawing.lines = ex.lines.filter { $0.part == order.first }
                step = 1
                return
            }
            if a[i + 1] == "freegrass" {
                // Everything traced but the last (free) part — to test free drawing.
                drawing.lines = ex.lines.filter { $0.part != order.last }
                step = order.count - 1
                return
            }
            if a[i + 1] == "alive" { drawing.fills = ex.fills; drawing.stickers = ex.stickers; phase = .alive }
            else { phase = .colour; colourState.colour = Crayon.colours[0] }
            return
        }
        #endif
        Voice.shared.say("Let's draw \(DrawLibrary.withArticle(picture.name))!")
        DispatchQueue.main.asyncAfter(deadline: .now() + 1.6) { if demo == nil && !touching { runDemo() } }
    }

    /// White ink would vanish on the white card while it's being drawn.
    private var traceInk: UInt {
        let c = currentPart.flatMap { picture.parts[$0].ink } ?? Crayon.ink
        return c == 0xFFFFFF ? 0xB8C2CC : c
    }

    private func finish() {
        hintTimer?.invalidate(); hintAt = nil
        Buzz.yes()
        Voice.shared.celebrate()
        drawing.date = Date()
        store.keep(drawing)
        progress.drewPicture(picture.name)
        withAnimation(.spring(response: 0.5, dampingFraction: 0.7)) { phase = .alive }
        DispatchQueue.main.asyncAfter(deadline: .now() + 1.0) { sayWord() }
    }

    private func sayWord() {
        let c = ReadingContent.shared
        if let w = c.words.first(where: { $0.word == picture.name }) {
            Voice.shared.soundOut(c.sounds(of: w), word: w.word, onStep: { _ in })
        } else {
            Voice.shared.say(picture.name)
        }
    }

    private func again() {
        reset()
        drawing = SavedDrawing(picture: picture.name)
        order = picture.traceable
        withAnimation { phase = .trace }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) { runDemo() }
    }

    private func reset() {
        stopDemo(); idle?.invalidate(); hintTimer?.invalidate()
        step = 0; progressPt = 0; ink = []; segs = []; visited = []; reversed = false; faint = []; hintAt = nil; needsLift = false
        colourState = ColourTools.State()
        order = []
        phase = .trace
    }
}

/// One choose-your-own option, drawn by itself and zoomed to fill its button.
private struct OptionPreview: View {
    let path: String
    let ink: UInt
    var body: some View {
        Canvas { ctx, size in
            let pts = Strokes.parse(path).flatMap(\.points)
            guard let first = pts.first else { return }
            let xs = pts.map(\.x), ys = pts.map(\.y)
            let w = max(xs.max()! - xs.min()!, 0.05), h = max(ys.max()! - ys.min()!, 0.05)
            let k = min(size.width / w, size.height / h) * 0.75
            let ox = size.width / 2 - (xs.min()! + w / 2) * k, oy = size.height / 2 - (ys.min()! + h / 2) * k
            // Curves through the midpoints, not straight lines between the samples:
            // a small option (the sun's "oh") is drawn many times bigger here, and
            // its samples showed as a polygon. Corners (a cat's pointed ear) stay sharp,
            // since the samples are close together.
            let at = { (q: CGPoint) in CGPoint(x: ox + q.x * k, y: oy + q.y * k) }
            let mid = { (a: CGPoint, b: CGPoint) in CGPoint(x: (a.x + b.x) / 2, y: (a.y + b.y) / 2) }
            var p = Path()
            let last = pts[pts.count - 1]
            if pts.count > 3, hypot(last.x - first.x, last.y - first.y) < 0.001 {
                // Closed: smooth all the way round, so the join doesn't show.
                let q = pts.dropLast().map(at)
                p.move(to: mid(q[0], q[1]))
                for i in 1..<q.count { p.addQuadCurve(to: mid(q[i], q[(i + 1) % q.count]), control: q[i]) }
                p.addQuadCurve(to: mid(q[0], q[1]), control: q[0])
            } else {
                p.move(to: at(first))
                for i in pts.indices.dropFirst().dropLast() {
                    p.addQuadCurve(to: mid(at(pts[i]), at(pts[i + 1])), control: at(pts[i]))
                }
                if pts.count > 1 { p.addLine(to: at(last)) }
            }
            ctx.stroke(p, with: .color(Color(hex: ink)), style: StrokeStyle(lineWidth: 7, lineCap: .round, lineJoin: .round))
        }
    }
}

/// A small hand that taps, over a shape waiting to be coloured.
private struct TapHint: View {
    @State private var down = false
    var body: some View {
        Text("👆").font(.system(size: 54))
            .scaleEffect(down ? 0.85 : 1).offset(y: down ? 4 : -6)
            .onAppear { withAnimation(.easeInOut(duration: 0.45).repeatForever(autoreverses: true)) { down = true } }
    }
}

extension DrawLibrary {
    static func withArticle(_ name: String) -> String {
        if name == "rain" { return "the rain" }
        return ("aeiou".contains(name.first ?? "x") ? "an " : "a ") + name
    }

    static func after(_ p: DrawPicture) -> DrawPicture? {
        guard let i = all.firstIndex(where: { $0.name == p.name }), i + 1 < all.count else { return nil }
        return all[i + 1]
    }
    /// The next picture this child hasn't drawn, in order — for Play sessions.
    static func next(for p: Progress) -> DrawPicture {
        all.first { !p.drawings.contains($0.name) } ?? all.dealtElement("draw.next")!
    }
}

// MARK: - colouring in, scribbling, stickers (shared by guided and blank pages)

enum ColourTools {
    struct State {
        var colour: UInt = Crayon.colours[0]
        var scribble: [CGPoint] = []
        var travel: CGFloat = 0
        var moving: Int? = nil          // index of a sticker being dragged
        var moved = false               // the sticker has actually moved (worth an undo step)
        var began = false               // this touch started while colouring was on
        var history: [SavedDrawing] = []
        var pour: DrawArt.Pour? = nil   // the last fill, for the spreading animation
        var acted = Date()              // last time the child did anything (for the idle hint)
    }

    static let generalStickers = ["⭐️", "❤️", "🌸", "🦋", "🐶", "🐱", "🌈", "☀️", "🎈", "🦄", "🐞", "🍓"]

    /// The closed shape under a point, topmost first (given shapes too — the cloud).
    static func shape(at u: CGPoint, in picture: DrawPicture, choices: [Int: Int] = [:]) -> Int? {
        let strokes = picture.strokes(choices: choices)
        for i in picture.parts.indices.reversed() where picture.parts[i].closed {
            let pts = strokes[i].first?.points ?? []
            var p = Path()
            if let f = pts.first { p.move(to: f); pts.dropFirst().forEach { p.addLine(to: $0) }; p.closeSubpath() }
            if p.contains(u) { return i }
        }
        return nil
    }

    static func gesture(enabled: Bool = true, state: Binding<State>, drawing: Binding<SavedDrawing>, picture: DrawPicture?,
                        side: CGFloat, ox: CGFloat, oy: CGFloat) -> some Gesture {
        DragGesture(minimumDistance: 0)
            .onChanged { v in
                // A drag that began while tracing (the finger still down after the
                // last part) must not turn into a scribble now that colouring is on.
                guard enabled else { return }
                let u = CGPoint(x: (v.location.x - ox) / side, y: (v.location.y - oy) / side)
                if !state.wrappedValue.began {
                    state.wrappedValue.began = true
                    state.wrappedValue.acted = Date()
                    // Touching a sticker picks it up; anywhere else is crayon.
                    if let i = drawing.wrappedValue.stickers.lastIndex(where: { hypot($0.at.x - u.x, $0.at.y - u.y) < $0.size * 0.55 }) {
                        state.wrappedValue.moving = i
                    }
                }
                state.wrappedValue.travel = max(state.wrappedValue.travel, hypot(v.translation.width, v.translation.height))
                if let i = state.wrappedValue.moving {
                    guard state.wrappedValue.travel > 4 else { return }
                    if !state.wrappedValue.moved {
                        state.wrappedValue.history.append(drawing.wrappedValue)
                        state.wrappedValue.moved = true
                    }
                    // It may be dragged right off the page — that's how it goes away.
                    drawing.wrappedValue.stickers[i].at = CGPoint(x: min(max(u.x, -0.15), 1.15), y: min(max(u.y, -0.15), 1.15))
                    return
                }
                guard u.x >= -0.02, u.x <= 1.02, u.y >= -0.02, u.y <= 1.02 else { return }
                if let last = state.wrappedValue.scribble.last, hypot(last.x - u.x, last.y - u.y) < 0.004 { return }
                state.wrappedValue.scribble.append(u)
            }
            .onEnded { v in
                guard enabled, state.wrappedValue.began else { return }
                defer {
                    state.wrappedValue.scribble = []; state.wrappedValue.travel = 0
                    state.wrappedValue.moving = nil; state.wrappedValue.moved = false; state.wrappedValue.began = false
                }
                if let i = state.wrappedValue.moving {
                    let at = drawing.wrappedValue.stickers[i].at
                    if at.x < 0.02 || at.x > 0.98 || at.y < 0.02 || at.y > 0.98 {
                        drawing.wrappedValue.stickers.remove(at: i)
                        Buzz.pick()
                    }
                    return
                }
                let u = CGPoint(x: (v.location.x - ox) / side, y: (v.location.y - oy) / side)
                if state.wrappedValue.travel < 12, let picture {
                    // A tap: pour colour into the shape under the finger, or recolour a
                    // line that was tapped.
                    if let i = shape(at: u, in: picture, choices: drawing.wrappedValue.choices ?? [:]) {
                        state.wrappedValue.history.append(drawing.wrappedValue)
                        drawing.wrappedValue.fills[i] = state.wrappedValue.colour
                        state.wrappedValue.pour = .init(part: i, at: u, start: Date())
                        Buzz.pick()
                        Voice.shared.chime()
                        return
                    }
                    if let li = drawing.wrappedValue.lines.lastIndex(where: { l in
                        l.part != nil && l.points.contains { hypot($0.x - u.x, $0.y - u.y) < 0.05 }
                    }) {
                        state.wrappedValue.history.append(drawing.wrappedValue)
                        drawing.wrappedValue.lines[li].colour = state.wrappedValue.colour
                        Buzz.pick()
                        return
                    }
                }
                let pts = state.wrappedValue.scribble
                guard !pts.isEmpty else { return }
                state.wrappedValue.history.append(drawing.wrappedValue)
                drawing.wrappedValue.lines.append(.init(colour: state.wrappedValue.colour,
                                                        width: DrawArt.inkWidth * 1.15, points: pts, part: nil,
                                                        inside: picture.flatMap { shape(at: pts[0], in: $0, choices: drawing.wrappedValue.choices ?? [:]) }))
            }
    }

    /// Crayons, stickers, undo and done — everything big enough for a small finger.
    struct Tray: View {
        @Binding var state: State
        @Binding var drawing: SavedDrawing
        var stickers: [DrawSticker]
        var done: () -> Void

        var body: some View {
            VStack(spacing: 12) {
                GeometryReader { g in
                    let d = min(52, (g.size.width - 12) / CGFloat(Crayon.colours.count) - 8)
                    HStack(spacing: 8) {
                        ForEach(Crayon.colours, id: \.self) { c in
                            Button { state.colour = c; Buzz.pick() } label: {
                                Circle().fill(Color(hex: c))
                                    .frame(width: d, height: d)
                                    .overlay(Circle().stroke(.white, lineWidth: state.colour == c ? 4 : 0))
                                    .overlay(Circle().stroke(Color(hex: c).mixed(with: .black, amount: 0.3),
                                                             lineWidth: state.colour == c ? 2 : 1).padding(state.colour == c ? -3 : 0))
                                    .scaleEffect(state.colour == c ? 1.12 : 1)
                                    .shadow(color: .black.opacity(0.12), radius: 3, y: 2)
                            }
                            .buttonStyle(.plain)
                            .animation(.spring(response: 0.25, dampingFraction: 0.6), value: state.colour)
                        }
                    }
                    .frame(maxWidth: .infinity).padding(.vertical, 6)
                }
                .frame(height: 60)
                HStack(spacing: 10) {
                    // The strip shows whole stickers only (each is 50 + 8 spacing, plus
                    // 4 + 4 padding = 58 a sticker): a sliver of the next one at the
                    // edge read as a rendering slip, and how big the sliver was
                    // depended on the phone's width. The rest are a swipe away.
                    GeometryReader { g in
                        let n = max(1, Int(g.size.width / 58))
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 8) {
                                ForEach(allStickers, id: \.emoji) { s in
                                    Button { add(s) } label: {
                                        Text(s.emoji).font(.system(size: 30)).frame(width: 50, height: 50)
                                            .background(Skin.live.card, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                            .padding(.horizontal, 4)
                        }
                        .frame(width: CGFloat(n) * 58)
                    }
                    .frame(height: 50)
                    Button { undo() } label: {
                        Image(systemName: "arrow.uturn.backward").font(.system(size: 20, weight: .bold))
                            .foregroundStyle(Skin.live.cardInk).frame(width: 52, height: 52)
                            .background(Skin.live.card, in: Circle())
                    }
                    .buttonStyle(.plain).opacity(state.history.isEmpty ? 0.35 : 1)
                    .disabled(state.history.isEmpty).accessibilityLabel("Undo")
                    Button(action: done) {
                        Image(systemName: "checkmark").font(.system(size: 26, weight: .heavy))
                            .foregroundStyle(.white).frame(width: 64, height: 64)
                            .background(Theme.go, in: Circle())
                            .shadow(color: Theme.go.opacity(0.4), radius: 6, y: 3)
                    }
                    .buttonStyle(.plain).accessibilityLabel("Finished")
                }
            }
        }

        private var allStickers: [DrawSticker] {
            let own = stickers
            let more = ColourTools.generalStickers.filter { e in !own.contains { $0.emoji == e } }.map { DrawSticker(emoji: $0) }
            return own + more
        }

        private func add(_ s: DrawSticker) {
            state.history.append(drawing)
            state.acted = Date()
            if let at = s.at {
                // An anchored sticker has one place; tapping it again takes it off.
                if let i = drawing.stickers.firstIndex(where: { $0.emoji == s.emoji && $0.at == at }) {
                    drawing.stickers.remove(at: i)
                } else {
                    drawing.stickers.append(.init(emoji: s.emoji, at: at, size: s.size))
                }
            } else {
                drawing.stickers.append(.init(emoji: s.emoji, at: emptySpot(), size: 0.15))
            }
            Buzz.pick()
        }

        /// The spot on the page furthest from any line or sticker, so a new sticker
        /// never lands on the snowman's eye.
        private func emptySpot() -> CGPoint {
            // A picture's traced parts count where the picture has them (every part,
            // the given ones like the rain's cloud too), not where the finger
            // wandered: the sticker keeps off the drawing, and lands in the same place
            // however neatly it was traced. Scribbles count as drawn.
            let outline = drawing.picture.flatMap(DrawLibrary.find)
                .map { $0.strokes(choices: drawing.choices ?? [:]).flatMap { $0.flatMap(\.points) } } ?? []
            let own = drawing.lines.filter { outline.isEmpty || $0.part == nil }
            let taken = outline + own.flatMap { l in stride(from: 0, to: l.points.count, by: 3).map { l.points[$0] } }
                + drawing.stickers.map(\.at)
            var best = CGPoint(x: 0.5, y: 0.5), bestD: CGFloat = -1
            for gx in 0..<7 { for gy in 0..<7 {
                let p = CGPoint(x: 0.12 + CGFloat(gx) * 0.127, y: 0.12 + CGFloat(gy) * 0.127)
                let d = taken.map { hypot($0.x - p.x, $0.y - p.y) }.min() ?? 1
                if d > bestD { bestD = d; best = p }
            } }
            return best
        }

        private func undo() {
            guard let last = state.history.popLast() else { return }
            drawing = last
        }
    }
}

// MARK: - a blank page

struct FreeDrawView: View {
    @Environment(Progress.self) private var progress
    @Environment(\.dismiss) private var dismiss
    @State private var drawing = SavedDrawing(picture: nil)
    @State private var state = ColourTools.State()
    @State private var kept = false

    var body: some View {
        ZStack {
            Skin.current.appGround.ignoresSafeArea()
            VStack(spacing: 14) {
                Spacer(minLength: 52)
                GeometryReader { geo in
                    let side = min(geo.size.width, geo.size.height)
                    let ox = (geo.size.width - side) / 2, oy = (geo.size.height - side) / 2
                    ZStack {
                        RoundedRectangle(cornerRadius: 6).fill(.white).frame(width: side, height: side)
                        DrawArt(drawing: drawing, alive: kept, liveInk: [state.scribble], liveColour: state.colour)
                        if kept { ReadItCelebration(accent: Theme.go).allowsHitTesting(false) }
                    }
                    .frame(width: geo.size.width, height: geo.size.height)
                    .contentShape(Rectangle())
                    .gesture(ColourTools.gesture(enabled: !kept, state: $state, drawing: $drawing, picture: nil,
                                                 side: side, ox: ox, oy: oy))
                }
                .padding(10)
                .modifier(CardSurfaceStyle(skin: Skin.current))
                .aspectRatio(1, contentMode: .fit)
                Spacer(minLength: 4)
                if kept {
                    Button { drawing = SavedDrawing(picture: nil); state = ColourTools.State(); kept = false } label: {
                        Image(systemName: "plus").font(.system(size: 30, weight: .heavy)).foregroundStyle(.white)
                            .frame(width: 78, height: 78).background(Theme.go, in: Circle())
                    }
                    .buttonStyle(.plain).frame(minHeight: 120).accessibilityLabel("A new page")
                } else {
                    ColourTools.Tray(state: $state, drawing: $drawing, stickers: [], done: keep).frame(minHeight: 120)
                }
            }
            .padding(.horizontal, 16).padding(.bottom, 12)
        }
        .overlay(alignment: .topLeading) { BackChevron { dismiss() }.padding(.leading, 10).padding(.top, 6) }
        .toolbar(.hidden, for: .navigationBar)
        .noBackSwipe()
        .onAppear {
            DrawingStore.shared.load(progress.profileID)
            state.colour = Crayon.colours[4]
            #if DEBUG
            // Screenshots: `-drawstate scribble` starts with the same two blue strokes as
            // Android, so the page (and where Finished puts a sticker) match exactly.
            let a = ProcessInfo.processInfo.arguments
            if let i = a.firstIndex(of: "-drawstate"), i + 1 < a.count, a[i + 1] == "scribble" {
                state.history = [drawing]
                drawing.lines = Self.debugScribble.map {
                    .init(colour: state.colour, width: DrawArt.inkWidth * 1.15, points: $0, part: nil)
                }
            }
            #endif
            Voice.shared.say("Draw anything you like!")
        }
    }

    #if DEBUG
    /// A wave across the top and a loop low on the left (unit square), as on Android.
    static let debugScribble: [[CGPoint]] = [
        (0...40).map { k in
            let t = CGFloat(k) / 40
            return CGPoint(x: 0.15 + 0.7 * t, y: 0.3 + 0.08 * sin(t * .pi * 3))
        },
        (0...48).map { k in
            let t = CGFloat(k) / 48 * 2 * .pi
            return CGPoint(x: 0.35 + 0.13 * cos(t), y: 0.68 + 0.13 * sin(t))
        },
    ]
    #endif

    private func keep() {
        guard !drawing.lines.isEmpty || !drawing.stickers.isEmpty else { return }
        drawing.date = Date()
        DrawingStore.shared.keep(drawing)
        progress.drewPicture("blank page")
        Buzz.yes(); Voice.shared.celebrate()
        withAnimation(.spring(response: 0.5, dampingFraction: 0.7)) { kept = true }
    }
}

// MARK: - the hub and the fridge

struct DrawHub: View {
    @Environment(Progress.self) private var progress
    @Environment(\.dismiss) private var dismiss
    @State private var greeted = false
    private let store = DrawingStore.shared

    var body: some View {
        GeometryReader { geo in
            let cols = geo.size.width > 900 ? 6 : (geo.size.width > 600 ? 4 : 3)
            ScrollView {
                VStack(spacing: 16) {
                    HStack(spacing: 12) {
                        NavigationLink { FreeDrawView() } label: {
                            hubTile { Text("📄").font(.system(size: 46)) } caption: { Text("Blank page") }
                        }
                        NavigationLink { GalleryView() } label: {
                            hubTile {
                                if let d = store.drawings.first { DrawArt(drawing: d, scenery: true).padding(6) }
                                else { Text("🖼️").font(.system(size: 46)) }
                            } caption: { Text("My drawings") }
                        }
                    }
                    .buttonStyle(.plain)
                    LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 12), count: cols), spacing: 12) {
                        ForEach(DrawLibrary.all) { p in
                            NavigationLink { GuidedDrawView(picture: p, next: DrawLibrary.after(p)) } label: {
                                VStack(spacing: 2) {
                                    DrawArt(drawing: DrawLibrary.example(p)).padding(8)
                                    phonics(p.name, size: 15)
                                }
                                .padding(.bottom, 8)
                                .frame(maxWidth: .infinity)
                                .background(Skin.live.card, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
                                .overlay(alignment: .topTrailing) {
                                    if progress.drawings.contains(p.name) {
                                        Text("⭐️").font(.system(size: 20)).padding(8)
                                    }
                                }
                                .shadow(color: .black.opacity(0.05), radius: 5, y: 3)
                            }
                            .buttonStyle(.plain)
                            .accessibilityLabel("Draw \(DrawLibrary.withArticle(p.name))")
                        }
                    }
                }
                .padding(.horizontal, 18).padding(.top, 64).padding(.bottom, 30)
            }
        }
        .background(Skin.current.appGround.ignoresSafeArea())
        .overlay(alignment: .topLeading) { BackChevron { dismiss() }.padding(.leading, 10).padding(.top, 6) }
        .toolbar(.hidden, for: .navigationBar)
        .onAppear {
            DrawingStore.shared.load(progress.profileID)
            if !greeted { greeted = true; Voice.shared.say("What shall we draw?") }
        }
    }

    private func hubTile<A: View, B: View>(@ViewBuilder _ art: () -> A, @ViewBuilder caption: () -> B) -> some View {
        VStack(spacing: 6) {
            art().frame(height: 86)
            caption().font(.andika(16, bold: true)).foregroundStyle(Skin.live.cardInk)
        }
        .frame(maxWidth: .infinity, minHeight: 130)
        .background(Color(hex: 0xE0724E).opacity(0.12), in: RoundedRectangle(cornerRadius: 22, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 22, style: .continuous).stroke(Color(hex: 0xE0724E).opacity(0.4), lineWidth: 1.5))
    }
}

/// The fridge: every picture kept, pinned up a little crooked. Tap one to see it move.
struct GalleryView: View {
    @Environment(Progress.self) private var progress
    @Environment(Profiles.self) private var profiles
    @Environment(\.dismiss) private var dismiss
    @State private var open: SavedDrawing?
    @State private var confirmDelete: SavedDrawing?
    private let store = DrawingStore.shared

    var body: some View {
        GeometryReader { geo in
            let cols = geo.size.width > 700 ? 4 : (geo.size.width > 500 ? 3 : 2)
            ScrollView {
                if store.drawings.isEmpty {
                    VStack(spacing: 14) {
                        Text("🖍️").font(.system(size: 80))
                        Text("Your drawings go here.").font(.andika(18, bold: true)).foregroundStyle(Skin.live.onSky)
                    }
                    .frame(maxWidth: .infinity).padding(.top, 160)
                } else {
                    LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 18), count: cols), spacing: 22) {
                        ForEach(Array(store.drawings.enumerated()), id: \.element.id) { i, d in
                            Button { open = d } label: {
                                DrawArt(drawing: d, scenery: true).padding(8)
                                    .background(.white)
                                    .clipShape(RoundedRectangle(cornerRadius: 4))
                                    .shadow(color: .black.opacity(0.15), radius: 5, y: 3)
                                    .overlay(alignment: .top) {
                                        Circle().fill(Color(hex: Crayon.colours[i % Crayon.colours.count]))
                                            .frame(width: 18, height: 18).shadow(radius: 1).offset(y: -6)
                                    }
                                    .rotationEffect(.degrees(Double((i * 37) % 9) - 4))
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(.horizontal, 22).padding(.top, 70).padding(.bottom, 30)
                }
            }
        }
        .background(Color(hex: 0xEDEFF2).ignoresSafeArea())
        .overlay(alignment: .topLeading) { BackChevron { dismiss() }.padding(.leading, 10).padding(.top, 6) }
        .toolbar(.hidden, for: .navigationBar)
        .onAppear { DrawingStore.shared.load(progress.profileID) }
        .sheet(item: $open) { d in
            // The first time they drew this same picture, if there was one — then and
            // now, side by side, is progress a child (and a parent) can see.
            let first = d.picture.flatMap { name in
                store.drawings.last { $0.picture == name && $0.id != d.id && $0.date < d.date }
            }
            VStack(spacing: 18) {
                DrawArt(drawing: d, alive: true, scenery: true).padding(12)
                    .background(.white, in: RoundedRectangle(cornerRadius: 8))
                    .shadow(color: .black.opacity(0.12), radius: 8, y: 4)
                    .padding(.horizontal, 24)
                if let name = d.picture {
                    Button { Voice.shared.say(name) } label: { phonics(name, size: 40) }.buttonStyle(.plain)
                }
                Text("by \(profiles.current?.name ?? "me") · \(d.date.formatted(.dateTime.month().day()))")
                    .font(.andika(15)).foregroundStyle(Color(hex: 0x6B7785))
                if let first {
                    HStack(spacing: 14) {
                        VStack(spacing: 4) {
                            DrawArt(drawing: first, scenery: true).frame(width: 92, height: 92)
                            Text("first time").font(.andika(12)).foregroundStyle(Color(hex: 0x6B7785))
                        }
                        Image(systemName: "arrow.right").foregroundStyle(Color(hex: 0x6B7785))
                        VStack(spacing: 4) {
                            DrawArt(drawing: d, scenery: true).frame(width: 92, height: 92)
                            Text("now").font(.andika(12, bold: true)).foregroundStyle(Color(hex: 0x3B4A5A))
                        }
                    }
                }
                Button(role: .destructive) { confirmDelete = d } label: {
                    Image(systemName: "trash").font(.system(size: 15)).foregroundStyle(Color(hex: 0x9AA3AB))
                        .frame(width: 44, height: 44)
                }
                .accessibilityLabel("Take it off the fridge")
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(Color(hex: 0xEDEFF2))
            .alert("Take this drawing off the fridge?", isPresented: Binding(get: { confirmDelete != nil },
                                                                          set: { if !$0 { confirmDelete = nil } })) {
                Button("Remove", role: .destructive) {
                    if let x = confirmDelete { store.remove(x) }
                    confirmDelete = nil; open = nil
                }
                Button("Keep it", role: .cancel) { confirmDelete = nil }
            }
            .presentationDetents([.large])
        }
    }
}

extension DrawPicture: Hashable {
    static func == (a: DrawPicture, b: DrawPicture) -> Bool { a.name == b.name }
    func hash(into h: inout Hasher) { h.combine(name) }
}
