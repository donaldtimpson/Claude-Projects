import SwiftUI

// MARK: - Critter Sort (Vesuvius · Science — animal classes)
//
// A cart rolls into the Emperor's menagerie with one animal at a time. Around the sandy courtyard
// stand the animal houses — MAMMAL, BIRD, FISH, REPTILE, AMPHIBIAN, then INSECT, ARACHNID and
// OTHER. SWIPE (fling) the animal toward its house and it sails across in an arc; or tap a house.
// Right: it hops in, the house cheers, and it peeks out of the door. Wrong: it bounces off the
// door, then trots into the RIGHT house with the reason ("A bat is a MAMMAL: it flies, but it has
// fur and feeds its babies milk"), so a miss always teaches.
//
// Each house's roof shows the FEATURE that decides it — a tuft of fur, a feather, gill slits, dry
// scales, a drop for damp skin, six legs on three body parts, eight legs on two — never an animal
// (a frog on the AMPHIBIAN roof would just be the answer). Animals with no emoji (platypus,
// seahorse, newt, axolotl, salamander, centipede, tick) are drawn, never shown as a bare word.
//
// Continuous difficulty (all off `d`):
//   • houses open one at a time: mammal + bird at the start, fish d≈2, reptile d≈3, amphibian
//     d≈4, insect d≈5, arachnid + OTHER d≈6 (a house never closes within a run); the newest house
//     gets extra visitors;
//   • the tricky ones (bat, whale, penguin, shark, sea turtle, axolotl…) fade in from d≈4.5; the
//     traps (spider, crab, worm, snail, centipede, octopus — "bugs" that aren't insects) once
//     OTHER is open;
//   • names under the pictures fade in from d≈1.6;
//   • from d≈7 some animals come as a MYSTERY: a crate and three clues ("has fur · lays eggs ·
//     feeds its babies milk") — sort it by the clues, then the platypus climbs out;
//   • a patience bar appears at d≈7.8 (15 s, 0.8 after the mysteries arrive) and shortens to 7 s by
//     d≈10. It sits FULL until the question has been said, then starts to drain.
//
// Each animal comes with a question, shown and read aloud for pre-readers ("Is the goat a mammal
// or a bird?"; with five houses or more, "Which house does the goat go in?"); 🔊 repeats it.
// `chSelfCheck` (DEBUG, printed with LUDUS_SELFCHECK) checks every animal's class, reason and art.

private struct CHouse: Identifiable, Equatable {
    let id: String, title: String, feature: String, tint: UInt, why: String
}

private let chHouses: [CHouse] = [
    CHouse(id: "mammal", title: "MAMMAL", feature: "fur · milk", tint: 0xc8553d, why: "has fur or hair and feeds its babies milk"),
    CHouse(id: "bird", title: "BIRD", feature: "feathers", tint: 0x3f86c6, why: "has feathers and lays eggs"),
    CHouse(id: "fish", title: "FISH", feature: "gills · fins", tint: 0x2a9d8f, why: "breathes with gills and swims with fins"),
    CHouse(id: "reptile", title: "REPTILE", feature: "dry scales", tint: 0x6a8f2e, why: "has dry, scaly skin"),
    CHouse(id: "amphibian", title: "AMPHIBIAN", feature: "damp skin", tint: 0xc99a1e, why: "has smooth, damp skin and starts life in water"),
    CHouse(id: "insect", title: "INSECT", feature: "6 legs", tint: 0x8a5ab8, why: "has 6 legs and 3 body parts"),
    CHouse(id: "arachnid", title: "ARACHNID", feature: "8 legs", tint: 0x5a4a7a, why: "has 8 legs and 2 body parts"),
    CHouse(id: "other", title: "OTHER", feature: "none fit", tint: 0x7a7468, why: "fits none of the other houses"),
]
/// When each house opens (d).
private let chOpens: [Double] = [0, 0, 2, 3, 4, 5, 6, 6]

private struct CCritter: Equatable {
    let emoji: String              // "" = drawn (see CritterArt)
    let name: String
    let cls: String
    var hue = 0.0
    var tricky: String? = nil      // the special reason for a tricky one
    var clues: [String] = []       // mystery-crate clues (true, and enough to sort it)
}

private func c(_ e: String, _ n: String, _ k: String, hue: Double = 0, _ t: String? = nil, clues: [String] = []) -> CCritter {
    CCritter(emoji: e, name: n, cls: k, hue: hue, tricky: t, clues: clues)
}

