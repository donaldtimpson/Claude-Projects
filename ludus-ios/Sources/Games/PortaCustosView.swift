import SwiftUI

// MARK: - Porta Custos  (Brain Benders · gatekeeper)
//
// Gladiators march one at a time toward the arena gate. A picture rule on the plaque says who
// may enter: tap OPEN to raise the portcullis for a gladiator who follows it; tap SHUT (or just
// wait) to keep it down, and rule-breakers bonk off the bars. Every answer shows the rule ticked
// or crossed against that gladiator, so a miss always says why.
//
// Difficulty is continuous (`d`, 6 right answers a level). Rule KINDS fade in by `tier`; older
// kinds stay on as review (the numbered "kinds" below are the content tiers, not levels):
//   kind 1 (d 1)    one colour rule ("only 🔴 shields"), two shield colours
//   kind 2 (d 2)    one rule — a shield colour OR an animal friend, three of each
//   kind 3 (d 3)    AND ("🔴 + 🦁") or NOT ("no 🐺"); weapons appear
//   kind 4 (d 4)    OR, AND with a weapon, NOT; four of everything
//   kind 5 (d 5)    numbers on shields: even, odd, > 5, < 4 (alone, or with a colour / animal)
//   kind 6 (d 6.5)  "this but not that", OR across features, numbers + a feature
//   kind 7 (d 8.5)  EITHER … OR — one or the other, NOT both (exclusive); half the gladiators
//                   turned away carry BOTH features, the case that sets it apart from OR
//   SECRET rules fade in from d 5.5 (80 % of rules by d 7, easing to 50 % from 8.5 so the
//   EITHER…OR plaques get the stage): a wall of ✓ / ✗ clue gladiators to work out — one feature
//   (d 5.5), its NOT (d 7), colour + animal (d 8), colour EITHER…OR animal (d 9.5). Each wall
//   rules out every rule shape the plaques teach (one feature, NOT, AND, OR, "A but not B", and
//   EITHER…OR from IX), so it never fits two rules.
//   Logic words match the Logic course: AND, OR (inclusive — one, the other, or both), NOT, EITHER…OR.
//   A plaque with OR says "this one, that one, or both"; EITHER…OR says "one or the other — NOT both".
// A NEW rule gets the stage first (the plaque glows; 1.5 s, or 3–4 s for a clue wall) before
// anyone marches. No clock until d 2.5: the gladiator walks up and waits ("May I come in?").
// From then waiting means SHUT, and the march quickens smoothly: 9 s → 4.5 s for visible rules,
// 8 s → 5.5 s for secret ones. A SHUT by waiting stops him but scores nothing (idling isn't
// playing); a gladiator who should have come in still costs a heart.

// MARK: Gladiators and rules

private enum PCColour: Int, CaseIterable {
    case red, blue, green, yellow
    // Colour-blind safe (`CVDSafe`): lightness steps plus the house patterns on every shield.
    var hex: UInt { [CVDSafe.red, CVDSafe.blue, CVDSafe.green, CVDSafe.yellow][rawValue] }
    var pattern: SwatchPattern { [.stripes, .dots, .chevrons, .plain][rawValue] }
    var word: String { ["red", "blue", "green", "yellow"][rawValue] }
}

private enum PCPet: Int, CaseIterable {
    case lion, wolf, eagle, bear
    var emoji: String { ["🦁", "🐺", "🦅", "🐻"][rawValue] }
}

private enum PCWeapon: Int, CaseIterable {
    case sword, trident, bow, axe
    var emoji: String { ["🗡️", "🔱", "🏹", "🪓"][rawValue] }
}

private struct PCGladiator: Identifiable, Equatable {
    let id = UUID()
    var colour: PCColour
    var pet: PCPet?
    var weapon: PCWeapon
    var number: Int?
    /// Looks only (never part of a rule): helmet, crest colour, skin, build and stride.
    var look = LudusDice.int(0..<100_000)

    var helmet: Int { look % 4 }
    var crestHex: UInt { [0xe8503a, 0x3a6fd8, 0xf4ead2, 0x2a2a2a, 0x8a4fc9][(look / 4) % 5] }
    var skinHex: UInt { [0xf1c79a, 0xdcaa7c, 0xb88050, 0x8e5c38][(look / 20) % 4] }
    var limbHex: UInt { [0xe0a878, 0xcc9466, 0xa46e42, 0x7c4c2c][(look / 20) % 4] }
    /// 0.86 … 1.1: a slight lad or a big bruiser.
    var build: CGFloat { 0.86 + CGFloat((look / 80) % 7) * 0.04 }
    /// Steps per stride: big men plod, small ones trot.
    var cadence: CGFloat { 1.3 - (build - 0.86) * 1.6 }
}

private enum PCAtom: Hashable {
    case colour(PCColour), pet(PCPet), weapon(PCWeapon), even, odd, over(Int), under(Int)

    /// 0 colour · 1 animal · 2 weapon · 3 number — two-part rules use two different kinds.
    var kind: Int {
        switch self {
        case .colour: return 0
        case .pet: return 1
        case .weapon: return 2
        default: return 3
        }
    }

    func holds(_ g: PCGladiator) -> Bool {
        switch self {
        case .colour(let c): return g.colour == c
        case .pet(let p): return g.pet == p
        case .weapon(let w): return g.weapon == w
        case .even: return g.number.map { $0 % 2 == 0 } ?? false
        case .odd: return g.number.map { $0 % 2 == 1 } ?? false
        case .over(let n): return g.number.map { $0 > n } ?? false
        case .under(let n): return g.number.map { $0 < n } ?? false
        }
    }
}

private struct PCTerm: Hashable {
    var atom: PCAtom
    var not = false
    func holds(_ g: PCGladiator) -> Bool { atom.holds(g) != not }
}

/// How two terms join: AND (both), OR (inclusive — one, the other, or both), XOR ("either … or", one or
/// the other but NOT both — the Logic course's exclusive or).
private enum PCJoin: Hashable { case and, or, xor }

/// One or two terms joined by AND (default), OR or EITHER…OR.
private struct PCRule: Hashable {
    var terms: [PCTerm]
    var join = PCJoin.and
    var isOr: Bool { join == .or }
    func admits(_ g: PCGladiator) -> Bool {
        switch join {
        case .and: return terms.allSatisfy { $0.holds(g) }
        case .or: return terms.contains { $0.holds(g) }
        case .xor: return terms.filter { $0.holds(g) }.count == 1
        }
    }

    /// The rule in words, for VoiceOver ("a red shield AND NOT a lion").
    var spoken: String {
        func atom(_ a: PCAtom) -> String {
            switch a {
            case .colour(let c): return "a \(c.word) shield"
            case .pet(let p): return "a \(["lion", "wolf", "eagle", "bear"][p.rawValue]) friend"
            case .weapon(let w): return "a \(["sword", "trident", "bow", "axe"][w.rawValue])"
            case .even: return "an even number"
            case .odd: return "an odd number"
            case .over(let n): return "a number more than \(n)"
            case .under(let n): return "a number less than \(n)"
            }
        }
        let parts = terms.map { ($0.not ? "NOT " : "") + atom($0.atom) }
        switch join {
        case .and: return parts.joined(separator: " AND ")
        case .or: return parts.joined(separator: " OR ")
        case .xor: return "EITHER " + parts.joined(separator: " OR ")
        }
    }
}

/// Which feature values gladiators may have at a level (fewer = less to look at).
private struct PCPool {
    var colours: [PCColour]
    var pets: [PCPet]
    var weapons: [PCWeapon]
    var numbers: Bool

    static let all = PCPool(colours: PCColour.allCases, pets: PCPet.allCases, weapons: PCWeapon.allCases, numbers: true)

    func random() -> PCGladiator {
        PCGladiator(colour: colours.dicePick()!, pet: pets.dicePick(),
                    weapon: weapons.dicePick()!, number: numbers ? LudusDice.int(1...9) : nil)
    }

    /// Every distinct gladiator this pool can make.
    var everyone: [PCGladiator] {
        var out: [PCGladiator] = []
        let ps: [PCPet?] = pets.isEmpty ? [nil] : pets.map { $0 }
        let ns: [Int?] = numbers ? Array(1...9).map { $0 } : [nil]
        for c in colours { for p in ps { for w in weapons { for n in ns {
            out.append(PCGladiator(colour: c, pet: p, weapon: w, number: n))
        } } } }
        return out
    }
}

