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
    enum Stage { case none, naming, toTemple }
    @Published private(set) var stage: Stage = .none

    static let doneKey = "ludus_onboarded"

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
        if profiles.all.isEmpty {
            stage = .naming
        } else if !profiles.showPicker {
            pointAtTemple()
        } else {
            stage = .none        // the picker is up; we'll be asked again once someone is chosen
        }
    }

    func named() { pointAtTemple() }

    func skip() {
        LudusStore.defaults.set(true, forKey: Self.doneKey)
        ShellVoice.stop()
        withAnimation(.easeOut(duration: 0.3)) { stage = .none }
    }

    private func pointAtTemple() {
        withAnimation(.easeOut(duration: 0.3)) { stage = .toTemple }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.8) {
            guard self.stage == .toTemple else { return }
            let name = LudusProfiles.shared.current?.name
            ShellVoice.say("\(name.map { "Ave, \($0)! " } ?? "")Tap the Temple to play your first game!")
        }
    }

    /// The traveler reached a landmark.
    func arrived(_ subject: String) {
        guard stage == .toTemple else { return }
        ShellVoice.say(subject == "Math" ? "Now tap PLAY!" : "Tap PLAY to go in!")
    }

    /// The child went into a world: the tour is done.
    func entered() {
        guard stage == .toTemple else { return }
        LudusStore.defaults.set(true, forKey: Self.doneKey)
        stage = .none
    }
}

/// The hand that points at the Temple on the first visit.
struct PointingHand: View {
    @State private var bob = false
    var body: some View {
        VStack(spacing: 2) {
            Text("👆").font(.system(size: 46))
                .shadow(color: .black.opacity(0.4), radius: 3, y: 2)
            Text("TAP HERE").font(luCinzel(12, bold: true)).tracking(1.2)
                .foregroundStyle(Color(hex: 0xfff3d6))
                .padding(.horizontal, 10).padding(.vertical, 4)
                .background(Capsule().fill(Prov.red).overlay(Capsule().strokeBorder(Color(hex: 0xc99a3a), lineWidth: 1)))
                .fixedSize()
        }
        .fixedSize()
        .offset(y: bob ? 6 : -6)
        .onAppear { withAnimation(.easeInOut(duration: 0.6).repeatForever(autoreverses: true)) { bob = true } }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

/// Step 1: make your seal. Spoken, big targets, a grown-up can type the name; a grown-up can skip.
struct OnboardingNameView: View {
    @ObservedObject private var profiles = LudusProfiles.shared
    @State private var name = ""
    @State private var emblem = 0
    @State private var wax = 0
    @State private var shown = false
    @FocusState private var focused: Bool

    private static let animalNames = ["lion", "eagle", "wolf", "dolphin", "owl", "horse",
                                      "elephant", "fox", "turtle", "bee", "octopus", "dragon"]
    private var clean: String { LudusProfiles.clean(name) }

    var body: some View {
        GeometryReader { g in
            let wide = g.size.width > 700
            ZStack {
                LinearGradient(colors: [Color(hex: 0x8f2a1e), Color(hex: 0x5e1812)], startPoint: .top, endPoint: .bottom)
                    .ignoresSafeArea()
                    .onTapGesture { focused = false }
                ScrollView(showsIndicators: false) {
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
                        PlayerSeal(emblem: LudusProfiles.emblems[emblem], wax: LudusProfiles.waxes[wax], size: wide ? 150 : 124)
                            .scaleEffect(shown ? 1 : 0.4)
                            .animation(.spring(response: 0.3, dampingFraction: 0.6), value: emblem)
                        TextField("", text: $name, prompt: Text("Your name").foregroundColor(Prov.ink.opacity(0.35)))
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
                        LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 8), count: 6), spacing: 8) {
                            ForEach(LudusProfiles.emblems.indices, id: \.self) { i in
                                Button {
                                    Haptics.light(); emblem = i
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
                                Button { Haptics.light(); wax = i } label: {
                                    ZStack {
                                        WaxBlob().fill(Color(hex: LudusProfiles.waxes[i])).frame(width: 36, height: 36)
                                        if wax == i { Circle().stroke(Color(hex: 0xd9a944), lineWidth: 3).frame(width: 46, height: 46) }
                                    }
                                    .frame(maxWidth: .infinity).frame(height: 50)
                                }
                                .buttonStyle(.plain)
                                .accessibilityLabel("Wax colour \(i + 1)")
                            }
                        }
                        .frame(maxWidth: 480)
                        LudusButton(title: "That’s me!", fullWidth: true) { commit() }
                            .opacity(clean.isEmpty ? 0.45 : 1)
                            .disabled(clean.isEmpty)
                            .frame(maxWidth: 420)
                            .accessibilityIdentifier("onboard-save")
                        Button { Onboarding.shared.skip() } label: {
                            Text("Grown-up? Skip this").font(luGaramond(16, semibold: true))
                                .foregroundStyle(Color(hex: 0xf4e7c9).opacity(0.7))
                                .frame(minHeight: 44)
                        }
                        .buttonStyle(.plain)
                        .accessibilityIdentifier("onboard-skip")
                    }
                    .padding(.horizontal, 20).padding(.vertical, 12)
                    .frame(maxWidth: .infinity)
                }
            }
        }
        .onAppear {
            withAnimation(.spring(response: 0.5, dampingFraction: 0.6).delay(0.2)) { shown = true }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.6) { speakWelcome() }
        }
    }

    private func speakWelcome() {
        ShellVoice.say("Ave! Welcome to Ludus! What's your name? Ask a grown-up to help you type it. Then pick your animal!")
    }

    private func commit() {
        guard !clean.isEmpty else { return }
        focused = false
        Sfx.play(.win); Haptics.success()
        profiles.add(name: clean, emblem: emblem, wax: wax)
        Onboarding.shared.named()
    }
}
