import SwiftUI

// MARK: - World landing page — "entering" a landmark
//
// The landmark's own corner of the painted map (Vista<key>, baked by tools/chrome/landing_build.py)
// is the hero; below it the page turns to parchment: the seal with its laurel ring, the place's
// name, and one tablet per game — its emblem in a wax roundel, how far the child has climbed
// (Gradus) and the three laurels. Static apart from a one-off entrance, so it idles at 0%.
//
// On an iPad held sideways the vista becomes a full-height left column with the seal and name over
// its fade, and the five tablets stand beside it. Upright (phone or iPad) the vista is a band across
// the top ~30% of the screen — cropped, never squashed — with the seal and name over its fade, so
// all five tablets fit below it without scrolling.

/// Where each world lives on the map (mirrors HomeView `landmarks`): the place's name, its chrome
/// key (Seal<key>, Vista<key>) and its wax colour.
struct WorldPlace {
    let name: String, key: String, wax: UInt
}

let worldPlaces: [String: WorldPlace] = [
    "Language Arts":       .init(name: "The Library",    key: "Library",    wax: 0x3f8a4a),
    "History":             .init(name: "The Forum",      key: "Forum",      wax: 0x8a5a34),
    "Science":             .init(name: "Mount Vesuvius", key: "Vesuvius",   wax: 0xc8642a),
    "Logic & Puzzles":     .init(name: "The Colosseum",  key: "Colosseum",  wax: 0x7a4aa8),
    "Math":                .init(name: "The Temple",     key: "Temple",     wax: 0xb8402e),
    "Money & Life Skills": .init(name: "The Market",     key: "Market",     wax: 0x1f7a6a),
    "Geography":           .init(name: "The Lighthouse", key: "Lighthouse", wax: 0x2f7fae),
    "Music":               .init(name: "The Theatre",    key: "Theatre",    wax: 0xa63a6a),
]

private enum Page {
    static let paper = Color(hex: 0xefdfba)
    static let paper2 = Color(hex: 0xe4cd9b)
    static let tablet = Color(hex: 0xf8edd3)
    static let gilt = Color(hex: 0xc99a3a)
    /// Upright: the vista's share of the screen height (status bar included) — a phone, and an
    /// upright iPad (whose tablets are a little taller: one more line of room for the premise).
    static let heroShare: CGFloat = 0.3
    static let heroShareWide: CGFloat = 0.25
    /// How far the seal-and-name header rides up onto the vista's fade.
    static let headerLift: CGFloat = 64
    /// The baked vistas' shape (width ÷ height, 1290 × 1032).
    static let vistaAspect: CGFloat = 1290.0 / 1032.0
}

struct WorldView: View {
    let world: LudusWorld
    var onBack: (() -> Void)? = nil               // nil = pushed in a NavigationStack (pop instead)
    @State private var active: GameID?
    @State private var duel = false                // the two-player arena (the Temple's extra)
    @State private var shown = false
    @State private var refresh = 0                 // bumps when a game closes, to re-read laurels
    @Environment(\.dismiss) private var dismiss

    private var place: WorldPlace { worldPlaces[world.subject] ?? .init(name: world.name, key: "Temple", wax: 0x8a5a34) }
    private var games: [GameSpec] { world.games.filter(\.playable) }

