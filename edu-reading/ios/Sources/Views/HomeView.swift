import SwiftUI

struct HomeView: View {
    @Environment(Progress.self) private var progress
    @Environment(Settings.self) private var settings
    @Environment(Profiles.self) private var profiles
    private let c = ReadingContent.shared

    /// Two columns on a phone, more as the screen allows — never giant empty tiles.
    private let grid = [GridItem(.adaptive(minimum: 150, maximum: 220), spacing: 12)]
    /// Set once the page has moved: the frost under the status bar shows only then.
    @State private var scrolled = false

    var body: some View {
        NavigationStack {
            GeometryReader { geo in
                let wide = geo.size.width > 640
                ScrollView {
                    VStack(alignment: .leading, spacing: 22) {
                        header

                        // ONE thing to press, and beside it the thing children ask for.
                        // The path decides what's inside Play; a child who can't read
                        // the rest of this screen can still start here.
                        let hero = Group {
                            NavigationLink { SessionView() } label: { PlayCard() }
                                .buttonStyle(.plain)
                            NavigationLink { DrawHub() } label: { DrawCard(slim: !wide) }
                                .buttonStyle(.plain)
                        }
                        if wide { HStack(spacing: 16) { hero } } else { VStack(spacing: 14) { hero } }

                        if !progress.stickers.isEmpty {
                            NavigationLink { WorldView() } label: {
                                StickerBoard(stickers: Array(progress.stickers.suffix(wide ? 24 : 14)), size: 28)
                                    .frame(maxWidth: .infinity)
                                    .padding(12)
                                    .background(Skin.live.card.opacity(0.7), in: RoundedRectangle(cornerRadius: 18))
                            }
                            .buttonStyle(.plain)
                        }

                        // Everything else, to explore freely — big pictures rather than a
                        // list of names, so a pre-reader still has somewhere to aim.
                        section("LISTEN AND PLAY") {
                            GridTile(emoji: "🖼️", tint: 0xD9646E, name: "Look and Say") { PictureDecksHub() }
                            GridTile(emoji: "🔎", tint: 0x3E8FA8, name: "Find It") { QuizView() }
                            if Voice.shared.hasAnyLetterAudio {
                                GridTile(emoji: "👂", tint: 0x2E7D6E, name: "Sound Hunt") { SoundGameView(mode: .blend) }
                                GridTile(emoji: "🔉", tint: 0xC8433A, name: "First Sound") { SoundGameView(mode: .first) }
                                GridTile(emoji: "🅰️", tint: 0xE0A038, name: "Letter Sounds") { LetterSoundView() }
                            }
                            GridTile(emoji: "🎵", tint: 0x7A5EA8, name: "Rhyme Time") { RhymeView() }
                            GridTile(emoji: "🃏", tint: 0x5C7FC4, name: "Match Up") { MatchView() }
                        }
                        section("READ") {
                            GridTile(emoji: "🔤", tint: 0xE0A038, name: "Letters") { LettersView() }
                            GridTile(emoji: "🤝", tint: 0x2E7D6E, name: "Blending") { BlendingView() }
                            GridTile(emoji: "🐱", tint: 0x3E9077, name: "Word Families") { WordBlendingView() }
                            GridTile(emoji: "📝", tint: 0x3B7EA1, name: "Words") { WordsView() }
                            GridTile(emoji: "❤️", tint: 0xC8433A, name: "By Heart") { HeartWordsView() }
                            GridTile(emoji: "💬", tint: 0x7A5EA8, name: "Sentences") { SentencesView() }
                            GridTile(emoji: "📚", tint: 0x2E9E4F, name: "Little Books") { BooksView() }
                        }
                        section("WRITE") {
                            GridTile(emoji: "✏️", tint: 0x7A5EA8, name: "Trace") { TraceView() }
                            GridTile(emoji: "🧩", tint: 0xC98A3E, name: "Build a Word") { SpellView() }
                        }
                        section("MORE") {
                            GridTile(emoji: "🎨", tint: 0x4E8FBF, name: "Colors") { ColorsView() }
                            GridTile(emoji: "🔷", tint: 0x6FA368, name: "Shapes") { ShapesView() }
                            GridTile(emoji: "🔢", tint: 0xC98A3E, name: "Numbers") { NumbersView() }
                        }

                        NavigationLink { ParentGateView() } label: {
                            Label("For grown-ups", systemImage: "lock.fill")
                                .font(.andika(14))
                                .foregroundStyle(Skin.live.onSkySoft)
                                .frame(maxWidth: .infinity, minHeight: 44)
                        }
                        .buttonStyle(.plain)
                    }
                    .padding(18)
                    .frame(maxWidth: 980)
                    .frame(maxWidth: .infinity)
                }
                .homeScrollWatch($scrolled)
                // The page's own frost under the status bar, the same strength and
                // depth as Android's: the system's scroll edge effect is too faint to
                // hide a tile passing under the clock.
                .overlay(alignment: .top) {
                    StatusFrost(height: geo.safeAreaInsets.top + 14)
                        .opacity(scrolled ? 1 : 0)
                        .animation(.easeOut(duration: 0.18), value: scrolled)
                        .offset(y: -geo.safeAreaInsets.top)
                        .allowsHitTesting(false)
                }
            }
            .background(Skin.current.appGround.ignoresSafeArea())
            .toolbar(.hidden, for: .navigationBar)
        }
        .tint(Theme.go)
    }

