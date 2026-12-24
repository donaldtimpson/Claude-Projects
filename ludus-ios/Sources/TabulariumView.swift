import SwiftUI

// MARK: - The Tabularium — the hall of records
//
// Opened by tapping the rank on the home bar. One place to see how far you've come: the rank
// ladder (Tiro → Consul) with how many aurei to the next rung, and the laurel wall — every world's
// games as wax emblems, ringed in the metal of the best laurel held, three pips each for the
// laurels still to win. Plus the sound switch and "Switch player".
//
// Sideways iPad: the ladder is a column on the left, the whole wall on the right, no scrolling.
// Upright (iPad and phone): the ladder sits above the wall.

private enum Tb {
    static let red = Color(hex: 0x8f2a1e)
    static let redDeep = Color(hex: 0x5e1812)
    static let gold = Color(hex: 0xd9a944)
    static let parchment = Color(hex: 0xf4e7c9)
    static let parchment2 = Color(hex: 0xe6d1a3)
    static let ink = Color(hex: 0x3a2412)
    /// Laurel metals, tuned to read on parchment (the in-game silver is too pale here).
    static func metal(_ m: Medal) -> Color {
        switch m {
        case .none: return ink.opacity(0.18)
        case .bronze: return Color(hex: 0xa8612a)
        case .silver: return Color(hex: 0x8a96a3)
        case .gold: return Color(hex: 0xc9910f)
        }
    }
}

struct TabulariumView: View {
    let onClose: () -> Void
    @State private var sound = LudusSettings.sound
    /// Relaxed timing for the current player (more time in every timed game).
    @State private var relaxed = LudusPace.relaxed
    @ObservedObject private var profiles = LudusProfiles.shared
    @State private var duel = false

    /// Laurels held across the arcade — counted ONE way everywhere: each bronze, silver and gold
    /// wreath is one laurel (so a game with gold holds three), out of three per game.
    static var laurels: (held: Int, total: Int) {
        let specs = ludusWorlds.flatMap { $0.games.filter(\.playable) }
        return (specs.reduce(0) { $0 + $1.medal.rawValue }, specs.count * 3)
    }

    /// Read the rank out on arrival (a pre-reader can't read the inscription).
    private func announce() {
        let (held, _) = Self.laurels
        let r = LudusEconomy.rank
        var s = "You are a \(r.name)! You have \(held) laurel\(held == 1 ? "" : "s")."
        if held == 0 { s = "You are a \(r.name)! Win a game to earn your first laurel." }
        ShellVoice.say(s)
    }

