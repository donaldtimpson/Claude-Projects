import SwiftUI

// MARK: - Prizes — real rewards a grown-up sets, paid for in silver or gold
//
// A grown-up writes the prizes ("Pick tonight's dinner", "20 minutes extra play") and prices each in
// silver (everyday prizes — silver comes from every right answer) or gold (big ones — gold comes only
// from laurels). ONE list for the whole family; a claim carries the player who made it. The child
// holds the price to claim (a tap only says what it costs), the coins are spent, and the claim waits on
// the board — "Show a grown-up!" — until a grown-up marks it given (or refunds it).
//
// Grown-up mode sits behind a 4-digit PIN. Setting the FIRST PIN takes a 3-second hold and a "I'm a
// grown-up" step. A forgotten PIN is reset from the iPad's Settings app (Settings → Ludus → "Reset
// prizes PIN"; `GrownUpPIN.honourSettingsReset` runs at launch and on every return to the app) —
// never by a sum or the device passcode, which the children know.
//
// Saved family-wide in `LudusProfiles.root`: `ludus_family_prizes`, `ludus_family_claims` (JSON).

struct FamilyPrize: Codable, Identifiable, Hashable {
    var id = UUID().uuidString
    var name: String
    var emoji: String
    var cost: Int
    var silver: Bool? = nil        // nil/false = gold aurei
    var isSilver: Bool { silver ?? false }
    var coinImage: String { isSilver ? "CoinSilver" : "CoinGold" }
    var coinWords: String { isSilver ? LudusEconomy.silver(cost) : LudusEconomy.gold(cost) }
}

struct PrizeClaim: Codable, Identifiable, Hashable {
    var id = UUID().uuidString
    let name: String
    let emoji: String
    let date: Date
    var given = false
    var player: String? = nil          // LudusProfile id
    var playerName: String? = nil
    var cost: Int? = nil
    var silver: Bool? = nil
    var refunded: Bool? = nil
}

@MainActor
final class PrizeBook: ObservableObject {
    static let shared = PrizeBook()
    @Published private(set) var prizes: [FamilyPrize] = []
    @Published private(set) var claims: [PrizeClaim] = []

    nonisolated static let prizesKey = "ludus_family_prizes"
    nonisolated static let claimsKey = "ludus_family_claims"
    private var store: UserDefaults { LudusProfiles.root }

    /// Loaded at once, so the game-over goal can show a prize before the Album has been opened.
    private init() { reload() }

    /// Ideas a grown-up can add with one tap. Silver prices assume ~250–400 silver a day of play
    /// (`LudusEconomy.silverPerDay`): the everyday ones cost about a day.
    static let suggestions: [FamilyPrize] = [
        .init(name: "20 minutes extra play", emoji: "⏰", cost: 250, silver: true),
        .init(name: "Pick tonight's dinner", emoji: "🍝", cost: 350, silver: true),
        .init(name: "Stay up 15 minutes later", emoji: "🌙", cost: 350, silver: true),
        .init(name: "A special treat", emoji: "🍦", cost: 450, silver: true),
        .init(name: "Choose the family movie", emoji: "🎬", cost: 5),
        .init(name: "Skip one chore", emoji: "🧹", cost: 6),
        .init(name: "A trip to the park", emoji: "🛝", cost: 8),
        .init(name: "A new book", emoji: "📕", cost: 15),
    ]

    func reload() {
        #if DEBUG
        // LUDUS_PRIZES_DEMO: four suggested prizes and one claim waiting (for screenshots).
        if !didDemo, ProcessInfo.processInfo.environment["LUDUS_PRIZES_DEMO"] != nil {
            didDemo = true
            prizes = Array(Self.suggestions.prefix(3)) + [Self.suggestions[6]]
            claims = [PrizeClaim(name: "A trip to the park", emoji: "🛝", date: Date(), player: LudusProfiles.shared.currentID,
                                 playerName: LudusProfiles.shared.current?.name, cost: 8, silver: false)]
            save(); return
        }
        #endif
        prizes = Self.decode(store, Self.prizesKey) ?? []
        claims = Self.decode(store, Self.claimsKey) ?? []
    }
    #if DEBUG
    private var didDemo = false
    #endif

    /// Claims still waiting for a grown-up (every player's).
    var pending: [PrizeClaim] { claims.filter { !$0.given && $0.refunded != true } }

    func add(_ p: FamilyPrize) { prizes.append(FamilyPrize(name: p.name, emoji: p.emoji, cost: p.cost, silver: p.silver)); save() }
    func update(_ p: FamilyPrize) { if let i = prizes.firstIndex(where: { $0.id == p.id }) { prizes[i] = p; save() } }
    func remove(_ p: FamilyPrize) { prizes.removeAll { $0.id == p.id }; save() }

