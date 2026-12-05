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

    /// One touch finishes one part: a finger that keeps going after the head must
    /// not also place the eyes (the v2.0 review found it placed all three buttons).
    func testSnowmanOneTouchOnePart() {
        let app = XCUIApplication()
        app.launchArguments = ["-screen", "drawpic", "snowman"]
        app.launch()
        let canvas = app.otherElements["drawCanvas"]
        XCTAssertTrue(canvas.waitForExistence(timeout: 5))
        sleep(2)
        let f = canvas.frame
        let side = min(f.width, f.height)
        let ox = (f.width - side) / 2, oy = (f.height - side) / 2
        func at(_ x: CGFloat, _ y: CGFloat) -> XCUICoordinate {
            canvas.coordinate(withNormalizedOffset: .zero).withOffset(CGVector(dx: ox + x * side, dy: oy + y * side))
        }
        /// A circle as short chained drags (the finger may lift and carry on).
        func circle(_ cx: CGFloat, _ cy: CGFloat, _ r: CGFloat, from a0: CGFloat, overshootTo extra: (CGFloat, CGFloat)? = nil) {
            var a = a0
            for k in 0..<18 {
                let b = a - 20
                let p = (cx + r * cos(a * .pi / 180), cy + r * sin(a * .pi / 180))
                let q = (cx + r * cos(b * .pi / 180), cy + r * sin(b * .pi / 180))
                let end = (k == 17 ? extra : nil) ?? q
                at(p.0, p.1).press(forDuration: 0.02, thenDragTo: at(end.0, end.1), withVelocity: 300, thenHoldForDuration: 0)
                a = b
            }
        }
        circle(0.5, 0.68, 0.24, from: 90)
        sleep(1)
        XCTAssertEqual(canvas.value as? String, "trace 1", "the body should be done")
        // The head's last segment carries on over BOTH eyes in the same touch.
        circle(0.5, 0.3, 0.15, from: -90, overshootTo: (0.55, 0.27))
        sleep(1)
        attach("snowman-after-head")
        XCTAssertEqual(canvas.value as? String, "trace 2", "the head only — the eyes need their own taps")
        at(0.45, 0.27).tap(); at(0.55, 0.27).tap()
        sleep(1)
        XCTAssertEqual(canvas.value as? String, "trace 4", "one tap, one eye")
    }

    /// The tree ends with grass the child draws any way they like.
    func testTreeWithFreeGrass() {
        let app = XCUIApplication()
        app.launchArguments = ["-screen", "drawpic", "tree"]
        app.launch()
        let canvas = app.otherElements["drawCanvas"]
        XCTAssertTrue(canvas.waitForExistence(timeout: 5))
        sleep(2)
        let f = canvas.frame
        let side = min(f.width, f.height)
        let ox = (f.width - side) / 2, oy = (f.height - side) / 2
        func at(_ x: CGFloat, _ y: CGFloat) -> XCUICoordinate {
            canvas.coordinate(withNormalizedOffset: .zero).withOffset(CGVector(dx: ox + x * side, dy: oy + y * side))
        }
        func drag(_ pts: [(CGFloat, CGFloat)]) {
            for (a, b) in zip(pts, pts.dropFirst()) {
                at(a.0, a.1).press(forDuration: 0.02, thenDragTo: at(b.0, b.1), withVelocity: 300, thenHoldForDuration: 0)
            }
        }
        let crown = (0...18).map { k -> (CGFloat, CGFloat) in
            let a = (-90 - CGFloat(k) * 20) * .pi / 180
            return (0.5 + 0.26 * cos(a), 0.33 + 0.26 * sin(a))
        }
        drag(crown)
        drag([(0.44, 0.57), (0.44, 0.76), (0.44, 0.95), (0.56, 0.95), (0.56, 0.76), (0.56, 0.57)])
        at(0.38, 0.3).tap(); at(0.6, 0.24).tap(); at(0.55, 0.43).tap()
        sleep(2)
        XCTAssertEqual(canvas.value as? String, "trace 5", "crown, trunk and three apples")
        // Grass: one free zigzag along the bottom, in a single touch.
        at(0.1, 0.95).press(forDuration: 0.05, thenDragTo: at(0.9, 0.9), withVelocity: 400, thenHoldForDuration: 0.1)
        sleep(2)
        attach("tree-colour")
        XCTAssertEqual(canvas.value as? String, "colour", "the grass finishes the drawing")
    }

    private func mapper(_ canvas: XCUIElement) -> (CGFloat, CGFloat) -> XCUICoordinate {
        let f = canvas.frame
        let side = min(f.width, f.height)
        let ox = (f.width - side) / 2, oy = (f.height - side) / 2
        return { x, y in canvas.coordinate(withNormalizedOffset: .zero).withOffset(CGVector(dx: ox + x * side, dy: oy + y * side)) }
    }

    /// A swipe straight through a small circle is not drawing it; going round it
    /// — either way — is.
    func testSmallCircleNeedsTheWayRoundEitherWay() {
        let app = XCUIApplication()
        app.launchArguments = ["-screen", "drawpic", "flower"]
        app.launch()
        let canvas = app.otherElements["drawCanvas"]
        XCTAssertTrue(canvas.waitForExistence(timeout: 5))
        sleep(2)
        let at = mapper(canvas)
        // Petal 1: A .5 .14 .1 — a quick swipe down through it.
        at(0.5, 0.04).press(forDuration: 0.02, thenDragTo: at(0.5, 0.25), withVelocity: 500, thenHoldForDuration: 0)
        sleep(1)
        XCTAssertEqual(canvas.value as? String, "trace 0", "a swipe through the petal must not finish it")
        // Now round it CLOCKWISE (the guide runs anticlockwise).
        for k in 0..<18 {
            let a = (-90 + CGFloat(k) * 20) * .pi / 180, b = (-90 + CGFloat(k + 1) * 20) * .pi / 180
            at(0.5 + 0.1 * cos(a), 0.14 + 0.1 * sin(a)).press(forDuration: 0.02,
                thenDragTo: at(0.5 + 0.1 * cos(b), 0.14 + 0.1 * sin(b)), withVelocity: 200, thenHoldForDuration: 0)
        }
        sleep(1)
        attach("flower-petal-reverse")
        XCTAssertEqual(canvas.value as? String, "trace 1", "the other way round still counts")
    }

    /// Grass is many blades: the free part stays open while the child keeps drawing.
    func testFreeGrassTakesManyBlades() {
        let app = XCUIApplication()
        app.launchArguments = ["-screen", "drawpic", "-drawstate", "freegrass", "tree"]
        app.launch()
        let canvas = app.otherElements["drawCanvas"]
        XCTAssertTrue(canvas.waitForExistence(timeout: 5))
        sleep(2)
        let at = mapper(canvas)
        XCTAssertEqual(canvas.value as? String, "trace 5")
        for x in stride(from: CGFloat(0.12), through: 0.84, by: 0.12) {
            at(x, 0.97).press(forDuration: 0.02, thenDragTo: at(x + 0.03, 0.87), withVelocity: 300, thenHoldForDuration: 0)
            XCTAssertEqual(canvas.value as? String, "trace 5", "still drawing grass")
        }
        sleep(3)
        attach("grass-blades")
        XCTAssertEqual(canvas.value as? String, "colour")
    }

    /// Choose-your-own: after the cat's head, the child picks the ears' shape.
    func testCatOffersEarChoices() {
        let app = XCUIApplication()
        app.launchArguments = ["-screen", "drawpic", "cat"]
        app.launch()
        let canvas = app.otherElements["drawCanvas"]
        XCTAssertTrue(canvas.waitForExistence(timeout: 5))
        sleep(2)
        let at = mapper(canvas)
        for k in 0..<18 {
            let a = (-90 - CGFloat(k) * 20) * .pi / 180, b = (-90 - CGFloat(k + 1) * 20) * .pi / 180
            at(0.5 + 0.3 * cos(a), 0.58 + 0.3 * sin(a)).press(forDuration: 0.02,
                thenDragTo: at(0.5 + 0.3 * cos(b), 0.58 + 0.3 * sin(b)), withVelocity: 300, thenHoldForDuration: 0)
        }
        sleep(1)
        XCTAssertEqual(canvas.value as? String, "trace 1")
        let round = app.buttons["Choice 2"]
        XCTAssertTrue(round.waitForExistence(timeout: 3), "the ear choices should appear")
        attach("cat-ear-choice")
        round.tap()
        sleep(2)
        attach("cat-round-ear-guide")
        XCTAssertFalse(app.buttons["Choice 2"].exists, "choosing moves on to drawing it")
    }
}
