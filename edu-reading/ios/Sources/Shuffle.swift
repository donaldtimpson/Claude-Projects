import Foundation

/// Shuffles inside each group but never across them.
///
/// A fixed order gets memorised: a child starts reciting from position rather than
/// reading the card, so decks reshuffle each time they are opened. But the phonics
/// levels — CVC before digraphs before blends before silent e — are the teaching,
/// and shuffling across them would hand a beginner "strength" on card three.
/// Grouping keeps the progression and randomises everything inside it.
func shuffledWithin<T>(_ items: [T], key: String, by group: (T) -> Int) -> [T] {
    Dictionary(grouping: items, by: group)
        .sorted { $0.key < $1.key }
        .flatMap { $0.value.dealt("\(key).\($0.key)") }
}

/// Every deal in the app — a deck's order, a game's question and its decoys, the
/// stickers on offer — goes through `dealt` / `dealtElement` / `Dice.int`. Normally
/// that is just `shuffled()` / `randomElement()` / `Int.random`.
///
/// DEBUG `-fixeddeal` swaps in a seeded generator keyed by what is being dealt and
/// how many times it has been dealt before, written identically in the Android port
/// (core/Shuffle.kt). Same key, same list → same order on both, whatever else the
/// app did first, so screenshots of the two platforms show the same cards.
enum Dice {
    #if DEBUG
    static let fixed = ProcessInfo.processInfo.arguments.contains("-fixeddeal")
    #else
    static let fixed = false
    #endif
    private static var counts: [String: Int] = [:]

    /// SplitMix64, seeded with FNV-1a of "key#n".
    struct Gen {
        var state: UInt64
        mutating func next() -> UInt64 {
            state &+= 0x9E37_79B9_7F4A_7C15
            var z = state
            z = (z ^ (z >> 30)) &* 0xBF58_476D_1CE4_E5B9
            z = (z ^ (z >> 27)) &* 0x94D0_49BB_1331_11EB
            return z ^ (z >> 31)
        }
        mutating func below(_ n: Int) -> Int { Int(next() % UInt64(n)) }
    }

    static func gen(_ key: String) -> Gen {
        let n = counts[key, default: 0]
        counts[key] = n + 1
        var h: UInt64 = 0xCBF2_9CE4_8422_2325
        for b in "\(key)#\(n)".utf8 { h ^= UInt64(b); h = h &* 0x0000_0100_0000_01B3 }
        return Gen(state: h)
    }

    /// The same generator, but always the first draw for the key and never counted:
    /// for a pick made where a view may be built many times (SwiftUI runs a view's
    /// init on every parent update), so the fixed deal doesn't depend on how often.
    static func first(_ key: String) -> Gen {
        var h: UInt64 = 0xCBF2_9CE4_8422_2325
        for b in "\(key)#0".utf8 { h ^= UInt64(b); h = h &* 0x0000_0100_0000_01B3 }
        return Gen(state: h)
    }

    /// `int` that does not count (see `first`).
    static func pickInt(in r: ClosedRange<Int>, _ key: String) -> Int {
        guard fixed else { return Int.random(in: r) }
        var g = first(key)
        return r.lowerBound + g.below(r.count)
    }

    static func int(in r: ClosedRange<Int>, _ key: String) -> Int {
        guard fixed else { return Int.random(in: r) }
        var g = gen(key)
        return r.lowerBound + g.below(r.count)
    }
}

extension Array {
    func dealt(_ key: String) -> [Element] {
        guard Dice.fixed else { return shuffled() }
        var g = Dice.gen(key)
        var a = self
        var i = a.count - 1
        while i > 0 { a.swapAt(i, g.below(i + 1)); i -= 1 }
        return a
    }

    /// `dealtElement` that does not count (see `Dice.first`).
    func pickedElement(_ key: String) -> Element? {
        guard Dice.fixed else { return randomElement() }
        guard !isEmpty else { return nil }
        var g = Dice.first(key)
        return self[g.below(count)]
    }

    func dealtElement(_ key: String) -> Element? {
        guard Dice.fixed else { return randomElement() }
        guard !isEmpty else { return nil }
        var g = Dice.gen(key)
        return self[g.below(count)]
    }
}
