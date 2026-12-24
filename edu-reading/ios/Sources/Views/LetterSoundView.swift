import SwiftUI

// Letter Sounds: the app says a sound, the child taps the letter that makes it.
// Sound → symbol is the exact skill a letter step is about, and unlike First Sound
// it needs no picture bank, so it works for every letter — the vowels, x and qu
// included (First Sound's pictured words never start with a vowel, which used to
// leave the very first Play step impossible to finish).
//
// Same manners as every game: a wrong tap is said aloud and set aside, never scolded.
struct LetterSoundView: View {
    /// The letters being learnt (lowercase). Nil = every letter.
    var only: [String]? = nil
    /// Letters already met, used as decoys alongside the set being learnt.
    var known: [String] = []

    @Environment(Progress.self) private var progress
    @Environment(\.dismiss) private var dismiss
    /// iPhone in landscape: everything must fit in ~400pt of height.
    @Environment(\.verticalSizeClass) private var vClass
    private var compact: Bool { vClass == .compact }
    @Environment(\.session) private var session
    private let c = ReadingContent.shared
    private let accent = Color(hex: 0xE0A038)
    typealias Letter = ReadingContent.Letter

    struct Round: Equatable { let answer: Letter; let choices: [Letter] }

    @State private var round: Round?
    @State private var right: String?
    @State private var flash: String?
    @State private var ruledOut: Set<String> = []
    @State private var armed = false
    @State private var lit = false
    @State private var generation = 0
    @State private var lastAnswer: String?
    @State private var narrated = false
    /// Off once the game leaves the screen; with `session.over`, it stops anything
    /// still queued (the next deal, its prompt chain) from talking over what comes next.
    @State private var alive = true
    private var live: Bool { alive && session?.over != true }
    private func later(_ s: Double, _ run: @escaping () -> Void) {
        DispatchQueue.main.asyncAfter(deadline: .now() + s) { if live { run() } }
    }

    private var targets: [Letter] {
        let all = c.letters.filter { Voice.shared.hasPhoneme(c.phoneme(of: $0)) }
        guard let only else { return all }
        let t = all.filter { only.contains($0.lower) }
        return t.isEmpty ? all : t
    }
    private var decoyPool: [Letter] {
        let all = c.letters.filter { Voice.shared.hasPhoneme(c.phoneme(of: $0)) }
        guard only != nil else { return all }
        let pool = all.filter { (only ?? []).contains($0.lower) || known.contains($0.lower) }
        return pool.count >= 3 ? pool : all
    }

