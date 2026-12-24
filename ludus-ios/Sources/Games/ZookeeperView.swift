import SwiftUI

// MARK: - Zookeeper's Breakfast (Vesuvius · Science — food chains and food webs)
//
// Feeding time at the Emperor's menagerie. Drag (or tap) the right food to the hungry animal: it
// munches happily — or spits the wrong food back out ("Yuck!") and the right one is shown going in.
// Then the menagerie's food chains and webs: fill the gap in a chain, follow a web's arrows ("What
// does the owl eat?"), sort living things into producers / consumers / decomposers, and at the top
// think a step further: "What if all the foxes vanish? What happens to the rabbits?"
//
// Continuous difficulty (all off `d`):
//   • round kinds fade in by `tier` (old kinds stay as review): feeding → food-chain gaps (d≈2.6)
//     → reading a food web's arrows (d≈4) → producer / consumer / decomposer (d≈5) → "what if…?"
//     ripples through a chain (d≈6.2; the two-steps-away question from d≈7.2);
//   • feeding offers 2 foods at first, up to 4 by d≈4.5. At first the wrong foods are from the other
//     kingdom (meat for a cow, carrots for a tiger); from d≈2 to d≈4 they turn into SAME-kingdom
//     foods the animal still never eats (a koala gets eucalyptus or bamboo, a panda bamboo or
//     eucalyptus, an anteater ants or fish), and the specialists (koala, giant panda, anteater,
//     flamingo, blue whale, bee, butterfly, beaver) join after the level-I faces;
//   • words under the pictures from d≈1.5; chain choices 3 → 4. No clock at any level.
//
// Every round's question is shown at the top and read aloud for pre-readers; 🔊 repeats it. A new
// question appears only together with its board (the old board fades out first).
//
// One right answer, by construction: every wrong food is hand-listed per animal as one it doesn't
// eat; chain gaps are filled only by organisms whose role cannot fit (see `chainRound`); web
// questions are asked only where the web has exactly one arrow to follow, with hand-picked wrong
// answers that are untrue in real life too. `zkSelfCheck` (DEBUG; printed with LUDUS_SELFCHECK)
// re-checks thousands of rounds against those tables.

// MARK: Foods

private struct Food: Equatable {
    let emoji: String
    let name: String          // under the picture
    let plant: Bool
    let said: String          // in a sentence: "The owl eats mice"
}
private func pf(_ e: String, _ n: String, _ s: String? = nil) -> Food { Food(emoji: e, name: n, plant: true, said: s ?? n) }
private func af(_ e: String, _ n: String, _ s: String? = nil) -> Food { Food(emoji: e, name: n, plant: false, said: s ?? n) }

private enum F {
    static let grass = pf("🌾", "grass"), hay = pf("🌾", "hay"), leaves = pf("🍃", "leaves")
    static let euc = pf("🌿", "eucalyptus", "eucalyptus leaves"), bamboo = pf("🎋", "bamboo")
    static let nectar = pf("🌸", "nectar", "flower nectar"), bark = pf("🪵", "tree bark")
    static let acorns = pf("🌰", "acorns"), banana = pf("🍌", "banana", "bananas")
    static let apple = pf("🍎", "apple", "apples"), carrot = pf("🥕", "carrot", "carrots"), cactus = pf("🌵", "cactus")
    static let meat = af("🥩", "meat"), fish = af("🐟", "fish"), mouse = af("🐭", "mouse", "mice")
    static let fly = af("🪰", "fly", "flies"), ants = af("🐜", "ants"), krill = af("🦐", "krill")
    static let shrimp = af("🦐", "tiny shrimp"), squid = af("🦑", "squid")
}
private let herbFar = [F.meat, F.fish, F.mouse, F.fly]
private let carnFar = [F.carrot, F.banana, F.apple, F.bamboo]

/// An animal at the feeding round: its food, wrong foods from its OWN kingdom it never eats
/// (`near`), wrong foods from the other kingdom (`far`), and its fact line.
private struct Eater {
    let emoji: String, name: String
    let food: Food
    var near: [Food] = []
    var far: [Food]
    var easy = false
    var fact: String? = nil
}

private let eaters: [Eater] = [
    // Plant-eaters. Rabbits really live on grass and hay (carrots are only an occasional treat).
    Eater(emoji: "🐇", name: "rabbit", food: F.grass, far: herbFar, easy: true),
    Eater(emoji: "🐄", name: "cow", food: F.hay, far: herbFar, easy: true),
    Eater(emoji: "🐎", name: "horse", food: F.hay, far: herbFar, easy: true),
    Eater(emoji: "🦒", name: "giraffe", food: F.leaves, far: herbFar, easy: true,
          fact: "Giraffes reach up high to eat tree leaves"),
    Eater(emoji: "🐘", name: "elephant", food: F.hay, far: herbFar),
    Eater(emoji: "🦓", name: "zebra", food: F.grass, far: herbFar),
    Eater(emoji: "🦘", name: "kangaroo", food: F.grass, far: herbFar),
    Eater(emoji: "🐐", name: "goat", food: F.hay, far: herbFar),
    Eater(emoji: "🐼", name: "giant panda", food: F.bamboo, near: [F.euc, F.nectar, F.cactus], far: [F.ants, F.fly, F.krill], easy: true,
          fact: "Giant pandas eat almost nothing but bamboo — for about 12 hours a day"),
    Eater(emoji: "🐨", name: "koala", food: F.euc, near: [F.bamboo, F.grass, F.banana, F.acorns], far: [F.meat, F.fish, F.ants],
          fact: "Koalas eat almost nothing but eucalyptus leaves"),
    Eater(emoji: "🦫", name: "beaver", food: F.bark, near: [F.nectar, F.cactus], far: [F.fish, F.meat, F.ants],
          fact: "Beavers gnaw tree bark and twigs — they don't eat fish"),
    Eater(emoji: "🐝", name: "honeybee", food: F.nectar, near: [F.leaves, F.grass, F.bark], far: [F.meat, F.fish],
          fact: "Bees drink flower nectar and turn it into honey"),
    Eater(emoji: "🦋", name: "butterfly", food: F.nectar, near: [F.leaves, F.grass, F.acorns], far: [F.meat, F.fish],
          fact: "Butterflies sip nectar — it's their caterpillars that munch leaves"),
    Eater(emoji: "🐛", name: "caterpillar", food: F.leaves, near: [F.nectar], far: [F.meat, F.fish, F.mouse],
          fact: "Caterpillars munch leaves — they grow up into butterflies or moths"),
    // Meat-eaters.
    Eater(emoji: "🐅", name: "tiger", food: F.meat, near: [F.ants, F.fly, F.krill], far: carnFar, easy: true),
    Eater(emoji: "🐆", name: "leopard", food: F.meat, near: [F.ants, F.krill], far: carnFar, easy: true),
    Eater(emoji: "🦈", name: "shark", food: F.fish, near: [F.ants, F.fly], far: carnFar, easy: true),
    Eater(emoji: "🐧", name: "penguin", food: F.fish, near: [F.mouse, F.ants], far: carnFar, easy: true),
    Eater(emoji: "🦭", name: "seal", food: F.fish, near: [F.mouse, F.ants], far: carnFar),
    Eater(emoji: "🐬", name: "dolphin", food: F.fish, near: [F.mouse, F.ants], far: carnFar),
    Eater(emoji: "🦉", name: "owl", food: F.mouse, near: [F.krill], far: carnFar),
    Eater(emoji: "🐍", name: "snake", food: F.mouse, near: [F.krill], far: carnFar),
    Eater(emoji: "🐸", name: "frog", food: F.fly, near: [F.meat, F.krill], far: carnFar,
          fact: "Frogs snap up flies with their long, sticky tongues"),
    Eater(emoji: "🕷️", name: "spider", food: F.fly, near: [F.krill, F.meat], far: carnFar,
          fact: "Spiders catch flies in their silk webs"),
    Eater(emoji: "🦅", name: "sea eagle", food: F.fish, near: [F.ants, F.krill], far: carnFar,
          fact: "Sea eagles swoop down and snatch fish from the water"),
    Eater(emoji: "", name: "anteater", food: F.ants, near: [F.fish, F.mouse, F.meat, F.krill], far: [F.bamboo, F.hay],
          fact: "A giant anteater licks up thousands of ants with its long, sticky tongue"),
    Eater(emoji: "🦩", name: "flamingo", food: F.shrimp, near: [F.mouse, F.meat], far: [F.bamboo, F.banana, F.carrot],
          fact: "Flamingos eat tiny shrimp and algae — that's what turns them pink"),
    Eater(emoji: "🐋", name: "blue whale", food: F.krill, near: [F.squid, F.meat], far: [F.bamboo, F.grass],
          fact: "The blue whale — the biggest animal ever — eats tiny krill"),
]

private typealias Org = (emoji: String, name: String)

