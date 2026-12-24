import SwiftUI

// MARK: - Worlds catalog + game routing
//
// The arcade is organised into subject "worlds" (one per landmark on the map), each holding a
// handful of games. A game with a non-nil `game: GameID` is playable; nil = not built yet (the
// landing page hides it). Each entry carries what the landing page and intro card show: an
// emblem, a one-line premise, 2–3 picture-led "how to play" lines and the laurel goals (GameKit).

enum GameID: String, Identifiable, Hashable {
    // Temple · Math
    case ballista, omnibus, timesTableNinja, fountain, libra
    // Lighthouse · Geography
    case flagFrenzy, pharosBeam, zooFerry, pigeonPost, agrippaMap
    // Library · Language Arts
    case polyphemus, scrollCatcher, minervaOwl, wordBridge, synonymSnake
    // Colosseum · Logic
    case portaCustos, torches, chariotCode, whereLeo, mosaicMender
    // Vesuvius · Science
    case critterSort, dressMarcus, zookeeper, seesaw, forge
    // Forum · History
    case timeGuard, caesarWheel, milestone, dig, chariot
    // Market · Money
    case figStall, porcus, clockTower, bakery, donkeyDeal
    // Theatre · Music
    case pianoMouse, maestroMouse, comedyTragedy, galleyDrum, echoCave
    var id: String { rawValue }
}

/// Maps a game id to its full-screen view. The per-game best-score key is the raw value.
@ViewBuilder
func ludusGame(_ id: GameID, onClose: @escaping () -> Void) -> some View {
    switch id {
    case .ballista:        TempleBallistaView(onClose: onClose)
    case .omnibus:         OmnibusView(onClose: onClose)
    case .timesTableNinja: TimesTableNinjaView(onClose: onClose)
    case .fountain:        TempleFountainView(onClose: onClose)
    case .libra:           TempleLibraView(onClose: onClose)
    case .flagFrenzy:      FlagFrenzyView(onClose: onClose)
    case .pharosBeam:      PharosBeamView(onClose: onClose)
    case .zooFerry:        MenagerieView(onClose: onClose)
    case .pigeonPost:      PigeonPostView(onClose: onClose)
    case .agrippaMap:      AgrippaMapView(onClose: onClose)
    case .minervaOwl:      MinervaOwlView(onClose: onClose)
    case .wordBridge:      WordBridgeView(onClose: onClose)
    case .synonymSnake:    SynonymSnakeView(onClose: onClose)
    case .polyphemus:      PolyphemusView(onClose: onClose)
    case .scrollCatcher:   ScriptoriumView(onClose: onClose)
    case .portaCustos:     PortaCustosView(onClose: onClose)
    case .torches:         ArenaSeatingView(onClose: onClose)   // was Torches of the Arena (id kept for laurels)
    case .chariotCode:     ChariotCodeView(onClose: onClose)
    case .whereLeo:        WhereLeoView(onClose: onClose)
    case .mosaicMender:    MosaicMenderView(onClose: onClose)
    case .critterSort:     CritterSwipeView(onClose: onClose)
    case .seesaw:          SeesawView(onClose: onClose)
    case .forge:           ForgeView(onClose: onClose)
    case .dressMarcus:     EurekaBathView(onClose: onClose)
    case .zookeeper:       ZookeeperView(onClose: onClose)
    case .timeGuard:       TimeGuardView(onClose: onClose)
    case .caesarWheel:     CaesarWheelView(onClose: onClose)
    case .milestone:       MilestoneMasonView(onClose: onClose)
    case .dig:             TheDigView(onClose: onClose)
    case .chariot:         ChariotRaceView(onClose: onClose)
    case .figStall:        FigStallView(onClose: onClose)
    case .porcus:          PorcusView(onClose: onClose)
    case .clockTower:      ClockTowerView(onClose: onClose)
    case .bakery:          BakeryView(onClose: onClose)
    case .donkeyDeal:      DonkeyDealView(onClose: onClose)
    case .pianoMouse:      PianoMouseView(onClose: onClose)
    case .maestroMouse:    MaestroMouseView(onClose: onClose)
    case .comedyTragedy:   ComedyTragedyView(onClose: onClose)
    case .galleyDrum:      GalleyDrumView(onClose: onClose)
    case .echoCave:        EchoCaveView(onClose: onClose)
    }
}

