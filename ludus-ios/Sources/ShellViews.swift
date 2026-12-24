import SwiftUI

// MARK: - The shell's faces: HUD pieces, the laurel path, intro, 3-2-1, the laurel moment,
// pause and game-over — shared by all 40 games (wired up in GameKit's `ArcadeShell`).
//
// Built for a 7-year-old who can barely read and still fine for a 12-year-old:
//   • ONE picture of progress, the LAUREL PATH: steps 1…8 with bronze / silver / gold wreaths at the
//     game's goal levels, in metal colours, Arabic numbers. "Win" means one thing everywhere —
//     the bronze laurel.
//   • Every card SPEAKS (ShellVoice) what it says, and every button is a big picture first.
//   • Money is a purse the coins fly into as they're earned, not a score that's spent nowhere.

// MARK: Voice

/// The shell's spoken voice (the same on-device voice the games use, `LibraryVoice`). Silent under
/// the Tabularium's sound switch and `LUDUS_MUTE`, where `then` still runs after a reading pause.
///
/// Follow-up lines: `sayAfterCurrent(_:)` queues a line to be said once the shell's current line is
/// done — but only while it is still relevant. Every new shell line (`say`, `sayLines`), `stop()`,
/// and the game-over card going away (`cancelAfterCurrent()`) drops whatever is queued, so a
/// follow-up can never land on the world page or between the how-to lines of the next run.
@MainActor
enum ShellVoice {
    /// Bumps on every new shell line / stop: a line's completion only moves the queue on if its
    /// token is still current.
    private static var token = 0
    /// A shell line is being said (or, after `expectLine`, about to be).
    private static var busy = false
    private static var queue: [String] = []

    static func say(_ text: String, then done: (() -> Void)? = nil) {
        token += 1
        queue.removeAll()
        speak(text, token: token, then: done)
    }

    private static func speak(_ text: String, token t: Int, then done: (() -> Void)? = nil) {
        #if DEBUG
        // LUDUS_VOICE_LOG=1: every shell line on the console (checks the order with sound off).
        if ProcessInfo.processInfo.environment["LUDUS_VOICE_LOG"] != nil { NSLog("[ShellVoice] %@", text) }
        #endif
        busy = true
        LibraryVoice.say(clean(text), rate: 0.46) {
            done?()
            guard t == token else { return }
            busy = false
            flush()
        }
    }

    private static func flush() {
        guard !busy, !queue.isEmpty else { return }
        speak(queue.removeFirst(), token: token)
    }

    /// Says `text` once the shell's current line (e.g. the game-over summary) is done, if nothing
    /// has replaced it by then; at once if the shell is quiet. Dropped by any new shell line,
    /// `stop()` or `cancelAfterCurrent()`. Safe to call from a child view's `onAppear` in the same
    /// update that shows the card: it waits one turn of the run loop so the card can claim its line
    /// first (`expectLine`).
    static func sayAfterCurrent(_ text: String) {
        let t = token
        DispatchQueue.main.async {
            // A new line/stop since the call: the moment has passed. (`expectLine` in that same
            // update bumps the token too, but it is the line this follow-up is meant to follow.)
            guard t == token || busy else { return }
            queue.append(text)
            flush()
        }
    }

    /// Drops every queued follow-up (the card they belonged to has gone). Doesn't cut the line
    /// being said.
    static func cancelAfterCurrent() {
        token += 1
        queue.removeAll()
        busy = false
    }

    /// A card that will speak a beat after it appears claims the voice now, so follow-ups queued
    /// meanwhile wait for its line. Returns the ticket to say it with (`sayExpected`).
    static func expectLine() -> Int {
        token += 1
        queue.removeAll()
        busy = true
        return token
    }

    /// Says the line claimed with `expectLine` — unless anything has spoken or stopped since (then
    /// the moment has passed and it stays silent). Keeps the follow-ups queued behind it.
    static func sayExpected(_ text: String, ticket: Int) {
        guard ticket == token else { return }
        speak(text, token: ticket)
    }

    /// Says `lines` one after another, calling `onLine(i)` as each starts (so a card can light the
    /// step being read) and `onLine(-1)` when done. A later `say`/`stop` cancels the rest.
    static func sayLines(_ lines: [String], onLine: @escaping (Int) -> Void) {
        token += 1
        queue.removeAll()
        busy = true
        let t = token
        func next(_ i: Int) {
            guard t == token else { return }
            guard i < lines.count else { busy = false; onLine(-1); flush(); return }
            onLine(i)
            LibraryVoice.say(clean(lines[i]), rate: 0.46) {
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.15) { next(i + 1) }
            }
        }
        next(0)
    }

    static func stop() {
        token += 1
        queue.removeAll()
        busy = false
        LibraryVoice.stop()
    }

    /// Emoji are pictures for the eye; the voice would read their names ("backhand index pointing
    /// right"), so they're dropped from anything spoken.
    static func clean(_ s: String) -> String {
        let kept = s.unicodeScalars.filter { u in
            !(u.properties.isEmojiPresentation || (u.properties.isEmoji && u.value > 0x238C)
              || u.value == 0xFE0F || u.value == 0x200D)
        }
        return String(String.UnicodeScalarView(kept)).split(separator: " ").joined(separator: " ")
    }
}

// MARK: Toast (shown on the world page after leaving a game from its pause card)

@MainActor
final class ShellToast: ObservableObject {
    static let shared = ShellToast()
    @Published private(set) var coins: Int?
    private var seq = 0
    func show(coins n: Int) {
        seq += 1
        let s = seq
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.45) {
            guard s == self.seq else { return }
            withAnimation(.spring(response: 0.4, dampingFraction: 0.7)) { self.coins = n }
            Sfx.play(.coin)
            DispatchQueue.main.asyncAfter(deadline: .now() + 2.6) {
                guard s == self.seq else { return }
                withAnimation(.easeIn(duration: 0.3)) { self.coins = nil }
            }
        }
    }
}

struct ShellToastView: View {
    @ObservedObject private var toast = ShellToast.shared
    var body: some View {
        VStack {
            if let n = toast.coins {
                HStack(spacing: 8) {
                    Image("CoinSilver").resizable().frame(width: 28, height: 28)
                    Text("+\(n)").font(luFont(24)).monospacedDigit().foregroundStyle(Color(hex: Lu.ink))
                    Text("kept!").font(luFont(18, .heavy)).foregroundStyle(Color(hex: Lu.inkDim))
                }
                .padding(.horizontal, 18).padding(.vertical, 10)
                .background(Capsule().fill(Color(hex: Lu.ground).opacity(0.92))
                    .overlay(Capsule().stroke(Color(hex: Lu.goldLine), lineWidth: 1.5)))
                .shadow(color: .black.opacity(0.35), radius: 8, y: 4)
                .transition(.move(edge: .top).combined(with: .opacity))
                .accessibilityElement(children: .combine)
                .accessibilityLabel("Kept \(n) denarii")
            }
            Spacer()
        }
        .padding(.top, 54)
        .allowsHitTesting(false)
    }
}

