import SwiftUI

// MARK: - The wing rooms — now the covers of the Album's pages
//
// Each world of the arcade has a drawn ROOM (the Library for Language Arts, the Music Room for Music…),
// first made as the villa's wings. In the Album each one is a page's cover: the room furnishes itself,
// thing by thing, as the child gilds that page's cards, and a finished page gets gold leaf.
// Each room lives in its own file (Wing<Name>.swift): its furnishings (`VillaItem`s, cheapest first =
// the order they arrive), where each stands, and the drawings (also used as card pictures, `t:` art).
//
// A room is drawn on a fixed design canvas (`wingCanvas`, 400 × 450) scaled to fit; spare room on a
// wide or tall frame becomes more wall above and more floor below, never a stretched room.

/// The fixed design canvas every room is drawn on.
let wingCanvas = CGSize(width: 400, height: 450)

/// A room's furnishing (what the villa used to sell; now each arrives as its page gilds).
struct VillaItem: Identifiable, Hashable {
    let id: String
    let name: String
    let category: VillaCategory
    let price: VillaPrice
    let blurb: String
    var place = ""
}
enum VillaPrice: Hashable {
    case denarii(Int), aurei(Int)
    var amount: Int { switch self { case .denarii(let n), .aurei(let n): return n } }
}
enum VillaCategory { case garden }

/// Every room's furnishings, by wing id.
let wingFurnishings: [String: [VillaItem]] = [
    "library": libraryItems, "counting": countingItems, "odeum": odeumItems, "harbor": harborItems,
    "workshop": workshopItems, "tablinum": tablinumItems, "kitchen": kitchenItems, "palaestra": palaestraItems,
]

// MARK: - Fresco palette

enum Fr {
    static let frame = Color(hex: 0x8f2a1e)       // Pompeian red
    static let frameDeep = Color(hex: 0x6b1d14)
    static let gold = Color(hex: 0xd9a944)
    static let skyTop = Color(hex: 0x9cc3cf)
    static let skyLow = Color(hex: 0xf3dfb0)
    static let hillBack = Color(hex: 0x9fae7c)
    static let hillFront = Color(hex: 0x7f9560)
    static let lawn = Color(hex: 0x86a35a)
    static let lawnDeep = Color(hex: 0x5f7d3d)
    static let stucco = Color(hex: 0xf1e2c0)
    static let stuccoShade = Color(hex: 0xd9c49a)
    static let ochre = Color(hex: 0xc98a3c)
    static let tile = Color(hex: 0xb5552f)
    static let tileDeep = Color(hex: 0x8a3b1f)
    static let marble = Color(hex: 0xf7f2e6)
    static let marbleShade = Color(hex: 0xc9c1ae)
    static let path = Color(hex: 0xd8c39a)
    static let water = Color(hex: 0x5fa6c4)
    static let leaf = Color(hex: 0x4f7a3a)
    static let leafDark = Color(hex: 0x355a29)
    static let trunk = Color(hex: 0x6e4a2c)
    static let parchment = Color(hex: 0xf4e7c9)
    static let ink = Color(hex: 0x3a2412)
}

/// Covers in a grid hold still (no per-frame redraw); the open page's cover moves.
private struct CoverStillKey: EnvironmentKey { static let defaultValue = false }
extension EnvironmentValues {
    var coverStill: Bool {
        get { self[CoverStillKey.self] }
        set { self[CoverStillKey.self] = newValue }
    }
    /// Inside a room (`WingRoom`): its parts move. The same drawings on a card hold still.
    var wingLive: Bool {
        get { self[WingLiveKey.self] }
        set { self[WingLiveKey.self] = newValue }
    }
}
private struct WingLiveKey: EnvironmentKey { static let defaultValue = false }

struct VillaWing: Identifiable, Hashable {
    let id: String          // "library" — items in it carry `place == id`
    let name: String        // "The Library"
    let latin: String       // "Bibliotheca"
    let short: String       // "Library" — the place switcher's chip
    let landmark: String    // the home map's name for its world ("The Library") — what to win a laurel in
    let subject: String     // the world's subject (LudusWorld.subject)
    let icon: String        // SF Symbol for the place switcher
    let blurb: String       // what the room is, in one line
    var ownedID: String { "wing_" + id }
}

