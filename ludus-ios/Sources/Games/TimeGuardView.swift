import SwiftUI

// MARK: - Time Guard (Forum · History)
//
// A clumsy time-wizard keeps dropping things from the wrong time into history. Each round you
// stand IN a painted scene from one era (TimeGuardScenes.swift) — a Roman street, a Roman feast,
// Pharaoh's Egypt, a castle hall, a Wild West town, a 1950s diner, an Ice-Age cave — with things
// placed where they belong: on the counter, hung on the wall, in a local's hand, on the street,
// on the river, in the sky. Exactly ONE is from the wrong time. Tap it and a time-portal zaps it
// home while the locals cheer. A miss lights up the intruder and the Time Guard says why in one
// line ("Smartphones are from our time!").
//
// Difficulty runs on `d` (GameKit), no level tables:
//   • things in the scene: 3 → 8 (rampInt);
//   • scenes — tier([1, 1.8, 3]): Roman street → + feast, Egypt, castle → + Wild West, diner, cave;
//   • intruders — tier([1, 2.6, 3.8, 5]): modern gadgets (📱 🚗) → 1800s–1900s inventions (💡 🚲)
//     → food from the Americas at Old-World tables (🍅 🥔 before 1492) → subtle (👓 in Rome, 🛞 in
//     the cave). Below d≈1.8 only the unmistakable gadgets and classic Roman things appear;
//   • from d≈5.2, "WHEN is this scene?" rounds: no intruder, no title — read the scene and pick how
//     long ago it was (chronology, not just spotting);
//   • from d≈7.2, TWO intruders hide in the scene (find both);
//   • from d≈6.2 an hourglass drains, 24 s easing to 9 s (two-intruder rounds only from d≈8, with
//     more time). It sits full until the new scene has landed and its job has been said.
// The Time Guard reads the "why" aloud after every zap or miss, and the next scene waits for him.
// The Wild West deliberately shows corn, potatoes and trains as RIGHT-time things, and the diner
// shows a car and a TV, so a child who has learned "cars = wrong" has to think about WHEN.

// MARK: Intruders

/// Something from the wrong time: its tier (0 blatant → 3 subtle), the eras it is SURELY wrong
/// for, and the one-line why shown on a zap or a miss.
private struct TGIntruder {
    let emoji: String
    let tier: Int
    let bad: Set<TGEra>
    let why: String
}

private let tgAll = Set(TGEra.allCases)
private let tgNotDiner = tgAll.subtracting([.diner])
private let tgOldWorld: Set<TGEra> = [.rome, .feast, .egypt, .castle]
private let tgBefore1800 = tgAll.subtracting([.west, .diner])

private func tgFood(_ e: String, _ name: String) -> TGIntruder {
    TGIntruder(emoji: e, tier: 2, bad: tgOldWorld,
               why: "\(name) came from the Americas — no one here had any before 1492!")
}

