import SwiftUI

// MARK: - The Dig (Forum · History · chronology & stratigraphy)
//
// You're the archaeologist building a dig SECTION — the cut face of a trench, where every soil
// layer holds what was dropped while it formed. Layers carry NO labels: the only clues are the finds
// already buried. A find comes up in the sieve; drop it into the gap where it belongs — deeper is
// older, so it goes above everything older and below everything newer. When the section is
// complete the brush sweeps each layer and its dates appear.
//
// Difficulty runs on `d` (GameKit), never a clock:
//   • finds per section: 2 (one decision: above or below?) → 5 without dates, 6 with them;
//   • how far apart in time: the finds' eras (`DigGen.rank`) at least 5 apart at first (a stone
//     axe vs a toy car) → 2 apart by d≈5.5 (a Bronze Age sword vs a Roman lamp); closer than that
//     only once the dates are printed;
//   • tier([1, 6.3]): pictures + names → finds printed with their REAL dates (BC/AD, across the
//     year 1 — there is no year 0), chosen close together so the child must read the numbers.
//     Egypt, Greece and Rome are only ever ordered by these dates (a Ptolemaic coin of Cleopatra
//     sits ABOVE a Greek vase); finds whose age the name doesn't give away appear only here;
//   • from d≈7.9 a layer can be SHARED: finds of the same age from different places (dates
//     overlap → same layer), so every layer becomes a drop target too;
//   • from d≈8.4 traps: a fossil (millions of years older than people — it goes to the very
//     bottom) or a find from a PIT dug down from the top: it lies down beside an old layer, but
//     a pit is cut from above, so the find is newer than every layer the pit cuts through.
// Every miss puts the find where it belongs and shows the dates. `LUDUS_SELFCHECK=1` re-parses
// every printed date and brute-checks thousands of generated sections for a unique right answer.

// MARK: Data

struct DigFind: Hashable, Identifiable {
    let id: Int
    let emoji: String
    let name: String         // "Flint hand axe"
    let the: String          // "the hand axe" — for sentences
    let lo: Int              // first possible year (BC negative; there is no year 0)
    let hi: Int              // last possible year
    let place: String
    var easy = false         // Level I picture: a 7-year-old knows it's very old / very new
    var datesOnly = false    // its age isn't given away by its name: only shown with dates

    var fossil: Bool { hi < -1_000_000 }
    var mid: Double { (Double(lo) + Double(hi)) / 2 }
    var dates: String { DigDates.format(lo, hi) }
}

/// Real objects (no events, no dinosaurs-as-artifacts); each date range is the range for THIS find.
let digFinds: [DigFind] = {
    typealias R = (String, String, String, Int, Int, String, Bool, Bool)
    let rows: [R] = [
        // Stone Age
        ("🪨", "Flint hand axe", "the hand axe", -300_000, -40_000, "Europe", true, false),
        ("🦣", "Mammoth-ivory carving", "the ivory carving", -38_000, -33_000, "Germany", true, false),
        ("🪡", "Bone sewing needle", "the bone needle", -20_000, -12_000, "France", false, false),
        ("🏹", "Flint arrowhead", "the arrowhead", -4_000, -2_500, "Britain", true, false),
        ("🫙", "Early farmers' clay pot", "the farmers' pot", -5_500, -4_500, "Germany", false, false),
        // Bronze Age and early Egypt
        ("🪲", "Scarab of Pharaoh Amenhotep III", "the scarab", -1_390, -1_352, "Egypt", false, false),
        ("📜", "Book of the Dead papyrus", "the papyrus", -1_275, -1_225, "Egypt", false, false),
        ("🗡️", "Bronze Age sword", "the bronze sword", -1_200, -900, "Europe", false, false),
        // Greece, Egypt, Rome, Han China — overlapping worlds, ordered only by dates
        ("🏺", "Greek painted vase", "the Greek vase", -620, -480, "Greece", false, false),
        ("🦉", "Athenian owl coin", "the owl coin", -454, -404, "Greece", false, false),
        ("🐈", "Egyptian cat mummy", "the cat mummy", -664, -332, "Egypt", false, true),
        ("#caesar", "Coin of Julius Caesar", "Caesar's coin", -49, -44, "Rome", false, false),
        ("👑", "Coin of Queen Cleopatra", "Cleopatra's coin", -51, -30, "Egypt", false, true),
        ("#augustus", "Coin of Augustus's heirs", "the Augustus coin", -2, 14, "Rome", false, true),
        ("#knife", "Wang Mang's knife coin", "the knife coin", 7, 9, "China", false, true),
        ("🍞", "Burnt bread from Pompeii", "the Pompeii loaf", 79, 79, "Italy", false, false),
        ("✉️", "Roman birthday invitation", "the invitation", 97, 105, "Britain", false, true),
        ("🪔", "Roman oil lamp", "the oil lamp", 100, 300, "Rome", false, false),
        // Early Middle Ages around the world
        ("🐎", "Tang China clay horse", "the Tang horse", 700, 755, "China", false, true),
        ("#jade", "Maya jade mask", "the jade mask", 680, 800, "Mexico", false, true),
        ("💍", "Viking silver arm ring", "the Viking arm ring", 850, 1_000, "Scandinavia", false, false),
        // Middle Ages
        ("♟️", "Lewis chess piece", "the chess piece", 1_150, 1_200, "Scotland", false, false),
        ("⚔️", "Knight's sword", "the knight's sword", 1_300, 1_400, "England", true, false),
        ("📖", "Page of Gutenberg's Bible", "the Gutenberg page", 1_454, 1_455, "Germany", false, false),
        // Explorers
        ("🧭", "Ship's compass", "the ship's compass", 1_490, 1_600, "Portugal", false, true),
        ("#cob", "Spanish piece of eight", "the piece of eight", 1_650, 1_700, "Spain", false, false),
        ("🫖", "Blue Delft teapot", "the Delft teapot", 1_680, 1_720, "Holland", false, true),
        // Steam and Victorians
        ("🚂", "Tin toy steam train", "the toy train", 1_880, 1_910, "Germany", false, false),
        ("#penny", "Victorian penny", "the Victorian penny", 1_860, 1_894, "Britain", false, false),
        ("💡", "Old light bulb", "the light bulb", 1_880, 1_910, "USA", false, false),
        // The 1900s and now
        ("🧸", "Old teddy bear", "the teddy bear", 1_905, 1_930, "Germany", true, false),
        ("🚗", "Toy car", "the toy car", 1_955, 1_990, "Britain", true, false),
        ("🧱", "Plastic toy brick", "the toy brick", 1_960, 1_990, "Denmark", true, false),
        ("📼", "Video tape", "the video tape", 1_978, 2_005, "Japan", false, false),
        ("💾", "Floppy disk", "the floppy disk", 1_985, 1_998, "USA", false, false),
        ("📱", "Smartphone", "the smartphone", 2_007, 2_025, "USA", true, false),
        ("🎮", "Game controller", "the game controller", 2_005, 2_025, "Japan", true, false),
        // Fossils — the trap: far older than any people
        ("🐚", "Ammonite fossil", "the ammonite", -190_000_000, -66_000_000, "England", false, false),
        ("🦷", "Dinosaur tooth fossil", "the dinosaur tooth", -150_000_000, -66_000_000, "USA", false, false),
        ("🦴", "Dinosaur bone fossil", "the dinosaur bone", -150_000_000, -66_000_000, "Canada", false, false),
    ]
    return rows.enumerated().map { i, r in
        DigFind(id: i, emoji: r.0, name: r.1, the: r.2, lo: r.3, hi: r.4, place: r.5, easy: r.6, datesOnly: r.7)
    }
}()

/// Finds of the same time from different places: their dates overlap, so they share a layer.
let digTies: [[String]] = [
    ["Egyptian cat mummy", "Athenian owl coin"],
    ["Coin of Augustus's heirs", "Wang Mang's knife coin"],
    ["Tang China clay horse", "Maya jade mask"],
    ["Spanish piece of eight", "Blue Delft teapot"],
]

enum DigDates {
    /// "450–404 BC", "2 BC – AD 14", "AD 79", "1955–1990", "190–66 million years ago".
    static func format(_ lo: Int, _ hi: Int) -> String {
        if hi < -1_000_000 { return "\(-lo / 1_000_000)–\(-hi / 1_000_000) million years ago" }
        if lo == hi { return year(lo) }
        if hi < 0 { return "\(group(-lo))–\(group(-hi)) BC" }
        if lo > 0 { return lo >= 1_000 ? "\(lo)–\(hi)" : "AD \(lo)–\(hi)" }
        return "\(group(-lo)) BC – AD \(hi)"
    }
    static func year(_ y: Int) -> String { y < 0 ? "\(group(-y)) BC" : (y >= 1_000 ? "\(y)" : "AD \(y)") }
    private static let enFormatter: NumberFormatter = {
        let f = NumberFormatter()
        f.locale = Locale(identifier: "en_US")
        f.numberStyle = .decimal
        return f
    }()
    static func group(_ n: Int) -> String {
        n >= 10_000 ? enFormatter.string(from: NSNumber(value: n)) ?? "\(n)" : "\(n)"
    }