/// Food chains, producer first; each link is eaten by the next.
private let chains: [[Org]] = [
    [("🌾", "grass"), ("🐰", "rabbit"), ("🦊", "fox")],
    [("🌾", "grass"), ("🦓", "zebra"), ("🦁", "lion")],
    [("🍃", "leaves"), ("🦒", "giraffe"), ("🦁", "lion")],
    [("🍃", "leaves"), ("🐛", "caterpillar"), ("🐦", "bird")],
    [("🌾", "grain"), ("🐭", "mouse"), ("🦉", "owl")],
    [("🌽", "corn"), ("🐔", "chicken"), ("🦊", "fox")],
    [("🌱", "plant"), ("🐌", "snail"), ("🦔", "hedgehog")],
    [("🌱", "plant"), ("🦗", "grasshopper"), ("🐸", "frog"), ("🐍", "snake")],
    [("🌾", "grain"), ("🐭", "mouse"), ("🐍", "snake"), ("🦅", "eagle")],
    [("🌿", "algae"), ("🦐", "krill"), ("🐟", "small fish"), ("🦭", "seal")],
]

/// Wrong-answer pools for chain gaps. Plants can't eat; strict plant-eaters eat no animals;
/// strict meat-eaters eat no plants; and nothing in a chain eats a lion, shark or tiger.
private let chainPlants: [Org] = [("🌾", "grass"), ("🍃", "leaves"), ("🌱", "plant"), ("🌽", "corn"), ("🌻", "sunflower"), ("🌵", "cactus")]
private let strictHerbivores: [Org] = [("🐮", "cow"), ("🐴", "horse"), ("🐰", "rabbit"), ("🦒", "giraffe"), ("🐘", "elephant"), ("🦓", "zebra"), ("🐨", "koala")]
private let strictCarnivores: [Org] = [("🦁", "lion"), ("🐯", "tiger"), ("🦈", "shark"), ("🦉", "owl"), ("🦅", "eagle"), ("🐍", "snake")]
private let bigBeasts: [Org] = [("🦁", "lion"), ("🐯", "tiger"), ("🦈", "shark"), ("🐘", "elephant"), ("🦅", "eagle")]

// MARK: Food webs

private struct WNode { let emoji: String; let name: String; let x: CGFloat; let y: CGFloat }
/// One question on a web: "What does <subject> eat?" (`eats`) or "Who eats <subject>?".
private struct WAsk { let eats: Bool; let subject: Int; let answer: Int; let wrong: [Int] }
private struct FoodWeb {
    let place: String
    let nodes: [WNode]
    let edges: [(Int, Int)]           // food → eater (the arrow points to the one that eats)
    let asks: [WAsk]
}

/// Small real webs. Every arrow is true; a question is asked only where its subject has exactly
/// one arrow to follow, and its wrong answers are untrue in the wild too (no owl eats grass).
private let webs: [FoodWeb] = [
    FoodWeb(place: "meadow",
            nodes: [WNode(emoji: "🌾", name: "grass", x: 0.5, y: 0.86), WNode(emoji: "🐰", name: "rabbit", x: 0.2, y: 0.5),
                    WNode(emoji: "🐭", name: "mouse", x: 0.8, y: 0.5), WNode(emoji: "🦊", name: "fox", x: 0.2, y: 0.14),
                    WNode(emoji: "🦉", name: "owl", x: 0.8, y: 0.14)],
            edges: [(0, 1), (0, 2), (1, 3), (2, 3), (2, 4)],
            asks: [WAsk(eats: true, subject: 4, answer: 2, wrong: [0, 3]),
                   WAsk(eats: false, subject: 1, answer: 3, wrong: [2, 0]),
                   WAsk(eats: true, subject: 1, answer: 0, wrong: [3, 4])]),
    FoodWeb(place: "pond",
            nodes: [WNode(emoji: "🌿", name: "pondweed", x: 0.2, y: 0.86), WNode(emoji: "🌸", name: "flower", x: 0.8, y: 0.86),
                    WNode(emoji: "🐌", name: "snail", x: 0.2, y: 0.5), WNode(emoji: "🦟", name: "mosquito", x: 0.8, y: 0.56),
                    WNode(emoji: "🦆", name: "duck", x: 0.2, y: 0.14), WNode(emoji: "🐸", name: "frog", x: 0.55, y: 0.32),
                    WNode(emoji: "🐍", name: "snake", x: 0.82, y: 0.12)],
            edges: [(0, 2), (0, 4), (2, 4), (1, 3), (3, 5), (5, 6)],
            asks: [WAsk(eats: true, subject: 6, answer: 5, wrong: [0, 1]),
                   WAsk(eats: true, subject: 5, answer: 3, wrong: [0, 1]),
                   WAsk(eats: false, subject: 2, answer: 4, wrong: [1, 3]),
                   WAsk(eats: false, subject: 3, answer: 5, wrong: [2, 1])]),
    FoodWeb(place: "savanna",
            nodes: [WNode(emoji: "🌾", name: "grass", x: 0.22, y: 0.86), WNode(emoji: "🌳", name: "acacia tree", x: 0.78, y: 0.86),
                    WNode(emoji: "🦓", name: "zebra", x: 0.22, y: 0.5), WNode(emoji: "🦒", name: "giraffe", x: 0.78, y: 0.5),
                    WNode(emoji: "🦁", name: "lion", x: 0.5, y: 0.14)],
            edges: [(0, 2), (1, 3), (2, 4), (3, 4)],
            asks: [WAsk(eats: true, subject: 3, answer: 1, wrong: [2, 4]),
                   WAsk(eats: true, subject: 2, answer: 0, wrong: [4, 3]),
                   WAsk(eats: false, subject: 2, answer: 4, wrong: [3, 0])]),
    FoodWeb(place: "ocean",
            nodes: [WNode(emoji: "🌿", name: "algae", x: 0.5, y: 0.88), WNode(emoji: "🦐", name: "krill", x: 0.5, y: 0.6),
                    WNode(emoji: "🐟", name: "fish", x: 0.18, y: 0.42), WNode(emoji: "🐋", name: "blue whale", x: 0.82, y: 0.34),
                    WNode(emoji: "🐧", name: "penguin", x: 0.22, y: 0.12), WNode(emoji: "🦭", name: "leopard seal", x: 0.62, y: 0.1)],
            edges: [(0, 1), (1, 2), (1, 3), (2, 4), (4, 5)],
            asks: [WAsk(eats: true, subject: 3, answer: 1, wrong: [5, 4]),
                   WAsk(eats: false, subject: 4, answer: 5, wrong: [1, 0]),
                   WAsk(eats: true, subject: 1, answer: 0, wrong: [3, 5])]),
]

// MARK: "What if…?" chains

private struct RLink { let emoji: String; let one: String; let many: String; let mass: Bool; let plant: Bool }
private func rl(_ e: String, _ one: String, _ many: String, mass: Bool = false, plant: Bool = false) -> RLink {
    RLink(emoji: e, one: one, many: many, mass: mass, plant: plant)
}
private let rippleChains: [[RLink]] = [
    [rl("🌾", "grass", "grass", mass: true, plant: true), rl("🐰", "rabbit", "rabbits"), rl("🦊", "fox", "foxes")],
    [rl("🌾", "grass", "grass", mass: true, plant: true), rl("🦓", "zebra", "zebras"), rl("🦁", "lion", "lions")],
    [rl("🌾", "grain", "grain", mass: true, plant: true), rl("🐭", "mouse", "mice"), rl("🦉", "owl", "owls")],
    [rl("🍃", "leaf", "leaves", plant: true), rl("🐛", "caterpillar", "caterpillars"), rl("🐦", "bird", "birds")],
    [rl("🌱", "plant", "plants", plant: true), rl("🦗", "grasshopper", "grasshoppers"), rl("🐸", "frog", "frogs"), rl("🐍", "snake", "snakes")],
    [rl("🌿", "algae", "algae", mass: true, plant: true), rl("🦐", "krill", "krill"), rl("🐟", "fish", "fish"), rl("🦭", "seal", "seals")],
]

private enum Role: Int { case producer, consumer, decomposer }
/// (emoji, name, role, article) — article "" for mass nouns ("Grass makes its own food").
private let roleThings: [(String, String, Role, String)] = [
    ("🌾", "grass", .producer, ""), ("🌳", "tree", .producer, "a"), ("🌻", "sunflower", .producer, "a"),
    ("🌵", "cactus", .producer, "a"), ("🍀", "clover", .producer, ""), ("🌲", "pine tree", .producer, "a"),
    ("🦁", "lion", .consumer, "a"), ("🐰", "rabbit", .consumer, "a"), ("🐻", "bear", .consumer, "a"),
    ("🐸", "frog", .consumer, "a"), ("🦉", "owl", .consumer, "an"), ("🐮", "cow", .consumer, "a"),
    ("🐟", "fish", .consumer, "a"), ("🦊", "fox", .consumer, "a"),
    ("🍄", "mushroom", .decomposer, "a"), ("🪱", "earthworm", .decomposer, "an"),
]

// MARK: Rounds

