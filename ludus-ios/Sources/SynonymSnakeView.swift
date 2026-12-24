import SwiftUI

// MARK: - Synonym Snake  (Word Wizards · steer, vocabulary)
//
// Vipera the garden snake slithers round the hedges of a Roman garden. Steer her by tapping beside
// her head (she turns toward your finger) or by swiping. The sign says what to eat — fruit, words
// that MEAN the same, words that mean the OPPOSITE, words built on a Latin root — and the rest
// make her sick. No crash deaths (she wraps through the hedges and may cross herself), so hearts
// are only about words. Bites are DELIBERATE: when her nose reaches a food she stops, says it, and
// asks "Eat it?" — Yum! or Leave it. A wrong bite (or leaving a right word) says why, aloud, and
// names a right word that's on the board; a dodged trap counts as a right answer, and the left
// food hops to another square. Each new sign is read aloud while Vipera holds still ("Listen!").
//
// Continuous difficulty (GameKit `d`); kinds fade in via `tier`, older kinds stay as review:
//   pictures: "eat the FRUIT" (d 1) → easy synonyms with a picture hint (2.4) → easy OPPOSITES
//   (3.6) → harder synonyms & opposites (4.8) → tier-2 vocabulary (6) → Latin & Greek roots:
//   AUD = hear → audience, audible; dodge aunt, autumn (7.2) → shades of meaning, eaten in
//   order: warm < hot < scorching (8.4)
//   step time 0.8 s → 0.32 s by d 9 · good food 2 → 3 · bad food (always real traps) 1 → 4 by d 7
//   no word repeats within a set (≥ 5 right words and ≥ 4 traps per list)

private struct SSSet {
    let target: String
    let hint: String         // picture next to the target word (for a root: the meaning)
    let good: [String]
    let opposite: [String]   // opposites (for a root: look-alikes that are NOT from it)
}

/// The pictures' names, so every picture lesson can be said aloud.
private let ssNames: [String: String] = [
    "🍎": "apple", "🍌": "banana", "🍇": "grapes", "🍓": "strawberry", "🍊": "orange", "🍐": "pear", "🍒": "cherries",
    "🍉": "watermelon", "🍍": "pineapple", "🚗": "car", "⚽️": "ball", "🧦": "sock", "🪑": "chair", "🐶": "dog",
    "🎈": "balloon", "✏️": "pencil", "🧸": "teddy bear", "🐱": "cat", "🐮": "cow", "🐷": "pig", "🐸": "frog",
    "🐵": "monkey", "🐰": "rabbit", "🦁": "lion", "🐘": "elephant", "🏠": "house", "🚌": "bus", "🚲": "bike",
    "✈️": "plane", "🚂": "train", "🚀": "rocket", "🚜": "tractor", "⛵️": "boat", "🌳": "tree", "🎂": "cake",
    "🍰": "cake", "🍩": "donut", "🍪": "cookie", "🍭": "lollipop", "🍬": "candy", "🧁": "cupcake", "🍫": "chocolate",
    "🍦": "ice cream", "🥦": "broccoli", "🥕": "carrot", "🐟": "fish",
]

private let ssPictureSets: [SSSet] = [
    SSSet(target: "FRUIT", hint: "🍎", good: ["🍎", "🍌", "🍇", "🍓", "🍊", "🍐", "🍒", "🍉", "🍍"],
          opposite: ["🚗", "⚽️", "🧦", "🪑", "🐶", "🎈", "✏️", "🧸"]),
    SSSet(target: "ANIMALS", hint: "🐾", good: ["🐶", "🐱", "🐮", "🐷", "🐸", "🐵", "🐰", "🦁", "🐘"],
          opposite: ["🍎", "🚗", "⚽️", "🧦", "🎈", "🍌", "✏️", "🏠"]),
    SSSet(target: "THINGS THAT GO", hint: "🚗", good: ["🚗", "🚌", "🚲", "✈️", "🚂", "🚀", "🚜", "⛵️"],
          opposite: ["🍎", "🪑", "🧦", "🌳", "🎂", "🏠", "🧸"]),
    SSSet(target: "TREATS", hint: "🍭", good: ["🍰", "🍩", "🍪", "🍭", "🍬", "🧁", "🍫", "🍦"],
          opposite: ["🥦", "🥕", "🧦", "🚗", "🐟", "⚽️", "✏️"]),
]
// Every list has ≥ 5 right words and ≥ 4 traps, so a set never has to repeat a word (a set
// ends after 3 bites; the board holds ≤ 3 right words at once).
private let ssEasy: [SSSet] = [
    SSSet(target: "BIG", hint: "🐘", good: ["large", "huge", "giant", "gigantic", "enormous"], opposite: ["small", "tiny", "little", "mini"]),
    SSSet(target: "SMALL", hint: "🐭", good: ["little", "tiny", "mini", "wee", "teeny"], opposite: ["big", "huge", "large", "giant"]),
    SSSet(target: "HAPPY", hint: "😀", good: ["glad", "joyful", "cheerful", "merry", "jolly"], opposite: ["sad", "upset", "grumpy", "gloomy"]),
    SSSet(target: "SAD", hint: "😢", good: ["unhappy", "upset", "gloomy", "glum", "miserable"], opposite: ["happy", "glad", "cheerful", "joyful"]),
    SSSet(target: "FAST", hint: "🐇", good: ["quick", "speedy", "rapid", "swift", "zippy"], opposite: ["slow", "poky", "crawling", "slow-moving"]),
    SSSet(target: "COLD", hint: "🧊", good: ["chilly", "icy", "freezing", "frosty", "frozen"], opposite: ["hot", "warm", "boiling", "scorching"]),
    SSSet(target: "SHOUT", hint: "📣", good: ["yell", "scream", "roar", "howl", "call out"], opposite: ["whisper", "mumble", "hush", "speak softly"]),
    SSSet(target: "WET", hint: "💧", good: ["damp", "soggy", "soaked", "drenched", "moist"], opposite: ["dry", "dried", "dusty", "dried-out"]),
    SSSet(target: "SCARED", hint: "😱", good: ["afraid", "frightened", "fearful", "terrified", "alarmed"], opposite: ["brave", "bold", "calm", "fearless"]),
    SSSet(target: "TIRED", hint: "😴", good: ["sleepy", "weary", "worn out", "drowsy", "exhausted"], opposite: ["awake", "lively", "rested", "energetic"]),
]
private let ssMedium: [SSSet] = [
    SSSet(target: "ANGRY", hint: "😠", good: ["mad", "cross", "furious", "annoyed", "fuming"], opposite: ["calm", "pleased", "cheerful", "content"]),
    SSSet(target: "SMART", hint: "🧠", good: ["clever", "bright", "wise", "brainy", "sharp"], opposite: ["foolish", "silly", "dim", "unwise"]),
    SSSet(target: "BRAVE", hint: "🦁", good: ["bold", "fearless", "daring", "heroic", "courageous"], opposite: ["scared", "timid", "cowardly", "afraid"]),
    SSSet(target: "QUIET", hint: "🤫", good: ["silent", "hushed", "muted", "soundless", "still"], opposite: ["loud", "noisy", "booming", "deafening"]),
    SSSet(target: "STRONG", hint: "💪", good: ["powerful", "mighty", "tough", "sturdy", "muscular"], opposite: ["weak", "feeble", "frail", "puny"]),
    SSSet(target: "EASY", hint: "✅", good: ["simple", "effortless", "painless", "basic", "elementary"], opposite: ["hard", "difficult", "tricky", "challenging"]),
    SSSet(target: "RICH", hint: "💰", good: ["wealthy", "well-off", "affluent", "prosperous", "well-to-do"], opposite: ["poor", "needy", "penniless", "destitute"]),
    SSSet(target: "FUNNY", hint: "🤣", good: ["comical", "hilarious", "amusing", "witty", "humorous"], opposite: ["serious", "solemn", "grave", "humorless"]),
]
private let ssHard: [SSSet] = [
    SSSet(target: "ENORMOUS", hint: "🐋", good: ["immense", "massive", "colossal", "vast", "gigantic"], opposite: ["tiny", "microscopic", "puny", "miniature"]),
    SSSet(target: "FURIOUS", hint: "🌋", good: ["enraged", "livid", "irate", "fuming", "seething"], opposite: ["calm", "content", "serene", "pleased"]),
    SSSet(target: "TIMID", hint: "🐢", good: ["shy", "bashful", "meek", "mousy", "sheepish"], opposite: ["bold", "daring", "confident", "fearless"]),
    SSSet(target: "FRAGILE", hint: "🥚", good: ["delicate", "breakable", "flimsy", "brittle", "frail"], opposite: ["sturdy", "tough", "solid", "durable"]),
    SSSet(target: "GLOOMY", hint: "🌧️", good: ["dismal", "dreary", "bleak", "somber", "cheerless"], opposite: ["cheerful", "bright", "sunny", "merry"]),
    SSSet(target: "HUNGRY", hint: "🍽️", good: ["starving", "famished", "ravenous", "starved", "voracious"], opposite: ["full", "stuffed", "satisfied", "sated"]),
    SSSet(target: "CALM", hint: "🌊", good: ["peaceful", "tranquil", "serene", "relaxed", "placid"], opposite: ["frantic", "anxious", "restless", "agitated"]),
    SSSet(target: "HONEST", hint: "🤝", good: ["truthful", "sincere", "frank", "trustworthy", "candid"], opposite: ["sneaky", "deceitful", "dishonest", "lying"]),
    SSSet(target: "STRANGE", hint: "👽", good: ["odd", "peculiar", "bizarre", "weird", "unusual"], opposite: ["normal", "ordinary", "usual", "typical"]),
    SSSet(target: "EXHAUSTED", hint: "😩", good: ["weary", "drained", "worn out", "spent", "fatigued"], opposite: ["lively", "energetic", "rested", "refreshed"]),
    SSSet(target: "ANCIENT", hint: "🏛️", good: ["old", "aged", "age-old", "antique", "archaic"], opposite: ["modern", "new", "recent", "current"]),
    SSSet(target: "BRIEF", hint: "⏱️", good: ["short", "quick", "concise", "fleeting", "momentary"], opposite: ["long", "lengthy", "endless", "drawn-out"]),
]

