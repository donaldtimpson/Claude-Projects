import SwiftUI

// MARK: - Polyphemus Is Hungry  (Word Wizards · feed)
//
// A big, dim, lovable Cyclops only eats foods that have the sound on his bib (every pictured plate
// is a food). Drag a plate into his mouth — or tap it to HEAR it (free: the plate lifts) and tap it
// again to feed it. The right one he chomps; a wrong one turns him green — "BLEH!" — he spits it
// across the room, then the right plate glows and he gulps it, so every miss shows the answer
// (a rhyme miss highlights the shared ending: k*ite* / n*ight*). A 🔊 button (and once per round,
// automatically) says the cue. He sits in his cave on the Sicilian shore; clay plates, wooden table.
//
// Difficulty is continuous (GameKit `d`) — see `PPlan` below: first sounds with pictures → named
// foods → blends & digraphs → ending sounds & long vowels → rhymes → prefixes & suffixes by
// meaning → beats & stress (d 8) → silent letters & homographs (d 8.8), each fading in while the
// older kinds stay as review; plates 2 → 4; pictures fade out of
// the sound rounds; a patience bar from d 5 (18 s → 8 s), started only after he has asked.
// He asks for the SOUND ("What starts with /k/?"), spoken as the bare sound, not a word that has it.

// MARK: Word data

private struct PFood: Hashable {
    let word: String
    let emoji: String
}
private func f(_ w: String, _ e: String) -> PFood { PFood(word: w, emoji: e) }

/// A first-sound group (levels I–II). `sound` joins letters that start the same way (c / k).
/// `easy` foods are the ones a 7-year-old names on sight (level I is pictures only).
private struct PLetter {
    let letter: String, sound: String
    let cue: PFood
    let easy: [PFood], more: [PFood]
    var all: [PFood] { easy + more }
}

private let pLetters: [PLetter] = [
    PLetter(letter: "b", sound: "b", cue: f("bear", "🐻"),
            easy: [f("banana", "🍌"), f("bread", "🍞")],
            more: [f("burger", "🍔"), f("broccoli", "🥦"), f("bagel", "🥯")]),
    PLetter(letter: "c", sound: "k", cue: f("cat", "🐱"),
            easy: [f("carrot", "🥕"), f("cake", "🍰"), f("cookie", "🍪"), f("corn", "🌽"), f("cupcake", "🧁")],
            more: [f("coconut", "🥥")]),
    PLetter(letter: "p", sound: "p", cue: f("pig", "🐷"),
            easy: [f("pizza", "🍕"), f("pear", "🍐"), f("pie", "🥧"), f("popcorn", "🍿")],
            more: [f("peach", "🍑"), f("potato", "🥔"), f("pineapple", "🍍"), f("pancakes", "🥞")]),
    PLetter(letter: "m", sound: "m", cue: f("monkey", "🐵"),
            easy: [f("milk", "🥛"), f("mushroom", "🍄")],
            more: [f("mango", "🥭"), f("melon", "🍈")]),
    PLetter(letter: "t", sound: "t", cue: f("tiger", "🐯"),
            easy: [f("tomato", "🍅"), f("taco", "🌮")], more: []),
    PLetter(letter: "h", sound: "h", cue: f("horse", "🐴"),
            easy: [f("hot dog", "🌭")], more: [f("honey", "🍯")]),
    PLetter(letter: "l", sound: "l", cue: f("lion", "🦁"),
            easy: [f("lemon", "🍋")], more: [f("lollipop", "🍭")]),
    PLetter(letter: "w", sound: "w", cue: f("wolf", "🐺"),
            easy: [f("watermelon", "🍉"), f("waffle", "🧇")], more: []),
    PLetter(letter: "s", sound: "s", cue: f("sun", "☀️"),
            easy: [f("sandwich", "🥪"), f("salad", "🥗")], more: [f("sushi", "🍣")]),
    PLetter(letter: "d", sound: "d", cue: f("dog", "🐶"),
            easy: [], more: [f("donut", "🍩"), f("dumpling", "🥟")]),
    PLetter(letter: "f", sound: "f", cue: f("fox", "🦊"),
            easy: [], more: [f("fries", "🍟"), f("fish", "🐟")]),
    PLetter(letter: "g", sound: "g", cue: f("goat", "🐐"),
            easy: [], more: [f("grapes", "🍇"), f("garlic", "🧄")]),
    PLetter(letter: "n", sound: "n", cue: f("nose", "👃"),
            easy: [], more: [f("noodles", "🍜")]),
    PLetter(letter: "r", sound: "r", cue: f("rabbit", "🐰"),
            easy: [], more: [f("rice", "🍚")]),
    PLetter(letter: "k", sound: "k", cue: f("key", "🔑"),
            easy: [], more: [f("kiwi", "🥝")]),
    PLetter(letter: "a", sound: "a", cue: f("ant", "🐜"),
            easy: [], more: [f("apple", "🍎"), f("avocado", "🥑")]),
    PLetter(letter: "e", sound: "e", cue: f("elephant", "🐘"),
            easy: [], more: [f("egg", "🥚")]),
    PLetter(letter: "o", sound: "o", cue: f("octopus", "🐙"),
            easy: [], more: [f("olive", "🫒")]),
]

/// Sounds too alike to pit against each other at level I.
private let pAlike: [Set<String>] = [["b", "p", "d"], ["m", "n"], ["k", "g"], ["t", "d"], ["f", "v"], ["a", "e", "o"]]
private func pConfusable(_ a: String, _ b: String) -> Bool { pAlike.contains { $0.contains(a) && $0.contains(b) } }

private enum PKind { case letter, start, end, vowel, rhyme, affix, syllables, stress, silent, homograph }

/// A level III+ deck: what he wants (`bib`), an example (`cue`), right answers (`yes`) and
/// look-alike wrong ones (`no`). The two lists never overlap, so each round has one right plate.
private struct PSet {
    let kind: PKind
    let bib: String
    let cue: PFood            // for an affix: word = the meaning ("NOT"), emoji = ""
    let yes: [PFood], no: [PFood]
}

private func w(_ list: String) -> [PFood] { list.split(separator: ",").map { f($0.trimmingCharacters(in: .whitespaces), "") } }

// III — the start of the word. Every plate is a FOOD (he's a hungry Cyclops, not a goat).
private let pStarts: [PSet] = [
    PSet(kind: .start, bib: "ch", cue: f("chair", "🪑"),
         yes: [f("cheese", "🧀"), f("cherries", "🍒"), f("chocolate", "🍫"), f("chicken", "🍗"), f("chestnut", "🌰")],
         no: [f("carrot", "🥕"), f("cake", "🍰"), f("cookie", "🍪"), f("corn", "🌽"), f("cupcake", "🧁"), f("honey", "🍯")]),
    PSet(kind: .start, bib: "sh", cue: f("shark", "🦈"),
         yes: [f("shrimp", "🍤"), f("shaved ice", "🍧"), f("shake", "🥤")],
         no: [f("sandwich", "🥪"), f("salad", "🥗"), f("sushi", "🍣"), f("hot dog", "🌭")]),
    PSet(kind: .start, bib: "br", cue: f("brick", "🧱"),
         yes: [f("bread", "🍞"), f("broccoli", "🥦")],
         no: [f("banana", "🍌"), f("burger", "🍔"), f("bagel", "🥯"), f("bacon", "🥓"), f("rice", "🍚")]),
    PSet(kind: .start, bib: "cr", cue: f("crown", "👑"),
         yes: [f("croissant", "🥐"), f("crab", "🦀"), f("cracker", "🍘")],
         no: [f("carrot", "🥕"), f("cake", "🍰"), f("cookie", "🍪"), f("corn", "🌽"), f("cupcake", "🧁"), f("rice", "🍚")]),
    PSet(kind: .start, bib: "sp", cue: f("spider", "🕷️"),
         yes: [f("spaghetti", "🍝"), f("spinach", "🥬")],
         no: [f("sandwich", "🥪"), f("salad", "🥗"), f("sushi", "🍣"), f("pizza", "🍕"), f("pie", "🥧")]),
    PSet(kind: .start, bib: "st", cue: f("star", "⭐"),
         yes: [f("strawberry", "🍓"), f("steak", "🥩"), f("stew", "🍲")],
         no: [f("sandwich", "🥪"), f("salad", "🥗"), f("sushi", "🍣"), f("taco", "🌮"), f("tomato", "🍅")]),
    PSet(kind: .start, bib: "fl", cue: f("flower", "🌸"),
         yes: [f("flatbread", "🫓"), f("flan", "🍮")],
         no: [f("fries", "🍟"), f("fish", "🐟"), f("lemon", "🍋"), f("lollipop", "🍭")]),
    PSet(kind: .start, bib: "fr", cue: f("frog", "🐸"),
         yes: [f("fries", "🍟"), f("fried egg", "🍳")],
         no: [f("fish", "🐟"), f("flatbread", "🫓"), f("flan", "🍮"), f("rice", "🍚")]),
    PSet(kind: .start, bib: "sw", cue: f("swan", "🦢"),
         yes: [f("sweet potato", "🍠"), f("sweets", "🍬")],
         no: [f("sushi", "🍣"), f("salad", "🥗"), f("sandwich", "🥪"), f("waffle", "🧇"), f("watermelon", "🍉")]),
    PSet(kind: .start, bib: "pr", cue: f("prince", "🤴"),
         yes: [f("pretzel", "🥨"), f("prawn", "🦐")],
         no: [f("pizza", "🍕"), f("pear", "🍐"), f("pie", "🥧"), f("popcorn", "🍿"), f("rice", "🍚")]),
]

