import SwiftUI

// MARK: - First launch
//
// A brand-new install has nobody named and nothing played. Instead of dropping a 7-year-old onto a
// silent map, the arcade:
//   1. asks — out loud — "What's your name?" on a seal-making card (name, animal, wax colour);
//      a grown-up can skip it;
//   2. points a bobbing hand at the Temple and says "Tap the Temple…", then "Now tap PLAY!" when the
//      traveler arrives. Entering any world ends the tour.
// A player added later (from "Who's playing?") gets step 2 the first time they play. The flag is
// per player (`ludus_onboarded` in their save). Children who were already playing are never toured.
//
// DEBUG: LUDUS_NO_ONBOARD=1 turns it off (UI tests); LUDUS_ONBOARD=1 forces it on (use with the
// empty sandbox LUDUS_DEMO_PLAYERS=0 to see the naming card).

@MainActor
final class Onboarding: ObservableObject {
    static let shared = Onboarding()
    /// `toTemple`: the hand points at the Temple's seal on the map. `toPlay`: the traveler has
    /// arrived and the hand points at PLAY on the arrival card.
    enum Stage { case none, naming, toTemple, toPlay }
    @Published private(set) var stage: Stage = .none

    static let doneKey = "ludus_onboarded"
    /// A grown-up skipped the naming card: don't ask for a name again on the next launch.
    static let namingSkippedKey = "ludus_onboard_naming_skipped"
    /// The tour's hand is up (on the Temple or on PLAY).
    var touring: Bool { stage == .toTemple || stage == .toPlay }

    /// Has this save played anything at all?
    private static var hasProgress: Bool {
        if LudusStore.denarii > 0 { return true }
        return LudusStore.defaults.dictionaryRepresentation().contains { k, v in
            k.hasPrefix("ludus_lvl_") && ((v as? Int) ?? 0) > 0
        }
    }

    /// Decide on launch (and whenever the player changes).
    func start() {
        #if DEBUG
        let env = ProcessInfo.processInfo.environment
        if env["LUDUS_NO_ONBOARD"] != nil { stage = .none; return }
        let forced = env["LUDUS_ONBOARD"] != nil
        if env["LUDUS_ONBOARD"] == "temple" { pointAtTemple(); return }
        if !forced && ["LUDUS_GAME", "LUDUS_SCREEN", "LUDUS_WORLD", "LUDUS_TOUR", "LUDUS_ENTER"].contains(where: { env[$0] != nil }) {
            stage = .none; return
        }
        #else
        let forced = false
        #endif
        let d = LudusStore.defaults
        guard !d.bool(forKey: Self.doneKey) else { stage = .none; return }
        if Self.hasProgress && !forced {
            d.set(true, forKey: Self.doneKey)   // already playing before this existed
            stage = .none
            return
        }
        let profiles = LudusProfiles.shared
        if profiles.all.isEmpty && !d.bool(forKey: Self.namingSkippedKey) {
            stage = .naming
        } else if !profiles.showPicker {
            pointAtTemple()
        } else {
            stage = .none        // the picker is up; we'll be asked again once someone is chosen
        }
    }

    func named() { pointAtTemple() }

    /// "Grown-up? Skip this": skips only the naming — the child still gets the hand to the Temple.
    func skip() {
        LudusStore.defaults.set(true, forKey: Self.namingSkippedKey)
        ShellVoice.stop()
        pointAtTemple()
    }

    private func pointAtTemple() {
        withAnimation(.easeOut(duration: 0.3)) { stage = .toTemple }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.8) {
            guard self.stage == .toTemple else { return }
            let name = LudusProfiles.shared.current?.name
            ShellVoice.say("\(name.map { "Ave, \($0)! " } ?? "")Tap the Temple to play your first game!")
        }
    }

    /// The traveler reached a landmark: the hand moves onto PLAY on its arrival card.
    func arrived(_ subject: String) {
        guard touring else { return }
        withAnimation(.easeOut(duration: 0.25)) { stage = .toPlay }
        ShellVoice.say(subject == "Math" ? "Now tap PLAY!" : "Tap PLAY to go in!")
    }

    /// The arrival card went away without PLAY (closed, scrolled off, another seal tapped): the
    /// hand goes back to the Temple.
    func cardGone() {
        guard stage == .toPlay else { return }
        withAnimation(.easeOut(duration: 0.25)) { stage = .toTemple }
    }

    /// The child went into a world: the tour is done.
    func entered() {
        guard touring else { return }
        LudusStore.defaults.set(true, forKey: Self.doneKey)
        stage = .none
    }
}