    var body: some View {
        let _ = refresh
        #if DEBUG
        let _ = ludusSeedDemoLaurels()
        #endif
        GeometryReader { geo in
            let ins = geo.safeAreaInsets
            let wide = geo.size.width >= 600
            let landscape = wide && geo.size.width > geo.size.height && geo.size.width >= 900
            ZStack(alignment: .topLeading) {
                // flat paper where the vista fades out (no seam), deepening further down
                LinearGradient(stops: [.init(color: Page.paper, location: 0), .init(color: Page.paper, location: 0.45),
                                       .init(color: Page.paper2, location: 1)],
                               startPoint: .top, endPoint: .bottom)
                    .ignoresSafeArea()
                if landscape {
                    sideBySide(size: geo.size, insets: ins)
                } else {
                    // Upright: the vista as a band (~30% of the screen, cropped to fit), the seal and
                    // name on its fade, then the five tablets — all in view without scrolling (the
                    // Temple's duel invitation may sit below the fold; its chip is up top too).
                    let full = geo.size.height + ins.top + ins.bottom
                    let heroTotal = (full * (wide ? Page.heroShareWide : Page.heroShare)).rounded()
                    ScrollView(showsIndicators: false) {
                        VStack(spacing: 0) {
                            hero(width: geo.size.width, height: heroTotal - ins.top, topInset: ins.top)
                            sideHeader(compact: !wide).padding(.top, -Page.headerLift)
                            tablets(wide: false, compact: !wide)
                                .frame(maxWidth: wide ? 600 : .infinity)
                                .padding(.horizontal, wide ? 16 : 14).padding(.top, 8)
                                .padding(.bottom, wide ? 24 : 28)
                        }
                    }
                    .ignoresSafeArea(edges: .top)
                }
                backButton(wide: wide).padding(.leading, wide ? 20 : 14).padding(.top, wide ? 10 : 6)
                if world.subject == "Math" {
                    // The duel, up where it's seen at once (not under the five games).
                    DuelChip(wide: wide) { duel = true }
                        // Sideways the tablets fill the right-hand column: sit beside the back button
                        // on the vista instead, clear of the first tablet's ribbon.
                        .frame(maxWidth: .infinity, alignment: landscape ? .leading : .trailing)
                        .padding(landscape ? .leading : .trailing, landscape ? 84 : (wide ? 20 : 14))
                        .padding(.top, wide ? 13 : 6)
                        .opacity(shown ? 1 : 0)
                        .animation(.easeOut(duration: 0.4).delay(0.3), value: shown)
                }
            }
        }
        .overlay { ShellToastView() }
        .navigationBarHidden(true)
        .onAppear { shown = true }
        .onDisappear { ShellVoice.stop() }
        .fullScreenCover(item: $active, onDismiss: { refresh += 1 }) { id in
            ludusGame(id, onClose: { active = nil })
        }
        .fullScreenCover(isPresented: $duel) { LudusStage { DuelView(onClose: { duel = false }) } }
    }

    /// The game to suggest: least progress (lowest level reached), first in the list on a tie.
    /// None once every game holds gold.
    private var suggested: GameSpec? {
        func lv(_ s: GameSpec) -> Int { s.game.map { LudusProgress.maxLevel($0.rawValue) } ?? 0 }
        return games.filter { $0.medal < .gold }.min { lv($0) < lv($1) }
    }

    private func tablets(wide: Bool, compact: Bool = false) -> some View {
        let next = suggested?.id
        return VStack(spacing: wide ? 14 : compact ? 8 : 12) {
            ForEach(Array(games.enumerated()), id: \.element.id) { i, spec in
                GameTablet(spec: spec, wax: place.wax, wide: wide, compact: compact, suggested: spec.id == next) { if let id = spec.game { active = id } }
                    .opacity(shown ? 1 : 0)
                    .offset(y: shown ? 0 : 24)
                    .animation(.spring(response: 0.5, dampingFraction: 0.8).delay(0.12 + Double(i) * 0.06), value: shown)
            }
            if world.subject == "Math" {
                DuelInvite(wide: wide) { duel = true }
                    .opacity(shown ? 1 : 0)
                    .animation(.easeOut(duration: 0.4).delay(0.5), value: shown)
            }
        }
    }

    // Sideways iPad: the vista as a full-height column (seal and name over its fade), tablets beside.
    private func sideBySide(size: CGSize, insets: EdgeInsets) -> some View {
        let fullH = size.height + insets.top + insets.bottom
        let heroW = (size.width * 0.42).rounded()
        return HStack(spacing: 0) {
            ZStack(alignment: .bottom) {
                Image("Vista" + place.key).resizable().aspectRatio(contentMode: .fill)
                    .frame(width: heroW, height: fullH)
                    .scaleEffect(shown ? 1 : 1.12, anchor: .center)
                    .animation(.easeOut(duration: 0.9), value: shown)
                    .clipped()
                LinearGradient(stops: [.init(color: Page.paper.opacity(0), location: 0),
                                       .init(color: Page.paper.opacity(0.9), location: 0.5),
                                       .init(color: Page.paper, location: 1)],
                               startPoint: .top, endPoint: .bottom)
                    .frame(height: fullH * 0.52)
                LinearGradient(colors: [.black.opacity(0.35), .clear], startPoint: .top, endPoint: .bottom)
                    .frame(height: insets.top + 70).frame(maxHeight: .infinity, alignment: .top)
                header(wide: true).padding(.bottom, insets.bottom + 40)
            }
            .frame(width: heroW, height: fullH)
            // a soft seam where the painting meets the parchment
            .overlay(alignment: .trailing) {
                LinearGradient(colors: [Page.paper.opacity(0), Page.paper], startPoint: .leading, endPoint: .trailing)
                    .frame(width: 90)
            }
            .clipped()

            ScrollView(showsIndicators: false) {
                tablets(wide: true)
                    .frame(maxWidth: 580)
                    .padding(.horizontal, 28)
                    .padding(.top, insets.top + 12).padding(.bottom, insets.bottom + 12)
                    .frame(maxWidth: .infinity, minHeight: fullH)
            }
        }
        .frame(width: size.width, height: fullH)
        .ignoresSafeArea()
    }