    func canAfford(_ p: FamilyPrize) -> Bool { p.isSilver ? LudusStore.denarii >= p.cost : LudusEconomy.aurei >= p.cost }
    func need(_ p: FamilyPrize) -> Int { max(0, p.cost - (p.isSilver ? LudusStore.denarii : LudusEconomy.aurei)) }

    /// The current player spends the coins; the claim goes on the board. False if they can't afford it.
    func claim(_ p: FamilyPrize) -> Bool {
        guard canAfford(p) else { return false }
        if p.isSilver { LudusEconomy.spendDenarii(p.cost) } else { LudusEconomy.spendAurei(p.cost) }
        let who = LudusProfiles.shared
        claims.append(PrizeClaim(name: p.name, emoji: p.emoji, date: Date(), player: who.currentID,
                                 playerName: who.current?.name, cost: p.cost, silver: p.isSilver))
        save()
        return true
    }

    func markGiven(_ c: PrizeClaim) {
        if let i = claims.firstIndex(where: { $0.id == c.id }) { claims[i].given = true; save() }
    }

    /// Whether the player who made a claim still exists (a removed player's save is gone: no refunds).
    func canRefund(_ c: PrizeClaim) -> Bool {
        guard c.cost != nil else { return false }
        let id = c.player ?? LudusProfiles.firstID
        let all = LudusProfiles.shared.all
        return all.isEmpty ? id == LudusProfiles.firstID : all.contains { $0.id == id }
    }

    /// Gives the coins back to whoever claimed it and takes it off the board.
    func refund(_ c: PrizeClaim) {
        guard canRefund(c), let i = claims.firstIndex(where: { $0.id == c.id }), claims[i].refunded != true else { return }
        if let cost = c.cost {
            let d = LudusProfiles.defaults(for: c.player ?? LudusProfiles.firstID)
            if c.silver == true {
                d.set(d.integer(forKey: LudusStore.denariiKey) + cost, forKey: LudusStore.denariiKey)
            } else {
                d.set(d.integer(forKey: LudusEconomy.spentAureiKey) - cost, forKey: LudusEconomy.spentAureiKey)
            }
        }
        claims[i].refunded = true
        save()
    }

    private func save() {
        store.set(try? JSONEncoder().encode(prizes), forKey: Self.prizesKey)
        // keep every claim still waiting, and only the latest 60 settled ones
        let settled = claims.filter { $0.given || $0.refunded == true }.suffix(60)
        claims = claims.filter { (!$0.given && $0.refunded != true) || settled.contains($0) }
        store.set(try? JSONEncoder().encode(claims), forKey: Self.claimsKey)
        objectWillChange.send()
    }

    nonisolated private static func decode<T: Decodable>(_ d: UserDefaults, _ key: String) -> T? {
        d.data(forKey: key).flatMap { try? JSONDecoder().decode(T.self, from: $0) }
    }

    // MARK: Migration: one player's old list (`ludus_prizes`, `ludus_prize_claims`) joins the family's

    private struct LegacyPrize: Decodable { var name: String; var emoji: String; var cost: Int; var silver: Bool? }
    private struct LegacyClaim: Decodable { var name: String; var emoji: String; var date: Date; var given: Bool }

    nonisolated static func mergeLegacy(from d: UserDefaults, playerID: String) {
        let root = LudusProfiles.root
        var prizes: [FamilyPrize] = decode(root, prizesKey) ?? []
        var claims: [PrizeClaim] = decode(root, claimsKey) ?? []
        let old: [LegacyPrize] = decode(d, "ludus_prizes") ?? []
        let oldClaims: [LegacyClaim] = decode(d, "ludus_prize_claims") ?? []
        guard !old.isEmpty || !oldClaims.isEmpty else { return }
        for p in old where !prizes.contains(where: { $0.name == p.name && $0.isSilver == (p.silver ?? false) }) {
            prizes.append(FamilyPrize(name: p.name, emoji: p.emoji, cost: p.cost, silver: p.silver))
        }
        for c in oldClaims {
            claims.append(PrizeClaim(name: c.name, emoji: c.emoji, date: c.date, given: c.given, player: playerID))
        }
        root.set(try? JSONEncoder().encode(prizes), forKey: prizesKey)
        root.set(try? JSONEncoder().encode(claims), forKey: claimsKey)
        d.removeObject(forKey: "ludus_prizes"); d.removeObject(forKey: "ludus_prize_claims")
    }
}

// MARK: - The prize page of the Album

// DEBUG LUDUS_GROWNUP=confirm|pin|manage opens grown-up mode at that step (screenshots; with
// LUDUS_ALBUM_PAGE=prizes).
#if DEBUG
private let debugGrownUp = ProcessInfo.processInfo.environment["LUDUS_GROWNUP"]
#else
private let debugGrownUp: String? = nil
#endif

