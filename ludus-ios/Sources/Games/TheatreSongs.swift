import Foundation

// MARK: - TheatreSongs — the folk tunes children already carry in their heads
//
// The openings of well-known public-domain songs, with their real rhythms, written phrase by
// phrase so a game can ask for just the first bit (Hot Cross Buns' "E D C") or more of it.
// Every note is a white key in the octave starting at middle C — a letter means C4 … B4, and the
// highest any song here reaches is A4; durations are in quarter-note beats
// (6/8 songs written in quarters: an eighth = 0.5, a dotted quarter = 1.5).
//
// Echo's Cave sings them (copy her / spot her wrong note); Piano Mouse asks for their first phrase.
// `LUDUS_SELFCHECK` re-derives every note's letter name and compares it with the hand-written text.

struct SongNote: Equatable { let midi: Int; let beats: Double }

struct FolkSong {
    let name: String
    let emoji: String
    /// Phrases as written: letters (each one the white key in C4…B4) and beats, e.g. ("E D C", "1 1 2").
    let written: [(letters: String, beats: String)]
    /// Very well known (safe for "Echo sang one note WRONG — which?").
    let famous: Bool

    let phrases: [[SongNote]]

    init(name: String, emoji: String, written: [(letters: String, beats: String)], famous: Bool) {
        self.name = name; self.emoji = emoji; self.written = written; self.famous = famous
        phrases = written.map { p in
            let ls = p.letters.split(separator: " ").map(String.init)
            let bs = p.beats.split(separator: " ").compactMap { Double($0) }
            return zip(ls, bs).map { SongNote(midi: 60 + Spelled.naturalPC[Spelled.letters.firstIndex(of: $0.0) ?? 0], beats: $0.1) }
        }
    }
    /// The first `k` phrases as one tune.
    func opening(_ k: Int) -> [SongNote] { Array(phrases.prefix(max(1, k)).joined()) }
    /// How many notes the first `k` phrases hold.
    func count(_ k: Int) -> Int { opening(k).count }
}

let folkSongs: [FolkSong] = [
    FolkSong(name: "Hot Cross Buns", emoji: "🥯",
             written: [("E D C", "1 1 2"), ("E D C", "1 1 2"), ("C C C C D D D D", "0.5 0.5 0.5 0.5 0.5 0.5 0.5 0.5"), ("E D C", "1 1 2")], famous: true),
    FolkSong(name: "Mary Had a Little Lamb", emoji: "🐑",
             written: [("E D C D", "1 1 1 1"), ("E E E", "1 1 2"), ("D D D", "1 1 2"), ("E G G", "1 1 2")], famous: true),
    FolkSong(name: "Au Clair de la Lune", emoji: "🌙",
             written: [("C C C D", "1 1 1 1"), ("E D", "2 2"), ("C E D D", "1 1 1 1"), ("C", "4")], famous: false),
    FolkSong(name: "This Old Man", emoji: "👴",
             written: [("G E G", "1 1 2"), ("G E G", "1 1 2")], famous: true),
    FolkSong(name: "Frère Jacques", emoji: "🔔",
             written: [("C D E C", "1 1 1 1"), ("C D E C", "1 1 1 1"), ("E F G", "1 1 2"), ("E F G", "1 1 2")], famous: true),
    FolkSong(name: "Twinkle, Twinkle, Little Star", emoji: "⭐️",
             written: [("C C G G", "1 1 1 1"), ("A A G", "1 1 2"), ("F F E E", "1 1 1 1"), ("D D C", "1 1 2")], famous: true),
    FolkSong(name: "Jingle Bells", emoji: "🛷",
             written: [("E E E", "1 1 2"), ("E E E", "1 1 2"), ("E G C D", "1 1 1.5 0.5"), ("E", "4")], famous: true),
    FolkSong(name: "Old MacDonald", emoji: "🐮",
             written: [("F F F C", "1 1 1 1"), ("D D C", "1 1 2"), ("A A G G", "1 1 1 1"), ("F", "2")], famous: true),
    FolkSong(name: "London Bridge", emoji: "🌉",
             written: [("G A G F", "1.5 0.5 1 1"), ("E F G", "1 1 2"), ("D E F", "1 1 2"), ("E F G", "1 1 2")], famous: true),
    FolkSong(name: "Ode to Joy", emoji: "🎻",
             written: [("E E F G", "1 1 1 1"), ("G F E D", "1 1 1 1"), ("C C D E", "1 1 1 1"), ("E D D", "1.5 0.5 2")], famous: false),
    FolkSong(name: "Row, Row, Row Your Boat", emoji: "🚣",
             written: [("C C C D E", "1.5 1.5 1 0.5 1.5"), ("E D E F G", "1 0.5 1 0.5 3")], famous: true),
]

#if DEBUG
/// Hand-written melodies (letter names, phrases run together) to check the tables against.
private let folkCheck: [String: String] = [
    "Hot Cross Buns": "E D C E D C C C C C D D D D E D C",
    "Mary Had a Little Lamb": "E D C D E E E D D D E G G",
    "Au Clair de la Lune": "C C C D E D C E D D C",
    "This Old Man": "G E G G E G",
    "Frère Jacques": "C D E C C D E C E F G E F G",
    "Twinkle, Twinkle, Little Star": "C C G G A A G F F E E D D C",
    "Jingle Bells": "E E E E E E E G C D E",
    "Old MacDonald": "F F F C D D C A A G G F",
    "London Bridge": "G A G F E F G D E F E F G",
    "Ode to Joy": "E E F G G F E D C C D E E D D",
    "Row, Row, Row Your Boat": "C C C D E E D E F G",
]

/// Every song: letters match the hand-written melody, letters/beats line up, phrases fill whole
/// beats (a 6/8 phrase may end on a half), notes are white keys within C4…B4.
func folkSongCheck() -> [String] {
    var fails: [String] = []
    for s in folkSongs {
        for p in s.written where p.letters.split(separator: " ").count != p.beats.split(separator: " ").count {
            fails.append("\(s.name): letters/beats mismatch in \(p.letters)")
        }
        let notes = s.opening(s.written.count)
        let names = notes.map { whiteKeyName($0.midi).name }.joined(separator: " ")
        if names != folkCheck[s.name] { fails.append("\(s.name): \(names)") }
        if notes.contains(where: { $0.midi < 60 || $0.midi > 71 || isBlackKey($0.midi) || $0.beats <= 0 }) { fails.append("\(s.name) range") }
        for ph in s.phrases {
            let b = ph.reduce(0) { $0 + $1.beats }
            if (b * 2).rounded() != b * 2 { fails.append("\(s.name) phrase beats \(b)") }
        }
    }
    return fails
}
#endif
