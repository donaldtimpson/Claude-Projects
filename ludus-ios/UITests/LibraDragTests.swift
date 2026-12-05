import XCTest

// Libra by hand: real drags off the pans (not the autoplayer), so the gesture path — pick up,
// drop to the floor, the beam tipping, the half-made-move chips, the move committing — is
// exercised. Pins the content kind with LUDUS_LIBRA_KIND (LIBRA_KIND, default 2 = x + a = b).
// Saves screenshots to SCREENSHOT_DIR when set.
final class LibraDragTests: XCTestCase {
    private var app: XCUIApplication!

    func testDragOffBothPans() throws {
        app = XCUIApplication()
        let kind = ProcessInfo.processInfo.environment["LIBRA_KIND"] ?? "2"
        app.launchEnvironment = ["LUDUS_MUTE": "1", "LUDUS_GAME": "libra", "LUDUS_AUTOPLAY": "1",
                                 "LUDUS_START_LEVEL": "3", "LUDUS_LIBRA_KIND": kind]
        XCUIDevice.shared.orientation = .portrait
        app.launch()
        sleep(3)
        save("0-start")
        let w = app.windows.firstMatch
        let size = w.frame.size
        func pt(_ x: CGFloat, _ y: CGFloat) -> XCUICoordinate {
            w.coordinate(withNormalizedOffset: CGVector(dx: x / size.width, dy: y / size.height))
        }
        // Off the left pan onto the floor.
        pt(size.width * 0.27, 452).press(forDuration: 0.2, thenDragTo: pt(size.width * 0.3, 720))
        sleep(1)
        save("1-left-off")
        // Off the right pan.
        pt(size.width * 0.79, 452).press(forDuration: 0.2, thenDragTo: pt(size.width * 0.7, 720))
        sleep(1)
        save("2-right-off")
        sleep(3)
        save("3-after")
    }

    private func save(_ name: String) {
        guard let dir = ProcessInfo.processInfo.environment["SCREENSHOT_DIR"] else { return }
        let png = XCUIScreen.main.screenshot().pngRepresentation
        try? png.write(to: URL(fileURLWithPath: dir).appendingPathComponent("libra-drag-\(name).png"))
    }
}
