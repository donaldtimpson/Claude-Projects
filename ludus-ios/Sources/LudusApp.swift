import SwiftUI

// Ludus — the kids' arcade. A standalone app: the middle rung between "Sound It Out"
// (learning to read, ages 5–7) and the Timpson Lyceum (real courses, 13+). School
// subjects, arcade rules; earned Roman coinage (denarii/aurei) and a rank you climb.
//
// This build is a single prototype game — Bubble Evens — used to dial in touch feel on
// a real device. The launch screen becomes the arcade hub (worlds, shop, profile) as
// more mechanics land.

extension Color {
    init(hex: UInt) {
        self.init(
            .sRGB,
            red: Double((hex >> 16) & 0xff) / 255,
            green: Double((hex >> 8) & 0xff) / 255,
            blue: Double(hex & 0xff) / 255
        )
    }
}

#if DEBUG
private enum DebugOnce { nonisolated(unsafe) static var album = false }
#endif

@main
struct LudusApp: App {
    init() {
        luRegisterFonts()
        _ = LudusProfiles.shared            // picks the player's save before any screen reads it
        GrownUpPIN.honourSettingsReset()    // Settings → Ludus → "Reset prizes PIN"
        #if DEBUG
        if ProcessInfo.processInfo.environment["LUDUS_MIGRATE_DEMO"] != nil { AlbumCheck.seedOldVilla() }
        #endif
        Album.migrateAll()                  // once per player: the Villa becomes the Album (economy v2)
        // The game-over card's goal: what the child is saving for, as a picture and a fill bar.
        ArcadeHooks.goalView = { _ in AnyView(EconomyGoalView()) }
        #if DEBUG
        if ProcessInfo.processInfo.environment["LUDUS_SELFCHECK"] != nil { AlbumCheck.run(); Sfx.selfCheck(); ArcadePraise.selfCheck() }
        #endif
    }
    @StateObject private var profiles = LudusProfiles.shared
    @StateObject private var onboarding = Onboarding.shared
    @Environment(\.scenePhase) private var scenePhase

    var body: some Scene {
        WindowGroup {
            root
                .overlay {
                    // First launch: make your seal (Onboarding.swift).
                    if onboarding.stage == .naming {
                        LudusStage { OnboardingNameView() }.transition(.opacity)
                    }
                }
                .onAppear { onboarding.start() }
                // A new player = a fresh tree, so every screen re-reads that player's save. (`session`
                // bumps to close everything before re-asking "Who's playing?" after a long break.)
                .id("\(profiles.currentID)#\(profiles.session)")
                .fullScreenCover(isPresented: $profiles.showPicker) { LudusStage { ProfilePickerView() } }
                .onChange(of: profiles.showPicker) { up in if !up { onboarding.start() } }
                .onChange(of: scenePhase) { p in
                    profiles.sceneChanged(active: p == .active)
                    if p == .active { GrownUpPIN.honourSettingsReset() }   // Settings → Ludus → "Reset prizes PIN"
                }
                .preferredColorScheme(.dark)
        }
    }

    @ViewBuilder private var root: some View {
        #if DEBUG
        // LUDUS_GAME=<GameID raw value> opens straight into that game (for checks and screenshots);
        // LUDUS_WORLD=<subject> opens straight onto that world's landing page.
        let env = ProcessInfo.processInfo.environment
        // LUDUS_GRANT=n sets the denarii bank; LUDUS_ALBUM=empty|starter|half|full|tarnish sets the album;
        // LUDUS_SCREEN=album|records opens those pages (=players: the picker; see Profiles.swift).
        let _ = {
            if let n = Int(env["LUDUS_GRANT"] ?? "") { LudusStore.defaults.set(n, forKey: LudusStore.denariiKey) }
            // LUDUS_AUREI=n: n spare gold aurei on top of what laurels earned (spent goes negative).
            if let n = Int(env["LUDUS_AUREI"] ?? "") { LudusStore.defaults.set(-n, forKey: LudusEconomy.spentAureiKey) }
            if let m = env["LUDUS_ALBUM"], !DebugOnce.album { DebugOnce.album = true; AlbumCheck.seed(m) }
        }()
        if env["LUDUS_PROFILE_SELFTEST"] != nil {
            ProfileSelfTestView()                         // see Profiles.swift `selfTest`
        } else if env["LUDUS_SCREEN"] == "album" {
            LudusStage { AlbumView(onClose: {}) }
        } else if env["LUDUS_SCREEN"] == "records" {
            LudusStage { TabulariumView(onClose: {}) }
        } else if env["LUDUS_SCREEN"] == "duel" {
            LudusStage { DuelView(onClose: {}) }
        } else if let g = env["LUDUS_GAME"], let id = GameID(rawValue: g) {
            ludusGame(id, onClose: {})                    // games stage themselves (ArcadeShell)
        } else if let sub = env["LUDUS_WORLD"], let w = ludusWorlds.first(where: { $0.subject == sub }) {
            LudusStage { NavigationStack { WorldView(world: w) } }
        } else {
            LudusStage { HomeView() }
        }
        #else
        LudusStage { HomeView() }
        #endif
    }
}
