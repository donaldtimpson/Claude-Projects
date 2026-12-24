import SwiftUI

// MARK: - Caesar's Wheel (Forum · History)
//
// A secret message from Caesar arrives in code, in his command tent by lamplight. Turn the
// cipher wheel (drag it round, or tap the ↺ ↻ buttons) so the real letters line up under the code
// letters, then say what the message says. The outer ring holds the CODE letters, the inner disc
// the REAL letters; the key is where the inner A sits (A→D = shift 3). Tapping a letter tile
// lights it and its partner on the wheel. The messenger SAYS each job aloud (🔊 repeats it).
//
// Difficulty runs on `d` (GameKit), no level tables:
//   • puzzle kinds — tier([1, 3.5, 4.8, 5.8, 7, 8.5, 9.2]), each new kind fading in while the old
//     ones stay as review: told key with live read-out (shift 1 = Augustus, then 3 = Caesar) → find
//     the key yourself (the wheel glows when it's right) → Roman orders, no glow (turn until the
//     read-out makes words, then press "Read it!" — the wheel is the answer) → ENCODE a word
//     with a told key → no live read-out (tap each tile to read it) → phrases, either way →
//     a long message with NO key, cracked by letter frequency (E is the commonest letter);
//   • how you answer: below d≈5 pick from 2 → 4 pictures/words whose letter PATTERN matches the
//     answer's (same length, same repeated letters — the code keeps that pattern, so it can't give
//     the answer away); from d≈5 you SPELL the decoded word (or the code) on a letter keyboard,
//     with no read-out: tap a tile to light its partner on the wheel and read it there;
//     the frequency puzzles are answered by setting the wheel and pressing "Crack it!";
//   • "Tap ↻ once!" hand-holding only at the very start.
// Facts used: Suetonius says Julius Caesar wrote D for A (shift 3) and Augustus B for A (shift 1);
// E is usually the most frequent letter in English text (every frequency message is checked to agree).

// MARK: Cipher

private let cwAlphabet = Array("ABCDEFGHIJKLMNOPQRSTUVWXYZ")

private func cwIndex(_ c: Character) -> Int? { cwAlphabet.firstIndex(of: c) }
private func cwLetter(_ i: Int) -> Character { cwAlphabet[((i % 26) + 26) % 26] }

/// Shift every letter by `k` (spaces etc. stay put).
private func caesar(_ s: String, _ k: Int) -> String {
    String(s.map { c in cwIndex(c).map { cwLetter($0 + k) } ?? c })
}

/// True when `b` is some Caesar shift of `a` (same shape, one constant letter offset).
private func isShift(_ a: String, _ b: String) -> Bool {
    guard a.count == b.count else { return false }
    var k: Int?
    for (x, y) in zip(a, b) {
        switch (cwIndex(x), cwIndex(y)) {
        case let (i?, j?):
            let d = ((j - i) % 26 + 26) % 26
            if let k, k != d { return false }
            k = d
        case (nil, nil): if x != y { return false }
        default: return false
        }
    }
    return true
}

/// The letter pattern of a message: each letter numbered by first appearance, spaces kept
/// (MOON → 0 1 1 2). A Caesar shift never changes it, so choices must share it.
private func cwPattern(_ s: String) -> [Int] {
    var seen: [Character: Int] = [:]
    var out: [Int] = []
    for c in s {
        if c == " " { out.append(-1); continue }
        if let i = seen[c] { out.append(i) } else { seen[c] = seen.count; out.append(seen[c]!) }
    }
    return out
}

/// Code letters by how often they appear, commonest first.
private func cwTally(_ s: String) -> [(Character, Int)] {
    var n: [Character: Int] = [:]
    for c in s where cwIndex(c) != nil { n[c, default: 0] += 1 }
    return n.sorted { $0.value != $1.value ? $0.value > $1.value : $0.key < $1.key }.map { ($0.key, $0.value) }
}

// MARK: Content

private struct CWWord { let word: String; let emoji: String? }

private func cwWords(_ s: String) -> [CWWord] {
    s.split(separator: " ").map { p in
        let parts = p.split(separator: ":")
        return CWWord(word: String(parts[0]), emoji: parts.count > 1 ? String(parts[1]) : nil)
    }
}

private let cwPic3 = cwWords("CAT:🐱 DOG:🐶 PIG:🐷 COW:🐮 BUS:🚌 SUN:☀️ HAT:🎩 BED:🛏️ FOX:🦊 BEE:🐝 EGG:🥚 CAR:🚗 OWL:🦉 ANT:🐜 BAT:🦇 HEN:🐔 CUP:☕️ KEY:🔑 BOX:📦 BUG:🐛 PIE:🥧 RAM:🐏 MAP:🗺️ TOE:🦶 SEE:👀")
private let cwPic4 = cwWords("FISH:🐟 BEAR:🐻 FROG:🐸 DUCK:🦆 LION:🦁 MOON:🌙 STAR:⭐️ CAKE:🎂 SHIP:🚢 BOOK:📖 TREE:🌳 BOAT:⛵️ MILK:🥛 GOAT:🐐 DEER:🦌 WOLF:🐺 KITE:🪁 BELL:🔔 DRUM:🥁 CRAB:🦀 RAIN:🌧️ LEAF:🍃 CORN:🌽 SOCK:🧦 SEAL:🦭 FOOT:🦶 BOOT:🥾 SEED:🌱 BALL:⚽️ DOLL:🪆 ROOF:🏠 WOOD:🪵 SHELL:🐚")
private let cwPic5 = cwWords("HORSE:🐎 TIGER:🐯 SNAKE:🐍 APPLE:🍎 CROWN:👑 SWORD:🗡️ WHALE:🐋 SHEEP:🐑 MOUSE:🐭 ZEBRA:🦓 CAMEL:🐫 HOUSE:🏠 TRAIN:🚂 GRAPE:🍇 LEMON:🍋 PIZZA:🍕 ROBOT:🤖 EAGLE:🦅 SHARK:🦈 PANDA:🐼 KOALA:🐨 TRUCK:🚚 BREAD:🍞 CHAIR:🪑 HEART:❤️ CLOUD:☁️ CHEESE:🧀 GREEN:🟢 SLEEP:😴 QUEEN:👸 SPOON:🥄 SHEET:🛏️")
private let cwRoman = cwWords("ROME ARMY GOLD WALL ROAD CAMP GATE FORT HILL SPEAR TENT SHIELD LEGION ARROW RIVER TOWER BRIDGE CHARIOT SENATE TEMPLE FORUM")
private let cwPhrases = [
    "MEET AT DAWN", "HOLD THE BRIDGE", "SEND MORE GRAIN", "MARCH TO ROME", "CROSS THE RIVER",
    "GUARD THE GATE", "BRING THE HORSES", "WAIT FOR ME", "HIDE THE GOLD", "LIGHT THE FIRES",
    "ROME IS SAFE", "ATTACK AT NOON", "BUILD A ROAD", "FEED THE HORSES", "SAIL AT NIGHT",
    "STAY ON THE HILL", "THE EAGLE FLIES", "OPEN THE GATES", "COUNT THE SHIPS", "REST AT CAMP",
    "RAIN IS COMING", "BRING MORE BREAD", "WE WON THE RACE", "LOCK THE DOOR",
    "FIND THE SHIP", "MEET AT NOON", "HOLD THE HILL", "GUARD THE ROAD", "WATCH THE RIVER",
    "CLOSE THE GATES", "BRING THE SHIPS", "FEED THE TROOPS", "WAIT AT CAMP", "SAIL AT DAWN",
]
/// Long messages for the no-key frequency puzzles. Each has E as its single commonest letter
/// (checked by the self-check), so "line E up under the commonest code letter" always works.
private let cwLongMessages = [
    "THE ENEMY SLEEPS HERE", "SEND THE SEVENTH LEGION", "MEET ME BESIDE THE TREE",
    "THE FLEET RETURNS AT EVENING", "KEEP THE GEESE IN THE PEN", "THE ELEPHANTS NEED WATER",
    "SEVEN SHIPS ENTER THE BAY", "BEWARE THE STEEP HILL", "THE GENERAL NEEDS MORE BREAD",
    "DEFEND THE EASTERN GATE", "THE RIVER RISES EVERY EVENING", "KEEP THE EAGLE SECRET",
    "WE SEE THE ENEMY RETREAT", "THESE STREETS ARE EMPTY", "THE SENATE MEETS AT SEVEN",
    "LEAVE THE GREEN TENTS", "FEED THE SHEEP AT DAWN", "THE EMPEROR SEES EVERYTHING",
    "THREE GREEDY GEESE ESCAPED",
]