let villaWings: [VillaWing] = [
    .init(id: "library", name: "The Library", latin: "Bibliotheca", short: "Library", landmark: "The Library", subject: "Language Arts", icon: "books.vertical.fill",
          blurb: "Scrolls, a writing desk and the great poets."),
    .init(id: "counting", name: "The Counting Room", latin: "Tabula", short: "Counting", landmark: "The Temple", subject: "Math", icon: "number",
          blurb: "Where Romans counted, weighed and measured."),
    .init(id: "odeum", name: "The Music Room", latin: "Odeum", short: "Music", landmark: "The Theatre", subject: "Music", icon: "music.note",
          blurb: "Lyres, pipes and drums for the household band."),
    .init(id: "harbor", name: "The Harbor", latin: "Portus", short: "Harbor", landmark: "The Lighthouse", subject: "Geography", icon: "sailboat.fill",
          blurb: "Your own dock on the sea — ships, maps and a lighthouse."),
    .init(id: "workshop", name: "The Workshop", latin: "Officina", short: "Workshop", landmark: "Mount Vesuvius", subject: "Science", icon: "hammer.fill",
          blurb: "Fire, water and clever machines."),
    .init(id: "tablinum", name: "The Tablinum", latin: "Tablinum", short: "Tablinum", landmark: "The Forum", subject: "History", icon: "seal.fill",
          blurb: "The family's record room: ancestors' masks and a cabinet of Roman coins."),
    .init(id: "kitchen", name: "The Kitchen", latin: "Culina", short: "Kitchen", landmark: "The Market", subject: "Money & Life Skills", icon: "frying.pan.fill",
          blurb: "Bread, olive oil and a busy market table."),
    .init(id: "palaestra", name: "The Game Court", latin: "Ludus", short: "Games", landmark: "The Colosseum", subject: "Logic & Puzzles", icon: "puzzlepiece.fill",
          blurb: "A labyrinth, board games and puzzles in the sun."),
]

// MARK: - The room every wing is drawn in
//
// A wing draws its furniture on the fixed design canvas (400 × 450, same as the garden), scaled to fit
// and centered; spare room on a wide or tall frame becomes more wall above and more floor below, never
// a stretched room. `WingRoom` paints the shared fresco wall (a dado, red panels, a frieze) and a floor,
// then lays the wing's content over the canvas. Content places things with `WingSpot` (feet at canvas
// fractions), so a wing file only says WHAT stands WHERE.
//
// Frame budget: the room is drawn ONCE, outside any clock. What moves in it (a lamp's flame, a plumb
// line, a coin's glint, smoke) is a part drawn once and moved by Core Animation (`wingMotion`), so an
// open album page costs the app nothing per frame. A cover in the album's grid and Reduce Motion show
// each part at rest. Only a thing being played with (a lyre strummed) runs a clock (`WingTick`).

struct WingRoom<Content: View>: View {
    var wall: Color = Fr.frame
    var panel: Color = Color(hex: 0xa8432f)
    var floor: Color = Color(hex: 0xc9a46b)
    var floorLine: CGFloat = 0.62          // where the wall meets the floor (canvas fraction)
    var outdoor = false                    // harbor/yard: sky instead of wall
    @ViewBuilder let content: (_ w: CGFloat, _ h: CGFloat) -> Content

    var body: some View {
        GeometryReader { g in
            let fw = g.size.width, fh = g.size.height
            let c = wingCanvas
            let k = max(0.01, min(fw / c.width, fh / c.height))
            let w = c.width * k, h = c.height * k
            let ox = (fw - w) / 2, oy = (fh - h) * 0.55
            let fy = oy + h * floorLine
            ZStack(alignment: .topLeading) {
                if outdoor {
                    LinearGradient(colors: [Color(hex: 0x9cc3cf), Color(hex: 0xf3dfb0)], startPoint: .top, endPoint: .bottom)
                        .frame(width: fw, height: max(1, fy))
                } else {
                    FrescoWall(wall: wall, panel: panel, w: w, ox: ox, height: max(1, fy))
                }
                Rectangle().fill(LinearGradient(colors: [floor, floor.opacity(0.82)], startPoint: .top, endPoint: .bottom))
                    .frame(width: fw, height: max(0, fh - fy)).offset(y: fy)
                if !outdoor {
                    Rectangle().fill(Color.black.opacity(0.18)).frame(width: fw, height: 3).offset(y: fy)
                }
                content(w, h)
                    .environment(\.wingLive, true)
                    .frame(width: w, height: h)
                    .offset(x: ox, y: oy)
            }
            .frame(width: fw, height: fh, alignment: .topLeading)
            .clipped()
        }
    }
}