private enum ZKKind { case feed, chain, web, roles, ripple }

private struct ZKItem: Identifiable, Equatable { let id: Int; let emoji: String; let label: String }
private struct ZKZone: Identifiable, Equatable { let id: Int; let emoji: String; let title: String; let sub: String }

private struct ZKRound {
    var kind: ZKKind
    var question = ""
    var animal: Org = ("", "")     // feed: the hungry animal
    var tray: [ZKItem]             // what can be dragged / tapped
    var zones: [ZKZone]            // where it can go
    var answerItem: Int
    var answerZone: Int
    var chain: [Org] = []          // chain: the links (the gap's slot is `gap`)
    var gap = 0
    var web: Int? = nil            // web: index into `webs`
    var webAsk: WAsk? = nil
    var ripple: [RLink] = []       // ripple: the chain, the one that vanishes, the one asked about
    var vanished = 0
    var asked = 0
    var lesson: String             // the fact, shown after every answer
}

private let roleZones: [ZKZone] = [
    ZKZone(id: 0, emoji: "☀️", title: "PRODUCER", sub: "makes its own food"),
    ZKZone(id: 1, emoji: "🍴", title: "CONSUMER", sub: "eats other living things"),
    ZKZone(id: 2, emoji: "♻️", title: "DECOMPOSER", sub: "breaks down dead things"),
]

private func cap(_ s: String) -> String { s.prefix(1).uppercased() + s.dropFirst() }

/// A feeding round. Each wrong food is the animal's own `near` (same kingdom) with probability
/// `same`, else one of its `far` foods; `specialists` prefers animals that have near foods.
private func feedRound(easy: Bool, choices: Int, same: Double, specialists: Double, base: Int) -> ZKRound {
    var pool = easy ? eaters.filter(\.easy) : eaters
    if !easy, LudusDice.unit() < specialists { pool = pool.filter { !$0.near.isEmpty } }
    let a = pool.dicePick()!
    var near = a.near.diceShuffled(), far = a.far.diceShuffled()
    var wrong: [Food] = []
    while wrong.count < choices - 1 {
        let useNear = !near.isEmpty && (LudusDice.unit() < same || far.isEmpty)
        let f = useNear ? near.removeFirst() : (far.isEmpty ? nil : far.removeFirst())
        guard let f else { break }
        if f.emoji != a.food.emoji && !wrong.contains(where: { $0.emoji == f.emoji }) { wrong.append(f) }
    }
    let foods = ([a.food] + wrong).diceShuffled()
    let tray = foods.enumerated().map { ZKItem(id: base + $0.offset, emoji: $0.element.emoji, label: $0.element.name) }
    let right = tray.first { $0.emoji == a.food.emoji }!.id
    let fact = a.fact ?? "The \(a.name) eats \(a.food.said)"
    return ZKRound(kind: .feed, question: "What does the \(a.name) eat?", animal: (a.emoji, a.name), tray: tray,
                   zones: [ZKZone(id: 0, emoji: a.emoji, title: a.name, sub: "")],
                   answerItem: right, answerZone: 0,
                   lesson: "\(a.emoji.isEmpty ? "" : a.emoji + " ")\(fact) \(a.food.emoji)")
}

private func roleRound(base: Int) -> ZKRound {
    let role = [Role.producer, .consumer, .decomposer].dicePick()!
    let t = roleThings.filter { $0.2 == role }.dicePick()!
    let z = roleZones[role.rawValue]
    let subject = t.3.isEmpty ? t.1 : "\(t.3) \(t.1)"
    let asked = t.3.isEmpty ? t.1 : "the \(t.1)"
    return ZKRound(kind: .roles, question: "Is \(asked) a producer, a consumer or a decomposer?",
                   tray: [ZKItem(id: base, emoji: t.0, label: t.1)], zones: roleZones,
                   answerItem: base, answerZone: role.rawValue,
                   lesson: "\(t.0) \(cap(subject)) \(z.sub) — a \(z.title.lowercased()).")
}

/// Fill the gap in a food chain. Wrong choices are picked by role so none of them can fit:
/// the first link (a plant) is offered big animals nothing in the chain eats; a plant-eating
/// link is offered plants (they can't eat) and strict meat-eaters (they don't eat plants); a
/// meat-eating link is offered plants and strict plant-eaters (they don't eat animals).
private func chainRound(links: Int?, choices: Int, base: Int) -> ZKRound {
    let pool = chains.filter { links == nil || $0.count == links! }
    let c = pool.dicePick()!
    let gap = LudusDice.below(c.count)
    let right = c[gap]
    let decoys: [Org]
    switch gap {
    case 0: decoys = bigBeasts
    case 1: decoys = chainPlants + strictCarnivores
    default: decoys = chainPlants + strictHerbivores
    }
    let inChain = Set(c.map(\.emoji))
    var picks: [Org] = [right]
    for d in decoys.diceShuffled() where !inChain.contains(d.emoji) && !picks.contains(where: { $0.emoji == d.emoji }) {
        picks.append(d); if picks.count == choices { break }
    }
    picks = picks.diceShuffled()
    let tray = picks.enumerated().map { ZKItem(id: base + $0.offset, emoji: $0.element.emoji, label: $0.element.name) }
    let lesson: String
    if gap + 1 < c.count { lesson = "\(c[gap + 1].emoji) The \(c[gap + 1].name) eats the \(right.name). \(right.emoji)" }
    else { lesson = "\(right.emoji) The \(right.name) eats the \(c[gap - 1].name). \(c[gap - 1].emoji)" }
    return ZKRound(kind: .chain, question: "What fills the gap in the food chain?", tray: tray,
                   zones: [ZKZone(id: 0, emoji: "❓", title: "", sub: "")],
                   answerItem: tray.first { $0.emoji == right.emoji }!.id, answerZone: 0,
                   chain: c, gap: gap, lesson: lesson)
}

/// Read a food web's arrows: "What does the owl eat?" / "Who eats the rabbit?"
private func webRound(base: Int) -> ZKRound {
    let wi = LudusDice.below(webs.count)
    let w = webs[wi]
    let q = w.asks.dicePick()!
    let s = w.nodes[q.subject], a = w.nodes[q.answer]
    let opts = ([q.answer] + q.wrong).diceShuffled()
    let tray = opts.enumerated().map { ZKItem(id: base + $0.offset, emoji: w.nodes[$0.element].emoji, label: w.nodes[$0.element].name) }
    let question = q.eats ? "Follow the arrows: what does the \(s.name) eat?" : "Follow the arrows: who eats the \(s.name)?"
    let lesson = q.eats ? "\(a.emoji) → \(s.emoji)  The \(s.name) eats the \(a.name)."
                        : "\(s.emoji) → \(a.emoji)  The \(a.name) eats the \(s.name)."
    return ZKRound(kind: .web, question: question, tray: tray, zones: [ZKZone(id: 0, emoji: "", title: "", sub: "")],
                   answerItem: tray.first { $0.label == a.name }!.id, answerZone: 0,
                   web: wi, webAsk: q, lesson: lesson)
}

/// "What if…?" Pick what vanishes and what is asked about: the true answer is MORE when the
/// asked-about link lost the thing that ate it (or, two steps away, lost what ate ITS eater),
/// FEWER when it lost its food.
private func rippleOutcome(_ c: [RLink], vanished v: Int, asked a: Int) -> Bool {
    // More? Each step down from the vanished link flips the sign: v−1 → more, v−2 → less …
    // and each step up (v+1) → fewer (lost its food), v+2 → fewer still.
    if a < v { return (v - a) % 2 == 1 }
    return false
}

private func rippleRound(twoSteps: Bool, base: Int) -> ZKRound {
    var options: [(c: [RLink], v: Int, a: Int)] = []
    for c in rippleChains {
        let n = c.count
        options.append((c, n - 1, n - 2))            // top vanishes → its food: more
        options.append((c, 0, 1))                    // producer dies → its eater: fewer
        for k in 1..<(n - 1) {                        // a middle link vanishes
            options.append((c, k, k + 1))            //   its eater: fewer
            options.append((c, k, k - 1))            //   its food: more
        }
        if twoSteps { options.append((c, n - 1, n - 3)); options.append((c, n - 1, n - 3)) }   // top → two down: less
    }
    let o = options.dicePick()!
    let c = o.c, gone = c[o.v], it = c[o.a]
    let more = rippleOutcome(c, vanished: o.v, asked: o.a)
    let verb = gone.plant ? (gone.mass ? "dies" : "die") : (gone.mass ? "vanishes" : "vanish")
    let question = "What if all the \(gone.many) \(verb)? What happens to the \(it.many)?"
    let fewerWord = it.mass ? "Less" : "Fewer"
    let tray = [ZKItem(id: base, emoji: "\(it.emoji)⬆️", label: "More \(it.many)"),
                ZKItem(id: base + 1, emoji: "\(it.emoji)⬇️", label: "\(fewerWord) \(it.many)")].diceShuffled()
    let pron = it.mass ? "it" : "them"
    let lesson: String
    if o.a == o.v - 1 { lesson = "No \(gone.many) to eat \(pron) → more \(it.many)!" }
    else if o.a == o.v + 1 { lesson = "No \(gone.many) to eat → \(fewerWord.lowercased()) \(it.many)!" }
    else {
        let mid = c[o.v - 1]
        lesson = "No \(gone.many) → more \(mid.many) → they eat more \(it.many) → \(fewerWord.lowercased()) \(it.many)!"
    }
    return ZKRound(kind: .ripple, question: question, tray: tray, zones: [ZKZone(id: 0, emoji: "", title: "", sub: "")],
                   answerItem: more ? base : base + 1, answerZone: 0,
                   ripple: c, vanished: o.v, asked: o.a, lesson: lesson)
}

