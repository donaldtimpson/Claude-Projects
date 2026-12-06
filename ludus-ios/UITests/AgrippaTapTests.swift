import XCTest

// Agrippa's Map without dragging: tap a piece in the tray (it is picked up and the ribbon says
// where to tap), then tap the map — the piece is judged where the map was tapped (here the open sea
// in a corner, so it's a miss and the ribbon names where it really goes).
final class AgrippaTapTests: XCTestCase {
    func testTapPieceThenTapMap() throws {
        let app = XCUIApplication()
        app.launchEnvironment = ["LUDUS_MUTE": "1", "LUDUS_GAME": "agrippaMap", "LUDUS_AUTOPLAY": "1",
                                 "LUDUS_START_LEVEL": "3", "LUDUS_AP_KIND": "1"]
        XCUIDevice.shared.orientation = .portrait
        app.launch()

        let piece = app.buttons.matching(NSPredicate(format: "label ENDSWITH %@", ", map piece")).firstMatch
        XCTAssertTrue(piece.waitForExistence(timeout: 10), "no tray piece")
        let name = piece.label.replacingOccurrences(of: ", map piece", with: "")
        piece.tap()
        let picked = app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH %@", "Now tap")).firstMatch
        XCTAssertTrue(picked.waitForExistence(timeout: 3), "tapping a piece should pick it up")

        let map = app.descendants(matching: .any)["agrippa.map"]
        XCTAssertTrue(map.exists, "no map")
        map.coordinate(withNormalizedOffset: CGVector(dx: 0.04, dy: 0.04)).tap()
        let judged = app.staticTexts.matching(NSPredicate(format: "label CONTAINS %@ AND NOT (label BEGINSWITH %@)", name, "Now tap")).firstMatch
        XCTAssertTrue(judged.waitForExistence(timeout: 3), "a tap on the map should place \(name)")
        XCTAssertFalse(picked.exists, "the piece should be put down")
    }
}