private let pcNumberAtoms: [PCAtom] = [.even, .odd, .over(5), .under(4)]

private func pcNontrivial(_ r: PCRule, _ pool: PCPool) -> Bool {
    let e = pool.everyone
    return e.contains { r.admits($0) } && e.contains { !r.admits($0) }
}

/// A visible rule for levels I–V (and VII+ when the rule isn't secret), with its gladiator pool.
private func pcVisible(_ level: Int, avoiding old: PCRule?) -> (PCPool, PCRule) {
    func pick<T>(_ a: [T], _ n: Int) -> [T] { Array(a.diceShuffled().prefix(n)) }
    func t(_ a: PCAtom, not: Bool = false) -> PCTerm { PCTerm(atom: a, not: not) }
    func two(_ atoms: [PCAtom]) -> (PCAtom, PCAtom) {
        let a = atoms.dicePick()!
        let b = atoms.filter { $0.kind != a.kind }.dicePick()!
        return (a, b)
    }
    let feats = PCColour.allCases.map { PCAtom.colour($0) } + PCPet.allCases.map { PCAtom.pet($0) }
        + PCWeapon.allCases.map { PCAtom.weapon($0) }
    var last: (PCPool, PCRule)?
    for _ in 0..<200 {
        var pool: PCPool
        var rule: PCRule
        switch level {
        case 1:
            pool = PCPool(colours: pick(PCColour.allCases, 2), pets: [], weapons: [.sword], numbers: false)
            rule = PCRule(terms: [t(.colour(pool.colours.dicePick()!))])
        case 2:
            pool = PCPool(colours: pick(PCColour.allCases, 3), pets: pick(PCPet.allCases, 3), weapons: [.sword], numbers: false)
            let a: PCAtom = LudusDice.coin() ? .colour(pool.colours.dicePick()!) : .pet(pool.pets.dicePick()!)
            rule = PCRule(terms: [t(a)])
        case 3:
            pool = PCPool(colours: pick(PCColour.allCases, 3), pets: pick(PCPet.allCases, 3), weapons: pick(PCWeapon.allCases, 2), numbers: false)
            let cs = pool.colours.map { PCAtom.colour($0) }, ps = pool.pets.map { PCAtom.pet($0) }
            rule = LudusDice.coin() ? PCRule(terms: [t(cs.dicePick()!), t(ps.dicePick()!)])
                                 : PCRule(terms: [t((cs + ps).dicePick()!, not: true)])
        case 4:
            pool = PCPool(colours: PCColour.allCases, pets: PCPet.allCases, weapons: pick(PCWeapon.allCases, 3), numbers: false)
            let cs = pool.colours.map { PCAtom.colour($0) }, ps = pool.pets.map { PCAtom.pet($0) }
            let ws = pool.weapons.map { PCAtom.weapon($0) }
            switch LudusDice.int(0..<3) {
            case 0: rule = PCRule(terms: [t(cs.dicePick()!), t(ps.dicePick()!)], join: .or)
            case 1: rule = PCRule(terms: [t((cs + ps).dicePick()!), t(ws.dicePick()!)])
            default: rule = PCRule(terms: [t((cs + ps + ws).dicePick()!, not: true)])
            }
        case 5:
            pool = .all
            let n = pcNumberAtoms.dicePick()!
            switch LudusDice.int(0..<3) {
            case 0: rule = PCRule(terms: [t(n)])
            case 1: rule = PCRule(terms: [t(n), t(.colour(PCColour.allCases.dicePick()!))])
            default: rule = PCRule(terms: [t(n), t(.pet(PCPet.allCases.dicePick()!))], join: .or)
            }
        case 6:
            pool = .all
            let (a, b) = two(feats)
            switch LudusDice.int(0..<3) {
            case 0: rule = PCRule(terms: [t(a), t(b, not: true)])
            case 1: rule = PCRule(terms: [t(a), t(b)], join: .or)
            default: rule = PCRule(terms: [t(pcNumberAtoms.dicePick()!), t(a)])
            }
        default:
            // EITHER … OR (exclusive): one or the other, NOT both — the gladiator with both is out.
            pool = .all
            let (a, b) = two(feats + [.even, .odd])
            rule = PCRule(terms: [t(a), t(b)], join: .xor)
        }
        last = (pool, rule)
        if rule != old && pcNontrivial(rule, pool) { return (pool, rule) }
    }
    return last!
}

// MARK: Secret rules (VI+)

private let pcEveryone: [PCGladiator] = PCPool.all.everyone

private struct PCClue: Identifiable {
    var g: PCGladiator
    var admitted: Bool
    var example: Bool
    var id: UUID { g.id }
}

private let pcSingles: [PCAtom] = PCColour.allCases.map { .colour($0) } + PCPet.allCases.map { .pet($0) }
    + PCWeapon.allCases.map { .weapon($0) } + [.even, .odd]

/// Secret rules a level may pick: one feature (VI), or its NOT (VII), colour + animal (VIII), and
/// at the top colour EITHER…OR animal (IX+).
private func pcSecrets(_ level: Int) -> [[PCRule]] {
    let ones = pcSingles.map { PCRule(terms: [PCTerm(atom: $0)]) }
    let nots = pcSingles.map { PCRule(terms: [PCTerm(atom: $0, not: true)]) }
    var ands: [PCRule] = [], xors: [PCRule] = []
    for c in PCColour.allCases { for p in PCPet.allCases {
        ands.append(PCRule(terms: [PCTerm(atom: .colour(c)), PCTerm(atom: .pet(p))]))
        xors.append(PCRule(terms: [PCTerm(atom: .colour(c)), PCTerm(atom: .pet(p))], join: .xor))
    } }
    if level >= 9 { return [ones, nots, ands, xors, xors] }
    if level == 8 { return [ones, nots, ands, ands] }
    if level == 7 { return [ones, nots] }
    return [ones]
}

/// Features a player might suspect: every secret feature, plus the number rules the visible
/// plaques teach (> 5, < 4) — or clues of 7 ✓ 9 ✓ 2 ✗ 4 ✗ would fit "> 5" as well as "odd".
private let pcSuspects: [PCAtom] = pcSingles + [.over(5), .under(4)]

/// Every rule a player might suspect — every shape of rule the plaques have taught: any one
/// feature, any NOT, and any two features joined by AND, OR, "A but not B" (and, from IX, where
/// the plaques teach it, EITHER…OR). De-duplicated by meaning ("odd" and "not even" admit the same
/// gladiators) and with rules that admit everyone or no one dropped. Clues must rule out every one
/// of these but the secret — a far wider net than the secrets drawn — so no clue wall fits two.
private func pcHypotheses(xor: Bool) -> [PCHyp] {
    func t(_ a: PCAtom, _ not: Bool = false) -> PCTerm { PCTerm(atom: a, not: not) }
    var hs = pcSuspects.map { PCRule(terms: [t($0)]) } + pcSuspects.map { PCRule(terms: [t($0, true)]) }
    for (i, a) in pcSuspects.enumerated() {
        for b in pcSuspects[(i + 1)...] {
            hs.append(PCRule(terms: [t(a), t(b)]))
            hs.append(PCRule(terms: [t(a), t(b)], join: .or))
            hs.append(PCRule(terms: [t(a), t(b, true)]))          // a but not b
            hs.append(PCRule(terms: [t(b), t(a, true)]))          // b but not a
            if xor { hs.append(PCRule(terms: [t(a), t(b)], join: .xor)) }
        }
    }
    var seen = Set<[Bool]>(), uniq: [PCHyp] = []
    for r in hs {
        let v = pcEveryone.map(r.admits)
        guard v.contains(true), v.contains(false) else { continue }
        if seen.insert(v).inserted { uniq.append(PCHyp(rule: r, admits: v)) }
    }
    return uniq
}

/// A suspect rule with its verdict on every gladiator in `pcEveryone`, worked out once (the
/// clue search tests hundreds of suspects against each candidate clue).
private struct PCHyp {
    let rule: PCRule
    let admits: [Bool]
}

private let pcHypoPlain = pcHypotheses(xor: false)
private let pcHypoXor = pcHypotheses(xor: true)
/// The suspects a wall must rule out. EITHER…OR joins them once the child has met it (d ≥ 8.5),
/// whatever level the secret rule is drawn from — older wall kinds recur as review.
private func pcHypo(xor: Bool) -> [PCHyp] { xor ? pcHypoXor : pcHypoPlain }