private enum CWMode { case decode, encode }
/// How the child answers: pick a choice, spell it on the keyboard, or set the wheel and press
/// the button (crack = no key, by frequency; setKey = Roman orders, found by reading the read-out).
private enum CWAnswer { case pick, spell, crack, setKey }

private struct CWChoice: Hashable { let text: String; let emoji: String? }

private struct CWPuzzle {
    let mode: CWMode
    let answerBy: CWAnswer
    let plain: String
    let shift: Int
    let told: Bool          // the key is given
    let live: Bool          // the read-out row follows the wheel
    let glow: Bool          // the wheel glows when the key is right
    let turnHint: Bool      // show "turn ↻ n"
    let choices: [CWChoice]
    let correct: Int

    var coded: String { caesar(plain, shift) }
    /// The letters on the tiles: the code to read, or (encoding) the word to write.
    var shown: String { mode == .decode ? coded : plain }
    var answer: String { mode == .decode ? plain : coded }
    /// What the keyboard must spell (letters only).
    var spellLetters: [Character] { answer.filter { $0 != " " }.map { $0 } }
    var pictured: Bool { choices.contains { $0.emoji != nil } }
    /// Answered by setting the wheel and pressing the button.
    var byWheel: Bool { answerBy == .crack || answerBy == .setKey }
}

// MARK: Generator

private enum CWGen {
    /// A puzzle of kind `k` (see the header) with `n` choices; `d` tunes word length and shift;
    /// `spell` answers on the keyboard instead of by choices.
    static func puzzle(kind k: Int, d: Double, n: Int, spell: Bool, avoid: String?) -> CWPuzzle {
        let words: [CWWord] = d < 1.8 ? cwPic3 : d < 3 ? cwPic3 + cwPic4 : cwPic4 + cwPic5
        switch k {
        case 0:
            // Augustus's shift of 1 first, then 2, then mostly Caesar's own 3.
            let shift = d < 1.7 ? 1 : d < 2.6 ? LudusDice.int(1...2) : [3, 3, 3, 1, 2].dicePick()!
            return decode(pool: words, shift: shift, told: true, live: true, glow: true, n: n, pics: true, hint: d < 3.5, spell: spell, avoid: avoid)
        case 1:
            return decode(pool: cwPic4 + cwPic5, shift: LudusDice.int(1...25), told: false, live: true, glow: true, n: n, pics: true, hint: false, spell: spell, avoid: avoid)
        case 2:
            // Roman orders: whole phrases, found by turning until the read-out makes words — then the
            // wheel itself is the answer ("Read it!"), so there's nothing to copy down.
            let ans = phrasePool.filter { $0.word != avoid }.dicePick()!
            return CWPuzzle(mode: .decode, answerBy: .setKey, plain: ans.word, shift: LudusDice.int(1...25), told: false,
                            live: true, glow: false, turnHint: false, choices: [], correct: 0)
        case 3:
            return encode(pool: cwPic4 + cwPic5, shift: LudusDice.int(4...12), n: max(3, n), spell: spell, avoid: avoid)
        case 4:
            return decode(pool: cwPic4 + cwPic5 + cwRoman, shift: LudusDice.int(4...22), told: true, live: false, glow: false, n: n, pics: false, hint: false, spell: spell, avoid: avoid)
        case 5:
            return LudusDice.coin()
                ? decode(pool: phrasePool, shift: LudusDice.int(2...24), told: true, live: false, glow: false, n: n, pics: false, hint: false, spell: true, avoid: avoid)
                : encode(pool: phrasePool, shift: LudusDice.int(2...24), n: n, spell: true, avoid: avoid)
        default:
            return crack(avoid: avoid)
        }
    }

    static let phrasePool = cwPhrases.map { CWWord(word: $0, emoji: nil) }

    /// Words in `pool` that could stand next to `w` as a choice: same letter pattern (so the code
    /// can't rule them out) and not a Caesar shift of it (that would be a second right answer).
    static func mates(of w: CWWord, in pool: [CWWord]) -> [CWWord] {
        let p = cwPattern(w.word)
        return pool.filter { $0.word != w.word && cwPattern($0.word) == p && !isShift(w.word, $0.word) }
    }

    /// Decode: the answer plus real-word distractors with the SAME letter pattern.
    static func decode(pool: [CWWord], shift: Int, told: Bool, live: Bool, glow: Bool, n: Int,
                       pics: Bool, hint: Bool, spell: Bool, avoid: String?) -> CWPuzzle {
        let fresh = pool.filter { $0.word != avoid }
        if spell {
            // Spelled answers never have the read-out: each letter is read off the wheel.
            let ans = fresh.dicePick()!
            return CWPuzzle(mode: .decode, answerBy: .spell, plain: ans.word, shift: shift, told: told, live: false, glow: glow,
                            turnHint: hint && told && shift <= 3, choices: [], correct: 0)
        }
        // Only answers with enough pattern-mates; fewer choices if the pool runs short.
        var want = n
        var candidates: [CWWord] = []
        while want > 2 {
            candidates = fresh.filter { mates(of: $0, in: pool).count >= want - 1 }
            if !candidates.isEmpty { break }
            want -= 1
        }
        if candidates.isEmpty { candidates = fresh.filter { mates(of: $0, in: pool).count >= 1 }; want = 2 }
        let ans = candidates.dicePick()!
        let picks = [ans] + mates(of: ans, in: pool).diceShuffled().prefix(want - 1)
        let choices = picks.map { CWChoice(text: $0.word, emoji: pics ? $0.emoji : nil) }.diceShuffled()
        return CWPuzzle(mode: .decode, answerBy: .pick, plain: ans.word, shift: shift, told: told, live: live, glow: glow,
                        turnHint: hint && told && shift <= 3, choices: choices,
                        correct: choices.firstIndex { $0.text == ans.word }!)
    }

    /// Encode: the right code plus the usual slips — one click off either way, or turned backwards
    /// (all shifts of the same word, so they share its pattern).
    static func encode(pool: [CWWord], shift: Int, n: Int, spell: Bool, avoid: String?) -> CWPuzzle {
        let ans = pool.filter { $0.word != avoid }.dicePick()!
        let right = caesar(ans.word, shift)
        if spell {
            return CWPuzzle(mode: .encode, answerBy: .spell, plain: ans.word, shift: shift, told: true, live: false, glow: false,
                            turnHint: false, choices: [], correct: 0)
        }
        var opts = [right]
        for k in [shift + 1, shift - 1, -shift, shift + 2, shift - 2] where opts.count < n {
            let s = caesar(ans.word, k)
            if !opts.contains(s) && s != ans.word { opts.append(s) }
        }
        let choices = opts.diceShuffled().map { CWChoice(text: $0, emoji: nil) }
        return CWPuzzle(mode: .encode, answerBy: .pick, plain: ans.word, shift: shift, told: true, live: false, glow: false,
                        turnHint: false, choices: choices, correct: choices.firstIndex { $0.text == right }!)
    }

