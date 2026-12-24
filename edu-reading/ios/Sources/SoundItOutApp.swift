import SwiftUI

@main
struct SoundItOutApp: App {
    @State private var progress = Progress()
    @State private var settings = Settings()
    @State private var profiles = Profiles()

    var body: some Scene {
        WindowGroup {
            RootView()
                .environment(progress)
                .environment(settings)
                .environment(profiles)
                // The palette is a single fixed light one, chosen for a lit room
                // with an adult and a child sharing a screen.
                .preferredColorScheme(.light)
                // Type is fixed, whatever the system text size. Every word is sized
                // to the card, tile or game it sits in (a card word fills its
                // circle, a book line its page), and the reader is a small child, so
                // a larger setting only pushed words out of their cards: at the
                // accessibility sizes tile names truncated ("Look and…"). Android
                // pins its font scale to 1 for the same reason (MainActivity).
                .dynamicTypeSize(.large)
                .onAppear {
                    progress.load(profile: profiles.currentID)
                    progress.openedToday()
                    // Open into the current child's own world, if they have earned it.
                    // Skipped when -world forces a theme for screenshots.
                    var forced = false
                    #if DEBUG
                    forced = ProcessInfo.processInfo.arguments.contains("-world")
                    #endif
                    if !forced, let wid = profiles.current?.world {
                        let w = World.find(wid)
                        if progress.opened(w) { Skin.live.set(w) }
                    }
                    #if DEBUG
                    Seed.applyIfAsked(progress)
                    Seed.pathFloorIfAsked(progress)
                    #endif
                }
        }
    }
}

private struct RootView: View {
    @Environment(Profiles.self) private var profiles
    @Environment(Progress.self) private var progress
    @State private var picking = false

    var body: some View {
        content
            // Anything earned surfaces here, over whatever the child is doing, so
            // the moment is attached to the action that caused it.
            .awardToasts()
            .sheet(isPresented: $picking) { ProfilePicker() }
    }

    @ViewBuilder
    private var content: some View {
        #if DEBUG
        // `-screen home` is exactly a normal launch: wrapped in the debug stack below,
        // Home's own green tint lost to the theme accent in sheets and alerts.
        if let i = ProcessInfo.processInfo.arguments.firstIndex(of: "-screen"),
           i + 1 < ProcessInfo.processInfo.arguments.count,
           ProcessInfo.processInfo.arguments[i + 1] != "home" {
            let name = ProcessInfo.processInfo.arguments[i + 1]
            NavigationStack {
                switch name {
                case "letters":    LettersView(start: Int(ProcessInfo.processInfo.arguments.last ?? "") ?? 0)
                case "blending":   BlendingView()
                case "wordblending": WordBlendingView()
                case "trace":      TraceView()
                case "draw":       DrawHub()
                case "drawpic":    GuidedDrawView(picture: DrawLibrary.find(ProcessInfo.processInfo.arguments.last ?? "") ?? DrawLibrary.all[0])
                case "freedraw":   FreeDrawView()
                case "drawsheet":
                    ScrollView {
                        LazyVGrid(columns: Array(repeating: GridItem(.flexible()), count: 4), spacing: 4) {
                            ForEach(DrawLibrary.all) { p in
                                VStack(spacing: 0) {
                                    DrawArt(drawing: DrawLibrary.example(p))
                                    Text(p.name).font(.system(size: 9))
                                }
                                .background(.white)
                            }
                        }
                        .padding(4)
                    }
                case "gallery":    GalleryView()
                case "strokesheet": StrokeSheet(set: ProcessInfo.processInfo.arguments.last ?? "")
                case "spell":      SpellView()
                case "rhyme":      RhymeView()
                case "soundhunt":  SoundGameView(mode: .blend)
                case "firstsound": SoundGameView(mode: .first)
                case "lettersound": LetterSoundView()
                case "match":      MatchView()
                case "words":      WordsView()
                case "sentences":  SentencesView()
                case "books":      BooksView()
                case "session":    SessionView()
                case "home":       HomeView()
                case "book":       BookReader(book: ReadingContent.shared.books![0])
                case "heart":      HeartWordsView()
                case "pictures":   PictureWordsView()
                case "hub":        PictureDecksHub()
                case "colors":     ColorsView()
                case "shapes":     ShapesView()
                case "numbers":    NumbersView(start: Int(ProcessInfo.processInfo.arguments.last ?? "") ?? 0)
                case "world":      WorldView()
                case "quiz":       QuizView()
                case "profiles":   ProfilePicker()
                case "parent":     ParentGateView()
                case "shapesheet": ShapeSheet()
                case "colorsheet": ColourSheet()
                // The living backdrop alone, for eyeballing a theme's scene without
                // any cards or tiles over it.
                case "scene":      ZStack { Skin.live.ground; Backdrop() }.ignoresSafeArea()
                case "sounds":     SoundLab()
                default:           HomeView()
                }
            }
            .tint(Skin.live.accent)
        } else {
            HomeView()
        }
        #else
        HomeView()
        #endif
    }
}