/// Latin (and two Greek) roots. "good" really come from the root; "opposite" only look like it.
private let ssRoots: [SSSet] = [
    SSSet(target: "SCRIB / SCRIPT", hint: "write ✍️", good: ["describe", "scribble", "script", "manuscript", "inscription"],
          opposite: ["scrub", "scrap", "screen", "scream", "crib"]),
    SSSet(target: "PORT", hint: "carry 📦", good: ["transport", "portable", "import", "export", "report"],
          opposite: ["pork", "porch", "portion", "portrait"]),   // porch ← porta (gate), portrait ← pro-trahere
    SSSet(target: "AUD", hint: "hear 👂", good: ["audio", "audience", "audible", "auditorium", "audition"],
          opposite: ["aunt", "autumn", "author", "August"]),
    SSSet(target: "VIS / VID", hint: "see 👁️", good: ["vision", "visible", "video", "invisible", "television", "supervise"],
          opposite: ["violin", "vinegar", "village", "vivid"]),
    SSSet(target: "DICT", hint: "say 🗣️", good: ["dictionary", "predict", "dictate", "contradict", "verdict"],
          opposite: ["dinosaur", "district", "dish", "dice"]),
    SSSet(target: "SPECT", hint: "look 🔍", good: ["inspect", "spectator", "spectacles", "respect", "suspect"],
          opposite: ["speech", "spend", "spell", "spill"]),
    SSSet(target: "AQUA", hint: "water 💧", good: ["aquarium", "aquatic", "aqueduct", "aquamarine", "aquaplane"],
          opposite: ["equal", "acorn", "quack", "quality"]),
    SSSet(target: "PED", hint: "foot 🦶", good: ["pedal", "pedestrian", "centipede", "pedicure", "biped"],
          opposite: ["pebble", "pencil", "pepper", "petal"]),
    SSSet(target: "RUPT", hint: "break 💥", good: ["erupt", "interrupt", "rupture", "bankrupt", "disrupt"],
          opposite: ["rope", "rust", "rapid", "rabbit"]),
    SSSet(target: "MANU", hint: "hand ✋", good: ["manual", "manuscript", "manicure", "manufacture", "manipulate"],
          opposite: ["mango", "many", "mane", "menu"]),
    SSSet(target: "TELE (Greek)", hint: "far 🔭", good: ["telephone", "telescope", "television", "telegram", "telepathy"],
          opposite: ["tell", "tale", "telling", "tulip"]),
    SSSet(target: "PHON (Greek)", hint: "sound 🔊", good: ["telephone", "microphone", "symphony", "phonics", "headphones"],
          opposite: ["photo", "pony", "fond", "phase"]),
]

/// Shades of meaning (the top tier): the same idea from mild to strong. Vipera must eat them IN
/// ORDER, mildest first; the traps point the other way. Every step is a clear, dictionary-backed
/// step up, never two near-equals (no hot vs. boiling).
private struct SSScale { let idea: String; let hint: String; let steps: [String]; let traps: [String] }
private let ssScales: [SSScale] = [
    SSScale(idea: "HOT", hint: "🔥", steps: ["warm", "hot", "scorching"], traps: ["cool", "chilly", "icy"]),
    SSScale(idea: "COLD", hint: "🧊", steps: ["cool", "cold", "freezing"], traps: ["warm", "hot", "boiling"]),
    SSScale(idea: "LOUD", hint: "📣", steps: ["whisper", "talk", "shout"], traps: ["silence", "hush", "mute"]),
    SSScale(idea: "FAST", hint: "🏃", steps: ["walk", "jog", "sprint"], traps: ["stop", "rest", "sit"]),
    SSScale(idea: "ANGRY", hint: "😠", steps: ["annoyed", "angry", "furious"], traps: ["calm", "pleased", "happy"]),
    SSScale(idea: "WET", hint: "💧", steps: ["damp", "wet", "soaked"], traps: ["dry", "parched", "arid"]),
    SSScale(idea: "SCARED", hint: "😱", steps: ["nervous", "scared", "terrified"], traps: ["brave", "calm", "bold"]),
    SSScale(idea: "RAIN", hint: "🌧️", steps: ["drizzle", "rain", "downpour"], traps: ["sunshine", "drought", "dry spell"]),
    SSScale(idea: "WIND", hint: "🌬️", steps: ["breeze", "gale", "hurricane"], traps: ["still", "calm", "lull"]),
    SSScale(idea: "LOVE", hint: "❤️", steps: ["like", "love", "adore"], traps: ["hate", "dislike", "loathe"]),
    SSScale(idea: "EATING", hint: "🍽️", steps: ["nibble", "eat", "devour"], traps: ["refuse", "starve", "skip"]),
    SSScale(idea: "SMALL", hint: "🔬", steps: ["small", "tiny", "microscopic"], traps: ["big", "huge", "giant"]),
]