private let chCritters: [CCritter] = [
    // Mammals
    c("🐕", "dog", "mammal"), c("🐈", "cat", "mammal"), c("🐄", "cow", "mammal"), c("🐖", "pig", "mammal"),
    c("🐎", "horse", "mammal"), c("🐇", "rabbit", "mammal"), c("🐘", "elephant", "mammal"), c("🐁", "mouse", "mammal"),
    c("🐒", "monkey", "mammal"), c("🦒", "giraffe", "mammal"), c("🐅", "tiger", "mammal"), c("🦓", "zebra", "mammal"),
    c("🐑", "sheep", "mammal"), c("🐐", "goat", "mammal"), c("🦔", "hedgehog", "mammal"), c("🐿️", "squirrel", "mammal"),
    c("🦇", "bat", "mammal", "it flies, but it has fur and feeds its babies milk",
      clues: ["flies at night", "has fur", "feeds its babies milk"]),
    c("🐋", "whale", "mammal", "it lives in the sea, but breathes air and feeds its babies milk",
      clues: ["lives in the sea", "breathes air", "feeds its babies milk"]),
    c("🐬", "dolphin", "mammal", "it swims, but breathes air and feeds its babies milk",
      clues: ["swims", "breathes air through a blowhole", "feeds its babies milk"]),
    c("🦭", "seal", "mammal", "it swims, but has fur and feeds its babies milk"),
    c("🦦", "otter", "mammal", "it swims, but has thick fur and feeds its babies milk"),
    c("", "platypus", "mammal", "it lays eggs, but it has fur and feeds its babies milk",
      clues: ["has fur", "lays eggs", "feeds its babies milk"]),
    // Birds
    c("🐓", "rooster", "bird"), c("🦆", "duck", "bird"), c("🦉", "owl", "bird"), c("🦜", "parrot", "bird"),
    c("🦅", "eagle", "bird"), c("🦢", "swan", "bird"), c("🦩", "flamingo", "bird"), c("🦚", "peacock", "bird"),
    c("🕊️", "dove", "bird"), c("🦃", "turkey", "bird"),
    c("🐧", "penguin", "bird", "it can't fly, but it has feathers and lays eggs",
      clues: ["can't fly", "swims", "has feathers"]),
    c("🦤", "dodo", "bird", "it couldn't fly, but it had feathers and laid eggs"),
    // Fish
    c("🐠", "clownfish", "fish"), c("🐡", "pufferfish", "fish"), c("🐟", "trout", "fish"),
    c("🦈", "shark", "fish", "some sharks are as big as a bus, but a shark breathes with gills and swims with fins",
      clues: ["can grow as big as a bus", "breathes with gills", "has fins"]),
    c("", "seahorse", "fish", "it looks like a little horse, but it breathes with gills and has fins",
      clues: ["looks like a tiny horse", "breathes with gills", "has fins"]),
    // Reptiles
    c("🐍", "snake", "reptile"), c("🦎", "lizard", "reptile"), c("🐢", "tortoise", "reptile"), c("🐊", "crocodile", "reptile"),
    c("🐢", "sea turtle", "reptile", hue: 40, "it lives in the sea, but has dry, scaly skin and breathes air",
      clues: ["lives in the sea", "breathes air", "has dry, scaly skin"]),
    c("🦎", "chameleon", "reptile", hue: 90, "it changes color, but it has dry, scaly skin",
      clues: ["changes color", "has dry, scaly skin", "lays eggs on land"]),
    // Amphibians
    c("🐸", "frog", "amphibian"),
    c("🐸", "toad", "amphibian", hue: -60, "its skin is dry and bumpy, but it starts life as a tadpole in water",
      clues: ["has bumpy skin", "hops", "starts life as a tadpole"]),
    c("", "newt", "amphibian"),
    c("", "axolotl", "amphibian",
      "it lives in water all its life and keeps its gills, but it has smooth, damp skin and legs — it's a kind of salamander",
      clues: ["keeps its gills all its life", "has legs", "has smooth, damp skin"]),
    c("", "salamander", "amphibian", "it looks like a lizard, but has smooth, damp skin with no scales",
      clues: ["looks like a lizard", "has smooth, damp skin", "lays its eggs in water"]),
    // Insects
    c("🐝", "bee", "insect"), c("🐜", "ant", "insect"), c("🦋", "butterfly", "insect"), c("🐞", "ladybug", "insect"),
    c("🪲", "beetle", "insect"), c("🦗", "grasshopper", "insect"), c("🪰", "fly", "insect"), c("🦟", "mosquito", "insect"),
    c("🐛", "caterpillar", "insect", "its stubby back legs fool you, but it has 6 true legs — it's a young butterfly or moth",
      clues: ["has lots of stubby legs", "has only 6 true legs", "grows into a butterfly"]),
    // Arachnids
    c("🕷️", "spider", "arachnid", "it looks like a bug, but it has 8 legs and 2 body parts — not an insect",
      clues: ["has 8 legs", "has 2 body parts", "spins silk"]),
    c("🦂", "scorpion", "arachnid", "its big claws aren't legs — it has 8 legs, like a spider",
      clues: ["has 8 legs", "has big claws", "has a stinging tail"]),
    c("", "tick", "arachnid", "it's tiny, but it has 8 legs — an arachnid, like a spider",
      clues: ["tiny", "has 8 legs", "drinks blood"]),
    // Neither vertebrates nor insects nor arachnids: the traps
    c("🦀", "crab", "other", "it has 10 legs and a hard shell — it's a crustacean, not an insect or an arachnid",
      clues: ["has 10 legs", "has a hard shell", "has no backbone"]),
    c("🦞", "lobster", "other", "it has 10 legs and a hard shell — it's a crustacean"),
    c("🪱", "worm", "other", "it has no legs at all — a worm is not an insect"),
    c("🐌", "snail", "other", "it has a shell and no legs — a snail is a mollusk, not an insect"),
    c("🐙", "octopus", "other", "it has 8 arms, not legs, and no bones at all — it's a mollusk, not an arachnid",
      clues: ["has 8 arms", "has no bones at all", "lives in the sea"]),
    c("", "centipede", "other", "it has far more than 6 legs — one pair on every body part; it's not an insect",
      clues: ["has a long body", "has lots and lots of legs", "has no backbone"]),
]

/// Which animals are drawn (no emoji) — `CritterArt` must draw every one of them.
private let chDrawn: Set<String> = ["platypus", "seahorse", "newt", "axolotl", "salamander", "centipede", "tick"]

#if DEBUG
private func chSelfCheck() -> String? {
    let ids = Set(chHouses.map(\.id))
    if chOpens.count != chHouses.count { return "opens vs houses" }
    for h in chHouses where !chCritters.contains(where: { $0.cls == h.id }) { return "empty house \(h.id)" }
    for x in chCritters {
        if !ids.contains(x.cls) { return "\(x.name): unknown class" }
        if x.emoji.isEmpty && !chDrawn.contains(x.name) { return "\(x.name): no picture" }
        if x.cls == "other" && x.tricky == nil { return "\(x.name): OTHER needs a reason" }
        if let t = x.tricky, t.contains("like a frog") { return "\(x.name): circular reason" }
        if !x.clues.isEmpty && x.clues.count < 2 { return "\(x.name): too few clues" }
        // A clue must not just name the answer.
        for k in x.clues where k.lowercased().contains(x.cls) || k.lowercased().contains(x.name) { return "\(x.name): clue gives it away" }
    }
    // The classic sorting facts, re-asserted independently of the table above.
    let truth: [String: String] = ["bat": "mammal", "whale": "mammal", "dolphin": "mammal", "platypus": "mammal",
                                   "penguin": "bird", "shark": "fish", "seahorse": "fish", "sea turtle": "reptile",
                                   "axolotl": "amphibian", "salamander": "amphibian", "newt": "amphibian", "toad": "amphibian",
                                   "spider": "arachnid", "scorpion": "arachnid", "tick": "arachnid", "caterpillar": "insect",
                                   "crab": "other", "octopus": "other", "worm": "other", "snail": "other", "centipede": "other"]
    for (n, k) in truth where chCritters.first(where: { $0.name == n })?.cls != k { return "\(n) is not \(k)" }
    if Set(chCritters.map(\.name)).count != chCritters.count { return "duplicate name" }
    return nil
}
#endif

// MARK: Model

@MainActor
private final class CritterModel: ArcadeModel {
    enum Stage: Equatable { case waiting, flying(String), home, bounced(String), walking }
    @Published var houses: [CHouse] = []
    @Published var critter = chCritters[0]
    @Published var stage: Stage = .waiting
    @Published var mystery = false
    @Published var roundID = 0
    @Published var lesson: String?
    @Published var news: String?
    @Published var deadline: Date?
    @Published var patience: Double = 0
    @Published var prompt = ""
    @Published var cheers = 0
    /// The last animal sorted into each house (it peeks out of the door).
    @Published var residents: [String: CCritter] = [:]
    /// Houses opened so far this run — a resume or "keep going" after a laurel never closes one,
    /// even if a miss eased `d` back below its opening point.
    private var maxOpened = 0
    private let clock = VesRunClock()
    private var recent: [String] = []
    private var timeout: DispatchWorkItem?
    #if DEBUG
    private static let checked: Bool = {
        let bad = LudusDice.quietly { chSelfCheck() }
        if ProcessInfo.processInfo.environment["LUDUS_SELFCHECK"] != nil { print("SELFCHECK critterSort: \(bad ?? "OK")") }
        if let bad { assertionFailure("Critter Sort self-check: \(bad)") }
        return true
    }()
    #endif

    /// About 75 s a level for a child: ~6 s a critter at I → 8 s by VI: 10 a level (60–80 s).
    override func perLevel(_ level: Int) -> Int { 10 }

    init() {
        super.init(key: GameID.critterSort.rawValue)
        #if DEBUG
        _ = CritterModel.checked
        #endif
    }

    var namesAlpha: Double { ramp(0, 1, from: 1.4, to: 2.2) }

    override func onBegin() {
        clock.reset()
        let fresh = score == 0 && den == 0
        if fresh { maxOpened = 0; residents = [:] }
        houses = Array(chHouses.prefix(maxOpened))
        recent = []
        openHouses(announce: false)
        serve()
    }

