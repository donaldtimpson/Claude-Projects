import CryptoKit
import Foundation
import os

// Content the app keeps on the device so drills work offline: the grammar lesson and
// practice banks, the capitals, the map shapes, and the state flags. edu-web is the
// source (GET /api/mobile/v1/content lists every pack with a content hash), so a check
// downloads only what changed and a content fix reaches every phone without a release.
//
// Reads prefer the downloaded copy and fall back to the one shipped in the app bundle,
// so a first launch with no network still has every drill, as of the build. Downloads
// are verified against the manifest hash and written atomically to Application Support.
// An app update clears the downloads (the new bundle is at least as fresh), so an old
// download can never shadow newer bundled content.
//
// Downloaded files land on disk straight away, but the app keeps reading its already-built
// catalog until onApply runs — and that waits until no drill runner is open (each runner
// holds a session for as long as it's on screen), so a drill never changes mid-session.
final class ContentStore: @unchecked Sendable {
    static let shared = ContentStore()

    enum Pack: String, CaseIterable {
        case grammarLessons = "grammar-lessons"
        case grammarPractice = "grammar-practice"
        case geoCapitals = "geo-capitals"
        case geoUSStates = "geo-us-states"
        case geoWorld = "geo-world"

        /// The copy shipped in the app (Resources/…), by bundle resource name.
        var bundledResource: String {
            switch self {
            case .grammarLessons: return "lessons"
            case .grammarPractice: return "grammar"
            case .geoCapitals: return "capitals"
            case .geoUSStates: return "us-states"
            case .geoWorld: return "world-countries"
            }
        }
    }

    // What's on disk: pack name → version, flag file name → version, and the app build
    // that downloaded them. Codable so it round-trips through versions.json.
    struct Versions: Codable, Equatable {
        var build: String = ""
        var packs: [String: String] = [:]
        var flags: [String: String] = [:]
    }

    struct Manifest: Decodable {
        struct Entry: Decodable { let name: String; let version: String; let url: String }
        let packs: [Entry]
        let flags: [Entry]
    }

    /// Minimum time between automatic checks (launch always checks; foregrounding
    /// checks only if this long has passed).
    static let checkInterval: TimeInterval = 15 * 60

    private let log = Logger(subsystem: "com.timpsonlyceum.Lyceum", category: "content")
    private let lock = NSLock()
    private let root: URL
    private let bundle: Bundle
    private let baseURL: String
    private let session: URLSession
    private var versions: Versions
    private var lastCheck: Date?
    private var refreshing = false
    private var activeSessions = 0
    private var pendingApply = false
    private var _onApply: (@MainActor () -> Void)?
    /// Runs on the main actor when downloaded content should take effect (and no drill is
    /// open). The app wires this to rebuild the drill catalog, atlas, capitals, and flags.
    var onApply: (@MainActor () -> Void)? {
        get { lock.withLock { _onApply } }
        set { lock.withLock { _onApply = newValue } }
    }

    init(root: URL? = nil, bundle: Bundle = .main, baseURL: String = AppConfig.baseURL,
         session: URLSession? = nil) {
        let support = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
        self.root = root ?? support.appendingPathComponent("Content", isDirectory: true)
        self.bundle = bundle
        self.baseURL = baseURL
        // Always ask the server: the manifest is how we learn something changed, so a
        // cached copy would hide updates.
        self.session = session ?? URLSession(configuration: {
            let c = URLSessionConfiguration.ephemeral
            c.requestCachePolicy = .reloadIgnoringLocalCacheData
            return c
        }())
        let build = bundle.infoDictionary?["CFBundleVersion"] as? String ?? ""
        let stored = (try? Data(contentsOf: self.root.appendingPathComponent("versions.json")))
            .flatMap { try? JSONDecoder().decode(Versions.self, from: $0) }
        if let stored, stored.build == build {
            versions = stored
        } else {
            // First run, or a new app build: start from the bundle.
            try? FileManager.default.removeItem(at: self.root)
            versions = Versions(build: build)
        }
    }

    // MARK: reads

    /// A pack's JSON: the downloaded copy if there is one, else the bundled copy.
    func data(_ pack: Pack) -> Data? {
        if let d = try? Data(contentsOf: packFile(pack)) { return d }
        return bundledData(pack)
    }

    /// The bundled copy only — the fallback when a downloaded pack won't decode.
    func bundledData(_ pack: Pack) -> Data? {
        bundle.url(forResource: pack.bundledResource, withExtension: "json").flatMap { try? Data(contentsOf: $0) }
    }

    /// A state flag PNG by resource name (e.g. "us-ca"): downloaded, else bundled.
    func flagURL(_ name: String) -> URL? {
        if let file = flagFile("\(name).png"), FileManager.default.fileExists(atPath: file.path) { return file }
        return bundle.url(forResource: name, withExtension: "png")
    }

    // MARK: drill sessions (never apply under a running drill)

    func beginSession() { lock.withLock { activeSessions += 1 } }

    var hasOpenSession: Bool { lock.withLock { activeSessions > 0 } }

    /// Put an apply back in the queue (a drill opened while new content was being built).
    func deferApply() {
        lock.withLock { pendingApply = true }
        applyIfIdle()
    }

    func endSession() {
        lock.withLock { activeSessions = max(0, activeSessions - 1) }
        applyIfIdle()
    }

    // MARK: refresh

    /// Check the server for changed content, off the main thread. Never blocks; failures
    /// are logged and the next check retries. `force` skips the interval (app launch).
    func refreshIfDue(force: Bool = false) {
        let go: Bool = lock.withLock {
            if refreshing { return false }
            if !force, let lastCheck, Date().timeIntervalSince(lastCheck) < Self.checkInterval { return false }
            refreshing = true
            return true
        }
        guard go else { return }
        Task.detached(priority: .utility) { [self] in
            await refresh()
            lock.withLock { refreshing = false }
        }
    }

