import SwiftUI

// The only place in the app that gets an UNAMBIGUOUS answer out of a child.
// Everything else is self-assessed: a card is tapped, a word is said, a grown-up
// decides. Tapping the right picture out of several is a real signal, and it is
// the one input a pre-literate child can give cleanly.
//
// Two modes, one engine, and the easier one needs no reading at all:
//   • Listen — the app says a word, the child finds the picture. Works from about
//     two, and tests vocabulary rather than decoding.
//   • Read   — the word is printed, the child finds the picture. The same screen
//     with the prompt swapped, available the moment they can decode.
//
// Nothing here punishes. A wrong tap shakes gently and stays put; there is no red
// cross, no buzzer, no score to lose. The child simply has not finished yet.
struct QuizView: View {
    @Environment(Progress.self) private var progress
    @Environment(Settings.self) private var settings
    @Environment(\.dismiss) private var dismiss
    @Environment(\.session) private var session
    private let c = ReadingContent.shared
    private let accent = Color(hex: 0x3E8FA8)

    struct Round: Equatable {
        let answer: String
        let choices: [String]
    }

    @State private var round: Round?
    @State private var right: String?
    /// Choices already ruled out this round. A wrong pick is not punished — it is
    /// taken off the table, which is definite feedback AND narrows the question.
    @State private var ruledOut: Set<String> = []
    @State private var flash: String?
    /// Taps are ignored until the word has finished being spoken. A child who is
    /// enjoying it taps fast, and without this the next question arrives under a
    /// finger already on its way down and is answered by accident.
    @State private var armed = false
    @State private var asked = 0
    /// Which deal is on screen: a late "armed" from an earlier question's prompt
    /// must not unlock this one before its word has been said.
    @State private var dealt = 0
    /// Off once the game leaves the screen; with `session.over`, it stops anything
    /// still queued (the next deal, its prompt) from talking over what comes next.
    @State private var alive = true
    private var live: Bool { alive && session?.over != true }
    private func later(_ s: Double, _ run: @escaping () -> Void) {
        DispatchQueue.main.asyncAfter(deadline: .now() + s) { if live { run() } }
    }

    /// Screenshot router only: force the printed-word mode.
    private var reads: Bool {
        #if DEBUG
        if ProcessInfo.processInfo.arguments.contains("-quizread") { return true }
        #endif
        return settings.quizReads
    }

