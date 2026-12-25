import SwiftUI

// MARK: - The Album screen
//
// Home: the market stall (three cards, hold to buy), cards waiting to turn gold, a polish round when
// cards have tarnished, then the pages — each shown by its cover room — the Wonders and the Prizes.
// A page: its cover (furnishing itself as the page gilds) over a grid of its 24 cards.
// Opened from the home bar's coin corner.

struct AlbumView: View {
    let onClose: () -> Void
    @StateObject private var book = AlbumBook()
    @State private var route: Route = .home
    @State private var recall: RecallRequest?
    @State private var zoom: AlbumCard?

    enum Route: Hashable { case home, page(String), prizes }

    init(onClose: @escaping () -> Void) {
        self.onClose = onClose
        #if DEBUG
        let env = ProcessInfo.processInfo.environment
        if let p = env["LUDUS_ALBUM_PAGE"] {
            _route = State(initialValue: p == "prizes" ? .prizes : (AlbumData.page(p) != nil ? .page(p) : .home))
        }
        if let id = env["LUDUS_RECALL"], let c = AlbumData.card(id) {
            let polish = env["LUDUS_RECALL_POLISH"] != nil
            _recall = State(initialValue: RecallRequest(cards: [c], polish: polish, justBought: !polish,
                                                        gift: env["LUDUS_RECALL_GIFT"] != nil))
        }
        // LUDUS_ZOOM=<card id>: open with that card zoomed over the page (page at the top).
        if let id = env["LUDUS_ZOOM"], let c = AlbumData.card(id) { _zoom = State(initialValue: c) }
        #endif
    }

    var body: some View {
        ZStack {
            AlbumBackdrop()
            Group {
                switch route {
                case .home:
                    AlbumHome(book: book, onClose: onClose, open: go, recall: { recall = $0 })
                case .page(let id):
                    if let page = AlbumData.page(id) {
                        AlbumPageView(book: book, page: page, onBack: { go(.home) }, recall: { recall = $0 }, zoom: { zoom = $0 })
                    }
                case .prizes:
                    PrizeBoard(album: book, onClose: { go(.home) })
                }
            }
            .transition(.opacity)
            if let z = zoom {
                CardZoom(card: z, look: book.look(z.id)) { withAnimation(.easeOut(duration: 0.2)) { zoom = nil } }
                    .transition(.opacity)
                    .zIndex(2)
            }
            if let r = recall {
                RecallView(book: book, request: r) {
                    withAnimation(.easeOut(duration: 0.25)) { recall = nil }
                }
                .transition(.opacity)
                .zIndex(3)
            }
        }
        .statusBarHidden(true)
        .onAppear {
            book.refresh()
            // a laurel's gift not yet seen: the album opens on its reveal
            let gifts = book.pendingGifts
            if !gifts.isEmpty, recall == nil {
                book.giftsShown()
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.35) {
                    withAnimation(.easeOut(duration: 0.25)) { recall = RecallRequest(cards: gifts, gift: true) }
                }
            }
        }
        .onDisappear { AlbumVoice.stop() }
    }

    private func go(_ r: Route) {
        Sfx.play(.whoosh)
        AlbumVoice.stop()
        withAnimation(.easeOut(duration: 0.22)) { route = r }
    }
}

/// Cards to ask about: one to gild (often straight after buying it), or a polishing round of up to 5.
struct RecallRequest: Identifiable {
    let id = UUID()
    let cards: [AlbumCard]
    var polish = false
    var justBought = false
    var gift = false              // a laurel's gift: shown with its own fanfare before the question
}

// MARK: - Home

private struct AlbumHome: View {
    @ObservedObject var book: AlbumBook
    let onClose: () -> Void
    let open: (AlbumView.Route) -> Void
    let recall: (RecallRequest) -> Void
    @ObservedObject private var prizes = PrizeBook.shared

    private var title: String {
        if let n = LudusProfiles.shared.current?.name, !n.isEmpty { return n + "'s Album" }
        return "My Album"
    }