struct PrizeBoard: View {
    @ObservedObject var album: AlbumBook
    let onClose: () -> Void
    @ObservedObject private var book = PrizeBook.shared
    @State private var manage = debugGrownUp != nil
    @State private var wanting: String?        // a prize the child can't afford yet: "save for this?"

    var body: some View {
        GeometryReader { geo in
            let wide = geo.size.width > geo.size.height && geo.size.width >= 900
            VStack(spacing: 0) {
                AlbumHeader(title: "Prizes", subtitle: "Praemia", silver: album.denarii, gold: album.aurei, onBack: onClose)
                if wide {
                    // A sideways iPad: the prize hall large on the left, the list beside it.
                    HStack(alignment: .top, spacing: 24) {
                        VStack(spacing: 14) {
                            if let when = GrownUpPIN.resetNotice { PINResetNotice(date: when) }
                            hall.frame(height: min(geo.size.height - 220, geo.size.width * 0.42 * 0.8)).albumFrame()
                            GrownUpHold { manage = true }
                        }
                        .frame(width: geo.size.width * 0.42)
                        ScrollView(.vertical, showsIndicators: false) {
                            list.padding(.top, 4).padding(.bottom, 30)
                        }
                    }
                    .padding(.horizontal, 24).padding(.top, 6)
                } else {
                    ScrollView(.vertical, showsIndicators: false) {
                        VStack(spacing: 14) {
                            if let when = GrownUpPIN.resetNotice { PINResetNotice(date: when) }
                            hall.frame(height: 250).albumFrame()
                            list
                            GrownUpHold { manage = true }.padding(.top, 6).padding(.bottom, 30)
                        }
                        .padding(.horizontal, 16).padding(.top, 6)
                        .frame(maxWidth: 640).frame(maxWidth: .infinity)
                    }
                }
            }
        }
        .onAppear { book.reload() }
        .sheet(isPresented: $manage, onDismiss: { book.reload(); album.refresh() }) { GrownUpGate { PrizeManager() } }
    }

    @ViewBuilder private var list: some View {
        VStack(spacing: 14) {
                    if book.prizes.isEmpty {
                        VStack(spacing: 6) {
                            Text("🎁").font(.system(size: 40))
                            Text("No prizes yet. Ask a grown-up to add some!")
                                .font(luGaramond(19, semibold: true)).foregroundStyle(Fr.parchment).multilineTextAlignment(.center)
                            Text("Grown-ups: hold the Grown-ups button for three seconds.")
                                .font(luGaramond(14)).foregroundStyle(Fr.parchment.opacity(0.7))
                        }
                        .padding(.vertical, 18)
                        .onAppear { AlbumVoice.say("No prizes yet. Ask a grown-up to add some!") }
                    } else {
                        VStack(spacing: 10) { ForEach(book.prizes) { row($0) } }
                        Text("Hold a prize's price tag to claim it. You can claim a prize again and again.")
                            .font(luGaramond(14, semibold: true)).foregroundStyle(Fr.parchment.opacity(0.75))
                            .multilineTextAlignment(.center)
                    }
        }
    }

    /// The prize hall: claims waiting on the board above the family strongbox.
    private var hall: some View {
        WingRoom(wall: Color(hex: 0x5a2a1c), panel: Color(hex: 0x7a3a26), floorLine: 0.7) { w, h in
            ZStack(alignment: .topLeading) {
                Arca(glint: 0.5, moving: true)
                    .frame(width: w * 0.3, height: w * 0.22)
                    .position(x: w * 0.5, y: h * 0.86)
                VStack(spacing: w * 0.02) {
                    Text("SHOW A GROWN-UP!").font(luCinzel(w * 0.045, bold: true)).tracking(1.2).foregroundStyle(Fr.gold)
                    if book.pending.isEmpty {
                        Text("Prizes you claim wait here until a grown-up gives them to you.")
                            .font(luGaramond(w * 0.045, semibold: true)).foregroundStyle(Fr.parchment.opacity(0.85))
                            .multilineTextAlignment(.center)
                    } else {
                        ForEach(book.pending.suffix(3)) { c in
                            HStack(spacing: 8) {
                                Text(c.emoji).font(.system(size: w * 0.06))
                                Text(c.name).font(luGaramond(w * 0.045, semibold: true)).foregroundStyle(Fr.ink)
                                    .lineLimit(1).minimumScaleFactor(0.6)
                                Spacer(minLength: 0)
                                if let who = c.playerName {
                                    Text(who).font(luCinzel(w * 0.032, bold: true)).foregroundStyle(Fr.frame)
                                }
                            }
                            .padding(.horizontal, w * 0.03).padding(.vertical, w * 0.012)
                            .background(RoundedRectangle(cornerRadius: 6).fill(Fr.parchment))
                        }
                        if book.pending.count > 3 {
                            Text("+\(book.pending.count - 3) more").font(luGaramond(w * 0.04)).foregroundStyle(Fr.parchment)
                        }
                    }
                }
                .padding(w * 0.04)
                .frame(width: w * 0.86)
                .background(RoundedRectangle(cornerRadius: 8).fill(Color(hex: 0x2c1810).opacity(0.92))
                    .overlay(RoundedRectangle(cornerRadius: 8).stroke(Fr.gold, lineWidth: 2)))
                .position(x: w * 0.5, y: h * 0.4)
            }
        }
    }