// IV — the end of the word, and long vowels (foods only). No "no" word ends in (or has) the sound.
private let pEnds: [PSet] = [
    PSet(kind: .end, bib: "-ch", cue: f("beach", "🏖️"),
         yes: [f("peach", "🍑"), f("spinach", "🥬")],     // (sandwich: often said with a soft -ch, so not here)
         no: [f("pear", "🍐"), f("salad", "🥗"), f("bread", "🍞"), f("corn", "🌽"), f("rice", "🍚"), f("milk", "🥛")]),
    PSet(kind: .end, bib: "-n", cue: f("sun", "☀️"),
         yes: [f("corn", "🌽"), f("popcorn", "🍿"), f("melon", "🍈"), f("lemon", "🍋"), f("onion", "🧅"), f("bacon", "🥓")],
         no: [f("pear", "🍐"), f("rice", "🍚"), f("egg", "🥚"), f("cake", "🍰"), f("peach", "🍑"), f("milk", "🥛"), f("steak", "🥩")]),
    PSet(kind: .end, bib: "-t", cue: f("hat", "🎩"),
         yes: [f("carrot", "🥕"), f("coconut", "🥥"), f("peanut", "🥜")],
         no: [f("pear", "🍐"), f("rice", "🍚"), f("corn", "🌽"), f("egg", "🥚"), f("cake", "🍰"), f("peach", "🍑"), f("milk", "🥛")]),
    PSet(kind: .end, bib: "-k", cue: f("duck", "🦆"),
         yes: [f("milk", "🥛"), f("steak", "🥩")],
         no: [f("pear", "🍐"), f("rice", "🍚"), f("corn", "🌽"), f("egg", "🥚"), f("peach", "🍑"), f("bread", "🍞")]),
    PSet(kind: .end, bib: "-g", cue: f("pig", "🐷"),
         yes: [f("egg", "🥚"), f("hot dog", "🌭")],
         no: [f("pear", "🍐"), f("rice", "🍚"), f("corn", "🌽"), f("peach", "🍑"), f("milk", "🥛"), f("cake", "🍰")]),
    PSet(kind: .vowel, bib: "long a", cue: f("cake", "🍰"),
         yes: [f("grapes", "🍇"), f("steak", "🥩"), f("bagel", "🥯")],
         no: [f("apple", "🍎"), f("salad", "🥗"), f("banana", "🍌"), f("avocado", "🥑")]),
    PSet(kind: .vowel, bib: "long i", cue: f("kite", "🪁"),
         yes: [f("pie", "🥧"), f("rice", "🍚"), f("fries", "🍟"), f("pineapple", "🍍"), f("ice cream", "🍨")],
         no: [f("fish", "🐟"), f("milk", "🥛"), f("chicken", "🍗"), f("shrimp", "🍤"), f("spinach", "🥬")]),
    PSet(kind: .vowel, bib: "long o", cue: f("goat", "🐐"),
         yes: [f("coconut", "🥥"), f("donut", "🍩"), f("taco", "🌮"), f("mango", "🥭")],
         no: [f("olive", "🫒"), f("popcorn", "🍿"), f("hot dog", "🌭"), f("lollipop", "🍭"), f("broccoli", "🥦")]),
    PSet(kind: .vowel, bib: "long e", cue: f("bee", "🐝"),
         yes: [f("cheese", "🧀"), f("peach", "🍑"), f("beans", "🫘"), f("meat", "🍖")],
         no: [f("egg", "🥚"), f("bread", "🍞"), f("lemon", "🍋"), f("melon", "🍈"), f("pepper", "🫑")]),
]

// V — rhymes (words only). Spelling traps on both sides: "height" rhymes with night, "eight" doesn't.
// The bib shows the word itself, never a spelling pattern (kite rhymes with night but isn't -ight).
private let pRhymes: [PSet] = [
    PSet(kind: .rhyme, bib: "night", cue: f("night", "🌙"),
         yes: w("kite, light, white, bright, bite, height, fight"), no: w("eight, weight, net, knit, nut, nice, nine, neat")),
    PSet(kind: .rhyme, bib: "cat", cue: f("cat", "🐱"),
         yes: w("hat, bat, mat, flat, that, rat"), no: w("cut, kit, cap, cot, can, coat")),
    PSet(kind: .rhyme, bib: "cake", cue: f("cake", "🍰"),
         yes: w("lake, snake, make, bake, break, steak"), no: w("cook, back, kick, cape, cane, cap")),
    PSet(kind: .rhyme, bib: "bee", cue: f("bee", "🐝"),
         yes: w("tree, three, key, sea, me, ski"), no: w("bye, bay, bow, bed, buy, boy")),
    PSet(kind: .rhyme, bib: "sock", cue: f("sock", "🧦"),
         yes: w("clock, rock, knock, block, lock"), no: w("sack, sick, stuck, soak, sing")),
    PSet(kind: .rhyme, bib: "ring", cue: f("ring", "💍"),
         yes: w("king, sing, swing, wing, thing, spring"), no: w("rang, rung, ran, rain, rug")),
    PSet(kind: .rhyme, bib: "boat", cue: f("boat", "⛵"),
         yes: w("goat, coat, note, wrote, float, throat"), no: w("boot, bat, but, bought, bone")),
    PSet(kind: .rhyme, bib: "blue", cue: f("blue", "🔵"),
         yes: w("shoe, two, glue, flew, zoo, you, through"), no: w("blow, low, toe, bee, bell")),
    PSet(kind: .rhyme, bib: "sun", cue: f("sun", "☀️"),
         yes: w("fun, run, bun, one, done, won, ton"), no: w("sin, fan, soon, gone, on, seen")),
    PSet(kind: .rhyme, bib: "bear", cue: f("bear", "🐻"),
         yes: w("chair, hair, pear, square, where, there, air"), no: w("deer, bar, here, ear, fear")),
    PSet(kind: .rhyme, bib: "door", cue: f("door", "🚪"),
         yes: w("four, more, floor, store, roar, snore"), no: w("deer, dare, hour, star, dog")),
]

// VI — word parts by meaning. The "no" words merely LOOK like they have the part (uncle, ready).
private let pAffixes: [PSet] = [
    PSet(kind: .affix, bib: "un- im- in- dis-", cue: f("NOT", ""),
         yes: w("unhappy, unkind, unsafe, unfair, untrue, impossible, impolite, incorrect, dislike"),
         no: w("uncle, under, unicorn, insect, invite, inside, important, island, dish")),
    PSet(kind: .affix, bib: "re-", cue: f("AGAIN", ""),
         yes: w("redo, rewrite, refill, replay, reread, retell, rebuild"), no: w("ready, real, reach, red, river, rest")),
    PSet(kind: .affix, bib: "pre-", cue: f("BEFORE", ""),
         yes: w("preview, preheat, pretest, preschool"), no: w("pretty, press, prize, pray, prince")),
    PSet(kind: .affix, bib: "-ful", cue: f("FULL OF", ""),
         yes: w("joyful, helpful, careful, hopeful, playful, colorful, thankful"), no: w("bully, pull, fuel, follow, flute")),
    PSet(kind: .affix, bib: "-less", cue: f("WITHOUT", ""),
         yes: w("fearless, helpless, careless, sleepless, endless, toothless"), no: w("bless, unless, lesson, dress, chess")),
    PSet(kind: .affix, bib: "-er", cue: f("A PERSON WHO", ""),
         yes: w("teacher, baker, painter, farmer, singer, swimmer, writer"), no: w("water, river, under, never, paper, after, corner")),
    PSet(kind: .affix, bib: "-able", cue: f("CAN BE", ""),
         yes: w("washable, readable, breakable, bendable, fixable, drinkable"), no: w("table, cable, stable, fable, vegetable")),
    PSet(kind: .affix, bib: "mis-", cue: f("WRONGLY", ""),
         yes: w("misspell, misread, misplace, misbehave, misprint"), no: w("mist, mister, mitten, mixture, minute")),
]

// VII — beats (syllables) and stress, on foods. One table is the source of truth: each food split
// into its beats, the STRESSED beat in capitals. Beats and the da-DUM pattern are derived from it.
private let pBeats: [String: (String, String)] = [       // word: (emoji, beats)
    "corn": ("🌽", "CORN"), "rice": ("🍚", "RICE"), "cheese": ("🧀", "CHEESE"), "bread": ("🍞", "BREAD"),
    "egg": ("🥚", "EGG"), "milk": ("🥛", "MILK"), "peach": ("🍑", "PEACH"), "steak": ("🥩", "STEAK"),
    "fries": ("🍟", "FRIES"), "grapes": ("🍇", "GRAPES"), "beans": ("🫘", "BEANS"),
    "lemon": ("🍋", "LEM-on"), "melon": ("🍈", "MEL-on"), "carrot": ("🥕", "CAR-rot"), "cookie": ("🍪", "COOK-ie"),
    "pizza": ("🍕", "PIZ-za"), "waffle": ("🧇", "WAF-fle"), "mango": ("🥭", "MAN-go"), "bagel": ("🥯", "BA-gel"),
    "pretzel": ("🥨", "PRET-zel"), "olive": ("🫒", "OL-ive"), "taco": ("🌮", "TA-co"), "popcorn": ("🍿", "POP-corn"),
    "cupcake": ("🧁", "CUP-cake"), "donut": ("🍩", "DO-nut"), "pancakes": ("🥞", "PAN-cakes"), "garlic": ("🧄", "GAR-lic"),
    "honey": ("🍯", "HON-ey"), "noodles": ("🍜", "NOO-dles"),
    "baguette": ("🥖", "ba-GUETTE"), "croissant": ("🥐", "crois-SANT"), "fondue": ("🫕", "fon-DUE"),
    "banana": ("🍌", "ba-NA-na"), "tomato": ("🍅", "to-MA-to"), "potato": ("🥔", "po-TA-to"), "spaghetti": ("🍝", "spa-GHET-ti"),
    "broccoli": ("🥦", "BROC-co-li"), "pineapple": ("🍍", "PINE-ap-ple"), "coconut": ("🥥", "CO-co-nut"),
    "lollipop": ("🍭", "LOL-li-pop"), "strawberry": ("🍓", "STRAW-ber-ry"), "cucumber": ("🥒", "CU-cum-ber"),
    "avocado": ("🥑", "av-o-CA-do"), "watermelon": ("🍉", "WA-ter-mel-on"),
]
private func pBeatCount(_ word: String) -> Int { pBeats[word].map { $0.1.split(separator: "-").count } ?? 0 }
/// "ba-NA-na" → "da-DUM-da".
private func pStressOf(_ word: String) -> String {
    guard let b = pBeats[word]?.1 else { return "" }
    return b.split(separator: "-").map { $0 == $0.uppercased() ? "DUM" : "da" }.joined(separator: "-")
}
private let pBeatCues: [Int: PFood] = [1: f("fox", "🦊"), 2: f("tiger", "🐯"), 3: f("elephant", "🐘"), 4: f("alligator", "🐊")]
private let pStressCues: [String: PFood] = ["DUM-da": f("tiger", "🐯"), "da-DUM": f("giraffe", "🦒"),
                                           "da-DUM-da": f("gorilla", "🦍"), "DUM-da-da": f("elephant", "🐘")]