// MARK: Metals and wreaths

extension Medal {
    /// The metal on a parchment ground (the in-game silver is too pale there).
    var parchmentHex: UInt {
        switch self {
        case .none: return 0x8a6a3a
        case .bronze: return 0xa8612a
        case .silver: return 0x7f8b97
        case .gold: return 0xc28a12
        }
    }
    /// Which laurel a goal level gives.
    static func at(level: Int, goal: GameGoal) -> Medal? {
        if level == goal.won { return .bronze }
        if level == goal.silver { return .silver }
        if level == goal.gold { return .gold }
        return nil
    }
    var word: String { ["", "bronze", "silver", "gold"][rawValue] }
}

/// A laurel wreath in a medal's metal: full and glowing when earned; the same metal, faint, when
/// still to win (never the house purple, which vanished into every dark scene).
struct LaurelMedal: View {
    let medal: Medal
    var earned: Bool
    var size: CGFloat = 26
    var parchment = false
    var body: some View {
        let hex = parchment ? medal.parchmentHex : medal.hex
        HStack(spacing: -size * 0.18) {
            Image(systemName: "laurel.leading")
            Image(systemName: "laurel.trailing")
        }
        .font(.system(size: size, weight: .bold))
        .foregroundStyle(Color(hex: hex).opacity(earned ? 1 : (parchment ? 0.38 : 0.42)))
        .shadow(color: earned && !parchment ? Color(hex: hex).opacity(0.55) : .clear, radius: size * 0.22)
    }
}

/// A laurel's step on the path: the level's numbered stone ringed by a wreath in its metal —
/// bright once won, a softer shade of the same metal before.
private struct WreathStep: View {
    let medal: Medal
    let level: Int
    let earned: Bool
    let size: CGFloat
    var parchment = false
    var showNumber = true
    var body: some View {
        let hex = parchment ? medal.parchmentHex : medal.hex
        ZStack {
            HStack(spacing: -size * 0.16) {
                Image(systemName: "laurel.leading")
                Image(systemName: "laurel.trailing")
            }
            .font(.system(size: size * 0.66, weight: .bold))
            .foregroundStyle(Color(hex: hex).opacity(earned ? 1 : 0.6))
            .shadow(color: earned && !parchment ? Color(hex: hex).opacity(0.6) : .clear, radius: size * 0.15)
            if showNumber {
                let d = size * 0.5
                ZStack {
                    Circle().fill(earned ? Color(hex: hex) : (parchment ? Color(hex: 0xf8edd3) : Color(hex: 0x241a2e)))
                    Circle().stroke(Color(hex: hex), lineWidth: max(1, size * 0.04))
                    Text("\(level)").font(luFont(d * 0.6, .black)).monospacedDigit()
                        .foregroundStyle(earned ? Color(hex: Lu.inkDark) : (parchment ? Prov.ink : Color(hex: Lu.ink)))
                }
                .frame(width: d, height: d)
                .offset(y: -size * 0.03)
            }
        }
        .frame(width: size, height: size)
    }
}

// MARK: The laurel path

/// THE picture of progress: steps 1…(gold level) left to right, with the game's three laurels as
/// wreaths on their levels. Steps already climbed (ever) are lit; `level` carries a marker (the run's
/// level in the HUD, how far a run got on the game-over card). `progress` (HUD) fills the way to the
/// next step.
struct LaurelPath: View {
    enum Style { case hud, card, parchment }
    let goal: GameGoal
    var level: Int
    var best: Int = 0
    var progress: Double = 0
    var style: Style = .card
    var pulse: Int = 0
    var showMarker = true

    @State private var bounce = false

    private var n: Int { max(goal.gold, 2) }
    private var height: CGFloat { style == .hud ? 46 : style == .card ? 60 : 34 }
    private var wreath: CGFloat { style == .hud ? 30 : style == .card ? 44 : 30 }
    private var dot: CGFloat { style == .hud ? 8 : style == .card ? 22 : 15 }
    private var marker: CGFloat { style == .hud ? 28 : style == .card ? 36 : 22 }
    private var parchment: Bool { style == .parchment }
    private var lit: Color { parchment ? Color(hex: 0xb8862a) : Color(hex: Lu.gold) }
    private var track: Color { parchment ? Prov.ink.opacity(0.18) : Color.white.opacity(0.22) }

    /// The path's width, read from layout. (Not a GeometryReader closure: SwiftUI didn't re-run that
    /// closure when only `level` changed, so the HUD's marker stayed on its first level until the
    /// row's width happened to change.)
    @State private var w: CGFloat = 0