    /// No key: a long message to crack by letter frequency (E is the commonest letter).
    static func crack(avoid: String?) -> CWPuzzle {
        let m = cwLongMessages.filter { $0 != avoid }.dicePick()!
        return CWPuzzle(mode: .decode, answerBy: .crack, plain: m, shift: LudusDice.int(3...23), told: false,
                        live: false, glow: false, turnHint: false, choices: [], correct: 0)
    }

    #if DEBUG
    /// Every puzzle has exactly one right answer; a decode's distractors can't be read from the
    /// code under ANY key and share the answer's letter pattern; an encode's right choice is the
    /// only one made with the given key; every frequency message has E as its single commonest letter.
    static func selfCheck() {
        var problems: [String] = [], count = 0
        for m in cwLongMessages {
            let t = cwTally(m)
            if t.first?.0 != "E" || (t.count > 1 && t[1].1 >= t[0].1) { problems.append("E not commonest: \(m)") }
        }
        for k in 0...6 {
            for spell in [false, true] {
                for _ in 0..<800 {
                    let d = Double.random(in: 1...11), n = Int.random(in: 2...4)
                    let p = puzzle(kind: k, d: d, n: n, spell: spell, avoid: nil); count += 1
                    var ok = p.shift % 26 != 0 && caesar(p.coded, -p.shift) == p.plain
                    if p.answerBy == .pick {
                        let texts = p.choices.map(\.text)
                        ok = ok && Set(texts).count == texts.count && texts[p.correct] == p.answer && texts.count >= 2
                            && texts.allSatisfy { cwPattern($0) == cwPattern(p.answer) }
                        switch p.mode {
                        case .decode: ok = ok && texts.indices.allSatisfy { $0 == p.correct || !isShift(p.coded, texts[$0]) }
                        case .encode: ok = ok && texts.indices.allSatisfy { $0 == p.correct || caesar(p.plain, p.shift) != texts[$0] }
                        }
                    }
                    if p.answerBy == .spell { ok = ok && !p.live }
                    if p.answerBy == .crack {
                        ok = ok && cwTally(p.coded).first?.0 == cwLetter(cwIndex("E")! + p.shift)
                    }
                    if !ok { problems.append("K\(k) \(p.plain) k\(p.shift) \(p.choices.map(\.text))") }
                }
            }
        }
        print("CW-SELFCHECK puzzles=\(count) problems=\(problems.count) \(problems.prefix(5))"); fflush(stdout)
    }
    #endif
}

// MARK: Model

@MainActor
private final class CaesarWheelModel: ArcadeModel {
    enum Stage: Equatable { case asking, right, wrong(Int) }

    @Published var puzzle = CWGen.puzzle(kind: 0, d: 1, n: 2, spell: false, avoid: nil)
    @Published var stage: Stage = .asking
    @Published var turn: Double = 0           // wheel position in clicks (unbounded; snaps to whole)
    @Published var lit: Int?                  // the tile last tapped
    @Published var read: Set<Int> = []        // tiles read through the wheel (no-read-out levels)
    @Published var typed: [Character] = []    // the keyboard answer so far
    @Published var puzzleNo = 0
    // The win: the read-out unscrambles letter by letter, a wax seal stamps, the scroll unrolls and
    // the legionary salutes.
    @Published var unscrambled = Int.max      // letters settled so far (the rest flicker); max = all
    @Published var sealed = false
    @Published var scroll = false
    @Published var salute = false
    /// The message board's frame in the shell's space (the view reports it), for the burst point.
    var tilesFrame: CGRect = .zero
    private var lastSaid = ""

    init() {
        super.init(key: GameID.caesarWheel.rawValue)
        #if DEBUG
        // ~11,000 puzzles: off the main thread, so the game (and the splash) aren't held up.
        if ProcessInfo.processInfo.environment["LUDUS_SELFCHECK"] != nil {
            DispatchQueue.global(qos: .utility).async { CWGen.selfCheck() }
        }
        #endif
    }

    /// About 75 s a level for a child: ~10 s a message at I → 30–60 s by VI: 4, then 3 from IV, 2 from VI (40–100 s).
    override func perLevel(_ level: Int) -> Int { level <= 3 ? 4 : (level <= 5 ? 3 : 2) }
    override func onBegin() { lastSaid = ""; next() }

    /// The key the wheel is set to now (0…25): the inner A sits under code letter `rot`.
    var rot: Int { ((Int(turn.rounded()) % 26) + 26) % 26 }
    var keyed: Bool { rot == puzzle.shift }

    /// What a tile's partner on the wheel is right now.
    func partner(of c: Character) -> Character {
        guard let i = cwIndex(c) else { return c }
        return cwLetter(puzzle.mode == .decode ? i - rot : i + rot)
    }

    func next() {
        let spell = chance(1, from: 4.6, to: 5.6)
        var kind: Int?
        #if DEBUG
        // LUDUS_CW_KIND=0…6: always that puzzle kind (captures).
        kind = Int(ProcessInfo.processInfo.environment["LUDUS_CW_KIND"] ?? "")
        #endif
        let made = CWGen.puzzle(kind: kind ?? tier([1, 3.5, 4.8, 5.8, 7, 8.5, 9.2]), d: d, n: rampInt(2, 4, to: 4.5),
                                spell: spell, avoid: puzzle.plain)
        // The new board replaces the old one outright — no cross-fade of the old message under the new.
        var t = Transaction(); t.disablesAnimations = true
        withTransaction(t) {
            puzzle = made
            stage = .asking
            lit = nil; read = []; typed = []
            unscrambled = .max; sealed = false; scroll = false; salute = false
            puzzleNo += 1
        }
        withAnimation(.spring(response: 0.5, dampingFraction: 0.8)) { turn = 0 }
        // The job is said once the new board is up (always early on; later only when it changes).
        forumAfter(self, 0.35, round: { $0.puzzleNo }) { m in
            let line = m.jobLine
            if line != m.lastSaid || m.d < 3 { m.lastSaid = line; LibraryVoice.say(line) }
        }
    }

    /// The job, as the messenger says it.
    var jobLine: String {
        let p = puzzle
        if p.answerBy == .crack {
            return "No key this time! E is usually the most common letter. Turn E under the commonest code letter, then crack it."
        }
        if p.answerBy == .setKey {
            return "Find the key! Turn until the bottom row makes words, then press read it."
        }
        if p.turnHint && p.shift == 1 && d < 2 { return "Tap the turn button once, then tap what it says!" }
        let answer = p.answerBy == .spell ? "spell it" : "tap what it says"
        switch p.mode {
        case .encode: return "Write \(p.plain.lowercased()) in code! Spell the code letters."
        case .decode:
            if p.told { return "Turn the wheel to the key, then \(answer)!" }
            return p.glow ? "Find the key! Turn until it glows, then \(answer)." : "Find the key! Turn until it makes words, then \(answer)."
        }
    }
    func sayJob() { LibraryVoice.say(jobLine) }

    // Wheel input — the drag, the ↺ ↻ buttons and the bot all come through here.
    func drag(to t: Double) {
        guard phase == .playing, stage == .asking else { return }
        let before = rot
        turn = t
        if rot != before { Haptics.tap(0.35); Sfx.play(.tick, volume: 0.6); clickedTo() }
    }
    func release() {
        withAnimation(.spring(response: 0.25, dampingFraction: 0.7)) { turn = turn.rounded() }
    }
    func step(_ d: Int) {
        guard phase == .playing, stage == .asking else { return }
        withAnimation(.spring(response: 0.3, dampingFraction: 0.65)) { turn = turn.rounded() + Double(d) }
        Haptics.tap(0.35); Sfx.play(.tick, volume: 0.6); clickedTo()
    }
    private func clickedTo() {
        if puzzle.glow && keyed { Haptics.success(); Sfx.play(.sparkle, volume: 0.6) }
    }