private let pBeatSets: [PSet] = (1...4).map { n in
    let foods = pBeats.keys.sorted().map { f($0, pBeats[$0]!.0) }
    return PSet(kind: .syllables, bib: n == 1 ? "1 beat" : "\(n) beats", cue: pBeatCues[n]!,
                yes: foods.filter { pBeatCount($0.word) == n }, no: foods.filter { pBeatCount($0.word) != n })
}
private let pStressSets: [PSet] = ["DUM-da", "da-DUM", "da-DUM-da", "DUM-da-da"].map { pat in
    let foods = pBeats.keys.sorted().filter { pBeatCount($0) >= 2 }.map { f($0, pBeats[$0]!.0) }
    return PSet(kind: .stress, bib: pat, cue: pStressCues[pat]!,
                yes: foods.filter { pStressOf($0.word) == pat }, no: foods.filter { pStressOf($0.word) != pat })
}

// VIII — silent letters (words only: you have to SEE them, so the plates are spelled, and a tap
// still says them) and homographs (one spelling, two sounds: the picture and sentence decide).
/// The silent letter in each "yes" word.
private let pSilent: [String: String] = [
    "salmon": "l", "doughnut": "gh", "wrap": "w", "raspberry": "p", "yolk": "l", "rhubarb": "h",
    "lamb": "b", "thyme": "h",
]
private let pSilentSet = PSet(kind: .silent, bib: "silent letter", cue: f("SILENT", ""),
    yes: pSilent.keys.sorted().map { f($0, "") },
    // No silent letter anywhere (no silent e, no doubled letters, no gh/kn/wr).
    no: w("melon, lemon, banana, tomato, potato, taco, mango, salad, corn, fig, fish, plum, bacon, pasta, salsa, tuna, kiwi, soda, mint, jam"))

/// A homograph in a sentence. `yes` rhymes with it as used HERE; `no[0]` rhymes with its other
/// sound; the rest of `no` rhyme with neither. The sentence is never read aloud (the voice would
/// give the sound away) — only the plates are.
private func pHomo(_ sentence: String, _ word: String, _ emoji: String, _ right: String, _ other: String) -> PSet {
    PSet(kind: .homograph, bib: sentence, cue: f(word, emoji),
         yes: [f(right, "")], no: [f(other, "")] + w("cup, frog, milk, hat, drum, sock"))
}
private let pHomographs: [PSet] = [
    pHomo("The *wind* 🌬️ is cold.", "wind", "🌬️", "pinned", "kind"),
    pHomo("*Wind* 🧶 up the yarn.", "wind", "🧶", "kind", "pinned"),
    pHomo("I *read* 📖 it yesterday.", "read", "📖", "bed", "seed"),
    pHomo("Please *read* 📖 to me.", "read", "📖", "seed", "bed"),
    pHomo("A *bow* 🎀 in her hair.", "bow", "🎀", "go", "cow"),
    pHomo("Take a *bow* 🙇 on stage.", "bow", "🙇", "cow", "go"),
    pHomo("A *tear* 💧 ran down.", "tear", "💧", "near", "bear"),
    pHomo("Don't *tear* 📄 the page.", "tear", "📄", "bear", "near"),
    pHomo("A *dove* 🕊️ sat on the roof.", "dove", "🕊️", "love", "stove"),
    pHomo("He *dove* 🏊 into the pool.", "dove", "🏊", "stove", "love"),
    pHomo("Fish *live* 🐟 in the sea.", "live", "🐟", "give", "five"),
    pHomo("The band played *live* 🎸.", "live", "🎸", "five", "give"),
    pHomo("*Close* 🚪 the door.", "close", "🚪", "rose", "dose"),
    pHomo("Stand *close* 🤝 to me.", "close", "🤝", "dose", "rose"),
    pHomo("A *bass* 🐟 swam by.", "bass", "🐟", "glass", "face"),
    pHomo("She plays the *bass* 🎸.", "bass", "🎸", "face", "glass"),
]

// MARK: Rounds

/// The rhyming part of a word as SPELLED: from its last vowel group to the end, a silent final e
/// reaching back over one consonant ("kite" → "ite", "night" → "ight", "height" → "eight").
private func pRime(_ word: String) -> (String, String) {
    let s = Array(word.lowercased())
    let vowels: Set<Character> = ["a", "e", "i", "o", "u", "y"]
    var end = s.count
    if s.count > 2, s.last == "e", !vowels.contains(s[s.count - 2]) { end = s.count - 2 }   // kite, snore
    var i = end - 1
    while i >= 0 && !vowels.contains(s[i]) { i -= 1 }            // back over the final consonants
    guard i >= 0 else { return ("", word) }
    while i > 0 && vowels.contains(s[i - 1]) { i -= 1 }          // to the start of the vowel group
    return (String(s[..<i]), String(s[i...]))
}
/// "k*ite*" — the rhyming part starred, for `libMarked`.
private func pRimeMarked(_ word: String) -> String { let (h, t) = pRime(word); return "\(h)*\(t)*" }

private struct PRound {
    var kind: PKind = .letter
    var bib = ""
    var cue = f("", "")
    var foods: [PFood] = []
    var correct = 0
    var pictures = true      // show the food pictures
    var labels = false       // show the food names
    var key = ""             // repeat guard

    var right: PFood { foods.indices.contains(correct) ? foods[correct] : f("", "") }

    /// The sound asked for, in phonics slashes — "/k/", "/sh/", "/br/" — which the voice says as
    /// the bare sound (LibraryVoice). Spelling becomes sound: c → /k/, -ck → /k/, -ll → /l/.
    var sound: String {
        switch kind {
        case .letter:
            return "/\(pLetters.first { $0.letter == bib }?.sound ?? bib)/"
        case .start: return "/\(bib)/"
        case .end:
            let tail = String(bib.drop { $0 == "-" })
            return "/\(["ck": "k", "ll": "l"][tail] ?? tail)/"
        case .vowel:
            // "long a" → /ā/
            let v = bib.split(separator: " ").last.map(String.init) ?? bib
            return "/\(["a": "ā", "e": "ē", "i": "ī", "o": "ō", "u": "ū"][v] ?? v)/"
        case .rhyme, .affix, .syllables, .stress, .silent, .homograph: return bib
        }
    }

    /// Is this a sound round (the bubble shows /slashes/ and a "like 🐻" picture)?
    var isSound: Bool { [.letter, .start, .end, .vowel].contains(kind) }

    /// Spoken cue (auto once per round, and on 🔊): the sound itself, not a word that has it.
    var say: String {
        switch kind {
        case .letter, .start: return "What starts with \(sound)?"
        case .end: return "What ends with \(sound)?"
        case .vowel: return "What has the \(bib.uppercased().replacingOccurrences(of: "LONG", with: "long")) sound?"
        case .rhyme: return "What rhymes with \(cue.word)?"
        case .affix: return "Which word has a part that means \(cue.word.lowercased())?"
        case .syllables: return "Which food has \(bib)? Clap it out, like \(cue.word)."
        case .stress: return "Which food goes \(bib.replacingOccurrences(of: "-", with: " ")), like \(cue.word)?"
        case .silent: return "Which word has a silent letter — one you write but don't say?"
        case .homograph: return "Read the sentence. Which word rhymes with the colored word, said the way it is here?"
        }
    }

    /// The bubble's small heading.
    var heading: String {
        switch kind {
        case .letter, .start: return "WHAT STARTS WITH"
        case .end: return "WHAT ENDS WITH"
        case .vowel: return "WHAT HAS THE SOUND"
        case .rhyme: return "WHAT RHYMES WITH"
        case .affix: return "WHICH HAS A PART THAT MEANS"
        case .syllables: return "WHICH FOOD HAS"
        case .stress: return "WHICH FOOD GOES"
        case .silent: return "WHICH WORD HAS A"
        case .homograph: return "WHAT RHYMES WITH IT, SAID AS HERE?"
        }
    }

    /// What his bib says (short).
    var bibText: String {
        switch kind {
        case .letter: return bib.uppercased() + bib
        case .homograph: return cue.word + "?"
        case .silent: return "🤫"
        default: return bib
        }
    }