    var body: some View {
        VStack(spacing: 0) {
            prompt
                .frame(maxWidth: .infinity)
                .padding(.top, 8)
                .padding(.bottom, 14)

            if let round {
                // The pictures should own the screen. Two choices go one above the
                // other so each is as large as possible — a bigger picture is an
                // easier question, which is the point at this age. Three or four
                // fall back to a grid.
                GeometryReader { geo in
                    let two = round.choices.count <= 2
                    let cols = two ? 1 : 2
                    let rows = two ? 2 : Int(ceil(Double(round.choices.count) / 2))
                    let h = (geo.size.height - CGFloat(rows + 1) * 12) / CGFloat(rows)
                    let cw = (geo.size.width - CGFloat(cols - 1) * 12) / CGFloat(cols)
                    // Rows of `cols`, each centred, so a lone last picture (three
                    // choices) sits in the middle rather than against the left edge.
                    let lines = stride(from: 0, to: round.choices.count, by: cols).map {
                        Array(round.choices[$0 ..< min($0 + cols, round.choices.count)])
                    }
                    VStack(spacing: 12) {
                        ForEach(lines.indices, id: \.self) { r in
                            HStack(spacing: 12) {
                                ForEach(lines[r], id: \.self) { w in
                                    choice(w, in: round, height: h).frame(width: cw)
                                }
                            }
                        }
                    }
                    .frame(width: geo.size.width, height: geo.size.height, alignment: .top)
                }
                .padding(.horizontal, 16)
                .padding(.bottom, 16)
            }
        }
        .background(Skin.current.ground(accent).ignoresSafeArea())
        .overlay(alignment: .topLeading) {
            BackChevron { dismiss() }.padding(.leading, 10).padding(.top, 6)
        }
        .toolbar(.hidden, for: .navigationBar)
        .noBackSwipe()
        .onAppear { alive = true; if round == nil { deal() } }
        .onDisappear { alive = false }
        #if DEBUG
        // Screenshot only: answer the first question automatically so the right
        // and wrong states can be looked at rather than assumed.
        .onChange(of: armed) { _, on in
            guard on, let r = round else { return }
            let a = ProcessInfo.processInfo.arguments
            if a.contains("-autoright") {
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.3) { pick(r.answer, in: r) }
            } else if a.contains("-autowrong"),
                      let w = r.choices.first(where: { $0 != r.answer }) {
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.3) { pick(w, in: r) }
            }
        }
        #endif
    }

    // MARK: prompt

    @ViewBuilder
    private var prompt: some View {
        if let round {
            VStack(spacing: 8) {
                if reads {
                    // The printed word: this is the reading test.
                    phonics(round.answer, size: 48)
                } else {
                    // No text at all, so a child who cannot read can still play.
                    Button { Voice.shared.say(round.answer) } label: {
                        Image(systemName: "speaker.wave.3.fill")
                            .font(.system(size: 40))
                            .foregroundStyle(accent)
                            .frame(width: 96, height: 96)
                            .background(Skin.live.card)
                            .clipShape(Circle())
                            .shadow(color: .black.opacity(0.10), radius: 6, y: 3)
                    }
                    .buttonStyle(.plain)
                }
            }
        }
    }

    // MARK: a choice

    private func choice(_ w: String, in round: Round, height: CGFloat) -> some View {
        let isRight = right == w
        let isWrong = flash == w
        let out = ruledOut.contains(w)
        return Button { pick(w, in: round) } label: {
            WordPicture(word: w, preferPhoto: settings.pictureStyle != .drawings)
                .frame(maxWidth: .infinity)
                .frame(height: max(height - 20, 80))
                .padding(10)
                .background(
                    // The whole card turns green or red for a moment. A child needs
                    // the answer to be unmissable, and colour carries further than
                    // a border.
                    isRight ? Color(hex: 0x3E9B4F).opacity(0.22)
                            : (isWrong ? Color(hex: 0xD62828).opacity(0.20) : Skin.live.card)
                )
                .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
                .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous)
                    .stroke(isRight ? Color(hex: 0x3E9B4F)
                                    : (isWrong ? Color(hex: 0xD62828) : Skin.live.cardInk.opacity(0.12)),
                            lineWidth: (isRight || isWrong) ? 4 : 1))
                .overlay(alignment: .topTrailing) {
                    if isRight {
                        Image(systemName: "checkmark.circle.fill")
                            .font(.system(size: 34))
                            .foregroundStyle(Color(hex: 0x3E9B4F), .white)
                            .padding(10)
                            .transition(.scale.combined(with: .opacity))
                    }
                }
                .scaleEffect(isRight ? 1.05 : (out ? 0.94 : 1))
                .offset(x: isWrong ? -7 : 0)
                .shadow(color: .black.opacity(0.07), radius: 5, y: 3)
        }
        .buttonStyle(.plain)
        // The right answer keeps full strength (not dimmed with the rest while the
        // next round is chosen), so it never looks grayed out under its green ring.
        .disabled((!armed || out || right != nil) && !isRight)
        // Ruled out: dimmed and left on screen, so the child can see what
        // they tried without it looking like a mistake to feel bad about.
        // On the button, not inside its label: a disabled plain button's own
        // dimming replaced an opacity set inside the label, so a ruled-out
        // choice stayed at full strength.
        .grayscale(out && !isWrong ? 0.9 : 0)
        .opacity(out && !isWrong ? 0.35 : (armed || isRight ? 1 : 0.55))
        .accessibilityLabel(w)
        .animation(.spring(response: 0.3, dampingFraction: 0.7), value: armed)
    }

    private func pick(_ w: String, in round: Round) {
        guard armed, right == nil, !ruledOut.contains(w) else { return }
        if w == round.answer {
            armed = false
            withAnimation(.spring(response: 0.3, dampingFraction: 0.6)) { right = w }
            Buzz.yes()
            Voice.shared.chime()
            // Read mode is decoding; Listen mode is vocabulary. Both count, apart.
            if reads { progress.readWord(w) } else { progress.knewWord(w) }
            progress.answeredQuiz()
            session?.scored()
            asked += 1
            // Long enough to see the green and the tick before the next question.
            later(1.3) {
                // That was the step's last: the session moves on, so no next question.
                guard session?.finished != true else { return }
                withAnimation(.easeInOut(duration: 0.25)) { right = nil; deal() }
            }
        } else {
            Buzz.no()
            withAnimation(.default.repeatCount(3, autoreverses: true).speed(6)) { flash = w }
            later(0.45) {
                withAnimation(.easeOut(duration: 0.25)) {
                    flash = nil
                    _ = ruledOut.insert(w)
                }
            }
        }
    }

    // MARK: dealing

    @State private var prompted = false

    private func deal() {
        let pool = Pictures.gameWords(settings.pictureStyle)
        guard pool.count > settings.quizChoices else { return }
        let answer = pool.dealtElement("find.answer")!
        // Distractors come from the SAME deck where possible: a child choosing
        // between a dog and a rocket has learned nothing, and choosing between a
        // dog and a fox has.
        // …and of the same KIND: a lone photo among drawings (or the reverse) is a
        // giveaway that has nothing to do with the word.
        // (With Photos or Drawings chosen, every word in the pool is already that kind.)
        let isPhoto = { (w: String) in settings.pictureStyle == .both ? Pictures.photo(w) != nil : true }
        let photo = isPhoto(answer.word)
        let sameKind = pool.filter { $0.word != answer.word && isPhoto($0.word) == photo }
        var others = sameKind.filter { $0.category == answer.category }
        if others.count < settings.quizChoices - 1 {
            others += sameKind.filter { !others.contains($0) }
        }
        if others.count < settings.quizChoices - 1 {
            others += pool.filter { $0.word != answer.word && !others.contains($0) }
        }
        let picks = Array(others.dealt("find.decoys").prefix(settings.quizChoices - 1)).map(\.word)
        round = Round(answer: answer.word, choices: (picks + [answer.word]).dealt("find.choices"))
        ruledOut = []
        armed = false
        dealt += 1
        let deal = dealt
        if reads {
            // Nothing to wait for, but still a beat so a fast tapper cannot answer
            // the next question with the tap that answered the last one.
            if !prompted { prompted = true; Voice.shared.say("Which picture is this word?") }
            later(0.45) {
                withAnimation { armed = true }
            }
        } else {
            let ask = !prompted
            prompted = true
            later(0.3) {
                Voice.shared.say(ask ? "Find the \(answer.word)!" : answer.word) {
                    if deal == dealt { withAnimation { armed = true } }
                }
            }
            // Belt and braces: if the utterance never reports back, do not leave
            // the child tapping a dead screen.
            later(3.0) {
                if !armed && deal == dealt { withAnimation { armed = true } }
            }
        }
    }
}