/// What a round asks for.
private enum SSMode { case pictures, same, opposite, root, shades }

private struct SSRound {
    var mode: SSMode = .pictures
    var set: SSSet = ssPictureSets[0]
    var good: [String] { mode == .opposite ? set.opposite : set.good }
    /// Wrong answers that are a real trap: for "same" the opposites, for "opposite" the synonyms,
    /// for a root the look-alikes, for shades the other direction.
    var traps: [String] { mode == .opposite ? set.good : set.opposite }
}

private let ssTierStarts: [Double] = [1, 2.4, 3.6, 4.8, 6, 7.2, 8.4]

// MARK: - Engine

private struct SSCell: Hashable { var col: Int, row: Int }

private enum SSDir {
    case up, down, left, right
    var delta: (Int, Int) {
        switch self { case .up: return (0, -1); case .down: return (0, 1); case .left: return (-1, 0); case .right: return (1, 0) }
    }
    func isOpposite(_ o: SSDir) -> Bool {
        switch (self, o) { case (.up, .down), (.down, .up), (.left, .right), (.right, .left): return true; default: return false }
    }
}

private struct SSFood: Identifiable, Equatable {
    let id = UUID()
    var cell: SSCell
    let word: String
    let good: Bool
    let trap: Bool
}

private struct SSPop: Identifiable { let id = UUID(); let cell: SSCell; let good: Bool }

@MainActor
private final class SynonymSnakeModel: ArcadeModel {
    let cols = 6, rows = 9

    @Published var snake: [SSCell] = []
    @Published var foods: [SSFood] = []
    @Published var round = SSRound()
    @Published var mood = 0                 // 0 calm, 1 yum, -1 yuck
    @Published var lesson: String?
    @Published var pops: [SSPop] = []
    /// Vipera has her nose at this food and waits: eat it, or leave it? (Bites are never accidents.)
    @Published var asking: SSFood?
    /// Shades rounds: how many steps of the scale are eaten so far (the next one is `good[shadeStep]`).
    @Published var shadeStep = 0

    /// Where the body was one step ago and when the last step happened (the view glides between).
    private(set) var prevSnake: [SSCell] = []
    private(set) var stepAt = Date()
    private(set) var dir: SSDir = .right
    private var queued: SSDir?
    private var eatenThisSet = 0
    private var usedThisSet: Set<String> = []
    private var loop: Task<Void, Never>?
    private var botGoal: UUID?
    private var botGoalGood = true
    private var lessonToken = UUID()
    /// A new sign is being read out: Vipera holds still until the voice is done.
    @Published private(set) var listening = false
    private var setGen = 0

    /// About 75 s a level for a child: ~6.5 s an answer at I → 5 s by VI: 10 at I (65 s), then 12 (~60–75 s).
    override func perLevel(_ level: Int) -> Int { level == 1 ? 10 : 12 }

    init() {
        super.init(key: GameID.synonymSnake.rawValue)
        #if DEBUG
        if ProcessInfo.processInfo.environment["LUDUS_SELFCHECK"] != nil { LudusDice.quietly { ssSelfCheck() } }
        #endif
    }

    /// 0.8 s a square at Level I (a 7-year-old can steer that), quickening to 0.32 s by d 9.
    /// Relaxed timing (Tabularium) stretches every step.
    var stepTime: Double { paced(ramp(0.8, 0.32, to: 9)) }
    private var goodOnBoard: Int { round.mode == .shades ? round.good.count : rampInt(2, 3, from: 3, to: 5) }
    private var badOnBoard: Int { rampInt(1, 4, from: 1, to: 7) }
    var pictures: Bool { round.mode == .pictures }
    var heading: CGFloat {
        switch dir { case .right: return 0; case .down: return .pi / 2; case .left: return .pi; case .up: return -.pi / 2 }
    }
    /// The bites that finish a set: three right words, or a whole scale.
    private var setSize: Int { round.mode == .shades ? round.good.count : 3 }

    override func onBegin() {
        snake = [SSCell(col: 2, row: rows / 2), SSCell(col: 1, row: rows / 2), SSCell(col: 0, row: rows / 2)]
        prevSnake = snake; stepAt = Date()
        dir = .right; queued = nil; mood = 0; lesson = nil; pops = []; botGoal = nil; asking = nil
        newSet()
        loop?.cancel()
        loop = Task { @MainActor [weak self] in
            while true {
                let d = self?.stepTime ?? 1
                try? await Task.sleep(nanoseconds: UInt64(d * 1_000_000_000))
                guard let me = self, !Task.isCancelled, me.phase == .playing else { return }
                me.step()
            }
        }
    }

    func stop() { loop?.cancel() }

    private func newSet() {
        let t = tier(ssTierStarts)
        var r = SSRound()
        for _ in 0..<8 {
            switch t {
            case 0: r = SSRound(mode: .pictures, set: ssPictureSets.dicePick()!)
            case 1: r = SSRound(mode: .same, set: ssEasy.dicePick()!)
            case 2: r = SSRound(mode: .opposite, set: ssEasy.dicePick()!)
            case 3: r = SSRound(mode: LudusDice.coin() ? .same : .opposite, set: ssMedium.dicePick()!)
            case 4: r = SSRound(mode: LudusDice.coin() ? .same : .opposite, set: ssHard.dicePick()!)
            case 5: r = SSRound(mode: .root, set: ssRoots.dicePick()!)
            default:
                let s = ssScales.dicePick()!
                r = SSRound(mode: .shades, set: SSSet(target: s.idea, hint: s.hint, good: s.steps, opposite: s.traps))
            }
            if r.set.target != round.set.target { break }
        }
        round = r; eatenThisSet = 0; shadeStep = 0; usedThisSet = []
        foods = []; asking = nil
        refill()
        // Hold still while the new sign is read — the rules just changed, so listen before moving on.
        listening = true
        setGen += 1
        let g = setGen
        LibraryVoice.say(sayCue) { [weak self] in
            guard let self, self.setGen == g else { return }
            self.stepAt = Date()
            self.listening = false
        }
    }

    var sayCue: String {
        switch round.mode {
        case .pictures: return "Eat all the \(round.set.target.lowercased())!"
        case .same: return "Eat words that mean \(round.set.target.lowercased())!"
        case .opposite: return "Eat the opposites of \(round.set.target.lowercased())!"
        case .root: return "Eat words from the root that means \(rootMeaning)!"
        case .shades: return "Eat the words for \(round.set.target.lowercased()) in order — the mildest first, the strongest last!"
        }
    }
    private var rootMeaning: String { round.set.hint.filter { $0.isLetter || $0 == " " }.trimmingCharacters(in: .whitespaces) }

    /// A food's name as said aloud: a picture by its name, a word as itself.
    func spoken(_ w: String) -> String { ssNames[w] ?? w }
    /// A food's name as written in a lesson: a picture with its name.
    // (A no-break space: the picture never wraps away from its word.)
    private func shown(_ w: String) -> String { ssNames[w].map { "\(w)\u{00A0}\($0)" } ?? w }