    var body: some View {
        GeometryReader { geo in
            let wide = geo.size.width > geo.size.height && geo.size.width >= 900
            VStack(spacing: 0) {
                AlbumHeader(title: title, subtitle: "Cards to collect and make gold", silver: book.denarii, onBack: onClose)
                if wide {
                    // A sideways iPad: the stall and what's waiting on the left, the pages on the right.
                    HStack(alignment: .top, spacing: 22) {
                        ScrollView(.vertical, showsIndicators: false) {
                            VStack(spacing: 18) {
                                MarketStall(book: book, recall: recall, cardWidth: min(150, (geo.size.width * 0.44 - 60) / 3))
                                if book.goal != nil { EconomyGoalView(dark: false) }
                                waiting
                                polish
                                Color.clear.frame(height: 20)
                            }
                            .padding(.top, 4)
                        }
                        .frame(width: geo.size.width * 0.44)
                        ScrollView(.vertical, showsIndicators: false) {
                            VStack(spacing: 18) {
                                pagesGrid(columns: 3)
                                HStack(spacing: 12) { wondersTile; prizesTile }.frame(height: 170)
                                Color.clear.frame(height: 20)
                            }
                            .padding(.top, 4)
                        }
                    }
                    .padding(.horizontal, 24)
                } else {
                    ScrollView(.vertical, showsIndicators: false) {
                        VStack(spacing: 18) {
                            MarketStall(book: book, recall: recall)
                            if book.goal != nil { EconomyGoalView(dark: false) }
                            waiting
                            polish
                            pagesGrid(columns: 2)
                            HStack(spacing: 12) {
                                wondersTile
                                prizesTile
                            }
                            .frame(height: 150)
                            Color.clear.frame(height: 24)
                        }
                        .padding(.horizontal, 16).padding(.top, 4)
                        .frame(maxWidth: 680).frame(maxWidth: .infinity)
                    }
                }
            }
        }
        .onAppear {
            prizes.reload()
            if !book.introHeard {
                book.heardIntro()
                AlbumVoice.say("This is your album! Hold a card at the market stall to buy it. Then answer its question to make it gold.")
            }
        }
    }

    /// Grey cards that can be answered now.
    @ViewBuilder private var waiting: some View {
        let ready = book.greyCards.filter { book.canTry($0.id) }
        if !ready.isEmpty {
            Button {
                recall(RecallRequest(cards: [ready[0]]))
            } label: {
                HStack(spacing: 12) {
                    ZStack {
                        ForEach(Array(ready.prefix(3).enumerated().reversed()), id: \.element.id) { i, c in
                            AlbumCardView(card: c, look: .grey, width: 38)
                                .rotationEffect(.degrees(Double(i) * 8 - 8)).offset(x: CGFloat(i) * 9)
                        }
                    }
                    .frame(width: 66, height: 58)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(ready.count == 1 ? "1 card is waiting to turn gold" : "\(ready.count) cards are waiting to turn gold")
                            .font(luCinzel(14, bold: true)).foregroundStyle(Fr.ink)
                        Text("Tap to answer its question").font(luGaramond(14, semibold: true)).foregroundStyle(Fr.ink.opacity(0.7))
                    }
                    Spacer(minLength: 0)
                    Image(systemName: "chevron.right").font(.system(size: 15, weight: .bold)).foregroundStyle(Fr.frame)
                }
                .padding(12)
                .background(RoundedRectangle(cornerRadius: 14).fill(Fr.parchment)
                    .overlay(RoundedRectangle(cornerRadius: 14).stroke(Fr.gold, lineWidth: 1.5)))
            }
            .buttonStyle(.plain)
        }
    }

    /// Tarnished cards: a gentle polishing round (5 at most), a few coins for it.
    @ViewBuilder private var polish: some View {
        let dull = book.tarnished
        if !dull.isEmpty {
            Button {
                recall(RecallRequest(cards: Array(dull.shuffled().prefix(5)), polish: true))
            } label: {
                HStack(spacing: 10) {
                    Image(systemName: "sparkles").font(.system(size: 22, weight: .bold)).foregroundStyle(Color(hex: 0xfff0a8))
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Polish \(min(5, dull.count)) card\(dull.count == 1 ? "" : "s")").font(luCinzel(15, bold: true)).foregroundStyle(Fr.parchment)
                        Text("Some gold has gone dull. One right answer makes it shine — 2 silver each.")
                            .font(luGaramond(13, semibold: true)).foregroundStyle(Fr.parchment.opacity(0.8))
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    Spacer(minLength: 0)
                }
                .padding(12)
                .background(RoundedRectangle(cornerRadius: 14).fill(Color(hex: 0x6a4c1e))
                    .overlay(RoundedRectangle(cornerRadius: 14).stroke(Fr.gold.opacity(0.7), lineWidth: 1)))
            }
            .buttonStyle(.plain)
        }
    }

    private func pagesGrid(columns: Int) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("PAGES").font(luCinzel(13, bold: true)).tracking(2).foregroundStyle(Fr.gold)
            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 12), count: columns), spacing: 12) {
                ForEach(AlbumData.silverPages) { p in
                    Button { open(.page(p.id)) } label: { PageTile(book: book, page: p) }
                        .buttonStyle(AlbumPress())
                }
            }
        }
    }

    private var wondersTile: some View {
        Button { if let w = AlbumData.wonders { open(.page(w.id)) } } label: {
            ZStack(alignment: .bottomLeading) {
                WondersHall(book: book, compact: true)
                LinearGradient(colors: [.clear, .black.opacity(0.7)], startPoint: .center, endPoint: .bottom)
                VStack(alignment: .leading, spacing: 2) {
                    Text("WONDERS").font(luCinzel(15, bold: true)).tracking(1).foregroundStyle(Color(hex: 0xffe9a8))
                    HStack(spacing: 4) {
                        Image("CoinGold").resizable().frame(width: 14, height: 14)
                        Text("Bought with gold · \(book.ownedCount("wonders"))/12").font(luGaramond(13, semibold: true))
                            .foregroundStyle(Fr.parchment.opacity(0.85))
                    }
                }
                .padding(10)
            }
            .clipShape(RoundedRectangle(cornerRadius: 12))
            .overlay(RoundedRectangle(cornerRadius: 12).stroke(Fr.gold, lineWidth: 2))
        }
        .buttonStyle(AlbumPress())
    }

    private var prizesTile: some View {
        Button { open(.prizes) } label: {
            ZStack(alignment: .bottomLeading) {
                LinearGradient(colors: [Color(hex: 0x5a2a1c), Color(hex: 0x2c1810)], startPoint: .top, endPoint: .bottom)
                Arca(glint: 0.6).frame(width: 84, height: 62).offset(x: 40, y: -42).frame(maxWidth: .infinity, maxHeight: .infinity)
                Text("🎁").font(.system(size: 30)).offset(x: -34, y: -50).frame(maxWidth: .infinity, maxHeight: .infinity)
                VStack(alignment: .leading, spacing: 2) {
                    Text("PRIZES").font(luCinzel(15, bold: true)).tracking(1).foregroundStyle(Color(hex: 0xffe9a8))
                    Text(prizes.prizes.isEmpty ? "Ask a grown-up" : "\(prizes.prizes.count) to choose from")
                        .font(luGaramond(13, semibold: true)).foregroundStyle(Fr.parchment.opacity(0.85))
                }
                .padding(10)
            }
            .clipShape(RoundedRectangle(cornerRadius: 12))
            .overlay(RoundedRectangle(cornerRadius: 12).stroke(Fr.gold, lineWidth: 2))
            .overlay(alignment: .topTrailing) {
                if !prizes.pending.isEmpty {
                    Text("\(prizes.pending.count)").font(.system(size: 13, weight: .heavy)).foregroundStyle(.white)
                        .frame(minWidth: 22, minHeight: 22).background(Circle().fill(Color(hex: 0xc0392b)))
                        .offset(x: 6, y: -6)
                }
            }
        }
        .buttonStyle(AlbumPress())
    }
}