/// Clue gladiators (labelled ✓ / ✗ by the secret rule) chosen until exactly ONE suspect rule
/// still fits them all — so the secret is always deducible. 2–5 clues in each row.
private func pcExamples(_ truth: PCRule, _ cands: [PCHyp]) -> [PCClue]? {
    var alive = cands
    var clues: [PCClue] = []
    func count(_ ok: Bool) -> Int { clues.filter { $0.admitted == ok }.count }
    while alive.count > 1 || count(true) < 2 || count(false) < 2 {
        if clues.count >= 10 { return nil }
        let needRow: Bool? = alive.count > 1 ? nil : (count(true) < 2)
        var best: (i: Int, ok: Bool, rest: [PCHyp], score: Int)?
        for _ in 0..<120 {
            let i = LudusDice.int(0..<pcEveryone.count)
            let g = pcEveryone[i], ok = truth.admits(g)
            if count(ok) >= 5 || (needRow != nil && ok != needRow!) { continue }
            if clues.contains(where: { $0.g.colour == g.colour && $0.g.pet == g.pet && $0.g.weapon == g.weapon }) { continue }
            let rest = alive.filter { $0.admits[i] == ok }
            let score = rest.count * 10 + count(ok)       // fewest suspects left, then balance rows
            if best == nil || score < best!.score { best = (i, ok, rest, score) }
        }
        guard let b = best, needRow != nil || b.rest.count < alive.count else { return nil }
        let e = pcEveryone[b.i]                          // a fresh copy (its own id)
        clues.append(PCClue(g: PCGladiator(colour: e.colour, pet: e.pet, weapon: e.weapon, number: e.number),
                            admitted: b.ok, example: true))
        alive = b.rest
    }
    return clues.diceShuffled()
}

private func pcHidden(_ level: Int, xor: Bool, avoiding old: PCRule?) -> (PCRule, [PCClue])? {
    let pools = pcSecrets(level)
    for _ in 0..<60 {
        let truth = pools.dicePick()!.dicePick()!
        if truth == old { continue }
        if let ex = pcExamples(truth, pcHypo(xor: xor || level >= 9)) { return (truth, ex) }
    }
    return nil
}

/// A gladiator for the rule: about half follow it. Under EITHER…OR, half of those turned away
/// have BOTH features — the case that makes "either…or" different from OR.
private func pcWalker(_ rule: PCRule, _ pool: PCPool) -> PCGladiator {
    let want = LudusDice.coin()
    let both = rule.join == .xor && !want && LudusDice.coin()
    for _ in 0..<400 {
        let g = pool.random()
        if rule.admits(g) == want && (!both || rule.terms.allSatisfy { $0.holds(g) }) { return g }
    }
    for _ in 0..<400 { let g = pool.random(); if rule.admits(g) == want { return g } }
    return pool.random()
}

// MARK: - Model

private enum PCMood {
    case walk, happy, sneaky, dizzy, sad
    var face: String {
        switch self {
        case .walk: return "😤"
        case .happy: return "😄"
        case .sneaky: return "😏"
        case .dizzy: return "😵‍💫"
        case .sad: return "😭"
        }
    }
}

private struct PCOutcome {
    var walker: PCGladiator
    var right: Bool
    var shouldEnter: Bool
    var reveal: Bool       // a secret rule, shown because the player missed
    var timedOut = false   // nobody called: the bars stopped him, but that earns nothing
}

@MainActor
private final class PortaModel: ArcadeModel {
    @Published var rule = PCRule(terms: [PCTerm(atom: .colour(.red))])
    @Published var pool = PCPool.all
    @Published var hidden = false
    @Published var clues: [PCClue] = []
    @Published var walker: PCGladiator?
    @Published var x: CGFloat = 0           // 0 = left edge, 1 = at the gate, > 1 = through it
    @Published var mood = PCMood.walk
    @Published var gateOpen = false
    @Published var decision: Bool?
    @Published var outcome: PCOutcome?
    @Published var leaving = false
    @Published var crowd = "🙂"
    @Published var ruleVersion = 0
    @Published var studying = false        // a new rule is up; the next gladiator waits for it
    @Published var asking = false          // he's at the bars (no clock) waiting for your call
    @Published var bonks = 0               // bumps each time a gladiator bounces off the bars (dust)
    /// The arena's frame in the shell's space (the view reports it), for the burst point.
    var arenaFrame: CGRect = .zero

    private var gen = 0
    private var walkStart = Date()
    private var marchedAt = Date.distantPast
    private var walkDur = 7.0
    private var waits = false               // this gladiator stops at the bars (no clock)
    private var sinceRule = 0
    private var ruleStale = true

    /// About 75 s a level for a child: ~4.5 s a gladiator at I → 5.5 s by VI: 12 at I (55 s), then 14 (~75 s).
    override func perLevel(_ level: Int) -> Int { level == 1 ? 12 : 14 }

    init() {
        super.init(key: GameID.portaCustos.rawValue)
        #if DEBUG
        if ProcessInfo.processInfo.environment["LUDUS_SELFCHECK"] != nil { LudusDice.quietly { pcSelfCheck() } }
        #endif
    }

    override func onBegin() {
        ruleStale = true
        nextWalker()
    }

    override func onLevelUp() { ruleStale = true }

    /// Runs `f` after `s` seconds unless a new gladiator or run has started meanwhile.
    private func later(_ s: Double, _ f: @escaping () -> Void) {
        let g = gen
        DispatchQueue.main.asyncAfter(deadline: .now() + s) { [weak self] in
            guard let self, self.gen == g, self.phase == .playing else { return }
            f()
        }
    }

    private func makeRule() {
        let old = rule
        ruleStale = false
        sinceRule = 0
        // Secret walls take over from VI; from 8.5 the EITHER…OR plaques win some of the stage back.
        var secret = LudusDice.unit() < ramp(0, 0.8, from: 5.5, to: 7) - ramp(0, 0.3, from: 8.5, to: 9.5)
        var kind = 1 + tier([1, 2, 3, 4, 5, 6.5, 8.5])
        #if DEBUG
        // LUDUS_PC_KIND=n: always a visible rule of content kind n (1…7), to check how it reads.
        if let k = Int(ProcessInfo.processInfo.environment["LUDUS_PC_KIND"] ?? "") { kind = k; secret = false }
        #endif
        if secret, let h = pcHidden(6 + tier([5.5, 7, 8, 9.5]), xor: d >= 8.5, avoiding: old) {
            rule = h.0; pool = .all; clues = h.1; hidden = true
        } else {
            (pool, rule) = pcVisible(kind, avoiding: old)
            clues = []; hidden = false
        }
        ruleVersion += 1
    }

    private func nextWalker() {
        gen += 1
        let span = d < 2 ? 6 : (hidden ? 4 : 3)
        let fresh = ruleStale || sinceRule >= span
        if fresh { makeRule() }
        var t = Transaction(); t.disablesAnimations = true
        withTransaction(t) {
            walker = nil; x = 0; mood = .walk; leaving = false; decision = nil; asking = false
        }
        withAnimation(.easeOut(duration: 0.25)) { outcome = nil; gateOpen = false; crowd = "🙂" }
        // A NEW rule gets the stage to itself first (the plaque glows, nobody marches), so the
        // march never starts while the child is still reading it — longer for a clue wall.
        let study = !fresh ? 0.05 : (hidden ? ramp(4, 3, from: 5.5, to: 10) : (rule.join == .xor ? 3 : 1.5))
        withAnimation(.easeOut(duration: 0.2)) { studying = fresh }
        later(study) { [unowned self] in march() }
    }

