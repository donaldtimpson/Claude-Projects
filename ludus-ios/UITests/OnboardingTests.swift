import XCTest

// First launch (Onboarding.swift), in the throwaway demo store (LUDUS_DEMO_PLAYERS=0) with the tour
// forced on. SCREENSHOT_DIR (optional) receives a PNG per step.
final class OnboardingTests: XCTestCase {
    override func setUp() { continueAfterFailure = false }

    /// A pre-reader: no typing — the animal stands in as the name, "That's me!" works at once, the
    /// hand goes to the Temple, then onto PLAY when the traveler arrives; the home shows their seal.
    func testPreReaderNeedsNoTyping() {
        let app = launch()
        let save = app.buttons["onboard-save"]
        XCTAssertTrue(save.waitForExistence(timeout: 8))
        app.buttons["fox"].tap()
        XCTAssertEqual(app.staticTexts["onboard-seal-name"].label, "FOX")
        XCTAssertTrue(save.isEnabled, "That's me! works without a typed name")
        shot("onb-01-fox")
        save.tap()
        let chip = app.buttons["player-chip"]
        XCTAssertTrue(chip.waitForExistence(timeout: 6), "the home shows whose map it is")
        XCTAssertTrue(chip.label.contains("Fox"))
        sleep(2); shot("onb-02-temple-hand")
        app.buttons["The Temple, Math"].tap()
        let hand = app.descendants(matching: .any).matching(identifier: "tour-hand")
            .matching(NSPredicate(format: "label == %@", "Tap Play")).firstMatch
        XCTAssertTrue(hand.waitForExistence(timeout: 8), "the hand moved onto PLAY")
        sleep(1); shot("onb-03-play-hand")
    }

    /// With the keyboard up, the button stays reachable above it; a tap outside closes the keyboard.
    func testKeyboardKeepsTheButton() {
        let app = launch()
        let field = app.textFields["onboard-name"]
        XCTAssertTrue(field.waitForExistence(timeout: 8))
        field.tap(); field.typeText("Livia")
        sleep(1); shot("onb-04-keyboard")
        XCTAssertTrue(app.keyboards.firstMatch.exists)
        XCTAssertTrue(app.buttons["onboard-save"].isHittable, "That's me! sits above the keyboard")
        app.staticTexts["What’s your name?"].tap()
        XCTAssertTrue(app.keyboards.firstMatch.waitForNonExistence(timeout: 3), "a tap outside closes the keyboard")
        shot("onb-05-keyboard-closed")
    }

    /// "Grown-up? Skip this" skips the naming only: the hand still points at the Temple.
    func testSkipStillTours() {
        let app = launch()
        let skip = app.buttons["onboard-skip"]
        XCTAssertTrue(skip.waitForExistence(timeout: 8))
        skip.tap()
        XCTAssertTrue(app.descendants(matching: .any)["tour-hand"].waitForExistence(timeout: 5), "the Temple hand still shows")
        shot("onb-06-skipped")
    }

    private func launch() -> XCUIApplication {
        let app = XCUIApplication()
        app.launchEnvironment = ["LUDUS_MUTE": "1", "LUDUS_DEMO_PLAYERS": "0", "LUDUS_ONBOARD": "1"]
        XCUIDevice.shared.orientation = .portrait
        app.launch()
        return app
    }

    private func shot(_ name: String) {
        guard let dir = ProcessInfo.processInfo.environment["SCREENSHOT_DIR"] else { return }
        try? FileManager.default.createDirectory(atPath: dir, withIntermediateDirectories: true)
        try? XCUIScreen.main.screenshot().pngRepresentation
            .write(to: URL(fileURLWithPath: dir).appendingPathComponent("\(name).png"))
    }
}