    // The landmark's corner of the map, fading into the page; stretches on pull-down.
    private func hero(width: CGFloat, height: CGFloat, topInset: CGFloat) -> some View {
        GeometryReader { g in
            let pull = max(0, g.frame(in: .named(LudusStage<EmptyView>.space)).minY)
            let frameH = height + topInset + pull
            let fade = min(130, height * 0.62)
            // The painting at its own shape (never squashed), cropped: its landmark (≈ 1/3 down the
            // vista) is centred in the clear band between the status bar and the fade.
            let imgW = max(width, frameH * Page.vistaAspect)
            let imgH = imgW / Page.vistaAspect
            let clearMid = (topInset + frameH - fade * 0.5) / 2
            let shift = min(max(0, imgH * 0.33 - clearMid), max(0, imgH - frameH))
            Image("Vista" + place.key).resizable()
                .frame(width: imgW, height: imgH)
                .offset(y: -shift)
                .frame(width: width, height: frameH, alignment: .top)
                .scaleEffect(shown ? 1 : 1.12, anchor: .center)
                .animation(.easeOut(duration: 0.9), value: shown)
                .clipped()
                .overlay(alignment: .bottom) {
                    // Deep enough for the seal and name that sit on it to read clearly.
                    LinearGradient(stops: [.init(color: Page.paper.opacity(0), location: 0),
                                           .init(color: Page.paper.opacity(0.82), location: 0.5),
                                           .init(color: Page.paper, location: 0.85)],
                                   startPoint: .top, endPoint: .bottom)
                        .frame(height: fade + 3).offset(y: 3)   // past the clip edge: no hairline seam
                }
                .overlay(alignment: .top) {
                    LinearGradient(colors: [.black.opacity(0.35), .clear], startPoint: .top, endPoint: .bottom)
                        .frame(height: topInset + 60)
                }
                .offset(y: -pull)
        }
        .frame(height: height + topInset)
    }

    /// The upright header, on the vista's fade: seal on the left, subject / name / tally beside it.
    /// `compact` = phone.
    private func sideHeader(compact: Bool) -> some View {
        let n = games.count
        let won = games.filter(\.won).count
        let seal: CGFloat = compact ? 70 : 96
        return HStack(spacing: compact ? 12 : 18) {
            SealStack(key: place.key, progress: SealProgress(n: n, done: won))
                .frame(width: seal, height: seal)
                .shadow(color: .black.opacity(0.25), radius: 3, y: 2)
            VStack(alignment: .leading, spacing: compact ? 1 : 3) {
                Text(world.subject.uppercased())
                    .font(luCinzel(compact ? 12 : 15, bold: true)).tracking(2).foregroundStyle(waxInk(place.wax, 25))
                ZStack {
                    Text(place.name.uppercased()).foregroundStyle(Color(hex: 0xfff5dc).opacity(0.7)).offset(y: 0.8)
                    Text(place.name.uppercased()).foregroundStyle(Prov.ink)
                }
                .font(luCinzel(compact ? 25 : 32)).tracking(0.8).lineLimit(1).minimumScaleFactor(0.6)
                Text(won == 0 ? "\(n) games to win" : won >= n ? "Every game won — Ave!" : "\(won) of \(n) games won")
                    .font(luGaramond(compact ? 15 : 18, semibold: true)).foregroundStyle(Prov.ink.opacity(0.78))
            }
        }
        .frame(maxWidth: 600 - 32, alignment: .leading)
        .padding(.horizontal, 16)
    }