    /// Shown after a miss: why the right plate was right. *Starred* parts are highlighted.
    var why: String {
        let r = right
        let pic = pictures && !r.emoji.isEmpty ? r.emoji + "\u{00A0}" : ""
        let cuePic = cue.emoji.isEmpty ? "" : cue.emoji + "\u{00A0}"
        switch kind {
        case .letter, .start: return "\(pic)\(r.word) starts with \(sound), like \(cuePic)\(cue.word)"
        case .end: return "\(pic)\(r.word) ends with \(sound), like \(cuePic)\(cue.word)"
        case .vowel: return "\(pic)\(r.word) has \(sound), like \(cuePic)\(cue.word)"
        case .rhyme: return "\(pRimeMarked(r.word)) rhymes with \(pRimeMarked(cue.word))"
        case .affix:
            let part = bib.split(separator: " ").map(String.init).first { p in
                p.hasSuffix("-") ? r.word.hasPrefix(p.dropLast()) : r.word.hasSuffix(p.dropFirst())
            } ?? bib
            return "\(r.word): *\(part)* means \(cue.word)"
        case .syllables:
            let beats = pBeats[r.word]?.1.lowercased().replacingOccurrences(of: "-", with: " · ") ?? r.word
            return "\(pic)*\(beats)* — \(bib)"
        case .stress:
            let beats = pBeats[r.word]?.1 ?? r.word
            return "\(pic)*\(beats)* goes \(bib)"
        case .silent:
            let letter = pSilent[r.word] ?? ""
            if let at = r.word.range(of: letter) {
                return "\(r.word[..<at.lowerBound])*\(letter)*\(r.word[at.upperBound...]) — the *\(letter)* is silent"
            }
            return "\(r.word) has a silent letter"
        case .homograph:
            return "Here \(cue.word) \(cue.emoji) rhymes with *\(r.word)*"
        }
    }

    /// The why, as the voice should say it (no stars, no pictures; never the homograph itself).
    var whySpoken: String {
        switch kind {
        case .homograph: return "Here, it rhymes with \(right.word)."
        case .syllables: return "\(right.word) has \(bib)."
        case .stress: return "\(right.word) goes \(bib.replacingOccurrences(of: "-", with: " "))."
        case .silent: return "In \(right.word), the \(pSilent[right.word] ?? "") is silent."
        default: return why.filter { $0.isLetter || " -:/,".contains($0) }
        }
    }
}

/// What the next round asks — tuned off the continuous difficulty `d` (GameKit), never off the
/// Gradus number, so the game gets a little harder with every plate rather than in jumps.
///   tier 0  first sound, easy picture foods, no words        (from d 1)
///   tier 1  first sound, every letter, foods named            (fades in from d 2)
///   tier 2  blends & digraphs at the start (ch, sh, br, st…)  (from d 3.2)
///   tier 3  ending sounds and long vowels                     (from d 4.3)
///   tier 4  rhymes, words only, spelling traps                (from d 5.4)
///   tier 5  prefixes & suffixes by meaning                    (from d 6.6)
///   tier 6  beats (syllables) and stress, on foods            (from d 8)
///   tier 7  silent letters and homographs in a sentence        (from d 8.8)
/// Older tiers stay in the mix as review. Plates grow 2 → 4; pictures fade from the sound decks
/// from d 4.5; a patience bar appears at d 5 and tightens from 18 s toward 8 s by d 10.
private struct PPlan {
    var tier = 0
    var n = 2
    var dropPictures = false
}
private let pTierStarts: [Double] = [1, 2, 3.2, 4.3, 5.4, 6.6, 8, 8.8]

private func pRound(_ plan: PPlan, avoid: String) -> PRound {
    for _ in 0..<40 {
        let r = pRoundTry(plan)
        if r.key != avoid && r.foods.count == pPlates(plan) { return r }
    }
    return pRoundTry(plan)
}
private func pPlates(_ plan: PPlan) -> Int { plan.tier == 0 ? min(plan.n, 3) : plan.n }

private func pRoundTry(_ plan: PPlan) -> PRound {
    if plan.tier <= 1 { return pLetterRound(easy: plan.tier == 0, n: pPlates(plan)) }
    let sets: [PSet]
    switch plan.tier {
    case 2: sets = pStarts
    case 3: sets = pEnds
    case 4: sets = pRhymes
    case 5: sets = pAffixes
    case 6: sets = pBeatSets + pStressSets
    default: sets = [pSilentSet, pSilentSet] + pHomographs.diceShuffled().prefix(2)
    }
    let s = sets.dicePick()!
    let right = s.yes.filter { $0.word != s.cue.word }.dicePick()!
    var wrong = s.no.filter { $0.word != s.cue.word }.diceShuffled()
    // A homograph always offers its other sound's rhyme: that's the real choice.
    if s.kind == .homograph, let other = s.no.first { wrong = [other] + wrong.filter { $0 != other } }
    // No two plates with the same picture (two cakes would be a guess).
    var foods = [right]
    for x in wrong where foods.count < plan.n && (x.emoji.isEmpty || !foods.contains { $0.emoji == x.emoji }) { foods.append(x) }
    foods = foods.diceShuffled()
    let pictured = (s.kind == .syllables || s.kind == .stress || [PKind.start, .end, .vowel].contains(s.kind)) && !plan.dropPictures
    return PRound(kind: s.kind, bib: s.bib, cue: s.cue, foods: foods,
                  correct: foods.firstIndex(of: right) ?? 0,
                  pictures: pictured, labels: true, key: s.bib)
}

/// Levels I–II: the first sound. Wrong plates start with another letter AND another sound.
private func pLetterRound(easy: Bool, n: Int) -> PRound {
    let pool = easy ? pLetters.filter { !$0.easy.isEmpty } : pLetters
    let target = pool.dicePick()!
    let right = (easy ? target.easy : target.all).dicePick()!
    var others = pool.filter { $0.letter != target.letter && $0.sound != target.sound }
    if easy { others = others.filter { !pConfusable($0.sound, target.sound) } }
    var foods = [right]
    for o in others.diceShuffled() where foods.count < n {
        if let food = (easy ? o.easy : o.all).dicePick() { foods.append(food) }
    }
    foods = foods.diceShuffled()
    return PRound(kind: .letter, bib: target.letter, cue: target.cue, foods: foods,
                  correct: foods.firstIndex(of: right) ?? 0,
                  pictures: true, labels: !easy, key: target.letter)
}

#if DEBUG
/// Self-check of the decks and the generator: run with LUDUS_SELFCHECK=1 (prints to the console).
private func pSelfCheck() {
    var problems: [String] = []
    for g in pLetters {
        for food in g.all where !food.word.hasPrefix(g.letter) { problems.append("\(food.word) not \(g.letter)") }
        for food in g.all where ["ch", "sh", "th", "wh", "ph"].contains(where: { food.word.hasPrefix($0) }) {
            problems.append("\(food.word) starts with a digraph")
        }
        if !g.cue.word.hasPrefix(g.letter) { problems.append("cue \(g.cue.word)") }
    }
    // Ending sounds have other spellings too: a trap mustn't end in any of them (cake ends in /k/).
    let alsoSpelled: [String: [String]] = ["k": ["ck", "ke", "que"], "t": ["te", "tt"], "n": ["ne", "nn"], "ch": ["tch"], "g": ["gue", "gg"]]
    let all = pStarts + pEnds + pRhymes + pAffixes + pBeatSets + pStressSets + [pSilentSet] + pHomographs
    for s in all {
        let yes = Set(s.yes.map(\.word)), no = Set(s.no.map(\.word))
        if !yes.isDisjoint(with: no) { problems.append("\(s.bib) overlap \(yes.intersection(no))") }
        if s.no.count < 3 { problems.append("\(s.bib) needs ≥3 wrong words") }
        if s.yes.isEmpty { problems.append("\(s.bib) has no right words") }
        switch s.kind {
        case .start:
            for y in yes where !y.hasPrefix(s.bib) { problems.append("\(y) !\(s.bib)") }
            for x in no where x.hasPrefix(s.bib) { problems.append("trap \(x) is \(s.bib)") }
            if !s.cue.word.hasPrefix(s.bib) { problems.append("cue \(s.cue.word)") }
        case .end:
            let tail = String(s.bib.dropFirst())
            for y in yes where !y.hasSuffix(tail) { problems.append("\(y) !\(s.bib)") }
            for x in no where x.hasSuffix(tail) || (alsoSpelled[tail] ?? []).contains(where: { x.hasSuffix($0) }) { problems.append("trap \(x) is \(s.bib)") }
        case .affix:
            let parts = s.bib.split(separator: " ").map(String.init)
            for y in yes where !parts.contains(where: { $0.hasSuffix("-") ? y.hasPrefix($0.dropLast()) : y.hasSuffix($0.dropFirst()) }) {
                problems.append("\(y) lacks \(s.bib)")
            }
        case .silent:
            for y in yes { if let l = pSilent[y], !y.contains(l) { problems.append("\(y) has no \(l)") } }
            // A "no" word must have no silent e, doubled letter or silent-letter cluster.
            for x in no {
                let wd = Array(x)
                if x.hasSuffix("e") || zip(wd, wd.dropFirst()).contains(where: { $0 == $1 })
                    || ["gh", "kn", "wr", "mb", "lk", "lm", "gn", "rh", "ps", "bt", "mn"].contains(where: { x.contains($0) }) {
                    problems.append("silent trap \(x)")
                }
            }
        case .homograph:
            if !s.bib.contains("*\(s.cue.word)*") && !s.bib.lowercased().contains("*\(s.cue.word)*") { problems.append("homograph \(s.bib)") }
        case .syllables, .stress:
            for x in s.yes + s.no where x.emoji.isEmpty { problems.append("no picture \(x.word)") }
        default: break
        }
        // Every pictured deck: each plate has a picture, and a picture names one food.
        if [.start, .end, .vowel].contains(s.kind) { for x in s.yes + s.no where x.emoji.isEmpty { problems.append("no picture \(x.word)") } }
    }
    // Stress table: exactly one capitalised beat per word of 2+ beats.
    for (word, v) in pBeats {
        let beats = v.1.split(separator: "-")
        if beats.joined().lowercased() != word { problems.append("beats spell \(v.1) not \(word)") }
        if beats.filter({ $0 == $0.uppercased() }).count != 1 { problems.append("stress \(v.1)") }
    }
    // The same picture never means two different foods anywhere in the game.
    var byEmoji: [String: String] = [:]
    for s in pStarts + pEnds { for x in s.yes + s.no where !x.emoji.isEmpty {
        if let o = byEmoji[x.emoji], o != x.word { problems.append("\(x.emoji) is \(o) and \(x.word)") } else { byEmoji[x.emoji] = x.word }
    } }
    // Rhyme highlight: the two starred parts must at least share their last letter sound class.
    for s in pRhymes { for y in s.yes where pRime(y.word).1.isEmpty { problems.append("no rime \(y.word)") } }
    // Every generated round: n distinct plates, exactly the one marked right is from the right list.
    for tier in 0..<pTierStarts.count { for n in 2...4 {
        let level = tier * 10 + n
        for _ in 0..<300 {
            let plan = PPlan(tier: tier, n: n, dropPictures: Bool.random())
            let r = pRound(plan, avoid: "")
            if r.foods.count != pPlates(plan) { problems.append("T\(tier) \(r.bib) has \(r.foods.count) plates") }
            if Set(r.foods.map(\.word)).count != r.foods.count || Set(r.foods.map(\.emoji)).count != r.foods.count && r.pictures {
                problems.append("L\(level) duplicate plate \(r.foods.map(\.word))")
            }
            let rights: Int
            if r.kind == .letter {
                let g = pLetters.first { $0.letter == r.bib }!
                rights = r.foods.filter { food in pLetters.contains { $0.sound == g.sound && $0.all.contains(food) } }.count
            } else {
                let s = all.first { $0.bib == r.bib }!
                rights = r.foods.filter { s.yes.contains($0) }.count
                if r.foods.contains(where: { $0.word == s.cue.word }) { problems.append("cue offered \(s.cue.word)") }
            }
            if rights != 1 { problems.append("L\(level) \(r.bib) has \(rights) right plates: \(r.foods.map(\.word))") }
        }
    } }
    print("POLY SELFCHECK: \(problems.isEmpty ? "OK" : Array(Set(problems)).sorted().joined(separator: " | "))")
}
#endif

