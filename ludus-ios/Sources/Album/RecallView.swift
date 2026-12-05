import SwiftUI

// MARK: - Answering a card's question (gilding a grey card, or polishing tarnished ones)
//
// The question is spoken (and the choices too, when any of them is only words). 2 picture choices for a
// child new to the arcade, up to 4 later (`Album.choiceCount`). A right answer turns the card gold with
// a flip and reads its fact. A miss is gentle: no buzzer — the right answer lights up and is read out,
// and the card can be tried again after the next game. A polishing round asks up to five tarnished
// cards in a row and pays 2 silver for each one polished.

struct RecallView: View {
    @ObservedObject var book: AlbumBook
    let request: RecallRequest
    let onDone: () -> Void

    @State private var index = 0
    @State private var choices: [AlbumChoice] = []
    @State private var picked: AlbumChoice?
    @State private var flipped = false
    @State private var right = 0
    @State private var finished = false
    @State private var burst = 0

    private var card: AlbumCard { request.cards[min(index, request.cards.count - 1)] }
    private var answered: Bool { picked != nil }
    private var gotIt: Bool { picked == card.a }

    var body: some View {
        ZStack {
            ZStack {
                Rectangle().fill(.ultraThinMaterial).environment(\.colorScheme, .dark)
                Color(hex: 0x1a0805).opacity(0.86)
            }
            .ignoresSafeArea()
            if finished { summary } else { question }
        }
        .onAppear {
            deal()
            #if DEBUG
            // LUDUS_RECALL_ANSWER=right|wrong answers the first question by itself (for screenshots).
            if let a = ProcessInfo.processInfo.environment["LUDUS_RECALL_ANSWER"] {
                DispatchQueue.main.asyncAfter(deadline: .now() + 1.5) {
                    pick(a == "right" ? card.a : (choices.first { $0 != card.a } ?? card.a))
                }
            }
            #endif
        }
    }

    // MARK: The question

    private var heading: String {
        if request.polish { return request.cards.count > 1 ? "Polish \(index + 1) of \(request.cards.count)" : "Polish this card" }
        return request.justBought ? "It's yours! Now make it gold" : "Make it gold"
    }

    private var look: CardLook {
        if flipped { return .gold }
        return request.polish ? .tarnished : .grey
    }

