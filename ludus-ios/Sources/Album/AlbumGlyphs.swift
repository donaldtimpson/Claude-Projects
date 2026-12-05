import SwiftUI

// MARK: - The album on the home bar: its glyph, its "something's ready" dot, and the laurel count's wreath

extension Album {
    /// Something in the album is ready for the child: a grey card they can answer now, a tarnished card,
    /// or a stall card they can afford. (Drives the gold dot on the home bar's album corner.)
    static var homeBadge: Bool {
        // The home view asks on every redraw: decode the album only when the save, the bank, the
        // run count or the hour changed.
        let d = LudusStore.defaults
        let key = "\(ObjectIdentifier(d).hashValue)|\(d.data(forKey: saveKey)?.hashValue ?? 0)|\(LudusStore.denarii)|\(runs)|\(Int(Date().timeIntervalSince1970 / 3600))"
        if let c = BadgeCache.value, BadgeCache.key == key { return c }
        let v = computeHomeBadge()
        BadgeCache.key = key; BadgeCache.value = v
        return v
    }

    private static func computeHomeBadge() -> Bool {
        let s = load()
        let runs = Album.runs
        if s.cards.values.contains(where: { look($0) == .tarnished || (look($0) == .grey && ($0.missRun ?? -1) < runs) }) { return true }
        // the stall restocks after every game, so a game played = new cards to look at
        if s.stallRun != runs { return LudusStore.denarii >= 20 }
        return s.stall.compactMap(AlbumData.card).contains { s.cards[$0.id] == nil && $0.price <= LudusStore.denarii }
    }
}

private enum BadgeCache {
    nonisolated(unsafe) static var key = ""
    nonisolated(unsafe) static var value: Bool?
}

/// A little fan of two cards (silver behind, gold in front) — the album's sign on the home bar.
struct AlbumGlyph: View {
    let size: CGFloat
    var ready = false
    var body: some View {
        ZStack {
            RoundedRectangle(cornerRadius: size * 0.1)
                .fill(LinearGradient(colors: [Color(hex: 0xf4f5f7), Color(hex: 0x8a9099)], startPoint: .topLeading, endPoint: .bottomTrailing))
                .frame(width: size * 0.62, height: size * 0.86)
                .rotationEffect(.degrees(-14)).offset(x: -size * 0.14)
            RoundedRectangle(cornerRadius: size * 0.1)
                .fill(LinearGradient(colors: [Color(hex: 0xfff0b0), Color(hex: 0xe6b43c), Color(hex: 0x9a6814)], startPoint: .topLeading, endPoint: .bottomTrailing))
                .frame(width: size * 0.62, height: size * 0.86)
                .overlay(RoundedRectangle(cornerRadius: size * 0.06).fill(Color(hex: 0x8f2a1e)).padding(size * 0.08)
                    .overlay(Image(systemName: "star.fill").font(.system(size: size * 0.24, weight: .black)).foregroundStyle(Color(hex: 0xffe07a))))
                .rotationEffect(.degrees(10)).offset(x: size * 0.12)
                .shadow(color: .black.opacity(0.35), radius: 1, y: 1)
        }
        .frame(width: size * 1.15, height: size)
        .overlay(alignment: .topTrailing) {
            if ready {
                Circle().fill(Color(hex: 0xffd24a)).frame(width: size * 0.34, height: size * 0.34)
                    .overlay(Circle().stroke(Color(hex: 0x5a1208), lineWidth: 1.5))
                    .offset(x: size * 0.12, y: -size * 0.12)
            }
        }
    }
}

/// A gold laurel wreath — the laurel count's sign on the home bar.
struct LaurelGlyph: View {
    let size: CGFloat
    var body: some View {
        HStack(spacing: -size * 0.28) {
            Image(systemName: "laurel.leading"); Image(systemName: "laurel.trailing")
        }
        .font(.system(size: size * 0.78, weight: .bold))
        .foregroundStyle(LinearGradient(colors: [Color(hex: 0xfff0b0), Color(hex: 0xe6b43c), Color(hex: 0x9a6814)], startPoint: .top, endPoint: .bottom))
        .shadow(color: .black.opacity(0.4), radius: 0, y: 1)
        .frame(height: size)
    }
}