// MARK: - Model

@MainActor
private final class PolyModel: ArcadeModel {
    enum Stage { case waiting, chomp, yuck, spit, reveal, gulp }

    @Published var round = PRound()
    @Published var roundID = 0
    @Published var stage: Stage = .waiting
    @Published var fed: Int?
    @Published var deadline: Date?
    @Published var tooSlow = false
    /// His mouth's middle in shell coordinates (kept current by the view).
    var mouthAnchor: CGPoint?

    private var gen = 0
    private var timeout: DispatchWorkItem?

    /// About 75 s a level for a child: ~6 s a plate at I → 8 s by VI: 10 a level (60–80 s).
    override func perLevel(_ level: Int) -> Int { 10 }

    init() {
        super.init(key: GameID.polyphemus.rawValue)
        #if DEBUG
        if ProcessInfo.processInfo.environment["LUDUS_SELFCHECK"] != nil { LudusDice.quietly { pSelfCheck() } }
        #endif
    }

    /// Seconds of patience for the next round (0 = none), counted from the end of the question:
    /// none until d 5 — after ending sounds and the fading pictures have settled in, so the clock
    /// isn't a third new thing at once — then 18 s → 8 s by d 10.
    var patience: Double { d < 5 ? 0 : ramp(18, 8, from: 5, to: 10) }
    @Published var roundPatience: Double = 0

    private func plan() -> PPlan {
        PPlan(tier: tier(pTierStarts), n: rampInt(2, 4, from: 1.2, to: 6.5),
              dropPictures: chance(0.75, from: 4.5, to: 8.5))
    }

    override func onBegin() { next() }

    private func next() {
        gen += 1
        timeout?.cancel(); timeout = nil
        round = pRound(plan(), avoid: round.key)
        roundID += 1
        fed = nil; tooSlow = false
        stage = .waiting
        // The top kinds (beats & stress from d 8, silent letters & homographs from 8.8) get NO clock
        // until they've fully faded in (1.5 levels later): new content never meets a timer.
        let freshUntil: [PKind: Double] = [.syllables: 9.5, .stress: 9.5, .silent: 10.3, .homograph: 10.3]
        // Relaxed timing (Tabularium) stretches his patience.
        let patience = d < (freshUntil[round.kind] ?? 0) ? 0 : paced(self.patience)
        roundPatience = patience
        deadline = nil
        // The patience clock starts once he has finished asking — a child should listen, not race
        // the voice. Until then the bar waits, full.
        let g = gen
        LibraryVoice.say(round.say) { [weak self] in
            guard let self, self.gen == g, self.phase == .playing, self.stage == .waiting else { return }
            self.askedFor = g
            guard patience > 0 else { return }
            self.startClock(patience)
        }
    }

    private func startClock(_ patience: Double) {
        deadline = Date().addingTimeInterval(patience)
        let g = gen
        let item = DispatchWorkItem { [weak self] in
            guard let self, self.gen == g, self.phase == .playing, self.stage == .waiting else { return }
            self.timedOut()
        }
        timeout = item
        DispatchQueue.main.asyncAfter(deadline: .now() + patience, execute: item)
    }

    /// Run `step` after `t` s, unless the round or run has moved on.
    private func later(_ t: Double, _ step: @escaping (PolyModel) -> Void) {
        let g = gen
        DispatchQueue.main.asyncAfter(deadline: .now() + t) { [weak self] in
            guard let self, self.gen == g, self.phase == .playing else { return }
            step(self)
        }
    }

    /// Feed plate `i` (a drag's drop, a tap at I–II, and the bot all land here).
    func feed(_ i: Int) {
        guard phase == .playing, stage == .waiting, round.foods.indices.contains(i) else { return }
        timeout?.cancel(); deadline = nil
        fed = i
        if i == round.correct {
            stage = .chomp
            if let p = mouthAnchor { burst(at: p) }
            hit()
            later(1.0) { $0.next() }
        } else {
            stage = .yuck
            miss(delay: 3.1)
            LibraryVoice.say("Bleh!", rate: 0.5)
            reveal(after: 0.6)
        }
    }

    private func timedOut() {
        deadline = nil
        tooSlow = true
        stage = .yuck
        miss(reason: "Too slow!", delay: 2.6)
        reveal(after: 0.1)
    }

    /// Spit the wrong plate, then show and gulp the right one.
    private func reveal(after t: Double) {
        later(t) { $0.stage = .spit }
        later(t + 0.5) { m in m.stage = .reveal; LibraryVoice.say(m.round.whySpoken) }
        later(t + 1.9) { $0.stage = .gulp }
        later(t + 2.6) { m in if !m.dying { m.next() } }
    }

    func sayCue() { LibraryVoice.say(round.say) }

    /// The round whose question he has finished asking (the autoplayer feeds him only after it).
    private var askedFor = -1
    override var botReady: Bool { stage != .waiting || askedFor == gen }
    override func botAct(correct: Bool) {
        guard stage == .waiting, !round.foods.isEmpty else { return }
        let wrong = round.foods.indices.filter { $0 != round.correct }
        feed(correct || wrong.isEmpty ? round.correct : wrong.botPick()!)
    }
}

// MARK: - Views

struct PolyphemusView: View {
    let onClose: () -> Void
    @StateObject private var model = PolyModel()

    var body: some View {
        ArcadeShell(model: model,
                    spec: GameID.polyphemus.spec ?? GameSpec(title: "Polyphemus Is Hungry", mechanic: "", premise: "", game: .polyphemus),
                    accent: Lu.mint, onClose: { LibraryVoice.stop(); onClose() },
                    backdrop: { PolyCave() }) {
            PolyPlay(model: model)
        }
        .onDisappear { LibraryVoice.stop() }
    }
}

private struct PolyFrames: PreferenceKey {
    static var defaultValue: [Int: CGRect] = [:]
    static func reduce(value: inout [Int: CGRect], nextValue: () -> [Int: CGRect]) {
        value.merge(nextValue()) { $1 }
    }
}
private let pMouthKey = -1, pBodyKey = -2
/// The mouth again, in the shell's coordinates (where a right answer's sparks burst).
private let pMouthShellKey = -3

private struct PolyPlay: View {
    @ObservedObject var model: PolyModel

    @State private var frames: [Int: CGRect] = [:]
    @State private var dragIndex: Int?
    @State private var dragOffset: CGSize = .zero
    @State private var dragPoint: CGPoint?
    @State private var chew = false
    @State private var shakes: CGFloat = 0
    @State private var hop = false
    @State private var picked: Int?       // tapped once: heard, lifted, waiting for a second tap to feed

    private var mouth: CGRect { frames[pMouthKey] ?? .zero }
    private var bodyFrame: CGRect { frames[pBodyKey] ?? .zero }
    private var r: PRound { model.round }