    func tapTile(_ i: Int) {
        guard phase == .playing, stage == .asking else { return }
        lit = i
        let c = Array(puzzle.shown)[i]
        if cwIndex(c) != nil { read.insert(i) }
        Haptics.light()
    }

    func choose(_ i: Int) {
        guard phase == .playing, stage == .asking, puzzle.answerBy == .pick else { return }
        i == puzzle.correct ? win() : lose(i)
    }

    // Keyboard.
    func type(_ c: Character) {
        guard phase == .playing, stage == .asking, puzzle.answerBy == .spell,
              typed.count < puzzle.spellLetters.count else { return }
        typed.append(c)
        Sfx.play(.pop, volume: 0.5); Haptics.light()
        if typed.count == puzzle.spellLetters.count {
            let n = puzzleNo
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.25) { [weak self] in
                guard let self, self.phase == .playing, self.puzzleNo == n, self.stage == .asking else { return }
                self.typed == self.puzzle.spellLetters ? self.win() : self.lose(-1)
            }
        }
    }
    func backspace() {
        guard phase == .playing, stage == .asking, !typed.isEmpty else { return }
        typed.removeLast()
        Haptics.light()
    }

    /// Frequency puzzles: the wheel is the answer.
    func crack() {
        guard phase == .playing, stage == .asking, puzzle.byWheel else { return }
        keyed ? win() : lose(-1)
    }

    private func win() {
        stage = .right
        if puzzle.byWheel { read = Set(Array(puzzle.shown).indices) }
        if tilesFrame.width > 0 { burst(at: CGPoint(x: tilesFrame.midX, y: tilesFrame.midY)) }
        hit(points: puzzle.answerBy == .crack ? 3 : puzzle.byWheel ? 2 : 1)
        LibraryVoice.say(puzzle.byWheel ? "Ave! It says: \(puzzle.plain.lowercased())." : "Ave!")
        // The read-out unscrambles one letter at a time, a tick each…
        let n = puzzle.shown.filter { cwIndex($0) != nil }.count
        let step = min(0.08, 0.9 / Double(max(1, n)))
        unscrambled = 0
        for k in 1...max(1, n) {
            after(Double(k) * step) { m in
                withAnimation(.spring(response: 0.22, dampingFraction: 0.5)) { m.unscrambled = k }
                Sfx.play(.tick, volume: 0.55)
            }
        }
        let done = Double(max(1, n)) * step
        // …then the wax seal stamps down, the scroll unrolls and the legionary salutes.
        after(done + 0.15) { m in
            withAnimation(.spring(response: 0.3, dampingFraction: 0.55)) { m.sealed = true }
            Sfx.play(.thud); Haptics.success()
        }
        after(done + 0.45) { m in
            withAnimation(.easeOut(duration: 0.5)) { m.scroll = true }
            withAnimation(.spring(response: 0.3, dampingFraction: 0.5)) { m.salute = true }
            Sfx.play(.sparkle, volume: 0.7)
        }
        after(max(puzzle.byWheel ? 3.2 : 1.7, done + 1.8)) { $0.next() }
    }

    private func lose(_ i: Int) {
        stage = .wrong(i)
        // Show the way: turn the wheel to the real key and read the whole thing out.
        withAnimation(.spring(response: 0.7, dampingFraction: 0.8)) { turn = nearestTurn(to: puzzle.shift) }
        read = Set(Array(puzzle.shown).indices)
        let last = miss(delay: 3.2)
        let said = puzzle.mode == .decode ? "It said: \(puzzle.plain.lowercased())." : "In code it's \(puzzle.coded.map(String.init).joined(separator: " "))."
        LibraryVoice.say(said)
        if !last { after(3.4) { $0.next() } }
    }

    /// The whole-click position for key `k` closest to where the wheel is.
    private func nearestTurn(to k: Int) -> Double {
        let base = Int(turn.rounded())
        let d = ((k - base) % 26 + 39) % 26 - 13
        return Double(base + d)
    }

    /// One decision per message, spent on ONE slip: a wrong key (then an answer read off it), a
    /// wrong choice, or a wrong letter typed at a random place. A told key is turned to in one go;
    /// an untold one is hunted for a click a tick (the bot can't see the shift any more than a child).
    private var botFor = -1, botGood = true, botKey = 0, botSlipAt = 0
    override func botAct(correct: Bool) {
        guard stage == .asking else { return }
        let p = puzzle
        if botFor != puzzleNo {
            botFor = puzzleNo; botGood = correct
            // A wrong key is the slip on wheel rounds; on pick rounds half the time; never on spelling.
            let wrongKey = !correct && (p.byWheel || (p.answerBy == .pick && LudusDice.botCoin()))
            botKey = wrongKey ? (1...25).filter { $0 != p.shift }.botPick()! : p.shift
            botSlipAt = LudusDice.botInt(0..<max(1, p.spellLetters.count))
        }
        if rot != botKey && (p.answerBy != .spell || typed.isEmpty) {
            if p.told {
                withAnimation(.spring(response: 0.6, dampingFraction: 0.8)) { drag(to: nearestTurn(to: botKey)) }
                release()
            } else {
                let gap = ((botKey - rot) % 26 + 39) % 26 - 13
                step(gap > 0 ? 1 : -1)
            }
            return
        }
        switch p.answerBy {
        case .pick:
            choose(botGood ? p.correct : p.choices.indices.filter { $0 != p.correct }.botPick()!)
        case .crack, .setKey:
            crack()
        case .spell:
            let want = p.spellLetters
            let k = typed.count
            guard k < want.count else { return }
            type(botGood || k != botSlipAt ? want[k] : cwAlphabet.filter { $0 != want[k] }.botPick()!)
        }
    }

    private func after(_ s: Double, _ f: @escaping (CaesarWheelModel) -> Void) {
        let n = puzzleNo
        DispatchQueue.main.asyncAfter(deadline: .now() + s) { [weak self] in
            guard let self, self.phase == .playing, self.puzzleNo == n else { return }
            f(self)
        }
    }
}

// MARK: View

struct CaesarWheelView: View {
    let onClose: () -> Void
    @StateObject private var model = CaesarWheelModel()

    var body: some View {
        ArcadeShell(model: model, spec: GameID.caesarWheel.spec!, accent: Lu.coral,
                    onClose: { LibraryVoice.stop(); onClose() },
                    backdrop: { CWTent() }) {
            VStack(spacing: 8) {
                HUDSpace(56)
                CWHeader(model: model)
                CWTiles(model: model)
                    .id(model.puzzleNo)
                    .transition(.identity)
                    .shellFrame { model.tilesFrame = $0 }
                    .overlay(alignment: .bottomTrailing) {
                        if model.sealed {
                            CWSeal().offset(x: 6, y: 14)
                                .transition(LudusMotion.reduced ? .opacity : .scale(scale: 2.6).combined(with: .opacity))
                        }
                    }
                GeometryReader { g in
                    // Under a keyboard the wheel has the least room: one size on every phone (not
                    // the screen's leftover), the turn buttons beside it rather than on its rim.
                    let d = min(g.size.width - 8, g.size.height, model.puzzle.answerBy == .spell ? 232 : .infinity)
                    ZStack {
                        CWWheel(model: model, size: d)
                            .frame(width: d, height: d)
                        CWTurnButtons(model: model, size: d, room: g.size.width)
                        if model.stage == .right {
                            CWScroll(text: model.puzzle.mode == .decode ? model.puzzle.plain : model.puzzle.coded,
                                     open: model.scroll, width: min(g.size.width - 16, 420))
                                .allowsHitTesting(false)
                        }
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                }
                Group {
                    switch model.puzzle.answerBy {
                    case .pick: CWChoices(model: model)
                    case .spell: CWKeyboard(model: model)
                    case .crack, .setKey: CWCrackPanel(model: model)
                    }
                }
                .id(model.puzzleNo)
                .transition(.identity)
            }
            .padding(.horizontal, 14).padding(.bottom, 8)
        }
        .onDisappear { LibraryVoice.stop() }
    }
}

/// The messenger, the job and the key.
private struct CWHeader: View {
    @ObservedObject var model: CaesarWheelModel