    /// Opens every house whose time has come (never closes one). Returns the news line.
    @discardableResult
    private func openHouses(announce: Bool) -> String? {
        let n = max(houses.count, maxOpened, chOpens.filter { $0 <= d }.count)
        maxOpened = n
        guard n > houses.count else { return nil }
        let added = Array(chHouses[houses.count..<n])
        withAnimation(.spring(response: 0.5, dampingFraction: 0.7)) { houses = Array(chHouses.prefix(n)) }
        guard announce else { return nil }
        let names = added.map { $0.title }.joined(separator: " and ")
        news = added.count > 1 ? "New houses: \(names)!" : "New house: \(names)!"
        Sfx.play(.sparkle)
        clock.after(2.6) { self.news = nil }
        return added.map { $0.title.lowercased() }.joined(separator: " and ")
    }

    private func serve() {
        let announced = openHouses(announce: roundID > 0)
        roundID += 1
        let open = houses.map(\.id)
        let pool = chCritters.filter { open.contains($0.cls) && !recent.contains($0.name) }
        let tricky = pool.filter { $0.tricky != nil && ($0.cls != "other" || d >= 6.3) }
        let plain = pool.filter { $0.tricky == nil }
        var pick: CCritter
        if !tricky.isEmpty, chance(0.6, from: 4.5, to: 8) {
            pick = tricky.dicePick()!
        } else if let newest = open.last, open.count > 2, LudusDice.unit() < 0.35,
                  let p = pool.filter({ $0.cls == newest && ($0.cls != "other" || d >= 6.3) }).dicePick() {
            pick = p
        } else {
            // Even over the open classes (not by how many animals each has). OTHER only holds traps.
            let cls = open.filter { $0 != "other" }.dicePick()!
            pick = plain.filter { $0.cls == cls }.dicePick() ?? pool.filter { $0.cls == cls }.dicePick() ?? pool.dicePick()!
        }
        critter = pick
        recent = Array((recent + [pick.name]).suffix(8))
        mystery = !pick.clues.isEmpty && chance(0.5, from: 7, to: 9)
        stage = .waiting
        lesson = nil
        prompt = question(pick)
        // Patience (none below d≈7.8). The clock starts once the question has been said; until then
        // the bar shows full.
        timeout?.cancel()
        deadline = nil
        patience = d >= 7.8 ? paced(ramp(15, 7, from: 7.8, to: 10)) : 0   // relaxed timing: more patience
        let id = roundID
        let lead = announced.map { "New house\($0.contains(" and ") ? "s" : ""): \($0)! " } ?? ""
        let spoken = mystery ? "Mystery animal! It " + pick.clues.map(clueSentence).joined(separator: ", it ") + ". Which house?" : prompt
        LibraryVoice.say(lead + spoken) { [weak self] in
            guard let self, self.roundID == id else { return }
            self.askedFor = id
            guard self.patience > 0 else { return }
            self.startClock(round: id)
        }
    }

    /// "has fur" → "has fur"; "tiny" → "is tiny".
    private func clueSentence(_ k: String) -> String {
        let verbs = ["has", "lays", "feeds", "flies", "lives", "breathes", "swims", "can", "keeps", "looks", "changes",
                     "starts", "hops", "spins", "drinks", "grows"]
        return verbs.contains(where: { k.hasPrefix($0) }) ? k : "is " + k
    }

    /// "Is the goat a mammal or a bird?" — or, with five houses or more, "Which house does the goat
    /// go in?" (a mystery: "Mystery animal! Which house?")
    private func question(_ c: CCritter) -> String {
        if mystery { return "Mystery animal! Which house?" }
        let names = houses.map { ($0.id == "amphibian" || $0.id == "insect" || $0.id == "arachnid" ? "an " : "a ") + $0.id }
        guard names.count <= 4 else { return "Which house does the \(c.name) go in?" }
        let list = names.count == 2 ? names.joined(separator: " or ")
                                    : names.dropLast().joined(separator: ", ") + " or " + names.last!
        return "Is the \(c.name) \(list)?"
    }

    private func startClock(round id: Int) {
        guard phase == .playing, stage == .waiting else { return }
        deadline = Date().addingTimeInterval(patience)
        let item = DispatchWorkItem { [weak self] in
            guard let self, self.roundID == id, self.stage == .waiting, self.phase == .playing else { return }
            self.wrong(nil)
        }
        timeout = item
        DispatchQueue.main.asyncAfter(deadline: .now() + patience, execute: item)
    }

    /// 🔊: ask again (a clock still waiting keeps waiting).
    func sayAgain() {
        LibraryVoice.say(mystery ? "Mystery animal! It " + critter.clues.map(clueSentence).joined(separator: ", it ") + ". Which house?" : prompt)
    }

    /// Send the animal to house `id` (a swipe, a tap on a house, and the bot all land here).
    func send(to id: String) {
        guard phase == .playing, stage == .waiting, houses.contains(where: { $0.id == id }) else { return }
        timeout?.cancel(); deadline = nil
        Sfx.play(.whoosh)
        withAnimation(.easeOut(duration: 0.45)) { stage = .flying(id) }
        if id == critter.cls {
            clock.after(0.45) {
                withAnimation(.spring(response: 0.3, dampingFraction: 0.5)) { self.stage = .home }
                self.cheers += 1
                Sfx.play(.pop)
                self.hit()
                if self.mystery { self.lesson = "It was \(self.article(self.critter.name)) \(self.critter.name)!" }
                self.clock.after(self.mystery ? 1.6 : 0.9) { self.next() }
            }
        } else {
            clock.after(0.45) { self.wrong(id) }
        }
    }

    private func article(_ w: String) -> String { "aeiou".contains(w.first!) ? "an" : "a" }

    private func wrong(_ id: String?) {
        Sfx.play(.thud)
        withAnimation(.spring(response: 0.35, dampingFraction: 0.45)) { stage = .bounced(id ?? "") }
        let last = miss(reason: id == nil ? "Too slow!" : "Out of hearts!", delay: 3.0)
        let h = chHouses.first { $0.id == critter.cls }!
        let art = article(critter.name).capitalized
        let reason = critter.tricky ?? "it " + h.why
        let end = reason.last.map { ".!?".contains($0) } == true ? "" : "."
        lesson = h.id == "other" ? "\(art) \(critter.name) goes in OTHER: \(reason)\(end)"
                                 : "\(art) \(critter.name) is \(article(h.id)) \(h.title): \(reason)\(end)"
        clock.after(0.9) {
            Sfx.play(.whoosh)
            withAnimation(.easeInOut(duration: 0.9)) { self.stage = .walking }
        }
        if !last { clock.after(3.6) { self.next() } }
    }

    private func next() {
        guard phase == .playing else { return }
        residents[critter.cls] = critter
        withAnimation(.easeInOut(duration: 0.3)) { serve() }
    }

    /// The round whose question has been said: a mystery's clues are spoken, so the autoplayer
    /// waits for them there.
    private var askedFor = -1
    override var botReady: Bool { stage != .waiting || !mystery || askedFor == roundID }
    override func botAct(correct: Bool) {
        guard stage == .waiting else { return }
        if correct { send(to: critter.cls) }
        else if let w = houses.filter({ $0.id != critter.cls }).botPick() { send(to: w.id) }
    }
}

// MARK: Views

struct CritterSwipeView: View {
    let onClose: () -> Void
    @StateObject private var model = CritterModel()

    var body: some View {
        ArcadeShell(model: model,
                    spec: GameID.critterSort.spec ?? GameSpec(title: "Critter Sort", mechanic: "", premise: "", game: .critterSort),
                    accent: Lu.mint, onClose: onClose,
                    backdrop: { Courtyard(paused: model.phase != .playing) }) {
            CritterPlay(model: model)
        }
    }
}

