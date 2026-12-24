import SwiftUI

// Building a word, the mirror of reading it — and the bridge to writing. A picture
// (or, for a word with no picture, just its sound), one slot per GRAPHEME, and a
// tray of grapheme tiles: "sh" and "ck" are one tile each, because they are one
// sound each. Every tile says its sound when touched, so the child spells by ear
// rather than from memorised letter strings. Only the right tile for the next slot
// locks in; a wrong one says its sound and stays in the tray. Tapping the glowing
// slot plays the sound it wants — help, never a telling-off.
//
// Words come only from the decodable list, in level order (cat before ship before
// cake), so a beginner never meets "knife".

struct SpellView: View {
    /// In a Play session: only this level's words.
    var level: String? = nil
    @Environment(Progress.self) private var progress
    @Environment(Settings.self) private var settings
    @Environment(\.dismiss) private var dismiss
    @Environment(\.session) private var session
    private let c = ReadingContent.shared
    private let accent = Color(hex: 0xC98A3E)
    typealias Sound = (grapheme: String, phoneme: String)

    @State private var pool: [ReadingContent.Word] = []
    @State private var index = 0
    @State private var placed = 0
    @State private var tray: [Tile] = []
    @State private var done = false
    @State private var wrongTile: UUID?
    @State private var shake: CGFloat = 0
    @State private var active: Int?
    /// Which round is on screen: a skip during the cheer must not let the old
    /// round's "next word" skip a second one.
    @State private var roundToken = 0
    /// Off once the game leaves the screen; with `session.over`, it stops the
    /// read-back still queued from talking over what comes next.
    @State private var alive = true
    private var live: Bool { alive && session?.over != true }
    /// A built word not yet counted toward the session: it counts once its read-back
    /// has finished (or the child skips on), so the step never ends — and "up next"
    /// never starts — while the word is still being sounded out.
    @State private var unscored = false

    struct Tile: Identifiable { let id = UUID(); let grapheme: String; let phoneme: String }

    private var round: ReadingContent.Word? { pool.isEmpty ? nil : pool[index % pool.count] }
    private var sounds: [Sound] { round.map { c.sounds(of: $0) } ?? [] }