    /// The gladiator sets off. Early on (d < 2.5) there is no clock: he walks up to the bars and
    /// WAITS for your call. After that, waiting means SHUT — he marches into the bars — and the
    /// march starts long (9 s) and quickens smoothly.
    private func march() {
        withAnimation(.easeOut(duration: 0.3)) { studying = false }
        let w = pcWalker(rule, pool)
        var t = Transaction(); t.disablesAnimations = true
        withTransaction(t) { walker = w; x = 0 }
        marchedAt = Date()
        waits = d < 2.5
        walkDur = waits ? 3.5 : (hidden ? ramp(8, 5.5, from: 5.5, to: 11) : ramp(9, 4.5, from: 2.5, to: 11))
        // EITHER…OR is the newest idea: its gladiators march slower while it beds in.
        if !waits && !hidden && rule.join == .xor { walkDur += ramp(2.5, 1, from: 8.5, to: 10.5) }
        // Relaxed timing (Tabularium): the timed march takes 1.5× as long.
        if !waits { walkDur = paced(walkDur) }
        later(0.05) { [unowned self] in
            walkStart = Date()
            withAnimation(waits ? .easeOut(duration: walkDur) : .linear(duration: walkDur)) { x = waits ? 0.9 : 1 }
            later(walkDur) { [unowned self] in
                guard decision == nil else { return }
                if waits { withAnimation(.spring(response: 0.3, dampingFraction: 0.6)) { asking = true } }
                else { decide(open: false, timedOut: true) }
            }
        }
    }

    /// The player's call (OPEN / SHUT button) — or, `timedOut`, nobody called and he walked into
    /// the bars. A timed-out SHUT that happens to be right scores nothing: idling isn't playing.
    func decide(open: Bool, timedOut: Bool = false) {
        guard phase == .playing, decision == nil, let w = walker else { return }
        decision = open
        asking = false
        let p = CGFloat(min(1, max(0, Date().timeIntervalSince(walkStart) / walkDur)))
        let should = rule.admits(w), right = open == should
        if open {
            Sfx.play(.creak)
            withAnimation(.easeOut(duration: 0.3)) { gateOpen = true }
            let d = 0.4 + Double(1.45 - p) * 0.6
            withAnimation(.easeIn(duration: d)) { x = 1.45 }
            mood = right ? .happy : .sneaky
            later(d * 0.7) { [unowned self] in resolve(w, entered: true, should: should, timedOut: false) }
        } else {
            let d = 0.1 + Double(1 - p) * 0.5
            withAnimation(.easeIn(duration: d)) { x = 1 }
            later(d) { [unowned self] in
                Sfx.play(.clang, volume: 0.8)
                bonks += 1
                mood = right ? .dizzy : .sad
                withAnimation(.spring(response: 0.4, dampingFraction: 0.42)) { x = 0.8 }
                resolve(w, entered: false, should: should, timedOut: timedOut)
            }
        }
    }

    private func resolve(_ w: PCGladiator, entered: Bool, should: Bool, timedOut: Bool) {
        let right = entered == should
        let idle = timedOut && right
        withAnimation(.spring(response: 0.3, dampingFraction: 0.7)) {
            outcome = PCOutcome(walker: w, right: right, shouldEnter: should, reveal: hidden && !right, timedOut: idle)
            crowd = idle ? "😴" : (right ? "🙌" : "😱")
        }
        if entered { Sfx.play(.whoosh, volume: 0.7) }
        // The crowd: a cheer for a right call, a sympathetic "awww" for a wrong one.
        if !idle { Sfx.play(right ? .cheer : .groan, volume: 0.7) }
        if hidden {
            addClue(w, should)
            if !right { ruleStale = true }       // the secret is out — a fresh one next
        }
        sinceRule += 1
        if idle { combo = 0 }                    // no point, no heart — and the streak is over
        else if right {
            if arenaFrame.width > 0 {
                let w = arenaFrame.width, h = arenaFrame.height
                burst(at: CGPoint(x: arenaFrame.minX + w - min(112, w * 0.29) / 2 - 8, y: arenaFrame.minY + h * 0.86 - h * 0.39))
            }
            hit(points: hidden ? 2 : 1)
            praise(gen)
        } else { miss(delay: 2.3) }
        let wait = right ? 1.05 : 2.5            // a miss lingers so the reason sinks in
        later(wait - 0.3) { [unowned self] in withAnimation(.easeIn(duration: 0.3)) { leaving = true } }
        later(wait) { [unowned self] in if !dying { nextWalker() } }
    }

    /// A judged gladiator joins the clue wall (rows hold 5; the oldest non-example makes room).
    private func addClue(_ w: PCGladiator, _ ok: Bool) {
        if clues.filter({ $0.admitted == ok }).count >= 5 {
            guard let i = clues.firstIndex(where: { $0.admitted == ok && !$0.example }) else { return }
            clues.remove(at: i)
        }
        withAnimation(.spring(response: 0.35, dampingFraction: 0.7)) {
            clues.append(PCClue(g: w, admitted: ok, example: false))
        }
    }

    override func botAct(correct: Bool) {
        // (The walker is set a beat before his walk clock restarts: wait for the new walk.)
        guard decision == nil, let w = walker, walkStart >= marchedAt, Date().timeIntervalSince(walkStart) > 0.8 else { return }
        let should = rule.admits(w)
        decide(open: correct ? should : !should)
    }
}

#if DEBUG
/// LUDUS_SELFCHECK=1: every generated rule is non-trivial, gladiators split ~50/50, and every
/// secret rule is pinned down by its clues alone (exactly one candidate fits). Prints a summary.
@MainActor private func pcSelfCheck() {
    var lines: [String] = []
    for level in 1...10 {
        var trivial = 0, follow = 0, total = 0
        var exCounts: [Int] = [], ambiguous = 0, failed = 0, xorAmbiguous = 0, bothOut = 0, xorWrong = 0
        let cands = level >= 6 ? pcHypo(xor: level >= 9) : []
        for k in 0..<300 {
            let (pool, rule) = pcVisible(level, avoiding: nil)
            if !pcNontrivial(rule, pool) { trivial += 1 }
            for _ in 0..<4 {
                total += 1
                let g = pcWalker(rule, pool)
                if rule.admits(g) { follow += 1 }
                if rule.join == .xor {
                    // EITHER…OR by hand: in iff exactly one of the two holds.
                    let a = rule.terms[0].holds(g), b = rule.terms[1].holds(g)
                    if rule.admits(g) != (a != b) { xorWrong += 1 }
                    if a && b { bothOut += 1 }
                }
            }
            if level >= 6 && k < 120 {
                // Each wall kind as drawn before EITHER…OR is taught (d < 8.5) and after (as review).
                let xorTime = k % 2 == 1 || level >= 9
                guard let h = pcHidden(level, xor: xorTime, avoiding: nil) else { failed += 1; continue }
                let (truth, ex) = h
                exCounts.append(ex.count)
                let fits = (xorTime ? pcHypoXor : cands).map(\.rule).filter { c in ex.allSatisfy { c.admits($0.g) == $0.admitted } }
                if fits.count != 1 || pcEveryone.map(fits[0].admits) != pcEveryone.map(truth.admits) { ambiguous += 1 }
                if ex.filter(\.admitted).count > 5 || ex.filter({ !$0.admitted }).count > 5 { ambiguous += 1 }
                // From d 8.5 a wall must not ALSO fit an EITHER…OR rule: a failure, not info.
                if xorTime {
                    let xfits = pcHypoXor.map(\.rule).filter { c in ex.allSatisfy { c.admits($0.g) == $0.admitted } }
                    if xfits.count != 1 { xorAmbiguous += 1 }
                }
            }
        }
        var s = "L\(level): visible trivial=\(trivial) follow=\(follow)/\(total)"
        if level >= 7 { s += " xorWrong=\(xorWrong) bothOut=\(bothOut)" }
        if level >= 6 {
            let avg = Double(exCounts.reduce(0, +)) / Double(max(1, exCounts.count))
            s += " secret ambiguous=\(ambiguous) failed=\(failed) clues avg=\(String(format: "%.1f", avg)) max=\(exCounts.max() ?? 0) alsoFitsXor(d≥8.5)=\(xorAmbiguous) hyps=\(cands.count)"
            if ambiguous + failed + xorAmbiguous > 0 { s += "  ❌ FAIL" }
        }
        lines.append(s)
    }
    let out = "PORTA SELFCHECK\n" + lines.joined(separator: "\n")
    print(out)
    try? out.write(to: FileManager.default.temporaryDirectory.appendingPathComponent("porta_selfcheck.txt"), atomically: true, encoding: .utf8)
}
#endif

// MARK: - Pictures