    /// Should Vipera eat this food now? (Shades: only the next step of the scale.)
    func shouldEat(_ f: SSFood) -> Bool {
        round.mode == .shades ? round.good.indices.contains(shadeStep) && f.word == round.good[shadeStep] : f.good
    }

    /// Top the board up, away from the head and from each other (word labels are wider than a cell).
    /// No word ever shows twice in a set: not twice on the board, and not again once it's been eaten.
    private func refill() {
        func freeCell() -> SSCell? {
            let head = snake.first ?? SSCell(col: 0, row: 0)
            let (hc, hr) = dir.delta
            var free: [SSCell] = []
            for r in 0..<rows { for c in 0..<cols {
                let cell = SSCell(col: c, row: r)
                if snake.contains(cell) { continue }
                if abs(c - head.col) + abs(r - head.row) < 3 { continue }
                if r == (head.row + hr + rows) % rows && c == (head.col + hc + cols) % cols { continue }
                if foods.contains(where: { $0.cell.row == r && abs($0.cell.col - c) < 2 || ($0.cell.col == c && abs($0.cell.row - r) < 1) }) { continue }
                free.append(cell)
            } }
            return free.dicePick()
        }
        func fresh(_ list: [String]) -> [String] { list.filter { w in !usedThisSet.contains(w) && !foods.contains { $0.word == w } } }
        var guardCount = 0
        while foods.filter(\.good).count < goodOnBoard && guardCount < 10 {
            guardCount += 1
            guard let w = fresh(round.good).dicePick(), let cell = freeCell() else { break }
            foods.append(SSFood(cell: cell, word: w, good: true, trap: false))
        }
        guardCount = 0
        while foods.filter({ !$0.good }).count < badOnBoard && guardCount < 10 {
            guardCount += 1
            guard let w = fresh(round.traps).filter({ !round.good.contains($0) }).dicePick(), let cell = freeCell() else { break }
            foods.append(SSFood(cell: cell, word: w, good: false, trap: true))
        }
    }

    // MARK: Input

    func steer(_ d: SSDir) {
        guard phase == .playing, asking == nil else { return }
        if d.isOpposite(queued ?? dir) || d == (queued ?? dir) { return }
        queued = d
        Sfx.play(.tick, volume: 0.5)
    }

    /// Tap steering: turn toward the finger, relative to the head.
    func tapSteer(dc: CGFloat, dr: CGFloat) {
        let horizontal = dir == .left || dir == .right
        if horizontal, abs(dr) >= 0.5 { steer(dr < 0 ? .up : .down) }
        else if !horizontal, abs(dc) >= 0.5 { steer(dc < 0 ? .left : .right) }
    }

    // MARK: Step

    private func next(from head: SSCell) -> SSCell {
        let (dc, dr) = dir.delta
        return SSCell(col: (head.col + dc + cols) % cols, row: (head.row + dr + rows) % rows)   // wrap
    }

    private func step() {
        #if DEBUG
        // The autoplayer acts on Vipera's own steps (see `botReady`).
        if Self.botOn, phase == .playing { botAct(correct: Double.random(in: 0..<1) < Self.botAccuracy) }
        #endif
        guard phase == .playing, !listening, asking == nil, let head = snake.first else { return }
        #if DEBUG
        // LUDUS_PACE: each step numbered, so a capture can freeze both platforms on the same step.
        if ArcadeModel.paceLog { stepCount += 1; let tag = "[Snake] step \(stepCount)"; print(tag); fflush(stdout); LudusFreeze.see(tag) }
        #endif
        botSteer(head)
        if let q = queued { dir = q; queued = nil }
        let nxt = next(from: head)
        if let f = foods.first(where: { covers($0, nxt) }) {
            // Nose to a food: stop and ask. Nothing is eaten by accident.
            asking = f
            Sfx.play(.pop, volume: 0.5)
            LibraryVoice.say(spoken(f.word))
            return
        }
        prevSnake = snake
        stepAt = Date()
        var body = snake
        body.insert(nxt, at: 0)
        body.removeLast()
        snake = body
    }

    /// Half a food's drawn width, in cells: a word label is wider than its cell.
    var foodHalfWidth: CGFloat { pictures ? 0.5 : 0.8 }

    /// Does the food, as DRAWN, cover `cell`'s centre? A word label is 1.6 cells wide and is nudged
    /// inward at the board's edge, so a word in the edge column also sits over its neighbour.
    /// (Foods in a row are ≥ 2 columns apart, so two labels never cover the same cell.)
    func covers(_ f: SSFood, _ cell: SSCell) -> Bool {
        guard f.cell.row == cell.row else { return false }
        let half = foodHalfWidth
        let mid = min(max(CGFloat(f.cell.col) + 0.5, half), CGFloat(cols) - half)
        return abs(CGFloat(cell.col) + 0.5 - mid) < half
    }