    var body: some View {
        VStack(spacing: 8) {
            HUDSpace(56)
            patienceBar
            bubble
            cyclops
                .frame(maxHeight: .infinity)
            plates
                .padding(.horizontal, 10).padding(.top, 14).padding(.bottom, 10)
                .background(PolyTable())
        }
        .padding(.horizontal, 10)
        .coordinateSpace(name: "poly")
        .onPreferenceChange(PolyFrames.self) { f in
            frames = f
            if let m = f[pMouthShellKey] { model.mouthAnchor = CGPoint(x: m.midX, y: m.midY) }
        }
        .onChange(of: model.stage) { s in
            if s == .chomp || s == .gulp { chewSequence() }
            if s == .yuck { withAnimation(.linear(duration: 0.5)) { shakes += 1 } }
            // a wrong plate spat across the cave: a raspberry of air and a wet splat
            if s == .spit { Sfx.play(.whoosh, volume: 0.5); Sfx.play(.splash, volume: 0.22) }
            if s == .chomp { withAnimation(.spring(response: 0.25, dampingFraction: 0.4)) { hop = true }
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.25) { withAnimation(.spring()) { hop = false } } }
        }
        .onChange(of: model.roundID) { _ in dragIndex = nil; dragOffset = .zero; dragPoint = nil; picked = nil }
    }

    private func chewSequence() {
        for k in 0..<5 {
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.25 + Double(k) * 0.13) {
                withAnimation(.easeInOut(duration: 0.11)) { chew = k % 2 == 0 }
                // a crunch as the jaw closes (the chomp sound is two bites itself)
                if k == 0 || k == 4 { Sfx.play(.chomp, volume: k == 0 ? 0.85 : 0.6) }
            }
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.95) { chew = false }
    }

    // MARK: Patience

    @ViewBuilder private var patienceBar: some View {
        let per = model.roundPatience
        TimelineView(.animation(minimumInterval: 0.1, paused: model.phase != .playing || model.deadline == nil)) { tl in
            let left = model.deadline.map { max(0, $0.timeIntervalSince(tl.date)) } ?? 0
            let frac = per > 0 ? (model.deadline == nil ? 1 : CGFloat(left / per)) : 0
            GeometryReader { g in
                ZStack(alignment: .leading) {
                    Capsule().fill(Color(hex: 0x1a120d).opacity(0.7))
                    Capsule().fill(Color(hex: frac < 0.3 ? Lu.coral : Lu.mint))
                        .frame(width: max(0, g.size.width * frac))
                }
            }
        }
        .frame(height: 8)
        .drawingGroup()        // its own small layer: the 10 Hz tick redraws only the bar
        .opacity(per > 0 ? 1 : 0)
    }

    // MARK: Speech bubble — the cue

    // The bubble says the SOUND; the spelling (Ll, -ck, long a) is on his bib just below, so the
    // two never repeat each other. Rounded type with a little tracking: a serif l reads as 1, and
    // a serif "fl" fuses into a ligature.
    private var bubble: some View {
        ZStack {
            HStack(spacing: 12) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(r.heading)
                        .font(luFont(13, .heavy)).tracking(1.2).foregroundStyle(Color(hex: 0x7a5a32))
                        .lineLimit(1).minimumScaleFactor(0.7)
                    HStack(alignment: .center, spacing: 12) {
                        cueText
                            .tracking(1.5)
                            .lineLimit(1).minimumScaleFactor(0.5)
                        // A picture hint for the sound rounds: a word that has it (never spoken).
                        if (r.isSound || r.kind == .syllables || r.kind == .stress) && !r.cue.emoji.isEmpty && r.pictures {
                            HStack(spacing: 4) {
                                Text("like").font(luFont(16, .heavy)).foregroundStyle(Color(hex: 0x7a5a32))
                                Text(r.cue.emoji).font(.system(size: 30))
                            }
                            .padding(.leading, 10).padding(.trailing, 6).padding(.vertical, 2)
                            .background(Capsule().fill(Color.white.opacity(0.45)))
                        }
                    }
                    if r.kind == .affix {
                        Text(r.bib).font(luFont(16, .heavy)).tracking(0.5).foregroundStyle(Color(hex: 0xa0581c))
                    }
                }
                Spacer(minLength: 0)
                LibrarySpeakerButton(size: 48) { model.sayCue() }
            }
            .padding(.horizontal, 18).padding(.vertical, 10)
            .opacity(showWhy ? 0 : 1)
            .transaction { $0.animation = nil }     // the question steps aside at once for the answer

            if showWhy {
                libMarked(model.tooSlow ? "Too slow! " + r.why : r.why, base: 0x2f7a2f, mark: 0xc0501c)
                    .font(luFont(20, .heavy)).foregroundStyle(Color(hex: 0x2f7a2f))
                    .multilineTextAlignment(.center).minimumScaleFactor(0.7).lineLimit(2)
                    .padding(.horizontal, 12)
                    .transition(.scale(scale: 0.8).combined(with: .opacity))
            }
        }
        .frame(maxWidth: .infinity, minHeight: 92)
        .background(Parchment(radius: 20))
        // Springs in; leaves at once when the next round deals, so the old answer never
        // cross-fades over the new question.
        .animation(showWhy ? .spring(response: 0.3, dampingFraction: 0.7) : nil, value: showWhy)
    }

    /// The bubble's big line. A sound's slashes are thin and pale so the letters inside stand out
    /// ("/l/" in one heavy weight reads as three strokes).
    private var cueText: Text {
        let ink = Color(hex: 0x2a1d10)
        switch r.kind {
        case .rhyme, .affix:
            return Text(r.cue.word.lowercased()).font(luFont(r.kind == .affix ? 30 : 42, .black)).foregroundColor(ink)
        case .syllables:
            // "👏👏👏 3 beats"
            let n = Int(r.bib.prefix(1)) ?? 1
            return Text(String(repeating: "👏", count: n) + " ").font(.system(size: 26))
                + Text(r.bib).font(luFont(34, .black)).foregroundColor(ink)
        case .stress:
            // "da-DUM-da": the loud beat big and dark, the soft ones small and pale.
            var out = Text("")
            for (k, beat) in r.bib.split(separator: "-").enumerated() {
                if k > 0 { out = out + Text("·").font(luFont(28, .light)).foregroundColor(Color(hex: 0x9a7a52)) }
                out = out + (beat == "DUM" ? Text("DUM").font(luFont(40, .black)).foregroundColor(ink)
                                            : Text("da").font(luFont(24, .bold)).foregroundColor(Color(hex: 0x9a7a52)))
            }
            return out
        case .silent:
            return Text("silent letter 🤫").font(luFont(32, .black)).foregroundColor(ink)
        case .homograph:
            return libMarked(r.bib, base: 0x2a1d10, mark: 0xc0501c).font(luFont(26, .heavy))
        default: break
        }
        let inner = String(r.sound.dropFirst().dropLast())
        let slash = Text("/").font(luFont(40, .light)).foregroundColor(Color(hex: 0x9a7a52))
        return slash + Text(inner).font(luFont(42, .black)).foregroundColor(ink) + slash
    }

    private var showWhy: Bool { model.stage == .reveal || model.stage == .gulp }

    // MARK: The Cyclops

    private var cyclops: some View {
        let mood: CyclopsFace.Mood = {
            switch model.stage {
            case .chomp, .gulp: return .happy
            case .yuck, .spit: return .yuck
            case .reveal: return .sad
            case .waiting: return dragIndex != nil ? .hungry : .idle
            }
        }()
        let open: CGFloat = {
            switch model.stage {
            case .chomp, .gulp: return chew ? 0.15 : 0.9
            case .yuck: return 0.55
            case .spit: return 1
            case .reveal: return 0.2
            case .waiting:
                guard let p = dragPoint else { return 0.25 }
                let d = hypot(p.x - mouth.midX, p.y - mouth.midY)
                return d < 160 ? 1 : 0.6
            }
        }()
        let look: CGPoint = {
            guard let p = dragPoint, mouth != .zero else { return CGPoint(x: 0, y: 0.6) }
            let dx = p.x - mouth.midX, dy = p.y - (mouth.midY - 70)
            let len = max(1, hypot(dx, dy))
            return CGPoint(x: dx / len, y: dy / len)
        }()
        return ZStack(alignment: .top) {
            CyclopsFace(mood: mood, open: open, look: look, belly: 1 + CGFloat(min(model.combo, 5)) * 0.045,
                        bib: r.bibText)
                .modifier(LibraryShake(amount: 10, shakes: shakes))
                .scaleEffect(x: hop ? 1.06 : 1, y: hop ? 0.94 : 1, anchor: .bottom)
                .background(GeometryReader { g in
                    Color.clear.preference(key: PolyFrames.self, value: [pBodyKey: g.frame(in: .named("poly"))])
                })
            exclaim
        }
        .animation(.spring(response: 0.3, dampingFraction: 0.6), value: model.combo)
    }

    @ViewBuilder private var exclaim: some View {
        let text: String? = {
            switch model.stage {
            case .chomp: return model.combo > 0 && model.combo % 5 == 0 ? "BURP!" : ["YUM!", "MMM!", "CHOMP!"][model.roundID % 3]
            case .yuck, .spit: return "BLEH!"
            case .gulp: return "GULP!"
            default: return nil
            }
        }()
        if let text {
            Text(text)
                .font(luFont(30)).foregroundStyle(Color(hex: text == "BLEH!" ? Lu.mint : Lu.gold))
                .shadow(color: Color(hex: 0x1a120d), radius: 0, x: 2, y: 2)   // readable over the bright sea
                .shadow(color: Color(hex: 0x1a120d).opacity(0.6), radius: 4)
                .rotationEffect(.degrees(-10))
                .offset(x: 92, y: 4)
                .transition(.scale(scale: 0.3).combined(with: .opacity))
                .id(text + "\(model.roundID)")
        }
    }

    // MARK: Plates

    private var plates: some View {
        let n = r.foods.count
        let rows: [[Int]] = n == 4 ? [[0, 1], [2, 3]] : [Array(0..<n)]
        let tall: CGFloat = n == 2 ? 132 : (n == 3 ? (r.pictures ? 124 : 96) : (r.pictures ? 100 : 76))
        return VStack(spacing: 10) {
            ForEach(rows, id: \.self) { row in
                HStack(spacing: 10) {
                    ForEach(row, id: \.self) { i in plate(i, height: tall).zIndex(dragIndex == i ? 2 : 0) }
                }
                .zIndex(row.contains(dragIndex ?? -9) ? 2 : 0)
            }
        }
        .id(model.roundID)
    }

    private func plate(_ i: Int, height: CGFloat) -> some View {
        let food = r.foods[i]
        let isRight = i == r.correct
        let glow = (model.stage == .reveal || model.stage == .gulp) && isRight
        return PlateView(food: food, pictures: r.pictures, labels: r.labels, height: height, glow: glow,
                         wrong: model.fed == i && !isRight)
            // Right / wrong as a ✓ / ✗ too, not by the glow's colour alone.
            .answerMark(right: glow, wrong: model.fed == i && !isRight, size: 28, inset: 2)
            .overlay(Ellipse().stroke(Color(hex: Lu.gold), lineWidth: 4).opacity(picked == i && model.stage == .waiting ? 1 : 0))
            .overlay(alignment: .top) {
                if picked == i && model.stage == .waiting && dragIndex == nil {
                    Text("👆 again to feed him")
                        .font(luFont(13, .heavy)).foregroundStyle(Color(hex: 0xfff3c4))
                        .padding(.horizontal, 10).padding(.vertical, 4)
                        .background(Capsule().fill(Color(hex: 0x1a120d).opacity(0.85)))
                        .fixedSize()
                        .offset(y: -16)
                        .allowsHitTesting(false)
                        .transition(.opacity)
                }
            }
            .scaleEffect(plateScale(i))
            .rotationEffect(.degrees(!LudusMotion.reduced && model.fed == i && !isRight && (model.stage == .spit || model.stage == .reveal || model.stage == .gulp) ? 540 : 0))
            .offset(plateOffset(i))
            .opacity(plateOpacity(i))
            .animation(model.stage == .spit ? .easeIn(duration: 0.55) : .spring(response: 0.42, dampingFraction: 0.78), value: model.stage)
            .animation(.interactiveSpring(), value: dragOffset)
            .onTapGesture {
                // A tap only says the food (hearing is free) and lifts the plate; a second tap on
                // the lifted plate feeds it (as does a drag to his mouth).
                guard model.stage == .waiting, model.phase == .playing else { return }
                if picked == i {
                    picked = nil
                    withAnimation(.spring(response: 0.35, dampingFraction: 0.8)) { model.feed(i) }
                } else {
                    LibraryVoice.say(food.word)
                    Haptics.light()
                    withAnimation(.spring(response: 0.3, dampingFraction: 0.6)) { picked = i }
                }
            }
            .gesture(
                DragGesture(minimumDistance: 4, coordinateSpace: .named("poly"))
                    .onChanged { v in
                        guard model.stage == .waiting, model.phase == .playing else { return }
                        if dragIndex == nil { Haptics.light() }
                        dragIndex = i; dragOffset = v.translation; dragPoint = v.location
                    }
                    .onEnded { v in
                        guard dragIndex == i else { return }
                        dragPoint = nil
                        if model.stage == .waiting && bodyFrame.insetBy(dx: -28, dy: -28).contains(v.location) {
                            withAnimation(.spring(response: 0.35, dampingFraction: 0.8)) {
                                dragIndex = nil
                                model.feed(i)
                            }
                        } else {
                            withAnimation(.spring(response: 0.35, dampingFraction: 0.65)) { dragIndex = nil; dragOffset = .zero }
                        }
                    }
            )
            .allowsHitTesting(model.stage == .waiting)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(food.word)
            .accessibilityAddTraits(.isButton)
            .accessibilityHint(picked == i ? "Double-tap again to feed him" : "Double-tap to hear it, again to feed him")
            // Measured on an untransformed wrapper, so the fly-to-mouth offset can't feed back into it.
            .frame(maxWidth: .infinity, minHeight: height, maxHeight: height)
            .background(GeometryReader { g in
                Color.clear.preference(key: PolyFrames.self, value: [i: g.frame(in: .named("poly"))])
            })
    }

    private func toMouth(_ i: Int) -> CGSize {
        guard let fr = frames[i], mouth != .zero else { return .zero }
        return CGSize(width: mouth.midX - fr.midX, height: mouth.midY - fr.midY)
    }

    private func plateOffset(_ i: Int) -> CGSize {
        let isFed = model.fed == i, isRight = i == r.correct
        switch model.stage {
        case .waiting: return dragIndex == i ? dragOffset : .zero
        case .chomp: return isFed ? toMouth(i) : .zero
        case .yuck: return isFed ? toMouth(i) : .zero
        case .spit, .reveal:
            if isFed { let fr = frames[i] ?? .zero; return CGSize(width: (fr.midX < mouth.midX ? -1 : 1) * 560, height: -420) }
            return .zero
        case .gulp:
            if isRight { return toMouth(i) }
            if isFed { return CGSize(width: 560, height: -420) }
            return .zero
        }
    }

    private func plateScale(_ i: Int) -> CGFloat {
        let isFed = model.fed == i, isRight = i == r.correct
        switch model.stage {
        case .waiting: return dragIndex == i || picked == i ? 1.08 : 1
        case .chomp: return isFed ? 0.1 : 1
        case .yuck: return isFed ? 0.45 : 1
        case .spit, .reveal: return isFed ? 0.6 : (isRight && model.stage == .reveal ? 1.08 : 1)
        case .gulp: return isRight ? 0.1 : 1
        }
    }

    private func plateOpacity(_ i: Int) -> Double {
        let isFed = model.fed == i, isRight = i == r.correct
        switch model.stage {
        case .chomp: return isFed ? 0 : 0.5
        case .gulp: return isRight ? 0 : 0.4
        case .reveal: return isRight || isFed ? 1 : 0.4
        default: return 1
        }
    }
}