/// The hand that points at the Temple on the first visit (and then at PLAY).
struct PointingHand: View {
    var label = "TAP HERE"
    var body: some View {
        AmbientBob { VStack(spacing: 2) {
            Text("👆").font(.system(size: 46))
                .shadow(color: .black.opacity(0.4), radius: 3, y: 2)
            Text(label).font(luCinzel(12, bold: true)).tracking(1.2)
                .foregroundStyle(Color(hex: 0xfff3d6))
                .padding(.horizontal, 10).padding(.vertical, 4)
                .background(Capsule().fill(Prov.red).overlay(Capsule().strokeBorder(Color(hex: 0xc99a3a), lineWidth: 1)))
                .fixedSize()
        }
        .fixedSize() }
        .fixedSize()
        .allowsHitTesting(false)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(label.capitalized)
        .accessibilityIdentifier("tour-hand")
    }
}

/// Step 1: make your seal. Spoken, big targets, a grown-up can type the name; a grown-up can skip.
/// A child who can't type yet just picks an animal: it stands in as the name ("Fox"), so "That's
/// me!" always works. The button stays docked above the keyboard; a tap outside the field closes it.
struct OnboardingNameView: View {
    @ObservedObject private var profiles = LudusProfiles.shared
    @State private var name = ""
    @State private var emblem = 0
    @State private var wax = 0
    @State private var shown = false
    @FocusState private var focused: Bool
    @StateObject private var keyboard = KeyboardWatch()

    private static let animalNames = ["lion", "eagle", "wolf", "dolphin", "owl", "horse",
                                      "elephant", "fox", "turtle", "bee", "octopus", "dragon"]
    private var clean: String { LudusProfiles.clean(name) }
    /// The animal, as a name: what the seal is called until a name is typed.
    private var standIn: String { Self.animalNames[emblem].capitalized }
    private var finalName: String { clean.isEmpty ? standIn : clean }