    var body: some View {
        GeometryReader { geo in
        // Everything scales with the screen: a phone is the baseline, an iPad up to 1.7×.
        let k = min(max(geo.size.width / 393, 1), 1.7)
        let short = geo.size.height < 520          // iPhone landscape: squeeze vertically
        ZStack {
            Skin.current.appGround.ignoresSafeArea()
            if let round {
                VStack(spacing: short ? 10 : 26) {
                    Spacer(minLength: 0)
                    Button { say() } label: {
                        if let img = round.image {
                            Text(img).font(.system(size: short ? 64 : 116 * k))
                        } else {
                            Image(systemName: "speaker.wave.2.circle.fill")
                                .font(.system(size: 96)).foregroundStyle(accent)
                        }
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Hear the word")

                    slots(k)
                    Spacer(minLength: 0)
                    trayView(k, width: geo.size.width - 40, short: short)
                }
                // In a Play session, clear of its skip button and dots along the
                // bottom edge (skip covered the last letter tile).
                .padding(.horizontal, 20).padding(.top, 20).padding(.bottom, session == nil ? 20 : 44)
                .overlay { if done { ReadItCelebration(accent: accent).allowsHitTesting(false) } }
            }
        }
        // Pinned to the screen: the tray's padded row can be a few points wider than
        // it, and a GeometryReader puts an oversized child at its leading edge, which
        // pushed the whole game right of centre.
        .frame(width: geo.size.width, height: geo.size.height)
        }
        .overlay(alignment: .topLeading) {
            BackChevron { dismiss() }.padding(.leading, 10).padding(.top, 6)
        }
        .overlay(alignment: .topTrailing) {
            Button { skip() } label: {
                Image(systemName: "arrow.right").font(.system(size: 16, weight: .semibold))
                    .foregroundStyle(Skin.live.cardInk).frame(width: 42, height: 42).contentShape(Circle())
            }
            .buttonStyle(.plain).modifier(GlassCircle()).padding(.trailing, 10).padding(.top, 6)
            .accessibilityLabel("Next word")
        }
        .toolbar(.hidden, for: .navigationBar)
        .noBackSwipe()
        .onAppear { alive = true; if pool.isEmpty { makePool() } }
        .onDisappear { alive = false; Voice.shared.cancelSoundOut() }
    }

    private func slots(_ k: CGFloat) -> some View {
        HStack(spacing: 8 * k) {
            ForEach(Array(sounds.enumerated()), id: \.offset) { i, s in
                let next = i == placed && !done
                let wide = s.grapheme.count > 1
                Button { if next { Voice.shared.phoneme(s.phoneme) } } label: {
                    ZStack {
                        RoundedRectangle(cornerRadius: 12, style: .continuous)
                            .fill(i == active ? Theme.go.opacity(0.18) : Skin.live.card)
                            .frame(width: (wide ? 78 : 56) * k, height: 64 * k)
                            .overlay(RoundedRectangle(cornerRadius: 12, style: .continuous)
                                .stroke(next ? accent : (i == active ? Theme.go : Skin.live.cardEdge),
                                        lineWidth: next || i == active ? 2.5 : 1.5))
                        if i < placed {
                            phonicsParts([s], active: nil, size: 34 * k)
                        }
                    }
                }
                .buttonStyle(.plain)
                // Not `.disabled`: a disabled button is dimmed, and a placed letter (and
                // the finished word as it is sounded out) must stay at full strength.
                // Only the empty slots waiting their turn are dimmed.
                .allowsHitTesting(next)
                .opacity(next || i < placed ? 1 : 0.54)
                .accessibilityLabel(next ? "Hear the next sound" : (i < placed ? s.grapheme : ""))
            }
        }
    }

    private func trayView(_ k: CGFloat, width: CGFloat, short: Bool) -> some View {
        // A fixed number of columns, so a short tray sits centred, not hugging the left —
        // and tiles that shrink to fit, so the last one is never cut off. In landscape
        // the whole tray goes on one row.
        let cols = max(1, min(tray.count, short ? 8 : 5))
        let gap = 12 * k
        let tw = min(72 * k, (width - gap * CGFloat(cols - 1)) / CGFloat(cols))
        // Rows of `cols`, each centred, so a short last row (seven letters: five and
        // two) sits in the middle like every other tray.
        let rows = stride(from: 0, to: tray.count, by: cols).map { Array(tray[$0 ..< min($0 + cols, tray.count)]) }
        return VStack(spacing: gap) {
          ForEach(rows.indices, id: \.self) { r in
           HStack(spacing: gap) {
            ForEach(rows[r]) { tile in
                Button { tap(tile) } label: {
                    phonics(tile.grapheme, size: 32 * tw / 72)
                        .frame(width: tw, height: tw * 0.92)
                        .background(Skin.live.card, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
                        .overlay(RoundedRectangle(cornerRadius: 14, style: .continuous)
                            .stroke(accent.opacity(0.45), lineWidth: 1.5))
                        .shadow(color: .black.opacity(0.06), radius: 4, y: 2)
                }
                .buttonStyle(.plain)
                .modifier(Shake(animatableData: wrongTile == tile.id ? shake : 0))
            }
           }
          }
        }
        .padding(.horizontal, 6)
    }

    private func tap(_ tile: Tile) {
        guard !done, placed < sounds.count else { return }
        let want = sounds[placed]
        // A silent letter has no sound of its own; its tile says nothing.
        if tile.phoneme != "_" { Voice.shared.phoneme(tile.phoneme) }
        if tile.grapheme.lowercased() == want.grapheme.lowercased() {
            withAnimation(.spring(response: 0.3, dampingFraction: 0.6)) {
                placed += 1
                tray.removeAll { $0.id == tile.id }
            }
            Buzz.pick()
            if placed == sounds.count { finish() }
        } else {
            Buzz.no()
            wrongTile = tile.id; shake = 0
            withAnimation(.linear(duration: 0.45)) { shake = 1 }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) { wrongTile = nil; shake = 0 }
        }
    }

    private func finish() {
        done = true
        guard let w = round else { return }
        progress.spelledWord(w.word)
        unscored = true
        let token = roundToken
        // Read back what was built — each sound lit in its slot, then the word.
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) {
            guard live, token == roundToken else { return }
            let cheer = {
                scoreBuilt()
                Buzz.yes()
                Voice.shared.celebrate()
                DispatchQueue.main.asyncAfter(deadline: .now() + 1.3) {
                    if live && token == roundToken && session?.finished != true { index += 1; setupRound() }
                }
            }
            if Voice.shared.hasAnyLetterAudio {
                Voice.shared.soundOut(sounds, word: w.word,
                                      onStep: { i in withAnimation { active = i } }, then: cheer)
            } else {
                Voice.shared.say(w.word); cheer()
            }
        }
    }