    var body: some View {
        ZStack(alignment: .topLeading) {
          if w > 0 {
            let pad = wreath / 2
            let step = (w - 2 * pad) / CGFloat(n - 1)
            let x: (Int) -> CGFloat = { i in pad + CGFloat(min(max(i, 1), n) - 1) * step }
            let midY = height / 2
            let climbed = min(best, n)
            let here = min(max(level, 1), n)
            ZStack(alignment: .topLeading) {
                Capsule().fill(track)
                    .frame(width: x(n) - x(1), height: style == .hud ? 3 : 4)
                    .position(x: (x(1) + x(n)) / 2, y: midY)
                if climbed > 1 {
                    Capsule().fill(lit.opacity(0.55))
                        .frame(width: x(climbed) - x(1), height: style == .hud ? 3 : 4)
                        .position(x: (x(1) + x(climbed)) / 2, y: midY)
                }
                if showMarker && level >= 1 {
                    // The way to the next step, filling as the run climbs.
                    let to = here < n ? x(here) + step * CGFloat(min(1, max(0, progress))) : x(n)
                    Capsule().fill(lit)
                        .frame(width: max(0, to - x(1)), height: style == .hud ? 4 : 5)
                        .position(x: (x(1) + to) / 2, y: midY)
                        .animation(.easeOut(duration: 0.25), value: progress)
                }
                ForEach(1...n, id: \.self) { i in
                    stepView(i, reached: i <= max(climbed, showMarker ? here : 0))
                        .position(x: x(i), y: midY)
                }
                if showMarker && level >= 1 {
                    markerView
                        .position(x: x(here), y: midY)
                        .animation(.spring(response: 0.45, dampingFraction: 0.7), value: here)
                }
            }
          }
        }
        .frame(maxWidth: .infinity, alignment: .topLeading)
        .background(GeometryReader { g in Color.clear.preference(key: LaurelPathWidthKey.self, value: g.size.width) })
        .onPreferenceChange(LaurelPathWidthKey.self) { w = $0 }
        .frame(height: height)
        .onChange(of: pulse) { _ in
            withAnimation(.spring(response: 0.25, dampingFraction: 0.4)) { bounce = true }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.35) {
                withAnimation(.spring(response: 0.4, dampingFraction: 0.6)) { bounce = false }
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(accessibilityText)
    }

    private var accessibilityText: String {
        let next = goal.levels.first { $0 > max(best, level) }
        var s = "Level \(level)"
        if let next, let m = Medal.at(level: next, goal: goal) { s += ". Level \(next) wins the \(m.word) laurel" }
        return s
    }

    @ViewBuilder private func stepView(_ i: Int, reached: Bool) -> some View {
        if let m = Medal.at(level: i, goal: goal) {
            WreathStep(medal: m, level: i, earned: best >= i, size: wreath, parchment: parchment,
                       showNumber: style != .hud || !(showMarker && i == min(max(level, 1), n)))
        } else if style == .hud {
            Circle().fill(reached ? lit : track).frame(width: dot, height: dot)
        } else {
            ZStack {
                Circle().fill(reached ? lit.opacity(parchment ? 0.9 : 1) : (parchment ? Color.white.opacity(0.5) : Color.black.opacity(0.35)))
                Circle().stroke(parchment ? Prov.ink.opacity(0.25) : Color.white.opacity(0.3), lineWidth: 1)
                Text("\(i)").font(luFont(dot * 0.55, .black)).monospacedDigit()
                    .foregroundStyle(reached ? Color(hex: Lu.inkDark) : (parchment ? Prov.ink.opacity(0.55) : Color(hex: Lu.ink).opacity(0.7)))
            }
            .frame(width: dot, height: dot)
        }
    }

    private var markerView: some View {
        // Standing on a laurel's step: the marker wears that wreath behind it.
        let onLaurel = Medal.at(level: level, goal: goal)
        return ZStack {
            if let m = onLaurel {
                LaurelMedal(medal: m, earned: true, size: marker * 0.78)
                    .scaleEffect(1.15)
            }
            Circle().fill(LinearGradient(colors: [Color(hex: 0xfff1b8), Color(hex: Lu.gold), Color(hex: 0xd08a1e)],
                                         startPoint: .top, endPoint: .bottom))
                .frame(width: onLaurel == nil ? marker : marker * 0.78, height: onLaurel == nil ? marker : marker * 0.78)
            Circle().stroke(Color.white.opacity(0.85), lineWidth: 2)
                .frame(width: onLaurel == nil ? marker : marker * 0.78, height: onLaurel == nil ? marker : marker * 0.78)
            Text("\(level)").font(luFont(marker * (onLaurel == nil ? 0.5 : 0.42), .black)).monospacedDigit()
                .foregroundStyle(Color(hex: Lu.inkDark))
                .minimumScaleFactor(0.5)
        }
        .frame(width: marker, height: marker)
        .shadow(color: Color(hex: Lu.gold).opacity(bounce ? 0.95 : 0.45), radius: bounce ? 12 : 5)
        .scaleEffect(bounce ? 1.35 : 1)
    }
}

private struct LaurelPathWidthKey: PreferenceKey {
    static var defaultValue: CGFloat = 0
    static func reduce(value: inout CGFloat, nextValue: () -> CGFloat) { value = max(value, nextValue()) }
}

// MARK: HUD pieces

enum ArcadeShellSpace { static let name = "arcadeShell" }

struct PurseFrameKey: PreferenceKey {
    static var defaultValue: CGRect = .zero
    static func reduce(value: inout CGRect, nextValue: () -> CGRect) {
        let n = nextValue(); if n != .zero { value = n }
    }
}

/// The HUD's right-hand pill: the hearts (or, on level 1, "Practice" — a miss there is free) over
/// the run's coin purse. One pill, so the laurel path gets the room it needs on a phone.
struct StatusPill: View {
    let hearts: Int
    let maxHearts: Int
    let showHearts: Bool
    let practice: Bool
    let den: Int
    let pulse: Int
    /// The run's streak: from ×3 a flame sits beside the coins.
    var streak: Int = 0
    var body: some View {
        VStack(spacing: 2) {
            if showHearts {
                if practice {
                    HStack(spacing: 3) {
                        Image(systemName: "leaf.fill").font(.system(size: 11, weight: .bold)).foregroundStyle(Color(hex: Lu.mint))
                        Text("PRACTICE").font(luFont(11, .heavy)).tracking(0.3).foregroundStyle(Color(hex: Lu.ink))
                            .lineLimit(1).minimumScaleFactor(0.9)
                    }
                    .frame(height: 17)
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel("Practice: mistakes are free on level 1")
                } else {
                    HStack(spacing: 2) {
                        ForEach(0..<maxHearts, id: \.self) { i in
                            Image(systemName: i < hearts ? "heart.fill" : "heart")
                                .font(.system(size: 14, weight: .bold))
                                .foregroundStyle(i < hearts ? Color(hex: Lu.coral) : Color.white.opacity(0.45))
                                .scaleEffect(i < hearts ? 1 : 0.85)
                        }
                    }
                    .frame(height: 17)
                    .animation(.spring(response: 0.3, dampingFraction: 0.5), value: hearts)
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel("\(hearts) hearts")
                }
            }
            HStack(spacing: 3) {
                CoinPurse(den: den, pulse: pulse, compact: showHearts)
                if streak >= 3 {
                    StreakFlame(streak: streak)
                        .transition(.scale(scale: 0.3, anchor: .leading).combined(with: .opacity))
                }
            }
        }
        .padding(.horizontal, 8)
        .frame(minWidth: 64, minHeight: 46)
        .background(luGlass(14))
    }
}

/// The run's denarii: a coin purse the earnings fly into.
struct CoinPurse: View {
    let den: Int
    var pulse: Int = 0
    /// Smaller, for under the hearts.
    var compact = false
    @State private var pop = false
    var body: some View {
        HStack(spacing: compact ? 3 : 5) {
            Image("CoinSilver").resizable().frame(width: compact ? 18 : 24, height: compact ? 18 : 24)
                .scaleEffect(pop ? 1.45 : 1)
                .background(GeometryReader { p in
                    Color.clear.preference(key: PurseFrameKey.self, value: p.frame(in: .named(ArcadeShellSpace.name)))
                })
            Text("\(den)").font(luFont(compact ? 16 : 19)).monospacedDigit().foregroundStyle(Color(hex: Lu.ink))
                .lineLimit(1).minimumScaleFactor(0.6)
                .frame(minWidth: 18)
        }
        .onChange(of: pulse) { _ in
            withAnimation(.spring(response: 0.2, dampingFraction: 0.4)) { pop = true }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.18) {
                withAnimation(.spring(response: 0.3, dampingFraction: 0.6)) { pop = false }
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(den) denarii this game")
    }
}

struct FlyingCoin: Identifiable {
    let id = UUID()
    let from: CGPoint
    let delay: Double
}

struct CoinSprite: View {
    static let flight = 0.55
    let coin: FlyingCoin
    let to: CGPoint
    @State private var t: CGFloat = 0
    var body: some View {
        let x = coin.from.x + (to.x - coin.from.x) * t
        // An arc: up and over into the purse.
        let y = coin.from.y + (to.y - coin.from.y) * t - sin(t * .pi) * 60
        Image("CoinSilver").resizable().frame(width: 26, height: 26)
            .scaleEffect(1.2 - 0.45 * t)
            .opacity(t < 0.98 ? 1 : 0)
            .shadow(color: .black.opacity(0.3), radius: 3, y: 2)
            .position(x: x, y: y)
            .onAppear {
                withAnimation(.easeIn(duration: Self.flight).delay(coin.delay)) { t = 1 }
            }
    }
}

/// "?" — replays how to play (pauses the run and reads it aloud).
struct HelpButton: View {
    let action: () -> Void
    var body: some View {
        Button(action: action) {
            Image(systemName: "questionmark")
                .font(.system(size: 19, weight: .heavy))
                .foregroundStyle(Color(hex: Lu.inkDim))
                .frame(width: 44, height: 44)
                .background(luGlass(12))
        }
        .buttonStyle(.plain)
        .accessibilityLabel("How to play")
    }
}

/// At level 1 a miss costs nothing: this sits where the hearts will.
struct PracticeBadge: View {
    var body: some View {
        VStack(spacing: 1) {
            Image(systemName: "leaf.fill").font(.system(size: 15, weight: .bold))
                .foregroundStyle(Color(hex: Lu.mint))
            Text("PRACTICE").font(luFont(11, .heavy)).tracking(0.6).foregroundStyle(Color(hex: Lu.ink))
        }
        .padding(.horizontal, 9)
        .frame(height: 46)
        .background(luGlass(14))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Practice: mistakes are free on level 1")
    }
}

// MARK: How to play (picture steps, the one being read lit up)

private struct HowToSteps: View {
    let steps: [HowTo]
    var lit: Int = -1
    var big = true
    var body: some View {
        VStack(alignment: .leading, spacing: big ? 10 : 8) {
            ForEach(Array(steps.enumerated()), id: \.offset) { i, h in
                HStack(spacing: 14) {
                    Text(h.icon).font(.system(size: big ? 32 : 26))
                        .frame(width: big ? 54 : 44, height: big ? 54 : 44)
                        .background(Circle().fill(Color.white.opacity(i == lit ? 0.22 : 0.1)))
                    Text(h.text).font(luFont(big ? 19 : 17, .bold)).foregroundStyle(Color(hex: Lu.ink))
                        .fixedSize(horizontal: false, vertical: true)
                    Spacer(minLength: 0)
                }
                .padding(.horizontal, 10).padding(.vertical, 6)
                .background(RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .fill(Color(hex: Lu.gold).opacity(i == lit ? 0.18 : 0))
                    .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous)
                        .stroke(Color(hex: Lu.gold).opacity(i == lit ? 0.9 : 0), lineWidth: 2)))
                .scaleEffect(i == lit ? 1.03 : 1)
                .animation(.spring(response: 0.3, dampingFraction: 0.7), value: lit)
            }
        }
    }
}