    var body: some View {
        GeometryReader { g in
            let wide = g.size.width > 700
            ZStack {
                LinearGradient(colors: [Color(hex: 0x8f2a1e), Color(hex: 0x5e1812)], startPoint: .top, endPoint: .bottom)
                    .ignoresSafeArea()
                    .onTapGesture { focused = false }
                VStack(spacing: 0) {
                    ScrollView(showsIndicators: false) {
                        // Phone, keyboard up: the animal and wax rows fold away (no row is cut).
                        form(wide: wide, typing: keyboard.up && !wide)
                            .padding(.horizontal, 20).padding(.vertical, 12)
                            .frame(maxWidth: .infinity)
                            // A tap anywhere but a button or the field closes the keyboard (theirs win).
                            .contentShape(Rectangle()).onTapGesture { focused = false }
                    }
                    .scrollDismissesKeyboard(.interactively)
                    footer
                        .padding(.horizontal, 20).padding(.top, 10).padding(.bottom, focused ? 8 : 4)
                        .background(LinearGradient(colors: [Color(hex: 0x5e1812).opacity(0), Color(hex: 0x5e1812)],
                                                   startPoint: .top, endPoint: .center)
                            .ignoresSafeArea(edges: .bottom))
                }
            }
        }
        .onAppear {
            withAnimation(.spring(response: 0.5, dampingFraction: 0.6).delay(0.2)) { shown = true }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.6) { speakWelcome() }
            #if DEBUG
            // LUDUS_FOCUS_NAME: put the caret in the name field (keyboard up) without a tap.
            if ProcessInfo.processInfo.environment["LUDUS_FOCUS_NAME"] != nil {
                DispatchQueue.main.asyncAfter(deadline: .now() + 1.0) { focused = true }
            }
            #endif
        }
    }

    private func form(wide: Bool, typing: Bool) -> some View {
        VStack(spacing: 16) {
            HStack {
                Spacer()
                Button { speakWelcome() } label: {
                    Image(systemName: "speaker.wave.2.fill").font(.system(size: 18, weight: .bold))
                        .foregroundStyle(Color(hex: Lu.inkDark)).frame(width: 48, height: 48)
                        .background(Circle().fill(Color(hex: 0xd9a944)))
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Say it again")
            }
            Text("AVE!").font(luCinzel(15, bold: true)).tracking(3).foregroundStyle(Color(hex: 0xd9a944))
            Text("What’s your name?").font(luCinzel(wide ? 36 : 30)).foregroundStyle(Color(hex: 0xf4e7c9))
                .multilineTextAlignment(.center)
            VStack(spacing: -10) {
                PlayerSeal(emblem: LudusProfiles.emblems[emblem], wax: LudusProfiles.waxes[wax], size: wide ? 150 : 124)
                    .scaleEffect(shown ? 1 : 0.4)
                    .animation(.spring(response: 0.3, dampingFraction: 0.6), value: emblem)
                // The name the seal will carry — the animal's until one is typed.
                Text(finalName.uppercased()).font(luCinzel(19)).tracking(1).foregroundStyle(Prov.ink)
                    .lineLimit(1).minimumScaleFactor(0.6)
                    .padding(.horizontal, 16).padding(.vertical, 5)
                    .background(Capsule().fill(Color(hex: 0xf4e7c9)).overlay(Capsule().stroke(Color(hex: 0xd9a944), lineWidth: 1.5)))
                    .shadow(color: .black.opacity(0.3), radius: 3, y: 2)
                    .accessibilityIdentifier("onboard-seal-name")
            }
            TextField("", text: $name, prompt: Text("Type your name").foregroundColor(Prov.ink.opacity(0.35)))
                .font(luCinzel(26)).foregroundStyle(Prov.ink)
                .multilineTextAlignment(.center)
                .textInputAutocapitalization(.words).autocorrectionDisabled()
                .submitLabel(.done).focused($focused)
                .onSubmit { focused = false }
                .onChange(of: name) { v in
                    if v.count > LudusProfiles.maxNameLength { name = String(v.prefix(LudusProfiles.maxNameLength)) }
                }
                .padding(.horizontal, 14).frame(height: 60)
                .background(RoundedRectangle(cornerRadius: 14).fill(Color(hex: 0xf4e7c9))
                    .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(hex: 0xd9a944), lineWidth: focused ? 3 : 1.5)))
                .frame(maxWidth: 420)
                .accessibilityIdentifier("onboard-name")
            if !typing { pickers }
        }
    }

    /// The animal grid and the wax colours.
    @ViewBuilder private var pickers: some View {
            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 8), count: 6), spacing: 8) {
                ForEach(LudusProfiles.emblems.indices, id: \.self) { i in
                    Button {
                        Haptics.light(); emblem = i; focused = false
                        ShellVoice.say("The \(Self.animalNames[i])!")
                    } label: {
                        Text(LudusProfiles.emblems[i]).font(.system(size: 32))
                            .frame(maxWidth: .infinity).frame(height: 56)
                            .background(RoundedRectangle(cornerRadius: 14)
                                .fill(Color(hex: 0xf4e7c9).opacity(emblem == i ? 0.95 : 0.2))
                                .overlay(RoundedRectangle(cornerRadius: 14)
                                    .stroke(Color(hex: 0xd9a944), lineWidth: emblem == i ? 3 : 0)))
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(Self.animalNames[i])
                }
            }
            .frame(maxWidth: 480)
            HStack(spacing: 0) {
                ForEach(LudusProfiles.waxes.indices, id: \.self) { i in
                    Button { Haptics.light(); wax = i; focused = false } label: {
                        ZStack {
                            WaxBlob().fill(Color(hex: LudusProfiles.waxes[i])).frame(width: 36, height: 36)
                            if wax == i { Circle().stroke(Color(hex: 0xd9a944), lineWidth: 3).frame(width: 46, height: 46) }
                        }
                        .frame(maxWidth: .infinity).frame(height: 50)
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Wax color \(i + 1)")
                }
            }
            .frame(maxWidth: 480)
    }

    /// Always reachable: docked under the scroll, so the keyboard pushes it up instead of covering it.
    private var footer: some View {
        VStack(spacing: 2) {
            LudusButton(title: "That’s me!", fullWidth: true) { commit() }
                .frame(maxWidth: 420)
                .accessibilityIdentifier("onboard-save")
            if !focused {
                Button { focused = false; Onboarding.shared.skip() } label: {
                    Text("Grown-up? Skip this").font(luGaramond(16, semibold: true))
                        .foregroundStyle(Color(hex: 0xf4e7c9).opacity(0.7))
                        .frame(minHeight: 44)
                }
                .buttonStyle(.plain)
                .accessibilityIdentifier("onboard-skip")
            }
        }
    }

    private func speakWelcome() {
        ShellVoice.say("Ave! Welcome to Ludus! Pick your animal and your color. A grown-up can type your name. Then tap That's me!")
    }

    private func commit() {
        focused = false
        Sfx.play(.win); Haptics.success()
        profiles.add(name: finalName, emblem: emblem, wax: wax)
        Onboarding.shared.named()
    }
}
