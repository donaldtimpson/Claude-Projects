import SwiftUI

// MARK: - Shell feel: the juice every game gets for free
//
// `ArcadeShell` reacts to the run on its own, so all 40 games feel alive with no code of their own:
//   • a right answer → a burst of the world's sparks (`ArcadeBurst`) where the child just touched,
//     at a point the game reports (`model.burst(at:)`), or else the middle of the play area. Games
//     with their own burst kit (VesBurst, MarketSparks, LibraryBurst, …) are listed in
//     `ArcadeFeel.selfBursting` so the two never double up;
//   • a streak → a flame inside the HUD purse from ×3; at ×5, ×10, ×15 … a sting (`Sfx.streak`),
//     a big burst at the purse, a cheer in the HUD's notice slot and a small bonus coin;
//   • a miss → a quick coral glow at the screen's edges and a small shake (no shake under Reduce
//     Motion);
//   • a plain level-up → a "Level 4!" ribbon over the laurel path with a confetti puff, while play
//     carries on. HUD notices (level, "Now hearts count!", streak cheers) queue and show one at a
//     time in the path's slot — never over the play area;
//   • the right-answer ding plays on the world's own instrument (`Sfx.timbre`).
// Everything here is one-shot Core Animation (a state flip inside `withAnimation`), never per-frame work.

/// A world's sparks and sound.
struct ArcadeFeel {
    let colors: [UInt]
    let glyphs: [String]
    let timbre: SfxTimbre

    static let house = ArcadeFeel(colors: [Lu.gold, Lu.ink, Lu.tangerine], glyphs: ["✨", "⭐️"], timbre: .bell)

    /// Per world (by subject, as in `ludusWorlds`).
    static func of(_ game: GameID?) -> ArcadeFeel {
        guard let game, let w = ludusWorlds.first(where: { $0.games.contains { $0.game == game } }) else { return house }
        switch w.subject {
        case "Math":                return ArcadeFeel(colors: [Lu.gold, Lu.coral, 0xfff3c4], glyphs: ["⭐️", "✨"], timbre: .marimba)
        case "Geography":           return ArcadeFeel(colors: [Lu.sky, 0xbfe8ff, Lu.gold], glyphs: ["✨", "💫"], timbre: .chime)
        case "Language Arts":       return ArcadeFeel(colors: [Lu.mint, Lu.gold, 0xf3e2b8], glyphs: ["✨", "🌟"], timbre: .kalimba)
        case "Logic & Puzzles":     return ArcadeFeel(colors: [Lu.grape, Lu.gold, 0xe9d8ff], glyphs: ["⭐️", "🏆"], timbre: .brass)
        case "Science":             return ArcadeFeel(colors: [Lu.tangerine, Lu.coral, Lu.gold], glyphs: ["✨", "🫧"], timbre: .bubble)
        case "History":             return ArcadeFeel(colors: [Lu.gold, 0xd08a4e, Lu.ink], glyphs: ["⭐️", "✨"], timbre: .bell)
        case "Money & Life Skills": return ArcadeFeel(colors: [Lu.gold, Lu.silver, Lu.mint], glyphs: ["🪙", "✨"], timbre: .woodblock)
        case "Music":               return ArcadeFeel(colors: [Lu.coral, Lu.grape, Lu.gold], glyphs: ["🎵", "🎶"], timbre: .harp)
        default:                    return house
        }
    }

    /// Games that already burst on a right answer with their own kit: the shell's burst skips them
    /// (a game can also say so itself by overriding `ArcadeModel.shellBurst`).
    static let selfBursting: Set<GameID> = [
        .ballista,          // GoldBurst at the smashed pot
        .timesTableNinja,   // fruit splats
        .flagFrenzy,        // balloon pops + sparks
        .synonymSnake,      // LibraryBurst on each word eaten
        .minervaOwl,        // LibraryBurst at the caught moth
        .scrollCatcher,     // its own spark particles
        .mosaicMender,      // the tile's sparkle
        .torches,           // ASConfetti
        .timeGuard,         // TGSparks
        .forge, .seesaw, .critterSort, .zookeeper, .dressMarcus,   // VesBurst
        .figStall, .porcus, .bakery,                                // MarketSparks
    ]
}