    var body: some View {
        let p = model.puzzle
        HStack(spacing: 8) {
            ForumPerson(mood: model.salute ? .happy : face, hat: .helmet, tunic: 0xa82820, skin: 0xe8b88e, size: 70, salute: model.salute)
                .scaleEffect(model.stage == .right && !LudusMotion.reduced ? 1.1 : 1)
                .animation(.spring(response: 0.3, dampingFraction: 0.4), value: model.stage)
            VStack(alignment: .leading, spacing: 2) {
                HStack(spacing: 6) {
                    // Right / wrong by shape too (✓ / ✗), not only the green / red title.
                    if model.stage == .right { AnswerMark(verdict: .right, size: 22) }
                    if case .wrong = model.stage { AnswerMark(verdict: .wrong, size: 22) }
                    Text(title).font(luFont(bigTitle ? 28 : 17, .heavy)).foregroundStyle(Color(hex: titleHex))
                        .lineLimit(2).minimumScaleFactor(0.7)
                }
                Text(sub).font(luFont(13, .bold)).foregroundStyle(Color(hex: 0x6a5a48))
                    .lineLimit(2).minimumScaleFactor(0.7)
            }
            .transaction { $0.animation = nil }      // words swap outright, never overprint
            Spacer(minLength: 4)
            if p.told {
                VStack(spacing: 1) {
                    Text("KEY").font(luFont(13, .heavy)).tracking(1.2).foregroundStyle(Color(hex: 0xf3d9a8))
                    Text("A→\(String(cwLetter(p.shift)))").font(luSerif(20, .black)).foregroundStyle(Color(hex: Lu.gold))
                    if p.turnHint {
                        Text("↻ \(p.shift)").font(luFont(13, .heavy)).foregroundStyle(Color(hex: Lu.mint))
                    }
                }
                .padding(.horizontal, 10).padding(.vertical, 4)
                .background(RoundedRectangle(cornerRadius: 12).fill(Color(hex: 0x7a2a1a))
                    .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color(hex: Lu.goldLine), lineWidth: 2)))
                .transaction { $0.animation = nil }
                .accessibilityElement(children: .ignore)
                .accessibilityLabel("Key: A becomes \(String(cwLetter(p.shift)))")
            }
            LibrarySpeakerButton(size: 38) { model.sayJob() }
        }
        .padding(.trailing, 8).padding(.vertical, 4)
        .frame(minHeight: 72)
        .background(RoundedRectangle(cornerRadius: 16).fill(Color(hex: 0xf3e3c0))
            .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(hex: Lu.goldLine), lineWidth: 2)))
        .shadow(color: .black.opacity(0.35), radius: 6, y: 3)
    }

    private var face: ForumPerson.Mood {
        switch model.stage {
        case .asking: return model.keyed && model.puzzle.glow ? .happy : .talk
        case .right: return .cheer
        case .wrong: return .oops
        }
    }
    private var titleHex: UInt {
        switch model.stage {
        case .asking: return Lu.inkDark
        case .right: return 0x2f6a2a
        case .wrong: return 0x9a3a1a
        }
    }
    /// Gradus I asks for one thing only, in big letters.
    private var bigTitle: Bool { model.puzzle.turnHint && model.puzzle.shift == 1 && model.d < 2 && model.stage == .asking }
    private var title: String {
        let p = model.puzzle
        switch model.stage {
        case .right: return p.byWheel ? "Cracked! It says…" : "Ave! You cracked it!"
        case .wrong:
            if p.byWheel { return "The key was A→\(cwLetter(p.shift))" }
            return p.mode == .decode ? "It said: \(p.plain)" : "In code: \(p.coded)"
        case .asking:
            if bigTitle { return "Tap ↻ once!" }
            if p.answerBy == .crack { return "No key! Crack it with E" }
            if p.mode == .encode { return "Write \(p.plain) in code!" }
            return p.told ? "Turn the wheel to the key!" : "Find the key! Turn till it's a word"
        }
    }
    private var sub: String {
        let p = model.puzzle
        if case .wrong = model.stage {
            if p.answerBy == .crack {
                let top = cwTally(p.coded).first?.0 ?? "?"
                return "\(top) is the commonest code letter, so E→\(top): a shift of \(p.shift)."
            }
            return "The key was A→\(cwLetter(p.shift)) — a shift of \(p.shift)."
        }
        if p.answerBy == .crack { return "E is usually the most common letter. Put E under the commonest code letter." }
        if p.answerBy == .setKey { return "Turn until the bottom row makes words, then press Read it!" }
        if p.told && p.live && p.shift == 1 { return "Emperor Augustus wrote B for A — a shift of 1!" }
        if p.told && p.live && p.shift == 3 { return "Julius Caesar wrote D for A — a shift of 3!" }
        if p.mode == .encode { return "Find each letter inside, read the code outside." }
        if !p.told { return p.glow ? "The wheel glows when the key is right." : "Turn until the bottom row makes sense." }
        return p.live ? "The real words read out under the code." : "Tap each code letter to read it."
    }
}

/// The message as letter tiles (tap one to light it and its partner on the wheel), and under
/// them what the wheel reads them as. Long messages wrap onto up to three lines.
private struct CWTiles: View {
    @ObservedObject var model: CaesarWheelModel

    /// Words packed into lines of at most `maxLine` characters, as (tile index, letter) runs.
    private var lines: [[(Int, Character)]] {
        let chars = Array(model.puzzle.shown)
        guard chars.count > 11 else { return [Array(chars.enumerated()).map { ($0.offset, $0.element) }] }
        var words: [[(Int, Character)]] = [[]]
        for (i, c) in chars.enumerated() { if c == " " { words.append([]) } else { words[words.count - 1].append((i, c)) } }
        // Two lines split where they come out most even; three if a line would pass 11.
        let total = chars.count
        let target = total > 22 ? (total + 2) / 3 : (total + 1) / 2
        var out: [[(Int, Character)]] = [[]]
        for w in words {
            let cur = out[out.count - 1]
            if !cur.isEmpty && cur.count + 1 + w.count > max(target, w.count) + 2 { out.append([]) }
            if !out[out.count - 1].isEmpty { out[out.count - 1].append((-1, " ")) }
            out[out.count - 1] += w
        }
        return out
    }

