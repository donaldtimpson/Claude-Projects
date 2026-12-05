import AVFoundation

// MARK: - The audio session, set up OFF the main thread
//
// `AVAudioSession.setCategory` / `setActive` are blocking IPC to the media server; on a cold launch
// (or a loaded device) they can stall for seconds, and on the main thread that froze the launch on a
// blank screen. Every session change from the shell, the sound kit and the voice goes through this
// one serial queue instead, in the order asked. Playing doesn't wait for it: the synthesizer and the
// engine start on the default session and pick the category up as soon as it lands.

enum LudusAudio {
    private static let queue = DispatchQueue(label: "ludus.audio-session", qos: .userInitiated)

    /// Speech through the silent switch (pre-readers depend on it), mixing with other audio.
    static func forSpeech() {
        queue.async {
            let s = AVAudioSession.sharedInstance()
            try? s.setCategory(.playback, mode: .spokenAudio, options: [.mixWithOthers])
            try? s.setActive(true)
        }
    }

    /// Sound effects: respect the silent switch (`.ambient`), unless speech or music already holds
    /// the session in `.playback` — then ride along.
    static func forEffects() {
        queue.async {
            let s = AVAudioSession.sharedInstance()
            if s.category != .playback {
                try? s.setCategory(.ambient, mode: .default, options: [.mixWithOthers])
            }
            try? s.setActive(true)
        }
    }
}