/// One food on a plate: a big picture and/or its name.
private struct PlateView: View {
    let food: PFood
    let pictures: Bool, labels: Bool
    let height: CGFloat
    let glow: Bool, wrong: Bool

    var body: some View {
        VStack(spacing: 0) {
            if pictures && !food.emoji.isEmpty {
                Text(food.emoji).font(.system(size: labels ? height * 0.42 : height * 0.52))
            }
            if labels {
                Text(food.word)
                    .font(luFont(pictures ? 16 : 22, .heavy)).foregroundStyle(Color(hex: 0x2a1d10))
                    .lineLimit(1).minimumScaleFactor(0.75)
                    .padding(.horizontal, 12)       // clear of the painted rim
            }
        }
        .padding(.horizontal, 6)
        .frame(maxWidth: .infinity, minHeight: height, maxHeight: height)
        .background(GeometryReader { g in
            // A clay plate with a painted rim (Greek-style), seen a little from above. One GPU
            // layer (with a margin for its drop shadow), so a plate flying or spinning moves a
            // picture instead of re-shading its gradients every frame.
            ZStack {
                Ellipse().fill(Color.black.opacity(0.28)).offset(y: 6)
                Ellipse().fill(LinearGradient(colors: [Color(hex: 0xd9824a), Color(hex: 0xa9542a)], startPoint: .top, endPoint: .bottom))
                Ellipse().fill(LinearGradient(colors: [Color(hex: 0xfbf1dc), Color(hex: 0xe9d6b2)], startPoint: .top, endPoint: .bottom))
                    .padding(7)
                Ellipse().stroke(Color(hex: 0x2b1a10).opacity(0.55), style: StrokeStyle(lineWidth: 2, dash: [5, 4])).padding(3.5)
            }
            .frame(width: g.size.width, height: g.size.height)
            .padding(8).drawingGroup().padding(-8)
        })
        .overlay(Ellipse().stroke(Color(hex: glow ? 0x7dff8a : (wrong ? Lu.coral : 0x00000000)),
                                  style: answerStroke(wrong ? .wrong : nil, width: glow ? 5 : 4)))
        .shadow(color: glow ? Color(hex: 0x7dff8a).opacity(0.8) : .clear, radius: glow ? 12 : 0)   // no invisible shadow pass
        .contentShape(Rectangle())
    }
}

/// The wooden table the plates sit on.
private struct PolyTable: View {
    var body: some View {
        ZStack(alignment: .top) {
            RoundedRectangle(cornerRadius: 14).fill(LinearGradient(colors: [Color(hex: 0x8a5a33), Color(hex: 0x5e3a1e)], startPoint: .top, endPoint: .bottom))
            VStack(spacing: 18) { ForEach(0..<6, id: \.self) { _ in Rectangle().fill(Color.black.opacity(0.12)).frame(height: 2) } }
                .padding(.top, 16)
            RoundedRectangle(cornerRadius: 14).fill(Color(hex: 0xb07a48)).frame(height: 8)
        }
        .clipShape(RoundedRectangle(cornerRadius: 14))
        .drawingGroup()       // still: one cached layer under the moving plates
        .shadow(color: .black.opacity(0.5), radius: 10, y: 6)
    }
}