// Dates checked: home video games 1972 (Magnavox Odyssey); laptops 1980s; CDs 1982; first powered
// plane 1903; teddy bear 1902; skateboards 1950s; electric traffic lights 1910s; glasses c. 1290;
// telescope 1608; graphite pencils 1560s; violin 1530s; Columbus 1492. The diner is c. 1955.
private let tgIntruders: [TGIntruder] = [
    // Tier 0 — blatant modern gadgets (level I uses only these).
    TGIntruder(emoji: "📱", tier: 0, bad: tgAll, why: "Smartphones are from our time!"),
    TGIntruder(emoji: "💻", tier: 0, bad: tgAll, why: "Laptop computers came in the 1980s!"),
    TGIntruder(emoji: "🎮", tier: 0, bad: tgAll, why: "Home video games came in the 1970s!"),
    TGIntruder(emoji: "🚀", tier: 0, bad: tgNotDiner, why: "Space rockets are from modern times!"),
    TGIntruder(emoji: "📺", tier: 0, bad: tgNotDiner, why: "TVs are from modern times!"),
    TGIntruder(emoji: "✈️", tier: 0, bad: tgNotDiner, why: "Planes first flew in 1903!"),
    TGIntruder(emoji: "🚁", tier: 0, bad: tgNotDiner, why: "Helicopters are from modern times!"),
    TGIntruder(emoji: "🚗", tier: 0, bad: tgBefore1800, why: "Cars hadn't been invented yet!"),
    // Tier 1 — inventions of the 1800s and 1900s.
    TGIntruder(emoji: "💡", tier: 1, bad: tgBefore1800, why: "Light bulbs came in the 1800s!"),
    TGIntruder(emoji: "🚲", tier: 1, bad: tgBefore1800, why: "Bicycles came in the 1800s!"),
    TGIntruder(emoji: "📷", tier: 1, bad: tgBefore1800, why: "Cameras came in the 1800s!"),
    TGIntruder(emoji: "🚂", tier: 1, bad: tgBefore1800, why: "Steam trains came in the 1800s!"),
    TGIntruder(emoji: "🧸", tier: 1, bad: tgNotDiner, why: "Teddy bears came in 1902!"),
    TGIntruder(emoji: "🛹", tier: 1, bad: tgNotDiner, why: "Skateboards came in the 1950s!"),
    TGIntruder(emoji: "🎧", tier: 1, bad: tgNotDiner, why: "Headphones are from modern times!"),
    TGIntruder(emoji: "🚦", tier: 1, bad: tgNotDiner, why: "Traffic lights are over 100 years old!"),
    TGIntruder(emoji: "💿", tier: 1, bad: tgAll, why: "CDs came in the 1980s!"),
    TGIntruder(emoji: "🖥️", tier: 1, bad: tgAll, why: "Home computers came in the 1970s and 80s!"),
    // Tier 2 — food from the Americas at Old-World tables (Columbus crossed in 1492).
    tgFood("🍅", "Tomatoes"), tgFood("🥔", "Potatoes"), tgFood("🌽", "Corn"),
    tgFood("🌶️", "Chili peppers"), tgFood("🍍", "Pineapples"), tgFood("🥑", "Avocados"),
    tgFood("🥜", "Peanuts"), tgFood("🦃", "Turkeys"),
    TGIntruder(emoji: "🍫", tier: 2, bad: tgOldWorld,
               why: "Chocolate is made from cacao from the Americas — no one here had it before 1492!"),
    // Tier 3 — subtler: older inventions, still too late for the scene.
    TGIntruder(emoji: "👓", tier: 3, bad: [.rome, .feast, .egypt, .cave], why: "Glasses were invented about 700 years ago!"),
    TGIntruder(emoji: "🔭", tier: 3, bad: tgBefore1800, why: "Telescopes were invented about 400 years ago!"),
    TGIntruder(emoji: "✏️", tier: 3, bad: tgBefore1800, why: "Pencils came about 450 years ago!"),
    TGIntruder(emoji: "🎻", tier: 3, bad: tgBefore1800, why: "Violins came about 500 years ago!"),
    TGIntruder(emoji: "⚔️", tier: 3, bad: [.cave], why: "Metal swords came long after the Ice Age!"),
    TGIntruder(emoji: "📜", tier: 3, bad: [.cave], why: "Writing came long after the Ice Age!"),
    TGIntruder(emoji: "🛞", tier: 3, bad: [.cave], why: "The wheel came long after the Ice Age!"),
]

/// Level I's Roman things: the unmistakably old-looking ones.
private let tgClassicRome = ["#amphora", "#scutum", "⚔️", "🐎", "📜", "🐐", "#wreath", "🍇", "#coin"]

/// Blatant, instantly-recognisable gadgets for level I.
private let tgLevelOne: Set<String> = ["📱", "🚗", "📺", "🚀", "🎮", "💻", "✈️"]

// MARK: Rounds

private enum TGKind { case spot, two, when }

private struct TGItem: Identifiable {
    let id: Int
    let key: String
    let slot: TGSlot
    let intruder: Bool
}

private struct TGRound {
    let scene: TGSceneDef
    let kind: TGKind
    let items: [TGItem]
    let intruders: [TGIntruder]
    let whens: [String]               // "when" rounds: the choices
    var intruderIDs: Set<Int> { Set(items.filter(\.intruder).map(\.id)) }
    func why(of item: TGItem) -> String? { intruders.first { $0.emoji == item.key }?.why }
    /// The line said after a "when" round.
    var whenLine: String { "It's \(tgPhrase(scene.era)) — \(scene.when.lowercased())!" }
}