    /// The child's answer to "eat it?".
    func answer(eat: Bool) {
        guard phase == .playing, let f = asking, let i = foods.firstIndex(where: { $0.id == f.id }), let head = snake.first else { asking = nil; return }
        asking = nil
        botGoal = nil
        let right = shouldEat(f)
        if eat && round.mode == .shades && f.good && !right {
            // A later step of the scale, bitten too soon: she spits it back out (it stays on the
            // board for later — eating it would lose it from the scale for good).
            mood = -1
            hop(i)
            teach(lessonForBite(f))
            miss(delay: 1.6)
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.8) { [weak self] in if self?.phase == .playing { self?.mood = 0 } }
        } else if eat {
            let cell = next(from: head)
            foods.remove(at: i)
            usedThisSet.insert(f.word)
            prevSnake = snake; stepAt = Date()
            var body = snake
            body.insert(cell, at: 0)
            if right { if body.count > 12 { body.removeLast() } } else { body.removeLast(); if body.count > 3 { body.removeLast() } }
            snake = body
            while prevSnake.count < snake.count { prevSnake.append(prevSnake.last ?? cell) }
            let p = SSPop(cell: cell, good: right)
            pops.append(p)
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.8) { [weak self] in
                self?.pops.removeAll { $0.id == p.id }
                if self?.phase == .playing { self?.mood = 0 }
            }
            if right {
                mood = 1
                Sfx.play(.chomp)
                hit()
                eatenThisSet += 1
                if round.mode == .shades { shadeStep += 1 }
                if eatenThisSet >= setSize { newSet() } else { refill() }
            } else {
                mood = -1
                teach(lessonForBite(f))
                miss(delay: 1.6)
                refill()
            }
        } else {
            if !f.good {
                // A trap, dodged — a right decision, paid once: the trap is gone for this set
                // (another unused trap may take its place), so leaving can't be farmed.
                foods.remove(at: i)
                usedThisSet.insert(f.word)
                refill()
                Sfx.play(.whoosh)
                hit()
                teach("Good — *\(shown(f.word))* doesn't fit", speak: false)
            } else if round.mode == .shades && !right {
                hop(i)                     // a later step of the scale: fine, come back for it
                Sfx.play(.whoosh)
            } else {
                // A right word left alone: no heart and no lost streak (stopping to hear a word
                // is free) — she says it's a right one, and it hops away.
                hop(i)
                Sfx.play(.tick)
                teach(lessonForLeave(f))
            }
        }
        stepAt = Date()
    }

    private func hop(_ i: Int) {
        let f = foods.remove(at: i)
        let head = snake.first ?? SSCell(col: 0, row: 0)
        let ahead = next(from: head)
        var free: [SSCell] = []
        for r in 0..<rows { for c in 0..<cols {
            let cell = SSCell(col: c, row: r)
            if snake.contains(cell) || abs(c - head.col) + abs(r - head.row) < 3 || cell == ahead { continue }
            if foods.contains(where: { $0.cell.row == r && abs($0.cell.col - c) < 2 || ($0.cell.col == c && abs($0.cell.row - r) < 1) }) { continue }
            free.append(cell)
        } }
        // Nowhere to hop: it stays put (never dropped — a shades step must stay on the board).
        foods.append(SSFood(cell: free.dicePick() ?? f.cell, word: f.word, good: f.good, trap: f.trap))
    }

    /// A right word that's on the board now (never one that isn't).
    private func rightOnBoard(besides f: SSFood) -> String? {
        if round.mode == .shades { return round.good.indices.contains(shadeStep) ? round.good[shadeStep] : nil }
        return foods.first { $0.good && $0.id != f.id }?.word
    }

    private func lessonForBite(_ f: SSFood) -> String {
        let t = round.set.target.lowercased()
        let r = rightOnBoard(besides: f).map(shown)
        switch round.mode {
        case .pictures:
            let one = ["FRUIT": "a fruit", "ANIMALS": "an animal", "THINGS THAT GO": "a thing that goes", "TREATS": "a treat"][round.set.target] ?? t
            return "*\(shown(f.word))* isn't \(one)" + (r.map { " — eat the *\($0)*" } ?? "")
        case .same:
            return "*\(f.word)* is the OPPOSITE of \(t)" + (r.map { " — *\($0)* means \(t)" } ?? "")
        case .opposite:
            return "*\(f.word)* means the SAME as \(t)" + (r.map { " — *\($0)* is the opposite" } ?? "")
        case .root:
            return "*\(f.word)* isn't from \(round.set.target) (\(rootMeaning))" + (r.map { " — *\($0)* is" } ?? "")
        case .shades:
            if f.good, let r { return "Not yet! *\(r)* comes before *\(f.word)* — it's milder" }
            return "*\(f.word)* isn't \(t) at all" + (r.map { " — find *\($0)*" } ?? "")
        }
    }

    private func lessonForLeave(_ f: SSFood) -> String {
        let t = round.set.target.lowercased()
        switch round.mode {
        case .pictures:
            let one = ["FRUIT": "a fruit", "ANIMALS": "an animal", "THINGS THAT GO": "a thing that goes", "TREATS": "a treat"][round.set.target] ?? t
            return "*\(shown(f.word))* IS \(one) — eat it!"
        case .same: return "*\(f.word)* DOES mean \(t) — eat it!"
        case .opposite: return "*\(f.word)* IS the opposite of \(t) — eat it!"
        case .root: return "*\(f.word)* IS from \(round.set.target) (\(rootMeaning)) — eat it!"
        case .shades: return "*\(f.word)* is the mildest one left — eat it next!"
        }
    }

    /// Show a lesson on the sign and (unless told not to) say it.
    private func teach(_ s: String, speak: Bool = true) {
        let t = UUID(); lessonToken = t
        lesson = s
        if speak { LibraryVoice.say(s.replacingOccurrences(of: "*", with: "").filter { !$0.isEmoji }) }
        DispatchQueue.main.asyncAfter(deadline: .now() + (speak ? 3.0 : 1.4)) { [weak self] in if self?.lessonToken == t { self?.lesson = nil } }
    }

    // MARK: Bot — picks a food, steers toward it each step through `steer` (a swipe), then answers.

    /// One decision per food: the roll that chose the goal also answers for it on arrival (a right
    /// goal is eaten, a wrong one — a trap, or a scale step too soon — is bitten). A food the snake
    /// noses into on the way is a fresh decision.
    #if DEBUG
    /// DEBUG autoplayer: it acts on Vipera's own steps, not on the shell's wall-clock timer, so a bot
    /// run steers the same path on every device (and on Android), however smoothly the frames come.
    override var botReady: Bool { false }
    private static let botAccuracy = Double(ProcessInfo.processInfo.environment["LUDUS_BOT"] ?? "") ?? 1
    private static let botOn = ProcessInfo.processInfo.environment["LUDUS_BOT"] != nil
    private var stepCount = 0
    #endif

    override func botAct(correct: Bool) {
        if let a = asking {
            let good = a.id == botGoal ? botGoalGood : correct
            answer(eat: good ? shouldEat(a) : !shouldEat(a))
            return
        }
        if let g = botGoal, foods.contains(where: { $0.id == g }) { return }
        botGoal = foods.filter { shouldEat($0) == correct }.botPick()?.id
        botGoalGood = correct
    }

    private func botSteer(_ head: SSCell) {
        guard let g = botGoal, let f = foods.first(where: { $0.id == g }) else { botGoal = nil; return }
        func wrapDelta(_ a: Int, _ b: Int, _ n: Int) -> Int { var d = (b - a) % n; if d > n / 2 { d -= n }; if d < -n / 2 { d += n }; return d }
        let dc = wrapDelta(head.col, f.cell.col, cols), dr = wrapDelta(head.row, f.cell.row, rows)
        var want: [SSDir] = []
        if dc != 0 { want.append(dc > 0 ? .right : .left) }
        if dr != 0 { want.append(dr > 0 ? .down : .up) }
        let legal = [SSDir.up, .down, .left, .right].filter { !$0.isOpposite(dir) }
        let order = (want.contains(dir) ? [dir] : []) + want.filter { legal.contains($0) } + [dir] + legal
        let safe = order.first { d in
            let (x, y) = d.delta
            let n = SSCell(col: (head.col + x + cols) % cols, row: (head.row + y + rows) % rows)
            return !foods.contains { covers($0, n) && $0.id != g }
        } ?? dir
        if safe != dir { steer(safe) }
    }
}

private extension Character {
    var isEmoji: Bool { unicodeScalars.contains { $0.properties.isEmojiPresentation || ($0.properties.isEmoji && $0.value > 0x238C) } }
}

#if DEBUG
/// Right words and traps never overlap within a set, every list is long enough that a set never
/// repeats a word, every picture has a spoken name, and every scale's steps are distinct.
private func ssSelfCheck() {
    var problems: [String] = []
    for s in ssPictureSets + ssEasy + ssMedium + ssHard + ssRoots {
        if !Set(s.good).isDisjoint(with: s.opposite) { problems.append("\(s.target) overlap") }
        if Set(s.good).count != s.good.count || Set(s.opposite).count != s.opposite.count { problems.append("\(s.target) duplicate") }
        if s.good.count < 5 { problems.append("\(s.target) only \(s.good.count) right words") }
        if s.opposite.count < 4 { problems.append("\(s.target) only \(s.opposite.count) traps") }
        if s.good.contains(s.target.lowercased()) { problems.append("\(s.target) lists itself") }
    }
    for s in ssPictureSets { for w in s.good + s.opposite where ssNames[w] == nil { problems.append("no name for \(w)") } }
    for s in ssRoots {
        let root = s.target.split(separator: " ").first.map { String($0).lowercased() } ?? ""
        if !s.target.contains("/") {
            for g in s.good where !g.lowercased().contains(root.prefix(3)) { problems.append("\(g) lacks \(root)") }
        }
    }
    for s in ssScales {
        if s.steps.count != 3 || Set(s.steps).count != 3 { problems.append("\(s.idea) steps") }
        if !Set(s.steps).isDisjoint(with: s.traps) || s.traps.count < 3 { problems.append("\(s.idea) traps") }
    }
    print("SNAKE SELFCHECK: \(problems.isEmpty ? "OK" : problems.joined(separator: " | "))")
}
#endif

