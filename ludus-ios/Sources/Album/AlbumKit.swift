import SwiftUI

// MARK: - Small pieces shared by the Album screens (and the game-over goal)

/// Every economy message is spoken too, for pre-readers.
enum AlbumVoice {
    @MainActor static func say(_ text: String) { LibraryVoice.say(text, rate: 0.45) }
    @MainActor static func stop() { LibraryVoice.stop() }
}

/// Press-and-hold to act (a gold ring fills, ~0.6 s); a quick tap only looks and speaks. When not
/// `enabled`, a hold does what a tap does (explain) — never a buzzer.
struct HoldToAct<Label: View>: View {
    var enabled = true
    var duration: Double = 0.6
    let onTap: () -> Void
    let onHold: () -> Void
    @ViewBuilder let label: (_ progress: CGFloat) -> Label
    @State private var progress: CGFloat = 0

    init(enabled: Bool = true, duration: Double = 0.6, onTap: @escaping () -> Void, onHold: @escaping () -> Void,
         @ViewBuilder label: @escaping (_ progress: CGFloat) -> Label) {
        self.enabled = enabled; self.duration = duration; self.onTap = onTap; self.onHold = onHold; self.label = label
    }

    var body: some View {
        label(progress)
            .contentShape(Rectangle())
            .onTapGesture { Sfx.play(.tick); onTap() }
            .onLongPressGesture(minimumDuration: duration, maximumDistance: 24) {
                withAnimation(.easeOut(duration: 0.15)) { progress = 0 }
                if enabled { onHold() } else { onTap() }
            } onPressingChanged: { down in
                guard enabled else { return }
                if down { Haptics.light() }
                withAnimation(down ? .linear(duration: duration) : .easeOut(duration: 0.2)) { progress = down ? 1 : 0 }
            }
    }
}

/// A price capsule (silver or gold coin + amount) with the hold ring around it.
struct PriceTag: View {
    let amount: Int
    var gold = false
    var afford = true
    var progress: CGFloat = 0
    var big = false
    var body: some View {
        HStack(spacing: 5) {
            Image(gold ? "CoinGold" : "CoinSilver").resizable().frame(width: big ? 24 : 20, height: big ? 24 : 20)
            Text("\(amount)").font(luCinzel(big ? 19 : 16, bold: true)).monospacedDigit().fixedSize()
        }
        .foregroundStyle(afford ? Fr.parchment : Fr.parchment.opacity(0.6))
        .padding(.horizontal, big ? 16 : 12).frame(height: big ? 40 : 34)
        .background(Capsule().fill(afford ? Fr.frame : Color(hex: 0x5a3a30)))
        .overlay(Capsule().stroke(Fr.gold.opacity(afford ? 0.8 : 0.35), lineWidth: 1.5))
        .overlay(Capsule().trim(from: 0, to: progress).stroke(Color(hex: 0xffe07a), style: StrokeStyle(lineWidth: 4, lineCap: .round))
            .padding(-3))
        .accessibilityLabel("\(amount) \(gold ? "gold" : "silver"). Hold to buy.")
    }
}

/// "12 more" + a "Save for this" button (a piggy bank), or "Saving!" when it's already the goal.
struct SaveForThis: View {
    let saving: Bool
    let need: Int
    var gold = false
    let onSave: () -> Void
    var body: some View {
        HStack(spacing: 8) {
            HStack(spacing: 3) {
                Text("\(need) more").font(luGaramond(15, semibold: true))
                Image(gold ? "CoinGold" : "CoinSilver").resizable().frame(width: 15, height: 15)
            }
            .foregroundStyle(Fr.ink)
            Button(action: onSave) {
                HStack(spacing: 4) {
                    Text("🐷").font(.system(size: 15))
                    Text(saving ? "SAVING!" : "SAVE FOR THIS").font(luCinzel(11.5, bold: true)).tracking(0.4)
                }
                .foregroundStyle(saving ? Fr.frameDeep : Fr.parchment)
                .padding(.horizontal, 10).frame(height: 30)
                .background(Capsule().fill(saving ? Fr.gold : Color(hex: 0x3f7a4a)))
            }
            .buttonStyle(.plain)
            .disabled(saving)
        }
        .padding(.horizontal, 10).padding(.vertical, 5)
        .background(Capsule().fill(Fr.parchment).shadow(color: .black.opacity(0.25), radius: 3, y: 2))
        .transition(.scale(scale: 0.8).combined(with: .opacity))
    }
}

