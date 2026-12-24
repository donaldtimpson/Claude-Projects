import Foundation

/// The few random picks a game makes for its content go through here. In a release build (and in
/// a debug build without the hook) this is plain system randomness. DEBUG `LUDUS_SEED=n` makes
/// them a fixed SplitMix64 sequence — the same on Android (core/LudusDice.kt) — so a side-by-side
/// capture shows the same words, prices and pictures on both platforms.
enum LudusDice {
    private static var state: UInt64? = {
        #if DEBUG
        if let s = UInt64(ProcessInfo.processInfo.environment["LUDUS_SEED"] ?? "") { return s }
        #endif
        return nil
    }()
    static var seeded: Bool { state != nil && Thread.current.threadDictionary[quietKey] == nil }
    private static let quietKey = "LudusDice.quiet"
    /// Runs `f` on plain system randomness (this thread only): the self-checks sample hundreds of
    /// rounds, and on the seeded sequence they would use up a different count on each platform.
    @discardableResult static func quietly<T>(_ f: () throws -> T) rethrows -> T {
        let d = Thread.current.threadDictionary
        let was = d[quietKey]
        d[quietKey] = true
        defer { d[quietKey] = was }
        return try f()
    }
    private static func next() -> UInt64 {
        state = state! &+ 0x9E3779B97F4A7C15
        var z = state!
        z = (z ^ (z >> 30)) &* 0xBF58476D1CE4E5B9
        z = (z ^ (z >> 27)) &* 0x94D049BB133111EB
        return z ^ (z >> 31)
    }
    /// An index in 0..<n.
    static func below(_ n: Int) -> Int {
        guard seeded else { return Int.random(in: 0..<max(1, n)) }
        let v = Int(next() % UInt64(max(1, n)))
        #if DEBUG
        if logging { count += 1; print("[Dice] #\(count) below(\(n))=\(v)") }
        #endif
        return v
    }
    #if DEBUG
    /// DEBUG `LUDUS_DICE_LOG=1` (with LUDUS_SEED): every draw on the console, numbered, to find where
    /// the two platforms' sequences part.
    private static let logging = ProcessInfo.processInfo.environment["LUDUS_DICE_LOG"] != nil
    private static var count = 0
    #endif
    static func int(_ r: ClosedRange<Int>) -> Int { r.lowerBound + below(r.count) }
    static func int(_ r: Range<Int>) -> Int { r.lowerBound + below(r.count) }
    static func coin() -> Bool { below(2) == 1 }
    static func unit() -> Double {
        guard seeded else { return Double.random(in: 0..<1) }
        let v = Double(next() >> 11) / 9007199254740992.0
        #if DEBUG
        if logging { count += 1; print("[Dice] #\(count) unit=\(String(format: "%.4f", v))") }
        #endif
        return v
    }
    static func double(_ r: ClosedRange<Double>) -> Double { r.lowerBound + unit() * (r.upperBound - r.lowerBound) }

    // The bots' choices (LUDUS_BOT: where it slips, which wrong answer, its aim) come from a second
    // sequence of the same seed, so a seeded miss shows the same wrong answer on both platforms
    // while the content sequence above never depends on how many moves a bot made.
    private static var botState: UInt64? = state.map { $0 ^ 0xB07_5EED }
    private static func botNext() -> UInt64 {
        botState = botState! &+ 0x9E3779B97F4A7C15
        var z = botState!
        z = (z ^ (z >> 30)) &* 0xBF58476D1CE4E5B9
        z = (z ^ (z >> 27)) &* 0x94D049BB133111EB
        return z ^ (z >> 31)
    }
    static func botBelow(_ n: Int) -> Int { botState == nil ? Int.random(in: 0..<max(1, n)) : Int(botNext() % UInt64(max(1, n))) }
    static func botInt(_ r: ClosedRange<Int>) -> Int { r.lowerBound + botBelow(r.count) }
    static func botInt(_ r: Range<Int>) -> Int { r.lowerBound + botBelow(r.count) }
    static func botCoin() -> Bool { botBelow(2) == 1 }
    static func botUnit() -> Double { botState == nil ? Double.random(in: 0..<1) : Double(botNext() >> 11) / 9007199254740992.0 }
    static func botDouble(_ r: ClosedRange<Double>) -> Double { r.lowerBound + botUnit() * (r.upperBound - r.lowerBound) }

    // Times Table Ninja's launches (value, skin, arc of each fruit) come from a third sequence of
    // the same seed, so a seeded run throws the same fruit in the same order on both platforms
    // (when each is thrown still follows the frame clock). Unseeded: plain system randomness.
    private static var spawnState: UInt64? = {
        #if DEBUG
        if let s = UInt64(ProcessInfo.processInfo.environment["LUDUS_SEED"] ?? "") { return s ^ 0x5BA3_F00D }
        #endif
        return nil
    }()
    private static func spawnNext() -> UInt64 {
        spawnState = spawnState! &+ 0x9E3779B97F4A7C15
        var z = spawnState!
        z = (z ^ (z >> 30)) &* 0xBF58476D1CE4E5B9
        z = (z ^ (z >> 27)) &* 0x94D049BB133111EB
        return z ^ (z >> 31)
    }
    static func spawnUnit() -> Double { spawnState == nil ? Double.random(in: 0..<1) : Double(spawnNext() >> 11) / 9007199254740992.0 }
    static func spawnBelow(_ n: Int) -> Int { spawnState == nil ? Int.random(in: 0..<max(1, n)) : Int(spawnNext() % UInt64(max(1, n))) }
}

extension Collection {
    /// `randomElement()`, through LudusDice.
    func dicePick() -> Element? { isEmpty ? nil : self[index(startIndex, offsetBy: LudusDice.below(count))] }
    /// `shuffled()`, through LudusDice (Fisher–Yates from the end, as on Android).
    func diceShuffled() -> [Element] {
        var a = Array(self)
        guard a.count > 1 else { return a }
        for i in stride(from: a.count - 1, to: 0, by: -1) { a.swapAt(i, LudusDice.below(i + 1)) }
        return a
    }
    /// `randomElement()` for a bot's move (the bot sequence).
    func botPick() -> Element? { isEmpty ? nil : self[index(startIndex, offsetBy: LudusDice.botBelow(count))] }
    /// `shuffled()` for a bot's move (the bot sequence).
    func botShuffled() -> [Element] {
        var a = Array(self)
        guard a.count > 1 else { return a }
        for i in stride(from: a.count - 1, to: 0, by: -1) { a.swapAt(i, LudusDice.botBelow(i + 1)) }
        return a
    }
}