struct GameSpec: Identifiable, Hashable {
    let title: String
    let mechanic: String
    let premise: String
    let game: GameID?     // nil = not built yet
    var icon: String = "🎲"               // the game's emblem (landing page, intro card)
    var howTo: [HowTo] = []               // 2–3 short lines for the intro card
    var goal: GameGoal = .standard        // laurel levels (GameKit)
    var id: String { title }
    var playable: Bool { game != nil }
    /// The title inside a sentence ("You won Archimedes' Bath!"): a title's own leading cry ("Eureka! ")
    /// would read as two sentences there.
    var inSentence: String { title.hasPrefix("Eureka! ") ? String(title.dropFirst(8)) : title }
    /// Won = the bronze laurel (reached `goal.won`) — what gilds a seal-ring segment.
    var won: Bool { game.map { LudusProgress.won($0.rawValue, goal: goal) } ?? false }
    var medal: Medal { game.map { LudusProgress.medal($0.rawValue, goal: goal) } ?? .none }
}

struct LudusWorld: Identifiable, Hashable {
    let name: String
    let subject: String
    let emoji: String
    let colorHex: UInt
    let games: [GameSpec]
    var id: String { name }
    var playableCount: Int { games.filter { $0.playable }.count }
}

private func how(_ pairs: (String, String)...) -> [HowTo] { pairs.map { HowTo(icon: $0.0, text: $0.1) } }