struct AlbumPress: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label.scaleEffect(configuration.isPressed ? 0.96 : 1)
            .animation(.easeOut(duration: 0.12), value: configuration.isPressed)
    }
}

// MARK: - A page's tile on the home grid (its cover, its progress)

private struct PageTile: View {
    @ObservedObject var book: AlbumBook
    let page: AlbumPage
    var body: some View {
        let n = AlbumData.cards(on: page.id).count
        let gilded = book.gildedCount(page.id), owned = book.ownedCount(page.id)
        VStack(spacing: 0) {
            // the room drawn full-width (its own 400 × 450 shape), cropped to the furnished lower part
            GeometryReader { g in
                PageCover(page: page, gilded: gilded, total: n)
                    .environment(\.coverStill, true)
                    .frame(width: g.size.width, height: g.size.width * 450 / 400)
                    .frame(width: g.size.width, height: g.size.height, alignment: .bottom)
            }
            .frame(height: 150)
            .clipped()
                .allowsHitTesting(false)
            VStack(alignment: .leading, spacing: 6) {
                Text(page.title).font(luCinzel(14, bold: true)).foregroundStyle(Fr.ink).lineLimit(1).minimumScaleFactor(0.7)
                    .padding(.leading, 38)
                CardStrip(book: book, page: page.id)
            }
            .padding(.horizontal, 9).padding(.top, 7).padding(.bottom, 9)
            .background(Fr.parchment)
            .overlay(alignment: .topLeading) {
                // the world's seal from the map, riding on the seam between room and parchment
                if let key = page.place?.key {
                    Image("Seal" + key).resizable().scaledToFit().frame(width: 42, height: 42)
                        .shadow(color: .black.opacity(0.35), radius: 2, y: 1)
                        .offset(x: 2, y: -18)
                }
            }
        }
        .clipShape(RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).stroke(Fr.gold.opacity(gilded == n ? 1 : 0.6), lineWidth: gilded == n ? 2.5 : 1.5))
        .overlay(alignment: .topTrailing) {
            if gilded == n {
                Image(systemName: "checkmark.seal.fill").font(.system(size: 22)).foregroundStyle(Fr.gold)
                    .background(Circle().fill(Fr.frameDeep).padding(3)).padding(6)
            }
        }
        .shadow(color: .black.opacity(0.3), radius: 5, y: 3)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(page.title): \(gilded) gold cards, \(owned - gilded) gray, of \(n)")
    }
}

