import SwiftUI

// The rung most reading apps skip: words, then straight to a real book.
// "the" and "a" appear here rather than waiting for the sight-word deck, because
// without them a decodable sentence can only ever be "Sam sat."
struct SentencesView: View {
    /// In a Play session: four sentences from this level.
    var level: Int? = nil
    @Environment(Progress.self) private var progress
    private let c = ReadingContent.shared
    private let accent = Color(hex: 0x7A5EA8)
    // No teaching order to protect here, so it is a straight reshuffle each open.
    @State private var pool: [ReadingContent.Sentence] = []
    @State private var index = 0

    var body: some View {
        DeckScreen(title: "Sentences", count: pool.count, index: $index, accent: accent) { i in
            let s = pool[min(i, pool.count - 1)]
            SayCard(text: s.text, size: 44, sentence: true, accent: accent) {
                collect(i)
            }
            .overlay(alignment: .bottomTrailing) {
                CardTag(id: CardIds.sentences + (c.sentences.firstIndex(of: s) ?? 0) + 1).padding(18)
            }
        } onTap: { i in
            // Hearing it read aloud is help, not reading — no credit for a tap.
            Voice.shared.say(pool[min(i, pool.count - 1)].text)
        } onHold: { i in
            collect(i)
            celebrateMark()
        }
        // Ramp like Words: shuffle within a level, never across it, so the deck gets
        // harder as it goes. Unleveled sentences sort to the end.
        .onAppear {
            guard pool.isEmpty else { return }
            if let level { pool = Array(c.sentences.filter { $0.level == level }.dealt("sentences.level").prefix(4)) }
            else { pool = shuffledWithin(c.sentences, key: "sentences") { $0.level ?? 99 } }
        }
    }

    private func collect(_ i: Int) {
        progress.readSentence(pool[min(i, pool.count - 1)].text)
        // Reading a sentence collects every decodable word in it, so the world
        // fills fastest exactly when things get exciting.
        for t in pool[min(i, pool.count - 1)].text.split(separator: " ") {
            let bare = t.lowercased().trimmingCharacters(in: CharacterSet(charactersIn: ".!?,"))
            if !bare.isEmpty && !c.sightSet.contains(bare) { progress.readWord( bare) }
        }
    }
}