    private func row(_ p: FamilyPrize) -> some View {
        let afford = book.canAfford(p)
        let goalID = "prize:" + p.id
        return VStack(spacing: 8) {
            HStack(spacing: 12) {
                Text(p.emoji).font(.system(size: 34))
                Text(p.name).font(luCinzel(15, bold: true)).foregroundStyle(Fr.ink).lineLimit(2).minimumScaleFactor(0.8)
                Spacer(minLength: 4)
                HoldToAct(enabled: afford, onTap: {
                    if afford {
                        AlbumVoice.say("\(p.name). \(p.coinWords). Hold the price tag to claim it.")
                    } else {
                        wanting = p.id
                        AlbumVoice.say("\(p.name). You need \(p.isSilver ? LudusEconomy.silver(book.need(p)) : LudusEconomy.gold(book.need(p))) more. Want to save for it?")
                    }
                }, onHold: {
                    if book.claim(p) {
                        Sfx.play(.coin); Haptics.success()
                        DispatchQueue.main.asyncAfter(deadline: .now() + 0.15) { Sfx.play(.sparkle) }
                        if album.goal == goalID { album.setGoal(nil) }
                        album.refresh()
                        AlbumVoice.say("\(p.name)! Show a grown-up to get your prize.")
                    }
                }) { prog in
                    PriceTag(amount: p.cost, gold: !p.isSilver, afford: afford, progress: prog)
                }
            }
            if wanting == p.id && !afford {
                SaveForThis(saving: album.goal == goalID, need: book.need(p), gold: !p.isSilver) {
                    album.setGoal(goalID)
                    AlbumVoice.say("Saving for \(p.name)! You'll see how close you are after every game.")
                }
            }
        }
        .padding(.horizontal, 14).padding(.vertical, 10)
        .background(RoundedRectangle(cornerRadius: 14).fill(Fr.parchment)
            .overlay(RoundedRectangle(cornerRadius: 14).stroke(album.goal == goalID ? Fr.gold : Fr.gold.opacity(0.5),
                                                              lineWidth: album.goal == goalID ? 2.5 : 1)))
    }
}

// MARK: - Grown-up mode: write prizes, hand out (or refund) claimed ones

private struct PrizeManager: View {
    @Environment(\.dismiss) private var dismiss
    @ObservedObject private var book = PrizeBook.shared
    @State private var name = ""
    @State private var emoji = "🎁"
    @State private var cost = 150
    @State private var silver = true
    @State private var resetNotice = GrownUpPIN.resetNotice

    private let emojis = ["🎁", "🍝", "🍦", "🎬", "⏰", "🌙", "🛝", "📕", "🧸", "🎮", "🧹", "🚲", "🎨", "⚽", "🏊", "🍕"]