/// A page's progress as a picture: one tiny card per slot — gold, silver (bought, still to answer) or
/// an empty outline — in two rows of twelve.
struct CardStrip: View {
    @ObservedObject var book: AlbumBook
    let page: String
    var body: some View {
        let cards = AlbumData.cards(on: page)
        let looks = cards.map { book.look($0.id) }
        // gold first, then silver, then the empty slots: it reads as a filling bar
        let order: [CardLook] = looks.filter { $0 == .gold || $0 == .tarnished } + looks.filter { $0 == .grey } + looks.filter { $0 == .empty }
        let perRow = (order.count + 1) / 2
        GeometryReader { g in
            let gap: CGFloat = 2
            let w = min((g.size.width - gap * CGFloat(perRow - 1)) / CGFloat(max(1, perRow)), (g.size.height - 3) / 2 / 1.35)
            VStack(alignment: .leading, spacing: 3) {
                ForEach(0..<2, id: \.self) { row in
                    HStack(spacing: gap) {
                        ForEach(0..<perRow, id: \.self) { i in
                            let k = row * perRow + i
                            if k < order.count { mini(order[k]).frame(width: w, height: w * 1.35) }
                        }
                    }
                }
            }
        }
        .frame(height: 34)
    }

    @ViewBuilder private func mini(_ l: CardLook) -> some View {
        let r: CGFloat = 1.8
        switch l {
        case .gold, .tarnished:
            RoundedRectangle(cornerRadius: r).fill(LinearGradient(colors: [Color(hex: 0xfff0b0), Color(hex: 0xe6b43c), Color(hex: 0xb07a1c)],
                                                                  startPoint: .topLeading, endPoint: .bottomTrailing))
                .overlay(RoundedRectangle(cornerRadius: r).stroke(Color(hex: 0x8a5a14), lineWidth: 0.6))
        case .grey, .fresh:
            RoundedRectangle(cornerRadius: r).fill(LinearGradient(colors: [Color(hex: 0xf4f5f7), Color(hex: 0x9aa0a8)],
                                                                  startPoint: .topLeading, endPoint: .bottomTrailing))
                .overlay(RoundedRectangle(cornerRadius: r).stroke(Color(hex: 0x5a6068), lineWidth: 0.6))
        case .empty:
            RoundedRectangle(cornerRadius: r).strokeBorder(Fr.ink.opacity(0.3), style: StrokeStyle(lineWidth: 0.8, dash: [2, 1.5]))
        }
    }
}

/// A page's cover: its room with a share of the furnishings (by gilded cards), or the Wonders hall.
struct PageCover: View {
    let page: AlbumPage
    let gilded: Int
    let total: Int
    var state: WingState? = nil
    var body: some View {
        if page.gold {
            WondersHall(book: nil, compact: false)
        } else if let wing = page.wing {
            let f = Double(gilded) / Double(max(1, total))
            let s = state.map { WingState(owned: wing.furnished(f), justBought: $0.justBought, poke: $0.poke, onTap: $0.onTap) }
                ?? WingState(owned: wing.furnished(f))
            wingRoom(wing, s, gilded: gilded >= total && total > 0)
        }
    }
}

/// The Wonders page cover: twelve silhouettes on a night skyline — gold once that wonder is yours.
struct WondersHall: View {
    var book: AlbumBook?
    var compact = false
    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            let cards = AlbumData.cards(on: "wonders")
            ZStack(alignment: .bottom) {
                LinearGradient(colors: [Color(hex: 0x120c2e), Color(hex: 0x2c2160), Color(hex: 0x6a3f5a)], startPoint: .top, endPoint: .bottom)
                ForEach(0..<24, id: \.self) { i in
                    Circle().fill(Color.white.opacity(0.5 + 0.5 * Double((i * 37) % 7) / 7))
                        .frame(width: 2, height: 2)
                        .position(x: w * CGFloat((i * 53) % 97) / 97, y: h * 0.55 * CGFloat((i * 29) % 89) / 89)
                }
                if !compact {
                    Text("MIRACULA").font(luCinzel(w * 0.06, bold: true)).tracking(4).foregroundStyle(Color(hex: 0xffe9a8).opacity(0.85))
                        .position(x: w / 2, y: h * 0.14)
                }
                // two rows of six along the horizon
                ForEach(Array(cards.enumerated()), id: \.element.id) { i, c in
                    let row = i / 6, col = i % 6
                    let size = w / (compact ? 5.2 : 5.6)
                    let have = book.map { [.gold, .tarnished].contains($0.look(c.id)) } ?? false
                    let owned = book?.owns(c.id) ?? false
                    WonderArt(kind: String(c.art.dropFirst(2)), dark: !have)
                        .opacity(have ? 1 : (owned ? 0.75 : 0.9))
                        .frame(width: size, height: size)
                        .position(x: w * (CGFloat(col) + 0.5 + (row == 1 ? 0 : 0)) / 6,
                                  y: h - size * (row == 0 ? (compact ? 1.25 : 1.5) : 0.55))
                }
                Rectangle().fill(Color(hex: 0x0c0820)).frame(height: h * 0.04)
            }
        }
    }
}