private enum TGGen {
    /// A round in `era` with `n` things, `k` of them intruders of `tier` (k = 0: a "when" round).
    /// `classic` = the gentlest version (only unmistakable gadgets among classic Roman things).
    /// Nil if the scene can't hold it.
    static func round(era: TGEra, tier: Int, n: Int, k: Int, classic: Bool, avoid: String?) -> TGRound? {
        let scene = tgScene(era)
        var slots = scene.slots.diceShuffled()
        var items: [TGItem] = []
        func place(_ key: String, intruder: Bool) -> Bool {
            guard let i = slots.firstIndex(where: { tgFits(key, $0) }) else { return false }
            items.append(TGItem(id: items.count, key: key, slot: slots[i], intruder: intruder))
            slots.remove(at: i)
            return true
        }
        var chosen: [TGIntruder] = []
        if k > 0 {
            var pool = tgIntruders.filter {
                $0.tier == tier && $0.bad.contains(era) && !scene.things.contains($0.emoji) && $0.emoji != avoid
            }
            if classic { pool = pool.filter { tgLevelOne.contains($0.emoji) } }
            for cand in pool.diceShuffled() where chosen.count < k {
                if place(cand.emoji, intruder: true) { chosen.append(cand) }
            }
            guard chosen.count == k else { return nil }
        }
        let things = classic && era == .rome ? tgClassicRome : scene.things
        for t in things.diceShuffled() where items.count < n { _ = place(t, intruder: false) }
        guard items.count == n else { return nil }
        var whens: [String] = []
        if k == 0 {
            let others = Array(Set(tgScenes.map(\.when)).subtracting([scene.when]).sorted()).diceShuffled().prefix(2)
            whens = ([scene.when] + others).sorted { tgAgeRank($0) > tgAgeRank($1) }
        }
        return TGRound(scene: scene, kind: k == 0 ? .when : (k == 2 ? .two : .spot), items: items, intruders: chosen, whens: whens)
    }

    #if DEBUG
    /// Every scene's right-time things really are right for it; every generated round has exactly
    /// its intruders wrong and nothing else; every thing sits in a slot that suits it; "when"
    /// choices are distinct and include the scene's own. Run with LUDUS_SELFCHECK=1.
    static func selfCheck() {
        var problems: [String] = []
        for s in tgScenes {
            if Set(s.things).count != s.things.count { problems.append("dup thing in \(s.title)") }
            for t in s.things where tgIntruders.contains(where: { $0.emoji == t && $0.bad.contains(s.era) }) {
                problems.append("\(t) is both right and wrong in \(s.title)")
            }
            for t in s.things where !s.slots.contains(where: { tgFits(t, $0) }) { problems.append("\(t) has no slot in \(s.title)") }
        }
        var rounds = 0
        for era in TGEra.allCases {
            for tier in 0...3 {
                for n in 3...8 {
                    for k in 0...2 {
                        for classic in [false, true] {
                            for _ in 0..<20 {
                                guard let r = round(era: era, tier: tier, n: n, k: k, classic: classic, avoid: nil) else { continue }
                                rounds += 1
                                let wrong = r.items.filter { e in tgIntruders.contains { $0.emoji == e.key && $0.bad.contains(r.scene.era) } }
                                if wrong.count != k || r.items.filter(\.intruder).count != k || r.items.count != n
                                    || Set(r.items.map(\.key)).count != r.items.count
                                    || !r.items.allSatisfy({ tgFits($0.key, $0.slot) })
                                    || (k == 0 && (Set(r.whens).count != 3 || !r.whens.contains(r.scene.when))) {
                                    problems.append("\(r.scene.title): \(r.items.map(\.key).joined())")
                                }
                            }
                        }
                    }
                }
            }
        }
        // Rounds the game asks for most must always be possible.
        for era in TGEra.allCases {
            let ok = (0..<60).filter { _ in round(era: era, tier: 0, n: 8, k: 1, classic: false, avoid: nil) != nil }.count
            if ok < 57 { problems.append("full gadget rounds in \(era): \(ok)/60") }
        }
        print("TG-SELFCHECK rounds=\(rounds) problems=\(problems.count) \(problems.prefix(5))"); fflush(stdout)
    }
    #endif
}

/// How the Time Guard names a scene in a sentence ("It's an Ice Age cave — …").
private func tgPhrase(_ e: TGEra) -> String {
    switch e {
    case .rome: return "a Roman street"
    case .feast: return "a Roman feast"
    case .egypt: return "Pharaoh's Egypt"
    case .castle: return "a knight's castle"
    case .west: return "a Wild West town"
    case .diner: return "a 1950s diner"
    case .cave: return "an Ice Age cave"
    }
}

/// Orders the "how long ago" phrases, oldest first.
private func tgAgeRank(_ when: String) -> Int {
    let digits = when.filter(\.isNumber)
    return Int(digits) ?? 0
}

