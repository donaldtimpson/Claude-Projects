import Foundation

// Every random choice the drills make (numbers, options, shuffle bags, Learn's schedule)
// goes through here. Normally that is just the system generator.
//
// Debug builds can fix a seed (launch environment LYCEUM_SEED=<n>, the Android debug
// build's `--es seed <n>`): each drill session then restarts the same SplitMix64 stream,
// with the same integer, shuffle and pick algorithms as the Android app's DrillRandom.kt,
// so a given drill shows the same problems on both platforms — what side-by-side
// comparison needs. Release builds never read the seed.
enum DrillRandom {
    private static let lock = NSLock()
    private static var state: UInt64 = 0
    /// Set from the launch environment in debug builds; nil (system random) otherwise.
    static var seed: UInt64? = {
        #if DEBUG
        if let s = ProcessInfo.processInfo.environment["LYCEUM_SEED"], let v = UInt64(s) { return v }
        #endif
        return nil
    }()

    static var isSeeded: Bool { seed != nil }

    /// Call when a drill session starts. With a fixed seed, restarts the stream and empties
    /// every shuffle bag, so the session plays the same on every device; otherwise a no-op.
    static func beginSession() {
        guard seed != nil else { return }
        restartStream()
        DrillCatalog.resetAllBags()
    }

    /// Restart the seeded stream (no bag reset) — beginSession's first half, and the unit tests'.
    static func restartStream() {
        guard let seed else { return }
        lock.withLock { state = seed }
    }

    // SplitMix64 (Steele et al.) — matched bit for bit by the Kotlin port.
    private static func next() -> UInt64 {
        lock.withLock {
            state &+= 0x9E37_79B9_7F4A_7C15
            var z = state
            z = (z ^ (z >> 30)) &* 0xBF58_476D_1CE4_E5B9
            z = (z ^ (z >> 27)) &* 0x94D0_49BB_1331_11EB
            return z ^ (z >> 31)
        }
    }

    static func int(in r: ClosedRange<Int>) -> Int {
        guard seed != nil else { return Int.random(in: r) }
        let span = UInt64(r.upperBound - r.lowerBound + 1)
        return r.lowerBound + Int(next() % span)
    }

    static func int(in r: Range<Int>) -> Int { int(in: r.lowerBound...(r.upperBound - 1)) }

    static func bool() -> Bool {
        guard seed != nil else { return Bool.random() }
        return int(in: 0...1) == 1
    }

    static func element<T>(_ a: [T]) -> T? {
        guard seed != nil else { return a.randomElement() }
        return a.isEmpty ? nil : a[int(in: 0...(a.count - 1))]
    }

    static func element(_ r: ClosedRange<Int>) -> Int { int(in: r) }

    /// Fisher–Yates from the end, one draw per position (same order as Kotlin).
    static func shuffled<T>(_ a: [T]) -> [T] {
        guard seed != nil else { return a.shuffled() }
        var out = a
        var i = out.count - 1
        while i > 0 {
            let j = int(in: 0...i)
            out.swapAt(i, j)
            i -= 1
        }
        return out
    }
}

extension Array {
    /// `shuffled()` through DrillRandom (seedable in debug builds).
    func drillShuffled() -> [Element] { DrillRandom.shuffled(self) }
    /// `randomElement()` through DrillRandom (seedable in debug builds).
    func drillRandomElement() -> Element? { DrillRandom.element(self) }
}