// MARK: - The market stall

private struct MarketStall: View {
    @ObservedObject var book: AlbumBook
    let recall: (RecallRequest) -> Void
    var cardWidth: CGFloat = 104
    @State private var wanting: String?
    @State private var popped: String?

    var body: some View {
        VStack(spacing: 0) {
            Awning().frame(height: 30)
            VStack(spacing: 10) {
                HStack(alignment: .top, spacing: 10) {
                    ForEach(book.save.stall, id: \.self) { id in
                        if let c = AlbumData.card(id) { slot(c).frame(maxWidth: .infinity) }
                    }
                    if book.save.stall.isEmpty {
                        Text("You have every card! New pages are coming.").font(luGaramond(16, semibold: true))
                            .foregroundStyle(Fr.parchment).frame(maxWidth: .infinity).padding(.vertical, 30)
                    }
                }
                wantRow
                Text("Hold a card to buy it · new cards after every game")
                    .font(luGaramond(14, semibold: true)).foregroundStyle(Fr.parchment.opacity(0.8))
            }
            .padding(.horizontal, 10).padding(.top, 14).padding(.bottom, 12)
            .background(
                LinearGradient(colors: [Color(hex: 0x6e4a2c), Color(hex: 0x4a2f1a)], startPoint: .top, endPoint: .bottom)
                    .overlay(VStack(spacing: 0) {
                        Spacer()
                        Rectangle().fill(Color(hex: 0x8a5e36)).frame(height: 10)
                        Rectangle().fill(Color.black.opacity(0.25)).frame(height: 3)
                    })
            )
            .clipShape(UnevenRoundedRectangle(topLeadingRadius: 0, bottomLeadingRadius: 12, bottomTrailingRadius: 12, topTrailingRadius: 0))
        }
        .shadow(color: .black.opacity(0.35), radius: 8, y: 4)
        #if DEBUG
        // LUDUS_STALL_WANT=1: the first card out of reach shows its "save for this" bubble (screenshots).
        .onAppear {
            if ProcessInfo.processInfo.environment["LUDUS_STALL_WANT"] != nil {
                wanting = book.stallCards.first { !book.canAfford($0) }?.id
            }
        }
        #endif
    }

    private func slot(_ c: AlbumCard) -> some View {
        let sold = book.owns(c.id)
        let afford = book.canAfford(c)
        let saving = book.goal == c.id
        return VStack(spacing: 8) {
            HoldToAct(enabled: afford && !sold, onTap: { tap(c, sold: sold) }, onHold: { buy(c) }) { prog in
                VStack(spacing: 8) {
                    AlbumCardView(card: c, look: sold ? .grey : .fresh, width: cardWidth, saving: saving && !sold, sold: sold)
                        .scaleEffect(popped == c.id ? 1.12 : 1)
                        .overlay {
                            if popped == c.id { SparkleBurst().allowsHitTesting(false) }
                        }
                    if !sold { PriceTag(amount: c.price, afford: afford, progress: prog) }
                    else { Text("Yours!").font(luCinzel(14, bold: true)).foregroundStyle(Color(hex: 0xffe9a8)).frame(height: 34) }
                }
            }
        }
    }

    /// Under the stall: the card the child wants but can't afford yet, and "Save for this".
    @ViewBuilder private var wantRow: some View {
        if let id = wanting, let c = AlbumData.card(id), !book.owns(id), !book.canAfford(c) {
            VStack(spacing: 6) {
                Text(c.name).font(luCinzel(14, bold: true)).foregroundStyle(Color(hex: 0xffe9a8))
                SaveForThis(saving: book.goal == c.id, need: book.need(c)) {
                    withAnimation(.spring(response: 0.3, dampingFraction: 0.7)) { book.setGoal(c.id) }
                    Sfx.play(.sparkle)
                    AlbumVoice.say("Saving for \(c.name)! You'll see how close you are after every game.")
                }
            }
            .transition(.scale(scale: 0.85).combined(with: .opacity))
        }
    }

