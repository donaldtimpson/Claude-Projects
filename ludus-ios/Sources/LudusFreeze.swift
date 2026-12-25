import Foundation
import QuartzCore

/// The media clock a game reads for its timing (`CACurrentMediaTime`). In a DEBUG hold freeze
/// (`LUDUS_FREEZE_HOLD`, see `LudusFreeze`) it stops at the frozen moment, so the game holds still.
func ludusMediaTime() -> Double {
    #if DEBUG
    return LudusFreeze.media()
    #else
    return CACurrentMediaTime()
    #endif
}

/// A frame clock's date, held at the frozen moment in a DEBUG hold freeze (as `ludusMediaTime`).
func ludusFrameDate(_ d: Date) -> Date {
    #if DEBUG
    return LudusFreeze.frame(d)
    #else
    return d
    #endif
}

#if DEBUG
/// DEBUG `LUDUS_FREEZE=<text>` (+ `LUDUS_FREEZE_N=n`, default 1, and `LUDUS_FREEZE_AFTER=s`,
/// default 0): `s` seconds after the n-th debug console line containing <text> (a PACE line,
/// `[Sfx] win`, `[LibraryVoice] …`, `[Notice] …`), the app stops itself (SIGSTOP), so the screen
/// holds that exact moment for a screenshot. Android does the same, so both platforms are shot at
/// the same game moment however loaded the machine is. Debug builds only.
///
/// `LUDUS_FREEZE_HOLD=<settle s>`: the game clock (`ludusMediaTime` / `ludusFrameDate`) stops at
/// exactly `s` seconds after that line, measured from the line itself, so a busy main thread that
/// renders late still draws that moment; the app keeps rendering for <settle> more seconds (the
/// last frame lands, flying coins come to rest) and only then stops itself.
enum LudusFreeze {
    private static let env = ProcessInfo.processInfo.environment
    private static let text = env["LUDUS_FREEZE"]
    private static let n = Int(env["LUDUS_FREEZE_N"] ?? "") ?? 1
    private static let after = Double(env["LUDUS_FREEZE_AFTER"] ?? "") ?? 0
    private static let hold = Double(env["LUDUS_FREEZE_HOLD"] ?? "")
    private static var seen = 0
    private static var cap = Double.infinity
    private static var capDate = Date.distantFuture

    static func media() -> Double { min(CACurrentMediaTime(), cap) }
    static func frame(_ d: Date) -> Date { min(d, capDate) }

    /// `at`: the media time the line stands for (a beat scheduled ahead, e.g. "[Maestro] beat=40."),
    /// so a hold freeze stops the game clock exactly `after` seconds past that moment.
    static func see(_ line: String, at gameTime: Double? = nil) {
        guard let text, !text.isEmpty, line.contains(text) else { return }
        seen += 1
        guard seen == n else { return }
        NSLog("[Freeze] %.2fs after: %@", after, line)
        if let hold {
            let now = CACurrentMediaTime()
            cap = (gameTime ?? now) + after
            let wait = max(0, cap - now)
            capDate = Date().addingTimeInterval(cap - now)
            DispatchQueue.main.asyncAfter(deadline: .now() + wait) { NSLog("[Freeze] hold") }
            DispatchQueue.main.asyncAfter(deadline: .now() + wait + hold) { stopNow() }
            return
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + after) { stopNow() }
    }

    private static func stopNow() {
        NSLog("[Freeze] now")
        fflush(stdout); fflush(stderr)
        kill(getpid(), SIGSTOP)
    }
}
#endif
