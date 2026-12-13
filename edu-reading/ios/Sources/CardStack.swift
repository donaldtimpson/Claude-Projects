import SwiftUI

// One card, filling the screen. Tap it, or swipe it away. No Next button, no Back
// button, no chips — a child taps whatever is on screen expecting something to
// happen, so anything that isn't the card is a trap.
//
// Everything that used to be a chip (level, variant, category) now either advances
// on its own or lives in the grown-ups' area.
struct CardStack<Content: View>: View {
    let count: Int
    @Binding var index: Int
    var accent: Color
    var onTap: () -> Void
    var onAdvance: (() -> Void)? = nil
    /// A press-and-hold on the card: the grown-up's "they read it" when the
    /// microphone is off. A child taps; holding still for most of a second is an
    /// adult's gesture, so it can't be earned by accident in the normal flow.
    var onHold: (() -> Void)? = nil
    /// A forward step the deck did not ask for: bump this and the current card is
    /// thrown and the next dealt, exactly as a swipe would. Used by the reading deck
    /// to move on by itself once a read word's picture has been shown for a beat.
    var advance: Int = 0
    /// False on decks with nothing to play. Two taps only make sense when the
    /// first one DOES something: with no audio the first tap is silently dead and
    /// the card feels broken, so a single tap moves on instead.
    var speaks: Bool = true
    @ViewBuilder var content: (Int) -> Content

    @Environment(Settings.self) private var settings
    @Environment(Progress.self) private var progress
    @Environment(\.session) private var session
    /// Named so finishing the deck can be credited (the "A Whole Deck" badge).
    var deckName: String? = nil
    private let skin = Skin.current
    @State private var drag: CGSize = .zero
    @State private var pop = false
    @State private var spoke = false      // has this card been tapped once yet
    /// Taps land during the word and are simply thrown away, so a fast tapper
    /// spends half of them replaying the card instead of moving on — which reads
    /// as the card refusing to advance. Ignored until the word has finished.
    @State private var armed = true
    /// Which way the last move went, so the card turns in from the side it came
    /// from: advance and it swings in from the right, go back and from the left.
    @State private var lastDir: Int = 1
    @State private var flyX: CGFloat = 0      // the outgoing card, on its way out
    @State private var flyTilt: Double = 0
    @State private var flying = false
    @State private var turnIn: Double = 0     // the incoming card, edge-on to flat
    @State private var busy = false
    @State private var hinted = false
    @State private var turnTask: DispatchWorkItem?
    /// Set by a hold so the release that ends it isn't also read as a tap.
    @State private var held = false

    var body: some View {
        GeometryReader { geo in
            ZStack {
                // No ground here: the enclosing DeckScreen already lays down one
                // full-screen `skin.ground(accent)` (with its animated Backdrop)
                // behind this whole view. Drawing it again meant two backdrops —
                // two 30fps timelines animating at once (double idle CPU), and the
                // second scene peeking below the dots row as a doubled horizon.
                //
                // There used to be two fanned card-backs behind the top card, for a
                // sense of depth and to say "there is more here". The living backdrop
                // now supplies the depth, and the dots row says how much more — so the
                // backs had become themed clutter competing with the scene. Gone; the
                // single card floats on the world.

                if count > 0 {
                    // Two phases, both driven from step(): the old card is thrown
                    // out in the direction of travel, then the new one is placed
                    // edge-on and turned face up. Done with plain state rather than
                    // a transition, because SwiftUI's remove-and-insert would not
                    // animate the REMOVAL here however it was asked, and a card
                    // that vanishes where it stands reads as no animation at all.
                    content(index % count)
                        // Bigger cards (iPad) get bigger text: decks size their type
                        // from this, so it stays crisp rather than being zoomed.
                        .environment(\.deckScale, DeckScale.for(geo.size))
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                        .modifier(CardSurfaceStyle(skin: skin))
                        .rotation3DEffect(.degrees(turnIn), axis: (x: 0, y: 1, z: 0),
                                          perspective: 0.5)
                        .padding(.horizontal, 26)
                        .padding(.vertical, 24)
                        .offset(x: drag.width + flyX, y: drag.height * 0.2)
                        .rotationEffect(.degrees(Double(drag.width / 30) + flyTilt))
                        .opacity(flying ? 0 : 1)
                        .scaleEffect(pop ? 1.03 : 1)
                        .gesture(
                            DragGesture(minimumDistance: 14)
                                .onChanged { drag = $0.translation }
                                .onEnded { v in
                                    let far = abs(v.translation.width) > geo.size.width * 0.2
                                    let dir = v.translation.width < 0 ? 1 : -1
                                    if far {
                                        drag = .zero
                                        step(dir)
                                    } else {
                                        withAnimation(.spring(response: 0.34, dampingFraction: 0.78)) {
                                            drag = .zero
                                        }
                                    }
                                }
                        )
                        .onTapGesture { tapped() }
                        .simultaneousGesture(
                            LongPressGesture(minimumDuration: 0.8).onEnded { _ in
                                guard let onHold else { return }
                                held = true
                                onHold()
                                withAnimation(.spring(response: 0.2, dampingFraction: 0.45)) { pop = true }
                                DispatchQueue.main.asyncAfter(deadline: .now() + 0.2) {
                                    withAnimation(.spring(response: 0.3, dampingFraction: 0.6)) { pop = false }
                                }
                            }
                        )
                }
            }
            .onAppear { hintOnce(geo.size.width) }
            #if DEBUG
            // Screenshot only: advance on a timer so a turn can be caught mid-move
            // instead of taken on trust. Driven from onReceive rather than a closure
            // captured in onAppear, which freezes the deck at its empty state.
            .onReceive(Timer.publish(every: Self.slow ? 9 : 3.2, on: .main, in: .common)
                        .autoconnect()) { _ in
                if ProcessInfo.processInfo.arguments.contains("-autoflip") { step(1) }
            }
            #endif
            .onChange(of: index) { spoke = false; armed = true; turnTask?.cancel() }
            .onChange(of: advance) { step(1) }
            .onDisappear { turnTask?.cancel() }
        }
    }

