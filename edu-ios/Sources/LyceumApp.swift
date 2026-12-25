import Network
import SwiftUI
import UIKit

@main
struct LyceumApp: App {
    // Lets the tap-to-locate map allow landscape rotation while the rest of the app stays
    // portrait (the delegate reports OrientationGate.mask).
    @UIApplicationDelegateAdaptor(OrientationAppDelegate.self) private var orientationDelegate
    @StateObject private var auth = AuthViewModel()
    @StateObject private var queue = WriteQueueManager.shared
    private let monitor = NWPathMonitor()

    @AppStorage(Appearance.storageKey) private var appearance: Appearance = .system
    @Environment(\.scenePhase) private var scenePhase

    init() {
        // Navigation bars: clear at the top of a screen (over a leather masthead or
        // the page), a blurred page-tone bar once content scrolls under it. Serif
        // titles in ink. The tab bar is left to the system (Liquid Glass on iOS 26).
        let serif = { (size: CGFloat, weight: UIFont.Weight) -> UIFont in
            let base = UIFont(name: "Source Serif 4", size: size) ?? .systemFont(ofSize: size)
            let desc = base.fontDescriptor.addingAttributes([.traits: [UIFontDescriptor.TraitKey.weight: weight]])
            return UIFont(descriptor: desc, size: size)
        }
        let titles: (UINavigationBarAppearance) -> Void = { nav in
            nav.titleTextAttributes = [.foregroundColor: UIColor(Theme.ink), .font: serif(17, .semibold)]
            nav.largeTitleTextAttributes = [.foregroundColor: UIColor(Theme.ink), .font: serif(32, .bold)]
        }
        let scrolled = UINavigationBarAppearance()
        scrolled.configureWithDefaultBackground()
        scrolled.backgroundEffect = UIBlurEffect(style: .systemThinMaterial)
        scrolled.backgroundColor = UIColor(Theme.page).withAlphaComponent(0.72)
        scrolled.shadowColor = UIColor(Theme.line)
        titles(scrolled)
        let edge = UINavigationBarAppearance()
        edge.configureWithTransparentBackground()
        titles(edge)
        UINavigationBar.appearance().standardAppearance = scrolled
        UINavigationBar.appearance().compactAppearance = scrolled
        UINavigationBar.appearance().scrollEdgeAppearance = edge

        // Segmented controls: the selection is a leather thumb (crimson by day, oxblood
        // by night) lettered in cream or gold, on the page's quiet track.
        let seg = UISegmentedControl.appearance()
        seg.selectedSegmentTintColor = UIColor(Color(light: 0x8e2424, dark: 0x4a1a1a))
        seg.backgroundColor = UIColor(Theme.tint)
        let inter = { (weight: UIFont.Weight) -> UIFont in
            let base = UIFont(name: "Inter", size: 14) ?? .systemFont(ofSize: 14)
            return UIFont(descriptor: base.fontDescriptor.addingAttributes([.traits: [UIFontDescriptor.TraitKey.weight: weight]]), size: 14)
        }
        seg.setTitleTextAttributes([.foregroundColor: UIColor(Theme.inkSoft), .font: inter(.medium)], for: .normal)
        seg.setTitleTextAttributes([.foregroundColor: UIColor(Color(light: 0xf7eedb, dark: 0xddb954)),
                                    .font: inter(.semibold)], for: .selected)
    }

    var body: some Scene {
        WindowGroup {
            RootView()
                .environmentObject(auth)
                .environmentObject(queue)
                .tint(Theme.link)
                .preferredColorScheme(appearance.colorScheme)
                .captureSystemOverlays()
                .task { await auth.bootstrap() }
                .onAppear {
                    startNetworkFlush()
                    // Build the drill SwiftData store + catalog off the main thread now,
                    // while the splash is up waiting on auth, rather than inside the first
                    // render of the Drills tab.
                    DrillStore.warm()
                    // Check for newer drill content (grammar banks, maps, capitals, flags)
                    // on every launch; foregrounding re-checks below, throttled.
                    ContentStore.shared.onApply = applyDownloadedContent
                    ContentStore.shared.refreshIfDue(force: true)
                }
                .onChange(of: scenePhase) { _, phase in
                    if phase == .active { ContentStore.shared.refreshIfDue() }
                }
        }
    }

    // Swap in content ContentStore downloaded (only called when no drill is open). The new
    // catalog, maps, and capitals are built off the main thread while the old ones keep
    // serving, then installed together and ContentRevision bumped — so nothing rebuilds on
    // the main thread and no read ever sees a half-updated set. Each apply takes a
    // generation number; an older build that finishes after a newer one is dropped.
    @MainActor private static var applyGeneration = 0

    private func applyDownloadedContent() {
        Self.applyGeneration += 1
        let generation = Self.applyGeneration
        Task.detached(priority: .userInitiated) {
            let catalog = DrillCatalog.buildContent()
            let maps = GeoAtlas.build()
            let capitals = GeoCapitals.build()
            await MainActor.run {
                guard generation == Self.applyGeneration else { return }   // superseded
                // A drill may have opened while this was building; it'll pick the new
                // content up next time (ContentStore re-applies on its close).
                guard !ContentStore.shared.hasOpenSession else {
                    ContentStore.shared.deferApply()
                    return
                }
                GeoAtlas.install(maps)
                GeoCapitals.install(capitals)
                DrillCatalog.install(catalog)
                FlagImage.clearCache()
                ContentRevision.shared.bump()
            }
        }
    }

    private func startNetworkFlush() {
        monitor.pathUpdateHandler = { path in
            guard path.status == .satisfied else { return }
            Task { await WriteQueueManager.shared.flush() }
        }
        monitor.start(queue: DispatchQueue.global(qos: .utility))
    }
}