    private var question: some View {
        VStack(spacing: 14) {
            HStack {
                Text(heading.uppercased()).font(luCinzel(14, bold: true)).tracking(1.4).foregroundStyle(Fr.gold)
                Spacer()
                Button(action: close) {
                    Image(systemName: "xmark").font(.system(size: 16, weight: .heavy)).foregroundStyle(Fr.parchment.opacity(0.8))
                        .frame(width: 44, height: 44).background(Circle().fill(Color.white.opacity(0.12)))
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Close")
            }
            // Face down while asking (its picture and name would give the answer away); it turns over
            // when answered — gold if right.
            ZStack {
                CardBack(width: 132).opacity(answered ? 0 : 1)
                AlbumCardView(card: card, look: look, width: 132)
                    .rotation3DEffect(.degrees(180), axis: (x: 0, y: 1, z: 0))
                    .opacity(answered ? 1 : 0)
            }
            .rotation3DEffect(.degrees(answered ? 180 : 0), axis: (x: 0, y: 1, z: 0), perspective: 0.4)
            .overlay { if burst > 0 { SparkleBurst().id(burst).allowsHitTesting(false) } }
            .animation(.spring(response: 0.55, dampingFraction: 0.8), value: answered)
            if !answered {
                HStack(alignment: .top, spacing: 10) {
                    Text(card.q).font(luGaramond(21, semibold: true)).foregroundStyle(Fr.parchment)
                        .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                    speaker { speakQuestion() }
                }
                .padding(.horizontal, 6)
                choiceGrid
            } else {
                result
            }
            Spacer(minLength: 0)
        }
        .padding(.horizontal, 18).padding(.top, 10)
        .frame(maxWidth: 560)
    }

    private var choiceGrid: some View {
        let cols = choices.count <= 2 ? 2 : 2
        return LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 12), count: cols), spacing: 12) {
            ForEach(choices, id: \.self) { ch in
                Button { pick(ch) } label: { ChoiceTile(choice: ch, tall: choices.count <= 2, hideLabel: !ch.pic.isEmpty && choices.contains(where: namedInQuestion)) }
                    .buttonStyle(AlbumPress())
            }
        }
    }

    private var result: some View {
        VStack(spacing: 12) {
            HStack(spacing: 8) {
                Image(systemName: gotIt ? "checkmark.seal.fill" : "lightbulb.fill")
                    .font(.system(size: 22, weight: .bold)).foregroundStyle(gotIt ? Color(hex: 0x8fd18a) : Fr.gold)
                Text(gotIt ? (request.polish ? "Shining again! +\(Album.polishPay) silver" : "Yes! It's gold!") : "It's \(card.a.text).")
                    .font(luCinzel(19, bold: true)).foregroundStyle(Fr.parchment)
                    .multilineTextAlignment(.center)
            }
            if !gotIt {
                ChoiceTile(choice: card.a, tall: false, mark: .right).frame(maxWidth: 220)
            }
            HStack(alignment: .top, spacing: 10) {
                Text(card.fact).font(luGaramond(19, semibold: true)).foregroundStyle(Fr.parchment.opacity(0.92))
                    .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                speaker { AlbumVoice.say(card.fact) }
            }
            if !gotIt && !request.polish {
                Text("No coins lost. Try this card again after your next game!")
                    .font(luGaramond(15, semibold: true)).foregroundStyle(Fr.gold)
                    .multilineTextAlignment(.center)
            }
            if pageJustCompleted {
                Text("★ Page complete — the room is gilded! ★").font(luCinzel(15, bold: true)).foregroundStyle(Color(hex: 0xffe07a))
            }
            Button(action: next) {
                Text(index + 1 < request.cards.count ? "NEXT CARD" : "DONE").font(luCinzel(16, bold: true)).tracking(1)
                    .foregroundStyle(Fr.frameDeep).padding(.horizontal, 34).frame(height: 52)
                    .background(Capsule().fill(Fr.gold))
            }
            .buttonStyle(.plain)
            .padding(.top, 4)
        }
        .transition(.opacity)
    }

    private var polishedWords: String { right == 1 ? "1 card" : "\(right) cards" }

    private var pageJustCompleted: Bool {
        gotIt && !request.polish && book.gildedCount(card.page) == AlbumData.cards(on: card.page).count
    }

    private var summary: some View {
        VStack(spacing: 16) {
            Image(systemName: "sparkles").font(.system(size: 44, weight: .bold)).foregroundStyle(Color(hex: 0xffe07a))
            Text(right == 0 ? "Good try!" : "You polished \(polishedWords)!")
                .font(luCinzel(22, bold: true)).foregroundStyle(Fr.parchment)
            if right > 0 {
                HStack(spacing: 6) {
                    Image("CoinSilver").resizable().frame(width: 26, height: 26)
                    Text("+\(right * Album.polishPay)").font(luCinzel(24, bold: true)).foregroundStyle(Fr.parchment)
                }
            }
            Button(action: close) {
                Text("DONE").font(luCinzel(16, bold: true)).tracking(1).foregroundStyle(Fr.frameDeep)
                    .padding(.horizontal, 34).frame(height: 52).background(Capsule().fill(Fr.gold))
            }
            .buttonStyle(.plain)
        }
    }

    private func speaker(_ action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: "speaker.wave.2.fill").font(.system(size: 17, weight: .bold)).foregroundStyle(Fr.gold)
                .frame(width: 44, height: 44).background(Circle().fill(Color.white.opacity(0.1)))
        }
        .buttonStyle(.plain)
        .accessibilityLabel("Say it again")
    }

    // MARK: Flow

    private func deal() {
        let n = max(2, min(Album.choiceCount, card.w.count + 1))
        choices = ([card.a] + card.w.prefix(n - 1)).shuffled()
        picked = nil; flipped = false
        speakQuestion()
    }

    /// The question names this choice as a whole word ("…the flag of Japan?"; not the C in "Caesar's").
    private func namedInQuestion(_ ch: AlbumChoice) -> Bool { !ch.pic.isEmpty && Album.names(card.q, ch.text) }

    private func speakQuestion() {
        var line = card.q
        if choices.contains(where: { ($0.pic.isEmpty || $0.pic.hasPrefix("n:")) }), !choices.contains(where: namedInQuestion) {
            let words = choices.map(\.text)
            line += " " + words.dropLast().joined(separator: ", ") + (words.count > 1 ? ", or " : "") + (words.last ?? "") + "?"
        }
        AlbumVoice.say(line)
    }

    private func pick(_ ch: AlbumChoice) {
        guard picked == nil else { return }
        let ok = ch == card.a
        withAnimation(.easeOut(duration: 0.2)) { picked = ch }
        book.answer(card, right: ok)
        if ok {
            right += 1
            Sfx.play(.win); Haptics.success()
            flipped = true; burst += 1
            // polishing pays as it goes: 2 silver for each card made to shine again
            if request.polish {
                book.payPolish(Album.polishPay)
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.3) { Sfx.play(.coin) }
            }
            AlbumVoice.say((request.polish ? "Shining again! Two silver coins. " : "Yes! ") + card.fact
                           + (pageJustCompleted ? " And that finishes the page!" : ""))
        } else {
            Sfx.play(.tick); Haptics.light()
            AlbumVoice.say("It's \(card.a.text). \(card.fact)" + (request.polish ? "" : " Try again after your next game!"))
        }
    }

    private func next() {
        if index + 1 < request.cards.count {
            withAnimation(.easeOut(duration: 0.2)) { index += 1 }
            deal()
        } else if request.polish && request.cards.count > 1 {
            withAnimation { finished = true }
            AlbumVoice.say(right == 0 ? "Good try! Polish them another day."
                           : "You polished \(polishedWords)! \(right * Album.polishPay) silver coins.")
        } else {
            close()
        }
    }

    private func close() {
        AlbumVoice.stop()
        onDone()
    }
}