    private func header(wide: Bool) -> some View {
        let n = games.count
        let won = games.filter(\.won).count
        return VStack(spacing: 6) {
            SealStack(key: place.key, progress: SealProgress(n: n, done: won))
                .frame(width: wide ? 104 : 92, height: wide ? 104 : 92)
                .shadow(color: .black.opacity(0.25), radius: 3, y: 2)
            Text(world.subject.uppercased())
                .font(luCinzel(wide ? 15 : 13, bold: true)).tracking(2).foregroundStyle(waxInk(place.wax, 25))
            ZStack {
                Text(place.name.uppercased()).foregroundStyle(Color(hex: 0xfff5dc).opacity(0.6)).offset(y: 0.8)
                Text(place.name.uppercased()).foregroundStyle(Prov.ink)
            }
            .font(luCinzel(wide ? 34 : 30)).tracking(0.8).lineLimit(1).minimumScaleFactor(0.6)
            .padding(.horizontal, 20)
            Text(won == 0 ? "\(n) games to win" : won >= n ? "Every game won — Ave!" : "\(won) of \(n) games won")
                .font(luGaramond(wide ? 19 : 17, semibold: true)).foregroundStyle(Prov.ink.opacity(0.75))
            HStack(spacing: 14) {
                Rectangle().fill(Prov.rule.opacity(0.8)).frame(height: 0.8)
                Rectangle().fill(Prov.rule.opacity(0.8)).frame(height: 0.8)
            }
            .overlay(Rectangle().fill(Prov.red).frame(width: 6, height: 6).rotationEffect(.degrees(45)))
            .frame(maxWidth: 420)
            .padding(.horizontal, 40).padding(.top, 6)
        }
    }

    private func backButton(wide: Bool) -> some View {
        Button { if let onBack { onBack() } else { dismiss() } } label: {
            Image(systemName: "chevron.left").font(.system(size: wide ? 20 : 17, weight: .bold))
                .foregroundStyle(Color(hex: 0xfff3d6))
                .frame(width: wide ? 50 : 44, height: wide ? 50 : 44)
                .background(Circle().fill(Color(hex: 0x6a1a16).opacity(0.92))
                    .overlay(Circle().strokeBorder(Page.gilt, lineWidth: 2)))
                .shadow(color: .black.opacity(0.3), radius: 3, y: 2)
        }
        .buttonStyle(PlaqueButtonStyle())
        .accessibilityLabel("Back to the map")
    }
}

/// One game on the landing page: emblem roundel (tap it to HEAR what the game is), title, premise
/// and the game's laurel path; the rest of the tablet plays. `wide` = iPad: a size up all round.
/// (Play goes straight to the game — its intro already shows and says the how-to.)
private struct GameTablet: View {
    let spec: GameSpec
    let wax: UInt
    var wide = false
    /// Phone: a tighter tablet (smaller roundel, two-line premise) so all five fit on one screen.
    var compact = false
    var suggested = false
    let onPlay: () -> Void
    @State private var speaking = false