private struct CritterPlay: View {
    @ObservedObject var model: CritterModel
    @State private var drag: CGSize = .zero
    /// The animal + name tag's unscaled height (measured), so at home it can sit above the sign.
    @State private var critterH: CGFloat = 140
    /// The question bar's measured height (one line ≈ 46, two ≈ 60).
    @State private var promptH: CGFloat = 46
    /// Sideways tablet: the HUD is in the rails, so the question can sit higher and run a little
    /// past the column's edges (between the rails' buttons).
    @Environment(\.ludusColumnBleed) private var bleed

    var body: some View {
        GeometryReader { g in
            let W = g.size.width, H = g.size.height
            let center = CGPoint(x: W / 2, y: H * 0.66)
            let size = houseSize
            // The question bar hangs from just under the HUD (it grows downward when it wraps to two
            // lines, never up into the HUD); the top houses' roofs stay clear of it.
            let promptTop: CGFloat = bleed > 0 ? 72 : 56
            let minY: CGFloat = promptTop + promptH + 10 + size.height / 2
            let spots = houseSpots(W: W, H: H, center: center).map { CGPoint(x: $0.x, y: max($0.y, minY)) }
            ZStack {
                // houses
                ForEach(Array(model.houses.enumerated()), id: \.element.id) { i, h in
                    HouseView(house: h, state: isTarget(h.id), compact: model.houses.count >= 4,
                              resident: model.residents[h.id])
                        .frame(width: size.width, height: size.height)
                        .position(spots[i])
                        .onTapGesture { model.send(to: h.id) }
                        .accessibilityElement(children: .ignore)
                        .accessibilityLabel("\(h.title). \(h.feature)")
                        .accessibilityAddTraits(.isButton)
                        .accessibilityHint("Double-tap to send the animal here")
                        .transition(.scale(scale: 0.2).combined(with: .opacity))
                }
                // the cart + the animal
                CartView().frame(width: 150, height: 70).position(x: center.x, y: center.y + 58)
                critterView
                    .position(critterPos(spots: spots, center: center))
                    .gesture(
                        DragGesture(minimumDistance: 4)
                            .onChanged { v in if model.stage == .waiting { drag = v.translation } }
                            .onEnded { v in
                                guard model.stage == .waiting else { return }
                                let dx = v.predictedEndTranslation.width, dy = v.predictedEndTranslation.height
                                if hypot(dx, dy) > 40, let id = aim(dx: dx, dy: dy, spots: spots, center: center) {
                                    drag = .zero
                                    model.send(to: id)
                                } else {
                                    withAnimation(.spring(response: 0.35, dampingFraction: 0.55)) { drag = .zero }
                                }
                            }
                    )
                    .onChange(of: model.roundID) { _ in drag = .zero }
                VesBurst(trigger: model.cheers, emojis: ["✨", "⭐️", "💛", "🎉"], radius: 90, size: 26)
                    .position(model.houses.firstIndex { $0.id == model.critter.cls }.map { spots[$0] } ?? center)
                // the question
                HStack(spacing: 8) {
                    LibrarySpeakerButton(size: 36) { model.sayAgain() }
                    Text(model.prompt).font(luSerif(18, .black)).foregroundStyle(Color(hex: 0x2a1a08))
                        .multilineTextAlignment(.leading).lineLimit(2).minimumScaleFactor(0.7)
                        // A new question replaces the old at once: a crossfade laid the two
                        // sentences over each other in the pill.
                        .transaction { $0.animation = nil }
                }
                .padding(.leading, 6).padding(.trailing, 14).padding(.vertical, 5)
                .background(Capsule().fill(Color(hex: 0xfff6e0).opacity(0.95))
                    .overlay(Capsule().stroke(Color(hex: 0x9c7b33), lineWidth: 2)))
                .background(GeometryReader { p in
                    Color.clear.onAppear { promptH = p.size.height }
                        .onChange(of: p.size.height) { promptH = $0 }
                })
                .frame(maxWidth: W - 24 + 2 * min(bleed, 48))
                .position(x: W / 2, y: promptTop + promptH / 2)
                .opacity(model.stage == .waiting ? 1 : 0.8)
                // patience (full while the question is being asked)
                if model.patience > 0, model.deadline != nil || model.stage == .waiting {
                    TimelineView(.animation(minimumInterval: 0.1, paused: model.deadline == nil || model.phase != .playing)) { tl in
                        let left = model.deadline.map { min(1, max(0, $0.timeIntervalSince(tl.date)) / max(0.1, model.patience)) } ?? 1
                        ZStack(alignment: .leading) {
                            Capsule().fill(Color.black.opacity(0.25))
                            Capsule().fill(Color(hex: left < 0.3 ? Lu.coral : Lu.mint)).frame(width: 150 * left)
                        }
                        .frame(width: 150, height: 10)
                    }
                    .position(x: center.x, y: center.y + 104)
                }
                // lesson / news
                if let text = model.lesson ?? model.news {
                    Text(text).font(luFont(17, .heavy)).foregroundStyle(Color(hex: 0x2a1a08))
                        .multilineTextAlignment(.center).lineLimit(3).minimumScaleFactor(0.7)
                        .padding(.horizontal, 14).padding(.vertical, 8)
                        .background(RoundedRectangle(cornerRadius: 16).fill(Color(hex: model.lesson != nil ? 0xfff3d0 : 0xd6f5c8))
                            .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(hex: 0x9c7b33), lineWidth: 2)))
                        .frame(maxWidth: W - 32)
                        .position(x: W / 2, y: H - 46)
                        .transition(.scale(scale: 0.8).combined(with: .opacity))
                }
            }
            .animation(.spring(response: 0.3, dampingFraction: 0.7), value: model.lesson)
        }
    }

    private var houseSize: CGSize {
        switch model.houses.count {
        case ...3: return CGSize(width: 120, height: 136)
        case 4...5: return CGSize(width: 96, height: 118)
        default: return CGSize(width: 82, height: 104)
        }
    }

    /// Houses stand on an arc over the cart; with six or more the arc reaches down past the cart's
    /// sides so every house keeps its own direction to fling at.
    private func houseSpots(W: CGFloat, H: CGFloat, center: CGPoint) -> [CGPoint] {
        let n = model.houses.count
        // Six or more: a horseshoe — up the left side, across the top, down the right side.
        let shoe: [Int: [(CGFloat, CGFloat)]] = [
            6: [(0.13, 0.80), (0.15, 0.46), (0.37, 0.22), (0.63, 0.22), (0.85, 0.46), (0.87, 0.80)],
            7: [(0.13, 0.80), (0.13, 0.54), (0.24, 0.27), (0.5, 0.2), (0.76, 0.27), (0.87, 0.54), (0.87, 0.80)],
            8: [(0.13, 0.80), (0.13, 0.58), (0.17, 0.35), (0.37, 0.2), (0.63, 0.2), (0.83, 0.35), (0.87, 0.58), (0.87, 0.80)],
        ]
        if let s = shoe[n] {
            let m = houseSize.width / 2 + 4
            return s.map { CGPoint(x: min(W - m, max(m, W * $0.0)), y: H * $0.1) }
        }
        // (On a wide screen the arc stops short of the edges instead of pinning houses to them.)
        let rx = min(W / 2 - houseSize.width / 2 - 8, W * 0.32), ry = H * 0.44
        return (0..<n).map { i in
            let a = n <= 1 ? Double.pi / 2 : Double.pi - Double(i) * Double.pi / Double(n - 1)
            let lift: CGFloat = n == 2 ? H * 0.16 : 0    // two houses sit a little higher than the cart
            return CGPoint(x: center.x + rx * CGFloat(cos(a)), y: center.y - ry * CGFloat(sin(a)) - lift)
        }
    }

    /// The house a fling points at: the smallest angle between the swipe and the house direction.
    private func aim(dx: CGFloat, dy: CGFloat, spots: [CGPoint], center: CGPoint) -> String? {
        let a = atan2(dy, dx)
        var best: (String, CGFloat)?
        for (i, h) in model.houses.enumerated() {
            let s = spots[i]
            let b = atan2(s.y - center.y, s.x - center.x)
            var diff = abs(a - b); if diff > .pi { diff = 2 * .pi - diff }
            if best == nil || diff < best!.1 { best = (h.id, diff) }
        }
        return best?.0
    }

    private func isTarget(_ id: String) -> HouseView.Mark {
        switch model.stage {
        case .home: return id == model.critter.cls ? .right : .plain
        case .bounced(let w): return id == w ? .wrong : .plain
        case .walking: return id == model.critter.cls ? .right : .plain
        default: return .plain
        }
    }

    private func critterPos(spots: [CGPoint], center: CGPoint) -> CGPoint {
        func spot(_ id: String) -> CGPoint {
            model.houses.firstIndex { $0.id == id }.map { spots[$0] } ?? center
        }
        switch model.stage {
        case .waiting:
            // A mystery crate (with its clue chips) sits higher, clear of the cart.
            let lift: CGFloat = model.mystery ? 52 : 0
            return CGPoint(x: center.x + drag.width * 0.6, y: center.y - lift + drag.height * 0.6)
        case .flying(let id): return atHome(spot(id))     // lands in the doorway, already small
        case .home, .walking: return atHome(spot(model.critter.cls))
        case .bounced(let id):
            guard !id.isEmpty else { return center }
            // Two-thirds of the way there, its name tag (at 0.8) ending above that house's sign, so
            // the tag never covers what the house is called.
            let s = spot(id)
            let sign: CGFloat = model.houses.count >= 4 ? 36 : 42
            let signTop = s.y + houseSize.height / 2 - sign - 4
            return CGPoint(x: (s.x * 2 + center.x) / 3, y: min((s.y * 2 + center.y) / 3 + 20, signTop - critterH * 0.8 / 2))
        }
    }

    /// Home, the animal (shrunk to 0.45) stands in the doorway with its name tag ending just above
    /// the house's sign (title + feature band), so the tag never covers what the house is called.
    private func atHome(_ s: CGPoint) -> CGPoint {
        let compact = model.houses.count >= 4
        let sign: CGFloat = compact ? 36 : 42          // the coloured band at the house's foot
        let bottom = s.y + houseSize.height / 2 - sign - 3
        return CGPoint(x: s.x, y: bottom - critterH * 0.45 / 2)
    }

    private var critterView: some View {
        let cr = model.critter
        let inHouse: Bool
        switch model.stage { case .home, .walking, .flying: inHouse = true; default: inHouse = false }
        let hidden = model.mystery && model.stage != .home && model.stage != .walking
        return VStack(spacing: 2) {
            if hidden {
                MysteryCrate(clues: cr.clues)
            } else {
                CritterPicture(critter: cr, size: 92)
                    .scaleEffect(x: -1)        // face into the courtyard
                    .shadow(color: .black.opacity(0.25), radius: 0, x: 0, y: 4)
                Text(cr.name.capitalized)
                    .font(luSerif(20, .black)).foregroundStyle(Color(hex: 0x2a1a08))
                    .padding(.horizontal, 12).padding(.vertical, 2)
                    .background(RoundedRectangle(cornerRadius: 10).fill(Color(hex: 0xfff6e0))
                        .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color(hex: 0x9c7b33), lineWidth: 2)))
                    .opacity(model.mystery ? 1 : model.namesAlpha)
            }
        }
        .background(GeometryReader { g in
            Color.clear.onAppear { critterH = g.size.height }
                .onChange(of: g.size.height) { critterH = $0 }
        })
        .scaleEffect(inHouse ? 0.45 : (model.stage == .waiting ? 1 : 0.8))
        .rotationEffect(.degrees(model.stage == .waiting ? Double(drag.width) / 12 : 0))
        .modifier(VesShake(amount: 10, shakes: 3, beats: model.stage.isBounce ? 1 : 0))
        .contentShape(Rectangle().inset(by: -20))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(model.mystery ? "Mystery animal: " + model.critter.clues.joined(separator: ", ") : model.critter.name)
    }
}