    /// Reads a printed range back (self-check: what the child sees is the data).
    static func parse(_ s: String) -> (Int, Int)? {
        let t = s.replacingOccurrences(of: ",", with: "")
        if t.hasSuffix(" million years ago") {
            let ns = t.replacingOccurrences(of: " million years ago", with: "").split(separator: "–").compactMap { Int($0) }
            return ns.count == 2 ? (-ns[0] * 1_000_000, -ns[1] * 1_000_000) : nil
        }
        func one(_ p: String) -> Int? {
            let q = p.trimmingCharacters(in: .whitespaces)
            if q.hasSuffix(" BC"), let n = Int(q.dropLast(3)) { return -n }
            if q.hasPrefix("AD "), let n = Int(q.dropFirst(3)) { return n }
            return Int(q)
        }
        if t.contains(" – ") {
            let parts = t.components(separatedBy: " – ")
            guard parts.count == 2, let a = one(parts[0]), let b = one(parts[1]) else { return nil }
            return (a, b)
        }
        if t.hasSuffix(" BC") {
            let ns = t.dropLast(3).split(separator: "–").compactMap { Int($0) }
            return ns.count == 2 ? (-ns[0], -ns[1]) : (ns.count == 1 ? (-ns[0], -ns[0]) : nil)
        }
        let ad = t.hasPrefix("AD ") ? String(t.dropFirst(3)) : t
        let ns = ad.split(separator: "–").compactMap { Int($0) }
        return ns.count == 2 ? (ns[0], ns[1]) : (ns.count == 1 ? (ns[0], ns[0]) : nil)
    }
}

enum DigTrap { case none, fossil, pit }

struct DigSection {
    var finds: [DigFind]          // in arrival order (the first goes in on its own)
    var pit = false               // the LAST find came out of a pit dug from above
}

enum DigGen {
    static func overlap(_ a: DigFind, _ b: DigFind) -> Bool { a.lo <= b.hi && b.lo <= a.hi }

    /// The broad age a find belongs to (what a child "knows" without dates).
    static func rank(_ f: DigFind) -> Int {
        if f.fossil { return 0 }
        let m = f.mid
        let edges: [Double] = [-10_000, -3_000, -800, 450, 1_000, 1_450, 1_750, 1_900, 1_990]
        return 1 + (edges.firstIndex { m < $0 } ?? edges.count)
    }

    static func tiePairs() -> [[DigFind]] {
        digTies.map { names in names.compactMap { n in digFinds.first { $0.name == n } } }
    }

    /// A section of `n` finds. Without dates, eras at least `gap` apart; with dates, close together.
    static func section(n: Int, gap: Int, dates: Bool, tie: Bool, trap: DigTrap, easy: Bool) -> DigSection {
        let dates = dates || tie
        let pool = digFinds.filter { !$0.fossil && (dates || !$0.datesOnly) && (!easy || $0.easy) }
        let base: [DigFind] = tie ? (tiePairs().dicePick() ?? []) : []
        let want = max(2, trap == .fossil ? n - 1 : n)
        var best: [DigFind] = base
        if dates {
            var w = 1
            for attempt in 0..<800 {
                if attempt > 0 && attempt % 200 == 0 { w += 1 }
                guard let anchor = base.first ?? pool.dicePick() else { break }
                var cur = base.isEmpty ? [anchor] : base
                for f in pool.diceShuffled() where cur.count < want && abs(rank(f) - rank(anchor)) <= w
                    && cur.allSatisfy({ $0.id != f.id && !overlap($0, f) }) { cur.append(f) }
                if cur.count > best.count { best = cur }
                if cur.count >= want { break }
            }
        } else {
            var g = max(1, gap)
            for attempt in 0..<800 {
                if attempt > 0 && attempt % 200 == 0 { g = max(1, g - 1) }
                var cur: [DigFind] = []
                for f in pool.diceShuffled() where cur.count < want
                    && cur.allSatisfy({ !overlap($0, f) && abs(rank($0) - rank(f)) >= g }) { cur.append(f) }
                if cur.count > best.count { best = cur }
                if cur.count >= want { break }
            }
        }
        var finds = best.diceShuffled()
        if trap == .fossil, let fos = digFinds.filter(\.fossil).dicePick() {
            finds.insert(fos, at: LudusDice.int(1...finds.count))
        }
        var pit = false
        if trap == .pit, finds.count >= 4, let newest = finds.max(by: { $0.lo < $1.lo }),
           !finds.contains(where: { $0.id != newest.id && overlap($0, newest) }) {
            finds.removeAll { $0.id == newest.id }
            finds.append(newest)
            pit = true
        }
        return DigSection(finds: finds, pit: pit)
    }

    /// The one right place for `f` among `layers` (bottom → top).
    static func slot(for f: DigFind, in layers: [[DigFind]]) -> DigSlot {
        if let i = layers.firstIndex(where: { $0.contains { overlap($0, f) } }) { return .layer(i) }
        return .gap(layers.filter { $0.allSatisfy { $0.hi < f.lo } }.count)
    }

    /// True if dropping `f` at `s` keeps the section in time order.
    static func valid(_ s: DigSlot, for f: DigFind, in layers: [[DigFind]]) -> Bool {
        switch s {
        case .layer(let i):
            return layers[i].allSatisfy { overlap($0, f) }
                && layers.indices.allSatisfy { j in j == i || layers[j].allSatisfy { !overlap($0, f) } }
        case .gap(let k):
            return layers[..<k].allSatisfy { $0.allSatisfy { $0.hi < f.lo } }
                && layers[k...].allSatisfy { $0.allSatisfy { $0.lo > f.hi } }
        }
    }

    #if DEBUG
    static func selfCheck() {
        var problems: [String] = []
        for f in digFinds {
            if f.lo > f.hi { problems.append("\(f.name): lo>hi") }
            if f.lo == 0 || f.hi == 0 { problems.append("\(f.name): year 0 does not exist") }
            if f.hi > 2_026 { problems.append("\(f.name): in the future") }
            if !f.fossil && f.lo < -1_000_000 { problems.append("\(f.name): straddles fossil line") }
            if let p = DigDates.parse(f.dates) {
                let exact = f.fossil ? (p.0 == f.lo && p.1 == f.hi) : (p == (f.lo, f.hi))
                if !exact { problems.append("\(f.name): '\(f.dates)' reads back \(p)") }
            } else { problems.append("\(f.name): can't read '\(f.dates)'") }
            if digFinds.filter({ $0.name == f.name }).count > 1 { problems.append("dup \(f.name)") }
        }
        for pair in tiePairs() {
            if pair.count != 2 { problems.append("tie names missing: \(pair.map(\.name))"); continue }
            if !overlap(pair[0], pair[1]) { problems.append("tie \(pair[0].name) doesn't overlap") }
            if pair[0].place == pair[1].place { problems.append("tie \(pair[0].name) same place") }
        }
        // Brute: thousands of sections at every setting; play each arrival and count right slots.
        var sets = 0, short = 0, arrivals = 0, pits = 0
        for k in 0..<4_000 {
            let dates = k % 3 == 0, tie = k % 7 == 0
            // The game's own settings: without dates at most 5 finds, eras ≥ 2 apart (5 at n = 2).
            let n = dates || tie ? 2 + k % 5 : 2 + k % 4
            let gap = dates || tie ? 1 : max(2, min(5, 7 - n - (k / 5) % 3))
            let trap: DigTrap = k % 11 == 0 ? .fossil : (k % 13 == 0 ? .pit : .none)
            let easy = k % 17 == 0 && n <= 3
            let s = section(n: n, gap: easy ? 4 : gap, dates: dates, tie: tie, trap: trap, easy: easy)
            sets += 1
            let core = s.finds.filter { !$0.fossil }
            if core.count < (trap == .fossil ? max(2, n - 1) : n) { short += 1 }
            if trap == .fossil && !s.finds.contains(where: \.fossil) { problems.append("fossil trap lost") }
            // Same-time finds must be a designated tie; everything else strictly ordered.
            for a in s.finds { for b in s.finds where a.id < b.id && overlap(a, b) {
                if !digTies.contains(where: { Set($0) == Set([a.name, b.name]) }) { problems.append("overlap \(a.name) / \(b.name)") }
            } }
            if !dates && !tie && !easy {
                for a in core { for b in core where a.id < b.id && abs(rank(a) - rank(b)) < 2 { problems.append("eras too close w/o dates \(a.name) / \(b.name)") } }
                if core.contains(where: \.datesOnly) { problems.append("dates-only find without dates") }
            }
            var layers: [[DigFind]] = []
            for (i, f) in s.finds.enumerated() {
                if i > 0 {
                    arrivals += 1
                    let all = (0...layers.count).map { DigSlot.gap($0) } + layers.indices.map { DigSlot.layer($0) }
                    let ok = all.filter { valid($0, for: f, in: layers) }
                    let right = slot(for: f, in: layers)
                    if ok != [right] { problems.append("\(f.name): right slots \(ok) vs \(right)") }
                    if f.fossil && right != .gap(0) { problems.append("fossil not at bottom") }
                    if s.pit && i == s.finds.count - 1 {
                        pits += 1
                        if right != .gap(layers.count) || layers.count < 2 { problems.append("pit find not newest") }
                    }
                }
                switch slot(for: f, in: layers) {
                case .gap(let g): layers.insert([f], at: g)
                case .layer(let l): layers[l].append(f)
                }
            }
            // Final section reads oldest → newest.
            for (a, b) in zip(layers, layers.dropFirst()) where !(a.allSatisfy { x in b.allSatisfy { x.hi < $0.lo } }) {
                problems.append("section out of order")
            }
        }
        print("DIG-SELFCHECK finds=\(digFinds.count) sets=\(sets) arrivals=\(arrivals) pits=\(pits) short=\(short) problems=\(problems.count) \(Array(Set(problems)).prefix(8))")
        fflush(stdout)
    }
    #endif
}