/// The knobs of one round (read off the continuous difficulty `d` by the model).
private struct ZKKnobs {
    var kind = 0             // 0 feed · 1 chain · 2 web · 3 roles · 4 what-if
    var easy = true          // level-I animals only
    var choices = 2          // foods on the tray (feed)
    var same = 0.0           // chance a wrong food is from the animal's own kingdom
    var specialists = 0.0
    var links: Int? = 3      // chain length (nil = any)
    var chainChoices = 3
    var twoSteps = false
}

private func zkRound(_ k: ZKKnobs, base: Int) -> ZKRound {
    switch k.kind {
    case 0: return feedRound(easy: k.easy, choices: k.choices, same: k.same, specialists: k.specialists, base: base)
    case 1: return chainRound(links: k.links, choices: k.chainChoices, base: base)
    case 2: return webRound(base: base)
    case 3: return roleRound(base: base)
    default: return rippleRound(twoSteps: k.twoSteps, base: base)
    }
}

#if DEBUG
/// Each round has exactly one right (item, zone) pair, and every wrong choice is wrong by the
/// rules in the header: checked against the tables, not the generator's own choice.
private func zkSelfCheck() -> String? {
    // The tables themselves.
    for e in eaters {
        if e.near.contains(where: { $0.plant != e.food.plant }) { return "\(e.name): a near food from the other kingdom" }
        if e.far.contains(where: { $0.plant == e.food.plant }) { return "\(e.name): a far food from its own kingdom" }
        if (e.near + e.far).contains(where: { $0.emoji == e.food.emoji }) { return "\(e.name): its own food listed as wrong" }
        if e.near.count + e.far.count < 3 { return "\(e.name): too few wrong foods" }
    }
    for (wi, w) in webs.enumerated() {
        for (a, b) in w.edges where a == b || !w.nodes.indices.contains(a) || !w.nodes.indices.contains(b) { return "web \(wi): bad edge" }
        for q in w.asks {
            let follow = q.eats ? w.edges.filter { $0.1 == q.subject }.map(\.0) : w.edges.filter { $0.0 == q.subject }.map(\.1)
            if follow != [q.answer] { return "web \(w.place): \(w.nodes[q.subject].name) has \(follow.count) arrows to follow" }
            if q.wrong.contains(q.answer) || q.wrong.contains(q.subject) || Set(q.wrong).count != q.wrong.count { return "web \(w.place): bad options" }
        }
    }
    let herbs = Set(strictHerbivores.map(\.emoji)), carns = Set(strictCarnivores.map(\.emoji))
    let plants = Set(chainPlants.map(\.emoji)), bigs = Set(bigBeasts.map(\.emoji))
    for kind in 0...4 {
        for i in 0..<500 {
            let k = ZKKnobs(kind: kind, easy: i % 3 == 0, choices: 2 + i % 3, same: Double(i % 5) / 4,
                            specialists: Double(i % 2), links: [3, 4, nil][i % 3], chainChoices: 3 + i % 2, twoSteps: i % 2 == 0)
            let r = zkRound(k, base: 0)
            guard r.tray.contains(where: { $0.id == r.answerItem }), r.zones.contains(where: { $0.id == r.answerZone }) else {
                return "kind \(kind): answer missing"
            }
            if Set(r.tray.map(\.emoji)).count != r.tray.count { return "kind \(kind): duplicate choice" }
            if r.question.isEmpty || r.question.contains("  ") { return "kind \(kind): question" }
            switch r.kind {
            case .feed:
                guard let e = eaters.first(where: { $0.name == r.animal.name }) else { return "unknown eater" }
                let wrongOK = Set((e.near + e.far).map(\.emoji))
                for it in r.tray where it.id != r.answerItem && !wrongOK.contains(it.emoji) { return "\(e.name) offered \(it.emoji)" }
                if r.tray.first(where: { $0.id == r.answerItem })?.emoji != e.food.emoji { return "\(e.name): wrong answer" }
                if k.easy && !e.easy { return "easy feed round with a hard animal" }
                if r.tray.count != k.choices { return "feed with \(r.tray.count) foods" }
            case .roles:
                if r.tray.count != 1 { return "role round with \(r.tray.count) items" }
                if r.lesson.contains(" A grass") || r.lesson.hasPrefix("🌾 A ") { return "role article" }
            case .chain:
                for it in r.tray where it.id != r.answerItem {
                    let ok = r.gap == 0 ? bigs.contains(it.emoji)
                        : r.gap == 1 ? (plants.contains(it.emoji) || carns.contains(it.emoji))
                        : (plants.contains(it.emoji) || herbs.contains(it.emoji))
                    if !ok || r.chain.contains(where: { $0.emoji == it.emoji }) { return "chain decoy \(it.emoji) could fit" }
                }
                if r.tray.count < 3 { return "chain with \(r.tray.count) choices" }
            case .web:
                guard let wi = r.web, let q = r.webAsk else { return "web missing" }
                let w = webs[wi]
                let right = r.tray.first { $0.id == r.answerItem }!
                if right.label != w.nodes[q.answer].name { return "web answer" }
            case .ripple:
                // Re-derive from the arrows: losing your eater → more of you; losing your food → fewer;
                // two steps under a vanished top → fewer (its eater booms).
                let d = r.vanished - r.asked
                let expectMore: Bool
                switch d {
                case 1: expectMore = true
                case -1: expectMore = false
                case 2: expectMore = false
                default: return "ripple distance \(d)"
                }
                let right = r.tray.first { $0.id == r.answerItem }!
                if right.label.hasPrefix("More") != expectMore { return "ripple answer \(r.question)" }
            }
        }
    }
    return nil
}
#endif

// MARK: Model

@MainActor
private final class ZooModel: ArcadeModel {
    enum Outcome: Equatable { case none, yum, yuck }
    @Published var round = ZKRound(kind: .feed, tray: [], zones: [], answerItem: 0, answerZone: 0, lesson: "")
    @Published var outcome: Outcome = .none
    @Published var revealing = false
    @Published var wrongItem: Int?
    @Published var wrongZone: Int?
    @Published var beat = 0          // bumps on each reaction (shake / munch)
    @Published var cheers = 0
    @Published var roundID = 0
    /// False while one board fades out and the next comes in: the question and its board always
    /// change together.
    @Published var showing = true
    var dropFrames: [Int: CGRect] = [:]   // zone frames (kept current by the view)
    private var locked = false
    private let clock = VesRunClock()
    #if DEBUG
    private static let checked: Bool = {
        let bad = LudusDice.quietly { zkSelfCheck() }
        if ProcessInfo.processInfo.environment["LUDUS_SELFCHECK"] != nil { print("SELFCHECK zookeeper: \(bad ?? "OK")") }
        if let bad { assertionFailure("Zookeeper self-check: \(bad)") }
        return true
    }()
    #endif

    /// About 75 s a level for a child: ~7 s a meal at I → 10 s by VI: 8 a level (55–80 s).
    override func perLevel(_ level: Int) -> Int { 8 }

    init() {
        super.init(key: GameID.zookeeper.rawValue)
        #if DEBUG
        _ = ZooModel.checked
        #endif
    }

    override func onBegin() {
        clock.reset()
        showing = true
        newRound()
    }

    /// Item `item` was dropped on zone `zone`. True = it's taken (the right pair).
    @discardableResult
    func drop(_ item: Int, on zone: Int) -> Bool {
        guard phase == .playing, !locked, showing else { return false }
        locked = true
        if item == round.answerItem && zone == round.answerZone {
            withAnimation(.spring(response: 0.35, dampingFraction: 0.6)) { outcome = .yum }
            beat += 1; cheers += 1
            hit()
            // Fed: two big chomps in time with the munching, then a happy squeak. Other boards: the squeak.
            if round.kind == .feed {
                Sfx.play(.chomp, volume: 0.8)
                clock.after(0.44) { Sfx.play(.chomp, volume: 0.65) }
                clock.after(0.8) { Sfx.play(.squeak, volume: 0.7) }
            } else {
                clock.after(0.15) { Sfx.play(.squeak, volume: 0.7) }
            }
            clock.after(round.kind == .feed ? 1.6 : 2.2) { self.next() }
            return true
        }
        wrongItem = item; wrongZone = zone
        outcome = .yuck; beat += 1
        // "Bleh": the head-shake (AnimalActor) with a soft, sympathetic groan.
        Sfx.play(.groan, volume: 0.3)
        let last = miss(delay: 3.0)
        clock.after(0.8) { withAnimation(.spring(response: 0.45, dampingFraction: 0.6)) { self.revealing = true } }
        if !last { clock.after(3.2) { self.next() } }
        return false
    }

