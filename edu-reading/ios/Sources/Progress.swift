import SwiftUI

// Everything the app remembers, per child, on the device. No account, no server,
// no identifier — so there is nothing to leak and nothing to ask permission for.
//
// The important change is WHAT counts. Words used to be collected by swiping past
// their card, which is attendance. A word is read when the child says it aloud
// (the on-device listener) or, with the microphone off, when the grown-up marks
// it. Both are moments, and a moment is what a badge can hang on.
@Observable
final class Progress {
    var profileID: UUID?

    private(set) var readWords: Set<String> = []
    /// Vocabulary, kept apart from reading: a word found by ear in Find It, or said
    /// to a picture. Real progress for a two-year-old, but not decoding — so it no
    /// longer inflates "words read".
    private(set) var knownWords: Set<String> = []
    private(set) var seenLetters: Set<String> = []
    private(set) var readSentences: Set<String> = []
    private(set) var colours: Set<String> = []
    private(set) var shapes: Set<String> = []
    private(set) var counted: Set<Int> = []
    private(set) var awards: Set<String> = []
    private(set) var worlds: Set<String> = [World.free]
    private(set) var finishedDecks: Set<String> = []
    private(set) var quizRight: Int = 0
    private(set) var wroteLetters: Set<String> = []
    private(set) var spelledWords: Set<String> = []
    private(set) var drawings: Set<String> = []
    private(set) var books: Set<String> = []
    /// First Sound: right answers per phoneme — how the path knows a letter's
    /// sound is secure, not just met.
    private(set) var soundHits: [String: Int] = [:]
    /// Sound Hunt right answers (oral blending).
    private(set) var blendRight: Int = 0
    /// Stickers chosen at the end of each Play session, in order — the board fills.
    private(set) var stickers: [String] = []
    /// The grown-up's "start here": the path never places the child below it.
    private(set) var pathFloor: Int = 0
    private(set) var rhymeRight: Int = 0
    private(set) var matchWins: Int = 0
    private(set) var lastDay: String = ""

    /// Set by the engine when something is earned; the app shows it and clears it.
    var pending: [Award] = []

    struct Snapshot: Codable {
        var words: [String] = []; var letters: [String] = []; var sentences: [String] = []
        var colours: [String] = []; var shapes: [String] = []; var counted: [Int] = []
        var awards: [String] = []; var worlds: [String] = []; var decks: [String] = []
        var quizRight: Int = 0
        // Optional so a save written before these decks existed still decodes.
        var wrote: [String]?; var spelled: [String]?
        var rhyme: Int?; var match: Int?
        var known: [String]?; var drawn: [String]?; var books: [String]?
        var hits: [String: Int]?; var blend: Int?; var stickers: [String]?; var floor: Int?
        var lastDay: String = ""
    }

    private func key(_ id: UUID?) -> String { "sound-it-out.progress.\(id?.uuidString ?? "solo")" }

    func load(profile: UUID?) {
        profileID = profile
        readWords = []; seenLetters = []; readSentences = []; colours = []; shapes = []
        counted = []; awards = []; worlds = [World.free]; finishedDecks = []; lastDay = ""
        quizRight = 0; wroteLetters = []; spelledWords = []; rhymeRight = 0; matchWins = 0
        knownWords = []; drawings = []; books = []
        soundHits = [:]; blendRight = 0; stickers = []; pathFloor = 0
        guard let d = UserDefaults.standard.data(forKey: key(profile)),
              let s = try? JSONDecoder().decode(Snapshot.self, from: d) else { return }
        readWords = Set(s.words); seenLetters = Set(s.letters); readSentences = Set(s.sentences)
        colours = Set(s.colours); shapes = Set(s.shapes); counted = Set(s.counted)
        awards = Set(s.awards); worlds = Set(s.worlds).union([World.free])
        finishedDecks = Set(s.decks); lastDay = s.lastDay; quizRight = s.quizRight
        wroteLetters = Set(s.wrote ?? []); spelledWords = Set(s.spelled ?? [])
        rhymeRight = s.rhyme ?? 0; matchWins = s.match ?? 0
        knownWords = Set(s.known ?? []); drawings = Set(s.drawn ?? []); books = Set(s.books ?? [])
        soundHits = s.hits ?? [:]; blendRight = s.blend ?? 0
        stickers = s.stickers ?? []; pathFloor = s.floor ?? 0
    }

    private func save() {
        // Built field by field: as one literal the type-checker gives up on it.
        var s = Snapshot()
        s.words = Array(readWords)
        s.letters = Array(seenLetters)
        s.sentences = Array(readSentences)
        s.colours = Array(colours)
        s.shapes = Array(shapes)
        s.counted = Array(counted)
        s.awards = Array(awards)
        s.worlds = Array(worlds)
        s.decks = Array(finishedDecks)
        s.lastDay = lastDay
        s.quizRight = quizRight
        s.wrote = Array(wroteLetters)
        s.spelled = Array(spelledWords)
        s.rhyme = rhymeRight
        s.match = matchWins
        s.known = Array(knownWords)
        s.drawn = Array(drawings)
        s.books = Array(books)
        s.hits = soundHits; s.blend = blendRight; s.stickers = stickers; s.floor = pathFloor
        if let d = try? JSONEncoder().encode(s) {
            UserDefaults.standard.set(d, forKey: key(profileID))
        }
    }

    // MARK: earning