    var body: some View {
        NavigationStack {
            List {
                if let when = resetNotice {
                    Section {
                        Text("The prizes PIN was reset from the Settings app on \(when.luFormatted(date: .abbreviated, time: .shortened)). If that wasn't you, a child may have reset it: check the prizes and claims below.")
                        Button("OK, I've checked") { GrownUpPIN.dismissResetNotice(); resetNotice = nil }
                    } header: { GrownUpHeader("PIN reset") }
                }
                if !book.pending.isEmpty {
                    Section {
                        ForEach(book.pending) { c in
                            VStack(alignment: .leading, spacing: 6) {
                                HStack {
                                    Text(c.emoji)
                                    VStack(alignment: .leading) {
                                        Text(c.name)
                                        if let who = c.playerName { Text(who).font(luGaramond(14)).foregroundStyle(.secondary) }
                                    }
                                    Spacer()
                                    Button("Given ✓") { book.markGiven(c) }.buttonStyle(.borderedProminent).tint(Fr.leaf)
                                }
                                if let cost = c.cost, book.canRefund(c) {
                                    Button("Refund \(cost) \(c.silver == true ? "silver" : "gold")") { book.refund(c) }
                                        .font(luGaramond(15, semibold: true)).buttonStyle(.borderless)
                                } else if c.cost != nil {
                                    Text("This player was removed, so there's no one to refund.")
                                        .font(luGaramond(15)).foregroundStyle(.secondary)
                                }
                            }
                        }
                    } header: { GrownUpHeader("Waiting for you") }
                }
                Section {
                    TextField("Prize (e.g. Pick tonight's dinner)", text: $name)
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack { ForEach(emojis, id: \.self) { e in
                            Text(e).font(.title2).padding(4)
                                .background(Circle().fill(e == emoji ? Fr.gold.opacity(0.45) : .clear))
                                .onTapGesture { emoji = e }
                        } }
                    }
                    Picker("Paid in", selection: $silver) {
                        Text("Silver (everyday)").tag(true)
                        Text("Gold (big prizes)").tag(false)
                    }
                    .pickerStyle(.segmented)
                    .onChange(of: silver) { s in cost = s ? 150 : 5 }
                    Stepper(silver ? "Costs \(cost) silver" : "Costs \(cost) gold",
                            value: $cost, in: silver ? 10...3000 : 1...60, step: silver ? 10 : 1)
                    Button("Add prize") {
                        book.add(FamilyPrize(name: name.trimmingCharacters(in: .whitespaces), emoji: emoji, cost: cost, silver: silver))
                        name = ""
                    }
                    .disabled(name.trimmingCharacters(in: .whitespaces).isEmpty)
                } header: { GrownUpHeader("Add a prize") }
                Section {
                    ForEach(PrizeBook.suggestions.filter { s in !book.prizes.contains { $0.name == s.name } }) { s in
                        Button { book.add(s) } label: {
                            HStack { Text(s.emoji); Text(s.name).foregroundStyle(.primary); Spacer()
                                Text("\(s.cost) \(s.isSilver ? "silver" : "gold")").foregroundStyle(.secondary) }
                        }
                    }
                } header: { GrownUpHeader("Ideas — tap to add") }
                if !book.prizes.isEmpty {
                    Section {
                        ForEach(book.prizes) { p in
                            HStack {
                                Text(p.emoji); Text(p.name); Spacer()
                                Stepper("\(p.cost) \(p.isSilver ? "silver" : "gold")",
                                        value: Binding(get: { p.cost }, set: { var q = p; q.cost = $0; book.update(q) }),
                                        in: p.isSilver ? 10...3000 : 1...60, step: p.isSilver ? 10 : 1)
                                    .fixedSize()
                            }
                        }
                        .onDelete { idx in idx.map { book.prizes[$0] }.forEach(book.remove) }
                    } header: { GrownUpHeader("Prizes for the whole family (swipe to remove)") }
                }
                Section {
                    Text("Silver: 12 for each level a child plays at their own best (6 for a level below it), paid out a coin at a time as they answer, plus 5–10 for each level climbed — roughly 250–400 on a day of play, so silver suits everyday prizes. Gold comes only from laurels (1 for bronze, 2 more for silver, 3 more for gold: up to 6 a game, 240 in all), so gold suits big ones. Every player shares this list; each claim shows who made it.")
                        .font(luGaramond(15)).foregroundStyle(.secondary)
                }
            }
            .font(luGaramond(17))
            .scrollContentBackground(.hidden)
            .background(GrownUpPaper())
            .navigationTitle("Prizes")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .principal) {
                    Text("PRIZES").font(luCinzel(18, bold: true)).tracking(2).foregroundStyle(Fr.frame)
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { dismiss() }.font(luGaramond(18, semibold: true))
                }
            }
        }
    }
}

/// A Roman strongbox: oak body, domed lid, gilt bands and a lock plate. `moving`: a sheen of light
/// slides to and fro across it (Core Animation).
struct Arca: View {
    var glint: Double
    var moving = false
    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            let wood = LinearGradient(colors: [Color(hex: 0x8a5a32), Color(hex: 0x5e3a1e)], startPoint: .top, endPoint: .bottom)
            let gold = LinearGradient(colors: [Color(hex: 0xf7d36b), Fr.gold, Color(hex: 0xa87a1f)], startPoint: .top, endPoint: .bottom)
            ZStack(alignment: .topLeading) {
                Ellipse().fill(Color.black.opacity(0.25)).frame(width: w * 1.05, height: h * 0.16).offset(x: -w * 0.025, y: h * 0.9)
                RoundedRectangle(cornerRadius: w * 0.03).fill(wood)
                    .frame(width: w, height: h * 0.62).offset(y: h * 0.36)
                UnevenRoundedRectangle(topLeadingRadius: w * 0.2, bottomLeadingRadius: 2, bottomTrailingRadius: 2, topTrailingRadius: w * 0.2)
                    .fill(LinearGradient(colors: [Color(hex: 0x9c6a3c), Color(hex: 0x6e4524)], startPoint: .top, endPoint: .bottom))
                    .frame(width: w, height: h * 0.38).offset(y: 0)
                ForEach([0.16, 0.5, 0.84], id: \.self) { f in
                    Rectangle().fill(gold).frame(width: w * 0.07, height: h * 0.98)
                        .offset(x: w * f - w * 0.035, y: h * 0.01)
                }
                Rectangle().fill(gold).frame(width: w, height: h * 0.06).offset(y: h * 0.34)
                RoundedRectangle(cornerRadius: 3).fill(gold).frame(width: w * 0.16, height: h * 0.24).offset(x: w * 0.42, y: h * 0.4)
                Capsule().fill(Color(hex: 0x3a2412)).frame(width: w * 0.035, height: h * 0.1).offset(x: w * 0.4825, y: h * 0.47)
                if moving {
                    Rectangle().fill(Color.white.opacity(0.3)).frame(width: w * 0.035, height: h * 0.8)
                        .offset(x: w * 0.49, y: h * 0.12)
                        .frame(width: w, height: h, alignment: .topLeading)
                        .wingMotion { s in
                            func g(_ t: Double) -> Double { 0.5 + 0.5 * sin(t * 1.6) }
                            return [AmbientTrack(keyPath: "transform.translation.x", period: 2 * .pi / 1.6) { Double(s.width) * 0.82 * (g($0) - 0.5) },
                                    AmbientTrack(keyPath: "opacity", period: 2 * .pi / 1.6) { g($0) }]
                        }
                } else {
                    Rectangle().fill(Color.white.opacity(0.3 * glint)).frame(width: w * 0.035, height: h * 0.8)
                        .offset(x: w * CGFloat(0.08 + 0.82 * glint), y: h * 0.12)
                        .blendMode(.screen)
                }
            }
            .frame(width: w, height: h, alignment: .topLeading)
        }
    }
}