    /// A drag of `item` released at `p`: hit-test the zones, then drop. False = spring home.
    @discardableResult
    func release(_ item: Int, at p: CGPoint) -> Bool {
        guard let z = vesZoneHit(p, zones: dropFrames) else { return false }
        return drop(item, on: z)
    }

    private func next() {
        guard phase == .playing else { return }
        // Fade the old board (and its question) out first, then bring the new pair in together.
        withAnimation(.easeIn(duration: 0.25)) { showing = false }
        clock.after(0.3) {
            guard self.phase == .playing else { return }
            self.newRound()
            withAnimation(.spring(response: 0.45, dampingFraction: 0.8)) { self.showing = true }
        }
    }

    private func newRound() {
        locked = false; outcome = .none; revealing = false; wrongItem = nil; wrongZone = nil
        roundID += 1
        let k = knobs()
        var r = zkRound(k, base: roundID * 100)
        // Avoid the same animal / question twice in a row.
        if r.question == round.question || (r.kind == .feed && r.animal.name == round.animal.name) {
            r = zkRound(k, base: roundID * 100)
        }
        round = r
        LibraryVoice.say(r.question)
    }

    var ask: String { round.question }

    /// Everything about the next round, read off the continuous difficulty `d`.
    private func knobs() -> ZKKnobs {
        var k = ZKKnobs()
        // The last kind (ripples) arrives at 6.2; earlier kinds then stay only as light review
        // (keep 0.08), and two-step ripples keep growing past VIII, so the top isn't flat.
        k.kind = tier([1, 2.6, 4.0, 5.0, 6.2], keep: 0.08)
        k.easy = !chance(1, from: 1.3, to: 2.3)
        k.choices = rampInt(2, 4, from: 1.4, to: 4.5)
        k.same = ramp(0, 0.9, from: 2, to: 4)
        k.specialists = ramp(0, 0.6, from: 2.2, to: 4)
        k.links = chance(0.6, from: 3.4, to: 5.5) ? 4 : 3
        k.chainChoices = rampInt(3, 4, from: 3.6, to: 5.5)
        k.twoSteps = LudusDice.unit() < ramp(0, 0.5, from: 7.2, to: 8.5) + ramp(0, 0.3, from: 8.5, to: 9.5)
        return k
    }

    var words: Double { ramp(0, 1, from: 1.5, to: 2.1) }
    var penHint: Double { ramp(1, 0, from: 5.5, to: 6.5) }

    override func botAct(correct: Bool) {
        guard !locked, showing, !round.tray.isEmpty else { return }
        // Release the item over the center of a zone, through the same hit test a finger uses.
        func fling(_ item: Int, _ zone: Int) {
            guard let f = dropFrames[zone] else { drop(item, on: zone); return }
            release(item, at: CGPoint(x: f.midX, y: f.midY))
        }
        if correct { fling(round.answerItem, round.answerZone); return }
        // A random slip: a wrong item where the right one goes, or the right item in a wrong zone.
        let wrongItems = round.tray.filter { $0.id != round.answerItem }.map { ($0.id, round.answerZone) }
        let wrongZones = round.zones.filter { $0.id != round.answerZone }.map { (round.answerItem, $0.id) }
        if let (item, zone) = (wrongItems + wrongZones).botPick() { fling(item, zone) }
    }
}

// MARK: Views

struct ZookeeperView: View {
    let onClose: () -> Void
    @StateObject private var model = ZooModel()
    private let space = "zookeeper"

