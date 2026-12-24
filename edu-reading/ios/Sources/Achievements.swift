import SwiftUI

// What counts as EARNING something is the whole question, and the old answer was
// wrong: a word was collected by swiping past its card, which is attendance
// rather than achievement. That is why the reward layer felt hollow.
//
// A word is now read when the child SAYS IT — the on-device listener already
// existed for this — or, with the microphone off, when the grown-up marks it.
// Both are real moments, which is what a badge and a toast need to hang on.

struct Award: Identifiable, Hashable {
    let id: String
    let name: String
    let blurb: String
    let face: String
    let tint: UInt
    /// Nil unless earning this opens a world.
    var unlocksWorld: String? = nil
}

enum Awards {
    static let all: [Award] = [
        // Early and easy: the first one should land in the first minute.
        Award(id: "first-word", name: "First Word", blurb: "You read your first word",
              face: "🌱", tint: 0x6FA368),
        // Places must be reachable by a child who only ever presses Play — reading
        // badges need the microphone or a grown-up, so these open the first places.
        Award(id: "three-plays", name: "Sticker Collector", blurb: "Three Plays finished",
              face: "🌟", tint: 0xE0A038, unlocksWorld: "meadow"),
        Award(id: "ten-words", name: "Ten Words", blurb: "Ten words read", face: "🔟",
              tint: 0x4E8FBF, unlocksWorld: "meadow"),
        Award(id: "letters-half", name: "Halfway Through", blurb: "Thirteen letters met",
              face: "🔤", tint: 0xE0A038),
        Award(id: "all-letters", name: "Every Letter", blurb: "All twenty-six letters met",
              face: "🅰️", tint: 0xC8433A, unlocksWorld: "beach"),
        Award(id: "twenty-five", name: "Twenty-Five", blurb: "Twenty-five words read",
              face: "🎯", tint: 0xC98A3E),
        Award(id: "a-sentence", name: "A Whole Sentence", blurb: "You read a sentence",
              face: "📖", tint: 0x7A5EA8),
        Award(id: "all-colours", name: "Every Color", blurb: "All eleven colors",
              face: "🌈", tint: 0xD9646E),
        Award(id: "all-shapes", name: "Every Shape", blurb: "All fifteen shapes",
              face: "🔷", tint: 0x3E8FA8),
        Award(id: "count-ten", name: "Count to Ten", blurb: "One to ten", face: "🔢",
              tint: 0x2E7D6E),
        Award(id: "fifty", name: "Fifty Words", blurb: "Fifty words read", face: "⭐️",
              tint: 0xF0A93B, unlocksWorld: "snow"),
        Award(id: "a-deck", name: "A Whole Deck", blurb: "You finished a set of cards",
              face: "🏅", tint: 0xC77CB0),
        Award(id: "hundred", name: "One Hundred", blurb: "A hundred words read",
              face: "🏆", tint: 0xD62828, unlocksWorld: "space"),
        // Rewards coming BACK rather than never leaving. A streak punishes a family
        // holiday; this cannot be lost, only gained.
        Award(id: "came-back", name: "Welcome Back", blurb: "You came back another day",
              face: "👋", tint: 0x8A7BB5),
        Award(id: "first-quiz", name: "Good Guess", blurb: "You found the right picture",
              face: "🎈", tint: 0x3E8FA8),
        Award(id: "quiz-twenty", name: "Sharp Eyes", blurb: "Twenty right in Find It",
              face: "👀", tint: 0x2E7D6E),
        // Writing and spelling — doings, not sayings.
        Award(id: "first-write", name: "First Letter Written", blurb: "You traced a letter",
              face: "✏️", tint: 0x7A5EA8),
        Award(id: "all-written", name: "Every Letter Written", blurb: "You traced all twenty-six",
              face: "✍️", tint: 0x3E8FA8, unlocksWorld: "reef"),
        Award(id: "first-book", name: "My First Book", blurb: "You read a whole book",
              face: "📗", tint: 0x2E9E4F),
        Award(id: "all-books", name: "Bookworm", blurb: "Every little book read",
              face: "📚", tint: 0x7A5EA8),
        Award(id: "first-drawing", name: "First Drawing", blurb: "You drew a picture",
              face: "🖍️", tint: 0xE0724E),
        Award(id: "ten-drawings", name: "Little Artist", blurb: "Ten pictures drawn",
              face: "🎨", tint: 0xC77CB0, unlocksWorld: "beach"),
        Award(id: "first-spell", name: "First Word Built", blurb: "You spelled a word",
              face: "🧩", tint: 0xC98A3E),
        Award(id: "spell-ten", name: "Ten Words Built", blurb: "Ten words spelled",
              face: "🔠", tint: 0x4E8FBF),
        Award(id: "first-rhyme", name: "First Rhyme", blurb: "You found a rhyme",
              face: "🎵", tint: 0x7A5EA8),
        Award(id: "rhyme-ten", name: "Rhyme Time", blurb: "Ten rhymes found",
              face: "🎶", tint: 0xD9646E),
        Award(id: "first-match", name: "First Match", blurb: "You found every pair",
              face: "🃏", tint: 0x3E8FA8),
        Award(id: "match-five", name: "Memory Master", blurb: "Five boards cleared",
              face: "🧠", tint: 0x6FA368),
    ]
    static func find(_ id: String) -> Award? { all.first { $0.id == id } }
}

/// The one thing on screen when something is earned. Deliberately brief and
/// wordless-ish: the child sees the face and the colour, the adult reads the name.
struct AwardToast: View {
    let award: Award
    var body: some View {
        HStack(spacing: 12) {
            Text(award.face).font(.system(size: 34))
            VStack(alignment: .leading, spacing: 1) {
                Text(award.name).font(.andika(18, bold: true)).foregroundStyle(Skin.live.cardInk)
                Text(award.blurb).font(.andika(13)).foregroundStyle(Skin.live.cardInkSoft)
            }
            Spacer(minLength: 0)
        }
        .padding(.horizontal, 16).padding(.vertical, 12)
        .background(
            RoundedRectangle(cornerRadius: 18, style: .continuous)
                .fill(Skin.live.card)
                .shadow(color: .black.opacity(0.16), radius: 14, y: 6)
        )
        .overlay(
            RoundedRectangle(cornerRadius: 18, style: .continuous)
                .stroke(Color(hex: award.tint).opacity(0.55), lineWidth: 2)
        )
        .padding(.horizontal, 18)
    }
}

/// Shows anything the engine has queued, one at a time, over whatever screen the
/// child is on. Attached once at the root so no deck has to know about it.
private struct AwardToastHost: ViewModifier {
    @Environment(Progress.self) private var progress
    @State private var showing: Award?

    func body(content: Content) -> some View {
        content
            .overlay(alignment: .top) {
                if let a = showing {
                    AwardToast(award: a)
                        // Never blocks the back button or a choice underneath.
                        .allowsHitTesting(false)
                        .transition(.move(edge: .top).combined(with: .opacity))
                        .padding(.top, 6)
                }
            }
            .onChange(of: progress.pending.count) { _, n in
                guard n > 0, showing == nil else { return }
                next()
            }
    }

    private func next() {
        guard !progress.pending.isEmpty else { return }
        let a = progress.pending.removeFirst()
        Voice.shared.chime()
        withAnimation(.spring(response: 0.4, dampingFraction: 0.7)) { showing = a }
        DispatchQueue.main.asyncAfter(deadline: .now() + 2.6) {
            withAnimation(.easeOut(duration: 0.3)) { showing = nil }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.35) { next() }
        }
    }
}

extension View {
    func awardToasts() -> some View { modifier(AwardToastHost()) }
}