enum DigSlot: Hashable, CustomStringConvertible {
    case gap(Int)      // a new layer between existing ones: 0 = the very bottom
    case layer(Int)    // the same layer as an existing one (same time)
    var description: String { switch self { case .gap(let g): return "gap\(g)"; case .layer(let l): return "layer\(l)" } }
}

// MARK: Model

@MainActor
private final class DigModel: ArcadeModel {
    enum Stage: Equatable { case settling, waiting, placed, missed, reveal }

    struct Layer: Identifiable, Equatable {
        let id: Int
        var finds: [DigFind]
        let soil: Int
    }

    @Published var layers: [Layer] = []      // bottom → top
    @Published var current: DigFind?
    @Published var stage: Stage = .settling
    @Published var roundNo = 0
    @Published var sectionNo = 0
    @Published var datesShown = false
    @Published var tiesOn = false
    @Published var pitBeside: Int?
    @Published var lastPlaced: Int?          // layer id the trowel pats
    @Published var trowelTick = 0
    @Published var missedLayer: Int?
    @Published var revealed = 0
    @Published var line = ""
    @Published var sub = ""
    @Published var good = true
    private var queue: [DigFind] = []
    private var pit = false
    private var layerSerial = 0

    init() {
        super.init(key: GameID.dig.rawValue)
        #if DEBUG
        if ProcessInfo.processInfo.environment["LUDUS_SELFCHECK"] != nil { DigGen.selfCheck() }
        #endif
    }

    override func onBegin() { LibraryVoice.stop(); newSection() }

    private func later(_ s: Double, _ f: @escaping (DigModel) -> Void) { forumAfter(self, s, round: { $0.roundNo }, f) }

    func newSection() {
        roundNo += 1; sectionNo += 1
        datesShown = tier([1, 6.3]) == 1
        // Without dates, eras stay at least 2 apart (so 5 finds at most): closer pairs like a Viking
        // arm ring vs a Lewis chessman need the dates to be fair.
        let n = datesShown ? rampInt(2, 6, to: 6) : min(5, rampInt(2, 6, to: 6))
        let gap = rampInt(5, 2, from: 1, to: 5.5)
        tiesOn = d >= 7.9
        let tie = tiesOn && chance(0.55, from: 7.9, to: 9.2)
        var trap: DigTrap = chance(0.55, from: 8.4, to: 9.6) ? (LudusDice.coin() ? .fossil : .pit) : .none
        #if DEBUG
        // LUDUS_DIG_TRAP=pit|fossil forces that trap into every section (for checking it).
        if let t = ProcessInfo.processInfo.environment["LUDUS_DIG_TRAP"] { trap = t == "pit" ? .pit : .fossil }
        #endif
        let s = DigGen.section(n: n, gap: gap, dates: datesShown, tie: tie, trap: trap, easy: d < 2.5)
        if tie || trap != .none { datesShown = true }
        queue = s.finds; pit = s.pit
        layers = []; current = nil; stage = .settling; revealed = 0
        pitBeside = nil; missedLayer = nil; lastPlaced = nil
        line = "A new trench!"; sub = "Deeper is older."; good = true
        later(0.6) { $0.buryFirst() }
    }

    private func buryFirst() {
        guard !queue.isEmpty else { return }
        let f = queue.removeFirst()
        insert(f, at: .gap(0))
        Sfx.play(.thud)
        line = f.name; sub = "goes in first"
        let round = roundNo
        LibraryVoice.say(d < 4 ? "First, \(f.name)." : f.name) { [weak self] in
            guard let self, self.roundNo == round, self.phase == .playing else { return }
            self.later(0.3) { $0.nextFind() }
        }
    }

    func nextFind() {
        roundNo += 1
        guard !queue.isEmpty else { reveal(); return }
        let f = queue.removeFirst()
        current = f
        missedLayer = nil
        pitBeside = (pit && queue.isEmpty && layers.count >= 2) ? LudusDice.int(0...(layers.count - 2)) : nil
        stage = .waiting
        good = true
        line = f.name
        if let j = pitBeside { sub = "Found in a pit, down by \(layers[j].finds[0].the)!" }
        else if d < 3 { sub = "Older or newer? Deeper is older." }
        else { sub = layers.count == 1 ? "Above it, or below?" : "Where does it go?" }
        #if DEBUG
        // With LUDUS_DIG_TRAP set, log the pit or fossil find as it comes up (the capture scripts wait for it).
        if ProcessInfo.processInfo.environment["LUDUS_DIG_TRAP"] != nil, pitBeside != nil || f.fossil {
            let tag = f.fossil ? "[Dig] fossil: \(f.name)" : "[Dig] pit: \(f.name)"
            print(tag); fflush(stdout); LudusFreeze.see(tag)
        }
        #endif
        let round = roundNo
        LibraryVoice.say(d < 3 ? "\(f.name). Older, or newer?" : f.name) { [weak self] in
            if self?.roundNo == round { self?.namedFor = round }
        }
    }

    var openSlots: [DigSlot] {
        (0...layers.count).map { DigSlot.gap($0) } + (tiesOn ? layers.indices.map { DigSlot.layer($0) } : [])
    }

    var rightSlot: DigSlot? { current.map { DigGen.slot(for: $0, in: layers.map(\.finds)) } }

    private func insert(_ f: DigFind, at s: DigSlot) {
        switch s {
        case .gap(let k):
            let near = Set([k > 0 ? layers[k - 1].soil : -1, k < layers.count ? layers[k].soil : -1])
            let soil = (0..<DigSoil.palette.count).filter { !near.contains($0) }.dicePick() ?? 0
            layerSerial += 1
            layers.insert(Layer(id: layerSerial, finds: [f], soil: soil), at: k)
            lastPlaced = layerSerial
        case .layer(let i):
            layers[i].finds.append(f)
            lastPlaced = layers[i].id
        }
        trowelTick += 1
    }

    func drop(_ s: DigSlot) {
        guard phase == .playing, stage == .waiting, let f = current, let right = rightSlot else { return }
        let before = layers
        let wasPit = pitBeside != nil
        current = nil
        pitBeside = nil
        if s == right {
            insert(f, at: right)
            stage = .placed
            good = true
            hit()
            Sfx.play(.thud)
            line = f.fossil ? "A fossil — deepest of all!" : (wasPit ? "The pit was dug down from the top!" : ["Yes!", "Right!", "Spot on!", "Good digging!"].dicePick()!)
            sub = f.fossil ? "Millions of years before people." : (wasPit ? "So it's newer than every layer it cuts." : (datesShown ? f.dates : ""))
            later(1.2) { $0.nextFind() }
        } else {
            insert(f, at: right)
            stage = .missed
            good = false
            missedLayer = lastPlaced
            (line, sub) = explain(f, right: right, chosen: s, before: before, wasPit: wasPit)
            let last = miss(reason: "Out of hearts!", delay: 3.2)
            LibraryVoice.say(line)
            if !last { later(3.4) { $0.nextFind() } }
        }
    }

    private func explain(_ f: DigFind, right: DigSlot, chosen: DigSlot, before: [Layer], wasPit: Bool) -> (String, String) {
        if f.fossil { return ("A fossil — far older than people!", f.dates) }
        switch right {
        case .layer(let i):
            return ("Same time as \(before[i].finds[0].the)!", "Their dates overlap — one layer.")
        case .gap(let k):
            let pos: Double = { switch chosen { case .gap(let c): return Double(c); case .layer(let l): return Double(l) + 0.5 } }()
            let other: DigFind
            let text: String
            if pos > Double(k) {
                other = before[k].finds[0]
                text = "Older than \(other.the) — deeper!"
            } else {
                other = before[k - 1].finds[0]
                text = "Newer than \(other.the) — higher!"
            }
            if wasPit { return (text, "The pit was dug down from the top — so it's newer than every layer it cuts.") }
            let crosses = (f.hi < 0 && other.lo > 0) || (other.hi < 0 && f.lo > 0)
            if crosses && max(f.hi, other.hi) < 1_000 && min(f.lo, other.lo) > -1_000 {
                return (text, "BC comes before AD — and there's no year 0.")
            }
            if f.hi < 0 && other.hi < 0 && max(f.lo, other.lo) > -5_000 { return (text, "BC years count down: bigger is older.") }
            // Each date range stays whole on its line ("38,000–33,000 BC" never splits at the dash).
            func whole(_ d: String) -> String { d.replacingOccurrences(of: "–", with: "–\u{2060}").replacingOccurrences(of: " ", with: "\u{00A0}") }
            return (text, "\(whole(f.dates))  ·  \(whole(other.dates))")
        }
    }