    var body: some View {
        #if DEBUG
        let _ = ludusSeedDemoLaurels()
        #endif
        GeometryReader { geo in
            let wide = geo.size.width >= 600
            let landscape = wide && geo.size.width > geo.size.height && geo.size.width >= 900
            ZStack {
                LinearGradient(colors: [Tb.red, Tb.redDeep], startPoint: .top, endPoint: .bottom).ignoresSafeArea()
                if landscape {
                    HStack(alignment: .top, spacing: 28) {
                        // The back button and sound switch stay put; the rest scrolls if it must.
                        VStack(spacing: 10) {
                            topBar(wide: true)
                            ScrollView(showsIndicators: false) {
                                VStack(spacing: 14) {
                                    ladder()
                                    playerButton(wide: true)
                                    duelButton(wide: true)
                                    relaxedButton(wide: true)
                                }
                                .padding(.bottom, 12)
                            }
                        }
                        .frame(width: 360)
                        ScrollView(showsIndicators: false) {
                            wall(columns: 2, wide: true, emblem: 54)
                                .frame(minHeight: geo.size.height - 24)
                        }
                        .frame(width: geo.size.width - 360 - 3 * 28)
                    }
                    .padding(.vertical, 12)
                    .frame(width: geo.size.width, height: geo.size.height)
                } else {
                    ScrollView(showsIndicators: false) {
                        VStack(spacing: 16) {
                            topBar(wide: wide)
                            ladder()
                            relaxedButton(wide: wide)
                            wall(columns: wide ? 2 : 1, wide: wide, emblem: wide ? 44 : 54)
                            HStack(spacing: 10) {
                                playerButton(wide: wide)
                                duelButton(wide: wide)
                            }
                            .padding(.top, 6)
                        }
                        .frame(maxWidth: wide ? 640 : .infinity)
                        .padding(.horizontal, 16).padding(.top, 6).padding(.bottom, 24)
                        .frame(maxWidth: .infinity)
                    }
                }
            }
        }
        .statusBarHidden(true)
        .onAppear { DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) { announce() } }
        .onDisappear { ShellVoice.stop() }
        .fullScreenCover(isPresented: $duel) { LudusStage { DuelView(onClose: { duel = false }) } }
    }

    /// The two-player duel, from the hall too (not only on the Temple's page).
    private func duelButton(wide: Bool) -> some View {
        Button { duel = true } label: {
            HStack(spacing: 8) {
                Text("⚔️").font(.system(size: wide ? 22 : 19))
                Text("Duel").font(luCinzel(wide ? 17 : 15)).foregroundStyle(Tb.parchment)
            }
            .padding(.horizontal, 18).frame(minHeight: wide ? 64 : 56)
            .background(Capsule().fill(Tb.redDeep).overlay(Capsule().stroke(Tb.gold, lineWidth: 1.5)))
            .shadow(color: .black.opacity(0.3), radius: 4, y: 2)
        }
        .buttonStyle(PlaqueButtonStyle())
        .accessibilityLabel("Duel a friend")
    }

    /// Relaxed timing, for this player: every timed game gives 1.5× the time (falls, walks, clocks).
    private func relaxedButton(wide: Bool) -> some View {
        Button {
            relaxed.toggle(); LudusPace.relaxed = relaxed
            Sfx.play(.tick)
            ShellVoice.say(relaxed ? "Relaxed timing is on. Timed games go slower." : "Relaxed timing is off.")
        } label: {
            HStack(spacing: 12) {
                Text(relaxed ? "🐢" : "🐇").font(.system(size: wide ? 26 : 23))
                    .frame(width: wide ? 48 : 40, height: wide ? 48 : 40)
                    .background(Circle().fill(Tb.red).overlay(Circle().strokeBorder(Tb.gold, lineWidth: 2)))
                VStack(alignment: .leading, spacing: 0) {
                    Text("Relaxed timing").font(luCinzel(wide ? 19 : 16)).foregroundStyle(Tb.parchment)
                        .lineLimit(1).minimumScaleFactor(0.8)
                    Text(relaxed ? "On — more time in timed games" : "Off — normal speed")
                        .font(luGaramond(wide ? 17 : 15, semibold: true)).foregroundStyle(Tb.gold)
                        .lineLimit(1).minimumScaleFactor(0.8)
                }
                Spacer(minLength: 6)
                // A switch picture: the knob sits right and gilds when it's on.
                ZStack(alignment: relaxed ? .trailing : .leading) {
                    Capsule().fill(relaxed ? Tb.gold : Tb.red).frame(width: 46, height: 26)
                        .overlay(Capsule().stroke(Tb.gold, lineWidth: 1.5))
                    Circle().fill(Tb.parchment).frame(width: 20, height: 20).padding(.horizontal, 3)
                }
                .animation(.easeOut(duration: 0.15), value: relaxed)
            }
            .padding(.leading, 8).padding(.trailing, 14).padding(.vertical, 8)
            .frame(maxWidth: wide ? 360 : 340, minHeight: wide ? 64 : 56)
            .background(Capsule().fill(Tb.redDeep).overlay(Capsule().stroke(Tb.gold, lineWidth: 1.5)))
            .shadow(color: .black.opacity(0.3), radius: 4, y: 2)
        }
        .buttonStyle(PlaqueButtonStyle())
        .accessibilityLabel("Relaxed timing")
        .accessibilityValue(relaxed ? "On" : "Off")
        .accessibilityHint("Gives more time in timed games, for this player")
    }

    // MARK: Chrome

    private func topBar(wide: Bool) -> some View {
        let d: CGFloat = wide ? 54 : 46
        return HStack(alignment: .top) {
            Button(action: onClose) {
                Image(systemName: "chevron.left").font(.system(size: wide ? 21 : 18, weight: .heavy))
                    .foregroundStyle(Tb.gold).frame(width: d, height: d)
                    .background(Circle().fill(Tb.redDeep).overlay(Circle().stroke(Tb.gold, lineWidth: 1.5)))
            }
            .buttonStyle(PlaqueButtonStyle()).accessibilityLabel("Back to the map")
            // On a tablet the title keeps clear of the round buttons (at 30 pt it otherwise filled
            // the 360-pt side column edge to edge and all but touched them).
            Spacer(minLength: wide ? 20 : 4)
            VStack(spacing: 2) {
                Text("TABULARIUM").font(luCinzel(wide ? 30 : 26)).tracking(wide ? 3 : 2.5).foregroundStyle(Tb.parchment)
                    .lineLimit(1).minimumScaleFactor(0.7)
                Text("The hall of records").font(luGaramond(wide ? 18 : 16, semibold: true)).foregroundStyle(Tb.gold)
            }
            .padding(.top, 2)
            Spacer(minLength: wide ? 20 : 4)
            Button {
                sound.toggle(); LudusSettings.sound = sound
                if sound { Sfx.play(.tick) }
            } label: {
                Image(systemName: sound ? "speaker.wave.2.fill" : "speaker.slash.fill")
                    .font(.system(size: wide ? 20 : 17, weight: .bold)).foregroundStyle(Tb.gold)
                    .frame(width: d, height: d)
                    .background(Circle().fill(Tb.redDeep).overlay(Circle().stroke(Tb.gold, lineWidth: 1.5)))
            }
            .buttonStyle(PlaqueButtonStyle()).accessibilityLabel(sound ? "Sound on" : "Sound off")
        }
    }

    /// Who's playing — tap to hand the iPad to someone else (or, with one child, to add a second).
    private func playerButton(wide: Bool) -> some View {
        let p = profiles.current
        let d: CGFloat = wide ? 48 : 40
        return Button {
            // The picker is presented from the app root, so step out of this cover first.
            onClose()
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.45) { LudusProfiles.shared.showPicker = true }
        } label: {
            HStack(spacing: 12) {
                ZStack {
                    if let p {
                        Circle().fill(Color(hex: LudusProfiles.waxes[p.wax % LudusProfiles.waxes.count]))
                        Text(LudusProfiles.emblems[p.emblem % LudusProfiles.emblems.count]).font(.system(size: d * 0.55))
                    } else {
                        Circle().fill(Tb.red)
                        Image(systemName: "person.fill.badge.plus").font(.system(size: d * 0.42, weight: .bold))
                            .foregroundStyle(Tb.parchment)
                    }
                    Circle().strokeBorder(Tb.gold, lineWidth: 2)
                }
                .frame(width: d, height: d)
                VStack(alignment: .leading, spacing: 0) {
                    Text(p?.name ?? "Add a player").font(luCinzel(wide ? 19 : 16)).foregroundStyle(Tb.parchment)
                        .lineLimit(1).minimumScaleFactor(0.7)
                    Text(p == nil ? "One save for each child" : "Switch player")
                        .font(luGaramond(wide ? 17 : 15, semibold: true)).foregroundStyle(Tb.gold)
                }
                Spacer(minLength: 6)
                Image(systemName: p == nil ? "plus" : "arrow.left.arrow.right")
                    .font(.system(size: wide ? 18 : 15, weight: .heavy)).foregroundStyle(Tb.gold)
            }
            .padding(.leading, 8).padding(.trailing, 18).padding(.vertical, 8)
            .frame(maxWidth: wide ? 360 : 320, minHeight: wide ? 64 : 56)
            .background(Capsule().fill(Tb.redDeep).overlay(Capsule().stroke(Tb.gold, lineWidth: 1.5)))
            .shadow(color: .black.opacity(0.3), radius: 4, y: 2)
        }
        .buttonStyle(PlaqueButtonStyle())
        .accessibilityLabel(p.map { "\($0.name). Switch player" } ?? "Add a player")
    }

    // MARK: The rank ladder

    /// One picture per rank, so a child who can't read the inscriptions still sees the climb.
    static let rankPictures = ["🌱", "🛡️", "⚔️", "🐎", "🦅", "🏛️", "👑"]

    /// The rank as a 7-year-old sees it: the gilt inscription (tap to hear it), a staircase of
    /// pictures with the child's seal on their step, and the way to the next step as coins to fill.
    /// Underneath, smaller, the numbers for older children. One design for every shape (sideways
    /// it sits in the scrolling left column).
    private func ladder() -> some View {
        let earned = LudusEconomy.aureiEarned
        let rank = LudusEconomy.rank
        return VStack(spacing: 12) {
            Button(action: announce) { rankArt(rank.index, width: 280) }.buttonStyle(PlaqueButtonStyle())
                .accessibilityLabel("Rank: \(rank.name). Hear it")
            stairs(rank: rank)
            nextBar(rank: rank, earned: earned)
            laurelTally()
        }
        .padding(16)
        .background(RoundedRectangle(cornerRadius: 18).fill(Color.black.opacity(0.18))
            .overlay(RoundedRectangle(cornerRadius: 18).stroke(Tb.gold.opacity(0.45), lineWidth: 1)))
    }

    /// The baked rank inscription (Rank<i>: laurels, name, pips), cropped to its lettering.
    private func rankArt(_ i: Int, width: CGFloat) -> some View {
        Image("Rank\(i)").resizable().frame(width: width, height: width * 228 / 660)
            .frame(width: width, height: width * 0.2).clipped()
    }

    /// Seven steps rising left to right, each with its rank's picture; the child's seal stands on
    /// theirs. Tap a step to hear its name and price.
    private func stairs(rank: LudusEconomy.Rank) -> some View {
        let steps = LudusEconomy.rankSteps
        return HStack(alignment: .bottom, spacing: 4) {
            ForEach(Array(steps.enumerated()), id: \.offset) { i, step in
                let here = i == rank.index, reached = i <= rank.index
                Button {
                    Haptics.light()
                    ShellVoice.say(here ? "You are a \(step.0)!"
                                   : reached ? "\(step.0). You've been one!"
                                   : "\(step.0). \(LudusEconomy.gold(step.1)) from laurels.")
                } label: {
                    VStack(spacing: 3) {
                        if here, let p = profiles.current {
                            PlayerSeal(profile: p, size: 30)
                        } else if here {
                            Image(systemName: "arrowtriangle.down.fill").font(.system(size: 14, weight: .black))
                                .foregroundStyle(Tb.gold)
                        }
                        Text(Self.rankPictures[i]).font(.system(size: here ? 34 : 24))
                            .saturation(reached ? 1 : 0)
                            .opacity(reached ? 1 : 0.6)
                        RoundedRectangle(cornerRadius: 5)
                            .fill(reached ? AnyShapeStyle(LinearGradient(colors: [Color(hex: 0xf3cb5c), Color(hex: 0xc78c24)],
                                                                         startPoint: .top, endPoint: .bottom))
                                          : AnyShapeStyle(Tb.redDeep))
                            .overlay(RoundedRectangle(cornerRadius: 5).stroke(Tb.gold.opacity(reached ? 0.9 : 0.5), lineWidth: 1.2))
                            .frame(height: 10 + CGFloat(i) * 7)
                    }
                    .frame(maxWidth: .infinity)
                    .contentShape(Rectangle())
                }
                .buttonStyle(PlaqueButtonStyle())
                .accessibilityLabel(here ? "\(step.0): you are here" : step.0)
            }
        }
        .frame(maxWidth: 400)
    }

    /// The climb to the next rank: this rank's picture → coins to fill → the next one's. Coins as
    /// slots when there are few enough to count; a bar beyond that. The words come smaller, after.
    @ViewBuilder private func nextBar(rank: LudusEconomy.Rank, earned: Int) -> some View {
        if let next = rank.next {
            let prev = LudusEconomy.rankSteps[rank.index].1
            let span = max(1, next - prev), have = max(0, min(span, earned - prev))
            let to = LudusEconomy.rankSteps[rank.index + 1].0
            VStack(spacing: 6) {
                HStack(spacing: 8) {
                    Text(Self.rankPictures[rank.index]).font(.system(size: 30))
                    if span <= 10 {
                        HStack(spacing: 3) {
                            ForEach(0..<span, id: \.self) { k in
                                if k < have {
                                    Image("CoinGold").resizable().frame(width: 24, height: 24)
                                } else {
                                    Circle().strokeBorder(Tb.gold.opacity(0.55), style: StrokeStyle(lineWidth: 1.6, dash: [3, 2]))
                                        .frame(width: 24, height: 24)
                                }
                            }
                        }
                        .frame(maxWidth: .infinity)
                    } else {
                        GeometryReader { g in
                            ZStack(alignment: .leading) {
                                Capsule().fill(Tb.redDeep).overlay(Capsule().stroke(Tb.gold.opacity(0.6), lineWidth: 1))
                                Capsule().fill(LinearGradient(colors: [Color(hex: 0xf3cb5c), Color(hex: 0xc78c24)], startPoint: .top, endPoint: .bottom))
                                    .frame(width: max(18, g.size.width * CGFloat(have) / CGFloat(span)))
                                Image("CoinGold").resizable().frame(width: 22, height: 22).padding(.leading, -2)
                            }
                        }
                        .frame(height: 18)
                    }
                    Image(systemName: "arrow.right").font(.system(size: 15, weight: .heavy)).foregroundStyle(Tb.gold)
                    Text(Self.rankPictures[rank.index + 1]).font(.system(size: 30)).saturation(0.3).opacity(0.8)
                }
                .accessibilityElement(children: .ignore)
                .accessibilityLabel("\(have) of \(span) gold coins to become \(to)")
                Text("\(next - earned) more aure\(next - earned == 1 ? "us" : "i") to become \(to)")
                    .font(luGaramond(14, semibold: true)).foregroundStyle(Tb.parchment.opacity(0.7))
                    .multilineTextAlignment(.center)
            }
            .padding(.horizontal, 4)
        } else {
            Text("The highest rank in Rome. Ave, Caesar!").font(luGaramond(17, semibold: true)).foregroundStyle(Tb.parchment)
                .multilineTextAlignment(.center)
        }
    }

    /// Laurels held and still to win, across the arcade — and what each is worth.
    private func laurelTally() -> some View {
        let (held, total) = Self.laurels
        let left = total - held
        return VStack(spacing: 3) {
            HStack(spacing: 6) {
                LaurelPair(size: 18).foregroundStyle(Tb.gold)
                Text(left == 0 ? "Every laurel won!" : "\(held) of \(total) laurels")
                    .font(luGaramond(19, semibold: true)).foregroundStyle(Tb.parchment)
            }
            Text("Laurels earn gold aurei: 1 for bronze, 2 more for silver, 3 more for gold — 6 a game")
                .font(luGaramond(13)).foregroundStyle(Tb.parchment.opacity(0.65))
                .multilineTextAlignment(.center)
        }
        .padding(.top, 2)
    }

    // MARK: The laurel wall

    /// The eight worlds' plaques under a heading that keys the pips.
    private func wall(columns: Int, wide: Bool, emblem: CGFloat) -> some View {
        let grid = Array(repeating: GridItem(.flexible(), spacing: 12, alignment: .top), count: columns)
        return VStack(spacing: 12) {
            HStack(alignment: .firstTextBaseline, spacing: 10) {
                Text("THE LAUREL WALL").font(luCinzel(wide ? 21 : 18)).tracking(1.5).foregroundStyle(Tb.parchment)
                    .lineLimit(1).minimumScaleFactor(0.8)
                Spacer(minLength: 4)
                ForEach([Medal.bronze, .silver, .gold], id: \.self) { m in
                    HStack(spacing: 4) {
                        Circle().fill(Tb.metal(m)).overlay(Circle().stroke(Tb.parchment.opacity(0.6), lineWidth: 1))
                            .frame(width: 11, height: 11)
                        Text(["", "bronze", "silver", "gold"][m.rawValue]).font(luGaramond(15, semibold: true))
                            .foregroundStyle(Tb.parchment.opacity(0.85))
                    }
                }
            }
            .padding(.horizontal, 4)
            LazyVGrid(columns: grid, spacing: 12) {
                ForEach(ludusWorlds) { w in WorldPlaque(world: w, emblem: emblem) }
            }
        }
    }
}

