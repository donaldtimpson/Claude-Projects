import XCTest

// A small capture script for flows the debug hooks can't reach by themselves (taps, rotation).
//   TEST_RUNNER_SCRIPT = "launch LUDUS_X=1,LUDUS_Y=2; wait 3; tap Play Ballista; tapxy 357 333;
//                         orient landscape; shot name; …"   (commands separated by ";")
//   TEST_RUNNER_SCREENSHOT_DIR = where the PNGs go
// Commands: launch <env> · wait <s> · tap <label> · tapid <identifier> · tapxy <x> <y> (points) ·
// press <label> <s> (long press) · attach (the running copy) · orient portrait|landscape|landscapeRight · shot <name> · home.
final class ScriptTests: XCTestCase {
    func testScript() throws {
        let env = ProcessInfo.processInfo.environment
        guard let script = env["SCRIPT"], let dir = env["SCREENSHOT_DIR"] else { return }
        try? FileManager.default.createDirectory(atPath: dir, withIntermediateDirectories: true)
        let app = XCUIApplication()
        func element(_ label: String) -> XCUIElement {
            let q = app.descendants(matching: .any).matching(NSPredicate(format: "label == %@ OR identifier == %@", label, label))
            return q.firstMatch
        }
        for raw in script.split(separator: ";") {
            let line = raw.trimmingCharacters(in: .whitespaces)
            guard !line.isEmpty else { continue }
            let cmd = line.split(separator: " ", maxSplits: 1).map(String.init)
            let arg = cmd.count > 1 ? cmd[1] : ""
            switch cmd[0] {
            case "launch":
                app.terminate()
                app.launchEnvironment = [:]
                for kv in arg.split(separator: ",") {
                    let p = kv.split(separator: "=", maxSplits: 1).map(String.init)
                    if p.count == 2 { app.launchEnvironment[p[0]] = p[1] }
                }
                app.launch()
            case "attach":   // drive the copy already running (launched with simctl), no relaunch
                app.activate()
            case "wait":
                Thread.sleep(forTimeInterval: Double(arg) ?? 1)
            case "tap", "tapid":
                let e = element(arg)
                if e.waitForExistence(timeout: 8) { e.tap() } else { print("SCRIPT no element \(arg)") }
            case "press":
                let parts = arg.split(separator: "|").map(String.init)
                let e = element(parts[0])
                if e.waitForExistence(timeout: 8) { e.press(forDuration: Double(parts.count > 1 ? parts[1] : "") ?? 2) }
            case "tapxy":
                let xy = arg.split(separator: " ").compactMap { Double($0) }
                if xy.count == 2 {
                    app.coordinate(withNormalizedOffset: .zero).withOffset(CGVector(dx: xy[0], dy: xy[1])).tap()
                }
            case "orient":
                XCUIDevice.shared.orientation = arg == "landscape" ? .landscapeLeft
                    : arg == "landscapeRight" ? .landscapeRight : .portrait
            case "shot":
                let shot = XCUIScreen.main.screenshot()
                try? shot.pngRepresentation.write(to: URL(fileURLWithPath: dir).appendingPathComponent("\(arg).png"))
            case "home":
                XCUIDevice.shared.press(.home)
            default:
                print("SCRIPT unknown \(line)")
            }
        }
    }
}