extension Date {
    /// `formatted(date:time:)` with plain spaces: iOS puts a narrow no-break space before AM/PM,
    /// which the book fonts lack, so it showed as a wide gap ("3:07  AM"), unlike Android.
    func luFormatted(date: Date.FormatStyle.DateStyle, time: Date.FormatStyle.TimeStyle) -> String {
        formatted(date: date, time: time).replacingOccurrences(of: "\u{202F}", with: " ")
    }
}

// MARK: - The grown-up PIN

enum GrownUpPIN {
    static let key = "ludus_grownup_pin"
    /// The Settings.bundle switch (Settings → Ludus → "Reset prizes PIN").
    static let resetKey = "ludus_reset_pin"
    static let setAtKey = "ludus_pin_set_at"
    static let resetAtKey = "ludus_pin_reset_at"           // shown until a grown-up dismisses it
    static let missesKey = "ludus_pin_misses"
    static let lockedUntilKey = "ludus_pin_locked_until"
    static let lockoutsKey = "ludus_pin_lockouts"
    private static var d: UserDefaults { .standard }

    static var saved: String? { d.string(forKey: key) }

    static func set(_ pin: String) {
        d.set(pin, forKey: key)
        d.set(Date().timeIntervalSince1970, forKey: setAtKey)
    }

    /// Clears the PIN if a grown-up turned on "Reset prizes PIN" in the Settings app (and turns it off),
    /// and remembers when, so the prize board says so until a grown-up has looked.
    static func honourSettingsReset() {
        guard d.bool(forKey: resetKey) else { return }
        d.removeObject(forKey: key)
        d.set(false, forKey: resetKey)
        d.set(Date().timeIntervalSince1970, forKey: resetAtKey)
        clearMisses()
    }

    static var resetNotice: Date? {
        let t = d.double(forKey: resetAtKey)
        return t > 0 ? Date(timeIntervalSince1970: t) : nil
    }
    static func dismissResetNotice() { d.removeObject(forKey: resetAtKey) }

    // Wrong guesses survive closing the keypad: 5 misses lock it for 1 minute, then 5, then 30.
    static var lockedUntil: Date? {
        let t = d.double(forKey: lockedUntilKey)
        return t > Date().timeIntervalSince1970 ? Date(timeIntervalSince1970: t) : nil
    }
    static func miss() {
        let m = d.integer(forKey: missesKey) + 1
        if m >= 5 {
            let n = d.integer(forKey: lockoutsKey)
            let minutes = [1.0, 5, 30][min(n, 2)]
            d.set(Date().addingTimeInterval(minutes * 60).timeIntervalSince1970, forKey: lockedUntilKey)
            d.set(n + 1, forKey: lockoutsKey)
            d.set(0, forKey: missesKey)
        } else {
            d.set(m, forKey: missesKey)
        }
    }
    static func clearMisses() {
        for k in [missesKey, lockedUntilKey, lockoutsKey] { d.removeObject(forKey: k) }
    }

    #if DEBUG
    /// DEBUG `LUDUS_PIN=1234`: the grown-up PIN is already set. `LUDUS_PIN_RESET=1`: "Reset prizes
    /// PIN" was just turned on, so this launch clears the PIN and shows the reset notice (captures).
    static func debugSeed() {
        let env = ProcessInfo.processInfo.environment
        if let p = env["LUDUS_PIN"], !p.isEmpty { set(p) }
        if env["LUDUS_PIN_RESET"] != nil { d.set(true, forKey: resetKey) }
    }
    #endif
}