/// The 🔊 that reads a card again.
private struct SayAgainButton: View {
    let action: () -> Void
    var body: some View {
        Button(action: action) {
            Image(systemName: "speaker.wave.2.fill")
                .font(.system(size: 18, weight: .bold))
                .foregroundStyle(Color(hex: Lu.inkDark))
                .frame(width: 44, height: 44)
                .background(Circle().fill(Color(hex: Lu.gold)))
                .overlay(Circle().stroke(Color(hex: Lu.goldLine), lineWidth: 2))
        }
        .buttonStyle(.plain)
        .accessibilityLabel("Say it again")
    }
}

/// What to aim for next, in words (the path shows it in pictures).
private func nextGoalLine(best: Int, goal: GameGoal) -> String {
    switch LudusProgress.medal(level: best, goal: goal) {
    case .none: return "Reach \(goal.won) to win!"
    case .bronze: return "Reach \(goal.silver) for silver!"
    case .silver: return "Reach \(goal.gold) for gold!"
    case .gold: return "Every laurel won!"
    }
}

private func spokenGoal(best: Int, goal: GameGoal) -> String {
    switch LudusProgress.medal(level: best, goal: goal) {
    case .none: return "Reach level \(goal.won) to win!"
    case .bronze: return "Reach level \(goal.silver) for the silver laurel!"
    case .silver: return "Reach level \(goal.gold) for the gold laurel!"
    case .gold: return "You have every laurel. Play for fun!"
    }
}

// MARK: Intro

/// Before a run. FULL (first two plays): the how-to as big picture steps, read aloud one by one,
/// the laurel path with what wins, where to start, PLAY. QUICK (later, once a laurel has opened a
/// later start): just "where do you start?" as big stones — tap one and the 3-2-1 begins.
struct ArcadeIntroView: View {
    let spec: GameSpec
    @ObservedObject var model: ArcadeModel
    let full: Bool
    var landscape = false
    let onClose: () -> Void
    let onHelp: () -> Void
    let onStart: (Int) -> Void

    @State private var lit = -1
    @State private var shown = false

    private var best: Int { LudusProgress.maxLevel(model.key) }