/// DEBUG `LUDUS_FX_HOLD=n`: every shell effect lasts n× longer (so a screenshot can catch it).
enum ArcadeFX {
    static let hold: Double = {
        #if DEBUG
        if let s = ProcessInfo.processInfo.environment["LUDUS_FX_HOLD"], let n = Double(s), n > 0 { return n }
        #endif
        return 1
    }()
}

// MARK: Praise

/// Short, rotating, kid-friendly praise. Shell-level text: the shell shows it at streak milestones,
/// and games may ask for a line per round (`ArcadeModel.praise(_:)`).
enum ArcadePraise {
    static let lines = ["Great!", "Nice one!", "Brilliant!", "Super!", "Well done!", "You got it!",
                        "Perfect!", "Splendid!", "Excellent!", "Bravo!", "Fantastic!", "Spot on!",
                        "Wonderful!", "Way to go!", "Terrific!", "Yes!"]

    /// The line for a round: the same round always gets the same line (a redraw can't change it),
    /// and the next round never repeats it.
    static func line(_ roundID: Int) -> String {
        let n = lines.count
        // 7 is coprime to 16: consecutive rounds walk the whole list in a scrambled order.
        let i = ((roundID % n + n) * 7 + 3) % n
        return lines[i]
    }

    /// A streak milestone's cheer.
    static func streak(_ n: Int) -> String {
        switch n {
        case ..<10: return "On fire!"
        case ..<15: return "Unstoppable!"
        case ..<20: return "Blazing!"
        default: return "Legendary!"
        }
    }

    #if DEBUG
    static func selfCheck() {
        var ok = true
        var seen = Set<String>()
        for r in -40..<400 {
            let a = line(r), b = line(r + 1)
            if a == b { ok = false; NSLog("PRAISE repeat at round %d: %@", r, a) }
            seen.insert(a)
        }
        if seen.count != lines.count { ok = false; NSLog("PRAISE only %d of %d lines used", seen.count, lines.count) }
        NSLog("PRAISE SELFCHECK %@", ok ? "PASS" : "FAIL")
    }
    #endif
}

// MARK: Burst

/// The shell's frame on the screen (to turn a touch's window point into shell coordinates).
struct ShellScreenFrameKey: PreferenceKey {
    static var defaultValue: CGRect = .zero
    static func reduce(value: inout CGRect, nextValue: () -> CGRect) {
        let n = nextValue(); if n != .zero { value = n }
    }
}

/// One shell burst in flight.
struct ShellBurst: Identifiable {
    let id = UUID()
    let at: CGPoint
    let big: Bool
    let seed: Int
}

/// A one-shot puff of the world's sparks from a point: a ring, coloured stars and a couple of the
/// world's emoji flying out. Insert it, remove it ~0.8 s later.
struct ArcadeBurst: View {
    let feel: ArcadeFeel
    var big = false
    var seed = 0
    private let still = LudusMotion.reduced
    @State private var go = false
    @State private var fade = false