    private func reveal() {
        stage = .reveal
        current = nil
        missedLayer = nil
        line = "Brush off the dates!"
        sub = "Oldest at the bottom."
        good = true
        for k in 0..<layers.count {
            later(0.35 + 0.42 * Double(k)) { m in m.revealed = k + 1; Sfx.play(.tick) }
        }
        let end = 0.35 + 0.42 * Double(layers.count)
        later(end) { m in
            m.line = "Your section is done!"; m.sub = "Oldest at the bottom, newest on top."
            Sfx.play(.sparkle)
        }
        later(end + 1.8) { $0.newSection() }
    }

    /// The find that has been named aloud (the autoplayer waits for it, like a listening child).
    private var namedFor = -1
    override var botReady: Bool { stage != .waiting || namedFor == roundNo }
    override func botAct(correct: Bool) {
        guard stage == .waiting, let right = rightSlot else { return }
        drop(correct ? right : (openSlots.filter { $0 != right }.botPick() ?? right))
    }
}

// MARK: View

struct TheDigView: View {
    let onClose: () -> Void
    @StateObject private var model = DigModel()

    var body: some View {
        ArcadeShell(model: model, spec: GameID.dig.spec!, accent: Lu.tangerine,
                    onClose: { LibraryVoice.stop(); onClose() },
                    backdrop: { DigBackdrop() }) {
            DigPlay(model: model)
        }
        .onDisappear { LibraryVoice.stop() }
    }
}

enum DigSoil {
    /// Distinct strata: sand, red clay, loam, grey ash, rust gravel, chalky marl, dark humus.
    static let palette: [UInt] = [0xc79a5e, 0x9a5a3a, 0x7a5f45, 0x9a9184, 0xa8693c, 0xc2b48e, 0x5e4534]
}

private struct DigBackdrop: View {
    var body: some View {
        GeometryReader { g in
            ZStack(alignment: .top) {
                VStack(spacing: 0) {
                    LinearGradient(colors: [Color(hex: 0x6fb3e0), Color(hex: 0xd9ecf0)], startPoint: .top, endPoint: .bottom)
                        .frame(height: 330)
                    LinearGradient(colors: [Color(hex: 0x5a4030), Color(hex: 0x2e2018)], startPoint: .top, endPoint: .bottom)
                }
                // Distant hills and a ruined temple on the skyline.
                DigHills().fill(Color(hex: 0x9cbf8a)).frame(height: 80).offset(y: 172)
                DigRuin().fill(Color(hex: 0xe9dcc0).opacity(0.85)).frame(width: 120, height: 64)
                    .position(x: g.size.width * 0.78, y: 206)
                Circle().fill(Color(hex: 0xfff3b0)).frame(width: 46).shadow(color: Color(hex: 0xffd75a), radius: 18)
                    .position(x: g.size.width * 0.86, y: 92)
            }
        }
        .ignoresSafeArea()
    }
}

private struct DigHills: Shape {
    func path(in r: CGRect) -> Path {
        Path { p in
            p.move(to: CGPoint(x: r.minX, y: r.maxY))
            p.addLine(to: CGPoint(x: r.minX, y: r.minY + r.height * 0.55))
            p.addQuadCurve(to: CGPoint(x: r.width * 0.45, y: r.minY + r.height * 0.4), control: CGPoint(x: r.width * 0.2, y: r.minY - 6))
            p.addQuadCurve(to: CGPoint(x: r.maxX, y: r.minY + r.height * 0.3), control: CGPoint(x: r.width * 0.75, y: r.minY + r.height * 0.75))
            p.addLine(to: CGPoint(x: r.maxX, y: r.maxY))
            p.closeSubpath()
        }
    }
}

/// A broken temple front: steps, four columns (one snapped), a fallen pediment corner.
private struct DigRuin: Shape {
    func path(in r: CGRect) -> Path {
        Path { p in
            let w = r.width, h = r.height
            p.addRect(CGRect(x: 0, y: h * 0.86, width: w, height: h * 0.14))
            p.addRect(CGRect(x: w * 0.06, y: h * 0.78, width: w * 0.88, height: h * 0.08))
            for (k, top) in [0.2, 0.2, 0.52, 0.2].enumerated() {
                p.addRect(CGRect(x: w * (0.12 + 0.22 * Double(k)), y: h * top, width: w * 0.09, height: h * (0.78 - top)))
            }
            p.addRect(CGRect(x: w * 0.06, y: h * 0.12, width: w * 0.6, height: h * 0.08))
            p.move(to: CGPoint(x: w * 0.06, y: h * 0.12))
            p.addLine(to: CGPoint(x: w * 0.36, y: 0))
            p.addLine(to: CGPoint(x: w * 0.62, y: h * 0.1))
            p.addLine(to: CGPoint(x: w * 0.62, y: h * 0.12))
            p.closeSubpath()
        }
    }
}

private struct DigLayout {
    var layers: [CGRect] = []
    var gaps: [CGRect] = []        // gaps[0] = the bottom
    var floorY: CGFloat = 0
}

private struct DigPlay: View {
    @ObservedObject var model: DigModel
    @State private var drag: CGSize = .zero
    @State private var dragPoint: CGPoint?
    @State private var trenchOrigin: CGPoint = .zero
    @State private var trenchSize: CGSize = .zero
    @State private var shakes: CGFloat = 0
    @State private var trowelOn = false
    @State private var pat = false

    var body: some View {
        VStack(spacing: 0) {
            HUDSpace(56)
            surface.zIndex(2)
            trench.zIndex(1)
                // Sideways tablet: undug ground runs on past the column, so the section reads as cut
                // into the field instead of floating over the backdrop's sky.
                .background(alignment: .top) {
                    ZStack {
                        LinearGradient(colors: [Color(hex: 0x6a4a34), Color(hex: 0x3e2a1e)], startPoint: .top, endPoint: .bottom)
                        DigGrain(seed: 7).opacity(0.6)
                    }
                    .ludusBleed()
                }
        }
        .coordinateSpace(name: "dig")
        .onChange(of: model.roundNo) { _ in drag = .zero; dragPoint = nil }
        .onChange(of: model.lastMiss) { _ in withAnimation(.linear(duration: 0.45)) { shakes += 1 } }
        .onChange(of: model.trowelTick) { _ in
            trowelOn = true
            pat.toggle()
            let tick = model.trowelTick
            DispatchQueue.main.asyncAfter(deadline: .now() + 1.0) { if model.trowelTick == tick { trowelOn = false } }
        }
    }

    // MARK: Layout of the section

    private var slotsOpen: Bool { model.stage == .waiting }

    private func layout(_ size: CGSize) -> DigLayout {
        var L = DigLayout()
        let n = model.layers.count
        let floor: CGFloat = 40
        let top: CGFloat = 26
        let H = size.height - floor - top
        L.floorY = size.height - floor
        guard n > 0 else { return L }
        let open = slotsOpen
        let maxLayer: CGFloat = 150
        var slot: CGFloat = open ? max(42, min(64, H * 0.42 / CGFloat(n + 1))) : 0
        var lh = min(maxLayer, (H - slot * CGFloat(n + 1)) / CGFloat(n))
        if open && lh >= maxLayer { slot = min(150, (H - lh * CGFloat(n)) / CGFloat(n + 1)) }
        lh = min(maxLayer, (H - slot * CGFloat(n + 1)) / CGFloat(n))
        var y = L.floorY
        L.gaps.append(CGRect(x: 0, y: y - slot, width: size.width, height: slot)); y -= slot
        for _ in 0..<n {
            L.layers.append(CGRect(x: 0, y: y - lh, width: size.width, height: lh)); y -= lh
            L.gaps.append(CGRect(x: 0, y: y - slot, width: size.width, height: slot)); y -= slot
        }
        return L
    }

    /// Which slot a point (in trench space) means: a layer's middle when sharing is on, else the
    /// nearest gap.
    private func slot(at p: CGPoint, _ L: DigLayout) -> DigSlot? {
        guard !L.gaps.isEmpty, p.y > -40, p.y < trenchSize.height + 10 else { return nil }
        if model.tiesOn {
            for (i, r) in L.layers.enumerated() where r.insetBy(dx: 0, dy: r.height * 0.22).contains(CGPoint(x: r.midX, y: p.y)) {
                return .layer(i)
            }
        }
        let k = L.gaps.indices.min { abs(L.gaps[$0].midY - p.y) < abs(L.gaps[$1].midY - p.y) } ?? 0
        return .gap(k)
    }

    private var hover: DigSlot? {
        guard let p = dragPoint else { return nil }
        return slot(at: CGPoint(x: p.x - trenchOrigin.x, y: p.y - trenchOrigin.y), layout(trenchSize))
    }

    // MARK: Surface: the archaeologist, her sieve, and what she says