    private func tap(_ c: AlbumCard, sold: Bool) {
        if sold {
            if book.look(c.id) == .grey, book.canTry(c.id) { recall(RecallRequest(cards: [c])) }
            else { AlbumVoice.say("\(c.name). It's yours!") }
            return
        }
        withAnimation(.spring(response: 0.3, dampingFraction: 0.6)) { popped = c.id }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.25) { withAnimation { if popped == c.id { popped = nil } } }
        if book.canAfford(c) {
            wanting = nil
            AlbumVoice.say("\(c.name). \(LudusEconomy.silver(c.price)). Hold the card to buy it.")
        } else {
            withAnimation(.spring(response: 0.3, dampingFraction: 0.75)) { wanting = c.id }
            let n = book.need(c)
            AlbumVoice.say(book.goal == c.id
                ? "\(c.name). You're saving for it: \(LudusEconomy.silver(n)) to go!"
                : "\(c.name). You need \(LudusEconomy.silver(n)) more. Want to save for it?")
        }
    }

    private func buy(_ c: AlbumCard) {
        guard book.buy(c) else { return }
        Sfx.play(.coin); Haptics.success()
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.15) { Sfx.play(.sparkle) }
        withAnimation(.spring(response: 0.35, dampingFraction: 0.55)) { popped = c.id; wanting = nil }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.7) {
            popped = nil
            recall(RecallRequest(cards: [c], justBought: true))
        }
    }
}

/// The stall's striped awning with a scalloped edge.
private struct Awning: View {
    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            let n = max(6, Int(w / 34))
            let sw = w / CGFloat(n)
            ZStack(alignment: .top) {
                HStack(spacing: 0) {
                    ForEach(0..<n, id: \.self) { i in
                        Rectangle().fill(i % 2 == 0 ? Color(hex: 0xb8382a) : Color(hex: 0xf3e3bf))
                    }
                }
                .frame(height: h * 0.62)
                HStack(spacing: 0) {
                    ForEach(0..<n, id: \.self) { i in
                        Circle().fill(i % 2 == 0 ? Color(hex: 0xb8382a) : Color(hex: 0xf3e3bf))
                            .frame(width: sw, height: sw).frame(height: h * 0.76, alignment: .bottom)
                    }
                }
                .clipped()
                .offset(y: h * 0.24)
                Rectangle().fill(Color(hex: 0x5e3a1e)).frame(height: 5)
                Text("MERCATUS · MARKET STALL").font(luCinzel(11, bold: true)).tracking(1.6).foregroundStyle(Color(hex: 0x5e3a1e))
                    .padding(.horizontal, 10).padding(.vertical, 2)
                    .background(Capsule().fill(Color(hex: 0xf3e3bf)).overlay(Capsule().stroke(Color(hex: 0x5e3a1e), lineWidth: 1.5)))
                    .offset(y: h * 0.08)
            }
        }
    }
}

// MARK: - A page

private struct AlbumPageView: View {
    @ObservedObject var book: AlbumBook
    let page: AlbumPage
    let onBack: () -> Void
    let recall: (RecallRequest) -> Void
    let zoom: (AlbumCard) -> Void
    @State private var poke: String?
    @State private var gridW: CGFloat = 358

    var body: some View {
        let cards = AlbumData.cards(on: page.id)
        let gilded = book.gildedCount(page.id)
        GeometryReader { geo in
            let wide = geo.size.width > geo.size.height && geo.size.width >= 900
            VStack(spacing: 0) {
                AlbumHeader(title: page.title, subtitle: page.gold ? "Bought with gold" : "\(gilded) of \(cards.count) cards gold",
                            sealKey: page.place?.key,
                            silver: page.gold ? nil : book.denarii, gold: page.gold ? book.aurei : nil, onBack: onBack)
                if wide {
                    // A sideways iPad: the room large on the left, the cards beside it.
                    HStack(alignment: .top, spacing: 24) {
                        cover(gilded: gilded, total: cards.count, height: min(geo.size.height - 150, (geo.size.width * 0.42) * 450 / 400))
                            .frame(width: geo.size.width * 0.42)
                        ScrollView(.vertical, showsIndicators: false) {
                            grid(cards, cols: 5).padding(.top, 4)
                            Color.clear.frame(height: 30)
                        }
                    }
                    .padding(.horizontal, 24)
                } else {
                    ScrollView(.vertical, showsIndicators: false) {
                        VStack(spacing: 14) {
                            cover(gilded: gilded, total: cards.count, height: 270)
                            grid(cards, cols: gridW > 520 ? 5 : 3)
                            Color.clear.frame(height: 30)
                        }
                        .padding(.horizontal, 16).padding(.top, 4)
                        .frame(maxWidth: 680).frame(maxWidth: .infinity)
                    }
                }
            }
        }
        .onAppear {
            AlbumVoice.say(page.gold ? "Wonders of the World. These cards cost gold coins, from laurels."
                                     : "\(page.title). \(gilded) of \(cards.count) cards are gold.")
        }
    }