/// A shield in a colour, optionally with a number or a short label on it.
private struct PCShield: View {
    let hex: UInt
    var label: String?
    let size: CGFloat
    /// The colour's pattern (red stripes, blue dots, green chevrons), so shields part without hue.
    var pattern: SwatchPattern = .plain
    var body: some View {
        ZStack {
            Image(systemName: "shield.fill").resizable().scaledToFit()
                .foregroundStyle(LinearGradient(colors: [luShade(hex, 50), Color(hex: hex), luShade(hex, -45)],
                                                startPoint: .top, endPoint: .bottom))
            if pattern != .plain {
                SwatchPatternView(pattern: pattern, ink: pattern.ink.opacity(label == nil ? 1 : 0.7),
                                  unit: max(5, size * 0.17))
                    .mask(Image(systemName: "shield.fill").resizable().scaledToFit())
            }
            Image(systemName: "shield").resizable().scaledToFit()
                .foregroundStyle(Color.white.opacity(0.6))
            if let label {
                Text(label).font(luFont(size * (label.count > 3 ? 0.24 : label.count > 2 ? 0.3 : 0.42)))
                    .foregroundStyle(.white)
                    .shadow(color: .black.opacity(0.7), radius: 1.5).lineLimit(1).minimumScaleFactor(0.7)
                    .padding(.horizontal, size * 0.12).offset(y: -size * 0.04)
            }
        }
        .frame(width: size * 0.86, height: size)
    }
}

private struct PCAtomGlyph: View {
    let atom: PCAtom
    let size: CGFloat
    var body: some View {
        switch atom {
        case .colour(let c):
            // The shield and its colour's name: never hue alone.
            HStack(spacing: size * 0.08) {
                PCShield(hex: c.hex, size: size, pattern: c.pattern)
                Text(c.word).font(luFont(max(14, size * 0.3), .black)).foregroundStyle(Color(hex: 0x3a2410))
                    .fixedSize()
            }
        case .pet(let p): Text(p.emoji).font(.system(size: size * 0.82))
        case .weapon(let w): Text(w.emoji).font(.system(size: size * 0.82))
        // The concept by name: "2 4 6" read as "only 2, 4 or 6" (is 8 allowed?).
        case .even: PCShield(hex: 0x9a7b4f, label: "EVEN", size: size)
        case .odd: PCShield(hex: 0x9a7b4f, label: "ODD", size: size)
        case .over(let n): PCShield(hex: 0x9a7b4f, label: "> \(n)", size: size)
        case .under(let n): PCShield(hex: 0x9a7b4f, label: "< \(n)", size: size)
        }
    }
}

/// The red "no" ring + slash drawn over a NOT term. Red and see-through, so the thing it
/// forbids still reads underneath (a dark slash hid the dagger, which lies along it).
private struct PCNoSign: View {
    let size: CGFloat
    var body: some View {
        ZStack {
            Circle().stroke(Color(hex: 0xd2322a), lineWidth: size * 0.09)
            Capsule().fill(Color(hex: 0xd2322a)).frame(width: size * 0.08, height: size * 0.9)
                .rotationEffect(.degrees(-45))
        }
        .opacity(0.8)
        .frame(width: size, height: size)
    }
}

/// One rule term on an ivory tile; `mark` adds a ✓ / ✗ badge (does this gladiator meet it?).
private struct PCChip: View {
    let term: PCTerm
    let size: CGFloat
    var mark: Bool?
    var body: some View {
        // A colour term is wider: the shield and its colour's name side by side.
        let wide: Bool = { if case .colour = term.atom { return true }; return false }()
        ZStack {
            RoundedRectangle(cornerRadius: size * 0.22).fill(Color(hex: Lu.ink))
            PCAtomGlyph(atom: term.atom, size: size * 0.68)
            if term.not { PCNoSign(size: size * 0.84) }
        }
        .frame(width: wide ? size * 1.6 : size, height: size)
        // Named in words too, like AND / OR (the logic words the course will use).
        .overlay(alignment: .bottom) {
            if term.not {
                Text("NOT").font(luFont(max(11, size * 0.15), .heavy)).tracking(1)
                    .foregroundStyle(.white)
                    .padding(.horizontal, size * 0.07).padding(.vertical, 1)
                    .background(Capsule().fill(Color(hex: 0xb02a22)))
                    .offset(y: size * 0.1)
            }
        }
        .overlay(alignment: .topTrailing) {
            if let m = mark {
                Image(systemName: m ? "checkmark.circle.fill" : "xmark.circle.fill")
                    .font(.system(size: size * 0.36, weight: .bold))
                    .foregroundStyle(.white, Color(hex: m ? Lu.mint : Lu.coral))
                    .offset(x: size * 0.14, y: -size * 0.14)
            }
        }
    }
}

private struct PCRuleRow: View {
    let rule: PCRule
    let size: CGFloat
    var marks: PCGladiator?
    var joinHex: UInt = Lu.gold            // the AND / OR words (darker on the sand strip)
    var body: some View {
        HStack(spacing: size * 0.16) {
            if rule.join == .xor {
                // EITHER … OR: the Logic course's exclusive or (one or the other, not both).
                Text("EITHER").font(luFont(size * 0.2, .heavy)).foregroundStyle(Color(hex: joinHex))
                    .fixedSize()
            }
            ForEach(Array(rule.terms.enumerated()), id: \.offset) { i, term in
                if i > 0 {
                    // AND = "+" with its word; OR is just the word (a big "or" over a small
                    // "OR" read as "or or").
                    VStack(spacing: -2) {
                        if rule.join != .and {
                            Text("OR").font(luFont(size * 0.3, .heavy))
                        } else {
                            Text("+").font(luFont(size * 0.55))
                            Text("AND").font(luFont(size * 0.17, .heavy))
                        }
                    }
                    .foregroundStyle(Color(hex: joinHex))
                    .fixedSize()                   // never squeezed away in the narrow verdict strip
                }
                PCChip(term: term, size: size, mark: marks.map { term.holds($0) })
            }
        }
    }
}

/// A gladiator, drawn: sandalled legs, a tunic, a face that reacts under a crested bronze helmet,
/// his shield (colour + number) held in front, his weapon raised, and his animal friend at his heels.
private struct PCFigure: View {
    let g: PCGladiator
    let mood: PCMood
    let size: CGFloat
    var body: some View {
        let s = size
        ZStack {
            // Legs + sandals
            ForEach([0.43, 0.57], id: \.self) { x in
                Capsule().fill(Color(hex: g.limbHex)).frame(width: s * 0.08, height: s * 0.26).position(x: s * x, y: s * 0.84)
                Capsule().fill(Color(hex: 0x7a4a26)).frame(width: s * 0.12, height: s * 0.05).position(x: s * (x + 0.02), y: s * 0.97)
            }
            // Tunic
            PCTunic().fill(LinearGradient(colors: [Color(hex: 0xb8a68a), Color(hex: 0x8a7458)], startPoint: .top, endPoint: .bottom))
                .frame(width: s * 0.36, height: s * 0.36).position(x: s * 0.5, y: s * 0.6)
            Capsule().fill(Color(hex: 0x6a4a26)).frame(width: s * 0.34, height: s * 0.04).position(x: s * 0.5, y: s * 0.62)
            // Weapon arm (raised, behind the head)
            Capsule().fill(Color(hex: g.limbHex)).frame(width: s * 0.07, height: s * 0.22)
                .rotationEffect(.degrees(-30)).position(x: s * 0.68, y: s * 0.44)
            Text(g.weapon.emoji).font(.system(size: s * 0.28)).position(x: s * 0.78, y: s * 0.3)
            // Head
            Circle().fill(Color(hex: g.skinHex)).frame(width: s * 0.24).position(x: s * 0.5, y: s * 0.3)
            PCFace(mood: mood, s: s * 0.24).position(x: s * 0.5, y: s * 0.31)
            // Helmet: bronze dome + red crest + cheek guard
            Circle().trim(from: 0.5, to: 1).fill(LinearGradient(colors: [Color(hex: 0xf2d38a), Color(hex: 0xb07e30)], startPoint: .top, endPoint: .bottom))
                .frame(width: s * 0.27, height: s * 0.27).position(x: s * 0.5, y: s * 0.28)
            Capsule().fill(Color(hex: 0xc9973e)).frame(width: g.helmet == 2 ? s * 0.4 : s * 0.3, height: s * 0.035).position(x: s * 0.5, y: s * 0.28)
            helmetTop(s)
            // Shield in front
            PCShield(hex: g.colour.hex, label: g.number.map(String.init), size: s * 0.46, pattern: g.colour.pattern)
                .position(x: s * 0.4, y: s * 0.62)
            // Animal friend at his heels
            if let p = g.pet { Text(p.emoji).font(.system(size: s * 0.3)).position(x: s * 0.13, y: s * 0.86) }
        }
        .frame(width: s, height: s)
        .background(alignment: .bottom) {
            Ellipse().fill(Color.black.opacity(0.22)).frame(width: s * 0.8, height: s * 0.1).offset(y: s * 0.04)
        }
    }
}