    private var surface: some View {
        let mood: ForumPerson.Mood = {
            switch model.stage {
            case .placed, .reveal: return .cheer
            case .missed: return .oops
            case .waiting: return dragPoint != nil ? .think : .talk
            case .settling: return .happy
            }
        }()
        return ZStack(alignment: .bottom) {
            // The meadow beside the trench, where the archaeologist stands.
            ZStack(alignment: .top) {
                LinearGradient(colors: [Color(hex: 0x9ccf6a), Color(hex: 0x5f9a3a)], startPoint: .top, endPoint: .bottom)
                DigTufts().fill(Color(hex: 0x4f8a2e)).frame(height: 12).offset(y: -6)
            }
            .frame(height: 64)
            .ludusBleed()
            HStack(alignment: .bottom, spacing: 6) {
                ForumPerson(mood: mood, hat: .sunHat, tunic: 0x6b8f9e, skin: 0xc98d62, size: 108, lookX: 0.6)
                    .offset(y: 6)
                VStack(alignment: .leading, spacing: 4) {
                    caption
                    HStack(spacing: 10) {
                        sieve
                        if let f = model.current, model.datesShown {
                            dateTag(f.dates, big: true)
                        }
                        Spacer(minLength: 0)
                    }
                }
                Spacer(minLength: 0)
            }
            .padding(.horizontal, 12)
            .padding(.bottom, 2)
        }
        .frame(height: 190, alignment: .bottom)
    }

    private var caption: some View {
        ForumBubble(fill: 0xfdf6e3, tailX: 0.08) {
            HStack(spacing: 8) {
                // A miss is said by shape too (✗), not only the red line.
                if !model.good { AnswerMark(verdict: .wrong, size: 24) }
                VStack(alignment: .leading, spacing: 1) {
                    Text(model.line).font(luFont(17, .heavy))
                        .foregroundStyle(Color(hex: model.good ? Lu.inkDark : 0x9a3a1a))
                        .lineLimit(2).minimumScaleFactor(0.7)
                    if !model.sub.isEmpty {
                        Text(model.sub).font(luFont(13, .bold)).foregroundStyle(Color(hex: 0x6a5a48))
                            .lineLimit(2).minimumScaleFactor(0.7)
                    }
                }
                Spacer(minLength: 0)
                LibrarySpeakerButton(size: 34) {
                    LibraryVoice.say(model.current.map { "\($0.name). Deeper is older." } ?? model.line)
                }
            }
        }
        .frame(minHeight: 58)
        .transaction { $0.animation = nil }
    }

    /// The wooden sieve with the find: drag it down into the section (or tap a gap).
    private var sieve: some View {
        let lifted = dragPoint != nil
        return ZStack {
            Circle().fill(Color(hex: 0x9a6a3a)).frame(width: 84, height: 84)
            Circle().stroke(Color(hex: 0x6a4224), lineWidth: 5).frame(width: 84, height: 84)
            DigMesh().stroke(Color(hex: 0x6a4a2a).opacity(0.5), lineWidth: 1).frame(width: 70, height: 70).clipShape(Circle())
            if let f = model.current {
                DigGlyph(emoji: f.emoji, size: 50)
                    .shadow(color: .black.opacity(0.35), radius: lifted ? 8 : 3, y: lifted ? 6 : 2)
                    .scaleEffect(lifted ? 1.2 : 1)
                    .offset(drag)
                    .animation(lifted ? .interactiveSpring() : .spring(response: 0.45, dampingFraction: 0.75), value: drag)
                    .gesture(
                        DragGesture(minimumDistance: 2, coordinateSpace: .named("dig"))
                            .onChanged { v in
                                guard model.stage == .waiting, model.phase == .playing else { return }
                                if dragPoint == nil { Haptics.light(); Sfx.play(.tick) }
                                drag = v.translation; dragPoint = v.location
                            }
                            .onEnded { v in
                                let s = slot(at: CGPoint(x: v.location.x - trenchOrigin.x, y: v.location.y - trenchOrigin.y), layout(trenchSize))
                                dragPoint = nil
                                drag = .zero
                                if let s, v.location.y > trenchOrigin.y - 30 { model.drop(s) }
                            }
                    )
                    .transition(.scale(scale: 0.3).combined(with: .opacity))
                    .id(f.id)
                    .accessibilityLabel("The find: \(f.name). Tap a gap in the trench to put it there.")
            }
        }
        .frame(width: 84, height: 84)
        .zIndex(3)
    }

    private func dateTag(_ s: String, big: Bool = false) -> some View {
        Text(s).font(luFont(big ? 17 : 14, .heavy)).foregroundStyle(Color(hex: 0x2a1a0c))
            .lineLimit(1).minimumScaleFactor(0.5)   // "190–66 million years ago" fits whole
            .padding(.horizontal, big ? 12 : 7).padding(.vertical, big ? 6 : 3)
            .background(Capsule().fill(LinearGradient(colors: [Color(hex: 0xffe08a), Color(hex: 0xe0a93a)], startPoint: .top, endPoint: .bottom)))
            .overlay(Capsule().stroke(Color(hex: 0x7a5418), lineWidth: 1))
            .shadow(color: .black.opacity(0.3), radius: 2, y: 1)
    }

    // MARK: The trench

    private var trench: some View {
        GeometryReader { g in
            let L = layout(g.size)
            let hv = hover
            ZStack(alignment: .topLeading) {
                DigTrenchBack(floorY: L.floorY)
                // The layers, bottom → top.
                ForEach(Array(model.layers.enumerated()), id: \.element.id) { i, layer in
                    if i < L.layers.count {
                        let r = L.layers[i]
                        layerView(i, layer, r, hover: hv == .layer(i))
                            .frame(width: r.width, height: r.height)
                            .position(x: r.midX, y: r.midY)
                            .transition(.asymmetric(insertion: .move(edge: .top).combined(with: .opacity), removal: .opacity))
                    }
                }
                // Open gaps between layers.
                if slotsOpen {
                    ForEach(Array(L.gaps.enumerated()), id: \.offset) { k, r in
                        gapView(k, r, hover: hv == .gap(k), count: L.gaps.count)
                            .frame(width: r.width - 56, height: max(0, r.height - 8))
                            .position(x: r.midX - 6, y: r.midY)
                            .onTapGesture { model.drop(.gap(k)) }
                            .accessibilityElement(children: .ignore)
                            .accessibilityLabel(k == 0 ? "Put it here, at the bottom" : (k == L.gaps.count - 1 ? "Put it here, on top" : "Put it here, gap \(k + 1) from the bottom"))
                            .accessibilityAddTraits(.isButton)
                    }
                }
                if let j = model.pitBeside, j < L.layers.count {
                    DigPit().fill(Color(hex: 0x2c1e14).opacity(0.85))
                        .overlay(DigPit().stroke(Color(hex: 0xe8c890).opacity(0.7), style: StrokeStyle(lineWidth: 2, dash: [6, 4])))
                        .frame(width: 74, height: L.layers[j].midY + 4)
                        .position(x: g.size.width * 0.74, y: (L.layers[j].midY + 4) / 2)
                        .allowsHitTesting(false)
                }
                // "Same time?" tags sit above the pit so it never hides them.
                if model.tiesOn && model.stage == .waiting {
                    ForEach(Array(L.layers.enumerated()), id: \.offset) { i, r in
                        sameTimeTag(hover: hv == .layer(i))
                            .position(x: r.maxX - 74, y: r.midY + 2)
                            .onTapGesture { model.drop(.layer(i)) }
                            .accessibilityLabel("Same time as layer \(i + 1)")
                            .accessibilityAddTraits(.isButton)
                    }
                }
                DigSideMarks(height: L.floorY).allowsHitTesting(false).zIndex(3)
                trowel(L).zIndex(4)
                brush(L).zIndex(4)
            }
            .animation(.spring(response: 0.5, dampingFraction: 0.82), value: model.layers.map(\.id))
            .animation(.spring(response: 0.45, dampingFraction: 0.85), value: slotsOpen)
            .modifier(ForumShake(amount: 5, shakes: shakes))
            .background(GeometryReader { gg in
                Color.clear
                    .onAppear { trenchOrigin = gg.frame(in: .named("dig")).origin; trenchSize = gg.size }
                    .onChange(of: gg.frame(in: .named("dig"))) { trenchOrigin = $0.origin; trenchSize = $0.size }
            })
        }
    }

