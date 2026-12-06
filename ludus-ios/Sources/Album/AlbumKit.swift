import SwiftUI

// MARK: - Small pieces shared by the Album screens (and the game-over goal)

/// Every economy message is spoken too, for pre-readers.
@MainActor
enum AlbumVoice {
    /// The line now speaking that was said with a tag (nil once it's done or something else spoke).
    private static var current: UUID?

    static func say(_ text: String) { current = nil; LibraryVoice.say(text, rate: 0.45) }
    static func stop() { current = nil; LibraryVoice.stop() }

    /// Says `text` as the line of whoever holds `tag`, so they can cancel it — and only it — when
    /// they go away (`stop(tag:)`): a card that disappears never talks over the next screen.
    static func say(_ text: String, tag: UUID) {
        current = tag
        LibraryVoice.say(text, rate: 0.45) { if current == tag { current = nil } }
    }
    static func stop(tag: UUID) {
        guard current == tag else { return }
        current = nil
        LibraryVoice.stop()
    }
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
    var sealKey: String? = nil          // a world page: its seal from the map beside the name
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
            if let k = sealKey {
                Image("Seal" + k).resizable().scaledToFit().frame(width: 46, height: 46)
                    .shadow(color: .black.opacity(0.35), radius: 2, y: 1)
                    .accessibilityHidden(true)
            }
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
///
/// On the game-over card it is also where a laurel's GIFT shows up: building it builds an AlbumBook,
/// whose refresh grants any laurel gift due — so a game just won shows "A new card for your album!"
/// with the card's face. Tapping it opens the Album over the game (on the gift's reveal, or at the
/// stall when the goal is ready to buy).
struct EconomyGoalView: View {
    var dark = true                 // on the game-over glass (light text) or on the album's parchment
    @StateObject private var book = AlbumBook()
    @State private var spoken = false
    @State private var visible = false
    @State private var showAlbum = false
    @State private var voiceTag = UUID()
    @State private var shine = false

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

    /// Cards a laurel brought just now (game-over only).
    private var gifts: [AlbumCard] { dark ? book.justGiven : [] }

    var body: some View {
        Group {
            if let gift = gifts.first {
                giftPanel(gift)
            } else if let g = goal {
                goalPanel(g)
            }
        }
        .onAppear { visible = true; book.refresh(); speakOnce() }
        .onDisappear {
            visible = false
            AlbumVoice.stop(tag: voiceTag)          // never talk over the next screen
        }
        .fullScreenCover(isPresented: $showAlbum, onDismiss: { book.refresh() }) {
            LudusStage { AlbumView(onClose: { showAlbum = false }) }
        }
    }

    // MARK: A laurel's gift

    private func giftPanel(_ c: AlbumCard) -> some View {
        Button(action: open) {
            HStack(spacing: 14) {
                AlbumCardView(card: c, look: .fresh, width: 60)
                    .rotationEffect(.degrees(shine ? -4 : 4))
                    .overlay { if shine { SparkleBurst().allowsHitTesting(false) } }
                VStack(alignment: .leading, spacing: 4) {
                    Text("A new card for your album!")
                        .font(luFont(16, .heavy)).foregroundStyle(Color(hex: Lu.gold))
                        .lineLimit(2).minimumScaleFactor(0.8)
                    Text(c.name).font(luCinzel(15, bold: true)).foregroundStyle(Color(hex: Lu.ink)).lineLimit(1).minimumScaleFactor(0.7)
                    HStack(spacing: 5) {
                        Text(gifts.count > 1 ? "A gift for your laurels · tap to see them" : "A gift for your laurel · tap to see it")
                            .font(luFont(12, .bold)).foregroundStyle(Color(hex: Lu.inkDim))
                            .lineLimit(1).minimumScaleFactor(0.7)
                        Image(systemName: "chevron.right").font(.system(size: 11, weight: .heavy)).foregroundStyle(Color(hex: Lu.gold))
                    }
                }
                Spacer(minLength: 0)
            }
            .padding(.horizontal, 12).padding(.vertical, 8)
            .frame(maxWidth: 360)
            .background(RoundedRectangle(cornerRadius: 14).fill(Color.white.opacity(0.1))
                .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(hex: Lu.gold).opacity(0.8), lineWidth: 1.5)))
        }
        .buttonStyle(AlbumPress())
        .accessibilityElement(children: .combine)
        .accessibilityLabel("A new card for your album: \(c.name). Open the album.")
        .accessibilityIdentifier("over.albumGift")
        .onAppear {
            withAnimation(.spring(response: 0.5, dampingFraction: 0.5).delay(0.4)) { shine = true }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) { Sfx.play(.sparkle) }
        }
    }

    // MARK: The saving goal

    private func goalPanel(_ g: Goal) -> some View {
        let have = g.gold ? book.aurei : book.denarii
        let ready = have >= g.price
        return Button(action: open) {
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
                        Text(ready ? "You can buy it now — tap to open your album!" : "\(min(have, g.price)) of \(g.price) · \(g.price - have) more")
                            .font(dark ? luFont(12, .bold) : luGaramond(13, semibold: true))
                            .foregroundStyle(dark ? Color(hex: ready ? Lu.gold : Lu.inkDim) : Fr.ink.opacity(0.75))
                            .lineLimit(1).minimumScaleFactor(0.7)
                    }
                }
                if dark {
                    Image(systemName: "chevron.right").font(.system(size: 13, weight: .heavy))
                        .foregroundStyle(Color(hex: ready ? Lu.gold : Lu.inkDim))
                }
            }
            .padding(.horizontal, 12).padding(.vertical, 8)
            .frame(maxWidth: 360)
            .background(RoundedRectangle(cornerRadius: 14).fill(dark ? Color.white.opacity(0.08) : Fr.parchment)
                .overlay(RoundedRectangle(cornerRadius: 14).stroke(ready && dark ? Color(hex: Lu.gold).opacity(0.8) : .clear, lineWidth: 1.5)))
        }
        .buttonStyle(AlbumPress())
        .disabled(!dark)                       // inside the album it's only a picture
        .accessibilityElement(children: .combine)
        .accessibilityIdentifier("over.albumGoal")
    }

    private func open() {
        guard dark else { return }
        Haptics.tap(); Sfx.play(.coin)
        AlbumVoice.stop(tag: voiceTag)
        Album.hintSeen()
        showAlbum = true
    }

    /// After a game, say it once for pre-readers — after the shell's spoken summary, and only if this
    /// card is still on screen (and the album hasn't been opened over it).
    private func speakOnce() {
        guard dark, !spoken else { return }
        spoken = true
        let line: String
        if let c = gifts.first {
            line = "You won a laurel, and a new card for your album: \(c.name)! Tap it to see it."
        } else if let g = goal {
            let have = g.gold ? book.aurei : book.denarii
            let coin = g.gold ? LudusEconomy.gold(g.price - have) : LudusEconomy.silver(g.price - have)
            line = have >= g.price ? "You can buy \(g.title) now! Tap here to open your album."
                : (g.saving ? "Saving for \(g.title): \(coin) to go." : "\(g.title) is at the market stall: \(coin) to go.")
        } else { return }
        let tag = voiceTag
        // wait for the shell's spoken summary to finish (up to ~12 s), then say ours — if still here
        @MainActor func sayWhenQuiet(_ tries: Int) {
            guard visible, !showAlbum else { return }
            if LibraryVoice.speaking && tries > 0 {
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) { sayWhenQuiet(tries - 1) }
            } else {
                AlbumVoice.say(line, tag: tag)
            }
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 2.0) { sayWhenQuiet(25) }
    }
}