    var body: some View {
        ZStack {
            Color.black.opacity(0.35).ignoresSafeArea()
            if full { fullCard } else { quickCard }
        }
        .onAppear {
            withAnimation(.spring(response: 0.5, dampingFraction: 0.8)) { shown = true }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.45) { speak() }
        }
        .onChange(of: full) { _ in speak() }
        .onDisappear { lit = -1 }
    }

    private func speak() {
        if full {
            let lines = ["\(spec.title)!"] + spec.howTo.map(\.text) + [spokenGoal(best: best, goal: model.goal)]
            ShellVoice.sayLines(lines) { i in lit = (i >= 1 && i <= spec.howTo.count) ? i - 1 : -1 }
        } else {
            ShellVoice.say("\(spec.title)! Where do you want to start?")
        }
    }

    private var topBar: some View {
        HStack {
            LudusCloseButton(action: onClose)
            Spacer()
            SayAgainButton { speak() }
        }
    }

    private func title(icon: CGFloat, size: CGFloat) -> some View {
        VStack(spacing: 8) {
            GameEmblem(icon: spec.icon, size: icon)
                .scaleEffect(shown ? 1 : 0.4)
            Text(spec.title).font(luSerif(size, .black)).foregroundStyle(Color(hex: Lu.ink))
                .multilineTextAlignment(.center).minimumScaleFactor(0.6).lineLimit(2)
                .shadow(color: .black.opacity(0.4), radius: 0, y: 2)
        }
    }

    private var goalPanel: some View {
        VStack(spacing: 6) {
            LaurelPath(goal: model.goal, level: 0, best: best, style: .card, showMarker: false)
                .padding(.horizontal, 6)
            Text(nextGoalLine(best: best, goal: model.goal))
                .font(luFont(17, .heavy)).foregroundStyle(Color(hex: Lu.gold))
        }
        .padding(.vertical, 12).padding(.horizontal, 12)
        .background(luGlass(18))
    }

    private var fullCard: some View {
        Group {
            if landscape {
                VStack(spacing: 0) {
                    topBar
                    HStack(alignment: .center, spacing: 36) {
                        VStack(spacing: 18) {
                            title(icon: 96, size: 42)
                            goalPanel
                        }
                        .frame(maxWidth: .infinity)
                        VStack(spacing: 16) {
                            HowToSteps(steps: spec.howTo, lit: lit).padding(14).background(luGlass(18))
                            startRow
                            playButton
                        }
                        .frame(maxWidth: .infinity)
                    }
                    .frame(maxWidth: 1000).frame(maxHeight: .infinity)
                }
                .padding(.horizontal, 28).padding(.top, 8).padding(.bottom, 16)
            } else {
                VStack(spacing: 14) {
                    topBar
                    Spacer(minLength: 0)
                    title(icon: 64, size: 32)
                    HowToSteps(steps: spec.howTo, lit: lit).padding(12).background(luGlass(18))
                    goalPanel
                    startRow
                    Spacer(minLength: 0)
                    playButton.padding(.bottom, 8)
                }
                .padding(.horizontal, 18).padding(.top, 4)
            }
        }
    }

    @ViewBuilder private var startRow: some View {
        let choices = model.startChoices
        if choices.count > 1 {
            HStack(spacing: 10) {
                Text("Start at").font(luFont(15, .heavy)).foregroundStyle(Color(hex: Lu.inkDim))
                ForEach(choices, id: \.self) { lv in
                    StartStone(level: lv, goal: model.goal, size: 50, selected: model.startLevel == lv) {
                        Sfx.play(.tick); model.startLevel = lv
                    }
                }
            }
        }
    }

    private var playButton: some View {
        PlayDisc(size: 76) { onStart(model.startLevel) }
            .accessibilityIdentifier("intro.play")
    }

    private var quickCard: some View {
        VStack(spacing: 0) {
            HStack {
                LudusCloseButton(action: onClose)
                Spacer()
                HelpButton(action: onHelp)
            }
            .padding(.horizontal, 18).padding(.top, 4)
            Spacer(minLength: 0)
            VStack(spacing: 18) {
                title(icon: 64, size: 30)
                Text("Where do you start?").font(luFont(18, .heavy)).foregroundStyle(Color(hex: Lu.inkDim))
                HStack(spacing: 14) {
                    ForEach(model.startChoices, id: \.self) { lv in
                        VStack(spacing: 6) {
                            StartStone(level: lv, goal: model.goal, size: 74, selected: false) {
                                model.startLevel = lv; onStart(lv)
                            }
                            Text(lv == 1 ? "From the start" : "Skip ahead").font(luFont(13, .heavy))
                                .foregroundStyle(Color(hex: Lu.inkDim)).fixedSize()
                        }
                    }
                }
            }
            .padding(.vertical, 22).padding(.horizontal, 20)
            .background(luGlass(24))
            .padding(.horizontal, 18)
            .scaleEffect(shown ? 1 : 0.92).opacity(shown ? 1 : 0)
            Spacer(minLength: 0)
        }
    }
}

/// A level you can start a run at: a plain stone for 1, its laurel's wreath for later starts.
private struct StartStone: View {
    let level: Int
    let goal: GameGoal
    let size: CGFloat
    let selected: Bool
    let action: () -> Void
    var body: some View {
        Button(action: action) {
            ZStack {
                Circle().fill(selected ? Color(hex: Lu.gold) : Color.black.opacity(0.4))
                Circle().stroke(Color.white.opacity(selected ? 0.9 : 0.3), lineWidth: selected ? 3 : 1.5)
                if let m = Medal.at(level: level, goal: goal) {
                    LaurelMedal(medal: m, earned: true, size: size * 0.52)
                    Circle().fill(Color(hex: m.hex)).frame(width: size * 0.4, height: size * 0.4)
                        .offset(y: -size * 0.02)
                    Text("\(level)").font(luFont(size * 0.26, .black)).monospacedDigit()
                        .foregroundStyle(Color(hex: Lu.inkDark)).offset(y: -size * 0.02)
                } else {
                    Text("\(level)").font(luFont(size * 0.36, .black)).monospacedDigit()
                        .foregroundStyle(Color(hex: selected ? Lu.inkDark : Lu.ink))
                }
            }
            .frame(width: size, height: size)
        }
        .buttonStyle(PressDip())
        .accessibilityLabel("Start at level \(level)")
        .accessibilityIdentifier("start.\(level)")
    }
}

/// The big round ▶.
private struct PlayDisc: View {
    var size: CGFloat = 76
    var label: String = "Play"
    let action: () -> Void
    var body: some View {
        Button(action: action) {
            VStack(spacing: 4) {
                Image(systemName: "play.fill").font(.system(size: size * 0.4, weight: .black))
                    .foregroundStyle(Color(hex: 0x3a2708))
                    .offset(x: size * 0.04)
                    .frame(width: size, height: size)
                    .background(Circle().fill(LinearGradient(colors: [Color(hex: Lu.gold), Color(hex: Lu.tangerine)],
                                                             startPoint: .top, endPoint: .bottom)))
                    .overlay(Circle().stroke(Color.white.opacity(0.6), lineWidth: 2))
                    .shadow(color: .black.opacity(0.35), radius: 8, y: 5)
                Text(label).font(luFont(15, .heavy)).foregroundStyle(Color(hex: Lu.ink))
            }
        }
        .buttonStyle(PressDip())
        .accessibilityLabel(label)
    }
}

