import SwiftUI

// The ear before the eye. Hearing the separate sounds inside a spoken word is the
// skill that predicts reading best of all, and it comes BEFORE letters — so nothing
// here is printed. Two games on one engine:
//
//   • Sound Hunt: the app says a word one sound at a time — /d/ … /o/ … /g/ — and
//     the child taps the dog. That is oral blending, the exact move reading needs,
//     with the letters taken away.
//   • First Sound: "/m/ … which one starts with /m/?" — the child taps the moon.
//
// Like Find It, a wrong tap is only ruled out, never scolded. Both need the phoneme
// clips, so home only offers them once the clips are bundled.
struct SoundGameView: View {
    enum Mode { case blend, first }
    let mode: Mode
    /// In a Play session: only words starting with these letters' sounds.
    var only: [String]? = nil

    @Environment(Progress.self) private var progress
    @Environment(Settings.self) private var settings
    @Environment(\.dismiss) private var dismiss
    /// iPhone in landscape: everything must fit in ~400pt of height.
    @Environment(\.verticalSizeClass) private var vClass
    private var compact: Bool { vClass == .compact }
    @Environment(\.session) private var session
    private let c = ReadingContent.shared
    private var accent: Color { mode == .blend ? Color(hex: 0x2E7D6E) : Color(hex: 0xC8433A) }
    typealias Word = ReadingContent.Word

    struct Round: Equatable { let answer: Word; let choices: [Word] }

    @State private var round: Round?
    @State private var right: String?
    @State private var flash: String?
    @State private var ruledOut: Set<String> = []
    @State private var armed = false
    @State private var lit = false
    @State private var generation = 0
    @State private var asked = false
    /// Off once the game leaves the screen; with `session.over`, it stops anything
    /// still queued (the next deal, its prompt chain) from talking over what comes next.
    @State private var alive = true
    private var live: Bool { alive && session?.over != true }
    private func later(_ s: Double, _ run: @escaping () -> Void) {
        DispatchQueue.main.asyncAfter(deadline: .now() + s) { if live { run() } }
    }

    /// Words with a picture, from the early levels — short enough to hold in the
    /// ear, and every one is a thing a child can point at.
    private var bank: [Word] {
        // Only words whose every sound has a recording — the prompt is built from them.
        c.words.filter { w in
            w.image != nil && ["CVC", "Digraphs", "Blends"].contains(w.level)
                && c.sounds(of: w).allSatisfy { $0.phoneme == "_" || Voice.shared.hasPhoneme($0.phoneme) }
        }
    }
    /// The words that may be the ANSWER: in a session, only the letters being learnt.
    private var answers: [Word] {
        guard let only else { return bank }
        let wanted = Set(only.compactMap { l in c.letters.first { $0.lower == l }.map { c.phoneme(of: $0) } })
        let a = bank.filter { wanted.contains(first($0)) }
        return a.count >= 2 ? a : bank
    }

