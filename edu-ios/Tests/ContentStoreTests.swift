import XCTest
@testable import Lyceum

// ContentStore against a stubbed network: what it downloads, what it keeps, and when it
// lets new content take effect.
final class ContentStoreTests: XCTestCase {
    private var root: URL!

    override func setUp() {
        super.setUp()
        root = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        StubProtocol.responses = [:]
        StubProtocol.requests = []
    }

    override func tearDown() {
        try? FileManager.default.removeItem(at: root)
        super.tearDown()
    }

    private func store() -> ContentStore {
        let config = URLSessionConfiguration.ephemeral
        config.protocolClasses = [StubProtocol.self]
        return ContentStore(root: root, bundle: .main, baseURL: "https://test", session: URLSession(configuration: config))
    }

    private func manifest(_ packs: [(String, Data)], flags: [(String, Data)] = []) -> Data {
        func entries(_ list: [(String, Data)], url: (String) -> String) -> [[String: Any]] {
            list.map { ["name": $0.0, "version": ContentStore.version(of: $0.1), "bytes": $0.1.count, "url": url($0.0)] }
        }
        let body: [String: Any] = [
            "packs": entries(packs) { "/api/mobile/v1/content/\($0)" },
            "flags": entries(flags) { "/api/mobile/v1/asset/flags/\($0)" },
        ]
        return try! JSONSerialization.data(withJSONObject: body)
    }

    func testVersionIsFirstSixteenHexOfSHA256() {
        // sha256("abc") = ba7816bf8f01cfea414140de5dae2223…
        XCTAssertEqual(ContentStore.version(of: Data("abc".utf8)), "ba7816bf8f01cfea")
    }

    func testFallsBackToTheBundledCopyWithNothingDownloaded() {
        let bundled = try! Data(contentsOf: Bundle.main.url(forResource: "capitals", withExtension: "json")!)
        XCTAssertEqual(store().data(.geoCapitals), bundled)
        XCTAssertNotNil(store().flagURL("us-ca"), "bundled flag resolves")
    }