    private func grid(_ cards: [AlbumCard], cols: Int) -> some View {
        let gap: CGFloat = 12
        let cw = floor((gridW - gap * CGFloat(cols - 1)) / CGFloat(cols))
        return LazyVGrid(columns: Array(repeating: GridItem(.fixed(max(40, cw)), spacing: gap), count: cols), spacing: 16) {
            ForEach(cards) { c in cell(c, width: max(40, cw)) }
        }
        .frame(maxWidth: .infinity)
        .background(GeometryReader { g in
            Color.clear.onAppear { gridW = g.size.width }.onChange(of: g.size.width) { gridW = $0 }
        })
    }

    private func cover(gilded: Int, total: Int, height: CGFloat) -> some View {
        let wing = page.wing
        let shown = wing.map { $0.furnished(Double(gilded) / Double(max(1, total))).count } ?? 0
        let all = wing?.furnishings.count ?? 0
        return VStack(spacing: 6) {
            PageCover(page: page, gilded: gilded, total: total,
                      state: WingState(owned: [], poke: poke, onTap: { id in
                          guard let item = wing?.furnishings.first(where: { $0.id == id }) else { return }
                          Sfx.play(.tick)
                          withAnimation(.spring(response: 0.25, dampingFraction: 0.5)) { poke = id }
                          DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) { if poke == id { poke = nil } }
                          AlbumVoice.say("\(item.name). \(item.blurb)")
                      }))
                .frame(height: height)
                .albumFrame()
            if !page.gold {
                Text(gilded >= total ? "Page complete — the room is gilded!"
                     : (shown == 0 ? "Gild cards on this page to furnish the room."
                        : "\(shown) of \(all) things in the room · gild more cards to fill it"))
                    .font(luGaramond(14, semibold: true)).foregroundStyle(Fr.parchment.opacity(0.8))
            }
        }
    }

    @ViewBuilder private func cell(_ c: AlbumCard, width: CGFloat) -> some View {
        let look = book.look(c.id)
        if look == .empty {
            if c.gold {
                HoldToAct(enabled: book.canAfford(c), onTap: {
                    AlbumVoice.say(book.canAfford(c) ? "\(c.name). \(LudusEconomy.gold(c.price)). Hold to buy it."
                                   : "\(c.name). It costs \(LudusEconomy.gold(c.price)). Gold comes from laurels in the games.")
                }, onHold: {
                    if book.buy(c) {
                        Sfx.play(.coin); Haptics.success(); Sfx.play(.sparkle)
                        recall(RecallRequest(cards: [c], justBought: true))
                    }
                }) { prog in
                    VStack(spacing: 6) {
                        EmptySlotView(card: c, width: width, showArt: true)
                        PriceTag(amount: c.price, gold: true, afford: book.canAfford(c), progress: prog).scaleEffect(0.85)
                    }
                }
            } else {
                EmptySlotView(card: c, width: width)
                    .onTapGesture {
                        Sfx.play(.tick)
                        AlbumVoice.say(book.save.stall.contains(c.id) ? "This card is at the market stall right now!"
                                       : "This space is waiting for a card. Look for it at the market stall — new cards come after every game.")
                    }
            }
        } else {
            VStack(spacing: 0) {
                AlbumCardView(card: c, look: look, width: width)
                    .overlay(alignment: .bottom) {
                        if look == .grey && !book.canTry(c.id) {
                            Image(systemName: "hourglass").font(.system(size: width * 0.16, weight: .bold))
                                .foregroundStyle(.white).padding(5).background(Circle().fill(Color.black.opacity(0.55)))
                                .offset(y: width * 0.1)
                        }
                    }
                if c.gold { Color.clear.frame(height: 44) }
            }
            .onTapGesture { tapOwned(c, look) }
        }
    }

    private func tapOwned(_ c: AlbumCard, _ look: CardLook) {
        Sfx.play(.tick)
        switch look {
        case .grey:
            if book.canTry(c.id) { recall(RecallRequest(cards: [c])) }
            else { AlbumVoice.say("\(c.name). Play a game, then try this one again!") }
        case .tarnished: recall(RecallRequest(cards: [c], polish: true))
        default: withAnimation(.spring(response: 0.35, dampingFraction: 0.8)) { zoom(c) }
        }
    }
}

// MARK: - A gold card, up close

