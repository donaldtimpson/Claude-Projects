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
    static var seeded: Bool { state != nil }
    private static func next() -> UInt64 {
        state = state! &+ 0x9E3779B97F4A7C15
        var z = state!
        z = (z ^ (z >> 30)) &* 0xBF58476D1CE4E5B9
        z = (z ^ (z >> 27)) &* 0x94D049BB133111EB
        return z ^ (z >> 31)
    }
    /// An index in 0..<n.
    static func below(_ n: Int) -> Int { seeded ? Int(next() % UInt64(max(1, n))) : Int.random(in: 0..<max(1, n)) }
    static func int(_ r: ClosedRange<Int>) -> Int { r.lowerBound + below(r.count) }
    static func int(_ r: Range<Int>) -> Int { r.lowerBound + below(r.count) }
    static func coin() -> Bool { below(2) == 1 }
    static func unit() -> Double { seeded ? Double(next() >> 11) / 9007199254740992.0 : Double.random(in: 0..<1) }
    static func double(_ r: ClosedRange<Double>) -> Double { r.lowerBound + unit() * (r.upperBound - r.lowerBound) }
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
}