extension PCFigure {
    /// The helmet's top, one of four: a crest, a tall plume, a broad-brimmed knob, a fan of feathers.
    @ViewBuilder func helmetTop(_ s: CGFloat) -> some View {
        let crest = LinearGradient(colors: [Color(hex: g.crestHex), luShade(g.crestHex, -45)], startPoint: .top, endPoint: .bottom)
        switch g.helmet {
        case 1:
            Capsule().fill(crest).frame(width: s * 0.07, height: s * 0.24)
                .rotationEffect(.degrees(-8)).position(x: s * 0.52, y: s * 0.06)
        case 2:
            Circle().fill(Color(hex: 0xc9973e)).frame(width: s * 0.07).position(x: s * 0.5, y: s * 0.15)
            Capsule().fill(crest).frame(width: s * 0.05, height: s * 0.09).position(x: s * 0.5, y: s * 0.1)
        case 3:
            ForEach([-22.0, 0, 22], id: \.self) { a in
                Capsule().fill(crest).frame(width: s * 0.05, height: s * 0.17)
                    .rotationEffect(.degrees(a), anchor: .bottom)
                    .position(x: s * 0.5, y: s * 0.085)
            }
        default:
            PCCrest().fill(crest).frame(width: s * 0.26, height: s * 0.1).position(x: s * 0.5, y: s * 0.13)
        }
    }
}

private struct PCTunic: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX + r.width * 0.18, y: r.minY))
        p.addLine(to: CGPoint(x: r.maxX - r.width * 0.18, y: r.minY))
        p.addLine(to: CGPoint(x: r.maxX, y: r.maxY))
        p.addLine(to: CGPoint(x: r.minX, y: r.maxY))
        p.closeSubpath()
        return p
    }
}

private struct PCCrest: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.maxY))
        p.addQuadCurve(to: CGPoint(x: r.maxX, y: r.maxY), control: CGPoint(x: r.midX, y: r.minY - r.height))
        p.closeSubpath()
        return p
    }
}

/// The gladiator's face: eyes, brows and mouth change with his mood.
private struct PCFace: View {
    let mood: PCMood
    let s: CGFloat
    var body: some View {
        let ink = Color(hex: 0x2a1a10)
        ZStack {
            ForEach([-1.0, 1.0], id: \.self) { k in
                Group {
                    if mood == .dizzy {
                        ZStack {
                            Capsule().fill(ink).frame(width: s * 0.06, height: s * 0.2).rotationEffect(.degrees(45))
                            Capsule().fill(ink).frame(width: s * 0.06, height: s * 0.2).rotationEffect(.degrees(-45))
                        }
                    } else if mood == .happy {
                        PCArc().stroke(ink, style: StrokeStyle(lineWidth: s * 0.06, lineCap: .round))
                            .frame(width: s * 0.16, height: s * 0.07).rotationEffect(.degrees(180))
                    } else {
                        Circle().fill(ink).frame(width: s * 0.13)
                    }
                }
                .offset(x: CGFloat(k) * s * 0.18, y: s * 0.04)
                // Brows: stern while marching, a raised one when sneaky
                if mood == .walk || mood == .sneaky {
                    Capsule().fill(ink).frame(width: s * 0.2, height: s * 0.05)
                        .rotationEffect(.degrees(mood == .sneaky && k > 0 ? -20 : k * 18))
                        .offset(x: CGFloat(k) * s * 0.18, y: -s * (mood == .sneaky && k > 0 ? 0.14 : 0.09))
                }
            }
            switch mood {
            case .happy:
                PCArc().fill(Color(hex: 0x8a2a1a)).frame(width: s * 0.36, height: s * 0.14).offset(y: s * 0.24)
            case .sad:
                PCArc().stroke(Color(hex: 0x8a2a1a), style: StrokeStyle(lineWidth: s * 0.06, lineCap: .round))
                    .frame(width: s * 0.28, height: s * 0.08).rotationEffect(.degrees(180)).offset(y: s * 0.28)
                Ellipse().fill(Color(hex: 0x6ab8f0)).frame(width: s * 0.08, height: s * 0.12).offset(x: s * 0.24, y: s * 0.18)
            case .sneaky:
                Capsule().fill(Color(hex: 0x8a2a1a)).frame(width: s * 0.26, height: s * 0.05)
                    .rotationEffect(.degrees(-12)).offset(x: s * 0.04, y: s * 0.26)
            case .dizzy:
                Ellipse().stroke(Color(hex: 0x8a2a1a), lineWidth: s * 0.05).frame(width: s * 0.16, height: s * 0.12).offset(y: s * 0.26)
            case .walk:
                Capsule().fill(Color(hex: 0x8a2a1a)).frame(width: s * 0.24, height: s * 0.05).offset(y: s * 0.26)
            }
        }
        .frame(width: s, height: s)
    }
}

private struct PCArc: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.minY))
        p.addQuadCurve(to: CGPoint(x: r.maxX, y: r.minY), control: CGPoint(x: r.midX, y: r.maxY * 2 - r.minY))
        p.closeSubpath()
        return p
    }
}

/// The arena outside the gate: sky, the packed stands, a sandstone wall and the sand.
private struct PCBackdrop: View {
    var body: some View {
        GeometryReader { g in
            let h = g.size.height
            VStack(spacing: 0) {
                LinearGradient(colors: [Color(hex: 0x5fa8e0), Color(hex: 0xa8d4f0)], startPoint: .top, endPoint: .bottom)
                    .frame(height: h * 0.07)
                Canvas { ctx, size in
                    let tiers = 4
                    let th = size.height / CGFloat(tiers)
                    let colours: [UInt] = [0xe0684f, 0x4fa6cf, 0xf5c542, 0x63b96b, 0xa96fd6, 0xf6ecd4]
                    for t in 0..<tiers {
                        let y = CGFloat(t) * th
                        ctx.fill(Path(CGRect(x: 0, y: y, width: size.width, height: th)),
                                 with: .color(Color(hex: t % 2 == 0 ? 0xb88a5c : 0xa77a4f)))
                        var x: CGFloat = CGFloat(t % 2) * 7 + 3
                        var i = t * 5
                        while x < size.width {
                            ctx.fill(Path(ellipseIn: CGRect(x: x, y: y + th * 0.12, width: 9, height: 9)), with: .color(Color(hex: 0xf1c79a)))
                            ctx.fill(Path(roundedRect: CGRect(x: x - 1, y: y + th * 0.12 + 8, width: 11, height: th * 0.5), cornerRadius: 3),
                                     with: .color(Color(hex: colours[(i * 7 + t) % colours.count])))
                            x += 14; i += 1
                        }
                    }
                }
                .frame(height: h * 0.2)
                Rectangle().fill(Color(hex: 0x7a5232)).frame(height: 6)
                // Sandstone wall with block courses
                Canvas { ctx, size in
                    ctx.fill(Path(CGRect(origin: .zero, size: size)),
                             with: .linearGradient(Gradient(colors: [Color(hex: 0xd2ac74), Color(hex: 0xb08550)]),
                                                   startPoint: .zero, endPoint: CGPoint(x: 0, y: size.height)))
                    let bh: CGFloat = 34, bw: CGFloat = 70
                    var y: CGFloat = 0, row = 0
                    while y < size.height {
                        var line = Path()
                        line.move(to: CGPoint(x: 0, y: y)); line.addLine(to: CGPoint(x: size.width, y: y))
                        ctx.stroke(line, with: .color(.black.opacity(0.1)), lineWidth: 2)
                        var x: CGFloat = row % 2 == 0 ? 0 : bw / 2
                        while x < size.width {
                            var v = Path()
                            v.move(to: CGPoint(x: x, y: y)); v.addLine(to: CGPoint(x: x, y: y + bh))
                            ctx.stroke(v, with: .color(.black.opacity(0.08)), lineWidth: 2)
                            x += bw
                        }
                        y += bh; row += 1
                    }
                }
                LinearGradient(colors: [Color(hex: 0xe6c98f), Color(hex: 0xd2ad6e)], startPoint: .top, endPoint: .bottom)
                    .frame(height: h * 0.24)
            }
        }
    }
}