private struct PressDip: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.92 : 1)
            .animation(.spring(response: 0.2, dampingFraction: 0.6), value: configuration.isPressed)
    }
}

// MARK: 3-2-1

struct CountdownView: View {
    let n: Int
    /// The last run's best streak: from ×3 the countdown dares the child to beat it.
    var beat: Int = 0
    let onClose: () -> Void
    let onHelp: () -> Void
    var body: some View {
        ZStack {
            Color.black.opacity(0.28).ignoresSafeArea()
            VStack {
                HStack(spacing: 8) {
                    LudusCloseButton(action: onClose)
                    HelpButton(action: onHelp)
                    Spacer()
                }
                .padding(.horizontal, 10).padding(.top, 4)
                Spacer()
            }
            Text(n == 0 ? "Go!" : "\(n)")
                .font(luFont(n == 0 ? 110 : 150, .black)).monospacedDigit()
                .foregroundStyle(LinearGradient(colors: [.white, Color(hex: Lu.gold), Color(hex: Lu.tangerine)],
                                                startPoint: .top, endPoint: .bottom))
                .shadow(color: .black.opacity(0.5), radius: 0, x: 0, y: 5)
                .id(n)
                .transition(.scale(scale: 1.8).combined(with: .opacity))
                .accessibilityIdentifier("countdown")
            if beat >= 3 {
                HStack(spacing: 6) {
                    Text("🔥").font(.system(size: 22))
                    Text("Beat ×\(beat)").font(luFont(22, .black)).monospacedDigit().foregroundStyle(.white)
                }
                .padding(.horizontal, 16).padding(.vertical, 8)
                .background(Capsule().fill(LinearGradient(colors: [Color(hex: Lu.tangerine), Color(hex: Lu.coral)],
                                                          startPoint: .top, endPoint: .bottom)))
                .overlay(Capsule().stroke(Color(hex: Lu.gold), lineWidth: 1.5))
                .shadow(color: .black.opacity(0.4), radius: 6, y: 3)
                .offset(y: 130)
                .accessibilityLabel("Beat your streak of \(beat)")
            }
        }
    }
}

// MARK: The laurel moment (mid-run)

/// A laurel just won: play stands still, the wreath drops in, the voice says it, and one big
/// button carries on.
struct LaurelMoment: View {
    let spec: GameSpec
    let medal: Medal
    let goal: GameGoal
    let maxWidth: CGFloat
    let onContinue: () -> Void

    @State private var drop = false
    @State private var ready = false

    private var headline: String {
        switch medal {
        case .bronze: return "You won \(spec.inSentence)!"
        case .silver: return "Silver laurel!"
        default: return "Gold laurel!"
        }
    }
    private var next: (Medal, Int)? {
        switch medal {
        case .bronze: return (.silver, goal.silver)
        case .silver: return (.gold, goal.gold)
        default: return nil
        }
    }
    private var spoken: String {
        switch medal {
        case .bronze: return "Bronze laurel! You won \(spec.inSentence)! Keep going for silver!"
        case .silver: return "Silver laurel! Keep going for gold!"
        default: return "Gold laurel! You mastered \(spec.inSentence)!"
        }
    }

    var body: some View {
        ZStack {
            Color.black.opacity(0.45).ignoresSafeArea()
            LeafFall(hex: medal.hex)
            VStack(spacing: 12) {
                // The wreath is stamped onto the card in its own frame: it grows into place from
                // small (never flies in from outside the card, so it can't be caught over the
                // scene or missing while the card already shows).
                LaurelMedal(medal: medal, earned: true, size: 96)
                    .frame(height: 104)
                    .scaleEffect(drop ? 1 : 0.35)
                    .rotationEffect(.degrees(drop ? 0 : -25))
                    .opacity(drop ? 1 : 0.2)
                Text(medal.name.uppercased()).font(luFont(14, .heavy)).tracking(3)
                    .foregroundStyle(Color(hex: medal.hex))
                Text(headline).font(luSerif(32, .black)).foregroundStyle(Color(hex: Lu.ink))
                    .multilineTextAlignment(.center).minimumScaleFactor(0.6).lineLimit(2)
                if let (m, lv) = next {
                    HStack(spacing: 8) {
                        Text("Keep going for").font(luFont(16, .heavy)).foregroundStyle(Color(hex: Lu.inkDim))
                        LaurelMedal(medal: m, earned: true, size: 22)
                        Text("at \(lv)").font(luFont(16, .heavy)).foregroundStyle(Color(hex: m.hex))
                    }
                    .padding(.horizontal, 14).padding(.vertical, 8)
                    .background(Capsule().fill(Color.black.opacity(0.3)))
                }
                PlayDisc(size: 72, label: "Keep going", action: onContinue)
                    .padding(.top, 6)
                    .opacity(ready ? 1 : 0.35)
                    .disabled(!ready)
                    .accessibilityIdentifier("laurel.continue")
            }
            .padding(.vertical, 20).padding(.horizontal, 22)
            .frame(maxWidth: maxWidth)
            .background(ShellPanel())
            .padding(.horizontal, 16)
        }
        .onAppear {
            withAnimation(.spring(response: 0.45, dampingFraction: 0.55).delay(0.05)) { drop = true }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.35) { Haptics.success() }
            // The button wakes a beat later (shown faint till then), so an excited tap can't skip the moment.
            DispatchQueue.main.asyncAfter(deadline: .now() + 1.1) { withAnimation { ready = true } }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) { ShellVoice.say(spoken) }
        }
    }
}

/// Laurel leaves drifting down (a few dozen, drawn once and animated by Core Animation).
private struct LeafFall: View {
    let hex: UInt
    @State private var fall = false
    var body: some View {
        GeometryReader { g in
            ForEach(0..<26, id: \.self) { i in
                let x = CGFloat((i * 37) % 100) / 100 * g.size.width
                let spin = Double((i * 53) % 360)
                Image(systemName: i % 2 == 0 ? "leaf.fill" : "laurel.leading")
                    .font(.system(size: CGFloat(14 + (i * 7) % 14), weight: .bold))
                    .foregroundStyle(Color(hex: i % 3 == 0 ? Lu.gold : hex))
                    .rotationEffect(.degrees(fall ? spin + 220 : spin))
                    .position(x: x, y: fall ? g.size.height + 40 : -40 - CGFloat((i * 29) % 300))
                    .animation(.easeIn(duration: 2.4 + Double((i * 13) % 10) / 8), value: fall)
            }
        }
        .allowsHitTesting(false)
        .onAppear { fall = true }
    }
}