    var body: some View {
        let n = big ? 14 : 9
        let radius: CGFloat = big ? 130 : 96
        // Reduce Motion: nothing flies — the sparks appear in a ring where they'd land, and fade.
        let fly = go || still
        ZStack {
            Circle()
                .stroke(Color(hex: feel.colors[0]), lineWidth: big ? 5 : 3.5)
                .frame(width: 44, height: 44)
                .scaleEffect(still ? (big ? 2.4 : 1.8) : (go ? (big ? 3.4 : 2.5) : 0.3))
                .opacity(fade ? 0 : 0.9)
            ForEach(0..<n, id: \.self) { i in
                let a = Double(i) / Double(n) * 2 * .pi + Double(libHash(i, seed)) * 0.6
                let r = radius * (still ? 0.5 : 0.7 + 0.45 * libHash(i + 7, seed))
                particle(i)
                    .rotationEffect(.degrees(go && !still ? Double(libHash(i, seed + 3)) * 240 - 120 : 0))
                    .scaleEffect(fly ? 1 : 0.3)
                    .offset(x: fly ? cos(a) * r : 0, y: fly ? sin(a) * r + 14 : 0)
                    .opacity(fade ? 0 : 1)
            }
        }
        .frame(width: 10, height: 10)
        .allowsHitTesting(false)
        .accessibilityHidden(true)
        .onAppear {
            withAnimation(.easeOut(duration: 0.7 * ArcadeFX.hold)) { go = true }
            // Full strength while flying out; fading only over the last part.
            withAnimation(.easeIn(duration: 0.35 * ArcadeFX.hold).delay(0.35 * ArcadeFX.hold)) { fade = true }
        }
    }

    @ViewBuilder private func particle(_ i: Int) -> some View {
        if i % 4 == 0 {
            Text(feel.glyphs[(i / 4) % feel.glyphs.count]).font(.system(size: big ? 30 : 26))
        } else {
            Image(systemName: i % 2 == 0 ? "star.fill" : "sparkle")
                .font(.system(size: (big ? 20 : 17) + 7 * libHash(i, seed + 9), weight: .black))
                .foregroundStyle(Color(hex: feel.colors[i % feel.colors.count]))
                .shadow(color: .black.opacity(0.25), radius: 1, y: 1)
        }
    }
}

/// Confetti: little coloured slips thrown up and out, tumbling as they fall.
struct ConfettiPuff: View {
    let colors: [UInt]
    var count = 18
    var spread: CGFloat = 150
    /// Thrown up and out only (from the HUD: the slips never fall onto the play area).
    var rise = false
    @State private var go = false
    var body: some View {
        ZStack {
            // Reduce Motion: no confetti at all (the ribbon / card says it).
            if !LudusMotion.reduced { ForEach(0..<count, id: \.self) { i in
                let x = (libHash(i, 41) - 0.5) * 2 * spread
                let y = rise ? -10 - libHash(i, 43) * 50 : -40 + libHash(i, 43) * 130
                RoundedRectangle(cornerRadius: 1.5)
                    .fill(Color(hex: colors[i % colors.count]))
                    .frame(width: 7, height: 11)
                    .rotation3DEffect(.degrees(go ? 360 + Double(libHash(i, 47)) * 360 : 0), axis: (x: 1, y: 0.4, z: 0.2))
                    .offset(x: go ? x : 0, y: go ? y : 0)
                    .opacity(go ? 0 : 1)
            } }
        }
        .frame(width: 10, height: 10)
        .allowsHitTesting(false)
        .accessibilityHidden(true)
        .onAppear { withAnimation(.easeOut(duration: 1.1 * ArcadeFX.hold)) { go = true } }
    }
}

// MARK: HUD streak flame

/// Inside the purse, beside the coins, from ×3: a flame and the streak, glowing a little more as it
/// grows. Never hangs below the HUD (it used to, and sat on prompts and speaker buttons).
struct StreakFlame: View {
    let streak: Int
    @State private var flick = false
    var body: some View {
        HStack(spacing: 0) {
            Text("🔥").font(.system(size: 12))
                .scaleEffect(flick ? 1.14 : 0.92, anchor: .bottom)
            Text("\(streak)").font(luFont(13, .black)).monospacedDigit().foregroundStyle(.white)
                .contentTransition(.numericText())
                .lineLimit(1).fixedSize()
        }
        .padding(.leading, 3).padding(.trailing, 5).padding(.vertical, 1)
        .background(Capsule().fill(LinearGradient(colors: [Color(hex: Lu.tangerine), Color(hex: Lu.coral)],
                                                  startPoint: .top, endPoint: .bottom)))
        .overlay(Capsule().stroke(Color(hex: Lu.gold).opacity(0.8), lineWidth: 1))
        .shadow(color: Color(hex: Lu.tangerine).opacity(0.6), radius: 2 + CGFloat(min(streak, 12)) * 0.3)
        .fixedSize()
        .onAppear {
            // Reduce Motion: the flame stays still (no endless flicker).
            guard !LudusMotion.reduced else { return }
            withAnimation(.easeInOut(duration: 0.32).repeatForever(autoreverses: true)) { flick = true }
        }
        .allowsHitTesting(false)
        .accessibilityLabel("Streak of \(streak)")
    }
}