private extension CritterModel.Stage {
    var isBounce: Bool { if case .bounced = self { return true }; return false }
}

/// An animal's picture: its emoji (hue-shifted for look-alikes) or, with no emoji, its drawing.
private struct CritterPicture: View {
    let critter: CCritter
    let size: CGFloat
    var body: some View {
        if critter.emoji.isEmpty {
            CritterArt(name: critter.name).frame(width: size * 1.25, height: size)
        } else {
            Text(critter.emoji).font(.system(size: size)).hueRotation(.degrees(critter.hue))
        }
    }
}

/// The mystery: a slatted crate with "?" and the clue chips.
private struct MysteryCrate: View {
    let clues: [String]
    var body: some View {
        VStack(spacing: 6) {
            ZStack {
                RoundedRectangle(cornerRadius: 8).fill(LinearGradient(colors: [Color(hex: 0xc58b4e), Color(hex: 0x8a5528)], startPoint: .top, endPoint: .bottom))
                VStack(spacing: 10) { ForEach(0..<3, id: \.self) { _ in Rectangle().fill(Color(hex: 0x5a3416)).frame(height: 3) } }
                Text("?").font(luSerif(46, .black)).foregroundStyle(Color(hex: 0xfff1d6))
                    .shadow(color: .black.opacity(0.4), radius: 0, y: 2)
            }
            .frame(width: 84, height: 70)
            .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color(hex: 0x4a2a10), lineWidth: 2.5))
            VStack(spacing: 4) {
                ForEach(clues, id: \.self) { k in
                    Text(k).font(luFont(13, .heavy)).foregroundStyle(Color(hex: 0x2a1a08))
                        .lineLimit(1).minimumScaleFactor(0.7)
                        .padding(.horizontal, 9).padding(.vertical, 3)
                        .background(Capsule().fill(Color(hex: 0xfff6e0)).overlay(Capsule().stroke(Color(hex: 0x9c7b33), lineWidth: 1.5)))
                }
            }
            .frame(maxWidth: 190)
        }
    }
}