// MARK: - View

struct SynonymSnakeView: View {
    let onClose: () -> Void
    // Held in @State (not observed) so this view — and the shell it builds — isn't rebuilt on
    // every snake step; the shell and the play area observe the model themselves.
    @State private var model = SynonymSnakeModel()

    var body: some View {
        ArcadeShell(model: model, spec: GameID.synonymSnake.spec ?? GameSpec(title: "Synonym Snake", mechanic: "", premise: "", game: .synonymSnake),
                    accent: Lu.mint, onClose: { LibraryVoice.stop(); onClose() },
                    backdrop: { SSGardenBackdrop() }) {
            SSPlayArea(model: model)
        }
        .onDisappear { model.stop(); LibraryVoice.stop() }
    }
}

/// A Roman peristyle garden: warm stone colonnade above, clipped box hedges, roses.
private struct SSGardenBackdrop: View {
    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            ZStack(alignment: .top) {
                LinearGradient(colors: [Color(hex: 0x9ed0e8), Color(hex: 0xe8f1d8)], startPoint: .top, endPoint: .bottom)
                // colonnade
                HStack(spacing: 0) {
                    ForEach(0..<7, id: \.self) { _ in
                        Rectangle().fill(LinearGradient(colors: [Color(hex: 0xe9dcc0), Color(hex: 0xfaf3e2), Color(hex: 0xcdbd9c)], startPoint: .leading, endPoint: .trailing))
                            .frame(width: 18).frame(maxWidth: .infinity)
                    }
                }
                .frame(height: h * 0.3)
                Rectangle().fill(Color(hex: 0xc9744a)).frame(height: 26)          // tiled roof
                    .overlay(HStack(spacing: 6) { ForEach(0..<30, id: \.self) { _ in Capsule().fill(Color(hex: 0xa85a36)).frame(width: 8) } })
                    .clipped()
                // lawn
                LinearGradient(colors: [Color(hex: 0x7cbf5c), Color(hex: 0x5a9e43)], startPoint: .top, endPoint: .bottom)
                    .frame(height: h * 0.76).offset(y: h * 0.24)
                ForEach(0..<8, id: \.self) { k in
                    Text(k % 2 == 0 ? "🌹" : "🌿").font(.system(size: 20))
                        .position(x: w * (0.06 + CGFloat(k) * 0.125), y: h * 0.255)
                }
            }
        }
    }
}

private struct SSPlayArea: View {
    @ObservedObject var model: SynonymSnakeModel
    @State private var swiped = false

    var body: some View {
        VStack(spacing: 8) {
            HUDSpace(52)
            SSBanner(model: model)
            GeometryReader { geo in
                let cell = min(geo.size.width / CGFloat(model.cols), geo.size.height / CGFloat(model.rows))
                let w = cell * CGFloat(model.cols), h = cell * CGFloat(model.rows)
                let ox = (geo.size.width - w) / 2
                let center = { (c: SSCell) in CGPoint(x: ox + (CGFloat(c.col) + 0.5) * cell, y: (CGFloat(c.row) + 0.5) * cell) }
                ZStack(alignment: .topLeading) {
                    // hedge border + checker lawn
                    RoundedRectangle(cornerRadius: 22).fill(Color(hex: 0x2f6b2a))
                        .frame(width: w + 16, height: h + 16).offset(x: ox - 8, y: -8)
                        .shadow(color: .black.opacity(0.3), radius: 6, y: 4)
                    Canvas { ctx, _ in
                        for r in 0..<model.rows { for c in 0..<model.cols {
                            let p = center(SSCell(col: c, row: r))
                            ctx.fill(Path(CGRect(x: p.x - cell / 2, y: p.y - cell / 2, width: cell, height: cell)),
                                     with: .color(Color(hex: (r + c) % 2 == 0 ? 0x8fd06a : 0x80c35c)))
                        } }
                        // little hedge bumps on the border
                        for k in 0..<Int((w + h) * 2 / 22) {
                            let t = CGFloat(k) * 22
                            let pt: CGPoint = t < w ? CGPoint(x: ox + t, y: -4)
                                : t < w + h ? CGPoint(x: ox + w + 4, y: t - w)
                                : t < 2 * w + h ? CGPoint(x: ox + w - (t - w - h), y: h + 4)
                                : CGPoint(x: ox - 4, y: h - (t - 2 * w - h))
                            ctx.fill(Path(ellipseIn: CGRect(x: pt.x - 9, y: pt.y - 9, width: 18, height: 18)), with: .color(Color(hex: 0x3d8a35)))
                        }
                    }
                    .frame(width: geo.size.width, height: h)
                    .clipShape(RoundedRectangle(cornerRadius: 16).offset(x: 0).size(width: geo.size.width, height: h))

                    ForEach(model.foods) { f in
                        let p = center(f.cell)
                        let half = model.pictures ? cell / 2 : cell * 0.8
                        SSFoodView(food: f, picture: model.pictures, cell: cell)
                            .overlay(
                                Capsule().stroke(Color(hex: 0xffe27a), lineWidth: 4)
                                    .shadow(color: Color(hex: 0xffe27a), radius: 8)
                                    .opacity(model.asking?.id == f.id ? 1 : 0)
                            )
                            .scaleEffect(model.asking?.id == f.id ? 1.12 : 1)
                            .accessibilityElement(children: .ignore)
                            .accessibilityLabel(model.spoken(f.word))
                            .position(x: min(max(p.x, ox + half), ox + w - half), y: p.y)
                            .transition(.scale.combined(with: .opacity))
                    }
                    GameClock(model.phase) { now in
                        Canvas { ctx, _ in
                            drawSnake(&ctx, now: now, cell: cell, center: center)
                        }
                    }
                    .frame(width: geo.size.width, height: h)
                    // Clipped to the board: a snake crossing a wrapping edge never draws over the hedge.
                    .clipShape(Path(roundedRect: CGRect(x: ox, y: 0, width: w, height: h), cornerRadius: 16))
                    .allowsHitTesting(false)
                    if model.listening && model.phase == .playing, let head = model.snake.first {
                        // Over Vipera's head (no food is ever placed that close to it).
                        let hp = center(head)
                        Text("👂 Listen!").font(luFont(18, .heavy)).foregroundStyle(Color(hex: 0xfff3c4))
                            .padding(.horizontal, 14).padding(.vertical, 6)
                            .background(Capsule().fill(Color(hex: 0x2f6b2a).opacity(0.9)))
                            .fixedSize()
                            .position(x: min(max(hp.x, ox + 70), ox + w - 70),
                                      y: hp.y < cell * 1.5 ? hp.y + cell * 0.9 : hp.y - cell * 0.9)
                            .transition(.opacity)
                            .allowsHitTesting(false)
                    }
                    // VoiceOver: Vipera is steered by swipes; offer the four turns as actions.
                    Color.clear
                        .frame(width: cell, height: cell)
                        .position(model.snake.first.map { center($0) } ?? CGPoint(x: ox + w / 2, y: h / 2))
                        .allowsHitTesting(false)
                        .accessibilityElement()
                        .accessibilityLabel("Vipera the snake")
                        .accessibilityHint("Use the actions to turn her up, down, left or right")
                        .accessibilityActions {
                            Button("Turn up") { model.steer(.up) }
                            Button("Turn down") { model.steer(.down) }
                            Button("Turn left") { model.steer(.left) }
                            Button("Turn right") { model.steer(.right) }
                        }
                    ForEach(model.pops) { p in
                        LibraryBurst(glyphs: p.good ? ["✨", "⭐️", "✨", "🌟", "✨"] : ["💥", "🤢", "💥"]).position(center(p.cell))
                    }
                    if let f = model.asking, model.phase == .playing {
                        // Nose to a food, Vipera asks. The card sits at the board's far end from the
                        // food (which may be across a wrap from her head), so both stay in view.
                        SSAskCard(model: model, food: f, width: min(w - 16, 330))
                            .position(x: ox + w / 2, y: f.cell.row < model.rows / 2 ? h - 62 : 62)
                            .transition(.scale(scale: 0.85).combined(with: .opacity))
                    }
                }
                .animation(.spring(response: 0.28, dampingFraction: 0.8), value: model.asking)
                .frame(width: geo.size.width, height: h)
                .contentShape(Rectangle())
                .gesture(
                    DragGesture(minimumDistance: 0)
                        .onChanged { v in
                            let t = v.translation
                            guard !swiped, max(abs(t.width), abs(t.height)) > 22 else { return }
                            swiped = true
                            if abs(t.width) > abs(t.height) { model.steer(t.width > 0 ? .right : .left) }
                            else { model.steer(t.height > 0 ? .down : .up) }
                        }
                        .onEnded { v in
                            defer { swiped = false }
                            guard !swiped, let head = model.snake.first else { return }
                            let hp = center(head)
                            model.tapSteer(dc: (v.location.x - hp.x) / cell, dr: (v.location.y - hp.y) / cell)
                        }
                )
            }
            .padding(.top, 8).padding(.bottom, 12)
        }
        .padding(.horizontal, 16)
        .animation(.spring(response: 0.3, dampingFraction: 0.7), value: model.foods)
    }