    /// Who is playing (tap your face to change) and the way into My World.
    private var header: some View {
        HStack(spacing: 12) {
            NavigationLink { ProfilePicker() } label: {
                HStack(spacing: 10) {
                    Text(profiles.current?.face ?? "🌱").font(.system(size: 38))
                        .frame(width: 58, height: 58)
                        .background(Skin.live.card, in: Circle())
                        .overlay(Circle().stroke(Skin.live.accent.opacity(0.5), lineWidth: 2))
                    Text(profiles.current?.name ?? "")
                        .font(.andika(22, bold: true)).foregroundStyle(Skin.live.onSky)
                }
            }
            .buttonStyle(.plain)
            Spacer()
            NavigationLink { WorldView() } label: {
                HStack(spacing: 6) {
                    Text("🏆").font(.system(size: 22))
                    Text("\(progress.awards.count)").font(.andika(17, bold: true))
                        .foregroundStyle(Skin.live.cardInk)
                }
                .padding(.horizontal, 14).frame(height: 46)
                .background(Skin.live.card, in: Capsule())
            }
            .buttonStyle(.plain)
        }
        .padding(.top, 4)
    }

    @ViewBuilder
    private func section<C: View>(_ title: String, @ViewBuilder _ tiles: () -> C) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(title)
                .font(.andika(12, bold: true)).kerning(1.4)
                .foregroundStyle(Skin.live.onSkySoft)
            LazyVGrid(columns: grid, spacing: 12) { tiles() }
        }
    }
}

/// The big button. The child sees a play triangle and today's picture; the small
/// line underneath is for the grown-up — what today is working on.
/// A strong blur that fades out downwards, under Home's status bar (Android's
/// EdgeFrost draws the same strip).
private struct StatusFrost: View {
    let height: CGFloat
    var body: some View {
        Rectangle().fill(.regularMaterial)
            .frame(height: height)
            .mask(LinearGradient(stops: [.init(color: .black, location: 0), .init(color: .black, location: 0.55),
                                         .init(color: .clear, location: 1)],
                                 startPoint: .top, endPoint: .bottom))
    }
}

private extension View {
    /// Tracks whether the page has left its top, and hides the system's own (fainter)
    /// edge effect so only one frost is drawn.
    @ViewBuilder func homeScrollWatch(_ scrolled: Binding<Bool>) -> some View {
        let watched = onScrollGeometryChange(for: Bool.self) { g in
            g.contentOffset.y + g.contentInsets.top > 0.5
        } action: { _, v in scrolled.wrappedValue = v }
        if #available(iOS 26, *) {
            watched.scrollEdgeEffectHidden(true, for: .top)
        } else {
            watched
        }
    }
}

private struct PlayCard: View {
    @Environment(Progress.self) private var progress

    var body: some View {
        let step = LearningPath.current(progress)
        // A fixed warm colour, not the theme accent: the plain Classroom theme's
        // accent is grey, and this must be the brightest thing on the screen.
        let accent = Color(hex: 0xE0724E)
        HStack(spacing: 18) {
            ZStack {
                Circle().fill(.white).frame(width: 92, height: 92)
                Image(systemName: "play.fill").font(.system(size: 40, weight: .heavy))
                    .foregroundStyle(accent).offset(x: 4)
            }
            .shadow(color: .black.opacity(0.15), radius: 6, y: 3)
            VStack(alignment: .leading, spacing: 6) {
                Text(step.emoji).font(.system(size: 44))
                Text(step.title)
                    .font(.andika(14, bold: true)).foregroundStyle(.white.opacity(0.92))
                    .lineLimit(2)
            }
            Spacer(minLength: 0)
        }
        .padding(20)
        .frame(maxWidth: .infinity, minHeight: 140)
        .background(
            LinearGradient(colors: [accent, accent.mixed(with: .black, amount: 0.18)],
                           startPoint: .topLeading, endPoint: .bottomTrailing),
            in: RoundedRectangle(cornerRadius: 28, style: .continuous))
        .shadow(color: accent.opacity(0.35), radius: 12, y: 6)
    }
}