let ludusWorlds: [LudusWorld] = [
    LudusWorld(name: "Number Crunchers", subject: "Math", emoji: "🔢", colorHex: Lu.coral, games: [
        .init(title: "Ballista", mechanic: "aim", premise: "Aim the legion's ballista at the number on the long number line.", game: .ballista,
              icon: "🎯", howTo: how(("📣", "Hear the number"), ("👉", "Drag to aim along the line"), ("🏺", "Let go\u{00A0}— smash the pot!"))),
        .init(title: "Omnibus Driver", mechanic: "story-sum", premise: "Passengers hop on and off\u{00A0}— how many are riding?", game: .omnibus,
              icon: "🚌", howTo: how(("👀", "Watch who gets on and off"), ("🧠", "Keep the count, stop after stop"), ("👆", "Tap the answer"))),
        .init(title: "Times Table Ninja", mechanic: "slash", premise: "Slice the fruit from the right times table, dodge the bombs.", game: .timesTableNinja,
              icon: "🥷", howTo: how(("📣", "Hear which table to slice"), ("👉", "Swipe fruit from that table"), ("💣", "Never slice a bomb"))),
        .init(title: "Leo's Fountain", mechanic: "fill", premise: "Fill each jug to just the right level\u{00A0}— ½, ¾, 0.7, 40%.", game: .fountain,
              icon: "🦁", howTo: how(("🏺", "See how full it should be"), ("☝️", "Drag up to fill, down to tip out"), ("✅", "Tap SERVE when it's just right"))),
        .init(title: "Libra", mechanic: "balance", premise: "Do the same to both pans until the mystery sack stands alone\u{00A0}— then name its weight.", game: .libra,
              icon: "⚖️", howTo: how(("⚖️", "Keep the great scales level"), ("✋", "Drag the same off BOTH pans"), ("❓", "Get the sack alone\u{00A0}— what does it weigh?"))),
    ]),
    LudusWorld(name: "Globe Trotters", subject: "Geography", emoji: "🌍", colorHex: Lu.sky, games: [
        .init(title: "Pigeon Post", mechanic: "map-tap", premise: "Pippa the pigeon flies your letters anywhere on the real world map.", game: .pigeonPost,
              icon: "🕊️", howTo: how(("✉️", "Read where the letter goes"), ("👆", "Tap that place on the map"), ("🕊️", "Pippa flies it there!"))),
        .init(title: "Agrippa's Map", mechanic: "jigsaw", premise: "Finish Agrippa's great map\u{00A0}— fit each land in, then name them on a map with no holes.", game: .agrippaMap,
              icon: "🧩", howTo: how(("🧩", "Pick a piece from the tray"), ("👆", "Drag it to its place"), ("🏷️", "Later: no holes\u{00A0}— drop the names!"))),
        .init(title: "Pharos Beam", mechanic: "compass", premise: "Light the way for ships in the dark\u{00A0}— guide them past the rocks into Alexandria.", game: .pharosBeam,
              icon: "draw:pharos", howTo: how(("⛵️", "A ship calls from the dark"), ("👆", "Swing the beam onto it"), ("🧭", "Find N\u{00A0}— then read the bearing"))),
        .init(title: "The Escaped Menagerie", mechanic: "map-drop", premise: "The emperor's animals got out! Drop each one on the world map where it really lives.", game: .zooFerry,
              icon: "🦓", howTo: how(("🦘", "An animal escaped!"), ("👆", "Drag it onto the world map"), ("🗺️", "Drop it where it really lives"))),
        .init(title: "Flag Festival", mechanic: "pop", premise: "Pop the balloon with the flag the herald calls\u{00A0}— then names, continents and capitals.", game: .flagFrenzy,
              icon: "🎈", howTo: how(("🚩", "Look at the herald's flag"), ("🎈", "Pop the balloon with it"), ("🌍", "Later: names and capitals"))),
    ]),
    LudusWorld(name: "Word Wizards", subject: "Language Arts", emoji: "✏️", colorHex: Lu.mint, games: [
        .init(title: "Polyphemus Is Hungry", mechanic: "feed", premise: "Feed the Cyclops only foods that start with his sound.", game: .polyphemus,
              icon: "👁️", howTo: how(("👂", "Hear the sound he wants"), ("👆", "Tap a food to hear it\u{00A0}— tap again to feed"), ("🍌", "Or drag it to his mouth"))),
        .init(title: "Scriptorium", mechanic: "spell", premise: "Hear each sound of the word, then catch the letters that spell it.", game: .scrollCatcher,
              icon: "🪶", howTo: how(("👂", "Hear the word and its sounds"), ("👆", "Tap the tile that spells the sound"), ("✨", "Write the word\u{00A0}— gild the letter!"))),
        .init(title: "Minerva's Owl", mechanic: "aim", premise: "Aim the owl at the moth with the right kind of word.", game: .minervaOwl,
              icon: "🦉", howTo: how(("🏃", "Hear what to catch"), ("✋", "Pull the owl back, aim"), ("🦋", "Let go\u{00A0}— catch the word!"))),
        .init(title: "Rana's Editor", mechanic: "build", premise: "Rana the frog hops home on your sentence\u{00A0}— build it right: capitals, commas, the right word.", game: .wordBridge,
              icon: "🐸", howTo: how(("🖼️", "Look at the picture"), ("🪨", "Tap stones to build a right sentence"), ("✏️", "Later: fix Rana's mistakes!"))),
        .init(title: "Synonym Snake", mechanic: "snake", premise: "Eat the words that fit the sign\u{00A0}— leave the rest.", game: .synonymSnake,
              icon: "🐍", howTo: how(("👆", "Tap where to turn"), ("😋", "Tap Yum! or Leave it for each word"), ("🪜", "Later: mild to strong, in order"))),
    ]),
    LudusWorld(name: "Brain Benders", subject: "Logic & Puzzles", emoji: "🧩", colorHex: Lu.grape, games: [
        .init(title: "Leo's Clues", mechanic: "deduce", premise: "Leo the lion cub is hiding under a helmet\u{00A0}— read the clue tablets and work out which!", game: .whereLeo,
              icon: "🦁", howTo: how(("📜", "Read the clue tablets"), ("❌", "Tap a tablet to cross out the helmets Leo isn't under"), ("🦁", "Lift the helmet Leo must be under!"))),
        .init(title: "Mosaic Mender", mechanic: "pattern", premise: "Mus the mouse stole a tile from the Emperor's mosaic! Find the one that fits the pattern.", game: .mosaicMender,
              icon: "👑", howTo: how(("👑", "Look at the Emperor's pattern"), ("🧺", "Pick the tile that fits"), ("☝️", "Drag it up into the gap"))),
        .init(title: "Chariot Code", mechanic: "coding", premise: "Plan the chariot's route with arrows, then press GO\u{00A0}— crash, and you get one free fix.", game: .chariotCode,
              icon: "🏇", howTo: how(("⬆️", "Tap arrows to plan the route"), ("🍎", "Eat every apple"), ("🏁", "Press GO\u{00A0}— reach the flag!"))),
        .init(title: "Porta Custos", mechanic: "gatekeeper", premise: "Only gladiators who follow the rule may enter\u{00A0}— AND, OR, NOT, EITHER…OR, and secret rules.", game: .portaCustos,
              icon: "🛡️", howTo: how(("🛡️", "Look at the rule"), ("🚪", "OPEN if he fits it"), ("✋", "SHUT if he doesn't"))),
        .init(title: "Arena Seating", mechanic: "logic grid", premise: "Seat every fan\u{00A0}— no fan twice in a row or a column. Fill the arena!", game: .torches,
              icon: "🏟️", howTo: how(("👆", "Tap a seat, then a fan"), ("↔️", "No repeats in a row or column"), ("💡", "Stuck? The hint shows how"))),
    ]),
    LudusWorld(name: "Lab Rats", subject: "Science", emoji: "🔬", colorHex: Lu.tangerine, games: [
        .init(title: "Vulcan's Forge", mechanic: "heat & cool", premise: "Melt, boil and freeze things in the fire inside Vesuvius.", game: .forge,
              icon: "🔥", howTo: how(("🧊", "Look what to make"), ("🔥", "HOLD to heat it up"), ("❄️", "HOLD snow to cool it"))),
        .init(title: "Eureka! Archimedes' Bath", mechanic: "sink or float", premise: "Will it sink or float? Guess\u{00A0}— then drop it in Archimedes' bath and watch!", game: .dressMarcus,
              icon: "🛁", howTo: how(("🍎", "Look at the thing"), ("🤔", "Guess: sink or float?"), ("💦", "Drop it in and watch!"))),
        .init(title: "Archimedes' Seesaw", mechanic: "balance", premise: "Put the weight on the right peg to balance the beam.", game: .seesaw,
              icon: "⚖️", howTo: how(("🧱", "Drag the weight"), ("📍", "Drop it on a peg"), ("⚖️", "Make it balance!"))),
        .init(title: "Zookeeper's Breakfast", mechanic: "feed", premise: "Give every animal the food it really eats\u{00A0}— then follow the food chains and webs.", game: .zookeeper,
              icon: "🦁", howTo: how(("🐼", "An animal is hungry"), ("🎋", "Drag it the food it really eats"), ("➡️", "Follow the food-web arrows"))),
        .init(title: "Critter Sort", mechanic: "swipe", premise: "Fling each animal into its house\u{00A0}— mammal, bird, fish, insect and more.", game: .critterSort,
              icon: "🦎", howTo: how(("👀", "Look at the animal"), ("🪶", "Check the roof: fur, feathers, scales…"), ("👉", "Swipe it to its house"))),
    ]),
    LudusWorld(name: "Time Travelers", subject: "History", emoji: "🏛️", colorHex: Lu.gold, games: [
        .init(title: "Milestone Mason", mechanic: "carve", premise: "Carve Roman numerals on the milestones of the Via Appia.", game: .milestone,
              icon: "🪨", howTo: how(("✋", "V is a hand of five, X is ten"), ("🪨", "Tap stone letters to carve"), ("🔍", "Read stones, fix bad carvings!"))),
        .init(title: "The Dig", mechanic: "dig", premise: "Build the dig layer by layer\u{00A0}— older finds go deeper.", game: .dig,
              icon: "🏺", howTo: how(("🏺", "A new find comes up"), ("👇", "Drop it above or below the others"), ("🪨", "Deeper = older!"))),
        .init(title: "Time Guard", mechanic: "spot", premise: "Something in the old scene is from the wrong time. Zap it home!", game: .timeGuard,
              icon: "⏳", howTo: how(("👀", "Search the old scene"), ("📱", "Tap the wrong-time thing"), ("🌀", "Zap it home!"))),
        .init(title: "Circus Maximus", mechanic: "race", premise: "Race seven laps round the Circus\u{00A0}— Latin roots are your speed.", game: .chariot,
              icon: "🐎", howTo: how(("🎨", "Pick your team's color"), ("💧", "At each turn: which gate fits the Latin?"), ("🏆", "Right = overtake! Win the race"))),
        .init(title: "Caesar's Wheel", mechanic: "cipher", premise: "Turn Caesar's secret wheel to read the message.", game: .caesarWheel,
              icon: "🔐", howTo: how(("🔄", "Turn the wheel to the key"), ("🔤", "Watch the word appear"), ("👆", "Tap or spell what it says!"))),
    ]),
    LudusWorld(name: "The Market", subject: "Money & Life Skills", emoji: "🪙", colorHex: Lu.gold, games: [
        .init(title: "Porcus the Piggy Bank", mechanic: "drag coins", premise: "Feed Porcus real coins\u{00A0}— exactly the price of the prize.", game: .porcus,
              icon: "🐷", howTo: how(("🏷️", "Look at the price tag"), ("🪙", "Drag coins into Porcus"), ("🎉", "Exactly right? He buys it!"))),
        .init(title: "The Fig Stall", mechanic: "make change", premise: "Run the fruit stall\u{00A0}— count up and give the right change.", game: .figStall,
              icon: "🧺", howTo: how(("💵", "They pay you"), ("👆", "Tap coins from the till"), ("➡️", "Count up: small coins first"))),
        .init(title: "The Clock Tower", mechanic: "turn the hands", premise: "Read the town clock, and set it to the time people need.", game: .clockTower,
              icon: "🕰️", howTo: how(("👀", "Read the clock\u{00A0}— tap its time"), ("👆", "Or turn the hands to set it"), ("🔔", "Ring the bell!"))),
        .init(title: "Ursa's Measuring Cups", mechanic: "scoop", premise: "Scoop just the right amount with the baker bear's nested cups\u{00A0}— then bake!", game: .bakery,
              icon: "🥣", howTo: how(("📜", "Read the recipe"), ("🥄", "Tap a cup to scoop it in"), ("🥧", "Fill every step\u{00A0}— then bake!"))),
        .init(title: "Market Day", mechanic: "shop", premise: "Take Asellus the donkey to market\u{00A0}— pick the best stall, save up, and check your change.", game: .donkeyDeal,
              icon: "🛒", howTo: how(("📜", "Read the shopping list"), ("👆", "Tap the best stall at each stop"), ("👛", "Keep enough for the bread!"))),
    ]),
    LudusWorld(name: "The Theatre", subject: "Music", emoji: "🎵", colorHex: Lu.coral, games: [
        .init(title: "Echo's Cave", mechanic: "echo", premise: "Echo sings songs you know on her crystals\u{00A0}— play them back by ear.", game: .echoCave,
              icon: "💎", howTo: how(("👂", "Listen to Echo sing"), ("💎", "Big crystal LOW, small one HIGH"), ("🎶", "Tap her tune back\u{00A0}— name that song!"))),
        .init(title: "Galley Drum", mechanic: "rhythm", premise: "Drum the beat so the rowers keep time\u{00A0}— and race the rival galley to port.", game: .galleyDrum,
              icon: "🥁", howTo: how(("🔢", "The captain counts 1-2-3-4"), ("🥁", "Tap the drum on every beat"), ("⚓", "Drum his rhythms back\u{00A0}— beat the rival to port!"))),
        .init(title: "Maestro Mouse", mechanic: "conduct", premise: "Conduct the animal band live\u{00A0}— tap the speed, raise the baton for loud, follow the score.", game: .maestroMouse,
              icon: "🎼", howTo: how(("👆", "Tap the beat\u{00A0}— the band plays at your speed"), ("☝️", "Baton HIGH = loud 🦁, LOW = soft 🐭"), ("🎼", "Play what the score says: 🐢 🐇 🦁 🐭"))),
        .init(title: "Piano Mouse", mechanic: "keyboard", premise: "Find the key where the mouse hid her cheese\u{00A0}— by name, on the staff, or by ear.", game: .pianoMouse,
              icon: "🐭", howTo: how(("🎼", "Read the sheet\u{00A0}— or listen"), ("👆", "Tap the right key"), ("🧀", "Find the mouse's cheese!"))),
        .init(title: "Comedy & Tragedy", mechanic: "ear", premise: "Is the music happy or sad? Pick the mask that fits.", game: .comedyTragedy,
              icon: "🎭", howTo: how(("👂", "Listen to the music"), ("😀", "Happy one? Tap the smiling mask"), ("😢", "Sad one? Tap the crying mask"))),
    ]),
]