/// A clue card for the secret-rule wall: the animal and the weapon across the top, the shield
/// (colour + number) big below — every feature a rule can name, large enough to read on a phone.
private struct PCMini: View {
    let g: PCGladiator
    let width: CGFloat, height: CGFloat
    var body: some View {
        VStack(spacing: 0) {
            HStack(spacing: 0) {
                Text(g.pet?.emoji ?? "").font(.system(size: width * 0.4))
                Spacer(minLength: 0)
                Text(g.weapon.emoji).font(.system(size: width * 0.36))
            }
            .padding(.horizontal, 3)
            PCShield(hex: g.colour.hex, label: g.number.map(String.init), size: height * 0.56, pattern: g.colour.pattern)
        }
        .padding(.vertical, 3)
        .frame(width: width, height: height)
        .background(RoundedRectangle(cornerRadius: 10).fill(Color(hex: Lu.ink).opacity(0.92)))
    }
}

/// Walks the figure along the lane from `x` (animatable, so every frame gets a stride bob).
private struct PCStride: AnimatableModifier {
    var x: CGFloat
    let from: CGFloat, to: CGFloat, footY: CGFloat, height: CGFloat
    var cadence: CGFloat = 1
    var animatableData: CGFloat {
        get { x }
        set { x = newValue }
    }
    func body(content: Content) -> some View {
        let px = from + (to - from) * x
        let inside = max(0, x - 1.02)                 // past the bars: shrink into the dark
        content
            .scaleEffect(1 - inside * 0.9, anchor: .bottom)
            .rotationEffect(.degrees(Double(sin(x * 30 * cadence)) * 3))
            .opacity(Double(1 - min(1, inside / 0.35)))
            .position(x: px, y: footY - height / 2 - abs(sin(x * 15 * cadence)) * 7 / cadence)
    }
}

/// An arched opening.
private struct PCArch: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        let rad = r.width / 2
        p.move(to: CGPoint(x: r.minX, y: r.maxY))
        p.addLine(to: CGPoint(x: r.minX, y: r.minY + rad))
        p.addArc(center: CGPoint(x: r.midX, y: r.minY + rad), radius: rad,
                 startAngle: .degrees(180), endAngle: .degrees(0), clockwise: false)
        p.addLine(to: CGPoint(x: r.maxX, y: r.maxY))
        p.closeSubpath()
        return p
    }
}

/// The iron grid of the portcullis.
private struct PCBars: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        let cols = 5, rows = 6
        for i in 0..<cols {
            let x = r.minX + r.width * (CGFloat(i) + 0.5) / CGFloat(cols)
            p.move(to: CGPoint(x: x, y: r.minY)); p.addLine(to: CGPoint(x: x, y: r.maxY))
        }
        for j in 1..<rows {
            let y = r.minY + r.height * CGFloat(j) / CGFloat(rows)
            p.move(to: CGPoint(x: r.minX, y: y)); p.addLine(to: CGPoint(x: r.maxX, y: y))
        }
        return p
    }
}

private struct PCGate: View {
    let open: Bool
    let w: CGFloat, h: CGFloat
    var body: some View {
        ZStack {
            PCArch().fill(LinearGradient(colors: [Color(hex: 0x0d0718), Color(hex: 0x2a1a10)],
                                         startPoint: .top, endPoint: .bottom))
            PCBars().stroke(Color(hex: 0x4a4656), style: StrokeStyle(lineWidth: w * 0.07, lineCap: .round))
                .overlay(PCBars().stroke(Color(hex: 0x8d8899), lineWidth: w * 0.02))
                .offset(y: open ? -h * 0.86 : 0)
                .clipShape(PCArch())
            PCArch().stroke(LinearGradient(colors: [Color(hex: 0xe2c48e), Color(hex: 0x9c7442)],
                                           startPoint: .top, endPoint: .bottom), lineWidth: w * 0.13)
        }
        .frame(width: w, height: h)
    }
}

// MARK: - View

struct PortaCustosView: View {
    let onClose: () -> Void
    @StateObject private var model = PortaModel()

    var body: some View {
        ArcadeShell(model: model,
                    spec: GameID.portaCustos.spec ?? GameSpec(title: "Porta Custos", mechanic: "", premise: "", game: .portaCustos),
                    accent: Lu.grape, onClose: onClose,
                    backdrop: { PCBackdrop() }) {
            VStack(spacing: 10) {
                HUDSpace(56)
                plaque
                PCArena(model: model).frame(minHeight: 200)
                strip.frame(height: 74)
                buttons
            }
            .padding(.horizontal, 14).padding(.bottom, 8)
        }
    }

    // MARK: Rule plaque