/// A clock for a thing being played with (tapped), at 30 Hz while `moving`; otherwise `content` is
/// drawn once at `wingStillTime`. (Idle ambience is never a clock: use `wingMotion`.)
struct WingTick<Content: View>: View {
    var moving = false
    @ViewBuilder let content: (_ t: Double) -> Content
    @Environment(\.coverStill) private var still
    @Environment(\.wingLive) private var live

    var body: some View {
        if !moving || !live || still || LudusMotion.reduced {
            content(wingStillTime)
        } else {
            GameClock(paused: false) { content($0.timeIntervalSinceReferenceDate) }
        }
    }
}

/// The moment a thing at rest is drawn at.
let wingStillTime: Double = 0

extension View {
    /// Draws this view ONCE and lets Core Animation move it: `tracks` (given the view's size) rotate or
    /// scale it about `anchor` (a unit point of its frame), slide it ("transform.translation.x/y", in
    /// points) or fade it ("opacity"). `pad` (a fraction of the size) keeps what it draws outside its
    /// frame. At rest — this view as drawn (or nothing, if not `showsAtRest`: a passing glint) — outside
    /// a room (a card's picture), on a cover in the album's grid and under Reduce Motion. Not hit-testable.
    func wingMotion(anchor: UnitPoint = .center, pad: CGFloat = 0, fps: Double = 15, showsAtRest: Bool = true,
                    _ tracks: @escaping (CGSize) -> [AmbientTrack]) -> some View {
        WingMotion(view: self, anchor: anchor, pad: pad, fps: fps, showsAtRest: showsAtRest, tracks: tracks)
    }
}

private struct WingMotion<V: View>: View {
    let view: V
    let anchor: UnitPoint
    let pad: CGFloat
    let fps: Double
    let showsAtRest: Bool
    let tracks: (CGSize) -> [AmbientTrack]
    @Environment(\.coverStill) private var still
    @Environment(\.wingLive) private var live

    var body: some View {
        if !live || still || LudusMotion.reduced {
            view.opacity(showsAtRest ? 1 : 0)
        } else {
            view.hidden().overlay(GeometryReader { g in
                let s = g.size
                let ax = anchor.x * s.width, ay = anchor.y * s.height
                let px = pad * s.width, py = pad * s.height
                // the picture's box is centred on the anchor, so rotation and scale turn about it
                let bw = max(1, 2 * (max(ax, s.width - ax) + px)), bh = max(1, 2 * (max(ay, s.height - ay) + py))
                let art = AmbientArt(CGSize(width: bw, height: bh),
                                     view: view.frame(width: s.width, height: s.height)
                                         .position(x: bw / 2 - ax + s.width / 2, y: bh / 2 - ay + s.height / 2))
                let tr = tracks(s)
                AmbientLayer(fps: fps) { _ in [AmbientSprite(art: art, center: CGPoint(x: ax, y: ay), tracks: tr)] }
            })
        }
    }
}

/// A flame's flicker (≈ 1 ± 0.19), seamless over 2π seconds when `a` and `b` are whole numbers.
func wingFlicker(_ t: Double, _ a: Double = 9, _ b: Double = 23, phase: Double = 1) -> Double {
    1 + 0.12 * sin(t * a) + 0.07 * sin(t * b + phase)
}

/// Where a moving picture is at a moment: its centre (a unit point of the frame it moves in), its
/// scale across and down (negative flips it), its turn (degrees) and its opacity.
struct WingPose {
    var x: Double, y: Double
    var sx = 1.0, sy = 1.0
    var angle = 0.0
    var opacity = 1.0
    init(_ x: Double, _ y: Double, scale: Double = 1, sx: Double? = nil, sy: Double? = nil, angle: Double = 0, opacity: Double = 1) {
        self.x = x; self.y = y; self.sx = sx ?? scale; self.sy = sy ?? scale; self.angle = angle; self.opacity = opacity
    }
}

/// `count` copies of one small picture (a puff of smoke, a bubble, a flame, a bee) moved about this
/// frame by Core Animation: `pose(i, t)` says where copy i is at time t, looping every `period` s.
/// `size` is the picture's frame in fractions of this frame. At rest (on a card, a grid cover, Reduce
/// Motion) each copy is drawn as it is at t = 0. Not hit-testable.
struct WingSprites<P: View>: View {
    var count = 1
    let period: Double
    let size: CGSize
    var fps: Double = 15
    let pose: (_ i: Int, _ t: Double) -> WingPose
    @ViewBuilder let picture: P
    @Environment(\.coverStill) private var still
    @Environment(\.wingLive) private var live

