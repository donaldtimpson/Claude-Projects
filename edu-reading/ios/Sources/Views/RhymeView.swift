import SwiftUI

// Hearing that two words end the same is an EAR skill, and it comes before reading —
// so nothing here is printed. The first version showed written choices, which the
// child who needs this game can't read and the child who can read doesn't need.
//
// A round: a picture is named ("cat"), then each choice is named in turn as it
// lights up, so a picture that could be called two things is pinned to one word.
// Then the child taps the one that rhymes. Like Find It, a wrong tap is only ruled
// out — the game never scolds.
struct RhymeView: View {
    @Environment(Progress.self) private var progress
    @Environment(Settings.self) private var settings
    @Environment(\.dismiss) private var dismiss
    /// iPhone in landscape: everything must fit in ~400pt of height.
    @Environment(\.verticalSizeClass) private var vClass
    private var compact: Bool { vClass == .compact }
    @Environment(\.session) private var session
    private let c = ReadingContent.shared
    private let accent = Color(hex: 0x7A5EA8)
    typealias Pic = ReadingContent.Pic

    struct Round: Equatable { let target: Pic; let answer: Pic; let choices: [Pic] }

    @State private var round: Round?
    @State private var right: String?
    @State private var flash: String?
    @State private var ruledOut: Set<String> = []
    @State private var armed = false
    @State private var naming: String?     // the choice being named right now
    @State private var generation = 0      // so a stale naming chain stops
    @State private var asked = false       // the first round asks in words
    /// Off once the game leaves the screen; with `session.over`, it stops anything
    /// still queued (the next deal, its prompt chain) from talking over what comes next.
    @State private var alive = true
    private var live: Bool { alive && session?.over != true }
    private func later(_ s: Double, _ run: @escaping () -> Void) {
        DispatchQueue.main.asyncAfter(deadline: .now() + s) { if live { run() } }
    }

    var body: some View {
        GeometryReader { geo in
        // Choice pictures sized from the screen: big on an iPad, never lost in space.
        // Three in a row; two or four as one or two rows of two.
        let cols = CGFloat(round?.choices.count == 3 ? 3 : 2)
        let tile = min((geo.size.width - 36 - 12 * (cols - 1)) / cols, compact ? 130 : 260)
        VStack(spacing: 0) {
            if let round {
                target(round).padding(.top, compact ? 6 : 54)
                Spacer(minLength: 18)
                let cols = round.choices.count == 3 ? 3 : 2
                LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 12), count: cols),
                          spacing: 12) {
                    ForEach(round.choices, id: \.word) { choice($0, in: round, size: tile * 0.58) }
                }
                .padding(.horizontal, 18)
                .frame(maxWidth: 900)
                Spacer(minLength: 24)
                Spacer(minLength: 0)
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
        .background(Skin.current.ground(accent).ignoresSafeArea())
        .overlay(alignment: .topLeading) {
            BackChevron { dismiss() }.padding(.leading, 10).padding(.top, 6)
        }
        .toolbar(.hidden, for: .navigationBar)
        .noBackSwipe()
        .onAppear { alive = true; if round == nil { deal() } }
        .onDisappear { alive = false; generation += 1 }
    }

    private func target(_ round: Round) -> some View {
        Button { if armed { Voice.shared.say(round.target.word) } } label: {
            VStack(spacing: 4) {
                Text(round.target.image).font(.system(size: compact ? 62 : 110))
                Image(systemName: "speaker.wave.2.fill")
                    .font(.system(size: 20)).foregroundStyle(accent)
            }
            .padding(.horizontal, 34).padding(.vertical, 16)
            .background(Skin.live.card, in: RoundedRectangle(cornerRadius: 28, style: .continuous))
            .shadow(color: .black.opacity(0.08), radius: 6, y: 3)
        }
        .buttonStyle(.plain)
        .accessibilityLabel("Hear \(round.target.word) again")
    }