    var body: some View {
        let reached = spec.game.map { LudusProgress.maxLevel($0.rawValue) } ?? 0
        let roundel: CGFloat = wide ? 72 : compact ? 54 : 62
        HStack(spacing: wide ? 16 : compact ? 10 : 12) {
            Button {
                Haptics.light()
                withAnimation(.spring(response: 0.25, dampingFraction: 0.5)) { speaking = true }
                ShellVoice.say("\(spec.title). \(spec.premise)") {
                    withAnimation(.easeOut(duration: 0.2)) { speaking = false }
                }
            } label: {
                ZStack {
                    Circle().fill(RadialGradient(colors: [luShade(wax, 40), Color(hex: wax), luShade(wax, -45)],
                                                 center: UnitPoint(x: 0.35, y: 0.3), startRadius: 2, endRadius: 40))
                    Circle().strokeBorder(Page.gilt, lineWidth: 2.5)
                    Circle().strokeBorder(Color.black.opacity(0.2), lineWidth: 0.8).padding(4)
                    GameEmblem(icon: spec.icon, size: wide ? 36 : compact ? 27 : 30)
                }
                .frame(width: roundel, height: roundel)
                .shadow(color: speaking ? Page.gilt : .black.opacity(0.18), radius: speaking ? 8 : 2, y: 1.5)
                .scaleEffect(speaking ? 1.08 : 1)
                .overlay(alignment: .bottomTrailing) {
                    Image(systemName: "speaker.wave.2.fill").font(.system(size: wide ? 11 : 9, weight: .bold))
                        .foregroundStyle(Color(hex: 0xfff3d6))
                        .frame(width: wide ? 24 : 21, height: wide ? 24 : 21)
                        .background(Circle().fill(Prov.ink.opacity(0.85)).overlay(Circle().strokeBorder(Page.gilt, lineWidth: 1)))
                        .offset(x: 3, y: 3)
                }
                .padding(.vertical, compact ? 0 : 4)
                .contentShape(Rectangle())
            }
            .buttonStyle(PlaqueButtonStyle())
            .accessibilityLabel("Hear about \(spec.title)")

            Button(action: onPlay) {
                HStack(spacing: wide ? 14 : 10) {
                    VStack(alignment: .leading, spacing: compact ? 1 : 3) {
                        Text(spec.title.uppercased()).font(luCinzel(wide ? 18 : compact ? 15 : 16)).foregroundStyle(Prov.ink)
                            .lineLimit(1).minimumScaleFactor(0.7)
                        // Games played by ear say so up front (a child with the sound off, or who
                        // can't hear well, knows before starting; Comedy & Tragedy also has 👀).
                        if let g = spec.game, let note = WorldSoundNote.note(g) {
                            Text(note.text).font(luFont(13, .heavy)).foregroundStyle(Color(hex: 0xfff3d6))
                                .padding(.horizontal, 8).padding(.vertical, 2)
                                .background(Capsule().fill(Prov.red.opacity(0.85)))
                                .accessibilityLabel(note.spoken)
                        }
                        Text(spec.premise).font(luGaramond(wide ? 17 : compact ? 14 : 15)).foregroundStyle(Prov.ink.opacity(0.75))
                            .lineLimit(compact ? 2 : 3).minimumScaleFactor(compact ? 0.8 : 1)
                            .fixedSize(horizontal: false, vertical: true)
                            .multilineTextAlignment(.leading)
                        // How far the child has climbed, and the wreaths ahead — the same picture as in the game.
                        LaurelPath(goal: spec.goal, level: reached, best: reached, style: .parchment, showMarker: false)
                            .padding(.top, compact ? 0 : 2)
                    }
                    Spacer(minLength: 2)
                    PlayDisc(d: wide ? 50 : compact ? 38 : 42, icon: wide ? 19 : 16, breathing: suggested)
                }
                .contentShape(Rectangle())
            }
            .buttonStyle(PlaqueButtonStyle())
            .accessibilityLabel("Play \(spec.title). \(spec.premise)")
        }
        .padding(.horizontal, wide ? 18 : 12).padding(.vertical, wide ? 14 : compact ? 8 : 12)
        .background(
            RoundedRectangle(cornerRadius: 16, style: .continuous).fill(Page.tablet)
                .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .strokeBorder(suggested ? Prov.red.opacity(0.8) : Page.gilt.opacity(0.75), lineWidth: suggested ? 2 : 1.2))
                .overlay(RoundedRectangle(cornerRadius: 13, style: .continuous).strokeBorder(Page.gilt.opacity(0.3), lineWidth: 0.6).padding(4))
                .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(Color(hex: 0x7a5420).opacity(0.22)).offset(y: 2.5))
        )
        .overlay(alignment: .topTrailing) {
            if suggested {
                HStack(spacing: 4) {
                    Image(systemName: "play.fill").font(.system(size: 9, weight: .black))
                    Text("TRY THIS NEXT").font(luCinzel(wide ? 11 : 10, bold: true)).tracking(1)
                }
                .foregroundStyle(Color(hex: 0xfff3d6))
                .padding(.horizontal, 10).padding(.vertical, 2)   // slim: clear of the tablet's title under it
                .background(Capsule().fill(Prov.red).overlay(Capsule().strokeBorder(Page.gilt, lineWidth: 1)))
                .shadow(color: .black.opacity(0.2), radius: 2, y: 1)
                .offset(x: -14, y: -10)
                .accessibilityLabel("Try this next")
            }
        }
    }
}

/// The play button's red disc. On the suggested game it breathes — swells while a gold glow
/// brightens round it — played by Core Animation on a pre-drawn disc and glow (a SwiftUI
/// repeatForever pulse re-rendered the whole page every frame: ~9% CPU on an idle world page).
private struct PlayDisc: View {
    let d: CGFloat, icon: CGFloat, breathing: Bool

    static func draw(_ ctx: inout GraphicsContext, _ size: CGSize, icon: CGFloat) {
        let r = CGRect(origin: .zero, size: size)
        ctx.fill(Path(ellipseIn: r), with: .color(Prov.red))
        ctx.stroke(Path(ellipseIn: r.insetBy(dx: 0.75, dy: 0.75)), with: .color(Page.gilt), lineWidth: 1.5)
        ctx.draw(Text(Image(systemName: "play.fill")).font(.system(size: icon, weight: .black)).foregroundColor(Color(hex: 0xfff3d6)),
                 at: CGPoint(x: r.midX, y: r.midY))
    }

