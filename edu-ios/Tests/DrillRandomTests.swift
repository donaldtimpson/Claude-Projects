import XCTest
@testable import Lyceum

// The seeded stream must be bit-for-bit the one Android draws (edu-android
// DrillRandomTest pins the same vectors), or the debug seed can't make the two apps
// show the same problem.
final class DrillRandomTests: XCTestCase {
    override func tearDown() {
        DrillRandom.seed = nil
        super.tearDown()
    }

    func testSeededIntsMatchTheSharedVector() {
        DrillRandom.seed = 7
        DrillRandom.restartStream()
        XCTAssertEqual((0..<6).map { _ in DrillRandom.int(in: 0...99) }, [87, 4, 46, 3, 74, 5])
    }

    func testSeededShuffleMatchesTheSharedVector() {
        DrillRandom.seed = 7
        DrillRandom.restartStream()
        XCTAssertEqual(Array(0...7).drillShuffled(), [1, 4, 5, 2, 6, 0, 3, 7])
    }

    func testRestartingReplaysTheStream() {
        DrillRandom.seed = 42
        DrillRandom.restartStream()
        let a = (0..<5).map { _ in DrillRandom.int(in: -12...12) }
        DrillRandom.restartStream()
        XCTAssertEqual((0..<5).map { _ in DrillRandom.int(in: -12...12) }, a)
    }
}