    #if DEBUG
    /// Test seam: one full check, awaited. Production goes through refreshIfDue.
    @discardableResult
    func refreshForTesting() async -> [String] { await refresh() }
    #endif

    /// One full check: fetch the manifest, download what differs, then apply once idle.
    /// Returns the names of the packs and flags that were updated.
    @discardableResult
    private func refresh() async -> [String] {
        guard let url = URL(string: baseURL + "/api/mobile/v1/content") else { return [] }
        let manifest: Manifest
        do {
            let (data, resp) = try await session.data(from: url)
            guard (resp as? HTTPURLResponse)?.statusCode == 200 else { return [] }
            manifest = try JSONDecoder().decode(Manifest.self, from: data)
        } catch {
            log.info("content check skipped: \(error.localizedDescription, privacy: .public)")
            return []
        }
        lock.withLock { lastCheck = Date() }

        var updated: [String] = []
        for entry in manifest.packs {
            // Only packs this build knows; the file path comes from our own table.
            guard let pack = Pack(rawValue: entry.name) else { continue }
            if await update(entry, current: { $0.packs[entry.name] }, file: packFile(pack),
                            bundled: { self.bundledData(pack) },
                            record: { $0.packs[entry.name] = entry.version }) {
                updated.append(entry.name)
            }
        }
        for entry in manifest.flags {
            // Flag names become file names: accept only "us-ca.png"-shaped ones.
            guard let file = flagFile(entry.name) else {
                log.error("content flag name rejected: \(entry.name, privacy: .public)")
                continue
            }
            let base = (entry.name as NSString).deletingPathExtension
            if await update(entry, current: { $0.flags[entry.name] }, file: file,
                            bundled: { self.bundle.url(forResource: base, withExtension: "png").flatMap { try? Data(contentsOf: $0) } },
                            record: { $0.flags[entry.name] = entry.version }) {
                updated.append(entry.name)
            }
        }
        saveVersions()
        if !updated.isEmpty {
            log.info("content updated: \(updated.joined(separator: ", "), privacy: .public)")
            lock.withLock { pendingApply = true }
            applyIfIdle()
        }
        return updated
    }

    // MARK: internals

    /// Bring one file up to the manifest's version. A version already recorded, or a
    /// bundled copy that hashes to it, needs no download. Returns true if the file changed.
    private func update(_ entry: Manifest.Entry, current: (Versions) -> String?, file: URL,
                        bundled: () -> Data?, record: (inout Versions) -> Void) async -> Bool {
        let have = lock.withLock { current(versions) }
        if have == entry.version { return false }
        if have == nil, let b = bundled(), Self.version(of: b) == entry.version {
            lock.withLock { record(&versions) }   // the bundle already has it
            return false
        }
        guard let url = URL(string: baseURL + entry.url) else { return false }
        do {
            let (data, resp) = try await session.data(from: url)
            let status = (resp as? HTTPURLResponse)?.statusCode ?? 0
            guard status == 200 else {
                log.info("content \(entry.name, privacy: .public) not downloaded: HTTP \(status)")
                return false
            }
            // Only keep bytes that hash to the manifest's version — a truncated or stale
            // response is dropped and retried on the next check.
            guard Self.version(of: data) == entry.version else {
                log.error("content \(entry.name, privacy: .public) failed its hash check")
                return false
            }
            try FileManager.default.createDirectory(at: file.deletingLastPathComponent(),
                                                    withIntermediateDirectories: true)
            try data.write(to: file, options: .atomic)
            lock.withLock { record(&versions) }
            return true
        } catch {
            log.info("content \(entry.name, privacy: .public) not downloaded: \(error.localizedDescription, privacy: .public)")
            return false
        }
    }

    /// The manifest's version scheme: the first 16 hex digits of the SHA-256 of the bytes.
    static func version(of data: Data) -> String {
        SHA256.hash(data: data).map { String(format: "%02x", $0) }.joined().prefix(16).description
    }

    /// Apply pending content if no drill is open. Checked here and again on the main actor
    /// right before applying, since a runner may open in between.
    private func applyIfIdle() {
        guard lock.withLock({ pendingApply && activeSessions == 0 }) else { return }
        Task { @MainActor [self] in
            let apply: (@MainActor () -> Void)? = lock.withLock {
                guard pendingApply, activeSessions == 0 else { return nil }
                pendingApply = false
                return _onApply
            }
            apply?()
        }
    }

    private func packFile(_ pack: Pack) -> URL {
        root.appendingPathComponent("packs", isDirectory: true).appendingPathComponent("\(pack.rawValue).json")
    }

    /// nil unless `name` is a plain flag file name ("us-ca.png").
    private func flagFile(_ name: String) -> URL? {
        guard name.range(of: #"^[a-z0-9-]+\.png$"#, options: .regularExpression) != nil else { return nil }
        return root.appendingPathComponent("flags", isDirectory: true).appendingPathComponent(name)
    }

    private func saveVersions() {
        let v = lock.withLock { versions }
        do {
            try FileManager.default.createDirectory(at: root, withIntermediateDirectories: true)
            try JSONEncoder().encode(v).write(to: root.appendingPathComponent("versions.json"), options: .atomic)
        } catch {
            log.error("content versions not saved: \(error.localizedDescription, privacy: .public)")
        }
    }
}

// Bumped on the main actor whenever downloaded content is applied, so views that list
// drills (the Drills hub, a category, an assignment, a lecture) re-render against the
// rebuilt catalog.
@MainActor
final class ContentRevision: ObservableObject {
    static let shared = ContentRevision()
    @Published private(set) var value = 0
    func bump() { value += 1 }
}
