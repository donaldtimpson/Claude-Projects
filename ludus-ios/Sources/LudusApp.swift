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
        LibraryVoice.warm()                 // the speech voice, looked up off the main thread
        _ = LudusProfiles.shared            // picks the player's save before any screen reads it
        #if DEBUG
        GrownUpPIN.debugSeed()              // LUDUS_PIN / LUDUS_PIN_RESET (captures)
        #endif
        GrownUpPIN.honourSettingsReset()    // Settings → Ludus → "Reset prizes PIN"
        #if DEBUG
        if ProcessInfo.processInfo.environment["LUDUS_MIGRATE_DEMO"] != nil { AlbumCheck.seedOldVilla() }
        #endif
        Album.migrateAll()                  // once per player: the Villa becomes the Album (economy v2)
        // The game-over card's goal: what the child is saving for, as a picture and a fill bar.
        ArcadeHooks.goalView = { _ in AnyView(EconomyGoalView()) }
        #if DEBUG
        // LUDUS_STALL=id,id,id stocks the stall with exactly these cards and LUDUS_GOAL=<card id |
        // prize:id> sets the saving goal (as on Android), so side-by-side captures show the same row.
        let denv = ProcessInfo.processInfo.environment
        if let ids = denv["LUDUS_STALL"] {
            var s = Album.load()
            s.stall = ids.split(separator: ",").map { $0.trimmingCharacters(in: .whitespaces) }.filter { !$0.isEmpty }
            s.stallRun = Album.runs
            Album.store(s)
        }
        if let g = denv["LUDUS_GOAL"] { var s = Album.load(); s.goal = g; Album.store(s) }
        // LUDUS_BEST=n: LUDUS_GAME's best level is n (its laurels up to n already won).
        if let g = denv["LUDUS_GAME"], let n = Int(denv["LUDUS_BEST"] ?? "") {
            LudusStore.defaults.set(n, forKey: LudusProgress.levelKey(g))
        }
        // LUDUS_PLAYS=n: LUDUS_GAME has been started n times (2+ skips the spoken how-to);
        // (LUDUS_STREAK=n, read in ArcadeModel.lastStreak: the "Beat ×n" dare on every 3-2-1.)
        if let g = denv["LUDUS_GAME"], let n = Int(denv["LUDUS_PLAYS"] ?? "") {
            LudusStore.defaults.set(n, forKey: LudusPlays.key(g))
        }
        #endif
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
                #if DEBUG
                .overlay { if ProcessInfo.processInfo.environment["LUDUS_GLYPHPROBE"] != nil { GlyphProbe() } }
                #endif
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
            if let m = env["LUDUS_ALBUM"], !DebugOnce.album {
                DebugOnce.album = true; AlbumCheck.seed(m)
                // The seeded album brings its own stall: LUDUS_STALL / LUDUS_GOAL win over it (as on Android).
                if let ids = env["LUDUS_STALL"] {
                    var s = Album.load()
                    s.stall = ids.split(separator: ",").map { $0.trimmingCharacters(in: .whitespaces) }.filter { !$0.isEmpty }
                    s.stallRun = Album.runs
                    Album.store(s)
                }
                if let g = env["LUDUS_GOAL"] { var s = Album.load(); s.goal = g; Album.store(s) }
                // LUDUS_TARNISH_ONLY=id,id: every other tarnished card is bright again (a small polishing
                // round, as on Android).
                if let ids = env["LUDUS_TARNISH_ONLY"] {
                    let keep = Set(ids.split(separator: ",").map { $0.trimmingCharacters(in: .whitespaces) })
                    var s = Album.load()
                    for (id, st) in s.cards where !keep.contains(id) && st.gilded != nil && Album.look(st) == .tarnished {
                        s.cards[id]?.gilded = Date()
                    }
                    Album.store(s)
                }
            }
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

#if DEBUG
/// LUDUS_GLYPHPROBE: the symbol glyphs the games set in text, big, beside Android's same probe.
private struct GlyphProbe: View {
    var body: some View {
        let rows: [(String, Font)] = [("rounded 26", luFont(26)), ("rounded 14", luFont(14)), ("sys 26 bold", .system(size: 26, weight: .bold))]
        VStack(alignment: .leading, spacing: 0) {
            ForEach(rows.indices, id: \.self) { i in
                Text(rows[i].0).font(luFont(12)).foregroundStyle(.white)
                Text("→ ← ↑ ↓ ✗ ✕ ✓ ×").font(rows[i].1).foregroundStyle(.white)
                Text("♭ ♯ ♪ ♫ ♪♫ E♭ F♯ B♭").font(rows[i].1).foregroundStyle(.white)
            }
            Spacer()
        }
        .padding(.top, 120).padding(.leading, 16)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .background(Color(red: 0x20 / 255, green: 0x20 / 255, blue: 0x40 / 255))
        .ignoresSafeArea()
    }
}
#endif