// MARK: Model

@MainActor
private final class TimeGuardModel: ArcadeModel {
    enum Stage: Equatable { case asking, zapped, missed(tapped: Int?) }

    @Published var round = TGGen.round(era: .rome, tier: 0, n: 3, k: 1, classic: true, avoid: nil)!
    @Published var stage: Stage = .asking
    @Published var roundNo = 0
    @Published var found: Set<Int> = []
    @Published var lastWhy = ""
    @Published var pickedWhen: Int?
    @Published var tLeft: Double = 0
    @Published var perQ: Double = 0

    init() {
        super.init(key: GameID.timeGuard.rawValue)
        #if DEBUG
        if ProcessInfo.processInfo.environment["LUDUS_SELFCHECK"] != nil { TGGen.selfCheck() }
        #endif
    }

    /// The hourglass may drain (the scene has landed / the job has been said).
    private var clockArmed = false
    private var lastKind: TGKind?

    /// About 75 s a level for a child: ~7 s a scene at I → 9 s by VI: 10, then 8 from V (70 s).
    override func perLevel(_ level: Int) -> Int { level <= 4 ? 10 : 8 }
    override func onBegin() { lastKind = nil; next() }

    var job: String {
        switch round.kind {
        case .spot: return "Tap the thing from the WRONG time!"
        case .two: return "TWO things are from the wrong time — find both!"
        case .when: return "When is this scene from?"
        }
    }

    /// DEBUG `LUDUS_TG_ERA=<rome|feast|egypt|castle|west|diner|cave>`: every scene in that era (captures).
    static let forcedEra: TGEra? = {
        #if DEBUG
        if let n = ProcessInfo.processInfo.environment["LUDUS_TG_ERA"] { return TGEra.allCases.first { "\($0)" == n } }
        #endif
        return nil
    }()

    func next() {
        let n = rampInt(3, 8, to: 8.5)
        let classic = d < 1.8
        let groups: [[TGEra]] = [[.rome], [.feast, .egypt, .castle], [.west, .diner, .cave]]
        let k: Int = {
            if classic { return 1 }
            if chance(0.25, from: 5.2, to: 6.5) { return 0 }
            if chance(0.35, from: 7.2, to: 8.6) { return 2 }
            return 1
        }()
        var made: TGRound?
        for _ in 0..<60 where made == nil {
            let era = Self.forcedEra ?? groups[tier([1, 1.8, 3])].dicePick()!
            if k == 0 && era == round.scene.era { continue }
            let t = classic ? 0 : tier([1, 2.6, 3.8, 5])
            made = TGGen.round(era: era, tier: t, n: n, k: k, classic: classic, avoid: round.intruders.first?.emoji)
        }
        let fresh = made ?? TGGen.round(era: .rome, tier: 0, n: min(n, 6), k: 1, classic: false, avoid: nil)!
        // The new scene replaces the old outright (no cross-fade of the old prompt over it).
        var tx = Transaction(); tx.disablesAnimations = true
        withTransaction(tx) {
            round = fresh
            stage = .asking
            found = []; lastWhy = ""; pickedWhen = nil
            roundNo += 1
        }
        let base = d >= 6.2 ? ramp(24, 9, from: 6.2, to: 10.5) : 0
        perQ = (round.kind == .two ? (d >= 8 ? base * 1.6 : 0) : base) * timeScale   // relaxed timing: 1.5× the sand
        tLeft = perQ
        clockArmed = false
        let thisRound = roundNo
        let arm: () -> Void = { [weak self] in
            guard let self, self.roundNo == thisRound else { return }
            self.clockArmed = true
        }
        // The job is said when it changes (and on a run's first scene); the clock waits for it,
        // and always for the scene to spring in.
        let say = lastKind != round.kind
        lastKind = round.kind
        forumAfter(self, 0.6, round: { $0.roundNo }) { m in
            if say { LibraryVoice.say(m.job, then: arm) } else { arm() }
        }
    }

    /// After a zap or a miss: say why, then move on once he's done (never sooner than `minimum`).
    private func explainThenNext(_ line: String, minimum: Double) {
        let n = roundNo
        let shown = Date()
        LibraryVoice.say(line) { [weak self] in
            let wait = max(0.4, minimum - Date().timeIntervalSince(shown))
            DispatchQueue.main.asyncAfter(deadline: .now() + wait) {
                guard let self, self.phase == .playing, self.roundNo == n else { return }
                self.next()
            }
        }
    }