/// A little Roman animal house: a pediment roof with the class's FEATURE, columns, an arched door
/// (the last animal sorted in peeks out), the sign.
private struct HouseView: View {
    enum Mark { case plain, right, wrong }
    let house: CHouse
    let state: Mark
    let compact: Bool
    let resident: CCritter?
    var body: some View {
        let tint = Color(hex: house.tint)
        VStack(spacing: 0) {
            ZStack {
                Roof().fill(luShade(house.tint, -30))
                FeatureGlyph(id: house.id)
                    .frame(width: compact ? 26 : 30, height: compact ? 18 : 20)
                    .offset(y: 4)
            }
            .frame(height: compact ? 26 : 30)
            ZStack {
                Rectangle().fill(LinearGradient(colors: [Color(hex: 0xf6ead2), Color(hex: 0xe2d2b2)], startPoint: .top, endPoint: .bottom))
                HStack { Rectangle().fill(Color(hex: 0xd2c19f)).frame(width: 6); Spacer(); Rectangle().fill(Color(hex: 0xd2c19f)).frame(width: 6) }
                    .padding(.horizontal, 6)
                DoorArch().fill(Color(hex: 0x3a2414)).frame(width: compact ? 34 : 40, height: compact ? 38 : 46)
                    .frame(maxHeight: .infinity, alignment: .bottom)
                if let r = resident {
                    CritterPicture(critter: r, size: compact ? 24 : 28)
                        .frame(maxHeight: .infinity, alignment: .bottom)
                        .padding(.bottom, 2)
                        .transition(.scale.combined(with: .opacity))
                        .id(r.name)
                }
            }
            VStack(spacing: 0) {
                Text(house.title).font(luFont(compact ? 13 : 16, .black)).foregroundStyle(.white)
                    .lineLimit(1).minimumScaleFactor(0.75).allowsTightening(true)
                Text(house.feature).font(luFont(13, .bold)).foregroundStyle(.white.opacity(0.92))
                    .lineLimit(1).minimumScaleFactor(compact ? 0.75 : 0.8).allowsTightening(true)
            }
            .padding(.horizontal, 3).padding(.vertical, 3)
            .frame(maxWidth: .infinity)
            .background(tint)
        }
        .clipShape(RoundedRectangle(cornerRadius: 8))
        .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color(hex: state == .right ? Lu.mint : state == .wrong ? Lu.coral : 0x7a5a2a),
                                                          lineWidth: state == .plain ? 2 : 5))
        .shadow(color: state == .right ? Color(hex: Lu.mint).opacity(0.9) : .black.opacity(0.25), radius: state == .right ? 14 : 3, y: 3)
        // Right / wrong as ✓ / ✗ too, not by the border's colour alone.
        .answerMark(state == .right ? .right : (state == .wrong ? .wrong : nil), size: compact ? 24 : 28)
        .scaleEffect(state == .right ? 1.08 : 1)
        .animation(.spring(response: 0.3, dampingFraction: 0.5), value: state)
        .animation(.spring(response: 0.4, dampingFraction: 0.6), value: resident?.name)
    }
}

/// The deciding feature, drawn small for the roof: fur, a feather, gill slits, dry scales, a drop
/// (damp skin), 6 legs on 3 body parts, 8 legs on 2, "?" for OTHER.
private struct FeatureGlyph: View {
    let id: String
    var body: some View {
        Canvas { c, s in
            let W = s.width, H = s.height
            let ink = Color(hex: 0xfff1d6)
            func line(_ a: CGPoint, _ b: CGPoint, _ w: CGFloat = 1.6) {
                var p = Path(); p.move(to: a); p.addLine(to: b); c.stroke(p, with: .color(ink), lineWidth: w)
            }
            switch id {
            case "mammal":          // a tuft of fur
                for i in 0..<6 {
                    let x = W * (0.15 + CGFloat(i) * 0.14)
                    var p = Path(); p.move(to: CGPoint(x: x, y: H * 0.95))
                    p.addQuadCurve(to: CGPoint(x: x + W * 0.08, y: H * 0.1), control: CGPoint(x: x - W * 0.1, y: H * 0.45))
                    c.stroke(p, with: .color(ink), style: StrokeStyle(lineWidth: 1.8, lineCap: .round))
                }
            case "bird":            // a feather
                var p = Path(); p.move(to: CGPoint(x: W * 0.15, y: H * 0.95))
                p.addQuadCurve(to: CGPoint(x: W * 0.85, y: H * 0.05), control: CGPoint(x: W * 0.35, y: H * 0.2))
                p.addQuadCurve(to: CGPoint(x: W * 0.15, y: H * 0.95), control: CGPoint(x: W * 0.8, y: H * 0.75))
                c.fill(p, with: .color(ink.opacity(0.9)))
                line(CGPoint(x: W * 0.1, y: H), CGPoint(x: W * 0.8, y: H * 0.12), 1.2)
            case "fish":            // three gill slits
                for i in 0..<3 {
                    var p = Path(); let x = W * (0.3 + CGFloat(i) * 0.18)
                    p.move(to: CGPoint(x: x, y: H * 0.05))
                    p.addQuadCurve(to: CGPoint(x: x, y: H * 0.95), control: CGPoint(x: x + W * 0.16, y: H * 0.5))
                    c.stroke(p, with: .color(ink), style: StrokeStyle(lineWidth: 2, lineCap: .round))
                }
            case "reptile":         // overlapping scales
                for row in 0..<2 {
                    for i in 0..<4 {
                        let x = W * (0.08 + CGFloat(i) * 0.22) + (row == 1 ? W * 0.11 : 0), y = H * (0.15 + CGFloat(row) * 0.42)
                        var p = Path()
                        p.addArc(center: CGPoint(x: x + W * 0.1, y: y), radius: W * 0.1, startAngle: .degrees(0), endAngle: .degrees(180), clockwise: false)
                        c.stroke(p, with: .color(ink), lineWidth: 1.6)
                    }
                }
            case "amphibian":       // a drop: damp skin
                var p = Path()
                p.move(to: CGPoint(x: W * 0.5, y: 0))
                p.addQuadCurve(to: CGPoint(x: W * 0.5, y: H), control: CGPoint(x: W * 0.05, y: H * 0.95))
                p.addQuadCurve(to: CGPoint(x: W * 0.5, y: 0), control: CGPoint(x: W * 0.95, y: H * 0.95))
                c.fill(p, with: .color(Color(hex: 0x9fd8f5)))
                c.stroke(p, with: .color(ink), lineWidth: 1.2)
            case "insect", "arachnid":   // body parts in a row, legs out from the middle one
                let parts = id == "insect" ? 3 : 2
                let pairs = id == "insect" ? 3 : 4
                let pw = W * (id == "insect" ? 0.2 : 0.28)
                let x0 = W / 2 - pw * CGFloat(parts) / 2
                for i in 0..<parts {
                    c.fill(Path(ellipseIn: CGRect(x: x0 + CGFloat(i) * pw, y: H * 0.32, width: pw, height: H * 0.36)), with: .color(ink))
                }
                let mid = id == "insect" ? x0 + pw * 1.5 : x0 + pw * 0.5
                for k in 0..<pairs {
                    let x = mid + (CGFloat(k) - CGFloat(pairs - 1) / 2) * W * 0.09
                    line(CGPoint(x: x, y: H * 0.4), CGPoint(x: x + (CGFloat(k) - 1) * W * 0.06, y: 0))
                    line(CGPoint(x: x, y: H * 0.6), CGPoint(x: x + (CGFloat(k) - 1) * W * 0.06, y: H))
                }
            default:
                c.draw(Text("?").font(luFont(H * 0.95, .black)).foregroundColor(ink), at: CGPoint(x: W / 2, y: H / 2))
            }
        }
    }
}