    private func layerView(_ i: Int, _ layer: DigModel.Layer, _ r: CGRect, hover: Bool) -> some View {
        let showDates = model.datesShown || model.stage == .missed || i < model.revealed
        let missed = model.missedLayer == layer.id
        let tint = DigSoil.palette[layer.soil % DigSoil.palette.count]
        let emojiSize = min(40, max(24, r.height * 0.42))
        let lead = CGFloat(20 + (layer.id * 37) % 46)
        return ZStack(alignment: .leading) {
            DigWavy(seed: layer.id)
                .fill(LinearGradient(colors: [luShade(tint, 10), luShade(tint, -26)], startPoint: .top, endPoint: .bottom))
            DigGrain(seed: layer.id).allowsHitTesting(false)
            HStack(spacing: 14) {
                ForEach(layer.finds) { f in
                    HStack(spacing: 6) {
                        ZStack {
                            Ellipse().fill(Color.black.opacity(0.22)).frame(width: emojiSize * 1.35, height: emojiSize * 0.9)
                            DigGlyph(emoji: f.emoji, size: emojiSize)
                                .rotationEffect(.degrees(Double((f.id * 29) % 40) - 20))
                        }
                        VStack(alignment: .leading, spacing: 2) {
                            Text(f.name).font(luFont(layer.finds.count > 1 ? 13 : 16, .heavy))
                                .foregroundStyle(Color(hex: Lu.ink))
                                // One find: one line, shrunk to fit beside "same time?" (two lines pushed its date chip off).
                                .lineLimit(layer.finds.count > 1 ? 2 : 1).minimumScaleFactor(layer.finds.count > 1 ? 0.7 : 0.45)
                                .shadow(color: .black.opacity(0.6), radius: 1.5)
                            if showDates { dateTag(f.dates) }
                        }
                        .frame(maxWidth: layer.finds.count > 1 ? 104 : 150, alignment: .leading)
                    }
                }
            }
            .padding(.leading, layer.finds.count > 1 ? 10 : lead)
            .padding(.top, 5)
        }
        .overlay(DigWavy(seed: layer.id).stroke(Color(hex: missed ? 0xff7a50 : (hover ? Lu.gold : 0x2a1a10)).opacity(missed || hover ? 1 : 0.55),
                                                lineWidth: missed || hover ? 4 : 1.2))
        .shadow(color: missed ? Color(hex: 0xff7a50).opacity(0.8) : .clear, radius: 10)
        .brightness(hover ? 0.08 : 0)
        // The misplaced layer: ✗ by shape as well as the orange glow.
        .answerMark(missed ? .wrong : nil, size: 26, alignment: .leading, inset: -6)
        .contentShape(Rectangle())
        .onTapGesture { if model.tiesOn { model.drop(.layer(i)) } }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Layer \(i + 1) from the bottom: " + layer.finds.map(\.name).joined(separator: ", ") + (missed ? ". Wrong place" : ""))
        .accessibilityAddTraits(model.tiesOn ? .isButton : [])
        .zIndex(missed ? 2 : 0)
    }

    private func sameTimeTag(hover: Bool) -> some View {
        Text("same time?")
            .font(luFont(13, .heavy)).foregroundStyle(Color(hex: hover ? 0x2a1a0c : Lu.ink).opacity(0.9))
            .padding(.horizontal, 7).padding(.vertical, 3)
            .background(Capsule().fill(hover ? Color(hex: Lu.gold) : Color(hex: 0x2a1a10).opacity(0.75)))
            .overlay(Capsule().stroke(Color(hex: Lu.ink).opacity(0.5), style: StrokeStyle(lineWidth: 1, dash: [3, 3])))
    }

    private func gapView(_ k: Int, _ r: CGRect, hover: Bool, count: Int) -> some View {
        let hint: String? = model.d < 3.5 ? (k == count - 1 ? "newer ↑" : (k == 0 ? "older ↓" : nil)) : nil
        return ZStack {
            RoundedRectangle(cornerRadius: 12)
                .fill(hover ? Color(hex: Lu.gold).opacity(0.45) : Color.white.opacity(0.12))
            RoundedRectangle(cornerRadius: 12)
                .stroke(Color(hex: hover ? Lu.gold : Lu.ink).opacity(hover ? 1 : 0.7), style: StrokeStyle(lineWidth: hover ? 3 : 2, dash: [8, 6]))
            HStack(spacing: 8) {
                Image(systemName: "plus.circle.fill").font(.system(size: min(26, r.height * 0.45), weight: .bold))
                if let hint { Text(hint).font(luFont(15, .heavy)) }
            }
            .foregroundStyle(Color(hex: hover ? 0x2a1a0c : Lu.ink).opacity(0.9))
        }
        .contentShape(Rectangle())
    }

    @ViewBuilder private func trowel(_ L: DigLayout) -> some View {
        if trowelOn, let id = model.lastPlaced, let i = model.layers.firstIndex(where: { $0.id == id }), i < L.layers.count {
            let r = L.layers[i]
            ZStack {
                ForEach(0..<5, id: \.self) { k in
                    Circle().fill(Color(hex: 0xe8d4a8).opacity(pat ? 0 : 0.6))
                        .frame(width: 10, height: 10)
                        .offset(x: CGFloat(k - 2) * 14, y: pat ? -18 : 6)
                        .scaleEffect(pat ? 2.2 : 0.5)
                        .animation(.easeOut(duration: 0.7), value: pat)
                }
                DigTrowel()
                    .frame(width: 72, height: 34)
                    .rotationEffect(.degrees(pat ? -24 : 8), anchor: .trailing)
                    .animation(.easeInOut(duration: 0.15).repeatCount(5, autoreverses: true), value: pat)
                    .offset(x: 30, y: -12)
            }
            .position(x: r.width * 0.62, y: r.minY + 6)
            .allowsHitTesting(false)
            .transition(.opacity)
        }
    }

    @ViewBuilder private func brush(_ L: DigLayout) -> some View {
        if model.stage == .reveal, model.revealed > 0, model.revealed <= L.layers.count {
            let r = L.layers[model.revealed - 1]
            DigBrush()
                .frame(width: 58, height: 30)
                .rotationEffect(.degrees(-18))
                .position(x: r.width - (model.revealed.isMultiple(of: 2) ? 64 : 52), y: r.midY + 10)
                .animation(.easeInOut(duration: 0.38), value: model.revealed)
                .allowsHitTesting(false)
        }
    }
}

// MARK: Drawing kit

/// The trench itself: loose topsoil above the section, bedrock below, cut walls at the sides.
private struct DigTrenchBack: View {
    let floorY: CGFloat
    var body: some View {
        GeometryReader { g in
            ZStack(alignment: .topLeading) {
                LinearGradient(colors: [Color(hex: 0x4a3426), Color(hex: 0x3a291e)], startPoint: .top, endPoint: .bottom)
                DigGrain(seed: 99).opacity(0.7)
                // Bedrock under the floor.
                ZStack {
                    Rectangle().fill(LinearGradient(colors: [Color(hex: 0x6d6a66), Color(hex: 0x4a4845)], startPoint: .top, endPoint: .bottom))
                    DigCracks().stroke(Color.black.opacity(0.35), lineWidth: 1.2)
                }
                .frame(height: max(0, g.size.height - floorY))
                .offset(y: floorY)
                // Grass lip with roots poking into the trench.
                Rectangle().fill(LinearGradient(colors: [Color(hex: 0x86c255), Color(hex: 0x4f8a32)], startPoint: .top, endPoint: .bottom))
                    .frame(height: 14)
                DigRoots().stroke(Color(hex: 0xd8c08a).opacity(0.55), lineWidth: 1.4).frame(height: 40).offset(y: 12)
                // The surveyor's string line with its pegs.
                Rectangle().fill(Color(hex: 0xfdf6e3).opacity(0.8)).frame(height: 1.5).offset(y: 20)
                ForEach([0.03, 0.97], id: \.self) { x in
                    RoundedRectangle(cornerRadius: 2).fill(Color(hex: 0xb07a40)).frame(width: 6, height: 18)
                        .position(x: g.size.width * x, y: 18)
                }
                // Cut walls: shade at the edges so the face reads as dug INTO the ground.
                HStack {
                    LinearGradient(colors: [.black.opacity(0.45), .clear], startPoint: .leading, endPoint: .trailing).frame(width: 18)
                    Spacer()
                    LinearGradient(colors: [.clear, .black.opacity(0.45)], startPoint: .leading, endPoint: .trailing).frame(width: 18)
                }
            }
        }
    }
}

/// The ranging pole (red and white, every band the same height) and the old/new arrows.
private struct DigSideMarks: View {
    let height: CGFloat
    var body: some View {
        GeometryReader { g in
            let top: CGFloat = 26
            let h = max(0, height - top)
            let bands = max(1, Int(h / 40))
            VStack(spacing: 0) {
                ForEach(0..<bands, id: \.self) { k in
                    Rectangle().fill(Color(hex: k.isMultiple(of: 2) ? 0xd9412f : 0xf4efe4)).frame(height: h / CGFloat(bands))
                }
            }
            .frame(width: 10, height: h)
            .overlay(Rectangle().stroke(Color.black.opacity(0.4), lineWidth: 1))
            .shadow(color: .black.opacity(0.4), radius: 2, x: -1)
            .position(x: g.size.width - 16, y: top + h / 2)
            Image(systemName: "arrow.up").font(.system(size: 11, weight: .black)).foregroundStyle(Color(hex: Lu.ink).opacity(0.8))
                .position(x: g.size.width - 16, y: top - 6)
        }
    }
}

/// Grass blades along the meadow's edge.
private struct DigTufts: Shape {
    func path(in r: CGRect) -> Path {
        Path { p in
            var x = r.minX
            var k = 0
            while x < r.maxX {
                let h = r.height * CGFloat(0.5 + Double((k * 7) % 5) / 8)
                p.move(to: CGPoint(x: x, y: r.maxY))
                p.addLine(to: CGPoint(x: x + 3, y: r.maxY - h))
                p.addLine(to: CGPoint(x: x + 6, y: r.maxY))
                x += 9; k += 1
            }
        }
    }
}

