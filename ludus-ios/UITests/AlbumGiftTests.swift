import XCTest

// The laurel gift, end to end: a game won (LUDUS_GIFT leaves Ballista's gift due) ends with
// "A new card for your album!" on the game-over card; tapping it opens the album on the card's
// reveal (face, name, fact), "Make it gold!" turns it over to its question, and an answer is shown.
// Then the saving goal on the game-over card is a button that opens the album too.
final class AlbumGiftTests: XCTestCase {
    private var app: XCUIApplication!

    func testGiftOnGameOverOpensTheReveal() throws {
        app = XCUIApplication()
        app.launchEnvironment = ["LUDUS_MUTE": "1", "LUDUS_GAME": "ballista", "LUDUS_BOT": "0", "LUDUS_BOT_EVERY": "0.5",
                                 "LUDUS_START_LEVEL": "2", "LUDUS_ALBUM": "starter", "LUDUS_GIFT": "ballista", "LUDUS_GRANT": "40"]
        XCUIDevice.shared.orientation = .portrait
        app.launch()

        let gift = app.buttons["over.albumGift"]
        XCTAssertTrue(gift.waitForExistence(timeout: 60), "the game-over card shows the laurel's gift")
        XCTAssertTrue(gift.label.contains("Number Line"), "the gift is Ballista's card: \(gift.label)")
        gift.tap()

        let makeGold = app.buttons["recall.makeGold"]
        XCTAssertTrue(makeGold.waitForExistence(timeout: 10), "the album opens on the gift's reveal")
        XCTAssertTrue(app.staticTexts["Number Line"].exists, "the reveal names the card")
        makeGold.tap()
        XCTAssertTrue(app.staticTexts["On a number line, which way do the numbers get bigger?"].waitForExistence(timeout: 5),
                      "after the reveal, the question")
        app.buttons.matching(NSPredicate(format: "label CONTAINS[c] 'right'")).firstMatch.tap()
        XCTAssertTrue(app.buttons["DONE"].waitForExistence(timeout: 5), "an answer is shown")
    }

    func testGoalOnGameOverIsAButton() throws {
        app = XCUIApplication()
        app.launchEnvironment = ["LUDUS_MUTE": "1", "LUDUS_GAME": "ballista", "LUDUS_BOT": "0", "LUDUS_BOT_EVERY": "0.5",
                                 "LUDUS_START_LEVEL": "2", "LUDUS_ALBUM": "starter", "LUDUS_GRANT": "500"]
        XCUIDevice.shared.orientation = .portrait
        app.launch()

        let goal = app.buttons["over.albumGoal"]
        XCTAssertTrue(goal.waitForExistence(timeout: 60), "the game-over card shows the saving goal")
        goal.tap()
        XCTAssertTrue(app.staticTexts["MERCATUS · MARKET STALL"].waitForExistence(timeout: 10), "tapping it opens the album")
    }
}