/// A rounded gold fill bar.
struct FillBar: View {
    let fraction: Double
    var height: CGFloat = 8
    var track = Color.black.opacity(0.3)
    var body: some View {
        GeometryReader { g in
            ZStack(alignment: .leading) {
                Capsule().fill(track)
                Capsule().fill(LinearGradient(colors: [Color(hex: 0xfff0a8), Fr.gold, Color(hex: 0xc98a3c)], startPoint: .top, endPoint: .bottom))
                    .frame(width: max(fraction > 0 ? height : 0, g.size.width * CGFloat(min(1, max(0, fraction)))))
            }
        }
        .frame(height: height)
    }
}

/// The Album's header: back, a title, and the purse — silver, plus gold only where gold is spent.
struct AlbumHeader: View {
    let title: String
    var subtitle: String? = nil
    var silver: Int? = nil
    var gold: Int? = nil
    let onBack: () -> Void
    var body: some View {
        HStack(spacing: 10) {
            Button(action: onBack) {
                Image(systemName: "chevron.left").font(.system(size: 18, weight: .heavy))
                    .foregroundStyle(Fr.gold)
                    .frame(width: 44, height: 44)
                    .background(Circle().fill(Fr.frame).overlay(Circle().stroke(Fr.gold, lineWidth: 1.5)))
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Back")
            VStack(alignment: .leading, spacing: 0) {
                Text(title.uppercased()).font(luCinzel(22, bold: true)).foregroundStyle(Fr.parchment).tracking(1.2)
                    .lineLimit(1).minimumScaleFactor(0.6)
                if let subtitle {
                    Text(subtitle).font(luGaramond(14, semibold: true)).foregroundStyle(Fr.gold).lineLimit(1)
                }
            }
            .layoutPriority(-1)
            Spacer(minLength: 4)
            if let silver { purse("CoinSilver", silver) }
            if let gold { purse("CoinGold", gold) }
        }
        .padding(.horizontal, 14).padding(.top, 8).padding(.bottom, 8)
    }
    private func purse(_ img: String, _ v: Int) -> some View {
        HStack(spacing: 5) {
            Image(img).resizable().frame(width: 24, height: 24)
            Text(v >= 10_000 ? String(format: "%.1fk", Double(v) / 1000) : "\(v)")
                .font(luCinzel(18, bold: true)).monospacedDigit().foregroundStyle(Fr.parchment)
                .contentTransition(.numericText())
        }
        .padding(.horizontal, 11).padding(.vertical, 6)
        .background(Capsule().fill(Fr.frame).overlay(Capsule().stroke(Fr.gold.opacity(0.7), lineWidth: 1)))
        .accessibilityLabel("\(v) \(img == "CoinGold" ? "gold" : "silver")")
    }
}

extension View {
    /// The red-and-gold fresco frame around a cover.
    func albumFrame(radius: CGFloat = 8) -> some View {
        self.clipShape(RoundedRectangle(cornerRadius: radius))
            .padding(6)
            .background(RoundedRectangle(cornerRadius: radius + 4).fill(Fr.frame)
                .overlay(RoundedRectangle(cornerRadius: radius + 4).stroke(Fr.gold, lineWidth: 2))
                .overlay(RoundedRectangle(cornerRadius: radius + 1).stroke(Fr.gold.opacity(0.5), lineWidth: 1).padding(3)))
            .shadow(color: .black.opacity(0.35), radius: 8, y: 4)
    }
}

/// The Album's backdrop: deep Pompeian red with a soft light from above.
struct AlbumBackdrop: View {
    var body: some View {
        ZStack {
            LinearGradient(colors: [Color(hex: 0x7a2418), Fr.frameDeep, Color(hex: 0x3e100b)], startPoint: .top, endPoint: .bottom)
            RadialGradient(colors: [Color(hex: 0xffcf7a).opacity(0.18), .clear], center: .top, startRadius: 0, endRadius: 520)
        }
        .ignoresSafeArea()
    }
}

// MARK: - The saving goal, as a picture and a fill bar (Album home, and after every game)

/// What the child is saving for (a card or a prize), or — with no goal — the next card on the stall
/// they can reach. Shown on the game-over card (`ArcadeShell.goalView`) and at the top of the Album.
struct EconomyGoalView: View {
    var dark = true                 // on the game-over glass (light text) or on the album's parchment
    @StateObject private var book = AlbumBook()
    @State private var spoken = false

