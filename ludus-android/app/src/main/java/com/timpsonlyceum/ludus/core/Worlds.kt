package com.timpsonlyceum.ludus.core

// MARK: - Worlds catalog (Worlds.swift)
//
// The arcade is organised into subject "worlds" (one per landmark on the map), each holding a
// handful of games. A game with a non-null `game` is playable; null = not built yet (the landing
// page hides it). Each entry carries what the landing page and intro card show: an emblem, a
// one-line premise, 2–3 picture-led "how to play" lines and the laurel goals (GameKit).
//
// Routing (Swift `ludusGame(_:onClose:)`) lives in games/GameRegistry.kt: one map per world file.

enum class GameID(val rawValue: String) {
    // Temple · Math
    ballista("ballista"), omnibus("omnibus"), timesTableNinja("timesTableNinja"), fountain("fountain"), libra("libra"),
    // Lighthouse · Geography
    flagFrenzy("flagFrenzy"), pharosBeam("pharosBeam"), zooFerry("zooFerry"), pigeonPost("pigeonPost"), agrippaMap("agrippaMap"),
    // Library · Language Arts
    polyphemus("polyphemus"), scrollCatcher("scrollCatcher"), minervaOwl("minervaOwl"), wordBridge("wordBridge"), synonymSnake("synonymSnake"),
    // Colosseum · Logic
    portaCustos("portaCustos"), torches("torches"), chariotCode("chariotCode"), whereLeo("whereLeo"), mosaicMender("mosaicMender"),
    // Vesuvius · Science
    critterSort("critterSort"), dressMarcus("dressMarcus"), zookeeper("zookeeper"), seesaw("seesaw"), forge("forge"),
    // Forum · History
    timeGuard("timeGuard"), caesarWheel("caesarWheel"), milestone("milestone"), dig("dig"), chariot("chariot"),
    // Market · Money
    figStall("figStall"), porcus("porcus"), clockTower("clockTower"), bakery("bakery"), donkeyDeal("donkeyDeal"),
    // Theatre · Music
    pianoMouse("pianoMouse"), maestroMouse("maestroMouse"), comedyTragedy("comedyTragedy"), galleyDrum("galleyDrum"), echoCave("echoCave");

    val id: String get() = rawValue

    /** The catalog entry for this game (title, goal, how-to). */
    val spec: GameSpec?
        get() {
            for (w in ludusWorlds) w.games.firstOrNull { it.game == this }?.let { return it }
            return null
        }

    /** The world this game belongs to. */
    val world: LudusWorld? get() = ludusWorlds.firstOrNull { w -> w.games.any { it.game == this } }

    companion object {
        /** `GameID(rawValue:)` */
        fun of(raw: String?): GameID? = entries.firstOrNull { it.rawValue == raw }
    }
}

data class GameSpec(
    val title: String,
    val mechanic: String,
    val premise: String,
    val game: GameID?,                       // null = not built yet
    val icon: String = "🎲",                 // the game's emblem (landing page, intro card)
    val howTo: List<HowTo> = emptyList(),    // 2–3 short lines for the intro card
    val goal: GameGoal = GameGoal.standard,  // laurel levels (GameKit)
) {
    val id: String get() = title
    val playable: Boolean get() = game != null
    /** The title inside a sentence ("You won Archimedes' Bath!"): a title's own leading cry ("Eureka! ")
     *  would read as two sentences there. */
    val inSentence: String get() = if (title.startsWith("Eureka! ")) title.removePrefix("Eureka! ") else title
    /** Won = the bronze laurel (reached `goal.won`) — what gilds a seal-ring segment. */
    val won: Boolean get() = game?.let { LudusProgress.won(it.rawValue, goal) } ?: false
    val medal: Medal get() = game?.let { LudusProgress.medal(it.rawValue, goal) } ?: Medal.none
}