    /// The snake: one thick, rounded, striped tube that glides between grid steps, and a head
    /// with eyes (happy squint on a good bite, queasy green on a bad one) and a flicking tongue.
    private func drawSnake(_ ctx: inout GraphicsContext, now: Date, cell: CGFloat, center: (SSCell) -> CGPoint) {
        let body = model.snake, prev = model.prevSnake
        guard !body.isEmpty else { return }
        let f = CGFloat(min(1, max(0, now.timeIntervalSince(model.stepAt) / max(0.05, model.stepTime * 0.9))))
        var pts: [CGPoint] = []
        for i in body.indices {
            let to = center(body[i])
            let from = center(prev.indices.contains(i) ? prev[i] : body[i])
            if abs(to.x - from.x) > cell * 1.5 || abs(to.y - from.y) > cell * 1.5 { pts.append(to) }   // wrapped: no glide
            else { pts.append(CGPoint(x: from.x + (to.x - from.x) * f, y: from.y + (to.y - from.y) * f)) }
        }
        // split the tube where it wraps through the hedge
        // (each cut end gets a half-cell stub running out toward the edge it went through)
        var runs: [[CGPoint]] = [[pts[0]]]
        for i in 1..<pts.count {
            let dx = pts[i].x - pts[i - 1].x, dy = pts[i].y - pts[i - 1].y
            if hypot(dx, dy) > cell * 1.5 {
                let sx: CGFloat = abs(dx) > cell * 1.5 ? (dx > 0 ? 1 : -1) : 0
                let sy: CGFloat = abs(dy) > cell * 1.5 ? (dy > 0 ? 1 : -1) : 0
                runs[runs.count - 1].append(CGPoint(x: pts[i - 1].x - sx * cell * 0.5, y: pts[i - 1].y - sy * cell * 0.5))
                runs.append([CGPoint(x: pts[i].x + sx * cell * 0.5, y: pts[i].y + sy * cell * 0.5)])
            }
            runs[runs.count - 1].append(pts[i])
        }
        let sick = model.mood < 0
        let skin = Color(hex: sick ? 0xa8b84a : 0x3f9a4a), belly = Color(hex: sick ? 0xd8e08a : 0xf2d66b)
        for run in runs {
            var p = Path()
            p.addLines(run)
            if run.count == 1 { p = Path(ellipseIn: CGRect(x: run[0].x - 1, y: run[0].y - 1, width: 2, height: 2)) }
            ctx.stroke(p, with: .color(Color.black.opacity(0.18)), style: StrokeStyle(lineWidth: cell * 0.62, lineCap: .round, lineJoin: .round))
            ctx.stroke(p, with: .color(skin), style: StrokeStyle(lineWidth: cell * 0.56, lineCap: .round, lineJoin: .round))
            ctx.stroke(p, with: .color(belly), style: StrokeStyle(lineWidth: cell * 0.16, lineCap: .round, lineJoin: .round, dash: [cell * 0.22, cell * 0.2]))
        }
        // head
        let h = pts[0]
        let a = model.heading
        let dx = cos(a), dy = sin(a)
        let r = cell * 0.4
        // tongue
        if Int(now.timeIntervalSinceReferenceDate * 3) % 3 == 0 || model.mood > 0 {
            var t = Path()
            let tip = CGPoint(x: h.x + dx * r * 1.9, y: h.y + dy * r * 1.9)
            t.move(to: CGPoint(x: h.x + dx * r * 0.9, y: h.y + dy * r * 0.9)); t.addLine(to: tip)
            t.move(to: tip); t.addLine(to: CGPoint(x: tip.x + (dx - dy) * 5, y: tip.y + (dy + dx) * 5))
            t.move(to: tip); t.addLine(to: CGPoint(x: tip.x + (dx + dy) * 5, y: tip.y + (dy - dx) * 5))
            ctx.stroke(t, with: .color(Color(hex: 0xd8344a)), style: StrokeStyle(lineWidth: 2.5, lineCap: .round))
        }
        ctx.fill(Path(ellipseIn: CGRect(x: h.x - r, y: h.y - r, width: r * 2, height: r * 2)), with: .color(skin))
        for s in [-1.0, 1.0] as [CGFloat] {
            let e = CGPoint(x: h.x + dx * r * 0.35 - dy * r * 0.5 * s, y: h.y + dy * r * 0.35 + dx * r * 0.5 * s)
            let er = r * 0.36
            ctx.fill(Path(ellipseIn: CGRect(x: e.x - er, y: e.y - er, width: er * 2, height: er * 2)), with: .color(.white))
            if model.mood > 0 {
                var arc = Path()
                arc.addArc(center: e, radius: er * 0.6, startAngle: .degrees(200), endAngle: .degrees(340), clockwise: false)
                ctx.stroke(arc, with: .color(.black), lineWidth: 2.5)
            } else {
                let pr = er * (model.mood < 0 ? 0.35 : 0.55)
                let pc = CGPoint(x: e.x + dx * er * 0.3, y: e.y + dy * er * 0.3)
                ctx.fill(Path(ellipseIn: CGRect(x: pc.x - pr, y: pc.y - pr, width: pr * 2, height: pr * 2)), with: .color(.black))
            }
        }
        // rosy cheek
        ctx.fill(Path(ellipseIn: CGRect(x: h.x - dx * r * 0.2 - 4, y: h.y - dy * r * 0.2 - 4, width: 8, height: 8)), with: .color(Color(hex: 0xf28b82).opacity(0.0)))
    }
}