/// One world on the laurel wall: seal, place, laurels left; its games as wax emblems.
private struct WorldPlaque: View {
    let world: LudusWorld
    let emblem: CGFloat

    var body: some View {
        let place = worldPlaces[world.subject] ?? .init(name: world.name, key: "Temple", wax: 0x8a5a34)
        let games = world.games.filter(\.playable)
        let held = games.reduce(0) { $0 + $1.medal.rawValue }
        let left = games.count * 3 - held
        let won = games.filter(\.won).count
        VStack(spacing: 10) {
            HStack(spacing: 10) {
                SealStack(key: place.key, progress: SealProgress(n: games.count, done: won))
                    .frame(width: 44, height: 44)
                VStack(alignment: .leading, spacing: 1) {
                    Text(place.name).font(luCinzel(17)).foregroundStyle(Tb.ink).lineLimit(1).minimumScaleFactor(0.75)
                    Text(world.subject.uppercased()).font(luCinzel(13, bold: true)).tracking(0.8)
                        .foregroundStyle(waxInk(place.wax, 25)).lineLimit(1).minimumScaleFactor(0.7)
                }
                Spacer(minLength: 2)
                if left == 0 {
                    Image(systemName: "crown.fill").font(.system(size: 18, weight: .bold)).foregroundStyle(Tb.metal(.gold))
                } else {
                    VStack(spacing: -1) {
                        Text("\(held)/\(games.count * 3)").font(luCinzel(18)).foregroundStyle(Tb.ink).monospacedDigit()
                        LaurelPair(size: 12).foregroundStyle(Tb.metal(.gold))
                    }
                    .fixedSize()
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel("\(held) of \(games.count * 3) laurels")
                }
            }
            HStack(spacing: 6) {
                ForEach(games) { g in Emblem(spec: g, wax: place.wax, size: emblem) }
            }
        }
        .padding(12)
        .background(
            RoundedRectangle(cornerRadius: 16)
                .fill(LinearGradient(colors: [Tb.parchment, Tb.parchment2], startPoint: .top, endPoint: .bottom))
                .overlay(RoundedRectangle(cornerRadius: 16).stroke(Tb.gold, lineWidth: 1.5))
                .overlay(RoundedRectangle(cornerRadius: 13).stroke(Tb.gold.opacity(0.4), lineWidth: 0.75).padding(3))
                .shadow(color: .black.opacity(0.35), radius: 8, y: 4)
        )
    }
}

