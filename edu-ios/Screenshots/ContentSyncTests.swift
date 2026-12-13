import XCTest

// Hands-on check of content sync (Sources/Offline/ContentStore.swift): opens Drills →
// Grammar Lessons and asserts what the lesson list shows, with screenshots. Drive it in
// phases against different servers (see the commit that added it):
//   SYNC_API_BASE_URL   server to talk to (production, a dev server, or an unreachable one)
//   SYNC_EXPECT         text that must appear in the Grammar Lessons list
//   SYNC_REJECT         optional text that must NOT appear
// Skipped unless SYNC_DIR (screenshot folder) is set.
final class ContentSyncTests: XCTestCase {
    private var env: [String: String] { ProcessInfo.processInfo.environment }

    func testGrammarLessonsShowSyncedContent() throws {
        let dir = env["SYNC_DIR"] ?? ""
        try XCTSkipIf(dir.isEmpty, "SYNC_DIR not set")
        let out = URL(fileURLWithPath: dir, isDirectory: true)
        try? FileManager.default.createDirectory(at: out, withIntermediateDirectories: true)
        let phase = env["SYNC_PHASE"] ?? "run"

        let app = XCUIApplication()
        app.launchEnvironment["API_BASE_URL"] = env["SYNC_API_BASE_URL"] ?? "https://timpson-lyceum.vercel.app"
        app.launchEnvironment["DEBUG_OPEN_URL"] = "lyceum://drills"
        app.launch()
        Thread.sleep(forTimeInterval: 10) // let the launch check download and apply

        // Re-open the hub so a reload deferred during launch is applied.
        app.terminate()
        app.launch()
        Thread.sleep(forTimeInterval: 4)
        shoot(app, out, "\(phase)-1-drills")

        let category = app.staticTexts.matching(NSPredicate(format: "label CONTAINS[c] 'Grammar Lessons' OR label CONTAINS[c] 'Lessons'")).firstMatch
        for _ in 0..<6 where !(category.exists && category.isHittable) { app.swipeUp() }
        XCTAssertTrue(category.waitForExistence(timeout: 10), "Grammar Lessons category not found")
        category.tap()
        Thread.sleep(forTimeInterval: 2)
        shoot(app, out, "\(phase)-2-lessons-top")

        if let expect = env["SYNC_EXPECT"], !expect.isEmpty {
            let hit = app.staticTexts.matching(NSPredicate(format: "label CONTAINS[c] %@", expect)).firstMatch
            for _ in 0..<10 where !(hit.exists && hit.isHittable) { app.swipeUp(); Thread.sleep(forTimeInterval: 0.5) }
            shoot(app, out, "\(phase)-3-lessons-found")
            XCTAssertTrue(hit.exists, "Expected “\(expect)” in Grammar Lessons")
        }
        if let reject = env["SYNC_REJECT"], !reject.isEmpty {
            let hit = app.staticTexts.matching(NSPredicate(format: "label CONTAINS[c] %@", reject)).firstMatch
            XCTAssertFalse(hit.exists, "Did not expect “\(reject)” in Grammar Lessons")
        }
        let twenty = app.staticTexts.matching(NSPredicate(format: "label CONTAINS[c] 'Irregular Verbs'")).firstMatch
        for _ in 0..<12 where !(twenty.exists && twenty.isHittable) { app.swipeUp(); Thread.sleep(forTimeInterval: 0.5) }
        shoot(app, out, "\(phase)-4-lessons-bottom")
        XCTAssertTrue(twenty.exists, "Lesson 20 (Irregular Verbs & Capitals) not listed")
    }

    private func shoot(_ app: XCUIApplication, _ dir: URL, _ name: String) {
        try? XCUIScreen.main.screenshot().pngRepresentation.write(to: dir.appendingPathComponent("\(name).png"))
    }
}