private struct CardZoom: View {
    let card: AlbumCard
    let look: CardLook
    let onClose: () -> Void
    @State private var shown = false
    var body: some View {
        ZStack {
            Color.black.opacity(0.75).ignoresSafeArea().onTapGesture(perform: onClose)
            VStack(spacing: 18) {
                AlbumCardView(card: card, look: look, width: 220)
                    .rotation3DEffect(.degrees(shown ? 0 : 70), axis: (x: 0, y: 1, z: 0))
                Text(card.fact).font(luGaramond(20, semibold: true)).foregroundStyle(Fr.parchment)
                    .multilineTextAlignment(.center).padding(.horizontal, 30)
                    .fixedSize(horizontal: false, vertical: true)
                HStack(spacing: 14) {
                    Button { AlbumVoice.say("\(card.name). \(card.fact)") } label: {
                        Image(systemName: "speaker.wave.2.fill").font(.system(size: 20, weight: .bold)).foregroundStyle(Fr.gold)
                            .frame(width: 50, height: 50).background(Circle().fill(Fr.frame))
                    }
                    Button(action: onClose) {
                        Text("Done").font(luCinzel(16, bold: true)).foregroundStyle(Fr.frameDeep)
                            .padding(.horizontal, 30).frame(height: 50).background(Capsule().fill(Fr.gold))
                    }
                }
                .buttonStyle(.plain)
            }
            .frame(maxWidth: 520)
            // Centred on the whole screen, not the safe area (the Dynamic Island would push it down).
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .ignoresSafeArea()
        }
        .onAppear {
            withAnimation(.spring(response: 0.45, dampingFraction: 0.7)) { shown = true }
            AlbumVoice.say("\(card.name). \(card.fact)")
        }
    }
}

/// A ring of sparks (a purchase, a card turning gold).
struct SparkleBurst: View {
    @State private var go = false
    var body: some View {
        ZStack {
            ForEach(0..<10, id: \.self) { i in
                let a = Double(i) / 10 * 2 * .pi
                Image(systemName: "sparkle").font(.system(size: 14, weight: .bold))
                    .foregroundStyle(Color(hex: 0xffe07a))
                    .offset(x: go ? CGFloat(cos(a)) * 80 : 0, y: go ? CGFloat(sin(a)) * 80 : 0)
                    .opacity(go ? 0 : 1)
                    .scaleEffect(go ? 0.6 : 1.3)
            }
        }
        .onAppear { withAnimation(.easeOut(duration: 0.8)) { go = true } }
    }
}

// MARK: - "Your villa became an album" (once, after the update; shown on the home map)

struct AlbumWelcomeCard: View {
    let onOpen: () -> Void
    let onClose: () -> Void
    var body: some View {
        ZStack {
            Color.black.opacity(0.6).ignoresSafeArea()
            VStack(spacing: 14) {
                HStack(spacing: -16) {
                    ForEach(["geo_italy", "sci_saturn", "mus_lyre"], id: \.self) { id in
                        if let c = AlbumData.card(id) {
                            AlbumCardView(card: c, look: .gold, width: 74)
                                .rotationEffect(.degrees(id == "geo_italy" ? -10 : (id == "mus_lyre" ? 10 : 0)))
                        }
                    }
                }
                Text("Your villa became an album!").font(luCinzel(21, bold: true)).foregroundStyle(Fr.ink)
                    .multilineTextAlignment(.center)
                Text("Buy picture cards with your coins, answer their questions to make them gold, and watch each room fill up. You have at least \(Album.starterPurse) silver coins to start, and every game you've won gave you its card!")
                    .font(luGaramond(17, semibold: true)).foregroundStyle(Fr.ink.opacity(0.85))
                    .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                Button(action: onOpen) {
                    Text("OPEN MY ALBUM").font(luCinzel(16, bold: true)).tracking(1).foregroundStyle(Fr.parchment)
                        .padding(.horizontal, 26).frame(height: 50).background(Capsule().fill(Fr.frame))
                        .overlay(Capsule().stroke(Fr.gold, lineWidth: 1.5))
                }
                .buttonStyle(.plain)
                Button("Later", action: onClose).font(luGaramond(16, semibold: true)).foregroundStyle(Fr.ink.opacity(0.6))
            }
            .padding(22)
            .frame(maxWidth: 360)
            .background(RoundedRectangle(cornerRadius: 20).fill(Fr.parchment)
                .overlay(RoundedRectangle(cornerRadius: 20).stroke(Fr.gold, lineWidth: 2)))
            .padding(24)
        }
        .onAppear {
            AlbumVoice.say("Your villa became an album! Buy picture cards with your coins, and answer their questions to make them gold.")
        }
    }
}
