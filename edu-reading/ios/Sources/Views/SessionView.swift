import SwiftUI

// Play: one button, a few minutes, the right things for THIS child today. The path
// (Path.swift) picks four or five short activities; each runs with a small target
// (five right answers, one picture drawn, a short deck) and hands over to the next
// on its own. Between them, a single big picture says what's coming — nothing to
// read. At the end the child picks a sticker for their board, which is the reward
// a pre-reader can actually see accumulating.
struct SessionView: View {
    @Environment(Progress.self) private var progress
    @Environment(\.dismiss) private var dismiss
    private let c = ReadingContent.shared

    @State private var plan: [Activity] = []
    @State private var at = 0
    @State private var showingNext = true
    @State private var finished = false
    @State private var stepToken = 0
    /// One per activity, kept in state: a fresh one on every render would reset
    /// the count of right answers.
    @State private var current: SessionStep?
    /// What the activity on screen is, fixed when it starts. While it slides out,
    /// SwiftUI re-renders the outgoing view with the new `at` — built from
    /// `plan[at]` it would turn into the NEXT activity mid-exit (a drawing step
    /// saying "Let's draw…" over "Drawing time!"). As on Android, where the
    /// exiting content keeps its own phase.
    @State private var onScreen: (activity: Activity, step: SessionStep?, picture: DrawPicture?)?

    var body: some View {
        ZStack {
            Skin.current.appGround.ignoresSafeArea()
            if finished {
                StickerReward { dismiss() }
                    .transition(.scale(scale: 0.9).combined(with: .opacity))
            } else if at < plan.count {
                if showingNext {
                    upNext(plan[at])
                        .transition(.opacity)
                } else if let onScreen {
                    activity(onScreen.activity, picture: onScreen.picture)
                        .environment(\.session, onScreen.step)
                        .id(stepToken)
                        .transition(.move(edge: .trailing).combined(with: .opacity))
                }
            }
        }
        // Decks and books carry their own dots; two rows stacked read as noise.
        .overlay(alignment: .bottom) { if !finished && !(at < plan.count && !showingNext && plan[at].hasOwnDots) { progressDots.padding(.bottom, 4) } }
        // A way past an activity that isn't working today, without losing the
        // session (and its sticker) — the back button leaves the whole session.
        .overlay(alignment: .bottomTrailing) {
            if !finished && !showingNext {
                Button { Voice.shared.cancelSoundOut(); advance() } label: {
                    Image(systemName: "forward.end.fill").font(.system(size: 13, weight: .bold))
                        .foregroundStyle(Skin.live.onSkySoft).frame(width: 36, height: 36)
                        .contentShape(Circle())
                }
                .buttonStyle(.plain).modifier(GlassCircle())
                .padding(.trailing, 12).padding(.bottom, 2)
                .accessibilityLabel("Skip this one")
            }
        }
        .toolbar(.hidden, for: .navigationBar)
        .noBackSwipe()
        .onAppear {
            if plan.isEmpty { plan = LearningPath.session(progress) }
            introduce()
        }
        // Left mid-step: nothing the step had pending may move a session that's gone.
        .onDisappear { current?.end() }
    }

    /// Where we are in today's session — one dot per activity.
    private var progressDots: some View {
        HStack(spacing: 7) {
            ForEach(plan.indices, id: \.self) { i in
                Capsule()
                    .fill(i < at ? Theme.go : (i == at ? Skin.live.accent : Skin.live.onSkySoft.opacity(0.3)))
                    .frame(width: i == at ? 22 : 9, height: 9)
            }
        }
        .animation(.spring(response: 0.35, dampingFraction: 0.7), value: at)
        .allowsHitTesting(false)
    }

    private func upNext(_ a: Activity) -> some View {
        VStack(spacing: 18) {
            Spacer()
            Text(a.emoji).font(.system(size: 130))
                .shadow(color: .black.opacity(0.1), radius: 10, y: 6)
            Spacer()
        }
        .contentShape(Rectangle())
        .onTapGesture { start() }
    }