    private func scoreBuilt() {
        guard unscored else { return }
        unscored = false
        session?.scored()
    }

    private func skip() { Voice.shared.cancelSoundOut(); scoreBuilt(); index += 1; setupRound() }
    private func say() { if let w = round?.word { Voice.shared.say(w) } }

    private func makePool() {
        // Level order (CVC, digraphs, blends …), shuffled within a level; inflected
        // endings are left out — "jumping" is a reading word, not a spelling one.
        let order = c.wordLevels
        let spellable = c.words.filter { $0.level != "Endings" && $0.parts != nil && (level == nil || $0.level == level) }
        pool = shuffledWithin(spellable, key: "spell") { order.firstIndex(of: $0.level) ?? 9 }
        setupRound()
    }

    private func setupRound() {
        roundToken += 1
        placed = 0; done = false; wrongTile = nil; active = nil
        guard let round else { return }
        let mine = sounds
        let own = Set(mine.map { $0.grapheme.lowercased() })
        // Decoys from graphemes already met at this level or before, the same kind
        // as the word's own (a digraph word gets a digraph decoy), and always one
        // vowel when there's room so a vowel slot isn't a giveaway.
        let lv = c.wordLevels.firstIndex(of: round.level) ?? 0
        var bank: [Sound] = []
        var seen = Set<String>()
        for w in c.words where (c.wordLevels.firstIndex(of: w.level) ?? 9) <= lv {
            for s in c.sounds(of: w) where s.phoneme != "_" {
                let g = s.grapheme.lowercased()
                if !own.contains(g), seen.insert(g).inserted { bank.append((g, s.phoneme)) }
            }
        }
        let vowels = Set("aeiou")
        let isVowel: (Sound) -> Bool = { $0.grapheme.allSatisfy { vowels.contains($0) } }
        var decoys: [Sound] = []
        let n = settings.spellDecoys
        if n > 0, let v = bank.filter(isVowel).dealtElement("spell.vowel") { decoys.append(v) }
        if mine.contains(where: { $0.grapheme.count > 1 }),
           let d = bank.filter({ $0.grapheme.count > 1 && !isVowel($0) }).dealtElement("spell.digraph") {
            decoys.append(d)
        }
        for s in bank.dealt("spell.bank") where decoys.count < n && !decoys.contains(where: { $0.grapheme == s.grapheme }) {
            decoys.append(s)
        }
        tray = (mine + decoys.prefix(max(n, decoys.count > n ? n : decoys.count)))
            .map { Tile(grapheme: $0.grapheme, phoneme: $0.phoneme) }.dealt("spell.tray")
        say()
    }
}

/// A short side-to-side shake, for a tile tapped out of turn.
struct Shake: GeometryEffect {
    var travel: CGFloat = 8
    var shakes: CGFloat = 3
    var animatableData: CGFloat

    func effectValue(size: CGSize) -> ProjectionTransform {
        ProjectionTransform(CGAffineTransform(translationX: travel * sin(animatableData * .pi * shakes), y: 0))
    }
}