// MARK: HUD notices

/// A moment the HUD announces without stopping play. Shown one at a time in the laurel path's slot.
struct HUDNotice: Equatable, Identifiable {
    enum Kind { case level, hearts, cheer }
    let id = UUID()
    let kind: Kind
    private(set) var text: String
    private(set) var level: Int
    static func level(_ n: Int) -> HUDNotice { HUDNotice(kind: .level, text: "Level \(n)!", level: n) }
    static var hearts: HUDNotice { HUDNotice(kind: .hearts, text: "Now hearts count!", level: 0) }
    static func cheer(_ text: String, _ streak: Int) -> HUDNotice { HUDNotice(kind: .cheer, text: "\(text) ×\(streak)", level: streak) }
    /// A cheer keeps counting while it shows (or waits): "Unstoppable! ×12", never ×10 beside the
    /// HUD's ×12 flame. The same notice (id), so it doesn't pop in again.
    func counting(_ streak: Int) -> HUDNotice {
        guard kind == .cheer, streak > level else { return self }
        var n = self
        n.level = streak
        n.text = "\(ArcadePraise.streak(streak)) ×\(streak)"
        return n
    }
    var duration: Double {
        switch kind { case .level: return 1.5; case .hearts: return 2.4; case .cheer: return 1.6 }
    }
}

/// A notice, drawn to fit over the laurel path (it scales its text down rather than spill).
struct HUDNoticeView: View {
    let notice: HUDNotice
    let feel: ArcadeFeel
    var body: some View {
        switch notice.kind {
        case .level:
            LevelRibbon(level: notice.level, feel: feel)
        case .hearts:
            label("❤️", fill: [Lu.coral, 0xd9534a])
        case .cheer:
            label("🔥", fill: [Lu.tangerine, Lu.coral])
        }
    }

    private func label(_ icon: String, fill: [UInt]) -> some View {
        Text("\(icon) \(notice.text)")
            .font(luFont(15, .heavy)).foregroundStyle(.white)
            .lineLimit(1).minimumScaleFactor(0.55)
            .padding(.horizontal, 12).padding(.vertical, 7)
            .background(Capsule().fill(LinearGradient(colors: fill.map { Color(hex: $0) }, startPoint: .top, endPoint: .bottom)))
            .overlay(Capsule().stroke(Color(hex: Lu.gold).opacity(0.7), lineWidth: 1))
            .shadow(color: .black.opacity(0.3), radius: 3, y: 2)
            .padding(.horizontal, 2)
            .allowsHitTesting(false)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(notice.text)
    }
}

// MARK: Level ribbon