    var body: some View {
        ArcadeShell(model: model, spec: GameID.zookeeper.spec ?? GameSpec(title: "Zookeeper's Breakfast", mechanic: "", premise: "", game: .zookeeper),
                    accent: Lu.mint, onClose: onClose,
                    backdrop: { Menagerie(paused: model.phase != .playing) }) {
            VStack(spacing: 10) {
                HUDSpace(54)
                HStack(spacing: 8) {
                    LibrarySpeakerButton(size: 34) { LibraryVoice.say(model.ask) }
                    Text(model.ask).font(luSerif(18, .black))
                        .foregroundStyle(Color(hex: 0x3a2410))
                        .multilineTextAlignment(.leading).lineLimit(2).minimumScaleFactor(0.7)
                }
                .padding(.leading, 6).padding(.trailing, 14).padding(.vertical, 5)
                .background(Capsule().fill(Color(hex: 0xf7ecd0).opacity(0.92)).overlay(Capsule().stroke(Color(hex: 0x9c7b33), lineWidth: 2)))
                .opacity(model.showing ? 1 : 0)
                ZStack {
                    if model.showing {
                        Group {
                            switch model.round.kind {
                            case .feed: feedStage
                            case .chain: chainStage
                            case .web: webStage
                            case .roles: penStage
                            case .ripple: rippleStage
                            }
                        }
                        .id(model.roundID)
                        .transition(.asymmetric(insertion: .move(edge: .trailing).combined(with: .opacity), removal: .opacity))
                    }
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                lesson
            }
            .padding(.horizontal, 14).padding(.bottom, 6)
            .coordinateSpace(name: space)
            .onPreferenceChange(VesDropZones.self) { model.dropFrames = $0 }
        }
    }

    private var showWords: Bool { model.words > 0.5 }

    /// The fact behind the answer — after every answer, right or wrong.
    private var lesson: some View {
        Text(model.round.lesson)
            .font(luFont(17, .heavy)).foregroundStyle(Color(hex: model.outcome == .yum ? Lu.mint : Lu.gold))
            .multilineTextAlignment(.center).lineLimit(2).minimumScaleFactor(0.7)
            .frame(maxWidth: .infinity, minHeight: 46)
            .padding(.horizontal, 10)
            .background(RoundedRectangle(cornerRadius: 14).fill(Color.black.opacity(0.7)))
            .opacity(model.showing && (model.outcome == .yum || model.revealing) ? 1 : 0)
    }

    private func release(_ item: ZKItem) -> (CGPoint) -> Bool {
        { p in model.release(item.id, at: p) }
    }

    // Feed: the animal (the drop zone) above a tray of foods.
    private var feedStage: some View {
        let r = model.round
        let rightFood = r.tray.first { $0.id == r.answerItem }
        let spat = r.tray.first { $0.id == model.wrongItem }
        return VStack(spacing: 12) {
            ZStack {
                // The enclosure: a fence across the back, trampled earth, a stone water trough.
                VStack(spacing: 14) {
                    Rectangle().fill(Color(hex: 0x8a5a2e)).frame(height: 6)
                    Rectangle().fill(Color(hex: 0x8a5a2e)).frame(height: 6)
                }
                .overlay(HStack { ForEach(0..<8, id: \.self) { _ in Spacer(); Rectangle().fill(Color(hex: 0x6e4220)).frame(width: 8, height: 50) }; Spacer() })
                .frame(maxHeight: .infinity, alignment: .top).padding(.top, 30)
                Ellipse().fill(RadialGradient(colors: [Color(hex: 0xc9a46a), Color(hex: 0xb08850).opacity(0)], center: .center, startRadius: 10, endRadius: 170))
                    .frame(width: 330, height: 120)
                    .frame(maxHeight: .infinity, alignment: .bottom).padding(.bottom, 20)
                RoundedRectangle(cornerRadius: 6).fill(Color(hex: 0xbdb3a2))
                    .overlay(RoundedRectangle(cornerRadius: 4).fill(Color(hex: 0x5fa8d8)).padding(5))
                    .frame(width: 70, height: 26)
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomLeading).padding(16)
                AnimalActor(emoji: r.animal.emoji, name: r.animal.name, outcome: model.outcome, beat: model.beat, size: 160)
                // A wrong food is spat back out — off to the side, never over the animal's face.
                if model.outcome == .yuck, let s = spat {
                    SpatFood(emoji: s.emoji)
                }
                if model.outcome == .yum || model.revealing, let f = rightFood {
                    Text(f.emoji).font(.system(size: 54))
                        .offset(x: 78, y: 66)
                        .scaleEffect(model.outcome == .yum ? 0.6 : 1)
                        .transition(.scale(scale: 0.2).combined(with: .opacity))
                }
                VesBurst(trigger: model.cheers, emojis: ["❤️", "✨", "😋", "⭐️"], radius: 120, size: 28)
                bubble.frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topTrailing).padding(14)
                if showWords {
                    Text(r.animal.name).font(luFont(18, .heavy)).foregroundStyle(Color(hex: Lu.ink))
                        .padding(.horizontal, 12).padding(.vertical, 4)
                        .background(Capsule().fill(Color.black.opacity(0.3)))
                        .frame(maxHeight: .infinity, alignment: .bottom).padding(.bottom, 12)
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .vesDropZone(0, in: space)
            tray(r.tray, big: r.tray.count <= 2)
        }
    }

    @ViewBuilder private var bubble: some View {
        switch model.outcome {
        case .yum:
            VesBubble(text: model.round.kind == .feed ? ["Yum! 😋", "Mmm! 😋", "Thank you! 💛"][model.roundID % 3]
                                                    : ["Right! ⭐️", "Yes! 😄", "Bene! 💛"][model.roundID % 3]).transition(.scale.combined(with: .opacity))
        case .yuck: VesBubble(text: model.round.kind == .feed ? "Yuck! 🤢" : "Not quite! 🤔", hex: 0xf3c4b8).transition(.scale.combined(with: .opacity))
        case .none:
            if model.round.kind == .feed { VesBubble(text: "I'm hungry! 🍽️") }
        }
    }

    private func tray(_ items: [ZKItem], big: Bool) -> some View {
        let cols = Array(repeating: GridItem(.flexible(), spacing: 10), count: max(1, min(4, items.count)))
        return LazyVGrid(columns: cols, spacing: 10) {
            ForEach(items) { it in
                let used = model.outcome == .yum && it.id == model.round.answerItem && model.round.kind == .feed
                VesDragToken(space: space, enabled: model.outcome == .none,
                             onRelease: release(it), onTap: { model.drop(it.id, on: 0) },
                             onLift: { Sfx.play(.tick, volume: 0.6) }) {
                    ZKCard(item: it, big: big, words: showWords || model.round.kind != .feed,
                           state: (model.revealing || model.outcome == .yum) && it.id == model.round.answerItem ? .right
                                : model.wrongItem == it.id ? .wrong : .plain)
                }
                .opacity(used ? 0.15 : 1)
            }
        }
        .zIndex(2)
    }

    // Chain: the links with a ❓ gap (the drop zone), then the choices.
    private var chainStage: some View {
        let r = model.round
        let filled = model.outcome == .yum || model.revealing
        let right = r.tray.first { $0.id == r.answerItem }
        return VStack(spacing: 14) {
            Spacer(minLength: 0)
            HStack(spacing: 4) {
                ForEach(Array(r.chain.enumerated()), id: \.offset) { i, o in
                    if i > 0 {
                        Image(systemName: "arrow.right").font(.system(size: 18, weight: .black))
                            .foregroundStyle(Color(hex: Lu.gold))
                    }
                    if i == r.gap {
                        ChainCard(emoji: filled ? (right?.emoji ?? "❓") : "❓", name: filled ? (right?.label ?? "") : "?",
                                  hex: filled ? (model.outcome == .yum ? Lu.mint : Lu.gold) : Lu.coral, dashed: !filled,
                                  count: r.chain.count)
                            .answerMark(filled ? .right : nil, size: 24)   // the gap's answer: a ✓, not only the colour
                            .modifier(VesShake(amount: 8, shakes: 3, beats: CGFloat(model.outcome == .yuck ? model.beat : 0)))
                            .vesDropZone(0, in: space)
                    } else {
                        ChainCard(emoji: o.emoji, name: o.name, hex: Lu.line, dashed: false, count: r.chain.count)
                    }
                }
            }
            .padding(.vertical, 18).padding(.horizontal, 8)
            .frame(maxWidth: .infinity)
            .background(luPanelShape(22))
            .overlay(VesBurst(trigger: model.cheers, emojis: ["✨", "⭐️", "🌿"], radius: 110))
            arrowKey
            Spacer(minLength: 0)
            tray(r.tray, big: false)
        }
    }

    private var arrowKey: some View {
        HStack(spacing: 6) {
            Image(systemName: "arrow.right").font(.system(size: 15, weight: .black)).foregroundStyle(Color(hex: Lu.gold))
            Text("means \"is eaten by\"").font(luFont(15, .bold)).foregroundStyle(Color(hex: Lu.inkDim))
        }
        .padding(.horizontal, 12).padding(.vertical, 4)
        .background(Capsule().fill(Color.black.opacity(0.35)))
    }

    // Web: a little food web with arrows; pick the one the arrows point to (or from).
    private var webStage: some View {
        let r = model.round
        return VStack(spacing: 12) {
            if let wi = r.web, let q = r.webAsk {
                let lit = model.outcome == .yum || model.revealing
                FoodWebView(web: webs[wi], subject: q.subject, answer: q.answer, eats: q.eats, lit: lit,
                            wrongName: r.tray.first { $0.id == model.wrongItem }?.label)
                    // At most 440 tall, so a taller screen doesn't stretch the web out of shape.
                    .frame(maxWidth: .infinity, maxHeight: 440)
                    .background(luPanelShape(22))
                    .overlay(VesBurst(trigger: model.cheers, emojis: ["✨", "⭐️", "🌿"], radius: 110))
                    .vesDropZone(0, in: space)
                    .frame(maxHeight: .infinity, alignment: .bottom)
            }
            arrowKey
            tray(r.tray, big: false)
        }
    }

    // What if…? The chain with one link crossed out; two answers: more or fewer.
    private var rippleStage: some View {
        let r = model.round
        let lit = model.outcome == .yum || model.revealing
        let more = r.tray.first { $0.id == r.answerItem }?.label.hasPrefix("More") ?? true
        return VStack(spacing: 14) {
            Spacer(minLength: 0)
            HStack(spacing: 4) {
                ForEach(Array(r.ripple.enumerated()), id: \.offset) { i, o in
                    if i > 0 {
                        Image(systemName: "arrow.right").font(.system(size: 18, weight: .black))
                            .foregroundStyle(Color(hex: Lu.gold))
                    }
                    ChainCard(emoji: o.emoji, name: o.many, hex: i == r.asked ? Lu.gold : Lu.line,
                              dashed: false, count: r.ripple.count)
                        .opacity(i == r.vanished ? 0.35 : 1)
                        .overlay {
                            if i == r.vanished {
                                Image(systemName: "xmark").font(.system(size: 54, weight: .black)).foregroundStyle(Color(hex: Lu.coral))
                            }
                        }
                        .overlay(alignment: .topTrailing) {
                            if i == r.asked && lit {
                                Text(more ? "⬆️" : "⬇️").font(.system(size: 26)).offset(x: 8, y: -12)
                                    .transition(.scale.combined(with: .opacity))
                            }
                        }
                        .scaleEffect(i == r.asked && lit ? (more ? 1.12 : 0.88) : 1)
                        .animation(.spring(response: 0.4, dampingFraction: 0.5), value: lit)
                }
            }
            .padding(.vertical, 18).padding(.horizontal, 8)
            .frame(maxWidth: .infinity)
            .background(luPanelShape(22))
            .overlay(VesBurst(trigger: model.cheers, emojis: ["✨", "⭐️", "🌿"], radius: 110))
            .vesDropZone(0, in: space)
            arrowKey
            Spacer(minLength: 0)
            tray(r.tray, big: true)
        }
    }

    // Roles: one thing to sort (dragged) and three pens (drop zones, also tappable).
    private var penStage: some View {
        let r = model.round
        let item = r.tray.first!
        let placed = model.outcome == .yum
        return VStack(spacing: 14) {
            Spacer(minLength: 0)
            ZStack {
                VesDragToken(space: space, enabled: model.outcome == .none, onRelease: release(item),
                             onLift: { Sfx.play(.tick, volume: 0.6) }) {
                    VStack(spacing: 2) {
                        Text(item.emoji).font(.system(size: 92))
                        Text(item.label).font(luFont(18, .heavy)).foregroundStyle(Color(hex: 0x3a2410))
                    }
                    .frame(width: 176, height: 176)
                    .background(Circle().fill(RadialGradient(colors: [Color(hex: 0xf3dc9a), Color(hex: 0xd9b464)], center: .center, startRadius: 10, endRadius: 90))
                        .overlay(Circle().stroke(Color(hex: 0x9c7b33), style: StrokeStyle(lineWidth: 4, dash: [3, 3]))))
                    .contentShape(Circle())
                }
                .modifier(VesShake(amount: 10, shakes: 3, beats: CGFloat(model.outcome == .yuck ? model.beat : 0)))
                .animation(.linear(duration: 0.5), value: model.beat)
                .opacity(placed ? 0.2 : 1)
                bubble.offset(x: 110, y: -80)
            }
            .zIndex(2)
            Text("Drag it to the right pen").font(luFont(15, .bold)).foregroundStyle(Color(hex: Lu.inkDim))
                .opacity(model.penHint)
            Spacer(minLength: 0)
            HStack(spacing: 10) {
                ForEach(r.zones) { z in
                    let isAnswer = z.id == r.answerZone
                    PenView(zone: z, count: r.zones.count,
                            state: (placed || model.revealing) && isAnswer ? .right : (model.wrongZone == z.id ? .wrong : .plain),
                            resident: (placed || model.revealing) && isAnswer ? item.emoji : nil)
                        .answerMark((placed || model.revealing) && isAnswer ? .right : (model.wrongZone == z.id ? .wrong : nil), size: 28)
                        .vesDropZone(z.id, in: space)
                        .onTapGesture { model.drop(item.id, on: z.id) }
                        .accessibilityElement(children: .ignore)
                        .accessibilityLabel("\(z.title). \(z.sub)")
                        .accessibilityAddTraits(.isButton)
                        .accessibilityHint("Double-tap to put the \(item.label) here")
                }
            }
            .overlay(VesBurst(trigger: model.cheers, emojis: ["✨", "⭐️", "💛"], radius: 120))
        }
    }
}

private enum Mark { case plain, right, wrong }

/// A small food web: nodes at their places, an arrow from each food to whatever eats it. After an
/// answer the arrow that answers the question glows.
private struct FoodWebView: View {
    let web: FoodWeb
    let subject: Int
    let answer: Int
    let eats: Bool
    let lit: Bool
    let wrongName: String?