    private func choice(_ p: Pic, in round: Round, size: CGFloat) -> some View {
        let isRight = right == p.word, isWrong = flash == p.word, out = ruledOut.contains(p.word)
        let lit = naming == p.word
        return Button { pick(p, in: round) } label: {
            Text(p.image).font(.system(size: size))
                .frame(maxWidth: .infinity)
                .padding(.vertical, size * 0.3)
                .background(isRight ? Color(hex: 0x3E9B4F).opacity(0.22)
                            : (isWrong ? Color(hex: 0xD62828).opacity(0.20)
                               : (lit ? accent.opacity(0.18) : Skin.live.card)))
                .clipShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
                .overlay(RoundedRectangle(cornerRadius: 22, style: .continuous)
                    .stroke(isRight ? Color(hex: 0x3E9B4F)
                            : (isWrong ? Color(hex: 0xD62828)
                               : (lit ? accent : Skin.live.cardInk.opacity(0.12))),
                            lineWidth: (isRight || isWrong || lit) ? 4 : 1))
                .scaleEffect(lit || isRight ? 1.06 : 1)
                .offset(x: isWrong ? -7 : 0)
                .shadow(color: .black.opacity(0.06), radius: 4, y: 2)
        }
        .buttonStyle(.plain)
        // The right answer keeps full strength (not dimmed with the rest while the
        // next round is chosen), so it never looks grayed out under its green ring.
        .disabled((!armed || out || right != nil) && !isRight)
        // On the button, not inside its label: see QuizView.choice.
        .grayscale(out && !isWrong ? 0.9 : 0)
        .opacity(out && !isWrong ? 0.35 : (armed || lit || isRight ? 1 : 0.6))
        .accessibilityLabel(p.word)
        .animation(.spring(response: 0.3, dampingFraction: 0.7), value: lit)
        .animation(.spring(response: 0.3, dampingFraction: 0.7), value: armed)
    }

    private func pick(_ p: Pic, in round: Round) {
        guard armed, right == nil, !ruledOut.contains(p.word) else { return }
        if p == round.answer {
            armed = false
            withAnimation(.spring(response: 0.3, dampingFraction: 0.6)) { right = p.word }
            Buzz.yes()
            Voice.shared.chime()
            progress.rhymeGot()
            session?.scored()
            // Say the pair together — "cat, bat" — so the rhyme itself is the reward.
            later(0.35) {
                Voice.shared.say("\(round.target.word), \(p.word)")
            }
            later(2.2) {
                // That was the step's last: the session moves on, so no next question.
                guard session?.finished != true else { return }
                withAnimation(.easeInOut(duration: 0.25)) { right = nil; deal() }
            }
        } else {
            Voice.shared.say(p.word)
            Buzz.no()
            withAnimation(.default.repeatCount(3, autoreverses: true).speed(6)) { flash = p.word }
            later(0.45) {
                withAnimation(.easeOut(duration: 0.25)) { flash = nil; _ = ruledOut.insert(p.word) }
            }
        }
    }

    private func deal() {
        let sets = c.rhymeSets ?? []
        guard let fam = sets.filter({ $0.words.count >= 2 }).dealtElement("rhyme.family") else { return }
        let pair = Array(fam.words.dealt("rhyme.pair").prefix(2))
        // Decoys from OTHER families, so they share no rime with the target.
        let others = sets.filter { $0 != fam }.flatMap(\.words)
        let n = min(max(settings.rhymeChoices, 2), 4)
        let decoys = Array(others.dealt("rhyme.decoys").prefix(n - 1))
        let r = Round(target: pair[0], answer: pair[1], choices: (decoys + [pair[1]]).dealt("rhyme.choices"))
        round = r
        ruledOut = []; armed = false; flash = nil; naming = nil
        generation += 1
        let gen = generation
        let ask = !asked
        asked = true
        later(0.35) {
            Voice.shared.say(ask ? "What rhymes with \(r.target.word)?" : r.target.word) { name(r.choices, 0, gen) }
        }
    }

    /// Name each choice in turn as it lights up, then hand over to the child.
    private func name(_ choices: [Pic], _ i: Int, _ gen: Int) {
        guard gen == generation, live else { return }
        guard i < choices.count else {
            withAnimation { naming = nil; armed = true }
            return
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + (i == 0 ? 0.5 : 0.25)) {
            guard gen == generation, live else { return }
            withAnimation { naming = choices[i].word }
            Voice.shared.say(choices[i].word) { name(choices, i + 1, gen) }
        }
    }
}