    func tap(_ id: Int) {
        guard phase == .playing, stage == .asking, round.kind != .when else { return }
        guard id >= 0, let item = round.items.first(where: { $0.id == id }) else { return fail(tapped: nil) }
        if item.intruder {
            guard !found.contains(id) else { return }
            found.insert(id)
            lastWhy = round.why(of: item) ?? ""
            Sfx.play(.sparkle)
            if found == round.intruderIDs {
                stage = .zapped
                hit(points: round.kind == .two ? 2 : 1)
                explainThenNext(lastWhy, minimum: 1.6)
            } else {
                Haptics.success()
                LibraryVoice.say(lastWhy + " One more!")
            }
        } else {
            fail(tapped: id)
        }
    }

    func pickWhen(_ i: Int) {
        guard phase == .playing, stage == .asking, round.kind == .when else { return }
        pickedWhen = i
        if round.whens[i] == round.scene.when {
            stage = .zapped
            hit()
            Sfx.play(.sparkle)
            explainThenNext(round.whenLine, minimum: 1.6)
        } else {
            fail(tapped: nil)
        }
    }

    private func fail(tapped: Int?) {
        stage = .missed(tapped: tapped)
        let line: String = {
            if round.kind == .when { return round.whenLine }
            let left = round.items.first { $0.intruder && !found.contains($0.id) }
            return left.flatMap { round.why(of: $0) } ?? ""
        }()
        lastWhy = line
        let timeUp = tapped == nil && pickedWhen == nil
        let last = miss(reason: timeUp ? "The hourglass ran out!" : "Out of hearts!", delay: 2.8)
        if !last { explainThenNext(line, minimum: 2.4) } else { LibraryVoice.say(line) }
    }

    func tick(_ dt: Double) {
        guard phase == .playing, stage == .asking, perQ > 0, clockArmed else { return }
        tLeft -= dt
        if tLeft <= 0 {
            tLeft = 0
            if round.kind == .when { fail(tapped: nil) } else { tap(-1) }
        }
    }

    /// One decision per scene: a wrong "find TWO" scene slips on one of its two taps, at random.
    /// It waits for the job to be said and the hourglass to be armed (`botReady`).
    private var botFor = -1, botGood = true, botSlipAt = 0
    override func botAct(correct: Bool) {
        guard stage == .asking else { return }
        if botFor != roundNo { botFor = roundNo; botGood = correct; botSlipAt = LudusDice.botInt(0..<max(1, round.intruderIDs.count)) }
        if round.kind == .when {
            let right = round.whens.firstIndex(of: round.scene.when)!
            pickWhen(botGood ? right : round.whens.indices.filter { $0 != right }.botPick()!)
            return
        }
        let todo = round.items.filter { $0.intruder && !found.contains($0.id) }
        let wrong = round.items.filter { !$0.intruder }
        let good = botGood || found.count != botSlipAt
        tap(good ? todo.botPick()!.id : (wrong.botPick()?.id ?? -1))
    }
    override var botReady: Bool { stage != .asking || clockArmed }
}

// MARK: View

struct TimeGuardView: View {
    let onClose: () -> Void
    @StateObject private var model = TimeGuardModel()

    var body: some View {
        let scene = model.phase == .intro ? tgScene(.rome) : model.round.scene
        ArcadeShell(model: model, spec: GameID.timeGuard.spec!, accent: Lu.gold,
                    onClose: { LibraryVoice.stop(); onClose() },
                    backdrop: {
                        // Above and below the play area: the scene's own sky and floor colours.
                        VStack(spacing: 0) { Color(hex: scene.top); Color(hex: scene.bottom) }
                            .transaction { $0.animation = nil }
                    }) {
            ZStack {
                // The scene runs up under the HUD to the screen's top edge (no flat band above it).
                TGSceneView(model: model)
                    .ignoresSafeArea(edges: .top)
                    .id(model.roundNo)
                    .transition(.asymmetric(insertion: .scale(scale: 1.04).combined(with: .opacity), removal: .identity))
                VStack(spacing: 6) {
                    HUDSpace(58)
                    header
                    Spacer(minLength: 0)
                    caption
                }
                .padding(.horizontal, 12).padding(.bottom, 6)
            }
            .animation(.easeOut(duration: 0.35), value: model.roundNo)
        }
        // A task, not a Timer stored on this struct (that was rebuilt on every redraw).
        .task {
            while !Task.isCancelled {
                try? await Task.sleep(nanoseconds: 100_000_000)
                model.tick(0.1)
            }
        }
        .onDisappear { LibraryVoice.stop() }
    }

