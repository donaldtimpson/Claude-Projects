import XCTest

// Libra by hand: real drags (not the autoplayer) through the gesture path — pick up, drop to the
// floor, the half-made move, the move committing — on an x + a = b round (LUDUS_LIBRA_KIND=2).
// Pieces are found by their accessibility handles ("libra.pan0.piece"), not screen coordinates.
// Saves screenshots to SCREENSHOT_DIR when set.
final class LibraDragTests: XCTestCase {
    private var app: XCUIApplication!

    func testSameMoveOnBothPans() throws {
        app = XCUIApplication()
        app.launchEnvironment = ["LUDUS_MUTE": "1", "LUDUS_GAME": "libra", "LUDUS_AUTOPLAY": "1",
                                 "LUDUS_START_LEVEL": "3", "LUDUS_LIBRA_KIND": "2"]
        XCUIDevice.shared.orientation = .portrait
        app.launch()

        let prompt = app.descendants(matching: .any)["libra.prompt"]
        let slate = app.descendants(matching: .any)["libra.slate"]
        let left = app.descendants(matching: .any)["libra.pan0.piece"]
        let right = app.descendants(matching: .any)["libra.pan1.piece"]
        XCTAssertTrue(left.waitForExistence(timeout: 10), "no loose weight on the left pan")
        XCTAssertTrue(right.exists, "no loose weight on the right pan")
        let startEq = slate.label
        XCTAssertFalse(startEq.isEmpty, "the slate should show the starting equation")
        save("0-start")

        // A 1 off the left pan, dropped well below the scale: the move is half made.
        drag(left)
        XCTAssertTrue(waitFor(prompt) { $0.label.contains("other pan") }, "prompt after one pan: \(prompt.label)")
        XCTAssertEqual(slate.label, startEq, "half a move must not be written down")
        save("1-left-off")

        // A 1 off the right pan: the same move on both pans — it's written on the slate.
        drag(right)
        XCTAssertTrue(waitFor(slate) { $0.label.contains("take 1 off both pans") }, "slate after both pans: \(slate.label)")
        XCTAssertFalse(prompt.label.contains("other pan"))
        save("2-both-off")
    }

    /// Press on the element and drag it well down, off the pan.
    private func drag(_ e: XCUIElement) {
        let from = e.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5))
        from.press(forDuration: 0.2, thenDragTo: from.withOffset(CGVector(dx: 0, dy: 260)))
    }

    private func waitFor(_ e: XCUIElement, timeout: Double = 4, _ ok: (XCUIElement) -> Bool) -> Bool {
        let end = Date().addingTimeInterval(timeout)
        while Date() < end {
            if e.exists && ok(e) { return true }
            RunLoop.current.run(until: Date().addingTimeInterval(0.2))
        }
        return false
    }

    private func save(_ name: String) {
        guard let dir = ProcessInfo.processInfo.environment["SCREENSHOT_DIR"] else { return }
        let png = XCUIScreen.main.screenshot().pngRepresentation
        try? png.write(to: URL(fileURLWithPath: dir).appendingPathComponent("libra-drag-\(name).png"))
    }
}
