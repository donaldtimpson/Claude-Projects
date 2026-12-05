import XCTest

// Draws a picture with a real finger (straight drags) and checks each part is
// accepted — including starting a little off the green dot, which v1 refused —
// and that finishing the last part moves on to colouring. Screenshots attached.
final class DrawStudioTests: XCTestCase {
    func testDrawRainWithAFinger() {
        let app = XCUIApplication()
        app.launchArguments = ["-screen", "drawpic", "rain"]
        app.launch()
        let canvas = app.otherElements["drawCanvas"]
        XCTAssertTrue(canvas.waitForExistence(timeout: 5))
        sleep(2)
        let f = canvas.frame
        let side = min(f.width, f.height)
        let ox = (f.width - side) / 2, oy = (f.height - side) / 2
        func at(_ x: CGFloat, _ y: CGFloat) -> XCUICoordinate {
            canvas.coordinate(withNormalizedOffset: .zero)
                .withOffset(CGVector(dx: ox + x * side, dy: oy + y * side))
        }
        // The four rain lines (DrawLibrary "rain"), each started slightly off its dot.
        let lines: [(CGFloat, CGFloat, CGFloat)] = [(0.28, 0.5, 0.66), (0.44, 0.5, 0.72), (0.6, 0.5, 0.66), (0.76, 0.5, 0.72)]
        for (i, l) in lines.enumerated() {
            at(l.0 + 0.03, l.1 - 0.02).press(forDuration: 0.05, thenDragTo: at(l.0, l.2 + 0.01),
                                             withVelocity: 250, thenHoldForDuration: 0.1)
            sleep(1)
            if i == 1 { attach("rain-half") }
        }
        sleep(1)
        attach("rain-colour")
        XCTAssertEqual(canvas.value as? String, "colour", "finishing the last line should open colouring")
        // Colour the cloud? It's given; scribble somewhere instead, then finish.
        at(0.2, 0.8).press(forDuration: 0.05, thenDragTo: at(0.8, 0.85), withVelocity: 400, thenHoldForDuration: 0)
        app.buttons["Finished"].tap()
        sleep(2)
        attach("rain-alive")
        XCTAssertEqual(canvas.value as? String, "alive")
    }

    private func attach(_ name: String) {
        let a = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        a.name = name; a.lifetime = .keepAlways; add(a)
    }
}