/// "The prizes PIN was reset on …" — on the prize board until a grown-up has seen it in grown-up mode.
struct PINResetNotice: View {
    let date: Date
    var body: some View {
        HStack(spacing: 8) {
            Image(systemName: "exclamationmark.lock.fill").foregroundStyle(Fr.gold)
            Text("Grown-ups: the prizes PIN was reset on \(date.luFormatted(date: .abbreviated, time: .shortened)).")
                .font(luGaramond(14, semibold: true)).foregroundStyle(Fr.parchment)
                .fixedSize(horizontal: false, vertical: true)
        }
        .padding(10).frame(maxWidth: .infinity)
        .background(RoundedRectangle(cornerRadius: 10).fill(Color.black.opacity(0.3))
            .overlay(RoundedRectangle(cornerRadius: 10).stroke(Fr.gold.opacity(0.6), lineWidth: 1)))
    }
}

/// A 4-digit grown-up PIN in front of `content`. The first time: a grown-up step (which also says how
/// to reset a forgotten PIN), then choose and repeat the PIN. Shared by every player
/// (UserDefaults.standard), so one PIN covers the family.
struct GrownUpGate<Content: View>: View {
    @ViewBuilder let content: Content
    @Environment(\.dismiss) private var dismiss
    @State private var confirmed = GrownUpPIN.saved != nil || debugGrownUp == "pin"
    @State private var entry = ""
    @State private var first: String?
    @State private var open = debugGrownUp == "manage"
    @State private var wrong = false
    @State private var now = Date()
    private var saved: String? { GrownUpPIN.saved }

    // The Lyceum's quiet grown-up look: Cinzel heads and Garamond text, ink on parchment, the Pompeian
    // red for actions — calm and plain, clearly not a children's screen.
    var body: some View {
        Group {
            if open { content } else if !confirmed { confirm } else { pad }
        }
        .environment(\.colorScheme, .light)
        .tint(Fr.frame)
    }

    private var cancel: some View {
        HStack { Spacer(); Button("Cancel") { dismiss() }.font(luGaramond(18, semibold: true)).foregroundStyle(Fr.frame) }
            .padding(.horizontal)
    }

    private var confirm: some View {
        ScrollView {
            VStack(spacing: 16) {
                cancel
                Image(systemName: "lock.shield.fill").font(.system(size: 40)).foregroundStyle(Fr.frame)
                Text("GROWN-UP MODE").font(luCinzel(22, bold: true)).tracking(2).foregroundStyle(Fr.ink)
                Text("Grown-up mode lets you write prizes, hand them out and give refunds. You'll choose a PIN of 4 digits that only grown-ups know.\n\nChildren: please go and fetch a grown-up!")
                    .font(luGaramond(18)).foregroundStyle(Fr.ink.opacity(0.85)).multilineTextAlignment(.center).padding(.horizontal, 28)
                VStack(alignment: .leading, spacing: 6) {
                    Text("If you forget the PIN").font(luCinzel(14, bold: true)).tracking(0.8).foregroundStyle(Fr.frame)
                    Text("Open the Settings app, tap Ludus and turn on \u{201C}Reset prizes PIN\u{201D}, then come back to Ludus. Ludus will show the date of any reset on the prize board until you've checked it here.")
                    Text("To stop children doing this themselves, use Screen Time: Content & Privacy Restrictions, with changes set to \u{201C}Don't Allow\u{201D}.")
                }
                .font(luGaramond(15)).foregroundStyle(Fr.ink.opacity(0.75)).padding(.horizontal, 28)
                Button { confirmed = true } label: {
                    Text("I'm a grown-up — choose a PIN").font(luGaramond(18, semibold: true)).foregroundStyle(Fr.parchment)
                        .padding(.horizontal, 22).padding(.vertical, 11)
                        .background(Capsule().fill(Fr.frame).overlay(Capsule().stroke(Fr.gold, lineWidth: 1.5)))
                }
                .buttonStyle(.plain).padding(.top, 6)
            }
            .padding(.top, 12)
        }
        .background(GrownUpPaper())
    }

    private var title: String {
        if saved != nil { return "Grown-up PIN" }
        return first == nil ? "Choose a 4-digit grown-up PIN" : "Type it again"
    }