#if DEBUG
/// Puts the app in a state worth photographing: `-seed 30` reads thirty words and
/// grants whatever that earns, so the badge shelf and the worlds are populated.
enum Seed {
    static func applyIfAsked(_ p: Progress) {
        let a = ProcessInfo.processInfo.arguments
        guard let i = a.firstIndex(of: "-seed"), i + 1 < a.count, let n = Int(a[i + 1]) else { return }
        p.reset()
        for w in ReadingContent.shared.pictureWords.prefix(n) { p.readWord(w.word) }
        for l in ReadingContent.shared.letters.prefix(min(n, 26)) { p.metLetter(l.lower) }
        // A child this far along has heard the first sounds right in First Sound,
        // so the grown-ups' letter grid reads like a real child's, not a blank one.
        // A child this far along has also done the ear work (rhymes, Sound Hunt), so
        // the path has moved on to the first letters, not back at Hearing sounds.
        if n >= 20, a.contains("-seeddrawings") {
            for _ in 0..<8 { p.rhymeGot(); p.blended() }
            for l in ReadingContent.shared.letters where "satpin".contains(l.lower) {
                p.heardFirstSound(ReadingContent.shared.phoneme(of: l))
                p.heardFirstSound(ReadingContent.shared.phoneme(of: l))
            }
        }
        // `-seedwriting`: every letter traced as well, so a child seeded with 100 words
        // has honestly earned every place (Fifty Words: Snow, One Hundred: Space,
        // Every Letter Written: Reef) for the places' screenshots.
        if a.contains("-seedwriting") {
            for l in ReadingContent.shared.letters { p.wroteLetter(l.lower) }
        }
        p.pending.removeAll()          // seeding should not fire a stack of toasts
        // `-seeddrawings`: a fridge with finished pictures, for screenshots.
        if a.contains("-seeddrawings") {
            let store = DrawingStore.shared
            store.load(p.profileID)
            for name in ["fish", "rocket", "house", "cat", "snowman"] {
                guard let pic = DrawLibrary.find(name) else { continue }
                store.keep(DrawLibrary.example(pic))
                p.drewPicture(name)
            }
            for s in ["🦄", "🚀", "🐬", "🌈", "🦖"] { p.keptSticker(s) }
            p.pending.removeAll()
        }
    }

    /// `-pathfloor n`: what "Start them at" does, so a session further along the
    /// path can be opened straight away (after `-seed`, which resets).
    static func pathFloorIfAsked(_ p: Progress) {
        let a = ProcessInfo.processInfo.arguments
        guard let i = a.firstIndex(of: "-pathfloor"), i + 1 < a.count, let n = Int(a[i + 1]) else { return }
        p.setPathFloor(n)
    }
}
#endif