data class LudusWorld(
    val name: String,
    val subject: String,
    val emoji: String,
    val colorHex: Int,
    val games: List<GameSpec>,
) {
    val id: String get() = name
    val playableCount: Int get() = games.count { it.playable }
    /** Where the world lives on the map (WorldView `worldPlaces`). */
    val place: WorldPlace get() = worldPlaces[subject] ?: WorldPlace(name, "Temple", 0x8a5a34)
}

/** Where each world lives on the map (WorldView.swift `worldPlaces`, mirrors HomeView `landmarks`):
 *  the place's name, its chrome key (Seal<key>, Vista<key>) and its wax colour. */
data class WorldPlace(val name: String, val key: String, val wax: Int)

val worldPlaces: Map<String, WorldPlace> = mapOf(
    "Language Arts" to WorldPlace("The Library", "Library", 0x3f8a4a),
    "History" to WorldPlace("The Forum", "Forum", 0x8a5a34),
    "Science" to WorldPlace("Mount Vesuvius", "Vesuvius", 0xc8642a),
    "Logic & Puzzles" to WorldPlace("The Colosseum", "Colosseum", 0x7a4aa8),
    "Math" to WorldPlace("The Temple", "Temple", 0xb8402e),
    "Money & Life Skills" to WorldPlace("The Market", "Market", 0x1f7a6a),
    "Geography" to WorldPlace("The Lighthouse", "Lighthouse", 0x2f7fae),
    "Music" to WorldPlace("The Theatre", "Theatre", 0xa63a6a),
)

private fun how(vararg pairs: Pair<String, String>): List<HowTo> = pairs.map { HowTo(it.first, it.second) }