    private struct Goal { let title: String; let card: AlbumCard?; let emoji: String?; let price: Int; let gold: Bool; let saving: Bool }

    private var goal: Goal? {
        if let g = book.goal {
            if g.hasPrefix("prize:") {
                let id = String(g.dropFirst(6))
                if let p = PrizeBook.shared.prizes.first(where: { $0.id == id }) {
                    return Goal(title: p.name, card: nil, emoji: p.emoji, price: p.cost, gold: !p.isSilver, saving: true)
                }
            } else if let c = AlbumData.card(g), !book.owns(c.id) {
                return Goal(title: c.name, card: c, emoji: nil, price: c.price, gold: c.gold, saving: true)
            }
        }
        // no goal: the cheapest card on the stall right now
        if let c = book.stallCards.filter({ !book.owns($0.id) }).min(by: { $0.price < $1.price }) {
            return Goal(title: c.name, card: c, emoji: nil, price: c.price, gold: false, saving: false)
        }
        return nil
    }

    var body: some View {
        if let g = goal {
            let have = g.gold ? book.aurei : book.denarii
            let ready = have >= g.price
            HStack(spacing: 12) {
                Group {
                    if let c = g.card {
                        AlbumCardView(card: c, look: .fresh, width: 40)
                    } else {
                        Text(g.emoji ?? "🎁").font(.system(size: 34)).frame(width: 40, height: 56)
                    }
                }
                VStack(alignment: .leading, spacing: 5) {
                    Text(g.saving ? "Saving for \(g.title)" : "At the stall: \(g.title)")
                        .font(dark ? luFont(14, .heavy) : luCinzel(14, bold: true))
                        .foregroundStyle(dark ? Color(hex: Lu.ink) : Fr.ink).lineLimit(1).minimumScaleFactor(0.7)
                    FillBar(fraction: Double(have) / Double(max(1, g.price)), height: 9,
                            track: dark ? Color.white.opacity(0.15) : Color.black.opacity(0.15))
                    HStack(spacing: 4) {
                        Image(g.gold ? "CoinGold" : "CoinSilver").resizable().frame(width: 14, height: 14)
                        Text(ready ? "You can buy it now — open your album!" : "\(min(have, g.price)) of \(g.price) · \(g.price - have) more")
                            .font(dark ? luFont(12, .bold) : luGaramond(13, semibold: true))
                            .foregroundStyle(dark ? Color(hex: ready ? Lu.gold : Lu.inkDim) : Fr.ink.opacity(0.75))
                            .lineLimit(1).minimumScaleFactor(0.7)
                    }
                }
            }
            .padding(.horizontal, 12).padding(.vertical, 8)
            .frame(maxWidth: 360)
            .background(RoundedRectangle(cornerRadius: 14).fill(dark ? Color.white.opacity(0.08) : Fr.parchment))
            .accessibilityElement(children: .combine)
            .onAppear {
                // after a game, say it once for pre-readers (a beat after the card appears)
                guard dark, !spoken else { return }
                spoken = true
                let coin = g.gold ? LudusEconomy.gold(g.price - have) : LudusEconomy.silver(g.price - have)
                let line = ready ? "You can buy \(g.title) now! Open your album."
                    : (g.saving ? "Saving for \(g.title): \(coin) to go." : "\(g.title) is at the market stall: \(coin) to go.")
                // wait for the shell's spoken summary to finish (up to ~12 s), then say ours
                @MainActor func sayWhenQuiet(_ tries: Int) {
                    if LibraryVoice.speaking && tries > 0 {
                        DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) { sayWhenQuiet(tries - 1) }
                    } else {
                        AlbumVoice.say(line)
                    }
                }
                DispatchQueue.main.asyncAfter(deadline: .now() + 2.0) { sayWhenQuiet(25) }
            }
        }
    }
}