/// A soil band with a gently wavy top edge.
private struct DigWavy: Shape {
    let seed: Int
    func path(in r: CGRect) -> Path {
        Path { p in
            let amp: CGFloat = 4
            p.move(to: CGPoint(x: r.minX, y: r.minY + amp))
            let steps = 8
            for k in 1...steps {
                let x = r.minX + r.width * CGFloat(k) / CGFloat(steps)
                let y = r.minY + amp + amp * CGFloat(sin(Double(k + seed * 3) * 1.3))
                let cx = x - r.width / CGFloat(steps) / 2
                p.addQuadCurve(to: CGPoint(x: x, y: y), control: CGPoint(x: cx, y: r.minY + amp - amp * CGFloat(cos(Double(k + seed) * 1.7))))
            }
            p.addLine(to: CGPoint(x: r.maxX, y: r.maxY + 1))
            p.addLine(to: CGPoint(x: r.minX, y: r.maxY + 1))
            p.closeSubpath()
        }
    }
}

/// Stones, specks and faint bedding lines — a different mix for every layer.
private struct DigGrain: View {
    let seed: Int
    var body: some View {
        Canvas { ctx, size in
            var rng = DigRNG(seed: UInt64(seed &* 2654435761 &+ 17))
            let stones = 6 + Int(rng.next() % 10)
            for _ in 0..<stones {
                let w = CGFloat(4 + rng.next() % 9), h = w * CGFloat(0.55 + Double(rng.next() % 30) / 100)
                let x = CGFloat(rng.next() % 1000) / 1000 * size.width
                let y = CGFloat(rng.next() % 1000) / 1000 * size.height * 0.85 + size.height * 0.1
                let rect = CGRect(x: x, y: y, width: w, height: h)
                ctx.fill(Path(ellipseIn: rect), with: .color(Color(white: Double(rng.next() % 40) / 100 + 0.35).opacity(0.55)))
                ctx.stroke(Path(ellipseIn: rect), with: .color(.black.opacity(0.25)), lineWidth: 0.7)
            }
            for _ in 0..<60 {
                let x = CGFloat(rng.next() % 1000) / 1000 * size.width
                let y = CGFloat(rng.next() % 1000) / 1000 * size.height
                ctx.fill(Path(ellipseIn: CGRect(x: x, y: y, width: 1.8, height: 1.8)),
                         with: .color(rng.next() % 2 == 0 ? .black.opacity(0.25) : .white.opacity(0.18)))
            }
            for k in 1...2 {
                let y = size.height * CGFloat(k) / 3 + CGFloat(rng.next() % 8)
                var p = Path()
                p.move(to: CGPoint(x: 0, y: y))
                p.addCurve(to: CGPoint(x: size.width, y: y + 3), control1: CGPoint(x: size.width * 0.3, y: y - 4),
                           control2: CGPoint(x: size.width * 0.7, y: y + 6))
                ctx.stroke(p, with: .color(.white.opacity(0.07)), lineWidth: 2)
            }
        }
    }
}

private struct DigRNG {
    var state: UInt64
    init(seed: UInt64) { state = seed == 0 ? 0x9E3779B97F4A7C15 : seed }
    mutating func next() -> UInt64 {
        state ^= state << 13; state ^= state >> 7; state ^= state << 17
        return state
    }
}

private struct DigCracks: Shape {
    func path(in r: CGRect) -> Path {
        Path { p in
            for k in 0..<7 {
                let x = r.width * CGFloat(k) / 7 + 20
                p.move(to: CGPoint(x: x, y: r.minY))
                p.addLine(to: CGPoint(x: x + 8, y: r.midY))
                p.addLine(to: CGPoint(x: x - 4, y: r.maxY))
            }
        }
    }
}

private struct DigRoots: Shape {
    func path(in r: CGRect) -> Path {
        Path { p in
            for k in 0..<9 {
                let x = r.width * (CGFloat(k) + 0.4) / 9
                p.move(to: CGPoint(x: x, y: 0))
                p.addQuadCurve(to: CGPoint(x: x + CGFloat(k % 3 - 1) * 8, y: r.height * CGFloat(0.4 + Double(k % 4) * 0.15)),
                               control: CGPoint(x: x + 6, y: r.height * 0.3))
            }
        }
    }
}

private struct DigMesh: Shape {
    func path(in r: CGRect) -> Path {
        Path { p in
            stride(from: r.minX, through: r.maxX, by: 7).forEach { x in p.move(to: CGPoint(x: x, y: r.minY)); p.addLine(to: CGPoint(x: x, y: r.maxY)) }
            stride(from: r.minY, through: r.maxY, by: 7).forEach { y in p.move(to: CGPoint(x: r.minX, y: y)); p.addLine(to: CGPoint(x: r.maxX, y: y)) }
        }
    }
}

/// A pit dug down from the surface: wide at the top, rounded at the bottom.
private struct DigPit: Shape {
    func path(in r: CGRect) -> Path {
        Path { p in
            p.move(to: CGPoint(x: r.minX, y: r.minY))
            p.addLine(to: CGPoint(x: r.maxX, y: r.minY))
            p.addLine(to: CGPoint(x: r.maxX - r.width * 0.18, y: r.maxY - 14))
            p.addQuadCurve(to: CGPoint(x: r.minX + r.width * 0.18, y: r.maxY - 14), control: CGPoint(x: r.midX, y: r.maxY + 8))
            p.closeSubpath()
        }
    }
}

/// An archaeologist's pointing trowel: a steel diamond blade on a wooden handle.
private struct DigTrowel: View {
    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            ZStack {
                Path { p in
                    p.move(to: CGPoint(x: 0, y: h * 0.5))
                    p.addLine(to: CGPoint(x: w * 0.5, y: h * 0.12))
                    p.addLine(to: CGPoint(x: w * 0.6, y: h * 0.5))
                    p.addLine(to: CGPoint(x: w * 0.5, y: h * 0.88))
                    p.closeSubpath()
                }
                .fill(LinearGradient(colors: [Color(hex: 0xe6ecef), Color(hex: 0x8b969c)], startPoint: .top, endPoint: .bottom))
                .overlay(Path { p in p.move(to: CGPoint(x: 0, y: h * 0.5)); p.addLine(to: CGPoint(x: w * 0.6, y: h * 0.5)) }
                    .stroke(Color.black.opacity(0.25), lineWidth: 1))
                Rectangle().fill(Color(hex: 0x6a6a6a)).frame(width: w * 0.1, height: h * 0.12).position(x: w * 0.65, y: h * 0.5)
                Capsule().fill(LinearGradient(colors: [Color(hex: 0xb07a40), Color(hex: 0x6a4222)], startPoint: .top, endPoint: .bottom))
                    .frame(width: w * 0.32, height: h * 0.3).position(x: w * 0.84, y: h * 0.5)
            }
            .shadow(color: .black.opacity(0.4), radius: 3, y: 2)
        }
    }
}

/// A soft brush for the reveal.
private struct DigBrush: View {
    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            ZStack {
                Capsule().fill(LinearGradient(colors: [Color(hex: 0xc98a4a), Color(hex: 0x7a4a22)], startPoint: .top, endPoint: .bottom))
                    .frame(width: w * 0.55, height: h * 0.28).position(x: w * 0.72, y: h * 0.5)
                RoundedRectangle(cornerRadius: 2).fill(Color(hex: 0xb8b8b8)).frame(width: w * 0.08, height: h * 0.5).position(x: w * 0.42, y: h * 0.5)
                ForEach(0..<7, id: \.self) { k in
                    Capsule().fill(Color(hex: 0xf2e2b8)).frame(width: w * 0.36, height: 2.6)
                        .position(x: w * 0.2, y: h * (0.2 + 0.1 * CGFloat(k)))
                }
            }
            .shadow(color: .black.opacity(0.4), radius: 3, y: 2)
        }
    }
}

// MARK: Drawn finds (objects no emoji shows well); `emoji` "#name" picks one.

private struct DigGlyph: View {
    let emoji: String
    let size: CGFloat
    var body: some View {
        switch emoji {
        case "#caesar": DigCoin(size: size, metal: [0xf0f0ee, 0x9a9da2], face: .laurel)
        case "#penny": DigCoin(size: size, metal: [0xd99a6c, 0x8a4a28], face: .bun)
        case "#augustus": DigCoin(size: size, metal: [0xe8e8e4, 0x8e9196], face: .twoFigures)
        case "#cob": DigCob(size: size)
        case "#knife": DigKnifeCoin(size: size)
        case "#jade": DigJadeMask(size: size)
        default: Text(emoji).font(.system(size: size))
        }
    }
}