    /// A carved sign: where and when we are (hidden on a "when" round until it's answered), and
    /// the hourglass once there's a rush.
    private var header: some View {
        let r = model.round
        let hide = r.kind == .when && model.stage == .asking
        return HStack(alignment: .center, spacing: 10) {
            VStack(alignment: .leading, spacing: 1) {
                Text(hide ? "Where in time?" : r.scene.title).font(luSerif(22, .black)).foregroundStyle(Color(hex: 0x3a2412))
                Text(hide ? "READ THE SCENE" : r.scene.when.uppercased()).font(luFont(13, .heavy)).tracking(1.5)
                    .foregroundStyle(Color(hex: 0x8a5a2a))
            }
            Spacer()
            if r.kind == .two {
                HStack(spacing: 3) {
                    ForEach(0..<2, id: \.self) { i in
                        Image(systemName: i < model.found.count ? "checkmark.circle.fill" : "circle.dashed")
                            .font(.system(size: 20, weight: .bold))
                            .foregroundStyle(Color(hex: i < model.found.count ? 0x3f8a3a : 0x8a5a2a))
                    }
                }
            }
            if model.perQ > 0 { TGHourglass(frac: model.tLeft / model.perQ) }
        }
        .padding(.horizontal, 14).padding(.vertical, 8)
        .background(RoundedRectangle(cornerRadius: 14).fill(Color(hex: 0xf3e3c0).opacity(0.94))
            .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(hex: Lu.goldLine), lineWidth: 2)))
        .shadow(color: .black.opacity(0.25), radius: 4, y: 2)
        // A new scene swaps the sign's words outright (a cross-fade smeared two titles together).
        .transaction { $0.animation = nil }
    }

    /// The Time Guard himself, saying the job — or why, after a zap or a miss; on a "when" round,
    /// the three answers.
    private var caption: some View {
        let r = model.round
        let mood: ForumPerson.Mood = {
            switch model.stage {
            case .asking: return .talk
            case .zapped: return .cheer
            case .missed: return .oops
            }
        }()
        let (text, hex): (String, UInt) = {
            switch model.stage {
            case .asking: return (model.lastWhy.isEmpty ? model.job : "Zapped one! " + model.lastWhy, Lu.inkDark)
            case .zapped: return (r.kind == .when ? "Yes! " + r.whenLine : "Zapped! " + model.lastWhy, 0x2f6a2a)
            case .missed: return (r.kind == .when ? r.whenLine : "That one! " + model.lastWhy, 0x9a3a1a)
            }
        }()
        let shownEmoji: String? = {
            guard model.stage != .asking, r.kind != .when else { return nil }
            return r.items.first { $0.intruder && (model.stage == .zapped || !model.found.contains($0.id)) }?.key
        }()
        return VStack(spacing: 8) {
            if r.kind == .when && model.stage == .asking {
                HStack(spacing: 8) {
                    ForEach(Array(r.whens.enumerated()), id: \.offset) { i, w in
                        Button { model.pickWhen(i) } label: {
                            Text(w).font(luFont(15, .heavy)).foregroundStyle(Color(hex: Lu.inkDark))
                                .multilineTextAlignment(.center).lineLimit(2).minimumScaleFactor(0.7)
                                .padding(.horizontal, 6)
                                .frame(maxWidth: .infinity, minHeight: 58)
                                .background(RoundedRectangle(cornerRadius: 14).fill(Color(hex: 0xf3e3c0))
                                    .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(hex: Lu.goldLine), lineWidth: 2)))
                                .shadow(color: .black.opacity(0.3), radius: 4, y: 2)
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel(w)
                    }
                }
            }
            HStack(alignment: .bottom, spacing: 4) {
                ForumPerson(mood: mood, hat: .helmet, tunic: 0x6a3fa0, skin: 0xf0c49a, size: 84)
                ForumBubble(fill: 0xfdf6e3, tailX: 0.06) {
                    HStack(spacing: 8) {
                        // Right / wrong said by shape too, not only the green / red words.
                        if model.stage == .zapped { AnswerMark(verdict: .right, size: 24) }
                        if case .missed = model.stage { AnswerMark(verdict: .wrong, size: 24) }
                        if let e = shownEmoji { TGThingGlyph(key: e, size: 30) }
                        Text(text).font(luFont(16, .heavy)).foregroundStyle(Color(hex: hex))
                            .lineLimit(3).minimumScaleFactor(0.7)
                        Spacer(minLength: 0)
                    }
                }
                .frame(minHeight: 60)
                .padding(.bottom, 22)
            }
        }
        // No cross-fade of the words (two lines of text overprinted mid-fade).
        .transaction { $0.animation = nil }
    }
}

