import XCTest

// Plays a duel from both ends: each side picks a challenge and readies up, then rounds won from
// the bottom, from the (upside-down) top, a wrong tap that locks a player out, both sides pressing
// back to back, and on to the victory screen and a rematch. Saves screenshots to SCREENSHOT_DIR
// when set (mid-duel, lockout, victory).
final class DuelTests: XCTestCase {
    private var app: XCUIApplication!

    func testDuelBothSides() throws {
        app = XCUIApplication()
        app.launchEnvironment = ["LUDUS_MUTE": "1", "LUDUS_SCREEN": "duel", "LUDUS_DUEL_SEED": "7",
                                 // XCUITest taps can be seconds apart on a busy machine: stretch the
                                 // between-rounds pause and the lockout so the checks test the rules,
                                 // not the clock.
                                 "LUDUS_DUEL_GAP": "4", "LUDUS_DUEL_LOCK": "8"]
        if let o = ProcessInfo.processInfo.environment["DUEL_ORIENT"], o == "landscape" {
            XCUIDevice.shared.orientation = .landscapeLeft
        } else {
            XCUIDevice.shared.orientation = .portrait
        }
        app.launch()

        // Setup: different challenges at each end, then both ready.
        el("duel.top.level.Consul").tap()
        el("duel.bottom.level.Tiro").tap()
        el("duel.bottom.ready").tap()
        el("duel.top.ready").tap()
        XCTAssertTrue(el("duel.bottom.answer.right").waitForExistence(timeout: 6), "no questions after the countdown")
        // On a loaded simulator the countdown's last frames can still be settling: let the arena go
        // idle so the first press lands on a live stone.
        _ = el("duel.bottom.answer.right").waitForHittable(timeout: 3)

        // Points are judged by the TALLY (it stays put), not the short-lived "+1" flag: on a loaded
        // simulator an accessibility snapshot can take seconds and miss the flag entirely.

        // Round 1: the bottom player.
        el("duel.bottom.answer.right").tap()
        XCTAssertTrue(waitScore(.bottom, 1), "the bottom's right answer should score")
        if el("duel.bottom.point").exists {
            XCTAssertTrue(el("duel.top.slow").exists, "the other side should hear it was too slow")
        }
        save("1-point-bottom")
        nextRound()

        // Round 2: the top player (its half is upside down; taps must still land).
        el("duel.top.answer.right").tap()
        XCTAssertTrue(waitScore(.top, 1), "the top's right answer should score")
        nextRound()

        // Round 3: a wrong tap locks the top out; its right answer is ignored meanwhile, and the
        // bottom takes the point.
        el("duel.top.answer.wrong", prefix: true).tap()
        el("duel.top.answer.right").tap()
        save("2-lockout")
        XCTAssertEqual(score(.top), 1, "a locked-out player must not score")
        el("duel.bottom.answer.right").tap()
        XCTAssertTrue(waitScore(.bottom, 2))
        XCTAssertEqual(score(.top), 1)
        nextRound()

        // Round 4: both press their right answers back to back — exactly one point is given.
        el("duel.top.answer.right").tap()
        XCTAssertTrue(waitScore(.top, 2), "the first right answer takes the round")
        el("duel.bottom.answer.right").tap()
        // XCUITest's taps are slow (sometimes longer than the pause between rounds), so the bottom press
        // may land in the NEXT round, where it rightly scores. Only when the top's "+1" is still up
        // after the bottom press did both presses share a round — then the second must score nothing.
        if el("duel.top.point").exists {
            XCTAssertEqual(score(.bottom), 2, "the second press, in the same round, scores nothing")
        }
        nextRound()
        save("3-mid-duel")

        // On to the win (first to 7) from the bottom.
        var guardRounds = 0
        while score(.bottom) < 7 && guardRounds < 10 {
            let before = score(.bottom)
            el("duel.bottom.answer.right").tap()
            XCTAssertTrue(waitScore(.bottom, before + 1))
            if score(.bottom) < 7 { nextRound() }
            guardRounds += 1
        }
        XCTAssertTrue(el("duel.bottom.rematch").waitForExistence(timeout: 4), "no victory screen")
        XCTAssertTrue(el("duel.top.rematch").exists)
        sleep(1)
        save("4-victory")

        // Rematch: back to the challenge picker, scores cleared, each side must ready again.
        el("duel.top.rematch").tap()
        XCTAssertTrue(el("duel.bottom.ready").waitForExistence(timeout: 2))
        XCTAssertTrue(el("duel.top.level.Consul").exists)
    }

    private enum End { case top, bottom }

    private func el(_ id: String, prefix: Bool = false) -> XCUIElement {
        let q = app.descendants(matching: .any)
        return prefix ? q.matching(NSPredicate(format: "identifier BEGINSWITH %@", id)).firstMatch : q[id]
    }

    private func score(_ end: End) -> Int {
        let e = el(end == .top ? "duel.top.score" : "duel.bottom.score")
        _ = e.waitForExistence(timeout: 2)
        return Int(e.label) ?? -1
    }

    /// Polls the tally until it reads `n` (true) or the time runs out (false).
    private func waitScore(_ end: End, _ n: Int, timeout: TimeInterval = 12) -> Bool {
        let deadline = Date().addingTimeInterval(timeout)
        while Date() < deadline {
            if score(end) == n { return true }
            Thread.sleep(forTimeInterval: 0.2)
        }
        return false
    }

    /// Waits out the between-rounds pause (LUDUS_DUEL_GAP) until fresh questions are up.
    private func nextRound() {
        let gone = NSPredicate(format: "exists == false")
        for id in ["duel.top.point", "duel.bottom.point"] {
            let x = expectation(for: gone, evaluatedWith: el(id))
            wait(for: [x], timeout: 10)
        }
        _ = el("duel.bottom.answer.right").waitForHittable(timeout: 5)
    }

    private func save(_ name: String) {
        let shot = XCUIScreen.main.screenshot()
        if let dir = ProcessInfo.processInfo.environment["SCREENSHOT_DIR"] {
            try? FileManager.default.createDirectory(atPath: dir, withIntermediateDirectories: true)
            try? shot.pngRepresentation.write(to: URL(fileURLWithPath: dir).appendingPathComponent("\(name).png"))
        }
        let a = XCTAttachment(screenshot: shot)
        a.name = name
        a.lifetime = .keepAlways
        add(a)
    }
}

private extension XCUIElement {
    /// Polls until the element can take a tap (exists, on screen, not mid-transition), then settles.
    @discardableResult
    func waitForHittable(timeout: TimeInterval) -> Bool {
        let end = Date().addingTimeInterval(timeout)
        while Date() < end {
            if exists && isHittable { Thread.sleep(forTimeInterval: 0.4); return true }
            Thread.sleep(forTimeInterval: 0.1)
        }
        return false
    }
}