/// One answer: its picture (if any) above its words, on a parchment tile.
struct ChoiceTile: View {
    enum Mark { case none, right }
    let choice: AlbumChoice
    var tall = true
    var mark: Mark = .none
    /// The question names this choice ("Which is the flag of Japan?"): show only its picture.
    var hideLabel = false
    var body: some View {
        let hasPic = !choice.pic.isEmpty
        // a number picture already says what its label would ("10" over 10¢)
        let picSaysIt = choice.pic.hasPrefix("n:") && choice.pic.dropFirst(2).contains(choice.text)
        VStack(spacing: 6) {
            if hasPic {
                CardArt(spec: choice.pic, tint: Fr.frame)
                    .frame(height: tall ? (hideLabel || picSaysIt ? 110 : 86) : 60)
                    .colorMultiply(choice.pic.hasPrefix("n:") || choice.pic.hasPrefix("s:") ? Fr.frame : .white)
            }
            if !(hasPic && (hideLabel || picSaysIt)) {
                Text(choice.text)
                    .font(hasPic ? luCinzel(15, bold: true) : luGaramond(choice.text.count < 14 ? 26 : 19, semibold: true))
                    .foregroundStyle(Fr.ink).multilineTextAlignment(.center)
                    .lineLimit(3).minimumScaleFactor(0.7)
            }
        }
        .padding(10)
        .frame(maxWidth: .infinity, minHeight: tall ? 150 : 96)
        .background(RoundedRectangle(cornerRadius: 16).fill(Fr.parchment))
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(mark == .right ? Color(hex: 0x5fb35a) : Fr.gold, lineWidth: mark == .right ? 4 : 2))
        .shadow(color: .black.opacity(0.3), radius: 4, y: 3)
    }
}