    func readWord(_ w: String)      { if readWords.insert(w.lowercased()).inserted { check() } }
    func knewWord(_ w: String)      { if knownWords.insert(w.lowercased()).inserted { check() } }
    func metLetter(_ l: String)     { if seenLetters.insert(l.lowercased()).inserted { check() } }
    func readSentence(_ s: String)  { if readSentences.insert(s).inserted { check() } }
    func namedColour(_ c: String)   { if colours.insert(c).inserted { check() } }
    func namedShape(_ s: String)    { if shapes.insert(s).inserted { check() } }
    func counted(_ n: Int)          { if counted.insert(n).inserted { check() } }
    func finishedDeck(_ d: String)  { if finishedDecks.insert(d).inserted { check() } }
    /// Traced a letter's shape with a finger; spelled a word from tiles. Both are
    /// doings rather than sayings — the two active-recall decks.
    func wroteLetter(_ l: String)   { if wroteLetters.insert(l.lowercased()).inserted { check() } }
    func heardFirstSound(_ phoneme: String) { soundHits[phoneme, default: 0] += 1; check() }
    func blended()                  { blendRight += 1; check() }
    func keptSticker(_ s: String)   { stickers.append(s); check() }
    func setPathFloor(_ i: Int)     { pathFloor = max(0, i); save() }

    /// Read a little book to the end AND answered its question about it.
    func finishedBook(_ t: String)  { if books.insert(t).inserted { check() } }
    func drewPicture(_ p: String)   { if drawings.insert(p).inserted { check() } }
    func spelledWord(_ w: String)   { if spelledWords.insert(w.lowercased()).inserted { check() } }
    func rhymeGot()                 { rhymeRight += 1; check() }
    func matchWon()                 { matchWins += 1; check() }
    /// A right answer out of several is the one unambiguous signal in the app.
    func answeredQuiz()             { quizRight += 1; check() }

    /// Called once when the app opens. Rewards coming back rather than never
    /// having left — there is no streak to break, so a holiday costs nothing.
    func openedToday() {
        let f = DateFormatter(); f.dateFormat = "yyyy-MM-dd"
        let today = f.string(from: Date())
        guard today != lastDay else { return }
        let hadBefore = !lastDay.isEmpty
        lastDay = today
        if hadBefore { grant("came-back") }
        save()
    }

    func has(_ id: String) -> Bool { awards.contains(id) }
    /// Dev builds let every theme be browsed without grinding out its award — but
    /// ephemerally: the unlocks are NOT written into `worlds`, so they never leak into
    /// the saved snapshot (a Release build on the same device still earns them honestly).
    /// DEBUG `-realunlocks` turns that off, so the locked places can be photographed.
    func opened(_ w: World) -> Bool {
        #if DEBUG
        return !Self.realUnlocks || worlds.contains(w.id)
        #else
        return worlds.contains(w.id)
        #endif
    }
    #if DEBUG
    private static let realUnlocks = ProcessInfo.processInfo.arguments.contains("-realunlocks")
    #endif
    func knows(word: String) -> Bool { readWords.contains(word.lowercased()) }

    // MARK: granting

    private func grant(_ id: String) {
        guard !awards.contains(id), let a = Awards.find(id) else { return }
        awards.insert(id)
        if let w = a.unlocksWorld { worlds.insert(w) }
        pending.append(a)
    }

    private func check() {
        let c = ReadingContent.shared
        if readWords.count >= 1   { grant("first-word") }
        if readWords.count >= 10  { grant("ten-words") }
        if readWords.count >= 25  { grant("twenty-five") }
        if readWords.count >= 50  { grant("fifty") }
        if readWords.count >= 100 { grant("hundred") }
        if seenLetters.count >= 13 { grant("letters-half") }
        if seenLetters.count >= c.letters.count { grant("all-letters") }
        if !readSentences.isEmpty { grant("a-sentence") }
        if colours.count >= c.colors.count { grant("all-colours") }
        if shapes.count >= c.shapes.count { grant("all-shapes") }
        if counted.isSuperset(of: Set(1...10)) { grant("count-ten") }
        if !finishedDecks.isEmpty { grant("a-deck") }
        if quizRight >= 1  { grant("first-quiz") }
        if quizRight >= 20 { grant("quiz-twenty") }
        if !wroteLetters.isEmpty { grant("first-write") }
        if wroteLetters.count >= c.letters.count { grant("all-written") }
        if !books.isEmpty { grant("first-book") }
        if books.count >= (c.books?.count ?? 99) { grant("all-books") }
        if !drawings.isEmpty { grant("first-drawing") }
        if drawings.count >= 10 { grant("ten-drawings") }
        if stickers.count >= 3 { grant("three-plays") }
        if !spelledWords.isEmpty { grant("first-spell") }
        if spelledWords.count >= 10 { grant("spell-ten") }
        if rhymeRight >= 1  { grant("first-rhyme") }
        if rhymeRight >= 10 { grant("rhyme-ten") }
        if matchWins >= 1 { grant("first-match") }
        if matchWins >= 5 { grant("match-five") }
        save()
    }

    func reset() {
        readWords = []; seenLetters = []; readSentences = []; colours = []; shapes = []
        counted = []; awards = []; worlds = [World.free]; finishedDecks = []; lastDay = ""
        quizRight = 0; wroteLetters = []; spelledWords = []; rhymeRight = 0; matchWins = 0
        knownWords = []; drawings = []; books = []
        soundHits = [:]; blendRight = 0; stickers = []; pathFloor = 0
        DrawingStore.shared.removeAll(for: profileID)   // "start over" includes the fridge
        save()
    }
}