/// A game's wax emblem, ringed in the metal of its best laurel; three pips under it, one per
/// laurel (bronze, silver, gold) — hollow until won.
private struct Emblem: View {
    let spec: GameSpec
    let wax: UInt
    let size: CGFloat

    var body: some View {
        let medal = spec.medal
        VStack(spacing: 5) {
            ZStack {
                Circle().fill(RadialGradient(colors: [luShade(wax, 40), Color(hex: wax), luShade(wax, -45)],
                                             center: UnitPoint(x: 0.35, y: 0.3), startRadius: 1, endRadius: size * 0.6))
                    .padding(medal == .none ? 2 : 4)
                Circle().strokeBorder(medal == .none ? Tb.ink.opacity(0.22) : Tb.metal(medal),
                                      lineWidth: medal == .none ? 1.5 : 4)
                GameEmblem(icon: spec.icon, size: size * 0.46)
            }
            .frame(width: size, height: size)
            .saturation(medal == .none ? 0.55 : 1)
            HStack(spacing: 3) {
                ForEach([Medal.bronze, .silver, .gold], id: \.self) { m in
                    Circle().fill(medal >= m ? Tb.metal(m) : .clear)
                        .overlay(Circle().stroke(medal >= m ? .clear : Tb.ink.opacity(0.3), lineWidth: 1.2))
                        .frame(width: size * 0.17, height: size * 0.17)
                }
            }
        }
        .frame(maxWidth: .infinity)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(medal == .none ? "\(spec.title): no laurel yet" : "\(spec.title): \(medal.name)")
    }
}

/// The two laurel branches as one glyph.
private struct LaurelPair: View {
    let size: CGFloat
    var body: some View {
        HStack(spacing: -size * 0.2) {
            Image(systemName: "laurel.leading"); Image(systemName: "laurel.trailing")
        }
        .font(.system(size: size, weight: .bold))
    }
}

#if DEBUG
/// LUDUS_DEMO_LAURELS=1 fakes a spread of levels across every game (once per launch), so the
/// records wall and the world pages can be checked with progress on them (=0 wipes every level).
func ludusSeedDemoLaurels() {
    guard let v = ProcessInfo.processInfo.environment["LUDUS_DEMO_LAURELS"], !DemoLaurels.done else { return }
    DemoLaurels.done = true
    let spread = v == "0" ? [0] : [0, 1, 3, 0, 5, 8, 2, 4, 9, 0, 6]
    var k = 0
    for w in ludusWorlds {
        for g in w.games { if let id = g.game {
            LudusStore.defaults.set(spread[(k * 7) % spread.count], forKey: LudusProgress.levelKey(id.rawValue)); k += 1
        } }
    }
}
private enum DemoLaurels { nonisolated(unsafe) static var done = false }
#endif