    var body: some View {
        let ls = lines
        GeometryReader { g in
            let longest = ls.map(\.count).max() ?? 1
            let cap: CGFloat = ls.count > 2 ? 30 : ls.count > 1 ? 34 : 46
            let w = min(cap, (g.size.width - CGFloat(longest - 1) * 4) / CGFloat(max(longest, 1)))
            VStack(spacing: ls.count > 2 ? 4 : 6) {
                ForEach(Array(ls.enumerated()), id: \.offset) { _, line in
                    HStack(spacing: 4) {
                        ForEach(Array(line.enumerated()), id: \.offset) { _, t in
                            if t.1 == " " {
                                Color.clear.frame(width: w * 0.5, height: 1)
                            } else {
                                tile(t.0, t.1, w)
                            }
                        }
                    }
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
        .padding(.horizontal, 10).padding(.vertical, 8)
        .frame(height: ls.count > 2 ? 206 : ls.count > 1 ? 168 : 112)
        .background(
            RoundedRectangle(cornerRadius: 14).fill(Color(hex: 0x3a2616))
                .overlay(RoundedRectangle(cornerRadius: 10).fill(LinearGradient(colors: [Color(hex: 0x5a4224), Color(hex: 0x4a3418)],
                                                                                 startPoint: .top, endPoint: .bottom)).padding(6))
                .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(hex: 0x8a5a34), lineWidth: 3))
                .shadow(color: .black.opacity(0.4), radius: 6, y: 3)
        )
    }

    private func tile(_ i: Int, _ c: Character, _ w: CGFloat) -> some View {
        let p = model.puzzle
        // Spelling: a tile shows its real letter only while it's lit, so each letter is read off
        // the wheel (tapping every tile can't turn the read-out back on).
        let showPartner: Bool = {
            if model.stage != .asking { return true }
            if p.answerBy == .spell { return model.lit == i }
            return p.live || model.read.contains(i)
        }()
        let order = Array(p.shown).prefix(i).filter { cwIndex($0) != nil }.count
        let settling = model.stage == .right && model.unscrambled != .max
        let scrambled = settling && order >= model.unscrambled
        let partner = scrambled ? cwLetter(Int(libHash(i * 31 + model.unscrambled, 7) * 26)) : model.partner(of: c)
        let pop = settling && order == model.unscrambled - 1
        let good = ((p.glow && model.keyed) || model.stage == .right) && !scrambled
        let lit = model.lit == i
        // Frequency puzzles: tapping a tile lights every copy of that code letter.
        let twin = p.answerBy == .crack && model.lit.map { Array(p.shown)[$0] == c } == true
        let codeHex: UInt = p.mode == .decode ? Lu.coral : 0xefe4cc
        return Button { model.tapTile(i) } label: {
            VStack(spacing: 3) {
                Text(String(c)).font(luSerif(w * 0.62, .black))
                    .foregroundStyle(Color(hex: p.mode == .decode ? Lu.ink : Lu.inkDark))
                    .frame(width: w, height: w * 1.05)
                    .background(RoundedRectangle(cornerRadius: 8).fill(Color(hex: codeHex)))
                    .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color(hex: lit || twin ? Lu.gold : Lu.line), lineWidth: lit || twin ? 3 : 1.5))
                Text(showPartner ? String(partner) : "?")
                    .font(luSerif(w * 0.6, .black))
                    .foregroundStyle(Color(hex: good ? Lu.mint : (showPartner ? Lu.gold : 0x8a6a44)))
                    .frame(width: w, height: w * 0.9)
                    .background(RoundedRectangle(cornerRadius: 8).stroke(Color(hex: good ? Lu.mint : 0x8a6a44), lineWidth: 1.5))
                    .scaleEffect(LudusMotion.reduced ? 1 : (pop ? 1.3 : (good ? 1.08 : 1)))
                    .opacity(scrambled ? 0.55 : 1)
            }
        }
        .buttonStyle(.plain)
        .accessibilityLabel("Code letter \(String(c))" + (showPartner && !scrambled ? ", reads \(String(partner))" : ""))
        .animation(.spring(response: 0.25, dampingFraction: 0.5), value: good)
    }
}

/// The keyboard answer: slots for each letter of the answer and a QWERTY board of stone keys.
private struct CWKeyboard: View {
    @ObservedObject var model: CaesarWheelModel
    private let rows = ["QWERTYUIOP", "ASDFGHJKL", "ZXCVBNM"]

    var body: some View {
        let p = model.puzzle
        let want = p.spellLetters
        let shownAnswer: [Character] = {
            if case .wrong = model.stage { return want }
            return model.typed
        }()
        VStack(spacing: 6) {
            // Slots, with word gaps.
            GeometryReader { g in
                let words = p.answer.split(separator: " ").map(\.count)
                let n = CGFloat(want.count) + CGFloat(max(0, words.count - 1)) * 0.5
                let w = min(30, (g.size.width - CGFloat(want.count + words.count) * 3) / max(1, n))
                HStack(spacing: 3) {
                    ForEach(Array(slotLayout(words).enumerated()), id: \.offset) { _, k in
                        if k < 0 {
                            Color.clear.frame(width: w * 0.5, height: 1)
                        } else {
                            let c: Character? = k < shownAnswer.count ? shownAnswer[k] : nil
                            // After a miss the mended letters are underlined as well as green.
                            Text(c.map(String.init) ?? "")
                                .underline(slotMended(k), color: Color(hex: 0x2f6a2a))
                                .font(luSerif(w * 0.7, .black))
                                .foregroundStyle(Color(hex: slotInk(k)))
                                .frame(width: w, height: w * 1.15)
                                .background(RoundedRectangle(cornerRadius: 6).fill(Color(hex: k == shownAnswer.count && model.stage == .asking ? 0xfff4d6 : 0xf3e3c0)))
                                .overlay(RoundedRectangle(cornerRadius: 6).stroke(Color(hex: Lu.goldLine), lineWidth: 1.5))
                        }
                    }
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            }
            .frame(height: 38)
            ForEach(Array(rows.enumerated()), id: \.offset) { r, row in
                HStack(spacing: 4) {
                    ForEach(Array(row), id: \.self) { c in
                        Button { model.type(c) } label: {
                            Text(String(c)).font(luSerif(19, .black)).foregroundStyle(Color(hex: Lu.inkDark))
                                .frame(maxWidth: .infinity, minHeight: 40)
                                .background(RoundedRectangle(cornerRadius: 8).fill(LinearGradient(colors: [Color(hex: 0xf6ecd4), Color(hex: 0xd9c9a2)], startPoint: .top, endPoint: .bottom)))
                                .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color(hex: 0x8a6a3a), lineWidth: 1.2))
                        }
                        .buttonStyle(.plain)
                    }
                    if r == 2 {
                        Button { model.backspace() } label: {
                            Image(systemName: "delete.left.fill").font(.system(size: 18, weight: .bold))
                                .foregroundStyle(Color(hex: Lu.ink))
                                .frame(width: 58, height: 40)
                                .background(RoundedRectangle(cornerRadius: 8).fill(Color(hex: 0x7a4a26)))
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel("Delete")
                    }
                }
                .padding(.horizontal, r == 1 ? 14 : 0)
            }
        }
        .padding(8)
        .background(RoundedRectangle(cornerRadius: 16).fill(Color(hex: 0x4a2a14).opacity(0.92))
            .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(hex: Lu.goldLine), lineWidth: 2)))
        .disabled(model.stage != .asking)
    }

    /// Slot indices with -1 for a word gap.
    private func slotLayout(_ words: [Int]) -> [Int] {
        var out: [Int] = [], k = 0
        for (i, n) in words.enumerated() {
            if i > 0 { out.append(-1) }
            for _ in 0..<n { out.append(k); k += 1 }
        }
        return out
    }

    private func slotMended(_ k: Int) -> Bool {
        guard case .wrong = model.stage else { return false }
        return !(k < model.typed.count && model.typed[k] == model.puzzle.spellLetters[k])
    }

    private func slotInk(_ k: Int) -> UInt {
        switch model.stage {
        case .asking: return Lu.inkDark
        case .right: return 0x2f6a2a
        case .wrong:
            return k < model.typed.count && model.typed[k] == model.puzzle.spellLetters[k] ? Lu.inkDark : 0x2f6a2a
        }
    }
}