/// Polyphemus's cave on the Sicilian shore: rough rock walls, the bright cave mouth showing the
/// sea, stalactites, a fire's glow, his sheep dozing by the wall.
private struct PolyCave: View {
    var body: some View {
        GeometryReader { g in
            let w = g.size.width, h = g.size.height
            let mouth = CGRect(x: w * 0.04, y: h * 0.06, width: w * 0.92, height: h * 0.42)
            ZStack {
                LinearGradient(colors: [Color(hex: 0x2a201b), Color(hex: 0x3d2e25), Color(hex: 0x4d3a2c)], startPoint: .top, endPoint: .bottom)
                // rock texture
                Canvas { ctx, size in
                    for i in 0..<46 {
                        let x = libHash(i, 31) * size.width, y = libHash(i, 32) * size.height
                        let r = 10 + libHash(i, 33) * 34
                        ctx.fill(Path(ellipseIn: CGRect(x: x - r, y: y - r * 0.6, width: r * 2, height: r * 1.2)),
                                 with: .color(Color.black.opacity(0.08 + Double(libHash(i, 34)) * 0.1)))
                    }
                }
                // the cave mouth: sky, the sun, the sea, a far island, a ship
                ZStack {
                    LinearGradient(colors: [Color(hex: 0x8fcdee), Color(hex: 0xf9e3b4)], startPoint: .top, endPoint: .bottom)
                    Circle().fill(Color(hex: 0xfff3c0)).frame(width: 46).shadow(color: .yellow.opacity(0.5), radius: 16)
                        .position(x: w * 0.24, y: mouth.minY + mouth.height * 0.32)
                    Ellipse().fill(Color(hex: 0x7f9f70)).frame(width: w * 0.34, height: 44)
                        .position(x: w * 0.7, y: mouth.maxY - mouth.height * 0.24)
                    Rectangle().fill(LinearGradient(colors: [Color(hex: 0x3a9ccb), Color(hex: 0x1f6f9a)], startPoint: .top, endPoint: .bottom))
                        .frame(width: w, height: mouth.height * 0.24)
                        .position(x: w / 2, y: mouth.maxY - mouth.height * 0.12)
                    Text("⛵️").font(.system(size: 22)).position(x: w * 0.36, y: mouth.maxY - mouth.height * 0.22)
                }
                .mask(CaveMouth().frame(width: mouth.width, height: mouth.height).position(x: mouth.midX, y: mouth.midY))
                // stalactites over the top
                Canvas { ctx, size in
                    for i in 0..<10 {
                        let x = CGFloat(i) / 9 * size.width + (libHash(i, 35) - 0.5) * 30
                        let len = 26 + libHash(i, 36) * 56
                        var p = Path()
                        p.move(to: CGPoint(x: x - 15, y: 0)); p.addLine(to: CGPoint(x: x + 15, y: 0)); p.addLine(to: CGPoint(x: x + 2, y: len))
                        p.closeSubpath()
                        ctx.fill(p, with: .color(Color(hex: 0x33261e)))
                    }
                }
                // fire glow (left) and sheep (right) on the cave floor
                Circle().fill(RadialGradient(colors: [Color(hex: 0xffa040).opacity(0.5), .clear], center: .center, startRadius: 4, endRadius: 150))
                    .frame(width: 300).position(x: 16, y: h * 0.6)
                Text("🔥").font(.system(size: 40)).position(x: 26, y: h * 0.6)
                Text("🐑").font(.system(size: 34)).position(x: w - 30, y: h * 0.6)
                Text("🐑").font(.system(size: 26)).scaleEffect(x: -1).position(x: w - 60, y: h * 0.64)
                LinearGradient(colors: [.clear, Color(hex: 0x1d1511).opacity(0.85)], startPoint: .top, endPoint: .bottom)
                    .frame(height: h * 0.35).frame(maxHeight: .infinity, alignment: .bottom)
            }
            // Flattened into one cached layer: the cave never changes, so the masked sky, the
            // gradients and the glyphs are rasterized once instead of whenever the play above redraws.
            .drawingGroup()
        }
    }
}

/// The ragged outline of the cave's opening.
private struct CaveMouth: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX + r.width * 0.06, y: r.maxY))
        p.addCurve(to: CGPoint(x: r.midX - 10, y: r.minY + 8), control1: CGPoint(x: r.minX - 10, y: r.midY), control2: CGPoint(x: r.minX + r.width * 0.2, y: r.minY))
        p.addCurve(to: CGPoint(x: r.maxX - r.width * 0.05, y: r.maxY), control1: CGPoint(x: r.maxX - r.width * 0.2, y: r.minY + 20), control2: CGPoint(x: r.maxX + 10, y: r.midY))
        p.closeSubpath()
        return p
    }
}

/// Polyphemus, built from shapes: one huge eye, a unibrow, a mouth that gapes and chews, a
/// tunic with his bib (the sound he wants), and a belly that swells as the streak grows.
private struct CyclopsFace: View {
    enum Mood { case idle, hungry, happy, yuck, sad }
    let mood: Mood
    let open: CGFloat            // mouth 0 … 1
    let look: CGPoint            // pupil direction (unit-ish)
    let belly: CGFloat
    let bib: String

    private var skin: [Color] {
        mood == .yuck ? [Color(hex: 0xb9d98c), Color(hex: 0x7fae5e)] : [Color(hex: 0xf6caa0), Color(hex: 0xd9976a)]
    }

    var body: some View {
        ZStack {
            // Body + tunic + bib
            ZStack {
                Ellipse().fill(LinearGradient(colors: skin, startPoint: .top, endPoint: .bottom))
                    .frame(width: 200 * belly, height: 140)
                Ellipse().fill(LinearGradient(colors: [Color(hex: Lu.coral), luShade(Lu.coral, -40)], startPoint: .top, endPoint: .bottom))
                    .frame(width: 200 * belly, height: 140)
                    .mask(Rectangle().frame(height: 96).offset(y: 30))
                // Arms
                Capsule().fill(LinearGradient(colors: skin, startPoint: .top, endPoint: .bottom))
                    .frame(width: 34, height: 92).rotationEffect(.degrees(mood == .happy ? -40 : 18))
                    .offset(x: -104 * belly, y: -6)
                Capsule().fill(LinearGradient(colors: skin, startPoint: .top, endPoint: .bottom))
                    .frame(width: 34, height: 92).rotationEffect(.degrees(mood == .happy ? 40 : -18))
                    .offset(x: 104 * belly, y: -6)
                // Bib
                Text(bib)
                    .font(luFont(bib.count <= 3 ? 32 : (bib.count <= 6 ? 24 : 15), .black)).tracking(1)
                    .foregroundStyle(Color(hex: Lu.inkDark))
                    .lineLimit(bib.count <= 6 ? 1 : 2).minimumScaleFactor(0.7).multilineTextAlignment(.center)
                    .padding(.horizontal, 6)
                    .frame(width: 104, height: 54)
                    .transaction { $0.animation = nil }      // a new bib snaps in, never cross-fades
                    .background(RoundedRectangle(cornerRadius: 12).fill(Color(hex: 0xfdf6e3)))
                    .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color(hex: Lu.goldLine), lineWidth: 2))
                    .offset(y: -8)
            }
            .offset(y: 92)

            // Head
            ZStack {
                // Hair tufts
                ForEach(0..<3) { k in
                    Ellipse().fill(Color(hex: 0x4a2f1e)).frame(width: 34, height: 26)
                        .rotationEffect(.degrees(Double(k - 1) * 28))
                        .offset(x: CGFloat(k - 1) * 26, y: -78)
                }
                // Ears
                Circle().fill(skin[1]).frame(width: 34).offset(x: -80, y: 4)
                Circle().fill(skin[1]).frame(width: 34).offset(x: 80, y: 4)
                Circle().fill(LinearGradient(colors: skin, startPoint: .top, endPoint: .bottom)).frame(width: 172)
                // Cheeks
                Circle().fill(Color(hex: Lu.coral).opacity(0.35)).frame(width: 30).offset(x: -54, y: 30)
                Circle().fill(Color(hex: Lu.coral).opacity(0.35)).frame(width: 30).offset(x: 54, y: 30)
                eye.offset(y: -18)
                // Unibrow
                Capsule().fill(Color(hex: 0x4a2f1e)).frame(width: 96, height: 13)
                    .rotationEffect(.degrees(mood == .yuck ? 8 : (mood == .sad ? -8 : 0)))
                    .offset(y: mood == .hungry ? -76 : -66)
                mouthView.offset(y: 46)
            }
            .offset(y: -52)
        }
        .frame(width: 260, height: 300)
        .animation(.spring(response: 0.3, dampingFraction: 0.6), value: mood)
        .animation(.spring(response: 0.25, dampingFraction: 0.7), value: open)
    }

    // Happy = a smiling squint: the cheek pushes the lower lid up into a curve (a closed "^" eye
    // read as a frown on his big face).
    private var eye: some View {
        ZStack {
            ZStack {
                Ellipse().fill(Color.white).frame(width: 88, height: 80)
                Circle().fill(RadialGradient(colors: [Color(hex: 0x8a5a2b), Color(hex: 0x4a2f1e)], center: .center, startRadius: 2, endRadius: 22))
                    .frame(width: 42)
                    .overlay(Circle().fill(Color.black).frame(width: mood == .hungry ? 26 : 18))
                    .overlay(Circle().fill(Color.white).frame(width: 8).offset(x: -6, y: -7))
                    .offset(x: look.x * 16, y: look.y * 14)
                if mood == .yuck || mood == .sad {
                    // a droopy lid
                    Rectangle().fill(skin[0]).frame(width: 92, height: 34).offset(y: -26)
                }
                if mood == .happy {
                    // the smiling lower lid, with its crease
                    Ellipse().fill(skin[0]).frame(width: 120, height: 64).offset(y: 44)
                    Ellipse().stroke(Color(hex: 0x3a2412).opacity(0.6), lineWidth: 4).frame(width: 120, height: 64).offset(y: 44)
                }
            }
            .frame(width: 88, height: 80)
            .clipShape(Ellipse())
            .overlay(Ellipse().stroke(Color(hex: 0x3a2412).opacity(0.5), lineWidth: 3)
                .mask(Rectangle().frame(height: mood == .happy ? 46 : 80).frame(maxHeight: .infinity, alignment: .top)))
        }
        .frame(width: 88, height: 80)
    }

    private var mouthView: some View {
        ZStack {
            Ellipse().fill(Color(hex: 0x5a1a1a))
                .frame(width: 66 + open * 18, height: 10 + open * 40)
            // Teeth
            HStack(spacing: 10) {
                RoundedRectangle(cornerRadius: 2).fill(Color.white).frame(width: 12, height: 10)
                RoundedRectangle(cornerRadius: 2).fill(Color.white).frame(width: 12, height: 10)
            }
            .offset(y: -(open * 20) + 1)
            .opacity(open > 0.3 ? 1 : 0)
            if mood == .yuck {
                Ellipse().fill(Color(hex: 0xe77f8f)).frame(width: 26, height: 22).offset(x: 6, y: 18 + open * 10)
            }
        }
        .background(GeometryReader { g in
            Color.clear.preference(key: PolyFrames.self, value: [pMouthKey: g.frame(in: .named("poly")),
                                                                  pMouthShellKey: g.frame(in: .named(ArcadeShellSpace.name))])
        })
    }
}