    var body: some View {
        GeometryReader { g in
            let s = g.size
            let pw = max(0.5, size.width * s.width), ph = max(0.5, size.height * s.height)
            if !live || still || LudusMotion.reduced {
                ZStack(alignment: .topLeading) {
                    ForEach(0..<count, id: \.self) { i in
                        let p = pose(i, 0)
                        picture.frame(width: pw, height: ph)
                            .scaleEffect(x: p.sx, y: p.sy)
                            .rotationEffect(.degrees(p.angle))
                            .opacity(p.opacity)
                            .position(x: s.width * p.x, y: s.height * p.y)
                    }
                }
                .frame(width: s.width, height: s.height, alignment: .topLeading)
            } else {
                let art = AmbientArt(CGSize(width: pw, height: ph), view: picture)
                let (n, period, pose) = (count, period, pose)
                AmbientLayer(fps: fps) { _ in
                    (0..<n).map { i in
                        let p0 = pose(i, 0)
                        return AmbientSprite(art: art, center: CGPoint(x: s.width * p0.x, y: s.height * p0.y), tracks: [
                            AmbientTrack(keyPath: "position.x", period: period) { Double(s.width) * pose(i, $0).x },
                            AmbientTrack(keyPath: "position.y", period: period) { Double(s.height) * pose(i, $0).y },
                            AmbientTrack(keyPath: "transform.scale.x", period: period) { pose(i, $0).sx },
                            AmbientTrack(keyPath: "transform.scale.y", period: period) { pose(i, $0).sy },
                            AmbientTrack(keyPath: "transform.rotation.z", period: period) { pose(i, $0).angle * .pi / 180 },
                            AmbientTrack(keyPath: "opacity", period: period) { pose(i, $0).opacity },
                        ])
                    }
                }
            }
        }
        .allowsHitTesting(false)
    }
}

/// The painted wall of a room: Pompeian red panels framed in ochre over a dark dado, under a frieze.
private struct FrescoWall: View {
    let wall: Color, panel: Color
    let w: CGFloat, ox: CGFloat, height: CGFloat
    var body: some View {
        GeometryReader { g in
            let fw = g.size.width
            let pw = w * 0.22, gap = w * 0.04
            let n = Int((fw / (pw + gap)).rounded(.up)) + 2
            ZStack(alignment: .topLeading) {
                wall
                // panels, lined up with the canvas so they sit the same on every screen
                ForEach(-n / 2 ..< n, id: \.self) { i in
                    let x = ox + w * 0.07 + CGFloat(i) * (pw + gap)
                    RoundedRectangle(cornerRadius: 2).fill(panel)
                        .overlay(RoundedRectangle(cornerRadius: 2).stroke(Fr.ochre.opacity(0.9), lineWidth: 2))
                        .frame(width: pw, height: max(1, height * 0.56))
                        .offset(x: x, y: height * 0.16)
                }
                // frieze along the top and a dark dado along the bottom
                Rectangle().fill(Fr.ochre).frame(height: max(1, height * 0.06))
                Rectangle().fill(Color.black.opacity(0.25)).frame(height: 2).offset(y: height * 0.06)
                Rectangle().fill(Color(hex: 0x3b2418)).frame(height: max(1, height * 0.18)).offset(y: height * 0.82)
            }
            .frame(width: fw, height: height)
        }
        .frame(height: height)
    }
}

/// Places a thing by its FEET at canvas fractions (x, y) with a box `size` canvas-widths wide.
struct WingSpot<Thing: View>: View {
    let x: CGFloat, y: CGFloat, size: CGFloat
    let w: CGFloat, h: CGFloat
    var lift: CGFloat = 1        // the bounce when bought or tapped
    @ViewBuilder let thing: Thing
    var body: some View {
        thing
            .frame(width: w * size, height: w * size, alignment: .bottom)
            .scaleEffect(lift, anchor: .bottom)
            .position(x: x * w, y: y * h - w * size / 2)
    }
}

/// What a room shows: which furnishings are in, and which one is bouncing (tapped).
struct WingState {
    let owned: Set<String>
    var justBought: String? = nil
    var poke: String? = nil
    var onTap: (String) -> Void = { _ in }
    func has(_ id: String) -> Bool { owned.contains(id) }
    func lift(_ id: String) -> CGFloat { justBought == id || poke == id ? 1.14 : 1 }
}