/// A sand-glass that drains.
private struct TGHourglass: View {
    let frac: Double
    var body: some View {
        HStack(spacing: 6) {
            Text("⏳").font(.system(size: 22))
            ZStack(alignment: .leading) {
                Capsule().fill(Color(hex: 0xd9c49a))
                Capsule().fill(Color(hex: frac < 0.3 ? Lu.coral : 0xc98a2a))
                    .frame(width: 80 * max(0, min(1, frac)))
            }
            .frame(width: 80, height: 10)
        }
    }
}

// MARK: Scene

/// The painted scene, its locals and the things placed in it.
private struct TGSceneView: View {
    @ObservedObject var model: TimeGuardModel
    @State private var shake = 0

    var body: some View {
        GeometryReader { geo in
            let size = geo.size
            let r = model.round
            ZStack(alignment: .topLeading) {
                TGScenePainting(era: r.scene.era)
                    .ludusMirrorBleed()   // sideways tablet: the scene runs on past the column
                    .allowsHitTesting(false)
                locals(r.scene, size)
                ForEach(r.items) { item in
                    let p = tgSlotPoint(item.slot, scene: r.scene, size: size)
                    TGThingView(item: item, size: glyph(item.slot), stage: model.stage,
                                found: model.found.contains(item.id),
                                lamp: r.scene.era == .cave,
                                active: r.kind != .when) { model.tap(item.id) }
                        .position(x: p.x, y: p.y)
                }
            }
            .modifier(TGShake(amount: CGFloat(shake)))
            .onChange(of: model.lastMiss) { _ in withAnimation(.linear(duration: 0.4)) { shake += 1 } }
        }
    }

    private func glyph(_ s: TGSlot) -> CGFloat {
        switch s.kind {
        case .ground: return 56
        case .sky: return 48
        case .water: return 54
        case .wall: return 44
        case .small: return s.hand != nil ? 40 : 44
        }
    }

    /// The scene's locals, dressed for their time: they cheer on a zap and gasp on a miss.
    private func locals(_ scene: TGSceneDef, _ size: CGSize) -> some View {
        let mood: ForumPerson.Mood = {
            switch model.stage {
            case .asking: return .idle
            case .zapped: return .cheer
            case .missed: return .oops
            }
        }()
        return ForEach(Array(scene.locals.enumerated()), id: \.offset) { i, l in
            ForumPerson(mood: mood, hat: l.folk.hat, tunic: l.folk.tunic, skin: l.folk.skin, size: tgPersonSize,
                        beard: l.folk.beard, lookX: -l.side * 0.8)
                .offset(y: model.stage == .zapped ? -10 : 0)
                .animation(.spring(response: 0.28, dampingFraction: 0.35).delay(Double(i) * 0.07), value: model.stage)
                .position(x: l.x * size.width, y: l.y * size.height)
                .allowsHitTesting(false)
        }
    }
}

/// An emoji, or a thing drawn in code ("#amphora").
private struct TGThingGlyph: View {
    let key: String
    let size: CGFloat
    var body: some View {
        if key.hasPrefix("#") {
            TGDrawnThing(key: key, size: size * 1.1)
        } else {
            Text(key).font(.system(size: size))
        }
    }
}

/// One thing in the scene. The intruder spins into a portal on a zap; on a miss the tapped one
/// gets a ✗ and the intruder a glowing ring.
private struct TGThingView: View {
    let item: TGItem
    let size: CGFloat
    let stage: TimeGuardModel.Stage
    let found: Bool
    /// Dark scene: a pool of firelight under each thing so brown animals don't vanish into the rock.
    var lamp = false
    let active: Bool
    let action: () -> Void

    private var zapped: Bool { found }
    private var reveal: Bool { if case .missed = stage { return item.intruder && !found }; return false }
    private var wrongTap: Bool { if case .missed(let t) = stage { return t == item.id }; return false }
    private var faded: Bool { active && stage != .asking && !item.intruder && !wrongTap }