val ludusWorlds: List<LudusWorld> = listOf(
    LudusWorld("Number Crunchers", "Math", "🔢", Lu.coral, listOf(
        GameSpec("Ballista", "aim", "Aim the legion's ballista at the number on the long number line.", GameID.ballista,
            icon = "🎯", howTo = how("📣" to "Hear the number", "👉" to "Drag to aim along the line", "🏺" to "Let go\u00A0— smash the pot!")),
        GameSpec("Omnibus Driver", "story-sum", "Passengers hop on and off\u00A0— how many are riding?", GameID.omnibus,
            icon = "🚌", howTo = how("👀" to "Watch who gets on and off", "🧠" to "Keep the count, stop after stop", "👆" to "Tap the answer")),
        GameSpec("Times Table Ninja", "slash", "Slice the fruit from the right times table, dodge the bombs.", GameID.timesTableNinja,
            icon = "🥷", howTo = how("📣" to "Hear which table to slice", "👉" to "Swipe fruit from that table", "💣" to "Never slice a bomb")),
        GameSpec("Leo's Fountain", "fill", "Fill each jug to just the right level\u00A0— ½, ¾, 0.7, 40%.", GameID.fountain,
            icon = "🦁", howTo = how("🏺" to "See how full it should be", "☝️" to "Drag up to fill, down to tip out", "✅" to "Tap SERVE when it's just right")),
        GameSpec("Libra", "balance", "Do the same to both pans until the mystery sack stands alone\u00A0— then name its weight.", GameID.libra,
            icon = "⚖️", howTo = how("⚖️" to "Keep the great scales level", "✋" to "Drag the same off BOTH pans", "❓" to "Get the sack alone\u00A0— what does it weigh?")),
    )),
    LudusWorld("Globe Trotters", "Geography", "🌍", Lu.sky, listOf(
        GameSpec("Pigeon Post", "map-tap", "Pippa the pigeon flies your letters anywhere on the real world map.", GameID.pigeonPost,
            icon = "🕊️", howTo = how("✉️" to "Read where the letter goes", "👆" to "Tap that place on the map", "🕊️" to "Pippa flies it there!")),
        GameSpec("Agrippa's Map", "jigsaw", "Finish Agrippa's great map\u00A0— fit each land in, then name them on a map with no holes.", GameID.agrippaMap,
            icon = "🧩", howTo = how("🧩" to "Pick a piece from the tray", "👆" to "Drag it to its place", "🏷️" to "Later: no holes\u00A0— drop the names!")),
        GameSpec("Pharos Beam", "compass", "Light the way for ships in the dark\u00A0— guide them past the rocks into Alexandria.", GameID.pharosBeam,
            icon = "draw:pharos", howTo = how("⛵️" to "A ship calls from the dark", "👆" to "Swing the beam onto it", "🧭" to "Find N\u00A0— then read the bearing")),
        GameSpec("The Escaped Menagerie", "map-drop", "The emperor's animals got out! Drop each one on the world map where it really lives.", GameID.zooFerry,
            icon = "🦓", howTo = how("🦘" to "An animal escaped!", "👆" to "Drag it onto the world map", "🗺️" to "Drop it where it really lives")),
        GameSpec("Flag Festival", "pop", "Pop the balloon with the flag the herald calls\u00A0— then names, continents and capitals.", GameID.flagFrenzy,
            icon = "🎈", howTo = how("🚩" to "Look at the herald's flag", "🎈" to "Pop the balloon with it", "🌍" to "Later: names and capitals")),
    )),
    LudusWorld("Word Wizards", "Language Arts", "✏️", Lu.mint, listOf(
        GameSpec("Polyphemus Is Hungry", "feed", "Feed the Cyclops only foods that start with his sound.", GameID.polyphemus,
            icon = "👁️", howTo = how("👂" to "Hear the sound he wants", "👆" to "Tap a food to hear it\u00A0— tap again to feed", "🍌" to "Or drag it to his mouth")),
        GameSpec("Scriptorium", "spell", "Hear each sound of the word, then catch the letters that spell it.", GameID.scrollCatcher,
            icon = "🪶", howTo = how("👂" to "Hear the word and its sounds", "👆" to "Tap the tile that spells the sound", "✨" to "Write the word\u00A0— gild the letter!")),
        GameSpec("Minerva's Owl", "aim", "Aim the owl at the moth with the right kind of word.", GameID.minervaOwl,
            icon = "🦉", howTo = how("🏃" to "Hear what to catch", "✋" to "Pull the owl back, aim", "🦋" to "Let go\u00A0— catch the word!")),
        GameSpec("Rana's Editor", "build", "Rana the frog hops home on your sentence\u00A0— build it right: capitals, commas, the right word.", GameID.wordBridge,
            icon = "🐸", howTo = how("🖼️" to "Look at the picture", "🪨" to "Tap stones to build a right sentence", "✏️" to "Later: fix Rana's mistakes!")),
        GameSpec("Synonym Snake", "snake", "Eat the words that fit the sign\u00A0— leave the rest.", GameID.synonymSnake,
            icon = "🐍", howTo = how("👆" to "Tap where to turn", "😋" to "Tap Yum! or Leave it for each word", "🪜" to "Later: mild to strong, in order")),
    )),
    LudusWorld("Brain Benders", "Logic & Puzzles", "🧩", Lu.grape, listOf(
        GameSpec("Leo's Clues", "deduce", "Leo the lion cub is hiding under a helmet\u00A0— read the clue tablets and work out which!", GameID.whereLeo,
            icon = "🦁", howTo = how("📜" to "Read the clue tablets", "❌" to "Tap a tablet to cross out the helmets Leo isn't under", "🦁" to "Lift the helmet Leo must be under!")),
        GameSpec("Mosaic Mender", "pattern", "Mus the mouse stole a tile from the Emperor's mosaic! Find the one that fits the pattern.", GameID.mosaicMender,
            icon = "👑", howTo = how("👑" to "Look at the Emperor's pattern", "🧺" to "Pick the tile that fits", "☝️" to "Drag it up into the gap")),
        GameSpec("Chariot Code", "coding", "Plan the chariot's route with arrows, then press GO\u00A0— crash, and you get one free fix.", GameID.chariotCode,
            icon = "🏇", howTo = how("⬆️" to "Tap arrows to plan the route", "🍎" to "Eat every apple", "🏁" to "Press GO\u00A0— reach the flag!")),
        GameSpec("Porta Custos", "gatekeeper", "Only gladiators who follow the rule may enter\u00A0— AND, OR, NOT, EITHER…OR, and secret rules.", GameID.portaCustos,
            icon = "🛡️", howTo = how("🛡️" to "Look at the rule", "🚪" to "OPEN if he fits it", "✋" to "SHUT if he doesn't")),
        GameSpec("Arena Seating", "logic grid", "Seat every fan\u00A0— no fan twice in a row or a column. Fill the arena!", GameID.torches,
            icon = "🏟️", howTo = how("👆" to "Tap a seat, then a fan", "↔️" to "No repeats in a row or column", "💡" to "Stuck? The hint shows how")),
    )),
    LudusWorld("Lab Rats", "Science", "🔬", Lu.tangerine, listOf(
        GameSpec("Vulcan's Forge", "heat & cool", "Melt, boil and freeze things in the fire inside Vesuvius.", GameID.forge,
            icon = "🔥", howTo = how("🧊" to "Look what to make", "🔥" to "HOLD to heat it up", "❄️" to "HOLD snow to cool it")),
        GameSpec("Eureka! Archimedes' Bath", "sink or float", "Will it sink or float? Guess\u00A0— then drop it in Archimedes' bath and watch!", GameID.dressMarcus,
            icon = "🛁", howTo = how("🍎" to "Look at the thing", "🤔" to "Guess: sink or float?", "💦" to "Drop it in and watch!")),
        GameSpec("Archimedes' Seesaw", "balance", "Put the weight on the right peg to balance the beam.", GameID.seesaw,
            icon = "⚖️", howTo = how("🧱" to "Drag the weight", "📍" to "Drop it on a peg", "⚖️" to "Make it balance!")),
        GameSpec("Zookeeper's Breakfast", "feed", "Give every animal the food it really eats\u00A0— then follow the food chains and webs.", GameID.zookeeper,
            icon = "🦁", howTo = how("🐼" to "An animal is hungry", "🎋" to "Drag it the food it really eats", "➡️" to "Follow the food-web arrows")),
        GameSpec("Critter Sort", "swipe", "Fling each animal into its house\u00A0— mammal, bird, fish, insect and more.", GameID.critterSort,
            icon = "🦎", howTo = how("👀" to "Look at the animal", "🪶" to "Check the roof: fur, feathers, scales…", "👉" to "Swipe it to its house")),
    )),
    LudusWorld("Time Travelers", "History", "🏛️", Lu.gold, listOf(
        GameSpec("Milestone Mason", "carve", "Carve Roman numerals on the milestones of the Via Appia.", GameID.milestone,
            icon = "🪨", howTo = how("✋" to "V is a hand of five, X is ten", "🪨" to "Tap stone letters to carve", "🔍" to "Read stones, fix bad carvings!")),
        GameSpec("The Dig", "dig", "Build the dig layer by layer\u00A0— older finds go deeper.", GameID.dig,
            icon = "🏺", howTo = how("🏺" to "A new find comes up", "👇" to "Drop it above or below the others", "🪨" to "Deeper = older!")),
        GameSpec("Time Guard", "spot", "Something in the old scene is from the wrong time. Zap it home!", GameID.timeGuard,
            icon = "⏳", howTo = how("👀" to "Search the old scene", "📱" to "Tap the wrong-time thing", "🌀" to "Zap it home!")),
        GameSpec("Circus Maximus", "race", "Race seven laps round the Circus\u00A0— Latin roots are your speed.", GameID.chariot,
            icon = "🐎", howTo = how("🎨" to "Pick your team's color", "💧" to "At each turn: which gate fits the Latin?", "🏆" to "Right = overtake! Win the race")),
        GameSpec("Caesar's Wheel", "cipher", "Turn Caesar's secret wheel to read the message.", GameID.caesarWheel,
            icon = "🔐", howTo = how("🔄" to "Turn the wheel to the key", "🔤" to "Watch the word appear", "👆" to "Tap or spell what it says!")),
    )),
    LudusWorld("The Market", "Money & Life Skills", "🪙", Lu.gold, listOf(
        GameSpec("Porcus the Piggy Bank", "drag coins", "Feed Porcus real coins\u00A0— exactly the price of the prize.", GameID.porcus,
            icon = "🐷", howTo = how("🏷️" to "Look at the price tag", "🪙" to "Drag coins into Porcus", "🎉" to "Exactly right? He buys it!")),
        GameSpec("The Fig Stall", "make change", "Run the fruit stall\u00A0— count up and give the right change.", GameID.figStall,
            icon = "🧺", howTo = how("💵" to "They pay you", "👆" to "Tap coins from the till", "➡️" to "Count up: small coins first")),
        GameSpec("The Clock Tower", "turn the hands", "Read the town clock, and set it to the time people need.", GameID.clockTower,
            icon = "🕰️", howTo = how("👀" to "Read the clock\u00A0— tap its time", "👆" to "Or turn the hands to set it", "🔔" to "Ring the bell!")),
        GameSpec("Ursa's Measuring Cups", "scoop", "Scoop just the right amount with the baker bear's nested cups\u00A0— then bake!", GameID.bakery,
            icon = "🥣", howTo = how("📜" to "Read the recipe", "🥄" to "Tap a cup to scoop it in", "🥧" to "Fill every step\u00A0— then bake!")),
        GameSpec("Market Day", "shop", "Take Asellus the donkey to market\u00A0— pick the best stall, save up, and check your change.", GameID.donkeyDeal,
            icon = "🛒", howTo = how("📜" to "Read the shopping list", "👆" to "Tap the best stall at each stop", "👛" to "Keep enough for the bread!")),
    )),
    LudusWorld("The Theatre", "Music", "🎵", Lu.coral, listOf(
        GameSpec("Echo's Cave", "echo", "Echo sings songs you know on her crystals\u00A0— play them back by ear.", GameID.echoCave,
            icon = "💎", howTo = how("👂" to "Listen to Echo sing", "💎" to "Big crystal LOW, small one HIGH", "🎶" to "Tap her tune back\u00A0— name that song!")),
        GameSpec("Galley Drum", "rhythm", "Drum the beat so the rowers keep time\u00A0— and race the rival galley to port.", GameID.galleyDrum,
            icon = "🥁", howTo = how("🔢" to "The captain counts 1-2-3-4", "🥁" to "Tap the drum on every beat", "⚓" to "Drum his rhythms back\u00A0— beat the rival to port!")),
        GameSpec("Maestro Mouse", "conduct", "Conduct the animal band live\u00A0— tap the speed, raise the baton for loud, follow the score.", GameID.maestroMouse,
            icon = "🎼", howTo = how("👆" to "Tap the beat\u00A0— the band plays at your speed", "☝️" to "Baton HIGH = loud 🦁, LOW = soft 🐭", "🎼" to "Play what the score says: 🐢 🐇 🦁 🐭")),
        GameSpec("Piano Mouse", "keyboard", "Find the key where the mouse hid her cheese\u00A0— by name, on the staff, or by ear.", GameID.pianoMouse,
            icon = "🐭", howTo = how("🎼" to "Read the sheet\u00A0— or listen", "👆" to "Tap the right key", "🧀" to "Find the mouse's cheese!")),
        GameSpec("Comedy & Tragedy", "ear", "Is the music happy or sad? Pick the mask that fits.", GameID.comedyTragedy,
            icon = "🎭", howTo = how("👂" to "Listen to the music", "😀" to "Happy one? Tap the smiling mask", "😢" to "Sad one? Tap the crying mask")),
    )),
)