    private var plaque: some View {
        VStack(spacing: 6) {
            if model.hidden {
                HStack(spacing: 6) {
                    Text("🕵️").font(.system(size: 18))
                    Text("Secret rule").font(luSerif(15, .heavy)).textCase(.uppercase).tracking(2)
                }
                .foregroundStyle(Color(hex: Lu.gold))
                GeometryReader { g in
                    VStack(spacing: 6) {
                        clueRow(true, width: g.size.width)
                        clueRow(false, width: g.size.width)
                    }
                }
            } else {
                HStack(spacing: 6) {
                    Text("🚪").font(.system(size: 18))
                    Text("Only let in").font(luSerif(15, .heavy)).textCase(.uppercase).tracking(2)
                }
                .foregroundStyle(Color(hex: Lu.gold))
                PCRuleRow(rule: model.rule, size: model.rule.terms.count == 1 ? 104 : (model.rule.join == .xor ? 76 : 84))
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel("Only let in gladiators with " + model.rule.spoken)
                    .id(model.ruleVersion)
                    .transition(.scale(scale: 0.4).combined(with: .opacity))
                Spacer(minLength: 0)
                // The two ORs, told apart in words (the Logic course's inclusive vs exclusive or).
                if model.rule.join != .and {
                    Text(model.rule.join == .xor ? "one or the other — NOT both" : "this one, that one, or both")
                        .font(luFont(14, .heavy)).foregroundStyle(Color(hex: 0xfff4dc))
                        .padding(.top, 4)
                }
            }
        }
        .padding(.vertical, 10).padding(.horizontal, 10)
        .frame(maxWidth: .infinity)
        .frame(height: model.hidden ? 200 : 176)
        .background(RoundedRectangle(cornerRadius: 14)
            .fill(LinearGradient(colors: [Color(hex: 0x6a4a34), Color(hex: 0x4a3224)], startPoint: .top, endPoint: .bottom)))
        .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(hex: 0xd9a84a), lineWidth: 3))
        .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color(hex: 0xd9a84a).opacity(0.4), lineWidth: 1).padding(5))
        // A new rule glows while the next gladiator waits for the child to read it.
        .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(hex: Lu.gold), lineWidth: 5)
            .shadow(color: Color(hex: Lu.gold), radius: 8).opacity(model.studying ? 1 : 0))
        .overlay(alignment: .bottom) {
            if model.studying {
                Text("NEW RULE").font(luFont(12, .heavy)).tracking(1.5).foregroundStyle(Color(hex: Lu.inkDark))
                    .padding(.horizontal, 8).padding(.vertical, 3)
                    .background(Capsule().fill(Color(hex: Lu.gold)))
                    .offset(y: 9)
                    .transition(.scale.combined(with: .opacity))
            }
        }
        .shadow(color: .black.opacity(0.35), radius: 6, y: 4)
        .animation(.spring(response: 0.4, dampingFraction: 0.55), value: model.ruleVersion)
    }

    /// A row of clue cards, as big as five across the plaque allow (they were 56 pt on a phone,
    /// and the animal and weapon on them were hard to read).
    private func clueRow(_ ok: Bool, width: CGFloat) -> some View {
        let w = min(76, (width - 26 - 4 * 4) / 5)
        return HStack(spacing: 4) {
            Image(systemName: ok ? "checkmark.circle.fill" : "xmark.circle.fill")
                .font(.system(size: 22, weight: .bold))
                .foregroundStyle(.white, Color(hex: ok ? Lu.mint : Lu.coral))
                .frame(width: 26)
            ForEach(model.clues.filter { $0.admitted == ok }) { c in
                PCMini(g: c.g, width: w, height: w * 1.18)
                    .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color(hex: ok ? Lu.mint : Lu.coral), lineWidth: 2.5))
                    .transition(.scale.combined(with: .opacity))
            }
            Spacer(minLength: 0)
        }
        .frame(height: w * 1.18 + 2)
    }

    // MARK: Verdict strip — the rule ticked against the gladiator who just reached the gate

    @ViewBuilder private var strip: some View {
        if let o = model.outcome {
            HStack(spacing: 10) {
                if o.timedOut {
                    // He walked into the bars on his own: right, but nobody chose — no point.
                    Text("⏰ Too slow — no point").font(luFont(18, .heavy)).foregroundStyle(Color(hex: Lu.inkDark))
                        .lineLimit(1).minimumScaleFactor(0.7)
                } else if model.hidden && !o.reveal {
                    Text("✓").font(luFont(34)).foregroundStyle(Color(hex: Lu.mint))
                } else {
                    VStack(spacing: 2) {
                        if o.reveal {
                            Text("THE RULE").font(luFont(12, .heavy)).tracking(1.5).foregroundStyle(Color(hex: 0x5a3414))
                        }
                        PCRuleRow(rule: model.rule, size: o.reveal ? 42 : 48, marks: o.walker, joinHex: 0x8a5a1a)
                    }
                    if model.rule.join != .xor {   // EITHER…OR is wide: no room for the arrow
                        Image(systemName: "arrow.right").font(.system(size: 20, weight: .heavy))
                            .foregroundStyle(Color(hex: 0x5a3414).opacity(0.7))
                    }
                }
                Text(o.shouldEnter ? "🚪 IN" : "⛔ OUT")
                    .font(luFont(22)).foregroundStyle(Color(hex: Lu.inkDark))
                    .lineLimit(1).minimumScaleFactor(0.7)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.horizontal, 12).padding(.vertical, 8)
                    .background(Capsule().fill(Color(hex: o.right ? Lu.mint : Lu.coral)))
                    .answerMark(o.timedOut ? nil : (o.right ? .right : .wrong), size: 24, inset: 8)
                    .scaleEffect(o.right ? 1 : 1.08)
            }
            .padding(.horizontal, 12)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(RoundedRectangle(cornerRadius: 16)
                .fill(Color(hex: o.right ? Lu.mint : Lu.coral).opacity(0.16))
                .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(hex: o.right ? Lu.mint : Lu.coral),
                                                                   style: answerStroke(o.right ? .right : .wrong, width: 2))))
            .transition(.scale(scale: 0.8).combined(with: .opacity))
            .accessibilityElement(children: .combine)
            .accessibilityLabel((o.timedOut ? "Too slow. " : (o.right ? "Right. " : "Wrong. ")) + (o.shouldEnter ? "He may come in." : "He must stay out."))
        } else {
            Color.clear
        }
    }

    // MARK: OPEN / SHUT

    private var buttons: some View {
        let live = model.decision == nil && model.walker != nil && model.phase == .playing
        return HStack(spacing: 12) {
            PCBigButton(icon: "🚪", title: "OPEN", hex: Lu.mint, enabled: live) { model.decide(open: true) }
                .accessibilityLabel("Open the gate")
            PCBigButton(icon: "✋", title: "SHUT", hex: Lu.coral, enabled: live) { model.decide(open: false) }
                .accessibilityLabel("Keep the gate shut")
        }
    }
}

private struct PCBigButton: View {
    let icon: String, title: String
    let hex: UInt
    let enabled: Bool
    let action: () -> Void
    var body: some View {
        Button(action: action) {
            HStack(spacing: 10) {
                Text(icon).font(.system(size: 34))
                Text(title).font(luFont(26)).foregroundStyle(Color(hex: Lu.inkDark))
            }
            .frame(maxWidth: .infinity, minHeight: 84)
            .background(RoundedRectangle(cornerRadius: 20)
                .fill(LinearGradient(colors: [luShade(hex, 30), Color(hex: hex)], startPoint: .top, endPoint: .bottom))
                .overlay(RoundedRectangle(cornerRadius: 20).stroke(Color.white.opacity(0.35), lineWidth: 2)))
            .background(RoundedRectangle(cornerRadius: 20).fill(luShade(hex, -70)).offset(y: 5))
            .opacity(enabled ? 1 : 0.45)
        }
        .buttonStyle(.plain)
        .disabled(!enabled)
    }
}

/// The arena wall, the gate and the marching gladiator.
private struct PCArena: View {
    @ObservedObject var model: PortaModel
    @Environment(\.ludusColumnBleed) private var bleed

    var body: some View {
        GeometryReader { geo in
            let w = geo.size.width, h = geo.size.height
            // The gate and the gladiator are sized for an arena at most 345 tall, so a taller phone
            // shows the same gate (more wall above it), not a bigger one.
            let hs = min(h, 345)
            let gateW = min(112, w * 0.29), gateH = hs * 0.78
            let footY = h * 0.86
            let gateX = w - gateW / 2 - 8
            let fig = min(150, hs * 0.56)
            let start = -fig * 0.35, stop = gateX - gateW / 2 - fig * 0.36
            ZStack {
                // The sand: from the gladiator's feet down past the buttons to the screen's edge
                // (the strip and buttons draw on top of it), across the full width — the screen's,
                // past the column, when sideways.
                Rectangle().fill(LinearGradient(colors: [Color(hex: 0xe6c98f), Color(hex: 0xc99e62)], startPoint: .top, endPoint: .bottom))
                    .overlay(alignment: .top) { Rectangle().fill(Color(hex: 0x9c7444)).frame(height: 4) }
                    .frame(width: w + 60 + bleed * 2, height: h * 0.28 + 420)
                    .position(x: w / 2, y: h * 0.72 + (h * 0.28 + 420) / 2)
                // The gladiator
                if let g = model.walker {
                    PCFigure(g: g, mood: model.mood, size: fig)
                        .rotationEffect(.degrees(model.mood == .dizzy || model.mood == .sad ? -12 : 0))
                        .scaleEffect(g.build, anchor: .bottom)
                        .modifier(PCStride(x: model.x, from: start, to: stop, footY: footY, height: fig, cadence: g.cadence))
                        .opacity(model.leaving ? 0 : 1)
                        .id(g.id)
                        .animation(.spring(response: 0.3, dampingFraction: 0.5), value: model.mood)
                }
                PCGate(open: model.gateOpen, w: gateW, h: gateH)
                    .position(x: gateX, y: footY - gateH / 2 + 4)
                // Dust kicked up where he bounced off the bars.
                if model.bonks > 0 {
                    FeelDust(color: Color(hex: 0xd8bc86), count: 9, spread: 70, rise: 30, blob: 30, seed: model.bonks)
                        .id(model.bonks)
                        .position(x: gateX - gateW / 2 - 6, y: footY - 6)
                }
                if model.mood == .dizzy || model.mood == .sad {
                    VStack(spacing: 0) {
                        Text("💫").font(.system(size: 34))
                        Text("BONK!").font(luFont(22)).foregroundStyle(Color(hex: Lu.inkDark))
                    }
                    .position(x: stop + fig * 0.1, y: footY - fig * 1.08)
                    .transition(.scale(scale: 0.2).combined(with: .opacity))
                }
                if model.asking {
                    Text("May I come in?")
                        .font(luFont(16, .heavy)).foregroundStyle(Color(hex: Lu.inkDark))
                        .padding(.horizontal, 10).padding(.vertical, 6)
                        .background(Capsule().fill(.white).shadow(color: .black.opacity(0.25), radius: 3, y: 2))
                        .fixedSize()
                        .position(x: max(80, start + (stop - start) * 0.9), y: footY - fig * 1.1)
                        .transition(.scale(scale: 0.3).combined(with: .opacity))
                }
                if model.mood == .happy {
                    Text("🎉").font(.system(size: 40))
                        .position(x: gateX, y: footY - gateH - 6)
                        .transition(.scale(scale: 0.2).combined(with: .opacity))
                }
            }
            .animation(.spring(response: 0.3, dampingFraction: 0.5), value: model.mood)
        }
        .shellFrame { model.arenaFrame = $0 }
    }
}
