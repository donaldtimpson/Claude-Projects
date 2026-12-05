import XCTest

// Opens a landmark's arrival card, then scrolls the map: a short scroll keeps the card,
// scrolling the landmark out of view rolls the card away.
// Runs in the throwaway demo store (one player, nothing played), so the map always opens the same
// way however the simulator was left; the Library sits at the top of the map, so the test pans up
// until its seal is on screen rather than assuming where the camera starts.
final class HomeCardTests: XCTestCase {
    func testScrollWithCardOpen() throws {
        let app = XCUIApplication()
        app.launchEnvironment = ["LUDUS_MUTE": "1", "LUDUS_NO_ONBOARD": "1", "LUDUS_DEMO_PLAYERS": "1"]
        XCUIDevice.shared.orientation = .portrait
        app.launch()
        let seal = app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'The Library'")).firstMatch
        XCTAssertTrue(seal.waitForExistence(timeout: 10))
        sleep(2)
        let mid = app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.4))
        var tries = 0
        while !onScreen(seal, in: app) && tries < 8 {
            mid.press(forDuration: 0.05, thenDragTo: mid.withOffset(CGVector(dx: 0, dy: 260)))
            sleep(1)
            tries += 1
        }
        XCTAssertTrue(onScreen(seal, in: app), "couldn't bring the Library's seal on screen")
        seal.tap()
        sleep(5)
        save("card-open")
        mid.press(forDuration: 0.05, thenDragTo: mid.withOffset(CGVector(dx: 0, dy: -60)))
        sleep(2)
        save("small-scroll")
        mid.press(forDuration: 0.05, thenDragTo: mid.withOffset(CGVector(dx: 0, dy: -500)))
        sleep(2)
        save("big-scroll")
    }

    /// Hittable AND inside the band between the top plaque and the bottom bar.
    private func onScreen(_ e: XCUIElement, in app: XCUIApplication) -> Bool {
        guard e.exists, e.isHittable else { return false }
        let f = e.frame, s = app.frame
        return f.midY > s.height * 0.2 && f.midY < s.height * 0.75
    }

    private func save(_ name: String) {
        let shot = XCUIScreen.main.screenshot()
        if let dir = ProcessInfo.processInfo.environment["SCREENSHOT_DIR"] {
            try? FileManager.default.createDirectory(atPath: dir, withIntermediateDirectories: true)
            try? shot.pngRepresentation.write(to: URL(fileURLWithPath: dir).appendingPathComponent("\(name).png"))
        }
    }
}