/// The way into the Draw studio: the child's latest picture if there is one
/// (their own work, moving), otherwise a blank page waiting for their first one —
/// never a ready-made picture a grown-up could mistake for the child's.
private struct DrawCard: View {
    /// On a phone the cards stack: Draw is the smaller one, so Play stays the
    /// biggest, brightest thing on the screen.
    var slim = false
    @Environment(Progress.self) private var progress
    private let store = DrawingStore.shared

    var body: some View {
        let accent = Color(hex: 0x4E8FBF)
        HStack(spacing: 18) {
            Group {
                if let d = store.drawings.first { DrawArt(drawing: d, alive: true, scenery: true) }
                else { BlankPage() }
            }
            .padding(slim ? 5 : 8)
            .frame(width: slim ? 70 : 104, height: slim ? 70 : 104)
            .background(.white, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
            .shadow(color: .black.opacity(0.15), radius: 6, y: 3)
            VStack(alignment: .leading, spacing: 6) {
                Text("🖍️").font(.system(size: slim ? 32 : 44))
                Text("Draw").font(.andika(14, bold: true)).foregroundStyle(.white.opacity(0.92))
            }
            Spacer(minLength: 0)
        }
        .padding(slim ? 12 : 18)
        .frame(maxWidth: .infinity, minHeight: slim ? 94 : 140)
        .background(
            LinearGradient(colors: [accent, accent.mixed(with: .black, amount: 0.2)],
                           startPoint: .topLeading, endPoint: .bottomTrailing),
            in: RoundedRectangle(cornerRadius: 28, style: .continuous))
        .shadow(color: accent.opacity(0.35), radius: 12, y: 6)
        .onAppear { store.load(progress.profileID) }
        .accessibilityLabel("Draw")
    }
}

/// A new child's Draw card: an empty page, a dashed edge and a plus. Drawn with
/// plain strokes so it is the same shape on Android.
private struct BlankPage: View {
    var body: some View {
        Canvas { ctx, size in
            let ink = Color(hex: 0xB8C2CC)
            let s = min(size.width, size.height)
            let r = CGRect(x: (size.width - s) / 2, y: (size.height - s) / 2, width: s, height: s)
                .insetBy(dx: s * 0.06, dy: s * 0.06)
            ctx.stroke(Path(roundedRect: r, cornerRadius: s * 0.12),
                       with: .color(ink),
                       style: StrokeStyle(lineWidth: s * 0.04, lineCap: .round, dash: [s * 0.09, s * 0.07]))
            let c = CGPoint(x: r.midX, y: r.midY), arm = s * 0.17
            var plus = Path()
            plus.move(to: CGPoint(x: c.x - arm, y: c.y)); plus.addLine(to: CGPoint(x: c.x + arm, y: c.y))
            plus.move(to: CGPoint(x: c.x, y: c.y - arm)); plus.addLine(to: CGPoint(x: c.x, y: c.y + arm))
            ctx.stroke(plus, with: .color(ink), style: StrokeStyle(lineWidth: s * 0.07, lineCap: .round))
        }
        .accessibilityHidden(true)
    }
}

/// An explore tile: a big picture and a short name, in the deck's colour.
private struct GridTile<Destination: View>: View {
    let emoji: String
    var tint: UInt = 0x63777F
    let name: String
    @ViewBuilder let destination: () -> Destination

    var body: some View {
        let colour = Color(hex: tint)
        let skin = Skin.current
        NavigationLink { destination() } label: {
            VStack(spacing: 6) {
                Text(emoji).font(.system(size: 44))
                    // The music note is drawn in black ink: on a night place's dark
                    // tile it sits on a soft light disc so it can still be seen.
                    .background {
                        if emoji == "🎵" && Skin.live.darkCard {
                            Circle().fill(Color.white.opacity(0.7)).frame(width: 56, height: 56)
                        }
                    }
                Text(name).font(.andika(15, bold: true)).foregroundStyle(Skin.live.cardInk)
                    .lineLimit(1).minimumScaleFactor(0.7)
            }
            .frame(maxWidth: .infinity, minHeight: 104)
            .background(skin.tileFill.mixed(with: colour, amount: 0.10))
            .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 20, style: .continuous)
                .stroke(colour.mixed(with: skin.tileFill, amount: 0.55), lineWidth: 1.5))
            .shadow(color: .black.opacity(0.05), radius: 5, y: 3)
        }
        .buttonStyle(.plain)
    }
}