private struct SSBanner: View {
    @ObservedObject var model: SynonymSnakeModel

    private var heading: String {
        switch model.round.mode {
        case .pictures: return "EAT ALL THE"
        case .same: return "EAT WORDS THAT MEAN"
        case .opposite: return "EAT THE OPPOSITES OF"
        case .root: return "EAT WORDS FROM THE ROOT"
        case .shades: return "IN ORDER, MILDEST FIRST:"
        }
    }

    var body: some View {
        let set = model.round.set
        ZStack {
            HStack(spacing: 10) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(heading).font(luFont(13, .heavy)).tracking(1.6).foregroundStyle(Color(hex: 0x6a4a22))
                    HStack(spacing: 8) {
                        if model.round.mode != .root { Text(set.hint).font(.system(size: 30)) }
                        Text(set.target).font(luSerif(28, .black))
                            .foregroundStyle(Color(hex: model.round.mode == .opposite ? 0xb0371c : 0x2a5a1c))
                            .lineLimit(1).minimumScaleFactor(0.7)
                        if model.round.mode == .root {
                            Text("= " + set.hint).font(luFont(18, .heavy)).foregroundStyle(Color(hex: 0x2a1d10))
                                .lineLimit(1).minimumScaleFactor(0.75)
                        }
                        if model.round.mode == .shades {
                            // The scale so far: eaten steps, then a slot for each still to come.
                            HStack(spacing: 3) {
                                ForEach(set.good.indices, id: \.self) { k in
                                    if k > 0 { Text("<").font(luFont(14, .heavy)).foregroundStyle(Color(hex: 0x6a4a22)) }
                                    Text(k < model.shadeStep ? set.good[k] : "?")
                                        .font(luFont(13, .heavy)).foregroundStyle(Color(hex: k < model.shadeStep ? 0xfff3c4 : 0x6a4a22))
                                        .lineLimit(1).minimumScaleFactor(0.8).allowsTightening(true)
                                        .padding(.horizontal, 6).padding(.vertical, 2)
                                        .background(Capsule().fill(Color(hex: k < model.shadeStep ? 0x2f6b2a : 0xe9d6b0)))
                                }
                            }
                        }
                    }
                }
                Spacer(minLength: 0)
                // The combo sits inside the banner beside the speaker (never over the board's edge).
                if model.combo >= 2 && model.lesson == nil {
                    Text("×\(model.combo)").font(luFont(16)).foregroundStyle(Color(hex: 0xfff3c4))
                        .fixedSize()
                        .padding(.horizontal, 8).padding(.vertical, 3)
                        .background(Capsule().fill(Color(hex: 0x2f6b2a)))
                }
                LibrarySpeakerButton(size: 44) { LibraryVoice.say(model.sayCue) }
            }
            .opacity(model.lesson == nil ? 1 : 0)
            .transaction { $0.animation = nil }     // steps aside at once for the lesson
            if let lesson = model.lesson {
                libMarked(lesson, base: 0x2a1d10, mark: 0xb0371c)
                    .font(luFont(17, .heavy)).multilineTextAlignment(.center).lineLimit(2).minimumScaleFactor(0.75)
                    .transition(.asymmetric(insertion: .scale(scale: 0.8).combined(with: .opacity), removal: .identity))
            }
        }
        .padding(.horizontal, 14).padding(.vertical, 10)
        .frame(maxWidth: .infinity, minHeight: 70)
        .background(Parchment(radius: 16))
        .animation(.spring(response: 0.35, dampingFraction: 0.7), value: set.target)
        .animation(.spring(response: 0.3, dampingFraction: 0.6), value: model.lesson)
    }
}

private struct SSFoodView: View {
    let food: SSFood
    let picture: Bool
    let cell: CGFloat
    @State private var bob = false

    var body: some View {
        Group {
            if picture {
                Text(food.word).font(.system(size: cell * 0.7))
                    .frame(width: cell * 0.96, height: cell * 0.96)
                    .background(Circle().fill(Color(hex: 0xfdf6e3)).shadow(color: .black.opacity(0.25), radius: 2, y: 2))
            } else {
                Text(food.word).font(luFont(max(14, min(18, cell * 0.3)), .black)).foregroundStyle(Color(hex: 0x2a1d10))
                    .lineLimit(1).minimumScaleFactor(0.6).allowsTightening(true)
                    .padding(.horizontal, 8)
                    .frame(width: cell * 1.6, height: cell * 0.68)
                    .background(Capsule().fill(LinearGradient(colors: [Color(hex: 0xfffaf0), Color(hex: 0xf0e2c0)], startPoint: .top, endPoint: .bottom))
                        .overlay(Capsule().stroke(Color(hex: 0x6a4a22).opacity(0.6), lineWidth: 2))
                        .shadow(color: .black.opacity(0.25), radius: 2, y: 2))
            }
        }
        .scaleEffect(bob ? 1.04 : 0.96)
        .animation(.easeInOut(duration: 0.9).repeatForever(autoreverses: true), value: bob)
        .onAppear { bob = !LudusMotion.reduced }   // Reduce Motion: the food sits still
    }
}

/// Vipera's question with her nose at a food: eat it, or leave it? Both buttons are big; the word
/// (or picture) is said aloud when she stops, and again on a tap of the card.
private struct SSAskCard: View {
    @ObservedObject var model: SynonymSnakeModel
    let food: SSFood
    let width: CGFloat

    var body: some View {
        VStack(spacing: 8) {
            Button { LibraryVoice.say(model.spoken(food.word)) } label: {
                HStack(spacing: 6) {
                    (Text("Eat ").font(luFont(20, .heavy)).foregroundColor(Color(hex: 0x2a1d10))
                     + Text(food.word).font(model.pictures ? .system(size: 30) : luFont(22, .black)).foregroundColor(Color(hex: 0x2a5a1c))
                     + Text("?").font(luFont(20, .heavy)).foregroundColor(Color(hex: 0x2a1d10)))
                        .lineLimit(1).minimumScaleFactor(0.7)
                    Image(systemName: "speaker.wave.2.fill").font(.system(size: 14, weight: .bold)).foregroundStyle(Color(hex: 0x6a4a22))
                }
            }
            .buttonStyle(.plain)
            HStack(spacing: 10) {
                choice("😋  Yum!", 0x3f9a4a) { model.answer(eat: true) }
                choice("✋  Leave it", 0xb0371c) { model.answer(eat: false) }
            }
        }
        .padding(10)
        .frame(width: width)
        .background(Parchment(radius: 16))
    }

    private func choice(_ label: String, _ color: UInt, _ act: @escaping () -> Void) -> some View {
        Button(action: act) {
            Text(label).font(luFont(18, .heavy)).foregroundStyle(.white)
                .frame(maxWidth: .infinity, minHeight: 46)
                .background(RoundedRectangle(cornerRadius: 12).fill(Color(hex: color)))
        }
        .buttonStyle(.plain)
    }
}