/// Frequency puzzles: the commonest code letters counted, and the button that tries the wheel's key.
private struct CWCrackPanel: View {
    @ObservedObject var model: CaesarWheelModel

    var body: some View {
        let tally = Array(cwTally(model.puzzle.coded).prefix(4))
        let crack = model.puzzle.answerBy == .crack
        VStack(spacing: 8) {
            if crack { HStack(spacing: 8) {
                Text("COUNT").font(luFont(13, .heavy)).tracking(1).foregroundStyle(Color(hex: 0xf3d9a8))
                ForEach(Array(tally.enumerated()), id: \.offset) { _, t in
                    HStack(spacing: 2) {
                        Text(String(t.0)).font(luSerif(18, .black)).foregroundStyle(Color(hex: Lu.ink))
                        Text("×\(t.1)").font(luFont(13, .heavy)).foregroundStyle(Color(hex: Lu.gold))
                    }
                    .padding(.horizontal, 8).padding(.vertical, 3)
                    .background(Capsule().fill(Color(hex: Lu.coral).opacity(0.85)))
                }
            } }
            Button { model.crack() } label: {
                HStack(spacing: 8) {
                    Text(crack ? "🔓" : "📜").font(.system(size: 24))
                    Text("\(crack ? "Crack it" : "Read it") with A→\(String(cwLetter(model.rot)))").font(luSerif(20, .black)).foregroundStyle(Color(hex: 0x3a2708))
                        .transaction { $0.animation = nil }
                }
                .frame(maxWidth: .infinity, minHeight: 56)
                .background(RoundedRectangle(cornerRadius: 16)
                    .fill(LinearGradient(colors: [Color(hex: Lu.gold), Color(hex: Lu.tangerine)], startPoint: .top, endPoint: .bottom))
                    .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(hex: 0xb96b1e), lineWidth: 2)))
            }
            .buttonStyle(.plain)
            .disabled(model.stage != .asking)
        }
        .padding(8)
        .background(RoundedRectangle(cornerRadius: 16).fill(Color(hex: 0x4a2a14).opacity(0.92))
            .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(hex: Lu.goldLine), lineWidth: 2)))
    }
}

/// The cipher wheel: the fixed outer ring holds the CODE letters, the inner disc (dragged round)
/// the REAL letters. Letters stay upright; the inner A carries a red dot — its spot is the key.
private struct CWWheel: View {
    @ObservedObject var model: CaesarWheelModel
    let size: CGFloat
    @State private var dragStart: (turn: Double, angle: Double, acc: Double)?

    private let step = 2 * Double.pi / 26

    var body: some View {
        let r = size / 2
        let t = model.turn
        let p = model.puzzle
        let glowing = (p.glow && model.keyed) || model.stage == .right
        let litAngle: Double? = model.lit.flatMap { i -> Double? in
            let c = Array(p.shown)[i]
            guard let idx = cwIndex(c) else { return nil }
            // decode: the code letter is on the outer ring; encode: the real letter is inside.
            return p.mode == .decode ? Double(idx) * step : (Double(idx) + t) * step
        }
        ZStack {
            // Outer ring (code).
            Circle().fill(LinearGradient(colors: [Color(hex: 0x5a2a2a), Color(hex: 0x3a1a24)], startPoint: .top, endPoint: .bottom))
            Circle().stroke(Color(hex: glowing ? Lu.mint : Lu.goldLine), lineWidth: glowing ? 6 : 3)
                .shadow(color: glowing ? Color(hex: Lu.mint) : .clear, radius: glowing ? 10 : 0)
            // Inner disc (real letters).
            Circle().fill(RadialGradient(colors: [Color(hex: 0xf8e7b0), Color(hex: 0xd9b25a)], center: .center,
                                         startRadius: 0, endRadius: r * 0.78))
                .frame(width: r * 1.56, height: r * 1.56)
            Circle().stroke(Color(hex: 0x9c7b33), lineWidth: 2).frame(width: r * 1.56, height: r * 1.56)
            // Key window: the inner A and the code letter over it.
            pill(angle: (t.rounded()) * step, r: r, hex: Lu.gold, width: 4)
            if let a = litAngle { pill(angle: a, r: r, hex: Lu.mint, width: 5) }
            ForEach(0..<26, id: \.self) { i in
                let a = Double(i) * step
                Text(String(cwAlphabet[i])).font(luSerif(r * 0.13, .black))
                    .foregroundStyle(Color(hex: 0xffb39a))
                    .position(pt(a, r * 0.89, r))
            }
            ForEach(0..<26, id: \.self) { j in
                let a = (Double(j) + t) * step
                ZStack {
                    if j == 0 { Circle().fill(Color(hex: Lu.coral)).frame(width: r * 0.06).offset(y: -r * 0.085) }
                    Text(String(cwAlphabet[j])).font(luSerif(r * 0.12, .black))
                        .foregroundStyle(Color(hex: Lu.inkDark))
                }
                .position(pt(a, r * 0.66, r))
            }
            // Hub.
            Circle().fill(RadialGradient(colors: [Color(hex: 0x6a3a1e), Color(hex: 0x3a1e0e)], center: .center, startRadius: 0, endRadius: r * 0.31))
                .frame(width: r * 0.62, height: r * 0.62)
                .overlay(Circle().stroke(Color(hex: Lu.goldLine), lineWidth: 2))
            VStack(spacing: 0) {
                Text("A→\(String(cwLetter(model.rot)))").font(luSerif(r * 0.15, .black))
                    .foregroundStyle(Color(hex: glowing ? Lu.mint : Lu.gold))
                Text(glowing ? "✨" : "🏛️").font(.system(size: r * 0.11))
            }
        }
        .frame(width: size, height: size)
        .contentShape(Circle())
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Cipher wheel")
        .accessibilityValue("A becomes \(String(cwLetter(model.rot)))" + (glowing ? ", glowing: the key is right" : ""))
        .accessibilityAdjustableAction { dir in model.step(dir == .increment ? 1 : -1) }
        .gesture(DragGesture(minimumDistance: 2)
            .onChanged { v in
                let a = atan2(v.location.y - r, v.location.x - r)
                if dragStart == nil { dragStart = (model.turn, a, 0) }
                guard var s = dragStart else { return }
                var d = a - s.angle
                while d > .pi { d -= 2 * .pi }
                while d < -.pi { d += 2 * .pi }
                s.acc += d; s.angle = a; dragStart = s
                model.drag(to: s.turn + s.acc / step)
            }
            .onEnded { _ in dragStart = nil; model.release() })
    }

    /// Point at clockwise-from-top angle `a`, radius `rad`, about the centre (r, r).
    private func pt(_ a: Double, _ rad: CGFloat, _ r: CGFloat) -> CGPoint {
        CGPoint(x: r + rad * CGFloat(sin(a)), y: r - rad * CGFloat(cos(a)))
    }

    /// A capsule spanning both rings at angle `a` (pairs a code letter with its real letter).
    private func pill(angle a: Double, r: CGFloat, hex: UInt, width: CGFloat) -> some View {
        Capsule().stroke(Color(hex: hex), lineWidth: width)
            .frame(width: r * 0.2, height: r * 0.44)
            .rotationEffect(.radians(a))
            .position(pt(a, r * 0.775, r))
    }
}

