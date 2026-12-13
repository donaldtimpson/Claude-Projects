import XCTest

// Landscape captures for the iPhone/Android comparison document. Same launch
// arguments as the portrait captures (-fixeddeal deals the same cards as the
// Android build's `fixeddeal` extra), rotated here because simctl cannot rotate.
// Pull the shots out of the result bundle as LandscapeShot.swift describes.
final class ParityLandscape: XCTestCase {
    private func shot(_ name: String) {
        let a = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        a.name = name
        a.lifetime = .keepAlways
        add(a)
    }

    private func open(_ args: [String]) -> XCUIApplication {
        let app = XCUIApplication()
        app.launchArguments = args + ["-fixeddeal", "-fakespeech"]
        app.launch()
        XCUIDevice.shared.orientation = .landscapeLeft
        return app
    }

    func testHomeGameBookInLandscape() {
        var app = open(["-screen", "home"])
        sleep(4); shot("landscape-home"); app.terminate()

        app = open(["-screen", "rhyme"])
        sleep(9); shot("landscape-rhyme"); app.terminate()

        // The first book, paged through to its picture question.
        app = open(["-screen", "book", "Sam and the Cat"])
        sleep(3)
        for _ in 0..<7 { app.swipeLeft(); sleep(1) }
        sleep(3); shot("landscape-book-question"); app.terminate()

        XCUIDevice.shared.orientation = .portrait
    }
}