    // First tap speaks the card, second tap turns it. Every tap does something, so
    // the app never reads as broken — and a child never has to discover the swipe
    // to keep going.
    /// One place for the turn's timing, and slowed right down for screenshots so a
    /// transient animation can actually be looked at rather than taken on trust.
    static var slow: Bool {
        #if DEBUG
        return ProcessInfo.processInfo.arguments.contains("-slowflip")
        #else
        return false
        #endif
    }
    /// The outgoing card's throw, and how long to wait before dealing the next.
    static var outSecs: Double { slow ? 3.0 : 0.16 }
    static var turn: Animation { .easeOut(duration: slow ? 2.5 : 0.34) }

    private func tapped() {
        if held { held = false; return }
        turnTask?.cancel()
        guard armed else { return }
        guard speaks else {
            onTap()
            step(1)
            return
        }
        if spoke && !settings.autoTurn {
            step(1)
            return
        }
        onTap()
        spoke = true
        armed = false
        // Re-armed when the word finishes, or after a beat if nothing was spoken.
        Voice.shared.whenIdle { armed = true }
        withAnimation(.spring(response: 0.2, dampingFraction: 0.45)) { pop = true }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.16) {
            withAnimation(.spring(response: 0.3, dampingFraction: 0.6)) { pop = false }
        }
        if settings.autoTurn {
            // For a younger child: the card turns itself once the word has finished.
            // Tapping again just replays it and resets the wait, so hammering the
            // card is rewarded rather than punished.
            let t = DispatchWorkItem {
                step(1)
            }
            turnTask = t
            DispatchQueue.main.asyncAfter(deadline: .now() + 1.6, execute: t)
        }
    }

    private func step(_ d: Int) {
        // Snapshot the count. Phase two runs from a closure, and a closure holds
        // the copy of this struct that existed when it was made — reading `count`
        // in there can mean reading a deck that had not loaded yet.
        let n = count
        guard n > 0, !busy else { return }
        // Turning past the last card finishes the deck: in a Play session that ends
        // the activity; otherwise it earns the deck and wraps round.
        if d == 1, index == n - 1 {
            if let session { session.finish(); return }
            if let deckName { progress.finishedDeck(deckName) }
        }
        busy = true
        lastDir = d

        // Phase one: throw the current card out the way it was pushed.
        withAnimation(.easeIn(duration: Self.outSecs)) {
            flyX = CGFloat(-d) * 460
            flyTilt = Double(-d) * 14
            flying = true
        }

        // Phase two: swap, place the next card edge-on, and turn it face up.
        DispatchQueue.main.asyncAfter(deadline: .now() + Self.outSecs) {
            var instant = Transaction(); instant.disablesAnimations = true
            withTransaction(instant) {
                index = (index + d + n) % n
                flyX = 0; flyTilt = 0; flying = false
                turnIn = Double(d) * 90
            }
            onAdvance?()
            withAnimation(Self.turn) { turnIn = 0 }
            DispatchQueue.main.asyncAfter(deadline: .now() + (Self.slow ? 2.6 : 0.36)) { busy = false }
        }
    }

    /// One small slide-and-return when a deck opens: a wordless demonstration that
    /// the card moves sideways. Shown once, never repeated.
    private func hintOnce(_ width: CGFloat) {
        guard !hinted, count > 1 else { return }
        hinted = true
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.7) {
            withAnimation(.easeInOut(duration: 0.42)) { drag = CGSize(width: -46, height: 0) }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.42) {
                withAnimation(.spring(response: 0.5, dampingFraction: 0.62)) { drag = .zero }
            }
        }
    }
}