    var body: some View {
        Button(action: action) {
            ZStack {
                if lamp {
                    Circle().fill(RadialGradient(colors: [Color(hex: 0xffd9a0).opacity(0.45), Color(hex: 0xffb060).opacity(0.15), .clear],
                                                 center: .center, startRadius: 0, endRadius: size * 0.8))
                        .frame(width: size * 1.6, height: size * 1.6)
                }
                if item.slot.shadow {
                    Ellipse().fill(Color.black.opacity(0.22)).frame(width: size * 0.9, height: size * 0.2)
                        .offset(y: size * 0.48)
                }
                if zapped {
                    TGPortal(size: size * 1.5)
                    if !LudusMotion.reduced { TGSparks(size: size) }
                }
                if reveal {
                    Circle().stroke(Color(hex: Lu.gold), lineWidth: 5)
                        .frame(width: size * 1.5, height: size * 1.5)
                        .shadow(color: Color(hex: Lu.gold), radius: 8)
                        .transition(LudusMotion.reduced ? .opacity : .scale(scale: 1.8).combined(with: .opacity))
                    // The one that was from the wrong time: ✓ (the answer), not just a gold ring.
                    AnswerMark(verdict: .right, size: 24)
                        .offset(x: -size * 0.5, y: -size * 0.5)
                        .transition(.opacity)
                }
                TGThingGlyph(key: item.key, size: size)
                    .rotationEffect(.degrees(zapped && !LudusMotion.reduced ? 540 : 0))
                    .scaleEffect(zapped ? 0.05 : (reveal ? 1.2 : 1))
                    .opacity(zapped ? 0 : 1)
                if wrongTap {
                    Image(systemName: "xmark.circle.fill").font(.system(size: 24, weight: .bold))
                        .foregroundStyle(.white, Color(hex: Lu.coral))
                        .offset(x: size * 0.45, y: -size * 0.45)
                        .transition(.scale.combined(with: .opacity))
                }
            }
            .frame(width: max(60, size * 1.35), height: max(60, size * 1.35))
            .contentShape(Rectangle())
            .opacity(faded ? 0.6 : 1)
        }
        .buttonStyle(.plain)
        .disabled(!active)
        .accessibilityLabel(item.key.hasPrefix("#") ? String(item.key.dropFirst()) : item.key)
        .accessibilityValue(zapped ? "Zapped" : (reveal ? "From the wrong time" : (wrongTap ? "Wrong" : "")))
        .animation(.easeIn(duration: 0.7), value: zapped)
        .animation(.spring(response: 0.35, dampingFraction: 0.5), value: reveal)
        .animation(.spring(response: 0.3, dampingFraction: 0.5), value: wrongTap)
        .animation(.easeOut(duration: 0.3), value: faded)
    }
}

/// The time-portal: a swirl that opens, spins and closes again.
private struct TGPortal: View {
    let size: CGFloat
    @State private var t = false
    @State private var close = false
    var body: some View {
        Text("🌀").font(.system(size: size))
            .rotationEffect(.degrees(t && !LudusMotion.reduced ? -540 : 0))
            .scaleEffect(close ? 0.01 : (t ? 1.1 : 0.1))
            .onAppear {
                withAnimation(.easeOut(duration: 0.9)) { t = true }
                withAnimation(.easeIn(duration: 0.35).delay(0.95)) { close = true }
            }
    }
}

/// A few ✨ flying out of the portal.
private struct TGSparks: View {
    let size: CGFloat
    @State private var out = false
    var body: some View {
        ZStack {
            ForEach(0..<6, id: \.self) { i in
                let a = Double(i) / 6 * 2 * .pi
                Text(i.isMultiple(of: 2) ? "✨" : "⭐️").font(.system(size: 18))
                    .offset(x: out ? cos(a) * size : 0, y: out ? sin(a) * size : 0)
                    .opacity(out ? 0 : 1)
            }
        }
        .onAppear { withAnimation(.easeOut(duration: 0.9)) { out = true } }
    }
}

private struct TGShake: GeometryEffect {
    var amount: CGFloat
    var animatableData: CGFloat { get { amount } set { amount = newValue } }
    func effectValue(size: CGSize) -> ProjectionTransform {
        guard !LudusMotion.reduced else { return ProjectionTransform(.identity) }   // Reduce Motion: no shake
        return ProjectionTransform(CGAffineTransform(translationX: 9 * sin(amount * .pi * 6), y: 0))
    }
}