    var body: some View {
        GeometryReader { g in
            let W = g.size.width, H = g.size.height
            let pad: CGFloat = 34
            let pt: (WNode) -> CGPoint = { n in CGPoint(x: pad + (W - 2 * pad) * n.x, y: pad + (H - 2 * pad) * n.y) }
            let key = eats ? (answer, subject) : (subject, answer)
            ZStack {
                ForEach(Array(web.edges.enumerated()), id: \.offset) { _, e in
                    let a = pt(web.nodes[e.0]), b = pt(web.nodes[e.1])
                    let hot = lit && e.0 == key.0 && e.1 == key.1
                    WebArrow(from: a, to: b, inset: 30)
                        .stroke(Color(hex: hot ? Lu.mint : Lu.gold).opacity(hot ? 1 : 0.85),
                                style: StrokeStyle(lineWidth: hot ? 5 : 3, lineCap: .round, lineJoin: .round))
                }
                ForEach(Array(web.nodes.enumerated()), id: \.offset) { i, n in
                    let isSubject = i == subject
                    let isAnswer = lit && i == answer
                    let isWrong = n.name == wrongName
                    VStack(spacing: 0) {
                        Text(n.emoji).font(.system(size: 34))
                        Text(n.name).font(luFont(13, .heavy)).foregroundStyle(Color(hex: Lu.ink))
                            .lineLimit(1).minimumScaleFactor(0.75).allowsTightening(true).frame(width: 64)
                    }
                    .frame(width: 70, height: 60)   // room for "pondweed" without crowding the edges
                    .background(RoundedRectangle(cornerRadius: 12).fill(Color(hex: Lu.panel)))
                    .overlay(RoundedRectangle(cornerRadius: 12)
                        .stroke(Color(hex: isAnswer ? Lu.mint : isWrong ? Lu.coral : isSubject ? Lu.gold : Lu.line),
                                lineWidth: isSubject || isAnswer || isWrong ? 3.5 : 1.5))
                    .answerMark(isAnswer ? .right : (isWrong ? .wrong : nil), size: 22)
                    .scaleEffect(isAnswer ? 1.12 : 1)
                    .animation(.spring(response: 0.35, dampingFraction: 0.55), value: lit)
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel(n.name)
                    .position(pt(n))
                }
            }
        }
        .padding(6)
    }
}

/// A straight arrow from `from` to `to`, both ends pulled in by `inset` (so it meets the cards' edges).
private struct WebArrow: Shape {
    let from: CGPoint, to: CGPoint, inset: CGFloat
    func path(in _: CGRect) -> Path {
        let dx = to.x - from.x, dy = to.y - from.y
        let len = max(1, hypot(dx, dy))
        let ux = dx / len, uy = dy / len
        let a = CGPoint(x: from.x + ux * inset, y: from.y + uy * inset)
        let b = CGPoint(x: to.x - ux * (inset + 2), y: to.y - uy * (inset + 2))
        return Path { p in
            p.move(to: a); p.addLine(to: b)
            let h: CGFloat = 11
            p.move(to: CGPoint(x: b.x - ux * h - uy * h * 0.6, y: b.y - uy * h + ux * h * 0.6))
            p.addLine(to: b)
            p.addLine(to: CGPoint(x: b.x - ux * h + uy * h * 0.6, y: b.y - uy * h - ux * h * 0.6))
        }
    }
}

/// The wrong food, spat out: it pops from the mouth and tumbles off to the side, then fades.
private struct SpatFood: View {
    let emoji: String
    @State private var out = false
    /// Reduce Motion: it doesn't tumble away — it just fades where it was spat.
    private let still = LudusMotion.reduced
    var body: some View {
        Text(emoji).font(.system(size: 50))
            .rotationEffect(.degrees(out && !still ? -260 : 0))
            .offset(x: out && !still ? -130 : -30, y: out && !still ? 70 : 0)
            .opacity(out ? 0.0 : 1)
            .onAppear { withAnimation(.easeOut(duration: 1.1)) { out = true } }
            .allowsHitTesting(false)
    }
}

/// The hungry animal: munches (bounces) when fed right, shakes its head when not. Animals with no
/// emoji (the anteater) are drawn.
private struct AnimalActor: View {
    let emoji: String
    var name = ""
    let outcome: ZooModel.Outcome
    let beat: Int
    let size: CGFloat
    @State private var shake: CGFloat = 0
    @State private var munch = false

    var body: some View {
        Group {
            if emoji.isEmpty { AnteaterArt().frame(width: size * 1.35, height: size) }
            else { Text(emoji).font(.system(size: size)) }
        }
            .scaleEffect(munch ? 1.14 : 1, anchor: .bottom)
            .modifier(VesShake(amount: 12, shakes: 3, beats: shake))
            .onChange(of: beat) { _ in
                if outcome == .yuck {
                    withAnimation(.linear(duration: 0.55)) { shake += 1 }
                } else if !LudusMotion.reduced {   // Reduce Motion: no munching bounce
                    // three quick munches
                    for i in 0..<3 {
                        DispatchQueue.main.asyncAfter(deadline: .now() + Double(i) * 0.22) {
                            withAnimation(.spring(response: 0.12, dampingFraction: 0.5)) { munch = true }
                            DispatchQueue.main.asyncAfter(deadline: .now() + 0.11) {
                                withAnimation(.spring(response: 0.12, dampingFraction: 0.5)) { munch = false }
                            }
                        }
                    }
                }
            }
    }
}

/// A giant anteater, side on, facing left: long tube snout, gray-brown coat, the black-and-white
/// shoulder stripe, a big bushy tail.
private struct AnteaterArt: View {
    var body: some View {
        Canvas { c, s in
            let W = s.width, H = s.height
            func P(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: x * W, y: y * H) }
            let coat = Color(hex: 0x8c8073), dark = Color(hex: 0x3a332c), leg = Color(hex: 0x5a5048)
            // bushy tail (behind)
            var tail = Path()
            tail.move(to: P(0.78, 0.42))
            tail.addQuadCurve(to: P(0.99, 0.2), control: P(0.97, 0.42))
            tail.addQuadCurve(to: P(0.9, 0.78), control: P(1.05, 0.62))
            tail.addQuadCurve(to: P(0.74, 0.62), control: P(0.8, 0.72))
            tail.closeSubpath()
            c.fill(tail, with: .color(Color(hex: 0x6e655b)))
            for i in 0..<6 {
                var f = Path(); let y = 0.3 + CGFloat(i) * 0.08
                f.move(to: P(0.86, y)); f.addLine(to: P(0.97, y + 0.05))
                c.stroke(f, with: .color(dark.opacity(0.35)), lineWidth: 1.5)
            }
            // legs
            for x in [0.34, 0.42, 0.66, 0.74] as [CGFloat] {
                c.fill(Path(roundedRect: CGRect(x: x * W, y: 0.6 * H, width: 0.07 * W, height: 0.3 * H), cornerRadius: 6), with: .color(leg))
            }
            // front feet: pale with claws
            for x in [0.34, 0.42] as [CGFloat] {
                c.fill(Path(ellipseIn: CGRect(x: (x - 0.01) * W, y: 0.86 * H, width: 0.1 * W, height: 0.07 * H)), with: .color(Color(hex: 0xd8d0c2)))
            }
            // body
            c.fill(Path(ellipseIn: CGRect(x: 0.26 * W, y: 0.3 * H, width: 0.56 * W, height: 0.4 * H)), with: .color(coat))
            // the stripe: black band edged white, from the chest up over the shoulder
            var stripe = Path()
            stripe.move(to: P(0.3, 0.62)); stripe.addQuadCurve(to: P(0.66, 0.34), control: P(0.46, 0.4))
            c.stroke(stripe, with: .color(Color(hex: 0xf0ebe0)), style: StrokeStyle(lineWidth: 0.1 * H, lineCap: .round))
            c.stroke(stripe, with: .color(Color(hex: 0x1e1a16)), style: StrokeStyle(lineWidth: 0.06 * H, lineCap: .round))
            // head + long snout
            var head = Path()
            head.move(to: P(0.32, 0.36))
            head.addQuadCurve(to: P(0.02, 0.5), control: P(0.14, 0.38))
            head.addLine(to: P(0.02, 0.54))
            head.addQuadCurve(to: P(0.34, 0.56), control: P(0.18, 0.6))
            head.closeSubpath()
            c.fill(head, with: .color(coat))
            c.fill(Path(ellipseIn: CGRect(x: 0.005 * W, y: 0.49 * H, width: 0.03 * W, height: 0.05 * H)), with: .color(dark))
            // ear + eye
            c.fill(Path(ellipseIn: CGRect(x: 0.27 * W, y: 0.32 * H, width: 0.04 * W, height: 0.06 * H)), with: .color(dark))
            c.fill(Path(ellipseIn: CGRect(x: 0.205 * W, y: 0.42 * H, width: 0.03 * W, height: 0.04 * H)), with: .color(.black))
            // tongue flick
            var tongue = Path()
            tongue.move(to: P(0.02, 0.53)); tongue.addQuadCurve(to: P(-0.02, 0.66), control: P(-0.03, 0.56))
            c.stroke(tongue, with: .color(Color(hex: 0xd2557a)), lineWidth: 2.5)
        }
    }
}