    private func introduce() {
        showingNext = true
        guard at < plan.count else { return }
        let token = stepToken
        Voice.shared.say(plan[at].spoken) {
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) { if showingNext && token == stepToken { start() } }
        }
        // If speech never reports back, don't strand the child on this screen.
        DispatchQueue.main.asyncAfter(deadline: .now() + 3.5) { if showingNext && token == stepToken { start() } }
    }
    private func start() {
        guard at < plan.count else { return }
        current = SessionStep(rounds: rounds(plan[at])) { advance() }
        onScreen = (plan[at], current, picture(for: plan[at]))
        stepToken += 1
        withAnimation(.easeInOut(duration: 0.3)) { showingNext = false }
    }

    private func advance() {
        current?.end()
        if at + 1 >= plan.count {
            withAnimation(.spring(response: 0.5, dampingFraction: 0.75)) { finished = true }
        } else {
            withAnimation(.easeInOut(duration: 0.3)) { at += 1 }
            introduce()
        }
    }

    private func rounds(_ a: Activity) -> Int {
        switch a {
        case .drawWord: return 1
        case .find(let n), .draw(let n), .rhyme(let n), .soundHunt(let n),
             .firstSound(let n, _), .letterSound(let n, _, _), .spell(let n, _): return n
        case .trace(let ls): return ls.count
        default: return 1        // decks finish at their last card; a book at its end
        }
    }

    /// A drawing step's picture, chosen once when the step starts. Built in the view
    /// it changed as soon as the picture was kept (progress moved on to the NEXT
    /// undrawn one): the finished rain said "rain" under the word "fence".
    private func picture(for a: Activity) -> DrawPicture? {
        switch a {
        case .draw: return DrawLibrary.next(for: progress)
        case .drawWord(let names):
            let pics = names.compactMap(DrawLibrary.find)
            return pics.first { !progress.drawings.contains($0.name) } ?? pics.dealtElement("session.draw") ?? DrawLibrary.next(for: progress)
        default: return nil
        }
    }

    @ViewBuilder private func activity(_ a: Activity, picture: DrawPicture?) -> some View {
        switch a {
        case .lookMix(let n): PictureWordsView(mix: true, mixSize: n)
        case .find: QuizView()
        case .draw, .drawWord: GuidedDrawView(picture: picture ?? DrawLibrary.next(for: progress))
        case .rhyme: RhymeView()
        case .soundHunt: SoundGameView(mode: .blend)
        case .firstSound(_, let ls): SoundGameView(mode: .first, only: ls)
        case .letterSound(_, let ls, let known): LetterSoundView(only: ls, known: known)
        case .letters(let ls): LettersView(only: ls)
        case .trace(let ls): TraceView(only: ls)
        case .words(let level, let allowed): WordsView(level: level, allowed: allowed)
        case .spell(_, let level): SpellView(level: level)
        case .sentences(let n): SentencesView(level: n)
        case .book(let title):
            if let b = c.books?.first(where: { $0.title == title }) { BookReader(book: b) }
        }
    }

}

/// The end of a session: three stickers, pick one, it goes on your board.
struct StickerReward: View {
    let done: () -> Void
    @Environment(Progress.self) private var progress
    @State private var offer: [String] = []
    @State private var chosen: String?

    static let pool = ["🦄", "🐳", "🦖", "🚀", "🌈", "🦋", "🐙", "🦁", "🌻", "🍩", "🎈", "⭐️",
                       "🐢", "🦊", "🐝", "🍓", "🚂", "🐧", "🌙", "🎸", "🐸", "🦒", "🍉", "🪐",
                       "🐬", "🦜", "🐞", "🧁", "🚁", "🦔", "🐼", "🏰", "⛵️", "🌋", "🦀", "🐿️"]

    var body: some View {
        VStack(spacing: 26) {
            Spacer()
            if let chosen {
                Text(chosen).font(.system(size: 150))
                    .transition(.scale(scale: 0.3).combined(with: .opacity))
                StickerBoard(stickers: progress.stickers, size: 30)
                    .padding(.horizontal, 24)
            } else {
                Text("🎉").font(.system(size: 70))
                HStack(spacing: 14) {
                    ForEach(offer, id: \.self) { s in
                        Button { pick(s) } label: {
                            Text(s).font(.system(size: 72))
                                .frame(width: 100, height: 112)
                                .background(Skin.live.card, in: RoundedRectangle(cornerRadius: 24, style: .continuous))
                                .shadow(color: .black.opacity(0.1), radius: 6, y: 3)
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
            Spacer()
            if chosen != nil {
                Button(action: done) {
                    Image(systemName: "house.fill").font(.system(size: 26, weight: .bold))
                        .foregroundStyle(.white).frame(width: 74, height: 74)
                        .background(Theme.go, in: Circle())
                        .shadow(color: Theme.go.opacity(0.4), radius: 8, y: 4)
                }
                .buttonStyle(.plain)
                .padding(.bottom, 30)
            }
        }
        .frame(maxWidth: .infinity)
        .overlay { if chosen != nil { ReadItCelebration(accent: Skin.live.accent).allowsHitTesting(false) } }
        .onAppear {
            Voice.shared.celebrate()
            let fresh = Self.pool.filter { !progress.stickers.contains($0) }
            offer = Array((fresh.count >= 3 ? fresh : Self.pool).dealt("stickers").prefix(3))
        }
    }

    private func pick(_ s: String) {
        Buzz.yes()
        progress.keptSticker(s)
        withAnimation(.spring(response: 0.45, dampingFraction: 0.6)) { chosen = s }
    }
}

/// The sticker board: every sticker kept, scattered a little so it reads as a
/// board a child has stuck things on rather than a grid.
struct StickerBoard: View {
    let stickers: [String]
    var size: CGFloat = 34

    var body: some View {
        FlowLayout(spacing: 4, lineSpacing: 2) {
            ForEach(Array(stickers.enumerated()), id: \.offset) { i, s in
                Text(s).font(.system(size: size))
                    .rotationEffect(.degrees(Double((i * 37) % 30) - 15))
            }
        }
    }
}