/// A quiet page indicator. Kids don't read "7 / 22", but a row of dots shows there
/// is more, and shows it shrinking.
/// The progress indicator, and — for the bigger decks — a scrubber. A grown-up can
/// press the row and drag to fly through the deck, watching the card change behind
/// their finger, and release at the card they want to start practising from. A tap
/// jumps straight to that point. It reads as a plain row of dots at rest; the drag
/// is deliberate enough that a child tapping the card never triggers it.
struct Dots: View {
    let count: Int
    @Binding var index: Int
    var accent: Color

    @State private var scrubbing = false

    /// The live position, folded into 0..<count however far `index` has wandered.
    private var pos: Int { count > 0 ? ((index % count) + count) % count : 0 }

    var body: some View {
        let shown = min(count, 14)
        VStack(spacing: 6) {
            // Where you are, shown only while scrubbing so it never clutters the card.
            Text("\(pos + 1) / \(count)")
                .font(.andika(12, bold: true)).monospacedDigit()
                .foregroundStyle(.white)
                .padding(.horizontal, 9).padding(.vertical, 3)
                .background(accent, in: Capsule())
                .opacity(scrubbing ? 1 : 0)

            GeometryReader { geo in
                HStack(spacing: 5) {
                    ForEach(0..<shown, id: \.self) { i in
                        let active = count <= 14 ? i == pos : i == pos * shown / max(count, 1)
                        Circle()
                            .fill(active ? accent : accent.mixed(with: Theme.ground, amount: 0.62))
                            .frame(width: active ? 8 : 6, height: active ? 8 : 6)
                    }
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .contentShape(Rectangle())          // the whole strip is grabbable
                .gesture(scrub(width: geo.size.width))
                .animation(.spring(response: 0.3), value: pos)
            }
            .frame(height: 26)
        }
    }

    private func scrub(width: CGFloat) -> some Gesture {
        // A cushion at each end, so start and finish are reachable a thumb's width in
        // from the screen edge rather than only by dragging fully into the corner.
        let inset: CGFloat = 32
        let usable = max(width - inset * 2, 1)
        return DragGesture(minimumDistance: 0)
            .onChanged { v in
                guard count > 1 else { return }
                let f = min(max((v.location.x - inset) / usable, 0), 1)
                let target = Int((f * CGFloat(count - 1)).rounded())
                if !scrubbing { withAnimation(.easeOut(duration: 0.12)) { scrubbing = true } }
                if target != pos { index = target; Buzz.pick() }
            }
            .onEnded { _ in withAnimation(.easeOut(duration: 0.2)) { scrubbing = false } }
    }
}

/// The celebration. Deliberately small: a pop and a rising glow, no confetti storm,
/// no sound effects layered over the word itself.
struct Sparkle: View {
    let accent: Color
    @State private var go = false
    var body: some View {
        ZStack {
            ForEach(0..<7, id: \.self) { i in
                Circle()
                    .fill(accent)
                    .frame(width: 9, height: 9)
                    .offset(y: go ? -76 : 0)
                    .rotationEffect(.degrees(Double(i) / 7 * 360))
                    .opacity(go ? 0 : 1)
                    .scaleEffect(go ? 0.3 : 1)
            }
        }
        .onAppear {
            withAnimation(.easeOut(duration: 0.75)) { go = true }
        }
        .allowsHitTesting(false)
    }
}

/// A whole deck screen: a tinted ground, one card, and a row of dots. No buttons.
struct DeckScreen<Content: View>: View {
    let title: String
    let count: Int
    @Binding var index: Int
    var accent: Color
    /// Present only on decks where the order carries meaning — counting, and the
    /// teaching order of the letters. Everywhere else there is nothing to be in
    /// order OF, and a control that does nothing is worse than no control.
    var ordered: Binding<Bool>? = nil
    /// See CardStack.speaks — decks with no audio advance on a single tap.
    var speaks: Bool = true
    /// See CardStack.advance — bump to step the deck forward on its own.
    var advance: Int = 0
    @ViewBuilder var content: (Int) -> Content
    var onTap: (Int) -> Void
    var onAdvance: (() -> Void)? = nil
    /// See CardStack.onHold.
    var onHold: ((Int) -> Void)? = nil