/// Big ↺ ↻ buttons in the wheel's lower corners (one click each).
private struct CWTurnButtons: View {
    @ObservedObject var model: CaesarWheelModel
    let size: CGFloat
    let room: CGFloat
    var body: some View {
        VStack {
            Spacer()
            HStack {
                button("arrow.counterclockwise", -1)
                Spacer()
                button("arrow.clockwise", 1)
            }
        }
        .frame(width: min(room, size + 136), height: size)
    }
    private func button(_ icon: String, _ d: Int) -> some View {
        let hint = model.puzzle.turnHint && d == 1 && !model.keyed && model.stage == .asking
        return Button { model.step(d) } label: {
            Image(systemName: icon).font(.system(size: 24, weight: .heavy))
                .foregroundStyle(Color(hex: hint ? Lu.inkDark : 0xfdf0d0))
                .frame(width: 64, height: 64)
                .background(Circle().fill(hint ? AnyShapeStyle(Color(hex: Lu.mint))
                                               : AnyShapeStyle(LinearGradient(colors: [Color(hex: 0xc08a4a), Color(hex: 0x7a4a22)],
                                                                              startPoint: .top, endPoint: .bottom)))
                    .overlay(Circle().stroke(Color(hex: 0x4a2c16), lineWidth: 2.5)))
                .shadow(color: .black.opacity(0.35), radius: 4, y: 3)
        }
        .buttonStyle(.plain)
        .accessibilityLabel(d < 0 ? "Turn the wheel back" : "Turn the wheel on")
        .animation(.easeOut(duration: 0.2), value: hint)
    }
}

/// The answer buttons: pictures (with the word) early on, then words, phrases or codes.
private struct CWChoices: View {
    @ObservedObject var model: CaesarWheelModel

    var body: some View {
        let p = model.puzzle
        let cols = p.pictured ? p.choices.count : 2
        LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 10), count: cols), spacing: 10) {
            ForEach(Array(p.choices.enumerated()), id: \.offset) { i, c in
                Button { model.choose(i) } label: { label(i, c) }
                    .buttonStyle(.plain)
                    .accessibilityLabel(c.text)
                    .accessibilityValue(verdict(i)?.spoken ?? "")
            }
        }
    }

    private func verdict(_ i: Int) -> AnswerVerdict? {
        switch model.stage {
        case .asking: return nil
        case .right: return i == model.puzzle.correct ? .right : nil
        case .wrong(let w): return i == model.puzzle.correct ? .right : (i == w ? .wrong : nil)
        }
    }

    private func label(_ i: Int, _ c: CWChoice) -> some View {
        let p = model.puzzle
        let fill: UInt = {
            switch model.stage {
            case .asking: return 0xf3e3c0
            case .right: return i == p.correct ? Lu.mint : 0xf3e3c0
            case .wrong(let w): return i == p.correct ? Lu.mint : (i == w ? Lu.coral : 0xf3e3c0)
            }
        }()
        let dark = true
        return VStack(spacing: 2) {
            if let e = c.emoji { Text(e).font(.system(size: 44)) }
            Text(c.text).font(luSerif(c.emoji != nil ? 17 : 16, .black)).tracking(1)
                .foregroundStyle(Color(hex: dark ? Lu.inkDark : Lu.ink))
                .lineLimit(2).minimumScaleFactor(0.7).multilineTextAlignment(.center)
        }
        .padding(.horizontal, 6)
        .frame(maxWidth: .infinity, minHeight: c.emoji != nil ? 96 : 58)
        .background(RoundedRectangle(cornerRadius: 16).fill(Color(hex: fill))
            .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(hex: Lu.goldLine), lineWidth: 2)))
        .shadow(color: .black.opacity(0.3), radius: 4, y: 3)
        .answerMark(verdict(i), size: 26)
        .scaleEffect(model.stage != .asking && i == p.correct && !LudusMotion.reduced ? 1.05 : 1)
        .animation(.spring(response: 0.3, dampingFraction: 0.5), value: model.stage)
    }
}

/// The wax seal stamped on a cracked message.
private struct CWSeal: View {
    var body: some View {
        ZStack {
            Circle().fill(RadialGradient(colors: [Color(hex: 0xd8473a), Color(hex: 0x8e1f17)], center: .center, startRadius: 2, endRadius: 34))
                .frame(width: 64, height: 64)
            Circle().stroke(Color(hex: 0x6e140e), lineWidth: 2.5).frame(width: 48, height: 48)
            Text("SPQR").font(luSerif(13, .black)).foregroundStyle(Color(hex: 0xffd9c9))
        }
        .rotationEffect(.degrees(-14))
        .shadow(color: .black.opacity(0.45), radius: 4, y: 3)
        .allowsHitTesting(false)
    }
}

/// The cracked message written out on a scroll that unrolls from the middle.
private struct CWScroll: View {
    let text: String
    let open: Bool
    let width: CGFloat

    var body: some View {
        let k: CGFloat = open ? 1 : 0.06
        let body = width - 40
        ZStack {
            RoundedRectangle(cornerRadius: 6)
                .fill(LinearGradient(colors: [Color(hex: 0xf8ecd0), Color(hex: 0xe6d0a0)], startPoint: .top, endPoint: .bottom))
                .overlay(RoundedRectangle(cornerRadius: 6).stroke(Color(hex: 0x9c7b33), lineWidth: 2))
                .overlay(
                    VStack(spacing: 4) {
                        Text("AVE!").font(luFont(13, .heavy)).tracking(2).foregroundStyle(Color(hex: 0x9a3a1a))
                        Text(text).font(luSerif(28, .black)).foregroundStyle(Color(hex: Lu.inkDark))
                            .multilineTextAlignment(.center).lineLimit(3).minimumScaleFactor(0.6)
                    }
                    .padding(.horizontal, 18)
                    .opacity(open ? 1 : 0)
                )
                .frame(width: body * k, height: 118)
            ForEach([-1.0, 1.0], id: \.self) { side in
                Capsule()
                    .fill(LinearGradient(colors: [Color(hex: 0xb07a3a), Color(hex: 0x6a3e16), Color(hex: 0xb07a3a)], startPoint: .leading, endPoint: .trailing))
                    .frame(width: 20, height: 138)
                    .overlay(Capsule().stroke(Color(hex: 0x4a2a0e), lineWidth: 1.5))
                    .offset(x: CGFloat(side) * (body * k / 2 + 8))
            }
        }
        .shadow(color: .black.opacity(0.45), radius: 8, y: 4)
    }
}

/// Caesar's command tent at night: striped canvas walls, a hanging lamp's warm glow, a map table.
private struct CWTent: View {
    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            ZStack {
                Color(hex: 0x3a1a14)
                // Canvas stripes, falling from the ridge.
                HStack(spacing: 0) {
                    ForEach(0..<8, id: \.self) { i in
                        Rectangle().fill(Color(hex: i.isMultiple(of: 2) ? 0x8a2a1e : 0xb89a6a))
                    }
                }
                .opacity(0.85)
                // Tent folds: darker toward the edges.
                LinearGradient(colors: [.black.opacity(0.55), .clear, .clear, .black.opacity(0.55)], startPoint: .leading, endPoint: .trailing)
                // The ridge pole and drape.
                ForumTriangle().fill(Color(hex: 0x2a120c)).frame(width: w * 1.3, height: h * 0.12).rotationEffect(.degrees(180))
                    .position(x: w / 2, y: h * 0.04)
                // Lamp glow.
                RadialGradient(colors: [Color(hex: 0xffc46a).opacity(0.55), .clear], center: UnitPoint(x: 0.5, y: 0.42),
                               startRadius: 0, endRadius: w * 0.9)
                // A map table along the bottom.
                Rectangle().fill(LinearGradient(colors: [Color(hex: 0x7a4a26), Color(hex: 0x4a2a14)], startPoint: .top, endPoint: .bottom))
                    .frame(height: h * 0.2).position(x: w / 2, y: h * 0.9)
                Rectangle().fill(Color(hex: 0x9a6a3a)).frame(height: 4).position(x: w / 2, y: h * 0.8)
            }
        }
    }
}