    var body: some View {
        GeometryReader { geo in
        // Choice pictures sized from the screen: big on an iPad, never lost in space.
        let cols = CGFloat(max(round?.choices.count ?? 2, 2) > 2 ? 3 : 2)
        let tile = min((geo.size.width - 36 - 12 * (cols - 1)) / cols, compact ? 130 : 260)
        VStack(spacing: 0) {
            if let round {
                prompt(round).padding(.top, compact ? 6 : 60)
                Spacer(minLength: 18)
                let cols = round.choices.count > 2 ? 3 : 2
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
        .onDisappear { alive = false; generation += 1; Voice.shared.cancelSoundOut() }
    }

    /// An ear, not a word: tap it to hear the prompt again.
    private func prompt(_ round: Round) -> some View {
        Button { if armed { play(round, generation) } } label: {
            Image(systemName: mode == .blend ? "ear.fill" : "waveform")
                .font(.system(size: compact ? 40 : 64, weight: .semibold))
                .foregroundStyle(accent)
                .frame(width: compact ? 96 : 150, height: compact ? 96 : 150)
                .background(Skin.live.card, in: Circle())
                .overlay(Circle().stroke(accent.opacity(lit ? 0.9 : 0.15), lineWidth: lit ? 6 : 2))
                .scaleEffect(lit ? 1.08 : 1)
                .shadow(color: .black.opacity(0.08), radius: 6, y: 3)
                .animation(.spring(response: 0.25, dampingFraction: 0.6), value: lit)
        }
        .buttonStyle(.plain)
        .accessibilityLabel("Hear it again")
    }

    private func choice(_ w: Word, in round: Round, size: CGFloat) -> some View {
        let isRight = right == w.word, isWrong = flash == w.word, out = ruledOut.contains(w.word)
        return Button { pick(w, in: round) } label: {
            Text(w.image ?? "").font(.system(size: size))
                .frame(maxWidth: .infinity)
                .padding(.vertical, size * 0.3)
                .background(isRight ? Color(hex: 0x3E9B4F).opacity(0.22)
                            : (isWrong ? Color(hex: 0xD62828).opacity(0.20) : Skin.live.card))
                .clipShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
                .overlay(RoundedRectangle(cornerRadius: 22, style: .continuous)
                    .stroke(isRight ? Color(hex: 0x3E9B4F)
                            : (isWrong ? Color(hex: 0xD62828) : Skin.live.cardInk.opacity(0.12)),
                            lineWidth: (isRight || isWrong) ? 4 : 1))
                .scaleEffect(isRight ? 1.06 : 1)
                .offset(x: isWrong ? -7 : 0)
        }
        .buttonStyle(.plain)
        // The right answer keeps full strength (not dimmed with the rest while the
        // next round is chosen), so it never looks grayed out under its green ring.
        .disabled((!armed || out || right != nil) && !isRight)
        // On the button, not inside its label: see QuizView.choice.
        .grayscale(out && !isWrong ? 0.9 : 0)
        .opacity(out && !isWrong ? 0.35 : (armed || isRight ? 1 : 0.6))
        .accessibilityLabel(w.word)
        .animation(.spring(response: 0.3, dampingFraction: 0.7), value: armed)
    }

    private func pick(_ w: Word, in round: Round) {
        guard armed, right == nil, !ruledOut.contains(w.word) else { return }
        if w == round.answer {
            armed = false
            withAnimation(.spring(response: 0.3, dampingFraction: 0.6)) { right = w.word }
            Buzz.yes()
            Voice.shared.chime()
            progress.knewWord(w.word)
            progress.answeredQuiz()
            if mode == .first { progress.heardFirstSound(first(w)) } else { progress.blended() }
            session?.scored()
            later(0.3) { Voice.shared.say(w.word) }
            later(1.8) {
                // That was the step's last: the session moves on, so no next question.
                guard session?.finished != true else { return }
                withAnimation(.easeInOut(duration: 0.25)) { right = nil; deal() }
            }
        } else {
            Voice.shared.say(w.word)
            Buzz.no()
            withAnimation(.default.repeatCount(3, autoreverses: true).speed(6)) { flash = w.word }
            later(0.45) {
                withAnimation(.easeOut(duration: 0.25)) { flash = nil; _ = ruledOut.insert(w.word) }
            }
        }
    }

    private func first(_ w: Word) -> String { c.sounds(of: w).first?.phoneme ?? "" }

    private func deal() {
        guard let answer = (mode == .first ? answers : bank).dealtElement("sound.answer") else { return }
        let n = min(max(settings.quizChoices, 2), 3)
        let aSounds = c.sounds(of: answer).map(\.phoneme)
        let others = bank.filter { $0 != answer && $0.image != answer.image }
        let decoys: [Word]
        if mode == .first {
            // Decoys that start with a different sound, so exactly one choice is right.
            decoys = Array(others.filter { c.sounds(of: $0).first?.phoneme != aSounds.first }
                .dealt("sound.decoys").prefix(n - 1))
        } else {
            // Blending: decoys that SHARE the first sound (dog / doll / duck), so the
            // first sound alone can't give it away — the whole word has to be put
            // together. Topped up with any other word when the bank runs short.
            let same = others.filter { w in
                let s = c.sounds(of: w).map(\.phoneme)
                return s.first == aSounds.first && s != aSounds
            }.dealt("sound.same")
            let rest = others.filter { c.sounds(of: $0).map(\.phoneme) != aSounds && !same.contains($0) }.dealt("sound.rest")
            decoys = Array((same + rest).prefix(n - 1))
        }
        let r = Round(answer: answer, choices: (Array(decoys) + [answer]).dealt("sound.choices"))
        round = r
        ruledOut = []; armed = false; flash = nil
        generation += 1
        let gen = generation
        later(0.4) { play(r, gen) }
    }

    /// The prompt: each sound with a clear gap (blend), or the first sound twice.
    private func play(_ r: Round, _ gen: Int) {
        armed = false
        let ids: [String] = mode == .blend
            ? c.sounds(of: r.answer).map(\.phoneme).filter { $0 != "_" }
            : [first(r.answer), first(r.answer)]
        func step(_ i: Int) {
            guard gen == generation, live else { return }
            guard i < ids.count else {
                lit = false
                withAnimation { armed = true }
                return
            }
            lit = true
            Voice.shared.phoneme(ids[i]) {
                lit = false
                DispatchQueue.main.asyncAfter(deadline: .now() + (mode == .blend ? 0.45 : 0.6)) { step(i + 1) }
            }
        }
        if !asked {
            asked = true
            Voice.shared.say(mode == .blend ? "Listen to the sounds. Which one is it?" : "Which one starts with") {
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.2) { step(0) }
            }
        } else {
            step(0)
        }
    }
}