    @Environment(\.dismiss) private var dismiss
    private let skin = Skin.current

    /// Present only on decks where the order carries meaning — counting, and the
    /// teaching order of the letters. Everywhere else there is nothing to be in
    /// order OF, and a control that does nothing is worse than no control.


    var body: some View {
        VStack(spacing: 0) {
            CardStack(count: count, index: $index, accent: accent,
                      onTap: { if count > 0 { onTap(index % count) } },
                      onAdvance: onAdvance,
                      onHold: onHold.map { h in { if count > 0 { h(index % count) } } },
                      advance: advance, speaks: speaks, deckName: title) { i in
                content(i)
            }
            Dots(count: count, index: $index, accent: accent)
                .padding(.bottom, 10)
        }
        .background(skin.ground(accent).ignoresSafeArea())
        .overlay(alignment: .topLeading) {
            BackChevron { dismiss() }
                .padding(.leading, 10)
                .padding(.top, 6)
        }
        .overlay(alignment: .topTrailing) {
            if let ordered {
                // Mirrors the back button rather than adding a segmented control:
                // one adult-sized tap target, and the icon says which mode you are
                // in rather than which you would switch to.
                OrderToggle(ordered: ordered)
                    .padding(.trailing, 10)
                    .padding(.top, 6)
            }
        }
        .toolbar(.hidden, for: .navigationBar)
        .noBackSwipe()
    }
}

/// Card numbers are plain integers, but each deck owns a range, so a bare number
/// still says which deck it came from without anyone having to type a letter.
enum CardIds {
    static let photos    = 1        // 1–999
    static let drawings  = 1000     // 1000–1999
    static let words     = 2000     // 2000–2999
    static let sentences = 3000     // 3000–3999
    static let letters   = 4000     // 4000–4099
    static let heart     = 4100     // 4100–4199
    static let blending  = 5000     // 5000–5999
    static let colors    = 6000     // 6000–6099
    static let shapes    = 6100     // 6100–6199
    static let numbers   = 6200     // 6200–6299
}

/// A small stable label so a specific card can be named out loud — "142" rather
/// than "the one that says sit with two children in it". The number comes from the
/// CONTENT order, never the shuffled order, so it means the same thing on every
/// launch and on every device. Toggleable in the grown-ups' area.
struct CardTag: View {
    let id: Int
    @Environment(Settings.self) private var settings
    var body: some View {
        if settings.showCardIds {
            // Verbatim: an interpolated Int is formatted for the locale, so 1010 showed
            // as "1,010" — not the number in card-index.md (Android shows 1010).
            Text(verbatim: String(id))
                .font(.system(size: 11, weight: .medium, design: .monospaced))
                .foregroundStyle(Theme.inkSoft.opacity(0.55))
                .padding(.horizontal, 7).padding(.vertical, 3)
                .background(Theme.ground)
                .clipShape(Capsule())
        }
    }
}

/// One card face for every screen shape: the picture fills everything above a
/// fixed band, and the word sits in the band. One layout, so it cannot render the
/// wrong way round, and a tall card simply yields a taller picture.
///
/// The picture BLEEDS to the card's edges. The earlier version floated a small
/// picture inside a large white card, and that dead white space is what read as
/// flat — not the colours. A flashcard is a picture with a word under it.
struct AdaptiveCard<Art: View, Caption: View>: View {
    /// The picture's width-over-height, when the caller knows it. Given one, the
    /// card takes the full width and its HEIGHT hugs the picture — so a wide photo
    /// makes a short card and there is almost no mat, without cropping anything.
    var aspect: CGFloat? = nil
    @ViewBuilder var art: () -> Art
    @ViewBuilder var caption: () -> Caption