    var body: some View {
        if breathing {
            let d = d, icon = icon
            let disc = AmbientArt(CGSize(width: d, height: d)) { ctx, size in Self.draw(&ctx, size, icon: icon) }
            let glow = AmbientArt(CGSize(width: d + 20, height: d + 20)) { ctx, size in
                let gold = Color(hex: 0xc99a3a)
                ctx.fill(Path(ellipseIn: CGRect(origin: .zero, size: size)), with: .radialGradient(
                    Gradient(stops: [.init(color: gold, location: 0.9 * d / (d + 20)), .init(color: gold.opacity(0), location: 1)]),
                    center: CGPoint(x: size.width / 2, y: size.height / 2), startRadius: 0, endRadius: size.width / 2))
            }
            AmbientLayer(fps: 30) { size in
                let c = CGPoint(x: size.width / 2, y: size.height / 2)
                let swell = AmbientTrack(keyPath: "transform.scale", period: 1.8) { 1 + 0.12 * ambientBreath($0, period: 1.8) }
                return [
                    AmbientSprite(art: glow, center: c, opacity: 0.25, tracks: [
                        swell, AmbientTrack(keyPath: "opacity", period: 1.8) { 0.25 + 0.65 * ambientBreath($0, period: 1.8) }]),
                    AmbientSprite(art: disc, center: c, tracks: [swell]),
                ]
            }
            .frame(width: d, height: d)
        } else {
            Canvas { ctx, size in Self.draw(&ctx, size, icon: icon) }.frame(width: d, height: d)
        }
    }
}

/// On the Temple's page, at the top: the two-player duel (found without scrolling past the games).
private struct DuelChip: View {
    let wide: Bool
    let action: () -> Void
    var body: some View {
        Button(action: action) {
            HStack(spacing: 8) {
                Text("⚔️").font(.system(size: wide ? 22 : 19))
                Text("DUEL A FRIEND").font(luCinzel(wide ? 14 : 12, bold: true)).tracking(1)
                    .foregroundStyle(Color(hex: 0xfff3d6))
            }
            .padding(.horizontal, 14).frame(height: 44)
            .background(Capsule().fill(Color(hex: 0x7a1f1a)).overlay(Capsule().strokeBorder(Page.gilt, lineWidth: 1.5)))
            .shadow(color: .black.opacity(0.2), radius: 3, y: 2)
        }
        .buttonStyle(PlaqueButtonStyle())
        .accessibilityLabel("Duel a friend")
    }
}

/// Under the Temple's games: the two-player duel (two kids at opposite ends of one iPad).
private struct DuelInvite: View {
    let wide: Bool
    let action: () -> Void
    var body: some View {
        Button(action: action) {
            HStack(spacing: 14) {
                Text("⚔️").font(.system(size: wide ? 34 : 28))
                VStack(alignment: .leading, spacing: 2) {
                    Text("DUEL FOR TWO").font(luCinzel(wide ? 18 : 16, bold: true)).tracking(1.2)
                        .foregroundStyle(Color(hex: 0xfff3d6))
                    Text("Race a friend at sums and tables — one iPad, two ends")
                        .font(luGaramond(wide ? 16 : 14, semibold: true))
                        .foregroundStyle(Color(hex: 0xfff3d6).opacity(0.8))
                        .fixedSize(horizontal: false, vertical: true)
                }
                Spacer(minLength: 0)
                Image(systemName: "chevron.right").font(.system(size: 16, weight: .bold))
                    .foregroundStyle(Page.gilt)
            }
            .padding(.horizontal, 18).padding(.vertical, wide ? 16 : 12)
            .background(RoundedRectangle(cornerRadius: 14).fill(Color(hex: 0x7a1f1a))
                .overlay(RoundedRectangle(cornerRadius: 14).strokeBorder(Page.gilt, lineWidth: 1.5)))
            .shadow(color: .black.opacity(0.2), radius: 3, y: 2)
        }
        .buttonStyle(PlaqueButtonStyle())
        .accessibilityLabel("Duel for two")
    }
}

/// Games that can't be played without hearing them: their world-page tablet says so.
enum WorldSoundNote {
    static func note(_ g: GameID) -> (text: String, spoken: String)? {
        switch g {
        case .echoCave: return ("🔊 Needs sound", "Needs sound")
        case .comedyTragedy: return ("🔊 Needs sound — or 👀 see it", "Needs sound, or turn on See the music")
        default: return nil
        }
    }
}