/// A struck coin: metal disc, beaded rim, and its design.
private struct DigCoin: View {
    enum Face { case laurel, bun, twoFigures }
    let size: CGFloat
    let metal: [UInt]
    let face: Face
    var body: some View {
        let d = size * 1.05
        let ink = luShade(metal[1], -30)
        ZStack {
            Circle().fill(RadialGradient(colors: [Color(hex: metal[0]), Color(hex: metal[1])], center: .init(x: 0.35, y: 0.3),
                                         startRadius: 1, endRadius: d * 0.7))
            Circle().stroke(ink.opacity(0.6), style: StrokeStyle(lineWidth: max(1, d * 0.035), dash: [1, d * 0.05]))
                .padding(d * 0.06)
            switch face {
            case .laurel:
                // Caesar: profile facing right, a laurel wreath round his head.
                DigProfile().fill(ink.opacity(0.55)).frame(width: d * 0.46, height: d * 0.6).offset(x: d * 0.01, y: d * 0.02)
                ForEach(0..<6, id: \.self) { k in
                    Ellipse().fill(Color(hex: 0x4f7a3a).opacity(0.9)).frame(width: d * 0.1, height: d * 0.045)
                        .rotationEffect(.degrees(-50 + Double(k) * 18))
                        .offset(x: -d * 0.15 + CGFloat(k) * d * 0.055, y: -d * 0.15 - (2.5 - abs(CGFloat(k) - 2.5)) * d * 0.018)
                }
            case .bun:
                // Victoria: profile facing left, hair drawn back into a bun.
                DigProfile().fill(ink.opacity(0.6)).frame(width: d * 0.46, height: d * 0.6).scaleEffect(x: -1).offset(x: -d * 0.01, y: d * 0.02)
                Circle().fill(ink.opacity(0.8)).frame(width: d * 0.15).offset(x: d * 0.13, y: -d * 0.05)
                Capsule().fill(ink.opacity(0.45)).frame(width: d * 0.22, height: d * 0.04).rotationEffect(.degrees(-20)).offset(x: d * 0.02, y: -d * 0.12)
            case .twoFigures:
                // Augustus's grandsons Gaius and Lucius, each with a round shield and a spear.
                ForEach([-1.0, 1.0], id: \.self) { side in
                    ZStack {
                        Capsule().fill(ink.opacity(0.65)).frame(width: d * 0.09, height: d * 0.34)
                        Circle().fill(ink.opacity(0.65)).frame(width: d * 0.09).offset(y: -d * 0.21)
                        Circle().stroke(ink.opacity(0.75), lineWidth: max(1, d * 0.025)).frame(width: d * 0.15).offset(x: CGFloat(side) * -d * 0.06, y: d * 0.02)
                        Rectangle().fill(ink.opacity(0.65)).frame(width: max(1, d * 0.02), height: d * 0.5).offset(x: CGFloat(side) * d * 0.07, y: -d * 0.04)
                    }
                    .offset(x: CGFloat(side) * d * 0.13)
                }
            }
        }
        .frame(width: d, height: d)
        .shadow(color: .black.opacity(0.35), radius: 2, y: 1)
    }
}

/// A head-and-shoulders profile facing right: crown, brow, nose, lips, chin, neck.
private struct DigProfile: Shape {
    func path(in r: CGRect) -> Path {
        func P(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: r.minX + r.width * x, y: r.minY + r.height * y) }
        return Path { p in
            p.move(to: P(0.18, 1.0))
            p.addLine(to: P(0.28, 0.74))
            p.addQuadCurve(to: P(0.08, 0.36), control: P(0.0, 0.62))
            p.addQuadCurve(to: P(0.55, 0.02), control: P(0.12, 0.02))
            p.addQuadCurve(to: P(0.82, 0.3), control: P(0.8, 0.06))
            p.addLine(to: P(0.98, 0.46))   // nose
            p.addLine(to: P(0.84, 0.5))
            p.addLine(to: P(0.88, 0.56))   // lips
            p.addLine(to: P(0.83, 0.6))
            p.addQuadCurve(to: P(0.7, 0.72), control: P(0.86, 0.7))   // chin
            p.addLine(to: P(0.66, 0.8))
            p.addQuadCurve(to: P(0.86, 1.0), control: P(0.7, 0.94))
            p.closeSubpath()
        }
    }
}

/// A Spanish "cob": a lumpy, hand-cut silver piece of eight with a cross stamped on it.
private struct DigCob: View {
    let size: CGFloat
    var body: some View {
        let d = size * 1.05
        ZStack {
            DigLump().fill(RadialGradient(colors: [Color(hex: 0xf2f2ee), Color(hex: 0x8a8d92)], center: .init(x: 0.35, y: 0.3),
                                          startRadius: 1, endRadius: d * 0.7))
            DigLump().stroke(Color(hex: 0x5a5d62).opacity(0.6), lineWidth: 1)
            // Jerusalem-style cross with little balls in the quarters.
            Rectangle().fill(Color(hex: 0x4a4d52).opacity(0.7)).frame(width: d * 0.07, height: d * 0.5)
            Rectangle().fill(Color(hex: 0x4a4d52).opacity(0.7)).frame(width: d * 0.5, height: d * 0.07)
            ForEach(0..<4, id: \.self) { k in
                Circle().fill(Color(hex: 0x4a4d52).opacity(0.6)).frame(width: d * 0.08)
                    .offset(x: (k % 2 == 0 ? -1 : 1) * d * 0.14, y: (k < 2 ? -1 : 1) * d * 0.14)
            }
        }
        .frame(width: d, height: d * 0.92)
        .shadow(color: .black.opacity(0.35), radius: 2, y: 1)
    }
}

private struct DigLump: Shape {
    func path(in r: CGRect) -> Path {
        let pts: [(CGFloat, CGFloat)] = [(0.5, 0.02), (0.8, 0.1), (0.98, 0.38), (0.9, 0.72), (0.66, 0.97),
                                         (0.3, 0.92), (0.06, 0.74), (0.02, 0.4), (0.2, 0.12)]
        return Path { p in
            p.move(to: CGPoint(x: r.minX + r.width * pts[0].0, y: r.minY + r.height * pts[0].1))
            for (i, q) in pts.enumerated() {
                let n = pts[(i + 1) % pts.count]
                p.addQuadCurve(to: CGPoint(x: r.minX + r.width * n.0, y: r.minY + r.height * n.1),
                               control: CGPoint(x: r.minX + r.width * (q.0 + n.0) / 2 * 1.02, y: r.minY + r.height * (q.1 + n.1) / 2 * 0.98))
            }
            p.closeSubpath()
        }
    }
}

/// Wang Mang's bronze knife coin: a round coin head with a square hole, on a long blade.
private struct DigKnifeCoin: View {
    let size: CGFloat
    var body: some View {
        let d = size * 1.1
        let bronze = LinearGradient(colors: [Color(hex: 0xb08a4a), Color(hex: 0x5e7a52)], startPoint: .topLeading, endPoint: .bottomTrailing)
        ZStack {
            RoundedRectangle(cornerRadius: d * 0.04).fill(bronze)
                .frame(width: d * 0.2, height: d * 0.62).offset(y: d * 0.18)
            Circle().fill(bronze).frame(width: d * 0.38).offset(y: -d * 0.25)
            Circle().stroke(Color(hex: 0x3e4a32).opacity(0.6), lineWidth: 1.2).frame(width: d * 0.3).offset(y: -d * 0.25)
            Rectangle().fill(Color.black.opacity(0.55)).frame(width: d * 0.1, height: d * 0.1).offset(y: -d * 0.25)
            ForEach(0..<3, id: \.self) { k in
                Rectangle().fill(Color(hex: 0x3e4a32).opacity(0.55)).frame(width: d * 0.08, height: 1.4)
                    .offset(y: d * (0.04 + 0.1 * CGFloat(k)))
            }
        }
        .rotationEffect(.degrees(-24))
        .frame(width: d * 0.8, height: d)
        .shadow(color: .black.opacity(0.35), radius: 2, y: 1)
    }
}

/// A Maya jade mosaic mask: green face, white shell eyes with dark pupils, red-lipped mouth.
private struct DigJadeMask: View {
    let size: CGFloat
    var body: some View {
        let d = size * 1.05
        ZStack {
            RoundedRectangle(cornerRadius: d * 0.3)
                .fill(LinearGradient(colors: [Color(hex: 0x7fd3a0), Color(hex: 0x1f7a52)], startPoint: .top, endPoint: .bottom))
                .frame(width: d * 0.72, height: d * 0.9)
            DigMesh().stroke(Color(hex: 0x0f4a30).opacity(0.35), lineWidth: 0.8).frame(width: d * 0.72, height: d * 0.9)
                .clipShape(RoundedRectangle(cornerRadius: d * 0.3))
            ForEach([-1.0, 1.0], id: \.self) { side in
                Ellipse().fill(Color(hex: 0xf4f0e2)).frame(width: d * 0.2, height: d * 0.11)
                    .overlay(Circle().fill(Color(hex: 0x1a1a1a)).frame(width: d * 0.07))
                    .offset(x: CGFloat(side) * d * 0.15, y: -d * 0.12)
            }
            Capsule().fill(Color(hex: 0x1f7a52)).frame(width: d * 0.08, height: d * 0.2).offset(y: d * 0.04)
            Capsule().fill(Color(hex: 0xa8483a)).frame(width: d * 0.26, height: d * 0.07).offset(y: d * 0.25)
        }
        .frame(width: d, height: d)
        .shadow(color: .black.opacity(0.35), radius: 2, y: 1)
    }
}