    private let skin = Skin.current

    var body: some View {
        GeometryReader { geo in
            let band = min(max(geo.size.height * 0.21, 66), 118)
            let maxArt = geo.size.height - band
            let artHeight: CGFloat = {
                guard let aspect, aspect > 0 else { return maxArt }
                return min(geo.size.width / aspect, maxArt)
            }()
            VStack(spacing: 0) {
                // The picture area always reaches the word band, so the word sits at
                // the bottom of every card. A wide photo is centred in it, and the
                // space around it is a soft, blurred wash of the same picture —
                // nothing cropped, no blank white.
                ZStack {
                    if artHeight < maxArt - 24 {
                        art()
                            .frame(width: geo.size.width, height: artHeight)
                            .scaleEffect(max(maxArt / max(artHeight, 1), 1) * 1.15)
                            .blur(radius: 30)
                            .opacity(0.45)
                            .allowsHitTesting(false)
                            .accessibilityHidden(true)
                    }
                    art()
                        .frame(width: geo.size.width, height: artHeight)
                        .clipped()
                }
                .frame(width: geo.size.width, height: maxArt)
                .clipped()
                Rectangle().fill(skin.cardEdge).frame(height: 1)
                caption()
                    .frame(width: geo.size.width, height: band)
                    .background(Skin.live.band)
            }
        }
    }
}


/// The way out of a deck. Translucent on purpose: the card fills most of the
/// screen, so a solid disc would punch a hole in the picture.
struct BackChevron: View {
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(systemName: "chevron.left")
                .font(.system(size: 18, weight: .semibold))
                .foregroundStyle(Skin.live.cardInk)
                .frame(width: 42, height: 42)      // a full touch target
                .contentShape(Circle())
        }
        .buttonStyle(.plain)
        .modifier(GlassCircle())
    }
}

struct GlassCircle: ViewModifier {
    func body(content: Content) -> some View {
        if #available(iOS 26.0, *) {
            content.glassEffect(.regular.interactive(), in: .circle)
        } else {
            content
                .background(.ultraThinMaterial, in: Circle())
                .overlay(Circle().stroke(Theme.ink.opacity(0.10), lineWidth: 0.5))
                .shadow(color: .black.opacity(0.10), radius: 4, y: 2)
        }
    }
}


/// In-order or shuffled. Deliberately the same shape and glass as the back button,
/// so the two adult controls read as a pair sitting above the child's card.
struct OrderToggle: View {
    @Binding var ordered: Bool

    var body: some View {
        Button {
            withAnimation(.spring(response: 0.3, dampingFraction: 0.7)) { ordered.toggle() }
        } label: {
            Image(systemName: ordered ? "list.number" : "shuffle")
                .font(.system(size: 16, weight: .semibold))
                .foregroundStyle(Skin.live.cardInk)
                .frame(width: 42, height: 42)
                .contentShape(Circle())
        }
        .buttonStyle(.plain)
        .modifier(GlassCircle())
        .accessibilityLabel(ordered ? "In order" : "Shuffled")
    }
}


/// Half a turn about the vertical axis. Used as a transition, so SwiftUI animates
/// it: at ninety degrees the card is edge-on and invisible, and the fanned card
/// BACK behind it shows through — which is how the back gets revealed by the turn.
struct Flip: ViewModifier {
    let angle: Double
    func body(content: Content) -> some View {
        content.rotation3DEffect(.degrees(angle), axis: (x: 0, y: 1, z: 0), perspective: 0.5)
    }
}


/// How much bigger than a phone card this card is: 1 on a phone, up to 1.6 on an iPad.
enum DeckScale {
    static func `for`(_ size: CGSize) -> CGFloat {
        min(max(min((size.width - 52) / 380, (size.height - 48) / 640), 1), 1.6)
    }
}
private struct DeckScaleKey: EnvironmentKey { static let defaultValue: CGFloat = 1 }
extension EnvironmentValues {
    var deckScale: CGFloat {
        get { self[DeckScaleKey.self] }
        set { self[DeckScaleKey.self] = newValue }
    }
}

/// Reads the deck scale where it's set — inside the card — for a deck's content.
struct DeckScaled<Content: View>: View {
    @Environment(\.deckScale) private var k
    @ViewBuilder let content: (CGFloat) -> Content
    var body: some View { content(k) }
}