/// Drawings for the animals with no emoji. All side-on, facing left (the picture is mirrored to
/// face into the courtyard).
private struct CritterArt: View {
    let name: String
    var body: some View {
        Canvas { c, s in
            let W = s.width, H = s.height
            func P(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: x * W, y: y * H) }
            func oval(_ x: CGFloat, _ y: CGFloat, _ w: CGFloat, _ h: CGFloat, _ col: Color) {
                c.fill(Path(ellipseIn: CGRect(x: x * W, y: y * H, width: w * W, height: h * H)), with: .color(col))
            }
            func eye(_ x: CGFloat, _ y: CGFloat, _ r: CGFloat = 0.05) {
                oval(x - r, y - r, 2 * r, 2 * r * W / H, .white)
                oval(x - r * 0.5, y - r * 0.4, r, r * W / H, .black)
            }
            switch name {
            case "newt", "salamander", "axolotl":
                let body: Color = name == "newt" ? Color(hex: 0x7a5a32) : name == "salamander" ? Color(hex: 0x1e1c1a) : Color(hex: 0xf2a8b8)
                // tail
                var tail = Path()
                tail.move(to: P(0.6, 0.48)); tail.addQuadCurve(to: P(1.0, 0.5), control: P(0.85, 0.36))
                tail.addQuadCurve(to: P(0.6, 0.66), control: P(0.85, 0.62)); tail.closeSubpath()
                c.fill(tail, with: .color(body))
                // legs
                for (x, y) in [(0.28, 0.62), (0.38, 0.62), (0.56, 0.62), (0.66, 0.62)] as [(CGFloat, CGFloat)] {
                    var l = Path(); l.move(to: P(x, y)); l.addLine(to: P(x - 0.04, y + 0.2))
                    c.stroke(l, with: .color(body), style: StrokeStyle(lineWidth: 0.05 * H, lineCap: .round))
                }
                oval(0.22, 0.42, 0.5, 0.26, body)                // body
                if name == "newt" { oval(0.26, 0.56, 0.42, 0.1, Color(hex: 0xf08a2a)) }   // orange belly
                oval(0.04, 0.38, 0.26, 0.24, body)               // head
                if name == "salamander" {
                    for (x, y) in [(0.1, 0.4), (0.3, 0.45), (0.45, 0.5), (0.58, 0.44), (0.75, 0.48)] as [(CGFloat, CGFloat)] {
                        oval(x, y, 0.08, 0.09, Color(hex: 0xf5c518))
                    }
                }
                if name == "axolotl" {
                    // three feathery gills each side of the head
                    for k in 0..<3 {
                        let a = Double(k - 1) * 0.5 - 1.5
                        var g = Path(); g.move(to: P(0.22, 0.42))
                        g.addLine(to: CGPoint(x: 0.22 * W + CGFloat(cos(a)) * 0.2 * W, y: 0.42 * H + CGFloat(sin(a)) * 0.34 * H))
                        c.stroke(g, with: .color(Color(hex: 0xd8436a)), style: StrokeStyle(lineWidth: 0.05 * H, lineCap: .round))
                    }
                    var smile = Path(); smile.move(to: P(0.06, 0.53)); smile.addQuadCurve(to: P(0.16, 0.55), control: P(0.1, 0.6))
                    c.stroke(smile, with: .color(Color(hex: 0x8a2a44)), lineWidth: 1.5)
                }
                eye(0.13, 0.46, 0.035)
            case "platypus":
                // flat beaver tail
                oval(0.68, 0.46, 0.32, 0.18, Color(hex: 0x4a3222))
                oval(0.2, 0.34, 0.6, 0.38, Color(hex: 0x7a5232))   // body
                // webbed feet
                for x in [0.3, 0.6] as [CGFloat] { oval(x, 0.66, 0.14, 0.12, Color(hex: 0x3a2a1e)) }
                oval(0.1, 0.36, 0.22, 0.26, Color(hex: 0x7a5232))  // head
                // duck bill
                var bill = Path()
                bill.addRoundedRect(in: CGRect(x: 0, y: 0.42 * H, width: 0.18 * W, height: 0.14 * H), cornerSize: CGSize(width: 0.06 * W, height: 0.06 * H))
                c.fill(bill, with: .color(Color(hex: 0x2c2a2a)))
                eye(0.2, 0.44, 0.03)
            case "seahorse":
                let col = Color(hex: 0xf0a040)
                // curled tail
                var t = Path()
                t.move(to: P(0.52, 0.62)); t.addQuadCurve(to: P(0.62, 0.92), control: P(0.4, 0.86))
                t.addQuadCurve(to: P(0.74, 0.8), control: P(0.76, 0.95))
                t.addQuadCurve(to: P(0.66, 0.76), control: P(0.72, 0.72))
                c.stroke(t, with: .color(col), style: StrokeStyle(lineWidth: 0.07 * W, lineCap: .round))
                oval(0.4, 0.3, 0.26, 0.4, col)                      // belly
                oval(0.4, 0.06, 0.24, 0.22, col)                    // head
                var snout = Path()
                snout.addRoundedRect(in: CGRect(x: 0.2 * W, y: 0.13 * H, width: 0.24 * W, height: 0.07 * H), cornerSize: CGSize(width: 4, height: 4))
                c.fill(snout, with: .color(col))
                // dorsal fin
                var fin = Path(); fin.move(to: P(0.66, 0.36)); fin.addLine(to: P(0.8, 0.42)); fin.addLine(to: P(0.66, 0.52)); fin.closeSubpath()
                c.fill(fin, with: .color(Color(hex: 0xf7d080)))
                for i in 0..<4 { var r = Path(); r.move(to: P(0.42, 0.36 + CGFloat(i) * 0.08)); r.addLine(to: P(0.64, 0.36 + CGFloat(i) * 0.08)); c.stroke(r, with: .color(Color(hex: 0xc07020)), lineWidth: 1.2) }
                eye(0.5, 0.15, 0.035)
            case "centipede":
                let col = Color(hex: 0xb5452a)
                for i in 0..<9 {
                    let x = 0.1 + CGFloat(i) * 0.09
                    let y = 0.45 + CGFloat(sin(Double(i) * 0.8)) * 0.06
                    for side in [-1.0, 1.0] as [CGFloat] {
                        var l = Path(); l.move(to: P(x + 0.04, y + 0.06)); l.addLine(to: P(x + 0.02, y + 0.06 + side * 0.2))
                        c.stroke(l, with: .color(Color(hex: 0x6a2a1a)), lineWidth: 1.6)
                    }
                    oval(x, y - 0.02, 0.1, 0.16, col)
                }
                // antennae
                var a = Path(); a.move(to: P(0.12, 0.45)); a.addQuadCurve(to: P(0.0, 0.2), control: P(0.02, 0.4))
                a.move(to: P(0.12, 0.45)); a.addQuadCurve(to: P(0.06, 0.14), control: P(0.12, 0.3))
                c.stroke(a, with: .color(Color(hex: 0x6a2a1a)), lineWidth: 1.6)
            case "tick":
                let col = Color(hex: 0x5a2a1e)
                for k in 0..<4 {
                    for side in [-1.0, 1.0] as [CGFloat] {
                        let x = 0.34 + CGFloat(k) * 0.08
                        var l = Path(); l.move(to: P(x, 0.5)); l.addQuadCurve(to: P(x + (CGFloat(k) - 1.5) * 0.1, 0.5 + side * 0.36), control: P(x + (CGFloat(k) - 1.5) * 0.06, 0.5 + side * 0.3))
                        c.stroke(l, with: .color(col), lineWidth: 2)
                    }
                }
                oval(0.36, 0.26, 0.44, 0.48, Color(hex: 0x7a3a26))
                oval(0.44, 0.32, 0.26, 0.22, Color(hex: 0x3a1e16))
                oval(0.24, 0.4, 0.14, 0.2, col)
            default:
                break
            }
        }
    }
}

