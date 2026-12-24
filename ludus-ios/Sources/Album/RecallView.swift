import SwiftUI

// MARK: - A new card's reveal, and answering its question (gilding a grey card, or polishing)
//
// A card that has just arrived (bought, or a laurel's gift) is SHOWN first: a little fanfare, the
// card face up in full colour with its name, its rarity and its fact, read aloud. "Make it gold!" then
// turns it over and asks its question — spoken, with picture choices: 2 for a child new to the
// arcade, up to 4 later (`Album.choiceCount`). A right answer turns the card over GOLD. A miss is
// gentle: no buzzer — the right answer lights up and is read out, and the card can be tried again
// after the next game. A polishing round asks up to five tarnished cards in a row (no reveal: that's
// the review) and pays 2 silver for each one polished.

struct RecallView: View {
    @ObservedObject var book: AlbumBook
    let request: RecallRequest
    let onDone: () -> Void

    @State private var index = 0
    @State private var choices: [AlbumChoice] = []
    @State private var picked: AlbumChoice?
    @State private var revealing = false
    @State private var right = 0
    @State private var finished = false
    @State private var burst = 0
    @State private var pop = false

    private var card: AlbumCard { request.cards[min(index, request.cards.count - 1)] }
    private var answered: Bool { picked != nil }
    private var gotIt: Bool { picked == card.a }
    private var faceUp: Bool { revealing || answered }

    var body: some View {
        GeometryReader { g in
            let wide = g.size.width > g.size.height && g.size.width >= 700
            ZStack {
                ZStack {
                    Rectangle().fill(.ultraThinMaterial).environment(\.colorScheme, .dark)
                    Color(hex: 0x1a0805).opacity(0.86)
                }
                .ignoresSafeArea()
                if finished { summary } else { content(wide: wide, size: g.size) }
            }
        }
        .onAppear {
            deal()
            #if DEBUG
            // LUDUS_RECALL_ANSWER=right|wrong answers the first question by itself (for screenshots);
            // LUDUS_RECALL_ASK=1 skips straight past the reveal to the question.
            let env = ProcessInfo.processInfo.environment
            if env["LUDUS_RECALL_ASK"] != nil || env["LUDUS_RECALL_ANSWER"] != nil {
                DispatchQueue.main.asyncAfter(deadline: .now() + 1.2) { if revealing { ask() } }
            }
            if let a = env["LUDUS_RECALL_ANSWER"] {
                DispatchQueue.main.asyncAfter(deadline: .now() + 2.6) {
                    pick(a == "right" ? card.a : (choices.first { $0 != card.a } ?? card.a))
                }
            }
            #endif
        }
    }

    // MARK: Layout (upright: one column; a sideways iPad: the card on the left, the words on the right)

    @ViewBuilder private func content(wide: Bool, size: CGSize) -> some View {
        if wide {
            VStack(spacing: 0) {
                topBar.padding(.horizontal, 28).padding(.top, 12)
                HStack(alignment: .center, spacing: 36) {
                    cardStage(width: min(300, size.height * 0.42))
                        .frame(width: size.width * 0.36)
                    words(wide: true)
                        .frame(maxWidth: 600)
                }
                .frame(maxHeight: .infinity)
                .padding(.horizontal, 28)
            }
        } else {
            VStack(spacing: 14) {
                topBar
                cardStage(width: revealing ? min(200, size.width * 0.5) : 132)
                words(wide: false)
                Spacer(minLength: 0)
            }
            .padding(.horizontal, 18).padding(.top, 10)
            .frame(maxWidth: 560)
            .frame(maxWidth: .infinity)
        }
    }

    private var heading: String {
        if request.polish { return request.cards.count > 1 ? "Polish \(index + 1) of \(request.cards.count)" : "Polish this card" }
        if revealing {
            if request.gift { return request.cards.count > 1 ? "Laurel gift \(index + 1) of \(request.cards.count)" : "A gift for your laurel!" }
            return "A new card!"
        }
        return "Make it gold"
    }