/// The card surface the pause, laurel and game-over cards share: smoked glass made dark enough to
/// read on any scene, so the scene itself can stay visible around it (no near-black scrim).
struct ShellPanel: View {
    var body: some View {
        RoundedRectangle(cornerRadius: 28, style: .continuous)
            .fill(.ultraThinMaterial).environment(\.colorScheme, .dark)
            .overlay(RoundedRectangle(cornerRadius: 28, style: .continuous).fill(Color(hex: Lu.ground).opacity(0.78)))
            .overlay(RoundedRectangle(cornerRadius: 28, style: .continuous).stroke(Color(hex: Lu.goldLine), lineWidth: 1.5))
            .shadow(color: .black.opacity(0.45), radius: 18, y: 8)
    }
}

// MARK: Game over

/// After a run — a celebration, not a ledger: the path climbs from where the run started to how far
/// it got, the coins count into the purse, the economy's goal (if any), and three big picture
/// buttons. Said aloud.
struct ArcadeOverView: View {
    let spec: GameSpec
    let result: ArcadeResult
    let goal: GameGoal
    let maxWidth: CGFloat
    /// A later level this child may start at (their highest laurel level), if above this run's start.
    let nextStart: Int?
    let onAgain: () -> Void
    let onSkip: (Int) -> Void
    let onClose: () -> Void

    @State private var shownLevel = 0
    @State private var shownCoins = 0
    @State private var pop = false

    /// A laurel won this run that already had its own moment mid-run: don't announce it again —
    /// lead with the coins and what they're for.
    private var celebrated: Bool { result.newMedal && !result.freshMedal }

    private var headline: String {
        if result.freshMedal {
            return result.medalAfter == .bronze ? "You won \(spec.inSentence)!" : result.medalAfter.name + "!"
        }
        if result.newBestLevel { return "New best: level \(result.level)!" }
        if result.level > result.startLevel { return "You climbed to \(result.level)!" }
        return "Good try!"
    }

    private var spoken: String {
        if celebrated {
            // The laurel was said when it was won; the album's goal line follows this one.
            return result.den > 0 ? "You got \(result.den) coin\(result.den == 1 ? "" : "s")!" : "Well played!"
        }
        var s: String
        if result.freshMedal {
            s = result.medalAfter == .bronze ? "Bronze laurel! You won \(spec.inSentence)!" : "\(result.medalAfter.name)!"
        } else if result.newBestLevel {
            s = "New best! You reached level \(result.level)!"
        } else {
            s = "You reached level \(result.level)."
        }
        if result.den > 0 { s += " You got \(result.den) coin\(result.den == 1 ? "" : "s")." }
        s += " " + spokenGoal(best: result.bestAfter, goal: goal)
        return s
    }

    var body: some View {
        ZStack {
            Color.black.opacity(0.42).ignoresSafeArea()
            if result.freshMedal { LeafFall(hex: result.medalAfter.hex) }
            VStack(spacing: 14) {
                if celebrated {
                    // The laurel had its own moment: a heading still says how the run went, then the
                    // coins and what they're for; the path still shows the laurel won.
                    Text(headline).font(luSerif(26, .black)).foregroundStyle(Color(hex: Lu.ink))
                        .multilineTextAlignment(.center).minimumScaleFactor(0.6).lineLimit(2)
                    coinRow(big: true)
                    if let g = ArcadeHooks.goalView { g(result) }
                    pathPanel
                } else {
                    if result.freshMedal {
                        LaurelMedal(medal: result.medalAfter, earned: true, size: 72)
                            .scaleEffect(pop ? 1 : 0.3).rotationEffect(.degrees(pop ? 0 : -25))
                    } else if result.newBestLevel {
                        Image(systemName: "star.fill").font(.system(size: 46, weight: .bold))
                            .foregroundStyle(Color(hex: Lu.gold)).shadow(color: Color(hex: Lu.gold).opacity(0.6), radius: 10)
                            .scaleEffect(pop ? 1 : 0.3)
                    } else {
                        GameEmblem(icon: spec.icon, size: 52).scaleEffect(pop ? 1 : 0.5)
                    }
                    Text(headline).font(luSerif(30, .black)).foregroundStyle(Color(hex: Lu.ink))
                        .multilineTextAlignment(.center).minimumScaleFactor(0.6).lineLimit(2)
                    if !result.newMedal && result.outOfHearts {
                        Text("Out of hearts — one more go?").font(luFont(14, .bold)).foregroundStyle(Color(hex: Lu.inkDim))
                    }
                    pathPanel
                    coinRow(big: false)
                    if let g = ArcadeHooks.goalView { g(result) }
                }
                HStack(alignment: .top, spacing: 18) {
                    OverButton(system: "arrow.counterclockwise", label: "Again", primary: true, action: onAgain)
                        .accessibilityIdentifier("over.again")
                    if let lv = nextStart {
                        OverButton(system: "forward.end.fill", label: "Start at \(lv)", primary: false) { onSkip(lv) }
                            .accessibilityIdentifier("over.skip")
                    }
                    OverButton(system: "building.columns.fill", label: "Back", primary: false, action: onClose)
                        .accessibilityIdentifier("over.back")
                }
                .padding(.top, 4)
            }
            .padding(.vertical, 22).padding(.horizontal, 20)
            .frame(maxWidth: maxWidth)
            .background(ShellPanel())
            .padding(.horizontal, 16)
        }
        .onAppear(perform: play)
        // Gone ("Again", "Back"): a line queued to follow the summary (the album's goal) is moot.
        .onDisappear { ShellVoice.cancelAfterCurrent() }
    }