private struct Roof: Shape {
    func path(in r: CGRect) -> Path {
        Path { p in
            p.move(to: CGPoint(x: r.minX - 4, y: r.maxY)); p.addLine(to: CGPoint(x: r.midX, y: r.minY))
            p.addLine(to: CGPoint(x: r.maxX + 4, y: r.maxY)); p.closeSubpath()
        }
    }
}

private struct DoorArch: Shape {
    func path(in r: CGRect) -> Path {
        Path { p in
            p.move(to: CGPoint(x: r.minX, y: r.maxY))
            p.addLine(to: CGPoint(x: r.minX, y: r.minY + r.width / 2))
            p.addArc(center: CGPoint(x: r.midX, y: r.minY + r.width / 2), radius: r.width / 2, startAngle: .degrees(180), endAngle: .degrees(0), clockwise: false)
            p.addLine(to: CGPoint(x: r.maxX, y: r.maxY)); p.closeSubpath()
        }
    }
}

/// The wooden cart the animals arrive on.
private struct CartView: View {
    var body: some View {
        ZStack {
            RoundedRectangle(cornerRadius: 6).fill(LinearGradient(colors: [Color(hex: 0xb07a45), Color(hex: 0x7a4a22)], startPoint: .top, endPoint: .bottom))
                .frame(height: 30).offset(y: -8)
                .overlay(HStack(spacing: 22) { ForEach(0..<5, id: \.self) { _ in Rectangle().fill(Color(hex: 0x5a3416)).frame(width: 2, height: 26) } }.offset(y: -8))
            HStack(spacing: 70) {
                ForEach(0..<2, id: \.self) { _ in
                    Circle().stroke(Color(hex: 0x4a2a10), lineWidth: 6).frame(width: 34, height: 34)
                        .overlay(Circle().fill(Color(hex: 0x4a2a10)).frame(width: 8))
                }
            }
            .offset(y: 16)
        }
    }
}

/// The menagerie courtyard: sand, a mosaic, a wall with Vesuvius peeking over and doves on it,
/// potted palms and bay trees, a fountain basin, a hay pile, a keeper's bucket.
private struct Courtyard: View {
    var paused = false
    var body: some View {
        GeometryReader { g in
            let W = g.size.width, H = g.size.height
            ZStack {
                LinearGradient(colors: [Color(hex: 0x9fd3ee), Color(hex: 0xd9eef5)], startPoint: .top, endPoint: .center)
                VesMountain(smoke: true, tint: 0x8a7c88, paused: paused).frame(width: W * 0.7, height: H * 0.14).position(x: W * 0.62, y: H * 0.13)
                // cypresses behind the wall
                ForEach(0..<4, id: \.self) { i in
                    Capsule().fill(Color(hex: 0x3e6b3a)).frame(width: 14, height: 56 + CGFloat(i % 2) * 14)
                        .position(x: W * (0.08 + CGFloat(i) * 0.1), y: H * 0.17 - CGFloat(i % 2) * 6)
                }
                // courtyard wall
                Rectangle().fill(LinearGradient(colors: [Color(hex: 0xd99b6c), Color(hex: 0xb9784a)], startPoint: .top, endPoint: .bottom))
                    .frame(height: H * 0.1).position(x: W / 2, y: H * 0.23)
                Rectangle().fill(Color(hex: 0x8a4a2a)).frame(height: 6).position(x: W / 2, y: H * 0.18)
                // arched niches along the wall
                HStack(spacing: W / 9) {
                    ForEach(0..<5, id: \.self) { _ in
                        RoundedRectangle(cornerRadius: 14).fill(Color(hex: 0x9a5a34).opacity(0.55)).frame(width: 26, height: H * 0.06)
                    }
                }
                .position(x: W / 2, y: H * 0.235)
                // doves on the wall top
                ForEach(0..<3, id: \.self) { i in
                    Text("🕊️").font(.system(size: 16)).scaleEffect(x: i == 1 ? -1 : 1)
                        .position(x: W * (0.2 + CGFloat(i) * 0.31), y: H * 0.18 - 9)
                }
                // sand
                Rectangle().fill(LinearGradient(colors: [Color(hex: 0xf0d9a8), Color(hex: 0xe2c48a)], startPoint: .top, endPoint: .bottom))
                    .frame(height: H * 0.73).position(x: W / 2, y: H * 0.645)
                // circular mosaic in the middle
                Circle().stroke(Color(hex: 0x2f5d8a).opacity(0.5), style: StrokeStyle(lineWidth: 10, dash: [8, 5]))
                    .frame(width: W * 0.62, height: W * 0.62).scaleEffect(x: 1, y: 0.55).position(x: W / 2, y: H * 0.72)
                Circle().stroke(Color(hex: 0xb5523b).opacity(0.45), style: StrokeStyle(lineWidth: 6, dash: [6, 4]))
                    .frame(width: W * 0.48, height: W * 0.48).scaleEffect(x: 1, y: 0.55).position(x: W / 2, y: H * 0.72)
                // fountain basin, middle of the courtyard
                ZStack {
                    Ellipse().fill(Color(hex: 0xcfc3aa)).frame(width: 96, height: 34)
                    Ellipse().fill(Color(hex: 0x6fb6dc)).frame(width: 80, height: 24).offset(y: -2)
                    Capsule().fill(Color(hex: 0xe6dcc7)).frame(width: 10, height: 26).offset(y: -16)
                    Circle().fill(Color.white.opacity(0.75)).frame(width: 14).offset(y: -30)
                }
                .position(x: W / 2, y: H * 0.43)
                // potted palms in the corners, bay trees by the wall
                ForEach([0.07, 0.93] as [CGFloat], id: \.self) { x in
                    VStack(spacing: -6) {
                        Text("🌴").font(.system(size: 44))
                        PotShape().fill(Color(hex: 0xb5523b)).frame(width: 34, height: 26)
                    }
                    .position(x: W * x, y: H * 0.9)
                }
                // (out by the wall's ends: at 0.3 / 0.7 they poked through the intro's "Critter Sort")
                ForEach([0.12, 0.88] as [CGFloat], id: \.self) { x in
                    VStack(spacing: -4) {
                        Text("🌳").font(.system(size: 26))
                        PotShape().fill(Color(hex: 0xa04a34)).frame(width: 20, height: 14)
                    }
                    .position(x: W * x, y: H * 0.315)
                }
                // a hay pile and the keeper's bucket
                Text("🌾").font(.system(size: 22)).position(x: W * 0.2, y: H * 0.965)
                Text("🪣").font(.system(size: 20)).position(x: W * 0.8, y: H * 0.965)
                // footprints
                ForEach(0..<6, id: \.self) { i in
                    Text("🐾").font(.system(size: 14)).opacity(0.18)
                        .position(x: W * (0.2 + CGFloat(i) * 0.12), y: H * (0.95 - CGFloat(i % 2) * 0.02))
                }
            }
        }
    }
}

/// A plant pot (wide rim, tapering).
private struct PotShape: Shape {
    func path(in r: CGRect) -> Path {
        Path { p in
            p.move(to: CGPoint(x: r.minX, y: r.minY)); p.addLine(to: CGPoint(x: r.maxX, y: r.minY))
            p.addLine(to: CGPoint(x: r.maxX - r.width * 0.18, y: r.maxY)); p.addLine(to: CGPoint(x: r.minX + r.width * 0.18, y: r.maxY))
            p.closeSubpath()
        }
    }
}