    private var topBar: some View {
        HStack {
            Text(heading.uppercased()).font(luCinzel(15, bold: true)).tracking(1.4).foregroundStyle(Fr.gold)
            Spacer()
            Button(action: close) {
                Image(systemName: "xmark").font(.system(size: 16, weight: .heavy)).foregroundStyle(Fr.parchment.opacity(0.8))
                    .frame(width: 44, height: 44).background(Circle().fill(Color.white.opacity(0.12)))
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Close")
        }
    }

    private var look: CardLook {
        if revealing { return .fresh }
        if answered && gotIt { return .gold }
        return request.polish ? .tarnished : .grey
    }

    /// The card: face up while it's being shown or once answered, face down while its question is
    /// asked (its picture and name would give the answer away). Rays turn behind a new card.
    private func cardStage(width: CGFloat) -> some View {
        ZStack {
            ZStack {
                CardBack(width: width).opacity(faceUp ? 0 : 1)
                AlbumCardView(card: card, look: look, width: width)
                    .rotation3DEffect(.degrees(180), axis: (x: 0, y: 1, z: 0))
                    .opacity(faceUp ? 1 : 0)
            }
            .rotation3DEffect(.degrees(faceUp ? 180 : 0), axis: (x: 0, y: 1, z: 0), perspective: 0.4)
            .scaleEffect(pop ? 1 : 0.6)
            .overlay { if burst > 0 { SparkleBurst().id(burst).allowsHitTesting(false) } }
        }
        .frame(width: width, height: width * 1.4)
        .background {
            // drawn behind, outside the card's own size (it never widens the layout)
            if revealing || (answered && gotIt) {
                Rays().frame(width: width * 2.4, height: width * 2.4)
                    .opacity(revealing ? 0.9 : 0.6)
                    .transition(.opacity)
                    .allowsHitTesting(false)
            }
        }
        .animation(.spring(response: 0.55, dampingFraction: 0.8), value: faceUp)
        .animation(.spring(response: 0.5, dampingFraction: 0.6), value: pop)
        .animation(.spring(response: 0.5, dampingFraction: 0.8), value: width)
    }

    @ViewBuilder private func words(wide: Bool) -> some View {
        if revealing {
            reveal
        } else if !answered {
            VStack(spacing: 14) {
                HStack(alignment: .top, spacing: 10) {
                    Text(card.q).font(luGaramond(wide ? 24 : 21, semibold: true)).foregroundStyle(Fr.parchment)
                        .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                    speaker { speakQuestion() }
                }
                .padding(.horizontal, 6)
                choiceGrid(tall: true)
            }
        } else {
            result
        }
    }

    // MARK: The reveal

    private var reveal: some View {
        VStack(spacing: 12) {
            Text(card.name).font(luCinzel(26, bold: true)).foregroundStyle(Color(hex: 0xfff0c2))
                .multilineTextAlignment(.center).minimumScaleFactor(0.7).lineLimit(2)
            RarityTag(tier: card.tier)
            HStack(alignment: .top, spacing: 10) {
                Text(card.fact).font(luGaramond(20, semibold: true)).foregroundStyle(Fr.parchment.opacity(0.95))
                    .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                speaker { AlbumVoice.say("\(card.name). \(card.fact)") }
            }
            Button(action: ask) {
                HStack(spacing: 8) {
                    Text(request.polish ? "POLISH IT" : "MAKE IT GOLD!").font(luCinzel(17, bold: true)).tracking(1)
                    Image(systemName: "arrow.right").font(.system(size: 15, weight: .heavy))
                }
                .foregroundStyle(Fr.frameDeep).padding(.horizontal, 30).frame(height: 54)
                .background(Capsule().fill(LinearGradient(colors: [Color(hex: 0xfff0b0), Fr.gold], startPoint: .top, endPoint: .bottom)))
                .shadow(color: Fr.gold.opacity(0.5), radius: 8)
            }
            .buttonStyle(AlbumPress())
            .padding(.top, 4)
            .accessibilityIdentifier("recall.makeGold")
            Text("Answer its question to turn it gold.")
                .font(luGaramond(15, semibold: true)).foregroundStyle(Fr.gold.opacity(0.9))
        }
        .transition(.opacity)
    }

    // MARK: The question

    private func choiceGrid(tall: Bool) -> some View {
        LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 12), count: 2), spacing: 12) {
            ForEach(choices, id: \.self) { ch in
                Button { pick(ch) } label: { ChoiceTile(choice: ch, tall: tall, hideLabel: !ch.pic.isEmpty && choices.contains(where: namedInQuestion)) }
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
                // every miss shows the right answer, picture and words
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
        .frame(maxWidth: .infinity, maxHeight: .infinity)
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
        var count = Album.choiceCount
        #if DEBUG
        if let k = Int(ProcessInfo.processInfo.environment["LUDUS_CHOICES"] ?? "") { count = k }   // screenshots
        #endif
        let n = max(2, min(count, card.w.count + 1))
        choices = ([card.a] + card.w.prefix(n - 1)).diceShuffled()
        picked = nil
        pop = false
        withAnimation { pop = true }
        if request.justBought || request.gift {
            // the reveal: a fanfare, the card face up, its name and fact read out
            revealing = true
            burst += 1
            Sfx.play(.win); Haptics.success()
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.25) { Sfx.play(.sparkle) }
            AlbumVoice.say((request.gift ? "A gift for winning a laurel! " : "") + "\(card.name)! \(card.fact)")
        } else {
            revealing = false
            speakQuestion()
        }
    }

    /// From the reveal to the question: the card turns over.
    private func ask() {
        guard revealing else { return }
        Sfx.play(.whoosh)
        withAnimation(.easeInOut(duration: 0.3)) { revealing = false }
        speakQuestion()
    }

    /// The question names this choice as a whole word ("…the flag of Japan?"; not the C in "Caesar's").
    private func namedInQuestion(_ ch: AlbumChoice) -> Bool { !ch.pic.isEmpty && Album.names(card.q, ch.text) }

    private func speakQuestion() {
        var line = card.q
        if !choices.contains(where: namedInQuestion) {
            // pictures help, but a pre-reader hears the choices too
            let words = choices.map(\.text)
            line += " " + words.dropLast().joined(separator: ", ") + (words.count > 1 ? ", or " : "") + (words.last ?? "") + "?"
        }
        AlbumVoice.say(line)
    }

    private func pick(_ ch: AlbumChoice) {
        guard picked == nil, !revealing else { return }
        let ok = ch == card.a
        withAnimation(.easeOut(duration: 0.2)) { picked = ch }
        book.answer(card, right: ok)
        if ok {
            right += 1
            Sfx.play(.win); Haptics.success()
            burst += 1
            // polishing pays as it goes: 2 silver for each card made to shine again
            if request.polish {
                book.payPolish(Album.polishPay)
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.3) { Sfx.play(.coin) }
            }
            AlbumVoice.say((request.polish ? "Shining again! Two silver coins. " : "Yes! It's gold! ") + card.fact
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

/// Slow-turning gold rays behind a card being shown off.
struct Rays: View {
    @State private var turn = false
    var body: some View {
        Canvas { ctx, size in
            let c = CGPoint(x: size.width / 2, y: size.height / 2)
            let r = min(size.width, size.height) / 2
            for i in 0..<16 {
                let a = Double(i) / 16 * 2 * .pi
                var p = Path()
                p.move(to: c)
                p.addLine(to: CGPoint(x: c.x + CGFloat(cos(a - 0.09)) * r, y: c.y + CGFloat(sin(a - 0.09)) * r))
                p.addLine(to: CGPoint(x: c.x + CGFloat(cos(a + 0.09)) * r, y: c.y + CGFloat(sin(a + 0.09)) * r))
                p.closeSubpath()
                ctx.fill(p, with: .radialGradient(Gradient(colors: [Color(hex: 0xffe07a).opacity(0.55), .clear]),
                                                  center: c, startRadius: 0, endRadius: r))
            }
        }
        .rotationEffect(.degrees(turn ? 360 : 0))
        .onAppear { withAnimation(.linear(duration: 40).repeatForever(autoreverses: false)) { turn = true } }
    }
}

/// "Common", "Rare"… in the tier's own colour, with its gems.
struct RarityTag: View {
    let tier: CardTier
    var body: some View {
        HStack(spacing: 6) {
            RarityGems(tier: tier, size: 9)
            Text(tier.name.uppercased()).font(luCinzel(12, bold: true)).tracking(1.6)
        }
        .foregroundStyle(CardRarity.ink(tier))
        .padding(.horizontal, 12).padding(.vertical, 5)
        .background(Capsule().fill(Color.black.opacity(0.35)).overlay(Capsule().stroke(CardRarity.ink(tier).opacity(0.7), lineWidth: 1)))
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
                CardArt(spec: choice.pic, tint: Fr.frame, onLight: true)
                    .frame(height: tall ? (hideLabel || picSaysIt ? 110 : 86) : 60)
                    .colorMultiply(choice.pic.hasPrefix("n:") || choice.pic.hasPrefix("s:") || choice.pic.hasPrefix("m:") ? Fr.frame : .white)
            }
            if !(hasPic && (hideLabel || picSaysIt)) {
                Text(choice.text)
                    .font(hasPic ? luCinzel(15, bold: true) : luGaramond(choice.text.count < 14 ? 26 : 19, semibold: true))
                    .foregroundStyle(Fr.ink).multilineTextAlignment(.center)
                    .lineLimit(hasPic ? 2 : 3).minimumScaleFactor(0.7)
            }
        }
        .padding(10)
        .frame(maxWidth: .infinity, minHeight: tall ? 150 : 96, maxHeight: tall ? 150 : 124)
        .background(RoundedRectangle(cornerRadius: 16).fill(Fr.parchment))
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(mark == .right ? Color(hex: 0x5fb35a) : Fr.gold, lineWidth: mark == .right ? 4 : 2))
        .shadow(color: .black.opacity(0.3), radius: 4, y: 3)
    }
}