    var body: some View {
        GeometryReader { geo in
            let wide = geo.size.width > 600
            VStack(spacing: 0) {
                if let round {
                    prompt(round).padding(.top, compact ? 6 : (wide ? 90 : 64))
                    Spacer(minLength: 20)
                    HStack(spacing: wide ? 28 : 14) {
                        ForEach(round.choices, id: \.lower) {
                            choice($0, in: round, side: min((geo.size.width - 60) / CGFloat(round.choices.count) - 14, compact ? 150 : (wide ? 220 : 150), geo.size.height * 0.42))
                        }
                    }
                    .padding(.horizontal, 18)
                    Spacer(minLength: 30)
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

    private func prompt(_ round: Round) -> some View {
        Button { if armed { play(round, generation, narrate: false) } } label: {
            Image(systemName: "waveform")
                .font(.system(size: compact ? 40 : 60, weight: .semibold))
                .foregroundStyle(accent)
                .frame(width: compact ? 96 : 140, height: compact ? 96 : 140)
                .background(Skin.live.card, in: Circle())
                .overlay(Circle().stroke(accent.opacity(lit ? 0.9 : 0.15), lineWidth: lit ? 6 : 2))
                .scaleEffect(lit ? 1.08 : 1)
                .shadow(color: .black.opacity(0.08), radius: 6, y: 3)
                .animation(.spring(response: 0.25, dampingFraction: 0.6), value: lit)
        }
        .buttonStyle(.plain)
        .accessibilityLabel("Hear the sound again")
    }

    private func choice(_ l: Letter, in round: Round, side: CGFloat) -> some View {
        let isRight = right == l.lower, isWrong = flash == l.lower, out = ruledOut.contains(l.lower)
        return Button { pick(l, in: round) } label: {
            phonics(l.lower, size: side * 0.55)
                .frame(width: side, height: side * 1.1)
                .background(isRight ? Color(hex: 0x3E9B4F).opacity(0.22)
                            : (isWrong ? Color(hex: 0xD62828).opacity(0.20) : Skin.live.card))
                .clipShape(RoundedRectangle(cornerRadius: 26, style: .continuous))
                .overlay(RoundedRectangle(cornerRadius: 26, style: .continuous)
                    .stroke(isRight ? Color(hex: 0x3E9B4F)
                            : (isWrong ? Color(hex: 0xD62828) : Skin.live.cardInk.opacity(0.12)),
                            lineWidth: (isRight || isWrong) ? 4 : 1))
                .shadow(color: .black.opacity(0.06), radius: 5, y: 3)
                .scaleEffect(isRight ? 1.08 : 1)
                .offset(x: isWrong ? -7 : 0)
        }
        .buttonStyle(.plain)
        // The right answer keeps full strength (not dimmed with the rest while the
        // next round is chosen), so it never looks grayed out under its green ring.
        .disabled((!armed || out || right != nil) && !isRight)
        // On the button, not inside its label: see QuizView.choice.
        .opacity(out && !isWrong ? 0.3 : (armed || isRight ? 1 : 0.6))
        .accessibilityLabel("Letter \(l.lower)")
        .animation(.spring(response: 0.3, dampingFraction: 0.7), value: armed)
    }

    private func pick(_ l: Letter, in round: Round) {
        guard armed, right == nil, !ruledOut.contains(l.lower) else { return }
        if l == round.answer {
            armed = false
            withAnimation(.spring(response: 0.3, dampingFraction: 0.6)) { right = l.lower }
            Buzz.yes()
            Voice.shared.chime()
            progress.heardFirstSound(c.phoneme(of: l))
            progress.answeredQuiz()
            session?.scored()
            later(0.35) { Voice.shared.phoneme(c.phoneme(of: l)) }
            later(1.6) {
                // That was the step's last: the session moves on, so no next question.
                guard session?.finished != true else { return }
                withAnimation(.easeInOut(duration: 0.25)) { right = nil; deal() }
            }
        } else {
            // Say what the tapped letter DOES say, so the miss still teaches.
            Voice.shared.phoneme(c.phoneme(of: l))
            Buzz.no()
            withAnimation(.default.repeatCount(3, autoreverses: true).speed(6)) { flash = l.lower }
            later(0.45) {
                withAnimation(.easeOut(duration: 0.25)) { flash = nil; _ = ruledOut.insert(l.lower) }
            }
        }
    }

    private func deal() {
        // Never the same answer twice running — it reads as the game being stuck.
        let pool = targets.filter { $0.lower != lastAnswer }
        // Favour the sounds still short of two right answers — that's what the Play
        // step is waiting for — without ever making the game predictable.
        let needy = pool.filter { (progress.soundHits[c.phoneme(of: $0)] ?? 0) < 2 }
        let from = !needy.isEmpty && Dice.int(in: 0...2, "letter.coin") > 0 ? needy : (pool.isEmpty ? targets : pool)
        guard let answer = from.dealtElement("letter.answer") else { return }
        lastAnswer = answer.lower
        // Two choices while the set is new, three once the child has a few letters.
        let n = known.count + (only?.count ?? 26) >= 8 ? 3 : 2
        let ap = c.phoneme(of: answer)
        let decoys = decoyPool.filter { $0 != answer && c.phoneme(of: $0) != ap }.dealt("letter.decoys").prefix(n - 1)
        let r = Round(answer: answer, choices: (Array(decoys) + [answer]).dealt("letter.choices"))
        round = r
        ruledOut = []; armed = false; flash = nil
        generation += 1
        let gen = generation
        let narrate = !narrated
        narrated = true
        later(0.4) { play(r, gen, narrate: narrate) }
    }

    /// The first round asks in words; after that, just the sound, twice.
    private func play(_ r: Round, _ gen: Int, narrate: Bool) {
        armed = false
        let id = c.phoneme(of: r.answer)
        func sound(_ times: Int) {
            guard gen == generation, live else { return }
            guard times > 0 else { lit = false; withAnimation { armed = true }; return }
            lit = true
            Voice.shared.phoneme(id) {
                lit = false
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.55) { sound(times - 1) }
            }
        }
        if narrate {
            Voice.shared.say("Which letter says") { DispatchQueue.main.asyncAfter(deadline: .now() + 0.15) { sound(2) } }
        } else {
            sound(2)
        }
    }
}