/// A room drawn with the things in `s`; gold leaf along the top when `gilded` (a finished page).
func wingRoom(_ wing: VillaWing, _ s: WingState, gilded: Bool = false) -> some View {
    ZStack {
        wingRoomArt(wing, s)
        if gilded { GildOverlay().allowsHitTesting(false) }
    }
}

extension VillaWing {
    /// Furnishings in the order they arrive (cheapest first, as the villa priced them — except the
    /// Game Court, where the puzzles and games come first and the athletics after).
    var furnishings: [VillaItem] {
        let all = (wingFurnishings[id] ?? []).sorted { $0.price.amount < $1.price.amount }
        guard id == "palaestra" else { return all }
        let order = ["pal_tali", "pal_board", "pal_maze", "pal_sand", "pal_dummy", "pal_discus", "pal_weights", "pal_horse"]
        return all.sorted { (order.firstIndex(of: $0.id) ?? 99) < (order.firstIndex(of: $1.id) ?? 99) }
    }
    /// The first `fraction` (0…1) of them.
    func furnished(_ fraction: Double) -> Set<String> {
        let all = furnishings
        let n = Int((Double(all.count) * min(1, max(0, fraction))).rounded(.down))
        return Set(all.prefix(n).map(\.id))
    }
}

@ViewBuilder
private func wingRoomArt(_ wing: VillaWing, _ s: WingState) -> some View {
    switch wing.id {
    case "library": LibraryRoom(s: s)
    case "counting": CountingRoom(s: s)
    case "odeum": OdeumRoom(s: s)
    case "harbor": HarborRoom(s: s)
    case "workshop": WorkshopRoom(s: s)
    case "tablinum": TablinumRoom(s: s)
    case "kitchen": KitchenRoom(s: s)
    case "palaestra": PalaestraRoom(s: s)
    default: EmptyView()
    }
}

// MARK: - Gold leaf

/// A gilded wing: a gold frieze along the top, warm gold light from above and a few slow glints.
struct GildOverlay: View {
    @Environment(\.coverStill) private var still     // a cover in the album's grid holds still
    var body: some View {
            GeometryReader { g in
                let w = g.size.width, h = g.size.height
                ZStack(alignment: .top) {
                    LinearGradient(colors: [Color(hex: 0xffd76a).opacity(0.28), .clear], startPoint: .top, endPoint: .center)
                    // the frieze: a gilt band with a running row of rosettes
                    VStack(spacing: 0) {
                        Rectangle().fill(LinearGradient(colors: [Color(hex: 0xfbe08a), Fr.gold, Color(hex: 0xa87a1f)],
                                                        startPoint: .top, endPoint: .bottom))
                            .frame(height: max(8, h * 0.05))
                            .overlay(HStack(spacing: 0) {
                                ForEach(0..<Int(max(4, w / 26)), id: \.self) { _ in
                                    Circle().fill(Color(hex: 0xfff2c0)).frame(width: max(4, h * 0.018)).frame(maxWidth: .infinity)
                                }
                            })
                        Rectangle().fill(Color(hex: 0x7a5410)).frame(height: 2)
                    }
                    // glints drifting along the frieze (Core Animation sprites: no per-frame work)
                    AmbientLayer(fps: 15, paused: still) { size in
                        let fs = max(9, size.width * 0.03)
                        let art = AmbientArt(CGSize(width: fs * 1.6, height: fs * 1.6)) { ctx, sz in
                            ctx.draw(Text(Image(systemName: "sparkle")).font(.system(size: fs, weight: .bold))
                                        .foregroundColor(Color(hex: 0xfff4c4)), at: CGPoint(x: sz.width / 2, y: sz.height / 2))
                        }
                        return (0..<3).map { i in
                            func ph(_ t: Double) -> Double { (t * 0.07 + Double(i) / 3).truncatingRemainder(dividingBy: 1) }
                            return AmbientSprite(art: art, center: CGPoint(x: 0, y: max(4, size.height * 0.025)), tracks: [
                                AmbientTrack(keyPath: "position.x", period: 1 / 0.07) { t in Double(size.width) * ph(t) },
                                AmbientTrack(keyPath: "opacity", period: 1 / 0.07) { t in sin(ph(t) * .pi) },
                            ])
                        }
                    }
                }
            }
    }
}