/// A plain level-up, said without stopping play: a ribbon over the laurel path and a small confetti puff.
struct LevelRibbon: View {
    let level: Int
    let feel: ArcadeFeel
    private let still = LudusMotion.reduced
    @State private var shown = false
    var body: some View {
        ZStack {
            ConfettiPuff(colors: feel.colors + [Lu.gold], count: 16, spread: 90, rise: true)
            Text("Level \(level)!")
                .font(luSerif(22, .black)).foregroundStyle(Color(hex: Lu.inkDark))
                .lineLimit(1).minimumScaleFactor(0.6)
                .padding(.horizontal, 22).padding(.vertical, 5)
                .background(RibbonShape().fill(LinearGradient(colors: [Color(hex: 0xffe58a), Color(hex: Lu.gold), Color(hex: 0xd9a52c)],
                                                              startPoint: .top, endPoint: .bottom)))
                .overlay(RibbonShape().stroke(Color(hex: 0x8a6420), lineWidth: 1.5))
                .shadow(color: .black.opacity(0.35), radius: 4, y: 3)
                // Reduce Motion: no pop and tilt — the ribbon just fades in.
                .scaleEffect(shown || still ? 1 : 0.4)
                .rotationEffect(.degrees(shown || still ? 0 : -8))
                .opacity(shown ? 1 : 0)
        }
        .allowsHitTesting(false)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Level \(level)")
        .onAppear { withAnimation(still ? .easeOut(duration: 0.2) : .spring(response: 0.35, dampingFraction: 0.55)) { shown = true } }
    }
}

/// A banner with swallow-tailed ends.
private struct RibbonShape: Shape {
    func path(in r: CGRect) -> Path {
        let n: CGFloat = 10
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.minY))
        p.addLine(to: CGPoint(x: r.maxX, y: r.minY))
        p.addLine(to: CGPoint(x: r.maxX - n, y: r.midY))
        p.addLine(to: CGPoint(x: r.maxX, y: r.maxY))
        p.addLine(to: CGPoint(x: r.minX, y: r.maxY))
        p.addLine(to: CGPoint(x: r.minX + n, y: r.midY))
        p.closeSubpath()
        return p
    }
}

// MARK: Miss

/// A coral glow at the screen's edges (the centre stays clear, so the right answer shows through).
struct MissVignette: View {
    var body: some View {
        GeometryReader { g in
            let m = min(g.size.width, g.size.height)
            // Elliptical (stretched to the screen's shape) so the long sides glow too.
            EllipticalGradient(colors: [.clear, Color(hex: Lu.coral).opacity(0.35), Color(hex: Lu.coral).opacity(0.85)],
                               center: .center, startRadiusFraction: 0.36, endRadiusFraction: 0.62)
                .frame(width: g.size.width, height: g.size.height)
                .overlay(Rectangle().strokeBorder(Color(hex: Lu.coral).opacity(0.7), lineWidth: m * 0.02))
        }
        .ignoresSafeArea()
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

/// A small side-to-side shake as `t` runs 0 → 1 (dies away).
struct ArcadeShake: GeometryEffect {
    var t: CGFloat
    var amount: CGFloat = 7
    var animatableData: CGFloat {
        get { t }
        set { t = newValue }
    }
    func effectValue(size: CGSize) -> ProjectionTransform {
        guard t > 0, t < 1, !LudusMotion.reduced else { return ProjectionTransform(.identity) }
        return ProjectionTransform(CGAffineTransform(translationX: amount * sin(t * .pi * 6) * (1 - t), y: 0))
    }
}

// MARK: Praise float

struct ShellPraise: Identifiable {
    let id = UUID()
    let text: String
    let at: CGPoint
}

/// A praise line drifting up from a point and fading.
struct PraiseFloat: View {
    let text: String
    var color: UInt = Lu.gold
    @State private var go = false
    var body: some View {
        Text(text)
            .font(luSerif(24, .black))
            .foregroundStyle(Color(hex: color))
            .shadow(color: .black.opacity(0.7), radius: 0, x: 0, y: 2)
            .shadow(color: .black.opacity(0.4), radius: 4)
            .fixedSize()
            .scaleEffect(go ? 1 : 0.6)
            .offset(y: go ? -34 : 0)
            .opacity(go ? 0 : 1)
            .allowsHitTesting(false)
            .onAppear { withAnimation(.easeIn(duration: 1.1 * ArcadeFX.hold).delay(0.1)) { go = true } }
    }
}