private struct ZKCard: View {
    let item: ZKItem
    let big: Bool
    let words: Bool
    let state: Mark
    var body: some View {
        VStack(spacing: 2) {
            Text(item.emoji).font(.system(size: big ? 66 : 46))
            if words {
                Text(item.label).font(luFont(13, .heavy)).foregroundStyle(Color(hex: 0x3a2410))
                    .lineLimit(1).minimumScaleFactor(0.8).allowsTightening(true)
            }
        }
        .frame(maxWidth: .infinity, minHeight: big ? 124 : 90)
        .padding(.horizontal, 4)
        .background(
            RoundedRectangle(cornerRadius: 18)
                .fill(state == .right ? AnyShapeStyle(Color(hex: 0xc8eec0))
                                      : AnyShapeStyle(LinearGradient(colors: [Color(hex: 0xe9c98e), Color(hex: 0xc99a5a)], startPoint: .top, endPoint: .bottom)))
                .overlay(RoundedRectangle(cornerRadius: 18)
                    .stroke(Color(hex: state == .right ? Lu.mint : state == .wrong ? Lu.coral : 0x8a5a2e),
                            lineWidth: state == .plain ? 3 : 4))
        )
        // Right / wrong as ✓ / ✗ too, not by colour alone.
        .answerMark(state == .right ? .right : (state == .wrong ? .wrong : nil), size: 24)
        .scaleEffect(state == .right ? 1.06 : 1)
        .contentShape(Rectangle())
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(item.label)
    }
}

private struct ChainCard: View {
    let emoji: String
    let name: String
    let hex: UInt
    let dashed: Bool
    let count: Int
    var body: some View {
        let w: CGFloat = count >= 4 ? 70 : 92
        VStack(spacing: 2) {
            Text(emoji).font(.system(size: count >= 4 ? 38 : 48))
            Text(name).font(luFont(13, .heavy)).foregroundStyle(Color(hex: Lu.ink))
                .lineLimit(2).minimumScaleFactor(0.75).multilineTextAlignment(.center)
        }
        .frame(width: w, height: w + 16)
        .background(
            RoundedRectangle(cornerRadius: 14).fill(Color(hex: Lu.panel))
                .overlay(RoundedRectangle(cornerRadius: 14)
                    .stroke(Color(hex: hex), style: StrokeStyle(lineWidth: dashed ? 3 : 2, dash: dashed ? [7, 5] : [])))
        )
    }
}

private struct PenView: View {
    let zone: ZKZone
    let count: Int
    let state: Mark
    let resident: String?
    var body: some View {
        VStack(spacing: 4) {
            Text(zone.emoji).font(.system(size: zone.emoji.count > 1 ? 26 : 34))
            Text(zone.title).font(luFont(count >= 3 ? 13 : 16, .black)).foregroundStyle(Color(hex: Lu.ink))
                .lineLimit(1).minimumScaleFactor(0.8).allowsTightening(true)
            Text(zone.sub).font(luFont(13, .bold)).foregroundStyle(Color(hex: Lu.inkDim))
                .multilineTextAlignment(.center).lineLimit(2).minimumScaleFactor(0.7)
            ZStack {
                if let r = resident { Text(r).font(.system(size: 40)).transition(.scale.combined(with: .opacity)) }
            }
            .frame(height: 44)
        }
        .padding(.vertical, 10).padding(.horizontal, 6)
        .frame(maxWidth: .infinity, minHeight: 170)
        .background(
            RoundedRectangle(cornerRadius: 20)
                .fill(Color(hex: state == .right ? 0x3f7a45 : state == .wrong ? 0x8a3a2a : 0x6e4a2a).opacity(0.92))
                .overlay(RoundedRectangle(cornerRadius: 20)
                    .stroke(Color(hex: state == .right ? Lu.mint : state == .wrong ? Lu.coral : Lu.goldLine),
                            lineWidth: state == .plain ? 2 : 4))
        )
        // a picket fence along the top: it's a pen
        .overlay(alignment: .top) {
            HStack(spacing: 0) {
                ForEach(0..<6, id: \.self) { _ in
                    Spacer(minLength: 0)
                    PenPicket().fill(Color(hex: 0xc9965a)).frame(width: 8, height: 22)
                    Spacer(minLength: 0)
                }
            }
            .overlay(Rectangle().fill(Color(hex: 0x9a6a3a)).frame(height: 4).offset(y: 3))
            .offset(y: -12)
        }
        .contentShape(Rectangle())
    }
}

private struct PenPicket: Shape {
    func path(in r: CGRect) -> Path {
        Path { p in
            p.move(to: CGPoint(x: r.minX, y: r.maxY)); p.addLine(to: CGPoint(x: r.minX, y: r.minY + r.width / 2))
            p.addLine(to: CGPoint(x: r.midX, y: r.minY)); p.addLine(to: CGPoint(x: r.maxX, y: r.minY + r.width / 2))
            p.addLine(to: CGPoint(x: r.maxX, y: r.maxY)); p.closeSubpath()
        }
    }
}

/// The Emperor's menagerie at breakfast time: a dawn sky, Vesuvius, cypresses, a stone wall and
/// a meadow with a wooden fence, a water trough and a hay bale.
private struct Menagerie: View {
    var paused = false
    var body: some View {
        GeometryReader { g in
            let W = g.size.width, H = g.size.height
            ZStack {
                LinearGradient(colors: [Color(hex: 0xf7b878), Color(hex: 0xfbe0b0), Color(hex: 0xcfe8d0)], startPoint: .top, endPoint: .center)
                Circle().fill(Color(hex: 0xffe08a)).frame(width: 90).blur(radius: 2).position(x: W * 0.2, y: H * 0.16)
                VesMountain(smoke: true, tint: 0x8a6f7c, paused: paused).frame(width: W * 0.8, height: H * 0.16).position(x: W * 0.6, y: H * 0.2)
                ForEach(0..<6, id: \.self) { i in
                    Capsule().fill(Color(hex: 0x40663a)).frame(width: 16, height: 60 + CGFloat(i % 3) * 10)
                        .position(x: W * (0.06 + CGFloat(i) * 0.18), y: H * 0.27 - CGFloat(i % 3) * 5)
                }
                Rectangle().fill(LinearGradient(colors: [Color(hex: 0x9cc46e), Color(hex: 0x6f9e4c)], startPoint: .top, endPoint: .bottom))
                    .frame(height: H * 0.72).position(x: W / 2, y: H * 0.66)
                // stone wall along the back of the meadow
                Rectangle().fill(Color(hex: 0xcdbb98)).frame(height: 16).position(x: W / 2, y: H * 0.305)
                    .overlay(Rectangle().fill(Color(hex: 0x9c8a6a)).frame(height: 2).position(x: W / 2, y: H * 0.315))
                // grass tufts
                ForEach(0..<14, id: \.self) { i in
                    Text("🌱").font(.system(size: 14)).opacity(0.45)
                        .position(x: W * CGFloat((i * 37) % 100) / 100, y: H * (0.36 + CGFloat((i * 53) % 60) / 100))
                }
                // fence at the bottom
                VStack(spacing: 10) {
                    Rectangle().fill(Color(hex: 0x8a5a2e)).frame(height: 7)
                    Rectangle().fill(Color(hex: 0x8a5a2e)).frame(height: 7)
                }
                .frame(height: 30).position(x: W / 2, y: H * 0.965)
                HStack(spacing: W / 7) { ForEach(0..<7, id: \.self) { _ in Rectangle().fill(Color(hex: 0x6e4220)).frame(width: 8, height: 46) } }
                    .position(x: W / 2, y: H * 0.96)
            }
        }
    }
}