    func testDownloadsAChangedPackAndPrefersIt() async {
        let fresh = Data(#"{"country":{"France":"Paris"},"state":{}}"#.utf8)
        StubProtocol.responses["https://test/api/mobile/v1/content"] = manifest([("geo-capitals", fresh)])
        StubProtocol.responses["https://test/api/mobile/v1/content/geo-capitals"] = fresh
        let s = store()
        let updated = await s.refreshForTesting()
        XCTAssertEqual(updated, ["geo-capitals"])
        XCTAssertEqual(s.data(.geoCapitals), fresh)
        // A second check with the same manifest downloads nothing.
        StubProtocol.requests = []
        let again = await s.refreshForTesting()
        XCTAssertEqual(again, [])
        XCTAssertEqual(StubProtocol.requests, ["https://test/api/mobile/v1/content"])
        // And a new instance (next launch) reads the kept copy.
        XCTAssertEqual(store().data(.geoCapitals), fresh)
    }

    func testSkipsADownloadTheBundleAlreadyHas() async {
        let bundled = try! Data(contentsOf: Bundle.main.url(forResource: "us-ca", withExtension: "png")!)
        StubProtocol.responses["https://test/api/mobile/v1/content"] = manifest([], flags: [("us-ca.png", bundled)])
        let updated = await store().refreshForTesting()
        XCTAssertEqual(updated, [])
        XCTAssertFalse(StubProtocol.requests.contains("https://test/api/mobile/v1/asset/flags/us-ca.png"))
    }

    func testRejectsBytesThatDontMatchTheManifestHash() async {
        let promised = Data(#"{"country":{},"state":{"Ohio":"Columbus"}}"#.utf8)
        StubProtocol.responses["https://test/api/mobile/v1/content"] = manifest([("geo-capitals", promised)])
        StubProtocol.responses["https://test/api/mobile/v1/content/geo-capitals"] = Data("{\"trunc".utf8)
        let s = store()
        let updated = await s.refreshForTesting()
        XCTAssertEqual(updated, [])
        XCTAssertNotEqual(s.data(.geoCapitals), Data("{\"trunc".utf8), "the bad download is not kept")
    }

    func testOfflineCheckChangesNothing() async {
        let updated = await store().refreshForTesting()   // no stubbed manifest → request fails
        XCTAssertEqual(updated, [])
    }

    func testANewAppBuildClearsDownloads() throws {
        try FileManager.default.createDirectory(at: root.appendingPathComponent("packs"), withIntermediateDirectories: true)
        try Data("old".utf8).write(to: root.appendingPathComponent("packs/geo-capitals.json"))
        let stale = ContentStore.Versions(build: "an-older-build", packs: ["geo-capitals": "x"], flags: [:])
        try JSONEncoder().encode(stale).write(to: root.appendingPathComponent("versions.json"))
        XCTAssertNotEqual(store().data(.geoCapitals), Data("old".utf8), "the bundle wins after an update")
    }

    // The 20-lesson course, with the split L12 → L13 Adjectives in Depth — read from the
    // bundled packs through a store with an empty temp root, so whatever this simulator has
    // downloaded can't affect the result.
    func testBundledLessonPackHasTwentyLessons() throws {
        let data = try XCTUnwrap(store().data(.grammarLessons))
        let root = try XCTUnwrap(JSONSerialization.jsonObject(with: data) as? [String: Any])
        let drills = try XCTUnwrap(root["drills"] as? [[String: Any]])
        let lessons = drills.filter { ($0["slug"] as? String)?.hasPrefix("lesson-") == true }
        XCTAssertEqual(lessons.count, 20)
        XCTAssertEqual(lessons.first { $0["slug"] as? String == "lesson-13" }?["title"] as? String,
                       "Lesson 13 · Adjectives in Depth")
        let caps = try XCTUnwrap(JSONSerialization.jsonObject(with: XCTUnwrap(store().data(.geoCapitals))) as? [String: [String: String]])
        XCTAssertEqual(caps["state"]?["Ohio"], "Columbus")
    }

    // Guards COMPRESS_PNG_FILES = NO: the bundled flag must be byte-identical to the
    // server's, or every flag looks stale and the app re-downloads all 50.
    func testBundledFlagMatchesTheServerHash() throws {
        let png = try Data(contentsOf: XCTUnwrap(Bundle.main.url(forResource: "us-ca", withExtension: "png")))
        XCTAssertEqual(ContentStore.version(of: png), "a7849d0bb9b33a73")
    }

    func testRejectsUnsafeFlagNames() async {
        let png = Data([0x89, 0x50, 0x4E, 0x47])
        StubProtocol.responses["https://test/api/mobile/v1/content"] =
            manifest([], flags: [("../../evil.png", png), ("US-CA.PNG", png)])
        let updated = await store().refreshForTesting()
        XCTAssertEqual(updated, [])
        XCTAssertFalse(StubProtocol.requests.contains { $0.contains("evil") || $0.contains("US-CA") })
    }

    func testIgnoresUnknownPacks() async {
        let body = Data("{}".utf8)
        StubProtocol.responses["https://test/api/mobile/v1/content"] = manifest([("mystery-pack", body)])
        let updated = await store().refreshForTesting()
        XCTAssertEqual(updated, [])
        XCTAssertFalse(FileManager.default.fileExists(atPath: root.appendingPathComponent("packs/mystery-pack.json").path))
    }

    // A downloaded pack that hashes fine but won't parse must not replace the bundle's data:
    // the loaders fall back to bundledData().
    func testBundledDataIsAvailableWhenTheDownloadIsUnusable() async throws {
        let junk = Data("not json".utf8)
        StubProtocol.responses["https://test/api/mobile/v1/content"] = manifest([("grammar-lessons", junk)])
        StubProtocol.responses["https://test/api/mobile/v1/content/grammar-lessons"] = junk
        let s = store()
        await s.refreshForTesting()
        XCTAssertEqual(s.data(.grammarLessons), junk, "the download is kept as served")
        let bundled = try XCTUnwrap(s.bundledData(.grammarLessons))
        XCTAssertNotNil(try? JSONSerialization.jsonObject(with: bundled), "the bundled fallback still parses")
    }

    func testNothingAppliesWhileADrillIsOpen() async {
        let fresh = Data(#"{"country":{},"state":{"Ohio":"Columbus"}}"#.utf8)
        StubProtocol.responses["https://test/api/mobile/v1/content"] = manifest([("geo-capitals", fresh)])
        StubProtocol.responses["https://test/api/mobile/v1/content/geo-capitals"] = fresh
        let s = store()
        let early = expectation(description: "no apply while a drill is open")
        early.isInverted = true
        s.onApply = { early.fulfill() }
        s.beginSession()
        await s.refreshForTesting()
        XCTAssertTrue(s.hasOpenSession)
        await fulfillment(of: [early], timeout: 0.5)

        let applied = expectation(description: "applies once the drill closes")
        s.onApply = { applied.fulfill() }
        s.endSession()
        await fulfillment(of: [applied], timeout: 2)
    }
}

// Serves canned bodies by URL and records what was asked for; anything else fails as if offline.
final class StubProtocol: URLProtocol {
    nonisolated(unsafe) static var responses: [String: Data] = [:]
    nonisolated(unsafe) static var requests: [String] = []

    override class func canInit(with request: URLRequest) -> Bool { true }
    override class func canonicalRequest(for request: URLRequest) -> URLRequest { request }

    override func startLoading() {
        let url = request.url!.absoluteString
        Self.requests.append(url)
        if let body = Self.responses[url] {
            client?.urlProtocol(self, didReceive: HTTPURLResponse(url: request.url!, statusCode: 200, httpVersion: nil, headerFields: nil)!,
                                cacheStoragePolicy: .notAllowed)
            client?.urlProtocol(self, didLoad: body)
            client?.urlProtocolDidFinishLoading(self)
        } else {
            client?.urlProtocol(self, didFailWithError: URLError(.notConnectedToInternet))
        }
    }

    override func stopLoading() {}
}
