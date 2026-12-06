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

extension Album {
    static let hintKey = "ludus_album_hint_seen"
    /// After the child's first game, until they've opened the album once: point at it.
    static var hintDue: Bool {
        #if DEBUG
        // LUDUS_ALBUM_HINT=1: show the hint now (screenshots)
        if ProcessInfo.processInfo.environment["LUDUS_ALBUM_HINT"] != nil && !LudusStore.defaults.bool(forKey: hintKey) { return true }
        #endif
        return runs >= 1 && !LudusStore.defaults.bool(forKey: hintKey)
    }
    static func hintSeen() { LudusStore.defaults.set(true, forKey: hintKey) }
}

/// A one-time hand at the home bar's album corner: "Your coins go here!" (spoken once). It points
/// down at the album from above, its label beside it; or — `beside` (the sideways iPad's panel, where
/// the rank sits just above the coins and the panel's edge just left of them) — a smaller hand points
/// in from the left and the label sits just over the coins. Hang it on the album glyph with
/// `.albumHint(_:beside:)`.
struct AlbumHint: View {
    var beside = false
    /// The pointing hand's box (the emoji at 40 pt), for lining its tip up with the glyph.
    static let handHeight: CGFloat = 48
    var body: some View {
        AmbientBob { VStack(alignment: .leading, spacing: 2) {
            if !beside { AlbumHintLabel() }
            Text(beside ? "👉" : "👇").font(.system(size: 40)).shadow(color: .black.opacity(0.4), radius: 3, y: 2)
                .frame(height: Self.handHeight)
        }
        .fixedSize() }
        .fixedSize()
        .onAppear {
            DispatchQueue.main.asyncAfter(deadline: .now() + 1.0) {
                AlbumVoice.say("You earned coins! Tap your album to buy picture cards.")
            }
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

/// The hint's "YOUR ALBUM" tag.
private struct AlbumHintLabel: View {
    var body: some View {
        Text("YOUR ALBUM").font(luCinzel(12, bold: true)).tracking(1.2)
            .foregroundStyle(Color(hex: 0xfff3d6))
            .padding(.horizontal, 10).padding(.vertical, 4)
            .background(Capsule().fill(Fr.frame).overlay(Capsule().strokeBorder(Fr.gold, lineWidth: 1)))
            .fixedSize()
            .allowsHitTesting(false)
            .accessibilityHidden(true)
    }
}

extension View {
    /// The album hint, anchored to this view (the album glyph): its hand's tip just above it, or just
    /// to its left when `beside`.
    @ViewBuilder func albumHint(_ show: Bool, beside: Bool) -> some View {
        if !show {
            self
        } else if beside {
            self
                .overlay(alignment: .leading) {
                    AlbumHint(beside: true)
                        .scaleEffect(0.7, anchor: .trailing)
                        .alignmentGuide(.leading) { $0[.trailing] + 1 }
                }
                .overlay(alignment: .topLeading) {
                    AlbumHintLabel()
                        .scaleEffect(0.8, anchor: .bottomLeading)
                        .alignmentGuide(.top) { $0[.bottom] + 3 }
                }
        } else {
            // the hand over the glyph, its label running off to the right (the album sits at the
            // bar's left end, so a centred label would leave the screen)
            overlay(alignment: .topLeading) {
                AlbumHint()
                    .alignmentGuide(.top) { $0[.bottom] + 2 }
                    .alignmentGuide(.leading) { $0[.leading] + 4 }
            }
        }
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
