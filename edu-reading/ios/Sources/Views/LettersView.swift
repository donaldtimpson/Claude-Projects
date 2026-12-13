import SwiftUI

// No pictures on purpose: "A is for Apple" builds a letter -> picture -> NAME link
// and trains guessing from images. This teaches the sound.
//
// A to Z in order, or shuffled — chosen with the toggle. Nothing here for a child
// to choose, and so nothing to tap uselessly.
struct LettersView: View {
    @Environment(Progress.self) private var progress
    private let c = ReadingContent.shared
    private let accent = Color(hex: 0xF0A93B)
    var start: Int = 0
    /// In a Play session: just these letters, in this order.
    var only: [String]? = nil
    @State private var index = 0
    @State private var ordered = true

    // Rebuilt on every open, and whenever the toggle changes.
    @State private var pool: [ReadingContent.Letter] = []

    /// Content order, so the number is stable however the deck is shuffled.
    private func letterId(_ l: ReadingContent.Letter) -> Int {
        (c.letters.firstIndex(of: l) ?? 0) + 1
    }

    /// In order means A to Z. It was previously the phonics teaching order
    /// (s a t p i n first), which is defensible on paper and unreadable as a
    /// button: a parent presses "in order" and expects the alphabet. Shuffle is
    /// there for when they want something else.
    private func makePool() -> [ReadingContent.Letter] {
        if let only { return only.compactMap { l in c.letters.first { $0.lower == l } } }
        let alphabetical = c.letters.sorted { $0.upper < $1.upper }
        #if DEBUG
        if start > 0 { return alphabetical }
        #endif
        return ordered ? alphabetical : c.letters.dealt("letters")
    }

    var body: some View {
        // Nothing to play until the forty-four sounds are recorded, so a single
        // tap moves on rather than leaving a dead first tap.
        DeckScreen(title: "Letters", count: pool.count, index: $index, accent: accent,
                   ordered: $ordered, speaks: Voice.shared.hasAnyLetterAudio) { i in
            let l = pool[min(i, pool.count - 1)]
            VStack(spacing: 20) {
                Spacer()
                // Both letters at one nominal size, on a shared baseline. The
                // lowercase is trimmed only when its ascender would overshoot the
                // capital (see LetterFit) — separate Texts, because per-segment
                // sizes inside a Text concatenation are not reliably honoured.
                DeckScaled { k in
                    VStack(spacing: 20) {
                        HStack(alignment: .lastTextBaseline, spacing: 12) {
                            phonics(l.upper, size: 132 * k)
                            phonics(l.lower, size: 132 * k * LetterFit.lowerScale(upper: l.upper,
                                                                                 lower: l.lower))
                        }
                        Text("\(l.sound)  as in \(l.asIn)")
                            .font(.andika(20 * k, bold: true)).foregroundStyle(accent)
                    }
                }
                Spacer()
                // Aimed at the adult holding the phone: "buh-a-tuh" never blends
                // into "bat", and that one habit stalls more readers than anything.
                Text("say \(l.sound), not “\(l.avoid)”")
                    .font(.andika(13)).foregroundStyle(Skin.live.cardInkSoft)
            }
            .padding(24)
            // Full width, so the card number sits in the card's corner as on every
            // other card (hugging the text, it landed against the teacher's note).
            .frame(maxWidth: .infinity)
            .overlay(alignment: .bottomTrailing) {
                CardTag(id: CardIds.letters + letterId(l)).padding(14)
            }
        } onTap: { i in
            guard i < pool.count else { return }
            // The SOUND, from a recorded clip — never the letter name, never "kuh".
            Voice.shared.phoneme(c.phoneme(of: pool[i]))
            progress.metLetter( pool[i].lower)
        }
        .onChange(of: ordered) { index = 0; pool = makePool() }
        .onAppear {
            if pool.isEmpty { pool = makePool() }
            index = start
        }
    }
}
