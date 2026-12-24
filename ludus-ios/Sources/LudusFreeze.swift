#if DEBUG
import Foundation

/// DEBUG `LUDUS_FREEZE=<text>` (+ `LUDUS_FREEZE_N=n`, default 1, and `LUDUS_FREEZE_AFTER=s`,
/// default 0): `s` seconds after the n-th debug console line containing <text> (a PACE line,
/// `[Sfx] win`, `[LibraryVoice] …`, `[Notice] …`), the app stops itself (SIGSTOP), so the screen
/// holds that exact moment for a screenshot. Android does the same, so both platforms are shot at
/// the same game moment however loaded the machine is. Debug builds only.
enum LudusFreeze {
    private static let env = ProcessInfo.processInfo.environment
    private static let text = env["LUDUS_FREEZE"]
    private static let n = Int(env["LUDUS_FREEZE_N"] ?? "") ?? 1
    private static let after = Double(env["LUDUS_FREEZE_AFTER"] ?? "") ?? 0
    private static var seen = 0

    static func see(_ line: String) {
        guard let text, !text.isEmpty, line.contains(text) else { return }
        seen += 1
        guard seen == n else { return }
        NSLog("[Freeze] %.2fs after: %@", after, line)
        DispatchQueue.main.asyncAfter(deadline: .now() + after) {
            NSLog("[Freeze] now")
            fflush(stdout); fflush(stderr)
            kill(getpid(), SIGSTOP)
        }
    }
}
#endif