    private var pad: some View {
        VStack(spacing: 22) {
            cancel
            Text(title).font(luCinzel(19, bold: true)).tracking(0.8).foregroundStyle(Fr.ink).multilineTextAlignment(.center)
            Text(hint).font(luGaramond(16, semibold: wrong || locked != nil))
                .foregroundStyle(wrong || locked != nil ? Fr.frame : Fr.ink.opacity(0.7))
                .multilineTextAlignment(.center)
            HStack(spacing: 16) {
                ForEach(0..<4, id: \.self) { i in
                    Circle().fill(i < entry.count ? Fr.ink : Fr.ink.opacity(0.15))
                        .overlay(Circle().stroke(Fr.ink.opacity(0.35), lineWidth: 1))
                        .frame(width: 16, height: 16)
                }
            }
            LazyVGrid(columns: Array(repeating: GridItem(.fixed(84)), count: 3), spacing: 14) {
                ForEach(["1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "⌫"], id: \.self) { k in
                    if k.isEmpty { Color.clear.frame(height: 64) } else {
                        Button { press(k) } label: {
                            Text(k).font(luCinzel(28)).foregroundStyle(Fr.ink).frame(width: 76, height: 64)
                                .background(Circle().fill(Color.white.opacity(0.6)).overlay(Circle().stroke(Fr.gold.opacity(0.8), lineWidth: 1.5))
                                    .frame(width: 64, height: 64))
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel(k == "⌫" ? "Delete" : k)
                    }
                }
            }
            .opacity(locked == nil ? 1 : 0.4)
            Spacer()
        }
        .padding(.top, 12)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(GrownUpPaper())
        .onReceive(Timer.publish(every: 5, on: .main, in: .common).autoconnect()) { now = $0 }
    }

    private var locked: Date? { _ = now; return GrownUpPIN.lockedUntil }

    private var hint: String {
        if let until = locked {
            return "Too many tries. Try again at \(until.luFormatted(date: .omitted, time: .shortened))."
        }
        if saved == nil {
            if wrong { return "Those didn't match — choose it again." }
            return "It keeps prizes in grown-up hands."
        }
        return wrong ? "That's not it — try again." : " "
    }

    private func press(_ k: String) {
        guard locked == nil else { return }
        if k == "⌫" { if !entry.isEmpty { entry.removeLast() }; return }
        guard entry.count < 4 else { return }
        entry += k
        guard entry.count == 4 else { return }
        if let pin = saved {
            if entry == pin { GrownUpPIN.clearMisses(); open = true } else {
                wrong = true; entry = ""
                GrownUpPIN.miss(); now = Date()
            }
        } else if let f = first {
            if entry == f { GrownUpPIN.set(entry); GrownUpPIN.clearMisses(); open = true }
            else { first = nil; entry = ""; wrong = true }
        } else {
            first = entry; entry = ""; wrong = false
        }
    }
}

/// The grown-up screens' paper: plain parchment, edge to edge.
private struct GrownUpPaper: View {
    var body: some View { Fr.parchment.ignoresSafeArea() }
}

/// A section head in the grown-up screens.
private struct GrownUpHeader: View {
    let text: String
    init(_ text: String) { self.text = text }
    var body: some View {
        Text(text.uppercased()).font(luCinzel(12, bold: true)).tracking(1.2).foregroundStyle(Fr.frame)
    }
}

/// A small "Grown-ups" control: hold to open (a gilt ring fills) — 2 seconds, or 3 before any PIN is set.
struct GrownUpHold: View {
    let action: () -> Void
    @State private var holding = false
    private var seconds: Double { GrownUpPIN.saved == nil ? 3 : 2 }
    var body: some View {
        HStack(spacing: 6) {
            ZStack {
                Circle().stroke(Fr.gold.opacity(0.3), lineWidth: 2)
                Circle().trim(from: 0, to: holding ? 1 : 0).stroke(Fr.gold, style: StrokeStyle(lineWidth: 2, lineCap: .round))
                    .rotationEffect(.degrees(-90))
                Image(systemName: "lock.fill").font(.system(size: 9, weight: .bold)).foregroundStyle(Fr.gold)
            }
            .frame(width: 20, height: 20)
            Text("Grown-ups").font(luGaramond(14, semibold: true)).foregroundStyle(Fr.parchment.opacity(0.85))
        }
        .padding(.horizontal, 12).frame(height: 34)
        .background(Capsule().fill(Color.black.opacity(0.35)).overlay(Capsule().stroke(Fr.gold.opacity(0.4), lineWidth: 1)))
        .contentShape(Rectangle())
        .onLongPressGesture(minimumDuration: seconds, maximumDistance: 30) {
            holding = false; action()
        } onPressingChanged: { down in
            withAnimation(down ? .linear(duration: seconds) : .easeOut(duration: 0.2)) { holding = down }
        }
        // One VoiceOver button (a VoiceOver user can't hold): double-tap opens the PIN keypad, so
        // the PIN, not the hold, keeps it in grown-up hands.
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Grown-ups")
        .accessibilityHint("Opens grown-up mode to manage prizes. Needs the grown-up PIN.")
        .accessibilityAddTraits(.isButton)
        .accessibilityAction { action() }
        .accessibilityIdentifier("prize-grownups")
    }
}