    private func coinRow(big: Bool) -> some View {
        HStack(spacing: 10) {
            Image("CoinSilver").resizable().frame(width: big ? 52 : 36, height: big ? 52 : 36)
                .scaleEffect(shownCoins > 0 && shownCoins == result.den ? 1.1 : 1)
                .scaleEffect(big && !pop ? 0.4 : 1)
            Text("+\(shownCoins)").font(luFont(big ? 50 : 34)).monospacedDigit().foregroundStyle(Color(hex: Lu.ink))
                .contentTransition(.numericText())
            if result.bestStreak >= 3 {
                // The run's best streak, beside the coins (the next 3-2-1 dares the child to beat it).
                VStack(spacing: 0) {
                    Text("🔥 ×\(result.bestStreak)").font(luFont(big ? 22 : 18, .black)).monospacedDigit()
                        .foregroundStyle(.white)
                    Text("best streak").font(luFont(12, .heavy)).tracking(0.3)
                        .foregroundStyle(.white.opacity(0.9))
                }
                .padding(.horizontal, 10).padding(.vertical, 4)
                .background(Capsule().fill(LinearGradient(colors: [Color(hex: Lu.tangerine), Color(hex: Lu.coral)],
                                                          startPoint: .top, endPoint: .bottom)))
                .overlay(Capsule().stroke(Color(hex: Lu.gold).opacity(0.8), lineWidth: 1))
                .padding(.leading, 6)
                .scaleEffect(pop ? 1 : 0.5)
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(result.bestStreak >= 3 ? "\(result.den) denarii, best streak \(result.bestStreak)"
                                                   : "\(result.den) denarii")
    }

    private var pathPanel: some View {
        VStack(spacing: 6) {
            LaurelPath(goal: goal, level: max(1, shownLevel), best: result.bestAfter, style: .card)
            Text(nextGoalLine(best: result.bestAfter, goal: goal))
                .font(luFont(16, .heavy)).foregroundStyle(Color(hex: Lu.gold))
        }
        .padding(12)
        .background(RoundedRectangle(cornerRadius: 18).fill(Color.black.opacity(0.25)))
    }

    /// The climb (one step a beat, each a note higher), then the coins, then the voice.
    private func play() {
        // Claim the voice now, so a follow-up queued by the goal widget waits for the summary.
        let ticket = ShellVoice.expectLine()
        withAnimation(.spring(response: 0.5, dampingFraction: 0.55).delay(0.15)) { pop = true }
        shownLevel = result.startLevel
        let steps = max(0, result.level - result.startLevel)
        for i in 0..<steps {
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.45 + Double(i) * 0.3) {
                shownLevel = result.startLevel + i + 1
                Sfx.play(.correct(combo: i + 1), volume: 0.6)
            }
        }
        let coinStart = celebrated ? 0.35 : 0.5 + Double(steps) * 0.3
        let ticks = min(result.den, 20)
        for k in 0..<ticks {
            DispatchQueue.main.asyncAfter(deadline: .now() + coinStart + Double(k) * 0.05) {
                withAnimation(.easeOut(duration: 0.05)) {
                    shownCoins = k == ticks - 1 ? result.den : result.den * (k + 1) / ticks
                }
                if k % 4 == 0 { Sfx.play(.coin, volume: 0.35) }
            }
        }
        // (Silent if anything spoke or stopped meanwhile — e.g. "Again" tapped at once.)
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.6) { ShellVoice.sayExpected(spoken, ticket: ticket) }
    }
}

/// A 64-pt picture button with a short word under it.
private struct OverButton: View {
    let system: String
    let label: String
    let primary: Bool
    let action: () -> Void
    var body: some View {
        Button(action: action) {
            VStack(spacing: 6) {
                Image(systemName: system).font(.system(size: 26, weight: .black))
                    .foregroundStyle(Color(hex: primary ? 0x3a2708 : Lu.ink))
                    .frame(width: 64, height: 64)
                    .background(Circle().fill(primary
                        ? AnyShapeStyle(LinearGradient(colors: [Color(hex: Lu.gold), Color(hex: Lu.tangerine)], startPoint: .top, endPoint: .bottom))
                        : AnyShapeStyle(Color.white.opacity(0.14))))
                    .overlay(Circle().stroke(Color.white.opacity(primary ? 0.6 : 0.3), lineWidth: 1.5))
                    .shadow(color: .black.opacity(0.3), radius: 6, y: 4)
                Text(label).font(luFont(14, .heavy)).foregroundStyle(Color(hex: Lu.ink))
                    .lineLimit(1).fixedSize()
            }
        }
        .buttonStyle(PressDip())
        .accessibilityLabel(label)
    }
}

// MARK: Pause

/// Mid-run pause (✕), or "?" (then it reads the how-to aloud): the game, where the run stands, how
/// to play, carry on — or leave, keeping what the run earned.
struct ArcadePauseView: View {
    let spec: GameSpec
    @ObservedObject var model: ArcadeModel
    let maxWidth: CGFloat
    let speakHowTo: Bool
    let onResume: () -> Void
    let onLeave: () -> Void

    @State private var lit = -1

    var body: some View {
        ZStack {
            Color.black.opacity(0.35).ignoresSafeArea()
            VStack(spacing: 14) {
                HStack(spacing: 12) {
                    GameEmblem(icon: spec.icon, size: 36)
                    Text(spec.title).font(luSerif(24, .black)).foregroundStyle(Color(hex: Lu.ink))
                        .lineLimit(2).minimumScaleFactor(0.6)
                    Spacer(minLength: 0)
                    SayAgainButton { speak() }
                }
                LaurelPath(goal: model.goal, level: model.level, best: LudusProgress.maxLevel(model.key),
                           progress: Double(model.progress) / Double(max(1, model.perLevel(model.level))), style: .card)
                HowToSteps(steps: spec.howTo, lit: lit, big: false)
                    .padding(10).background(RoundedRectangle(cornerRadius: 18).fill(Color.black.opacity(0.25)))
                LudusButton(title: "Keep playing", fullWidth: true, action: { ShellVoice.stop(); onResume() })
                    .padding(.top, 4)
                    .accessibilityIdentifier("pause.resume")
                Button(action: onLeave) {
                    HStack(spacing: 8) {
                        Image(systemName: "building.columns.fill").font(.system(size: 17, weight: .bold))
                        Text("Leave").font(luFont(18, .heavy))
                        if model.den > 0 {
                            Image("CoinSilver").resizable().frame(width: 20, height: 20)
                            Text("+\(model.den)").font(luFont(17, .heavy)).monospacedDigit()
                        }
                    }
                    .foregroundStyle(Color(hex: Lu.ink))
                    .padding(.horizontal, 22).frame(height: 50)
                    .background(Capsule().fill(Color.white.opacity(0.12))
                        .overlay(Capsule().stroke(Color.white.opacity(0.3), lineWidth: 1.5)))
                }
                .buttonStyle(PressDip())
                .accessibilityIdentifier("pause.leave")
            }
            .padding(20)
            .frame(maxWidth: maxWidth)
            .background(ShellPanel())
            .padding(.horizontal, 16)
        }
        .onAppear { if speakHowTo { speak() } }
        .onDisappear { lit = -1 }
    }

    private func speak() {
        ShellVoice.sayLines(spec.howTo.map(\.text)) { i in lit = i }
    }
}
